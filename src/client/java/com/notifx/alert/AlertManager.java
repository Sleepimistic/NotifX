package com.notifx.alert;

import com.notifx.config.ModConfig;
import com.notifx.sound.SoundPlayer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Owns the alert queue and decides which banners are currently visible.
 * All methods are called from the client thread.
 */
public final class AlertManager {
    private static final int MAX_PENDING = 24;
    private static final long PENDING_TTL_MS = 15_000L;

    /** Visible alerts, index 0 is the top banner. */
    private static final List<Alert> ACTIVE = new ArrayList<>();
    /** Queued alerts waiting for a visible slot. */
    private static final List<Alert> PENDING = new ArrayList<>();

    private static long nextId = 1L;
    private static AlertSeverity queuedSound = null;
    private static boolean paused = false;

    private AlertManager() {
    }

    /**
     * Raise an alert. If an active or queued alert with the same non-null key exists, it is
     * refreshed instead of duplicated.
     */
    public static Alert push(ModConfig config, String key, AlertSeverity severity, String title, String detail, ItemStack icon) {
        return push(config, key, severity, title, detail, icon, null);
    }

    /** Push an alert with an optional mob effect GUI sprite instead of an item icon. */
    public static Alert push(
            ModConfig config,
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite
    ) {
        return push(config, key, severity, title, detail, icon, effectSprite, -1);
    }

    /** Push an alert with an optional effect sprite and custom RGB accent override (-1 = auto). */
    public static Alert push(
            ModConfig config,
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb
    ) {
        long now = System.currentTimeMillis();
        ItemStack safeIcon = icon == null ? ItemStack.EMPTY : icon.copy();

        if (key != null) {
            for (int i = 0; i < ACTIVE.size(); i++) {
                Alert existing = ACTIVE.get(i);
                if (key.equals(existing.key())) {
                    existing.updateContent(severity, title, detail, safeIcon, effectSprite, accentOverrideRgb);
                    existing.activate(now);
                    if (i != 0) {
                        ACTIVE.remove(i);
                        ACTIVE.add(0, existing);
                    }
                    queuedSound = AlertSeverity.moreSevere(queuedSound, severity);
                    return existing;
                }
            }
            for (Alert existing : PENDING) {
                if (key.equals(existing.key())) {
                    existing.updateContent(severity, title, detail, safeIcon, effectSprite, accentOverrideRgb);
                    existing.deactivate(now);
                    return existing;
                }
            }
        }

        long durationMs = Math.max(1, config.alertDurationSeconds) * 1000L;
        Alert alert = new Alert(nextId++, key, severity, title, detail, safeIcon, effectSprite, accentOverrideRgb, durationMs);
        int maxVisible = maxVisible(config);
        if (ACTIVE.size() < maxVisible) {
            ACTIVE.add(0, alert);
            queuedSound = AlertSeverity.moreSevere(queuedSound, severity);
        } else {
            alert.deactivate(now);
            PENDING.add(0, alert);
            while (PENDING.size() > MAX_PENDING) {
                PENDING.remove(PENDING.size() - 1);
            }
        }
        return alert;
    }

    /**
     * Update the text or icon of an alert that is still active (or queued), without restarting
     * its timer or playing a sound. Used for live countdowns.
     */
    public static boolean updateIfPresent(String key, AlertSeverity severity, String title, String detail, ItemStack icon) {
        return updateIfPresent(key, severity, title, detail, icon, null);
    }

    /** Update an existing alert, including its optional mob effect GUI sprite. */
    public static boolean updateIfPresent(
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite
    ) {
        return updateIfPresent(key, severity, title, detail, icon, effectSprite, -1);
    }

