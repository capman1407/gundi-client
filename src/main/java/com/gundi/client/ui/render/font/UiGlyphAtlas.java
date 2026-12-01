package com.gundi.client.ui.render.font;

import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import com.gundi.client.renderer.MeshBuilder;
import com.gundi.client.renderer.Texture;
import com.gundi.client.utils.render.color.Color;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTTPackContext;
import org.lwjgl.stb.STBTTPackRange;
import org.lwjgl.stb.STBTTPackedchar;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * One font weight baked at one exact pixel size. Baking at the size it's shown at keeps small text crisp,
 * instead of scaling a single big bitmap down. The atlas starts small and only grows if the glyphs don't fit.
 */
public final class UiGlyphAtlas {
    // Unicode ranges: first code point and count.
    private static final int[][] RANGES = {
        {32, 95},     // Basic Latin
        {160, 96},    // Latin-1 Supplement
        {256, 128},   // Latin Extended-A
        {0x2010, 24}, // Dashes, quotes, bullet, ellipsis
        {0x2190, 4},  // Arrows
    };

    private static final int MIN_ATLAS = 256;
    private static final int MAX_ATLAS = 4096;
    private static final int PADDING = 2;
    private static final int WIDTH_CACHE_LIMIT = 4096;

    public final Texture texture;
    private final int pixelHeight;
    private final STBTTFontinfo info;
    private final float fontScale;
    private final float ascent, lineHeight;

    private final Int2ObjectOpenHashMap<Glyph> glyphs = new Int2ObjectOpenHashMap<>();
    private final Long2FloatOpenHashMap kerning = new Long2FloatOpenHashMap();
    private final Object2DoubleOpenHashMap<String> widths = new Object2DoubleOpenHashMap<>();
    private final Glyph fallback;

    private final Color gradientLeft = new Color(), gradientRight = new Color();

    /** @param ttf the font file; it must stay alive as long as this atlas, since kerning reads it. */
    UiGlyphAtlas(ByteBuffer ttf, int pixelHeight) {
        this.pixelHeight = pixelHeight;

        info = STBTTFontinfo.create();
        if (!STBTruetype.stbtt_InitFont(info, ttf)) throw new IllegalStateException("Could not read font file");

        fontScale = STBTruetype.stbtt_ScaleForPixelHeight(info, pixelHeight);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer asc = stack.mallocInt(1), desc = stack.mallocInt(1), gap = stack.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(info, asc, desc, gap);
            ascent = asc.get(0) * fontScale;
            lineHeight = (asc.get(0) - desc.get(0) + gap.get(0)) * fontScale;
        }

        // Pack into the smallest atlas that fits, growing in powers of two.
        int size = MIN_ATLAS;
        STBTTPackedchar.Buffer[] data;
        ByteBuffer bitmap;

        while (true) {
            bitmap = BufferUtils.createByteBuffer(size * size);
            data = pack(ttf, bitmap, size, pixelHeight);
            if (data != null) break;

            if (size >= MAX_ATLAS) throw new IllegalStateException("Font too large to bake at " + pixelHeight + " px");
            size *= 2;
        }

        texture = new Texture(size, size, TextureFormat.RED8, FilterMode.LINEAR, FilterMode.LINEAR);
        texture.upload(bitmap);

        float texel = 1f / size;
        for (int r = 0; r < RANGES.length; r++) {
            for (int i = 0; i < RANGES[r][1]; i++) {
                STBTTPackedchar c = data[r].get(i);
                glyphs.put(RANGES[r][0] + i, new Glyph(
                    c.xoff(), c.yoff(), c.xoff2(), c.yoff2(),
                    c.x0() * texel, c.y0() * texel, c.x1() * texel, c.y1() * texel,
                    c.xadvance()
                ));
            }
        }

