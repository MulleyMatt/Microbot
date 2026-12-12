package net.runelite.client.plugins.microbot.toa;

import lombok.Builder;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Pure decision engine and client-thread-safe {@code CC_OP} dispatcher for auto-eating food,
 * drinking prayer potions/Tears of Elidinis, brew-to-restore pairing, panic Ambrosia, and
 * crushing Smelling Salts inside Tombs of Amascut.
 */
public final class ToaConsumableManager
{
    public static final int EAT_COOLDOWN_TICKS = 3;
    public static final int DRINK_COOLDOWN_TICKS = 3;
    public static final int STAT_DRAIN_RESTORE_THRESHOLD = 3;

    public enum ConsumeKind
    {
        EAT_SOLID,
        EAT_KARAMBWAN_COMBO,
        DRINK_AMBROSIA,
        DRINK_HEAL_POTION,
        DRINK_RESTORE_FOR_STATS,
        DRINK_PRAYER,
        CRUSH_SALTS
    }

    @Value
    @Builder
    public static class ConsumableInput
    {
        boolean alive;
        boolean inRaid;
        boolean inBossRoom;
        boolean blockingUiOpen;
        int currentHp;
        int maxHp;
        int prayerPoints;
        int maxPrayerPoints;
        int maxCombatStatDrain;
        int saltsTimerValue;
        int currentTick;
        boolean autoEatFood;
        int eatAtHpPercent;
        boolean usePanicAmbrosia;
        int panicAmbrosiaHpPercent;
        boolean autoDrinkPrayer;
        int drinkPrayerAtPoints;
        boolean autoBrewRestorePairing;
        int brewSipsPerRestore;
        boolean autoCrushSmellingSalts;
        boolean onADiet;
        boolean dehydration;
        List<ToaGearSwitcher.InventoryItemSnapshot> inventory;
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
    @Getter
    private boolean autoDetectedOnADiet = false;
    @Getter
    private boolean autoDetectedDehydration = false;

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
        autoDetectedOnADiet = false;
        autoDetectedDehydration = false;
    }

