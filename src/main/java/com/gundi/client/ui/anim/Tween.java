package com.gundi.client.ui.anim;

/** A time-based animation from one value to another along an easing curve. Good for fades and colors. */
public final class Tween {
    private double from, to, duration, elapsed;
    private Easing easing;

    public Tween(double initial) {
        from = to = initial;
        duration = 0;
        elapsed = 0;
        easing = Easing.OUT_CUBIC;
    }

    /** Starts animating from the current value to {@code target}. */
    public void start(double target, double duration, Easing easing) {
        from = get();
        to = target;
        this.duration = duration;
        this.easing = easing;
        elapsed = 0;
    }

    public double update(double delta) {
        if (AnimSpeed.isOff()) elapsed = duration;
        else elapsed = Math.min(duration, elapsed + AnimSpeed.scale(delta));
        return get();
    }

    public double get() {
        if (duration <= 0 || elapsed >= duration) return to;
        return from + (to - from) * easing.apply(elapsed / duration);
    }

    /** Linear progress from 0 to 1, before easing. */
    public double progress() {
        return duration <= 0 ? 1 : Math.min(1, elapsed / duration);
    }

    public double target() {
        return to;
    }

    public void snap(double value) {
        from = to = value;
        duration = elapsed = 0;
    }

    public boolean isDone() {
        return duration <= 0 || elapsed >= duration;
    }
}
