package com.gundi.client.ui.anim;

import com.gundi.client.utils.render.color.Color;

/** A color that fades to whatever it's set to. {@link #get()} returns the same instance every time; don't keep it. */
public final class AnimatedColor {
    private final Color from = new Color(), to = new Color(), current = new Color();
    private final Tween progress = new Tween(1);
    private final double duration;
    private final Easing easing;

    /** @param duration seconds */
    public AnimatedColor(Color initial, double duration, Easing easing) {
        this.duration = duration;
        this.easing = easing;
        from.set(initial);
        to.set(initial);
        current.set(initial);
    }

    public void set(Color target) {
        if (sameColor(target, to)) return;

        from.set(current);
        to.set(target);
        progress.snap(0);
        progress.start(1, duration, easing);
    }

    public Color update(double delta) {
        double t = progress.update(delta);
        current.r = lerp(from.r, to.r, t);
        current.g = lerp(from.g, to.g, t);
        current.b = lerp(from.b, to.b, t);
        current.a = lerp(from.a, to.a, t);
        return current;
    }

    public Color update(double delta, Color target) {
        set(target);
        return update(delta);
    }

    public Color get() {
        return current;
    }

    public void snap(Color value) {
        from.set(value);
        to.set(value);
        current.set(value);
        progress.snap(1);
    }

    private static int lerp(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * Math.max(0, Math.min(1, t)));
    }

    private static boolean sameColor(Color a, Color b) {
        return a.r == b.r && a.g == b.g && a.b == b.b && a.a == b.a;
    }
}
