package com.gundi.client.ui.screens.hud;

import com.gundi.client.systems.hud.Hud;
import com.gundi.client.systems.hud.HudElement;
import com.gundi.client.systems.hud.HudElementInfo;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.ConfirmDialog;
import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.components.Toggle;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.settings.SettingsPopout;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static com.gundi.client.GundiClient.mc;

/**
 * The HUD tab: the HUD elements drawn live on the screen, to arrange and edit.
 *
 * <ul>
 *   <li>Click an element to select it (Shift or Ctrl adds to the selection), drag empty space to box-select.</li>
 *   <li>Drag to move. Elements snap to the screen's edges and center and line up with each other; hold Shift to
 *       move freely. Arrow keys nudge (Ctrl for 10 px).</li>
 *   <li>Double-click (or Enter) turns elements on and off; Delete removes them.</li>
 *   <li>Right-click an element for its settings, or empty space to add an element there.</li>
 * </ul>
 */
public class HudPage extends Page {
    private static final double TOOLBAR_GAP = 8, TOOLBAR_H = 28, TOOLBAR_PAD = 5, ITEM_GAP = 6, BUTTON_H = 18;
    private static final double OUTLINE_RADIUS = 3, TAG_H = 13, TAG_PAD = 5, TAG_GAP = 3, DRAG_THRESHOLD = 2;
    private static final long DOUBLE_CLICK_MS = 300;
    private static final String HINT = "Right-click to add  ·  Double-click toggles  ·  Del removes  ·  Hold Shift to move freely";

    private final Hud hud = Hud.get();
    private final List<HudElement> selection = new ArrayList<>();
    private final Map<HudElement, Overlay> overlays = new IdentityHashMap<>();
    private final HudSnap snap = new HudSnap();

    private final Canvas canvas = add(new Canvas());
    private final Toolbar toolbar = add(new Toolbar());
    private final SettingsPopout popout = add(new SettingsPopout());
    /** Stands in for the element whose settings are open, so the popout can sit beside it. */
    private final Component anchor = new Component();

    private double delta;

    public HudPage() {
        super(false);
    }

    @Override
    public void setActive(boolean active) {
        super.setActive(active);
        if (!active && popout.isOpen()) popout.close();
    }

    /** Esc: steps back a page in the popout, closes it, then clears the selection. */
    public boolean onEscape() {
        if (popout.back()) return true;
        if (popout.isOpen()) {
            popout.close();
            return true;
        }
        if (!selection.isEmpty()) {
            selection.clear();
            return true;
        }
        return false;
    }

    private double scale() {
        UiScreen s = screen();
        return s != null ? s.uiScale() : 1;
    }

    // Elements

    private boolean exists(HudElement e) {
        for (HudElement h : hud) if (h == e) return true;
        return false;
    }

    private int count() {
        int n = 0;
        for (HudElement ignored : hud) n++;
        return n;
    }

    /** The topmost element under a point given in UI units. */
    private HudElement elementAt(double mx, double my) {
        double s = scale(), fx = mx * s, fy = my * s;
        HudElement hit = null;
        for (HudElement e : hud) {
            if (fx >= e.getX() && fx <= e.getX() + e.getWidth() && fy >= e.getY() && fy <= e.getY() + e.getHeight()) hit = e;
        }
        return hit;
    }

    private void removeElements(List<HudElement> elements) {
        if (elements.isEmpty()) return;
        int n = elements.size();
        String name = elements.getFirst().info.title;

        for (HudElement e : new ArrayList<>(elements)) {
            if (popout.key() == e) popout.close();
            e.remove();
        }
        selection.removeAll(elements);

        if (n == 1) Toasts.show("Removed ", name);
        else Toasts.show("Removed ", n + " elements");
    }

    private void toggle(List<HudElement> elements) {
        for (HudElement e : elements) e.toggle();
        if (!elements.isEmpty()) UiSounds.toggle(elements.getFirst().isActive());
        if (elements.size() == 1) {
            HudElement e = elements.getFirst();
            Toasts.show("", e.info.title, e.isActive() ? " shown" : " hidden");
        }
    }

