package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;

import java.util.List;

/** A module's help text in a soft box at the top of its panel. The "?" header button slides it open and shut. */
public class HelpBox extends Component {
    private static final double PAD = 6, BOTTOM = 6;

    private final TextBlock text;
    private final AnimatedFloat open = AnimatedFloat.spring(SpringConfig.SOFT, 0);
    private boolean shown;

    public HelpBox(List<String> lines) {
        text = add(new TextBlock(String.join("\n", lines)));
    }

    public void toggle() {
        shown = !shown;
    }

    public boolean isShown() {
        return shown;
    }

    @Override
    public void layout() {
        text.x = x + PAD;
        text.y = y + PAD;
        text.width = width - PAD * 2;
        text.layout();
        text.visible = open.get() > 0.01;
        height = (text.height + PAD * 2 + BOTTOM) * Math.max(0, open.get());
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        open.update(delta, shown ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        r.pushClip(x, y, width, Math.max(0, height), 0);
        double boxH = text.height + PAD * 2;
        r.rect(x, y, width, boxH, theme().controlRadius, theme().surface);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popClip();
    }
}
