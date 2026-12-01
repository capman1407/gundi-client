package com.gundi.client.ui.core;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.misc.CursorStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The base of every GUI v2 element. Bounds are absolute, in UI units, and set by the parent's {@link #layout()}.
 *
 * <p>Each frame the screen calls {@link #render(UiRenderer, double)}, which runs {@link #update(double)},
 * {@link #draw(UiRenderer)}, the children, then {@link #drawOver(UiRenderer)}.
 *
 * <p>Input: the screen finds the topmost component under the mouse with {@link #hitTest(double, double)} and offers
 * the event to it first, then to each parent in turn until one returns true. Whoever takes a mouse-down also
 * gets the drag and mouse-up events, even if the mouse leaves it.
 */
public class Component {
    public double x, y, width, height;

    public boolean visible = true;
    public boolean enabled = true;
    /** Whether Tab can move keyboard focus here. */
    public boolean focusable;
    /** Shown after the mouse rests on this for a moment. */
    public String tooltip;

    protected Component parent;
    private final List<Component> children = new ArrayList<>();
    private final List<Component> childrenView = Collections.unmodifiableList(children);

    /** True while the mouse is over this or one of its children, and nothing on top covers it. */
    protected boolean hovered;
    /** True from mouse-down on this until mouse-up. */
    protected boolean pressed;
    protected boolean focused;

    /** Eases from 0 to 1 while hovered. Components use it for fades. */
    protected final AnimatedFloat hover;

    public Component() {
        hover = AnimatedFloat.tween(theme().hoverTime, Easing.OUT_CUBIC, 0);
    }

    // Tree

    public <T extends Component> T add(T child) {
        if (child.parent != null) child.parent.remove(child);
        child.parent = this;
        children.add(child);
        return child;
    }

    public void remove(Component child) {
        if (children.remove(child)) child.parent = null;
    }

    public void clear() {
        for (Component child : children) child.parent = null;
        children.clear();
    }

    public List<Component> children() {
        return childrenView;
    }

    public Component parent() {
        return parent;
    }

    /** Moves this to the end of its parent's children, so it draws on top and gets input first. */
    public void bringToFront() {
        if (parent == null) return;
        parent.children.remove(this);
        parent.children.add(this);
    }

    // Layout

    public Component bounds(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        return this;
    }

    /** Positions the children. The default lays out each child's own children; override to place them. */
    public void layout() {
        for (Component child : children) child.layout();
    }

    // Rendering

    public final void render(UiRenderer r, double delta) {
        if (!visible) return;

        update(delta);
        draw(r);
        for (int i = 0; i < children.size(); i++) children.get(i).render(r, delta);
        drawOver(r);
    }

    /** Advances animations. Always call super. */
    protected void update(double delta) {
        hover.update(delta, hovered && enabled ? 1 : 0);
    }

    /** Draws this component, before its children. */
    protected void draw(UiRenderer r) {}

    /** Draws on top of the children. */
    protected void drawOver(UiRenderer r) {}

    /** The theme's focus ring around this component. Call from draw or drawOver when focused. */
    protected void drawFocusRing(UiRenderer r, double radius) {
        UiScreen screen = screen();
        if (screen != null && !screen.focusVisible()) return;

        Theme t = theme();
        double g = t.focusRingWidth + 1;
        r.outline(x - g, y - g, width + g * 2, height + g * 2, radius + g, t.focusRingWidth, t.borderFocused);
    }

    // Hit testing

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    /** The topmost visible component under the point, or null. Containers that clip override this. */
    public Component hitTest(double mx, double my) {
        if (!visible || !contains(mx, my)) return null;

        for (int i = children.size() - 1; i >= 0; i--) {
            Component hit = children.get(i).hitTest(mx, my);
            if (hit != null) return hit;
        }

        return blocksMouse() ? this : null;
    }

    /** Whether this catches the mouse itself (true) or lets it through to what's behind (false). */
    protected boolean blocksMouse() {
        return true;
    }

    /** The mouse cursor to show while hovering this. */
    public CursorStyle cursor() {
        return CursorStyle.Default;
    }

    // Events. Return true when handled; unhandled events go to the parent.

    public boolean onMouseDown(double mx, double my, int button) {
        return false;
    }

    public void onMouseUp(double mx, double my, int button) {}

    /** Sent to whatever took the mouse-down, while the button is held. */
    public void onMouseDrag(double mx, double my, double dx, double dy, int button) {}

    public boolean onScroll(double mx, double my, double amount) {
        return false;
    }

    /** Keys go to the focused component first. {@code repeat} is true for held-key repeats. */
    public boolean onKey(int key, int modifiers, boolean repeat) {
        return false;
    }

    public boolean onChar(int codepoint, int modifiers) {
        return false;
    }

    protected void onFocusChanged(boolean focused) {}

    /** Whether this takes typed text while focused. Module keybinds are blocked while it does. */
    public boolean wantsTextInput() {
        return false;
    }

    // State, set by the screen

    void setHovered(boolean hovered) {
        this.hovered = hovered;
    }

    void setPressed(boolean pressed) {
        this.pressed = pressed;
    }

    void setFocused(boolean focused) {
        if (this.focused == focused) return;
        this.focused = focused;
        onFocusChanged(focused);
    }

    public boolean isHovered() {
        return hovered;
    }

    public boolean isPressed() {
        return pressed;
    }

    public boolean isFocused() {
        return focused;
    }

    /** Asks the screen to give this keyboard focus. */
    public void requestFocus() {
        UiScreen screen = screen();
        if (screen != null) screen.focus(this);
    }

    /** The screen this component is on, or null if it isn't attached. */
    public UiScreen screen() {
        Component c = this;
        while (c.parent != null) c = c.parent;
        return c instanceof Root root ? root.screen : null;
    }

    protected static Theme theme() {
        return ThemeManager.get();
    }

    /** The top of every component tree; knows its screen. */
    static class Root extends Component {
        final UiScreen screen;

        Root(UiScreen screen) {
            this.screen = screen;
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }
}
