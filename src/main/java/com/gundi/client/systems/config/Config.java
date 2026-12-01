/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.config;

import com.gundi.client.GundiClient;
import com.gundi.client.renderer.Fonts;
import com.gundi.client.renderer.text.FontFace;
import com.gundi.client.settings.*;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.systems.System;
import com.gundi.client.systems.Systems;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.utils.network.UpdateChecker;
import com.gundi.client.utils.render.color.SettingColor;
import net.minecraft.nbt.NbtCompound;

import java.util.List;

import static com.gundi.client.GundiClient.mc;

public class Config extends System<Config> {
    public final Settings settings = new Settings();

    private final SettingGroup sgVisual = settings.createGroup("Visual");
    private final SettingGroup sgModules = settings.createGroup("Modules");
    private final SettingGroup sgChat = settings.createGroup("Chat");
    private final SettingGroup sgMisc = settings.createGroup("Misc");

    // Visual

    public final Setting<Boolean> hideHudInGui = sgVisual.add(new BoolSetting.Builder()
        .name("hide-hud-in-gui")
        .description("Hide Minecraft's HUD (hotbar, chat…) while Gundi's GUI is open. The HUD tab always shows it.")
        .defaultValue(false)
        .onChanged(v -> {
            if (mc.currentScreen instanceof UiScreen) mc.options.hudHidden = v;
        })
        .build()
    );

    public final Setting<Boolean> customFont = sgVisual.add(new BoolSetting.Builder()
        .name("custom-font")
        .description("Use a custom font.")
        .defaultValue(true)
        .build()
    );

    public final Setting<FontFace> font = sgVisual.add(new FontFaceSetting.Builder()
        .name("font")
        .description("Custom font to use.")
        .visible(customFont::get)
        .onChanged(Fonts::load)
        .build()
    );

    public final Setting<Double> rainbowSpeed = sgVisual.add(new DoubleSetting.Builder()
        .name("rainbow-speed")
        .description("The global rainbow speed.")
        .defaultValue(0.5)
        .range(0, 10)
        .sliderMax(5)
        .build()
    );

