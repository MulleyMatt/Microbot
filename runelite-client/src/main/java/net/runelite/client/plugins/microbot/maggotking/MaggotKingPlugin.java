package net.runelite.client.plugins.microbot.maggotking;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.Constants;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.SoundEffectPlayed;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.helpercommon.HelperConsumableManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingFlashOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingHudOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingSceneOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingWidgetOverlay;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

/**
 * Interactive helper plugin for rescuing the Aranei scout southeast of Sangvesti,
 * building the Sangvesti Bank Chest, and fighting the Maggot King boss with
 * opt-in humanized silent micro-assists.
 */
@Slf4j
@PluginDescriptor(
        name = "Maggot King Helper",
        description = "Guides Aranei scout rescue, Sangvesti bank chest build, and Maggot King with opt-in humanized micro-assists",
        tags = {"user", "helper", "boss", "pvm", "vampyrium", "maggot", "microbot"},
        enabledByDefault = false
)
public class MaggotKingPlugin extends Plugin
{
    private static final int ALERT_DEBOUNCE_TICKS = 3;
    public static final int ANTIVENOM_VARP_CUTOFF = -38;
    public static final int ANTIVENOM_PROACTIVE_SIP_CUTOFF = -41;

    public static boolean isAntiVenomActive(int poisonVarp)
    {
        return poisonVarp < ANTIVENOM_VARP_CUTOFF;
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private MaggotKingConfig config;

    @Inject
    private MaggotKingSupplyCalculator supplyCalculator;

    @Inject
    private MaggotKingBankInterface bankInterface;

    @Inject
    private MaggotKingGrandExchangeInterface geInterface;

    @Inject
    private MaggotKingHudOverlay hudOverlay;

    @Inject
    private MaggotKingSceneOverlay sceneOverlay;

    @Inject
    private MaggotKingPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private MaggotKingWidgetOverlay widgetOverlay;

    @Inject
    private MaggotKingFlashOverlay flashOverlay;

    @Getter
    private final MaggotKingCombatTracker combatTracker = new MaggotKingCombatTracker();
    @Getter
    private final MaggotKingMicroAssistController microAssistController = new MaggotKingMicroAssistController();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();

    // Cached progression state
    @Getter
    private volatile MaggotKingStep currentStep = MaggotKingStep.PREPARE_SCOUT_AND_CHEST_SUPPLIES;
    @Getter
    private volatile String currentSubAction = "";
    @Getter
    private volatile boolean observedScoutUnlocked = false;
    @Getter
    private volatile boolean observedBankChestBuilt = false;
    @Getter
    private volatile boolean recentlyDiedInLair = false;
    private volatile boolean localPlayerAlive = true;
    @Getter
    private volatile int realConstructionLevel = 1;
    @Getter
    private volatile boolean hasCrystalSaw = false;
    private volatile boolean wearingChargedSerp = false;
    private volatile boolean wearingInoculationBracelet = false;
    @Getter
    private volatile boolean poisonImmune = false;
    @Getter
    private volatile boolean stickyImmune = false;
    @Getter
    private volatile int currentPoisonVarp = 0;
    @Getter
    private volatile boolean hasAntiVenomPlusInInventory = false;
    @Getter
    private volatile int totalTicks = 0;
    private volatile int lastGameTickCycle = Integer.MIN_VALUE;
    private volatile boolean lastScreechSpotPresent = false;
    @Getter
    private volatile int medalPrayerTimer = 0;
    @Getter
    private volatile int lastKnownBossKills = 0;
    @Getter
    private volatile boolean loggedIn = false;
    @Getter
    private volatile boolean scoutUnlocked = false;
    @Getter
    private volatile boolean bankChestBuilt = false;
    @Getter
    private volatile boolean pillarRubbleCleared = false;
    @Getter
    private volatile MaggotKingSupplyCalculator.PrepStage effectivePrepStage = MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST;
    @Getter
    private volatile List<MaggotKingSupplyCalculator.SupplyStatus> cachedSupplyStatuses = Collections.emptyList();

    // Client-thread cached equipment & inventory
    @Getter
    private volatile int equippedWeaponId = -1;
    @Getter
    private volatile String equippedWeaponName = "";
    private List<HelperGearSwitcher.InventoryItemSnapshot> cachedInventory = Collections.emptyList();
    private List<HelperGearSwitcher.WornItemSnapshot> cachedWorn = Collections.emptyList();
    @Getter
    private volatile Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> manualWeaponHighlights = Collections.emptyMap();

    // Cached scene entities (updated on client thread only)
    @Getter
    private volatile NPC bossNpc;
    @Getter
    private volatile NPC corpseNpc;
    @Getter
    private volatile NPC bulliedScoutNpc;
    @Getter
    private volatile NPC westScoutNpc;
    @Getter
    private volatile NPC eastScoutNpc;
    @Getter
    private final List<NPC> sanguidaeNpcs = new CopyOnWriteArrayList<>();
    @Getter
    private final List<NPC> larvaeNpcs = new CopyOnWriteArrayList<>();
    @Getter
    private final List<NPC> deathHelperNpcs = new CopyOnWriteArrayList<>();

    @Getter
    private final Set<TileObject> portalObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> rockslideObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> pillarRubbleObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> bankChestSpaceObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> builtBankChestObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> altarObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> northBushObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> southBushObjects = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<TileObject> lairDoorObjects = ConcurrentHashMap.newKeySet();

    private static final class IncomingBileGlobule
    {
        final WorldPoint targetTile;
        final boolean poisonous;

        IncomingBileGlobule(WorldPoint targetTile, boolean poisonous)
        {
            this.targetTile = targetTile;
            this.poisonous = poisonous;
        }
    }

    @Getter
    private final Set<WorldPoint> poisonousBileTiles = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<WorldPoint> stickyBileTiles = ConcurrentHashMap.newKeySet();
    @Getter
    private final Set<WorldPoint> carrionGroundTiles = ConcurrentHashMap.newKeySet();
    private final Map<Projectile, MaggotKingArenaSolver.CarrionHazard> activeCarrionProjectiles = new ConcurrentHashMap<>();
    private final Map<Projectile, IncomingBileGlobule> activeBileProjectiles = new ConcurrentHashMap<>();
    private volatile WorldPoint pendingSpitOriginTile;
    private volatile int pendingSpitUntilTick = Integer.MIN_VALUE;
    private volatile int baitSweepDirection = 1;
    private volatile int meleeSweepDirection = 0;
    @Getter
    private volatile Set<WorldPoint> walkableArenaTiles = Collections.emptySet();
    @Getter
    private volatile MaggotKingArenaSolver.SafeTileRecommendation recommendedTileRecommendation;
    @Getter
    private volatile WorldPoint recommendedSafeTile;
    @Getter
    private volatile boolean playerInImmediateDanger = false;
    @Getter
    private volatile boolean playerInSlamDanger = false;
    @Getter
    private volatile boolean playerOnLandedLarva = false;
    @Getter
    private volatile int landedLarvaCount = 0;
    @Getter
    private volatile Set<WorldPoint> landedLarvaTiles = Collections.emptySet();
    @Getter
    private volatile boolean headClickboxPresent = false;
    @Getter
    private volatile boolean hasInoculationBraceletInInventory = false;
    @Getter
    private volatile boolean preFightTwoHandedBowSlotWarning = false;

    // Alert & debug telemetry deduplication
    private int lastSoundAlertTick = Integer.MIN_VALUE;
    private final Set<Integer> seenUnknownProjectileIds = new HashSet<>();
    private final Set<Integer> seenUnknownBossAnimIds = new HashSet<>();
    private final Set<Integer> seenMeleeSoundIds = new HashSet<>();
    private final Set<Integer> seenMeleeProjectileIds = new HashSet<>();
    private int lastLoggedPoisonVarp = Integer.MIN_VALUE;

    @Provides
    MaggotKingConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(MaggotKingConfig.class);
    }

