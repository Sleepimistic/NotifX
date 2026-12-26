package com.notifx.config;

import com.notifx.alert.SupplyRule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Editor for the watched supplies list. Pure client-side inventory counting for the preview.
 */
public final class SuppliesScreen extends Screen {
    private static final int CONTENT_WIDTH = 360;
    private static final int PAGE_SIZE = 4;
    private static final int ROW_HEIGHT = 22;
    private static final int LIST_TOP = 32;
    private static final int LIST_HEIGHT = PAGE_SIZE * ROW_HEIGHT + 4;

    private static final String[][] QUICK_ADD = {
            {"Gapple", "minecraft:golden_apple=4"},
            {"Pearl", "minecraft:ender_pearl=8"},
            {"Arrows", "minecraft:arrow=16"},
            {"Crystal", "minecraft:end_crystal=8"},
            {"Obsidian", "minecraft:obsidian=16"}
    };

    private final Screen parent;
    private final List<SupplyRule> rules = new ArrayList<>();
    private int page = 0;
    private EditBox inputBox;
    private String statusMessage = "";
    private boolean statusIsError = false;

    public SuppliesScreen(Screen parent) {
        super(Component.literal("Watched Supplies"));
        this.parent = parent;
        this.rules.addAll(SupplyRule.parseList(ModConfig.get().supplies));
    }

    private int x0() {
        return Math.max(8, (width - CONTENT_WIDTH) / 2);
    }

