package com.gundi.client.ui.settings.editors;

import com.gundi.client.renderer.Fonts;
import com.gundi.client.renderer.text.FontFace;
import com.gundi.client.renderer.text.FontFamily;
import com.gundi.client.renderer.text.FontInfo;
import com.gundi.client.settings.*;
import com.gundi.client.ui.components.Dropdown;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.settings.SettingRow;
import com.gundi.client.ui.settings.extras.*;
import com.gundi.client.utils.misc.Names;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import net.minecraft.block.Block;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;

import java.util.*;
import java.util.function.Supplier;

/**
 * GUI v2 editors for the settings that don't fit on one line: lists to pick from, single picks with icons, string and
 * color lists, effect levels, Block ESP's per-block data and "generic" settings. Editors that need room open as a
 * page in the settings panel.
 */
public final class SettingEditors {
    private static final int PREVIEW_ICONS = 4, PREVIEW_NAMES = 8;

    private SettingEditors() {}

    /** A row for {@code setting}, or null if it isn't one of these types. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static SettingRow create(Setting<?> setting) {
        if (setting instanceof StringListSetting s) return new SettingRow(s, SettingRow.Layout.STACKED, new StringListEditor(s));
        if (setting instanceof ColorListSetting s) return new SettingRow(s, SettingRow.Layout.STACKED, new ColorListEditor(s));
        if (setting instanceof FontFaceSetting s) return font(s);
        if (setting instanceof StatusEffectAmplifierMapSetting s) return effectLevels(s);
        if (setting instanceof BlockDataSetting s) return blockData(s);
        if (setting instanceof GenericSetting s) return generic(s);

        Choices choices = Choices.of(setting);
        if (choices == null) return null;
        if (setting.get() instanceof Collection) return list(setting, choices);
        return single((Setting) setting, choices);
    }

    /** Opens a page in the settings panel {@code from} is in (setting rows always sit in one). */
    private static void open(Component from, Setting<?> setting, String title, Supplier<Component> body) {
        ExtrasContext ctx = ExtrasContext.of(from);
        if (ctx != null) ctx.openPage(title, body);
    }

    /** The page for a value an addon gave no GUI v2 settings for. */
    private static Component notEditable() {
        return new TextBlock("This can't be edited in the GUI.");
    }

    // Lists

    /** The setting's collection as it is now (it can be replaced, by a reset say), so a page never edits a stale one. */
    private static <T> Collection<T> live(Setting<?> setting) {
        return new AbstractCollection<>() {
            @SuppressWarnings("unchecked")
            private Collection<T> c() {
                return (Collection<T>) setting.get();
            }

            @Override
            public Iterator<T> iterator() {
                return c().iterator();
            }

            @Override
            public int size() {
                return c().size();
            }

            @Override
            public boolean add(T t) {
                return !c().contains(t) && c().add(t);
            }

            @Override
            public boolean remove(Object o) {
                return c().remove(o);
            }

            @Override
            public boolean contains(Object o) {
                return c().contains(o);
            }

            @Override
            public void clear() {
                c().clear();
            }
        };
    }

    private static <T> SettingRow list(Setting<?> setting, Choices<T> choices) {
        Collection<T> values = live(setting);
        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(
            choices.hasIcons() ? () -> previewIcons(choices, values) : null,
            () -> previewText(choices, values),
            () -> values.isEmpty() ? null : String.valueOf(values.size()),
            () -> open(button[0], setting, setting.title, () -> ChoicePage.multi(choices, values, setting::onChanged))
        );
        button[0].tooltip = "Click to choose";
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }

    private static <T> List<ItemStack> previewIcons(Choices<T> choices, Collection<T> values) {
        List<ItemStack> icons = new ArrayList<>(PREVIEW_ICONS);
        for (T value : values) {
            if (icons.size() == PREVIEW_ICONS) break;
            ItemStack icon = choices.icon(value);
            if (icon != null && !icon.isEmpty()) icons.add(icon);
        }
        return icons;
    }

    private static <T> String previewText(Choices<T> choices, Collection<T> values) {
        int size = values.size();
        if (size == 0) return "None";
        if (choices.hasIcons()) {
            if (size == 1) return choices.name(values.iterator().next());
            return size > PREVIEW_ICONS ? "+" + (size - PREVIEW_ICONS) : "";
        }

        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (T value : values) {
            if (i++ == PREVIEW_NAMES) break;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(choices.name(value));
        }
        return sb.toString();
    }

