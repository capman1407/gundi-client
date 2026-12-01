/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud.elements;

import com.gundi.client.settings.*;
import com.gundi.client.systems.friends.Friends;
import com.gundi.client.systems.hud.*;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.modules.combat.CrystalAura;
import com.gundi.client.systems.modules.combat.KillAura;
import com.gundi.client.ui.anim.AnimatedFloat;
import com.gundi.client.ui.anim.Easing;
import com.gundi.client.ui.anim.SpringConfig;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.player.PopTracker;
import com.gundi.client.utils.render.color.Color;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Locale;

import static com.gundi.client.GundiClient.mc;

/**
 * The player you're fighting: head, name, health, armor, distance, totem pops and whether they're in a hole.
 * The target comes from Kill Aura or Crystal Aura, or else the nearest player that isn't a friend.
 */
public class TargetHud extends CardHud {
    public static final HudElementInfo<TargetHud> INFO = new HudElementInfo<>(Hud.GROUP, "target", "Shows the player you're fighting.", TargetHud::new);

    private static final double HEAD = 30, HEAD_GAP = 7, ARMOR = 12, ARMOR_GAP = 1, HP_BAR_H = 4;
    private static final double NAME_SIZE = 11;
    private static final double MIN_INFO_W = 110;
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    public enum Source {
        Auras,
        AurasOrNearest,
        Nearest
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Source> source = sgGeneral.add(new EnumSetting.Builder<Source>()
        .name("source")
        .description("Where the target comes from. Nearest skips friends.")
        .defaultValue(Source.AurasOrNearest)
        .build()
    );

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .description("How close the nearest player has to be.")
        .defaultValue(12)
        .range(1, 64)
        .sliderRange(4, 32)
        .visible(() -> source.get() != Source.Auras)
        .build()
    );

