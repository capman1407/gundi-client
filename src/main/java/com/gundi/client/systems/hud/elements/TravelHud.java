/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.systems.waypoints.Waypoint;
import com.gundi.client.systems.waypoints.Waypoints;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.network.SetbackTracker;
import com.gundi.client.utils.player.InvUtils;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;

import static com.gundi.client.GundiClient.mc;

/** For long trips: speed, elytra durability, fireworks left, setbacks and distance / ETA to a waypoint. */
public class TravelHud extends CardHud {
    public static final HudElementInfo<TravelHud> INFO = new HudElementInfo<>(Hud.GROUP, "travel", "Shows speed, elytra, fireworks and ETA to a waypoint.", TravelHud::new);

    private static final int SPEED_SAMPLES = 20;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<String> waypoint = sgGeneral.add(new StringSetting.Builder()
        .name("waypoint")
        .description("Name of the waypoint to show distance and ETA for. Empty hides it.")
        .defaultValue("")
        .build()
    );

    private final Setting<Boolean> accentBar = sgGeneral.add(new BoolSetting.Builder()
        .name("accent-bar")
        .description("Draws a small accent-colored bar on the side.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> speed3d = sgGeneral.add(new BoolSetting.Builder()
        .name("include-vertical")
        .description("Counts vertical movement in the speed.")
        .defaultValue(false)
        .build()
    );

    private final double[] speedSamples = new double[SPEED_SAMPLES];
    private int speedIndex;

    private final String[] labels = new String[6];
    private final String[] values = new String[6];
    private final Color[] colors = new Color[6];

    public TravelHud() {
        super(INFO);
    }

    @Override
    public void tick(HudRenderer hr) {
        if (mc.player == null) return;
        double dx = mc.player.getX() - mc.player.lastX;
        double dy = speed3d.get() ? mc.player.getY() - mc.player.lastY : 0;
        double dz = mc.player.getZ() - mc.player.lastZ;
        speedSamples[speedIndex] = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20;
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

        double speed = live ? average() : 33.5;
        int n = 0;

        labels[n] = "Speed";
        values[n] = String.format(Locale.ROOT, "%.1f b/s", speed);
        colors[n++] = null;

        // Elytra
        ItemStack chest = live ? mc.player.getEquippedStack(EquipmentSlot.CHEST) : ItemStack.EMPTY;
        if (!live || chest.isOf(Items.ELYTRA)) {
            double f = live && chest.isDamageable() ? 1 - (double) chest.getDamage() / chest.getMaxDamage() : 0.82;
            int left = live ? chest.getMaxDamage() - chest.getDamage() : 354;
            labels[n] = "Elytra";
            // Durability drops 1 per second of flight, so the remaining points are also seconds of flight.
            values[n] = Math.round(f * 100) + "%  " + formatTime(left);
            colors[n++] = fractionColor(f, t.danger);
        }

        // Fireworks
        int rockets = live ? InvUtils.find(Items.FIREWORK_ROCKET).count() : 48;
        labels[n] = "Rockets";
        values[n] = String.valueOf(rockets);
        colors[n++] = rockets == 0 ? t.danger : rockets < 16 ? OKAY : null;

        // Setbacks
        int setbacks = live ? SetbackTracker.recent(60) : 0;
        labels[n] = "Setbacks";
        values[n] = setbacks + " / min";
        colors[n++] = setbacks == 0 ? null : setbacks < 5 ? OKAY : t.danger;

        // Waypoint
        Waypoint wp = findWaypoint();
        if (wp != null || (!live && !waypoint.get().isBlank())) {
            double dist = 1234;
            if (wp != null && live) {
                BlockPos p = wp.getPos();
                double dx = p.getX() + 0.5 - mc.player.getX(), dz = p.getZ() + 0.5 - mc.player.getZ();
                dist = Math.sqrt(dx * dx + dz * dz);
            }
            labels[n] = wp != null ? wp.name.get() : waypoint.get();
            values[n] = formatDistance(dist) + (speed > 1 ? "  " + formatTime((int) (dist / speed)) : "");
            colors[n++] = null;
        }

        double w = rowsWidth(hr, labels, values, n, accentBar.get());
        double h = rowsHeight(n);
        beginCard(hr, w, h);
        drawRows(hr, labels, values, colors, n, accentBar.get());
        endCard(hr);
    }

    private Waypoint findWaypoint() {
        String name = waypoint.get().trim();
        if (name.isEmpty() || mc.world == null) return null;
        for (Waypoint wp : Waypoints.get()) {
            if (wp.name.get().equalsIgnoreCase(name) && Waypoints.checkDimension(wp)) return wp;
        }
        return null;
    }

    private double average() {
        double sum = 0;
        for (double s : speedSamples) sum += s;
        return sum / SPEED_SAMPLES;
    }

    private static String formatDistance(double d) {
        return d >= 10000 ? String.format(Locale.ROOT, "%.1fk", d / 1000) : String.valueOf((int) d);
    }

    private static String formatTime(int seconds) {
        if (seconds >= 3600) return seconds / 3600 + "h " + (seconds % 3600) / 60 + "m";
        if (seconds >= 60) return seconds / 60 + "m " + seconds % 60 + "s";
        return seconds + "s";
    }
}
