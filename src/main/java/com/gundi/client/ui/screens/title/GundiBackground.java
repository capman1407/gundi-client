/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.util.Util;

import java.util.Random;

/**
 * The animated backdrop shared by the loading screen and the title screen: a deep gradient, drifting accent blobs
 * that lean toward the mouse, twinkling dots and a vignette.
 *
 * <p>It runs on a global clock ({@link #now()}), not per-screen time, so two screens drawing it at once (the loading
 * screen fading out over the title screen) draw exactly the same picture and the handover can't be seen.
 */
public final class GundiBackground {
    /** Base color, also used for the vanilla splash fill so the first frames (before our shaders exist) match. */
    public static final int BASE_RGB = 0x0A0910;

    private static final int DOTS = 90;
    private static final double[] DX = new double[DOTS], DY = new double[DOTS], DS = new double[DOTS], DP = new double[DOTS];

    static {
        Random random = new Random(7);
        for (int i = 0; i < DOTS; i++) {
            DX[i] = random.nextDouble();
            DY[i] = random.nextDouble();
            DS[i] = 0.3 + random.nextDouble() * 0.7;
            DP[i] = random.nextDouble() * Math.PI * 2;
        }
    }

    private final Paint paint = new Paint();
    private final Color c1 = new Color(), c2 = new Color(), c3 = new Color(), c4 = new Color(), clear = new Color(0, 0, 0, 0);

    /** Seconds on the shared clock. */
    public static double now() {
        return Util.getMeasuringTimeNano() / 1e9;
    }

    public void render(UiRenderer r, double w, double h, double mouseX, double mouseY) {
        Theme t = ThemeManager.get();
        double time = now();

        // Base: near-black, tinted toward the accent in two corners.
        tint(t.accent, 0.10, 10, 9, 16, c1);
        tint(t.accent2, 0.06, 12, 10, 20, c2);
        tint(t.accent, 0.14, 9, 8, 15, c3);
        c4.set(7, 7, 11, 255);
        r.rect(0, 0, w, h, 0, paint.corners(c1, c2, c3, c4));

        // Parallax: blobs lean a little toward the mouse.
        double mx = mouseX < 0 ? 0 : (mouseX / w - 0.5), my = mouseY < 0 ? 0 : (mouseY / h - 0.5);

        double size = Math.max(w, h) * 0.5;
        for (int i = 0; i < 4; i++) {
            double a = time * (0.05 + i * 0.017) * Math.PI * 2 + i * 1.7;
            double depth = 0.02 + i * 0.012;
            double cx = w * (0.2 + 0.2 * i) + Math.cos(a) * w * 0.16 + mx * w * depth;
            double cy = h * (0.3 + 0.13 * (i % 3)) + Math.sin(a * 1.27) * h * 0.18 + my * h * depth;

            Color base = i % 2 == 0 ? t.accent : t.accent2;
            c1.set(base.r, base.g, base.b, i == 1 ? 46 : 38);
            // A shadow with a huge blur is a cheap, perfectly soft circle.
            r.shadow(cx - size / 4, cy - size / 4, size / 2, size / 2, size / 4, size * 0.9, 0, 0, c1);
        }

        // Slowly rising, twinkling dots.
        for (int i = 0; i < DOTS; i++) {
            double y = (DY[i] - time * 0.008 * DS[i]) % 1;
            if (y < 0) y += 1;
            double x = DX[i] + Math.sin(time * 0.3 + DP[i]) * 0.004 + mx * 0.01 * DS[i];
            double twinkle = 0.5 + 0.5 * Math.sin(time * (0.8 + DS[i]) + DP[i]);
            c1.set(255, 255, 255, (int) (20 + 70 * twinkle * DS[i]));
            r.circle(x * w, y * h, 0.5 + DS[i] * 0.8, c1);
        }

        // Vignette.
        c2.set(0, 0, 0, 150);
        double sx = w * 0.22, sy = h * 0.25;
        r.rect(0, 0, w, sy, 0, paint.vertical(c2, clear));
        r.rect(0, h - sy, w, sy, 0, paint.vertical(clear, c2));
        r.rect(0, 0, sx, h, 0, paint.horizontal(c2, clear));
        r.rect(w - sx, 0, sx, h, 0, paint.horizontal(clear, c2));
    }

    private static void tint(Color accent, double amount, int r, int g, int b, Color out) {
        out.set(
            (int) (r + (accent.r - r) * amount),
            (int) (g + (accent.g - g) * amount),
            (int) (b + (accent.b - b) * amount),
            255
        );
    }
}
