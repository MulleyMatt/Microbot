package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Varbits;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.inventory.RunePouchType;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Calculates required, carried (Inventory + Equipment + Rune Pouch), Bank-withdrawable,
 * and GE-purchasable supplies for Vardorvis melee trips.
 */
@Singleton
public class VardorvisSupplyCalculator
{
    public static final int[] HAEMOSTATIC_DRESSING_IDS = new int[]{
            ItemID._4DOSEHAEMOSTATICDRESSING,
            ItemID._3DOSEHAEMOSTATICDRESSING,
            ItemID._2DOSEHAEMOSTATICDRESSING,
            ItemID._1DOSEHAEMOSTATICDRESSING
    };

    public static final int[] SARADOMIN_BREW_IDS = new int[]{
            ItemID._4DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._1DOSEPOTIONOFSARADOMIN
    };

    public static final int[] RUNE_POUCH_IDS = new int[]{
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    private static final int[] RUNE_POUCH_RUNE_VARBITS = {
            Varbits.RUNE_POUCH_RUNE1,
            Varbits.RUNE_POUCH_RUNE2,
            Varbits.RUNE_POUCH_RUNE3,
            Varbits.RUNE_POUCH_RUNE4
    };

    private static final int[] RUNE_POUCH_AMOUNT_VARBITS = {
            Varbits.RUNE_POUCH_AMOUNT1,
            Varbits.RUNE_POUCH_AMOUNT2,
            Varbits.RUNE_POUCH_AMOUNT3,
            Varbits.RUNE_POUCH_AMOUNT4
    };

    private final Client client;
    private final VardorvisConfig config;

    @Inject
    public VardorvisSupplyCalculator(Client client, VardorvisConfig config)
    {
        this.client = client;
        this.config = config;
    }

    @Value
    public static class SupplyRequirement
    {
        String displayName;
        int primaryItemId;
        int[] acceptedItemIds;
        int singleTripQuantity;
        boolean tradeable;
        boolean scalesWithBatch;
        Runes runeType;
    }

    @Value
    public static class SupplyStatus
    {
        SupplyRequirement requirement;
        int carriedQuantity;
        int totalOwnedWithBank;
        int requiredForBatch;

        public boolean isReadyInInventory()
        {
            return carriedQuantity >= requirement.getSingleTripQuantity();
        }

        public int getMissingFromInventory()
        {
            return Math.max(0, requirement.getSingleTripQuantity() - carriedQuantity);
        }

        public int getMissingFromTotalOwned()
        {
            return Math.max(0, requiredForBatch - totalOwnedWithBank);
        }
    }

    /**
     * Pure helper: builds the supply checklist for a Vardorvis melee trip.
     */
    public static List<SupplyRequirement> buildRequirements(VardorvisConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        VardorvisConfig.TravelMethod travel = config.travelMethod();
        if (travel != null && travel != VardorvisConfig.TravelMethod.NONE && travel.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    travel.getDisplayName(),
                    travel.getPrimaryItemId(),
                    travel.getAcceptedIds(),
                    1,
                    travel.isTradeable(),
                    false
            ));
        }

