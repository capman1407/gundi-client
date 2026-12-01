package com.gundi.client.ui.screens;

import com.gundi.client.GundiClient;
import com.gundi.client.events.gundi.ModuleBindChangedEvent;
import com.gundi.client.settings.Setting;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.modules.Category;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.profiles.Profile;
import com.gundi.client.systems.profiles.Profiles;
import com.gundi.client.ui.anim.AnimSpeed;
import com.gundi.client.ui.anim.Timeline;
import com.gundi.client.ui.components.CategoryWindow;
import com.gundi.client.ui.components.ContextMenu;
import com.gundi.client.ui.components.ModuleRow;
import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.components.TopBar;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.features.BackgroundEffects;
import com.gundi.client.ui.features.FitLayout;
import com.gundi.client.ui.features.LayoutManager;
import com.gundi.client.ui.features.ProfileActions;
import com.gundi.client.ui.features.SnapManager;
import com.gundi.client.ui.features.search.SearchLayer;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.screens.configs.ConfigsPage;
import com.gundi.client.ui.screens.more.MacrosPage;
import com.gundi.client.ui.screens.more.MorePages;
import com.gundi.client.ui.screens.more.PanelPage;
import com.gundi.client.pathing.PathManagers;
import com.gundi.client.ui.screens.hud.HudPage;
import com.gundi.client.ui.screens.themes.ThemesPage;
import com.gundi.client.ui.settings.SettingsPopout;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.misc.Keybind;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The GUI v2 ClickGUI: a top bar, one floating window per category (plus favorites), and background effects.
 * Right-click empty space for layout tools and quick settings. Ctrl+F (or the search button) opens search.
 * The Configs tab swaps the windows for the profile list. Opened with the GUI key (Right Shift by default).
 */
public class ClickGuiScreen extends UiScreen implements CategoryWindow.Host, SearchLayer.Host {
    private static final double ARRANGE_MARGIN = 12, ARRANGE_GAP = 10, ARRANGE_TOP_GAP = 14, ARRANGE_BOTTOM = 8;
    private static final String[] BACKGROUND_NAMES = {"None", "Gradient", "Particles"};
    private static final double[] SPEEDS = {1, 2, 0, 0.5};
    private static final int TAB_MODULES = 0, TAB_HUD = 1, TAB_THEMES = 2, TAB_CONFIGS = 3;
    // Pages from the More menu (no tab of their own).
    private static final int PAGE_SETTINGS = 4, PAGE_FRIENDS = 5, PAGE_MACROS = 6, PAGE_PATHS = 7;
    private static final String NO_PROFILE = "No profile";

    private final List<CategoryWindow> windows = new ArrayList<>();
    private final SnapManager snapper = new SnapManager();
    private final BackgroundEffects background = new BackgroundEffects();
    private final Timeline cascade = new Timeline();
    private Page modulesPage;
    private HudPage hudPage;
    private ThemesPage themesPage;
    private ConfigsPage configsPage;
    private PanelPage settingsPage, friendsPage, pathsPage;
    private MacrosPage macrosPage;
    private Page[] pages;
    private boolean forcingHud, savedHudHidden;
    private TopBar topBar;
    private Guides guides;
    private SettingsPopout popout;
    private double frameDelta;
    private boolean started;
    /** The layout the windows are using (see {@link LayoutManager}) and the window width it was picked for. */
    private String layoutKey;
    private double layoutWidth;

    public ClickGuiScreen() {
        super("Gundi ClickGUI");
    }

    // What to show once the screen has opened (from commands).
    private int startTab = TAB_MODULES;
    private Module startModule;

    /** A ClickGUI that opens on the Client settings page. */
    public static ClickGuiScreen openingClientSettings() {
        ClickGuiScreen screen = new ClickGuiScreen();
        screen.startTab = PAGE_SETTINGS;
        return screen;
    }

    /** A ClickGUI that opens on the HUD tab. */
    public static ClickGuiScreen openingHud() {
        ClickGuiScreen screen = new ClickGuiScreen();
        screen.startTab = TAB_HUD;
        return screen;
    }

