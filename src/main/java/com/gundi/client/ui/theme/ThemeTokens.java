package com.gundi.client.ui.theme;

import com.gundi.client.GundiClient;
import com.gundi.client.settings.BoolSetting;
import com.gundi.client.settings.ColorSetting;
import com.gundi.client.settings.DoubleSetting;
import com.gundi.client.settings.EnumSetting;
import com.gundi.client.settings.IntSetting;
import com.gundi.client.settings.Setting;
import com.gundi.client.settings.SettingGroup;
import com.gundi.client.settings.Settings;
import com.gundi.client.utils.render.color.Color;
import com.gundi.client.utils.render.color.SettingColor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Every {@link Theme} value as a setting, so the Themes tab can edit them with the same controls as module
 * settings (sliders with value bubbles, color pickers, toggles). Each setting writes straight into the live theme.
 *
 * <p>Values not listed here still get a setting, in "Other", with a guessed range.
 */
public final class ThemeTokens {
    /** Shown as a dropdown instead of a number. */
    public enum Background { None, Gradient, Particles }

    private record Range(String group, double min, double max, int decimals, String description) {}

    private static final String COLORS = "Colors", SHAPE = "Shape", TYPE = "Text", EFFECTS = "Effects", CLICKGUI = "ClickGUI";
    private static final String ANIMATION = "Animation", LAYOUT = "Search and toasts", SOUNDS = "Sounds", SCROLLING = "Scrolling", OTHER = "Other";
    private static final List<String> GROUP_ORDER = List.of(COLORS, SHAPE, TYPE, EFFECTS, CLICKGUI, ANIMATION, SOUNDS, LAYOUT, SCROLLING, OTHER);

    /**
     * Preferences rather than looks: presets and imported themes leave these alone, so picking a theme doesn't,
     * say, turn performance mode off.
     */
    public static final Set<String> BEHAVIOR = Set.of(
        "performanceMode", "showDescriptions", "showKeybinds", "categoryIcons", "windowSnapping", "animationSpeed", "searchHistorySize", "sounds", "soundVolume", "fitAllModules", "guiScale"
    );

    private static final Map<String, Range> RANGES = new HashMap<>();
    private static final Map<String, String> COLOR_INFO = new HashMap<>();

