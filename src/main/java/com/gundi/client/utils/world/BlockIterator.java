/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.world;

import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import com.gundi.client.GundiClient;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.utils.PreInit;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.Pool;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;

import java.util.List;
import java.util.function.BiConsumer;

import static com.gundi.client.GundiClient.mc;

public class BlockIterator {
    private static final Pool<Callback> callbackPool = new Pool<>(Callback::new);
    private static final List<Callback> callbacks = new ReferenceArrayList<>();

    private static final List<Runnable> afterCallbacks = new ReferenceArrayList<>();

    private static final BlockPos.Mutable blockPos = new BlockPos.Mutable();
    private static int hRadius, vRadius;

    private static boolean disableCurrent;

    private BlockIterator() {
    }

    @PreInit
    public static void init() {
        GundiClient.EVENT_BUS.subscribe(BlockIterator.class);
    }

    @EventHandler(priority = EventPriority.LOWEST - 1)
    private static void onTick(TickEvent.Pre event) {
        if (!Utils.canUpdate()) return;

        int px = mc.player.getBlockX();
        int py = mc.player.getBlockY();
        int pz = mc.player.getBlockZ();

        int bottomY = mc.world.getBottomY();
        int topY = mc.world.getTopYInclusive();
        int heightLimit = mc.world.getHeight();

        // Plain indexed loop over the callbacks. The old version called removeIf with a capturing lambda for every
        // block, which allocated thousands of lambdas per tick. Disabled callbacks are nulled out here and dropped below.
        int count = callbacks.size();
        Callback[] active = callbacks.toArray(new Callback[0]);
        int remaining = count;

        for (int x = px - hRadius; x <= px + hRadius && remaining > 0; x++) {
            int dx = Math.abs(x - px);

            for (int z = pz - hRadius; z <= pz + hRadius && remaining > 0; z++) {
                int dz = Math.abs(z - pz);

                // One chunk lookup per column instead of one per block.
                Chunk chunk = mc.world.getChunk(x >> 4, z >> 4);

                for (int y = Math.max(bottomY, py - vRadius); y <= py + vRadius; y++) {
                    if (y > heightLimit) break;

                    blockPos.set(x, y, z);
                    BlockState blockState = y <= topY ? chunk.getBlockState(blockPos) : mc.world.getBlockState(blockPos);

                    int dy = Math.abs(y - py);

                    for (int i = 0; i < count; i++) {
                        Callback callback = active[i];
                        if (callback == null) continue;
                        if (dx > callback.hRadius || dy > callback.vRadius || dz > callback.hRadius) continue;

                        disableCurrent = false;
                        callback.function.accept(blockPos, blockState);

                        if (disableCurrent) {
                            active[i] = null;
                            remaining--;
                        }
                    }

                    if (remaining == 0) break;
                }
            }
        }

        hRadius = 0;
        vRadius = 0;

        callbackPool.freeAll(callbacks);
        callbacks.clear();

        for (Runnable callback : afterCallbacks) callback.run();
        afterCallbacks.clear();
    }

    public static void register(int horizontalRadius, int verticalRadius, BiConsumer<BlockPos, BlockState> function) {
        hRadius = Math.max(hRadius, horizontalRadius);
        vRadius = Math.max(vRadius, verticalRadius);

        Callback callback = callbackPool.get();

        callback.function = function;
        callback.hRadius = horizontalRadius;
        callback.vRadius = verticalRadius;

        callbacks.add(callback);
    }

    public static void disableCurrent() {
        disableCurrent = true;
    }

    public static void after(Runnable callback) {
        afterCallbacks.add(callback);
    }

    private static class Callback {
        public BiConsumer<BlockPos, BlockState> function;
        public int hRadius, vRadius;
    }
}
