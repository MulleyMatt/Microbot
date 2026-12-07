package net.runelite.client.plugins.microbot.vardorvis;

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
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.HitsplatID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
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
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Keybind;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisFlashOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisHudOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisSceneOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisWidgetOverlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;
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
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Vardorvis Helper",
        description = "Interactive Desert Treasure II & Post-Quest Vardorvis helper: Swinging Axe true tiles & projected paths, Darting Spikes & dynamic safe dodge tiles, Head Gaze prayer flicks, Strangle blood spore QTE highlights, opt-in full-fight automation, auto-prayer, auto-drink prayer potions, auto-eat food, auto-thralls, and 1-click Bank & GE filters",
        tags = {"user", "helper", "vardorvis", "dt2", "desert treasure", "boss", "pvm", "quest", "overlay", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class VardorvisPlugin extends Plugin
{
    public static final Set<Integer> ACTIVE_VARDORVIS_IDS = ImmutableSet.of(
            NpcID.VARDORVIS,
            NpcID.VARDORVIS_QUEST,
            NpcID.DEADMAN_BREACH_VARDORVIS
    );

    public static final Set<Integer> DORMANT_VARDORVIS_IDS = ImmutableSet.of(
            NpcID.VARDORVIS_BASE_QUEST,
            NpcID.VARDORVIS_BASE_POSTQUEST,
            NpcID.VARDORVIS_BASE,
            NpcID.VARDORVIS_CUTSCENE
    );

    public static final Set<Integer> AXE_SPAWN_IDS = ImmutableSet.of(
            NpcID.VARDORVIS_BIG_TENTACLE,
            NpcID.VARDORVIS_AXE_STATIC
    );

    public static final Set<Integer> SPIKE_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.VFX_VARDORVIS_SPIKE_WARNING_01,
            SpotanimID.VFX_VARDORVIS_SPIKE_WARNING_02,
            SpotanimID.VFX_VARDORVIS_SPIKE_COMBINED,
            SpotanimID.VARDORVIS_SPIKE_IMPALE,
            SpotanimID.VFX_VARDORVIS_SPIKE_SPAWN_02,
            SpotanimID.VARDORVIS_SPIKE_SPAWN_SHORT,
            SpotanimID.VARDORVIS_SPIKE_SPAWN_MED,
            SpotanimID.VARDORVIS_SPIKE_SPAWN_TALL
    );

    public static final int[] STRANGLE_QTE_SPORE_WIDGET_IDS = {
            InterfaceID.VardorvisQte.QTE_MODEL_1,
            InterfaceID.VardorvisQte.QTE_MODEL_2,
            InterfaceID.VardorvisQte.QTE_MODEL_3,
            InterfaceID.VardorvisQte.QTE_MODEL_4,
            InterfaceID.VardorvisQte.QTE_MODEL_5,
            InterfaceID.VardorvisQte.QTE_MODEL_6
    };

    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    public static final int FOOD_EAT_COOLDOWN_TICKS = VardorvisFightAutomation.FOOD_EAT_COOLDOWN_TICKS;
    public static final int PRAYER_POTION_DRINK_COOLDOWN_TICKS = 3;
    public static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    public static final int MECHANIC_ALERT_COOLDOWN_TICKS = 3;

    private static final Set<Integer> HAZARDOUS_EAT_ITEM_IDS = ImmutableSet.of(
            ItemID.ROCKCAKE,
            ItemID.HUNDRED_DWARF_HOT_ROCKCAKE,
            ItemID.HUNDRED_DWARF_COOL_ROCKCAKE,
            ItemID.DS2_ORB,
            ItemID.NIGHTSHADE,
            ItemID.STACKABLE_NIGHTSHADE,
            ItemID.TBWT_POORLY_COOKED_KARAMBWAN
    );

    public static final int[] PRAYER_RESTORE_POTION_PRIORITY_IDS = {
            ItemID._1DOSEPRAYERRESTORE,
            ItemID._2DOSEPRAYERRESTORE,
            ItemID._3DOSEPRAYERRESTORE,
            ItemID._4DOSEPRAYERRESTORE,
            ItemID._1DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._4DOSE2RESTORE,
            ItemID.SANFEW_SALVE_1_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_4_DOSE,
            ItemID.HUNTER_MIX_MOONMOTH_1DOSE,
            ItemID.HUNTER_MIX_MOONMOTH_2DOSE
    };

    private static final Map<Integer, Integer> PRAYER_POTION_PRIORITY_RANK;

    static
    {
        Map<Integer, Integer> rank = new HashMap<>();
        for (int i = 0; i < PRAYER_RESTORE_POTION_PRIORITY_IDS.length; i++)
        {
            rank.put(PRAYER_RESTORE_POTION_PRIORITY_IDS[i], i);
        }
        PRAYER_POTION_PRIORITY_RANK = Collections.unmodifiableMap(rank);
    }

    private static final int BLOCKED_TILE_MASK =
            CollisionDataFlag.BLOCK_MOVEMENT_FULL
                    | CollisionDataFlag.BLOCK_MOVEMENT_OBJECT
                    | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR;

    /**
     * Pure snapshot of an airborne Head Gaze projectile for prayer priority resolution.
     */
    @Value
    public static class IncomingPrayerThreat
    {
        Prayer prayer;
        int remainingCycles;
    }

    /**
     * Matched inventory slot and item ID for a prayer-restoring potion.
     */
    @Value
    public static class PrayerPotionSlot
    {
        int slot;
        int itemId;
    }

    /**
     * Runtime tracked airborne Head Gaze projectile.
     */
    @Getter
    public static class TrackedHeadProjectile
    {
        private final Projectile projectile;
        private final Prayer requiredPrayer;
        private final int spawnTick;

        public TrackedHeadProjectile(Projectile projectile, Prayer requiredPrayer, int spawnTick)
        {
            this.projectile = projectile;
            this.requiredPrayer = requiredPrayer;
            this.spawnTick = spawnTick;
        }
    }

    /**
     * Runtime state for a spawning or moving Swinging Axe NPC.
     */
    @Getter
    public static class TrackedAxe
    {
        private final NPC npc;
        private final boolean moving;
        private WorldPoint currentSwTemplate;
        private WorldPoint previousSwTemplate;
        private int dirX;
        private int dirY;
        private int ticksAlive;

        public TrackedAxe(NPC npc, boolean moving, WorldPoint initialSwTemplate)
        {
            this.npc = npc;
            this.moving = moving;
            this.currentSwTemplate = initialSwTemplate;
            this.previousSwTemplate = initialSwTemplate;
            int size = npc != null && npc.getTransformedComposition() != null
                    ? Math.max(1, npc.getTransformedComposition().getSize())
                    : 3;
            int[] dir = VardorvisArenaSolver.inferAxeDirection(initialSwTemplate, size, null);
            this.dirX = dir[0];
            this.dirY = dir[1];
            this.ticksAlive = 0;
        }

        public void updatePosition(WorldPoint newSwTemplate)
        {
            if (newSwTemplate == null)
            {
                return;
            }
            if (!newSwTemplate.equals(currentSwTemplate))
            {
                previousSwTemplate = currentSwTemplate;
                currentSwTemplate = newSwTemplate;
            }
            int size = getSize();
            int[] dir = VardorvisArenaSolver.inferAxeDirection(currentSwTemplate, size, previousSwTemplate);
            if (dir[0] != 0 || dir[1] != 0)
            {
                dirX = dir[0];
                dirY = dir[1];
            }
        }

        public int getSize()
        {
            if (npc != null && npc.getTransformedComposition() != null)
            {
                return Math.max(1, npc.getTransformedComposition().getSize());
            }
            return 3;
        }

        public VardorvisArenaSolver.AxeSnapshot toSnapshot()
        {
            return new VardorvisArenaSolver.AxeSnapshot(
                    currentSwTemplate,
                    getSize(),
                    dirX,
                    dirY,
                    moving,
                    ticksAlive
            );
        }
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private VardorvisConfig config;

    @Inject
    private VardorvisSupplyCalculator supplyCalculator;

    @Inject
    private VardorvisBankInterface bankInterface;

    @Inject
    private VardorvisGrandExchangeInterface geInterface;

    @Inject
    private VardorvisHudOverlay hudOverlay;

    @Inject
    private VardorvisSceneOverlay sceneOverlay;

    @Inject
    private VardorvisPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private VardorvisWidgetOverlay widgetOverlay;

    @Inject
    private VardorvisFlashOverlay flashOverlay;

    @Inject
    private ItemManager itemManager;

    @Inject
    private ConfigManager configManager;

    @Inject
    private KeyManager keyManager;

    @Getter
    private NPC vardorvisNpc;

    @Getter
    private boolean inVardorvisArena;

    @Getter
    private boolean inActiveFight;

    @Getter
    private VardorvisVariant variant = VardorvisVariant.NORMAL;

    @Getter
    private int estimatedHp = -1;

    @Getter
    private boolean enraged;

    @Getter
    private int attackTicks = -1;

    @Getter
    private int totalTicks;

    @Getter
    private int bleedTicksRemaining;

    @Getter
    private boolean strangleActive;

    @Getter
    private int strangleTicksRemaining;

    @Getter
    private int activeSporeCount;

    private int zeroSporeTicks;

    @Getter
    private final List<TrackedHeadProjectile> headProjectiles = new ArrayList<>();

    @Getter
    private final Map<NPC, Prayer> headNpcs = new LinkedHashMap<>();

    @Getter
    private final Map<NPC, TrackedAxe> trackedAxes = new LinkedHashMap<>();

    @Getter
    private final Set<WorldPoint> spikeDangerTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> axeCurrentTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> axePathTiles = new LinkedHashSet<>();

    @Getter
    private final List<WorldPoint> recommendedSafeTiles = new ArrayList<>();

    @Getter
    private Set<WorldPoint> lastWalkableArenaTiles = VardorvisArenaSolver.getDefaultWalkableArenaTiles();

    @Getter
    private boolean playerInHazardDanger;

    @Getter
    private boolean postKillPrayerReminder;

    @Getter
    private WorldPoint templeKeyLocation;

    private Prayer headGazeTelegraphPrayer;
    private int headGazeTelegraphTicks;

    private Instant fightStartInstant;
    private Duration lastKillDuration;

    private int lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;
    private int lastFoodEatTick = -FOOD_EAT_COOLDOWN_TICKS;
    private int lastPrayerPotionDrinkTick = -PRAYER_POTION_DRINK_COOLDOWN_TICKS;
    private int lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
    private int lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;

    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();
    private final VardorvisFightAutomation fightAutomation = new VardorvisFightAutomation();
    Supplier<Rs2PrayerEnum> offensivePrayerSelector = Rs2Prayer::getBestMeleePrayer;
    Predicate<Rs2Thrall> thrallRuneChecker = Rs2Magic::hasRequiredRunes;

    private volatile boolean automationStoppedOverride;
    private boolean automationEngagedInArena;
    private int lazyRevertUntilTick = -1;
    private Prayer lazyRevertPrayer;
    private int telegraphReadyTick = -1;
    private int lateHeadGazeUntilTick = -1;
    private int lastLateHeadGazeMistakeTick = -50;
    private boolean wasInVardorvisArena = false;

    private final HotkeyListener stopAutomationHotkeyListener = new HotkeyListener(
            () -> config != null ? config.stopAutomationKeybind() : Keybind.NOT_SET)
    {
        @Override
        public void hotkeyPressed()
        {
            disableFullAutomation("Manual Override", true);
        }
    };

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    HelperClientInvoker getClientInvoker()
    {
        return clientInvoker;
    }

    public VardorvisFightAutomation getFightAutomation()
    {
        return fightAutomation;
    }

    ClientThread getClientThread()
    {
        return clientThread;
    }

    HotkeyListener getStopAutomationHotkeyListener()
    {
        return stopAutomationHotkeyListener;
    }

    public boolean isAutomationStoppedOverride()
    {
        return automationStoppedOverride;
    }

    public boolean isFullAutomationActive()
    {
        return config != null && config.automateFight() && !automationStoppedOverride;
    }

    public void disableFullAutomation(String reason, boolean clearPendingMenu)
    {
        disableFullAutomation(reason, clearPendingMenu, false);
    }

    public void disableFullAutomation(String reason, boolean clearPendingMenu, boolean preserveEscapeTeleport)
    {
        boolean wasActive = isFullAutomationActive();
        automationStoppedOverride = true;
        automationEngagedInArena = false;
        fightAutomation.reset(preserveEscapeTeleport);
        String label = (reason != null && !reason.isEmpty()) ? "Stopped (" + reason + ")" : "Stopped";
        fightAutomation.setStatusLabel(label);
        if (clearPendingMenu)
        {
            Microbot.targetMenu = null;
        }
        if (configManager != null)
        {
            configManager.setConfiguration(VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);
        }
        if (wasActive && client != null && client.getGameState() == GameState.LOGGED_IN && clientThread != null)
        {
            String msg = "<col=ff6600>[Vardorvis Helper] Full fight automation stopped"
                    + (reason != null && !reason.isEmpty() ? " (" + reason + ")" : "")
                    + ".</col>";
            clientThread.invokeLater(() -> {
                if (client.getGameState() == GameState.LOGGED_IN)
                {
                    client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", msg, null);
                }
            });
        }
    }

    @Provides
    VardorvisConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(VardorvisConfig.class);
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
        if (keyManager != null)
        {
            keyManager.registerKeyListener(stopAutomationHotkeyListener);
        }
        clientThread.invokeLater(() -> {
            if (bankInterface.isBankOpen())
            {
                bankInterface.init();
            }
            if (geInterface.isAtGrandExchange())
            {
                geInterface.init();
            }
        });
    }

    @Override
    protected void shutDown()
    {
        reset();
        fightAutomation.shutdown();
        if (keyManager != null)
        {
            keyManager.unregisterKeyListener(stopAutomationHotkeyListener);
        }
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
        vardorvisNpc = null;
        inVardorvisArena = false;
        inActiveFight = false;
        variant = VardorvisVariant.NORMAL;
        estimatedHp = -1;
        enraged = false;
        attackTicks = -1;
        totalTicks = 0;
        bleedTicksRemaining = 0;
        strangleActive = false;
        strangleTicksRemaining = 0;
        activeSporeCount = 0;
        zeroSporeTicks = 0;
        headProjectiles.clear();
        headNpcs.clear();
        trackedAxes.clear();
        spikeDangerTiles.clear();
        axeCurrentTiles.clear();
        axePathTiles.clear();
        recommendedSafeTiles.clear();
        playerInHazardDanger = false;
        postKillPrayerReminder = false;
        templeKeyLocation = null;
        headGazeTelegraphPrayer = null;
        headGazeTelegraphTicks = 0;
        fightStartInstant = null;
        lastKillDuration = null;
        lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;
        lastFoodEatTick = -FOOD_EAT_COOLDOWN_TICKS;
        lastPrayerPotionDrinkTick = -PRAYER_POTION_DRINK_COOLDOWN_TICKS;
        lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
        lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;
        lastWalkableArenaTiles = VardorvisArenaSolver.getDefaultWalkableArenaTiles();
        automationStoppedOverride = false;
        automationEngagedInArena = false;
        lazyRevertUntilTick = -1;
        lazyRevertPrayer = null;
        telegraphReadyTick = -1;
        lateHeadGazeUntilTick = -1;
        lastLateHeadGazeMistakeTick = -50;
        wasInVardorvisArena = false;
        prayerDebouncer.reset();
        fightAutomation.reset();
    }

    private void resetFightOnly()
    {
        inActiveFight = false;
        estimatedHp = -1;
        enraged = false;
        attackTicks = -1;
        bleedTicksRemaining = 0;
        strangleActive = false;
        strangleTicksRemaining = 0;
        activeSporeCount = 0;
        zeroSporeTicks = 0;
        headProjectiles.clear();
        headNpcs.clear();
        trackedAxes.clear();
        spikeDangerTiles.clear();
        axeCurrentTiles.clear();
        axePathTiles.clear();
        recommendedSafeTiles.clear();
        playerInHazardDanger = false;
        headGazeTelegraphPrayer = null;
        headGazeTelegraphTicks = 0;
        lazyRevertUntilTick = -1;
        lazyRevertPrayer = null;
        telegraphReadyTick = -1;
        lateHeadGazeUntilTick = -1;
        fightStartInstant = null;
        prayerDebouncer.reset();
        fightAutomation.resetFightOnly();
    }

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
            headProjectiles.clear();
            headNpcs.clear();
            trackedAxes.clear();
            spikeDangerTiles.clear();
            axeCurrentTiles.clear();
            axePathTiles.clear();
            recommendedSafeTiles.clear();
            templeKeyLocation = null;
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
        if (ACTIVE_VARDORVIS_IDS.contains(id) || DORMANT_VARDORVIS_IDS.contains(id))
        {
            vardorvisNpc = npc;
            if (id == NpcID.VARDORVIS_QUEST || id == NpcID.VARDORVIS_BASE_QUEST || id == NpcID.VARDORVIS_CUTSCENE)
            {
                variant = VardorvisVariant.QUEST;
            }
            else if (variant != VardorvisVariant.AWAKENED)
            {
                variant = VardorvisVariant.NORMAL;
            }
            inVardorvisArena = true;
            if (ACTIVE_VARDORVIS_IDS.contains(id))
            {
                postKillPrayerReminder = false;
            }
            return;
        }

        if (id == NpcID.VARDORVIS_HEAD_TENTACLE)
        {
            headNpcs.put(npc, Prayer.PROTECT_FROM_MISSILES);
            return;
        }

        if (AXE_SPAWN_IDS.contains(id) || id == NpcID.VARDORVIS_AXE)
        {
            WorldPoint swTemplate = toTemplateWorldPoint(npc.getWorldLocation());
            trackedAxes.put(npc, new TrackedAxe(npc, id == NpcID.VARDORVIS_AXE, swTemplate));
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
        if (ACTIVE_VARDORVIS_IDS.contains(id) || DORMANT_VARDORVIS_IDS.contains(id))
        {
            vardorvisNpc = npc;
            if (id == NpcID.VARDORVIS_QUEST || id == NpcID.VARDORVIS_BASE_QUEST)
            {
                variant = VardorvisVariant.QUEST;
            }
            if (ACTIVE_VARDORVIS_IDS.contains(id))
            {
                postKillPrayerReminder = false;
            }
            return;
        }

        if (id == NpcID.VARDORVIS_AXE)
        {
            WorldPoint swTemplate = toTemplateWorldPoint(npc.getWorldLocation());
            TrackedAxe existing = trackedAxes.get(npc);
            if (existing == null || !existing.isMoving())
            {
                TrackedAxe updated = new TrackedAxe(npc, true, swTemplate);
                if (existing != null)
                {
                    updated.updatePosition(swTemplate);
                }
                trackedAxes.put(npc, updated);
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
        if (npc == vardorvisNpc)
        {
            if (inActiveFight)
            {
                onVardorvisDefeated();
            }
            vardorvisNpc = null;
            return;
        }
        headNpcs.remove(npc);
        trackedAxes.remove(npc);
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (event.getActor() == null || event.getActor() != vardorvisNpc)
        {
            return;
        }
        int anim = vardorvisNpc.getAnimation();
        if (anim == AnimationID.NPC_VARDORVIS_01_MELEE_01)
        {
            activateFightIfNeeded();
            attackTicks = 5;
        }
        else if (anim == AnimationID.NPC_VARDORVIS_01_DASH_01)
        {
            activateFightIfNeeded();
            attackTicks = Math.min(8, Math.max(1, attackTicks) + 1);
        }
        else if (anim == AnimationID.NPC_VARDORVIS_01_ENTANGLE_START)
        {
            activateFightIfNeeded();
            beginStrangleQte();
        }
        else if (anim == AnimationID.NPC_VARDORVIS_01_DEATH_01)
        {
            onVardorvisDefeated();
        }
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        if (!(event.getActor() instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) event.getActor();
        if (npc.getId() != NpcID.VARDORVIS_HEAD_TENTACLE)
        {
            return;
        }
        if (npc.hasSpotAnim(SpotanimID.VFX_VARDORVIS_01_HEAD_01_SCREAM_MAGIC_01))
        {
            variant = VardorvisVariant.AWAKENED;
            headNpcs.put(npc, Prayer.PROTECT_FROM_MAGIC);
        }
        else if (npc.hasSpotAnim(SpotanimID.VFX_VARDORVIS_01_HEAD_01_SCREAM_RANGED_01))
        {
            headNpcs.put(npc, Prayer.PROTECT_FROM_MISSILES);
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
        Prayer required = null;
        if (id == SpotanimID.VFX_VARDORVIS_HEAD_PROJECTILE_RANGED_01)
        {
            required = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (id == SpotanimID.VFX_VARDORVIS_HEAD_PROJECTILE_MAGIC_01)
        {
            required = Prayer.PROTECT_FROM_MAGIC;
            variant = VardorvisVariant.AWAKENED;
        }

        if (required == null)
        {
            return;
        }

        activateFightIfNeeded();

        boolean alreadyTracked = false;
        for (TrackedHeadProjectile existing : headProjectiles)
        {
            if (existing.getProjectile() == p)
            {
                alreadyTracked = true;
                break;
            }
        }
        if (!alreadyTracked && p.getRemainingCycles() > 0)
        {
            headProjectiles.add(new TrackedHeadProjectile(p, required, totalTicks));
            headGazeTelegraphPrayer = null;
            headGazeTelegraphTicks = 0;
            telegraphReadyTick = -1;
            lazyRevertPrayer = null;
            if (required == Prayer.PROTECT_FROM_MISSILES
                    && isFullAutomationActive()
                    && config != null
                    && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF
                    && totalTicks - lastLateHeadGazeMistakeTick >= 40
                    && fightAutomation.getHumanizer().shouldDelayHeadGazeLateMistake(
                            config.humanizationProfile(),
                            config.allowSafeMinorMistakes(),
                            variant,
                            client.getBoostedSkillLevel(Skill.HITPOINTS),
                            bleedTicksRemaining,
                            strangleActive,
                            playerInHazardDanger))
            {
                lateHeadGazeUntilTick = totalTicks + 1;
                lastLateHeadGazeMistakeTick = totalTicks;
            }
            triggerMechanicSoundAlert();
            handleAutoPrayers();
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject obj = event.getGraphicsObject();
        if (obj == null || !inVardorvisArena)
        {
            return;
        }
        if (SPIKE_SPOTANIM_IDS.contains(obj.getId()))
        {
            WorldPoint template = toTemplateWorldPoint(obj.getLocation());
            if (VardorvisArenaSolver.isInsideArena(template))
            {
                spikeDangerTiles.add(template);
            }
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event)
    {
        if (client == null || event.getActor() != client.getLocalPlayer() || event.getHitsplat() == null)
        {
            return;
        }
        if (inVardorvisArena && event.getHitsplat().getHitsplatType() == HitsplatID.BLEED)
        {
            bleedTicksRemaining = 14;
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
        if (clean.contains("vardorvis' head gazes upon you"))
        {
            activateFightIfNeeded();
            if (headProjectiles.isEmpty() && variant != VardorvisVariant.AWAKENED)
            {
                headGazeTelegraphPrayer = Prayer.PROTECT_FROM_MISSILES;
                headGazeTelegraphTicks = 2;
            }
            triggerMechanicSoundAlert();
            if (isFullAutomationActive()
                    && config != null
                    && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF
                    && fightAutomation.getHumanizer().shouldWaitOneTickOnTelegraph(config.humanizationProfile(), variant))
            {
                telegraphReadyTick = totalTicks + 1;
            }
            else
            {
                handleAutoPrayers();
            }
        }
        else if (clean.contains("awakened"))
        {
            variant = VardorvisVariant.AWAKENED;
        }
    }

    @Subscribe
    public void onItemSpawned(ItemSpawned event)
    {
        TileItem item = event.getItem();
        if (item != null && item.getId() == ItemID.DT2_STRANGLEWOOD_KEY && event.getTile() != null)
        {
            templeKeyLocation = toTemplateWorldPoint(event.getTile().getWorldLocation());
        }
    }

    @Subscribe
    public void onItemDespawned(ItemDespawned event)
    {
        TileItem item = event.getItem();
        if (item != null && item.getId() == ItemID.DT2_STRANGLEWOOD_KEY)
        {
            templeKeyLocation = null;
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

        if (inVardorvisArena && !wasInVardorvisArena)
        {
            fightAutomation.onEnteredArena(System.currentTimeMillis());
        }
        else if (!inVardorvisArena && wasInVardorvisArena)
        {
            fightAutomation.onLeftArena(System.currentTimeMillis());
        }
        wasInVardorvisArena = inVardorvisArena;

        if (!inVardorvisArena)
        {
            if (automationEngagedInArena && isFullAutomationActive())
            {
                disableFullAutomation("Teleported / Left Arena", false);
            }
            if (inActiveFight)
            {
                resetFightOnly();
            }
            return;
        }

        if (isFullAutomationActive())
        {
            Player local = client.getLocalPlayer();
            WorldPoint pt = local != null && local.getLocalLocation() != null
                    ? toTemplateWorldPoint(local.getLocalLocation())
                    : null;
            if (inActiveFight || (pt != null && VardorvisArenaSolver.isInsideArena(pt)))
            {
                automationEngagedInArena = true;
            }
        }

        refreshVardorvisHpAndFightState();
        pruneAndUpdateHeadProjectiles();
        updateStrangleQteState();
        refreshAxesAndSpikesAndSafeTiles();

        if (attackTicks > 0)
        {
            attackTicks--;
        }
        if (bleedTicksRemaining > 0)
        {
            bleedTicksRemaining--;
        }

        if (inActiveFight)
        {
            handleAutoPrayers();
            boolean fullAuto = isFullAutomationActive();
            if (!fullAuto)
            {
                handleAutoEatFood();
            }
            boolean delegatedToHumanizedAuto = fullAuto
                    && config != null
                    && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF;
            if (!delegatedToHumanizedAuto)
            {
                handleAutoDrinkPrayerPotion();
                handleAutoThrall();
            }
            checkLowPrayerAlert();
            if (fullAuto)
            {
                fightAutomation.onActiveFightTick(client, config, this, clientInvoker, totalTicks);
            }
        }
        else if (isFullAutomationActive())
        {
            fightAutomation.onBetweenKillsTick(client, config, this, clientInvoker, prayerDebouncer, itemManager, totalTicks);
        }
    }

    private void refreshArenaPresence()
    {
        Player local = client.getLocalPlayer();
        boolean npcPresent = vardorvisNpc != null;
        if (!npcPresent && local != null)
        {
            for (NPC npc : client.getTopLevelWorldView().npcs())
            {
                if (npc != null && (ACTIVE_VARDORVIS_IDS.contains(npc.getId()) || DORMANT_VARDORVIS_IDS.contains(npc.getId())))
                {
                    vardorvisNpc = npc;
                    if (npc.getId() == NpcID.VARDORVIS_QUEST || npc.getId() == NpcID.VARDORVIS_BASE_QUEST)
                    {
                        variant = VardorvisVariant.QUEST;
                    }
                    npcPresent = true;
                    break;
                }
            }
        }

        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        boolean inCoords = VardorvisArenaSolver.isInRitualSiteZone(playerTemplate);
        inVardorvisArena = npcPresent || inCoords;
    }

    private void refreshVardorvisHpAndFightState()
    {
        if (vardorvisNpc == null || vardorvisNpc.isDead())
        {
            return;
        }

        int ratio = vardorvisNpc.getHealthRatio();
        int scale = vardorvisNpc.getHealthScale();
        int est = variant.estimateHp(ratio, scale);
        if (est >= 0)
        {
            estimatedHp = est;
            enraged = variant.isEnraged((double) ratio / scale);
        }

        Player local = client.getLocalPlayer();
        boolean activeId = ACTIVE_VARDORVIS_IDS.contains(vardorvisNpc.getId());
        boolean interacting = local != null && (vardorvisNpc.getInteracting() == local || local.getInteracting() == vardorvisNpc);
        boolean animActive = vardorvisNpc.getAnimation() != -1
                && vardorvisNpc.getAnimation() != AnimationID.NPC_VARDORVIS_01_IDLE_01;
        boolean damaged = est >= 0 && est < variant.getMaxHp();
        boolean hazardsActive = !trackedAxes.isEmpty() || !headProjectiles.isEmpty() || !headNpcs.isEmpty() || strangleActive;

        if (activeId && (interacting || animActive || damaged || hazardsActive))
        {
            activateFightIfNeeded();
        }
    }

    private void activateFightIfNeeded()
    {
        if (!inActiveFight)
        {
            inActiveFight = true;
            postKillPrayerReminder = false;
            if (fightStartInstant == null)
            {
                fightStartInstant = Instant.now();
            }
        }
    }

    private void onVardorvisDefeated()
    {
        if (fightStartInstant != null)
        {
            lastKillDuration = Duration.between(fightStartInstant, Instant.now());
        }
        boolean anyPrayerActive = isAnyOverheadOrMeleePrayerActive();
        boolean deferPrayerDisable = isFullAutomationActive()
                && config != null
                && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF;
        resetFightOnly();
        fightAutomation.onBossDefeated(totalTicks, config);
        if (anyPrayerActive)
        {
            postKillPrayerReminder = true;
        }
        if (!deferPrayerDisable)
        {
            handlePostKillPrayerDisable();
        }
    }

    private void pruneAndUpdateHeadProjectiles()
    {
        if (headGazeTelegraphTicks > 0)
        {
            headGazeTelegraphTicks--;
            if (headGazeTelegraphTicks <= 0)
            {
                headGazeTelegraphPrayer = null;
            }
        }

        if (headProjectiles.isEmpty())
        {
            return;
        }

        Set<Projectile> liveProjectiles = new HashSet<>();
        for (Projectile p : client.getProjectiles())
        {
            if (p != null)
            {
                liveProjectiles.add(p);
            }
        }

        boolean projectileLanded = false;
        Prayer landedPrayer = null;
        Iterator<TrackedHeadProjectile> it = headProjectiles.iterator();
        while (it.hasNext())
        {
            TrackedHeadProjectile tracked = it.next();
            Projectile p = tracked.getProjectile();
            if (!liveProjectiles.contains(p) || p.getRemainingCycles() <= 0)
            {
                landedPrayer = tracked.getRequiredPrayer();
                it.remove();
                projectileLanded = true;
            }
        }

        if (projectileLanded)
        {
            attackTicks = 2;
            headGazeTelegraphPrayer = null;
            headGazeTelegraphTicks = 0;
            telegraphReadyTick = -1;
            lateHeadGazeUntilTick = -1;
            if (headProjectiles.isEmpty()
                    && landedPrayer != null
                    && isFullAutomationActive()
                    && config != null
                    && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF
                    && fightAutomation.getHumanizer().shouldLazyRevertHeadGaze(
                            config.humanizationProfile(), variant, attackTicks))
            {
                lazyRevertUntilTick = totalTicks + 1;
                lazyRevertPrayer = landedPrayer;
            }
        }
    }

    private void beginStrangleQte()
    {
        strangleActive = true;
        strangleTicksRemaining = variant.getStrangleTicks();
        zeroSporeTicks = 0;
        triggerMechanicSoundAlert();
    }

    private void updateStrangleQteState()
    {
        Widget qteMain = client.getWidget(InterfaceID.VardorvisQte.MAIN);
        Widget qteUniverse = client.getWidget(InterfaceID.VardorvisQte.UNIVERSE);
        boolean widgetVisible = (qteMain != null && !qteMain.isHidden())
                || (qteUniverse != null && !qteUniverse.isHidden());

        int count = 0;
        for (int widgetId : STRANGLE_QTE_SPORE_WIDGET_IDS)
        {
            Widget spore = client.getWidget(widgetId);
            if (isSporeWidgetActive(spore))
            {
                count++;
                widgetVisible = true;
            }
        }
        activeSporeCount = count;

        if (widgetVisible && !strangleActive && count > 0)
        {
            beginStrangleQte();
            return;
        }

        if (!strangleActive)
        {
            return;
        }

        if (strangleTicksRemaining > 0)
        {
            strangleTicksRemaining--;
        }

        if (!widgetVisible)
        {
            strangleActive = false;
            strangleTicksRemaining = 0;
            activeSporeCount = 0;
            zeroSporeTicks = 0;
            return;
        }

        if (count == 0)
        {
            zeroSporeTicks++;
            if (zeroSporeTicks >= 2)
            {
                strangleActive = false;
                strangleTicksRemaining = 0;
            }
        }
        else
        {
            zeroSporeTicks = 0;
        }
    }

    public static boolean isSporeWidgetActive(Widget spore)
    {
        if (spore == null || spore.isHidden())
        {
            return false;
        }
        Rectangle bounds = spore.getBounds();
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return false;
        }
        return spore.getAnimationId() != AnimationID.UI_VARDORVIS_QTE_SPORT_DEATH01;
    }

    private void refreshAxesAndSpikesAndSafeTiles()
    {
        spikeDangerTiles.clear();
        for (GraphicsObject obj : client.getTopLevelWorldView().getGraphicsObjects())
        {
            if (obj != null && SPIKE_SPOTANIM_IDS.contains(obj.getId()))
            {
                WorldPoint template = toTemplateWorldPoint(obj.getLocation());
                if (VardorvisArenaSolver.isInsideArena(template))
                {
                    spikeDangerTiles.add(template);
                }
            }
        }

        axeCurrentTiles.clear();
        axePathTiles.clear();
        Iterator<Map.Entry<NPC, TrackedAxe>> it = trackedAxes.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<NPC, TrackedAxe> entry = it.next();
            NPC npc = entry.getKey();
            TrackedAxe tracked = entry.getValue();
            if (npc == null || npc.isDead())
            {
                it.remove();
                continue;
            }
            tracked.ticksAlive++;
            WorldPoint swTemplate = toTemplateWorldPoint(npc.getWorldLocation());
            tracked.updatePosition(swTemplate);

            VardorvisArenaSolver.AxeSnapshot snap = tracked.toSnapshot();
            axeCurrentTiles.addAll(VardorvisArenaSolver.getFootprintTiles(snap.getSwTile(), snap.getSize()));
            axePathTiles.addAll(VardorvisArenaSolver.projectAxePathTiles(snap));
        }

        recommendedSafeTiles.clear();
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            playerInHazardDanger = false;
            return;
        }

        WorldPoint playerTemplate = toTemplateWorldPoint(local.getLocalLocation());
        if (playerTemplate == null || !VardorvisArenaSolver.isInsideArena(playerTemplate))
        {
            playerInHazardDanger = false;
            return;
        }

        playerInHazardDanger = spikeDangerTiles.contains(playerTemplate)
                || axeCurrentTiles.contains(playerTemplate)
                || axePathTiles.contains(playerTemplate);

        Set<WorldPoint> walkable = buildWalkableArenaTiles();
        lastWalkableArenaTiles = walkable;

        if (playerInHazardDanger || !spikeDangerTiles.isEmpty() || !axeCurrentTiles.isEmpty())
        {
            WorldPoint bossSw = vardorvisNpc != null ? toTemplateWorldPoint(vardorvisNpc.getWorldLocation()) : null;
            int bossSize = vardorvisNpc != null && vardorvisNpc.getTransformedComposition() != null
                    ? Math.max(1, vardorvisNpc.getTransformedComposition().getSize())
                    : 2;
            recommendedSafeTiles.addAll(VardorvisArenaSolver.findSafeDodgeTiles(
                    playerTemplate,
                    bossSw,
                    bossSize,
                    spikeDangerTiles,
                    axeCurrentTiles,
                    axePathTiles,
                    walkable,
                    2
            ));
        }
    }

    private Set<WorldPoint> buildWalkableArenaTiles()
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null || wv.getCollisionMaps() == null)
        {
            return VardorvisArenaSolver.getDefaultWalkableArenaTiles();
        }
        int plane = wv.getPlane();
        CollisionData[] maps = wv.getCollisionMaps();
        if (plane < 0 || plane >= maps.length || maps[plane] == null)
        {
            return VardorvisArenaSolver.getDefaultWalkableArenaTiles();
        }
        int[][] flags = maps[plane].getFlags();
        Set<WorldPoint> walkable = new LinkedHashSet<>();

        for (int x = VardorvisArenaSolver.ARENA_MIN_X; x <= VardorvisArenaSolver.ARENA_MAX_X; x++)
        {
            for (int y = VardorvisArenaSolver.ARENA_MIN_Y; y <= VardorvisArenaSolver.ARENA_MAX_Y; y++)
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
        return walkable.isEmpty() ? VardorvisArenaSolver.getDefaultWalkableArenaTiles() : walkable;
    }

    // =========================================================================
    // Coordinate Conversion Helpers (Instanced Arena Support)
    // =========================================================================

    public WorldPoint toTemplateWorldPoint(LocalPoint localPoint)
    {
        if (client == null || localPoint == null || client.getWorldView(localPoint.getWorldView()) == null)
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
        List<IncomingPrayerThreat> threats = new ArrayList<>(headProjectiles.size());
        for (TrackedHeadProjectile tracked : headProjectiles)
        {
            if (tracked.getProjectile() != null && tracked.getProjectile().getRemainingCycles() > 0)
            {
                threats.add(new IncomingPrayerThreat(
                        tracked.getRequiredPrayer(),
                        tracked.getProjectile().getRemainingCycles()
                ));
            }
        }
        return resolveRequiredOverheadPrayer(inActiveFight, threats, headGazeTelegraphPrayer);
    }

    public int getNextHeadImpactTicks()
    {
        int minCycles = Integer.MAX_VALUE;
        for (TrackedHeadProjectile tracked : headProjectiles)
        {
            if (tracked.getProjectile() != null && tracked.getProjectile().getRemainingCycles() > 0)
            {
                minCycles = Math.min(minCycles, tracked.getProjectile().getRemainingCycles());
            }
        }
        if (minCycles == Integer.MAX_VALUE)
        {
            return 0;
        }
        return Math.max(1, (minCycles + 29) / 30);
    }

    /**
     * Pure helper: resolves the required overhead protection prayer for the current fight state.
     */
    public static Prayer resolveRequiredOverheadPrayer(
            boolean inActiveFight,
            List<IncomingPrayerThreat> activeProjectiles,
            Prayer telegraphPrayer)
    {
        if (!inActiveFight)
        {
            return null;
        }
        if (activeProjectiles != null && !activeProjectiles.isEmpty())
        {
            IncomingPrayerThreat closest = null;
            for (IncomingPrayerThreat threat : activeProjectiles)
            {
                if (threat == null || threat.getPrayer() == null || threat.getRemainingCycles() <= 0)
                {
                    continue;
                }
                if (closest == null || threat.getRemainingCycles() < closest.getRemainingCycles())
                {
                    closest = threat;
                }
            }
            if (closest != null)
            {
                return closest.getPrayer();
            }
        }
        if (telegraphPrayer != null)
        {
            return telegraphPrayer;
        }
        return Prayer.PROTECT_FROM_MELEE;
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

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        boolean autoFight = isFullAutomationActive();
        boolean humanizedAuto = autoFight && config.humanizationProfile() != VardorvisConfig.HumanizationProfile.OFF;
        java.util.function.BooleanSupplier combatGuard = () -> client.getGameState() == GameState.LOGGED_IN
                && HelperPrayerDebouncer.isPlayerAlive(client)
                && isFullAutomationActive()
                && inActiveFight;

        if (config.autoSwitchPrayers() || autoFight)
        {
            Prayer targetOverhead = getRequiredOverheadPrayer();
            if (humanizedAuto)
            {
                if (totalTicks < lateHeadGazeUntilTick && targetOverhead == Prayer.PROTECT_FROM_MISSILES)
                {
                    targetOverhead = Prayer.PROTECT_FROM_MELEE;
                }
                else if (headProjectiles.isEmpty() && headGazeTelegraphPrayer != null && totalTicks < telegraphReadyTick)
                {
                    targetOverhead = Prayer.PROTECT_FROM_MELEE;
                }
                else if (headProjectiles.isEmpty()
                        && lazyRevertPrayer != null
                        && totalTicks <= lazyRevertUntilTick
                        && attackTicks >= 2)
                {
                    targetOverhead = lazyRevertPrayer;
                }
                else if (totalTicks > lazyRevertUntilTick)
                {
                    lazyRevertPrayer = null;
                }
            }
            Rs2PrayerEnum targetRs2Prayer = toRs2PrayerEnum(targetOverhead);
            if (targetRs2Prayer != null
                    && client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, targetRs2Prayer);
                if (humanizedAuto)
                {
                    boolean isHeadGaze = targetOverhead == Prayer.PROTECT_FROM_MISSILES
                            || targetOverhead == Prayer.PROTECT_FROM_MAGIC;
                    fightAutomation.tryHumanizedPrayerToggle(
                            client,
                            clientThread,
                            config,
                            targetRs2Prayer,
                            true,
                            active,
                            tick,
                            isHeadGaze,
                            variant,
                            combatGuard);
                }
                else
                {
                    prayerDebouncer.tryToggle(targetRs2Prayer, true, active, tick);
                }
            }
        }

        if (config.autoOffensivePrayer() || autoFight)
        {
            Rs2PrayerEnum bestMelee = offensivePrayerSelector.get();
            if (bestMelee != null && client.getRealSkillLevel(Skill.PRAYER) >= bestMelee.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, bestMelee);
                if (humanizedAuto)
                {
                    fightAutomation.tryHumanizedPrayerToggle(
                            client,
                            clientThread,
                            config,
                            bestMelee,
                            true,
                            active,
                            tick,
                            false,
                            variant,
                            combatGuard);
                }
                else
                {
                    prayerDebouncer.tryToggle(bestMelee, true, active, tick);
                }
            }
        }
    }

    private void handleAutoEatFood()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN || isFullAutomationActive())
        {
            return;
        }

        boolean playerAlive = HelperPrayerDebouncer.isPlayerAlive(client);
        boolean bossDead = vardorvisNpc != null && vardorvisNpc.isDead();
        boolean uiBusy = client.isMenuOpen() || client.isWidgetSelected();
        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);

        if (!shouldAttemptAutoEat(
                config.autoEatFood(),
                inActiveFight,
                playerAlive,
                bossDead,
                uiBusy,
                currentHp,
                maxHp,
                config.autoEatHpThreshold(),
                totalTicks,
                lastFoodEatTick))
        {
            return;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null)
        {
            return;
        }

        int preferredFoodId = config.foodType() != null ? config.foodType().getItemId() : -1;
        VardorvisFightAutomation.ItemSlot foodSlot = findBestAutoEatFoodSlot(
                inv.getItems(),
                preferredFoodId,
                client::getItemDefinition);
        if (foodSlot == null)
        {
            return;
        }

        ItemComposition comp = client.getItemDefinition(foodSlot.getItemId());
        String target = (comp != null && comp.getName() != null && !comp.getName().isEmpty())
                ? "<col=ff9040>" + comp.getName() + "</col>"
                : "";

        if (clientInvoker.invokeInventoryAction(
                client,
                foodSlot.getSlot(),
                foodSlot.getItemId(),
                "Eat",
                target,
                2))
        {
            lastFoodEatTick = totalTicks;
        }
    }

    /**
     * Pure helper: finds the best safe edible food slot in inventory
     * (configured primary food -> ranked hard food -> Cooked Karambwan -> any safe unnoted "Eat" item).
     */
    public static VardorvisFightAutomation.ItemSlot findBestAutoEatFoodSlot(
            Item[] inventoryItems,
            int preferredFoodId,
            IntFunction<ItemComposition> itemDefinitionLookup)
    {
        if (inventoryItems == null || inventoryItems.length == 0)
        {
            return null;
        }

        VardorvisFightAutomation.ItemSlot hardFood = VardorvisFightAutomation.findBestHardFoodSlot(
                inventoryItems,
                preferredFoodId);
        if (hardFood != null)
        {
            return hardFood;
        }

        VardorvisFightAutomation.ItemSlot karambwan = VardorvisFightAutomation.findKarambwanSlot(inventoryItems);
        if (karambwan != null)
        {
            return karambwan;
        }

        if (itemDefinitionLookup == null)
        {
            return null;
        }

        for (int i = 0; i < inventoryItems.length; i++)
        {
            Item item = inventoryItems[i];
            if (item == null || item.getQuantity() <= 0 || item.getId() <= 0)
            {
                continue;
            }
            int itemId = item.getId();
            if (HAZARDOUS_EAT_ITEM_IDS.contains(itemId))
            {
                continue;
            }
            ItemComposition comp = itemDefinitionLookup.apply(itemId);
            if (comp == null || comp.getNote() == 799)
            {
                continue;
            }
            if (hasInventoryAction(comp.getInventoryActions(), "Eat"))
            {
                return new VardorvisFightAutomation.ItemSlot(i, itemId);
            }
        }
        return null;
    }

    private static boolean hasInventoryAction(String[] actions, String targetAction)
    {
        if (actions == null || targetAction == null)
        {
            return false;
        }
        for (String action : actions)
        {
            if (action != null && Text.removeTags(action).equalsIgnoreCase(targetAction))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Pure helper: evaluates whether an automatic food eat should be attempted this tick.
     */
    public static boolean shouldAttemptAutoEat(
            boolean enabled,
            boolean inActiveFight,
            boolean playerAlive,
            boolean isBossDead,
            boolean uiBusy,
            int currentHp,
            int maxHp,
            int threshold,
            int currentTick,
            int lastEatTick)
    {
        if (!enabled || !inActiveFight || !playerAlive || isBossDead || uiBusy)
        {
            return false;
        }
        int effectiveThreshold = Math.max(1, threshold);
        if (currentHp <= 0 || currentHp >= effectiveThreshold)
        {
            return false;
        }
        if (maxHp > 0 && currentHp >= maxHp)
        {
            return false;
        }
        return currentTick - lastEatTick >= FOOD_EAT_COOLDOWN_TICKS;
    }

    private void handleAutoDrinkPrayerPotion()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        boolean playerAlive = HelperPrayerDebouncer.isPlayerAlive(client);
        boolean bossDead = vardorvisNpc != null && vardorvisNpc.isDead();
        boolean uiBusy = client.isMenuOpen() || client.isWidgetSelected();
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);

        boolean autoFight = isFullAutomationActive();
        boolean prayerDrinkEnabled = config.autoDrinkPrayerPotion() || autoFight;
        if (autoFight && !fightAutomation.canDrinkPotion(totalTicks))
        {
            return;
        }

        if (!shouldAttemptPrayerPotionDrink(
                prayerDrinkEnabled,
                inActiveFight,
                playerAlive,
                bossDead,
                strangleActive,
                uiBusy,
                currentPrayer,
                maxPrayer,
                config.autoDrinkPrayerThreshold(),
                totalTicks,
                lastPrayerPotionDrinkTick))
        {
            return;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null)
        {
            return;
        }

        PrayerPotionSlot potionSlot = findBestPrayerPotionSlot(inv.getItems());
        if (potionSlot == null)
        {
            return;
        }

        ItemComposition comp = client.getItemDefinition(potionSlot.getItemId());
        String target = (comp != null && comp.getName() != null && !comp.getName().isEmpty())
                ? "<col=ff9040>" + comp.getName() + "</col>"
                : "";

        if (clientInvoker.invokeInventoryAction(
                client,
                potionSlot.getSlot(),
                potionSlot.getItemId(),
                "Drink",
                target,
                2))
        {
            lastPrayerPotionDrinkTick = totalTicks;
            fightAutomation.recordPotionDrinkTick(totalTicks);
        }
    }

    /**
     * Pure helper: finds the highest-priority, lowest-dose prayer-restoring potion in inventory.
     */
    public static PrayerPotionSlot findBestPrayerPotionSlot(Item[] inventoryItems)
    {
        if (inventoryItems == null || inventoryItems.length == 0)
        {
            return null;
        }

        int bestSlot = -1;
        int bestItemId = -1;
        int bestRank = Integer.MAX_VALUE;

        for (int i = 0; i < inventoryItems.length; i++)
        {
            Item item = inventoryItems[i];
            if (item == null || item.getQuantity() <= 0)
            {
                continue;
            }
            Integer rank = PRAYER_POTION_PRIORITY_RANK.get(item.getId());
            if (rank != null && rank < bestRank)
            {
                bestRank = rank;
                bestSlot = i;
                bestItemId = item.getId();
            }
        }

        return bestSlot >= 0 ? new PrayerPotionSlot(bestSlot, bestItemId) : null;
    }

    /**
     * Pure helper: evaluates whether an automatic prayer potion sip should be attempted this tick.
     */
    public static boolean shouldAttemptPrayerPotionDrink(
            boolean enabled,
            boolean inActiveFight,
            boolean playerAlive,
            boolean isBossDead,
            boolean isStrangleActive,
            boolean uiBusy,
            int currentPrayer,
            int maxPrayer,
            int threshold,
            int currentTick,
            int lastDrinkTick)
    {
        if (!enabled || !inActiveFight || !playerAlive || isBossDead || isStrangleActive || uiBusy)
        {
            return false;
        }
        int effectiveThreshold = Math.max(1, threshold);
        if (currentPrayer < 0 || currentPrayer >= effectiveThreshold)
        {
            return false;
        }
        if (maxPrayer > 0 && currentPrayer >= maxPrayer)
        {
            return false;
        }
        return currentTick - lastDrinkTick >= PRAYER_POTION_DRINK_COOLDOWN_TICKS;
    }

    private void handleAutoThrall()
    {
        if (config == null || (!config.autoCastThrall() && !isFullAutomationActive())
                || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (!inActiveFight || vardorvisNpc == null)
        {
            return;
        }

        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        boolean hasBookOfTheDead = HelperRunePouchUtil.countItemInContainer(inv, ItemID.BOOK_OF_THE_DEAD) > 0
                || HelperRunePouchUtil.countItemInContainer(equip, ItemID.BOOK_OF_THE_DEAD) > 0;

        if (!shouldAttemptThrallCast(
                inActiveFight,
                vardorvisNpc.isDead(),
                strangleActive,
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
                thrallRuneChecker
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

        if (clientInvoker.invokeSpellWidget(client, componentId, targetThrall.getName()))
        {
            lastThrallCastTick = totalTicks;
        }
    }

    private void handlePostKillPrayerDisable()
    {
        if (config == null || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        boolean autoFight = isFullAutomationActive();
        if ((!config.autoDisablePrayersOnKill() && !autoFight)
                || (!config.autoSwitchPrayers() && !config.autoOffensivePrayer() && !autoFight))
        {
            return;
        }

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        prayerDebouncer.disableActivePrayers(client, tick);
        postKillPrayerReminder = false;
    }

    private boolean isAnyOverheadOrMeleePrayerActive()
    {
        if (client == null)
        {
            return false;
        }
        return client.isPrayerActive(Prayer.PROTECT_FROM_MELEE)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)
                || client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)
                || Rs2Prayer.isMeleePrayerActive();
    }

    public static boolean shouldAttemptThrallCast(
            boolean inActiveFight,
            boolean isBossDead,
            boolean isStrangleActive,
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
        if (!inActiveFight || isBossDead || isStrangleActive)
        {
            return false;
        }
        if (thrallActiveOrCooldown)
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
    public void onWidgetLoaded(WidgetLoaded event)
    {
        bankInterface.onWidgetLoaded(event);
        if (event.getGroupId() == InterfaceID.VARDORVIS_QTE)
        {
            activateFightIfNeeded();
            beginStrangleQte();
            if (isFullAutomationActive())
            {
                fightAutomation.handleStrangleQteIfEnabled(client, config, this, clientInvoker, totalTicks);
            }
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        bankInterface.onWidgetClosed(event);
        if (event.getGroupId() == InterfaceID.VARDORVIS_QTE)
        {
            strangleActive = false;
            strangleTicksRemaining = 0;
            activeSporeCount = 0;
            zeroSporeTicks = 0;
        }
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (event == null || !VardorvisConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        if (VardorvisConfig.KEY_AUTOMATE_FIGHT.equals(event.getKey()))
        {
            if ("true".equalsIgnoreCase(event.getNewValue()))
            {
                automationStoppedOverride = false;
            }
            else
            {
                automationEngagedInArena = false;
                fightAutomation.reset();
            }
        }
        else if (VardorvisConfig.KEY_HUMANIZATION_PROFILE.equals(event.getKey()))
        {
            fightAutomation.onHumanizationConfigChanged(config);
        }
    }
}
