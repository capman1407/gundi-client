package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.render.color.Color;
import com.gundi.client.utils.render.color.SettingColor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A color swatch. Clicking it opens an HSV picker: a saturation/brightness square, a hue bar, an alpha bar, a hex
 * field, a rainbow toggle (for settings that support it) and the last few colors picked.
 */
public class ColorPicker extends Component {
    public static final double WIDTH = 30, HEIGHT = 14;

    private static final double PANEL_W = 192, PAD = 8, SV_H = 108, BAR_W = 12, ALPHA_H = 10, GAP = 6;
    private static final double RECENT_SIZE = 14, RECENT_GAP = 4, CHECKER = 4, HANDLE_R = 4;
    private static final int MAX_RECENT = 8;
    private static final List<SettingColor> RECENT = new ArrayList<>();

    private static final Color CHECK_LIGHT = new Color(200, 200, 200), CHECK_DARK = new Color(130, 130, 130);
    private static final Color[] HUES = {
        new Color(255, 0, 0), new Color(255, 255, 0), new Color(0, 255, 0),
        new Color(0, 255, 255), new Color(0, 0, 255), new Color(255, 0, 255), new Color(255, 0, 0)
    };

    private final Supplier<SettingColor> value;
    private final Consumer<SettingColor> onChange;
    private final boolean allowRainbow;

    public ColorPicker(Supplier<SettingColor> value, Consumer<SettingColor> onChange, boolean allowRainbow) {
        this.value = value;
        this.onChange = onChange;
        this.allowRainbow = allowRainbow;
        this.focusable = true;
        this.width = WIDTH;
        this.height = HEIGHT;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = 4;

        r.pushClip(x, y, width, height, rad);
        checker(r, x, y, width, height);
        r.rect(x, y, width, height, 0, value.get());
        r.popClip();
        r.outline(x, y, width, height, rad, t.borderWidth, hovered ? t.textFaint : t.border);

        if (focused) drawFocusRing(r, rad);
    }

    static void checker(UiRenderer r, double x, double y, double w, double h) {
        for (double cy = 0; cy < h; cy += CHECKER) {
            for (double cx = 0; cx < w; cx += CHECKER) {
                boolean light = ((int) (cx / CHECKER) + (int) (cy / CHECKER)) % 2 == 0;
                r.rect(x + cx, y + cy, Math.min(CHECKER, w - cx), Math.min(CHECKER, h - cy), 0, light ? CHECK_LIGHT : CHECK_DARK);
            }
        }
    }

    @Override
    public CursorStyle cursor() {
        return CursorStyle.Click;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        open();
        return true;
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        open();
        return true;
    }

    private void open() {
        UiScreen screen = screen();
        if (screen == null) return;

        Layer layer = new Layer();
        PickerPanel panel = layer.add(new PickerPanel());
        double h = panel.panelHeight();

        boolean below = y + height + GAP + h < screen.uiHeight() - 4;
        double px = Math.max(4, Math.min(x + width - PANEL_W, screen.uiWidth() - PANEL_W - 4));
        double py = below ? y + height + GAP : Math.max(4, y - GAP - h);
        panel.bounds(px, py, PANEL_W, h);

        layer.originX = x + width / 2;
        layer.originY = below ? y + height : y;
        layer.onClosed = () -> remember(value.get());
        screen.openLayer(layer);
    }

    private static void remember(SettingColor c) {
        RECENT.removeIf(o -> o.r == c.r && o.g == c.g && o.b == c.b && o.a == c.a);
        RECENT.add(0, new SettingColor(c.r, c.g, c.b, c.a, c.rainbow));
        while (RECENT.size() > MAX_RECENT) RECENT.remove(RECENT.size() - 1);
    }

    /** The picker itself. Works in HSV so dragging the square doesn't lose the hue. */
    private class PickerPanel extends Panel {
        private float hue, sat, val;
        private int alpha;
        private boolean rainbow;

