/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.friends.Friends;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

import static com.gundi.client.GundiClient.mc;

/** A small radar: nearby players (and optionally mobs and items) as dots around you, turning with your view. */
public class RadarHud extends CardHud {
    public static final HudElementInfo<RadarHud> INFO = new HudElementInfo<>(Hud.GROUP, "radar", "Shows nearby players as dots around you.", RadarHud::new);

    private static final Color FRIEND = new Color(110, 220, 140);
    private static final Color MOB = new Color(240, 160, 80);
    private static final Color ITEM = new Color(200, 200, 220);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> size = sgGeneral.add(new IntSetting.Builder()
        .name("size")
        .description("Width and height of the radar, in HUD units.")
        .defaultValue(90)
        .range(40, 240)
        .sliderRange(50, 180)
        .build()
    );

    private final Setting<Integer> range = sgGeneral.add(new IntSetting.Builder()
        .name("range")
        .description("Blocks from you to the radar's edge.")
        .defaultValue(64)
        .range(8, 512)
        .sliderRange(16, 256)
        .build()
    );

    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotate")
        .description("Turns the radar with your view, so up is where you're looking. Off keeps north up.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> names = sgGeneral.add(new BoolSetting.Builder()
        .name("names")
        .description("Shows player names next to their dots.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> mobs = sgGeneral.add(new BoolSetting.Builder()
        .name("hostile-mobs")
        .description("Also shows hostile mobs.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> items = sgGeneral.add(new BoolSetting.Builder()
        .name("items")
        .description("Also shows dropped items.")
        .defaultValue(false)
        .build()
    );

    private final Color grid = new Color();

    public RadarHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        double s = size.get();
        beginCard(hr, s, s);

        double c = s / 2;
        double inner = c - PAD;

        // Rings and cross
        grid.set(t.textDim);
        grid.a = 40;
        hr.r.ring(c, c, inner, 1, grid);
        hr.r.ring(c, c, inner / 2, 1, grid);
        hr.r.line(c, PAD, c, s - PAD, 1, grid);
        hr.r.line(PAD, c, s - PAD, c, 1, grid);

        // You
        hr.r.circle(c, c, 2.5, t.accent);

        if (mc.player != null && mc.world != null) {
            double yaw = rotate.get() ? Math.toRadians(mc.player.getYaw()) : Math.PI;
            double cos = Math.cos(yaw), sin = Math.sin(yaw);
            double scale = inner / range.get();
            float tickDelta = mc.getRenderTickCounter().getTickProgress(true);

            for (Entity e : mc.world.getEntities()) {
                if (e == mc.player) continue;

                Color color;
                boolean player = e instanceof PlayerEntity;
                if (player) color = Friends.get().isFriend((PlayerEntity) e) ? FRIEND : t.danger;
                else if (mobs.get() && e instanceof HostileEntity) color = MOB;
                else if (items.get() && e instanceof ItemEntity) color = ITEM;
                else continue;

                double dx = MathHelper.lerp(tickDelta, e.lastX, e.getX()) - MathHelper.lerp(tickDelta, mc.player.lastX, mc.player.getX());
                double dz = MathHelper.lerp(tickDelta, e.lastZ, e.getZ()) - MathHelper.lerp(tickDelta, mc.player.lastZ, mc.player.getZ());

                // World to radar: forward (the way you look) is up.
                double rx = -(dx * cos + dz * sin);
                double ry = -(dz * cos - dx * sin);
                rx *= scale;
                ry *= scale;

                double dist = Math.sqrt(rx * rx + ry * ry);
                boolean edge = dist > inner;
                if (edge) {
                    if (!player) continue;
                    // Players out of range stick to the rim so you still see where they are.
                    rx = rx / dist * inner;
                    ry = ry / dist * inner;
                }

                double px = c + rx, py = c + ry;
                double r = player ? 2.5 : 1.5;
                hr.r.pushAlpha(edge ? 0.5 : 1);
                hr.r.circle(px, py, r, color);
                if (player && names.get()) {
                    String name = e.getName().getString();
                    double tw = hr.textWidth(name, SMALL_SIZE - 1, UiFontWeight.MEDIUM);
                    double tx = px + tw + 4 > s - 2 ? px - tw - 4 : px + 4;
                    hr.text(name, tx, py - 4, SMALL_SIZE - 1, UiFontWeight.MEDIUM, t.text);
                }
                hr.r.popAlpha();
            }
        }

        endCard(hr);
    }
}
