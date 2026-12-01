package com.gundi.client.ui.screens;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.utils.render.color.Color;

/**
 * Debug screen for the GUI v2 renderer (Phase 1): every shape, gradient, shadow, glass panel, text style, stack and
 * icon, with a few animations. Opened with {@code .gundi guitest}. Scroll with the mouse wheel if it doesn't fit.
 */
public class RenderTestScreen extends UiScreen {
    // "Gundi Glass" tokens from the plan. Phase 2 moves these into the Theme.
    private static final Color ACCENT = new Color(123, 77, 216);
    private static final Color ACCENT_2 = new Color(176, 108, 255);
    private static final Color PANEL = new Color(20, 20, 28, 178);
    private static final Color BORDER = new Color(255, 255, 255, 20);
    private static final Color SHEEN_TOP = new Color(255, 255, 255, 15);
    private static final Color SHEEN_BOTTOM = new Color(255, 255, 255, 0);
    private static final Color SHADOW = new Color(0, 0, 0, 115);
    private static final Color TEXT = new Color(255, 255, 255);
    private static final Color TEXT_DIM = new Color(160, 160, 180);
    private static final Color TEXT_FAINT = new Color(106, 106, 128);
    private static final Color GLASS_TINT = new Color(255, 255, 255, 255);
    private static final Color DIM = new Color(0, 0, 0, 89);
    private static final Color SURFACE = new Color(46, 46, 60);
    private static final Color PINK = new Color(255, 111, 181), CYAN = new Color(80, 200, 255), GOLD = new Color(255, 200, 80);

    private static final int BLUR_STRENGTH = 8;
    private static final double MARGIN = 12, GAP = 12, CARD_W = 176, PAD = 10, RADIUS = 10;
    private static final double TITLE_SIZE = 13, BODY_SIZE = 9;

    private static final String[] TITLES = {
        "Rounded rects", "Outlines", "Shadows & glow", "Circles & arcs", "Glass", "Text", "Stacks", "Icons"
    };
    private static final double[] HEIGHTS = {118, 96, 104, 92, 104, 150, 112, 92};

    private final long start = System.nanoTime();
    private double scroll;

    // Paints are reused every frame, so nothing is allocated while drawing.
    private final Paint paint = new Paint();
    private final Paint sheen = new Paint();
    private final Color scratch = new Color();

    public RenderTestScreen() {
        super("GUI v2 render test");
    }

    @Override
    protected void build(Component root) {}

    @Override
    protected int blurStrength() {
        return BLUR_STRENGTH;
    }

