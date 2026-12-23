package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute.RouteStep;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportType;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathTerminationReason;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.Pathfinder;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RoutePathfindingIntegrationTest
{
    private static RouteStaticData staticData;

    @BeforeClass
    public static void loadStaticData()
    {
        staticData = RouteStaticData.getInstance();
    }

    @Test
    public void testShortestPathUsesUnlockedBankedRingOfDueling()
    {
        WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
        WorldPoint castleWarsBank = new WorldPoint(2443, 3083, 0);

        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .bankMirrorAvailable(true)
                .bankItems(Map.of(2552, 1)) // Ring of dueling (8) in bank
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);

        Pathfinder pf = new Pathfinder(graph.getEngineConfig(), lumbridge, Set.of(castleWarsBank));
        pf.run();

        assertTrue("Pathfinder should finish", pf.isDone());
        assertEquals(PathTerminationReason.TARGET_REACHED, pf.getTerminationReason());
        assertFalse("Path should not be empty", pf.getPath().isEmpty());

        List<RouteStep> steps = ActiveRoute.extractSteps(pf.getPathEdges(), graph.getTransportSources());
        assertFalse("Route should use at least one teleport step", steps.isEmpty());
        RouteStep first = steps.get(0);
        assertEquals("Ring of dueling: Castle Wars", first.getLabel());
        assertEquals(RouteTeleportSource.BANK, first.getSource());
        assertTrue("Teleport route should be much shorter than walking", pf.getPath().size() < 40);
    }

    @Test
    public void testShortestPathUsesSpellWhenRunesCarried()
    {
        WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
        WorldPoint varrockSquare = new WorldPoint(3213, 3424, 0);

        int[] levels = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels[Skill.MAGIC.ordinal()] = 25;

        AccountTransportSnapshot snapshot = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .activeSpellbook(0)
                .effectiveLevels(levels)
                .carriedItems(Map.of(
                        556, 3, // Air rune
                        554, 1, // Fire rune
                        563, 1  // Law rune
                ))
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph graph = RouteTransportEvaluator.evaluate(staticData, snapshot, cfg);

        Pathfinder pf = new Pathfinder(graph.getEngineConfig(), lumbridge, Set.of(varrockSquare));
        pf.run();

        assertEquals(PathTerminationReason.TARGET_REACHED, pf.getTerminationReason());
        List<RouteStep> steps = ActiveRoute.extractSteps(pf.getPathEdges(), graph.getTransportSources());
        assertFalse(steps.isEmpty());
        assertEquals("Varrock Teleport", steps.get(0).getLabel());
        assertEquals(RouteTeleportSource.SPELLBOOK, steps.get(0).getSource());
    }

    @Test
    public void testTileSnapperWalkableAndBlocked()
    {
        CollisionMap map = new CollisionMap(staticData.getMapData());
        WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
        assertEquals(lumbridge, RouteTileSnapper.snapToWalkable(map, lumbridge, 16));

        // Lumbridge river water tile snaps onto dry land nearby.
        WorldPoint waterTile = new WorldPoint(3242, 3220, 0);
        WorldPoint snapped = RouteTileSnapper.snapToWalkable(map, waterTile, 16);
        assertNotNull(snapped);
        assertFalse("Snapped tile should be walkable", map.isBlocked(snapped.getX(), snapped.getY(), snapped.getPlane()));
    }

    @Test
    public void testActiveRouteProgressAndOffRouteDetection()
    {
        WorldPoint p0 = new WorldPoint(3200, 3200, 0);
        WorldPoint p1 = new WorldPoint(3201, 3200, 0);
        WorldPoint p2 = new WorldPoint(3202, 3200, 0);
        WorldPoint p3 = new WorldPoint(2440, 3090, 0); // Teleported
        WorldPoint p4 = new WorldPoint(2441, 3090, 0);

        ActiveRoute route = new ActiveRoute(
                p0, p4, false,
                Arrays.asList(p0, p1, p2, p3, p4),
                Collections.emptyList(), Collections.emptyList(),
                PathTerminationReason.TARGET_REACHED, false,
                RouteTeleportMode.OWNED_AND_UNLOCKED, true, 1L);

        assertEquals(1, route.findProgressIndex(p1, 0));
        // Teleporting far ahead should jump progress index directly to the post-teleport segment.
        assertEquals(3, route.findProgressIndex(p3, 1));
        assertEquals(4, route.findProgressIndex(new WorldPoint(2442, 3090, 0), 3));
        assertFalse(route.isOffRoute(new WorldPoint(3205, 3200, 0), 12));
        assertTrue(route.isOffRoute(new WorldPoint(3300, 3300, 0), 12));
        assertTrue(route.isOffRoute(new WorldPoint(3200, 3200, 1), 12));
    }

    @Test
    public void testGreatConchUsesTownAgilityShortcutInsteadOfTeleportDetour()
    {
        WorldPoint town = new WorldPoint(3178, 2429, 0);
        WorldPoint plateau = new WorldPoint(3195, 2447, 0);

        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        quests.put(Quest.FAIRYTALE_II__CURE_A_QUEEN, QuestState.IN_PROGRESS);
        quests.put(Quest.LOST_CITY, QuestState.FINISHED);
        quests.put(Quest.TROUBLED_TORTUGANS, QuestState.FINISHED);

        int[] levels50 = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels50[Skill.AGILITY.ordinal()] = 50;
        int[] real50 = new int[Skill.values().length];
        real50[Skill.AGILITY.ordinal()] = 50;

        AccountTransportSnapshot snap50 = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .effectiveLevels(levels50)
                .realSkillLevels(real50)
                .questStates(quests)
                .varbits(Map.of(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE, 1))
                .bankMirrorAvailable(true)
                .bankItems(Map.of(11866, 1)) // Slayer ring (8) in bank
                .build();

        RoutePathfinderConfig cfg = new RoutePathfinderConfig() {};
        RouteTransportEvaluator.EvaluatedGraph g50 = RouteTransportEvaluator.evaluate(staticData, snap50, cfg);
        Pathfinder pf50 = new Pathfinder(g50.getEngineConfig(), town, Set.of(plateau));
        pf50.run();

        assertEquals(PathTerminationReason.TARGET_REACHED, pf50.getTerminationReason());
        List<RouteStep> steps50 = ActiveRoute.extractSteps(pf50.getPathEdges(), g50.getTransportSources());
        assertTrue("Route should use the Great Conch 50 Agility cliff shortcut, got: " + steps50.stream()
                        .map(RouteStep::getLabel).collect(java.util.stream.Collectors.toList()),
                steps50.stream().anyMatch(s -> s.getType() == TransportType.AGILITY_SHORTCUT
                        && s.getSource() == RouteTeleportSource.SHORTCUT
                        && "Climb Rocks (50 Agi)".equals(s.getLabel())));
        assertFalse("Route must not detour via Slayer ring: Fremennik",
                steps50.stream().anyMatch(s -> s.getLabel().contains("Slayer ring: Fremennik")));
        assertFalse("Route must not detour via fairy ring CJQ",
                steps50.stream().anyMatch(s -> s.getLabel().contains("CJQ")));
        assertTrue("Shortcut route should be under 40 tiles, got " + pf50.getPath().size(),
                pf50.getPath().size() < 40);

        // At 49 Agility the 50 Agility cliff shortcut must NOT be used.
        int[] levels49 = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        levels49[Skill.AGILITY.ordinal()] = 49;
        int[] real49 = new int[Skill.values().length];
        real49[Skill.AGILITY.ordinal()] = 49;

        AccountTransportSnapshot snap49 = AccountTransportSnapshot.builder()
                .membersWorld(true)
                .effectiveLevels(levels49)
                .realSkillLevels(real49)
                .questStates(quests)
                .varbits(Map.of(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE, 1))
                .bankMirrorAvailable(true)
                .bankItems(Map.of(11866, 1))
                .build();

        RouteTransportEvaluator.EvaluatedGraph g49 = RouteTransportEvaluator.evaluate(staticData, snap49, cfg);
        Pathfinder pf49 = new Pathfinder(g49.getEngineConfig(), town, Set.of(plateau));
        pf49.run();

        List<RouteStep> steps49 = ActiveRoute.extractSteps(pf49.getPathEdges(), g49.getTransportSources());
        assertFalse("49 Agility route must not use Climb Rocks (50 Agi)",
                steps49.stream().anyMatch(s -> "Climb Rocks (50 Agi)".equals(s.getLabel())));
    }
}
