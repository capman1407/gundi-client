package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;

import java.util.function.BooleanSupplier;

/** Shows its child only while {@code condition} holds; takes no space otherwise. */
public class When extends Component {
    private final BooleanSupplier condition;
    private final Component child;

    public When(BooleanSupplier condition, Component child) {
        this.condition = condition;
        this.child = add(child);
    }

    @Override
    public void layout() {
        boolean show = condition.getAsBoolean();
        child.visible = show;
        if (show) {
            child.bounds(x, y, width, child.height);
            child.layout();
        }
        height = show ? child.height : 0;
    }
}
