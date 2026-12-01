package com.gundi.client.ui.render;

import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.utils.render.color.Color;

/**
 * UI icons drawn from SDF shapes, so they stay sharp at every size and need no image files.
 * Each icon fills a {@code size} × {@code size} box with its top-left at (x, y). Stroke widths scale with the size.
 */
public final class UiIcons {
    private static final double STROKE = 0.11;

    // Palette dot colors (fixed; the palette icon shows "colors", not the theme)
    private static final Color RED = new Color(255, 99, 99), YELLOW = new Color(255, 204, 77);
    private static final Color GREEN = new Color(94, 214, 130), BLUE = new Color(92, 156, 255);

    private UiIcons() {}

    public static void search(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.ring(x + size * 0.42, y + size * 0.42, size * 0.3, t, color);
        r.line(x + size * 0.66, y + size * 0.66, x + size * 0.86, y + size * 0.86, t * 1.15, color);
    }

    public static void close(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE, a = size * 0.24, b = size * 0.76;
        r.line(x + a, y + a, x + b, y + b, t, color);
        r.line(x + b, y + a, x + a, y + b, t, color);
    }

    /** A circular arrow: "reset to default". */
    public static void reset(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE, c = size * 0.5, rad = size * 0.32;
        r.arc(x + c, y + c, rad + t / 2, t, -60, 290, color);

        // Arrowhead at the start of the arc (top right), pointing back along it.
        double a = Math.toRadians(-60), ex = x + c + Math.cos(a) * rad, ey = y + c + Math.sin(a) * rad;
        r.line(ex, ey, ex - size * 0.2, ey - size * 0.02, t, color);
        r.line(ex, ey, ex + size * 0.02, ey - size * 0.2, t, color);
    }

    /** A bin: "delete". */
    public static void trash(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.line(x + size * 0.2, y + size * 0.27, x + size * 0.8, y + size * 0.27, t, color);
        r.line(x + size * 0.4, y + size * 0.17, x + size * 0.6, y + size * 0.17, t, color);
        r.outline(x + size * 0.28, y + size * 0.34, size * 0.44, size * 0.5, size * 0.07, t, color);
        r.line(x + size * 0.43, y + size * 0.45, x + size * 0.43, y + size * 0.72, t * 0.8, color);
        r.line(x + size * 0.57, y + size * 0.45, x + size * 0.57, y + size * 0.72, t * 0.8, color);
    }

    public static void plus(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE, a = size * 0.22, b = size * 0.78, m = size * 0.5;
        r.line(x + a, y + m, x + b, y + m, t, color);
        r.line(x + m, y + a, x + m, y + b, t, color);
    }

    public static void check(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE * 1.1;
        r.line(x + size * 0.2, y + size * 0.53, x + size * 0.42, y + size * 0.74, t, color);
        r.line(x + size * 0.42, y + size * 0.74, x + size * 0.8, y + size * 0.3, t, color);
    }

    /** A chevron pointing right, rotated by {@code degrees} (90 points down). */
    public static void chevron(UiRenderer r, double x, double y, double size, double degrees, Color color) {
        double t = size * STROKE, c = size * 0.5;
        double rad = Math.toRadians(degrees), cos = Math.cos(rad), sin = Math.sin(rad);

        // Points of a '>' around the center, then rotated.
        double ax = -0.12, ay = -0.26, bx = 0.14, by = 0, cx = -0.12, cy = 0.26;
        r.line(x + c + rx(ax, ay, cos, sin) * size, y + c + ry(ax, ay, cos, sin) * size,
               x + c + rx(bx, by, cos, sin) * size, y + c + ry(bx, by, cos, sin) * size, t, color);
        r.line(x + c + rx(bx, by, cos, sin) * size, y + c + ry(bx, by, cos, sin) * size,
               x + c + rx(cx, cy, cos, sin) * size, y + c + ry(cx, cy, cos, sin) * size, t, color);
    }

    public static void star(UiRenderer r, double x, double y, double size, Color color) {
        r.star(x + size * 0.5, y + size * 0.53, size * 0.46, 0.45, color);
    }

    public static void gear(UiRenderer r, double x, double y, double size, Color color) {
        double cx = x + size * 0.5, cy = y + size * 0.5;
        double t = size * 0.13;

        // Eight teeth as short thick lines pointing outward.
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i, cos = Math.cos(a), sin = Math.sin(a);
            r.line(cx + cos * size * 0.3, cy + sin * size * 0.3, cx + cos * size * 0.4, cy + sin * size * 0.4, t, color);
        }