    public final Setting<Boolean> customTitleScreen = sgVisual.add(new BoolSetting.Builder()
        .name("custom-title-screen")
        .description("Replace the Minecraft title screen with Gundi's own.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> customLoadingScreen = sgVisual.add(new BoolSetting.Builder()
        .name("custom-loading-screen")
        .description("Replace the Mojang loading screen and loading messages with Gundi's own.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> titleScreenCredits = sgVisual.add(new BoolSetting.Builder()
        .name("title-screen-credits")
        .description("Show Gundi credits on title screen")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> titleScreenSplashes = sgVisual.add(new BoolSetting.Builder()
        .name("title-screen-splashes")
        .description("Show Gundi splash texts on title screen")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> customWindowTitle = sgVisual.add(new BoolSetting.Builder()
        .name("custom-window-title")
        .description("Show custom text in the window title.")
        .defaultValue(false)
        .onModuleActivated(setting -> mc.updateWindowTitle())
        .onChanged(value -> mc.updateWindowTitle())
        .build()
    );

    public final Setting<String> customWindowTitleText = sgVisual.add(new StringSetting.Builder()
        .name("window-title-text")
        .description("The text it displays in the window title.")
        .visible(customWindowTitle::get)
        .defaultValue("Minecraft {mc_version} - {gundi.name} {gundi.version}")
        .onChanged(value -> mc.updateWindowTitle())
        .build()
    );

    public final Setting<SettingColor> friendColor = sgVisual.add(new ColorSetting.Builder()
        .name("friend-color")
        .description("The color used to show friends.")
        .defaultValue(new SettingColor(0, 255, 180))
        .build()
    );

    public final Setting<Double> lineWidth = sgVisual.add(new DoubleSetting.Builder()
        .name("3d-line-width")
        .description("Width in pixels of ESP, box and tracer lines. 1 uses the original thin lines.")
        .defaultValue(1)
        .range(1, 8)
        .sliderRange(1, 5)
        .decimalPlaces(1)
        .build()
    );

    public final Setting<Double> nearFade = sgVisual.add(new DoubleSetting.Builder()
        .name("3d-near-fade")
        .description("ESP boxes, tracers and markers fade out closer than this many blocks, so one you stand in doesn't cover the screen. 0 turns it off.")
        .defaultValue(0)
        .range(0, 16)
        .sliderRange(0, 6)
        .decimalPlaces(1)
        .build()
    );

    public final Setting<Double> occludedOpacity = sgVisual.add(new DoubleSetting.Builder()
        .name("3d-occluded-opacity")
        .description("Opacity of the parts of see-through ESP shapes that are behind blocks. Lower values make depth easy to read. 1 draws everything the same.")
        .defaultValue(1)
        .range(0, 1)
        .sliderRange(0, 1)
        .decimalPlaces(2)
        .build()
    );

    public final Setting<Boolean> syncListSettingWidths = sgVisual.add(new BoolSetting.Builder()
        .name("sync-list-setting-widths")
        .description("Prevents the list setting screens from moving around as you add & remove elements.")
        .defaultValue(false)
        .build()
    );

    public final Setting<ButtonPosition> accountButtonAnchor = sgVisual.add(new EnumSetting.Builder<ButtonPosition>()
        .name("accounts-button")
        .description("Controls the position and visibility of the accounts button in the multiplayer screen.")
        .defaultValue(ButtonPosition.TopRight)
        .build()
    );

    public final Setting<Boolean> showAccountStatus = sgVisual.add(new BoolSetting.Builder()
        .name("account-status")
        .description("Shows information about the current account in the multiplayer screen.")
        .defaultValue(true)
        .build()
    );

    public final Setting<ButtonPosition> proxiesButtonAnchor = sgVisual.add(new EnumSetting.Builder<ButtonPosition>()
        .name("proxies-button")
        .description("Controls the position and visibility of the proxies button in the multiplayer screen.")
        .defaultValue(ButtonPosition.TopRight)
        .build()
    );

    public final Setting<Boolean> showProxiesStatus = sgVisual.add(new BoolSetting.Builder()
        .name("proxy-status")
        .description("Shows information about the current proxy in the multiplayer screen.")
        .defaultValue(true)
        .build()
    );

    // Modules

    public final Setting<List<Module>> hiddenModules = sgModules.add(new ModuleListSetting.Builder()
        .name("hidden-modules")
        .description("Prevent these modules from being rendered as options in the clickgui.")
        .build()
    );

    public final Setting<Boolean> moduleAliases = sgModules.add(new BoolSetting.Builder()
        .name("search-module-aliases")
        .description("Whether or not module aliases will be used in the module search bar.")
        .defaultValue(true)
        .build()
    );

    // Chat

    public final Setting<String> prefix = sgChat.add(new StringSetting.Builder()
        .name("prefix")
        .description("Prefix.")
        .defaultValue(".")
        .build()
    );

    public final Setting<Boolean> chatFeedback = sgChat.add(new BoolSetting.Builder()
        .name("chat-feedback")
        .description("Sends chat feedback when gundi performs certain actions.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> deleteChatFeedback = sgChat.add(new BoolSetting.Builder()
        .name("delete-chat-feedback")
        .description("Delete previous matching chat feedback to keep chat clear.")
        .visible(chatFeedback::get)
        .defaultValue(true)
        .build()
    );

    // Misc

    public final Setting<Integer> rotationHoldTicks = sgMisc.add(new IntSetting.Builder()
        .name("rotation-hold")
        .description("Hold long to hold server side rotation when not sending any packets.")
        .defaultValue(4)
        .build()
    );

    public final Setting<Boolean> useTeamColor = sgMisc.add(new BoolSetting.Builder()
        .name("use-team-color")
        .description("Uses player's team color for rendering things like esp and tracers.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> checkForUpdates = sgMisc.add(new BoolSetting.Builder()
        .name("check-for-updates")
        .description("Asks GitHub once per game start whether a newer Gundi Client is out, and says so on the title screen.")
        .defaultValue(true)
        .onChanged(on -> {
            if (on) UpdateChecker.check();
        })
        .build()
    );

    public Config() {
        super("config");
    }

    public static Config get() {
        return Systems.get(Config.class);
    }

    @Override
    public NbtCompound toTag() {
        NbtCompound tag = new NbtCompound();

        tag.putString("version", GundiClient.VERSION.toString());
        tag.put("settings", settings.toTag());

        return tag;
    }

    @Override
    public Config fromTag(NbtCompound tag) {
        if (tag.contains("settings")) settings.fromTag(tag.getCompoundOrEmpty("settings"));

        return this;
    }

    public enum ButtonPosition {
        TopLeft,
        TopRight,
        BottomLeft,
        BottomRight,
        Hidden,
    }
}
