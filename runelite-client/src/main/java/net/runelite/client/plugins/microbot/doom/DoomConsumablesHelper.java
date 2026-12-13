package net.runelite.client.plugins.microbot.doom;

import com.google.common.collect.ImmutableSet;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Client-thread-safe consumables planner and cooldown tracker for Doom of Mokhaiotl:
 * solid food eating, emergency Hard Food + Saradomin Brew + Karambwan combo healing,
 * lowest-dose Prayer/Super restore recovery, brew stat-drop recovery, and Anti-Venom sipping.
 */
public final class DoomConsumablesHelper
{
    public enum ActionType
    {
        HARD_FOOD,
        SARADOMIN_BREW,
        KARAMBWAN,
        STAT_OR_PRAYER_RESTORE,
        ANTI_VENOM
    }

    @Value
    public static class ConsumableAction
    {
        ActionType type;
        int slot;
        int itemId;
        String option;
    }

    public static final int HARD_FOOD_COOLDOWN_TICKS = 3;
    public static final int KARAMBWAN_COOLDOWN_TICKS = 2;
    public static final int POTION_COOLDOWN_TICKS = 3;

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

    private static final Map<Integer, Integer> HARD_FOOD_RANK = buildRankMap(HARD_FOOD_PRIORITY_IDS);
    private static final Map<Integer, Integer> KARAMBWAN_RANK = buildRankMap(KARAMBWAN_IDS);
    private static final Map<Integer, Integer> BREW_RANK = buildRankMap(SARADOMIN_BREW_PRIORITY_IDS);
    private static final Map<Integer, Integer> STAT_RESTORE_RANK = buildRankMap(STAT_RESTORE_PRIORITY_IDS);
    private static final Map<Integer, Integer> PRAYER_RESTORE_RANK = buildRankMap(PRAYER_RESTORE_PRIORITY_IDS);
    private static final Map<Integer, Integer> ANTIVENOM_RANK = buildRankMap(ANTIVENOM_PRIORITY_IDS);

    @Getter
    private int lastHardFoodTick = -HARD_FOOD_COOLDOWN_TICKS;

    @Getter
    private int lastKarambwanTick = -KARAMBWAN_COOLDOWN_TICKS;

    @Getter
    private int lastPotionTick = -POTION_COOLDOWN_TICKS;

    @Getter
    private int brewSipsSinceRestore = 0;

    private Consumer<ConsumableAction> testDispatcher;

    public void setDispatcherForTest(Consumer<ConsumableAction> testDispatcher)
    {
        this.testDispatcher = testDispatcher;
    }

