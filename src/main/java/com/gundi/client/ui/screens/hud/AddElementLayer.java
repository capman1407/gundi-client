package com.gundi.client.ui.screens.hud;

import com.gundi.client.systems.hud.Hud;
import com.gundi.client.systems.hud.HudElementInfo;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.features.search.FuzzyMatch;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * A searchable glass list of every HUD element type (and their presets) that opens where you right-clicked.
 * Pick one with a click or ↑/↓ and Enter to add it there.
 */
class AddElementLayer extends Layer {
    private static final double WIDTH = 250, FIELD_H = 30, ROW_H = 30, PAD = 6, MAX_LIST = 300, MARGIN = 8, ICON = 12;
    private static final String PRESET_SEPARATOR = " · ";

    /** Called with the picked element type and preset (null for the plain element). */
    interface OnPick {
        void pick(HudElementInfo<?> info, HudElementInfo<?>.Preset preset);
    }

    private final OnPick onPick;
    private final double atX, atY;
    private final List<Option> options = new ArrayList<>();
    private final Panel panel = add(new Panel());
    private final Field field = panel.add(new Field());
    private final ScrollView list = panel.add(new ScrollView());
    private int selected;
    private int[] positions = new int[32];

    private record Option(HudElementInfo<?> info, HudElementInfo<?>.Preset preset, String name, String description) {}

    AddElementLayer(double x, double y, OnPick onPick) {
        this.atX = x;
        this.atY = y;
        this.onPick = onPick;
        this.originX = x;
        this.originY = y;
        this.closeOnOutsideClick = true;

        for (HudElementInfo<?> info : Hud.get().infos.values()) {
            String description = info.description == null ? "" : info.description;
            options.add(new Option(info, null, info.title, description));
            for (HudElementInfo<?>.Preset p : info.presets) {
                options.add(new Option(info, p, info.title + PRESET_SEPARATOR + p.title, description));
            }
        }

        field.placeholder = "Find an element…";
        field.onChange = s -> refresh();
        list.spacing = 0;
        list.padding = 2;
        refresh();
    }

    @Override
    public void close() {
        if (isClosing()) return;
        super.close();
        UiScreen screen = screen();
        if (screen != null && screen.focused() == field) screen.focus(null);
    }

    private void refresh() {
        list.clear();
        selected = 0;
        String q = FuzzyMatch.normalize(field.getText());
        if (positions.length < q.length()) positions = new int[q.length()];

        // Best matches first; with nothing typed, the plain order.
        List<Option> matches = new ArrayList<>();
        List<Integer> scores = new ArrayList<>();
        for (Option o : options) {
            int score = FuzzyMatch.score(o.name, q, positions);
            if (!FuzzyMatch.matched(score)) continue;
            int at = matches.size();
            while (!q.isEmpty() && at > 0 && scores.get(at - 1) < score) at--;
            matches.add(at, o);
            scores.add(at, score);
        }

        for (Option o : matches) list.add(new Row(list.children().size(), o));
        list.scrollTo(0, false);
    }

    private void pick(int index) {
        if (index < 0 || index >= list.children().size()) return;
        Option o = ((Row) list.children().get(index)).option;
        close();
        onPick.pick(o.info, o.preset);
    }

    private void select(int index) {
        int n = list.children().size();
        if (n == 0) return;
        selected = Math.floorMod(index, n);
        list.scrollToShow(list.children().get(selected), 0);
    }

    @Override
    public void layout() {
        UiScreen screen = screen();
        double sw = screen != null ? screen.uiWidth() : WIDTH, sh = screen != null ? screen.uiHeight() : 400;

        double listH = Math.min(MAX_LIST, Math.max(ROW_H, list.children().size() * ROW_H + list.padding * 2));
        double h = FIELD_H + listH + PAD;
        double px = Math.max(MARGIN, Math.min(atX, sw - WIDTH - MARGIN));
        double py = Math.max(MARGIN, Math.min(atY, sh - h - MARGIN));

        panel.bounds(px, py, WIDTH, h);
        field.bounds(px + PAD, py + PAD, WIDTH - PAD * 2, TextField.HEIGHT);
        list.bounds(px + PAD / 2, py + FIELD_H, WIDTH - PAD, listH);
        list.fadeColor = theme().panel;

        UiScreen s = screen();
        if (s != null && !isClosing() && s.focused() == null) field.requestFocus();

        super.layout();
    }

    @Override
    protected void drawOver(UiRenderer r) {
        if (!list.children().isEmpty()) return;
        Theme t = theme();
        String text = "Nothing matches";
        double tw = r.textWidth(text, t.bodySize, UiFontWeight.REGULAR);
        r.text(text, panel.x + (WIDTH - tw) / 2, list.y + (ROW_H - r.lineHeight(t.bodySize, UiFontWeight.REGULAR)) / 2, t.bodySize, UiFontWeight.REGULAR, t.textFaint);
    }

    private class Field extends TextField {
        Field() {
            super("");
        }

        @Override
        public boolean onKey(int key, int mods, boolean repeat) {
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE -> {
                    AddElementLayer.this.close();
                    return true;
                }
                case GLFW.GLFW_KEY_UP -> {
                    select(selected - 1);
                    return true;
                }
                case GLFW.GLFW_KEY_DOWN -> {
                    select(selected + 1);
                    return true;
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (!repeat) pick(selected);
                    return true;
                }
            }
            return super.onKey(key, mods, repeat);
        }
    }

    private class Row extends Component {
        final int index;
        final Option option;

        Row(int index, Option option) {
            this.index = index;
            this.option = option;
            this.height = ROW_H;
            this.tooltip = option.description;
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            if (hovered) selected = index;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            boolean sel = index == selected;
            if (sel) r.rect(x + 2, y + 1, width - 4, height - 2, t.rowRadius, t.rowEnabled);

            Color c = sel ? t.accent2 : t.textFaint;
            if (option.preset == null) UiIcons.plus(r, x + 8, y + (height - ICON) / 2, ICON, c);
            else UiIcons.star(r, x + 8, y + (height - ICON) / 2, ICON, c);

            double tx = x + 8 + ICON + 8;
            double nh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM), dh = r.lineHeight(t.badgeSize, UiFontWeight.REGULAR);
            double top = y + (height - nh - dh) / 2;
            r.text(option.name, tx, top, t.bodySize, UiFontWeight.MEDIUM, sel ? t.text : t.textDim);

            r.pushClip(tx, y, Math.max(0, x + width - 6 - tx), height, 0);
            r.text(option.description, tx, top + nh, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
            r.popClip();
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
            if (contains(mx, my)) pick(index);
        }
    }
}
