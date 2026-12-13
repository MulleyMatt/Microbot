package net.runelite.client.plugins.microbot.cox;

import lombok.Builder;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Pure decision engine and client-thread-safe {@code CC_OP} dispatcher for auto-eating food,
 * sipping Xeric's aid / Saradomin brew, brew-to-restore pairing, Revitalisation / Prayer restore,
 * Overload (>= 56 HP safety guard), Prayer enhance, Poison cure, and Stamina in Chambers of Xeric.
 */
public final class CoxConsumableManager
{
    public static final int EAT_COOLDOWN_TICKS = 3;
    public static final int DRINK_COOLDOWN_TICKS = 3;
    public static final int STAT_DRAIN_RESTORE_THRESHOLD = 3;
    public static final int OVERLOAD_MIN_SAFE_HP = 56;

    public enum ConsumeKind
    {
        EAT_SOLID,
        EAT_KARAMBWAN_COMBO,
        DRINK_HEAL_POTION,
        DRINK_RESTORE_FOR_STATS,
        DRINK_PRAYER,
        DRINK_POISON_CURE,
        DRINK_OVERLOAD,
        DRINK_PRAYER_ENHANCE,
        DRINK_STAMINA
    }

    @Value
    @Builder
    public static class ConsumableInput
    {
        boolean alive;
        boolean inRaid;
        boolean inCombatRoom;
        boolean inOlmRoom;
        boolean combatActive;
        boolean blockingUiOpen;
        int currentHp;
        int maxHp;
        int prayerPoints;
        int maxPrayerPoints;
        int maxCombatStatDrain;
        int overloadTimerValue;
        int prayerEnhanceTimerValue;
        int poisonValue;
        boolean staminaActive;
        int runEnergy;
        int currentTick;
        boolean autoEatFood;
        int eatAtHpPercent;
        int criticalHpPercent;
        boolean preferBrewsAtOlm;
        boolean autoDrinkPrayer;
        int drinkPrayerAtPoints;
        boolean autoBrewRestorePairing;
        int brewSipsPerRestore;
        boolean autoDrinkOverload;
        boolean autoDrinkPrayerEnhance;
        boolean autoCurePoison;
        boolean autoDrinkStamina;
        int drinkStaminaAtEnergy;
        List<CoxGearSwitcher.InventoryItemSnapshot> inventory;
    }

    @Value
    public static class ConsumeAction
    {
        ConsumeKind kind;
        int slot;
        int itemId;
        String itemName;
        String option;
        int identifier;
    }

    @Value
    public static class ConsumePlan
    {
        List<ConsumeAction> actions;

        public boolean isEmpty()
        {
            return actions == null || actions.isEmpty();
        }
    }

    @Getter
    private int lastEatTick = Integer.MIN_VALUE;
    @Getter
    private int lastDrinkTick = Integer.MIN_VALUE;
    @Getter
    private int brewSipsSinceRestore = 0;

    private Consumer<ConsumeAction> testDispatcher;

    public void setDispatcherForTest(Consumer<ConsumeAction> testDispatcher)
    {
        this.testDispatcher = testDispatcher;
    }

    public void reset()
    {
        lastEatTick = Integer.MIN_VALUE;
        lastDrinkTick = Integer.MIN_VALUE;
        brewSipsSinceRestore = 0;
    }

    public ConsumePlan planNextAction(ConsumableInput input)
    {
        return planNextAction(input, lastEatTick, lastDrinkTick, brewSipsSinceRestore);
    }

