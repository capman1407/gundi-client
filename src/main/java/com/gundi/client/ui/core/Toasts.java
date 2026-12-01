package com.gundi.client.ui.core;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.render.color.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * Small messages at the bottom of a GUI v2 screen, like "Bound KillAura to R". Each one slides up and fades in,
 * stays for a moment, then fades out. Newer toasts push older ones up.
 *
 * <p>Toasts only show on GUI v2 screens; the screen ticks and draws them.
 */
public final class Toasts {
    private static final int MAX = 4;
    private static final double PAD_X = 10, GAP = 6, RADIUS = 8, SLIDE = 10, DOT = 5;

    private static final List<Toast> toasts = new ArrayList<>();

    private Toasts() {}

    /** Shows a toast. The text is given in parts; every second part (index 1, 3, …) is highlighted. */
    public static void show(String... parts) {
        add(false, parts);
    }

    /** Shows a toast styled as an error. */
    public static void error(String... parts) {
        add(true, parts);
    }

    private static void add(boolean error, String... parts) {
        // Too many: the oldest goes away early.
        int alive = 0;
        for (Toast t : toasts) if (!t.leaving) alive++;
        for (int i = 0; i < toasts.size() && alive >= MAX; i++) {
            if (!toasts.get(i).leaving) {
                toasts.get(i).leave();
                alive--;
            }
        }

        toasts.add(new Toast(parts, error));
    }

    static void tick(double delta) {
        for (int i = toasts.size() - 1; i >= 0; i--) {
            Toast t = toasts.get(i);
            t.tick(delta);
            if (t.gone()) toasts.remove(i);
        }
    }

    static void render(UiRenderer r, double screenW, double screenH) {
        if (toasts.isEmpty()) return;
        Theme th = ThemeManager.get();

        // Newest at the bottom; each one above it gets the next slot up.
        double slot = 0;
        for (int i = toasts.size() - 1; i >= 0; i--) {
            Toast t = toasts.get(i);
            t.slot.set(slot);
            if (!t.leaving) slot++;
        }

        for (Toast t : toasts) {
            double p = t.fade.get();
            if (p <= 0) continue;

            double w = t.width(r);
            double h = th.toastHeight;
            double x = (screenW - w) / 2;
            double y = screenH - th.toastBottom - h - t.slot.get() * (h + GAP) + (1 - p) * SLIDE;

            r.pushAlpha(p);
            if (!th.performanceMode) r.shadow(x, y, w, h, RADIUS, 14, 0, 4, th.shadow);
            r.glass(x, y, w, h, RADIUS, Color.WHITE);
            r.rect(x, y, w, h, RADIUS, th.panelHeader);
            r.outline(x, y, w, h, RADIUS, th.borderWidth, t.error ? th.danger : th.border);

            r.circle(x + PAD_X + DOT / 2, y + h / 2, DOT / 2, t.error ? th.danger : th.accent2);

            double size = th.bodySize;
            double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
            double tx = x + PAD_X + DOT + 6, ty = y + (h - lh) / 2;
            for (int i = 0; i < t.parts.length; i++) {
                boolean highlight = i % 2 == 1;
                tx += r.text(t.parts[i], tx, ty, size, highlight ? UiFontWeight.SEMIBOLD : UiFontWeight.MEDIUM, highlight ? th.text : th.textDim);
            }
            r.popAlpha();
        }

        r.flush();
    }

    private static final class Toast {
        final String[] parts;
        final boolean error;
        final Tween fade = new Tween(0);
        final AnimatedFloat slot = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);
        double age;
        boolean leaving;
        private double width = -1;

        Toast(String[] parts, boolean error) {
            this.parts = parts;
            this.error = error;
            fade.start(1, ThemeManager.get().toastFadeTime, Easing.OUT_CUBIC);
        }

        double width(UiRenderer r) {
            if (width < 0) {
                Theme th = ThemeManager.get();
                double w = PAD_X * 2 + DOT + 6;
                for (int i = 0; i < parts.length; i++) w += r.textWidth(parts[i], th.bodySize, i % 2 == 1 ? UiFontWeight.SEMIBOLD : UiFontWeight.MEDIUM);
                width = w;
            }
            return width;
        }

        void tick(double delta) {
            age += delta;
            fade.update(delta);
            slot.update(delta);
            if (!leaving && age >= ThemeManager.get().toastTime) leave();
        }

        void leave() {
            leaving = true;
            fade.start(0, ThemeManager.get().toastFadeTime, Easing.IN_CUBIC);
        }

        boolean gone() {
            return leaving && fade.isDone();
        }
    }
}
