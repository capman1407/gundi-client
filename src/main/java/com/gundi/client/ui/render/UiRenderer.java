package com.gundi.client.ui.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.gundi.client.mixininterface.IGameRenderer;
import com.gundi.client.mixininterface.IGpuDevice;
import com.gundi.client.renderer.GundiRenderPipelines;
import com.gundi.client.renderer.MeshBuilder;
import com.gundi.client.renderer.MeshRenderer;
import com.gundi.client.renderer.Renderer2D;
import com.gundi.client.renderer.Texture;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.render.font.UiFonts;
import com.gundi.client.ui.render.font.UiGlyphAtlas;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.IdentityHashMap;

/**
 * GUI v2's renderer. Coordinates are in UI units: framebuffer pixels divided by the GUI scale.
 *
 * <p>Everything drawn between two flushes is batched: glass first, then all shapes, then all text. So within a
 * batch text is always on top of shapes. Call {@link #flush()} between things that overlap (two windows, say) so
 * the later one fully covers the earlier one. Pushing or popping a clip flushes on its own.
 *
 * <p>The transform and alpha stacks are applied on the CPU as vertices are written, so they never break a batch.
 */
public final class UiRenderer {
    public static final UiRenderer INSTANCE = new UiRenderer();

    // Shape types; must match ui/sdf.frag.
    private static final float FILL = 0, OUTLINE = 1, SHADOW = 2, ARC = 3, STAR = 4;

    /** Extra pixels around every quad so the anti-aliased edge has room. */
    private static final double AA_PAD = 1;
    private static final int MAX_DEPTH = 32;
    private static final double FULL_TURN = Math.PI * 2;

    private final MeshBuilder shapes = new MeshBuilder(GundiRenderPipelines.UI_SDF);
    private final MeshBuilder glass = new MeshBuilder(GundiRenderPipelines.UI_GLASS);
    private final IdentityHashMap<UiGlyphAtlas, MeshBuilder> textMeshes = new IdentityHashMap<>();
    private final ArrayList<UiGlyphAtlas> textInBatch = new ArrayList<>();

    private boolean building;
    private double uiScale = 1;
    private boolean glassAvailable;
    private int drawCalls, lastDrawCalls;

    // Transform: screen = ui * scale + (tx, ty)
    private double tx, ty, ts = 1;
    private final double[] transformStack = new double[MAX_DEPTH * 3];
    private int transformDepth;

    // Alpha, multiplied into every color
    private double alpha = 1;
    private final double[] alphaStack = new double[MAX_DEPTH];
    private int alphaDepth;

    // Clip, in framebuffer pixels
    private boolean clipOn;
    private float clipX, clipY, clipW, clipH, clipTL, clipTR, clipBR, clipBL;
    private static final int CLIP_FIELDS = 9;
    private final float[] clipStack = new float[MAX_DEPTH * CLIP_FIELDS];
    private int clipDepth;

    private final Paint solid = new Paint();
    private final Color vertexColor = new Color();

    private UiRenderer() {}

    // Frame

    /**
     * Starts drawing. Call once per screen per frame.
     * @param uiScale framebuffer pixels per UI unit (normally Minecraft's GUI scale)
     * @param blurStrength 0 for no glass this frame, otherwise 1 to {@link UiBlur#MAX_STRENGTH}
     */
    public void begin(double uiScale, int blurStrength) {
        if (building) throw new IllegalStateException("UiRenderer.begin() called twice");
        building = true;

        this.uiScale = uiScale;
        tx = ty = 0;
        ts = uiScale;
        transformDepth = alphaDepth = clipDepth = 0;
        alpha = 1;
        clipOn = false;
        drawCalls = 0;

        glassAvailable = blurStrength > 0;
        if (glassAvailable) UiBlur.INSTANCE.capture(blurStrength);

        shapes.begin();
        glass.begin();
    }

    public void end() {
        if (!building) throw new IllegalStateException("UiRenderer.end() called without begin()");

        flush();
        building = false;
        lastDrawCalls = drawCalls;

        shapes.end();
        glass.end();
    }

