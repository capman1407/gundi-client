/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.player;

import com.gundi.client.GundiClient;
import com.gundi.client.addons.AddonManager;
import com.gundi.client.addons.GundiAddon;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.gundi.client.GundiClient.mc;

/** The "Gundi Client by …" lines (one per addon) in the top right of the vanilla title screen. */
public class TitleScreenCredits {
    private static final List<Credit> credits = new ArrayList<>();

    private TitleScreenCredits() {
    }

    private static void init() {
        for (GundiAddon addon : AddonManager.ADDONS) add(addon);

        // Sort by width (Gundi always first)
        credits.sort(Comparator.comparingInt(value -> value.addon == GundiClient.ADDON ? Integer.MIN_VALUE : -mc.textRenderer.getWidth(value.text)));
    }

    private static void add(GundiAddon addon) {
        Credit credit = new Credit(addon);

        credit.text.append(Text.literal(addon.name).styled(style -> style.withColor(addon.color.getPacked())));
        credit.text.append(Text.literal(" by ").formatted(Formatting.GRAY));

        for (int i = 0; i < addon.authors.length; i++) {
            if (i > 0) {
                credit.text.append(Text.literal(i == addon.authors.length - 1 ? " & " : ", ").formatted(Formatting.GRAY));
            }

            credit.text.append(Text.literal(addon.authors[i]).formatted(Formatting.WHITE));
        }

        credits.add(credit);
    }

    public static void render(DrawContext context) {
        if (credits.isEmpty()) init();

        int y = 3;
        for (Credit credit : credits) {
            int x = mc.currentScreen.width - 3 - mc.textRenderer.getWidth(credit.text);
            context.drawTextWithShadow(mc.textRenderer, credit.text, x, y, -1);

            y += mc.textRenderer.fontHeight + 2;
        }
    }

    private static class Credit {
        public final GundiAddon addon;
        public final MutableText text = Text.empty();

        public Credit(GundiAddon addon) {
            this.addon = addon;
        }
    }
}
