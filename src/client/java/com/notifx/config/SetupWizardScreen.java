package com.notifx.config;

import com.notifx.hud.AlertHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Friendly first-run setup wizard. Shown instead of the normal settings screen until the mod
 * has been configured once. It introduces the mod in a few short steps: a playstyle preset,
 * which notification groups to enable, island style and sound, then done.
 */
public final class SetupWizardScreen extends Screen {
    private static final int STEP_COUNT = 5;

    private enum Preset {
        ALL_ROUND(
                "All-round PvP (Recommended)",
                "Armor, potions, health, totems, shield, arrows, inventory and pearl/gapple supplies."
        ),
        CRYSTAL(
                "Crystal / Anchor PvP",
                "Adds crystals, obsidian, anchors, glowstone, pearls and gapples to watched supplies."
        ),
        SWORD_POT(
                "Sword / Pot PvP",
                "Potions, totems, pearls, gapples and splash potions; bow/arrow alerts off."
        ),
        ESSENTIALS(
                "Essentials only",
                "Just armor/gear durability, potion timers, low health, totems and shield."
        ),
        CUSTOM(
                "Custom... (pick notifications)",
                "Your own combination: perfectly fine-tune which notification groups are on."
        );

        final String label;
        final String description;

        Preset(String label, String description) {
            this.label = label;
            this.description = description;
        }
    }

    private final Screen returnParent;
    private int step = 0;
    private Preset chosenPreset = null;
    private int notifyPage = 0;

    public SetupWizardScreen(Screen returnParent) {
        super(Component.literal("NotifX Setup"));
        this.returnParent = returnParent;
    }

    @Override
    protected void init() {
        switch (step) {
            case 0 -> initWelcome();
            case 1 -> initPresetStep();
            case 2 -> initNotificationStep();
            case 3 -> initStyleSoundStep();
            default -> initFinishStep();
        }
    }

