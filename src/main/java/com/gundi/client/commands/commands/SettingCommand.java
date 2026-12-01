/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.commands.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.gundi.client.commands.Command;
import com.gundi.client.commands.arguments.ModuleArgumentType;
import com.gundi.client.commands.arguments.SettingArgumentType;
import com.gundi.client.commands.arguments.SettingValueArgumentType;
import com.gundi.client.settings.Setting;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.screens.ClickGuiScreen;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.player.ChatUtils;
import net.minecraft.command.CommandSource;

public class SettingCommand extends Command {
    public SettingCommand() {
        super("settings", "Allows you to view and change module settings.", "s");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        // Open hud screen
        builder.then(
            literal("hud")
                .executes(context -> {
                    // The GUI v2 ClickGUI, on its HUD tab.
                    Utils.screenToOpen = ClickGuiScreen.openingHud();
                    return SINGLE_SUCCESS;
                })
        );

        // Open Client settings
        builder.then(
            literal("config")
                .executes(context -> {
                    Utils.screenToOpen = ClickGuiScreen.openingClientSettings();
                    return SINGLE_SUCCESS;
                })
        );

        // View or change config settings
        builder.then(
            literal("config").then(
                argument("setting", SettingArgumentType.create())
                    .executes(context -> {
                        // Get setting value
                        Setting<?> setting = SettingArgumentType.get(context, Config.get().settings);

                        ChatUtils.infoPrefix("Config", "Setting (highlight)%s(default) is (highlight)%s(default).", setting.title, setting.get());

                        return SINGLE_SUCCESS;
                    }).suggests((ctx, suggestionsBuilder) ->
                        SettingArgumentType.listSuggestions(suggestionsBuilder, Config.get().settings)
                    )
                    .then(
                        argument("value", SettingValueArgumentType.create())
                            .executes(context -> {
                                // Set setting value
                                Setting<?> setting = SettingArgumentType.get(context, Config.get().settings);
                                String value = SettingValueArgumentType.get(context);

                                if (setting.parse(value)) {
                                    ChatUtils.infoPrefix("Config", "Setting (highlight)%s(default) changed to (highlight)%s(default).", setting.title, value);
                                }

                                return SINGLE_SUCCESS;
                            }).suggests((context, suggestionsBuilder) ->
                                SettingValueArgumentType.listSuggestions(context, suggestionsBuilder, Config.get().settings)
                            )
                    )
            )
        );

        // Open module screen
        builder.then(
            argument("module", ModuleArgumentType.create())
                .executes(context -> {
                    Module module = context.getArgument("module", Module.class);

                    // The GUI v2 ClickGUI with this module's settings popout open.
                    Utils.screenToOpen = ClickGuiScreen.openingSettings(module);
                    return SINGLE_SUCCESS;
                })
        );

        // View or change module settings
        builder.then(
            argument("module", ModuleArgumentType.create())
                .then(
                    argument("setting", SettingArgumentType.create())
                    .executes(context -> {
                        // Get setting value
                        Setting<?> setting = SettingArgumentType.get(context);

                        ModuleArgumentType.get(context).info("Setting (highlight)%s(default) is (highlight)%s(default).", setting.title, setting.get());

                        return SINGLE_SUCCESS;
                    })
                    .then(
                        argument("value", SettingValueArgumentType.create())
                            .executes(context -> {
                                // Set setting value
                                Setting<?> setting = SettingArgumentType.get(context);
                                String value = SettingValueArgumentType.get(context);

                                if (setting.parse(value)) {
                                    ModuleArgumentType.get(context).info("Setting (highlight)%s(default) changed to (highlight)%s(default).", setting.title, value);
                                }

                                return SINGLE_SUCCESS;
                            })
                    )
                )
        );
    }
}
