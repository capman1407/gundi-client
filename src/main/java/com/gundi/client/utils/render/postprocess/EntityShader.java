package com.gundi.client.utils.render.postprocess;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.gundi.client.mixininterface.IWorldRenderer;
import com.gundi.client.utils.render.CustomOutlineVertexConsumerProvider;
import net.minecraft.entity.Entity;

import static com.gundi.client.GundiClient.mc;

public abstract class EntityShader extends PostProcessShader {
    public final CustomOutlineVertexConsumerProvider vertexConsumerProvider;

    protected EntityShader(RenderPipeline pipeline) {
        super(pipeline);
        this.vertexConsumerProvider = new CustomOutlineVertexConsumerProvider();
    }

    public abstract boolean shouldDraw(Entity entity);

    @Override
    protected void preDraw() {
        ((IWorldRenderer) mc.worldRenderer).gundi$pushEntityOutlineFramebuffer(framebuffer);
    }

    @Override
    protected void postDraw() {
        ((IWorldRenderer) mc.worldRenderer).gundi$popEntityOutlineFramebuffer();
    }

    public void submitVertices() {
        submitVertices(vertexConsumerProvider::draw);
    }
}
