package net.runelite.client.plugins.microbot.truetilelock;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;

import java.awt.Color;
import java.awt.Polygon;
import java.awt.geom.Line2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class TrueTileLockPluginTest
{
    @Test
    public void testPluginDescriptorAndConfigDefaults()
    {
        PluginDescriptor desc = TrueTileLockPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(desc);
        assertEquals("True Tile & Destination Lock", desc.name());
        assertTrue(Arrays.asList(desc.tags()).contains("user"));
        assertFalse(desc.enabledByDefault());
        assertFalse(desc.alwaysOn());

        TrueTileLockConfig defaults = new TrueTileLockConfig() {};
        assertTrue(defaults.highlightTrueTile());
        assertEquals(new Color(0, 225, 255, 255), defaults.trueTileColor());
        assertEquals(new Color(0, 225, 255, 45), defaults.trueTileFillColor());
        assertEquals(2.0, defaults.trueTileBorderWidth(), 0.0001);

        assertTrue(defaults.highlightDestinationTile());
        assertEquals(DestinationLockStyle.CORNER_BRACKETS, defaults.destinationLockStyle());
        assertEquals(new Color(255, 196, 0, 255), defaults.destinationColor());
        assertEquals(new Color(255, 196, 0, 50), defaults.destinationFillColor());
        assertEquals(2.0, defaults.destinationBorderWidth(), 0.0001);
        assertEquals(Keybind.NOT_SET, defaults.clearLockHotkey());
        assertTrue(defaults.shiftClickClearOption());
        assertEquals(0, defaults.autoClearIdleTicks());

        assertTrue(defaults.drawConnectingLine());
        assertEquals(ConnectingLineStyle.DASHED, defaults.lineStyle());
        assertEquals(new Color(255, 220, 90, 190), defaults.lineColor());
        assertEquals(2.0, defaults.lineWidth(), 0.0001);

        assertTrue(defaults.highlightHoveredTile());
        assertEquals(new Color(255, 255, 255, 160), defaults.hoveredTileColor());
        assertEquals(new Color(255, 255, 255, 30), defaults.hoveredTileFillColor());
        assertEquals(1.5, defaults.hoveredTileBorderWidth(), 0.0001);
    }

    @Test
    public void testLifecycleDefersClientWorkOffEdt() throws Exception
    {
        TrueTileLockPlugin plugin = new TrueTileLockPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        KeyManager keyManager = mock(KeyManager.class);
        TrueTileLockConfig config = new TrueTileLockConfig() {};
        TrueTileLockOverlay overlay = mock(TrueTileLockOverlay.class);

        List<Runnable> deferred = new ArrayList<>();
        doAnswer(inv -> {
            deferred.add(inv.getArgument(0));
            return null;
        }).when(clientThread).invokeLater(any(Runnable.class));

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "overlayManager", overlayManager);
        injectField(plugin, "keyManager", keyManager);
        injectField(plugin, "config", config);
        injectField(plugin, "overlay", overlay);

        plugin.startUp();
        verify(overlayManager, times(1)).add(overlay);
        verify(keyManager, times(1)).registerKeyListener(any());
        verifyNoInteractions(client);
        assertEquals(1, deferred.size());

        plugin.getTracker().onClientStateUpdate(
                new WorldPoint(3222, 3218, 0),
                WorldView.TOPLEVEL,
                false,
                new WorldPoint(3225, 3218, 0),
                WorldView.TOPLEVEL);
        assertTrue(plugin.getTracker().getSnapshot().isLocked());

        deferred.clear();
        plugin.shutDown();
        verify(keyManager, times(1)).unregisterKeyListener(any());
        verify(overlayManager, times(1)).remove(overlay);
        verifyNoInteractions(client);
        assertFalse(plugin.getTracker().getSnapshot().isLocked());
        assertEquals(0, deferred.size());
    }

    @Test
    public void testStickyLockHoldsThroughNullFlickerAndClearsOnArrival()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint start = new WorldPoint(3222, 3218, 0);
        WorldPoint mid = new WorldPoint(3224, 3218, 0);
        WorldPoint dest = new WorldPoint(3226, 3218, 0);

        tracker.onClientStateUpdate(start, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        DestinationLockTracker.LockSnapshot snap = tracker.getSnapshot();
        assertTrue(snap.isLocked());
        assertEquals(dest, snap.getLockedDestination());
        assertTrue(snap.isLiveDestinationActive());

        // Live destination flickers to null mid-travel; sticky lock must remain
        tracker.onClientStateUpdate(mid, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        snap = tracker.getSnapshot();
        assertTrue(snap.isLocked());
        assertEquals(dest, snap.getLockedDestination());
        assertFalse(snap.isLiveDestinationActive());

        // Player arrives on the locked tile -> lock clears immediately
        tracker.onClientStateUpdate(dest, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());
        assertNull(tracker.getSnapshot().getLockedDestination());
    }

    @Test
    public void testNewDestinationReplacesExistingLock()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint player = new WorldPoint(3222, 3218, 0);
        WorldPoint destA = new WorldPoint(3228, 3218, 0);
        WorldPoint destB = new WorldPoint(3222, 3224, 0);

        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destA, WorldView.TOPLEVEL);
        assertEquals(destA, tracker.getSnapshot().getLockedDestination());

        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destB, WorldView.TOPLEVEL);
        assertEquals(destB, tracker.getSnapshot().getLockedDestination());
        assertTrue(tracker.getSnapshot().isLiveDestinationActive());
    }

    @Test
    public void testClickingOwnTileClearsLock()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint player = new WorldPoint(3222, 3218, 0);
        WorldPoint dest = new WorldPoint(3228, 3218, 0);

        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        assertTrue(tracker.getSnapshot().isLocked());

        // Direct walk click on current true tile clears lock
        tracker.onWalkClickOnTile(player, player);
        assertFalse(tracker.getSnapshot().isLocked());

        // Re-lock, then simulate liveDestination == playerTrueTile
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        assertTrue(tracker.getSnapshot().isLocked());
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, player, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());
    }

    @Test
    public void testManualClearSuppressesStaleLiveDestinationUntilChangedOrCleared()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint player = new WorldPoint(3222, 3218, 0);
        WorldPoint destA = new WorldPoint(3228, 3218, 0);
        WorldPoint destB = new WorldPoint(3230, 3218, 0);

        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destA, WorldView.TOPLEVEL);
        assertTrue(tracker.getSnapshot().isLocked());

        tracker.clearManually();
        assertFalse(tracker.getSnapshot().isLocked());

        // Same stale live destination must not immediately re-lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destA, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());

        // Clicking a different tile locks onto the new tile
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destB, WorldView.TOPLEVEL);
        assertTrue(tracker.getSnapshot().isLocked());
        assertEquals(destB, tracker.getSnapshot().getLockedDestination());

        // Clear manually, then live destination goes null -> suppression resets, so destB can lock again later
        tracker.clearManually();
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, destB, WorldView.TOPLEVEL);
        assertTrue(tracker.getSnapshot().isLocked());
        assertEquals(destB, tracker.getSnapshot().getLockedDestination());
    }

    @Test
    public void testContextInvalidationsAndLoadingPreservation()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint player = new WorldPoint(3222, 3218, 0);
        WorldPoint dest = new WorldPoint(3228, 3218, 0);

        // LOADING must preserve the locked tile across chunk reloads
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onGameStateChanged(GameState.LOADING);
        assertEquals(dest, tracker.getSnapshot().getLockedDestination());

        // LOGIN_SCREEN resets all
        tracker.onGameStateChanged(GameState.LOGIN_SCREEN);
        assertFalse(tracker.getSnapshot().isLocked());

        // HOPPING resets all
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onGameStateChanged(GameState.HOPPING);
        assertFalse(tracker.getSnapshot().isLocked());

        // Plane change invalidates lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(new WorldPoint(3222, 3218, 1), WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());

        // Teleport jump (> 12 tiles) invalidates lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(new WorldPoint(3240, 3218, 0), WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());

        // Instance toggle invalidates lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, true, null, WorldView.TOPLEVEL);
        assertFalse(tracker.getSnapshot().isLocked());

        // WorldView change invalidates lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(player, 1, false, null, 1);
        assertFalse(tracker.getSnapshot().isLocked());

        // Out-of-scene on GameTick invalidates lock
        tracker.onClientStateUpdate(player, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        tracker.onGameTick(player, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> false, 0);
        assertFalse(tracker.getSnapshot().isLocked());
    }

    @Test
    public void testAutoClearIdleTicksAndSameTickInSceneCheck()
    {
        DestinationLockTracker tracker = new DestinationLockTracker();
        WorldPoint start = new WorldPoint(3222, 3218, 0);
        WorldPoint next = new WorldPoint(3223, 3218, 0);
        WorldPoint dest = new WorldPoint(3228, 3218, 0);

        // autoClearIdleTicks == 0 keeps lock indefinitely while stationary with no live destination
        tracker.onClientStateUpdate(start, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL);
        for (int i = 0; i < 10; i++)
        {
            tracker.onGameTick(start, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 0);
        }
        assertTrue(tracker.getSnapshot().isLocked());

        // autoClearIdleTicks == 3 clears on the 3rd stationary tick with liveDestination == null
        tracker.onGameTick(start, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 3);
        assertTrue(tracker.getSnapshot().isLocked());
        tracker.onGameTick(start, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 3);
        assertTrue(tracker.getSnapshot().isLocked());
        tracker.onGameTick(start, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 3);
        assertFalse(tracker.getSnapshot().isLocked());

        // Moving resets the stationary counter (even after 50Hz client updates)
        tracker.onGameTick(start, WorldView.TOPLEVEL, false, dest, WorldView.TOPLEVEL, (wvId, wp) -> true, 2);
        tracker.onGameTick(start, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 2);
        assertTrue(tracker.getSnapshot().isLocked());
        // Simulate 50Hz ClientTick updates arriving at `next` before GameTick
        tracker.onClientStateUpdate(next, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        tracker.onClientStateUpdate(next, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL);
        tracker.onGameTick(next, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 2);
        assertTrue(tracker.getSnapshot().isLocked());
        tracker.onGameTick(next, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 2);
        assertTrue(tracker.getSnapshot().isLocked());
        tracker.onGameTick(next, WorldView.TOPLEVEL, false, null, WorldView.TOPLEVEL, (wvId, wp) -> true, 2);
        assertFalse(tracker.getSnapshot().isLocked());

        // inSceneChecker evaluates against a newly locked tile acquired on the same GameTick
        WorldPoint checked[] = new WorldPoint[1];
        tracker.onGameTick(
                next,
                WorldView.TOPLEVEL,
                false,
                dest,
                WorldView.TOPLEVEL,
                (wvId, wp) -> {
                    checked[0] = wp;
                    return false;
                },
                0);
        assertEquals(dest, checked[0]);
        assertFalse(tracker.getSnapshot().isLocked());
    }

    @Test
    public void testOverlayGeometryHelpers()
    {
        Polygon quad = new Polygon(new int[]{0, 100, 100, 0}, new int[]{0, 0, 100, 100}, 4);

        Polygon inset = TrueTileLockOverlay.buildInsetPolygon(quad, 0.2);
        assertNotNull(inset);
        assertEquals(4, inset.npoints);
        assertEquals(10, inset.xpoints[0]);
        assertEquals(10, inset.ypoints[0]);
        assertEquals(90, inset.xpoints[2]);
        assertEquals(90, inset.ypoints[2]);
        assertNull(TrueTileLockOverlay.buildInsetPolygon(null, 0.2));
        assertNull(TrueTileLockOverlay.buildInsetPolygon(new Polygon(new int[]{0, 1}, new int[]{0, 1}, 2), 0.2));

        List<Line2D.Double> segments = TrueTileLockOverlay.computeCornerBracketSegments(quad, 0.25);
        assertEquals(8, segments.size());
        // First vertex (0,0): arms toward prev (0,100) and next (100,0)
        assertEquals(0.0, segments.get(0).x1, 0.0001);
        assertEquals(0.0, segments.get(0).y1, 0.0001);
        assertEquals(0.0, segments.get(0).x2, 0.0001);
        assertEquals(25.0, segments.get(0).y2, 0.0001);
        assertEquals(0.0, segments.get(1).x1, 0.0001);
        assertEquals(0.0, segments.get(1).y1, 0.0001);
        assertEquals(25.0, segments.get(1).x2, 0.0001);
        assertEquals(0.0, segments.get(1).y2, 0.0001);
        assertTrue(TrueTileLockOverlay.computeCornerBracketSegments(null, 0.25).isEmpty());
        assertTrue(TrueTileLockOverlay.computeCornerBracketSegments(new Polygon(new int[]{0, 1}, new int[]{0, 1}, 2), 0.25).isEmpty());

        assertEquals(2.0f, TrueTileLockOverlay.clampStrokeWidth(Double.NaN), 0.0001f);
        assertEquals(0.5f, TrueTileLockOverlay.clampStrokeWidth(0.1), 0.0001f);
        assertEquals(8.0f, TrueTileLockOverlay.clampStrokeWidth(15.0), 0.0001f);
        assertEquals(3.25f, TrueTileLockOverlay.clampStrokeWidth(3.25), 0.0001f);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMenuEntryAddedClearOptionAndClick() throws Exception
    {
        TrueTileLockPlugin plugin = new TrueTileLockPlugin();
        Client client = mock(Client.class);
        MenuEntry addedEntry = mock(MenuEntry.class);
        MenuEntry createdEntry = mock(MenuEntry.class);
        MenuEntryAdded event = mock(MenuEntryAdded.class);

        when(event.getMenuEntry()).thenReturn(addedEntry);
        when(addedEntry.getType()).thenReturn(MenuAction.WALK);
        when(client.createMenuEntry(-1)).thenReturn(createdEntry);
        when(createdEntry.setOption(anyString())).thenReturn(createdEntry);
        when(createdEntry.setTarget(anyString())).thenReturn(createdEntry);
        when(createdEntry.setType(any(MenuAction.class))).thenReturn(createdEntry);

        Consumer<MenuEntry>[] capturedClick = new Consumer[1];
        when(createdEntry.onClick(any(Consumer.class))).thenAnswer(inv -> {
            capturedClick[0] = inv.getArgument(0);
            return createdEntry;
        });

        boolean[] shiftClearEnabled = new boolean[]{true};
        TrueTileLockConfig config = new TrueTileLockConfig()
        {
            @Override
            public boolean shiftClickClearOption()
            {
                return shiftClearEnabled[0];
            }
        };

        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        // Not locked yet -> no entry added
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        plugin.onMenuEntryAdded(event);
        verify(client, never()).createMenuEntry(anyInt());

        // Lock a tile
        plugin.getTracker().onClientStateUpdate(
                new WorldPoint(3222, 3218, 0),
                WorldView.TOPLEVEL,
                false,
                new WorldPoint(3228, 3218, 0),
                WorldView.TOPLEVEL);

        // Shift not held -> no entry added
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        plugin.onMenuEntryAdded(event);
        verify(client, never()).createMenuEntry(anyInt());

        // Config disabled -> no entry added
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        shiftClearEnabled[0] = false;
        plugin.onMenuEntryAdded(event);
        verify(client, never()).createMenuEntry(anyInt());

        // Non-walk action -> no entry added
        shiftClearEnabled[0] = true;
        when(addedEntry.getType()).thenReturn(MenuAction.EXAMINE_OBJECT);
        plugin.onMenuEntryAdded(event);
        verify(client, never()).createMenuEntry(anyInt());

        // Locked + Shift held + WALK + enabled -> adds Clear entry and clicking clears lock
        when(addedEntry.getType()).thenReturn(MenuAction.WALK);
        plugin.onMenuEntryAdded(event);
        verify(client, times(1)).createMenuEntry(-1);
        verify(createdEntry).setOption("Clear");
        verify(createdEntry).setType(MenuAction.RUNELITE);
        assertNotNull(capturedClick[0]);
        capturedClick[0].accept(createdEntry);
        assertFalse(plugin.getTracker().getSnapshot().isLocked());

        // Re-lock and verify SET_HEADING also adds the entry
        plugin.getTracker().onClientStateUpdate(
                new WorldPoint(3222, 3218, 0),
                WorldView.TOPLEVEL,
                false,
                new WorldPoint(3229, 3218, 0),
                WorldView.TOPLEVEL);
        when(addedEntry.getType()).thenReturn(MenuAction.SET_HEADING);
        plugin.onMenuEntryAdded(event);
        verify(client, times(2)).createMenuEntry(-1);
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