    /** A ClickGUI that opens with a module's settings popout showing. */
    public static ClickGuiScreen openingSettings(Module module) {
        ClickGuiScreen screen = new ClickGuiScreen();
        screen.startModule = module;
        return screen;
    }

    @Override
    protected void build(Component root) {
        modulesPage = root.add(new Page(true));
        modulesPage.add(new Backdrop());

        for (Category category : Modules.loopCategories()) {
            List<Module> modules = new ArrayList<>();
            for (Module m : Modules.get().getGroup(category)) {
                if (!isHidden(m)) modules.add(m);
            }
            if (!modules.isEmpty()) windows.add(modulesPage.add(new CategoryWindow(category.name, category.name, modules, this, this::openSettings)));
        }

        List<Module> favorites = new ArrayList<>();
        for (Module m : Modules.get().getAll()) if (m.favorite) favorites.add(m);
        if (!favorites.isEmpty()) windows.add(modulesPage.add(new CategoryWindow("Favorites", "Favorites", favorites, this, this::openSettings)));

        popout = modulesPage.add(new SettingsPopout());
        guides = modulesPage.add(new Guides());

        hudPage = root.add(new HudPage());
        themesPage = root.add(new ThemesPage());
        configsPage = root.add(new ConfigsPage());
        Runnable leave = () -> showPage(TAB_MODULES);
        settingsPage = root.add(new PanelPage(MorePages::clientSettings, MorePages.PANEL_WIDTH, leave));
        friendsPage = root.add(new PanelPage(MorePages::friends, MorePages.PANEL_WIDTH, leave));
        macrosPage = root.add(new MacrosPage(leave));
        pathsPage = root.add(new PanelPage(MorePages::pathManager, MorePages.PANEL_WIDTH, leave));
        pages = new Page[] {modulesPage, hudPage, themesPage, configsPage, settingsPage, friendsPage, macrosPage, pathsPage};

        topBar = root.add(new TopBar(this::openSearch));
        topBar.tab("Modules", () -> showPage(TAB_MODULES))
            .tab("HUD", () -> showPage(TAB_HUD))
            .tab("Themes", () -> showPage(TAB_THEMES))
            .tab("Configs", () -> showPage(TAB_CONFIGS))
            .profileSwitcher(ClickGuiScreen::profileLabel, this::openProfileMenu)
            .moreMenu("More: client settings, friends, macros…", this::openMoreMenu);

        // Windows pop in one after another.
        cascade.stagger(windows.size(), theme().staggerGap, i -> windows.get(i).show());
    }

    private static boolean isHidden(Module m) {
        return Config.get().hiddenModules.get().contains(m);
    }

    @Override
    protected void onFrame(double delta) {
        frameDelta = delta;
        cascade.update(delta);

        // A clicked window moves to the front of the list; the popout, guides and top bar must stay above all windows.
        popout.bringToFront();
        guides.bringToFront();
        topBar.bringToFront();

        updateLayout();

        if (!started) {
            started = true;
            if (startTab != TAB_MODULES) showPage(startTab);
            if (startModule != null) openSettings(startModule, null);
        }

        updateFit(delta);

        // The HUD tab shows the game's HUD (hotbar, chat) for lining elements up with it.
        if (isEditingHud()) {
            if (!forcingHud) {
                forcingHud = true;
                savedHudHidden = client.options.hudHidden;
            }
            client.options.hudHidden = false;
        } else if (forcingHud) {
            forcingHud = false;
            client.options.hudHidden = savedHudHidden;
        }
    }

    @Override
    protected void renderBackground(UiRenderer r, double w, double h) {
        // On the HUD tab the background fades away so you see the game and HUD as they really are.
        double hidden = hudPage != null ? hudPage.shown() : 0;
        if (hidden >= 1) return;
        r.pushAlpha(1 - hidden);
        background.render(r, frameDelta, w, h, mouseX(), mouseY());
        r.popAlpha();
    }

    // Pages

    /** Switches to a tab's page (they crossfade). Always returns true, so the tab becomes the active one. */
    private boolean showPage(int tab) {
        for (int i = 0; i < pages.length; i++) pages[i].setActive(i == tab);
        topBar.setActive(tab);
        if (tab != TAB_MODULES && popout.isOpen()) popout.close();
        return true;
    }