    public static ConsumePlan planNextAction(
            ConsumableInput input,
            int lastEatTick,
            int lastDrinkTick,
            int brewSipsSinceRestore)
    {
        if (input == null
                || !input.isAlive()
                || !input.isInRaid()
                || input.isBlockingUiOpen()
                || input.getMaxHp() <= 0
                || input.getInventory() == null
                || input.getInventory().isEmpty())
        {
            return new ConsumePlan(Collections.emptyList());
        }

        boolean canEat = lastEatTick == Integer.MIN_VALUE
                || (input.getCurrentTick() - lastEatTick) >= EAT_COOLDOWN_TICKS;
        boolean canDrink = lastDrinkTick == Integer.MIN_VALUE
                || (input.getCurrentTick() - lastDrinkTick) >= DRINK_COOLDOWN_TICKS;

        int hpPercent = (int) Math.round((input.getCurrentHp() * 100.0) / input.getMaxHp());

        // 1. Critical HP: Solid food (+ optional Karambwan combo) or emergency Aid/Brew
        if (input.isAutoEatFood() && hpPercent <= input.getCriticalHpPercent())
        {
            if (canEat)
            {
                CoxGearSwitcher.InventoryItemSnapshot food = findSolidFood(input.getInventory());
                if (food != null)
                {
                    List<ConsumeAction> actions = new ArrayList<>(2);
                    ConsumeAction eatAction = buildConsumeAction(ConsumeKind.EAT_SOLID, food, "Eat", 2);
                    if (eatAction != null)
                    {
                        actions.add(eatAction);
                        CoxGearSwitcher.InventoryItemSnapshot karambwan = findByExactId(
                                input.getInventory(), CoxConstants.ITEM_KARAMBWAN);
                        if (karambwan != null && karambwan.getSlot() != food.getSlot())
                        {
                            ConsumeAction combo = buildConsumeAction(
                                    ConsumeKind.EAT_KARAMBWAN_COMBO, karambwan, "Eat", 2);
                            if (combo != null)
                            {
                                actions.add(combo);
                            }
                        }
                        return new ConsumePlan(actions);
                    }
                }
            }
            if (canDrink)
            {
                CoxGearSwitcher.InventoryItemSnapshot healPot = findHealingPotion(input.getInventory());
                if (healPot != null)
                {
                    ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_HEAL_POTION, healPot, "Drink", 2);
                    if (action != null)
                    {
                        return new ConsumePlan(Collections.singletonList(action));
                    }
                }
            }
        }

