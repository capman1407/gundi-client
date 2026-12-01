package com.gundi.client.ui.anim;

/**
 * A damped spring that pulls a value toward a target. It keeps its velocity, so changing the target mid-way
 * stays smooth. Updates use fixed small sub-steps, so it behaves the same at 30 FPS and at 300 FPS.
 */
public final class Spring {
    /** Largest physics step. Smaller steps keep stiff springs stable at low frame rates. */
    private static final double MAX_STEP = 1.0 / 240;
    /** Longest frame we simulate; a long hitch doesn't make springs fly off. */
    private static final double MAX_FRAME = 0.1;
    private static final double REST_DISTANCE = 0.0005, REST_SPEED = 0.005;

    private SpringConfig config;
    private double value, velocity, target;

    public Spring(SpringConfig config, double initial) {
        this.config = config;
        this.value = initial;
        this.target = initial;
    }

    public double update(double delta) {
        if (AnimSpeed.isOff()) {
            snap(target);
            return value;
        }

        double remaining = Math.min(AnimSpeed.scale(delta), MAX_FRAME);

        while (remaining > 0 && !isAtRest()) {
            double dt = Math.min(remaining, MAX_STEP);
            remaining -= dt;

            // Semi-implicit Euler: update velocity first, then position with the new velocity.
            double force = -config.stiffness() * (value - target) - config.damping() * velocity;
            velocity += force / config.mass() * dt;
            value += velocity * dt;
        }

        if (isAtRest()) snap(target);
        return value;
    }

    public double update(double delta, double target) {
        this.target = target;
        return update(delta);
    }

    private boolean isAtRest() {
        return Math.abs(value - target) < REST_DISTANCE && Math.abs(velocity) < REST_SPEED;
    }

    /** Jumps to a value and stops moving. */
    public void snap(double value) {
        this.value = value;
        this.target = value;
        this.velocity = 0;
    }

    /** Gives the spring a push, for example to make something wobble on click. */
    public void kick(double velocity) {
        this.velocity += velocity;
    }

    public double get() {
        return value;
    }

    public double target() {
        return target;
    }

    public void setTarget(double target) {
        this.target = target;
    }

    public void setConfig(SpringConfig config) {
        this.config = config;
    }

    public boolean isDone() {
        return value == target && velocity == 0;
    }
}
