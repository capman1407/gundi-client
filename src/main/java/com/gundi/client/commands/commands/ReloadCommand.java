/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.commands.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.gundi.client.commands.Command;
import com.gundi.client.renderer.Fonts;
import com.gundi.client.systems.Systems;
import com.gundi.client.systems.friends.Friend;
import com.gundi.client.systems.friends.Friends;
import com.gundi.client.utils.network.GundiExecutor;
import net.minecraft.command.CommandSource;

public class ReloadCommand extends Command {
    public ReloadCommand() {
        super("reload", "Reloads many systems.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(context -> {
            warning("Reloading systems, this may take a while.");

            Systems.load();
            Fonts.refresh();
            GundiExecutor.execute(() -> Friends.get().forEach(Friend::updateInfo));

            return SINGLE_SUCCESS;
        });
    }
}
