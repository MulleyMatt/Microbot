package net.runelite.client.plugins.microbot.dukesucellus;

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

public class DukeSucellusArenaSolverTest
{
    @Test
    public void testAsylumAndCorridorZones()
    {
        assertTrue(DukeSucellusArenaSolver.isInAsylumZone(new WorldPoint(3039, 6451, 0)));
        assertTrue(DukeSucellusArenaSolver.isInAsylumZone(new WorldPoint(3030, 6453, 0)));
        assertFalse(DukeSucellusArenaSolver.isInAsylumZone(DukeSucellusArenaSolver.QUEST_MEDALLION_GATE));
        assertFalse(DukeSucellusArenaSolver.isInAsylumZone(new WorldPoint(3039, 6451, 1)));
        assertFalse(DukeSucellusArenaSolver.isInAsylumZone(null));

        assertTrue(DukeSucellusArenaSolver.isInCorridorZone(new WorldPoint(3030, 6447, 0)));
        assertTrue(DukeSucellusArenaSolver.isInCorridorZone(new WorldPoint(3048, 6451, 0)));
        assertFalse(DukeSucellusArenaSolver.isInCorridorZone(new WorldPoint(3039, 6448, 0)));
    }

    @Test
    public void testPillarSafeTilesSlamRowAndMeleeRange()
    {
        WorldPoint bossSw = DukeSucellusArenaSolver.DEFAULT_BOSS_SW;
        int size = DukeSucellusArenaSolver.DEFAULT_BOSS_SIZE;

        WorldPoint westPillar = DukeSucellusArenaSolver.getWestPillarSafeTile(bossSw, size);
        WorldPoint eastPillar = DukeSucellusArenaSolver.getEastPillarSafeTile(bossSw, size);
        assertEquals(new WorldPoint(3035, 6451, 0), westPillar);
        assertEquals(new WorldPoint(3043, 6451, 0), eastPillar);
        assertEquals(new WorldPoint(3036, 6451, 0), DukeSucellusArenaSolver.getWestAttackTile(bossSw, size));
        assertEquals(new WorldPoint(3042, 6451, 0), DukeSucellusArenaSolver.getEastAttackTile(bossSw, size));

        Set<WorldPoint> slamRow = DukeSucellusArenaSolver.getMeleeSlamRowTiles(bossSw, size);
        assertEquals(7, slamRow.size());
        assertTrue(slamRow.contains(new WorldPoint(3036, 6451, 0)));
        assertTrue(slamRow.contains(new WorldPoint(3042, 6451, 0)));
        assertFalse(slamRow.contains(westPillar));
        assertFalse(slamRow.contains(eastPillar));

        // Both front slam row and diagonal pillar safe tiles trigger melee rather than magic orb
        assertTrue(DukeSucellusArenaSolver.isInDukeMeleeRange(new WorldPoint(3039, 6451, 0), bossSw, size));
        assertTrue(DukeSucellusArenaSolver.isInDukeMeleeRange(westPillar, bossSw, size));
        assertTrue(DukeSucellusArenaSolver.isInDukeMeleeRange(eastPillar, bossSw, size));
        assertFalse(DukeSucellusArenaSolver.isInDukeMeleeRange(new WorldPoint(3035, 6450, 0), bossSw, size));
        assertFalse(DukeSucellusArenaSolver.isInDukeMeleeRange(new WorldPoint(3039, 6449, 0), bossSw, size));
    }