    /** Update an existing alert, including optional effect sprite and accent override. */
    public static boolean updateIfPresent(
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb
    ) {
        if (key == null) {
            return false;
        }
        ItemStack safeIcon = icon == null ? ItemStack.EMPTY : icon.copy();
        for (Alert alert : ACTIVE) {
            if (key.equals(alert.key())) {
                alert.updateContent(severity, title, detail, safeIcon, effectSprite, accentOverrideRgb);
                return true;
            }
        }
        for (Alert alert : PENDING) {
            if (key.equals(alert.key())) {
                alert.updateContent(severity, title, detail, safeIcon, effectSprite, accentOverrideRgb);
                return true;
            }
        }
        return false;
    }

    /** Remove an alert by key, if present, and immediately fill any freed slot. */
    public static void remove(ModConfig config, String key) {
        if (key == null) {
            return;
        }
        boolean removedActive = ACTIVE.removeIf(alert -> key.equals(alert.key()));
        PENDING.removeIf(alert -> key.equals(alert.key()));
        if (removedActive) {
            fillSlots(config, System.currentTimeMillis());
        }
    }

    /** Expire old alerts, drop stale queued alerts and fill free slots. */
    public static void tick(ModConfig config) {
        long now = System.currentTimeMillis();
        ACTIVE.removeIf(alert -> now >= alert.expiresAtMs());
        PENDING.removeIf(alert -> now - alert.createdAtMs() > PENDING_TTL_MS);

        int maxVisible = maxVisible(config);
        while (ACTIVE.size() > maxVisible) {
            Alert overflow = ACTIVE.remove(ACTIVE.size() - 1);
            overflow.deactivate(now);
            PENDING.add(0, overflow);
        }
        fillSlots(config, now);
    }

    private static void fillSlots(ModConfig config, long now) {
        int maxVisible = maxVisible(config);
        while (ACTIVE.size() < maxVisible && !PENDING.isEmpty()) {
            Alert next = PENDING.remove(0);
            if (now - next.createdAtMs() > PENDING_TTL_MS) {
                continue;
            }
            next.activate(now);
            ACTIVE.add(next);
            queuedSound = AlertSeverity.moreSevere(queuedSound, next.severity());
        }
    }

    /** Play one sound for the highest severity raised since the last flush. */
    public static void flushSounds(ModConfig config) {
        AlertSeverity severity = queuedSound;
        queuedSound = null;
        if (severity == null || paused || !config.enabled) {
            return;
        }
        SoundPlayer.playForSeverity(config, severity);
    }

    public static List<Alert> visibleAlerts() {
        return Collections.unmodifiableList(ACTIVE);
    }

    public static boolean isPaused() {
        return paused;
    }

    public static void setPaused(boolean value) {
        paused = value;
        if (paused) {
            clearAll();
        }
    }

    /** Remove every active and queued alert. */
    public static void clearAll() {
        ACTIVE.clear();
        PENDING.clear();
        queuedSound = null;
    }

    public static void resetForNewWorld() {
        clearAll();
        paused = false;
    }

    public static void showPreview(ModConfig config) {
        paused = false;
        clearAll();

        push(config, null, AlertSeverity.INFO, "Inventory almost full", "2 empty slots left", new ItemStack(Items.CHEST));
        push(config, null, AlertSeverity.WARNING, "Hungry", "Can't sprint - 5 / 20 food", new ItemStack(Items.COOKED_BEEF));
        push(config, null, AlertSeverity.CRITICAL, "No totem in offhand", "1 totem left - equip it now", new ItemStack(Items.TOTEM_OF_UNDYING));
        push(
                config,
                null,
                AlertSeverity.WARNING,
                "Strength expires soon",
                "9 seconds remaining",
                ItemStack.EMPTY,
                Hud.getMobEffectSprite(MobEffects.STRENGTH)
        );
        push(config, null, AlertSeverity.CRITICAL, "Chestplate durability low", "8% left - 43 / 592", new ItemStack(Items.DIAMOND_CHESTPLATE));
        flushSounds(config);
    }

    private static int maxVisible(ModConfig config) {
        return Math.max(1, Math.min(6, config.maxVisibleAlerts));
    }
}
