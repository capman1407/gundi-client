package com.gundi.client.ui.screens.configs;

import com.gundi.client.GundiClient;
import com.gundi.client.systems.profiles.Profile;
import com.gundi.client.systems.profiles.Profiles;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.components.Page;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.features.ProfileActions;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;

import java.io.IOException;
import java.util.List;

/**
 * The Configs tab: a glass panel listing profiles. Save the current setup as a new profile, import one
 * from a file, or open the profiles folder; each profile row has its own actions. The list follows changes made
 * anywhere (the .profiles command, say).
 */
public class ConfigsPage extends Page {
    private static final double TOP_GAP = 18, MARGIN = 12, PAD = 12, HEADER_H = 58, ICON = 20, BUTTON_H = 20, EMPTY_H = 60;
    private static final String TITLE = "Configs", SUBTITLE = "Profiles save your modules, HUD, macros and waypoints.";
    private static final String EMPTY = "No profiles yet. Save as new keeps your current setup.";

    private final Panel panel = add(new ConfigsPanel());
    private final Button saveNew, importButton;
    private final IconButton folder;
    private final ScrollView list = panel.add(new ScrollView());
    private final AnimatedFloat panelH = AnimatedFloat.spring(SpringConfig.SOFT, HEADER_H + EMPTY_H);
    private boolean sized;

    private Profile renameAfterRebuild;

    public ConfigsPage() {
        super(false);
        panel.border = false;

        saveNew = panel.add(new Button("Save as new", () -> {
            Profile p = ProfileActions.saveAsNew();
            renameAfterRebuild = p;
            Toasts.show("Saved as ", p.name.get());
        }));
        saveNew.primary = true;
        saveNew.tooltip = "Save your current modules and HUD as a new profile";

        importButton = panel.add(new Button("Import", this::importProfile));
        importButton.tooltip = "Add a profile from an exported .nbt file";

        folder = panel.add(new IconButton(UiIcons::folder, ICON, ProfileActions::openFolder));
        folder.tooltip = "Open the profiles folder";

        list.spacing = 5;
        list.padding = 4;
        rebuild();
    }

    private void importProfile() {
        try {
            Profile p = ProfileActions.importProfile();
            if (p != null) Toasts.show("Imported ", p.name.get());
        } catch (IOException e) {
            GundiClient.LOG.error("Could not import profile", e);
            Toasts.error("Import failed: " + e.getMessage());
        }
    }

    // Rows follow the profile list.

    private boolean rowsMatchProfiles() {
        List<Profile> profiles = Profiles.get().getAll();
        List<Component> rows = list.children();
        if (rows.size() != profiles.size()) return false;
        for (int i = 0; i < rows.size(); i++) {
            if (((ProfileRow) rows.get(i)).profile != profiles.get(i)) return false;
        }
        return true;
    }

    private void rebuild() {
        list.clear();
        for (Profile p : Profiles.get().getAll()) {
            ProfileRow row = list.add(new ProfileRow(p));
            if (p == renameAfterRebuild) row.startRename();
        }
        renameAfterRebuild = null;
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        if (!rowsMatchProfiles()) rebuild();
        panelH.update(delta);
    }

    @Override
    public void layout() {
        UiScreen screen = screen();
        if (screen == null) return;
        Theme t = theme();
        double sw = screen.uiWidth(), sh = screen.uiHeight();

        double w = Math.min(t.configsWidth, sw - MARGIN * 2);
        double px = (sw - w) / 2, top = 8 + t.topBarHeight + TOP_GAP;
        double maxH = sh - top - MARGIN;

        // Measure the rows first; the panel grows and shrinks to fit them (up to the screen).
        list.bounds(px + PAD - list.padding, top + HEADER_H, w - PAD * 2 + list.padding * 2, Math.max(0, maxH - HEADER_H - PAD / 2));
        list.layout();
        double content = list.children().isEmpty() ? EMPTY_H : list.contentHeight() + PAD / 2;
        double target = Math.min(HEADER_H + content, maxH);
        panelH.set(target);
        if (!sized) {
            panelH.snap(target);
            sized = true;
        }

        panel.bounds(px, top, w, panelH.get());
        list.height = Math.max(0, panelH.get() - HEADER_H - PAD / 2);
        list.fadeColor = t.panel;

        double by = top + PAD;
        folder.bounds(px + w - PAD - ICON, by + (BUTTON_H - ICON) / 2, ICON, ICON);
        double iw = importButton.preferredWidth(), sn = saveNew.preferredWidth();
        importButton.bounds(folder.x - 6 - iw, by, iw, BUTTON_H);
        saveNew.bounds(importButton.x - 6 - sn, by, sn, BUTTON_H);

        super.layout(); // fills the screen, then lays out the panel's children
    }

    /** The glass panel, plus the header text and the empty message under its children. */
    private final class ConfigsPanel extends Panel {
        ConfigsPanel() {
            border = false; // drawn over the rows instead
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double x = this.x + PAD, y = this.y + PAD;

            r.text(TITLE, x, y + 1, t.titleSize, UiFontWeight.SEMIBOLD, t.text);
            double th = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            r.text(SUBTITLE, x, y + th + 5, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
            r.rect(this.x + PAD, this.y + HEADER_H - 7, width - PAD * 2, 1, 0, t.border);

            if (list.children().isEmpty()) {
                double lh = r.lineHeight(t.bodySize, UiFontWeight.REGULAR);
                double tw = r.textWidth(EMPTY, t.bodySize, UiFontWeight.REGULAR);
                r.text(EMPTY, this.x + (width - tw) / 2, this.y + HEADER_H + (EMPTY_H - lh) / 2 - 4, t.bodySize, UiFontWeight.REGULAR, t.textDim);
            }
        }

        @Override
        protected void drawOver(UiRenderer r) {
            r.outline(x, y, width, height, radius(), theme().borderWidth, theme().border);
            r.flush();
        }
    }
}
