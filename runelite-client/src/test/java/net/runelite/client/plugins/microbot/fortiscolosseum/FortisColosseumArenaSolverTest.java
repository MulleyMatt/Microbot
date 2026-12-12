package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FortisColosseumArenaSolverTest
{
    @Test
    public void testPreWaveAndTick5StartGuidance()
    {
        FortisColosseumArenaSolver.GuidancePlan preWave = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        4,
                        true,
                        -1,
                        67,
                        FortisColosseumConstants.SW_START_TILE,
                        FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION,
                        FortisModifierState.EMPTY,
                        Collections.emptyList()
                )
        );
        assertEquals(FortisColosseumArenaSolver.FortisWaveStep.PRE_WAVE_MOVE_TO_START, preWave.getStep());
        assertEquals(FortisColosseumConstants.NW_START_TILE, preWave.getPrimaryClickTile());
        assertEquals(Prayer.PROTECT_FROM_MAGIC, preWave.getRecommendedPreWavePrayer());

        FortisColosseumArenaSolver.GuidancePlan tick2 = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        2,
                        false,
                        2,
                        65,
                        FortisColosseumConstants.NW_START_TILE,
                        FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION,
                        FortisModifierState.EMPTY,
                        Collections.singletonList(npc(1, NpcID.COLOSSEUM_WARBANDER_MELEE_MALE, 30, 30, 1, 48, 48))
                )
        );
        assertEquals(FortisColosseumArenaSolver.FortisWaveStep.WAVE_START_WAIT_TICK_5, tick2.getStep());
        assertEquals(FortisColosseumConstants.NW_TILE_A, tick2.getPrimaryClickTile());
        assertEquals(Prayer.PROTECT_FROM_MISSILES, tick2.getRecommendedPreWavePrayer());
    }

    @Test
    public void testFremennikOrderAndDoubleSouthAndReinforcements()
    {
        // Berserker > Seer > Archer kill order
        FortisColosseumArenaSolver.GuidancePlan fremPlan = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        5,
                        false,
                        10,
                        57,
                        FortisColosseumConstants.NW_TILE_A,
                        FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION,
                        FortisModifierState.EMPTY,
                        Arrays.asList(
                                npc(1, NpcID.COLOSSEUM_WARBANDER_RANGED_FEMALE, 22, 43, 1, 50, 50),
                                npc(2, NpcID.COLOSSEUM_WARBANDER_MAGE_MALE, 24, 43, 1, 50, 50),
                                npc(3, NpcID.COLOSSEUM_WARBANDER_MELEE_MALE, 23, 44, 1, 48, 48)
                        )
                )
        );
        assertEquals(FortisColosseumArenaSolver.FortisWaveStep.KILL_FREMENNIK_WARBAND, fremPlan.getStep());
        assertEquals(3, fremPlan.getPriorityTargetNpcIndex());

        // Double south spawns -> North rotation vs A/B offtick
        List<FortisColosseumArenaSolver.NpcArenaSnapshot> doubleSouth = Arrays.asList(
                npc(11, NpcID.COLOSSEUM_JAVELIN_COLOSSUS, 23, 30, 3, 150, 150),
                npc(12, NpcID.COLOSSEUM_MANTICORE, 24, 24, 3, 250, 250)
        );
        FortisColosseumArenaSolver.GuidancePlan rotN = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        8, false, 20, 47, FortisColosseumConstants.NW_TILE_A,
                        FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION, FortisModifierState.EMPTY, doubleSouth
                )
        );
        assertEquals(FortisColosseumArenaSolver.FortisWaveStep.SOLVE_SOUTH_SPAWNS, rotN.getStep());
        assertEquals(FortisColosseumConstants.NW_NORTH_ROTATION_TILE, rotN.getPrimaryClickTile());

        FortisColosseumArenaSolver.GuidancePlan abOfftick = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        8, false, 20, 47, FortisColosseumConstants.NW_TILE_A,
                        FortisColosseumConfig.DoubleSouthMethod.AB_OFFTICK, FortisModifierState.EMPTY, doubleSouth
                )
        );
        assertEquals(FortisColosseumConstants.NW_TILE_A, abOfftick.getPrimaryClickTile());

        // Reinforcements: Minotaur within 6 tiles of damaged Shaman triggers healing risk
        FortisColosseumArenaSolver.GuidancePlan minoPlan = FortisColosseumArenaSolver.solveNextAction(
                new FortisColosseumArenaSolver.ArenaInput(
                        10, false, 68, 0, FortisColosseumConstants.NW_TILE_B,
                        FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION, FortisModifierState.EMPTY,
                        Arrays.asList(
                                npc(21, NpcID.COLOSSEUM_MINOTAUR, 27, 41, 3, 225, 225),
                                npc(22, NpcID.COLOSSEUM_STANDARD_MAGER, 31, 41, 2, 40, 100)
                        )
                )
        );
        assertTrue(minoPlan.isMinotaurHealingRisk());
    }

    @Test
    public void testVolatilityFootprintAndMyopiaRange()
    {
        assertEquals(10, FortisColosseumArenaSolver.computeEffectiveAttackRange(10, 0));
        assertEquals(8, FortisColosseumArenaSolver.computeEffectiveAttackRange(10, 1));
        assertEquals(6, FortisColosseumArenaSolver.computeEffectiveAttackRange(10, 2));
        assertEquals(4, FortisColosseumArenaSolver.computeEffectiveAttackRange(10, 3));
        assertEquals(1, FortisColosseumArenaSolver.computeEffectiveAttackRange(2, 2));

        WorldPoint mantiSw = FortisColosseumConstants.templatePoint(28, 35);
        Set<WorldPoint> vol1 = FortisColosseumArenaSolver.computeVolatilityDangerTiles(mantiSw, 3, 1);
        assertEquals(25, vol1.size()); // 5x5
        Set<WorldPoint> vol2 = FortisColosseumArenaSolver.computeVolatilityDangerTiles(mantiSw, 3, 2);
        assertEquals(49, vol2.size()); // 7x7

        assertTrue(FortisColosseumArenaSolver.isTileHazardous(
                FortisColosseumConstants.templatePoint(27, 34),
                Collections.emptySet(), Collections.emptySet(), vol1, Collections.emptySet(), Collections.emptySet()
        ));
        assertFalse(FortisColosseumArenaSolver.isTileHazardous(
                FortisColosseumConstants.NW_START_TILE,
                Collections.emptySet(), Collections.emptySet(), vol1, Collections.emptySet(), Collections.emptySet()
        ));
    }

    private static FortisColosseumArenaSolver.NpcArenaSnapshot npc(
            int idx, int id, int rx, int ry, int size, int hp, int scale)
    {
        return new FortisColosseumArenaSolver.NpcArenaSnapshot(
                idx, id, "NPC", FortisColosseumConstants.templatePoint(rx, ry), size, hp, scale, false, true
        );
    }
}
