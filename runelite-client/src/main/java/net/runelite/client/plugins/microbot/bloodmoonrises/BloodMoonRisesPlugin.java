package net.runelite.client.plugins.microbot.bloodmoonrises;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.IterableHashTable;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.Direction;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.AreaSoundEffectPlayed;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.SoundEffectPlayed;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver.DrakanDodgePlan;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.CombatStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanCleaveType;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanFightRound;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SiegeSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SotfaSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.ToBWave;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdCycleStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.overlays.BloodMoonRisesFlashOverlay;
import net.runelite.client.plugins.microbot.bloodmoonrises.overlays.BloodMoonRisesHudOverlay;
import net.runelite.client.plugins.microbot.bloodmoonrises.overlays.BloodMoonRisesPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.bloodmoonrises.overlays.BloodMoonRisesSceneOverlay;
import net.runelite.client.plugins.microbot.bloodmoonrises.overlays.BloodMoonRisesWidgetOverlay;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Blood Moon Rises Helper",
        description = "Interactive combat and hazard helper for all 11 encounters in The Blood Moon Rises: Lowerniel Drakan (all 4 fights), Wyrd, Another Night at the Theatre, Sotfa Forest, Drakan's Siege, Castle Drakan, Daeyalt Refinery, and early quest fights with opt-in auto-prayers",
        tags = {"user", "helper", "blood moon rises", "myq6", "drakan", "lowerniel", "wyrd", "vampyrium", "myreque", "quest", "boss", "pvm", "overlay", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class BloodMoonRisesPlugin extends Plugin
{
    private static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    private static final int MECHANIC_ALERT_COOLDOWN_TICKS = 4;
    private static final int WYRD_BLOODY_SCREECH_INITIAL_TICKS = 10;
    private static final int WYRD_BLOODY_SCREECH_HOLD_TICKS = 6;
    private static final long SAME_PRAYER_TOGGLE_MIN_MS = 300L;
    private static final int BLOCKED_TILE_MASK = 0x240100;

    private static final Rs2PrayerEnum[] OVERHEAD_PRAYER_ENUMS = {
            Rs2PrayerEnum.PROTECT_MELEE,
            Rs2PrayerEnum.PROTECT_MAGIC,
            Rs2PrayerEnum.PROTECT_RANGE,
            Rs2PrayerEnum.SMITE,
            Rs2PrayerEnum.REDEMPTION,
            Rs2PrayerEnum.RETRIBUTION
    };

    private static final Map<Integer, Prayer> VARBIT_TO_PRAYER;

    static
    {
        Map<Integer, Prayer> map = new HashMap<>();
        for (Prayer p : Prayer.values())
        {
            map.put(p.getVarbit(), p);
        }
        VARBIT_TO_PRAYER = Collections.unmodifiableMap(map);
    }

    @Inject
    private Client client;

    @Inject
    private BloodMoonRisesConfig config;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private BloodMoonRisesHudOverlay hudOverlay;

    @Inject
    private BloodMoonRisesSceneOverlay sceneOverlay;

    @Inject
    private BloodMoonRisesPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private BloodMoonRisesWidgetOverlay widgetOverlay;

    @Inject
    private BloodMoonRisesFlashOverlay flashOverlay;

    // Core encounter state
    @Getter
    private BloodMoonRisesEncounter activeEncounter = BloodMoonRisesEncounter.NONE;
    private BloodMoonRisesEncounter previousCombatEncounter = BloodMoonRisesEncounter.NONE;
    @Getter
    private int totalTicks = 0;

    // Cached equipment & inventory state (updated on client thread only)
    @Getter
    private String equippedWeaponName = "";
    @Getter
    private int equippedWeaponId = -1;
    @Getter
    private boolean hasDarkwoodTick = false;
    @Getter
    private boolean hasCongealedBlood = false;
    @Getter
    private boolean hasBallistaInInv = false;
    @Getter
    private boolean hasEntryHallPotion = false;
    @Getter
    private int blisterwoodStakeCount = 0;
    private final Map<Integer, CombatStyle> inventoryWeaponStyles = new HashMap<>();

    // Prayer assist debounce
    private final Map<Rs2PrayerEnum, Integer> lastPrayerToggleTick = new HashMap<>();
    private final Map<Rs2PrayerEnum, Long> lastPrayerToggleMillis = new HashMap<>();
    private int lastLowPrayerAlertTick = -20;
    private int lastMechanicAlertTick = -20;
    private boolean postKillPrayerReminder = false;
    Consumer<Rs2PrayerEnum> prayerToggleAction = Rs2Prayer::toggle;
    Function<CombatStyle, Rs2PrayerEnum> offensivePrayerSelector = BloodMoonRisesPlugin::getBestOffensivePrayer;
    LongSupplier clockMillis = System::currentTimeMillis;

    // Lowerniel Drakan state (Rounds 1-4)
    private static final class TimedComboStep
    {
        private DrakanComboStep step;
        private int startCycle;

        private TimedComboStep(DrakanComboStep step, int startCycle)
        {
            this.step = step;
            this.startCycle = startCycle;
        }
    }

    @Getter
    private NPC drakanNpc = null;
    @Getter
    private DrakanFightRound drakanRound = null;
    @Getter
    private DrakanPhase drakanPhase = DrakanPhase.PHASE_1;
    @Getter
    private double drakanHpPercent = 100.0;
    @Getter
    private int drakanEstimatedHp = 3000;
    @Getter
    private DrakanComboPhase drakanComboPhase = DrakanComboPhase.IDLE;
    private final List<TimedComboStep> drakanTimedTelegraphs = new ArrayList<>();
    private final Deque<DrakanComboStep> drakanComboQueue = new ArrayDeque<>();
    @Getter
    private int drakanComboTotalSteps = 0;
    @Getter
    private int drakanComboCompletedSteps = 0;
    @Getter
    private DrakanDodgePlan drakanDodgePlan = null;
    @Getter
    private long drakanComboBeatStartMillis = 0L;
    @Getter
    private int drakanComboWindowDurationMs = 600;
    @Getter
    private DrakanComboStep lastDrakanSideStep = null;
    @Getter
    private int drakanRedGlowTicks = 0;
    private int drakanComboTimeoutTicks = 0;
    private boolean drakanComboUpdatedThisTick = false;
    private boolean drakanComboAdvancedThisPacketBatch = false;
    private int lastDrakanComboAdvanceTick = -10;
    private int lastDrakanComboGoSoundTick = -10;
    private int lastDrakanComboBeatSoundTick = -10;
    private int nextSyntheticTelegraphCycle = 1000;
    private final Set<Long> consumedDrakanExecSpotanimKeys = new HashSet<>();
    @Getter
    private DrakanCleaveType drakanCleaveType = DrakanCleaveType.NONE;
    @Getter
    private int drakanCleaveTicks = 0;
    @Getter
    private final Set<WorldPoint> drakanCleaveDangerTiles = new LinkedHashSet<>();
    @Getter
    private final Set<WorldPoint> drakanCleaveSafeTiles = new LinkedHashSet<>();
    @Getter
    private final List<WorldPoint> drakanDodgeSafeTiles = new ArrayList<>();
    @Getter
    private final Set<WorldPoint> drakanSparkleTiles = new LinkedHashSet<>();
    @Getter
    private int drakanBackingSpace = 5;
    private static final class TrackedDrakanMagicProjectile
    {
        private final Projectile projectile;
        private final int spawnTick;

        private TrackedDrakanMagicProjectile(Projectile projectile, int spawnTick)
        {
            this.projectile = projectile;
            this.spawnTick = spawnTick;
        }
    }

    @Getter
    private int drakanMagicThreatTicks = 0;
    private int drakanMagicPreLaunchTicks = 0;
    private int drakanMagicArmedTick = -10;
    private int lastDrakanMagicResolveCycle = -1;
    private boolean drakanMagicImpactResolvedThisPacketBatch = false;
    private final List<TrackedDrakanMagicProjectile> activeDrakanMagicProjectiles = new ArrayList<>();
    private final Set<Projectile> resolvedDrakanMagicProjectiles = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Long> consumedDrakanMagicSpawnKeys = new HashSet<>();
    private final Set<Integer> consumedDrakanMagicImpactCycles = new HashSet<>();
    @Getter
    private int drakanWaveIndex = -1;
    private int lastBloodWaveBurstTick = -20;
    @Getter
    private final List<NPC> drakanBloodWaves = new ArrayList<>();
    private Direction drakanAfterimageInitialDir = null;
    private int drakanAfterimageCount = 0;
    private int drakanDashResetTicks = 0;
    @Getter
    private final List<WorldPoint> drakanDashSafeTiles = new ArrayList<>();
    @Getter
    private final Map<WorldPoint, Integer> lightningShadowTiles = new LinkedHashMap<>();
    @Getter
    private final Set<WorldPoint> drakanBloodPools = new LinkedHashSet<>();

    // Wyrd (Safalaan) state
    @Getter
    private NPC wyrdNpc = null;
    @Getter
    private double wyrdHpPercent = 100.0;
    @Getter
    private WyrdCycleStep wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
    private int wyrdPunchCountInSet = 0;
    @Getter
    private final List<WyrdArm> wyrdRecordedSet2Arms = new ArrayList<>();
    @Getter
    private int wyrdSlamIndex = 0;
    @Getter
    private int wyrdScreechTicks = 0;
    @Getter
    private int wyrdBloodyScreechTicks = 0;
    @Getter
    private int wyrdSlamHighlightTicks = 0;
    @Getter
    private int wyrdWallHitTicks = 0;
    @Getter
    private WorldPoint wyrdSlamSafeTile = null;
    @Getter
    private final Set<WorldPoint> wyrdBloodPools = new LinkedHashSet<>();
    @Getter
    private final List<WorldPoint> wyrdEscapeTiles = new ArrayList<>();
    @Getter
    private boolean wyrdRangedStrategy = false;
    private boolean wyrdBloodOrShieldHazardSeenThisTick = false;
    private boolean wyrdRoarOrScreechSeenThisTick = false;

    // Another Night at the Theatre state
    @Getter
    private ToBWave tobWave = ToBWave.NONE;
    @Getter
    private NPC maidenNpc = null;
    @Getter
    private NPC vasiliasNpc = null;
    @Getter
    private CombatStyle vasiliasStyle = CombatStyle.MELEE;
    @Getter
    private final List<NPC> theatreMeleeNylocas = new ArrayList<>();
    @Getter
    private final List<NPC> theatreRangedNylocas = new ArrayList<>();
    @Getter
    private final List<NPC> theatreMagicNylocas = new ArrayList<>();
    @Getter
    private final List<NPC> maidenHealers = new ArrayList<>();
    @Getter
    private final List<NPC> maidenBloodSpawns = new ArrayList<>();
    @Getter
    private final Set<WorldPoint> maidenBloodPools = new LinkedHashSet<>();

    // Early Quest Fights & Hazards
    @Getter
    private NPC ivanDefenceNpc = null;
    @Getter
    private double ivanHpPercent = 100.0;
    @Getter
    private final List<NPC> acidicBloodvelds = new ArrayList<>();
    @Getter
    private final List<NPC> prioritySentinels = new ArrayList<>();
    @Getter
    private final List<NPC> vyrewatchNpcs = new ArrayList<>();
    @Getter
    private final List<NPC> zamorakMonks = new ArrayList<>();
    @Getter
    private final Set<WorldPoint> refineryBloodOrbs = new LinkedHashSet<>();

    // Castle Drakan & Sangvesti Hazards
    @Getter
    private final List<NPC> venatorNpcs = new ArrayList<>();
    @Getter
    private int venatorScreechTicks = 0;
    @Getter
    private boolean venatorInMeleeRange = false;
    @Getter
    private final List<NPC> sanguidaeNpcs = new ArrayList<>();
    @Getter
    private final List<NPC> crowNpcs = new ArrayList<>();
    @Getter
    private boolean crowEnraged = false;
    @Getter
    private NPC sangvestiPursuer = null;

    // Sotfa Forest state
    @Getter
    private SotfaSubMode sotfaSubMode = SotfaSubMode.NONE;
    @Getter
    private final List<NPC> feralVyres = new ArrayList<>();
    @Getter
    private final Set<Integer> healingFeralVyreIndices = new HashSet<>();
    private final Map<Integer, Integer> lastFeralVyreHealth = new HashMap<>();
    @Getter
    private final List<NPC> oddTrees = new ArrayList<>();
    @Getter
    private final List<NPC> maxillaBeasts = new ArrayList<>();
    @Getter
    private MaxillaThreatLevel maxillaThreatLevel = MaxillaThreatLevel.SAFE;
    @Getter
    private boolean runEnabled = false;
    @Getter
    private final List<NPC> forestMeleeNylocas = new ArrayList<>();
    @Getter
    private final List<NPC> forestRangedNylocas = new ArrayList<>();
    @Getter
    private final List<NPC> bloodSerpents = new ArrayList<>();

    // Drakan's Siege state
    @Getter
    private SiegeSubMode siegeSubMode = SiegeSubMode.NONE;
    @Getter
    private final List<NPC> bridgePortals = new ArrayList<>();
    @Getter
    private final List<NPC> injuredAranei = new ArrayList<>();
    @Getter
    private final Set<WorldPoint> damagedPillars = new LinkedHashSet<>();
    @Getter
    private final Set<WorldPoint> damagedWindows = new LinkedHashSet<>();
    @Getter
    private final Set<WorldPoint> siegeSupplyCrates = new LinkedHashSet<>();

    @Provides
    BloodMoonRisesConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(BloodMoonRisesConfig.class);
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
    }

    @Override
    protected void shutDown()
    {
        overlayManager.remove(hudOverlay);
        overlayManager.remove(sceneOverlay);
        overlayManager.remove(prayerHelperOverlay);
        overlayManager.remove(widgetOverlay);
        overlayManager.remove(flashOverlay);
        resetAllState();
    }

    public void resetAllState()
    {
        activeEncounter = BloodMoonRisesEncounter.NONE;
        previousCombatEncounter = BloodMoonRisesEncounter.NONE;
        postKillPrayerReminder = false;
        lastPrayerToggleTick.clear();
        lastPrayerToggleMillis.clear();

        resetDrakanState();
        resetWyrdState();
        resetTheatreState();
        resetEarlyAndHazardState();
        resetSotfaState();
        resetSiegeState();
    }

    private void resetDrakanState()
    {
        drakanNpc = null;
        drakanRound = null;
        drakanPhase = DrakanPhase.PHASE_1;
        drakanHpPercent = 100.0;
        drakanEstimatedHp = 3000;
        clearDrakanComboState();
        lastDrakanSideStep = null;
        lastDrakanComboAdvanceTick = -10;
        lastDrakanComboGoSoundTick = -10;
        lastDrakanComboBeatSoundTick = -10;
        drakanCleaveType = DrakanCleaveType.NONE;
        drakanCleaveTicks = 0;
        drakanCleaveDangerTiles.clear();
        drakanCleaveSafeTiles.clear();
        drakanSparkleTiles.clear();
        drakanBackingSpace = 5;
        clearDrakanMagicThreat();
        drakanWaveIndex = -1;
        lastBloodWaveBurstTick = -20;
        drakanBloodWaves.clear();
        drakanAfterimageInitialDir = null;
        drakanAfterimageCount = 0;
        drakanDashResetTicks = 0;
        drakanDashSafeTiles.clear();
        lightningShadowTiles.clear();
        drakanBloodPools.clear();
    }

    public boolean isDrakanDodgeWindowActive()
    {
        return (drakanComboPhase == DrakanComboPhase.READY_CLICK_NOW
                || drakanComboPhase == DrakanComboPhase.EXECUTING)
                && !drakanComboQueue.isEmpty()
                && drakanComboTimeoutTicks > 0;
    }

    public void clearDrakanComboState()
    {
        drakanComboPhase = DrakanComboPhase.IDLE;
        drakanTimedTelegraphs.clear();
        drakanComboQueue.clear();
        drakanDodgeSafeTiles.clear();
        drakanDodgePlan = null;
        drakanRedGlowTicks = 0;
        drakanComboTimeoutTicks = 0;
        drakanComboTotalSteps = 0;
        drakanComboCompletedSteps = 0;
        drakanComboBeatStartMillis = 0L;
        drakanComboUpdatedThisTick = false;
        drakanComboAdvancedThisPacketBatch = false;
        consumedDrakanExecSpotanimKeys.clear();
    }

    private void resetWyrdState()
    {
        wyrdNpc = null;
        wyrdHpPercent = 100.0;
        wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
        wyrdPunchCountInSet = 0;
        wyrdRecordedSet2Arms.clear();
        wyrdSlamIndex = 0;
        wyrdScreechTicks = 0;
        wyrdBloodyScreechTicks = 0;
        wyrdSlamHighlightTicks = 0;
        wyrdWallHitTicks = 0;
        wyrdSlamSafeTile = null;
        wyrdBloodPools.clear();
        wyrdEscapeTiles.clear();
        wyrdRangedStrategy = false;
        wyrdBloodOrShieldHazardSeenThisTick = false;
        wyrdRoarOrScreechSeenThisTick = false;
    }

    private void resetTheatreState()
    {
        tobWave = ToBWave.NONE;
        maidenNpc = null;
        vasiliasNpc = null;
        vasiliasStyle = CombatStyle.MELEE;
        theatreMeleeNylocas.clear();
        theatreRangedNylocas.clear();
        theatreMagicNylocas.clear();
        maidenHealers.clear();
        maidenBloodSpawns.clear();
        maidenBloodPools.clear();
    }

    private void resetEarlyAndHazardState()
    {
        ivanDefenceNpc = null;
        ivanHpPercent = 100.0;
        acidicBloodvelds.clear();
        prioritySentinels.clear();
        vyrewatchNpcs.clear();
        zamorakMonks.clear();
        refineryBloodOrbs.clear();
        venatorNpcs.clear();
        venatorScreechTicks = 0;
        venatorInMeleeRange = false;
        sanguidaeNpcs.clear();
        crowNpcs.clear();
        crowEnraged = false;
        sangvestiPursuer = null;
    }

    private void resetSotfaState()
    {
        sotfaSubMode = SotfaSubMode.NONE;
        feralVyres.clear();
        healingFeralVyreIndices.clear();
        lastFeralVyreHealth.clear();
        oddTrees.clear();
        maxillaBeasts.clear();
        maxillaThreatLevel = MaxillaThreatLevel.SAFE;
        forestMeleeNylocas.clear();
        forestRangedNylocas.clear();
        bloodSerpents.clear();
    }

    private void resetSiegeState()
    {
        siegeSubMode = SiegeSubMode.NONE;
        bridgePortals.clear();
        injuredAranei.clear();
        damagedPillars.clear();
        damagedWindows.clear();
        siegeSupplyCrates.clear();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
        {
            resetAllState();
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() == InventoryID.WORN || event.getContainerId() == InventoryID.INV)
        {
            refreshEquipmentAndInventoryCache();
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

        if (equippedWeaponId == -1 && equippedWeaponName.isEmpty())
        {
            refreshEquipmentAndInventoryCache();
        }

        runEnabled = client.getVarpValue(BloodMoonRisesIds.VARP_OPTION_RUN) == 1;
        decrementTimers();
        scanWorldEntities();
        updateEncounterLogic();

        handleEncounterTransitions();
        handleAutoPrayers();
        handleAudioAlerts();
        drakanComboAdvancedThisPacketBatch = false;
        drakanMagicImpactResolvedThisPacketBatch = false;
    }

    private void decrementTimers()
    {
        boolean skipComboTickDecrement = drakanComboUpdatedThisTick;
        drakanComboUpdatedThisTick = false;

        if (!skipComboTickDecrement)
        {
            if (drakanRedGlowTicks > 0)
            {
                drakanRedGlowTicks--;
            }
            if (drakanComboTimeoutTicks > 0)
            {
                drakanComboTimeoutTicks--;
                if (drakanComboTimeoutTicks == 0)
                {
                    clearDrakanComboState();
                }
            }
        }
        if (drakanCleaveTicks > 0)
        {
            drakanCleaveTicks--;
            if (drakanCleaveTicks == 0)
            {
                drakanCleaveType = DrakanCleaveType.NONE;
                drakanCleaveDangerTiles.clear();
                drakanCleaveSafeTiles.clear();
            }
        }
        if (drakanMagicPreLaunchTicks > 0)
        {
            drakanMagicPreLaunchTicks--;
        }
        syncDrakanMagicThreatTicks();
        if (drakanDashResetTicks > 0)
        {
            drakanDashResetTicks--;
            if (drakanDashResetTicks == 0)
            {
                drakanAfterimageInitialDir = null;
                drakanAfterimageCount = 0;
                drakanDashSafeTiles.clear();
            }
        }
        if (wyrdScreechTicks > 0)
        {
            wyrdScreechTicks--;
        }
        if (wyrdBloodyScreechTicks > 0)
        {
            wyrdBloodyScreechTicks--;
        }
        if (wyrdSlamHighlightTicks > 0)
        {
            wyrdSlamHighlightTicks--;
            if (wyrdSlamHighlightTicks == 0 && wyrdCycleStep == WyrdCycleStep.DOUBLE_SLAM)
            {
                wyrdSlamSafeTile = null;
                wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
                wyrdPunchCountInSet = 0;
                wyrdRecordedSet2Arms.clear();
                wyrdSlamIndex = 0;
            }
        }
        if (wyrdWallHitTicks > 0)
        {
            wyrdWallHitTicks--;
        }
        if (venatorScreechTicks > 0)
        {
            venatorScreechTicks--;
        }
        lightningShadowTiles.entrySet().removeIf(e -> {
            int next = e.getValue() - 1;
            if (next <= 0)
            {
                return true;
            }
            e.setValue(next);
            return false;
        });
    }

    private void scanWorldEntities()
    {
        drakanNpc = null;
        drakanBloodWaves.clear();
        wyrdNpc = null;
        maidenNpc = null;
        vasiliasNpc = null;
        theatreMeleeNylocas.clear();
        theatreRangedNylocas.clear();
        theatreMagicNylocas.clear();
        maidenHealers.clear();
        maidenBloodSpawns.clear();

        ivanDefenceNpc = null;
        acidicBloodvelds.clear();
        prioritySentinels.clear();
        vyrewatchNpcs.clear();
        zamorakMonks.clear();

        venatorNpcs.clear();
        sanguidaeNpcs.clear();
        crowNpcs.clear();
        sangvestiPursuer = null;

        feralVyres.clear();
        oddTrees.clear();
        maxillaBeasts.clear();
        forestMeleeNylocas.clear();
        forestRangedNylocas.clear();
        bloodSerpents.clear();

        bridgePortals.clear();
        injuredAranei.clear();

        drakanBloodPools.clear();
        wyrdBloodPools.clear();
        wyrdBloodOrShieldHazardSeenThisTick = false;
        wyrdRoarOrScreechSeenThisTick = false;

        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }

        boolean hasBridgeDrakan = false;
        boolean hasEntryHallNpc = false;

        for (NPC npc : wv.npcs())
        {
            if (npc == null)
            {
                continue;
            }
            int id = npc.getId();
            boolean dead = npc.isDead();

            if (BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(id) && !dead)
            {
                drakanNpc = npc;
                drakanRound = roundForNpcId(id);
            }
            else if (id == BloodMoonRisesIds.NPC_DRAKAN_BLOOD_WAVE && !dead)
            {
                drakanBloodWaves.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_WYRD && !dead)
            {
                wyrdNpc = npc;
            }
            else if (id == BloodMoonRisesIds.NPC_BLOOD_RAIN)
            {
                WorldPoint wp = npc.getWorldLocation();
                if (wp != null)
                {
                    drakanBloodPools.add(wp);
                    wyrdBloodPools.add(wp);
                }
            }
            else if (BloodMoonRisesIds.MAIDEN_ACTIVE_IDS.contains(id) && !dead)
            {
                maidenNpc = npc;
            }
            else if (BloodMoonRisesIds.VASILIAS_IDS.contains(id) && !dead)
            {
                vasiliasNpc = npc;
                if (id == BloodMoonRisesIds.NPC_VASILIAS_MAGIC)
                {
                    vasiliasStyle = CombatStyle.MAGIC;
                }
                else if (id == BloodMoonRisesIds.NPC_VASILIAS_RANGED)
                {
                    vasiliasStyle = CombatStyle.RANGED;
                }
                else if (id == BloodMoonRisesIds.NPC_VASILIAS_MELEE)
                {
                    vasiliasStyle = CombatStyle.MELEE;
                }
            }
            else if (BloodMoonRisesIds.THEATRE_NYLOCAS_MELEE_IDS.contains(id) && !dead)
            {
                theatreMeleeNylocas.add(npc);
            }
            else if (BloodMoonRisesIds.THEATRE_NYLOCAS_RANGED_IDS.contains(id) && !dead)
            {
                theatreRangedNylocas.add(npc);
            }
            else if (BloodMoonRisesIds.THEATRE_NYLOCAS_MAGIC_IDS.contains(id) && !dead)
            {
                theatreMagicNylocas.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_MAIDEN_HEALER && !dead)
            {
                maidenHealers.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_MAIDEN_BLOOD_SPAWN && !dead)
            {
                maidenBloodSpawns.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_IVAN_DEFENCE)
            {
                ivanDefenceNpc = npc;
                double pct = computeHpPercent(npc);
                if (pct > 0)
                {
                    ivanHpPercent = pct;
                }
            }
            else if (id == BloodMoonRisesIds.NPC_ACIDIC_BLOODVELD && !dead)
            {
                acidicBloodvelds.add(npc);
            }
            else if ((BloodMoonRisesIds.DEFENDING_IVAN_SENTINEL_IDS.contains(id)
                    || BloodMoonRisesIds.REFINERY_SENTINEL_IDS.contains(id)) && !dead)
            {
                prioritySentinels.add(npc);
            }
            else if ((BloodMoonRisesIds.DEFENDING_IVAN_VYREWATCH_IDS.contains(id)
                    || BloodMoonRisesIds.CROMBWICK_VYREWATCH_IDS.contains(id)) && !dead)
            {
                vyrewatchNpcs.add(npc);
            }
            else if (BloodMoonRisesIds.PATERDOMUS_MONK_IDS.contains(id) && !dead)
            {
                zamorakMonks.add(npc);
            }
            else if (BloodMoonRisesIds.ALL_VENATOR_IDS.contains(id) && !dead)
            {
                venatorNpcs.add(npc);
            }
            else if (BloodMoonRisesIds.SANGUIDAE_IDS.contains(id) && !dead)
            {
                sanguidaeNpcs.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_CROW && !dead)
            {
                crowNpcs.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_SANGVESTI_DRAKAN)
            {
                sangvestiPursuer = npc;
            }
            else if (BloodMoonRisesIds.FERAL_VYRE_IDS.contains(id) && !dead)
            {
                feralVyres.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_ODD_TREE)
            {
                oddTrees.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_MAXILLA_BEAST)
            {
                maxillaBeasts.add(npc);
            }
            else if (BloodMoonRisesIds.FOREST_NYLOCAS_MELEE_IDS.contains(id) && !dead)
            {
                forestMeleeNylocas.add(npc);
            }
            else if (BloodMoonRisesIds.FOREST_NYLOCAS_RANGED_IDS.contains(id) && !dead)
            {
                forestRangedNylocas.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_BLOOD_SERPENT)
            {
                bloodSerpents.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_BRIDGE_PORTAL && !dead)
            {
                bridgePortals.add(npc);
            }
            else if (id == BloodMoonRisesIds.NPC_BRIDGE_DRAKAN)
            {
                hasBridgeDrakan = true;
            }
            else if (BloodMoonRisesIds.INJURED_ARANEI_IDS.contains(id))
            {
                injuredAranei.add(npc);
                hasEntryHallNpc = true;
            }
            else if (BloodMoonRisesIds.ACTIVE_ARANEI_DEFENCE_IDS.contains(id)
                    || id == BloodMoonRisesIds.NPC_ENTRY_HALL_EFARITAY)
            {
                hasEntryHallNpc = true;
            }
        }

        scanGraphicsObjects(wv);
        scanSceneObjects(wv);
        evaluateWyrdHazardStateAfterScan();

        boolean hasDrakanInterludeNpc = !drakanBloodWaves.isEmpty()
                || hasNpcInView(wv, BloodMoonRisesIds.NPC_DRAKAN_FINAL_PORTAL)
                || hasNpcInView(wv, BloodMoonRisesIds.NPC_DRAKAN_AFTERIMAGE);
        boolean hasTheatreNpc = maidenNpc != null || vasiliasNpc != null
                || !theatreMeleeNylocas.isEmpty() || !theatreRangedNylocas.isEmpty() || !theatreMagicNylocas.isEmpty();
        boolean hasSiege = hasBridgeDrakan || !bridgePortals.isEmpty() || hasEntryHallNpc
                || !damagedPillars.isEmpty() || !damagedWindows.isEmpty();
        boolean hasIvanFight = ivanDefenceNpc != null || !acidicBloodvelds.isEmpty()
                || containsAnyId(prioritySentinels, BloodMoonRisesIds.DEFENDING_IVAN_SENTINEL_IDS)
                || containsAnyId(vyrewatchNpcs, BloodMoonRisesIds.DEFENDING_IVAN_VYREWATCH_IDS);
        boolean hasRefinery = containsAnyId(prioritySentinels, BloodMoonRisesIds.REFINERY_SENTINEL_IDS)
                || !refineryBloodOrbs.isEmpty();
        boolean inSotfa = client.getVarbitValue(BloodMoonRisesIds.VARBIT_IN_SOTFA_FOREST_INSTANCE) == 1
                || !feralVyres.isEmpty() || !maxillaBeasts.isEmpty()
                || !forestMeleeNylocas.isEmpty() || !forestRangedNylocas.isEmpty()
                || !bloodSerpents.isEmpty() || hasDarkwoodTick;
        boolean inSangvestiPursuit = sangvestiPursuer != null
                || client.getVarbitValue(BloodMoonRisesIds.VARBIT_SANGVESTI_BEING_PURSUED) == 1;
        boolean hasCastleHazards = !venatorNpcs.isEmpty() || !sanguidaeNpcs.isEmpty() || !crowNpcs.isEmpty();
        boolean hasCrombwick = containsAnyId(vyrewatchNpcs, BloodMoonRisesIds.CROMBWICK_VYREWATCH_IDS);
        boolean hasMonks = !zamorakMonks.isEmpty();

        activeEncounter = resolveActiveEncounter(
                drakanNpc != null || hasDrakanInterludeNpc,
                wyrdNpc != null,
                hasTheatreNpc,
                hasSiege,
                hasIvanFight,
                hasRefinery,
                inSotfa,
                inSangvestiPursuit,
                hasCastleHazards,
                hasCrombwick,
                hasMonks
        );

        if (hasBridgeDrakan || !bridgePortals.isEmpty())
        {
            siegeSubMode = SiegeSubMode.BRIDGE_PORTALS;
        }
        else if (hasEntryHallNpc || !damagedPillars.isEmpty() || !damagedWindows.isEmpty())
        {
            siegeSubMode = SiegeSubMode.PALACE_HALL;
        }
        else
        {
            siegeSubMode = SiegeSubMode.NONE;
        }
    }

    public static BloodMoonRisesEncounter resolveActiveEncounter(
            boolean hasDrakan,
            boolean hasWyrd,
            boolean hasTheatre,
            boolean hasSiege,
            boolean hasIvanFight,
            boolean hasRefinery,
            boolean inSotfa,
            boolean inSangvestiPursuit,
            boolean hasCastleHazards,
            boolean hasCrombwick,
            boolean hasMonks)
    {
        if (hasDrakan)
        {
            return BloodMoonRisesEncounter.DRAKAN_FIGHT;
        }
        if (hasWyrd)
        {
            return BloodMoonRisesEncounter.WYRD_FIGHT;
        }
        if (hasTheatre)
        {
            return BloodMoonRisesEncounter.THEATRE_GAUNTLET;
        }
        if (hasSiege)
        {
            return BloodMoonRisesEncounter.DRAKANS_SIEGE;
        }
        if (hasIvanFight)
        {
            return BloodMoonRisesEncounter.DEFENDING_IVAN;
        }
        if (hasRefinery)
        {
            return BloodMoonRisesEncounter.DAEYALT_REFINERY;
        }
        if (inSotfa)
        {
            return BloodMoonRisesEncounter.SOTFA_FOREST;
        }
        if (inSangvestiPursuit)
        {
            return BloodMoonRisesEncounter.SANGVESTI_PURSUIT;
        }
        if (hasCastleHazards)
        {
            return BloodMoonRisesEncounter.CASTLE_DRAKAN_HAZARDS;
        }
        if (hasCrombwick)
        {
            return BloodMoonRisesEncounter.CROMBWICK_MANOR;
        }
        if (hasMonks)
        {
            return BloodMoonRisesEncounter.PATERDOMUS_MONKS;
        }
        return BloodMoonRisesEncounter.NONE;
    }

    private void scanGraphicsObjects(WorldView wv)
    {
        drakanSparkleTiles.clear();
        if (wv.getGraphicsObjects() == null)
        {
            return;
        }

        for (GraphicsObject gfx : wv.getGraphicsObjects())
        {
            if (gfx == null || gfx.finished())
            {
                continue;
            }
            int id = gfx.getId();
            if (wyrdNpc != null && BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS.contains(id))
            {
                wyrdBloodOrShieldHazardSeenThisTick = true;
            }
            else if (wyrdNpc != null && id == BloodMoonRisesIds.SPOTANIM_WYRD_ROAR)
            {
                wyrdRoarOrScreechSeenThisTick = true;
            }

            LocalPoint lp = gfx.getLocation();
            if (lp == null)
            {
                continue;
            }
            WorldPoint wp = WorldPoint.fromLocal(client, lp);
            if (wp == null)
            {
                continue;
            }

            if (BloodMoonRisesIds.DRAKAN_SPARKLE_SPOTANIMS.contains(id))
            {
                drakanSparkleTiles.add(wp);
            }
            else if (BloodMoonRisesIds.WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS.contains(id))
            {
                drakanBloodPools.add(wp);
                wyrdBloodPools.add(wp);
                wyrdBloodOrShieldHazardSeenThisTick = true;
            }
        }
    }

    private void evaluateWyrdHazardStateAfterScan()
    {
        if (wyrdNpc == null && activeEncounter != BloodMoonRisesEncounter.WYRD_FIGHT)
        {
            return;
        }
        boolean bloodOrShieldHazard = hasActiveWyrdBloodOrShieldHazard();
        boolean roarOrScreechAnim = wyrdRoarOrScreechSeenThisTick
                || (wyrdNpc != null && (hasActorSpotAnim(wyrdNpc, BloodMoonRisesIds.SPOTANIM_WYRD_ROAR)
                || BloodMoonRisesIds.WYRD_SCREECH_ANIMS.contains(wyrdNpc.getAnimation())));

        if (bloodOrShieldHazard)
        {
            wyrdCycleStep = WyrdCycleStep.BLOODY_SCREECH;
            wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, WYRD_BLOODY_SCREECH_HOLD_TICKS);
        }
        else if (roarOrScreechAnim)
        {
            if (wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH)
            {
                wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, WYRD_BLOODY_SCREECH_HOLD_TICKS);
            }
            else
            {
                wyrdScreechTicks = Math.max(wyrdScreechTicks, 2);
            }
        }
        else if (wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH
                && wyrdBloodyScreechTicks <= 0
                && wyrdScreechTicks <= 0)
        {
            wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
            wyrdPunchCountInSet = 0;
            wyrdEscapeTiles.clear();
        }
    }

    private void scanSceneObjects(WorldView wv)
    {
        refineryBloodOrbs.clear();
        maidenBloodPools.clear();
        damagedPillars.clear();
        damagedWindows.clear();
        siegeSupplyCrates.clear();

        if (wv.getScene() == null)
        {
            return;
        }
        Tile[][][] tiles = wv.getScene().getTiles();
        int plane = wv.getPlane();
        if (tiles == null || plane < 0 || plane >= tiles.length)
        {
            return;
        }

        for (int x = 0; x < Constants.SCENE_SIZE; x++)
        {
            for (int y = 0; y < Constants.SCENE_SIZE; y++)
            {
                Tile tile = tiles[plane][x][y];
                if (tile == null)
                {
                    continue;
                }
                GroundObject groundObj = tile.getGroundObject();
                if (groundObj != null)
                {
                    int groundId = groundObj.getId();
                    WorldPoint wp = groundObj.getWorldLocation();
                    if (wp != null)
                    {
                        if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(groundId))
                        {
                            maidenBloodPools.add(wp);
                        }
                        else if (groundId == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
                        {
                            wyrdBloodPools.add(wp);
                            drakanBloodPools.add(wp);
                        }
                    }
                }

                GameObject[] gameObjects = tile.getGameObjects();
                if (gameObjects == null)
                {
                    continue;
                }
                for (GameObject go : gameObjects)
                {
                    if (go == null)
                    {
                        continue;
                    }
                    int id = go.getId();
                    WorldPoint wp = go.getWorldLocation();
                    if (wp == null)
                    {
                        continue;
                    }
                    if (id == BloodMoonRisesIds.OBJ_BLOOD_ORB)
                    {
                        refineryBloodOrbs.add(wp);
                    }
                    else if (id == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
                    {
                        wyrdBloodPools.add(wp);
                        drakanBloodPools.add(wp);
                    }
                    else if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(id))
                    {
                        maidenBloodPools.add(wp);
                    }
                    else if (id == BloodMoonRisesIds.OBJ_DAMAGED_PILLAR)
                    {
                        damagedPillars.add(wp);
                    }
                    else if (id == BloodMoonRisesIds.OBJ_DAMAGED_WINDOW)
                    {
                        damagedWindows.add(wp);
                    }
                    else if (id == BloodMoonRisesIds.OBJ_HAMMER_CRATE || id == BloodMoonRisesIds.OBJ_POTION_CRATE)
                    {
                        siegeSupplyCrates.add(wp);
                    }
                }
            }
        }
    }

    private void updateEncounterLogic()
    {
        Player local = client.getLocalPlayer();
        WorldPoint playerTile = local != null ? local.getWorldLocation() : null;

        if (activeEncounter == BloodMoonRisesEncounter.DRAKAN_FIGHT)
        {
            updateDrakanState(playerTile);
        }
        if (activeEncounter == BloodMoonRisesEncounter.WYRD_FIGHT)
        {
            updateWyrdState(local, playerTile);
        }
        if (activeEncounter == BloodMoonRisesEncounter.THEATRE_GAUNTLET)
        {
            updateTheatreWave();
        }
        if (activeEncounter == BloodMoonRisesEncounter.CASTLE_DRAKAN_HAZARDS)
        {
            updateVenatorState(playerTile);
        }
        if (activeEncounter == BloodMoonRisesEncounter.SOTFA_FOREST)
        {
            updateSotfaState(local, playerTile);
        }
    }

    private void updateDrakanState(WorldPoint playerTile)
    {
        pruneAndSyncDrakanMagicProjectiles();
        if (drakanNpc != null)
        {
            double pct = computeHpPercent(drakanNpc);
            if (pct > 0)
            {
                drakanHpPercent = pct;
                drakanEstimatedHp = (int) Math.round(3000.0 * (pct / 100.0));
            }
            scanActorSpotanimsForDrakan(drakanNpc);

            if (drakanRound == DrakanFightRound.ROUND_4_FINAL_ROOFTOP)
            {
                if (drakanEstimatedHp <= 900 && !drakanBloodWaves.isEmpty())
                {
                    drakanPhase = DrakanPhase.PHASE_3_SPEAR_DASH;
                }
                else if (!drakanBloodWaves.isEmpty())
                {
                    drakanPhase = DrakanPhase.PHASE_2_BLOOD_WAVES;
                }
                else if (drakanMagicThreatTicks > 0)
                {
                    drakanPhase = drakanEstimatedHp <= 900
                            ? DrakanPhase.PHASE_3_BLOOD_STRIKES
                            : DrakanPhase.PHASE_2_BLOOD_STRIKES;
                }
                else if (drakanEstimatedHp <= 900)
                {
                    drakanPhase = drakanAfterimageCount > 0
                            ? DrakanPhase.PHASE_3_SPEAR_DASH
                            : DrakanPhase.PHASE_3_FINAL_COMBAT;
                }
                else if (drakanEstimatedHp <= 2100)
                {
                    drakanPhase = DrakanPhase.PHASE_2_COMBAT;
                }
                else
                {
                    drakanPhase = DrakanPhase.PHASE_1;
                }
            }

            int bossSize = Math.max(2, drakanNpc.getComposition() != null ? drakanNpc.getComposition().getSize() : 2);
            Direction bossToPlayer = BloodMoonRisesCombatSolver.cardinalDirectionFromBossToPlayer(
                    drakanNpc.getWorldLocation(), bossSize, playerTile);
            drakanBackingSpace = BloodMoonRisesCombatSolver.computeDrakanBackingSpace(
                    playerTile, bossToPlayer, 5, this::isTileWalkable);

            recomputeDrakanDodgePlan(playerTile);

            if (drakanCleaveType != DrakanCleaveType.NONE)
            {
                Direction facing = BloodMoonRisesCombatSolver.directionFromOrientation(drakanNpc.getOrientation());
                BloodMoonRisesCombatSolver.CleaveZones zones = BloodMoonRisesCombatSolver.computeDrakanCleaveZones(
                        drakanNpc.getWorldLocation(), bossSize, facing, drakanCleaveType);
                drakanCleaveDangerTiles.clear();
                drakanCleaveDangerTiles.addAll(zones.getDangerTiles());
                drakanCleaveSafeTiles.clear();
                drakanCleaveSafeTiles.addAll(zones.getSafeTiles());
            }
        }
        else if (!drakanBloodWaves.isEmpty())
        {
            drakanPhase = DrakanPhase.PHASE_2_BLOOD_WAVES;
        }
        else if (drakanAfterimageCount > 0)
        {
            drakanPhase = DrakanPhase.PHASE_3_SPEAR_DASH;
        }

        // Refresh dash dodge tiles relative to current player tile
        if (drakanAfterimageInitialDir != null && playerTile != null && drakanDashResetTicks > 0)
        {
            drakanDashSafeTiles.clear();
            drakanDashSafeTiles.addAll(
                    BloodMoonRisesCombatSolver.computeDrakanPhase3DashDodgeTiles(playerTile, drakanAfterimageInitialDir));
        }
    }

    private void updateWyrdState(Player local, WorldPoint playerTile)
    {
        if (wyrdNpc == null)
        {
            return;
        }
        double pct = computeHpPercent(wyrdNpc);
        if (pct > 0)
        {
            wyrdHpPercent = pct;
        }

        int wyrdSize = Math.max(3, wyrdNpc.getComposition() != null ? wyrdNpc.getComposition().getSize() : 3);
        int dist = BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(playerTile, wyrdNpc.getWorldLocation(), wyrdSize);
        CombatStyle weaponStyle = BloodMoonRisesCombatSolver.classifyWeaponStyle(equippedWeaponName);
        wyrdRangedStrategy = weaponStyle == CombatStyle.RANGED && dist > 1;

        if (wyrdCycleStep == WyrdCycleStep.SCREECH_2 || wyrdCycleStep == WyrdCycleStep.DOUBLE_SLAM)
        {
            WyrdArm currentArm = wyrdSlamIndex < wyrdRecordedSet2Arms.size()
                    ? wyrdRecordedSet2Arms.get(wyrdSlamIndex)
                    : null;
            if (currentArm != null && playerTile != null)
            {
                Direction wyrdFacing = BloodMoonRisesCombatSolver.directionFromOrientation(wyrdNpc.getOrientation());
                wyrdSlamSafeTile = BloodMoonRisesCombatSolver.computeWyrdDoubleSlamSafeTile(
                        playerTile, wyrdFacing, currentArm);
            }
        }
        else
        {
            wyrdSlamSafeTile = null;
        }

        if (isWyrdBloodPoolPhaseActive() && playerTile != null)
        {
            wyrdEscapeTiles.clear();
            wyrdEscapeTiles.addAll(BloodMoonRisesCombatSolver.computeWyrdBloodyScreechEscapeTiles(
                    playerTile, wyrdNpc.getWorldLocation(), wyrdSize, wyrdBloodPools, this::isTileWalkable));
        }
        else
        {
            wyrdEscapeTiles.clear();
        }
    }

    private void updateTheatreWave()
    {
        if (maidenNpc != null)
        {
            tobWave = ToBWave.MAIDEN;
        }
        else if (vasiliasNpc != null)
        {
            tobWave = ToBWave.VASILIAS;
        }
        else if (!theatreMeleeNylocas.isEmpty() || !theatreRangedNylocas.isEmpty() || !theatreMagicNylocas.isEmpty())
        {
            tobWave = ToBWave.NYLOCAS_WAVE;
        }
        else
        {
            tobWave = ToBWave.NONE;
        }
    }

    private void updateVenatorState(WorldPoint playerTile)
    {
        venatorInMeleeRange = false;
        if (playerTile == null)
        {
            return;
        }
        for (NPC venator : venatorNpcs)
        {
            if (venator == null)
            {
                continue;
            }
            int size = Math.max(2, venator.getComposition() != null ? venator.getComposition().getSize() : 2);
            if (BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(playerTile, venator.getWorldLocation(), size) <= 1)
            {
                venatorInMeleeRange = true;
                break;
            }
        }
    }

    private void updateSotfaState(Player local, WorldPoint playerTile)
    {
        healingFeralVyreIndices.clear();
        Actor playerTarget = local != null ? local.getInteracting() : null;
        for (NPC vyre : feralVyres)
        {
            if (vyre == null)
            {
                continue;
            }
            int idx = vyre.getIndex();
            int curRatio = vyre.getHealthRatio();
            Integer prevRatio = lastFeralVyreHealth.get(idx);
            boolean healed = prevRatio != null && curRatio > prevRatio;
            boolean hasSwapSpot = vyre.hasSpotAnim(BloodMoonRisesIds.SPOTANIM_FERAL_VYRE)
                    || vyre.getAnimation() == BloodMoonRisesIds.ANIM_FERAL_VYRE_SPAWN;
            if (healed || (hasSwapSpot && playerTarget != vyre))
            {
                healingFeralVyreIndices.add(idx);
            }
            if (curRatio >= 0)
            {
                lastFeralVyreHealth.put(idx, curRatio);
            }
        }

        maxillaThreatLevel = MaxillaThreatLevel.SAFE;
        if (!maxillaBeasts.isEmpty() && playerTile != null)
        {
            for (NPC beast : maxillaBeasts)
            {
                if (beast == null)
                {
                    continue;
                }
                int size = Math.max(2, beast.getComposition() != null ? beast.getComposition().getSize() : 2);
                MaxillaThreatLevel level = BloodMoonRisesCombatSolver.classifyMaxillaThreat(
                        playerTile, beast.getWorldLocation(), size, runEnabled);
                if (level.ordinal() > maxillaThreatLevel.ordinal())
                {
                    maxillaThreatLevel = level;
                }
            }
        }

        if (!feralVyres.isEmpty())
        {
            sotfaSubMode = SotfaSubMode.FERAL_VYRES;
        }
        else if (!maxillaBeasts.isEmpty())
        {
            sotfaSubMode = SotfaSubMode.MAXILLA_BEASTS;
        }
        else if (!forestMeleeNylocas.isEmpty() || !forestRangedNylocas.isEmpty())
        {
            sotfaSubMode = SotfaSubMode.FOREST_NYLOCAS;
        }
        else if (!bloodSerpents.isEmpty())
        {
            sotfaSubMode = SotfaSubMode.BLOOD_SERPENTS;
        }
        else if (hasDarkwoodTick || !oddTrees.isEmpty())
        {
            sotfaSubMode = SotfaSubMode.DARKWOOD_TICKS;
        }
        else
        {
            sotfaSubMode = SotfaSubMode.NONE;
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

        if (id == BloodMoonRisesIds.NPC_DRAKAN_BLOOD_WAVE)
        {
            if (totalTicks - lastBloodWaveBurstTick >= 2)
            {
                drakanWaveIndex++;
            }
            lastBloodWaveBurstTick = totalTicks;
        }
        else if (id == BloodMoonRisesIds.NPC_DRAKAN_AFTERIMAGE)
        {
            Player local = client.getLocalPlayer();
            if (local != null && local.getWorldLocation() != null && npc.getWorldLocation() != null)
            {
                if (drakanDashResetTicks <= 0 || drakanAfterimageCount >= 3)
                {
                    drakanAfterimageCount = 0;
                    drakanAfterimageInitialDir = BloodMoonRisesCombatSolver.cardinalDirectionFromBossToPlayer(
                            local.getWorldLocation(), 1, npc.getWorldLocation());
                }
                drakanAfterimageCount++;
                drakanDashResetTicks = 8;
                drakanDashSafeTiles.clear();
                if (drakanAfterimageInitialDir != null)
                {
                    drakanDashSafeTiles.addAll(BloodMoonRisesCombatSolver.computeDrakanPhase3DashDodgeTiles(
                            local.getWorldLocation(), drakanAfterimageInitialDir));
                }
            }
        }
        else if (id == BloodMoonRisesIds.NPC_WYRD && !npc.isDead())
        {
            wyrdNpc = npc;
        }
        else if (id == BloodMoonRisesIds.NPC_BLOOD_RAIN)
        {
            WorldPoint wp = npc.getWorldLocation();
            if (wp != null)
            {
                drakanBloodPools.add(wp);
                wyrdBloodPools.add(wp);
            }
            if (isWyrdEncounterActive())
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
            }
        }
        else if (id == BloodMoonRisesIds.NPC_MAIDEN_HEALER && config.soundAlerts())
        {
            triggerMechanicSound();
        }
        else if (id == BloodMoonRisesIds.NPC_ACIDIC_BLOODVELD && config.soundAlerts())
        {
            triggerMechanicSound();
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
        int id = npc.getId();

        if (id == BloodMoonRisesIds.NPC_CROW)
        {
            long remaining = crowNpcs.stream().filter(c -> c != npc && !c.isDead()).count();
            if (remaining > 0)
            {
                crowEnraged = true;
            }
            else
            {
                crowEnraged = false;
            }
        }
        else if (BloodMoonRisesIds.FERAL_VYRE_IDS.contains(id))
        {
            lastFeralVyreHealth.remove(npc.getIndex());
            healingFeralVyreIndices.remove(npc.getIndex());
        }
        else if (id == BloodMoonRisesIds.NPC_BLOOD_RAIN)
        {
            WorldPoint wp = npc.getWorldLocation();
            if (wp != null)
            {
                wyrdBloodPools.remove(wp);
                drakanBloodPools.remove(wp);
            }
            if (isWyrdEncounterActive() && wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH)
            {
                wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, WYRD_BLOODY_SCREECH_HOLD_TICKS);
            }
        }
        else if (BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(id))
        {
            clearDrakanComboState();
            clearDrakanMagicThreat();
            drakanCleaveType = DrakanCleaveType.NONE;
            drakanCleaveTicks = 0;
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
        if (id == BloodMoonRisesIds.NPC_VASILIAS_MAGIC)
        {
            vasiliasStyle = CombatStyle.MAGIC;
        }
        else if (id == BloodMoonRisesIds.NPC_VASILIAS_RANGED)
        {
            vasiliasStyle = CombatStyle.RANGED;
        }
        else if (id == BloodMoonRisesIds.NPC_VASILIAS_MELEE)
        {
            vasiliasStyle = CombatStyle.MELEE;
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        Actor actor = event.getActor();
        if (actor == null)
        {
            return;
        }
        int anim = actor.getAnimation();
        if (anim == -1)
        {
            return;
        }

        Player local = client.getLocalPlayer();
        if (actor == local)
        {
            if (BloodMoonRisesIds.PLAYER_DODGE_ANIMS.contains(anim) && isDrakanDodgeWindowActive())
            {
                advanceDrakanComboStep();
            }
            return;
        }

        if (!(actor instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) actor;
        int npcId = npc.getId();

        if (BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(npcId))
        {
            handleDrakanAnimation(anim);
        }
        else if (npcId == BloodMoonRisesIds.NPC_WYRD)
        {
            handleWyrdAnimation(anim);
        }
        else if (BloodMoonRisesIds.ALL_VENATOR_IDS.contains(npcId))
        {
            if (anim == BloodMoonRisesIds.ANIM_VENATOR_SCREECH)
            {
                venatorScreechTicks = 5;
            }
        }
    }

    private void handleDrakanAnimation(int anim)
    {
        if (BloodMoonRisesIds.DRAKAN_DEATH_ANIMS.contains(anim))
        {
            clearDrakanComboState();
            clearDrakanMagicThreat();
            return;
        }
        if (BloodMoonRisesIds.DRAKAN_MELEE_ANIMS.contains(anim))
        {
            clearDrakanComboState();
            clearDrakanPreLaunchMagicAndSwitchIfIdle();
            return;
        }
        if (BloodMoonRisesIds.DRAKAN_MAGIC_ANIMS.contains(anim))
        {
            clearDrakanComboState();
            armDrakanPreLaunchMagic();
            triggerMechanicSound();
            handleAutoPrayers();
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_TELEGRAPH_ANIMS.contains(anim))
        {
            clearDrakanPreLaunchMagicAndSwitchIfIdle();
            if (drakanComboPhase != DrakanComboPhase.TELEGRAPHING)
            {
                clearDrakanComboState();
                drakanComboPhase = DrakanComboPhase.TELEGRAPHING;
            }
            drakanComboTimeoutTicks = 8;
            drakanComboUpdatedThisTick = true;
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_READY_ANIMS.contains(anim))
        {
            triggerDrakanRedGlow(false);
        }
        else if (BloodMoonRisesIds.DRAKAN_LEFT_JAB_ANIMS.contains(anim)
                || BloodMoonRisesIds.DRAKAN_RIGHT_JAB_ANIMS.contains(anim)
                || BloodMoonRisesIds.DRAKAN_SPIN_ANIMS.contains(anim))
        {
            advanceDrakanComboStep();
        }
        else if (BloodMoonRisesIds.DRAKAN_STAB_TELEGRAPH_ANIMS.contains(anim))
        {
            clearDrakanComboState();
            clearDrakanPreLaunchMagicAndSwitchIfIdle();
            drakanCleaveType = DrakanCleaveType.FRONT_BACK_STAB;
            drakanCleaveTicks = 6;
        }
        else if (BloodMoonRisesIds.DRAKAN_SWIPE_TELEGRAPH_ANIMS.contains(anim))
        {
            clearDrakanComboState();
            clearDrakanPreLaunchMagicAndSwitchIfIdle();
            drakanCleaveType = DrakanCleaveType.SEMICIRCLE_SWIPE;
            drakanCleaveTicks = 7;
        }
        else if (BloodMoonRisesIds.DRAKAN_STAB_HIT_ANIMS.contains(anim)
                || BloodMoonRisesIds.DRAKAN_SWIPE_HIT_ANIMS.contains(anim))
        {
            drakanCleaveType = DrakanCleaveType.NONE;
            drakanCleaveTicks = 0;
            drakanCleaveDangerTiles.clear();
            drakanCleaveSafeTiles.clear();
        }
        else if (BloodMoonRisesIds.DRAKAN_PHASE_OUT_ANIMS.contains(anim))
        {
            clearDrakanComboState();
        }
    }

    private void advanceDrakanComboStep()
    {
        if (drakanComboQueue.isEmpty())
        {
            clearDrakanComboState();
            return;
        }
        if (drakanComboAdvancedThisPacketBatch || totalTicks == lastDrakanComboAdvanceTick)
        {
            return;
        }
        drakanComboAdvancedThisPacketBatch = true;
        lastDrakanComboAdvanceTick = totalTicks;

        DrakanComboStep popped = drakanComboQueue.pollFirst();
        if (popped == DrakanComboStep.LEFT || popped == DrakanComboStep.RIGHT)
        {
            lastDrakanSideStep = popped;
        }
        drakanComboCompletedSteps++;

        if (drakanComboQueue.isEmpty())
        {
            clearDrakanComboState();
            return;
        }

        drakanComboPhase = DrakanComboPhase.EXECUTING;
        drakanRedGlowTicks = 2;
        drakanComboTimeoutTicks = 4;
        drakanComboUpdatedThisTick = true;
        drakanComboBeatStartMillis = System.currentTimeMillis();
        drakanComboWindowDurationMs = 600;
        recomputeDrakanDodgePlan(getLocalPlayerTile());

        if (config != null && config.soundAlerts() && config.drakanComboBeatAudio()
                && totalTicks - lastDrakanComboBeatSoundTick >= 1)
        {
            Rs2SoundAlert.triggerAlert("", config.soundVolume());
            lastDrakanComboBeatSoundTick = totalTicks;
        }
    }

    private void handleWyrdAnimation(int anim)
    {
        if (anim == BloodMoonRisesIds.ANIM_WYRD_PUNCH_RIGHT || anim == BloodMoonRisesIds.ANIM_WYRD_PUNCH_LEFT)
        {
            WyrdArm arm = anim == BloodMoonRisesIds.ANIM_WYRD_PUNCH_RIGHT ? WyrdArm.RIGHT : WyrdArm.LEFT;
            if (wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH)
            {
                if (!wyrdBloodPools.isEmpty() || hasActiveWyrdBloodOrShieldHazard())
                {
                    return;
                }
                wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
                wyrdBloodyScreechTicks = 0;
                wyrdScreechTicks = 0;
                wyrdPunchCountInSet = 0;
                wyrdRecordedSet2Arms.clear();
                wyrdSlamIndex = 0;
                wyrdEscapeTiles.clear();
            }
            else if (wyrdCycleStep == WyrdCycleStep.DOUBLE_SLAM)
            {
                wyrdCycleStep = WyrdCycleStep.PUNCH_SET_1;
                wyrdPunchCountInSet = 0;
                wyrdRecordedSet2Arms.clear();
                wyrdSlamIndex = 0;
            }

            if (wyrdCycleStep == WyrdCycleStep.PUNCH_SET_1)
            {
                wyrdPunchCountInSet++;
                if (wyrdPunchCountInSet >= 2)
                {
                    wyrdPunchCountInSet = 0;
                }
            }
            else if (wyrdCycleStep == WyrdCycleStep.PUNCH_SET_2)
            {
                if (wyrdRecordedSet2Arms.size() < 2)
                {
                    wyrdRecordedSet2Arms.add(arm);
                }
            }
        }
        else if (BloodMoonRisesIds.WYRD_SCREECH_ANIMS.contains(anim))
        {
            triggerWyrdScreechImmediate();
        }
        else if (BloodMoonRisesIds.WYRD_TANTRUM_ANIMS.contains(anim))
        {
            if (isWyrdBloodPoolPhaseActive())
            {
                return;
            }
            wyrdCycleStep = WyrdCycleStep.DOUBLE_SLAM;
            wyrdSlamHighlightTicks = 4;
            if (wyrdSlamIndex < wyrdRecordedSet2Arms.size() - 1)
            {
                wyrdSlamIndex++;
            }
        }
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        Actor actor = event.getActor();
        if (actor == null)
        {
            return;
        }
        Player local = client != null ? client.getLocalPlayer() : null;
        if (actor == local)
        {
            handleLocalPlayerGraphicChanged(local);
            return;
        }
        if (!(actor instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) actor;
        int npcId = npc.getId();

        if (BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(npcId))
        {
            scanActorSpotanimsForDrakan(npc);
        }
        else if (npcId == BloodMoonRisesIds.NPC_WYRD)
        {
            wyrdNpc = npc;
            if (hasActorAnySpotAnim(npc, BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS)
                    || hasActorAnySpotAnim(npc, BloodMoonRisesIds.WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS))
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
            }
            if (hasActorSpotAnim(npc, BloodMoonRisesIds.SPOTANIM_WYRD_ROAR))
            {
                triggerWyrdScreechImmediate();
            }
            if (!isWyrdBloodPoolPhaseActive() && hasActorAnySpotAnim(npc, BloodMoonRisesIds.WYRD_TANTRUM_SPOTANIMS))
            {
                wyrdCycleStep = WyrdCycleStep.DOUBLE_SLAM;
                wyrdSlamHighlightTicks = 4;
            }
        }
        else if (BloodMoonRisesIds.ALL_VENATOR_IDS.contains(npcId))
        {
            for (int id : BloodMoonRisesIds.VENATOR_ROAR_SPOTANIMS)
            {
                if (npc.hasSpotAnim(id))
                {
                    venatorScreechTicks = Math.max(venatorScreechTicks, 5);
                    break;
                }
            }
        }
    }

    private void handleLocalPlayerGraphicChanged(Player local)
    {
        if (local == null)
        {
            return;
        }
        IterableHashTable<ActorSpotAnim> spotAnims = local.getSpotAnims();
        if (spotAnims != null)
        {
            int fallbackCycle = client != null ? client.getGameCycle() : totalTicks * 30;
            for (ActorSpotAnim sa : spotAnims)
            {
                if (sa != null && sa.getId() == BloodMoonRisesIds.SPOTANIM_BLOOD_BOLT_IMPACT)
                {
                    int cycle = sa.getStartCycle() > 0 ? sa.getStartCycle() : fallbackCycle;
                    if (consumedDrakanMagicImpactCycles.add(cycle))
                    {
                        resolveDrakanMagicImpact(true);
                    }
                    break;
                }
            }
            return;
        }

        if (local.hasSpotAnim(BloodMoonRisesIds.SPOTANIM_BLOOD_BOLT_IMPACT))
        {
            resolveDrakanMagicImpact(true);
        }
    }

    private void scanActorSpotanimsForDrakan(NPC drakan)
    {
        if (drakan == null)
        {
            return;
        }
        IterableHashTable<ActorSpotAnim> spotAnims = drakan.getSpotAnims();
        if (spotAnims != null)
        {
            int fallbackCycle = client != null ? client.getGameCycle() : totalTicks * 30;
            for (ActorSpotAnim sa : spotAnims)
            {
                if (sa == null)
                {
                    continue;
                }
                int id = sa.getId();
                int cycle = sa.getStartCycle() > 0 ? sa.getStartCycle() : fallbackCycle;
                handleDrakanSpotanimId(id, cycle);
            }
            return;
        }

        // Fallback for lightweight mocks where getSpotAnims() is null
        int cycle = client != null ? client.getGameCycle() : totalTicks * 30;
        for (int id : BloodMoonRisesIds.DRAKAN_BLOOD_BOLT_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_LEFT_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_SPIN_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_RED_GLOW_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_LEFT_EXEC_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_EXEC_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
        for (int id : BloodMoonRisesIds.DRAKAN_COMBO_SPIN_EXEC_SPOTANIMS)
        {
            if (drakan.hasSpotAnim(id))
            {
                handleDrakanSpotanimId(id, cycle);
                break;
            }
        }
    }

    private void handleDrakanSpotanimId(int id, int startCycle)
    {
        if (BloodMoonRisesIds.DRAKAN_BLOOD_BOLT_SPOTANIMS.contains(id))
        {
            long spawnKey = (((long) id) << 32) | (startCycle & 0xFFFFFFFFL);
            if (consumedDrakanMagicSpawnKeys.add(spawnKey))
            {
                if (startCycle > 0 && lastDrakanMagicResolveCycle > 0 && startCycle <= lastDrakanMagicResolveCycle)
                {
                    return;
                }
                armDrakanPreLaunchMagic();
                handleAutoPrayers();
            }
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_LEFT_SPOTANIMS.contains(id))
        {
            recordDrakanTelegraph(DrakanComboStep.LEFT, startCycle);
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_SPOTANIMS.contains(id))
        {
            recordDrakanTelegraph(DrakanComboStep.RIGHT, startCycle);
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_SPIN_SPOTANIMS.contains(id))
        {
            recordDrakanTelegraph(DrakanComboStep.SPIN_SLAM, startCycle);
        }
        else if (BloodMoonRisesIds.DRAKAN_RED_GLOW_SPOTANIMS.contains(id))
        {
            triggerDrakanRedGlow(id == SpotanimID.VFX_DRAKAN_UNDERGLOW_45);
        }
        else if (BloodMoonRisesIds.DRAKAN_COMBO_LEFT_EXEC_SPOTANIMS.contains(id)
                || BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_EXEC_SPOTANIMS.contains(id)
                || BloodMoonRisesIds.DRAKAN_COMBO_SPIN_EXEC_SPOTANIMS.contains(id))
        {
            long execKey = (((long) id) << 32) | (startCycle & 0xFFFFFFFFL);
            boolean newlyConsumed = consumedDrakanExecSpotanimKeys.add(execKey);
            if (newlyConsumed && isDrakanDodgeWindowActive())
            {
                advanceDrakanComboStep();
            }
        }
    }

    public void recordDrakanTelegraph(DrakanComboStep step, int startCycle)
    {
        if (step == null)
        {
            return;
        }
        if (drakanComboPhase == DrakanComboPhase.READY_CLICK_NOW
                || drakanComboPhase == DrakanComboPhase.EXECUTING)
        {
            return;
        }

        // Check for opposite-side or SPIN_SLAM arrivals within <= 5 cycles (0.10s) to merge 360-degree blood rings
        // BEFORE checking size >= 4, so simultaneous L+R telegraphs upgrade to a single SPIN_SLAM beat.
        for (TimedComboStep existing : drakanTimedTelegraphs)
        {
            if (Math.abs(existing.startCycle - startCycle) <= 5)
            {
                boolean oppositeSides = (existing.step == DrakanComboStep.LEFT && step == DrakanComboStep.RIGHT)
                        || (existing.step == DrakanComboStep.RIGHT && step == DrakanComboStep.LEFT);
                boolean involvesSpin = existing.step == DrakanComboStep.SPIN_SLAM || step == DrakanComboStep.SPIN_SLAM;
                if (oppositeSides || involvesSpin)
                {
                    existing.step = DrakanComboStep.SPIN_SLAM;
                    existing.startCycle = Math.min(existing.startCycle, startCycle);
                    rebuildDrakanComboQueueFromTimed();
                    return;
                }
            }
        }

        // Coalesce same-side duplicate telegraph layers within <= 8 cycles (0.16s).
        for (TimedComboStep existing : drakanTimedTelegraphs)
        {
            if (existing.step == step && Math.abs(existing.startCycle - startCycle) <= 8)
            {
                return;
            }
        }

        if (drakanTimedTelegraphs.size() >= 4)
        {
            return;
        }
        drakanTimedTelegraphs.add(new TimedComboStep(step, startCycle));
        rebuildDrakanComboQueueFromTimed();
    }

    private void rebuildDrakanComboQueueFromTimed()
    {
        drakanTimedTelegraphs.sort((a, b) -> Integer.compare(a.startCycle, b.startCycle));
        drakanComboQueue.clear();
        for (TimedComboStep timed : drakanTimedTelegraphs)
        {
            drakanComboQueue.addLast(timed.step);
        }
        drakanComboPhase = DrakanComboPhase.TELEGRAPHING;
        drakanComboTotalSteps = drakanComboQueue.size();
        drakanComboCompletedSteps = 0;
        drakanComboTimeoutTicks = 8;
        drakanComboUpdatedThisTick = true;
        drakanDodgePlan = null;
        drakanDodgeSafeTiles.clear();
    }

    public void enqueueDrakanComboStep(DrakanComboStep step)
    {
        if (step == null)
        {
            return;
        }
        int cycle = nextSyntheticTelegraphCycle;
        nextSyntheticTelegraphCycle += 20;
        recordDrakanTelegraph(step, cycle);
    }

    public void triggerDrakanRedGlow(boolean isSlowUnderglow)
    {
        if (drakanComboQueue.isEmpty())
        {
            return;
        }
        if (drakanComboPhase == DrakanComboPhase.READY_CLICK_NOW
                || drakanComboPhase == DrakanComboPhase.EXECUTING)
        {
            return;
        }
        drakanComboPhase = DrakanComboPhase.READY_CLICK_NOW;
        drakanRedGlowTicks = 2;
        drakanComboTimeoutTicks = isSlowUnderglow ? 5 : 4;
        drakanComboUpdatedThisTick = true;
        drakanComboBeatStartMillis = System.currentTimeMillis();
        drakanComboWindowDurationMs = 600;
        recomputeDrakanDodgePlan(getLocalPlayerTile());

        if (config != null && config.soundAlerts() && totalTicks - lastDrakanComboGoSoundTick >= 1)
        {
            Rs2SoundAlert.triggerAlert("", config.soundVolume());
            lastDrakanComboGoSoundTick = totalTicks;
        }
    }

    private WorldPoint getLocalPlayerTile()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return null;
        }
        return client.getLocalPlayer().getWorldLocation();
    }

    private void recomputeDrakanDodgePlan(WorldPoint playerTile)
    {
        drakanDodgeSafeTiles.clear();
        drakanDodgePlan = null;

        if (!isDrakanDodgeWindowActive() || drakanNpc == null || playerTile == null)
        {
            return;
        }

        WorldPoint bossLoc = drakanNpc.getWorldLocation();
        if (bossLoc == null)
        {
            return;
        }
        int bossSize = Math.max(2, drakanNpc.getComposition() != null ? drakanNpc.getComposition().getSize() : 2);

        // Guard against ally targeting in Rounds 1-3 when Drakan faces away from the player
        if (drakanNpc.getInteracting() instanceof NPC)
        {
            Direction facing = BloodMoonRisesCombatSolver.directionFromOrientation(drakanNpc.getOrientation());
            int[] f = BloodMoonRisesCombatSolver.forwardOffset(facing);
            double centerX = bossLoc.getX() + (bossSize - 1) / 2.0;
            double centerY = bossLoc.getY() + (bossSize - 1) / 2.0;
            double dx = playerTile.getX() - centerX;
            double dy = playerTile.getY() - centerY;
            if (dx * f[0] + dy * f[1] <= 0.5)
            {
                return;
            }
        }

        DrakanComboStep nextStep = drakanComboQueue.peekFirst();
        if (nextStep == null)
        {
            return;
        }

        Direction bossAxis = BloodMoonRisesCombatSolver.resolveDrakanCombatAxis(
                bossLoc, bossSize, drakanNpc.getOrientation(), playerTile);
        boolean invertSides = config != null && config.invertDrakanComboSides();
        drakanDodgePlan = BloodMoonRisesCombatSolver.computeDrakanDodgePlan(
                bossLoc, bossSize, bossAxis, playerTile, nextStep, invertSides);
        if (drakanDodgePlan != null && drakanDodgePlan.getPrimarySafeTile() != null)
        {
            drakanDodgeSafeTiles.add(drakanDodgePlan.getPrimarySafeTile());
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject gfx = event.getGraphicsObject();
        if (gfx == null || client == null)
        {
            return;
        }
        int id = gfx.getId();
        LocalPoint lp = gfx.getLocation();
        WorldPoint wp = lp != null ? WorldPoint.fromLocal(client, lp) : null;

        if (wp != null && BloodMoonRisesIds.DRAKAN_LIGHTNING_SHADOW_SPOTANIMS.contains(id))
        {
            lightningShadowTiles.put(wp, 5);
        }
        else if (BloodMoonRisesIds.WYRD_BLOOD_POOL_CLEAR_SPOTANIMS.contains(id))
        {
            if (wp != null)
            {
                wyrdBloodPools.remove(wp);
                drakanBloodPools.remove(wp);
            }
            if (isWyrdEncounterActive())
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_HOLD_TICKS);
            }
        }
        else if (BloodMoonRisesIds.WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS.contains(id))
        {
            if (wp != null)
            {
                wyrdBloodPools.add(wp);
                drakanBloodPools.add(wp);
            }
            if (isWyrdEncounterActive())
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
            }
        }
        else if (isWyrdEncounterActive() && BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS.contains(id))
        {
            triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
        }
        else if (isWyrdEncounterActive() && id == BloodMoonRisesIds.SPOTANIM_WYRD_ROAR)
        {
            triggerWyrdScreechImmediate();
        }
        else if (wp != null && BloodMoonRisesIds.MAIDEN_BLOOD_SPOTANIMS.contains(id))
        {
            maidenBloodPools.add(wp);
        }
        else if (wp != null && drakanNpc != null && drakanNpc.getWorldLocation() != null
                && BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(wp, drakanNpc.getWorldLocation(), 2) <= 6)
        {
            int cycle = gfx.getStartCycle() > 0 ? gfx.getStartCycle() : client.getGameCycle();
            if (BloodMoonRisesIds.DRAKAN_COMBO_LEFT_SPOTANIMS.contains(id))
            {
                recordDrakanTelegraph(DrakanComboStep.LEFT, cycle);
            }
            else if (BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_SPOTANIMS.contains(id))
            {
                recordDrakanTelegraph(DrakanComboStep.RIGHT, cycle);
            }
            else if (BloodMoonRisesIds.DRAKAN_COMBO_SPIN_SPOTANIMS.contains(id))
            {
                recordDrakanTelegraph(DrakanComboStep.SPIN_SLAM, cycle);
            }
            else if (BloodMoonRisesIds.DRAKAN_RED_GLOW_SPOTANIMS.contains(id))
            {
                triggerDrakanRedGlow(id == SpotanimID.VFX_DRAKAN_UNDERGLOW_45);
            }
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        if (event == null)
        {
            return;
        }
        Projectile proj = event.getProjectile();
        if (proj == null)
        {
            return;
        }
        int id = proj.getId();
        if (!BloodMoonRisesIds.DRAKAN_BLOOD_BOLT_SPOTANIMS.contains(id))
        {
            return;
        }
        Player local = client != null ? client.getLocalPlayer() : null;
        Actor target = proj.getTargetActor();
        if (target != null && local != null && target != local)
        {
            return;
        }
        if (resolvedDrakanMagicProjectiles.contains(proj))
        {
            return;
        }

        if (proj.getRemainingCycles() <= 0)
        {
            boolean removed = activeDrakanMagicProjectiles.removeIf(t -> t.projectile == proj);
            resolvedDrakanMagicProjectiles.add(proj);
            if (removed && activeDrakanMagicProjectiles.isEmpty())
            {
                drakanMagicPreLaunchTicks = 0;
            }
            if (client != null && client.getGameCycle() > 0)
            {
                lastDrakanMagicResolveCycle = Math.max(lastDrakanMagicResolveCycle, client.getGameCycle());
            }
            syncDrakanMagicThreatTicks();
            if (drakanMagicThreatTicks == 0)
            {
                handleAutoPrayers();
            }
            return;
        }

        boolean alreadyTracked = false;
        for (TrackedDrakanMagicProjectile tracked : activeDrakanMagicProjectiles)
        {
            if (tracked.projectile == proj)
            {
                alreadyTracked = true;
                break;
            }
        }
        if (!alreadyTracked)
        {
            activeDrakanMagicProjectiles.add(new TrackedDrakanMagicProjectile(proj, totalTicks));
            drakanMagicPreLaunchTicks = 0;
            drakanMagicArmedTick = totalTicks;
            updateDrakanPhaseForMagicStrike();
            syncDrakanMagicThreatTicks();
            handleAutoPrayers();
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event)
    {
        if (client == null || event == null || event.getHitsplat() == null)
        {
            return;
        }
        if (event.getActor() != client.getLocalPlayer())
        {
            return;
        }
        if (activeEncounter != BloodMoonRisesEncounter.DRAKAN_FIGHT && drakanNpc == null)
        {
            return;
        }
        if (!event.getHitsplat().isMine())
        {
            return;
        }
        if (activeDrakanMagicProjectiles.isEmpty() && drakanMagicPreLaunchTicks <= 0 && drakanMagicThreatTicks <= 0)
        {
            return;
        }
        resolveDrakanMagicImpact(false);
    }

    private void clearDrakanMagicThreat()
    {
        drakanMagicThreatTicks = 0;
        drakanMagicPreLaunchTicks = 0;
        drakanMagicArmedTick = -10;
        lastDrakanMagicResolveCycle = -1;
        drakanMagicImpactResolvedThisPacketBatch = false;
        activeDrakanMagicProjectiles.clear();
        resolvedDrakanMagicProjectiles.clear();
        consumedDrakanMagicSpawnKeys.clear();
        consumedDrakanMagicImpactCycles.clear();
    }

    private void updateDrakanPhaseForMagicStrike()
    {
        if (drakanPhase == DrakanPhase.PHASE_2_BLOOD_WAVES && drakanBloodWaves.isEmpty())
        {
            drakanPhase = drakanEstimatedHp <= 900
                    ? DrakanPhase.PHASE_3_BLOOD_STRIKES
                    : DrakanPhase.PHASE_2_BLOOD_STRIKES;
        }
    }

    private void armDrakanPreLaunchMagic()
    {
        drakanMagicPreLaunchTicks = Math.max(drakanMagicPreLaunchTicks, 3);
        drakanMagicArmedTick = totalTicks;
        updateDrakanPhaseForMagicStrike();
        syncDrakanMagicThreatTicks();
    }

    private void clearDrakanPreLaunchMagicAndSwitchIfIdle()
    {
        drakanMagicPreLaunchTicks = 0;
        activeDrakanMagicProjectiles.removeIf(t -> t.projectile == null || t.projectile.getRemainingCycles() <= 0);
        if (activeDrakanMagicProjectiles.isEmpty() && client != null && client.getGameCycle() > 0)
        {
            lastDrakanMagicResolveCycle = Math.max(lastDrakanMagicResolveCycle, client.getGameCycle());
        }
        syncDrakanMagicThreatTicks();
        if (drakanMagicThreatTicks == 0)
        {
            handleAutoPrayers();
        }
    }

    private void syncDrakanMagicThreatTicks()
    {
        int maxRemainingCycles = 0;
        for (TrackedDrakanMagicProjectile tracked : activeDrakanMagicProjectiles)
        {
            if (tracked.projectile != null && tracked.projectile.getRemainingCycles() > 0)
            {
                maxRemainingCycles = Math.max(maxRemainingCycles, tracked.projectile.getRemainingCycles());
            }
        }
        int projTicks = maxRemainingCycles > 0 ? Math.max(1, (maxRemainingCycles + 29) / 30) : 0;
        drakanMagicThreatTicks = Math.max(projTicks, drakanMagicPreLaunchTicks);
    }

    private void pruneAndSyncDrakanMagicProjectiles()
    {
        if (client == null)
        {
            syncDrakanMagicThreatTicks();
            return;
        }
        Set<Projectile> liveProjectiles = Collections.newSetFromMap(new IdentityHashMap<>());
        if (client.getProjectiles() != null)
        {
            for (Projectile proj : client.getProjectiles())
            {
                if (proj != null)
                {
                    liveProjectiles.add(proj);
                }
            }
        }

        resolvedDrakanMagicProjectiles.removeIf(p -> p == null || !liveProjectiles.contains(p));

        boolean hadTracked = !activeDrakanMagicProjectiles.isEmpty();
        Iterator<TrackedDrakanMagicProjectile> it = activeDrakanMagicProjectiles.iterator();
        while (it.hasNext())
        {
            TrackedDrakanMagicProjectile tracked = it.next();
            Projectile p = tracked.projectile;
            if (p == null || !liveProjectiles.contains(p) || resolvedDrakanMagicProjectiles.contains(p)
                    || p.getRemainingCycles() <= 0)
            {
                it.remove();
            }
        }
        if (hadTracked && activeDrakanMagicProjectiles.isEmpty())
        {
            drakanMagicPreLaunchTicks = 0;
        }

        Player local = client.getLocalPlayer();
        for (Projectile proj : liveProjectiles)
        {
            if (proj == null || !BloodMoonRisesIds.DRAKAN_BLOOD_BOLT_SPOTANIMS.contains(proj.getId()))
            {
                continue;
            }
            Actor target = proj.getTargetActor();
            if (target != null && local != null && target != local)
            {
                continue;
            }
            if (proj.getRemainingCycles() <= 0 || resolvedDrakanMagicProjectiles.contains(proj))
            {
                continue;
            }
            boolean alreadyTracked = false;
            for (TrackedDrakanMagicProjectile tracked : activeDrakanMagicProjectiles)
            {
                if (tracked.projectile == proj)
                {
                    alreadyTracked = true;
                    break;
                }
            }
            if (!alreadyTracked)
            {
                activeDrakanMagicProjectiles.add(new TrackedDrakanMagicProjectile(proj, totalTicks));
                drakanMagicPreLaunchTicks = 0;
                drakanMagicArmedTick = totalTicks;
            }
        }
        syncDrakanMagicThreatTicks();
    }

    private void resolveDrakanMagicImpact(boolean exactImpactGraphic)
    {
        if (drakanMagicImpactResolvedThisPacketBatch)
        {
            return;
        }
        boolean resolved = false;
        if (!activeDrakanMagicProjectiles.isEmpty())
        {
            TrackedDrakanMagicProjectile earliest = null;
            for (TrackedDrakanMagicProjectile tracked : activeDrakanMagicProjectiles)
            {
                if (tracked.projectile == null)
                {
                    continue;
                }
                if (earliest == null || tracked.projectile.getRemainingCycles() < earliest.projectile.getRemainingCycles())
                {
                    earliest = tracked;
                }
            }
            if (earliest != null)
            {
                int rem = earliest.projectile.getRemainingCycles();
                boolean eligible = exactImpactGraphic
                        ? (rem <= 45 || totalTicks > earliest.spawnTick)
                        : (rem <= 15 || (rem <= 45 && totalTicks > earliest.spawnTick));
                if (eligible)
                {
                    activeDrakanMagicProjectiles.remove(earliest);
                    resolvedDrakanMagicProjectiles.add(earliest.projectile);
                    resolved = true;
                }
            }
        }
        else if (drakanMagicPreLaunchTicks > 0 || drakanMagicThreatTicks > 0)
        {
            if (exactImpactGraphic || totalTicks > drakanMagicArmedTick)
            {
                drakanMagicPreLaunchTicks = 0;
                resolved = true;
            }
        }

        if (resolved)
        {
            drakanMagicImpactResolvedThisPacketBatch = true;
            if (client != null && client.getGameCycle() > 0)
            {
                lastDrakanMagicResolveCycle = Math.max(lastDrakanMagicResolveCycle, client.getGameCycle());
            }
            if (activeDrakanMagicProjectiles.isEmpty())
            {
                drakanMagicPreLaunchTicks = 0;
            }
            syncDrakanMagicThreatTicks();
            if (drakanMagicThreatTicks == 0)
            {
                handleAutoPrayers();
            }
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        GameObject go = event.getGameObject();
        if (go == null)
        {
            return;
        }
        int id = go.getId();
        WorldPoint wp = go.getWorldLocation();
        if (wp == null)
        {
            return;
        }
        if (id == BloodMoonRisesIds.OBJ_BLOOD_ORB)
        {
            refineryBloodOrbs.add(wp);
        }
        else if (id == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
        {
            wyrdBloodPools.add(wp);
            drakanBloodPools.add(wp);
            if (isWyrdEncounterActive())
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
            }
        }
        else if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(id))
        {
            maidenBloodPools.add(wp);
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        GameObject go = event.getGameObject();
        if (go == null || go.getWorldLocation() == null)
        {
            return;
        }
        if (go.getId() == BloodMoonRisesIds.OBJ_BLOOD_ORB)
        {
            refineryBloodOrbs.remove(go.getWorldLocation());
        }
        else if (go.getId() == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
        {
            wyrdBloodPools.remove(go.getWorldLocation());
            drakanBloodPools.remove(go.getWorldLocation());
            if (isWyrdEncounterActive() && wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH)
            {
                wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, WYRD_BLOODY_SCREECH_HOLD_TICKS);
            }
        }
        else if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(go.getId()))
        {
            maidenBloodPools.remove(go.getWorldLocation());
        }
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        GroundObject go = event.getGroundObject();
        if (go == null || go.getWorldLocation() == null)
        {
            return;
        }
        int id = go.getId();
        WorldPoint wp = go.getWorldLocation();
        if (id == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
        {
            wyrdBloodPools.add(wp);
            drakanBloodPools.add(wp);
            if (isWyrdEncounterActive())
            {
                triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
            }
        }
        else if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(id))
        {
            maidenBloodPools.add(wp);
        }
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        GroundObject go = event.getGroundObject();
        if (go == null || go.getWorldLocation() == null)
        {
            return;
        }
        int id = go.getId();
        WorldPoint wp = go.getWorldLocation();
        if (id == BloodMoonRisesIds.OBJ_BLOOD_RAIN)
        {
            wyrdBloodPools.remove(wp);
            drakanBloodPools.remove(wp);
            if (isWyrdEncounterActive() && wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH)
            {
                wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, WYRD_BLOODY_SCREECH_HOLD_TICKS);
            }
        }
        else if (BloodMoonRisesIds.MAIDEN_BLOOD_OBJECT_IDS.contains(id))
        {
            maidenBloodPools.remove(wp);
        }
    }

    @Subscribe
    public void onSoundEffectPlayed(SoundEffectPlayed event)
    {
        if (event != null)
        {
            handleWyrdSoundEffect(event.getSoundId());
        }
    }

    @Subscribe
    public void onAreaSoundEffectPlayed(AreaSoundEffectPlayed event)
    {
        if (event != null)
        {
            handleWyrdSoundEffect(event.getSoundId());
        }
    }

    private void handleWyrdSoundEffect(int soundId)
    {
        if (!isWyrdEncounterActive())
        {
            return;
        }
        if (BloodMoonRisesIds.WYRD_BLOODY_SCREECH_SOUND_IDS.contains(soundId))
        {
            triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_INITIAL_TICKS);
        }
        else if (BloodMoonRisesIds.WYRD_SCREECH_SOUND_IDS.contains(soundId))
        {
            triggerWyrdScreechImmediate();
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
        {
            return;
        }
        String msg = event.getMessage();
        if (msg == null)
        {
            return;
        }
        if (msg.contains("You hit the wall behind you painfully"))
        {
            wyrdWallHitTicks = 6;
        }
        else if (msg.contains("hear") && msg.contains("maxilla beast"))
        {
            triggerMechanicSound();
        }
        else if (isWyrdEncounterActive())
        {
            String lower = msg.toLowerCase(Locale.ROOT);
            if (lower.contains("screech") && lower.contains("disrupt"))
            {
                triggerWyrdScreechImmediate();
            }
        }
    }

    // =========================================================================
    // Wyrd Screech & Blood Pool Phase Helpers
    // =========================================================================

    private boolean isWyrdEncounterActive()
    {
        return activeEncounter == BloodMoonRisesEncounter.WYRD_FIGHT || wyrdNpc != null;
    }

    private boolean hasActiveWyrdBloodOrShieldHazard()
    {
        if (wyrdBloodOrShieldHazardSeenThisTick || !wyrdBloodPools.isEmpty())
        {
            return true;
        }
        if (wyrdNpc == null)
        {
            return false;
        }
        return hasActorAnySpotAnim(wyrdNpc, BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS)
                || hasActorAnySpotAnim(wyrdNpc, BloodMoonRisesIds.WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS);
    }

    public boolean isWyrdBloodPoolPhaseActive()
    {
        return activeEncounter == BloodMoonRisesEncounter.WYRD_FIGHT
                && (wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH
                || wyrdBloodyScreechTicks > 0
                || !wyrdBloodPools.isEmpty()
                || wyrdBloodOrShieldHazardSeenThisTick);
    }

    private void triggerWyrdBloodPoolPhase(int holdTicks)
    {
        boolean entering = wyrdCycleStep != WyrdCycleStep.BLOODY_SCREECH;
        wyrdCycleStep = WyrdCycleStep.BLOODY_SCREECH;
        wyrdBloodyScreechTicks = Math.max(wyrdBloodyScreechTicks, holdTicks);
        if (entering)
        {
            triggerMechanicSound();
        }
        enforceImmediateWyrdPrayerOff(true);
    }

    private void triggerWyrdScreechImmediate()
    {
        if (wyrdCycleStep == WyrdCycleStep.BLOODY_SCREECH
                || !wyrdBloodPools.isEmpty()
                || hasActiveWyrdBloodOrShieldHazard())
        {
            triggerWyrdBloodPoolPhase(WYRD_BLOODY_SCREECH_HOLD_TICKS);
            return;
        }
        wyrdScreechTicks = Math.max(wyrdScreechTicks, 6);
        if (wyrdCycleStep == WyrdCycleStep.PUNCH_SET_1)
        {
            wyrdCycleStep = WyrdCycleStep.SCREECH_1;
        }
        else if (wyrdCycleStep == WyrdCycleStep.PUNCH_SET_2)
        {
            wyrdCycleStep = WyrdCycleStep.SCREECH_2;
            wyrdSlamIndex = 0;
        }
        triggerMechanicSound();
        enforceImmediateWyrdPrayerOff(false);
    }

    private void enforceImmediateWyrdPrayerOff(boolean disableAllPrayers)
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        if (disableAllPrayers)
        {
            if (config.autoSwitchPrayers())
            {
                disableAllActivePrayersDebounced();
            }
            else if (config.autoOffensivePrayer())
            {
                disableNonOverheadActivePrayersDebounced();
            }
        }
        else if (config.autoSwitchPrayers())
        {
            disableActiveOverheadPrayersDebounced();
        }
    }

    private void advanceWyrdPostScreechIfNeeded()
    {
        if (wyrdCycleStep == WyrdCycleStep.SCREECH_1 && wyrdScreechTicks <= 0)
        {
            wyrdCycleStep = WyrdCycleStep.PUNCH_SET_2;
            wyrdRecordedSet2Arms.clear();
            wyrdPunchCountInSet = 0;
        }
    }

    // =========================================================================
    // Auto-Prayers, Transition Cleanup & Sound Alerts
    // =========================================================================

    private void handleEncounterTransitions()
    {
        advanceWyrdPostScreechIfNeeded();

        boolean currentlyInCombat = isActiveCombatEncounter(activeEncounter);
        boolean previouslyInCombat = isActiveCombatEncounter(previousCombatEncounter);

        if (previouslyInCombat && !currentlyInCombat)
        {
            if (config.autoDisablePrayersOnKill())
            {
                disableAllActivePrayers();
            }
            else if (hasAnyPrayerActive())
            {
                postKillPrayerReminder = true;
            }
        }
        else if (currentlyInCombat)
        {
            postKillPrayerReminder = false;
        }

        previousCombatEncounter = activeEncounter;
    }

    public static boolean isActiveCombatEncounter(BloodMoonRisesEncounter encounter)
    {
        return encounter != null
                && encounter != BloodMoonRisesEncounter.NONE
                && encounter != BloodMoonRisesEncounter.SANGVESTI_PURSUIT;
    }

    public OverheadDirective getRequiredOverheadDirective()
    {
        boolean screechActive = wyrdScreechTicks > 0
                || wyrdBloodyScreechTicks > 0
                || venatorScreechTicks > 0
                || isWyrdBloodPoolPhaseActive();
        boolean drakanInterludeNoMelee = activeEncounter == BloodMoonRisesEncounter.DRAKAN_FIGHT
                && (drakanPhase == DrakanPhase.PHASE_2_BLOOD_WAVES || drakanPhase == DrakanPhase.PHASE_3_SPEAR_DASH);

        return BloodMoonRisesCombatSolver.resolveOverheadDirective(
                activeEncounter,
                screechActive,
                drakanMagicThreatTicks > 0,
                drakanInterludeNoMelee,
                wyrdRangedStrategy,
                tobWave,
                vasiliasStyle,
                !theatreMagicNylocas.isEmpty(),
                !theatreRangedNylocas.isEmpty(),
                venatorInMeleeRange
        );
    }

    private void handleAutoPrayers()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (activeEncounter == BloodMoonRisesEncounter.NONE || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        if (isWyrdBloodPoolPhaseActive())
        {
            enforceImmediateWyrdPrayerOff(true);
            return;
        }

        OverheadDirective directive = getRequiredOverheadDirective();

        if (config.autoSwitchPrayers())
        {
            if (directive == OverheadDirective.FORCE_OFF_SCREECH)
            {
                disableActiveOverheadPrayersDebounced();
            }
            else
            {
                Prayer targetPrayer = BloodMoonRisesCombatSolver.directiveToPrayer(directive);
                Rs2PrayerEnum targetEnum = BloodMoonRisesCombatSolver.toRs2PrayerEnum(targetPrayer);
                if (targetEnum != null
                        && client.getRealSkillLevel(Skill.PRAYER) >= targetEnum.getLevel()
                        && !isPrayerActive(targetEnum))
                {
                    togglePrayerDebounced(targetEnum);
                }
            }
        }

        if (config.autoOffensivePrayer() && isEligibleForOffensivePrayer())
        {
            CombatStyle style = BloodMoonRisesCombatSolver.resolveOffensiveStyle(
                    config.offensivePrayerStyle(),
                    activeEncounter,
                    tobWave,
                    vasiliasStyle,
                    equippedWeaponName
            );
            Rs2PrayerEnum offensivePrayer = offensivePrayerSelector.apply(style);
            if (offensivePrayer != null
                    && client.getRealSkillLevel(Skill.PRAYER) >= offensivePrayer.getLevel()
                    && !isPrayerActive(offensivePrayer))
            {
                togglePrayerDebounced(offensivePrayer);
            }
        }
    }

    private boolean isEligibleForOffensivePrayer()
    {
        if (!isActiveCombatEncounter(activeEncounter))
        {
            return false;
        }
        if (activeEncounter == BloodMoonRisesEncounter.WYRD_FIGHT && isWyrdBloodPoolPhaseActive())
        {
            return false;
        }
        if (activeEncounter == BloodMoonRisesEncounter.SOTFA_FOREST)
        {
            return sotfaSubMode == SotfaSubMode.FERAL_VYRES || sotfaSubMode == SotfaSubMode.FOREST_NYLOCAS;
        }
        if (activeEncounter == BloodMoonRisesEncounter.DRAKAN_FIGHT)
        {
            return drakanNpc != null
                    && drakanPhase != DrakanPhase.PHASE_2_BLOOD_WAVES
                    && drakanPhase != DrakanPhase.PHASE_3_SPEAR_DASH;
        }
        return true;
    }

    private int getCurrentTick()
    {
        if (client != null && client.getTickCount() > 0)
        {
            return client.getTickCount();
        }
        return totalTicks;
    }

    private boolean togglePrayerDebounced(Rs2PrayerEnum prayer)
    {
        if (prayer == null)
        {
            return false;
        }
        int tick = getCurrentTick();
        Integer lastTick = lastPrayerToggleTick.get(prayer);
        if (lastTick != null && !BloodMoonRisesCombatSolver.canTogglePrayerThisTick(tick, lastTick))
        {
            return false;
        }
        long nowMs = clockMillis.getAsLong();
        Long lastMs = lastPrayerToggleMillis.get(prayer);
        if (lastMs != null && nowMs - lastMs < SAME_PRAYER_TOGGLE_MIN_MS)
        {
            return false;
        }
        prayerToggleAction.accept(prayer);
        lastPrayerToggleTick.put(prayer, tick);
        lastPrayerToggleMillis.put(prayer, nowMs);
        return true;
    }

    private boolean isPrayerActive(Rs2PrayerEnum prayer)
    {
        if (client == null || prayer == null)
        {
            return false;
        }
        Prayer rlPrayer = VARBIT_TO_PRAYER.get(prayer.getVarbit());
        return (rlPrayer != null && client.isPrayerActive(rlPrayer))
                || client.getVarbitValue(prayer.getVarbit()) == 1;
    }

    private boolean disableActiveOverheadPrayersDebounced()
    {
        boolean toggled = false;
        for (Rs2PrayerEnum p : OVERHEAD_PRAYER_ENUMS)
        {
            if (isPrayerActive(p) && togglePrayerDebounced(p))
            {
                toggled = true;
            }
        }
        return toggled;
    }

    private void disableNonOverheadActivePrayersDebounced()
    {
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (isOverheadPrayerEnum(prayer))
            {
                continue;
            }
            if (isPrayerActive(prayer))
            {
                togglePrayerDebounced(prayer);
            }
        }
    }

    private void disableAllActivePrayersDebounced()
    {
        disableActiveOverheadPrayersDebounced();
        disableNonOverheadActivePrayersDebounced();
    }

    private static boolean isOverheadPrayerEnum(Rs2PrayerEnum prayer)
    {
        for (Rs2PrayerEnum overhead : OVERHEAD_PRAYER_ENUMS)
        {
            if (overhead == prayer)
            {
                return true;
            }
        }
        return false;
    }

    private void disableAllActivePrayers()
    {
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (isPrayerActive(prayer))
            {
                prayerToggleAction.accept(prayer);
            }
        }
        postKillPrayerReminder = false;
    }

    public boolean hasAnyOverheadPrayerActive()
    {
        if (client == null)
        {
            return false;
        }
        for (Rs2PrayerEnum overhead : OVERHEAD_PRAYER_ENUMS)
        {
            if (isPrayerActive(overhead))
            {
                return true;
            }
        }
        return false;
    }

    private boolean hasAnyPrayerActive()
    {
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (isPrayerActive(prayer))
            {
                return true;
            }
        }
        return false;
    }

    private static Rs2PrayerEnum getBestOffensivePrayer(CombatStyle style)
    {
        if (style == null)
        {
            return null;
        }
        switch (style)
        {
            case MAGIC:
                return Rs2Prayer.getBestMagePrayer();
            case RANGED:
                return Rs2Prayer.getBestRangePrayer();
            case MELEE:
                return Rs2Prayer.getBestMeleePrayer();
            default:
                return null;
        }
    }

    private void handleAudioAlerts()
    {
        if (!config.soundAlerts() || activeEncounter == BloodMoonRisesEncounter.NONE)
        {
            return;
        }
        int prayer = client.getBoostedSkillLevel(Skill.PRAYER);
        if (isActiveCombatEncounter(activeEncounter)
                && prayer <= config.lowPrayerThreshold()
                && totalTicks - lastLowPrayerAlertTick >= LOW_PRAYER_ALERT_COOLDOWN_TICKS)
        {
            Rs2SoundAlert.triggerAlert("", config.soundVolume());
            lastLowPrayerAlertTick = totalTicks;
        }

        if (hasNonDrakanDodgeUrgentAlert())
        {
            triggerMechanicSound();
        }
    }

    private void triggerMechanicSound()
    {
        if (config != null && config.soundAlerts() && totalTicks - lastMechanicAlertTick >= MECHANIC_ALERT_COOLDOWN_TICKS)
        {
            Rs2SoundAlert.triggerAlert("", config.soundVolume());
            lastMechanicAlertTick = totalTicks;
        }
    }

    public boolean isUrgentFlashActive()
    {
        return isDrakanDodgeWindowActive() || hasNonDrakanDodgeUrgentAlert();
    }

    private boolean hasNonDrakanDodgeUrgentAlert()
    {
        if (activeEncounter == BloodMoonRisesEncounter.NONE || client == null)
        {
            return false;
        }
        OverheadDirective dir = getRequiredOverheadDirective();
        if (dir == OverheadDirective.FORCE_OFF_SCREECH && hasAnyOverheadPrayerActive())
        {
            return true;
        }
        if (isWyrdBloodPoolPhaseActive())
        {
            return true;
        }
        if (drakanMagicThreatTicks > 0 && !client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            return true;
        }
        if (activeEncounter == BloodMoonRisesEncounter.DRAKAN_FIGHT
                && drakanPhase == DrakanPhase.PHASE_3_FINAL_COMBAT
                && drakanNpc != null
                && !client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            return true;
        }
        if (maxillaThreatLevel == MaxillaThreatLevel.RUN_HEARD
                || maxillaThreatLevel == MaxillaThreatLevel.IMMEDIATE_KNOCKDOWN)
        {
            return true;
        }
        Player local = client.getLocalPlayer();
        WorldPoint playerTile = local != null ? local.getWorldLocation() : null;
        if (playerTile != null)
        {
            if (maidenBloodPools.contains(playerTile))
            {
                return true;
            }
            for (WorldPoint orb : refineryBloodOrbs)
            {
                if (BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(playerTile, orb, 1) <= 1)
                {
                    return true;
                }
            }
        }
        return !acidicBloodvelds.isEmpty();
    }

    // =========================================================================
    // Client-Thread Inventory & Equipment Cache
    // =========================================================================

    private void refreshEquipmentAndInventoryCache()
    {
        if (client == null)
        {
            return;
        }
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        if (worn != null && worn.getItems() != null && weaponSlot < worn.getItems().length)
        {
            Item weapon = worn.getItems()[weaponSlot];
            if (weapon != null && weapon.getId() > 0)
            {
                equippedWeaponId = weapon.getId();
                ItemComposition comp = client.getItemDefinition(weapon.getId());
                equippedWeaponName = comp != null && comp.getName() != null ? comp.getName() : "";
            }
            else
            {
                equippedWeaponId = -1;
                equippedWeaponName = "";
            }
        }

        hasDarkwoodTick = false;
        hasCongealedBlood = false;
        hasBallistaInInv = false;
        hasEntryHallPotion = false;
        blisterwoodStakeCount = 0;
        inventoryWeaponStyles.clear();

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null || inv.getItems() == null)
        {
            return;
        }
        for (Item item : inv.getItems())
        {
            if (item == null || item.getId() <= 0)
            {
                continue;
            }
            int id = item.getId();
            if (id == BloodMoonRisesIds.ITEM_DARKWOOD_TICK)
            {
                hasDarkwoodTick = true;
            }
            else if (id == BloodMoonRisesIds.ITEM_CONGEALED_BLOOD)
            {
                hasCongealedBlood = true;
            }
            else if (id == BloodMoonRisesIds.ITEM_BALLISTA)
            {
                hasBallistaInInv = true;
            }
            else if (id == BloodMoonRisesIds.ITEM_ENTRY_HALL_POTION)
            {
                hasEntryHallPotion = true;
            }
            else if (id == BloodMoonRisesIds.ITEM_BLISTERWOOD_STAKE)
            {
                blisterwoodStakeCount += item.getQuantity();
            }

            if (!inventoryWeaponStyles.containsKey(id))
            {
                ItemComposition comp = client.getItemDefinition(id);
                if (comp != null && comp.getName() != null)
                {
                    CombatStyle style = BloodMoonRisesCombatSolver.classifyWeaponStyle(comp.getName());
                    if (style != null)
                    {
                        inventoryWeaponStyles.put(id, style);
                    }
                }
            }
        }
    }

    public CombatStyle getCachedWeaponStyle(int itemId)
    {
        return inventoryWeaponStyles.get(itemId);
    }

    // =========================================================================
    // Helpers & Accessors for Overlays
    // =========================================================================

    public List<DrakanComboStep> getDrakanComboQueueSnapshot()
    {
        return new ArrayList<>(drakanComboQueue);
    }

    public String getDrakanCurrentWaveCallout()
    {
        return BloodMoonRisesCombatSolver.getDrakanPhase2WaveCallout(drakanWaveIndex);
    }

    public boolean isPostKillPrayerReminder()
    {
        return postKillPrayerReminder;
    }

    private static DrakanFightRound roundForNpcId(int npcId)
    {
        if (npcId == BloodMoonRisesIds.NPC_DRAKAN_1)
        {
            return DrakanFightRound.ROUND_1_RUINED_VILLAGE;
        }
        if (npcId == BloodMoonRisesIds.NPC_DRAKAN_2)
        {
            return DrakanFightRound.ROUND_2_PALACE;
        }
        if (npcId == BloodMoonRisesIds.NPC_DRAKAN_3)
        {
            return DrakanFightRound.ROUND_3_COURTYARD;
        }
        return DrakanFightRound.ROUND_4_FINAL_ROOFTOP;
    }

    private static double computeHpPercent(NPC npc)
    {
        if (npc == null)
        {
            return -1.0;
        }
        int ratio = npc.getHealthRatio();
        int scale = npc.getHealthScale();
        if (ratio < 0 || scale <= 0)
        {
            return -1.0;
        }
        return (ratio * 100.0) / scale;
    }

    private static boolean hasNpcInView(WorldView wv, int npcId)
    {
        for (NPC npc : wv.npcs())
        {
            if (npc != null && npc.getId() == npcId && !npc.isDead())
            {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAnyId(List<NPC> npcs, Set<Integer> ids)
    {
        for (NPC npc : npcs)
        {
            if (npc != null && ids.contains(npc.getId()))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasActorSpotAnim(Actor actor, int spotAnimId)
    {
        if (actor == null)
        {
            return false;
        }
        if (actor.hasSpotAnim(spotAnimId))
        {
            return true;
        }
        IterableHashTable<ActorSpotAnim> spotAnims = actor.getSpotAnims();
        if (spotAnims != null)
        {
            for (ActorSpotAnim sa : spotAnims)
            {
                if (sa != null && sa.getId() == spotAnimId)
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasActorAnySpotAnim(Actor actor, Set<Integer> spotAnimIds)
    {
        if (actor == null || spotAnimIds == null || spotAnimIds.isEmpty())
        {
            return false;
        }
        for (int id : spotAnimIds)
        {
            if (actor.hasSpotAnim(id))
            {
                return true;
            }
        }
        IterableHashTable<ActorSpotAnim> spotAnims = actor.getSpotAnims();
        if (spotAnims != null)
        {
            for (ActorSpotAnim sa : spotAnims)
            {
                if (sa != null && spotAnimIds.contains(sa.getId()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isTileWalkable(WorldPoint wp)
    {
        if (client == null || client.getTopLevelWorldView() == null || wp == null)
        {
            return false;
        }
        WorldView wv = client.getTopLevelWorldView();
        LocalPoint lp = LocalPoint.fromWorld(wv, wp);
        if (lp == null)
        {
            return false;
        }
        int sceneX = lp.getSceneX();
        int sceneY = lp.getSceneY();
        if (sceneX < 0 || sceneY < 0 || sceneX >= Constants.SCENE_SIZE || sceneY >= Constants.SCENE_SIZE)
        {
            return false;
        }
        if (wv.getCollisionMaps() == null)
        {
            return true;
        }
        int plane = wv.getPlane();
        int[][] flags = wv.getCollisionMaps()[plane].getFlags();
        return (flags[sceneX][sceneY] & BLOCKED_TILE_MASK) == 0;
    }
}