    @Override
    protected void startUp()
    {
        resetAllState();
        overlayManager.add(hudOverlay);
        overlayManager.add(sceneOverlay);
        overlayManager.add(prayerHelperOverlay);
        overlayManager.add(widgetOverlay);
        overlayManager.add(flashOverlay);

        clientThread.invokeLater(() -> {
            if (bankInterface.isBankOpen())
            {
                bankInterface.init();
            }
            if (geInterface.isAtGrandExchange())
            {
                geInterface.init();
            }
            loggedIn = client.getGameState() == GameState.LOGGED_IN;
            if (loggedIn)
            {
                refreshAccountAndContainerCaches();
                rescanScene();
                updateProgressionStep();
            }
        });
    }

    @Override
    protected void shutDown()
    {
        overlayManager.remove(hudOverlay);
        overlayManager.remove(sceneOverlay);
        overlayManager.remove(prayerHelperOverlay);
        overlayManager.remove(widgetOverlay);
        overlayManager.remove(flashOverlay);

        microAssistController.shutdown();

        clientThread.invokeLater(() -> {
            bankInterface.destroy();
            geInterface.destroy();
            client.clearHintArrow();
        });
        clearSceneCaches();
    }

    private void resetAllState()
    {
        combatTracker.reset();
        microAssistController.reset();
        projectileTracker.clear();
        clearSceneCaches();
        seenUnknownProjectileIds.clear();
        seenUnknownBossAnimIds.clear();
        seenMeleeSoundIds.clear();
        seenMeleeProjectileIds.clear();
        lastLoggedPoisonVarp = Integer.MIN_VALUE;
        lastSoundAlertTick = Integer.MIN_VALUE;
        lastGameTickCycle = Integer.MIN_VALUE;
        lastScreechSpotPresent = false;
        currentPoisonVarp = 0;
        hasAntiVenomPlusInInventory = false;
        observedScoutUnlocked = false;
        observedBankChestBuilt = false;
        recentlyDiedInLair = false;
        localPlayerAlive = true;
        pendingSpitOriginTile = null;
        pendingSpitUntilTick = Integer.MIN_VALUE;
        baitSweepDirection = 1;
        meleeSweepDirection = 0;
        walkableArenaTiles = Collections.emptySet();
        recommendedTileRecommendation = null;
        recommendedSafeTile = null;
        playerInImmediateDanger = false;
        playerInSlamDanger = false;
        playerOnLandedLarva = false;
        landedLarvaCount = 0;
        landedLarvaTiles = Collections.emptySet();
        headClickboxPresent = false;
        hasInoculationBraceletInInventory = false;
        preFightTwoHandedBowSlotWarning = false;
    }

    private void clearSceneCaches()
    {
        bossNpc = null;
        corpseNpc = null;
        bulliedScoutNpc = null;
        westScoutNpc = null;
        eastScoutNpc = null;
        sanguidaeNpcs.clear();
        larvaeNpcs.clear();
        deathHelperNpcs.clear();
        portalObjects.clear();
        rockslideObjects.clear();
        pillarRubbleObjects.clear();
        bankChestSpaceObjects.clear();
        builtBankChestObjects.clear();
        altarObjects.clear();
        northBushObjects.clear();
        southBushObjects.clear();
        lairDoorObjects.clear();
        poisonousBileTiles.clear();
        stickyBileTiles.clear();
        carrionGroundTiles.clear();
        activeCarrionProjectiles.clear();
        activeBileProjectiles.clear();
        walkableArenaTiles = Collections.emptySet();
        landedLarvaTiles = Collections.emptySet();
        landedLarvaCount = 0;
        playerOnLandedLarva = false;
    }

