package com.notifx.config;

import net.minecraft.client.input.MouseButtonEvent;

/**
 * Mouse-button compatibility for Minecraft 26.2, which uses 0-based GLFW button codes
 * (left = 0, right = 1, middle = 2).
 */
final class CompatMouse {
    private CompatMouse() {
    }

    static boolean isLeftClick(MouseButtonEvent event) {
        return event.button() == 0;
    }
}
