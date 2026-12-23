package net.runelite.client.plugins.microbot.maggotking;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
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
 * Dynamic 2-stage supply calculator for Maggot King:
 * Stage 1 covers Aranei scout rescue + Sangvesti Bank Chest construction (+ optional pickaxe).
 * Stage 2 covers boss combat supplies (including Rune Pouch thrall runes).
 */
@Singleton
public class MaggotKingSupplyCalculator
{
    public enum PrepStage
    {
        SCOUT_AND_BANK_CHEST,
        BOSS_SUPPLIES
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

    private final Client client;
    private final MaggotKingConfig config;

    private volatile boolean bankChestBuilt;
    private volatile boolean pillarRubbleCleared;

    @Inject
    public MaggotKingSupplyCalculator(Client client, MaggotKingConfig config)
    {
        this.client = client;
        this.config = config;
    }

    public void updateProgressionFlags(boolean bankChestBuilt, boolean pillarRubbleCleared)
    {
        this.bankChestBuilt = bankChestBuilt;
        this.pillarRubbleCleared = pillarRubbleCleared;
    }

    /**
     * Pure helper resolving whether the current prep filter targets Stage 1 or Stage 2.
     */
    public static PrepStage resolveEffectiveStage(MaggotKingConfig config, boolean bankChestBuilt)
    {
        if (config == null || config.supplyPrepMode() == null)
        {
            return bankChestBuilt ? PrepStage.BOSS_SUPPLIES : PrepStage.SCOUT_AND_BANK_CHEST;
        }
        switch (config.supplyPrepMode())
        {
            case SCOUT_AND_BANK_CHEST:
                return PrepStage.SCOUT_AND_BANK_CHEST;
            case BOSS_SUPPLIES:
                return PrepStage.BOSS_SUPPLIES;
            case AUTO:
            default:
                return bankChestBuilt ? PrepStage.BOSS_SUPPLIES : PrepStage.SCOUT_AND_BANK_CHEST;
        }
    }

    /**
     * Pure Construction level and boost readiness summary for the Sangvesti Bank Chest (70 Con).
     */
    public static String describeConstructionReadiness(int realConstructionLevel, boolean hasCrystalSaw)
    {
        if (realConstructionLevel >= MaggotKingIds.BANK_CHEST_CONSTRUCTION_REQ)
        {
            return "Ready (" + realConstructionLevel + "/70 Con)";
        }
        if (realConstructionLevel >= 67)
        {
            return hasCrystalSaw
                    ? "Ready w/ Crystal saw (" + realConstructionLevel + " + 3 = " + (realConstructionLevel + 3) + ")"
                    : "Need Crystal saw (" + realConstructionLevel + "/70 Con)";
        }
        if (realConstructionLevel >= 62)
        {
            return "Need Crystal saw + Spicy stew (" + realConstructionLevel + "/70 Con)";
        }
        return "Too low (" + realConstructionLevel + "/70 Con)";
    }

