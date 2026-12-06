package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.misc.Rs2Food;

import java.awt.Shape;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Pure, stateless decision logic, verified GameVal ID sets, randomizers,
 * and hover geometry checks for the Ardy Knight Helper plugin.
 */
public final class ArdyKnightDecisionEngine
{
    public static final int COIN_POUCH_ITEM_ID = ItemID.PICKPOCKET_COIN_POUCH_KNIGHT;
    public static final int DODGY_NECKLACE_ITEM_ID = ItemID.DODGY_NECKLACE;
    public static final int STUNNED_SPOTANIM_ID = SpotanimID.STUNNED_THIEVING;
    public static final int SHADOW_VEIL_WIDGET_ID = InterfaceID.MagicSpellbook.SHADOW_VEIL;
    public static final int SHADOW_VEIL_REQUIRED_MAGIC = 47;

    public static final int MIN_CLICK_DELAY_FLOOR_MS = 120;
    public static final double DEFAULT_HESITATION_CHANCE = 0.04;
    public static final double MAX_RHYTHM_DRIFT_MS = 5.0;
    public static final long MIN_RELEASE_TO_PRESS_GAP_MS = 25L;
    public static final int EAT_DEBOUNCE_TICKS = 3;
    public static final int DODGY_EQUIP_DEBOUNCE_TICKS = 2;
    public static final int POUCH_OPEN_DEBOUNCE_TICKS = 2;
    public static final int SHADOW_VEIL_DEBOUNCE_TICKS = 4;

    public static final Set<Integer> KNIGHT_NPC_IDS = Set.of(
            NpcID.KNIGHT_OF_ARDOUGNE,
            NpcID.KNIGHT_OF_ARDOUGNE2,
            NpcID.KNIGHT_OF_ARDOUGNE_F,
            NpcID.KNIGHT_OF_ARDOUGNE_WEST_VIS,
            NpcID.KNIGHT_OF_ARDOUGNE_F_WEST_VIS
    );

    public static final List<Integer> ROGUE_OUTFIT_IDS = List.of(
            ItemID.ROGUESDEN_HELM,
            ItemID.ROGUESDEN_BODY,
            ItemID.ROGUESDEN_LEGS,
            ItemID.ROGUESDEN_GLOVES,
            ItemID.ROGUESDEN_BOOTS
    );

    public static final List<Integer> THIEVING_CAPE_AND_CLOAK_IDS = List.of(
            ItemID.SKILLCAPE_THIEVING,
            ItemID.SKILLCAPE_THIEVING_TRIMMED,
            ItemID.ARDY_CAPE_ELITE,
            ItemID.ARDY_CAPE_HARD,
            ItemID.ARDY_CAPE_MEDIUM,
            ItemID.ARDY_CAPE_EASY
    );

    public static final Set<Integer> HAZARDOUS_EAT_ITEM_IDS = Set.of(
            ItemID.ROCKCAKE,
            ItemID.HUNDRED_DWARF_HOT_ROCKCAKE,
            ItemID.HUNDRED_DWARF_COOL_ROCKCAKE,
            ItemID.DS2_ORB,
            ItemID.NIGHTSHADE,
            ItemID.STACKABLE_NIGHTSHADE,
            ItemID.TBWT_POORLY_COOKED_KARAMBWAN
    );

    public static final Set<Integer> EXTRA_EDIBLE_FOOD_IDS = Set.of(
            ItemID.ANGLERFISH,
            ItemID.PARTIAL_CAKE,
            ItemID.CAKE_SLICE,
            ItemID.PARTIAL_CHOCOLATE_CAKE,
            ItemID.CHOCOLATE_SLICE,
            ItemID.SUMMER_PIE,
            ItemID.HALF_SUMMER_PIE
    );

    public static final Set<Integer> ALL_KNOWN_FOOD_IDS;

    static
    {
        Set<Integer> ids = new LinkedHashSet<>(Rs2Food.getIds());
        ids.addAll(EXTRA_EDIBLE_FOOD_IDS);
        ALL_KNOWN_FOOD_IDS = Collections.unmodifiableSet(ids);
    }

    public enum PlannedAction
    {
        NONE,
        EAT_FOOD,
        EQUIP_DODGY,
        OPEN_COIN_POUCHES,
        CAST_SHADOW_VEIL,
        PICKPOCKET
    }

    private ArdyKnightDecisionEngine()
    {
    }

    /**
     * Returns true if the given NPC ID is a pickpocketable Knight of Ardougne.
     */
    public static boolean isKnightOfArdougne(int npcId, String npcName)
    {
        if (KNIGHT_NPC_IDS.contains(npcId))
        {
            return true;
        }
        return npcName != null && npcName.equalsIgnoreCase("Knight of Ardougne");
    }

