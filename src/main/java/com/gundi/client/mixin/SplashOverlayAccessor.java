/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SplashOverlay.class)
public interface SplashOverlayAccessor {
    /** Vanilla's smoothed progress, 0 to 1. */
    @Accessor("progress")
    float gundi$getProgress();

    /** When loading finished (measuring-time ms), or -1. */
    @Accessor("reloadCompleteTime")
    long gundi$getReloadCompleteTime();

    /** When a reload (not the first load) started (measuring-time ms), or -1. */
    @Accessor("reloadStartTime")
    long gundi$getReloadStartTime();

    /** True for a resource reload in game, false for the first load at startup. */
    @Accessor("reloading")
    boolean gundi$isReloading();
}
