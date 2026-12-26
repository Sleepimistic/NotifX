package com.notifx.config;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Curated vanilla sound choices for alerts. NONE disables the sound for that severity.
 */
public enum AlertSound {
    NONE,
    PLING,
    CHIME,
    BELL,
    HARP,
    BASS,
    BIT,
    ANVIL,
    LEVEL_UP,
    ORB,
    CLICK;

    /**
     * @return the vanilla sound holder to play, or {@code null} when this preset is silent.
     *         Using holders keeps this compatible with the sound API used across 26.2 - 26.4.x.
     */
    public Holder<SoundEvent> soundEvent() {
        return switch (this) {
            case NONE -> null;
            case PLING -> SoundEvents.NOTE_BLOCK_PLING;
            case CHIME -> SoundEvents.NOTE_BLOCK_CHIME;
            case BELL -> SoundEvents.NOTE_BLOCK_BELL;
            case HARP -> SoundEvents.NOTE_BLOCK_HARP;
            case BASS -> SoundEvents.NOTE_BLOCK_BASS;
            case BIT -> SoundEvents.NOTE_BLOCK_BIT;
            case ANVIL -> Holder.direct(SoundEvents.ANVIL_LAND);
            case LEVEL_UP -> Holder.direct(SoundEvents.PLAYER_LEVELUP);
            case ORB -> Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP);
            case CLICK -> SoundEvents.UI_BUTTON_CLICK;
        };
    }
}
