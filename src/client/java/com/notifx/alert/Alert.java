package com.notifx.alert;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * A single alert banner. Instances are mutated on the client thread only.
 */
public final class Alert {
    private final long id;
    private final String key;
    private final long durationMs;
    private AlertSeverity severity;
    private String title;
    private String detail;
    private ItemStack icon;
    private Identifier effectSprite;
    private int accentOverrideRgb = -1;
    private long createdAtMs;
    private long expiresAtMs;
    private boolean active;

    public Alert(long id, String key, AlertSeverity severity, String title, String detail, ItemStack icon, long durationMs) {
        this(id, key, severity, title, detail, icon, null, durationMs);
    }

    public Alert(
            long id,
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            long durationMs
    ) {
        this(id, key, severity, title, detail, icon, effectSprite, -1, durationMs);
    }

    public Alert(
            long id,
            String key,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb,
            long durationMs
    ) {
        this.id = id;
        this.key = key;
        this.severity = severity;
        this.title = title;
        this.detail = detail;
        this.icon = icon;
        this.effectSprite = effectSprite;
        this.accentOverrideRgb = accentOverrideRgb;
        this.durationMs = Math.max(250L, durationMs);
        long now = System.currentTimeMillis();
        this.createdAtMs = now;
        this.expiresAtMs = now + this.durationMs;
        this.active = true;
    }

    public long id() {
        return id;
    }

    public String key() {
        return key;
    }

    public AlertSeverity severity() {
        return severity;
    }

    public String title() {
        return title;
    }

    public String detail() {
        return detail;
    }

    public ItemStack icon() {
        return icon;
    }

    /** Mob effect GUI sprite (e.g. {@code minecraft:mob_effect/regeneration}), or {@code null} for item alerts. */
    public Identifier effectSprite() {
        return effectSprite;
    }

    /** Custom RGB accent color, or {@code -1} to use the severity color. */
    public int accentOverrideRgb() {
        return accentOverrideRgb;
    }

    public long createdAtMs() {
        return createdAtMs;
    }

    public long expiresAtMs() {
        return expiresAtMs;
    }

    public long durationMs() {
        return durationMs;
    }

    public boolean isActive() {
        return active;
    }

    /** Update the visible content without resetting this alert's lifetime. */
    public void updateContent(AlertSeverity severity, String title, String detail, ItemStack icon) {
        updateContent(severity, title, detail, icon, null);
    }

    /** Update the visible content, including an optional mob effect sprite. */
    public void updateContent(AlertSeverity severity, String title, String detail, ItemStack icon, Identifier effectSprite) {
        updateContent(severity, title, detail, icon, effectSprite, -1);
    }

    /** Update the visible content, including optional effect sprite and custom accent color. */
    public void updateContent(
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb
    ) {
        this.severity = severity;
        this.title = title;
        this.detail = detail;
        this.icon = icon;
        this.effectSprite = effectSprite;
        this.accentOverrideRgb = accentOverrideRgb;
    }

    /** Mark as shown now and start a fresh lifetime. */
    public void activate(long now) {
        this.active = true;
        this.createdAtMs = now;
        this.expiresAtMs = now + durationMs;
    }

    /** Move a previously visible alert back into the waiting queue. */
    public void deactivate(long now) {
        this.active = false;
        this.createdAtMs = now;
        this.expiresAtMs = now;
    }
}
