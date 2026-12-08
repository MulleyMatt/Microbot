package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.MenuAction;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingFlashOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingHudOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingSceneOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingWidgetOverlay;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SailingHelperPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTagAndSafeDefaults()
    {
        PluginDescriptor descriptor = SailingHelperPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());

        SailingHelperConfig defaults = new SailingHelperConfig() {};
        assertTrue(defaults.autoTrimSails());
        assertTrue(defaults.autoReleaseWindMote());
        assertTrue(defaults.autoStopNavigatingInDock());
        assertTrue(defaults.enableMenuSwaps());
        assertEquals(SailingHelperConfig.SupplyFilterScope.CURRENT_MILESTONE, defaults.supplyFilterScope());
    }

    @Test
    public void testStartUpAndShutDownDeferClientCallsOntoClientThread() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        SailingBankInterface bankInterface = mock(SailingBankInterface.class);
        SailingGrandExchangeInterface geInterface = mock(SailingGrandExchangeInterface.class);
        SailingHudOverlay hudOverlay = mock(SailingHudOverlay.class);
        SailingSceneOverlay sceneOverlay = mock(SailingSceneOverlay.class);
        SailingWidgetOverlay widgetOverlay = mock(SailingWidgetOverlay.class);
        SailingFlashOverlay flashOverlay = mock(SailingFlashOverlay.class);

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "overlayManager", overlayManager);
        injectField(plugin, "bankInterface", bankInterface);
        injectField(plugin, "geInterface", geInterface);
        injectField(plugin, "hudOverlay", hudOverlay);
        injectField(plugin, "sceneOverlay", sceneOverlay);
        injectField(plugin, "widgetOverlay", widgetOverlay);
        injectField(plugin, "flashOverlay", flashOverlay);
        injectField(plugin, "config", new SailingHelperConfig() {});
        injectField(plugin, "itemManager", mock(ItemManager.class));

        plugin.startUp();
        verify(overlayManager).add(hudOverlay);
        verify(overlayManager).add(sceneOverlay);
        verify(overlayManager).add(widgetOverlay);
        verify(overlayManager).add(flashOverlay);
        verify(clientThread).invokeLater(any(Runnable.class));
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        plugin.shutDown();
        verify(overlayManager).remove(hudOverlay);
        verify(overlayManager).remove(sceneOverlay);
        verify(overlayManager).remove(widgetOverlay);
        verify(overlayManager).remove(flashOverlay);
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();
        verify(client, never()).clearHintArrow();
    }

    @Test
    public void testAutoTrimSailsChatTriggerAndCcOpInvoke() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        Widget rows = mock(Widget.class);
        Widget trimBtn = mock(Widget.class);
        when(rows.isHidden()).thenReturn(false);
        when(trimBtn.isHidden()).thenReturn(false);
        when(trimBtn.getIndex()).thenReturn(0);
        when(trimBtn.getId()).thenReturn(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        when(trimBtn.getBounds()).thenReturn(new Rectangle(100, 100, 24, 24));
        when(trimBtn.getActions()).thenReturn(new String[]{"Trim", "Examine"});
        when(rows.getDynamicChildren()).thenReturn(new Widget[]{trimBtn});
        when(client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS)).thenReturn(rows);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder().boardedBoat(true).sailingLevel(35).constructionLevel(25).build());

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        ChatMessage gustMsg = new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", "You feel a gust of wind.", "", 0);
        plugin.onChatMessage(gustMsg);
        assertTrue(plugin.isNeedsSailTrim());

        // Dispatch keeps needsSailTrim active until server confirmation and debounces immediate retries
        assertTrue(plugin.tryAutoTrimSails());
        assertTrue(plugin.isNeedsSailTrim());
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals("Trim", dispatched.get(0).getOption());
        assertEquals(1, dispatched.get(0).getIdentifier());
        assertFalse(plugin.tryAutoTrimSails());

        plugin.advanceTicksForTest(2);
        assertTrue(plugin.tryAutoTrimSails());
        assertEquals(2, dispatched.size());

        ChatMessage trimConfirm = new ChatMessage(
                null, ChatMessageType.SPAM, "", "You trim the sails, catching the wind for a burst of speed!", "", 0);
        plugin.onChatMessage(trimConfirm);
        assertFalse(plugin.isNeedsSailTrim());
    }

    @Test
    public void testAutoTrimSailsDiscoversLinenSailFromBoatWorldViewWithoutSpawnEvent() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        WorldView boatWv = mockBoatWorldView(7);
        Player localPlayer = mock(Player.class);
        when(localPlayer.getWorldView()).thenReturn(boatWv);
        when(client.getLocalPlayer()).thenReturn(localPlayer);

        GameObject sailObj = mockBoatGameObject(
                ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN,
                boatWv,
                new Point(3, 5)
        );
        placeObjectInWorldViewScene(boatWv, sailObj);

        ObjectComposition sailComp = mock(ObjectComposition.class);
        when(sailComp.getName()).thenReturn("Sails");
        when(sailComp.getActions()).thenReturn(new String[]{"Trim", null, null, null, null});
        when(client.getObjectDefinition(ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN)).thenReturn(sailComp);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder().boardedBoat(true).sailingLevel(35).constructionLevel(25).build());

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        plugin.onChatMessage(new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", "You feel a gust of wind.", "", 0));
        assertTrue(plugin.tryAutoTrimSails());
        assertEquals(1, dispatched.size());

        NewMenuEntry entry = dispatched.get(0);
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, entry.getType());
        assertEquals(ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN, entry.getIdentifier());
        assertEquals(3, entry.getParam0());
        assertEquals(5, entry.getParam1());
        assertEquals(7, entry.getWorldViewId());
        assertEquals("Trim", entry.getOption());
        assertEquals("Sails", entry.getTarget());
        assertEquals(-1, entry.getItemId());
    }

    @Test
    public void testAutoTrimSailsDiscoversUnknownSailIdByActionAndSurvivesChunkLoading() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        WorldView localBoatWv = mockBoatWorldView(11);
        Player localPlayer = mock(Player.class);
        when(localPlayer.getWorldView()).thenReturn(localBoatWv);
        when(client.getLocalPlayer()).thenReturn(localPlayer);

        int unknownSailId = 99999;
        GameObject localSail = mockBoatGameObject(unknownSailId, localBoatWv, new Point(2, 4));
        placeObjectInWorldViewScene(localBoatWv, localSail);

        ObjectComposition sailComp = mock(ObjectComposition.class);
        when(sailComp.getName()).thenReturn("Sails");
        when(sailComp.getActions()).thenReturn(new String[]{"Trim", null, null, null, null});
        when(client.getObjectDefinition(unknownSailId)).thenReturn(sailComp);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder().boardedBoat(true).sailingLevel(35).constructionLevel(25).build());

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        assertEquals(localSail, plugin.resolveLocalBoatSail());

        // Foreign boat sail on a different WorldView must not overwrite local boat's sail
        WorldView foreignBoatWv = mockBoatWorldView(99);
        GameObject foreignSail = mockBoatGameObject(ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN, foreignBoatWv, new Point(1, 1));
        GameObjectSpawned foreignSpawn = new GameObjectSpawned();
        foreignSpawn.setGameObject(foreignSail);
        plugin.onGameObjectSpawned(foreignSpawn);
        assertEquals(localSail, plugin.getSailGameObject());

        plugin.onChatMessage(new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", "You feel a gust of wind.", "", 0));
        GameStateChanged loading = new GameStateChanged();
        loading.setGameState(GameState.LOADING);
        plugin.onGameStateChanged(loading);
        assertEquals(localSail, plugin.getSailGameObject());
        assertTrue(plugin.isNeedsSailTrim());

        assertTrue(plugin.tryAutoTrimSails());
        assertEquals(1, dispatched.size());
        assertEquals(11, dispatched.get(0).getWorldViewId());
        assertEquals(unknownSailId, dispatched.get(0).getIdentifier());

        WorldViewUnloaded unloaded = new WorldViewUnloaded(localBoatWv);
        plugin.onWorldViewUnloaded(unloaded);
        assertNull(plugin.getSailGameObject());
    }

    @Test
    public void testAutoReleaseWindMoteFallsBackToBoatWorldViewObject() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        WorldView boatWv = mockBoatWorldView(7);
        Player localPlayer = mock(Player.class);
        when(localPlayer.getWorldView()).thenReturn(boatWv);
        when(client.getLocalPlayer()).thenReturn(localPlayer);

        GameObject catcherObj = mockBoatGameObject(
                ObjectID1.SAILING_WIND_CATCHER_ACTIVATED,
                boatWv,
                new Point(4, 6)
        );
        placeObjectInWorldViewScene(boatWv, catcherObj);

        ObjectComposition catcherComp = mock(ObjectComposition.class);
        when(catcherComp.getName()).thenReturn("Wind catcher");
        when(catcherComp.getActions()).thenReturn(new String[]{"Release-mote", "Deactivate", null, null, null});
        when(client.getObjectDefinition(ObjectID1.SAILING_WIND_CATCHER_ACTIVATED)).thenReturn(catcherComp);

        SailingSnapshot snap = SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build();

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(snap);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        assertTrue(plugin.tryAutoReleaseWindMote(null));
        assertEquals(1, dispatched.size());
        NewMenuEntry entry = dispatched.get(0);
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, entry.getType());
        assertEquals(7, entry.getWorldViewId());
        assertEquals("Release-mote", entry.getOption());
        assertEquals(ObjectID1.SAILING_WIND_CATCHER_ACTIVATED, entry.getIdentifier());
        assertEquals(4, entry.getParam0());
        assertEquals(6, entry.getParam1());
    }

    @Test
    public void testWindMoteDecisionAndDispatchSeam() throws Exception
    {
        SailingSnapshot snap = SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build();

        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_AND_FULL, false, 10, 0));
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, false, 10, 0));
        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, 10, 0));
        // Debounce blocks rapid repeat
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_AND_FULL, true, 12, 10));

        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        Widget rows = mock(Widget.class);
        Widget moteBtn = mock(Widget.class);
        when(rows.isHidden()).thenReturn(false);
        when(moteBtn.isHidden()).thenReturn(false);
        when(moteBtn.getIndex()).thenReturn(1);
        when(moteBtn.getId()).thenReturn(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        when(moteBtn.getSpriteId()).thenReturn(SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID);
        when(moteBtn.getBounds()).thenReturn(new Rectangle(120, 100, 24, 24));
        when(moteBtn.getActions()).thenReturn(new String[]{"Release-mote"});
        when(rows.getDynamicChildren()).thenReturn(new Widget[]{moteBtn});
        when(client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS)).thenReturn(rows);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(snap);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        assertTrue(plugin.tryAutoReleaseWindMote(null));
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals("Release-mote", dispatched.get(0).getOption());
        // Debounced immediately after dispatch
        assertFalse(plugin.tryAutoReleaseWindMote(null));
    }

    @Test
    public void testAutoStopNavigatingAtDockDispatchesHelmStopAndDisarmsAfterStop() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        WorldView topWv = mock(WorldView.class);
        when(topWv.isTopLevel()).thenReturn(true);
        when(topWv.getId()).thenReturn(WorldView.TOPLEVEL);

        WorldView boatWv = mockBoatWorldView(7);
        Player localPlayer = mock(Player.class);
        when(localPlayer.getWorldView()).thenReturn(boatWv);
        when(client.getLocalPlayer()).thenReturn(localPlayer);

        GameObject helmObj = mockBoatGameObject(
                ObjectID1.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD,
                boatWv,
                new Point(3, 4)
        );
        placeObjectInWorldViewScene(boatWv, helmObj);

        ObjectComposition helmComp = mock(ObjectComposition.class);
        when(helmComp.getName()).thenReturn("Helm");
        when(helmComp.getActions()).thenReturn(new String[]{"Stop-navigating", null, null, null, null});
        when(client.getObjectDefinition(ObjectID1.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD)).thenReturn(helmComp);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .navigating(true)
                .sailingLevel(20)
                .constructionLevel(15)
                .build());

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        // Spawn Pandemonium dock buoys (60461 GameObject) + gangplank (59836 GroundObject)
        WorldPoint[] buoyCoords = {
                new WorldPoint(3068, 2974, 0),
                new WorldPoint(3076, 2974, 0),
                new WorldPoint(3076, 2998, 0),
                new WorldPoint(3084, 2974, 0),
                new WorldPoint(3084, 2998, 0)
        };
        for (WorldPoint wp : buoyCoords)
        {
            GameObject buoy = mock(GameObject.class);
            when(buoy.getId()).thenReturn(ObjectID1.BUOY_DOCK_DEFAULT01);
            when(buoy.getWorldView()).thenReturn(topWv);
            when(buoy.getWorldLocation()).thenReturn(wp);
            GameObjectSpawned ev = new GameObjectSpawned();
            ev.setGameObject(buoy);
            plugin.onGameObjectSpawned(ev);
        }
        GroundObject gangplank = mock(GroundObject.class);
        when(gangplank.getId()).thenReturn(ObjectID1.SAILING_GANGPLANK_THE_PANDEMONIUM);
        when(gangplank.getWorldView()).thenReturn(topWv);
        when(gangplank.getWorldLocation()).thenReturn(new WorldPoint(3070, 2987, 0));
        GroundObjectSpawned gpEv = new GroundObjectSpawned();
        gpEv.setGroundObject(gangplank);
        plugin.onGroundObjectSpawned(gpEv);

        // Starting inside dock while navigating must NOT fire
        assertFalse(plugin.tryAutoStopNavigatingAtDock(new WorldPoint(3078, 2985, 0)));
        assertTrue(dispatched.isEmpty());

        // Spend 3 ticks at sea to arm
        for (int i = 0; i < SailingDockZoneDetector.MIN_OUTSIDE_TICKS_TO_ARM; i++)
        {
            plugin.advanceTicksForTest(1);
            assertFalse(plugin.tryAutoStopNavigatingAtDock(new WorldPoint(3100, 2985, 0)));
        }
        assertTrue(plugin.getDockStopStateMachineForTest().isArmedForDockStop());

        // Enter Pandemonium dock while navigating -> fires Stop-navigating on Helm
        plugin.advanceTicksForTest(1);
        assertTrue(plugin.tryAutoStopNavigatingAtDock(new WorldPoint(3080, 2985, 0)));
        assertEquals(1, dispatched.size());

        NewMenuEntry entry = dispatched.get(0);
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, entry.getType());
        assertEquals(ObjectID1.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD, entry.getIdentifier());
        assertEquals(3, entry.getParam0());
        assertEquals(4, entry.getParam1());
        assertEquals(7, entry.getWorldViewId());
        assertEquals("Stop-navigating", entry.getOption());
        assertEquals("Helm", entry.getTarget());
        assertEquals(-1, entry.getItemId());

        // Confirm helm stopped navigating, then start navigating again inside dock to depart
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .navigating(false)
                .sailingLevel(20)
                .constructionLevel(15)
                .build());
        plugin.advanceTicksForTest(1);
        assertFalse(plugin.tryAutoStopNavigatingAtDock(new WorldPoint(3080, 2985, 0)));

        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .navigating(true)
                .sailingLevel(20)
                .constructionLevel(15)
                .build());
        plugin.advanceTicksForTest(1);
        assertFalse(plugin.tryAutoStopNavigatingAtDock(new WorldPoint(3080, 2985, 0)));
        assertEquals(1, dispatched.size());
    }

    private static WorldView mockBoatWorldView(int worldViewId)
    {
        WorldView wv = mock(WorldView.class);
        when(wv.getId()).thenReturn(worldViewId);
        when(wv.isTopLevel()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        return wv;
    }

    private static GameObject mockBoatGameObject(int id, WorldView wv, Point sceneMin)
    {
        GameObject obj = mock(GameObject.class);
        when(obj.getId()).thenReturn(id);
        when(obj.getWorldView()).thenReturn(wv);
        when(obj.getSceneMinLocation()).thenReturn(sceneMin);
        return obj;
    }

    private static void placeObjectInWorldViewScene(WorldView wv, GameObject obj)
    {
        Scene scene = mock(Scene.class);
        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{obj});
        Tile[][][] tiles = new Tile[1][1][1];
        tiles[0][0][0] = tile;
        when(scene.getTiles()).thenReturn(tiles);
        when(wv.getScene()).thenReturn(scene);
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
