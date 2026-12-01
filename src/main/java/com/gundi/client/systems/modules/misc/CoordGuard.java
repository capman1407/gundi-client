/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.misc;

import com.gundi.client.events.game.SendMessageEvent;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.utils.misc.Notifications;
import com.gundi.client.utils.player.PlayerUtils;
import com.gundi.client.utils.world.Dimension;
import meteordevelopment.orbit.EventHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stops you from leaking your own coordinates in chat, whispers and group chats. A blocked message goes through if
 * you send exactly the same thing again within a few seconds.
 * <p>
 * Commands are checked from ClientPlayNetworkHandlerMixin#onSendChatCommand.
 */
public class CoordGuard extends Module {
    private static final Pattern NUMBER = Pattern.compile("(?<![\\w.])(-?\\d{1,3}(?:[,_]\\d{3})+|-?\\d+(?:\\.\\d+)?)(\\s*[kK])?(?![\\w])");

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> tolerance = sgGeneral.add(new IntSetting.Builder()
        .name("tolerance")
        .description("How close a number has to be to your real X or Z to count, in blocks.")
        .defaultValue(150)
        .range(1, 5000)
        .sliderRange(10, 1000)
        .build()
    );

    private final Setting<Integer> minDistance = sgGeneral.add(new IntSetting.Builder()
        .name("min-distance-from-spawn")
        .description("Only guards while you're at least this far from 0, 0, where coordinates aren't secret.")
        .defaultValue(1000)
        .range(0, 100000)
        .sliderRange(0, 10000)
        .build()
    );

    private final Setting<Boolean> requireBoth = sgGeneral.add(new BoolSetting.Builder()
        .name("require-both")
        .description("Only blocks when both an X-like and a Z-like number appear. Off blocks on either one.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> otherDimension = sgGeneral.add(new BoolSetting.Builder()
        .name("other-dimension")
        .description("Also catches your coordinates converted to the Nether or Overworld (x8 / ÷8).")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> commands = sgGeneral.add(new BoolSetting.Builder()
        .name("commands")
        .description("Also checks commands like /msg, /r and /gc.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> confirmSeconds = sgGeneral.add(new IntSetting.Builder()
        .name("confirm-window")
        .description("Seconds in which sending the same message again lets it through.")
        .defaultValue(8)
        .range(1, 60)
        .sliderRange(2, 20)
        .build()
    );

    private String lastBlocked;
    private long lastBlockedAt;
    private final List<double[]> numbers = new ArrayList<>();

    public CoordGuard() {
        super(Categories.Misc, "coord-guard", "Blocks chat messages that would leak your coordinates. Send again to confirm.");
    }

    @EventHandler
    private void onSendMessage(SendMessageEvent event) {
        if (shouldBlock(event.message)) event.cancel();
    }

    /** Called by the mixin for commands. True cancels the command. */
    public boolean shouldBlockCommand(String command) {
        return isActive() && commands.get() && shouldBlock(command);
    }

    private boolean shouldBlock(String message) {
        if (mc.player == null || message == null) return false;

        double px = mc.player.getX(), pz = mc.player.getZ();
        if (Math.max(Math.abs(px), Math.abs(pz)) < minDistance.get()) return false;
        if (!leaks(message, px, pz)) return false;

        long now = System.currentTimeMillis();
        if (message.equals(lastBlocked) && now - lastBlockedAt < confirmSeconds.get() * 1000L) {
            lastBlocked = null;
            return false;
        }

        lastBlocked = message;
        lastBlockedAt = now;
        String text = String.format(Locale.ROOT, "Looks like your coordinates. Send it again within %ds to confirm.", confirmSeconds.get());
        warning(text);
        Notifications.post("Coord Guard", text, Notifications.Kind.Warning, "coord-guard");
        return true;
    }

    private boolean leaks(String message, double px, double pz) {
        numbers.clear();
        Matcher m = NUMBER.matcher(message);
        while (m.find()) {
            try {
                double v = Double.parseDouble(m.group(1).replace(",", "").replace("_", ""));
                boolean thousands = m.group(2) != null;
                if (thousands) v *= 1000;
                // "12k" is vague, so it gets at least 1000 blocks of slack.
                numbers.add(new double[]{v, thousands ? Math.max(tolerance.get(), 1000) : tolerance.get()});
            } catch (NumberFormatException ignored) {
            }
        }
        if (numbers.isEmpty()) return false;

        if (matches(px, pz)) return true;

        if (otherDimension.get()) {
            Dimension dim = PlayerUtils.getDimension();
            if (dim == Dimension.Overworld && matches(px / 8, pz / 8)) return true;
            if (dim == Dimension.Nether && matches(px * 8, pz * 8)) return true;
        }
        return false;
    }

    private boolean matches(double x, double z) {
        boolean xHit = false, zHit = false;
        for (double[] n : numbers) {
            double v = Math.abs(n[0]), slack = n[1];
            // Small numbers (times, counts) are never treated as coordinates.
            if (v < 100) continue;
            if (Math.abs(v - Math.abs(x)) <= slack) xHit = true;
            if (Math.abs(v - Math.abs(z)) <= slack) zHit = true;
        }
        return requireBoth.get() ? xHit && zHit : xHit || zHit;
    }
}