    static {
        color("accent", "The main accent: enabled rows, sliders, toggles");
        color("accent2", "The second accent, for gradients and highlights");
        color("panel", "Window and panel background");
        color("panelHeader", "Window headers and the top bar");
        color("surface", "Buttons, fields and other controls");
        color("rowHover", "Laid over a row while the mouse is on it");
        color("rowEnabled", "Behind enabled modules and selected items");
        color("selection", "The highlighted result in search");
        color("border", "Thin outlines");
        color("borderFocused", "Outlines of focused and selected things");
        color("sheenTop", "The faint shine at the top of panels");
        color("text", "Main text");
        color("textDim", "Secondary text");
        color("textFaint", "Hints and labels");
        color("shadow", "Drop shadows");
        color("screenDim", "Darkens the game behind the GUI");
        color("danger", "Errors and delete buttons");

        range("windowRadius", SHAPE, 0, 20, 1, "Corner roundness of windows");
        range("rowRadius", SHAPE, 0, 12, 1, "Corner roundness of rows");
        range("controlRadius", SHAPE, 0, 10, 1, "Corner roundness of buttons and fields");
        range("padding", SHAPE, 2, 16, 1, "Space inside windows");
        range("rowHeight", SHAPE, 16, 34, 1, "Height of a module row");
        range("rowHeightWithDescription", SHAPE, 24, 44, 1, "Height of a module row showing its description");
        range("windowWidth", SHAPE, 100, 240, 0, "Width of a category window");
        range("windowWidthWithDescription", SHAPE, 120, 280, 0, "Width of a category window with descriptions");
        range("shadowBlur", SHAPE, 0, 40, 1, "How soft shadows are");
        range("shadowOffsetY", SHAPE, 0, 16, 1, "How far shadows drop");
        range("borderWidth", SHAPE, 0, 3, 1, "Outline thickness");
        range("focusRingWidth", SHAPE, 0.5, 3, 1, "Focus outline thickness");

        range("titleSize", TYPE, 9, 18, 1, "Window titles");
        range("moduleSize", TYPE, 8, 16, 1, "Module names");
        range("descriptionSize", TYPE, 7, 13, 1, "Descriptions and fields");
        range("badgeSize", TYPE, 7, 13, 1, "Keybind badges and small labels");
        range("bodySize", TYPE, 8, 14, 1, "Buttons, menus and tabs");

        range("blurStrength", EFFECTS, 0, 20, 0, "Background blur (0 is off)");
        range("particleCount", EFFECTS, 10, 200, 0, "How many particles float around");
        range("particleSpeed", EFFECTS, 0.1, 3, 2, "How fast they move");
        info("backgroundEffect", EFFECTS, "What moves behind the windows");
        info("vignette", EFFECTS, "Darkens the screen's edges");
        info("cursorGlow", EFFECTS, "A soft glow follows the mouse inside windows");
        info("performanceMode", EFFECTS, "Turns off blur, shadows, particles and the cursor glow");

        range("guiScale", CLICKGUI, 1, 4, 2, "Size of the client GUI. Separate from Minecraft's GUI scale, which only changes the game HUD");
        info("showDescriptions", CLICKGUI, "Show a line of description under each module");
        info("showKeybinds", CLICKGUI, "Show keybind badges on module rows");
        info("categoryIcons", CLICKGUI, "Show icons in window headers");
        info("windowSnapping", CLICKGUI, "Windows snap to each other and a grid");
        info("fitAllModules", CLICKGUI, "Show every module at once: long lists split into columns and windows arrange themselves");
        range("snapGrid", CLICKGUI, 2, 32, 0, "Grid size for snapping");
        range("snapDistance", CLICKGUI, 0, 20, 0, "How close a window must be to snap");
        range("headerHeight", CLICKGUI, 18, 34, 0, "Height of window headers");
        range("topBarHeight", CLICKGUI, 20, 36, 0, "Height of the top bar");
        range("windowSlide", CLICKGUI, 0, 30, 0, "How far windows slide in when opening");
        range("hoverNudge", CLICKGUI, 0, 6, 1, "How far module names move on hover");

        range("animationSpeed", ANIMATION, 0, 2, 2, "0 turns animations off");
        range("hoverTime", ANIMATION, 0, 0.5, 2, "Hover fade, in seconds");
        range("openTime", ANIMATION, 0, 1, 2, "GUI open fade");
        range("closeTime", ANIMATION, 0, 1, 2, "GUI close fade");
        range("fadeTime", ANIMATION, 0, 0.6, 2, "General fades");
        range("layerTime", ANIMATION, 0, 0.6, 2, "Menus and popups");
        range("pageTime", ANIMATION, 0, 0.6, 2, "Switching tabs");
        range("staggerGap", ANIMATION, 0, 0.15, 3, "Delay between windows popping in");
        range("rowStagger", ANIMATION, 0, 0.1, 3, "Delay between rows when expanding");
        range("rippleTime", ANIMATION, 0, 1, 2, "Click ripple");
        range("glowPulseTime", ANIMATION, 0, 1, 2, "Glow when a module turns on");
        range("flashTime", ANIMATION, 0, 2, 2, "Highlight after jumping to something");
        range("tooltipDelay", ANIMATION, 0, 2, 2, "Wait before a tooltip shows");
        range("tooltipTime", ANIMATION, 0, 0.5, 2, "Tooltip fade");
        range("toastTime", ANIMATION, 0.5, 6, 1, "How long toasts stay");
        range("toastFadeTime", ANIMATION, 0, 1, 2, "Toast fade");

        range("searchWidth", LAYOUT, 280, 640, 0, "Width of the search bar");
        range("searchResultHeight", LAYOUT, 20, 40, 0, "Height of a search result");
        range("searchVisibleResults", LAYOUT, 3, 14, 0, "Results shown before scrolling");
        range("searchTop", LAYOUT, 0.05, 0.5, 2, "How far down the screen the search bar sits");
        range("searchHistorySize", LAYOUT, 0, 20, 0, "Recent searches to remember");
        range("toastHeight", LAYOUT, 18, 34, 0, "Height of a toast");
        range("toastBottom", LAYOUT, 4, 80, 0, "Toasts' distance from the bottom");
        range("configsWidth", LAYOUT, 320, 600, 0, "Width of the Configs panel");
        range("pageSlide", LAYOUT, 0, 30, 0, "How far pages slide when switching tabs");

        info("sounds", SOUNDS, "Soft clicks when you open the GUI, toggle things and drag sliders");
        range("soundVolume", SOUNDS, 0, 1, 2, "How loud the GUI sounds are");

        range("scrollStep", SCROLLING, 8, 80, 0, "Scroll distance per wheel step");
        range("scrollbarWidth", SCROLLING, 1, 6, 1, "Scrollbar thickness");
        range("scrollbarHideDelay", SCROLLING, 0, 3, 1, "Seconds before the scrollbar fades");
        range("scrollFadeSize", SCROLLING, 0, 30, 0, "Fade at the top and bottom of lists");
    }

