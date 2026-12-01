/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import net.minecraft.client.gui.DrawContext;

import java.util.function.Consumer;

public interface IGameRenderer {
    void gundi$flushGuiState();

    /** Draws with vanilla's GUI renderer right now, on top of everything drawn so far (item icons in GUI v2). */
    void gundi$drawGui(Consumer<DrawContext> draw);
}
