package com.gundi.client.ui.core;

import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Tween;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;

/**
 * Something that sits above the screen's normal content: a popup, dropdown, dialog or popout.
 * Layers get input before anything below them. Esc closes the top layer first.
 *
 * <p>A layer fills the screen; put its content in it as children. It fades and scales in from {@link #originX},
 * {@link #originY} when opened, and the same in reverse when closed, then removes itself.
 */
public class Layer extends Component {
    /** Dims what's behind and blocks clicks to it. */
    public boolean modal;
    /** Closes when you click outside its children. */
    public boolean closeOnOutsideClick = true;
    /** Where the scale animation grows from, in UI units. Defaults to the screen center. */
    public double originX = Double.NaN, originY = Double.NaN;
    public double startScale = 0.95;
    public Runnable onClosed;

    private final Tween progress = new Tween(0);
    private boolean closing;

    public Layer() {
        progress.start(1, theme().layerTime, Easing.OUT_CUBIC);
    }

    public void close() {
        if (closing) return;
        closing = true;
        progress.start(0, theme().layerTime * 0.8, Easing.IN_CUBIC);
    }

    public boolean isClosing() {
        return closing;
    }

    /** True once the close animation has finished; the screen then removes the layer. */
    boolean isGone() {
        return closing && progress.isDone();
    }

    void tick(double delta) {
        progress.update(delta);
    }

    /** The modal dim and the open/close fade and scale wrap the normal rendering. */
    void renderLayer(UiRenderer r, double delta) {
        double p = progress.get();
        Theme t = theme();

        r.pushAlpha(p);

        if (modal) {
            r.rect(x, y, width, height, 0, t.screenDim);
            r.flush();
        }

        double ox = Double.isNaN(originX) ? x + width / 2 : originX;
        double oy = Double.isNaN(originY) ? y + height / 2 : originY;

        r.pushTransform();
        r.scale(startScale + (1 - startScale) * p, ox, oy);
        render(r, delta);
        r.popTransform();

        r.popAlpha();
    }

    /** True when the point is over one of this layer's children (its actual content). */
    boolean hitsContent(double mx, double my) {
        for (Component child : children()) {
            if (child.hitTest(mx, my) != null) return true;
        }
        return false;
    }

    @Override
    protected boolean blocksMouse() {
        return modal;
    }
}
