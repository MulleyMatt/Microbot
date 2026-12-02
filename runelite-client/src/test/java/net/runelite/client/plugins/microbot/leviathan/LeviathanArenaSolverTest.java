package net.runelite.client.plugins.microbot.leviathan;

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

public class LeviathanArenaSolverTest
{
    private static final WorldPoint BOSS_SW = new WorldPoint(2078, 6369, 0);

    private static Set<WorldPoint> buildOpenWalkableFloor()
    {
        Set<WorldPoint> tiles = new LinkedHashSet<>();
        for (int x = LeviathanArenaSolver.ZONE_MIN_X; x <= LeviathanArenaSolver.ZONE_MAX_X; x++)
        {
            for (int y = LeviathanArenaSolver.ZONE_MIN_Y; y <= LeviathanArenaSolver.ZONE_MAX_Y; y++)
            {
                WorldPoint wp = new WorldPoint(x, y, 0);
                if (LeviathanArenaSolver.distanceToFootprint(wp, BOSS_SW, 7) > 0)
                {
                    tiles.add(wp);
                }
            }
        }
        return tiles;
    }

    @Test
    public void testZoneDetectionAndMeleeBiteRing()
    {
        assertTrue(LeviathanArenaSolver.isInLeviathanZone(new WorldPoint(2081, 6372, 0)));
        assertTrue(LeviathanArenaSolver.isInLeviathanZone(LeviathanArenaSolver.QUEST_EXIT_HANDHOLDS));
        assertFalse(LeviathanArenaSolver.isInLeviathanZone(new WorldPoint(2081, 6372, 1)));
        assertFalse(LeviathanArenaSolver.isInLeviathanZone(new WorldPoint(3222, 3218, 0)));

        Set<WorldPoint> footprint = LeviathanArenaSolver.getFootprintTiles(BOSS_SW, 7);
        assertEquals(49, footprint.size());

        Set<WorldPoint> ring = LeviathanArenaSolver.getMeleeBiteRingTiles(BOSS_SW, 7);
        assertEquals(32, ring.size()); // 4 * 7 + 4 corners

        // Diagonal corners and cardinal edges are inside melee bite ring
        assertTrue(ring.contains(new WorldPoint(2077, 6368, 0)));
        assertTrue(ring.contains(new WorldPoint(2085, 6376, 0)));
        assertTrue(ring.contains(new WorldPoint(2077, 6372, 0)));
        assertTrue(LeviathanArenaSolver.isInMeleeBiteRange(new WorldPoint(2077, 6368, 0), BOSS_SW, 7));

        // Interior pool tile and 2-tile-away tile are excluded
        assertFalse(ring.contains(new WorldPoint(2080, 6372, 0)));
        assertFalse(ring.contains(new WorldPoint(2076, 6372, 0)));
        assertFalse(LeviathanArenaSolver.isInMeleeBiteRange(new WorldPoint(2076, 6372, 0), BOSS_SW, 7));
    }

    @Test
    public void testPathfinderAoeNormalAndAwakenedSizes()
    {
        // Size-3 Pathfinder NPC anchored at (2070, 6374) -> center at (2071, 6375)
        WorldPoint pfSwSize3 = new WorldPoint(2070, 6374, 0);
        Set<WorldPoint> normal5x5 = LeviathanArenaSolver.getPathfinderAoETiles(pfSwSize3, 3, 5);
        assertEquals(25, normal5x5.size());
        assertTrue(normal5x5.contains(new WorldPoint(2069, 6373, 0)));
        assertTrue(normal5x5.contains(new WorldPoint(2073, 6377, 0)));
        assertFalse(normal5x5.contains(new WorldPoint(2068, 6375, 0)));

        Set<WorldPoint> awakened7x7 = LeviathanArenaSolver.getPathfinderAoETiles(pfSwSize3, 3, 7);
        assertEquals(49, awakened7x7.size());
        assertTrue(awakened7x7.contains(new WorldPoint(2068, 6372, 0)));
        assertTrue(awakened7x7.contains(new WorldPoint(2074, 6378, 0)));

        // Size-1 Pathfinder NPC anchored at (2071, 6375)
        WorldPoint pfSwSize1 = new WorldPoint(2071, 6375, 0);
        Set<WorldPoint> normalFromSize1 = LeviathanArenaSolver.getPathfinderAoETiles(pfSwSize1, 1, 5);
        assertEquals(normal5x5, normalFromSize1);
        assertTrue(LeviathanArenaSolver.isInsidePathfinderAoE(new WorldPoint(2069, 6375, 0), pfSwSize1, 1, 5));
        assertFalse(LeviathanArenaSolver.isInsidePathfinderAoE(new WorldPoint(2068, 6375, 0), pfSwSize1, 1, 5));
    }

