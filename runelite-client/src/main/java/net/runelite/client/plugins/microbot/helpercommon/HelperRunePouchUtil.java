package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.inventory.RunePouchType;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Shared inventory/equipment/Rune Pouch counting helpers for helper SupplyCalculators.
 * Uses VarbitID.RUNE_POUCH_TYPE_1..4, VarbitID.RUNE_POUCH_QUANTITY_1..4, and Runes.byVarbitId.
 */
public final class HelperRunePouchUtil
{
    public static final int[] RUNE_POUCH_TYPE_VARBITS = {
            VarbitID.RUNE_POUCH_TYPE_1,
            VarbitID.RUNE_POUCH_TYPE_2,
            VarbitID.RUNE_POUCH_TYPE_3,
            VarbitID.RUNE_POUCH_TYPE_4
    };

    public static final int[] RUNE_POUCH_QUANTITY_VARBITS = {
            VarbitID.RUNE_POUCH_QUANTITY_1,
            VarbitID.RUNE_POUCH_QUANTITY_2,
            VarbitID.RUNE_POUCH_QUANTITY_3,
            VarbitID.RUNE_POUCH_QUANTITY_4
    };

    private HelperRunePouchUtil()
    {
    }

    /**
     * Returns all valid Rune Pouch item IDs (standard, divine, and Trouver variants).
     */
    public static Set<Integer> getPouchItemIds()
    {
        Set<Integer> ids = new LinkedHashSet<>();
        for (int id : RunePouchType.getPouchIds())
        {
            ids.add(id);
        }
        return Collections.unmodifiableSet(ids);
    }

    /**
     * Returns true if any Rune Pouch variant is carried in inventory or equipment.
     */
    public static boolean hasRunePouch(ItemContainer inv, ItemContainer equip)
    {
        int[] pouchIds = RunePouchType.getPouchIds();
        return countItemsInContainer(inv, pouchIds) > 0 || countItemsInContainer(equip, pouchIds) > 0;
    }

    /**
     * Counts the total quantity of a single item ID in a container.
     */
    public static int countItemInContainer(ItemContainer container, int itemId)
    {
        if (container == null || container.getItems() == null)
        {
            return 0;
        }
        int count = 0;
        for (Item item : container.getItems())
        {
            if (item != null && item.getId() == itemId)
            {
                count += Math.max(1, item.getQuantity());
            }
        }
        return count;
    }

    /**
     * Counts the combined quantity of any matching item IDs in a container.
     */
    public static int countItemsInContainer(ItemContainer container, Collection<Integer> itemIds)
    {
        if (container == null || container.getItems() == null || itemIds == null || itemIds.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (Item item : container.getItems())
        {
            if (item != null && itemIds.contains(item.getId()))
            {
                count += Math.max(1, item.getQuantity());
            }
        }
        return count;
    }

    /**
     * Counts the combined quantity of any matching item IDs in a container.
     */
    public static int countItemsInContainer(ItemContainer container, int[] itemIds)
    {
        if (container == null || container.getItems() == null || itemIds == null || itemIds.length == 0)
        {
            return 0;
        }
        int count = 0;
        for (Item item : container.getItems())
        {
            if (item == null)
            {
                continue;
            }
            for (int targetId : itemIds)
            {
                if (item.getId() == targetId)
                {
                    count += Math.max(1, item.getQuantity());
                    break;
                }
            }
        }
        return count;
    }

    /**
     * Sums loose runes, combo runes (e.g. Lava/Dust/Steam), and Rune Pouch varbit slots
     * providing {@code targetRune}. Rune Pouch varbits are only counted when a pouch is carried.
     */
    public static int getRuneCountInPossession(
            Client client,
            ItemContainer inv,
            ItemContainer equip,
            Runes targetRune)
    {
        if (targetRune == null)
        {
            return 0;
        }

        int total = 0;
        if (inv != null)
        {
            total += countItemInContainer(inv, targetRune.getItemId());
            for (Runes combo : Runes.getComboRunes(targetRune))
            {
                total += countItemInContainer(inv, combo.getItemId());
            }
        }

        if (client != null && hasRunePouch(inv, equip))
        {
            for (int i = 0; i < RUNE_POUCH_TYPE_VARBITS.length; i++)
            {
                int runeVarbitVal = client.getVarbitValue(RUNE_POUCH_TYPE_VARBITS[i]);
                int amountVal = client.getVarbitValue(RUNE_POUCH_QUANTITY_VARBITS[i]);
                if (runeVarbitVal <= 0 || amountVal <= 0)
                {
                    continue;
                }
                Runes pouchRune = Runes.byVarbitId(runeVarbitVal);
                if (pouchRune != null && pouchRune.providesRune(targetRune))
                {
                    total += amountVal;
                }
            }
        }

        return total;
    }
}
