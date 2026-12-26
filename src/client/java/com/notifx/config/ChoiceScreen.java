package com.notifx.config;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Generic multi-choice picker. Every option is a real button (no typing, no dropdown); clicking
 * one selects it and returns to a fresh settings screen so the chosen value is shown everywhere.
 * An optional preview renderer can draw a visual sample for each choice.
 */
public final class ChoiceScreen<T> extends Screen {
    @FunctionalInterface
    public interface PreviewRenderer<T> {
        void render(
                GuiGraphicsExtractor graphics,
                Font font,
                T choice,
                float x,
                float y,
                float width,
                float height,
                boolean selected,
                long now
        );
    }

    private final Screen returnParent;
    private final List<T> choices;
    private final T current;
    private final Function<T, Component> labeler;
    private final Consumer<T> onSelect;
    private final PreviewRenderer<T> previewRenderer;

    private int[] previewX;
    private int[] previewY;
    private int[] previewW;
    private int[] previewH;

    public ChoiceScreen(
            Screen returnParent,
            Component title,
            List<T> choices,
            T current,
            Function<T, Component> labeler,
            Consumer<T> onSelect
    ) {
        this(returnParent, title, choices, current, labeler, onSelect, null);
    }

    public ChoiceScreen(
            Screen returnParent,
            Component title,
            List<T> choices,
            T current,
            Function<T, Component> labeler,
            Consumer<T> onSelect,
            PreviewRenderer<T> previewRenderer
    ) {
        super(title);
        this.returnParent = returnParent;
        this.choices = choices;
        this.current = current;
        this.labeler = labeler;
        this.onSelect = onSelect;
        this.previewRenderer = previewRenderer;
    }

    private boolean isSelected(T choice) {
        return choice == current || choice.equals(current);
    }

    @Override
    protected void init() {
        int gap = 8;
        int buttonHeight = 20;
        int rowGap = 4;

        if (previewRenderer != null) {
            initWithPreviews(gap, buttonHeight);
            addRenderableWidget(Button.builder(Component.literal("Back"), button -> close())
                    .bounds((width - 100) / 2, height - 28, 100, 20)
                    .build());
            return;
        }

        int columns = choices.size() > 6 ? 2 : 1;
        int rows = (choices.size() + columns - 1) / columns;

        int buttonWidth;
        if (columns == 1) {
            buttonWidth = Math.min(240, Math.max(150, width - 80));
        } else {
            int available = Math.min(width - 24, 390);
            buttonWidth = (available - gap) / 2;
        }
        int totalWidth = buttonWidth * columns + gap * (columns - 1);
        int totalHeight = rows * buttonHeight + rowGap * (rows - 1);
        int startX = (width - totalWidth) / 2;
        int startY = Math.max(44, (height - totalHeight) / 2);

        for (int i = 0; i < choices.size(); i++) {
            T choice = choices.get(i);
            int row = i / columns;
            int col = i % columns;
            Component label = labeler.apply(choice);
            Component buttonLabel = isSelected(choice)
                    ? Component.literal("> ").append(label).append(" <")
                    : Component.literal("  ").append(label);
            addRenderableWidget(Button.builder(buttonLabel, button -> select(choice))
                    .bounds(startX + col * (buttonWidth + gap), startY + row * (buttonHeight + rowGap), buttonWidth, buttonHeight)
                    .build());
        }

        addRenderableWidget(Button.builder(Component.literal("Back"), button -> close())
                .bounds((width - 100) / 2, height - 28, 100, 20)
                .build());
    }

    private void initWithPreviews(int gap, int buttonHeight) {
        int count = choices.size();
        int columns = count <= 1 ? 1 : 2;
        int rows = (count + columns - 1) / columns;
        int previewHeight = 44;
        int previewGap = 6;
        int rowSpacing = 8;

        int cellWidth;
        if (columns == 1) {
            cellWidth = Math.min(260, Math.max(170, width - 80));
        } else {
            int available = Math.min(width - 24, 420);
            cellWidth = (available - gap) / 2;
        }
        int cellHeight = previewHeight + previewGap + buttonHeight;
        int totalWidth = cellWidth * columns + gap * (columns - 1);
        int totalHeight = rows * cellHeight + rowSpacing * (rows - 1);
        int startX = (width - totalWidth) / 2;
        int startY = Math.max(46, (height - totalHeight) / 2);

        previewX = new int[count];
        previewY = new int[count];
        previewW = new int[count];
        previewH = new int[count];

        for (int i = 0; i < count; i++) {
            T choice = choices.get(i);
            int row = i / columns;
            int col = i % columns;
            int cellX = startX + col * (cellWidth + gap);
            int cellY = startY + row * (cellHeight + rowSpacing);
            previewX[i] = cellX;
            previewY[i] = cellY;
            previewW[i] = cellWidth;
            previewH[i] = previewHeight;

            Component label = labeler.apply(choice);
            Component buttonLabel = isSelected(choice)
                    ? Component.literal("> ").append(label).append(" <")
                    : Component.literal("  ").append(label);
            addRenderableWidget(Button.builder(buttonLabel, button -> select(choice))
                    .bounds(cellX, cellY + previewHeight + previewGap, cellWidth, buttonHeight)
                    .build());
        }
    }

    private void select(T choice) {
        onSelect.accept(choice);
        if (minecraft != null) {
            minecraft.gui.setScreen(ConfigScreen.create(returnParent));
        }
    }

    private void close() {
        if (minecraft != null) {
            minecraft.gui.setScreen(ConfigScreen.create(returnParent));
        }
    }

    @Override
    public void onClose() {
        close();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        if (previewRenderer != null && previewX != null) {
            for (int i = 0; i < choices.size(); i++) {
                T choice = choices.get(i);
                boolean selected = isSelected(choice);
                int x = previewX[i];
                int y = previewY[i];
                int w = previewW[i];
                int h = previewH[i];
                graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, selected ? 0x334FC3F7 : 0x18FFFFFF);
                previewRenderer.render(graphics, font, choice, x, y, w, h, selected, now);
            }
        }

        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        String hint = "Click an option to select it";
        if (font.width(hint) > width - 16) {
            hint = font.plainSubstrByWidth(hint, width - 16);
        }
        graphics.centeredText(font, hint, width / 2, 25, 0xFFAAB2C0);
    }
}
