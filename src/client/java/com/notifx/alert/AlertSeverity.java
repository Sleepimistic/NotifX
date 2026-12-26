package com.notifx.alert;

import com.notifx.config.AlertSound;
import com.notifx.config.ModConfig;

/**
 * Severity of an alert. Ordinal order is used to pick the most important sound when several
 * alerts are raised in the same tick.
 */
public enum AlertSeverity {
    INFO,
    WARNING,
    CRITICAL;

    public int accentRgb(ModConfig config) {
        return switch (this) {
            case INFO -> config.infoColor & 0xFFFFFF;
            case WARNING -> config.warningColor & 0xFFFFFF;
            case CRITICAL -> config.criticalColor & 0xFFFFFF;
        };
    }

    public AlertSound sound(ModConfig config) {
        return switch (this) {
            case INFO -> config.infoSound;
            case WARNING -> config.warningSound;
            case CRITICAL -> config.criticalSound;
        };
    }

    public static AlertSeverity moreSevere(AlertSeverity a, AlertSeverity b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.ordinal() >= b.ordinal() ? a : b;
    }
}
