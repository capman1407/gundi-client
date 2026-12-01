package com.gundi.client.ui.components;

import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.ui.anim.AnimatedColor;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.KeybindText;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * One module in a category window. Left-click toggles it, right-click opens its settings, middle-click binds a key.
 *
 * <p>Turning a module on fades in the accent pill, grows the side bar with a spring, brightens the text, spreads a
 * ripple from the click point and pulses a glow on the bar. Turning it off plays the same in reverse, minus the ripple.
 */
public class ModuleRow extends Component {
    private static final double INSET_X = 3, INSET_Y = 1, BAR_W = 2.5, BAR_HEIGHT = 0.55, TEXT_GAP = 3;
    private static final double BADGE_PAD = 4, BADGE_H = 13, RIPPLE_ALPHA = 0.35, PULSE_SIZE = 7, ROW_SLIDE = -4;
    private static final String ELLIPSIS = "…", BINDING = "Press a key…";

    /** Set by the window each frame for the staggered expand animation: 0 hidden, 1 fully in place. */
    public double appear = 1;

    /** Scales the row's height, text and badge; below 1 in the ClickGUI's "fit all" view. Set by the window. */
    public double density = 1;

    public final Module module;
    private final Consumer<ModuleRow> openSettings;

    /** True while this module's settings popout is open; draws an accent outline. */
    public boolean selected;
    private final String description;

