/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.player;

import com.gundi.client.GundiClient;
import com.gundi.client.events.game.GameJoinedEvent;
import com.gundi.client.events.packets.PacketEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.utils.PreInit;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;

import java.util.UUID;

import static com.gundi.client.GundiClient.mc;

/** Counts totem pops per player for this life, whether or not Notifier is on. Used by the Target HUD. */
public final class PopTracker {
    private static final Object2IntOpenHashMap<UUID> pops = new Object2IntOpenHashMap<>();

    private PopTracker() {}

    @PreInit
    public static void init() {
        GundiClient.EVENT_BUS.subscribe(PopTracker.class);
    }

    @EventHandler
    private static void onGameJoined(GameJoinedEvent event) {
        synchronized (pops) {
            pops.clear();
        }
    }

    @EventHandler
    private static void onPacket(PacketEvent.Receive event) {
        if (!(event.packet instanceof EntityStatusS2CPacket packet) || mc.world == null) return;
        if (packet.getStatus() != EntityStatuses.USE_TOTEM_OF_UNDYING) return;
        if (!(packet.getEntity(mc.world) instanceof PlayerEntity player)) return;

        synchronized (pops) {
            pops.addTo(player.getUuid(), 1);
        }
    }

    @EventHandler
    private static void onTick(TickEvent.Post event) {
        if (mc.world == null) return;
        synchronized (pops) {
            if (pops.isEmpty()) return;
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player.deathTime > 0 || player.getHealth() <= 0) pops.removeInt(player.getUuid());
            }
        }
    }

    /** Totems the player popped since they last died (or since you joined). */
    public static int get(PlayerEntity player) {
        synchronized (pops) {
            return pops.getInt(player.getUuid());
        }
    }
}
