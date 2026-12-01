/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.modules.misc.BetterChat;
import com.gundi.client.systems.modules.render.NoRender;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.hud.ChatHud$1", remap = false)
public class ChatHudLineConsumerMixin {
    // Player Heads, also draw immediately when line is set
    @Inject(method = "accept", at = @At("HEAD"))
    private void setLine(ChatHudLine.Visible visible, int i, float f, CallbackInfo ci) {
        Modules.get().get(BetterChat.class).line = visible;
    }

    // No Message Signature Indicator
    @ModifyExpressionValue(method = "accept", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;indicator()Lnet/minecraft/client/gui/hud/MessageIndicator;"))
    private MessageIndicator onRender_modifyIndicator(MessageIndicator indicator) {
        return Modules.get().get(NoRender.class).noMessageSignatureIndicator() ? null : indicator;
    }
}
