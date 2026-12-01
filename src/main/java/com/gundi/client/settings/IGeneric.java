/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.settings;

import com.gundi.client.utils.misc.ICopyable;
import com.gundi.client.utils.misc.ISerializable;

public interface IGeneric<T extends IGeneric<T>> extends ICopyable<T>, ISerializable<T> {
    /** The settings that edit this value in GUI v2 (shown on a second page), or null if it has none: then the GUI only shows its value. */
    default Settings settings(GenericSetting<T> setting) {
        return null;
    }
}
