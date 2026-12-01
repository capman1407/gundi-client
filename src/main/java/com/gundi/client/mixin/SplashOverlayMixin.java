/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import com.gundi.client.ui.screens.title.GundiBackground;
import com.gundi.client.ui.screens.title.GundiSplash;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.IntSupplier;

/**
 * Keeps vanilla's splash logic (timing, fades, closing itself) but blanks its drawing: the red/black fill becomes
 * Gundi's dark base color and the Mojang logo and progress bar are skipped. The Gundi loading screen itself is drawn
 * after vanilla's GUI pass by {@link GundiSplash}, from {@code GameRendererMixin.onRenderGui}.
 *
 * <p>The dark fill also covers the first moments of startup, before Gundi's shaders are compiled and it can draw.
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
    private int gundi$baseColor(int original) {
        return GundiSplash.enabled() ? GundiBackground.BASE_RGB : original;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V"))
    private void gundi$skipLogo(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
                                int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> op) {
        if (!GundiSplash.enabled()) op.call(context, pipeline, texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight, color);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/SplashOverlay;renderProgressBar(Lnet/minecraft/client/gui/DrawContext;IIIIF)V"))
    private void gundi$skipProgressBar(SplashOverlay self, DrawContext context, int minX, int minY, int maxX, int maxY, float opacity, Operation<Void> op) {
        if (!GundiSplash.enabled()) op.call(self, context, minX, minY, maxX, maxY, opacity);
    }
}
