package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.components.IconButton;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.ScrollView;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;
import com.gundi.client.renderer.Texture;
import com.gundi.client.utils.misc.CursorStyle;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * One item in a list: an optional color dot, a title with a dim subtitle beside it, and small icon actions on the
 * right. A dimmed row (say, a waypoint in another dimension) draws its text faint.
 */
public class ListRow extends Component {
    public static final double HEIGHT = 20, ICON = 15;
    private static final double DOT = 6, ITEM = 14, GAP = 5, ACTION_GAP = 1, SIDE = 4;

    private final Supplier<String> title;
    private Supplier<String> subtitle;
    private Supplier<Color> dot;
    private ItemStack item;
    private Supplier<Texture> head;
    private BooleanSupplier headRotated = () -> false;
    private Runnable click;
    private BooleanSupplier selected = () -> false;
    private Supplier<String> badge;
    private Supplier<Color> badgeColor;
    private BooleanSupplier dimmed = () -> false;
    private final List<Component> actions = new ArrayList<>();

    public ListRow(Supplier<String> title) {
        this.title = title;
        this.height = HEIGHT;
    }

    public ListRow(String title) {
        this(() -> title);
    }

    public ListRow subtitle(Supplier<String> subtitle) {
        this.subtitle = subtitle;
        return this;
    }

    /** A player head (or any square texture) before the name. */
    public ListRow head(Supplier<Texture> texture, BooleanSupplier rotated) {
        this.head = texture;
        this.headRotated = rotated;
        return this;
    }

    /** Clicking the row (not its actions) runs this. */
    public ListRow onClick(Runnable click) {
        this.click = click;
        return this;
    }

    /** Highlights the row while this is true (the one being edited, say). */
    /** A small colored pill on the right, before the actions ("In use", "42 ms"…). Hidden while the text is empty. */
    public ListRow badge(Supplier<String> text, Supplier<Color> color) {
        this.badge = text;
        this.badgeColor = color;
        return this;
    }

    public ListRow selected(BooleanSupplier selected) {
        this.selected = selected;
        return this;
    }

    public ListRow item(ItemStack stack) {
        this.item = stack;
        return this;
    }

    public ListRow dot(Supplier<Color> color) {
        this.dot = color;
        return this;
    }

    public ListRow dimmed(BooleanSupplier dimmed) {
        this.dimmed = dimmed;
        return this;
    }

    public ListRow tooltip(String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    /** An icon button. Actions are added left to right. */
    public ListRow action(IconButton.Icon icon, String tooltip, Runnable action) {
        IconButton b = add(new IconButton(icon, ICON, action));
        b.tooltip = tooltip;
        actions.add(b);
        return this;
    }

    /** An icon that's bright while {@code on} and faint while off; clicking runs {@code flip}. */
    public ListRow toggle(IconButton.Icon icon, BooleanSupplier on, Runnable flip, String tipOn, String tipOff) {
        actions.add(add(new ToggleIcon(icon, ICON, on, flip, tipOn, tipOff)));
        return this;
    }

    /** A trash icon that asks "Sure?" before deleting. */
    public ListRow delete(Runnable action) {
        actions.add(add(new DeleteButton(ICON, action)));
        return this;
    }

    @Override
    public void layout() {
        double ax = x + width - SIDE;
        for (int i = actions.size() - 1; i >= 0; i--) {
            Component a = actions.get(i);
            double w = a instanceof DeleteButton d ? d.preferredWidth() : ICON;
            ax -= w;
            a.bounds(ax, y + (height - ICON) / 2, w, ICON);
            ax -= ACTION_GAP;
        }
        super.layout();
    }

    private double actionsLeft() {
        return actions.isEmpty() ? x + width - SIDE : actions.get(0).x;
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

    // Text is cut with "…" rather than clipped: a clip flushes the batch, which would draw each row's icon on its own.
    private String fitSource, fitResult;
    private double fitRoom = -1, fitSize;

    private String fit(UiRenderer r, String s, double size, UiFontWeight weight, double room) {
        if (s.equals(fitSource) && room == fitRoom && size == fitSize) return fitResult;
        fitSource = s;
        fitRoom = room;
        fitSize = size;
        if (r.textWidth(s, size, weight) <= room) return fitResult = s;
        int end = s.length();
        while (end > 1 && r.textWidth(s.substring(0, end) + "…", size, weight) > room) end--;
        return fitResult = s.substring(0, end) + "…";
    }

    @Override
    protected void draw(UiRenderer r) {
        if (outOfView()) return;
        Theme t = theme();
        if (selected.getAsBoolean()) r.rect(x, y, width, height, t.controlRadius, t.rowEnabled);
        if (hover.get() > 0) {
            r.pushAlpha(hover.get());
            r.rect(x, y, width, height, t.controlRadius, t.rowHover);
            r.popAlpha();
        }

        double tx = x + SIDE;
        if (head != null) {
            Texture tex = head.get();
            if (tex != null) r.texture(tex, tx, y + (height - ITEM) / 2, ITEM, headRotated.getAsBoolean() ? 90 : 0);
            tx += ITEM + GAP;
        }
        if (item != null) {
            r.item(item, tx, y + (height - ITEM) / 2, ITEM);
            tx += ITEM + GAP;
        }
        if (dot != null) {
            Color c = dot.get();
            if (c != null) r.circle(tx + DOT / 2, y + height / 2, DOT / 2, c);
            tx += DOT + GAP;
        }

        boolean dim = dimmed.getAsBoolean();
        double right = actionsLeft() - GAP;
        if (badge != null) right = drawBadge(r, t, right);
        double lh = r.lineHeight(t.bodySize, UiFontWeight.MEDIUM);

        String name = fit(r, title.get(), t.bodySize, UiFontWeight.MEDIUM, Math.max(0, right - tx));
        double nw = r.text(name, tx, y + (height - lh) / 2, t.bodySize, UiFontWeight.MEDIUM, dim ? t.textFaint : t.text);
        if (subtitle != null) {
            String sub = subtitle.get();
            double left = right - (tx + nw + GAP);
            // The subtitle only shows when it fits whole (coordinates, counts): a cut one would mislead.
            if (sub != null && !sub.isEmpty() && r.textWidth(sub, t.badgeSize, UiFontWeight.REGULAR) <= left) {
                double sh = r.lineHeight(t.badgeSize, UiFontWeight.REGULAR);
                r.text(sub, tx + nw + GAP, y + (height - sh) / 2 + 0.5, t.badgeSize, UiFontWeight.REGULAR, t.textFaint);
            }
        }
    }

    @Override
    public CursorStyle cursor() {
        return click != null ? CursorStyle.Click : CursorStyle.Default;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        return click != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
    }

    @Override
    public void onMouseUp(double mx, double my, int button) {
        if (click != null && contains(mx, my)) click.run();
    }

    /** Draws the badge ending at {@code right}; returns where the room for the name now ends. */
    private double drawBadge(UiRenderer r, Theme t, double right) {
        String text = badge.get();
        if (text == null || text.isEmpty()) return right;
        double size = t.badgeSize, pad = 4, h = 12;
        double w = r.textWidth(text, size, UiFontWeight.SEMIBOLD) + pad * 2;
        double bx = right - w, by = y + (height - h) / 2;
        Color c = badgeColor.get();
        Color fill = new Color(c.r, c.g, c.b, 48);
        r.rect(bx, by, w, h, h / 2, fill);
        double lh = r.lineHeight(size, UiFontWeight.SEMIBOLD);
        r.text(text, bx + pad, by + (h - lh) / 2, size, UiFontWeight.SEMIBOLD, c);
        return bx - GAP;
    }
}
