package com.gundi.client.ui.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.ui.anim.AnimSpeed;
import com.gundi.client.utils.render.color.Color;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Holds the active {@link Theme} and saves it as JSON in {@code <game dir>/gundi-client/gui/theme.json}.
 * Colors are written as {@code #RRGGBBAA}. Missing or broken values keep their defaults, so old files keep working.
 */
public final class ThemeManager {
    private static final File FILE = new File(new File(GundiClient.FOLDER, "gui"), "theme.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Theme theme;

    private ThemeManager() {}

    /** The active theme, loaded from disk the first time. */
    public static Theme get() {
        if (theme == null) {
            theme = load();
            apply();
        }
        return theme;
    }

    /** Pushes theme values that live elsewhere (like the animation speed) to where they're used. Call after edits. */
    public static void apply() {
        AnimSpeed.set(get().animationSpeed);
    }

    public static void save() {
        try {
            FILE.getParentFile().mkdirs();
            Files.writeString(FILE.toPath(), GSON.toJson(toJson(get())), StandardCharsets.UTF_8);
        } catch (IOException e) {
            GundiClient.LOG.error("Could not save GUI theme", e);
        }
    }

    /** Puts every value back to the default (in place, so nothing holding the theme's colors goes stale). */
    public static void reset() {
        copy(new Theme(), get(), field -> true);
        apply();
        save();
    }

    // Live editing: changes are saved shortly after they stop, not on every slider step.

    private static boolean dirty;
    private static long dirtySince;

    /** Call after changing a value; it's applied right away and saved a moment later. */
    public static void changed() {
        apply();
        dirty = true;
        dirtySince = System.currentTimeMillis();
    }

    /** Saves if there are changes that have settled for {@code afterMs} milliseconds (0 saves any change now). */
    public static void saveIfDirty(long afterMs) {
        if (dirty && System.currentTimeMillis() - dirtySince >= afterMs) {
            dirty = false;
            save();
        }
    }

    /** Copies the fields {@code which} accepts from one theme to another. Colors are copied into the existing objects. */
    public static void copy(Theme from, Theme to, java.util.function.Predicate<Field> which) {
        for (Field field : Theme.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !which.test(field)) continue;

            try {
                if (field.getType() == Color.class) ((Color) field.get(to)).set((Color) field.get(from));
                else field.set(to, field.get(from));
            } catch (IllegalAccessException ignored) {}
        }
    }

    /** A copy of a theme. */
    public static Theme copyOf(Theme from) {
        Theme t = new Theme();
        copy(from, t, field -> true);
        return t;
    }

    /** Reads a theme from JSON on top of {@code base} (anything missing keeps base's value). */
    public static Theme parse(JsonObject json, Theme base) {
        Theme t = copyOf(base);
        fromJson(t, json);
        return t;
    }

    private static Theme load() {
        Theme loaded = new Theme();
        if (!FILE.exists()) return loaded;

        try {
            JsonElement json = JsonParser.parseString(Files.readString(FILE.toPath(), StandardCharsets.UTF_8));
            if (json.isJsonObject()) fromJson(loaded, json.getAsJsonObject());
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read GUI theme, using defaults", e);
        }

        return loaded;
    }

    // Reflection keeps the JSON in sync with Theme automatically: add a field there and it's saved.

    public static JsonObject toJson(Theme theme) {
        JsonObject json = new JsonObject();

        for (Field field : Theme.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;

            try {
                Object value = field.get(theme);
                if (value instanceof Color c) json.addProperty(field.getName(), toHex(c));
                else if (value instanceof Number n) json.addProperty(field.getName(), n);
                else if (value instanceof Boolean b) json.addProperty(field.getName(), b);
            } catch (IllegalAccessException ignored) {}
        }

        return json;
    }

    public static void fromJson(Theme theme, JsonObject json) {
        for (Field field : Theme.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !json.has(field.getName())) continue;

            try {
                JsonElement value = json.get(field.getName());
                Class<?> type = field.getType();

                if (type == Color.class) {
                    Color parsed = fromHex(value.getAsString());
                    if (parsed != null) field.set(theme, parsed);
                }
                else if (type == double.class) field.setDouble(theme, value.getAsDouble());
                else if (type == int.class) field.setInt(theme, value.getAsInt());
                else if (type == boolean.class) field.setBoolean(theme, value.getAsBoolean());
            } catch (Exception e) {
                GundiClient.LOG.warn("Ignoring bad theme value '{}'", field.getName());
            }
        }

        // Saved before the selection color existed: match it to the theme's enabled-row color, like the presets do.
        if (!json.has("selection")) theme.selection = Theme.selectionFor(theme.rowEnabled);
    }

    public static String toHex(Color c) {
        return String.format("#%02X%02X%02X%02X", c.r, c.g, c.b, c.a);
    }

    /** Parses {@code #RRGGBB} or {@code #RRGGBBAA}. Returns null if it isn't one. */
    public static Color fromHex(String hex) {
        if (hex == null) return null;
        String s = hex.startsWith("#") ? hex.substring(1) : hex;
        if (s.length() != 6 && s.length() != 8) return null;

        try {
            long v = Long.parseLong(s, 16);
            if (s.length() == 6) return new Color((int) (v >> 16) & 255, (int) (v >> 8) & 255, (int) v & 255, 255);
            return new Color((int) (v >> 24) & 255, (int) (v >> 16) & 255, (int) (v >> 8) & 255, (int) v & 255);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
