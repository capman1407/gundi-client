package com.gundi.client.ui.anim;

/** Easing curves: map linear progress t (0 to 1) to eased progress. */
@FunctionalInterface
public interface Easing {
    double apply(double t);

    Easing LINEAR = t -> t;

    Easing IN_CUBIC = t -> t * t * t;

    Easing OUT_CUBIC = t -> {
        double u = 1 - t;
        return 1 - u * u * u;
    };

    Easing OUT_QUINT = t -> {
        double u = 1 - t;
        return 1 - u * u * u * u * u;
    };

    Easing IN_OUT_SINE = t -> -(Math.cos(Math.PI * t) - 1) / 2;

    /** Overshoots a little past 1, then settles. Good for pop-ins. */
    Easing OUT_BACK = t -> {
        double c1 = 1.70158, c3 = c1 + 1;
        double u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    };
}
