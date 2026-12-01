/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.item.ItemStack;

/**
 * Base for HUD elements that are one glass card, like {@link InfoHud}: the card springs to its new size, fades in,
 * grows away from the screen edge it's anchored to, and the content is clipped to it.
 *
 * <p>An element measures its content, then calls {@link #beginCard} with the size, draws in card-local HUD units
 * (0, 0 = the card's top-left) and calls {@link #endCard}. Use {@link #item} for item icons so they follow the card.
 */
public abstract class CardHud extends HudElement {
    // Shared layout, in HUD units (same as InfoHud)
    protected static final double ROW_H = 13;
    protected static final double PAD = 6;
    protected static final double BAR_W = 2.5, BAR_GAP = 5;
    protected static final double TEXT_SIZE = 10, SMALL_SIZE = 9;

    protected static final Color GOOD = new Color(110, 220, 140);
    protected static final Color OKAY = new Color(240, 200, 90);

    private final AnimatedFloat cardWidth = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat cardHeight = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat fade = AnimatedFloat.tween(0.35, Easing.OUT_CUBIC, 0);
    private boolean firstFrame = true;

    /** The card's offset inside the element box and its animated size, valid between beginCard and endCard. */
    protected double cardX, cardY, cardW, cardH;

    protected CardHud(HudElementInfo<?> info) {
        super(info);
    }

    /** Sizes the element, animates and draws the card, and sets up card-local drawing. */
    protected void beginCard(HudRenderer hr, double w, double h) {
        if (firstFrame) {
            cardWidth.snap(w);
            cardHeight.snap(h);
            fade.set(1);
            firstFrame = false;
        }

        cardW = cardWidth.update(hr.delta, w);
        cardH = cardHeight.update(hr.delta, h);
        double alpha = fade.update(hr.delta);

        hr.setSize(this, w, h);

        cardX = box.xAnchor == XAnchor.Right ? w - cardW : box.xAnchor == XAnchor.Center ? (w - cardW) / 2 : 0;
        cardY = box.yAnchor == YAnchor.Bottom ? h - cardH : box.yAnchor == YAnchor.Center ? (h - cardH) / 2 : 0;

        hr.r.pushAlpha(alpha);
        HudStyle.card(hr, cardX, cardY, cardW, cardH);
        hr.r.pushClip(cardX, cardY, cardW, cardH, HudStyle.radius());
        hr.r.translate(cardX, cardY);
    }

    protected void endCard(HudRenderer hr) {
        hr.r.popClip();
        hr.r.popAlpha();
    }

    /** Draws the accent bar on the left, or on the right when mirrored. Returns the space it takes. */
    protected double accentBar(HudRenderer hr, boolean show) {
        if (!show) return 0;
        HudStyle.accentBar(hr, HudStyle.accentBarX(mirrored(), cardW, PAD, BAR_W), PAD, BAR_W, cardH - PAD * 2);
        return BAR_W + BAR_GAP - 1;
    }

    /** Queues an item icon at card-local (x, y). Hidden while the card is still growing past that spot. */
    protected void item(HudRenderer hr, ItemStack stack, double x, double y, double size, boolean overlay) {
        if (x + size > cardW + 0.5 || y + size > cardH + 0.5) return;
        hr.item(stack, cardX + x, cardY + y, size, overlay);
    }

    /** A rounded progress bar (0..1) with a dim track. */
    protected static void bar(HudRenderer hr, double x, double y, double w, double h, double progress, Color color, Color track) {
        hr.r.rect(x, y, w, h, h / 2, track);
        double fw = Math.max(0, Math.min(1, progress)) * w;
        if (fw > 0.5) hr.r.rect(x, y, Math.max(fw, h), h, h / 2, color);
    }

    // Label / value rows, the InfoHud look

    protected static final double LABEL_GAP = 8;

    /** Card size for {@code n} rows: labels in one column, values in the next, an optional accent bar. */
    protected double rowsWidth(HudRenderer hr, String[] labels, String[] values, int n, boolean bar) {
        double lw = 0, vw = 0;
        for (int i = 0; i < n; i++) {
            lw = Math.max(lw, hr.textWidth(labels[i], TEXT_SIZE, UiFontWeight.MEDIUM));
            vw = Math.max(vw, hr.textWidth(values[i], TEXT_SIZE, UiFontWeight.MEDIUM));
        }
        return PAD + (bar ? BAR_W + BAR_GAP - 1 : 0) + lw + LABEL_GAP + vw + PAD;
    }

    protected static double rowsHeight(int n) {
        return n * ROW_H + PAD * 2;
    }

    /** Draws rows inside the current card. {@code colors[i]} null uses the theme text color. Mirrors on the right. */
    protected void drawRows(HudRenderer hr, String[] labels, String[] values, Color[] colors, int n, boolean bar) {
        Theme t = HudStyle.theme();
        double barSpace = accentBar(hr, bar);
        boolean mirrored = mirrored();

        double lw = 0;
        for (int i = 0; i < n; i++) lw = Math.max(lw, hr.textWidth(labels[i], TEXT_SIZE, UiFontWeight.MEDIUM));

        double labelX = mirrored ? PAD : PAD + barSpace;
        double valueX = labelX + lw + LABEL_GAP;
        double valueRight = cardW - PAD - (mirrored ? barSpace : 0);
        double textY = (ROW_H - hr.lineHeight(TEXT_SIZE, UiFontWeight.MEDIUM)) / 2;

        for (int i = 0; i < n; i++) {
            double y = PAD + i * ROW_H + textY;
            hr.text(labels[i], labelX, y, TEXT_SIZE, UiFontWeight.MEDIUM, t.textDim);
            double vx = mirrored ? valueRight - hr.textWidth(values[i], TEXT_SIZE, UiFontWeight.MEDIUM) : valueX;
            hr.text(values[i], vx, y, TEXT_SIZE, UiFontWeight.MEDIUM, colors[i] != null ? colors[i] : t.text);
        }
    }

    /** Green / yellow / red by a fraction (1 = full). */
    protected static Color fractionColor(double f, Color danger) {
        return f > 0.5 ? GOOD : f > 0.2 ? OKAY : danger;
    }
}
