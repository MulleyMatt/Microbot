package net.runelite.client.plugins.microbot.toa;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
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
import net.runelite.api.coords.LocalPoint;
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
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.toa.overlays.ToaFlashOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaHudOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaSceneOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaWidgetOverlay;
import net.runelite.client.plugins.microbot.toa.rooms.AkkhaHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ApmekenPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.BabaHandler;
import net.runelite.client.plugins.microbot.toa.rooms.CrondisPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.HetPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.KephriHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ScabarasPuzzleHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ToaRoomHandler;
import net.runelite.client.plugins.microbot.toa.rooms.WardensHandler;
import net.runelite.client.plugins.microbot.toa.rooms.ZebakHandler;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Interactive Tombs of Amascut Helper Plugin.
 * Routes RuneLite events to modular room handlers and provides client-thread-safe
 * overhead prayers, offensive prayers, gear switching, auto-eating/prayer potions,
 * Bank/GE supply filters, and puzzle/safe-tile overlays.
 */
@Slf4j
@PluginDescriptor(
        name = "Tombs of Amascut Helper",
        description = "ToA puzzle solvers, safe tiles, debounced auto-prayers, auto gear switches, and auto eat/prayer restore",
        tags = {"user", "toa", "amascut", "raid", "helper", "pvm", "microbot"},
        enabledByDefault = false
)
public class ToaPlugin extends Plugin
{
    private static final int SOUND_ALERT_COOLDOWN_TICKS = 6;
    private static final int LOW_PRAYER_SOUND_THRESHOLD = 10;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ToaConfig config;

    @Inject
    private ToaSupplyCalculator supplyCalculator;

    @Inject
    private ToaBankInterface bankInterface;

    @Inject
    private ToaGrandExchangeInterface geInterface;

    @Inject
    private ToaHudOverlay hudOverlay;

    @Inject
    private ToaSceneOverlay sceneOverlay;

    @Inject
    private ToaPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private ToaWidgetOverlay widgetOverlay;

    @Inject
    private ToaFlashOverlay flashOverlay;

    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();
    private final ToaGearSwitcher gearSwitcher = new ToaGearSwitcher();
    private final ToaConsumableManager consumableManager = new ToaConsumableManager();

    private final Map<ToaRoom, ToaRoomHandler> roomHandlers = new EnumMap<>(ToaRoom.class);
    private final List<ToaRoomHandler> allHandlers = new ArrayList<>();

    Function<ToaCombatStyle, Rs2PrayerEnum> offensivePrayerSelector = ToaPlugin::defaultOffensivePrayer;

    private int totalTicks = 0;
    private int lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;

    @Getter
    private volatile ToaRoom activeRoom = null;
    @Getter
    private volatile ToaRoomSnapshot currentSnapshot = ToaRoomSnapshot.empty(null);
    @Getter
    private volatile int cachedRaidLevel = 0;
    @Getter
    private volatile boolean gearSwitchBlockedWarning = false;
    @Getter
    private volatile List<ToaSupplyCalculator.SupplyStatus> cachedSupplyStatuses = Collections.emptyList();
    @Getter
    private volatile Set<Integer> highlightGearSlots = Collections.emptySet();
    @Getter
    private volatile int highlightConsumableSlot = -1;

    private volatile int equippedWeaponId = -1;
    private volatile String equippedWeaponName = null;
    private volatile boolean wearingOffhand = false;
    private volatile List<Integer> baseArmourIds = Collections.emptyList();
    private static final EquipmentInventorySlot[] BASE_ARMOUR_SLOTS = {
            EquipmentInventorySlot.HEAD,
            EquipmentInventorySlot.CAPE,
            EquipmentInventorySlot.AMULET,
            EquipmentInventorySlot.BODY,
            EquipmentInventorySlot.LEGS,
            EquipmentInventorySlot.GLOVES,
            EquipmentInventorySlot.BOOTS,
            EquipmentInventorySlot.RING
    };
    private volatile int cachedEmptyInventorySlots = 0;
    private volatile List<ToaGearSwitcher.InventoryItemSnapshot> cachedInventorySnapshot = Collections.emptyList();

    public ToaPlugin()
    {
        registerHandler(new ScabarasPuzzleHandler());
        registerHandler(new HetPuzzleHandler());
        registerHandler(new CrondisPuzzleHandler());
        registerHandler(new ApmekenPuzzleHandler(projectileTracker));
        registerHandler(new ZebakHandler(projectileTracker));
        registerHandler(new KephriHandler(projectileTracker));
        registerHandler(new AkkhaHandler());
        registerHandler(new BabaHandler(projectileTracker));
        registerHandler(new WardensHandler(projectileTracker));
    }

