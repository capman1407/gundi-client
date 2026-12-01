/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.renderer;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.gundi.client.GundiClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.ResourceManager;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public abstract class GundiRenderPipelines {
    private static final List<RenderPipeline> PIPELINES = new ArrayList<>();

    // Snippets

    private static final RenderPipeline.Snippet MESH_UNIFORMS = RenderPipeline.builder()
        .withUniform("MeshData", UniformType.UNIFORM_BUFFER)
        .buildSnippet();

    // World

    public static final RenderPipeline WORLD_COLORED = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/world_colored"))
        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline WORLD_COLORED_LINES = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLineSmooth()
        .withLocation(GundiClient.identifier("pipeline/world_colored_lines"))
        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline WORLD_COLORED_DEPTH = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/world_colored_depth"))
        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline WORLD_COLORED_LINES_DEPTH = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLineSmooth()
        .withLocation(GundiClient.identifier("pipeline/world_colored_lines_depth"))
        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    // World, styled (Renderer3D): near fade and dimming behind terrain, see world_styled.frag.
    // Hidden pipelines only draw where the shape is behind something (GREATER depth test).

    public static final RenderPipeline WORLD_STYLED = add(styled("world_styled", VertexFormat.DrawMode.TRIANGLES, DepthTestFunction.NO_DEPTH_TEST));
    public static final RenderPipeline WORLD_STYLED_LINES = add(styled("world_styled_lines", VertexFormat.DrawMode.DEBUG_LINES, DepthTestFunction.NO_DEPTH_TEST));
    public static final RenderPipeline WORLD_STYLED_DEPTH = add(styled("world_styled_depth", VertexFormat.DrawMode.TRIANGLES, DepthTestFunction.LEQUAL_DEPTH_TEST));
    public static final RenderPipeline WORLD_STYLED_LINES_DEPTH = add(styled("world_styled_lines_depth", VertexFormat.DrawMode.DEBUG_LINES, DepthTestFunction.LEQUAL_DEPTH_TEST));
    public static final RenderPipeline WORLD_STYLED_HIDDEN = add(styled("world_styled_hidden", VertexFormat.DrawMode.TRIANGLES, DepthTestFunction.GREATER_DEPTH_TEST));
    public static final RenderPipeline WORLD_STYLED_LINES_HIDDEN = add(styled("world_styled_lines_hidden", VertexFormat.DrawMode.DEBUG_LINES, DepthTestFunction.GREATER_DEPTH_TEST));

    private static RenderPipeline styled(String name, VertexFormat.DrawMode mode, DepthTestFunction depth) {
        ExtendedRenderPipelineBuilder builder = new ExtendedRenderPipelineBuilder(MESH_UNIFORMS);
        if (mode == VertexFormat.DrawMode.DEBUG_LINES) builder.withLineSmooth();
        return builder
            .withLocation(GundiClient.identifier("pipeline/" + name))
            .withVertexFormat(VertexFormats.POSITION_COLOR, mode)
            .withVertexShader(GundiClient.identifier("shaders/world_styled.vert"))
            .withFragmentShader(GundiClient.identifier("shaders/world_styled.frag"))
            .withUniform("WorldStyle", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(depth)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .build();
    }

    // UI

    public static final RenderPipeline UI_COLORED = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui_colored"))
        .withVertexFormat(GundiVertexFormats.POS2_COLOR, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(true)
        .build()
    );

    public static final RenderPipeline UI_COLORED_LINES = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui_colored_lines"))
        .withVertexFormat(GundiVertexFormats.POS2_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
        .withVertexShader(GundiClient.identifier("shaders/pos_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_color.frag"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(true)
        .build()
    );

    public static final RenderPipeline UI_TEXTURED = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui_textured"))
        .withVertexFormat(GundiVertexFormats.POS2_TEXTURE_COLOR, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/pos_tex_color.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/pos_tex_color.frag"))
        .withSampler("u_Texture")
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(true)
        .build()
    );

    public static final RenderPipeline UI_TEXT = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui_text"))
        .withVertexFormat(GundiVertexFormats.POS2_TEXTURE_COLOR, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/text.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/text.frag"))
        .withSampler("u_Texture")
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(true)
        .build()
    );

    // GUI v2

    public static final RenderPipeline UI_SDF = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui/sdf"))
        .withVertexFormat(GundiVertexFormats.UI_SDF, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/ui/sdf.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/ui/sdf.frag"))
        .withUniform("ClipData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline UI_GLASS = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/ui/glass"))
        .withVertexFormat(GundiVertexFormats.UI_SDF, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/ui/sdf.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/ui/glass.frag"))
        .withSampler("u_Texture")
        .withUniform("ClipData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    // Post Process

    public static final RenderPipeline POST_OUTLINE = add(new ExtendedRenderPipelineBuilder()
        .withLocation(GundiClient.identifier("pipeline/post/outline"))
        .withVertexFormat(GundiVertexFormats.POS2, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/post-process/base.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/post-process/outline.frag"))
        .withSampler("u_Texture")
        .withUniform("PostData", UniformType.UNIFORM_BUFFER)
        .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline POST_IMAGE = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/post/image"))
        .withVertexFormat(GundiVertexFormats.POS2, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/post-process/base.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/post-process/image.frag"))
        .withSampler("u_Texture")
        .withSampler("u_TextureI")
        .withUniform("PostData", UniformType.UNIFORM_BUFFER)
        .withUniform("ImageData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    // Blur

    public static final RenderPipeline BLUR_DOWN = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/blur/down"))
        .withVertexFormat(GundiVertexFormats.POS2, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/blur.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/blur_down.frag"))
        .withSampler("u_Texture")
        .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline BLUR_UP = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/blur/up"))
        .withVertexFormat(GundiVertexFormats.POS2, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/blur.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/blur_up.frag"))
        .withSampler("u_Texture")
        .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    public static final RenderPipeline BLUR_PASSTHROUGH = add(new ExtendedRenderPipelineBuilder(MESH_UNIFORMS)
        .withLocation(GundiClient.identifier("pipeline/blur/up"))
        .withVertexFormat(GundiVertexFormats.POS2, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(GundiClient.identifier("shaders/passthrough.vert"))
        .withFragmentShader(GundiClient.identifier("shaders/passthrough.frag"))
        .withSampler("u_Texture")
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build()
    );

    private static RenderPipeline add(RenderPipeline pipeline) {
        PIPELINES.add(pipeline);
        return pipeline;
    }

    /** False until the shaders have been compiled once. Nothing that draws with these pipelines may run before. */
    private static volatile boolean ready;

    public static boolean isReady() {
        return ready;
    }

    public static void precompile() {
        precompileAll();
        ready = true;
    }

    private static void precompileAll() {
        GpuDevice device = RenderSystem.getDevice();
        ResourceManager resources = MinecraftClient.getInstance().getResourceManager();

        for (RenderPipeline pipeline : PIPELINES) {
            device.precompilePipeline(pipeline, (identifier, shaderType) -> {
                var resource = resources.getResource(identifier).get();

                try (var in = resource.getInputStream()) {
                    return IOUtils.toString(in, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    private GundiRenderPipelines() {}
}
