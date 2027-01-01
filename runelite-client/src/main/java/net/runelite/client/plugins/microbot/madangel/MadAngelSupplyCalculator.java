package net.runelite.client.plugins.microbot.madangel;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.Item;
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
 * Dynamic 2-stage supply calculator for Mad Angel:
 * Stage 1 covers Auchrie Bank Chest construction (48 Con) + optional 54-Agil cliff shortcut pickaxe.
 * Stage 2 covers boss combat supplies (including Rune Pouch coverage for Thralls and Death Charge).
 */
@Singleton
public class MadAngelSupplyCalculator
{
    public enum PrepStage
    {
        AUCHRIE_BANK_CHEST,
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
    private final MadAngelConfig config;

    private volatile boolean bankChestBuilt;
    private volatile boolean cliffShortcutMined;
    private volatile boolean hasSunstoneCrystal;

    @Inject
    public MadAngelSupplyCalculator(Client client, MadAngelConfig config)
    {
        this.client = client;
        this.config = config;
    }

    public void updateProgressionFlags(boolean bankChestBuilt, boolean cliffShortcutMined, boolean hasSunstoneCrystal)
    {
        this.bankChestBuilt = bankChestBuilt;
        this.cliffShortcutMined = cliffShortcutMined;
        this.hasSunstoneCrystal = hasSunstoneCrystal;
    }

    /**
     * Pure helper resolving whether the current prep filter targets Stage 1 or Stage 2.
     */
    public static PrepStage resolveEffectiveStage(
            MadAngelConfig config,
            boolean bankChestBuilt,
            boolean hasSunstoneCrystal)
    {
        if (config == null || config.supplyPrepMode() == null)
        {
            return (!bankChestBuilt && hasSunstoneCrystal) ? PrepStage.AUCHRIE_BANK_CHEST : PrepStage.BOSS_SUPPLIES;
        }
        switch (config.supplyPrepMode())
        {
            case AUCHRIE_BANK_CHEST:
                return PrepStage.AUCHRIE_BANK_CHEST;
            case BOSS_SUPPLIES:
                return PrepStage.BOSS_SUPPLIES;
            case AUTO:
            default:
                return (!bankChestBuilt && hasSunstoneCrystal) ? PrepStage.AUCHRIE_BANK_CHEST : PrepStage.BOSS_SUPPLIES;
        }
    }

    /**
     * Pure Construction readiness message for Auchrie Bank Chest (48 Con).
     */
    public static String describeConstructionReadiness(int realConstructionLevel, boolean hasCrystalSaw)
    {
        if (realConstructionLevel >= MadAngelIds.BANK_CHEST_CONSTRUCTION_REQ)
        {
            return "Ready (" + realConstructionLevel + "/48 Con)";
        }
        if (realConstructionLevel >= 45)
        {
            return hasCrystalSaw
                    ? "Ready w/ Crystal saw (" + realConstructionLevel + " + 3 = " + (realConstructionLevel + 3) + ")"
                    : "Need Crystal saw (" + realConstructionLevel + "/48 Con)";
        }
        if (realConstructionLevel >= 40)
        {
            return hasCrystalSaw
                    ? "Need Spicy stew + Crystal saw (" + realConstructionLevel + "/48 Con)"
                    : "Need Crystal saw + Spicy stew (" + realConstructionLevel + "/48 Con)";
        }
        return "Too low (" + realConstructionLevel + "/48 Con)";
    }

