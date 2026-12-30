package net.runelite.client.plugins.microbot.helpercommon;

import com.google.common.collect.ImmutableSet;
import lombok.Builder;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.ItemID;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Shared pure auto-consumable decision engine, cooldown tracker, and client-thread-safe
 * {@code CC_OP} dispatcher for helper plugins.
 * <p>
 * Covers solid food eating, emergency Hard Food + Brew + Karambwan combo healing,
 * Saradomin brew-to-restore pairing on sip count or combat stat drain, lowest-dose
 * prayer restoration, anti-venom/poison curing, stamina sipping, and optional domain
 * priority overrides (such as ToA Ambrosia/Nectar or CoX Xeric's Aid/Revitalisation).
 */
public final class HelperConsumableManager
{
    public static final int HARD_FOOD_COOLDOWN_TICKS = 3;
    public static final int KARAMBWAN_COOLDOWN_TICKS = 2;
    public static final int POTION_COOLDOWN_TICKS = 3;
    public static final int DEFAULT_STAT_DRAIN_THRESHOLD = 3;

    public enum ActionType
    {
        HARD_FOOD,
        SARADOMIN_BREW,
        KARAMBWAN,
        STAT_RESTORE,
        PRAYER_RESTORE,
        ANTI_VENOM,
        STAMINA
    }

    public static final Set<Integer> HAZARDOUS_EAT_ITEM_IDS = ImmutableSet.of(
            ItemID.ROCKCAKE,
            ItemID.HUNDRED_DWARF_HOT_ROCKCAKE,
            ItemID.HUNDRED_DWARF_COOL_ROCKCAKE,
            ItemID.DS2_ORB,
            ItemID.NIGHTSHADE,
            ItemID.STACKABLE_NIGHTSHADE,
            ItemID.TBWT_POORLY_COOKED_KARAMBWAN
    );

    public static final int[] HARD_FOOD_PRIORITY_IDS = {
            ItemID.ANGLERFISH,
            ItemID.BLIGHTED_ANGLERFISH,
            ItemID.MARLIN,
            ItemID.MANTARAY,
            ItemID.BLIGHTED_MANTARAY,
            ItemID.BLUEFIN,
            ItemID.DARK_CRAB,
            ItemID.SEATURTLE,
            ItemID.ANTELOPEMOON_COOKED,
            ItemID.DASHINGKEBBIT_COOKED,
            ItemID.ANTELOPESUN_COOKED,
            ItemID.POTATO_TUNA_SWEETCORN,
            ItemID.SHARK,
            ItemID.HALIBUT,
            ItemID.POTATO_MUSHROOM_ONION,
            ItemID.MONKFISH,
            ItemID.SWORDFISH,
            ItemID.LOBSTER
    };

    public static final int[] KARAMBWAN_IDS = {
            ItemID.TBWT_COOKED_KARAMBWAN,
            ItemID.BLIGHTED_KARAMBWAN
    };

    public static final int[] SARADOMIN_BREW_PRIORITY_IDS = {
            ItemID._1DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._4DOSEPOTIONOFSARADOMIN
    };

    public static final int[] STAT_RESTORE_PRIORITY_IDS = {
            ItemID._1DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._4DOSE2RESTORE,
            ItemID.SANFEW_SALVE_1_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_4_DOSE
    };

    public static final int[] PRAYER_RESTORE_PRIORITY_IDS = {
            ItemID._1DOSEPRAYERRESTORE,
            ItemID._2DOSEPRAYERRESTORE,
            ItemID._3DOSEPRAYERRESTORE,
            ItemID._4DOSEPRAYERRESTORE,
            ItemID._1DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._4DOSE2RESTORE,
            ItemID.SANFEW_SALVE_1_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_4_DOSE,
            ItemID.HUNTER_MIX_MOONMOTH_1DOSE,
            ItemID.HUNTER_MIX_MOONMOTH_2DOSE
    };

    public static final int[] ANTIVENOM_PRIORITY_IDS = {
            ItemID.EXTENDED_ANTIVENOM_1,
            ItemID.EXTENDED_ANTIVENOM_2,
            ItemID.EXTENDED_ANTIVENOM_3,
            ItemID.EXTENDED_ANTIVENOM_4,
            ItemID.ANTIVENOM_1,
            ItemID.ANTIVENOM_2,
            ItemID.ANTIVENOM_3,
            ItemID.ANTIVENOM_4,
            ItemID.ANTIVENOM1,
            ItemID.ANTIVENOM2,
            ItemID.ANTIVENOM3,
            ItemID.ANTIVENOM4,
            ItemID.SANFEW_SALVE_1_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_4_DOSE,
            ItemID.ANTIDOTE__1,
            ItemID.ANTIDOTE__2,
            ItemID.ANTIDOTE__3,
            ItemID.ANTIDOTE__4
    };

    public static final int[] VENOM_IMMUNITY_ONLY_PRIORITY_IDS = {
            ItemID.EXTENDED_ANTIVENOM_1,
            ItemID.EXTENDED_ANTIVENOM_2,
            ItemID.EXTENDED_ANTIVENOM_3,
            ItemID.EXTENDED_ANTIVENOM_4,
            ItemID.ANTIVENOM_1,
            ItemID.ANTIVENOM_2,
            ItemID.ANTIVENOM_3,
            ItemID.ANTIVENOM_4
    };

    public static final int[] STAMINA_PRIORITY_IDS = {
            ItemID._1DOSESTAMINA,
            ItemID._2DOSESTAMINA,
            ItemID._3DOSESTAMINA,
            ItemID._4DOSESTAMINA
    };

    private static final Map<Integer, Integer> HARD_FOOD_RANK = buildRankMap(HARD_FOOD_PRIORITY_IDS);
    private static final Map<Integer, Integer> KARAMBWAN_RANK = buildRankMap(KARAMBWAN_IDS);
    private static final Map<Integer, Integer> BREW_RANK = buildRankMap(SARADOMIN_BREW_PRIORITY_IDS);
    private static final Map<Integer, Integer> STAT_RESTORE_RANK = buildRankMap(STAT_RESTORE_PRIORITY_IDS);
    private static final Map<Integer, Integer> PRAYER_RESTORE_RANK = buildRankMap(PRAYER_RESTORE_PRIORITY_IDS);
    private static final Map<Integer, Integer> ANTIVENOM_RANK = buildRankMap(ANTIVENOM_PRIORITY_IDS);
    private static final Map<Integer, Integer> VENOM_IMMUNITY_ONLY_RANK = buildRankMap(VENOM_IMMUNITY_ONLY_PRIORITY_IDS);
    private static final Map<Integer, Integer> STAMINA_RANK = buildRankMap(STAMINA_PRIORITY_IDS);

    @Value
    public static class ConsumableAction
    {
        ActionType type;
        int slot;
        int itemId;
        String itemName;
        String option;
        int identifier;
    }

    @Value
    @Builder
    public static class ConsumableInput
    {
        boolean active;
        boolean playerAlive;
        boolean blockingUiOpen;
        List<HelperGearSwitcher.InventoryItemSnapshot> inventory;
        int currentHp;
        int maxHp;
        int currentPrayer;
        int maxPrayer;
        int maxCombatStatDrain;
        int poisonVarp;
        boolean staminaActive;
        int runEnergy;
        int currentTick;
        boolean autoEatFood;
        int eatAtHp;
        int comboEatAtHp;
        int preferredFoodId;
        boolean useSaradominBrews;
        boolean preferBrewsFirst;
        boolean autoRestorePrayer;
        int prayerThreshold;
        boolean autoBrewRestorePairing;
        int brewSipsPerRestore;
        @Builder.Default
        int statDrainRestoreThreshold = DEFAULT_STAT_DRAIN_THRESHOLD;
        boolean autoDrinkAntiVenom;
        @Builder.Default
        boolean maintainAntiVenomImmunity = false;
        @Builder.Default
        int antiVenomImmunityVarpCutoff = -38;
        @Builder.Default
        boolean prioritizeAntiVenomImmunityMaintenance = false;
        @Builder.Default
        int antiVenomPreemptPrayerFloor = 15;
        boolean autoDrinkStamina;
        int staminaEnergyThreshold;
        int[] extraSolidFoodIds;
        int[] extraHealPotionIds;
        int[] extraStatRestoreIds;
        int[] extraPrayerRestoreIds;
        int[] extraPoisonCureIds;
    }

    @Getter
    private int lastHardFoodTick = Integer.MIN_VALUE;

    @Getter
    private int lastKarambwanTick = Integer.MIN_VALUE;

    @Getter
    private int lastPotionTick = Integer.MIN_VALUE;

    @Getter
    private int brewSipsSinceRestore = 0;

    private Consumer<ConsumableAction> testDispatcher;

    public void setDispatcherForTest(Consumer<ConsumableAction> testDispatcher)
    {
        this.testDispatcher = testDispatcher;
    }

    public void reset()
    {
        lastHardFoodTick = Integer.MIN_VALUE;
        lastKarambwanTick = Integer.MIN_VALUE;
        lastPotionTick = Integer.MIN_VALUE;
        brewSipsSinceRestore = 0;
    }

    public void restoreState(
            int lastHardFoodTick,
            int lastKarambwanTick,
            int lastPotionTick,
            int brewSipsSinceRestore)
    {
        this.lastHardFoodTick = lastHardFoodTick;
        this.lastKarambwanTick = lastKarambwanTick;
        this.lastPotionTick = lastPotionTick;
        this.brewSipsSinceRestore = Math.max(0, brewSipsSinceRestore);
    }

    public static int percentToHp(int percent, int maxHp)
    {
        if (maxHp <= 0 || percent <= 0)
        {
            return 0;
        }
        return (int) Math.ceil((maxHp * Math.min(100, percent)) / 100.0);
    }

    private static Map<Integer, Integer> buildRankMap(int[] ids)
    {
        Map<Integer, Integer> map = new HashMap<>(ids.length * 2);
        for (int i = 0; i < ids.length; i++)
        {
            map.put(ids[i], i);
        }
        return Collections.unmodifiableMap(map);
    }

    public List<ConsumableAction> planTickActions(ConsumableInput input)
    {
        return planTickActions(input, lastHardFoodTick, lastKarambwanTick, lastPotionTick, brewSipsSinceRestore);
    }

    /**
     * Pure planner returning up to 1 Hard Food, 1 Potion, and 1 Karambwan action for the current tick.
     */
    public static List<ConsumableAction> planTickActions(
            ConsumableInput input,
            int lastHardFoodTick,
            int lastKarambwanTick,
            int lastPotionTick,
            int brewSipsSinceRestore)
    {
        if (input == null
                || !input.isActive()
                || !input.isPlayerAlive()
                || input.isBlockingUiOpen()
                || input.getInventory() == null
                || input.getInventory().isEmpty())
        {
            return Collections.emptyList();
        }

        int effectiveEatThreshold = Math.max(1, input.getEatAtHp());
        int effectiveComboThreshold = Math.max(0, Math.min(input.getComboEatAtHp(), effectiveEatThreshold));
        int effectivePrayerThreshold = Math.max(1, input.getPrayerThreshold());
        int effectiveBrewLimit = Math.max(1, input.getBrewSipsPerRestore());
        int statDrainThreshold = Math.max(1, input.getStatDrainRestoreThreshold());

        int currentTick = input.getCurrentTick();
        boolean canHardFood = lastHardFoodTick == Integer.MIN_VALUE
                || (currentTick - lastHardFoodTick) >= HARD_FOOD_COOLDOWN_TICKS;
        boolean canKarambwan = lastKarambwanTick == Integer.MIN_VALUE
                || (currentTick - lastKarambwanTick) >= KARAMBWAN_COOLDOWN_TICKS;
        boolean canPotion = lastPotionTick == Integer.MIN_VALUE
                || (currentTick - lastPotionTick) >= POTION_COOLDOWN_TICKS;

        List<HelperGearSwitcher.InventoryItemSnapshot> inventory = input.getInventory();

        ConsumableAction hardFood = canHardFood
                ? findBestAction(inventory, input.getExtraSolidFoodIds(), HARD_FOOD_RANK, ActionType.HARD_FOOD, "Eat", input.getPreferredFoodId())
                : null;
        ConsumableAction karambwan = canKarambwan
                ? findBestAction(inventory, null, KARAMBWAN_RANK, ActionType.KARAMBWAN, "Eat", -1)
                : null;
        ConsumableAction brew = (canPotion && input.isUseSaradominBrews())
                ? findBestAction(inventory, input.getExtraHealPotionIds(), BREW_RANK, ActionType.SARADOMIN_BREW, "Drink", -1)
                : null;

        List<ConsumableAction> planned = new ArrayList<>(3);
        boolean potionUsedThisTick = false;
        int currentHp = input.getCurrentHp();

        boolean isCritical = input.isAutoEatFood()
                && currentHp > 0
                && effectiveComboThreshold > 0
                && currentHp <= effectiveComboThreshold;
        boolean needsPrayer = input.isAutoRestorePrayer()
                && input.getCurrentPrayer() >= 0
                && input.getCurrentPrayer() < effectivePrayerThreshold
                && (input.getMaxPrayer() <= 0 || input.getCurrentPrayer() < input.getMaxPrayer());
        boolean emergencyPrayer = input.isAutoRestorePrayer()
                && input.getCurrentPrayer() >= 0
                && input.getCurrentPrayer() <= Math.max(0, input.getAntiVenomPreemptPrayerFloor())
                && (input.getMaxPrayer() <= 0 || input.getCurrentPrayer() < input.getMaxPrayer());

        // 1. Critical HP: queue Hard Food + Brew + Karambwan combo in a single tick
        if (isCritical)
        {
            if (hardFood != null)
            {
                planned.add(hardFood);
            }
            if (brew != null)
            {
                planned.add(brew);
                potionUsedThisTick = true;
            }
            if (karambwan != null)
            {
                planned.add(karambwan);
            }
        }

        // 1b. Priority proactive Anti-Venom+ immunity maintenance (never preempts critical HP or emergency prayer)
        if (!isCritical
                && !potionUsedThisTick
                && canPotion
                && input.isAutoDrinkAntiVenom()
                && input.isMaintainAntiVenomImmunity()
                && input.isPrioritizeAntiVenomImmunityMaintenance()
                && currentHp > effectiveComboThreshold
                && !emergencyPrayer
                && input.getPoisonVarp() >= input.getAntiVenomImmunityVarpCutoff())
        {
            ConsumableAction priorityAntiVenom = input.getPoisonVarp() > 0
                    ? findBestAction(inventory, input.getExtraPoisonCureIds(), ANTIVENOM_RANK, ActionType.ANTI_VENOM, "Drink", -1)
                    : findBestAction(inventory, null, VENOM_IMMUNITY_ONLY_RANK, ActionType.ANTI_VENOM, "Drink", -1);
            if (priorityAntiVenom != null)
            {
                planned.add(priorityAntiVenom);
                potionUsedThisTick = true;
            }
        }

        // 2. Normal HP healing
        if (!isCritical && input.isAutoEatFood() && currentHp > 0 && currentHp <= effectiveEatThreshold)
        {
            if (input.isPreferBrewsFirst() && input.isUseSaradominBrews())
            {
                if (!potionUsedThisTick && brew != null)
                {
                    planned.add(brew);
                    potionUsedThisTick = true;
                }
                else if (hardFood != null)
                {
                    planned.add(hardFood);
                }
                else if (karambwan != null)
                {
                    planned.add(karambwan);
                }
            }
            else
            {
                if (hardFood != null)
                {
                    planned.add(hardFood);
                }
                else if (!potionUsedThisTick && brew != null)
                {
                    planned.add(brew);
                    potionUsedThisTick = true;
                }
                else if (karambwan != null)
                {
                    planned.add(karambwan);
                }
            }
        }

        // 3. Brew-to-Restore pairing (sip count, combat stat drain, or prayer needed after brewing)
        if (!potionUsedThisTick && canPotion && input.isAutoBrewRestorePairing())
        {
            boolean hitSipLimit = brewSipsSinceRestore >= effectiveBrewLimit;
            boolean statDrained = brewSipsSinceRestore > 0 && input.getMaxCombatStatDrain() >= statDrainThreshold;
            boolean prayerAfterBrew = needsPrayer && brewSipsSinceRestore > 0;
            if (hitSipLimit || statDrained || prayerAfterBrew)
            {
                ConsumableAction statRestore = findBestAction(
                        inventory, input.getExtraStatRestoreIds(), STAT_RESTORE_RANK, ActionType.STAT_RESTORE, "Drink", -1);
                if (statRestore != null)
                {
                    planned.add(statRestore);
                    potionUsedThisTick = true;
                }
            }
        }

        // 4. Prayer restoration
        if (!potionUsedThisTick && canPotion && needsPrayer)
        {
            ConsumableAction prayerRestore = findBestAction(
                    inventory, input.getExtraPrayerRestoreIds(), PRAYER_RESTORE_RANK, ActionType.PRAYER_RESTORE, "Drink", -1);
            if (prayerRestore != null)
            {
                planned.add(prayerRestore);
                potionUsedThisTick = true;
            }
        }

        // 5. Anti-Venom / Poison cure (suppressed at critical HP)
        if (!potionUsedThisTick
                && canPotion
                && input.isAutoDrinkAntiVenom()
                && currentHp > effectiveComboThreshold)
        {
            ConsumableAction antiVenom = null;
            if (input.getPoisonVarp() > 0)
            {
                antiVenom = findBestAction(
                        inventory, input.getExtraPoisonCureIds(), ANTIVENOM_RANK, ActionType.ANTI_VENOM, "Drink", -1);
            }
            else if (input.isMaintainAntiVenomImmunity()
                    && input.getPoisonVarp() >= input.getAntiVenomImmunityVarpCutoff())
            {
                antiVenom = findBestAction(
                        inventory, null, VENOM_IMMUNITY_ONLY_RANK, ActionType.ANTI_VENOM, "Drink", -1);
            }
            if (antiVenom != null)
            {
                planned.add(antiVenom);
                potionUsedThisTick = true;
            }
        }

        // 6. Stamina potion
        if (!potionUsedThisTick
                && canPotion
                && input.isAutoDrinkStamina()
                && !input.isStaminaActive()
                && input.getRunEnergy() <= input.getStaminaEnergyThreshold())
        {
            ConsumableAction stamina = findBestAction(
                    inventory, null, STAMINA_RANK, ActionType.STAMINA, "Drink", -1);
            if (stamina != null)
            {
                planned.add(stamina);
            }
        }

        return planned;
    }

    public List<ConsumableAction> tryConsumeTick(
            Client client,
            HelperClientInvoker clientInvoker,
            ConsumableInput input)
    {
        List<ConsumableAction> actions = planTickActions(input);
        if (actions.isEmpty())
        {
            return actions;
        }
        if (testDispatcher == null && clientInvoker == null)
        {
            return Collections.emptyList();
        }

        for (ConsumableAction action : actions)
        {
            if (testDispatcher != null)
            {
                testDispatcher.accept(action);
            }
            else
            {
                String target = "<col=ff9040>" + action.getItemName() + "</col>";
                clientInvoker.invokeInventoryAction(
                        client,
                        action.getSlot(),
                        action.getItemId(),
                        action.getOption(),
                        target,
                        action.getIdentifier()
                );
            }
            recordExecutedAction(action, input.getCurrentTick());
        }
        return actions;
    }

    public void recordExecutedAction(ConsumableAction action, int tick)
    {
        if (action == null)
        {
            return;
        }
        switch (action.getType())
        {
            case HARD_FOOD:
                lastHardFoodTick = tick;
                break;
            case KARAMBWAN:
                lastKarambwanTick = tick;
                break;
            case SARADOMIN_BREW:
                lastPotionTick = tick;
                brewSipsSinceRestore++;
                break;
            case STAT_RESTORE:
            case PRAYER_RESTORE:
                lastPotionTick = tick;
                brewSipsSinceRestore = 0;
                break;
            case ANTI_VENOM:
            case STAMINA:
                lastPotionTick = tick;
                break;
            default:
                break;
        }
    }

    public static ConsumableAction findBestAction(
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            int[] priorityOverrideIds,
            Map<Integer, Integer> defaultRankMap,
            ActionType actionType,
            String option,
            int preferredItemId)
    {
        if (inventory == null || inventory.isEmpty())
        {
            return null;
        }

        if (preferredItemId > 0 && !HAZARDOUS_EAT_ITEM_IDS.contains(preferredItemId))
        {
            for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
            {
                if (item != null && !item.isNoted() && item.getSlot() >= 0 && item.getItemId() == preferredItemId)
                {
                    return buildAction(actionType, item, option, 2);
                }
            }
        }

        if (priorityOverrideIds != null && priorityOverrideIds.length > 0)
        {
            for (int targetId : priorityOverrideIds)
            {
                if (HAZARDOUS_EAT_ITEM_IDS.contains(targetId))
                {
                    continue;
                }
                for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
                {
                    if (item != null && !item.isNoted() && item.getSlot() >= 0 && item.getItemId() == targetId)
                    {
                        return buildAction(actionType, item, option, 2);
                    }
                }
            }
        }

        if (defaultRankMap == null || defaultRankMap.isEmpty())
        {
            return null;
        }

        HelperGearSwitcher.InventoryItemSnapshot bestItem = null;
        int bestRank = Integer.MAX_VALUE;
        for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.isNoted() || item.getSlot() < 0
                    || item.getItemId() <= 0 || HAZARDOUS_EAT_ITEM_IDS.contains(item.getItemId()))
            {
                continue;
            }
            Integer rank = defaultRankMap.get(item.getItemId());
            if (rank != null && rank < bestRank)
            {
                bestRank = rank;
                bestItem = item;
            }
        }

        return bestItem != null ? buildAction(actionType, bestItem, option, 2) : null;
    }

    private static ConsumableAction buildAction(
            ActionType type,
            HelperGearSwitcher.InventoryItemSnapshot item,
            String option,
            int defaultIdentifier)
    {
        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                item.getWidgetActions(),
                item.getCompositionActions(),
                option,
                defaultIdentifier
        );
        return new ConsumableAction(
                type,
                item.getSlot(),
                item.getItemId(),
                item.getItemName() != null ? item.getItemName() : "",
                option,
                identifier
        );
    }
}
