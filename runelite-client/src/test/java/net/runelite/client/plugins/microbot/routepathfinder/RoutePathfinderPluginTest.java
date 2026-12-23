package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Keybind;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.routepathfinder.RouteSlayerCatalog.SlayerSpawnLocation;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteHudOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteMinimapOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteSceneOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteWorldMapOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteWorldMapTooltipOverlay;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathTerminationReason;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import org.junit.Test;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class RoutePathfinderPluginTest
{
    @Test
    public void testPluginDescriptorAndConfigDefaults()
    {
        PluginDescriptor desc = RoutePathfinderPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(desc);
        assertTrue(Arrays.asList(desc.tags()).contains("user"));
        assertFalse(desc.enabledByDefault());
        assertFalse(desc.alwaysOn());

        RoutePathfinderConfig defaults = new RoutePathfinderConfig() {};
        assertEquals(new Keybind(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK), defaults.cancelRouteHotkey());
        assertEquals(RouteTeleportMode.OWNED_AND_UNLOCKED, defaults.teleportMode());
        assertFalse(defaults.useHomeTeleports());
        assertFalse(defaults.useMinigameTeleports());
        assertTrue(defaults.showRouteHud());
        assertTrue(defaults.autoRecalculate());
        assertTrue(defaults.autoClearOnArrival());
        assertTrue(defaults.enableSceneShiftClick());
        assertTrue(defaults.enableSlayerHelmMenu());
        assertTrue(defaults.usePoh());
        assertTrue(defaults.usePortalNexus());
    }

    @Test
    public void testLifecycleDefersClientWorkOffEdt() throws Exception
    {
        RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        WorldMapPointManager worldMapPointManager = mock(WorldMapPointManager.class);
        KeyManager keyManager = mock(KeyManager.class);
        ConfigManager configManager = mock(ConfigManager.class);
        SpriteManager spriteManager = mock(SpriteManager.class);
        RoutePathfinderConfig config = new RoutePathfinderConfig() {};

        List<Runnable> deferred = new ArrayList<>();
        doAnswer(inv -> {
            deferred.add(inv.getArgument(0));
            return null;
        }).when(clientThread).invokeLater(any(Runnable.class));

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "config", config);
        injectField(plugin, "configManager", configManager);
        injectField(plugin, "overlayManager", overlayManager);
        injectField(plugin, "worldMapPointManager", worldMapPointManager);
        injectField(plugin, "spriteManager", spriteManager);
        injectField(plugin, "keyManager", keyManager);
        injectField(plugin, "sceneOverlay", mock(RouteSceneOverlay.class));
        injectField(plugin, "minimapOverlay", mock(RouteMinimapOverlay.class));
        injectField(plugin, "worldMapOverlay", mock(RouteWorldMapOverlay.class));
        injectField(plugin, "worldMapTooltipOverlay", mock(RouteWorldMapTooltipOverlay.class));
        injectField(plugin, "hudOverlay", mock(RouteHudOverlay.class));

        plugin.startUp();
        verify(overlayManager, times(5)).add(any());
        verify(keyManager, times(1)).registerKeyListener(any());
        verifyNoInteractions(worldMapPointManager);
        assertEquals(1, deferred.size());

        deferred.clear();
        plugin.shutDown();
        verify(keyManager, times(1)).unregisterKeyListener(any());
        verify(overlayManager, times(5)).remove(any());
        verifyNoInteractions(worldMapPointManager);
        assertEquals(1, deferred.size());
    }

    @Test
    public void testCancelRouteClearsStateAndDefersMarkerRemoval() throws Exception
    {
        RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        WorldMapPointManager worldMapPointManager = mock(WorldMapPointManager.class);

        List<Runnable> deferred = new ArrayList<>();
        doAnswer(inv -> {
            deferred.add(inv.getArgument(0));
            return null;
        }).when(clientThread).invokeLater(any(Runnable.class));

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "worldMapPointManager", worldMapPointManager);

        WorldPoint start = new WorldPoint(3222, 3218, 0);
        WorldPoint target = new WorldPoint(3225, 3218, 0);
        ActiveRoute route = new ActiveRoute(
                start, target, false,
                Arrays.asList(start, new WorldPoint(3223, 3218, 0), new WorldPoint(3224, 3218, 0), target),
                Collections.emptyList(), Collections.emptyList(),
                PathTerminationReason.TARGET_REACHED, false,
                RouteTeleportMode.OWNED_AND_UNLOCKED, true, 5L);
        injectField(plugin, "activeRoute", route);
        assertNotNull(plugin.getActiveRoute());

        plugin.cancelRoute("Cancelled");
        assertNull(plugin.getActiveRoute());
        assertEquals(0, plugin.getProgressIndex());
        assertEquals(1, deferred.size());
    }

    @Test
    public void testGameTickAutoClearsOnArrival() throws Exception
    {
        RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        Player local = mock(Player.class);
        RoutePathfinderConfig config = new RoutePathfinderConfig() {};

        List<Runnable> deferred = new ArrayList<>();
        doAnswer(inv -> {
            deferred.add(inv.getArgument(0));
            return null;
        }).when(clientThread).invokeLater(any(Runnable.class));

        WorldPoint start = new WorldPoint(3222, 3218, 0);
        WorldPoint target = new WorldPoint(3226, 3218, 0);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.isInInstancedRegion()).thenReturn(false);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(3225, 3218, 0));

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "config", config);
        injectField(plugin, "activeRoute", new ActiveRoute(
                start, target, false,
                Arrays.asList(start, new WorldPoint(3224, 3218, 0), target),
                Collections.emptyList(), Collections.emptyList(),
                PathTerminationReason.TARGET_REACHED, false,
                RouteTeleportMode.OWNED_AND_UNLOCKED, true, 1L));

        plugin.onGameTick(new GameTick());
        assertNull(plugin.getActiveRoute());
        assertEquals(1, deferred.size());
    }

    @Test
    public void testIsSlayerHelmRecognizesVariantsAndRejectsOtherItems()
    {
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_I));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_BLACK));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_I_RED));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_PURPLE));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_HYDRA));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_ARAXYTE));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_HOODED));
        assertTrue(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_HELM_I_HOODED));

        assertFalse(RouteSlayerTaskState.isSlayerHelm(-1));
        assertFalse(RouteSlayerTaskState.isSlayerHelm(0));
        assertFalse(RouteSlayerTaskState.isSlayerHelm(ItemID.RUNE_FULL_HELM));
        assertFalse(RouteSlayerTaskState.isSlayerHelm(ItemID.SLAYER_GEM));
    }

    @Test
    public void testSlayerHelmMenuDisabledOrWithoutTaskAddsNoEntries() throws Exception
    {
        RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        Widget invWidget = mock(Widget.class);
        when(invWidget.getId()).thenReturn(InterfaceID.INVENTORY << 16);
        when(invWidget.getItemId()).thenReturn(ItemID.SLAYER_HELM_I);
        MenuEntry examine = mockExamineEntry(invWidget);
        MenuOpened opened = new MenuOpened();
        opened.setMenuEntries(new MenuEntry[]{examine});

        injectField(plugin, "client", client);
        injectField(plugin, "config", new RoutePathfinderConfig()
        {
            @Override
            public boolean enableSlayerHelmMenu()
            {
                return false;
            }
        });

        plugin.onMenuOpened(opened);
        verify(client, never()).createMenuEntry(anyInt());

        // Enabled but no active Slayer task
        injectField(plugin, "config", new RoutePathfinderConfig() {});
        when(client.getVarpValue(VarPlayerID.SLAYER_COUNT)).thenReturn(0);
        plugin.onMenuOpened(opened);
        verify(client, never()).createMenuEntry(anyInt());
    }

    @Test
    public void testSlayerHelmSingleLocationDirectEntryRoutesWithLabel() throws Exception
    {
        RouteSlayerCatalog prevCatalog = setStaticCatalog(RouteSlayerCatalog.forTest(Map.of(
                "smoke devils", Collections.singletonList(
                        new SlayerSpawnLocation("Smoke Devil Dungeon (entrance)", "Smoke Devil Dungeon",
                                new WorldPoint(2412, 3061, 0), false, 36)))));
        try
        {
            RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
            Client client = mockLoggedInSlayerClient("Smoke devils", 120, null, 0);
            ClientThread clientThread = mock(ClientThread.class);
            ConfigManager configManager = mock(ConfigManager.class);
            Player local = mock(Player.class);
            when(client.getLocalPlayer()).thenReturn(local);
            when(client.isInInstancedRegion()).thenReturn(false);
            when(local.getWorldLocation()).thenReturn(new WorldPoint(3222, 3218, 0));

            Widget invWidget = mock(Widget.class);
            when(invWidget.getId()).thenReturn(InterfaceID.INVENTORY << 16);
            when(invWidget.getItemId()).thenReturn(ItemID.SLAYER_HELM);

            List<MenuEntryCapture> created = new ArrayList<>();
            when(client.createMenuEntry(anyInt())).thenAnswer(inv -> {
                MenuEntryCapture cap = new MenuEntryCapture(inv.getArgument(0));
                created.add(cap);
                return cap.entry;
            });

            injectField(plugin, "client", client);
            injectField(plugin, "clientThread", clientThread);
            injectField(plugin, "configManager", configManager);
            injectField(plugin, "keyManager", mock(KeyManager.class));
            injectField(plugin, "overlayManager", mock(OverlayManager.class));
            injectField(plugin, "config", new RoutePathfinderConfig() {});

            MenuOpened opened = new MenuOpened();
            opened.setMenuEntries(new MenuEntry[]{mockExamineEntry(invWidget)});
            plugin.onMenuOpened(opened);

            assertEquals(1, created.size());
            assertEquals("Draw Path", created.get(0).option);
            assertTrue(created.get(0).target.contains("Smoke devils"));
            assertTrue(created.get(0).target.contains("Smoke Devil Dungeon"));
            assertNull(created.get(0).submenu);
            assertNotNull(created.get(0).onClick);

            // Ensure static data is loaded so routeToSlayerLocation runs non-blocking.
            RouteStaticData.getInstance();

            // Clicking the entry plans a route with the Slayer destination label.
            created.get(0).onClick.accept(created.get(0).entry);
            assertNotNull(plugin.getActiveRoute());
            assertEquals("Smoke devils: Smoke Devil Dungeon (entrance)", plugin.getActiveRoute().getDestinationLabel());
            plugin.shutDown();
        }
        finally
        {
            setStaticCatalog(prevCatalog);
        }
    }

    @Test
    public void testWornSlayerHelmMultiLocationSubmenuOrderingAndClick() throws Exception
    {
        RouteSlayerCatalog prevCatalog = setStaticCatalog(RouteSlayerCatalog.forTest(Map.of(
                "abyssal demons", Arrays.asList(
                        new SlayerSpawnLocation("Catacombs of Kourend", "Catacombs of Kourend",
                                new WorldPoint(1669, 10054, 0), false, 13),
                        new SlayerSpawnLocation("Slayer Tower", "Slayer Tower",
                                new WorldPoint(3408, 3573, 2), false, 14),
                        new SlayerSpawnLocation("Wilderness Slayer Cave", "Wilderness Slayer Cave",
                                new WorldPoint(3335, 10161, 0), true, 8)))));
        try
        {
            RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
            Client client = mockLoggedInSlayerClient("Abyssal demons", 180, null, 0);
            ClientThread clientThread = mock(ClientThread.class);
            ConfigManager configManager = mock(ConfigManager.class);
            Player local = mock(Player.class);
            when(client.getLocalPlayer()).thenReturn(local);
            when(client.isInInstancedRegion()).thenReturn(false);
            when(local.getWorldLocation()).thenReturn(new WorldPoint(3222, 3218, 0));

            // Worn equipment slot: parent itemId is -1, actual Slayer Helm sits on child widget 1.
            Widget wornParent = mock(Widget.class);
            Widget wornChild = mock(Widget.class);
            when(wornParent.getId()).thenReturn(InterfaceID.WORNITEMS << 16);
            when(wornParent.getItemId()).thenReturn(-1);
            when(wornParent.getChild(1)).thenReturn(wornChild);
            when(wornChild.getItemId()).thenReturn(ItemID.SLAYER_HELM_I_RED);

            List<MenuEntryCapture> parents = new ArrayList<>();
            when(client.createMenuEntry(anyInt())).thenAnswer(inv -> {
                MenuEntryCapture cap = new MenuEntryCapture(inv.getArgument(0));
                parents.add(cap);
                return cap.entry;
            });

            injectField(plugin, "client", client);
            injectField(plugin, "clientThread", clientThread);
            injectField(plugin, "configManager", configManager);
            injectField(plugin, "keyManager", mock(KeyManager.class));
            injectField(plugin, "overlayManager", mock(OverlayManager.class));
            injectField(plugin, "config", new RoutePathfinderConfig() {});

            MenuOpened opened = new MenuOpened();
            opened.setMenuEntries(new MenuEntry[]{mockExamineEntry(wornParent)});
            plugin.onMenuOpened(opened);

            assertEquals(1, parents.size());
            MenuEntryCapture parent = parents.get(0);
            assertEquals("Draw Path", parent.option);
            assertTrue(parent.target.contains("Abyssal demons"));
            assertNotNull(parent.submenu);
            assertEquals(3, parent.submenuItems.size());
            // Inserted forward at index 0 so first sorted item renders at the top of RuneLite's bottom-up menu.
            assertEquals("Catacombs of Kourend", parent.submenuItems.get(0).option);
            assertEquals(0, parent.submenuItems.get(0).index);
            assertEquals("Slayer Tower", parent.submenuItems.get(1).option);
            assertEquals(0, parent.submenuItems.get(1).index);
            assertEquals("Wilderness Slayer Cave", parent.submenuItems.get(2).option);
            assertEquals(0, parent.submenuItems.get(2).index);

            RouteStaticData.getInstance();

            parent.submenuItems.get(1).onClick.accept(parent.submenuItems.get(1).entry);
            assertNotNull(plugin.getActiveRoute());
            assertEquals("Abyssal demons: Slayer Tower", plugin.getActiveRoute().getDestinationLabel());
            plugin.shutDown();
        }
        finally
        {
            setStaticCatalog(prevCatalog);
        }
    }

    @Test
    public void testSlayerHelmSubmenuHandlesIllegalStateExceptionGracefully() throws Exception
    {
        RouteSlayerCatalog prevCatalog = setStaticCatalog(RouteSlayerCatalog.forTest(Map.of(
                "abyssal demons", Arrays.asList(
                        new SlayerSpawnLocation("Spot A", "Spot A", new WorldPoint(3200, 3200, 0), false, 5),
                        new SlayerSpawnLocation("Spot B", "Spot B", new WorldPoint(3210, 3200, 0), false, 5),
                        new SlayerSpawnLocation("Spot C", "Spot C", new WorldPoint(3220, 3200, 0), false, 5)))));
        try
        {
            RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
            Client client = mockLoggedInSlayerClient("Abyssal demons", 100, null, 0);
            Widget invWidget = mock(Widget.class);
            when(invWidget.getId()).thenReturn(InterfaceID.INVENTORY << 16);
            when(invWidget.getItemId()).thenReturn(ItemID.SLAYER_HELM);

            MenuEntry parentEntry = mock(MenuEntry.class);
            Menu rootMenu = mock(Menu.class);
            Menu submenu = mock(Menu.class);
            when(parentEntry.setOption(any())).thenReturn(parentEntry);
            when(parentEntry.setTarget(any())).thenReturn(parentEntry);
            when(parentEntry.setType(any())).thenReturn(parentEntry);
            when(parentEntry.createSubMenu()).thenReturn(submenu);
            when(submenu.createMenuEntry(anyInt())).thenThrow(new IllegalStateException("Menu full"));
            when(client.createMenuEntry(anyInt())).thenReturn(parentEntry);
            when(client.getMenu()).thenReturn(rootMenu);

            injectField(plugin, "client", client);
            injectField(plugin, "config", new RoutePathfinderConfig() {});

            MenuOpened opened = new MenuOpened();
            opened.setMenuEntries(new MenuEntry[]{mockExamineEntry(invWidget)});
            plugin.onMenuOpened(opened);

            verify(submenu, times(1)).createMenuEntry(0);
            verify(rootMenu, times(1)).removeMenuEntry(parentEntry);
        }
        finally
        {
            setStaticCatalog(prevCatalog);
        }
    }

    @Test
    public void testReadCurrentHandlesBossTaskAndLowercaseFallback()
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarpValue(VarPlayerID.SLAYER_COUNT)).thenReturn(15);
        when(client.getVarpValue(VarPlayerID.SLAYER_TARGET)).thenReturn(RouteSlayerTaskState.BOSS_TASK_TARGET);
        when(client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID)).thenReturn(12);
        when(client.getDBRowsByValue(
                DBTableID.SlayerTaskSublist.ID, DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID, 0, 12))
                .thenReturn(Collections.singletonList(300));
        when(client.getDBTableField(300, DBTableID.SlayerTaskSublist.COL_TASK, 0))
                .thenReturn(new Object[]{400});
        when(client.getDBTableField(400, DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0))
                .thenReturn(null);
        when(client.getDBTableField(400, DBTableID.SlayerTask.COL_NAME_LOWERCASE, 0))
                .thenReturn(new Object[]{"vorkath"});
        when(client.getVarbitValue(VarbitID.SLAYER_MASTER)).thenReturn(9);

        RouteSlayerTaskState state = RouteSlayerTaskState.readCurrent(client);
        assertNotNull(state);
        assertTrue(state.isBossTask());
        assertEquals("vorkath", state.getTaskName());
        assertEquals(15, state.getRemainingCount());
        assertEquals(9, state.getMasterId());
    }

    @Test
    public void testConfigChangedForSlayerHelmMenuDoesNotRecalculate() throws Exception
    {
        RoutePathfinderPlugin plugin = new RoutePathfinderPlugin();
        ClientThread clientThread = mock(ClientThread.class);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "activeRoute", new ActiveRoute(
                new WorldPoint(3222, 3218, 0),
                new WorldPoint(3230, 3218, 0),
                false, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                PathTerminationReason.TARGET_REACHED, false,
                RouteTeleportMode.OWNED_AND_UNLOCKED, true, 1L, "Test label"));

        ConfigChanged event = new ConfigChanged();
        event.setGroup(RoutePathfinderPlugin.CONFIG_GROUP);
        event.setKey("enableSlayerHelmMenu");
        plugin.onConfigChanged(event);

        verifyNoInteractions(clientThread);
    }

    private static MenuEntry mockExamineEntry(Widget widget)
    {
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getWidget()).thenReturn(widget);
        when(entry.getOption()).thenReturn("Examine");
        when(entry.getIdentifier()).thenReturn(10);
        when(entry.getType()).thenReturn(MenuAction.EXAMINE_ITEM);
        return entry;
    }

    private static Client mockLoggedInSlayerClient(
            String taskName, int count, String areaName, int masterId)
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarpValue(VarPlayerID.SLAYER_COUNT)).thenReturn(count);
        when(client.getVarpValue(VarPlayerID.SLAYER_TARGET)).thenReturn(42);
        when(client.getVarpValue(VarPlayerID.SLAYER_AREA)).thenReturn(areaName == null ? 0 : 7);
        when(client.getVarbitValue(VarbitID.SLAYER_MASTER)).thenReturn(masterId);
        when(client.getDBRowsByValue(DBTableID.SlayerTask.ID, DBTableID.SlayerTask.COL_ID, 0, 42))
                .thenReturn(Collections.singletonList(100));
        when(client.getDBTableField(100, DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0))
                .thenReturn(new Object[]{taskName});
        if (areaName != null)
        {
            when(client.getDBRowsByValue(DBTableID.SlayerArea.ID, DBTableID.SlayerArea.COL_AREA_ID, 0, 7))
                    .thenReturn(Collections.singletonList(200));
            when(client.getDBTableField(200, DBTableID.SlayerArea.COL_AREA_NAME_IN_HELPER, 0))
                    .thenReturn(new Object[]{areaName});
        }
        return client;
    }

    private static RouteSlayerCatalog setStaticCatalog(RouteSlayerCatalog replacement) throws Exception
    {
        Field f = RouteSlayerCatalog.class.getDeclaredField("instance");
        f.setAccessible(true);
        RouteSlayerCatalog previous = (RouteSlayerCatalog) f.get(null);
        f.set(null, replacement);
        return previous;
    }

    private static final class MenuEntryCapture
    {
        final int index;
        final MenuEntry entry = mock(MenuEntry.class);
        final List<MenuEntryCapture> submenuItems = new ArrayList<>();
        String option;
        String target;
        Consumer<MenuEntry> onClick;
        Menu submenu;

        @SuppressWarnings("unchecked")
        MenuEntryCapture(int index)
        {
            this.index = index;
            when(entry.setOption(any())).thenAnswer(inv -> {
                option = inv.getArgument(0);
                return entry;
            });
            when(entry.setTarget(any())).thenAnswer(inv -> {
                target = inv.getArgument(0);
                return entry;
            });
            when(entry.setType(any())).thenReturn(entry);
            when(entry.onClick(any(Consumer.class))).thenAnswer(inv -> {
                onClick = inv.getArgument(0);
                return entry;
            });
            when(entry.createSubMenu()).thenAnswer(inv -> {
                submenu = mock(Menu.class);
                when(submenu.createMenuEntry(anyInt())).thenAnswer(subInv -> {
                    MenuEntryCapture sub = new MenuEntryCapture(subInv.getArgument(0));
                    submenuItems.add(sub);
                    return sub.entry;
                });
                return submenu;
            });
        }
    }

    private static void injectField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
