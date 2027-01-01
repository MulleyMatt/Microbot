package net.runelite.client.plugins.microbot.madangel;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Constants;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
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
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelFlashOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelHudOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelSceneOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelWidgetOverlay;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

/**
 * Interactive helper plugin for Mad Angel (Wyrmscraig / Ardeaglais) covering both
 * Post-Quest (755 HP) and Fallen From Grace (565 HP) variants, Wyrmscraig travel,
 * Auchrie bank chest prep, CA trackers, and humanized silent micro-assists.
 */
@Slf4j
@PluginDescriptor(
        name = "Mad Angel Helper",
        description = "Guides Wyrmscraig travel, Auchrie bank chest, and Mad Angel with Smite parry timing, Sweep/Blast overlays, CA trackers, and humanized micro-assists",
        tags = {"user", "helper", "boss", "pvm", "wyrmscraig", "mad", "angel", "microbot"},
        enabledByDefault = false
)
public class MadAngelPlugin extends Plugin
{
    private static final int ALERT_REPEAT_TICKS = 8;
    private static final int BLOCKED_TILE_FLAG_MASK = CollisionDataFlag.BLOCK_MOVEMENT_FULL;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private MadAngelConfig config;

    @Inject
    private MadAngelSupplyCalculator supplyCalculator;

    @Inject
    private MadAngelBankInterface bankInterface;

    @Inject
    private MadAngelGrandExchangeInterface geInterface;

    @Inject
    private MadAngelHudOverlay hudOverlay;

    @Inject
    private MadAngelSceneOverlay sceneOverlay;

    @Inject
    private MadAngelPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private MadAngelWidgetOverlay widgetOverlay;

    @Inject
    private MadAngelFlashOverlay flashOverlay;

    @Getter
    private final MadAngelCombatTracker combatTracker = new MadAngelCombatTracker();
    @Getter
    private final MadAngelMicroAssistController microAssistController = new MadAngelMicroAssistController();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();

    // Cached state (written strictly on client thread, read safely by overlays)
    @Getter
    private volatile MadAngelStep currentStep = MadAngelStep.PREPARE_SUPPLIES;
    @Getter
    private volatile int totalTicks;
    @Getter
    private volatile boolean inWyrmscraig;
    @Getter
    private volatile boolean inCathedralRegion;
    @Getter
    private volatile boolean bankChestBuilt;
    @Getter
    private volatile boolean cliffShortcutMined;
    @Getter
    private volatile boolean hasSunstoneCrystal;
    @Getter
    private volatile int realConstructionLevel = 1;
    @Getter
    private volatile boolean hasCrystalSaw;
    @Getter
    private volatile boolean autoRetaliateOn;
    @Getter
    private volatile int specEnergy;
    @Getter
    private volatile int specActive;
    @Getter
    private volatile int currentPrayerPoints;
    @Getter
    private volatile boolean lowPrayerAlertActive;

    @Getter
    private volatile NPC activeBossNpc;
    @Getter
    private volatile NPC dormantBossNpc;
    @Getter
    private volatile WorldPoint bossTemplateSw;
    @Getter
    private volatile WorldPoint playerTemplateTile;
    @Getter
    private volatile MadAngelCombatTracker.OverheadDecision latestOverheadDecision = MadAngelCombatTracker.OverheadDecision.NONE;
    @Getter
    private volatile MadAngelCombatTracker.TargetWeaponRole latestWeaponRole = MadAngelCombatTracker.TargetWeaponRole.MAIN;
    @Getter
    private volatile boolean deathChargeReady;

    @Getter
    private volatile List<HelperGearSwitcher.InventoryItemSnapshot> cachedInventory = Collections.emptyList();
    @Getter
    private volatile List<HelperGearSwitcher.WornItemSnapshot> cachedWorn = Collections.emptyList();
    @Getter
    private volatile int cachedEmptySlots = 28;
    @Getter
    private volatile Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> manualWeaponHighlights = Collections.emptyMap();

