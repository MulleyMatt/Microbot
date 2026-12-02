package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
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
}
