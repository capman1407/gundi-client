package com.gundi.client.ui.core;

import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the hovered component's tooltip after a short delay, fading and sliding it in next to the mouse.
 * Long text wraps onto several lines.
 */
final class Tooltips {
    private static final double OFFSET_X = 10, OFFSET_Y = 14, PAD = 6, SLIDE = 4, RADIUS = 6, MAX_WIDTH = 260, LINE_GAP = 1;

    private Component owner;
    private String text;
    private double waited;
    private final Tween shown = new Tween(0);

    // The wrapped lines, rebuilt only when the text or size changes.
    private final List<String> lines = new ArrayList<>();
    private String wrappedText;
    private double wrappedSize, wrappedMax, wrappedWidth;

    void update(double delta, Component hovered, boolean mouseDown) {
        Theme t = ThemeManager.get();
        Component next = mouseDown ? null : ownerOf(hovered);

        if (next != owner) {
            owner = next;
            waited = 0;
            shown.start(0, t.tooltipTime, Easing.OUT_CUBIC);
        }

        if (owner != null) {
            waited += delta;
            if (waited >= t.tooltipDelay && shown.target() != 1) {
                text = owner.tooltip;
                shown.start(1, t.tooltipTime, Easing.OUT_CUBIC);
            }
        }

        shown.update(delta);
    }

    void render(UiRenderer r, double mouseX, double mouseY, double screenW, double screenH) {
        double p = shown.get();
        if (p <= 0 || text == null || text.isEmpty()) return;

        Theme t = ThemeManager.get();
        double size = t.descriptionSize + 1;
        wrap(r, size, Math.min(MAX_WIDTH, screenW - 16));

        double lh = r.lineHeight(size, UiFontWeight.REGULAR);
        double w = wrappedWidth + PAD * 2;
        double h = lines.size() * lh + (lines.size() - 1) * LINE_GAP + PAD * 2;

        double x = Math.max(4, Math.min(mouseX + OFFSET_X, screenW - w - 4));
        double y = mouseY + OFFSET_Y;
        if (y + h > screenH - 4) y = Math.max(4, mouseY - h - 6);
        y += (1 - p) * SLIDE;

        r.pushAlpha(p);
        if (!t.performanceMode) r.shadow(x, y, w, h, RADIUS, 12, 0, 4, t.shadow);
        r.rect(x, y, w, h, RADIUS, t.surface);
        r.outline(x, y, w, h, RADIUS, t.borderWidth, t.border);
        for (int i = 0; i < lines.size(); i++) {
            r.text(lines.get(i), x + PAD, y + PAD + i * (lh + LINE_GAP), size, UiFontWeight.REGULAR, t.text);
        }
        r.popAlpha();
        r.flush();
    }

    /** Breaks the text into lines no wider than {@code maxWidth}, at spaces where possible. */
    private void wrap(UiRenderer r, double size, double maxWidth) {
        if (text.equals(wrappedText) && size == wrappedSize && maxWidth == wrappedMax) return;
        wrappedText = text;
        wrappedSize = size;
        wrappedMax = maxWidth;
        lines.clear();
        wrappedWidth = 0;

        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && r.textWidth(candidate, size, UiFontWeight.REGULAR) > maxWidth) {
                    addLine(r, size, line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(candidate);
                }
            }
            addLine(r, size, line.toString());
        }
    }

    private void addLine(UiRenderer r, double size, String line) {
        lines.add(line);
        wrappedWidth = Math.max(wrappedWidth, r.textWidth(line, size, UiFontWeight.REGULAR));
    }

    /** The nearest component, starting at the hovered one and walking up, that has a tooltip. */
    private static Component ownerOf(Component c) {
        while (c != null && c.tooltip == null) c = c.parent;
        return c;
    }
}
