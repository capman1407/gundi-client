package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

/** An icon button that's on or off: bright accent when on, faint when off. For "shown/hidden" and the like. */
public class ToggleIcon extends Component {
    private static final double ICON_INSET = 3;

    private final IconButton.Icon icon;
    private final BooleanSupplier on;
    private final Runnable flip;
    private final String tipOn, tipOff;

    public ToggleIcon(IconButton.Icon icon, double size, BooleanSupplier on, Runnable flip, String tipOn, String tipOff) {
        this.icon = icon;
        this.on = on;
        this.flip = flip;
        this.tipOn = tipOn;
        this.tipOff = tipOff;
        this.width = size;
        this.height = size;
        this.focusable = true;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        tooltip = on.getAsBoolean() ? tipOn : tipOff;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.circle(x + width / 2, y + height / 2, width / 2, t.rowHover);
            r.popAlpha();
        }
        boolean isOn = on.getAsBoolean();
        icon.draw(r, x + ICON_INSET, y + ICON_INSET, width - ICON_INSET * 2, isOn ? t.accent2 : (hovered ? t.textDim : t.textFaint));
        if (focused) drawFocusRing(r, width / 2);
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
        if (!contains(mx, my)) return;
        UiSounds.play(UiSounds.Sound.CLICK);
        flip.run();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        UiSounds.play(UiSounds.Sound.CLICK);
        flip.run();
        return true;
    }
}