    private void add(HudElementInfo<?> info, HudElementInfo<?>.Preset preset, int fx, int fy) {
        if (preset != null) hud.add(preset, fx, fy);
        else hud.add(info, fx, fy);

        HudElement added = null;
        for (HudElement e : hud) added = e; // new elements go at the end
        selection.clear();
        if (added != null) selection.add(added);
        Toasts.show("Added ", preset != null ? preset.title : info.title);
    }

    private void openAddPanel(double atX, double atY, int fx, int fy) {
        UiScreen screen = screen();
        if (screen != null) screen.openLayer(new AddElementLayer(atX, atY, (info, preset) -> add(info, preset, fx, fy)));
    }

    private void openSettings(HudElement e) {
        SettingsPopout.Subject subject = new SettingsPopout.Subject(e, e.info.title, e.settings)
            .toggle(e::isActive, on -> {
                if (on != e.isActive()) e.toggle();
            })
            .extra(UiIcons::trash, "Remove this element", () -> removeElements(List.of(e)));

        placeAnchor(e);
        popout.show(subject, anchor, anchor, null);
    }

    private void openHudSettings() {
        SettingsPopout.Subject subject = new SettingsPopout.Subject(hud, "HUD", hud.settings)
            .toggle(() -> hud.active, on -> hud.active = on);
        popout.show(subject, toolbar.settings, toolbar.settings, null);
    }

    private void placeAnchor(HudElement e) {
        double s = scale();
        anchor.bounds(e.getX() / s, e.getY() / s, e.getWidth() / s, e.getHeight() / s);
    }

    // Frame

    @Override
    public void layout() {
        if (popout.key() instanceof HudElement e) {
            if (exists(e)) placeAnchor(e);
            else popout.close();
        }
        super.layout();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        this.delta = delta;

        selection.removeIf(e -> !exists(e));
        if (overlays.size() > count()) overlays.keySet().removeIf(e -> !exists(e));
    }

    private Overlay overlay(HudElement e) {
        return overlays.computeIfAbsent(e, k -> new Overlay());
    }

    /** Each element's hover and selection fades. */
    private static final class Overlay {
        final AnimatedFloat hover = AnimatedFloat.tween(theme().hoverTime, Easing.OUT_CUBIC, 0);
        final AnimatedFloat selected = AnimatedFloat.tween(theme().fadeTime, Easing.OUT_CUBIC, 0);
    }

    /** Fills the screen: draws the element outlines and handles the mouse and keys. */
    private class Canvas extends Component {
        private boolean dragging, moved, boxing;
        private double rawX, rawY, pressX, pressY, boxX, boxY, boxX2, boxY2;
        private HudElement pending, lastClicked;
        private long lastClickTime;
        private final List<HudElement> others = new ArrayList<>(), boxBase = new ArrayList<>();
        private final Color scratch = new Color(), scratch2 = new Color();

        Canvas() {
            focusable = true;
        }

        @Override
        public void layout() {
            UiScreen s = screen();
            if (s != null) bounds(0, 0, s.uiWidth(), s.uiHeight());
        }

        // Drawing

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            double s = scale();
            HudElement hovered = this.hovered && !dragging && !boxing ? elementAt(mouseX(), mouseY()) : null;

