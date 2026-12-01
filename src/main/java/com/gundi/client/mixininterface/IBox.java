/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import net.minecraft.util.math.BlockPos;

public interface IBox {
    void gundi$expand(double v);

    void gundi$set(double x1, double y1, double z1, double x2, double y2, double z2);

    default void gundi$set(BlockPos pos) {
        gundi$set(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
    }
}
