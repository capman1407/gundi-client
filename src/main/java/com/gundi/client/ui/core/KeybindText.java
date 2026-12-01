package com.gundi.client.ui.core;

import com.gundi.client.utils.misc.Keybind;

/** A keybind's label, rebuilt only when the keybind changes (so badges don't make a new string every frame). */
public final class KeybindText {
    private final Keybind last = Keybind.none();
    private String text;

    public String get(Keybind keybind) {
        if (text == null || !last.equals(keybind)) {
            last.set(keybind);
            text = keybind.toString();
        }
        return text;
    }
}
