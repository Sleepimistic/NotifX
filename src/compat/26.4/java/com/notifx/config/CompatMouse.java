package com.notifx.config;

import net.minecraft.client.input.MouseButtonEvent;

/**
 * Mouse-button compatibility for Minecraft 26.4+, which exposes explicit MouseButtonEvent
 * helper methods (left button = 1).
 */
final class CompatMouse {
    private CompatMouse() {
    }

    static boolean isLeftClick(MouseButtonEvent event) {
        return event.isLeftMouse();
    }
}
