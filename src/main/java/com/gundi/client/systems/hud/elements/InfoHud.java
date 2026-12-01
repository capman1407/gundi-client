/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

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
import com.gundi.client.utils.world.Dimension;
import com.gundi.client.utils.world.TickRate;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gundi.client.GundiClient.mc;

/** A glass card with coordinates, facing, speed, TPS, FPS and ping, one line each. */
public class InfoHud extends HudElement {
    public static final HudElementInfo<InfoHud> INFO = new HudElementInfo<>(Hud.GROUP, "info", "Shows coordinates, speed and server info.", InfoHud::new);

    // Layout, in HUD units
    private static final double ROW_H = 13;
    private static final double PAD = 6;
    private static final double BAR_W = 2.5, BAR_GAP = 5;
    private static final double LABEL_GAP = 8, SUFFIX_GAP = 3;
    private static final double TEXT_SIZE = 10, SMALL_SIZE = 9;
    /** How fast the value column shrinks back after a wider value, in HUD units per second. Stops the card wobbling as digits change. */
    private static final double VALUE_SHRINK = 12;

    private static final Color GOOD = new Color(110, 220, 140);
    private static final Color OKAY = new Color(240, 200, 90);

    private static final int SPEED_SAMPLES = 10;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgLines = settings.createGroup("Lines");

    // General