        private final SvArea sv = add(new SvArea());
        private final HueBar hueBar = add(new HueBar());
        private final AlphaBar alphaBar = add(new AlphaBar());
        private final TextField hex = add(new TextField(""));
        private final Label rainbowLabel;
        private final Toggle rainbowToggle;
        private final List<Recent> recents = new ArrayList<>();

        private final Paint paint = new Paint();
        private final Color hueColor = new Color(), clear = new Color(0, 0, 0, 0), black = new Color(0, 0, 0, 255);
        private final Color white = new Color(255, 255, 255, 255), opaque = new Color(), transparent = new Color();

        PickerPanel() {
            radius = 8;

            SettingColor c = value.get();
            float[] hsv = java.awt.Color.RGBtoHSB(c.r, c.g, c.b, null);
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            alpha = c.a;
            rainbow = c.rainbow;

            hex.setText(ThemeManager.toHex(c));
            hex.maxLength = 9;
            hex.filter = (s, ch) -> Character.digit(ch, 16) >= 0 || ch == '#';
            hex.onCommit = text -> {
                Color parsed = ThemeManager.fromHex(text);
                if (parsed == null) return;
                float[] p = java.awt.Color.RGBtoHSB(parsed.r, parsed.g, parsed.b, null);
                hue = p[0];
                sat = p[1];
                val = p[2];
                alpha = parsed.a;
                apply(false);
            };

            if (allowRainbow) {
                rainbowLabel = add(new Label("Rainbow", theme().descriptionSize + 1, UiFontWeight.MEDIUM, theme().textDim));
                rainbowToggle = add(new Toggle(() -> rainbow, v -> {
                    rainbow = v;
                    apply(true);
                }));
            } else {
                rainbowLabel = null;
                rainbowToggle = null;
            }

            for (SettingColor recent : RECENT) recents.add(add(new Recent(recent)));
        }

        double panelHeight() {
            double h = PAD + SV_H + GAP + ALPHA_H + GAP + TextField.HEIGHT + PAD;
            if (!RECENT.isEmpty()) h += RECENT_SIZE + GAP;
            return h;
        }

        @Override
        public void layout() {
            double inner = width - PAD * 2;
            sv.bounds(x + PAD, y + PAD, inner - BAR_W - GAP, SV_H);
            hueBar.bounds(x + width - PAD - BAR_W, y + PAD, BAR_W, SV_H);
            alphaBar.bounds(x + PAD, y + PAD + SV_H + GAP, inner, ALPHA_H);

            double rowY = alphaBar.y + ALPHA_H + GAP;
            hex.bounds(x + PAD, rowY, 84, TextField.HEIGHT);
            if (rainbowToggle != null) {
                rainbowToggle.bounds(x + width - PAD - Toggle.WIDTH, rowY + (TextField.HEIGHT - Toggle.HEIGHT) / 2, Toggle.WIDTH, Toggle.HEIGHT);
                rainbowLabel.bounds(rainbowToggle.x - 50, rowY + 3, 46, rainbowLabel.height);
            }

            double ry = rowY + TextField.HEIGHT + GAP;
            for (int i = 0; i < recents.size(); i++) recents.get(i).bounds(x + PAD + i * (RECENT_SIZE + RECENT_GAP), ry, RECENT_SIZE, RECENT_SIZE);

            super.layout();
        }

        /** Builds the color from HSV + alpha and hands it to the setting. */
        void apply(boolean keepHexText) {
            int rgb = java.awt.Color.HSBtoRGB(hue, sat, val);
            SettingColor c = new SettingColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha, rainbow);
            onChange.accept(c);
            if (!hex.isFocused() || !keepHexText) hex.setText(ThemeManager.toHex(c));
        }

