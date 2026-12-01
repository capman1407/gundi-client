package com.gundi.client.ui.settings;

import com.gundi.client.settings.Setting;
import com.gundi.client.settings.SettingGroup;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.misc.CursorStyle;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * One of a module's setting groups: a header you can click to collapse it, then its settings. The collapse eases
 * with a soft spring. The group remembers whether it's expanded.
 */
public class SettingGroupSection extends Component {
    private static final double HEADER_H = 20, CHEVRON = 9;

    private final SettingGroup group;
    private final List<SettingRow> rows = new ArrayList<>();
    private final AnimatedFloat expand;
    private double rowsHeight;

    public SettingGroupSection(SettingGroup group) {
        this.group = group;
        for (Setting<?> s : group) rows.add(add(SettingComponentFactory.create(s)));
        expand = AnimatedFloat.spring(SpringConfig.SOFT, group.sectionExpanded ? 1 : 0);
        height = HEADER_H;
    }

    /** The row showing {@code setting}, or null if it isn't in this group. */
    public SettingRow rowFor(Setting<?> setting) {
        for (SettingRow row : rows) if (row.setting == setting) return row;
        return null;
    }

    /** Expands the group (if it's collapsed). */
    public void expand() {
        group.sectionExpanded = true;
    }

    /** While searching: only settings {@code filter} accepts show, and the group shows open. Null to stop. */
    private Predicate<Setting<?>> filter;

    public void filter(Predicate<Setting<?>> filter) {
        this.filter = filter;
    }

    private boolean shows(SettingRow row) {
        return row.setting.isVisible() && (filter == null || filter.test(row.setting));
    }

    public boolean hasVisibleSettings() {
        for (SettingRow row : rows) if (shows(row)) return true;
        return false;
    }

    @Override
    public void layout() {
        // Settings can appear or disappear as other settings change, so visibility is checked every layout.
        double cy = y + HEADER_H;
        rowsHeight = 0;
        boolean open = expand.get() > 0.01;

        for (SettingRow row : rows) {
            boolean shown = shows(row);
            row.visible = shown && open;
            if (!shown) continue;

            row.x = x;
            row.y = cy;
            row.width = width;
            row.layout();
            row.visible = open;

            cy += row.height;
            rowsHeight += row.height;
        }

        // A group with nothing to show takes no space. (Not hidden: the list stops laying out hidden children.)
        empty = !hasVisibleSettings();
        height = empty ? 0 : HEADER_H + rowsHeight * Math.max(0, expand.get());
    }

    private boolean empty;

    @Override
    protected void update(double delta) {
        super.update(delta);
        expand.update(delta, group.sectionExpanded || filter != null ? 1 : 0);
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double lh = r.lineHeight(t.badgeSize, UiFontWeight.SEMIBOLD);

        if (empty) {
            r.pushClip(x, y, width, 0, 0); // balanced by drawOver
            return;
        }

        if (hover.get() > 0 && hoveringHeader) {
            r.pushAlpha(hover.get());
            r.rect(x, y + 1, width, HEADER_H - 2, t.controlRadius, t.rowHover);
            r.popAlpha();
        }

        r.text(group.name.toUpperCase(), x + 4, y + (HEADER_H - lh) / 2, t.badgeSize, UiFontWeight.SEMIBOLD, t.textFaint);
        UiIcons.chevron(r, x + width - CHEVRON - 4, y + (HEADER_H - CHEVRON) / 2, CHEVRON, 90 * expand.get(), t.textFaint);

        // Clip the rows so the collapse cuts them cleanly.
        r.pushClip(x, y + HEADER_H, width, Math.max(0, height - HEADER_H), 0);
    }

    @Override
    protected void drawOver(UiRenderer r) {
        r.popClip();
    }

    private boolean hoveringHeader;

    @Override
    public Component hitTest(double mx, double my) {
        Component hit = super.hitTest(mx, my);
        hoveringHeader = hit == this && my < y + HEADER_H;
        return hit;
    }

    @Override
    public CursorStyle cursor() {
        return hoveringHeader ? CursorStyle.Click : CursorStyle.Default;
    }

    @Override
    public boolean onMouseDown(double mx, double my, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || my >= y + HEADER_H) return false;
        group.sectionExpanded = !group.sectionExpanded;
        return true;
    }
}
