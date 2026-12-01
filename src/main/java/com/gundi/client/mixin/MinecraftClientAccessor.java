/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.resource.ResourceReloadLogger;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.texture.PlayerSkinProvider;
import net.minecraft.util.ApiServices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.concurrent.CompletableFuture;

@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
    @Accessor("currentFps")
    static int gundi$getFps() {
        return 0;
    }

    @Mutable
    @Accessor("session")
    void gundi$setSession(Session session);

    @Accessor("resourceReloadLogger")
    ResourceReloadLogger gundi$getResourceReloadLogger();

    @Accessor("attackCooldown")
    int gundi$getAttackCooldown();

    @Accessor("attackCooldown")
    void gundi$setAttackCooldown(int attackCooldown);

    @Invoker("doAttack")
    boolean gundi$leftClick();

    @Mutable
    @Accessor("profileKeys")
    void gundi$setProfileKeys(ProfileKeys keys);

    @Mutable
    @Accessor("userApiService")
    void gundi$setUserApiService(UserApiService apiService);

    @Mutable
    @Accessor("skinProvider")
    void gundi$setSkinProvider(PlayerSkinProvider skinProvider);

    @Mutable
    @Accessor("socialInteractionsManager")
    void gundi$setSocialInteractionsManager(SocialInteractionsManager socialInteractionsManager);

    @Mutable
    @Accessor("abuseReportContext")
    void gundi$setAbuseReportContext(AbuseReportContext abuseReportContext);

    @Mutable
    @Accessor("gameProfileFuture")
    void gundi$setGameProfileFuture(CompletableFuture<ProfileResult> future);

    @Mutable
    @Accessor("apiServices")
    void gundi$setApiServices(ApiServices apiServices);

    @Invoker("handleInputEvents")
    void gundi$handleInputEvents();
}
