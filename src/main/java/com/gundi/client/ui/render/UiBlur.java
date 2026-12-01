package com.gundi.client.ui.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.gundi.client.renderer.FixedUniformStorage;
import com.gundi.client.renderer.GundiRenderPipelines;
import com.gundi.client.renderer.MeshRenderer;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.GpuSampler;

import java.nio.ByteBuffer;

import static com.gundi.client.GundiClient.mc;

/**
 * Blurs the current frame once and keeps the result in a texture that glass panels sample.
 * It reuses the dual-Kawase shaders from the Blur module, but never draws over the screen itself.
 */
public final class UiBlur {
    public static final int MAX_STRENGTH = 20;

    // Passes and offset per strength level; same table as the Blur module.
    private static final int[] ITERATIONS = {1, 1, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5};
    private static final float[] OFFSETS = {1.25f, 2.25f, 2f, 3f, 4.25f, 2.5f, 3.25f, 4.25f, 5.5f, 3.25f, 4f, 5f, 6f, 7.25f, 8.25f, 4.5f, 5.25f, 6.25f, 7.25f, 8.5f};

    private static final int LEVELS = 6;
    private static final int TEXTURE_USAGE = 15; // copy, sample and render-attachment, like the Blur module

    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec2().putFloat().get();

    // Must come after every static above: the constructor uses UNIFORM_SIZE, and statics initialize top to bottom.
    public static final UiBlur INSTANCE = new UiBlur();
    private final FixedUniformStorage<BlurData> uniforms = new FixedUniformStorage<>("Gundi - UI Blur UBO", UNIFORM_SIZE, LEVELS);

    private final GpuTextureView[] textures = new GpuTextureView[LEVELS];
    private final BlurData[] uniformData = new BlurData[LEVELS];
    private GpuBufferSlice[] uniformSlices;

    private int width = -1, height = -1;
    private float lastOffset = -1;
    private long lastFrame = -1;

    private UiBlur() {}

    /**
     * Blurs what's on screen right now. Calling it again in the same frame does nothing, so every panel shares one blur.
     * @param strength 1 to {@link #MAX_STRENGTH}
     */
    public void capture(int strength) {
        long frame = UiFrame.id();
        if (frame == lastFrame) return;
        lastFrame = frame;

        resize();

        int level = Math.max(1, Math.min(MAX_STRENGTH, strength)) - 1;
        int iterations = ITERATIONS[level];
        float offset = OFFSETS[level];

        if (offset != lastOffset) {
            writeUniforms(offset);
            lastOffset = offset;
        }

        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        pass(textures[0], mc.getFramebuffer().getColorAttachmentView(), GundiRenderPipelines.BLUR_DOWN, uniformSlices[0], linear);
        for (int i = 0; i < iterations; i++) pass(textures[i + 1], textures[i], GundiRenderPipelines.BLUR_DOWN, uniformSlices[i + 1], linear);
        for (int i = iterations; i >= 1; i--) pass(textures[i - 1], textures[i], GundiRenderPipelines.BLUR_UP, uniformSlices[i - 1], linear);
    }

    /** Makes the next {@link #capture(int)} blur again even if it's the same frame (the screen changed since). */
    public void invalidate() {
        lastFrame = -1;
    }

    /** The blurred frame, the same size as the framebuffer. Only valid after {@link #capture(int)} this frame. */
    public GpuTextureView texture() {
        return textures[0];
    }

    public GpuSampler sampler() {
        return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }

    private void resize() {
        int w = mc.getWindow().getFramebufferWidth();
        int h = mc.getWindow().getFramebufferHeight();
        if (w == width && h == height) return;

        width = w;
        height = h;

        for (int i = 0; i < LEVELS; i++) {
            if (textures[i] != null) textures[i].close();

            int lw = Math.max(1, w >> i), lh = Math.max(1, h >> i);
            textures[i] = RenderSystem.getDevice().createTextureView(
                RenderSystem.getDevice().createTexture("Gundi UI Blur " + i, TEXTURE_USAGE, TextureFormat.RGBA8, lw, lh, 1, 1)
            );
        }

        lastOffset = -1; // texel sizes changed
    }

    private void writeUniforms(float offset) {
        uniforms.clear();

        for (int i = 0; i < LEVELS; i++) {
            uniformData[i] = new BlurData(0.5f / textures[i].getWidth(0), 0.5f / textures[i].getHeight(0), offset);
        }

        uniformSlices = uniforms.writeAll(uniformData);
    }

    private static void pass(GpuTextureView target, GpuTextureView source, RenderPipeline pipeline, GpuBufferSlice ubo, GpuSampler sampler) {
        MeshRenderer.begin()
            .attachments(target, null)
            .pipeline(pipeline)
            .fullscreen()
            .uniform("BlurData", ubo)
            .sampler("u_Texture", source, sampler)
            .end();
    }

    private record BlurData(float halfTexelX, float halfTexelY, float offset) implements DynamicUniformStorage.Uploadable {
        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer)
                .putVec2(halfTexelX, halfTexelY)
                .putFloat(offset);
        }
    }
}
