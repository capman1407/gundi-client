package com.gundi.client.ui.settings;

import com.gundi.client.settings.BlockPosSetting;
import com.gundi.client.settings.BoolSetting;
import com.gundi.client.settings.ColorSetting;
import com.gundi.client.settings.DoubleSetting;
import com.gundi.client.settings.EnumSetting;
import com.gundi.client.settings.IntSetting;
import com.gundi.client.settings.KeybindSetting;
import com.gundi.client.settings.ProvidedStringSetting;
import com.gundi.client.settings.Setting;
import com.gundi.client.settings.StringSetting;
import com.gundi.client.settings.Vector3dSetting;
import com.gundi.client.ui.components.ColorPicker;
import com.gundi.client.ui.components.Dropdown;
import com.gundi.client.ui.components.KeybindField;
import com.gundi.client.ui.components.Segmented;
import com.gundi.client.ui.components.Slider;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.components.Toggle;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.settings.extras.TextBlock;
import com.gundi.client.ui.settings.editors.SettingEditors;
import com.gundi.client.ui.theme.ThemeTokens;
import com.gundi.client.ui.core.UiScreen;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3d;

import java.util.Collection;
import java.util.Map;


/**
 * Turns a {@link Setting} into a GUI v2 row with the right control. Bigger editors come from {@link SettingEditors};
 * setting types with neither (addons' own) get a read-only row ({@link #fallback}).
 */
public final class SettingComponentFactory {
    private static final int MAX_SEGMENTS = 3;
    private static final double VALUE_EDITOR_W = 70;

    private SettingComponentFactory() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static SettingRow create(Setting<?> setting) {
        // Lists, picks and other settings that need more than one line (PotionSetting is an EnumSetting, so first).
        SettingRow editor = SettingEditors.create(setting);
        if (editor != null) return editor;

        if (setting instanceof BoolSetting s) return bool(s);
        if (setting instanceof IntSetting s) return integer(s);
        if (setting instanceof DoubleSetting s) return decimal(s);
        if (setting instanceof EnumSetting s) return enumeration(s);
        if (setting instanceof ProvidedStringSetting s) return provided(s);
        if (setting instanceof StringSetting s) return string(s);
        if (setting instanceof ColorSetting s) return color(s);
        if (setting instanceof KeybindSetting s) return keybind(s);
        if (setting instanceof Vector3dSetting s) return vector(s);
        if (setting instanceof BlockPosSetting s) return blockPos(s);
        return fallback(setting);
    }

    // Native controls

    private static SettingRow bool(BoolSetting s) {
        return new SettingRow(s, SettingRow.Layout.INLINE, new Toggle(s::get, s::set));
    }

    private static SettingRow integer(IntSetting s) {
        if (s.noSlider) return numberField(s, true, () -> String.valueOf(s.get()), text -> s.set(parseInt(text, s.get())));

        Slider slider = new Slider(s.min, s.max, s.sliderMin, s.sliderMax, 0, s::get, v -> s.set((int) Math.round(v)));
        return numberRow(s, slider, () -> String.valueOf(s.get()), text -> slider.setValue(parseInt(text, s.get())));
    }

    private static SettingRow decimal(DoubleSetting s) {
        if (s.noSlider) return numberField(s, false, () -> format(s.get(), s.decimalPlaces), text -> s.set(parseDouble(text, s.get())));

        Slider slider;
        if (s.onSliderRelease) {
            // Some settings only apply when you let go; show the dragged value until then.
            double[] pending = {s.get()};
            boolean[] dragging = {false};
            slider = new Slider(s.min, s.max, s.sliderMin, s.sliderMax, s.decimalPlaces,
                () -> dragging[0] ? pending[0] : s.get(),
                v -> {
                    pending[0] = v;
                    dragging[0] = true;
                });
            slider.onRelease = () -> {
                if (dragging[0]) s.set(pending[0]);
                dragging[0] = false;
            };
        } else {
            slider = new Slider(s.min, s.max, s.sliderMin, s.sliderMax, s.decimalPlaces, s::get, s::set);
        }

        Slider finalSlider = slider;
        return numberRow(s, slider, () -> finalSlider.format(s.get()), text -> s.set(Math.max(s.min, Math.min(s.max, parseDouble(text, s.get())))));
    }

    @SuppressWarnings("unchecked")
    private static <T extends Enum<?>> SettingRow enumeration(EnumSetting<T> s) {
        T[] values = (T[]) s.get().getDeclaringClass().getEnumConstants();
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = values[i].toString();

        Component control = values.length <= MAX_SEGMENTS
            ? new Segmented(labels, () -> s.get().ordinal(), i -> s.set(values[i]))
            : new Dropdown(() -> labels, () -> s.get().ordinal(), i -> s.set(values[i]));

        return new SettingRow(s, SettingRow.Layout.STACKED, control);
    }

    private static SettingRow provided(ProvidedStringSetting s) {
        Dropdown dropdown = new Dropdown(s.supplier, () -> indexOf(s.supplier.get(), s.get()), i -> {
            String[] options = s.supplier.get();
            if (i >= 0 && i < options.length) s.set(options[i]);
        });
        return new SettingRow(s, SettingRow.Layout.STACKED, dropdown);
    }

    private static SettingRow string(StringSetting s) {
        TextField field = new TextField(s.get());
        field.placeholder = s.placeholder != null ? s.placeholder : "";
        if (s.filter != null) field.filter = s.filter::filter;
        field.onChange = s::set;
        return new SettingRow(s, SettingRow.Layout.STACKED, new Synced(field, s::get));
    }

    private static SettingRow color(ColorSetting s) {
        boolean rainbow = !(s instanceof ThemeTokens.ThemeColorSetting);
        return new SettingRow(s, SettingRow.Layout.INLINE, new ColorPicker(s::get, s::set, rainbow));
    }

