/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.network;

import com.gundi.client.GundiClient;
import com.gundi.client.events.game.GameJoinedEvent;
import com.gundi.client.events.gundi.SetbackEvent;
import com.gundi.client.events.packets.PacketEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.utils.PreInit;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.util.math.Vec3d;

import static com.gundi.client.GundiClient.mc;

/**
 * Counts server position corrections ("rubberbands"). Only watches; it never changes movement.
 * <p>
 * A position packet counts as a setback when it moves the player less than {@link #MAX_SETBACK_DISTANCE} blocks.
 * Anything further is treated as a real teleport (/home, /tpa, /spawn, portals). The first seconds after joining or
 * respawning are ignored, because the server always sends a position then.
 */
public class SetbackTracker {
    /** Corrections further than this are teleports, not setbacks. */
    public static final double MAX_SETBACK_DISTANCE = 64;
    private static final long GRACE_MS = 3000;
    private static final int HISTORY = 64;

    private static final long[] times = new long[HISTORY];
    private static int head;
    private static int total;
    private static volatile long lastSetbackMs = -1;
    private static long ignoreUntil;

    // Handed from the network thread to the main thread.
    private static volatile boolean pending;
    private static volatile double pendingDistance;

    private SetbackTracker() {
    }

    @PreInit
    public static void init() {
        GundiClient.EVENT_BUS.subscribe(SetbackTracker.class);
    }

    @EventHandler
    private static void onGameJoined(GameJoinedEvent event) {
        reset();
    }

    @EventHandler
    private static void onPacket(PacketEvent.Receive event) {
        if (event.packet instanceof PlayerRespawnS2CPacket) {
            ignoreUntil = System.currentTimeMillis() + GRACE_MS;
            return;
        }
        if (!(event.packet instanceof PlayerPositionLookS2CPacket packet) || mc.player == null) return;

        long now = System.currentTimeMillis();
        if (now < ignoreUntil) return;

        Vec3d change = packet.change().position();
        double x = packet.relatives().contains(PositionFlag.X) ? mc.player.getX() + change.x : change.x;
        double y = packet.relatives().contains(PositionFlag.Y) ? mc.player.getY() + change.y : change.y;
        double z = packet.relatives().contains(PositionFlag.Z) ? mc.player.getZ() + change.z : change.z;

        double dx = x - mc.player.getX(), dy = y - mc.player.getY(), dz = z - mc.player.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance > MAX_SETBACK_DISTANCE) return;

        synchronized (times) {
            times[head] = now;
            head = (head + 1) % HISTORY;
            total++;
        }
        lastSetbackMs = now;
        pendingDistance = distance;
        pending = true;
    }

    @EventHandler
    private static void onTick(TickEvent.Post event) {
        if (!pending) return;
        pending = false;
        GundiClient.EVENT_BUS.post(SetbackEvent.get(pendingDistance, recent(10)));
    }

    /** Setbacks in the last {@code seconds} seconds (counts at most the last 64). */
    public static int recent(int seconds) {
        long since = System.currentTimeMillis() - seconds * 1000L;
        int count = 0;
        synchronized (times) {
            for (long t : times) if (t != 0 && t >= since) count++;
        }
        return count;
    }

    /** Time of the last setback in ms (System.currentTimeMillis), or -1 if there was none this session. */
    public static long lastSetbackMs() {
        return lastSetbackMs;
    }

    /** Setbacks since joining the server. */
    public static int total() {
        return total;
    }

    public static void reset() {
        synchronized (times) {
            java.util.Arrays.fill(times, 0);
            head = 0;
            total = 0;
        }
        lastSetbackMs = -1;
        pending = false;
        ignoreUntil = System.currentTimeMillis() + GRACE_MS;
    }
}
