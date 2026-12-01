/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client;

import com.gundi.client.addons.AddonManager;
import com.gundi.client.addons.GundiAddon;
import com.gundi.client.events.game.OpenScreenEvent;
import com.gundi.client.events.gundi.KeyEvent;
import com.gundi.client.events.gundi.MouseClickEvent;
import com.gundi.client.events.world.TickEvent;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.screens.ClickGuiScreen;
import com.gundi.client.systems.Systems;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.utils.PostInit;
import com.gundi.client.utils.PreInit;
import com.gundi.client.utils.ReflectInit;
import com.gundi.client.utils.Utils;
import com.gundi.client.utils.misc.Version;
import com.gundi.client.utils.misc.input.KeyAction;
import com.gundi.client.utils.misc.input.KeyBinds;
import com.gundi.client.utils.misc.ProfilingEventBus;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import meteordevelopment.orbit.IEventBus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.File;
import java.lang.invoke.MethodHandles;

public class GundiClient implements ClientModInitializer {
    public static final String MOD_ID = "gundi-client";
    public static final ModMetadata MOD_META;
    public static final String NAME;
    public static final Version VERSION;
    public static final String BUILD_NUMBER;

    public static GundiClient INSTANCE;
    public static GundiAddon ADDON;

    public static MinecraftClient mc;
    // Orbit's EventBus, plus optional timing for .gundi perf (no cost while off).
    public static final IEventBus EVENT_BUS = new ProfilingEventBus();
    public static final File FOLDER = FabricLoader.getInstance().getGameDir().resolve(MOD_ID).toFile();
    public static final Logger LOG;

    static {
        MOD_META = FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata();

        NAME = MOD_META.getName();
        LOG = LoggerFactory.getLogger(NAME);

        // Like 0.1.0-beta+1.21.11. Run from an IDE without Gradle it isn't filled in, so use a dummy.
        Version version = Version.tryParse(MOD_META.getVersion().getFriendlyString());
        VERSION = version != null ? version : new Version("0.0.0");
        BUILD_NUMBER = MOD_META.getCustomValue(GundiClient.MOD_ID + ":build_number").getAsString();
    }

    @Override
    public void onInitializeClient() {
        if (INSTANCE == null) {
            INSTANCE = this;
            return;
        }

        // Global minecraft client accessor
        mc = MinecraftClient.getInstance();

        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            LOG.info("Force loading mixins");
            MixinEnvironment.getCurrentEnvironment().audit();
        }

        LOG.info("Initializing {}", NAME);

        // Pre-load
        if (!FOLDER.exists()) {
            FOLDER.getParentFile().mkdirs();
            FOLDER.mkdir();
        }

        // Register addons
        AddonManager.init();

        // Register event handlers
        AddonManager.ADDONS.forEach(addon -> {
            try {
                EVENT_BUS.registerLambdaFactory(addon.getPackage(), (lookupInMethod, klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));
            } catch (AbstractMethodError e) {
                throw new RuntimeException("Addon \"%s\" is too old and cannot be ran.".formatted(addon.name), e);
            }
        });

        // Register init classes
        ReflectInit.registerPackages();

        // Pre init
        ReflectInit.init(PreInit.class);

        // Register module categories
        Categories.init();

        // Load systems
        Systems.init();

        // Subscribe after systems are loaded
        EVENT_BUS.subscribe(this);

        // Initialise addons
        AddonManager.ADDONS.forEach(GundiAddon::onInitialize);

        // Sort modules after addons have added their own
        Modules.get().sortModules();

        // Load configs
        Systems.load();

        // Post init
        ReflectInit.init(PostInit.class);

        // Save on shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Systems.save();
        }));
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.currentScreen == null && mc.getOverlay() == null && KeyBinds.OPEN_COMMANDS.wasPressed()) {
            mc.setScreen(new ChatScreen(Config.get().prefix.get(), true));
        }
    }

    @EventHandler
    private void onKey(KeyEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matchesKey(event.input)) {
            toggleGui();
        }
    }

    @EventHandler
    private void onMouseClick(MouseClickEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matchesMouse(event.click)) {
            toggleGui();
        }
    }

    private void toggleGui() {
        if (Utils.canCloseGui()) mc.currentScreen.close();
        else if (Utils.canOpenGui()) mc.setScreen(new ClickGuiScreen());
    }

    // Hide HUD

    private boolean wasUiScreen, wasHudHiddenRoot;

    @EventHandler(priority = EventPriority.LOWEST)
    private void onOpenScreen(OpenScreenEvent event) {
        if (event.screen instanceof UiScreen) {
            if (!wasUiScreen) wasHudHiddenRoot = mc.options.hudHidden;
            // The GUI's HUD tab shows the HUD again while it's open (ClickGuiScreen), to line elements up with it.
            if (Config.get().hideHudInGui.get() || wasHudHiddenRoot) mc.options.hudHidden = true;
        } else {
            if (wasUiScreen) mc.options.hudHidden = wasHudHiddenRoot;
            wasHudHiddenRoot = mc.options.hudHidden;
        }

        wasUiScreen = event.screen instanceof UiScreen;
    }

    public static Identifier identifier(String path) {
        return Identifier.of(GundiClient.MOD_ID, path);
    }
}
