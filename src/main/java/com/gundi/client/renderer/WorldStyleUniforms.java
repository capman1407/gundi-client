/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.renderer;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import net.minecraft.client.gl.DynamicUniformStorage;

import java.nio.ByteBuffer;

/** The WorldStyle uniform of the world_styled shader: near fade start and end, and an alpha multiplier. */
public final class WorldStyleUniforms {
    private static final int SIZE = new Std140SizeCalculator().putVec4().get();

    private static final DynamicUniformStorage<Data> STORAGE = new DynamicUniformStorage<>("Gundi - World style UBO", SIZE, 8);

    private WorldStyleUniforms() {}

    public static void flipFrame() {
        STORAGE.clear();
    }

    public static GpuBufferSlice write(float fadeStart, float fadeEnd, float alpha) {
        return STORAGE.write(new Data(fadeStart, fadeEnd, alpha));
    }

    private record Data(float fadeStart, float fadeEnd, float alpha) implements DynamicUniformStorage.Uploadable {
        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer).putVec4(fadeStart, fadeEnd, alpha, 0);
        }
    }
}
