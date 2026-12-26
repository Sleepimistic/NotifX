package com.notifx;

import com.mojang.blaze3d.platform.InputConstants;
import com.notifx.alert.AlertEngine;
import com.notifx.alert.AlertManager;
import com.notifx.config.ConfigScreen;
import com.notifx.config.ModConfig;
import com.notifx.hud.AlertHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client-only entrypoint. Everything NotifX does happens locally in this client.
 */
public final class NotifXClient implements ClientModInitializer {
    private static KeyMapping toggleAlertsKey;
    private static KeyMapping openConfigKey;
    private static boolean setupReminderShown = false;

    @Override
    public void onInitializeClient() {
        ModConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(NotifX.id("general"));
        toggleAlertsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.notifx.toggle_alerts",
                keyboardType(),
                InputConstants.KEY_K,
                category
        ));
        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.notifx.open_config",
                keyboardType(),
                InputConstants.KEY_RSHIFT,
                category
        ));

        HudElementRegistry.addLast(NotifX.id("alerts"), new AlertHud());
        ClientTickEvents.END_CLIENT_TICK.register(this::onEndClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            AlertEngine.resetForDisconnect();
            setupReminderShown = false;
        });

        NotifX.LOGGER.info("NotifX initialised (client-side only, no server packets).");
    }

    /**
     * InputConstants renamed Type.KEYSYM to Type.KEYBOARD in 26.3. Look it up by name so the
     * same source compiles and links on 26.2, 26.3 and 26.4+.
     */
    private static InputConstants.Type keyboardType() {
        for (InputConstants.Type type : InputConstants.Type.values()) {
            String name = type.name();
            if ("KEYBOARD".equals(name) || "KEYSYM".equals(name)) {
                return type;
            }
        }
        return InputConstants.Type.values()[0];
    }

    private void onEndClientTick(Minecraft mc) {
        while (openConfigKey.consumeClick()) {
            if (mc.gui.screen() == null) {
                mc.gui.setScreen(ConfigScreen.create(null));
            }
        }
        while (toggleAlertsKey.consumeClick()) {
            boolean paused = !AlertManager.isPaused();
            AlertManager.setPaused(paused);
            // Purely local overlay message, nothing is sent to the server.
            mc.gui.hud.setOverlayMessage(
                    Component.translatable(paused ? "notifx.message.alerts_off" : "notifx.message.alerts_on"),
                    false
            );
        }

        // Friendly one-time nudge per session while the first-run setup is still pending.
        if (mc.player != null && !ModConfig.get().setupCompleted) {
            if (!setupReminderShown) {
                setupReminderShown = true;
                mc.gui.hud.setOverlayMessage(Component.translatable("notifx.setup.reminder"), false);
            }
        } else if (ModConfig.get().setupCompleted) {
            setupReminderShown = false;
        }

        AlertEngine.onEndTick(mc);
    }
}
