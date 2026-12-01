package com.gundi.client.ui.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import net.minecraft.client.gl.DynamicUniformStorage;

import java.nio.ByteBuffer;

/** The "ClipData" uniform block the GUI v2 shaders use for rounded clipping. Cleared every frame. */
public final class ClipUniforms {
    private static final int SIZE = new Std140SizeCalculator()
        .putVec4()
        .putVec4()
        .putVec4()
        .get();

    private static final Data DATA = new Data();
    // Sized for a busy GUI frame up front, so it doesn't grow (and log it) on the first frames.
    private static final DynamicUniformStorage<Data> STORAGE = new DynamicUniformStorage<>("Gundi - UI Clip UBO", SIZE, 256);

    private ClipUniforms() {}

    public static void flipFrame() {
        STORAGE.clear();
    }

    /** No clipping. */
    public static GpuBufferSlice none(float framebufferHeight) {
        DATA.enabled = false;
        DATA.screenHeight = framebufferHeight;
        return STORAGE.write(DATA);
    }

    /** Clip to a rounded rect, in framebuffer pixels with a top-left origin. */
    public static GpuBufferSlice rect(float x, float y, float w, float h, float tl, float tr, float br, float bl, float framebufferHeight) {
        DATA.enabled = true;
        DATA.x = x;
        DATA.y = y;
        DATA.w = w;
        DATA.h = h;
        DATA.tl = tl;
        DATA.tr = tr;
        DATA.br = br;
        DATA.bl = bl;
        DATA.screenHeight = framebufferHeight;
        return STORAGE.write(DATA);
    }

    private static final class Data implements DynamicUniformStorage.Uploadable {
        private boolean enabled;
        private float x, y, w, h;
        private float tl, tr, br, bl;
        private float screenHeight;

        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer)
                .putVec4(x, y, w, h)
                .putVec4(tl, tr, br, bl)
                .putVec4(enabled ? 1 : 0, screenHeight, 0, 0);
        }

        @Override
        public boolean equals(Object o) {
            return false;
        }
    }
}
