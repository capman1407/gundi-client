/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.events.gundi;

/**
 * Fired on the main thread when the server pulls the player back a short distance (a rubberband / setback).
 * Long-distance teleports such as /home or /tpa are not setbacks and don't fire it.
 */
public class SetbackEvent {
    private static final SetbackEvent INSTANCE = new SetbackEvent();

    /** How far the server moved the player, in blocks. */
    public double distance;
    /** Setbacks in the last 10 seconds, this one included. */
    public int recent;

    public static SetbackEvent get(double distance, int recent) {
        INSTANCE.distance = distance;
        INSTANCE.recent = recent;
        return INSTANCE;
    }
}
