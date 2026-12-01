/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import net.minecraft.client.gui.screen.Screen;

/**
 * Mod Menu's screen, kept in its own class. The JVM loads ModsScreen when it verifies any method that uses it, so
 * referencing it straight from the title screen crashes when Mod Menu isn't installed. Only call this when it is.
 */
final class ModMenuCompat {
    private ModMenuCompat() {}

    static Screen modsScreen(Screen parent) {
        return new com.terraformersmc.modmenu.gui.ModsScreen(parent);
    }
}
