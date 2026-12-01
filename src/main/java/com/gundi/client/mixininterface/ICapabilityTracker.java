/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

public interface ICapabilityTracker {
    boolean gundi$get();

    void gundi$set(boolean state);
}
