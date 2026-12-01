package com.gundi.client.commands.commands;

import com.gundi.client.commands.Command;
import com.gundi.client.ui.screens.ComponentDemoScreen;
import com.gundi.client.ui.screens.RenderTestScreen;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.ProfilingEventBus;

import java.util.List;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;

/** Gundi's own commands: {@code .gundi guitest} (renderer test), {@code .gundi uidemo} (component demo) and {@code .gundi perf} (event timing). */
public class GundiCommand extends Command {
    public GundiCommand() {
        super("gundi", "Gundi Client tools.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.then(literal("guitest").executes(context -> {
            Utils.screenToOpen = new RenderTestScreen();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("uidemo").executes(context -> {
            Utils.screenToOpen = new ComponentDemoScreen();
            return SINGLE_SUCCESS;
        }));

        // .gundi perf start | stop | report
        builder.then(literal("perf")
            .then(literal("start").executes(context -> {
                ProfilingEventBus.start();
                info("Measuring event time. Play normally, then run (highlight).gundi perf report(default).");
                return SINGLE_SUCCESS;
            }))
            .then(literal("stop").executes(context -> {
                report();
                ProfilingEventBus.stop();
                info("Stopped measuring.");
                return SINGLE_SUCCESS;
            }))
            .then(literal("report").executes(context -> {
                report();
                return SINGLE_SUCCESS;
            }))
        );
    }

    private void report() {
        double seconds = ProfilingEventBus.seconds();
        List<ProfilingEventBus.Stat> stats = ProfilingEventBus.snapshot();
        if (seconds <= 0 || stats.isEmpty()) {
            info("Nothing measured yet. Run (highlight).gundi perf start(default) first.");
            return;
        }

        info("Event time over the last %.0f s (ms per second of play, avg and worst per call):", seconds);
        int shown = 0;
        for (ProfilingEventBus.Stat s : stats) {
            if (shown++ >= 12) break;
            double msPerSecond = s.nanos() / 1e6 / seconds;
            double avgUs = s.calls() == 0 ? 0 : s.nanos() / 1e3 / s.calls();
            String name = s.type.getName();
            name = name.substring(name.lastIndexOf('.') + 1).replace('$', '.');
            info("(highlight)%s(default): %.2f ms/s, avg %.0f µs, worst %.2f ms, %d calls", name, msPerSecond, avgUs, s.max() / 1e6, s.calls());
        }
    }
}
