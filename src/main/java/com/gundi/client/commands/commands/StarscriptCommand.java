package com.gundi.client.commands.commands;

import com.gundi.client.commands.Command;
import com.gundi.client.utils.misc.HelpTexts;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;

/** {@code .starscript}: prints the most useful {@code {placeholders}} for Macros, {@code .say} and the window title. */
public class StarscriptCommand extends Command {
    public StarscriptCommand() {
        super("starscript", "Shows the {placeholders} you can use in Macros, .say and the window title.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(context -> {
            for (String line : HelpTexts.STARSCRIPT) info("%s", line);
            return SINGLE_SUCCESS;
        });
    }
}
