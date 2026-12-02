package net.runelite.client.plugins.microbot.whisperer;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WhispererArenaSolverTest
{
    @Test
    public void testCathedralZoneAndMeleeRing()
    {
        assertTrue(WhispererArenaSolver.isInCathedralZone(WhispererArenaSolver.ARENA_CENTER));
        assertFalse(WhispererArenaSolver.isInCathedralZone(new WorldPoint(2610, 6369, 0))); // Science district
        assertFalse(WhispererArenaSolver.isInCathedralZone(new WorldPoint(2656, 6410, 0))); // Residential district
        assertFalse(WhispererArenaSolver.isInCathedralZone(new WorldPoint(2656, 6369, 1))); // Wrong plane

        WorldPoint bossSw = new WorldPoint(2655, 6368, 0);
        Set<WorldPoint> body = WhispererArenaSolver.getBossOccupiedTiles(bossSw, 3);
        assertEquals(9, body.size());
        assertTrue(body.contains(new WorldPoint(2656, 6369, 0)));

        Set<WorldPoint> ring = WhispererArenaSolver.getMeleeDangerRing(bossSw, 3);
        assertEquals(16, ring.size());
        assertFalse(ring.contains(new WorldPoint(2656, 6369, 0)));
        assertTrue(ring.contains(new WorldPoint(2654, 6367, 0)));
        assertTrue(ring.contains(new WorldPoint(2658, 6371, 0)));

        assertTrue(WhispererArenaSolver.isInMeleeRange(new WorldPoint(2654, 6369, 0), bossSw, 3));
        assertFalse(WhispererArenaSolver.isInMeleeRange(new WorldPoint(2653, 6369, 0), bossSw, 3));
        assertEquals(5, WhispererArenaSolver.chebyshevDistanceToBoss(new WorldPoint(2650, 6369, 0), bossSw, 3));
    }

    @Test
    public void testTentacleRayProjectionAndLDodgeSolver()
    {
        WorldPoint anchor = new WorldPoint(2656, 6362, 0);
        List<WorldPoint> xCenters = Arrays.asList(
                new WorldPoint(2652, 6358, 0),
                new WorldPoint(2660, 6358, 0),
                new WorldPoint(2652, 6366, 0),
                new WorldPoint(2660, 6366, 0)
        );
        Set<WorldPoint> danger = WhispererArenaSolver.computeTentacleDangerTiles(anchor, xCenters);
        assertTrue(danger.contains(anchor));
        assertTrue(danger.contains(new WorldPoint(2654, 6360, 0)));
        assertTrue(danger.contains(new WorldPoint(2658, 6364, 0)));
        // L-movement tile (2, 1) from anchor is NOT on X-tentacle rays
        WorldPoint lMove = new WorldPoint(2658, 6363, 0);
        assertFalse(danger.contains(lMove));

        Set<WorldPoint> walkable = buildWalkableBox(2645, 2668, 6355, 6380);
        WorldPoint bossSw = new WorldPoint(2655, 6370, 0);
        List<WorldPoint> dodgeTiles = WhispererArenaSolver.findTentacleDodgeTiles(
                anchor,
                bossSw,
                3,
                danger,
                walkable,
                2
        );
        assertFalse(dodgeTiles.isEmpty());
        for (WorldPoint safe : dodgeTiles)
        {
            assertFalse(danger.contains(safe));
            assertFalse(WhispererArenaSolver.isInMeleeRange(safe, bossSw, 3));
        }
    }

    @Test
    public void testScreechPillarQuantizationSafeZoneAndOrdering()
    {
        // Normal / Quest (max 60 HP)
        assertEquals(-1, WhispererArenaSolver.quantizePillarHp(-1, 30, 60));
        assertEquals(20, WhispererArenaSolver.quantizePillarHp(10, 30, 60));
        assertEquals(40, WhispererArenaSolver.quantizePillarHp(20, 30, 60));
        assertEquals(60, WhispererArenaSolver.quantizePillarHp(30, 30, 60));

        // Awakened (max 100 HP)
        assertEquals(80, WhispererArenaSolver.quantizePillarHp(24, 30, 100));
        assertEquals(100, WhispererArenaSolver.quantizePillarHp(30, 30, 100));

        WorldPoint pillar60 = new WorldPoint(2658, 6368, 0);
        Set<WorldPoint> safeZone = WhispererArenaSolver.getPillarSafeTiles(pillar60);
        assertEquals(4, safeZone.size());
        assertTrue(WhispererArenaSolver.isBehindPillar(new WorldPoint(2658, 6370, 0), pillar60));
        assertTrue(WhispererArenaSolver.isBehindPillar(new WorldPoint(2659, 6371, 0), pillar60));
        assertFalse(WhispererArenaSolver.isBehindPillar(new WorldPoint(2658, 6369, 0), pillar60)); // Inside pillar
        assertFalse(WhispererArenaSolver.isBehindPillar(new WorldPoint(2658, 6372, 0), pillar60)); // Too far north

        WhispererArenaSolver.PillarState p20Near = new WhispererArenaSolver.PillarState(new WorldPoint(2657, 6364, 0), 20, true);
        WhispererArenaSolver.PillarState p20Far = new WhispererArenaSolver.PillarState(new WorldPoint(2644, 6364, 0), 20, true);
        WhispererArenaSolver.PillarState p40 = new WhispererArenaSolver.PillarState(new WorldPoint(2658, 6366, 0), 40, true);
        WhispererArenaSolver.PillarState p60State = new WhispererArenaSolver.PillarState(pillar60, 60, true);

        List<WhispererArenaSolver.PillarState> ordered = WhispererArenaSolver.orderPillarsForScreech(
                Arrays.asList(p60State, p20Far, p40, p20Near),
                3,
                new WorldPoint(2656, 6362, 0)
        );
        assertEquals(3, ordered.size());
        assertEquals(p20Near, ordered.get(0));
        assertEquals(p40, ordered.get(1));
        assertEquals(p60State, ordered.get(2));
        assertTrue(WhispererArenaSolver.isBehindAnyPillar(new WorldPoint(2659, 6370, 0), ordered));
    }

    @Test
    public void testCorruptedSeedsOrderingVenatorEndpointsAndBindSkip()
    {
        WorldPoint start = new WorldPoint(2656, 6366, 0);
        List<WorldPoint> seeds = Arrays.asList(
                new WorldPoint(2662, 6366, 0),
                new WorldPoint(2657, 6366, 0),
                new WorldPoint(2659, 6366, 0)
        );
        List<WorldPoint> route = WhispererArenaSolver.orderSeedsByNearest(start, seeds);
        assertEquals(Arrays.asList(
                new WorldPoint(2657, 6366, 0),
                new WorldPoint(2659, 6366, 0),
                new WorldPoint(2662, 6366, 0)
        ), route);

        // Collinear line of 3 souls: (2652, 6372), (2654, 6372), (2656, 6372)
        Set<WorldPoint> endpoints = WhispererArenaSolver.findVenatorRicochetEndpoints(Arrays.asList(
                new WorldPoint(2652, 6372, 0),
                new WorldPoint(2654, 6372, 0),
                new WorldPoint(2656, 6372, 0),
                new WorldPoint(2660, 6365, 0)
        ));
        assertTrue(endpoints.contains(new WorldPoint(2652, 6372, 0)));
        assertTrue(endpoints.contains(new WorldPoint(2656, 6372, 0)));
        assertFalse(endpoints.contains(new WorldPoint(2654, 6372, 0)));
        assertFalse(endpoints.contains(new WorldPoint(2660, 6365, 0)));

        WorldPoint bossSw = new WorldPoint(2655, 6368, 0);
        Set<WorldPoint> walkable = buildWalkableBox(2640, 2672, 6352, 6388);
        List<WorldPoint> bindTiles = WhispererArenaSolver.findBindSkipSafeTiles(
                new WorldPoint(2656, 6364, 0),
                bossSw,
                3,
                walkable,
                4
        );
        assertFalse(bindTiles.isEmpty());
        for (WorldPoint tile : bindTiles)
        {
            assertTrue(WhispererArenaSolver.chebyshevDistanceToBoss(tile, bossSw, 3) >= 10);
        }
    }

    private static Set<WorldPoint> buildWalkableBox(int minX, int maxX, int minY, int maxY)
    {
        Set<WorldPoint> set = new LinkedHashSet<>();
        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
            {
                set.add(new WorldPoint(x, y, 0));
            }
        }
        return set;
    }
}
