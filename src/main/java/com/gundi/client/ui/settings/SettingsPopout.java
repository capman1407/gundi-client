package com.gundi.client.ui.settings;

import com.gundi.client.GundiClient;
import com.gundi.client.events.gundi.ModuleBindChangedEvent;
import com.gundi.client.settings.Setting;
import com.gundi.client.settings.SettingGroup;
import com.gundi.client.settings.Settings;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.CategoryWindow;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.components.KeybindField;
import com.gundi.client.ui.components.ModuleRow;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.components.Toggle;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ExtrasContext;
import com.gundi.client.ui.settings.extras.ExtrasSection;
import com.gundi.client.ui.settings.extras.HelpBox;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.WarningLine;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.Keybind;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The settings panel that slides out beside something: a category window's module, or a HUD element. It opens on
 * whichever side has more room, follows what it's attached to if that moves, and crossfades when you switch to
 * something else.
 */
public class SettingsPopout extends Panel {
    public static final double WIDTH = 236;
    private static final double GAP = 8, MARGIN = 8, TOP_SPACE = 44, SLIDE = 14, HEADER_H = 34, PAD = 6, ICON = 16;
    private static final double CROSSFADE = 0.12, REVEAL_TIME = 0.5, REVEAL_MARGIN = 6;

    /** What the popout shows: a title, settings, and optionally an on/off switch, a keybind and an extra button. */
    public static final class Subject {
        final Object key;
        final String title;
        final Settings settings;
        BooleanSupplier isOn;
        Consumer<Boolean> setOn;
        Keybind keybind;
        Runnable onBindChanged;
        final List<IconButton.Icon> extraIcons = new ArrayList<>();
        final List<String> extraTooltips = new ArrayList<>();
        final List<Runnable> extraActions = new ArrayList<>();
        /** Runs when the panel is closed (its close button, Esc, another subject). */
        Runnable onClose;
        /** Adds a search field that filters the settings by name. */
        boolean searchable;
        /** Shows the "reset all settings" button (off for panels with nothing to reset). */
        boolean resettable = true;
        /** A module's extra controls, help and warning (null for none). */
        ModuleExtras moduleExtras;

        /** {@code key} identifies it, so showing the same thing again closes the popout. */
        public Subject(Object key, String title, Settings settings) {
            this.key = key;
            this.title = title;
            this.settings = settings;
        }

        public Subject toggle(BooleanSupplier isOn, Consumer<Boolean> setOn) {
            this.isOn = isOn;
            this.setOn = setOn;
            return this;
        }

        public Subject keybind(Keybind keybind, Runnable onChanged) {
            this.keybind = keybind;
            this.onBindChanged = onChanged;
            return this;
        }

        /** One more header button, left of reset (added right to left). */
        public Subject extra(IconButton.Icon icon, String tooltip, Runnable action) {
            extraIcons.add(icon);
            extraTooltips.add(tooltip);
            extraActions.add(action);
            return this;
        }

        public Runnable onCloseAction() {
            return onClose;
        }

        public Subject onClose(Runnable onClose) {
            this.onClose = onClose;
            return this;
        }

        public Subject noReset() {
            this.resettable = false;
            return this;
        }

        public Subject searchable() {
            this.searchable = true;
            return this;
        }

        public Subject extras(ModuleExtras extras) {
            this.moduleExtras = extras;
            return this;
        }

        public static Subject of(Module module) {
            return new Subject(module, module.title, module.settings)
                .toggle(module::isActive, on -> {
                    if (on != module.isActive()) module.toggle();
                })
                .keybind(module.keybind, () -> GundiClient.EVENT_BUS.post(ModuleBindChangedEvent.get(module)))
                .extras(module.extras());
        }
    }

    private final AnimatedFloat open = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat posX = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat posY = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private final AnimatedFloat sizeH = AnimatedFloat.spring(SpringConfig.SOFT, 100);

    private Content current, outgoing;
    /** The popout sits beside {@code sideAnchor}, level with {@code rowAnchor}. */
    private Component sideAnchor, rowAnchor;
    private Consumer<Boolean> onSelected;
    private int side = 1;
    /** Shown centered at the top of the screen (a page) rather than beside something. */
    private boolean centered;
    private double panelWidth = WIDTH;

    public SettingsPopout() {
        radius = 10;
        border = false; // drawn in drawOver, above the settings
    }

