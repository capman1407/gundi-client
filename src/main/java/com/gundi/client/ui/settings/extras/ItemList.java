package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A list that follows a collection: when items are added, removed or reordered, the rows are rebuilt. Shows a dim
 * message when the collection is empty.
 */
public class ItemList<T> extends Column {
    private final Supplier<? extends Collection<T>> items;
    private final Function<T, Component> row;
    private final String emptyText;
    private final List<T> shown = new ArrayList<>();
    private boolean built;

    public ItemList(Supplier<? extends Collection<T>> items, Function<T, Component> row, String emptyText) {
        this.items = items;
        this.row = row;
        this.emptyText = emptyText;
        this.spacing = 0;
    }

    /** Rebuilds the rows on the next layout, even if the items look the same. */
    public void refresh() {
        built = false;
    }

    @Override
    public void layout() {
        Collection<T> now = items.get();
        if (!built || changed(now)) {
            built = true;
            shown.clear();
            shown.addAll(now);
            clear();
            if (shown.isEmpty()) {
                if (emptyText != null) add(new TextBlock(emptyText));
            } else {
                for (T item : shown) add(row.apply(item));
            }
        }
        super.layout();
    }

    private boolean changed(Collection<T> now) {
        if (now.size() != shown.size()) return true;
        int i = 0;
        for (T item : now) if (!Objects.equals(item, shown.get(i++))) return true;
        return false;
    }
}
