/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.render;

import com.gundi.client.events.game.OpenScreenEvent;
import com.gundi.client.events.render.Render2DEvent;
import com.gundi.client.pathing.PathManagers;
import com.gundi.client.renderer.text.TextRenderer;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ListRow;
import com.gundi.client.ui.settings.extras.ItemList;
import com.gundi.client.ui.settings.extras.ExtrasContext;
import com.gundi.client.ui.settings.extras.SettingsBody;
import com.gundi.client.ui.settings.extras.TextBlock;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.systems.waypoints.Waypoint;
import com.gundi.client.systems.waypoints.Waypoints;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.player.PlayerUtils;
import com.gundi.client.utils.render.NametagUtils;
import com.gundi.client.utils.render.color.Color;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static com.gundi.client.utils.player.ChatUtils.formatCoords;

public class WaypointsModule extends Module {
    private static final Color TEXT = new Color(255, 255, 255);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgDeathPosition = settings.createGroup("Death Position");

    public final Setting<Integer> textRenderDistance = sgGeneral.add(new IntSetting.Builder()
        .name("text-render-distance")
        .description("Maximum distance from the center of the screen at which text will be rendered.")
        .defaultValue(100)
        .min(0)
        .sliderMax(200)
        .build()
    );

    private final Setting<Integer> waypointFadeDistance = sgGeneral.add(new IntSetting.Builder()
        .name("waypoint-fade-distance")
        .description("The distance to a waypoint at which it begins to start fading.")
        .defaultValue(20)
        .sliderRange(0, 100)
        .min(0)
        .build()
    );

    private final Setting<Integer> maxDeathPositions = sgDeathPosition.add(new IntSetting.Builder()
        .name("max-death-positions")
        .description("The amount of death positions to save, 0 to disable")
        .defaultValue(0)
        .min(0)
        .sliderMax(20)
        .onChanged(this::cleanDeathWPs)
        .build()
    );

    private final Setting<Boolean> dpChat = sgDeathPosition.add(new BoolSetting.Builder()
        .name("chat")
        .description("Send a chat message with your position once you die")
        .defaultValue(false)
        .build()
    );

    public WaypointsModule() {
        super(Categories.Render, "waypoints", "Allows you to create waypoints.");
    }

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss");

    @EventHandler
    private void onRender2D(Render2DEvent event) {
        TextRenderer text = TextRenderer.get();
        Vector3d center = new Vector3d(mc.getWindow().getFramebufferWidth() / 2.0, mc.getWindow().getFramebufferHeight() / 2.0, 0);
        int textRenderDist = textRenderDistance.get();

        List<Waypoint> toRemove = new ArrayList<>();
        for (Waypoint waypoint : Waypoints.get()) {
            // Continue if this waypoint should not be rendered
            if (!waypoint.visible.get() || !Waypoints.checkDimension(waypoint)) continue;

            // Calculate distance
            BlockPos blockPos = waypoint.getPos();
            Vector3d pos = new Vector3d(blockPos.getX() + 0.5, blockPos.getY(), blockPos.getZ() + 0.5);
            double dist = PlayerUtils.distanceToCamera(pos.x, pos.y, pos.z);

            // Only perform hide when near check if player is alive
            // Otherwise, death waypoints immediately get hidden
            boolean playerAlive = (mc.player != null && !mc.player.isDead());
            boolean waypointIsNear = waypoint.actionWhenNearCheck((int) Math.floor(dist));
            if (playerAlive && waypointIsNear) {
                switch (waypoint.actionWhenNear.get()) {
                    case Hide -> waypoint.visible.set(false);
                    case Delete -> {
                        toRemove.add(waypoint);
                        continue;
                    }
                }
            }

            // Continue if this waypoint should not be rendered
            if (dist > waypoint.maxVisible.get()) continue;
            if (!NametagUtils.to2D(pos, waypoint.scale.get() - 0.2)) continue;

            // Calculate alpha and distance to center of the screen
            double distToCenter = pos.distance(center);
            double a = 1;

            if (dist < waypointFadeDistance.get()) {
                a = (dist - (waypointFadeDistance.get() / 2d)) / (waypointFadeDistance.get() / 2d);
                if (a < 0.01) continue;
            }

            // Render
            NametagUtils.begin(pos);

            // Render icon
            waypoint.renderIcon(-16, -16, a, 32);

            // Render text if cursor is close enough
            if (distToCenter <= textRenderDist) {
                // Setup text rendering
                int preTextA = TEXT.a;
                TEXT.a *= a;
                text.begin();

                // Render name
                text.render(waypoint.name.get(), -text.getWidth(waypoint.name.get()) / 2, -16 - text.getHeight(), TEXT, true);

                // Render distance
                String distText = String.format("%d blocks", (int) Math.round(dist));
                text.render(distText, -text.getWidth(distText) / 2, 16, TEXT, true);

                // End text rendering
                text.end();
                TEXT.a = preTextA;
            }

            NametagUtils.end();
        }

        Waypoints.get().removeAll(toRemove);
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (!(event.screen instanceof DeathScreen)) return;

        if (!event.isCancelled()) addDeath(mc.player.getEntityPos());
    }

