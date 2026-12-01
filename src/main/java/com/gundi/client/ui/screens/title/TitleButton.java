/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

/**
 * A title screen button: a dark card with an icon and a centered label. On hover an accent bar grows on the left,
 * the card brightens and the content nudges right; it squishes when pressed. A primary button is filled with the
 * accent gradient, an accent one has an accent border, a danger one turns red on hover.
 */
class TitleButton extends Component {
    private static final double ICON = 11, PRESSED_SCALE = 0.96, KEY_KICK = -2;

    final String text;
    final IconButton.Icon icon;
    final Runnable action;
    boolean primary, accent, danger;

    /** 0 to 1, set by the screen: slides the button up and fades it in. */
    double intro = 1;

    private final AnimatedFloat scale = AnimatedFloat.spring(SpringConfig.BOUNCY, 1);
    private final Paint paint = new Paint();
    private final Color c1 = new Color(), c2 = new Color();

    TitleButton(String text, IconButton.Icon icon, Runnable action) {
        this.text = text;
        this.icon = icon;
        this.action = action;
        this.focusable = true;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        scale.update(delta, pressed && hovered ? PRESSED_SCALE : 1);
    }

    @Override
    protected void draw(UiRenderer r) {
        if (intro <= 0.01) return;

        Theme t = theme();
        double h = hover.get();
        double rad = t.controlRadius + 1;

        r.pushAlpha(intro * (enabled ? 1 : 0.5));
        r.pushTransform();
        r.translate(0, (1 - intro) * 10);
        r.scale(scale.get(), x + width / 2, y + height / 2);

        // Shadow, then the card.
        r.shadow(x, y, width, height, rad, 10, 0, 3, t.shadow);

        if (primary) {
            lerp(t.accent, t.accent2, h * 0.6, c1);
            r.rect(x, y, width, height, rad, paint.horizontal(c1, t.accent2));
            if (h > 0) r.glow(x, y, width, height, rad, 8 * h, withAlpha(t.accent2, (int) (90 * h), c2));
        } else {
            c1.set(22, 22, 32, 215);
            c2.set(30, 30, 44, 215);
            r.rect(x, y, width, height, rad, paint.vertical(c2, c1));
            if (h > 0) {
                r.pushAlpha(h);
                r.rect(x, y, width, height, rad, danger ? withAlpha(t.danger, 40, c1) : t.rowHover);
                r.popAlpha();
            }
        }

        // Border: accent buttons always, others on hover.
        Color border = primary ? withAlpha(Color.WHITE, 40, c1)
            : accent ? withAlpha(t.accent2, (int) (110 + 100 * h), c1)
            : danger && h > 0 ? withAlpha(t.danger, (int) (60 + 120 * h), c1)
            : t.border;
        r.outline(x, y, width, height, rad, t.borderWidth, border);

        // Accent bar on the left, growing with hover.
        if (!primary && h > 0) {
            double bh = (height - 10) * h;
            r.rect(x + 3, y + (height - bh) / 2, 2, bh, 1, danger ? t.danger : t.accent2);
        }

        // Icon and label, centered together and nudged right on hover.
        double size = t.bodySize + 0.5;
        double tw = r.textWidth(text, size, UiFontWeight.MEDIUM), th = r.lineHeight(size, UiFontWeight.MEDIUM);
        double total = ICON + 6 + tw;
        double cx = x + (width - total) / 2 + h * 2;
        Color fg = primary ? Color.WHITE : (danger && h > 0 ? lerp(t.text, t.danger, h * 0.6, c2) : (h > 0 ? t.text : t.textDim));
        icon.draw(r, cx, y + (height - ICON) / 2, ICON, primary ? Color.WHITE : (accent ? t.accent2 : fg));
        r.text(text, cx + ICON + 6, y + (height - th) / 2, size, UiFontWeight.MEDIUM, primary || h > 0 ? (danger ? fg : t.text) : t.textDim);

        if (focused) drawFocusRing(r, rad);

        r.popTransform();
        r.popAlpha();
    }

    private static Color withAlpha(Color c, int a, Color out) {
        return out.set(c.r, c.g, c.b, Math.max(0, Math.min(255, a)));
    }

    private static Color lerp(Color a, Color b, double t, Color out) {
        return out.set(
            (int) Math.round(a.r + (b.r - a.r) * t),
            (int) Math.round(a.g + (b.g - a.g) * t),
            (int) Math.round(a.b + (b.b - a.b) * t),
            (int) Math.round(a.a + (b.a - a.a) * t)
        );
    }

    @Override
    public Component hitTest(double mx, double my) {
        // Not clickable until it has mostly slid in.
        return intro > 0.5 ? super.hitTest(mx, my) : null;
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        if (contains(mx, my)) activate();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_KP_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        scale.kick(KEY_KICK);
        activate();
        return true;
    }

    private void activate() {
        if (!enabled || action == null) return;
        UiSounds.play(UiSounds.Sound.CLICK);
        action.run();
    }
}
