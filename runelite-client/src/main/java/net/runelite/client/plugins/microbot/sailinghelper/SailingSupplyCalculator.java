package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Computes required and missing Sailing 1-62 Shipyard, charting, and coins supplies across
 * Inventory, Equipment, and Bank/Bank-mirror snapshot.
 */
public final class SailingSupplyCalculator
{
    @Value
    public static class SupplyRequirement
    {
        int itemId;
        String displayName;
        int requiredQty;
        boolean tradeable;
        List<Integer> alternateIds;
        String milestoneLabel;
    }

    private SailingSupplyCalculator()
    {
    }

    public static List<SupplyRequirement> computeRequirements(
            SailingSnapshot snapshot,
            SailingRouteStep step,
            SailingHelperConfig config)
    {
        return computeRequirements(snapshot, step, config, 0);
    }

    public static List<SupplyRequirement> computeRequirements(
            SailingSnapshot snapshot,
            SailingRouteStep step,
            SailingHelperConfig config,
            int ownedTeakHullParts)
    {
        SailingSnapshot s = snapshot != null ? snapshot : SailingSnapshot.builder().sailingLevel(1).constructionLevel(1).build();
        SailingHelperConfig cfg = config != null ? config : new SailingHelperConfig() {};
        SailingRouteStep activeStep = step != null ? step : SailingRouteSolver.resolveStep(s, cfg);

        if (s.getSailingLevel() >= 62 || activeStep == SailingRouteStep.ROUTE_COMPLETE)
        {
            return Collections.emptyList();
        }

        boolean allScope = cfg.supplyFilterScope() == SailingHelperConfig.SupplyFilterScope.ALL_REMAINING_1_62;
        List<SupplyRequirement> raw = new ArrayList<>();

        if (allScope)
        {
            addPhase1And2ToolsIfNeeded(raw, s, activeStep);
            if (!s.isHasSkiff())
            {
                addSkiffPurchase(raw);
            }
            addTrialBasicsIfNeeded(raw, s, cfg, ownedTeakHullParts);
            addWhirlpoolKegIfNeeded(raw, s, cfg);
            addJubblyPrepIfNeeded(raw, s);
            addCorsairRecoveryIfNeeded(raw, s);
            addWindCatcherIfNeeded(raw, s, cfg);
            addShipyardToolsIfAnyBuildRemains(raw, s, cfg);
        }
        else
        {
            addCurrentMilestoneRequirements(raw, s, activeStep, cfg, ownedTeakHullParts);
        }

        return aggregateRequirements(raw);
    }

    private static void addCurrentMilestoneRequirements(
            List<SupplyRequirement> out,
            SailingSnapshot s,
            SailingRouteStep step,
            SailingHelperConfig cfg,
            int ownedTeakHullParts)
    {
        switch (step)
        {
            case QUEST_PANDEMONIUM:
                break;
            case COURIER_SARIM_PANDEMONIUM:
            case QUEST_PRYING_TIMES:
            case COURIER_UNTIL_SKIFF:
                addPhase1And2ToolsIfNeeded(out, s, step);
                if (s.getSailingLevel() >= 12 && !s.isHasSkiff())
                {
                    addSkiffPurchase(out);
                }
                break;
            case BUY_SKIFF:
                addSkiffPurchase(out);
                break;
            case COURIER_MUSA_CATHERBY:
            case QUEST_CURRENT_AFFAIRS:
            case COURIER_CATHERBY_BRIMHAVEN:
                addPhase1And2ToolsIfNeeded(out, s, step);
                break;
            case UPGRADE_SKIFF_TRIAL_BASICS:
            case TEMPOR_TANTRUM_SWORDFISH:
            case TEMPOR_TANTRUM_SHARK:
            case TEMPOR_TANTRUM_MARLIN_30_40:
                addTrialBasicsIfNeeded(out, s, cfg, ownedTeakHullParts);
                addShipyardToolsForBuilds(out, !isTrialBasicsBuilt(s));
                break;
            case BUILD_WHIRLPOOL_KEG:
                addWhirlpoolKegIfNeeded(out, s, cfg);
                addShipyardToolsForBuilds(out, !s.isHasWhirlpoolKeg());
                break;
            case QUEST_CRAB_QUEST:
            case QUEST_TROUBLED_TORTUGANS:
            case QUEST_THE_RED_REEF:
            case PUSH_TO_55_TEMPOR_MARLIN:
            case PUSH_TO_55_SUMMER_SHORE:
            case PUSH_TO_55_LARGE_SALVAGE:
            case UPGRADE_SKIFF_JUBBLY_PREP:
                addJubblyPrepIfNeeded(out, s);
                addCorsairRecoveryIfNeeded(out, s);
                addShipyardToolsForBuilds(out, s.getSkiffSteeringTier() < 3 || !s.isSkiffHasInoculationStation());
                break;
            case JUBBLY_JIVE_SWORDFISH:
            case JUBBLY_JIVE_SHARK:
                addCorsairRecoveryIfNeeded(out, s);
                if (s.isJubblySharkCleared() && !s.isHasWindCatcher() && !cfg.skipWindCatcherStep())
                {
                    addWindCatcherIfNeeded(out, s, cfg);
                    addShipyardToolsForBuilds(out, true);
                }
                break;
            case BUILD_WIND_CATCHER:
                addWindCatcherIfNeeded(out, s, cfg);
                addShipyardToolsForBuilds(out, !s.isHasWindCatcher());
                break;
            case JUBBLY_JIVE_MARLIN_TO_62:
            case ROUTE_COMPLETE:
            default:
                break;
        }
    }

