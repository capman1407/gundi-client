package com.gundi.client.ui.core;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.Spring;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;

/**
 * A vertical list that scrolls. Its children are stacked top to bottom, each as wide as the view and as tall as
 * it says. Scrolling glides to a stop, the edges fade out when there's more to see, and a pill scrollbar fades in
 * while you scroll (it can be dragged).
 */
public class ScrollView extends Component {
    private static final double MIN_THUMB = 16, BAR_HIT = 8, BAR_INSET = 2;

    public double spacing = 2;
    public double padding = 0;
    public double radius;
    /** Radius of the two bottom corners, if different from {@link #radius} (NaN: the same). */
    public double bottomRadius = Double.NaN;
    /** Color the top and bottom edges fade into, usually the panel behind. Null for no fade. */
    public Color fadeColor;

    private final Spring offset = new Spring(SpringConfig.ratio(260, 1), 0);
    private final AnimatedFloat barAlpha;
    private double contentHeight;
    private double idle;
    private boolean draggingBar;

    private final Paint fadePaint = new Paint();
    private final Color clear = new Color(0, 0, 0, 0);
    private final Color barColor = new Color();

    public ScrollView() {
        barAlpha = AnimatedFloat.tween(theme().fadeTime, Easing.OUT_CUBIC, 0);
    }

    /** Total height of the stacked children (with padding), as of the last layout. */
    public double contentHeight() {
        return contentHeight;
    }

    public double maxOffset() {
        return Math.max(0, contentHeight - height);
    }

    public void scrollTo(double value, boolean animate) {
        double v = Math.max(0, Math.min(maxOffset(), value));
        if (animate) offset.setTarget(v);
        else offset.snap(v);
    }

    /** How far the content is scrolled right now. */
    public double offset() {
        return offset.get();
    }

    /** Scrolls just enough that {@code c} (a child, or anything inside one) is in view, with {@code margin} around it. */
    public void scrollToShow(Component c, double margin) {
        double top = c.y - (y + padding) + offset.get();
        double target = offset.target();

        if (top - margin < target) target = top - margin;
        else if (top + c.height + margin > target + height - padding * 2) target = top + c.height + margin - height + padding * 2;

        scrollTo(target, true);
    }

    @Override
    public void layout() {
        if (columns > 1) {
            layoutColumns();
            return;
        }

        double cy = y + padding - offset.get();
        double innerW = width - padding * 2;
        double total = padding;

        for (Component child : children()) {
            if (!child.visible) continue;

            child.x = x + padding;
            child.y = cy;
            child.width = innerW;
            child.layout();

            cy += child.height + spacing;
            total += child.height + spacing;
        }

        contentHeight = total - (children().isEmpty() ? 0 : spacing) + padding;

        // Content can shrink (a collapse, say): never stay scrolled past the end.
        if (offset.target() > maxOffset()) offset.setTarget(maxOffset());
    }

    /** With more than one column, children fill the first column top to bottom, then the next. */
    public int columns = 1;

    private void layoutColumns() {
        int count = 0;
        for (Component child : children()) if (child.visible) count++;
        int perColumn = Math.max(1, (count + columns - 1) / columns);

        double innerW = width - padding * 2;
        double columnW = innerW / columns;
        double top = y + padding - offset.get();
        double cy = top, tallest = 0;
        int i = 0;

        for (Component child : children()) {
            if (!child.visible) continue;
            if (i > 0 && i % perColumn == 0) cy = top;

            child.x = x + padding + (i / perColumn) * columnW;
            child.y = cy;
            child.width = columnW;
            child.layout();

            cy += child.height + spacing;
            tallest = Math.max(tallest, cy - top - spacing);
            i++;
        }

        contentHeight = padding * 2 + tallest;
        if (offset.target() > maxOffset()) offset.setTarget(maxOffset());
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        offset.update(delta);

        idle += delta;
        boolean showBar = maxOffset() > 0 && (draggingBar || idle < theme().scrollbarHideDelay || hovered);
        barAlpha.update(delta, showBar ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        double br = Double.isNaN(bottomRadius) ? radius : bottomRadius;
        r.pushClip(x, y, width, height, radius, radius, br, br);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        Theme t = theme();

        if (fadeColor != null) {
            double f = t.scrollFadeSize;
            clear.set(fadeColor.r, fadeColor.g, fadeColor.b, 0);

            if (offset.get() > 0.5) r.rect(x, y, width, f, 0, fadePaint.vertical(fadeColor, clear));
            if (offset.get() < maxOffset() - 0.5) r.rect(x, y + height - f, width, f, 0, fadePaint.vertical(clear, fadeColor));
        }

        r.popClip();

        double a = barAlpha.get();
        if (a > 0 && maxOffset() > 0) {
            double bw = t.scrollbarWidth;
            barColor.set(t.text.r, t.text.g, t.text.b, (int) (90 * a));
            r.rect(x + width - bw - BAR_INSET, thumbY(), bw, thumbHeight(), bw / 2, barColor);
        }
    }

    private double thumbHeight() {
        double track = height - BAR_INSET * 2;
        return Math.max(MIN_THUMB, track * height / Math.max(contentHeight, 1));
    }

    private double thumbY() {
        double track = height - BAR_INSET * 2 - thumbHeight();
        double max = maxOffset();
        return y + BAR_INSET + (max > 0 ? track * offset.get() / max : 0);
    }

    @Override
    public Component hitTest(double mx, double my) {
        // Children scrolled out of view can't be clicked.
        if (!visible || !contains(mx, my)) return null;
        if (maxOffset() > 0 && mx >= x + width - BAR_HIT) return this;
        return super.hitTest(mx, my);
    }

    @Override
    protected boolean blocksMouse() {
        return false;
    }

    @Override
    public boolean onScroll(double mx, double my, double amount) {
        if (maxOffset() <= 0) return false;

        idle = 0;
        scrollTo(offset.target() - amount * theme().scrollStep, true);
        return true;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (maxOffset() <= 0 || mx < x + width - BAR_HIT) return false;

        draggingBar = true;
        idle = 0;

        // Clicking the track off the thumb jumps there.
        double thumbY = thumbY(), thumbH = thumbHeight();
        if (my < thumbY || my > thumbY + thumbH) {
            double track = height - BAR_INSET * 2 - thumbH;
            scrollTo((my - y - BAR_INSET - thumbH / 2) / Math.max(track, 1) * maxOffset(), true);
        }
        return true;
    }

    @Override
    public void onMouseDrag(double mx, double my, double dx, double dy, int button) {
        if (!draggingBar) return;

        double track = height - BAR_INSET * 2 - thumbHeight();
        if (track > 0) scrollTo(offset.target() + dy / track * maxOffset(), false);
        idle = 0;
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        draggingBar = false;
    }
}