    /**
     * Pure checklist builder for either Stage 1 (scout + bank chest) or Stage 2 (boss supplies).
     */
    public static List<SupplyRequirement> buildRequirements(
            MaggotKingConfig config,
            PrepStage stage,
            boolean pillarRubbleCleared)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }
        if (stage == PrepStage.SCOUT_AND_BANK_CHEST)
        {
            return buildStageOneRequirements(config, pillarRubbleCleared);
        }
        return buildStageTwoRequirements(config);
    }

    private static List<SupplyRequirement> buildStageOneRequirements(
            MaggotKingConfig config,
            boolean pillarRubbleCleared)
    {
        List<SupplyRequirement> list = new ArrayList<>();
        list.add(itemReq("Drakan's medallion", MaggotKingIds.ITEM_DRAKANS_MEDALLION, 1, false, false));
        list.add(itemReq("Magic stone", MaggotKingIds.ITEM_MAGIC_STONE, 1, false, false));
        list.add(itemReq("Cupronickel bar", MaggotKingIds.ITEM_CUPRONICKEL_BAR, 2, true, false));
        list.add(itemReq("Adamantite bar", MaggotKingIds.ITEM_ADAMANTITE_BAR, 2, true, false));
        list.add(itemReq("Ironwood plank", MaggotKingIds.ITEM_IRONWOOD_PLANK, 4, true, false));
        list.add(multiReq("Hammer", MaggotKingIds.HAMMER_IDS[0], MaggotKingIds.HAMMER_IDS, 1, true, false));
        list.add(multiReq("Saw", MaggotKingIds.SAW_IDS[0], MaggotKingIds.SAW_IDS, 1, true, false));

        if (config.includePillarShortcutStep() && !pillarRubbleCleared)
        {
            list.add(multiReq("Pickaxe (73-Agil rubble)", MaggotKingIds.PICKAXE_IDS[3], MaggotKingIds.PICKAXE_IDS, 1, true, false));
        }

        MaggotKingConfig.FoodType food = config.foodType();
        if (food != null && food.getPrimaryItemId() > 0)
        {
            list.add(itemReq(food.getDisplayName() + " (Sanguidae)", food.getPrimaryItemId(), 6, true, false));
        }
        return list;
    }

    private static List<SupplyRequirement> buildStageTwoRequirements(MaggotKingConfig config)
    {
        List<SupplyRequirement> list = new ArrayList<>();
        list.add(itemReq("Drakan's medallion", MaggotKingIds.ITEM_DRAKANS_MEDALLION, 1, false, false));

        MaggotKingConfig.EmergencyTeleportType emergency = config.emergencyTeleport();
        if (emergency != null && emergency != MaggotKingConfig.EmergencyTeleportType.NONE && emergency.getPrimaryItemId() > 0)
        {
            list.add(itemReq(emergency.getDisplayName(), emergency.getPrimaryItemId(), 1, emergency.isTradeable(), emergency.isTradeable()));
        }

        list.add(multiReq("Anti-venom+", MaggotKingIds.ANTIVENOM_PLUS_IDS[0], MaggotKingIds.ANTIVENOM_PLUS_IDS, 1, true, true));

        if (config.bringSerpentineHelm())
        {
            list.add(multiReq("Serpentine helm", MaggotKingIds.ITEM_SERPENTINE_HELM_UNCHARGED, MaggotKingIds.SERPENTINE_HELM_ACCEPTED_IDS, 1, true, false));
        }
        if (config.bringInoculationBracelet())
        {
            list.add(itemReq("Inoculation bracelet", MaggotKingIds.ITEM_INOCULATION_BRACELET, 1, true, true));
        }

        MaggotKingConfig.RangedPotionType rangedPot = config.rangedPotionType();
        if (rangedPot != null && rangedPot != MaggotKingConfig.RangedPotionType.NONE && rangedPot.getPrimaryItemId() > 0)
        {
            list.add(multiReq(rangedPot.getDisplayName(), rangedPot.getPrimaryItemId(), rangedPot.getAcceptedIds(), 1, true, true));
        }

        MaggotKingConfig.MeleePotionType meleePot = config.meleePotionType();
        if (meleePot != null && meleePot != MaggotKingConfig.MeleePotionType.NONE && meleePot.getPrimaryItemId() > 0)
        {
            list.add(multiReq(meleePot.getDisplayName(), meleePot.getPrimaryItemId(), meleePot.getAcceptedIds(), 1, true, true));
        }

        MaggotKingConfig.RestorePotionType restorePot = config.restorePotionType();
        if (restorePot != null && config.restoreCount() > 0)
        {
            list.add(multiReq(
                    restorePot.getDisplayName(),
                    restorePot.getPrimaryItemId(),
                    restorePot.getAcceptedIds(),
                    config.restoreCount(),
                    true,
                    true
            ));
        }

        if (config.brewCount() > 0)
        {
            list.add(multiReq(
                    "Saradomin brew",
                    MaggotKingIds.SARADOMIN_BREW_IDS[0],
                    MaggotKingIds.SARADOMIN_BREW_IDS,
                    config.brewCount(),
                    true,
                    true
            ));
        }

        MaggotKingConfig.FoodType food = config.foodType();
        if (food != null && config.foodCount() > 0)
        {
            list.add(itemReq(food.getDisplayName(), food.getPrimaryItemId(), config.foodCount(), true, true));
        }

        if (config.bringSurgePotion())
        {
            list.add(multiReq("Surge potion", MaggotKingIds.SURGE_POTION_IDS[0], MaggotKingIds.SURGE_POTION_IDS, 1, true, true));
        }

        if (config.bringThralls())
        {
            list.add(itemReq("Book of the dead", MaggotKingIds.ITEM_BOOK_OF_THE_DEAD, 1, false, false));
            list.add(runeReq("Blood rune (Thralls)", Runes.BLOOD, 50));
            list.add(runeReq("Cosmic rune (Thralls)", Runes.COSMIC, 25));
            list.add(runeReq("Fire rune (Thralls)", Runes.FIRE, 100));
        }

        return list;
    }

    public PrepStage getEffectiveStage()
    {
        return resolveEffectiveStage(config, bankChestBuilt);
    }

    public List<SupplyStatus> evaluateStatuses()
    {
        return evaluateStatuses(getEffectiveStage());
    }

    public List<SupplyStatus> evaluateStatuses(PrepStage stage)
    {
        List<SupplyRequirement> requirements = buildRequirements(config, stage, pillarRubbleCleared);
        if (requirements.isEmpty())
        {
            return Collections.emptyList();
        }
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer worn = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        boolean hasBank = Rs2Bank.hasBankMirrorSnapshot();
        int batch = Math.max(1, config != null ? config.batchTrips() : 1);

        List<SupplyStatus> statuses = new ArrayList<>(requirements.size());
        for (SupplyRequirement req : requirements)
        {
            int carried = countCarried(req, inv, worn);
            int banked = hasBank ? countBank(req) : 0;
            int requiredForBatch = req.isScalesWithBatch()
                    ? req.getSingleTripQuantity() * batch
                    : req.getSingleTripQuantity();
            statuses.add(new SupplyStatus(req, carried, carried + banked, requiredForBatch));
        }
        return statuses;
    }

    public boolean hasMissingSuppliesForStage(PrepStage stage)
    {
        for (SupplyStatus status : evaluateStatuses(stage))
        {
            if (status.getMissingFromInventory() > 0)
            {
                return true;
            }
        }
        return false;
    }

    public Set<Integer> getMissingBankItemIds()
    {
        Set<Integer> ids = new LinkedHashSet<>();
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer worn = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        boolean hasPouch = HelperRunePouchUtil.hasRunePouch(inv, worn);
        for (SupplyStatus status : evaluateStatuses())
        {
            if (status.getMissingFromInventory() > 0)
            {
                for (int id : status.getRequirement().getAcceptedItemIds())
                {
                    ids.add(id);
                }
                Runes rune = status.getRequirement().getRuneType();
                if (rune != null)
                {
                    for (Runes combo : Runes.getComboRunes(rune))
                    {
                        ids.add(combo.getItemId());
                    }
                    if (!hasPouch)
                    {
                        ids.addAll(HelperRunePouchUtil.getPouchItemIds());
                    }
                }
            }
        }
        return ids;
    }

    public Set<Integer> getMissingTradeableItemIds()
    {
        Set<Integer> ids = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateStatuses())
        {
            SupplyRequirement req = status.getRequirement();
            if (!req.isTradeable())
            {
                continue;
            }
            if (status.getMissingFromTotalOwned() > 0)
            {
                ids.add(req.getPrimaryItemId());
            }
        }
        return ids;
    }

    private int countCarried(SupplyRequirement req, ItemContainer inv, ItemContainer worn)
    {
        int total = 0;
        if (req.getRuneType() != null && client != null)
        {
            return HelperRunePouchUtil.getRuneCountInPossession(client, inv, worn, req.getRuneType());
        }
        total += HelperRunePouchUtil.countItemsInContainer(inv, req.getAcceptedItemIds());
        total += HelperRunePouchUtil.countItemsInContainer(worn, req.getAcceptedItemIds());
        return total;
    }

    private int countBank(SupplyRequirement req)
    {
        int total = 0;
        for (int id : req.getAcceptedItemIds())
        {
            total += Rs2Bank.count(id);
        }
        if (req.getRuneType() != null)
        {
            for (Runes combo : Runes.getComboRunes(req.getRuneType()))
            {
                total += Rs2Bank.count(combo.getItemId());
            }
        }
        return total;
    }

    private static SupplyRequirement itemReq(String name, int itemId, int qty, boolean tradeable, boolean scales)
    {
        return new SupplyRequirement(name, itemId, new int[]{itemId}, qty, tradeable, scales, null);
    }

    private static SupplyRequirement multiReq(String name, int primaryId, int[] accepted, int qty, boolean tradeable, boolean scales)
    {
        return new SupplyRequirement(name, primaryId, accepted, qty, tradeable, scales, null);
    }

    private static SupplyRequirement runeReq(String name, Runes rune, int qty)
    {
        return new SupplyRequirement(name, rune.getItemId(), new int[]{rune.getItemId()}, qty, true, true, rune);
    }
}
