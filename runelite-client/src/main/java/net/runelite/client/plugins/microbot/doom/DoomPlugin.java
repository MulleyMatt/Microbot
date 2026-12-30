package net.runelite.client.plugins.microbot.doom;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Constants;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.HeadIcon;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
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
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.doom.overlays.DoomFlashOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomHudOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomSceneOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spells;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@PluginDescriptor(
        name = "Doom of Mokhaiotl Helper",
        description = "Doom of Mokhaiotl delve helper with debounced auto-prayer, phase/larva gear switching, auto-eat/brew/restore, dynamic safe tiles, Rockblock markers, and Bank/GE prep",
        tags = {"user", "doom", "mokhaiotl", "delve", "osto-ayak", "pvm", "boss", "helper"},
        enabledByDefault = false
)
public class DoomPlugin extends Plugin
{
    public static final Set<Integer> ALL_DOOM_BOSS_IDS = ImmutableSet.of(
            NpcID.DOM_BOSS,
            NpcID.DOM_BOSS_SHIELDED,
            NpcID.DOM_BOSS_BURROWED
    );

    public static final Set<Integer> LARVA_NPC_IDS = ImmutableSet.of(
            NpcID.DOM_DEMONIC_ENERGY,
            NpcID.DOM_DEMONIC_ENERGY_RANGE,
            NpcID.DOM_DEMONIC_ENERGY_MAGE,
            NpcID.DOM_DEMONIC_ENERGY_MELEE,
            NpcID.DOM_DEMONIC_ENERGY_GIANT_RANGE,
            NpcID.DOM_DEMONIC_ENERGY_GIANT_MAGE
    );

    public static final Set<Integer> FALLING_ROCK_DEBRIS_IDS = ImmutableSet.of(
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE01,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE02,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE03,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE04,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE05,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE06,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE07,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE08,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT01,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT02,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT03,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT04,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT05,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT06,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT07,
            SpotanimID.VFX_ROCK_PROJECTILE_PROJECTILE_ALT08,
            SpotanimID.VFX_ROCK_PROJECTILE_IMPACT
    );

    public static final Set<Integer> ROCK_LAUNCH_PROJECTILE_IDS = ImmutableSet.of(
            SpotanimID.VFX_ROCK_PROJECTILE_LAUNCH_RANGE,
            SpotanimID.VFX_ROCK_PROJECTILE_LAUNCH_MAGIC
    );

