/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.mixininterface;

import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.joml.Vector3d;

@SuppressWarnings("UnusedReturnValue")
public interface IVec3d {
    Vec3d gundi$set(double x, double y, double z);

    default Vec3d gundi$set(Vec3i vec) {
        return gundi$set(vec.getX(), vec.getY(), vec.getZ());
    }

    default Vec3d gundi$set(Vector3d vec) {
        return gundi$set(vec.x, vec.y, vec.z);
    }

    default Vec3d gundi$set(Vec3d pos) {
        return gundi$set(pos.x, pos.y, pos.z);
    }

    Vec3d gundi$setXZ(double x, double z);

    Vec3d gundi$setY(double y);
}