    private final Setting<Boolean> accentBar = sgGeneral.add(new BoolSetting.Builder()
        .name("accent-bar")
        .description("Draws a small accent-colored bar on the left.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> colorValues = sgGeneral.add(new BoolSetting.Builder()
        .name("color-values")
        .description("Colors TPS, FPS and ping green, yellow or red by how good they are.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> decimals = sgGeneral.add(new IntSetting.Builder()
        .name("decimals")
        .description("Decimal places for coordinates.")
        .defaultValue(0)
        .range(0, 2)
        .sliderRange(0, 2)
        .build()
    );

    // Lines

    private final Setting<Boolean> coords = sgLines.add(new BoolSetting.Builder()
        .name("coords")
        .description("Shows your coordinates.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> netherCoords = sgLines.add(new BoolSetting.Builder()
        .name("nether-coords")
        .description("Shows the matching Nether or Overworld coordinates. Hidden in the End.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> facing = sgLines.add(new BoolSetting.Builder()
        .name("facing")
        .description("Shows the direction you're facing.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> speed = sgLines.add(new BoolSetting.Builder()
        .name("speed")
        .description("Shows your horizontal speed in blocks per second.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> tps = sgLines.add(new BoolSetting.Builder()
        .name("tps")
        .description("Shows the server's ticks per second.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> fps = sgLines.add(new BoolSetting.Builder()
        .name("fps")
        .description("Shows your FPS.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> ping = sgLines.add(new BoolSetting.Builder()
        .name("ping")
        .description("Shows your ping on servers.")
        .defaultValue(true)
        .build()
    );

    private final AnimatedFloat width = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat height = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat fade = AnimatedFloat.tween(0.35, Easing.OUT_CUBIC, 0);
    private boolean firstFrame = true;

    private final List<Row> rows = new ArrayList<>();
    private int rowCount;
    private double valueW;

    private final double[] speedSamples = new double[SPEED_SAMPLES];
    private int speedIndex;

    public InfoHud() {
        super(INFO);
    }

    @Override
    public void tick(HudRenderer hr) {
        if (mc.player == null) return;
        double dx = mc.player.getX() - mc.player.lastX;
        double dz = mc.player.getZ() - mc.player.lastZ;
        speedSamples[speedIndex] = Math.sqrt(dx * dx + dz * dz) * 20;
        speedIndex = (speedIndex + 1) % SPEED_SAMPLES;
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        boolean live = mc.player != null && mc.world != null;

        if (!live && !isInEditor()) {
            hr.setSize(this, 60, ROW_H + PAD * 2);
            return;
        }

        collectRows(t, live);
        if (rowCount == 0) {
            if (isInEditor()) collectPlaceholderHint();
            else {
                hr.setSize(this, 60, ROW_H + PAD * 2);
                return;
            }
        }

        // Measure
        boolean mirrored = mirrored();
        double barSpace = accentBar.get() ? BAR_W + BAR_GAP - 1 : 0;
        double labelW = 0, rowValueW = 0;
        for (int i = 0; i < rowCount; i++) {
            Row row = rows.get(i);
            labelW = Math.max(labelW, hr.textWidth(row.label, TEXT_SIZE, UiFontWeight.MEDIUM));
            row.width = hr.textWidth(row.value, TEXT_SIZE, UiFontWeight.MEDIUM);
            if (row.suffix != null) row.width += SUFFIX_GAP + hr.textWidth(row.suffix, SMALL_SIZE, UiFontWeight.REGULAR);
            rowValueW = Math.max(rowValueW, row.width);
        }
        valueW = Math.max(rowValueW, valueW - VALUE_SHRINK * hr.delta);
        if (firstFrame) valueW = rowValueW;

        double w = PAD + barSpace + labelW + LABEL_GAP + valueW + PAD;
        double h = rowCount * ROW_H + PAD * 2;

        // Animate
        if (firstFrame) {
            width.snap(w);
            height.snap(h);
            fade.set(1);
            firstFrame = false;
        }
        double cardW = width.update(hr.delta, w);
        double cardH = height.update(hr.delta, h);
        double alpha = fade.update(hr.delta);

        hr.setSize(this, w, h);

        // Grow away from the screen edge the element is anchored to.
        double cardX = box.xAnchor == XAnchor.Right ? w - cardW : box.xAnchor == XAnchor.Center ? (w - cardW) / 2 : 0;
        double cardY = box.yAnchor == YAnchor.Bottom ? h - cardH : box.yAnchor == YAnchor.Center ? (h - cardH) / 2 : 0;

        hr.r.pushAlpha(alpha);
        HudStyle.card(hr, cardX, cardY, cardW, cardH);

        hr.r.pushClip(cardX, cardY, cardW, cardH, HudStyle.radius());
        hr.r.translate(cardX, cardY);

        if (accentBar.get()) HudStyle.accentBar(hr, HudStyle.accentBarX(mirrored, cardW, PAD, BAR_W), PAD, BAR_W, cardH - PAD * 2);

        // Left side: bar, labels, values left-aligned. Mirrored: labels, values right-aligned against the bar.
        double labelX = mirrored ? PAD : PAD + barSpace;
        double valueX = labelX + labelW + LABEL_GAP;
        double valueRight = cardW - PAD - (mirrored ? barSpace : 0);

        double textY = (ROW_H - hr.lineHeight(TEXT_SIZE, UiFontWeight.MEDIUM)) / 2;
        double smallOffset = (TEXT_SIZE - SMALL_SIZE) * 0.8;
        for (int i = 0; i < rowCount; i++) {
            Row row = rows.get(i);
            double y = PAD + i * ROW_H + textY;

            hr.text(row.label, labelX, y, TEXT_SIZE, UiFontWeight.MEDIUM, t.textDim);
            double vx = mirrored ? valueRight - row.width : valueX;
            double x = vx + hr.text(row.value, vx, y, TEXT_SIZE, UiFontWeight.MEDIUM, row.color != null ? row.color : t.text);
            if (row.suffix != null) hr.text(row.suffix, x + SUFFIX_GAP, y + smallOffset, SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
        }

        hr.r.popClip();
        hr.r.popAlpha();
    }

    // Rows

    private void collectRows(Theme t, boolean live) {
        rowCount = 0;

        double x = live ? mc.player.getX() : 0;
        double y = live ? mc.player.getY() : 64;
        double z = live ? mc.player.getZ() : 0;
        Dimension dim = live ? PlayerUtils.getDimension() : Dimension.Overworld;

        if (coords.get()) row("XYZ", formatCoords(x, y, z), null, null);

        if (netherCoords.get() && dim != Dimension.End) {
            if (dim == Dimension.Nether) row("Overworld", formatCoords(x * 8, y, z * 8), null, null);
            else row("Nether", formatCoords(x / 8, y, z / 8), null, null);
        }

        if (facing.get()) {
            Direction dir = live ? mc.player.getHorizontalFacing() : Direction.NORTH;
            float yaw = live ? net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw()) : 180;
            row("Facing", directionName(dir), axis(dir) + "  " + String.format(Locale.ROOT, "%.0f°", yaw), null);
        }

        if (speed.get()) row("Speed", String.format(Locale.ROOT, "%.1f", live ? averageSpeed() : 0), "b/s", null);

        if (tps.get()) {
            float value = live ? TickRate.INSTANCE.getTickRate() : 20;
            row("TPS", String.format(Locale.ROOT, "%.1f", value), null, quality(t, value >= 18, value >= 15));
        }

        if (fps.get()) {
            int value = mc.getCurrentFps();
            row("FPS", String.valueOf(value), null, quality(t, value >= 60, value >= 30));
        }

        boolean onServer = live ? Utils.canUpdate() && !mc.isInSingleplayer() : true;
        if (ping.get() && onServer) {
            int value = live ? PlayerUtils.getPing() : 34;
            row("Ping", String.valueOf(value), "ms", quality(t, value <= 80, value <= 150));
        }
    }

    /** Shown in the editor when every line is off, so the element can still be found and selected. */
    private void collectPlaceholderHint() {
        row("Info", "no lines on", null, null);
    }

    private void row(String label, String value, String suffix, Color color) {
        Row row;
        if (rowCount < rows.size()) row = rows.get(rowCount);
        else rows.add(row = new Row());
        row.label = label;
        row.value = value;
        row.suffix = suffix;
        row.color = color;
        rowCount++;
    }

    private Color quality(Theme t, boolean good, boolean okay) {
        if (!colorValues.get()) return null;
        return good ? GOOD : okay ? OKAY : t.danger;
    }

    private double averageSpeed() {
        double sum = 0;
        for (double s : speedSamples) sum += s;
        return sum / SPEED_SAMPLES;
    }

    private String formatCoords(double x, double y, double z) {
        int d = decimals.get();
        if (d == 0) return (int) Math.floor(x) + " " + (int) Math.floor(y) + " " + (int) Math.floor(z);
        String f = "%." + d + "f";
        return String.format(Locale.ROOT, f + " " + f + " " + f, x, y, z);
    }

    private static String directionName(Direction dir) {
        return switch (dir) {
            case NORTH -> "North";
            case SOUTH -> "South";
            case EAST -> "East";
            case WEST -> "West";
            default -> "";
        };
    }

    private static String axis(Direction dir) {
        return switch (dir) {
            case NORTH -> "-Z";
            case SOUTH -> "+Z";
            case EAST -> "+X";
            case WEST -> "-X";
            default -> "";
        };
    }

    private static class Row {
        String label, value, suffix;
        Color color;
        /** Width of the value plus its suffix, set while measuring. */
        double width;
    }
}
