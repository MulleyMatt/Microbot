package net.runelite.client.plugins.microbot.leviathan;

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
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanFlashOverlay;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanHudOverlay;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanSceneOverlay;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanWidgetOverlay;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Leviathan Helper",
        description = "Interactive Desert Treasure II, Post-Quest & Awakened Leviathan helper: orb prayer queue & auto-flicking, melee bite ring, boulder & Smoke Blast hiding tiles, stunned backside zone, Abyssal Pathfinder aura, Awakened Tornado, opt-in offensive prayer & Shift-Walk swap, and 1-click Bank & GE filters",
        tags = {"user", "helper", "leviathan", "dt2", "desert treasure", "boss", "pvm", "quest", "overlay", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class LeviathanPlugin extends Plugin
{
    public static final Set<Integer> ACTIVE_LEVIATHAN_IDS = ImmutableSet.of(
            NpcID.LEVIATHAN,
            NpcID.LEVIATHAN_QUEST
    );

    public static final Set<Integer> ALL_LEVIATHAN_IDS = ImmutableSet.of(
            NpcID.LEVIATHAN,
            NpcID.LEVIATHAN_QUEST,
            NpcID.LEVIATHAN_CUTSCENE,
            NpcID.LEVIATHAN_CUTSCENE_FAKE,
            NpcID.LEVIATHAN_TRANSMOG
    );

    public static final Set<Integer> FALLING_ROCK_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60_SMALL,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90_SMALL,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_120,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_BREAK_01,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_BREAK_02,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_STAY_01,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_STAY_02,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_STAY_03,
            SpotanimID.SPOTANIM_BRAIN_01_FALLING_STAY_04,
            SpotanimID.DT2_LEVIATHAN_BOMB01
    );

    public static final Set<Integer> LIGHTNING_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.VFX_LEVIATHAN_360_GROUND,
            SpotanimID.VFX_LEVIATHAN_360_LIGHTNING,
            SpotanimID.BEAM_360_ATTACK_VFX_01
    );

    public static final Set<Integer> ORB_IMPACT_SPOTANIM_IDS = ImmutableSet.of(
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01,
            SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01_SMALL
    );

    public static final int LOW_PRAYER_ALERT_COOLDOWN_TICKS = 8;
    public static final int MECHANIC_ALERT_COOLDOWN_TICKS = 3;
    public static final int SMOKE_BLAST_TOTAL_ROCKS = 10;

    private static final int BLOCKED_TILE_MASK =
            CollisionDataFlag.BLOCK_MOVEMENT_FULL
                    | CollisionDataFlag.BLOCK_MOVEMENT_OBJECT
                    | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR;

    /**
     * Pure snapshot of an airborne Leviathan orb for prayer priority & queue ordering.
     */
    @Value
    public static class IncomingOrbThreat
    {
        Prayer prayer;
        int remainingCycles;
        int spawnOrder;
    }

    /**
     * Runtime tracked airborne Leviathan orb projectile.
     */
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
    private LeviathanConfig config;

    @Inject
    private LeviathanSupplyCalculator supplyCalculator;

    @Inject
    private LeviathanBankInterface bankInterface;

    @Inject
    private LeviathanGrandExchangeInterface geInterface;

    @Inject
    private LeviathanHudOverlay hudOverlay;

    @Inject
    private LeviathanSceneOverlay sceneOverlay;

    @Inject
    private LeviathanPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private LeviathanWidgetOverlay widgetOverlay;

    @Inject
    private LeviathanFlashOverlay flashOverlay;

    @Getter
    private NPC leviathanNpc;

    @Getter
    private NPC pathfinderNpc;

    @Getter
    private NPC tornadoNpc;

    @Getter
    private boolean inLeviathanArena;

    @Getter
    private boolean inActiveFight;

    @Getter
    private LeviathanVariant variant = LeviathanVariant.NORMAL;

    @Getter
    private LeviathanPhase phase = LeviathanPhase.IDLE;

    @Getter
    private LeviathanPhase.PredictedSpecial predictedNextSpecial = LeviathanPhase.PredictedSpecial.UNKNOWN;

    @Getter
    private int estimatedHp = -1;

    @Getter
    private boolean enraged;

    @Getter
    private int stunTicksRemaining;

    @Getter
    private int smokeBlastBoulderCount;

    @Getter
    private boolean smokeBlastExplosionImminent;

    @Getter
    private int totalTicks;

    @Getter
    private final List<TrackedOrb> trackedOrbs = new ArrayList<>();

    @Getter
    private Prayer lastOrbPrayer;

    @Getter
    private final Set<WorldPoint> boulderTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> fallingRockTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> lightningTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> meleeBiteRingTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> backsideAttackTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> smokeBlastSafeTiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> pathfinderAoETiles = new LinkedHashSet<>();

    @Getter
    private final Set<WorldPoint> tornadoDangerTiles = new LinkedHashSet<>();

    @Getter
    private final List<WorldPoint> recommendedSafeTiles = new ArrayList<>();

    @Getter
    private boolean playerInMeleeBiteRange;

    @Getter
    private boolean playerInHazardDanger;

    @Getter
    private boolean playerShieldedFromSmokeBlast;

    @Getter
    private boolean playerInsidePathfinder;

    @Getter
    private boolean postKillPrayerReminder;

    @Getter
    private boolean questExitReminder;

    private int orbSequenceCounter;
    private Instant fightStartInstant;
    private Duration lastKillDuration;

    private int lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
    private int lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;

    private Prayer expectedActiveOverhead;
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();
    Function<LeviathanConfig.OffensivePrayerMode, Rs2PrayerEnum> offensivePrayerSelector =
            style -> style == LeviathanConfig.OffensivePrayerMode.MAGIC
                    ? Rs2Prayer.getBestMagePrayer()
                    : Rs2Prayer.getBestRangePrayer();

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    @Provides
    LeviathanConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(LeviathanConfig.class);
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
        leviathanNpc = null;
        pathfinderNpc = null;
        tornadoNpc = null;
        inLeviathanArena = false;
        inActiveFight = false;
        variant = LeviathanVariant.NORMAL;
        phase = LeviathanPhase.IDLE;
        predictedNextSpecial = LeviathanPhase.PredictedSpecial.UNKNOWN;
        estimatedHp = -1;
        enraged = false;
        stunTicksRemaining = 0;
        smokeBlastBoulderCount = 0;
        smokeBlastExplosionImminent = false;
        totalTicks = 0;
        orbSequenceCounter = 0;
        trackedOrbs.clear();
        lastOrbPrayer = null;
        boulderTiles.clear();
        fallingRockTiles.clear();
        lightningTiles.clear();
        meleeBiteRingTiles.clear();
        backsideAttackTiles.clear();
        smokeBlastSafeTiles.clear();
        pathfinderAoETiles.clear();
        tornadoDangerTiles.clear();
        recommendedSafeTiles.clear();
        playerInMeleeBiteRange = false;
        playerInHazardDanger = false;
        playerShieldedFromSmokeBlast = false;
        playerInsidePathfinder = false;
        postKillPrayerReminder = false;
        questExitReminder = false;
        fightStartInstant = null;
        lastKillDuration = null;
        lastLowPrayerAlertTick = -LOW_PRAYER_ALERT_COOLDOWN_TICKS;
        lastMechanicAlertTick = -MECHANIC_ALERT_COOLDOWN_TICKS;
        expectedActiveOverhead = null;
        prayerDebouncer.reset();
        projectileTracker.clear();
    }

    private void resetFightOnly()
    {
        inActiveFight = false;
        phase = LeviathanPhase.IDLE;
        predictedNextSpecial = LeviathanPhase.PredictedSpecial.UNKNOWN;
        estimatedHp = -1;
        enraged = false;
        stunTicksRemaining = 0;
        smokeBlastBoulderCount = 0;
        smokeBlastExplosionImminent = false;
        orbSequenceCounter = 0;
        trackedOrbs.clear();
        lastOrbPrayer = null;
        boulderTiles.clear();
        fallingRockTiles.clear();
        lightningTiles.clear();
        meleeBiteRingTiles.clear();
        backsideAttackTiles.clear();
        smokeBlastSafeTiles.clear();
        pathfinderAoETiles.clear();
        tornadoDangerTiles.clear();
        recommendedSafeTiles.clear();
        playerInMeleeBiteRange = false;
        playerInHazardDanger = false;
        playerShieldedFromSmokeBlast = false;
        playerInsidePathfinder = false;
        pathfinderNpc = null;
        tornadoNpc = null;
        fightStartInstant = null;
        expectedActiveOverhead = null;
        prayerDebouncer.reset();
        projectileTracker.clear();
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
            trackedOrbs.clear();
            prayerDebouncer.reset();
            projectileTracker.clear();
            boulderTiles.clear();
            fallingRockTiles.clear();
            lightningTiles.clear();
            meleeBiteRingTiles.clear();
            backsideAttackTiles.clear();
            smokeBlastSafeTiles.clear();
            pathfinderAoETiles.clear();
            tornadoDangerTiles.clear();
            recommendedSafeTiles.clear();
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
        if (ALL_LEVIATHAN_IDS.contains(id))
        {
            leviathanNpc = npc;
            updateVariantFromNpcId(id);
            inLeviathanArena = true;
            if (ACTIVE_LEVIATHAN_IDS.contains(id))
            {
                postKillPrayerReminder = false;
                questExitReminder = false;
            }
            return;
        }

        if (id == NpcID.LEVIATHAN_BUFF_NPC)
        {
            pathfinderNpc = npc;
            enraged = true;
            phase = LeviathanPhase.ENRAGE;
            stunTicksRemaining = 0;
            triggerMechanicSoundAlert();
            return;
        }

        if (id == NpcID.LEVIATHAN_TORNADO)
        {
            tornadoNpc = npc;
            variant = LeviathanVariant.AWAKENED;
            triggerMechanicSoundAlert();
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
        if (ALL_LEVIATHAN_IDS.contains(id))
        {
            leviathanNpc = npc;
            updateVariantFromNpcId(id);
            if (ACTIVE_LEVIATHAN_IDS.contains(id))
            {
                postKillPrayerReminder = false;
                questExitReminder = false;
            }
        }
        else if (id == NpcID.LEVIATHAN_BUFF_NPC)
        {
            pathfinderNpc = npc;
            enraged = true;
            phase = LeviathanPhase.ENRAGE;
        }
        else if (id == NpcID.LEVIATHAN_TORNADO)
        {
            tornadoNpc = npc;
            variant = LeviathanVariant.AWAKENED;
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
        if (npc == leviathanNpc)
        {
            if (inActiveFight)
            {
                onLeviathanDefeated();
            }
            leviathanNpc = null;
        }
        else if (npc == pathfinderNpc)
        {
            pathfinderNpc = null;
            pathfinderAoETiles.clear();
        }
        else if (npc == tornadoNpc)
        {
            tornadoNpc = null;
            tornadoDangerTiles.clear();
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (event.getActor() == null || event.getActor() != leviathanNpc)
        {
            return;
        }
        int anim = leviathanNpc.getAnimation();
        if (anim == AnimationID.NPC_LEVIATHAN_01_PROJECTILE_START_01
                || anim == AnimationID.NPC_LEVIATHAN_01_PROJECTILE_LOOP_01
                || anim == AnimationID.NPC_LEVIATHAN_01_PROJECTILE_END_01
                || anim == AnimationID.NPC_LEVIATHAN_01_PROJECTILE_SINGLE_01)
        {
            activateFightIfNeeded();
            if (phase != LeviathanPhase.LIGHTNING_BARRAGE && phase != LeviathanPhase.SMOKE_BLAST)
            {
                phase = enraged ? LeviathanPhase.ENRAGE : LeviathanPhase.VOLLEY;
            }
            stunTicksRemaining = 0;
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_STUN_01
                || anim == AnimationID.NPC_LEVIATHAN_01_STUN_IDLE)
        {
            activateFightIfNeeded();
            if (phase != LeviathanPhase.STUNNED)
            {
                stunTicksRemaining = variant.getStunTicks();
                triggerMechanicSoundAlert();
            }
            phase = LeviathanPhase.STUNNED;
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_360_START
                || anim == AnimationID.NPC_LEVIATHAN_01_360_LOOP)
        {
            activateFightIfNeeded();
            if (phase != LeviathanPhase.LIGHTNING_BARRAGE)
            {
                triggerMechanicSoundAlert();
            }
            phase = LeviathanPhase.LIGHTNING_BARRAGE;
            stunTicksRemaining = 0;
            smokeBlastExplosionImminent = false;
            predictedNextSpecial = LeviathanPhase.PredictedSpecial.SMOKE_BLAST;
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_360_END)
        {
            phase = enraged ? LeviathanPhase.ENRAGE : LeviathanPhase.VOLLEY;
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_SPIT_START
                || anim == AnimationID.NPC_LEVIATHAN_01_SPIT_LOOP)
        {
            activateFightIfNeeded();
            if (anim == AnimationID.NPC_LEVIATHAN_01_SPIT_START || phase != LeviathanPhase.SMOKE_BLAST)
            {
                smokeBlastBoulderCount = 0;
                smokeBlastExplosionImminent = false;
                triggerMechanicSoundAlert();
            }
            phase = LeviathanPhase.SMOKE_BLAST;
            stunTicksRemaining = 0;
            predictedNextSpecial = LeviathanPhase.PredictedSpecial.LIGHTNING_BARRAGE;
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_EXPLOSION_START)
        {
            activateFightIfNeeded();
            phase = LeviathanPhase.SMOKE_BLAST;
            smokeBlastExplosionImminent = true;
            triggerMechanicSoundAlert();
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_MELEE_01
                || anim == AnimationID.NPC_LEVIATHAN_01_MELEE_02)
        {
            activateFightIfNeeded();
        }
        else if (anim == AnimationID.NPC_LEVIATHAN_01_DEATH)
        {
            onLeviathanDefeated();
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
        Prayer required = prayerForProjectileId(p.getId());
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

        Prayer impactedStyle = null;
        if (local.hasSpotAnim(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01))
        {
            impactedStyle = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (local.hasSpotAnim(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01))
        {
            impactedStyle = Prayer.PROTECT_FROM_MELEE;
        }
        else if (local.hasSpotAnim(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01)
                || local.hasSpotAnim(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01_SMALL))
        {
            impactedStyle = Prayer.PROTECT_FROM_MAGIC;
        }

        if (impactedStyle == null || trackedOrbs.isEmpty())
        {
            return;
        }

        TrackedOrb front = getFrontTrackedOrb();
        if (front != null && front.getRequiredPrayer() == impactedStyle
                && front.getProjectile() != null && front.getProjectile().getRemainingCycles() <= 15)
        {
            trackedOrbs.remove(front);
            handleAutoOverheadPrayer();
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        GraphicsObject obj = event.getGraphicsObject();
        if (obj == null || !inLeviathanArena)
        {
            return;
        }
        int id = obj.getId();
        WorldPoint template = toTemplateWorldPoint(obj.getLocation());
        if (template == null)
        {
            return;
        }

        if (FALLING_ROCK_SPOTANIM_IDS.contains(id))
        {
            fallingRockTiles.add(template);
            if (phase == LeviathanPhase.SMOKE_BLAST && smokeBlastBoulderCount < SMOKE_BLAST_TOTAL_ROCKS)
            {
                smokeBlastBoulderCount++;
            }
        }
        else if (LIGHTNING_SPOTANIM_IDS.contains(id))
        {
            lightningTiles.add(template);
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        GameObject obj = event.getGameObject();
        if (obj == null || !inLeviathanArena)
        {
            return;
        }
        if (obj.getId() == ObjectID1.LEVIATHAN_RUBBLE)
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null)
            {
                boulderTiles.add(template);
                updateFirstSpecialPrediction();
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
        if (obj.getId() == ObjectID1.LEVIATHAN_RUBBLE)
        {
            WorldPoint template = toTemplateWorldPoint(obj.getWorldLocation());
            if (template != null)
            {
                boulderTiles.remove(template);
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
            variant = LeviathanVariant.AWAKENED;
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !inActiveFight || trackedOrbs.isEmpty())
        {
            return;
        }
        if (pruneExpiredOrbs())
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

        if (!inLeviathanArena)
        {
            if (inActiveFight)
            {
                resetFightOnly();
            }
            return;
        }

        syncExpectedActiveOverhead();
        refreshLeviathanState();
        projectileTracker.pruneExpired();
        pruneExpiredOrbs();
        refreshSceneHazardsAndSafeTiles();

        if (stunTicksRemaining > 0 && phase == LeviathanPhase.STUNNED)
        {
            stunTicksRemaining--;
            if (stunTicksRemaining == 0)
            {
                phase = enraged ? LeviathanPhase.ENRAGE : LeviathanPhase.VOLLEY;
            }
        }

        if (inActiveFight)
        {
            handleAutoPrayers();
            checkLowPrayerAlert();
        }
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (config == null || client == null || !config.shiftClickWalkHere() || !inLeviathanArena)
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        if (client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            swapWalkHereOverLeviathan(client.getMenu());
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

    private void updateVariantFromNpcId(int npcId)
    {
        if (config != null && config.forceAwakenedMode())
        {
            variant = LeviathanVariant.AWAKENED;
            return;
        }
        if (npcId == NpcID.LEVIATHAN_QUEST || npcId == NpcID.LEVIATHAN_CUTSCENE || npcId == NpcID.LEVIATHAN_CUTSCENE_FAKE)
        {
            variant = LeviathanVariant.QUEST;
        }
        else if (variant != LeviathanVariant.AWAKENED)
        {
            variant = LeviathanVariant.NORMAL;
        }
    }

    private void refreshArenaPresence()
    {
        Player local = client.getLocalPlayer();
        boolean npcPresent = leviathanNpc != null;
        if (!npcPresent && local != null)
        {
            for (NPC npc : client.getTopLevelWorldView().npcs())
            {
                if (npc == null)
                {
                    continue;
                }
                if (ALL_LEVIATHAN_IDS.contains(npc.getId()))
                {
                    leviathanNpc = npc;
                    updateVariantFromNpcId(npc.getId());
                    npcPresent = true;
                }
                else if (npc.getId() == NpcID.LEVIATHAN_BUFF_NPC)
                {
                    pathfinderNpc = npc;
                }
                else if (npc.getId() == NpcID.LEVIATHAN_TORNADO)
                {
                    tornadoNpc = npc;
                }
            }
        }

        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;
        boolean inCoords = LeviathanArenaSolver.isInLeviathanZone(playerTemplate);
        inLeviathanArena = npcPresent || inCoords;
    }

    private void refreshLeviathanState()
    {
        if (config != null && config.forceAwakenedMode())
        {
            variant = LeviathanVariant.AWAKENED;
        }

        if (leviathanNpc == null || leviathanNpc.isDead())
        {
            return;
        }

        int ratio = leviathanNpc.getHealthRatio();
        int scale = leviathanNpc.getHealthScale();
        int est = variant.estimateHp(ratio, scale);
        if (est >= 0)
        {
            estimatedHp = est;
            boolean nowEnraged = variant.isEnraged((double) ratio / scale);
            if (nowEnraged && !enraged)
            {
                enraged = true;
                phase = LeviathanPhase.ENRAGE;
                stunTicksRemaining = 0;
                triggerMechanicSoundAlert();
            }
        }

        Player local = client.getLocalPlayer();
        boolean activeId = ACTIVE_LEVIATHAN_IDS.contains(leviathanNpc.getId());
        boolean interacting = local != null && (leviathanNpc.getInteracting() == local || local.getInteracting() == leviathanNpc);
        boolean animActive = leviathanNpc.getAnimation() != -1
                && leviathanNpc.getAnimation() != AnimationID.NPC_LEVIATHAN_01_IDLE_01
                && leviathanNpc.getAnimation() != AnimationID.NPC_LEVIATHAN_01_IDLE_02;
        boolean damaged = est >= 0 && est < variant.getMaxHp();
        boolean hazardsActive = !trackedOrbs.isEmpty() || pathfinderNpc != null || tornadoNpc != null;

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
            questExitReminder = false;
            if (phase == LeviathanPhase.IDLE)
            {
                phase = enraged ? LeviathanPhase.ENRAGE : LeviathanPhase.VOLLEY;
            }
            if (fightStartInstant == null)
            {
                fightStartInstant = Instant.now();
            }
        }
    }

    private void onLeviathanDefeated()
    {
        if (fightStartInstant != null)
        {
            lastKillDuration = Duration.between(fightStartInstant, Instant.now());
        }
        boolean wasQuest = variant == LeviathanVariant.QUEST;
        boolean anyPrayerActive = isAnyCombatPrayerActive();
        resetFightOnly();
        if (wasQuest)
        {
            questExitReminder = true;
        }
        if (anyPrayerActive)
        {
            postKillPrayerReminder = true;
        }
        handlePostKillPrayerDisable();
    }

    private boolean pruneExpiredOrbs()
    {
        if (trackedOrbs.isEmpty())
        {
            return false;
        }

        Set<Projectile> liveProjectiles = new HashSet<>();
        for (Projectile p : client.getProjectiles())
        {
            if (p != null)
            {
                liveProjectiles.add(p);
            }
        }

        boolean removed = false;
        Iterator<TrackedOrb> it = trackedOrbs.iterator();
        while (it.hasNext())
        {
            TrackedOrb orb = it.next();
            Projectile p = orb.getProjectile();
            if (p == null || !liveProjectiles.contains(p) || p.getRemainingCycles() <= 0)
            {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    private void refreshSceneHazardsAndSafeTiles()
    {
        fallingRockTiles.clear();
        lightningTiles.clear();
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
            if (FALLING_ROCK_SPOTANIM_IDS.contains(obj.getId()))
            {
                fallingRockTiles.add(template);
            }
            else if (LIGHTNING_SPOTANIM_IDS.contains(obj.getId()))
            {
                lightningTiles.add(template);
            }
        }

        scanSceneBoulders();
        updateFirstSpecialPrediction();

        WorldPoint bossSw = leviathanNpc != null ? toTemplateWorldPoint(leviathanNpc.getWorldLocation()) : null;
        int bossSize = getBossSize();

        meleeBiteRingTiles.clear();
        if (bossSw != null)
        {
            meleeBiteRingTiles.addAll(LeviathanArenaSolver.getMeleeBiteRingTiles(bossSw, bossSize));
        }

        pathfinderAoETiles.clear();
        if (pathfinderNpc != null && !pathfinderNpc.isDead())
        {
            WorldPoint pfSw = toTemplateWorldPoint(pathfinderNpc.getWorldLocation());
            int pfSize = pathfinderNpc.getTransformedComposition() != null
                    ? Math.max(1, pathfinderNpc.getTransformedComposition().getSize())
                    : 3;
            pathfinderAoETiles.addAll(LeviathanArenaSolver.getPathfinderAoETiles(
                    pfSw,
                    pfSize,
                    variant.getPathfinderAoeSize()
            ));
        }

        tornadoDangerTiles.clear();
        if (tornadoNpc != null && !tornadoNpc.isDead())
        {
            WorldPoint tornadoTemplate = toTemplateWorldPoint(tornadoNpc.getWorldLocation());
            tornadoDangerTiles.addAll(LeviathanArenaSolver.getTornadoDangerTiles(tornadoTemplate, 1));
        }

        Set<WorldPoint> walkable = buildWalkableArenaTiles();
        backsideAttackTiles.clear();
        if (phase == LeviathanPhase.STUNNED && leviathanNpc != null && bossSw != null)
        {
            backsideAttackTiles.addAll(LeviathanArenaSolver.computeBacksideAttackTiles(
                    bossSw,
                    bossSize,
                    leviathanNpc.getCurrentOrientation(),
                    walkable,
                    boulderTiles
            ));
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null ? toTemplateWorldPoint(local.getLocalLocation()) : null;

        smokeBlastSafeTiles.clear();
        if (phase == LeviathanPhase.SMOKE_BLAST && playerTemplate != null && bossSw != null && !boulderTiles.isEmpty())
        {
            Set<WorldPoint> combinedHazards = new LinkedHashSet<>(fallingRockTiles);
            combinedHazards.addAll(tornadoDangerTiles);
            smokeBlastSafeTiles.addAll(LeviathanArenaSolver.findSmokeBlastSafeTiles(
                    playerTemplate,
                    bossSw,
                    bossSize,
                    boulderTiles,
                    combinedHazards,
                    walkable,
                    4
            ));
        }

        if (playerTemplate == null)
        {
            playerInMeleeBiteRange = false;
            playerInHazardDanger = false;
            playerShieldedFromSmokeBlast = false;
            playerInsidePathfinder = true;
            recommendedSafeTiles.clear();
            return;
        }

        playerInMeleeBiteRange = bossSw != null && LeviathanArenaSolver.isInMeleeBiteRange(playerTemplate, bossSw, bossSize);
        playerInHazardDanger = fallingRockTiles.contains(playerTemplate)
                || lightningTiles.contains(playerTemplate)
                || tornadoDangerTiles.contains(playerTemplate);
        playerShieldedFromSmokeBlast = bossSw != null && LeviathanArenaSolver.isShieldedFromSmokeBlast(
                playerTemplate,
                bossSw,
                bossSize,
                boulderTiles
        );
        playerInsidePathfinder = pathfinderAoETiles.isEmpty() || pathfinderAoETiles.contains(playerTemplate);

        recommendedSafeTiles.clear();
        boolean needsDodge = playerInHazardDanger
                || (enraged && !pathfinderAoETiles.isEmpty() && !playerInsidePathfinder)
                || !fallingRockTiles.isEmpty()
                || !lightningTiles.isEmpty()
                || !tornadoDangerTiles.isEmpty();

        if (needsDodge && phase != LeviathanPhase.SMOKE_BLAST)
        {
            recommendedSafeTiles.addAll(LeviathanArenaSolver.findDynamicSafeTiles(
                    playerTemplate,
                    bossSw,
                    bossSize,
                    fallingRockTiles,
                    lightningTiles,
                    boulderTiles,
                    tornadoDangerTiles,
                    pathfinderAoETiles,
                    enraged,
                    walkable,
                    2
            ));
        }
    }

    private void scanSceneBoulders()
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
        boulderTiles.clear();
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
                    if (obj != null && obj.getId() == ObjectID1.LEVIATHAN_RUBBLE)
                    {
                        WorldPoint wp = toTemplateWorldPoint(obj.getWorldLocation());
                        if (wp != null)
                        {
                            boulderTiles.add(wp);
                        }
                    }
                }
            }
        }
    }

    private void updateFirstSpecialPrediction()
    {
        if (predictedNextSpecial != LeviathanPhase.PredictedSpecial.UNKNOWN
                || boulderTiles.isEmpty()
                || leviathanNpc == null
                || phase == LeviathanPhase.SMOKE_BLAST
                || phase == LeviathanPhase.LIGHTNING_BARRAGE)
        {
            return;
        }
        WorldPoint bossSw = toTemplateWorldPoint(leviathanNpc.getWorldLocation());
        predictedNextSpecial = LeviathanArenaSolver.predictFirstSpecialFromDebris(
                bossSw,
                getBossSize(),
                boulderTiles
        );
    }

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
        WorldPoint playerTemplate = toTemplateWorldPoint(local.getLocalLocation());
        if (playerTemplate == null)
        {
            return Collections.emptySet();
        }

        Set<WorldPoint> walkable = new LinkedHashSet<>();
        int minX = Math.max(LeviathanArenaSolver.ZONE_MIN_X, playerTemplate.getX() - 18);
        int maxX = Math.min(LeviathanArenaSolver.ZONE_MAX_X, playerTemplate.getX() + 18);
        int minY = Math.max(LeviathanArenaSolver.ZONE_MIN_Y, playerTemplate.getY() - 18);
        int maxY = Math.min(LeviathanArenaSolver.ZONE_MAX_Y, playerTemplate.getY() + 18);

        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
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
        if (leviathanNpc != null && leviathanNpc.getTransformedComposition() != null)
        {
            return Math.max(1, leviathanNpc.getTransformedComposition().getSize());
        }
        return LeviathanArenaSolver.DEFAULT_BOSS_SIZE;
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

    public Prayer getRequiredOverheadPrayer()
    {
        return resolveRequiredOverheadPrayer(
                inActiveFight,
                getOrderedOrbThreats(),
                playerInMeleeBiteRange,
                phase,
                lastOrbPrayer
        );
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

    /**
     * Maps a Leviathan projectile ID (standard or small variant) to its required overhead Prayer.
     */
    public static Prayer prayerForProjectileId(int projectileId)
    {
        if (projectileId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01
                || projectileId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01_SMALL)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (projectileId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_RANGED_01
                || projectileId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_RANGED_01_SMALL)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (projectileId == SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MELEE_01)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        return null;
    }

    /**
     * Returns active orb threats ordered by earliest impact (smallest remainingCycles, tie-broken by spawnOrder).
     */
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

    /**
     * Pure helper: resolves the required overhead protection prayer for the current Leviathan fight state.
     */
    public static Prayer resolveRequiredOverheadPrayer(
            boolean inActiveFight,
            List<IncomingOrbThreat> activeOrbs,
            boolean inMeleeBiteRange,
            LeviathanPhase phase,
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
        if (inMeleeBiteRange && phase != LeviathanPhase.STUNNED)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (lastOrbPrayer != null)
        {
            return lastOrbPrayer;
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
     * Pure helper: resolves whether Ranged or Magic offensive prayer should be used based on config & equipped weapon.
     */
    public static LeviathanConfig.OffensivePrayerMode resolveOffensivePrayerStyle(
            LeviathanConfig.OffensivePrayerMode mode,
            String equippedWeaponName)
    {
        if (mode == LeviathanConfig.OffensivePrayerMode.RANGED || mode == LeviathanConfig.OffensivePrayerMode.MAGIC)
        {
            return mode;
        }
        if (equippedWeaponName != null && !equippedWeaponName.isEmpty())
        {
            String lower = equippedWeaponName.toLowerCase(Locale.ROOT);
            if (lower.contains("shadow")
                    || lower.contains("staff")
                    || lower.contains("wand")
                    || lower.contains("sceptre")
                    || lower.contains("trident")
                    || lower.contains("sanguinesti")
                    || lower.contains("eye of ayak"))
            {
                return LeviathanConfig.OffensivePrayerMode.MAGIC;
            }
        }
        return LeviathanConfig.OffensivePrayerMode.RANGED;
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

        if (config.autoOffensivePrayer())
        {
            LeviathanConfig.OffensivePrayerMode style = resolveOffensivePrayerStyle(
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

    private String getEquippedWeaponName()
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
    // Shift-Click "Walk Here" Menu Swap Over Leviathan
    // =========================================================================

    public static boolean swapWalkHereOverLeviathan(Menu root)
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
        if (!isLeviathanEntry(topEntry) || topEntry.getType() == MenuAction.WALK)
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

    private static boolean isLeviathanEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && ALL_LEVIATHAN_IDS.contains(npc.getId()))
        {
            return true;
        }
        return isLeviathanMenuTarget(entry.getTarget());
    }

    public static boolean isLeviathanMenuTarget(String target)
    {
        if (target == null || target.isEmpty())
        {
            return false;
        }
        String clean = Text.removeTags(target).toLowerCase(Locale.ROOT);
        return clean.contains("leviathan");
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
}
