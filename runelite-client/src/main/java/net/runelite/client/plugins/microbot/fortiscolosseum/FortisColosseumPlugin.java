package net.runelite.client.plugins.microbot.fortiscolosseum;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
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
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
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
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisFlashOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisHudOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisSceneOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Arrays;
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
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();
    private final FortisFremennikGearSwitcher gearSwitcher = new FortisFremennikGearSwitcher();
    private final FortisWaveHandler waveHandler = new FortisWaveHandler();

    private Predicate<Rs2Thrall> thrallRuneChecker = Rs2Magic::hasRequiredRunes;

    private int totalTicks = 0;
    private int lastThrallAttemptTick = -THRALL_RECAST_DEBOUNCE_TICKS;
    private int lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
    private boolean insideColosseum = false;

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
    private volatile List<FortisSupplyCalculator.SupplyStatus> cachedSupplyStatuses = Collections.emptyList();

    private volatile List<FortisFremennikGearSwitcher.InventoryItemSnapshot> cachedInventorySnapshot = Collections.emptyList();
    private volatile int cachedEmptyInventorySlots = 0;
    private volatile Set<Integer> cachedHighlightInventorySlots = Collections.emptySet();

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

    HelperClientInvoker getClientInvoker()
    {
        return clientInvoker;
    }

    FortisFremennikGearSwitcher getGearSwitcher()
    {
        return gearSwitcher;
    }

    FortisWaveHandler getWaveHandler()
    {
        return waveHandler;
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
        int baseRange = estimateBaseWeaponRange(equippedWeaponId, equippedWeaponName);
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

        resetState();
    }

    private void resetState()
    {
        totalTicks = 0;
        lastThrallAttemptTick = -THRALL_RECAST_DEBOUNCE_TICKS;
        lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
        insideColosseum = false;
        gearSwitchBlockedWarning = false;
        cachedHighlightInventorySlots = Collections.emptySet();
        prayerDebouncer.reset();
        gearSwitcher.reset();
        waveHandler.reset();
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
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        waveHandler.onChatMessage(event.getMessage(), tick);
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (!insideColosseum || !(event.getActor() instanceof NPC))
        {
            return;
        }
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        waveHandler.onAnimationChanged(client, (NPC) event.getActor(), tick, waveHandler.getSnapshot().getModifiers());
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        waveHandler.onNpcDespawned(event.getNpc());
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGameObjectSpawned(client, event.getGameObject());
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        if (insideColosseum)
        {
            waveHandler.onGameObjectDespawned(client, event.getGameObject());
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

        insideColosseum = true;
        refreshCachedEquipmentAndInventory();
        FortisModifierState modifiers = FortisModifierState.readFrom(client);
        FortisWaveHandler.WaveStateSnapshot snap = waveHandler.onGameTick(client, tick, config, modifiers);

        if (snap.getWaveNumber() >= 12 || snap.isSolPresent())
        {
            // Phase 2 will handle Wave 12 Sol Heredit mechanics; keep Waves 1-11 assists off on Wave 12
            cachedHighlightInventorySlots = Collections.emptySet();
            return;
        }

        handleWavePrayers(snap, tick);
        boolean switchedGear = handleFremennikGearSwitch(snap, tick);
        if (!switchedGear)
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

        if (config.autoDisablePrayersBetweenWaves() && !snap.isCombatActive() && waveHandler.isWaveCleared() && !snap.isIntermissionOpen())
        {
            prayerDebouncer.disableActivePrayers(client, tick);
            return;
        }

        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        Prayer targetOverhead = snap.getRequiredOverhead();
        boolean allowOverhead = snap.isCombatActive()
                ? config.autoSwitchOverheadPrayers()
                : config.autoPreWavePrayer();

        if (allowOverhead && targetOverhead != null)
        {
            Rs2PrayerEnum rs2Overhead = toRs2PrayerEnum(targetOverhead);
            if (rs2Overhead != null && client.getRealSkillLevel(Skill.PRAYER) >= rs2Overhead.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, rs2Overhead);
                prayerDebouncer.tryToggle(rs2Overhead, true, active, tick);
            }
        }

        if (config.autoOffensivePrayer() && snap.isCombatActive())
        {
            Rs2PrayerEnum offensive = resolveBestOffensivePrayer(equippedWeaponId, equippedWeaponName);
            if (offensive != null && client.getRealSkillLevel(Skill.PRAYER) >= offensive.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, offensive);
                prayerDebouncer.tryToggle(offensive, true, active, tick);
            }
        }
    }

    private boolean handleFremennikGearSwitch(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        FortisFremennikGearSwitcher.FremStyle targetStyle = resolveTargetFremStyle(snap);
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

        return gearSwitcher.tryDispatch(targetStyle, plan, tick, action -> clientInvoker.invokeInventoryAction(
                client,
                action.getSlot(),
                action.getItemId(),
                action.getOption(),
                action.getItemName(),
                action.getIdentifier()
        ));
    }

    private FortisFremennikGearSwitcher.FremStyle resolveTargetFremStyle(FortisWaveHandler.WaveStateSnapshot snap)
    {
        Player local = client.getLocalPlayer();
        if (local != null)
        {
            Actor interacting = local.getInteracting();
            if (interacting instanceof NPC)
            {
                FortisFremennikGearSwitcher.FremStyle byInteracting = fremStyleForNpcId(((NPC) interacting).getId());
                if (byInteracting != null)
                {
                    return byInteracting;
                }
            }
        }

        FortisColosseumArenaSolver.GuidancePlan guidance = snap.getGuidance();
        if (guidance != null && guidance.getStep() == FortisColosseumArenaSolver.FortisWaveStep.KILL_FREMENNIK_WARBAND)
        {
            int targetIdx = guidance.getPriorityTargetNpcIndex();
            for (FortisWaveHandler.TrackedNpcInfo npc : snap.getTrackedNpcs())
            {
                if (npc.getNpcIndex() == targetIdx)
                {
                    return fremStyleForNpcId(npc.getNpcId());
                }
            }
        }
        return null;
    }

    public static FortisFremennikGearSwitcher.FremStyle fremStyleForNpcId(int npcId)
    {
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return FortisFremennikGearSwitcher.FremStyle.MAGIC;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return FortisFremennikGearSwitcher.FremStyle.RANGED;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return FortisFremennikGearSwitcher.FremStyle.MELEE;
        }
        return null;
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
        if (!config.autoCastThralls() || snap.getWaveNumber() >= 12 || snap.isSolPresent())
        {
            return;
        }
        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);

        if (!shouldAttemptThrallCast(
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
        if (componentId <= 0)
        {
            return;
        }

        if (clientInvoker.invokeSpellWidget(client, componentId, targetThrall.getName()))
        {
            lastThrallAttemptTick = tick;
        }
    }

    private void handleAlerts(FortisWaveHandler.WaveStateSnapshot snap, int tick)
    {
        if (!config.soundAlerts() || tick - lastSoundAlertTick < SOUND_ALERT_COOLDOWN_TICKS)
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

    public static boolean shouldAttemptThrallCast(
            boolean combatActive,
            int waveNumber,
            boolean solPresent,
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
        if (!combatActive || waveNumber >= 12 || solPresent || thrallActiveOrCooldown)
        {
            return false;
        }
        if (spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue() || !hasBookOfTheDead)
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
            return Integer.MAX_VALUE;
        }
        switch (thrall)
        {
            case LESSER_GHOST:
            case LESSER_SKELETON:
            case LESSER_ZOMBIE:
                return 2;
            case SUPERIOR_GHOST:
            case SUPERIOR_SKELETON:
            case SUPERIOR_ZOMBIE:
                return 4;
            case GREATER_GHOST:
            case GREATER_SKELETON:
            case GREATER_ZOMBIE:
                return 6;
            default:
                return Integer.MAX_VALUE;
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

    public static Rs2PrayerEnum toRs2PrayerEnum(Prayer prayer)
    {
        if (prayer == null)
        {
            return null;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return Rs2PrayerEnum.PROTECT_MAGIC;
            case PROTECT_FROM_MISSILES:
                return Rs2PrayerEnum.PROTECT_RANGE;
            case PROTECT_FROM_MELEE:
                return Rs2PrayerEnum.PROTECT_MELEE;
            default:
                return null;
        }
    }

    public static Rs2PrayerEnum resolveBestOffensivePrayer(int weaponId, String weaponName)
    {
        if (weaponId <= 0 && (weaponName == null || weaponName.isEmpty()))
        {
            return null;
        }
        String lower = weaponName != null ? weaponName.toLowerCase(Locale.ROOT) : "";
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            if (weaponId == id)
            {
                return Rs2Prayer.getBestRangePrayer();
            }
        }
        for (int id : FortisColosseumConstants.SANGUINESTI_STAFF_IDS)
        {
            if (weaponId == id)
            {
                return Rs2Prayer.getBestMagePrayer();
            }
        }
        if (lower.contains("bow") || lower.contains("blowpipe") || lower.contains("crossbow"))
        {
            return Rs2Prayer.getBestRangePrayer();
        }
        if (lower.contains("staff") || lower.contains("trident") || lower.contains("wand") || lower.contains("sceptre"))
        {
            return Rs2Prayer.getBestMagePrayer();
        }
        return Rs2Prayer.getBestMeleePrayer();
    }

    public static int estimateBaseWeaponRange(int weaponId, String weaponName)
    {
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            if (weaponId == id)
            {
                return 10;
            }
        }
        if (weaponId == ItemID.NOXIOUS_HALBERD)
        {
            return 2;
        }
        String lower = weaponName != null ? weaponName.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("bow of faerdhinen") || lower.contains("twisted bow"))
        {
            return 10;
        }
        if (lower.contains("venator bow"))
        {
            return 6;
        }
        if (lower.contains("blowpipe"))
        {
            return 5;
        }
        if (lower.contains("sanguinesti") || lower.contains("trident"))
        {
            return 7;
        }
        if (lower.contains("halberd"))
        {
            return 2;
        }
        return 1;
    }

    public static boolean swapWalkHereOverNpcs(Menu root)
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
        if (topEntry == null || topEntry.getNpc() == null || topEntry.getType() == MenuAction.WALK)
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
        entries[topIdx] = entries[walkIdx];
        entries[walkIdx] = topEntry;
        root.setMenuEntries(entries);
        return true;
    }

    public static boolean prioritizeFremennikAttack(Menu root)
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
        int topRank = fremennikMenuPriority(topEntry);
        if (topRank <= 0)
        {
            return false;
        }
        int bestIdx = topIdx;
        int bestRank = topRank;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            int rank = fremennikMenuPriority(entries[i]);
            if (rank > bestRank)
            {
                bestRank = rank;
                bestIdx = i;
            }
        }
        if (bestIdx == topIdx)
        {
            return false;
        }
        entries[topIdx] = entries[bestIdx];
        entries[bestIdx] = topEntry;
        root.setMenuEntries(entries);
        return true;
    }

    private static int fremennikMenuPriority(MenuEntry entry)
    {
        if (entry == null || entry.getNpc() == null)
        {
            return 0;
        }
        String opt = entry.getOption() != null ? Text.removeTags(entry.getOption()) : "";
        if (!"Attack".equalsIgnoreCase(opt))
        {
            return 0;
        }
        int id = entry.getNpc().getId();
        if (id == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return 3;
        }
        if (id == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return 2;
        }
        if (id == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return 1;
        }
        return 0;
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
        int emptySlots = 28;
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget[] slotWidgets = invWidget != null ? invWidget.getDynamicChildren() : null;

        if (inv != null && inv.getItems() != null)
        {
            Item[] items = inv.getItems();
            emptySlots = Math.max(0, 28 - items.length);
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item == null || item.getId() <= 0)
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
                String[] widgetActions = (slotWidgets != null && slot < slotWidgets.length && slotWidgets[slot] != null)
                        ? slotWidgets[slot].getActions()
                        : null;
                invList.add(new FortisFremennikGearSwitcher.InventoryItemSnapshot(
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
