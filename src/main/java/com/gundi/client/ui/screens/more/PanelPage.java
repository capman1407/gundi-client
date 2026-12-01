package com.gundi.client.ui.screens.more;

import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.settings.SettingsPopout;

import java.util.function.Supplier;

/**
 * A ClickGUI page that's one settings panel, centered under the top bar (Client settings, Friends, Path Manager).
 * Its close button and Esc go back to the Modules tab; Esc first steps back out of any editor page.
 */
public class PanelPage extends Page {
    private static final double TOP_GAP = 18;

    private final SettingsPopout popout = add(new SettingsPopout());
    private final Supplier<SettingsPopout.Subject> subject;
    private final double panelWidth;
    private final Runnable leave;
    private boolean switchingAway;

    /** {@code leave} switches back to the Modules tab. */
    public PanelPage(Supplier<SettingsPopout.Subject> subject, double panelWidth, Runnable leave) {
        super(false);
        this.subject = subject;
        this.panelWidth = panelWidth;
        this.leave = leave;
    }

    @Override
    public void setActive(boolean active) {
        boolean was = isActive();
        super.setActive(active);

        if (active && !was) {
            SettingsPopout.Subject s = subject.get();
            Runnable own = s.onCloseAction();
            // The panel's close button leaves the page; switching tabs closes the panel without leaving again.
            s.onClose(() -> {
                if (own != null) own.run();
                if (!switchingAway) leave.run();
            });
            popout.showCentered(s, panelWidth, 8 + theme().topBarHeight + TOP_GAP);
        } else if (!active && was) {
            switchingAway = true;
            popout.close();
            switchingAway = false;
        }
    }

    /** Esc: back out of an editor page, else back to Modules. */
    public boolean onEscape() {
        if (popout.back()) return true;
        leave.run();
        return true;
    }
}
