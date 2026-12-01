/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.gundi.client.renderer.MeshUniforms;
import com.gundi.client.systems.modules.Modules;
import com.gundi.client.systems.modules.misc.InventoryTweaks;
import com.gundi.client.ui.render.UiFrame;
import com.gundi.client.utils.render.postprocess.ChamsShader;
import com.gundi.client.utils.render.postprocess.OutlineUniforms;
import com.gundi.client.utils.render.postprocess.PostProcessShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.gundi.client.GundiClient.mc;

@Mixin(RenderSystem.class)
public abstract class RenderSystemMixin {
    @Inject(method = "flipFrame", at = @At("TAIL"))
    private static void gundi$flipFrame(CallbackInfo info) {
        MeshUniforms.flipFrame();
        PostProcessShader.flipFrame();
        ChamsShader.flipFrame();
        OutlineUniforms.flipFrame();
        com.gundi.client.renderer.WorldStyleUniforms.flipFrame();
        UiFrame.flip();

        if (Modules.get() == null || mc.player == null) return;
        if (Modules.get().get(InventoryTweaks.class).frameInput()) ((MinecraftClientAccessor) mc).gundi$handleInputEvents();
    }
}