    /** True while the HUD tab is showing; the HUD then counts as being edited. */
    public boolean isEditingHud() {
        return hudPage != null && hudPage.isActive() && state() != State.CLOSED;
    }

    // Layout tools

    /**
     * Switches to the layout for the current screen size and Descriptions setting when either (or the window width)
     * changes, arranging it if it's new. Windows that have no place yet are placed either way.
     */
    private void updateLayout() {
        Theme t = theme();
        String key = LayoutManager.key(uiWidth(), uiHeight(), t.showDescriptions);
        double width = baseWidth(t);
        if (key.equals(layoutKey) && width == layoutWidth) return;

        layoutKey = key;
        layoutWidth = width;
        arrange(LayoutManager.use(key, width));
    }

    /** The theme's window width for the current Descriptions setting. */
    private static double baseWidth(Theme t) {
        return t.showDescriptions ? t.windowWidthWithDescription : t.windowWidth;
    }

    /**
     * Auto-arrange: windows left to right under the top bar, wrapping into rows. Each row gets the height its tallest
     * window needs; if they don't all fit, short rows keep theirs and the tall rows share what's left (their windows
     * scroll). With Descriptions on, windows narrow (never below the normal width) until they take no more rows than
     * without. With {@code all} false, only windows that have no place yet are placed.
     */
    private void arrange(boolean all) {
        Theme t = theme();
        double screenW = uiWidth(), screenH = uiHeight();
        double top = 8 + t.topBarHeight + ARRANGE_TOP_GAP;

        double narrow = all ? narrowWidth(t, screenW) : LayoutManager.narrowWidth();
        double base = baseWidth(t);
        if (t.showDescriptions && !Double.isNaN(narrow)) base = Math.min(base, narrow);

        List<List<CategoryWindow>> rows = rows(base, screenW);
        double[] heights = rowHeights(rows, screenH - top - ARRANGE_BOTTOM - ARRANGE_GAP * Math.max(0, rows.size() - 1));

        double y = top;
        for (int i = 0; i < rows.size(); i++) {
            double x = ARRANGE_MARGIN;
            for (CategoryWindow w : rows.get(i)) {
                if (all || !w.isPlaced()) w.place(x, y, heights[i]);
                x += w.widthFor(base) + ARRANGE_GAP;
            }
            y += heights[i] + ARRANGE_GAP;
        }

        if (all) LayoutManager.arranged(baseWidth(t), narrow);
        else LayoutManager.save();
    }

    /**
     * With Descriptions on: the widest window width, down to the normal one, at which the windows take no more rows
     * than they would without descriptions. NaN when they don't need narrowing.
     */
    private double narrowWidth(Theme t, double screenW) {
        if (!t.showDescriptions || t.windowWidthWithDescription <= t.windowWidth) return Double.NaN;

        int target = rows(t.windowWidth, screenW).size();
        if (rows(t.windowWidthWithDescription, screenW).size() <= target) return Double.NaN;

        for (double w = Math.ceil(t.windowWidthWithDescription) - 1; w > t.windowWidth; w--) {
            if (rows(w, screenW).size() <= target) return w;
        }
        return t.windowWidth;
    }

    /** The windows packed left to right into rows, each {@code base} wide (or more if one of its rows needs it). */
    private List<List<CategoryWindow>> rows(double base, double screenW) {
        List<List<CategoryWindow>> rows = new ArrayList<>();
        List<CategoryWindow> row = new ArrayList<>();
        double x = ARRANGE_MARGIN, right = screenW - ARRANGE_MARGIN;

        for (CategoryWindow w : windows) {
            double ww = w.widthFor(base);
            if (!row.isEmpty() && x + ww > right) {
                rows.add(row);
                row = new ArrayList<>();
                x = ARRANGE_MARGIN;
            }
            row.add(w);
            x += ww + ARRANGE_GAP;
        }

        if (!row.isEmpty()) rows.add(row);
        return rows;
    }

