/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.addons;

import com.gundi.client.GundiClient;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;

import java.util.ArrayList;
import java.util.List;

public class AddonManager {
    public static final List<GundiAddon> ADDONS = new ArrayList<>();

    public static void init() {
        // Gundi Client pseudo addon
        {
            GundiClient.ADDON = new GundiAddon() {
                @Override
                public void onInitialize() {}

                @Override
                public String getPackage() {
                    return "com.gundi.client";
                }

                @Override
                public String getWebsite() {
                    return null;
                }
            };

            ModMetadata metadata = FabricLoader.getInstance().getModContainer(GundiClient.MOD_ID).get().getMetadata();

            GundiClient.ADDON.name = metadata.getName();
            GundiClient.ADDON.authors = new String[metadata.getAuthors().size()];
            if (metadata.containsCustomValue(GundiClient.MOD_ID + ":color")) {
                GundiClient.ADDON.color.parse(metadata.getCustomValue(GundiClient.MOD_ID + ":color").getAsString());
            }

            int i = 0;
            for (Person author : metadata.getAuthors()) {
                GundiClient.ADDON.authors[i++] = author.getName();
            }

            ADDONS.add(GundiClient.ADDON);
        }

        // Addons
        for (EntrypointContainer<GundiAddon> entrypoint : FabricLoader.getInstance().getEntrypointContainers("gundi", GundiAddon.class)) {
            ModMetadata metadata = entrypoint.getProvider().getMetadata();
            GundiAddon addon;
            try {
                addon = entrypoint.getEntrypoint();
            } catch (Throwable throwable) {
                throw new RuntimeException("Exception during addon init \"%s\".".formatted(metadata.getName()), throwable);
            }

            addon.name = metadata.getName();

            if (metadata.getAuthors().isEmpty()) throw new RuntimeException("Addon \"%s\" requires at least 1 author to be defined in it's fabric.mod.json. See https://fabricmc.net/wiki/documentation:fabric_mod_json_spec".formatted(addon.name));
            addon.authors = new String[metadata.getAuthors().size()];

            if (metadata.containsCustomValue(GundiClient.MOD_ID + ":color")) {
                addon.color.parse(metadata.getCustomValue(GundiClient.MOD_ID + ":color").getAsString());
            }

            int i = 0;
            for (Person author : metadata.getAuthors()) {
                addon.authors[i++] = author.getName();
            }

            ADDONS.add(addon);
        }
    }
}
