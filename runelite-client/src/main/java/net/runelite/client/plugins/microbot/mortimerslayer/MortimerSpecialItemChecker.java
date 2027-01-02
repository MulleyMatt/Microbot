package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ItemCarryMode;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ItemCheckStatus;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.RequirementSeverity;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.SpecialItemCheckResult;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.SpecialItemRequirement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure, side-effect-free catalog and checker for required and recommended special
 * Slayer items across all Mortimer tasks (Mirror shield, Earmuffs, Salt, Hammers, etc.).
 */
public final class MortimerSpecialItemChecker
{
    private static final Set<Integer> MIRROR_SHIELDS = ids(
            ItemID.SLAYER_MIRROR_SHIELD,
            ItemID.V_SHIELD,
            ItemID.VIKINGEXILE_V_SHIELD
    );

    private static final Set<Integer> EARMUFFS = ids(ItemID.SLAYER_EARMUFFS);
    private static final Set<Integer> NOSE_PEG = ids(ItemID.SLAYER_NOSEPEG);
    private static final Set<Integer> FACEMASK = ids(ItemID.SLAYER_FACEMASK);

    private static final Set<Integer> ROCKSLUG_FINISHERS = ids(
            ItemID.SLAYER_BAG_OF_SALT,
            ItemID.OLAF2_BRINE_SABRE
    );

    private static final Set<Integer> GARGOYLE_HAMMERS = ids(
            ItemID.SLAYER_ROCK_HAMMER,
            ItemID.SLAYER_ROCK_THROWNHAMMER,
            ItemID.GRANITE_HAMMER
    );

    private static final Set<Integer> LEAF_AND_BROAD_WEAPONS = ids(
            ItemID.SLAYER_LEAFBLADED_SPEAR,
            ItemID.LEAFBLADED_SWORD,
            ItemID.LEAFBLADED_BATTLEAXE,
            ItemID.SLAYER_BROAD_BOLT,
            ItemID.SLAYER_BROAD_BOLT_AMETHYST,
            ItemID.SLAYER_BROAD_ARROWS,
            ItemID.SLAYER_BROAD_ARROWS_2,
            ItemID.SLAYER_BROAD_ARROWS_3,
            ItemID.SLAYER_BROAD_ARROWS_4,
            ItemID.SLAYER_BROAD_ARROWS_5,
            ItemID.SEEKING_SLAYER_BROAD_ARROWS,
            ItemID.SLAYER_STAFF,
            ItemID.SLAYER_STAFF_ENCHANTED
    );

    private static final Set<Integer> WITCHWOOD_ICON = ids(ItemID.WITCHWOOD_ICON);
    private static final Set<Integer> CRYSTAL_CHIME = ids(ItemID.CRYSTAL_CHIME);

    private static final Set<Integer> VAMPYRE_WEAPONS = ids(
            ItemID.IVANDIS_FLAIL,
            ItemID.BLISTERWOOD_FLAIL,
            ItemID.HALLOWED_FLAIL,
            ItemID.SUNSPEAR
    );

    private static final Set<Integer> KARUULM_BOOTS = ids(
            ItemID.BOOTS_OF_STONE,
            ItemID.BOOTS_OF_BRIMSTONE,
            ItemID.GRANITE_BOOTS
    );

    private static final Set<Integer> TORTUGAN_SHIELD = ids(ItemID.TORTUGAN_SHIELD);

    private static final Set<Integer> BASE_SLAYER_HELMS = ids(
            ItemID.SLAYER_HELM,
            ItemID.SLAYER_HELM_I
    );

    private static final List<String> LIGHT_SOURCE_NAMES = Collections.unmodifiableList(Arrays.asList(
            "lantern",
            "lit",
            "torch",
            "candle",
            "bruma",
            "firemaking cape",
            "max cape",
            "kandarin headgear",
            "abyssal lantern"
    ));

    private static final List<String> ANTIPOISON_NAMES = Collections.unmodifiableList(Arrays.asList(
            "antipoison",
            "antidote",
            "anti-venom",
            "sanfew",
            "serpentine helm",
            "venom sack"
    ));

    private static final List<String> ANTIVENOM_NAMES = Collections.unmodifiableList(Arrays.asList(
            "anti-venom",
            "venom sack",
            "serpentine helm",
            "sanfew"
    ));

    private static final Map<MortimerTask, List<SpecialItemRequirement>> REQUIREMENTS = buildCatalog();

    private MortimerSpecialItemChecker()
    {
    }