    /**
     * How tall each row may be within {@code room}: what its tallest window needs. If that's too much, rows needing
     * less than an even share keep what they need and the rest split what's left evenly.
     */
    private static double[] rowHeights(List<List<CategoryWindow>> rows, double room) {
        int n = rows.size();
        double[] need = new double[n], heights = new double[n];
        Integer[] order = new Integer[n];

        for (int i = 0; i < n; i++) {
            for (CategoryWindow w : rows.get(i)) need[i] = Math.max(need[i], w.fullHeight());
            order[i] = i;
        }

        Arrays.sort(order, Comparator.comparingDouble(i -> need[i]));
        double left = Math.max(0, room);
        for (int k = 0; k < n; k++) {
            int i = order[k];
            heights[i] = Math.min(need[i], left / (n - k));
            left -= heights[i];
        }

        return heights;
    }

    // The "fit all" view (theme.fitAllModules): windows are re-fitted whenever what they need changes.

    private static final double FIT_BOTTOM = 8, FIT_RECHECK = 1;
    private boolean fitting;
    private long fitSignature;
    private double fitTimer;

    private void updateFit(double delta) {
        Theme t = theme();
        if (!t.fitAllModules) {
            if (fitting) {
                fitting = false;
                for (CategoryWindow w : windows) w.clearFit();
            }
            return;
        }

        // Re-fit when the screen, the relevant theme values or which windows are open change, and now and then
        // (a new keybind can make a row wider).
        long sig = fitSignature(t);
        fitTimer += delta;
        if (fitting && sig == fitSignature && fitTimer < FIT_RECHECK) return;

        fitting = true;
        fitSignature = sig;
        fitTimer = 0;
        double top = 8 + t.topBarHeight + ARRANGE_TOP_GAP;
        FitLayout.apply(windows, ARRANGE_MARGIN, top, uiWidth() - ARRANGE_MARGIN * 2, uiHeight() - top - FIT_BOTTOM, ARRANGE_GAP);
    }

    private static long mix(long h, double v) {
        return h * 31 + Double.hashCode(v);
    }

    private long fitSignature(Theme t) {
        long h = Double.hashCode(uiWidth()) * 31L + Double.hashCode(uiHeight());
        h = mix(mix(mix(mix(mix(h, t.rowHeight), t.rowHeightWithDescription), t.windowWidth), t.windowWidthWithDescription), t.moduleSize);
        h = mix(mix(mix(mix(mix(h, t.badgeSize), t.descriptionSize), t.headerHeight), t.padding), t.topBarHeight);
        h = h * 31 + (t.showDescriptions ? 1 : 0) + (t.showKeybinds ? 2 : 0);
        for (CategoryWindow w : windows) h = h * 31 + (w.isExpanded() ? 1 : 0);
        return h;
    }

    private void setAllExpanded(boolean expanded) {
        for (CategoryWindow w : windows) w.setExpanded(expanded);
    }

    private void openContextMenu(double x, double y) {
        Theme t = theme();
        ContextMenu menu = new ContextMenu(x, y)
            .action("Search…", this::openSearch)
            .separator()
            .action("Auto-arrange", () -> arrange(true))
            .action("Reset positions", () -> {
                LayoutManager.resetPositions();
                arrange(true);
            })
            .action("Collapse all", () -> setAllExpanded(false))
            .action("Expand all", () -> setAllExpanded(true))
            .separator()
            .action("Save layout", LayoutManager::saveAsNewPreset);

        for (String name : LayoutManager.presetNames()) {
            menu.deletable("Load " + name, () -> LayoutManager.loadPreset(name), () -> LayoutManager.deletePreset(name));
        }

        menu.separator()
            .toggle("Descriptions", () -> onOff(t.showDescriptions), () -> {
                t.showDescriptions = !t.showDescriptions;
                saveTheme();
            })
            .toggle("Keybind badges", () -> onOff(t.showKeybinds), () -> {
                t.showKeybinds = !t.showKeybinds;
                saveTheme();
            })
            .toggle("Category icons", () -> onOff(t.categoryIcons), () -> {
                t.categoryIcons = !t.categoryIcons;
                saveTheme();
            })
            .toggle("Module lists", () -> t.fitAllModules ? "Fit all" : "Scroll", () -> {
                t.fitAllModules = !t.fitAllModules;
                saveTheme();
            })
            .toggle("Window snapping", () -> onOff(t.windowSnapping), () -> {
                t.windowSnapping = !t.windowSnapping;
                saveTheme();
            })
            .toggle("Background", () -> BACKGROUND_NAMES[Math.floorMod(t.backgroundEffect, BACKGROUND_NAMES.length)], () -> {
                t.backgroundEffect = (t.backgroundEffect + 1) % BACKGROUND_NAMES.length;
                saveTheme();
            })
            .toggle("Animation speed", ClickGuiScreen::speedLabel, () -> {
                int i = 0;
                while (i < SPEEDS.length && SPEEDS[i] != t.animationSpeed) i++;
                t.animationSpeed = SPEEDS[(i + 1) % SPEEDS.length];
                saveTheme();
            })
            .toggle("Performance mode", () -> onOff(t.performanceMode), () -> {
                t.performanceMode = !t.performanceMode;
                saveTheme();
            });

        openLayer(menu);
    }

