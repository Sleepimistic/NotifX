package com.notifx.config;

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
     * @return the vanilla sound event to play, or {@code null} when this preset is silent
     */
    public SoundEvent soundEvent() {
        return switch (this) {
            case NONE -> null;
            case PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
            case CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value();
            case BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
            case HARP -> SoundEvents.NOTE_BLOCK_HARP.value();
            case BASS -> SoundEvents.NOTE_BLOCK_BASS.value();
            case BIT -> SoundEvents.NOTE_BLOCK_BIT.value();
            case ANVIL -> SoundEvents.ANVIL_LAND;
            case LEVEL_UP -> SoundEvents.PLAYER_LEVELUP;
            case ORB -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case CLICK -> SoundEvents.UI_BUTTON_CLICK.value();
        };
    }
}
