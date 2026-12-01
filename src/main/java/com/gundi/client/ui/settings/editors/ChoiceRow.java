package com.gundi.client.ui.settings.editors;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.features.UiSounds;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

/** One entry in a picker: an optional item icon, the name, a faint detail, and a check while it's selected. */
public class ChoiceRow extends Component {
    public static final double HEIGHT = 20;
    private static final double ICON = 14, CHECK = 11, SIDE = 4, GAP = 5;

    private final String name, detail;
    private final ItemStack icon;
    private final boolean iconSpace;
    private final BooleanSupplier selected;
    private final Runnable click;

    public ChoiceRow(String name, String detail, ItemStack icon, boolean iconSpace, BooleanSupplier selected, Runnable click) {
        this.name = name;
        this.detail = detail;
        this.icon = icon;
        this.iconSpace = iconSpace;
        this.selected = selected;
        this.click = click;
        this.height = HEIGHT;
        this.focusable = true;
    }

    /** The scrolling list this row is in (found once), so rows out of view can be skipped. */
    private ScrollView view;
    private boolean viewFound;

    private boolean outOfView() {
        if (!viewFound) {
            viewFound = true;
            for (Component p = parent(); p != null; p = p.parent()) {
                if (p instanceof ScrollView sv) {
                    view = sv;
                    break;
                }
            }
        }
        return view != null && (y + height < view.y || y > view.y + view.height);
    }

    // The name and detail, cut with "…" to fit, recomputed only when the room changes. No clip: a clip flushes the
    // batch, which would send every row's icon to vanilla's renderer separately (very slow for long lists).
    private String fittedName, fittedDetail;
    private double fittedFor = -1;

    private void fit(UiRenderer r, Theme t, double room) {
        if (room == fittedFor) return;
        fittedFor = room;
        fittedName = fitText(r, name, t.bodySize, UiFontWeight.MEDIUM, room);
        double left = room - r.textWidth(fittedName, t.bodySize, UiFontWeight.MEDIUM) - GAP;
        fittedDetail = detail == null || detail.isEmpty() || left < 12 ? null : fitText(r, detail, t.badgeSize, UiFontWeight.REGULAR, left);
    }

    private static String fitText(UiRenderer r, String s, double size, UiFontWeight weight, double room) {
        if (r.textWidth(s, size, weight) <= room) return s;
        int end = s.length();
        while (end > 1 && r.textWidth(s.substring(0, end) + "…", size, weight) > room) end--;
        return s.substring(0, end) + "…";
    }

    @Override
    protected void draw(UiRenderer r) {
        if (outOfView()) return;
        Theme t = theme();
        boolean on = selected.getAsBoolean();

        if (on) r.rect(x, y, width, height, t.controlRadius, t.rowEnabled);
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, t.controlRadius, t.rowHover);
            r.popAlpha();
        }

        double tx = x + SIDE;
        if (iconSpace) {
            if (icon != null) r.item(icon, tx, y + (height - ICON) / 2, ICON);
            tx += ICON + GAP;
        }

        double right = x + width - SIDE - CHECK - GAP;
        double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);
        fit(r, t, Math.max(0, right - tx));
        double nw = r.text(fittedName, tx, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, on ? t.text : t.textDim);
        if (fittedDetail != null) {
            double dh = r.lineHeight(t.badgeSize, UiFontWeight.REGULAR);
            r.text(fittedDetail, tx + nw + GAP, y + (height - dh) / 2 + 0.5, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
        }

        if (on) UiIcons.check(r, x + width - SIDE - CHECK, y + (height - CHECK) / 2, CHECK, t.accent2);
        if (focused) drawFocusRing(r, t.controlRadius);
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
        UiSounds.play(UiSounds.Sound.CLICK);
        click.run();
    }

    @Override
    public boolean onKey(int key, int modifiers, boolean repeat) {
        if (repeat || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE)) return false;
        UiSounds.play(UiSounds.Sound.CLICK);
        click.run();
        return true;
    }
}
