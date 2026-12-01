/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import com.mojang.authlib.GameProfile;
import com.gundi.client.mixininterface.IChatHudLine;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ChatHudLine.class)
public abstract class ChatHudLineMixin implements IChatHudLine {
    @Shadow @Final private Text content;
    @Unique private int id;
    @Unique private GameProfile sender;

    @Override
    public String gundi$getText() {
        return content.getString();
    }

    @Override
    public int gundi$getId() {
        return id;
    }

    @Override
    public void gundi$setId(int id) {
        this.id = id;
    }

    @Override
    public GameProfile gundi$getSender() {
        return sender;
    }

    @Override
    public void gundi$setSender(GameProfile profile) {
        sender = profile;
    }
}