    private static void addPhase1And2ToolsIfNeeded(List<SupplyRequirement> out, SailingSnapshot s, SailingRouteStep step)
    {
        if (step.getPhaseNumber() > 2)
        {
            return;
        }
        out.add(req(ItemID.SAILING_CHARTING_SPYGLASS, "Spyglass", 1, false, "Phase 1-2 Charting"));
        if (s.isPryingTimesDone())
        {
            out.add(req(ItemID.SAILING_CHARTING_CROWBAR, "Crowbar", 1, false, "Phase 2 Crates"));
        }
        if (s.isCurrentAffairsDone())
        {
            out.add(req(ItemID.SAILING_CHARTING_CURRENT_DUCK, "Current duck", 1, false, "Phase 2 Currents"));
        }
    }

    private static void addSkiffPurchase(List<SupplyRequirement> out)
    {
        out.add(req(ItemID.COINS, "Coins (Skiff)", 15000, false, "Buy Skiff"));
    }

    private static boolean isTrialBasicsBuilt(SailingSnapshot s)
    {
        return s.getSkiffSteeringTier() >= 1 && s.getSkiffSailTier() >= 1 && s.getSkiffHullTier() >= 2;
    }

    private static void addTrialBasicsIfNeeded(
            List<SupplyRequirement> out,
            SailingSnapshot s,
            SailingHelperConfig cfg,
            int ownedTeakHullParts)
    {
        if (s.getSkiffSteeringTier() < 1)
        {
            out.add(req(ItemID.PLANK_OAK, "Oak plank", 3, true, "Iron Helm"));
            out.add(req(ItemID.IRON_BAR, "Iron bar", 6, true, "Iron Helm"));
        }
        if (s.getSkiffSailTier() < 1)
        {
            out.add(req(ItemID.OAK_LOGS, "Oak logs", 10, true, "Oak Mast & Sails"));
            out.add(req(ItemID.NAILS_IRON, "Iron nails", 40, true, "Oak Mast & Sails"));
            out.add(req(ItemID.BOLT_OF_LINEN, "Bolt of linen", 5, true, "Oak Mast & Sails"));
        }
        if (s.getSkiffHullTier() < 2)
        {
            if (cfg.buyFinishedTeakHullParts())
            {
                out.add(req(ItemID.SAILING_BOAT_HULL_PART_TEAK, "Teak hull parts", 10, true, "Teak Hull"));
            }
            else
            {
                int remainingHullParts = Math.max(0, 10 - Math.max(0, ownedTeakHullParts));
                int planksNeeded = remainingHullParts * 5;
                if (planksNeeded > 0)
                {
                    out.add(req(ItemID.PLANK_TEAK, "Teak plank", planksNeeded, true, "Teak Hull"));
                }
            }
            out.add(req(ItemID.NAILS, "Steel nails", 300, true, "Teak Hull"));
            out.add(req(ItemID.SWAMP_TAR, "Swamp tar", 20, true, "Teak Hull"));
            out.add(req(ItemID.LEAD_BAR, "Lead bar", 5, true, "Teak Hull"));
        }
    }

