/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.misc.swarm;

import com.gundi.client.events.game.GameJoinedEvent;
import com.gundi.client.events.game.GameLeftEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.TextBlock;
import com.gundi.client.utils.misc.HelpTexts;
import meteordevelopment.orbit.EventHandler;

public class Swarm extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .description("What type of client to run.")
        .defaultValue(Mode.Host)
        .build()
    );

    private final Setting<String> ipAddress = sgGeneral.add(new StringSetting.Builder()
        .name("ip")
        .description("The IP address of the host server.")
        .defaultValue("localhost")
        .visible(() -> mode.get() == Mode.Worker)
        .build()
    );

    private final Setting<Integer> serverPort = sgGeneral.add(new IntSetting.Builder()
        .name("port")
        .description("The port used for connections.")
        .defaultValue(6969)
        .range(1, 65535)
        .noSlider()
        .build()
    );

    public SwarmHost host;
    public SwarmWorker worker;

    public Swarm() {
        super(Categories.Misc, "swarm", "Allows you to control multiple instances of Gundi from one central host.");
    }

    @Override
    public ModuleExtras extras() {
        return new ModuleExtras("Swarm").help(HelpTexts.SWARM).content(ctx -> new Column(
            new TextBlock(this::status),
            new ButtonRow()
                .button(() -> "Start", this::start, "Start hosting or connect to the host, depending on Mode").primary()
                .button(() -> "Stop", this::close, "Stop hosting or disconnect")
        ));
    }

    private String status() {
        if (!isActive()) return "Turn Swarm on, then press Start.";
        if (isHost()) return "Hosting on port %d, %d worker(s) connected.".formatted(serverPort.get(), host.getConnectionCount());
        if (isWorker()) return "Worker, connected to %s:%d.".formatted(ipAddress.get(), serverPort.get());
        return "Not running. Mode: " + mode.get().name() + ".";
    }

    private void start() {
        if (!isActive()) {
            warning("Turn Swarm on first.");
            return;
        }

        close();
        if (mode.get() == Mode.Host) host = new SwarmHost(serverPort.get());
        else worker = new SwarmWorker(ipAddress.get(), serverPort.get());
    }

    @Override
    public String getInfoString() {
        return mode.get().name();
    }

    @Override
    public void onActivate() {
        close();
    }

    @Override
    public void onDeactivate() {
        close();
    }

    public void close() {
        try {
            if (host != null) {
                host.disconnect();
                host = null;
            }
            if (worker != null) {
                worker.disconnect();
                worker = null;
            }
        } catch (Exception ignored) {}
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        toggle();
    }

    @EventHandler
    private void onGameJoin(GameJoinedEvent event) {
        toggle();
    }

    @Override
    public void toggle() {
        close();
        super.toggle();
    }

    public boolean isHost() {
        return mode.get() == Mode.Host && host != null && !host.isInterrupted();
    }

    public boolean isWorker() {
        return mode.get() == Mode.Worker && worker != null && !worker.isInterrupted();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (isWorker()) worker.tick();
    }

    public enum Mode {
        Host,
        Worker
    }
}
