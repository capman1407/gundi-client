package com.gundi.client.ui.screens.configs;

import com.gundi.client.settings.Setting;
import com.gundi.client.systems.profiles.Profile;
import com.gundi.client.systems.profiles.Profiles;
import com.gundi.client.ui.anim.AnimatedColor;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.ConfirmDialog;
import com.gundi.client.ui.components.ContextMenu;
import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.features.ProfileActions;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

/**
 * One profile in the Configs tab: its name, chips for what it saves (click to toggle), and Load, Save and a "…" menu
 * with Rename, Duplicate, Export and Delete. The active profile is highlighted. Save asks for a second click,
 * because it overwrites what the profile had.
 */
class ProfileRow extends Component {
    static final double HEIGHT = 44;
    private static final double PAD = 10, BAR_W = 2.5, CHIP_H = 13, CHIP_PAD = 5, CHIP_GAP = 4, DOTS = 18;
    private static final double BUTTON_W = 52, BUTTON_H = 20, NAME_FIELD_W = 170, CONFIRM_TIME = 2.5;
    private static final String SAVE = "Save", CONFIRM = "Sure?";

    final Profile profile;
    private final Button load, save;
    private final IconButton more;
    private final Chip[] chips;
    private TextField nameField;
    private boolean renameDone;
    private double confirmLeft;

    private final AnimatedFloat activeFill;
    private final AnimatedFloat bar = AnimatedFloat.spring(SpringConfig.BOUNCY, 0);

    ProfileRow(Profile profile) {
        this.profile = profile;
        this.height = HEIGHT;

        boolean active = ProfileActions.isActive(profile);
        activeFill = AnimatedFloat.tween(theme().fadeTime, Easing.OUT_CUBIC, active ? 1 : 0);
        bar.snap(active ? 1 : 0);

        load = add(new Button("Load", () -> {
            ProfileActions.load(profile);
            Toasts.show("Loaded ", profile.name.get());
        }));
        load.tooltip = "Load this profile's saved settings";

        save = add(new Button(SAVE, this::saveClicked));
        save.tooltip = "Save your current setup into this profile";

        more = add(new IconButton(UiIcons::dots, DOTS, this::openMenu));
        more.tooltip = "More";

        chips = new Chip[] {
            add(new Chip("Modules", profile.modules)),
            add(new Chip("HUD", profile.hud)),
            add(new Chip("Macros", profile.macros)),
            add(new Chip("Waypoints", profile.waypoints))
        };
    }

    // Actions

    private void saveClicked() {
        if (confirmLeft <= 0) {
            confirmLeft = CONFIRM_TIME;
            save.text = CONFIRM;
            return;
        }

        confirmLeft = 0;
        save.text = SAVE;
        ProfileActions.save(profile);
        Toasts.show("Saved ", profile.name.get());
    }

    private void openMenu() {
        UiScreen screen = screen();
        if (screen == null) return;

        screen.openLayer(new ContextMenu(more.x, more.y + more.height + 2)
            .action("Rename", this::startRename)
            .action("Duplicate", () -> {
                Profile copy = ProfileActions.duplicate(profile);
                Toasts.show("Duplicated as ", copy.name.get());
            })
            .action("Export…", () -> {
                String error = ProfileActions.export(profile);
                if (error != null) Toasts.error(error);
            })
            .separator()
            .action("Delete…", this::confirmDelete));
    }

    private void confirmDelete() {
        UiScreen screen = screen();
        if (screen == null) return;

        String name = profile.name.get();
        screen.openLayer(new ConfirmDialog("Delete " + name + "?", "This removes the profile and its saved files.", "Delete", () -> {
            ProfileActions.delete(profile);
            Toasts.show("Deleted ", name);
        }));
    }

    void startRename() {
        if (nameField != null) return;

        nameField = add(new TextField(profile.name.get()));
        nameField.filter = Utils::nameFilter;
        nameField.maxLength = 48;
        nameField.selectAll();
        nameField.onCommit = text -> {
            String error = ProfileActions.rename(profile, text);
            if (error != null) Toasts.error(error);
            renameDone = true; // removed on the next update, not while the screen is changing focus
        };
        nameField.requestFocus();
    }

    // Layout and drawing

    @Override
    public void layout() {
        Theme t = theme();
        double cy = y + HEIGHT / 2;

        more.bounds(x + width - PAD - DOTS, cy - DOTS / 2, DOTS, DOTS);
        save.bounds(more.x - 6 - BUTTON_W, cy - BUTTON_H / 2, BUTTON_W, BUTTON_H);
        load.bounds(save.x - 6 - BUTTON_W, cy - BUTTON_H / 2, BUTTON_W, BUTTON_H);

        UiRenderer r = UiRenderer.INSTANCE;
        double cx = x + PAD + BAR_W + 6;
        for (Chip chip : chips) {
            double cw = r.textWidth(chip.label, t.badgeSize, UiFontWeight.MEDIUM) + CHIP_PAD * 2;
            chip.bounds(cx, y + HEIGHT - 8 - CHIP_H, cw, CHIP_H);
            cx += cw + CHIP_GAP;
        }

        if (nameField != null) nameField.bounds(x + PAD + BAR_W + 2, y + 4, Math.min(NAME_FIELD_W, load.x - x - PAD * 2), TextField.HEIGHT);

        super.layout();
    }