    private final Setting<Boolean> showArmor = sgGeneral.add(new BoolSetting.Builder()
        .name("armor")
        .description("Shows the target's armor and held items.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> showHole = sgGeneral.add(new BoolSetting.Builder()
        .name("hole")
        .description("Shows whether the target stands in a hole (surrounded by blast-proof blocks).")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> linger = sgGeneral.add(new DoubleSetting.Builder()
        .name("linger")
        .description("Seconds the card stays after the target is gone.")
        .defaultValue(1.5)
        .range(0, 10)
        .sliderRange(0, 5)
        .build()
    );

    private final AnimatedFloat health = AnimatedFloat.spring(SpringConfig.SNAPPY, 1);
    private final AnimatedFloat visible = AnimatedFloat.tween(0.25, Easing.OUT_CUBIC, 0);
    private final Color hpColor = new Color();
    private final Color track = new Color(255, 255, 255, 28);
    private final BlockPos.Mutable pos = new BlockPos.Mutable();

    private PlayerEntity target;
    private long lostAt;

    public TargetHud() {
        super(INFO);
    }

    @Override
    public void tick(HudRenderer hr) {
        if (mc.player == null || mc.world == null) {
            target = null;
            return;
        }

        PlayerEntity found = findTarget();
        if (found != null) {
            if (found != target) health.snap(fraction(found));
            target = found;
            lostAt = 0;
        } else if (target != null) {
            if (lostAt == 0) lostAt = System.currentTimeMillis();
            if (target.isRemoved() || System.currentTimeMillis() - lostAt > linger.get() * 1000) target = null;
        }
    }

    private PlayerEntity findTarget() {
        if (source.get() != Source.Nearest) {
            KillAura ka = Modules.get().get(KillAura.class);
            if (ka.isActive() && ka.getTarget() instanceof PlayerEntity p) return p;
            CrystalAura ca = Modules.get().get(CrystalAura.class);
            if (ca.isActive() && ca.getTarget() instanceof PlayerEntity p) return p;
            if (source.get() == Source.Auras) return null;
        }

        PlayerEntity best = null;
        double bestDist = range.get() * range.get();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isDead() || Friends.get().isFriend(p)) continue;
            double d = p.squaredDistanceTo(mc.player);
            if (d <= bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void render(HudRenderer hr) {
        Theme t = HudStyle.theme();
        PlayerEntity p = target;
        boolean preview = p == null && isInEditor();
        if (p == null && mc.player != null && isInEditor()) p = mc.player;

        double vis = visible.update(hr.delta, p != null ? 1 : 0);
        if (p == null && !preview) {
            hr.setSize(this, 60, HEAD + PAD * 2);
            if (vis <= 0.01) return;
        }

        String name = p != null ? p.getName().getString() : "Target";
        float hp = p != null ? p.getHealth() + p.getAbsorptionAmount() : 20;
        double frac = p != null ? fraction(p) : 1;
        double dist = p != null && mc.player != null ? Math.sqrt(p.squaredDistanceTo(mc.player)) : 3.2;
        int pops = p != null ? PopTracker.get(p) : 0;
        Boolean inHole = showHole.get() && p != null && mc.world != null ? inHole(p) : null;

        String stats = String.format(Locale.ROOT, "%.1f HP  %.1fm", hp, dist) + (pops > 0 ? "  " + pops + (pops == 1 ? " pop" : " pops") : "");

        double nameH = hr.lineHeight(NAME_SIZE, UiFontWeight.SEMIBOLD);
        double statsH = hr.lineHeight(SMALL_SIZE, UiFontWeight.REGULAR);
        double holeW = inHole != null ? hr.textWidth(inHole ? "Hole" : "Open", SMALL_SIZE, UiFontWeight.MEDIUM) + 8 : 0;

        double infoW = Math.max(MIN_INFO_W, Math.max(hr.textWidth(name, NAME_SIZE, UiFontWeight.SEMIBOLD) + (holeW > 0 ? holeW + 6 : 0), hr.textWidth(stats, SMALL_SIZE, UiFontWeight.REGULAR)));
        if (showArmor.get()) infoW = Math.max(infoW, ARMOR_SLOTS.length * (ARMOR + ARMOR_GAP));

        double contentH = nameH + 3 + HP_BAR_H + 3 + statsH + (showArmor.get() ? 3 + ARMOR : 0);
        double w = PAD + HEAD + HEAD_GAP + infoW + PAD;
        double h = PAD * 2 + Math.max(HEAD, contentH);

        hr.r.pushAlpha(Math.max(vis, preview ? 1 : 0));
        beginCard(hr, w, h);

        boolean mirrored = mirrored();
        double headX = mirrored ? cardW - PAD - HEAD : PAD;
        double infoX = mirrored ? PAD : PAD + HEAD + HEAD_GAP;
        double infoR = infoX + infoW;

        // Head
        hr.r.rect(headX, PAD, HEAD, HEAD, 5, track);
        if (p instanceof AbstractClientPlayerEntity cp && hr.r.alpha() > 0.05) {
            hr.head(cp.getSkin(), cardX + headX, cardY + PAD, HEAD);
        }

        double y = PAD;

        // Name (and hole tag on the far side)
        double nameW = hr.textWidth(name, NAME_SIZE, UiFontWeight.SEMIBOLD);
        hr.text(name, mirrored ? infoR - nameW : infoX, y, NAME_SIZE, UiFontWeight.SEMIBOLD, t.text);
        if (inHole != null) {
            String tag = inHole ? "Hole" : "Open";
            double tagX = mirrored ? infoX : infoR - holeW;
            Color tagColor = inHole ? t.danger : GOOD;
            hr.r.rect(tagX, y + 0.5, holeW, nameH - 1, (nameH - 1) / 2, track);
            hr.text(tag, tagX + 4, y + (nameH - statsH) / 2, SMALL_SIZE, UiFontWeight.MEDIUM, tagColor);
        }
        y += nameH + 3;

        // Health bar
        double shownFrac = health.update(hr.delta, frac);
        hpColor.set(fractionColor(shownFrac, t.danger));
        if (mirrored) {
            hr.r.rect(infoX, y, infoW, HP_BAR_H, HP_BAR_H / 2, track);
            double fw = Math.max(HP_BAR_H, shownFrac * infoW);
            hr.r.rect(infoR - fw, y, fw, HP_BAR_H, HP_BAR_H / 2, hpColor);
        } else {
            bar(hr, infoX, y, infoW, HP_BAR_H, shownFrac, hpColor, track);
        }
        y += HP_BAR_H + 3;

        // Stats
        double statsW = hr.textWidth(stats, SMALL_SIZE, UiFontWeight.REGULAR);
        hr.text(stats, mirrored ? infoR - statsW : infoX, y, SMALL_SIZE, UiFontWeight.REGULAR, t.textDim);
        y += statsH + 3;

        // Armor and held items
        if (showArmor.get() && p != null) {
            int n = ARMOR_SLOTS.length;
            for (int i = 0; i < n; i++) {
                ItemStack stack = p.getEquippedStack(ARMOR_SLOTS[i]);
                int index = mirrored ? n - 1 - i : i;
                double ax = mirrored ? infoR - (index + 1) * (ARMOR + ARMOR_GAP) + ARMOR_GAP : infoX + index * (ARMOR + ARMOR_GAP);
                if (stack.isEmpty()) hr.r.rect(ax + 2, y + 2, ARMOR - 4, ARMOR - 4, 2, track);
                else item(hr, stack, ax, y, ARMOR, false);
            }
        }

        endCard(hr);
        hr.r.popAlpha();
    }

    private static double fraction(LivingEntity e) {
        float max = e.getMaxHealth() + e.getAbsorptionAmount();
        return max <= 0 ? 0 : (e.getHealth() + e.getAbsorptionAmount()) / max;
    }

    /** Blast-proof blocks (obsidian, bedrock...) on all four sides at feet level. */
    private boolean inHole(Entity e) {
        BlockPos feet = e.getBlockPos();
        for (Direction dir : Direction.Type.HORIZONTAL) {
            pos.set(feet.getX() + dir.getOffsetX(), feet.getY(), feet.getZ() + dir.getOffsetZ());
            if (mc.world.getBlockState(pos).getBlock().getBlastResistance() < 600) return false;
        }
        return true;
    }
}
