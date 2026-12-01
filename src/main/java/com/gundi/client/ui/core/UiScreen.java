package com.gundi.client.ui.core;

import com.gundi.client.GundiClient;
import com.gundi.client.ui.anim.AnimSpeed;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.misc.input.GuiKeyEvents;
import com.gundi.client.utils.misc.input.Input;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * A GUI v2 screen. It owns a tree of {@link Component}s and any open {@link Layer}s, routes input to them, and
 * runs an open/close lifecycle so close animations finish before the screen really closes.
 *
 * <p>Every Gundi screen extends this, and the rest of the client checks for it: the render hook
 * ({@code GameRendererMixin} calls {@link #renderCustom}), blur, GUI Move, HUD hiding and keybind blocking.
 */
public abstract class UiScreen extends Screen {
    public enum State { OPENING, OPEN, CLOSING, CLOSED }

    /** The screen to go back to when this one closes; null goes back to the game. */
    public Screen parent;
    private boolean subscribed;
    // A close that finishes mid-frame switches screens after the frame, not in the middle of drawing.
    private boolean rendering, closeQueued;

    private static final int MAX_KEY = GLFW.GLFW_KEY_LAST + 1;

    /** Normal content. */
    protected final Component ui = new Component.Root(this);
    /** Popups, dropdowns and popouts, above {@link #ui}. */
    private final Component layerRoot = new Component.Root(this);

    private State state = State.OPENING;
    private final Tween lifecycle = new Tween(0);
    private boolean built;

    private double mouseX = -1, mouseY = -1;
    private Component pressedTarget, focusedTarget;
    private int pressedButton = -1;
    private final List<Component> hoveredChain = new ArrayList<>();
    private final List<Component> focusables = new ArrayList<>();
    private final boolean[] keysDown = new boolean[MAX_KEY];
    private final Tooltips tooltips = new Tooltips();
    private CursorStyle cursor = CursorStyle.Default;

    protected UiScreen(String title) {
        super(Text.literal(title));
        parent = GundiClient.mc.currentScreen;

        // Opened from a chat command: closing should go back to the game, not to the chat box.
        if (parent instanceof ChatScreen) parent = null;
    }

    /** Builds the component tree into {@link #ui}. Called once, when the screen first opens. */
    protected abstract void build(Component root);

    /** Called when the close animation starts. */
    protected void onCloseStart() {}

    /** Called once per frame before layout and drawing, with the frame time in seconds. */
    protected void onFrame(double delta) {}

    /** Esc pressed with no text field focused and no layer open. Return true if you closed something yourself. */
    protected boolean onEscape() {
        return false;
    }

    @Override
    protected void init() {
        super.init();

        // Subscribed while shown, so screens can have @EventHandler methods.
        if (!subscribed) {
            GundiClient.EVENT_BUS.subscribe(this);
            subscribed = true;
        }

        if (!built) {
            built = true;
            build(ui);
            lifecycle.start(1, theme().openTime, Easing.OUT_CUBIC);
            if (parent == null && playsOpenSound()) UiSounds.play(UiSounds.Sound.OPEN);
        }
    }

    /** Whether opening this screen on its own (no parent) plays the open sound. */
    protected boolean playsOpenSound() {
        return true;
    }

    // Lifecycle

    public State state() {
        return state;
    }

    /** 0 to 1 while opening, 1 while open, back to 0 while closing. Use it to drive open/close animations. */
    public double openProgress() {
        return lifecycle.get();
    }

    @Override
    public void close() {
        if (state == State.CLOSING || state == State.CLOSED) return;
        if (!shouldCloseOnEsc()) return;

        if (parent == null) UiSounds.play(UiSounds.Sound.CLOSE);

        // Going back to a parent screen, or animations off: close right away.
        if (parent != null || AnimSpeed.isOff()) {
            finishClose();
            return;
        }

        state = State.CLOSING;
        lifecycle.start(0, theme().closeTime, Easing.IN_CUBIC);
        focus(null);
        onCloseStart();
    }

    private void finishClose() {
        state = State.CLOSED;
        Input.setCursorStyle(CursorStyle.Default);
        if (rendering) closeQueued = true;
        else client.setScreen(parent);
    }

    /** Called when another screen replaces this one (a child screen opening, or closing). */
    @Override
    public void removed() {
        if (subscribed) {
            GundiClient.EVENT_BUS.unsubscribe(this);
            subscribed = false;
        }
        GuiKeyEvents.canUseKeys = true;
        Input.setCursorStyle(CursorStyle.Default);
        cursor = CursorStyle.Default;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Vanilla's panorama on the menus; nothing in a world (no vanilla blur or dimming: we draw our own). */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (client.world == null) renderPanoramaBackground(context, deltaTicks);
    }

    // Layers

    public <T extends Layer> T openLayer(T layer) {
        layerRoot.add(layer);
        return layer;
    }

    /** The topmost layer that isn't closing, or null. */
    public Layer topLayer() {
        List<Component> layers = layerRoot.children();
        for (int i = layers.size() - 1; i >= 0; i--) {
            if (layers.get(i) instanceof Layer layer && !layer.isClosing()) return layer;
        }
        return null;
    }

    // Size

    /**
     * Framebuffer pixels per UI unit. Comes from the theme's own GUI scale setting, not Minecraft's GUI scale
     * (which only changes the vanilla HUD).
     */
    public double uiScale() {
        if (scale <= 0) scale = wantedScale();
        return scale;
    }

    private double scale;

    private static double wantedScale() {
        double s = theme().guiScale;
        return Double.isFinite(s) ? Math.max(0.5, Math.min(6, s)) : 2;
    }

    /** Picks up a changed scale setting, but not mid-drag, so dragging the scale slider doesn't fight the resize. */
    private void updateScale() {
        double wanted = wantedScale();
        if (wanted == uiScale() || pressedTarget != null) return;
        double k = scale / wanted;
        if (mouseX >= 0) mouseX *= k;
        if (mouseY >= 0) mouseY *= k;
        scale = wanted;
    }

    public double uiWidth() {
        return client.getWindow().getFramebufferWidth() / uiScale();
    }

    public double uiHeight() {
        return client.getWindow().getFramebufferHeight() / uiScale();
    }

    /** The mouse position in UI units (negative before the mouse first moves). */
    public double mouseX() {
        return mouseX;
    }

    public double mouseY() {
        return mouseY;
    }

    /** Minecraft's scaled mouse coordinates to UI units. */
    private double toUi(double scaled) {
        return scaled * client.getWindow().getScaleFactor() / uiScale();
    }

    protected static Theme theme() {
        return ThemeManager.get();
    }

    // Rendering

    /** Draws the screen. Called by {@code GameRendererMixin} after vanilla's GUI pass, every frame. */
    public void renderCustom(DrawContext context, int mx, int my, float delta) {
        if (state != State.CLOSED) {
            rendering = true;
            try {
                renderFrame(delta);
            } finally {
                rendering = false;
            }
        }

        if (closeQueued) {
            closeQueued = false;
            client.setScreen(parent);
        }
    }

    private void renderFrame(float delta) {
        double dt = delta / 20.0;
        tick(dt);
        if (state == State.CLOSED) return;
        onFrame(dt);
        updateScale();

        double w = uiWidth(), h = uiHeight();

        ui.bounds(0, 0, w, h);
        layerRoot.bounds(0, 0, w, h);
        ui.layout();
        for (Component layer : layerRoot.children()) {
            layer.bounds(0, 0, w, h);
            layer.layout();
        }

        updateHover();
        tooltips.update(dt, hoveredChain.isEmpty() ? null : hoveredChain.get(0), pressedTarget != null);

        // Text fields block module keybinds while focused.
        GuiKeyEvents.canUseKeys = focusedTarget == null || !focusedTarget.wantsTextInput();

        Utils.unscaledProjection();
        UiRenderer r = UiRenderer.INSTANCE;
        // The blur ramps up with the open animation (and back down when closing).
        int blur = blurStrength();
        r.begin(uiScale(), blur > 0 ? Math.max(1, (int) Math.ceil(blur * openProgress())) : 0);
        r.pushAlpha(openProgress());

        renderBackground(r, w, h);
        r.flush();

        ui.render(r, dt);
        r.flush();

        for (Component c : layerRoot.children()) {
            ((Layer) c).renderLayer(r, dt);
            r.flush();
        }

        tooltips.render(r, mouseX, mouseY, w, h);
        Toasts.render(r, w, h);

        r.popAlpha();
        r.end();
        Utils.scaledProjection();
    }

    /** How strongly glass blurs what's behind it; 0 for no blur. The default is the theme's. */
    protected int blurStrength() {
        return theme().effectiveBlur();
    }

    /** Draws behind everything. The default dims the screen. */
    protected void renderBackground(UiRenderer r, double w, double h) {
        r.rect(0, 0, w, h, 0, theme().screenDim);
    }

    private void tick(double dt) {
        lifecycle.update(dt);
        Toasts.tick(dt);

        if (state == State.OPENING && lifecycle.isDone()) state = State.OPEN;
        if (state == State.CLOSING && lifecycle.isDone()) {
            finishClose();
            return;
        }

        // Finished layers go away; drop references to anything no longer on this screen.
        List<Component> layers = layerRoot.children();
        for (int i = layers.size() - 1; i >= 0; i--) {
            Layer layer = (Layer) layers.get(i);
            layer.tick(dt);
            if (layer.isGone()) {
                layerRoot.remove(layer);
                if (layer.onClosed != null) layer.onClosed.run();
            }
        }

        if (focusedTarget != null && focusedTarget.screen() != this) focus(null);
        if (pressedTarget != null && pressedTarget.screen() != this) {
            pressedTarget.setPressed(false);
            pressedTarget = null;
        }
    }

    private void updateHover() {
        Component target = state == State.CLOSING ? null : hitTest(mouseX, mouseY);

        for (Component c : hoveredChain) c.setHovered(false);
        hoveredChain.clear();

        for (Component c = target; c != null; c = c.parent) {
            c.setHovered(true);
            hoveredChain.add(c);
        }

        CursorStyle wanted = target != null && target.enabled ? target.cursor() : CursorStyle.Default;
        if (wanted != cursor) {
            cursor = wanted;
            Input.setCursorStyle(wanted);
        }
    }

    /** Layers first (topmost first), then normal content. A modal layer hides everything below it. */
    private Component hitTest(double mx, double my) {
        List<Component> layers = layerRoot.children();

        for (int i = layers.size() - 1; i >= 0; i--) {
            Layer layer = (Layer) layers.get(i);
            if (layer.isClosing()) continue;

            Component hit = layer.hitTest(mx, my);
            if (hit != null) return hit;
        }

        return ui.hitTest(mx, my);
    }

    // Focus

    /** Gives keyboard focus to a component, or clears it with null. */
    public void focus(Component c) {
        if (c == focusedTarget) return;
        if (focusedTarget != null) focusedTarget.setFocused(false);
        focusedTarget = c;
        if (c != null) c.setFocused(true);
    }

    /** Whether focus rings show: only after moving focus with the keyboard (Tab), not after a click. */
    public boolean focusVisible() {
        return focusVisible;
    }

    private boolean focusVisible;

    public Component focused() {
        return focusedTarget;
    }

    private void cycleFocus(boolean backwards) {
        Layer top = topLayer();
        focusables.clear();
        collectFocusables(top != null ? top : ui);
        if (focusables.isEmpty()) return;

        int index = focusables.indexOf(focusedTarget);
        int next = index == -1 ? (backwards ? focusables.size() - 1 : 0)
            : Math.floorMod(index + (backwards ? -1 : 1), focusables.size());
        focusVisible = true;
        focus(focusables.get(next));
    }

    private void collectFocusables(Component c) {
        if (!c.visible) return;
        if (c.focusable && c.enabled) focusables.add(c);
        for (Component child : c.children()) collectFocusables(child);
    }

    // Input. Minecraft gives scaled coordinates; we work in UI units.

    @Override
    public void mouseMoved(double x, double y) {
        double mx = toUi(x), my = toUi(y);
        double dx = mouseX < 0 ? 0 : mx - mouseX, dy = mouseY < 0 ? 0 : my - mouseY;
        mouseX = mx;
        mouseY = my;

        if (pressedTarget != null) pressedTarget.onMouseDrag(mx, my, dx, dy, pressedButton);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (state == State.CLOSING || state == State.CLOSED) return true;

        double mx = toUi(click.x()), my = toUi(click.y());
        mouseX = mx;
        mouseY = my;
        int button = click.button();

        // A click outside the top layer's content closes it (and does nothing else).
        Layer top = topLayer();
        if (top != null && !top.hitsContent(mx, my)) {
            if (top.closeOnOutsideClick) {
                top.close();
                return true;
            }
            if (top.modal) return true;
        }

        Component target = hitTest(mx, my);

        for (Component c = target; c != null; c = c.parent) {
            if (c.enabled && c.onMouseDown(mx, my, button)) {
                pressedTarget = c;
                pressedButton = button;
                c.setPressed(true);
                break;
            }
        }

        // Clicking something focusable focuses it; clicking anywhere else clears focus. Mouse focus shows no ring.
        focusVisible = false;
        Component f = target;
        while (f != null && !(f.focusable && f.enabled)) f = f.parent;
        focus(f);

        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        double mx = toUi(click.x()), my = toUi(click.y());

        if (pressedTarget != null && click.button() == pressedButton) {
            Component c = pressedTarget;
            pressedTarget = null;
            pressedButton = -1;
            c.setPressed(false);
            c.onMouseUp(mx, my, click.button());
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        double mx = toUi(x), my = toUi(y);

        for (Component c = hitTest(mx, my); c != null; c = c.parent) {
            if (c.enabled && c.onScroll(mx, my, vertical)) break;
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key(), mods = input.modifiers();
        boolean repeat = key >= 0 && key < MAX_KEY && keysDown[key];
        if (key >= 0 && key < MAX_KEY) keysDown[key] = true;

        if (state == State.CLOSING || state == State.CLOSED) return true;

        if (focusedTarget != null && focusedTarget.onKey(key, mods, repeat)) return true;
        if (repeat) return true;

        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                // Esc unfocuses a text field first, then closes the top layer, then the screen.
                Layer top = topLayer();
                if (focusedTarget != null && focusedTarget.wantsTextInput()) focus(null);
                else if (top != null) top.close();
                else if (!onEscape()) close();
                return true;
            }
            case GLFW.GLFW_KEY_TAB -> {
                cycleFocus((mods & GLFW.GLFW_MOD_SHIFT) != 0);
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        int key = input.key();
        if (key >= 0 && key < MAX_KEY) keysDown[key] = false;
        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focusedTarget != null) return focusedTarget.onChar(input.codepoint(), input.modifiers());
        return false;
    }
}