            for (HudElement e : hud) {
                Overlay o = overlay(e);
                o.hover.update(delta, e == hovered ? 1 : 0);
                o.selected.update(delta, selection.contains(e) ? 1 : 0);

                double ex = e.getX() / s, ey = e.getY() / s, ew = e.getWidth() / s, eh = e.getHeight() / s;
                double h = o.hover.get(), sel = o.selected.get();

                if (!e.isActive()) {
                    tint(scratch, t.danger, 0.14);
                    r.rect(ex, ey, ew, eh, OUTLINE_RADIUS, scratch);
                    tint(scratch, t.danger, 0.6);
                    r.outline(ex, ey, ew, eh, OUTLINE_RADIUS, t.borderWidth, scratch);
                } else {
                    r.outline(ex, ey, ew, eh, OUTLINE_RADIUS, t.borderWidth, t.border);
                }

                if (h > 0) {
                    r.pushAlpha(h);
                    r.rect(ex, ey, ew, eh, OUTLINE_RADIUS, t.rowHover);
                    r.outline(ex, ey, ew, eh, OUTLINE_RADIUS, t.borderWidth, t.textFaint);
                    r.popAlpha();
                }

                if (sel > 0) {
                    r.pushAlpha(sel);
                    r.rect(ex, ey, ew, eh, OUTLINE_RADIUS, t.rowEnabled);
                    r.outline(ex, ey, ew, eh, OUTLINE_RADIUS, t.focusRingWidth, t.accent2);
                    r.popAlpha();
                }

                double tag = Math.max(h, sel);
                if (tag > 0.01) drawTag(r, t, e, ex, ey, eh, tag);
            }

            if (boxing) {
                double x1 = Math.min(boxX, boxX2), y1 = Math.min(boxY, boxY2);
                double w = Math.abs(boxX2 - boxX), hh = Math.abs(boxY2 - boxY);
                tint(scratch2, t.accent, 0.12);
                r.rect(x1, y1, w, hh, 2, scratch2);
                tint(scratch2, t.accent2, 0.7);
                r.outline(x1, y1, w, hh, 2, t.borderWidth, scratch2);
            }

            UiScreen screen = screen();
            if (screen != null) snap.render(r, delta, s, screen.uiWidth(), screen.uiHeight());
        }

