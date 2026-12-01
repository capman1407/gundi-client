package com.gundi.client.ui.settings;

import com.gundi.client.settings.Setting;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * One setting in the popout: its name, plus its control either on the right (toggles, swatches, keybinds) or on a
 * line below (sliders, pills, dropdowns, text). Hovering shows the description; right-clicking the name resets it.
 * Hidden automatically when the setting says it isn't visible (it depends on other settings).
 */
public class SettingRow extends Component {
    public enum Layout { INLINE, STACKED }

    private static final double INLINE_H = 20, LABEL_H = 13, STACK_GAP = 3, BOTTOM = 5, SIDE = 4;

    public final Setting<?> setting;
    private final Layout layout;
    private final List<Component> controls = new ArrayList<>();
    /** Optional text drawn at the right end of the label line (a slider's value, say). */
    Supplier<String> valueText;
    /** Optional component that replaces {@link #valueText} on the label line (the number editor). */
    Component valueEditor;

    public SettingRow(Setting<?> setting, Layout layout, Component... controls) {
        this.setting = setting;
        this.layout = layout;
        this.tooltip = setting.description;
        for (Component c : controls) this.controls.add(add(c));
        height = preferredHeight();
    }

    private double preferredHeight() {
        if (layout == Layout.INLINE) return INLINE_H;
        double h = 0;
        for (Component c : controls) h = Math.max(h, c.height);
        return LABEL_H + STACK_GAP + h + BOTTOM;
    }

    @Override
    public void layout() {
        visible = setting.isVisible();
        height = preferredHeight();

        if (layout == Layout.INLINE) {
            // Controls sit at the right end, right to left.
            double cx = x + width - SIDE;
            for (int i = controls.size() - 1; i >= 0; i--) {
                Component c = controls.get(i);
                cx -= c.width;
                c.x = cx;
                c.y = y + (height - c.height) / 2;
                cx -= 4;
            }
        } else {
            // Controls share the line below the label equally.
            double gap = 4, cw = (width - SIDE * 2 - gap * (controls.size() - 1)) / Math.max(1, controls.size());
            double cy = y + LABEL_H + STACK_GAP;
            for (int i = 0; i < controls.size(); i++) controls.get(i).bounds(x + SIDE + i * (cw + gap), cy, cw, controls.get(i).height);
        }

        if (valueEditor != null) {
            valueEditor.width = Math.min(valueEditor.width, width / 2);
            valueEditor.x = x + width - SIDE - valueEditor.width;
            valueEditor.y = y;
        }

        super.layout();
    }

    private final Tween flash = new Tween(0);

    /** Briefly lights the row up, so you can spot it after jumping to it from search. */
    public void flash() {
        flash.snap(1);
        flash.start(0, theme().flashTime, Easing.IN_OUT_SINE);
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        flash.update(delta);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();

        double f = flash.get();
        if (f > 0) {
            r.pushAlpha(f);
            r.rect(x, y, width, height, t.controlRadius, t.rowEnabled);
            r.outline(x, y, width, height, t.controlRadius, t.focusRingWidth, t.accent2);
            r.popAlpha();
        }

        double size = t.descriptionSize + 1.5;
        double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
        double ly = layout == Layout.INLINE ? y + (height - lh) / 2 : y + (LABEL_H - lh) / 2 + 1;

        r.text(setting.title, x + SIDE, ly, size, UiFontWeight.MEDIUM, hovered ? t.text : t.textDim);

        if (valueText != null && (valueEditor == null || !valueEditor.visible)) {
            String v = valueText.get();
            double vw = r.textWidth(v, size, UiFontWeight.MEDIUM);
            r.text(v, x + width - SIDE - vw, ly, size, UiFontWeight.MEDIUM, t.accent2);
        }
    }

    @Override
    protected boolean blocksMouse() {
        return true;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        // Right-click the row (not a control) to reset this one setting.
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            setting.reset();
            return true;
        }

        // Double-click (or Ctrl+click) the value on the label line to type an exact number.
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && onValueEdit != null && my < y + LABEL_H && mx > x + width / 2) {
            long now = System.currentTimeMillis();
            boolean doubleClick = now - lastValueClick < DOUBLE_CLICK_MS;
            lastValueClick = now;
            if (doubleClick || ctrlHeld()) {
                onValueEdit.run();
                return true;
            }
        }
        return false;
    }

    /** Opens the exact-value editor; set by the factory for number settings. */
    Runnable onValueEdit;
    private long lastValueClick;
    private static final long DOUBLE_CLICK_MS = 300;

    private static boolean ctrlHeld() {
        long h = com.gundi.client.GundiClient.mc.getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }
}
