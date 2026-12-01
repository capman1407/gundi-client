package com.gundi.client.ui.features.search;

import com.gundi.client.settings.Setting;
import com.gundi.client.settings.SettingGroup;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.utils.Utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Everything the search bar can find: modules (also by their aliases, if Config's search-module-aliases is on), and
 * every setting of every module. Built when search opens.
 */
public final class SearchIndex {
    private static final String SEPARATOR = " · ";
    private static final String[] NO_ALIASES = new String[0];
    /** Settings rank a little below modules that match as well. */
    private static final int SETTING_PENALTY = 12;
    /** A module found by an alias ranks a little below one found by its own name. */
    private static final int ALIAS_PENALTY = 6;

    /** One thing that can be found. */
    public static final class Entry {
        public final Module module;
        /** Null for a module entry. */
        public final Setting<?> setting;
        public final String name;
        /** Shown after the name: the category for a module, "Module · Group" for a setting. */
        public final String detail;
        /** Other names the module is found by (empty for settings), as titles. */
        final String[] aliases;

        Entry(Module module, Setting<?> setting, String name, String detail, String[] aliases) {
            this.module = module;
            this.setting = setting;
            this.name = name;
            this.detail = detail;
            this.aliases = aliases;
        }
    }

    /** A match. The shown name is split into runs; odd-numbered runs are the matched letters. */
    public static final class Result {
        public final Entry entry;
        public final int score;
        public final String[] runs;

        Result(Entry entry, int score, String[] runs) {
            this.entry = entry;
            this.score = score;
            this.runs = runs;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private int[] positions = new int[32], aliasPositions = new int[32];

    public SearchIndex(Collection<Module> modules) {
        boolean useAliases = Config.get() != null && Config.get().moduleAliases.get();

        for (Module m : modules) {
            String[] aliases = NO_ALIASES;
            if (useAliases && m.aliases.length > 0) {
                aliases = new String[m.aliases.length];
                for (int i = 0; i < aliases.length; i++) aliases[i] = Utils.nameToTitle(m.aliases[i]);
            }
            entries.add(new Entry(m, null, m.title, m.category.name, aliases));

            for (SettingGroup group : m.settings) {
                String detail = m.title + SEPARATOR + group.name;
                for (Setting<?> s : group) entries.add(new Entry(m, s, s.title, detail, NO_ALIASES));
            }
        }
    }

    /** Fills {@code out} with the best matches for {@code query}, best first. */
    public void search(String query, List<Result> out, int limit) {
        out.clear();
        String q = FuzzyMatch.normalize(query);
        if (q.isEmpty()) return;
        if (positions.length < q.length()) {
            positions = new int[q.length()];
            aliasPositions = new int[q.length()];
        }

        for (Entry e : entries) {
            int score = FuzzyMatch.score(e.name, q, positions);
            String shown = e.name;

            // A module is also found by its aliases. The best one shows in brackets: "Bow Spam (Auto Bow)".
            for (String alias : e.aliases) {
                int aliasScore = FuzzyMatch.score(alias, q, aliasPositions);
                if (!FuzzyMatch.matched(aliasScore)) continue;
                aliasScore -= ALIAS_PENALTY;
                if (FuzzyMatch.matched(score) && aliasScore <= score) continue;

                score = aliasScore;
                shown = e.name + " (" + alias + ")";
                int offset = e.name.length() + 2;
                for (int k = 0; k < q.length(); k++) positions[k] = aliasPositions[k] + offset;
            }

            if (!FuzzyMatch.matched(score)) continue;
            if (e.setting != null) score -= SETTING_PENALTY;

            // Keep only the best `limit`, sorted, without sorting everything.
            if (out.size() >= limit && score <= out.get(out.size() - 1).score) continue;
            Result r = new Result(e, score, runs(shown, positions, q.length()));

            int at = out.size();
            while (at > 0 && out.get(at - 1).score < score) at--;
            out.add(at, r);
            if (out.size() > limit) out.remove(out.size() - 1);
        }
    }

    /** Splits the text into alternating unmatched and matched runs, starting with an unmatched one (maybe empty). */
    private static String[] runs(String text, int[] positions, int count) {
        List<String> runs = new ArrayList<>();
        int p = 0, i = 0;

        while (i < text.length()) {
            int start = i;
            while (i < text.length() && (p >= count || positions[p] != i)) i++;
            runs.add(text.substring(start, i));
            if (i >= text.length()) break;

            start = i;
            while (i < text.length() && p < count && positions[p] == i) {
                i++;
                p++;
            }
            runs.add(text.substring(start, i));
        }

        return runs.toArray(new String[0]);
    }
}
