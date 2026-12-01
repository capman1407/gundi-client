package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.core.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Buttons side by side, sharing the width equally. Labels can change (Pause/Resume). */
public class ButtonRow extends Component {
    private static final double GAP = 4, HEIGHT = 18;

    private final List<Button> buttons = new ArrayList<>();
    private final List<Supplier<String>> labels = new ArrayList<>();

    public ButtonRow() {
        height = HEIGHT;
    }

    public ButtonRow button(String label, Runnable action) {
        return button(() -> label, action, null);
    }

    public ButtonRow button(Supplier<String> label, Runnable action, String tooltip) {
        Button b = add(new Button(label.get(), action));
        b.tooltip = tooltip;
        buttons.add(b);
        labels.add(label);
        return this;
    }

    /** Makes the last button added the accented one. */
    public ButtonRow primary() {
        if (!buttons.isEmpty()) buttons.get(buttons.size() - 1).primary = true;
        return this;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        for (int i = 0; i < buttons.size(); i++) buttons.get(i).text = labels.get(i).get();
    }

    @Override
    public void layout() {
        int n = buttons.size();
        double bw = n == 0 ? 0 : (width - GAP * (n - 1)) / n;
        for (int i = 0; i < n; i++) buttons.get(i).bounds(x + i * (bw + GAP), y, bw, height);
        super.layout();
    }
}
