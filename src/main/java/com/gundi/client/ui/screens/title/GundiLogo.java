/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import com.gundi.client.GundiClient;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;

/**
 * The GUNDI wordmark and the version text, shared by the loading screen and the title screen. Animated on the
 * shared clock ({@link GundiBackground#now()}) so both screens draw them identically.
 */
public final class GundiLogo {
    public static final double SIZE = 46, SUB_SIZE = 9;
    private static final String NAME = "GUNDI", SUB = "CLIENT";
    private static final double SUB_SPACING = 4, LINE_W = 46;

    private static final Color from = new Color(), to = new Color(), tmp = new Color(), clear = new Color();
    private static final Paint paint = new Paint();

    private GundiLogo() {}

    /** Height of the wordmark plus the "CLIENT" line, in UI units. */
    public static double height(UiRenderer r) {
        return r.lineHeight(SIZE, UiFontWeight.SEMIBOLD) + 2 + r.lineHeight(SUB_SIZE, UiFontWeight.MEDIUM);
    }

    /**
     * Draws the logo centered on {@code cx} with its top at {@code top}.
     * @param lines 0 to 1: how far the thin lines beside "CLIENT" have grown
     */
    public static void draw(UiRenderer r, double cx, double top, double lines) {
        Theme t = ThemeManager.get();
        double time = GundiBackground.now();

        double nameW = r.textWidth(NAME, SIZE, UiFontWeight.SEMIBOLD);
        double nameH = r.lineHeight(SIZE, UiFontWeight.SEMIBOLD);
        double x = cx - nameW / 2;

        // A soft accent glow behind the word, breathing slowly.
        double pulse = 0.5 + 0.5 * Math.sin(time * 1.4);
        tmp.set(t.accent.r, t.accent.g, t.accent.b, (int) (60 + 40 * pulse));
        r.shadow(x + nameW * 0.15, top + nameH * 0.3, nameW * 0.7, nameH * 0.4, nameH * 0.2, nameH * 1.6, 0, 0, tmp);

        // The gradient's two ends trade places slowly, so the word shimmers.
        double s = 0.5 + 0.5 * Math.sin(time * 0.9);
        lerp(t.accent2, Color.WHITE, 0.35 * s, from);
        lerp(t.accent, t.accent2, s, to);
        r.textGradient(NAME, x, top, SIZE, UiFontWeight.SEMIBOLD, from, to);

        // "CLIENT", letter-spaced, between two thin lines.
        double subY = top + nameH + 2;
        double subW = 0;
        for (int i = 0; i < SUB.length(); i++) subW += r.textWidth(SUB.substring(i, i + 1), SUB_SIZE, UiFontWeight.MEDIUM) + (i > 0 ? SUB_SPACING : 0);

        double sx = cx - subW / 2;
        for (int i = 0; i < SUB.length(); i++) {
            sx += r.text(SUB.substring(i, i + 1), sx, subY, SUB_SIZE, UiFontWeight.MEDIUM, t.textDim) + SUB_SPACING;
        }

        if (lines > 0) {
            double lineY = subY + r.lineHeight(SUB_SIZE, UiFontWeight.MEDIUM) / 2;
            double lineW = LINE_W * lines;
            clear.set(t.accent.r, t.accent.g, t.accent.b, 0);
            r.rect(cx - subW / 2 - 10 - lineW, lineY - 0.5, lineW, 1, 0.5, paint.horizontal(clear, t.accent2));
            r.rect(cx + subW / 2 + 10, lineY - 0.5, lineW, 1, 0.5, paint.horizontal(t.accent2, clear));
        }
    }

    /** "Gundi Client vX" and the Minecraft version, bottom-left. */
    public static void drawVersion(UiRenderer r, double h) {
        Theme t = ThemeManager.get();
        double pad = 10, small = 8.5, body = 9.5;
        double lh = r.lineHeight(body, UiFontWeight.MEDIUM), slh = r.lineHeight(small, UiFontWeight.REGULAR);

        double y = h - pad - slh - lh - 1;
        double x = pad;
        x += r.textGradient(GundiClient.NAME, x, y, body, UiFontWeight.SEMIBOLD, t.accent2, t.accent);
        r.text("  v" + GundiClient.VERSION.display(), x, y, body, UiFontWeight.MEDIUM, t.text);

        boolean demo = MinecraftClient.getInstance().isDemo();
        r.text("Minecraft " + SharedConstants.getGameVersion().name() + (demo ? " Demo" : ""), pad, y + lh + 1, small, UiFontWeight.REGULAR, t.textFaint);
    }

    static void lerp(Color a, Color b, double t, Color out) {
        out.set(
            (int) Math.round(a.r + (b.r - a.r) * t),
            (int) Math.round(a.g + (b.g - a.g) * t),
            (int) Math.round(a.b + (b.b - a.b) * t),
            (int) Math.round(a.a + (b.a - a.a) * t)
        );
    }
}
