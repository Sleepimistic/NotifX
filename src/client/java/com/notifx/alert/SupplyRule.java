package com.notifx.alert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * One entry in the watched supplies list: alert when {@code count <= minCount}.
 */
public record SupplyRule(Item item, String id, int minCount) {
    public static final int DEFAULT_MIN_COUNT = 4;
    public static final int MAX_MIN_COUNT = 999;

    public ItemStack icon() {
        return new ItemStack(item);
    }

    public String displayName() {
        return new ItemStack(item).getHoverName().getString();
    }

    /**
     * Parse comma/semicolon/newline separated {@code item_id=minimum} pairs. A bare item id uses
     * a minimum of {@link #DEFAULT_MIN_COUNT}. Unknown items and malformed entries are skipped.
     */
    public static List<SupplyRule> parseList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        Map<Item, SupplyRule> byItem = new LinkedHashMap<>();
        String[] entries = raw.split("[,;\\n\\r]+");
        for (String rawEntry : entries) {
            String entry = rawEntry.trim();
            if (entry.isEmpty()) {
                continue;
            }
            String itemPart = entry;
            int minCount = DEFAULT_MIN_COUNT;
            int equals = entry.indexOf('=');
            if (equals >= 0) {
                itemPart = entry.substring(0, equals).trim();
                String countPart = entry.substring(equals + 1).trim();
                try {
                    minCount = Integer.parseInt(countPart);
                } catch (NumberFormatException ignored) {
                    continue;
                }
                if (minCount < 1) {
                    minCount = 1;
                } else if (minCount > MAX_MIN_COUNT) {
                    minCount = MAX_MIN_COUNT;
                }
            }
            Item item = resolveItem(itemPart);
            if (item == null) {
                continue;
            }
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            // Later entries for the same item replace earlier ones.
            byItem.remove(item);
            byItem.put(item, new SupplyRule(item, id.toString(), minCount));
        }
        return List.copyOf(byItem.values());
    }

    /** Serialise rules back into the config string format. */
    public static String formatList(List<SupplyRule> rules) {
        List<String> parts = new ArrayList<>(rules.size());
        for (SupplyRule rule : rules) {
            parts.add(rule.id() + "=" + rule.minCount());
        }
        return String.join(", ", parts);
    }

    /** Resolve a namespaced or plain item id, returning {@code null} when unknown. */
    public static Item resolveItem(String input) {
        if (input == null) {
            return null;
        }
        String cleaned = input.trim().toLowerCase(Locale.ROOT);
        if (cleaned.isEmpty()) {
            return null;
        }
        if (!cleaned.contains(":")) {
            cleaned = "minecraft:" + cleaned;
        }
        Identifier id = Identifier.tryParse(cleaned);
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null || item == Items.AIR) {
            return null;
        }
        return item;
    }
}
