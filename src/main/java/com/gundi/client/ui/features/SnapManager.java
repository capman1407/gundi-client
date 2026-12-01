package com.gundi.client.ui.features;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;

import java.util.List;

/**
 * Snaps a dragged window to other windows' edges and the screen edges, or to a grid when no edge is close.
 * Remembers which edges snapped so thin guide lines can show while dragging.
 */
public final class SnapManager {
    private static final double GUIDE_WIDTH = 1;
    private static final int GUIDE_ALPHA = 140;

    private double snappedX, snappedY;
    private double guideX = Double.NaN, guideY = Double.NaN;
    private final AnimatedFloat guideXAlpha, guideYAlpha;
    private double lastGuideX, lastGuideY;
    private final Color guideColor = new Color();

    public SnapManager() {
        double t = ThemeManager.get().fadeTime;
        guideXAlpha = AnimatedFloat.tween(t, Easing.OUT_CUBIC, 0);
        guideYAlpha = AnimatedFloat.tween(t, Easing.OUT_CUBIC, 0);
    }

    /**
     * Works out where a window should go.
     * @param free true to skip snapping (Shift held, or snapping turned off)
     */
    public void snap(Component window, double rawX, double rawY, List<? extends Component> others, double screenW, double screenH, boolean free) {
        Theme t = ThemeManager.get();
        double w = window.width, h = window.height;

        guideX = guideY = Double.NaN;

        if (free) {
            snappedX = rawX;
            snappedY = rawY;
        } else {
            double dist = t.snapDistance;
            double bestX = Double.NaN, bestDX = dist, bestY = Double.NaN, bestDY = dist;

            // Screen edges
            double[] screenXs = {0, screenW};
            for (double edge : screenXs) {
                for (double candidate : new double[]{edge, edge - w}) {
                    double d = Math.abs(rawX - candidate);
                    if (d < bestDX) { bestDX = d; bestX = candidate; }
                }
            }
            double[] screenYs = {0, screenH};
            for (double edge : screenYs) {
                for (double candidate : new double[]{edge, edge - h}) {
                    double d = Math.abs(rawY - candidate);
                    if (d < bestDY) { bestDY = d; bestY = candidate; }
                }
            }

            // Other windows: line up left/right edges and top/bottom edges, touching or aligned.
            for (Component o : others) {
                if (o == window || !o.visible) continue;

                double[] xs = {o.x, o.x + o.width, o.x - w, o.x + o.width - w};
                double[] xGuides = {o.x, o.x + o.width, o.x, o.x + o.width};
                for (int i = 0; i < xs.length; i++) {
                    double d = Math.abs(rawX - xs[i]);
                    if (d < bestDX) { bestDX = d; bestX = xs[i]; guideX = xGuides[i]; }
                }

                double[] ys = {o.y, o.y + o.height, o.y - h, o.y + o.height - h};
                double[] yGuides = {o.y, o.y + o.height, o.y, o.y + o.height};
                for (int i = 0; i < ys.length; i++) {
                    double d = Math.abs(rawY - ys[i]);
                    if (d < bestDY) { bestDY = d; bestY = ys[i]; guideY = yGuides[i]; }
                }
            }

            double grid = t.snapGrid;
            snappedX = !Double.isNaN(bestX) ? bestX : Math.round(rawX / grid) * grid;
            snappedY = !Double.isNaN(bestY) ? bestY : Math.round(rawY / grid) * grid;

            // A guide only for snaps to another window, not the screen edge or grid.
            if (Double.isNaN(bestX)) guideX = Double.NaN;
            if (Double.isNaN(bestY)) guideY = Double.NaN;
        }

        // Keep the whole window reachable.
        snappedX = Math.max(0, Math.min(screenW - w, snappedX));
        snappedY = Math.max(0, Math.min(screenH - Math.min(h, 24), snappedY));
    }

    public double x() {
        return snappedX;
    }

    public double y() {
        return snappedY;
    }

    /** Hides the guides, for when the drag ends. */
    public void endDrag() {
        guideX = guideY = Double.NaN;
    }

    /** Thin accent lines across the screen where an edge snapped; they fade out when the snap ends. */
    public void renderGuides(UiRenderer r, double delta, double screenW, double screenH) {
        if (!Double.isNaN(guideX)) lastGuideX = guideX;
        if (!Double.isNaN(guideY)) lastGuideY = guideY;

        double ax = guideXAlpha.update(delta, Double.isNaN(guideX) ? 0 : 1);
        double ay = guideYAlpha.update(delta, Double.isNaN(guideY) ? 0 : 1);
        if (ax <= 0 && ay <= 0) return;

        Color accent = ThemeManager.get().accent;
        if (ax > 0) {
            guideColor.set(accent.r, accent.g, accent.b, (int) (GUIDE_ALPHA * ax));
            r.line(lastGuideX, 0, lastGuideX, screenH, GUIDE_WIDTH, guideColor);
        }
        if (ay > 0) {
            guideColor.set(accent.r, accent.g, accent.b, (int) (GUIDE_ALPHA * ay));
            r.line(0, lastGuideY, screenW, lastGuideY, GUIDE_WIDTH, guideColor);
        }
    }
}
