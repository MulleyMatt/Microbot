package net.runelite.client.plugins.microbot.whisperer;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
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
 * and GE-purchasable supplies for The Whisperer trips.
 */
@Singleton
public class WhispererSupplyCalculator
{
    public static final int[] BLACKSTONE_FRAGMENT_IDS = new int[]{
            ItemID.BLACKSTONE_FRAGMENT,
            ItemID.BLACKSTONE_FRAGMENT_ACTIVE,
            ItemID.BLACKSTONE_FRAGMENT_INITIAL
    };

    public static final int[] SARADOMIN_BREW_IDS = new int[]{
            ItemID._4DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._1DOSEPOTIONOFSARADOMIN
    };

    public static final int[] PRAYER_REGEN_IDS = new int[]{
            ItemID._4DOSE1PRAYER_REGENERATION,
            ItemID._3DOSE1PRAYER_REGENERATION,
            ItemID._2DOSE1PRAYER_REGENERATION,
            ItemID._1DOSE1PRAYER_REGENERATION
    };

    public static final int[] RUNE_POUCH_IDS = new int[]{
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    private final Client client;
    private final WhispererConfig config;

    @Inject
    public WhispererSupplyCalculator(Client client, WhispererConfig config)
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
     * Pure helper: builds the supply checklist for a Whisperer trip.
     */
    public static List<SupplyRequirement> buildRequirements(WhispererConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        list.add(itemReq(
                "Blackstone fragment",
                ItemID.BLACKSTONE_FRAGMENT,
                BLACKSTONE_FRAGMENT_IDS,
                1,
                false,
                false
        ));

        WhispererConfig.TravelMethod travel = config.travelMethod();
        if (travel != null && travel != WhispererConfig.TravelMethod.NONE && travel.getPrimaryItemId() > 0)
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

        WhispererConfig.EmergencyTeleport emergencyTp = config.emergencyTeleport();
        if (emergencyTp != null && emergencyTp != WhispererConfig.EmergencyTeleport.NONE && emergencyTp.getPrimaryItemId() > 0)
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

        WhispererConfig.MagicBoostType boost = config.magicBoostType();
        if (boost != null && boost != WhispererConfig.MagicBoostType.NONE && boost.getPrimaryItemId() > 0)
        {
            int qty = boost.isPotion() ? Math.max(0, config.magicBoostCount()) : 1;
            if (qty > 0)
            {
                list.add(itemReq(
                        boost.getDisplayName(),
                        boost.getPrimaryItemId(),
                        boost.getAcceptedIds(),
                        qty,
                        boost.isPotion(),
                        boost.isScalesWithBatch()
                ));
            }
        }

        WhispererConfig.RestorePotionType restoreType = config.restorePotionType();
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

        int prayerRegenQty = Math.max(0, config.prayerRegenCount());
        if (prayerRegenQty > 0)
        {
            list.add(itemReq(
                    "Prayer regeneration(4)",
                    ItemID._4DOSE1PRAYER_REGENERATION,
                    PRAYER_REGEN_IDS,
                    prayerRegenQty,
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

        WhispererConfig.StaminaPotionType stamina = config.staminaPotion();
        if (stamina != null && stamina != WhispererConfig.StaminaPotionType.NONE && stamina.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    stamina.getDisplayName(),
                    stamina.getPrimaryItemId(),
                    stamina.getAcceptedIds(),
                    1,
                    true,
                    true
            ));
        }

        WhispererConfig.FoodType foodType = config.foodType();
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

        WhispererConfig.SoulsWeaponSwitch soulsSwitch = config.soulsWeaponSwitch();
        if (soulsSwitch != null
                && soulsSwitch != WhispererConfig.SoulsWeaponSwitch.NONE
                && soulsSwitch.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    soulsSwitch.getDisplayName(),
                    soulsSwitch.getPrimaryItemId(),
                    soulsSwitch.getAcceptedIds(),
                    1,
                    soulsSwitch.isTradeable(),
                    false
            ));
        }

        if (config.includeAwakenersOrb())
        {
            list.add(itemReq(
                    "Awakener's orb",
                    ItemID.DT2_AWAKENERS_ORB,
                    new int[]{ItemID.DT2_AWAKENERS_ORB},
                    1,
                    true,
                    true
            ));
        }

        WhispererConfig.SpellbookPrep spellbookPrep = config.spellbookPrep();
        if (spellbookPrep != null && spellbookPrep != WhispererConfig.SpellbookPrep.NONE)
        {
            if (spellbookPrep == WhispererConfig.SpellbookPrep.ARCEUUS_THRALLS)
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
            else if (spellbookPrep == WhispererConfig.SpellbookPrep.ANCIENT_ICE)
            {
                list.add(itemReq(
                        "Rune pouch",
                        ItemID.BH_RUNE_POUCH,
                        RUNE_POUCH_IDS,
                        1,
                        false,
                        false
                ));
                list.add(runeReq("Water runes", Runes.WATER, 120));
                list.add(runeReq("Death runes", Runes.DEATH, 80));
                list.add(runeReq("Blood runes", Runes.BLOOD, 40));
            }
            else if (spellbookPrep == WhispererConfig.SpellbookPrep.STANDARD_EARTH)
            {
                list.add(itemReq(
                        "Rune pouch",
                        ItemID.BH_RUNE_POUCH,
                        RUNE_POUCH_IDS,
                        1,
                        false,
                        false
                ));
                list.add(runeReq("Earth runes", Runes.EARTH, 400));
                list.add(runeReq("Air runes", Runes.AIR, 400));
                list.add(runeReq("Wrath runes", Runes.WRATH, 100));
                list.add(runeReq("Nature runes", Runes.NATURE, 20));
            }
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
            if (req.isTradeable() && status.getMissingFromTotalOwned() > 0 && req.getPrimaryItemId() > 0)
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

    public static int countItemInContainer(ItemContainer container, int itemId)
    {
        return HelperRunePouchUtil.countItemInContainer(container, itemId);
    }
}
