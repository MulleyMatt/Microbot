package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.routepathfinder.RouteSlayerCatalog.SlayerSpawnLocation;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathTerminationReason;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.Pathfinder;
import net.runelite.client.plugins.slayer.Task;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RouteSlayerCatalogTest
{
    private static RouteSlayerCatalog catalog;
    private static RouteStaticData staticData;
    private static CollisionMap collisionMap;

    @BeforeClass
    public static void setUp()
    {
        catalog = RouteSlayerCatalog.getInstance();
        staticData = RouteStaticData.getInstance();
        collisionMap = new CollisionMap(staticData.getMapData());
    }

    @Test
    public void testAllTaskEnumEntriesResolveToCleanLocations()
    {
        List<String> failures = new ArrayList<>();
        for (Task task : Task.values())
        {
            RouteSlayerTaskState state = new RouteSlayerTaskState(task.getName(), 50, null, 0, false);
            List<SlayerSpawnLocation> locs = catalog.resolveLocations(state);
            if (locs.isEmpty())
            {
                failures.add("NO_LOC: " + task.getName());
                continue;
            }
            if (locs.size() > RouteSlayerCatalog.MAX_SUBMENU_LOCATIONS)
            {
                failures.add("OVER_CAP(" + locs.size() + "): " + task.getName());
            }
            for (SlayerSpawnLocation loc : locs)
            {
                String dn = loc.getDisplayName();
                if (dn == null || dn.trim().isEmpty())
                {
                    failures.add("EMPTY_NAME: " + task.getName());
                }
                else
                {
                    String lower = dn.toLowerCase(Locale.ROOT);
                    if (dn.contains("|") || lower.equals("default") || lower.equals("pet rock"))
                    {
                        failures.add("DIRTY_NAME(" + dn + "): " + task.getName());
                    }
                }
                if (loc.getTargetPoint() == null)
                {
                    failures.add("NULL_POINT(" + dn + "): " + task.getName());
                }
            }
        }
        assertTrue("Task catalog failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void testSnapToWalkableAnyPlaneRecoversSlayerTowerBasement()
    {
        // npcs_locations.json stores Slayer Tower basement with plane 0, but actual map floor is plane 3.
        WorldPoint exportedWrongPlane = new WorldPoint(3427, 9965, 0);
        WorldPoint snapped = RouteTileSnapper.snapToWalkableAnyPlane(
                collisionMap, exportedWrongPlane, RouteTileSnapper.DEFAULT_MAX_RADIUS);
        assertNotNull("Should recover walkable tile on plane 3", snapped);
        assertEquals(3, snapped.getPlane());
        assertFalse("Recovered tile should be walkable",
                collisionMap.isBlocked(snapped.getX(), snapped.getY(), snapped.getPlane()));

        // Unmapped region returns target unchanged.
        WorldPoint unmapped = new WorldPoint(100, 100, 0);
        assertEquals(unmapped, RouteTileSnapper.snapToWalkableAnyPlane(collisionMap, unmapped, 4));
    }

    @Test
    public void testSnapToWalkableAnyPlaneReturnsNullWhenAllPlanesBlocked()
    {
        CollisionMap blockedMap = org.mockito.Mockito.mock(CollisionMap.class);
        WorldPoint target = new WorldPoint(3200, 3200, 0);
        org.mockito.Mockito.when(blockedMap.hasRegion(3200, 3200)).thenReturn(true);
        org.mockito.Mockito.when(blockedMap.isBlocked(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(true);
        assertEquals(null, RouteTileSnapper.snapToWalkableAnyPlane(blockedMap, target, 2));
    }

    @Test
    public void testKeyTasksSnapToWalkableTiles()
    {
        List<String> taskNames = Arrays.asList(
                "Abyssal demons", "Gargoyles", "Nechryael", "Bloodveld", "Fire giants",
                "Hellhounds", "Dust devils", "Smoke devils", "Cave kraken", "Araxytes",
                "Greater demons", "Hydras", "Cerberus", "Vorkath", "Zulrah",
                "Barrows Brothers", "Vardorvis", "Duke Sucellus", "The Leviathan",
                "The Whisperer", "The Phantom Muspah", "Frost dragons",
                "Custodian Stalkers", "Warped Creatures", "Sourhogs", "Gryphons", "Aquanites"
        );
        List<String> unwalkable = new ArrayList<>();
        for (String name : taskNames)
        {
            List<SlayerSpawnLocation> locs = catalog.resolveLocations(
                    new RouteSlayerTaskState(name, 100, null, 0, false));
            assertFalse("Expected locations for " + name, locs.isEmpty());
            for (SlayerSpawnLocation loc : locs)
            {
                WorldPoint snapped = RouteTileSnapper.snapToWalkableAnyPlane(
                        collisionMap, loc.getTargetPoint(), RouteTileSnapper.DEFAULT_MAX_RADIUS);
                if (snapped == null)
                {
                    unwalkable.add(name + " -> " + loc.getDisplayName() + " @ " + loc.getTargetPoint());
                }
            }
        }
        assertTrue("Unwalkable task targets:\n" + String.join("\n", unwalkable), unwalkable.isEmpty());
    }

    @Test
    public void testEndToEndRoutingReachesKeySlayerDestinations()
    {
        AccountTransportSnapshot maxed = buildMaxedSnapshot();
        RoutePathfinderConfig cfg = new RoutePathfinderConfig()
        {
            @Override
            public RouteTeleportMode teleportMode()
            {
                return RouteTeleportMode.ALL_ACCOUNT_UNLOCKED;
            }

            @Override
            public int calculationCutoffTicks()
            {
                return 20;
            }
        };
        WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);

        assertReachable(lumbridge, findLocation("Abyssal demons", "Slayer Tower (basement)"), maxed, cfg);
        assertReachable(lumbridge, findLocation("Abyssal demons", "Catacombs of Kourend"), maxed, cfg);
        assertReachable(lumbridge, findLocation("Smoke devils", "Smoke Devil Dungeon"), maxed, cfg);
        assertReachable(lumbridge, findLocation("Cave kraken", "Kraken Cove"), maxed, cfg);
        assertReachable(lumbridge, findLocation("Araxytes", "Morytania Spider Cave"), maxed, cfg);
        assertReachable(lumbridge, findLocation("Frost dragons", "Grimstone Dungeon"), maxed, cfg);
    }

    @Test
    public void testKonarFilteringAndFallback()
    {
        // Exact match -> 1 entry
        List<SlayerSpawnLocation> catacombs = catalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 120, "Kourend Catacombs", 9, false));
        assertEquals(1, catacombs.size());
        assertEquals("Catacombs of Kourend", catacombs.get(0).getDisplayName());

        // Slayer Tower -> upper floor + basement (2 entries)
        List<SlayerSpawnLocation> slayerTower = catalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 120, "Morytania Slayer Tower", 9, false));
        assertEquals(2, slayerTower.size());

        // Unknown area -> falls back to full list
        List<SlayerSpawnLocation> all = catalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 120, null, 0, false));
        List<SlayerSpawnLocation> fallback = catalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 120, "Nonexistent Secret Vault", 9, false));
        assertEquals(all.size(), fallback.size());
    }

    @Test
    public void testKrystiliaFilteringAndWildyTagFormatting()
    {
        SlayerSpawnLocation wildyLoc = new SlayerSpawnLocation(
                "Revenant Caves", "Revenant Caves", new WorldPoint(3220, 10084, 0), true, 10);
        SlayerSpawnLocation wildyNamedLoc = new SlayerSpawnLocation(
                "Wilderness Slayer Cave", "Wilderness Slayer Cave", new WorldPoint(3385, 10052, 0), true, 10);
        SlayerSpawnLocation safeLoc = new SlayerSpawnLocation(
                "Catacombs of Kourend", "Catacombs of Kourend", new WorldPoint(1669, 10054, 0), false, 10);

        RouteSlayerCatalog testCatalog = RouteSlayerCatalog.forTest(Map.of(
                "abyssal demons", Arrays.asList(safeLoc, wildyLoc, wildyNamedLoc)));

        List<SlayerSpawnLocation> krystilia = testCatalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 80, null, RouteSlayerTaskState.MASTER_KRYSTILIA, false));
        assertEquals(2, krystilia.size());
        assertTrue(krystilia.stream().allMatch(SlayerSpawnLocation::isWilderness));
        assertEquals("Revenant Caves", krystilia.get(0).formatMenuLabel(true));

        List<SlayerSpawnLocation> duradel = testCatalog.resolveLocations(
                new RouteSlayerTaskState("Abyssal demons", 80, null, 0, false));
        assertEquals(3, duradel.size());
        // Non-wilderness sorted first
        assertFalse(duradel.get(0).isWilderness());
        assertEquals("Catacombs of Kourend", duradel.get(0).formatMenuLabel(false));
        assertEquals("Revenant Caves (Wildy)", duradel.get(1).formatMenuLabel(false));
        // Don't double-label when "Wilderness" is already in the display name
        assertEquals("Wilderness Slayer Cave", duradel.get(2).formatMenuLabel(false));
    }

    @Test
    public void testSubmenuCapIsEnforced()
    {
        List<SlayerSpawnLocation> many = new ArrayList<>();
        for (int i = 0; i < 35; i++)
        {
            many.add(new SlayerSpawnLocation(
                    "Spot " + i, "Spot " + i, new WorldPoint(3200 + i, 3200, 0), false, i));
        }
        RouteSlayerCatalog testCatalog = RouteSlayerCatalog.forTest(Map.of("goblins", many));
        List<SlayerSpawnLocation> resolved = testCatalog.resolveLocations(
                new RouteSlayerTaskState("Goblins", 50, null, 0, false));
        assertEquals(RouteSlayerCatalog.MAX_SUBMENU_LOCATIONS, resolved.size());
    }

    private static SlayerSpawnLocation findLocation(String taskName, String displayContains)
    {
        List<SlayerSpawnLocation> locs = catalog.resolveLocations(
                new RouteSlayerTaskState(taskName, 100, null, 0, false));
        for (SlayerSpawnLocation loc : locs)
        {
            if (loc.getDisplayName().toLowerCase(Locale.ROOT).contains(displayContains.toLowerCase(Locale.ROOT)))
            {
                return loc;
            }
        }
        throw new AssertionError("Location containing '" + displayContains + "' not found for " + taskName);
    }

    private static void assertReachable(
            WorldPoint start,
            SlayerSpawnLocation loc,
            AccountTransportSnapshot snapshot,
            RoutePathfinderConfig cfg)
    {
        WorldPoint target = RouteTileSnapper.snapToWalkableAnyPlane(
                collisionMap, loc.getTargetPoint(), RouteTileSnapper.DEFAULT_MAX_RADIUS);
        assertNotNull("Expected walkable tile for " + loc.getDisplayName(), target);
        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);
        Pathfinder pf = new Pathfinder(graph.getEngineConfig(), start, Set.of(target));
        pf.run();
        assertEquals("Expected TARGET_REACHED for " + loc.getDisplayName() + " @ " + target,
                PathTerminationReason.TARGET_REACHED, pf.getTerminationReason());
        assertFalse("Path should be non-empty for " + loc.getDisplayName(), pf.getPath().isEmpty());
    }

    private static AccountTransportSnapshot buildMaxedSnapshot()
    {
        int[] effective = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        Arrays.fill(effective, 99);
        int[] real = new int[Skill.values().length];
        Arrays.fill(real, 99);

        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        for (Quest q : Quest.values())
        {
            quests.put(q, QuestState.FINISHED);
        }

        Map<Integer, Integer> varbits = new HashMap<>();
        varbits.put(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.MORYTANIA_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.KOUREND_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.KOUREND_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.FREMENNIK_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.WESTERN_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.WESTERN_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.DESERT_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.DESERT_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.FALADOR_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.VARROCK_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.KANDARIN_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.KANDARIN_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.ATJUN_HARD_DONE, 1);
        varbits.put(VarbitID.KARAMJA_DIARY_ELITE_COMPLETE, 1);
        varbits.put(VarbitID.WILDERNESS_DIARY_HARD_COMPLETE, 1);
        varbits.put(VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE, 1);

        return AccountTransportSnapshot.builder()
                .membersWorld(true)
                .effectiveLevels(effective)
                .realSkillLevels(real)
                .questStates(quests)
                .varbits(varbits)
                .bankMirrorAvailable(true)
                .carriedItems(Map.of(11866, 1, 21268, 1))
                .build();
    }
}
