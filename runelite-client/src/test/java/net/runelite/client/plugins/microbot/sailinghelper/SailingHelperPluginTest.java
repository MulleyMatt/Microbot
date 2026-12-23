package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.VarbitID;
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
import net.runelite.client.ui.overlay.OverlayPosition;
import org.junit.Test;

import java.awt.Color;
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
import static org.mockito.Mockito.doReturn;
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
        assertEquals(SailingHelperConfig.WindMoteMode.FETID_POOLS_AND_HOTSPOTS, defaults.windMoteMode());
        assertEquals(SailingFetidPoolDetector.DEFAULT_LOOKAHEAD_TILES, defaults.fetidPoolLookaheadTiles());
        assertTrue(defaults.autoStopNavigatingInDock());
        assertTrue(defaults.autoClickJubblyFlagsAndToads());
        assertTrue(defaults.enableMenuSwaps());
        assertFalse(defaults.jubblyLap2SupplyShortcut());
        assertTrue(defaults.compactTrialHud());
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

        SailingHelperConfig hotspotAndFullConfig = new SailingHelperConfig()
        {
            @Override
            public WindMoteMode windMoteMode()
            {
                return WindMoteMode.TRIAL_HOTSPOTS_AND_FULL;
            }
        };

        injectField(plugin, "client", client);
        injectField(plugin, "config", hotspotAndFullConfig);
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
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, false, false, true, 10, 0));
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, false, 10, 0));
        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, false, true, 10, 0));
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, false, true, 10, 0));
        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY, true, true, false, 10, 0));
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

        SailingHelperConfig hotspotAndFullConfig = new SailingHelperConfig()
        {
            @Override
            public WindMoteMode windMoteMode()
            {
                return WindMoteMode.TRIAL_HOTSPOTS_AND_FULL;
            }
        };

        injectField(plugin, "client", client);
        injectField(plugin, "config", hotspotAndFullConfig);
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
    @SuppressWarnings("unchecked")
    public void testAutoReleaseBeforeFetidPoolUsesOrbRotatesToObjectAndSuppressesWhileBoosted() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarbitValue(VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED)).thenReturn(0);

        WorldView topWv = mock(WorldView.class);
        when(topWv.isTopLevel()).thenReturn(true);
        when(topWv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(topWv.getPlane()).thenReturn(0);

        WorldView boatWv = mockBoatWorldView(7);
        WorldEntity boatEntity = mock(WorldEntity.class);
        when(boatEntity.getOrientation()).thenReturn(1024); // North
        when(boatEntity.getTargetOrientation()).thenReturn(1024); // North
        IndexedObjectSet<WorldEntity> worldEntities = mock(IndexedObjectSet.class);
        when(worldEntities.byIndex(7)).thenReturn(boatEntity);
        doReturn(worldEntities).when(topWv).worldEntities();
        when(client.getTopLevelWorldView()).thenReturn(topWv);

        Player localPlayer = mock(Player.class);
        when(localPlayer.getWorldView()).thenReturn(boatWv);
        when(client.getLocalPlayer()).thenReturn(localPlayer);

        // Wind catcher on boat deck (fallback surface #1)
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

        // Minimap Wind Mote orb (primary surface #0)
        Widget orbBtn = mock(Widget.class);
        when(orbBtn.isHidden()).thenReturn(false);
        when(orbBtn.getId()).thenReturn(InterfaceID.Orbs.SPECBUTTON);
        when(orbBtn.getName()).thenReturn("<col=00ffff>Wind mote</col>");
        when(orbBtn.getActions()).thenReturn(new String[]{"Release-mote"});
        when(orbBtn.getBounds()).thenReturn(new Rectangle(560, 140, 26, 26));
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(orbBtn);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig()
        {
            @Override
            public WindMoteMode windMoteMode()
            {
                return WindMoteMode.FETID_POOLS_ONLY;
            }
        });
        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        // Spawn 3x3 Fetid Pool directly North of boat (center 2400, 3010 -> covers 2399..2401, 3009..3011)
        GameObject fetidPool = mock(GameObject.class);
        when(fetidPool.getId()).thenReturn(ObjectID1.SAILING_FETID_POOL_3X3A);
        when(fetidPool.getWorldView()).thenReturn(topWv);
        when(fetidPool.getWorldLocation()).thenReturn(new WorldPoint(2400, 3010, 0));
        GameObjectSpawned poolSpawn = new GameObjectSpawned();
        poolSpawn.setGameObject(fetidPool);
        plugin.onGameObjectSpawned(poolSpawn);

        // Outside trial: must NOT release even with full charges and pool directly ahead
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .inTrial(false)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build());
        assertFalse(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3006, 0)));
        assertTrue(dispatched.isEmpty());

        // Inside trial, turning target orientation East away from pool while heading is still North: must NOT fire
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .inTrial(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build());
        when(boatEntity.getTargetOrientation()).thenReturn(1536);
        assertFalse(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3006, 0)));
        assertTrue(dispatched.isEmpty());

        // Storing a Wind Mote on sail trim clears needsSailTrim WITHOUT locking out Wind Mote release for 5 ticks
        plugin.onChatMessage(new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", "You feel a gust of wind.", "", 0));
        assertTrue(plugin.isNeedsSailTrim());
        plugin.onChatMessage(new ChatMessage(
                null, ChatMessageType.SPAM, "",
                "You trim the sails, catching the wind and storing a wind mote in your helm.", "", 0));
        assertFalse(plugin.isNeedsSailTrim());
        assertFalse(plugin.isSpeedBoostActive());

        // Target orientation back North directly ahead of pool: dispatches via Minimap Wind Mote Orb immediately
        when(boatEntity.getTargetOrientation()).thenReturn(1024);
        assertTrue(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3006, 0)));
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals(-1, dispatched.get(0).getParam0());
        assertEquals(InterfaceID.Orbs.SPECBUTTON, dispatched.get(0).getParam1());
        assertEquals("Release-mote", dispatched.get(0).getOption());

        // Unconfirmed after 2 ticks (still 2 charges) -> retry rotates to Boat Wind Catcher GameObject
        plugin.advanceTicksForTest(2);
        assertTrue(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3007, 0)));
        assertEquals(2, dispatched.size());
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, dispatched.get(1).getType());
        assertEquals(7, dispatched.get(1).getWorldViewId());
        assertEquals(ObjectID1.SAILING_WIND_CATCHER_ACTIVATED, dispatched.get(1).getIdentifier());

        // Charge drops 2 -> 1 confirms boost; overlapping Fetid Pool is suppressed for 5 ticks
        plugin.advanceTicksForTest(1);
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .inTrial(true)
                .windCharges(1)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build());
        assertFalse(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3007, 0)));
        assertEquals(2, dispatched.size());

        // After 5 ticks of boost protection, next pool can trigger Orb again (offset reset to 0)
        plugin.advanceTicksForTest(5);
        assertTrue(plugin.tryAutoReleaseWindMote(new WorldPoint(2400, 3007, 0)));
        assertEquals(3, dispatched.size());
        assertEquals(InterfaceID.Orbs.SPECBUTTON, dispatched.get(2).getParam1());
    }

    @Test
    public void testNeverClicksCombatSpecOrbOrSidepanelDeactivate() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarbitValue(VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED)).thenReturn(0);

        // Combat Special Attack Orb
        Widget specBtn = mock(Widget.class);
        when(specBtn.isHidden()).thenReturn(false);
        when(specBtn.getId()).thenReturn(InterfaceID.Orbs.SPECBUTTON);
        when(specBtn.getName()).thenReturn("<col=00ff00>Special Attack</col>");
        when(specBtn.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(specBtn);
        Widget specText = mock(Widget.class);
        when(specText.isHidden()).thenReturn(false);
        when(specText.getText()).thenReturn("100");
        when(client.getWidget(InterfaceID.Orbs.SPECENERGY_TEXT)).thenReturn(specText);

        // Sidepanel row with sprite 7075 but ONLY "Deactivate" action
        Widget rows = mock(Widget.class);
        Widget deactivateBtn = mock(Widget.class);
        when(rows.isHidden()).thenReturn(false);
        when(deactivateBtn.isHidden()).thenReturn(false);
        when(deactivateBtn.getSpriteId()).thenReturn(SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID);
        when(deactivateBtn.getActions()).thenReturn(new String[]{"Deactivate"});
        when(rows.getDynamicChildren()).thenReturn(new Widget[]{deactivateBtn});
        when(client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS)).thenReturn(rows);

        assertFalse(SailingBoatStateReader.isWindMoteOrbWidget(specBtn, null));

        // Orb showing "Deactivate wind catcher" must also be rejected
        Widget deactivateOrb = mock(Widget.class);
        when(deactivateOrb.isHidden()).thenReturn(false);
        when(deactivateOrb.getName()).thenReturn("<col=00ffff>Wind catcher</col>");
        when(deactivateOrb.getActions()).thenReturn(new String[]{"Deactivate wind catcher"});
        assertFalse(SailingBoatStateReader.isWindMoteOrbWidget(deactivateOrb, null));

        // Reader must ignore combat Spec Orb text "100"
        when(client.getVarbitValue(VarbitID.SAILING_BOARDED_BOAT)).thenReturn(1);
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CHARGES)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE)).thenReturn(SailingBoatStateReader.MOVE_MODE_SLOW_FORWARD);
        SailingBoatStateReader.QuestProgress emptyQuests =
                new SailingBoatStateReader.QuestProgress(false, false, false, false, false, false, false);
        SailingSnapshot readSnap = SailingBoatStateReader.readSnapshot(client, emptyQuests, false, false);
        assertEquals(0, readSnap.getWindCharges());
        assertTrue(readSnap.isMovingForward());

        SailingHelperConfig alwaysConfig = new SailingHelperConfig()
        {
            @Override
            public WindMoteMode windMoteMode()
            {
                return WindMoteMode.ALWAYS_WHEN_MOVING;
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", alwaysConfig);
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .inTrial(true)
                .windCharges(1)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build());
        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        assertFalse(plugin.tryAutoReleaseWindMote(null));
        assertTrue(dispatched.isEmpty());
    }

    @Test
    public void testStateReaderReadsWindChargesFromOrbAndMoveModes()
    {
        Client client = mock(Client.class);
        when(client.getVarbitValue(VarbitID.SAILING_BOARDED_BOAT)).thenReturn(1);
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CHARGES)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MAX_WIND_CHARGES)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.SAILING_BOAT_SPEEDBOOST_DURATION)).thenReturn(3);

        Widget orbBtn = mock(Widget.class);
        when(orbBtn.isHidden()).thenReturn(false);
        when(orbBtn.getName()).thenReturn("<col=00ffff>Wind mote</col>");
        when(orbBtn.getActions()).thenReturn(new String[]{"Release-mote"});
        Widget orbText = mock(Widget.class);
        when(orbText.isHidden()).thenReturn(false);
        when(orbText.getText()).thenReturn("2");
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(orbBtn);
        when(client.getWidget(InterfaceID.Orbs.SPECENERGY_TEXT)).thenReturn(orbText);

        SailingBoatStateReader.QuestProgress emptyQuests =
                new SailingBoatStateReader.QuestProgress(false, false, false, false, false, false, false);

        // Move mode 1 (slow forward) and 2 (full forward) count as movingForward
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE)).thenReturn(1);
        SailingSnapshot slow = SailingBoatStateReader.readSnapshot(client, emptyQuests, false, false);
        assertEquals(2, slow.getWindCharges());
        assertEquals(2, slow.getMaxWindCharges());
        assertEquals(3, slow.getSpeedBoostTicksRemaining());
        assertTrue(slow.isHasWindCatcher());
        assertTrue(slow.isMovingForward());

        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE)).thenReturn(2);
        assertTrue(SailingBoatStateReader.readSnapshot(client, emptyQuests, false, false).isMovingForward());

        // Move mode 0 (stopped) and 3 (backward) are NOT movingForward
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE)).thenReturn(0);
        assertFalse(SailingBoatStateReader.readSnapshot(client, emptyQuests, false, false).isMovingForward());
        when(client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE)).thenReturn(3);
        assertFalse(SailingBoatStateReader.readSnapshot(client, emptyQuests, false, false).isMovingForward());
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

    @Test
    public void testAutoClickJubblyToadSupplyAndFlagsRespectsSafetyFilters() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarbitValue(VarbitID.SAILING_BT_JUBBLY_JIVE_MASTER_STATE)).thenReturn(2);

        WorldView topWv = mock(WorldView.class);
        when(topWv.isTopLevel()).thenReturn(true);
        when(topWv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(topWv.getPlane()).thenReturn(0);
        when(topWv.getBaseX()).thenReturn(2200);
        when(topWv.getBaseY()).thenReturn(2900);

        // Toad Supply boat at (2245, 3009)
        GameObject supplyObj = mockTopLevelGameObject(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT, topWv, new WorldPoint(2245, 3009, 0));
        ObjectComposition supplyParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_CHILD, "Balloon toad pile", "Collect-from");
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT)).thenReturn(supplyParent);

        // Yellow visual pillar (MUST NEVER BE CLICKED) and active Yellow clickbox (59130)
        GameObject yellowVisual = mockTopLevelGameObject(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_1_PARENT, topWv, new WorldPoint(2295, 2989, 0));
        GameObject yellowClickbox = mockTopLevelGameObject(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT, topWv, new WorldPoint(2295, 2989, 0));
        ObjectComposition yellowVisualParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK1_NO_TOAD, "Outcrop", "Launch-toad-at");
        ObjectComposition yellowClickboxParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1, "Outcrop", "Launch-toad-at");
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_1_PARENT)).thenReturn(yellowVisualParent);
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT)).thenReturn(yellowClickboxParent);

        // Green clickbox (59124 - MUST NEVER BE CLICKED)
        GameObject greenClickbox = mockTopLevelGameObject(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT, topWv, new WorldPoint(2265, 3003, 0));
        ObjectComposition greenClickboxParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0, "Outcrop", "Launch-toad-at");
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT)).thenReturn(greenClickboxParent);

        // Blue clickbox (59142) with Jubbly bird perched on it (MUST BE SKIPPED)
        GameObject blueClickbox = mockTopLevelGameObject(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3_PARENT, topWv, new WorldPoint(2350, 3000, 0));
        ObjectComposition blueClickboxParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3, "Outcrop", "Launch-toad-at");
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3_PARENT)).thenReturn(blueClickboxParent);
        NPC bird = mock(NPC.class);
        when(bird.getId()).thenReturn(NpcID.SAILING_BT_JUBBLY_JIVE_BIRD);
        when(bird.getWorldLocation()).thenReturn(new WorldPoint(2350, 3000, 0));

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder()
                .boardedBoat(true)
                .inTrial(true)
                .sailingLevel(58)
                .constructionLevel(47)
                .build());
        injectTrialState(plugin.getTrialTracker(), new SailingTrialTracker.TrialState(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                10, 321, 0, 3, 0, 56, false, true, 9));

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        for (GameObject go : Arrays.asList(supplyObj, yellowVisual, yellowClickbox, greenClickbox, blueClickbox))
        {
            GameObjectSpawned ev = new GameObjectSpawned();
            ev.setGameObject(go);
            plugin.onGameObjectSpawned(ev);
        }
        NpcSpawned birdSpawn = new NpcSpawned(bird);
        plugin.onNpcSpawned(birdSpawn);

        // 1. In range of Toad Supply boat -> Collect-from on 59169
        assertTrue(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2248, 3009, 0)));
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, dispatched.get(0).getType());
        assertEquals(ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT, dispatched.get(0).getIdentifier());
        assertEquals(WorldView.TOPLEVEL, dispatched.get(0).getWorldViewId());
        assertEquals("Collect-from", dispatched.get(0).getOption());
        assertEquals("Balloon toad pile", dispatched.get(0).getTarget());

        // 2. Near Green clickbox -> MUST NOT click
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2265, 3003, 0)));
        assertEquals(1, dispatched.size());

        // 3. Near Bird-occupied Blue clickbox -> MUST NOT click
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2350, 3000, 0)));
        assertEquals(1, dispatched.size());

        // 4a. On Lap 1 Green (collectedPrimary == 0, lastVisitedIndex in Lap 1), Yellow MUST be skipped
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2295, 2995, 0)));
        assertTrue(plugin.getCachedEligibleJubblyPillars().stream()
                .noneMatch(p -> p.getColor() == SailingTrialRoutes.ToadFlagColor.YELLOW));
        assertEquals(1, dispatched.size());

        // 4b. Once in Lap 2 Orange (collectedPrimary == 1), Yellow MUST click clickbox 59130 (NOT visual 59127)
        injectTrialState(plugin.getTrialTracker(), new SailingTrialTracker.TrialState(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                60, 321, 1, 3, 20, 56, false, true, 5));
        plugin.advanceTicksForTest(3);
        assertTrue(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2295, 2995, 0)));
        assertEquals(2, dispatched.size());
        assertEquals(MenuAction.GAME_OBJECT_FIRST_OPTION, dispatched.get(1).getType());
        assertEquals(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT, dispatched.get(1).getIdentifier());
        assertEquals(WorldView.TOPLEVEL, dispatched.get(1).getWorldViewId());
        assertEquals("Launch-toad-at", dispatched.get(1).getOption());
        assertEquals("Outcrop", dispatched.get(1).getTarget());

        // 5. Yellow flipped to NOOP -> MUST NOT click
        ObjectComposition yellowNoopParent = mockMultilocParent(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_NOOP, "Outcrop", "Launch-toad-at");
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT)).thenReturn(yellowNoopParent);
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2295, 2995, 0)));
        assertEquals(2, dispatched.size());

        // 6. Toggle OFF -> MUST NOT click and clears lastInRangeJubblyTarget
        when(client.getObjectDefinition(ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT)).thenReturn(yellowClickboxParent);
        injectField(plugin, "config", new SailingHelperConfig()
        {
            @Override
            public boolean autoClickJubblyFlagsAndToads()
            {
                return false;
            }
        });
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2295, 2995, 0)));
        assertNull(plugin.getLastInRangeJubblyTarget());
        assertEquals(2, dispatched.size());

        // 7. Blocking UI (menu open) with toggle ON -> MUST NOT click and clears lastInRangeJubblyTarget
        injectField(plugin, "config", new SailingHelperConfig() {});
        when(client.isMenuOpen()).thenReturn(true);
        plugin.advanceTicksForTest(3);
        assertFalse(plugin.tryAutoClickJubblyFlagsAndToads(new WorldPoint(2295, 2995, 0)));
        assertNull(plugin.getLastInRangeJubblyTarget());
        assertEquals(2, dispatched.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testResolvePlayerMainWorldPointUsesTransformToMainWorld() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        WorldView topWv = mock(WorldView.class);
        when(topWv.isTopLevel()).thenReturn(true);
        when(topWv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(topWv.getPlane()).thenReturn(0);
        when(topWv.getBaseX()).thenReturn(2200);
        when(topWv.getBaseY()).thenReturn(2900);
        when(client.getTopLevelWorldView()).thenReturn(topWv);
        when(client.isInInstancedRegion()).thenReturn(false);

        WorldView boatWv = mockBoatWorldView(7);
        Player player = mock(Player.class);
        LocalPoint helmLocal = new LocalPoint(512, 512, boatWv);
        when(player.getWorldView()).thenReturn(boatWv);
        when(player.getLocalLocation()).thenReturn(helmLocal);
        when(client.getLocalPlayer()).thenReturn(player);

        LocalPoint mainHelmLocal = LocalPoint.fromScene(95, 89, topWv);
        LocalPoint boatCenterLocal = LocalPoint.fromScene(98, 92, topWv);
        WorldEntity boatEntity = mock(WorldEntity.class);
        when(boatEntity.transformToMainWorld(helmLocal)).thenReturn(mainHelmLocal);
        when(boatEntity.getLocalLocation()).thenReturn(boatCenterLocal);
        IndexedObjectSet<WorldEntity> worldEntities = mock(IndexedObjectSet.class);
        when(worldEntities.byIndex(7)).thenReturn(boatEntity);
        doReturn(worldEntities).when(topWv).worldEntities();
        when(client.getWorldView(WorldView.TOPLEVEL)).thenReturn(topWv);

        injectField(plugin, "client", client);

        WorldPoint result = plugin.resolvePlayerMainWorldPoint();
        verify(boatEntity).transformToMainWorld(helmLocal);
        assertEquals(new WorldPoint(2295, 2989, 0), result);

        // Fallback to boat center when transformToMainWorld throws
        when(boatEntity.transformToMainWorld(helmLocal)).thenThrow(new RuntimeException("transient"));
        assertEquals(new WorldPoint(2298, 2992, 0), plugin.resolvePlayerMainWorldPoint());

        // Null-safe when client.getWorldView returns null during unload
        when(client.getWorldView(WorldView.TOPLEVEL)).thenReturn(null);
        assertNull(plugin.resolvePlayerMainWorldPoint());
    }

    @Test
    public void testHudPositionCompactModeAndFetidPoolOverlayLabels()
    {
        SailingHudOverlay hud = new SailingHudOverlay(
                mock(Client.class),
                mock(SailingHelperPlugin.class),
                new SailingHelperConfig() {}
        );
        assertEquals(OverlayPosition.TOP_RIGHT, hud.getPosition());

        SailingTrialTracker.TrialState trial = new SailingTrialTracker.TrialState(
                SailingTrialRoutes.TrialLocation.JUBBLY_JIVE,
                SailingTrialRoutes.TrialRank.MARLIN,
                60, 321, 1, 3, 20, 56, false, true, 5
        );
        assertFalse(SailingHudOverlay.shouldUseCompactTrialHud(null, true));
        assertFalse(SailingHudOverlay.shouldUseCompactTrialHud(trial, false));
        assertTrue(SailingHudOverlay.shouldUseCompactTrialHud(trial, true));

        assertEquals("BOOSTED", SailingSceneOverlay.resolveFetidPoolOverlayLabel(
                true, true, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY));
        assertEquals(Color.CYAN, SailingSceneOverlay.resolveFetidPoolOverlayColor(
                true, true, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY));

        assertEquals("AUTO MOTE", SailingSceneOverlay.resolveFetidPoolOverlayLabel(
                false, true, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY));
        assertEquals("AUTO MOTE", SailingSceneOverlay.resolveFetidPoolOverlayLabel(
                false, true, SailingHelperConfig.WindMoteMode.FETID_POOLS_AND_HOTSPOTS));
        Color autoColor = SailingSceneOverlay.resolveFetidPoolOverlayColor(
                false, true, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY);
        assertTrue(autoColor.getBlue() > 200 && autoColor.getRed() > 200);

        assertEquals("DODGE POOL", SailingSceneOverlay.resolveFetidPoolOverlayLabel(
                false, true, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY));
        assertEquals("DODGE POOL", SailingSceneOverlay.resolveFetidPoolOverlayLabel(
                false, false, SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY));
        Color dodgeColor = SailingSceneOverlay.resolveFetidPoolOverlayColor(
                false, true, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY);
        assertTrue(dodgeColor.getRed() > dodgeColor.getGreen() && dodgeColor.getGreen() > dodgeColor.getBlue());
    }

    private static GameObject mockTopLevelGameObject(int id, WorldView topWv, WorldPoint wp)
    {
        GameObject obj = mock(GameObject.class);
        when(obj.getId()).thenReturn(id);
        when(obj.getWorldView()).thenReturn(topWv);
        when(obj.getWorldLocation()).thenReturn(wp);
        when(obj.getSceneMinLocation()).thenReturn(new Point(wp.getX() - 2200, wp.getY() - 2900));
        when(obj.getSceneMaxLocation()).thenReturn(new Point(wp.getX() - 2200, wp.getY() - 2900));
        return obj;
    }

    private static ObjectComposition mockMultilocParent(int impostorId, String name, String action)
    {
        ObjectComposition impostor = mock(ObjectComposition.class);
        when(impostor.getId()).thenReturn(impostorId);
        when(impostor.getName()).thenReturn(name);
        when(impostor.getActions()).thenReturn(new String[]{action, null, null, null, null});

        ObjectComposition parent = mock(ObjectComposition.class);
        when(parent.getImpostorIds()).thenReturn(new int[]{impostorId});
        when(parent.getImpostor()).thenReturn(impostor);
        return parent;
    }

    private static void injectTrialState(SailingTrialTracker tracker, SailingTrialTracker.TrialState state) throws Exception
    {
        Field f = SailingTrialTracker.class.getDeclaredField("currentTrial");
        f.setAccessible(true);
        f.set(tracker, state);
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