    private static SettingRow keybind(KeybindSetting s) {
        KeybindField field = new KeybindField(s::get, k -> {
            s.get().set(k);
            s.onChanged();
        });
        return new SettingRow(s, SettingRow.Layout.INLINE, new AutoWidth(field));
    }

    private static SettingRow vector(Vector3dSetting s) {
        Component[] fields = new Component[3];
        for (int i = 0; i < 3; i++) {
            int axis = i;
            fields[i] = axisField(() -> format(axis(s.get(), axis), s.decimalPlaces), false, text -> {
                Vector3d v = new Vector3d(s.get());
                double n = Math.max(s.min, Math.min(s.max, parseDouble(text, axis(v, axis))));
                if (axis == 0) v.x = n;
                else if (axis == 1) v.y = n;
                else v.z = n;
                s.set(v);
            });
        }
        return new SettingRow(s, SettingRow.Layout.STACKED, fields);
    }

    private static SettingRow blockPos(BlockPosSetting s) {
        Component[] fields = new Component[3];
        for (int i = 0; i < 3; i++) {
            int axis = i;
            fields[i] = axisField(() -> String.valueOf(axis(s.get(), axis)), true, text -> {
                BlockPos p = s.get();
                int n = parseInt(text, axis(p, axis));
                s.set(new BlockPos(axis == 0 ? n : p.getX(), axis == 1 ? n : p.getY(), axis == 2 ? n : p.getZ()));
            });
        }
        return new SettingRow(s, SettingRow.Layout.STACKED, fields);
    }

    // Fallback

    /** A setting type GUI v2 has no editor for (an addon's own): shows its value and how to change it. */
    public static SettingRow fallback(Setting<?> s) {
        TextBlock text = new TextBlock(() -> "(highlight)" + valueSummary(s) + "(default)\n" + (s.module != null
            ? "Not editable here. Use .settings " + s.module.name + " " + s.name + " <value>"
            : "Not editable here."));
        return new SettingRow(s, SettingRow.Layout.STACKED, text);
    }

    private static String valueSummary(Setting<?> s) {
        Object v = s.get();
        if (v instanceof Collection<?> c) return c.size() + (c.size() == 1 ? " entry" : " entries");
        if (v instanceof Map<?, ?> m) return m.size() + (m.size() == 1 ? " entry" : " entries");
        String text = String.valueOf(v);
        return text.length() > 60 ? text.substring(0, 59) + "…" : text;
    }

    // Number helpers

    /** A slider row whose value can be typed: double-click or Ctrl+click the value. */
    private static SettingRow numberRow(Setting<?> s, Slider slider, java.util.function.Supplier<String> value, java.util.function.Consumer<String> commit) {
        SettingRow row = new SettingRow(s, SettingRow.Layout.STACKED, slider);
        row.valueText = value;

        TextField editor = new TextField("");
        editor.filter = TextField.Filter.DECIMAL;
        editor.width = VALUE_EDITOR_W;
        editor.height = 13;
        editor.visible = false;
        editor.onCommit = text -> {
            if (editor.visible) commit.accept(text);
            editor.visible = false;
        };

        row.valueEditor = row.add(editor);
        row.onValueEdit = () -> {
            editor.setText(value.get());
            editor.selectAll();
            editor.visible = true;
            UiScreen screen = row.screen();
            if (screen != null) screen.focus(editor);
        };
        return row;
    }

    /** A plain number field, for settings that don't want a slider. */
    private static SettingRow numberField(Setting<?> s, boolean integer, java.util.function.Supplier<String> value, java.util.function.Consumer<String> commit) {
        return new SettingRow(s, SettingRow.Layout.STACKED, axisField(value, integer, commit));
    }

    private static Component axisField(java.util.function.Supplier<String> value, boolean integer, java.util.function.Consumer<String> commit) {
        TextField field = new TextField(value.get());
        field.filter = integer ? TextField.Filter.INTEGER : TextField.Filter.DECIMAL;
        field.onCommit = commit;
        return new Synced(field, value);
    }

    private static double axis(Vector3d v, int axis) {
        return axis == 0 ? v.x : axis == 1 ? v.y : v.z;
    }

    private static int axis(BlockPos p, int axis) {
        return axis == 0 ? p.getX() : axis == 1 ? p.getY() : p.getZ();
    }

    private static String format(double v, int decimals) {
        return String.format("%." + Math.max(0, decimals) + "f", v);
    }

    private static int parseInt(String text, int fallback) {
        try {
            return (int) Math.round(Double.parseDouble(text.trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String text, double fallback) {
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int indexOf(String[] options, String value) {
        for (int i = 0; i < options.length; i++) if (options[i].equals(value)) return i;
        return -1;
    }

    // Small wrappers

    /** Keeps a text field showing the setting's value whenever you're not editing it (it can change elsewhere). */
    private static class Synced extends Component {
        private final TextField field;
        private final java.util.function.Supplier<String> value;

        Synced(TextField field, java.util.function.Supplier<String> value) {
            this.field = add(field);
            this.value = value;
            this.height = TextField.HEIGHT;
        }

        @Override
        public void layout() {
            if (!field.isFocused()) {
                String v = value.get();
                if (!v.equals(field.getText())) field.setText(v);
            }
            field.bounds(x, y, width, height);
            super.layout();
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }

    /** Sizes a keybind field to fit its label. */
    private static class AutoWidth extends Component {
        private final KeybindField field;

        AutoWidth(KeybindField field) {
            this.field = add(field);
            this.height = KeybindField.HEIGHT;
            this.width = field.preferredWidth();
        }

        @Override
        public void layout() {
            width = field.preferredWidth();
            field.bounds(x, y, width, height);
            super.layout();
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }
}
