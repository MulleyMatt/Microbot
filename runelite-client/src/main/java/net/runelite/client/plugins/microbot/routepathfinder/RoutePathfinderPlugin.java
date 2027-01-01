package net.runelite.client.plugins.microbot.routepathfinder;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.SpriteID;
import net.runelite.api.Tile;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.worldmap.WorldMap;
import net.runelite.api.worldmap.WorldMapData;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.questhelper.util.worldmap.WorldMapArea;
import net.runelite.client.plugins.microbot.questhelper.util.worldmap.WorldPointMapper;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute.RouteStep;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteHudOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteMinimapOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteSceneOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteWorldMapOverlay;
import net.runelite.client.plugins.microbot.routepathfinder.overlays.RouteWorldMapTooltipOverlay;
import net.runelite.client.plugins.microbot.shortestpath.ShortestPathPlugin;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathEdge;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathTerminationReason;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.Pathfinder;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.HotkeyListener;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Draw-only shortest-path helper plugin. Calculates the shortest tile path to a destination marked
 * on the World Map (or Shift + right-clicked in the scene) using all unlocked account teleports,
 * and allows cancelling at any time with a hotkey. Never moves or clicks for the player.
 */
@Slf4j
@PluginDescriptor(
        name = "Route Pathfinder",
        description = "Draws the shortest tile path to a marked destination using all unlocked teleports without auto-walking",
        tags = {"user", "pathfinder", "map", "route", "waypoint", "teleport", "navigation", "helper", "microbot"},
        enabledByDefault = true,
        alwaysOn = true
)
public class RoutePathfinderPlugin extends Plugin
{
    public static final String CONFIG_GROUP = "routepathfinder";

    private static final String OPTION_DRAW = "Draw";
    private static final String OPTION_DRAW_PATH = "Draw Path";
    private static final String OPTION_CLEAR = "Clear";
    private static final String OPTION_SET_START = "Set Start";
    private static final Color TARGET_COLOR = new Color(0, 210, 255);
    private static final String TARGET_PATH = ColorUtil.wrapWithColorTag("Path", TARGET_COLOR);
    private static final String TARGET_DRAWN_PATH = ColorUtil.wrapWithColorTag("Drawn Path", TARGET_COLOR);

    private static final long RECALCULATE_COOLDOWN_MS = 2500L;
    private static final int CLICK_SNAP_NOTICE_TILES = 2;

    private static final Set<String> VISUAL_ONLY_CONFIG_KEYS = Set.of(
            "cancelRouteHotkey",
            "enableSceneShiftClick",
            "enableSlayerHelmMenu",
            "showRouteHud",
            "drawMap",
            "drawMinimap",
            "drawTiles",
            "hidePassedTiles",
            "showTransportInfo",
            "pathStyle",
            "showTileCounter",
            "tileCounterStep",
            "colourPath",
            "colourPathCalculating",
            "colourTransports",
            "colourTarget",
            "colourText",
            "autoRecalculate",
            "recalculateDistance",
            "autoClearOnArrival",
            "finishDistance"
    );

    private static final Set<String> POH_CONFIG_KEYS = Set.of(
            RoutePohCatalog.KEY_PORTAL_ROOM,
            RoutePohCatalog.KEY_NEXUS_TELEPORT,
            RoutePohCatalog.KEY_JEWELLERY_BOX,
            RoutePohCatalog.KEY_MOUNTED_GLORY,
            RoutePohCatalog.KEY_MOUNTED_DIGSITE,
            RoutePohCatalog.KEY_MOUNTED_XERICS,
            RoutePohCatalog.KEY_MOUNTED_MYTHS,
            RoutePohCatalog.KEY_FAIRY_RING,
            RoutePohCatalog.KEY_SPIRIT_TREE,
            RoutePohCatalog.KEY_EXIT_PORTAL_TILE
    );

    private static final BufferedImage ROUTE_MARKER_IMAGE = createMarkerImage();

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private RoutePathfinderConfig config;

    @Inject
    private ConfigManager configManager;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private WorldMapPointManager worldMapPointManager;

    @Inject
    private SpriteManager spriteManager;

    @Inject
    private KeyManager keyManager;

    @Inject
    private RouteSceneOverlay sceneOverlay;

    @Inject
    private RouteMinimapOverlay minimapOverlay;

    @Inject
    private RouteWorldMapOverlay worldMapOverlay;

