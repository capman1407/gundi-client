package com.gundi.client.ui.features.search;

import com.gundi.client.commands.Commands;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.gundi.client.GundiClient.mc;

/**
 * Runs Gundi commands typed into the search bar (text starting with the command prefix) and offers completions
 * for them, using the same command dispatcher as chat. Commands only exist while you're in a world.
 */
public final class CommandSuggest {
    private static final int MAX_SUGGESTIONS = 30;

    private final List<Suggestion> suggestions = new ArrayList<>();
    private CompletableFuture<Suggestions> pending;
    private String input;

    /** Whether commands can run right now. */
    public static boolean available() {
        return mc.getNetworkHandler() != null;
    }

    /** Asks for completions of {@code input} (the command without its prefix). Results show up in {@link #list()}. */
    public void update(String input) {
        if (input.equals(this.input)) return;
        this.input = input;
        suggestions.clear();
        pending = null;
        if (!available()) return;

        try {
            ParseResults<CommandSource> parse = Commands.DISPATCHER.parse(input, mc.getNetworkHandler().getCommandSource());
            pending = Commands.DISPATCHER.getCompletionSuggestions(parse, input.length());
        } catch (Exception e) {
            pending = null;
        }
    }

    /** Picks up finished completions. Call once per frame. */
    public void poll() {
        if (pending == null || !pending.isDone()) return;

        suggestions.clear();
        try {
            List<Suggestion> list = pending.getNow(null).getList();
            for (int i = 0; i < list.size() && i < MAX_SUGGESTIONS; i++) {
                // Already fully typed: nothing to complete.
                if (!list.get(i).apply(input).equals(input)) suggestions.add(list.get(i));
            }
        } catch (Exception ignored) {
            // A failed completion just means no suggestions.
        }
        pending = null;
    }

    public List<Suggestion> list() {
        return suggestions;
    }

    /** The input with suggestion {@code index} filled in. */
    public String apply(int index) {
        return suggestions.get(index).apply(input);
    }

    /**
     * Runs a command (without its prefix).
     *
     * @return null if it ran, otherwise why it didn't
     */
    public static String run(String command) {
        if (!available()) return "Join a world to run commands";

        try {
            Commands.dispatch(command);
            return null;
        } catch (CommandSyntaxException e) {
            return e.getMessage();
        } catch (Exception e) {
            return "That command failed: " + e.getMessage();
        }
    }
}
