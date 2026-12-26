package com.notifx.config;

import com.notifx.hud.AlertHud;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Interactive WYSIWYG layout editor for the Dynamic Island. Everything can be tuned here without
 * leaving the screen: drag/arrow-key positioning, edge-handle resizing, length/height/text/scale
 * buttons, style, alignment, dynamic text sizing, icon and timing bar toggles.
 */
public final class LayoutEditorScreen extends CompatScreen {
    private static final int KEY_RIGHT = 262;
    private static final int KEY_LEFT = 263;
    private static final int KEY_DOWN = 264;
    private static final int KEY_UP = 265;
    private static final int KEY_LEFT_BRACKET = 91;
    private static final int KEY_RIGHT_BRACKET = 93;

    private static final float HANDLE_HIT_RADIUS = 11.0F;
    private static final int RESET_WIDTH = 240;

    private enum DragMode {
        NONE,
        MOVE,
        RESIZE_WIDTH,
        RESIZE_HEIGHT
    }

    private final Screen returnParent;
    private final AlertHud previewHud = new AlertHud();

    // Snapshot so Cancel / Esc restores the exact previous settings.
    private final HudAnchor savedAnchor;
    private final int savedOffsetX;
    private final int savedOffsetY;
    private final int savedBannerWidth;
    private final double savedScale;
    private final double savedHeightScale;
    private final double savedTextScale;
    private final boolean savedDynamicTextScale;
    private final IslandStyle savedIslandStyle;
    private final ContentAlignment savedContentAlignment;
    private final boolean savedShowIcon;
    private final boolean savedShowProgressBar;

    private DragMode dragMode = DragMode.NONE;
    private double moveGrabX = 0.0;
    private double moveGrabY = 0.0;
    private float resizeStartWidth = 0.0F;
    private float resizeFixedLeft = 0.0F;
    private double resizeStartPointerX = 0.0;
    private double resizeStartPointerY = 0.0;
    private float resizeStartHeightScale = 1.0F;
    private float resizeHeightUnit = 66.0F;
    private float resizeFixedTop = 0.0F;
    private boolean initialised = false;

    public LayoutEditorScreen(Screen returnParent) {
        super(Component.literal("Layout Editor"));
        this.returnParent = returnParent;
        ModConfig cfg = ModConfig.get();
        this.savedAnchor = cfg.anchor;
        this.savedOffsetX = cfg.offsetX;
        this.savedOffsetY = cfg.offsetY;
        this.savedBannerWidth = cfg.bannerWidth;
        this.savedScale = cfg.scale;
        this.savedHeightScale = cfg.heightScale;
        this.savedTextScale = cfg.textScale;
        this.savedDynamicTextScale = cfg.dynamicTextScale;
        this.savedIslandStyle = cfg.islandStyle;
        this.savedContentAlignment = cfg.contentAlignment;
        this.savedShowIcon = cfg.showIcon;
        this.savedShowProgressBar = cfg.showProgressBar;
    }

