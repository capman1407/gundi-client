package com.gundi.client.ui.screens;

import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.modules.render.BetterTooltips;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.Utils;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Better Tooltips' peek into a container item (a bundle): its items, and your inventory below, as slots on a glass
 * card. Hover a slot for the item's tooltip; the open-contents key opens a container inside it.
 */
public class PeekScreen extends UiScreen {
    private static final double SLOT = 18, ICON = 16, GAP = 2, PAD = 10, TITLE_H = 22, SECTION_GAP = 8;

    private final String title;
    private final List<ItemStack> items = new ArrayList<>();
    private final int rows;
    private ItemStack hoveredStack = ItemStack.EMPTY;

    public PeekScreen(ItemStack container) {
        super(container.getName().getString());
        this.title = container.getName().getString();

        if (container.getItem() instanceof BundleItem) {
            BundleContentsComponent contents = container.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents != null) contents.iterate().forEach(items::add);
        } else {
            ItemStack[] slots = new ItemStack[64];
            Utils.getItemsInContainerItem(container, slots);
            Collections.addAll(items, slots);
        }
        this.rows = Math.max(1, MathHelper.ceilDiv(items.size(), 9));
    }

    @Override
    protected void build(Component root) {
        root.add(new Card());
    }

    /** The item in slot {@code i} of the container ({@code row < rows}) or of your inventory. */
    private ItemStack stackAt(int row, int col) {
        if (row < rows) {
            int i = row * 9 + col;
            return i < items.size() && items.get(i) != null ? items.get(i) : ItemStack.EMPTY;
        }
        int r = row - rows;
        int slot = r < 3 ? 9 + r * 9 + col : col; // inventory rows, then the hotbar
        return client.player.getInventory().getStack(slot);
    }

    // The tooltip is vanilla's, drawn over everything after the GUI.
    @Override
    public void renderCustom(DrawContext context, int mx, int my, float delta) {
        super.renderCustom(context, mx, my, delta);
        if (!hoveredStack.isEmpty()) context.drawTooltip(textRenderer, getTooltipFromItem(client, hoveredStack), hoveredStack.getTooltipData(), mx, my);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        BetterTooltips tooltips = Modules.get().get(BetterTooltips.class);
        if (tooltips.shouldOpenContents(click) && tooltips.openContent(hoveredStack)) return true;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        BetterTooltips tooltips = Modules.get().get(BetterTooltips.class);
        if (tooltips.shouldOpenContents(input) && tooltips.openContent(hoveredStack)) return true;
        if (client.options.inventoryKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    private class Card extends Panel {
        @Override
        public void layout() {
            UiScreen screen = screen();
            double w = PAD * 2 + 9 * SLOT + 8 * GAP;
            double h = TITLE_H + rows * (SLOT + GAP) + SECTION_GAP + TITLE_H + 4 * (SLOT + GAP) + SECTION_GAP / 2 + PAD;
            if (screen != null) bounds((screen.uiWidth() - w) / 2, (screen.uiHeight() - h) / 2, w, h);
            super.layout();
        }

        private double rowY(int row) {
            if (row < rows) return y + TITLE_H + row * (SLOT + GAP);
            double inv = y + TITLE_H + rows * (SLOT + GAP) + SECTION_GAP + TITLE_H;
            int r = row - rows;
            // A little gap above the hotbar, like vanilla.
            return inv + r * (SLOT + GAP) + (r == 3 ? SECTION_GAP / 2 : 0);
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double lh = r.lineHeight(t.bodySize, UiFontWeight.SEMIBOLD);
            r.text(title, x + PAD, y + (TITLE_H - lh) / 2 + 2, t.bodySize, UiFontWeight.SEMIBOLD, t.text);
            r.text("Inventory", x + PAD, rowY(rows) - TITLE_H + (TITLE_H - lh) / 2 + 2, t.bodySize, UiFontWeight.SEMIBOLD, t.textDim);

            double mx = mouseX(), my = mouseY();
            hoveredStack = ItemStack.EMPTY;
            for (int row = 0; row < rows + 4; row++) {
                for (int col = 0; col < 9; col++) {
                    double sx = x + PAD + col * (SLOT + GAP), sy = rowY(row);
                    boolean over = mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT;
                    ItemStack stack = stackAt(row, col);
                    r.rect(sx, sy, SLOT, SLOT, 4, over ? t.rowHover : t.surface);
                    if (over && !stack.isEmpty()) hoveredStack = stack;
                    r.itemWithCount(stack, sx + (SLOT - ICON) / 2, sy + (SLOT - ICON) / 2, ICON);
                }
            }
        }
    }
}
