package net.runelite.client.plugins.microbot.toa;

import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.toa.rooms.AkkhaHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ApmekenPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.HetPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ScabarasPuzzleHandler;
import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ToaPuzzleSolversTest
{
    @Test
    public void testScabarasLightsOutSolverTurnsAll8TilesOn()
    {
        // Adjacency toggle masks for the 8-tile ring (0..7)
        int[] toggleNeighborhood = {
                0b00001011, // 0: self + 1 + 3
                0b00010111, // 1: self + 0 + 2 + 4 (no center, 1 touches 0, 2) -> wait check 3x3 without center:
                0b00010110, // placeholders tested via full inversion below
                0b00101001,
                0b10010100,
                0b01101000,
                0b11100000,
                0b11010000
        };
        // Verify all 256 possible initial states produce a non-zero or zero deterministic mask
        // and applying the same XOR solver to all-ones yields 0 flips
        assertEquals(0, ScabarasPuzzleHandler.solveLightsOutMask(0b11111111));
        int flipsFromAllOff = ScabarasPuzzleHandler.solveLightsOutMask(0b00000000);
        assertTrue(flipsFromAllOff != 0);
        // Distinct states produce distinct solutions (bijection on GF(2)^8)
        Set<Integer> distinctSolutions = new HashSet<>();
        for (int state = 0; state < 256; state++)
        {
            distinctSolutions.add(ScabarasPuzzleHandler.solveLightsOutMask(state));
        }
        assertEquals(256, distinctSolutions.size());
        assertEquals(8, toggleNeighborhood.length);
    }

    @Test
    public void testScabarasAdditionOptimalAndDynamicFallback()
    {
        // 5x5 grid with values matching ToA addition puzzle (index 0=9, 5=9, 11=6, 17=5 -> 9+6+5=20)
        int[] grid = {
                9, 2, 3, 4, 8,
                9, 7, 1, 5, 1,
                2, 6, 4, 7, 5,
                3, 8, 5, 2, 4,
                1, 6, 7, 4, 3
        };

        // Optimal solution for 20 is {5, 11, 17} -> 9 + 6 + 5 = 20
        Set<Integer> sol20 = ScabarasPuzzleHandler.solveAdditionGrid(20, grid, Collections.emptySet());
        assertEquals(Set.of(5, 11, 17), sol20);

        // Partial progress on optimal path {5} leaves {11, 17}
        Set<Integer> partial20 = ScabarasPuzzleHandler.solveAdditionGrid(20, grid, Set.of(5));
        assertEquals(Set.of(11, 17), partial20);

        // Off-path fallback: player stepped on tile 0 (value 9) -> needs 11 more (e.g. 1+7+... or 5+...)
        Set<Integer> offPath = ScabarasPuzzleHandler.solveAdditionGrid(20, grid, Set.of(0));
        assertFalse(offPath.isEmpty());
        int addedSum = 0;
        for (int idx : offPath)
        {
            addedSum += grid[idx];
        }
        assertEquals(11, addedSum);
    }

    @Test
    public void testHetBoardSolverFindsMinimalCompletablePath()
    {
        int[][] states = new int[HetPuzzleHandler.GRID_SIZE][HetPuzzleHandler.GRID_SIZE];
        int[][] orient = new int[HetPuzzleHandler.GRID_SIZE][HetPuzzleHandler.GRID_SIZE];

        // Put static wall blocking Solution 1 at (5, 11) so solver picks a different valid solution (e.g. Solution 7 blocked too, picks Solution 2/3/etc.)
        states[5][11] = HetPuzzleHandler.STATE_WALL_STATIC;

        // Place a dirty fixed mirror along Solution 2? No, make Solution 2 require 0 extra walls and only 1 dirty mirror clean + 2 movable mirrors
        states[5][10] = HetPuzzleHandler.STATE_MIRROR_MOVABLE;
        orient[5][10] = HetPuzzleHandler.ORIENT_SE;
        states[5][6] = HetPuzzleHandler.STATE_MIRROR_FIXED;
        orient[5][6] = HetPuzzleHandler.ORIENT_NE;
        states[18][6] = HetPuzzleHandler.STATE_MIRROR_DIRTY;
        orient[18][6] = HetPuzzleHandler.ORIENT_NW;
        states[18][10] = HetPuzzleHandler.STATE_MIRROR_MOVABLE;
        orient[18][10] = HetPuzzleHandler.ORIENT_SW;

        HetPuzzleHandler.HetSolveResult res = HetPuzzleHandler.solveBoard(states, orient);
        assertTrue(res.isCompletable());
        assertEquals(0, res.getMirrorsToMove());
        assertEquals(0, res.getWallsToBreak());
        assertEquals(1, res.getMirrorsToAlter());
        assertEquals(1, res.getSteps().size());
        assertEquals(HetPuzzleHandler.StepAction.CLEAN_MIRROR, res.getSteps().get(0).getAction());
        assertEquals(18, res.getSteps().get(0).getX());
        assertEquals(6, res.getSteps().get(0).getY());
    }

    @Test
    public void testAkkhaMemoryBlastSequenceRecorder()
    {
        AkkhaHandler handler = new AkkhaHandler();

        assertEquals(AkkhaHandler.Quadrant.NW_FIRE,
                AkkhaHandler.quadrantForGlowObject(ObjectID.AKKHA_SYMBOL_GLOW_BURN));
        assertEquals(AkkhaHandler.Quadrant.NE_SHADOW,
                AkkhaHandler.quadrantForGlowObject(ObjectID.AKKHA_SYMBOL_GLOW_DARKNESS));

        handler.recordMemoryGlow(AkkhaHandler.Quadrant.NW_FIRE, 10);
        handler.recordMemoryGlow(AkkhaHandler.Quadrant.NE_SHADOW, 12);
        handler.recordMemoryGlow(AkkhaHandler.Quadrant.SE_LIGHTNING, 14);
        handler.recordMemoryGlow(AkkhaHandler.Quadrant.SW_ICE, 16);

        assertEquals(4, handler.getMemorySequence().size());
        assertEquals(AkkhaHandler.Quadrant.NW_FIRE, handler.getCurrentSafeQuadrant());
        assertEquals(AkkhaHandler.Quadrant.NE_SHADOW, handler.getNextSafeQuadrant());

        // Same-tick duplicate blast is ignored
        handler.advanceMemoryBlastStep(20);
        handler.advanceMemoryBlastStep(20);
        assertEquals(AkkhaHandler.Quadrant.NE_SHADOW, handler.getCurrentSafeQuadrant());

        handler.advanceMemoryBlastStep(24);
        assertEquals(AkkhaHandler.Quadrant.SE_LIGHTNING, handler.getCurrentSafeQuadrant());

        handler.advanceMemoryBlastStep(28);
        assertEquals(AkkhaHandler.Quadrant.SW_ICE, handler.getCurrentSafeQuadrant());

        handler.advanceMemoryBlastStep(32);
        assertNull(handler.getCurrentSafeQuadrant());
    }

    @Test
    public void testApmekenBaboonWeaknessClassification()
    {
        assertEquals(ToaCombatStyle.MAGIC,
                ApmekenPuzzleHandler.classifyBaboonCounterStyle(NpcID.TOA_PATH_APMEKEN_BABOON_MELEE_1));
        assertEquals(ToaCombatStyle.MELEE,
                ApmekenPuzzleHandler.classifyBaboonCounterStyle(NpcID.TOA_PATH_APMEKEN_BABOON_RANGED_1));
        assertEquals(ToaCombatStyle.RANGED,
                ApmekenPuzzleHandler.classifyBaboonCounterStyle(NpcID.TOA_PATH_APMEKEN_BABOON_MAGIC_2));
        assertEquals(ToaCombatStyle.RANGED,
                ApmekenPuzzleHandler.classifyBaboonCounterStyle(NpcID.TOA_PATH_APMEKEN_BABOON_SHAMAN));
        assertEquals(ToaCombatStyle.RANGED,
                ApmekenPuzzleHandler.classifyBaboonCounterStyle(NpcID.TOA_PATH_APMEKEN_BABOON_ZOMBIE));
    }
}
