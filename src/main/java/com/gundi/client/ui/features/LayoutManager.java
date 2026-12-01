package com.gundi.client.ui.features;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Remembers where the ClickGUI windows are. There's one layout per screen size (in UI units, so the GUI scale counts)
 * and Descriptions setting: a size the GUI hasn't been opened at gets auto-arranged, and going back to a size brings
 * its layout back. Whether each window is expanded is shared by all layouts. Named layouts the user saved are kept
 * too. Stored in {@code <game dir>/gundi-client/gui/layout.json}; windows are keyed by id (the category name).
 *
 * <p>Only layouts the user changed (dragged a window, loaded a saved layout) are written to disk. Auto-arranged ones
 * come out the same every time, so they're kept for the session only; resizing the game window doesn't fill the file.
 */
public final class LayoutManager {
    private static final File FILE = new File(new File(GundiClient.FOLDER, "gui"), "layout.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int VERSION = 2;

    /** One window's place in a layout. x and y are NaN until auto-arrange or a drag places it. */
    public static final class Position {
        public double x = Double.NaN, y = Double.NaN;
        /** The tallest the window may be, set by auto-arrange so rows don't overlap. NaN for no limit. */
        public double maxHeight = Double.NaN;

        boolean placed() {
            return !Double.isNaN(x) && !Double.isNaN(y);
        }

        Position copy() {
            Position p = new Position();
            p.x = x;
            p.y = y;
            p.maxHeight = maxHeight;
            return p;
        }
    }

    /** Where the windows are for one screen size and Descriptions setting. */
    private static final class Layout {
        /** The theme's window width this layout was arranged for. A different width arranges it again. */
        double arrangedWidth = Double.NaN;
        /** With Descriptions on, the width windows are narrowed to so they fit on fewer rows. NaN when not narrowed. */
        double narrowWidth = Double.NaN;
        /** Whether the user changed it, which is what gets it saved to disk. */
        boolean custom;
        final Map<String, Position> windows = new LinkedHashMap<>();
    }

    /** A layout the user saved by name: positions plus which windows were expanded. */
    private record Preset(Map<String, Position> windows, Map<String, Boolean> expanded, double narrowWidth) {}

    private static Map<String, Boolean> expanded;
    private static Map<String, Layout> layouts;
    private static Map<String, Preset> presets;
    /** Positions from before layouts were per screen size; the first size the GUI opens at gets them. */
    private static Map<String, Position> legacy;
    private static Layout current = new Layout();

    private LayoutManager() {}

    // Choosing the layout

    /** The layout key for a screen size (UI units) and the Descriptions setting. */
    public static String key(double screenW, double screenH, boolean descriptions) {
        return Math.round(screenW) + "x" + Math.round(screenH) + (descriptions ? " descriptions" : "");
    }

    /**
     * Switches to the layout for {@code key}. Returns true if every window should be auto-arranged: the layout is new,
     * or it was arranged for a different window width.
     */
    public static boolean use(String key, double windowWidth) {
        load();
        Layout layout = layouts.get(key);

        if (layout == null) {
            layout = new Layout();
            layouts.put(key, layout);

            if (legacy != null) {
                layout.windows.putAll(legacy);
                layout.arrangedWidth = windowWidth;
                layout.custom = true;
                legacy = null;
                current = layout;
                save();
                return false;
            }
        }

        current = layout;
        return layout.arrangedWidth != windowWidth; // NaN (never arranged) is never equal
    }

    /** Records that the current layout was just auto-arranged for a window width. */
    public static void arranged(double windowWidth, double narrowWidth) {
        current.arrangedWidth = windowWidth;
        current.narrowWidth = narrowWidth;
        current.custom = false;
        save();
    }

    // The current layout

    /** The window's place in the current layout. */
    public static Position position(String id) {
        load();
        return current.windows.computeIfAbsent(id, k -> new Position());
    }

    public static boolean isPlaced(String id) {
        load();
        Position p = current.windows.get(id);
        return p != null && p.placed();
    }

    /** The user moved a window: the layout now counts as theirs and is saved. */
    public static void moved(String id, double x, double y) {
        Position p = position(id);
        p.x = x;
        p.y = y;
        current.custom = true;
        save();
    }

    /** With Descriptions on, the width windows are narrowed to in this layout, or NaN. */
    public static double narrowWidth() {
        return current.narrowWidth;
    }

    /** Forgets every screen size's layout and which windows are expanded (saved layouts stay), for {@code .reset gui}. */
    public static void resetAll() {
        load();
        layouts.clear();
        expanded.clear();
        legacy = null;
        current = new Layout();
        save();
    }

    /** Forgets this layout's positions, so the windows get arranged automatically again. */
    public static void resetPositions() {
        load();
        current.windows.clear();
        current.arrangedWidth = Double.NaN;
        current.narrowWidth = Double.NaN;
        current.custom = false;
        save();
    }

    // Expanded windows (shared by all layouts)

    public static boolean isExpanded(String id) {
        load();
        return expanded.getOrDefault(id, true);
    }

    public static void setExpanded(String id, boolean value) {
        load();
        expanded.put(id, value);
        save();
    }

    // Named layouts

    public static List<String> presetNames() {
        load();
        return new ArrayList<>(presets.keySet());
    }

    /** Saves the current layout under the next free "Layout N" name and returns that name. */
    public static String saveAsNewPreset() {
        load();
        int n = 1;
        while (presets.containsKey("Layout " + n)) n++;
        String name = "Layout " + n;

        presets.put(name, new Preset(copy(current.windows), new LinkedHashMap<>(expanded), current.narrowWidth));
        save();
        return name;
    }

    /** Loads a saved layout into the current screen size. */
    public static void loadPreset(String name) {
        load();
        Preset preset = presets.get(name);
        if (preset == null) return;

        current.windows.clear();
        current.windows.putAll(copy(preset.windows));
        current.narrowWidth = preset.narrowWidth;
        current.custom = true;
        expanded.putAll(preset.expanded);
        save();
    }

    public static void deletePreset(String name) {
        load();
        if (presets.remove(name) != null) save();
    }

    private static Map<String, Position> copy(Map<String, Position> windows) {
        Map<String, Position> copy = new LinkedHashMap<>();
        windows.forEach((id, p) -> copy.put(id, p.copy()));
        return copy;
    }

    // Storage

    public static void save() {
        load();

        JsonObject json = new JsonObject();
        json.addProperty("version", VERSION);

        JsonObject expandedJson = new JsonObject();
        expanded.forEach(expandedJson::addProperty);
        json.add("expanded", expandedJson);

        JsonObject layoutsJson = new JsonObject();
        layouts.forEach((key, layout) -> {
            if (!layout.custom) return;
            JsonObject l = new JsonObject();
            putNumber(l, "width", layout.arrangedWidth);
            putNumber(l, "narrow", layout.narrowWidth);
            l.add("windows", windowsToJson(layout.windows));
            layoutsJson.add(key, l);
        });
        json.add("layouts", layoutsJson);

        JsonObject presetsJson = new JsonObject();
        presets.forEach((name, preset) -> {
            JsonObject p = new JsonObject();
            putNumber(p, "narrow", preset.narrowWidth);
            JsonObject e = new JsonObject();
            preset.expanded.forEach(e::addProperty);
            p.add("expanded", e);
            p.add("windows", windowsToJson(preset.windows));
            presetsJson.add(name, p);
        });
        json.add("presets", presetsJson);

        try {
            FILE.getParentFile().mkdirs();
            Files.writeString(FILE.toPath(), GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not save GUI layout", e);
        }
    }

    private static void load() {
        if (layouts != null) return;
        expanded = new LinkedHashMap<>();
        layouts = new LinkedHashMap<>();
        presets = new LinkedHashMap<>();
        if (!FILE.exists()) return;

        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (json.has("version")) readCurrent(json);
            else readOld(json);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read GUI layout, starting fresh", e);
        }
    }

    private static void readCurrent(JsonObject json) {
        if (json.has("expanded")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("expanded").entrySet()) expanded.put(e.getKey(), e.getValue().getAsBoolean());
        }

        if (json.has("layouts")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("layouts").entrySet()) {
                JsonObject l = e.getValue().getAsJsonObject();
                Layout layout = new Layout();
                layout.arrangedWidth = getNumber(l, "width");
                layout.narrowWidth = getNumber(l, "narrow");
                layout.custom = true;
                if (l.has("windows")) layout.windows.putAll(windowsFromJson(l.getAsJsonObject("windows")));
                layouts.put(e.getKey(), layout);
            }
        }

