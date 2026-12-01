package com.gundi.client.ui.screens.more;

import com.gundi.client.systems.macros.Macro;
import com.gundi.client.systems.macros.Macros;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.settings.SettingsPopout;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ItemList;
import com.gundi.client.ui.settings.extras.ListRow;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.NbtUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * The Macros page: the macros listed on the left (name and key, delete), and the selected one's settings (name,
 * messages, keybind) in a settings panel beside it. "New macro" adds one and opens it.
 */
public class MacrosPage extends Page {
    private static final double LIST_W = 220, TOP_GAP = 18, MARGIN = 8, PAD = 8, HEADER_H = 34, ICON = 16, GAP = 8;

    private final ListPanel list = add(new ListPanel());
    private final SettingsPopout popout = add(new SettingsPopout());
    private final Runnable leave;
    private Macro selected;

    /** {@code leave} switches back to the Modules tab. */
    public MacrosPage(Runnable leave) {
        super(false);
        this.leave = leave;
    }

    @Override
    public void setActive(boolean active) {
        super.setActive(active);
        if (!active && popout.isOpen()) popout.close();
    }

    /** Esc: back out of an editor page, then close the macro, then back to Modules. */
    public boolean onEscape() {
        if (popout.back()) return true;
        if (popout.isOpen()) {
            popout.close();
            return true;
        }
        leave.run();
        return true;
    }

    private void select(Macro macro, Component row) {
        if (selected == macro && popout.isOpen()) {
            popout.close();
            return;
        }
        selected = macro;
        SettingsPopout.Subject subject = new SettingsPopout.Subject(macro, "Macro", macro.settings).onClose(() -> {
            Macros.get().save();
            if (selected == macro) selected = null;
        });
        popout.show(subject, list, list, null);
    }

    private void create() {
        int n = 1;
        while (Macros.get().get("Macro " + n) != null) n++;
        Macro macro = new Macro();
        macro.name.set("Macro " + n);
        Macros.get().add(macro);
        select(macro, null);
    }

    private static List<Macro> macros() {
        return new ArrayList<>(Macros.get().getAll());
    }

    @Override
    public void layout() {
        UiScreen screen = screen();
        if (screen != null) {
            double sw = screen.uiWidth(), sh = screen.uiHeight();
            double top = 8 + theme().topBarHeight + TOP_GAP;
            double total = LIST_W + GAP + SettingsPopout.WIDTH;
            double x = Math.max(MARGIN, (sw - total) / 2);
            list.x = x;
            list.y = top;
            list.width = LIST_W;
            list.maxHeight = sh - top - MARGIN;
        }
        super.layout();
    }

    /** The glass panel with the list. */
    private class ListPanel extends Panel {
        private final IconButton copy, paste;
        private final ScrollView scroll = add(new ScrollView());
        double maxHeight = 300;

        ListPanel() {
            copy = add(new IconButton(UiIcons::copy, ICON, () -> {
                if (NbtUtils.toClipboard(Macros.get())) Toasts.show("Copied ", "macros");
            }));
            copy.tooltip = "Copy macros to the clipboard";
            paste = add(new IconButton(UiIcons::paste, ICON, () -> {
                if (NbtUtils.fromClipboard(Macros.get())) Toasts.show("Pasted ", "macros");
                else Toasts.show("The clipboard doesn't hold ", "macros");
            }));
            paste.tooltip = "Paste macros from the clipboard";

            scroll.spacing = 0;
            scroll.padding = 2;
            Component[] rowRef = new Component[1];
            scroll.add(new Column(
                new ItemList<>(MacrosPage::macros, macro -> {
                    ListRow row = new ListRow(() -> macro.name.get().isBlank() ? "Unnamed" : macro.name.get())
                        .subtitle(() -> macro.keybind.get().isSet() ? macro.keybind.get().toString() : "no key")
                        .selected(() -> selected == macro && popout.isOpen())
                        .delete(() -> {
                            if (selected == macro && popout.isOpen()) popout.close();
                            Macros.get().remove(macro);
                        });
                    row.onClick(() -> select(macro, row));
                    return row;
                }, "No macros yet. A macro sends messages or commands when you press its key."),
                new ButtonRow().button(() -> "New macro", MacrosPage.this::create, "Add a macro and edit it").primary()
            ));
        }

        @Override
        public void layout() {
            double hy = y + (HEADER_H - ICON) / 2;
            paste.bounds(x + width - PAD - ICON, hy, ICON, ICON);
            copy.bounds(paste.x - ICON - 2, hy, ICON, ICON);

            scroll.bounds(x + PAD / 2, y + HEADER_H, width - PAD, Math.max(0, maxHeight - HEADER_H - PAD / 2));
            scroll.layout();
            double listH = Math.min(scroll.contentHeight(), maxHeight - HEADER_H - PAD / 2);
            scroll.height = Math.max(0, listH);
            height = HEADER_H + listH + PAD / 2;
            scroll.fadeColor = theme().panel;
            super.layout();
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double lh = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            r.text("Macros", x + PAD + 2, y + (HEADER_H - lh) / 2, t.titleSize, UiFontWeight.SEMIBOLD, t.text);
            r.rect(x + PAD, y + HEADER_H - 1, width - PAD * 2, 1, 0, t.border);
        }
    }
}
