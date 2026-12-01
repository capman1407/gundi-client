package com.gundi.client.ui.screens.hud;

import com.gundi.client.systems.hud.HudElement;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;

import java.util.Collection;

/**
 * Snapping for dragged HUD elements. A box (the selection's bounds) snaps to the screen's edges and center lines,
 * and lines up with other elements' edges and centers. Works in framebuffer pixels, like the HUD itself.
 * Thin accent guides show what it snapped to.
 */
final class HudSnap {
    private static final double GUIDE_W = 1;

    private double snappedX, snappedY;
    /** The line each axis snapped to, in framebuffer pixels, or NaN. */
    private double guideX = Double.NaN, guideY = Double.NaN;
    private double shownGuideX, shownGuideY;
    private final Tween alphaX = new Tween(0), alphaY = new Tween(0);
    private final Color color = new Color();

    double x() {
        return snappedX;
    }

    double y() {
        return snappedY;
    }

    /**
     * Snaps a w × h box whose unsnapped top-left is at (rawX, rawY). {@code others} are what it can line up with
     * (not the ones being dragged). With {@code free}, it just stays inside the screen.
     */
    void snap(double rawX, double rawY, double w, double h, Collection<HudElement> others, double screenW, double screenH,
              double border, double range, boolean free) {
        double bestX = rawX, bestY = rawY, distX = range + 1, distY = range + 1;
        double lineX = Double.NaN, lineY = Double.NaN;

        if (!free) {
            // Screen edges and center.
            double[] xs = {border, screenW - border - w, screenW / 2 - w / 2};
            double[] xLines = {border, screenW - border, screenW / 2};
            for (int i = 0; i < xs.length; i++) {
                double d = Math.abs(rawX - xs[i]);
                if (d < distX) {
                    distX = d;
                    bestX = xs[i];
                    lineX = xLines[i];
                }
            }

            double[] ys = {border, screenH - border - h, screenH / 2 - h / 2};
            double[] yLines = {border, screenH - border, screenH / 2};
            for (int i = 0; i < ys.length; i++) {
                double d = Math.abs(rawY - ys[i]);
                if (d < distY) {
                    distY = d;
                    bestY = ys[i];
                    lineY = yLines[i];
                }
            }

            // Other elements: same left, same right, touching either side, or same center.
            for (HudElement e : others) {
                double ex = e.getX(), ey = e.getY(), ew = e.getWidth(), eh = e.getHeight();

                double[] cx = {ex, ex + ew - w, ex + ew, ex - w, ex + ew / 2 - w / 2};
                double[] cxLines = {ex, ex + ew, ex + ew, ex, ex + ew / 2};
                for (int i = 0; i < cx.length; i++) {
                    double d = Math.abs(rawX - cx[i]);
                    if (d < distX) {
                        distX = d;
                        bestX = cx[i];
                        lineX = cxLines[i];
                    }
                }

                double[] cy = {ey, ey + eh - h, ey + eh, ey - h, ey + eh / 2 - h / 2};
                double[] cyLines = {ey, ey + eh, ey + eh, ey, ey + eh / 2};
                for (int i = 0; i < cy.length; i++) {
                    double d = Math.abs(rawY - cy[i]);
                    if (d < distY) {
                        distY = d;
                        bestY = cy[i];
                        lineY = cyLines[i];
                    }
                }
            }
        }

        if (distX > range) {
            bestX = rawX;
            lineX = Double.NaN;
        }
        if (distY > range) {
            bestY = rawY;
            lineY = Double.NaN;
        }

        snappedX = Math.max(border, Math.min(screenW - border - w, bestX));
        snappedY = Math.max(border, Math.min(screenH - border - h, bestY));
        setGuides(lineX, lineY);
    }

    /** Hides the guides (they fade out). */
    void end() {
        setGuides(Double.NaN, Double.NaN);
    }

    private void setGuides(double lx, double ly) {
        Theme t = ThemeManager.get();
        if (!Double.isNaN(lx)) shownGuideX = lx;
        if (!Double.isNaN(ly)) shownGuideY = ly;

        if (Double.isNaN(lx) != Double.isNaN(guideX)) alphaX.start(Double.isNaN(lx) ? 0 : 1, t.fadeTime, Easing.OUT_CUBIC);
        if (Double.isNaN(ly) != Double.isNaN(guideY)) alphaY.start(Double.isNaN(ly) ? 0 : 1, t.fadeTime, Easing.OUT_CUBIC);
        guideX = lx;
        guideY = ly;
    }

    /** Draws the guides, converting framebuffer pixels to UI units with {@code scale}. */
    void render(UiRenderer r, double delta, double scale, double uiW, double uiH) {
        alphaX.update(delta);
        alphaY.update(delta);
        Color accent = ThemeManager.get().accent2;

        if (alphaX.get() > 0) {
            color.set(accent.r, accent.g, accent.b, (int) (200 * alphaX.get()));
            r.rect(shownGuideX / scale - GUIDE_W / 2, 0, GUIDE_W, uiH, 0, color);
        }
        if (alphaY.get() > 0) {
            color.set(accent.r, accent.g, accent.b, (int) (200 * alphaY.get()));
            r.rect(0, shownGuideY / scale - GUIDE_W / 2, uiW, GUIDE_W, 0, color);
        }
    }
}
