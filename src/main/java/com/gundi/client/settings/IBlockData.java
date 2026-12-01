/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.settings;

import com.gundi.client.utils.misc.IChangeable;
import com.gundi.client.utils.misc.ICopyable;
import com.gundi.client.utils.misc.ISerializable;
import net.minecraft.block.Block;

public interface IBlockData<T extends ICopyable<T> & ISerializable<T> & IChangeable & IBlockData<T>> {
    /** The settings that edit one block's data in GUI v2 (shown on a page), or null if it has none. */
    default Settings settings(Block block, BlockDataSetting<T> setting) {
        return null;
    }
}
