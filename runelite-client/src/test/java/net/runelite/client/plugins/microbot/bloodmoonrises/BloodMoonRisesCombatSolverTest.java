package net.runelite.client.plugins.microbot.bloodmoonrises;

import net.runelite.api.Prayer;
import net.runelite.api.coords.Direction;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig.OffensivePrayerStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.CombatStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanCleaveType;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.ToBWave;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class BloodMoonRisesCombatSolverTest
{
    @Test
    public void testOrientationDirectionAndOffsets()
    {
        assertEquals(Direction.SOUTH, BloodMoonRisesCombatSolver.directionFromOrientation(0));
        assertEquals(Direction.WEST, BloodMoonRisesCombatSolver.directionFromOrientation(512));
        assertEquals(Direction.NORTH, BloodMoonRisesCombatSolver.directionFromOrientation(1024));
        assertEquals(Direction.EAST, BloodMoonRisesCombatSolver.directionFromOrientation(1536));

        assertEquals(0, BloodMoonRisesCombatSolver.forwardOffset(Direction.NORTH)[0]);
        assertEquals(1, BloodMoonRisesCombatSolver.forwardOffset(Direction.NORTH)[1]);
        assertEquals(1, BloodMoonRisesCombatSolver.rightOffset(Direction.NORTH)[0]);
        assertEquals(-1, BloodMoonRisesCombatSolver.leftOffset(Direction.NORTH)[0]);
        assertEquals(-1, BloodMoonRisesCombatSolver.backwardOffset(Direction.NORTH)[1]);
    }

    @Test
    public void testDrakanDodgeTilesAcrossCardinalDirections()
    {
        WorldPoint player = new WorldPoint(3000, 3000, 0);

        // Player is SOUTH of Drakan: stepping back is (0, -1), Drakan's right (facing south) is west (-1, 0)
        List<WorldPoint> leftStepSouth = BloodMoonRisesCombatSolver.computeDrakanSafeDodgeTiles(
                player, Direction.SOUTH, DrakanComboStep.LEFT);
        assertEquals(new WorldPoint(2999, 2999, 0), leftStepSouth.get(0));

        List<WorldPoint> rightStepSouth = BloodMoonRisesCombatSolver.computeDrakanSafeDodgeTiles(
                player, Direction.SOUTH, DrakanComboStep.RIGHT);
        assertEquals(new WorldPoint(3001, 2999, 0), rightStepSouth.get(0));

        // Player is NORTH of Drakan: stepping back is (0, +1)
        List<WorldPoint> slamNorth = BloodMoonRisesCombatSolver.computeDrakanSafeDodgeTiles(
                player, Direction.NORTH, DrakanComboStep.SPIN_SLAM);
        assertEquals(Arrays.asList(
                new WorldPoint(3000, 3001, 0),
                new WorldPoint(3000, 3002, 0)), slamNorth);

        // Player is EAST of Drakan: stepping back is (+1, 0), Drakan's right (facing east) is south (0, -1)
        List<WorldPoint> leftStepEast = BloodMoonRisesCombatSolver.computeDrakanSafeDodgeTiles(
                player, Direction.EAST, DrakanComboStep.LEFT);
        assertEquals(new WorldPoint(3001, 2999, 0), leftStepEast.get(0));

        // Player is WEST of Drakan: stepping back is (-1, 0), Drakan's right (facing west) is north (0, +1)
        List<WorldPoint> leftStepWest = BloodMoonRisesCombatSolver.computeDrakanSafeDodgeTiles(
                player, Direction.WEST, DrakanComboStep.LEFT);
        assertEquals(new WorldPoint(2999, 3001, 0), leftStepWest.get(0));

        assertEquals(DrakanComboStep.RIGHT, BloodMoonRisesCombatSolver.inferPostSlamAlternatingStep(DrakanComboStep.LEFT));
        assertEquals(DrakanComboStep.LEFT, BloodMoonRisesCombatSolver.inferPostSlamAlternatingStep(DrakanComboStep.RIGHT));
        assertNull(BloodMoonRisesCombatSolver.inferPostSlamAlternatingStep(DrakanComboStep.SPIN_SLAM));
    }

    @Test
    public void testDrakanBackingSpaceCleavesWavesAndSpearDash()
    {
        WorldPoint player = new WorldPoint(3000, 3000, 0);
        // Wall 2 tiles south
        int space = BloodMoonRisesCombatSolver.computeDrakanBackingSpace(
                player, Direction.SOUTH, 5, wp -> wp.getY() >= 2998);
        assertEquals(2, space);

        WorldPoint bossSw = new WorldPoint(3000, 3005, 0);
        BloodMoonRisesCombatSolver.CleaveZones stabZones = BloodMoonRisesCombatSolver.computeDrakanCleaveZones(
                bossSw, 2, Direction.SOUTH, DrakanCleaveType.FRONT_BACK_STAB);
        assertTrue(stabZones.getDangerTiles().contains(new WorldPoint(3000, 3004, 0)));
        assertTrue(stabZones.getDangerTiles().contains(new WorldPoint(3000, 3007, 0)));
        assertTrue(stabZones.getSafeTiles().contains(new WorldPoint(2999, 3005, 0)));
        assertTrue(stabZones.getSafeTiles().contains(new WorldPoint(3002, 3005, 0)));

        BloodMoonRisesCombatSolver.CleaveZones swipeZones = BloodMoonRisesCombatSolver.computeDrakanCleaveZones(
                bossSw, 2, Direction.SOUTH, DrakanCleaveType.SEMICIRCLE_SWIPE);
        assertTrue(swipeZones.getSafeTiles().contains(new WorldPoint(3000, 3007, 0)));
        assertTrue(swipeZones.getDangerTiles().contains(new WorldPoint(3000, 3004, 0)));

        // Fixed 19-wave Phase 2 sequence including Pincers at index 7 and 15
        assertEquals(19, BloodMoonRisesCombatSolver.DRAKAN_PHASE_2_WAVE_SEQUENCE.length);
        assertEquals("LEFT", BloodMoonRisesCombatSolver.getDrakanPhase2WaveCallout(0));
        assertEquals("PINCER (L+R)", BloodMoonRisesCombatSolver.getDrakanPhase2WaveCallout(7));
        assertEquals("PINCER (L+R)", BloodMoonRisesCombatSolver.getDrakanPhase2WaveCallout(15));
        assertEquals("RIGHT", BloodMoonRisesCombatSolver.getDrakanPhase2WaveCallout(18));

        // Phase 3 spear dash 2-5 tiles toward initial spawn
        List<WorldPoint> dashSafe = BloodMoonRisesCombatSolver.computeDrakanPhase3DashDodgeTiles(player, Direction.EAST);
        assertEquals(4, dashSafe.size());
        assertEquals(new WorldPoint(3002, 3000, 0), dashSafe.get(0));
        assertEquals(new WorldPoint(3005, 3000, 0), dashSafe.get(3));
    }

    @Test
    public void testWyrdDoubleSlamAndBloodyScreech()
    {
        WorldPoint player = new WorldPoint(3500, 3500, 0);

        // Wyrd facing SOUTH: Wyrd's RIGHT is West (-1, 0), Wyrd's LEFT is East (+1, 0)
        // Right arm slam -> move 1 tile to Wyrd's LEFT (+1, 0)
        assertEquals(new WorldPoint(3501, 3500, 0),
                BloodMoonRisesCombatSolver.computeWyrdDoubleSlamSafeTile(player, Direction.SOUTH, WyrdArm.RIGHT));
        // Left arm slam -> move 1 tile to Wyrd's RIGHT (-1, 0)
        assertEquals(new WorldPoint(3499, 3500, 0),
                BloodMoonRisesCombatSolver.computeWyrdDoubleSlamSafeTile(player, Direction.SOUTH, WyrdArm.LEFT));

        // Bloody Screech escape avoids blood pools and moves away from 3x3 Wyrd
        WorldPoint wyrdSw = new WorldPoint(3500, 3501, 0);
        Set<WorldPoint> pools = new HashSet<>(Arrays.asList(
                new WorldPoint(3500, 3499, 0),
                new WorldPoint(3499, 3499, 0)
        ));
        List<WorldPoint> escapes = BloodMoonRisesCombatSolver.computeWyrdBloodyScreechEscapeTiles(
                player, wyrdSw, 3, pools, wp -> true);
        assertFalse(escapes.isEmpty());
        for (WorldPoint esc : escapes)
        {
            assertFalse(pools.contains(esc));
            assertTrue(BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(esc, wyrdSw, 3) >= 4);
        }
    }

    @Test
    public void testSotfaForestAndRefineryOrbs()
    {
        WorldPoint beastSw = new WorldPoint(2600, 7800, 0); // 2x2
        assertEquals(MaxillaThreatLevel.IMMEDIATE_KNOCKDOWN,
                BloodMoonRisesCombatSolver.classifyMaxillaThreat(new WorldPoint(2599, 7800, 0), beastSw, 2, false));
        assertEquals(MaxillaThreatLevel.WALK_HEARD,
                BloodMoonRisesCombatSolver.classifyMaxillaThreat(new WorldPoint(2598, 7800, 0), beastSw, 2, false));
        assertEquals(MaxillaThreatLevel.RUN_HEARD,
                BloodMoonRisesCombatSolver.classifyMaxillaThreat(new WorldPoint(2593, 7800, 0), beastSw, 2, true));
        assertEquals(MaxillaThreatLevel.SAFE,
                BloodMoonRisesCombatSolver.classifyMaxillaThreat(new WorldPoint(2593, 7800, 0), beastSw, 2, false));
        assertEquals(MaxillaThreatLevel.SAFE,
                BloodMoonRisesCombatSolver.classifyMaxillaThreat(new WorldPoint(2588, 7800, 0), beastSw, 2, true));

        WorldPoint serpent = new WorldPoint(2650, 7850, 0);
        assertEquals(new WorldPoint(2650, 7849, 0),
                BloodMoonRisesCombatSolver.computeBloodSerpentWrangleTile(serpent, 1024)); // Facing NORTH -> back is SOUTH
        assertEquals(new WorldPoint(2650, 7851, 0),
                BloodMoonRisesCombatSolver.computeBloodSerpentBiteTile(serpent, 1024));

        Set<WorldPoint> orbRing1 = BloodMoonRisesCombatSolver.computeBloodOrbDangerTiles(new WorldPoint(3000, 3000, 0), 1);
        assertEquals(9, orbRing1.size());
        Set<WorldPoint> orbRing2 = BloodMoonRisesCombatSolver.computeBloodOrbDangerTiles(new WorldPoint(3000, 3000, 0), 2);
        assertEquals(25, orbRing2.size());
    }

    @Test
    public void testPrayerDirectivesWeaponClassificationAndDebounce()
    {
        // Screech forces overheads OFF even during Drakan/Wyrd/Venator
        assertEquals(OverheadDirective.FORCE_OFF_SCREECH, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.WYRD_FIGHT, true, false, false, false,
                ToBWave.NONE, CombatStyle.MELEE, false, false, false));

        // Drakan Magic strike overrides Melee
        assertEquals(OverheadDirective.PROTECT_MAGIC, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.DRAKAN_FIGHT, false, true, false, false,
                ToBWave.NONE, CombatStyle.MELEE, false, false, false));

        // Drakan Blood Waves / Spear Dash interlude needs no melee overhead
        assertEquals(OverheadDirective.NONE, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.DRAKAN_FIGHT, false, false, true, false,
                ToBWave.NONE, CombatStyle.MELEE, false, false, false));

        // Vasilias style switches
        assertEquals(OverheadDirective.PROTECT_RANGED, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.THEATRE_GAUNTLET, false, false, false, false,
                ToBWave.VASILIAS, CombatStyle.RANGED, false, false, false));

        // Venator Melee vs Ranged
        assertEquals(OverheadDirective.PROTECT_MELEE, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.CASTLE_DRAKAN_HAZARDS, false, false, false, false,
                ToBWave.NONE, CombatStyle.MELEE, false, false, true));
        assertEquals(OverheadDirective.PROTECT_RANGED, BloodMoonRisesCombatSolver.resolveOverheadDirective(
                BloodMoonRisesEncounter.CASTLE_DRAKAN_HAZARDS, false, false, false, false,
                ToBWave.NONE, CombatStyle.MELEE, false, false, false));

        assertEquals(Prayer.PROTECT_FROM_MAGIC, BloodMoonRisesCombatSolver.directiveToPrayer(OverheadDirective.PROTECT_MAGIC));
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, BloodMoonRisesCombatSolver.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));

        assertEquals(CombatStyle.MELEE, BloodMoonRisesCombatSolver.classifyWeaponStyle("Hallowed flail"));
        assertEquals(CombatStyle.MELEE, BloodMoonRisesCombatSolver.classifyWeaponStyle("Sunspear"));
        assertEquals(CombatStyle.RANGED, BloodMoonRisesCombatSolver.classifyWeaponStyle("Toxic blowpipe"));
        assertEquals(CombatStyle.RANGED, BloodMoonRisesCombatSolver.classifyWeaponStyle("Blisterwood stake"));
        assertEquals(CombatStyle.RANGED, BloodMoonRisesCombatSolver.classifyWeaponStyle("Spine"));
        assertEquals(CombatStyle.MAGIC, BloodMoonRisesCombatSolver.classifyWeaponStyle("Trident of the swamp"));

        assertEquals(CombatStyle.RANGED, BloodMoonRisesCombatSolver.resolveOffensiveStyle(
                OffensivePrayerStyle.AUTO, BloodMoonRisesEncounter.THEATRE_GAUNTLET,
                ToBWave.MAIDEN, CombatStyle.MELEE, "Toxic blowpipe"));
        assertEquals(CombatStyle.MAGIC, BloodMoonRisesCombatSolver.resolveOffensiveStyle(
                OffensivePrayerStyle.MAGIC, BloodMoonRisesEncounter.DRAKAN_FIGHT,
                ToBWave.NONE, CombatStyle.MELEE, "Hallowed flail"));

        assertFalse(BloodMoonRisesCombatSolver.canTogglePrayerThisTick(10, 10));
        assertTrue(BloodMoonRisesCombatSolver.canTogglePrayerThisTick(11, 10));
    }
}
