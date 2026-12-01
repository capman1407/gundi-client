package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;

import java.util.function.Supplier;

/** Lets a module's extra controls (or a setting's editor) open a page in its settings panel, sliding in with a back arrow. */
public interface ExtrasContext {
    /**
     * Slides to a page titled {@code title} showing what {@code body} builds. {@code onClose} (may be null) runs when
     * the page goes away: the back arrow, Esc, or the panel closing. Pages stack: opening one from a page goes deeper.
     */
    void openPage(String title, Supplier<Component> body, Runnable onClose);

    default void openPage(String title, Supplier<Component> body) {
        openPage(title, body, null);
    }

    /** Back one page. */
    void back();

    /** The settings panel {@code c} is in, or null if it isn't in one. */
    static ExtrasContext of(Component c) {
        for (Component p = c; p != null; p = p.parent()) {
            if (p instanceof ExtrasContext context) return context;
        }
        return null;
    }
}