        if (json.has("presets")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("presets").entrySet()) {
                JsonObject p = e.getValue().getAsJsonObject();
                Map<String, Boolean> presetExpanded = new LinkedHashMap<>();
                if (p.has("expanded")) {
                    for (Map.Entry<String, JsonElement> x : p.getAsJsonObject("expanded").entrySet()) presetExpanded.put(x.getKey(), x.getValue().getAsBoolean());
                }
                Map<String, Position> windows = p.has("windows") ? windowsFromJson(p.getAsJsonObject("windows")) : new LinkedHashMap<>();
                presets.put(e.getKey(), new Preset(windows, presetExpanded, getNumber(p, "narrow")));
            }
        }
    }

    /** The file from before per-size layouts: {"windows": {id: {x, y, expanded}}, "presets": {name: {id: {...}}}}. */
    private static void readOld(JsonObject json) {
        if (json.has("windows")) {
            JsonObject windows = json.getAsJsonObject("windows");
            legacy = windowsFromJson(windows);
            for (Map.Entry<String, JsonElement> e : windows.entrySet()) {
                JsonObject w = e.getValue().getAsJsonObject();
                if (w.has("expanded")) expanded.put(e.getKey(), w.get("expanded").getAsBoolean());
            }
        }

        if (json.has("presets")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("presets").entrySet()) {
                JsonObject windows = e.getValue().getAsJsonObject();
                Map<String, Boolean> presetExpanded = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> w : windows.entrySet()) {
                    JsonObject o = w.getValue().getAsJsonObject();
                    if (o.has("expanded")) presetExpanded.put(w.getKey(), o.get("expanded").getAsBoolean());
                }
                presets.put(e.getKey(), new Preset(windowsFromJson(windows), presetExpanded, Double.NaN));
            }
        }
    }

    private static JsonObject windowsToJson(Map<String, Position> windows) {
        JsonObject json = new JsonObject();
        windows.forEach((id, p) -> {
            if (!p.placed()) return;
            JsonObject w = new JsonObject();
            w.addProperty("x", p.x);
            w.addProperty("y", p.y);
            putNumber(w, "maxHeight", p.maxHeight);
            json.add(id, w);
        });
        return json;
    }

    private static Map<String, Position> windowsFromJson(JsonObject json) {
        Map<String, Position> windows = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            JsonObject w = e.getValue().getAsJsonObject();
            Position p = new Position();
            p.x = getNumber(w, "x");
            p.y = getNumber(w, "y");
            p.maxHeight = getNumber(w, "maxHeight");
            if (p.placed()) windows.put(e.getKey(), p);
        }
        return windows;
    }

    private static void putNumber(JsonObject json, String name, double value) {
        if (!Double.isNaN(value)) json.addProperty(name, value);
    }

    private static double getNumber(JsonObject json, String name) {
        return json.has(name) ? json.get(name).getAsDouble() : Double.NaN;
    }
}