        // 2. Normal HP healing: prefer Xeric's Aid / Brew at Olm if configured, else solid food first
        if (input.isAutoEatFood() && hpPercent <= input.getEatAtHpPercent())
        {
            boolean brewFirst = input.isPreferBrewsAtOlm() && input.isInOlmRoom();
            if (brewFirst)
            {
                if (canDrink)
                {
                    CoxGearSwitcher.InventoryItemSnapshot healPot = findHealingPotion(input.getInventory());
                    if (healPot != null)
                    {
                        ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_HEAL_POTION, healPot, "Drink", 2);
                        if (action != null)
                        {
                            return new ConsumePlan(Collections.singletonList(action));
                        }
                    }
                }
                if (canEat)
                {
                    CoxGearSwitcher.InventoryItemSnapshot food = findSolidFood(input.getInventory());
                    if (food != null)
                    {
                        ConsumeAction action = buildConsumeAction(ConsumeKind.EAT_SOLID, food, "Eat", 2);
                        if (action != null)
                        {
                            return new ConsumePlan(Collections.singletonList(action));
                        }
                    }
                }
            }
            else
            {
                if (canEat)
                {
                    CoxGearSwitcher.InventoryItemSnapshot food = findSolidFood(input.getInventory());
                    if (food != null)
                    {
                        ConsumeAction action = buildConsumeAction(ConsumeKind.EAT_SOLID, food, "Eat", 2);
                        if (action != null)
                        {
                            return new ConsumePlan(Collections.singletonList(action));
                        }
                    }
                }
                if (canDrink)
                {
                    CoxGearSwitcher.InventoryItemSnapshot healPot = findHealingPotion(input.getInventory());
                    if (healPot != null)
                    {
                        ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_HEAL_POTION, healPot, "Drink", 2);
                        if (action != null)
                        {
                            return new ConsumePlan(Collections.singletonList(action));
                        }
                    }
                }
            }
        }

        // 3. Brew-to-Restore pairing (or drained combat stats when Overload is inactive)
        boolean needsStatRestore = input.isAutoBrewRestorePairing()
                && (brewSipsSinceRestore >= Math.max(1, input.getBrewSipsPerRestore())
                || (brewSipsSinceRestore > 0
                && input.getOverloadTimerValue() <= 0
                && input.getMaxCombatStatDrain() >= STAT_DRAIN_RESTORE_THRESHOLD));
        if (needsStatRestore && canDrink)
        {
            CoxGearSwitcher.InventoryItemSnapshot restore = findStatRestore(input.getInventory());
            if (restore != null)
            {
                ConsumeAction action = buildConsumeAction(
                        ConsumeKind.DRINK_RESTORE_FOR_STATS, restore, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 4. Prayer restoration
        if (input.isAutoDrinkPrayer()
                && canDrink
                && input.getPrayerPoints() <= input.getDrinkPrayerAtPoints())
        {
            CoxGearSwitcher.InventoryItemSnapshot prayerPot = findPrayerRestore(input.getInventory());
            if (prayerPot != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_PRAYER, prayerPot, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 5. Poison / Venom cure
        if (input.isAutoCurePoison() && canDrink && input.getPoisonValue() > 0)
        {
            CoxGearSwitcher.InventoryItemSnapshot cure = findPoisonCure(input.getInventory());
            if (cure != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_POISON_CURE, cure, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 6. Overload re-pot inside combat rooms / Olm when expired and HP >= 56
        boolean combatScope = input.isInOlmRoom() || (input.isInCombatRoom() && input.isCombatActive());
        if (input.isAutoDrinkOverload()
                && combatScope
                && canDrink
                && input.getOverloadTimerValue() <= 0
                && input.getCurrentHp() >= OVERLOAD_MIN_SAFE_HP)
        {
            CoxGearSwitcher.InventoryItemSnapshot overload = findFirstInOrder(
                    input.getInventory(), CoxConstants.OVERLOAD_LOW_TO_HIGH_IDS);
            if (overload != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_OVERLOAD, overload, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 7. Prayer enhance re-pot inside combat rooms / Olm when expired
        if (input.isAutoDrinkPrayerEnhance()
                && combatScope
                && canDrink
                && input.getPrayerEnhanceTimerValue() <= 0)
        {
            CoxGearSwitcher.InventoryItemSnapshot enhance = findFirstInOrder(
                    input.getInventory(), CoxConstants.PRAYER_ENHANCE_LOW_TO_HIGH_IDS);
            if (enhance != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_PRAYER_ENHANCE, enhance, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 8. Stamina potion when buff inactive and run energy below threshold
        if (input.isAutoDrinkStamina()
                && canDrink
                && !input.isStaminaActive()
                && input.getRunEnergy() <= input.getDrinkStaminaAtEnergy())
        {
            CoxGearSwitcher.InventoryItemSnapshot stamina = findFirstInOrder(
                    input.getInventory(), CoxConstants.STAMINA_LOW_TO_HIGH_IDS);
            if (stamina != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_STAMINA, stamina, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        return new ConsumePlan(Collections.emptyList());
    }

    public boolean tryExecute(
            Client client,
            HelperClientInvoker clientInvoker,
            ConsumableInput input)
    {
        ConsumePlan plan = planNextAction(input);
        if (plan.isEmpty())
        {
            return false;
        }

        for (ConsumeAction action : plan.getActions())
        {
            if (testDispatcher != null)
            {
                testDispatcher.accept(action);
            }
            else if (clientInvoker != null)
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
        return true;
    }

    public void recordExecutedAction(ConsumeAction action, int tick)
    {
        if (action == null)
        {
            return;
        }
        switch (action.getKind())
        {
            case EAT_SOLID:
            case EAT_KARAMBWAN_COMBO:
                lastEatTick = tick;
                break;
            case DRINK_HEAL_POTION:
                lastDrinkTick = tick;
                brewSipsSinceRestore++;
                break;
            case DRINK_RESTORE_FOR_STATS:
            case DRINK_PRAYER:
                lastDrinkTick = tick;
                brewSipsSinceRestore = 0;
                break;
            case DRINK_POISON_CURE:
            case DRINK_OVERLOAD:
            case DRINK_PRAYER_ENHANCE:
            case DRINK_STAMINA:
                lastDrinkTick = tick;
                break;
            default:
                break;
        }
    }

    private static ConsumeAction buildConsumeAction(
            ConsumeKind kind,
            CoxGearSwitcher.InventoryItemSnapshot item,
            String preferredOption,
            int defaultIdentifier)
    {
        if (item == null || item.getSlot() < 0 || item.getItemId() <= 0 || item.isNoted())
        {
            return null;
        }
        int id = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                item.getWidgetActions(),
                item.getCompositionActions(),
                preferredOption,
                defaultIdentifier
        );
        return new ConsumeAction(
                kind,
                item.getSlot(),
                item.getItemId(),
                item.getItemName() != null ? item.getItemName() : "",
                preferredOption,
                id
        );
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findFirstInOrder(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory,
            int[] orderedIds)
    {
        for (int targetId : orderedIds)
        {
            CoxGearSwitcher.InventoryItemSnapshot match = findByExactId(inventory, targetId);
            if (match != null)
            {
                return match;
            }
        }
        return null;
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findByExactId(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory,
            int targetId)
    {
        for (CoxGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item != null && !item.isNoted() && item.getItemId() == targetId)
            {
                return item;
            }
        }
        return null;
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findSolidFood(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory)
    {
        for (CoxGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item != null && !item.isNoted() && CoxConstants.SOLID_FOOD_IDS.contains(item.getItemId()))
            {
                return item;
            }
        }
        return findByExactId(inventory, CoxConstants.ITEM_KARAMBWAN);
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findHealingPotion(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory)
    {
        CoxGearSwitcher.InventoryItemSnapshot aid = findFirstInOrder(
                inventory, CoxConstants.XERICS_AID_LOW_TO_HIGH_IDS);
        if (aid != null)
        {
            return aid;
        }
        return findFirstInOrder(inventory, CoxConstants.SARADOMIN_BREW_LOW_TO_HIGH_IDS);
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findStatRestore(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory)
    {
        CoxGearSwitcher.InventoryItemSnapshot rev = findFirstInOrder(
                inventory, CoxConstants.REVITALISATION_LOW_TO_HIGH_IDS);
        if (rev != null)
        {
            return rev;
        }
        CoxGearSwitcher.InventoryItemSnapshot restore = findFirstInOrder(
                inventory, CoxConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS);
        if (restore != null)
        {
            return restore;
        }
        return findFirstInOrder(inventory, CoxConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS);
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findPrayerRestore(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory)
    {
        CoxGearSwitcher.InventoryItemSnapshot rev = findFirstInOrder(
                inventory, CoxConstants.REVITALISATION_LOW_TO_HIGH_IDS);
        if (rev != null)
        {
            return rev;
        }
        CoxGearSwitcher.InventoryItemSnapshot ppot = findFirstInOrder(
                inventory, CoxConstants.PRAYER_POTION_LOW_TO_HIGH_IDS);
        if (ppot != null)
        {
            return ppot;
        }
        CoxGearSwitcher.InventoryItemSnapshot restore = findFirstInOrder(
                inventory, CoxConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS);
        if (restore != null)
        {
            return restore;
        }
        return findFirstInOrder(inventory, CoxConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS);
    }

    private static CoxGearSwitcher.InventoryItemSnapshot findPoisonCure(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory)
    {
        CoxGearSwitcher.InventoryItemSnapshot sanfew = findFirstInOrder(
                inventory, CoxConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS);
        if (sanfew != null)
        {
            return sanfew;
        }
        CoxGearSwitcher.InventoryItemSnapshot ext = findFirstInOrder(
                inventory, CoxConstants.EXTENDED_ANTIVENOM_LOW_TO_HIGH_IDS);
        if (ext != null)
        {
            return ext;
        }
        CoxGearSwitcher.InventoryItemSnapshot venom = findFirstInOrder(
                inventory, CoxConstants.ANTIVENOM_PLUS_LOW_TO_HIGH_IDS);
        if (venom != null)
        {
            return venom;
        }
        CoxGearSwitcher.InventoryItemSnapshot antidote = findFirstInOrder(
                inventory, CoxConstants.ANTIDOTE_PP_LOW_TO_HIGH_IDS);
        if (antidote != null)
        {
            return antidote;
        }
        return findFirstInOrder(inventory, CoxConstants.SUPERANTIPOISON_LOW_TO_HIGH_IDS);
    }
}