    private static void color(String field, String description) {
        COLOR_INFO.put(field, description);
    }

    private static void range(String field, String group, double min, double max, int decimals, String description) {
        RANGES.put(field, new Range(group, min, max, decimals, description));
    }

    private static void info(String field, String group, String description) {
        RANGES.put(field, new Range(group, 0, 0, 0, description));
    }

    private ThemeTokens() {}

    /** A theme color. The GUI can't animate theme colors, so their pickers have no rainbow option. */
    public static final class ThemeColorSetting extends ColorSetting {
        ThemeColorSetting(String name, String description, SettingColor defaultValue, Consumer<SettingColor> onChanged) {
            super(name, description, defaultValue, onChanged, null, null);
        }
    }

    /** An editor's settings for the live theme, plus a way to refresh them after the theme changes elsewhere. */
    public static final class Editor {
        public final Settings settings = new Settings();
        private final Map<Setting<?>, Field> fields = new LinkedHashMap<>();
        private boolean syncing;

        private Editor() {}

        /** Shows the theme's current values (after a preset, import or reset). */
        public void sync() {
            syncing = true;
            Theme t = ThemeManager.get();
            fields.forEach((s, f) -> {
                try {
                    Object v = f.get(t);
                    if (s instanceof ColorSetting cs) cs.get().set((Color) v);
                    else if (s instanceof EnumSetting<?> es) setEnum(es, (int) v);
                    else if (s instanceof IntSetting is) is.set((Integer) v);
                    else if (s instanceof DoubleSetting ds) ds.set((Double) v);
                    else if (s instanceof BoolSetting bs) bs.set((Boolean) v);
                } catch (IllegalAccessException ignored) {}
            });
            syncing = false;
        }

        @SuppressWarnings("unchecked")
        private static void setEnum(EnumSetting<?> s, int ordinal) {
            Background[] values = Background.values();
            ((EnumSetting<Background>) s).set(values[Math.max(0, Math.min(values.length - 1, ordinal))]);
        }

        private void write(Field f, Object value) {
            if (syncing) return;
            try {
                Theme t = ThemeManager.get();
                if (value instanceof Color c) ((Color) f.get(t)).set(c);
                else if (value instanceof Background b) f.setInt(t, b.ordinal());
                else f.set(t, value);
                ThemeManager.changed();
            } catch (IllegalAccessException e) {
                GundiClient.LOG.error("Could not set theme value {}", f.getName(), e);
            }
        }
    }

