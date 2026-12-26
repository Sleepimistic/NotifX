package com.notifx.config;

import com.notifx.NotifX;
import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Persistent NotifX settings, stored in {@code config/notifx.json5}.
 * Defaults are expressed by field initialisers so YACL can reset individual options.
 */
public final class ModConfig {
    public static final ConfigClassHandler<ModConfig> HANDLER = ConfigClassHandler.createBuilder(ModConfig.class)
            .id(NotifX.id("config"))
            .serializer(handler -> GsonConfigSerializerBuilder.create(handler)
                    .setPath(configPath())
                    .setJson5(true)
                    .build())
            .build();

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(NotifX.MOD_ID + ".json5");
    }

    public static ModConfig get() {
        return HANDLER.instance();
    }

    public static void load() {
        Path path = configPath();
        boolean migratedConfig = false;
        // Carry settings across the rename from the mod's previous id/config file.
        Path previousConfig = FabricLoader.getInstance().getConfigDir().resolve("pvpsentinel.json5");
        if (!Files.exists(path) && Files.exists(previousConfig)) {
            try {
                Files.copy(previousConfig, path);
                migratedConfig = true;
            } catch (IOException ignored) {
                migratedConfig = false;
            }
        }
        boolean legacyConfig = false;
        boolean setupFieldMissing = false;
        if (Files.exists(path)) {
            try {
                String text = Files.readString(path);
                // Version 1 configs predate the Dynamic Island layout. Missing configVersion means
                // the file was written by v1.0.x.
                legacyConfig = !text.contains("configVersion");
                // Configs from before the setup wizard existed belong to users who already
                // configured the mod, so don't force them through onboarding on update.
                setupFieldMissing = !text.contains("setupCompleted");
            } catch (IOException ignored) {
                legacyConfig = false;
                setupFieldMissing = false;
            }
        }

        HANDLER.load();

        boolean changed = false;
        if (legacyConfig) {
            ModConfig cfg = HANDLER.instance();
            // Migrate only untouched v1 defaults so custom positions/colors are preserved.
            if (cfg.offsetY == 12) {
                cfg.offsetY = 0;
            }
            if ((cfg.backgroundColor & 0xFFFFFF) == 0x12151C) {
                cfg.backgroundColor = 0x05070B;
            }
            if (cfg.backgroundOpacity == 88) {
                cfg.backgroundOpacity = 94;
            }
            cfg.configVersion = 2;
            changed = true;
        }
        if (setupFieldMissing) {
            HANDLER.instance().setupCompleted = true;
            changed = true;
        }
        if (migratedConfig) {
            // Re-save once so comments and formatting match the new NotifX config file.
            changed = true;
        }
        if (changed) {
            HANDLER.save();
        }
    }

    public static void save() {
        HANDLER.save();
    }

    /** Never-null per-notification override map. */
    public Map<String, NotificationOverride> overrides() {
        if (notificationOverrides == null) {
            notificationOverrides = new HashMap<>();
        }
        return notificationOverrides;
    }

    // ---------------------------------------------------------------------------------------------
    // General
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Internal config version used for automatic migrations (do not edit)")
    public int configVersion = 2;

    @SerialEntry(comment = "Whether the first-run setup wizard has been completed. While false, alerts stay inactive and opening settings starts the wizard.")
    public boolean setupCompleted = false;

    @SerialEntry(comment = "Master switch for all NotifX alerts")
    public boolean enabled = true;

    @SerialEntry(comment = "How long each alert stays on screen, in seconds")
    public int alertDurationSeconds = 5;

    @SerialEntry(comment = "Maximum number of alert rows shown inside the Dynamic Island at once (extra alerts wait in a short queue)")
    public int maxVisibleAlerts = 3;

    // ---------------------------------------------------------------------------------------------
    // Position & size
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Screen anchor for the Dynamic Island: TOP_CENTER attaches it flush to the top edge, horizontally centered")
    public HudAnchor anchor = HudAnchor.TOP_CENTER;

    @SerialEntry(comment = "Horizontal pixel offset from the anchor")
    public int offsetX = 0;

    @SerialEntry(comment = "Vertical pixel offset from the anchor (0 = flush with the top edge, positive = down)")
    public int offsetY = 0;

    @SerialEntry(comment = "Overall uniform scale of the Dynamic Island popup (0.5 - 2.0)")
    public double scale = 1.0;

    @SerialEntry(comment = "Island length / width in GUI pixels before overall scale. Can be stretched into a long pill (120 - 1200)")
    public int bannerWidth = 240;

    @SerialEntry(comment = "Vertical size of the island: scales row height, badge, icons and timing bar (0.6 - 2.0)")
    public double heightScale = 1.0;

    @SerialEntry(comment = "Text size inside the island (0.5 - 1.25). When dynamic text sizing is on this acts as a base multiplier.")
    public double textScale = 1.0;

    @SerialEntry(comment = "When true, text automatically resizes with the pill: effective text scale = textScale * (length / 240) * heightScale")
    public boolean dynamicTextScale = false;

    @SerialEntry(comment = "Horizontal alignment of the icon + text group inside the pill: LEFT, CENTER or RIGHT")
    public ContentAlignment contentAlignment = ContentAlignment.LEFT;

    @SerialEntry(comment = "Per-notification overrides keyed by notification id (title, detail, icon, colorHex, enabled). Empty values use built-in defaults.")
    public Map<String, NotificationOverride> notificationOverrides = new HashMap<>();

    // ---------------------------------------------------------------------------------------------
    // Banner appearance
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Design style: CAPSULE (rounded pill all around) or TOP_PANEL (concave neck to the top edge, rounded body and outer edging)")
    public IslandStyle islandStyle = IslandStyle.CAPSULE;

    @SerialEntry(comment = "Extra empty space above the notification content in TOP_PANEL style, in GUI pixels (0 = info sits right at the top, 0 - 48)")
    public int topPanelTopSpace = 0;

    @SerialEntry(comment = "Show the item icon on the left side of each alert")
    public boolean showIcon = true;

    @SerialEntry(comment = "Show the thin bar along the bottom of each alert that drains as it expires")
    public boolean showProgressBar = true;

    @SerialEntry(comment = "Draw a subtle border around each alert")
    public boolean showBorder = true;

    @SerialEntry(comment = "Slide and fade alerts in and out")
    public boolean enableAnimations = true;

    @SerialEntry(comment = "Pulse critical alerts (red) so they stand out")
    public boolean flashCritical = true;

    @SerialEntry(comment = "Dynamic Island background colour as RGB (0xRRGGBB)")
    public int backgroundColor = 0x05070B;

    @SerialEntry(comment = "Dynamic Island background opacity in percent (0 - 100)")
    public int backgroundOpacity = 94;

    @SerialEntry(comment = "Accent colour for warning alerts as RGB (0xRRGGBB)")
    public int warningColor = 0xFFB020;

    @SerialEntry(comment = "Accent colour for critical alerts as RGB (0xRRGGBB)")
    public int criticalColor = 0xFF4D4D;

    @SerialEntry(comment = "Accent colour for info alerts as RGB (0xRRGGBB)")
    public int infoColor = 0x4FC3F7;

    // ---------------------------------------------------------------------------------------------
    // Sound
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Play a sound when a new alert appears")
    public boolean soundEnabled = true;

    @SerialEntry(comment = "Sound preset for warning alerts")
    public AlertSound warningSound = AlertSound.PLING;

    @SerialEntry(comment = "Sound preset for critical alerts")
    public AlertSound criticalSound = AlertSound.BELL;

    @SerialEntry(comment = "Sound preset for info alerts")
    public AlertSound infoSound = AlertSound.ORB;

    @SerialEntry(comment = "Alert sound volume in percent (0 - 100)")
    public int soundVolume = 80;

    @SerialEntry(comment = "Alert sound pitch (0.5 - 2.0)")
    public double soundPitch = 1.0;

    // ---------------------------------------------------------------------------------------------
    // Triggers: armor & gear durability
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Warn when a worn armor piece (or elytra) is about to break")
    public boolean armorDurabilityEnabled = true;

    @SerialEntry(comment = "Armor durability percentage at or below which to warn (1 - 50)")
    public int armorDurabilityThreshold = 15;

    @SerialEntry(comment = "Warn when a damageable item in either hand is about to break")
    public boolean heldDurabilityEnabled = true;

    @SerialEntry(comment = "Held item durability percentage at or below which to warn (1 - 50)")
    public int heldDurabilityThreshold = 10;

    // ---------------------------------------------------------------------------------------------
    // Triggers: potion effects
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Warn before beneficial potion effects expire and when they run out")
    public boolean potionEnabled = true;

    @SerialEntry(comment = "How many seconds before a beneficial effect expires to warn (1 - 60)")
    public int potionWarnSeconds = 10;

    @SerialEntry(comment = "Warn for beneficial effects (Strength, Speed, Fire Resistance, ...)")
    public boolean potionBeneficial = true;

    @SerialEntry(comment = "Notify when harmful or neutral effects wear off")
    public boolean potionHarmful = false;

    @SerialEntry(comment = "Include ambient effects such as beacons and conduits")
    public boolean potionAmbient = false;

    // ---------------------------------------------------------------------------------------------
    // Triggers: health & hunger
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Warn when health drops to or below this many hearts")
    public boolean healthEnabled = true;

    @SerialEntry(comment = "Low health threshold in hearts (0.5 - 10.0)")
    public double lowHealthHearts = 4.0;

    @SerialEntry(comment = "Warn when hunger is low")
    public boolean hungerEnabled = true;

    @SerialEntry(comment = "Food level at or below which to warn (0 - 19; sprinting stops at 6)")
    public int hungerThreshold = 6;

    // ---------------------------------------------------------------------------------------------
    // Triggers: totems & shield
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Totem reminders: missing offhand totem, low totem count and totem pops")
    public boolean totemEnabled = true;

    @SerialEntry(comment = "Warn about a missing offhand totem when health is at or below this many hearts")
    public double totemWarnHearts = 7.0;

    @SerialEntry(comment = "Warn when this many totems or fewer remain in your inventory (0 disables this check)")
    public int totemWarnCount = 1;

    @SerialEntry(comment = "Warn when your shield is disabled by an axe and is on cooldown")
    public boolean shieldEnabled = true;

    // ---------------------------------------------------------------------------------------------
    // Triggers: arrows, supplies, inventory and forgotten armor
    // ---------------------------------------------------------------------------------------------

    @SerialEntry(comment = "Warn when arrows run low while you carry a bow or crossbow")
    public boolean arrowsEnabled = true;

    @SerialEntry(comment = "Arrow count at or below which to warn (0 = only when out of arrows)")
    public int arrowThreshold = 16;

    @SerialEntry(comment = "Warn when items in your watched supplies list run low")
    public boolean suppliesEnabled = true;

    @SerialEntry(comment = "Watched supplies: comma-separated item_id=minimum pairs, e.g. minecraft:ender_pearl=8, minecraft:golden_apple=4")
    public String supplies = "";

    @SerialEntry(comment = "Warn when your main inventory is nearly full")
    public boolean inventoryEnabled = true;

    @SerialEntry(comment = "Warn when this many inventory slots or fewer are empty (0 = only when full)")
    public int inventoryFreeSlots = 2;

    @SerialEntry(comment = "Remind you when a wearable item is sitting in your inventory while its armor slot is empty")
    public boolean missingArmorEnabled = true;
}
