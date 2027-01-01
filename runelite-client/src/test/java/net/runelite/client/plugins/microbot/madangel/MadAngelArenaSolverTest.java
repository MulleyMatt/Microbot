package net.runelite.client.plugins.microbot.madangel;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver.CardinalFacing;
import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver.SweepDodgeResult;
import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver.SweepSide;
import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver.SweepZoneSolution;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MadAngelArenaSolverTest
{
    private static final WorldPoint BOSS_SW = new WorldPoint(2531, 2214, 0); // center = (2532, 2215)

    @Test
    public void testSnapOrientationAllCardinalsAndNormalization()
    {
        assertEquals(CardinalFacing.SOUTH, MadAngelArenaSolver.snapOrientation(0));
        assertEquals(CardinalFacing.WEST, MadAngelArenaSolver.snapOrientation(512));
        assertEquals(CardinalFacing.NORTH, MadAngelArenaSolver.snapOrientation(1024));
        assertEquals(CardinalFacing.EAST, MadAngelArenaSolver.snapOrientation(1536));

        // Wrap-around and negative angles
        assertEquals(CardinalFacing.SOUTH, MadAngelArenaSolver.snapOrientation(2048));
        assertEquals(CardinalFacing.SOUTH, MadAngelArenaSolver.snapOrientation(2000));
        assertEquals(CardinalFacing.EAST, MadAngelArenaSolver.snapOrientation(-512));
        assertEquals(CardinalFacing.WEST, MadAngelArenaSolver.snapOrientation(256));
        assertEquals(CardinalFacing.NORTH, MadAngelArenaSolver.snapOrientation(768));
        assertEquals(CardinalFacing.EAST, MadAngelArenaSolver.snapOrientation(1280));
        assertEquals(CardinalFacing.SOUTH, MadAngelArenaSolver.snapOrientation(1792));
    }

    @Test
    public void testResolveInitialCleavedSidePlayerRuleAndDeadCenterPolarity()
    {
        // Facing NORTH: +X is RIGHT, -X is LEFT
        WorldPoint eastPlayer = new WorldPoint(2534, 2215, 0);
        WorldPoint westPlayer = new WorldPoint(2530, 2215, 0);
        WorldPoint centerPlayer = new WorldPoint(2532, 2217, 0);

        // Player-side rule overrides animation polarity and invert flag
        assertEquals(SweepSide.RIGHT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, eastPlayer, false, true));
        assertEquals(SweepSide.LEFT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, westPlayer, true, true));

        // Dead-center falls back to animation polarity
        assertEquals(SweepSide.RIGHT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, centerPlayer, true, false));
        assertEquals(SweepSide.LEFT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, centerPlayer, false, false));

        // invertSweepSideMapping flips dead-center animation polarity
        assertEquals(SweepSide.LEFT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, centerPlayer, true, true));
        assertEquals(SweepSide.RIGHT,
                MadAngelArenaSolver.resolveInitialCleavedSide(BOSS_SW, CardinalFacing.NORTH, centerPlayer, false, true));
    }

    @Test
    public void testComputeSweepZonesDangerPunishAndBehindWingsTiles()
    {
        SweepZoneSolution solution = MadAngelArenaSolver.computeSweepZones(
                BOSS_SW, CardinalFacing.NORTH, SweepSide.RIGHT, p -> false);

        assertEquals(9, solution.getBossFootprint().size());
        assertFalse(solution.isBossTouchingWall());
        assertNull(solution.getInsideFootprintFallbackTile());

        // Center=(2532,2215), North=(0,1), Right=(1,0)
        // Front edge y=2217 x=2531..2533; Right side x=2534 y=2214..2216; Front-right corner (2534,2217)
        assertEquals(7, solution.getDangerTiles().size());
        assertTrue(solution.getDangerTiles().contains(new WorldPoint(2532, 2217, 0)));
        assertTrue(solution.getDangerTiles().contains(new WorldPoint(2534, 2215, 0)));
        assertTrue(solution.getDangerTiles().contains(new WorldPoint(2534, 2217, 0)));

        // Opposite-side (LEFT / west) punish-safe tiles x=2530 y=2214..2216
        assertEquals(3, solution.getPunishSafeTiles().size());
        assertTrue(solution.getPunishSafeTiles().contains(new WorldPoint(2530, 2214, 0)));
        assertTrue(solution.getPunishSafeTiles().contains(new WorldPoint(2530, 2215, 0)));
        assertTrue(solution.getPunishSafeTiles().contains(new WorldPoint(2530, 2216, 0)));

        // Behind wings safe tiles y=2212 x=2531..2533
        assertEquals(3, solution.getBehindWingsSafeTiles().size());
        assertTrue(solution.getBehindWingsSafeTiles().contains(new WorldPoint(2532, 2212, 0)));

        assertEquals(SweepDodgeResult.PUNISH_SAFE,
                MadAngelArenaSolver.evaluateSweepDodge(new WorldPoint(2530, 2215, 0), solution));
        assertEquals(SweepDodgeResult.BEHIND_WINGS_SAFE,
                MadAngelArenaSolver.evaluateSweepDodge(new WorldPoint(2532, 2212, 0), solution));
        assertEquals(SweepDodgeResult.DANGER,
                MadAngelArenaSolver.evaluateSweepDodge(new WorldPoint(2534, 2215, 0), solution));
    }

    @Test
    public void testWallBlockedOuterSafeTilesActivatesInsideFootprintFallback()
    {
        SweepZoneSolution solution = MadAngelArenaSolver.computeSweepZones(
                BOSS_SW,
                CardinalFacing.NORTH,
                SweepSide.RIGHT,
                p -> p.getX() == 2530
        );

        assertTrue(solution.isBossTouchingWall());
        assertTrue(solution.getPunishSafeTiles().isEmpty());
        WorldPoint fallback = solution.getInsideFootprintFallbackTile();
        assertNotNull(fallback);
        // Center=(2532,2215), safeDir=(-1,0) -> (2531,2215)
        assertEquals(new WorldPoint(2531, 2215, 0), fallback);
        assertEquals(SweepDodgeResult.PUNISH_SAFE, MadAngelArenaSolver.evaluateSweepDodge(fallback, solution));
    }

    @Test
    public void testIsOnBlastBounceTileAndChebyshevDistance()
    {
        WorldPoint target = new WorldPoint(2532, 2215, 0);
        assertTrue(MadAngelArenaSolver.isOnBlastBounceTile(new WorldPoint(2532, 2215, 0), target));
        assertFalse(MadAngelArenaSolver.isOnBlastBounceTile(new WorldPoint(2533, 2215, 0), target));
        assertFalse(MadAngelArenaSolver.isOnBlastBounceTile(new WorldPoint(2532, 2215, 1), target));
        assertFalse(MadAngelArenaSolver.isOnBlastBounceTile(null, target));
        assertFalse(MadAngelArenaSolver.isOnBlastBounceTile(target, null));

        assertEquals(0, MadAngelArenaSolver.chebyshevDistance(target, new WorldPoint(2532, 2215, 0)));
        assertEquals(3, MadAngelArenaSolver.chebyshevDistance(target, new WorldPoint(2535, 2213, 0)));
        assertEquals(Integer.MAX_VALUE, MadAngelArenaSolver.chebyshevDistance(target, new WorldPoint(2532, 2215, 1)));
        assertEquals(Integer.MAX_VALUE, MadAngelArenaSolver.chebyshevDistance(null, target));
    }
}