    @Test
    public void testFreezingGazeShielding()
    {
        WorldPoint bossSw = DukeSucellusArenaSolver.DEFAULT_BOSS_SW;
        int size = DukeSucellusArenaSolver.DEFAULT_BOSS_SIZE;

        assertTrue(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3035, 6451, 0), bossSw, size));
        assertTrue(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3043, 6451, 0), bossSw, size));
        assertTrue(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3030, 6445, 0), bossSw, size));

        // Exposed directly in front of Duke
        assertFalse(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3036, 6451, 0), bossSw, size));
        assertFalse(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3039, 6447, 0), bossSw, size));
        assertFalse(DukeSucellusArenaSolver.isShieldedFromGaze(new WorldPoint(3042, 6451, 0), bossSw, size));
    }

    @Test
    public void testVentAoEExtremityConeAndOrbProjection()
    {
        Set<WorldPoint> ventAoe = DukeSucellusArenaSolver.getVentAoETiles(new WorldPoint(3035, 6446, 0));
        assertEquals(9, ventAoe.size());
        assertTrue(ventAoe.contains(new WorldPoint(3034, 6445, 0)));
        assertTrue(ventAoe.contains(new WorldPoint(3036, 6447, 0)));

        Set<WorldPoint> westCone = DukeSucellusArenaSolver.getExtremityConeTiles(new WorldPoint(3028, 6445, 0));
        assertEquals(9, westCone.size());
        assertTrue(westCone.contains(new WorldPoint(3029, 6444, 0)));
        assertTrue(westCone.contains(new WorldPoint(3031, 6446, 0)));
        assertFalse(westCone.contains(new WorldPoint(3027, 6445, 0)));

        Set<WorldPoint> eastCone = DukeSucellusArenaSolver.getExtremityConeTiles(new WorldPoint(3049, 6445, 0));
        assertEquals(9, eastCone.size());
        assertTrue(eastCone.contains(new WorldPoint(3048, 6445, 0)));
        assertTrue(eastCone.contains(new WorldPoint(3046, 6446, 0)));

        Set<WorldPoint> orbPath = DukeSucellusArenaSolver.projectOrbDangerTiles(
                new WorldPoint(3038, 6450, 0),
                new WorldPoint(3037, 6450, 0),
                2
        );
        assertEquals(3, orbPath.size());
        assertTrue(orbPath.contains(new WorldPoint(3038, 6450, 0)));
        assertTrue(orbPath.contains(new WorldPoint(3039, 6450, 0)));
        assertTrue(orbPath.contains(new WorldPoint(3040, 6450, 0)));
    }

    @Test
    public void testRecommendedSafeTilesDuringGazeAndGasVent()
    {
        WorldPoint bossSw = DukeSucellusArenaSolver.DEFAULT_BOSS_SW;
        int size = DukeSucellusArenaSolver.DEFAULT_BOSS_SIZE;
        WorldPoint westPillar = DukeSucellusArenaSolver.getWestPillarSafeTile(bossSw, size);
        WorldPoint eastPillar = DukeSucellusArenaSolver.getEastPillarSafeTile(bossSw, size);

        Set<WorldPoint> walkable = new LinkedHashSet<>(Arrays.asList(
                westPillar,
                eastPillar,
                new WorldPoint(3036, 6451, 0),
                new WorldPoint(3042, 6451, 0),
                new WorldPoint(3035, 6450, 0),
                new WorldPoint(3043, 6450, 0)
        ));

        // Exposed during Freezing Gaze: picks closest clear pillar
        List<WorldPoint> gazeSafe = DukeSucellusArenaSolver.findRecommendedSafeTiles(
                new WorldPoint(3037, 6451, 0),
                bossSw,
                size,
                true,
                false,
                Collections.emptySet(),
                walkable,
                2
        );
        assertFalse(gazeSafe.isEmpty());
        assertEquals(westPillar, gazeSafe.get(0));

        // West pillar covered by gas vent: recommends East pillar instead
        Set<WorldPoint> westGas = DukeSucellusArenaSolver.getVentAoETiles(new WorldPoint(3035, 6450, 0));
        List<WorldPoint> switchPillar = DukeSucellusArenaSolver.findRecommendedSafeTiles(
                westPillar,
                bossSw,
                size,
                true,
                false,
                westGas,
                walkable,
                2
        );
        assertFalse(switchPillar.isEmpty());
        assertEquals(eastPillar, switchPillar.get(0));
    }
}
