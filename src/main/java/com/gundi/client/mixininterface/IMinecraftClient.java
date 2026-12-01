/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import net.minecraft.client.gl.Framebuffer;

public interface IMinecraftClient {
    void gundi$rightClick();

    void gundi$setFramebuffer(Framebuffer framebuffer);
}
