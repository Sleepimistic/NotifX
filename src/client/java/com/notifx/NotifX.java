package com.notifx;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared constants for NotifX.
 */
public final class NotifX {
    public static final String MOD_ID = "notifx";
    public static final String MOD_NAME = "NotifX";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private NotifX() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
