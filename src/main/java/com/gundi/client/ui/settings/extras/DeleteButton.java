package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

/**
 * A trash icon that needs two clicks: the first turns it into a red "Sure?" for a few seconds, the second deletes.
 * Its width grows while it asks, so the row lays it out every frame.
 */
public class DeleteButton extends Component {
    private static final double ARMED_TIME = 3, ICON_INSET = 3, PILL_PAD = 6;
    private static final String SURE = "Sure?";

    private final double size;
    private final Runnable action;
    private final AnimatedFloat armedAnim = AnimatedFloat.tween(0.15, Easing.OUT_CUBIC, 0);
    private double armedFor;

    public DeleteButton(double size, Runnable action) {
        this.size = size;
        this.action = action;
        this.width = size;
        this.height = size;
        this.focusable = true;
        this.tooltip = "Delete (click twice)";
    }

    private boolean armed() {
        return armedFor > 0;
    }

    /** The width it wants right now: the icon, or the "Sure?" pill while asking. */
    public double preferredWidth() {
        double pill = UiRenderer.INSTANCE.textWidth(SURE, theme().badgeSize, UiFontWeight.SEMIBOLD) + PILL_PAD * 2;
        return size + (pill - size) * armedAnim.get();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        if (armedFor > 0) armedFor -= delta;
        armedAnim.update(delta, armed() ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double a = armedAnim.get();

        if (a > 0.01) {
            r.pushAlpha(a);
            r.rect(x, y, width, height, height / 2, t.danger);
            double lh = r.lineHeight(t.badgeSize, UiFontWeight.SEMIBOLD);
            double tw = r.textWidth(SURE, t.badgeSize, UiFontWeight.SEMIBOLD);
            r.text(SURE, x + (width - tw) / 2, y + (height - lh) / 2, t.badgeSize, UiFontWeight.SEMIBOLD, t.text);
            r.popAlpha();
        }

        if (a < 0.99) {
            r.pushAlpha(1 - a);
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.circle(x + size / 2, y + height / 2, size / 2, t.rowHover);
                r.popAlpha();
            }
            UiIcons.trash(r, x + ICON_INSET, y + ICON_INSET, size - ICON_INSET * 2, hovered ? t.danger : t.textDim);
            r.popAlpha();
        }

        if (focused) drawFocusRing(r, height / 2);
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
        if (contains(mx, my)) click();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        click();
        return true;
    }

    private void click() {
        UiSounds.play(UiSounds.Sound.CLICK);
        if (armed()) {
            armedFor = 0;
            action.run();
        } else {
            armedFor = ARMED_TIME;
        }
    }
}
