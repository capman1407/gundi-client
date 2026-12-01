/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.systems.modules.player;

import com.gundi.client.settings.*;
import com.gundi.client.systems.modules.Categories;
import com.gundi.client.systems.modules.Module;
import com.gundi.client.ui.settings.extras.ModuleExtras;
import com.gundi.client.ui.settings.extras.ButtonRow;
import com.gundi.client.ui.settings.extras.Column;
import com.gundi.client.ui.settings.extras.ListRow;
import com.gundi.client.ui.settings.extras.ItemList;
import com.gundi.client.utils.entity.fakeplayer.FakePlayerManager;

public class FakePlayer extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public final Setting<String> name = sgGeneral.add(new StringSetting.Builder()
        .name("name")
        .description("The name of the fake player.")
        .defaultValue("seasnail8169")
        .build()
    );

    public final Setting<Boolean> copyInv = sgGeneral.add(new BoolSetting.Builder()
        .name("copy-inv")
        .description("Copies your inventory to the fake player.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Integer> health = sgGeneral.add(new IntSetting.Builder()
        .name("health")
        .description("The fake player's default health.")
        .defaultValue(20)
        .min(1)
        .sliderRange(1, 100)
        .build()
    );


    public FakePlayer() {
        super(Categories.Player, "fake-player", "Spawns a client-side fake player for testing usages. No need to be active.");
    }

    @Override
    public void onDeactivate() {
        FakePlayerManager.clear();
    }

    @Override
    public ModuleExtras extras() {
        return new ModuleExtras("Fake players").content(ctx -> new Column(
            new ItemList<>(FakePlayerManager::getFakePlayers,
                fp -> new ListRow(fp.getName().getString()).delete(() -> FakePlayerManager.remove(fp)),
                "No fake players. Spawn one with the button below."),
            new ButtonRow()
                .button(() -> "Spawn", () -> FakePlayerManager.add(name.get(), health.get(), copyInv.get()), "Spawn a fake player where you stand").primary()
                .button(() -> "Clear all", FakePlayerManager::clear, "Remove every fake player")
        ));
    }

    @Override
    public String getInfoString() {
        return String.valueOf(FakePlayerManager.count());
    }
}
