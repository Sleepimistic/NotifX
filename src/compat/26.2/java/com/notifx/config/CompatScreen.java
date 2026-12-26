package com.notifx.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Version compatibility base for Minecraft 26.2 and 26.3, where Screen renders with explicit
 * mouse coordinates and a partial tick.
 */
public abstract class CompatScreen extends Screen {
    protected CompatScreen(Component title) {
        super(title);
    }

    /**
     * Draw the screen's custom background/content. Call {@link #renderWidgets} where the widgets
     * and buttons should appear in the layer order.
     */
    protected abstract void renderScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    /** Draws the vanilla widgets/buttons owned by this screen. */
    protected void renderWidgets(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        renderScreen(graphics, mouseX, mouseY, delta);
    }
}
