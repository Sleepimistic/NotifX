package com.notifx.config;

import com.notifx.alert.NotificationType;
import com.notifx.alert.SupplyRule;
import com.notifx.hud.AlertHud;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Notifications tuning tab: pick any notification type on the left, see a live preview on the
 * right and override its title, detail, icon item, accent color and enabled state.
 */
public final class NotificationTuningScreen extends Screen {
    private static final int PAGE_SIZE = 6;
    private static final NotificationType[] TYPES = NotificationType.values();

    private final Screen returnParent;
    private final AlertHud previewHud = new AlertHud();
    private NotificationType selectedType = TYPES[0];
    private int page = 0;

    private EditBox titleBox;
    private EditBox detailBox;
    private EditBox iconBox;
    private EditBox colorBox;
    private boolean updatingFields = false;

    public NotificationTuningScreen(Screen returnParent) {
        super(Component.literal("Notifications"));
        this.returnParent = returnParent;
    }

    private int leftX() {
        return 8;
    }

    private int leftWidth() {
        return Math.min(132, Math.max(106, width / 3 - 6));
    }

    private int rightX() {
        return leftX() + leftWidth() + 8;
    }

    private int rightWidth() {
        return width - rightX() - 8;
    }

    private int pageCount() {
        return Math.max(1, (TYPES.length + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void init() {
        ModConfig cfg = ModConfig.get();
        int leftX = leftX();
        int leftW = leftWidth();

        // Notification type list (paged).
        int start = page * PAGE_SIZE;
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= TYPES.length) {
                break;
            }
            NotificationType type = TYPES[index];
            String prefix = type == selectedType ? "> " : "  ";
            String label = fit(prefix + type.displayName(), leftW - 8);
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                selectedType = type;
                rebuildWidgets();
            }).bounds(leftX, 26 + row * 20, leftW, 18).build());
        }

        int pagerY = 150;
        int half = (leftW - 4) / 2;
        Button prev = Button.builder(Component.literal("Prev"), button -> {
            if (page > 0) {
                page--;
                selectedType = TYPES[Math.min(TYPES.length - 1, page * PAGE_SIZE)];
                rebuildWidgets();
            }
        }).bounds(leftX, pagerY, half, 16).build();
        prev.active = page > 0;
        addRenderableWidget(prev);

        Button next = Button.builder(Component.literal("Next"), button -> {
            if (page < pageCount() - 1) {
                page++;
                selectedType = TYPES[Math.min(TYPES.length - 1, page * PAGE_SIZE)];
                rebuildWidgets();
            }
        }).bounds(leftX + half + 4, pagerY, half, 16).build();
        next.active = page < pageCount() - 1;
        addRenderableWidget(next);

        // Right side fields.
        int rightX = rightX();
        int rightW = rightWidth();
        int labelW = 46;
        int boxX = rightX + labelW;
        int boxW = Math.max(60, rightW - labelW);

        NotificationOverride override = cfg.overrides().get(selectedType.id());

        updatingFields = true;

        titleBox = new EditBox(font, boxX, 82, boxW, 18, Component.literal("Title"));
        titleBox.setMaxLength(256);
        titleBox.setBordered(true);
        titleBox.setHint(Component.literal(selectedType.defaultTitle()));
        titleBox.setValue(override == null ? "" : override.title);
        titleBox.setResponder(text -> updateOverride(ov -> ov.title = text));
        addRenderableWidget(titleBox);

        detailBox = new EditBox(font, boxX, 103, boxW, 18, Component.literal("Detail"));
        detailBox.setMaxLength(256);
        detailBox.setBordered(true);
        detailBox.setHint(Component.literal(selectedType.defaultDetail()));
        detailBox.setValue(override == null ? "" : override.detail);
        detailBox.setResponder(text -> updateOverride(ov -> ov.detail = text));
        addRenderableWidget(detailBox);

        iconBox = new EditBox(font, boxX, 124, boxW, 18, Component.literal("Icon item"));
        iconBox.setMaxLength(128);
        iconBox.setBordered(true);
        iconBox.setHint(Component.literal("item id, e.g. golden_apple"));
        iconBox.setValue(override == null ? "" : override.icon);
        iconBox.setResponder(text -> updateOverride(ov -> ov.icon = text.trim()));
        addRenderableWidget(iconBox);

        colorBox = new EditBox(font, boxX, 145, boxW, 18, Component.literal("Color"));
        colorBox.setMaxLength(8);
        colorBox.setBordered(true);
        colorBox.setHint(Component.literal("RRGGBB, e.g. FF8800"));
        colorBox.setValue(override == null ? "" : override.colorHex);
        colorBox.setResponder(text -> updateOverride(ov -> ov.colorHex = NotificationOverride.normalizeColorInput(text)));
        addRenderableWidget(colorBox);

        updatingFields = false;

        // Enabled toggle and reset button.
        boolean enabled = override == null || override.enabled;
        int buttonY = 166;
        int halfW = (rightW - 4) / 2;
        addRenderableWidget(Button.builder(
                Component.literal("Notification: " + (enabled ? "On" : "Off")),
                button -> {
                    NotificationOverride ov = ensureOverride();
                    boolean nowEnabled = ov.enabled;
                    ov.enabled = !nowEnabled;
                    persistAndCleanup();
                    rebuildWidgets();
                }
        ).bounds(rightX, buttonY, halfW, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Reset to default"), button -> {
            ModConfig.get().overrides().remove(selectedType.id());
            ModConfig.save();
            rebuildWidgets();
        }).bounds(rightX + halfW + 4, buttonY, halfW, 18).build());

        // Back button at the very bottom.
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> openConfig())
                .bounds((width - 110) / 2, height - 28, 110, 20)
                .build());
    }

    private void openConfig() {
        if (minecraft != null) {
            minecraft.gui.setScreen(ConfigScreen.create(returnParent));
        }
    }

    @Override
    public void onClose() {
        openConfig();
    }

    private NotificationOverride ensureOverride() {
        return ModConfig.get().overrides().computeIfAbsent(selectedType.id(), key -> new NotificationOverride());
    }

    private void updateOverride(java.util.function.Consumer<NotificationOverride> mutator) {
        if (updatingFields) {
            return;
        }
        NotificationOverride override = ensureOverride();
        mutator.accept(override);
        persistAndCleanup();
    }

    private void persistAndCleanup() {
        ModConfig cfg = ModConfig.get();
        NotificationOverride override = cfg.overrides().get(selectedType.id());
        if (override != null && override.isDefault()) {
            cfg.overrides().remove(selectedType.id());
        }
        ModConfig.save();
    }

    private Integer parseHex(String raw) {
        return NotificationOverride.parseColor(raw);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Type list background is just a subtle panel behind the buttons.
        int leftX = leftX();
        int leftW = leftWidth();
        graphics.fill(leftX - 2, 22, leftX + leftW + 2, 192, 0x7010141C);

        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 7, 0xFFFFFFFF);

        ModConfig cfg = ModConfig.get();
        NotificationOverride override = cfg.overrides().get(selectedType.id());
        boolean enabled = override == null || override.enabled;
        long now = System.currentTimeMillis();

        // Resolve custom icon / color and preview text.
        ItemStack icon = selectedType.sampleIcon();
        net.minecraft.resources.Identifier sprite = selectedType.sampleEffectSprite();
        int accent = -1;
        String iconStatus = "Icon: auto";
        String colorStatus = "Color: auto";
        boolean iconError = false;
        boolean colorError = false;

        if (override != null) {
            if (!override.icon.isBlank()) {
                Item item = SupplyRule.resolveItem(override.icon);
                if (item != null) {
                    icon = new ItemStack(item);
                    sprite = null;
                    iconStatus = "Icon: " + new ItemStack(item).getHoverName().getString();
                } else {
                    iconStatus = "Unknown icon item id";
                    iconError = true;
                }
            }
            if (!override.colorHex.isBlank()) {
                Integer parsed = parseHex(override.colorHex);
                if (parsed != null) {
                    accent = parsed;
                    colorStatus = String.format(Locale.ROOT, "Color: #%06X", parsed);
                } else {
                    colorStatus = "Invalid color (use RRGGBB)";
                    colorError = true;
                }
            }
        }

        String title = selectedType.sampleTitle(override);
        String detail = selectedType.sampleDetail(override);

        int rightX = rightX();
        int rightW = rightWidth();
        int labelW = 46;
        int boxX = rightX + labelW;

        // Live preview using the exact HUD renderer.
        previewHud.renderNotificationPreview(
                graphics, font, cfg,
                rightX, 24, rightW, 54,
                selectedType.sampleSeverity(),
                title, detail, icon, sprite, accent, now
        );

        // Field labels.
        graphics.text(font, "Title", rightX, 87, 0xFFC8D0DC, false);
        graphics.text(font, "Detail", rightX, 108, 0xFFC8D0DC, false);
        graphics.text(font, "Icon item", rightX, 129, 0xFFC8D0DC, false);
        graphics.text(font, "Color", rightX, 150, 0xFFC8D0DC, false);

        // Status line under the buttons.
        String status = iconStatus + "  |  " + colorStatus + "  |  " + (enabled ? "Enabled" : "Disabled");
        int statusColor = (iconError || colorError) ? 0xFFFF7070 : (enabled ? 0xFF8FE3A0 : 0xFFFFB060);
        graphics.text(font, fit(status, rightW), rightX, 188, statusColor, false);

        // Bottom help line (placeholder info for the selected notification).
        String help = "Placeholders: " + selectedType.placeholders();
        graphics.centeredText(font, fit(help, width - 12), width / 2, height - 42, 0xFFAAB2C0);

        // Page indicator.
        graphics.centeredText(font, "Page " + (page + 1) + " / " + pageCount(), leftX + leftW / 2, 170, 0xFFAAB2C0);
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
