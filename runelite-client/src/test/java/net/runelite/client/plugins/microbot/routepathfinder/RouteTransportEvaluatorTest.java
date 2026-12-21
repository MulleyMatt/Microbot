package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportType;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.poh.data.JewelleryBoxType;
import net.runelite.client.plugins.microbot.util.poh.data.NexusPortal;
import net.runelite.client.plugins.microbot.util.poh.data.PohPortal;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RouteTransportEvaluatorTest
{
    private static RouteStaticData staticData;

    @BeforeClass
    public static void loadResources()
    {
        staticData = RouteStaticData.getInstance();
    }

    @Test
    public void testOwnedModeIncludesBankedWhileReadyNowRejects()
    {
        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .bankMirrorAvailable(true)
                .bankItems(Map.of(2552, 1)) // Ring of dueling (8) in bank only
                .build();

        RoutePathfinderConfig ownedCfg = new RoutePathfinderConfig()
        {
            @Override
            public RouteTeleportMode teleportMode()
            {
                return RouteTeleportMode.OWNED_AND_UNLOCKED;
            }
        };
        RoutePathfinderConfig readyCfg = new RoutePathfinderConfig()
        {
            @Override
            public RouteTeleportMode teleportMode()
            {
                return RouteTeleportMode.READY_NOW;
            }
        };

        RouteTransportEvaluator.EvaluatedGraph ownedGraph = RouteTransportEvaluator.evaluate(staticData, snapshot, ownedCfg);
        Transport castleWarsOwned = findOriginlessTeleport(ownedGraph, "Ring of dueling: Castle Wars");
        assertNotNull("Owned mode should admit banked Ring of dueling", castleWarsOwned);
        assertEquals(RouteTeleportSource.BANK, ownedGraph.getTransportSources().get(castleWarsOwned));

        RouteTransportEvaluator.EvaluatedGraph readyGraph = RouteTransportEvaluator.evaluate(staticData, snapshot, readyCfg);
        assertNull("Ready Now mode should exclude banked-only Ring of dueling",
                findOriginlessTeleport(readyGraph, "Ring of dueling: Castle Wars"));
    }

    @Test
    public void testCarriedTeleportPrioritizedOverBanked()
    {
        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .bankMirrorAvailable(true)
                .carriedItems(Map.of(2554, 1)) // Ring of dueling (7) carried
                .bankItems(Map.of(2552, 1))    // Ring of dueling (8) banked
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);
        Transport castleWars = findOriginlessTeleport(graph, "Ring of dueling: Castle Wars");
        assertNotNull(castleWars);
        assertEquals(RouteTeleportSource.CARRIED, graph.getTransportSources().get(castleWars));
    }

    @Test
    public void testAllAccountUnlockedAdmitsOtherSpellbooksAndRespectsQuests()
    {
        int[] levels = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels[Skill.MAGIC.ordinal()] = 99;
        int[] real = new int[Skill.values().length];
        real[Skill.MAGIC.ordinal()] = 99;

        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        quests.put(Quest.LUNAR_DIPLOMACY, QuestState.FINISHED);
        // Desert Treasure I intentionally NOT started.

        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .activeSpellbook(0) // Standard book active
                .effectiveLevels(levels)
                .realSkillLevels(real)
                .questStates(quests)
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig()
        {
            @Override
            public RouteTeleportMode teleportMode()
            {
                return RouteTeleportMode.ALL_ACCOUNT_UNLOCKED;
            }
        };

        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);
        Transport catherby = findOriginlessTeleport(graph, "Catherby Teleport");
        assertNotNull("Lunar Catherby Teleport should be unlocked off-book", catherby);
        assertEquals(RouteTeleportSource.ACCOUNT_UNLOCKED, graph.getTransportSources().get(catherby));

        Transport kharyrll = findOriginlessTeleport(graph, "Kharyrll Teleport");
        assertNull("Ancient Kharyrll Teleport must stay locked without DT1", kharyrll);
    }

    @Test
    public void testAccountUnlockGateDiaryQuestAndSkillcapes()
    {
        int[] real = new int[Skill.values().length];
        real[Skill.CRAFTING.ordinal()] = 99;
        int[] effective = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        effective[Skill.CRAFTING.ordinal()] = 99;

        Map<Integer, Integer> varbits = new HashMap<>();
        varbits.put(VarbitID.ATJUN_HARD_DONE, 1);
        varbits.put(VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE, 0);

        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        quests.put(Quest.MONKEY_MADNESS_II, QuestState.FINISHED);
        quests.put(Quest.GHOSTS_AHOY, QuestState.NOT_STARTED);

        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .realSkillLevels(real)
                .effectiveLevels(effective)
                .varbits(varbits)
                .questStates(quests)
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig()
        {
            @Override
            public RouteTeleportMode teleportMode()
            {
                return RouteTeleportMode.ALL_ACCOUNT_UNLOCKED;
            }
        };

        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);
        assertNotNull("Karamja gloves 3 should pass with ATJUN_HARD_DONE=1",
                findOriginlessTeleport(graph, "Karamja gloves: Gem Mine"));
        assertNull("Ardougne cloak should stay locked without easy diary",
                findOriginlessTeleport(graph, "Ardougne cloak: Monastery"));
        assertNotNull("Royal seed pod should pass with MM2 finished",
                findOriginlessTeleport(graph, "Royal seed pod"));
        assertNull("Ectophial should stay locked without Ghosts Ahoy",
                findOriginlessTeleport(graph, "Ectophial"));
        assertNotNull("Crafting cape should pass at 99 Crafting",
                findOriginlessTeleport(graph, "Crafting cape: Teleport"));
        assertNull("Construction cape should stay locked below 99 Construction",
                findOriginlessTeleport(graph, "Construction cape: Rimmington"));
    }

    @Test
    public void testHomeAndMinigameTeleportToggles()
    {
        int[] levels = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels[Skill.MAGIC.ordinal()] = 99;
        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .activeSpellbook(0)
                .effectiveLevels(levels)
                .varplayers(Map.of(892, 0, 888, 0))
                .build();

        RoutePathfinderConfig defaultCfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph defaultGraph = RouteTransportEvaluator.evaluate(staticData, snapshot, defaultCfg);
        assertNull("Home teleport must default off", findOriginlessTeleport(defaultGraph, "Lumbridge Home Teleport"));
        assertNull("Minigame teleport must default off", findOriginlessTeleport(defaultGraph, "Nightmare Zone"));

        RoutePathfinderConfig enabledCfg = new RoutePathfinderConfig()
        {
            @Override
            public boolean useHomeTeleports()
            {
                return true;
            }

            @Override
            public boolean useMinigameTeleports()
            {
                return true;
            }
        };
        RouteTransportEvaluator.EvaluatedGraph enabledGraph = RouteTransportEvaluator.evaluate(staticData, snapshot, enabledCfg);
        assertNotNull("Home teleport should appear when enabled", findOriginlessTeleport(enabledGraph, "Lumbridge Home Teleport"));
        assertNotNull("Minigame teleport should appear when enabled", findOriginlessTeleport(enabledGraph, "Nightmare Zone"));
    }

    @Test
    public void testRunePouchComboRunesAndStaffSupport()
    {
        int[] levels = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels[Skill.MAGIC.ordinal()] = 50;

        // Air battlestaff provides infinite air; Dust rune covers Earth; Rune pouch holds Law + Fire.
        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .activeSpellbook(0)
                .effectiveLevels(levels)
                .carriedItems(Map.of(
                        ItemID.AIR_BATTLESTAFF, 1,
                        ItemID.BH_RUNE_POUCH, 1))
                .hasRunePouchCarried(true)
                .runePouchRunes(Map.of(
                        Runes.FIRE, 10,
                        Runes.LAW, 10))
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);
        Transport varrock = findOriginlessTeleport(graph, "Varrock Teleport");
        assertNotNull("Varrock Teleport should be castable via Air battlestaff + Rune pouch", varrock);
        assertEquals(RouteTeleportSource.SPELLBOOK, graph.getTransportSources().get(varrock));
    }

    @Test
    public void testFairyRingGatingAndPohCatalog()
    {
        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        quests.put(Quest.FAIRYTALE_II__CURE_A_QUEEN, QuestState.IN_PROGRESS);
        quests.put(Quest.LOST_CITY, QuestState.FINISHED);

        AccountTransportSnapshot noStaff = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .questStates(quests)
                .build();
        RoutePathfinderConfig ownedCfg = new RoutePathfinderConfig() {};
        assertFalse(hasAnyType(RouteTransportEvaluator.evaluate(staticData, noStaff, ownedCfg), TransportType.FAIRY_RING));

        AccountTransportSnapshot eliteDiary = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .questStates(quests)
                .varbits(Map.of(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE, 1))
                .build();
        assertTrue(hasAnyType(RouteTransportEvaluator.evaluate(staticData, eliteDiary, ownedCfg), TransportType.FAIRY_RING));

        AccountTransportSnapshot bankedStaff = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .questStates(quests)
                .bankMirrorAvailable(true)
                .bankItems(Map.of(ItemID.DRAMEN_STAFF, 1))
                .build();
        assertTrue(hasAnyType(RouteTransportEvaluator.evaluate(staticData, bankedStaff, ownedCfg), TransportType.FAIRY_RING));

        // Verify POH catalog parses portals, nexus, jewellery box, mounted glory, fairy ring & exit tile
        RoutePohCatalog.PohConfigSnapshot poh = RoutePohCatalog.PohConfigSnapshot.builder()
                .exitPortalTile(new WorldPoint(2000, 5700, 0))
                .portals(List.of(PohPortal.LUNAR_ISLE))
                .nexusPortals(List.of(NexusPortal.VARROCK))
                .jewelleryBox(JewelleryBoxType.ORNATE)
                .mountedGlory(true)
                .fairyRing(true)
                .build();
        Map<WorldPoint, Set<Transport>> pohMap = RoutePohCatalog.buildPohTransports(
                poh, staticData.getBaseTransports(), 1, true, false);
        assertTrue(pohMap.containsKey(new WorldPoint(2000, 5700, 0)));
        assertTrue(pohMap.containsKey(null));
        boolean hasTeleToHouseWithRunes = pohMap.get(null).stream()
                .anyMatch(t -> "Teleport to House".equals(t.getDisplayInfo()) && !t.getItemRequirements().isEmpty());
        assertTrue("Teleport to House must carry rune requirements", hasTeleToHouseWithRunes);
        assertFalse(RoutePohCatalog.parseEnumList("VARROCK,NOT_A_REAL_ENUM", NexusPortal.class).isEmpty());
        assertEquals(new WorldPoint(2000, 5700, 0), RoutePohCatalog.parseWorldPoint("2000, 5700, 0"));
        assertEquals(Collections.emptyList(), RoutePohCatalog.parseEnumList("", PohPortal.class));
    }

    private static Transport findOriginlessTeleport(RouteTransportEvaluator.EvaluatedGraph graph, String displayInfo)
    {
        for (Map.Entry<Transport, RouteTeleportSource> entry : graph.getTransportSources().entrySet())
        {
            Transport t = entry.getKey();
            if (t.getOrigin() == null && displayInfo.equals(t.getDisplayInfo()))
            {
                return t;
            }
        }
        return null;
    }

    private static boolean hasAnyType(RouteTransportEvaluator.EvaluatedGraph graph, TransportType type)
    {
        return graph.getTransportSources().keySet().stream().anyMatch(t -> t.getType() == type);
    }
}
