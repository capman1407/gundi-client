/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import net.minecraft.client.gl.Framebuffer;

public interface IWorldRenderer {
    void gundi$pushEntityOutlineFramebuffer(Framebuffer framebuffer);

    void gundi$popEntityOutlineFramebuffer();
}
