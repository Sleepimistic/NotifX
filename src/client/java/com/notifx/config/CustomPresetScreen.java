package com.notifx.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Custom playstyle preset picker opened from the setup wizard. Shows every notification group
 * with a plain-language trigger description and an On/Off switch.
 */
public final class CustomPresetScreen extends Screen {
    private final SetupWizardScreen wizard;
    private int page = 0;

    public CustomPresetScreen(SetupWizardScreen wizard) {
        super(Component.literal("Custom preset"));
        this.wizard = wizard;
    }

    @Override
    protected void init() {
        ModConfig cfg = ModConfig.get();
        WizardNotificationGroup[] groups = WizardNotificationGroup.values();
        int pageCount = WizardNotificationGroup.pageCount();
        page = Math.max(0, Math.min(page, pageCount - 1));
        int start = page * WizardNotificationGroup.PAGE_SIZE;

        int x0 = 14;
        int toggleWidth = 56;
        int toggleX = width - x0 - toggleWidth;
        for (int row = 0; row < WizardNotificationGroup.PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= groups.length) {
                break;
            }
            WizardNotificationGroup group = groups[index];
            int rowY = 48 + row * 26;
            boolean on = group.isEnabled(cfg);
            addRenderableWidget(Button.builder(Component.literal(on ? "On" : "Off"), button -> {
                group.toggle(cfg);
                rebuildWidgets();
            }).bounds(toggleX, rowY + 2, toggleWidth, 18).build());
        }

        int cx = width / 2;
        Button prev = Button.builder(Component.literal("<"), button -> {
            if (page > 0) {
                page--;
                rebuildWidgets();
            }
        }).bounds(cx - 58, 184, 24, 16).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), button -> {
            if (page < pageCount - 1) {
                page++;
                rebuildWidgets();
            }
        }).bounds(cx + 34, 184, 24, 16).build();
        next.active = page < pageCount - 1;
        addRenderableWidget(next);

        int gap = 8;
        int bw = 100;
        int total = bw * 2 + gap;
        int bx = (width - total) / 2;
        int by = height - 28;
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> backToWizard(false))
                .bounds(bx, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> backToWizard(true))
                .bounds(bx + bw + gap, by, bw, 20).build());
    }

    private void backToWizard(boolean done) {
        if (minecraft == null) {
            return;
        }
        if (done) {
            wizard.onCustomPresetDone();
        } else {
            wizard.onCustomPresetCancelled();
        }
        minecraft.gui.setScreen(wizard);
    }

    @Override
    public void onClose() {
        backToWizard(false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        ModConfig cfg = ModConfig.get();
        int cx = width / 2;
        graphics.centeredText(font, title, cx, 10, 0xFFFFFFFF);
        graphics.centeredText(
                font,
                fit("Click On/Off for each alert group. The line under each name explains when it triggers.", width - 16),
                cx,
                24,
                0xFFC8D0DC
        );

        WizardNotificationGroup[] groups = WizardNotificationGroup.values();
        int pageCount = WizardNotificationGroup.pageCount();
        int start = page * WizardNotificationGroup.PAGE_SIZE;
        int x0 = 14;
        int toggleWidth = 56;
        int toggleX = width - x0 - toggleWidth;
        int maxDescWidth = Math.max(40, toggleX - x0 - 8);

        for (int row = 0; row < WizardNotificationGroup.PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= groups.length) {
                break;
            }
            WizardNotificationGroup group = groups[index];
            int rowY = 48 + row * 26;
            boolean on = group.isEnabled(cfg);
            graphics.fill(x0 - 7, rowY, x0 - 4, rowY + 21, on ? 0xFF4FC3F7 : 0xFF5A6270);
            graphics.text(font, fit(group.label(), maxDescWidth), x0, rowY, on ? 0xFFFFFFFF : 0xFFB0B8C4, true);
            graphics.text(font, fit(group.triggerDescription(), maxDescWidth), x0, rowY + 10, on ? 0xFFB8C7D9 : 0xFF7E8896, false);
        }
        graphics.centeredText(font, "Page " + (page + 1) + " / " + pageCount, cx, 188, 0xFFC8D0DC);

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int available = maxWidth - font.width("...");
        if (available <= 0) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, available).stripTrailing() + "...";
    }
}
