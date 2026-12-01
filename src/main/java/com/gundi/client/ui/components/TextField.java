package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedColor;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

import static com.gundi.client.GundiClient.mc;

/**
 * A one-line text field: blinking cursor, mouse and Shift+arrow selection, Ctrl word jumps, Ctrl+A/C/X/V, and
 * horizontal scrolling for long text. The outline turns accent-colored while it has focus. Enter (or clicking
 * away) commits; module keybinds are blocked while it's focused.
 */
public class TextField extends Component {
    public static final double HEIGHT = 18;
    private static final double PAD = 6, BLINK_SPEED = 6, SELECTION_ALPHA = 0.45;

    /** Which characters may be typed. */
    @FunctionalInterface
    public interface Filter {
        boolean accept(String current, char c);

        Filter ANY = (s, c) -> true;
        Filter DECIMAL = (s, c) -> Character.isDigit(c) || c == '.' || c == '-';
        Filter INTEGER = (s, c) -> Character.isDigit(c) || c == '-';
    }

    private final StringBuilder text = new StringBuilder();
    public String placeholder = "";
    public Filter filter = Filter.ANY;
    public int maxLength = 256;
    /** Text size; 0 uses the theme's default. */
    public double fontSize;
    /** Off to draw just the text and cursor, with no box (for fields that sit inside their own panel). */
    public boolean boxed = true;
    /** Runs after every edit. */
    public Consumer<String> onChange;
    /** Runs on Enter or when focus leaves. */
    public Consumer<String> onCommit;

    private int cursor, anchor;
    private double scroll;
    private double blink;
    private boolean selectingWithMouse;

    private final AnimatedColor outline;
    private final Color selection = new Color();

    public TextField(String initial) {
        text.append(initial == null ? "" : initial);
        cursor = anchor = text.length();
        this.focusable = true;
        this.height = HEIGHT;
        outline = new AnimatedColor(theme().border, theme().fadeTime, Easing.OUT_CUBIC);
    }

    public String getText() {
        return text.toString();
    }

    /** Replaces the text without running callbacks, and puts the cursor at the end. */
    public void setText(String value) {
        text.setLength(0);
        text.append(value);
        cursor = anchor = text.length();
    }

    public void selectAll() {
        anchor = 0;
        cursor = text.length();
    }

    @Override
    public boolean wantsTextInput() {
        return focused;
    }

    @Override
    protected void onFocusChanged(boolean focused) {
        blink = 0;
        if (!focused) {
            anchor = cursor;
            if (onCommit != null) onCommit.accept(getText());
        }
    }

    // Drawing

    private double size() {
        return fontSize > 0 ? fontSize : theme().descriptionSize + 1;
    }

