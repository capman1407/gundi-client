/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.gundi.client.GundiClient.mc;

/** Active status effects with their level and time left. Effects about to run out blink. */
public class PotionsHud extends CardHud {
    public static final HudElementInfo<PotionsHud> INFO = new HudElementInfo<>(Hud.GROUP, "potions", "Shows your active effects and how long they last.", PotionsHud::new);

    private static final double DOT = 5, DOT_GAP = 5, TIME_GAP = 10;
    private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> hideAmbient = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-beacon")
        .description("Hides effects from beacons and conduits.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> blinkBelow = sgGeneral.add(new IntSetting.Builder()
        .name("blink-below")
        .description("Seconds left at which an effect starts blinking. 0 turns it off.")
        .defaultValue(10)
        .range(0, 60)
        .sliderRange(0, 30)
        .build()
    );

    private final Setting<Boolean> effectColor = sgGeneral.add(new BoolSetting.Builder()
        .name("effect-color")
        .description("Colors the name with the effect's own color instead of the theme text color.")
        .defaultValue(false)
        .build()
    );

    private final List<StatusEffectInstance> effects = new ArrayList<>();
    private List<StatusEffectInstance> preview;
    private final Color dot = new Color();
    private final Color nameColor = new Color();

    public PotionsHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        effects.clear();
        if (mc.player != null) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (hideAmbient.get() && e.isAmbient()) continue;
                effects.add(e);
            }
        }
        if (effects.isEmpty()) {
            if (!isInEditor()) {
                hr.setSize(this, 40, ROW_H + PAD * 2);
                return;
            }
            if (preview == null) preview = List.of(
                new StatusEffectInstance(StatusEffects.STRENGTH, 20 * 175, 1),
                new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 20 * 342, 0),
                new StatusEffectInstance(StatusEffects.RESISTANCE, 20 * 8, 2)
            );
            effects.addAll(preview);
        }
        effects.sort(Comparator.comparingInt(e -> e.isInfinite() ? Integer.MAX_VALUE : e.getDuration()));

        double nameW = 0, timeW = 0;
        for (StatusEffectInstance e : effects) {
            nameW = Math.max(nameW, hr.textWidth(name(e), TEXT_SIZE, UiFontWeight.MEDIUM));
            timeW = Math.max(timeW, hr.textWidth(time(e), TEXT_SIZE, UiFontWeight.MEDIUM));
        }

        double w = PAD + DOT + DOT_GAP + nameW + TIME_GAP + timeW + PAD;
        double h = PAD * 2 + effects.size() * ROW_H;
        beginCard(hr, w, h);

        boolean mirrored = mirrored();
        double textY = (ROW_H - hr.lineHeight(TEXT_SIZE, UiFontWeight.MEDIUM)) / 2;
        double blinkPhase = (Math.sin(System.nanoTime() / 1e9 * Math.PI * 4) + 1) / 2;

        for (int i = 0; i < effects.size(); i++) {
            StatusEffectInstance e = effects.get(i);
            double y = PAD + i * ROW_H;

            int rgb = e.getEffectType().value().getColor();
            dot.set((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255);

            boolean blink = !e.isInfinite() && blinkBelow.get() > 0 && e.getDuration() < blinkBelow.get() * 20;
            double rowAlpha = blink ? 0.35 + 0.65 * blinkPhase : 1;

            String name = name(e), time = time(e);
            double nw = hr.textWidth(name, TEXT_SIZE, UiFontWeight.MEDIUM);
            double tw = hr.textWidth(time, TEXT_SIZE, UiFontWeight.MEDIUM);

            nameColor.set(effectColor.get() ? dot : t.text);

            hr.r.pushAlpha(rowAlpha);
            if (mirrored) {
                // Time on the left, name and dot hugging the right edge.
                hr.text(time, PAD, y + textY, TEXT_SIZE, UiFontWeight.MEDIUM, t.textDim);
                double dotX = cardW - PAD - DOT;
                hr.r.circle(dotX + DOT / 2, y + ROW_H / 2, DOT / 2, dot);
                hr.text(name, dotX - DOT_GAP - nw, y + textY, TEXT_SIZE, UiFontWeight.MEDIUM, nameColor);
            } else {
                hr.r.circle(PAD + DOT / 2, y + ROW_H / 2, DOT / 2, dot);
                hr.text(name, PAD + DOT + DOT_GAP, y + textY, TEXT_SIZE, UiFontWeight.MEDIUM, nameColor);
                hr.text(time, cardW - PAD - tw, y + textY, TEXT_SIZE, UiFontWeight.MEDIUM, t.textDim);
            }
            hr.r.popAlpha();
        }

        endCard(hr);
    }

    private static String name(StatusEffectInstance e) {
        int amp = e.getAmplifier();
        String level = amp >= 0 && amp < ROMAN.length ? ROMAN[amp] : " " + (amp + 1);
        return e.getEffectType().value().getName().getString() + level;
    }

    private static String time(StatusEffectInstance e) {
        if (e.isInfinite()) return "inf";
        int seconds = e.getDuration() / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
