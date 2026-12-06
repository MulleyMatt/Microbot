package net.runelite.client.plugins.microbot.dukesucellus;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Constants;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WallObject;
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
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.dukesucellus.overlays.DukeSucellusFlashOverlay;
import net.runelite.client.plugins.microbot.dukesucellus.overlays.DukeSucellusHudOverlay;
import net.runelite.client.plugins.microbot.dukesucellus.overlays.DukeSucellusPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.dukesucellus.overlays.DukeSucellusSceneOverlay;
import net.runelite.client.plugins.microbot.dukesucellus.overlays.DukeSucellusWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Duke Sucellus Helper",
        description = "Interactive Desert Treasure II, Post-Quest & Awakened Duke Sucellus helper: guided poison prep, Extremity & Ice Fall avoidance, 3x3 gas vent & Freezing Gaze alerts, pillar flinch safe tiles, Awakened Bile & Orb of Darkness tracking, opt-in auto-prayer, auto-thralls & Shift-Walk swap, and 1-click Bank & GE filters",
        tags = {"user", "helper", "duke", "duke sucellus", "sucellus", "dt2", "desert treasure", "boss", "pvm", "quest", "overlay", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class DukeSucellusPlugin extends Plugin
{
    public static final Set<Integer> SLEEPING_DUKE_IDS = ImmutableSet.of(
            NpcID.DUKE_SUCELLUS_INACTIVE,
            NpcID.DUKE_SUCELLUS_ASLEEP,
            NpcID.DUKE_SUCELLUS_INACTIVE_QUEST,
            NpcID.DUKE_SUCELLUS_ASLEEP_QUEST
    );

    public static final Set<Integer> AWAKE_DUKE_IDS = ImmutableSet.of(
            NpcID.DUKE_SUCELLUS_AWAKE,
            NpcID.DUKE_SUCELLUS_AWAKE_QUEST
    );

    public static final Set<Integer> DEAD_DUKE_IDS = ImmutableSet.of(
            NpcID.DUKE_SUCELLUS_DEAD,
            NpcID.DUKE_SUCELLUS_DEAD_QUEST
    );

    public static final Set<Integer> ALL_DUKE_IDS = ImmutableSet.of(
            NpcID.DUKE_SUCELLUS_INACTIVE,
            NpcID.DUKE_SUCELLUS_ASLEEP,
            NpcID.DUKE_SUCELLUS_AWAKE,
            NpcID.DUKE_SUCELLUS_DEAD,
            NpcID.DUKE_SUCELLUS_INACTIVE_QUEST,
            NpcID.DUKE_SUCELLUS_ASLEEP_QUEST,
            NpcID.DUKE_SUCELLUS_AWAKE_QUEST,
            NpcID.DUKE_SUCELLUS_DEAD_QUEST,
            NpcID.DUKE_SUCELLUS_BASE
    );

    public static final Set<Integer> EXTREMITY_AWAKE_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.DT2_DUKE_PRISONDOOR_EYE01_AWAKE,
            ObjectID1.DT2_DUKE_PRISONDOOR_EYE02_AWAKE,
            ObjectID1.DT2_DUKE_PRISONDOOR_EYE03_AWAKE
    );

    public static final Set<Integer> EXTREMITY_CONE_NPC_IDS = ImmutableSet.of(
            NpcID.DUKE_EXTREMITY_CONE_1,
            NpcID.DUKE_EXTREMITY_CONE_2,
            NpcID.DUKE_EXTREMITY_CONE_3
    );

    public static final Set<Integer> VENT_ACTIVE_ANIMATION_IDS = ImmutableSet.of(
            AnimationID.SPOTANIM_DUKE_VENT_01_SPAWN_01,
            AnimationID.SPOTANIM_DUKE_VENT_01_SPAWN_02,
            AnimationID.SPOTANIM_DUKE_VENT_01_SPAWN_03,
            AnimationID.SPOTANIM_DUKE_VENT_01_SPAWN_04,
            AnimationID.SPOTANIM_DUKE_VENT_01_IDLE_01,
            AnimationID.SPOTANIM_DUKE_VENT_01_IDLE_02,
            AnimationID.SPOTANIM_DUKE_VENT_01_IDLE_03,
            AnimationID.SPOTANIM_DUKE_VENT_01_IDLE_04
    );

    public static final Set<Integer> VENT_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.SPOTANIM_DUKE_VENT_01_SPAWN_01,
            SpotanimID.SPOTANIM_DUKE_VENT_01_IDLE_01
    );

    public static final Set<Integer> SLAM_TILE_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.SPOTANIM_NPC_DUKE_SUCELLUS01_ATTACK_MELEE_CHIP_01,
            SpotanimID.SPOTANIM_NPC_DUKE_SUCELLUS01_ATTACK_MELEE_MAIN_01,
            SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MELEE_SPOTANIM_TILE_01,
            SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MELEE_SPOTANIM_TILE_02,
            SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MELEE_SPOTANIM_TILE_03,
            SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MELEE_SPOTANIM_TILE_04
    );

    public static final Set<Integer> ICE_FALL_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_30,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_30_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60_SMALL,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90_SMALL,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_120,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_120_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_150,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_180,
            SpotanimID.ICE_BARRAGE_IMPACT,
            SpotanimID.ICE_BARRAGE_IMPACT_LONG,
            SpotanimID.ICE_BARRAGE_IMPACT_SHORT
    );

    public static final Set<Integer> ACID_POOL_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.VORKATH_ACID,
            ObjectID1.DT2_KASONDE_POOL_ACID_1,
            ObjectID1.DT2_KASONDE_POOL_ACID_2
    );

    public static final Set<Integer> ANY_PICKAXE_ITEM_IDS = ImmutableSet.of(
            ItemID.BRONZE_PICKAXE,
            ItemID.IRON_PICKAXE,
            ItemID.STEEL_PICKAXE,
            ItemID.BLACK_PICKAXE,
            ItemID.MITHRIL_PICKAXE,
            ItemID.ADAMANT_PICKAXE,
            ItemID.RUNE_PICKAXE,
            ItemID.DRAGON_PICKAXE,
            ItemID.DRAGON_PICKAXE_PRETTY,
            ItemID.INFERNAL_PICKAXE,
            ItemID.INFERNAL_PICKAXE_EMPTY,
            ItemID.CRYSTAL_PICKAXE,
            ItemID.CRYSTAL_PICKAXE_INACTIVE,
            ItemID.CRYSTAL_PICKAXE_GLOW,
            ItemID._3A_PICKAXE,
            ItemID.TRAIL_GILDED_PICKAXE
    );

    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    public static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    public static final int MECHANIC_ALERT_COOLDOWN_TICKS = 3;
    private static final int BILE_POOL_DURATION_TICKS = 16;
    private static final int BLOCKED_TILE_MASK =
            CollisionDataFlag.BLOCK_MOVEMENT_FULL
                    | CollisionDataFlag.BLOCK_MOVEMENT_OBJECT
                    | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR;

    /**
     * Runtime tracked Awakened Orb of Darkness NPC.
     */
    @Getter
    public static class TrackedOrb
    {
        private final NPC npc;
        private WorldPoint currentTemplate;
        private WorldPoint previousTemplate;

        public TrackedOrb(NPC npc, WorldPoint initialTemplate)
        {
            this.npc = npc;
            this.currentTemplate = initialTemplate;
            this.previousTemplate = initialTemplate;
        }

        public void updatePosition(WorldPoint nextTemplate)
        {
            if (nextTemplate == null)
            {
                return;
            }
            if (!nextTemplate.equals(currentTemplate))
            {
                previousTemplate = currentTemplate;
                currentTemplate = nextTemplate;
            }
        }
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private DukeSucellusConfig config;

    @Inject
    private DukeSucellusSupplyCalculator supplyCalculator;

    @Inject
    private DukeSucellusBankInterface bankInterface;

    @Inject
    private DukeSucellusGrandExchangeInterface geInterface;

    @Inject
    private DukeSucellusHudOverlay hudOverlay;

    @Inject
    private DukeSucellusSceneOverlay sceneOverlay;

    @Inject
    private DukeSucellusPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private DukeSucellusWidgetOverlay widgetOverlay;

    @Inject
    private DukeSucellusFlashOverlay flashOverlay;

    @Getter
    private NPC dukeNpc;

    @Getter
    private boolean inDukeArena;

    @Getter
    private boolean inActiveFight;

    @Getter
    private DukeSucellusVariant variant = DukeSucellusVariant.NORMAL;

    @Getter
    private DukeSucellusPhase phase = DukeSucellusPhase.IDLE;

    @Getter
    private DukeSucellusPhase.PrepStep prepStep = DukeSucellusPhase.PrepStep.GRAB_TOOLS;

    @Getter
    private int estimatedHp = -1;

    @Getter
    private boolean enraged;

    @Getter
    private int attackTicks = -1;

    @Getter
    private int attacksUntilGaze = 5;

    @Getter
    private int attacksUntilGasFlare = -1;

    @Getter
    private int gazeTicksRemaining;

    @Getter
    private int meleeSlamTicksRemaining;

    @Getter
    private int bossCastingMagicTicks;

    @Getter
    private int bileTicksRemaining;

    @Getter
    private int totalTicks;

    // Prep tracking state
    @Getter
    private int poisonsFedCount;

    @Getter
    private int poisonsInInventory;

    @Getter
    private int arderMushroomsInInventory;

    @Getter
    private int arderPowderInInventory;

    @Getter
    private int muscaMushroomsInInventory;

    @Getter
    private int muscaPowderInInventory;

    @Getter
    private int salaxSaltInInventory;

    @Getter
    private boolean hasPestleInInventory;

    @Getter
    private boolean hasPickaxeInPossession;

    @Getter
    private int readyVatCount;

    @Getter
    private int fermentingVatCount;

    // Tracked entities & tile sets (template coordinates)
    private final List<Projectile> activeMagicProjectiles = new ArrayList<>();
    private final Map<Projectile, WorldPoint> incomingSpitTargets = new LinkedHashMap<>();
    private final Set<NPC> ventNpcs = new LinkedHashSet<>();
    private final Set<NPC> extremityConeNpcs = new LinkedHashSet<>();
    private final Set<NPC> fermentingVatNpcs = new LinkedHashSet<>();

    @Getter
    private final Map<NPC, TrackedOrb> darknessOrbs = new LinkedHashMap<>();

    @Getter
    private final Set<GameObject> pestleShelfObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> pickaxeShelfObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> arderMushroomObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> muscaMushroomObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> saltDepositObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> emptyVatObjects = new LinkedHashSet<>();

    @Getter
    private final Set<GameObject> readyVatObjects = new LinkedHashSet<>();

    private final Set<WorldPoint> awakeExtremityObjectTiles = new LinkedHashSet<>();
    private final Set<WorldPoint> sceneAcidPoolTiles = new LinkedHashSet<>();
    private final Map<WorldPoint, Integer> bileTrailExpiryTick = new HashMap<>();

    @Getter
    private final Set<WorldPoint> activeVentTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> incomingVentTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> extremityHazardTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> iceFallTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> slamDangerTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> awakenedAcidTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> orbDangerTiles = new LinkedHashSet<>();

    @Getter
    private final List<WorldPoint> recommendedSafeTiles = new ArrayList<>();

    @Getter
    private boolean playerInMeleeRange;

    @Getter
    private boolean playerShieldedFromGaze;

    @Getter
    private boolean playerInHazardDanger;

    @Getter
    private boolean postKillPrayerReminder;

    @Getter
    private WorldPoint oddKeyLocation;

    private boolean firstGazeOccurred;
    private boolean gasFlareStarted;
    private int lastSpitVolleyTick = -1;
    private int spitVolleyCount;

    private WorldPoint lastPlayerTemplateTile;
    private Instant fightStartInstant;
    private Duration lastKillDuration;

    private int lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;
    private int lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
    private int lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;

    private Prayer expectedActiveOverhead;
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    Supplier<Rs2PrayerEnum> offensivePrayerSelector = Rs2Prayer::getBestMeleePrayer;

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    @Provides
    DukeSucellusConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(DukeSucellusConfig.class);
    }

    @Override
    protected void startUp()
    {
        reset();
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
            if (client.getGameState() == GameState.LOGGED_IN)
            {
                refreshArenaObjects();
            }
        });
    }

    @Override
    protected void shutDown()
    {
        reset();
        overlayManager.remove(hudOverlay);
        overlayManager.remove(sceneOverlay);
        overlayManager.remove(prayerHelperOverlay);
        overlayManager.remove(widgetOverlay);
        overlayManager.remove(flashOverlay);
        clientThread.invokeLater(() -> {
            bankInterface.destroy();
            geInterface.destroy();
        });
    }

    public void reset()
    {
        dukeNpc = null;
        inDukeArena = false;
        inActiveFight = false;
        variant = DukeSucellusVariant.NORMAL;
        phase = DukeSucellusPhase.IDLE;
        prepStep = DukeSucellusPhase.PrepStep.GRAB_TOOLS;
        estimatedHp = -1;
        enraged = false;
        attackTicks = -1;
        attacksUntilGaze = 5;
        attacksUntilGasFlare = -1;
        gazeTicksRemaining = 0;
        meleeSlamTicksRemaining = 0;
        bossCastingMagicTicks = 0;
        bileTicksRemaining = 0;
        totalTicks = 0;
        poisonsFedCount = 0;
        poisonsInInventory = 0;
        arderMushroomsInInventory = 0;
        arderPowderInInventory = 0;
        muscaMushroomsInInventory = 0;
        muscaPowderInInventory = 0;
        salaxSaltInInventory = 0;
        hasPestleInInventory = false;
        hasPickaxeInPossession = false;
        readyVatCount = 0;
        fermentingVatCount = 0;
        activeMagicProjectiles.clear();
        incomingSpitTargets.clear();
        ventNpcs.clear();
        extremityConeNpcs.clear();
        fermentingVatNpcs.clear();
        darknessOrbs.clear();
        clearSceneObjectCaches();
        bileTrailExpiryTick.clear();
        activeVentTiles.clear();
        incomingVentTiles.clear();
        extremityHazardTiles.clear();
        iceFallTiles.clear();
        slamDangerTiles.clear();
        awakenedAcidTiles.clear();
        orbDangerTiles.clear();
        recommendedSafeTiles.clear();
        playerInMeleeRange = false;
        playerShieldedFromGaze = false;
        playerInHazardDanger = false;
        postKillPrayerReminder = false;
        oddKeyLocation = null;
        firstGazeOccurred = false;
        gasFlareStarted = false;
        lastSpitVolleyTick = -1;
        spitVolleyCount = 0;
        lastPlayerTemplateTile = null;
        fightStartInstant = null;
        lastKillDuration = null;
        lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;
        lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
        lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;
        expectedActiveOverhead = null;
        prayerDebouncer.reset();
    }

    private void resetFightOnly()
    {
        inActiveFight = false;
        estimatedHp = -1;
        enraged = false;
        attackTicks = -1;
        attacksUntilGaze = 5;
        attacksUntilGasFlare = -1;
        gazeTicksRemaining = 0;
        meleeSlamTicksRemaining = 0;
        bossCastingMagicTicks = 0;
        bileTicksRemaining = 0;
        activeMagicProjectiles.clear();
        incomingSpitTargets.clear();
        darknessOrbs.clear();
        bileTrailExpiryTick.clear();
        slamDangerTiles.clear();
        awakenedAcidTiles.clear();
        orbDangerTiles.clear();
        recommendedSafeTiles.clear();
        firstGazeOccurred = false;
        gasFlareStarted = false;
        lastSpitVolleyTick = -1;
        spitVolleyCount = 0;
        fightStartInstant = null;
        expectedActiveOverhead = null;
        prayerDebouncer.reset();
    }

    private void clearSceneObjectCaches()
    {
        pestleShelfObjects.clear();
        pickaxeShelfObjects.clear();
        arderMushroomObjects.clear();
        muscaMushroomObjects.clear();
        saltDepositObjects.clear();
        emptyVatObjects.clear();
        readyVatObjects.clear();
        awakeExtremityObjectTiles.clear();
        sceneAcidPoolTiles.clear();
    }

    // =========================================================================
    // Lifecycle & Scene Events
    // =========================================================================

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState state = event.getGameState();
        if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING || state == GameState.CONNECTION_LOST)
        {
            reset();
        }
        else if (state == GameState.LOADING)
        {
            prayerDebouncer.reset();
            activeMagicProjectiles.clear();
            incomingSpitTargets.clear();
            ventNpcs.clear();
            extremityConeNpcs.clear();
            fermentingVatNpcs.clear();
            darknessOrbs.clear();
            clearSceneObjectCaches();
            oddKeyLocation = null;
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
        handleNpcAddedOrChanged(npc);
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        handleNpcAddedOrChanged(npc);
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc == dukeNpc)
        {
            if (inActiveFight)
            {
                onDukeDefeated();
            }
            dukeNpc = null;
            return;
        }
        ventNpcs.remove(npc);
        extremityConeNpcs.remove(npc);
        fermentingVatNpcs.remove(npc);
        darknessOrbs.remove(npc);
    }

    private void handleNpcAddedOrChanged(NPC npc)
    {
        int id = npc.getId();
        if (ALL_DUKE_IDS.contains(id))
        {
            dukeNpc = npc;
            updateVariantFromNpcId(id);
            inDukeArena = true;

            if (AWAKE_DUKE_IDS.contains(id))
            {
                activateBattleIfNeeded();
            }
            else if (DEAD_DUKE_IDS.contains(id))
            {
                if (inActiveFight)
                {
                    onDukeDefeated();
                }
                phase = DukeSucellusPhase.DEAD;
            }
            else if (SLEEPING_DUKE_IDS.contains(id))
            {
                if (inActiveFight)
                {
                    onDukeDefeated();
                }
                phase = DukeSucellusPhase.PREP;
            }
            return;
        }

        if (id == NpcID.DUKE_VENT_SPOTANIM_NPC)
        {
            ventNpcs.add(npc);
            return;
        }
        if (EXTREMITY_CONE_NPC_IDS.contains(id))
        {
            extremityConeNpcs.add(npc);
            return;
        }
        if (id == NpcID.DUKE_SUCELLUS_VAT_FERMENT)
        {
            fermentingVatNpcs.add(npc);
            return;
        }
        // Only track ToA Het Orb ID 11708 as Orb of Darkness when inside Duke's arena
        if (id == NpcID.TOA_HET_ORB && isPlayerInAsylumOrDukePresent())
        {
            variant = DukeSucellusVariant.AWAKENED;
            WorldPoint template = toTemplateWorldPoint(npc.getWorldLocation());
            if (template != null)
            {
                TrackedOrb existing = darknessOrbs.get(npc);
                if (existing == null)
                {
                    darknessOrbs.put(npc, new TrackedOrb(npc, template));
                }
                else
                {
                    existing.updatePosition(template);
                }
            }
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        trackGameObject(event.getGameObject(), true);
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        trackGameObject(event.getGameObject(), false);
    }

    @Subscribe
    public void onWallObjectSpawned(WallObjectSpawned event)
    {
        WallObject obj = event.getWallObject();
        if (obj != null && EXTREMITY_AWAKE_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null)
            {
                awakeExtremityObjectTiles.add(template);
            }
        }
    }

    @Subscribe
    public void onWallObjectDespawned(WallObjectDespawned event)
    {
        WallObject obj = event.getWallObject();
        if (obj != null && EXTREMITY_AWAKE_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null)
            {
                awakeExtremityObjectTiles.remove(template);
            }
        }
    }

    private void trackGameObject(GameObject obj, boolean add)
    {
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (id == ObjectID1.DUKE_SUCELLUS_PESTLE_MORTAR)
        {
            updateObjectSet(pestleShelfObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_PICKAXE)
        {
            updateObjectSet(pickaxeShelfObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_MUSHROOMS_3)
        {
            updateObjectSet(arderMushroomObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_MUSHROOMS_1)
        {
            updateObjectSet(muscaMushroomObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_SALT)
        {
            updateObjectSet(saltDepositObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_VAT_CHECK)
        {
            updateObjectSet(emptyVatObjects, obj, add);
        }
        else if (id == ObjectID1.DUKE_SUCELLUS_VAT_COLLECT_1_3)
        {
            updateObjectSet(readyVatObjects, obj, add);
        }
        else if (EXTREMITY_AWAKE_OBJECT_IDS.contains(id))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null)
            {
                if (add)
                {
                    awakeExtremityObjectTiles.add(template);
                }
                else
                {
                    awakeExtremityObjectTiles.remove(template);
                }
            }
        }
        else if (ACID_POOL_OBJECT_IDS.contains(id))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null && DukeSucellusArenaSolver.isInAsylumZone(template))
            {
                if (add)
                {
                    sceneAcidPoolTiles.add(template);
                    variant = DukeSucellusVariant.AWAKENED;
                }
                else
                {
                    sceneAcidPoolTiles.remove(template);
                }
            }
        }
    }

    private static void updateObjectSet(Set<GameObject> set, GameObject obj, boolean add)
    {
        if (add)
        {
            set.add(obj);
        }
        else
        {
            set.remove(obj);
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (event.getActor() == null || event.getActor() != dukeNpc)
        {
            return;
        }
        int anim = dukeNpc.getAnimation();
        if (anim == AnimationID.NPC_DUKE_SUCELLUS01_WAKE_UP_01)
        {
            phase = DukeSucellusPhase.WAKING_UP;
            poisonsFedCount = variant.getPoisonsToWake();
            return;
        }

        if (anim == AnimationID.NPC_DUKE_SUCELLUS01_ATTACK_MELEE_01)
        {
            activateBattleIfNeeded();
            attackTicks = variant.getAttackSpeedTicks(enraged);
            meleeSlamTicksRemaining = 2;
            bossCastingMagicTicks = 0;
            advanceAttackCounters();
            handleAutoOverheadPrayer();
        }
        else if (anim == AnimationID.NPC_DUKE_SUCELLUS01_MAGIC_ATTACK_01
                || anim == AnimationID.NPC_DUKE_SUCELLUS01_MAGIC_ATTACK_FASTER01)
        {
            activateBattleIfNeeded();
            attackTicks = variant.getAttackSpeedTicks(enraged);
            bossCastingMagicTicks = 2;
            advanceAttackCounters();
            handleAutoOverheadPrayer();
        }
        else if (anim == AnimationID.NPC_DUKE_SUCELLUS01_SIGHT_ATTACK_01)
        {
            beginFreezingGaze();
        }
        else if (anim == AnimationID.NPC_DUKE_SUCELLUS01_DEATH_01
                || anim == AnimationID.NPC_DUKE_SUCELLUS01_DEATH_RESET_01
                || anim == AnimationID.NPC_DUKE_SUCELLUS01_DEATH_SINGLEFRAME_01)
        {
            onDukeDefeated();
        }
    }

    private void advanceAttackCounters()
    {
        if (attacksUntilGaze > 0)
        {
            attacksUntilGaze--;
        }
        if (gasFlareStarted && attacksUntilGasFlare > 0)
        {
            attacksUntilGasFlare--;
        }
    }

    private void beginFreezingGaze()
    {
        activateBattleIfNeeded();
        phase = DukeSucellusPhase.FREEZING_GAZE;
        gazeTicksRemaining = 5;
        attackTicks = 6;
        attacksUntilGaze = 5;
        if (!firstGazeOccurred)
        {
            firstGazeOccurred = true;
            if (!gasFlareStarted)
            {
                gasFlareStarted = true;
                attacksUntilGasFlare = 3;
            }
        }
        if (!playerShieldedFromGaze)
        {
            triggerMechanicSoundAlert();
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        Projectile p = event.getProjectile();
        if (p == null)
        {
            return;
        }
        int id = p.getId();
        if (isActiveMagicProjectile(id))
        {
            if (!isPlayerInAsylumOrDukePresent())
            {
                return;
            }
            activateBattleIfNeeded();
            if (!activeMagicProjectiles.contains(p) && p.getRemainingCycles() > 0)
            {
                activeMagicProjectiles.add(p);
                handleAutoOverheadPrayer();
            }
            return;
        }

        if (id == SpotanimID.PROJANIM_DUKE_SPIT_01 && isPlayerInAsylumOrDukePresent())
        {
            activateBattleIfNeeded();
            if (p.getRemainingCycles() > 0 && !incomingSpitTargets.containsKey(p))
            {
                LocalPoint targetLocal = p.getTarget();
                WorldPoint targetTemplate = toTemplateWorldPoint(targetLocal);
                if (targetTemplate != null)
                {
                    incomingSpitTargets.put(p, targetTemplate);
                    phase = DukeSucellusPhase.GAS_FLARE;
                    gasFlareStarted = true;
                    attacksUntilGasFlare = variant.getGasFlareCadenceAttacks(getEstimatedHpRatio());

                    if (totalTicks - lastSpitVolleyTick <= 6)
                    {
                        spitVolleyCount++;
                    }
                    else
                    {
                        spitVolleyCount = 1;
                    }
                    lastSpitVolleyTick = totalTicks;
                    if (spitVolleyCount >= 3)
                    {
                        variant = DukeSucellusVariant.AWAKENED;
                    }
                    triggerMechanicSoundAlert();
                }
            }
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject obj = event.getGraphicsObject();
        if (obj == null || !inDukeArena)
        {
            return;
        }
        int id = obj.getId();
        WorldPoint template = toTemplateWorldPoint(obj.getLocation());
        if (template == null)
        {
            return;
        }

        if (VENT_SPOTANIM_IDS.contains(id))
        {
            activeVentTiles.addAll(DukeSucellusArenaSolver.getVentAoETiles(template));
        }
        else if (SLAM_TILE_SPOTANIM_IDS.contains(id))
        {
            slamDangerTiles.add(template);
        }
        else if (ICE_FALL_SPOTANIM_IDS.contains(id) && DukeSucellusArenaSolver.isInCorridorZone(template))
        {
            iceFallTiles.add(template);
        }
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        bankInterface.onWidgetLoaded(event);
        if (event.getGroupId() == InterfaceID.DUKE_SIGHT && inDukeArena)
        {
            if (gazeTicksRemaining <= 0)
            {
                beginFreezingGaze();
            }
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        bankInterface.onWidgetClosed(event);
        if (event.getGroupId() == InterfaceID.DUKE_SIGHT)
        {
            gazeTicksRemaining = 0;
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
        {
            return;
        }
        String clean = Text.removeTags(event.getMessage()).toLowerCase(Locale.ROOT);
        if (clean.contains("turns his gaze upon you"))
        {
            beginFreezingGaze();
        }
        else if (clean.contains("manage to avoid duke sucellus' gaze"))
        {
            gazeTicksRemaining = 0;
            if (inActiveFight)
            {
                phase = enraged ? DukeSucellusPhase.ENRAGE : DukeSucellusPhase.BATTLE;
            }
        }
        else if (clean.contains("covers you in bile"))
        {
            variant = DukeSucellusVariant.AWAKENED;
            bileTicksRemaining = 15;
            triggerMechanicSoundAlert();
        }
        else if (clean.contains("awakened"))
        {
            variant = DukeSucellusVariant.AWAKENED;
        }
        else if (clean.contains("arder-musca poison") && (clean.contains("feed") || clean.contains("weaken")))
        {
            poisonsFedCount = Math.min(variant.getPoisonsToWake(), poisonsFedCount + 1);
        }
    }

    @Subscribe
    public void onItemSpawned(ItemSpawned event)
    {
        TileItem item = event.getItem();
        if (item != null && item.getId() == ItemID.DT2_DUKE_MEDALLION_KEY && event.getTile() != null)
        {
            oddKeyLocation = toTemplateWorldPoint(event.getTile().getWorldLocation());
        }
    }

    @Subscribe
    public void onItemDespawned(ItemDespawned event)
    {
        TileItem item = event.getItem();
        if (item != null && item.getId() == ItemID.DT2_DUKE_MEDALLION_KEY)
        {
            oddKeyLocation = null;
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight)
        {
            return;
        }
        pruneMagicProjectiles();
        handleAutoOverheadPrayer();
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        totalTicks++;
        syncExpectedActiveOverhead();
        refreshArenaPresence();

        if (!inDukeArena)
        {
            if (inActiveFight)
            {
                resetFightOnly();
            }
            return;
        }

        refreshDukeState();
        decrementCombatTimers();
        pruneMagicProjectiles();
        pruneSpitProjectiles();
        updateBileTrailAndOrbs();
        refreshPrepInventoryAndStep();
        refreshHazardsAndSafeTiles();

        if (inActiveFight)
        {
            handleAutoPrayers();
            handleAutoThrall();
            checkLowPrayerAlert();
        }
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (config == null || !config.shiftClickWalkHere() || !inDukeArena)
        {
            return;
        }
        if (client == null || client.isMenuOpen() || client.isWidgetSelected() || !client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            return;
        }
        swapWalkHereOverDuke(client.getMenu());
    }

    // =========================================================================
    // Arena & Fight State Tracking
    // =========================================================================

    private void updateVariantFromNpcId(int npcId)
    {
        if (config != null && config.forceAwakenedMode())
        {
            variant = DukeSucellusVariant.AWAKENED;
            return;
        }
        if (DukeSucellusVariant.fromNpcId(npcId) == DukeSucellusVariant.QUEST)
        {
            variant = DukeSucellusVariant.QUEST;
        }
        else if (variant != DukeSucellusVariant.AWAKENED)
        {
            variant = DukeSucellusVariant.NORMAL;
        }
    }

    private boolean isPlayerInAsylumOrDukePresent()
    {
        if (dukeNpc != null || inDukeArena)
        {
            return true;
        }
        if (client == null || client.getLocalPlayer() == null)
        {
            return false;
        }
        WorldPoint playerTemplate = toTemplateWorldPoint(client.getLocalPlayer().getLocalLocation());
        return DukeSucellusArenaSolver.isInAsylumZone(playerTemplate);
    }

    private void refreshArenaPresence()
    {
        Player local = client.getLocalPlayer();
        boolean npcPresent = dukeNpc != null;
        if (!npcPresent && local != null)
        {
            for (NPC npc : client.getTopLevelWorldView().npcs())
            {
                if (npc != null && ALL_DUKE_IDS.contains(npc.getId()))
                {
                    dukeNpc = npc;
                    updateVariantFromNpcId(npc.getId());
                    npcPresent = true;
                    break;
                }
            }
        }

        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        boolean inCoords = DukeSucellusArenaSolver.isInAsylumZone(playerTemplate);
        inDukeArena = npcPresent || inCoords;

        if (inDukeArena && saltDepositObjects.isEmpty() && arderMushroomObjects.isEmpty() && muscaMushroomObjects.isEmpty())
        {
            refreshArenaObjects();
        }
    }

    private void refreshArenaObjects()
    {
        if (client == null || client.getTopLevelWorldView() == null)
        {
            return;
        }
        Tile[][][] tiles = client.getTopLevelWorldView().getScene().getTiles();
        if (tiles == null || tiles.length == 0)
        {
            return;
        }
        int plane = client.getTopLevelWorldView().getPlane();
        if (plane < 0 || plane >= tiles.length || tiles[plane] == null)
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
                GameObject[] gameObjects = tile.getGameObjects();
                if (gameObjects != null)
                {
                    for (GameObject go : gameObjects)
                    {
                        trackGameObject(go, true);
                    }
                }
                WallObject wall = tile.getWallObject();
                if (wall != null && EXTREMITY_AWAKE_OBJECT_IDS.contains(wall.getId()))
                {
                    WorldPoint template = toTemplateWorldPoint(wall.getWorldLocation());
                    if (template != null)
                    {
                        awakeExtremityObjectTiles.add(template);
                    }
                }
            }
        }
    }

    private void refreshDukeState()
    {
        if (config != null && config.forceAwakenedMode())
        {
            variant = DukeSucellusVariant.AWAKENED;
        }

        if (dukeNpc == null || dukeNpc.isDead())
        {
            return;
        }

        int id = dukeNpc.getId();
        if (AWAKE_DUKE_IDS.contains(id))
        {
            activateBattleIfNeeded();
        }
        else if (SLEEPING_DUKE_IDS.contains(id) && phase == DukeSucellusPhase.IDLE)
        {
            phase = DukeSucellusPhase.PREP;
        }

        int ratio = dukeNpc.getHealthRatio();
        int scale = dukeNpc.getHealthScale();
        int est = variant.estimateHp(ratio, scale);
        if (est >= 0)
        {
            estimatedHp = est;
            boolean nowEnraged = variant.isEnraged((double) ratio / scale);
            if (nowEnraged && !enraged)
            {
                enraged = true;
                if (gazeTicksRemaining <= 0)
                {
                    phase = DukeSucellusPhase.ENRAGE;
                }
                triggerMechanicSoundAlert();
            }
        }
    }

    private void activateBattleIfNeeded()
    {
        if (!inActiveFight)
        {
            inActiveFight = true;
            postKillPrayerReminder = false;
            poisonsFedCount = 0;
            attacksUntilGaze = 5;
            attacksUntilGasFlare = -1;
            firstGazeOccurred = false;
            gasFlareStarted = false;
            phase = enraged ? DukeSucellusPhase.ENRAGE : DukeSucellusPhase.BATTLE;
            if (fightStartInstant == null)
            {
                fightStartInstant = Instant.now();
            }
        }
    }

    private void onDukeDefeated()
    {
        if (fightStartInstant != null)
        {
            lastKillDuration = Duration.between(fightStartInstant, Instant.now());
        }
        boolean anyPrayerActive = isAnyCombatPrayerActive();
        resetFightOnly();
        phase = DukeSucellusPhase.DEAD;
        if (anyPrayerActive)
        {
            postKillPrayerReminder = true;
        }
        handlePostKillPrayerDisable();
    }

    private void decrementCombatTimers()
    {
        if (attackTicks > 0)
        {
            attackTicks--;
        }
        if (meleeSlamTicksRemaining > 0)
        {
            meleeSlamTicksRemaining--;
        }
        if (bossCastingMagicTicks > 0)
        {
            bossCastingMagicTicks--;
        }
        if (gazeTicksRemaining > 0)
        {
            gazeTicksRemaining--;
            if (gazeTicksRemaining == 0 && inActiveFight)
            {
                phase = enraged ? DukeSucellusPhase.ENRAGE : DukeSucellusPhase.BATTLE;
            }
        }
        if (bileTicksRemaining > 0)
        {
            bileTicksRemaining--;
        }
    }

    private void pruneMagicProjectiles()
    {
        if (activeMagicProjectiles.isEmpty())
        {
            return;
        }
        Set<Projectile> live = getLiveProjectiles();
        activeMagicProjectiles.removeIf(p -> p == null || !live.contains(p) || p.getRemainingCycles() <= 0);
    }

    private void pruneSpitProjectiles()
    {
        if (incomingSpitTargets.isEmpty())
        {
            return;
        }
        Set<Projectile> live = getLiveProjectiles();
        Iterator<Map.Entry<Projectile, WorldPoint>> it = incomingSpitTargets.entrySet().iterator();
        while (it.hasNext())
        {
            Projectile p = it.next().getKey();
            if (p == null || !live.contains(p) || p.getRemainingCycles() <= 0)
            {
                it.remove();
            }
        }
        if (incomingSpitTargets.isEmpty() && phase == DukeSucellusPhase.GAS_FLARE && inActiveFight)
        {
            phase = enraged ? DukeSucellusPhase.ENRAGE : DukeSucellusPhase.BATTLE;
        }
    }

    private Set<Projectile> getLiveProjectiles()
    {
        Set<Projectile> live = new HashSet<>();
        for (Projectile p : client.getProjectiles())
        {
            if (p != null)
            {
                live.add(p);
            }
        }
        return live;
    }

    private void updateBileTrailAndOrbs()
    {
        Iterator<Map.Entry<WorldPoint, Integer>> trailIt = bileTrailExpiryTick.entrySet().iterator();
        while (trailIt.hasNext())
        {
            if (trailIt.next().getValue() <= totalTicks)
            {
                trailIt.remove();
            }
        }

        Player local = client.getLocalPlayer();
        WorldPoint currentPlayerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        if (bileTicksRemaining > 0 && lastPlayerTemplateTile != null)
        {
            bileTrailExpiryTick.put(lastPlayerTemplateTile, totalTicks + BILE_POOL_DURATION_TICKS);
        }
        lastPlayerTemplateTile = currentPlayerTemplate;

        Iterator<Map.Entry<NPC, TrackedOrb>> orbIt = darknessOrbs.entrySet().iterator();
        while (orbIt.hasNext())
        {
            Map.Entry<NPC, TrackedOrb> entry = orbIt.next();
            NPC npc = entry.getKey();
            if (npc == null || npc.isDead())
            {
                orbIt.remove();
                continue;
            }
            WorldPoint pos = toTemplateWorldPoint(npc.getWorldLocation());
            entry.getValue().updatePosition(pos);
        }
    }

    private void refreshPrepInventoryAndStep()
    {
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);

        poisonsInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_POTION_1_3);
        arderMushroomsInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_MUSHROOM_3);
        arderPowderInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_MUSHROOM_3_GROUND);
        muscaMushroomsInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_MUSHROOM_1);
        muscaPowderInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_MUSHROOM_1_GROUND);
        salaxSaltInInventory = countItem(inv, ItemID.DUKE_SUCELLUS_SALT);
        hasPestleInInventory = countItem(inv, ItemID.PESTLE_AND_MORTAR) > 0;
        hasPickaxeInPossession = countAny(inv, ANY_PICKAXE_ITEM_IDS) > 0
                || countAny(worn, ANY_PICKAXE_ITEM_IDS) > 0;

        readyVatCount = readyVatObjects.size();
        fermentingVatCount = fermentingVatNpcs.size();

        int herblore = Math.max(1, client.getBoostedSkillLevel(Skill.HERBLORE));
        prepStep = DukeSucellusPhase.resolvePrepStep(
                variant.getPoisonsToWake(),
                poisonsFedCount,
                poisonsInInventory,
                readyVatCount,
                fermentingVatCount,
                arderMushroomsInInventory,
                arderPowderInInventory,
                muscaMushroomsInInventory,
                muscaPowderInInventory,
                salaxSaltInInventory,
                hasPestleInInventory,
                hasPickaxeInPossession,
                herblore
        );
    }

    private void refreshHazardsAndSafeTiles()
    {
        activeVentTiles.clear();
        for (NPC vent : ventNpcs)
        {
            if (vent == null || vent.isDead() || !isVentNpcActive(vent.getAnimation()))
            {
                continue;
            }
            WorldPoint ventTemplate = toTemplateWorldPoint(vent.getWorldLocation());
            activeVentTiles.addAll(DukeSucellusArenaSolver.getVentAoETiles(ventTemplate));
        }

        incomingVentTiles.clear();
        for (WorldPoint spitTarget : incomingSpitTargets.values())
        {
            incomingVentTiles.addAll(DukeSucellusArenaSolver.getVentAoETiles(spitTarget));
        }

        extremityHazardTiles.clear();
        for (NPC cone : extremityConeNpcs)
        {
            if (cone != null && !cone.isDead())
            {
                WorldPoint tile = toTemplateWorldPoint(cone.getWorldLocation());
                if (tile != null)
                {
                    extremityHazardTiles.add(tile);
                }
            }
        }
        for (WorldPoint eyeTile : awakeExtremityObjectTiles)
        {
            extremityHazardTiles.addAll(DukeSucellusArenaSolver.getExtremityConeTiles(eyeTile));
        }

        slamDangerTiles.clear();
        iceFallTiles.clear();
        for (GraphicsObject obj : client.getTopLevelWorldView().getGraphicsObjects())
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
            if (VENT_SPOTANIM_IDS.contains(id))
            {
                activeVentTiles.addAll(DukeSucellusArenaSolver.getVentAoETiles(template));
            }
            else if (SLAM_TILE_SPOTANIM_IDS.contains(id))
            {
                slamDangerTiles.add(template);
            }
            else if (ICE_FALL_SPOTANIM_IDS.contains(id) && DukeSucellusArenaSolver.isInCorridorZone(template))
            {
                iceFallTiles.add(template);
            }
        }

        awakenedAcidTiles.clear();
        awakenedAcidTiles.addAll(sceneAcidPoolTiles);
        awakenedAcidTiles.addAll(bileTrailExpiryTick.keySet());

        orbDangerTiles.clear();
        for (TrackedOrb orb : darknessOrbs.values())
        {
            orbDangerTiles.addAll(DukeSucellusArenaSolver.projectOrbDangerTiles(
                    orb.getCurrentTemplate(),
                    orb.getPreviousTemplate(),
                    2
            ));
        }

        WorldPoint bossSw = getBossSwTemplate();
        int bossSize = getBossSize();
        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;

        if (playerTemplate == null)
        {
            playerInMeleeRange = false;
            playerShieldedFromGaze = false;
            playerInHazardDanger = false;
            recommendedSafeTiles.clear();
            return;
        }

        playerInMeleeRange = DukeSucellusArenaSolver.isInDukeMeleeRange(playerTemplate, bossSw, bossSize);
        playerShieldedFromGaze = DukeSucellusArenaSolver.isShieldedFromGaze(playerTemplate, bossSw, bossSize);

        Set<WorldPoint> combinedHazards = new LinkedHashSet<>(activeVentTiles);
        combinedHazards.addAll(extremityHazardTiles);
        combinedHazards.addAll(iceFallTiles);
        combinedHazards.addAll(slamDangerTiles);
        combinedHazards.addAll(awakenedAcidTiles);
        combinedHazards.addAll(orbDangerTiles);

        boolean slamImminent = inActiveFight && (meleeSlamTicksRemaining > 0 || !slamDangerTiles.isEmpty());
        boolean gazeActive = inActiveFight && gazeTicksRemaining > 0;

        playerInHazardDanger = combinedHazards.contains(playerTemplate)
                || (slamImminent && DukeSucellusArenaSolver.getMeleeSlamRowTiles(bossSw, bossSize).contains(playerTemplate));

        Set<WorldPoint> allDangerForDodge = new LinkedHashSet<>(combinedHazards);
        allDangerForDodge.addAll(incomingVentTiles);

        recommendedSafeTiles.clear();
        if (inActiveFight)
        {
            recommendedSafeTiles.addAll(DukeSucellusArenaSolver.findRecommendedSafeTiles(
                    playerTemplate,
                    bossSw,
                    bossSize,
                    gazeActive,
                    slamImminent,
                    allDangerForDodge,
                    buildWalkableAsylumTiles(),
                    2
            ));
        }
    }

    private Set<WorldPoint> buildWalkableAsylumTiles()
    {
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
        int[][] flags = maps[plane].getFlags();
        Set<WorldPoint> walkable = new LinkedHashSet<>();

        for (int x = DukeSucellusArenaSolver.ASYLUM_MIN_X; x <= DukeSucellusArenaSolver.ASYLUM_MAX_X; x++)
        {
            for (int y = DukeSucellusArenaSolver.ASYLUM_MIN_Y; y <= DukeSucellusArenaSolver.ASYLUM_MAX_Y; y++)
            {
                WorldPoint template = new WorldPoint(x, y, 0);
                LocalPoint lp = toInstanceLocalPoint(template);
                if (lp == null)
                {
                    continue;
                }
                int sx = lp.getSceneX();
                int sy = lp.getSceneY();
                if (sx >= 0 && sy >= 0 && sx < Constants.SCENE_SIZE && sy < Constants.SCENE_SIZE)
                {
                    if ((flags[sx][sy] & BLOCKED_TILE_MASK) == 0)
                    {
                        walkable.add(template);
                    }
                }
            }
        }
        return walkable;
    }

    public WorldPoint getBossSwTemplate()
    {
        if (dukeNpc != null)
        {
            WorldPoint sw = toTemplateWorldPoint(dukeNpc.getWorldLocation());
            if (sw != null)
            {
                return sw;
            }
        }
        return DukeSucellusArenaSolver.DEFAULT_BOSS_SW;
    }

    public int getBossSize()
    {
        if (dukeNpc != null && dukeNpc.getTransformedComposition() != null)
        {
            return Math.max(1, dukeNpc.getTransformedComposition().getSize());
        }
        return DukeSucellusArenaSolver.DEFAULT_BOSS_SIZE;
    }

    private double getEstimatedHpRatio()
    {
        if (estimatedHp < 0 || variant.getMaxHp() <= 0)
        {
            return 1.0;
        }
        return (double) estimatedHp / variant.getMaxHp();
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
    // Prayer Resolution & Client-Thread-Safe Micro-Assists
    // =========================================================================

    public Prayer getRequiredOverheadPrayer()
    {
        return resolveRequiredOverheadPrayer(
                inActiveFight,
                !activeMagicProjectiles.isEmpty(),
                bossCastingMagicTicks > 0,
                playerInMeleeRange
        );
    }

    public int getNextMagicImpactTicks()
    {
        int minCycles = Integer.MAX_VALUE;
        for (Projectile p : activeMagicProjectiles)
        {
            if (p != null && p.getRemainingCycles() > 0)
            {
                minCycles = Math.min(minCycles, p.getRemainingCycles());
            }
        }
        if (minCycles == Integer.MAX_VALUE)
        {
            return 0;
        }
        return Math.max(1, (minCycles + 29) / 30);
    }

    /**
     * Pure helper: resolves the required overhead protection prayer for Duke Sucellus combat.
     */
    public static Prayer resolveRequiredOverheadPrayer(
            boolean inActiveFight,
            boolean hasIncomingMagicProjectile,
            boolean bossCastingMagic,
            boolean playerInMeleeRange)
    {
        if (!inActiveFight)
        {
            return null;
        }
        if (hasIncomingMagicProjectile || bossCastingMagic || !playerInMeleeRange)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        return Prayer.PROTECT_FROM_MELEE;
    }

    /**
     * Pure anti-double-toggle guard used across ClientTick and GameTick prayer switching.
     */
    public static boolean shouldToggleOverhead(
            Prayer targetOverhead,
            Prayer expectedActiveOverhead,
            int realPrayerLevel,
            int boostedPrayerPoints)
    {
        if (targetOverhead == null || boostedPrayerPoints <= 0)
        {
            return false;
        }
        Rs2PrayerEnum rs2Prayer = toRs2PrayerEnum(targetOverhead);
        if (rs2Prayer == null || realPrayerLevel < rs2Prayer.getLevel())
        {
            return false;
        }
        return targetOverhead != expectedActiveOverhead;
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

    private void syncExpectedActiveOverhead()
    {
        if (client == null)
        {
            return;
        }
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            expectedActiveOverhead = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            expectedActiveOverhead = Prayer.PROTECT_FROM_MELEE;
        }
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
        {
            expectedActiveOverhead = Prayer.PROTECT_FROM_MISSILES;
        }
        else
        {
            expectedActiveOverhead = null;
        }
    }

    private void handleAutoOverheadPrayer()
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
        Prayer targetOverhead = getRequiredOverheadPrayer();
        Rs2PrayerEnum targetRs2Prayer = toRs2PrayerEnum(targetOverhead);
        if (targetOverhead != null
                && targetRs2Prayer != null
                && client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, targetRs2Prayer);
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            if (prayerDebouncer.tryToggle(targetRs2Prayer, true, active, tick))
            {
                expectedActiveOverhead = targetOverhead;
            }
        }
    }

    private void handleAutoPrayers()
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

        if (config.autoOffensivePrayer())
        {
            Rs2PrayerEnum bestMelee = offensivePrayerSelector.get();
            if (bestMelee != null && client.getRealSkillLevel(Skill.PRAYER) >= bestMelee.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, bestMelee);
                int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
                prayerDebouncer.tryToggle(bestMelee, true, active, tick);
            }
        }
    }

    private void handleAutoThrall()
    {
        if (config == null || !config.autoCastThrall() || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (!inActiveFight || dukeNpc == null)
        {
            return;
        }

        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);
        boolean hasBookOfTheDead = Rs2Inventory.hasItem(ItemID.BOOK_OF_THE_DEAD)
                || Rs2Equipment.isWearing(ItemID.BOOK_OF_THE_DEAD);

        if (!shouldAttemptThrallCast(
                inActiveFight,
                dukeNpc.isDead(),
                thrallActiveOrCooldown,
                spellbookVarbit,
                hasBookOfTheDead,
                totalTicks,
                lastThrallCastTick))
        {
            return;
        }

        ThrallType desiredType = config.thrallStyle() != null
                ? config.thrallStyle().getThrallType()
                : ThrallType.RANGED;

        Rs2Thrall targetThrall = resolveBestThrall(
                desiredType,
                client.getBoostedSkillLevel(Skill.MAGIC),
                client.getBoostedSkillLevel(Skill.PRAYER),
                Rs2Magic::hasRequiredRunes
        );

        if (targetThrall == null)
        {
            return;
        }

        int componentId = thrallToComponentId(targetThrall);
        if (componentId == -1)
        {
            return;
        }

        Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
        Widget spellWidget = client.getWidget(componentId);
        if (spellWidget != null && spellWidget.getBounds() != null
                && spellWidget.getBounds().width > 0 && spellWidget.getBounds().height > 0)
        {
            bounds = spellWidget.getBounds();
        }

        Microbot.doInvoke(
                new NewMenuEntry()
                        .option("Cast")
                        .target("<col=00ff00>" + targetThrall.getName() + "</col>")
                        .identifier(1)
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(-1)
                        .param1(componentId)
                        .itemId(-1),
                bounds
        );
        lastThrallCastTick = totalTicks;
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
        prayerDebouncer.disableActivePrayers(client, tick);
        expectedActiveOverhead = null;
        postKillPrayerReminder = false;
    }

    private boolean isAnyCombatPrayerActive()
    {
        if (client == null)
        {
            return false;
        }
        return client.isPrayerActive(Prayer.PROTECT_FROM_MELEE)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)
                || Rs2Prayer.isMeleePrayerActive();
    }

    public static boolean shouldAttemptThrallCast(
            boolean inActiveFight,
            boolean isBossDead,
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
        if (!inActiveFight || isBossDead || thrallActiveOrCooldown)
        {
            return false;
        }
        if (spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue())
        {
            return false;
        }
        if (!hasBookOfTheDead)
        {
            return false;
        }
        return currentTick - lastCastTick >= THRALL_RECAST_DEBOUNCE_TICKS;
    }

    public static List<Rs2Thrall> getThrallsByPriority(ThrallType type)
    {
        if (type == null)
        {
            return Collections.emptyList();
        }
        switch (type)
        {
            case RANGED:
                return Arrays.asList(Rs2Thrall.GREATER_SKELETON, Rs2Thrall.SUPERIOR_SKELETON, Rs2Thrall.LESSER_SKELETON);
            case MAGIC:
                return Arrays.asList(Rs2Thrall.GREATER_GHOST, Rs2Thrall.SUPERIOR_GHOST, Rs2Thrall.LESSER_GHOST);
            case MELEE:
                return Arrays.asList(Rs2Thrall.GREATER_ZOMBIE, Rs2Thrall.SUPERIOR_ZOMBIE, Rs2Thrall.LESSER_ZOMBIE);
            default:
                return Collections.emptyList();
        }
    }

    public static int getThrallPrayerCost(Rs2Thrall thrall)
    {
        if (thrall == null)
        {
            return 0;
        }
        switch (thrall)
        {
            case GREATER_GHOST:
            case GREATER_SKELETON:
            case GREATER_ZOMBIE:
                return 6;
            case SUPERIOR_GHOST:
            case SUPERIOR_SKELETON:
            case SUPERIOR_ZOMBIE:
                return 4;
            case LESSER_GHOST:
            case LESSER_SKELETON:
            case LESSER_ZOMBIE:
                return 2;
            default:
                return 0;
        }
    }

    public static Rs2Thrall resolveBestThrall(
            ThrallType type,
            int boostedMagicLevel,
            int boostedPrayerPoints,
            Predicate<Rs2Thrall> runeCheck)
    {
        for (Rs2Thrall candidate : getThrallsByPriority(type))
        {
            if (boostedMagicLevel >= candidate.getRequiredLevel()
                    && boostedPrayerPoints >= getThrallPrayerCost(candidate)
                    && (runeCheck == null || runeCheck.test(candidate)))
            {
                return candidate;
            }
        }
        return null;
    }

    public static int thrallToComponentId(Rs2Thrall thrall)
    {
        if (thrall == null)
        {
            return -1;
        }
        switch (thrall)
        {
            case LESSER_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST;
            case LESSER_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_SKELETON;
            case LESSER_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_ZOMBIE;
            case SUPERIOR_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST;
            case SUPERIOR_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_SKELETON;
            case SUPERIOR_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_ZOMBIE;
            case GREATER_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST;
            case GREATER_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON;
            case GREATER_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE;
            default:
                return -1;
        }
    }

    // =========================================================================
    // Shift-Click "Walk Here" Menu Swap Over Duke Sucellus
    // =========================================================================

    public static boolean swapWalkHereOverDuke(Menu root)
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
        if (!isDukeEntry(topEntry) || topEntry.getType() == MenuAction.WALK)
        {
            return false;
        }

        int walkIdx = -1;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            MenuEntry entry = entries[i];
            if (entry != null && entry.getType() == MenuAction.WALK)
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

    private static boolean isDukeEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && ALL_DUKE_IDS.contains(npc.getId()))
        {
            return true;
        }
        return isDukeMenuTarget(entry.getTarget());
    }

    public static boolean isDukeMenuTarget(String target)
    {
        if (target == null || target.isEmpty())
        {
            return false;
        }
        String clean = Text.removeTags(target).toLowerCase(Locale.ROOT);
        return clean.contains("duke sucellus");
    }

    public static boolean isVentNpcActive(int animationId)
    {
        return VENT_ACTIVE_ANIMATION_IDS.contains(animationId);
    }

    public static boolean isActiveMagicProjectile(int projectileId)
    {
        return projectileId == SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MAGIC_PROJECTILE_01;
    }

    // =========================================================================
    // Sound Alerts, Kill Timer & Container Helpers
    // =========================================================================

    private void triggerMechanicSoundAlert()
    {
        if (config == null || !config.soundAlerts() || config.soundVolume() <= 0)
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
        if (config == null || !config.lowPrayerSoundAlert() || config.soundVolume() <= 0)
        {
            return;
        }
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        if (currentPrayer > 0 && currentPrayer <= config.lowPrayerThreshold())
        {
            if (totalTicks - lastLowPrayerAlertTick >= LOW_PRAYER_ALERT_COOLDOWN_TICKS)
            {
                lastLowPrayerAlertTick = totalTicks;
                Rs2SoundAlert.triggerAlert(config.soundVolume());
            }
        }
    }

    public String getFormattedFightDuration()
    {
        Duration elapsed = fightStartInstant != null
                ? Duration.between(fightStartInstant, Instant.now())
                : lastKillDuration;
        if (elapsed == null || elapsed.isNegative())
        {
            return "--:--";
        }
        long totalSeconds = elapsed.getSeconds();
        long mins = totalSeconds / 60;
        long secs = totalSeconds % 60;
        return String.format("%d:%02d", mins, secs);
    }

    private static int countItem(ItemContainer container, int itemId)
    {
        if (container == null || container.getItems() == null)
        {
            return 0;
        }
        int total = 0;
        for (Item item : container.getItems())
        {
            if (item != null && item.getId() == itemId)
            {
                total += Math.max(1, item.getQuantity());
            }
        }
        return total;
    }

    private static int countAny(ItemContainer container, Set<Integer> itemIds)
    {
        if (container == null || container.getItems() == null || itemIds == null || itemIds.isEmpty())
        {
            return 0;
        }
        int total = 0;
        for (Item item : container.getItems())
        {
            if (item != null && itemIds.contains(item.getId()))
            {
                total += Math.max(1, item.getQuantity());
            }
        }
        return total;
    }

    // =========================================================================
    // Bank & Grand Exchange Event Delegation
    // =========================================================================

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
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        bankInterface.onItemContainerChanged(event);
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }
}
