package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.utils.render.color.Color;

import java.util.function.Supplier;

/** A module's warning (like "shaders override the opacity"): an amber line at the top of its panel while it has text. */
public class WarningLine extends Component {
    private static final Color AMBER = new Color(255, 190, 80);
    private static final double BAR = 2, PAD = 5, BOTTOM = 6;

    private final Supplier<String> warning;
    private final TextBlock text;

    public WarningLine(Supplier<String> warning) {
        this.warning = warning;
        this.text = add(new TextBlock(() -> {
            String s = warning.get();
            return s == null ? "" : s;
        }));
        text.color = t -> AMBER;
    }

    private boolean empty() {
        String s = warning.get();
        return s == null || s.isEmpty();
    }

    @Override
    public void layout() {
        text.x = x + BAR + PAD;
        text.y = y + 2;
        text.width = width - BAR - PAD * 2;
        text.layout();
        height = empty() ? 0 : text.height + 4 + BOTTOM;
    }

    @Override
    protected void draw(UiRenderer r) {
        if (empty()) return;
        r.rect(x + 2, y, BAR, height - BOTTOM, BAR / 2, AMBER);
    }
}
