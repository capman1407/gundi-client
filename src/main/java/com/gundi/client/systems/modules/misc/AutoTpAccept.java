/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.misc;

import com.gundi.client.events.game.ReceiveMessageEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.settings.*;
import com.gundi.client.systems.friends.Friends;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.utils.misc.Notifications;
import com.gundi.client.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Accepts teleport requests from friends (and an optional whitelist) only. Everyone else is ignored, because on an
 * anarchy server accepting a stranger's /tpa usually means getting killed or followed home.
 */
public class AutoTpAccept extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> friends = sgGeneral.add(new BoolSetting.Builder()
        .name("friends")
        .description("Accepts requests from your friends.")
        .defaultValue(true)
        .build()
    );

    private final Setting<List<String>> whitelist = sgGeneral.add(new StringListSetting.Builder()
        .name("whitelist")
        .description("Extra names to accept requests from, even if they aren't friends.")
        .build()
    );

    private final Setting<List<String>> patterns = sgGeneral.add(new StringListSetting.Builder()
        .name("request-patterns")
        .description("Regexes for an incoming request. Group 1 must be the player's name.")
        .defaultValue(List.of(
            "^(\\w{3,16}) (?:has requested to|wants to) teleport to you",
            "^(\\w{3,16}) sent you a (?:teleport|tpa) request",
            "^Teleport request from (\\w{3,16})"
        ))
        .onChanged(list -> compile())
        .build()
    );

    private final Setting<String> command = sgGeneral.add(new StringSetting.Builder()
        .name("accept-command")
        .description("Command sent to accept. {name} becomes the player's name.")
        .defaultValue("/tpy {name}")
        .build()
    );

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks to wait before accepting.")
        .defaultValue(10)
        .range(0, 200)
        .sliderRange(0, 60)
        .build()
    );

    private final Setting<Boolean> notifyIgnored = sgGeneral.add(new BoolSetting.Builder()
        .name("notify-ignored")
        .description("Shows a notification when a request from someone else is ignored.")
        .defaultValue(true)
        .build()
    );

    private final List<Pattern> compiled = new ArrayList<>();
    private String pending;
    private int timer;

    public AutoTpAccept() {
        super(Categories.Misc, "auto-tp-accept", "Accepts /tpa requests from friends only.");
        compile();
    }

    @Override
    public void onActivate() {
        compile();
        pending = null;
    }

    private void compile() {
        compiled.clear();
        for (String p : patterns.get()) {
            try {
                compiled.add(Pattern.compile(p));
            } catch (PatternSyntaxException e) {
                if (isActive()) error("Bad pattern: %s", p);
            }
        }
    }

    @EventHandler
    private void onMessage(ReceiveMessageEvent event) {
        String text = event.getMessage().getString().trim();

        for (Pattern p : compiled) {
            Matcher m = p.matcher(text);
            if (!m.find() || m.groupCount() < 1) continue;

            String name = m.group(1);
            if (isTrusted(name)) {
                pending = name;
                timer = delay.get();
            } else if (notifyIgnored.get()) {
                Notifications.post("Teleport request", "Ignored request from " + name, Notifications.Kind.Info, "tpa-ignored");
            }
            return;
        }
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (pending == null) return;
        if (timer-- > 0) return;

        String name = pending;
        pending = null;
        ChatUtils.sendPlayerMsg(command.get().replace("{name}", name), false);
        info("Accepted teleport request from (highlight)%s(default).", name);
        Notifications.post("Teleport request", "Accepted " + name, Notifications.Kind.Good, "tpa-accepted");
    }

    private boolean isTrusted(String name) {
        for (String w : whitelist.get()) if (w.equalsIgnoreCase(name)) return true;
        if (!friends.get() || mc.getNetworkHandler() == null) return false;

        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(name);
        return entry != null ? Friends.get().isFriend(entry) : Friends.get().get(name) != null;
    }
}
