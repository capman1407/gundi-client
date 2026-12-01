/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.renderer;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

public abstract class GundiVertexFormats {
    public static final VertexFormat POS2 = VertexFormat.builder()
        .add("Position", GundiVertexFormatElements.POS2)
        .build();

    public static final VertexFormat POS2_COLOR = VertexFormat.builder()
        .add("Position", GundiVertexFormatElements.POS2)
        .add("Color", VertexFormatElement.COLOR)
        .build();

    public static final VertexFormat POS2_TEXTURE_COLOR = VertexFormat.builder()
        .add("Position", GundiVertexFormatElements.POS2)
        .add("Texture", VertexFormatElement.UV)
        .add("Color", VertexFormatElement.COLOR)
        .build();

    /** GUI v2 SDF shapes: one quad per shape, the fragment shader works out the exact edge. */
    public static final VertexFormat UI_SDF = VertexFormat.builder()
        .add("Position", GundiVertexFormatElements.POS2)
        .add("Color", VertexFormatElement.COLOR)
        .add("SdfLocal", GundiVertexFormatElements.SDF_LOCAL)
        .add("SdfRadii", GundiVertexFormatElements.SDF_RADII)
        .add("SdfParams", GundiVertexFormatElements.SDF_PARAMS)
        .build();

    private GundiVertexFormats() {}
}
