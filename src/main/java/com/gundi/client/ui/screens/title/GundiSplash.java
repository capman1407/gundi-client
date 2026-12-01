/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import com.gundi.client.GundiClient;
import com.gundi.client.mixin.SplashOverlayAccessor;
import com.gundi.client.renderer.GundiRenderPipelines;
import com.gundi.client.systems.config.Config;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.Overlay;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Util;

/**
 * Gundi's loading screens, drawn after vanilla's GUI pass (from {@code GameRendererMixin.onRenderGui}):
 * <ul>
 *     <li>the startup / resource reload screen, in place of the Mojang splash: the shared background, the logo,
 *     a glowing progress bar with a status line and the version. When loading finishes and the Gundi title screen is
 *     underneath, the bar fades, the logo glides up to where the title screen's logo sits, and then the whole thing
 *     fades out over the identical title screen.</li>
 *     <li>vanilla's message screens ("Saving world", "Loading Minecraft"…): the same look with the message and an
 *     endless sliding bar.</li>
 * </ul>
 * Vanilla's splash logic stays in charge of timing; {@code SplashOverlayMixin} only blanks its drawing.
 */
public final class GundiSplash {
    private static final double BAR_W = 180, BAR_H = 3, BAR_GAP = 22, STATUS_GAP = 10, STATUS_SIZE = 9;
    private static final double INTRO_TIME = 0.6;

    private static final GundiBackground background = new GundiBackground();
    private static final Paint paint = new Paint();
    private static final Color c1 = new Color(), c2 = new Color();

    // Per-overlay state: reset whenever a new splash or message screen shows.
    private static Object shownFor;
    private static double shownAt;
    private static double shownProgress;

    private GundiSplash() {}