    private final AnimatedFloat nudge = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);
    private final AnimatedFloat bar;
    private final AnimatedFloat fill;
    private final AnimatedColor textColor;
    private final Tween ripple = new Tween(1);
    private final Tween pulse = new Tween(0);
    private final Tween flash = new Tween(0);
    private final KeybindText keybindText = new KeybindText();
    private double rippleX, rippleY;
    private boolean pendingBind;

    // Cached so the description is only cut to fit when the width changes.
    private String shownDescription;
    private double shownDescriptionWidth = -1, shownDescriptionDensity = 1;

    public ModuleRow(Module module, Consumer<ModuleRow> openSettings) {
        this.module = module;
        this.openSettings = openSettings;
        this.description = firstSentence(module.description);
        this.tooltip = module.description;

        Theme t = theme();
        boolean on = module.isActive();
        bar = AnimatedFloat.spring(SpringConfig.BOUNCY, on ? 1 : 0);
        fill = AnimatedFloat.tween(t.fadeTime, Easing.OUT_CUBIC, on ? 1 : 0);
        textColor = new AnimatedColor(on ? t.text : t.textDim, t.fadeTime, Easing.OUT_CUBIC);

        height = rowHeight();
    }

    /** Briefly lights the row up, so you can spot it after jumping to it from search. */
    public void flash() {
        flash.snap(1);
        flash.start(0, theme().flashTime, Easing.IN_OUT_SINE);
    }

    public double rowHeight() {
        Theme t = theme();
        return (t.showDescriptions && !description.isEmpty() ? t.rowHeightWithDescription : t.rowHeight) * density;
    }

    /** Width this row would like: name, badge and (if shown) a reasonable description. */
    public double preferredWidth() {
        Theme t = theme();
        UiRenderer r = UiRenderer.INSTANCE;
        double w = INSET_X * 2 + t.padding * 2 + BAR_W + TEXT_GAP + r.textWidth(module.title, t.moduleSize * density, UiFontWeight.MEDIUM);
        if (t.showKeybinds && module.keybind.isSet()) w += badgeWidth(r) + t.padding / 2;
        return w;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        Theme t = theme();
        boolean on = module.isActive();

        nudge.update(delta, hovered ? t.hoverNudge : 0);
        bar.update(delta, on ? 1 : 0);
        fill.update(delta, on ? 1 : 0);
        textColor.update(delta, on || hovered ? t.text : t.textDim);
        ripple.update(delta);
        pulse.update(delta);
        flash.update(delta);
        height = rowHeight();
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double px = x + INSET_X, py = y + INSET_Y, pw = width - INSET_X * 2, ph = height - INSET_Y * 2;
        double rad = t.rowRadius;

        if (appear <= 0) return;
        r.pushAlpha(appear);
        r.pushTransform();
        r.translate(0, (1 - appear) * ROW_SLIDE);

        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(px, py, pw, ph, rad, t.rowHover);
            r.popAlpha();
        }

        if (fill.get() > 0) {
            r.pushAlpha(fill.get());
            r.rect(px, py, pw, ph, rad, t.rowEnabled);
            r.popAlpha();
        }

        double f = flash.get();
        if (f > 0) {
            r.pushAlpha(f);
            r.rect(px, py, pw, ph, rad, t.rowEnabled);
            r.outline(px, py, pw, ph, rad, t.focusRingWidth, t.accent2);
            r.popAlpha();
        }

        if (selected) r.outline(px, py, pw, ph, rad, t.borderWidth, t.borderFocused);

        drawRipple(r, px, py, pw, ph, rad);
        drawBar(r, px, py, ph);
        drawText(r, px, pw);

        r.popTransform();
        r.popAlpha();
    }

    private void drawRipple(UiRenderer r, double px, double py, double pw, double ph, double rad) {
        if (ripple.isDone()) return;

        double p = ripple.get();
        double maxR = Math.hypot(Math.max(rippleX - px, px + pw - rippleX), Math.max(rippleY - py, py + ph - rippleY));

        r.pushClip(px, py, pw, ph, rad);
        r.pushAlpha((1 - p) * RIPPLE_ALPHA);
        r.circle(rippleX, rippleY, Math.max(0.5, maxR * p), theme().accent2);
        r.popAlpha();
        r.popClip();
    }

    private void drawBar(UiRenderer r, double px, double py, double ph) {
        double b = bar.get();
        if (b <= 0.001) return;

        Theme t = theme();
        double h = Math.max(0, ph * BAR_HEIGHT * b);
        double bx = px + 3, by = py + (ph - h) / 2;

        double glow = pulse.get();
        if (glow > 0 && !t.performanceMode) r.glow(bx, by, BAR_W, h, BAR_W / 2, PULSE_SIZE * glow, t.accent2);

        r.rect(bx, by, BAR_W, h, BAR_W / 2, t.accent);
    }

    private void drawText(UiRenderer r, double px, double pw) {
        Theme t = theme();
        double tx = px + t.padding + BAR_W + TEXT_GAP + nudge.get();
        double right = px + pw - t.padding / 2;

        // Keybind badge on the right
        boolean binding = isBinding();
        if (t.showKeybinds && (module.keybind.isSet() || binding)) {
            String label = binding ? BINDING : keybindText.get(module.keybind);
            double badgeSize = t.badgeSize * density, pad = BADGE_PAD * density, bh = BADGE_H * density;
            double bw = r.textWidth(label, badgeSize, UiFontWeight.MEDIUM) + pad * 2;
            double bx = right - bw, by = y + (rowHeight() - bh) / 2;
            if (t.showDescriptions && !description.isEmpty()) by = y + 4 * density;

            double a = binding ? 0.55 + 0.45 * Math.sin(System.nanoTime() / 1e9 * 8) : 1;
            r.pushAlpha(a);
            r.rect(bx, by, bw, bh, 4, binding ? t.rowEnabled : t.surface);
            r.outline(bx, by, bw, bh, 4, t.borderWidth, binding ? t.borderFocused : t.border);
            double lh = r.lineHeight(badgeSize, UiFontWeight.MEDIUM);
            r.text(label, bx + pad, by + (bh - lh) / 2, badgeSize, UiFontWeight.MEDIUM, t.textDim);
            r.popAlpha();

            right = bx - t.padding / 2;
        }

        double nameSize = t.moduleSize * density;
        double nameH = r.lineHeight(nameSize, UiFontWeight.MEDIUM);

        if (t.showDescriptions && !description.isEmpty()) {
            double descH = r.lineHeight(t.descriptionSize * density, UiFontWeight.REGULAR);
            double top = y + (height - nameH - descH) / 2;
            r.text(module.title, tx, top, nameSize, UiFontWeight.MEDIUM, textColor.get());
            r.text(fitDescription(r, Math.max(0, right - tx)), tx, top + nameH, t.descriptionSize * density, UiFontWeight.REGULAR, t.textFaint);
        } else {
            r.text(module.title, tx, y + (height - nameH) / 2, nameSize, UiFontWeight.MEDIUM, textColor.get());
        }
    }

    private double badgeWidth(UiRenderer r) {
        return r.textWidth(keybindText.get(module.keybind), theme().badgeSize * density, UiFontWeight.MEDIUM) + BADGE_PAD * density * 2;
    }

    private boolean isBinding() {
        return pendingBind || Modules.get().isBinding(module);
    }

    // Input

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) pendingBind = true;
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            pendingBind = false;
            // Start listening only after the middle button is released, or the release itself would become the bind.
            if (contains(mx, my)) {
                Modules.get().setModuleToBind(module);
                Toasts.show("Press a key for ", module.title, "  ·  Esc cancels, Backspace unbinds");
            }
            return;
        }

        if (!contains(mx, my)) return;

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            module.toggle();
            UiSounds.toggle(module.isActive());
            if (module.isActive()) {
                Theme t = theme();
                rippleX = mx;
                rippleY = my;
                ripple.snap(0);
                ripple.start(1, t.rippleTime, Easing.OUT_CUBIC);
                pulse.snap(1);
                pulse.start(0, t.glowPulseTime, Easing.OUT_CUBIC);
            }
        }
        else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && openSettings != null) {
            openSettings.accept(this);
        }
    }

    // Description

    private String fitDescription(UiRenderer r, double maxWidth) {
        if (shownDescription != null && shownDescriptionWidth == maxWidth && shownDescriptionDensity == density) return shownDescription;

        Theme t = theme();
        String text = description;
        if (r.textWidth(text, t.descriptionSize * density, UiFontWeight.REGULAR) > maxWidth) {
            int end = text.length();
            while (end > 0 && r.textWidth(text.substring(0, end).trim() + ELLIPSIS, t.descriptionSize * density, UiFontWeight.REGULAR) > maxWidth) end--;
            text = text.substring(0, end).trim() + ELLIPSIS;
        }

        shownDescription = text;
        shownDescriptionWidth = maxWidth;
        shownDescriptionDensity = density;
        return text;
    }

    static String firstSentence(String text) {
        if (text == null) return "";

        text = text.strip();
        int newline = text.indexOf('\n');
        if (newline != -1) text = text.substring(0, newline);

        int dot = text.indexOf(". ");
        if (dot != -1) text = text.substring(0, dot);
        if (text.endsWith(".")) text = text.substring(0, text.length() - 1);

        return text;
    }
}
