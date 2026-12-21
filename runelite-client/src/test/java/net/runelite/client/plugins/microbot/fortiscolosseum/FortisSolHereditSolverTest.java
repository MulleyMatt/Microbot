package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FortisSolHereditSolverTest
{
    @Test
    public void testPhaseProgressionFromOverheadAndHealthIsMonotonic()
    {
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_1,
                FortisSolHereditSolver.parsePhaseFromOverhead("Let's start by testing your footwork."));
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_2,
                FortisSolHereditSolver.parsePhaseFromOverhead("Not bad. Let's try something else..."));
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_3,
                FortisSolHereditSolver.parsePhaseFromOverhead("Impressive. Let's see how you handle this..."));
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_4,
                FortisSolHereditSolver.parsePhaseFromOverhead("You can't win!"));
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_5,
                FortisSolHereditSolver.parsePhaseFromOverhead("Ralos guides my hand!"));
        assertEquals(FortisSolHereditSolver.SolPhase.ENRAGE,
                FortisSolHereditSolver.parsePhaseFromOverhead("LET'S END THIS!"));
        assertNull(FortisSolHereditSolver.parsePhaseFromOverhead("Unrelated chatter"));

        FortisSolHereditSolver.SolPhase p = FortisSolHereditSolver.SolPhase.PHASE_1;
        p = FortisSolHereditSolver.phaseFromHealth(89, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_2, p);
        p = FortisSolHereditSolver.phaseFromHealth(95, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_2, p);
        p = FortisSolHereditSolver.phaseFromHealth(75, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_3, p);
        p = FortisSolHereditSolver.phaseFromHealth(50, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_4, p);
        p = FortisSolHereditSolver.phaseFromHealth(25, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.PHASE_5, p);
        p = FortisSolHereditSolver.phaseFromHealth(10, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.ENRAGE, p);
        p = FortisSolHereditSolver.phaseFromHealth(60, 100, p);
        assertEquals(FortisSolHereditSolver.SolPhase.ENRAGE, p);
    }

    @Test
    public void testAttackAlternationAndPhaseTransitionMemory()
    {
        // Fight opens with Spear 1
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.NONE, true, false, false));

        // Spear 1 -> Spear 2 -> Spear 1
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SPEAR_2,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, true, false, false));
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_2, true, false, false));

        // Shield 1 -> Shield 2 -> Shield 1
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SHIELD_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, false, false, false));
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SHIELD_2,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SHIELD_1, false, false, false));
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SHIELD_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SHIELD_2, false, false, false));

        // Special resets next regular to 1
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, true, true, false));
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SHIELD_1,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SHIELD_1, false, true, false));

        // Phase transition preserves Spear 1 -> Spear 2 when no special happened in between
        assertEquals(FortisSolHereditSolver.SolRegularAttack.SPEAR_2,
                FortisSolHereditSolver.resolveNextRegularAttack(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, true, false, true));
        assertEquals("Spear 2 (Post-Phase)",
                FortisSolHereditSolver.describeExpectedNextRegular(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, false, true));
        assertEquals("Spear 1 (Post-Phase)",
                FortisSolHereditSolver.describeExpectedNextRegular(
                        FortisSolHereditSolver.SolRegularAttack.SPEAR_1, true, true));
        assertEquals("Spear 1 (Post-Phase)",
                FortisSolHereditSolver.describeExpectedNextRegular(
                        FortisSolHereditSolver.SolRegularAttack.SHIELD_1, false, true));
    }

    @Test
    public void testSpearAndShieldDangerGeometryAcrossAllDirections()
    {
        // Sol 5x5 centered around (32, 34): SW = (30, 32), max = (34, 36)
        WorldPoint solSw = FortisColosseumConstants.templatePoint(30, 32);

        for (FortisSolHereditSolver.CardinalDirection dir : FortisSolHereditSolver.CardinalDirection.values())
        {
            Set<WorldPoint> spear1 = FortisSolHereditSolver.computeAoEDangerTiles(
                    FortisSolHereditSolver.SolRegularAttack.SPEAR_1, solSw, dir, Collections.emptySet());
            Set<WorldPoint> spear2 = FortisSolHereditSolver.computeAoEDangerTiles(
                    FortisSolHereditSolver.SolRegularAttack.SPEAR_2, solSw, dir, Collections.emptySet());
            Set<WorldPoint> shield1 = FortisSolHereditSolver.computeAoEDangerTiles(
                    FortisSolHereditSolver.SolRegularAttack.SHIELD_1, solSw, dir, Collections.emptySet());
            Set<WorldPoint> shield2 = FortisSolHereditSolver.computeAoEDangerTiles(
                    FortisSolHereditSolver.SolRegularAttack.SHIELD_2, solSw, dir, Collections.emptySet());

            int cx = solSw.getX() + 2;
            int cy = solSw.getY() + 2;
            // 1 tile back from melee = forwardFromCenter 4
            WorldPoint mid1Back = new WorldPoint(cx + dir.getDx() * 4, cy + dir.getDy() * 4, 0);
            WorldPoint offLeft1Back = new WorldPoint(cx + dir.getDx() * 4 - dir.perpX(), cy + dir.getDy() * 4 - dir.perpY(), 0);
            WorldPoint offRight1Back = new WorldPoint(cx + dir.getDx() * 4 + dir.perpX(), cy + dir.getDy() * 4 + dir.perpY(), 0);
            WorldPoint side1Back = new WorldPoint(cx + dir.getDx() * 4 + dir.perpX() * 2, cy + dir.getDy() * 4 + dir.perpY() * 2, 0);
            // 2 tiles back from melee = forwardFromCenter 5
            WorldPoint mid2Back = new WorldPoint(cx + dir.getDx() * 5, cy + dir.getDy() * 5, 0);

            // Spear 1: mid & side safe, off-centre hit
            assertFalse("Spear 1 mid safe for " + dir, spear1.contains(mid1Back));
            assertFalse("Spear 1 side safe for " + dir, spear1.contains(side1Back));
            assertTrue("Spear 1 off-left danger for " + dir, spear1.contains(offLeft1Back));
            assertTrue("Spear 1 off-right danger for " + dir, spear1.contains(offRight1Back));

            // Spear 2: off-centre safe, mid & side hit
            assertTrue("Spear 2 mid danger for " + dir, spear2.contains(mid1Back));
            assertTrue("Spear 2 side danger for " + dir, spear2.contains(side1Back));
            assertFalse("Spear 2 off-left safe for " + dir, spear2.contains(offLeft1Back));
            assertFalse("Spear 2 off-right safe for " + dir, spear2.contains(offRight1Back));

            // Shield 1: 1 tile back (d==2) safe, 2 tiles back (d==3) danger
            assertFalse("Shield 1 1-back safe for " + dir, shield1.contains(mid1Back));
            assertTrue("Shield 1 2-back danger for " + dir, shield1.contains(mid2Back));

            // Shield 2: 2 tiles back (d==3) safe, 1 tile back (d==2) danger
            assertTrue("Shield 2 1-back danger for " + dir, shield2.contains(mid1Back));
            assertFalse("Shield 2 2-back safe for " + dir, shield2.contains(mid2Back));
        }
    }

    @Test
    public void testHoverAndEmergencySafeTileSelectionAvoidsHazards()
    {
        WorldPoint solSw = FortisColosseumConstants.templatePoint(30, 32);
        WorldPoint player = FortisColosseumConstants.templatePoint(32, 31); // directly south in melee range

        // After Spear 1 -> hover 1 back off-centre (31,30) or (33,30)
        FortisSolHereditSolver.HoverRecommendation afterSpear1 = FortisSolHereditSolver.solveBestSafeTile(
                player, solSw, FortisSolHereditSolver.CardinalDirection.SOUTH,
                FortisSolHereditSolver.SolRegularAttack.NONE,
                FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                false, false, Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        assertNotNull(afterSpear1);
        assertFalse(afterSpear1.isEmergencyDodge());
        assertEquals("HOVER 1B OFF-CTR", afterSpear1.getShortLabel());
        assertEquals(2, FortisSolHereditSolver.chebyshevDistanceToSol(afterSpear1.getTile(), solSw));

        // After Shield 1 -> hover 2 back mid/side (d == 3)
        FortisSolHereditSolver.HoverRecommendation afterShield1 = FortisSolHereditSolver.solveBestSafeTile(
                player, solSw, FortisSolHereditSolver.CardinalDirection.SOUTH,
                FortisSolHereditSolver.SolRegularAttack.NONE,
                FortisSolHereditSolver.SolRegularAttack.SHIELD_1,
                false, false, Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        assertNotNull(afterShield1);
        assertEquals("HOVER 2B MID/SIDE", afterShield1.getShortLabel());
        assertEquals(3, FortisSolHereditSolver.chebyshevDistanceToSol(afterShield1.getTile(), solSw));

        // Emergency Spear 1 dodge with molten sand on center (32,30) picks safe side tile
        Set<WorldPoint> spear1Danger = FortisSolHereditSolver.computeAoEDangerTiles(
                FortisSolHereditSolver.SolRegularAttack.SPEAR_1, solSw,
                FortisSolHereditSolver.CardinalDirection.SOUTH, Collections.emptySet());
        Set<WorldPoint> hazards = new HashSet<>();
        hazards.add(FortisColosseumConstants.templatePoint(32, 30));

        FortisSolHereditSolver.HoverRecommendation dodge = FortisSolHereditSolver.solveBestSafeTile(
                player, solSw, FortisSolHereditSolver.CardinalDirection.SOUTH,
                FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                FortisSolHereditSolver.SolRegularAttack.SPEAR_1,
                false, false, spear1Danger, hazards, Collections.emptySet());
        assertNotNull(dodge);
        assertTrue(dodge.isEmergencyDodge());
        assertFalse(spear1Danger.contains(dodge.getTile()));
        assertFalse(hazards.contains(dodge.getTile()));
        assertTrue(FortisSolHereditSolver.chebyshevDistanceToSol(dodge.getTile(), solSw) >= 1);
    }

    @Test
    public void testTripleParryScheduleStandardAndDelayed()
    {
        assertArrayEquals(new int[]{103, 106, 109}, FortisSolHereditSolver.tripleParryHitTicks(100, false));
        assertArrayEquals(new int[]{103, 106, 110}, FortisSolHereditSolver.tripleParryHitTicks(100, true));

        // Standard (100): parry on 102, 105, 108; drop on 103, 106, 109
        assertEquals(FortisSolHereditSolver.TripleParryStep.WAIT_OFF,
                FortisSolHereditSolver.evaluateTripleParry(100, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.PARRY_MELEE_NOW,
                FortisSolHereditSolver.evaluateTripleParry(102, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.DROP_OFF_NOW,
                FortisSolHereditSolver.evaluateTripleParry(103, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.PARRY_MELEE_NOW,
                FortisSolHereditSolver.evaluateTripleParry(105, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.DROP_OFF_NOW,
                FortisSolHereditSolver.evaluateTripleParry(106, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.PARRY_MELEE_NOW,
                FortisSolHereditSolver.evaluateTripleParry(108, 100, false).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.DROP_OFF_NOW,
                FortisSolHereditSolver.evaluateTripleParry(109, 100, false).getStep());
        assertFalse(FortisSolHereditSolver.evaluateTripleParry(110, 100, false).isActive());

        // Delayed (<50% HP): hit 3 is at 110 so 108 is WAIT_OFF, 109 is PARRY_MELEE_NOW, 110 is DROP_OFF_NOW
        assertEquals(FortisSolHereditSolver.TripleParryStep.WAIT_OFF,
                FortisSolHereditSolver.evaluateTripleParry(108, 100, true).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.PARRY_MELEE_NOW,
                FortisSolHereditSolver.evaluateTripleParry(109, 100, true).getStep());
        assertEquals(FortisSolHereditSolver.TripleParryStep.DROP_OFF_NOW,
                FortisSolHereditSolver.evaluateTripleParry(110, 100, true).getStep());
        assertFalse(FortisSolHereditSolver.evaluateTripleParry(111, 100, true).isActive());
    }

    @Test
    public void testGrappleShoutAndReplyParsers()
    {
        FortisSolHereditSolver.GrappleTarget cape =
                FortisSolHereditSolver.parseGrappleTarget("I'LL BREAK YOUR <col=ffffff>BACK</col>!");
        assertEquals(FortisSolHereditSolver.GrappleTarget.CAPE, cape);
        assertEquals(EquipmentInventorySlot.CAPE, cape.getSlot());
        assertEquals(InterfaceID.Wornitems.SLOT1, cape.getWidgetId());

        assertEquals(FortisSolHereditSolver.GrappleTarget.BODY,
                FortisSolHereditSolver.parseGrappleTarget("Sol Heredit: I'LL CRUSH YOUR BODY!"));
        assertEquals(FortisSolHereditSolver.GrappleTarget.LEGS,
                FortisSolHereditSolver.parseGrappleTarget("I'LL BREAK YOUR LEGS!"));
        assertEquals(FortisSolHereditSolver.GrappleTarget.GLOVES,
                FortisSolHereditSolver.parseGrappleTarget("I'LL TWIST YOUR HANDS OFF!"));
        assertEquals(FortisSolHereditSolver.GrappleTarget.BOOTS,
                FortisSolHereditSolver.parseGrappleTarget("I'LL CUT YOUR FEET OFF!"));

        assertTrue(FortisSolHereditSolver.isGrappleResolvedMessage("You successfully defend your back from Sol Heredit's grapple!"));
        assertTrue(FortisSolHereditSolver.isGrappleResolvedMessage("You perfectly parry Sol Heredit's grapple!"));
        assertTrue(FortisSolHereditSolver.isGrappleResolvedMessage("Sol Heredit grabs hold of your cape and deals massive damage!"));
        assertTrue(FortisSolHereditSolver.isGrappleResolvedMessage("You defended the wrong body part!"));
        assertTrue(FortisSolHereditSolver.isEagerPrayerMessage("Sol Heredit doesn't take kindly to your eager prayer."));
    }
}