    /** Whether the Gundi loading screens are switched on. Safe to call before the client's systems exist. */
    public static boolean enabled() {
        try {
            Config config = Config.get();
            return config == null || config.customLoadingScreen.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** Whether the Gundi startup / reload screen is on screen right now. */
    public static boolean isShowing() {
        return MinecraftClient.getInstance().getOverlay() instanceof SplashOverlay && enabled() && GundiRenderPipelines.isReady();
    }

    /** Draws whichever Gundi loading screen applies this frame, if any. */
    public static void render() {
        if (!enabled() || !GundiRenderPipelines.isReady()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        Overlay overlay = mc.getOverlay();

        try {
            if (overlay instanceof SplashOverlay splash) renderSplash(mc, splash);
            else if (overlay == null && mc.currentScreen instanceof MessageScreen screen) renderMessage(mc, screen);
        } catch (Throwable t) {
            // A broken loading screen must never take the game down with it.
            GundiClient.LOG.error("Gundi loading screen failed to draw", t);
        }
    }

    // Startup / reload

    private static void renderSplash(MinecraftClient mc, SplashOverlay splash) {
        SplashOverlayAccessor acc = (SplashOverlayAccessor) splash;
        long now = Util.getMeasuringTimeMs();
        double time = GundiBackground.now();

        if (shownFor != splash) {
            shownFor = splash;
            shownAt = time;
            shownProgress = 0;
        }

        // Same timing as vanilla: fade in over 0.5 s on a reload, hold 1 s after loading, then fade out over 1 s.
        long complete = acc.gundi$getReloadCompleteTime(), start = acc.gundi$getReloadStartTime();
        double f = complete > -1 ? (now - complete) / 1000.0 : -1;
        double g = start > -1 ? (now - start) / 500.0 : -1;

        double alpha;
        if (f >= 1) alpha = 1 - clamp(f - 1);
        else if (acc.gundi$isReloading()) alpha = clamp(g);
        else alpha = 1;
        if (alpha <= 0) return;

        double target = f >= 0 ? 1 : acc.gundi$getProgress();
        shownProgress += (target - shownProgress) * 0.12;
        if (f >= 0.2) shownProgress = 1;

        double intro = ease(clamp((time - shownAt) / INTRO_TIME));
        // After loading: the bar and status fade, then the logo glides up to the title screen's logo.
        double uiFade = f >= 0 ? 1 - clamp((f - 0.15) / 0.3) : 1;
        boolean glide = mc.currentScreen instanceof GundiTitleScreen && !acc.gundi$isReloading();
        double glideT = glide && f >= 0 ? easeInOut(clamp((f - 0.3) / 0.65)) : 0;

        Frame fr = begin(mc);
        double w = fr.uiWidth(), h = fr.uiHeight();
        UiRenderer ui = fr.renderer();

        ui.pushAlpha(alpha);
        background.render(ui, w, h, -1, -1);
        ui.flush();

        Theme t = ThemeManager.get();
        double logoH = GundiLogo.height(ui);
        double blockH = logoH + BAR_GAP + BAR_H + STATUS_GAP + ui.lineHeight(STATUS_SIZE, UiFontWeight.MEDIUM);
        double centerTop = (h - blockH) / 2;
        double logoTop = lerp(centerTop, GundiTitleScreen.logoTop(h), glideT);

        // Logo drops in at the start.
        ui.pushAlpha(intro);
        GundiLogo.draw(ui, w / 2, logoTop - (1 - intro) * 12, intro);
        ui.popAlpha();
        ui.flush();

        if (uiFade > 0) {
            ui.pushAlpha(uiFade * intro);
            double barX = (w - BAR_W) / 2, barY = centerTop + logoH + BAR_GAP;
            drawBar(ui, t, barX, barY, shownProgress, time);

            String status = acc.gundi$isReloading() ? "Reloading resources" : "Loading resources";
            if (f >= 0) status = "Ready";
            String pct = (int) Math.round(shownProgress * 100) + "%";
            double sy = barY + BAR_H + STATUS_GAP;
            double sw = ui.textWidth(status, STATUS_SIZE, UiFontWeight.MEDIUM);
            double pw = ui.textWidth(pct, STATUS_SIZE, UiFontWeight.SEMIBOLD);
            double sx = (w - (sw + 6 + pw)) / 2;
            ui.text(status, sx, sy, STATUS_SIZE, UiFontWeight.MEDIUM, t.textDim);
            ui.text(pct, sx + sw + 6, sy, STATUS_SIZE, UiFontWeight.SEMIBOLD, t.accent2);
            ui.popAlpha();
            ui.flush();
        }

        GundiLogo.drawVersion(ui, h);
        ui.popAlpha();

        end(ui);
    }

    /** A rounded track with an accent gradient fill, a soft glow, and a bright sheen sweeping along the fill. */
    private static void drawBar(UiRenderer r, Theme t, double x, double y, double progress, double time) {
        c1.set(255, 255, 255, 22);
        r.rect(x, y, BAR_W, BAR_H, BAR_H / 2, c1);

        double fw = Math.max(BAR_H, BAR_W * clamp(progress));
        c2.set(t.accent2.r, t.accent2.g, t.accent2.b, 110);
        r.glow(x, y, fw, BAR_H, BAR_H / 2, 6, c2);
        r.rect(x, y, fw, BAR_H, BAR_H / 2, paint.horizontal(t.accent, t.accent2));

        // Sheen: a short bright streak looping across the filled part.
        double sheenW = 28;
        double sp = ((time * 0.8) % 1.4) / 1.4;
        double sx = x - sheenW + (fw + sheenW) * sp;
        double left = Math.max(x, sx), right = Math.min(x + fw, sx + sheenW);
        if (right > left) {
            c1.set(255, 255, 255, 0);
            c2.set(255, 255, 255, 120);
            double mid = sx + sheenW / 2;
            if (mid > left) r.rect(left, y, Math.min(mid, right) - left, BAR_H, 0, paint.horizontal(c1, c2));
            if (right > mid) r.rect(Math.max(mid, left), y, right - Math.max(mid, left), BAR_H, 0, paint.horizontal(c2, c1));
        }
    }

    // Message screens

    private static void renderMessage(MinecraftClient mc, MessageScreen screen) {
        double time = GundiBackground.now();
        if (shownFor != screen) {
            shownFor = screen;
            shownAt = time;
        }

        double intro = ease(clamp((time - shownAt) / 0.35));

        Frame fr = begin(mc);
        double w = fr.uiWidth(), h = fr.uiHeight();
        UiRenderer ui = fr.renderer();
        Theme t = ThemeManager.get();

        background.render(ui, w, h, -1, -1);
        ui.flush();

        String message = screen.getTitle().getString();
        double logoH = GundiLogo.height(ui);
        double msgSize = 11;
        double blockH = logoH + BAR_GAP + ui.lineHeight(msgSize, UiFontWeight.MEDIUM) + STATUS_GAP + BAR_H;
        double top = (h - blockH) / 2;

        GundiLogo.draw(ui, w / 2, top, 1);
        ui.flush();

        ui.pushAlpha(intro);
        double my = top + logoH + BAR_GAP - (1 - intro) * 6;
        double mw = ui.textWidth(message, msgSize, UiFontWeight.MEDIUM);
        ui.text(message, (w - mw) / 2, my, msgSize, UiFontWeight.MEDIUM, t.text);

        // Endless bar: a bright segment sliding back and forth along the track.
        double barX = (w - BAR_W) / 2, barY = my + ui.lineHeight(msgSize, UiFontWeight.MEDIUM) + STATUS_GAP;
        c1.set(255, 255, 255, 22);
        ui.rect(barX, barY, BAR_W, BAR_H, BAR_H / 2, c1);
        double segW = BAR_W * 0.3;
        double p = 0.5 - 0.5 * Math.cos(time * 2.2);
        double segX = barX + (BAR_W - segW) * p;
        c2.set(t.accent2.r, t.accent2.g, t.accent2.b, 110);
        ui.glow(segX, barY, segW, BAR_H, BAR_H / 2, 6, c2);
        ui.rect(segX, barY, segW, BAR_H, BAR_H / 2, paint.horizontal(t.accent, t.accent2));
        ui.popAlpha();
        ui.flush();

        GundiLogo.drawVersion(ui, h);

        end(ui);
    }

    // Drawing setup, at the same scale as GUI v2 screens so the logo lines up with the title screen's.

    private record Frame(UiRenderer renderer, double uiWidth, double uiHeight) {}

    private static Frame begin(MinecraftClient mc) {
        double s = ThemeManager.get().guiScale;
        double scale = Double.isFinite(s) ? Math.max(0.5, Math.min(6, s)) : 2;

        Utils.unscaledProjection();
        UiRenderer r = UiRenderer.INSTANCE;
        r.begin(scale, 0);
        return new Frame(r, mc.getWindow().getFramebufferWidth() / scale, mc.getWindow().getFramebufferHeight() / scale);
    }

    private static void end(UiRenderer r) {
        r.end();
        Utils.scaledProjection();
    }

    // Math

    private static double clamp(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double ease(double t) {
        double u = 1 - t;
        return 1 - u * u * u;
    }

    private static double easeInOut(double t) {
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }
}
