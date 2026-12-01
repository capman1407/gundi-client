package com.gundi.client.utils.misc;

import java.util.List;

/**
 * Short how-to texts shown in chat ({@code .notebot help}, {@code .swarm help}, {@code .starscript}) and in the
 * matching module's settings panel. Lines may use the chat markers {@code (highlight)} and {@code (default)};
 * {@link #plain} strips them for places that don't support them.
 */
public final class HelpTexts {
    public static final List<String> NOTEBOT = List.of(
        "Notebot plays (highlight).nbs(default) and (highlight).txt(default) songs on note blocks.",
        "1. Put song files in (highlight).minecraft/gundi-client/notebot(default).",
        "2. Place note blocks around you, within reach. In Exact Instruments mode, put the right block under each one for its instrument.",
        "3. Be in survival and run (highlight).notebot play <song>(default). It tunes the blocks first, then plays.",
        "Also: (highlight).notebot preview <song>(default) plays it only for you; (highlight)pause(default), (highlight)resume(default), (highlight)stop(default), (highlight)status(default), (highlight)randomsong(default).",
        "(highlight).notebot record start(default) records note blocks you hear, (highlight)record save <name>(default) saves them as a song."
    );

    public static final List<String> SWARM = List.of(
        "Swarm lets one Gundi client (the host) control others (workers).",
        "1. On the main client: turn on Swarm, set Mode to (highlight)Host(default), pick a port and press (highlight)Start(default).",
        "2. On each other client: turn on Swarm, set Mode to (highlight)Worker(default), enter the host's IP ((highlight)127.0.0.1(default) on the same PC) and the same port, press (highlight)Start(default).",
        "3. Send orders from the host: (highlight).swarm goto <x> <z>(default), (highlight)follow(default), (highlight)mine <block>(default), (highlight)toggle <module>(default), (highlight)exec <command>(default), (highlight)stop(default).",
        "(highlight).swarm connections(default) lists the workers, (highlight).swarm disconnect(default) ends the swarm."
    );

    public static final List<String> STARSCRIPT = List.of(
        "Text with (highlight){ }(default) placeholders is filled in live: Macros, (highlight).say(default), the window title and Discord Presence.",
        "Player: (highlight){player}(default), (highlight){player.health}(default), (highlight){player.pos}(default), (highlight){player.direction}(default), (highlight){player.dimension}(default), (highlight){player.biome}(default), (highlight){player.speed}(default).",
        "Server: (highlight){server}(default), (highlight){server.tps}(default), (highlight){server.player_count}(default), (highlight){ping}(default). Client: (highlight){fps}(default), (highlight){time}(default), (highlight){mc_version}(default), (highlight){gundi.version}(default).",
        "Items: (highlight){player.hand}(default), (highlight){player.count_items(\"totem_of_undying\")}(default). Modules: (highlight){gundi.is_module_active(\"flight\")}(default).",
        "Math and text work too: (highlight){round(player.pos.x)}(default), (highlight){player.health > 10 ? \"ok\" : \"low\"}(default)."
    );

    private HelpTexts() {}

    /** The line without the chat colour markers. */
    public static String plain(String line) {
        return line.replace("(highlight)", "").replace("(default)", "");
    }
}
