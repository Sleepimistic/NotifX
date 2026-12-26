package com.notifx.config;

/**
 * Notification groups shown in the setup wizard and the custom-preset picker, together with a
 * plain-language explanation of exactly when each group triggers.
 */
public enum WizardNotificationGroup {
    ARMOR_GEAR(
            "Armor & gear durability",
            "Armor, elytra or held item at 15% / 10% durability"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.armorDurabilityEnabled || cfg.heldDurabilityEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            boolean next = !isEnabled(cfg);
            cfg.armorDurabilityEnabled = next;
            cfg.heldDurabilityEnabled = next;
        }
    },
    FORGOT_ARMOR(
            "Forgot armor",
            "Armor piece in inventory but its armor slot is empty"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.missingArmorEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.missingArmorEnabled = !cfg.missingArmorEnabled;
        }
    },
    POTION_TIMERS(
            "Potion timers",
            "10 s before a potion effect ends, and when it runs out"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.potionEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.potionEnabled = !cfg.potionEnabled;
        }
    },
    LOW_HEALTH(
            "Low health",
            "Health drops to 4 hearts or fewer"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.healthEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.healthEnabled = !cfg.healthEnabled;
        }
    },
    LOW_HUNGER(
            "Low hunger",
            "Food reaches 6/20 or lower (you can no longer sprint)"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.hungerEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.hungerEnabled = !cfg.hungerEnabled;
        }
    },
    TOTEM_REMINDERS(
            "Totem reminders",
            "No offhand totem at low health, or totems running low"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.totemEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.totemEnabled = !cfg.totemEnabled;
        }
    },
    SHIELD_DISABLED(
            "Shield disabled",
            "An axe disables your shield and puts it on cooldown"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.shieldEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.shieldEnabled = !cfg.shieldEnabled;
        }
    },
    ARROWS(
            "Arrows",
            "Low arrows while carrying a bow/crossbow, or 0 arrows"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.arrowsEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.arrowsEnabled = !cfg.arrowsEnabled;
        }
    },
    WATCHED_SUPPLIES(
            "Watched supplies",
            "A watchlist item drops to its minimum count"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.suppliesEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.suppliesEnabled = !cfg.suppliesEnabled;
        }
    },
    INVENTORY_SPACE(
            "Inventory space",
            "2 or fewer empty inventory slots, or inventory full"
    ) {
        @Override
        public boolean isEnabled(ModConfig cfg) {
            return cfg.inventoryEnabled;
        }

        @Override
        public void toggle(ModConfig cfg) {
            cfg.inventoryEnabled = !cfg.inventoryEnabled;
        }
    };

    public static final int PAGE_SIZE = 5;

    private final String label;
    private final String triggerDescription;

    WizardNotificationGroup(String label, String triggerDescription) {
        this.label = label;
        this.triggerDescription = triggerDescription;
    }

    public String label() {
        return label;
    }

    /** Plain-language explanation of when this notification group triggers. */
    public String triggerDescription() {
        return triggerDescription;
    }

    public abstract boolean isEnabled(ModConfig cfg);

    public abstract void toggle(ModConfig cfg);

    public static int pageCount() {
        int n = values().length;
        return (n + PAGE_SIZE - 1) / PAGE_SIZE;
    }
}
