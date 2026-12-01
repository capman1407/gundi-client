/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.Notifications;
import com.gundi.client.utils.misc.Notifications.Kind;
import com.gundi.client.utils.misc.Notifications.Notification;
import com.gundi.client.utils.render.color.Color;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * A stack of notification cards (totem pops, visual range, setbacks...). Sources post with {@link Notifications#post}.
 * New cards slide in from the screen edge the element is anchored to and fade out when they expire.
 */
public class NotificationsHud extends HudElement {
    public static final HudElementInfo<NotificationsHud> INFO = new HudElementInfo<>(Hud.GROUP, "notifications", "Shows notifications from Notifier, setbacks and other modules as cards.", NotificationsHud::new);

    private static final double PAD = 6, GAP = 4, STRIPE_W = 2.5, STRIPE_GAP = 6;
    private static final double TITLE_SIZE = 10, TEXT_SIZE = 9;
    private static final double SLIDE_IN = 0.35, FADE_OUT = 0.45;

    private static final Color GOOD = new Color(110, 220, 140);
    private static final Color WARN = new Color(240, 200, 90);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> lifetime = sgGeneral.add(new DoubleSetting.Builder()
        .name("lifetime")
        .description("Seconds a notification stays on screen.")
        .defaultValue(4)
        .range(1, 30)
        .sliderRange(1, 15)
        .build()
    );

    private final Setting<Integer> maxShown = sgGeneral.add(new IntSetting.Builder()
        .name("max-shown")
        .description("Most notifications shown at once. Older ones are hidden first.")
        .defaultValue(5)
        .range(1, 12)
        .sliderRange(1, 12)
        .build()
    );

    private final Setting<Integer> minWidth = sgGeneral.add(new IntSetting.Builder()
        .name("min-width")
        .description("Narrowest a card gets, in HUD units.")
        .defaultValue(120)
        .range(40, 300)
        .sliderRange(60, 240)
        .build()
    );

    private final List<Notification> live = new ArrayList<>();
    private final Map<Notification, AnimatedFloat> offsets = new IdentityHashMap<>();
    private final List<Notification> preview = new ArrayList<>();

    public NotificationsHud() {
        super(INFO);
        preview.add(Notifications.unqueued("Notifications", "Totem pops, visual range and setbacks show here.", Kind.Info));
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        Notifications.collect(live, lifetime.get());

        boolean editorPreview = live.isEmpty() && isInEditor() && preview.getFirst() != null;
        List<Notification> shown = editorPreview ? preview : live;

        int from = Math.max(0, shown.size() - maxShown.get());
        int count = shown.size() - from;

        // Measure
        double cardW = minWidth.get();
        for (int i = from; i < shown.size(); i++) {
            Notification n = shown.get(i);
            double w = PAD + STRIPE_W + STRIPE_GAP + Math.max(hr.textWidth(n.title, TITLE_SIZE, UiFontWeight.MEDIUM), hr.textWidth(n.text, TEXT_SIZE, UiFontWeight.REGULAR)) + PAD;
            cardW = Math.max(cardW, w);
        }
        double cardH = PAD * 2 + hr.lineHeight(TITLE_SIZE, UiFontWeight.MEDIUM) + 2 + hr.lineHeight(TEXT_SIZE, UiFontWeight.REGULAR);

        double totalH = count == 0 ? cardH : count * cardH + (count - 1) * GAP;
        hr.setSize(this, cardW, totalH);
        if (count == 0) return;

        offsets.keySet().removeIf(k -> !shown.contains(k));

        boolean mirrored = mirrored();
        boolean fromBottom = box.yAnchor == YAnchor.Bottom;

        for (int i = 0; i < count; i++) {
            Notification n = shown.get(from + i);
            // Newest is nearest the anchored edge.
            double targetY = fromBottom ? totalH - cardH - (count - 1 - i) * (cardH + GAP) : (count - 1 - i) * (cardH + GAP);

            AnimatedFloat y = offsets.computeIfAbsent(n, k -> AnimatedFloat.spring(SpringConfig.SOFT, targetY));
            double cy = y.update(hr.delta, targetY);

            double age = editorPreview ? 1 : n.age();
            double in = Easing.OUT_CUBIC.apply(Math.min(1, age / SLIDE_IN));
            double out = editorPreview ? 1 : Math.min(1, Math.max(0, (lifetime.get() - age) / FADE_OUT));
            double alpha = Math.min(in, out);
            double slide = (1 - in) * (cardW * 0.35) * (mirrored ? 1 : -1);

            drawCard(hr, t, n, slide, cy, cardW, cardH, alpha, mirrored);
            hr.r.flush();
        }
    }

    private void drawCard(HudRenderer hr, Theme t, Notification n, double x, double y, double w, double h, double alpha, boolean mirrored) {
        hr.r.pushAlpha(alpha);
        HudStyle.card(hr, x, y, w, h);

        Color stripe = switch (n.kind) {
            case Good -> GOOD;
            case Warning -> WARN;
            case Danger -> t.danger;
            default -> t.accent;
        };

        double stripeX = x + HudStyle.accentBarX(mirrored, w, PAD, STRIPE_W);
        hr.r.rect(stripeX, y + PAD, STRIPE_W, h - PAD * 2, STRIPE_W / 2, stripe);

        double titleH = hr.lineHeight(TITLE_SIZE, UiFontWeight.MEDIUM);
        double textX = mirrored ? x + w - PAD - STRIPE_W - STRIPE_GAP : x + PAD + STRIPE_W + STRIPE_GAP;
        double titleX = mirrored ? textX - hr.textWidth(n.title, TITLE_SIZE, UiFontWeight.MEDIUM) : textX;
        double bodyX = mirrored ? textX - hr.textWidth(n.text, TEXT_SIZE, UiFontWeight.REGULAR) : textX;

        hr.text(n.title, titleX, y + PAD, TITLE_SIZE, UiFontWeight.MEDIUM, t.text);
        hr.text(n.text, bodyX, y + PAD + titleH + 2, TEXT_SIZE, UiFontWeight.REGULAR, t.textDim);

        hr.r.popAlpha();
    }
}