    /**
     * Pure supply checklist builder for either Stage 1 (Auchrie bank chest) or Stage 2 (boss supplies).
     */
    public static List<SupplyRequirement> buildRequirements(
            MadAngelConfig config,
            PrepStage stage,
            boolean cliffShortcutMined)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }
        if (stage == PrepStage.AUCHRIE_BANK_CHEST)
        {
            return buildStageOneRequirements(config, cliffShortcutMined);
        }
        return buildStageTwoRequirements(config);
    }

    private static List<SupplyRequirement> buildStageOneRequirements(
            MadAngelConfig config,
            boolean cliffShortcutMined)
    {
        List<SupplyRequirement> list = new ArrayList<>();
        list.add(itemReq("Sunstone crystal", MadAngelIds.ITEM_SUNSTONE_CRYSTAL, 1, false, false));
        list.add(itemReq("Lead bar", MadAngelIds.ITEM_LEAD_BAR, 2, true, false));
        list.add(itemReq("Mithril nails", MadAngelIds.ITEM_MITHRIL_NAILS, 32, true, false));
        list.add(itemReq("Mahogany plank", MadAngelIds.ITEM_MAHOGANY_PLANK, 8, true, false));
        list.add(multiReq("Hammer", MadAngelIds.HAMMER_IDS[0], MadAngelIds.HAMMER_IDS, 1, true, false));
        list.add(multiReq("Saw", MadAngelIds.SAW_IDS[0], MadAngelIds.SAW_IDS, 1, true, false));
        if (config.includeCliffShortcutStep() && !cliffShortcutMined)
        {
            list.add(multiReq("Pickaxe (54-Agil shortcut)", MadAngelIds.PICKAXE_IDS[3], MadAngelIds.PICKAXE_IDS, 1, true, false));
        }
        return list;
    }

    private static List<SupplyRequirement> buildStageTwoRequirements(MadAngelConfig config)
    {
        List<SupplyRequirement> list = new ArrayList<>();

        // Core user weapons (bank filter surfaces them if neither worn nor carried)
        list.add(itemReq("Zombie axe", MadAngelIds.ITEM_ZOMBIE_AXE, 1, true, false));
        list.add(itemReq("Arkan blade", MadAngelIds.ITEM_ARKAN_BLADE, 1, false, false));

        MadAngelConfig.TravelTeleportType travel = config.travelTeleport();
        if (travel != null && travel != MadAngelConfig.TravelTeleportType.NONE && travel.getPrimaryItemId() > 0)
        {
            list.add(multiReq(travel.getDisplayName(), travel.getPrimaryItemId(), travel.getAcceptedIds(), 1, travel.isTradeable(), travel.isTradeable()));
        }

        MadAngelConfig.EmergencyTeleportType emergency = config.emergencyTeleport();
        if (emergency != null && emergency != MadAngelConfig.EmergencyTeleportType.NONE && emergency.getPrimaryItemId() > 0)
        {
            list.add(multiReq(emergency.getDisplayName(), emergency.getPrimaryItemId(), emergency.getAcceptedIds(), 1, emergency.isTradeable(), emergency.isTradeable()));
        }

        MadAngelConfig.CombatPotionType combatPot = config.combatPotionType();
        if (combatPot != null && combatPot != MadAngelConfig.CombatPotionType.NONE && combatPot.getPrimaryItemId() > 0)
        {
            list.add(multiReq(combatPot.getDisplayName(), combatPot.getPrimaryItemId(), combatPot.getAcceptedIds(), 1, true, true));
        }

        MadAngelConfig.RestorePotionType restorePot = config.restorePotionType();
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
                    MadAngelIds.SARADOMIN_BREW_IDS[0],
                    MadAngelIds.SARADOMIN_BREW_IDS,
                    config.brewCount(),
                    true,
                    true
            ));
        }

        MadAngelConfig.FoodType food = config.foodType();
        if (food != null && config.foodCount() > 0)
        {
            list.add(itemReq(food.getDisplayName(), food.getPrimaryItemId(), config.foodCount(), true, true));
        }

        if (config.karambwanCount() > 0)
        {
            list.add(itemReq("Cooked karambwan", net.runelite.api.gameval.ItemID.TBWT_COOKED_KARAMBWAN, config.karambwanCount(), true, true));
        }

        if (config.bringThralls())
        {
            list.add(itemReq("Book of the dead", MadAngelIds.ITEM_BOOK_OF_THE_DEAD, 1, false, false));
            list.add(runeReq("Blood rune (Thralls)", Runes.BLOOD, 50));
            list.add(runeReq("Cosmic rune (Thralls)", Runes.COSMIC, 25));
            list.add(runeReq("Fire rune (Thralls)", Runes.FIRE, 100));
        }

        if (config.bringDeathCharge())
        {
            if (!config.bringThralls())
            {
                list.add(runeReq("Blood rune (Death Charge)", Runes.BLOOD, 20));
            }
            list.add(runeReq("Death rune (Death Charge)", Runes.DEATH, 20));
            list.add(runeReq("Soul rune (Death Charge)", Runes.SOUL, 20));
        }

        return list;
    }

    public PrepStage getEffectiveStage()
    {
        return resolveEffectiveStage(config, bankChestBuilt, hasSunstoneCrystal);
    }

    public List<SupplyStatus> evaluateStatuses()
    {
        PrepStage stage = getEffectiveStage();
        List<SupplyRequirement> reqs = buildRequirements(config, stage, cliffShortcutMined);
        if (reqs.isEmpty())
        {
            return Collections.emptyList();
        }
        int batchTrips = Math.max(1, config.batchTrips());
        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer worn = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        ItemContainer bank = (client != null && Rs2Bank.hasBankMirrorSnapshot())
                ? client.getItemContainer(InventoryID.BANK)
                : null;

        List<SupplyStatus> out = new ArrayList<>(reqs.size());
        for (SupplyRequirement req : reqs)
        {
            int carried = countRequirement(client, inv, worn, req, true);
            int banked = bank != null ? countRequirement(client, bank, null, req, false) : 0;
            int requiredBatch = req.isScalesWithBatch()
                    ? req.getSingleTripQuantity() * batchTrips
                    : req.getSingleTripQuantity();
            out.add(new SupplyStatus(req, carried, carried + banked, requiredBatch));
        }
        return out;
    }

    public Set<Integer> getMissingBankItemIds()
    {
        Set<Integer> ids = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateStatuses())
        {
            if (status.getMissingFromInventory() > 0)
            {
                SupplyRequirement req = status.getRequirement();
                if (req.getRuneType() != null)
                {
                    ids.add(req.getRuneType().getItemId());
                    for (int pouchId : MadAngelIds.RUNE_POUCH_IDS)
                    {
                        ids.add(pouchId);
                    }
                }
                else
                {
                    for (int id : req.getAcceptedItemIds())
                    {
                        ids.add(id);
                    }
                }
            }
        }
        return ids;
    }

    public List<Integer> getMissingTradeableItemIds()
    {
        Set<Integer> ids = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateStatuses())
        {
            if (status.getRequirement().isTradeable() && status.getMissingFromTotalOwned() > 0)
            {
                ids.add(status.getRequirement().getPrimaryItemId());
            }
        }
        return new ArrayList<>(ids);
    }

    public static int countRequirement(
            Client client,
            ItemContainer primary,
            ItemContainer secondary,
            SupplyRequirement req,
            boolean includeRunePouch)
    {
        if (req == null)
        {
            return 0;
        }
        if (req.getRuneType() != null)
        {
            if (includeRunePouch && client != null)
            {
                return HelperRunePouchUtil.getRuneCountInPossession(client, primary, secondary, req.getRuneType());
            }
            return countItemIdsInContainer(primary, new int[]{req.getRuneType().getItemId()})
                    + countItemIdsInContainer(secondary, new int[]{req.getRuneType().getItemId()});
        }
        return countItemIdsInContainer(primary, req.getAcceptedItemIds())
                + countItemIdsInContainer(secondary, req.getAcceptedItemIds());
    }

    public static int countItemIdsInContainer(ItemContainer container, int[] itemIds)
    {
        if (container == null || itemIds == null || itemIds.length == 0)
        {
            return 0;
        }
        Item[] items = container.getItems();
        if (items == null)
        {
            return 0;
        }
        int total = 0;
        for (Item item : items)
        {
            if (item == null || item.getQuantity() <= 0)
            {
                continue;
            }
            for (int target : itemIds)
            {
                if (item.getId() == target)
                {
                    total += item.getQuantity();
                    break;
                }
            }
        }
        return total;
    }

    private static SupplyRequirement itemReq(
            String name,
            int itemId,
            int qty,
            boolean tradeable,
            boolean scalesWithBatch)
    {
        return new SupplyRequirement(name, itemId, new int[]{itemId}, qty, tradeable, scalesWithBatch, null);
    }

    private static SupplyRequirement multiReq(
            String name,
            int primaryId,
            int[] acceptedIds,
            int qty,
            boolean tradeable,
            boolean scalesWithBatch)
    {
        return new SupplyRequirement(name, primaryId, acceptedIds, qty, tradeable, scalesWithBatch, null);
    }

    private static SupplyRequirement runeReq(String name, Runes rune, int qty)
    {
        return new SupplyRequirement(name, rune.getItemId(), new int[]{rune.getItemId()}, qty, true, true, rune);
    }
}