    @Test
    public void testStunnedBacksideZoneOrientationMath()
    {
        Set<WorldPoint> walkable = buildOpenWalkableFloor();

        // Boss facing West (512 JAU) -> backside is East (+X)
        Set<WorldPoint> eastBackside = LeviathanArenaSolver.computeBacksideAttackTiles(BOSS_SW, 7, 512, walkable, Collections.emptySet());
        assertFalse(eastBackside.isEmpty());
        assertTrue(eastBackside.contains(new WorldPoint(2086, 6372, 0)));
        assertFalse(eastBackside.contains(new WorldPoint(2076, 6372, 0)));
        // Excludes melee bite ring (2085, 6372)
        assertFalse(eastBackside.contains(new WorldPoint(2085, 6372, 0)));

        // Boss facing South (0 JAU) -> backside is North (+Y)
        Set<WorldPoint> northBackside = LeviathanArenaSolver.computeBacksideAttackTiles(BOSS_SW, 7, 0, walkable, Collections.emptySet());
        assertTrue(northBackside.contains(new WorldPoint(2081, 6377, 0)));
        assertFalse(northBackside.contains(new WorldPoint(2081, 6367, 0)));

        // Boss facing North (1024 JAU) -> backside is South (-Y)
        Set<WorldPoint> southBackside = LeviathanArenaSolver.computeBacksideAttackTiles(BOSS_SW, 7, 1024, walkable, Collections.emptySet());
        assertTrue(southBackside.contains(new WorldPoint(2081, 6367, 0)));
        assertFalse(southBackside.contains(new WorldPoint(2081, 6377, 0)));

        // Boss facing East (1536 JAU) -> backside is West (-X)
        Set<WorldPoint> westBackside = LeviathanArenaSolver.computeBacksideAttackTiles(BOSS_SW, 7, 1536, walkable, Collections.emptySet());
        assertTrue(westBackside.contains(new WorldPoint(2076, 6372, 0)));
        assertFalse(westBackside.contains(new WorldPoint(2086, 6372, 0)));
    }

    @Test
    public void testSmokeBlastBoulderShieldingAndSafeTiles()
    {
        // Boss center is (2081, 6372); boulder to the West at (2075, 6372)
        Set<WorldPoint> boulders = Collections.singleton(new WorldPoint(2075, 6372, 0));
        Set<WorldPoint> walkable = buildOpenWalkableFloor();

        assertTrue(LeviathanArenaSolver.isShieldedFromSmokeBlast(new WorldPoint(2074, 6372, 0), BOSS_SW, 7, boulders));
        assertTrue(LeviathanArenaSolver.isShieldedFromSmokeBlast(new WorldPoint(2073, 6372, 0), BOSS_SW, 7, boulders));
        // Standing on the boulder or in front of the boulder is not shielded
        assertFalse(LeviathanArenaSolver.isShieldedFromSmokeBlast(new WorldPoint(2075, 6372, 0), BOSS_SW, 7, boulders));
        assertFalse(LeviathanArenaSolver.isShieldedFromSmokeBlast(new WorldPoint(2076, 6372, 0), BOSS_SW, 7, boulders));
        // Too far behind boulder (>4 tiles) is not accepted
        assertFalse(LeviathanArenaSolver.isShieldedFromSmokeBlast(new WorldPoint(2070, 6372, 0), BOSS_SW, 7, boulders));

        List<WorldPoint> safe = LeviathanArenaSolver.findSmokeBlastSafeTiles(
                new WorldPoint(2074, 6370, 0),
                BOSS_SW,
                7,
                boulders,
                Collections.singleton(new WorldPoint(2074, 6372, 0)),
                walkable,
                2
        );
        assertFalse(safe.isEmpty());
        assertFalse(safe.contains(new WorldPoint(2074, 6372, 0)));
        assertTrue(LeviathanArenaSolver.isShieldedFromSmokeBlast(safe.get(0), BOSS_SW, 7, boulders));
    }

    @Test
    public void testDynamicSafeTilesEnragePathfinderAndFirstSpecialPrediction()
    {
        Set<WorldPoint> walkable = buildOpenWalkableFloor();
        WorldPoint player = new WorldPoint(2074, 6372, 0);
        Set<WorldPoint> rocks = Collections.singleton(player);
        Set<WorldPoint> lightning = Collections.singleton(new WorldPoint(2074, 6373, 0));
        Set<WorldPoint> tornado = LeviathanArenaSolver.getTornadoDangerTiles(new WorldPoint(2075, 6372, 0), 1);
        Set<WorldPoint> pfAoe = LeviathanArenaSolver.getPathfinderAoETiles(new WorldPoint(2070, 6373, 0), 3, 5);

        List<WorldPoint> safe = LeviathanArenaSolver.findDynamicSafeTiles(
                player,
                BOSS_SW,
                7,
                rocks,
                lightning,
                Collections.emptySet(),
                tornado,
                pfAoe,
                true,
                walkable,
                2
        );
        assertFalse(safe.isEmpty());
        WorldPoint best = safe.get(0);
        assertTrue(pfAoe.contains(best));
        assertFalse(rocks.contains(best));
        assertFalse(lightning.contains(best));
        assertFalse(tornado.contains(best));
        assertFalse(LeviathanArenaSolver.isInMeleeBiteRange(best, BOSS_SW, 7));

        // First roar debris prediction: East/West -> Lightning Barrage; North/South -> Smoke Blast
        assertEquals(
                LeviathanPhase.PredictedSpecial.LIGHTNING_BARRAGE,
                LeviathanArenaSolver.predictFirstSpecialFromDebris(
                        BOSS_SW,
                        7,
                        Arrays.asList(new WorldPoint(2073, 6372, 0), new WorldPoint(2089, 6372, 0))
                )
        );
        assertEquals(
                LeviathanPhase.PredictedSpecial.SMOKE_BLAST,
                LeviathanArenaSolver.predictFirstSpecialFromDebris(
                        BOSS_SW,
                        7,
                        Arrays.asList(new WorldPoint(2081, 6363, 0), new WorldPoint(2081, 6381, 0))
                )
        );
        assertEquals(LeviathanPhase.PredictedSpecial.SMOKE_BLAST, LeviathanPhase.PredictedSpecial.LIGHTNING_BARRAGE.alternate());
        assertEquals(LeviathanPhase.PredictedSpecial.LIGHTNING_BARRAGE, LeviathanPhase.PredictedSpecial.SMOKE_BLAST.alternate());
    }
}
