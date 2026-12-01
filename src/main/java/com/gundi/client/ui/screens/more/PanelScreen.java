package com.gundi.client.ui.screens.more;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.screens.title.GundiBackground;
import com.gundi.client.ui.screens.title.GundiTitleScreen;
import com.gundi.client.ui.settings.SettingsPopout;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Supplier;

/**
 * A GUI v2 screen that's one settings panel in the middle (Accounts, Proxies): the menu or game behind it, dimmed.
 * Esc steps back out of a form page first, then closes; so does the panel's close button.
 */
public class PanelScreen extends UiScreen {
    private static final double WIDTH = 320, TOP = 36;

    private final Supplier<SettingsPopout.Subject> subject;
    private final GundiBackground background;
    private SettingsPopout popout;
    private boolean shown;

    public PanelScreen(String title, Supplier<SettingsPopout.Subject> subject) {
        super(title);
        this.subject = subject;
        // Opened from Gundi's title screen: keep its animated background behind the panel.
        this.background = parent instanceof GundiTitleScreen ? new GundiBackground() : null;
    }

    @Override
    protected void build(Component root) {
        popout = root.add(new SettingsPopout());
    }

    @Override
    protected void onFrame(double delta) {
        if (shown) return;
        shown = true;
        SettingsPopout.Subject s = subject.get();
        Runnable own = s.onCloseAction();
        s.onClose(() -> {
            if (own != null) own.run();
            close();
        });
        popout.showCentered(s, WIDTH, TOP);
    }

    @Override
    protected boolean onEscape() {
        if (popout.back()) return true;
        popout.close();
        return true;
    }

    // Vanilla draws the panorama here; with Gundi's own background we cover the screen ourselves.
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (background == null) super.renderBackground(context, mouseX, mouseY, deltaTicks);
    }

    @Override
    protected void renderBackground(UiRenderer r, double w, double h) {
        if (background != null) {
            background.render(r, w, h, mouseX(), mouseY());
            r.flush();
        }
        super.renderBackground(r, w, h);
    }
}
