package com.gundi.client.ui.render;

/** Per-frame bookkeeping for GUI v2. {@link #flip()} runs once per frame from RenderSystemMixin. */
public final class UiFrame {
    private static long id;

    private UiFrame() {}

    public static void flip() {
        id++;
        ClipUniforms.flipFrame();
    }

    /** Changes every frame; used to do per-frame work (like the blur) only once. */
    public static long id() {
        return id;
    }
}
