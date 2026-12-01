package com.gundi.client.ui.anim;

/**
 * How a {@link Spring} moves. Damping relative to {@code 2 * sqrt(stiffness * mass)} decides the feel:
 * at 1 it arrives as fast as possible without overshooting, below 1 it bounces.
 */
public record SpringConfig(double stiffness, double damping, double mass) {
    /** Quick and exact, no overshoot. Hover nudges, highlights. */
    public static final SpringConfig SNAPPY = critical(420, 1);
    /** A small overshoot. Windows popping in, toggle knobs, slider handles. */
    public static final SpringConfig BOUNCY = ratio(320, 0.55);
    /** Slow and smooth, no overshoot. Panels sliding out, expand and collapse. */
    public static final SpringConfig SOFT = critical(140, 1);

    /** A spring with the given stiffness and damping ratio (1 = no overshoot). Mass is 1. */
    public static SpringConfig ratio(double stiffness, double dampingRatio) {
        return new SpringConfig(stiffness, dampingRatio * 2 * Math.sqrt(stiffness), 1);
    }

    private static SpringConfig critical(double stiffness, double mass) {
        return new SpringConfig(stiffness, 2 * Math.sqrt(stiffness * mass), mass);
    }
}
