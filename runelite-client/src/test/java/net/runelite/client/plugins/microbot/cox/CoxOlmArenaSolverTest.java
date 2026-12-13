package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.cox.rooms.OlmArenaSolver;
import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class CoxOlmArenaSolverTest
{
    @Test
    public void testEastAndWestTileSymmetry()
    {
        WorldPoint eastPinky = new WorldPoint(3237, 5734, 0);
        WorldPoint westPinky = OlmArenaSolver.orient(eastPinky, OlmArenaSolver.OlmSide.WEST);
        assertEquals(new WorldPoint(3228, 5746, 0), westPinky);

        WorldPoint eastThumb = new WorldPoint(3237, 5737, 0);
        WorldPoint westThumb = OlmArenaSolver.orient(eastThumb, OlmArenaSolver.OlmSide.WEST);
        assertEquals(new WorldPoint(3228, 5743, 0), westThumb);

        WorldPoint eastMage = new WorldPoint(3237, 5746, 0);
        WorldPoint westMage = OlmArenaSolver.orient(eastMage, OlmArenaSolver.OlmSide.WEST);
        assertEquals(new WorldPoint(3228, 5734, 0), westMage);

        assertEquals(eastPinky, OlmArenaSolver.mirrorEastToWest(westPinky));
    }

    @Test
    public void testSoloMageAndMeleeGuidanceAndHeadTurn()
    {
        OlmArenaSolver.OlmArenaState mageState = OlmArenaSolver.OlmArenaState.builder()
                .side(OlmArenaSolver.OlmSide.EAST)
                .headFacing(OlmArenaSolver.HeadFacing.MAGE_SIDE)
                .method(CoxConfig.OlmMethod.SOLO_3_0_AND_4_1)
                .mageHandAlive(true)
                .meleeHandAlive(true)
                .playerTile(new WorldPoint(3228, 5746, 0))
                .build();
        OlmArenaSolver.OlmArenaSolution mageSol = OlmArenaSolver.solve(mageState);
        assertEquals("3:0 TURN MID", mageSol.getPrimaryLabel());
        assertEquals(new WorldPoint(3233, 5741, 0), mageSol.getPrimaryRecommendedTile());

        OlmArenaSolver.OlmArenaState meleeState = OlmArenaSolver.OlmArenaState.builder()
                .side(OlmArenaSolver.OlmSide.EAST)
                .headFacing(OlmArenaSolver.HeadFacing.MIDDLE)
                .method(CoxConfig.OlmMethod.SOLO_3_0_AND_4_1)
                .mageHandAlive(false)
                .meleeHandAlive(true)
                .playerTile(new WorldPoint(3237, 5739, 0))
                .build();
        OlmArenaSolver.OlmArenaSolution meleeSol = OlmArenaSolver.solve(meleeState);
        assertEquals("4:1 THUMB", meleeSol.getPrimaryLabel());
        assertEquals(new WorldPoint(3237, 5737, 0), meleeSol.getPrimaryRecommendedTile());
    }

    @Test
    public void testHazardDodgeAndHealingPoolPriority()
    {
        WorldPoint playerTile = new WorldPoint(3237, 5737, 0);
        OlmArenaSolver.OlmArenaState dangerState = OlmArenaSolver.OlmArenaState.builder()
                .side(OlmArenaSolver.OlmSide.EAST)
                .headFacing(OlmArenaSolver.HeadFacing.MIDDLE)
                .method(CoxConfig.OlmMethod.SOLO_3_0_AND_4_1)
                .mageHandAlive(false)
                .meleeHandAlive(true)
                .playerTile(playerTile)
                .fallingCrystalCenters(Set.of(playerTile))
                .acidPools(Set.of(new WorldPoint(3237, 5738, 0)))
                .build();

        OlmArenaSolver.OlmArenaSolution sol = OlmArenaSolver.solve(dangerState);
        assertTrue(sol.isPlayerInDanger());
        assertNotNull(sol.getSafeDodgeTile());
        assertFalse(sol.getDangerTiles().contains(sol.getSafeDodgeTile()));
        assertEquals("SAFE DODGE", sol.getPrimaryLabel());

        WorldPoint healPool = new WorldPoint(3231, 5740, 0);
        OlmArenaSolver.OlmArenaState healState = OlmArenaSolver.OlmArenaState.builder()
                .side(OlmArenaSolver.OlmSide.EAST)
                .headPhase(true)
                .playerTile(playerTile)
                .healPoolTiles(Set.of(healPool))
                .build();
        OlmArenaSolver.OlmArenaSolution healSol = OlmArenaSolver.solve(healState);
        assertEquals(healPool, healSol.getPrimaryRecommendedTile());
        assertEquals("STAND: HEAL POOL", healSol.getPrimaryLabel());
    }

    @Test
    public void testPrayerSphereOverridesAutoAttack()
    {
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                OlmArenaSolver.resolveOverheadPrayer(Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_MAGIC));
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                OlmArenaSolver.resolveOverheadPrayer(null, Prayer.PROTECT_FROM_MISSILES));
    }
}
