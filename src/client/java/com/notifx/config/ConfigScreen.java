package com.notifx.config;

import com.notifx.alert.AlertManager;
import com.notifx.hud.AlertHud;
import com.notifx.sound.SoundPlayer;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumDropdownControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.api.utils.OptionUtils;
import dev.isxander.yacl3.gui.YACLScreen;
import java.awt.Color;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Builds the YACL settings screen shown from Mod Menu or the in-game config keybind.
 */
public final class ConfigScreen {
    private ConfigScreen() {
    }

    private static Component tr(String key) {
        return Component.translatable("notifx.config." + key);
    }

    private static Component groupName(String key) {
        return Component.translatable("notifx.config.group." + key);
    }

    private static OptionDescription desc(String key) {
        return OptionDescription.of(Component.translatable("notifx.config." + key + ".desc"));
    }

    private static Option<Boolean> bool(String key, boolean def, Supplier<Boolean> getter, Consumer<Boolean> setter) {
        return Option.<Boolean>createBuilder()
                .name(tr(key))
                .description(desc(key))
                .binding(def, getter, setter)
                .controller(TickBoxControllerBuilder::create)
                .build();
    }

    private static Option<Integer> intSlider(
            String key,
            int def,
            int min,
            int max,
            int step,
            IntSupplier getter,
            IntConsumer setter,
            IntFunction<Component> formatter
    ) {
        return Option.<Integer>createBuilder()
                .name(tr(key))
                .description(desc(key))
                .binding(def, getter::getAsInt, setter::accept)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(min, max)
                        .step(step)
                        .formatValue(value -> formatter.apply(value)))
                .build();
    }

    private static Option<Double> doubleSlider(
            String key,
            double def,
            double min,
            double max,
            double step,
            DoubleSupplier getter,
            DoubleConsumer setter,
            DoubleFunction<Component> formatter
    ) {
        return Option.<Double>createBuilder()
                .name(tr(key))
                .description(desc(key))
                .binding(def, getter::getAsDouble, setter::accept)
                .controller(opt -> DoubleSliderControllerBuilder.create(opt)
                        .range(min, max)
                        .step(step)
                        .formatValue(value -> formatter.apply(value)))
                .build();
    }

    private static <E extends Enum<E>> Option<E> enumDropdown(
            String key,
            E def,
            Supplier<E> getter,
            Consumer<E> setter,
            Function<E, Component> label
    ) {
        return Option.<E>createBuilder()
                .name(tr(key))
                .description(desc(key))
                .binding(def, getter, setter)
                .controller(opt -> EnumDropdownControllerBuilder.create(opt)
                        .formatValue(value -> label.apply(value)))
                .build();
    }

    private static Option<Color> color(
            String key,
            int defRgb,
            IntSupplier getterRgb,
            IntConsumer setterRgb
    ) {
        return Option.<Color>createBuilder()
                .name(tr(key))
                .description(desc(key))
                .binding(
                        new Color(defRgb & 0xFFFFFF),
                        () -> new Color(getterRgb.getAsInt() & 0xFFFFFF),
                        value -> setterRgb.accept(value.getRGB() & 0xFFFFFF)
                )
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(false))
                .build();
    }

    private static OptionGroup group(String key, Option<?>... options) {
        OptionGroup.Builder builder = OptionGroup.createBuilder()
                .name(groupName(key))
                .description(OptionDescription.of(Component.translatable("notifx.config.group." + key + ".desc")))
                .collapsed(false);
        for (Option<?> option : options) {
            builder.option(option);
        }
        return builder.build();
    }

    private static Component anchorLabel(HudAnchor anchor) {
        return Component.translatable("notifx.anchor." + anchor.name().toLowerCase(Locale.ROOT));
    }

    private static Component soundLabel(AlertSound sound) {
        return Component.translatable("notifx.sound." + sound.name().toLowerCase(Locale.ROOT));
    }

    private static Component styleLabel(IslandStyle style) {
        return Component.translatable("notifx.islandStyle." + style.name().toLowerCase(Locale.ROOT));
    }

    private static Component alignmentLabel(ContentAlignment alignment) {
        return Component.translatable("notifx.alignment." + alignment.name().toLowerCase(Locale.ROOT));
    }

    /**
     * A multi-choice setting rendered as a button that shows the current choice. Clicking it
     * applies pending edits, saves, and opens a dedicated picker screen with a button per choice.
     */
    private static <T> ButtonOption choiceButton(
            String key,
            Screen returnParent,
            Supplier<T> getter,
            List<T> choices,
            Function<T, Component> labeler,
            Consumer<T> setter
    ) {
        return choiceButton(key, returnParent, getter, choices, labeler, setter, null);
    }

    private static <T> ButtonOption choiceButton(
            String key,
            Screen returnParent,
            Supplier<T> getter,
            List<T> choices,
            Function<T, Component> labeler,
            Consumer<T> setter,
            ChoiceScreen.PreviewRenderer<T> previewRenderer
    ) {
        T current = getter.get();
        Component currentLabel = current == null ? Component.literal("...") : labeler.apply(current);
        return ButtonOption.createBuilder()
                .name(tr(key))
                .description(desc(key))
                .text(currentLabel)
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(new ChoiceScreen<>(
                            returnParent,
                            tr(key),
                            choices,
                            getter.get(),
                            labeler,
                            value -> {
                                setter.accept(value);
                                ModConfig.save();
                            },
                            previewRenderer
                    ));
                })
                .build();
    }

    private static Component seconds(int value) {
        return Component.literal(value + (value == 1 ? " second" : " seconds"));
    }

    private static Component plural(int value, String singular, String plural) {
        return Component.literal(value + " " + (value == 1 ? singular : plural));
    }

    /** Apply any pending edits and save, so buttons that preview or open another screen use them. */
    private static void applyPendingAndSave(YACLScreen screen) {
        OptionUtils.forEachOptions(screen.config, option -> {
            if (option.changed()) {
                option.applyValue();
            }
        });
        screen.config.saveFunction().run();
    }

    /**
     * Opens settings. On first use (before setup has been completed) the friendly setup wizard
     * is shown instead; the normal config screen opens once onboarding is finished.
     */
    public static Screen create(Screen parent) {
        if (!ModConfig.get().setupCompleted) {
            return new SetupWizardScreen(parent);
        }
        return buildConfigScreen(parent);
    }

    private static Screen buildConfigScreen(Screen parent) {
        ModConfig c = ModConfig.get();
        ModConfig d = new ModConfig();

        // -----------------------------------------------------------------------------------------
        // General
        // -----------------------------------------------------------------------------------------
        Option<Boolean> enabled = bool("enabled", d.enabled, () -> c.enabled, v -> c.enabled = v);
        Option<Integer> duration = intSlider(
                "alertDurationSeconds", d.alertDurationSeconds, 1, 15, 1,
                () -> c.alertDurationSeconds, v -> c.alertDurationSeconds = v, ConfigScreen::seconds
        );
        Option<Integer> maxVisible = intSlider(
                "maxVisibleAlerts", d.maxVisibleAlerts, 1, 6, 1,
                () -> c.maxVisibleAlerts, v -> c.maxVisibleAlerts = v,
                v -> plural(v, "banner", "banners")
        );
        ButtonOption previewButton = ButtonOption.createBuilder()
                .name(tr("previewAlerts"))
                .description(desc("previewAlerts"))
                .text(tr("previewAlerts.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(null);
                    AlertManager.showPreview(ModConfig.get());
                })
                .build();

        // -----------------------------------------------------------------------------------------
        // Appearance
        // -----------------------------------------------------------------------------------------
        ButtonOption anchor = choiceButton(
                "anchor", parent, () -> c.anchor, List.of(HudAnchor.values()), ConfigScreen::anchorLabel, v -> c.anchor = v
        );
        Option<Integer> offsetX = intSlider(
                "offsetX", d.offsetX, -1000, 1000, 1,
                () -> c.offsetX, v -> c.offsetX = v, v -> Component.literal(v + " px")
        );
        Option<Integer> offsetY = intSlider(
                "offsetY", d.offsetY, -200, 1000, 1,
                () -> c.offsetY, v -> c.offsetY = v, v -> Component.literal(v + " px")
        );
        Option<Double> scale = doubleSlider(
                "scale", d.scale, 0.5, 2.0, 0.05,
                () -> c.scale, v -> c.scale = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.2fx", v))
        );
        Option<Integer> bannerWidth = intSlider(
                "bannerWidth", d.bannerWidth, AlertHud.MIN_WIDTH, AlertHud.MAX_BANNER_WIDTH, 1,
                () -> c.bannerWidth, v -> c.bannerWidth = v,
                v -> Component.literal(v + " px")
        );
        Option<Double> heightScale = doubleSlider(
                "heightScale", d.heightScale, 0.6, 2.0, 0.05,
                () -> c.heightScale, v -> c.heightScale = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.2fx", v))
        );
        Option<Double> textScale = doubleSlider(
                "textScale", d.textScale, 0.5, 1.25, 0.05,
                () -> c.textScale, v -> c.textScale = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.2fx", v))
        );
        Option<Boolean> dynamicTextScale = bool(
                "dynamicTextScale", d.dynamicTextScale, () -> c.dynamicTextScale, v -> c.dynamicTextScale = v
        );
        ButtonOption contentAlignment = choiceButton(
                "contentAlignment", parent, () -> c.contentAlignment,
                List.of(ContentAlignment.values()), ConfigScreen::alignmentLabel, v -> c.contentAlignment = v
        );

        ButtonOption layoutEditorButton = ButtonOption.createBuilder()
                .name(tr("layoutEditor"))
                .description(desc("layoutEditor"))
                .text(tr("layoutEditor.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(new LayoutEditorScreen(parent));
                })
                .build();

        ButtonOption setupWizardButton = ButtonOption.createBuilder()
                .name(tr("setupWizard"))
                .description(desc("setupWizard"))
                .text(tr("setupWizard.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(new SetupWizardScreen(parent));
                })
                .build();

        ButtonOption notificationsTuningButton = ButtonOption.createBuilder()
                .name(tr("notificationsTuning"))
                .description(desc("notificationsTuning"))
                .text(tr("notificationsTuning.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(new NotificationTuningScreen(parent));
                })
                .build();

        ButtonOption islandStyle = choiceButton(
                "islandStyle", parent, () -> c.islandStyle,
                List.of(IslandStyle.values()), ConfigScreen::styleLabel, v -> c.islandStyle = v,
                (graphics, font, style, x, y, w, h, selected, now) -> AlertHud.renderIslandStylePreview(
                        graphics, font, ModConfig.get(), style, x, y, w, h, now
                )
        );
        Option<Integer> topPanelTopSpace = intSlider(
                "topPanelTopSpace", d.topPanelTopSpace, 0, 48, 1,
                () -> c.topPanelTopSpace, v -> c.topPanelTopSpace = v,
                v -> v == 0 ? Component.literal("No extra space") : Component.literal(v + " px")
        );

        Option<Boolean> showIcon = bool("showIcon", d.showIcon, () -> c.showIcon, v -> c.showIcon = v);
        Option<Boolean> showProgressBar = bool(
                "showProgressBar", d.showProgressBar, () -> c.showProgressBar, v -> c.showProgressBar = v
        );
        Option<Boolean> showBorder = bool("showBorder", d.showBorder, () -> c.showBorder, v -> c.showBorder = v);
        Option<Boolean> enableAnimations = bool(
                "enableAnimations", d.enableAnimations, () -> c.enableAnimations, v -> c.enableAnimations = v
        );
        Option<Boolean> flashCritical = bool(
                "flashCritical", d.flashCritical, () -> c.flashCritical, v -> c.flashCritical = v
        );

        Option<Integer> backgroundOpacity = intSlider(
                "backgroundOpacity", d.backgroundOpacity, 0, 100, 1,
                () -> c.backgroundOpacity, v -> c.backgroundOpacity = v, v -> Component.literal(v + "%")
        );
        Option<Color> backgroundColor = color(
                "backgroundColor", d.backgroundColor, () -> c.backgroundColor, v -> c.backgroundColor = v
        );
        Option<Color> warningColor = color(
                "warningColor", d.warningColor, () -> c.warningColor, v -> c.warningColor = v
        );
        Option<Color> criticalColor = color(
                "criticalColor", d.criticalColor, () -> c.criticalColor, v -> c.criticalColor = v
        );
        Option<Color> infoColor = color(
                "infoColor", d.infoColor, () -> c.infoColor, v -> c.infoColor = v
        );

        // -----------------------------------------------------------------------------------------
        // Sound
        // -----------------------------------------------------------------------------------------
        Option<Boolean> soundEnabled = bool(
                "soundEnabled", d.soundEnabled, () -> c.soundEnabled, v -> c.soundEnabled = v
        );
        Option<Integer> soundVolume = intSlider(
                "soundVolume", d.soundVolume, 0, 100, 1,
                () -> c.soundVolume, v -> c.soundVolume = v, v -> Component.literal(v + "%")
        );
        Option<Double> soundPitch = doubleSlider(
                "soundPitch", d.soundPitch, 0.5, 2.0, 0.05,
                () -> c.soundPitch, v -> c.soundPitch = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.2fx", v))
        );
        ButtonOption warningSound = choiceButton(
                "warningSound", parent, () -> c.warningSound,
                List.of(AlertSound.values()), ConfigScreen::soundLabel, v -> c.warningSound = v
        );
        ButtonOption criticalSound = choiceButton(
                "criticalSound", parent, () -> c.criticalSound,
                List.of(AlertSound.values()), ConfigScreen::soundLabel, v -> c.criticalSound = v
        );
        ButtonOption infoSound = choiceButton(
                "infoSound", parent, () -> c.infoSound,
                List.of(AlertSound.values()), ConfigScreen::soundLabel, v -> c.infoSound = v
        );

        ButtonOption testSoundButton = ButtonOption.createBuilder()
                .name(tr("testSound"))
                .description(desc("testSound"))
                .text(tr("testSound.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    SoundPlayer.playPreset(ModConfig.get(), ModConfig.get().criticalSound);
                })
                .build();

        // -----------------------------------------------------------------------------------------
        // Trigger: armor & gear
        // -----------------------------------------------------------------------------------------
        Option<Boolean> armorEnabled = bool(
                "armorDurabilityEnabled", d.armorDurabilityEnabled,
                () -> c.armorDurabilityEnabled, v -> c.armorDurabilityEnabled = v
        );
        Option<Integer> armorThreshold = intSlider(
                "armorDurabilityThreshold", d.armorDurabilityThreshold, 1, 50, 1,
                () -> c.armorDurabilityThreshold, v -> c.armorDurabilityThreshold = v, v -> Component.literal(v + "%")
        );
        Option<Boolean> heldEnabled = bool(
                "heldDurabilityEnabled", d.heldDurabilityEnabled,
                () -> c.heldDurabilityEnabled, v -> c.heldDurabilityEnabled = v
        );
        Option<Integer> heldThreshold = intSlider(
                "heldDurabilityThreshold", d.heldDurabilityThreshold, 1, 50, 1,
                () -> c.heldDurabilityThreshold, v -> c.heldDurabilityThreshold = v, v -> Component.literal(v + "%")
        );
        Option<Boolean> missingArmorEnabled = bool(
                "missingArmorEnabled", d.missingArmorEnabled,
                () -> c.missingArmorEnabled, v -> c.missingArmorEnabled = v
        );

        // -----------------------------------------------------------------------------------------
        // Trigger: potion effects
        // -----------------------------------------------------------------------------------------
        Option<Boolean> potionEnabled = bool(
                "potionEnabled", d.potionEnabled, () -> c.potionEnabled, v -> c.potionEnabled = v
        );
        Option<Integer> potionWarnSeconds = intSlider(
                "potionWarnSeconds", d.potionWarnSeconds, 1, 60, 1,
                () -> c.potionWarnSeconds, v -> c.potionWarnSeconds = v, ConfigScreen::seconds
        );
        Option<Boolean> potionBeneficial = bool(
                "potionBeneficial", d.potionBeneficial, () -> c.potionBeneficial, v -> c.potionBeneficial = v
        );
        Option<Boolean> potionHarmful = bool(
                "potionHarmful", d.potionHarmful, () -> c.potionHarmful, v -> c.potionHarmful = v
        );
        Option<Boolean> potionAmbient = bool(
                "potionAmbient", d.potionAmbient, () -> c.potionAmbient, v -> c.potionAmbient = v
        );

        // -----------------------------------------------------------------------------------------
        // Trigger: health & hunger
        // -----------------------------------------------------------------------------------------
        Option<Boolean> healthEnabled = bool(
                "healthEnabled", d.healthEnabled, () -> c.healthEnabled, v -> c.healthEnabled = v
        );
        Option<Double> lowHealthHearts = doubleSlider(
                "lowHealthHearts", d.lowHealthHearts, 0.5, 10.0, 0.5,
                () -> c.lowHealthHearts, v -> c.lowHealthHearts = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.1f", v) + (v == 1.0 ? " heart" : " hearts"))
        );
        Option<Boolean> hungerEnabled = bool(
                "hungerEnabled", d.hungerEnabled, () -> c.hungerEnabled, v -> c.hungerEnabled = v
        );
        Option<Integer> hungerThreshold = intSlider(
                "hungerThreshold", d.hungerThreshold, 0, 19, 1,
                () -> c.hungerThreshold, v -> c.hungerThreshold = v,
                v -> Component.literal(v + " / 20")
        );

        // -----------------------------------------------------------------------------------------
        // Trigger: totems & shield
        // -----------------------------------------------------------------------------------------
        Option<Boolean> totemEnabled = bool(
                "totemEnabled", d.totemEnabled, () -> c.totemEnabled, v -> c.totemEnabled = v
        );
        Option<Double> totemWarnHearts = doubleSlider(
                "totemWarnHearts", d.totemWarnHearts, 1.0, 10.0, 0.5,
                () -> c.totemWarnHearts, v -> c.totemWarnHearts = v,
                v -> Component.literal(String.format(Locale.ROOT, "%.1f", v) + (v == 1.0 ? " heart" : " hearts"))
        );
        Option<Integer> totemWarnCount = intSlider(
                "totemWarnCount", d.totemWarnCount, 0, 10, 1,
                () -> c.totemWarnCount, v -> c.totemWarnCount = v,
                v -> v == 0 ? Component.literal("Off") : plural(v, "totem", "totems")
        );
        Option<Boolean> shieldEnabled = bool(
                "shieldEnabled", d.shieldEnabled, () -> c.shieldEnabled, v -> c.shieldEnabled = v
        );

        // -----------------------------------------------------------------------------------------
        // Trigger: supplies, arrows, inventory
        // -----------------------------------------------------------------------------------------
        Option<Boolean> arrowsEnabled = bool(
                "arrowsEnabled", d.arrowsEnabled, () -> c.arrowsEnabled, v -> c.arrowsEnabled = v
        );
        Option<Integer> arrowThreshold = intSlider(
                "arrowThreshold", d.arrowThreshold, 0, 256, 1,
                () -> c.arrowThreshold, v -> c.arrowThreshold = v,
                v -> v == 0 ? Component.literal("Only when out") : plural(v, "arrow", "arrows")
        );
        Option<Boolean> inventoryEnabled = bool(
                "inventoryEnabled", d.inventoryEnabled, () -> c.inventoryEnabled, v -> c.inventoryEnabled = v
        );
        Option<Integer> inventoryFreeSlots = intSlider(
                "inventoryFreeSlots", d.inventoryFreeSlots, 0, 9, 1,
                () -> c.inventoryFreeSlots, v -> c.inventoryFreeSlots = v,
                v -> v == 0 ? Component.literal("Only when full") : plural(v, "slot", "slots")
        );
        Option<Boolean> suppliesEnabled = bool(
                "suppliesEnabled", d.suppliesEnabled, () -> c.suppliesEnabled, v -> c.suppliesEnabled = v
        );

        ButtonOption editSuppliesButton = ButtonOption.createBuilder()
                .name(tr("editSupplies"))
                .description(desc("editSupplies"))
                .text(tr("editSupplies.button"))
                .action((screen, button) -> {
                    applyPendingAndSave(screen);
                    Minecraft.getInstance().gui.setScreen(new SuppliesScreen(screen));
                })
                .build();

        // -----------------------------------------------------------------------------------------
        // Assemble
        // -----------------------------------------------------------------------------------------
        ConfigCategory alertsCategory = ConfigCategory.createBuilder()
                .name(Component.translatable("notifx.config.category.alerts"))
                .tooltip(Component.translatable("notifx.config.category.alerts.desc"))
                .option(enabled)
                .option(duration)
                .option(maxVisible)
                .option(previewButton)
                .option(setupWizardButton)
                .group(group("armor",
                        armorEnabled, armorThreshold, heldEnabled, heldThreshold, missingArmorEnabled))
                .group(group("potions",
                        potionEnabled, potionWarnSeconds, potionBeneficial, potionHarmful, potionAmbient))
                .group(group("vital",
                        healthEnabled, lowHealthHearts, hungerEnabled, hungerThreshold))
                .group(group("totems",
                        totemEnabled, totemWarnHearts, totemWarnCount, shieldEnabled))
                .group(group("supplies",
                        arrowsEnabled, arrowThreshold, inventoryEnabled, inventoryFreeSlots, suppliesEnabled, editSuppliesButton))
                .build();

        ConfigCategory notificationsCategory = ConfigCategory.createBuilder()
                .name(Component.translatable("notifx.config.category.notifications"))
                .tooltip(Component.translatable("notifx.config.category.notifications.desc"))
                .option(notificationsTuningButton)
                .build();

        ConfigCategory appearanceCategory = ConfigCategory.createBuilder()
                .name(Component.translatable("notifx.config.category.appearance"))
                .tooltip(Component.translatable("notifx.config.category.appearance.desc"))
                .group(group("position", layoutEditorButton, anchor, offsetX, offsetY, scale, bannerWidth, heightScale, textScale, dynamicTextScale, contentAlignment))
                .group(group("banner", islandStyle, topPanelTopSpace, showIcon, showProgressBar, showBorder, enableAnimations, flashCritical))
                .group(group("colors", backgroundColor, backgroundOpacity, warningColor, criticalColor, infoColor))
                .build();

        ConfigCategory soundCategory = ConfigCategory.createBuilder()
                .name(Component.translatable("notifx.config.category.sound"))
                .tooltip(Component.translatable("notifx.config.category.sound.desc"))
                .group(group("sound", soundEnabled, soundVolume, soundPitch))
                .group(group("sounds", warningSound, criticalSound, infoSound, testSoundButton))
                .build();

        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("notifx.config.title"))
                .category(alertsCategory)
                .category(notificationsCategory)
                .category(appearanceCategory)
                .category(soundCategory)
                .save(ModConfig::save)
                .build()
                .generateScreen(parent);
    }
}
