package net.runelite.client.plugins.microbot.fortiscolosseum;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisFlashOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisHudOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisSceneOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperConsumableManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Interactive Fortis Colosseum helper plugin (Phase 1: Waves 1-11, Bank/GE filters,
 * Intermission Modifier Advisor, and client-thread-safe combat micro-assists).
 */
@Slf4j
@PluginDescriptor(
        name = "Fortis Colosseum Helper",
        description = "Interactive wave guide, safe tiles, modifier advisor, and debounced prayer/gear assists for Fortis Colosseum",
        tags = {"user", "colosseum", "fortis", "quiver", "helper", "pvm", "microbot"},
        enabledByDefault = false
)
public class FortisColosseumPlugin extends Plugin
{
    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    private static final int SOUND_ALERT_COOLDOWN_TICKS = 4;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private FortisColosseumConfig config;

    @Inject
    private FortisSupplyCalculator supplyCalculator;

    @Inject
    private FortisBankInterface bankInterface;

    @Inject
    private FortisGrandExchangeInterface geInterface;

    @Inject
    private FortisHudOverlay hudOverlay;

    @Inject
    private FortisSceneOverlay sceneOverlay;

    @Inject
    private FortisPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private FortisWidgetOverlay widgetOverlay;

    @Inject
    private FortisFlashOverlay flashOverlay;

    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperPrayerDebouncer humanizedPrayerDebounceGate = new HelperPrayerDebouncer();
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();
    private final FortisFremennikGearSwitcher gearSwitcher = new FortisFremennikGearSwitcher();
    private final HelperConsumableManager consumableManager = new HelperConsumableManager();
    private final FortisHumanizer fortisHumanizer = new FortisHumanizer();
    private final HelperMicroAssistDispatcher assistDispatcher = new HelperMicroAssistDispatcher("fortis-colosseum");
    private final FortisWaveHandler waveHandler = new FortisWaveHandler();
    private final FortisSolHereditHandler solHereditHandler = new FortisSolHereditHandler();

    private Predicate<Rs2Thrall> thrallRuneChecker = Rs2Magic::hasRequiredRunes;

    private int totalTicks = 0;
    private int lastThrallAttemptTick = -THRALL_RECAST_DEBOUNCE_TICKS;
    private int lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
    private volatile boolean insideColosseum = false;
    private volatile boolean blockingUiOpenSnapshot = false;
    private volatile boolean wave12ActiveSnapshot = false;
    private volatile boolean solPresentAliveSnapshot = false;
    private volatile boolean solGrapplePendingSnapshot = false;
    private volatile boolean combatActiveSnapshot = false;
    private volatile boolean waveStartingSnapshot = false;
    private volatile boolean waveClearedSnapshot = false;
    private boolean prevWaveClearedForHumanizer = false;

    // Client-thread cached equipment/inventory state (safe for overlay reads)
    @Getter
    private volatile int equippedWeaponId = -1;
    @Getter
    private volatile String equippedWeaponName = null;
    @Getter
    private volatile boolean wearingOffhand = false;
    @Getter
    private volatile boolean hasBookOfTheDead = false;
    @Getter
    private volatile boolean hasVenomProtectionOrCure = false;
    @Getter
    private volatile boolean gearSwitchBlockedWarning = false;
    @Getter
    private volatile int highlightConsumableSlot = -1;
    @Getter
    private volatile List<FortisSupplyCalculator.SupplyStatus> cachedSupplyStatuses = Collections.emptyList();

    private volatile List<FortisFremennikGearSwitcher.InventoryItemSnapshot> cachedInventorySnapshot = Collections.emptyList();
    private volatile List<HelperGearSwitcher.InventoryItemSnapshot> cachedHelperInventorySnapshot = Collections.emptyList();
    private volatile int cachedEmptyInventorySlots = 0;
    private volatile Set<Integer> cachedHighlightInventorySlots = Collections.emptySet();

    public FortisColosseumPlugin()
    {
        // Gate only: never invoke Rs2Prayer.toggle directly from the humanized debounce tracker
        humanizedPrayerDebounceGate.setToggleActionForTest(p -> {});
    }

