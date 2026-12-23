package net.runelite.client.plugins.microbot.sailinghelper;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.boat.data.LedgerID;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingFlashOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingHudOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingSceneOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingWidgetOverlay;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.Rectangle;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Interactive helper plugin guiding the fastest 1-62 Sailing leveling route with:
 * - Phase 1-5 HUD progression, checklist, warnings, and XP/hr tracker
 * - Barracuda Trial 3D course lines, rum/toad boat & pillar highlights, Wind Mote hotspots
 * - Notice Board 2x Retrieval highlights, nearby Sea Charting beacons, Large Shipwreck areas
 * - 1-click Bank & Grand Exchange supply filters
 * - Opt-in, client-thread-safe Auto-Trim Sails, Auto-Release Wind Mote, and Menu Entry Swaps
 */
@Slf4j
@PluginDescriptor(
        name = "Sailing 1-62 Helper",
        description = "Interactive 1-62 Sailing route helper with trial lines, charting beacons, Bank/GE filters, and sail/mote micro-assists",
        tags = {"user", "sailing", "barracuda", "trials", "courier", "charting", "helper", "microbot"},
        enabledByDefault = false
)
public class SailingHelperPlugin extends Plugin
{
    public static final int WIND_MOTE_ACTIVE_SPRITE_ID = SpriteID.IconSailingFacilities24x24._7;
    private static final int TRIM_EXPIRY_TICKS = 22;
    private static final int TRIM_DEBOUNCE_TICKS = 2;
    private static final int WIND_MOTE_DEBOUNCE_TICKS = 5;
    private static final int WIND_MOTE_ALWAYS_COOLDOWN_TICKS = 8;
    private static final long ALERT_COOLDOWN_MS = 3500L;