    private static void saveTheme() {
        ThemeManager.apply();
        ThemeManager.save();
    }

    private static String onOff(boolean value) {
        return value ? "On" : "Off";
    }

    private static String speedLabel() {
        if (AnimSpeed.isOff()) return "Off";
        double s = AnimSpeed.get();
        return (s == Math.floor(s) ? String.valueOf((int) s) : String.valueOf(s)) + "×";
    }

    // Profiles

    private static String profileLabel() {
        Profile p = ProfileActions.active();
        return p != null ? p.name.get() : NO_PROFILE;
    }

    /** The quick switcher in the top bar: load any profile, save the active one, or go to the Configs tab. */
    private void openProfileMenu(double x, double y) {
        ContextMenu menu = new ContextMenu(x, y);
        Profile active = ProfileActions.active();

        for (Profile p : Profiles.get()) {
            String name = p.name.get();
            menu.action(p == active ? name + " (active)" : "Load " + name, () -> {
                ProfileActions.load(p);
                Toasts.show("Loaded ", name);
            });
        }
        if (!Profiles.get().isEmpty()) menu.separator();

        if (active != null) {
            String name = active.name.get();
            menu.action("Save to " + name, () -> {
                ProfileActions.save(active);
                Toasts.show("Saved ", name);
            });
        }
        menu.action("Save as new", () -> {
            Profile p = ProfileActions.saveAsNew();
            Toasts.show("Saved as ", p.name.get());
        });
        menu.action("Manage configs…", () -> showPage(TAB_CONFIGS));

        openLayer(menu);
    }

    // The More menu: pages with no tab of their own.

    private void openMoreMenu(double x, double y) {
        ContextMenu menu = new ContextMenu(x, y)
            .action("Client settings", () -> showPage(PAGE_SETTINGS))
            .action("Friends", () -> showPage(PAGE_FRIENDS))
            .action("Macros", () -> showPage(PAGE_MACROS));
        if (MorePages.hasPathManager()) menu.action(PathManagers.get().getName(), () -> showPage(PAGE_PATHS));
        openLayer(menu);
    }

    // Search

    private void openSearch() {
        Layer top = topLayer();
        if (top instanceof SearchLayer) return;
        if (top != null) top.close();
        openLayer(new SearchLayer(this));
    }

    @Override
    public List<Module> searchableModules() {
        List<Module> list = new ArrayList<>();
        for (Module m : Modules.get().getAll()) if (!isHidden(m)) list.add(m);
        return list;
    }

    /** The module's row in its category's window (or, failing that, any window that has it). */
    private ModuleRow findRow(Module module, CategoryWindow[] windowOut) {
        CategoryWindow fallback = null;
        ModuleRow fallbackRow = null;

        for (CategoryWindow w : windows) {
            ModuleRow row = w.rowFor(module);
            if (row == null) continue;
            if (w.id.equals(module.category.name)) {
                windowOut[0] = w;
                return row;
            }
            if (fallback == null) {
                fallback = w;
                fallbackRow = row;
            }
        }

        windowOut[0] = fallback;
        return fallbackRow;
    }

