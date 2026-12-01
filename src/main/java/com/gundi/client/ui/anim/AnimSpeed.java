package com.gundi.client.ui.anim;

/**
 * The global animation speed. Every animation runs its delta time through {@link #scale(double)}.
 * 0 turns animations off: everything jumps straight to its target.
 */
public final class AnimSpeed {
    public static final double MIN = 0.5, MAX = 2;

    private static double factor = 1;

    private AnimSpeed() {}

    /** @param value 0 for off, otherwise clamped to {@link #MIN}–{@link #MAX} */
    public static void set(double value) {
        factor = value <= 0 ? 0 : Math.max(MIN, Math.min(MAX, value));
    }

    public static double get() {
        return factor;
    }

    public static boolean isOff() {
        return factor == 0;
    }

    public static double scale(double delta) {
        return delta * factor;
    }
}