    public boolean isOpen() {
        return current != null && open.target() > 0;
    }

    /** What's shown (a module, a HUD element…), or null when closed. */
    public Object key() {
        return isOpen() ? current.subject.key : null;
    }

    /** Shows a module's settings next to its row. Right-clicking the same module again closes the panel. */
    public void show(ModuleRow row, CategoryWindow window) {
        show(Subject.of(row.module), window, row, selected -> row.selected = selected);
    }

    /**
     * Opens a module's settings (without closing them if they're already open) and, if {@code setting} is given,
     * scrolls to it and flashes it.
     */
    public void open(ModuleRow row, CategoryWindow window, Setting<?> setting) {
        if (!isOpen() || current.subject.key != row.module) show(row, window);
        if (setting != null && current != null) current.reveal(setting);
    }

    /**
     * Shows {@code subject} beside {@code sideAnchor}, level with {@code rowAnchor}. {@code onSelected} (may be null)
     * hears when it starts and stops being the one shown. Showing the same subject again closes the panel.
     */
    public void show(Subject subject, Component sideAnchor, Component rowAnchor, Consumer<Boolean> onSelected) {
        if (isOpen() && current.subject.key == subject.key) {
            close();
            return;
        }

        boolean wasOpen = isOpen();
        visible = true; // hidden components don't update, so showing has to happen here
        if (this.onSelected != null) this.onSelected.accept(false);
        this.sideAnchor = sideAnchor;
        this.rowAnchor = rowAnchor;
        this.onSelected = onSelected;
        if (onSelected != null) onSelected.accept(true);
        if (sideAnchor != null) centered = false;

        if (current != null) {
            if (outgoing != null) remove(outgoing);
            outgoing = current;
            outgoing.fade.set(0);
            outgoing.closePage();
            // Only once: a closed panel's subject already heard it.
            if (wasOpen && outgoing.subject.onClose != null) outgoing.subject.onClose.run();
        }
        current = add(new Content(subject));

        if (!wasOpen) {
            placeTargets();
            posX.snap(targetX);
            posY.snap(targetY);
            sizeH.snap(targetH);
            if (outgoing != null) {
                remove(outgoing);
                outgoing = null;
            }
        }

        open.set(1);
    }

    /**
     * Shows {@code subject} as a page: {@code width} wide, centered, its top at {@code top}. It isn't attached to
     * anything, so it doesn't slide sideways.
     */
    public void showCentered(Subject subject, double width, double top) {
        centered = true;
        panelWidth = width;
        centeredTop = top;
        show(subject, null, null, null);
    }

    private double centeredTop;

    public void close() {
        boolean wasOpen = isOpen();
        open.set(0);
        if (current != null) {
            current.closePage();
            if (wasOpen && current.subject.onClose != null) current.subject.onClose.run();
        }
        if (onSelected != null) onSelected.accept(false);
        onSelected = null;
    }

    /** Leaves a second page (an editor) if one is showing. True if it did, so Esc stops there. */
    public boolean back() {
        if (current == null || !isOpen() || !current.hasPage()) return false;
        current.back();
        return true;
    }

    // Layout

    private double targetX, targetY, targetH;

    private void placeTargets() {
        UiScreen screen = screen();
        if (screen == null || current == null) return;
        double sw = screen.uiWidth(), sh = screen.uiHeight();

        if (centered) {
            side = 0;
            targetX = Math.max(MARGIN, (sw - panelWidth) / 2);
            targetY = centeredTop;
            targetH = Math.min(current.preferredHeight(), sh - centeredTop - MARGIN);
            return;
        }
        if (sideAnchor == null) return;
        Component a = sideAnchor;

        // Whichever side has more room.
        double right = sw - (a.x + a.width);
        side = right >= a.x ? 1 : -1;
        targetX = side > 0 ? a.x + a.width + GAP : a.x - GAP - panelWidth;
        targetX = Math.max(MARGIN, Math.min(sw - panelWidth - MARGIN, targetX));

        targetH = Math.min(current.preferredHeight(), sh - TOP_SPACE - MARGIN);
        targetY = rowAnchor.y - HEADER_H / 2;
        targetY = Math.max(TOP_SPACE, Math.min(sh - targetH - MARGIN, targetY));
    }

