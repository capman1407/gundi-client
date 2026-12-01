package com.gundi.client.ui.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.utils.render.color.Color;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Theme presets: the built-in looks (Gundi Glass, Midnight, Sakura, Ocean, Mono) and any the user saves, which are
 * kept in {@code <game dir>/gundi-client/gui/theme-presets.json}. Applying a preset changes how the GUI looks but
 * leaves preferences like performance mode and animation speed alone (see {@link ThemeTokens#BEHAVIOR}).
 */
public final class ThemePresets {
    private static final File FILE = new File(new File(GundiClient.FOLDER, "gui"), "theme-presets.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Predicate<Field> LOOK = f -> !ThemeTokens.BEHAVIOR.contains(f.getName());

    public record Preset(String name, Theme theme, boolean builtIn) {}

    private static final List<Preset> BUILT_IN = List.of(
        new Preset("Gundi Glass", new Theme(), true),
        builtIn("Midnight", t -> {
            set(t.accent, 88, 101, 242, 255);
            set(t.accent2, 130, 150, 255, 255);
            set(t.panel, 10, 12, 24, 190);
            set(t.panelHeader, 16, 19, 36, 210);
            set(t.surface, 30, 34, 58, 230);
            set(t.rowEnabled, 88, 101, 242, 46);
            set(t.borderFocused, 88, 101, 242, 128);
            set(t.textDim, 150, 160, 190, 255);
            set(t.textFaint, 95, 104, 135, 255);
            set(t.screenDim, 0, 0, 10, 110);
        }),
        builtIn("Sakura", t -> {
            set(t.accent, 232, 107, 168, 255);
            set(t.accent2, 255, 163, 207, 255);
            set(t.panel, 30, 18, 26, 178);
            set(t.panelHeader, 40, 24, 34, 204);
            set(t.surface, 60, 38, 52, 230);
            set(t.rowEnabled, 232, 107, 168, 46);
            set(t.borderFocused, 232, 107, 168, 128);
            set(t.textDim, 190, 160, 178, 255);
            set(t.textFaint, 135, 105, 122, 255);
        }),
        builtIn("Ocean", t -> {
            set(t.accent, 34, 150, 230, 255);
            set(t.accent2, 92, 225, 230, 255);
            set(t.panel, 12, 24, 34, 178);
            set(t.panelHeader, 16, 32, 46, 204);
            set(t.surface, 30, 52, 70, 230);
            set(t.rowEnabled, 34, 150, 230, 46);
            set(t.borderFocused, 34, 150, 230, 128);
            set(t.textDim, 150, 178, 196, 255);
            set(t.textFaint, 96, 122, 140, 255);
        }),
        builtIn("Mono", t -> {
            set(t.accent, 120, 120, 130, 255);
            set(t.accent2, 225, 225, 232, 255);
            set(t.panel, 18, 18, 20, 190);
            set(t.panelHeader, 26, 26, 28, 210);
            set(t.surface, 44, 44, 48, 230);
            set(t.rowEnabled, 255, 255, 255, 28);
            set(t.borderFocused, 255, 255, 255, 110);
            set(t.textDim, 165, 165, 170, 255);
            set(t.textFaint, 110, 110, 115, 255);
        })
    );

    private static List<Preset> custom;

    private ThemePresets() {}

    private static Preset builtIn(String name, Consumer<Theme> edit) {
        Theme t = new Theme();
        edit.accept(t);
        t.selection = Theme.selectionFor(t.rowEnabled);
        return new Preset(name, t, true);
    }

    private static void set(Color c, int r, int g, int b, int a) {
        c.set(r, g, b, a);
    }

    /** Built-in presets first, then the user's. */
    public static List<Preset> all() {
        load();
        List<Preset> list = new ArrayList<>(BUILT_IN);
        list.addAll(custom);
        return Collections.unmodifiableList(list);
    }

    /** How many presets there are, without building a list. */
    public static int count() {
        load();
        return BUILT_IN.size() + custom.size();
    }

    public static void apply(Preset preset) {
        applyLook(preset.theme);
    }

    /** Copies how {@code theme} looks into the live theme, keeping the user's preferences. */
    public static void applyLook(Theme theme) {
        ThemeManager.copy(theme, ThemeManager.get(), LOOK);
        ThemeManager.apply();
        ThemeManager.save();
    }

    /** Whether the live theme looks exactly like this preset. */
    public static boolean matches(Preset preset) {
        Theme live = ThemeManager.get();
        for (Field f : Theme.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !LOOK.test(f)) continue;
            try {
                Object a = f.get(live), b = f.get(preset.theme);
                if (a instanceof Color ca && b instanceof Color cb) {
                    if (ca.r != cb.r || ca.g != cb.g || ca.b != cb.b || ca.a != cb.a) return false;
                } else if (!a.equals(b)) return false;
            } catch (IllegalAccessException e) {
                return false;
            }
        }
        return true;
    }

    /** Saves the live theme as a new preset named "Custom N". */
    public static Preset saveCurrent() {
        load();
        int n = 1;
        while (exists("Custom " + n)) n++;
        Preset p = new Preset("Custom " + n, ThemeManager.copyOf(ThemeManager.get()), false);
        custom.add(p);
        save();
        return p;
    }

    public static void delete(Preset preset) {
        load();
        if (!preset.builtIn && custom.remove(preset)) save();
    }

    private static boolean exists(String name) {
        for (Preset p : all()) if (p.name.equalsIgnoreCase(name)) return true;
        return false;
    }

    // Storage

    private static void save() {
        JsonObject json = new JsonObject();
        for (Preset p : custom) json.add(p.name, ThemeManager.toJson(p.theme));

        try {
            FILE.getParentFile().mkdirs();
            Files.writeString(FILE.toPath(), GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not save theme presets", e);
        }
    }

    private static void load() {
        if (custom != null) return;
        custom = new ArrayList<>();
        if (!FILE.exists()) return;

        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                custom.add(new Preset(e.getKey(), ThemeManager.parse(e.getValue().getAsJsonObject(), new Theme()), false));
            }
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read theme presets", e);
        }
    }
}
