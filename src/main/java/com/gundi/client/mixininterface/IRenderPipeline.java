/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

public interface IRenderPipeline {
    void gundi$setLineSmooth(boolean lineSmooth);

    boolean gundi$getLineSmooth();
}