    /**
     * Resolves the maximum Coin pouch stack limit based on Ardougne Diary tier.
     */
    public static int resolveMaxCoinPouches(boolean mediumDone, boolean hardDone, boolean eliteDone)
    {
        if (eliteDone)
        {
            return 140;
        }
        if (hardDone)
        {
            return 84;
        }
        if (mediumDone)
        {
            return 56;
        }
        return 28;
    }

    /**
     * Rolls the next randomized Coin pouch threshold within [minPercent, maxPercent] of maxCap.
     * Guarantees the threshold differs from {@code previousThreshold} whenever the range has 2+ values.
     */
    public static int rollNextPouchThreshold(
            int maxCap,
            int minPercent,
            int maxPercent,
            int previousThreshold,
            Random random)
    {
        int clampedCap = Math.max(1, maxCap);
        int lowPct = Math.max(1, Math.min(100, Math.min(minPercent, maxPercent)));
        int highPct = Math.max(lowPct, Math.min(100, Math.max(minPercent, maxPercent)));

        int minCount = Math.max(1, (int) Math.floor(clampedCap * (lowPct / 100.0)));
        int maxCount = Math.max(minCount, Math.min(clampedCap, (int) Math.round(clampedCap * (highPct / 100.0))));

        if (maxCount == minCount)
        {
            return minCount;
        }

        Random rng = random != null ? random : new Random();
        int span = (maxCount - minCount) + 1;
        int rolled = minCount + rng.nextInt(span);
        for (int attempt = 0; attempt < 6 && rolled == previousThreshold; attempt++)
        {
            rolled = minCount + rng.nextInt(span);
        }
        if (rolled == previousThreshold)
        {
            rolled = minCount + ((rolled - minCount + 1) % span);
        }
        return rolled;
    }

    /**
     * Rolls a human-like Gaussian click interval clamped to [max(120, minMs), maxMs].
     */
    public static int rollNextClickDelayMs(int minMs, int maxMs, Random random)
    {
        int low = Math.max(MIN_CLICK_DELAY_FLOOR_MS, Math.min(minMs, maxMs));
        int high = Math.max(low, Math.max(minMs, maxMs));
        if (low == high)
        {
            return low;
        }
        Random rng = random != null ? random : new Random();
        double mean = (low + high) / 2.0;
        double sigma = (high - low) / 4.0;
        int sample = (int) Math.round(mean + rng.nextGaussian() * sigma);
        return Math.max(low, Math.min(high, sample));
    }

    /**
     * Rolls the next inter-click interval matching the user's recorded human click rhythm,
     * including a target mean, standard deviation, subtle rhythm drift, and ~4% micro-hesitations.
     */
    public static int rollHumanClickDelayMs(
            int minMs,
            int maxMs,
            int targetMeanMs,
            int stdDevMs,
            boolean enableHesitations,
            double rhythmOffsetMs,
            Random random)
    {
        int low = Math.max(MIN_CLICK_DELAY_FLOOR_MS, Math.min(minMs, maxMs));
        int high = Math.max(low, Math.max(minMs, maxMs));
        Random rng = random != null ? random : new Random();
        int safeSd = Math.max(1, stdDevMs);

        if (enableHesitations && rng.nextDouble() < DEFAULT_HESITATION_CHANCE)
        {
            int hesMin = high + 20;
            int hesMax = high + 85;
            double hesMean = high + Math.max(40, safeSd * 5);
            double hesSd = Math.max(8.0, safeSd * 1.5);
            int sample = (int) Math.round(hesMean + rng.nextGaussian() * hesSd);
            return Math.max(hesMin, Math.min(hesMax, sample));
        }

        if (low == high)
        {
            return low;
        }

        double clampedMean = Math.max(low, Math.min(high, targetMeanMs + rhythmOffsetMs));
        int sample = (int) Math.round(clampedMean + rng.nextGaussian() * safeSd);
        return Math.max(low, Math.min(high, sample));
    }

    /**
     * Advances a mean-reverting AR(1) rhythm drift bounded within [-5.0, +5.0] ms.
     */
    public static double stepRhythmDriftMs(double currentOffsetMs, Random random)
    {
        Random rng = random != null ? random : new Random();
        double next = currentOffsetMs * 0.85 + rng.nextGaussian() * 1.5;
        return Math.max(-MAX_RHYTHM_DRIFT_MS, Math.min(MAX_RHYTHM_DRIFT_MS, next));
    }

