package com.gundi.client.ui.anim;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs actions at set times after it starts. Used for staggering, for example windows cascading in one after another:
 * {@code timeline.stagger(windows.size(), 0.035, i -> windows.get(i).show())}.
 */
public final class Timeline {
    private final List<Entry> entries = new ArrayList<>();
    private double elapsed;
    private int next;

    /** Runs {@code action} once, {@code delay} seconds after the timeline starts. Entries must be added in time order. */
    public Timeline at(double delay, Runnable action) {
        entries.add(new Entry(delay, action));
        return this;
    }

    /** Adds {@code count} actions, {@code gap} seconds apart. */
    public Timeline stagger(int count, double gap, IndexAction action) {
        for (int i = 0; i < count; i++) {
            int index = i;
            at(i * gap, () -> action.run(index));
        }
        return this;
    }

    /** Starts over from time 0. */
    public void restart() {
        elapsed = 0;
        next = 0;
    }

    public void update(double delta) {
        elapsed += AnimSpeed.isOff() ? Double.MAX_VALUE / 2 : AnimSpeed.scale(delta);

        while (next < entries.size() && entries.get(next).delay <= elapsed) {
            entries.get(next++).action.run();
        }
    }

    public boolean isDone() {
        return next >= entries.size();
    }

    public void clear() {
        entries.clear();
        restart();
    }

    /** Delay for item {@code index} in a stagger. */
    public static double delay(int index, double gap) {
        return index * gap;
    }

    @FunctionalInterface
    public interface IndexAction {
        void run(int index);
    }

    private record Entry(double delay, Runnable action) {}
}
