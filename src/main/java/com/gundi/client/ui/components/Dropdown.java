package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A button showing the current choice. Clicking it opens a list just below (or above, if there's no room) that
 * scales in from the button; it scrolls when long. Up/Down change the choice without opening it.
 */
public class Dropdown extends Component {
    public static final double HEIGHT = 18;
    private static final double OPTION_H = 18, MAX_LIST_H = 170, GAP = 3, CHEVRON = 9;

    private final Supplier<String[]> options;
    private final IntSupplier selected;
    private final IntConsumer onSelect;
    private Layer open;

    public Dropdown(Supplier<String[]> options, IntSupplier selected, IntConsumer onSelect) {
        this.options = options;
        this.selected = selected;
        this.onSelect = onSelect;
        this.focusable = true;
        this.height = HEIGHT;
    }

    private String current() {
        String[] o = options.get();
        int i = selected.getAsInt();
        return i >= 0 && i < o.length ? o[i] : "";
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = t.controlRadius;
        boolean isOpen = open != null && !open.isClosing();

        r.rect(x, y, width, height, rad, t.surface);
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, rad, t.rowHover);
            r.popAlpha();
        }
        r.outline(x, y, width, height, rad, t.borderWidth, isOpen ? t.borderFocused : t.border);

        double size = t.descriptionSize + 1;
        double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
        r.text(current(), x + 7, y + (height - lh) / 2, size, UiFontWeight.MEDIUM, t.text);
        UiIcons.chevron(r, x + width - CHEVRON - 5, y + (height - CHEVRON) / 2, CHEVRON, isOpen ? -90 : 90, t.textDim);

        if (focused) drawFocusRing(r, rad);
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        openList();
        return true;
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        int sel = selected.getAsInt(), count = options.get().length;
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_SPACE -> openList();
            case GLFW.GLFW_KEY_UP -> { if (sel > 0) onSelect.accept(sel - 1); }
            case GLFW.GLFW_KEY_DOWN -> { if (sel < count - 1) onSelect.accept(sel + 1); }
            default -> { return false; }
        }
        return true;
    }

    private void openList() {
        UiScreen screen = screen();
        if (screen == null || (open != null && !open.isClosing())) return;

        String[] o = options.get();
        double listH = Math.min(MAX_LIST_H, o.length * OPTION_H + 4);
        boolean below = y + height + GAP + listH < screen.uiHeight() - 4;
        double ly = below ? y + height + GAP : y - GAP - listH;

        Layer layer = new Layer();
        layer.originX = x + width / 2;
        layer.originY = below ? y + height : y;
        layer.onClosed = () -> open = null;

        ListPanel panel = layer.add(new ListPanel(o, layer));
        panel.bounds(x, ly, width, listH);
        open = screen.openLayer(layer);
    }

    private class ListPanel extends Panel {
        private final ScrollView list = add(new ScrollView());

        ListPanel(String[] o, Layer layer) {
            radius = theme().controlRadius + 1;
            list.padding = 2;
            list.spacing = 0;
            list.radius = radius;

            for (int i = 0; i < o.length; i++) list.add(new Option(o[i], i, layer));
        }

        private boolean scrolled;

        @Override
        public void layout() {
            list.bounds(x, y, width, height);
            super.layout();

            // Start scrolled so the current choice is visible (needs the list's size, so on the first layout).
            if (!scrolled) {
                scrolled = true;
                list.scrollTo(selected.getAsInt() * OPTION_H - OPTION_H * 2, false);
            }
        }
    }

    private class Option extends Component {
        private final String label;
        private final int index;
        private final Layer layer;

        Option(String label, int index, Layer layer) {
            this.label = label;
            this.index = index;
            this.layer = layer;
            this.height = OPTION_H;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            boolean sel = index == selected.getAsInt();

            if (sel) r.rect(x, y, width, height, t.controlRadius, t.rowEnabled);
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, t.controlRadius, t.rowHover);
                r.popAlpha();
            }

            double size = t.descriptionSize + 1;
            double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
            r.text(label, x + 6, y + (height - lh) / 2, size, UiFontWeight.MEDIUM, sel || hovered ? t.text : t.textDim);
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
            onSelect.accept(index);
            layer.close();
        }
    }
}