        fallback = glyphs.get('?');
    }

    /** Packs every glyph into a {@code size}² bitmap, or returns null if they don't fit. */
    private static STBTTPackedchar.Buffer[] pack(ByteBuffer ttf, ByteBuffer bitmap, int size, int pixelHeight) {
        STBTTPackedchar.Buffer[] data = new STBTTPackedchar.Buffer[RANGES.length];

        try (STBTTPackContext context = STBTTPackContext.malloc();
             STBTTPackRange.Buffer ranges = STBTTPackRange.malloc(RANGES.length)) {

            if (!STBTruetype.stbtt_PackBegin(context, bitmap, size, size, 0, PADDING)) return null;

            // 2x horizontal oversampling gives smooth sub-pixel glyph placement.
            STBTruetype.stbtt_PackSetOversampling(context, 2, 1);

            for (int r = 0; r < RANGES.length; r++) {
                data[r] = STBTTPackedchar.create(RANGES[r][1]);
                ranges.get(r).set(pixelHeight, RANGES[r][0], null, RANGES[r][1], data[r], (byte) 0, (byte) 0);
            }

            boolean ok = STBTruetype.stbtt_PackFontRanges(context, ttf, 0, ranges);
            STBTruetype.stbtt_PackEnd(context);
            return ok ? data : null;
        }
    }

    public int pixelHeight() {
        return pixelHeight;
    }

    /** Distance from the top of a line to the baseline, in atlas pixels. */
    public float ascent() {
        return ascent;
    }

    public float lineHeight() {
        return lineHeight;
    }

    /** Width of {@code text} in atlas pixels, including kerning. Cached. */
    public double width(String text) {
        double cached = widths.getOrDefault(text, -1);
        if (cached >= 0) return cached;

        double width = 0;
        int prev = -1;

        for (int i = 0; i < text.length(); i++) {
            int cp = text.charAt(i);
            if (prev != -1) width += kern(prev, cp);
            width += glyph(cp).advance;
            prev = cp;
        }

        if (widths.size() >= WIDTH_CACHE_LIMIT) widths.clear();
        widths.put(text, width);
        return width;
    }

    /**
     * Writes one quad per glyph. Positions are in framebuffer pixels; {@code scale} maps atlas pixels to them.
     * @param to if not null, the text fades from {@code color} to this across {@code gradientWidth} pixels
     * @return the x position after the last glyph
     */
    public double render(MeshBuilder mesh, String text, double x, double baselineY, double scale, Color color, Color to, double gradientWidth) {
        int length = text.length();
        mesh.ensureCapacity(length * 4, length * 6);

        double startX = x;
        int prev = -1;

        for (int i = 0; i < length; i++) {
            int cp = text.charAt(i);
            Glyph g = glyph(cp);

            if (prev != -1) x += kern(prev, cp) * scale;
            prev = cp;

            if (g.x1 > g.x0) {
                double x0 = x + g.x0 * scale, x1 = x + g.x1 * scale;
                double y0 = baselineY + g.y0 * scale, y1 = baselineY + g.y1 * scale;

                Color left = color, right = color;
                if (to != null && gradientWidth > 0) {
                    left = gradient(color, to, (x0 - startX) / gradientWidth, gradientLeft);
                    right = gradient(color, to, (x1 - startX) / gradientWidth, gradientRight);
                }

                mesh.quad(
                    mesh.vec2(x0, y0).vec2(g.u0, g.v0).color(left).next(),
                    mesh.vec2(x0, y1).vec2(g.u0, g.v1).color(left).next(),
                    mesh.vec2(x1, y1).vec2(g.u1, g.v1).color(right).next(),
                    mesh.vec2(x1, y0).vec2(g.u1, g.v0).color(right).next()
                );
            }

            x += g.advance * scale;
        }

        return x;
    }

    private static Color gradient(Color from, Color to, double t, Color out) {
        t = t < 0 ? 0 : (t > 1 ? 1 : t);
        out.r = (int) Math.round(from.r + (to.r - from.r) * t);
        out.g = (int) Math.round(from.g + (to.g - from.g) * t);
        out.b = (int) Math.round(from.b + (to.b - from.b) * t);
        out.a = (int) Math.round(from.a + (to.a - from.a) * t);
        return out;
    }

    private Glyph glyph(int cp) {
        Glyph g = glyphs.get(cp);
        return g != null ? g : fallback;
    }

    private float kern(int a, int b) {
        long key = ((long) a << 32) | (b & 0xFFFFFFFFL);
        float k = kerning.getOrDefault(key, Float.NaN);

        if (Float.isNaN(k)) {
            k = STBTruetype.stbtt_GetCodepointKernAdvance(info, a, b) * fontScale;
            kerning.put(key, k);
        }

        return k;
    }

    void close() {
        texture.close();
    }

    private record Glyph(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, float advance) {}
}
