package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.api.boat.data.PortTaskData;
import org.junit.Test;

import java.util.EnumSet;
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
        assertEquals(5, jubblyMarlin.getWindMoteHotspots().size());
        assertEquals(5, jubblyMarlin.getWindMoteInterpolatedIndices().size());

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

        // Outside the tightened 8-tile radius -> does NOT match
        idxField.setInt(tracker, firstInterpIdx);
        assertFalse(tracker.isNearWindMoteHotspot(new WorldPoint(firstHotspot.getX() + 10, firstHotspot.getY(), 0)));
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
