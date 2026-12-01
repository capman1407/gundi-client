/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.renderer;

import com.mojang.blaze3d.vertex.VertexFormatElement;

public abstract class GundiVertexFormatElements {
    public static final VertexFormatElement POS2 = VertexFormatElement.register(getNextVertexFormatElementId(), 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.POSITION, 2);

    // GUI v2 SDF shapes. Every ID is shared by all mods (max 32), so these three carry everything a shape needs.

    /** xy: pixel position relative to the shape's center, zw: the shape's half size in pixels. */
    public static final VertexFormatElement SDF_LOCAL = VertexFormatElement.register(getNextVertexFormatElementId(), 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4);
    /** Corner radii in pixels (top-left, top-right, bottom-right, bottom-left), or arc start and sweep in radians. */
    public static final VertexFormatElement SDF_RADII = VertexFormatElement.register(getNextVertexFormatElementId(), 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4);
    /** x: shape type, y: thickness, z: softness, w: extra flag. */
    public static final VertexFormatElement SDF_PARAMS = VertexFormatElement.register(getNextVertexFormatElementId(), 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4);

    private GundiVertexFormatElements() {}

    private static int getNextVertexFormatElementId() {
        int id = 0;

        while (VertexFormatElement.byId(id) != null) {
            id++;

            if (id >= 32) {
                throw new RuntimeException("Too many mods registering VertexFormatElements");
            }
        }

        return id;
    }
}
