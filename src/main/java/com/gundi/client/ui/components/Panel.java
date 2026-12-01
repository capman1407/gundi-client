package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.Paint;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;

/**
 * A frosted-glass panel: soft shadow, blurred background, translucent fill, a faint sheen on top and a 1 px border.
 * Put content in it as children; the panel doesn't lay them out.
 */
public class Panel extends Component {
    public double radius = Double.NaN;
    public boolean shadow = true;
    /** Off for panels that draw their border on top of their content instead. */
    public boolean border = true;

    /** The blurred background shows through untinted; the panel fill on top gives it its color. */
    private static final Color GLASS_TINT = new Color(255, 255, 255, 255);

    private final Paint sheen = new Paint();
    private final Color clear = new Color();

    public double radius() {
        return Double.isNaN(radius) ? theme().windowRadius : radius;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = radius();

        if (shadow && !t.performanceMode) r.shadow(x, y, width, height, rad, t.shadowBlur, 0, t.shadowOffsetY, t.shadow);
        r.glass(x, y, width, height, rad, GLASS_TINT);
        r.panelFill(x, y, width, height, rad, t.panel);

        clear.set(t.sheenTop.r, t.sheenTop.g, t.sheenTop.b, 0);
        r.rect(x, y, width, Math.min(height, 40), rad, rad, 0, 0, sheen.vertical(t.sheenTop, clear));

        if (border) r.outline(x, y, width, height, rad, t.borderWidth, t.border);
    }
}
