package net.runelite.client.plugins.microbot.whisperer;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;
import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Constants;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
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
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.OverheadTextChanged;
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
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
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
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererFlashOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererHudOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererSceneOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererWidgetOverlay;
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
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Whisperer Helper",
        description = "Interactive Desert Treasure II, Post-Quest & Awakened Whisperer helper: projectile queue & auto-prayer switching, tentacle L-dodge solver, 1-tick Shadow Realm memory for Corrupted Seeds & Screech pillars, Lost Souls & Venator endpoints, 10-tile bind skip, opt-in offensive prayer, auto-thralls & Shift-Walk swap, and 1-click Bank & GE filters",
        tags = {"user", "helper", "whisperer", "the whisperer", "dt2", "desert treasure", "boss", "pvm", "quest", "overlay", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class WhispererPlugin extends Plugin
{
    public static final Set<Integer> ACTIVE_WHISPERER_IDS = ImmutableSet.of(
            NpcID.WHISPERER,
            NpcID.WHISPERER_MELEE,
            NpcID.WHISPERER_QUEST,
            NpcID.WHISPERER_MELEE_QUEST
    );

    public static final Set<Integer> ALL_WHISPERER_IDS = ImmutableSet.of(
            NpcID.WHISPERER_SPAWN,
            NpcID.WHISPERER,
            NpcID.WHISPERER_MELEE,
            NpcID.WHISPERER_QUEST,
            NpcID.WHISPERER_MELEE_QUEST,
            NpcID.WHISPERER_CUTSCENE
    );

    public static final Set<Integer> SCREECH_PILLAR_NPC_IDS = ImmutableSet.of(
            NpcID.WHISPERER_SCREECH_SAFESPOT_SHADOW,
            NpcID.WHISPERER_SCREECH_SAFESPOT
    );

    public static final Set<Integer> LOST_SOUL_NPC_IDS = ImmutableSet.of(
            NpcID.WHISPERER_SOUL,
            NpcID.WHISPERER_SOUL_VULNERABLE
    );

    public static final Set<Integer> CORRUPTED_SEED_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.WHISPERER_SEED_REGULAR_REALM_WEAK, // 47575 -> Light green (STEP!)
            ObjectID1.WHISPERER_SEED_SHADOW_REALM_WEAK,  // 47573 -> Dark green (AVOID!)
            ObjectID1.WHISPERER_SEED_SHADOW_REALM_DANGER // 47574 -> Real world (UNREVEALED)
    );

    public static final Set<Integer> MEDALLION_ENTRAILS_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.WHISPERER_MEDALLION_LOC,
            ObjectID1.WHISPERER_MEDALLION_LOC_OP
    );

    public static final Set<Integer> BLACKSTONE_FRAGMENT_IDS = ImmutableSet.of(
            ItemID.BLACKSTONE_FRAGMENT,
            ItemID.BLACKSTONE_FRAGMENT_ACTIVE,
            ItemID.BLACKSTONE_FRAGMENT_INITIAL
    );

    public static final Set<Integer> RANGED_VOLLEY_ANIMS = ImmutableSet.of(
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_01,
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_02,
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_03,
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_04,
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_05,
            AnimationID.NPC_WHISPERER_01_ATTACK_RANGED_06
    );

    public static final Set<Integer> MAGIC_VOLLEY_ANIMS = ImmutableSet.of(
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_01,
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_02,
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_03,
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_04,
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_05,
            AnimationID.NPC_WHISPERER_01_ATTACK_MAGIC_06
    );

    public static final Set<Integer> SEED_SQUASH_OR_VANISH_SPOTANIMS = ImmutableSet.of(
            SpotanimID.NPC_WHISPERER_EGG_SQUASH_NORMAL,
            SpotanimID.NPC_WHISPERER_EGG_SQUASH_SHADOW,
            SpotanimID.NPC_WHISPERER_EGG_VANISH_NORMAL,
            SpotanimID.NPC_WHISPERER_EGG_VANISH_SHADOW,
            SpotanimID.NPC_WHISPERER_EGG_HATCH_NORMAL,
            SpotanimID.NPC_WHISPERER_EGG_HATCH_SHADOW
    );

    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    public static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    public static final int LOW_SANITY_ALERT_COOLDOWN_TICKS = 6;
    public static final int MECHANIC_ALERT_COOLDOWN_TICKS = 3;
    private static final int BIND_DURATION_TICKS = 13;
    private static final int BLOCKED_TILE_MASK =
            CollisionDataFlag.BLOCK_MOVEMENT_FULL
                    | CollisionDataFlag.BLOCK_MOVEMENT_OBJECT
                    | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR;

    /**
     * Cache-verified Corrupted Seed classification.
     * Note: ObjectID1.WHISPERER_SEED_REGULAR_REALM_WEAK (47575) is the Light Green safe seed,
     * while WHISPERER_SEED_SHADOW_REALM_WEAK (47573) is the Dark Green danger seed.
     */
    public enum CorruptedSeedType
    {
        LIGHT_GREEN,
        DARK_GREEN,
        REAL_WORLD
    }

    /**
     * Pure snapshot of an airborne Whisperer projectile for prayer priority & queue ordering.
     */
    @Value
    public static class IncomingProjectileThreat
    {
        Prayer prayer;
        int remainingCycles;
        int spawnOrder;
    }

    /**
     * Runtime tracked airborne projectile from The Whisperer.
     */
    @Getter
    public static class TrackedProjectile
    {
        private final Projectile projectile;
        private final Prayer requiredPrayer;
        private final int spawnTick;
        private final int spawnOrder;

        public TrackedProjectile(Projectile projectile, Prayer requiredPrayer, int spawnTick, int spawnOrder)
        {
            this.projectile = projectile;
            this.requiredPrayer = requiredPrayer;
            this.spawnTick = spawnTick;
            this.spawnOrder = spawnOrder;
        }
    }

    /**
     * Runtime tracked Lost Soul entry during Soul Siphon.
     */
    @Getter
    public static class TrackedSoul
    {
        private final NPC npc;
        private WhispererPhase.SoulType soulType;
        private WorldPoint templateTile;

        public TrackedSoul(NPC npc, WhispererPhase.SoulType soulType, WorldPoint templateTile)
        {
            this.npc = npc;
            this.soulType = soulType;
            this.templateTile = templateTile;
        }
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private WhispererConfig config;

    @Inject
    private WhispererSupplyCalculator supplyCalculator;

    @Inject
    private WhispererBankInterface bankInterface;

    @Inject
    private WhispererGrandExchangeInterface geInterface;

    @Inject
    private WhispererHudOverlay hudOverlay;

    @Inject
    private WhispererSceneOverlay sceneOverlay;

    @Inject
    private WhispererPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private WhispererWidgetOverlay widgetOverlay;

    @Inject
    private WhispererFlashOverlay flashOverlay;

    @Getter
    private NPC whispererNpc;

    @Getter
    private NPC oddFigureNpc;

    @Getter
    private boolean inWhispererArena;

    @Getter
    private boolean inActiveFight;

    @Getter
    private WhispererVariant variant = WhispererVariant.NORMAL;

    @Getter
    private boolean observedAwakenedSignal;

    @Getter
    private WhispererPhase phase = WhispererPhase.IDLE;

    @Getter
    private int estimatedHp = -1;

    @Getter
    private boolean enraged;

    @Getter
    private int specialsCompleted;

    @Getter
    private int sanityPercent = 100;

    @Getter
    private boolean insane;

    @Getter
    private boolean inShadowRealm;

    @Getter
    private boolean canSwitchRealms = true;

    @Getter
    private boolean hasBlackstoneFragment;

    @Getter
    private int specialTicksRemaining;

    @Getter
    private int playerBoundTicks;

    @Getter
    private int distanceToBoss = Integer.MAX_VALUE;

    @Getter
    private boolean playerInMeleeRange;

    @Getter
    private boolean playerInTentacleDanger;

    @Getter
    private boolean playerBehindSafePillar;

    @Getter
    private boolean postKillPrayerReminder;

    @Getter
    private WorldPoint entrailsLocation;

    @Getter
    private int totalTicks;

    @Getter
    private final List<TrackedProjectile> trackedProjectiles = new ArrayList<>();

    @Getter
    private Prayer lastProjectilePrayer;

    // Tentacles
    @Getter
    private final List<NPC> tentacleNpcs = new ArrayList<>();

    @Getter
    private final Set<WorldPoint> tentacleDangerTiles = new LinkedHashSet<>();

    @Getter
    private final List<WorldPoint> tentacleDodgeTiles = new ArrayList<>();

    private WorldPoint tentacleAnchorTile;

    // Corrupted Seeds (1-tick Shadow Realm memory)
    @Getter
    private final Set<WorldPoint> memorizedLightSeeds = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> memorizedDarkSeeds = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> realWorldSeeds = new LinkedHashSet<>();

    @Getter
    private List<WorldPoint> orderedSeedRoute = Collections.emptyList();

    @Getter
    private boolean seedsMemorized;

    // Screech Pillars (1-tick Shadow Realm memory)
    @Getter
    private final Map<WorldPoint, WhispererArenaSolver.PillarState> pillarStates = new LinkedHashMap<>();

    @Getter
    private List<WhispererArenaSolver.PillarState> orderedPillars = Collections.emptyList();

    @Getter
    private boolean pillarsMemorized;

    @Getter
    private int screechWavesFired;

    private int lastScreechWaveTick = -100;

    // Lost Souls
    @Getter
    private final Map<NPC, TrackedSoul> trackedSouls = new LinkedHashMap<>();

    @Getter
    private final Set<WorldPoint> venatorEndpoints = new LinkedHashSet<>();

    // Bind skip
    @Getter
    private final List<WorldPoint> bindSkipSafeTiles = new ArrayList<>();

    @Getter
    private volatile String cachedEquippedWeaponName;

    @Getter
    private final Set<Integer> cachedInventoryRangedItemIds = new LinkedHashSet<>();

    @Getter
    private final Set<Integer> cachedInventoryMagicItemIds = new LinkedHashSet<>();

    private boolean soulsSawClear;
    private int projectileSequenceCounter;
    private int currentVolleyTick = -1;
    private int projectilesInCurrentVolley;
    private boolean hitZeroHp;

    private Prayer expectedActiveOverhead;
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();
    Function<WhispererConfig.OffensivePrayerMode, Rs2PrayerEnum> offensivePrayerSelector =
            style -> style == WhispererConfig.OffensivePrayerMode.RANGED
                    ? Rs2Prayer.getBestRangePrayer()
                    : Rs2Prayer.getBestMagePrayer();

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }
    private int lastThrallCastTick = -100;
    private int lastLowPrayerAlertTick = -100;
    private int lastLowSanityAlertTick = -100;
    private int lastMechanicAlertTick = -100;

    private Instant fightStartInstant;
    private Duration lastKillDuration;

    @Provides
    WhispererConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(WhispererConfig.class);
    }

    @Override
    protected void startUp()
    {
        resetAll();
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
                refreshArenaPresence();
                refreshCachedEquipmentAndInventoryItems();
                scanScene();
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
        resetAll();
        clientThread.invokeLater(() -> {
            bankInterface.destroy();
            geInterface.destroy();
        });
    }

    private void resetAll()
    {
        inWhispererArena = false;
        oddFigureNpc = null;
        entrailsLocation = null;
        lastKillDuration = null;
        cachedEquippedWeaponName = null;
        cachedInventoryRangedItemIds.clear();
        cachedInventoryMagicItemIds.clear();
        resetFightOnly();
    }

    private void resetFightOnly()
    {
        inActiveFight = false;
        whispererNpc = null;
        observedAwakenedSignal = false;
        variant = config != null && config.forceAwakenedMode()
                ? WhispererVariant.AWAKENED
                : WhispererVariant.NORMAL;
        phase = WhispererPhase.IDLE;
        estimatedHp = -1;
        enraged = false;
        hitZeroHp = false;
        specialsCompleted = 0;
        sanityPercent = 100;
        insane = false;
        specialTicksRemaining = 0;
        playerBoundTicks = 0;
        distanceToBoss = Integer.MAX_VALUE;
        playerInMeleeRange = false;
        playerInTentacleDanger = false;
        playerBehindSafePillar = false;

        trackedProjectiles.clear();
        lastProjectilePrayer = null;
        tentacleNpcs.clear();
        tentacleDangerTiles.clear();
        tentacleDodgeTiles.clear();
        tentacleAnchorTile = null;

        clearSeeds();
        clearPillars();
        clearSouls();
        bindSkipSafeTiles.clear();

        expectedActiveOverhead = null;
        prayerDebouncer.reset();
        projectileTracker.clear();
        fightStartInstant = null;
    }

    private void clearSeeds()
    {
        memorizedLightSeeds.clear();
        memorizedDarkSeeds.clear();
        realWorldSeeds.clear();
        orderedSeedRoute = Collections.emptyList();
        seedsMemorized = false;
    }

    private void clearPillars()
    {
        pillarStates.clear();
        orderedPillars = Collections.emptyList();
        pillarsMemorized = false;
        screechWavesFired = 0;
        lastScreechWaveTick = -100;
    }

    private void clearSouls()
    {
        trackedSouls.clear();
        venatorEndpoints.clear();
        soulsSawClear = false;
    }

    // =========================================================================
    // Lifecycle & Arena Presence
    // =========================================================================

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
        {
            resetAll();
        }
        else if (event.getGameState() == GameState.LOADING)
        {
            trackedProjectiles.clear();
            prayerDebouncer.reset();
            projectileTracker.clear();
            tentacleNpcs.clear();
            tentacleDangerTiles.clear();
            tentacleDodgeTiles.clear();
        }
    }

    private void refreshArenaPresence()
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            inWhispererArena = false;
            return;
        }

        WorldPoint template = toTemplateWorldPoint(local.getLocalLocation());
        boolean inCathedral = WhispererArenaSolver.isInCathedralZone(template);
        boolean hasBossInScene = whispererNpc != null || oddFigureNpc != null;
        inWhispererArena = inCathedral || hasBossInScene;

        if (inWhispererArena)
        {
            updateBlackstoneStatus();
            updateSanityAndRealmVarbits();
        }
    }

    private void updateBlackstoneStatus()
    {
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null)
        {
            hasBlackstoneFragment = false;
            return;
        }
        boolean found = false;
        for (Item item : inv.getItems())
        {
            if (item != null && BLACKSTONE_FRAGMENT_IDS.contains(item.getId()))
            {
                found = true;
                break;
            }
        }
        hasBlackstoneFragment = found;
    }

    private void updateSanityAndRealmVarbits()
    {
        int sanityVarbit = client.getVarbitValue(VarbitID.SANITY);
        if (sanityVarbit >= 0 && sanityVarbit <= 100 && (inActiveFight || sanityVarbit > 0))
        {
            sanityPercent = sanityVarbit;
        }
        else
        {
            Widget sanityWidget = client.getWidget(InterfaceID.Sanity.SANITY_PERCENTAGE);
            if (sanityWidget != null && !sanityWidget.isHidden() && sanityWidget.getText() != null)
            {
                String digits = sanityWidget.getText().replaceAll("[^0-9]", "");
                if (!digits.isEmpty())
                {
                    try
                    {
                        sanityPercent = Math.max(0, Math.min(100, Integer.parseInt(digits)));
                    }
                    catch (NumberFormatException ignored)
                    {
                    }
                }
            }
        }

        if (inActiveFight && sanityPercent <= 0)
        {
            insane = true;
        }
        else if (sanityPercent > 0)
        {
            insane = false;
        }

        boolean varbitShadow = client.getVarbitValue(VarbitID.DT2_LASSAR_IN_SHADOW_REALM) == 1
                || client.getVarbitValue(VarbitID.SHADOW_REALM_VISIBILITY) > 0;
        boolean entityShadow = false;
        if (!memorizedLightSeeds.isEmpty() || !memorizedDarkSeeds.isEmpty())
        {
            // Check if shadow-realm seed objects are actively visible
            entityShadow = hasAnySeedVariantInScene(ObjectID1.WHISPERER_SEED_REGULAR_REALM_WEAK)
                    || hasAnySeedVariantInScene(ObjectID1.WHISPERER_SEED_SHADOW_REALM_WEAK);
        }
        inShadowRealm = varbitShadow || entityShadow || phase == WhispererPhase.ENRAGE;

        int allowSwitch = client.getVarbitValue(VarbitID.WHISPERER_ALLOWED_TO_SWITCH_REALMS);
        canSwitchRealms = allowSwitch != 0 || phase.isSpecial();
    }

    private boolean hasAnySeedVariantInScene(int targetObjId)
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null || wv.getScene() == null)
        {
            return false;
        }
        Tile[][] tiles = wv.getScene().getTiles()[wv.getPlane()];
        if (tiles == null)
        {
            return false;
        }
        for (int x = 0; x < Constants.SCENE_SIZE; x++)
        {
            for (int y = 0; y < Constants.SCENE_SIZE; y++)
            {
                Tile tile = tiles[x][y];
                if (tile == null)
                {
                    continue;
                }
                GroundObject groundObj = tile.getGroundObject();
                if (groundObj != null && groundObj.getId() == targetObjId)
                {
                    return true;
                }
                if (tile.getGameObjects() != null)
                {
                    for (GameObject obj : tile.getGameObjects())
                    {
                        if (obj != null && obj.getId() == targetObjId)
                        {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private void scanScene()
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
            handleNpcAppeared(npc);
        }
        scanSeedObjectsInScene();
        scanEntrailsObjectsInScene();
    }

    // =========================================================================
    // NPC, Animation & Overhead Events
    // =========================================================================

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        handleNpcAppeared(event.getNpc());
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
        if (ACTIVE_WHISPERER_IDS.contains(id))
        {
            whispererNpc = npc;
            oddFigureNpc = null;
            activateFightIfNeeded(id);

            if (id == NpcID.WHISPERER_MELEE || id == NpcID.WHISPERER_MELEE_QUEST)
            {
                if (!enraged && phase != WhispererPhase.POST_SPECIAL_BIND)
                {
                    enterPostSpecialBindPhase();
                }
            }
        }
        else if (id == NpcID.WHISPERER_SPAWN || id == NpcID.WHISPERER_CUTSCENE)
        {
            oddFigureNpc = npc;
        }
        else if (SCREECH_PILLAR_NPC_IDS.contains(id))
        {
            updatePillarFromNpc(npc);
        }
        else if (LOST_SOUL_NPC_IDS.contains(id))
        {
            updateSoulFromNpc(npc);
        }
    }

    private void handleNpcAppeared(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (ACTIVE_WHISPERER_IDS.contains(id))
        {
            whispererNpc = npc;
            oddFigureNpc = null;
            inWhispererArena = true;
            activateFightIfNeeded(id);
        }
        else if (id == NpcID.WHISPERER_SPAWN || id == NpcID.WHISPERER_CUTSCENE)
        {
            oddFigureNpc = npc;
            inWhispererArena = true;
        }
        else if (id == NpcID.WHISPERER_TENTACLE)
        {
            if (!tentacleNpcs.contains(npc))
            {
                tentacleNpcs.add(npc);
                if (tentacleAnchorTile == null && client.getLocalPlayer() != null)
                {
                    tentacleAnchorTile = toTemplateWorldPoint(client.getLocalPlayer().getLocalLocation());
                }
            }
        }
        else if (SCREECH_PILLAR_NPC_IDS.contains(id))
        {
            if (phase != WhispererPhase.SCREECH)
            {
                enterScreechPhase();
            }
            updatePillarFromNpc(npc);
        }
        else if (LOST_SOUL_NPC_IDS.contains(id))
        {
            if (phase != WhispererPhase.SOUL_SIPHON)
            {
                enterSoulSiphonPhase();
            }
            updateSoulFromNpc(npc);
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
        if (npc == oddFigureNpc)
        {
            oddFigureNpc = null;
        }
        else if (npc == whispererNpc)
        {
            whispererNpc = null;
            if (inActiveFight)
            {
                onWhispererDefeated();
            }
        }
        else if (npc.getId() == NpcID.WHISPERER_TENTACLE)
        {
            tentacleNpcs.remove(npc);
            if (tentacleNpcs.isEmpty())
            {
                tentacleAnchorTile = null;
                tentacleDangerTiles.clear();
                tentacleDodgeTiles.clear();
            }
        }
        else if (LOST_SOUL_NPC_IDS.contains(npc.getId()))
        {
            trackedSouls.remove(npc);
            if (trackedSouls.isEmpty() && phase == WhispererPhase.SOUL_SIPHON && !soulsSawClear)
            {
                soulsSawClear = true;
                triggerMechanicSoundAlert();
            }
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (event.getActor() != whispererNpc || whispererNpc == null)
        {
            return;
        }
        int anim = whispererNpc.getAnimation();
        if (anim == -1)
        {
            return;
        }

        activateFightIfNeeded(whispererNpc.getId());

        if (RANGED_VOLLEY_ANIMS.contains(anim))
        {
            lastProjectilePrayer = Prayer.PROTECT_FROM_MISSILES;
            handleVolleyTransition();
        }
        else if (MAGIC_VOLLEY_ANIMS.contains(anim))
        {
            lastProjectilePrayer = Prayer.PROTECT_FROM_MAGIC;
            handleVolleyTransition();
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_TELEPORT_SUMMON_LEECHES_01
                || anim == AnimationID.NPC_WHISPERER_01_SUMMON_LEECHES_01)
        {
            enterCorruptedSeedsPhase();
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_ATTACK_SCREECH_01_START
                || anim == AnimationID.NPC_WHISPERER_01_ATTACK_SCREECH_01_IDLE)
        {
            if (phase != WhispererPhase.SCREECH)
            {
                enterScreechPhase();
            }
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_ATTACK_SCREECH_01_END)
        {
            recordScreechWaveFired();
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_TELEPORT_SUMMON_SOULS_01_START
                || anim == AnimationID.NPC_WHISPERER_01_TELEPORT_SUMMON_SOULS_01_IDLE)
        {
            if (phase != WhispererPhase.SOUL_SIPHON)
            {
                enterSoulSiphonPhase();
            }
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_TELEPORT_SUMMON_SOULS_01_END
                || anim == AnimationID.NPC_WHISPERER_01_TELEPORT_SUMMON_SOULS_01_ATTACK)
        {
            if (phase == WhispererPhase.SOUL_SIPHON)
            {
                clearSouls();
                phase = enraged ? WhispererPhase.ENRAGE : WhispererPhase.VOLLEY;
            }
        }
        else if (anim == AnimationID.NPC_WHISPERER_01_DEATH_01
                || anim == AnimationID.NPC_WHISPERER_01_DEATH_02)
        {
            if (enraged)
            {
                onWhispererDefeated();
            }
            else
            {
                hitZeroHp = true;
            }
        }
    }

    private void handleVolleyTransition()
    {
        if (phase.isSpecial() || phase == WhispererPhase.POST_SPECIAL_BIND)
        {
            clearSeeds();
            clearPillars();
            clearSouls();
            specialTicksRemaining = 0;
            playerBoundTicks = 0;
            bindSkipSafeTiles.clear();
            phase = enraged ? WhispererPhase.ENRAGE : WhispererPhase.VOLLEY;
        }
        else if (phase == WhispererPhase.IDLE)
        {
            phase = WhispererPhase.VOLLEY;
        }
    }

    @Subscribe
    public void onOverheadTextChanged(OverheadTextChanged event)
    {
        if (!(event.getActor() instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) event.getActor();
        if (LOST_SOUL_NPC_IDS.contains(npc.getId()))
        {
            updateSoulFromNpc(npc, event.getOverheadText());
        }
    }

    // =========================================================================
    // Projectiles, Graphics & Objects
    // =========================================================================

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        Projectile p = event.getProjectile();
        if (p == null || !inWhispererArena)
        {
            return;
        }

        int id = p.getId();
        if (id == SpotanimID.WHISPERER_ENTANGLE_TRAVEL)
        {
            if (!enraged && phase != WhispererPhase.POST_SPECIAL_BIND)
            {
                enterPostSpecialBindPhase();
            }
            return;
        }

        if (id == SpotanimID.WHISPERER_SCREECH_PROJ)
        {
            if (phase == WhispererPhase.SCREECH)
            {
                recordScreechWaveFired();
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

        if (whispererNpc != null)
        {
            activateFightIfNeeded(whispererNpc.getId());
        }

        if (!projectileTracker.markHandledIfNew(p))
        {
            return;
        }

        for (TrackedProjectile existing : trackedProjectiles)
        {
            if (existing.getProjectile() == p)
            {
                return;
            }
        }

        if (totalTicks != currentVolleyTick)
        {
            currentVolleyTick = totalTicks;
            projectilesInCurrentVolley = 0;
        }
        projectilesInCurrentVolley++;
        if (projectilesInCurrentVolley > 3 && variant != WhispererVariant.QUEST)
        {
            observedAwakenedSignal = true;
            updateEffectiveVariant();
        }

        trackedProjectiles.add(new TrackedProjectile(p, required, totalTicks, projectileSequenceCounter++));
        lastProjectilePrayer = required;
        handleAutoOverheadPrayer();
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        if (client == null || !inActiveFight || event.getActor() != client.getLocalPlayer())
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }

        if (local.hasSpotAnim(SpotanimID.WHISPERER_ENTANGLE_IMPACT))
        {
            if (phase != WhispererPhase.POST_SPECIAL_BIND)
            {
                enterPostSpecialBindPhase();
            }
            playerBoundTicks = BIND_DURATION_TICKS;
        }

        if (local.hasSpotAnim(SpotanimID.WHISPERER_MAGIC_IMPACT) && !trackedProjectiles.isEmpty())
        {
            TrackedProjectile front = getFrontTrackedProjectile();
            if (front != null && front.getRequiredPrayer() == Prayer.PROTECT_FROM_MAGIC
                    && front.getProjectile() != null && front.getProjectile().getRemainingCycles() <= 15)
            {
                trackedProjectiles.remove(front);
                handleAutoOverheadPrayer();
            }
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject obj = event.getGraphicsObject();
        if (obj == null || !inWhispererArena)
        {
            return;
        }
        int id = obj.getId();
        if (SEED_SQUASH_OR_VANISH_SPOTANIMS.contains(id))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getLocation());
            if (template != null)
            {
                memorizedLightSeeds.remove(template);
                memorizedDarkSeeds.remove(template);
                realWorldSeeds.remove(template);
            }
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        handleSeedOrEntrailsObjectSpawn(event.getGameObject() != null ? event.getGameObject().getId() : -1,
                event.getGameObject() != null ? event.getGameObject().getWorldLocation() : null);
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        handleSeedOrEntrailsObjectSpawn(event.getGroundObject() != null ? event.getGroundObject().getId() : -1,
                event.getGroundObject() != null ? event.getGroundObject().getWorldLocation() : null);
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        if (event.getGameObject() != null && MEDALLION_ENTRAILS_OBJECT_IDS.contains(event.getGameObject().getId()))
        {
            entrailsLocation = null;
        }
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        if (event.getGroundObject() != null && MEDALLION_ENTRAILS_OBJECT_IDS.contains(event.getGroundObject().getId()))
        {
            entrailsLocation = null;
        }
    }

    private void handleSeedOrEntrailsObjectSpawn(int id, WorldPoint worldLoc)
    {
        if (!inWhispererArena || worldLoc == null)
        {
            return;
        }
        if (MEDALLION_ENTRAILS_OBJECT_IDS.contains(id))
        {
            entrailsLocation = toTemplateWorldPoint(worldLoc);
            return;
        }

        CorruptedSeedType type = classifyCorruptedSeedObject(id);
        if (type == null)
        {
            return;
        }
        if (phase != WhispererPhase.CORRUPTED_SEEDS)
        {
            enterCorruptedSeedsPhase();
        }
        WorldPoint template = toTemplateWorldPoint(worldLoc);
        if (template == null)
        {
            return;
        }
        recordCorruptedSeedTile(template, type);
    }

    private void recordCorruptedSeedTile(WorldPoint template, CorruptedSeedType type)
    {
        if (type == CorruptedSeedType.LIGHT_GREEN)
        {
            memorizedLightSeeds.add(template);
            memorizedDarkSeeds.remove(template);
            realWorldSeeds.remove(template);
            seedsMemorized = true;
        }
        else if (type == CorruptedSeedType.DARK_GREEN)
        {
            memorizedDarkSeeds.add(template);
            memorizedLightSeeds.remove(template);
            realWorldSeeds.remove(template);
        }
        else
        {
            if (!memorizedLightSeeds.contains(template) && !memorizedDarkSeeds.contains(template))
            {
                realWorldSeeds.add(template);
            }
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
        if (clean.contains("awakener's orb") || clean.contains("awakened") || clean.contains("more powerful"))
        {
            observedAwakenedSignal = true;
            updateEffectiveVariant();
        }
        else if (clean.contains("consume your mind"))
        {
            insane = true;
            sanityPercent = 0;
            triggerMechanicSoundAlert();
        }
        else if (clean.contains("binds you") || clean.contains("you have been bound"))
        {
            if (phase != WhispererPhase.POST_SPECIAL_BIND)
            {
                enterPostSpecialBindPhase();
            }
            playerBoundTicks = BIND_DURATION_TICKS;
        }
    }

    // =========================================================================
    // Phase Transitions & 1-Tick Memory Solvers
    // =========================================================================

    private void activateFightIfNeeded(int npcId)
    {
        if (!inActiveFight)
        {
            inActiveFight = true;
            postKillPrayerReminder = false;
            entrailsLocation = null;
            fightStartInstant = Instant.now();
            phase = WhispererPhase.VOLLEY;
            specialsCompleted = 0;
            enraged = false;
            hitZeroHp = false;
        }
        variant = WhispererVariant.resolveEffectiveVariant(
                npcId,
                config != null && config.forceAwakenedMode(),
                observedAwakenedSignal
        );
    }

    private void updateEffectiveVariant()
    {
        int id = whispererNpc != null ? whispererNpc.getId() : NpcID.WHISPERER;
        variant = WhispererVariant.resolveEffectiveVariant(
                id,
                config != null && config.forceAwakenedMode(),
                observedAwakenedSignal
        );
    }

    private void enterCorruptedSeedsPhase()
    {
        if (phase != WhispererPhase.CORRUPTED_SEEDS)
        {
            specialsCompleted++;
            if (specialsCompleted >= 4 && variant != WhispererVariant.QUEST)
            {
                observedAwakenedSignal = true;
                updateEffectiveVariant();
            }
            clearPillars();
            clearSouls();
            clearSeeds();
            phase = WhispererPhase.CORRUPTED_SEEDS;
            specialTicksRemaining = variant.getSeedsTicks();
            playerBoundTicks = 0;
            triggerMechanicSoundAlert();
        }
    }

    private void enterScreechPhase()
    {
        if (phase != WhispererPhase.SCREECH)
        {
            specialsCompleted++;
            if (specialsCompleted >= 4 && variant != WhispererVariant.QUEST)
            {
                observedAwakenedSignal = true;
                updateEffectiveVariant();
            }
            clearSeeds();
            clearSouls();
            clearPillars();
            phase = WhispererPhase.SCREECH;
            specialTicksRemaining = 0;
            playerBoundTicks = 0;
            triggerMechanicSoundAlert();
        }
    }

    private void enterSoulSiphonPhase()
    {
        if (phase != WhispererPhase.SOUL_SIPHON)
        {
            specialsCompleted++;
            if (specialsCompleted >= 4 && variant != WhispererVariant.QUEST)
            {
                observedAwakenedSignal = true;
                updateEffectiveVariant();
            }
            clearSeeds();
            clearPillars();
            clearSouls();
            phase = WhispererPhase.SOUL_SIPHON;
            specialTicksRemaining = variant.getSoulsTicks();
            playerBoundTicks = 0;
            triggerMechanicSoundAlert();
        }
    }

    private void enterPostSpecialBindPhase()
    {
        clearSeeds();
        clearPillars();
        clearSouls();
        specialTicksRemaining = 0;
        phase = WhispererPhase.POST_SPECIAL_BIND;
    }

    private void recordScreechWaveFired()
    {
        if (totalTicks - lastScreechWaveTick < 3)
        {
            return;
        }
        lastScreechWaveTick = totalTicks;
        screechWavesFired++;
        if (screechWavesFired > 3 && variant != WhispererVariant.QUEST)
        {
            observedAwakenedSignal = true;
            updateEffectiveVariant();
        }

        WorldPoint playerTemplate = getPlayerTemplateTile();
        Map<WorldPoint, WhispererArenaSolver.PillarState> updated = new LinkedHashMap<>();
        for (WhispererArenaSolver.PillarState p : pillarStates.values())
        {
            if (playerTemplate != null && WhispererArenaSolver.isBehindPillar(playerTemplate, p.getSwTile()))
            {
                // Player-shielded pillar is automatically destroyed
                continue;
            }
            int nextHp = p.getEstimatedHp() - 20;
            if (nextHp >= 20)
            {
                updated.put(p.getSwTile(), new WhispererArenaSolver.PillarState(p.getSwTile(), nextHp, p.isKnownHp()));
            }
        }
        pillarStates.clear();
        pillarStates.putAll(updated);

        if (screechWavesFired >= variant.getScreechWaves())
        {
            clearPillars();
            phase = WhispererPhase.POST_SPECIAL_BIND;
        }
    }

    private void onWhispererDefeated()
    {
        if (fightStartInstant != null)
        {
            lastKillDuration = Duration.between(fightStartInstant, Instant.now());
        }
        if (isAnyCombatPrayerActive() && config != null && config.autoDisablePrayersOnKill())
        {
            handlePostKillPrayerDisable();
        }
        else if (isAnyCombatPrayerActive())
        {
            postKillPrayerReminder = true;
        }
        resetFightOnly();
        scanEntrailsObjectsInScene();
    }

    // =========================================================================
    // Tick Updates
    // =========================================================================

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight || trackedProjectiles.isEmpty())
        {
            return;
        }
        if (pruneExpiredProjectiles())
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
        refreshArenaPresence();

        if (!inWhispererArena)
        {
            if (inActiveFight)
            {
                resetFightOnly();
            }
            return;
        }

        syncExpectedActiveOverhead();
        refreshBossState();
        projectileTracker.pruneExpired();
        pruneExpiredProjectiles();

        if (specialTicksRemaining > 0 && phase.isSpecial())
        {
            specialTicksRemaining--;
        }
        if (playerBoundTicks > 0)
        {
            playerBoundTicks--;
        }

        refreshSceneMechanics();

        if (inActiveFight)
        {
            refreshCachedEquipmentAndInventoryItems();
            handleAutoPrayers();
            handleAutoThrall();
            checkLowPrayerAlert();
            checkLowSanityAlert();
        }
    }

    private void refreshBossState()
    {
        if (whispererNpc == null)
        {
            for (NPC npc : client.getTopLevelWorldView().npcs())
            {
                if (npc != null && ACTIVE_WHISPERER_IDS.contains(npc.getId()))
                {
                    whispererNpc = npc;
                    activateFightIfNeeded(npc.getId());
                    break;
                }
            }
        }
        if (whispererNpc == null)
        {
            return;
        }

        updateEffectiveVariant();
        int ratio = whispererNpc.getHealthRatio();
        int scale = whispererNpc.getHealthScale();
        if (ratio >= 0 && scale > 0)
        {
            estimatedHp = variant.estimateHp(ratio, scale);
            if (estimatedHp == 0)
            {
                hitZeroHp = true;
            }
            else if (!enraged && hitZeroHp && estimatedHp > 0 && inShadowRealm && !canSwitchRealms)
            {
                enterEnragePhase();
            }
        }

        // Fallback Enrage detection if player entered forced Shadow Realm after 3 specials without seeing 0 HP tick
        if (!enraged && specialsCompleted >= 3 && inShadowRealm && !canSwitchRealms && !phase.isSpecial()
                && client.getVarbitValue(VarbitID.DT2_LASSAR_IN_SHADOW_REALM) == 1)
        {
            enterEnragePhase();
        }
    }

    private void enterEnragePhase()
    {
        enraged = true;
        hitZeroHp = false;
        clearSeeds();
        clearPillars();
        clearSouls();
        specialTicksRemaining = 0;
        playerBoundTicks = 0;
        bindSkipSafeTiles.clear();
        phase = WhispererPhase.ENRAGE;
        lastProjectilePrayer = variant.isEnrageStartsMagic()
                ? Prayer.PROTECT_FROM_MAGIC
                : Prayer.PROTECT_FROM_MISSILES;
        triggerMechanicSoundAlert();
    }

    private void refreshSceneMechanics()
    {
        WorldPoint playerTemplate = getPlayerTemplateTile();
        WorldPoint bossSw = whispererNpc != null ? toTemplateWorldPoint(whispererNpc.getWorldLocation()) : null;
        int bossSize = getBossSize();

        if (playerTemplate != null && bossSw != null)
        {
            distanceToBoss = WhispererArenaSolver.chebyshevDistanceToBoss(playerTemplate, bossSw, bossSize);
            playerInMeleeRange = WhispererArenaSolver.isInMeleeRange(playerTemplate, bossSw, bossSize);
        }
        else
        {
            distanceToBoss = Integer.MAX_VALUE;
            playerInMeleeRange = false;
        }

        Set<WorldPoint> walkable = buildWalkableArenaTiles();

        // Tentacles
        tentacleNpcs.removeIf(npc -> npc == null || npc.isDead());
        tentacleDangerTiles.clear();
        tentacleDodgeTiles.clear();
        if (!tentacleNpcs.isEmpty())
        {
            if (tentacleAnchorTile == null)
            {
                tentacleAnchorTile = playerTemplate;
            }
            List<WorldPoint> centers = new ArrayList<>(tentacleNpcs.size());
            for (NPC t : tentacleNpcs)
            {
                WorldPoint sw = toTemplateWorldPoint(t.getWorldLocation());
                if (sw != null)
                {
                    centers.add(new WorldPoint(sw.getX() + 1, sw.getY() + 1, sw.getPlane()));
                }
            }
            tentacleDangerTiles.addAll(WhispererArenaSolver.computeTentacleDangerTiles(tentacleAnchorTile, centers));
            playerInTentacleDanger = playerTemplate != null && tentacleDangerTiles.contains(playerTemplate);
            if (playerTemplate != null)
            {
                tentacleDodgeTiles.addAll(WhispererArenaSolver.findTentacleDodgeTiles(
                        playerTemplate,
                        bossSw,
                        bossSize,
                        tentacleDangerTiles,
                        walkable,
                        2
                ));
            }
        }
        else
        {
            tentacleAnchorTile = null;
            playerInTentacleDanger = false;
        }

        // Corrupted Seeds
        if (phase == WhispererPhase.CORRUPTED_SEEDS)
        {
            scanSeedObjectsInScene();
            orderedSeedRoute = WhispererArenaSolver.orderSeedsByNearest(playerTemplate, memorizedLightSeeds);
            if (seedsMemorized && memorizedLightSeeds.isEmpty() && realWorldSeeds.isEmpty())
            {
                clearSeeds();
                phase = WhispererPhase.POST_SPECIAL_BIND;
            }
        }

        // Screech Pillars
        if (phase == WhispererPhase.SCREECH)
        {
            refreshPillarsFromScene(playerTemplate);
        }
        else
        {
            playerBehindSafePillar = false;
        }

        // Lost Souls
        if (phase == WhispererPhase.SOUL_SIPHON)
        {
            refreshSoulsFromScene();
        }

        // Bind skip tiles
        bindSkipSafeTiles.clear();
        if (phase == WhispererPhase.POST_SPECIAL_BIND && playerTemplate != null && bossSw != null)
        {
            bindSkipSafeTiles.addAll(WhispererArenaSolver.findBindSkipSafeTiles(
                    playerTemplate,
                    bossSw,
                    bossSize,
                    walkable,
                    4
            ));
        }

        // Entrails check outside active fight
        if (!inActiveFight && entrailsLocation == null)
        {
            scanEntrailsObjectsInScene();
        }
    }

    private void scanSeedObjectsInScene()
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

        Set<WorldPoint> tilesWithAnySeed = new LinkedHashSet<>();
        for (int x = 0; x < Constants.SCENE_SIZE; x++)
        {
            for (int y = 0; y < Constants.SCENE_SIZE; y++)
            {
                Tile tile = tiles[x][y];
                if (tile == null)
                {
                    continue;
                }
                GroundObject groundObj = tile.getGroundObject();
                if (groundObj != null)
                {
                    CorruptedSeedType type = classifyCorruptedSeedObject(groundObj.getId());
                    if (type != null)
                    {
                        WorldPoint wp = toTemplateWorldPoint(groundObj.getWorldLocation());
                        if (wp != null)
                        {
                            tilesWithAnySeed.add(wp);
                            recordCorruptedSeedTile(wp, type);
                        }
                    }
                }
                if (tile.getGameObjects() != null)
                {
                    for (GameObject obj : tile.getGameObjects())
                    {
                        if (obj == null)
                        {
                            continue;
                        }
                        CorruptedSeedType type = classifyCorruptedSeedObject(obj.getId());
                        if (type != null)
                        {
                            WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
                            if (wp != null)
                            {
                                tilesWithAnySeed.add(wp);
                                recordCorruptedSeedTile(wp, type);
                            }
                        }
                    }
                }
            }
        }

        if (!tilesWithAnySeed.isEmpty())
        {
            memorizedLightSeeds.retainAll(tilesWithAnySeed);
            memorizedDarkSeeds.retainAll(tilesWithAnySeed);
            realWorldSeeds.retainAll(tilesWithAnySeed);
        }
        else if (phase == WhispererPhase.CORRUPTED_SEEDS && seedsMemorized)
        {
            clearSeeds();
        }
    }

    private void scanEntrailsObjectsInScene()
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
                    if (obj != null && MEDALLION_ENTRAILS_OBJECT_IDS.contains(obj.getId()))
                    {
                        entrailsLocation = toTemplateWorldPoint(obj.getWorldLocation());
                        return;
                    }
                }
            }
        }
    }

    private void updatePillarFromNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        WorldPoint sw = toTemplateWorldPoint(npc.getWorldLocation());
        if (sw == null)
        {
            return;
        }
        int quantized = WhispererArenaSolver.quantizePillarHp(
                npc.getHealthRatio(),
                npc.getHealthScale(),
                variant.getMaxPillarHp()
        );
        WhispererArenaSolver.PillarState prev = pillarStates.get(sw);
        if (quantized >= 20)
        {
            pillarStates.put(sw, new WhispererArenaSolver.PillarState(sw, quantized, true));
        }
        else if (prev == null)
        {
            pillarStates.put(sw, new WhispererArenaSolver.PillarState(sw, 20, false));
        }
    }

    private void refreshPillarsFromScene(WorldPoint playerTemplate)
    {
        Set<WorldPoint> presentSwTiles = new LinkedHashSet<>();
        for (NPC npc : client.getTopLevelWorldView().npcs())
        {
            if (npc != null && !npc.isDead() && SCREECH_PILLAR_NPC_IDS.contains(npc.getId()))
            {
                WorldPoint sw = toTemplateWorldPoint(npc.getWorldLocation());
                if (sw != null)
                {
                    presentSwTiles.add(sw);
                    updatePillarFromNpc(npc);
                }
            }
        }

        if (!presentSwTiles.isEmpty())
        {
            pillarStates.keySet().retainAll(presentSwTiles);
        }

        int knownCount = 0;
        boolean sawHighTier = false;
        for (WhispererArenaSolver.PillarState p : pillarStates.values())
        {
            if (p.isKnownHp())
            {
                knownCount++;
                if (p.getEstimatedHp() >= 60)
                {
                    sawHighTier = true;
                }
            }
        }
        if (knownCount > 0 && (knownCount >= pillarStates.size() || sawHighTier))
        {
            pillarsMemorized = true;
        }

        int remainingWaves = Math.max(1, variant.getScreechWaves() - screechWavesFired);
        orderedPillars = WhispererArenaSolver.orderPillarsForScreech(
                pillarStates.values(),
                remainingWaves,
                playerTemplate
        );
        playerBehindSafePillar = WhispererArenaSolver.isBehindAnyPillar(playerTemplate, pillarStates.values());
    }

    private void updateSoulFromNpc(NPC npc)
    {
        updateSoulFromNpc(npc, npc != null ? npc.getOverheadText() : null);
    }

    private void updateSoulFromNpc(NPC npc, String overheadText)
    {
        if (npc == null)
        {
            return;
        }
        WorldPoint tile = toTemplateWorldPoint(npc.getWorldLocation());
        WhispererPhase.SoulType parsed = WhispererPhase.SoulType.fromOverheadText(overheadText);
        TrackedSoul existing = trackedSouls.get(npc);
        if (existing != null)
        {
            if (parsed != WhispererPhase.SoulType.UNKNOWN)
            {
                existing.soulType = parsed;
            }
            if (tile != null)
            {
                existing.templateTile = tile;
            }
        }
        else
        {
            trackedSouls.put(npc, new TrackedSoul(npc, parsed, tile));
        }

        if (trackedSouls.size() > 12 && variant != WhispererVariant.QUEST)
        {
            observedAwakenedSignal = true;
            updateEffectiveVariant();
        }
    }

    private void refreshSoulsFromScene()
    {
        Iterator<Map.Entry<NPC, TrackedSoul>> it = trackedSouls.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<NPC, TrackedSoul> entry = it.next();
            NPC npc = entry.getKey();
            if (npc == null || npc.isDead())
            {
                it.remove();
                continue;
            }
            updateSoulFromNpc(npc, npc.getOverheadText());
        }

        for (NPC npc : client.getTopLevelWorldView().npcs())
        {
            if (npc != null && !npc.isDead() && LOST_SOUL_NPC_IDS.contains(npc.getId()))
            {
                updateSoulFromNpc(npc);
            }
        }

        List<WorldPoint> soulTiles = new ArrayList<>(trackedSouls.size());
        for (TrackedSoul soul : trackedSouls.values())
        {
            if (soul.getTemplateTile() != null)
            {
                soulTiles.add(soul.getTemplateTile());
            }
        }
        venatorEndpoints.clear();
        venatorEndpoints.addAll(WhispererArenaSolver.findVenatorRicochetEndpoints(soulTiles));
    }

    // =========================================================================
    // Realm Guidance & Pure Classifications
    // =========================================================================

    public WhispererPhase.RealmAction getRecommendedRealmAction()
    {
        if (!inActiveFight || enraged)
        {
            return WhispererPhase.RealmAction.NONE;
        }
        if (phase == WhispererPhase.CORRUPTED_SEEDS)
        {
            if (!inShadowRealm && !seedsMemorized)
            {
                return WhispererPhase.RealmAction.ENTER_SHADOW_REALM;
            }
            if (inShadowRealm && seedsMemorized)
            {
                return WhispererPhase.RealmAction.EXIT_SHADOW_REALM;
            }
        }
        else if (phase == WhispererPhase.SCREECH)
        {
            if (!inShadowRealm && !pillarsMemorized)
            {
                return WhispererPhase.RealmAction.ENTER_SHADOW_REALM;
            }
            if (inShadowRealm && pillarsMemorized)
            {
                return WhispererPhase.RealmAction.EXIT_SHADOW_REALM;
            }
        }
        else if (phase == WhispererPhase.SOUL_SIPHON)
        {
            if (!inShadowRealm && !trackedSouls.isEmpty())
            {
                return WhispererPhase.RealmAction.ENTER_SHADOW_REALM;
            }
            if (inShadowRealm && trackedSouls.isEmpty() && soulsSawClear)
            {
                return WhispererPhase.RealmAction.EXIT_SHADOW_REALM;
            }
        }
        else if (inShadowRealm && canSwitchRealms)
        {
            return WhispererPhase.RealmAction.EXIT_SHADOW_REALM;
        }
        return WhispererPhase.RealmAction.NONE;
    }

    /**
     * Pure helper: classifies a Corrupted Seed object ID into Light Green (step), Dark Green (avoid),
     * or Real World (unrevealed).
     */
    public static CorruptedSeedType classifyCorruptedSeedObject(int objectId)
    {
        if (objectId == ObjectID1.WHISPERER_SEED_REGULAR_REALM_WEAK)
        {
            return CorruptedSeedType.LIGHT_GREEN;
        }
        if (objectId == ObjectID1.WHISPERER_SEED_SHADOW_REALM_WEAK)
        {
            return CorruptedSeedType.DARK_GREEN;
        }
        if (objectId == ObjectID1.WHISPERER_SEED_SHADOW_REALM_DANGER)
        {
            return CorruptedSeedType.REAL_WORLD;
        }
        return null;
    }

    // =========================================================================
    // Projectile Queue & Overhead Prayer Resolution
    // =========================================================================

    private boolean pruneExpiredProjectiles()
    {
        int beforeSize = trackedProjectiles.size();
        Prayer previousFront = beforeSize > 0 ? getFrontTrackedProjectilePrayer() : null;
        trackedProjectiles.removeIf(p -> p.getProjectile() == null || p.getProjectile().getRemainingCycles() <= 0);
        Prayer nextFront = !trackedProjectiles.isEmpty() ? getFrontTrackedProjectilePrayer() : null;
        return trackedProjectiles.size() != beforeSize && previousFront != nextFront;
    }

    private TrackedProjectile getFrontTrackedProjectile()
    {
        TrackedProjectile best = null;
        for (TrackedProjectile p : trackedProjectiles)
        {
            if (p.getProjectile() == null || p.getProjectile().getRemainingCycles() <= 0)
            {
                continue;
            }
            if (best == null
                    || p.getProjectile().getRemainingCycles() < best.getProjectile().getRemainingCycles()
                    || (p.getProjectile().getRemainingCycles() == best.getProjectile().getRemainingCycles()
                    && p.getSpawnOrder() < best.getSpawnOrder()))
            {
                best = p;
            }
        }
        return best;
    }

    private Prayer getFrontTrackedProjectilePrayer()
    {
        TrackedProjectile front = getFrontTrackedProjectile();
        return front != null ? front.getRequiredPrayer() : null;
    }

    public List<IncomingProjectileThreat> getOrderedIncomingProjectiles()
    {
        List<IncomingProjectileThreat> threats = new ArrayList<>(trackedProjectiles.size());
        for (TrackedProjectile p : trackedProjectiles)
        {
            if (p.getProjectile() != null && p.getProjectile().getRemainingCycles() > 0)
            {
                threats.add(new IncomingProjectileThreat(
                        p.getRequiredPrayer(),
                        p.getProjectile().getRemainingCycles(),
                        p.getSpawnOrder()
                ));
            }
        }
        return getOrderedIncomingProjectiles(threats);
    }

    public Prayer getRequiredOverheadPrayer()
    {
        return resolveRequiredOverheadPrayer(
                inActiveFight,
                getOrderedIncomingProjectiles(),
                playerInMeleeRange,
                phase,
                variant,
                lastProjectilePrayer
        );
    }

    public int getNextProjectileImpactTicks()
    {
        List<IncomingProjectileThreat> ordered = getOrderedIncomingProjectiles();
        if (ordered.isEmpty())
        {
            return 0;
        }
        return Math.max(1, (ordered.get(0).getRemainingCycles() + 29) / 30);
    }

    /**
     * Pure helper: maps a Whisperer projectile ID to its required overhead Prayer.
     */
    public static Prayer prayerForProjectileId(int projectileId)
    {
        if (projectileId == SpotanimID.PROJ_WHISPERER_01_MAGIC_01)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (projectileId == SpotanimID.PROJ_WHISPERER_01_RANGED_01)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        return null;
    }

    /**
     * Pure helper: sorts airborne projectiles by earliest impact (smallest remainingCycles, tie-broken by spawnOrder).
     */
    public static List<IncomingProjectileThreat> getOrderedIncomingProjectiles(List<IncomingProjectileThreat> threats)
    {
        if (threats == null || threats.isEmpty())
        {
            return Collections.emptyList();
        }
        List<IncomingProjectileThreat> filtered = new ArrayList<>(threats.size());
        for (IncomingProjectileThreat threat : threats)
        {
            if (threat != null && threat.getPrayer() != null && threat.getRemainingCycles() > 0)
            {
                filtered.add(threat);
            }
        }
        filtered.sort(Comparator
                .comparingInt(IncomingProjectileThreat::getRemainingCycles)
                .thenComparingInt(IncomingProjectileThreat::getSpawnOrder));
        return filtered;
    }

    /**
     * Pure helper: resolves the required overhead protection prayer for the current Whisperer fight state.
     */
    public static Prayer resolveRequiredOverheadPrayer(
            boolean inActiveFight,
            List<IncomingProjectileThreat> activeProjectiles,
            boolean inMeleeRange,
            WhispererPhase phase,
            WhispererVariant variant,
            Prayer lastProjectilePrayer)
    {
        if (!inActiveFight)
        {
            return null;
        }
        List<IncomingProjectileThreat> ordered = getOrderedIncomingProjectiles(activeProjectiles);
        if (!ordered.isEmpty())
        {
            return ordered.get(0).getPrayer();
        }
        if (inMeleeRange && phase != WhispererPhase.SCREECH && phase != WhispererPhase.SOUL_SIPHON)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (phase != null && phase.isSpecial())
        {
            return null;
        }
        if (phase == WhispererPhase.ENRAGE)
        {
            if (lastProjectilePrayer != null)
            {
                return lastProjectilePrayer;
            }
            return variant != null && variant.isEnrageStartsMagic()
                    ? Prayer.PROTECT_FROM_MAGIC
                    : Prayer.PROTECT_FROM_MISSILES;
        }
        if (lastProjectilePrayer != null)
        {
            return lastProjectilePrayer;
        }
        return Prayer.PROTECT_FROM_MAGIC;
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

    /**
     * Pure helper: resolves Magic vs Ranged offensive prayer based on config mode and equipped weapon.
     */
    public static WhispererConfig.OffensivePrayerMode resolveOffensivePrayerStyle(
            WhispererConfig.OffensivePrayerMode mode,
            String equippedWeaponName)
    {
        if (mode == WhispererConfig.OffensivePrayerMode.MAGIC || mode == WhispererConfig.OffensivePrayerMode.RANGED)
        {
            return mode;
        }
        if (isRangedWeaponName(equippedWeaponName))
        {
            return WhispererConfig.OffensivePrayerMode.RANGED;
        }
        return WhispererConfig.OffensivePrayerMode.MAGIC;
    }

    /**
     * Pure helper: identifies Ranged weapons commonly swapped for Lost Souls.
     */
    public static boolean isRangedWeaponName(String weaponName)
    {
        if (weaponName == null || weaponName.isEmpty())
        {
            return false;
        }
        String lower = weaponName.toLowerCase(Locale.ROOT);
        return lower.contains("bow")
                || lower.contains("blowpipe")
                || lower.contains("dart")
                || lower.contains("knife")
                || lower.contains("knives")
                || lower.contains("blisterwood stake")
                || lower.contains("thrownaxe")
                || lower.contains("chinchompa")
                || lower.contains("ballista")
                || lower.contains("atlatl");
    }

    /**
     * Pure helper: identifies Magic staves/weapons commonly swapped back after Soul Siphon.
     */
    public static boolean isMagicWeaponName(String weaponName)
    {
        if (weaponName == null || weaponName.isEmpty())
        {
            return false;
        }
        String lower = weaponName.toLowerCase(Locale.ROOT);
        return lower.contains("shadow")
                || lower.contains("staff")
                || lower.contains("wand")
                || lower.contains("trident")
                || lower.contains("sanguinesti")
                || lower.contains("sceptre")
                || lower.contains("eye of ayak")
                || lower.contains("zorya");
    }

    private void refreshCachedEquipmentAndInventoryItems()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        cachedEquippedWeaponName = getEquippedWeaponName();

        Set<Integer> rangedIds = new LinkedHashSet<>();
        Set<Integer> magicIds = new LinkedHashSet<>();
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv != null)
        {
            for (Item item : inv.getItems())
            {
                if (item == null || item.getId() <= 0)
                {
                    continue;
                }
                ItemComposition comp = client.getItemDefinition(item.getId());
                if (comp == null || comp.getName() == null)
                {
                    continue;
                }
                String name = comp.getName();
                if (isRangedWeaponName(name))
                {
                    rangedIds.add(item.getId());
                }
                else if (isMagicWeaponName(name))
                {
                    magicIds.add(item.getId());
                }
            }
        }
        cachedInventoryRangedItemIds.clear();
        cachedInventoryRangedItemIds.addAll(rangedIds);
        cachedInventoryMagicItemIds.clear();
        cachedInventoryMagicItemIds.addAll(magicIds);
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
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
        {
            expectedActiveOverhead = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            expectedActiveOverhead = Prayer.PROTECT_FROM_MELEE;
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

        if (config.autoOffensivePrayer()
                && (!phase.isSpecial() || (phase == WhispererPhase.SOUL_SIPHON && inShadowRealm)))
        {
            WhispererConfig.OffensivePrayerMode style = resolveOffensivePrayerStyle(
                    config.offensivePrayerMode(),
                    getEquippedWeaponName()
            );
            Rs2PrayerEnum targetOffensive = offensivePrayerSelector.apply(style);
            if (targetOffensive != null && client.getRealSkillLevel(Skill.PRAYER) >= targetOffensive.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOffensive);
                int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
                prayerDebouncer.tryToggle(targetOffensive, true, active, tick);
            }
        }
    }

    public String getEquippedWeaponName()
    {
        if (client == null)
        {
            return null;
        }
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        if (equip == null)
        {
            return null;
        }
        Item[] items = equip.getItems();
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        if (items == null || items.length <= weaponSlot || items[weaponSlot] == null || items[weaponSlot].getId() <= 0)
        {
            return null;
        }
        ItemComposition comp = client.getItemDefinition(items[weaponSlot].getId());
        return comp != null ? comp.getName() : null;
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
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            return true;
        }
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (Rs2Prayer.isPrayerActive(prayer))
            {
                return true;
            }
        }
        return false;
    }

    // =========================================================================
    // Client-Thread-Safe Arceuus Thrall Summoning
    // =========================================================================

    private void handleAutoThrall()
    {
        if (config == null || !config.autoCastThrall() || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (!inActiveFight || whispererNpc == null)
        {
            return;
        }

        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);
        boolean hasBookOfTheDead = Rs2Inventory.hasItem(ItemID.BOOK_OF_THE_DEAD)
                || Rs2Equipment.isWearing(ItemID.BOOK_OF_THE_DEAD);
        boolean bossVanished = whispererNpc.getAnimation() == AnimationID.NPC_WHISPERER_01_TELEPORT_01;

        if (!shouldAttemptThrallCast(
                inActiveFight,
                whispererNpc.isDead() || bossVanished,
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
                : ThrallType.MAGIC;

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

    public static boolean shouldAttemptThrallCast(
            boolean inActiveFight,
            boolean isBossDeadOrUntargetable,
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
        if (!inActiveFight || isBossDeadOrUntargetable || thrallActiveOrCooldown)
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
            case MAGIC:
                return Arrays.asList(Rs2Thrall.GREATER_GHOST, Rs2Thrall.SUPERIOR_GHOST, Rs2Thrall.LESSER_GHOST);
            case RANGED:
                return Arrays.asList(Rs2Thrall.GREATER_SKELETON, Rs2Thrall.SUPERIOR_SKELETON, Rs2Thrall.LESSER_SKELETON);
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
    // Shift-Click "Walk Here" Menu Swap Over Whisperer
    // =========================================================================

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (config == null || client == null || !config.shiftClickWalkHere() || !inWhispererArena)
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        if (client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            swapWalkHereOverWhisperer(client.getMenu());
        }
    }

    public static boolean swapWalkHereOverWhisperer(Menu root)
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
        if (!isWhispererEntry(topEntry) || topEntry.getType() == MenuAction.WALK)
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

    private static boolean isWhispererEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && ALL_WHISPERER_IDS.contains(npc.getId()))
        {
            return true;
        }
        return isWhispererMenuTarget(entry.getTarget());
    }

    public static boolean isWhispererMenuTarget(String target)
    {
        if (target == null || target.isEmpty())
        {
            return false;
        }
        String clean = Text.removeTags(target).toLowerCase(Locale.ROOT);
        return clean.contains("whisperer") || clean.contains("odd figure");
    }

    // =========================================================================
    // Bank & GE Filter Hooks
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
        if (geInterface.isAtGrandExchange())
        {
            geInterface.refreshMissingTradeableIds();
        }
        if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN)
        {
            refreshCachedEquipmentAndInventoryItems();
        }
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

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }

    // =========================================================================
    // Coordinate Conversion Helpers (Instanced Cathedral Arena Support)
    // =========================================================================

    private Set<WorldPoint> buildWalkableArenaTiles()
    {
        Player local = client.getLocalPlayer();
        WorldView wv = client.getTopLevelWorldView();
        if (local == null || wv == null || wv.getCollisionMaps() == null)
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
        for (int x = WhispererArenaSolver.CATHEDRAL_MIN_X; x <= WhispererArenaSolver.CATHEDRAL_MAX_X; x++)
        {
            for (int y = WhispererArenaSolver.CATHEDRAL_MIN_Y; y <= WhispererArenaSolver.CATHEDRAL_MAX_Y; y++)
            {
                WorldPoint template = new WorldPoint(x, y, plane);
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

    public int getBossSize()
    {
        if (whispererNpc != null && whispererNpc.getTransformedComposition() != null)
        {
            return Math.max(1, whispererNpc.getTransformedComposition().getSize());
        }
        return WhispererArenaSolver.DEFAULT_BOSS_SIZE;
    }

    public WorldPoint getPlayerTemplateTile()
    {
        Player local = client != null ? client.getLocalPlayer() : null;
        return local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
    }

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
    // Sound Alerts & Kill Timer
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

    private void checkLowSanityAlert()
    {
        if (config == null || !config.soundAlerts() || config.soundVolume() <= 0)
        {
            return;
        }
        if (sanityPercent <= config.lowSanityThreshold())
        {
            if (totalTicks - lastLowSanityAlertTick >= LOW_SANITY_ALERT_COOLDOWN_TICKS)
            {
                lastLowSanityAlertTick = totalTicks;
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
}
