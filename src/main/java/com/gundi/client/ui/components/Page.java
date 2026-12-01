package com.gundi.client.ui.components;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;

/**
 * One tab's content, filling the screen. Switching tabs fades the old page out and the new one in, with a small
 * slide. A page that isn't active takes no input and stops drawing once it has faded out.
 */
public class Page extends Component {
    private final AnimatedFloat shown;
    private boolean active;

    public Page(boolean active) {
        this.active = active;
        this.visible = active;
        shown = AnimatedFloat.tween(theme().pageTime, Easing.OUT_CUBIC, active ? 1 : 0);
    }

    public boolean isActive() {
        return active;
    }

    /** How far faded in the page is, 0 to 1. */
    public double shown() {
        return shown.get();
    }

    public void setActive(boolean active) {
        this.active = active;
        if (active) visible = true; // hidden components don't update, so it has to start showing here
    }

    @Override
    public void layout() {
        UiScreen screen = screen();
        if (screen != null) bounds(0, 0, screen.uiWidth(), screen.uiHeight());
        super.layout();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        shown.update(delta, active ? 1 : 0);
        if (!active && shown.get() <= 0.001) visible = false;
    }

    @Override
    protected void draw(UiRenderer r) {
        double p = shown.get();
        r.pushAlpha(p);
        r.pushTransform();
        r.translate(0, (1 - p) * theme().pageSlide);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popTransform();
        r.popAlpha();
    }

    @Override
    public Component hitTest(double mx, double my) {
        return active ? super.hitTest(mx, my) : null;
    }

    @Override
    protected boolean blocksMouse() {
        return false;
    }
}