    /** Builds settings for every theme value, grouped. Only the Colors group starts expanded. */
    public static Editor editor() {
        Editor editor = new Editor();
        editor.syncing = true; // building sets each control to the current value; that isn't a change
        Theme defaults = new Theme(), current = ThemeManager.get();
        Map<String, SettingGroup> groups = new LinkedHashMap<>();
        for (String g : GROUP_ORDER) groups.put(g, null);
        Set<String> seen = new HashSet<>();

        for (Field f : Theme.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !seen.add(f.getName())) continue;

            try {
                Setting<?> s = build(editor, f, defaults, current);
                if (s == null) continue;

                String group = groupOf(f);
                SettingGroup sg = groups.get(group);
                if (sg == null) {
                    sg = editor.settings.createGroup(group);
                    sg.sectionExpanded = group.equals(COLORS);
                    groups.put(group, sg);
                }
                sg.add(s);
                editor.fields.put(s, f);
            } catch (IllegalAccessException e) {
                GundiClient.LOG.error("Could not read theme value {}", f.getName(), e);
            }
        }

        editor.syncing = false;
        return editor;
    }

    private static String groupOf(Field f) {
        if (f.getType() == Color.class) return COLORS;
        Range r = RANGES.get(f.getName());
        return r != null ? r.group : OTHER;
    }

    private static Setting<?> build(Editor editor, Field f, Theme defaults, Theme current) throws IllegalAccessException {
        String name = kebab(f.getName());
        Range r = RANGES.get(f.getName());
        Class<?> type = f.getType();

        if (type == Color.class) {
            Color def = (Color) f.get(defaults), now = (Color) f.get(current);
            ColorSetting s = new ThemeColorSetting(name, COLOR_INFO.getOrDefault(f.getName(), "A theme color"),
                new SettingColor(def.r, def.g, def.b, def.a), c -> editor.write(f, c));
            s.get().set(now);
            return s;
        }

        String description = r != null ? r.description : "A theme value";

        if (f.getName().equals("backgroundEffect")) {
            EnumSetting<Background> s = new EnumSetting.Builder<Background>()
                .name(name)
                .description("What moves behind the windows")
                .defaultValue(Background.values()[f.getInt(defaults)])
                .onChanged(b -> editor.write(f, b))
                .build();
            Editor.setEnum(s, f.getInt(current));
            return s;
        }

        if (type == boolean.class) {
            BoolSetting s = new BoolSetting.Builder()
                .name(name).description(description)
                .defaultValue(f.getBoolean(defaults))
                .onChanged(v -> editor.write(f, v))
                .build();
            s.set(f.getBoolean(current));
            return s;
        }

        if (type == int.class) {
            int def = f.getInt(defaults);
            int min = r != null ? (int) r.min : 0, max = r != null ? (int) r.max : Math.max(10, def * 3);
            IntSetting s = new IntSetting.Builder()
                .name(name).description(description)
                .defaultValue(def).range(min, max).sliderRange(min, max)
                .onChanged(v -> editor.write(f, v))
                .build();
            s.set(f.getInt(current));
            return s;
        }

        if (type == double.class) {
            double def = f.getDouble(defaults);
            double min = r != null ? r.min : 0, max = r != null ? r.max : Math.max(1, def * 3);
            DoubleSetting s = new DoubleSetting.Builder()
                .name(name).description(description)
                .defaultValue(def).range(min, max).sliderRange(min, max)
                .decimalPlaces(r != null ? r.decimals : 2)
                .onChanged(v -> editor.write(f, v))
                .build();
            s.set(f.getDouble(current));
            return s;
        }

        return null;
    }

    /** {@code rowHeightWithDescription} → {@code row-height-with-description}, {@code accent2} → {@code accent-2}. */
    private static String kebab(String camel) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            boolean boundary = i > 0 && (Character.isUpperCase(c) || (Character.isDigit(c) && !Character.isDigit(camel.charAt(i - 1))));
            if (boundary) sb.append('-');
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
