package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/**
 * A number slider. Drag or click the track; the handle springs to the value and a bubble with the value scales in
 * above it while dragging. Arrow keys step it; so does the mouse wheel once the slider is focused (clicked), so
 * scrolling the panel past a slider never changes it by accident.
 */
public class Slider extends Component {
    public static final double HEIGHT = 14;
    private static final double TRACK_H = 4, HANDLE_R = 5, BUBBLE_H = 14, BUBBLE_GAP = 4, BUBBLE_PAD = 5;

    private final double sliderMin, sliderMax, min, max;
    private final int decimals;
    private final DoubleSupplier value;
    private final DoubleConsumer onChange;
    /** Runs when a drag ends; for settings that only apply on release. May be null. */
    public Runnable onRelease;

    private final AnimatedFloat handle;
    private final AnimatedFloat bubble;
    private boolean dragging;

    private final Paint fill = new Paint();

    public Slider(double min, double max, double sliderMin, double sliderMax, int decimals, DoubleSupplier value, DoubleConsumer onChange) {
        this.min = min;
        this.max = max;
        this.sliderMin = sliderMin;
        this.sliderMax = Math.max(sliderMax, sliderMin + 1e-9);
        this.decimals = decimals;
        this.value = value;
        this.onChange = onChange;
        this.focusable = true;
        this.height = HEIGHT;

        handle = AnimatedFloat.spring(SpringConfig.BOUNCY, fraction(value.getAsDouble()));
        bubble = AnimatedFloat.tween(theme().fadeTime, Easing.OUT_BACK, 0);
    }

    private double fraction(double v) {
        return Math.max(0, Math.min(1, (v - sliderMin) / (sliderMax - sliderMin)));
    }

    public String format(double v) {
        return decimals <= 0 ? String.valueOf((long) Math.round(v)) : String.format("%." + decimals + "f", v);
    }

    private double step() {
        return decimals <= 0 ? 1 : Math.pow(10, -decimals);
    }

    /** Sets a value, rounded to the slider's precision and kept within its hard limits. */
    public void setValue(double v) {
        double scale = Math.pow(10, Math.max(0, decimals));
        v = Math.round(v * scale) / scale;
        v = Math.max(min, Math.min(max, v));
        if (v != value.getAsDouble()) {
            UiSounds.play(UiSounds.Sound.SLIDER_TICK);
            onChange.accept(v);
        }
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        handle.update(delta, fraction(value.getAsDouble()));
        bubble.update(delta, dragging ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double ty = y + (height - TRACK_H) / 2;
        double hx = x + HANDLE_R + (width - HANDLE_R * 2) * Math.max(0, Math.min(1, handle.get()));

        r.rect(x, ty, width, TRACK_H, TRACK_H / 2, t.surface);
        if (hx > x) r.rect(x, ty, hx - x, TRACK_H, TRACK_H / 2, fill.horizontal(t.accent, t.accent2));

        double hr = HANDLE_R + (hovered || dragging ? 0.6 : 0);
        r.circle(hx, y + height / 2, hr, t.text);
        if (focused) r.ring(hx, y + height / 2, hr + 2, t.focusRingWidth, t.borderFocused);

        drawBubble(r, hx);
    }

    private void drawBubble(UiRenderer r, double hx) {
        double b = bubble.get();
        if (b <= 0.01) return;

        Theme t = theme();
        String text = format(value.getAsDouble());
        double size = t.badgeSize;
        double w = r.textWidth(text, size, UiFontWeight.MEDIUM) + BUBBLE_PAD * 2;
        double bx = hx - w / 2, by = y + height / 2 - HANDLE_R - BUBBLE_GAP - BUBBLE_H;

        r.pushTransform();
        r.scale(Math.max(0, b), hx, by + BUBBLE_H);
        r.pushAlpha(Math.min(1, b));
        r.rect(bx, by, w, BUBBLE_H, BUBBLE_H / 2, t.accent);
        double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
        r.text(text, bx + BUBBLE_PAD, by + (BUBBLE_H - lh) / 2, size, UiFontWeight.MEDIUM, t.text);
        r.popAlpha();
        r.popTransform();
    }

    private void setFromMouse(double mx) {
        double f = (mx - x - HANDLE_R) / Math.max(1, width - HANDLE_R * 2);
        f = Math.max(0, Math.min(1, f));
        setValue(sliderMin + f * (sliderMax - sliderMin));
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        dragging = true;
        setFromMouse(mx);
        return true;
    }

    @Override
    public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
        if (dragging) setFromMouse(mx);
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        dragging = false;
        if (onRelease != null) onRelease.run();
    }

    @Override
    public boolean onScroll(double mx, double my, double amount) {
        if (!focused) return false;
        setValue(value.getAsDouble() + Math.signum(amount) * step());
        if (onRelease != null) onRelease.run();
        return true;
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        double s = step() * ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1);
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_DOWN) setValue(value.getAsDouble() - s);
        else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_UP) setValue(value.getAsDouble() + s);
        else return false;
        if (onRelease != null) onRelease.run();
        return true;
    }
}