    // Everything is drawn as the background; the base screen handles the open/close fade.
    @Override
    protected void renderBackground(UiRenderer r, double w, double h) {
        draw(r, (System.nanoTime() - start) / 1e9);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - vertical * 24);
        return true;
    }

    private void draw(UiRenderer r, double t) {
        double uiW = client.getWindow().getFramebufferWidth() / r.uiScale();
        double uiH = client.getWindow().getFramebufferHeight() / r.uiScale();

        r.rect(0, 0, uiW, uiH, 0, DIM);

        r.textGradient("Gundi", MARGIN, MARGIN - scroll, 22, UiFontWeight.SEMIBOLD, ACCENT_2, ACCENT);
        r.text(String.format("GUI v2 renderer test  ·  GUI scale %d  ·  %d FPS  ·  %d draw calls  ·  %dx%d",
                (int) r.uiScale(), client.getCurrentFps(), r.lastDrawCalls(),
                client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight()),
            MARGIN + 74, MARGIN + 8 - scroll, BODY_SIZE, UiFontWeight.MEDIUM, TEXT_DIM);
        r.flush();

        // Flow the cards left to right, wrapping when a row is full.
        double x = MARGIN, y = MARGIN + 36 - scroll, rowH = 0;

        for (int i = 0; i < TITLES.length; i++) {
            if (x + CARD_W > uiW - MARGIN && x > MARGIN) {
                x = MARGIN;
                y += rowH + GAP;
                rowH = 0;
            }

            card(r, x, y, CARD_W, HEIGHTS[i], TITLES[i]);
            section(r, i, x + PAD, y + PAD + 20, CARD_W - PAD * 2, t);
            r.flush(); // each card fully covers anything drawn before it

            x += CARD_W + GAP;
            rowH = Math.max(rowH, HEIGHTS[i]);
        }

        r.text("Scroll to see more  ·  Esc to close", MARGIN, uiH - MARGIN - 10, BODY_SIZE, UiFontWeight.REGULAR, TEXT_FAINT);
    }

    /** The plan's glass recipe: shadow, blurred background, translucent fill, faint top sheen, 1 px border. */
    private void card(UiRenderer r, double x, double y, double w, double h, String title) {
        r.shadow(x, y, w, h, RADIUS, 18, 0, 6, SHADOW);
        r.glass(x, y, w, h, RADIUS, GLASS_TINT);
        r.rect(x, y, w, h, RADIUS, PANEL);
        r.rect(x, y, w, h * 0.5, RADIUS, RADIUS, 0, 0, sheen.vertical(SHEEN_TOP, SHEEN_BOTTOM));
        r.outline(x, y, w, h, RADIUS, 1, BORDER);
        r.text(title, x + PAD, y + PAD, TITLE_SIZE, UiFontWeight.SEMIBOLD, TEXT);
    }

    private void section(UiRenderer r, int index, double x, double y, double w, double t) {
        switch (index) {
            case 0 -> rects(r, x, y);
            case 1 -> outlines(r, x, y);
            case 2 -> shadows(r, x, y, t);
            case 3 -> circles(r, x, y, t);
            case 4 -> glass(r, x, y, w, t);
            case 5 -> text(r, x, y);
            case 6 -> stacks(r, x, y, w, t);
            default -> icons(r, x, y);
        }
    }

    private void rects(UiRenderer r, double x, double y) {
        r.rect(x, y, 34, 34, 0, ACCENT);
        r.rect(x + 40, y, 34, 34, 4, ACCENT);
        r.rect(x + 80, y, 34, 34, 10, ACCENT);
        r.rect(x + 120, y, 34, 34, 12, 0, 12, 0, paint.solid(ACCENT_2));

        r.rect(x, y + 42, 34, 34, 6, paint.vertical(ACCENT_2, ACCENT));
        r.rect(x + 40, y + 42, 34, 34, 6, paint.horizontal(PINK, ACCENT));
        r.rect(x + 80, y + 42, 34, 34, 6, paint.linear(45, CYAN, ACCENT));
        r.rect(x + 120, y + 42, 34, 34, 6, paint.corners(PINK, GOLD, CYAN, ACCENT));

        r.text("r 0/4/10, per-corner, gradients", x, y + 82, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void outlines(UiRenderer r, double x, double y) {
        r.outline(x, y, 34, 34, 6, 1, TEXT);
        r.outline(x + 40, y, 34, 34, 6, 2, TEXT);
        r.outline(x + 80, y, 34, 34, 6, 3, ACCENT_2);
        r.outline(x + 120, y, 34, 34, 17, 2, paint.linear(45, PINK, CYAN));

        r.text("1, 2, 3 px and a gradient ring", x, y + 42, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void shadows(UiRenderer r, double x, double y, double t) {
        r.shadow(x + 4, y + 4, 60, 40, 8, 18, 0, 6, SHADOW);
        r.rect(x + 4, y + 4, 60, 40, 8, SURFACE);

        double pulse = 6 + Math.sin(t * 3) * 4;
        r.glow(x + 90, y + 4, 60, 40, 8, pulse, ACCENT);
        r.rect(x + 90, y + 4, 60, 40, 8, ACCENT);

        r.text("drop shadow  ·  pulsing glow", x, y + 54, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void circles(UiRenderer r, double x, double y, double t) {
        r.circle(x + 16, y + 16, 16, ACCENT);
        r.ring(x + 54, y + 16, 15, 3, ACCENT_2);
        r.arc(x + 92, y + 16, 15, 3, t * 360, 270, CYAN);

        double progress = (Math.sin(t * 1.5) + 1) / 2;
        r.ring(x + 130, y + 16, 15, 3, BORDER);
        r.arc(x + 130, y + 16, 15, 3, -90, progress * 360, PINK);

        r.star(x + 16, y + 52, 10, 0.45, GOLD);
        r.text("circle, ring, spinner, progress, star", x + 32, y + 48, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void glass(UiRenderer r, double x, double y, double w, double t) {
        // Stripes behind the moving panel make the blur easy to see even on a plain background.
        for (int i = 0; i < 8; i++) r.rect(x + i * 20, y, 10, 50, 0, i % 2 == 0 ? PINK : CYAN);
        r.flush();

        double px = x + (w - 70) * (Math.sin(t) + 1) / 2;
        r.shadow(px, y + 6, 70, 38, 8, 12, 0, 4, SHADOW);
        r.glass(px, y + 6, 70, 38, 8, GLASS_TINT);
        r.rect(px, y + 6, 70, 38, 8, PANEL);
        r.outline(px, y + 6, 70, 38, 8, 1, BORDER);
        r.text("frosted", px + 14, y + 19, 11, UiFontWeight.MEDIUM, TEXT);

        r.text("blurs the real frame behind it", x, y + 58, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void text(UiRenderer r, double x, double y) {
        r.text("Regular 9 · module descriptions", x, y, 9, UiFontWeight.REGULAR, TEXT_DIM);
        r.text("Medium 11 · module names", x, y + 14, 11, UiFontWeight.MEDIUM, TEXT);
        r.text("SemiBold 13 · titles", x, y + 30, 13, UiFontWeight.SEMIBOLD, TEXT);
        r.text("Faint 9 · hints", x, y + 48, 9, UiFontWeight.REGULAR, TEXT_FAINT);
        r.textGradient("Gradient text", x, y + 62, 18, UiFontWeight.SEMIBOLD, PINK, CYAN);

        // A box around the measured size checks textWidth() and lineHeight().
        String measured = "Measured: KillAura";
        double mw = r.textWidth(measured, 11, UiFontWeight.MEDIUM);
        double mh = r.lineHeight(11, UiFontWeight.MEDIUM);
        r.outline(x - 2, y + 90 - 1, mw + 4, mh + 2, 3, 1, ACCENT_2);
        r.text(measured, x, y + 90, 11, UiFontWeight.MEDIUM, TEXT);
    }

    private void stacks(UiRenderer r, double x, double y, double w, double t) {
        // Alpha stack: nested fades multiply.
        r.pushAlpha((Math.sin(t * 2) + 1) / 2);
        r.rect(x, y, 40, 30, 6, ACCENT);
        r.pushAlpha(0.5);
        r.text("alpha", x + 6, y + 10, BODY_SIZE, UiFontWeight.MEDIUM, TEXT);
        r.popAlpha();
        r.popAlpha();

        // Transform stack: scale around the box's center, like a pop-in animation.
        double s = 0.85 + 0.15 * (Math.sin(t * 3) + 1) / 2;
        r.pushTransform();
        r.scale(s, x + 70, y + 15);
        r.rect(x + 50, y, 40, 30, 6, ACCENT_2);
        r.text("scale", x + 56, y + 10, BODY_SIZE, UiFontWeight.MEDIUM, TEXT);
        r.popTransform();

        // Rounded clip: a big moving circle and text cut to a rounded box.
        double cx = x + 100, cw = w - 100;
        r.outline(cx, y, cw, 30, 10, 1, BORDER);
        r.pushClip(cx, y, cw, 30, 10);
        r.circle(cx + cw / 2 + Math.sin(t * 1.3) * 30, y + 15, 24, paint.linear(45, PINK, ACCENT));
        r.text("clipped text slides by", cx - 40 + (t * 20) % (cw + 80), y + 10, BODY_SIZE, UiFontWeight.MEDIUM, TEXT);
        r.popClip();

        r.text("nested alpha, scale around a point,", x, y + 40, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
        r.text("rounded clip", x, y + 52, BODY_SIZE, UiFontWeight.REGULAR, TEXT_DIM);
    }

    private void icons(UiRenderer r, double x, double y) {
        double s = 16, step = 20;
        UiIcons.search(r, x, y, s, TEXT);
        UiIcons.gear(r, x + step, y, s, TEXT);
        UiIcons.star(r, x + step * 2, y, s, GOLD);
        UiIcons.close(r, x + step * 3, y, s, TEXT);
        UiIcons.chevron(r, x + step * 4, y, s, 0, TEXT);
        UiIcons.keyboard(r, x + step * 5, y, s, TEXT);
        UiIcons.palette(r, x + step * 6, y, s, scratch.set(70, 70, 90, 255));
        UiIcons.folder(r, x + step * 7, y, s, ACCENT_2);

        s = 24;
        UiIcons.search(r, x, y + 22, s, ACCENT_2);
        UiIcons.gear(r, x + 28, y + 22, s, ACCENT_2);
        UiIcons.check(r, x + 56, y + 22, s, ACCENT_2);
        UiIcons.plus(r, x + 84, y + 22, s, ACCENT_2);
        UiIcons.chevron(r, x + 112, y + 22, s, 90, ACCENT_2);
    }
}