    // Single picks

    private static <T> SettingRow single(Setting<T> setting, Choices<T> choices) {
        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(
            choices.hasIcons() ? () -> {
                ItemStack icon = setting.get() == null ? null : choices.icon(setting.get());
                return icon == null || icon.isEmpty() ? List.of() : List.of(icon);
            } : null,
            () -> setting.get() == null ? "None" : choices.name(setting.get()),
            null,
            () -> open(button[0], setting, setting.title, () -> ChoicePage.single(choices, setting::get, value -> {
                setting.set(value);
                ExtrasContext ctx = ExtrasContext.of(button[0]);
                if (ctx != null) ctx.back();
            }))
        );
        button[0].tooltip = "Click to choose";
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }

    // Font

    private static SettingRow font(FontFaceSetting setting) {
        FontInfo.Type[] types = FontInfo.Type.values();
        String[] typeNames = {"Regular", "Bold", "Italic", "Bold italic"};
        Choices<FontFamily> families = Choices.custom("Fonts", () -> new ArrayList<>(Fonts.FONT_FAMILIES), FontFamily::getName);

        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(null,
            () -> setting.get().info.family() + " · " + typeNames[setting.get().info.type().ordinal()],
            null,
            () -> open(button[0], setting, setting.title, () -> {
                Dropdown style = new Dropdown(() -> typeNames, () -> setting.get().info.type().ordinal(), i -> {
                    FontFamily family = Fonts.getFamily(setting.get().info.family());
                    FontFace face = family != null ? family.get(types[i]) : null;
                    if (face != null) setting.set(face);
                });
                style.tooltip = "Style (not every font has every style)";
                ChoicePage<FontFamily> page = ChoicePage.single(families,
                    () -> Fonts.getFamily(setting.get().info.family()),
                    family -> {
                        FontFace face = family.get(setting.get().info.type());
                        if (face == null) face = family.get(FontInfo.Type.Regular);
                        if (face != null) setting.set(face);
                    });
                return new Column(style, page);
            })
        );
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }

    // Effect levels

    private static SettingRow effectLevels(StatusEffectAmplifierMapSetting setting) {
        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(
            () -> {
                List<ItemStack> icons = new ArrayList<>();
                for (Reference2IntMap.Entry<StatusEffect> e : setting.get().reference2IntEntrySet()) {
                    if (e.getIntValue() > 0 && icons.size() < PREVIEW_ICONS) icons.add(Choices.effectIcon(e.getKey()));
                }
                return icons;
            },
            () -> {
                int on = activeLevels(setting);
                return on == 0 ? "None" : on > PREVIEW_ICONS ? "+" + (on - PREVIEW_ICONS) : "";
            },
            () -> {
                int on = activeLevels(setting);
                return on == 0 ? null : String.valueOf(on);
            },
            () -> open(button[0], setting, setting.title, () -> new EffectLevelsPage(setting))
        );
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }

    private static int activeLevels(StatusEffectAmplifierMapSetting setting) {
        int n = 0;
        for (int level : setting.get().values()) if (level > 0) n++;
        return n;
    }

    /** Every effect with a level field (0 = off), searchable. */
    private static class EffectLevelsPage extends Column {
        private final StatusEffectAmplifierMapSetting setting;
        private final TextField search = new TextField("");
        private final Column rows = new Column();

        EffectLevelsPage(StatusEffectAmplifierMapSetting setting) {
            this.setting = setting;
            spacing = 4;
            rows.spacing = 0;
            search.placeholder = "Search effects…";
            search.onChange = text -> rebuild();
            add(search);
            add(rows);
            rebuild();
        }

        private void rebuild() {
            rows.clear();
            String q = search.getText().trim().toLowerCase(Locale.ROOT);
            List<StatusEffect> effects = new ArrayList<>(setting.get().keySet());
            effects.sort(Comparator.comparing(Names::get));
            for (StatusEffect effect : effects) {
                if (!q.isEmpty() && !Names.get(effect).toLowerCase(Locale.ROOT).contains(q)) continue;
                rows.add(new LevelRow(setting, effect));
            }
        }
    }

    /** An effect's icon and name with a small number field for its level. */
    private static class LevelRow extends Component {
        private static final double FIELD_W = 34;
        private final ListRow label;
        private final TextField field;
        private final StatusEffectAmplifierMapSetting setting;
        private final StatusEffect effect;