    public void reset()
    {
        lastHardFoodTick = -HARD_FOOD_COOLDOWN_TICKS;
        lastKarambwanTick = -KARAMBWAN_COOLDOWN_TICKS;
        lastPotionTick = -POTION_COOLDOWN_TICKS;
        brewSipsSinceRestore = 0;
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

    /**
     * Finds the highest-priority item slot matching {@code rankMap}, optionally preferring {@code preferredItemId}.
     */
    public static ConsumableAction findBestItemSlot(
            Item[] inventoryItems,
            Map<Integer, Integer> rankMap,
            ActionType actionType,
            String option,
            int preferredItemId)
    {
        if (inventoryItems == null || inventoryItems.length == 0 || rankMap == null)
        {
            return null;
        }

        if (preferredItemId > 0 && !HAZARDOUS_EAT_ITEM_IDS.contains(preferredItemId))
        {
            for (int i = 0; i < inventoryItems.length; i++)
            {
                Item item = inventoryItems[i];
                if (item != null && item.getQuantity() > 0 && item.getId() == preferredItemId)
                {
                    return new ConsumableAction(actionType, i, item.getId(), option);
                }
            }
        }

        int bestSlot = -1;
        int bestItemId = -1;
        int bestRank = Integer.MAX_VALUE;

        for (int i = 0; i < inventoryItems.length; i++)
        {
            Item item = inventoryItems[i];
            if (item == null || item.getQuantity() <= 0 || HAZARDOUS_EAT_ITEM_IDS.contains(item.getId()))
            {
                continue;
            }
            Integer rank = rankMap.get(item.getId());
            if (rank != null && rank < bestRank)
            {
                bestRank = rank;
                bestSlot = i;
                bestItemId = item.getId();
            }
        }

        return bestSlot >= 0 ? new ConsumableAction(actionType, bestSlot, bestItemId, option) : null;
    }

    /**
     * Pure planner returning up to 1 Hard Food, 1 Potion, and 1 Karambwan action for the current tick.
     */
    public static List<ConsumableAction> planTickActions(
            boolean inActiveFight,
            boolean playerAlive,
            boolean uiBusy,
            Item[] inventoryItems,
            boolean autoEatFood,
            int eatThreshold,
            int comboThreshold,
            int preferredFoodId,
            boolean useSaradominBrews,
            boolean autoRestorePrayer,
            int prayerThreshold,
            int brewSipsPerRestore,
            boolean autoDrinkAntiVenom,
            int currentHp,
            int currentPrayer,
            int maxPrayer,
            int boostedRanged,
            int realRanged,
            int poisonVarp,
            int currentTick,
            int lastHardFoodTick,
            int lastKarambwanTick,
            int lastPotionTick,
            int brewSipsSinceRestore)
    {
        if (!inActiveFight || !playerAlive || uiBusy || inventoryItems == null || inventoryItems.length == 0)
        {
            return Collections.emptyList();
        }

        int effectiveEatThreshold = Math.max(1, eatThreshold);
        int effectiveComboThreshold = Math.max(1, Math.min(comboThreshold, effectiveEatThreshold));
        int effectivePrayerThreshold = Math.max(1, prayerThreshold);
        int effectiveBrewLimit = Math.max(1, brewSipsPerRestore);

        boolean canHardFood = currentTick - lastHardFoodTick >= HARD_FOOD_COOLDOWN_TICKS;
        boolean canKarambwan = currentTick - lastKarambwanTick >= KARAMBWAN_COOLDOWN_TICKS;
        boolean canPotion = currentTick - lastPotionTick >= POTION_COOLDOWN_TICKS;

        ConsumableAction hardFood = canHardFood
                ? findBestItemSlot(inventoryItems, HARD_FOOD_RANK, ActionType.HARD_FOOD, "Eat", preferredFoodId)
                : null;
        ConsumableAction karambwan = canKarambwan
                ? findBestItemSlot(inventoryItems, KARAMBWAN_RANK, ActionType.KARAMBWAN, "Eat", -1)
                : null;
        ConsumableAction brew = (canPotion && useSaradominBrews)
                ? findBestItemSlot(inventoryItems, BREW_RANK, ActionType.SARADOMIN_BREW, "Drink", -1)
                : null;

        List<ConsumableAction> planned = new ArrayList<>(3);
        boolean potionUsedThisTick = false;

        // 1. Food & Brew Healing
        if (autoEatFood && currentHp > 0 && currentHp <= effectiveComboThreshold)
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
        else if (autoEatFood && currentHp > 0 && currentHp <= effectiveEatThreshold)
        {
            if (hardFood != null)
            {
                planned.add(hardFood);
            }
            else if (brew != null)
            {
                planned.add(brew);
                potionUsedThisTick = true;
            }
            else if (karambwan != null)
            {
                planned.add(karambwan);
            }
        }

        // 2. Prayer & Brew Stat Restore (only if potion slot wasn't spent on a brew this tick)
        if (!potionUsedThisTick && canPotion && autoRestorePrayer)
        {
            boolean rangedDrainedByBrew = useSaradominBrews
                    && realRanged > 0
                    && boostedRanged > 0
                    && boostedRanged < realRanged - 4
                    && currentHp > effectiveEatThreshold;
            boolean needsStatRestore = useSaradominBrews
                    && (brewSipsSinceRestore >= effectiveBrewLimit || rangedDrainedByBrew);
            boolean needsPrayer = currentPrayer >= 0
                    && currentPrayer < effectivePrayerThreshold
                    && (maxPrayer <= 0 || currentPrayer < maxPrayer);

            if (needsStatRestore || (needsPrayer && brewSipsSinceRestore > 0))
            {
                ConsumableAction statRestore = findBestItemSlot(
                        inventoryItems, STAT_RESTORE_RANK, ActionType.STAT_OR_PRAYER_RESTORE, "Drink", -1);
                if (statRestore != null)
                {
                    planned.add(statRestore);
                    potionUsedThisTick = true;
                }
            }

            if (!potionUsedThisTick && needsPrayer)
            {
                ConsumableAction prayerRestore = findBestItemSlot(
                        inventoryItems, PRAYER_RESTORE_RANK, ActionType.STAT_OR_PRAYER_RESTORE, "Drink", -1);
                if (prayerRestore != null)
                {
                    planned.add(prayerRestore);
                    potionUsedThisTick = true;
                }
            }
        }

        // 3. Anti-Venom / Poison cure (VarPlayerID.POISON > 0 when poisoned/envenomed, < 0 when immune)
        if (!potionUsedThisTick && canPotion && autoDrinkAntiVenom && poisonVarp > 0
                && currentHp > effectiveComboThreshold)
        {
            ConsumableAction antiVenom = findBestItemSlot(
                    inventoryItems, ANTIVENOM_RANK, ActionType.ANTI_VENOM, "Drink", -1);
            if (antiVenom != null)
            {
                planned.add(antiVenom);
            }
        }

        return planned;
    }

    /**
     * Plans and dispatches consumables for the current tick, updating internal cooldowns and brew counter.
     */
    public List<ConsumableAction> tryConsumeTick(
            boolean inActiveFight,
            boolean playerAlive,
            boolean uiBusy,
            Item[] inventoryItems,
            DoomConfig config,
            int currentHp,
            int currentPrayer,
            int maxPrayer,
            int boostedRanged,
            int realRanged,
            int poisonVarp,
            int currentTick,
            Consumer<ConsumableAction> liveDispatcher)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }
        int preferredFoodId = config.foodType() != null ? config.foodType().getItemId() : -1;
        List<ConsumableAction> actions = planTickActions(
                inActiveFight,
                playerAlive,
                uiBusy,
                inventoryItems,
                config.autoEatFood(),
                config.autoEatHpThreshold(),
                config.comboEatHpThreshold(),
                preferredFoodId,
                config.useSaradominBrews(),
                config.autoRestorePrayer(),
                config.autoRestorePrayerThreshold(),
                config.autoRestoreBrewSipCount(),
                config.autoDrinkAntiVenom(),
                currentHp,
                currentPrayer,
                maxPrayer,
                boostedRanged,
                realRanged,
                poisonVarp,
                currentTick,
                lastHardFoodTick,
                lastKarambwanTick,
                lastPotionTick,
                brewSipsSinceRestore
        );

        if (actions.isEmpty())
        {
            return actions;
        }

        Consumer<ConsumableAction> dispatcher = testDispatcher != null ? testDispatcher : liveDispatcher;
        if (dispatcher == null)
        {
            return Collections.emptyList();
        }

        for (ConsumableAction action : actions)
        {
            dispatcher.accept(action);
            switch (action.getType())
            {
                case HARD_FOOD:
                    lastHardFoodTick = currentTick;
                    break;
                case KARAMBWAN:
                    lastKarambwanTick = currentTick;
                    break;
                case SARADOMIN_BREW:
                    lastPotionTick = currentTick;
                    brewSipsSinceRestore++;
                    break;
                case STAT_OR_PRAYER_RESTORE:
                    lastPotionTick = currentTick;
                    brewSipsSinceRestore = 0;
                    break;
                case ANTI_VENOM:
                    lastPotionTick = currentTick;
                    break;
            }
        }
        return actions;
    }
}
