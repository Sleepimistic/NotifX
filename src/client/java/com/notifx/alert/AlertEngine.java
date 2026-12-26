package com.notifx.alert;

import com.notifx.config.ModConfig;
import com.notifx.config.NotificationOverride;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Watches only client-visible player state each tick and raises local alerts.
 * It never sends packets, opens containers, or touches server-side state.
 */
public final class AlertEngine {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final EquipmentSlot[] HAND_SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final String[] ROMAN = {
            "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"
    };
    /** Ticks to wait before assuming an unexplained new effect came from a potion. */
    private static final long SOURCE_GRACE_TICKS = 3L;
    private static final long DRINK_POTION_WINDOW_TICKS = 10L;
    private static final long THROWN_POTION_WINDOW_TICKS = 200L;
    private static final long EFFECT_FOOD_WINDOW_TICKS = 5L;
    private static final long TOTEM_GRANT_WINDOW_TICKS = 10L;
    private static final long TOTEM_RE_EVALUATE_TICKS = 3L;
    /** Allowed timing slack when checking whether an effect genuinely ran its full duration. */
    private static final long EXPIRY_TOLERANCE_TICKS = 5L;

    private static long ticks = 0L;
    private static boolean wasInWorld = false;
    private static LocalPlayer lastPlayer = null;
    private static ClientLevel lastLevel = null;
    private static boolean wasDead = false;
    private static boolean wasEnabled = true;
    private static boolean suspended = false;

    private static final Set<EquipmentSlot> armorAlerted = EnumSet.noneOf(EquipmentSlot.class);
    private static final Set<EquipmentSlot> heldAlerted = EnumSet.noneOf(EquipmentSlot.class);
    private static final Set<EquipmentSlot> missingArmorAlerted = EnumSet.noneOf(EquipmentSlot.class);
    private static final Map<EquipmentSlot, Item> lastArmorItem = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, Item> lastHeldItem = new EnumMap<>(EquipmentSlot.class);

    private static final Map<MobEffect, EffectState> trackedEffects = new HashMap<>();
    private static long potionWindowStartTick = 0L;
    private static long potionWindowUntilTick = -1L;
    private static long foodWindowStartTick = 0L;
    private static long foodWindowUntilTick = -1L;
    private static long totemWindowStartTick = 0L;
    private static long totemWindowUntilTick = -1L;
    private static int previousDrinkablePotions = -1;
    private static int previousThrownPotions = -1;
    private static int previousEffectFoods = -1;
    private static int previousMilkBuckets = -1;

    private static boolean healthAlerted = false;
    private static boolean hungerAlerted = false;
    private static boolean totemOffhandAlerted = false;
    private static boolean totemLowCountAlerted = false;
    private static boolean totemOffhandSuppressedByMainhand = false;
    private static long totemReevaluateAfterTick = 0L;
    private static boolean lastMainhandTotem = false;
    private static boolean lastOffhandTotem = false;
    private static boolean shieldAlerted = false;
    private static boolean arrowsAlerted = false;
    private static boolean inventoryAlerted = false;

    private static String parsedSuppliesSource = null;
    private static List<SupplyRule> parsedSupplies = List.of();
    private static final Set<String> supplyAlerted = new HashSet<>();

    private AlertEngine() {
    }

    /** Called from the client tick event (END_CLIENT_TICK). */
    public static void onEndTick(Minecraft mc) {
        ModConfig cfg = ModConfig.get();

        if (AlertManager.isPaused()) {
            suspend();
            return;
        }
        if (suspended) {
            // Resuming after a pause: make the next tick look like a fresh session so current
            // low states are announced again.
            suspended = false;
            wasInWorld = false;
            lastPlayer = null;
            lastLevel = null;
            resetAll();
        }

        if (!cfg.enabled || !cfg.setupCompleted) {
            // Inactive until the first-run setup wizard has been completed.
            if (wasEnabled) {
                wasEnabled = false;
                AlertManager.clearAll();
                resetAll();
            }
            return;
        }
        if (!wasEnabled) {
            wasEnabled = true;
            resetAll();
        }

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            if (wasInWorld) {
                wasInWorld = false;
                resetAll();
            }
            return;
        }

        if (!wasInWorld || player != lastPlayer || level != lastLevel) {
            wasInWorld = true;
            lastPlayer = player;
            lastLevel = level;
            resetAll();
        }

        ticks++;

        if (player.isDeadOrDying() || !player.isAlive()) {
            if (!wasDead) {
                wasDead = true;
                resetLifeState();
            }
            AlertManager.tick(cfg);
            AlertManager.flushSounds(cfg);
            return;
        }
        if (wasDead) {
            wasDead = false;
            resetLifeState();
        }

        // Snapshot which hand holds a totem so a pop event can tell whether the offhand or
        // mainhand totem was consumed, even after inventory packets update the hands.
        lastMainhandTotem = player.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING;
        lastOffhandTotem = player.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING;

        checkArmorDurability(cfg, player);
        checkHeldDurability(cfg, player);
        checkMissingArmor(cfg, player);
        trackConsumables(cfg, player);
        checkPotionEffects(cfg, player);
        checkHealth(cfg, player);
        checkHunger(cfg, player);
        checkTotems(cfg, player);
        checkShield(cfg, player);
        checkArrows(cfg, player);
        checkSupplies(cfg, player);
        checkInventory(cfg, player);