    private static void addWhirlpoolKegIfNeeded(List<SupplyRequirement> out, SailingSnapshot s, SailingHelperConfig cfg)
    {
        if (!cfg.includeBarrelStandKegStep() || s.isHasWhirlpoolKeg())
        {
            return;
        }
        out.add(req(ItemID.PLANK_OAK, "Oak plank", 5, true, "Whirlpool Keg"));
        out.add(req(ItemID.NAILS_IRON, "Iron nails", 20, true, "Whirlpool Keg"));
        if (s.isTemporSharkCleared())
        {
            out.add(req(ItemID.BARREL_STAND, "Barrel stand", 1, false, "Whirlpool Keg"));
            out.add(req(ItemID.WHIRLPOOL_SURPRISE, "Whirlpool surprise", 25, false, "Whirlpool Keg"));
            out.add(req(ItemID.COINS, "Coins (Whirlpool brews)", 7500, false, "Whirlpool Keg"));
        }
    }

    private static void addJubblyPrepIfNeeded(List<SupplyRequirement> out, SailingSnapshot s)
    {
        if (!s.isSkiffHasInoculationStation())
        {
            out.add(req(ItemID.PLANK_TEAK, "Teak plank", 8, true, "Inoculation Station"));
            out.add(req(ItemID.NAILS, "Steel nails", 32, true, "Inoculation Station"));
            out.add(new SupplyRequirement(
                    ItemID.RELICYMS_BALM4,
                    "Relicym's balm(4)",
                    6,
                    true,
                    Collections.emptyList(),
                    "Inoculation Station"
            ));
        }
        if (s.getSkiffSteeringTier() < 3)
        {
            out.add(req(ItemID.PLANK_MAHOGANY, "Mahogany plank", 3, true, "Mithril Helm"));
            out.add(req(ItemID.MITHRIL_BAR, "Mithril bar", 6, true, "Mithril Helm"));
        }
    }

    private static void addCorsairRecoveryIfNeeded(List<SupplyRequirement> out, SailingSnapshot s)
    {
        if (!s.isJubblySwordfishCleared())
        {
            out.add(req(ItemID.COINS, "Coins (Corsair recovery)", 4125, false, "Corsair Cove"));
        }
    }

    private static void addWindCatcherIfNeeded(List<SupplyRequirement> out, SailingSnapshot s, SailingHelperConfig cfg)
    {
        if (cfg.skipWindCatcherStep() || s.isHasWindCatcher())
        {
            return;
        }
        out.add(req(ItemID.PLANK_TEAK, "Teak plank", 4, true, "Wind Catcher"));
        out.add(req(ItemID.NAILS, "Steel nails", 16, true, "Wind Catcher"));
        out.add(req(ItemID.STEEL_BAR, "Steel bar", 8, true, "Wind Catcher"));
        out.add(req(ItemID.LEAD_BAR, "Lead bar", 4, true, "Wind Catcher"));
        out.add(req(ItemID.AIRRUNE, "Air rune", 10000, true, "Wind Catcher"));
        if (s.isJubblySharkCleared())
        {
            out.add(req(ItemID.CAPTURED_WIND_MOTE, "Captured wind mote", 1, false, "Wind Catcher"));
        }
    }

    private static void addShipyardToolsIfAnyBuildRemains(
            List<SupplyRequirement> out,
            SailingSnapshot s,
            SailingHelperConfig cfg)
    {
        boolean anyBuildRemains = !isTrialBasicsBuilt(s)
                || (cfg.includeBarrelStandKegStep() && !s.isHasWhirlpoolKeg())
                || !s.isSkiffHasInoculationStation()
                || s.getSkiffSteeringTier() < 3
                || (!cfg.skipWindCatcherStep() && !s.isHasWindCatcher());
        addShipyardToolsForBuilds(out, anyBuildRemains);
    }