        LevelRow(StatusEffectAmplifierMapSetting setting, StatusEffect effect) {
            this.setting = setting;
            this.effect = effect;
            label = add(new ListRow(Names.get(effect)).item(Choices.effectIcon(effect)));
            field = add(new TextField(String.valueOf(setting.get().getInt(effect))));
            field.filter = TextField.Filter.INTEGER;
            field.onChange = text -> {
                int level;
                try {
                    level = text.isEmpty() ? 0 : Math.max(0, Integer.parseInt(text));
                } catch (NumberFormatException e) {
                    return;
                }
                setting.get().put(effect, level);
                setting.onChanged();
            };
            height = ListRow.HEIGHT;
        }

        @Override
        public void layout() {
            label.bounds(x, y, width - FIELD_W - 4, height);
            field.bounds(x + width - FIELD_W, y + (height - TextField.HEIGHT) / 2, FIELD_W, TextField.HEIGHT);
            if (!field.isFocused()) {
                String now = String.valueOf(setting.get().getInt(effect));
                if (!now.equals(field.getText())) field.setText(now);
            }
            super.layout();
        }
    }

    // Block ESP's per-block data

    private static <T extends com.gundi.client.utils.misc.ICopyable<T> & com.gundi.client.utils.misc.ISerializable<T> & com.gundi.client.utils.misc.IChangeable & IBlockData<T>>
    SettingRow blockData(BlockDataSetting<T> setting) {
        Choices<Block> blocks = Choices.blocks(null, true);
        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(
            () -> previewIcons(blocks, setting.get().keySet()),
            () -> {
                int n = setting.get().size();
                return n == 0 ? "No blocks customized" : n > PREVIEW_ICONS ? "+" + (n - PREVIEW_ICONS) : (n == 1 ? Names.get(setting.get().keySet().iterator().next()) : "");
            },
            () -> setting.get().isEmpty() ? null : String.valueOf(setting.get().size()),
            () -> open(button[0], setting, setting.title, () -> blockDataPage(button[0], setting, blocks))
        );
        button[0].tooltip = "Give single blocks their own look";
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }

    private static <T extends com.gundi.client.utils.misc.ICopyable<T> & com.gundi.client.utils.misc.ISerializable<T> & com.gundi.client.utils.misc.IChangeable & IBlockData<T>>
    Component blockDataPage(Component from, BlockDataSetting<T> setting, Choices<Block> blocks) {
        ExtrasContext ctx = ExtrasContext.of(from);

        ItemList<Block> list = new ItemList<>(() -> {
            List<Block> customized = new ArrayList<>(setting.get().keySet());
            customized.sort(Comparator.comparing(Names::get));
            return customized;
        }, block -> new ListRow(Names.get(block))
            .item(block.asItem().getDefaultStack())
            .action(UiIcons::pencil, "Edit", () -> openBlock(ctx, setting, block))
            .delete(() -> {
                setting.get().remove(block);
                setting.onChanged();
            }), "No blocks customized yet. They use the default look.");

        ButtonRow add = new ButtonRow().button(() -> "Customize a block…", () -> ctx.openPage("Customize a block",
            () -> ChoicePage.single(blocks, () -> null, block -> {
                ctx.back();
                openBlock(ctx, setting, block);
            })), "Pick a block to give its own look").primary();

        return new Column(list, add);
    }

    private static <T extends com.gundi.client.utils.misc.ICopyable<T> & com.gundi.client.utils.misc.ISerializable<T> & com.gundi.client.utils.misc.IChangeable & IBlockData<T>>
    void openBlock(ExtrasContext ctx, BlockDataSetting<T> setting, Block block) {
        T data = setting.get().get(block);
        if (data == null) data = setting.defaultData.get().copy();
        Settings settings = data.settings(block, setting);
        ctx.openPage(Names.get(block), () -> settings != null ? new SettingsBody(settings) : notEditable());
    }

    // Generic

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static SettingRow generic(GenericSetting setting) {
        PreviewButton[] button = new PreviewButton[1];
        button[0] = new PreviewButton(null, () -> "Edit…", null, () -> {
            Settings settings = ((IGeneric) setting.get()).settings(setting);
            open(button[0], setting, setting.title, () -> settings != null ? new SettingsBody(settings) : notEditable());
        });
        return new SettingRow(setting, SettingRow.Layout.STACKED, button[0]);
    }
}