    @Inject
    private RouteWorldMapTooltipOverlay worldMapTooltipOverlay;

    @Inject
    private RouteHudOverlay hudOverlay;

    private final AtomicLong routeRevision = new AtomicLong();
    private final Object routeMutex = new Object();

    private volatile ExecutorService executor;
    private volatile Pathfinder activePathfinder;
    private volatile Future<?> activeFuture;

    @Getter
    private volatile ActiveRoute activeRoute;

    @Getter
    private volatile int progressIndex;

    private WorldMapPoint routeMarker;
    private Point lastMenuOpenedPoint;
    private long lastRecalcAtMs;

    private Shape minimapClipFixed;
    private Shape minimapClipResizable;
    private BufferedImage minimapSpriteFixed;
    private BufferedImage minimapSpriteResizable;
    private Rectangle minimapRectangle = new Rectangle();

    private final HotkeyListener cancelRouteHotkeyListener = new HotkeyListener(() -> config.cancelRouteHotkey())
    {
        @Override
        public void hotkeyPressed()
        {
            if (activeRoute != null || activePathfinder != null)
            {
                cancelRoute("Route cancelled.");
            }
        }
    };

    @Provides
    public RoutePathfinderConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(RoutePathfinderConfig.class);
    }

    @Override
    protected void startUp()
    {
        progressIndex = 0;
        activeRoute = null;
        lastRecalcAtMs = 0L;

        synchronized (routeMutex)
        {
            if (executor == null || executor.isShutdown())
            {
                executor = Executors.newSingleThreadExecutor(
                        new ThreadFactoryBuilder()
                                .setDaemon(true)
                                .setNameFormat("route-pathfinder-%d")
                                .build());
            }
        }

        overlayManager.add(sceneOverlay);
        overlayManager.add(minimapOverlay);
        overlayManager.add(worldMapOverlay);
        overlayManager.add(worldMapTooltipOverlay);
        overlayManager.add(hudOverlay);
        keyManager.registerKeyListener(cancelRouteHotkeyListener);

        // Warm static map/transport and Slayer location resources on background thread (never EDT or ClientThread).
        submitBackground(RouteStaticData::getInstance);
        submitBackground(RouteSlayerCatalog::getInstance);

        // Defer client-thread work (startUp runs on Swing EDT).
        if (clientThread != null)
        {
            clientThread.invokeLater(Rs2Bank::restoreBankMirrorCache);
        }
    }

    @Override
    protected void shutDown()
    {
        keyManager.unregisterKeyListener(cancelRouteHotkeyListener);
        cancelActiveSearch();
        activeRoute = null;
        progressIndex = 0;

        synchronized (routeMutex)
        {
            if (executor != null)
            {
                executor.shutdownNow();
                executor = null;
            }
        }

        overlayManager.remove(sceneOverlay);
        overlayManager.remove(minimapOverlay);
        overlayManager.remove(worldMapOverlay);
        overlayManager.remove(worldMapTooltipOverlay);
        overlayManager.remove(hudOverlay);

        // Defer WorldMapPoint cleanup onto ClientThread (shutDown runs on Swing EDT).
        if (clientThread != null)
        {
            clientThread.invokeLater(this::removeMarkerOnClientThread);
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGGED_IN)
        {
            Rs2Bank.restoreBankMirrorCache();
        }
        else if (event.getGameState() == GameState.LOGIN_SCREEN)
        {
            cancelRoute(null);
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        boolean isOwnRoutingChange = CONFIG_GROUP.equals(event.getGroup())
                && !VISUAL_ONLY_CONFIG_KEYS.contains(event.getKey());
        boolean isPohChange = ShortestPathPlugin.CONFIG_GROUP.equals(event.getGroup())
                && POH_CONFIG_KEYS.contains(event.getKey());

        if (!isOwnRoutingChange && !isPohChange)
        {
            return;
        }
        if (activeRoute != null && activeRoute.getTarget() != null && clientThread != null)
        {
            clientThread.invokeLater(() -> {
                ActiveRoute current = activeRoute;
                if (current == null || current.getTarget() == null)
                {
                    return;
                }
                WorldPoint start = current.isStartOverridden()
                        ? current.getStart()
                        : getCurrentPlayerLocation();
                if (start != null)
                {
                    planRoute(start, current.getTarget(), current.isStartOverridden(), current.getDestinationLabel());
                }
            });
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        ActiveRoute route = activeRoute;
        if (route == null || route.isCalculating() || route.getPath().isEmpty())
        {
            return;
        }
        WorldPoint playerLoc = getCurrentPlayerLocation();
        if (playerLoc == null)
        {
            return;
        }

        progressIndex = route.findProgressIndex(playerLoc, progressIndex);

        if (config.autoClearOnArrival()
                && route.getTarget() != null
                && playerLoc.getPlane() == route.getTarget().getPlane()
                && playerLoc.distanceTo2D(route.getTarget()) <= config.finishDistance())
        {
            cancelRoute("Arrived at destination.");
            return;
        }

        if (config.autoRecalculate()
                && !route.isStartOverridden()
                && route.isOffRoute(playerLoc, config.recalculateDistance()))
        {
            long now = System.currentTimeMillis();
            if (now - lastRecalcAtMs >= RECALCULATE_COOLDOWN_MS)
            {
                lastRecalcAtMs = now;
                planRoute(playerLoc, route.getTarget(), false, route.getDestinationLabel());
            }
        }
    }

    @Subscribe
    public void onMenuOpened(MenuOpened event)
    {
        lastMenuOpenedPoint = client.getMouseCanvasPosition();
        maybeAddSlayerHelmMenu(event);
    }

    private void maybeAddSlayerHelmMenu(MenuOpened event)
    {
        if (config == null || !config.enableSlayerHelmMenu()
                || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        MenuEntry[] entries = event == null ? null : event.getMenuEntries();
        if (entries == null || entries.length == 0)
        {
            return;
        }

        int examineIdx = -1;
        int fallbackIdx = -1;
        for (int idx = entries.length - 1; idx >= 0; idx--)
        {
            MenuEntry entry = entries[idx];
            if (entry == null)
            {
                continue;
            }
            if (OPTION_DRAW_PATH.equals(entry.getOption()) && entry.getType() == MenuAction.RUNELITE)
            {
                return;
            }
            if (RouteSlayerTaskState.extractSlayerHelmItemId(entry) > 0)
            {
                if ("Examine".equals(entry.getOption()) && entry.getIdentifier() == 10)
                {
                    examineIdx = idx;
                    break;
                }
                fallbackIdx = idx;
            }
        }
        int insertIdx = examineIdx >= 0 ? examineIdx : fallbackIdx;
        if (insertIdx < 0)
        {
            return;
        }

        RouteSlayerTaskState task = RouteSlayerTaskState.readCurrent(client);
        if (task == null)
        {
            return;
        }

        String taskTarget = ColorUtil.wrapWithColorTag(task.getTaskName(), TARGET_COLOR);
        RouteSlayerCatalog catalog = RouteSlayerCatalog.getIfLoaded();
        if (catalog == null)
        {
            submitBackground(RouteSlayerCatalog::getInstance);
            try
            {
                client.createMenuEntry(insertIdx)
                        .setOption(OPTION_DRAW_PATH)
                        .setTarget(taskTarget)
                        .setType(MenuAction.RUNELITE)
                        .onClick(e -> sendChatMessage("Loading Slayer task locations - please try again in a moment."));
            }
            catch (IllegalStateException ignored)
            {
                // Menu is full.
            }
            return;
        }

        List<RouteSlayerCatalog.SlayerSpawnLocation> locations = catalog.resolveLocations(task);
        if (locations.isEmpty())
        {
            try
            {
                client.createMenuEntry(insertIdx)
                        .setOption(OPTION_DRAW_PATH)
                        .setTarget(taskTarget)
                        .setType(MenuAction.RUNELITE)
                        .onClick(e -> sendChatMessage("No known spawn locations found for " + task.getTaskName() + "."));
            }
            catch (IllegalStateException ignored)
            {
                // Menu is full.
            }
            return;
        }

        if (locations.size() == 1)
        {
            RouteSlayerCatalog.SlayerSpawnLocation single = locations.get(0);
            String target = ColorUtil.wrapWithColorTag(
                    task.getTaskName() + " (" + single.formatMenuLabel(task.isWildernessMaster()) + ")",
                    TARGET_COLOR);
            try
            {
                client.createMenuEntry(insertIdx)
                        .setOption(OPTION_DRAW_PATH)
                        .setTarget(target)
                        .setType(MenuAction.RUNELITE)
                        .onClick(e -> routeToSlayerLocation(task, single));
            }
            catch (IllegalStateException ignored)
            {
                // Menu is full.
            }
            return;
        }

        MenuEntry parent;
        try
        {
            parent = client.createMenuEntry(insertIdx)
                    .setOption(OPTION_DRAW_PATH)
                    .setTarget(taskTarget)
                    .setType(MenuAction.RUNELITE);
        }
        catch (IllegalStateException ignored)
        {
            return;
        }
        Menu submenu = parent.createSubMenu();
        if (submenu == null)
        {
            return;
        }
        int added = 0;
        for (RouteSlayerCatalog.SlayerSpawnLocation location : locations)
        {
            final RouteSlayerCatalog.SlayerSpawnLocation chosen = location;
            try
            {
                submenu.createMenuEntry(0)
                        .setOption(chosen.formatMenuLabel(task.isWildernessMaster()))
                        .setType(MenuAction.RUNELITE)
                        .onClick(e -> routeToSlayerLocation(task, chosen));
                added++;
            }
            catch (IllegalStateException ignored)
            {
                break;
            }
        }
        if (added == 0)
        {
            Menu rootMenu = client.getMenu();
            if (rootMenu != null)
            {
                rootMenu.removeMenuEntry(parent);
            }
            else
            {
                parent.deleteSubMenu();
            }
        }
    }

    void routeToSlayerLocation(
            RouteSlayerTaskState task,
            RouteSlayerCatalog.SlayerSpawnLocation location)
    {
        if (task == null || location == null || location.getTargetPoint() == null)
        {
            return;
        }
        WorldPoint start = getCurrentPlayerLocation();
        if (start == null)
        {
            return;
        }
        RouteStaticData staticData = RouteStaticData.getIfLoaded();
        if (staticData == null)
        {
            submitBackground(RouteStaticData::getInstance);
            sendChatMessage("Loading map data - please try again in a moment.");
            return;
        }
        CollisionMap map = new CollisionMap(staticData.getMapData());
        WorldPoint snapped = RouteTileSnapper.snapToWalkableAnyPlane(
                map, location.getTargetPoint(), RouteTileSnapper.DEFAULT_MAX_RADIUS);
        WorldPoint destination = snapped != null ? snapped : location.getTargetPoint();
        String label = task.getTaskName() + ": " + location.getDisplayName();
        planRoute(start, destination, false, label);
        sendChatMessage("Routing to " + task.getTaskName() + " (" + location.getDisplayName() + ").");
    }

    @Subscribe
    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        Widget worldMap = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
        Point mouse = client.getMouseCanvasPosition();
        if (worldMap != null && !worldMap.isHidden() && mouse != null
                && worldMap.getBounds().contains(mouse.getX(), mouse.getY()))
        {
            addMenuEntry(event, OPTION_DRAW, TARGET_PATH, 0);
            if (activeRoute != null)
            {
                addMenuEntry(event, OPTION_SET_START, TARGET_DRAWN_PATH, 0);
                addMenuEntry(event, OPTION_CLEAR, TARGET_DRAWN_PATH, 0);
            }
            return;
        }

        if (config.enableSceneShiftClick()
                && client.isKeyPressed(KeyCode.KC_SHIFT)
                && event.getType() == MenuAction.WALK.getId())
        {
            addMenuEntry(event, OPTION_DRAW, TARGET_PATH, 1);
            if (activeRoute != null)
            {
                addMenuEntry(event, OPTION_CLEAR, TARGET_DRAWN_PATH, 1);
            }
        }

        Shape minimap = getMinimapClipArea();
        if (minimap != null && activeRoute != null && mouse != null
                && minimap.contains(mouse.getX(), mouse.getY()))
        {
            addMenuEntry(event, OPTION_CLEAR, TARGET_DRAWN_PATH, 0);
        }
    }

    private void onMenuOptionClicked(MenuEntry entry)
    {
        String option = entry.getOption();
        String target = entry.getTarget();

        if (OPTION_DRAW.equals(option) && TARGET_PATH.equals(target))
        {
            WorldPoint destination = resolveClickedWalkablePoint("Destination");
            if (destination != null)
            {
                WorldPoint start = getCurrentPlayerLocation();
                if (start != null)
                {
                    planRoute(start, destination, false);
                }
            }
        }
        else if (OPTION_SET_START.equals(option) && TARGET_DRAWN_PATH.equals(target))
        {
            ActiveRoute current = activeRoute;
            if (current != null && current.getTarget() != null)
            {
                WorldPoint start = resolveClickedWalkablePoint("Start");
                if (start != null)
                {
                    planRoute(start, current.getTarget(), true, current.getDestinationLabel());
                }
            }
        }
        else if (OPTION_CLEAR.equals(option) && TARGET_DRAWN_PATH.equals(target))
        {
            cancelRoute("Route cleared.");
        }
    }

    public void cancelRoute(String chatMessage)
    {
        cancelActiveSearch();
        activeRoute = null;
        progressIndex = 0;

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                removeMarkerOnClientThread();
                if (chatMessage != null)
                {
                    sendChatMessage(chatMessage);
                }
            });
        }
    }

    void planRoute(WorldPoint start, WorldPoint target, boolean startOverridden)
    {
        planRoute(start, target, startOverridden, null);
    }

    void planRoute(WorldPoint start, WorldPoint target, boolean startOverridden, String destinationLabel)
    {
        if (start == null || target == null)
        {
            return;
        }
        final long revision = routeRevision.incrementAndGet();
        cancelActiveSearch(revision);

        final RouteTeleportMode mode = config.teleportMode();
        final AccountTransportSnapshot snapshot;
        final RouteStaticData staticData = RouteStaticData.getInstance();
        snapshot = AccountTransportSnapshot.capture(client, configManager, staticData);

        WorldPoint effectiveStart = start;
        if (!startOverridden && snapshot.isInPoh() && snapshot.getPohConfig().hasAnyFeature())
        {
            effectiveStart = snapshot.getPohConfig().effectiveHub();
        }

        progressIndex = 0;
        lastRecalcAtMs = System.currentTimeMillis();
        activeRoute = ActiveRoute.calculating(
                effectiveStart, target, startOverridden, mode, snapshot.isBankMirrorAvailable(), destinationLabel);
        setMarkerOnClientThread(target, destinationLabel);

        final WorldPoint finalStart = effectiveStart;
        synchronized (routeMutex)
        {
            if (routeRevision.get() != revision)
            {
                return;
            }
            if (executor == null || executor.isShutdown())
            {
                executor = Executors.newSingleThreadExecutor(
                        new ThreadFactoryBuilder()
                                .setDaemon(true)
                                .setNameFormat("route-pathfinder-%d")
                                .build());
            }
            try
            {
                activeFuture = executor.submit(() -> runSearch(
                        revision, staticData, snapshot, finalStart, target, startOverridden, mode, destinationLabel));
            }
            catch (RejectedExecutionException ignored)
            {
                activeFuture = null;
            }
        }
    }

    private void submitBackground(Runnable task)
    {
        synchronized (routeMutex)
        {
            if (executor == null || executor.isShutdown())
            {
                return;
            }
            try
            {
                executor.submit(task);
            }
            catch (RejectedExecutionException ignored)
            {
                // Executor was shut down concurrently.
            }
        }
    }

    private void runSearch(
            long revision,
            RouteStaticData staticData,
            AccountTransportSnapshot snapshot,
            WorldPoint start,
            WorldPoint target,
            boolean startOverridden,
            RouteTeleportMode mode,
            String destinationLabel)
    {
        long t0 = System.currentTimeMillis();
        try
        {
            if (routeRevision.get() != revision)
            {
                return;
            }
            RouteTransportEvaluator.EvaluatedGraph evaluated =
                    RouteTransportEvaluator.evaluate(staticData, snapshot, config);

            Pathfinder pathfinder = new Pathfinder(
                    evaluated.getEngineConfig(), start, Set.of(target));
            synchronized (routeMutex)
            {
                if (routeRevision.get() != revision)
                {
                    return;
                }
                activePathfinder = pathfinder;
            }

            pathfinder.run();
            if (routeRevision.get() != revision)
            {
                return;
            }

            List<WorldPoint> path = pathfinder.getPath();
            List<PathEdge> edges = pathfinder.getPathEdges();
            List<RouteStep> steps = ActiveRoute.extractSteps(edges, evaluated.getTransportSources());
            PathTerminationReason reason = pathfinder.getTerminationReason();
            long elapsed = System.currentTimeMillis() - t0;

            activeRoute = new ActiveRoute(
                    start,
                    target,
                    startOverridden,
                    path,
                    edges,
                    steps,
                    reason,
                    false,
                    mode,
                    snapshot.isBankMirrorAvailable(),
                    elapsed,
                    destinationLabel);
            log.debug("[RoutePathfinder] Calculated route in {}ms (tiles={}, steps={}, reason={})",
                    elapsed, path.size(), steps.size(), reason);
        }
        catch (Exception ex)
        {
            if (routeRevision.get() == revision)
            {
                log.warn("[RoutePathfinder] Route calculation failed", ex);
                activeRoute = new ActiveRoute(
                        start,
                        target,
                        startOverridden,
                        Collections.emptyList(),
                        Collections.emptyList(),
                        Collections.emptyList(),
                        PathTerminationReason.FAILED,
                        false,
                        mode,
                        snapshot.isBankMirrorAvailable(),
                        System.currentTimeMillis() - t0,
                        destinationLabel);
            }
        }
        finally
        {
            synchronized (routeMutex)
            {
                if (routeRevision.get() == revision)
                {
                    activePathfinder = null;
                    activeFuture = null;
                }
            }
        }
    }

    private void cancelActiveSearch()
    {
        cancelActiveSearch(routeRevision.incrementAndGet());
    }

    private void cancelActiveSearch(long newRevision)
    {
        synchronized (routeMutex)
        {
            if (activePathfinder != null)
            {
                activePathfinder.cancel();
                activePathfinder = null;
            }
            if (activeFuture != null)
            {
                activeFuture.cancel(true);
                activeFuture = null;
            }
        }
    }

    private WorldPoint resolveClickedWalkablePoint(String label)
    {
        WorldPoint clicked = getSelectedWorldPoint();
        if (clicked == null)
        {
            Widget worldMap = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
            if (worldMap != null && !worldMap.isHidden())
            {
                sendChatMessage("Can't set a destination in this dungeon from the world map. "
                        + "Close the map and Shift + right-click a tile instead.");
            }
            return null;
        }
        RouteStaticData staticData = RouteStaticData.getInstance();
        CollisionMap map = new CollisionMap(staticData.getMapData());
        WorldPoint snapped = RouteTileSnapper.snapToWalkable(map, clicked, RouteTileSnapper.DEFAULT_MAX_RADIUS);
        if (snapped == null)
        {
            sendChatMessage("No walkable tile found near that spot.");
            return null;
        }
        int moved = clicked.distanceTo2D(snapped);
        if (moved > CLICK_SNAP_NOTICE_TILES)
        {
            sendChatMessage(label + " snapped " + moved + " tiles to nearest walkable spot.");
        }
        return snapped;
    }

    private WorldPoint getSelectedWorldPoint()
    {
        Widget worldMap = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
        if (worldMap == null || worldMap.isHidden())
        {
            Tile selected = client.getSelectedSceneTile();
            if (selected == null)
            {
                return null;
            }
            return client.isInInstancedRegion()
                    ? WorldPoint.fromLocalInstance(client, selected.getLocalLocation())
                    : selected.getWorldLocation();
        }

        Point mapCursor = client.isMenuOpen() ? lastMenuOpenedPoint : client.getMouseCanvasPosition();
        WorldPoint mapPoint = calculateMapPoint(mapCursor);
        if (mapPoint == null)
        {
            return null;
        }
        WorldMap wm = client.getWorldMap();
        WorldMapData worldMapData = wm == null ? null : wm.getWorldMapData();
        if (worldMapData != null && !worldMapData.surfaceContainsPosition(mapPoint.getX(), mapPoint.getY()))
        {
            return null;
        }
        WorldMapArea viewedArea = getViewedWorldMapArea();
        if (viewedArea == null || viewedArea == WorldMapArea.ANY)
        {
            return mapPoint;
        }
        return WorldPointMapper.getRealWorldPointFromMapPoint(mapPoint, viewedArea).getWorldPoint();
    }

    private WorldMapArea getViewedWorldMapArea()
    {
        Widget mapList = client.getWidget(InterfaceID.Worldmap.MAPLIST_DISPLAY);
        Widget currentMap = mapList == null ? null : mapList.getChild(4);
        return currentMap == null ? WorldMapArea.ANY : WorldMapArea.fromName(currentMap.getText());
    }

    private WorldPoint getCurrentPlayerLocation()
    {
        if (client == null)
        {
            return null;
        }
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return null;
        }
        return client.isInInstancedRegion()
                ? WorldPoint.fromLocalInstance(client, local.getLocalLocation())
                : local.getWorldLocation();
    }

    private void setMarkerOnClientThread(WorldPoint target, String destinationLabel)
    {
        removeMarkerOnClientThread();
        if (worldMapPointManager == null || target == null)
        {
            return;
        }
        WorldPoint mapPoint = WorldPointMapper.getMapWorldPointFromRealWorldPoint(target).getWorldPoint();
        WorldMapPoint marker = new WorldMapPoint(mapPoint, ROUTE_MARKER_IMAGE);
        marker.setName(destinationLabel != null && !destinationLabel.isEmpty()
                ? destinationLabel
                : "Route Target");
        marker.setTarget(marker.getWorldPoint());
        marker.setJumpOnClick(true);
        routeMarker = marker;
        worldMapPointManager.add(marker);
    }

    private void removeMarkerOnClientThread()
    {
        WorldMapPoint existing = routeMarker;
        routeMarker = null;
        if (worldMapPointManager != null && existing != null)
        {
            worldMapPointManager.removeIf(p -> p == existing);
        }
    }

    private void sendChatMessage(String text)
    {
        if (client != null && client.getGameState() == GameState.LOGGED_IN)
        {
            client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "Route Pathfinder: " + text, "");
        }
    }

    private void addMenuEntry(MenuEntryAdded event, String option, String target, int position)
    {
        List<MenuEntry> entries = new LinkedList<>(Arrays.asList(client.getMenuEntries()));
        for (MenuEntry existing : entries)
        {
            if (option.equals(existing.getOption()) && target.equals(existing.getTarget()))
            {
                return;
            }
        }
        client.createMenuEntry(position)
                .setOption(option)
                .setTarget(target)
                .setParam0(event.getActionParam0())
                .setParam1(event.getActionParam1())
                .setIdentifier(event.getIdentifier())
                .setType(MenuAction.RUNELITE)
                .onClick(this::onMenuOptionClicked);
    }

    public WorldPoint calculateMapPoint(Point point)
    {
        WorldMap worldMap = client.getWorldMap();
        if (worldMap == null || point == null)
        {
            return null;
        }
        float zoom = worldMap.getWorldMapZoom();
        if (zoom <= 0f)
        {
            return null;
        }
        WorldPoint centerWorld = new WorldPoint(
                worldMap.getWorldMapPosition().getX(),
                worldMap.getWorldMapPosition().getY(),
                0);
        Point middle = mapWorldPointToGraphicsPoint(centerWorld);
        if (middle == null)
        {
            return null;
        }
        int dx = (int) ((point.getX() - middle.getX()) / zoom);
        int dy = (int) ((-(point.getY() - middle.getY())) / zoom);
        return centerWorld.dx(dx).dy(dy);
    }

    public Point mapWorldPointToGraphicsPoint(WorldPoint worldPoint)
    {
        WorldMap worldMap = client.getWorldMap();
        if (worldMap == null || worldPoint == null)
        {
            return null;
        }
        float pixelsPerTile = worldMap.getWorldMapZoom();
        if (pixelsPerTile <= 0f)
        {
            return null;
        }
        Widget map = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
        if (map == null)
        {
            return null;
        }
        Rectangle worldMapRect = map.getBounds();
        int widthInTiles = (int) Math.ceil(worldMapRect.getWidth() / pixelsPerTile);
        int heightInTiles = (int) Math.ceil(worldMapRect.getHeight() / pixelsPerTile);
        Point worldMapPosition = worldMap.getWorldMapPosition();

        int yTileMax = worldMapPosition.getY() - heightInTiles / 2;
        int yTileOffset = (yTileMax - worldPoint.getY() - 1) * -1;
        int xTileOffset = worldPoint.getX() + widthInTiles / 2 - worldMapPosition.getX();

        int xGraphDiff = (int) (xTileOffset * pixelsPerTile);
        int yGraphDiff = (int) (yTileOffset * pixelsPerTile);

        yGraphDiff -= pixelsPerTile - Math.ceil(pixelsPerTile / 2);
        xGraphDiff += pixelsPerTile - Math.ceil(pixelsPerTile / 2);

        yGraphDiff = worldMapRect.height - yGraphDiff;
        yGraphDiff += (int) worldMapRect.getY();
        xGraphDiff += (int) worldMapRect.getX();

        return new Point(xGraphDiff, yGraphDiff);
    }

    private Widget getMinimapDrawWidget()
    {
        if (client.isResized())
        {
            if (client.getVarbitValue(VarbitID.RESIZABLE_STONE_ARRANGEMENT) == 1)
            {
                return client.getWidget(InterfaceID.ToplevelPreEoc.MINIMAP);
            }
            return client.getWidget(InterfaceID.ToplevelOsrsStretch.MINIMAP);
        }
        return client.getWidget(InterfaceID.Toplevel.MINIMAP);
    }

    public Shape getMinimapClipArea()
    {
        Widget minimapWidget = getMinimapDrawWidget();
        if (minimapWidget == null || minimapWidget.isHidden())
        {
            return null;
        }
        Rectangle currentBounds = minimapWidget.getBounds();
        if (!minimapRectangle.equals(currentBounds))
        {
            minimapRectangle = new Rectangle(currentBounds);
            minimapClipFixed = null;
            minimapClipResizable = null;
            minimapSpriteFixed = null;
            minimapSpriteResizable = null;
        }

        if (client.isResized())
        {
            if (minimapClipResizable != null)
            {
                return minimapClipResizable;
            }
            if (minimapSpriteResizable == null)
            {
                minimapSpriteResizable = spriteManager.getSprite(SpriteID.RESIZEABLE_MODE_MINIMAP_ALPHA_MASK, 0);
            }
            if (minimapSpriteResizable != null)
            {
                minimapClipResizable = bufferedImageToPolygon(minimapSpriteResizable);
                return minimapClipResizable;
            }
            return new Ellipse2D.Double(currentBounds.getX(), currentBounds.getY(),
                    currentBounds.getWidth(), currentBounds.getHeight());
        }

        if (minimapClipFixed != null)
        {
            return minimapClipFixed;
        }
        if (minimapSpriteFixed == null)
        {
            minimapSpriteFixed = spriteManager.getSprite(SpriteID.FIXED_MODE_MINIMAP_ALPHA_MASK, 0);
        }
        if (minimapSpriteFixed != null)
        {
            minimapClipFixed = bufferedImageToPolygon(minimapSpriteFixed);
            return minimapClipFixed;
        }
        return new Ellipse2D.Double(currentBounds.getX(), currentBounds.getY(),
                currentBounds.getWidth(), currentBounds.getHeight());
    }

    private Polygon bufferedImageToPolygon(BufferedImage image)
    {
        Color outsideColour = null;
        Color previousColour;
        int width = image.getWidth();
        int height = image.getHeight();
        List<java.awt.Point> points = new ArrayList<>();
        for (int y = 0; y < height; y++)
        {
            previousColour = outsideColour;
            for (int x = 0; x < width; x++)
            {
                int rgb = image.getRGB(x, y);
                int a = (rgb & 0xff000000) >>> 24;
                int r = (rgb & 0x00ff0000) >> 16;
                int g = (rgb & 0x0000ff00) >> 8;
                int b = rgb & 0x000000ff;
                Color colour = new Color(r, g, b, a);
                if (x == 0 && y == 0)
                {
                    outsideColour = colour;
                    previousColour = colour;
                }
                if (!colour.equals(outsideColour) && previousColour.equals(outsideColour))
                {
                    points.add(new java.awt.Point(x, y));
                }
                if ((colour.equals(outsideColour) || x == width - 1) && !previousColour.equals(outsideColour))
                {
                    points.add(0, new java.awt.Point(x, y));
                }
                previousColour = colour;
            }
        }
        int offsetX = minimapRectangle.x;
        int offsetY = minimapRectangle.y;
        Polygon polygon = new Polygon();
        for (java.awt.Point point : points)
        {
            polygon.addPoint(point.x + offsetX, point.y + offsetY);
        }
        return polygon;
    }

    private static BufferedImage createMarkerImage()
    {
        BufferedImage img = new BufferedImage(18, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int[] xs = {9, 2, 16};
            int[] ys = {23, 11, 11};
            g.setColor(new Color(0, 140, 190));
            g.fillPolygon(xs, ys, 3);
            g.setColor(new Color(0, 210, 255));
            g.fillOval(2, 1, 14, 14);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1.5f));
            g.drawOval(2, 1, 14, 14);
            g.fillOval(6, 5, 6, 6);
        }
        finally
        {
            g.dispose();
        }
        return img;
    }
}
