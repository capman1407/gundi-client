package com.gundi.client.ui.screens.themes;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.settings.SettingGroup;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.ConfirmDialog;
import com.gundi.client.ui.components.ContextMenu;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.settings.SettingGroupSection;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.ui.theme.ThemePresets;
import com.gundi.client.ui.theme.ThemeTokens;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.lwjgl.glfw.GLFW;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.gundi.client.GundiClient.mc;

/**
 * The Themes tab. On the left, presets: pick one to apply it, save your own, import or export themes as JSON
 * (clipboard or file), or reset. On the right, every theme value, edited live with the usual controls.
 * Changes save themselves a moment after you stop.
 */
public class ThemesPage extends Page {
    private static final double TOP_GAP = 18, MARGIN = 12, GAP = 10, PAD = 12, HEADER_H = 50;
    private static final double PRESETS_W = 214, MIN_PRESETS_W = 150, EDITOR_W = 300, CARD_H = 34, BUTTON_H = 20, SAVE_DELAY_MS = 400;
    private static final double MATCH_INTERVAL = 0.25;

    private final ThemeTokens.Editor editor = ThemeTokens.editor();

    private final SidePanel presetsPanel = add(new SidePanel("Themes", "Pick a look, then fine-tune it."));
    private final ScrollView presetList = presetsPanel.add(new ScrollView());
    private final Button savePreset, importButton, exportButton, resetButton;

    private final SidePanel editorPanel = add(new SidePanel("Customize", "Changes show right away. Right-click a value to reset it."));
    private final ScrollView editorList = editorPanel.add(new ScrollView());

    private int shownPresets = -1;
    private double sinceMatch = MATCH_INTERVAL;
    private PointerBuffer jsonFilter;

    public ThemesPage() {
        super(false);

        savePreset = presetsPanel.add(new Button("Save as preset", () -> {
            ThemePresets.Preset p = ThemePresets.saveCurrent();
            Toasts.show("Saved as ", p.name());
        }));
        savePreset.primary = true;
        savePreset.tooltip = "Keep the current look as a preset";

        importButton = presetsPanel.add(new Button("Import", () -> openMenu(true)));
        importButton.tooltip = "Load a theme from the clipboard or a file";
        exportButton = presetsPanel.add(new Button("Export", () -> openMenu(false)));
        exportButton.tooltip = "Copy or save the current theme as JSON";

        resetButton = presetsPanel.add(new Button("Reset", this::confirmReset));
        resetButton.tooltip = "Put every theme value back to the default";

        presetList.spacing = 4;
        presetList.padding = 2;
        editorList.spacing = 0;
        editorList.padding = 2;
        for (SettingGroup group : editor.settings) editorList.add(new SettingGroupSection(group));
    }

    // Presets

    private void rebuildPresets() {
        presetList.clear();
        for (ThemePresets.Preset p : ThemePresets.all()) presetList.add(new PresetCard(p));
        shownPresets = ThemePresets.count();
        sinceMatch = MATCH_INTERVAL;
    }

    private void applied(String what) {
        editor.sync();
        sinceMatch = MATCH_INTERVAL;
        Toasts.show("Theme: ", what);
    }

    private void confirmReset() {
        UiScreen screen = screen();
        if (screen == null) return;
        screen.openLayer(new ConfirmDialog("Reset the theme?", "Every color, size and timing goes back to the default.", "Reset", () -> {
            ThemeManager.reset();
            applied("default");
        }));
    }

    // Import and export

    private void openMenu(boolean importing) {
        UiScreen screen = screen();
        if (screen == null) return;
        Button from = importing ? importButton : exportButton;
        ContextMenu menu = new ContextMenu(from.x, from.y + from.height + 4);

        if (importing) {
            menu.action("Paste from clipboard", () -> importJson(mc.keyboard.getClipboard(), "clipboard"));
            menu.action("Open file…", this::importFile);
        } else {
            menu.action("Copy to clipboard", () -> {
                mc.keyboard.setClipboard(exportJson());
                Toasts.show("Theme copied to the ", "clipboard");
            });
            menu.action("Save to file…", this::exportFile);
        }

        screen.openLayer(menu);
    }

    private String exportJson() {
        return new GsonBuilder().setPrettyPrinting().create().toJson(ThemeManager.toJson(ThemeManager.get()));
    }