    @Override
    public void layout() {
        if (current == null) {
            visible = false;
            return;
        }

        placeTargets();
        posX.set(targetX);
        posY.set(targetY);
        sizeH.set(targetH);

        double slide = (1 - Math.max(0, Math.min(1, open.get()))) * SLIDE * -side;
        bounds(posX.get() + slide, posY.get(), panelWidth, Math.max(HEADER_H, sizeH.get()));

        for (Component c : children()) {
            c.bounds(x, y, width, height);
            c.layout();
        }
    }

    @Override
    public Component hitTest(double mx, double my) {
        return open.target() > 0 ? super.hitTest(mx, my) : null;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        open.update(delta);
        posX.update(delta);
        posY.update(delta);
        sizeH.update(delta);

        if (outgoing != null && outgoing.fade.get() <= 0.001) {
            remove(outgoing);
            outgoing = null;
        }

        // Fully closed: drop the content so it stops updating.
        if (open.target() == 0 && open.get() < 0.01 && current != null) {
            remove(current);
            current = null;
            if (outgoing != null) {
                remove(outgoing);
                outgoing = null;
            }
            visible = false;
        } else if (current != null) {
            visible = true;
        }
    }

    @Override
    protected void draw(UiRenderer r) {
        r.pushAlpha(Math.max(0, Math.min(1, open.get())));
        super.draw(r);
        r.pushClip(x, y, width, height, radius());
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popClip();
        r.outline(x, y, width, height, radius(), theme().borderWidth, theme().border);
        r.popAlpha();
        r.flush();
    }

    /**
     * One subject's header and settings. Two exist briefly while switching, crossfading. A module's extra controls
     * can slide a second page in from the right (an editor, a picker); the main page slides out to the left.
     */
    private static class Content extends Component implements ExtrasContext {
        final Subject subject;
        final AnimatedFloat fade = AnimatedFloat.tween(CROSSFADE, Easing.OUT_CUBIC, 0);

        private final Toggle toggle;
        private final KeybindField bind;
        private final IconButton reset, closeButton, helpButton;
        private final List<IconButton> extras = new ArrayList<>();
        private final ScrollView list = add(new ScrollView());
        private final HelpBox helpBox;

        private Setting<?> revealing;
        private double revealTime;

        // Pages slid in over the main one
        private final AnimatedFloat depth = AnimatedFloat.spring(SpringConfig.SOFT, 0);
        private final List<Page> pages = new ArrayList<>(), leaving = new ArrayList<>();

        Content(Subject subject) {
            this.subject = subject;
            fade.set(1);
            ModuleExtras moduleExtras = subject.moduleExtras;

            if (subject.isOn != null) {
                toggle = add(new Toggle(subject.isOn, subject.setOn));
                toggle.tooltip = "Turn " + subject.title + " on or off";
            } else toggle = null;

            if (subject.keybind != null) {
                Keybind k = subject.keybind;
                bind = add(new KeybindField(() -> k, value -> {
                    k.set(value);
                    if (subject.onBindChanged != null) subject.onBindChanged.run();
                }));
                bind.tooltip = "Keybind: click, then press a key (Backspace clears)";
            } else bind = null;

            for (int i = 0; i < subject.extraIcons.size(); i++) {
                IconButton b = add(new IconButton(subject.extraIcons.get(i), ICON, subject.extraActions.get(i)));
                b.tooltip = subject.extraTooltips.get(i);
                extras.add(b);
            }

            reset = subject.resettable ? add(new IconButton(UiIcons::reset, ICON, this::resetAll)) : null;
            if (reset != null) reset.tooltip = "Reset all settings to default";

            closeButton = add(new IconButton(UiIcons::close, ICON, () -> {
                if (parent instanceof SettingsPopout p) p.close();
            }));
            closeButton.tooltip = "Close (Esc)";

            list.spacing = 0;
            list.padding = 2;

            // A module's help (behind the "?" button), its warning, then its extra controls, above the settings.
            if (moduleExtras != null && moduleExtras.help() != null) {
                helpBox = list.add(new HelpBox(moduleExtras.help()));
                helpButton = add(new IconButton(UiIcons::help, ICON, helpBox::toggle));
                helpButton.tooltip = "How to use " + subject.title;
            } else {
                helpBox = null;
                helpButton = null;
            }
            if (subject.searchable) {
                TextField search = new TextField("");
                search.placeholder = "Search settings…";
                search.onChange = this::filter;
                Column box = list.add(new Column(search));
                box.padding = 2;
            }
            if (moduleExtras != null && moduleExtras.warning() != null) list.add(new WarningLine(moduleExtras.warning()));
            if (moduleExtras != null && moduleExtras.content() != null) {
                Component body = moduleExtras.content().apply(this);
                if (moduleExtras.isPlain()) {
                    Column box = list.add(new Column(body));
                    box.padding = 2;
                } else {
                    list.add(new ExtrasSection(subject.title, moduleExtras.title(), body));
                }
            }

            for (SettingGroup group : subject.settings) list.add(new SettingGroupSection(group));
        }

