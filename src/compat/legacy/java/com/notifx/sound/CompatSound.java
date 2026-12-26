package com.notifx.sound;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/**
 * Sound compatibility for Minecraft 26.2 and 26.3, where the UI sound factory takes a SoundEvent.
 */
final class CompatSound {
    private CompatSound() {
    }

    static SimpleSoundInstance forUi(Holder<SoundEvent> event, float pitch, float volume) {
        return SimpleSoundInstance.forUI(event.value(), pitch, volume);
    }
}