        r.ring(cx, cy, size * 0.33, size * 0.15, color);
    }

    public static void keyboard(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * 0.08;
        double bx = x + size * 0.08, by = y + size * 0.24, bw = size * 0.84, bh = size * 0.52;
        r.outline(bx, by, bw, bh, size * 0.1, t, color);

        // Two rows of keys and a space bar.
        double key = size * 0.09, gap = size * 0.16;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                r.rect(bx + size * 0.14 + col * gap, by + size * 0.12 + row * size * 0.13, key, key, key * 0.3, color);
            }
        }
        r.rect(bx + size * 0.24, by + size * 0.37, size * 0.36, key, key * 0.5, color);
    }

    public static void palette(UiRenderer r, double x, double y, double size, Color color) {
        double cx = x + size * 0.5, cy = y + size * 0.5;
        r.circle(cx, cy, size * 0.42, color);

        double dot = size * 0.075, d = size * 0.22;
        r.circle(cx - d, cy - d * 0.25, dot, RED);
        r.circle(cx - d * 0.3, cy - d, dot, YELLOW);
        r.circle(cx + d * 0.6, cy - d * 0.8, dot, GREEN);
        r.circle(cx + d, cy + d * 0.1, dot, BLUE);
    }

    public static void folder(UiRenderer r, double x, double y, double size, Color color) {
        double rad = size * 0.08;
        r.rect(x + size * 0.1, y + size * 0.22, size * 0.36, size * 0.2, rad, rad, 0, 0, solidPaint(color));
        r.rect(x + size * 0.1, y + size * 0.32, size * 0.8, size * 0.48, rad, color);
    }

    // Category icons. Drawn as shapes (not item stacks) so they fade, clip and layer like everything else.

    /** The icon for a module category, by name. Unknown categories get their first letter. */
    public static void category(UiRenderer r, String name, double x, double y, double size, Color color) {
        switch (name) {
            case "Combat" -> sword(r, x, y, size, color);
            case "Player" -> person(r, x, y, size, color);
            case "Movement" -> fastForward(r, x, y, size, color);
            case "Render" -> eye(r, x, y, size, color);
            case "World" -> globe(r, x, y, size, color);
            case "Misc" -> dots(r, x, y, size, color);
            case "Favorites" -> star(r, x, y, size, color);
            default -> letter(r, name, x, y, size, color);
        }
    }

    public static void sword(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.line(x + size * 0.3, y + size * 0.7, x + size * 0.82, y + size * 0.18, t * 1.2, color); // blade
        r.line(x + size * 0.2, y + size * 0.5, x + size * 0.5, y + size * 0.8, t, color);        // guard
        r.line(x + size * 0.32, y + size * 0.68, x + size * 0.16, y + size * 0.84, t * 1.2, color); // grip
    }

    public static void person(UiRenderer r, double x, double y, double size, Color color) {
        r.circle(x + size * 0.5, y + size * 0.32, size * 0.17, color);
        double bw = size * 0.6, bh = size * 0.3;
        r.rect(x + (size - bw) / 2, y + size * 0.58, bw, bh, bw / 2, bw / 2, size * 0.06, size * 0.06, solidPaint(color));
    }

    public static void fastForward(UiRenderer r, double x, double y, double size, Color color) {
        chevron(r, x - size * 0.14, y, size, 0, color);
        chevron(r, x + size * 0.14, y, size, 0, color);
    }

    public static void eye(UiRenderer r, double x, double y, double size, Color color) {
        double w = size * 0.8, h = size * 0.46;
        r.outline(x + (size - w) / 2, y + (size - h) / 2, w, h, h / 2, size * 0.09, color);
        r.circle(x + size * 0.5, y + size * 0.5, size * 0.12, color);
    }

    public static void globe(UiRenderer r, double x, double y, double size, Color color) {
        double c = size * 0.5, rad = size * 0.38, t = size * 0.08;
        r.ring(x + c, y + c, rad, t, color);
        r.line(x + c - rad, y + c, x + c + rad, y + c, t * 0.9, color);
        double w = rad * 0.9;
        r.outline(x + c - w / 2, y + c - rad, w, rad * 2, w / 2, t * 0.9, color);
    }

    public static void dots(UiRenderer r, double x, double y, double size, Color color) {
        double rad = size * 0.09, c = y + size * 0.5;
        r.circle(x + size * 0.22, c, rad, color);
        r.circle(x + size * 0.5, c, rad, color);
        r.circle(x + size * 0.78, c, rad, color);
    }

    /** A radio button: a ring, with a dot in it when {@code on}. */
    public static void radio(UiRenderer r, double x, double y, double size, Color color, boolean on) {
        double c = size * 0.5;
        r.ring(x + c, y + c, size * 0.36, size * STROKE, color);
        if (on) r.circle(x + c, y + c, size * 0.18, color);
    }

    /** Two overlapping sheets: "copy". */
    public static void copy(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.outline(x + size * 0.34, y + size * 0.16, size * 0.46, size * 0.52, size * 0.08, t, color);
        r.line(x + size * 0.2, y + size * 0.32, x + size * 0.2, y + size * 0.84, t, color);
        r.line(x + size * 0.2, y + size * 0.84, x + size * 0.62, y + size * 0.84, t, color);
    }

    /** A clipboard: "paste". */
    public static void paste(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.outline(x + size * 0.2, y + size * 0.22, size * 0.6, size * 0.64, size * 0.08, t, color);
        r.rect(x + size * 0.36, y + size * 0.13, size * 0.28, size * 0.16, size * 0.05, color);
        r.line(x + size * 0.34, y + size * 0.5, x + size * 0.66, y + size * 0.5, t * 0.8, color);
        r.line(x + size * 0.34, y + size * 0.66, x + size * 0.58, y + size * 0.66, t * 0.8, color);
    }

    /** A pencil: "edit". */
    public static void pencil(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        // The body, drawn as two parallel lines and closed at the top end.
        r.line(x + size * 0.26, y + size * 0.62, x + size * 0.64, y + size * 0.24, t, color);
        r.line(x + size * 0.38, y + size * 0.74, x + size * 0.76, y + size * 0.36, t, color);
        r.line(x + size * 0.64, y + size * 0.24, x + size * 0.76, y + size * 0.36, t, color);
        // The tip.
        r.line(x + size * 0.26, y + size * 0.62, x + size * 0.2, y + size * 0.8, t, color);
        r.line(x + size * 0.38, y + size * 0.74, x + size * 0.2, y + size * 0.8, t, color);
    }

    /** A triangle pointing right: "play". */
    public static void play(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        double l = x + size * 0.3, rt = x + size * 0.76, top = y + size * 0.22, bottom = y + size * 0.78, mid = y + size * 0.5;
        r.line(l, top, l, bottom, t, color);
        r.line(l, top, rt, mid, t, color);
        r.line(l, bottom, rt, mid, t, color);
        // Filled with a few more lines so it reads as solid at small sizes.
        for (double f = 0.25; f < 1; f += 0.25) {
            double fx = l + (rt - l) * f * 0.8;
            double h = (bottom - top) / 2 * (1 - f * 0.8);
            r.line(fx, mid - h, fx, mid + h, t, color);
        }
    }

    public static void pause(UiRenderer r, double x, double y, double size, Color color) {
        double w = size * 0.16;
        r.rect(x + size * 0.28, y + size * 0.22, w, size * 0.56, w / 3, color);
        r.rect(x + size * 0.56, y + size * 0.22, w, size * 0.56, w / 3, color);
    }

    public static void stop(UiRenderer r, double x, double y, double size, Color color) {
        r.rect(x + size * 0.26, y + size * 0.26, size * 0.48, size * 0.48, size * 0.08, color);
    }

    /** An arrow pointing left: "back". */
    public static void back(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.line(x + size * 0.22, y + size * 0.5, x + size * 0.8, y + size * 0.5, t, color);
        r.line(x + size * 0.22, y + size * 0.5, x + size * 0.46, y + size * 0.26, t, color);
        r.line(x + size * 0.22, y + size * 0.5, x + size * 0.46, y + size * 0.74, t, color);
    }

    /** A question mark in a circle: "help". */
    public static void help(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE * 0.9;
        r.ring(x + size * 0.5, y + size * 0.5, size * 0.4, t, color);
        r.arc(x + size * 0.5, y + size * 0.4, size * 0.13 + t / 2, t, 180, 250, color);
        r.line(x + size * 0.55, y + size * 0.5, x + size * 0.5, y + size * 0.6, t, color);
        r.circle(x + size * 0.5, y + size * 0.73, t * 0.75, color);
    }

    /** A speaker with a sound wave: "listen" (preview). */
    public static void speaker(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.rect(x + size * 0.16, y + size * 0.4, size * 0.16, size * 0.2, size * 0.03, color);
        r.line(x + size * 0.3, y + size * 0.42, x + size * 0.5, y + size * 0.24, t, color);
        r.line(x + size * 0.3, y + size * 0.58, x + size * 0.5, y + size * 0.76, t, color);
        r.line(x + size * 0.5, y + size * 0.24, x + size * 0.5, y + size * 0.76, t, color);
        r.arc(x + size * 0.56, y + size * 0.5, size * 0.22, t, -50, 100, color);
    }

    /** A paper-plane style arrow pointing up-right: "go to". */
    public static void navigate(UiRenderer r, double x, double y, double size, Color color) {
        double t = size * STROKE;
        r.line(x + size * 0.24, y + size * 0.76, x + size * 0.76, y + size * 0.24, t, color);
        r.line(x + size * 0.76, y + size * 0.24, x + size * 0.42, y + size * 0.24, t, color);
        r.line(x + size * 0.76, y + size * 0.24, x + size * 0.76, y + size * 0.58, t, color);
    }

    private static void letter(UiRenderer r, String name, double x, double y, double size, Color color) {
        String s = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        double fs = size * 0.8;
        double w = r.textWidth(s, fs, UiFontWeight.SEMIBOLD);
        double h = r.lineHeight(fs, UiFontWeight.SEMIBOLD);
        r.text(s, x + (size - w) / 2, y + (size - h) / 2, fs, UiFontWeight.SEMIBOLD, color);
    }

    private static final Paint PAINT = new Paint();

    private static Paint solidPaint(Color color) {
        return PAINT.solid(color);
    }

    private static double rx(double px, double py, double cos, double sin) {
        return px * cos - py * sin;
    }

    private static double ry(double px, double py, double cos, double sin) {
        return px * sin + py * cos;
    }
}
