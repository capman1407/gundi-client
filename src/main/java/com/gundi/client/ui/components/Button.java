package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedColor;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

/**
 * A rounded button that squishes when pressed and springs back. Click it, or focus it with Tab and press Enter or
 * Space. A primary button is filled with the accent color.
 */
public class Button extends Component {
    private static final double PRESSED_SCALE = 0.94, HOVER_SCALE = 1.03, KEY_KICK = -2.5;

    public String text;
    public Runnable action;
    public boolean primary;

    private final AnimatedFloat scale;
    private final AnimatedColor fill;

    public Button(String text, SpringConfig spring, Runnable action) {
        this.text = text;
        this.action = action;
        this.focusable = true;
        this.height = theme().rowHeight;

        scale = AnimatedFloat.spring(spring, 1);
        fill = new AnimatedColor(theme().surface, theme().hoverTime, Easing.OUT_CUBIC);
    }

    public Button(String text, Runnable action) {
        this(text, SpringConfig.BOUNCY, action);
    }

    /** Width that fits the text with padding. */
    public double preferredWidth() {
        Theme t = theme();
        return UiRenderer.INSTANCE.textWidth(text, t.bodySize, UiFontWeight.MEDIUM) + t.padding * 3;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        Theme t = theme();

        scale.update(delta, pressed && hovered ? PRESSED_SCALE : (hovered ? HOVER_SCALE : 1));
        fill.update(delta, primary ? (hovered ? t.accent2 : t.accent) : t.surface);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = t.controlRadius;

        r.pushTransform();
        r.scale(scale.get(), x + width / 2, y + height / 2);

        r.rect(x, y, width, height, rad, fill.get());
        if (!primary && hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, rad, t.rowHover);
            r.popAlpha();
        }
        r.outline(x, y, width, height, rad, t.borderWidth, t.border);

        double tw = r.textWidth(text, t.bodySize, UiFontWeight.MEDIUM);
        double th = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
        r.text(text, x + (width - tw) / 2, y + (height - th) / 2, t.bodySize, UiFontWeight.MEDIUM, enabled ? t.text : t.textFaint);

        if (focused) drawFocusRing(r, rad);

        r.popTransform();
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
        // Only counts if released over the button, so you can cancel a click by dragging off it.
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
