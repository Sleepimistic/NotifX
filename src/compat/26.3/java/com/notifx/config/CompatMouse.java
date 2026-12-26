package com.notifx.config;

import net.minecraft.client.input.MouseButtonEvent;

/**
 * Mouse-button compatibility for Minecraft 26.3, which switched to 1-based button codes
 * (left = 1, middle = 2, right = 3).
 */
final class CompatMouse {
    private CompatMouse() {
    }

    static boolean isLeftClick(MouseButtonEvent event) {
        return event.button() == 1;
    }
}