        private Color hueColor() {
            int rgb = java.awt.Color.HSBtoRGB(hue, 1, 1);
            return hueColor.set((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255);
        }

        /** Saturation left to right, brightness top to bottom. */
        private class SvArea extends Component {
            @Override
            protected void draw(UiRenderer r) {
                double rad = 4;
                r.rect(x, y, width, height, rad, paint.horizontal(white, hueColor()));
                r.rect(x, y, width, height, rad, paint.vertical(clear, black));
                r.outline(x, y, width, height, rad, 1, theme().border);

                double hx = x + sat * width, hy = y + (1 - val) * height;
                r.ring(hx, hy, HANDLE_R + 1, 2, white);
            }

            @Override
            public CursorStyle cursor() {
                return CursorStyle.Click;
            }

            @Override
            public boolean onMouseDown(double mx, double my, int button) {
                pick(mx, my);
                return true;
            }

            @Override
            public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
                pick(mx, my);
            }

            private void pick(double mx, double my) {
                sat = (float) Math.max(0, Math.min(1, (mx - x) / width));
                val = (float) Math.max(0, Math.min(1, 1 - (my - y) / height));
                apply(true);
            }
        }

        /** Hue from top to bottom. */
        private class HueBar extends Component {
            @Override
            protected void draw(UiRenderer r) {
                double seg = height / (HUES.length - 1);
                r.pushClip(x, y, width, height, 4);
                for (int i = 0; i < HUES.length - 1; i++) {
                    r.rect(x, y + i * seg, width, seg + 0.5, 0, paint.vertical(HUES[i], HUES[i + 1]));
                }
                r.popClip();
                r.outline(x, y, width, height, 4, 1, theme().border);

                double hy = y + hue * height;
                r.rect(x - 1, hy - 2, width + 2, 4, 2, white);
            }

            @Override
            public CursorStyle cursor() {
                return CursorStyle.Click;
            }

            @Override
            public boolean onMouseDown(double mx, double my, int button) {
                pick(my);
                return true;
            }

            @Override
            public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
                pick(my);
            }

            private void pick(double my) {
                hue = (float) Math.max(0, Math.min(0.9999, (my - y) / height));
                apply(true);
            }
        }

        /** Opacity from left (clear) to right (solid), over a checkerboard. */
        private class AlphaBar extends Component {
            @Override
            protected void draw(UiRenderer r) {
                int rgb = java.awt.Color.HSBtoRGB(hue, sat, val);
                opaque.set((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255);
                transparent.set(opaque.r, opaque.g, opaque.b, 0);

                r.pushClip(x, y, width, height, height / 2);
                checker(r, x, y, width, height);
                r.rect(x, y, width, height, 0, paint.horizontal(transparent, opaque));
                r.popClip();
                r.outline(x, y, width, height, height / 2, 1, theme().border);

                r.circle(x + alpha / 255.0 * width, y + height / 2, HANDLE_R, white);
            }

            @Override
            public CursorStyle cursor() {
                return CursorStyle.Click;
            }

            @Override
            public boolean onMouseDown(double mx, double my, int button) {
                pick(mx);
                return true;
            }

            @Override
            public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
                pick(mx);
            }

            private void pick(double mx) {
                alpha = (int) Math.round(Math.max(0, Math.min(1, (mx - x) / width)) * 255);
                apply(true);
            }
        }

        /** One of the recently picked colors; click to use it again. */
        private class Recent extends Component {
            private final SettingColor color;

            Recent(SettingColor color) {
                this.color = color;
                this.tooltip = ThemeManager.toHex(color);
            }

            @Override
            protected void draw(UiRenderer r) {
                r.pushClip(x, y, width, height, 3);
                checker(r, x, y, width, height);
                r.rect(x, y, width, height, 0, color);
                r.popClip();
                r.outline(x, y, width, height, 3, 1, hovered ? theme().textDim : theme().border);
            }

            @Override
            public CursorStyle cursor() {
                return CursorStyle.Click;
            }

            @Override
            public boolean onMouseDown(double mx, double my, int button) {
                float[] p = java.awt.Color.RGBtoHSB(color.r, color.g, color.b, null);
                hue = p[0];
                sat = p[1];
                val = p[2];
                alpha = color.a;
                rainbow = color.rainbow && allowRainbow;
                apply(false);
                return true;
            }
        }
    }
}