    /**
     * Compensates for the press/release gesture duration so press-to-press intervals match
     * the target human inter-click interval while guaranteeing at least 25ms gap.
     */
    public static long computeNextPressWaitMs(int targetIntervalMs, long elapsedGestureMs)
    {
        return Math.max(MIN_RELEASE_TO_PRESS_GAP_MS, targetIntervalMs - Math.max(0L, elapsedGestureMs));
    }

    /**
     * Returns true when current HP percentage is strictly below {@code thresholdPercent}.
     */
    public static boolean isBelowHpThreshold(int currentHp, int maxHp, int thresholdPercent)
    {
        if (maxHp <= 0)
        {
            return false;
        }
        return (currentHp * 100.0 / maxHp) < thresholdPercent;
    }

    public static boolean shouldEatFood(
            boolean enabled,
            int currentHp,
            int maxHp,
            int thresholdPercent,
            boolean hasFood,
            int currentTick,
            int lastEatTick)
    {
        if (!enabled || !hasFood)
        {
            return false;
        }
        if (lastEatTick >= 0 && currentTick - lastEatTick < EAT_DEBOUNCE_TICKS)
        {
            return false;
        }
        return isBelowHpThreshold(currentHp, maxHp, thresholdPercent);
    }

    public static boolean shouldEquipDodgyNecklace(
            boolean enabled,
            boolean wearingDodgy,
            boolean hasDodgyInInv,
            int currentTick,
            int lastEquipTick)
    {
        if (!enabled || wearingDodgy || !hasDodgyInInv)
        {
            return false;
        }
        return lastEquipTick < 0 || currentTick - lastEquipTick >= DODGY_EQUIP_DEBOUNCE_TICKS;
    }

    public static boolean shouldOpenCoinPouches(
            boolean enabled,
            int pouchCount,
            int targetThreshold,
            int maxCap,
            int currentTick,
            int lastOpenTick)
    {
        if (!enabled || pouchCount <= 0)
        {
            return false;
        }
        if (lastOpenTick >= 0 && currentTick - lastOpenTick < POUCH_OPEN_DEBOUNCE_TICKS)
        {
            return false;
        }
        int effectiveTarget = Math.max(1, targetThreshold);
        return pouchCount >= effectiveTarget || pouchCount >= Math.max(1, maxCap);
    }

    public static boolean shouldCastShadowVeil(
            boolean enabled,
            int spellbookVarbit,
            int boostedMagicLevel,
            boolean veilActive,
            boolean veilOnCooldown,
            boolean recastOnCooldown,
            boolean hasRunes,
            int currentTick,
            int lastCastTick,
            int chatCooldownUntilTick)
    {
        if (!enabled || spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue())
        {
            return false;
        }
        if (boostedMagicLevel < SHADOW_VEIL_REQUIRED_MAGIC || veilOnCooldown || !hasRunes)
        {
            return false;
        }
        if (currentTick < chatCooldownUntilTick)
        {
            return false;
        }
        if (lastCastTick >= 0 && currentTick - lastCastTick < SHADOW_VEIL_DEBOUNCE_TICKS)
        {
            return false;
        }
        return recastOnCooldown || !veilActive;
    }

    /**
     * Identifies whether an inventory item is safe edible food (including partial cakes/pies,
     * Rs2Food entries, and generic "Eat" items while excluding damaging items like Rock cake).
     */
    public static boolean isEdibleFoodItem(int itemId, String[] widgetActions, String[] compositionActions)
    {
        if (itemId <= 0 || HAZARDOUS_EAT_ITEM_IDS.contains(itemId))
        {
            return false;
        }
        if (ALL_KNOWN_FOOD_IDS.contains(itemId))
        {
            return true;
        }
        return containsActionIgnoreCase(widgetActions, "Eat")
                || containsActionIgnoreCase(compositionActions, "Eat");
    }

    /**
     * Resolves the inventory click option ("Drink" for Jug of wine, "Eat" otherwise).
     */
    public static String resolveFoodAction(int itemId, String[] widgetActions, String[] compositionActions)
    {
        if (itemId == ItemID.JUG_WINE)
        {
            return "Drink";
        }
        if (!containsActionIgnoreCase(widgetActions, "Eat")
                && !containsActionIgnoreCase(compositionActions, "Eat")
                && (containsActionIgnoreCase(widgetActions, "Drink")
                || containsActionIgnoreCase(compositionActions, "Drink")))
        {
            return "Drink";
        }
        return "Eat";
    }

