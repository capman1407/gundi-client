/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.ui.screens.title;

import com.gundi.client.ui.screens.more.AccountsPanel;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.screens.ClickGuiScreen;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import com.gundi.client.utils.network.UpdateChecker;
import com.gundi.client.utils.render.color.Color;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Gundi's title screen, drawn with GUI v2. Replaces vanilla's {@link net.minecraft.client.gui.screen.TitleScreen}
 * (see {@code MinecraftClientMixin.onSetScreen}) while the "custom-title-screen" config option is on.
 *
 * <p>An animated gradient background, the Gundi logo, a centered stack of buttons, small icon buttons for language,
 * accessibility and mods, the version bottom-left and a short changelog bottom-right.
 *
 * <p>When it opens under the loading screen, the logo is already in place (the loading screen glides its own logo
 * here), and the rest waits for the loading screen to go before sliding in.
 */
public class GundiTitleScreen extends UiScreen {
    /** Shown bottom-right. Newest first; keep it short. */
    private static final String[] CHANGELOG = {
        "First public beta",
        "Glass GUI, themes and HUD editor",
        "Update notice on this screen"
    };

    private static final double BUTTON_W = 210, BUTTON_H = 24, GAP = 6, ICON_SIZE = 20;
    private static final double LOGO_GAP = 26;
    private static final double INTRO_TIME = 0.7, STAGGER = 0.05, SLIDE = 10;

    private final GundiBackground background = new GundiBackground();
    private final List<TitleButton> buttons = new ArrayList<>();
    private final List<IconButton> icons = new ArrayList<>();

    /** Seconds since the intro started. Held at 0 while the loading screen is still on top. */
    private double time;
    private boolean logoFromSplash;

    public GundiTitleScreen() {
        super("Gundi Client");
        parent = null; // the title screen is the bottom of the stack
        logoFromSplash = GundiSplash.isShowing();
    }

    /** Where the logo's top sits on a screen {@code h} UI units tall. The loading screen glides its logo here. */
    public static double logoTop(double h) {
        // Logo, gap, three full rows, a split row, two full rows, then the icon row.
        double stack = GundiLogo.SIZE + LOGO_GAP + 6 * BUTTON_H + 5 * GAP + GAP * 2 + ICON_SIZE;
        return Math.max(16, (h - stack) / 2 - 10);
    }

    @Override
    protected boolean playsOpenSound() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void build(Component root) {
        boolean online = client.isMultiplayerEnabled();

        TitleButton single = button(root, "Singleplayer", UiIcons::person, () -> client.setScreen(new SelectWorldScreen(this)));
        single.primary = true;

        TitleButton multi = button(root, "Multiplayer", UiIcons::globe, () -> {
            Screen next = client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this);
            client.setScreen(next);
        });
        multi.enabled = online;

        TitleButton realms = button(root, "Minecraft Realms", UiIcons::star, () -> client.setScreen(new RealmsMainScreen(this)));
        realms.enabled = online;
        if (!online) multi.tooltip = realms.tooltip = "Multiplayer is disabled for this account";

        TitleButton gui = button(root, "Gundi GUI", UiIcons::palette, () -> client.setScreen(new ClickGuiScreen()));
        gui.accent = true;
        gui.tooltip = "Modules, themes, HUD and configs (Right Shift in game)";

        button(root, "Options", UiIcons::gear, () -> client.setScreen(new OptionsScreen(this, client.options)));
        button(root, "Accounts", UiIcons::keyboard, () -> client.setScreen(AccountsPanel.screen()));

        TitleButton quit = button(root, "Quit Game", UiIcons::close, client::scheduleStop);
        quit.danger = true;

