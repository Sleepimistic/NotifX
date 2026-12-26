package com.notifx.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Version compatibility base for Minecraft 26.4+, where Screen renders with only the graphics
 * extractor (mouse coordinates now live on the extractor).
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
        super.extractRenderState(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        renderScreen(graphics, graphics.mouseX(), graphics.mouseY(), 0.0F);
    }
}
