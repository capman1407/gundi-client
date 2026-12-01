package com.gundi.client.ui.screens;

import com.gundi.client.ui.anim.AnimSpeed;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.Label;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Layer;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import com.gundi.client.utils.misc.CursorStyle;

/**
 * Phase 2 demo, opened with {@code .gundi uidemo}: the three spring presets on buttons, the animation speed setting,
 * tooltips, Tab focus, a modal popup layer, a scroll view, and the screen's open/close animation.
 */
public class ComponentDemoScreen extends UiScreen {
    private static final double PANEL_W = 320, PANEL_H = 300, BUTTON_W = 92, GAP = 8;
    private static final double[] SPEEDS = {1, 2, 0, 0.5};

    private DemoPanel panel;

    public ComponentDemoScreen() {
        super("GUI v2 component demo");
    }

    @Override
    protected void build(Component root) {
        panel = root.add(new DemoPanel());
    }

    @Override
    protected void onCloseStart() {
        panel.popIn.set(0);
    }

    private class DemoPanel extends Panel {
        /** Pops in with a bouncy spring when the screen opens. */
        final AnimatedFloat popIn = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);

        final Label title = add(new Label("Component demo", theme().titleSize, UiFontWeight.SEMIBOLD, null));
        final Label hint = add(new Label("Tab moves focus  ·  Enter presses  ·  Esc closes the popup, then the screen",
            theme().descriptionSize, UiFontWeight.REGULAR, theme().textFaint));

        final Button snappy = add(springButton("Snappy", SpringConfig.SNAPPY, "No overshoot: hover nudges, highlights"));
        final Button bouncy = add(springButton("Bouncy", SpringConfig.BOUNCY, "A small overshoot: pop-ins, toggle knobs"));
        final Button soft = add(springButton("Soft", SpringConfig.SOFT, "Slow and smooth: panels sliding out"));

        final Button speed = add(new Button("", this::cycleSpeed));
        final Button popup = add(new Button("Open popup", this::openPopup));
        final ScrollView list = add(new ScrollView());

        DemoPanel() {
            popIn.set(1);
            popup.primary = true;
            speed.tooltip = "Saved to gui/theme.json. Off makes everything instant.";
            list.radius = theme().rowRadius;
            list.fadeColor = theme().panel;
            list.tooltip = "Scroll it, or drag the scrollbar";

            for (int i = 1; i <= 40; i++) list.add(new DemoRow("Row " + i + (i % 7 == 0 ? "  ·  a longer row to check clipping" : "")));
            updateSpeedLabel();
        }

        private Button springButton(String name, SpringConfig spring, String tip) {
            Button b = new Button(name, spring, () -> {});
            b.tooltip = tip;
            return b;
        }

        @Override
        public void layout() {
            Theme t = theme();
            UiScreen screen = ComponentDemoScreen.this;

            bounds((screen.uiWidth() - PANEL_W) / 2, (screen.uiHeight() - PANEL_H) / 2, PANEL_W, PANEL_H);

            double px = x + t.padding * 1.5, inner = width - t.padding * 3;
            double cy = y + t.padding * 1.5;

            title.bounds(px, cy, inner, title.height);
            cy += title.height + GAP;

            snappy.bounds(px, cy, BUTTON_W, t.rowHeight);
            bouncy.bounds(px + BUTTON_W + GAP, cy, BUTTON_W, t.rowHeight);
            soft.bounds(px + (BUTTON_W + GAP) * 2, cy, BUTTON_W, t.rowHeight);
            cy += t.rowHeight + GAP;

            speed.bounds(px, cy, BUTTON_W * 2 + GAP, t.rowHeight);
            popup.bounds(px + (BUTTON_W + GAP) * 2, cy, BUTTON_W, t.rowHeight);
            cy += t.rowHeight + GAP;

            double hintH = hint.height;
            list.bounds(px, cy, inner, y + height - t.padding * 1.5 - hintH - GAP - cy);
            hint.bounds(px, y + height - t.padding * 1.5 - hintH, inner, hintH);

            super.layout();
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            popIn.update(delta);
        }

        @Override
        protected void draw(UiRenderer r) {
            // Scale from 0.92 to 1 around the center; the screen's own fade handles the opacity.
            double p = popIn.get();
            r.pushTransform();
            r.scale(0.92 + 0.08 * p, x + width / 2, y + height / 2);
            super.draw(r);
        }

        @Override
        protected void drawOver(UiRenderer r) {
            r.popTransform();
        }

        private void cycleSpeed() {
            Theme t = ThemeManager.get();
            int i = 0;
            while (i < SPEEDS.length && SPEEDS[i] != t.animationSpeed) i++;
            t.animationSpeed = SPEEDS[(i + 1) % SPEEDS.length];

            ThemeManager.apply();
            ThemeManager.save();
            updateSpeedLabel();
        }

        private void updateSpeedLabel() {
            double s = AnimSpeed.get();
            String value = s == Math.floor(s) ? String.valueOf((int) s) : String.valueOf(s);
            speed.text = AnimSpeed.isOff() ? "Animation speed: off" : "Animation speed: " + value + "×";
        }

        private void openPopup() {
            Layer layer = openLayer(new Layer());
            layer.modal = true;
            layer.add(new PopupCard(layer));
        }
    }

    /** A small modal card. Esc, the Close button or a click outside closes it. */
    private class PopupCard extends Panel {
        private static final double W = 200, H = 96;

        final Label title = add(new Label("A modal layer", theme().titleSize, UiFontWeight.SEMIBOLD, null));
        final Label body = add(new Label("It scales and fades in, and blocks the panel below.", theme().descriptionSize, UiFontWeight.REGULAR, theme().textDim));
        final Button close;

        PopupCard(Layer layer) {
            close = add(new Button("Close", layer::close));
            close.primary = true;
        }

        @Override
        public void layout() {
            Theme t = theme();
            UiScreen screen = ComponentDemoScreen.this;
            bounds((screen.uiWidth() - W) / 2, (screen.uiHeight() - H) / 2, W, H);

            double px = x + t.padding * 1.5;
            title.bounds(px, y + t.padding * 1.5, W, title.height);
            body.bounds(px, title.y + title.height + 4, W, body.height);
            close.bounds(x + W - t.padding * 1.5 - 70, y + H - t.padding * 1.5 - t.rowHeight, 70, t.rowHeight);

            super.layout();
        }
    }

    /** A list row with a hover fade and a 2 px nudge to the right. */
    private static class DemoRow extends Component {
        private final String text;
        private final AnimatedFloat nudge = AnimatedFloat.spring(SpringConfig.SNAPPY, 0);

        DemoRow(String text) {
            this.text = text;
            this.height = theme().rowHeight;
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            nudge.update(delta, hovered ? theme().hoverNudge : 0);
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            if (hover.get() > 0) {
                r.pushAlpha(hover.get());
                r.rect(x, y, width, height, t.rowRadius, t.rowHover);
                r.popAlpha();
            }

            double th = r.lineHeight(t.moduleSize, UiFontWeight.MEDIUM);
            r.text(text, x + t.padding + nudge.get(), y + (height - th) / 2, t.moduleSize, UiFontWeight.MEDIUM, hovered ? t.text : t.textDim);
        }

        @Override
        public CursorStyle cursor() {
            return CursorStyle.Click;
        }
    }
}
