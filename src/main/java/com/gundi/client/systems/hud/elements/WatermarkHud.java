/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.GundiClient;
import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.player.PlayerUtils;
import com.gundi.client.utils.render.color.Color;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static com.gundi.client.GundiClient.mc;

/** The client's name on a glass card, with a slowly shifting accent gradient and optional FPS, ping and time. */
public class WatermarkHud extends HudElement {
    public static final HudElementInfo<WatermarkHud> INFO = new HudElementInfo<>(Hud.GROUP, "watermark", "Shows the client's name on a glass card.", WatermarkHud::new);

    // Layout, in HUD units
    private static final double HEIGHT = 20;
    private static final double PAD = 7;
    private static final double BAR_W = 2.5, BAR_GAP = 5;
    private static final double NAME_SIZE = 11, VALUE_SIZE = 10, SMALL_SIZE = 9;
    private static final double DIVIDER_GAP = 6, EXTRA_GAP = 8;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgExtras = settings.createGroup("Extras");

    // General

    private final Setting<String> text = sgGeneral.add(new StringSetting.Builder()
        .name("text")
        .description("The name to show.")
        .defaultValue(GundiClient.NAME)
        .build()
    );

    private final Setting<Boolean> showVersion = sgGeneral.add(new BoolSetting.Builder()
        .name("show-version")
        .description("Shows the client version next to the name.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> accentBar = sgGeneral.add(new BoolSetting.Builder()
        .name("accent-bar")
        .description("Draws a small accent-colored bar on the left.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> gradientSpeed = sgGeneral.add(new DoubleSetting.Builder()
        .name("gradient-speed")
        .description("How fast the name's colors shift. 0 keeps them still.")
        .defaultValue(0.5)
        .min(0)
        .sliderRange(0, 2)
        .build()
    );

    // Extras

    private final Setting<Boolean> showFps = sgExtras.add(new BoolSetting.Builder()
        .name("fps")
        .description("Shows your FPS.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> showPing = sgExtras.add(new BoolSetting.Builder()
        .name("ping")
        .description("Shows your ping on servers.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> showTime = sgExtras.add(new BoolSetting.Builder()
        .name("time")
        .description("Shows the real time.")
        .defaultValue(false)
        .build()
    );

    private final AnimatedFloat width = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat fade = AnimatedFloat.tween(0.35, Easing.OUT_CUBIC, 0);
    private boolean firstFrame = true;
    private double time;

    private final Color[] gradient = new Color[2];
    private final List<String[]> extras = new ArrayList<>();

    public WatermarkHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        time += hr.delta;

        String name = text.get().isBlank() ? GundiClient.NAME : text.get();
        String version = showVersion.get() ? "v" + GundiClient.VERSION.display() : null;
        collectExtras();

        // Measure
        boolean mirrored = mirrored();
        double barSpace = accentBar.get() ? BAR_W + BAR_GAP - 1 : 0;
        double nameW = hr.textWidth(name, NAME_SIZE, UiFontWeight.SEMIBOLD);
        if (version != null) nameW += 3 + hr.textWidth(version, SMALL_SIZE, UiFontWeight.REGULAR);
        double extrasW = 0;
        for (int i = 0; i < extras.size(); i++) {
            if (i > 0) extrasW += EXTRA_GAP;
            extrasW += extraWidth(hr, extras.get(i));
        }
        double dividerW = extras.isEmpty() ? 0 : DIVIDER_GAP * 2;
        double w = PAD + barSpace + nameW + dividerW + extrasW + PAD;

        // Animate
        if (firstFrame) {
            width.snap(w);
            fade.set(1);
            firstFrame = false;
        }
        double cardW = width.update(hr.delta, w);
        double alpha = fade.update(hr.delta);

        hr.setSize(this, w, HEIGHT);

        // A right-anchored watermark grows to the left, so its right edge stays put.
        double cardX = box.xAnchor == XAnchor.Right ? w - cardW : box.xAnchor == XAnchor.Center ? (w - cardW) / 2 : 0;

        hr.r.pushAlpha(alpha);
        HudStyle.card(hr, cardX, 0, cardW, HEIGHT);

        hr.r.pushClip(cardX, 0, cardW, HEIGHT, HudStyle.radius());
        hr.r.translate(cardX, 0);

        if (accentBar.get()) HudStyle.accentBar(hr, HudStyle.accentBarX(mirrored, cardW, PAD, BAR_W), 5, BAR_W, HEIGHT - 10);

        // Left side: bar, name, divider, extras. Mirrored: extras, divider, name, bar, so the name sits at the screen edge.
        double nameX, extrasX, dividerX;
        if (mirrored) {
            extrasX = PAD;
            dividerX = extrasX + extrasW + DIVIDER_GAP;
            nameX = extrasX + extrasW + dividerW;
            // Stick to the card's right edge while it animates
            double shift = cardW - w;
            extrasX += shift;
            dividerX += shift;
            nameX += shift;
        } else {
            nameX = PAD + barSpace;
            dividerX = nameX + nameW + DIVIDER_GAP;
            extrasX = nameX + nameW + dividerW;
        }

        // Name and version, on a shared baseline
        double nameY = (HEIGHT - hr.lineHeight(NAME_SIZE, UiFontWeight.SEMIBOLD)) / 2;
        HudStyle.shiftingAccent(time, gradientSpeed.get(), gradient);
        double x = nameX + hr.textGradient(name, nameX, nameY, NAME_SIZE, UiFontWeight.SEMIBOLD, gradient[0], gradient[1]);
        if (version != null) {
            x += 3;
            hr.text(version, x, smallY(nameY), SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
        }

        // Extras, split from the name by a thin divider
        if (!extras.isEmpty()) {
            hr.rect(dividerX - 0.5, HEIGHT * 0.3, 1, HEIGHT * 0.4, 0.5, t.border);

            x = extrasX;
            double valueY = (HEIGHT - hr.lineHeight(VALUE_SIZE, UiFontWeight.MEDIUM)) / 2;
            for (int i = 0; i < extras.size(); i++) {
                if (i > 0) x += EXTRA_GAP;
                String[] e = extras.get(i);
                x += hr.text(e[0], x, valueY, VALUE_SIZE, UiFontWeight.MEDIUM, t.text);
                if (e[1] != null) {
                    x += 2;
                    x += hr.text(e[1], x, valueY + (VALUE_SIZE - SMALL_SIZE) * 0.8, SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
                }
            }
        }

        hr.r.popClip();
        hr.r.popAlpha();
    }

    /** The y for small text so it sits on the same baseline as the name. */
    private static double smallY(double nameY) {
        return nameY + (NAME_SIZE - SMALL_SIZE) * 0.8;
    }

    private void collectExtras() {
        extras.clear();
        if (showFps.get()) extras.add(new String[] { String.valueOf(mc.getCurrentFps()), "fps" });
        if (showPing.get() && Utils.canUpdate() && !mc.isInSingleplayer()) extras.add(new String[] { String.valueOf(PlayerUtils.getPing()), "ms" });
        if (showTime.get()) extras.add(new String[] { LocalTime.now().format(TIME_FORMAT), null });
    }

    private static double extraWidth(HudRenderer hr, String[] e) {
        double w = hr.textWidth(e[0], VALUE_SIZE, UiFontWeight.MEDIUM);
        if (e[1] != null) w += 2 + hr.textWidth(e[1], SMALL_SIZE, UiFontWeight.REGULAR);
        return w;
    }
}
