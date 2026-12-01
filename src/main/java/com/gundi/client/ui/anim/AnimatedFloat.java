package com.gundi.client.ui.anim;

/**
 * A value that animates toward whatever it's set to, driven by either a spring or a tween.
 * Components call {@link #set(double)} when their state changes and {@link #update(double)} every frame.
 */
public final class AnimatedFloat {
    private final Spring spring;
    private final Tween tween;
    private final double duration;
    private final Easing easing;

    private AnimatedFloat(Spring spring, Tween tween, double duration, Easing easing) {
        this.spring = spring;
        this.tween = tween;
        this.duration = duration;
        this.easing = easing;
    }

    public static AnimatedFloat spring(SpringConfig config, double initial) {
        return new AnimatedFloat(new Spring(config, initial), null, 0, null);
    }

    /** @param duration seconds */
    public static AnimatedFloat tween(double duration, Easing easing, double initial) {
        return new AnimatedFloat(null, new Tween(initial), duration, easing);
    }

    /** Sets the target. A tween restarts only when the target actually changes. */
    public void set(double target) {
        if (spring != null) spring.setTarget(target);
        else if (tween.target() != target) tween.start(target, duration, easing);
    }

    public double update(double delta) {
        return spring != null ? spring.update(delta) : tween.update(delta);
    }

    public double update(double delta, double target) {
        set(target);
        return update(delta);
    }

    public double get() {
        return spring != null ? spring.get() : tween.get();
    }

    public double target() {
        return spring != null ? spring.target() : tween.target();
    }

    public void snap(double value) {
        if (spring != null) spring.snap(value);
        else tween.snap(value);
    }

    /** Pushes a spring-driven value; does nothing for tweens. */
    public void kick(double velocity) {
        if (spring != null) spring.kick(velocity);
    }

    public boolean isDone() {
        return spring != null ? spring.isDone() : tween.isDone();
    }
}
