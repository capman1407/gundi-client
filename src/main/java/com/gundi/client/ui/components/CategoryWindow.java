package com.gundi.client.ui.components;

import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.features.LayoutManager;
import com.gundi.client.ui.features.SnapManager;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;

/**
 * A floating window listing one category's modules. Drag it by the header (it snaps to other windows and a grid;
 * hold Shift to drag freely), click the header to collapse or expand it. Its position and state are saved.
 */
public class CategoryWindow extends Component {
    private static final double ICON = 13, BOTTOM_PAD = 4, SCREEN_MARGIN = 8, MIN_BODY = 60, DRAG_THRESHOLD = 3;
    private static final double OPEN_SCALE = 0.92, GLOW_RADIUS = 46, GLOW_ALPHA = 0.10, ROW_APPEAR_TIME = 0.18;
    private static final double REVEAL_MARGIN = 4;

    /** What the window needs from its screen. */
    public interface Host {
        List<CategoryWindow> windows();
        SnapManager snapper();
        boolean shiftHeld();
    }

    public final String id;
    private final String title;
    private final Host host;
    private final ScrollView list = add(new ScrollView());
    private final String moduleCount;

    private final AnimatedFloat expand;
    private final AnimatedFloat appear = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);
    private final AnimatedFloat glowX = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);
    private final AnimatedFloat glowY = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);
    private final AnimatedFloat glowAlpha;
    private double expandElapsed = Double.MAX_VALUE;

    private boolean dragging, dragMoved;
    private double rawX, rawY, pressX, pressY;

    private final Paint sheen = new Paint();
    private final Color clear = new Color(), glowColor = new Color();

    public CategoryWindow(String id, String title, List<Module> modules, Host host, Consumer<ModuleRow> openSettings) {
        this.id = id;
        this.title = title;
        this.host = host;
        this.moduleCount = String.valueOf(modules.size());

        Theme t = theme();
        expand = AnimatedFloat.spring(SpringConfig.SOFT, isExpanded() ? 1 : 0);
        glowAlpha = AnimatedFloat.tween(t.hoverTime * 2, Easing.OUT_CUBIC, 0);

        list.spacing = 0;
        list.padding = 2;
        for (Module m : modules) list.add(new ModuleRow(m, openSettings));
    }

    /** Starts the open animation (the screen staggers these). */
    public void show() {
        appear.set(1);
    }

    public boolean isPlaced() {
        return LayoutManager.isPlaced(id);
    }

    /** Auto-arrange puts the window at (x, y), at most {@code maxHeight} tall (NaN for no limit). */
    public void place(double x, double y, double maxHeight) {
        LayoutManager.Position p = LayoutManager.position(id);
        p.x = x;
        p.y = y;
        p.maxHeight = maxHeight;
    }

    public void setExpanded(boolean expanded) {
        if (isExpanded() == expanded) return;
        LayoutManager.setExpanded(id, expanded);
        if (expanded) expandElapsed = 0;
    }

    public boolean isExpanded() {
        return LayoutManager.isExpanded(id);
    }

    /** This window's row for {@code module}, or null. */
    public ModuleRow rowFor(Module module) {
        for (Component c : list.children()) {
            if (c instanceof ModuleRow row && row.module == module) return row;
        }
        return null;
    }

    private ModuleRow revealing;

    /** Expands the window, brings it to the front, scrolls the row into view and flashes it. */
    public void reveal(ModuleRow row) {
        setExpanded(true);
        bringToFront();
        revealing = row;
        row.flash();
    }

    // The "fit all" view: the screen places and sizes the window so every module shows without scrolling.
    private boolean fit;
    private double fitX, fitY, fitDensity = 1;
    private int fitColumns = 1;

    /** Puts the window at (x, y) with its modules in {@code columns} columns, rows scaled by {@code density}. */
    public void setFit(double x, double y, int columns, double density) {
        fit = true;
        fitX = x;
        fitY = y;
        fitColumns = Math.max(1, columns);
        fitDensity = density;
    }

    /** Back to the normal view: saved position, one scrolling column. */
    public void clearFit() {
        fit = false;
        fitColumns = 1;
        fitDensity = 1;
    }

    public int moduleCount() {
        return list.children().size();
    }

    /** Width of one column of rows at a density: the theme's width (scaled), or more if a row needs it. */
    public double columnWidth(double density) {
        Theme t = theme();
        double w = (t.showDescriptions ? t.windowWidthWithDescription : t.windowWidth) * density;
        for (Component c : list.children()) {
            ModuleRow row = (ModuleRow) c;
            double old = row.density;
            row.density = density;
            w = Math.max(w, row.preferredWidth());
            row.density = old;
        }
        return Math.ceil(w);
    }

    /** The tallest row's height at a density. */
    public double rowHeight(double density) {
        double h = 0;
        for (Component c : list.children()) {
            ModuleRow row = (ModuleRow) c;
            double old = row.density;
            row.density = density;
            h = Math.max(h, row.rowHeight());
            row.density = old;
        }
        return h;
    }

    /** Space a window takes besides its rows: the header, list padding and the bottom gap. */
    public double chromeHeight() {
        return theme().headerHeight + list.padding * 2 + BOTTOM_PAD;
    }

    /** Width the window wants: the theme's width (narrowed if the layout says so), or more if a row needs it. */
    public double preferredWidth() {
        Theme t = theme();
        double base = t.showDescriptions ? t.windowWidthWithDescription : t.windowWidth;
        double narrow = LayoutManager.narrowWidth();
        if (t.showDescriptions && !Double.isNaN(narrow)) base = Math.min(base, narrow);
        return widthFor(base);
    }

    /** Width with {@code base} as the theme's width: that, or more if a row needs it. */
    public double widthFor(double base) {
        return Math.ceil(Math.max(base, minWidth()));
    }

    /** The widest row at full size: the window is never narrower. */
    public double minWidth() {
        double w = 0;
        for (Component c : list.children()) {
            ModuleRow row = (ModuleRow) c;
            double old = row.density;
            row.density = 1;
            w = Math.max(w, row.preferredWidth());
            row.density = old;
        }
        return w;
    }

    /** Height with every row showing, at full size: what the window needs to show its whole list without scrolling. */
    public double fullHeight() {
        double content = list.padding * 2;
        for (Component c : list.children()) {
            ModuleRow row = (ModuleRow) c;
            double old = row.density;
            row.density = 1;
            content += row.rowHeight();
            row.density = old;
        }
        return theme().headerHeight + content + BOTTOM_PAD;
    }

    // Layout

    @Override
    public void layout() {
        Theme t = theme();
        UiScreen screen = screen();
        double screenH = screen != null ? screen.uiHeight() : 1000;

        for (Component c : list.children()) ((ModuleRow) c).density = fit ? fitDensity : 1;
        list.columns = fit ? fitColumns : 1;

        LayoutManager.Position position = LayoutManager.position(id);
        width = fit ? columnWidth(fitDensity) * fitColumns : preferredWidth();
        if (fit) {
            x = fitX;
            y = fitY;
        } else if (!dragging && !Double.isNaN(position.x)) {
            // Keep the header on screen, even if the saved position says otherwise (the save is untouched).
            double screenW = screen != null ? screen.uiWidth() : 1000;
            x = Math.max(0, Math.min(position.x, screenW - width));
            y = Math.max(0, Math.min(position.y, screenH - t.headerHeight));
        }

        double content = list.padding * 2;
        if (fit) {
            int perColumn = (moduleCount() + fitColumns - 1) / fitColumns;
            content += perColumn * rowHeight(fitDensity);
        } else {
            for (Component c : list.children()) content += ((ModuleRow) c).rowHeight();
        }

        double maxBody = Math.max(MIN_BODY, screenH - y - t.headerHeight - SCREEN_MARGIN);
        // Auto-arrange limits the height so rows don't overlap. The limit stays when the window is dragged.
        if (!fit && !Double.isNaN(position.maxHeight)) maxBody = Math.min(maxBody, Math.max(0, position.maxHeight - t.headerHeight - BOTTOM_PAD));
        double bodyH = Math.min(content, maxBody) + BOTTOM_PAD;

        list.bounds(x, y + t.headerHeight, width, bodyH - BOTTOM_PAD);
        list.visible = expand.get() > 0.01;
        // The list sits just above the window's bottom edge; the same radius, shifted up, stays inside the window's curve.
        list.bottomRadius = t.windowRadius;
        height = t.headerHeight + bodyH * Math.max(0, expand.get());

        super.layout();

        if (revealing != null) {
            list.scrollToShow(revealing, REVEAL_MARGIN);
            revealing = null;
        }
    }

    @Override
    public Component hitTest(double mx, double my) {
        // Rows hidden by a collapse can't be clicked.
        if (!visible || !contains(mx, my)) return null;
        return super.hitTest(mx, my);
    }

    // Animation

    @Override
    protected void update(double delta) {
        super.update(delta);
        Theme t = theme();

        appear.update(delta);
        expand.update(delta, isExpanded() ? 1 : 0);
        expandElapsed += delta;

        // Rows fade and slide in one after another while expanding; they don't stagger when collapsing.
        int i = 0;
        for (Component c : list.children()) {
            ModuleRow row = (ModuleRow) c;
            if (!isExpanded()) row.appear = 1;
            else {
                double p = (expandElapsed - i * t.rowStagger) / ROW_APPEAR_TIME;
                row.appear = Easing.OUT_CUBIC.apply(Math.max(0, Math.min(1, p)));
            }
            i++;
        }

        // A soft glow follows the mouse inside the window.
        UiScreen screen = screen();
        boolean glow = hovered && t.cursorGlow && !t.performanceMode && screen != null;
        if (glow) {
            glowX.set(screen.mouseX());
            glowY.set(screen.mouseY());
            if (glowAlpha.get() == 0) {
                glowX.snap(screen.mouseX());
                glowY.snap(screen.mouseY());
            }
        }
        glowX.update(delta);
        glowY.update(delta);
        glowAlpha.update(delta, glow ? 1 : 0);
    }

    /** Open/close progress: the staggered pop-in, or the screen's close animation. */
    private double visibility() {
        UiScreen screen = screen();
        double p = appear.get();
        if (screen != null && screen.state() == UiScreen.State.CLOSING) p = Math.min(Math.max(p, 0), screen.openProgress());
        return p;
    }

    // Drawing

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double p = visibility();
        double rad = t.windowRadius;

        r.pushAlpha(Math.max(0, Math.min(1, p)));
        r.pushTransform();
        r.translate(0, -(1 - p) * t.windowSlide);
        r.scale(OPEN_SCALE + (1 - OPEN_SCALE) * p, x + width / 2, y);

        if (!t.performanceMode) r.shadow(x, y, width, height, rad, t.shadowBlur, 0, t.shadowOffsetY, t.shadow);
        r.glass(x, y, width, height, rad, Color.WHITE);
        r.panelFill(x, y, width, height, rad, t.panel);

        // Header: a slightly lighter strip with a faint sheen. It's a plain strip clipped to the window's own rounded
        // shape, so its corners always match the window's, however round (a separately rounded strip only 24 tall
        // can't have corners rounder than 12).
        double hh = t.headerHeight;
        boolean open = expand.get() > 0.01;
        r.pushClip(x, y, width, height, rad);
        r.rect(x, y, width, Math.min(hh, height), 0, sheen.solid(t.panelHeader));
        clear.set(t.sheenTop.r, t.sheenTop.g, t.sheenTop.b, 0);
        r.rect(x, y, width, Math.min(hh, height), 0, sheen.vertical(t.sheenTop, clear));
        r.popClip();

        double cx = x + t.padding;
        if (t.categoryIcons) {
            UiIcons.category(r, id, cx, y + (hh - ICON) / 2, ICON, t.accent2);
            cx += ICON + 6;
        }

        double th = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
        double titleW = r.text(title, cx, y + (hh - th) / 2, t.titleSize, UiFontWeight.SEMIBOLD, t.text);

        String count = moduleCount;
        double ch = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
        r.text(count, cx + titleW + 5, y + (hh - ch) / 2 + 1, t.badgeSize, UiFontWeight.MEDIUM, t.textFaint);

        // Chevron turns from pointing right (collapsed) to down (expanded).
        double chev = 11;
        UiIcons.chevron(r, x + width - t.padding - chev + 2, y + (hh - chev) / 2, chev, 90 * expand.get(), t.textDim);

        if (open) {
            r.pushAlpha(Math.min(1, expand.get() * 2));
            r.rect(x + t.padding / 2, y + hh - 1, width - t.padding, 1, 0, t.border);
            r.popAlpha();
        }

        // Rows are clipped to the window so the collapse animation cuts them cleanly. The bottom corners follow the
        // window's (as rounded as the window's shape allows).
        double bottomRad = Math.min(rad, Math.min(width, height) / 2);
        r.pushClip(x, y + hh, width, Math.max(0, height - hh), 0, 0, bottomRad, bottomRad);

        double ga = glowAlpha.get();
        if (ga > 0) {
            Color a = t.accent2;
            glowColor.set(a.r, a.g, a.b, (int) (255 * GLOW_ALPHA * ga));
            r.shadow(glowX.get() - GLOW_RADIUS / 2, glowY.get() - GLOW_RADIUS / 2, GLOW_RADIUS, GLOW_RADIUS, GLOW_RADIUS / 2, GLOW_RADIUS, 0, 0, glowColor);
        }
    }

    @Override
    protected void drawOver(UiRenderer r) {
        Theme t = theme();
        r.popClip();

        // The border goes on last so row highlights never cover it.
        r.outline(x, y, width, height, t.windowRadius, t.borderWidth, t.border);

        r.popTransform();
        r.popAlpha();

        // Windows overlap, so each one is drawn completely before the next.
        r.flush();
    }

    // Input

    private boolean inHeader(double my) {
        return my < y + theme().headerHeight;
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        bringToFront();
        if (!inHeader(my)) return true; // empty body space: swallow so it doesn't reach the background

        // In the fit-all view windows are placed automatically: clicking the header just collapses or expands.
        if (fit && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            setExpanded(!isExpanded());
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = true;
            dragMoved = false;
            rawX = x;
            rawY = y;
            pressX = mx;
            pressY = my;
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            setExpanded(!isExpanded());
            return true;
        }

        return false;
    }

    @Override
    public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
        if (!dragging) return;

        rawX += dx;
        rawY += dy;
        if (Math.hypot(mx - pressX, my - pressY) > DRAG_THRESHOLD) dragMoved = true;
        if (!dragMoved) return;

        UiScreen screen = screen();
        if (screen == null) return;

        boolean free = !theme().windowSnapping || host.shiftHeld();
        SnapManager snap = host.snapper();
        snap.snap(this, rawX, rawY, host.windows(), screen.uiWidth(), screen.uiHeight(), free);
        x = snap.x();
        y = snap.y();
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        if (!dragging) return;
        dragging = false;
        host.snapper().endDrag();

        if (dragMoved) {
            LayoutManager.moved(id, x, y);
        } else if (inHeader(my)) {
            setExpanded(!isExpanded());
        }
    }
}
