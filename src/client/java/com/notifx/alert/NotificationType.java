package com.notifx.alert;

import com.notifx.config.NotificationOverride;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Catalog of every notification NotifX can raise. Each entry defines the built-in title
 * and detail templates, the icon shown in the tuning preview, sample placeholder values, and
 * the list of supported placeholders for that notification.
 */
public enum NotificationType {
    ARMOR_DURABILITY(
            "armor_durability", "Armor durability", AlertSeverity.WARNING,
            "{piece} durability low", "{percent}% left - {remaining} / {max}",
            "piece=Chestplate|item=Diamond Chestplate|percent=8|remaining=43|max=528",
            Items.DIAMOND_CHESTPLATE, null,
            "{piece}, {item}, {percent}, {remaining}, {max}"
    ),
    HELD_DURABILITY(
            "held_durability", "Held item durability", AlertSeverity.WARNING,
            "{item} durability low", "{percent}% left - {remaining} / {max}",
            "item=Diamond Sword|percent=15|remaining=234|max=1561",
            Items.DIAMOND_SWORD, null,
            "{item}, {percent}, {remaining}, {max}"
    ),
    MISSING_ARMOR(
            "missing_armor", "Forgot armor", AlertSeverity.WARNING,
            "{piece} not equipped", "{item} is in your inventory",
            "piece=Helmet|item=Diamond Helmet",
            Items.DIAMOND_HELMET, null,
            "{piece}, {item}"
    ),
    POTION_EXPIRING(
            "potion_expiring", "Potion expiring soon", AlertSeverity.WARNING,
            "{effect} expires soon", "{time}",
            "effect=Strength|seconds=9|time=9 seconds remaining",
            null, MobEffects.STRENGTH,
            "{effect}, {seconds}, {time}"
    ),
    POTION_EXPIRED(
            "potion_expired", "Potion ran out", AlertSeverity.CRITICAL,
            "{effect} ran out", "Recast or drink another potion",
            "effect=Strength",
            null, MobEffects.STRENGTH,
            "{effect}"
    ),
    POTION_WORE_OFF(
            "potion_wore_off", "Harmful effect wore off", AlertSeverity.INFO,
            "{effect} wore off", "Effect ended",
            "effect=Poison",
            null, MobEffects.POISON,
            "{effect}"
    ),
    LOW_HEALTH(
            "low_health", "Low health", AlertSeverity.CRITICAL,
            "Low health", "{hearts_text}",
            "hearts=2|hearts_text=2 hearts left",
            Items.GOLDEN_APPLE, null,
            "{hearts}, {hearts_text}"
    ),
    LOW_HUNGER(
            "low_hunger", "Low hunger", AlertSeverity.WARNING,
            "Hungry", "{food_text}",
            "food=5|food_text=Can't sprint - 5 / 20 food",
            Items.COOKED_BEEF, null,
            "{food}, {food_text}"
    ),
    TOTEM_OFFHAND(
            "totem_offhand", "Totem not in offhand", AlertSeverity.CRITICAL,
            "No totem in offhand", "{totem_text}",
            "totems=1|totem_text=1 totem left - equip it now",
            Items.TOTEM_OF_UNDYING, null,
            "{totems}, {totem_text}"
    ),
    TOTEM_LOW_COUNT(
            "totem_low_count", "Totems running low", AlertSeverity.WARNING,
            "Totems running low", "{totem_text}",
            "totems=1|totem_text=1 totem left in your inventory",
            Items.TOTEM_OF_UNDYING, null,
            "{totems}, {totem_text}"
    ),
    SHIELD_DISABLED(
            "shield_disabled", "Shield disabled", AlertSeverity.CRITICAL,
            "Shield disabled", "Wait for the cooldown before blocking again",
            "",
            Items.SHIELD, null,
            "(no placeholders)"
    ),
    ARROWS_LOW(
            "arrows_low", "Arrows running low", AlertSeverity.WARNING,
            "Arrows running low", "{arrows_text}",
            "arrows=10|arrows_text=10 arrows left",
            Items.ARROW, null,
            "{arrows}, {arrows_text}"
    ),
    ARROWS_OUT(
            "arrows_out", "Out of arrows", AlertSeverity.CRITICAL,
            "Out of arrows", "No arrows for your bow",
            "arrows=0",
            Items.ARROW, null,
            "{arrows}"
    ),
    SUPPLY_LOW(
            "supply_low", "Watched supply running low", AlertSeverity.WARNING,
            "{item} running low", "{count} left (minimum {minimum})",
            "item=Ender Pearl|count=3|minimum=8",
            Items.ENDER_PEARL, null,
            "{item}, {count}, {minimum}"
    ),
    SUPPLY_OUT(
            "supply_out", "Watched supply out", AlertSeverity.CRITICAL,
            "Out of {item}", "None left - restock now",
            "item=Ender Pearl|count=0|minimum=8",
            Items.ENDER_PEARL, null,
            "{item}, {count}, {minimum}"
    ),
    INVENTORY_ALMOST_FULL(
            "inventory_almost_full", "Inventory almost full", AlertSeverity.INFO,
            "Inventory almost full", "{slots_text}",
            "slots=2|slots_text=2 empty slots left",
            Items.CHEST, null,
            "{slots}, {slots_text}"
    ),
    INVENTORY_FULL(
            "inventory_full", "Inventory full", AlertSeverity.WARNING,
            "Inventory full", "No empty slots left",
            "slots=0",
            Items.CHEST, null,
            "{slots}"
    );

