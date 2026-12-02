package net.runelite.client.plugins.microbot.leviathan;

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
 * and GE-purchasable supplies for Leviathan trips.
 */
@Singleton
public class LeviathanSupplyCalculator
{
    public static final int[] RUNE_POUCH_IDS = new int[]{
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    private final Client client;
    private final LeviathanConfig config;

    @Inject
    public LeviathanSupplyCalculator(Client client, LeviathanConfig config)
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
     * Pure helper: builds the supply checklist for a Leviathan trip.
     */
    public static List<SupplyRequirement> buildRequirements(LeviathanConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        LeviathanConfig.TravelMethod travel = config.travelMethod();
        if (travel != null && travel != LeviathanConfig.TravelMethod.NONE && travel.getPrimaryItemId() > 0)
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

        LeviathanConfig.EmergencyTeleport emergencyTp = config.emergencyTeleport();
        if (emergencyTp != null && emergencyTp != LeviathanConfig.EmergencyTeleport.NONE && emergencyTp.getPrimaryItemId() > 0)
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

        LeviathanConfig.BoostPotionType boostPot = config.boostPotion();
        int boostQty = Math.max(0, config.boostPotionCount());
        if (boostPot != null && boostPot != LeviathanConfig.BoostPotionType.NONE && boostPot.getPrimaryItemId() > 0 && boostQty > 0)
        {
            list.add(itemReq(
                    boostPot.getDisplayName(),
                    boostPot.getPrimaryItemId(),
                    boostPot.getAcceptedIds(),
                    boostQty,
                    true,
                    true
            ));
        }

        LeviathanConfig.RestorePotionType restoreType = config.restorePotionType();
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

        LeviathanConfig.StaminaPotionType staminaPot = config.staminaPotion();
        if (staminaPot != null && staminaPot != LeviathanConfig.StaminaPotionType.NONE && staminaPot.getPrimaryItemId() > 0)
        {
            list.add(itemReq(
                    staminaPot.getDisplayName(),
                    staminaPot.getPrimaryItemId(),
                    staminaPot.getAcceptedIds(),
                    1,
                    true,
                    true
            ));
        }

        LeviathanConfig.FoodType foodType = config.foodType();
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

        if (config.prepShadowSpellRunes())
        {
            list.add(itemReq(
                    "Rune pouch",
                    ItemID.DIVINE_RUNE_POUCH,
                    RUNE_POUCH_IDS,
                    1,
                    false,
                    false
            ));

            LeviathanConfig.ShadowSpellTier tier = config.shadowSpellTier() != null
                    ? config.shadowSpellTier()
                    : LeviathanConfig.ShadowSpellTier.SHADOW_RUSH;
            int casts = Math.max(1, config.shadowSpellCasts());

            if (tier.getAirRunes() > 0)
            {
                list.add(runeReq("Air runes", Runes.AIR, tier.getAirRunes() * casts));
            }
            if (tier.getChaosRunes() > 0)
            {
                list.add(runeReq("Chaos runes", Runes.CHAOS, tier.getChaosRunes() * casts));
            }
            if (tier.getDeathRunes() > 0)
            {
                list.add(runeReq("Death runes", Runes.DEATH, tier.getDeathRunes() * casts));
            }
            if (tier.getSoulRunes() > 0)
            {
                list.add(runeReq("Soul runes", Runes.SOUL, tier.getSoulRunes() * casts));
            }
            if (tier.getBloodRunes() > 0)
            {
                list.add(runeReq("Blood runes", Runes.BLOOD, tier.getBloodRunes() * casts));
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

    public boolean isAncientSpellbookActive()
    {
        return client != null && client.getVarbitValue(VarbitID.SPELLBOOK) == Rs2Spellbook.ANCIENT.getValue();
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