        AlertManager.tick(cfg);
        AlertManager.flushSounds(cfg);
    }

    /**
     * Called by the client packet mixin when the server plays the vanilla totem-pop event for
     * the local player. No alert is raised for the pop itself; this only decides which single
     * totem follow-up reminder to use and silences potion-effect expiry notices caused by the
     * totem clearing all active effects.
     */
    public static void onTotemPopped() {
        ModConfig cfg = ModConfig.get();
        if (!wasInWorld || AlertManager.isPaused() || !cfg.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        boolean mainNow = player.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING;
        boolean offNow = player.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING;
        boolean poppedFromOffhand;
        // The snapshot from the previous tick is authoritative: inventory updates for the popped
        // stack may or may not have arrived before this event. Vanilla checks mainhand first, so
        // holding totems in both hands counts as a mainhand pop.
        if (lastMainhandTotem) {
            poppedFromOffhand = false;
        } else if (lastOffhandTotem) {
            poppedFromOffhand = true;
        } else if (mainNow) {
            poppedFromOffhand = false;
        } else if (offNow) {
            poppedFromOffhand = true;
        } else {
            // Unknown (for example the totem was equipped in the same tick): offhand is the usual slot.
            poppedFromOffhand = true;
        }

        // Wipe both totem reminders; after the short inventory sync delay exactly one of them
        // may be raised again depending on which hand the totem popped from.
        AlertManager.remove(cfg, "totem_offhand");
        AlertManager.remove(cfg, "totem_low_count");
        totemOffhandAlerted = false;
        totemLowCountAlerted = false;
        totemOffhandSuppressedByMainhand = !poppedFromOffhand;
        totemReevaluateAfterTick = ticks + TOTEM_RE_EVALUATE_TICKS;

        // A totem clears every active effect. Forget tracked potion effects and remove their live
        // countdown alerts so no "ran out" notifications are produced by the wipe. Effects applied
        // by the totem itself (Regeneration, Absorption, Fire Resistance) arrive in this window
        // and are treated like food-sourced effects: tracked only for expiry counting, never
        // announced.
        for (EffectState state : trackedEffects.values()) {
            AlertManager.remove(cfg, "potion_expiring:" + state.id);
        }
        trackedEffects.clear();
        totemWindowStartTick = ticks;
        totemWindowUntilTick = ticks + TOTEM_GRANT_WINDOW_TICKS;
    }

    /** Called when leaving a world or the server. */
    public static void resetForDisconnect() {
        AlertManager.resetForNewWorld();
        resetAll();
        wasInWorld = false;
        lastPlayer = null;
        lastLevel = null;
        suspended = false;
        wasEnabled = true;
    }

    private static void suspend() {
        if (!suspended) {
            suspended = true;
            AlertManager.clearAll();
            resetAll();
            wasInWorld = false;
            lastPlayer = null;
            lastLevel = null;
        }
    }

    // Note: resetAll() intentionally leaves the suspend/resume flag alone.

    private static void resetAll() {
        ticks = 0L;
        wasDead = false;
        armorAlerted.clear();
        heldAlerted.clear();
        missingArmorAlerted.clear();
        lastArmorItem.clear();
        lastHeldItem.clear();
        trackedEffects.clear();
        resetConsumableTracking();
        healthAlerted = false;
        hungerAlerted = false;
        resetTotemState();
        shieldAlerted = false;
        arrowsAlerted = false;
        inventoryAlerted = false;
        parsedSuppliesSource = null;
        parsedSupplies = List.of();
        supplyAlerted.clear();
    }

    private static void resetLifeState() {
        armorAlerted.clear();
        heldAlerted.clear();
        missingArmorAlerted.clear();
        lastArmorItem.clear();
        lastHeldItem.clear();
        trackedEffects.clear();
        resetConsumableTracking();
        healthAlerted = false;
        hungerAlerted = false;
        resetTotemState();
        shieldAlerted = false;
        inventoryAlerted = false;
        supplyAlerted.clear();
    }

    private static void resetTotemState() {
        totemOffhandAlerted = false;
        totemLowCountAlerted = false;
        totemOffhandSuppressedByMainhand = false;
        totemReevaluateAfterTick = 0L;
        lastMainhandTotem = false;
        lastOffhandTotem = false;
    }

    private static void resetConsumableTracking() {
        potionWindowStartTick = 0L;
        potionWindowUntilTick = -1L;
        foodWindowStartTick = 0L;
        foodWindowUntilTick = -1L;
        totemWindowStartTick = 0L;
        totemWindowUntilTick = -1L;
        previousDrinkablePotions = -1;
        previousThrownPotions = -1;
        previousEffectFoods = -1;
        previousMilkBuckets = -1;
    }

    // ---------------------------------------------------------------------------------------------
    // Durability
    // ---------------------------------------------------------------------------------------------

    private static void checkArmorDurability(ModConfig cfg, LocalPlayer player) {
        if (!cfg.armorDurabilityEnabled || player.isCreative() || player.isSpectator()) {
            armorAlerted.clear();
            lastArmorItem.clear();
            return;
        }
        int threshold = clamp(cfg.armorDurabilityThreshold, 1, 50);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
                armorAlerted.remove(slot);
                lastArmorItem.remove(slot);
                continue;
            }
            Item item = stack.getItem();
            if (lastArmorItem.get(slot) != item) {
                // A different piece was equipped in this slot: treat it as a fresh warning.
                lastArmorItem.put(slot, item);
                armorAlerted.remove(slot);
            }
            float percent = remainingPercent(stack);
            if (percent > threshold + 2.0F) {
                armorAlerted.remove(slot);
                continue;
            }
            if (percent <= threshold && armorAlerted.add(slot)) {
                String pieceName = stack.getItem() == Items.ELYTRA ? "Elytra" : slotLabel(slot);
                AlertSeverity severity = percent <= 5.0F ? AlertSeverity.CRITICAL : AlertSeverity.WARNING;
                int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
                pushNotification(
                        cfg,
                        NotificationType.ARMOR_DURABILITY,
                        "armor_" + slot.getName(),
                        severity,
                        stack.copy(),
                        null,
                        vars(
                                "piece", pieceName,
                                "item", stack.getHoverName().getString(),
                                "percent", Integer.toString(Math.max(0, (int) Math.floor(percent))),
                                "remaining", Integer.toString(remaining),
                                "max", Integer.toString(stack.getMaxDamage())
                        )
                );
            }
        }
    }

    private static void checkHeldDurability(ModConfig cfg, LocalPlayer player) {
        if (!cfg.heldDurabilityEnabled || player.isCreative() || player.isSpectator()) {
            heldAlerted.clear();
            lastHeldItem.clear();
            return;
        }
        int threshold = clamp(cfg.heldDurabilityThreshold, 1, 50);
        for (EquipmentSlot slot : HAND_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
                heldAlerted.remove(slot);
                lastHeldItem.remove(slot);
                continue;
            }
            Item item = stack.getItem();
            if (lastHeldItem.get(slot) != item) {
                // Swapping to a different low item (for example a sword for a shield) should warn.
                lastHeldItem.put(slot, item);
                heldAlerted.remove(slot);
            }
            float percent = remainingPercent(stack);
            if (percent > threshold + 2.0F) {
                heldAlerted.remove(slot);
                continue;
            }
            if (percent <= threshold && heldAlerted.add(slot)) {
                AlertSeverity severity = percent <= 5.0F ? AlertSeverity.CRITICAL : AlertSeverity.WARNING;
                int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
                pushNotification(
                        cfg,
                        NotificationType.HELD_DURABILITY,
                        "held_" + slot.getName(),
                        severity,
                        stack.copy(),
                        null,
                        vars(
                                "item", stack.getHoverName().getString(),
                                "percent", Integer.toString(Math.max(0, (int) Math.floor(percent))),
                                "remaining", Integer.toString(remaining),
                                "max", Integer.toString(stack.getMaxDamage())
                        )
                );
            }
        }
    }

    private static String durabilityDetail(ItemStack stack, float percent) {
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        return Math.max(0, (int) Math.floor(percent)) + "% left - " + remaining + " / " + stack.getMaxDamage();
    }

    private static float remainingPercent(ItemStack stack) {
        int max = stack.getMaxDamage();
        if (max <= 0) {
            return 100.0F;
        }
        float percent = (max - stack.getDamageValue()) * 100.0F / max;
        return Math.max(0.0F, Math.min(100.0F, percent));
    }

    private static void checkMissingArmor(ModConfig cfg, LocalPlayer player) {
        if (!cfg.missingArmorEnabled || player.isCreative() || player.isSpectator()) {
            missingArmorAlerted.clear();
            return;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!player.getItemBySlot(slot).isEmpty()) {
                missingArmorAlerted.remove(slot);
                continue;
            }
            ItemStack candidate = findWearableInInventory(player, slot);
            if (candidate == null) {
                missingArmorAlerted.remove(slot);
                continue;
            }
            if (missingArmorAlerted.add(slot)) {
                pushNotification(
                        cfg,
                        NotificationType.MISSING_ARMOR,
                        "missing_armor_" + slot.getName(),
                        AlertSeverity.WARNING,
                        candidate.copy(),
                        null,
                        vars(
                                "piece", slotLabel(slot),
                                "item", candidate.getHoverName().getString()
                        )
                );
            }
        }
    }

    private static ItemStack findWearableInInventory(LocalPlayer player, EquipmentSlot slot) {
        Inventory inventory = player.getInventory();
        NonNullList<ItemStack> items = inventory.getNonEquipmentItems();
        for (ItemStack stack : items) {
            if (matchesWearable(stack, slot)) {
                return stack;
            }
        }
        if (matchesWearable(player.getOffhandItem(), slot)) {
            return player.getOffhandItem();
        }
        return null;
    }

    private static boolean matchesWearable(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty() || stack.isBroken()) {
            return false;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == slot;
    }

    // ---------------------------------------------------------------------------------------------
    // Potion effects
    // ---------------------------------------------------------------------------------------------

    /**
     * Watch inventory totals to tell where a newly appearing effect came from. Drinking or
     * throwing potions opens a short potion window; eating effect-granting food (golden apples,
     * suspicious stew) opens a short food window. Milk clears tracking so it does not announce
     * every removed effect as "ran out".
     */
    private static void trackConsumables(ModConfig cfg, LocalPlayer player) {
        // Use-state detection works even when the item is not consumed (for example in Creative
        // mode or on servers/plugins that keep the food item). As soon as a golden apple,
        // enchanted golden apple, suspicious stew or drinkable potion is nearly finished, open
        // the matching source window so its effects are attributed correctly.
        if (player.isUsingItem() && player.getUseItemRemainingTicks() <= 3) {
            Item usingItem = player.getUseItem().getItem();
            if (isEffectFood(usingItem)) {
                foodWindowStartTick = ticks;
                foodWindowUntilTick = ticks + EFFECT_FOOD_WINDOW_TICKS;
            } else if (usingItem == Items.POTION) {
                potionWindowStartTick = ticks;
                potionWindowUntilTick = ticks + DRINK_POTION_WINDOW_TICKS;
            }
        }

        int drinkable = countItem(player, Items.POTION);
        int thrown = countItem(player, Items.SPLASH_POTION) + countItem(player, Items.LINGERING_POTION);
        int effectFoods = countItem(player, Items.GOLDEN_APPLE)
                + countItem(player, Items.ENCHANTED_GOLDEN_APPLE)
                + countItem(player, Items.SUSPICIOUS_STEW);
        int milk = countItem(player, Items.MILK_BUCKET);

        if (previousDrinkablePotions >= 0 && drinkable < previousDrinkablePotions) {
            potionWindowStartTick = ticks;
            potionWindowUntilTick = ticks + DRINK_POTION_WINDOW_TICKS;
        }
        if (previousThrownPotions >= 0 && thrown < previousThrownPotions) {
            potionWindowStartTick = ticks;
            potionWindowUntilTick = ticks + THROWN_POTION_WINDOW_TICKS;
        }
        if (previousEffectFoods >= 0 && effectFoods < previousEffectFoods) {
            foodWindowStartTick = ticks;
            foodWindowUntilTick = ticks + EFFECT_FOOD_WINDOW_TICKS;
        }
        if (previousMilkBuckets >= 0 && milk < previousMilkBuckets) {
            for (EffectState state : trackedEffects.values()) {
                AlertManager.remove(cfg, "potion_expiring:" + state.id);
            }
            trackedEffects.clear();
        }

        previousDrinkablePotions = drinkable;
        previousThrownPotions = thrown;
        previousEffectFoods = effectFoods;
        previousMilkBuckets = milk;
    }

    private static EffectSource currentConsumableSource(long now) {
        EffectSource best = null;
        long bestStart = Long.MIN_VALUE;
        if (potionWindowUntilTick >= now) {
            best = EffectSource.POTION;
            bestStart = potionWindowStartTick;
        }
        if (foodWindowUntilTick >= now && foodWindowStartTick >= bestStart) {
            best = EffectSource.FOOD;
            bestStart = foodWindowStartTick;
        }
        if (totemWindowUntilTick >= now && totemWindowStartTick >= bestStart) {
            // The most recent totem pop wins ties so its own granted effects are never announced.
            best = EffectSource.TOTEM;
        }
        return best;
    }

    private static void setEffectSource(ModConfig cfg, EffectState state, EffectSource source) {
        if (state.source == source) {
            return;
        }
        if (state.source == EffectSource.POTION) {
            state.warned = false;
            AlertManager.remove(cfg, "potion_expiring:" + state.id);
        }
        if (source == EffectSource.POTION) {
            state.warned = false;
        }
        state.source = source;
    }

    private static void checkPotionEffects(ModConfig cfg, LocalPlayer player) {
        if (!cfg.potionEnabled) {
            trackedEffects.clear();
            return;
        }

        int warnTicks = clamp(cfg.potionWarnSeconds, 1, 60) * 20;
        Map<MobEffect, MobEffectInstance> current = new LinkedHashMap<>();

        for (MobEffectInstance instance : player.getActiveEffects()) {
            if (!isTrackedEffect(cfg, instance)) {
                continue;
            }
            MobEffect effect = instance.getEffect().value();
            current.put(effect, instance);

            EffectState state = trackedEffects.get(effect);
            if (state == null) {
                state = new EffectState(effectId(effect), Hud.getMobEffectSprite(instance.getEffect()));
                state.label = effectLabel(instance);
                state.amplifier = instance.getAmplifier();
                state.lastDuration = instance.getDuration();
                state.expectedEndTick = ticks + instance.getDuration();
                EffectSource detected = currentConsumableSource(ticks);
                if (detected != null) {
                    state.source = detected;
                } else if (isLikelyFoodEffect(effect, instance)) {
                    // Golden apple Regeneration II has no local potion-use window: treat it as
                    // food even if the item count/use-state sync was missed.
                    state.source = EffectSource.FOOD;
                } else {
                    state.source = EffectSource.UNDECIDED;
                    state.undecidedUntilTick = ticks + SOURCE_GRACE_TICKS;
                }
                trackedEffects.put(effect, state);
            } else {
                boolean arrived = instance.getAmplifier() != state.amplifier
                        || instance.getDuration() > state.lastDuration + 1;
                state.label = effectLabel(instance);
                state.amplifier = instance.getAmplifier();
                state.lastDuration = instance.getDuration();
                if (arrived) {
                    // New or refreshed application: remember when it is expected to finish.
                    state.expectedEndTick = ticks + instance.getDuration();
                    EffectSource detected = currentConsumableSource(ticks);
                    if (detected != null) {
                        setEffectSource(cfg, state, detected);
                    } else if (isLikelyFoodEffect(effect, instance)) {
                        // Refreshed golden-apple style Regeneration without a potion window.
                        setEffectSource(cfg, state, EffectSource.FOOD);
                    } else if (state.source == EffectSource.FOOD || state.source == EffectSource.TOTEM) {
                        // A non-potion effect changed without us eating or popping a totem:
                        // re-check whether it actually came from a potion (for example a splash
                        // potion from another player).
                        setEffectSource(cfg, state, EffectSource.UNDECIDED);
                        state.undecidedUntilTick = ticks + SOURCE_GRACE_TICKS;
                    }
                }
            }

            if (state.source == EffectSource.UNDECIDED) {
                EffectSource detected = currentConsumableSource(ticks);
                if (detected != null) {
                    setEffectSource(cfg, state, detected);
                } else if (ticks >= state.undecidedUntilTick) {
                    // No food was eaten around the time this effect appeared, so treat it as a
                    // potion/other effect and track it normally.
                    setEffectSource(cfg, state, EffectSource.POTION);
                }
            }

            if (state.source != EffectSource.POTION || !effect.isBeneficial()) {
                // Food- and totem-sourced effects are ignored, and harmful/neutral effects only
                // announce when they wear off.
                continue;
            }

            boolean inWarningWindow = instance.getDuration() <= warnTicks;
            String expiringKey = "potion_expiring:" + state.id;
            if (inWarningWindow) {
                int seconds = Math.max(1, (int) Math.ceil(instance.getDuration() / 20.0));
                Map<String, String> effectVars = vars(
                        "effect", state.label,
                        "seconds", Integer.toString(seconds),
                        "time", secondsRemaining(instance.getDuration())
                );
                if (!state.warned) {
                    state.warned = true;
                    pushNotification(
                            cfg,
                            NotificationType.POTION_EXPIRING,
                            expiringKey,
                            AlertSeverity.WARNING,
                            ItemStack.EMPTY,
                            state.sprite,
                            effectVars
                    );
                } else {
                    updateNotificationIfPresent(
                            cfg,
                            NotificationType.POTION_EXPIRING,
                            expiringKey,
                            AlertSeverity.WARNING,
                            ItemStack.EMPTY,
                            state.sprite,
                            effectVars
                    );
                }
            } else if (state.warned) {
                // The effect was refreshed (or extended) above the warning window.
                state.warned = false;
                AlertManager.remove(cfg, expiringKey);
            }
        }

        // Anything that was tracked last tick but is gone now has expired.
        Iterator<Map.Entry<MobEffect, EffectState>> iterator = trackedEffects.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<MobEffect, EffectState> entry = iterator.next();
            MobEffect effect = entry.getKey();
            if (current.containsKey(effect)) {
                continue;
            }
            EffectState state = entry.getValue();
            iterator.remove();

            AlertManager.remove(cfg, "potion_expiring:" + state.id);
            if (state.source != EffectSource.POTION) {
                // Food-sourced effects stay silent when they end.
                continue;
            }
            boolean categoryEnabled = effect.isBeneficial() ? cfg.potionBeneficial : cfg.potionHarmful;
            if (!categoryEnabled) {
                continue;
            }
            // Servers can clear effects early (death, teleport, cleanse, plugins). Only announce
            // "ran out" if the effect actually reached the end of its expected duration.
            if (ticks + EXPIRY_TOLERANCE_TICKS < state.expectedEndTick) {
                continue;
            }

            String expiredKey = "potion_expired:" + state.id;
            Map<String, String> effectVars = vars("effect", state.label);
            if (effect.isBeneficial()) {
                pushNotification(
                        cfg,
                        NotificationType.POTION_EXPIRED,
                        expiredKey,
                        AlertSeverity.CRITICAL,
                        ItemStack.EMPTY,
                        state.sprite,
                        effectVars
                );
            } else {
                pushNotification(
                        cfg,
                        NotificationType.POTION_WORE_OFF,
                        expiredKey,
                        AlertSeverity.INFO,
                        ItemStack.EMPTY,
                        state.sprite,
                        effectVars
                );
            }
        }
    }

    private static boolean isTrackedEffect(ModConfig cfg, MobEffectInstance instance) {
        if (instance.isInfiniteDuration() || instance.getDuration() <= 0) {
            return false;
        }
        if (instance.isAmbient() && !cfg.potionAmbient) {
            return false;
        }
        MobEffect effect = instance.getEffect().value();
        // Absorption and Resistance are not available from any vanilla potion; they come from
        // golden apples, totems or commands, so they are never treated as potion effects.
        if (effect == MobEffects.ABSORPTION.value() || effect == MobEffects.RESISTANCE.value()) {
            return false;
        }
        return effect.isBeneficial() ? cfg.potionBeneficial : cfg.potionHarmful;
    }

    private static boolean isEffectFood(Item item) {
        return item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.SUSPICIOUS_STEW;
    }

    /**
     * Signature check for effects that golden apples are known to grant. Regeneration II from a
     * golden apple lasts 5 s (100 ticks) and from an enchanted golden apple 20 s (400 ticks).
     * Potions consumed or thrown by the player always have a potion window active, so this
     * fallback only catches food effects whose item sync was missed.
     */
    private static boolean isLikelyFoodEffect(MobEffect effect, MobEffectInstance instance) {
        if (effect == MobEffects.ABSORPTION.value() || effect == MobEffects.RESISTANCE.value()) {
            return true;
        }
        if (effect != MobEffects.REGENERATION.value() || instance.getAmplifier() < 1) {
            return false;
        }
        int duration = instance.getDuration();
        // 5 s (100 ticks) from a golden apple, 20 s (400 ticks) from an enchanted golden apple.
        // Splash/lingering Regeneration II potions have distinct durations (~337 / ~112 ticks).
        return duration <= 110 || (duration >= 380 && duration <= 420);
    }

    private static String effectId(MobEffect effect) {
        Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id != null ? id.toString() : effect.getDescriptionId();
    }

    private static String effectLabel(MobEffectInstance instance) {
        String name = instance.getEffect().value().getDisplayName().getString();
        int level = instance.getAmplifier() + 1;
        if (level <= 1) {
            return name;
        }
        return name + " " + roman(level);
    }

    private static String secondsRemaining(int durationTicks) {
        int seconds = Math.max(1, (int) Math.ceil(durationTicks / 20.0));
        return seconds == 1 ? "1 second remaining" : seconds + " seconds remaining";
    }

    // ---------------------------------------------------------------------------------------------
    // Health, hunger, totems, shield
    // ---------------------------------------------------------------------------------------------

    private static void checkHealth(ModConfig cfg, LocalPlayer player) {
        if (!cfg.healthEnabled || player.isCreative() || player.isSpectator()) {
            healthAlerted = false;
            return;
        }
        float threshold = (float) cfg.lowHealthHearts * 2.0F;
        float health = player.getHealth();
        if (health > threshold) {
            // Reset once healed a full heart above the threshold, or right after respawning.
            if (health > threshold + 2.0F) {
                healthAlerted = false;
            }
            return;
        }
        if (health <= 0.0F) {
            return;
        }
        if (!healthAlerted) {
            healthAlerted = true;
            pushNotification(
                    cfg,
                    NotificationType.LOW_HEALTH,
                    "low_health",
                    AlertSeverity.CRITICAL,
                    new ItemStack(Items.GOLDEN_APPLE),
                    null,
                    vars(
                            "hearts", formatHearts(health),
                            "hearts_text", heartsLeft(health)
                    )
            );
        }
    }

    private static void checkHunger(ModConfig cfg, LocalPlayer player) {
        if (!cfg.hungerEnabled || player.isCreative() || player.isSpectator()) {
            hungerAlerted = false;
            return;
        }
        int threshold = clamp(cfg.hungerThreshold, 0, 19);
        int food = player.getFoodData().getFoodLevel();
        if (food > threshold + 2) {
            hungerAlerted = false;
            return;
        }
        if (food <= threshold && !hungerAlerted) {
            hungerAlerted = true;
            String foodText = food <= 6 ? "Can't sprint - " + food + " / 20 food" : food + " / 20 food left";
            pushNotification(
                    cfg,
                    NotificationType.LOW_HUNGER,
                    "low_hunger",
                    AlertSeverity.WARNING,
                    new ItemStack(Items.COOKED_BEEF),
                    null,
                    vars(
                            "food", Integer.toString(food),
                            "food_text", foodText
                    )
            );
        }
    }

    private static void checkTotems(ModConfig cfg, LocalPlayer player) {
        if (!cfg.totemEnabled || player.isCreative() || player.isSpectator()) {
            totemOffhandAlerted = false;
            totemLowCountAlerted = false;
            totemOffhandSuppressedByMainhand = false;
            AlertManager.remove(cfg, "totem_offhand");
            AlertManager.remove(cfg, "totem_low_count");
            return;
        }

        if (ticks < totemReevaluateAfterTick) {
            // Wait for the inventory to reflect the consumed totem before deciding which single
            // follow-up reminder applies after a pop.
            return;
        }

        float health = player.getHealth();
        float threshold = (float) cfg.totemWarnHearts * 2.0F;
        boolean offhandTotem = player.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING;
        int total = countItem(player, Items.TOTEM_OF_UNDYING);

        if (offhandTotem || health > threshold + 2.0F) {
            // Re-arm the offhand reminder once it has been addressed (totem equipped or healed).
            totemOffhandAlerted = false;
            totemOffhandSuppressedByMainhand = false;
        }

        if (offhandTotem || totemOffhandSuppressedByMainhand || total == 0 || health > threshold + 2.0F) {
            totemOffhandAlerted = false;
            AlertManager.remove(cfg, "totem_offhand");
        } else if (health <= threshold && !totemOffhandAlerted) {
            totemOffhandAlerted = true;
            totemLowCountAlerted = false;
            AlertManager.remove(cfg, "totem_low_count");
            String totemText = total == 1
                    ? "1 totem left - equip it now"
                    : total + " totems left - equip one";
            pushNotification(
                    cfg,
                    NotificationType.TOTEM_OFFHAND,
                    "totem_offhand",
                    AlertSeverity.CRITICAL,
                    new ItemStack(Items.TOTEM_OF_UNDYING),
                    null,
                    vars(
                            "totems", Integer.toString(total),
                            "totem_text", totemText
                    )
            );
        }

        // Low count reminder: never shown together with the offhand reminder. It stays quiet
        // while the offhand reminder is active (or waiting to resolve) and is re-evaluated once
        // that reminder has been addressed.
        boolean offhandReminderActive = totemOffhandAlerted;
        int warnCount = clamp(cfg.totemWarnCount, 0, 10);
        boolean lowCountApplies = warnCount > 0 && total >= 1 && total <= warnCount;
        if (!lowCountApplies) {
            totemLowCountAlerted = false;
            AlertManager.remove(cfg, "totem_low_count");
        } else if (offhandReminderActive) {
            totemLowCountAlerted = false;
        } else if (!totemLowCountAlerted) {
            totemLowCountAlerted = true;
            AlertManager.remove(cfg, "totem_offhand");
            String totemText = total == 1
                    ? "1 totem left in your inventory"
                    : total + " totems left in your inventory";
            pushNotification(
                    cfg,
                    NotificationType.TOTEM_LOW_COUNT,
                    "totem_low_count",
                    AlertSeverity.WARNING,
                    new ItemStack(Items.TOTEM_OF_UNDYING),
                    null,
                    vars(
                            "totems", Integer.toString(total),
                            "totem_text", totemText
                    )
            );
        }
    }

    private static void checkShield(ModConfig cfg, LocalPlayer player) {
        if (!cfg.shieldEnabled) {
            shieldAlerted = false;
            return;
        }
        boolean onCooldown = false;
        for (EquipmentSlot slot : HAND_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() == Items.SHIELD && player.getCooldowns().isOnCooldown(stack)) {
                onCooldown = true;
                break;
            }
        }
        if (!onCooldown) {
            shieldAlerted = false;
            return;
        }
        if (!shieldAlerted) {
            shieldAlerted = true;
            pushNotification(
                    cfg,
                    NotificationType.SHIELD_DISABLED,
                    "shield_disabled",
                    AlertSeverity.CRITICAL,
                    new ItemStack(Items.SHIELD),
                    null,
                    vars()
            );
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Arrows, supplies, inventory
    // ---------------------------------------------------------------------------------------------

    private static void checkArrows(ModConfig cfg, LocalPlayer player) {
        if (!cfg.arrowsEnabled) {
            arrowsAlerted = false;
            return;
        }
        boolean hasLauncher = countItem(player, Items.BOW) > 0 || countItem(player, Items.CROSSBOW) > 0;
        if (!hasLauncher) {
            arrowsAlerted = false;
            return;
        }
        int arrows = countItem(player, Items.ARROW)
                + countItem(player, Items.SPECTRAL_ARROW)
                + countItem(player, Items.TIPPED_ARROW);
        int threshold = clamp(cfg.arrowThreshold, 0, 256);
        if (arrows > threshold + 8) {
            arrowsAlerted = false;
            return;
        }
        if (arrows <= threshold && !arrowsAlerted) {
            arrowsAlerted = true;
            String arrowsText = arrows + (arrows == 1 ? " arrow left" : " arrows left");
            if (arrows == 0) {
                pushNotification(
                        cfg,
                        NotificationType.ARROWS_OUT,
                        "low_arrows",
                        AlertSeverity.CRITICAL,
                        new ItemStack(Items.ARROW),
                        null,
                        vars("arrows", "0")
                );
            } else {
                pushNotification(
                        cfg,
                        NotificationType.ARROWS_LOW,
                        "low_arrows",
                        AlertSeverity.WARNING,
                        new ItemStack(Items.ARROW),
                        null,
                        vars(
                                "arrows", Integer.toString(arrows),
                                "arrows_text", arrowsText
                        )
                );
            }
        }
    }

    private static void checkSupplies(ModConfig cfg, LocalPlayer player) {
        if (!cfg.suppliesEnabled) {
            supplyAlerted.clear();
            return;
        }
        String source = cfg.supplies == null ? "" : cfg.supplies;
        if (!source.equals(parsedSuppliesSource)) {
            parsedSuppliesSource = source;
            parsedSupplies = SupplyRule.parseList(source);
            supplyAlerted.clear();
        }
        if (parsedSupplies.isEmpty()) {
            supplyAlerted.clear();
            return;
        }

        Set<String> presentKeys = new HashSet<>();
        for (SupplyRule rule : parsedSupplies) {
            String key = "supply:" + rule.id() + ":" + rule.minCount();
            presentKeys.add(key);
            int count = countItem(player, rule.item());
            if (count > rule.minCount()) {
                supplyAlerted.remove(key);
                continue;
            }
            if (supplyAlerted.add(key)) {
                String name = rule.displayName();
                if (count == 0) {
                    pushNotification(
                            cfg,
                            NotificationType.SUPPLY_OUT,
                            key,
                            AlertSeverity.CRITICAL,
                            rule.icon(),
                            null,
                            vars(
                                    "item", name,
                                    "count", "0",
                                    "minimum", Integer.toString(rule.minCount())
                            )
                    );
                } else {
                    pushNotification(
                            cfg,
                            NotificationType.SUPPLY_LOW,
                            key,
                            AlertSeverity.WARNING,
                            rule.icon(),
                            null,
                            vars(
                                    "item", name,
                                    "count", Integer.toString(count),
                                    "minimum", Integer.toString(rule.minCount())
                            )
                    );
                }
            }
        }
        supplyAlerted.retainAll(presentKeys);
    }

    private static void checkInventory(ModConfig cfg, LocalPlayer player) {
        if (!cfg.inventoryEnabled || player.isSpectator()) {
            inventoryAlerted = false;
            return;
        }
        int emptySlots = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) {
                emptySlots++;
            }
        }
        int threshold = clamp(cfg.inventoryFreeSlots, 0, 9);
        if (emptySlots > threshold + 2) {
            inventoryAlerted = false;
            return;
        }
        if (emptySlots <= threshold && !inventoryAlerted) {
            inventoryAlerted = true;
            boolean full = emptySlots == 0;
            Map<String, String> slotVars = vars(
                    "slots", Integer.toString(emptySlots),
                    "slots_text", full ? "No empty slots left"
                            : emptySlots + (emptySlots == 1 ? " empty slot left" : " empty slots left")
            );
            pushNotification(
                    cfg,
                    full ? NotificationType.INVENTORY_FULL : NotificationType.INVENTORY_ALMOST_FULL,
                    "inventory_space",
                    full ? AlertSeverity.WARNING : AlertSeverity.INFO,
                    new ItemStack(Items.CHEST),
                    null,
                    slotVars
            );
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private record ResolvedNotification(
            boolean enabled,
            String title,
            String detail,
            ItemStack icon,
            Identifier sprite,
            int accentRgb
    ) {
    }

    private static Map<String, String> vars(String... keyValues) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static ResolvedNotification resolveNotification(
            ModConfig cfg,
            NotificationType type,
            ItemStack autoIcon,
            Identifier autoSprite,
            Map<String, String> vars
    ) {
        NotificationOverride override = cfg.overrides().get(type.id());
        boolean enabled = override == null || override.enabled;
        String title = type.buildTitle(override, vars);
        String detail = type.buildDetail(override, vars);
        ItemStack icon = autoIcon == null ? ItemStack.EMPTY : autoIcon.copy();
        Identifier sprite = autoSprite;
        int accentRgb = -1;

        if (override != null) {
            if (override.icon != null && !override.icon.isBlank()) {
                Item item = SupplyRule.resolveItem(override.icon);
                if (item != null) {
                    icon = new ItemStack(item);
                    sprite = null;
                }
            }
            Integer parsedColor = NotificationOverride.parseColor(override.colorHex);
            if (parsedColor != null) {
                accentRgb = parsedColor;
            }
        }
        return new ResolvedNotification(enabled, title, detail, icon, sprite, accentRgb);
    }

    private static Alert pushNotification(
            ModConfig cfg,
            NotificationType type,
            String key,
            AlertSeverity severity,
            ItemStack autoIcon,
            Identifier autoSprite,
            Map<String, String> vars
    ) {
        ResolvedNotification resolved = resolveNotification(cfg, type, autoIcon, autoSprite, vars);
        if (!resolved.enabled) {
            return null;
        }
        return AlertManager.push(
                cfg,
                key,
                severity,
                resolved.title,
                resolved.detail,
                resolved.icon,
                resolved.sprite,
                resolved.accentRgb
        );
    }

    private static boolean updateNotificationIfPresent(
            ModConfig cfg,
            NotificationType type,
            String key,
            AlertSeverity severity,
            ItemStack autoIcon,
            Identifier autoSprite,
            Map<String, String> vars
    ) {
        ResolvedNotification resolved = resolveNotification(cfg, type, autoIcon, autoSprite, vars);
        if (!resolved.enabled) {
            return false;
        }
        return AlertManager.updateIfPresent(
                key,
                severity,
                resolved.title,
                resolved.detail,
                resolved.icon,
                resolved.sprite,
                resolved.accentRgb
        );
    }

    private static int countItem(Player player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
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

    private static String slotLabel(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "Helmet";
            case CHEST -> "Chestplate";
            case LEGS -> "Leggings";
            case FEET -> "Boots";
            default -> "Armor";
        };
    }

    private static String heartsLeft(float health) {
        float hearts = health / 2.0F;
        if (Math.abs(hearts - 1.0F) < 0.001F) {
            return "1 heart left";
        }
        return formatHearts(health) + " hearts left";
    }

    private static String formatHearts(float health) {
        float hearts = health / 2.0F;
        if (Math.abs(hearts - Math.round(hearts)) < 0.001F) {
            return Integer.toString((int) Math.round(hearts));
        }
        return String.format(java.util.Locale.ROOT, "%.1f", hearts);
    }

    private static String roman(int value) {
        return value >= 1 && value <= ROMAN.length ? ROMAN[value - 1] : Integer.toString(value);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private enum EffectSource {
        /** Confirmed potion (or untraceable effect, treated as trackable). */
        POTION,
        /** Came from eating golden apples / effect food: never notify. */
        FOOD,
        /** Granted by the player's own totem popping: never notify. */
        TOTEM,
        /** Just appeared; waiting a few ticks to see whether food was eaten. */
        UNDECIDED
    }

    private static final class EffectState {
        final String id;
        final Identifier sprite;
        String label = "";
        int amplifier = 0;
        int lastDuration = 0;
        long expectedEndTick = 0L;
        boolean warned = false;
        EffectSource source = EffectSource.UNDECIDED;
        long undecidedUntilTick = 0L;

        EffectState(String id, Identifier sprite) {
            this.id = id;
            this.sprite = sprite;
        }
    }
}