    /** Draws everything batched so far. Later drawing covers it completely. */
    public void flush() {
        boolean hasText = !textInBatch.isEmpty();
        if (shapes.getIndicesCount() == 0 && glass.getIndicesCount() == 0 && !hasText) {
            drawItems();
            return;
        }

        int fbHeight = MinecraftClient.getInstance().getWindow().getFramebufferHeight();
        IGpuDevice device = (IGpuDevice) RenderSystem.getDevice();

        if (clipOn) {
            // The hardware scissor cuts everything (text included) to the clip's box; the shader rounds the corners.
            int x = (int) Math.floor(clipX), y = (int) Math.floor(clipY);
            int w = (int) Math.ceil(clipX + clipW) - x, h = (int) Math.ceil(clipY + clipH) - y;
            device.gundi$pushScissor(x, fbHeight - y - h, Math.max(w, 0), Math.max(h, 0));
        }

        GpuBufferSlice clip = clipOn
            ? ClipUniforms.rect(clipX, clipY, clipW, clipH, clipTL, clipTR, clipBR, clipBL, fbHeight)
            : ClipUniforms.none(fbHeight);

        if (glass.getIndicesCount() > 0 && glassAvailable) {
            MeshRenderer.begin()
                .attachments(MinecraftClient.getInstance().getFramebuffer())
                .pipeline(GundiRenderPipelines.UI_GLASS)
                .mesh(glass)
                .uniform("ClipData", clip)
                .sampler("u_Texture", UiBlur.INSTANCE.texture(), UiBlur.INSTANCE.sampler())
                .end();
            drawCalls++;
        } else glass.end();

        if (shapes.getIndicesCount() > 0) {
            MeshRenderer.begin()
                .attachments(MinecraftClient.getInstance().getFramebuffer())
                .pipeline(GundiRenderPipelines.UI_SDF)
                .mesh(shapes)
                .uniform("ClipData", clip)
                .end();
            drawCalls++;
        } else shapes.end();

        for (UiGlyphAtlas atlas : textInBatch) {
            MeshRenderer.begin()
                .attachments(MinecraftClient.getInstance().getFramebuffer())
                .pipeline(GundiRenderPipelines.UI_TEXT)
                .mesh(textMeshes.get(atlas))
                .sampler("u_Texture", atlas.texture.getGlTextureView(), atlas.texture.getSampler())
                .end();
            drawCalls++;
        }
        textInBatch.clear();

        if (clipOn) device.gundi$popScissor();

        shapes.begin();
        glass.begin();
        drawItems();
    }

    // Item icons

    private record QueuedItem(ItemStack stack, float x, float y, float size, boolean overlay) {}
    private final ArrayList<QueuedItem> items = new ArrayList<>();

    /**
     * An item icon, {@code size} UI units square, with its top-left at (x, y). It's drawn by vanilla's item renderer
     * when the batch is flushed, after the shapes and text queued before it, and cut to the current clip's box.
     * Items can't fade, so it's skipped while the alpha is below one half.
     */
    public void item(ItemStack stack, double x, double y, double size) {
        if (stack == null || stack.isEmpty() || alpha < 0.5) return;
        items.add(new QueuedItem(stack, (float) (x * ts + tx), (float) (y * ts + ty), (float) (size * ts), false));
    }

    /** Like {@link #item(ItemStack, double, double, double)}, with the stack count and durability bar on top. */
    public void itemWithCount(ItemStack stack, double x, double y, double size) {
        if (stack == null || stack.isEmpty() || alpha < 0.5) return;
        items.add(new QueuedItem(stack, (float) (x * ts + tx), (float) (y * ts + ty), (float) (size * ts), true));
    }

    // Textures (player heads)

    private record QueuedTexture(Texture texture, float x, float y, float size, double rotation, float alpha) {}
    private final ArrayList<QueuedTexture> textures = new ArrayList<>();

    /**
     * A texture (a player head, say), {@code size} UI units square, rotated by {@code rotation} degrees. Drawn at the
     * next flush, after what was queued before it, like {@link #item}.
     */
    public void texture(Texture texture, double x, double y, double size, double rotation) {
        if (texture == null || alpha <= 0.01) return;
        textures.add(new QueuedTexture(texture, (float) (x * ts + tx), (float) (y * ts + ty), (float) (size * ts), rotation, (float) alpha));
    }

