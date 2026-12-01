package com.gundi.client.ui.components;

import com.gundi.client.GundiClient;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The floating bar at the top of the ClickGUI: the Gundi logo and version, the tabs, and a search button.
 * The active tab's highlight slides to whichever tab you pick. The bar drops in from above when the GUI opens.
 */
public class TopBar extends Component {
    private static final double TOP_MARGIN = 8, LOGO_SIZE = 14, VERSION_SIZE = 8, TAB_PAD_X = 10, GAP = 10, ICON = 14;

    private final List<Tab> tabs = new ArrayList<>();
    private final SearchButton search;
    private int active;

    private final AnimatedFloat pillX = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);
    private final AnimatedFloat pillW = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);
    private final AnimatedFloat drop = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);
    private boolean pillPlaced;

    private final String version = "v" + GundiClient.VERSION.display();
    private final Paint sheen = new Paint();
    private final Color clear = new Color();

    public TopBar(Runnable onSearch) {
        search = add(new SearchButton(onSearch));
        search.tooltip = "Search (Ctrl+F)";
        drop.set(1);
    }

    /** Adds a tab. {@code action} runs when it's clicked; return true from it to make the tab the active one. */
    public TopBar tab(String name, TabAction action) {
        tabs.add(add(new Tab(name, tabs.size(), action)));
        return this;
    }

    public void setActive(int index) {
        active = index;
    }

    /** Adds the quick profile switcher: a pill showing {@code label}; clicking it calls {@code onClick} with where to open a menu. */
    public TopBar profileSwitcher(Supplier<String> label, MenuAction onClick) {
        profile = add(new ProfilePill(label, onClick));
        profile.tooltip = "Switch profile";
        return this;
    }

    @FunctionalInterface
    public interface MenuAction {
        void open(double x, double y);
    }

    private ProfilePill profile;
    private IconButton more;
    private boolean showVersion = true;

    /** Adds a "more" button left of search; clicking it calls {@code onClick} with where to open a menu. */
    public TopBar moreMenu(String tooltip, MenuAction onClick) {
        more = add(new IconButton(UiIcons::dots, ICON + 6, () -> onClick.open(more.x, more.y + more.height + 6)));
        more.tooltip = tooltip;
        return this;
    }

    @Override
    public void layout() {
        Theme t = theme();
        UiRenderer r = UiRenderer.INSTANCE;

        double logoW = r.textWidth("Gundi", LOGO_SIZE, UiFontWeight.SEMIBOLD);
        double versionW = r.textWidth(version, VERSION_SIZE, UiFontWeight.MEDIUM);
        double h = t.topBarHeight;
        UiScreen screen = screen();
        double screenW = screen != null ? screen.uiWidth() : 1000, room = screenW - TOP_MARGIN * 2;
        double moreW = more != null ? ICON + 6 + 2 : 0;

        // On narrow screens, drop the version, then the profile pill, then tighten the tabs.
        double tabPad = TAB_PAD_X, tabsW = 0, profileW = 0;
        for (int level = 0; level < 4; level++) {
            showVersion = level < 1;
            if (profile != null) profile.visible = level < 2;
            tabPad = level < 3 ? TAB_PAD_X : TAB_PAD_X / 2;

            tabsW = 0;
            for (Tab tab : tabs) {
                tab.width = r.textWidth(tab.name, t.bodySize, UiFontWeight.MEDIUM) + tabPad * 2;
                tabsW += tab.width;
            }
            profileW = profile != null && profile.visible ? profile.preferredWidth(r) + GAP : 0;
            double vw = showVersion ? 4 + versionW : 0;
            width = t.padding + logoW + vw + GAP * 2 + tabsW + GAP + profileW + moreW + ICON + t.padding * 1.5;
            if (width <= room) break;
        }
        height = h;
        if (!showVersion) versionW = -4; // cancels the gap after the logo below
        x = (screenW - width) / 2;
        y = TOP_MARGIN;

        double tx = x + t.padding + logoW + 4 + versionW + GAP * 2;
        for (Tab tab : tabs) {
            tab.bounds(tx, y + 3, tab.width, h - 6);
            tx += tab.width;
        }

        search.bounds(x + width - t.padding - ICON - 3, y + (h - ICON - 6) / 2, ICON + 6, ICON + 6);
        double right = search.x;
        if (more != null) {
            more.bounds(search.x - 2 - (ICON + 6), search.y, ICON + 6, ICON + 6);
            right = more.x;
        }
        if (profile != null && profile.visible) {
            double pw = profile.preferredWidth(r);
            profile.bounds(right - GAP + 3 - pw, y + 4, pw, h - 8);
        }

        // A page with no tab of its own (opened from the More menu) shows no highlight.
        Tab current = active >= 0 && active < tabs.size() ? tabs.get(active) : null;
        if (current != null) {
            pillX.set(current.x);
            pillW.set(current.width);
            if (!pillPlaced) {
                pillX.snap(current.x);
                pillW.snap(current.width);
                pillPlaced = true;
            }
        }

        super.layout();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        pillX.update(delta);
        pillW.update(delta);
        drop.update(delta);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();

        // Drops in from above; while the screen closes it rises back out.
        UiScreen screen = screen();
        double p = drop.get();
        if (screen != null && screen.state() == UiScreen.State.CLOSING) p = Math.min(p, screen.openProgress());
        r.pushTransform();
        r.translate(0, -(1 - p) * (height + TOP_MARGIN + 8));

        double rad = height / 2;
        if (!t.performanceMode) r.shadow(x, y, width, height, rad, t.shadowBlur, 0, t.shadowOffsetY, t.shadow);
        r.glass(x, y, width, height, rad, Color.WHITE);
        r.panelFill(x, y, width, height, rad, t.panelHeader);
        clear.set(t.sheenTop.r, t.sheenTop.g, t.sheenTop.b, 0);
        r.rect(x, y, width, height, rad, sheen.vertical(t.sheenTop, clear));
        r.outline(x, y, width, height, rad, t.borderWidth, t.border);

        // Logo and version
        double lh = r.lineHeight(LOGO_SIZE, UiFontWeight.SEMIBOLD);
        double lx = x + t.padding + 2;
        double logoW = r.textGradient("Gundi", lx, y + (height - lh) / 2, LOGO_SIZE, UiFontWeight.SEMIBOLD, t.accent2, t.accent);
        double vh = r.lineHeight(VERSION_SIZE, UiFontWeight.MEDIUM);
        if (showVersion) r.text(version, lx + logoW + 4, y + (height - lh) / 2 + lh - vh - 1, VERSION_SIZE, UiFontWeight.MEDIUM, t.textFaint);

        // Active tab highlight
        if (active >= 0 && active < tabs.size()) r.rect(pillX.get(), y + 3, pillW.get(), height - 6, (height - 6) / 2, t.rowEnabled);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popTransform();
    }

    @FunctionalInterface
    public interface TabAction {
        /** @return true to make this tab the active one */
        boolean run();
    }

    private class Tab extends Component {
        final String name;
        final int index;
        final TabAction action;

        Tab(String name, int index, TabAction action) {
            this.name = name;
            this.index = index;
            this.action = action;
            this.focusable = true;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            boolean isActive = index == active;

            if (!isActive && hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, height / 2, t.rowHover);
                r.popAlpha();
            }

            double th = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
            Color c = isActive || hovered ? t.text : t.textDim;
            double tw = r.textWidth(name, t.bodySize, UiFontWeight.MEDIUM);
            r.text(name, x + (width - tw) / 2, y + (height - th) / 2, t.bodySize, UiFontWeight.MEDIUM, c);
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
            if (contains(mx, my)) select();
        }

        @Override
        public boolean onKey(int key, int modifiers, boolean repeat) {
            if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
            select();
            return true;
        }

        private void select() {
            UiSounds.play(UiSounds.Sound.CLICK);
            if (action.run()) active = index;
        }
    }

    /** The active profile's name with a small arrow; opens the profile menu. */
    private static class ProfilePill extends Component {
        private static final double PAD = 8, CHEVRON = 8, MAX_NAME = 90;
        private static final String ELLIPSIS = "…";

        private final Supplier<String> label;
        private final MenuAction onClick;
        private String lastLabel, shown;

        ProfilePill(Supplier<String> label, MenuAction onClick) {
            this.label = label;
            this.onClick = onClick;
            this.focusable = true;
        }

        /** The label, cut short if it's long. Only re-measured when it changes. */
        private String shown(UiRenderer r) {
            String l = label.get();
            if (!l.equals(lastLabel)) {
                lastLabel = l;
                double size = theme().badgeSize + 1;
                String s = l;
                while (s.length() > 1 && r.textWidth(s + ELLIPSIS, size, UiFontWeight.MEDIUM) > MAX_NAME) s = s.substring(0, s.length() - 1);
                shown = s.equals(l) || r.textWidth(l, size, UiFontWeight.MEDIUM) <= MAX_NAME ? l : s + ELLIPSIS;
            }
            return shown;
        }

        double preferredWidth(UiRenderer r) {
            return PAD + r.textWidth(shown(r), theme().badgeSize + 1, UiFontWeight.MEDIUM) + 5 + CHEVRON + PAD - 2;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            double rad = height / 2;
            r.rect(x, y, width, height, rad, t.surface);
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, rad, t.rowHover);
                r.popAlpha();
            }
            r.outline(x, y, width, height, rad, t.borderWidth, hovered ? t.borderFocused : t.border);

            double size = t.badgeSize + 1;
            double lh = r.lineHeight(size, UiFontWeight.MEDIUM);
            double tw = r.text(shown(r), x + PAD, y + (height - lh) / 2, size, UiFontWeight.MEDIUM, hovered ? t.text : t.textDim);
            UiIcons.chevron(r, x + PAD + tw + 3, y + (height - CHEVRON) / 2, CHEVRON, 90, t.textFaint);
            if (focused) drawFocusRing(r, rad);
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
            if (contains(mx, my)) onClick.open(x, y + height + 6);
        }

        @Override
        public boolean onKey(int key, int modifiers, boolean repeat) {
            if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
            onClick.open(x, y + height + 6);
            return true;
        }
    }

    /** The round search button at the right end. */
    private static class SearchButton extends Component {
        private final Runnable action;

        SearchButton(Runnable action) {
            this.action = action;
            this.focusable = true;
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.circle(x + width / 2, y + height / 2, width / 2, t.rowHover);
                r.popAlpha();
            }
            UiIcons.search(r, x + 3, y + 3, width - 6, hovered ? t.text : t.textDim);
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
    }
}
