package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedColor;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A small on/off switch. The knob slides with a bouncy spring and the track fades to the accent color. */
public class Toggle extends Component {
    public static final double WIDTH = 24, HEIGHT = 13;
    private static final double KNOB_INSET = 2;

    private final BooleanSupplier value;
    private final Consumer<Boolean> onChange;

    private final AnimatedFloat knob;
    private final AnimatedColor track;

    public Toggle(BooleanSupplier value, Consumer<Boolean> onChange) {
        this.value = value;
        this.onChange = onChange;
        this.focusable = true;
        this.width = WIDTH;
        this.height = HEIGHT;

        boolean on = value.getAsBoolean();
        knob = AnimatedFloat.spring(SpringConfig.BOUNCY, on ? 1 : 0);
        track = new AnimatedColor(on ? theme().accent : theme().surface, theme().fadeTime, Easing.OUT_CUBIC);
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        boolean on = value.getAsBoolean();
        knob.update(delta, on ? 1 : 0);
        track.update(delta, on ? theme().accent : theme().surface);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = height / 2;

        r.rect(x, y, width, height, rad, track.get());
        r.outline(x, y, width, height, rad, t.borderWidth, t.border);

        double d = height - KNOB_INSET * 2;
        double travel = width - KNOB_INSET * 2 - d;
        // The knob may overshoot a little (bouncy spring); keep it inside the track.
        double k = Math.max(-0.08, Math.min(1.08, knob.get()));
        double kx = x + KNOB_INSET + travel * k;

        r.circle(kx + d / 2, y + height / 2, d / 2 + (hovered ? 0.4 : 0), t.text);
        if (focused) drawFocusRing(r, rad);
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
        if (contains(mx, my)) flip();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        flip();
        return true;
    }

    private void flip() {
        UiSounds.toggle(!value.getAsBoolean());
        onChange.accept(!value.getAsBoolean());
    }
}