    public void addDeath(Vec3d deathPos) {
        String time = dateFormat.format(new Date());
        if (dpChat.get()) {
            MutableText text = Text.literal("Died at ");
            text.append(formatCoords(deathPos));
            text.append(String.format(" on %s.", time));
            info(text);
        }

        // Create waypoint
        if (maxDeathPositions.get() > 0) {
            Waypoint waypoint = new Waypoint.Builder()
                .name("Death " + time)
                .icon("skull")
                .pos(BlockPos.ofFloored(deathPos).up(2))
                .dimension(PlayerUtils.getDimension())
                .build();

            // Configure death waypoints to auto delete when the player is within 4 blocks
            waypoint.actionWhenNear.set(Waypoint.NearAction.Delete);
            waypoint.actionWhenNearDistance.set(4);

            Waypoints.get().add(waypoint);
        }

        cleanDeathWPs(maxDeathPositions.get());
    }

    private void cleanDeathWPs(int max) {
        int oldWpC = 0;

        List<Waypoint> toRemove = new ArrayList<>();
        for (Waypoint wp : Waypoints.get()) {
            if (wp.name.get().startsWith("Death ") && wp.icon.get().equals("skull")) {
                oldWpC++;

                if (oldWpC > max) toRemove.add(wp);
            }
        }

        Waypoints.get().removeAll(toRemove);
    }

    @Override
    public ModuleExtras extras() {
        return new ModuleExtras("Waypoints").content(ctx -> {
            if (!Utils.canUpdate()) return new TextBlock("Join a world to see its waypoints.");

            return new Column(
                new ItemList<>(WaypointsModule::waypointList, w -> waypointRow(ctx, w), "No waypoints here yet."),
                new ButtonRow().button(() -> "New waypoint", () -> openEditor(ctx, null), "Create a waypoint where you stand").primary()
            );
        });
    }

    private static List<Waypoint> waypointList() {
        List<Waypoint> list = new ArrayList<>();
        for (Waypoint w : Waypoints.get()) list.add(w);
        return list;
    }

    private ListRow waypointRow(ExtrasContext ctx, Waypoint w) {
        return new ListRow(() -> w.name.get())
            .dot(w.color::get)
            .subtitle(() -> {
                BlockPos p = w.pos.get();
                return p.getX() + ", " + p.getY() + ", " + p.getZ();
            })
            .dimmed(() -> !Waypoints.checkDimension(w))
            .toggle(UiIcons::eye, () -> w.visible.get(), () -> {
                w.visible.set(!w.visible.get());
                Waypoints.get().save();
            }, "Shown: click to hide", "Hidden: click to show")
            .action(UiIcons::pencil, "Edit", () -> openEditor(ctx, w))
            .action(UiIcons::navigate, "Go there (Baritone)", () -> {
                if (!Waypoints.checkDimension(w)) {
                    Toasts.show(w.name.get(), " is in another dimension");
                    return;
                }
                if (PathManagers.get().isPathing()) PathManagers.get().stop();
                PathManagers.get().moveTo(w.getPos());
            })
            .delete(() -> Waypoints.get().remove(w));
    }

    /** Edits a waypoint on a second page, or (with null) creates one where you stand. */
    private void openEditor(ExtrasContext ctx, Waypoint existing) {
        if (existing != null) {
            ctx.openPage("Edit waypoint", () -> new SettingsBody(existing.settings), () -> Waypoints.get().save());
            return;
        }

        Waypoint created = new Waypoint.Builder()
            .pos(mc.player.getBlockPos().up(2))
            .dimension(PlayerUtils.getDimension())
            .build();

        ctx.openPage("New waypoint", () -> new Column(
            new SettingsBody(created.settings),
            new ButtonRow().button(() -> "Create", () -> {
                if (created.name.get().isBlank()) {
                    Toasts.show("Give the waypoint a name first");
                    return;
                }
                Waypoints.get().add(created);
                ctx.back();
            }, null).primary()
        ));
    }

}