    private void importJson(String text, String source) {
        try {
            JsonElement json = JsonParser.parseString(text == null ? "" : text);
            if (!json.isJsonObject()) throw new IllegalArgumentException();
            Theme parsed = ThemeManager.parse(json.getAsJsonObject(), ThemeManager.get());
            ThemePresets.applyLook(parsed);
            applied("imported from " + source);
        } catch (Exception e) {
            Toasts.error("That isn't a theme (expected theme JSON)");
        }
    }

    private void importFile() {
        String path = TinyFileDialogs.tinyfd_openFileDialog("Import theme", null, filter(), null, false);
        if (path == null) return;
        try {
            importJson(Files.readString(Path.of(path), StandardCharsets.UTF_8), "file");
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read theme file", e);
            Toasts.error("Couldn't read that file");
        }
    }

    private void exportFile() {
        String path = TinyFileDialogs.tinyfd_saveFileDialog("Export theme", "gundi-theme.json", filter(), null);
        if (path == null) return;
        Path target = Path.of(path.endsWith(".json") ? path : path + ".json");
        try {
            Files.writeString(target, exportJson(), StandardCharsets.UTF_8);
            Toasts.show("Theme saved to ", target.getFileName().toString());
        } catch (Exception e) {
            GundiClient.LOG.error("Could not write theme file", e);
            Toasts.error("Couldn't save the file");
        }
    }

    private PointerBuffer filter() {
        if (jsonFilter == null) {
            jsonFilter = BufferUtils.createPointerBuffer(1);
            ByteBuffer pattern = MemoryUtil.memASCII("*.json");
            jsonFilter.put(pattern);
            jsonFilter.rewind();
        }
        return jsonFilter;
    }

    // Frame

    @Override
    protected void update(double delta) {
        super.update(delta);
        if (shownPresets != ThemePresets.count()) rebuildPresets();
        ThemeManager.saveIfDirty((long) SAVE_DELAY_MS);

        // Which preset (if any) the theme matches; checked a few times a second.
        if ((sinceMatch += delta) >= MATCH_INTERVAL) {
            sinceMatch = 0;
            for (Component c : presetList.children()) ((PresetCard) c).refreshMatch();
        }
    }

    @Override
    public void layout() {
        UiScreen screen = screen();
        if (screen == null) return;
        Theme t = theme();
        double sw = screen.uiWidth(), sh = screen.uiHeight();
        double top = 8 + t.topBarHeight + TOP_GAP, maxH = sh - top - MARGIN;

        // Both panels shrink together on narrow screens; the presets panel never below its minimum.
        double room = sw - MARGIN * 2, scaleDown = Math.min(1, room / (PRESETS_W + GAP + EDITOR_W));
        double presetsW = Math.max(MIN_PRESETS_W, PRESETS_W * scaleDown), editorW = Math.max(0, Math.min(EDITOR_W, room - GAP - presetsW));
        double total = presetsW + GAP + editorW;
        double px = Math.max(MARGIN, (sw - total) / 2);

        // Presets: as tall as its cards plus the buttons, up to the screen.
        double buttonsH = BUTTON_H * 2 + 6 + PAD;
        presetList.bounds(px + PAD - presetList.padding, top + HEADER_H, presetsW - PAD * 2 + presetList.padding * 2, maxH);
        presetList.layout();
        double listH = Math.min(presetList.contentHeight(), maxH - HEADER_H - buttonsH - PAD);
        presetList.height = Math.max(0, listH);
        double presetsH = HEADER_H + listH + 8 + buttonsH;
        presetsPanel.bounds(px, top, presetsW, presetsH);

        double by = top + HEADER_H + listH + 8, bw = presetsW - PAD * 2;
        savePreset.bounds(px + PAD, by, bw, BUTTON_H);
        importButton.bounds(px + PAD, by + BUTTON_H + 6, (bw - 12) / 3, BUTTON_H);
        exportButton.bounds(importButton.x + importButton.width + 6, importButton.y, (bw - 12) / 3, BUTTON_H);
        resetButton.bounds(exportButton.x + exportButton.width + 6, importButton.y, (bw - 12) / 3, BUTTON_H);

        // Editor: as tall as its groups, up to the screen. It follows them as they open and close.
        double ex = px + presetsW + GAP;
        double editorMax = maxH - HEADER_H - PAD / 2;
        editorList.bounds(ex + PAD / 2, top + HEADER_H, editorW - PAD, editorMax);
        editorList.layout();
        double editorListH = Math.max(0, Math.min(editorList.contentHeight(), editorMax));
        editorList.height = editorListH;
        editorPanel.bounds(ex, top, editorW, HEADER_H + editorListH + PAD / 2);
        editorList.fadeColor = t.panel;
        presetList.fadeColor = t.panel;

        super.layout();
    }