    public static final Set<Integer> ACID_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.DOM_ACIDPOOL,
            ObjectID1.DOM_ACIDPOOL_DIAGONAL
    );

    public static final Set<Integer> SOLID_ROCK_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.DOM_ROCK,
            ObjectID1.DOM_ROCK_BLOCKRANGE
    );

    public static final Set<Integer> DESCEND_HOLE_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.DOM_DESCEND_HOLE,
            ObjectID1.DOM_DESCEND_HOLE_UNIQUE
    );

    public static final int SHOCKWAVE_PREP_TICKS = 20;
    public static final int BEAM_CHARGE_TICKS = 13;
    public static final int CAR_SLAM_WINDUP_TICKS = 6;
    public static final int DEATH_CHARGE_REQUIRED_MAGIC = 80;
    public static final int DEATH_CHARGE_COOLDOWN_TICKS = 5;
    public static final int MECHANIC_ALERT_COOLDOWN_TICKS = 3;
    public static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    public static final int LARVA_LOCK_MIN_HOLD_TICKS = 2;
    public static final int CRYSTAL_HALBERD_SPEC_ENERGY_RAW = 300;
    public static final int SPEC_TOGGLE_COOLDOWN_TICKS = 2;
    public static final long OVERHEAD_PRAYER_RETRY_COOLDOWN_MS = 250L;
    public static final int MAX_DROPPED_OVERHEAD_RETRIES_PER_TICK = 2;
    public static final long DROPPED_OVERHEAD_RETRY_MIN_SPACING_MS = 100L;
    public static final int MELEE_LINGER_ALERT_TICKS = 2;

    public static final Set<Integer> CRYSTAL_HALBERD_ITEM_IDS = ImmutableSet.of(
            ItemID.CRYSTAL_HALBERD,
            ItemID.CRYSTAL_HALBERD_2500,
            ItemID.CRYSTAL_HALBERD_NEW,
            ItemID.CRYSTAL_HALBERD_1000,
            ItemID.CRYSTAL_HALBERD_900,
            ItemID.CRYSTAL_HALBERD_800,
            ItemID.CRYSTAL_HALBERD_700,
            ItemID.CRYSTAL_HALBERD_600,
            ItemID.CRYSTAL_HALBERD_500,
            ItemID.CRYSTAL_HALBERD_400,
            ItemID.CRYSTAL_HALBERD_300,
            ItemID.CRYSTAL_HALBERD_200,
            ItemID.CRYSTAL_HALBERD_100,
            ItemID.NZONE_CRYSTAL_HALBERD_NEW,
            ItemID.NZONE_CRYSTAL_HALBERD_1000,
            ItemID.NZONE_CRYSTAL_HALBERD_900,
            ItemID.NZONE_CRYSTAL_HALBERD_800,
            ItemID.NZONE_CRYSTAL_HALBERD_700,
            ItemID.NZONE_CRYSTAL_HALBERD_600,
            ItemID.NZONE_CRYSTAL_HALBERD_500,
            ItemID.NZONE_CRYSTAL_HALBERD_400,
            ItemID.NZONE_CRYSTAL_HALBERD_300,
            ItemID.NZONE_CRYSTAL_HALBERD_200,
            ItemID.NZONE_CRYSTAL_HALBERD_100
    );

    private static final int BLOCKED_TILE_MASK =
            CollisionDataFlag.BLOCK_MOVEMENT_FULL
                    | CollisionDataFlag.BLOCK_MOVEMENT_OBJECT
                    | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR;

    private static final Pattern DELVE_LEVEL_PATTERN = Pattern.compile("delve\\s+(?:level\\s+)?(\\d+)", Pattern.CASE_INSENSITIVE);

    @Value
    public static class IncomingOrbThreat
    {
        Prayer prayer;
        int remainingCycles;
        int spawnOrder;
    }

    @Getter
    public static class TrackedOrb
    {
        private final Projectile projectile;
        private final Prayer requiredPrayer;
        private final int spawnTick;
        private final int spawnOrder;

        public TrackedOrb(Projectile projectile, Prayer requiredPrayer, int spawnTick, int spawnOrder)
        {
            this.projectile = projectile;
            this.requiredPrayer = requiredPrayer;
            this.spawnTick = spawnTick;
            this.spawnOrder = spawnOrder;
        }
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private DoomConfig config;

    @Inject
    private DoomSupplyCalculator supplyCalculator;

    @Inject
    private DoomBankInterface bankInterface;

    @Inject
    private DoomGrandExchangeInterface geInterface;

    @Inject
    private DoomHudOverlay hudOverlay;

    @Inject
    private DoomSceneOverlay sceneOverlay;

    @Inject
    private DoomPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private DoomWidgetOverlay widgetOverlay;

    @Inject
    private DoomFlashOverlay flashOverlay;

    @Getter(AccessLevel.PACKAGE)
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer(OVERHEAD_PRAYER_RETRY_COOLDOWN_MS);

    @Getter(AccessLevel.PACKAGE)
    private final HelperPrayerDebouncer offensivePrayerDebouncer = new HelperPrayerDebouncer();

    @Getter(AccessLevel.PACKAGE)
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();

    @Getter(AccessLevel.PACKAGE)
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();

    @Getter(AccessLevel.PACKAGE)
    private final DoomGearSwitcher gearSwitcher = new DoomGearSwitcher();

    @Getter(AccessLevel.PACKAGE)
    private final DoomConsumablesHelper consumablesHelper = new DoomConsumablesHelper();

    @Getter(AccessLevel.PACKAGE)
    private final DoomHumanizer humanizer = new DoomHumanizer();

    @Getter(AccessLevel.PACKAGE)
    private final DoomHumanizedInput humanizedInput = new DoomHumanizedInput();

    public DoomPlugin()
    {
        prayerDebouncer.setToggleActionForTest(this::dispatchOverheadOrPostKillPrayer);
        offensivePrayerDebouncer.setToggleActionForTest(this::dispatchOffensivePrayer);
    }

    Function<DoomConfig.OffensivePrayerMode, Rs2PrayerEnum> offensivePrayerSelector = style ->
    {
        if (style == DoomConfig.OffensivePrayerMode.MELEE)
        {
            return Rs2Prayer.getBestMeleePrayer();
        }
        if (style == DoomConfig.OffensivePrayerMode.MAGIC)
        {
            return Rs2Prayer.getBestMagePrayer();
        }
        return Rs2Prayer.getBestRangePrayer();
    };

    @Getter
    private boolean inDoomArena;

    @Getter
    private boolean inActiveFight;

    @Getter
    private int delveLevel = 1;

    @Getter
    private volatile int activeArenaRegionId = DoomArenaSolver.DOOM_ARENA_REGION_ID;

    @Getter
    private volatile int consecutiveMeleeRangeTicks;

    @Getter
    private DoomPhase phase = DoomPhase.IDLE;

    @Getter
    private NPC doomNpc;

    @Getter
    private NPC earthenShieldNpc;

    @Getter
    private NPC targetedLarvaNpc;

    @Getter
    private final List<NPC> volatileEarthNpcs = new ArrayList<>();

    @Getter
    private final List<NPC> larvaNpcs = new ArrayList<>();

    @Getter
    private final Set<WorldPoint> fallingRockTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> previousRockShadowTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> acidTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> solidRockTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> earthenShieldSafeTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> carTrampleLaneTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> halberdSafeDragRingTiles = new LinkedHashSet<>();

    @Getter
    private WorldPoint carEyeTemplate;

    @Getter
    private DoomArenaSolver.SafeTileRecommendation safeTileRecommendation;

    @Getter
    private DoomGearSwitcher.GearRole desiredGearRole = DoomGearSwitcher.GearRole.MAIN_RANGED;

    @Getter
    private boolean needFreeSlotForTwoHandedSwitch;

    @Getter
    private boolean meleePunishActive;

    @Getter
    private volatile int beamTicksRemaining;

    @Getter
    private volatile int carSlamTicksRemaining;

    @Getter
    private volatile DoomGearSwitcher.GearRole hudGearRole = DoomGearSwitcher.GearRole.MAIN_RANGED;

    @Getter
    private int shockwaveTicksRemaining;

    @Getter
    private int equippedWeaponId = -1;

    @Getter
    private String equippedWeaponName;

    @Getter
    private boolean wearingWeapon;

    @Getter
    private boolean wearingOffhand;

    @Getter
    private int emptyInventorySlots = 28;

    private final List<TrackedOrb> trackedOrbs = new ArrayList<>();
    private final List<Projectile> rockLaunchProjectiles = new ArrayList<>();
    private final Map<WorldPoint, Integer> projectileRockTargetCycles = new HashMap<>();
    private final List<DoomGearSwitcher.InventoryItemSnapshot> cachedInventorySnapshots = new ArrayList<>();
    private final List<DoomGearSwitcher.WornItemSnapshot> cachedWornSnapshots = new ArrayList<>();
    private final Set<Integer> cachedInventoryItemIds = new HashSet<>();

    @Getter
    private volatile Map<Integer, DoomGearSwitcher.WeaponStyleHighlight> manualWeaponStyleHighlights = Collections.emptyMap();

    @Getter(AccessLevel.PACKAGE)
    private DoomGearSwitcher.GearRole lockedLarvaRole;

    private Prayer lastOrbPrayer;
    private Prayer expectedActiveOverhead;
    private boolean wasOverheadActiveLastTick;
    private boolean shockwaveActiveAnim;
    private boolean pendingPrayerUrgentRetry;
    private int droppedOverheadRetriesThisTick;
    private long lastDroppedOverheadRetryMs;
    private int beamStartedTick = Integer.MIN_VALUE;
    private int carSlamStartedTick = Integer.MIN_VALUE;
    private boolean carSlamLatchActive;
    private int totalTicks;
    private int orbSequenceCounter;
    private int lastLarvaLockTick = Integer.MIN_VALUE;
    private int previousRockShadowExpiryTick = -1;
    private int lastRockWaveRotationTick = -1;
    private int lastRockShatterTick = -10;
    private int lastDeathChargeCastTick = -DEATH_CHARGE_COOLDOWN_TICKS;
    private int lastSpecToggleTick = -SPEC_TOGGLE_COOLDOWN_TICKS;
    private int lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;
    private int lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;

    // Client-thread-only dispatch context read inside HelperPrayerDebouncer callback
    private boolean pendingPrayerDesiredActive = true;
    private int pendingPrayerRemainingCycles = -1;
    private boolean pendingPrayerIsPostKill = false;
    private int pendingPostKillStaggerIndex = 0;

    @Provides
    DoomConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(DoomConfig.class);
    }

    private HelperHumanizationProfile resolveHumanizationProfile()
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
    }

    @Override
    protected void startUp()
    {
        resetAllState();
        if (overlayManager != null)
        {
            overlayManager.add(hudOverlay);
            overlayManager.add(sceneOverlay);
            overlayManager.add(prayerHelperOverlay);
            overlayManager.add(widgetOverlay);
            overlayManager.add(flashOverlay);
        }
        clientThread.invokeLater(() ->
        {
            if (bankInterface.isBankOpen())
            {
                bankInterface.init();
            }
            if (geInterface.isAtGrandExchange())
            {
                geInterface.init();
            }
            if (client != null && client.getGameState() == GameState.LOGGED_IN)
            {
                refreshCachedInventoryAndEquipment();
            }
        });
    }

    @Override
    protected void shutDown()
    {
        humanizedInput.shutdown();
        if (overlayManager != null)
        {
            overlayManager.remove(hudOverlay);
            overlayManager.remove(sceneOverlay);
            overlayManager.remove(prayerHelperOverlay);
            overlayManager.remove(widgetOverlay);
            overlayManager.remove(flashOverlay);
        }
        clientThread.invokeLater(() ->
        {
            bankInterface.destroy();
            geInterface.destroy();
            if (client != null)
            {
                client.clearHintArrow();
            }
        });
        resetAllState();
    }

    private void resetFightOnly()
    {
        humanizedInput.cancelFightPending();
        inActiveFight = false;
        phase = DoomPhase.IDLE;
        doomNpc = null;
        earthenShieldNpc = null;
        targetedLarvaNpc = null;
        lockedLarvaRole = null;
        lastLarvaLockTick = Integer.MIN_VALUE;
        volatileEarthNpcs.clear();
        larvaNpcs.clear();
        trackedOrbs.clear();
        rockLaunchProjectiles.clear();
        projectileRockTargetCycles.clear();
        projectileTracker.clear();
        fallingRockTiles.clear();
        previousRockShadowTiles.clear();
        earthenShieldSafeTiles.clear();
        carTrampleLaneTiles.clear();
        halberdSafeDragRingTiles.clear();
        carEyeTemplate = null;
        safeTileRecommendation = null;
        clearMeleePunishBeam();
        clearCarSlamCountdown();
        shockwaveActiveAnim = false;
        shockwaveTicksRemaining = 0;
        lastOrbPrayer = null;
        expectedActiveOverhead = null;
        wasOverheadActiveLastTick = false;
        pendingPrayerUrgentRetry = false;
        droppedOverheadRetriesThisTick = 0;
        lastDroppedOverheadRetryMs = 0L;
        consecutiveMeleeRangeTicks = 0;
        needFreeSlotForTwoHandedSwitch = false;
        desiredGearRole = DoomGearSwitcher.GearRole.MAIN_RANGED;
        hudGearRole = DoomGearSwitcher.GearRole.MAIN_RANGED;
        prayerDebouncer.reset();
        offensivePrayerDebouncer.reset();
        gearSwitcher.reset();
        consumablesHelper.reset();
        lastSpecToggleTick = -SPEC_TOGGLE_COOLDOWN_TICKS;
    }

    private void resetAllState()
    {
        humanizedInput.cancelAllPending();
        humanizedInput.clearWidgetBoundsCache();
        humanizer.resetSession();
        resetFightOnly();
        inDoomArena = false;
        delveLevel = 1;
        activeArenaRegionId = DoomArenaSolver.DOOM_ARENA_REGION_ID;
        acidTiles.clear();
        solidRockTiles.clear();
        cachedInventorySnapshots.clear();
        cachedWornSnapshots.clear();
        cachedInventoryItemIds.clear();
        manualWeaponStyleHighlights = Collections.emptyMap();
        equippedWeaponId = -1;
        equippedWeaponName = null;
        wearingWeapon = false;
        wearingOffhand = false;
        emptyInventorySlots = 28;
    }

    // =========================================================================
    // RuneLite Event Subscriptions
    // =========================================================================

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (event == null || !DoomConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        String key = event.getKey();
        if ("humanizationProfile".equals(key) || "humanizeSwitchTabsAndMouse".equals(key))
        {
            humanizedInput.cancelAllPending();
            if (!resolveHumanizationProfile().isEnabled())
            {
                humanizer.getCore().resetAttentionForOff();
                humanizedInput.restoreMouseSpeed();
            }
        }
        else if ("mainRangedGear".equals(key)
                || "meleePunishGear".equals(key)
                || "shieldDemonbaneGear".equals(key)
                || "meleeLarvaGear".equals(key)
                || "magicLarvaGear".equals(key)
                || "rangedLarvaGear".equals(key)
                || "carPhaseGear".equals(key))
        {
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshManualWeaponStyleHighlights);
            }
            else
            {
                refreshManualWeaponStyleHighlights();
            }
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState state = event.getGameState();
        if (state == GameState.LOGIN_SCREEN || state == GameState.CONNECTION_LOST || state == GameState.HOPPING)
        {
            resetAllState();
        }
        else if (state == GameState.LOADING)
        {
            humanizedInput.cancelFightPending();
            trackedOrbs.clear();
            rockLaunchProjectiles.clear();
            projectileRockTargetCycles.clear();
            projectileTracker.clear();
            fallingRockTiles.clear();
            previousRockShadowTiles.clear();
            acidTiles.clear();
            solidRockTiles.clear();
            earthenShieldSafeTiles.clear();
            carTrampleLaneTiles.clear();
            carEyeTemplate = null;
            clearMeleePunishBeam();
            clearCarSlamCountdown();
            prayerDebouncer.reset();
            offensivePrayerDebouncer.reset();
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
        if (ALL_DOOM_BOSS_IDS.contains(id))
        {
            inDoomArena = true;
            doomNpc = npc;
            updateDelveLevelFromNpc(npc);
            if (id != NpcID.DOM_BOSS)
            {
                clearMeleePunishBeam();
            }
            if (id != NpcID.DOM_BOSS_BURROWED)
            {
                clearCarSlamCountdown();
            }
            activateFightIfNeeded();
        }
        else if (id == NpcID.DOM_SHOCKWAVE_PATH_NODE)
        {
            if (volatileEarthNpcs.isEmpty())
            {
                shockwaveTicksRemaining = SHOCKWAVE_PREP_TICKS;
                triggerMechanicSoundAlert();
            }
            if (!volatileEarthNpcs.contains(npc))
            {
                volatileEarthNpcs.add(npc);
            }
        }
        else if (id == NpcID.DOM_SHOCKWAVE_SHIELD)
        {
            earthenShieldNpc = npc;
        }
        else if (LARVA_NPC_IDS.contains(id) && !larvaNpcs.contains(npc))
        {
            larvaNpcs.add(npc);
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
        if (ALL_DOOM_BOSS_IDS.contains(npc.getId()))
        {
            doomNpc = npc;
            updateDelveLevelFromNpc(npc);
            if (npc.getId() != NpcID.DOM_BOSS)
            {
                clearMeleePunishBeam();
            }
            if (npc.getId() != NpcID.DOM_BOSS_BURROWED)
            {
                clearCarSlamCountdown();
            }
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
        if (npc == targetedLarvaNpc)
        {
            targetedLarvaNpc = null;
        }
        larvaNpcs.remove(npc);
        volatileEarthNpcs.remove(npc);
        if (npc == earthenShieldNpc)
        {
            earthenShieldNpc = null;
        }
        if (npc == doomNpc && findLivingDoomBossInScene() == null)
        {
            onDelveCompleted();
        }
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
        if (!ALL_DOOM_BOSS_IDS.contains(npc.getId()))
        {
            return;
        }
        doomNpc = npc;
        int anim = npc.getAnimation();
        if ((anim == AnimationID.DOM_BEAM_CHARGE || anim == AnimationID.DOM_BEAM_CHARGE_LOOP)
                && npc.getId() == NpcID.DOM_BOSS)
        {
            startMeleePunishBeam();
            activateFightIfNeeded();
            handleAutoGearSwitch();
        }
        else if (anim == AnimationID.DOM_BEAM_CANCEL || anim == AnimationID.DOM_BEAM_FIRE)
        {
            if (meleePunishActive)
            {
                clearMeleePunishBeam();
                handleAutoGearSwitch();
            }
        }
        else if (anim == AnimationID.DOM_BURROWED_EXPLOSION && npc.getId() == NpcID.DOM_BOSS_BURROWED)
        {
            startCarSlamCountdown();
        }
        else if (anim == AnimationID.DOM_AREA_CHARGE || anim == AnimationID.DOM_AREA_CHARGE_LOOP)
        {
            shockwaveActiveAnim = true;
        }
        else if (anim == AnimationID.DOM_DESPAWN)
        {
            onDelveCompleted();
        }
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        if (client == null || event.getActor() == null)
        {
            return;
        }
        Actor actor = event.getActor();
        if (actor == doomNpc && doomNpc != null)
        {
            if (doomNpc.hasSpotAnim(SpotanimID.VFX_BEAM_CHARGE_UP_01) && doomNpc.getId() == NpcID.DOM_BOSS)
            {
                startMeleePunishBeam();
                handleAutoGearSwitch();
            }
            else if (doomNpc.hasSpotAnim(SpotanimID.VFX_DOOM_MOUND_BEAM_CANCEL))
            {
                clearMeleePunishBeam();
                handleAutoGearSwitch();
            }
            return;
        }

        if (inActiveFight && actor == client.getLocalPlayer())
        {
            Player local = client.getLocalPlayer();
            if (local == null)
            {
                return;
            }
            Prayer impactedStyle = null;
            for (int spotId : IMPACT_SPOTANIM_IDS)
            {
                if (local.hasSpotAnim(spotId))
                {
                    impactedStyle = prayerForImpactSpotanimId(spotId);
                    break;
                }
            }
            if (impactedStyle != null && !trackedOrbs.isEmpty())
            {
                TrackedOrb front = getFrontTrackedOrb();
                if (front != null && front.getRequiredPrayer() == impactedStyle
                        && front.getProjectile() != null && front.getProjectile().getRemainingCycles() <= 15)
                {
                    trackedOrbs.remove(front);
                    handleAutoOverheadPrayer();
                }
            }
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        Projectile p = event.getProjectile();
        if (p == null || client == null)
        {
            return;
        }

        int id = p.getId();
        if (ROCK_LAUNCH_PROJECTILE_IDS.contains(id))
        {
            activateFightIfNeeded();
            if (projectileTracker.markHandledIfNew(p))
            {
                rockLaunchProjectiles.add(p);
                if (delveLevel >= 8 && lastRockWaveRotationTick != totalTicks && !fallingRockTiles.isEmpty())
                {
                    previousRockShadowTiles.clear();
                    previousRockShadowTiles.addAll(fallingRockTiles);
                    previousRockShadowExpiryTick = totalTicks + 7;
                    lastRockWaveRotationTick = totalTicks;
                }
            }
            return;
        }

        if (FALLING_ROCK_DEBRIS_IDS.contains(id))
        {
            WorldPoint targetTemplate = toTemplateWorldPoint(p.getTarget());
            if (targetTemplate != null)
            {
                projectileRockTargetTilesCyclePut(targetTemplate, p.getEndCycle());
            }
            return;
        }

        Prayer required = prayerForProjectileId(id);
        if (required == null)
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (p.getTargetActor() != null && local != null && p.getTargetActor() != local)
        {
            return;
        }

        activateFightIfNeeded();

        if (!projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        for (TrackedOrb existing : trackedOrbs)
        {
            if (existing.getProjectile() == p)
            {
                return;
            }
        }

        trackedOrbs.add(new TrackedOrb(p, required, totalTicks, orbSequenceCounter++));
        lastOrbPrayer = required;
        handleAutoOverheadPrayer();
    }

    private void projectileRockTargetTilesCyclePut(WorldPoint tile, int endCycle)
    {
        Integer existing = projectileRockTargetCycles.get(tile);
        if (existing == null || endCycle > existing)
        {
            projectileRockTargetCycles.put(tile, endCycle);
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject obj = event.getGraphicsObject();
        if (obj == null || !inDoomArena)
        {
            return;
        }
        int id = obj.getId();
        WorldPoint template = toTemplateWorldPoint(obj.getLocation());
        if (template == null)
        {
            return;
        }
        if (id == SpotanimID.VFX_DOOM_BOSS_BURROWED_MOVEMENT_TELEGRAPH
                || id == SpotanimID.VFX_DOOM_BOSS_BURROWED_TELEGRAPH_SPAWN)
        {
            carEyeTemplate = template;
        }
        else if (FALLING_ROCK_DEBRIS_IDS.contains(id))
        {
            fallingRockTiles.add(template);
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (ACID_OBJECT_IDS.contains(id))
        {
            inDoomArena = true;
            WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
            if (wp != null)
            {
                acidTiles.add(wp);
            }
        }
        else if (SOLID_ROCK_OBJECT_IDS.contains(id))
        {
            inDoomArena = true;
            WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
            if (wp != null)
            {
                solidRockTiles.add(wp);
            }
        }
        else if (DESCEND_HOLE_OBJECT_IDS.contains(id))
        {
            inDoomArena = true;
            if (inActiveFight && findLivingDoomBossInScene() == null)
            {
                onDelveCompleted();
            }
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
        if (ACID_OBJECT_IDS.contains(id))
        {
            WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
            if (wp != null)
            {
                acidTiles.remove(wp);
            }
        }
        else if (SOLID_ROCK_OBJECT_IDS.contains(id))
        {
            WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
            if (wp != null)
            {
                solidRockTiles.remove(wp);
            }
        }
    }

    @Subscribe
    public void onInteractingChanged(InteractingChanged event)
    {
        if (client == null || event.getSource() != client.getLocalPlayer())
        {
            return;
        }
        Actor target = event.getTarget();
        if (target instanceof NPC)
        {
            NPC npc = (NPC) target;
            if (LARVA_NPC_IDS.contains(npc.getId()) && !npc.isDead())
            {
                lockLarvaTarget(npc);
                handleAutoGearSwitch();
            }
        }
        // Do NOT clear targetedLarvaNpc/lockedLarvaRole on null interaction or boss auto-retaliate:
        // equipping a weapon cancels combat interaction in OSRS, which would otherwise snap straight back to bow.
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
        {
            return;
        }
        String clean = Text.removeTags(event.getMessage());
        Matcher matcher = DELVE_LEVEL_PATTERN.matcher(clean);
        if (matcher.find())
        {
            try
            {
                int parsed = Integer.parseInt(matcher.group(1));
                if (parsed >= 1)
                {
                    delveLevel = parsed;
                }
            }
            catch (NumberFormatException ignored)
            {
            }
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (droppedOverheadRetriesThisTick < MAX_DROPPED_OVERHEAD_RETRIES_PER_TICK)
        {
            long nowMs = System.currentTimeMillis();
            if (nowMs - lastDroppedOverheadRetryMs >= DROPPED_OVERHEAD_RETRY_MIN_SPACING_MS)
            {
                Rs2PrayerEnum droppedPrayer = humanizedInput.pollDroppedOverheadRetry();
                if (droppedPrayer != null)
                {
                    droppedOverheadRetriesThisTick++;
                    lastDroppedOverheadRetryMs = nowMs;
                    prayerDebouncer.clearPrayer(droppedPrayer);
                    pendingPrayerUrgentRetry = true;
                    try
                    {
                        handleAutoOverheadPrayer();
                    }
                    finally
                    {
                        pendingPrayerUrgentRetry = false;
                    }
                }
            }
        }
        boolean rockRemoved = pruneExpiredRockLaunches();
        if (rockRemoved)
        {
            lastRockShatterTick = totalTicks;
        }
        boolean orbRemoved = pruneExpiredOrbs();
        if (rockRemoved || orbRemoved)
        {
            handleAutoOverheadPrayer();
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        totalTicks++;
        droppedOverheadRetriesThisTick = 0;
        refreshCachedInventoryAndEquipment();
        refreshArenaAndEntities();

        if (!inDoomArena)
        {
            if (inActiveFight)
            {
                resetFightOnly();
            }
            return;
        }

        HelperHumanizationProfile humanizationProfile = resolveHumanizationProfile();
        if (client.getLocalPlayer() != null)
        {
            humanizer.ensurePersonalityForAccount(client.getLocalPlayer().getName());
        }
        humanizer.onActivityTick(totalTicks, humanizationProfile);
        humanizedInput.refreshWidgetBoundsCache(client);

        syncDelveLevelFromEndUi();
        syncExpectedActiveOverhead();
        projectileTracker.pruneExpired();
        if (pruneExpiredRockLaunches())
        {
            lastRockShatterTick = totalTicks;
        }
        pruneExpiredOrbs();

        if (previousRockShadowExpiryTick > 0 && totalTicks > previousRockShadowExpiryTick)
        {
            previousRockShadowTiles.clear();
            previousRockShadowExpiryTick = -1;
        }

        refreshPhaseAndTimers();
        refreshSceneHazardsAndSafeTiles();

        if (inActiveFight && !isEndLevelUiOpen())
        {
            updateMeleeLingerAlert();
            handleAutoPrayers();
            handleAutoGearSwitch();
            handleAutoCrystalHalberdSpec();
            handleAutoConsumables();
            handleAutoDeathCharge();
            checkLowPrayerAlert();
        }
        else
        {
            consecutiveMeleeRangeTicks = 0;
        }
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (config == null || client == null || !inDoomArena)
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        if (config.shiftClickWalkHere() && client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            if (swapWalkHereOverDoom(client.getMenu()))
            {
                return;
            }
        }
        if (config.prioritizeLarvaeLeftClick())
        {
            swapLarvaAttackToTop(client.getMenu());
        }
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
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        bankInterface.handleClick(event);

        if (!inDoomArena || event == null)
        {
            return;
        }

        String option = Text.removeTags(event.getMenuOption());
        if ("Attack".equalsIgnoreCase(option))
        {
            NPC targetNpc = event.getMenuEntry() != null ? event.getMenuEntry().getNpc() : null;
            if (targetNpc != null)
            {
                if (LARVA_NPC_IDS.contains(targetNpc.getId()) && !targetNpc.isDead())
                {
                    lockLarvaTarget(targetNpc);
                    handleAutoGearSwitch();
                }
                else if (ALL_DOOM_BOSS_IDS.contains(targetNpc.getId())
                        || targetNpc.getId() == NpcID.DOM_SHOCKWAVE_PATH_NODE)
                {
                    clearLarvaLock();
                    handleAutoGearSwitch();
                }
            }
        }
        else if ("Wield".equalsIgnoreCase(option)
                || "Wear".equalsIgnoreCase(option)
                || "Equip".equalsIgnoreCase(option))
        {
            int itemId = event.getMenuEntry() != null ? event.getMenuEntry().getItemId() : -1;
            String targetName = event.getMenuEntry() != null ? Text.removeTags(event.getMenuEntry().getTarget()) : "";
            if (itemId > 0 || !targetName.isEmpty())
            {
                List<String> magicEntries = getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAGIC_LARVA);
                List<String> meleeEntries = getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_LARVA);
                List<String> mainEntries = getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAIN_RANGED);
                if (!larvaNpcs.isEmpty()
                        && DoomGearSwitcher.matchesAnyConfiguredEntry(magicEntries, itemId, targetName)
                        && !DoomGearSwitcher.matchesAnyConfiguredEntry(mainEntries, itemId, targetName))
                {
                    lockedLarvaRole = DoomGearSwitcher.GearRole.MAGIC_LARVA;
                    lastLarvaLockTick = totalTicks;
                }
                else if (!larvaNpcs.isEmpty()
                        && DoomGearSwitcher.matchesAnyConfiguredEntry(meleeEntries, itemId, targetName)
                        && !DoomGearSwitcher.matchesAnyConfiguredEntry(mainEntries, itemId, targetName))
                {
                    lockedLarvaRole = DoomGearSwitcher.GearRole.MELEE_LARVA;
                    lastLarvaLockTick = totalTicks;
                }
                else if (DoomGearSwitcher.matchesAnyConfiguredEntry(mainEntries, itemId, targetName))
                {
                    clearLarvaLock();
                }
            }
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        bankInterface.onItemContainerChanged(event);
        if (event != null && (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN))
        {
            refreshCachedInventoryAndEquipment();
            if (event.getContainerId() == InventoryID.WORN && inActiveFight && !isEndLevelUiOpen())
            {
                handleAutoCrystalHalberdSpec();
            }
        }
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        bankInterface.onWidgetLoaded(event);
        if (event != null && event.getGroupId() == InterfaceID.DOM_END_LEVEL_UI)
        {
            onDelveCompleted();
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        bankInterface.onWidgetClosed(event);
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }

    // =========================================================================
    // Arena, Entity & Phase State
    // =========================================================================

    private void refreshArenaAndEntities()
    {
        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        WorldView topWv = client.getTopLevelWorldView();
        boolean inInstance = topWv != null && topWv.isInstance();
        boolean inRegion = DoomArenaSolver.isInDoomArenaRegion(playerTemplate, inInstance);
        if (inRegion)
        {
            activeArenaRegionId = playerTemplate.getRegionID();
        }

        doomNpc = findLivingDoomBossInScene();
        earthenShieldNpc = null;
        volatileEarthNpcs.clear();
        larvaNpcs.clear();

        WorldView wv = client.getTopLevelWorldView();
        if (wv != null)
        {
            for (NPC npc : wv.npcs())
            {
                if (npc == null || npc.isDead())
                {
                    continue;
                }
                int id = npc.getId();
                if (id == NpcID.DOM_SHOCKWAVE_PATH_NODE)
                {
                    volatileEarthNpcs.add(npc);
                }
                else if (id == NpcID.DOM_SHOCKWAVE_SHIELD)
                {
                    earthenShieldNpc = npc;
                }
                else if (LARVA_NPC_IDS.contains(id))
                {
                    larvaNpcs.add(npc);
                }
            }
        }

        if (targetedLarvaNpc != null && (targetedLarvaNpc.isDead() || !larvaNpcs.contains(targetedLarvaNpc)))
        {
            targetedLarvaNpc = null;
        }
        if (larvaNpcs.isEmpty()
                && lockedLarvaRole != null
                && (totalTicks - lastLarvaLockTick) >= LARVA_LOCK_MIN_HOLD_TICKS)
        {
            lockedLarvaRole = null;
        }

        inDoomArena = inRegion
                || doomNpc != null
                || earthenShieldNpc != null
                || !volatileEarthNpcs.isEmpty()
                || !larvaNpcs.isEmpty()
                || !acidTiles.isEmpty()
                || !solidRockTiles.isEmpty();

        if (doomNpc != null)
        {
            updateDelveLevelFromNpc(doomNpc);
            if (!isEndLevelUiOpen())
            {
                activateFightIfNeeded();
            }
        }
        else if (inActiveFight)
        {
            onDelveCompleted();
        }
    }

    private NPC findLivingDoomBossInScene()
    {
        if (client == null || client.getTopLevelWorldView() == null)
        {
            return null;
        }
        for (NPC npc : client.getTopLevelWorldView().npcs())
        {
            if (npc != null && !npc.isDead() && ALL_DOOM_BOSS_IDS.contains(npc.getId()))
            {
                return npc;
            }
        }
        return null;
    }

    private void activateFightIfNeeded()
    {
        if (!inActiveFight && doomNpc != null && !doomNpc.isDead())
        {
            humanizedInput.cancelPostKillPending();
            inActiveFight = true;
            if (phase == DoomPhase.IDLE || phase == DoomPhase.DELVE_COMPLETE)
            {
                phase = DoomPhase.STANDARD;
            }
            HelperHumanizationProfile profile = resolveHumanizationProfile();
            if (client != null && client.getLocalPlayer() != null)
            {
                humanizer.ensurePersonalityForAccount(client.getLocalPlayer().getName());
            }
            humanizer.onDelveStart(profile);
            if (profile.isEnabled() && config != null && config.humanizeSwitchTabsAndMouse())
            {
                humanizedInput.ensureActiveMouseSpeed(profile);
            }
        }
    }

    private void onDelveCompleted()
    {
        if (!inActiveFight && phase == DoomPhase.DELVE_COMPLETE)
        {
            return;
        }
        humanizer.onDelveCompleted();
        resetFightOnly();
        phase = DoomPhase.DELVE_COMPLETE;
        handlePostKillPrayerDisable();
    }

    private void updateDelveLevelFromNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int inferred = inferDelveLevel(npc.getCombatLevel(), delveLevel);
        if (inferred > 0)
        {
            delveLevel = inferred;
        }
    }

    public static int inferDelveLevel(int combatLevel, int currentDelveLevel)
    {
        switch (combatLevel)
        {
            case 558:
                return 1;
            case 608:
                return 2;
            case 658:
                return 3;
            case 708:
                return 4;
            case 758:
                return 5;
            case 808:
                return 6;
            case 858:
                return 7;
            case 908:
                return Math.max(8, currentDelveLevel);
            default:
                return Math.max(1, currentDelveLevel);
        }
    }

    private void syncDelveLevelFromEndUi()
    {
        if (client == null)
        {
            return;
        }
        Widget header = client.getWidget(InterfaceID.DomEndLevelUi.DELVE_HEADER);
        if (header != null && !header.isHidden() && header.getText() != null)
        {
            Matcher m = DELVE_LEVEL_PATTERN.matcher(Text.removeTags(header.getText()));
            if (m.find())
            {
                try
                {
                    int parsed = Integer.parseInt(m.group(1));
                    if (parsed >= 1)
                    {
                        delveLevel = parsed;
                    }
                }
                catch (NumberFormatException ignored)
                {
                }
            }
        }
    }

    private boolean isEndLevelUiOpen()
    {
        if (client == null)
        {
            return false;
        }
        Widget ui = client.getWidget(InterfaceID.DomEndLevelUi.UNIVERSE);
        return ui != null && !ui.isHidden();
    }

    private void refreshPhaseAndTimers()
    {
        if (shockwaveTicksRemaining > 0)
        {
            if (volatileEarthNpcs.isEmpty() && earthenShieldNpc == null && !shockwaveActiveAnim)
            {
                shockwaveTicksRemaining = 0;
            }
            else
            {
                shockwaveTicksRemaining--;
            }
        }

        if (doomNpc == null)
        {
            return;
        }

        int bossId = doomNpc.getId();
        boolean hasRangeMageOverhead = hasRangeAndMageOverhead(doomNpc.getOverheadSpriteIds());
        if (bossId == NpcID.DOM_BOSS && hasRangeMageOverhead)
        {
            startMeleePunishBeam();
        }
        else if (bossId != NpcID.DOM_BOSS
                || (doomNpc.getAnimation() != AnimationID.DOM_BEAM_CHARGE
                && doomNpc.getAnimation() != AnimationID.DOM_BEAM_CHARGE_LOOP
                && !doomNpc.hasSpotAnim(SpotanimID.VFX_BEAM_CHARGE_UP_01)))
        {
            clearMeleePunishBeam();
        }

        if (meleePunishActive && beamTicksRemaining > 0 && totalTicks > beamStartedTick)
        {
            beamTicksRemaining--;
        }

        if (bossId == NpcID.DOM_BOSS_BURROWED)
        {
            phase = DoomPhase.BURROW_CAR;
            shockwaveActiveAnim = false;
            boolean slamActive = doomNpc.getAnimation() == AnimationID.DOM_BURROWED_EXPLOSION
                    || doomNpc.hasSpotAnim(SpotanimID.VFX_DOM_BURROWED_EXPLOSION);
            if (carSlamTicksRemaining > 0 && totalTicks > carSlamStartedTick)
            {
                carSlamTicksRemaining--;
            }
            if (!slamActive)
            {
                carSlamLatchActive = false;
            }
            else if (!carSlamLatchActive && carSlamTicksRemaining == 0)
            {
                startCarSlamCountdown();
            }
        }
        else if (bossId == NpcID.DOM_BOSS_SHIELDED)
        {
            phase = DoomPhase.SHIELD;
            shockwaveActiveAnim = false;
            clearCarSlamCountdown();
        }
        else if (earthenShieldNpc != null || shockwaveActiveAnim
                || doomNpc.getAnimation() == AnimationID.DOM_AREA_CHARGE
                || doomNpc.getAnimation() == AnimationID.DOM_AREA_CHARGE_LOOP)
        {
            phase = DoomPhase.SHOCKWAVE_ACTIVE;
            clearCarSlamCountdown();
            if (earthenShieldNpc == null
                    && doomNpc.getAnimation() != AnimationID.DOM_AREA_CHARGE
                    && doomNpc.getAnimation() != AnimationID.DOM_AREA_CHARGE_LOOP)
            {
                shockwaveActiveAnim = false;
            }
        }
        else if (!volatileEarthNpcs.isEmpty())
        {
            phase = DoomPhase.SHOCKWAVE_PREP;
            clearCarSlamCountdown();
        }
        else if (meleePunishActive)
        {
            phase = DoomPhase.MELEE_PUNISH;
            clearCarSlamCountdown();
        }
        else
        {
            phase = DoomPhase.STANDARD;
            clearCarSlamCountdown();
        }
    }

    private void startMeleePunishBeam()
    {
        if (!meleePunishActive)
        {
            meleePunishActive = true;
            beamTicksRemaining = BEAM_CHARGE_TICKS;
            beamStartedTick = totalTicks;
            triggerMechanicSoundAlert();
        }
    }

    private void clearMeleePunishBeam()
    {
        meleePunishActive = false;
        beamTicksRemaining = 0;
        beamStartedTick = Integer.MIN_VALUE;
    }

    private void startCarSlamCountdown()
    {
        if (!carSlamLatchActive && carSlamTicksRemaining <= 0)
        {
            carSlamLatchActive = true;
            carSlamTicksRemaining = CAR_SLAM_WINDUP_TICKS;
            carSlamStartedTick = totalTicks;
            triggerMechanicSoundAlert();
        }
    }

    private void clearCarSlamCountdown()
    {
        carSlamTicksRemaining = 0;
        carSlamStartedTick = Integer.MIN_VALUE;
        carSlamLatchActive = false;
    }

    public static boolean hasRangeAndMageOverhead(short[] overheadSpriteIds)
    {
        Set<HeadIcon> styles = extractProtectedStyles(overheadSpriteIds);
        return styles.contains(HeadIcon.RANGED) && styles.contains(HeadIcon.MAGIC);
    }

    public static Set<HeadIcon> extractProtectedStyles(short[] overheadSpriteIds)
    {
        Set<HeadIcon> styles = EnumSet.noneOf(HeadIcon.class);
        if (overheadSpriteIds == null)
        {
            return styles;
        }
        HeadIcon[] allIcons = HeadIcon.values();
        for (short spriteId : overheadSpriteIds)
        {
            if (spriteId < 0 || spriteId >= allIcons.length)
            {
                continue;
            }
            HeadIcon icon = allIcons[spriteId];
            switch (icon)
            {
                case MELEE:
                case DEFLECT_MELEE:
                    styles.add(HeadIcon.MELEE);
                    break;
                case RANGED:
                case DEFLECT_RANGE:
                    styles.add(HeadIcon.RANGED);
                    break;
                case MAGIC:
                case DEFLECT_MAGE:
                    styles.add(HeadIcon.MAGIC);
                    break;
                case RANGE_MAGE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MAGIC);
                    break;
                case RANGE_MELEE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MELEE);
                    break;
                case MAGE_MELEE:
                    styles.add(HeadIcon.MAGIC);
                    styles.add(HeadIcon.MELEE);
                    break;
                case RANGE_MAGE_MELEE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MAGIC);
                    styles.add(HeadIcon.MELEE);
                    break;
                default:
                    break;
            }
        }
        return styles;
    }

    // =========================================================================
    // Hazard & Safe-Tile Refresh
    // =========================================================================

    private void refreshSceneHazardsAndSafeTiles()
    {
        fallingRockTiles.clear();
        int currentCycle = client.getGameCycle();
        projectileRockTargetCycles.entrySet().removeIf(e -> e.getValue() < currentCycle - 10);
        fallingRockTiles.addAll(projectileRockTargetCycles.keySet());

        carEyeTemplate = null;
        WorldView wv = client.getTopLevelWorldView();
        if (wv != null)
        {
            for (GraphicsObject obj : wv.getGraphicsObjects())
            {
                if (obj == null)
                {
                    continue;
                }
                WorldPoint template = toTemplateWorldPoint(obj.getLocation());
                if (template == null)
                {
                    continue;
                }
                int id = obj.getId();
                if (FALLING_ROCK_DEBRIS_IDS.contains(id))
                {
                    fallingRockTiles.add(template);
                }
                else if (id == SpotanimID.VFX_DOOM_BOSS_BURROWED_MOVEMENT_TELEGRAPH
                        || id == SpotanimID.VFX_DOOM_BOSS_BURROWED_TELEGRAPH_SPAWN)
                {
                    carEyeTemplate = template;
                }
            }
        }

        scanSceneObjects();

        WorldPoint bossSw = doomNpc != null ? toTemplateWorldPoint(doomNpc.getWorldLocation()) : null;
        int bossSize = getBossSize();

        halberdSafeDragRingTiles.clear();
        if (bossSw != null)
        {
            halberdSafeDragRingTiles.addAll(DoomArenaSolver.getHalberdSafeDragRingTiles(bossSw, bossSize));
        }

        earthenShieldSafeTiles.clear();
        if (earthenShieldNpc != null && !earthenShieldNpc.isDead())
        {
            WorldPoint shieldSw = toTemplateWorldPoint(earthenShieldNpc.getWorldLocation());
            int shieldSize = earthenShieldNpc.getTransformedComposition() != null
                    ? Math.max(1, earthenShieldNpc.getTransformedComposition().getSize())
                    : 3;
            earthenShieldSafeTiles.addAll(DoomArenaSolver.getEarthenShieldSafeTiles(shieldSw, shieldSize));
        }

        carTrampleLaneTiles.clear();
        if (phase == DoomPhase.BURROW_CAR && bossSw != null && carEyeTemplate != null)
        {
            carTrampleLaneTiles.addAll(DoomArenaSolver.getCarTrampleLaneTiles(bossSw, bossSize, carEyeTemplate));
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        Set<WorldPoint> blockedTiles = buildBlockedArenaTiles();

        safeTileRecommendation = DoomArenaSolver.computeDynamicSafeTiles(
                playerTemplate,
                bossSw,
                bossSize,
                phase,
                delveLevel,
                fallingRockTiles,
                previousRockShadowTiles,
                acidTiles,
                solidRockTiles,
                earthenShieldSafeTiles,
                carTrampleLaneTiles,
                blockedTiles,
                !rockLaunchProjectiles.isEmpty(),
                carSlamTicksRemaining > 0,
                shockwaveTicksRemaining,
                beamTicksRemaining
        );
    }

    private void scanSceneObjects()
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null || wv.getScene() == null)
        {
            return;
        }
        int plane = wv.getPlane();
        Tile[][] tiles = wv.getScene().getTiles()[plane];
        if (tiles == null)
        {
            return;
        }
        acidTiles.clear();
        solidRockTiles.clear();
        for (int x = 0; x < Constants.SCENE_SIZE; x++)
        {
            for (int y = 0; y < Constants.SCENE_SIZE; y++)
            {
                Tile tile = tiles[x][y];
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
                    int id = obj.getId();
                    if (ACID_OBJECT_IDS.contains(id))
                    {
                        WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
                        if (wp != null)
                        {
                            acidTiles.add(wp);
                        }
                    }
                    else if (SOLID_ROCK_OBJECT_IDS.contains(id))
                    {
                        WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
                        if (wp != null)
                        {
                            solidRockTiles.add(wp);
                        }
                    }
                }
            }
        }
    }

    private Set<WorldPoint> buildBlockedArenaTiles()
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return Collections.emptySet();
        }
        CollisionData[] maps = wv.getCollisionMaps();
        int plane = wv.getPlane();
        if (maps == null || plane < 0 || plane >= maps.length || maps[plane] == null)
        {
            return Collections.emptySet();
        }
        int[][] flags = maps[plane].getFlags();
        if (flags == null)
        {
            return Collections.emptySet();
        }

        Set<WorldPoint> blocked = new LinkedHashSet<>();
        for (int sx = 0; sx < Constants.SCENE_SIZE && sx < flags.length; sx++)
        {
            for (int sy = 0; sy < Constants.SCENE_SIZE && sy < flags[sx].length; sy++)
            {
                if ((flags[sx][sy] & BLOCKED_TILE_MASK) != 0)
                {
                    LocalPoint lp = LocalPoint.fromScene(sx, sy, wv);
                    WorldPoint template = toTemplateWorldPoint(lp);
                    if (template != null && DoomArenaSolver.isInDoomArenaRegion(template))
                    {
                        blocked.add(template);
                    }
                }
            }
        }
        return blocked;
    }

    public int getBossSize()
    {
        if (doomNpc != null && doomNpc.getTransformedComposition() != null)
        {
            return Math.max(1, doomNpc.getTransformedComposition().getSize());
        }
        return DoomArenaSolver.DEFAULT_BOSS_SIZE;
    }

    // =========================================================================
    // Coordinate Conversion Helpers (Instanced Arena Support)
    // =========================================================================

    public WorldPoint toTemplateWorldPoint(LocalPoint localPoint)
    {
        if (client == null || localPoint == null)
        {
            return null;
        }
        return WorldPoint.fromLocalInstance(client, localPoint);
    }

    public WorldPoint toTemplateWorldPoint(WorldPoint worldPoint)
    {
        if (client == null || worldPoint == null)
        {
            return null;
        }
        LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), worldPoint);
        return lp != null ? WorldPoint.fromLocalInstance(client, lp) : worldPoint;
    }

    public LocalPoint toInstanceLocalPoint(WorldPoint templatePoint)
    {
        if (client == null || templatePoint == null)
        {
            return null;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return null;
        }
        if (!wv.isInstance())
        {
            return LocalPoint.fromWorld(wv, templatePoint);
        }
        Collection<WorldPoint> instances = WorldPoint.toLocalInstance(wv, templatePoint);
        for (WorldPoint instWp : instances)
        {
            LocalPoint lp = LocalPoint.fromWorld(wv, instWp);
            if (lp != null)
            {
                return lp;
            }
        }
        return null;
    }

    // =========================================================================
    // Prayer Resolution & Client-Thread-Safe Prayer Micro-Assists
    // =========================================================================

    private static final int[] IMPACT_SPOTANIM_IDS = {
            SpotanimID.VFX_STANDARD_IMPACT_MELEE,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01,
            SpotanimID.VFX_STANDARD_IMPACT_MAGIC,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01,
            SpotanimID.VFX_STANDARD_IMPACT_RANGE,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01
    };

    public static Prayer prayerForImpactSpotanimId(int spotanimId)
    {
        if (spotanimId == SpotanimID.VFX_STANDARD_IMPACT_MELEE
                || spotanimId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (spotanimId == SpotanimID.VFX_STANDARD_IMPACT_MAGIC
                || spotanimId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (spotanimId == SpotanimID.VFX_STANDARD_IMPACT_RANGE
                || spotanimId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        return null;
    }

    public static Prayer prayerForProjectileId(int projectileId)
    {
        if (projectileId == SpotanimID.VFX_STANDARD_PROJECTILE_MELEE)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (projectileId == SpotanimID.VFX_STANDARD_PROJECTILE_MAGIC
                || projectileId == SpotanimID.VFX_ROCK_PROJECTILE_SPLIT_MAGIC)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (projectileId == SpotanimID.VFX_STANDARD_PROJECTILE_RANGE
                || projectileId == SpotanimID.VFX_ROCK_PROJECTILE_SPLIT_RANGE)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        return null;
    }

    public List<IncomingOrbThreat> getOrderedOrbThreats()
    {
        List<IncomingOrbThreat> threats = new ArrayList<>(trackedOrbs.size());
        for (TrackedOrb orb : trackedOrbs)
        {
            if (orb.getProjectile() != null && orb.getProjectile().getRemainingCycles() > 0)
            {
                threats.add(new IncomingOrbThreat(
                        orb.getRequiredPrayer(),
                        orb.getProjectile().getRemainingCycles(),
                        orb.getSpawnOrder()
                ));
            }
        }
        return getOrderedIncomingOrbs(threats);
    }

    public static List<IncomingOrbThreat> getOrderedIncomingOrbs(List<IncomingOrbThreat> threats)
    {
        if (threats == null || threats.isEmpty())
        {
            return Collections.emptyList();
        }
        List<IncomingOrbThreat> filtered = new ArrayList<>(threats.size());
        for (IncomingOrbThreat threat : threats)
        {
            if (threat != null && threat.getPrayer() != null && threat.getRemainingCycles() > 0)
            {
                filtered.add(threat);
            }
        }
        filtered.sort(Comparator
                .comparingInt(IncomingOrbThreat::getRemainingCycles)
                .thenComparingInt(IncomingOrbThreat::getSpawnOrder));
        return filtered;
    }

    public int getActiveRockLaunchCount()
    {
        return rockLaunchProjectiles.size();
    }

    public Prayer getRequiredOverheadPrayer()
    {
        return resolveRequiredOverheadPrayer(
                inActiveFight,
                getOrderedOrbThreats(),
                isPlayerAdjacentToBoss(),
                phase,
                lastOrbPrayer
        );
    }

    public static Prayer resolveRequiredOverheadPrayer(
            boolean inActiveFight,
            List<IncomingOrbThreat> activeOrbs,
            boolean inMeleeRange,
            DoomPhase phase,
            Prayer lastOrbPrayer)
    {
        if (!inActiveFight)
        {
            return null;
        }
        List<IncomingOrbThreat> ordered = getOrderedIncomingOrbs(activeOrbs);
        if (!ordered.isEmpty())
        {
            return ordered.get(0).getPrayer();
        }
        if (inMeleeRange && phase != DoomPhase.SHIELD && phase != DoomPhase.BURROW_CAR)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (lastOrbPrayer != null)
        {
            return lastOrbPrayer;
        }
        return Prayer.PROTECT_FROM_MISSILES;
    }

    /**
     * Pure helper: on Delve 8 double rock throws (or single rock shatter), defers activating
     * overhead protection while a launched rock is still about to shatter & wipe prayers
     * before the earliest incoming split projectile hits.
     */
    public static boolean shouldDeferPrayerForPendingRockShatter(
            int frontOrbEndCycle,
            int frontOrbRemainingCycles,
            List<Integer> activeRockLaunchEndCycles)
    {
        if (activeRockLaunchEndCycles == null || activeRockLaunchEndCycles.isEmpty())
        {
            return false;
        }
        if (frontOrbRemainingCycles <= 35)
        {
            return false;
        }
        for (Integer launchEnd : activeRockLaunchEndCycles)
        {
            if (launchEnd != null && launchEnd < frontOrbEndCycle)
            {
                return true;
            }
        }
        return false;
    }

    public int getNextOrbImpactTicks()
    {
        List<IncomingOrbThreat> ordered = getOrderedOrbThreats();
        if (ordered.isEmpty())
        {
            return 0;
        }
        return Math.max(1, (ordered.get(0).getRemainingCycles() + 29) / 30);
    }

    private boolean isPlayerAdjacentToBoss()
    {
        if (client == null || doomNpc == null || client.getLocalPlayer() == null)
        {
            return false;
        }
        WorldPoint playerWp = toTemplateWorldPoint(client.getLocalPlayer().getLocalLocation());
        WorldPoint bossSw = toTemplateWorldPoint(doomNpc.getWorldLocation());
        return DoomArenaSolver.distanceToFootprint(playerWp, bossSw, getBossSize()) == 1;
    }

    private TrackedOrb getFrontTrackedOrb()
    {
        TrackedOrb best = null;
        for (TrackedOrb orb : trackedOrbs)
        {
            if (orb.getProjectile() == null || orb.getProjectile().getRemainingCycles() <= 0)
            {
                continue;
            }
            if (best == null
                    || orb.getProjectile().getRemainingCycles() < best.getProjectile().getRemainingCycles()
                    || (orb.getProjectile().getRemainingCycles() == best.getProjectile().getRemainingCycles()
                    && orb.getSpawnOrder() < best.getSpawnOrder()))
            {
                best = orb;
            }
        }
        return best;
    }

    private boolean pruneExpiredOrbs()
    {
        if (trackedOrbs.isEmpty() || client == null)
        {
            return false;
        }
        Set<Projectile> live = new HashSet<>();
        for (Projectile p : client.getProjectiles())
        {
            if (p != null)
            {
                live.add(p);
            }
        }
        boolean removed = false;
        Iterator<TrackedOrb> it = trackedOrbs.iterator();
        while (it.hasNext())
        {
            TrackedOrb orb = it.next();
            Projectile p = orb.getProjectile();
            if (p == null || !live.contains(p) || p.getRemainingCycles() <= 0)
            {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    private boolean pruneExpiredRockLaunches()
    {
        if (rockLaunchProjectiles.isEmpty() || client == null)
        {
            return false;
        }
        Set<Projectile> live = new HashSet<>();
        for (Projectile p : client.getProjectiles())
        {
            if (p != null)
            {
                live.add(p);
            }
        }
        boolean removed = false;
        Iterator<Projectile> it = rockLaunchProjectiles.iterator();
        while (it.hasNext())
        {
            Projectile p = it.next();
            if (p == null || !live.contains(p) || p.getRemainingCycles() <= 0)
            {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    private void syncExpectedActiveOverhead()
    {
        if (client == null)
        {
            return;
        }
        Prayer current = null;
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            current = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
        {
            current = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            current = Prayer.PROTECT_FROM_MELEE;
        }

        // If a rock shatter disabled overhead prayers, reset debouncer cooldown so we re-pray immediately
        if (wasOverheadActiveLastTick && current == null && (totalTicks - lastRockShatterTick) <= 2)
        {
            prayerDebouncer.reset();
        }
        expectedActiveOverhead = current;
        wasOverheadActiveLastTick = current != null;
    }

    void handleAutoOverheadPrayer()
    {
        if (config == null || !config.autoSwitchPrayers() || client == null
                || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        TrackedOrb front = getFrontTrackedOrb();
        if (front != null && front.getProjectile() != null && !rockLaunchProjectiles.isEmpty())
        {
            List<Integer> launchEndCycles = new ArrayList<>(rockLaunchProjectiles.size());
            for (Projectile rp : rockLaunchProjectiles)
            {
                if (rp != null && rp.getRemainingCycles() > 0)
                {
                    launchEndCycles.add(rp.getEndCycle());
                }
            }
            if (shouldDeferPrayerForPendingRockShatter(
                    front.getProjectile().getEndCycle(),
                    front.getProjectile().getRemainingCycles(),
                    launchEndCycles))
            {
                return;
            }
        }

        Prayer targetOverhead = getRequiredOverheadPrayer();
        Rs2PrayerEnum targetRs2Prayer = toRs2PrayerEnum(targetOverhead);
        if (targetOverhead != null
                && targetRs2Prayer != null
                && client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, targetRs2Prayer);
            int frontRemainingCycles = (front != null && front.getProjectile() != null)
                    ? front.getProjectile().getRemainingCycles()
                    : -1;
            if (!active
                    && resolveHumanizationProfile().isEnabled()
                    && humanizedInput.cancelPendingOverheadIfDifferent(targetRs2Prayer))
            {
                prayerDebouncer.reset();
            }
            if (!active
                    && resolveHumanizationProfile().isEnabled()
                    && humanizedInput.isOverheadSwitchPendingFor(targetRs2Prayer))
            {
                return;
            }
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            pendingPrayerDesiredActive = true;
            pendingPrayerRemainingCycles = frontRemainingCycles;
            pendingPrayerIsPostKill = false;
            try
            {
                if (prayerDebouncer.tryToggle(targetRs2Prayer, true, active, tick))
                {
                    expectedActiveOverhead = targetOverhead;
                }
            }
            finally
            {
                pendingPrayerRemainingCycles = -1;
                pendingPrayerIsPostKill = false;
            }
        }
    }

    void handleAutoPrayers()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        handleAutoOverheadPrayer();

        if (!config.autoOffensivePrayer())
        {
            return;
        }

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        if (config.pauseOffensiveInShieldPhase() && phase == DoomPhase.SHIELD)
        {
            disableActiveOffensivePrayers(tick);
            return;
        }

        DoomConfig.OffensivePrayerMode style = resolveOffensivePrayerStyle(
                config.offensivePrayerMode(),
                equippedWeaponName
        );
        Rs2PrayerEnum targetOffensive = offensivePrayerSelector.apply(style);
        if (targetOffensive != null && client.getRealSkillLevel(Skill.PRAYER) >= targetOffensive.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOffensive);
            pendingPrayerDesiredActive = true;
            try
            {
                offensivePrayerDebouncer.tryToggle(targetOffensive, true, active, tick);
            }
            finally
            {
                pendingPrayerDesiredActive = true;
            }
        }
    }

    private void disableActiveOffensivePrayers(int tick)
    {
        for (DoomConfig.OffensivePrayerMode mode : new DoomConfig.OffensivePrayerMode[]{
                DoomConfig.OffensivePrayerMode.RANGED,
                DoomConfig.OffensivePrayerMode.MELEE,
                DoomConfig.OffensivePrayerMode.MAGIC})
        {
            Rs2PrayerEnum p = offensivePrayerSelector.apply(mode);
            if (p != null && HelperPrayerDebouncer.isPrayerActive(client, p))
            {
                pendingPrayerDesiredActive = false;
                try
                {
                    offensivePrayerDebouncer.tryToggle(p, false, true, tick);
                }
                finally
                {
                    pendingPrayerDesiredActive = true;
                }
            }
        }
    }

    private void handlePostKillPrayerDisable()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (!config.autoDisablePrayersOnKill() || (!config.autoSwitchPrayers() && !config.autoOffensivePrayer()))
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        pendingPrayerDesiredActive = false;
        pendingPrayerIsPostKill = true;
        pendingPostKillStaggerIndex = 0;
        try
        {
            prayerDebouncer.disableActivePrayers(client, tick);
            expectedActiveOverhead = null;
        }
        finally
        {
            pendingPrayerDesiredActive = true;
            pendingPrayerIsPostKill = false;
            pendingPostKillStaggerIndex = 0;
        }
    }

    private void dispatchOverheadOrPostKillPrayer(Rs2PrayerEnum prayer)
    {
        HelperHumanizationProfile profile = resolveHumanizationProfile();
        if (!profile.isEnabled())
        {
            Rs2Prayer.toggle(prayer);
            return;
        }
        boolean useTabAndMouse = config != null && config.humanizeSwitchTabsAndMouse();
        if (pendingPrayerIsPostKill)
        {
            int delayMs = humanizer.samplePostKillPrayerDisableDelayMs(profile, pendingPostKillStaggerIndex++);
            humanizedInput.schedulePostKillPrayerDisable(
                    client,
                    clientThread,
                    humanizer,
                    profile,
                    useTabAndMouse,
                    prayer,
                    delayMs,
                    () -> client != null && client.getGameState() == GameState.LOGGED_IN && !inActiveFight
            );
            return;
        }
        int delayMs = pendingPrayerUrgentRetry
                ? 0
                : humanizer.sampleOverheadPrayerDelayMs(profile, pendingPrayerRemainingCycles, useTabAndMouse);
        humanizedInput.scheduleOverheadPrayerToggle(
                client,
                clientThread,
                humanizer,
                profile,
                useTabAndMouse,
                prayer,
                pendingPrayerDesiredActive,
                delayMs,
                () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight
        );
    }

    private void dispatchOffensivePrayer(Rs2PrayerEnum prayer)
    {
        HelperHumanizationProfile profile = resolveHumanizationProfile();
        if (!profile.isEnabled())
        {
            Rs2Prayer.toggle(prayer);
            return;
        }
        boolean useTabAndMouse = config != null && config.humanizeSwitchTabsAndMouse();
        int delayMs = humanizer.sampleOffensivePrayerDelayMs(profile);
        humanizedInput.scheduleOffensivePrayerToggle(
                client,
                clientThread,
                humanizer,
                profile,
                useTabAndMouse,
                prayer,
                pendingPrayerDesiredActive,
                delayMs,
                () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight
        );
    }

    public static DoomConfig.OffensivePrayerMode resolveOffensivePrayerStyle(
            DoomConfig.OffensivePrayerMode mode,
            String equippedWeaponName)
    {
        if (mode == DoomConfig.OffensivePrayerMode.RANGED
                || mode == DoomConfig.OffensivePrayerMode.MELEE
                || mode == DoomConfig.OffensivePrayerMode.MAGIC)
        {
            return mode;
        }
        if (equippedWeaponName != null && !equippedWeaponName.isEmpty())
        {
            String lower = equippedWeaponName.toLowerCase(Locale.ROOT);
            if (lower.contains("staff")
                    || lower.contains("wand")
                    || lower.contains("sceptre")
                    || lower.contains("eye of ayak")
                    || lower.contains("trident")
                    || lower.contains("sanguinesti")
                    || lower.contains("shadow"))
            {
                return DoomConfig.OffensivePrayerMode.MAGIC;
            }
            if (lower.contains("darklight")
                    || lower.contains("arclight")
                    || lower.contains("emberlight")
                    || lower.contains("halberd")
                    || lower.contains("scythe")
                    || lower.contains("macuahuitl")
                    || lower.contains("claw")
                    || lower.contains("blade"))
            {
                return DoomConfig.OffensivePrayerMode.MELEE;
            }
        }
        return DoomConfig.OffensivePrayerMode.RANGED;
    }

    public static Rs2PrayerEnum toRs2PrayerEnum(Prayer prayer)
    {
        if (prayer == null)
        {
            return null;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MELEE:
                return Rs2PrayerEnum.PROTECT_MELEE;
            case PROTECT_FROM_MISSILES:
                return Rs2PrayerEnum.PROTECT_RANGE;
            case PROTECT_FROM_MAGIC:
                return Rs2PrayerEnum.PROTECT_MAGIC;
            default:
                return null;
        }
    }

    // =========================================================================
    // Auto Gear Switching (Client-Thread-Safe CC_OP)
    // =========================================================================

    private void refreshCachedInventoryAndEquipment()
    {
        if (client == null)
        {
            return;
        }

        cachedInventorySnapshots.clear();
        cachedInventoryItemIds.clear();
        int occupied = 0;
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv != null && inv.getItems() != null)
        {
            Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
            Widget[] invChildren = invContainer != null ? invContainer.getDynamicChildren() : null;
            Item[] items = inv.getItems();
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item == null || item.getId() <= 0)
                {
                    continue;
                }
                occupied++;
                int itemId = item.getId();
                cachedInventoryItemIds.add(itemId);

                Widget slotWidget = (invChildren != null && slot < invChildren.length) ? invChildren[slot] : null;
                String[] widgetActions = slotWidget != null ? slotWidget.getActions() : null;
                ItemComposition comp = client.getItemDefinition(itemId);
                String itemName = comp != null && comp.getName() != null ? comp.getName() : "";
                boolean noted = comp != null && comp.getNote() == 799;
                String[] compActions = comp != null ? comp.getInventoryActions() : null;
                cachedInventorySnapshots.add(new DoomGearSwitcher.InventoryItemSnapshot(
                        slot, itemId, itemName, noted, widgetActions, compActions
                ));
            }
        }
        emptyInventorySlots = Math.max(0, 28 - occupied);

        cachedWornSnapshots.clear();
        equippedWeaponId = -1;
        equippedWeaponName = null;
        wearingWeapon = false;
        wearingOffhand = false;
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        if (worn != null && worn.getItems() != null)
        {
            Item[] wornItems = worn.getItems();
            for (int slot = 0; slot < wornItems.length; slot++)
            {
                Item item = wornItems[slot];
                if (item == null || item.getId() <= 0)
                {
                    continue;
                }
                ItemComposition comp = client.getItemDefinition(item.getId());
                String name = comp != null && comp.getName() != null ? comp.getName() : "";
                cachedWornSnapshots.add(new DoomGearSwitcher.WornItemSnapshot(item.getId(), name));
                if (slot == EquipmentInventorySlot.WEAPON.getSlotIdx())
                {
                    wearingWeapon = true;
                    equippedWeaponId = item.getId();
                    equippedWeaponName = name;
                }
                else if (slot == EquipmentInventorySlot.SHIELD.getSlotIdx())
                {
                    wearingOffhand = true;
                }
            }
        }

        refreshManualWeaponStyleHighlights();
    }

    private void refreshManualWeaponStyleHighlights()
    {
        manualWeaponStyleHighlights = DoomGearSwitcher.buildManualWeaponStyleMap(
                cachedInventorySnapshots,
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_PUNISH),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_LARVA),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAGIC_LARVA),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAIN_RANGED),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.SHIELD_DEMONBANE),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.RANGED_LARVA),
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.CAR_PHASE)
        );
    }

    public List<String> getConfiguredGearEntries(DoomGearSwitcher.GearRole role)
    {
        if (config == null || role == null)
        {
            return Collections.emptyList();
        }
        switch (role)
        {
            case MELEE_PUNISH:
                return DoomGearSwitcher.parseConfiguredEntries(config.meleePunishGear());
            case SHIELD_DEMONBANE:
                return DoomGearSwitcher.parseConfiguredEntries(config.shieldDemonbaneGear());
            case MELEE_LARVA:
                return DoomGearSwitcher.parseConfiguredEntries(config.meleeLarvaGear());
            case MAGIC_LARVA:
                return DoomGearSwitcher.parseConfiguredEntries(config.magicLarvaGear());
            case RANGED_LARVA:
                return DoomGearSwitcher.parseConfiguredEntries(config.rangedLarvaGear());
            case CAR_PHASE:
                return DoomGearSwitcher.parseConfiguredEntries(config.carPhaseGear());
            case MAIN_RANGED:
            default:
                return DoomGearSwitcher.parseConfiguredEntries(config.mainRangedGear());
        }
    }

    private void lockLarvaTarget(NPC larva)
    {
        if (larva == null)
        {
            return;
        }
        targetedLarvaNpc = larva;
        Set<HeadIcon> styles = extractProtectedStyles(larva.getOverheadSpriteIds());
        boolean hasMagicLarvaGear = DoomGearSwitcher.hasMatchingGearInInventoryOrWorn(
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAGIC_LARVA),
                cachedInventorySnapshots,
                cachedWornSnapshots
        );
        boolean hasMeleeLarvaGear = DoomGearSwitcher.hasMatchingGearInInventoryOrWorn(
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_LARVA),
                cachedInventorySnapshots,
                cachedWornSnapshots
        );
        DoomGearSwitcher.GearRole resolved = DoomGearSwitcher.resolveLarvaGearRole(
                larva.getId(),
                styles,
                hasMagicLarvaGear,
                hasMeleeLarvaGear
        );
        if (resolved != null)
        {
            lockedLarvaRole = resolved;
            lastLarvaLockTick = totalTicks;
        }
    }

    private void clearLarvaLock()
    {
        targetedLarvaNpc = null;
        lockedLarvaRole = null;
        lastLarvaLockTick = Integer.MIN_VALUE;
    }

    private void handleAutoGearSwitch()
    {
        if (config == null || client == null
                || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || isUiBusy())
        {
            return;
        }

        if (phase == DoomPhase.MELEE_PUNISH && config.autoSwitchMeleePunish())
        {
            clearLarvaLock();
        }

        int larvaId = (targetedLarvaNpc != null && !targetedLarvaNpc.isDead()) ? targetedLarvaNpc.getId() : -1;
        Set<HeadIcon> larvaOverheads = (targetedLarvaNpc != null && !targetedLarvaNpc.isDead())
                ? extractProtectedStyles(targetedLarvaNpc.getOverheadSpriteIds())
                : Collections.emptySet();

        boolean hasLivingLarvaeOrHold = !larvaNpcs.isEmpty()
                || (lastLarvaLockTick != Integer.MIN_VALUE
                && (totalTicks - lastLarvaLockTick) < LARVA_LOCK_MIN_HOLD_TICKS);

        if (!hasLivingLarvaeOrHold)
        {
            lockedLarvaRole = null;
        }
        else if (lockedLarvaRole == null && !larvaNpcs.isEmpty() && config.autoSwitchLarvae())
        {
            DoomGearSwitcher.GearRole manualLarva = DoomGearSwitcher.detectManualLarvaWeaponRole(
                    cachedWornSnapshots,
                    getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAGIC_LARVA),
                    getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_LARVA),
                    getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAIN_RANGED),
                    getConfiguredGearEntries(DoomGearSwitcher.GearRole.SHIELD_DEMONBANE),
                    getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_PUNISH)
            );
            if (manualLarva != null)
            {
                lockedLarvaRole = manualLarva;
                lastLarvaLockTick = totalTicks;
            }
        }

        boolean hasCarGear = DoomGearSwitcher.hasMatchingGearInInventoryOrWorn(
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.CAR_PHASE),
                cachedInventorySnapshots,
                cachedWornSnapshots
        );
        boolean hasMagicLarvaGear = DoomGearSwitcher.hasMatchingGearInInventoryOrWorn(
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MAGIC_LARVA),
                cachedInventorySnapshots,
                cachedWornSnapshots
        );
        boolean hasMeleeLarvaGear = DoomGearSwitcher.hasMatchingGearInInventoryOrWorn(
                getConfiguredGearEntries(DoomGearSwitcher.GearRole.MELEE_LARVA),
                cachedInventorySnapshots,
                cachedWornSnapshots
        );

        DoomGearSwitcher.GearRole role = DoomGearSwitcher.resolveDesiredGearRole(
                inActiveFight,
                phase,
                larvaId,
                larvaOverheads,
                lockedLarvaRole,
                hasLivingLarvaeOrHold,
                config.autoSwitchMeleePunish(),
                config.autoSwitchShieldPhase(),
                config.autoSwitchLarvae(),
                config.autoSwitchCarPhase(),
                hasCarGear,
                hasMagicLarvaGear,
                hasMeleeLarvaGear
        );
        if (role == null)
        {
            return;
        }
        desiredGearRole = role;
        DoomGearSwitcher.GearRole displayRole = DoomGearSwitcher.resolveDesiredGearRole(
                inActiveFight,
                phase,
                larvaId,
                larvaOverheads,
                lockedLarvaRole,
                hasLivingLarvaeOrHold,
                true,
                true,
                true,
                true,
                hasCarGear,
                hasMagicLarvaGear,
                hasMeleeLarvaGear
        );
        hudGearRole = displayRole != null ? displayRole : role;

        List<String> entries = getConfiguredGearEntries(role);
        if (entries.isEmpty())
        {
            needFreeSlotForTwoHandedSwitch = false;
            return;
        }

        DoomGearSwitcher.SwitchPlan plan = DoomGearSwitcher.planGearSwitch(
                entries,
                cachedInventorySnapshots,
                cachedWornSnapshots,
                wearingWeapon,
                wearingOffhand,
                emptyInventorySlots
        );
        needFreeSlotForTwoHandedSwitch = plan.isBlockedTwoHandedForFullInventory();

        if (!config.autoGearSwitch())
        {
            return;
        }

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        HelperHumanizationProfile profile = resolveHumanizationProfile();
        if (!profile.isEnabled())
        {
            gearSwitcher.tryDispatch(role, plan, tick, action ->
            {
                String target = action.getItemName() != null && !action.getItemName().isEmpty()
                        ? "<col=ff9040>" + action.getItemName() + "</col>"
                        : "";
                clientInvoker.invokeInventoryAction(
                        client,
                        action.getSlot(),
                        action.getItemId(),
                        action.getOption(),
                        target,
                        action.getIdentifier()
                );
            });
        }
        else if (gearSwitcher.tryAcceptBatch(role, plan, tick))
        {
            boolean urgent = role == DoomGearSwitcher.GearRole.MELEE_PUNISH
                    || role == DoomGearSwitcher.GearRole.MAGIC_LARVA
                    || role == DoomGearSwitcher.GearRole.MELEE_LARVA
                    || role == DoomGearSwitcher.GearRole.RANGED_LARVA;
            boolean useTabAndMouse = config != null && config.humanizeSwitchTabsAndMouse();
            int delayMs = humanizer.sampleGearSwitchDelayMs(profile, urgent, useTabAndMouse);
            humanizedInput.scheduleGearSwitch(
                    client,
                    clientThread,
                    humanizer,
                    profile,
                    useTabAndMouse,
                    role,
                    plan.getActions(),
                    delayMs,
                    () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight,
                    this::isUiBusy
            );
        }
    }

    public Set<Integer> getDesiredInventorySwitchItemIds()
    {
        if (!inActiveFight || desiredGearRole == null)
        {
            return Collections.emptySet();
        }
        List<String> entries = getConfiguredGearEntries(desiredGearRole);
        if (entries.isEmpty())
        {
            return Collections.emptySet();
        }
        DoomGearSwitcher.SwitchPlan plan = DoomGearSwitcher.planGearSwitch(
                entries,
                cachedInventorySnapshots,
                cachedWornSnapshots,
                wearingWeapon,
                wearingOffhand,
                emptyInventorySlots
        );
        if (plan.getActions().isEmpty())
        {
            return Collections.emptySet();
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (DoomGearSwitcher.EquipAction action : plan.getActions())
        {
            ids.add(action.getItemId());
        }
        return ids;
    }

    // =========================================================================
    // Auto Food, Brews, Prayer Restore, Anti-Venom & Death Charge
    // =========================================================================

    boolean isOverheadSwitchInFlightOrUnmet()
    {
        if (config == null || !config.autoSwitchPrayers() || !inActiveFight || client == null)
        {
            return false;
        }
        if (humanizedInput.isOverheadSwitchPending())
        {
            return true;
        }
        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return false;
        }
        Prayer target = getRequiredOverheadPrayer();
        Rs2PrayerEnum targetRs2 = toRs2PrayerEnum(target);
        return target != null
                && targetRs2 != null
                && client.getRealSkillLevel(Skill.PRAYER) >= targetRs2.getLevel()
                && !HelperPrayerDebouncer.isPrayerActive(client, target, targetRs2);
    }

    void updateMeleeLingerAlert()
    {
        if (isPlayerAdjacentToBoss()
                && phase != DoomPhase.MELEE_PUNISH
                && phase != DoomPhase.SHIELD
                && phase != DoomPhase.BURROW_CAR
                && phase != DoomPhase.IDLE
                && phase != DoomPhase.DELVE_COMPLETE)
        {
            consecutiveMeleeRangeTicks++;
            if (consecutiveMeleeRangeTicks >= MELEE_LINGER_ALERT_TICKS)
            {
                triggerMechanicSoundAlert();
            }
        }
        else
        {
            consecutiveMeleeRangeTicks = 0;
        }
    }

    void handleAutoConsumables()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null || inv.getItems() == null)
        {
            return;
        }

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        if (isOverheadSwitchInFlightOrUnmet()
                && currentHp > config.comboEatHpThreshold()
                && currentPrayer > 0)
        {
            return;
        }
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        int boostedRanged = client.getBoostedSkillLevel(Skill.RANGED);
        int realRanged = client.getRealSkillLevel(Skill.RANGED);
        int poisonVarp = client.getVarpValue(VarPlayerID.POISON);
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);

        consumablesHelper.tryConsumeTick(
                inActiveFight,
                HelperPrayerDebouncer.isPlayerAlive(client),
                isUiBusy(),
                inv.getItems(),
                config,
                currentHp,
                currentPrayer,
                maxPrayer,
                boostedRanged,
                realRanged,
                poisonVarp,
                tick,
                action ->
                {
                    ItemComposition comp = client.getItemDefinition(action.getItemId());
                    String target = comp != null && comp.getName() != null && !comp.getName().isEmpty()
                            ? "<col=ff9040>" + comp.getName() + "</col>"
                            : "";
                    HelperHumanizationProfile profile = resolveHumanizationProfile();
                    if (profile.isEnabled())
                    {
                        humanizedInput.scheduleConsumableAction(
                                client,
                                clientThread,
                                humanizer,
                                profile,
                                action.getSlot(),
                                action.getItemId(),
                                action.getOption(),
                                target,
                                2,
                                () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight,
                                () -> !isUiBusy()
                        );
                    }
                    else
                    {
                        clientInvoker.invokeInventoryAction(
                                client,
                                action.getSlot(),
                                action.getItemId(),
                                action.getOption(),
                                target,
                                2
                        );
                    }
                }
        );
    }

    void handleAutoCrystalHalberdSpec()
    {
        if (config == null || !config.autoCrystalHalberdSpec()
                || client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (isOverheadSwitchInFlightOrUnmet())
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        boolean specActive = client.getVarpValue(VarPlayerID.SA_ATTACK) == 1;
        int specEnergyRaw = client.getVarpValue(VarPlayerID.SA_ENERGY);
        if (!shouldEnableCrystalHalberdSpec(
                config.autoCrystalHalberdSpec(),
                inActiveFight,
                HelperPrayerDebouncer.isPlayerAlive(client),
                isUiBusy(),
                equippedWeaponId,
                equippedWeaponName,
                specActive,
                specEnergyRaw,
                tick,
                lastSpecToggleTick))
        {
            return;
        }

        HelperHumanizationProfile profile = resolveHumanizationProfile();
        if (!profile.isEnabled())
        {
            int specOrbId = resolveSpecOrbComponentId(client);
            if (clientInvoker.invokeWidgetOp(client, specOrbId, 1, "Use", "<col=00ff00>Special Attack</col>"))
            {
                lastSpecToggleTick = tick;
            }
            return;
        }

        lastSpecToggleTick = tick;
        int delayMs = humanizer.sampleSpecOrbDelayMs(profile);
        humanizedInput.scheduleSpecOrbClick(
                client,
                clientThread,
                humanizer,
                profile,
                delayMs,
                () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight,
                () -> client.getVarpValue(VarPlayerID.SA_ATTACK) == 0
                        && client.getVarpValue(VarPlayerID.SA_ENERGY) >= CRYSTAL_HALBERD_SPEC_ENERGY_RAW
                        && isCrystalHalberdWeapon(equippedWeaponId, equippedWeaponName)
                        && !isUiBusy()
        );
    }

    public static boolean isCrystalHalberdWeapon(int weaponId, String weaponName)
    {
        if (CRYSTAL_HALBERD_ITEM_IDS.contains(weaponId))
        {
            return true;
        }
        if (weaponName == null || weaponName.isEmpty())
        {
            return false;
        }
        return Text.removeTags(weaponName).toLowerCase(Locale.ROOT).contains("crystal halberd");
    }

    public static boolean shouldEnableCrystalHalberdSpec(
            boolean enabled,
            boolean inActiveFight,
            boolean playerAlive,
            boolean uiBusy,
            int weaponId,
            String weaponName,
            boolean specAlreadyActive,
            int specEnergyRaw,
            int currentTick,
            int lastToggleTick)
    {
        if (!enabled || !inActiveFight || !playerAlive || uiBusy)
        {
            return false;
        }
        if (!isCrystalHalberdWeapon(weaponId, weaponName))
        {
            return false;
        }
        if (specAlreadyActive || specEnergyRaw < CRYSTAL_HALBERD_SPEC_ENERGY_RAW)
        {
            return false;
        }
        return currentTick - lastToggleTick >= SPEC_TOGGLE_COOLDOWN_TICKS;
    }

    public static int resolveSpecOrbComponentId(Client client)
    {
        if (client != null)
        {
            Widget orbsSpec = client.getWidget(InterfaceID.Orbs.SPECBUTTON);
            if (hasVisibleNonEmptyAction(orbsSpec))
            {
                return InterfaceID.Orbs.SPECBUTTON;
            }
            Widget nomapSpec = client.getWidget(InterfaceID.OrbsNomap.SPECBUTTON);
            if (hasVisibleNonEmptyAction(nomapSpec))
            {
                return InterfaceID.OrbsNomap.SPECBUTTON;
            }
        }
        return InterfaceID.Orbs.SPECENERGY_BACKING;
    }

    private static boolean hasVisibleNonEmptyAction(Widget widget)
    {
        if (widget == null || widget.isHidden() || widget.getActions() == null)
        {
            return false;
        }
        for (String action : widget.getActions())
        {
            if (action != null && !action.trim().isEmpty())
            {
                return true;
            }
        }
        return false;
    }

    void handleAutoDeathCharge()
    {
        if (config == null || !config.autoCastDeathCharge()
                || client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        if (isOverheadSwitchInFlightOrUnmet())
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        if (!shouldAttemptDeathCharge(
                config.autoCastDeathCharge(),
                inActiveFight,
                HelperPrayerDebouncer.isPlayerAlive(client),
                isUiBusy(),
                client.getVarbitValue(VarbitID.SPELLBOOK),
                client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN),
                client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE),
                client.getBoostedSkillLevel(Skill.MAGIC),
                Rs2Magic.hasRequiredRunes(Rs2Spells.DEATH_CHARGE),
                tick,
                lastDeathChargeCastTick))
        {
            return;
        }

        HelperHumanizationProfile profile = resolveHumanizationProfile();
        boolean invoked;
        if (profile.isEnabled())
        {
            humanizedInput.scheduleWidgetAction(
                    client,
                    clientThread,
                    humanizer,
                    profile,
                    InterfaceID.MagicSpellbook.DEATH_CHARGE,
                    1,
                    "Cast",
                    "<col=00ff00>Death Charge</col>",
                    () -> client != null && client.getGameState() == GameState.LOGGED_IN && inActiveFight,
                    () -> !isOverheadSwitchInFlightOrUnmet()
                            && !isUiBusy()
                            && client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN) == 0
                            && client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE) == 0
            );
            invoked = true;
        }
        else
        {
            invoked = clientInvoker.invokeSpellWidget(client, InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge");
        }
        if (invoked)
        {
            lastDeathChargeCastTick = tick;
        }
    }

    public static boolean shouldAttemptDeathCharge(
            boolean enabled,
            boolean inActiveFight,
            boolean playerAlive,
            boolean uiBusy,
            int spellbookVarbit,
            int deathChargeCooldownVarbit,
            int deathChargeActiveVarbit,
            int boostedMagicLevel,
            boolean hasRunes,
            int currentTick,
            int lastCastTick)
    {
        if (!enabled || !inActiveFight || !playerAlive || uiBusy)
        {
            return false;
        }
        if (spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue())
        {
            return false;
        }
        if (deathChargeCooldownVarbit > 0 || deathChargeActiveVarbit > 0)
        {
            return false;
        }
        if (boostedMagicLevel < DEATH_CHARGE_REQUIRED_MAGIC || !hasRunes)
        {
            return false;
        }
        return currentTick - lastCastTick >= DEATH_CHARGE_COOLDOWN_TICKS;
    }

    public boolean isDeathChargeReady()
    {
        if (client == null || !inActiveFight)
        {
            return false;
        }
        return client.getVarbitValue(VarbitID.SPELLBOOK) == Rs2Spellbook.ARCEUUS.getValue()
                && client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN) == 0
                && client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE) == 0
                && client.getBoostedSkillLevel(Skill.MAGIC) >= DEATH_CHARGE_REQUIRED_MAGIC;
    }

    private boolean isUiBusy()
    {
        return client == null
                || bankInterface.isBankOpen()
                || isEndLevelUiOpen();
    }

    // =========================================================================
    // Menu Entry Swaps (Larvae Left-Click + Shift-Click Walk Here)
    // =========================================================================

    public static boolean swapLarvaAttackToTop(Menu root)
    {
        if (root == null)
        {
            return false;
        }
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }

        int topIdx = entries.length - 1;
        if (isLarvaAttackEntry(entries[topIdx]))
        {
            return false;
        }

        int larvaIdx = -1;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            if (isLarvaAttackEntry(entries[i]))
            {
                larvaIdx = i;
                break;
            }
        }
        if (larvaIdx < 0)
        {
            return false;
        }

        MenuEntry larvaEntry = entries[larvaIdx];
        entries[larvaIdx] = entries[topIdx];
        entries[topIdx] = larvaEntry;
        root.setMenuEntries(entries);
        return true;
    }

    public static boolean swapWalkHereOverDoom(Menu root)
    {
        if (root == null)
        {
            return false;
        }
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }

        int topIdx = entries.length - 1;
        MenuEntry topEntry = entries[topIdx];
        if (!isDoomBossEntry(topEntry) || topEntry.getType() == MenuAction.WALK)
        {
            return false;
        }

        int walkIdx = -1;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            if (entries[i] != null && entries[i].getType() == MenuAction.WALK)
            {
                walkIdx = i;
                break;
            }
        }
        if (walkIdx < 0)
        {
            return false;
        }

        MenuEntry walkEntry = entries[walkIdx];
        entries[walkIdx] = topEntry;
        entries[topIdx] = walkEntry;
        root.setMenuEntries(entries);
        return true;
    }

    private static boolean isLarvaAttackEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        String option = entry.getOption() != null ? Text.removeTags(entry.getOption()) : "";
        if (!"Attack".equalsIgnoreCase(option))
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && LARVA_NPC_IDS.contains(npc.getId()))
        {
            return true;
        }
        String target = entry.getTarget() != null ? Text.removeTags(entry.getTarget()).toLowerCase(Locale.ROOT) : "";
        return target.contains("demonic larva");
    }

    private static boolean isDoomBossEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && ALL_DOOM_BOSS_IDS.contains(npc.getId()))
        {
            return true;
        }
        String target = entry.getTarget() != null ? Text.removeTags(entry.getTarget()).toLowerCase(Locale.ROOT) : "";
        return target.contains("doom of mokhaiotl");
    }

    // =========================================================================
    // Sound Alerts
    // =========================================================================

    private void triggerMechanicSoundAlert()
    {
        if (config == null || !config.enableSoundAlerts() || config.soundVolume() <= 0)
        {
            return;
        }
        if (totalTicks - lastMechanicAlertTick < MECHANIC_ALERT_COOLDOWN_TICKS)
        {
            return;
        }
        lastMechanicAlertTick = totalTicks;
        Rs2SoundAlert.triggerAlert(config.soundVolume());
    }

    private void checkLowPrayerAlert()
    {
        if (config == null || !config.enableSoundAlerts() || config.soundVolume() <= 0)
        {
            return;
        }
        int threshold = config.lowPrayerAlertThreshold();
        if (threshold <= 0)
        {
            return;
        }
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        if (currentPrayer > 0 && currentPrayer <= threshold)
        {
            if (totalTicks - lastLowPrayerAlertTick >= LOW_PRAYER_ALERT_COOLDOWN_TICKS)
            {
                lastLowPrayerAlertTick = totalTicks;
                Rs2SoundAlert.triggerAlert(config.soundVolume());
            }
        }
    }
}
