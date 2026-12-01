/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;

import java.util.*;

/** The enabled modules, one glass pill per row, with an accent gradient flowing down the list. */
public class ModuleListHud extends HudElement {
    public static final HudElementInfo<ModuleListHud> INFO = new HudElementInfo<>(Hud.GROUP, "module-list", "Shows your enabled modules.", ModuleListHud::new);

    // Layout, in HUD units
    private static final double ROW_H = 14;
    private static final double PAD = 5;
    private static final double BAR_W = 2, BAR_GAP = 4;
    private static final double NAME_SIZE = 10, SMALL_SIZE = 9;
    private static final double INFO_GAP = 4;
    private static final double SLIDE = 24;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRows = settings.createGroup("Rows");

    // General

    private final Setting<Sort> sort = sgGeneral.add(new EnumSetting.Builder<Sort>()
        .name("sort")
        .description("How to order the modules.")
        .defaultValue(Sort.Longest)
        .build()
    );

    private final Setting<List<Module>> hiddenModules = sgGeneral.add(new ModuleListSetting.Builder()
        .name("hidden-modules")
        .description("Modules that never show in the list.")
        .build()
    );

    private final Setting<Boolean> moduleInfo = sgGeneral.add(new BoolSetting.Builder()
        .name("module-info")
        .description("Shows extra info next to a module's name, like its mode.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> showKeybind = sgGeneral.add(new BoolSetting.Builder()
        .name("show-keybind")
        .description("Shows a module's keybind next to its name.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Double> gradientSpeed = sgGeneral.add(new DoubleSetting.Builder()
        .name("gradient-speed")
        .description("How fast the colors flow down the list. 0 keeps them still.")
        .defaultValue(0.5)
        .min(0)
        .sliderRange(0, 2)
        .build()
    );

    // Rows

    private final Setting<Double> rowGap = sgRows.add(new DoubleSetting.Builder()
        .name("row-gap")
        .description("Space between rows.")
        .defaultValue(1.5)
        .min(0)
        .sliderRange(0, 6)
        .build()
    );

    private final Setting<Boolean> accentBar = sgRows.add(new BoolSetting.Builder()
        .name("accent-bar")
        .description("Draws a small accent bar on the side of each row that faces the screen edge.")
        .defaultValue(true)
        .build()
    );

    private final Map<Module, Row> rows = new HashMap<>();
    private final List<Row> order = new ArrayList<>();
    private double time;

    private final Color[] shift = new Color[2];
    private final Color shiftA = new Color(), shiftB = new Color();
    private final Color rowFrom = new Color(), rowTo = new Color();

    public ModuleListHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        time += hr.delta;

        updateRows(hr);

        boolean right = mirrored(), center = box.xAnchor == XAnchor.Center;
        boolean bottom = box.yAnchor == YAnchor.Bottom;
        double gap = rowGap.get();

        // Target size from the rows that are staying; the drawn rows glide towards it.
        double maxW = 0, totalH = 0;
        int shownCount = 0;
        for (Row row : order) {
            if (!row.shown) continue;
            maxW = Math.max(maxW, row.targetW);
            totalH += (shownCount > 0 ? gap : 0) + ROW_H;
            shownCount++;
        }

        if (order.isEmpty()) {
            if (isInEditor()) placeholder(hr, t, right);
            else hr.setSize(this, 60, ROW_H);
            return;
        }

        // Anchor against the box drawn this frame (last frame's size), so the edge facing the screen side stays put.
        double boxW = getWidth() > 0 ? getWidth() / hr.scale : maxW;
        double boxH = getHeight() > 0 ? getHeight() / hr.scale : totalH;

        // Colors that flow down the list
        HudStyle.shiftingAccent(time, gradientSpeed.get(), shift);
        shiftA.set(shift[0]);
        shiftB.set(shift[1]);
        int n = Math.max(1, order.size());

        double cumY = 0;
        for (int i = 0; i < order.size(); i++) {
            Row row = order.get(i);
            double p = row.presence.update(hr.delta);
            double eased = p; // the tween is already eased

            double targetY = cumY;
            cumY += (ROW_H + gap) * eased;
            double y = row.y.update(hr.delta, targetY);
            double w = row.width.update(hr.delta, row.targetW);

            double x = right ? boxW - w : center ? (boxW - w) / 2 : 0;
            if (!center) x += (right ? 1 : -1) * SLIDE * (1 - eased);
            double drawY = bottom ? boxH - y - ROW_H : y;

            lerp(shiftA, shiftB, (double) i / n, rowFrom);
            lerp(shiftA, shiftB, (double) (i + 1) / n, rowTo);

            hr.r.pushAlpha(eased);
            drawRow(hr, t, row, x, drawY, w, right);
            hr.r.popAlpha();
        }

        // Drop rows that have finished leaving
        order.removeIf(row -> {
            if (!row.shown && row.presence.get() <= 0.001 && row.presence.isDone()) {
                rows.remove(row.module);
                return true;
            }
            return false;
        });

        hr.setSize(this, Math.max(maxW, 1), Math.max(totalH, ROW_H));
    }

    private void updateRows(HudRenderer hr) {
        List<Module> hidden = hiddenModules.get();
        for (Row row : order) row.shown = false;

        for (Module module : Modules.get().getActive()) {
            if (hidden.contains(module)) continue;
            Row row = rows.get(module);
            if (row == null) {
                row = new Row(module);
                rows.put(module, row);
                order.add(row);
            }
            row.shown = true;
        }

        for (Row row : order) {
            row.presence.set(row.shown ? 1 : 0);
            if (row.shown) measure(hr, row);
        }

        Comparator<Row> byTitle = Comparator.comparing(r -> r.module.title, String.CASE_INSENSITIVE_ORDER);
        if (sort.get() == Sort.Longest) order.sort(Comparator.<Row>comparingDouble(r -> -r.targetW).thenComparing(byTitle));
        else order.sort(byTitle);

        // New rows start where they'll sit, so they only slide in from the side.
        double y = 0, gap = rowGap.get();
        for (Row row : order) {
            if (row.fresh) {
                row.y.snap(y);
                row.width.snap(row.targetW);
                row.fresh = false;
            }
            if (row.shown) y += ROW_H + gap;
        }
    }

    private void measure(HudRenderer hr, Row row) {
        row.info = moduleInfo.get() ? row.module.getInfoString() : null;
        if (row.info != null && row.info.isBlank()) row.info = null;
        row.key = showKeybind.get() && row.module.keybind.isSet() ? "[" + row.module.keybind + "]" : null;

        double w = contentPad(false) + hr.textWidth(row.module.title, NAME_SIZE, UiFontWeight.MEDIUM);
        if (row.info != null) w += INFO_GAP + hr.textWidth(row.info, SMALL_SIZE, UiFontWeight.REGULAR);
        if (row.key != null) w += INFO_GAP + hr.textWidth(row.key, SMALL_SIZE, UiFontWeight.REGULAR);
        row.targetW = w + contentPad(true);
    }

    /** Padding on one side of a row; the accent bar sits on the side facing the screen edge. */
    private double contentPad(boolean trailing) {
        if (!accentBar.get() || box.xAnchor == XAnchor.Center) return PAD;
        boolean barOnRight = mirrored();
        return trailing == barOnRight ? PAD + BAR_W + BAR_GAP - 1 : PAD;
    }

    private void drawRow(HudRenderer hr, Theme t, Row row, double x, double y, double w, boolean right) {
        HudStyle.card(hr, x, y, w, ROW_H);

        hr.r.pushClip(x, y, w, ROW_H, Math.min(HudStyle.radius(), ROW_H / 2));

        if (accentBar.get() && box.xAnchor != XAnchor.Center) {
            double barX = x + HudStyle.accentBarX(right, w, PAD, BAR_W);
            HudStyle.accentBar(hr, barX, y + 3.5, BAR_W, ROW_H - 7);
        }

        double nameY = y + (ROW_H - hr.lineHeight(NAME_SIZE, UiFontWeight.MEDIUM)) / 2;
        double smallY = nameY + (NAME_SIZE - SMALL_SIZE) * 0.8;

        double tx = x + contentPad(false);
        tx += hr.textGradient(row.module.title, tx, nameY, NAME_SIZE, UiFontWeight.MEDIUM, rowFrom, rowTo);
        if (row.info != null) {
            tx += INFO_GAP;
            tx += hr.text(row.info, tx, smallY, SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
        }
        if (row.key != null) {
            tx += INFO_GAP;
            hr.text(row.key, tx, smallY, SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
        }

        hr.r.popClip();
    }

    /** Shown in the HUD editor when no module is on, so the element can still be grabbed. */
    private void placeholder(HudRenderer hr, Theme t, boolean right) {
        String label = "Module List";
        double w = PAD * 2 + hr.textWidth(label, NAME_SIZE, UiFontWeight.MEDIUM);
        hr.setSize(this, w, ROW_H);
        HudStyle.card(hr, 0, 0, w, ROW_H);
        double y = (ROW_H - hr.lineHeight(NAME_SIZE, UiFontWeight.MEDIUM)) / 2;
        hr.text(label, PAD, y, NAME_SIZE, UiFontWeight.MEDIUM, t.textDim);
    }

    private static void lerp(Color a, Color b, double k, Color out) {
        k = Math.max(0, Math.min(1, k));
        out.set(
            (int) Math.round(a.r + (b.r - a.r) * k),
            (int) Math.round(a.g + (b.g - a.g) * k),
            (int) Math.round(a.b + (b.b - a.b) * k),
            (int) Math.round(a.a + (b.a - a.a) * k)
        );
    }

    public enum Sort {
        Longest,
        Alphabetical
    }

    private static class Row {
        final Module module;
        final AnimatedFloat presence = AnimatedFloat.tween(0.25, Easing.OUT_CUBIC, 0);
        final AnimatedFloat y = AnimatedFloat.spring(SpringConfig.SOFT, 0);
        final AnimatedFloat width = AnimatedFloat.spring(SpringConfig.SOFT, 0);
        boolean shown, fresh = true;
        double targetW;
        String info, key;

        Row(Module module) {
            this.module = module;
        }
    }
}
