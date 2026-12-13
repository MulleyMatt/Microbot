package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.cox.rooms.CrabsPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.IceDemonPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.ThievingPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.TightropePuzzleHandler;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CoxPuzzleSolversTest
{
    @Test
    public void testCrabsStyleAndStunDurationMath()
    {
        assertEquals(CoxCombatStyle.MELEE, CrabsPuzzleHandler.requiredStyleForCrystal(CoxConstants.OBJ_CRAB_CRYSTAL_CYAN));
        assertEquals(CoxCombatStyle.RANGED, CrabsPuzzleHandler.requiredStyleForCrystal(CoxConstants.OBJ_CRAB_CRYSTAL_MAGENTA));
        assertEquals(CoxCombatStyle.MAGIC, CrabsPuzzleHandler.requiredStyleForCrystal(CoxConstants.OBJ_CRAB_CRYSTAL_YELLOW));
        assertNull(CrabsPuzzleHandler.requiredStyleForCrystal(CoxConstants.OBJ_CRAB_CRYSTAL_WHITE));

        assertEquals(55, CrabsPuzzleHandler.stunDurationForPartySize(1));
        assertEquals(35, CrabsPuzzleHandler.stunDurationForPartySize(2));
        assertEquals(25, CrabsPuzzleHandler.stunDurationForPartySize(4));
        assertEquals(15, CrabsPuzzleHandler.stunDurationForPartySize(7));
    }

    @Test
    public void testIceDemonKindlingScaling()
    {
        assertEquals(54, IceDemonPuzzleHandler.kindlingNeeded(1));
        assertEquals(72, IceDemonPuzzleHandler.kindlingNeeded(2));
        assertEquals(126, IceDemonPuzzleHandler.kindlingNeeded(5));
    }

    @Test
    public void testThievingFourChestClusterDetection()
    {
        List<WorldPoint> chests = List.of(
                new WorldPoint(3300, 5200, 0),
                new WorldPoint(3302, 5200, 0),
                new WorldPoint(3300, 5202, 0),
                new WorldPoint(3302, 5202, 0),
                new WorldPoint(3315, 5215, 0)
        );
        Set<WorldPoint> cluster = ThievingPuzzleHandler.findFourChestClusters(chests);
        assertEquals(4, cluster.size());
        assertFalse(cluster.contains(new WorldPoint(3315, 5215, 0)));
        assertTrue(cluster.contains(new WorldPoint(3300, 5200, 0)));
    }

    @Test
    public void testTightropePrayerPriority()
    {
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                TightropePuzzleHandler.resolveTightropePrayer(2, 2, true, true));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                TightropePuzzleHandler.resolveTightropePrayer(2, 2, false, true));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                TightropePuzzleHandler.resolveTightropePrayer(1, 0, false, false));
        assertNull(TightropePuzzleHandler.resolveTightropePrayer(0, 0, false, false));
    }
}