    private static boolean containsActionIgnoreCase(String[] actions, String target)
    {
        if (actions == null || target == null)
        {
            return false;
        }
        for (String action : actions)
        {
            if (action != null && stripTags(action).equalsIgnoreCase(target))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves the CC_OP identifier for an inventory item on InterfaceID.Inventory.ITEMS.
     * Widget actions map to idx + 1; 5-slot ItemComposition actions map to idx + 2.
     */
    public static int resolveInventoryCcOpIdentifier(
            String[] widgetActions,
            String[] compositionActions,
            String targetAction,
            int defaultIdentifier)
    {
        if (targetAction != null)
        {
            if (widgetActions != null)
            {
                for (int i = 0; i < widgetActions.length; i++)
                {
                    String action = widgetActions[i];
                    if (action != null && stripTags(action).equalsIgnoreCase(targetAction))
                    {
                        return i + 1;
                    }
                }
            }
            if (compositionActions != null)
            {
                for (int i = 0; i < compositionActions.length; i++)
                {
                    String action = compositionActions[i];
                    if (action != null && stripTags(action).equalsIgnoreCase(targetAction))
                    {
                        return i + 2;
                    }
                }
            }
        }
        return defaultIdentifier;
    }

    /**
     * Maps an NPC's option array index (0..4) to its RuneLite MenuAction.
     */
    public static MenuAction resolveNpcMenuAction(String[] npcActions, String targetAction)
    {
        if (npcActions != null && targetAction != null)
        {
            for (int i = 0; i < npcActions.length; i++)
            {
                String action = npcActions[i];
                if (action != null && stripTags(action).equalsIgnoreCase(targetAction))
                {
                    switch (i)
                    {
                        case 0:
                            return MenuAction.NPC_FIRST_OPTION;
                        case 1:
                            return MenuAction.NPC_SECOND_OPTION;
                        case 2:
                            return MenuAction.NPC_THIRD_OPTION;
                        case 3:
                            return MenuAction.NPC_FOURTH_OPTION;
                        case 4:
                            return MenuAction.NPC_FIFTH_OPTION;
                        default:
                            break;
                    }
                }
            }
        }
        return MenuAction.NPC_THIRD_OPTION;
    }

    /**
     * Checks whether the real cursor point hovers over the Knight's hull (with optional padding)
     * or over its 1x1 ground tile polygon.
     */
    public static boolean isPointOverKnight(
            Point mouseCanvasPoint,
            Shape convexHull,
            Shape tilePoly,
            boolean includeTileArea,
            int paddingPx)
    {
        if (mouseCanvasPoint == null)
        {
            return false;
        }
        int x = mouseCanvasPoint.getX();
        int y = mouseCanvasPoint.getY();
        if (x < 0 || y < 0)
        {
            return false;
        }
        if (convexHull != null)
        {
            if (convexHull.contains(x, y))
            {
                return true;
            }
            if (paddingPx > 0 && convexHull.intersects(x - paddingPx, y - paddingPx, paddingPx * 2 + 1, paddingPx * 2 + 1))
            {
                return true;
            }
        }
        return includeTileArea && tilePoly != null && tilePoly.contains(x, y);
    }

    /**
     * Resolves the highest-priority action while hovering over a Knight of Ardougne.
     */
    public static PlannedAction resolvePriorityAction(
            boolean hoverActive,
            boolean shouldEat,
            boolean shouldEquipDodgy,
            boolean shouldOpenPouches,
            boolean shouldCastShadowVeil,
            boolean enableAutoClick,
            boolean pauseWhileStunned,
            boolean stunned,
            boolean outOfFoodStopActive,
            int pouchCount,
            int maxPouchCap)
    {
        if (!hoverActive)
        {
            return PlannedAction.NONE;
        }
        if (shouldEat)
        {
            return PlannedAction.EAT_FOOD;
        }
        if (shouldEquipDodgy)
        {
            return PlannedAction.EQUIP_DODGY;
        }
        if (shouldOpenPouches)
        {
            return PlannedAction.OPEN_COIN_POUCHES;
        }
        if (shouldCastShadowVeil)
        {
            return PlannedAction.CAST_SHADOW_VEIL;
        }
        if (!enableAutoClick || (pauseWhileStunned && stunned) || outOfFoodStopActive)
        {
            return PlannedAction.NONE;
        }
        if (pouchCount >= Math.max(1, maxPouchCap))
        {
            return PlannedAction.NONE;
        }
        return PlannedAction.PICKPOCKET;
    }

    private static String stripTags(String text)
    {
        return text.replaceAll("<[^>]*>", "").trim();
    }
}