    private static void addShipyardToolsForBuilds(List<SupplyRequirement> out, boolean needed)
    {
        if (!needed)
        {
            return;
        }
        out.add(new SupplyRequirement(
                ItemID.POH_SAW,
                "Saw",
                1,
                true,
                Arrays.asList(ItemID.EYEGLO_CRYSTAL_SAW, ItemID.WEARABLE_SAW),
                "Shipyard Tools"
        ));
        out.add(new SupplyRequirement(
                ItemID.HAMMER,
                "Hammer",
                1,
                true,
                Collections.singletonList(ItemID.IMCANDO_HAMMER),
                "Shipyard Tools"
        ));
    }

    private static SupplyRequirement req(int itemId, String name, int qty, boolean tradeable, String milestone)
    {
        return new SupplyRequirement(itemId, name, qty, tradeable, Collections.emptyList(), milestone);
    }

    private static List<SupplyRequirement> aggregateRequirements(List<SupplyRequirement> raw)
    {
        Map<Integer, SupplyRequirement> merged = new LinkedHashMap<>();
        for (SupplyRequirement req : raw)
        {
            SupplyRequirement existing = merged.get(req.getItemId());
            if (existing == null)
            {
                merged.put(req.getItemId(), req);
            }
            else
            {
                boolean isTool = req.getItemId() == ItemID.POH_SAW || req.getItemId() == ItemID.HAMMER
                        || req.getItemId() == ItemID.SAILING_CHARTING_SPYGLASS
                        || req.getItemId() == ItemID.SAILING_CHARTING_CROWBAR
                        || req.getItemId() == ItemID.SAILING_CHARTING_CURRENT_DUCK
                        || req.getItemId() == ItemID.BARREL_STAND
                        || req.getItemId() == ItemID.CAPTURED_WIND_MOTE;
                int newQty = isTool
                        ? Math.max(existing.getRequiredQty(), req.getRequiredQty())
                        : existing.getRequiredQty() + req.getRequiredQty();
                Set<Integer> alts = new LinkedHashSet<>(existing.getAlternateIds());
                alts.addAll(req.getAlternateIds());
                merged.put(req.getItemId(), new SupplyRequirement(
                        existing.getItemId(),
                        existing.getDisplayName(),
                        newQty,
                        existing.isTradeable() || req.isTradeable(),
                        new ArrayList<>(alts),
                        existing.getMilestoneLabel()
                ));
            }
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * Item IDs missing from Inventory + Equipment (for the 1-click Bank filter bar).
     */
    public static Set<Integer> getMissingForBank(
            Client client,
            ItemManager itemManager,
            SailingSnapshot snapshot,
            SailingRouteStep step,
            SailingHelperConfig config)
    {
        if (client == null)
        {
            return Collections.emptySet();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        int hullParts = countItemAcross(inv, equip, null, itemManager, ItemID.SAILING_BOAT_HULL_PART_TEAK, Collections.emptyList());

        List<SupplyRequirement> reqs = computeRequirements(snapshot, step, config, hullParts);
        Set<Integer> missingIds = new LinkedHashSet<>();
        for (SupplyRequirement req : reqs)
        {
            int carried = countItemAcross(inv, equip, null, itemManager, req.getItemId(), req.getAlternateIds());
            if (carried < req.getRequiredQty())
            {
                missingIds.add(req.getItemId());
                missingIds.addAll(req.getAlternateIds());
                if (req.getItemId() == ItemID.PLANK_TEAK && snapshot != null && snapshot.getSkiffHullTier() < 2)
                {
                    missingIds.add(ItemID.SAILING_BOAT_HULL_PART_TEAK);
                }
            }
        }
        return missingIds;
    }

    /**
     * Tradeable-only item IDs missing across Inventory, Equipment, and Bank/Bank-mirror snapshot
     * (for the 1-click Grand Exchange search filter).
     */
    public static Collection<Integer> getMissingForGrandExchange(
            Client client,
            ItemManager itemManager,
            SailingSnapshot snapshot,
            SailingRouteStep step,
            SailingHelperConfig config)
    {
        if (client == null)
        {
            return Collections.emptySet();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        boolean useBankMirror = bank == null && Rs2Bank.hasBankMirrorSnapshot();

        int hullParts = countItemAcross(inv, equip, bank, itemManager, ItemID.SAILING_BOAT_HULL_PART_TEAK, Collections.emptyList());
        if (useBankMirror)
        {
            hullParts += safeBankMirrorCount(ItemID.SAILING_BOAT_HULL_PART_TEAK);
        }

        List<SupplyRequirement> reqs = computeRequirements(snapshot, step, config, hullParts);
        Set<Integer> missingIds = new LinkedHashSet<>();
        for (SupplyRequirement req : reqs)
        {
            if (!req.isTradeable())
            {
                continue;
            }
            int owned = countItemAcross(inv, equip, bank, itemManager, req.getItemId(), req.getAlternateIds());
            if (useBankMirror)
            {
                owned += safeBankMirrorCount(req.getItemId());
                for (int alt : req.getAlternateIds())
                {
                    owned += safeBankMirrorCount(alt);
                }
            }
            if (owned < req.getRequiredQty())
            {
                missingIds.add(req.getItemId());
            }
        }
        return missingIds;
    }

    /**
     * Human-readable missing supply lines for the HUD overlay (checks Inventory + Equipment).
     */
    public static List<String> getMissingSupplyLines(
            Client client,
            ItemManager itemManager,
            SailingSnapshot snapshot,
            SailingRouteStep step,
            SailingHelperConfig config)
    {
        if (client == null)
        {
            return Collections.emptyList();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        int hullParts = countItemAcross(inv, equip, null, itemManager, ItemID.SAILING_BOAT_HULL_PART_TEAK, Collections.emptyList());

        List<SupplyRequirement> reqs = computeRequirements(snapshot, step, config, hullParts);
        List<String> lines = new ArrayList<>();
        for (SupplyRequirement req : reqs)
        {
            int carried = countItemAcross(inv, equip, null, itemManager, req.getItemId(), req.getAlternateIds());
            if (carried < req.getRequiredQty())
            {
                int remaining = req.getRequiredQty() - carried;
                lines.add(req.getDisplayName() + " x" + formatQty(remaining));
            }
        }
        return lines;
    }

    private static int countItemAcross(
            ItemContainer inv,
            ItemContainer equip,
            ItemContainer bank,
            ItemManager itemManager,
            int primaryId,
            List<Integer> alternateIds)
    {
        int total = 0;
        total += countInContainer(inv, itemManager, primaryId, alternateIds);
        total += countInContainer(equip, itemManager, primaryId, alternateIds);
        total += countInContainer(bank, itemManager, primaryId, alternateIds);
        return total;
    }

    static int countInContainer(
            ItemContainer container,
            ItemManager itemManager,
            int primaryId,
            List<Integer> alternateIds)
    {
        if (container == null || container.getItems() == null)
        {
            return 0;
        }
        int sum = 0;
        for (Item item : container.getItems())
        {
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }
            int id = item.getId();
            int canonical = itemManager != null ? safeCanonicalize(itemManager, id) : id;
            if (matchesAny(id, canonical, primaryId, alternateIds))
            {
                sum += item.getQuantity();
            }
        }
        return sum;
    }

    private static boolean matchesAny(int rawId, int canonicalId, int primaryId, List<Integer> alternateIds)
    {
        if (rawId == primaryId || canonicalId == primaryId)
        {
            return true;
        }
        if (alternateIds != null)
        {
            for (int alt : alternateIds)
            {
                if (rawId == alt || canonicalId == alt)
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static int safeCanonicalize(ItemManager itemManager, int itemId)
    {
        try
        {
            return itemManager.canonicalize(itemId);
        }
        catch (RuntimeException ex)
        {
            return itemId;
        }
    }

    private static int safeBankMirrorCount(int itemId)
    {
        try
        {
            return Rs2Bank.count(itemId);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }

    private static String formatQty(int qty)
    {
        if (qty >= 10000)
        {
            return (qty / 1000) + "k";
        }
        return String.valueOf(qty);
    }
}
