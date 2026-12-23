package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker.ObjectCenter;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker.PillarCandidate;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker.TargetDecision;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker.TargetKind;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.ToadFlagColor;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.TrialLocation;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.TrialRank;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingSceneOverlay;
import org.junit.Test;

import java.awt.Color;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SailingJubblyJiveAutoClickerTest
{
    @Test
    public void testRankColorEligibility()
    {
        // Green is always skipped across every rank
        for (TrialRank rank : TrialRank.values())
        {
            assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.GREEN, rank));
        }
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.GREEN, null));
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(null, TrialRank.MARLIN));

        // Swordfish allows only Orange, Teal, Pink (Purple), White
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.YELLOW, TrialRank.SWORDFISH));
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.RED, TrialRank.SWORDFISH));
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.BLUE, TrialRank.SWORDFISH));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.ORANGE, TrialRank.SWORDFISH));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.TEAL, TrialRank.SWORDFISH));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.PINK, TrialRank.SWORDFISH));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRank(ToadFlagColor.WHITE, TrialRank.SWORDFISH));

        // Shark, Marlin, Unranked, and unknown allow all 7 non-Green colors
        List<TrialRank> fullRanks = Arrays.asList(TrialRank.SHARK, TrialRank.MARLIN, TrialRank.UNRANKED, null);
        for (TrialRank rank : fullRanks)
        {
            for (ToadFlagColor color : ToadFlagColor.values())
            {
                assertEquals(color != ToadFlagColor.GREEN, SailingJubblyJiveAutoClicker.isColorEligibleForRank(color, rank));
            }
        }

        // Route-stage filter skips YELLOW only on MARLIN Lap 1 Green
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.YELLOW, TrialRank.MARLIN, true));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.ORANGE, TrialRank.MARLIN, true));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.TEAL, TrialRank.MARLIN, true));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.PINK, TrialRank.MARLIN, true));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.WHITE, TrialRank.MARLIN, true));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.YELLOW, TrialRank.MARLIN, false));
        assertTrue(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.YELLOW, TrialRank.SHARK, true));
        assertFalse(SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(ToadFlagColor.YELLOW, TrialRank.SWORDFISH, false));

        // 10-arg selectTarget honors inMarlinLap1Green
        SailingJubblyJiveAutoClicker clicker = new SailingJubblyJiveAutoClicker();
        GameObject yellowObj = mock(GameObject.class);
        List<PillarCandidate> yellowOnly = Collections.singletonList(
                new PillarCandidate(ToadFlagColor.YELLOW, yellowObj, new ObjectCenter(2296.0, 2989.0, 0), true));
        assertNull(clicker.selectTarget(
                new WorldPoint(2296, 2978, 0), TrialRank.MARLIN, 9,
                null, null, false, yellowOnly, Collections.emptyList(), 10, true));
        TargetDecision lap2Yellow = clicker.selectTarget(
                new WorldPoint(2296, 2999, 0), TrialRank.MARLIN, 5,
                null, null, false, yellowOnly, Collections.emptyList(), 10, false);
        assertNotNull(lap2Yellow);
        assertEquals(ToadFlagColor.YELLOW, lap2Yellow.getColor());
    }

    @Test
    public void testImpostorClickabilityAndNullMultilocProtection()
    {
        // Toad supply active vs noop
        ObjectComposition supplyActive = mockComp(ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_CHILD, "Collect-from");
        ObjectComposition supplyNoop = mockComp(ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_CHILD_NOOP, "Collect-from");
        assertTrue(SailingJubblyJiveAutoClicker.isToadSupplyClickable(supplyActive));
        assertFalse(SailingJubblyJiveAutoClicker.isToadSupplyClickable(supplyNoop));
        assertFalse(SailingJubblyJiveAutoClicker.isToadSupplyClickable(null));

        // Pillar clickbox active vs noop vs visual already has toad
        ObjectComposition yellowActive = mockComp(ToadFlagColor.YELLOW.getActiveClickboxImpostorId(), "Launch-toad-at");
        ObjectComposition yellowNoop = mockComp(ToadFlagColor.YELLOW.getNoopClickboxImpostorId(), "Launch-toad-at");
        ObjectComposition visualNoToad = mockComp(ToadFlagColor.YELLOW.getPillarNoToadImpostorId());
        ObjectComposition visualHasToad = mockComp(ToadFlagColor.YELLOW.getPillarToadImpostorId());

        assertTrue(SailingJubblyJiveAutoClicker.isPillarClickboxClickable(ToadFlagColor.YELLOW, yellowActive, visualNoToad));
        assertTrue(SailingJubblyJiveAutoClicker.isPillarClickboxClickable(ToadFlagColor.YELLOW, yellowActive, null));
        assertFalse(SailingJubblyJiveAutoClicker.isPillarClickboxClickable(ToadFlagColor.YELLOW, yellowNoop, visualNoToad));
        assertFalse(SailingJubblyJiveAutoClicker.isPillarClickboxClickable(ToadFlagColor.YELLOW, yellowActive, visualHasToad));

        // Null multiloc impostor must NOT fall back to parent definition
        Client client = mock(Client.class);
        GameObject multilocObj = mock(GameObject.class);
        when(multilocObj.getId()).thenReturn(ToadFlagColor.YELLOW.getClickboxParentId());
        ObjectComposition parent = mock(ObjectComposition.class);
        when(parent.getImpostorIds()).thenReturn(new int[]{
                ToadFlagColor.YELLOW.getNoopClickboxImpostorId(),
                ToadFlagColor.YELLOW.getActiveClickboxImpostorId()
        });
        when(parent.getImpostor()).thenReturn(null);
        when(parent.getActions()).thenReturn(new String[]{"Launch-toad-at"});
        when(client.getObjectDefinition(ToadFlagColor.YELLOW.getClickboxParentId())).thenReturn(parent);
        assertNull(SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, multilocObj));
    }

    @Test
    public void testBirdOccupationCheck()
    {
        ObjectCenter blueCenter = new ObjectCenter(2350.0, 3000.0, 0);
        // Exactly 3 tiles Chebyshev -> blocked
        assertTrue(SailingJubblyJiveAutoClicker.isBirdNearCenter(
                blueCenter, Collections.singletonList(new WorldPoint(2353, 3003, 0)), 3));
        // 4 tiles Chebyshev -> allowed
        assertFalse(SailingJubblyJiveAutoClicker.isBirdNearCenter(
                blueCenter, Collections.singletonList(new WorldPoint(2354, 3000, 0)), 3));
        // Wrong plane -> allowed
        assertFalse(SailingJubblyJiveAutoClicker.isBirdNearCenter(
                blueCenter, Collections.singletonList(new WorldPoint(2350, 3000, 1)), 3));
    }

    @Test
    public void testRangeChecksIncludingMarlinWikiClearances()
    {
        ObjectCenter orangeCenter = new ObjectCenter(2376.0, 2955.0, 0);
        // Marlin Red #3 pass (~12.9 tiles) and Cyan #3 pass (~13.7 tiles) must both be in range
        assertTrue(SailingJubblyJiveAutoClicker.distanceToCenter(new WorldPoint(2366, 2947, 0), orangeCenter)
                <= SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES);
        assertTrue(SailingJubblyJiveAutoClicker.distanceToCenter(new WorldPoint(2387, 2963, 0), orangeCenter)
                <= SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES);
        // 15 tiles away -> rejected
        assertTrue(SailingJubblyJiveAutoClicker.distanceToCenter(new WorldPoint(2376, 2970, 0), orangeCenter)
                > SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES);

        // Toad Supply boat 11.0-tile range
        SailingJubblyJiveAutoClicker clicker = new SailingJubblyJiveAutoClicker();
        GameObject supply = mock(GameObject.class);
        ObjectCenter supplyCenter = new ObjectCenter(2245.0, 3009.0, 0);

        assertNull(clicker.selectTarget(
                new WorldPoint(2257, 3009, 0), TrialRank.MARLIN, 0,
                supply, supplyCenter, true, Collections.emptyList(), Collections.emptyList(), 10));

        TargetDecision inRange = clicker.selectTarget(
                new WorldPoint(2256, 3009, 0), TrialRank.MARLIN, 0,
                supply, supplyCenter, true, Collections.emptyList(), Collections.emptyList(), 10);
        assertNotNull(inRange);
        assertEquals(TargetKind.COLLECT_TOADS, inRange.getKind());
        assertEquals("collect", inRange.getActionSubstring());
    }

    @Test
    public void testDebounceConfirmationCooldownsAndGenerationReset()
    {
        SailingJubblyJiveAutoClicker clicker = new SailingJubblyJiveAutoClicker();
        GameObject supply = mock(GameObject.class);
        GameObject yellow = mock(GameObject.class);
        ObjectCenter supplyCenter = new ObjectCenter(2245.0, 3009.0, 0);
        ObjectCenter yellowCenter = new ObjectCenter(2295.0, 2989.0, 0);
        List<PillarCandidate> pillars = Collections.singletonList(
                new PillarCandidate(ToadFlagColor.YELLOW, yellow, yellowCenter, true));

        // 1. Supply pickup priority over pillar and 2-tick retry debounce
        clicker.syncTrialGeneration(1);
        clicker.observeState(0, 10);
        TargetDecision collect = clicker.selectTarget(
                new WorldPoint(2248, 3009, 0), TrialRank.MARLIN, 0,
                supply, supplyCenter, true, pillars, Collections.emptyList(), 10);
        assertNotNull(collect);
        assertEquals(TargetKind.COLLECT_TOADS, collect.getKind());
        clicker.markDispatched(collect, 10);

        // Tick 11 blocked by 2-tick retry debounce
        assertNull(clicker.selectTarget(
                new WorldPoint(2248, 3009, 0), TrialRank.MARLIN, 0,
                supply, supplyCenter, true, pillars, Collections.emptyList(), 11));
        // Tick 12 retries if still unconfirmed
        assertNotNull(clicker.selectTarget(
                new WorldPoint(2248, 3009, 0), TrialRank.MARLIN, 0,
                supply, supplyCenter, true, pillars, Collections.emptyList(), 12));

        // Chat confirmation sets 10-tick cooldown (until tick 22)
        clicker.onToadsCollectedChat(12);
        assertTrue(clicker.isToadSupplyOnConfirmedCooldown(21));
        assertFalse(clicker.isToadSupplyOnConfirmedCooldown(22));

        // Dropping back to 0 toads clears supply cooldown immediately
        clicker.observeState(0, 15);
        assertFalse(clicker.isToadSupplyOnConfirmedCooldown(15));

        // Toad count increase (0 -> 9) also sets 10-tick supply cooldown
        clicker.observeState(9, 16);
        assertTrue(clicker.isToadSupplyOnConfirmedCooldown(25));
        assertFalse(clicker.isToadSupplyOnConfirmedCooldown(26));

        // 2. Pillar throw dispatch + confirmation cooldown on toad drop
        TargetDecision throwYellow = clicker.selectTarget(
                new WorldPoint(2295, 2995, 0), TrialRank.MARLIN, 9,
                null, null, false, pillars, Collections.emptyList(), 20);
        assertNotNull(throwYellow);
        assertEquals(TargetKind.THROW_TOAD, throwYellow.getKind());
        assertEquals(ToadFlagColor.YELLOW, throwYellow.getColor());
        clicker.markDispatched(throwYellow, 20);

        // Toad count drops 9 -> 8 at tick 21 -> 6-tick confirmed cooldown on YELLOW (until 27)
        clicker.observeState(8, 21);
        assertTrue(clicker.isPillarOnConfirmedCooldown(ToadFlagColor.YELLOW, 26));
        assertFalse(clicker.isPillarOnConfirmedCooldown(ToadFlagColor.YELLOW, 27));
        assertNull(clicker.selectTarget(
                new WorldPoint(2295, 2995, 0), TrialRank.MARLIN, 8,
                null, null, false, pillars, Collections.emptyList(), 26));

        // New trial generation resets all cooldowns
        clicker.syncTrialGeneration(2);
        assertFalse(clicker.isPillarOnConfirmedCooldown(ToadFlagColor.YELLOW, 22));
        assertNotNull(clicker.selectTarget(
                new WorldPoint(2295, 2995, 0), TrialRank.MARLIN, 8,
                null, null, false, pillars, Collections.emptyList(), 22));
    }

    @Test
    public void testTrialGating()
    {
        SailingSnapshot notBoarded = SailingSnapshot.builder().boardedBoat(false).inTrial(true).build();
        SailingSnapshot boardedInTrial = SailingSnapshot.builder().boardedBoat(true).inTrial(true).build();
        SailingSnapshot boardedNotInTrial = SailingSnapshot.builder().boardedBoat(true).inTrial(false).build();

        SailingTrialTracker.TrialState jubblyHud = new SailingTrialTracker.TrialState(
                TrialLocation.JUBBLY_JIVE, TrialRank.MARLIN, 12, 321, 0, 3, 0, 56, false, true, 9);
        SailingTrialTracker.TrialState temporHud = new SailingTrialTracker.TrialState(
                TrialLocation.TEMPOR_TANTRUM, TrialRank.MARLIN, 12, 321, 0, 3, 0, 56, false, false, 0);

        assertFalse(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(notBoarded, jubblyHud, 2));
        assertFalse(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedInTrial, temporHud, 2));
        assertFalse(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedNotInTrial, null, 2));
        assertFalse(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedNotInTrial, jubblyHud, 2));
        assertFalse(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedInTrial, null, 1));
        assertTrue(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedInTrial, null, 2));
        assertTrue(SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(boardedInTrial, jubblyHud, 0));
    }

    @Test
    public void testResolveObjectCenterMultiTileAndInstancedSafety()
    {
        Client client = mock(Client.class);
        WorldView normalWv = mock(WorldView.class);
        when(normalWv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(normalWv.getPlane()).thenReturn(0);
        when(normalWv.getBaseX()).thenReturn(2200);
        when(normalWv.getBaseY()).thenReturn(2900);
        when(normalWv.isInstance()).thenReturn(false);

        GameObject multiTile = mock(GameObject.class);
        when(multiTile.getWorldView()).thenReturn(normalWv);
        when(multiTile.getSceneMinLocation()).thenReturn(new Point(94, 88));
        when(multiTile.getSceneMaxLocation()).thenReturn(new Point(96, 90));
        ObjectCenter center = SailingJubblyJiveAutoClicker.resolveObjectCenter(client, multiTile);
        assertNotNull(center);
        assertEquals(2295.0, center.getX(), 1e-6);
        assertEquals(2989.0, center.getY(), 1e-6);
        assertEquals(0, center.getPlane());

        // Instanced WorldView with null fromLocalInstance must NOT fall back to raw instance coords
        WorldView instWv = mock(WorldView.class);
        when(instWv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(instWv.getPlane()).thenReturn(0);
        when(instWv.isInstance()).thenReturn(true);
        GameObject instObj = mock(GameObject.class);
        when(instObj.getWorldView()).thenReturn(instWv);
        when(instObj.getSceneMinLocation()).thenReturn(new Point(10, 10));
        when(instObj.getSceneMaxLocation()).thenReturn(new Point(10, 10));
        when(instObj.getWorldLocation()).thenThrow(new RuntimeException("unloaded"));
        assertNull(SailingJubblyJiveAutoClicker.resolveObjectCenter(client, instObj));
    }

    @Test
    public void testManualThrowRangeRingThresholdsAndColors()
    {
        assertTrue(SailingSceneOverlay.isInManualThrowRange(14.0, true));
        assertTrue(SailingSceneOverlay.isInManualThrowRange(13.5, true));
        assertFalse(SailingSceneOverlay.isInManualThrowRange(14.01, true));
        assertFalse(SailingSceneOverlay.isInManualThrowRange(5.0, false));
        assertFalse(SailingSceneOverlay.isInManualThrowRange(Double.POSITIVE_INFINITY, true));
        assertFalse(SailingSceneOverlay.isInManualThrowRange(Double.NaN, true));
        assertFalse(SailingSceneOverlay.isInManualThrowRange(-1.0, true));

        assertTrue(SailingSceneOverlay.shouldShowManualThrowRing(28.0, true));
        assertTrue(SailingSceneOverlay.shouldShowManualThrowRing(14.0, true));
        assertFalse(SailingSceneOverlay.shouldShowManualThrowRing(28.01, true));
        assertFalse(SailingSceneOverlay.shouldShowManualThrowRing(10.0, false));
        assertFalse(SailingSceneOverlay.shouldShowManualThrowRing(Double.POSITIVE_INFINITY, true));

        Color inRangeHighlight = SailingSceneOverlay.resolveManualThrowHighlightColor(true);
        Color outOfRangeHighlight = SailingSceneOverlay.resolveManualThrowHighlightColor(false);
        assertTrue(inRangeHighlight.getGreen() > inRangeHighlight.getRed()
                && inRangeHighlight.getGreen() > inRangeHighlight.getBlue());
        assertTrue(outOfRangeHighlight.getRed() > 200
                && outOfRangeHighlight.getGreen() > 200
                && outOfRangeHighlight.getBlue() < 100);

        Color inRangeRing = SailingSceneOverlay.resolveManualThrowRingColor(true);
        Color outOfRangeRing = SailingSceneOverlay.resolveManualThrowRingColor(false);
        assertTrue(inRangeRing.getGreen() > inRangeRing.getRed()
                && inRangeRing.getGreen() > inRangeRing.getBlue());
        assertTrue(outOfRangeRing.getRed() > 200
                && outOfRangeRing.getGreen() > 200
                && outOfRangeRing.getBlue() < 100);
        assertTrue(inRangeRing.getAlpha() > outOfRangeRing.getAlpha());
    }

    private static ObjectComposition mockComp(int id, String... actions)
    {
        ObjectComposition comp = mock(ObjectComposition.class);
        when(comp.getId()).thenReturn(id);
        when(comp.getActions()).thenReturn(actions);
        return comp;
    }
}
