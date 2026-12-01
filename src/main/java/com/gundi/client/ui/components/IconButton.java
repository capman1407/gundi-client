package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

/** A small round button showing one icon. The icon brightens and a soft circle fades in on hover. */
public class IconButton extends Component {
    /** Draws the icon into a size × size box. */
    @FunctionalInterface
    public interface Icon {
        void draw(UiRenderer r, double x, double y, double size, Color color);
    }

    private static final double ICON_INSET = 3;

    private final Icon icon;
    private final Runnable action;

    public IconButton(Icon icon, double size, Runnable action) {
        this.icon = icon;
        this.action = action;
        this.focusable = true;
        this.width = size;
        this.height = size;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.circle(x + width / 2, y + height / 2, width / 2, t.rowHover);
            r.popAlpha();
        }
        icon.draw(r, x + ICON_INSET, y + ICON_INSET, width - ICON_INSET * 2, hovered ? t.text : t.textDim);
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
        if (!contains(mx, my) || action == null) return;
        UiSounds.play(UiSounds.Sound.CLICK);
        action.run();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        if (action == null) return true;
        UiSounds.play(UiSounds.Sound.CLICK);
        action.run();
        return true;
    }
}
