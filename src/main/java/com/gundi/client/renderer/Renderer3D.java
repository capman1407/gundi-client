/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.renderer;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.gundi.client.systems.config.Config;
import com.gundi.client.utils.render.RenderUtils;
import com.gundi.client.utils.render.color.Color;
import com.gundi.client.utils.world.Dir;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public class Renderer3D {
    public final MeshBuilder lines;
    public final MeshBuilder triangles;
    private final RenderPipeline linesPipeline;
    private final RenderPipeline trianglesPipeline;

    public Renderer3D(RenderPipeline lines, RenderPipeline triangles) {
        this.lines = new MeshBuilder(lines);
        this.triangles = new MeshBuilder(triangles);
        this.linesPipeline = lines;
        this.trianglesPipeline = triangles;
    }

    // World style
    //
    // A styled renderer uses the world_styled shader, which fades shapes out near the camera (Config "3d-near-fade").
    // When it also has visible and hidden pipelines, it draws twice: in full where the shape is in front of terrain, and
    // at Config "3d-occluded-opacity" where it is behind. At opacity 1 it draws once with the see-through pipelines.

    private boolean styled;
    private RenderPipeline visibleLines, visibleTriangles, hiddenLines, hiddenTriangles;

    /** Uses the world_styled shader. The pipelines given to the constructor must be WORLD_STYLED ones. */
    public Renderer3D styled() {
        styled = true;
        return this;
    }

    /** Enables dimming behind terrain for a see-through renderer. */
    public Renderer3D occlusion(RenderPipeline visibleLines, RenderPipeline visibleTriangles, RenderPipeline hiddenLines, RenderPipeline hiddenTriangles) {
        this.visibleLines = visibleLines;
        this.visibleTriangles = visibleTriangles;
        this.hiddenLines = hiddenLines;
        this.hiddenTriangles = hiddenTriangles;
        return styled();
    }

    public void begin() {
        lines.begin();
        triangles.begin();
        updateThickLines();
    }

    // Thick lines
    //
    // With Config "3d-line-width" above 1, line() and boxLines() draw each segment as a camera-facing quad in the
    // triangle mesh instead of a 1-pixel DEBUG_LINES line. The quad is widened per end by the distance to the camera,
    // so it keeps the same width in pixels near and far. Code that writes to `lines` directly stays thin.

    private boolean thick;
    private double camX, camY, camZ;
    /** World units per framebuffer pixel at distance 1 from the camera, times half the line width. */
    private double halfWidthPerDistance;

    private void updateThickLines() {
        Config config = Config.get();
        double width = config != null ? config.lineWidth.get() : 1;
        MinecraftClient mc = MinecraftClient.getInstance();
        thick = width > 1.05 && mc.gameRenderer != null && mc.getWindow() != null;
        if (!thick) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        camX = cam.x;
        camY = cam.y;
        camZ = cam.z;

        // projection.m11 = 1 / tan(fov / 2), so one pixel spans 2 / (m11 * height) world units at distance 1.
        double m11 = RenderUtils.projection.m11();
        int height = mc.getWindow().getFramebufferHeight();
        if (m11 <= 0 || height <= 0) {
            thick = false;
            return;
        }
        halfWidthPerDistance = width / (m11 * height);
    }

    private void thickLine(double x1, double y1, double z1, double x2, double y2, double z2, Color color1, Color color2) {
        double dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;

        // Side direction: perpendicular to the segment and to the view ray at its midpoint.
        double vx = (x1 + x2) / 2 - camX, vy = (y1 + y2) / 2 - camY, vz = (z1 + z2) / 2 - camZ;
        double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
        double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (len < 1e-9) return;
        sx /= len;
        sy /= len;
        sz /= len;

        double w1 = halfWidthPerDistance * Math.sqrt(sq(x1 - camX) + sq(y1 - camY) + sq(z1 - camZ));
        double w2 = halfWidthPerDistance * Math.sqrt(sq(x2 - camX) + sq(y2 - camY) + sq(z2 - camZ));

        triangles.ensureQuadCapacity();
        triangles.quad(
            triangles.vec3(x1 - sx * w1, y1 - sy * w1, z1 - sz * w1).color(color1).next(),
            triangles.vec3(x1 + sx * w1, y1 + sy * w1, z1 + sz * w1).color(color1).next(),
            triangles.vec3(x2 + sx * w2, y2 + sy * w2, z2 + sz * w2).color(color2).next(),
            triangles.vec3(x2 - sx * w2, y2 - sy * w2, z2 - sz * w2).color(color2).next()
        );
    }

    private static double sq(double v) {
        return v * v;
    }

    @SuppressWarnings("Duplicates")
    private void thickBoxLines(double x1, double y1, double z1, double x2, double y2, double z2, Color c, int excludeDir) {
        boolean all = excludeDir == 0;

        // Bottom to top
        if (all || (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.NORTH))) thickLine(x1, y1, z1, x1, y2, z1, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.SOUTH))) thickLine(x1, y1, z2, x1, y2, z2, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.NORTH))) thickLine(x2, y1, z1, x2, y2, z1, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.SOUTH))) thickLine(x2, y1, z2, x2, y2, z2, c, c);

        // Bottom loop
        if (all || (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.DOWN))) thickLine(x1, y1, z1, x1, y1, z2, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.DOWN))) thickLine(x2, y1, z1, x2, y1, z2, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.NORTH) && Dir.isNot(excludeDir, Dir.DOWN))) thickLine(x1, y1, z1, x2, y1, z1, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.SOUTH) && Dir.isNot(excludeDir, Dir.DOWN))) thickLine(x1, y1, z2, x2, y1, z2, c, c);

        // Top loop
        if (all || (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.UP))) thickLine(x1, y2, z1, x1, y2, z2, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.UP))) thickLine(x2, y2, z1, x2, y2, z2, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.NORTH) && Dir.isNot(excludeDir, Dir.UP))) thickLine(x1, y2, z1, x2, y2, z1, c, c);
        if (all || (Dir.isNot(excludeDir, Dir.SOUTH) && Dir.isNot(excludeDir, Dir.UP))) thickLine(x1, y2, z2, x2, y2, z2, c, c);
    }

    public void render(MatrixStack matrices) {
        if (!styled) {
            draw(linesPipeline, lines, matrices, null);
            draw(trianglesPipeline, triangles, matrices, null);
            return;
        }

        Config config = Config.get();
        float fadeEnd = config != null ? config.nearFade.get().floatValue() : 0;
        float fadeStart = fadeEnd * 0.35f;
        float hidden = config != null ? config.occludedOpacity.get().floatValue() : 1;

        if (visibleLines == null || hidden >= 0.999f) {
            GpuBufferSlice style = WorldStyleUniforms.write(fadeStart, fadeEnd, 1);
            draw(linesPipeline, lines, matrices, style);
            draw(trianglesPipeline, triangles, matrices, style);
            return;
        }

        // Each mesh is drawn twice: in full where it is in front of terrain, dimmed where it is behind.
        GpuBufferSlice full = WorldStyleUniforms.write(fadeStart, fadeEnd, 1);
        draw(visibleLines, lines, matrices, full);
        draw(visibleTriangles, triangles, matrices, full);

        if (hidden <= 0.001f) return;
        GpuBufferSlice dim = WorldStyleUniforms.write(fadeStart, fadeEnd, hidden);
        draw(hiddenLines, lines, matrices, dim);
        draw(hiddenTriangles, triangles, matrices, dim);
    }

    private static void draw(RenderPipeline pipeline, MeshBuilder mesh, MatrixStack matrices, GpuBufferSlice style) {
        MeshRenderer renderer = MeshRenderer.begin()
            .attachments(MinecraftClient.getInstance().getFramebuffer())
            .pipeline(pipeline)
            .mesh(mesh, matrices);
        if (style != null) renderer.uniform("WorldStyle", style);
        renderer.end();
    }

    // Lines

    public void line(double x1, double y1, double z1, double x2, double y2, double z2, Color color1, Color color2) {
        if (thick) {
            thickLine(x1, y1, z1, x2, y2, z2, color1, color2);
            return;
        }

        lines.ensureLineCapacity();

        lines.line(
            lines.vec3(x1, y1, z1).color(color1).next(),
            lines.vec3(x2, y2, z2).color(color2).next()
        );
    }

    public void line(double x1, double y1, double z1, double x2, double y2, double z2, Color color) {
        line(x1, y1, z1, x2, y2, z2, color, color);
    }

    @SuppressWarnings("Duplicates")
    public void boxLines(double x1, double y1, double z1, double x2, double y2, double z2, Color color, int excludeDir) {
        if (thick) {
            thickBoxLines(x1, y1, z1, x2, y2, z2, color, excludeDir);
            return;
        }

        lines.ensureCapacity(8, 24);

        int blb = lines.vec3(x1, y1, z1).color(color).next();
        int blf = lines.vec3(x1, y1, z2).color(color).next();
        int brb = lines.vec3(x2, y1, z1).color(color).next();
        int brf = lines.vec3(x2, y1, z2).color(color).next();
        int tlb = lines.vec3(x1, y2, z1).color(color).next();
        int tlf = lines.vec3(x1, y2, z2).color(color).next();
        int trb = lines.vec3(x2, y2, z1).color(color).next();
        int trf = lines.vec3(x2, y2, z2).color(color).next();

        if (excludeDir == 0) {
            // Bottom to top
            lines.line(blb, tlb);
            lines.line(blf, tlf);
            lines.line(brb, trb);
            lines.line(brf, trf);

            // Bottom loop
            lines.line(blb, blf);
            lines.line(brb, brf);
            lines.line(blb, brb);
            lines.line(blf, brf);

            // Top loop
            lines.line(tlb, tlf);
            lines.line(trb, trf);
            lines.line(tlb, trb);
            lines.line(tlf, trf);
        }
        else {
            // Bottom to top
            if (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.NORTH)) lines.line(blb, tlb);
            if (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.SOUTH)) lines.line(blf, tlf);
            if (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.NORTH)) lines.line(brb, trb);
            if (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.SOUTH)) lines.line(brf, trf);

            // Bottom loop
            if (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.DOWN)) lines.line(blb, blf);
            if (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.DOWN)) lines.line(brb, brf);
            if (Dir.isNot(excludeDir, Dir.NORTH) && Dir.isNot(excludeDir, Dir.DOWN)) lines.line(blb, brb);
            if (Dir.isNot(excludeDir, Dir.SOUTH) && Dir.isNot(excludeDir, Dir.DOWN)) lines.line(blf, brf);

            // Top loop
            if (Dir.isNot(excludeDir, Dir.WEST) && Dir.isNot(excludeDir, Dir.UP)) lines.line(tlb, tlf);
            if (Dir.isNot(excludeDir, Dir.EAST) && Dir.isNot(excludeDir, Dir.UP)) lines.line(trb, trf);
            if (Dir.isNot(excludeDir, Dir.NORTH) && Dir.isNot(excludeDir, Dir.UP)) lines.line(tlb, trb);
            if (Dir.isNot(excludeDir, Dir.SOUTH) && Dir.isNot(excludeDir, Dir.UP)) lines.line(tlf, trf);
        }
    }

    public void blockLines(int x, int y, int z, Color color, int excludeDir) {
        boxLines(x, y, z, x + 1, y + 1, z + 1, color, excludeDir);
    }

    // Quads

    public void quad(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color topLeft, Color topRight, Color bottomRight, Color bottomLeft) {
        triangles.ensureQuadCapacity();

        triangles.quad(
            triangles.vec3(x1, y1, z1).color(bottomLeft).next(),
            triangles.vec3(x2, y2, z2).color(topLeft).next(),
            triangles.vec3(x3, y3, z3).color(topRight).next(),
            triangles.vec3(x4, y4, z4).color(bottomRight).next()
        );
    }

    public void quad(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color color) {
        quad(x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, color, color, color, color);
    }

    public void quadVertical(double x1, double y1, double z1, double x2, double y2, double z2, Color color) {
        quad(x1, y1, z1, x1, y2, z1, x2, y2, z2, x2, y1, z2, color);
    }

    public void quadHorizontal(double x1, double y, double z1, double x2, double z2, Color color) {
        quad(x1, y, z1, x1, y, z2, x2, y, z2, x2, y, z1, color);
    }

    public void gradientQuadVertical(double x1, double y1, double z1, double x2, double y2, double z2, Color topColor, Color bottomColor) {
        quad(x1, y1, z1, x1, y2, z1, x2, y2, z2, x2, y1, z2, topColor, topColor, bottomColor, bottomColor);
    }

    // Sides

    @SuppressWarnings("Duplicates")
    public void side(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color sideColor, Color lineColor, ShapeMode mode) {
        if (mode.lines() && thick) {
            thickLine(x1, y1, z1, x2, y2, z2, lineColor, lineColor);
            thickLine(x2, y2, z2, x3, y3, z3, lineColor, lineColor);
            thickLine(x3, y3, z3, x4, y4, z4, lineColor, lineColor);
            thickLine(x4, y4, z4, x1, y1, z1, lineColor, lineColor);
        } else if (mode.lines()) {
            lines.ensureCapacity(4, 8);

            int i1 = lines.vec3(x1, y1, z1).color(lineColor).next();
            int i2 = lines.vec3(x2, y2, z2).color(lineColor).next();
            int i3 = lines.vec3(x3, y3, z3).color(lineColor).next();
            int i4 = lines.vec3(x4, y4, z4).color(lineColor).next();

            lines.line(i1, i2);
            lines.line(i2, i3);
            lines.line(i3, i4);
            lines.line(i4, i1);
        }

        if (mode.sides()) {
            quad(x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, sideColor);
        }
    }

    public void sideVertical(double x1, double y1, double z1, double x2, double y2, double z2, Color sideColor, Color lineColor, ShapeMode mode) {
        side(x1, y1, z1, x1, y2, z1, x2, y2, z2, x2, y1, z2, sideColor, lineColor, mode);
    }

    public void sideHorizontal(double x1, double y, double z1, double x2, double z2, Color sideColor, Color lineColor, ShapeMode mode) {
        side(x1, y, z1, x1, y, z2, x2, y, z2, x2, y, z1, sideColor, lineColor, mode);
    }

    // Boxes

    @SuppressWarnings("Duplicates")
    public void boxSides(double x1, double y1, double z1, double x2, double y2, double z2, Color color, int excludeDir) {
        triangles.ensureCapacity(8, 36);

        int blb = triangles.vec3(x1, y1, z1).color(color).next();
        int blf = triangles.vec3(x1, y1, z2).color(color).next();
        int brb = triangles.vec3(x2, y1, z1).color(color).next();
        int brf = triangles.vec3(x2, y1, z2).color(color).next();
        int tlb = triangles.vec3(x1, y2, z1).color(color).next();
        int tlf = triangles.vec3(x1, y2, z2).color(color).next();
        int trb = triangles.vec3(x2, y2, z1).color(color).next();
        int trf = triangles.vec3(x2, y2, z2).color(color).next();

        if (excludeDir == 0) {
            // Bottom to top
            triangles.quad(blb, blf, tlf, tlb);
            triangles.quad(brb, trb, trf, brf);
            triangles.quad(blb, tlb, trb, brb);
            triangles.quad(blf, brf, trf, tlf);

            // Bottom
            triangles.quad(blb, brb, brf, blf);

            // Top
            triangles.quad(tlb, tlf, trf, trb);
        }
        else {
            // Bottom to top
            if (Dir.isNot(excludeDir, Dir.WEST)) triangles.quad(blb, blf, tlf, tlb);
            if (Dir.isNot(excludeDir, Dir.EAST)) triangles.quad(brb, trb, trf, brf);
            if (Dir.isNot(excludeDir, Dir.NORTH)) triangles.quad(blb, tlb, trb, brb);
            if (Dir.isNot(excludeDir, Dir.SOUTH)) triangles.quad(blf, brf, trf, tlf);

            // Bottom
            if (Dir.isNot(excludeDir, Dir.DOWN)) triangles.quad(blb, brb, brf, blf);

            // Top
            if (Dir.isNot(excludeDir, Dir.UP)) triangles.quad(tlb, tlf, trf, trb);
        }
    }

    public void blockSides(int x, int y, int z, Color color, int excludeDir) {
        boxSides(x, y, z, x + 1, y + 1, z + 1, color, excludeDir);
    }

    public void box(double x1, double y1, double z1, double x2, double y2, double z2, Color sideColor, Color lineColor, ShapeMode mode, int excludeDir) {
        if (mode.lines()) boxLines(x1, y1, z1, x2, y2, z2, lineColor, excludeDir);
        if (mode.sides()) boxSides(x1, y1, z1, x2, y2, z2, sideColor, excludeDir);
    }

    public void box(BlockPos pos, Color sideColor, Color lineColor, ShapeMode mode, int excludeDir) {
        if (mode.lines()) boxLines(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, lineColor, excludeDir);
        if (mode.sides()) boxSides(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, sideColor, excludeDir);
    }

    public void box(Box box, Color sideColor, Color lineColor, ShapeMode mode, int excludeDir) {
        if (mode.lines()) boxLines(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, lineColor, excludeDir);
        if (mode.sides()) boxSides(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, sideColor, excludeDir);
    }
}
