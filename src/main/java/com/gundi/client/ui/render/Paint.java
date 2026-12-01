package com.gundi.client.ui.render;

import com.gundi.client.utils.render.color.Color;

/**
 * How a shape is filled: one color, a linear gradient at any angle, or a different color per corner.
 * Paints are mutable so components can keep one as a field and update it each frame without allocating.
 */
public final class Paint {
    private enum Mode { SOLID, LINEAR, CORNERS }

    private Mode mode = Mode.SOLID;
    private final Color a = new Color(255, 255, 255, 255);
    private final Color b = new Color(255, 255, 255, 255);
    private final Color c = new Color(255, 255, 255, 255);
    private final Color d = new Color(255, 255, 255, 255);

    // Linear gradient direction (unit vector), in shape space.
    private double dirX, dirY = 1;

    public Paint solid(Color color) {
        mode = Mode.SOLID;
        a.set(color);
        return this;
    }

    /**
     * A linear gradient from {@code from} to {@code to}.
     * @param angleDegrees 0 runs left to right, 90 runs top to bottom.
     */
    public Paint linear(double angleDegrees, Color from, Color to) {
        mode = Mode.LINEAR;
        a.set(from);
        b.set(to);

        double rad = Math.toRadians(angleDegrees);
        dirX = Math.cos(rad);
        dirY = Math.sin(rad);
        return this;
    }

    public Paint vertical(Color top, Color bottom) {
        return linear(90, top, bottom);
    }

    public Paint horizontal(Color left, Color right) {
        return linear(0, left, right);
    }

    public Paint corners(Color topLeft, Color topRight, Color bottomRight, Color bottomLeft) {
        mode = Mode.CORNERS;
        a.set(topLeft);
        b.set(topRight);
        c.set(bottomRight);
        d.set(bottomLeft);
        return this;
    }

    /**
     * The color at a point in the shape, where (0, 0) is its top-left corner and (1, 1) its bottom-right.
     * Points slightly outside (the anti-aliasing border) are clamped.
     */
    void colorAt(double u, double v, Color out) {
        switch (mode) {
            case SOLID -> out.set(a);
            case LINEAR -> {
                // Project onto the gradient direction; the extent makes the gradient span the shape corner to corner.
                double extent = Math.abs(dirX) * 0.5 + Math.abs(dirY) * 0.5;
                double t = ((u - 0.5) * dirX + (v - 0.5) * dirY) / extent * 0.5 + 0.5;
                lerp(a, b, clamp01(t), out);
            }
            case CORNERS -> {
                double cu = clamp01(u), cv = clamp01(v);
                out.r = bilinear(a.r, b.r, c.r, d.r, cu, cv);
                out.g = bilinear(a.g, b.g, c.g, d.g, cu, cv);
                out.b = bilinear(a.b, b.b, c.b, d.b, cu, cv);
                out.a = bilinear(a.a, b.a, c.a, d.a, cu, cv);
            }
        }
    }

    private static int bilinear(int tl, int tr, int br, int bl, double u, double v) {
        double top = tl + (tr - tl) * u;
        double bottom = bl + (br - bl) * u;
        return (int) Math.round(top + (bottom - top) * v);
    }

    static void lerp(Color from, Color to, double t, Color out) {
        out.r = (int) Math.round(from.r + (to.r - from.r) * t);
        out.g = (int) Math.round(from.g + (to.g - from.g) * t);
        out.b = (int) Math.round(from.b + (to.b - from.b) * t);
        out.a = (int) Math.round(from.a + (to.a - from.a) * t);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }
}
