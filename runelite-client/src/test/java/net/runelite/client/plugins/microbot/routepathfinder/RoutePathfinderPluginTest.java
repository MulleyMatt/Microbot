package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Keybind;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.PluginDescriptor;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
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

    private static void injectField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
