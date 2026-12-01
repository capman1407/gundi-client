package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * A module's extra controls, at the top of its settings panel: a header like the setting groups' (click to collapse)
 * over the controls. Open by default; whether it's open is remembered for the session.
 */
public class ExtrasSection extends Component {
    private static final double HEADER_H = 20, CHEVRON = 9, BOTTOM = 6, SIDE = 2;
    private static final Map<String, Boolean> OPEN = new HashMap<>();

    private final String key, title;
    private final Component body;
    private final AnimatedFloat expand;
    private boolean hoveringHeader;

    /** {@code key} identifies the section for remembering whether it's open (the module's name). */
    public ExtrasSection(String key, String title, Component body) {
        this.key = key;
        this.title = title;
        this.body = add(body);
        this.expand = AnimatedFloat.spring(SpringConfig.SOFT, isOpen() ? 1 : 0);
        this.height = HEADER_H;
    }

    private boolean isOpen() {
        return OPEN.getOrDefault(key, true);
    }

    @Override
    public void layout() {
        boolean open = expand.get() > 0.01;
        body.visible = open;
        body.x = x + SIDE;
        body.y = y + HEADER_H;
        body.width = width - SIDE * 2;
        body.layout();
        body.visible = open;
        height = HEADER_H + (body.height + BOTTOM) * Math.max(0, expand.get());
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        expand.update(delta, isOpen() ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double lh = r.lineHeight(t.badgeSize, UiFontWeight.SEMIBOLD);

        if (hover.get() > 0 && hoveringHeader) {
            r.pushAlpha(hover.get());
            r.rect(x, y + 1, width, HEADER_H - 2, t.controlRadius, t.rowHover);
            r.popAlpha();
        }

        r.text(title.toUpperCase(), x + 4, y + (HEADER_H - lh) / 2, t.badgeSize, UiFontWeight.SEMIBOLD, t.textFaint);
        UiIcons.chevron(r, x + width - CHEVRON - 4, y + (HEADER_H - CHEVRON) / 2, CHEVRON, 90 * expand.get(), t.textFaint);

        // Clip the body so the collapse cuts it cleanly.
        r.pushClip(x, y + HEADER_H, width, Math.max(0, height - HEADER_H), 0);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popClip();
    }

    @Override
    public Component hitTest(double mx, double my) {
        Component hit = super.hitTest(mx, my);
        hoveringHeader = hit == this && my < y + HEADER_H;
        return hit;
    }

    @Override
    public CursorStyle cursor() {
        return hoveringHeader ? CursorStyle.Click : CursorStyle.Default;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || my >= y + HEADER_H) return false;
        OPEN.put(key, !isOpen());
        return true;
    }
}