    @Override
    public void reveal(Module module) {
        showPage(TAB_MODULES);
        CategoryWindow[] window = new CategoryWindow[1];
        ModuleRow row = findRow(module, window);
        if (row != null) window[0].reveal(row);
    }

    @Override
    public void openSettings(Module module, Setting<?> setting) {
        showPage(TAB_MODULES);
        CategoryWindow[] window = new CategoryWindow[1];
        ModuleRow row = findRow(module, window);
        if (row == null) return;

        window[0].reveal(row);
        popout.open(row, window[0], setting);
    }

    private void openSettings(ModuleRow row) {
        Component c = row.parent();
        while (c != null && !(c instanceof CategoryWindow)) c = c.parent();
        if (c instanceof CategoryWindow window) popout.show(row, window);
    }

    @Override
    protected boolean onEscape() {
        if (hudPage.isActive()) return hudPage.onEscape();
        if (macrosPage.isActive()) return macrosPage.onEscape();
        for (PanelPage page : new PanelPage[] {settingsPage, friendsPage, pathsPage}) {
            if (page.isActive()) return page.onEscape();
        }
        if (popout.back()) return true;
        if (!popout.isOpen()) return false;
        popout.close();
        return true;
    }

    // Host

    @Override
    public List<CategoryWindow> windows() {
        return windows;
    }

    @Override
    public SnapManager snapper() {
        return snapper;
    }

    @Override
    public boolean shiftHeld() {
        long handle = client.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    // Binding (a module waits for a key after a middle-click on its row)

    @EventHandler
    private void onBindChanged(ModuleBindChangedEvent event) {
        Module m = event.module;
        if (m.keybind.isSet()) {
            Toasts.show("Bound ", m.title, " to ", m.keybind.toString());
            UiSounds.play(UiSounds.Sound.BIND_SET);
        }
        else Toasts.show("Removed the bind from ", m.title);
    }

    private void cancelBinding() {
        Module m = Modules.get().getModuleToBind();
        Modules.get().setModuleToBind(null);
        if (m != null) Toasts.show("Stopped binding ", m.title);
    }

    // Input

    @Override
    public void close() {
        // The GUI key mustn't close the GUI while it's being pressed to set a bind.
        if (Modules.get().isBinding()) return;
        ThemeManager.saveIfDirty(0);
        super.close();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();

        // While a module waits for a bind, keys belong to the binding (Modules binds on release).
        // Esc cancels and Backspace/Delete unbinds, here on press so the release finds nothing waiting.
        if (Modules.get().isBinding()) {
            Module m = Modules.get().getModuleToBind();
            if (key == GLFW.GLFW_KEY_ESCAPE) cancelBinding();
            else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
                Modules.get().setModuleToBind(null);
                m.keybind.set(Keybind.none());
                GundiClient.EVENT_BUS.post(ModuleBindChangedEvent.get(m));
            }
            return true;
        }

        // Ctrl+F opens search, unless you're typing in a field.
        boolean ctrl = (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        boolean typing = focused() != null && focused().wantsTextInput();
        if (key == GLFW.GLFW_KEY_F && ctrl && !typing) {
            openSearch();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        // Left and right clicks can't be binds; they cancel. Other buttons are bound by Modules on release.
        if (Modules.get().isBinding()) {
            int b = click.button();
            if (b == GLFW.GLFW_MOUSE_BUTTON_LEFT || b == GLFW.GLFW_MOUSE_BUTTON_RIGHT) cancelBinding();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    /** Fills the screen behind the windows; right-clicking it opens the context menu. */
    private class Backdrop extends Component {
        @Override
        public void layout() {
            UiScreen s = ClickGuiScreen.this;
            bounds(0, 0, s.uiWidth(), s.uiHeight());
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            // Clicking empty space closes the settings popout; right-clicking opens the menu.
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && popout.isOpen()) {
                popout.close();
                return true;
            }
            if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;
            openContextMenu(mx, my);
            return true;
        }
    }

    /** Snap guide lines, drawn above the windows. */
    private class Guides extends Component {
        @Override
        protected void draw(UiRenderer r) {
            snapper.renderGuides(r, frameDelta, uiWidth(), uiHeight());
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }
}