    /** A glass panel with a title and a line of explanation at the top. */
    private static class SidePanel extends Panel {
        private final String title, subtitle;

        SidePanel(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
            border = false;
        }

        @Override
        public void layout() {
            // Children are placed by the page; just lay out their insides.
            for (Component c : children()) c.layout();
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double th = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            r.text(title, x + PAD, y + PAD, t.titleSize, UiFontWeight.SEMIBOLD, t.text);

            // The subtitle is cut to fit.
            r.pushClip(x + PAD, y, width - PAD * 2, height, 0);
            r.text(subtitle, x + PAD, y + PAD + th + 4, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
            r.popClip();
            r.rect(x + PAD, y + HEADER_H - 7, width - PAD * 2, 1, 0, t.border);
        }

        @Override
        protected void drawOver(UiRenderer r) {
            r.outline(x, y, width, height, radius(), theme().borderWidth, theme().border);
            r.flush();
        }
    }

    /** One preset: its name and a few of its colors. Click to apply. Your own presets can be deleted. */
    private class PresetCard extends Component {
        private static final double SWATCH = 9, SWATCH_GAP = 3, DELETE = 14;

        final ThemePresets.Preset preset;
        private final IconButton delete;
        private final AnimatedFloat active = AnimatedFloat.tween(theme().fadeTime, Easing.OUT_CUBIC, 0);
        private boolean matches;
        private final Color[] swatches;

        PresetCard(ThemePresets.Preset preset) {
            this.preset = preset;
            this.height = CARD_H;
            Theme p = preset.theme();
            swatches = new Color[] {p.accent, p.accent2, p.panelHeader, p.surface, p.text};
            tooltip = preset.builtIn() ? "Apply " + preset.name() : "Apply " + preset.name() + " (your preset)";

            if (!preset.builtIn()) {
                delete = add(new IconButton(UiIcons::trash, DELETE, this::confirmDelete));
                delete.tooltip = "Delete this preset";
            } else delete = null;
        }

        void refreshMatch() {
            matches = ThemePresets.matches(preset);
        }

        private void confirmDelete() {
            UiScreen screen = screen();
            if (screen == null) return;
            screen.openLayer(new ConfirmDialog("Delete " + preset.name() + "?", "The current theme stays as it is.", "Delete", () -> {
                ThemePresets.delete(preset);
                Toasts.show("Deleted ", preset.name());
            }));
        }

        @Override
        public void layout() {
            if (delete != null) {
                delete.bounds(x + width - DELETE - 6, y + (height - DELETE) / 2, DELETE, DELETE);
                delete.visible = hovered;
            }
            super.layout();
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            active.update(delta, matches ? 1 : 0);
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            double rad = t.rowRadius;

            r.rect(x, y, width, height, rad, t.surface);
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, rad, t.rowHover);
                r.popAlpha();
            }
            if (active.get() > 0) {
                r.pushAlpha(active.get());
                r.rect(x, y, width, height, rad, t.rowEnabled);
                r.outline(x, y, width, height, rad, t.focusRingWidth, t.accent2);
                r.popAlpha();
            } else {
                r.outline(x, y, width, height, rad, t.borderWidth, t.border);
            }

            // Its accent as a little gradient bar, then the name and swatches.
            Theme p = preset.theme();
            r.rect(x + 6, y + 8, 3, height - 16, 1.5, p.accent);

            double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
            r.text(preset.name(), x + 15, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, t.text);

            double sx = x + width - 8 - (delete != null && hovered ? DELETE + 6 : 0);
            for (int i = swatches.length - 1; i >= 0; i--) {
                sx -= SWATCH;
                r.circle(sx + SWATCH / 2, y + height / 2, SWATCH / 2, swatches[i]);
                r.ring(sx + SWATCH / 2, y + height / 2, SWATCH / 2, 1, t.border);
                sx -= SWATCH_GAP;
            }
        }

        @Override
        public CursorStyle cursor() {
            return CursorStyle.Click;
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            return button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        }

        @Override
        public void onMouseUp(double mx, double my, int button) {
            if (!contains(mx, my)) return;
            UiSounds.play(UiSounds.Sound.CLICK);
            ThemePresets.apply(preset);
            applied(preset.name());
        }
    }
}