    private double widthTo(UiRenderer r, int index) {
        return r.textWidth(text.substring(0, index), size(), UiFontWeight.REGULAR);
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        blink += delta;
        outline.update(delta, focused ? theme().accent : (hovered ? theme().textFaint : theme().border));
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = t.controlRadius;
        double inner = width - PAD * 2;

        if (boxed) {
            r.rect(x, y, width, height, rad, t.surface);
            r.outline(x, y, width, height, rad, focused ? t.focusRingWidth : t.borderWidth, outline.get());
        }

        // Keep the cursor in view.
        double cx = widthTo(r, cursor);
        if (cx - scroll > inner) scroll = cx - inner;
        if (cx - scroll < 0) scroll = cx;
        double full = r.textWidth(getText(), size(), UiFontWeight.REGULAR);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, full - inner)));

        double lh = r.lineHeight(size(), UiFontWeight.REGULAR);
        double tx = x + PAD - scroll, ty = y + (height - lh) / 2;

        r.pushClip(x + PAD - 1, y, inner + 2, height, 0);

        if (cursor != anchor) {
            int a = Math.min(cursor, anchor), b = Math.max(cursor, anchor);
            Color acc = t.accent;
            selection.set(acc.r, acc.g, acc.b, (int) (255 * SELECTION_ALPHA));
            r.rect(tx + widthTo(r, a), ty, widthTo(r, b) - widthTo(r, a), lh, 2, selection);
        }

        if (text.isEmpty() && !focused) r.text(placeholder, tx, ty, size(), UiFontWeight.REGULAR, t.textFaint);
        else r.text(getText(), tx, ty, size(), UiFontWeight.REGULAR, t.text);

        if (focused && Math.sin(blink * BLINK_SPEED) > -0.3) r.rect(tx + cx - 0.5, ty, 1, lh, 0, t.text);

        r.popClip();
    }

    // Mouse

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Type;
    }

    private int indexAt(double mx) {
        UiRenderer r = UiRenderer.INSTANCE;
        double local = mx - (x + PAD) + scroll;
        for (int i = 0; i < text.length(); i++) {
            double mid = (widthTo(r, i) + widthTo(r, i + 1)) / 2;
            if (local < mid) return i;
        }
        return text.length();
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        cursor = indexAt(mx);
        if (!shift()) anchor = cursor;
        selectingWithMouse = true;
        blink = 0;
        return true;
    }

    @Override
    public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
        if (selectingWithMouse) cursor = indexAt(mx);
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        selectingWithMouse = false;
    }

    // Keyboard

    @Override
    public boolean onChar(int codepoint, int modifiers) {
        if (!focused || !Character.isBmpCodePoint(codepoint)) return false;
        char c = (char) codepoint;
        if (c < 32 || !filter.accept(getText(), c)) return true;

        insert(String.valueOf(c));
        return true;
    }

    @Override
    public boolean onKey(int key, int mods, boolean repeat) {
        if (!focused) return false;

        boolean ctrl = (mods & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
        blink = 0;

        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                unfocus();
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> move(ctrl ? wordLeft() : (cursor != anchor && !shift ? Math.min(cursor, anchor) : cursor - 1), shift);
            case GLFW.GLFW_KEY_RIGHT -> move(ctrl ? wordRight() : (cursor != anchor && !shift ? Math.max(cursor, anchor) : cursor + 1), shift);
            case GLFW.GLFW_KEY_HOME -> move(0, shift);
            case GLFW.GLFW_KEY_END -> move(text.length(), shift);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor != anchor) deleteSelection();
                else if (cursor > 0) delete(ctrl ? wordLeft() : cursor - 1, cursor);
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (cursor != anchor) deleteSelection();
                else if (cursor < text.length()) delete(cursor, ctrl ? wordRight() : cursor + 1);
            }
            case GLFW.GLFW_KEY_A -> {
                if (!ctrl) return true;
                selectAll();
            }
            case GLFW.GLFW_KEY_C -> {
                if (ctrl && cursor != anchor) mc.keyboard.setClipboard(selected());
            }
            case GLFW.GLFW_KEY_X -> {
                if (ctrl && cursor != anchor) {
                    mc.keyboard.setClipboard(selected());
                    deleteSelection();
                }
            }
            case GLFW.GLFW_KEY_V -> {
                if (ctrl) {
                    String clip = mc.keyboard.getClipboard();
                    if (clip != null) {
                        StringBuilder accepted = new StringBuilder();
                        for (char c : clip.replace('\n', ' ').toCharArray()) {
                            if (c >= 32 && filter.accept(getText() + accepted, c)) accepted.append(c);
                        }
                        insert(accepted.toString());
                    }
                }
            }
            default -> {
                // Everything else is swallowed while typing so it doesn't reach the screen (Tab still moves focus).
                return key != GLFW.GLFW_KEY_TAB && key != GLFW.GLFW_KEY_ESCAPE;
            }
        }
        return true;
    }

    private String selected() {
        return text.substring(Math.min(cursor, anchor), Math.max(cursor, anchor));
    }

    private void move(int to, boolean select) {
        cursor = Math.max(0, Math.min(text.length(), to));
        if (!select) anchor = cursor;
    }

    private void insert(String s) {
        if (cursor != anchor) deleteSelectionSilently();
        int room = maxLength - text.length();
        if (room <= 0 || s.isEmpty()) return;
        if (s.length() > room) s = s.substring(0, room);

        text.insert(cursor, s);
        cursor += s.length();
        anchor = cursor;
        changed();
    }

    private void deleteSelection() {
        deleteSelectionSilently();
        changed();
    }

    private void deleteSelectionSilently() {
        int a = Math.min(cursor, anchor), b = Math.max(cursor, anchor);
        text.delete(a, b);
        cursor = anchor = a;
    }

    private void delete(int from, int to) {
        text.delete(from, to);
        cursor = anchor = from;
        changed();
    }

    private void changed() {
        if (onChange != null) onChange.accept(getText());
    }

    private int wordLeft() {
        int i = cursor;
        while (i > 0 && text.charAt(i - 1) == ' ') i--;
        while (i > 0 && text.charAt(i - 1) != ' ') i--;
        return i;
    }

    private int wordRight() {
        int i = cursor;
        while (i < text.length() && text.charAt(i) == ' ') i++;
        while (i < text.length() && text.charAt(i) != ' ') i++;
        return i;
    }

    private static boolean shift() {
        long h = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    /** Clearing focus goes through the screen so its bookkeeping stays right; that also commits. */
    private void unfocus() {
        var screen = screen();
        if (screen != null && screen.focused() == this) screen.focus(null);
    }
}