    private final String id;
    private final String displayName;
    private final AlertSeverity sampleSeverity;
    private final String defaultTitle;
    private final String defaultDetail;
    private final Map<String, String> sampleVars;
    private final Item sampleItem;
    private final Holder<MobEffect> sampleEffect;
    private final String placeholders;

    NotificationType(
            String id,
            String displayName,
            AlertSeverity sampleSeverity,
            String defaultTitle,
            String defaultDetail,
            String sampleVars,
            Item sampleItem,
            Holder<MobEffect> sampleEffect,
            String placeholders
    ) {
        this.id = id;
        this.displayName = displayName;
        this.sampleSeverity = sampleSeverity;
        this.defaultTitle = defaultTitle;
        this.defaultDetail = defaultDetail;
        this.sampleVars = parseVars(sampleVars);
        this.sampleItem = sampleItem;
        this.sampleEffect = sampleEffect;
        this.placeholders = placeholders;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public AlertSeverity sampleSeverity() {
        return sampleSeverity;
    }

    public String defaultTitle() {
        return defaultTitle;
    }

    public String defaultDetail() {
        return defaultDetail;
    }

    public String placeholders() {
        return placeholders;
    }

    public ItemStack sampleIcon() {
        return sampleItem == null ? ItemStack.EMPTY : new ItemStack(sampleItem);
    }

    public Identifier sampleEffectSprite() {
        return sampleEffect == null ? null : Hud.getMobEffectSprite(sampleEffect);
    }

    public String sampleTitle(NotificationOverride override) {
        return buildTitle(override, sampleVars);
    }

    public String sampleDetail(NotificationOverride override) {
        return buildDetail(override, sampleVars);
    }

    public String buildTitle(NotificationOverride override, Map<String, String> vars) {
        String template = override != null && override.title != null && !override.title.isBlank()
                ? override.title
                : defaultTitle;
        return format(template, vars);
    }

    public String buildDetail(NotificationOverride override, Map<String, String> vars) {
        String template = override != null && override.detail != null && !override.detail.isBlank()
                ? override.detail
                : defaultDetail;
        return format(template, vars);
    }

    public static String format(String template, Map<String, String> vars) {
        String result = template == null ? "" : template;
        if (vars == null || vars.isEmpty()) {
            return result;
        }
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private static Map<String, String> parseVars(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (String part : raw.split("\\|")) {
            int equals = part.indexOf('=');
            if (equals > 0) {
                map.put(part.substring(0, equals), part.substring(equals + 1));
            }
        }
        return Collections.unmodifiableMap(map);
    }
}