    @Override
    protected void init() {
        ModConfig cfg = ModConfig.get();
        if (!initialised) {
            initialised = true;
            float scale = AlertHud.overallScale(cfg);
            float maxWidth = AlertHud.maxConfigurableWidth(width, scale);
            if (cfg.bannerWidth > maxWidth) {
                cfg.bannerWidth = Math.max(AlertHud.MIN_WIDTH, (int) Math.floor(maxWidth));
            }
        }
        clampIntoView();

        // Row 1: text / length / height.
        int gap = 4;
        int margin = 12;
        int row1Y = height - 116;
        int row1Width = Math.max(40, (width - margin * 2 - gap * 5) / 6);
        int row1Total = row1Width * 6 + gap * 5;
        int row1X = (width - row1Total) / 2;
        String[] row1Labels = {"Text -", "Text +", "Len -", "Len +", "Height -", "Height +"};
        String[] row1Tips = {
                "Make text smaller (0.05x)",
                "Make text larger (0.05x)",
                "Shorten the island by 10 px",
                "Lengthen the island by 10 px",
                "Decrease vertical scale (0.05x)",
                "Increase vertical scale (0.05x)"
        };
        Runnable[] row1Actions = {
                () -> adjustTextScale(-0.05F),
                () -> adjustTextScale(0.05F),
                () -> nudgeWidth(-10),
                () -> nudgeWidth(10),
                () -> nudgeHeight(-0.05F),
                () -> nudgeHeight(0.05F)
        };
        for (int i = 0; i < 6; i++) {
            addRenderableWidget(tuneButton(
                    row1X + i * (row1Width + gap), row1Y, row1Width, 18,
                    row1Labels[i], row1Tips[i], row1Actions[i]
            ));
        }

        // Row 2: scale / style / alignment / dynamic text / icons / timing bar.
        int row2Y = height - 94;
        int row2Width = Math.max(36, (width - margin * 2 - gap * 6) / 7);
        int row2Total = row2Width * 7 + gap * 6;
        int row2X = (width - row2Total) / 2;
        String[] row2Labels = {"Scale -", "Scale +", "Style", "Align", "Dyn text", "Icons", "Bar"};
        String[] row2Tips = {
                "Decrease overall scale (0.05x)",
                "Increase overall scale (0.05x)",
                "Switch design style: Capsule / Top panel",
                "Cycle content alignment: Left / Center / Right",
                "Toggle dynamic text sizing (text resizes with the pill)",
                "Show or hide item / effect icons",
                "Show or hide timing bars"
        };
        Runnable[] row2Actions = {
                () -> adjustOverallScale(-0.05F),
                () -> adjustOverallScale(0.05F),
                this::cycleStyle,
                this::cycleAlignment,
                () -> cfg.dynamicTextScale = !cfg.dynamicTextScale,
                () -> cfg.showIcon = !cfg.showIcon,
                () -> cfg.showProgressBar = !cfg.showProgressBar
        };
        for (int i = 0; i < 7; i++) {
            addRenderableWidget(tuneButton(
                    row2X + i * (row2Width + gap), row2Y, row2Width, 18,
                    row2Labels[i], row2Tips[i], row2Actions[i]
            ));
        }

        // Footer: Reset / Done / Cancel.
        int buttonWidth = 84;
        int footerY = height - 36;
        int footerTotal = buttonWidth * 3 + gap * 2;
        int footerX = (width - footerTotal) / 2;
        addRenderableWidget(Button.builder(Component.literal("Reset"), button -> {
            resetLayout();
            clampIntoView();
            rebuildWidgets();
        }).bounds(footerX, footerY, buttonWidth, 20).tooltip(Tooltip.create(
                Component.literal("Reset position, length, vertical scale, overall scale, text scale and dynamic text")
        )).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            ModConfig.save();
            openConfig();
        }).bounds(footerX + buttonWidth + gap, footerY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> {
            restoreSnapshot();
            openConfig();
        }).bounds(footerX + (buttonWidth + gap) * 2, footerY, buttonWidth, 20).build());
    }

    private Button tuneButton(int x, int y, int w, int h, String label, String tooltip, Runnable action) {
        return Button.builder(Component.literal(label), button -> {
            action.run();
            rebuildWidgets();
        }).bounds(x, y, w, h).tooltip(Tooltip.create(Component.literal(tooltip))).build();
    }

    private void openConfig() {
        if (minecraft != null) {
            minecraft.gui.setScreen(ConfigScreen.create(returnParent));
        }
    }

    private void restoreSnapshot() {
        ModConfig cfg = ModConfig.get();
        cfg.anchor = savedAnchor;
        cfg.offsetX = savedOffsetX;
        cfg.offsetY = savedOffsetY;
        cfg.bannerWidth = savedBannerWidth;
        cfg.scale = savedScale;
        cfg.heightScale = savedHeightScale;
        cfg.textScale = savedTextScale;
        cfg.dynamicTextScale = savedDynamicTextScale;
        cfg.islandStyle = savedIslandStyle;
        cfg.contentAlignment = savedContentAlignment;
        cfg.showIcon = savedShowIcon;
        cfg.showProgressBar = savedShowProgressBar;
    }

    private static void resetLayout() {
        ModConfig cfg = ModConfig.get();
        cfg.anchor = HudAnchor.TOP_CENTER;
        cfg.offsetX = 0;
        cfg.offsetY = 0;
        cfg.bannerWidth = RESET_WIDTH;
        cfg.scale = 1.0;
        cfg.heightScale = 1.0;
        cfg.textScale = 1.0;
        cfg.dynamicTextScale = false;
    }

    @Override
    public void onClose() {
        restoreSnapshot();
        openConfig();
    }

    // ---------------------------------------------------------------------------------------------
    // Tunable actions
    // ---------------------------------------------------------------------------------------------

    private void adjustTextScale(float delta) {
        ModConfig cfg = ModConfig.get();
        float next = clampFloat(AlertHud.baseTextScale(cfg) + delta, AlertHud.MIN_TEXT_SCALE, AlertHud.MAX_TEXT_SCALE);
        cfg.textScale = Math.round(next * 100.0) / 100.0;
    }

    private void adjustOverallScale(float delta) {
        ModConfig cfg = ModConfig.get();
        float next = clampFloat(AlertHud.overallScale(cfg) + delta, AlertHud.MIN_OVERALL_SCALE, AlertHud.MAX_OVERALL_SCALE);
        cfg.scale = Math.round(next * 100.0) / 100.0;
        float maxWidth = AlertHud.maxConfigurableWidth(width, AlertHud.overallScale(cfg));
        if (cfg.bannerWidth > maxWidth) {
            cfg.bannerWidth = Math.max(AlertHud.MIN_WIDTH, (int) Math.floor(maxWidth));
        }
        clampIntoView();
    }

    private void cycleStyle() {
        ModConfig cfg = ModConfig.get();
        cfg.islandStyle = (cfg.islandStyle == IslandStyle.TOP_PANEL) ? IslandStyle.CAPSULE : IslandStyle.TOP_PANEL;
    }

    private void cycleAlignment() {
        ModConfig cfg = ModConfig.get();
        ContentAlignment current = cfg.contentAlignment == null ? ContentAlignment.LEFT : cfg.contentAlignment;
        cfg.contentAlignment = switch (current) {
            case LEFT -> ContentAlignment.CENTER;
            case CENTER -> ContentAlignment.RIGHT;
            case RIGHT -> ContentAlignment.LEFT;
        };
    }

    // ---------------------------------------------------------------------------------------------
    // Geometry
    // ---------------------------------------------------------------------------------------------

    private Bounds bounds() {
        ModConfig cfg = ModConfig.get();
        float scale = AlertHud.overallScale(cfg);
        float logicalWidth = AlertHud.effectiveLogicalWidth(cfg, width, scale);
        float logicalHeight = AlertHud.editorPreviewHeight(cfg, logicalWidth);
        float screenWidth = logicalWidth * scale;
        float screenHeight = logicalHeight * scale;
        HudAnchor anchor = cfg.anchor == null ? HudAnchor.TOP_CENTER : cfg.anchor;
        float left = anchor.anchorX(width, screenWidth) + cfg.offsetX;
        float top = anchor.anchorY(height, screenHeight) + cfg.offsetY;

        // Top panel style flares to the full width at the top edge and curves inward to a
        // narrower body; put the right resize handle on the body's side.
        float sideHandleInset = 0.0F;
        if (cfg.islandStyle == IslandStyle.TOP_PANEL) {
            float hs = AlertHud.heightScale(cfg);
            float neck = Math.min(16.0F * hs, Math.min(logicalWidth * 0.22F, logicalHeight * 0.45F));
            sideHandleInset = neck * scale;
        }
        return new Bounds(logicalWidth, logicalHeight, screenWidth, screenHeight, left, top, scale, anchor, sideHandleInset);
    }

    private void clampIntoView() {
        ModConfig cfg = ModConfig.get();
        Bounds b = bounds();

        float newLeft;
        if (b.screenWidth >= width) {
            newLeft = (width - b.screenWidth) / 2.0F;
        } else {
            newLeft = clampFloat(b.left, 0.0F, width - b.screenWidth);
        }

        float newTop;
        if (b.screenHeight >= height) {
            newTop = 0.0F;
        } else {
            newTop = clampFloat(b.top, 0.0F, height - b.screenHeight);
        }

        cfg.offsetX = Math.round(newLeft - b.anchor.anchorX(width, b.screenWidth));
        cfg.offsetY = Math.round(newTop - b.anchor.anchorY(height, b.screenHeight));

        Bounds after = bounds();
        if (after.screenWidth < width) {
            if (after.left < 0.0F) {
                cfg.offsetX += (int) Math.ceil(-after.left);
            } else if (after.left + after.screenWidth > width) {
                cfg.offsetX -= (int) Math.ceil(after.left + after.screenWidth - width);
            }
        }
        if (after.screenHeight < height) {
            if (after.top < 0.0F) {
                cfg.offsetY += (int) Math.ceil(-after.top);
            } else if (after.top + after.screenHeight > height) {
                cfg.offsetY -= (int) Math.ceil(after.top + after.screenHeight - height);
            }
        }
    }

    private boolean isInsideIsland(double mouseX, double mouseY, Bounds b) {
        return mouseX >= b.left && mouseX <= b.left + b.screenWidth
                && mouseY >= b.top && mouseY <= b.top + b.screenHeight;
    }

    private boolean isOverRightHandle(double mouseX, double mouseY, Bounds b) {
        double right = b.left + b.screenWidth - b.sideHandleInset;
        return Math.abs(mouseX - right) <= HANDLE_HIT_RADIUS
                && mouseY >= b.top - 4.0 && mouseY <= b.top + b.screenHeight + 8.0;
    }

    private boolean isOverBottomHandle(double mouseX, double mouseY, Bounds b) {
        double bottom = b.top + b.screenHeight;
        return Math.abs(mouseY - bottom) <= HANDLE_HIT_RADIUS
                && mouseX >= b.left - 4.0 && mouseX <= b.left + b.screenWidth + 8.0;
    }

    // ---------------------------------------------------------------------------------------------
    // Mouse interaction
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (!CompatMouse.isLeftClick(event)) {
            return false;
        }

        double mx = event.x();
        double my = event.y();
        Bounds b = bounds();

        if (isOverRightHandle(mx, my, b)) {
            dragMode = DragMode.RESIZE_WIDTH;
            resizeStartWidth = ModConfig.get().bannerWidth;
            resizeFixedLeft = b.left;
            resizeStartPointerX = mx;
            return true;
        }
        if (isOverBottomHandle(mx, my, b)) {
            ModConfig cfg = ModConfig.get();
            dragMode = DragMode.RESIZE_HEIGHT;
            resizeStartHeightScale = AlertHud.heightScale(cfg);
            resizeHeightUnit = AlertHud.previewHeightForScale(cfg, b.logicalWidth, 1.0F);
            resizeFixedTop = b.top;
            resizeStartPointerY = my;
            return true;
        }
        if (isInsideIsland(mx, my, b)) {
            dragMode = DragMode.MOVE;
            moveGrabX = mx - b.left;
            moveGrabY = my - b.top;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragMode == DragMode.NONE) {
            return super.mouseDragged(event, dragX, dragY);
        }
        double mx = event.x();
        double my = event.y();
        ModConfig cfg = ModConfig.get();

        switch (dragMode) {
            case MOVE -> {
                Bounds b = bounds();
                float desiredLeft = (float) (mx - moveGrabX);
                float desiredTop = (float) (my - moveGrabY);
                cfg.offsetX = Math.round(desiredLeft - b.anchor.anchorX(width, b.screenWidth));
                cfg.offsetY = Math.round(desiredTop - b.anchor.anchorY(height, b.screenHeight));
                clampIntoView();
            }
            case RESIZE_WIDTH -> {
                Bounds b = bounds();
                float maxWidth = AlertHud.maxConfigurableWidth(width, b.scale);
                float delta = (float) ((mx - resizeStartPointerX) / b.scale);
                float newWidth = clampFloat(resizeStartWidth + delta, AlertHud.MIN_WIDTH, maxWidth);
                cfg.bannerWidth = Math.max(AlertHud.MIN_WIDTH, Math.min((int) AlertHud.MAX_BANNER_WIDTH, (int) Math.floor(newWidth)));
                float logicalWidth = AlertHud.effectiveLogicalWidth(cfg, width, b.scale);
                cfg.offsetX = Math.round(resizeFixedLeft - b.anchor.anchorX(width, logicalWidth * b.scale));
                clampIntoView();
            }
            case RESIZE_HEIGHT -> {
                Bounds b = bounds();
                float delta = (float) ((my - resizeStartPointerY) / (resizeHeightUnit * b.scale));
                float newHeightScale = clampFloat(
                        resizeStartHeightScale + delta,
                        AlertHud.MIN_HEIGHT_SCALE,
                        AlertHud.MAX_HEIGHT_SCALE
                );
                cfg.heightScale = Math.round(newHeightScale * 100.0) / 100.0;
                float logicalWidth = AlertHud.effectiveLogicalWidth(cfg, width, b.scale);
                float logicalHeight = AlertHud.editorPreviewHeight(cfg, logicalWidth);
                cfg.offsetY = Math.round(resizeFixedTop - b.anchor.anchorY(height, logicalHeight * b.scale));
                clampIntoView();
            }
            default -> {
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragMode != DragMode.NONE) {
            dragMode = DragMode.NONE;
            return true;
        }
        return super.mouseReleased(event);
    }

    // ---------------------------------------------------------------------------------------------
    // Keyboard interaction
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        ModConfig cfg = ModConfig.get();

        if (key == KEY_LEFT || key == KEY_RIGHT || key == KEY_UP || key == KEY_DOWN) {
            if (event.hasShiftDown()) {
                if (key == KEY_LEFT) {
                    nudgeWidth(-10);
                } else if (key == KEY_RIGHT) {
                    nudgeWidth(10);
                } else if (key == KEY_UP) {
                    nudgeHeight(0.05F);
                } else {
                    nudgeHeight(-0.05F);
                }
            } else {
                if (key == KEY_LEFT) {
                    cfg.offsetX -= 1;
                } else if (key == KEY_RIGHT) {
                    cfg.offsetX += 1;
                } else if (key == KEY_UP) {
                    cfg.offsetY -= 1;
                } else {
                    cfg.offsetY += 1;
                }
                clampIntoView();
            }
            return true;
        }

        if (key == KEY_LEFT_BRACKET || key == KEY_RIGHT_BRACKET) {
            adjustTextScale(key == KEY_RIGHT_BRACKET ? 0.05F : -0.05F);
            return true;
        }

        return super.keyPressed(event);
    }

    private void nudgeWidth(int delta) {
        ModConfig cfg = ModConfig.get();
        Bounds b = bounds();
        float maxWidth = AlertHud.maxConfigurableWidth(width, b.scale);
        float newWidth = clampFloat(cfg.bannerWidth + delta, AlertHud.MIN_WIDTH, maxWidth);
        cfg.bannerWidth = Math.max(AlertHud.MIN_WIDTH, Math.min((int) AlertHud.MAX_BANNER_WIDTH, (int) Math.floor(newWidth)));
        float logicalWidth = AlertHud.effectiveLogicalWidth(cfg, width, b.scale);
        cfg.offsetX = Math.round(b.left - b.anchor.anchorX(width, logicalWidth * b.scale));
        clampIntoView();
    }

    private void nudgeHeight(float delta) {
        ModConfig cfg = ModConfig.get();
        Bounds b = bounds();
        float newHeightScale = clampFloat(
                AlertHud.heightScale(cfg) + delta,
                AlertHud.MIN_HEIGHT_SCALE,
                AlertHud.MAX_HEIGHT_SCALE
        );
        cfg.heightScale = Math.round(newHeightScale * 100.0) / 100.0;
        float logicalHeight = AlertHud.editorPreviewHeight(cfg, b.logicalWidth);
        cfg.offsetY = Math.round(b.top - b.anchor.anchorY(height, logicalHeight * b.scale));
        clampIntoView();
    }

    // ---------------------------------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------------------------------

    @Override
    protected void renderScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        ModConfig cfg = ModConfig.get();
        Bounds b = bounds();
        long now = System.currentTimeMillis();

        int outlineLeft = Math.round(b.left) - 2;
        int outlineTop = Math.max(0, Math.round(b.top) - 2);
        int outlineRight = Math.round(b.left + b.screenWidth) + 2;
        int outlineBottom = Math.round(b.top + b.screenHeight) + 2;
        graphics.outline(outlineLeft, outlineTop, outlineRight, outlineBottom, 0x44FFFFFF);

        previewHud.renderEditorPreview(graphics, font, cfg, b.left, b.top, b.logicalWidth, b.logicalHeight, now);
        drawHandles(graphics, b, mouseX, mouseY);

        float hs = AlertHud.heightScale(cfg);
        float effText = AlertHud.effectiveTextScale(cfg, b.logicalWidth, hs);
        float overall = AlertHud.overallScale(cfg);
        ContentAlignment align = cfg.contentAlignment == null ? ContentAlignment.LEFT : cfg.contentAlignment;
        IslandStyle style = cfg.islandStyle == null ? IslandStyle.CAPSULE : cfg.islandStyle;

        int infoY = height - 142;
        String metrics = "Layout Editor  |  L " + Math.round(b.logicalWidth * b.scale)
                + " px  |  H " + String.format(Locale.ROOT, "%.2fx", hs)
                + "  |  Text " + String.format(Locale.ROOT, "%.2fx", effText) + (cfg.dynamicTextScale ? " (dyn)" : "")
                + "  |  Scale " + String.format(Locale.ROOT, "%.2fx", overall);
        String flags = "Style: " + (style == IslandStyle.TOP_PANEL ? "Top panel" : "Capsule")
                + "  |  Align: " + switch (align) {
                    case LEFT -> "Left";
                    case CENTER -> "Center";
                    case RIGHT -> "Right";
                }
                + "  |  Dyn text: " + (cfg.dynamicTextScale ? "On" : "Off")
                + "  |  Icons: " + (cfg.showIcon ? "On" : "Off")
                + "  |  Bar: " + (cfg.showProgressBar ? "On" : "Off");
        String hint = "Drag island / handles to move & resize  |  Arrows move  |  Shift+Arrows resize  |  [ ] text size";

        graphics.centeredText(font, fit(metrics, width - 10), width / 2, infoY, 0xFFFFFFFF);
        graphics.centeredText(font, fit(flags, width - 10), width / 2, infoY + 11, 0xFFC8D0DC);
        graphics.centeredText(font, fit(hint, width - 10), width / 2, height - 62, 0xFF9AA5B4);

        renderWidgets(graphics, mouseX, mouseY, delta);
    }

    private void drawHandles(GuiGraphicsExtractor graphics, Bounds b, int mouseX, int mouseY) {
        int right = Math.round(b.left + b.screenWidth - b.sideHandleInset);
        int bottom = Math.round(b.top + b.screenHeight);
        int centerY = Math.round(b.top + b.screenHeight / 2.0F);
        int centerX = Math.round(b.left + b.screenWidth / 2.0F);

        boolean rightActive = dragMode == DragMode.RESIZE_WIDTH
                || (dragMode == DragMode.NONE && isOverRightHandle(mouseX, mouseY, b));
        boolean bottomActive = dragMode == DragMode.RESIZE_HEIGHT
                || (dragMode == DragMode.NONE && isOverBottomHandle(mouseX, mouseY, b));

        int handleColor = 0xFFFFD166;
        int idleColor = 0xCCFFD166;

        graphics.fill(right - 3, centerY - 11, right + 3, centerY + 11, 0x99000000);
        graphics.fill(right - 2, centerY - 10, right + 2, centerY + 10, rightActive ? handleColor : idleColor);
        graphics.fill(centerX - 13, bottom - 3, centerX + 13, bottom + 3, 0x99000000);
        graphics.fill(centerX - 12, bottom - 2, centerX + 12, bottom + 2, bottomActive ? handleColor : idleColor);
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

    private static float clampFloat(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Bounds(
            float logicalWidth,
            float logicalHeight,
            float screenWidth,
            float screenHeight,
            float left,
            float top,
            float scale,
            HudAnchor anchor,
            float sideHandleInset
    ) {
    }
}
