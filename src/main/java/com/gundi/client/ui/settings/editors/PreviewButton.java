package com.gundi.client.ui.settings.editors;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

/**
 * A setting's value at a glance, as a full-width button that opens its editor: a few item icons and/or text, a faint
 * count on the right, and a chevron.
 */
public class PreviewButton extends Component {
    public static final double HEIGHT = 18;
    private static final double ICON = 13, ICON_GAP = 2, PAD = 5, CHEVRON = 8;

    private final Supplier<List<ItemStack>> icons;
    private final Supplier<String> text, count;
    private final Runnable click;

    /** {@code icons} and {@code count} may be null. */
    public PreviewButton(Supplier<List<ItemStack>> icons, Supplier<String> text, Supplier<String> count, Runnable click) {
        this.icons = icons;
        this.text = text;
        this.count = count;
        this.click = click;
        this.height = HEIGHT;
        this.focusable = true;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        r.rect(x, y, width, height, t.controlRadius, t.surface);
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, t.controlRadius, t.rowHover);
            r.popAlpha();
        }

        double right = x + width - PAD - CHEVRON;
        UiIcons.chevron(r, right, y + (height - CHEVRON) / 2, CHEVRON, 0, t.textFaint);
        right -= 4;

        if (count != null) {
            String c = count.get();
            if (c != null && !c.isEmpty()) {
                double cw = r.textWidth(c, t.badgeSize, UiFontWeight.MEDIUM);
                double ch = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
                r.text(c, right - cw, y + (height - ch) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.textFaint);
                right -= cw + 6;
            }
        }

        double tx = x + PAD;
        r.pushClip(tx, y, Math.max(0, right - tx), height, 0);
        if (icons != null) {
            for (ItemStack stack : icons.get()) {
                r.item(stack, tx, y + (height - ICON) / 2, ICON);
                tx += ICON + ICON_GAP;
            }
            if (tx > x + PAD) tx += 2;
        }
        String s = text.get();
        double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
        r.text(s, tx, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, t.textDim);
        r.popClip();

        if (focused) drawFocusRing(r, t.controlRadius);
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
        click.run();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        UiSounds.play(UiSounds.Sound.CLICK);
        click.run();
        return true;
    }
}
