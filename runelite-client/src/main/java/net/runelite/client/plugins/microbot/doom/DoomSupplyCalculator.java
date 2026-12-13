package net.runelite.client.plugins.microbot.doom;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Calculates required, carried (Inventory + Equipment + Rune Pouch), Bank-withdrawable,
 * and GE-purchasable supplies for Doom of Mokhaiotl delve trips.
 */
@Singleton
public class DoomSupplyCalculator
{
    public static final int[] RUNE_POUCH_IDS = {
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    private static final int DEATH_CHARGE_RUNE_PACK = 50;

    private final Client client;
    private final DoomConfig config;

    @Inject
    public DoomSupplyCalculator(Client client, DoomConfig config)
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
     * Pure helper: builds the supply and core switch checklist for a Doom delve trip.
     */
    public static List<SupplyRequirement> buildRequirements(DoomConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        DoomConfig.TravelMethod travel = config.travelMethod();
        if (travel != null && travel != DoomConfig.TravelMethod.NONE && travel.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    travel.getDisplayName(),
                    travel.getPrimaryItemId(),
                    travel.getAcceptedIds(),
                    1,
                    travel.isTradeable(),
                    travel.isScalesWithBatch()
            ));
        }

        if (config.includeHouseTab())
        {
            list.add(itemReq(
                    "Teleport to house",
                    ItemID.POH_TABLET_TELEPORTTOHOUSE,
                    new int[]{ItemID.POH_TABLET_TELEPORTTOHOUSE},
                    1,
                    true,
                    true
            ));
        }

        // Core switch weapons (Budget Elite Void defaults + upgrades accepted)
        list.add(itemReq(
                "Scorching bow / Tbow",
                ItemID.SCORCHING_BOW,
                new int[]{ItemID.SCORCHING_BOW, ItemID.TWISTED_BOW},
                1,
                true,
                false
        ));
        list.add(itemReq(
                "Darklight / Emberlight",
                ItemID.DARKLIGHT,
                new int[]{ItemID.DARKLIGHT, ItemID.ARCLIGHT, ItemID.EMBERLIGHT},
                1,
                false,
                false
        ));
        list.add(itemReq(
                "Slayer's staff / Ayak",
                ItemID.SLAYER_STAFF_ENCHANTED,
                new int[]{ItemID.SLAYER_STAFF_ENCHANTED, ItemID.SLAYER_STAFF, ItemID.EYE_OF_AYAK, ItemID.PURGING_STAFF},
                1,
                true,
                false
        ));
        list.add(itemReq(
                "Crystal / Noxious halberd",
                ItemID.CRYSTAL_HALBERD,
                new int[]{
                        ItemID.CRYSTAL_HALBERD,
                        ItemID.NZONE_CRYSTAL_HALBERD_NEW,
                        ItemID.NZONE_CRYSTAL_HALBERD_1000,
                        ItemID.NZONE_CRYSTAL_HALBERD_900,
                        ItemID.NZONE_CRYSTAL_HALBERD_800,
                        ItemID.NZONE_CRYSTAL_HALBERD_700,
                        ItemID.NZONE_CRYSTAL_HALBERD_600,
                        ItemID.NZONE_CRYSTAL_HALBERD_500,
                        ItemID.NZONE_CRYSTAL_HALBERD_400,
                        ItemID.NOXIOUS_HALBERD,
                        ItemID.SCYTHE_OF_VITUR,
                        ItemID.DUAL_MACUAHUITL
                },
                1,
                false,
                false
        ));
        list.add(itemReq(
                "Blowpipe / Zaryte xbow",
                ItemID.ROSEWOOD_BLOWPIPE,
                new int[]{
                        ItemID.ROSEWOOD_BLOWPIPE,
                        ItemID.TOXIC_BLOWPIPE_LOADED,
                        ItemID.TOXIC_BLOWPIPE,
                        ItemID.ZARYTE_XBOW
                },
                1,
                true,
                false
        ));

        int brewQty = Math.max(0, config.saradominBrewCount());
        if (brewQty > 0)
        {
            list.add(itemReq(
                    "Saradomin brew(4)",
                    ItemID._4DOSEPOTIONOFSARADOMIN,
                    new int[]{
                            ItemID._4DOSEPOTIONOFSARADOMIN,
                            ItemID._3DOSEPOTIONOFSARADOMIN,
                            ItemID._2DOSEPOTIONOFSARADOMIN,
                            ItemID._1DOSEPOTIONOFSARADOMIN
                    },
                    brewQty,
                    true,
                    true
            ));
        }

