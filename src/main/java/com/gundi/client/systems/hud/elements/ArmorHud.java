/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.hud.*;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.player.InvUtils;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import static com.gundi.client.GundiClient.mc;

/** Your armor with durability bars, plus a totem counter. Pieces below the warning level pulse. */
public class ArmorHud extends CardHud {
    public static final HudElementInfo<ArmorHud> INFO = new HudElementInfo<>(Hud.GROUP, "armor", "Shows your armor durability and totem count.", ArmorHud::new);

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final double ICON = 16, CELL_GAP = 3, BAR_H = 2.5, BAR_GAP = 2;

    public enum Layout {
        Horizontal,
        Vertical
    }

    public enum Durability {
        Bar,
        Percent,
        Both,
        None
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Layout> layout = sgGeneral.add(new EnumSetting.Builder<Layout>()
        .name("layout")
        .description("Lay the pieces out in a row or a column.")
        .defaultValue(Layout.Horizontal)
        .build()
    );

    private final Setting<Durability> durability = sgGeneral.add(new EnumSetting.Builder<Durability>()
        .name("durability")
        .description("How to show each piece's durability.")
        .defaultValue(Durability.Bar)
        .build()
    );

    private final Setting<Boolean> totems = sgGeneral.add(new BoolSetting.Builder()
        .name("totems")
        .description("Shows how many totems you have.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> warnAt = sgGeneral.add(new IntSetting.Builder()
        .name("warn-at")
        .description("Durability percent below which a piece pulses.")
        .defaultValue(20)
        .range(0, 100)
        .sliderRange(0, 50)
        .build()
    );

    private ItemStack[] preview;
    private ItemStack totemStack;
    private final ItemStack[] pieces = new ItemStack[4];
    private final Color barColor = new Color();
    private final Color track = new Color(255, 255, 255, 28);

    public ArmorHud() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        boolean live = mc.player != null;
        if (!live && !isInEditor()) {
            hr.setSize(this, 40, 20);
            return;
        }

        // Created lazily: item stacks need the registries, which aren't ready when elements are constructed.
        if (preview == null) {
            preview = new ItemStack[]{
                new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
                new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS)
            };
            totemStack = new ItemStack(Items.TOTEM_OF_UNDYING);
        }

        for (int i = 0; i < 4; i++) pieces[i] = live ? mc.player.getEquippedStack(SLOTS[i]) : preview[i];

        int totemCount = live ? InvUtils.find(Items.TOTEM_OF_UNDYING).count() : 3;
        totemStack.setCount(Math.max(1, Math.min(99, totemCount)));

        boolean showBar = durability.get() == Durability.Bar || durability.get() == Durability.Both;
        boolean showPct = durability.get() == Durability.Percent || durability.get() == Durability.Both;
        double pctH = hr.lineHeight(SMALL_SIZE, UiFontWeight.MEDIUM);

        // One cell = icon, then bar, then percent text.
        double cellW = showPct ? Math.max(ICON, hr.textWidth("100%", SMALL_SIZE, UiFontWeight.MEDIUM)) : ICON;
        double cellH = ICON + (showBar ? BAR_GAP + BAR_H : 0) + (showPct ? 1 + pctH : 0);
        int cells = 4 + (totems.get() ? 1 : 0);
        boolean horizontal = layout.get() == Layout.Horizontal;

        double w = PAD * 2 + (horizontal ? cells * cellW + (cells - 1) * CELL_GAP : cellW);
        double h = PAD * 2 + (horizontal ? cellH : cells * cellH + (cells - 1) * CELL_GAP);

        beginCard(hr, w, h);

        double pulse = (Math.sin(System.nanoTime() / 1e9 * Math.PI * 3) + 1) / 2;

        for (int c = 0; c < cells; c++) {
            // Mirrored: the order flips so the totem stays on the inner side.
            int index = mirrored() && horizontal ? cells - 1 - c : c;
            double x = PAD + (horizontal ? c * (cellW + CELL_GAP) : 0);
            double y = PAD + (horizontal ? 0 : c * (cellH + CELL_GAP));
            double iconX = x + (cellW - ICON) / 2;

            if (index == 4) {
                item(hr, totemStack, iconX, y, ICON, totemCount > 1);
                if (totemCount == 0) {
                    hr.text("0", iconX + ICON - hr.textWidth("0", SMALL_SIZE, UiFontWeight.MEDIUM), y + ICON - pctH, SMALL_SIZE, UiFontWeight.MEDIUM, t.danger);
                }
                continue;
            }

            ItemStack stack = pieces[index];
            if (stack.isEmpty()) {
                hr.r.rect(iconX + 3, y + 3, ICON - 6, ICON - 6, 3, track);
                continue;
            }

            item(hr, stack, iconX, y, ICON, false);
            if (!stack.isDamageable()) continue;

            double f = 1 - (double) stack.getDamage() / stack.getMaxDamage();
            boolean warn = f * 100 < warnAt.get();
            barColor.set(fractionColor(f, t.danger));
            if (warn) barColor.a = (int) (120 + 135 * pulse);

            double by = y + ICON + BAR_GAP;
            if (showBar) {
                bar(hr, x, by, cellW, BAR_H, f, barColor, track);
                by += BAR_H;
            }
            if (showPct) {
                String pct = Math.round(f * 100) + "%";
                double tw = hr.textWidth(pct, SMALL_SIZE, UiFontWeight.MEDIUM);
                hr.text(pct, x + (cellW - tw) / 2, by + 1, SMALL_SIZE, UiFontWeight.MEDIUM, warn ? barColor : t.textDim);
            }
        }

        endCard(hr);
    }
}
