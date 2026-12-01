package com.gundi.client.ui.render.font;

import com.gundi.client.GundiClient;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.lwjgl.BufferUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.EnumMap;

/**
 * Loads the bundled Inter weights and hands out glyph atlases baked at exact pixel sizes, creating each one the
 * first time it's needed. If Inter is missing, every weight falls back to the client's default font.
 */
public final class UiFonts {
    private static final String FONT_DIR = "/assets/" + GundiClient.MOD_ID + "/fonts/";
    private static final String FALLBACK = "Comfortaa";

    /** Smallest and largest sizes worth baking. Requests outside this range are clamped. */
    private static final int MIN_PX = 6, MAX_PX = 160;

    private static final EnumMap<UiFontWeight, ByteBuffer> FILES = new EnumMap<>(UiFontWeight.class);
    private static final EnumMap<UiFontWeight, Int2ObjectOpenHashMap<UiGlyphAtlas>> ATLASES = new EnumMap<>(UiFontWeight.class);

    private UiFonts() {}

    /** The atlas for {@code weight} at {@code pixelHeight}, baked on first use. Must be called on the render thread. */
    public static UiGlyphAtlas get(UiFontWeight weight, int pixelHeight) {
        int px = Math.max(MIN_PX, Math.min(MAX_PX, pixelHeight));

        Int2ObjectOpenHashMap<UiGlyphAtlas> sizes = ATLASES.computeIfAbsent(weight, w -> new Int2ObjectOpenHashMap<>());
        UiGlyphAtlas atlas = sizes.get(px);

        if (atlas == null) {
            atlas = new UiGlyphAtlas(file(weight), px);
            sizes.put(px, atlas);
        }

        return atlas;
    }

    /** Frees every baked atlas, for example after a big GUI scale change. They're rebuilt on demand. */
    public static void clear() {
        for (Int2ObjectOpenHashMap<UiGlyphAtlas> sizes : ATLASES.values()) {
            for (UiGlyphAtlas atlas : sizes.values()) atlas.close();
            sizes.clear();
        }
    }

    private static ByteBuffer file(UiFontWeight weight) {
        return FILES.computeIfAbsent(weight, w -> {
            ByteBuffer buffer = read(FONT_DIR + "inter/" + w.file + ".ttf");
            if (buffer != null) return buffer;

            GundiClient.LOG.warn("GUI v2 font {} is missing, falling back to {}", w.file, FALLBACK);
            buffer = read(FONT_DIR + FALLBACK + ".ttf");
            if (buffer == null) throw new IllegalStateException("No GUI font available");
            return buffer;
        });
    }

    /** Reads a resource into a direct buffer, which stb_truetype needs. Returns null if it doesn't exist. */
    private static ByteBuffer read(String path) {
        try (InputStream in = UiFonts.class.getResourceAsStream(path)) {
            if (in == null) return null;

            byte[] bytes = in.readAllBytes();
            ByteBuffer buffer = BufferUtils.createByteBuffer(bytes.length);
            buffer.put(bytes).flip();
            return buffer;
        } catch (IOException e) {
            GundiClient.LOG.error("Could not read font {}", path, e);
            return null;
        }
    }
}