    @Provides
    FortisColosseumConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(FortisColosseumConfig.class);
    }

    // Package-private test seams
    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    HelperPrayerDebouncer getHumanizedPrayerDebounceGate()
    {
        return humanizedPrayerDebounceGate;
    }

    HelperClientInvoker getClientInvoker()
    {
        return clientInvoker;
    }

    FortisFremennikGearSwitcher getGearSwitcher()
    {
        return gearSwitcher;
    }

    HelperConsumableManager getConsumableManager()
    {
        return consumableManager;
    }

    FortisHumanizer getFortisHumanizer()
    {
        return fortisHumanizer;
    }

    HelperMicroAssistDispatcher getAssistDispatcher()
    {
        return assistDispatcher;
    }

    FortisWaveHandler getWaveHandler()
    {
        return waveHandler;
    }

    FortisSolHereditHandler getSolHereditHandler()
    {
        return solHereditHandler;
    }

    public FortisSolHereditHandler.SolStateSnapshot getSolSnapshot()
    {
        return solHereditHandler.getSnapshot();
    }

    public String getHumanizerStatusText()
    {
        HelperHumanizationProfile profile = effectiveProfile();
        if (!profile.isEnabled())
        {
            return "Off (Instant)";
        }
        return String.format(Locale.US, "%s (%.2fx)", profile.getDisplayName(), fortisHumanizer.getCombinedSpeedMultiplier(profile));
    }

    private HelperHumanizationProfile effectiveProfile()
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
    }

    void setThrallRuneCheckerForTest(Predicate<Rs2Thrall> checker)
    {
        if (checker != null)
        {
            this.thrallRuneChecker = checker;
        }
    }

    public FortisWaveHandler.WaveStateSnapshot getWaveSnapshot()
    {
        return waveHandler.getSnapshot();
    }

    public Set<Integer> getHighlightInventorySlots()
    {
        return cachedHighlightInventorySlots;
    }

    public boolean isInsideColosseum()
    {
        return insideColosseum;
    }

    public int getEffectiveWeaponRange()
    {
        FortisWaveHandler.WaveStateSnapshot snap = waveHandler.getSnapshot();
        int baseRange = FortisCombatAssistHelper.estimateBaseWeaponRange(equippedWeaponId, equippedWeaponName);
        return FortisColosseumArenaSolver.computeEffectiveAttackRange(baseRange, snap.getModifiers().getMyopia());
    }

    @Override
    protected void startUp()
    {
        resetState();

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
                refreshCachedEquipmentAndInventory();
                refreshSupplyStatuses();
            });
        }
    }

    @Override
    protected void shutDown()
    {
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
            });
        }

        assistDispatcher.shutdown();
        fortisHumanizer.resetSession();
        resetState();
    }

    private void resetState()
    {
        totalTicks = 0;
        lastThrallAttemptTick = -THRALL_RECAST_DEBOUNCE_TICKS;
        lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
        insideColosseum = false;
        blockingUiOpenSnapshot = false;
        wave12ActiveSnapshot = false;
        solPresentAliveSnapshot = false;
        solGrapplePendingSnapshot = false;
        combatActiveSnapshot = false;
        waveStartingSnapshot = false;
        waveClearedSnapshot = false;
        prevWaveClearedForHumanizer = false;
        gearSwitchBlockedWarning = false;
        highlightConsumableSlot = -1;
        cachedHighlightInventorySlots = Collections.emptySet();
        prayerDebouncer.reset();
        humanizedPrayerDebounceGate.reset();
        gearSwitcher.reset();
        consumableManager.reset();
        fortisHumanizer.resetSession();
        assistDispatcher.cancelAllPending();
        assistDispatcher.clearWidgetBoundsCache();
        assistDispatcher.resetClickHistory();
        waveHandler.reset();
        solHereditHandler.reset();
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (event == null || !"fortiscolosseum".equals(event.getGroup()))
        {
            return;
        }
        assistDispatcher.cancelAllPending();
        humanizedPrayerDebounceGate.reset();
        fortisHumanizer.invalidateThresholdCache();
        if (effectiveProfile() == HelperHumanizationProfile.OFF)
        {
            fortisHumanizer.getCore().resetAttentionForOff();
            fortisHumanizer.getCore().resetPeriodPerformanceForOff();
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOADING
                || event.getGameState() == GameState.LOGIN_SCREEN
                || event.getGameState() == GameState.CONNECTION_LOST)
        {
            resetState();
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (!inColosseum())
        {
            return;
        }
        ChatMessageType type = event.getType();
        if (type == ChatMessageType.DIALOG)
        {
            if (solHereditHandler.onChatMessage(event.getMessage()))
            {
                solGrapplePendingSnapshot = false;
                assistDispatcher.cancelEquipmentPending();
            }
            return;
        }
        if (type != null
                && type != ChatMessageType.GAMEMESSAGE
                && type != ChatMessageType.SPAM)
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        waveHandler.onChatMessage(event.getMessage(), tick);
        if (solHereditHandler.onChatMessage(event.getMessage()))
        {
            solGrapplePendingSnapshot = false;
            assistDispatcher.cancelEquipmentPending();
        }
    }

    @Subscribe
    public void onOverheadTextChanged(OverheadTextChanged event)
    {
        if (insideColosseum)
        {
            solHereditHandler.onOverheadTextChanged(event.getActor(), event.getOverheadText());
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        if (insideColosseum && event.getGraphicsObject() != null)
        {
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            solHereditHandler.onGraphicsObjectCreated(client, event.getGraphicsObject(), tick);
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (!insideColosseum || !(event.getActor() instanceof NPC))
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        NPC npc = (NPC) event.getActor();
        waveHandler.onAnimationChanged(client, npc, tick, waveHandler.getSnapshot().getModifiers());
        solHereditHandler.onAnimationChanged(npc);
        if (npc.getId() == FortisColosseumConstants.NPC_SOL_HEREDIT
                && npc.getAnimation() == FortisColosseumConstants.ANIM_SOL_DEATH)
        {
            solPresentAliveSnapshot = false;
            solGrapplePendingSnapshot = false;
            assistDispatcher.cancelEquipmentPending();
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        waveHandler.onNpcDespawned(event.getNpc());
        solHereditHandler.onNpcDespawned(event.getNpc());
        if (event.getNpc() != null && event.getNpc().getId() == FortisColosseumConstants.NPC_SOL_HEREDIT)
        {
            solPresentAliveSnapshot = false;
            solGrapplePendingSnapshot = false;
            assistDispatcher.cancelEquipmentPending();
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGameObjectSpawned(client, event.getGameObject());
            solHereditHandler.onGameObjectSpawned(client, event.getGameObject());
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGameObjectDespawned(client, event.getGameObject());
            solHereditHandler.onGameObjectDespawned(client, event.getGameObject());
        }
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGroundObjectSpawned(client, event.getGroundObject());
        }
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGroundObjectDespawned(client, event.getGroundObject());
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        int id = event.getContainerId();
        if (id == InventoryID.INV || id == InventoryID.WORN || id == InventoryID.BANK)
        {
            refreshCachedEquipmentAndInventory();
            refreshSupplyStatuses();
        }
        if (bankInterface != null)
        {
            bankInterface.onItemContainerChanged(event);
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

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        if (geInterface != null)
        {
            geInterface.onGrandExchangeSearched(event);
        }
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (client == null || !insideColosseum || client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        if (config.shiftClickWalkHere() && client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            swapWalkHereOverNpcs(client.getMenu());
            return;
        }
        if (config.leftClickFremennikPriority())
        {
            prioritizeFremennikAttack(client.getMenu());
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
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);

        if (!inColosseum())
        {
            if (insideColosseum)
            {
                resetState();
            }
            if (totalTicks % 5 == 1)
            {
                refreshSupplyStatuses();
            }
            return;
        }

        boolean wasInside = insideColosseum;
        insideColosseum = true;
        HelperHumanizationProfile profile = effectiveProfile();
        if (!wasInside)
        {
            Player local = client.getLocalPlayer();
            fortisHumanizer.ensurePersonalityForAccount(local != null ? local.getName() : null);
            fortisHumanizer.onRunStart(profile);
        }
        fortisHumanizer.onActivityTick(totalTicks, profile);
        assistDispatcher.refreshWidgetBoundsCache(client, FortisCombatAssistHelper.ALL_CACHE_WIDGET_IDS);
        refreshCachedEquipmentAndInventory();
        FortisModifierState modifiers = FortisModifierState.readFrom(client);
        FortisWaveHandler.WaveStateSnapshot snap = waveHandler.onGameTick(client, tick, config, modifiers);

        blockingUiOpenSnapshot = snap.isIntermissionOpen() || snap.isBlockingUiOpen();
        wave12ActiveSnapshot = snap.getWaveNumber() >= 12 || snap.isSolPresent();
        combatActiveSnapshot = snap.isCombatActive();
        waveStartingSnapshot = snap.isWaveStarting();
        waveClearedSnapshot = waveHandler.isWaveCleared();

        if (waveClearedSnapshot && !prevWaveClearedForHumanizer)
        {
            fortisHumanizer.onWaveCompleted();
        }
        prevWaveClearedForHumanizer = waveClearedSnapshot;

        if (blockingUiOpenSnapshot)
        {
            assistDispatcher.cancelAllPending();
        }

        boolean consumed = handleConsumables(snap, tick);

        if (wave12ActiveSnapshot)
        {
            FortisSolHereditHandler.SolStateSnapshot solSnap = solHereditHandler.onGameTick(
                    client, tick, config, snap, equippedWeaponId, equippedWeaponName);
            solPresentAliveSnapshot = solSnap.isSolPresent() && !solSnap.isSolDead();
            solGrapplePendingSnapshot = solSnap.isGrappleActive();
            cachedHighlightInventorySlots = solHereditHandler.processAssists(
                    client,
                    clientThread,
                    config,
                    snap,
                    prayerDebouncer,
                    humanizedPrayerDebounceGate,
                    clientInvoker,
                    fortisHumanizer,
                    assistDispatcher,
                    profile,
                    cachedInventorySnapshot,
                    equippedWeaponId,
                    equippedWeaponName,
                    tick,
                    () -> insideColosseum && !blockingUiOpenSnapshot && wave12ActiveSnapshot && solPresentAliveSnapshot,
                    () -> insideColosseum && !blockingUiOpenSnapshot && wave12ActiveSnapshot
                            && solPresentAliveSnapshot && solGrapplePendingSnapshot
            );
            gearSwitchBlockedWarning = false;
            return;
        }
        solPresentAliveSnapshot = false;
        solGrapplePendingSnapshot = false;

        handleWavePrayers(snap, tick);
        boolean switchedGear = handleFremennikGearSwitch(snap, tick);
        if (!consumed && !switchedGear)
        {
            handleAutoThrall(snap, tick);
        }
        handleAlerts(snap, tick);
    }

    private void handleWavePrayers(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return;
        }
        if (snap.isIntermissionOpen() || snap.isBlockingUiOpen())
        {
            return;
        }

        HelperHumanizationProfile profile = effectiveProfile();

        if (!snap.isCombatActive() && !snap.isWaveStarting())
        {
            if (config.autoDisablePrayersBetweenWaves() && waveHandler.shouldDisablePrayersBetweenWaves(tick))
            {
                if (!FortisCombatAssistHelper.hasAnyActivePrayer(client))
                {
                    waveHandler.markBetweenWaveDisableComplete();
                }
                else if (!profile.isEnabled())
                {
                    prayerDebouncer.disableActivePrayers(client, tick);
                }
                else
                {
                    int cumulativeDelayMs = 0;
                    int idx = 0;
                    for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
                    {
                        if (HelperPrayerDebouncer.isPrayerActive(client, prayer)
                                && humanizedPrayerDebounceGate.tryToggle(prayer, false, true, tick))
                        {
                            cumulativeDelayMs += fortisHumanizer.samplePostWaveDisableStaggerMs(profile, idx++);
                            assistDispatcher.schedulePostKillPrayerDisable(
                                    client,
                                    clientThread,
                                    fortisHumanizer.getCore(),
                                    profile,
                                    prayer,
                                    cumulativeDelayMs,
                                    () -> insideColosseum
                                            && !blockingUiOpenSnapshot
                                            && !combatActiveSnapshot
                                            && !waveStartingSnapshot
                            );
                        }
                    }
                }
            }
            return;
        }

        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        Prayer targetOverhead = snap.getRequiredOverhead();
        boolean allowOverhead = snap.isPreWaveOverheadFallback()
                ? config.autoPreWavePrayer()
                : config.autoSwitchOverheadPrayers();

        if (allowOverhead && targetOverhead != null)
        {
            Rs2PrayerEnum rs2Overhead = FortisCombatAssistHelper.toRs2PrayerEnum(targetOverhead);
            if (rs2Overhead != null && client.getRealSkillLevel(Skill.PRAYER) >= rs2Overhead.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, rs2Overhead);
                if (!profile.isEnabled())
                {
                    prayerDebouncer.tryToggle(rs2Overhead, true, active, tick);
                }
                else
                {
                    assistDispatcher.cancelPendingOverheadIfDifferent(rs2Overhead);
                    if (!active && humanizedPrayerDebounceGate.tryToggle(rs2Overhead, true, false, tick))
                    {
                        int maxSafeDelayMs;
                        if (snap.getAnsweringThreat() != null
                                && snap.getUpcomingThreat() != null
                                && (snap.getUpcomingThreat().getDueTick() - tick) <= 1)
                        {
                            maxSafeDelayMs = 85;
                        }
                        else if (snap.getAnsweringThreat() != null)
                        {
                            maxSafeDelayMs = 120;
                        }
                        else
                        {
                            maxSafeDelayMs = 180;
                        }
                        int delayMs = fortisHumanizer.sampleOverheadDelayMs(profile, maxSafeDelayMs);
                        assistDispatcher.schedulePrayerToggle(
                                client,
                                clientThread,
                                fortisHumanizer.getCore(),
                                profile,
                                true,
                                rs2Overhead,
                                true,
                                false,
                                delayMs,
                                () -> insideColosseum
                                        && !blockingUiOpenSnapshot
                                        && !wave12ActiveSnapshot
                                        && (combatActiveSnapshot || waveStartingSnapshot)
                        );
                    }
                }
            }
        }

        if (config.autoOffensivePrayer() && snap.isCombatActive())
        {
            Rs2PrayerEnum offensive = FortisCombatAssistHelper.resolveBestOffensivePrayer(equippedWeaponId, equippedWeaponName);
            if (offensive != null && client.getRealSkillLevel(Skill.PRAYER) >= offensive.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, offensive);
                if (!profile.isEnabled())
                {
                    prayerDebouncer.tryToggle(offensive, true, active, tick);
                }
                else if (!active && humanizedPrayerDebounceGate.tryToggle(offensive, true, false, tick))
                {
                    int delayMs = fortisHumanizer.sampleOffensiveDelayMs(profile);
                    assistDispatcher.schedulePrayerToggle(
                            client,
                            clientThread,
                            fortisHumanizer.getCore(),
                            profile,
                            false,
                            offensive,
                            true,
                            false,
                            delayMs,
                            () -> insideColosseum
                                    && !blockingUiOpenSnapshot
                                    && !wave12ActiveSnapshot
                                    && combatActiveSnapshot
                    );
                }
            }
        }
    }

    private boolean handleConsumables(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        FortisCombatAssistHelper.ConsumableTickResult result = FortisCombatAssistHelper.processConsumables(
                client,
                clientThread,
                config,
                consumableManager,
                fortisHumanizer,
                clientInvoker,
                assistDispatcher,
                cachedHelperInventorySnapshot,
                snap,
                tick,
                effectiveProfile(),
                () -> insideColosseum && !blockingUiOpenSnapshot
        );
        highlightConsumableSlot = result.getHighlightSlot();
        return result.isConsumed();
    }

    private boolean handleFremennikGearSwitch(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        if (snap.isIntermissionOpen() || snap.isBlockingUiOpen() || !snap.isCombatActive())
        {
            cachedHighlightInventorySlots = Collections.emptySet();
            gearSwitchBlockedWarning = false;
            return false;
        }
        FortisFremennikGearSwitcher.FremStyle targetStyle = resolveTargetFremStyle(snap, tick);
        if (targetStyle == null)
        {
            cachedHighlightInventorySlots = Collections.emptySet();
            gearSwitchBlockedWarning = false;
            return false;
        }

        List<String> entries = getConfiguredSwitchEntries(targetStyle);
        FortisFremennikGearSwitcher.SwitchPlan plan = FortisFremennikGearSwitcher.planGearSwitch(
                entries,
                cachedInventorySnapshot,
                equippedWeaponId,
                equippedWeaponName,
                wearingOffhand,
                cachedEmptyInventorySlots
        );
        gearSwitchBlockedWarning = plan.isBlockedTwoHandedForFullInventory();

        Set<Integer> highlightSlots = new HashSet<>();
        for (FortisFremennikGearSwitcher.EquipAction action : plan.getActions())
        {
            highlightSlots.add(action.getSlot());
        }
        cachedHighlightInventorySlots = highlightSlots.isEmpty() ? Collections.emptySet() : highlightSlots;

        if (!config.autoGearSwitchFremennik() || plan.getActions().isEmpty())
        {
            return false;
        }

        HelperHumanizationProfile profile = effectiveProfile();
        if (!profile.isEnabled())
        {
            return gearSwitcher.tryDispatch(targetStyle, plan, tick, action -> clientInvoker.invokeInventoryAction(
                    client,
                    action.getSlot(),
                    action.getItemId(),
                    action.getOption(),
                    action.getItemName(),
                    action.getIdentifier()
            ));
        }

        if (!gearSwitcher.canAttemptSwitch(targetStyle, tick))
        {
            return false;
        }
        List<HelperGearSwitcher.EquipAction> helperActions = new ArrayList<>(plan.getActions().size());
        for (FortisFremennikGearSwitcher.EquipAction action : plan.getActions())
        {
            helperActions.add(new HelperGearSwitcher.EquipAction(
                    action.getSlot(),
                    action.getItemId(),
                    action.getItemName(),
                    action.getOption(),
                    action.getIdentifier()
            ));
        }
        gearSwitcher.markDispatched(targetStyle, tick);
        assistDispatcher.scheduleGearSwitch(
                client,
                clientThread,
                fortisHumanizer.getCore(),
                profile,
                config.staggerGearSwitches(),
                helperActions,
                () -> insideColosseum
                        && !blockingUiOpenSnapshot
                        && !wave12ActiveSnapshot
                        && combatActiveSnapshot
        );
        return true;
    }

    private FortisFremennikGearSwitcher.FremStyle resolveTargetFremStyle(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        Player local = client.getLocalPlayer();
        if (local != null)
        {
            Actor interacting = local.getInteracting();
            if (interacting instanceof NPC)
            {
                NPC npc = (NPC) interacting;
                if (!npc.isDead())
                {
                    FortisFremennikGearSwitcher.FremStyle byInteracting =
                            FortisCombatAssistHelper.fremStyleForNpcId(npc.getId());
                    if (byInteracting != null)
                    {
                        gearSwitcher.lockManualTarget(byInteracting, npc.getIndex(), tick);
                        return byInteracting;
                    }
                    gearSwitcher.clearManualTargetLock();
                    return null;
                }
            }
        }

        int lockedIdx = gearSwitcher.getLockedManualNpcIndex();
        if (lockedIdx >= 0)
        {
            boolean lockedAlive = false;
            for (FortisWaveHandler.TrackedNpcInfo npc : snap.getTrackedNpcs())
            {
                if (npc.getNpcIndex() == lockedIdx && !npc.isDead())
                {
                    lockedAlive = true;
                    break;
                }
            }
            FortisFremennikGearSwitcher.FremStyle lockedStyle = gearSwitcher.getActiveLockedStyle(tick, lockedAlive);
            if (lockedStyle != null)
            {
                return lockedStyle;
            }
        }

        if (snap.isCombatActive())
        {
            FortisFremennikGearSwitcher.FremStyle bestStyle = null;
            int bestPriority = Integer.MAX_VALUE;
            for (FortisWaveHandler.TrackedNpcInfo npc : snap.getTrackedNpcs())
            {
                if (npc.isDead())
                {
                    continue;
                }
                FortisFremennikGearSwitcher.FremStyle style =
                        FortisCombatAssistHelper.fremStyleForNpcId(npc.getNpcId());
                if (style == null)
                {
                    continue;
                }
                int priority = style == FortisFremennikGearSwitcher.FremStyle.MAGIC
                        ? 0
                        : (style == FortisFremennikGearSwitcher.FremStyle.RANGED ? 1 : 2);
                if (priority < bestPriority)
                {
                    bestPriority = priority;
                    bestStyle = style;
                }
            }
            if (bestStyle != null)
            {
                return bestStyle;
            }
        }
        return null;
    }

    public static FortisFremennikGearSwitcher.FremStyle fremStyleForNpcId(int npcId)
    {
        return FortisCombatAssistHelper.fremStyleForNpcId(npcId);
    }

    private List<String> getConfiguredSwitchEntries(FortisFremennikGearSwitcher.FremStyle style)
    {
        switch (style)
        {
            case MAGIC:
                return FortisFremennikGearSwitcher.parseConfiguredEntries(config.magicSwitchGear());
            case RANGED:
                return FortisFremennikGearSwitcher.parseConfiguredEntries(config.rangedSwitchGear());
            case MELEE:
                return FortisFremennikGearSwitcher.parseConfiguredEntries(config.meleeSwitchGear());
            default:
                return Collections.emptyList();
        }
    }

    private void handleAutoThrall(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        if (snap.isIntermissionOpen() || snap.isBlockingUiOpen()
                || !config.autoCastThralls() || snap.getWaveNumber() >= 12 || snap.isSolPresent())
        {
            return;
        }
        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);

        if (!FortisCombatAssistHelper.shouldAttemptThrallCast(
                snap.isCombatActive(),
                snap.getWaveNumber(),
                snap.isSolPresent(),
                thrallActiveOrCooldown,
                spellbookVarbit,
                hasBookOfTheDead,
                tick,
                lastThrallAttemptTick))
        {
            return;
        }

        ThrallType desiredType = config.thrallStyle() != null
                ? config.thrallStyle().getThrallType()
                : ThrallType.RANGED;

        Rs2Thrall targetThrall = FortisCombatAssistHelper.resolveBestThrall(
                desiredType,
                client.getBoostedSkillLevel(Skill.MAGIC),
                client.getBoostedSkillLevel(Skill.PRAYER),
                thrallRuneChecker
        );
        if (targetThrall == null)
        {
            return;
        }

        int componentId = FortisCombatAssistHelper.thrallToComponentId(targetThrall);
        if (componentId <= 0)
        {
            return;
        }

        HelperHumanizationProfile profile = effectiveProfile();
        if (!profile.isEnabled())
        {
            if (clientInvoker.invokeSpellWidget(client, componentId, targetThrall.getName()))
            {
                lastThrallAttemptTick = tick;
            }
            return;
        }

        lastThrallAttemptTick = tick;
        int delayMs = fortisHumanizer.sampleThrallDelayMs(profile);
        assistDispatcher.scheduleSpellCast(
                client,
                clientThread,
                fortisHumanizer.getCore(),
                profile,
                componentId,
                targetThrall.getName(),
                delayMs,
                () -> insideColosseum
                        && !blockingUiOpenSnapshot
                        && !wave12ActiveSnapshot
                        && combatActiveSnapshot
        );
    }

    private void handleAlerts(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        if (snap.isIntermissionOpen() || snap.isBlockingUiOpen()
                || !config.soundAlerts() || tick - lastSoundAlertTick < SOUND_ALERT_COOLDOWN_TICKS)
        {
            return;
        }
        boolean lethalOffPrayer = snap.getAnsweringThreat() != null
                && snap.getAnsweringThreat().getWeight() >= 45
                && snap.getRequiredOverhead() != null
                && !client.isPrayerActive(snap.getRequiredOverhead());

        if (snap.isPlayerInHazardDanger() || lethalOffPrayer)
        {
            Rs2SoundAlert.triggerAlert(config.soundVolume());
            lastSoundAlertTick = tick;
        }
    }

    public static boolean swapWalkHereOverNpcs(Menu root)
    {
        return FortisCombatAssistHelper.swapWalkHereOverNpcs(root);
    }

    public static boolean prioritizeFremennikAttack(Menu root)
    {
        return FortisCombatAssistHelper.prioritizeFremennikAttack(root);
    }

    private boolean inColosseum()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return false;
        }
        Player local = client.getLocalPlayer();
        if (local == null || local.getLocalLocation() == null)
        {
            return false;
        }
        WorldPoint tp = WorldPoint.fromLocalInstance(client, local.getLocalLocation());
        return tp != null && tp.getRegionID() == FortisColosseumConstants.COLOSSEUM_REGION_ID;
    }

    private void refreshCachedEquipmentAndInventory()
    {
        if (client == null)
        {
            return;
        }

        boolean foundBook = false;
        boolean foundVenomProt = false;
        int wId = -1;
        String wName = null;
        boolean offhand = false;

        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        if (worn != null && worn.getItems() != null)
        {
            Item[] wornItems = worn.getItems();
            int headSlot = EquipmentInventorySlot.HEAD.getSlotIdx();
            if (headSlot >= 0 && headSlot < wornItems.length && isSerpHelm(wornItems[headSlot].getId()))
            {
                foundVenomProt = true;
            }
            int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
            if (weaponSlot >= 0 && weaponSlot < wornItems.length && wornItems[weaponSlot].getId() > 0)
            {
                wId = wornItems[weaponSlot].getId();
                ItemComposition comp = client.getItemDefinition(wId);
                wName = comp != null ? comp.getName() : null;
                if (wId == ItemID.BOOK_OF_THE_DEAD)
                {
                    foundBook = true;
                }
                if (wId == ItemID.NOXIOUS_HALBERD)
                {
                    foundVenomProt = true;
                }
            }
            int shieldSlot = EquipmentInventorySlot.SHIELD.getSlotIdx();
            if (shieldSlot >= 0 && shieldSlot < wornItems.length && wornItems[shieldSlot].getId() > 0)
            {
                offhand = true;
                if (wornItems[shieldSlot].getId() == ItemID.BOOK_OF_THE_DEAD)
                {
                    foundBook = true;
                }
            }
        }

        equippedWeaponId = wId;
        equippedWeaponName = wName;
        wearingOffhand = offhand;

        List<FortisFremennikGearSwitcher.InventoryItemSnapshot> invList = new ArrayList<>();
        List<HelperGearSwitcher.InventoryItemSnapshot> helperInvList = new ArrayList<>();
        int emptySlots = 28;
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget[] slotWidgets = null;
        if (invWidget != null)
        {
            Widget[] dynamic = invWidget.getDynamicChildren();
            slotWidgets = (dynamic != null && dynamic.length > 0) ? dynamic : invWidget.getChildren();
        }

        if (inv != null && inv.getItems() != null)
        {
            Item[] items = inv.getItems();
            emptySlots = Math.max(0, 28 - items.length);
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
                {
                    emptySlots++;
                    continue;
                }
                int id = item.getId();
                if (id == ItemID.BOOK_OF_THE_DEAD)
                {
                    foundBook = true;
                }
                if (isSerpHelm(id) || id == ItemID.NOXIOUS_HALBERD || isSanfewSerum(id))
                {
                    foundVenomProt = true;
                }
                ItemComposition comp = client.getItemDefinition(id);
                String name = comp != null ? comp.getName() : "";
                boolean noted = comp != null && comp.getNote() != -1;
                String[] compActions = comp != null ? comp.getInventoryActions() : null;
                Widget slotWidget = findSlotWidget(slotWidgets, slot);
                String[] widgetActions = slotWidget != null ? slotWidget.getActions() : null;
                invList.add(new FortisFremennikGearSwitcher.InventoryItemSnapshot(
                        slot,
                        id,
                        name,
                        noted,
                        widgetActions,
                        compActions
                ));
                helperInvList.add(new HelperGearSwitcher.InventoryItemSnapshot(
                        slot,
                        id,
                        name,
                        noted,
                        widgetActions,
                        compActions
                ));
            }
        }

        cachedInventorySnapshot = Collections.unmodifiableList(invList);
        cachedHelperInventorySnapshot = Collections.unmodifiableList(helperInvList);
        cachedEmptyInventorySlots = emptySlots;
        hasBookOfTheDead = foundBook;
        hasVenomProtectionOrCure = foundVenomProt;
    }

    private void refreshSupplyStatuses()
    {
        if (supplyCalculator != null)
        {
            cachedSupplyStatuses = Collections.unmodifiableList(supplyCalculator.evaluateSupplies());
        }
    }

    private static Widget findSlotWidget(Widget[] slotWidgets, int slot)
    {
        if (slotWidgets == null || slot < 0)
        {
            return null;
        }
        if (slot < slotWidgets.length && slotWidgets[slot] != null
                && (slotWidgets[slot].getIndex() == slot || slotWidgets[slot].getIndex() < 0))
        {
            return slotWidgets[slot];
        }
        for (Widget child : slotWidgets)
        {
            if (child != null && child.getIndex() == slot)
            {
                return child;
            }
        }
        return null;
    }

    private static boolean isSerpHelm(int itemId)
    {
        for (int id : FortisColosseumConstants.SERPENTINE_HELM_IDS)
        {
            if (id == itemId)
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isSanfewSerum(int itemId)
    {
        for (int id : FortisColosseumConstants.SANFEW_SERUM_IDS)
        {
            if (id == itemId)
            {
                return true;
            }
        }
        return false;
    }
}
