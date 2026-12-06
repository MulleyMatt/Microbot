package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Calculates missing Ardy Knight thieving supplies across Inventory, Equipment,
 * Rune Pouch, and cached Bank snapshots for the 1-click Bank and GE filters.
 */
@Singleton
public class ArdyKnightSupplyCalculator
{
    public static final int SHADOW_VEIL_RUNES_PER_CAST = 5;

    private final Client client;
    private final ArdyKnightConfig config;

    @Inject
    public ArdyKnightSupplyCalculator(Client client, ArdyKnightConfig config)
    {
        this.client = client;
        this.config = config;
    }

    /**
     * Returns item IDs missing from Inventory, Equipment, and Rune Pouch for the Bank filter.
     */
    public Set<Integer> getMissingBankItemIds()
    {
        if (client == null)
        {
            return java.util.Collections.emptySet();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        return getMissingBankItemIds(client, inv, equip);
    }

    /**
     * Pure testable overload calculating missing Bank item IDs from explicit containers.
     */
    public Set<Integer> getMissingBankItemIds(Client clientRef, ItemContainer inv, ItemContainer equip)
    {
        Set<Integer> missing = new LinkedHashSet<>();

        int targetDodgy = Math.max(0, config.targetDodgyNecklaceCount());
        if (targetDodgy > 0)
        {
            int ownedDodgy = HelperRunePouchUtil.countItemInContainer(inv, ItemID.DODGY_NECKLACE)
                    + HelperRunePouchUtil.countItemInContainer(equip, ItemID.DODGY_NECKLACE);
            if (ownedDodgy < targetDodgy)
            {
                missing.add(ItemID.DODGY_NECKLACE);
            }
        }

        int targetFood = Math.max(0, config.targetFoodCount());
        ArdyKnightFood preferredFood = config.preferredFood() != null ? config.preferredFood() : ArdyKnightFood.MONKFISH;
        if (targetFood > 0)
        {
            int ownedFood = HelperRunePouchUtil.countItemInContainer(inv, preferredFood.getItemId());
            if (ownedFood < targetFood)
            {
                missing.add(preferredFood.getItemId());
            }
        }

        if (config.includeShadowVeilRunes())
        {
            if (!HelperRunePouchUtil.hasRunePouch(inv, equip))
            {
                missing.addAll(HelperRunePouchUtil.getPouchItemIds());
            }

            int requiredRunes = Math.max(1, config.targetShadowVeilCasts()) * SHADOW_VEIL_RUNES_PER_CAST;
            if (HelperRunePouchUtil.getRuneCountInPossession(clientRef, inv, equip, Runes.EARTH) < requiredRunes)
            {
                missing.add(ItemID.EARTHRUNE);
            }
            if (HelperRunePouchUtil.getRuneCountInPossession(clientRef, inv, equip, Runes.FIRE) < requiredRunes)
            {
                missing.add(ItemID.FIRERUNE);
            }
            if (HelperRunePouchUtil.getRuneCountInPossession(clientRef, inv, equip, Runes.COSMIC) < requiredRunes)
            {
                missing.add(ItemID.COSMICRUNE);
            }
        }

        if (config.includeRogueOutfit())
        {
            for (int pieceId : ArdyKnightDecisionEngine.ROGUE_OUTFIT_IDS)
            {
                int owned = HelperRunePouchUtil.countItemInContainer(inv, pieceId)
                        + HelperRunePouchUtil.countItemInContainer(equip, pieceId);
                if (owned == 0)
                {
                    missing.add(pieceId);
                }
            }
        }

        if (config.includeArdyCloakOrCape())
        {
            int capeOwned = HelperRunePouchUtil.countItemsInContainer(inv, ArdyKnightDecisionEngine.THIEVING_CAPE_AND_CLOAK_IDS)
                    + HelperRunePouchUtil.countItemsInContainer(equip, ArdyKnightDecisionEngine.THIEVING_CAPE_AND_CLOAK_IDS);
            if (capeOwned == 0)
            {
                missing.addAll(ArdyKnightDecisionEngine.THIEVING_CAPE_AND_CLOAK_IDS);
            }
        }

        return missing;
    }

    /**
     * Returns tradeable item IDs missing across Inventory, Equipment, Rune Pouch, and Bank mirror
     * for the Grand Exchange filter. Untradeables (Rogue outfit, capes, Rune pouch) are excluded.
     */
    public Set<Integer> getMissingTradeableItemIds()
    {
        if (client == null)
        {
            return java.util.Collections.emptySet();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        boolean hasBankSnapshot = Rs2Bank.hasBankMirrorSnapshot();
        return getMissingTradeableItemIds(client, inv, equip, Rs2Bank::count, hasBankSnapshot);
    }

    /**
     * Pure testable overload calculating missing tradeable item IDs for the Grand Exchange filter.
     */
    public Set<Integer> getMissingTradeableItemIds(
            Client clientRef,
            ItemContainer inv,
            ItemContainer equip,
            Function<Integer, Integer> bankCountFn,
            boolean hasBankSnapshot)
    {
        Set<Integer> missing = new LinkedHashSet<>();

        int targetDodgy = Math.max(0, config.targetDodgyNecklaceCount());
        if (targetDodgy > 0)
        {
            int ownedDodgy = HelperRunePouchUtil.countItemInContainer(inv, ItemID.DODGY_NECKLACE)
                    + HelperRunePouchUtil.countItemInContainer(equip, ItemID.DODGY_NECKLACE)
                    + safeBankCount(ItemID.DODGY_NECKLACE, bankCountFn, hasBankSnapshot);
            if (ownedDodgy < targetDodgy)
            {
                missing.add(ItemID.DODGY_NECKLACE);
            }
        }

        int targetFood = Math.max(0, config.targetFoodCount());
        ArdyKnightFood preferredFood = config.preferredFood() != null ? config.preferredFood() : ArdyKnightFood.MONKFISH;
        if (targetFood > 0)
        {
            int foodId = preferredFood.getItemId();
            int ownedFood = HelperRunePouchUtil.countItemInContainer(inv, foodId)
                    + safeBankCount(foodId, bankCountFn, hasBankSnapshot);
            if (ownedFood < targetFood)
            {
                missing.add(foodId);
            }
        }

        if (config.includeShadowVeilRunes())
        {
            int requiredRunes = Math.max(1, config.targetShadowVeilCasts()) * SHADOW_VEIL_RUNES_PER_CAST;
            if (totalRuneCount(clientRef, inv, equip, Runes.EARTH, bankCountFn, hasBankSnapshot) < requiredRunes)
            {
                missing.add(ItemID.EARTHRUNE);
            }
            if (totalRuneCount(clientRef, inv, equip, Runes.FIRE, bankCountFn, hasBankSnapshot) < requiredRunes)
            {
                missing.add(ItemID.FIRERUNE);
            }
            if (totalRuneCount(clientRef, inv, equip, Runes.COSMIC, bankCountFn, hasBankSnapshot) < requiredRunes)
            {
                missing.add(ItemID.COSMICRUNE);
            }
        }

        return missing;
    }

    private int totalRuneCount(
            Client clientRef,
            ItemContainer inv,
            ItemContainer equip,
            Runes rune,
            Function<Integer, Integer> bankCountFn,
            boolean hasBankSnapshot)
    {
        int total = HelperRunePouchUtil.getRuneCountInPossession(clientRef, inv, equip, rune);
        if (hasBankSnapshot && bankCountFn != null)
        {
            total += safeBankCount(rune.getItemId(), bankCountFn, true);
            for (Runes combo : Runes.getComboRunes(rune))
            {
                total += safeBankCount(combo.getItemId(), bankCountFn, true);
            }
        }
        return total;
    }

    private int safeBankCount(int itemId, Function<Integer, Integer> bankCountFn, boolean hasBankSnapshot)
    {
        if (!hasBankSnapshot || bankCountFn == null)
        {
            return 0;
        }
        Integer count = bankCountFn.apply(itemId);
        return count != null ? Math.max(0, count) : 0;
    }
}
