package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VardorvisArenaSolverTest
{
    @Test
    public void testCanonicalSafeTilesInsideArenaAndSymmetric()
    {
        assertEquals(4, VardorvisArenaSolver.CARDINAL_EDGE_TILES.size());
        assertEquals(8, VardorvisArenaSolver.PILLAR_SKIP_TILES.size());
        assertEquals(12, VardorvisArenaSolver.ALL_SAFE_AXE_TILES.size());

        for (WorldPoint tile : VardorvisArenaSolver.ALL_SAFE_AXE_TILES)
        {
            assertTrue("Expected safe tile inside arena: " + tile, VardorvisArenaSolver.isInsideArena(tile));
        }

        assertFalse(VardorvisArenaSolver.isInsideArena(new WorldPoint(1123, 3418, 0)));
        assertFalse(VardorvisArenaSolver.isInsideArena(new WorldPoint(1135, 3418, 0)));
        assertFalse(VardorvisArenaSolver.isInsideArena(new WorldPoint(1129, 3418, 1)));
    }

    @Test
    public void testAxeDirectionInferenceAndPathProjection()
    {
        // West edge 3x3 axe spawning at SW (1123, 3417, 0) -> center (1124, 3418) -> travels East (+1, 0)
        int[] eastDir = VardorvisArenaSolver.inferAxeDirection(new WorldPoint(1123, 3417, 0), 3, null);
        assertArrayEquals(new int[]{1, 0}, eastDir);

        // North-East corner 3x3 axe spawning at SW (1133, 3422, 0) -> center (1134, 3423) -> travels SW (-1, -1)
        int[] swDir = VardorvisArenaSolver.inferAxeDirection(new WorldPoint(1133, 3422, 0), 3, null);
        assertArrayEquals(new int[]{-1, -1}, swDir);

        // Moving axe velocity overrides static heuristic
        int[] movingDir = VardorvisArenaSolver.inferAxeDirection(
                new WorldPoint(1127, 3419, 0),
                3,
                new WorldPoint(1126, 3420, 0)
        );
        assertArrayEquals(new int[]{1, -1}, movingDir);

        VardorvisArenaSolver.AxeSnapshot eastAxe = new VardorvisArenaSolver.AxeSnapshot(
                new WorldPoint(1123, 3417, 0),
                3,
                1,
                0,
                true,
                1
        );
        Set<WorldPoint> path = VardorvisArenaSolver.projectAxePathTiles(eastAxe);
        assertTrue(path.contains(new WorldPoint(1129, 3418, 0)));
        assertTrue(path.contains(new WorldPoint(1134, 3419, 0)));
        assertFalse(path.contains(new WorldPoint(1129, 3421, 0)));
    }

    @Test
    public void testSafeDodgeTileSelectionAvoidsSpikesAxesAndBoss()
    {
        WorldPoint player = new WorldPoint(1129, 3416, 0);
        WorldPoint bossSw = new WorldPoint(1128, 3418, 0); // occupies x:[1128..1129], y:[3418..3419]

        Set<WorldPoint> spikes = new LinkedHashSet<>();
        spikes.add(player);
        spikes.add(new WorldPoint(1130, 3416, 0));

        Set<WorldPoint> axeNow = new LinkedHashSet<>();
        axeNow.add(new WorldPoint(1128, 3416, 0));

        VardorvisArenaSolver.AxeSnapshot axe = new VardorvisArenaSolver.AxeSnapshot(
                new WorldPoint(1123, 3417, 0),
                3,
                1,
                0,
                true,
                1
        );
        Set<WorldPoint> axePath = VardorvisArenaSolver.projectAxePathTiles(axe);
        Set<WorldPoint> walkable = VardorvisArenaSolver.getDefaultWalkableArenaTiles();

        List<WorldPoint> safe = VardorvisArenaSolver.findSafeDodgeTiles(
                player, bossSw, 2, spikes, axeNow, axePath, walkable, 2
        );

        assertFalse(safe.isEmpty());
        for (WorldPoint tile : safe)
        {
            assertFalse(spikes.contains(tile));
            assertFalse(axeNow.contains(tile));
            assertFalse(axePath.contains(tile));
            assertFalse(VardorvisArenaSolver.getFootprintTiles(bossSw, 2).contains(tile));
        }
    }

    @Test
    public void testSafeDodgeTileFallbackWhenAllTilesInProjectedAxePath()
    {
        WorldPoint player = new WorldPoint(1129, 3418, 0);
        Set<WorldPoint> walkable = VardorvisArenaSolver.getDefaultWalkableArenaTiles();
        Set<WorldPoint> spikes = Collections.singleton(player);
        Set<WorldPoint> axeNow = Collections.singleton(new WorldPoint(1128, 3418, 0));

        // Suppose projected paths cover the entire arena; Tier 2 should still dodge immediate spikes & current axe
        List<WorldPoint> safe = VardorvisArenaSolver.findSafeDodgeTiles(
                player,
                new WorldPoint(1129, 3419, 0),
                2,
                spikes,
                axeNow,
                walkable,
                walkable,
                1
        );

        assertEquals(1, safe.size());
        assertFalse(spikes.contains(safe.get(0)));
        assertFalse(axeNow.contains(safe.get(0)));
    }

    @Test
    public void testMeleeRangeCardinalVsDiagonalAndHalberd()
    {
        WorldPoint bossSw = new WorldPoint(1128, 3418, 0); // occupies x:[1128..1129], y:[3418..3419]

        // Cardinal adjacent tiles are valid 1-tile melee range
        assertTrue(VardorvisArenaSolver.isInMeleeRange(new WorldPoint(1128, 3417, 0), bossSw, 2, 1));
        assertTrue(VardorvisArenaSolver.isInMeleeRange(new WorldPoint(1130, 3419, 0), bossSw, 2, 1));

        // Diagonal corner tile is NOT valid for 1-tile melee, but IS valid for 2-tile halberd
        WorldPoint diagCorner = new WorldPoint(1127, 3417, 0);
        assertFalse(VardorvisArenaSolver.isInMeleeRange(diagCorner, bossSw, 2, 1));
        assertTrue(VardorvisArenaSolver.isInMeleeRange(diagCorner, bossSw, 2, 2));

        // Standing under boss footprint is never valid melee range
        assertFalse(VardorvisArenaSolver.isInMeleeRange(new WorldPoint(1128, 3418, 0), bossSw, 2, 1));
    }

    @Test
    public void testProjectImminentAxeTilesAndCombatSafeTiles()
    {
        VardorvisArenaSolver.AxeSnapshot spawningFresh = new VardorvisArenaSolver.AxeSnapshot(
                new WorldPoint(1123, 3417, 0), 3, 1, 0, false, 0
        );
        Set<WorldPoint> freshImminent = VardorvisArenaSolver.projectImminentAxeTiles(
                Collections.singletonList(spawningFresh)
        );
        assertTrue(freshImminent.contains(new WorldPoint(1124, 3418, 0)));
        assertFalse(freshImminent.contains(new WorldPoint(1128, 3418, 0)));

        VardorvisArenaSolver.AxeSnapshot movingAxe = new VardorvisArenaSolver.AxeSnapshot(
                new WorldPoint(1125, 3417, 0), 3, 1, 0, true, 3
        );
        Set<WorldPoint> movingImminent = VardorvisArenaSolver.projectImminentAxeTiles(
                Collections.singletonList(movingAxe)
        );
        assertTrue(movingImminent.contains(new WorldPoint(1129, 3418, 0)));

        // Combat safe tile selection prefers nearby cardinal melee tile over diagonal/far tiles
        WorldPoint player = new WorldPoint(1128, 3417, 0);
        WorldPoint bossSw = new WorldPoint(1128, 3419, 0);
        Set<WorldPoint> spikes = Collections.singleton(player);
        Set<WorldPoint> walkable = VardorvisArenaSolver.getDefaultWalkableArenaTiles();

        List<WorldPoint> combatSafe = VardorvisArenaSolver.findCombatSafeTiles(
                player,
                bossSw,
                2,
                1,
                spikes,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                walkable,
                false,
                3
        );
        assertFalse(combatSafe.isEmpty());
        WorldPoint best = combatSafe.get(0);
        assertFalse(spikes.contains(best));
        assertTrue(VardorvisArenaSolver.isInMeleeRange(best, bossSw, 2, 1));
    }

    @Test
    public void testHasSafeMeleeApproachAntiSuicideGuard()
    {
        WorldPoint bossSw = new WorldPoint(1128, 3418, 0);
        Set<WorldPoint> walkable = VardorvisArenaSolver.getDefaultWalkableArenaTiles();

        // Already in cardinal melee range -> safe even if adjacent tiles have spikes
        WorldPoint playerInRange = new WorldPoint(1128, 3417, 0);
        Set<WorldPoint> adjacentSpikes = Collections.singleton(new WorldPoint(1129, 3417, 0));
        assertTrue(VardorvisArenaSolver.hasSafeMeleeApproach(
                playerInRange, bossSw, 2, 1, adjacentSpikes, walkable));

        // Out of range and all melee approach tiles within 2 tiles are covered by hazards -> false
        WorldPoint farPlayer = new WorldPoint(1126, 3415, 0);
        Set<WorldPoint> blockingHazards = new LinkedHashSet<>();
        blockingHazards.add(new WorldPoint(1127, 3418, 0));
        blockingHazards.add(new WorldPoint(1127, 3419, 0));
        blockingHazards.add(new WorldPoint(1128, 3417, 0));
        blockingHazards.add(new WorldPoint(1129, 3417, 0));
        assertFalse(VardorvisArenaSolver.hasSafeMeleeApproach(
                farPlayer, bossSw, 2, 1, blockingHazards, walkable));
    }

    @Test
    public void testAnchorBiasAndTopBandSafeSamplingNeverPicksHazards()
    {
        WorldPoint player = new WorldPoint(1129, 3418, 0);
        WorldPoint bossSw = new WorldPoint(1128, 3418, 0);
        Set<WorldPoint> walkable = VardorvisArenaSolver.getDefaultWalkableArenaTiles();
        Set<WorldPoint> spikes = new HashSet<>();
        spikes.add(player);
        spikes.add(new WorldPoint(1127, 3418, 0));

        // East anchor should select an East-side tile
        List<WorldPoint> eastCandidates = VardorvisArenaSolver.findCombatSafeTiles(
                player, bossSw, 2, 1, spikes,
                Collections.emptySet(), Collections.emptySet(), Collections.emptySet(),
                walkable, false, 5,
                VardorvisHumanizer.ArenaSide.EAST, 24, 0, null);
        assertFalse(eastCandidates.isEmpty());
        assertTrue(eastCandidates.get(0).getX() >= VardorvisArenaSolver.ARENA_CENTER.getX());

        // Top-band sampling introduces safe variety over repeated samples without ever picking spikes or boss tiles
        Set<WorldPoint> sampledFirst = new HashSet<>();
        Random rng = new Random(42L);
        Set<WorldPoint> bossTiles = VardorvisArenaSolver.getFootprintTiles(bossSw, 2);
        for (int i = 0; i < 40; i++)
        {
            List<WorldPoint> sampled = VardorvisArenaSolver.findCombatSafeTiles(
                    player, bossSw, 2, 1, spikes,
                    Collections.emptySet(), Collections.emptySet(), Collections.emptySet(),
                    walkable, false, 5,
                    VardorvisHumanizer.ArenaSide.EAST, 8, 18, rng);
            assertFalse(sampled.isEmpty());
            WorldPoint first = sampled.get(0);
            assertFalse(spikes.contains(first));
            assertFalse(bossTiles.contains(first));
            sampledFirst.add(first);
        }
        assertTrue("Expected top-band sampling to pick more than 1 distinct safe tile", sampledFirst.size() > 1);
    }
}
