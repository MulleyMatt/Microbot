package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SailingDockZoneDetectorTest
{
    @Test
    public void testClustersSeparateAdjacentPortsAndContainsBoatInsidePandemoniumAndMusaPoint()
    {
        List<WorldPoint> buoys = Arrays.asList(
                // Pandemonium dock buoys
                new WorldPoint(3068, 2974, 0),
                new WorldPoint(3076, 2974, 0),
                new WorldPoint(3076, 2998, 0),
                new WorldPoint(3084, 2974, 0),
                new WorldPoint(3084, 2982, 0),
                new WorldPoint(3084, 2990, 0),
                new WorldPoint(3084, 2998, 0),
                // Musa Point dock buoys
                new WorldPoint(2962, 3156, 0),
                new WorldPoint(2974, 3156, 0),
                new WorldPoint(2974, 3150, 0),
                new WorldPoint(2974, 3144, 0),
                new WorldPoint(2968, 3156, 0),
                // Neitiznot sparse 2-buoy dock
                new WorldPoint(2304, 3789, 0),
                new WorldPoint(2304, 3771, 0),
                // Aldarin vs Sunset Coast (closest distinct ports ~39 tiles apart)
                new WorldPoint(1450, 2979, 0),
                new WorldPoint(1461, 2984, 0),
                new WorldPoint(1500, 2979, 0),
                new WorldPoint(1514, 2965, 0)
        );
        List<WorldPoint> anchors = Arrays.asList(
                new WorldPoint(3069, 2981, 0), // Pandemonium mooring buoy
                new WorldPoint(3070, 2987, 0), // Pandemonium gangplank
                new WorldPoint(2961, 3152, 0), // Musa Point mooring buoy
                new WorldPoint(2961, 3146, 0), // Musa Point gangplank
                new WorldPoint(2309, 3782, 0), // Neitiznot gangplank
                new WorldPoint(1454, 2977, 0), // Aldarin
                new WorldPoint(1506, 2971, 0)  // Sunset Coast
        );

        List<SailingDockZoneDetector.DockZone> zones = SailingDockZoneDetector.buildDockZones(buoys, anchors);
        assertEquals(5, zones.size());

        // Pandemonium interior vs outer boundary line vs open water
        assertTrue(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(3083, 2987, 0), zones));
        assertFalse(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(3084, 2987, 0), zones));
        assertFalse(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(3086, 2987, 0), zones));

        // Musa Point
        assertTrue(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(2970, 3150, 0), zones));
        assertFalse(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(2975, 3150, 0), zones));

        // Sparse Neitiznot zone (width 5 -> no x inset)
        assertTrue(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(2306, 3780, 0), zones));

        // Water channel between Aldarin and Sunset Coast stays outside both clusters
        assertFalse(SailingDockZoneDetector.isInsideAnyDockZone(new WorldPoint(1480, 2978, 0), zones));

        // Trial boundary buoy is not a dock buoy or anchor
        assertFalse(SailingDockZoneDetector.isDockBuoyId(ObjectID1.SAILING_BT_BOUNDARY_BUOY));
        assertFalse(SailingDockZoneDetector.isDockAnchorId(ObjectID1.SAILING_BT_BOUNDARY_BUOY));
        assertTrue(SailingDockZoneDetector.isDockBuoyId(ObjectID1.BUOY_DOCK_DEFAULT01));
        assertTrue(SailingDockZoneDetector.isDockAnchorId(ObjectID1.SAILING_GANGPLANK_THE_PANDEMONIUM));
        assertTrue(SailingDockZoneDetector.isDockAnchorId(ObjectID1.SAILING_DOCKING_BUOY_THE_PANDEMONIUM));
    }

    @Test
    public void testDockStopStateMachinePreventsLeaveFightAndHandlesRetryAndDisarm()
    {
        SailingDockZoneDetector.DockStopStateMachine sm = new SailingDockZoneDetector.DockStopStateMachine();

        // Starting inside dock while navigating must not stop-navigate
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, true, 1));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, true, 2));

        // Brief 2-tick exit does not arm arrival trigger
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 3));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 4));
        assertFalse(sm.isArmedForDockStop());
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, true, 5));

        // 3 ticks at sea arms the state machine
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 6));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 7));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 8));
        assertTrue(sm.isArmedForDockStop());

        // Entering dock while in a trial must disarm and never fire
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, true, false, 9));
        assertFalse(sm.isArmedForDockStop());

        // Re-arm for normal voyage (3 ticks outside)
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 7));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 8));
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, false, 9));

        // Arrival inside dock on tick 10 triggers Stop-navigating
        assertTrue(sm.updateAndShouldStopNavigating(true, true, true, false, true, 10));
        sm.markDispatched(10);

        // Debounced on tick 11, retries on tick 12 while navigating is still true
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, true, 11));
        assertTrue(sm.updateAndShouldStopNavigating(true, true, true, false, true, 12));
        sm.markDispatched(12);

        // Once helm leaves navigating state on tick 13, disarms cleanly
        assertFalse(sm.updateAndShouldStopNavigating(true, true, false, false, true, 13));
        assertFalse(sm.isStopPending());
        assertFalse(sm.isArmedForDockStop());

        // Clicking Navigate again inside the same dock to leave must NOT fire Stop-navigating
        assertFalse(sm.updateAndShouldStopNavigating(true, true, true, false, true, 14));
    }

    @Test
    public void testSingleIsolatedBuoyDoesNotCreateDockZone()
    {
        List<SailingDockZoneDetector.DockZone> zones = SailingDockZoneDetector.buildDockZones(
                Collections.singletonList(new WorldPoint(3000, 3000, 0)),
                Collections.emptyList()
        );
        assertTrue(zones.isEmpty());
    }
}