        VardorvisConfig.EmergencyTeleport emergencyTp = config.emergencyTeleport();
        if (emergencyTp != null && emergencyTp != VardorvisConfig.EmergencyTeleport.NONE && emergencyTp.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    emergencyTp.getDisplayName(),
                    emergencyTp.getPrimaryItemId(),
                    emergencyTp.getAcceptedIds(),
                    1,
                    emergencyTp.isTradeable(),
                    emergencyTp.isScalesWithBatch()
            ));
        }

        VardorvisConfig.CombatPotionType combatPot = config.combatPotion();
        if (combatPot != null && combatPot != VardorvisConfig.CombatPotionType.NONE && combatPot.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    combatPot.getDisplayName(),
                    combatPot.getPrimaryItemId(),
                    combatPot.getAcceptedIds(),
                    1,
                    true,
                    true
            ));
        }

        VardorvisConfig.RestorePotionType restoreType = config.restorePotionType();
        int restoreQty = Math.max(0, config.restorePotionCount());
        if (restoreType != null && restoreQty > 0)
        {
            list.add(itemReq(
                    restoreType.getDisplayName(),
                    restoreType.getPrimaryItemId(),
                    restoreType.getAcceptedIds(),
                    restoreQty,
                    true,
                    true
            ));
        }

        int brewQty = Math.max(0, config.saradominBrewCount());
        if (brewQty > 0)
        {
            list.add(itemReq(
                    "Saradomin brew(4)",
                    ItemID._4DOSEPOTIONOFSARADOMIN,
                    SARADOMIN_BREW_IDS,
                    brewQty,
                    true,
                    true
            ));
        }

        if (config.includeHaemostaticDressing())
        {
            list.add(itemReq(
                    "Haemostatic dressing(4)",
                    ItemID._4DOSEHAEMOSTATICDRESSING,
                    HAEMOSTATIC_DRESSING_IDS,
                    1,
                    true,
                    true
            ));
        }

        VardorvisConfig.FoodType foodType = config.foodType();
        int foodQty = Math.max(0, config.foodCount());
        if (foodType != null && foodQty > 0)
        {
            list.add(itemReq(
                    foodType.getDisplayName(),
                    foodType.getItemId(),
                    new int[]{foodType.getItemId()},
                    foodQty,
                    true,
                    true
            ));
        }

        int karambwanQty = Math.max(0, config.karambwanCount());
        if (karambwanQty > 0)
        {
            list.add(itemReq(
                    "Cooked karambwan",
                    ItemID.TBWT_COOKED_KARAMBWAN,
                    new int[]{ItemID.TBWT_COOKED_KARAMBWAN},
                    karambwanQty,
                    true,
                    true
            ));
        }

        if (config.prepArceuusThralls())
        {
            list.add(itemReq(
                    "Book of the dead",
                    ItemID.BOOK_OF_THE_DEAD,
                    new int[]{ItemID.BOOK_OF_THE_DEAD},
                    1,
                    false,
                    false
            ));
            list.add(itemReq(
                    "Rune pouch",
                    ItemID.BH_RUNE_POUCH,
                    RUNE_POUCH_IDS,
                    1,
                    false,
                    false
            ));
            list.add(runeReq("Fire runes", Runes.FIRE, 100));
            list.add(runeReq("Blood runes", Runes.BLOOD, 50));
            list.add(runeReq("Cosmic runes", Runes.COSMIC, 20));
        }

        return list;
    }

    private static SupplyRequirement itemReq(
            String displayName,
            int primaryItemId,
            int[] acceptedItemIds,
            int qty,
            boolean tradeable,
            boolean scalesWithBatch)
    {
        return new SupplyRequirement(displayName, primaryItemId, acceptedItemIds, qty, tradeable, scalesWithBatch, null);
    }

    private static SupplyRequirement runeReq(String displayName, Runes rune, int qty)
    {
        Runes[] combos = Runes.getComboRunes(rune);
        int[] accepted = new int[1 + combos.length];
        accepted[0] = rune.getItemId();
        for (int i = 0; i < combos.length; i++)
        {
            accepted[i + 1] = combos[i].getItemId();
        }
        return new SupplyRequirement(displayName, rune.getItemId(), accepted, qty, true, true, rune);
    }

    public List<SupplyStatus> evaluateSupplies()
    {
        return evaluateSupplies(buildRequirements(config));
    }

    public List<SupplyStatus> evaluateSupplies(List<SupplyRequirement> requirements)
    {
        if (requirements == null || requirements.isEmpty())
        {
            return Collections.emptyList();
        }

        int batch = Math.max(1, config.batchCount());
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INVENTORY) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.EQUIPMENT) : null;
        ItemContainer bank = client != null ? client.getItemContainer(InventoryID.BANK) : null;
        boolean bankMirrorAvailable = Rs2Bank.hasBankMirrorSnapshot();

        List<SupplyStatus> statuses = new ArrayList<>(requirements.size());
        for (SupplyRequirement req : requirements)
        {
            int carried = 0;
            int bankCount = 0;

            if (req.getRuneType() != null)
            {
                carried = getRuneCountInPossession(inv, equip, req.getRuneType());
                for (int id : req.getAcceptedItemIds())
                {
                    if (bank != null)
                    {
                        bankCount += countItemInContainer(bank, id);
                    }
                    else if (bankMirrorAvailable)
                    {
                        bankCount += Rs2Bank.count(id);
                    }
                }
            }
            else
            {
                for (int id : req.getAcceptedItemIds())
                {
                    if (inv != null)
                    {
                        carried += countItemInContainer(inv, id);
                    }
                    if (equip != null)
                    {
                        carried += countItemInContainer(equip, id);
                    }
                    if (bank != null)
                    {
                        bankCount += countItemInContainer(bank, id);
                    }
                    else if (bankMirrorAvailable)
                    {
                        bankCount += Rs2Bank.count(id);
                    }
                }
            }

            int requiredTotal = req.isScalesWithBatch()
                    ? req.getSingleTripQuantity() * batch
                    : req.getSingleTripQuantity();

            statuses.add(new SupplyStatus(req, carried, carried + bankCount, requiredTotal));
        }

        return statuses;
    }

    public Set<Integer> getMissingBankItemIds()
    {
        Set<Integer> missingIds = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateSupplies())
        {
            if (!status.isReadyInInventory())
            {
                for (int acceptedId : status.getRequirement().getAcceptedItemIds())
                {
                    missingIds.add(acceptedId);
                }
            }
        }
        return missingIds;
    }

    public Set<Integer> getMissingTradeableItemIds()
    {
        Set<Integer> missingTradeable = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateSupplies())
        {
            SupplyRequirement req = status.getRequirement();
            if (req.isTradeable() && status.getMissingFromTotalOwned() > 0)
            {
                missingTradeable.add(req.getPrimaryItemId());
            }
        }
        return missingTradeable;
    }

    public int getRuneCountInPossession(ItemContainer inv, ItemContainer equip, Runes targetRune)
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

        if (hasRunePouch(inv, equip) && client != null)
        {
            for (int i = 0; i < RUNE_POUCH_RUNE_VARBITS.length; i++)
            {
                int runeVarbitVal = client.getVarbitValue(RUNE_POUCH_RUNE_VARBITS[i]);
                int amountVal = client.getVarbitValue(RUNE_POUCH_AMOUNT_VARBITS[i]);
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

    private static boolean hasRunePouch(ItemContainer inv, ItemContainer equip)
    {
        for (int pouchId : getPouchIdSet())
        {
            if ((inv != null && countItemInContainer(inv, pouchId) > 0)
                    || (equip != null && countItemInContainer(equip, pouchId) > 0))
            {
                return true;
            }
        }
        return false;
    }

    public static Set<Integer> getPouchIdSet()
    {
        Set<Integer> ids = new HashSet<>();
        for (int id : RunePouchType.getPouchIds())
        {
            ids.add(id);
        }
        return ids;
    }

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
}