    private void registerHandler(ToaRoomHandler handler)
    {
        allHandlers.add(handler);
        for (ToaRoom room : handler.getHandledRooms())
        {
            roomHandlers.put(room, handler);
        }
    }

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    ToaGearSwitcher getGearSwitcher()
    {
        return gearSwitcher;
    }

    ToaConsumableManager getConsumableManager()
    {
        return consumableManager;
    }

    HelperClientInvoker getClientInvoker()
    {
        return clientInvoker;
    }

    @Provides
    ToaConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(ToaConfig.class);
    }

    @Override
    protected void startUp()
    {
        overlayManager.add(hudOverlay);
        overlayManager.add(sceneOverlay);
        overlayManager.add(prayerHelperOverlay);
        overlayManager.add(widgetOverlay);
        overlayManager.add(flashOverlay);

        resetAllState();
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
            refreshInventoryAndEquipmentCache();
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

        resetAllState();
        clientThread.invokeLater(() ->
        {
            bankInterface.destroy();
            geInterface.destroy();
            if (client != null)
            {
                client.clearHintArrow();
            }
        });
    }

    private void resetAllState()
    {
        activeRoom = null;
        currentSnapshot = ToaRoomSnapshot.empty(null);
        cachedRaidLevel = 0;
        gearSwitchBlockedWarning = false;
        highlightGearSlots = Collections.emptySet();
        highlightConsumableSlot = -1;
        projectileTracker.clear();
        prayerDebouncer.reset();
        gearSwitcher.reset();
        consumableManager.reset();
        for (ToaRoomHandler handler : allHandlers)
        {
            handler.reset();
        }
    }

    public boolean isBankOrGeOpen()
    {
        return bankInterface.isBankOpen() || geInterface.isAtGrandExchange();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOADING
                || event.getGameState() == GameState.HOPPING
                || event.getGameState() == GameState.LOGGING_IN)
        {
            projectileTracker.clear();
            prayerDebouncer.reset();
            gearSwitcher.reset();
            if (event.getGameState() != GameState.LOADING)
            {
                resetAllState();
            }
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        totalTicks++;
        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
        projectileTracker.pruneExpired();

        ToaRoom detectedRoom = detectCurrentRoom();
        handleRoomTransition(detectedRoom, tick);

        cachedRaidLevel = client.getVarbitValue(ToaConstants.VARBIT_RAID_LEVEL);
        refreshInventoryAndEquipmentCache();

        if (activeRoom == null)
        {
            currentSnapshot = ToaRoomSnapshot.empty(null);
            highlightGearSlots = Collections.emptySet();
            highlightConsumableSlot = -1;
            return;
        }

        ToaRoomHandler handler = roomHandlers.get(activeRoom);
        if (handler != null)
        {
            handler.onGameTick(client, config, tick);
            currentSnapshot = handler.buildSnapshot(client, config, activeRoom, tick);
        }
        else
        {
            currentSnapshot = ToaRoomSnapshot.empty(activeRoom);
        }

        boolean blockingUi = isBlockingUiOpen();
        applyPrayerAssists(currentSnapshot, tick);
        applyGearSwitchAssists(currentSnapshot, tick, blockingUi);
        applyConsumableAssists(activeRoom, tick, blockingUi);
        handleAlerts(currentSnapshot, tick);
    }

    private ToaRoom detectCurrentRoom()
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return null;
        }
        LocalPoint lp = local.getLocalLocation();
        if (lp == null)
        {
            return null;
        }
        WorldPoint templateWp = WorldPoint.fromLocalInstance(client, lp);
        if (templateWp == null)
        {
            return null;
        }
        return ToaRoom.fromRegionId(templateWp.getRegionID());
    }

    private void handleRoomTransition(ToaRoom newRoom, int tick)
    {
        if (newRoom == activeRoom)
        {
            return;
        }
        ToaRoom prev = activeRoom;
        ToaRoomHandler prevHandler = prev != null ? roomHandlers.get(prev) : null;
        ToaRoomHandler nextHandler = newRoom != null ? roomHandlers.get(newRoom) : null;
        if (prevHandler != null && prevHandler != nextHandler)
        {
            prevHandler.reset();
        }

        activeRoom = newRoom;
        projectileTracker.clear();
        gearSwitcher.reset();
        highlightGearSlots = Collections.emptySet();
        highlightConsumableSlot = -1;
        gearSwitchBlockedWarning = false;

        if (nextHandler != null && nextHandler != prevHandler)
        {
            nextHandler.onEnterRoom(client, newRoom);
        }

        if (newRoom == null)
        {
            consumableManager.reset();
        }

        boolean inNonCombatArea = newRoom == null || !newRoom.isInsideRaid() || !newRoom.isBossRoom() && !newRoom.isPuzzleRoom();
        if (inNonCombatArea && config.autoDisablePrayersOnClear() && HelperPrayerDebouncer.isPlayerAlive(client))
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onNpcSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            handler.onNpcChanged(event, client, tick);
            refreshSnapshotAndPrayerImmediately(handler, tick);
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onNpcDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGameObjectSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGameObjectDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGroundObjectSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGroundObjectDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGraphicsObjectCreated(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            handler.onProjectileMoved(event, client, tick);
            refreshSnapshotAndPrayerImmediately(handler, tick);
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            handler.onAnimationChanged(event, client, tick);
            refreshSnapshotAndPrayerImmediately(handler, tick);
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getMessage() != null)
        {
            consumableManager.onChatMessage(event.getMessage());
        }
        ToaRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onChatMessage(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    private ToaRoomHandler activeHandler()
    {
        return activeRoom != null ? roomHandlers.get(activeRoom) : null;
    }

    private void refreshSnapshotAndPrayerImmediately(ToaRoomHandler handler, int tick)
    {
        if (activeRoom == null)
        {
            return;
        }
        currentSnapshot = handler.buildSnapshot(client, config, activeRoom, tick);
        if (config.autoSwitchOverheadPrayers())
        {
            applyOverheadOnly(currentSnapshot, tick);
        }
    }

    void applyPrayerAssists(ToaRoomSnapshot snapshot, int tick)
    {
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return;
        }
        if (snapshot.isForcePrayerReset())
        {
            prayerDebouncer.reset();
        }
        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        if (config.autoSwitchOverheadPrayers())
        {
            applyOverheadOnly(snapshot, tick);
        }
        if (config.autoOffensivePrayer())
        {
            applyOffensiveOnly(snapshot, tick);
        }
        if (!snapshot.isCombatActive() && config.autoDisablePrayersOnClear()
                && activeRoom != null && activeRoom.isInsideRaid() && !activeRoom.isBossRoom() && !activeRoom.isPuzzleRoom())
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    private void applyOverheadOnly(ToaRoomSnapshot snapshot, int tick)
    {
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        if (snapshot.isForcePrayerReset())
        {
            prayerDebouncer.reset();
        }
        Prayer target = snapshot.getRequiredOverhead();
        Rs2PrayerEnum rs2 = toRs2PrayerEnum(target);
        if (rs2 != null && client.getRealSkillLevel(Skill.PRAYER) >= rs2.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, target, rs2);
            prayerDebouncer.tryToggle(rs2, true, active, tick);
        }
    }

    private void applyOffensiveOnly(ToaRoomSnapshot snapshot, int tick)
    {
        if (!snapshot.isCombatActive())
        {
            return;
        }
        ToaCombatStyle style = ToaCombatStyle.classifyEquippedWeapon(equippedWeaponId, equippedWeaponName);
        if (style == null && snapshot.getRecommendedGearStyle() != null)
        {
            style = snapshot.getRecommendedGearStyle().toPrayerStyle();
        }
        if (style == null)
        {
            return;
        }
        Rs2PrayerEnum targetOff = offensivePrayerSelector.apply(style);
        if (targetOff != null && client.getRealSkillLevel(Skill.PRAYER) >= targetOff.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOff);
            prayerDebouncer.tryToggle(targetOff, true, active, tick);
        }
    }

    private void applyGearSwitchAssists(ToaRoomSnapshot snapshot, int tick, boolean blockingUi)
    {
        ToaCombatStyle targetStyle = snapshot.getRecommendedGearStyle();
        if (targetStyle == null)
        {
            highlightGearSlots = Collections.emptySet();
            gearSwitchBlockedWarning = false;
            return;
        }

        String rawList = resolveGearList(targetStyle, snapshot.isUseKephriMeleeOverride());
        List<String> entries = ToaGearSwitcher.parseConfiguredEntries(rawList);
        if (targetStyle != ToaCombatStyle.MAGIC && config.restoreBaseArmour())
        {
            entries = ToaGearSwitcher.withBaseArmour(entries, baseArmourIds);
        }
        ToaGearSwitcher.SwitchPlan plan = ToaGearSwitcher.planGearSwitch(
                entries,
                cachedInventorySnapshot,
                equippedWeaponId,
                equippedWeaponName,
                wearingOffhand,
                cachedEmptyInventorySlots
        );

        gearSwitchBlockedWarning = plan.isBlockedTwoHandedForFullInventory();
        if (plan.getActions().isEmpty())
        {
            highlightGearSlots = Collections.emptySet();
            return;
        }

        Set<Integer> slots = new HashSet<>();
        for (ToaGearSwitcher.EquipAction act : plan.getActions())
        {
            slots.add(act.getSlot());
        }
        highlightGearSlots = slots;

        if (!config.autoGearSwitch() || blockingUi)
        {
            return;
        }

        gearSwitcher.tryDispatch(targetStyle, plan, tick, action ->
        {
            String target = "<col=ff9040>" + action.getItemName() + "</col>";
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

    private String resolveGearList(ToaCombatStyle style, boolean kephriOverride)
    {
        switch (style)
        {
            case CORE_SPEC:
                return config.coreSpecSwitchGear();
            case RANGED:
                return config.rangedSwitchGear();
            case MAGIC:
                return config.magicSwitchGear();
            case MELEE:
            default:
                return kephriOverride ? config.kephriMeleeOverride() : config.meleeSwitchGear();
        }
    }

    private void applyConsumableAssists(ToaRoom room, int tick, boolean blockingUi)
    {
        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
        int prayerPts = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        int maxDrain = computeMaxCombatStatDrain();
        int saltsTimer = client.getVarbitValue(ToaConstants.VARBIT_SALTS_TIMER);

        ToaConsumableManager.ConsumableInput input = ToaConsumableManager.ConsumableInput.builder()
                .alive(HelperPrayerDebouncer.isPlayerAlive(client))
                .inRaid(room != null && room.isInsideRaid())
                .inBossRoom(room != null && room.isBossRoom())
                .blockingUiOpen(blockingUi)
                .currentHp(currentHp)
                .maxHp(maxHp)
                .prayerPoints(prayerPts)
                .maxPrayerPoints(maxPrayer)
                .maxCombatStatDrain(maxDrain)
                .saltsTimerValue(saltsTimer)
                .currentTick(tick)
                .autoEatFood(config.autoEatFood())
                .eatAtHpPercent(config.eatAtHpPercent())
                .usePanicAmbrosia(config.usePanicAmbrosia())
                .panicAmbrosiaHpPercent(config.panicAmbrosiaHpPercent())
                .autoDrinkPrayer(config.autoDrinkPrayer())
                .drinkPrayerAtPoints(config.drinkPrayerAtPoints())
                .autoBrewRestorePairing(config.autoBrewRestorePairing())
                .brewSipsPerRestore(config.brewSipsPerRestore())
                .autoCrushSmellingSalts(config.autoCrushSmellingSalts())
                .onADiet(config.onADietActive() || consumableManager.isAutoDetectedOnADiet())
                .dehydration(config.dehydrationActive() || consumableManager.isAutoDetectedDehydration())
                .inventory(cachedInventorySnapshot)
                .build();

        ToaConsumableManager.ConsumePlan plan = consumableManager.planNextAction(input);
        highlightConsumableSlot = !plan.isEmpty() ? plan.getActions().get(0).getSlot() : -1;

        if (!plan.isEmpty())
        {
            consumableManager.tryExecute(client, clientInvoker, input);
        }
    }

    private int computeMaxCombatStatDrain()
    {
        int maxDrain = 0;
        Skill[] skills = {Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.RANGED, Skill.MAGIC};
        for (Skill s : skills)
        {
            int drain = client.getRealSkillLevel(s) - client.getBoostedSkillLevel(s);
            if (drain > maxDrain)
            {
                maxDrain = drain;
            }
        }
        return maxDrain;
    }

    private void handleAlerts(ToaRoomSnapshot snapshot, int tick)
    {
        if (!config.soundAlerts())
        {
            return;
        }
        boolean lowPrayer = activeRoom != null && activeRoom.isBossRoom()
                && client.getBoostedSkillLevel(Skill.PRAYER) <= LOW_PRAYER_SOUND_THRESHOLD;
        if ((snapshot.isTriggerSoundAlert() || lowPrayer)
                && (tick - lastSoundAlertTick) >= SOUND_ALERT_COOLDOWN_TICKS)
        {
            lastSoundAlertTick = tick;
            Rs2SoundAlert.triggerAlert(null, config.soundVolume());
        }
    }

    private boolean isBlockingUiOpen()
    {
        return client.isMenuOpen() || client.isWidgetSelected() || isBankOrGeOpen();
    }

    private void updateBaseArmourSnapshot(ItemContainer equip)
    {
        int[] armourIds = new int[BASE_ARMOUR_SLOTS.length];
        String[] armourNames = new String[BASE_ARMOUR_SLOTS.length];
        for (int i = 0; i < BASE_ARMOUR_SLOTS.length; i++)
        {
            Item item = equip.getItem(BASE_ARMOUR_SLOTS[i].getSlotIdx());
            if (item != null && item.getId() > 0)
            {
                armourIds[i] = item.getId();
                ItemComposition comp = client.getItemDefinition(item.getId());
                armourNames[i] = comp != null ? comp.getName() : null;
            }
        }
        ToaCombatStyle wornStyle = equippedWeaponId > 0
                ? ToaCombatStyle.classifyEquippedWeapon(equippedWeaponId, equippedWeaponName)
                : null;
        List<Integer> captured = ToaGearSwitcher.captureBaseArmour(
                wornStyle,
                armourIds,
                armourNames,
                ToaGearSwitcher.parseConfiguredEntries(config.magicSwitchGear()));
        if (captured != null)
        {
            baseArmourIds = captured;
        }
    }

    private void refreshInventoryAndEquipmentCache()
    {
        if (client == null)
        {
            return;
        }
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        if (equip != null)
        {
            Item weapon = equip.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx());
            if (weapon != null && weapon.getId() > 0)
            {
                equippedWeaponId = weapon.getId();
                ItemComposition comp = client.getItemDefinition(weapon.getId());
                equippedWeaponName = comp != null ? comp.getName() : null;
            }
            else
            {
                equippedWeaponId = -1;
                equippedWeaponName = null;
            }
            Item offhand = equip.getItem(EquipmentInventorySlot.SHIELD.getSlotIdx());
            wearingOffhand = offhand != null && offhand.getId() > 0;
            updateBaseArmourSnapshot(equip);
        }
        else
        {
            equippedWeaponId = -1;
            equippedWeaponName = null;
            wearingOffhand = false;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget[] dynamicChildren = invWidget != null ? invWidget.getDynamicChildren() : null;
        if (inv != null)
        {
            Item[] items = inv.getItems();
            List<ToaGearSwitcher.InventoryItemSnapshot> snaps = new ArrayList<>(items.length);
            int empty = 0;
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item == null || item.getId() <= 0)
                {
                    empty++;
                    continue;
                }
                ItemComposition comp = client.getItemDefinition(item.getId());
                String name = comp != null ? comp.getName() : "";
                boolean noted = comp != null && comp.getNote() != -1;
                String[] compActions = comp != null ? comp.getInventoryActions() : null;
                String[] widgetActions = (dynamicChildren != null && slot < dynamicChildren.length
                        && dynamicChildren[slot] != null)
                        ? dynamicChildren[slot].getActions()
                        : null;
                snaps.add(new ToaGearSwitcher.InventoryItemSnapshot(
                        slot, item.getId(), name, noted, widgetActions, compActions));
            }
            cachedInventorySnapshot = snaps;
            cachedEmptyInventorySlots = Math.max(empty, 28 - items.length);
        }
        else
        {
            cachedInventorySnapshot = Collections.emptyList();
            cachedEmptyInventorySlots = 28;
        }

        cachedSupplyStatuses = supplyCalculator.evaluateSupplies();
    }

    // --- Menu Entry Swaps ---

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (client.isMenuOpen() || client.isWidgetSelected() || activeRoom == null)
        {
            return;
        }
        Menu root = client.getMenu();
        if (root == null)
        {
            return;
        }
        if (config.shiftClickWalkHere() && client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            if (applyShiftWalkHereSwap(root))
            {
                return;
            }
        }
        if (config.leftClickPrioritySwaps())
        {
            applyRoomPrioritySwap(root, activeRoom);
        }
    }

    static boolean applyShiftWalkHereSwap(Menu root)
    {
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        MenuEntry top = entries[entries.length - 1];
        if (top == null || top.getType() == MenuAction.WALK || top.getNpc() == null)
        {
            return false;
        }
        for (int i = entries.length - 2; i >= 0; i--)
        {
            if (entries[i] != null && entries[i].getType() == MenuAction.WALK)
            {
                MenuEntry walkEntry = entries[i];
                entries[i] = top;
                entries[entries.length - 1] = walkEntry;
                root.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    static boolean applyRoomPrioritySwap(Menu root, ToaRoom room)
    {
        if (room != ToaRoom.APMEKEN && room != ToaRoom.KEPHRI)
        {
            return false;
        }
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }

        int bestIdx = -1;
        int bestPriority = Integer.MIN_VALUE;
        for (int i = 0; i < entries.length; i++)
        {
            MenuEntry entry = entries[i];
            if (entry == null || !"Attack".equalsIgnoreCase(Text.removeTags(entry.getOption())))
            {
                continue;
            }
            NPC npc = entry.getNpc();
            if (npc == null)
            {
                continue;
            }
            int priority = npcAttackPriority(room, npc.getId());
            if (priority > bestPriority)
            {
                bestPriority = priority;
                bestIdx = i;
            }
        }

        if (bestIdx >= 0 && bestIdx != entries.length - 1 && bestPriority > 0)
        {
            MenuEntry top = entries[entries.length - 1];
            int topPriority = top.getNpc() != null ? npcAttackPriority(room, top.getNpc().getId()) : -1;
            if (bestPriority > topPriority)
            {
                entries[entries.length - 1] = entries[bestIdx];
                entries[bestIdx] = top;
                root.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    static int npcAttackPriority(ToaRoom room, int npcId)
    {
        if (room == ToaRoom.APMEKEN)
        {
            if (npcId == ToaConstants.NPC_BABOON_SHAMAN) return 100;
            if (npcId == ToaConstants.NPC_BABOON_VOLATILE) return 90;
            if (npcId == ToaConstants.NPC_BABOON_CURSED) return 80;
            if (ToaConstants.APMEKEN_MAGE_BABOON_IDS.contains(npcId)
                    || ToaConstants.APMEKEN_RANGED_BABOON_IDS.contains(npcId)
                    || ToaConstants.APMEKEN_MELEE_BABOON_IDS.contains(npcId))
            {
                return 50;
            }
            if (npcId == ToaConstants.NPC_BABOON_THRALL) return 10;
        }
        else if (room == ToaRoom.KEPHRI)
        {
            if (npcId == ToaConstants.NPC_KEPHRI_SWARM) return 100;
            if (npcId == ToaConstants.NPC_KEPHRI_ARCANE) return 80;
            if (npcId == ToaConstants.NPC_KEPHRI_SPITTING) return 70;
            if (npcId == ToaConstants.NPC_KEPHRI_SOLDIER) return 60;
            if (ToaConstants.KEPHRI_BOSS_ALIVE_IDS.contains(npcId)) return 40;
            if (npcId == ToaConstants.NPC_KEPHRI_AGILE) return 10;
        }
        return 0;
    }

    // --- Prayer Helpers ---

    static Rs2PrayerEnum toRs2PrayerEnum(Prayer prayer)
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
            case REDEMPTION:
                return Rs2PrayerEnum.REDEMPTION;
            default:
                return null;
        }
    }

    private static Rs2PrayerEnum defaultOffensivePrayer(ToaCombatStyle style)
    {
        if (style == null)
        {
            return null;
        }
        switch (style.toPrayerStyle())
        {
            case RANGED:
                return Rs2Prayer.getBestRangePrayer();
            case MAGIC:
                return Rs2Prayer.getBestMagePrayer();
            case MELEE:
            default:
                return Rs2Prayer.getBestMeleePrayer();
        }
    }

    // --- Bank & GE Supply Filter Forwarding ---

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
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        bankInterface.onItemContainerChanged(event);
        if (event.getContainerId() == InventoryID.INV
                || event.getContainerId() == InventoryID.WORN
                || event.getContainerId() == InventoryID.BANK)
        {
            geInterface.refreshMissingTradeableIds();
            refreshInventoryAndEquipmentCache();
        }
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        geInterface.onGrandExchangeSearched(event);
    }
}
