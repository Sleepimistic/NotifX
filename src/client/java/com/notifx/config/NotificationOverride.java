package com.notifx.config;

import dev.isxander.yacl3.config.v2.api.SerialEntry;

/**
 * Per-notification customization. Empty strings and {@code enabled = true} mean "use the
 * built-in default" for that aspect.
 */
public final class NotificationOverride {
    @SerialEntry(comment = "Custom title template; empty = built-in title. Supports {placeholders}.")
    public String title = "";

    @SerialEntry(comment = "Custom detail text template; empty = built-in detail. Supports {placeholders}.")
    public String detail = "";

    @SerialEntry(comment = "Custom icon as a Minecraft item id (e.g. golden_apple or minecraft:totem_of_undying); empty = automatic icon")
    public String icon = "";

    @SerialEntry(comment = "Custom accent color as hex RRGGBB (e.g. FF8800); empty = automatic severity color")
    public String colorHex = "";

    @SerialEntry(comment = "Set to false to disable just this notification")
    public boolean enabled = true;

    public boolean isDefault() {
        return title.isBlank() && detail.isBlank() && icon.isBlank() && colorHex.isBlank() && enabled;
    }

    /** Parse "RRGGBB" or "#RRGGBB"; returns null when empty or invalid. */
    public static Integer parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        }
        if (clean.length() != 6) {
            return null;
        }
        try {
            return Integer.parseInt(clean, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static String normalizeColorInput(String raw) {
        String clean = raw == null ? "" : raw.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        }
        return clean.toUpperCase(java.util.Locale.ROOT);
    }
}