    private static final Set<Integer> ALL_SAIL_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_WOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_OAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_TEAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_MAHOGANY,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_CAMPHOR,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_IRONWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_ROSEWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_WOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_OAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_TEAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_MAHOGANY,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_CAMPHOR,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_IRONWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_ROSEWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_WOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_OAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_TEAK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_MAHOGANY,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_CAMPHOR,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_IRONWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_ROSEWOOD,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_FREMENNIK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_1X3_GHOST,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_FREMENNIK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_2X5_GHOST,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_FREMENNIK,
            ObjectID1.SAILING_BOAT_SAIL_KANDARIN_3X8_GHOST,
            ObjectID1.SAILING_BOAT_SAILS_COLOSSAL_REGULAR,
            ObjectID1.SAILING_BOAT_SAILS_INTRO,
            ObjectID1.SAILING_BOAT_SAILS_GRAVEYARD,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_PIRATE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_CANVAS,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_COTTON,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_BLACK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_YELLOW,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_PURPLE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_GREEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_BLUE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_PINK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_RED,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_LINEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_CANVAS,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_COTTON,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_BLACK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_YELLOW,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_PURPLE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_GREEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_BLUE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_PINK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_2X5_RED,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_LINEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_CANVAS,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_COTTON,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_BLACK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_YELLOW,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_PURPLE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_GREEN,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_BLUE,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_PINK,
            ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_RED
    );

    private static final Set<Integer> WIND_CATCHER_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.SAILING_WIND_CATCHER_ACTIVATED,
            ObjectID1.SAILING_WIND_CATCHER_DEACTIVATED,
            ObjectID1.SAILING_GALE_CATCHER_ACTIVATED,
            ObjectID1.SAILING_GALE_CATCHER_DEACTIVATED
    );

    private static final Set<Integer> KEG_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.SAILING_KEG_EMPTY,
            ObjectID1.SAILING_KEG_GROG,
            ObjectID1.SAILING_KEG_CIDER,
            ObjectID1.SAILING_KEG_WHIRLPOOL_SURPRISE,
            ObjectID1.SAILING_KEG_KRAKEN_INK_STOUT,
            ObjectID1.SAILING_KEG_PERILDANCE_BITTER,
            ObjectID1.SAILING_KEG_TRAWLERS_TRUST,
            ObjectID1.SAILING_KEG_HORIZONS_LURE
    );

    private static final Set<Integer> TRACKED_NPC_IDS = ImmutableSet.of(
            NpcID.SAILING_INTRO_WILL_SARIM,
            NpcID.SAILING_INTRO_WILL_BOAT,
            NpcID.SAILING_INTRO_WILL_VIS,
            NpcID.SAILING_INTRO_ANNE_SARIM,
            NpcID.SAILING_INTRO_ANNE_BOAT,
            NpcID.SAILING_INTRO_ANNE_VIS,
            NpcID.JUNIOR_JIM,
            NpcID.JUNIOR_JIM_SHIPYARD,
            NpcID.JUNIOR_JIM_1OP,
            NpcID.JUNIOR_JIM_4OPS,
            NpcID.STEVE_BEANIE,
            NpcID.STEVE_BEANIE_1OP,
            NpcID.STEVE_BEANIE_2OPS,
            NpcID.SAILING_BT_TRIAL_MASTER_1_PARENT,
            NpcID.SAILING_BT_TRIAL_MASTER_1_1OP,
            NpcID.SAILING_BT_TRIAL_MASTER_1_3OP,
            NpcID.SAILING_BT_TRIAL_MASTER_2_PARENT,
            NpcID.SAILING_BT_TRIAL_MASTER_2_1OP,
            NpcID.SAILING_BT_TRIAL_MASTER_2_3OP,
            NpcID.SAILING_SHIPWRIGHT_CORSAIR_COVE
    );

    private static final Set<Integer> LEDGER_OBJECT_IDS = buildLedgerIdSet();

    private static Set<Integer> buildLedgerIdSet()
    {
        Set<Integer> ids = new HashSet<>();
        for (PortLocation port : PortLocation.values())
        {
            if (port == PortLocation.EMPTY)
            {
                continue;
            }
            Integer id = LedgerID.getObjectIdByName(port.getName());
            if (id != null)
            {
                ids.add(id);
            }
        }
        ids.add(ObjectID1.DOCK_LOADING_BAY_LEDGER_TABLE);
        ids.add(ObjectID1.DOCK_LOADING_BAY_LEDGER_TABLE_WITHDRAW);
        ids.add(ObjectID1.DOCK_LOADING_BAY_LEDGER_TABLE_DEPOSIT);
        return Collections.unmodifiableSet(ids);
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ItemManager itemManager;

    @Inject
    private SailingHelperConfig config;

    @Inject
    private SailingBankInterface bankInterface;

    @Inject
    private SailingGrandExchangeInterface geInterface;

    @Inject
    private SailingHudOverlay hudOverlay;

    @Inject
    private SailingSceneOverlay sceneOverlay;

    @Inject
    private SailingWidgetOverlay widgetOverlay;

    @Inject
    private SailingFlashOverlay flashOverlay;

    private BiConsumer<NewMenuEntry, Rectangle> invokeAction = Microbot::doInvokeQuick;

    @Getter
    private SailingSnapshot currentSnapshot = SailingSnapshot.builder()
            .sailingLevel(1)
            .boostedSailingLevel(1)
            .constructionLevel(1)
            .build();

    @Getter
    private SailingRouteSolver.RouteAdvice currentAdvice = SailingRouteSolver.evaluate(currentSnapshot, null);

    @Getter
    private List<SailingCourierAdvisor.ActiveCourierTask> activeCourierTasks = Collections.emptyList();

    @Getter
    private List<SailingChartingCatalog.ChartingSpot> activeChartingSpots = Collections.emptyList();

    @Getter
    private List<String> missingSupplyLines = Collections.emptyList();

    @Getter
    private Set<Integer> cachedInventoryItemIds = Collections.emptySet();

    @Getter
    private final SailingTrialTracker trialTracker = new SailingTrialTracker();

    @Getter
    private boolean needsSailTrim = false;

    @Getter
    private GameObject sailGameObject;

    @Getter
    private GameObject helmGameObject;

    @Getter
    private GameObject windCatcherObject;

    @Getter
    private GameObject kegObject;

    @Getter
    private GameObject rumNorthBoat;

    @Getter
    private GameObject rumSouthBoat;

    @Getter
    private GameObject toadSupplyBoat;

    @Getter
    private final Map<Integer, List<GameObject>> toadFlagObjects = new HashMap<>();

    @Getter
    private final List<GameObject> largeShipwrecks = new ArrayList<>();

    @Getter
    private final List<GameObject> largeShipwreckStumps = new ArrayList<>();

    @Getter
    private final List<GameObject> schematicsObjects = new ArrayList<>();

    @Getter
    private final List<GameObject> workbenchObjects = new ArrayList<>();

    @Getter
    private final Map<Integer, GameObject> noticeBoardsById = new HashMap<>();

    @Getter
    private final List<GameObject> ledgerTables = new ArrayList<>();

    @Getter
    private final Map<Integer, GameObject> gangplanksById = new HashMap<>();

    @Getter
    private final List<NPC> trackedNpcs = new ArrayList<>();

    private final List<NPC> jubblyBirds = new ArrayList<>();

    @Getter
    private final SailingJubblyJiveAutoClicker jubblyAutoClicker = new SailingJubblyJiveAutoClicker();

    @Getter
    private SailingJubblyJiveAutoClicker.TargetDecision lastInRangeJubblyTarget;
    private int lastJubblyDispatchTick = -100;

    @Getter
    private List<SailingJubblyJiveAutoClicker.PillarCandidate> cachedEligibleJubblyPillars = Collections.emptyList();
    @Getter
    private boolean cachedToadSupplyClickable = false;
    @Getter
    private SailingJubblyJiveAutoClicker.ObjectCenter cachedToadSupplyCenter;

    private final List<TileObject> dockBuoyObjects = new ArrayList<>();
    private final List<TileObject> dockAnchorObjects = new ArrayList<>();
    @Getter
    private List<SailingDockZoneDetector.DockZone> cachedDockZones = Collections.emptyList();
    private boolean dockZonesDirty = false;
    private final SailingDockZoneDetector.DockStopStateMachine dockStopStateMachine =
            new SailingDockZoneDetector.DockStopStateMachine();

    private final List<TileObject> fetidPoolObjects = new ArrayList<>();
    @Getter
    private List<SailingFetidPoolDetector.FetidPoolZone> cachedFetidPoolZones = Collections.emptyList();
    private boolean fetidPoolsDirty = false;
    @Getter
    private SailingFetidPoolDetector.FetidPoolZone imminentFetidPool;
    private WorldPoint lastBoatPosition;
    private final SailingWindMoteController windMoteController = new SailingWindMoteController();

    @Getter
    private Instant sessionStartTime;

    @Getter
    private int sessionStartXp = -1;

    @Getter
    private int sessionXpGained = 0;

    private SailingBoatStateReader.QuestProgress cachedQuestProgress;
    private boolean questDirty = true;
    private boolean latchedWindCatcher = false;
    private boolean latchedWhirlpoolKeg = false;
    private SailingRouteStep lastStep;
    private int totalTicks = 0;
    private int trimRequestedTick = -100;
    private int lastTrimDispatchTick = -100;
    private long lastAlertMillis = 0L;

    // Package-private test seams
    void setInvokeActionForTest(BiConsumer<NewMenuEntry, Rectangle> invokeAction)
    {
        if (invokeAction != null)
        {
            this.invokeAction = invokeAction;
        }
    }

    void setSnapshotForTest(SailingSnapshot snapshot)
    {
        this.currentSnapshot = snapshot;
        this.currentAdvice = SailingRouteSolver.evaluate(snapshot, config);
        if (bankInterface != null)
        {
            bankInterface.updateContext(snapshot, currentAdvice.getStep());
        }
        if (geInterface != null)
        {
            geInterface.updateContext(snapshot, currentAdvice.getStep());
        }
    }

    void setNeedsSailTrimForTest(boolean needsSailTrim)
    {
        this.needsSailTrim = needsSailTrim;
        this.trimRequestedTick = needsSailTrim ? totalTicks : -100;
    }

    void advanceTicksForTest(int ticks)
    {
        this.totalTicks += ticks;
    }

    SailingDockZoneDetector.DockStopStateMachine getDockStopStateMachineForTest()
    {
        return dockStopStateMachine;
    }

    SailingWindMoteController getWindMoteControllerForTest()
    {
        return windMoteController;
    }

    public boolean isSpeedBoostActive()
    {
        int serverTicks = currentSnapshot != null ? currentSnapshot.getSpeedBoostTicksRemaining() : 0;
        return windMoteController.isSpeedBoostActive(totalTicks, serverTicks);
    }

    @Provides
    SailingHelperConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(SailingHelperConfig.class);
    }

    @Override
    protected void startUp()
    {
        resetRuntimeState();

        if (overlayManager != null)
        {
            overlayManager.add(hudOverlay);
            overlayManager.add(sceneOverlay);
            overlayManager.add(widgetOverlay);
            overlayManager.add(flashOverlay);
        }

        if (clientThread != null)
        {
            clientThread.invokeLater(() ->
            {
                refreshStateOnClientThread(true);
                scanTopLevelSceneObjects();
                if (bankInterface != null && bankInterface.isBankOpen())
                {
                    bankInterface.init();
                }
                if (geInterface != null && geInterface.isAtGrandExchange())
                {
                    geInterface.init();
                }
            });
        }
    }

    @Override
    protected void shutDown()
    {
        if (overlayManager != null)
        {
            overlayManager.remove(hudOverlay);
            overlayManager.remove(sceneOverlay);
            overlayManager.remove(widgetOverlay);
            overlayManager.remove(flashOverlay);
        }

        if (clientThread != null)
        {
            clientThread.invokeLater(() ->
            {
                if (bankInterface != null)
                {
                    bankInterface.destroy();
                }
                if (geInterface != null)
                {
                    geInterface.destroy();
                }
                if (client != null)
                {
                    client.clearHintArrow();
                }
            });
        }

        resetRuntimeState();
    }

    private void resetRuntimeState()
    {
        totalTicks = 0;
        needsSailTrim = false;
        trimRequestedTick = -100;
        lastTrimDispatchTick = -100;
        lastStep = null;
        questDirty = true;
        cachedQuestProgress = null;
        latchedWindCatcher = false;
        latchedWhirlpoolKeg = false;
        sessionStartTime = null;
        sessionStartXp = -1;
        sessionXpGained = 0;
        activeCourierTasks = Collections.emptyList();
        activeChartingSpots = Collections.emptyList();
        missingSupplyLines = Collections.emptyList();
        cachedInventoryItemIds = Collections.emptySet();
        trialTracker.reset();
        dockStopStateMachine.reset();
        windMoteController.reset();
        jubblyAutoClicker.reset();
        clearJubblyOverlayCache();
        lastBoatPosition = null;
        clearAllSceneCaches();
    }

    private void clearAllSceneCaches()
    {
        sailGameObject = null;
        helmGameObject = null;
        windCatcherObject = null;
        kegObject = null;
        clearOverworldSceneCaches();
    }

    private void clearOverworldSceneCaches()
    {
        rumNorthBoat = null;
        rumSouthBoat = null;
        toadSupplyBoat = null;
        toadFlagObjects.clear();
        largeShipwrecks.clear();
        largeShipwreckStumps.clear();
        schematicsObjects.clear();
        workbenchObjects.clear();
        noticeBoardsById.clear();
        ledgerTables.clear();
        gangplanksById.clear();
        trackedNpcs.clear();
        jubblyBirds.clear();
        clearJubblyOverlayCache();
        dockBuoyObjects.clear();
        dockAnchorObjects.clear();
        cachedDockZones = Collections.emptyList();
        dockZonesDirty = false;
        fetidPoolObjects.clear();
        cachedFetidPoolZones = Collections.emptyList();
        fetidPoolsDirty = false;
        imminentFetidPool = null;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOADING)
        {
            // Keep boat sub-WorldView facilities and sail trim state across overworld chunk loads.
            lastBoatPosition = null;
            clearOverworldSceneCaches();
        }
        else if (event.getGameState() == GameState.LOGIN_SCREEN)
        {
            resetRuntimeState();
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        questDirty = true;
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getType() != ChatMessageType.GAMEMESSAGE
                && event.getType() != ChatMessageType.SPAM
                && event.getType() != ChatMessageType.ENGINE)
        {
            return;
        }
        String msg = Text.removeTags(event.getMessage()).toLowerCase(Locale.ROOT);
        if (msg.contains("you feel a gust of wind"))
        {
            needsSailTrim = true;
            trimRequestedTick = totalTicks;
            if (config != null && !config.autoTrimSails() && config.enableSoundAlerts())
            {
                triggerDebouncedSound();
            }
        }
        else if (msg.contains("you trim the sails"))
        {
            needsSailTrim = false;
            if (!msg.contains("storing"))
            {
                windMoteController.onSpeedBoostConfirmed(totalTicks, SailingWindMoteController.SPEED_BOOST_PROTECT_TICKS);
            }
        }
        else if (msg.contains("the wind dies down")
                || msg.contains("your sails are already trimmed"))
        {
            needsSailTrim = false;
        }
        else if (msg.contains("you release the wind mote")
                || msg.contains("protects the boat from the fetid"))
        {
            windMoteController.onSpeedBoostConfirmed(totalTicks, SailingWindMoteController.SPEED_BOOST_PROTECT_TICKS);
        }
        else if (msg.contains("balloon toads. time to lure"))
        {
            jubblyAutoClicker.onToadsCollectedChat(totalTicks);
        }
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (config == null || !config.enableMenuSwaps() || client == null)
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        SailingRouteStep step = currentAdvice != null ? currentAdvice.getStep() : null;
        SailingMenuSwapper.swapIfApplicable(
                client.getMenu(),
                step,
                needsSailTrim,
                currentSnapshot != null && currentSnapshot.getWindCharges() > 0
        );
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        totalTicks++;
        if (needsSailTrim && (totalTicks - trimRequestedTick > TRIM_EXPIRY_TICKS))
        {
            needsSailTrim = false;
        }

        boolean refreshQuests = questDirty || totalTicks % 5 == 0;
        refreshStateOnClientThread(refreshQuests);

        if (!currentSnapshot.isBoardedBoat())
        {
            needsSailTrim = false;
            windMoteController.reset();
            imminentFetidPool = null;
            lastBoatPosition = null;
        }

        WorldPoint boatPos = resolvePlayerWorldPoint();
        trialTracker.setJubblyLap2SupplyShortcut(config != null && config.jubblyLap2SupplyShortcut());
        trialTracker.update(client, boatPos, currentSnapshot.isInTrial());
        windMoteController.observeCharges(currentSnapshot.getWindCharges(), totalTicks);
        imminentFetidPool = currentSnapshot.isBoardedBoat()
                ? findUpcomingFetidPool(boatPos)
                : null;

        if (currentAdvice != null && lastStep != null && lastStep != currentAdvice.getStep())
        {
            if (config != null && config.enableSoundAlerts())
            {
                triggerDebouncedSound();
            }
        }
        lastStep = currentAdvice != null ? currentAdvice.getStep() : null;

        WorldPoint playerMainPos = resolvePlayerMainWorldPoint();
        if (!tryAutoStopNavigatingAtDock(boatPos))
        {
            if (!tryAutoClickJubblyFlagsAndToads(playerMainPos))
            {
                if (!tryAutoTrimSails())
                {
                    tryAutoReleaseWindMote(boatPos);
                }
            }
        }
        else
        {
            lastInRangeJubblyTarget = null;
        }
        lastBoatPosition = currentSnapshot.isBoardedBoat() ? boatPos : null;
    }

    private void refreshStateOnClientThread(boolean refreshQuests)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        if (refreshQuests || cachedQuestProgress == null)
        {
            cachedQuestProgress = SailingBoatStateReader.readQuestProgress(client);
            questDirty = false;
        }

        refreshLocalBoatFacilities();

        if (windCatcherObject != null)
        {
            latchedWindCatcher = true;
        }
        if (kegObject != null && kegObject.getId() == ObjectID1.SAILING_KEG_WHIRLPOOL_SURPRISE)
        {
            latchedWhirlpoolKeg = true;
        }

        currentSnapshot = SailingBoatStateReader.readSnapshot(
                client,
                cachedQuestProgress,
                latchedWindCatcher,
                latchedWhirlpoolKeg
        );
        currentAdvice = SailingRouteSolver.evaluate(currentSnapshot, config);

        if (sessionStartTime == null)
        {
            sessionStartTime = Instant.now();
            sessionStartXp = currentSnapshot.getSailingXp();
        }
        sessionXpGained = Math.max(0, currentSnapshot.getSailingXp() - sessionStartXp);

        activeCourierTasks = SailingCourierAdvisor.readActiveTasks(client);
        activeChartingSpots = SailingChartingCatalog.getActiveUncompletedSpots(
                client,
                currentSnapshot.getSailingLevel(),
                currentSnapshot.isPryingTimesDone(),
                currentSnapshot.isCurrentAffairsDone()
        );
        missingSupplyLines = SailingSupplyCalculator.getMissingSupplyLines(
                client,
                itemManager,
                currentSnapshot,
                currentAdvice.getStep(),
                config
        );
        refreshCachedInventoryIds();

        if (bankInterface != null)
        {
            bankInterface.updateContext(currentSnapshot, currentAdvice.getStep());
        }
        if (geInterface != null)
        {
            geInterface.updateContext(currentSnapshot, currentAdvice.getStep());
        }
    }

    private void refreshCachedInventoryIds()
    {
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null || inv.getItems() == null)
        {
            cachedInventoryItemIds = Collections.emptySet();
            return;
        }
        Set<Integer> ids = new HashSet<>();
        for (Item item : inv.getItems())
        {
            if (item != null && item.getId() > 0 && item.getQuantity() > 0)
            {
                ids.add(item.getId());
            }
        }
        cachedInventoryItemIds = Collections.unmodifiableSet(ids);
    }

    /**
     * Client-thread-safe Sail Trim micro-assist via {@code Microbot::doInvokeQuick}.
     * Leaves {@code needsSailTrim} active until server confirmation, disembark, or expiry so
     * missed or human-interrupted clicks retry cleanly after {@link #TRIM_DEBOUNCE_TICKS}.
     */
    boolean tryAutoTrimSails()
    {
        if (client == null || config == null || !config.autoTrimSails())
        {
            return false;
        }
        if (!needsSailTrim || !currentSnapshot.isBoardedBoat() || isBlockingUiOpen())
        {
            return false;
        }
        if (totalTicks - lastTrimDispatchTick < TRIM_DEBOUNCE_TICKS)
        {
            return false;
        }

        GameObject sail = resolveLocalBoatSail();
        if (sail != null && invokeGameObjectAction(sail, "trim"))
        {
            lastTrimDispatchTick = totalTicks;
            return true;
        }

        if (invokeFacilityRowAction("trim"))
        {
            lastTrimDispatchTick = totalTicks;
            return true;
        }

        return false;
    }

    /**
     * Pure Wind Mote release decision helper for unit testing and runtime gating.
     */
    public static boolean shouldAutoReleaseWindMote(
            SailingSnapshot snapshot,
            SailingHelperConfig.WindMoteMode mode,
            boolean nearTrialHotspot,
            int currentTick,
            int lastReleaseTick)
    {
        return shouldAutoReleaseWindMote(snapshot, mode, false, false, nearTrialHotspot, currentTick, lastReleaseTick);
    }

    public static boolean shouldAutoReleaseWindMote(
            SailingSnapshot snapshot,
            SailingHelperConfig.WindMoteMode mode,
            boolean inTrial,
            boolean approachingFetidPool,
            boolean nearTrialHotspot,
            int currentTick,
            int lastReleaseTick)
    {
        if (snapshot == null || mode == null)
        {
            return false;
        }
        if (!snapshot.isBoardedBoat() || !snapshot.isMovingForward() || snapshot.getWindCharges() <= 0)
        {
            return false;
        }
        if (currentTick - lastReleaseTick < WIND_MOTE_DEBOUNCE_TICKS)
        {
            return false;
        }
        switch (mode)
        {
            case FETID_POOLS_ONLY:
                return inTrial && approachingFetidPool;
            case FETID_POOLS_AND_HOTSPOTS:
                return inTrial && (approachingFetidPool || nearTrialHotspot);
            case TRIAL_HOTSPOTS_ONLY:
                return inTrial && nearTrialHotspot;
            case TRIAL_HOTSPOTS_AND_FULL:
                return nearTrialHotspot
                        || (snapshot.getMaxWindCharges() > 0 && snapshot.getWindCharges() >= snapshot.getMaxWindCharges());
            case ALWAYS_WHEN_MOVING:
                return currentTick - lastReleaseTick >= WIND_MOTE_ALWAYS_COOLDOWN_TICKS;
            default:
                return false;
        }
    }

    boolean tryAutoReleaseWindMote(WorldPoint boatPos)
    {
        if (client == null || config == null || currentSnapshot == null)
        {
            return false;
        }
        windMoteController.observeCharges(currentSnapshot.getWindCharges(), totalTicks);
        imminentFetidPool = currentSnapshot.isBoardedBoat()
                ? findUpcomingFetidPool(boatPos)
                : null;
        if (!config.autoReleaseWindMote() || isBlockingUiOpen())
        {
            return false;
        }
        boolean inTrial = currentSnapshot.isInTrial();
        boolean nearHotspot = trialTracker.isNearWindMoteHotspot(boatPos);
        boolean inFinalSprint = trialTracker.isInFinalSprintBoostZone();
        if (!windMoteController.shouldRelease(
                currentSnapshot,
                config.windMoteMode(),
                inTrial,
                imminentFetidPool != null,
                nearHotspot,
                inFinalSprint,
                totalTicks))
        {
            return false;
        }

        if (dispatchWindMoteRelease(windMoteController.getDispatchPreferenceOffset()))
        {
            windMoteController.markDispatched(totalTicks, currentSnapshot.getWindCharges());
            return true;
        }
        return false;
    }

    private SailingFetidPoolDetector.FetidPoolZone findUpcomingFetidPool(WorldPoint boatPos)
    {
        int lookahead = config != null
                ? config.fetidPoolLookaheadTiles()
                : SailingFetidPoolDetector.DEFAULT_LOOKAHEAD_TILES;
        return SailingFetidPoolDetector.findUpcomingFetidPool(
                boatPos,
                resolveBoatOrientation(),
                resolveBoatTargetOrientation(),
                lastBoatPosition,
                getLiveFetidPoolZones(),
                lookahead,
                SailingFetidPoolDetector.DEFAULT_CORRIDOR_HALF_WIDTH
        );
    }

    private boolean dispatchWindMoteRelease(int preferenceOffset)
    {
        for (int k = 0; k < 3; k++)
        {
            int slot = (preferenceOffset + k) % 3;
            boolean dispatched;
            switch (slot)
            {
                case 0:
                    dispatched = invokeWindMoteOrb();
                    break;
                case 1:
                    dispatched = invokeWindCatcherGameObject();
                    break;
                case 2:
                default:
                    dispatched = invokeWindMoteFacilityWidget();
                    break;
            }
            if (dispatched)
            {
                return true;
            }
        }
        return false;
    }

    private boolean invokeWindMoteOrb()
    {
        if (client == null || safeVarbit(VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED) != 0)
        {
            return false;
        }
        if (tryInvokeWindOrbPair(InterfaceID.Orbs.SPECBUTTON, InterfaceID.Orbs.SPECENERGY_ICON))
        {
            return true;
        }
        return tryInvokeWindOrbPair(InterfaceID.OrbsNomap.SPECBUTTON, InterfaceID.OrbsNomap.SPECENERGY_ICON);
    }

    private boolean tryInvokeWindOrbPair(int buttonId, int iconId)
    {
        Widget orb = client.getWidget(buttonId);
        Widget icon = client.getWidget(iconId);
        int matchedIndex = SailingBoatStateReader.findWindMoteOrbActionIndex(orb, icon);
        if (matchedIndex < 0)
        {
            return false;
        }
        String[] actions = orb.getActions();
        if (actions == null || matchedIndex >= actions.length || actions[matchedIndex] == null)
        {
            return false;
        }
        String matchedOption = Text.removeTags(actions[matchedIndex]).trim();
        if (matchedOption.isEmpty())
        {
            return false;
        }
        NewMenuEntry entry = new NewMenuEntry()
                .option(matchedOption)
                .target("")
                .identifier(matchedIndex + 1)
                .type(MenuAction.CC_OP)
                .param0(-1)
                .param1(orb.getId() > 0 ? orb.getId() : buttonId)
                .itemId(-1);
        invokeAction.accept(entry, resolveSafeBounds(orb));
        return true;
    }

    private boolean invokeWindCatcherGameObject()
    {
        GameObject catcher = resolveLocalBoatWindCatcher();
        return catcher != null && invokeGameObjectAction(catcher, "release");
    }

    private int safeVarbit(int varbitId)
    {
        if (client == null)
        {
            return 0;
        }
        try
        {
            return client.getVarbitValue(varbitId);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }

    /**
     * Client-thread-safe micro-assist that clicks "Stop-navigating" on the helm once when
     * entering a port's dock buoys after sailing outside any dock zone.
     */
    boolean tryAutoStopNavigatingAtDock(WorldPoint boatPos)
    {
        if (client == null || config == null || boatPos == null || currentSnapshot == null)
        {
            return false;
        }
        boolean insideDock = SailingDockZoneDetector.isInsideAnyDockZone(boatPos, getLiveDockZones());
        boolean shouldStop = dockStopStateMachine.updateAndShouldStopNavigating(
                config.autoStopNavigatingInDock(),
                currentSnapshot.isBoardedBoat(),
                currentSnapshot.isNavigating(),
                currentSnapshot.isInTrial(),
                insideDock,
                totalTicks
        );
        if (!shouldStop || isBlockingUiOpen())
        {
            return false;
        }

        GameObject helm = resolveLocalBoatHelm();
        if (helm != null && invokeGameObjectAction(helm, "stop-navigating"))
        {
            dockStopStateMachine.markDispatched(totalTicks);
            return true;
        }
        if (invokeFacilityRowAction("stop-navigating"))
        {
            dockStopStateMachine.markDispatched(totalTicks);
            return true;
        }
        return false;
    }

    private boolean invokeFacilityRowAction(String actionSubstring)
    {
        Widget rows = client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        if (rows == null || rows.isHidden())
        {
            return false;
        }
        Widget[] children = rows.getDynamicChildren();
        if (children == null)
        {
            return false;
        }
        for (int i = 0; i < children.length; i++)
        {
            Widget child = children[i];
            if (child == null || child.isHidden())
            {
                continue;
            }
            String[] actions = child.getActions();
            if (actions == null)
            {
                continue;
            }
            for (int a = 0; a < actions.length; a++)
            {
                String act = actions[a];
                if (act != null && Text.removeTags(act).toLowerCase(Locale.ROOT).contains(actionSubstring))
                {
                    Rectangle bounds = resolveSafeBounds(child);
                    int param0 = child.getIndex() >= 0 ? child.getIndex() : i;
                    NewMenuEntry entry = new NewMenuEntry()
                            .option(Text.removeTags(act))
                            .target("")
                            .identifier(a + 1)
                            .type(MenuAction.CC_OP)
                            .param0(param0)
                            .param1(child.getId())
                            .itemId(-1);
                    invokeAction.accept(entry, bounds);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean invokeWindMoteFacilityWidget()
    {
        Widget rows = client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        if (rows == null || rows.isHidden())
        {
            return false;
        }
        Widget[] children = rows.getDynamicChildren();
        if (children == null)
        {
            return false;
        }
        for (int i = 0; i < children.length; i++)
        {
            Widget child = children[i];
            if (child == null || child.isHidden())
            {
                continue;
            }
            String[] actions = child.getActions();
            if (actions == null)
            {
                continue;
            }
            for (int a = 0; a < actions.length; a++)
            {
                String act = actions[a];
                if (act == null)
                {
                    continue;
                }
                String clean = Text.removeTags(act).trim();
                String lower = clean.toLowerCase(Locale.ROOT);
                if (!lower.contains("deactivate") && !lower.contains("disable")
                        && (lower.contains("release") || lower.contains("mote")))
                {
                    Rectangle bounds = resolveSafeBounds(child);
                    int param0 = child.getIndex() >= 0 ? child.getIndex() : i;
                    NewMenuEntry entry = new NewMenuEntry()
                            .option(clean)
                            .target("")
                            .identifier(a + 1)
                            .type(MenuAction.CC_OP)
                            .param0(param0)
                            .param1(child.getId())
                            .itemId(-1);
                    invokeAction.accept(entry, bounds);
                    return true;
                }
            }
        }
        return false;
    }

    private WorldView getLocalBoatWorldView()
    {
        if (client == null)
        {
            return null;
        }
        Player player = client.getLocalPlayer();
        if (player == null)
        {
            return null;
        }
        WorldView wv = player.getWorldView();
        return wv != null && !wv.isTopLevel() ? wv : null;
    }

    private ObjectComposition resolveObjectComposition(GameObject obj)
    {
        if (obj == null || client == null)
        {
            return null;
        }
        ObjectComposition comp = client.getObjectDefinition(obj.getId());
        if (comp != null && comp.getImpostorIds() != null)
        {
            try
            {
                ObjectComposition impostor = comp.getImpostor();
                if (impostor != null)
                {
                    comp = impostor;
                }
            }
            catch (RuntimeException ignored)
            {
            }
        }
        return comp;
    }

    private boolean isSailObject(GameObject obj)
    {
        if (obj == null)
        {
            return false;
        }
        if (ALL_SAIL_OBJECT_IDS.contains(obj.getId()))
        {
            return true;
        }
        ObjectComposition comp = resolveObjectComposition(obj);
        if (comp == null)
        {
            return false;
        }
        String name = comp.getName();
        if (name != null && name.toLowerCase(Locale.ROOT).contains("sail"))
        {
            return true;
        }
        String[] actions = comp.getActions();
        if (actions != null)
        {
            for (String act : actions)
            {
                if (act == null)
                {
                    continue;
                }
                String clean = Text.removeTags(act).toLowerCase(Locale.ROOT);
                if (clean.contains("trim") || clean.contains("set sails") || clean.contains("unset sails"))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isWindCatcherObject(GameObject obj)
    {
        if (obj == null)
        {
            return false;
        }
        if (WIND_CATCHER_OBJECT_IDS.contains(obj.getId()))
        {
            return true;
        }
        ObjectComposition comp = resolveObjectComposition(obj);
        if (comp == null)
        {
            return false;
        }
        String name = comp.getName();
        if (name != null)
        {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.contains("wind catcher") || lower.contains("gale catcher"))
            {
                return true;
            }
        }
        String[] actions = comp.getActions();
        if (actions != null)
        {
            for (String act : actions)
            {
                if (act != null)
                {
                    String lower = Text.removeTags(act).toLowerCase(Locale.ROOT);
                    if (lower.contains("release-mote") || lower.contains("release mote"))
                    {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isHelmObject(GameObject obj)
    {
        if (obj == null)
        {
            return false;
        }
        int id = obj.getId();
        if ((id >= ObjectID1.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD
                && id <= ObjectID1.SAILING_BOAT_STEERING_KANDARIN_3X8_CRYSTALLISED)
                || id == ObjectID.SAILING_BOAT_STEERING_KANDARIN_3X8_PIRATE
                || id == ObjectID1.SAILING_GRAVEYARD_HELM)
        {
            return true;
        }
        ObjectComposition comp = resolveObjectComposition(obj);
        if (comp == null)
        {
            return false;
        }
        String name = comp.getName();
        if (name != null && name.toLowerCase(Locale.ROOT).contains("helm"))
        {
            return true;
        }
        String[] actions = comp.getActions();
        if (actions != null)
        {
            for (String act : actions)
            {
                if (act == null)
                {
                    continue;
                }
                String clean = Text.removeTags(act).toLowerCase(Locale.ROOT);
                if (clean.contains("stop-navigating") || clean.contains("navigate"))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private void refreshLocalBoatFacilities()
    {
        WorldView boatWv = getLocalBoatWorldView();
        if (boatWv == null)
        {
            sailGameObject = null;
            helmGameObject = null;
            windCatcherObject = null;
            kegObject = null;
            return;
        }

        if (sailGameObject != null && sailGameObject.getWorldView() != boatWv)
        {
            sailGameObject = null;
        }
        if (helmGameObject != null && helmGameObject.getWorldView() != boatWv)
        {
            helmGameObject = null;
        }
        if (windCatcherObject != null && windCatcherObject.getWorldView() != boatWv)
        {
            windCatcherObject = null;
        }
        if (kegObject != null && kegObject.getWorldView() != boatWv)
        {
            kegObject = null;
        }

        if (sailGameObject != null && helmGameObject != null && windCatcherObject != null && kegObject != null)
        {
            return;
        }
        if (boatWv.getScene() == null)
        {
            return;
        }
        Tile[][][] allPlanes = boatWv.getScene().getTiles();
        int plane = boatWv.getPlane();
        if (allPlanes == null || plane < 0 || plane >= allPlanes.length || allPlanes[plane] == null)
        {
            return;
        }

        for (Tile[] col : allPlanes[plane])
        {
            if (col == null)
            {
                continue;
            }
            for (Tile tile : col)
            {
                if (tile == null || tile.getGameObjects() == null)
                {
                    continue;
                }
                for (GameObject obj : tile.getGameObjects())
                {
                    if (obj == null)
                    {
                        continue;
                    }
                    if (sailGameObject == null && isSailObject(obj))
                    {
                        sailGameObject = obj;
                    }
                    if (helmGameObject == null && isHelmObject(obj))
                    {
                        helmGameObject = obj;
                    }
                    if (windCatcherObject == null && isWindCatcherObject(obj))
                    {
                        windCatcherObject = obj;
                    }
                    if (kegObject == null && KEG_OBJECT_IDS.contains(obj.getId()))
                    {
                        kegObject = obj;
                    }
                    if (sailGameObject != null && helmGameObject != null && windCatcherObject != null && kegObject != null)
                    {
                        return;
                    }
                }
            }
        }
    }

    GameObject resolveLocalBoatSail()
    {
        WorldView boatWv = getLocalBoatWorldView();
        if (sailGameObject == null || (boatWv != null && sailGameObject.getWorldView() != boatWv))
        {
            refreshLocalBoatFacilities();
        }
        return sailGameObject;
    }

    GameObject resolveLocalBoatHelm()
    {
        WorldView boatWv = getLocalBoatWorldView();
        if (helmGameObject == null || (boatWv != null && helmGameObject.getWorldView() != boatWv))
        {
            refreshLocalBoatFacilities();
        }
        return helmGameObject;
    }

    GameObject resolveLocalBoatWindCatcher()
    {
        WorldView boatWv = getLocalBoatWorldView();
        if (windCatcherObject == null || (boatWv != null && windCatcherObject.getWorldView() != boatWv))
        {
            refreshLocalBoatFacilities();
        }
        return windCatcherObject;
    }

    private void clearJubblyOverlayCache()
    {
        lastInRangeJubblyTarget = null;
        lastJubblyDispatchTick = -100;
        cachedEligibleJubblyPillars = Collections.emptyList();
        cachedToadSupplyClickable = false;
        cachedToadSupplyCenter = null;
    }

    /**
     * Client-thread-safe micro-assist that auto-clicks the Toad Supply boat ({@code Collect-from})
     * and active eligible colored flag clickboxes ({@code Launch-toad-at}) during The Jubbly Jive.
     */
    boolean tryAutoClickJubblyFlagsAndToads(WorldPoint playerMainPos)
    {
        if (client == null || currentSnapshot == null)
        {
            clearJubblyOverlayCache();
            return false;
        }
        jubblyAutoClicker.syncTrialGeneration(trialTracker.getTrialResetGeneration());
        SailingTrialTracker.TrialState trial = trialTracker.getCurrentTrial();
        int masterState = safeVarbit(VarbitID.SAILING_BT_JUBBLY_JIVE_MASTER_STATE);
        if (!SailingJubblyJiveAutoClicker.isInJubblyJiveTrial(currentSnapshot, trial, masterState))
        {
            clearJubblyOverlayCache();
            jubblyAutoClicker.reset();
            return false;
        }

        int toadCount = trial != null ? trial.getToadCount() : 0;
        SailingTrialRoutes.TrialRank rank = trial != null ? trial.getRank() : null;
        jubblyAutoClicker.observeState(toadCount, totalTicks);

        GameObject supplyObj = toadSupplyBoat;
        ObjectComposition supplyImpostor = SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, supplyObj);
        boolean supplyClickable = SailingJubblyJiveAutoClicker.isToadSupplyClickable(supplyImpostor);
        SailingJubblyJiveAutoClicker.ObjectCenter supplyCenter =
                supplyObj != null ? SailingJubblyJiveAutoClicker.resolveObjectCenter(client, supplyObj) : null;

        List<SailingJubblyJiveAutoClicker.PillarCandidate> candidates = buildJubblyPillarCandidates();
        List<WorldPoint> birdLocations = resolveJubblyBirdLocations();

        // Cache per-tick state for SailingSceneOverlay so render() avoids repeated composition lookups.
        boolean inMarlinLap1Green = trialTracker.isInJubblyMarlinLap1Green();
        cachedToadSupplyClickable = supplyClickable && !jubblyAutoClicker.isToadSupplyOnConfirmedCooldown(totalTicks);
        cachedToadSupplyCenter = supplyCenter;
        List<SailingJubblyJiveAutoClicker.PillarCandidate> overlayEligible = new ArrayList<>();
        for (SailingJubblyJiveAutoClicker.PillarCandidate candidate : candidates)
        {
            if (candidate.isClickable()
                    && SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(candidate.getColor(), rank, inMarlinLap1Green)
                    && !jubblyAutoClicker.isPillarOnConfirmedCooldown(candidate.getColor(), totalTicks)
                    && candidate.getCenter() != null
                    && !SailingJubblyJiveAutoClicker.isBirdNearCenter(
                    candidate.getCenter(),
                    birdLocations,
                    SailingJubblyJiveAutoClicker.BIRD_OCCUPIED_RADIUS_TILES))
            {
                overlayEligible.add(candidate);
            }
        }
        cachedEligibleJubblyPillars = Collections.unmodifiableList(overlayEligible);

        if (config == null || !config.autoClickJubblyFlagsAndToads() || isBlockingUiOpen())
        {
            lastInRangeJubblyTarget = null;
            return false;
        }

        SailingJubblyJiveAutoClicker.TargetDecision decision = jubblyAutoClicker.selectTarget(
                playerMainPos,
                rank,
                toadCount,
                supplyObj,
                supplyCenter,
                supplyClickable,
                candidates,
                birdLocations,
                totalTicks,
                inMarlinLap1Green
        );

        if (decision == null)
        {
            if (totalTicks - lastJubblyDispatchTick >= SailingJubblyJiveAutoClicker.DISPATCH_RETRY_DEBOUNCE_TICKS)
            {
                lastInRangeJubblyTarget = null;
            }
            return false;
        }

        String fallbackAction = decision.getKind() == SailingJubblyJiveAutoClicker.TargetKind.THROW_TOAD ? "toad" : null;
        if (invokeLiveImpostorAction(decision.getTargetObject(), decision.getActionSubstring(), fallbackAction))
        {
            jubblyAutoClicker.markDispatched(decision, totalTicks);
            lastInRangeJubblyTarget = decision;
            lastJubblyDispatchTick = totalTicks;
            return true;
        }
        lastInRangeJubblyTarget = null;
        return false;
    }

    public boolean isToadSupplyClickable()
    {
        if (client == null || toadSupplyBoat == null)
        {
            return false;
        }
        ObjectComposition impostor = SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, toadSupplyBoat);
        return SailingJubblyJiveAutoClicker.isToadSupplyClickable(impostor);
    }

    public GameObject getJubblyClickboxObject(SailingTrialRoutes.ToadFlagColor color)
    {
        if (color == null)
        {
            return null;
        }
        return getFirstGameObject(toadFlagObjects.get(color.getClickboxParentId()));
    }

    public boolean isPillarClickboxEligibleAndActive(SailingTrialRoutes.ToadFlagColor color)
    {
        if (client == null || color == null)
        {
            return false;
        }
        SailingTrialTracker.TrialState trial = trialTracker.getCurrentTrial();
        SailingTrialRoutes.TrialRank rank = trial != null ? trial.getRank() : null;
        if (!SailingJubblyJiveAutoClicker.isColorEligibleForRouteStage(color, rank, trialTracker.isInJubblyMarlinLap1Green()))
        {
            return false;
        }
        GameObject clickbox = getFirstGameObject(toadFlagObjects.get(color.getClickboxParentId()));
        if (clickbox == null)
        {
            return false;
        }
        GameObject visualPillar = getFirstGameObject(toadFlagObjects.get(color.getPillarParentId()));
        ObjectComposition clickboxImpostor = SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, clickbox);
        ObjectComposition visualImpostor = visualPillar != null
                ? SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, visualPillar)
                : null;
        if (!SailingJubblyJiveAutoClicker.isPillarClickboxClickable(color, clickboxImpostor, visualImpostor))
        {
            return false;
        }
        SailingJubblyJiveAutoClicker.ObjectCenter center = SailingJubblyJiveAutoClicker.resolveObjectCenter(client, clickbox);
        if (center == null)
        {
            return false;
        }
        return !SailingJubblyJiveAutoClicker.isBirdNearCenter(
                center,
                resolveJubblyBirdLocations(),
                SailingJubblyJiveAutoClicker.BIRD_OCCUPIED_RADIUS_TILES
        );
    }

    private List<SailingJubblyJiveAutoClicker.PillarCandidate> buildJubblyPillarCandidates()
    {
        List<SailingJubblyJiveAutoClicker.PillarCandidate> result = new ArrayList<>();
        for (SailingTrialRoutes.ToadFlagColor color : SailingTrialRoutes.ToadFlagColor.values())
        {
            GameObject clickbox = getFirstGameObject(toadFlagObjects.get(color.getClickboxParentId()));
            if (clickbox == null)
            {
                continue;
            }
            GameObject visualPillar = getFirstGameObject(toadFlagObjects.get(color.getPillarParentId()));
            ObjectComposition clickboxImpostor = SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, clickbox);
            ObjectComposition visualImpostor = visualPillar != null
                    ? SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, visualPillar)
                    : null;
            boolean clickable = SailingJubblyJiveAutoClicker.isPillarClickboxClickable(color, clickboxImpostor, visualImpostor);
            SailingJubblyJiveAutoClicker.ObjectCenter center =
                    SailingJubblyJiveAutoClicker.resolveObjectCenter(client, clickbox);
            result.add(new SailingJubblyJiveAutoClicker.PillarCandidate(color, clickbox, center, clickable));
        }
        return result;
    }

    private List<WorldPoint> resolveJubblyBirdLocations()
    {
        if (jubblyBirds.isEmpty())
        {
            return Collections.emptyList();
        }
        List<WorldPoint> locations = new ArrayList<>(jubblyBirds.size());
        for (NPC bird : jubblyBirds)
        {
            if (bird == null)
            {
                continue;
            }
            WorldPoint wp = null;
            if (client != null && bird.getLocalLocation() != null)
            {
                try
                {
                    wp = WorldPoint.fromLocalInstance(client, bird.getLocalLocation());
                }
                catch (RuntimeException ignored)
                {
                }
            }
            if (wp == null)
            {
                wp = bird.getWorldLocation();
            }
            if (wp != null)
            {
                locations.add(wp);
            }
        }
        return locations;
    }

    private static GameObject getFirstGameObject(List<GameObject> list)
    {
        if (list == null || list.isEmpty())
        {
            return null;
        }
        return list.get(0);
    }

    private boolean invokeGameObjectAction(GameObject obj, String targetAction)
    {
        ObjectComposition comp = resolveObjectComposition(obj);
        return invokeWithComposition(obj, comp, targetAction);
    }

    private boolean invokeLiveImpostorAction(GameObject obj, String primaryAction, String fallbackAction)
    {
        ObjectComposition comp = SailingJubblyJiveAutoClicker.resolveLiveImpostor(client, obj);
        if (comp == null || comp.getActions() == null)
        {
            return false;
        }
        if (invokeWithComposition(obj, comp, primaryAction))
        {
            return true;
        }
        return fallbackAction != null && invokeWithComposition(obj, comp, fallbackAction);
    }

    private boolean invokeWithComposition(GameObject obj, ObjectComposition comp, String targetAction)
    {
        if (obj == null || client == null || comp == null || comp.getActions() == null || targetAction == null)
        {
            return false;
        }

        MenuAction[] opTypes = {
                MenuAction.GAME_OBJECT_FIRST_OPTION,
                MenuAction.GAME_OBJECT_SECOND_OPTION,
                MenuAction.GAME_OBJECT_THIRD_OPTION,
                MenuAction.GAME_OBJECT_FOURTH_OPTION,
                MenuAction.GAME_OBJECT_FIFTH_OPTION
        };

        String[] actions = comp.getActions();
        for (int i = 0; i < actions.length && i < opTypes.length; i++)
        {
            String act = actions[i];
            if (act != null && Text.removeTags(act).toLowerCase(Locale.ROOT).contains(targetAction))
            {
                int param0;
                int param1;
                if (obj.getSceneMinLocation() != null)
                {
                    param0 = obj.getSceneMinLocation().getX();
                    param1 = obj.getSceneMinLocation().getY();
                }
                else if (obj.getLocalLocation() != null)
                {
                    param0 = obj.getLocalLocation().getSceneX();
                    param1 = obj.getLocalLocation().getSceneY();
                }
                else
                {
                    return false;
                }
                int worldViewId = obj.getWorldView() != null ? obj.getWorldView().getId() : WorldView.TOPLEVEL;
                NewMenuEntry entry = new NewMenuEntry()
                        .option(Text.removeTags(act))
                        .target(comp.getName() != null ? comp.getName() : "")
                        .identifier(obj.getId())
                        .type(opTypes[i])
                        .param0(param0)
                        .param1(param1)
                        .itemId(-1)
                        .gameObject(obj)
                        .worldViewId(worldViewId);
                Rectangle bounds = defaultBounds();
                invokeAction.accept(entry, bounds);
                return true;
            }
        }
        return false;
    }

    private Rectangle resolveSafeBounds(Widget widget)
    {
        if (widget != null && !widget.isHidden())
        {
            Rectangle bounds = widget.getBounds();
            if (bounds != null && bounds.width > 0 && bounds.height > 0)
            {
                return bounds;
            }
        }
        return defaultBounds();
    }

    private Rectangle defaultBounds()
    {
        try
        {
            return Rs2UiHelper.getDefaultRectangle();
        }
        catch (RuntimeException ex)
        {
            return new Rectangle(1, 1, 1, 1);
        }
    }

    private boolean isBlockingUiOpen()
    {
        if (client == null)
        {
            return true;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return true;
        }
        return bankInterface != null && bankInterface.isBankOpen();
    }

    private void triggerDebouncedSound()
    {
        long now = System.currentTimeMillis();
        if (now - lastAlertMillis < ALERT_COOLDOWN_MS)
        {
            return;
        }
        lastAlertMillis = now;
        int vol = config != null ? config.alertVolume() : 70;
        Rs2SoundAlert.triggerAlert(vol);
    }

    private WorldPoint safeFromLocalInstance(LocalPoint local)
    {
        if (client == null || local == null)
        {
            return null;
        }
        try
        {
            if (client.getWorldView(local.getWorldView()) == null)
            {
                return null;
            }
            return WorldPoint.fromLocalInstance(client, local);
        }
        catch (RuntimeException ex)
        {
            return null;
        }
    }

    public WorldPoint resolvePlayerWorldPoint()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return null;
        }
        Player player = client.getLocalPlayer();
        WorldView wv = player.getWorldView();
        WorldView top = client.getTopLevelWorldView();
        if (wv != null && !wv.isTopLevel() && top != null && top.worldEntities() != null)
        {
            WorldEntity boat = top.worldEntities().byIndex(wv.getId());
            LocalPoint boatLocal = boat != null ? boat.getLocalLocation() : null;
            if (boatLocal != null)
            {
                WorldPoint boatWp = safeFromLocalInstance(boatLocal);
                if (boatWp != null)
                {
                    return boatWp;
                }
            }
        }
        return safeFromLocalInstance(player.getLocalLocation());
    }

    /**
     * Resolves the player's own main-world tile (helm position while aboard a boat sub-WorldView),
     * falling back to boat center if {@link WorldEntity#transformToMainWorld(LocalPoint)} is unavailable.
     */
    public WorldPoint resolvePlayerMainWorldPoint()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return null;
        }
        Player player = client.getLocalPlayer();
        WorldView wv = player.getWorldView();
        WorldView top = client.getTopLevelWorldView();
        if (wv != null && !wv.isTopLevel() && top != null && top.worldEntities() != null)
        {
            WorldEntity boat = top.worldEntities().byIndex(wv.getId());
            if (boat != null)
            {
                LocalPoint playerLocal = player.getLocalLocation();
                if (playerLocal != null)
                {
                    try
                    {
                        LocalPoint mainLocal = boat.transformToMainWorld(playerLocal);
                        WorldPoint mainWp = safeFromLocalInstance(mainLocal);
                        if (mainWp != null)
                        {
                            return mainWp;
                        }
                    }
                    catch (RuntimeException ignored)
                    {
                    }
                }
                LocalPoint boatLocal = boat.getLocalLocation();
                WorldPoint boatWp = safeFromLocalInstance(boatLocal);
                if (boatWp != null)
                {
                    return boatWp;
                }
            }
        }
        return safeFromLocalInstance(player.getLocalLocation());
    }

    int resolveBoatOrientation()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return -1;
        }
        Player player = client.getLocalPlayer();
        WorldView wv = player.getWorldView();
        WorldView top = client.getTopLevelWorldView();
        if (wv != null && !wv.isTopLevel() && top != null)
        {
            WorldEntity boat = top.worldEntities().byIndex(wv.getId());
            if (boat != null)
            {
                return boat.getOrientation();
            }
        }
        return -1;
    }

    int resolveBoatTargetOrientation()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return -1;
        }
        Player player = client.getLocalPlayer();
        WorldView wv = player.getWorldView();
        WorldView top = client.getTopLevelWorldView();
        if (wv != null && !wv.isTopLevel() && top != null)
        {
            WorldEntity boat = top.worldEntities().byIndex(wv.getId());
            if (boat != null)
            {
                return boat.getTargetOrientation();
            }
        }
        return -1;
    }

    // --- Scene & NPC tracking ---

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();

        WorldView boatWv = getLocalBoatWorldView();
        boolean isOnLocalBoatWv = boatWv != null && obj.getWorldView() == boatWv;

        if (isOnLocalBoatWv)
        {
            if (isSailObject(obj))
            {
                sailGameObject = obj;
            }
            if (isHelmObject(obj))
            {
                helmGameObject = obj;
            }
            if (isWindCatcherObject(obj))
            {
                windCatcherObject = obj;
                latchedWindCatcher = true;
            }
            if (KEG_OBJECT_IDS.contains(id))
            {
                kegObject = obj;
                if (id == ObjectID1.SAILING_KEG_WHIRLPOOL_SURPRISE)
                {
                    latchedWhirlpoolKeg = true;
                }
            }
        }
        trackDockMarker(obj);
        trackFetidPool(obj);
        if (id == ObjectID1.SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT)
        {
            rumNorthBoat = obj;
        }
        else if (id == ObjectID1.SAILING_BT_TEMPOR_TANTRUM_SOUTH_LOC_PARENT)
        {
            rumSouthBoat = obj;
        }
        else if (id == ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT)
        {
            if (obj.getWorldView() == null || obj.getWorldView().isTopLevel())
            {
                toadSupplyBoat = obj;
            }
        }

        if (SailingTrialRoutes.ALL_TOAD_FLAG_OBJECT_IDS.contains(id)
                && (obj.getWorldView() == null || obj.getWorldView().isTopLevel()))
        {
            List<GameObject> flags = toadFlagObjects.computeIfAbsent(id, k -> new ArrayList<>());
            if (!flags.contains(obj))
            {
                flags.add(obj);
            }
        }

        if (id == ObjectID1.SAILING_LARGE_SHIPWRECK)
        {
            largeShipwrecks.add(obj);
        }
        else if (id == ObjectID1.SAILING_LARGE_SHIPWRECK_STUMP)
        {
            largeShipwreckStumps.add(obj);
        }
        else if (id == ObjectID1.SAILING_SHIPYARD_SCHEMATICS)
        {
            schematicsObjects.add(obj);
        }
        else if (id == ObjectID1.SHIPWRIGHT_WORKBENCH || id == ObjectID1.SHIPWRIGHT_WORKBENCH_SMALL)
        {
            workbenchObjects.add(obj);
        }

        if (PortLocation.isNoticeboard(id))
        {
            noticeBoardsById.put(id, obj);
        }
        if (PortLocation.isGangplank(id))
        {
            gangplanksById.put(id, obj);
        }
        if (LEDGER_OBJECT_IDS.contains(id))
        {
            ledgerTables.add(obj);
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (sailGameObject == obj)
        {
            sailGameObject = null;
        }
        if (helmGameObject == obj)
        {
            helmGameObject = null;
        }
        if (windCatcherObject == obj)
        {
            windCatcherObject = null;
        }
        if (kegObject == obj)
        {
            kegObject = null;
        }
        untrackDockMarker(obj);
        untrackFetidPool(obj);
        if (rumNorthBoat == obj)
        {
            rumNorthBoat = null;
        }
        if (rumSouthBoat == obj)
        {
            rumSouthBoat = null;
        }
        if (toadSupplyBoat == obj)
        {
            toadSupplyBoat = null;
        }
        List<GameObject> flags = toadFlagObjects.get(id);
        if (flags != null)
        {
            flags.remove(obj);
            if (flags.isEmpty())
            {
                toadFlagObjects.remove(id);
            }
        }
        largeShipwrecks.remove(obj);
        largeShipwreckStumps.remove(obj);
        schematicsObjects.remove(obj);
        workbenchObjects.remove(obj);
        if (noticeBoardsById.get(id) == obj)
        {
            noticeBoardsById.remove(id);
        }
        if (gangplanksById.get(id) == obj)
        {
            gangplanksById.remove(id);
        }
        ledgerTables.remove(obj);
    }

    @Subscribe
    public void onWorldViewUnloaded(WorldViewUnloaded event)
    {
        WorldView wv = event.getWorldView();
        if (wv == null)
        {
            return;
        }
        if (sailGameObject != null && sailGameObject.getWorldView() == wv)
        {
            sailGameObject = null;
        }
        if (helmGameObject != null && helmGameObject.getWorldView() == wv)
        {
            helmGameObject = null;
        }
        if (windCatcherObject != null && windCatcherObject.getWorldView() == wv)
        {
            windCatcherObject = null;
        }
        if (kegObject != null && kegObject.getWorldView() == wv)
        {
            kegObject = null;
        }
        boolean removedDockMarker = dockBuoyObjects.removeIf(o -> o.getWorldView() == wv);
        removedDockMarker |= dockAnchorObjects.removeIf(o -> o.getWorldView() == wv);
        if (removedDockMarker)
        {
            dockZonesDirty = true;
        }
        if (fetidPoolObjects.removeIf(o -> o.getWorldView() == wv))
        {
            fetidPoolsDirty = true;
            imminentFetidPool = null;
        }
        if (rumNorthBoat != null && rumNorthBoat.getWorldView() == wv)
        {
            rumNorthBoat = null;
        }
        if (rumSouthBoat != null && rumSouthBoat.getWorldView() == wv)
        {
            rumSouthBoat = null;
        }
        if (toadSupplyBoat != null && toadSupplyBoat.getWorldView() == wv)
        {
            toadSupplyBoat = null;
        }
        for (List<GameObject> list : toadFlagObjects.values())
        {
            list.removeIf(o -> o.getWorldView() == wv);
        }
        toadFlagObjects.entrySet().removeIf(e -> e.getValue().isEmpty());
        largeShipwrecks.removeIf(o -> o.getWorldView() == wv);
        largeShipwreckStumps.removeIf(o -> o.getWorldView() == wv);
        schematicsObjects.removeIf(o -> o.getWorldView() == wv);
        workbenchObjects.removeIf(o -> o.getWorldView() == wv);
        noticeBoardsById.values().removeIf(o -> o.getWorldView() == wv);
        gangplanksById.values().removeIf(o -> o.getWorldView() == wv);
        ledgerTables.removeIf(o -> o.getWorldView() == wv);
        jubblyBirds.removeIf(n -> n != null && n.getWorldView() == wv);
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        GroundObject obj = event.getGroundObject();
        trackDockMarker(obj);
        trackFetidPool(obj);
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        GroundObject obj = event.getGroundObject();
        untrackDockMarker(obj);
        untrackFetidPool(obj);
    }

    private void trackDockMarker(TileObject obj)
    {
        if (obj == null)
        {
            return;
        }
        if (obj.getWorldView() != null && !obj.getWorldView().isTopLevel())
        {
            return;
        }
        int id = obj.getId();
        if (SailingDockZoneDetector.isDockBuoyId(id))
        {
            if (!dockBuoyObjects.contains(obj))
            {
                dockBuoyObjects.add(obj);
                dockZonesDirty = true;
            }
        }
        else if (SailingDockZoneDetector.isDockAnchorId(id))
        {
            if (!dockAnchorObjects.contains(obj))
            {
                dockAnchorObjects.add(obj);
                dockZonesDirty = true;
            }
        }
    }

    private void untrackDockMarker(TileObject obj)
    {
        if (obj == null)
        {
            return;
        }
        boolean removed = dockBuoyObjects.remove(obj);
        removed |= dockAnchorObjects.remove(obj);
        if (removed)
        {
            dockZonesDirty = true;
        }
    }

    private void trackFetidPool(TileObject obj)
    {
        if (obj == null)
        {
            return;
        }
        if (obj.getWorldView() != null && !obj.getWorldView().isTopLevel())
        {
            return;
        }
        if (SailingFetidPoolDetector.isFetidPoolId(obj.getId()) && !fetidPoolObjects.contains(obj))
        {
            fetidPoolObjects.add(obj);
            fetidPoolsDirty = true;
        }
    }

    private void untrackFetidPool(TileObject obj)
    {
        if (obj != null && fetidPoolObjects.remove(obj))
        {
            fetidPoolsDirty = true;
            imminentFetidPool = null;
        }
    }

    private void scanTopLevelSceneObjects()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        WorldView top = client.getTopLevelWorldView();
        if (top == null || top.getScene() == null)
        {
            return;
        }
        Tile[][][] allPlanes = top.getScene().getTiles();
        if (allPlanes == null || allPlanes.length == 0 || allPlanes[0] == null)
        {
            return;
        }
        for (Tile[] col : allPlanes[0])
        {
            if (col == null)
            {
                continue;
            }
            for (Tile tile : col)
            {
                if (tile == null)
                {
                    continue;
                }
                GroundObject ground = tile.getGroundObject();
                if (ground != null)
                {
                    trackDockMarker(ground);
                    trackFetidPool(ground);
                }
                GameObject[] gameObjects = tile.getGameObjects();
                if (gameObjects != null)
                {
                    for (GameObject go : gameObjects)
                    {
                        if (go != null)
                        {
                            trackDockMarker(go);
                            trackFetidPool(go);
                            trackTrialSceneObject(go);
                        }
                    }
                }
            }
        }
        if (top.npcs() != null)
        {
            for (NPC npc : top.npcs())
            {
                if (npc != null && npc.getId() == NpcID.SAILING_BT_JUBBLY_JIVE_BIRD && !jubblyBirds.contains(npc))
                {
                    jubblyBirds.add(npc);
                }
            }
        }
    }

    private void trackTrialSceneObject(GameObject go)
    {
        if (go == null)
        {
            return;
        }
        int id = go.getId();
        if (id == ObjectID1.SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT)
        {
            rumNorthBoat = go;
        }
        else if (id == ObjectID1.SAILING_BT_TEMPOR_TANTRUM_SOUTH_LOC_PARENT)
        {
            rumSouthBoat = go;
        }
        else if (id == ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT)
        {
            toadSupplyBoat = go;
        }
        if (SailingTrialRoutes.ALL_TOAD_FLAG_OBJECT_IDS.contains(id))
        {
            List<GameObject> flags = toadFlagObjects.computeIfAbsent(id, k -> new ArrayList<>());
            if (!flags.contains(go))
            {
                flags.add(go);
            }
        }
    }

    public List<SailingFetidPoolDetector.FetidPoolZone> getLiveFetidPoolZones()
    {
        if (fetidPoolsDirty)
        {
            List<SailingFetidPoolDetector.FetidPoolZone> zones = new ArrayList<>(fetidPoolObjects.size());
            for (TileObject pool : fetidPoolObjects)
            {
                SailingFetidPoolDetector.FetidPoolZone zone = SailingFetidPoolDetector.toPoolZone(client, pool);
                if (zone != null)
                {
                    zones.add(zone);
                }
            }
            cachedFetidPoolZones = Collections.unmodifiableList(zones);
            fetidPoolsDirty = false;
        }
        return cachedFetidPoolZones;
    }

    private List<SailingDockZoneDetector.DockZone> getLiveDockZones()
    {
        if (dockZonesDirty)
        {
            List<WorldPoint> buoyPoints = new ArrayList<>(dockBuoyObjects.size());
            for (TileObject buoy : dockBuoyObjects)
            {
                WorldPoint wp = buoy != null ? buoy.getWorldLocation() : null;
                if (wp != null)
                {
                    buoyPoints.add(wp);
                }
            }
            List<WorldPoint> anchorPoints = new ArrayList<>(dockAnchorObjects.size());
            for (TileObject anchor : dockAnchorObjects)
            {
                WorldPoint wp = anchor != null ? anchor.getWorldLocation() : null;
                if (wp != null)
                {
                    anchorPoints.add(wp);
                }
            }
            cachedDockZones = SailingDockZoneDetector.buildDockZones(buoyPoints, anchorPoints);
            dockZonesDirty = false;
        }
        return cachedDockZones;
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (TRACKED_NPC_IDS.contains(npc.getId()) && !trackedNpcs.contains(npc))
        {
            trackedNpcs.add(npc);
        }
        if (npc.getId() == NpcID.SAILING_BT_JUBBLY_JIVE_BIRD && !jubblyBirds.contains(npc))
        {
            jubblyBirds.add(npc);
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        NPC npc = event.getNpc();
        trackedNpcs.remove(npc);
        jubblyBirds.remove(npc);
    }

    // --- Bank & Grand Exchange filter event forwarding ---

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        if (bankInterface != null)
        {
            bankInterface.onWidgetLoaded(event);
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        if (bankInterface != null)
        {
            bankInterface.onWidgetClosed(event);
        }
    }

    @Subscribe(priority = -1)
    public void onScriptCallbackEvent(ScriptCallbackEvent event)
    {
        if (bankInterface != null)
        {
            bankInterface.onScriptCallbackEvent(event);
        }
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (bankInterface != null)
        {
            bankInterface.onScriptPreFired(event);
        }
    }

    @Subscribe
    public void onScriptPostFired(ScriptPostFired event)
    {
        if (bankInterface != null)
        {
            bankInterface.onScriptPostFired(event);
        }
        if (geInterface != null)
        {
            geInterface.onScriptPostFired(event);
        }
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (bankInterface != null)
        {
            bankInterface.handleClick(event);
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (bankInterface != null)
        {
            bankInterface.onItemContainerChanged(event);
        }
        if (event.getContainerId() == InventoryID.INV && client != null && client.getGameState() == GameState.LOGGED_IN)
        {
            refreshCachedInventoryIds();
        }
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        if (geInterface != null)
        {
            geInterface.onGrandExchangeSearched(event);
        }
    }
}