    private static Map<MortimerTask, List<SpecialItemRequirement>> buildCatalog()
    {
        Map<MortimerTask, List<SpecialItemRequirement>> map = new EnumMap<>(MortimerTask.class);

        SpecialItemRequirement mirrorShield = SpecialItemRequirement.builder()
                .displayLabel("Mirror / V's shield")
                .detailNote("Wear + use 1h weapon")
                .severity(RequirementSeverity.REQUIRED)
                .carryMode(ItemCarryMode.MUST_EQUIP)
                .acceptedItemIds(MIRROR_SHIELDS)
                .acceptsAnySlayerHelm(false)
                .satisfiedByKourendElite(false)
                .acceptedNameSubstrings(Collections.emptyList())
                .build();
        map.put(MortimerTask.COCKATRICE, Collections.singletonList(mirrorShield));
        map.put(MortimerTask.BASILISKS, Collections.singletonList(mirrorShield));

        map.put(MortimerTask.BANSHEES, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Earmuffs / Slayer helm")
                        .detailNote("Wear to block scream")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(EARMUFFS)
                        .acceptsAnySlayerHelm(true)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.ABERRANT_SPECTRES, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Nose peg / Slayer helm")
                        .detailNote("Wear to block stat drain")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(NOSE_PEG)
                        .acceptsAnySlayerHelm(true)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.DUST_DEVILS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Facemask / Slayer helm")
                        .detailNote("Wear to block dust drain")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(FACEMASK)
                        .acceptsAnySlayerHelm(true)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.SMOKE_DEVILS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Facemask / Slayer helm")
                        .detailNote("Wear to block smoke drain")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(FACEMASK)
                        .acceptsAnySlayerHelm(true)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.ROCKSLUGS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Bag of salt / Brine sabre")
                        .detailNote("Finisher needed at low HP")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(ROCKSLUG_FINISHERS)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.GARGOYLES, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Rock / Granite hammer")
                        .detailNote("Finisher needed at <=9 HP")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(GARGOYLE_HAMMERS)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        SpecialItemRequirement leafOrBroad = SpecialItemRequirement.builder()
                .displayLabel("Leaf-bladed / Broad / Staff")
                .detailNote("Only leaf/broad/Magic Dart hurts")
                .severity(RequirementSeverity.REQUIRED)
                .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                .acceptedItemIds(LEAF_AND_BROAD_WEAPONS)
                .acceptsAnySlayerHelm(false)
                .satisfiedByKourendElite(false)
                .acceptedNameSubstrings(Collections.emptyList())
                .build();
        map.put(MortimerTask.TUROTH, Collections.singletonList(leafOrBroad));
        map.put(MortimerTask.KURASK, Collections.singletonList(leafOrBroad));

        map.put(MortimerTask.CAVE_HORRORS, Collections.unmodifiableList(Arrays.asList(
                SpecialItemRequirement.builder()
                        .displayLabel("Witchwood icon")
                        .detailNote("Wear to block scream")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(WITCHWOOD_ICON)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build(),
                SpecialItemRequirement.builder()
                        .displayLabel("Light source")
                        .detailNote("Needed inside Mos Le'Harmless cave")
                        .severity(RequirementSeverity.RECOMMENDED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(Collections.emptySet())
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(LIGHT_SOURCE_NAMES)
                        .build()
        )));

        map.put(MortimerTask.WARPED_CREATURES, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Crystal chime")
                        .detailNote("Keep in inv to block stun")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(CRYSTAL_CHIME)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.VENATORS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Flail / Sunspear")
                        .detailNote("Tier 3 vampyre weapon (+ Efaritay's aid)")
                        .severity(RequirementSeverity.REQUIRED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(VAMPYRE_WEAPONS)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        SpecialItemRequirement karuulmBootsReq = SpecialItemRequirement.builder()
                .displayLabel("Boots of stone / brimstone")
                .detailNote("Karuulm floor (or Elite Kourend Diary)")
                .severity(RequirementSeverity.REQUIRED)
                .carryMode(ItemCarryMode.MUST_EQUIP)
                .acceptedItemIds(KARUULM_BOOTS)
                .acceptsAnySlayerHelm(false)
                .satisfiedByKourendElite(true)
                .acceptedNameSubstrings(Collections.emptyList())
                .build();
        map.put(MortimerTask.DRAKES, Collections.singletonList(karuulmBootsReq));
        map.put(MortimerTask.HYDRAS, Collections.singletonList(karuulmBootsReq));

        map.put(MortimerTask.WYRMS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Boots of stone (Karuulm)")
                        .detailNote("Skip if killing Wyrmlings on Wyrmscraig")
                        .severity(RequirementSeverity.RECOMMENDED)
                        .carryMode(ItemCarryMode.MUST_EQUIP)
                        .acceptedItemIds(KARUULM_BOOTS)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(true)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.GRYPHONS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Tortugan shield (>30kg gear)")
                        .detailNote("Shield blocks Dire Gryphon superior")
                        .severity(RequirementSeverity.RECOMMENDED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(TORTUGAN_SHIELD)
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(Collections.emptyList())
                        .build()
        ));

        map.put(MortimerTask.CAVE_CRAWLERS, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Antipoison")
                        .detailNote("Poisons starting at 8 dmg")
                        .severity(RequirementSeverity.RECOMMENDED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(Collections.emptySet())
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(ANTIPOISON_NAMES)
                        .build()
        ));

        map.put(MortimerTask.ARAXYTES, Collections.singletonList(
                SpecialItemRequirement.builder()
                        .displayLabel("Antivenom / Venom sack")
                        .detailNote("Envenoms in combat")
                        .severity(RequirementSeverity.RECOMMENDED)
                        .carryMode(ItemCarryMode.EQUIP_OR_INVENTORY)
                        .acceptedItemIds(Collections.emptySet())
                        .acceptsAnySlayerHelm(false)
                        .satisfiedByKourendElite(false)
                        .acceptedNameSubstrings(ANTIVENOM_NAMES)
                        .build()
        ));

        return Collections.unmodifiableMap(map);
    }

    public static List<SpecialItemRequirement> getRequirementsFor(MortimerTask task)
    {
        if (task == null)
        {
            return Collections.emptyList();
        }
        return REQUIREMENTS.getOrDefault(task, Collections.emptyList());
    }

    public static List<SpecialItemCheckResult> evaluate(
            MortimerTask task,
            Set<Integer> wornIds,
            Set<String> wornNames,
            Set<Integer> invIds,
            Set<String> invNames,
            boolean kourendEliteDone)
    {
        List<SpecialItemRequirement> reqs = getRequirementsFor(task);
        if (reqs.isEmpty())
        {
            return Collections.emptyList();
        }

        Set<Integer> safeWornIds = wornIds != null ? wornIds : Collections.emptySet();
        Set<String> safeWornNames = wornNames != null ? wornNames : Collections.emptySet();
        Set<Integer> safeInvIds = invIds != null ? invIds : Collections.emptySet();
        Set<String> safeInvNames = invNames != null ? invNames : Collections.emptySet();

        List<SpecialItemCheckResult> results = new ArrayList<>(reqs.size());
        for (SpecialItemRequirement req : reqs)
        {
            ItemCheckStatus status;
            String badge;
            if (req.isSatisfiedByKourendElite() && kourendEliteDone)
            {
                status = ItemCheckStatus.SATISFIED;
                badge = "Diary OK";
            }
            else if (matches(req, safeWornIds, safeWornNames))
            {
                status = ItemCheckStatus.SATISFIED;
                badge = "Equipped";
            }
            else if (matches(req, safeInvIds, safeInvNames))
            {
                if (req.getCarryMode() == ItemCarryMode.MUST_EQUIP)
                {
                    status = ItemCheckStatus.IN_INVENTORY_NEEDS_EQUIP;
                    badge = "Equip!";
                }
                else
                {
                    status = ItemCheckStatus.SATISFIED;
                    badge = "In inv";
                }
            }
            else
            {
                status = ItemCheckStatus.MISSING;
                badge = "MISSING";
            }

            results.add(SpecialItemCheckResult.builder()
                    .requirement(req)
                    .status(status)
                    .statusBadge(badge)
                    .build());
        }
        return results;
    }

    public static String formatCompactRequiredSummary(MortimerTask task)
    {
        List<SpecialItemRequirement> reqs = getRequirementsFor(task);
        if (reqs.isEmpty())
        {
            return null;
        }
        String joined = reqs.stream()
                .filter(r -> r.getSeverity() == RequirementSeverity.REQUIRED)
                .map(SpecialItemRequirement::getDisplayLabel)
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }

    public static String formatAllLabelsSummary(MortimerTask task)
    {
        List<SpecialItemRequirement> reqs = getRequirementsFor(task);
        if (reqs.isEmpty())
        {
            return null;
        }
        return reqs.stream()
                .map(SpecialItemRequirement::getDisplayLabel)
                .collect(Collectors.joining(", "));
    }

    private static boolean matches(SpecialItemRequirement req, Set<Integer> ids, Set<String> lowerNames)
    {
        Set<Integer> accepted = req.getAcceptedItemIds();
        if (accepted != null && !accepted.isEmpty())
        {
            for (Integer id : accepted)
            {
                if (ids.contains(id))
                {
                    return true;
                }
            }
        }
        if (req.isAcceptsAnySlayerHelm())
        {
            for (Integer helmId : BASE_SLAYER_HELMS)
            {
                if (ids.contains(helmId))
                {
                    return true;
                }
            }
            for (String name : lowerNames)
            {
                if (name != null && name.contains("slayer helmet"))
                {
                    return true;
                }
            }
        }
        List<String> substrings = req.getAcceptedNameSubstrings();
        if (substrings != null && !substrings.isEmpty())
        {
            for (String name : lowerNames)
            {
                if (name == null)
                {
                    continue;
                }
                for (String sub : substrings)
                {
                    if (name.contains(sub))
                    {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Set<Integer> ids(int... values)
    {
        Set<Integer> set = new HashSet<>(values.length * 2);
        for (int v : values)
        {
            set.add(v);
        }
        return Collections.unmodifiableSet(set);
    }
}