        /** A small name tag above the element (below it if there's no room above). */
        private void drawTag(UiRenderer r, Theme t, HudElement e, double ex, double ey, double eh, double alpha) {
            String name = e.info.title;
            double tw = r.textWidth(name, t.badgeSize, UiFontWeight.MEDIUM) + TAG_PAD * 2;
            double ty = ey - TAG_GAP - TAG_H;
            if (ty < 2) ty = ey + eh + TAG_GAP;

            r.pushAlpha(alpha);
            r.rect(ex, ty, tw, TAG_H, TAG_H / 2, e.isActive() ? t.accent : t.danger);
            r.text(name, ex + TAG_PAD, ty + (TAG_H - r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM)) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.text);
            r.popAlpha();
        }

        private void tint(Color out, Color base, double alpha) {
            out.set(base.r, base.g, base.b, (int) (255 * alpha));
        }

        private double mouseX() {
            UiScreen s = screen();
            return s != null ? s.mouseX() : -1;
        }

        private double mouseY() {
            UiScreen s = screen();
            return s != null ? s.mouseY() : -1;
        }

        // Mouse

        @Override
        public CursorStyle cursor() {
            return elementAt(mouseX(), mouseY()) != null ? CursorStyle.Click : CursorStyle.Default;
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) return true;
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

            HudElement hit = elementAt(mx, my);
            boolean add = modifierHeld();
            long now = System.currentTimeMillis();

            if (hit != null && hit == lastClicked && now - lastClickTime < DOUBLE_CLICK_MS) {
                lastClicked = null;
                toggle(List.of(hit));
                return true;
            }
            lastClicked = hit;
            lastClickTime = now;
            pressX = mx;
            pressY = my;
            moved = false;
            pending = null;

            if (hit != null) {
                if (add) {
                    if (!selection.remove(hit)) selection.add(hit);
                } else if (!selection.contains(hit)) {
                    selection.clear();
                    selection.add(hit);
                } else {
                    pending = hit; // a click (no drag) on part of a selection selects just that one
                }

                dragging = !selection.isEmpty();
                others.clear();
                for (HudElement e : hud) if (!selection.contains(e)) others.add(e);
                int[] box = selectionBounds();
                rawX = box[0];
                rawY = box[1];
            } else {
                boxing = true;
                boxX = boxX2 = mx;
                boxY = boxY2 = my;
                boxBase.clear();
                if (add) boxBase.addAll(selection);
                else selection.clear();
            }
            return true;
        }

        @Override
        public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
            if (Math.hypot(mx - pressX, my - pressY) > DRAG_THRESHOLD) moved = true;
            UiScreen screen = screen();
            if (screen == null) return;
            double s = scale();

            if (dragging && moved && !selection.isEmpty()) {
                rawX += dx * s;
                rawY += dy * s;
                int[] box = selectionBounds();
                double sw = screen.uiWidth() * s, sh = screen.uiHeight() * s;
                snap.snap(rawX, rawY, box[2], box[3], others, sw, sh, hud.border.get(), hud.snappingRange.get(), shiftHeld());

                int mx2 = (int) Math.round(snap.x() - box[0]), my2 = (int) Math.round(snap.y() - box[1]);
                if (mx2 != 0 || my2 != 0) for (HudElement e : selection) e.move(mx2, my2);
            }

            if (boxing) {
                boxX2 = mx;
                boxY2 = my;
                double x1 = Math.min(boxX, boxX2) * s, x2 = Math.max(boxX, boxX2) * s;
                double y1 = Math.min(boxY, boxY2) * s, y2 = Math.max(boxY, boxY2) * s;

                selection.clear();
                selection.addAll(boxBase);
                for (HudElement e : hud) {
                    boolean hit = e.getX() <= x2 && e.getX() + e.getWidth() >= x1 && e.getY() <= y2 && e.getY() + e.getHeight() >= y1;
                    if (hit && !selection.contains(e)) selection.add(e);
                }
            }
        }

        @Override
        public void onMouseUp(double mx, double my, int button) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                if (!contains(mx, my)) return;
                HudElement hit = elementAt(mx, my);
                if (hit != null) {
                    selection.clear();
                    selection.add(hit);
                    openSettings(hit);
                } else {
                    double s = scale();
                    openAddPanel(mx, my, (int) (mx * s), (int) (my * s));
                }
                return;
            }

            if (dragging && !moved && pending != null) {
                selection.clear();
                selection.add(pending);
            }
            pending = null;
            dragging = false;
            boxing = false;
            snap.end();
        }

        /** x, y, width, height of everything selected, in framebuffer pixels. */
        private int[] selectionBounds() {
            int x1 = Integer.MAX_VALUE, y1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, y2 = Integer.MIN_VALUE;
            for (HudElement e : selection) {
                x1 = Math.min(x1, e.getX());
                y1 = Math.min(y1, e.getY());
                x2 = Math.max(x2, e.getX() + e.getWidth());
                y2 = Math.max(y2, e.getY() + e.getHeight());
            }
            return new int[] {x1, y1, x2 - x1, y2 - y1};
        }

        // Keys

        @Override
        public boolean onKey(int key, int mods, boolean repeat) {
            boolean ctrl = (mods & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
            int step = ctrl ? 10 : 1;

            switch (key) {
                case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> {
                    if (!repeat) removeElements(new ArrayList<>(selection));
                    return true;
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (!repeat) toggle(selection);
                    return true;
                }
                case GLFW.GLFW_KEY_A -> {
                    if (!ctrl) return false;
                    selection.clear();
                    for (HudElement e : hud) selection.add(e);
                    return true;
                }
                case GLFW.GLFW_KEY_LEFT -> nudge(-step, 0);
                case GLFW.GLFW_KEY_RIGHT -> nudge(step, 0);
                case GLFW.GLFW_KEY_UP -> nudge(0, -step);
                case GLFW.GLFW_KEY_DOWN -> nudge(0, step);
                default -> {
                    return false;
                }
            }
            return true;
        }

        private void nudge(int dx, int dy) {
            for (HudElement e : selection) e.move(dx, dy);
        }
    }

    private static boolean modifierHeld() {
        return shiftHeld() || keyHeld(GLFW.GLFW_KEY_LEFT_CONTROL) || keyHeld(GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    private static boolean shiftHeld() {
        return keyHeld(GLFW.GLFW_KEY_LEFT_SHIFT) || keyHeld(GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private static boolean keyHeld(int key) {
        return GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
    }

    /** The glass bar under the top bar: add an element, the HUD's on/off switch, its settings and reset. */
    private class Toolbar extends Panel {
        final Button addButton, settings, reset;
        final Toggle enabled;
        private static final String LABEL = "HUD";
        private static final String[] ADD_LABELS = {"Add element", "Add"};

        Toolbar() {
            radius = TOOLBAR_H / 2;

            addButton = add(new Button("Add element", this::addFromToolbar));
            addButton.primary = true;
            addButton.tooltip = "Add a HUD element in the middle of the screen (or right-click where you want it)";

            enabled = add(new Toggle(() -> hud.active, on -> hud.active = on));
            enabled.tooltip = "Show the HUD in game";

            settings = add(new Button("Settings", HudPage.this::openHudSettings));
            settings.tooltip = "Text scale, colors, snapping and other HUD settings";

            reset = add(new Button("Reset", () -> {
                UiScreen screen = screen();
                if (screen == null) return;
                screen.openLayer(new ConfirmDialog("Reset the HUD?", "This puts back the default elements and removes the rest.", "Reset", () -> {
                    selection.clear();
                    popout.close();
                    hud.resetToDefaultElements();
                    Toasts.show("HUD reset to ", "default");
                }));
            }));
            reset.tooltip = "Go back to the default HUD elements";
        }

        /** Opens the add panel under the button; the new element goes in the middle of the screen. */
        private void addFromToolbar() {
            UiScreen screen = screen();
            if (screen == null) return;
            double s = scale();
            int cx = (int) (screen.uiWidth() * s / 2), cy = (int) (screen.uiHeight() * s / 2);
            openAddPanel(addButton.x, y + height + 6, cx, cy);
        }

        @Override
        public void layout() {
            Theme t = theme();
            UiRenderer r = UiRenderer.INSTANCE;
            UiScreen screen = screen();
            double sw = screen != null ? screen.uiWidth() : 400;

            // A shorter label for the add button when the screen is narrow.
            double lw = r.textWidth(LABEL, t.bodySize, UiFontWeight.MEDIUM), aw = 0, stw = 0, rw = 0;
            for (String label : ADD_LABELS) {
                addButton.text = label;
                aw = addButton.preferredWidth();
                stw = settings.preferredWidth();
                rw = reset.preferredWidth();
                width = TOOLBAR_PAD * 2 + aw + ITEM_GAP * 2 + lw + 6 + Toggle.WIDTH + ITEM_GAP * 2 + stw + ITEM_GAP + rw;
                if (width <= sw - 16) break;
            }
            height = TOOLBAR_H;
            x = (sw - width) / 2;
            y = 8 + t.topBarHeight + TOOLBAR_GAP;

            double by = y + (height - BUTTON_H) / 2, cx = x + TOOLBAR_PAD;
            addButton.bounds(cx, by, aw, BUTTON_H);
            cx += aw + ITEM_GAP * 2 + lw + 6;
            enabled.bounds(cx, y + (height - Toggle.HEIGHT) / 2, Toggle.WIDTH, Toggle.HEIGHT);
            cx += Toggle.WIDTH + ITEM_GAP * 2;
            settings.bounds(cx, by, stw, BUTTON_H);
            cx += stw + ITEM_GAP;
            reset.bounds(cx, by, rw, BUTTON_H);

            super.layout();
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
            r.text(LABEL, enabled.x - 6 - r.textWidth(LABEL, t.bodySize, UiFontWeight.MEDIUM), y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, t.textDim);

            double hw = r.textWidth(HINT, t.badgeSize, UiFontWeight.REGULAR);
            UiScreen screen = screen();
            double sw = screen != null ? screen.uiWidth() : width;
            if (hw <= sw - 16) r.text(HINT, (sw - hw) / 2, y + height + 6, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
        }
    }
}
