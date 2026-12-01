/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import com.mojang.authlib.GameProfile;

public interface IChatHudLine {
    String gundi$getText();

    int gundi$getId();

    void gundi$setId(int id);

    GameProfile gundi$getSender();

    void gundi$setSender(GameProfile profile);
}