        /** Shows only settings whose name has {@code query} in it, with their groups open. */
        private void filter(String query) {
            String q = query.trim().toLowerCase(java.util.Locale.ROOT);
            for (Component c : list.children()) {
                if (c instanceof SettingGroupSection section) section.filter(q.isEmpty() ? null : s -> s.title.toLowerCase(java.util.Locale.ROOT).contains(q) || s.name.contains(q));
            }
        }

        /** Expands the setting's group and keeps scrolling it into view while the group and panel animate open. */
        void reveal(Setting<?> setting) {
            back();
            for (Component c : list.children()) {
                if (c instanceof SettingGroupSection section && section.rowFor(setting) != null) {
                    section.expand();
                    revealing = setting;
                    revealTime = REVEAL_TIME;
                    section.rowFor(setting).flash();
                    return;
                }
            }
        }

        private void resetAll() {
            for (SettingGroup group : subject.settings) {
                for (Setting<?> s : group) s.reset();
            }
        }

        double preferredHeight() {
            if (!pages.isEmpty()) return pages.get(pages.size() - 1).preferredHeight();
            list.layout();
            return HEADER_H + list.contentHeight() + PAD;
        }

        // Pages: a stack slid in from the right, each one level deeper. Level 0 is the main page.

        @Override
        public void openPage(String title, Supplier<Component> body, Runnable onClose) {
            // A page that was sliding away at this level is replaced.
            dropLeaving(pages.size() + 1);
            Page page = new Page(title, body.get(), onClose, this::back);
            page.level = pages.size() + 1;
            pages.add(add(page));
            depth.set(pages.size());
        }

        @Override
        public void back() {
            if (pages.isEmpty()) return;
            Page top = pages.remove(pages.size() - 1);
            top.closed();
            leaving.add(top);
            depth.set(pages.size());
        }

        boolean hasPage() {
            return !pages.isEmpty();
        }

        /** Runs every open page's close action right away (the panel is closing or switching). */
        void closePage() {
            for (int i = pages.size() - 1; i >= 0; i--) pages.get(i).closed();
        }

        /** Removes pages sliding away at or past {@code level} (1 = the first page). */
        private void dropLeaving(int level) {
            leaving.removeIf(p -> {
                if (p.level < level) return false;
                remove(p);
                return true;
            });
        }

        /** Where the header's controls end on the left, for the title to fit before. */
        private double controlsLeft() {
            if (toggle != null) return toggle.x;
            if (bind != null) return bind.x;
            if (!extras.isEmpty()) return extras.get(extras.size() - 1).x;
            if (helpButton != null) return helpButton.x;
            return reset != null ? reset.x : closeButton.x;
        }

        /** How far the main page has slid out to the left. */
        private double offset() {
            return -Math.max(0, depth.get()) * width;
        }