    private void drawTextures() {
        if (textures.isEmpty()) return;

        int fbHeight = MinecraftClient.getInstance().getWindow().getFramebufferHeight();
        IGpuDevice device = (IGpuDevice) RenderSystem.getDevice();
        if (clipOn) {
            int x = (int) Math.floor(clipX), y = (int) Math.floor(clipY);
            int w = (int) Math.ceil(clipX + clipW) - x, h = (int) Math.ceil(clipY + clipH) - y;
            device.gundi$pushScissor(x, fbHeight - y - h, Math.max(w, 0), Math.max(h, 0));
        }

        Color white = new Color(255, 255, 255);
        for (QueuedTexture t : textures) {
            white.a = (int) (t.alpha * 255);
            Renderer2D.TEXTURE.begin();
            Renderer2D.TEXTURE.texQuad(t.x, t.y, t.size, t.size, t.rotation, 0, 0, 1, 1, white);
            Renderer2D.TEXTURE.render(t.texture.getGlTextureView(), t.texture.getSampler());
            drawCalls++;
        }
        textures.clear();

        if (clipOn) device.gundi$popScissor();
    }

    private void drawItems() {
        drawTextures();
        if (items.isEmpty()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        double gui = mc.getWindow().getScaleFactor();
        boolean clip = clipOn;
        int x1 = (int) Math.floor(clipX / gui), y1 = (int) Math.floor(clipY / gui);
        int x2 = (int) Math.ceil((clipX + clipW) / gui), y2 = (int) Math.ceil((clipY + clipH) / gui);

        ((IGameRenderer) mc.gameRenderer).gundi$drawGui(context -> {
            if (clip) context.enableScissor(x1, y1, x2, y2);
            Matrix3x2fStack matrices = context.getMatrices();
            for (QueuedItem item : items) {
                matrices.pushMatrix();
                matrices.translate((float) (item.x / gui), (float) (item.y / gui));
                matrices.scale((float) (item.size / gui / 16));
                context.drawItem(item.stack, 0, 0);
                if (item.overlay) context.drawStackOverlay(mc.textRenderer, item.stack, 0, 0);
                matrices.popMatrix();
            }
            if (clip) context.disableScissor();
        });

        items.clear();
    }

    /** Draw calls in the last finished frame, for the debug overlay. */
    public int lastDrawCalls() {
        return lastDrawCalls;
    }

    public double uiScale() {
        return uiScale;
    }

    // Transform stack

    public void pushTransform() {
        int i = transformDepth++ * 3;
        transformStack[i] = tx;
        transformStack[i + 1] = ty;
        transformStack[i + 2] = ts;
    }

    public void popTransform() {
        int i = --transformDepth * 3;
        tx = transformStack[i];
        ty = transformStack[i + 1];
        ts = transformStack[i + 2];
    }

    public void translate(double x, double y) {
        tx += x * ts;
        ty += y * ts;
    }

    /** Scales everything drawn after this around the point (px, py), in UI units. */
    public void scale(double s, double px, double py) {
        double sx = px * ts + tx, sy = py * ts + ty;
        tx = (tx - sx) * s + sx;
        ty = (ty - sy) * s + sy;
        ts *= s;
    }

    // Alpha stack

    /** Multiplies the alpha of everything drawn until {@link #popAlpha()}. Nests. */
    public void pushAlpha(double a) {
        alphaStack[alphaDepth++] = alpha;
        alpha *= Math.max(0, Math.min(1, a));
    }

    public void popAlpha() {
        alpha = alphaStack[--alphaDepth];
    }

    public double alpha() {
        return alpha;
    }

    // Clip stack

    /** Clips everything drawn until {@link #popClip()} to a rounded rect, intersected with the current clip. */
    public void pushClip(double x, double y, double w, double h, double radius) {
        pushClip(x, y, w, h, radius, radius, radius, radius);
    }

    /** A clip with its own radius per corner: top-left, top-right, bottom-right, bottom-left. */
    public void pushClip(double x, double y, double w, double h, double tl, double tr, double br, double bl) {
        flush();

        int i = clipDepth++ * CLIP_FIELDS;
        clipStack[i] = clipOn ? 1 : 0;
        clipStack[i + 1] = clipX;
        clipStack[i + 2] = clipY;
        clipStack[i + 3] = clipW;
        clipStack[i + 4] = clipH;
        clipStack[i + 5] = clipTL;
        clipStack[i + 6] = clipTR;
        clipStack[i + 7] = clipBR;
        clipStack[i + 8] = clipBL;

        float nx = (float) (x * ts + tx), ny = (float) (y * ts + ty);
        float nw = (float) (w * ts), nh = (float) (h * ts);

        if (clipOn) {
            float x2 = Math.min(nx + nw, clipX + clipW), y2 = Math.min(ny + nh, clipY + clipH);
            nx = Math.max(nx, clipX);
            ny = Math.max(ny, clipY);
            nw = Math.max(0, x2 - nx);
            nh = Math.max(0, y2 - ny);
        }

        // The shader rounds each quarter of the shape with that corner's radius, so a radius past half the
        // (requested) size would bend the sides. Same limit as filled shapes.
        double maxR = Math.min(w, h) / 2;

        clipOn = true;
        clipX = nx;
        clipY = ny;
        clipW = nw;
        clipH = nh;
        clipTL = (float) (Math.min(tl, maxR) * ts);
        clipTR = (float) (Math.min(tr, maxR) * ts);
        clipBR = (float) (Math.min(br, maxR) * ts);
        clipBL = (float) (Math.min(bl, maxR) * ts);
    }

    public void popClip() {
        flush();

        int i = --clipDepth * CLIP_FIELDS;
        clipOn = clipStack[i] > 0.5f;
        clipX = clipStack[i + 1];
        clipY = clipStack[i + 2];
        clipW = clipStack[i + 3];
        clipH = clipStack[i + 4];
        clipTL = clipStack[i + 5];
        clipTR = clipStack[i + 6];
        clipBR = clipStack[i + 7];
        clipBL = clipStack[i + 8];
    }

    // Rounded rects

    public void rect(double x, double y, double w, double h, double radius, Color color) {
        rect(x, y, w, h, radius, radius, radius, radius, solid.solid(color));
    }

    public void rect(double x, double y, double w, double h, double radius, Paint paint) {
        rect(x, y, w, h, radius, radius, radius, radius, paint);
    }

    /** A filled rect with its own radius per corner: top-left, top-right, bottom-right, bottom-left. */
    public void rect(double x, double y, double w, double h, double tl, double tr, double br, double bl, Paint paint) {
        box(shapes, x, y, w, h, tl, tr, br, bl, FILL, 0, 0, 0, 0, 0, AA_PAD, paint);
    }

    /** An outline drawn inside the rect's bounds. */
    public void outline(double x, double y, double w, double h, double radius, double thickness, Color color) {
        outline(x, y, w, h, radius, radius, radius, radius, thickness, solid.solid(color));
    }

    public void outline(double x, double y, double w, double h, double radius, double thickness, Paint paint) {
        outline(x, y, w, h, radius, radius, radius, radius, thickness, paint);
    }

    public void outline(double x, double y, double w, double h, double tl, double tr, double br, double bl, double thickness, Paint paint) {
        box(shapes, x, y, w, h, tl, tr, br, bl, OUTLINE, (float) (thickness * ts), 0, 0, 0, 0, AA_PAD, paint);
    }

    /**
     * A soft drop shadow behind a rect.
     * @param blur how far the shadow fades out, in UI units
     */
    public void shadow(double x, double y, double w, double h, double radius, double blur, double offsetX, double offsetY, Color color) {
        double soft = blur * ts * 0.5;
        box(shapes, x, y, w, h, radius, radius, radius, radius, SHADOW, 0, (float) soft, 0, offsetX, offsetY, soft + AA_PAD, solid.solid(color));
    }

    /** A glow around the outside of a rect only, so it never tints a see-through panel. */
    public void glow(double x, double y, double w, double h, double radius, double size, Color color) {
        double soft = size * ts;
        box(shapes, x, y, w, h, radius, radius, radius, radius, SHADOW, 0, (float) soft, 1, 0, 0, soft + AA_PAD, solid.solid(color));
    }

    /**
     * Frosted glass: the blurred background, cut to a rounded rect. Draw the panel's tinted fill on top of it.
     * Does nothing if this frame was started without blur.
     * @param tint multiplies the blurred background; white keeps it as it is, its alpha sets the opacity
     */
    public void glass(double x, double y, double w, double h, double radius, Color tint) {
        if (!glassAvailable) return;
        box(glass, x, y, w, h, radius, radius, radius, radius, FILL, 0, 0, 0, 0, 0, AA_PAD, solid.solid(tint));
    }

    /** Lowest alpha a panel fill gets when there's no blur behind it (blur 0 or performance mode). */
    private static final int SOLID_PANEL_MIN_ALPHA = 215;
    private final Color panelFill = new Color();

    /**
     * The tinted fill drawn over {@link #glass}. Without blur the theme's see-through panel color would show the game
     * straight through and the text gets hard to read, so the fill is made more opaque then.
     */
    public void panelFill(double x, double y, double w, double h, double radius, Color color) {
        if (glassAvailable) {
            rect(x, y, w, h, radius, color);
            return;
        }
        panelFill.set(color);
        panelFill.a = Math.max(panelFill.a, SOLID_PANEL_MIN_ALPHA);
        rect(x, y, w, h, radius, panelFill);
    }

    public boolean glassAvailable() {
        return glassAvailable;
    }

    // Circles, rings, arcs, lines, stars

    public void circle(double cx, double cy, double r, Color color) {
        rect(cx - r, cy - r, r * 2, r * 2, r, color);
    }

    public void circle(double cx, double cy, double r, Paint paint) {
        rect(cx - r, cy - r, r * 2, r * 2, r, paint);
    }

    public void ring(double cx, double cy, double r, double thickness, Color color) {
        arcRadians(cx, cy, r, thickness, 0, FULL_TURN + 1, color);
    }

    /**
     * Part of a ring with round ends.
     * @param startDegrees 0 is to the right, angles go clockwise; -90 starts at the top
     */
    public void arc(double cx, double cy, double r, double thickness, double startDegrees, double sweepDegrees, Color color) {
        arcRadians(cx, cy, r, thickness, Math.toRadians(startDegrees), Math.toRadians(Math.max(0, sweepDegrees)), color);
    }

    private void arcRadians(double cx, double cy, double r, double thickness, double start, double sweep, Color color) {
        double scx = cx * ts + tx, scy = cy * ts + ty, sr = r * ts;
        emit(shapes, scx, scy, sr, sr, AA_PAD, 1, 0, (float) start, (float) sweep, 0, 0, ARC, (float) (thickness * ts), 0, 0, solid.solid(color));
    }

    /** A straight line with round ends. */
    public void line(double x1, double y1, double x2, double y2, double thickness, Color color) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-6) {
            circle(x1, y1, thickness / 2, color);
            return;
        }