    // =========================================================================
    // RuneLite Event Subscriptions
    // =========================================================================

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (!MaggotKingConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        microAssistController.onConfigChanged();
        clientThread.invokeLater(() -> {
            loggedIn = client.getGameState() == GameState.LOGGED_IN;
            if (loggedIn)
            {
                refreshAccountAndContainerCaches();
                updateProgressionStep();
            }
        });
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        loggedIn = event.getGameState() == GameState.LOGGED_IN;
        if (event.getGameState() == GameState.LOADING || event.getGameState() == GameState.HOPPING)
        {
            combatTracker.reset();
            projectileTracker.clear();
            clearSceneCaches();
            localPlayerAlive = true;
            pendingSpitOriginTile = null;
            pendingSpitUntilTick = Integer.MIN_VALUE;
            meleeSweepDirection = 0;
            recommendedTileRecommendation = null;
            recommendedSafeTile = null;
            playerInImmediateDanger = false;
            playerInSlamDanger = false;
        }
        else if (event.getGameState() == GameState.LOGIN_SCREEN)
        {
            resetAllState();
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        totalTicks++;
        lastGameTickCycle = client != null ? client.getGameCycle() : Integer.MIN_VALUE;
        loggedIn = client.getGameState() == GameState.LOGGED_IN;
        if (!loggedIn)
        {
            return;
        }
        if (client.getLocalPlayer() != null)
        {
            localPlayerAlive = HelperPrayerDebouncer.isPlayerAlive(client);
        }

        projectileTracker.pruneExpired();
        pruneCarrionProjectiles();
        pruneBileProjectiles();
        if (pendingSpitUntilTick != Integer.MIN_VALUE && totalTicks > pendingSpitUntilTick)
        {
            pendingSpitOriginTile = null;
            pendingSpitUntilTick = Integer.MIN_VALUE;
        }
        microAssistController.refreshBoundsCache(client);

        if (bossNpc != null)
        {
            combatTracker.onBossHealthRatio(bossNpc.getHealthRatio(), bossNpc.getHealthScale());
            boolean screechSpotPresent = false;
            for (int spotId : MaggotKingIds.SCREECH_SPOTANIM_IDS)
            {
                if (bossNpc.hasSpotAnim(spotId))
                {
                    screechSpotPresent = true;
                    break;
                }
            }
            combatTracker.setScreechSpotAnimPresent(screechSpotPresent);
            if (config.showDebugTelemetry() && lastScreechSpotPresent && !screechSpotPresent)
            {
                log.info("MaggotKing telemetry: screech spotanim cleared tick={}", totalTicks);
            }
            lastScreechSpotPresent = screechSpotPresent;
            WorldPoint bossWp = bossNpc.getWorldLocation();
            if (bossWp != null)
            {
                combatTracker.onBossPosition(bossWp.getY(), totalTicks);
            }
        }

        if (combatTracker.isFourLarvaeBurstPending())
        {
            combatTracker.consumeFourLarvaeBurstAlert();
            triggerDebouncedAlert();
        }

        combatTracker.onGameTick(totalTicks);
        medalPrayerTimer = client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER);
        lastKnownBossKills = client.getVarpValue(MaggotKingIds.VARP_MAGGOT_KING_KILLS);

        refreshBileImmunities();
        updateProgressionStep();
        updateArenaSafety();

        if (isFightActive())
        {
            runActiveFightMicroAssists();
        }
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == MaggotKingIds.NPC_MAGGOT_KING)
        {
            bossNpc = npc;
            corpseNpc = null;
            if (client.getLocalPlayer() != null)
            {
                localPlayerAlive = HelperPrayerDebouncer.isPlayerAlive(client);
            }
            if (localPlayerAlive)
            {
                recentlyDiedInLair = false;
            }
            combatTracker.onBossSpawned(totalTicks);
            combatTracker.onBossHealthRatio(npc.getHealthRatio(), npc.getHealthScale());
            WorldPoint bossWp = npc.getWorldLocation();
            if (bossWp != null)
            {
                combatTracker.onBossPosition(bossWp.getY(), totalTicks);
            }
        }
        else if (id == MaggotKingIds.NPC_MAGGOT_KING_CORPSE)
        {
            corpseNpc = npc;
            bossNpc = null;
            activeBileProjectiles.clear();
            pendingSpitOriginTile = null;
            pendingSpitUntilTick = Integer.MIN_VALUE;
            combatTracker.onCorpseSpawned();
            microAssistController.handlePostKillDisablePrayers(
                    client, clientThread, config, totalTicks,
                    () -> loggedIn && !isFightActive()
            );
        }
        else if (id == MaggotKingIds.NPC_UR_MAGGOT_LARVAE)
        {
            larvaeNpcs.add(npc);
            combatTracker.onLarvaSpawned(npc.getIndex(), npc.getAnimation());
            if (npc.getAnimation() == MaggotKingIds.ANIM_LARVA_FLY)
            {
                microAssistController.lockLarvaeRole(totalTicks);
                triggerDebouncedAlert();
            }
        }
        else if (id == MaggotKingIds.NPC_ARANEI_SCOUT_BULLY)
        {
            bulliedScoutNpc = npc;
        }
        else if (id == MaggotKingIds.NPC_SANGUIDAE_BULLY)
        {
            sanguidaeNpcs.add(npc);
        }
        else if (MaggotKingIds.WEST_SCOUT_NPC_IDS.contains(id))
        {
            westScoutNpc = npc;
            observedScoutUnlocked = true;
        }
        else if (MaggotKingIds.EAST_SCOUT_NPC_IDS.contains(id))
        {
            eastScoutNpc = npc;
            observedScoutUnlocked = true;
        }
        else if (MaggotKingIds.DEATH_HELPER_NPC_IDS.contains(id))
        {
            deathHelperNpcs.add(npc);
        }
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == MaggotKingIds.NPC_MAGGOT_KING)
        {
            boolean wasInactive = bossNpc == null || combatTracker.getPhase() == MaggotKingCombatTracker.BossPhase.CORPSE
                    || combatTracker.getPhase() == MaggotKingCombatTracker.BossPhase.IDLE;
            bossNpc = npc;
            corpseNpc = null;
            if (wasInactive)
            {
                if (client.getLocalPlayer() != null)
                {
                    localPlayerAlive = HelperPrayerDebouncer.isPlayerAlive(client);
                }
                if (localPlayerAlive)
                {
                    recentlyDiedInLair = false;
                }
                combatTracker.onBossSpawned(totalTicks);
                combatTracker.onBossHealthRatio(npc.getHealthRatio(), npc.getHealthScale());
                WorldPoint bossWp = npc.getWorldLocation();
                if (bossWp != null)
                {
                    combatTracker.onBossPosition(bossWp.getY(), totalTicks);
                }
            }
        }
        else if (id == MaggotKingIds.NPC_MAGGOT_KING_CORPSE)
        {
            corpseNpc = npc;
            bossNpc = null;
            activeBileProjectiles.clear();
            pendingSpitOriginTile = null;
            pendingSpitUntilTick = Integer.MIN_VALUE;
            combatTracker.onCorpseSpawned();
            microAssistController.handlePostKillDisablePrayers(
                    client, clientThread, config, totalTicks,
                    () -> loggedIn && !isFightActive()
            );
        }
        else if (MaggotKingIds.WEST_SCOUT_NPC_IDS.contains(id))
        {
            westScoutNpc = npc;
            observedScoutUnlocked = true;
        }
        else if (MaggotKingIds.EAST_SCOUT_NPC_IDS.contains(id))
        {
            eastScoutNpc = npc;
            observedScoutUnlocked = true;
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc == bossNpc)
        {
            bossNpc = null;
            if (!isFightActive())
            {
                microAssistController.handlePostKillDisablePrayers(
                        client, clientThread, config, totalTicks,
                        () -> loggedIn && !isFightActive()
                );
            }
        }
        else if (npc == corpseNpc)
        {
            corpseNpc = null;
        }
        else if (npc == bulliedScoutNpc)
        {
            bulliedScoutNpc = null;
        }
        else if (npc == westScoutNpc)
        {
            westScoutNpc = null;
        }
        else if (npc == eastScoutNpc)
        {
            eastScoutNpc = null;
        }
        sanguidaeNpcs.remove(npc);
        if (larvaeNpcs.remove(npc))
        {
            combatTracker.onLarvaDespawned(npc.getIndex());
            microAssistController.releaseLarvaeRoleIfCleared(combatTracker.hasAirborneLarva());
        }
        deathHelperNpcs.remove(npc);
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        Actor actor = event.getActor();
        if (!(actor instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) actor;
        int animId = npc.getAnimation();
        if (npc.getId() == MaggotKingIds.NPC_MAGGOT_KING)
        {
            if (config.showDebugTelemetry() && animId > 0 && !MaggotKingIds.KNOWN_BOSS_ANIM_IDS.contains(animId)
                    && seenUnknownBossAnimIds.add(animId))
            {
                log.info("MaggotKing telemetry: unrecognized boss animation ID {}", animId);
            }
            int eventTick = resolveAnimationEventTick();
            if (animId == MaggotKingIds.ANIM_RANGED_ATTACK || animId == MaggotKingIds.ANIM_MAGIC_ATTACK)
            {
                Player local = client.getLocalPlayer();
                if (local != null)
                {
                    pendingSpitOriginTile = local.getWorldLocation();
                    pendingSpitUntilTick = eventTick + 4;
                }
            }
            else if (animId == MaggotKingIds.ANIM_WALK_FORWARD_MELEE || animId == MaggotKingIds.ANIM_MELEE_ATTACK)
            {
                pendingSpitOriginTile = null;
                pendingSpitUntilTick = Integer.MIN_VALUE;
            }
            boolean wasDying = combatTracker.isBossDying();
            boolean screechStarted = combatTracker.onBossAnimation(animId, eventTick);
            if (!wasDying && combatTracker.isBossDying())
            {
                activeBileProjectiles.clear();
                pendingSpitOriginTile = null;
                pendingSpitUntilTick = Integer.MIN_VALUE;
                microAssistController.getDispatcher().cancelFightPending();
                microAssistController.handlePostKillDisablePrayers(
                        client, clientThread, config, eventTick,
                        () -> loggedIn && !isFightActive()
                );
            }
            else if (screechStarted && combatTracker.isPrayOffActive(eventTick))
            {
                triggerDebouncedAlert();
                microAssistController.handleUrgentScreechPrayOff(
                        client, clientThread, config, eventTick, this::isFightActive);
            }
            else if (isFightActive() && !combatTracker.isBossDying())
            {
                if (animId == MaggotKingIds.ANIM_MELEE_ATTACK
                        && (playerInImmediateDanger || playerInSlamDanger || isLocalPlayerInSlamDanger(npc)))
                {
                    microAssistController.cancelNonSurvivalPendingForDodge();
                }
                microAssistController.handleOverheadPrayer(
                        client, clientThread, config, combatTracker.getOverheadDecision(),
                        eventTick, this::isFightActive
                );
            }
        }
        else if (npc.getId() == MaggotKingIds.NPC_UR_MAGGOT_LARVAE)
        {
            combatTracker.onLarvaAnimation(npc.getIndex(), animId);
            if (animId == MaggotKingIds.ANIM_LARVA_FLY)
            {
                microAssistController.lockLarvaeRole(totalTicks);
            }
            else
            {
                microAssistController.releaseLarvaeRoleIfCleared(combatTracker.hasAirborneLarva());
            }
        }
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        Actor actor = event.getActor();
        if (!(actor instanceof NPC) || ((NPC) actor).getId() != MaggotKingIds.NPC_MAGGOT_KING)
        {
            return;
        }
        int eventTick = resolveAnimationEventTick();
        for (int spotId : MaggotKingIds.SCREECH_SPOTANIM_IDS)
        {
            if (actor.hasSpotAnim(spotId))
            {
                boolean started = combatTracker.onBossSpotAnim(spotId, eventTick);
                if (started && combatTracker.isPrayOffActive(eventTick))
                {
                    triggerDebouncedAlert();
                    microAssistController.handleUrgentScreechPrayOff(
                            client, clientThread, config, eventTick, this::isFightActive);
                }
            }
        }
    }

    @Subscribe
    public void onSoundEffectPlayed(SoundEffectPlayed event)
    {
        if (!isFightActive())
        {
            return;
        }
        int soundId = event.getSoundId();
        if (config.showDebugTelemetry() && combatTracker.isInMeleeStance() && seenMeleeSoundIds.add(soundId))
        {
            log.info("MaggotKing telemetry: sound ID {} during melee stance", soundId);
        }
        if ((soundId == MaggotKingIds.SFX_RANGED_IMPACT_01 || soundId == MaggotKingIds.SFX_MAGIC_IMPACT_01)
                && !combatTracker.isInMeleeStance())
        {
            Player local = client.getLocalPlayer();
            if (local != null)
            {
                pendingSpitOriginTile = local.getWorldLocation();
                pendingSpitUntilTick = totalTicks + 3;
            }
        }
        boolean started = combatTracker.onSoundEffect(soundId, totalTicks);
        if (started && combatTracker.isPrayOffActive(totalTicks))
        {
            triggerDebouncedAlert();
            microAssistController.handleUrgentScreechPrayOff(
                    client, clientThread, config, totalTicks, this::isFightActive);
        }
        else if (!combatTracker.isInMeleeStance()
                && (soundId == MaggotKingIds.SFX_MAGIC_02 || MaggotKingIds.RANGED_SOUND_IDS.contains(soundId)))
        {
            microAssistController.handleOverheadPrayer(
                    client, clientThread, config, combatTracker.getOverheadDecision(),
                    totalTicks, this::isFightActive
            );
        }
        else if (MaggotKingIds.MELEE_SOUND_IDS.contains(soundId))
        {
            microAssistController.handleOverheadPrayer(
                    client, clientThread, config, combatTracker.getOverheadDecision(),
                    totalTicks, this::isFightActive
            );
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        Projectile projectile = event.getProjectile();
        if (projectile == null || !isFightActive())
        {
            return;
        }
        int projId = projectile.getId();
        Actor targetActor = projectile.getTargetActor();
        Player local = client.getLocalPlayer();
        boolean targetsLocalPlayer = targetActor != null && targetActor == local;
        if (config.showDebugTelemetry() && !MaggotKingIds.KNOWN_PROJECTILE_IDS.contains(projId)
                && seenUnknownProjectileIds.add(projId))
        {
            log.info("MaggotKing telemetry: unrecognized projectile ID {} (remainingCycles={})",
                    projId, projectile.getRemainingCycles());
        }
        if (config.showDebugTelemetry() && combatTracker.isInMeleeStance() && seenMeleeProjectileIds.add(projId))
        {
            log.info("MaggotKing telemetry: projectile ID {} during melee stance (targetsPlayer={}, remainingCycles={})",
                    projId, targetsLocalPlayer, projectile.getRemainingCycles());
        }
        boolean isPoisonBileProj = projId == MaggotKingIds.SPOT_POISON_PROJECTILE;
        boolean isMagicBileProj = projId == MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE;
        boolean isKnownBile = isPoisonBileProj || isMagicBileProj;
        WorldPoint dropletTargetWorld = null;
        if (MaggotKingIds.CARRION_PROJECTILE_IDS.contains(projId))
        {
            if (projectile.getRemainingCycles() <= 0)
            {
                activeCarrionProjectiles.remove(projectile);
            }
            else
            {
                LocalPoint targetLocal = projectile.getTarget();
                if (targetLocal != null && client.getWorldView(targetLocal.getWorldView()) != null)
                {
                    WorldPoint targetWorld = WorldPoint.fromLocal(client, targetLocal);
                    int remainingTicks = Math.max(1, (int) Math.ceil(projectile.getRemainingCycles() / 30.0));
                    activeCarrionProjectiles.put(
                            projectile,
                            new MaggotKingArenaSolver.CarrionHazard(
                                    targetWorld, remainingTicks, projId == MaggotKingIds.SPOT_BLOOD_PROJ_BIG)
                    );
                }
            }
        }
        else
        {
            if (projectile.getRemainingCycles() <= 0)
            {
                activeBileProjectiles.remove(projectile);
                if (targetsLocalPlayer && local != null && !combatTracker.isInMeleeStance() && isKnownBile)
                {
                    pendingSpitOriginTile = local.getWorldLocation();
                    pendingSpitUntilTick = totalTicks + 3;
                }
            }
            else if (!targetsLocalPlayer && targetActor == null && bossNpc != null && isKnownBile)
            {
                LocalPoint targetLocal = projectile.getTarget();
                if (targetLocal != null && client.getWorldView(targetLocal.getWorldView()) != null)
                {
                    WorldPoint targetWorld = WorldPoint.fromLocal(client, targetLocal);
                    WorldPoint bossSw = bossNpc.getWorldLocation();
                    if (targetWorld != null && bossSw != null && targetWorld.getY() < bossSw.getY())
                    {
                        dropletTargetWorld = targetWorld;
                        activeBileProjectiles.put(projectile, new IncomingBileGlobule(targetWorld, isPoisonBileProj));
                    }
                }
            }
        }
        if (!projectileTracker.markHandledIfNew(projectile))
        {
            return;
        }
        int remainingCycles = projectile.getRemainingCycles();
        if (isKnownBile
                && !targetsLocalPlayer
                && targetActor == null
                && bossNpc != null
                && combatTracker.isInMeleeStance()
                && remainingCycles >= 58
                && remainingCycles <= 60
                && isWithinMeleeSlamDropletFootprint(dropletTargetWorld, bossNpc.getWorldLocation()))
        {
            int eventTick = resolveAnimationEventTick();
            if (combatTracker.onMeleeSlamDropletSpawn(eventTick))
            {
                pendingSpitOriginTile = null;
                pendingSpitUntilTick = Integer.MIN_VALUE;
                if (playerInImmediateDanger || playerInSlamDanger || isLocalPlayerInSlamDanger(bossNpc))
                {
                    microAssistController.cancelNonSurvivalPendingForDodge();
                }
                microAssistController.handleOverheadPrayer(
                        client, clientThread, config, combatTracker.getOverheadDecision(),
                        eventTick, this::isFightActive
                );
            }
        }
        combatTracker.onProjectile(projId, targetsLocalPlayer, totalTicks);
        if (isKnownBile
                && targetsLocalPlayer
                && !combatTracker.isInMeleeStance())
        {
            microAssistController.handleOverheadPrayer(
                    client, clientThread, config, combatTracker.getOverheadDecision(),
                    totalTicks, this::isFightActive
            );
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj != null)
        {
            trackGameObject(obj, true);
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj != null)
        {
            trackGameObject(obj, false);
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN)
        {
            refreshAccountAndContainerCaches();
            updateProgressionStep();
            if (event.getContainerId() == InventoryID.WORN
                    && isFightActive()
                    && !isInSlamDodgeWindow()
                    && !(combatTracker.isMeleeSlamWindingUp(totalTicks) && isLocalPlayerInSlamDanger(bossNpc)))
            {
                microAssistController.handleAutoSpecOrb(
                        client, clientThread, config,
                        equippedWeaponId, equippedWeaponName,
                        totalTicks, this::isGuardActive
                );
            }
        }
        bankInterface.onItemContainerChanged(event);
    }

    @Subscribe
    public void onInteractingChanged(InteractingChanged event)
    {
        // Intentionally ignore null interaction drops while larvae bow role lock is active
        if (event.getSource() == client.getLocalPlayer() && event.getTarget() == bossNpc && bossNpc != null)
        {
            if (!combatTracker.hasAirborneLarva())
            {
                microAssistController.releaseLarvaeRoleIfCleared(false);
            }
        }
    }

    @Subscribe
    public void onActorDeath(ActorDeath event)
    {
        Actor actor = event.getActor();
        if (actor != null && actor == client.getLocalPlayer())
        {
            localPlayerAlive = false;
            recommendedTileRecommendation = null;
            recommendedSafeTile = null;
            playerInImmediateDanger = false;
            playerInSlamDanger = false;
            playerOnLandedLarva = false;
            landedLarvaCount = 0;
            landedLarvaTiles = Collections.emptySet();
            if (isInLairInstance())
            {
                recentlyDiedInLair = true;
                microAssistController.handlePostKillDisablePrayers(
                        client, clientThread, config, totalTicks,
                        () -> loggedIn && !isFightActive()
                );
            }
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        int varbitId = event.getVarbitId();
        if (varbitId == MaggotKingIds.VARBIT_ARANEI_SAVED
                || varbitId == MaggotKingIds.VARBIT_ARANEI_TALKED_AFTER
                || varbitId == MaggotKingIds.VARBIT_BANKCHEST_BUILT
                || varbitId == MaggotKingIds.VARBIT_PILLAR_ROCK_MINED
                || varbitId == MaggotKingIds.VARBIT_IN_VAMPYRIUM)
        {
            updateProgressionStep();
        }
        else if (varbitId == MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)
        {
            medalPrayerTimer = event.getValue();
        }
        else if (event.getVarpId() == MaggotKingIds.VARP_POISON)
        {
            refreshBileImmunities();
        }
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        String option = event.getMenuOption();
        if (option != null && (option.equalsIgnoreCase("Open-stomach") || option.equalsIgnoreCase("Take-eggs")))
        {
            combatTracker.onCorpseInteracted(totalTicks);
        }
        if (recentlyDiedInLair && option != null && (option.equalsIgnoreCase("Loot") || option.equalsIgnoreCase("Talk-to")))
        {
            String target = event.getMenuTarget() != null ? event.getMenuTarget().toLowerCase() : "";
            if (target.contains("grave") || target.contains("aranei"))
            {
                recentlyDiedInLair = false;
            }
        }
        bankInterface.handleClick(event);
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        microAssistController.applyMenuSwaps(client, config);
    }

    @Subscribe(priority = -1)
    public void onScriptCallbackEvent(ScriptCallbackEvent event)
    {
        bankInterface.onScriptCallbackEvent(event);
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event)
    {
        bankInterface.onScriptPreFired(event);
    }

    @Subscribe
    public void onScriptPostFired(ScriptPostFired event)
    {
        bankInterface.onScriptPostFired(event);
        geInterface.onScriptPostFired(event);
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        bankInterface.onWidgetLoaded(event);
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        bankInterface.onWidgetClosed(event);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private boolean isGuardActive()
    {
        return loggedIn && isFightActive();
    }

    private static boolean isWithinMeleeSlamDropletFootprint(WorldPoint targetWorld, WorldPoint bossSw)
    {
        if (targetWorld == null || bossSw == null || targetWorld.getPlane() != bossSw.getPlane())
        {
            return false;
        }
        int dx = targetWorld.getX() - bossSw.getX();
        int dy = targetWorld.getY() - bossSw.getY();
        return dx >= 1 && dx <= MaggotKingIds.BOSS_SIZE - 2
                && dy >= -2 && dy <= -1;
    }

    private boolean isLocalPlayerInSlamDanger(NPC boss)
    {
        Player local = client != null ? client.getLocalPlayer() : null;
        if (local == null || boss == null)
        {
            return false;
        }
        WorldPoint playerPos = local.getWorldLocation();
        WorldPoint bossSw = boss.getWorldLocation();
        if (playerPos == null || bossSw == null)
        {
            return false;
        }
        return MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, MaggotKingIds.BOSS_SIZE, playerPos)
                .getSlamDangerTiles()
                .contains(playerPos);
    }

    boolean isInSlamDodgeWindow()
    {
        return (playerInSlamDanger || playerInImmediateDanger)
                && combatTracker.isMeleeSlamWindingUp(totalTicks);
    }

    private void runActiveFightMicroAssists()
    {
        BooleanSupplier guard = this::isGuardActive;
        microAssistController.handleOverheadPrayer(
                client, clientThread, config, combatTracker.getOverheadDecision(), totalTicks, guard);
        if (isInSlamDodgeWindow())
        {
            microAssistController.cancelNonSurvivalPendingForDodge();
            microAssistController.handleConsumables(
                    client, clientThread, config, cachedInventory, totalTicks,
                    bankInterface.isBankOpen() || geInterface.isAtGrandExchange(), true, guard
            );
            return;
        }
        microAssistController.handleOffensivePrayer(
                client, clientThread, config, equippedWeaponName, totalTicks, guard);

        boolean allowPunishSwap = config.autoPunishWeaponSwap()
                && !(playerInImmediateDanger && combatTracker.isMeleeSlamThreatActive(totalTicks));
        boolean hasPunishGear = allowPunishSwap
                && MaggotKingMicroAssistController.hasMatchingGear(
                        HelperGearSwitcher.parseConfiguredEntries(config.meleePunishGearNames()),
                        cachedInventory,
                        cachedWorn
                );
        MaggotKingCombatTracker.CombatRole targetRole =
                combatTracker.resolveTargetCombatRole(totalTicks, hasPunishGear);
        microAssistController.handleGearSwitch(
                client, clientThread, config, targetRole, combatTracker.hasAirborneLarva(),
                cachedInventory, cachedWorn, totalTicks, guard
        );
        microAssistController.handleAutoSpecOrb(
                client, clientThread, config, equippedWeaponId, equippedWeaponName, totalTicks, guard);
        microAssistController.handleConsumables(
                client, clientThread, config, cachedInventory, totalTicks,
                bankInterface.isBankOpen() || geInterface.isAtGrandExchange(), false, guard
        );
        microAssistController.handleAutoThrall(client, clientThread, config, totalTicks, guard);
    }

    private void refreshAccountAndContainerCaches()
    {
        realConstructionLevel = client.getRealSkillLevel(Skill.CONSTRUCTION);
        cachedInventory = HelperGearSwitcher.snapshotInventory(client);
        cachedWorn = HelperGearSwitcher.snapshotWorn(client);
        manualWeaponHighlights = microAssistController.buildManualWeaponHighlights(config, cachedInventory);

        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        int weaponId = -1;
        String weaponName = "";
        boolean wearingSerp = false;
        boolean wearingInoc = false;
        if (worn != null)
        {
            Item weapon = worn.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx());
            if (weapon != null && weapon.getId() > 0)
            {
                weaponId = weapon.getId();
                ItemComposition comp = client.getItemDefinition(weaponId);
                weaponName = comp != null && comp.getName() != null ? comp.getName() : "";
            }
            Item head = worn.getItem(EquipmentInventorySlot.HEAD.getSlotIdx());
            wearingSerp = head != null && MaggotKingIds.SERPENTINE_HELM_CHARGED_IDS.contains(head.getId());
            Item gloves = worn.getItem(EquipmentInventorySlot.GLOVES.getSlotIdx());
            wearingInoc = gloves != null && gloves.getId() == MaggotKingIds.ITEM_INOCULATION_BRACELET;
        }
        equippedWeaponId = weaponId;
        equippedWeaponName = weaponName;
        wearingChargedSerp = wearingSerp;
        wearingInoculationBracelet = wearingInoc;
        refreshBileImmunities();

        boolean crystalSaw = false;
        boolean inocInInv = false;
        boolean antiVenomPlusInInv = false;
        for (HelperGearSwitcher.InventoryItemSnapshot item : cachedInventory)
        {
            if (item == null)
            {
                continue;
            }
            if (item.getItemId() == MaggotKingIds.ITEM_CRYSTAL_SAW)
            {
                crystalSaw = true;
            }
            if (item.getItemId() == MaggotKingIds.ITEM_INOCULATION_BRACELET && !item.isNoted())
            {
                inocInInv = true;
            }
            if (!antiVenomPlusInInv && !item.isNoted())
            {
                for (int avId : HelperConsumableManager.VENOM_IMMUNITY_ONLY_PRIORITY_IDS)
                {
                    if (item.getItemId() == avId)
                    {
                        antiVenomPlusInInv = true;
                        break;
                    }
                }
            }
        }
        hasCrystalSaw = crystalSaw;
        hasInoculationBraceletInInventory = inocInInv;
        hasAntiVenomPlusInInventory = antiVenomPlusInInv;

        boolean wearingMainHand = false;
        boolean wearingOffHand = false;
        if (worn != null)
        {
            Item w = worn.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx());
            wearingMainHand = w != null && w.getId() > 0;
            Item s = worn.getItem(EquipmentInventorySlot.SHIELD.getSlotIdx());
            wearingOffHand = s != null && s.getId() > 0;
        }
        boolean twoHandedWarning = false;
        if (wearingMainHand && wearingOffHand && HelperGearSwitcher.countEmptyInventorySlots(cachedInventory) == 0)
        {
            List<String> larvaeEntries = HelperGearSwitcher.parseConfiguredEntries(config.larvaeBowGearNames());
            for (HelperGearSwitcher.InventoryItemSnapshot item : cachedInventory)
            {
                if (item != null
                        && !item.isNoted()
                        && HelperGearSwitcher.matchesAnyConfiguredEntry(larvaeEntries, item.getItemId(), item.getItemName())
                        && HelperGearSwitcher.isTwoHandedWeapon(item.getItemId(), item.getItemName()))
                {
                    twoHandedWarning = true;
                    break;
                }
            }
        }
        preFightTwoHandedBowSlotWarning = twoHandedWarning;
    }

    private void rescanScene()
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        for (NPC npc : wv.npcs())
        {
            if (npc == null)
            {
                continue;
            }
            int id = npc.getId();
            if (id == MaggotKingIds.NPC_MAGGOT_KING) bossNpc = npc;
            else if (id == MaggotKingIds.NPC_MAGGOT_KING_CORPSE) corpseNpc = npc;
            else if (id == MaggotKingIds.NPC_ARANEI_SCOUT_BULLY) bulliedScoutNpc = npc;
            else if (id == MaggotKingIds.NPC_SANGUIDAE_BULLY) sanguidaeNpcs.add(npc);
            else if (id == MaggotKingIds.NPC_UR_MAGGOT_LARVAE) larvaeNpcs.add(npc);
            else if (MaggotKingIds.WEST_SCOUT_NPC_IDS.contains(id))
            {
                westScoutNpc = npc;
                observedScoutUnlocked = true;
            }
            else if (MaggotKingIds.EAST_SCOUT_NPC_IDS.contains(id))
            {
                eastScoutNpc = npc;
                observedScoutUnlocked = true;
            }
            else if (MaggotKingIds.DEATH_HELPER_NPC_IDS.contains(id))
            {
                deathHelperNpcs.add(npc);
            }
        }
        if (wv.getScene() != null && wv.getScene().getTiles() != null)
        {
            int plane = wv.getPlane();
            Tile[][] tiles = wv.getScene().getTiles()[plane];
            if (tiles != null)
            {
                for (Tile[] row : tiles)
                {
                    if (row == null) continue;
                    for (Tile tile : row)
                    {
                        if (tile == null || tile.getGameObjects() == null) continue;
                        for (GameObject obj : tile.getGameObjects())
                        {
                            if (obj != null)
                            {
                                trackGameObject(obj, true);
                            }
                        }
                    }
                }
            }
        }
    }

    private void trackGameObject(GameObject obj, boolean spawned)
    {
        int id = obj.getId();
        WorldPoint wp = obj.getWorldLocation();
        if (MaggotKingIds.VAMPYRIUM_PORTAL_IDS.contains(id))
        {
            toggleSet(portalObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_ROCKSLIDE_DOWN || id == MaggotKingIds.OBJ_ROCKSLIDE_UP)
        {
            toggleSet(rockslideObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_PILLAR_RUBBLE)
        {
            toggleSet(pillarRubbleObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_BANKCHEST_UNBUILT)
        {
            toggleSet(bankChestSpaceObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_BANKCHEST_BUILT)
        {
            toggleSet(builtBankChestObjects, obj, spawned);
            if (spawned)
            {
                observedBankChestBuilt = true;
            }
        }
        else if (id == MaggotKingIds.OBJ_SANGVESTI_ALTAR)
        {
            toggleSet(altarObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_BUSH_SHORTCUT && wp != null)
        {
            if (wp.distanceTo2D(MaggotKingIds.NORTH_BUSH_SHORTCUT) <= 4)
            {
                toggleSet(northBushObjects, obj, spawned);
            }
            else if (wp.distanceTo2D(MaggotKingIds.SOUTH_BUSH_SHORTCUT) <= 4)
            {
                toggleSet(southBushObjects, obj, spawned);
            }
        }
        else if (MaggotKingIds.LAIR_DOOR_IDS.contains(id))
        {
            toggleSet(lairDoorObjects, obj, spawned);
        }
        else if (id == MaggotKingIds.OBJ_POISONOUS_BILE && wp != null)
        {
            toggleSet(poisonousBileTiles, wp, spawned);
        }
        else if (id == MaggotKingIds.OBJ_STICKY_BILE && wp != null)
        {
            toggleSet(stickyBileTiles, wp, spawned);
        }
        else if (id == MaggotKingIds.OBJ_CARRION_GROUND && wp != null)
        {
            toggleSet(carrionGroundTiles, wp, spawned);
            if (spawned)
            {
                poisonousBileTiles.remove(wp);
                stickyBileTiles.remove(wp);
            }
        }
        else if (id == MaggotKingIds.OBJ_HEAD_CLICKBOX)
        {
            headClickboxPresent = spawned;
            combatTracker.onHeadClickboxPresence(spawned, totalTicks);
        }
    }

    private void pruneCarrionProjectiles()
    {
        activeCarrionProjectiles.entrySet().removeIf(e -> e.getKey() == null || e.getKey().getRemainingCycles() <= 0);
    }

    private void pruneBileProjectiles()
    {
        activeBileProjectiles.entrySet().removeIf(e -> e.getKey() == null || e.getKey().getRemainingCycles() <= 0);
    }

    public List<MaggotKingArenaSolver.CarrionHazard> getActiveCarrionHazards()
    {
        return new ArrayList<>(activeCarrionProjectiles.values());
    }

    public Set<WorldPoint> getActiveIncomingBileTiles()
    {
        if (activeBileProjectiles.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> tiles = new HashSet<>();
        for (IncomingBileGlobule globule : activeBileProjectiles.values())
        {
            if (globule == null || globule.targetTile == null)
            {
                continue;
            }
            if ((globule.poisonous && !poisonImmune) || (!globule.poisonous && !stickyImmune))
            {
                tiles.add(globule.targetTile);
            }
        }
        return tiles;
    }

    private void updateProgressionStep()
    {
        boolean scoutSavedVarbit = client.getVarbitValue(MaggotKingIds.VARBIT_ARANEI_SAVED) > 0;
        boolean scoutTalkedVarbit = client.getVarbitValue(MaggotKingIds.VARBIT_ARANEI_TALKED_AFTER) > 0;
        boolean chestBuiltVarbit = client.getVarbitValue(MaggotKingIds.VARBIT_BANKCHEST_BUILT) > 0;
        boolean rubbleCleared = client.getVarbitValue(MaggotKingIds.VARBIT_PILLAR_ROCK_MINED) > 0;

        boolean effectiveChestBuilt = chestBuiltVarbit || observedBankChestBuilt;
        boolean effectiveScoutUnlocked = (scoutSavedVarbit && scoutTalkedVarbit) || observedScoutUnlocked;
        scoutUnlocked = effectiveScoutUnlocked;
        bankChestBuilt = effectiveChestBuilt;
        pillarRubbleCleared = rubbleCleared;
        supplyCalculator.updateProgressionFlags(effectiveChestBuilt, rubbleCleared);
        effectivePrepStage = supplyCalculator.getEffectiveStage();
        cachedSupplyStatuses = Collections.unmodifiableList(supplyCalculator.evaluateStatuses(effectivePrepStage));

        boolean hasPickaxe = false;
        for (HelperGearSwitcher.InventoryItemSnapshot item : cachedInventory)
        {
            if (item == null) continue;
            for (int pid : MaggotKingIds.PICKAXE_IDS)
            {
                if (item.getItemId() == pid)
                {
                    hasPickaxe = true;
                    break;
                }
            }
            if (hasPickaxe) break;
        }
        if (!hasPickaxe)
        {
            for (int pid : MaggotKingIds.PICKAXE_IDS)
            {
                if (equippedWeaponId == pid)
                {
                    hasPickaxe = true;
                    break;
                }
            }
        }

        WorldView wv = client.getTopLevelWorldView();
        WorldPoint playerWp = getPlayerWorldLocation();
        MaggotKingStep.ProgressionContext ctx = MaggotKingStep.ProgressionContext.builder()
                .inVampyrium(client.getVarbitValue(MaggotKingIds.VARBIT_IN_VAMPYRIUM) > 0)
                .inInstance(wv != null && wv.isInstance())
                .inLairRegion(isInLairRegion(playerWp))
                .bossAlive(bossNpc != null && !combatTracker.isBossDying())
                .corpsePresent(corpseNpc != null)
                .bossDying(combatTracker.isBossDying())
                .waitingForRespawn(combatTracker.getCorpseRespawnTick() != Integer.MIN_VALUE
                        && totalTicks <= combatTracker.getCorpseRespawnTick())
                .bankOpen(bankInterface.isBankOpen())
                .scoutSavedVarbit(scoutSavedVarbit)
                .scoutTalkedAfterVarbit(scoutTalkedVarbit)
                .observedScoutUnlocked(observedScoutUnlocked)
                .bankChestBuiltVarbit(chestBuiltVarbit)
                .observedBankChestBuilt(observedBankChestBuilt)
                .pillarRubbleCleared(rubbleCleared)
                .includePillarShortcutStep(config.includePillarShortcutStep())
                .agilityLevel(client.getRealSkillLevel(Skill.AGILITY))
                .hasPickaxe(hasPickaxe)
                .hasMissingScoutOrChestSupplies(
                        supplyCalculator.hasMissingSuppliesForStage(MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST))
                .hasMissingBossSupplies(
                        supplyCalculator.hasMissingSuppliesForStage(MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES))
                .bulliedScoutOrSanguidaeVisible(bulliedScoutNpc != null || !sanguidaeNpcs.isEmpty())
                .recentlyDiedInLair(recentlyDiedInLair)
                .playerWorldPoint(playerWp)
                .build();

        MaggotKingStep step = MaggotKingStep.resolveStep(ctx);
        currentStep = step;
        currentSubAction = MaggotKingStep.describeSubAction(step, ctx, sanguidaeNpcs.size());
    }

    private int resolveAnimationEventTick()
    {
        int cycle = client != null ? client.getGameCycle() : 0;
        if (cycle > 0 && cycle != lastGameTickCycle)
        {
            return totalTicks + 1;
        }
        return totalTicks;
    }

    private void refreshBileImmunities()
    {
        int poisonVarp = client.getVarpValue(MaggotKingIds.VARP_POISON);
        currentPoisonVarp = poisonVarp;
        boolean antiVenom = isAntiVenomActive(poisonVarp);
        poisonImmune = wearingChargedSerp && antiVenom;
        stickyImmune = wearingInoculationBracelet;
        if (config.showDebugTelemetry() && poisonVarp != lastLoggedPoisonVarp)
        {
            lastLoggedPoisonVarp = poisonVarp;
            log.info("MaggotKing telemetry: VarPlayerID.POISON={} (antiVenomActive={}, wearingSerp={})",
                    poisonVarp, antiVenom, wearingChargedSerp);
        }
    }

    private Set<WorldPoint> buildWalkableNearbyTiles(WorldPoint playerPos)
    {
        if (playerPos == null)
        {
            return Collections.emptySet();
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null || wv.getCollisionMaps() == null)
        {
            return Collections.emptySet();
        }
        int plane = wv.getPlane();
        CollisionData[] maps = wv.getCollisionMaps();
        if (plane < 0 || plane >= maps.length || maps[plane] == null)
        {
            return Collections.emptySet();
        }
        LocalPoint playerLp = LocalPoint.fromWorld(wv, playerPos);
        if (playerLp == null)
        {
            return Collections.emptySet();
        }
        int[][] flags = maps[plane].getFlags();
        Set<WorldPoint> reachable = MaggotKingArenaSolver.computeReachableTiles(
                flags,
                playerLp.getSceneX(),
                playerLp.getSceneY(),
                playerPos,
                MaggotKingArenaSolver.ARENA_SCAN_RADIUS
        );
        if (wv.getScene() != null && wv.getScene().getTiles() != null
                && plane < wv.getScene().getTiles().length && wv.getScene().getTiles()[plane] != null)
        {
            Tile[][] sceneTiles = wv.getScene().getTiles()[plane];
            reachable.removeIf(wp -> {
                LocalPoint lp = LocalPoint.fromWorld(wv, wp);
                if (lp == null)
                {
                    return true;
                }
                int sx = lp.getSceneX();
                int sy = lp.getSceneY();
                return sx < 0 || sy < 0 || sx >= sceneTiles.length || sceneTiles[sx] == null
                        || sy >= sceneTiles[sx].length || sceneTiles[sx][sy] == null;
            });
        }
        return reachable;
    }

    private void updateArenaSafety()
    {
        Player local = client.getLocalPlayer();
        if (local == null || bossNpc == null || !isFightActive())
        {
            walkableArenaTiles = Collections.emptySet();
            recommendedTileRecommendation = null;
            recommendedSafeTile = null;
            playerInImmediateDanger = false;
            playerInSlamDanger = false;
            playerOnLandedLarva = false;
            landedLarvaCount = 0;
            landedLarvaTiles = Collections.emptySet();
            return;
        }
        Set<WorldPoint> landed = new HashSet<>();
        Set<WorldPoint> airborne = new HashSet<>();
        for (NPC larva : larvaeNpcs)
        {
            if (larva == null)
            {
                continue;
            }
            WorldPoint larvaWp = larva.getWorldLocation();
            if (larvaWp == null)
            {
                continue;
            }
            if (larva.getAnimation() == MaggotKingIds.ANIM_LARVA_FLY)
            {
                airborne.add(larvaWp);
            }
            else
            {
                landed.add(larvaWp);
            }
        }
        WorldPoint playerPos = local.getWorldLocation();
        landedLarvaCount = landed.size();
        playerOnLandedLarva = playerPos != null && landed.contains(playerPos);
        landedLarvaTiles = Collections.unmodifiableSet(landed);
        WorldPoint bossSw = bossNpc.getWorldLocation();
        boolean meleeSlamThreat = combatTracker.isMeleeSlamThreatActive(totalTicks);
        boolean meleeSlamWindingUp = combatTracker.isMeleeSlamWindingUp(totalTicks);
        boolean meleeStartSetup = combatTracker.isInMeleeStance()
                && combatTracker.getMeleePhaseSlamCount() == 0
                && !meleeSlamWindingUp;
        if (meleeSlamThreat && (!meleeStartSetup || meleeSlamWindingUp))
        {
            MaggotKingArenaSolver.MeleeSlamZones slamZones =
                    MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, MaggotKingIds.BOSS_SIZE, playerPos);
            playerInSlamDanger = slamZones.getSlamDangerTiles().contains(playerPos);
        }
        else
        {
            playerInSlamDanger = false;
        }
        Set<WorldPoint> walkable = buildWalkableNearbyTiles(playerPos);
        walkableArenaTiles = Collections.unmodifiableSet(walkable);
        MaggotKingCombatTracker.LarvaSide preferredSide = combatTracker.getPreferredLarvaSide(totalTicks);
        int bossDistancedY = combatTracker.getBossDistancedY();
        meleeSweepDirection = MaggotKingArenaSolver.updateMeleeSweepDirection(
                meleeSweepDirection,
                combatTracker.isInMeleeStance(),
                meleeStartSetup,
                playerPos,
                bossSw,
                walkable,
                bossDistancedY,
                preferredSide
        );
        baitSweepDirection = MaggotKingArenaSolver.updateBaitSweepDirection(
                baitSweepDirection, playerPos, bossSw, walkable, bossDistancedY, preferredSide);
        Set<WorldPoint> incomingBile = getActiveIncomingBileTiles();
        MaggotKingArenaSolver.ArenaSnapshot snapshot = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw,
                MaggotKingIds.BOSS_SIZE,
                playerPos,
                meleeSlamThreat,
                activeCarrionProjectiles.values(),
                poisonousBileTiles,
                stickyBileTiles,
                landed,
                poisonImmune,
                stickyImmune,
                walkable,
                incomingBile,
                pendingSpitOriginTile,
                baitSweepDirection,
                preferredSide,
                bossDistancedY,
                airborne,
                meleeSlamWindingUp,
                meleeStartSetup,
                meleeSweepDirection
        );
        playerInImmediateDanger = MaggotKingArenaSolver.isPlayerInImmediateDanger(snapshot);
        MaggotKingArenaSolver.SafeTileRecommendation rec =
                MaggotKingArenaSolver.recommendTile(snapshot, config.showBileGroupingTile());
        recommendedTileRecommendation = rec;
        recommendedSafeTile = rec != null ? rec.getTargetTile() : null;
    }

    public boolean isFightActive()
    {
        return bossNpc != null
                && !combatTracker.isBossDying()
                && corpseNpc == null
                && localPlayerAlive
                && !recentlyDiedInLair;
    }

    private boolean isInLairInstance()
    {
        WorldView wv = client.getTopLevelWorldView();
        return wv != null && wv.isInstance() && (bossNpc != null || corpseNpc != null || isInLairRegion(getPlayerWorldLocation()));
    }

    private boolean isInLairRegion(WorldPoint wp)
    {
        return wp != null && wp.getRegionID() == MaggotKingIds.REGION_LAIR_TEMPLATE;
    }

    private WorldPoint getPlayerWorldLocation()
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return null;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv != null && wv.isInstance())
        {
            LocalPoint lp = local.getLocalLocation();
            if (lp != null)
            {
                return WorldPoint.fromLocalInstance(client, lp);
            }
        }
        return local.getWorldLocation();
    }

    public List<MaggotKingSupplyCalculator.SupplyStatus> getSupplyStatuses()
    {
        return cachedSupplyStatuses;
    }

    private void triggerDebouncedAlert()
    {
        if (!config.enableSoundAlerts())
        {
            return;
        }
        if (lastSoundAlertTick != Integer.MIN_VALUE && (totalTicks - lastSoundAlertTick) < ALERT_DEBOUNCE_TICKS)
        {
            return;
        }
        lastSoundAlertTick = totalTicks;
        Rs2SoundAlert.triggerAlert();
    }

    private static <T> void toggleSet(Set<T> set, T item, boolean add)
    {
        if (add)
        {
            set.add(item);
        }
        else
        {
            set.remove(item);
        }
    }
}
