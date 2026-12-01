package com.gundi.client.ui.components;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.utils.render.color.Color;

/** A line of text. Its height is one line; set the width yourself or leave it for the parent's layout. */
public class Label extends Component {
    public String text;
    public double size;
    public UiFontWeight weight;
    /** Null uses the theme's text color. */
    public Color color;

    public Label(String text, double size, UiFontWeight weight, Color color) {
        this.text = text;
        this.size = size;
        this.weight = weight;
        this.color = color;
        this.height = size * 1.25;
    }

    @Override
    protected void draw(UiRenderer r) {
        r.text(text, x, y, size, weight, color != null ? color : theme().text);
    }

    @Override
    protected boolean blocksMouse() {
        return false;
    }
}