    private void initWelcome() {
        int total = 96 + 8 + 128;
        int x = (width - total) / 2;
        int y = height - 30;
        addRenderableWidget(Button.builder(Component.literal("Skip for now"), button -> closeWithoutCompleting())
                .bounds(x, y, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Get started"), button -> {
            step = 1;
            rebuildWidgets();
        }).bounds(x + 104, y, 128, 20).build());
    }

    private void initPresetStep() {
        ModConfig cfg = ModConfig.get();
        int buttonWidth = Math.min(350, width - 32);
        int x = (width - buttonWidth) / 2;
        int y = 58;
        for (Preset preset : Preset.values()) {
            boolean selected = preset == chosenPreset;
            String label = (selected ? "> " : "  ") + preset.label;
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                if (preset == Preset.CUSTOM) {
                    minecraft.gui.setScreen(new CustomPresetScreen(this));
                    return;
                }
                chosenPreset = preset;
                applyPreset(cfg, preset);
                rebuildWidgets();
            }).bounds(x, y, buttonWidth, 20).build());
            y += 23;
        }
        addBackNext(false);
    }

    private void initNotificationStep() {
        ModConfig cfg = ModConfig.get();
        WizardNotificationGroup[] groups = WizardNotificationGroup.values();
        int pageCount = WizardNotificationGroup.pageCount();
        notifyPage = Math.max(0, Math.min(notifyPage, pageCount - 1));
        int start = notifyPage * WizardNotificationGroup.PAGE_SIZE;

        int x0 = 14;
        int toggleWidth = 56;
        int toggleX = width - x0 - toggleWidth;
        for (int row = 0; row < WizardNotificationGroup.PAGE_SIZE; row++) {
            int index = start + row;
            if (index >= groups.length) {
                break;
            }
            WizardNotificationGroup group = groups[index];
            int rowY = 58 + row * 26;
            boolean on = group.isEnabled(cfg);
            addRenderableWidget(Button.builder(Component.literal(on ? "On" : "Off"), button -> {
                group.toggle(cfg);
                rebuildWidgets();
            }).bounds(toggleX, rowY + 2, toggleWidth, 18).build());
        }

        // Pager: <  Page 1 / 2  >
        int cx = width / 2;
        Button prev = Button.builder(Component.literal("<"), button -> {
            if (notifyPage > 0) {
                notifyPage--;
                rebuildWidgets();
            }
        }).bounds(cx - 58, 189, 24, 16).build();
        prev.active = notifyPage > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), button -> {
            if (notifyPage < pageCount - 1) {
                notifyPage++;
                rebuildWidgets();
            }
        }).bounds(cx + 34, 189, 24, 16).build();
        next.active = notifyPage < pageCount - 1;
        addRenderableWidget(next);

        addBackNext(false);
    }

    /** Called by the custom preset picker when the user confirms their selection. */
    void onCustomPresetDone() {
        chosenPreset = Preset.CUSTOM;
        step = 3;
        rebuildWidgets();
    }

    /** Called by the custom preset picker when the user backs out. */
    void onCustomPresetCancelled() {
        rebuildWidgets();
    }

    private void initStyleSoundStep() {
        ModConfig cfg = ModConfig.get();
        int gap = 8;

        int styleWidth = Math.min(170, (width - 28 - gap) / 2);
        int styleTotal = styleWidth * 2 + gap;
        int styleX = (width - styleTotal) / 2;
        int styleY = 108;
        String capsuleLabel = (cfg.islandStyle == IslandStyle.CAPSULE ? "> " : "  ") + "Capsule";
        String panelLabel = (cfg.islandStyle == IslandStyle.TOP_PANEL ? "> " : "  ") + "Top panel";
        addRenderableWidget(Button.builder(Component.literal(capsuleLabel), button -> {
            cfg.islandStyle = IslandStyle.CAPSULE;
            rebuildWidgets();
        }).bounds(styleX, styleY, styleWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal(panelLabel), button -> {
            cfg.islandStyle = IslandStyle.TOP_PANEL;
            rebuildWidgets();
        }).bounds(styleX + styleWidth + gap, styleY, styleWidth, 20).build());

        int soundWidth = 132;
        int testWidth = 108;
        int soundTotal = soundWidth + gap + testWidth;
        int soundX = (width - soundTotal) / 2;
        int soundY = 146;
        addRenderableWidget(Button.builder(Component.literal("Sounds: " + (cfg.soundEnabled ? "On" : "Off")), button -> {
            cfg.soundEnabled = !cfg.soundEnabled;
            rebuildWidgets();
        }).bounds(soundX, soundY, soundWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Play test sound"), button -> {
            if (!cfg.soundEnabled) {
                cfg.soundEnabled = true;
                rebuildWidgets();
            }
            com.notifx.sound.SoundPlayer.playPreset(cfg, AlertSound.BELL);
        }).bounds(soundX + soundWidth + gap, soundY, testWidth, 20).build());

        int volWidth = 74;
        int volTotal = volWidth * 2 + gap;
        int volX = (width - volTotal) / 2;
        int volY = 170;
        addRenderableWidget(Button.builder(Component.literal("Volume -"), button -> {
            cfg.soundVolume = Math.max(0, cfg.soundVolume - 10);
            rebuildWidgets();
        }).bounds(volX, volY, volWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Volume +"), button -> {
            cfg.soundVolume = Math.min(100, cfg.soundVolume + 10);
            rebuildWidgets();
        }).bounds(volX + volWidth + gap, volY, volWidth, 20).build());

        addBackNext(false);
    }

    private void initFinishStep() {
        int gap = 8;
        int avail = width - 24;
        int bw = (avail - gap * 2) / 3;
        int total = bw * 3 + gap * 2;
        int x = (width - total) / 2;
        int y = height - 30;
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> {
            step = 3;
            rebuildWidgets();
        }).bounds(x, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Start using"), button -> finishSetup(false))
                .bounds(x + bw + gap, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Open settings"), button -> finishSetup(true))
                .bounds(x + (bw + gap) * 2, y, bw, 20).build());
    }

    private void addBackNext(boolean finish) {
        int gap = 8;
        int backWidth = 84;
        int nextWidth = 108;
        int total = backWidth + gap + nextWidth;
        int x = (width - total) / 2;
        int y = height - 30;
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> {
            if (step > 0) {
                step--;
                rebuildWidgets();
            }
        }).bounds(x, y, backWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal(finish ? "Finish" : "Next"), button -> {
            if (step < STEP_COUNT - 1) {
                step++;
                rebuildWidgets();
            }
        }).bounds(x + backWidth + gap, y, nextWidth, 20).build());
    }

    private void finishSetup(boolean openSettings) {
        ModConfig cfg = ModConfig.get();
        cfg.setupCompleted = true;
        cfg.enabled = true;
        ModConfig.save();
        if (minecraft == null) {
            return;
        }
        if (openSettings) {
            minecraft.gui.setScreen(ConfigScreen.create(returnParent));
        } else {
            minecraft.gui.setScreen(returnParent);
        }
    }

    private void closeWithoutCompleting() {
        if (minecraft != null) {
            minecraft.gui.setScreen(returnParent);
        }
    }

    private static void applyPreset(ModConfig cfg, Preset preset) {
        cfg.enabled = true;
        cfg.armorDurabilityEnabled = true;
        cfg.armorDurabilityThreshold = 15;
        cfg.heldDurabilityEnabled = true;
        cfg.heldDurabilityThreshold = 10;
        cfg.potionEnabled = true;
        cfg.potionWarnSeconds = 10;
        cfg.potionBeneficial = true;
        cfg.potionHarmful = false;
        cfg.healthEnabled = true;
        cfg.lowHealthHearts = 4.0;
        cfg.totemEnabled = true;
        cfg.totemWarnHearts = 7.0;
        cfg.totemWarnCount = 1;
        cfg.shieldEnabled = true;

        switch (preset) {
            case ALL_ROUND -> {
                cfg.missingArmorEnabled = true;
                cfg.hungerEnabled = true;
                cfg.arrowsEnabled = true;
                cfg.arrowThreshold = 16;
                cfg.suppliesEnabled = true;
                cfg.supplies = "minecraft:ender_pearl=8, minecraft:golden_apple=4";
                cfg.inventoryEnabled = true;
                cfg.inventoryFreeSlots = 2;
            }
            case CRYSTAL -> {
                cfg.missingArmorEnabled = true;
                cfg.hungerEnabled = true;
                cfg.arrowsEnabled = false;
                cfg.suppliesEnabled = true;
                cfg.supplies = "minecraft:ender_pearl=8, minecraft:golden_apple=4, minecraft:end_crystal=8, "
                        + "minecraft:obsidian=16, minecraft:respawn_anchor=4, minecraft:glowstone=16";
                cfg.inventoryEnabled = true;
                cfg.inventoryFreeSlots = 2;
            }
            case SWORD_POT -> {
                cfg.missingArmorEnabled = true;
                cfg.hungerEnabled = true;
                cfg.arrowsEnabled = false;
                cfg.suppliesEnabled = true;
                cfg.supplies = "minecraft:ender_pearl=8, minecraft:golden_apple=4, minecraft:splash_potion=4";
                cfg.inventoryEnabled = true;
                cfg.inventoryFreeSlots = 2;
            }
            case ESSENTIALS -> {
                cfg.missingArmorEnabled = false;
                cfg.hungerEnabled = false;
                cfg.arrowsEnabled = false;
                cfg.suppliesEnabled = false;
                cfg.supplies = "";
                cfg.inventoryEnabled = false;
                cfg.inventoryFreeSlots = 2;
            }
            case CUSTOM -> {
                // Custom uses the current toggles and is configured in the CustomPresetScreen.
            }
        }
    }

    @Override
    public void onClose() {
        // Esc leaves onboarding incomplete; the wizard opens again next time settings are used.
        closeWithoutCompleting();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        ModConfig cfg = ModConfig.get();
        int cx = width / 2;

        String progress = "Setup  •  Step " + (step + 1) + " of " + STEP_COUNT;
        graphics.centeredText(font, progress, cx, 8, 0xFF8A94A3);

        switch (step) {
            case 0 -> {
                graphics.centeredText(font, "Welcome to NotifX", cx, 24, 0xFFFFFFFF);
                graphics.centeredText(font, "Your client-side fight companion. It watches the things you forget mid-fight", cx, 40, 0xFFC8D0DC);
                graphics.centeredText(font, "and shows a Dynamic Island alert at the top of your screen.", cx, 51, 0xFFC8D0DC);
                String[] bullets = {
                        "• Armor, elytra and held gear durability warnings",
                        "• Potion timers with the real in-game effect icons",
                        "• Totem, shield, health, hunger, arrow and supply alerts",
                        "• Fully customizable island layout, sounds, text and icons",
                        "• 100% client-side: no packets, no server mod required"
                };
                int bx = cx - 132;
                int by = 78;
                for (String line : bullets) {
                    graphics.text(font, fit(line, width - 24), bx, by, 0xFFE1E6EE, false);
                    by += 16;
                }
                graphics.centeredText(font, "This short setup takes about 30 seconds.", cx, height - 46, 0xFF9AA5B4);
            }
            case 1 -> {
                graphics.centeredText(font, "Choose your playstyle", cx, 24, 0xFFFFFFFF);
                graphics.centeredText(font, "Pick a starting preset. Everything can be fine-tuned later.", cx, 40, 0xFFC8D0DC);
                String description = chosenPreset == null
                        ? "Select the preset that sounds most like you, then press Next."
                        : chosenPreset == Preset.CUSTOM
                        ? "Custom: your own hand-picked combination of notification groups."
                        : chosenPreset.description;
                graphics.centeredText(font, fit(description, width - 20), cx, 184, chosenPreset == null ? 0xFF9AA5B4 : 0xFFFFD166);
            }
            case 2 -> {
                graphics.centeredText(font, "Which notifications do you want?", cx, 24, 0xFFFFFFFF);
                graphics.centeredText(font, fit("Each switch turns that alert group on/off. The line under each name says when it triggers.", width - 16), cx, 40, 0xFFC8D0DC);

                ModConfig cfgNow = ModConfig.get();
                WizardNotificationGroup[] groups = WizardNotificationGroup.values();
                int pageCount = WizardNotificationGroup.pageCount();
                notifyPage = Math.max(0, Math.min(notifyPage, pageCount - 1));
                int start = notifyPage * WizardNotificationGroup.PAGE_SIZE;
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
                    int rowY = 58 + row * 26;
                    boolean on = group.isEnabled(cfgNow);
                    graphics.fill(x0 - 7, rowY, x0 - 4, rowY + 21, on ? 0xFF4FC3F7 : 0xFF5A6270);
                    graphics.text(font, fit(group.label(), maxDescWidth), x0, rowY, on ? 0xFFFFFFFF : 0xFFB0B8C4, true);
                    graphics.text(font, fit(group.triggerDescription(), maxDescWidth), x0, rowY + 10, on ? 0xFFB8C7D9 : 0xFF7E8896, false);
                }
                graphics.centeredText(font, "Page " + (notifyPage + 1) + " / " + pageCount, cx, 193, 0xFFC8D0DC);
            }
            case 3 -> {
                graphics.centeredText(font, "Style & sound", cx, 24, 0xFFFFFFFF);
                graphics.centeredText(font, fit("Pick a look and sound. Fine-tune colors, layout and text later.", width - 16), cx, 38, 0xFFC8D0DC);
                graphics.centeredText(font, "Island style (live preview)", cx, 54, 0xFFC8D0DC);

                int gap = 8;
                int styleWidth = Math.min(170, (width - 28 - gap) / 2);
                int styleTotal = styleWidth * 2 + gap;
                int styleX = (width - styleTotal) / 2;
                long now = System.currentTimeMillis();
                AlertHud.renderIslandStylePreview(graphics, font, cfg, IslandStyle.CAPSULE, styleX, 64, styleWidth, 40, now);
                AlertHud.renderIslandStylePreview(graphics, font, cfg, IslandStyle.TOP_PANEL, styleX + styleWidth + gap, 64, styleWidth, 40, now);

                graphics.centeredText(font, "Alert sound", cx, 136, 0xFFC8D0DC);
                graphics.centeredText(font, "Volume: " + cfg.soundVolume + "%", cx, 193, 0xFFC8D0DC);
            }
            default -> {
                graphics.centeredText(font, "You're all set!", cx, 26, 0xFFFFFFFF);
                graphics.centeredText(font, "NotifX is now active and will alert you at the top of the screen.", cx, 48, 0xFFC8D0DC);
                graphics.centeredText(font, "Press Right Shift in-game to open settings, or K to pause / resume alerts.", cx, 64, 0xFFC8D0DC);
                graphics.centeredText(font, "Re-run this setup anytime with 'Run setup wizard again' in the Alerts tab.", cx, 80, 0xFF9AA5B4);
                graphics.centeredText(font, "Want it in your own style? Open the Layout Editor or Notifications tab.", cx, 100, 0xFF9AA5B4);
                String summary = "Enabled: " + enabledSummary(cfg);
                graphics.centeredText(font, fit(summary, width - 16), cx, 126, 0xFFFFD166);
            }
        }

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private static String enabledSummary(ModConfig cfg) {
        StringBuilder sb = new StringBuilder();
        appendEnabled(sb, "armor", cfg.armorDurabilityEnabled || cfg.heldDurabilityEnabled);
        appendEnabled(sb, "potions", cfg.potionEnabled);
        appendEnabled(sb, "health", cfg.healthEnabled);
        appendEnabled(sb, "hunger", cfg.hungerEnabled);
        appendEnabled(sb, "totems", cfg.totemEnabled);
        appendEnabled(sb, "shield", cfg.shieldEnabled);
        appendEnabled(sb, "arrows", cfg.arrowsEnabled);
        appendEnabled(sb, "supplies", cfg.suppliesEnabled);
        appendEnabled(sb, "inventory", cfg.inventoryEnabled);
        return sb.length() == 0 ? "none yet" : sb.toString();
    }

    private static void appendEnabled(StringBuilder sb, String name, boolean enabled) {
        if (!enabled) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(", ");
        }
        sb.append(name);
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
