package com.gundi.client.ui.features;

import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;

import java.util.Random;

/**
 * What's drawn behind the ClickGUI windows: the blurred, dimmed world, then (per the theme) slowly drifting accent
 * blobs or floating particles that link up near the mouse, and a soft vignette. Everything fades in with the screen.
 */
public final class BackgroundEffects {
    public static final int NONE = 0, GRADIENT = 1, PARTICLES = 2;

    // Gradient blobs: three soft circles drifting on slow, out-of-step loops.
    private static final int BLOBS = 3;
    private static final double BLOB_SIZE = 0.55, BLOB_ALPHA = 0.16, BLOB_DRIFT = 0.18;
    private static final double[] BLOB_SPEED = {0.11, 0.08, 0.06};
    private static final double[] BLOB_PHASE = {0, 2.1, 4.2};

    // Particles
    private static final int MAX_PARTICLES = 200;
    private static final double PARTICLE_RADIUS = 1.1, PARTICLE_SPEED = 14, LINK_DISTANCE = 64, MOUSE_DISTANCE = 140;
    private static final int PARTICLE_ALPHA = 70, LINK_ALPHA = 60;

    private static final double VIGNETTE_SIZE = 0.2;
    private static final int VIGNETTE_ALPHA = 110;

    private final double[] px = new double[MAX_PARTICLES], py = new double[MAX_PARTICLES];
    private final double[] vx = new double[MAX_PARTICLES], vy = new double[MAX_PARTICLES];
    private final int[] nearMouse = new int[MAX_PARTICLES];
    private boolean seeded;
    private double seededW, seededH;
    private double time;

    private final Paint paint = new Paint();
    private final Color color = new Color(), clear = new Color(0, 0, 0, 0), dark = new Color();

    /** Call inside the screen's open/close fade; this doesn't fade on its own. */
    public void render(UiRenderer r, double delta, double w, double h, double mouseX, double mouseY) {
        Theme t = ThemeManager.get();
        time += delta;

        // Blurred world (glass over the whole screen), then the dim layer.
        r.glass(0, 0, w, h, 0, Color.WHITE);
        r.rect(0, 0, w, h, 0, t.screenDim);

        switch (t.effectiveBackground()) {
            case GRADIENT -> blobs(r, t, w, h);
            case PARTICLES -> particles(r, t, delta, w, h, mouseX, mouseY);
            default -> {}
        }

        if (t.vignette) vignette(r, w, h);
    }

    private void blobs(UiRenderer r, Theme t, double w, double h) {
        double size = Math.max(w, h) * BLOB_SIZE;

        for (int i = 0; i < BLOBS; i++) {
            double a = time * BLOB_SPEED[i] * Math.PI * 2 + BLOB_PHASE[i];
            double cx = w * (0.25 + 0.25 * i) + Math.cos(a) * w * BLOB_DRIFT;
            double cy = h * (0.35 + 0.15 * i) + Math.sin(a * 1.3) * h * BLOB_DRIFT;

            Color base = i == 1 ? t.accent : t.accent2;
            color.set(base.r, base.g, base.b, (int) (255 * BLOB_ALPHA));
            // A shadow with a huge blur is a cheap, perfectly soft circle.
            r.shadow(cx - size / 4, cy - size / 4, size / 2, size / 2, size / 4, size * 0.9, 0, 0, color);
        }
    }

    private void particles(UiRenderer r, Theme t, double delta, double w, double h, double mouseX, double mouseY) {
        int count = Math.max(0, Math.min(MAX_PARTICLES, t.particleCount));
        if (!seeded || seededW != w || seededH != h) seed(w, h);

        double speed = PARTICLE_SPEED * t.particleSpeed * delta;
        int near = 0;

        color.set(255, 255, 255, PARTICLE_ALPHA);
        for (int i = 0; i < count; i++) {
            px[i] = wrap(px[i] + vx[i] * speed, w);
            py[i] = wrap(py[i] + vy[i] * speed, h);
            r.circle(px[i], py[i], PARTICLE_RADIUS, color);

            if (Math.hypot(px[i] - mouseX, py[i] - mouseY) < MOUSE_DISTANCE) nearMouse[near++] = i;
        }

        // Link only the particles near the mouse, so this stays cheap with many particles.
        Color a = t.accent2;
        for (int i = 0; i < near; i++) {
            for (int j = i + 1; j < near; j++) {
                int p = nearMouse[i], q = nearMouse[j];
                double d = Math.hypot(px[p] - px[q], py[p] - py[q]);
                if (d >= LINK_DISTANCE) continue;

                double fromMouse = Math.hypot((px[p] + px[q]) / 2 - mouseX, (py[p] + py[q]) / 2 - mouseY);
                double alpha = (1 - d / LINK_DISTANCE) * (1 - Math.min(1, fromMouse / MOUSE_DISTANCE));
                color.set(a.r, a.g, a.b, (int) (LINK_ALPHA * alpha));
                r.line(px[p], py[p], px[q], py[q], 0.6, color);
            }
        }
    }

    private void seed(double w, double h) {
        Random random = new Random(1234);
        for (int i = 0; i < MAX_PARTICLES; i++) {
            px[i] = random.nextDouble() * w;
            py[i] = random.nextDouble() * h;
            double angle = random.nextDouble() * Math.PI * 2;
            double s = 0.4 + random.nextDouble() * 0.6;
            vx[i] = Math.cos(angle) * s;
            vy[i] = Math.sin(angle) * s;
        }
        seeded = true;
        seededW = w;
        seededH = h;
    }

    private void vignette(UiRenderer r, double w, double h) {
        dark.set(0, 0, 0, VIGNETTE_ALPHA);
        double sx = w * VIGNETTE_SIZE, sy = h * VIGNETTE_SIZE;

        r.rect(0, 0, w, sy, 0, paint.vertical(dark, clear));
        r.rect(0, h - sy, w, sy, 0, paint.vertical(clear, dark));
        r.rect(0, 0, sx, h, 0, paint.horizontal(dark, clear));
        r.rect(w - sx, 0, sx, h, 0, paint.horizontal(clear, dark));
    }

    private static double wrap(double v, double max) {
        if (v < 0) return v + max;
        if (v > max) return v - max;
        return v;
    }
}
