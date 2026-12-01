/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud;

import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;

/** The shared look of HUD elements, taken from the current GUI v2 theme so the HUD matches the GUI. */
public final class HudStyle {
    /** Lowest alpha a card fill gets when there's no blur behind it, so it doesn't look washed out. */
    private static final int SOLID_MIN_ALPHA = 215;

    private static final Color fill = new Color();
    private static final Color clear = new Color();
    private static final Color accentA = new Color(), accentB = new Color();

    private HudStyle() {}

    public static Theme theme() {
        return ThemeManager.get();
    }

    public static double radius() {
        return Hud.get().cornerRadius();
    }

    /** Draws a card (shadow, glass or solid fill, top sheen, border) with its top-left at (x, y), in HUD units. */
    public static void card(HudRenderer hr, double x, double y, double w, double h) {
        Theme t = theme();
        UiRenderer r = hr.r;
        double rad = Math.min(radius(), Math.min(w, h) / 2);

        if (Hud.get().cardShadow() && !t.performanceMode) {
            r.shadow(x, y, w, h, rad, t.shadowBlur * 0.6, 0, t.shadowOffsetY * 0.5, t.shadow);
        }

        if (hr.glass) {
            r.glass(x, y, w, h, rad, Color.WHITE);
            r.rect(x, y, w, h, rad, t.panel);
        } else {
            fill.set(t.panel);
            fill.a = Math.max(fill.a, SOLID_MIN_ALPHA);
            r.rect(x, y, w, h, rad, fill);
        }

        clear.set(t.sheenTop.r, t.sheenTop.g, t.sheenTop.b, 0);
        r.rect(x, y, w, h * 0.5, rad, rad, 0, 0, hr.paint().vertical(t.sheenTop, clear));

        r.outline(x, y, w, h, rad, t.borderWidth, t.border);
    }

    /** A vertical accent pill (accent at the top fading to accent2 at the bottom). */
    public static void accentBar(HudRenderer hr, double x, double y, double w, double h) {
        Theme t = theme();
        hr.r.rect(x, y, w, h, w / 2, hr.paint().vertical(t.accent, t.accent2));
    }

    /**
     * The x of an element's accent bar inside a card of width {@code cardW}: {@code pad - 1} from the left edge,
     * or the same distance from the right edge when the element is {@link HudElement#mirrored() mirrored}.
     */
    public static double accentBarX(boolean mirrored, double cardW, double pad, double barW) {
        return mirrored ? cardW - (pad - 1) - barW : pad - 1;
    }

    /**
     * The two ends of a gradient that slowly slides between the theme's two accent colors.
     * Returns them in {@code out[0]} and {@code out[1]}; the arrays' colors are reused, so copy them if you keep them.
     */
    public static Color[] shiftingAccent(double time, double speed, Color[] out) {
        Theme t = theme();
        double k = speed <= 0 ? 0 : (Math.sin(time * speed * Math.PI) + 1) / 2;
        lerp(t.accent, t.accent2, k, accentA);
        lerp(t.accent2, t.accent, k, accentB);
        out[0] = accentA;
        out[1] = accentB;
        return out;
    }

    private static void lerp(Color a, Color b, double k, Color out) {
        out.set(
            (int) Math.round(a.r + (b.r - a.r) * k),
            (int) Math.round(a.g + (b.g - a.g) * k),
            (int) Math.round(a.b + (b.b - a.b) * k),
            (int) Math.round(a.a + (b.a - a.a) * k)
        );
    }
}