        double cos = dx / len, sin = dy / len;
        double scx = (x1 + x2) / 2 * ts + tx, scy = (y1 + y2) / 2 * ts + ty;
        double halfT = thickness / 2 * ts;
        double hw = len / 2 * ts + halfT;
        float r = (float) halfT;

        emit(shapes, scx, scy, hw, halfT, AA_PAD, cos, sin, r, r, r, r, FILL, 0, 0, 0, solid.solid(color));
    }

    /** A five-point star pointing up. {@code innerRatio} around 0.4–0.5 looks like a classic star. */
    public void star(double cx, double cy, double r, double innerRatio, Color color) {
        double scx = cx * ts + tx, scy = cy * ts + ty, sr = r * ts;
        emit(shapes, scx, scy, sr, sr, AA_PAD, 1, 0, 0, 0, 0, 0, STAR, (float) innerRatio, 0, 0, solid.solid(color));
    }

    // Text

    /**
     * Draws text with its top-left at (x, y).
     * @param size the font's pixel height in UI units
     * @return the text's width in UI units
     */
    public double text(String text, double x, double y, double size, UiFontWeight weight, Color color) {
        return drawText(text, x, y, size, weight, color, null);
    }

    /** Text that fades from {@code from} on the left to {@code to} on the right. */
    public double textGradient(String text, double x, double y, double size, UiFontWeight weight, Color from, Color to) {
        return drawText(text, x, y, size, weight, from, to);
    }

    public double textWidth(String text, double size, UiFontWeight weight) {
        UiGlyphAtlas atlas = atlas(size, weight);
        return atlas.width(text) * size / atlas.pixelHeight();
    }

    /** Height of one line, in UI units. */
    public double lineHeight(double size, UiFontWeight weight) {
        UiGlyphAtlas atlas = atlas(size, weight);
        return atlas.lineHeight() * size / atlas.pixelHeight();
    }

    private double drawText(String text, double x, double y, double size, UiFontWeight weight, Color color, Color to) {
        if (text.isEmpty()) return 0;

        UiGlyphAtlas atlas = atlas(size, weight);
        double unitsPerPx = size / atlas.pixelHeight();
        double scale = unitsPerPx * ts; // framebuffer pixels per atlas pixel

        double sx = x * ts + tx;
        double baseline = y * ts + ty + atlas.ascent() * scale;

        // When text isn't being scaled by an animation, line it up on whole pixels so it stays sharp.
        if (Math.abs(scale - 1) < 1e-3) {
            sx = Math.round(sx);
            baseline = Math.round(baseline);
        }

        MeshBuilder mesh = textMeshes.computeIfAbsent(atlas, a -> new MeshBuilder(GundiRenderPipelines.UI_TEXT));
        if (!textInBatch.contains(atlas)) {
            textInBatch.add(atlas);
            mesh.begin();
        }

        mesh.alpha = alpha;
        double gradientWidth = to != null ? atlas.width(text) * scale : 0;
        atlas.render(mesh, text, sx, baseline, scale, color, to, gradientWidth);

        return atlas.width(text) * unitsPerPx;
    }

    private UiGlyphAtlas atlas(double size, UiFontWeight weight) {
        // Bake at the GUI scale, not the animated scale, so pop-in animations don't bake a new size every frame.
        return UiFonts.get(weight, (int) Math.round(size * uiScale));
    }

    // Vertex writing

    /** An axis-aligned box shape, given in UI units, with an optional offset (used by shadows). */
    private void box(MeshBuilder mesh, double x, double y, double w, double h, double tl, double tr, double br, double bl,
                     float type, float thickness, float softness, float extra, double offsetX, double offsetY, double pad, Paint paint) {
        if (w <= 0 || h <= 0) return;

        double sw = w * ts, sh = h * ts;
        double hw = sw / 2, hh = sh / 2;
        double cx = (x + offsetX) * ts + tx + hw;
        double cy = (y + offsetY) * ts + ty + hh;

        double max = Math.min(hw, hh);
        emit(mesh, cx, cy, hw, hh, pad, 1, 0,
            (float) Math.min(tl * ts, max), (float) Math.min(tr * ts, max), (float) Math.min(br * ts, max), (float) Math.min(bl * ts, max),
            type, thickness, softness, extra, paint);
    }

    /**
     * Writes one quad. Everything is in framebuffer pixels. The quad is the shape's box grown by {@code pad},
     * rotated by (cos, sin) around its center. The local coordinates stay unrotated, so the shader sees an upright shape.
     */
    private void emit(MeshBuilder mesh, double cx, double cy, double hw, double hh, double pad, double cos, double sin,
                      float r0, float r1, float r2, float r3, float type, float p1, float p2, float p3, Paint paint) {
        if (!building) throw new IllegalStateException("Drawing outside UiRenderer.begin()/end()");

        mesh.ensureQuadCapacity();
        mesh.alpha = alpha;

        double ex = hw + pad, ey = hh + pad;
        int i1 = vertex(mesh, cx, cy, -ex, -ey, hw, hh, cos, sin, r0, r1, r2, r3, type, p1, p2, p3, paint);
        int i2 = vertex(mesh, cx, cy, -ex, ey, hw, hh, cos, sin, r0, r1, r2, r3, type, p1, p2, p3, paint);
        int i3 = vertex(mesh, cx, cy, ex, ey, hw, hh, cos, sin, r0, r1, r2, r3, type, p1, p2, p3, paint);
        int i4 = vertex(mesh, cx, cy, ex, -ey, hw, hh, cos, sin, r0, r1, r2, r3, type, p1, p2, p3, paint);

        mesh.quad(i1, i2, i3, i4);
    }

    private int vertex(MeshBuilder mesh, double cx, double cy, double lx, double ly, double hw, double hh, double cos, double sin,
                       float r0, float r1, float r2, float r3, float type, float p1, float p2, float p3, Paint paint) {
        double px = cx + lx * cos - ly * sin;
        double py = cy + lx * sin + ly * cos;

        paint.colorAt(lx / (hw * 2) + 0.5, ly / (hh * 2) + 0.5, vertexColor);

        return mesh.vec2(px, py)
            .color(vertexColor)
            .vec4((float) lx, (float) ly, (float) hw, (float) hh)
            .vec4(r0, r1, r2, r3)
            .vec4(type, p1, p2, p3)
            .next();
    }
}
