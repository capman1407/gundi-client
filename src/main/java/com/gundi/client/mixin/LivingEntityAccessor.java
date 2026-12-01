/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.registry.tag.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Invoker("swimUpward")
    void gundi$swimUpwards(TagKey<Fluid> fluid);

    @Accessor("jumping")
    boolean gundi$isJumping();

    @Accessor("jumpingCooldown")
    int gundi$getJumpCooldown();

    @Accessor("jumpingCooldown")
    void gundi$setJumpCooldown(int cooldown);
}
