package com.gundi.client.ui.features;

import com.gundi.client.ui.components.CategoryWindow;

import java.util.ArrayList;
import java.util.List;

/**
 * The ClickGUI's "fit all" view: lays the category windows out so every module is visible without scrolling.
 *
 * <p>Long lists are split into several columns inside their window. Windows sit side by side in up to
 * {@link #MAX_SHELVES} rows ("shelves"). If that still doesn't fit, rows and text shrink a little at a time, down to
 * {@link #MIN_DENSITY}. The first arrangement that fits (largest text, fewest shelves) wins. If none does, the
 * smallest one is used and windows that still don't fit scroll as usual.
 */
public final class FitLayout {
    private static final double MIN_DENSITY = 0.7, DENSITY_STEP = 0.05;
    private static final int MAX_SHELVES = 3;

    private FitLayout() {}

    /** One window's size in an arrangement being tried. */
    private record Slot(CategoryWindow window, int columns, double width) {}

    /** Fits the windows into the area (x, y, w, h), {@code gap} apart, and tells each window where it goes. */
    public static void apply(List<CategoryWindow> windows, double x, double y, double w, double h, double gap) {
        List<List<Slot>> best = null;
        double bestDensity = MIN_DENSITY, bestShelfH = h;

        search:
        for (double d = 1; d >= MIN_DENSITY - 1e-9; d -= DENSITY_STEP) {
            for (int k = 1; k <= MAX_SHELVES; k++) {
                double shelfH = (h - (k - 1) * gap) / k;
                List<List<Slot>> shelves = arrange(windows, d, shelfH, w, gap);
                if (shelves != null && shelves.size() <= k) {
                    best = shelves;
                    bestDensity = d;
                    bestShelfH = shelfH;
                    break search;
                }
            }
        }

        // Nothing fits: the densest, most-shelved arrangement, packed as well as it goes.
        if (best == null) {
            bestShelfH = (h - (MAX_SHELVES - 1) * gap) / MAX_SHELVES;
            best = arrange(windows, MIN_DENSITY, bestShelfH, Double.MAX_VALUE, gap);
            if (best == null) best = List.of();
            best = repack(best, w, gap);
        }

        for (int j = 0; j < best.size(); j++) {
            List<Slot> shelf = best.get(j);
            double shelfW = -gap;
            for (Slot s : shelf) shelfW += s.width + gap;

            double sx = x + Math.max(0, (w - shelfW) / 2), sy = y + j * (bestShelfH + gap);
            for (Slot s : shelf) {
                s.window.setFit(sx, sy, s.columns, bestDensity);
                sx += s.width + gap;
            }
        }
    }

    /**
     * Works out each window's columns at density {@code d} for shelves {@code shelfH} tall, then packs the windows
     * into shelves {@code w} wide, in order. Null if a window can't fit at all.
     */
    private static List<List<Slot>> arrange(List<CategoryWindow> windows, double d, double shelfH, double w, double gap) {
        List<Slot> slots = new ArrayList<>();

        for (CategoryWindow win : windows) {
            int columns = 1;
            if (win.isExpanded() && win.moduleCount() > 0) {
                int rowsFit = (int) Math.floor((shelfH - win.chromeHeight()) / win.rowHeight(d));
                if (rowsFit < 1) return null;
                columns = (win.moduleCount() + rowsFit - 1) / rowsFit;
            }

            double width = win.columnWidth(d) * columns;
            if (width > w) return null;
            slots.add(new Slot(win, columns, width));
        }

        return pack(slots, w, gap);
    }

    private static List<List<Slot>> pack(List<Slot> slots, double w, double gap) {
        List<List<Slot>> shelves = new ArrayList<>();
        List<Slot> shelf = new ArrayList<>();
        double used = 0;

        for (Slot s : slots) {
            double need = shelf.isEmpty() ? s.width : used + gap + s.width;
            if (!shelf.isEmpty() && need > w) {
                shelves.add(shelf);
                shelf = new ArrayList<>();
                need = s.width;
            }
            shelf.add(s);
            used = need;
        }
        if (!shelf.isEmpty()) shelves.add(shelf);
        return shelves;
    }

    private static List<List<Slot>> repack(List<List<Slot>> shelves, double w, double gap) {
        List<Slot> all = new ArrayList<>();
        for (List<Slot> s : shelves) all.addAll(s);
        return pack(all, w, gap);
    }
}
