package com.gundi.client.ui.features.search;

import com.gundi.client.settings.Setting;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.KeybindText;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import com.mojang.brigadier.suggestion.Suggestion;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static com.gundi.client.GundiClient.mc;

/**
 * The Spotlight-style search bar (Ctrl+F). It fuzzy-finds modules and settings: ↑/↓ pick a result, Enter toggles a
 * module (or opens a setting), Shift+Enter opens the settings popout, Tab shows the module in its window.
 * Text starting with the command prefix runs a Gundi command instead, with completions on Tab.
 * With nothing typed, it lists recent searches.
 */
public class SearchLayer extends Layer {
    private static final double FIELD_H = 38, FOOTER_H = 24, PAD = 6, ICON = 15, ROW_ICON = 13, EMPTY_H = 40;
    private static final double SCREEN_MARGIN = 12, FIELD_SIZE = 13, KEY_PAD = 4, KEY_H = 13;
    private static final int MAX_RESULTS = 50, MAX_VALUE_CHARS = 18;
    private static final String PLACEHOLDER = "Search modules and settings…";

    /** What search needs from the screen. */
    public interface Host {
        /** The modules that can be found. */
        Collection<Module> searchableModules();

        /** Opens a module's settings popout, scrolled to {@code setting} if it's not null. */
        void openSettings(Module module, Setting<?> setting);

        /** Shows the module's row in its window. */
        void reveal(Module module);
    }

    private enum Mode { RECENT, SEARCH, COMMAND }

    private final Host host;
    private final SearchIndex index;
    private final List<SearchIndex.Result> results = new ArrayList<>();
    private final CommandSuggest commands = new CommandSuggest();
    private final List<Suggestion> shownSuggestions = new ArrayList<>();

    private final SearchPanel panel = add(new SearchPanel());
    private final Field field = panel.add(new Field());
    private final ResultList list = panel.add(new ResultList());

