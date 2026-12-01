package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Two or three options side by side, with a highlight that slides to the chosen one. Arrow keys change it too. */
public class Segmented extends Component {
    public static final double HEIGHT = 18;
    private static final double INSET = 2;

    private final String[] labels;
    private final IntSupplier selected;
    private final IntConsumer onSelect;

    private final AnimatedFloat highlight = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);
    private boolean placed;

    public Segmented(String[] labels, IntSupplier selected, IntConsumer onSelect) {
        this.labels = labels;
        this.selected = selected;
        this.onSelect = onSelect;
        this.focusable = true;
        this.height = HEIGHT;
    }

    private double segmentWidth() {
        return (width - INSET * 2) / Math.max(1, labels.length);
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        int i = selected.getAsInt();
        if (!placed) {
            highlight.snap(i);
            placed = true;
        }
        highlight.update(delta, i);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = t.controlRadius;
        double sw = segmentWidth();

        r.rect(x, y, width, height, rad, t.surface);
        r.outline(x, y, width, height, rad, t.borderWidth, t.border);
        r.rect(x + INSET + highlight.get() * sw, y + INSET, sw, height - INSET * 2, rad - 1, t.accent);

        int sel = selected.getAsInt();
        double lh = r.lineHeight(t.descriptionSize + 1, UiFontWeight.MEDIUM);
        for (int i = 0; i < labels.length; i++) {
            double lw = r.textWidth(labels[i], t.descriptionSize + 1, UiFontWeight.MEDIUM);
            double lx = x + INSET + i * sw + (sw - lw) / 2;
            r.text(labels[i], lx, y + (height - lh) / 2, t.descriptionSize + 1, UiFontWeight.MEDIUM, i == sel ? t.text : t.textDim);
        }

        if (focused) drawFocusRing(r, rad);
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        int i = (int) ((mx - x - INSET) / segmentWidth());
        if (i >= 0 && i < labels.length) {
            UiSounds.play(UiSounds.Sound.CLICK);
            onSelect.accept(i);
        }
        return true;
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        int sel = selected.getAsInt();
        if (key == GLFW.GLFW_KEY_LEFT && sel > 0) onSelect.accept(sel - 1);
        else if (key == GLFW.GLFW_KEY_RIGHT && sel < labels.length - 1) onSelect.accept(sel + 1);
        else return false;
        return true;
    }
}