    public void onChatMessage(String rawMessage)
    {
        if (rawMessage == null || rawMessage.isEmpty())
        {
            return;
        }
        String clean = Text.removeTags(rawMessage).toLowerCase(Locale.ROOT);
        if (clean.contains("you cannot eat food") || clean.contains("on a diet"))
        {
            autoDetectedOnADiet = true;
        }
        if (clean.contains("you cannot drink") || clean.contains("dehydration"))
        {
            autoDetectedDehydration = true;
        }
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

        // 1. Panic Ambrosia if below critical threshold and potions allowed
        if (input.isAutoEatFood()
                && input.isUsePanicAmbrosia()
                && !input.isDehydration()
                && canDrink
                && hpPercent <= input.getPanicAmbrosiaHpPercent())
        {
            ToaGearSwitcher.InventoryItemSnapshot ambrosia = findFirstInOrder(
                    input.getInventory(), ToaConstants.AMBROSIA_IDS);
            if (ambrosia != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_AMBROSIA, ambrosia, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 2. Normal HP healing: Solid food (with optional Karambwan combo) or Nectar/Brew
        if (input.isAutoEatFood() && hpPercent <= input.getEatAtHpPercent())
        {
            if (!input.isOnADiet() && canEat)
            {
                ToaGearSwitcher.InventoryItemSnapshot food = findSolidFood(input.getInventory());
                if (food != null)
                {
                    List<ConsumeAction> actions = new ArrayList<>(2);
                    ConsumeAction eatAction = buildConsumeAction(ConsumeKind.EAT_SOLID, food, "Eat", 2);
                    if (eatAction != null)
                    {
                        actions.add(eatAction);
                        if (input.isUsePanicAmbrosia() && hpPercent <= input.getPanicAmbrosiaHpPercent())
                        {
                            ToaGearSwitcher.InventoryItemSnapshot karambwan = findByExactId(
                                    input.getInventory(), ToaConstants.ITEM_KARAMBWAN);
                            if (karambwan != null && karambwan.getSlot() != food.getSlot())
                            {
                                ConsumeAction combo = buildConsumeAction(
                                        ConsumeKind.EAT_KARAMBWAN_COMBO, karambwan, "Eat", 2);
                                if (combo != null)
                                {
                                    actions.add(combo);
                                }
                            }
                        }
                        return new ConsumePlan(actions);
                    }
                }
            }

            if (!input.isDehydration() && canDrink)
            {
                ToaGearSwitcher.InventoryItemSnapshot potionHeal = findFirstInOrder(
                        input.getInventory(), ToaConstants.NECTAR_IDS);
                if (potionHeal == null)
                {
                    potionHeal = findFirstInOrder(
                            input.getInventory(), ToaConstants.SARADOMIN_BREW_LOW_TO_HIGH_IDS);
                }
                if (potionHeal != null)
                {
                    ConsumeAction action = buildConsumeAction(
                            ConsumeKind.DRINK_HEAL_POTION, potionHeal, "Drink", 2);
                    if (action != null)
                    {
                        return new ConsumePlan(Collections.singletonList(action));
                    }
                }
            }
        }

        // 3. Brew-to-Restore pairing (or drained combat stats when salts are inactive)
        boolean needsStatRestore = input.isAutoBrewRestorePairing()
                && !input.isDehydration()
                && (brewSipsSinceRestore >= Math.max(1, input.getBrewSipsPerRestore())
                || (brewSipsSinceRestore > 0
                && input.getSaltsTimerValue() <= 0
                && input.getMaxCombatStatDrain() >= STAT_DRAIN_RESTORE_THRESHOLD));
        if (needsStatRestore && canDrink)
        {
            ToaGearSwitcher.InventoryItemSnapshot restore = findStatRestore(input.getInventory());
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
                && !input.isDehydration()
                && canDrink
                && input.getPrayerPoints() <= input.getDrinkPrayerAtPoints())
        {
            ToaGearSwitcher.InventoryItemSnapshot prayerPot = findPrayerRestore(input.getInventory());
            if (prayerPot != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.DRINK_PRAYER, prayerPot, "Drink", 2);
                if (action != null)
                {
                    return new ConsumePlan(Collections.singletonList(action));
                }
            }
        }

        // 5. Auto-crush Smelling Salts inside boss rooms when timer is down
        if (input.isAutoCrushSmellingSalts()
                && input.isInBossRoom()
                && !input.isDehydration()
                && canDrink
                && input.getSaltsTimerValue() <= 0)
        {
            ToaGearSwitcher.InventoryItemSnapshot salts = findFirstInOrder(
                    input.getInventory(), ToaConstants.SMELLING_SALTS_IDS);
            if (salts != null)
            {
                ConsumeAction action = buildConsumeAction(ConsumeKind.CRUSH_SALTS, salts, "Crush", 2);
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

            switch (action.getKind())
            {
                case EAT_SOLID:
                case EAT_KARAMBWAN_COMBO:
                    lastEatTick = input.getCurrentTick();
                    break;
                case DRINK_AMBROSIA:
                    lastDrinkTick = input.getCurrentTick();
                    brewSipsSinceRestore = 0;
                    break;
                case DRINK_HEAL_POTION:
                    lastDrinkTick = input.getCurrentTick();
                    brewSipsSinceRestore++;
                    break;
                case DRINK_RESTORE_FOR_STATS:
                case DRINK_PRAYER:
                    lastDrinkTick = input.getCurrentTick();
                    brewSipsSinceRestore = 0;
                    break;
                case CRUSH_SALTS:
                    lastDrinkTick = input.getCurrentTick();
                    break;
                default:
                    break;
            }
        }
        return true;
    }

    private static ConsumeAction buildConsumeAction(
            ConsumeKind kind,
            ToaGearSwitcher.InventoryItemSnapshot item,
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

    private static ToaGearSwitcher.InventoryItemSnapshot findFirstInOrder(
            List<ToaGearSwitcher.InventoryItemSnapshot> inventory,
            int[] orderedIds)
    {
        for (int targetId : orderedIds)
        {
            ToaGearSwitcher.InventoryItemSnapshot match = findByExactId(inventory, targetId);
            if (match != null)
            {
                return match;
            }
        }
        return null;
    }

    private static ToaGearSwitcher.InventoryItemSnapshot findByExactId(
            List<ToaGearSwitcher.InventoryItemSnapshot> inventory,
            int targetId)
    {
        for (ToaGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item != null && !item.isNoted() && item.getItemId() == targetId)
            {
                return item;
            }
        }
        return null;
    }

    private static ToaGearSwitcher.InventoryItemSnapshot findSolidFood(
            List<ToaGearSwitcher.InventoryItemSnapshot> inventory)
    {
        // Prefer Honey Locust / Angler / Manta / Dark crab / Shark / etc., saving Karambwan for combo-eat if paired
        for (ToaGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item != null && !item.isNoted() && ToaConstants.SOLID_FOOD_IDS.contains(item.getItemId()))
            {
                return item;
            }
        }
        return findByExactId(inventory, ToaConstants.ITEM_KARAMBWAN);
    }

    private static ToaGearSwitcher.InventoryItemSnapshot findStatRestore(
            List<ToaGearSwitcher.InventoryItemSnapshot> inventory)
    {
        ToaGearSwitcher.InventoryItemSnapshot tears = findFirstInOrder(
                inventory, ToaConstants.TEARS_OF_ELIDINIS_IDS);
        if (tears != null)
        {
            return tears;
        }
        ToaGearSwitcher.InventoryItemSnapshot restore = findFirstInOrder(
                inventory, ToaConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS);
        if (restore != null)
        {
            return restore;
        }
        return findFirstInOrder(inventory, ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS);
    }

    private static ToaGearSwitcher.InventoryItemSnapshot findPrayerRestore(
            List<ToaGearSwitcher.InventoryItemSnapshot> inventory)
    {
        ToaGearSwitcher.InventoryItemSnapshot tears = findFirstInOrder(
                inventory, ToaConstants.TEARS_OF_ELIDINIS_IDS);
        if (tears != null)
        {
            return tears;
        }
        ToaGearSwitcher.InventoryItemSnapshot ppot = findFirstInOrder(
                inventory, ToaConstants.PRAYER_POTION_LOW_TO_HIGH_IDS);
        if (ppot != null)
        {
            return ppot;
        }
        ToaGearSwitcher.InventoryItemSnapshot restore = findFirstInOrder(
                inventory, ToaConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS);
        if (restore != null)
        {
            return restore;
        }
        return findFirstInOrder(inventory, ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS);
    }
}