    @Override
    protected void update(double delta) {
        super.update(delta);
        boolean active = ProfileActions.isActive(profile);
        activeFill.update(delta, active ? 1 : 0);
        bar.update(delta, active ? 1 : 0);

        if (confirmLeft > 0 && (confirmLeft -= delta) <= 0) save.text = SAVE;
        load.primary = active;

        if (renameDone) {
            renameDone = false;
            remove(nameField);
            nameField = null;
        }
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double rad = t.rowRadius;

        r.rect(x, y, width, height, rad, t.surface);
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, rad, t.rowHover);
            r.popAlpha();
        }
        if (activeFill.get() > 0) {
            r.pushAlpha(activeFill.get());
            r.rect(x, y, width, height, rad, t.rowEnabled);
            r.outline(x, y, width, height, rad, t.borderWidth, t.borderFocused);
            r.popAlpha();
        } else {
            r.outline(x, y, width, height, rad, t.borderWidth, t.border);
        }

        double b = bar.get();
        if (b > 0.001) {
            double bh = (HEIGHT - 16) * b;
            r.rect(x + PAD - 3, y + (HEIGHT - bh) / 2, BAR_W, bh, BAR_W / 2, t.accent);
        }

        if (nameField == null) {
            double nx = x + PAD + BAR_W + 6, ny = y + 8;
            double nw = r.text(profile.name.get(), nx, ny, t.moduleSize, UiFontWeight.MEDIUM, t.text);

            if (ProfileActions.isActive(profile)) {
                String tag = "Active";
                double tw = r.textWidth(tag, t.badgeSize, UiFontWeight.MEDIUM) + CHIP_PAD * 2;
                double ty = ny + (r.lineHeight(t.moduleSize, UiFontWeight.MEDIUM) - CHIP_H) / 2;
                r.rect(nx + nw + 6, ty, tw, CHIP_H, CHIP_H / 2, t.accent);
                r.text(tag, nx + nw + 6 + CHIP_PAD, ty + (CHIP_H - r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM)) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.text);
            }
        }
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        // Double-click the name to rename.
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || my > y + HEIGHT / 2 || mx > load.x) return true;

        long now = System.currentTimeMillis();
        if (now - lastNameClick < DOUBLE_CLICK_MS) startRename();
        lastNameClick = now;
        return true;
    }

    private long lastNameClick;
    private static final long DOUBLE_CLICK_MS = 300;

    /** A small pill for one thing the profile can save. Click to switch it on or off. */
    private static class Chip extends Component {
        final String label;
        final Setting<Boolean> setting;
        private final AnimatedColor fill, text;

        Chip(String label, Setting<Boolean> setting) {
            this.label = label;
            this.setting = setting;
            this.tooltip = "Click to choose whether this profile saves " + label.toLowerCase();
            Theme t = theme();
            fill = new AnimatedColor(setting.get() ? t.rowEnabled : t.surface, t.fadeTime, Easing.OUT_CUBIC);
            text = new AnimatedColor(setting.get() ? t.accent2 : t.textFaint, t.fadeTime, Easing.OUT_CUBIC);
        }

        @Override
        protected void update(double delta) {
            super.update(delta);
            Theme t = theme();
            boolean on = setting.get();
            fill.update(delta, on ? t.rowEnabled : t.panel);
            text.update(delta, on ? t.accent2 : (hovered ? t.textDim : t.textFaint));
        }

        @Override
        protected void draw(UiRenderer r) {
            Theme t = theme();
            r.rect(x, y, width, height, height / 2, fill.get());
            r.outline(x, y, width, height, height / 2, t.borderWidth, setting.get() ? t.borderFocused : t.border);
            double lh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
            r.text(label, x + CHIP_PAD, y + (height - lh) / 2, t.badgeSize, UiFontWeight.MEDIUM, text.get());
        }

        @Override
        public CursorStyle cursor() {
            return CursorStyle.Click;
        }

        @Override
        public boolean onMouseDown(double mx, double my, int button) {
            return button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        }

        @Override
        public void onMouseUp(double mx, double my, int button) {
            if (!contains(mx, my)) return;
            UiSounds.toggle(!setting.get());
            setting.set(!setting.get());
            Profiles.get().save();
        }
    }
}
