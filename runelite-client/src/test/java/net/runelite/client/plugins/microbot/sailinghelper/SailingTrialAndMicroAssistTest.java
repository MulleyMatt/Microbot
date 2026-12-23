package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.api.boat.data.PortTaskData;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SailingTrialAndMicroAssistTest
{
    @Test
    public void testTrialRoutesLoadedInterpolatedAndHotspotsMapped()
    {
        SailingTrialRoutes.TrialRoute temporMarlin = SailingTrialRoutes.find(
                SailingTrialRoutes.TrialLocation.TEMPOR_TANTRUM,
                SailingTrialRoutes.TrialRank.MARLIN
        );
        assertNotNull(temporMarlin);
        assertTrue(temporMarlin.getInterpolatedPoints().size() >= temporMarlin.getRawPoints().size());

        SailingTrialRoutes.TrialRoute jubblyMarlin = SailingTrialRoutes.find(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN
        );
        assertNotNull(jubblyMarlin);
        assertEquals(18, jubblyMarlin.getToadOrder().size());
        assertEquals(Arrays.asList(
                SailingTrialRoutes.ToadFlagColor.ORANGE,
                SailingTrialRoutes.ToadFlagColor.TEAL,
                SailingTrialRoutes.ToadFlagColor.WHITE,
                SailingTrialRoutes.ToadFlagColor.PINK,
                SailingTrialRoutes.ToadFlagColor.TEAL,
                SailingTrialRoutes.ToadFlagColor.ORANGE,
                SailingTrialRoutes.ToadFlagColor.BLUE,
                SailingTrialRoutes.ToadFlagColor.RED,
                SailingTrialRoutes.ToadFlagColor.YELLOW,
                SailingTrialRoutes.ToadFlagColor.YELLOW,
                SailingTrialRoutes.ToadFlagColor.RED,
                SailingTrialRoutes.ToadFlagColor.BLUE,
                SailingTrialRoutes.ToadFlagColor.PINK,
                SailingTrialRoutes.ToadFlagColor.WHITE,
                SailingTrialRoutes.ToadFlagColor.TEAL,
                SailingTrialRoutes.ToadFlagColor.ORANGE,
                SailingTrialRoutes.ToadFlagColor.PINK,
                SailingTrialRoutes.ToadFlagColor.WHITE
        ), jubblyMarlin.getToadOrder());
        assertEquals(6, jubblyMarlin.getWindMoteHotspots().size());
        assertEquals(6, jubblyMarlin.getWindMoteInterpolatedIndices().size());
        assertEquals(4, jubblyMarlin.getParCheckpoints().size());
        assertEquals(45, jubblyMarlin.getParCheckpoints().get(0).getParTimeSeconds());
        assertEquals(195, jubblyMarlin.getParCheckpoints().get(1).getParTimeSeconds());
        assertEquals(245, jubblyMarlin.getParCheckpoints().get(2).getParTimeSeconds());
        assertEquals(310, jubblyMarlin.getParCheckpoints().get(3).getParTimeSeconds());

        List<SailingTrialRoutes.RouteSegment> expectedOrder = Arrays.asList(
                SailingTrialRoutes.RouteSegment.JUBBLY_LAP_1_GREEN,
                SailingTrialRoutes.RouteSegment.JUBBLY_LAP_2_ORANGE,
                SailingTrialRoutes.RouteSegment.JUBBLY_LAP_2_YELLOW,
                SailingTrialRoutes.RouteSegment.JUBBLY_LAP_3_RED
        );
        int lastSegOrdinal = -1;
        for (int i = 0; i < jubblyMarlin.getInterpolatedPoints().size(); i++)
        {
            SailingTrialRoutes.RouteSegment seg = jubblyMarlin.getSegmentAtInterpolatedIndex(i);
            int ord = expectedOrder.indexOf(seg);
            assertTrue("Unexpected segment " + seg, ord >= 0);
            assertTrue("Segment order regressed at index " + i, ord >= lastSegOrdinal);
            lastSegOrdinal = ord;
        }
        assertEquals(3, lastSegOrdinal);

        List<WorldPoint> ahead = SailingTrialTracker.sliceAheadPoints(jubblyMarlin.getInterpolatedPoints(), 3, 15);
        assertEquals(15, ahead.size());

        int nextIdx = SailingTrialTracker.advanceWaypointIndex(
                jubblyMarlin.getInterpolatedPoints(),
                0,
                jubblyMarlin.getInterpolatedPoints().get(0),
                SailingTrialTracker.WAYPOINT_VISIT_RADIUS
        );
        assertTrue(nextIdx >= 1);
    }

    @Test
    public void testJubblyMarlinAlternateCoversAll56CratesAndSharpTurns() throws Exception
    {
        SailingTrialRoutes.TrialRoute route = SailingTrialRoutes.find(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN
        );
        assertNotNull(route);
        List<WorldPoint> pts = route.getInterpolatedPoints();

        int[][] crates = {
                {2412, 3026}, {2396, 3010}, {2378, 3008}, {2362, 2998}, {2353, 2977}, {2345, 2974}, {2320, 2976}, {2297, 2978},
                {2280, 2978}, {2290, 2998}, {2301, 3019}, {2311, 3021}, {2345, 2991}, {2358, 2964}, {2367, 2948}, {2386, 2940},
                {2421, 2938}, {2434, 2949}, {2439, 2990},
                {2332, 2972}, {2416, 3001}, {2414, 2992}, {2422, 2975}, {2420, 2959}, {2409, 2948}, {2390, 2956}, {2382, 2970},
                {2250, 2992}, {2239, 3008}, {2248, 3023}, {2273, 3006}, {2301, 2992}, {2326, 2982}, {2333, 2956}, {2355, 2930},
                {2370, 2929}, {2400, 2925}, {2439, 2926}, {2463, 2944}, {2464, 2961}, {2449, 2971}, {2447, 2989}, {2447, 3001},
                {2330, 3016}, {2413, 3016}, {2393, 3020}, {2371, 3022}, {2353, 3028}, {2341, 3031}, {2323, 3037},
                {2307, 3033}, {2353, 3005}, {2379, 2993}, {2396, 2980}, {2408, 2967}, {2432, 2977}
        };
        assertEquals(56, crates.length);
        for (int[] crate : crates)
        {
            double bestDist = Double.POSITIVE_INFINITY;
            for (int i = 0; i < pts.size() - 1; i++)
            {
                bestDist = Math.min(bestDist, distancePointToSegment(crate[0], crate[1], pts.get(i), pts.get(i + 1)));
            }
            assertTrue("Crate (" + crate[0] + "," + crate[1] + ") too far: " + bestDist, bestDist <= 2.5);
        }

        // Sharp turn HARD LEFT -> HARD RIGHT must not skip HARD LEFT prematurely
        int hardLeftIdx = findIndexByPoint(pts, new WorldPoint(2316, 3042, 0));
        int hardRightIdx = findIndexByPoint(pts, new WorldPoint(2307, 3034, 0));
        assertTrue(hardLeftIdx > 0 && hardRightIdx > hardLeftIdx);
        int cur = hardLeftIdx - 2;
        cur = SailingTrialTracker.advanceWaypointIndex(pts, cur, new WorldPoint(2323, 3037, 0), SailingTrialTracker.WAYPOINT_VISIT_RADIUS);
        assertEquals(hardLeftIdx, cur);
        cur = SailingTrialTracker.advanceWaypointIndex(pts, cur, new WorldPoint(2320, 3040, 0), SailingTrialTracker.WAYPOINT_VISIT_RADIUS);
        assertTrue(cur <= hardRightIdx);
        cur = SailingTrialTracker.advanceWaypointIndex(pts, cur, new WorldPoint(2316, 3042, 0), SailingTrialTracker.WAYPOINT_VISIT_RADIUS);
        assertTrue(cur >= hardLeftIdx + 1);

        // Optional Lap 2 Supply boost shortcut recovers cleanly onto JUBBLY_LAP_2_YELLOW
        int approachSupplyIdx = findIndexByPoint(pts, new WorldPoint(2274, 3005, 0));
        assertTrue(approachSupplyIdx > 0);
        int shortcutIdx = approachSupplyIdx;
        WorldPoint[] shortcutPath = {
                new WorldPoint(2274, 3005, 0),
                new WorldPoint(2264, 3007, 0),
                new WorldPoint(2252, 3007, 0),
                new WorldPoint(2255, 2997, 0)
        };
        for (WorldPoint pos : shortcutPath)
        {
            shortcutIdx = SailingTrialTracker.advanceWaypointIndex(pts, shortcutIdx, pos, SailingTrialTracker.WAYPOINT_VISIT_RADIUS);
        }
        assertEquals(SailingTrialRoutes.RouteSegment.JUBBLY_LAP_2_YELLOW, route.getSegmentAtInterpolatedIndex(shortcutIdx));

        // Clamping safety when lastVisited >= points.size()
        assertEquals(pts.size() - 1, SailingTrialTracker.advanceWaypointIndex(
                pts, pts.size() + 5, pts.get(0), SailingTrialTracker.WAYPOINT_VISIT_RADIUS));

        // Null-safe 4-arg constructor ignores null waypoints
        SailingTrialRoutes.TrialRoute safeRoute = new SailingTrialRoutes.TrialRoute(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                Arrays.asList(null, new SailingTrialRoutes.RouteWaypoint(
                        new WorldPoint(2400, 3000, 0),
                        SailingTrialRoutes.RouteSegment.JUBBLY_LAP_1_GREEN,
                        null, false, null, 0)),
                null
        );
        assertEquals(1, safeRoute.getRawPoints().size());

        // Par checkpoints advance 45 -> 195 -> 245 -> 310
        assertEquals(45, route.getNextParCheckpoint(0).getParTimeSeconds());
        assertEquals(195, route.getNextParCheckpoint(route.getParCheckpoints().get(0).getInterpolatedIndex() + 1).getParTimeSeconds());
        assertEquals(245, route.getNextParCheckpoint(route.getParCheckpoints().get(1).getInterpolatedIndex() + 1).getParTimeSeconds());
        assertEquals(310, route.getNextParCheckpoint(route.getParCheckpoints().get(2).getInterpolatedIndex() + 1).getParTimeSeconds());
        assertEquals(310, route.getNextParCheckpoint(pts.size() + 5).getParTimeSeconds());

        // Final sprint boost zone activates at (2383, 2950) through finish on standard route
        int sprintIdx = findIndexByPoint(pts, new WorldPoint(2383, 2950, 0));
        assertTrue(sprintIdx > 0);
        assertFalse(route.isInFinalSprintBoostZone(sprintIdx - 1));
        assertTrue(route.isInFinalSprintBoostZone(sprintIdx));
        assertTrue(route.isInFinalSprintBoostZone(pts.size() - 1));

        // Optional Lap 2 Supply boost shortcut route variant
        SailingTrialRoutes.TrialRoute shortcutRoute = SailingTrialRoutes.find(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                true
        );
        assertNotNull(shortcutRoute);
        List<WorldPoint> shortcutPts = shortcutRoute.getInterpolatedPoints();
        assertTrue(shortcutPts.size() < pts.size());
        assertEquals(7, shortcutRoute.getWindMoteHotspots().size());
        assertTrue(shortcutRoute.getWindMoteHotspots().contains(new WorldPoint(2264, 3007, 0)));
        assertEquals(4, shortcutRoute.getParCheckpoints().size());
        assertTrue(findIndexByPoint(shortcutPts, new WorldPoint(2264, 3007, 0)) > 0);
        assertTrue(findIndexByPoint(shortcutPts, new WorldPoint(2259, 3004, 0)) > 0);
        assertTrue(findIndexByPoint(shortcutPts, new WorldPoint(2252, 3005, 0)) > 0);
        for (int[] crate : crates)
        {
            double bestDist = Double.POSITIVE_INFINITY;
            for (int i = 0; i < shortcutPts.size() - 1; i++)
            {
                bestDist = Math.min(bestDist, distancePointToSegment(crate[0], crate[1], shortcutPts.get(i), shortcutPts.get(i + 1)));
            }
            assertTrue("Shortcut crate (" + crate[0] + "," + crate[1] + ") too far: " + bestDist, bestDist <= 2.5);
        }
        int shortcutSprintIdx = findIndexByPoint(shortcutPts, new WorldPoint(2383, 2950, 0));
        assertTrue(shortcutSprintIdx > 0);
        assertFalse(shortcutRoute.isInFinalSprintBoostZone(shortcutSprintIdx - 1));
        assertTrue(shortcutRoute.isInFinalSprintBoostZone(shortcutSprintIdx));
        assertTrue(shortcutRoute.isInFinalSprintBoostZone(shortcutPts.size() - 1));

        // Tracker switches routes and clamps lastVisitedIndex when moving to shorter shortcut route
        SailingTrialTracker tracker = new SailingTrialTracker();
        java.lang.reflect.Field trialField = SailingTrialTracker.class.getDeclaredField("currentTrial");
        trialField.setAccessible(true);
        trialField.set(tracker, new SailingTrialTracker.TrialState(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                180, 321, 1, 3, 40, 56, false, true, 5
        ));
        java.lang.reflect.Field idxField = SailingTrialTracker.class.getDeclaredField("lastVisitedIndex");
        idxField.setAccessible(true);
        idxField.setInt(tracker, pts.size() - 1);
        assertEquals(route, tracker.getActiveRoute());
        tracker.setJubblyLap2SupplyShortcut(true);
        assertEquals(shortcutRoute, tracker.getActiveRoute());
        assertEquals(shortcutPts.size() - 1, tracker.getLastVisitedIndex());
        assertTrue(tracker.isInFinalSprintBoostZone());
        tracker.setJubblyLap2SupplyShortcut(false);
        assertEquals(route, tracker.getActiveRoute());
    }

    private static int findIndexByPoint(List<WorldPoint> points, WorldPoint target)
    {
        for (int i = 0; i < points.size(); i++)
        {
            if (points.get(i).equals(target))
            {
                return i;
            }
        }
        return -1;
    }

    private static double distancePointToSegment(double px, double py, WorldPoint a, WorldPoint b)
    {
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        if (dx == 0.0 && dy == 0.0)
        {
            return Math.hypot(px - a.getX(), py - a.getY());
        }
        double t = Math.max(0.0, Math.min(1.0, ((px - a.getX()) * dx + (py - a.getY()) * dy) / (dx * dx + dy * dy)));
        return Math.hypot(px - (a.getX() + t * dx), py - (a.getY() + t * dy));
    }

    @Test
    public void testHotspotMatchingRespectsLapProgress() throws Exception
    {
        SailingTrialRoutes.TrialRoute jubblyMarlin = SailingTrialRoutes.find(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN
        );
        assertNotNull(jubblyMarlin);
        WorldPoint firstHotspot = jubblyMarlin.getWindMoteHotspots().get(0);
        int firstInterpIdx = jubblyMarlin.getWindMoteInterpolatedIndices().get(0);

        SailingTrialTracker tracker = new SailingTrialTracker();
        SailingTrialTracker.TrialState state = new SailingTrialTracker.TrialState(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                30, 321, 0, 3, 10, 56, false, true, 12
        );
        java.lang.reflect.Field trialField = SailingTrialTracker.class.getDeclaredField("currentTrial");
        trialField.setAccessible(true);
        trialField.set(tracker, state);
        java.lang.reflect.Field idxField = SailingTrialTracker.class.getDeclaredField("lastVisitedIndex");
        idxField.setAccessible(true);

        // On lap 1 at the first hotspot index -> matches
        idxField.setInt(tracker, firstInterpIdx);
        assertTrue(tracker.isNearWindMoteHotspot(firstHotspot));

        // On a much later lap passing nearby coordinates -> does NOT misfire
        idxField.setInt(tracker, firstInterpIdx + 40);
        assertFalse(tracker.isNearWindMoteHotspot(firstHotspot));

        // Within the tightened 4-tile circular radius -> matches
        idxField.setInt(tracker, firstInterpIdx);
        assertTrue(tracker.isNearWindMoteHotspot(new WorldPoint(firstHotspot.getX() + 3, firstHotspot.getY(), 0)));
        // Outside the tightened 4-tile radius -> does NOT match
        assertFalse(tracker.isNearWindMoteHotspot(new WorldPoint(firstHotspot.getX() + 5, firstHotspot.getY(), 0)));
        // Diagonal corner (3, 3) is 4.24 tiles Euclidean (> 4) -> does NOT match
        assertFalse(tracker.isNearWindMoteHotspot(new WorldPoint(firstHotspot.getX() + 3, firstHotspot.getY() + 3, 0)));
        // Wrong plane -> does NOT match
        assertFalse(tracker.isNearWindMoteHotspot(new WorldPoint(firstHotspot.getX(), firstHotspot.getY(), 1)));
    }

    @Test
    public void testCourierRetrievalDetectionAndBoardClassification()
    {
        // Board = Port Sarim, Cargo = Pandemonium -> Retrieval (2x XP)
        assertTrue(SailingCourierAdvisor.isRetrievalTask(PortTaskData.PORT_SARIM_SPICE_DELIVERY_2));
        // Board = Port Sarim, Cargo = Port Sarim -> Normal delivery
        assertFalse(SailingCourierAdvisor.isRetrievalTask(PortTaskData.PANDEMONIUM_PLATEBODY_DELIVERY_1));

        Set<PortLocation> sarimPandemonium = SailingCourierAdvisor.getRecommendedPortsForStep(
                SailingRouteStep.COURIER_SARIM_PANDEMONIUM);
        assertTrue(sarimPandemonium.contains(PortLocation.PORT_SARIM));
        assertTrue(sarimPandemonium.contains(PortLocation.PANDEMONIUM));

        assertEquals(
                SailingCourierAdvisor.BoardEntryPriority.RETRIEVAL_RECOMMENDED,
                SailingCourierAdvisor.classifyNoticeBoardEntry("Collect spices from The Pandemonium", sarimPandemonium)
        );
        assertEquals(
                SailingCourierAdvisor.BoardEntryPriority.DELIVERY_RECOMMENDED,
                SailingCourierAdvisor.classifyNoticeBoardEntry("Deliver platebodies to The Pandemonium", sarimPandemonium)
        );
        assertEquals(
                SailingCourierAdvisor.BoardEntryPriority.OTHER,
                SailingCourierAdvisor.classifyNoticeBoardEntry("Deliver fish to Port Tyras", sarimPandemonium)
        );
    }

    @Test
    public void testMenuSwapperPriorityAndLowPriorityUpgrade()
    {
        MenuEntry walk = mockEntry("Walk here", "", MenuAction.WALK);
        MenuEntry talk = mockEntry("Talk-to", "Junior Jim", MenuAction.NPC_FIRST_OPTION);
        MenuEntry customise = mockEntry("Customise", "Junior Jim", MenuAction.CC_OP_LOW_PRIORITY);
        MenuEntry trim = mockEntry("Trim", "Oak sails", MenuAction.GAME_OBJECT_FIRST_OPTION);

        Menu menu = mock(Menu.class);
        MenuEntry[] entries = new MenuEntry[]{customise, talk, walk};
        when(menu.getMenuEntries()).thenReturn(entries);

        boolean swapped = SailingMenuSwapper.swapIfApplicable(
                menu,
                SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS,
                false,
                false
        );
        assertTrue(swapped);
        assertEquals(customise, entries[2]);
        verify(customise).setType(MenuAction.CC_OP);
        verify(menu).setMenuEntries(entries);

        // Trim takes precedence over everything when needsSailTrim is true
        MenuEntry[] trimEntries = new MenuEntry[]{trim, customise, walk};
        assertEquals(0, SailingMenuSwapper.findSwapIndex(
                trimEntries,
                SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS,
                true,
                true
        ));

        // Soraya Recover swap in Phase 5
        MenuEntry recover = mockEntry("Recover", "Shipwright Soraya", MenuAction.NPC_THIRD_OPTION);
        assertEquals(0, SailingMenuSwapper.findSwapIndex(
                new MenuEntry[]{recover, walk},
                SailingRouteStep.JUBBLY_JIVE_SWORDFISH,
                false,
                false
        ));
    }

    @Test
    public void testChartingSpotEligibility()
    {
        SailingChartingCatalog.ChartingSpot crateSpot = new SailingChartingCatalog.ChartingSpot(
                "Crate", "Test crate", SailingChartingCatalog.ChartingKind.CRATE,
                new WorldPoint(3000, 3000, 0), 12, 1, false, 2);

        assertFalse(SailingChartingCatalog.isSpotEligible(crateSpot, 11, true, true));
        assertFalse(SailingChartingCatalog.isSpotEligible(crateSpot, 12, false, true));
        assertTrue(SailingChartingCatalog.isSpotEligible(crateSpot, 12, true, false));
    }

    private static MenuEntry mockEntry(String option, String target, MenuAction type)
    {
        MenuEntry e = mock(MenuEntry.class);
        when(e.getOption()).thenReturn(option);
        when(e.getTarget()).thenReturn(target);
        when(e.getType()).thenReturn(type);
        return e;
    }
}
