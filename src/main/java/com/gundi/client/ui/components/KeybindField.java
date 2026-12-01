package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.misc.Keybind;
import com.gundi.client.utils.misc.input.Input;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shows a keybind. Click it and it pulses "Press a key…": the next key (with modifiers) or mouse button other than
 * left/right binds it, Esc cancels, Backspace or Delete unbinds.
 */
public class KeybindField extends Component {
    public static final double HEIGHT = 16, MIN_WIDTH = 46;
    private static final double PAD = 6, PULSE_SPEED = 8;
    private static final String WAITING = "Press a key…", NONE = "None";

    private final Supplier<Keybind> value;
    private final Consumer<Keybind> onSet;
    private boolean capturing;
    private double time;

    public KeybindField(Supplier<Keybind> value, Consumer<Keybind> onSet) {
        this.value = value;
        this.onSet = onSet;
        this.focusable = true;
        this.height = HEIGHT;
        this.width = MIN_WIDTH;
    }

    private String label() {
        if (capturing) return WAITING;
        Keybind k = value.get();
        return k != null && k.isSet() ? k.toString() : NONE;
    }

    /** Width that fits the current label. */
    public double preferredWidth() {
        return Math.max(MIN_WIDTH, UiRenderer.INSTANCE.textWidth(label(), theme().badgeSize, UiFontWeight.MEDIUM) + PAD * 2);
    }

    @Override
    public boolean wantsTextInput() {
        return capturing;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        time += delta;
    }

    @Override
    protected void onFocusChanged(boolean focused) {
        if (!focused) capturing = false;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = 4;

        double a = capturing ? 0.6 + 0.4 * Math.sin(time * PULSE_SPEED) : 1;
        r.pushAlpha(a);
        r.rect(x, y, width, height, rad, capturing ? t.rowEnabled : t.surface);
        r.outline(x, y, width, height, rad, t.borderWidth, capturing ? t.borderFocused : (hovered ? t.textFaint : t.border));
        r.popAlpha();

        String text = label();
        double tw = r.textWidth(text, t.badgeSize, UiFontWeight.MEDIUM);
        double lh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
        boolean set = value.get() != null && value.get().isSet();
        r.text(text, x + (width - tw) / 2, y + (height - lh) / 2, t.badgeSize, UiFontWeight.MEDIUM, capturing || set ? t.text : t.textFaint);

        if (focused && !capturing) drawFocusRing(r, rad);
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (capturing && button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            finish(Keybind.fromButton(button));
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            capturing = !capturing;
            time = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean onKey(int key, int mods, boolean repeat) {
        if (!capturing) {
            if (!repeat && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE)) {
                capturing = true;
                time = 0;
                return true;
            }
            return false;
        }

        if (repeat) return true;

        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> capturing = false;
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE -> finish(Keybind.none());
            // A modifier pressed on its own (Shift, say) shouldn't also count as its own modifier.
            default -> finish(Keybind.fromKeys(key, mods & ~Input.getModifier(key)));
        }
        return true;
    }

    private void finish(Keybind keybind) {
        capturing = false;
        onSet.accept(keybind);
    }
}