        @Override
        public void layout() {
            Theme t = theme();
            double ox = offset();
            double hy = y + (HEADER_H - ICON) / 2;
            double hx = x + ox + width - PAD - ICON;
            closeButton.bounds(hx, hy, ICON, ICON);
            if (reset != null) reset.bounds(hx -= ICON + 2, hy, ICON, ICON);
            if (helpButton != null) helpButton.bounds(hx -= ICON + 2, hy, ICON, ICON);
            for (IconButton b : extras) b.bounds(hx -= ICON + 2, hy, ICON, ICON);

            double cx = hx - 6;
            if (bind != null) {
                double bw = bind.preferredWidth();
                bind.bounds(cx - bw, y + (HEADER_H - KeybindField.HEIGHT) / 2, bw, KeybindField.HEIGHT);
                cx = bind.x - 6;
            }
            if (toggle != null) toggle.bounds(cx - Toggle.WIDTH, y + (HEADER_H - Toggle.HEIGHT) / 2, Toggle.WIDTH, Toggle.HEIGHT);

            list.bounds(x + ox + PAD / 2, y + HEADER_H, width - PAD, height - HEADER_H - PAD / 2);
            list.fadeColor = t.panel;

            for (Page p : pages) p.bounds(x + ox + p.level * width, y, width, height);
            for (Page p : leaving) p.bounds(x + ox + p.level * width, y, width, height);

            super.layout();

            if (revealing != null) {
                for (Component c : list.children()) {
                    SettingRow row = c instanceof SettingGroupSection section ? section.rowFor(revealing) : null;
                    if (row != null && row.visible) list.scrollToShow(row, REVEAL_MARGIN);
                }
            }
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            fade.update(delta);
            depth.update(delta);

            if (revealing != null && (revealTime -= delta) <= 0) revealing = null;

            // Pages that slid away are dropped once they're out of sight.
            if (!leaving.isEmpty()) dropLeaving((int) Math.ceil(depth.get() + 0.99));
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            r.pushAlpha(fade.get());
            double ox = offset();

            double lh = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            double maxTitle = controlsLeft() - (x + ox + PAD + 2) - 6;
            r.text(fittedTitle(r, t, maxTitle), x + ox + PAD + 2, y + (HEADER_H - lh) / 2, t.titleSize, UiFontWeight.SEMIBOLD, t.text);

            r.rect(x + ox + PAD, y + HEADER_H - 1, width - PAD * 2, 1, 0, t.border);
        }

        @Override
        protected void drawOver(UiRenderer r) {
            r.popAlpha();
        }

        private String shownTitle;
        private double shownTitleWidth = -1;

        /** The title, cut short with "…" to fit; only recomputed when the room changes. */
        private String fittedTitle(UiRenderer r, Theme t, double maxWidth) {
            if (shownTitle != null && shownTitleWidth == maxWidth) return shownTitle;

            String full = subject.title, title = full;
            while (title.length() > 1 && r.textWidth(title, t.titleSize, UiFontWeight.SEMIBOLD) > maxWidth) title = title.substring(0, title.length() - 1);
            if (!title.equals(full)) title = title.substring(0, Math.max(1, title.length() - 1)) + "…";

            shownTitle = title;
            shownTitleWidth = maxWidth;
            return title;
        }

        @Override
        protected boolean blocksMouse() {
            return true;
        }

        @Override
        public Component hitTest(double mx, double my) {
            // The outgoing content is fading away; it shouldn't take clicks.
            return fade.target() > 0 ? super.hitTest(mx, my) : null;
        }
    }

    /** A second page: a back arrow and a title over a scrolling body. */
    private static class Page extends Component {
        /** 1 for a page over the main one, 2 for one over that… */
        int level;
        private final String title;
        private final IconButton backButton;
        private final ScrollView list = add(new ScrollView());
        private Runnable onClose;

        Page(String title, Component body, Runnable onClose, Runnable back) {
            this.title = title;
            this.onClose = onClose;
            backButton = add(new IconButton(UiIcons::back, ICON, back));
            backButton.tooltip = "Back (Esc)";
            list.spacing = 0;
            list.padding = 2;
            list.add(body);
        }

        /** Runs the close action once. */
        void closed() {
            if (onClose != null) onClose.run();
            onClose = null;
        }

        double preferredHeight() {
            list.layout();
            return HEADER_H + list.contentHeight() + PAD;
        }

        @Override
        public void layout() {
            backButton.bounds(x + PAD, y + (HEADER_H - ICON) / 2, ICON, ICON);
            list.bounds(x + PAD / 2, y + HEADER_H, width - PAD, height - HEADER_H - PAD / 2);
            list.fadeColor = theme().panel;
            super.layout();
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            double lh = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            double tx = x + PAD + ICON + 6;
            r.pushClip(tx, y, Math.max(0, width - (tx - x) - PAD), HEADER_H, 0);
            r.text(title, tx, y + (HEADER_H - lh) / 2, t.titleSize, UiFontWeight.SEMIBOLD, t.text);
            r.popClip();
            r.rect(x + PAD, y + HEADER_H - 1, width - PAD * 2, 1, 0, t.border);
        }

        @Override
        protected boolean blocksMouse() {
            return true;
        }
    }
}