    private final AnimatedFloat panelH = AnimatedFloat.spring(SpringConfig.SOFT, FIELD_H + FOOTER_H);
    private final AnimatedFloat selY = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);
    private boolean sized;

    private Mode mode = Mode.RECENT;
    private int selected;
    private String error;
    private String emptyText;
    private double lastMouseX = Double.NaN, lastMouseY = Double.NaN;
    private boolean mouseMoved;

    public SearchLayer(Host host) {
        this.host = host;
        this.index = new SearchIndex(host.searchableModules());
        this.modal = true;
        this.closeOnOutsideClick = true;

        field.placeholder = PLACEHOLDER;
        field.boxed = false;
        field.fontSize = FIELD_SIZE;
        field.maxLength = 200;
        field.onChange = s -> refresh();

        refresh();
    }

    @Override
    public void close() {
        if (isClosing()) return;
        super.close();
        UiScreen screen = screen();
        if (screen != null && screen.focused() == field) screen.focus(null);
    }

    // Results

    private String prefix() {
        return Config.get().prefix.get();
    }

    /** Rebuilds the rows for the current text. */
    private void refresh() {
        String text = field.getText();
        error = null;
        results.clear();
        list.clear();
        selected = 0;

        if (!prefix().isEmpty() && text.startsWith(prefix())) {
            mode = Mode.COMMAND;
            commands.update(text.substring(prefix().length()));
            shownSuggestions.clear();
            emptyText = CommandSuggest.available() ? null : "Join a world to run commands";
        } else if (text.isBlank()) {
            mode = Mode.RECENT;
            for (String q : SearchHistory.get()) list.add(new Row(list.children().size(), null, q, null));
            emptyText = list.children().isEmpty() ? "Type to find modules and settings, or start with " + prefix() + " to run a command" : null;
        } else {
            mode = Mode.SEARCH;
            index.search(text, results, MAX_RESULTS);
            for (SearchIndex.Result r : results) list.add(new Row(list.children().size(), r, null, null));
            emptyText = results.isEmpty() ? "No matches" : null;
        }

        list.scrollTo(0, false);
        selY.snap(0);
    }

    /** Command completions arrive a moment later; the rows follow them. */
    private void syncSuggestions() {
        if (mode != Mode.COMMAND) return;
        commands.poll();

        List<Suggestion> now = commands.list();
        if (now.equals(shownSuggestions)) return;

        shownSuggestions.clear();
        shownSuggestions.addAll(now);
        list.clear();
        for (Suggestion s : now) list.add(new Row(list.children().size(), null, null, s));
        selected = Math.min(selected, Math.max(0, now.size() - 1));
    }

    private int rowCount() {
        return list.children().size();
    }

    private void select(int index) {
        if (rowCount() == 0) return;
        selected = Math.floorMod(index, rowCount());
        list.scrollToShow(list.children().get(selected), 0);
    }

    // Actions

    /** Enter (or a click) on the selected row. */
    private void activate(boolean shift) {
        if (mode == Mode.COMMAND) {
            runCommand();
            return;
        }

        if (rowCount() == 0) return;
        Row row = (Row) list.children().get(selected);

        if (row.recent != null) {
            field.setText(row.recent);
            refresh();
            return;
        }

        SearchIndex.Entry e = row.result.entry;
        SearchHistory.add(field.getText());
        close();

        if (shift || e.setting != null) {
            host.openSettings(e.module, e.setting);
        } else {
            e.module.toggle();
            UiSounds.toggle(e.module.isActive());
            Toasts.show("", e.module.title, e.module.isActive() ? " on" : " off");
        }
    }

    /** Tab: completes a command, or shows the selected module in its window. */
    private void tab() {
        if (mode == Mode.COMMAND) {
            if (!commands.list().isEmpty()) {
                field.setText(prefix() + commands.apply(Math.min(selected, commands.list().size() - 1)));
                refresh();
            }
            return;
        }

        if (rowCount() == 0) return;
        Row row = (Row) list.children().get(selected);
        if (row.result == null) return;

        SearchHistory.add(field.getText());
        close();
        host.reveal(row.result.entry.module);
    }

    private void runCommand() {
        String full = field.getText().strip();
        String command = full.substring(Math.min(prefix().length(), full.length()));
        if (command.isBlank()) return;

        error = CommandSuggest.run(command);
        if (error != null) return;

        SearchHistory.add(full);
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addToMessageHistory(full);
        close();
        Toasts.show("Ran ", full);
    }

    // Layout

    @Override
    public void layout() {
        Theme t = theme();
        UiScreen screen = screen();
        double sw = screen != null ? screen.uiWidth() : t.searchWidth, sh = screen != null ? screen.uiHeight() : 400;

        double w = Math.min(t.searchWidth, sw - SCREEN_MARGIN * 2);
        double rowsH = Math.min(rowCount(), t.searchVisibleResults) * t.searchResultHeight;
        double listH = rowCount() > 0 ? rowsH + PAD : (emptyText != null ? EMPTY_H : 0);
        double top = Math.max(SCREEN_MARGIN, sh * t.searchTop);
        double maxH = sh - top - SCREEN_MARGIN;

        double targetH = Math.min(FIELD_H + listH + FOOTER_H, maxH);
        panelH.set(targetH);
        if (!sized) {
            panelH.snap(targetH);
            sized = true;
        }

        double px = (sw - w) / 2;
        panel.bounds(px, top, w, panelH.get());
        originX = px + w / 2;
        originY = top + FIELD_H / 2;

        field.bounds(px + PAD + ICON + 8, top + (FIELD_H - TextField.HEIGHT - 4) / 2, w - PAD * 2 - ICON - 8, TextField.HEIGHT + 4);
        list.bounds(px, top + FIELD_H, w, Math.max(0, Math.min(listH, targetH - FIELD_H - FOOTER_H)));
        list.visible = rowCount() > 0;

        super.layout();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        syncSuggestions();
        panelH.update(delta);
        selY.update(delta, selected * theme().searchResultHeight);

        UiScreen screen = screen();
        if (screen == null) return;

        // The text field keeps focus the whole time the bar is open.
        if (!isClosing() && screen.focused() == null) field.requestFocus();

        mouseMoved = screen.mouseX() != lastMouseX || screen.mouseY() != lastMouseY;
        lastMouseX = screen.mouseX();
        lastMouseY = screen.mouseY();
    }

    // Parts

    private class SearchPanel extends Panel {
        SearchPanel() {
            border = false;
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            r.pushClip(x, y, width, height, radius());

            UiIcons.search(r, x + PAD + 2, y + (FIELD_H - ICON) / 2, ICON, field.getText().isEmpty() ? t.textFaint : t.accent2);
            if (mode == Mode.COMMAND) {
                // A small tag shows the bar is in command mode.
                String tag = "Command";
                double tw = r.textWidth(tag, t.badgeSize, UiFontWeight.MEDIUM) + KEY_PAD * 2;
                double tx = x + width - PAD - tw, ty = y + (FIELD_H - KEY_H) / 2;
                r.rect(tx, ty, tw, KEY_H, 4, t.rowEnabled);
                r.text(tag, tx + KEY_PAD, ty + (KEY_H - r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM)) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.accent2);
            }

            r.rect(x + PAD, y + FIELD_H - 1, width - PAD * 2, 1, 0, t.border);

            if (rowCount() == 0 && emptyText != null) {
                double lh = r.lineHeight(t.bodySize, UiFontWeight.REGULAR);
                double tw = r.textWidth(emptyText, t.bodySize, UiFontWeight.REGULAR);
                r.text(emptyText, x + (width - tw) / 2, y + FIELD_H + (EMPTY_H - lh) / 2, t.bodySize, UiFontWeight.REGULAR, t.textFaint);
            }
        }

        @Override
        protected void drawOver(UiRenderer r) {
            Theme t = theme();
            drawFooter(r, t);
            r.popClip();
            r.outline(x, y, width, height, radius(), t.borderWidth, t.border);
            r.flush();
        }

        private void drawFooter(UiRenderer r, Theme t) {
            double fy = y + height - FOOTER_H;
            r.rect(x + PAD, fy, width - PAD * 2, 1, 0, t.border);
            double cy = fy + FOOTER_H / 2;

            if (error != null) {
                double lh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
                r.text(error, x + PAD + 4, cy - lh / 2, t.badgeSize, UiFontWeight.MEDIUM, t.danger);
                return;
            }

            double hx = x + PAD + 4, right = x + width - PAD;
            switch (mode) {
                case RECENT -> hx = hint(r, t, hx, cy, right, "Enter", "search again");
                case SEARCH -> {
                    hx = hint(r, t, hx, cy, right, "↑↓", "select");
                    hx = hint(r, t, hx, cy, right, "Enter", "toggle");
                    hx = hint(r, t, hx, cy, right, "Shift+Enter", "settings");
                    hint(r, t, hx, cy, right, "Tab", "show in window");
                }
                case COMMAND -> {
                    hx = hint(r, t, hx, cy, right, "Tab", "complete");
                    hint(r, t, hx, cy, right, "Enter", "run");
                }
            }
        }

        /** A key cap and what it does. Skipped if it doesn't fit. */
        private double hint(UiRenderer r, Theme t, double hx, double cy, double right, String key, String label) {
            double kw = r.textWidth(key, t.badgeSize, UiFontWeight.MEDIUM) + KEY_PAD * 2;
            double lw = r.textWidth(label, t.badgeSize, UiFontWeight.REGULAR);
            if (hx + kw + 4 + lw > right) return hx;

            double lh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
            r.rect(hx, cy - KEY_H / 2, kw, KEY_H, 4, t.surface);
            r.outline(hx, cy - KEY_H / 2, kw, KEY_H, 4, t.borderWidth, t.border);
            r.text(key, hx + KEY_PAD, cy - lh / 2, t.badgeSize, UiFontWeight.MEDIUM, t.textDim);
            r.text(label, hx + kw + 4, cy - lh / 2, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
            return hx + kw + 4 + lw + 12;
        }
    }

    /** The text field, which also handles the search keys before normal editing. */
    private class Field extends TextField {
        Field() {
            super("");
        }

        @Override
        public boolean onKey(int key, int mods, boolean repeat) {
            boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;

            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE -> {
                    if (!repeat) SearchLayer.this.close();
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
                    if (!repeat) activate(shift);
                    return true;
                }
                case GLFW.GLFW_KEY_TAB -> {
                    if (!repeat) tab();
                    return true;
                }
            }

            return super.onKey(key, mods, repeat);
        }
    }

    /** The scrolling results, with a highlight that slides to the selected row. */
    private class ResultList extends ScrollView {
        ResultList() {
            spacing = 0;
            padding = PAD / 2;
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r); // starts the clip
            if (rowCount() == 0) return;

            Theme t = theme();
            double rh = t.searchResultHeight;
            double hy = y + padding - offset() + selY.get();
            r.rect(x + PAD / 2 + padding, hy, width - PAD - padding * 2, rh, t.rowRadius, t.selection);
        }
    }

    /** One row: a search result, a recent search, or a command completion. */
    private class Row extends Component {
        final int index;
        final SearchIndex.Result result;
        final String recent;
        final Suggestion suggestion;
        private final KeybindText keybindText = new KeybindText();
        private Object lastValue;
        private String lastValueText = "";

        /** The setting's value as text, only rebuilt when the value changes. */
        private String shownValue(Setting<?> s) {
            Object v = s.get();
            if (lastValue == null || !lastValue.equals(v)) {
                lastValue = v;
                lastValueText = valueText(s);
            }
            return lastValueText;
        }
        /** For a completion: the command up to where it starts, and the completed part. */
        private String typed = "", completion = "";

        Row(int index, SearchIndex.Result result, String recent, Suggestion suggestion) {
            this.index = index;
            this.result = result;
            this.recent = recent;
            this.suggestion = suggestion;
            this.height = theme().searchResultHeight;
            if (suggestion != null) {
                String full = prefix() + commands.apply(index);
                int start = Math.min(full.length(), prefix().length() + suggestion.getRange().getStart());
                typed = full.substring(0, start);
                completion = full.substring(start);
                if (suggestion.getTooltip() != null) tooltip = suggestion.getTooltip().getString();
            }
            if (result != null) tooltip = result.entry.setting != null ? result.entry.setting.description : result.entry.module.description;
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            // Pointing at a row selects it, but only when the mouse actually moves (not when the list scrolls under it).
            if (hovered && mouseMoved && selected != index) selected = index;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            boolean sel = index == selected;
            double ix = x + PAD + 4, cy = y + height / 2;
            double size = t.moduleSize;
            double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
            double ty = cy - lh / 2;

            if (recent != null) {
                UiIcons.search(r, ix, cy - ROW_ICON / 2, ROW_ICON, t.textFaint);
                r.text(recent, ix + ROW_ICON + 8, ty, size, UiFontWeight.MEDIUM, sel ? t.text : t.textDim);
                return;
            }

            if (suggestion != null) {
                // What's already typed is dim; the completion is bright.
                double tx = ix + r.text(typed, ix, ty, size, UiFontWeight.MEDIUM, t.textFaint);
                r.text(completion, tx, ty, size, UiFontWeight.MEDIUM, sel ? t.accent2 : t.text);
                return;
            }

            SearchIndex.Entry e = result.entry;
            Color iconColor = sel ? t.accent2 : t.textDim;
            if (e.setting == null) UiIcons.category(r, e.module.category.name, ix, cy - ROW_ICON / 2, ROW_ICON, iconColor);
            else UiIcons.gear(r, ix, cy - ROW_ICON / 2, ROW_ICON, iconColor);

            // The name, with the matched letters semibold in the accent color.
            double tx = ix + ROW_ICON + 8;
            Color base = sel ? t.text : t.textDim;
            for (int i = 0; i < result.runs.length; i++) {
                tx += r.text(result.runs[i], tx, ty, size, i % 2 == 1 ? UiFontWeight.SEMIBOLD : UiFontWeight.MEDIUM, i % 2 == 1 ? t.accent2 : base);
            }

            double dlh = r.lineHeight(t.badgeSize, UiFontWeight.REGULAR);
            double right = x + width - PAD - 6;
            right = drawRight(r, t, e, right, cy);
            if (tx + 8 < right) {
                r.pushClip(tx, y, Math.max(0, right - tx - 8), height, 0);
                r.text(e.detail, tx + 8, cy - dlh / 2 + 0.5, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
                r.popClip();
            }
        }

        /** Module: keybind badge and an on/off dot. Setting: its current value. Returns the space left. */
        private double drawRight(UiRenderer r, Theme t, SearchIndex.Entry e, double right, double cy) {
            double lh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);

            if (e.setting != null) {
                String v = shownValue(e.setting);
                if (v.isEmpty()) return right;
                double vw = r.textWidth(v, t.badgeSize, UiFontWeight.MEDIUM);
                r.text(v, right - vw, cy - lh / 2, t.badgeSize, UiFontWeight.MEDIUM, t.accent2);
                return right - vw;
            }

            double dot = 6;
            if (e.module.isActive()) r.circle(right - dot / 2, cy, dot / 2, t.accent);
            else r.ring(right - dot / 2, cy, dot / 2, 1, t.textFaint);
            right -= dot + 8;

            if (e.module.keybind.isSet()) {
                String k = keybindText.get(e.module.keybind);
                double kw = r.textWidth(k, t.badgeSize, UiFontWeight.MEDIUM) + KEY_PAD * 2;
                r.rect(right - kw, cy - KEY_H / 2, kw, KEY_H, 4, t.surface);
                r.outline(right - kw, cy - KEY_H / 2, kw, KEY_H, 4, t.borderWidth, t.border);
                r.text(k, right - kw + KEY_PAD, cy - lh / 2, t.badgeSize, UiFontWeight.MEDIUM, t.textDim);
                right -= kw;
            }
            return right;
        }

        @Override
        public CursorStyle cursor() {
            return CursorStyle.Click;
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            return button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        }

        @Override
        public void onMouseUp(double mx, double my, int button) {
            if (!contains(mx, my)) return;
            selected = index;

            if (suggestion != null) tab();
            else activate(button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || shiftHeld());
        }
    }

    /** A short readout of a setting's value, or "" for ones that don't fit on a line (lists, say). */
    private static String valueText(Setting<?> s) {
        Object v = s.get();
        String text;
        if (v instanceof Boolean b) text = b ? "On" : "Off";
        else if (v instanceof Double d) text = d == Math.floor(d) && Math.abs(d) < 1e9 ? String.valueOf(d.longValue()) : String.format("%.2f", d);
        else if (v instanceof Number || v instanceof Enum<?> || v instanceof String) text = String.valueOf(v);
        else return "";

        return text.length() > MAX_VALUE_CHARS ? text.substring(0, MAX_VALUE_CHARS - 1) + "…" : text;
    }

    private static boolean shiftHeld() {
        long h = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }
}
