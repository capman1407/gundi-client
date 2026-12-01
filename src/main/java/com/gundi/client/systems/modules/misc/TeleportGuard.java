/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.misc;

import com.gundi.client.events.game.GameLeftEvent;
import com.gundi.client.events.game.ReceiveMessageEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.movement.*;
import com.gundi.client.systems.modules.player.AntiAFK;
import com.gundi.client.utils.misc.Notifications;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Keeps server teleport countdowns (/tpa, /home, /spawn) from being cancelled by your own modules. On 6b6t,
 * crouching cancels a /tpa countdown and moving cancels /spawn, and modules like Sneak, Scaffold or Auto Walk do
 * exactly that. While a countdown runs, the chosen modules are turned off, then turned back on when it ends.
 */
public class TeleportGuard extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<Module>> modules = sgGeneral.add(new ModuleListSetting.Builder()
        .name("modules")
        .description("Modules to pause while a teleport countdown runs.")
        .defaultValue(Sneak.class, Scaffold.class, SafeWalk.class, AutoWalk.class, AntiAFK.class, Anchor.class, Parkour.class)
        .build()
    );

    private final Setting<List<String>> startPatterns = sgGeneral.add(new StringListSetting.Builder()
        .name("start-patterns")
        .description("Regexes (case-insensitive) for a chat line that starts a countdown.")
        .defaultValue(List.of(
            "teleport(?:ing|ation)? (?:will )?(?:commence|start|happen)s? in",
            "teleporting(?: you)? in \\d",
            "don'?t move",
            "stand still",
            "accepted your teleport request"
        ))
        .onChanged(list -> compile())
        .build()
    );

    private final Setting<List<String>> endPatterns = sgGeneral.add(new StringListSetting.Builder()
        .name("end-patterns")
        .description("Regexes (case-insensitive) for a chat line that ends the countdown early.")
        .defaultValue(List.of(
            "^teleport(?:ed|ing)(?: you)?(?: to|\\.|!|$)",
            "teleport(?:ation)? (?:was )?cancel+ed",
            "you moved",
            "pending teleport"
        ))
        .onChanged(list -> compile())
        .build()
    );

    private final Setting<Integer> timeout = sgGeneral.add(new IntSetting.Builder()
        .name("timeout")
        .description("Seconds after which the modules come back even if no end message arrived.")
        .defaultValue(35)
        .range(3, 120)
        .sliderRange(5, 60)
        .build()
    );

    private final Setting<Boolean> releaseSneak = sgGeneral.add(new BoolSetting.Builder()
        .name("release-sneak")
        .description("Also releases the sneak key while the countdown runs.")
        .defaultValue(true)
        .build()
    );

    private final List<Pattern> start = new ArrayList<>();
    private final List<Pattern> end = new ArrayList<>();
    private final List<Module> paused = new ArrayList<>();

    private boolean guarding;
    private long guardUntil;
    private Vec3d lastPos;

    public TeleportGuard() {
        super(Categories.Misc, "teleport-guard", "Pauses sneaking and moving modules during /tpa, /home and /spawn countdowns.");
        compile();
    }

    @Override
    public void onActivate() {
        compile();
    }

    @Override
    public void onDeactivate() {
        stop(false);
    }

    private void compile() {
        compileInto(startPatterns.get(), start);
        compileInto(endPatterns.get(), end);
    }

    private void compileInto(List<String> from, List<Pattern> to) {
        to.clear();
        for (String p : from) {
            try {
                to.add(Pattern.compile(p, Pattern.CASE_INSENSITIVE));
            } catch (PatternSyntaxException e) {
                if (isActive()) error("Bad pattern: %s", p);
            }
        }
    }

    @EventHandler
    private void onMessage(ReceiveMessageEvent event) {
        String text = event.getMessage().getString();

        if (guarding) {
            for (Pattern p : end) {
                if (p.matcher(text).find()) {
                    stop(true);
                    return;
                }
            }
        }

        for (Pattern p : start) {
            if (p.matcher(text).find()) {
                begin();
                return;
            }
        }
    }

    private void begin() {
        guardUntil = System.currentTimeMillis() + timeout.get() * 1000L;
        lastPos = mc.player != null ? mc.player.getEntityPos() : null;
        if (guarding) return;

        guarding = true;
        for (Module m : modules.get()) {
            if (m != this && m.isActive()) {
                m.toggle();
                paused.add(m);
            }
        }

        Notifications.post("Teleport Guard", paused.isEmpty() ? "Hold still for the countdown" : "Paused " + paused.size() + (paused.size() == 1 ? " module" : " modules") + " for the countdown", Notifications.Kind.Info, "tp-guard");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (!guarding || mc.player == null) return;

        if (releaseSneak.get()) mc.options.sneakKey.setPressed(false);

        // A long jump in position means the teleport happened.
        Vec3d pos = mc.player.getEntityPos();
        if (lastPos != null && pos.squaredDistanceTo(lastPos) > 64 * 64) {
            stop(true);
            return;
        }
        lastPos = pos;

        if (System.currentTimeMillis() > guardUntil) stop(true);
    }

    @EventHandler
    private void onLeave(GameLeftEvent event) {
        stop(false);
    }

    private void stop(boolean notify) {
        if (!guarding) return;
        guarding = false;

        for (Module m : paused) {
            if (!m.isActive()) m.toggle();
        }
        if (notify && !paused.isEmpty()) Notifications.post("Teleport Guard", "Modules back on", Notifications.Kind.Good, "tp-guard");
        paused.clear();
    }
}
