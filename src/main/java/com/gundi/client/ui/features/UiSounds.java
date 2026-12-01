package com.gundi.client.ui.features;

import com.gundi.client.ui.theme.Theme;
import com.gundi.client.ui.theme.ThemeManager;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import static com.gundi.client.GundiClient.mc;

/**
 * Soft UI sounds: vanilla sounds with tuned pitch and volume, scaled by the theme's sound volume and switched off
 * with its sound toggle.
 *
 * <p>To use a custom sound instead, register a {@link SoundEvent} for an .ogg in {@code assets/gundi-client/sounds/}
 * (plus a {@code sounds.json} entry) and pass it to that sound's entry below.
 */
public final class UiSounds {
    public enum Sound {
        OPEN(SoundEvents.UI_TOAST_IN, 1.5f, 0.45f),
        CLOSE(SoundEvents.UI_TOAST_OUT, 1.5f, 0.4f),
        TOGGLE_ON(SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, 0.3f),
        TOGGLE_OFF(SoundEvents.UI_BUTTON_CLICK.value(), 1.25f, 0.3f),
        CLICK(SoundEvents.UI_BUTTON_CLICK.value(), 2.0f, 0.2f),
        SLIDER_TICK(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 1.9f, 0.12f),
        BIND_SET(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.6f, 0.3f);

        final SoundEvent event;
        final float pitch, volume;

        Sound(SoundEvent event, float pitch, float volume) {
            this.event = event;
            this.pitch = pitch;
            this.volume = volume;
        }
    }

    /** Slider ticks closer together than this are skipped, so dragging doesn't buzz. */
    private static final long TICK_GAP_MS = 45;
    private static long lastTick;

    private UiSounds() {}

    public static void play(Sound sound) {
        Theme t = ThemeManager.get();
        if (!t.sounds || t.soundVolume <= 0 || mc.getSoundManager() == null) return;

        if (sound == Sound.SLIDER_TICK) {
            long now = System.currentTimeMillis();
            if (now - lastTick < TICK_GAP_MS) return;
            lastTick = now;
        }

        mc.getSoundManager().play(PositionedSoundInstance.master(sound.event, sound.pitch, (float) (sound.volume * t.soundVolume)));
    }

    public static void toggle(boolean on) {
        play(on ? Sound.TOGGLE_ON : Sound.TOGGLE_OFF);
    }
}
