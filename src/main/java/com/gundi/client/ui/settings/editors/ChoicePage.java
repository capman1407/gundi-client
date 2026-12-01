package com.gundi.client.ui.settings.editors;

import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.features.search.FuzzyMatch;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.TextBlock;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A searchable list of choices on a settings panel page. In a multi-pick page each entry has a check and clicking
 * adds or removes it; what's selected is pinned at the top (as it was when the list was last rebuilt, so rows don't
 * jump while you click). A single-pick page selects one entry and calls {@code pick}.
 *
 * <p>Long lists (blocks, items) show the best {@link #MAX_ROWS} matches; searching narrows them down.
 */
public class ChoicePage<T> extends Column {
    private static final int MAX_ROWS = 150;
    private static final int DETAIL_PENALTY = 8;

    private final Choices<T> choices;
    private final Collection<T> selected;
    private final Runnable changed;
    private final Supplier<T> current;
    private final Consumer<T> pick;

    private final TextField search;
    private final Column rows = new Column();
    private final TextBlock more = new TextBlock(this::moreText);
    private int hidden, matches;
    private List<T> lastMatches = List.of();
    private int[] positions = new int[32];

    private ChoicePage(Choices<T> choices, Collection<T> selected, Runnable changed, Supplier<T> current, Consumer<T> pick) {
        this.choices = choices;
        this.selected = selected;
        this.changed = changed;
        this.current = current;
        this.pick = pick;
        this.spacing = 4;
        rows.spacing = 0;

        search = add(new TextField(""));
        search.placeholder = "Search " + choices.title.toLowerCase() + "…";
        search.onChange = text -> rebuild();

        if (selected != null) {
            add(new ButtonRow()
                .button(() -> "Select all matches", () -> {
                    selected.addAll(lastMatches);
                    changed.run();
                }, "Select everything the search finds")
                .button(() -> "Clear", () -> {
                    selected.clear();
                    changed.run();
                    rebuild();
                }, "Deselect everything"));
        }

        add(rows);
        add(more);
        rebuild();
    }

    /** Pick many: clicking adds to or removes from {@code selected}, then {@code changed} runs. */
    public static <T> ChoicePage<T> multi(Choices<T> choices, Collection<T> selected, Runnable changed) {
        return new ChoicePage<>(choices, selected, changed, null, null);
    }

    /** Pick one: the current choice is checked; clicking another calls {@code pick}. */
    public static <T> ChoicePage<T> single(Choices<T> choices, Supplier<T> current, Consumer<T> pick) {
        return new ChoicePage<>(choices, null, null, current, pick);
    }

    private boolean isSelected(T value) {
        return selected != null ? selected.contains(value) : Objects.equals(current.get(), value);
    }

    private void click(T value) {
        if (selected != null) {
            if (!selected.remove(value)) selected.add(value);
            changed.run();
        } else {
            pick.accept(value);
        }
    }

    private record Scored<T>(T value, String name, int score) {}

    private void rebuild() {
        String q = FuzzyMatch.normalize(search.getText());
        if (positions.length < q.length()) positions = new int[q.length()];

        List<Scored<T>> found = new ArrayList<>();
        for (T value : choices.all()) {
            String name = choices.name(value);
            int score = 0;
            if (!q.isEmpty()) {
                score = FuzzyMatch.score(name, q, positions);
                int other = FuzzyMatch.score(choices.searchText(value), q, positions);
                if (FuzzyMatch.matched(other)) other -= DETAIL_PENALTY;
                if (!FuzzyMatch.matched(score) || (FuzzyMatch.matched(other) && other > score)) score = other;
                if (!FuzzyMatch.matched(score)) continue;
            }
            found.add(new Scored<>(value, name, score));
        }

        // Best match first; without a search, by name. What's selected comes first either way.
        Comparator<Scored<T>> order = q.isEmpty()
            ? Comparator.comparing(s -> s.name.toLowerCase(Locale.ROOT))
            : Comparator.<Scored<T>>comparingInt(s -> -s.score).thenComparing(s -> s.name.toLowerCase(Locale.ROOT));
        found.sort(Comparator.<Scored<T>>comparingInt(s -> isSelected(s.value) ? 0 : 1).thenComparing(order));

        lastMatches = new ArrayList<>(found.size());
        for (Scored<T> s : found) lastMatches.add(s.value);

        rows.clear();
        boolean icons = choices.hasIcons();
        int shown = Math.min(found.size(), MAX_ROWS);
        for (int i = 0; i < shown; i++) {
            T value = found.get(i).value;
            rows.add(new ChoiceRow(found.get(i).name, choices.detail(value), choices.icon(value), icons, () -> isSelected(value), () -> click(value)));
        }
        matches = found.size();
        hidden = found.size() - shown;
    }

    private String moreText() {
        if (matches == 0) return "Nothing matches.";
        if (hidden > 0) return hidden + " more. Search to narrow it down.";
        return "";
    }
}
