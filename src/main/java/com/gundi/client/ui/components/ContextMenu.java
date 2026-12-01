package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

/**
 * A small menu that opens at the mouse, as a layer above everything. Items either run an action and close the menu,
 * or toggle something and stay open (showing their current value on the right).
 */
public class ContextMenu extends Layer {
    private static final double WIDTH = 190, ITEM_H = 20, SEPARATOR_H = 7, PAD = 4, SCREEN_MARGIN = 6, DELETE_ICON = 9;

    private final MenuPanel panel = add(new MenuPanel());
    private final double atX, atY;

    public ContextMenu(double x, double y) {
        this.atX = x;
        this.atY = y;
        this.originX = x;
        this.originY = y;
        this.modal = false;
        this.closeOnOutsideClick = true;
    }

    /** An item that runs {@code action} and closes the menu. */
    public ContextMenu action(String label, Runnable action) {
        panel.add(new Item(label, null, action, true, null));
        return this;
    }

    /** An item that runs {@code action} and closes, with a small × that runs {@code onDelete}. */
    public ContextMenu deletable(String label, Runnable action, Runnable onDelete) {
        panel.add(new Item(label, null, action, true, onDelete));
        return this;
    }

    /** An item that changes a setting and stays open; {@code value} is shown on the right. */
    public ContextMenu toggle(String label, Supplier<String> value, Runnable action) {
        panel.add(new Item(label, value, action, false, null));
        return this;
    }

    public ContextMenu separator() {
        panel.add(new Separator());
        return this;
    }

    @Override
    public void layout() {
        double h = PAD * 2;
        for (Component c : panel.children()) h += c.height;

        UiScreen screen = screen();
        double sw = screen != null ? screen.uiWidth() : WIDTH, sh = screen != null ? screen.uiHeight() : h;

        double x = Math.min(atX, sw - WIDTH - SCREEN_MARGIN);
        double y = Math.min(atY, sh - h - SCREEN_MARGIN);
        panel.bounds(Math.max(SCREEN_MARGIN, x), Math.max(SCREEN_MARGIN, y), WIDTH, h);

        double cy = panel.y + PAD;
        for (Component c : panel.children()) {
            c.bounds(panel.x + PAD, cy, WIDTH - PAD * 2, c.height);
            cy += c.height;
        }

        super.layout();
    }

    private static class MenuPanel extends Panel {
        MenuPanel() {
            radius = 8;
        }
    }

    private class Item extends Component {
        final String label;
        final Supplier<String> value;
        final Runnable action;
        final boolean closes;
        final Runnable onDelete;

        Item(String label, Supplier<String> value, Runnable action, boolean closes, Runnable onDelete) {
            this.label = label;
            this.value = value;
            this.action = action;
            this.closes = closes;
            this.onDelete = onDelete;
            this.height = ITEM_H;
            this.focusable = true;
        }

        private boolean overDelete(double mx) {
            return onDelete != null && mx > x + width - DELETE_ICON - 10;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();

            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, t.rowRadius, t.rowHover);
                r.popAlpha();
            }
            if (focused) drawFocusRing(r, t.rowRadius);

            double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
            r.text(label, x + 8, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, hovered ? t.text : t.textDim);

            if (value != null) {
                String v = value.get();
                double vw = r.textWidth(v, t.bodySize, UiFontWeight.MEDIUM);
                r.text(v, x + width - 8 - vw, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, t.accent2);
            }

            if (onDelete != null) {
                UiIcons.close(r, x + width - DELETE_ICON - 6, y + (height - DELETE_ICON) / 2, DELETE_ICON, hovered ? t.textDim : t.textFaint);
            }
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
            if (overDelete(mx)) {
                onDelete.run();
                close();
                return;
            }
            run();
        }

        @Override
        public boolean onKey(int key, int modifiers, boolean repeat) {
            if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
            run();
            return true;
        }

        private void run() {
            UiSounds.play(UiSounds.Sound.CLICK);
            action.run();
            if (closes) close();
        }
    }

    private static class Separator extends Component {
        Separator() {
            height = SEPARATOR_H;
        }

        @Override
        protected void draw(UiRenderer r) {
            r.rect(x + 6, y + height / 2, width - 12, 1, 0, theme().border);
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }
}
