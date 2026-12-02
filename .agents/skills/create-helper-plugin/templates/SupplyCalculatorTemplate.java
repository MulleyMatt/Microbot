package net.runelite.client.plugins.microbot.createhelper.templates;

import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reusable template for calculating carried vs missing supplies across Inventory,
 * Equipment, Rune Pouch varbits, and Bank cache/mirror.
 * <p>
 * Rules:
 * - Use net.runelite.api.gameval.InventoryID.INV / WORN / BANK (not deprecated InventoryID enums).
 * - Use Rs2Bank.hasBankMirrorSnapshot() (NOT removed Rs2Bank.getBankItemCache()).
 * - Use HelperRunePouchUtil for Rune Pouch varbits + combo runes.
 * - Separate hard requirements (tools, quest items, runes) from optional consumables (food, extra potions)
 *   so optional consumables never trap the state machine in PREPARE_SUPPLIES.
 */
public class SupplyCalculatorTemplate {

    public static Map<Integer, Integer> calculateMissingItems(
            Client client,
            Map<Integer, Integer> requiredSupplies,
            int batchCount
    ) {
        Map<Integer, Integer> missing = new LinkedHashMap<>();
        int multiplier = Math.max(1, batchCount);

        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        ItemContainer bank = client != null ? client.getItemContainer(InventoryID.BANK) : null;
        boolean bankMirrorAvailable = Rs2Bank.hasBankMirrorSnapshot();

        for (Map.Entry<Integer, Integer> entry : requiredSupplies.entrySet()) {
            int itemId = entry.getKey();
            int requiredQty = entry.getValue() * multiplier;

            int ownedQty = 0;
            ownedQty += HelperRunePouchUtil.countItemInContainer(inv, itemId);
            ownedQty += HelperRunePouchUtil.countItemInContainer(equip, itemId);

            if (bank != null) {
                ownedQty += HelperRunePouchUtil.countItemInContainer(bank, itemId);
            } else if (bankMirrorAvailable) {
                ownedQty += Rs2Bank.count(itemId);
            }

            if (ownedQty < requiredQty) {
                missing.put(itemId, requiredQty - ownedQty);
            }
        }

        return missing;
    }

    /**
     * Example: counting runes across loose inventory, combo runes, and Rune Pouch slots
     * using HelperRunePouchUtil (VarbitID.RUNE_POUCH_TYPE_1..4 + Runes.byVarbitId).
     */
    public static int countMissingRunes(Client client, Runes targetRune, int requiredPerBatch, int batchCount) {
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        ItemContainer bank = client != null ? client.getItemContainer(InventoryID.BANK) : null;

        int carried = HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, targetRune);
        int inBank = 0;
        if (bank != null) {
            inBank += HelperRunePouchUtil.countItemInContainer(bank, targetRune.getItemId());
            for (Runes combo : Runes.getComboRunes(targetRune)) {
                inBank += HelperRunePouchUtil.countItemInContainer(bank, combo.getItemId());
            }
        } else if (Rs2Bank.hasBankMirrorSnapshot()) {
            inBank += Rs2Bank.count(targetRune.getItemId());
            for (Runes combo : Runes.getComboRunes(targetRune)) {
                inBank += Rs2Bank.count(combo.getItemId());
            }
        }

        int totalNeeded = requiredPerBatch * Math.max(1, batchCount);
        return Math.max(0, totalNeeded - (carried + inBank));
    }

    /**
     * Example: counting multi-dose potions or accepted gear variants in inventory + equipment.
     */
    public static int countAcceptedVariants(Client client, Collection<Integer> acceptedIds) {
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        return HelperRunePouchUtil.countItemsInContainer(inv, acceptedIds)
                + HelperRunePouchUtil.countItemsInContainer(equip, acceptedIds);
    }

    public static boolean hasBookOfTheDead(Client client) {
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        return HelperRunePouchUtil.countItemInContainer(inv, ItemID.BOOK_OF_THE_DEAD) > 0
                || HelperRunePouchUtil.countItemInContainer(equip, ItemID.BOOK_OF_THE_DEAD) > 0;
    }
}