    private int pageCount() {
        return Math.max(1, (rules.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void init() {
        page = Math.max(0, Math.min(page, pageCount() - 1));
        int x0 = x0();

        Button done = Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x0 + CONTENT_WIDTH - 60, 6, 60, 18)
                .build();
        addRenderableWidget(done);

        // Add item row.
        inputBox = new EditBox(font, x0, 151, CONTENT_WIDTH - 92, 18, Component.literal("Item id"));
        inputBox.setMaxLength(256);
        inputBox.setBordered(true);
        inputBox.setHint(Component.literal("Item id, e.g. ender_pearl=8"));
        inputBox.setResponder(text -> {
            if (statusIsError) {
                statusMessage = "";
                statusIsError = false;
            }
        });
        addRenderableWidget(inputBox);

        addRenderableWidget(Button.builder(Component.literal("Add"), b -> addFromInput(inputBox.getValue()))
                .bounds(x0 + CONTENT_WIDTH - 88, 151, 88, 18)
                .build());

        // Paging controls.
        Button prev = Button.builder(Component.literal("< Prev"), b -> {
            if (page > 0) {
                page--;
                rebuildWidgets();
            }
        }).bounds(x0, 127, 44, 16).build();
        prev.active = page > 0;
        addRenderableWidget(prev);

        Button next = Button.builder(Component.literal("Next >"), b -> {
            if (page < pageCount() - 1) {
                page++;
                rebuildWidgets();
            }
        }).bounds(x0 + 48, 127, 44, 16).build();
        next.active = page < pageCount() - 1;
        addRenderableWidget(next);

        // Quick-add buttons.
        int quickWidth = (CONTENT_WIDTH - 4 * 5) / QUICK_ADD.length;
        for (int i = 0; i < QUICK_ADD.length; i++) {
            final String entry = QUICK_ADD[i][1];
            int bx = x0 + i * (quickWidth + 5);
            addRenderableWidget(Button.builder(Component.literal(QUICK_ADD[i][0]), b -> addEntries(entry))
                    .bounds(bx, 197, quickWidth, 18)
                    .build());
        }

        // Per-row threshold and remove buttons.
        int start = page * PAGE_SIZE;
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= rules.size()) {
                break;
            }
            int rowY = LIST_TOP + 2 + row * ROW_HEIGHT;
            final int ruleIndex = index;

            addRenderableWidget(Button.builder(Component.literal("-"), b -> changeThreshold(ruleIndex, -1))
                    .bounds(x0 + 238, rowY + 3, 16, 16).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> changeThreshold(ruleIndex, 1))
                    .bounds(x0 + 286, rowY + 3, 16, 16).build());
            addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
                if (ruleIndex >= 0 && ruleIndex < rules.size()) {
                    rules.remove(ruleIndex);
                    statusMessage = "";
                    statusIsError = false;
                    persistRules();
                    rebuildWidgets();
                }
            }).bounds(x0 + 306, rowY + 3, 50, 16).build());
        }
    }

    private void addFromInput(String text) {
        if (text == null || text.isBlank()) {
            setStatus("Type an item id first, for example ender_pearl=8.", true);
            return;
        }
        addEntries(text);
    }

    private void addEntries(String text) {
        List<SupplyRule> parsed = SupplyRule.parseList(text);
        if (parsed.isEmpty()) {
            setStatus("Unknown item id. Try something like minecraft:ender_pearl=8.", true);
            return;
        }
        int added = 0;
        for (SupplyRule newRule : parsed) {
            boolean exists = false;
            for (int i = 0; i < rules.size(); i++) {
                if (rules.get(i).item() == newRule.item()) {
                    rules.set(i, newRule);
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                rules.add(newRule);
                added++;
            }
        }
        if (inputBox != null) {
            inputBox.setValue("");
        }
        setStatus(added > 0 ? "Added to your watched supplies." : "Updated the minimum for that item.", false);
        persistRules();
        // Jump to the page containing the last rule so a new entry is visible.
        page = Math.max(0, (rules.size() - 1) / PAGE_SIZE);
        rebuildWidgets();
    }

    private void changeThreshold(int index, int delta) {
        if (index < 0 || index >= rules.size()) {
            return;
        }
        SupplyRule rule = rules.get(index);
        int next = Math.max(1, Math.min(SupplyRule.MAX_MIN_COUNT, rule.minCount() + delta));
        if (next == rule.minCount()) {
            return;
        }
        rules.set(index, new SupplyRule(rule.item(), rule.id(), next));
        statusMessage = "";
        statusIsError = false;
        persistRules();
        rebuildWidgets();
    }

    private void persistRules() {
        ModConfig.get().supplies = SupplyRule.formatList(rules);
        ModConfig.save();
    }

    private void setStatus(String message, boolean error) {
        statusMessage = message;
        statusIsError = error;
    }

    @Override
    public void onClose() {
        persistRules();
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x0 = x0();
        boolean inWorld = minecraft != null && minecraft.player != null;

        // List panel.
        graphics.fill(x0 - 2, LIST_TOP, x0 + CONTENT_WIDTH + 2, LIST_TOP + LIST_HEIGHT, 0x9010141C);
        int start = page * PAGE_SIZE;
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = start + row;
            int rowY = LIST_TOP + 2 + row * ROW_HEIGHT;
            boolean hovered = index < rules.size()
                    && mouseX >= x0 && mouseX < x0 + CONTENT_WIDTH
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (hovered) {
                graphics.fill(x0, rowY, x0 + CONTENT_WIDTH, rowY + ROW_HEIGHT, 0x30FFFFFF);
            } else if (row % 2 == 1 && index < rules.size()) {
                graphics.fill(x0, rowY, x0 + CONTENT_WIDTH, rowY + ROW_HEIGHT, 0x14FFFFFF);
            }
        }

        // Draw widgets on top of the panel.
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Title and footer.
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, "Get an alert when these items run low in your inventory.", width / 2, 19, 0xFFAAB2C0);
        graphics.text(font, "Quick add:", x0, 187, 0xFFAAB2C0, false);

        // Rows: icons, names and inventory counts.
        for (int row = 0; row < PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= rules.size()) {
                break;
            }
            SupplyRule rule = rules.get(index);
            int rowY = LIST_TOP + 2 + row * ROW_HEIGHT;
            graphics.item(rule.icon(), x0 + 4, rowY + 3);

            String name = fit(rule.displayName(), 168);
            graphics.text(font, name, x0 + 24, rowY + 2, 0xFFFFFFFF, true);

            String sub;
            if (inWorld) {
                int count = countItem(minecraft.player, rule.item());
                sub = "In inventory: " + count + "  |  alert at " + rule.minCount() + " or fewer";
            } else {
                sub = "Alert at " + rule.minCount() + " or fewer";
            }
            graphics.text(font, fit(sub, 204), x0 + 24, rowY + 11, 0xFF9AA4B2, false);

            String threshold = Integer.toString(rule.minCount());
            graphics.centeredText(font, threshold, x0 + 270, rowY + 7, 0xFFFFD166);
        }

        if (rules.isEmpty()) {
            graphics.centeredText(font, "No watched supplies yet.", width / 2, LIST_TOP + 30, 0xFFAAB2C0);
            graphics.centeredText(font, "Add an item below or use a quick-add button.", width / 2, LIST_TOP + 44, 0xFF7E8896);
        }

        // Page indicator and total count.
        if (!rules.isEmpty()) {
            graphics.text(font, "Page " + (page + 1) + " / " + pageCount(), x0 + 98, 131, 0xFFAAB2C0, false);
            String total = rules.size() == 1 ? "1 watched item" : rules.size() + " watched items";
            graphics.text(font, total, x0 + CONTENT_WIDTH - font.width(total), 131, 0xFFAAB2C0, false);
        }

        if (!statusMessage.isEmpty()) {
            int color = statusIsError ? 0xFFFF7070 : 0xFF7CE38B;
            graphics.text(font, fit(statusMessage, CONTENT_WIDTH), x0, 174, color, false);
        }
    }

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int available = maxWidth - font.width(ellipsis);
        if (available <= 0) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, available).stripTrailing() + ellipsis;
    }

    private static int countItem(Player player, Item item) {
        int count = 0;
        NonNullList<ItemStack> items = player.getInventory().getNonEquipmentItems();
        for (ItemStack stack : items) {
            if (stack.getItem() == item) {
                count += stack.getCount();
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() == item) {
            count += offhand.getCount();
        }
        return count;
    }
}
