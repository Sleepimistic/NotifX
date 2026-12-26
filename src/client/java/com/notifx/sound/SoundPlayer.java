package com.notifx.sound;

import com.notifx.alert.AlertSeverity;
import com.notifx.config.AlertSound;
import com.notifx.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

/**
 * Plays alert sounds using the vanilla UI sound source. Purely local: no packets are involved.
 */
public final class SoundPlayer {
    private static final long MIN_INTERVAL_MS = 90L;
    private static long lastPlayedAtMs = 0L;

    private SoundPlayer() {
    }

    public static void playForSeverity(ModConfig config, AlertSeverity severity) {
        if (!config.soundEnabled || config.soundVolume <= 0) {
            return;
        }
        AlertSound preset = severity.sound(config);
        playPreset(config, preset);
    }

    public static void playPreset(ModConfig config, AlertSound preset) {
        if (preset == null || preset == AlertSound.NONE) {
            return;
        }
        SoundEvent event = preset.soundEvent();
        if (event == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastPlayedAtMs < MIN_INTERVAL_MS) {
            return;
        }
        lastPlayedAtMs = now;

        float volume = Mth.clamp(config.soundVolume / 100.0F, 0.0F, 1.0F);
        float pitch = Mth.clamp((float) config.soundPitch, 0.5F, 2.0F);
        // Note: SimpleSoundInstance.forUI takes (sound, pitch, volume).
        mc.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }
}
