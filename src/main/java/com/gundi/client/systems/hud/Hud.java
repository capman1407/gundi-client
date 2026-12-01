/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.hud;

import com.gundi.client.events.world.TickEvent;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.screens.ClickGuiScreen;
import com.gundi.client.settings.*;
import com.gundi.client.systems.System;
import com.gundi.client.systems.Systems;
import com.gundi.client.systems.hud.elements.*;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.Keybind;
import com.gundi.client.utils.misc.NbtUtils;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import org.jetbrains.annotations.NotNull;

import java.util.*;

import static com.gundi.client.GundiClient.mc;

public class Hud extends System<Hud> implements Iterable<HudElement> {
    public static final HudGroup GROUP = new HudGroup("Gundi");

    public boolean active;
    public Settings settings = new Settings();

    public final Map<String, HudElementInfo<?>> infos = new TreeMap<>();
    private final List<HudElement> elements = new ArrayList<>();

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgEditor = settings.createGroup("Editor");
    private final SettingGroup sgKeybind = settings.createGroup("Bind");

    // General

    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .description("Size of every HUD element, on top of the GUI scale.")
        .defaultValue(1)
        .min(0.5)
        .max(3)
        .sliderRange(0.5, 2)
        .build()
    );

    private final Setting<CardStyle> cardStyle = sgGeneral.add(new EnumSetting.Builder<CardStyle>()
        .name("card")
        .description("Glass blurs what's behind the cards. Solid is cheaper. Performance mode and blur 0 always use Solid.")
        .defaultValue(CardStyle.Glass)
        .build()
    );

    private final Setting<Double> cornerRadius = sgGeneral.add(new DoubleSetting.Builder()
        .name("corner-radius")
        .description("How round the cards' corners are.")
        .defaultValue(7)
        .min(0)
        .sliderRange(0, 14)
        .build()
    );

    private final Setting<Boolean> cardShadow = sgGeneral.add(new BoolSetting.Builder()
        .name("shadow")
        .description("Draws a soft shadow under the cards.")
        .defaultValue(true)
        .build()
    );

    // Editor

    public final Setting<Integer> border = sgEditor.add(new IntSetting.Builder()
        .name("border")
        .description("Space around the edges of the screen.")
        .defaultValue(4)
        .sliderMax(20)
        .build()
    );

    public final Setting<Integer> snappingRange = sgEditor.add(new IntSetting.Builder()
        .name("snapping-range")
        .description("Snapping range in editor.")
        .defaultValue(10)
        .sliderMax(20)
        .build()
    );

    // Keybindings
    @SuppressWarnings("unused")
    private final Setting<Keybind> keybind = sgKeybind.add(new KeybindSetting.Builder()
        .name("bind")
        .defaultValue(Keybind.none())
        .action(() -> active = !active)
        .build()
    );

    private boolean resetToDefaultElements;

    public Hud() {
        super("hud");
    }

    public static Hud get() {
        return Systems.get(Hud.class);
    }

    /** True while the GUI's HUD tab is open: every element then shows, inactive ones too. */
    public static boolean isEditing() {
        return mc.currentScreen instanceof ClickGuiScreen gui && gui.isEditingHud();
    }

    @Override
    public void init() {
        settings.registerColorSettings(null);

        register(WatermarkHud.INFO);
        register(ModuleListHud.INFO);
        register(InfoHud.INFO);
        register(NotificationsHud.INFO);
        register(ArmorHud.INFO);
        register(PotionsHud.INFO);
        register(ItemCounterHud.INFO);
        register(TargetHud.INFO);
        register(LagHud.INFO);
        register(TravelHud.INFO);
        register(RadarHud.INFO);

        // Default config
        if (isFirstInit) resetToDefaultElements();
    }

    public void register(HudElementInfo<?> info) {
        infos.put(info.name, info);
    }

    private void add(HudElement element, int x, int y, XAnchor xAnchor, YAnchor yAnchor) {
        element.box.setPos(x, y);

        if (xAnchor == null || yAnchor == null) element.box.updateAnchors();
        else {
            element.box.xAnchor = xAnchor;
            element.box.yAnchor = yAnchor;
        }

        element.settings.registerColorSettings(null);

        elements.add(element);
    }

    public void add(HudElementInfo<?> info, int x, int y, XAnchor xAnchor, YAnchor yAnchor) {
        add(info.create(), x, y, xAnchor, yAnchor);
    }

    public void add(HudElementInfo<?> info, int x, int y) {
        add(info, x, y, null, null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void add(@NotNull HudElementInfo.Preset preset, int x, int y, XAnchor xAnchor, YAnchor yAnchor) {
        HudElement element = preset.info.create();
        preset.callback.accept(element);
        add(element, x, y, xAnchor, yAnchor);
    }

    public void add(@NotNull HudElementInfo<?>.Preset preset, int x, int y) {
        add(preset, x, y, null, null);
    }

    void remove(HudElement element) {
        element.settings.unregisterColorSettings();
        elements.remove(element);
    }

    public void clear() {
        elements.clear();
    }

    public void resetToDefaultElements() {
        resetToDefaultElements = true;
    }

    private void resetToDefaultElementsImpl() {
        elements.clear();

        add(WatermarkHud.INFO, 4, 4, XAnchor.Left, YAnchor.Top);
        add(ModuleListHud.INFO, -4, 4, XAnchor.Right, YAnchor.Top);
        add(InfoHud.INFO, 4, -4, XAnchor.Left, YAnchor.Bottom);
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (Utils.isLoading()) return;

        if (resetToDefaultElements) {
            resetToDefaultElementsImpl();
            resetToDefaultElements = false;
        }

        if (!(active || isEditing())) return;

        for (HudElement element : elements) {
            if (element.isActive() || element.isInEditor()) {
                element.tick(HudRenderer.INSTANCE);
            }
        }
    }

    /**
     * Draws the HUD. Called from GameRendererMixin right after vanilla's GUI is drawn and before any Gundi screen,
     * so the HUD sits on top of the hotbar and chat but under the GUI.
     */
    public void renderPass() {
        if (Utils.isLoading() || elements.isEmpty()) return;

        // While editing, every element shows (inactive ones too), even with the HUD turned off.
        boolean editing = isEditing();
        if (!editing) {
            if (!active || mc.options.hudHidden || mc.debugHudEntryList.isF3Enabled()) return;

            // The HUD is drawn after vanilla's GUI, so it would cover inventories and menus. Chat keeps it.
            Screen s = mc.currentScreen;
            if (s != null && !(s instanceof UiScreen) && !(s instanceof ChatScreen)) return;
        }

        HudRenderer renderer = HudRenderer.INSTANCE;
        renderer.begin();

        for (HudElement element : elements) {
            element.updatePos();
            if (!element.isActive() && !editing) continue;

            renderer.beginElement(element);
            element.render(renderer);
            renderer.endElement();
        }

        renderer.end();
    }

    public double getScale() {
        return scale.get();
    }

    public CardStyle cardStyle() {
        return cardStyle.get();
    }

    public double cornerRadius() {
        return cornerRadius.get();
    }

    public boolean cardShadow() {
        return cardShadow.get();
    }

    public enum CardStyle {
        Glass,
        Solid
    }

    @NotNull
    @Override
    public Iterator<HudElement> iterator() {
        return elements.iterator();
    }

    // Serialization

    @Override
    public NbtCompound toTag() {
        NbtCompound tag = new NbtCompound();

        tag.putInt("__version__", 1);

        tag.putBoolean("active", active);
        tag.put("settings", settings.toTag());
        tag.put("elements", NbtUtils.listToTag(elements));

        return tag;
    }

    @Override
    public Hud fromTag(NbtCompound tag) {
        if (!tag.contains("__version__")) {
            resetToDefaultElements();
            return this;
        }

        tag.getBoolean("active").ifPresent(active1 -> active = active1);
        settings.fromTag(tag.getCompoundOrEmpty("settings"));

        // Elements
        elements.clear();

        for (NbtElement e : tag.getListOrEmpty("elements")) {
            NbtCompound c = (NbtCompound) e;
            if (c.getString("name").isEmpty()) continue;

            HudElementInfo<?> info = infos.get(c.getString("name").get());
            if (info != null) {
                HudElement element = info.create();
                element.fromTag(c);
                element.settings.registerColorSettings(null);
                elements.add(element);
            }
        }

        return this;
    }
}
