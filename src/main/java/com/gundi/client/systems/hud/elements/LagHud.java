/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.network.SetbackTracker;
import com.gundi.client.utils.render.color.Color;
import com.gundi.client.utils.world.TickRate;

import java.util.Locale;

import static com.gundi.client.GundiClient.mc;

/** Warns when the server stops responding, with TPS and recent setbacks. Hidden while everything is fine. */
public class LagHud extends CardHud {
    public static final HudElementInfo<LagHud> INFO = new HudElementInfo<>(Hud.GROUP, "lag", "Warns when the server stops responding.", LagHud::new);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> threshold = sgGeneral.add(new DoubleSetting.Builder()
        .name("threshold")
        .description("Seconds without a server tick before the warning shows.")
        .defaultValue(1.0)
        .range(0.2, 10)
        .sliderRange(0.5, 5)
        .build()
    );

    private final Setting<Boolean> alwaysShow = sgGeneral.add(new BoolSetting.Builder()
        .name("always-show")
        .description("Keeps the card on screen even when the server is fine.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> setbacks = sgGeneral.add(new BoolSetting.Builder()
        .name("setbacks")
        .description("Also shows how often the server pulled you back in the last 30 seconds.")
        .defaultValue(true)
        .build()
    );

    private final AnimatedFloat visible = AnimatedFloat.tween(0.25, Easing.OUT_CUBIC, 0);
    private final String[] labels = new String[3];
    private final String[] values = new String[3];
    private final Color[] colors = new Color[3];

    public LagHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        boolean live = Utils.canUpdate() && !mc.isInSingleplayer();

        float since = live ? TickRate.INSTANCE.getTimeSinceLastTick() : 0;
        boolean lagging = since >= threshold.get();
        int recentSetbacks = live ? SetbackTracker.recent(30) : 0;
        boolean show = lagging || alwaysShow.get() || isInEditor() || (setbacks.get() && recentSetbacks >= 3);

        double vis = visible.update(hr.delta, show ? 1 : 0);

        int n = 0;
        labels[n] = "Server";
        values[n] = lagging ? String.format(Locale.ROOT, "Not responding %.1fs", since) : "OK";
        colors[n++] = lagging ? t.danger : GOOD;

        float tps = live ? TickRate.INSTANCE.getTickRate() : 20;
        labels[n] = "TPS";
        values[n] = String.format(Locale.ROOT, "%.1f", tps);
        colors[n++] = tps >= 18 ? GOOD : tps >= 15 ? OKAY : t.danger;

        if (setbacks.get()) {
            labels[n] = "Setbacks";
            values[n] = recentSetbacks + " / 30s";
            colors[n++] = recentSetbacks == 0 ? null : recentSetbacks < 3 ? OKAY : t.danger;
        }

        double w = rowsWidth(hr, labels, values, n, true);
        double h = rowsHeight(n);
        if (vis <= 0.01) {
            hr.setSize(this, w, h);
            return;
        }

        hr.r.pushAlpha(vis);
        beginCard(hr, w, h);
        drawRows(hr, labels, values, colors, n, true);
        endCard(hr);
        hr.r.popAlpha();
    }
}
