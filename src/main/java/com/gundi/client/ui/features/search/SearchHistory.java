package com.gundi.client.ui.features.search;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.ui.theme.ThemeManager;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** The last few things searched for, newest first. Stored in {@code <game dir>/gundi-client/gui/search-history.json}. */
public final class SearchHistory {
    private static final File FILE = new File(new File(GundiClient.FOLDER, "gui"), "search-history.json");

    private static List<String> entries;

    private SearchHistory() {}

    public static List<String> get() {
        load();
        return entries;
    }

    public static void add(String query) {
        load();
        String q = query.strip();
        if (q.isEmpty()) return;

        entries.removeIf(e -> e.equalsIgnoreCase(q));
        entries.addFirst(q);
        int max = Math.max(0, ThemeManager.get().searchHistorySize);
        while (entries.size() > max) entries.removeLast();
        save();
    }

    public static void remove(String query) {
        load();
        if (entries.remove(query)) save();
    }

    private static void save() {
        JsonArray json = new JsonArray();
        for (String e : entries) json.add(e);

        try {
            FILE.getParentFile().mkdirs();
            Files.writeString(FILE.toPath(), json.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not save search history", e);
        }
    }

    private static void load() {
        if (entries != null) return;
        entries = new ArrayList<>();
        if (!FILE.exists()) return;

        try {
            for (JsonElement e : JsonParser.parseString(Files.readString(FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonArray()) {
                entries.add(e.getAsString());
            }
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read search history", e);
        }
    }
}
