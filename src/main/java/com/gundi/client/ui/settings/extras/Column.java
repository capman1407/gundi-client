package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;

/** Stacks its visible children top to bottom at its full width; its height follows them. */
public class Column extends Component {
    public double spacing = 4, padding = 0;

    public Column() {}

    public Column(Component... children) {
        for (Component c : children) add(c);
    }

    @Override
    public void layout() {
        double cy = y + padding;
        boolean any = false;

        for (Component c : children()) {
            if (!c.visible) continue;
            c.x = x + padding;
            c.y = cy;
            c.width = width - padding * 2;
            c.layout();
            cy += c.height + spacing;
            any = true;
        }

        height = cy - y - (any ? spacing : 0) + padding;
    }
}
