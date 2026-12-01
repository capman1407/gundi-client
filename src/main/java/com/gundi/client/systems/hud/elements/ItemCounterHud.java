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
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static com.gundi.client.GundiClient.mc;

/** How many of each chosen item you carry (totems, crystals, obsidian...). Low stock gets a red backing. */
public class ItemCounterHud extends CardHud {
    public static final HudElementInfo<ItemCounterHud> INFO = new HudElementInfo<>(Hud.GROUP, "item-counter", "Counts chosen items in your inventory, like totems and crystals.", ItemCounterHud::new);

    private static final double ICON = 16, CELL_GAP = 4;

    public enum Layout {
        Horizontal,
        Vertical
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<Item>> items = sgGeneral.add(new ItemListSetting.Builder()
        .name("items")
        .description("Which items to count.")
        .defaultValue(Items.TOTEM_OF_UNDYING, Items.END_CRYSTAL, Items.OBSIDIAN, Items.ENCHANTED_GOLDEN_APPLE, Items.EXPERIENCE_BOTTLE)
        .build()
    );

    private final Setting<Layout> layout = sgGeneral.add(new EnumSetting.Builder<Layout>()
        .name("layout")
        .description("Lay the items out in a row or a column.")
        .defaultValue(Layout.Horizontal)
        .build()
    );

    private final Setting<Integer> warnBelow = sgGeneral.add(new IntSetting.Builder()
        .name("warn-below")
        .description("Counts at or below this get a red backing. 0 only warns when you have none.")
        .defaultValue(2)
        .range(0, 64)
        .sliderRange(0, 16)
        .build()
    );

    private final Setting<Boolean> hideMissing = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-missing")
        .description("Hides items you have none of instead of showing them with a red backing.")
        .defaultValue(false)
        .build()
    );

    private final Map<Item, ItemStack> stacks = new IdentityHashMap<>();
    private final List<Item> shown = new ArrayList<>();
    private final List<Integer> counts = new ArrayList<>();
    private final Color warn = new Color();

    public ItemCounterHud() {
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

        shown.clear();
        counts.clear();
        for (Item item : items.get()) {
            int count = live ? InvUtils.find(item).count() : 12;
            if (count == 0 && hideMissing.get() && !isInEditor()) continue;
            shown.add(item);
            counts.add(count);
        }

        int n = shown.size();
        if (n == 0) {
            hr.setSize(this, 40, 20);
            return;
        }

        boolean horizontal = layout.get() == Layout.Horizontal;
        double w = PAD * 2 + (horizontal ? n * ICON + (n - 1) * CELL_GAP : ICON);
        double h = PAD * 2 + (horizontal ? ICON : n * ICON + (n - 1) * CELL_GAP);
        beginCard(hr, w, h);

        warn.set(t.danger);
        warn.a = 90;

        for (int i = 0; i < n; i++) {
            Item item = shown.get(i);
            int count = counts.get(i);
            int index = mirrored() && horizontal ? n - 1 - i : i;
            double x = PAD + (horizontal ? index * (ICON + CELL_GAP) : 0);
            double y = PAD + (horizontal ? 0 : index * (ICON + CELL_GAP));

            if (count <= warnBelow.get()) hr.r.rect(x - 1.5, y - 1.5, ICON + 3, ICON + 3, 4, warn);

            ItemStack stack = stacks.computeIfAbsent(item, ItemStack::new);
            stack.setCount(Math.max(1, Math.min(999, count)));
            item(hr, stack, x, y, ICON, count > 1);

            if (count == 0) {
                double tw = hr.textWidth("0", SMALL_SIZE, UiFontWeight.MEDIUM);
                hr.text("0", x + ICON - tw, y + ICON - hr.lineHeight(SMALL_SIZE, UiFontWeight.MEDIUM), SMALL_SIZE, UiFontWeight.MEDIUM, t.danger);
            }
        }

        endCard(hr);
    }
}