    private final List<TileObject> trackedPewObjects = new CopyOnWriteArrayList<>();
    private final List<TileObject> trackedBankChestObjects = new CopyOnWriteArrayList<>();
    private final List<TileObject> trackedCliffObjects = new CopyOnWriteArrayList<>();

    private volatile int lastSoundAlertTick = Integer.MIN_VALUE;
    private volatile boolean pluginActive;
    private volatile int lastSpecEnergySeen = -1;

    @Provides
    MadAngelConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(MadAngelConfig.class);
    }

    public List<TileObject> getTrackedPewObjects()
    {
        return trackedPewObjects;
    }

    public List<TileObject> getTrackedBankChestObjects()
    {
        return trackedBankChestObjects;
    }

    public List<TileObject> getTrackedCliffObjects()
    {
        return trackedCliffObjects;
    }

    public HelperProjectileTracker getProjectileTracker()
    {
        return projectileTracker;
    }

    public List<MadAngelSupplyCalculator.SupplyStatus> getSupplyStatuses()
    {
        return supplyCalculator != null ? supplyCalculator.evaluateStatuses() : Collections.emptyList();
    }

    public MadAngelSupplyCalculator.PrepStage getSupplyPrepStage()
    {
        return supplyCalculator != null ? supplyCalculator.getEffectiveStage() : MadAngelSupplyCalculator.PrepStage.BOSS_SUPPLIES;
    }

    public boolean isFightActive()
    {
        return combatTracker.isFightActive() && !combatTracker.isBossDying();
    }

    public boolean isSmiteManualParryUrgent()
    {
        if (config == null || config.smiteParryMode() != MadAngelConfig.SmiteParryMode.MANUAL_VISUAL_ONLY)
        {
            return false;
        }
        int ticks = combatTracker.getTicksUntilNextSmiteStrike(totalTicks, config.smiteParryTickOffset());
        return ticks == 0 || ticks == 1;
    }

    public boolean isMissedBlastUrgent()
    {
        if (!isFightActive() || combatTracker.getActiveSpecial() != MadAngelCombatTracker.ActiveSpecial.BLAST)
        {
            return false;
        }
        int ticks = combatTracker.getTicksUntilBlastImpact(totalTicks);
        return ticks >= 0 && ticks <= 2
                && !MadAngelArenaSolver.isOnBlastBounceTile(playerTemplateTile, combatTracker.getBlastTargetTile());
    }

    public boolean shouldRecommendSpecSwitch()
    {
        return latestWeaponRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SMITE_PUNISH
                || latestWeaponRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SWEEP_PUNISH;
    }

    @Override
    protected void startUp()
    {
        pluginActive = true;
        resetAllState();
        overlayManager.add(hudOverlay);
        overlayManager.add(sceneOverlay);
        overlayManager.add(prayerHelperOverlay);
        overlayManager.add(widgetOverlay);
        overlayManager.add(flashOverlay);

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (bankInterface != null && bankInterface.isBankOpen())
                {
                    bankInterface.init();
                }
                if (geInterface != null && geInterface.isAtGrandExchange())
                {
                    geInterface.init();
                }
                if (client != null && client.getGameState() == GameState.LOGGED_IN)
                {
                    refreshCachedContainersAndVarps();
                    scanVisibleNpcs();
                    microAssistController.refreshBoundsCache(client);
                }
            });
        }
    }

    @Override
    protected void shutDown()
    {
        pluginActive = false;
        microAssistController.shutdown();
        overlayManager.remove(hudOverlay);
        overlayManager.remove(sceneOverlay);
        overlayManager.remove(prayerHelperOverlay);
        overlayManager.remove(widgetOverlay);
        overlayManager.remove(flashOverlay);

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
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
                resetAllState();
            });
        }
        else
        {
            resetAllState();
        }
    }

    private void resetAllState()
    {
        totalTicks = 0;
        inWyrmscraig = false;
        inCathedralRegion = false;
        autoRetaliateOn = false;
        lowPrayerAlertActive = false;
        activeBossNpc = null;
        dormantBossNpc = null;
        bossTemplateSw = null;
        playerTemplateTile = null;
        latestOverheadDecision = MadAngelCombatTracker.OverheadDecision.NONE;
        latestWeaponRole = MadAngelCombatTracker.TargetWeaponRole.MAIN;
        deathChargeReady = false;
        cachedInventory = Collections.emptyList();
        cachedWorn = Collections.emptyList();
        cachedEmptySlots = 28;
        manualWeaponHighlights = Collections.emptyMap();
        lastSoundAlertTick = Integer.MIN_VALUE;
        lastSpecEnergySeen = -1;
        trackedPewObjects.clear();
        trackedBankChestObjects.clear();
        trackedCliffObjects.clear();
        projectileTracker.clear();
        combatTracker.resetArenaSession();
        microAssistController.reset();
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (!MadAngelConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        microAssistController.onConfigChanged();
        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                manualWeaponHighlights = MadAngelMicroAssistController.buildManualWeaponHighlights(config, cachedInventory);
                if (bankInterface != null)
                {
                    if (config.enableBankFilter() && bankInterface.isBankOpen())
                    {
                        bankInterface.init();
                        bankInterface.refreshMissingCache();
                    }
                    else if (!config.enableBankFilter())
                    {
                        bankInterface.destroy();
                    }
                }
                if (geInterface != null)
                {
                    if (config.enableGeFilter() && geInterface.isAtGrandExchange())
                    {
                        geInterface.init();
                        geInterface.refreshMissingTradeableIds();
                    }
                    else if (!config.enableGeFilter())
                    {
                        geInterface.destroy();
                    }
                }
            });
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOADING)
        {
            projectileTracker.clear();
            trackedPewObjects.clear();
            trackedBankChestObjects.clear();
            trackedCliffObjects.clear();
            activeBossNpc = null;
            dormantBossNpc = null;
            bossTemplateSw = null;
            microAssistController.getDispatcher().cancelAllPending();
        }
        else if (event.getGameState() == GameState.LOGIN_SCREEN)
        {
            resetAllState();
        }
        else if (event.getGameState() == GameState.LOGGED_IN && clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (client != null && client.getGameState() == GameState.LOGGED_IN)
                {
                    refreshCachedContainersAndVarps();
                    scanVisibleNpcs();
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
        totalTicks++;
        projectileTracker.pruneExpired();

        refreshLocationAndProgression();
        updatePlayerAndBossTiles();

        int estimatedHp = estimateBossHp(activeBossNpc);
        if (activeBossNpc != null)
        {
            combatTracker.onBossHpUpdated(estimatedHp, totalTicks);
        }

        // Resolve overhead decision BEFORE advancing smiteStrikeIndex so strike-tick RESET_MAGIC_OFF_FOR_NEXT_PARRY fires
        MadAngelCombatTracker.OverheadDecision preAdvanceOverhead = isFightActive()
                ? combatTracker.resolveOverheadDecision(
                        totalTicks,
                        playerTemplateTile,
                        config.smiteParryMode(),
                        config.smiteParryTickOffset(),
                        config.autoPrayMagicOnMissedBlast())
                : MadAngelCombatTracker.OverheadDecision.NONE;

        boolean magicActive = client.isPrayerActive(net.runelite.api.Prayer.PROTECT_FROM_MAGIC);
        combatTracker.onGameTick(
                totalTicks,
                magicActive,
                playerTemplateTile,
                config.smiteParryMode(),
                config.smiteParryTickOffset()
        );

        currentPrayerPoints = client.getBoostedSkillLevel(Skill.PRAYER);
        boolean wasLowPrayer = lowPrayerAlertActive;
        lowPrayerAlertActive = isFightActive() && currentPrayerPoints <= config.lowPrayerAlertThreshold();
        if (!lowPrayerAlertActive && wasLowPrayer)
        {
            lastSoundAlertTick = Integer.MIN_VALUE;
        }

        updateCurrentStep();

        if (!isFightActive())
        {
            latestOverheadDecision = MadAngelCombatTracker.OverheadDecision.NONE;
            latestWeaponRole = MadAngelCombatTracker.TargetWeaponRole.MAIN;
            deathChargeReady = false;
            return;
        }

        // Micro-assists guarded by active fight state
        BooleanSupplier activeGuard = () -> pluginActive && isFightActive();
        microAssistController.refreshBoundsCache(client);

        MadAngelCombatTracker.OverheadDecision overheadDecision = preAdvanceOverhead;
        latestOverheadDecision = overheadDecision;
        boolean urgentParryTick = overheadDecision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_PARRY_NOW
                || overheadDecision == MadAngelCombatTracker.OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY;

        microAssistController.handleOverheadPrayer(client, clientThread, config, overheadDecision, totalTicks, activeGuard);
        microAssistController.handleOffensivePrayer(client, clientThread, config, totalTicks, urgentParryTick, activeGuard);

        int requiredSpecEnergy = resolveActiveSpecWeaponCost();
        MadAngelCombatTracker.TargetWeaponRole weaponRole = combatTracker.resolveTargetWeaponRole(
                totalTicks,
                specEnergy,
                requiredSpecEnergy,
                config.autoSwitchSpecOnSmitePunish(),
                config.autoSwitchSpecOnSweepPunish(),
                config.autoSwitchFastSweepInEnrage()
        );
        latestWeaponRole = weaponRole;
        boolean isPunishRole = weaponRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SMITE_PUNISH
                || weaponRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SWEEP_PUNISH;
        microAssistController.handleGearSwitch(
                client, clientThread, config, weaponRole,
                cachedInventory, cachedWorn, cachedEmptySlots,
                totalTicks, urgentParryTick, activeGuard
        );

        microAssistController.handleAutoSpecOrb(
                client, clientThread, config, cachedWorn,
                specEnergy, specActive, totalTicks, urgentParryTick, isPunishRole, activeGuard
        );

        boolean blockingUi = isBlockingUiOpen();
        microAssistController.handleConsumables(
                client, clientThread, config, cachedInventory,
                totalTicks, blockingUi, urgentParryTick, activeGuard
        );

        microAssistController.handleAutoThrall(
                client, clientThread, config, cachedInventory, cachedWorn,
                totalTicks, urgentParryTick, activeGuard
        );

        double hpPct = combatTracker.getBossHpPercent();
        deathChargeReady = MadAngelMicroAssistController.isDeathChargeReady(client, config, hpPct);
        microAssistController.handleAutoDeathCharge(
                client, clientThread, config, hpPct, totalTicks, urgentParryTick, activeGuard
        );

        maybePlayEmergencySound();
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        handleBossNpcPresence(event.getNpc());
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        handleBossNpcPresence(event.getNpc());
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc == activeBossNpc)
        {
            activeBossNpc = null;
            bossTemplateSw = null;
        }
        if (npc == dormantBossNpc)
        {
            dormantBossNpc = null;
        }
    }

    @Subscribe
    public void onActorDeath(ActorDeath event)
    {
        Actor actor = event.getActor();
        if (actor instanceof NPC && MadAngelIds.AWAKE_BOSS_NPC_IDS.contains(((NPC) actor).getId()))
        {
            combatTracker.onBossKilled(System.currentTimeMillis());
            activeBossNpc = null;
            BooleanSupplier postKillGuard = () -> pluginActive && !isFightActive();
            microAssistController.handlePostKillDisablePrayers(client, clientThread, config, totalTicks, postKillGuard);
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
        if (actor instanceof NPC)
        {
            NPC npc = (NPC) actor;
            if (!MadAngelIds.AWAKE_BOSS_NPC_IDS.contains(npc.getId()))
            {
                return;
            }
            activeBossNpc = npc;
            updatePlayerAndBossTiles();
            int animId = npc.getAnimation();
            boolean wasDying = combatTracker.isBossDying();
            combatTracker.onBossAnimation(
                    animId,
                    totalTicks,
                    bossTemplateSw,
                    npc.getCurrentOrientation(),
                    playerTemplateTile,
                    this::isTemplateTileBlockedByWall,
                    config.invertSweepSideMapping()
            );
            if (!wasDying && animId == MadAngelIds.ANIM_DEATH)
            {
                combatTracker.onBossKilled(System.currentTimeMillis());
                BooleanSupplier postKillGuard = () -> pluginActive && !isFightActive();
                microAssistController.handlePostKillDisablePrayers(client, clientThread, config, totalTicks, postKillGuard);
            }
        }
        else if (actor == client.getLocalPlayer() && isFightActive())
        {
            int animId = actor.getAnimation();
            if (animId > 0)
            {
                combatTracker.onLocalPlayerAttackAnimation(totalTicks);
            }
        }
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        Actor actor = event.getActor();
        if (!(actor instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) actor;
        if (!MadAngelIds.AWAKE_BOSS_NPC_IDS.contains(npc.getId()))
        {
            return;
        }
        if (npc.hasSpotAnim(MadAngelIds.SPOT_SMITE_ENRAGED))
        {
            combatTracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_ENRAGED, totalTicks);
        }
        else if (npc.hasSpotAnim(MadAngelIds.SPOT_SMITE))
        {
            combatTracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE, totalTicks);
        }
        if (npc.hasSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT))
        {
            combatTracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT, totalTicks);
        }
    }

    @Subscribe
    public void onOverheadTextChanged(OverheadTextChanged event)
    {
        Actor actor = event.getActor();
        if (actor instanceof NPC && MadAngelIds.AWAKE_BOSS_NPC_IDS.contains(((NPC) actor).getId()))
        {
            combatTracker.onBossOverheadText(event.getOverheadText(), totalTicks);
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        Projectile projectile = event.getProjectile();
        if (projectile == null || projectile.getId() != MadAngelIds.SPOT_BOMB_PROJECTILE)
        {
            return;
        }
        if (!projectileTracker.markHandledIfNew(projectile))
        {
            return;
        }
        LocalPoint targetLocal = projectile.getTarget();
        if (targetLocal == null)
        {
            return;
        }
        WorldPoint targetTemplate = toTemplatePoint(targetLocal);
        combatTracker.onBlastProjectile(targetTemplate, projectile.getRemainingCycles(), totalTicks);
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN)
        {
            refreshCachedContainersAndVarps();
            if (event.getContainerId() == InventoryID.WORN && isFightActive())
            {
                MadAngelCombatTracker.OverheadDecision decision = combatTracker.resolveOverheadDecision(
                        totalTicks, playerTemplateTile, config.smiteParryMode(),
                        config.smiteParryTickOffset(), config.autoPrayMagicOnMissedBlast());
                boolean urgentParryTick = decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_PARRY_NOW
                        || decision == MadAngelCombatTracker.OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY;
                boolean isPunishRole = shouldRecommendSpecSwitch();
                microAssistController.handleAutoSpecOrb(
                        client, clientThread, config, cachedWorn,
                        specEnergy, specActive, totalTicks, urgentParryTick, isPunishRole,
                        () -> pluginActive && isFightActive()
                );
            }
        }
        if (bankInterface != null)
        {
            bankInterface.onItemContainerChanged(event);
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        int varpId = event.getVarpId();
        if (varpId == MadAngelIds.VARP_AUTO_RETALIATE)
        {
            autoRetaliateOn = event.getValue() == 0;
        }
        else if (varpId == MadAngelIds.VARP_SA_ENERGY)
        {
            int newEnergy = event.getValue();
            if (lastSpecEnergySeen >= 0 && newEnergy < lastSpecEnergySeen)
            {
                combatTracker.onSpecEnergyDropped(lastSpecEnergySeen, newEnergy, totalTicks);
            }
            lastSpecEnergySeen = newEnergy;
            specEnergy = newEnergy;
        }
        else if (varpId == MadAngelIds.VARP_SA_ATTACK)
        {
            specActive = event.getValue();
        }
        int varbitId = event.getVarbitId();
        if (varbitId == MadAngelIds.VARBIT_BANK_CHEST_BUILT)
        {
            bankChestBuilt = event.getValue() > 0;
            supplyCalculator.updateProgressionFlags(bankChestBuilt, cliffShortcutMined, hasSunstoneCrystal);
        }
        else if (varbitId == MadAngelIds.VARBIT_CLIFF_SHORTCUT_MINED)
        {
            cliffShortcutMined = event.getValue() > 0;
            supplyCalculator.updateProgressionFlags(bankChestBuilt, cliffShortcutMined, hasSunstoneCrystal);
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

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        microAssistController.applyMenuSwaps(client, config);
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
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        if (geInterface != null)
        {
            geInterface.onGrandExchangeSearched(event);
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

    // =========================================================================
    // Coordinate Conversion (Instance + Overworld Safe)
    // =========================================================================

    public WorldPoint toTemplatePoint(LocalPoint localPoint)
    {
        if (client == null || localPoint == null)
        {
            return null;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv != null && wv.isInstance())
        {
            return WorldPoint.fromLocalInstance(client, localPoint);
        }
        return WorldPoint.fromLocal(client, localPoint);
    }

    public Set<LocalPoint> toSceneLocalPoints(WorldPoint templatePoint)
    {
        if (client == null || templatePoint == null)
        {
            return Collections.emptySet();
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return Collections.emptySet();
        }
        if (wv.isInstance())
        {
            return WorldPoint.toLocalInstance(wv, templatePoint).stream()
                    .map(wp -> LocalPoint.fromWorld(wv, wp))
                    .filter(java.util.Objects::nonNull)
                    .collect(java.util.stream.Collectors.toSet());
        }
        LocalPoint lp = LocalPoint.fromWorld(wv, templatePoint);
        return lp != null ? Collections.singleton(lp) : Collections.emptySet();
    }

    private boolean isTemplateTileBlockedByWall(WorldPoint templatePoint)
    {
        if (client == null || templatePoint == null)
        {
            return false;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return false;
        }
        CollisionData[] maps = wv.getCollisionMaps();
        if (maps == null || templatePoint.getPlane() < 0 || templatePoint.getPlane() >= maps.length)
        {
            return false;
        }
        CollisionData map = maps[templatePoint.getPlane()];
        if (map == null)
        {
            return false;
        }
        int[][] flags = map.getFlags();
        for (LocalPoint lp : toSceneLocalPoints(templatePoint))
        {
            int sx = lp.getSceneX();
            int sy = lp.getSceneY();
            if (sx >= 0 && sy >= 0 && sx < Constants.SCENE_SIZE && sy < Constants.SCENE_SIZE)
            {
                if ((flags[sx][sy] & BLOCKED_TILE_FLAG_MASK) != 0)
                {
                    return true;
                }
            }
        }
        return false;
    }

    // =========================================================================
    // Internal State Refresh Helpers (Client Thread)
    // =========================================================================

    private void handleBossNpcPresence(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (MadAngelIds.AWAKE_BOSS_NPC_IDS.contains(id))
        {
            activeBossNpc = npc;
            dormantBossNpc = null;
            combatTracker.onArenaEntered(System.currentTimeMillis());
            combatTracker.onBossSpawnedOrSeen(id, estimateBossHp(npc), totalTicks);
        }
        else if (MadAngelIds.DORMANT_BOSS_NPC_IDS.contains(id))
        {
            dormantBossNpc = npc;
            if (activeBossNpc == npc)
            {
                activeBossNpc = null;
            }
            combatTracker.onBossSpawnedOrSeen(id, -1, totalTicks);
        }
    }

    private void scanVisibleNpcs()
    {
        if (client == null || client.getTopLevelWorldView() == null)
        {
            return;
        }
        for (NPC npc : client.getTopLevelWorldView().npcs())
        {
            if (npc != null && MadAngelIds.ALL_BOSS_NPC_IDS.contains(npc.getId()))
            {
                handleBossNpcPresence(npc);
            }
        }
    }

    private void refreshCachedContainersAndVarps()
    {
        if (client == null)
        {
            return;
        }
        cachedInventory = HelperGearSwitcher.snapshotInventory(client);
        cachedWorn = HelperGearSwitcher.snapshotWorn(client);
        cachedEmptySlots = HelperGearSwitcher.countEmptyInventorySlots(cachedInventory);
        manualWeaponHighlights = MadAngelMicroAssistController.buildManualWeaponHighlights(config, cachedInventory);

        autoRetaliateOn = client.getVarpValue(MadAngelIds.VARP_AUTO_RETALIATE) == 0;
        specEnergy = client.getVarpValue(MadAngelIds.VARP_SA_ENERGY);
        lastSpecEnergySeen = specEnergy;
        specActive = client.getVarpValue(MadAngelIds.VARP_SA_ATTACK);
        realConstructionLevel = client.getRealSkillLevel(Skill.CONSTRUCTION);
        bankChestBuilt = client.getVarbitValue(MadAngelIds.VARBIT_BANK_CHEST_BUILT) > 0;
        cliffShortcutMined = client.getVarbitValue(MadAngelIds.VARBIT_CLIFF_SHORTCUT_MINED) > 0;

        boolean saw = false;
        boolean sunstone = false;
        for (HelperGearSwitcher.InventoryItemSnapshot item : cachedInventory)
        {
            if (item.getItemId() == MadAngelIds.ITEM_CRYSTAL_SAW) saw = true;
            if (item.getItemId() == MadAngelIds.ITEM_SUNSTONE_CRYSTAL) sunstone = true;
        }
        for (HelperGearSwitcher.WornItemSnapshot item : cachedWorn)
        {
            if (item.getItemId() == MadAngelIds.ITEM_CRYSTAL_SAW) saw = true;
        }
        hasCrystalSaw = saw;
        hasSunstoneCrystal = sunstone;
        supplyCalculator.updateProgressionFlags(bankChestBuilt, cliffShortcutMined, hasSunstoneCrystal);
    }

    private void refreshLocationAndProgression()
    {
        Player lp = client.getLocalPlayer();
        if (lp == null)
        {
            return;
        }
        WorldPoint wp = toTemplatePoint(lp.getLocalLocation());
        boolean wasInCathedral = inCathedralRegion;
        int regionId = wp != null ? wp.getRegionID() : -1;
        inWyrmscraig = MadAngelIds.WYRMSCRAIG_REGIONS.contains(regionId);
        inCathedralRegion = regionId == MadAngelIds.REGION_ARDEAGLAIS;
        if (wasInCathedral && !inCathedralRegion)
        {
            combatTracker.resetArenaSession();
            microAssistController.handlePostKillDisablePrayers(
                    client, clientThread, config, totalTicks,
                    () -> pluginActive && !isFightActive()
            );
        }
    }

    private void updatePlayerAndBossTiles()
    {
        Player lp = client.getLocalPlayer();
        playerTemplateTile = (lp != null) ? toTemplatePoint(lp.getLocalLocation()) : null;
        if (activeBossNpc != null)
        {
            LocalPoint swLocal = activeBossNpc.getLocalLocation();
            if (swLocal != null)
            {
                WorldPoint center = toTemplatePoint(swLocal);
                if (center != null)
                {
                    bossTemplateSw = new WorldPoint(center.getX() - 1, center.getY() - 1, center.getPlane());
                }
            }
        }
    }

    private void updateCurrentStep()
    {
        if (isFightActive())
        {
            currentStep = combatTracker.isEnraged()
                    ? MadAngelStep.FIGHT_ENRAGED_PHASE
                    : MadAngelStep.FIGHT_NORMAL_PHASE;
        }
        else if (combatTracker.isBossDying() && inCathedralRegion)
        {
            currentStep = MadAngelStep.LOOT_AND_RESET;
        }
        else if (dormantBossNpc != null && inCathedralRegion)
        {
            currentStep = MadAngelStep.WAKE_MAD_ANGEL;
        }
        else if (!bankChestBuilt && hasSunstoneCrystal && config.supplyPrepMode() != MadAngelConfig.SupplyPrepMode.BOSS_SUPPLIES)
        {
            currentStep = MadAngelStep.BUILD_AUCHRIE_BANK_CHEST;
        }
        else if (config.includeCliffShortcutStep() && !cliffShortcutMined && inCathedralRegion)
        {
            currentStep = MadAngelStep.MINE_CLIFF_SHORTCUT;
        }
        else if (inCathedralRegion)
        {
            currentStep = MadAngelStep.ENTER_CATHEDRAL_ARENA;
        }
        else if (!getSupplyStatuses().stream().allMatch(MadAngelSupplyCalculator.SupplyStatus::isReadyInInventory))
        {
            currentStep = MadAngelStep.PREPARE_SUPPLIES;
        }
        else
        {
            currentStep = MadAngelStep.TRAVEL_TO_ARDEAGLAIS;
        }
    }

    private void trackGameObject(GameObject obj, boolean add)
    {
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (MadAngelIds.BROKEN_PEW_IDS.contains(id))
        {
            if (add) trackedPewObjects.add(obj);
            else trackedPewObjects.remove(obj);
        }
        else if (MadAngelIds.UNBUILT_BANK_CHEST_IDS.contains(id))
        {
            if (add) trackedBankChestObjects.add(obj);
            else trackedBankChestObjects.remove(obj);
        }
        else if (MadAngelIds.CLIFF_SHORTCUT_IDS.contains(id))
        {
            if (add) trackedCliffObjects.add(obj);
            else trackedCliffObjects.remove(obj);
        }
    }

    private int estimateBossHp(NPC npc)
    {
        if (npc == null)
        {
            return -1;
        }
        int ratio = npc.getHealthRatio();
        int scale = npc.getHealthScale();
        if (ratio < 0 || scale <= 0)
        {
            return -1;
        }
        int maxHp = combatTracker.getVariant().getMaxHp();
        if (maxHp <= 0)
        {
            maxHp = MadAngelIds.POST_QUEST_MAX_HP;
        }
        return (int) Math.round((ratio / (double) scale) * maxHp);
    }

    private int resolveActiveSpecWeaponCost()
    {
        List<String> specEntries = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponGearNames());
        for (HelperGearSwitcher.InventoryItemSnapshot item : cachedInventory)
        {
            if (HelperGearSwitcher.matchesAnyConfiguredEntry(specEntries, item.getItemId(), item.getItemName()))
            {
                return MadAngelMicroAssistController.resolveSpecEnergyCost(
                        item.getItemId(), item.getItemName(), config.defaultSpecEnergyCost());
            }
        }
        for (HelperGearSwitcher.WornItemSnapshot item : cachedWorn)
        {
            if (HelperGearSwitcher.matchesAnyConfiguredEntry(specEntries, item.getItemId(), item.getItemName()))
            {
                return MadAngelMicroAssistController.resolveSpecEnergyCost(
                        item.getItemId(), item.getItemName(), config.defaultSpecEnergyCost());
            }
        }
        return Math.max(100, Math.min(1000, config.defaultSpecEnergyCost() * 10));
    }

    private boolean isBlockingUiOpen()
    {
        if (client == null)
        {
            return false;
        }
        if (bankInterface != null && bankInterface.isBankOpen())
        {
            return true;
        }
        return client.getWidget(net.runelite.api.gameval.InterfaceID.GeOffers.UNIVERSE) != null
                && !client.getWidget(net.runelite.api.gameval.InterfaceID.GeOffers.UNIVERSE).isHidden();
    }

    private void maybePlayEmergencySound()
    {
        if (!config.enableSoundAlerts())
        {
            return;
        }
        boolean urgent = (config.warnAutoRetaliateOn() && autoRetaliateOn
                && combatTracker.getActiveSpecial() == MadAngelCombatTracker.ActiveSpecial.BLAST)
                || isMissedBlastUrgent()
                || isSmiteManualParryUrgent()
                || lowPrayerAlertActive;
        if (!urgent)
        {
            return;
        }
        if (lastSoundAlertTick == Integer.MIN_VALUE || (totalTicks - lastSoundAlertTick) >= ALERT_REPEAT_TICKS)
        {
            lastSoundAlertTick = totalTicks;
            Rs2SoundAlert.triggerAlert("", config.soundVolume());
        }
    }
}