        icon(root, UiIcons::globe, "Language", () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())));
        icon(root, UiIcons::eye, "Accessibility", () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)));
        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            icon(root, UiIcons::folder, "Mods", () -> client.setScreen(ModMenuCompat.modsScreen(this)));
        }

        root.add(new Layout());
        root.add(new UpdateBadge());
    }

    private TitleButton button(Component root, String text, IconButton.Icon icon, Runnable action) {
        TitleButton b = root.add(new TitleButton(text, icon, action));
        buttons.add(b);
        return b;
    }

    private void icon(Component root, IconButton.Icon icon, String tip, Runnable action) {
        IconButton b = root.add(new IconButton(icon, ICON_SIZE, action));
        b.tooltip = tip;
        icons.add(b);
    }

    @Override
    protected void onFrame(double delta) {
        // Under the loading screen: wait, so the buttons slide in once it's gone and they can be seen.
        if (GundiSplash.isShowing()) time = 0;
        else time += delta;

        // Each row slides up and fades in a moment after the one above it.
        double start = logoFromSplash ? 0.05 : 0.25;
        for (int i = 0; i < buttons.size(); i++) buttons.get(i).intro = intro(start + i * STAGGER);
        double iconIntro = intro(start + buttons.size() * STAGGER);
        for (IconButton b : icons) b.visible = iconIntro > 0.01;
    }

    /** 0 to 1, eased, starting {@code delay} seconds after the intro started. */
    private double intro(double delay) {
        double t = Math.max(0, Math.min(1, (time - delay) / INTRO_TIME));
        double u = 1 - t;
        return 1 - u * u * u * u * u;
    }

    // Vanilla draws the panorama here; we cover the whole screen ourselves.
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {}

    @Override
    protected void renderBackground(UiRenderer r, double w, double h) {
        background.render(r, w, h, mouseX(), mouseY());
        r.flush();

        // Logo: already in place when the loading screen handed it over, otherwise it drops in.
        double a = logoFromSplash ? 1 : intro(0);
        if (a > 0) {
            r.pushAlpha(a);
            GundiLogo.draw(r, w / 2, logoTop(h) - (1 - a) * SLIDE * 2, a);
            r.popAlpha();
            r.flush();
        }

        // The version shows on the loading screen too, so it stays put; the changelog fades in.
        r.pushAlpha(logoFromSplash ? 1 : intro(0.5));
        GundiLogo.drawVersion(r, h);
        r.popAlpha();

        double c = intro(0.5);
        if (c > 0) {
            r.pushAlpha(c);
            drawChangelog(r, w, h);
            r.popAlpha();
        }
        r.flush();
    }

    /** A small "What's new" card, bottom-right. */
    private void drawChangelog(UiRenderer r, double w, double h) {
        Theme t = theme();
        double pad = 10, small = 8.5, body = 9.5, cardPad = 7;
        double lh = r.lineHeight(body, UiFontWeight.MEDIUM), slh = r.lineHeight(small, UiFontWeight.REGULAR);

        String head = "What's new";
        double cw = r.textWidth(head, body, UiFontWeight.SEMIBOLD);
        for (String line : CHANGELOG) cw = Math.max(cw, r.textWidth(line, small, UiFontWeight.REGULAR) + 8);
        cw += cardPad * 2;
        double ch = cardPad * 2 + lh + 3 + CHANGELOG.length * (slh + 1);
        double cx = w - pad - cw, cy = h - pad - ch;

        r.rect(cx, cy, cw, ch, t.windowRadius * 0.7, t.panel);
        r.outline(cx, cy, cw, ch, t.windowRadius * 0.7, t.borderWidth, t.border);
        r.rect(cx, cy + cardPad, 2, lh, 1, t.accent);
        r.text(head, cx + cardPad, cy + cardPad, body, UiFontWeight.SEMIBOLD, t.text);

        double ly = cy + cardPad + lh + 3;
        for (String line : CHANGELOG) {
            r.circle(cx + cardPad + 2, ly + slh / 2, 1.3, t.accent2);
            r.text(line, cx + cardPad + 8, ly, small, UiFontWeight.REGULAR, t.textDim);
            ly += slh + 1;
        }
    }

    /**
     * "Update available: v0.2.0" above the version, bottom-left, once {@link UpdateChecker} found a newer release.
     * Clicking it opens the release page in the browser.
     */
    private class UpdateBadge extends Component {
        private static final double H = 16, PAD_X = 7, SIZE = 8.5;

        UpdateBadge() {
            tooltip = "Opens the release page on GitHub";
        }

        private String text(UpdateChecker.Release release) {
            return "Update available: v" + release.version().display();
        }

        @Override
        public void layout() {
            UpdateChecker.Release release = UpdateChecker.available();
            visible = release != null;
            if (!visible) return;

            UiRenderer r = UiRenderer.INSTANCE;
            double h = uiHeight();
            double versionTop = h - 10 - r.lineHeight(8.5, UiFontWeight.REGULAR) - r.lineHeight(9.5, UiFontWeight.MEDIUM) - 1;
            double w = r.textWidth(text(release), SIZE, UiFontWeight.MEDIUM) + PAD_X * 2;
            bounds(10, versionTop - 6 - H, w, H);
        }

        @Override
        protected void draw(UiRenderer r) {
            UpdateChecker.Release release = UpdateChecker.available();
            if (release == null) return;
            Theme t = theme();
            double a = intro(0.5);

            r.pushAlpha(a);
            r.rect(x, y, width, height, H / 2, t.panel);
            r.rect(x, y, width, height, H / 2, scratch.set(t.accent.r, t.accent.g, t.accent.b, (int) (40 + 50 * hover.get())));
            r.outline(x, y, width, height, H / 2, t.borderWidth, t.accent);
            double lh = r.lineHeight(SIZE, UiFontWeight.MEDIUM);
            r.text(text(release), x + PAD_X, y + (H - lh) / 2, SIZE, UiFontWeight.MEDIUM, t.text);
            r.popAlpha();
        }

        @Override
        public CursorStyle cursor() {
            return CursorStyle.Click;
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            return button == 0;
        }

        @Override
        public void onMouseUp(double mx, double my, int button) {
            UpdateChecker.Release release = UpdateChecker.available();
            if (release != null && contains(mx, my)) Util.getOperatingSystem().open(release.url());
        }
    }

    private final Color scratch = new Color();

    /** Places the buttons under the logo. Draws nothing and lets the mouse through. */
    private class Layout extends Component {
        @Override
        public void layout() {
            double w = uiWidth(), h = uiHeight();
            double x = (w - BUTTON_W) / 2;
            double y = logoTop(h) + GundiLogo.SIZE + LOGO_GAP;
            double half = (BUTTON_W - GAP) / 2;

            // Order matches build(): single, multi, realms, gui, options, accounts, quit.
            TitleButton single = buttons.get(0), multi = buttons.get(1), realms = buttons.get(2), gui = buttons.get(3);
            TitleButton options = buttons.get(4), accounts = buttons.get(5), quit = buttons.get(6);

            single.bounds(x, y, BUTTON_W, BUTTON_H);
            y += BUTTON_H + GAP;
            multi.bounds(x, y, BUTTON_W, BUTTON_H);
            y += BUTTON_H + GAP;
            realms.bounds(x, y, BUTTON_W, BUTTON_H);
            y += BUTTON_H + GAP * 2;
            gui.bounds(x, y, BUTTON_W, BUTTON_H);
            y += BUTTON_H + GAP;
            options.bounds(x, y, half, BUTTON_H);
            accounts.bounds(x + half + GAP, y, half, BUTTON_H);
            y += BUTTON_H + GAP;
            quit.bounds(x, y, BUTTON_W, BUTTON_H);
            y += BUTTON_H + GAP * 2;

            double iconsW = icons.size() * ICON_SIZE + (icons.size() - 1) * GAP;
            double ix = (w - iconsW) / 2;
            for (IconButton b : icons) {
                b.bounds(ix, y, ICON_SIZE, ICON_SIZE);
                ix += ICON_SIZE + GAP;
            }
        }

        @Override
        protected boolean blocksMouse() {
            return false;
        }
    }
}