        int restoreQty = Math.max(0, config.superRestoreCount());
        if (restoreQty > 0)
        {
            list.add(itemReq(
                    "Super restore(4)",
                    ItemID._4DOSE2RESTORE,
                    new int[]{
                            ItemID._4DOSE2RESTORE,
                            ItemID._3DOSE2RESTORE,
                            ItemID._2DOSE2RESTORE,
                            ItemID._1DOSE2RESTORE,
                            ItemID._4DOSEPRAYERRESTORE,
                            ItemID.SANFEW_SALVE_4_DOSE
                    },
                    restoreQty,
                    true,
                    true
            ));
        }

        if (config.includeDivineRanging())
        {
            list.add(itemReq(
                    "Divine ranging potion(4)",
                    ItemID._4DOSEDIVINERANGE,
                    new int[]{
                            ItemID._4DOSEDIVINERANGE,
                            ItemID._3DOSEDIVINERANGE,
                            ItemID._2DOSEDIVINERANGE,
                            ItemID._1DOSEDIVINERANGE
                    },
                    1,
                    true,
                    true
            ));
        }

        int rangingQty = Math.max(0, config.rangingPotionCount());
        if (rangingQty > 0)
        {
            list.add(itemReq(
                    "Ranging potion(4)",
                    ItemID._4DOSERANGERSPOTION,
                    new int[]{
                            ItemID._4DOSERANGERSPOTION,
                            ItemID._3DOSERANGERSPOTION,
                            ItemID._2DOSERANGERSPOTION,
                            ItemID._1DOSERANGERSPOTION
                    },
                    rangingQty,
                    true,
                    true
            ));
        }

        if (config.includeAntiVenom())
        {
            list.add(itemReq(
                    "Extended anti-venom+(4)",
                    ItemID.EXTENDED_ANTIVENOM_4,
                    new int[]{
                            ItemID.EXTENDED_ANTIVENOM_4,
                            ItemID.EXTENDED_ANTIVENOM_3,
                            ItemID.EXTENDED_ANTIVENOM_2,
                            ItemID.EXTENDED_ANTIVENOM_1,
                            ItemID.ANTIVENOM_4,
                            ItemID.ANTIVENOM_3,
                            ItemID.ANTIVENOM_2,
                            ItemID.ANTIVENOM_1
                    },
                    1,
                    true,
                    true
            ));
        }

        DoomConfig.FoodType foodType = config.foodType();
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

        if (config.includeDeathChargeRunes())
        {
            list.add(itemReq(
                    "Book of the Dead",
                    ItemID.BOOK_OF_THE_DEAD,
                    new int[]{ItemID.BOOK_OF_THE_DEAD},
                    1,
                    false,
                    false
            ));
            list.add(itemReq(
                    "Rune pouch",
                    ItemID.DIVINE_RUNE_POUCH,
                    RUNE_POUCH_IDS,
                    1,
                    false,
                    false
            ));
            list.add(runeReq("Death runes", Runes.DEATH, DEATH_CHARGE_RUNE_PACK));
            list.add(runeReq("Blood runes", Runes.BLOOD, DEATH_CHARGE_RUNE_PACK));
            list.add(runeReq("Soul runes", Runes.SOUL, DEATH_CHARGE_RUNE_PACK));
            list.add(runeReq("Fire runes", Runes.FIRE, DEATH_CHARGE_RUNE_PACK));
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

    public boolean isArceuusSpellbookActive()
    {
        return client != null && client.getVarbitValue(VarbitID.SPELLBOOK) == Rs2Spellbook.ARCEUUS.getValue();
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

        int batch = Math.max(1, config != null ? config.tripBatchCount() : 1);
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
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
        return HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, targetRune);
    }

    public static Set<Integer> getPouchIdSet()
    {
        return HelperRunePouchUtil.getPouchItemIds();
    }

    public static int countItemInContainer(ItemContainer container, int itemId)
    {
        return HelperRunePouchUtil.countItemInContainer(container, itemId);
    }
}
