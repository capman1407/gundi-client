package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * What a module adds to its GUI v2 settings panel besides its settings (see {@code Module.extras()}):
 * <ul>
 *     <li>controls (lists, buttons…) in a collapsible section at the top of the panel, named {@code title};</li>
 *     <li>help text, opened with the "?" button in the panel header;</li>
 *     <li>a warning, shown as an amber line at the top whenever it isn't empty.</li>
 * </ul>
 * Built fresh each time the panel opens.
 */
public final class ModuleExtras {
    final String title;
    Function<ExtrasContext, Component> content;
    List<String> help;
    Supplier<String> warning;
    boolean plain;

    public ModuleExtras(String title) {
        this.title = title;
    }

    /** The section's controls. The context opens second pages (editors, pickers) in the panel. */
    public ModuleExtras content(Function<ExtrasContext, Component> content) {
        this.content = content;
        return this;
    }

    /** Help lines. They may use the chat markers {@code (highlight)} and {@code (default)}. */
    public ModuleExtras help(List<String> help) {
        this.help = help;
        return this;
    }

    /** Shows the controls without a section header (for a page made only of them, like Friends). */
    public ModuleExtras plain() {
        this.plain = true;
        return this;
    }

    public boolean isPlain() {
        return plain;
    }

    /** A warning that shows while it returns non-empty text. */
    public ModuleExtras warning(Supplier<String> warning) {
        this.warning = warning;
        return this;
    }

    public Function<ExtrasContext, Component> content() {
        return content;
    }

    public List<String> help() {
        return help;
    }

    public Supplier<String> warning() {
        return warning;
    }

    public String title() {
        return title;
    }
}
