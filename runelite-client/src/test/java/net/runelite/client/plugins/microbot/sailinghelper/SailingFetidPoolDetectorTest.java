package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SailingFetidPoolDetectorTest
{
    @Test
    public void testIsFetidPoolIdAcceptsOnlyHazardPools()
    {
        assertTrue(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_FETID_POOL));
        assertTrue(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_FETID_POOL_2X2));
        assertTrue(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_FETID_POOL_3X3A));
        assertTrue(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_FETID_POOL_3X3B));
        assertTrue(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_FETID_POOL_3X3C));

        // Ambient VFX and rock outcrops must never trigger Release-mote
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_HAZARD_FETID_WATERS_AMBIENT_3X3_FAST));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_HAZARD_FETID_WATERS_AMBIENT_3X3_SLOW));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.SAILING_HAZARD_FETID_WATERS_AMBIENT_1X1));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.OCEAN_OUTCROP_ROCK03));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.OCEAN_OUTCROP_ROCK05));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.OCEAN_OUTCROP_ROCK06));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.OCEAN_OUTCROP_ROCK07));
        assertFalse(SailingFetidPoolDetector.isFetidPoolId(ObjectID1.OCEAN_OUTCROP_ROCK08));
    }

    @Test
    public void testResolveForwardUnitVectorCardinalsDiagonalsAndDeltaFallback()
    {
        assertVector(0.0, -1.0, SailingFetidPoolDetector.resolveForwardUnitVector(0, null, null));     // South
        assertVector(-1.0, 0.0, SailingFetidPoolDetector.resolveForwardUnitVector(512, null, null));   // West
        assertVector(0.0, 1.0, SailingFetidPoolDetector.resolveForwardUnitVector(1024, null, null));   // North
        assertVector(1.0, 0.0, SailingFetidPoolDetector.resolveForwardUnitVector(1536, null, null));   // East

        double invSqrt2 = 1.0 / Math.sqrt(2.0);
        assertVector(-invSqrt2, -invSqrt2, SailingFetidPoolDetector.resolveForwardUnitVector(256, null, null));  // SW
        assertVector(invSqrt2, 1.0 * invSqrt2, SailingFetidPoolDetector.resolveForwardUnitVector(1280, null, null)); // NE

        // Delta fallback when orientation is unavailable (-1)
        assertVector(0.0, 1.0, SailingFetidPoolDetector.resolveForwardUnitVector(
                -1, new WorldPoint(2400, 3010, 0), new WorldPoint(2400, 3008, 0)));
        assertNull(SailingFetidPoolDetector.resolveForwardUnitVector(
                -1, new WorldPoint(2400, 3010, 0), new WorldPoint(2400, 3010, 0)));
        assertNull(SailingFetidPoolDetector.resolveForwardUnitVector(
                -1, new WorldPoint(2400, 3010, 0), null));
    }

    @Test
    public void testFindUpcomingFetidPoolGeometry()
    {
        SailingFetidPoolDetector.FetidPoolZone northPool =
                new SailingFetidPoolDetector.FetidPoolZone(2399, 2401, 3009, 3011, 0);
        List<SailingFetidPoolDetector.FetidPoolZone> pools = Collections.singletonList(northPool);

        // Heading North (1024) from y=3006 -> edge y=3008.5 is 2.5 tiles ahead (within default lookahead 3)
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3006, 0), 1024, null, pools, 3));

        // Direct outer tile alignment x=2401 matches
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2401, 3006, 0), 1024, null, pools, 3));

        // Too far away: y=3005 -> edge y=3008.5 is 3.5 tiles ahead (> 3)
        assertNull(SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3005, 0), 1024, null, pools, 3));

        // Adjacent clear-water lane (x=2402, dist 0.50 > 0.40) and wide pass (x=2403, dist 1.50 > 0.40) must NOT trigger
        assertNull(SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2402, 3006, 0), 1024, null, pools, 3));
        assertNull(SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2403, 3006, 0), 1024, null, pools, 3));

        // Target orientation dodge: turning East (1536) away while lagging orientation is still North (1024)
        assertNull(SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3006, 0), 1024, 1536, null, pools, 3,
                SailingFetidPoolDetector.DEFAULT_CORRIDOR_HALF_WIDTH));
        // Turning North (1024) into pool while lagging orientation is still East (1536)
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3006, 0), 1536, 1024, null, pools, 3,
                SailingFetidPoolDetector.DEFAULT_CORRIDOR_HALF_WIDTH));

        // Pool behind boat (heading South = 0 from y=3006)
        assertNull(SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3006, 0), 0, null, pools, 3));

        // Inside pool heading North (still intersecting ray start 0.5)
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3010, 0), 1024, null, pools, 3));

        // Diagonal NE approach (1280)
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2397, 3007, 0), 1280, null, pools, 5));

        // Nearest pool wins when two pools are ahead
        SailingFetidPoolDetector.FetidPoolZone farPool =
                new SailingFetidPoolDetector.FetidPoolZone(2399, 2401, 3013, 3015, 0);
        assertEquals(northPool, SailingFetidPoolDetector.findUpcomingFetidPool(
                new WorldPoint(2400, 3003, 0), 1024, null, Arrays.asList(farPool, northPool), 14));
    }

    @Test
    public void testWindMoteControllerModesSuppressionAndRetryRotation()
    {
        SailingWindMoteController controller = new SailingWindMoteController();
        SailingSnapshot fullCharges = SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build();

        // TRIAL_HOTSPOTS_ONLY must require inTrial == true
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, false, false, true, 10));
        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, true, 10));

        // FETID_POOLS_ONLY never auto-dumps at full charges outside pools or outside trials
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, false, true, 10));
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, false, true, false, 10));
        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 10));

        // Dispatch rotation when unconfirmed: 0 -> 1 -> 2 -> 0
        assertEquals(0, controller.getDispatchPreferenceOffset());
        controller.markDispatched(10, 2);
        assertEquals(1, controller.getDispatchPreferenceOffset());
        // Retry blocked at tick 11 (< 2 ticks)
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 11));
        // Retry allowed at tick 12
        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 12));
        controller.markDispatched(12, 2);
        assertEquals(2, controller.getDispatchPreferenceOffset());
        controller.markDispatched(14, 2);
        assertEquals(0, controller.getDispatchPreferenceOffset());

        // Charge drop confirms release and activates boost protection window (5 ticks)
        controller.observeCharges(1, 15);
        assertEquals(0, controller.getDispatchPreferenceOffset());
        SailingSnapshot oneCharge = fullCharges.toBuilder().windCharges(1).build();
        assertFalse(controller.shouldRelease(oneCharge, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 19));
        assertTrue(controller.shouldRelease(oneCharge, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 20));

        // Server speedBoostTicksRemaining > 1 also suppresses release
        SailingSnapshot serverBoosted = oneCharge.toBuilder().speedBoostTicksRemaining(4).build();
        assertFalse(controller.shouldRelease(serverBoosted, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 20));

        // Sail trim chat confirmation also suppresses release
        controller.onSpeedBoostConfirmed(30, SailingWindMoteController.SPEED_BOOST_PROTECT_TICKS);
        assertFalse(controller.shouldRelease(oneCharge, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 34));
        assertNotNull(oneCharge);
    }

    @Test
    public void testFinalSprintBoostZoneDumping()
    {
        SailingWindMoteController controller = new SailingWindMoteController();
        SailingSnapshot fullCharges = SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build();

        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, false, true, 10));
        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_AND_HOTSPOTS, true, false, false, true, 10));
        assertTrue(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_AND_FULL, true, false, false, true, 10));
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, false, false, true, 10));
        assertFalse(controller.shouldRelease(fullCharges, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, false, false, false, true, 10));

        // Consecutive dumping is suppressed until the first speed boost expires
        controller.markDispatched(10, 2);
        controller.observeCharges(1, 11);
        SailingSnapshot oneCharge = fullCharges.toBuilder().windCharges(1).build();
        assertFalse(controller.shouldRelease(oneCharge, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, false, true, 15));
        assertTrue(controller.shouldRelease(oneCharge, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, false, true, 16));
    }

    private static void assertVector(double expectedX, double expectedY, double[] actual)
    {
        assertNotNull(actual);
        assertEquals(expectedX, actual[0], 1e-6);
        assertEquals(expectedY, actual[1], 1e-6);
    }
}
