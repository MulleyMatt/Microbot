package net.runelite.client.plugins.microbot.cox;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.InstanceTemplates;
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
import net.runelite.api.WorldView;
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
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.cox.overlays.CoxFlashOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxHudOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxSceneOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxWidgetOverlay;
import net.runelite.client.plugins.microbot.cox.rooms.CoxRoomHandler;
import net.runelite.client.plugins.microbot.cox.rooms.CrabsPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.GuardiansHandler;
import net.runelite.client.plugins.microbot.cox.rooms.IceDemonPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.MuttadilesHandler;
import net.runelite.client.plugins.microbot.cox.rooms.MysticsHandler;
import net.runelite.client.plugins.microbot.cox.rooms.OlmHandler;
import net.runelite.client.plugins.microbot.cox.rooms.PrepRoomHandler;
import net.runelite.client.plugins.microbot.cox.rooms.ShamansHandler;
import net.runelite.client.plugins.microbot.cox.rooms.TektonHandler;
import net.runelite.client.plugins.microbot.cox.rooms.ThievingPuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.TightropePuzzleHandler;
import net.runelite.client.plugins.microbot.cox.rooms.VanguardsHandler;
import net.runelite.client.plugins.microbot.cox.rooms.VasaHandler;
import net.runelite.client.plugins.microbot.cox.rooms.VespulaHandler;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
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
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Interactive Chambers of Xeric (CoX) Raid Helper Plugin.
 * Routes RuneLite events to modular room handlers (Crabs, Ice Demon, Thieving, Tightrope,
 * Tekton, Vasa, Vespula, Vanguards, Muttadiles, Guardians, Shamans, Mystics, Prep, Great Olm)
 * and provides client-thread-safe / humanized overhead & offensive prayers, gear switching,
 * auto-eat & CoX potions, Arceuus Thralls, Bank/GE supply filters, and safe-tile / head-turn overlays.
 */
@Slf4j
@PluginDescriptor(
        name = "Chambers of Xeric Helper",
        description = "CoX puzzle solvers, Great Olm head-turn & safe tiles, debounced auto-prayers, auto gear switches, and auto eat/potions",
        tags = {"user", "cox", "chambers", "xeric", "olm", "raid", "helper", "pvm", "microbot"},
        enabledByDefault = false
)
public class CoxPlugin extends Plugin
{
    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    private static final int SOUND_ALERT_COOLDOWN_TICKS = 6;
    private static final int LOW_PRAYER_SOUND_THRESHOLD = 10;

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

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private CoxConfig config;

    @Inject
    private CoxSupplyCalculator supplyCalculator;

    @Inject
    private CoxBankInterface bankInterface;

    @Inject
    private CoxGrandExchangeInterface geInterface;

    @Inject
    private CoxHudOverlay hudOverlay;

    @Inject
    private CoxSceneOverlay sceneOverlay;

    @Inject
    private CoxPrayerHelperOverlay prayerHelperOverlay;

    @Inject
    private CoxWidgetOverlay widgetOverlay;

    @Inject
    private CoxFlashOverlay flashOverlay;

    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();
    private final CoxGearSwitcher gearSwitcher = new CoxGearSwitcher();
    private final CoxConsumableManager consumableManager = new CoxConsumableManager();
    private final CoxHumanizer humanizer = new CoxHumanizer();
    private final CoxHumanizedInput humanizedInput = new CoxHumanizedInput();

    private final ThievingPuzzleHandler thievingHandler = new ThievingPuzzleHandler();
    private final Map<CoxRoom, CoxRoomHandler> roomHandlers = new EnumMap<>(CoxRoom.class);
    private final List<CoxRoomHandler> allHandlers = new ArrayList<>();

    Function<CoxCombatStyle, Rs2PrayerEnum> offensivePrayerSelector = CoxPlugin::defaultOffensivePrayer;
    Predicate<Rs2Thrall> thrallRuneChecker = thrall -> thrall != null && Rs2Magic.hasRequiredRunes(thrall);

    private int totalTicks = 0;
    private int lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
    private int lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;

    @Getter
    private volatile CoxRoom activeRoom = null;
    @Getter
    private volatile CoxRoomSnapshot currentSnapshot = CoxRoomSnapshot.empty(null);
    @Getter
    private volatile boolean gearSwitchBlockedWarning = false;
    @Getter
    private volatile List<CoxSupplyCalculator.SupplyStatus> cachedSupplyStatuses = Collections.emptyList();
    @Getter
    private volatile CoxSupplyCalculator.InRaidPrepStatus cachedInRaidPrepStatus = null;
    @Getter
    private volatile Set<Integer> highlightGearSlots = Collections.emptySet();
    @Getter
    private volatile int highlightConsumableSlot = -1;
    @Getter
    private volatile int highlightThrallComponentId = -1;

    private volatile int equippedWeaponId = -1;
    private volatile String equippedWeaponName = null;
    private volatile boolean wearingOffhand = false;
    private volatile boolean hasBookOfTheDead = false;
    private volatile List<Integer> baseArmourIds = Collections.emptyList();
    private volatile int cachedEmptyInventorySlots = 0;
    private volatile List<CoxGearSwitcher.InventoryItemSnapshot> cachedInventorySnapshot = Collections.emptyList();

    public CoxPlugin()
    {
        registerHandler(new PrepRoomHandler());
        registerHandler(new CrabsPuzzleHandler());
        registerHandler(new IceDemonPuzzleHandler(projectileTracker));
        registerHandler(thievingHandler);
        registerHandler(new TightropePuzzleHandler());
        registerHandler(new TektonHandler(projectileTracker));
        registerHandler(new VasaHandler(projectileTracker));
        registerHandler(new VespulaHandler());
        registerHandler(new VanguardsHandler());
        registerHandler(new MuttadilesHandler());
        registerHandler(new GuardiansHandler());
        registerHandler(new ShamansHandler(projectileTracker));
        registerHandler(new MysticsHandler(projectileTracker));
        registerHandler(new OlmHandler(projectileTracker));
    }

    private void registerHandler(CoxRoomHandler handler)
    {
        allHandlers.add(handler);
        for (CoxRoom room : handler.getHandledRooms())
        {
            roomHandlers.put(room, handler);
        }
    }

    HelperPrayerDebouncer getPrayerDebouncer()
    {
        return prayerDebouncer;
    }

    CoxGearSwitcher getGearSwitcher()
    {
        return gearSwitcher;
    }

    CoxConsumableManager getConsumableManager()
    {
        return consumableManager;
    }

    public CoxHumanizer getHumanizer()
    {
        return humanizer;
    }

    CoxHumanizedInput getHumanizedInput()
    {
        return humanizedInput;
    }

    HelperClientInvoker getClientInvoker()
    {
        return clientInvoker;
    }

    @Provides
    CoxConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(CoxConfig.class);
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

        humanizedInput.shutdown();
        humanizer.resetSession();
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
        currentSnapshot = CoxRoomSnapshot.empty(null);
        gearSwitchBlockedWarning = false;
        highlightGearSlots = Collections.emptySet();
        highlightConsumableSlot = -1;
        highlightThrallComponentId = -1;
        cachedInRaidPrepStatus = null;
        lastThrallCastTick = -THRALL_RECAST_DEBOUNCE_TICKS;
        projectileTracker.clear();
        prayerDebouncer.reset();
        gearSwitcher.reset();
        consumableManager.reset();
        humanizedInput.cancelPending();
        for (CoxRoomHandler handler : allHandlers)
        {
            handler.reset();
        }
    }

    public boolean isBankOrGeOpen()
    {
        return bankInterface.isBankOpen() || geInterface.isAtGrandExchange();
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (CoxConfig.GROUP.equals(event.getGroup()))
        {
            humanizedInput.cancelPending();
            humanizer.invalidateThresholdCache();
        }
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
            humanizedInput.cancelPending();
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

        Player local = client.getLocalPlayer();
        if (local != null && local.getName() != null)
        {
            humanizer.ensurePersonalityForAccount(local.getName());
        }
        humanizer.onActivityTick(totalTicks, config.humanizationProfile());

        CoxRoom detectedRoom = detectCurrentRoom();
        handleRoomTransition(detectedRoom, tick);

        refreshInventoryAndEquipmentCache();
        humanizedInput.refreshWidgetBoundsCache(client);

        if (activeRoom == null)
        {
            currentSnapshot = CoxRoomSnapshot.empty(null);
            highlightGearSlots = Collections.emptySet();
            highlightConsumableSlot = -1;
            highlightThrallComponentId = -1;
            return;
        }

        CoxRoomHandler handler = roomHandlers.get(activeRoom);
        if (handler != null)
        {
            handler.onGameTick(client, config, tick);
            currentSnapshot = handler.buildSnapshot(client, config, activeRoom, tick);
        }
        else
        {
            currentSnapshot = CoxRoomSnapshot.empty(activeRoom);
        }

        boolean blockingUi = isBlockingUiOpen();
        applyPrayerAssists(currentSnapshot, tick);
        applyGearSwitchAssists(currentSnapshot, tick, blockingUi);
        applyConsumableAssists(activeRoom, currentSnapshot, tick, blockingUi);
        applyThrallAssist(activeRoom, currentSnapshot, tick, blockingUi);
        handleAlerts(currentSnapshot, tick);
    }

    private CoxRoom detectCurrentRoom()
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
        if (templateWp != null && templateWp.getRegionID() == CoxConstants.REGION_OLM)
        {
            return CoxRoom.OLM;
        }

        if (client.getVarbitValue(CoxConstants.VARBIT_IN_RAID) != 1)
        {
            return null;
        }

        WorldView wv = client.getTopLevelWorldView();
        if (wv == null || wv.getInstanceTemplateChunks() == null)
        {
            return templateWp != null ? CoxRoom.fromRegionId(templateWp.getRegionID()) : null;
        }

        int plane = wv.getPlane();
        int chunkX = lp.getSceneX() / 8;
        int chunkY = lp.getSceneY() / 8;
        int[][][] chunks = wv.getInstanceTemplateChunks();
        if (plane < 0 || plane >= chunks.length
                || chunkX < 0 || chunkX >= chunks[plane].length
                || chunkY < 0 || chunkY >= chunks[plane][chunkX].length)
        {
            return null;
        }
        int chunkData = chunks[plane][chunkX][chunkY];
        InstanceTemplates template = InstanceTemplates.findMatch(chunkData);
        return CoxRoom.fromInstanceTemplate(template);
    }

    private void handleRoomTransition(CoxRoom newRoom, int tick)
    {
        if (newRoom == activeRoom)
        {
            return;
        }
        CoxRoom prev = activeRoom;
        CoxRoomHandler prevHandler = prev != null ? roomHandlers.get(prev) : null;
        CoxRoomHandler nextHandler = newRoom != null ? roomHandlers.get(newRoom) : null;
        if (prevHandler != null && prevHandler != nextHandler)
        {
            prevHandler.reset();
        }
        if (prev == null && newRoom != null)
        {
            humanizer.onRaidStart(config.humanizationProfile());
        }
        else if (prev != null && newRoom != null && (prev.isCombatRoom() || prev.isPuzzleRoom()))
        {
            humanizer.onRoomCompleted();
        }

        activeRoom = newRoom;
        projectileTracker.clear();
        gearSwitcher.reset();
        humanizedInput.cancelPending();
        highlightGearSlots = Collections.emptySet();
        highlightConsumableSlot = -1;
        highlightThrallComponentId = -1;
        gearSwitchBlockedWarning = false;

        if (nextHandler != null && nextHandler != prevHandler)
        {
            nextHandler.onEnterRoom(client, newRoom);
        }

        if (newRoom == null)
        {
            consumableManager.reset();
            humanizer.resetSession();
        }

        boolean inNonCombatArea = newRoom == null || newRoom.isPrepRoom() || newRoom == CoxRoom.END;
        if (inNonCombatArea && config.autoDisablePrayersOnClear() && HelperPrayerDebouncer.isPlayerAlive(client))
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onNpcSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        CoxRoomHandler handler = activeHandler();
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
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onNpcDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGameObjectSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGameObjectDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGroundObjectSpawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGroundObjectDespawned(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            handler.onGraphicsObjectCreated(event, client, HelperPrayerDebouncer.resolveTick(client, totalTicks));
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        CoxRoomHandler handler = activeHandler();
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
        CoxRoomHandler handler = activeHandler();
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
        CoxRoomHandler handler = activeHandler();
        if (handler != null)
        {
            int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
            handler.onChatMessage(event, client, tick);
            refreshSnapshotAndPrayerImmediately(handler, tick);
        }
    }

    private CoxRoomHandler activeHandler()
    {
        return activeRoom != null ? roomHandlers.get(activeRoom) : null;
    }

    private void refreshSnapshotAndPrayerImmediately(CoxRoomHandler handler, int tick)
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

    void applyPrayerAssists(CoxRoomSnapshot snapshot, int tick)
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
                && activeRoom != null && activeRoom.isPrepRoom())
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    private void applyOverheadOnly(CoxRoomSnapshot snapshot, int tick)
    {
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        Prayer target = snapshot.getRequiredOverhead();
        Rs2PrayerEnum rs2 = toRs2PrayerEnum(target);
        if (rs2 != null && client.getRealSkillLevel(Skill.PRAYER) >= rs2.getLevel())
        {
            boolean active = HelperPrayerDebouncer.isPrayerActive(client, target, rs2);
            HelperHumanizationProfile profile = config.humanizationProfile();
            if (profile == null || !profile.isEnabled())
            {
                prayerDebouncer.tryToggle(rs2, true, active, tick);
            }
            else if (!active)
            {
                boolean urgentSphere = snapshot.getUrgentAlertText() != null
                        && snapshot.getUrgentAlertText().contains("SPHERE");
                int delayMs = humanizer.sampleOverheadPrayerDelayMs(profile, urgentSphere);
                humanizedInput.schedulePrayerTask(true, delayMs,
                        () -> HelperPrayerDebouncer.isPlayerAlive(client)
                                && client.getBoostedSkillLevel(Skill.PRAYER) > 0,
                        () -> prayerDebouncer.tryToggle(rs2, true,
                                HelperPrayerDebouncer.isPrayerActive(client, target, rs2), tick));
            }
        }
    }

    private void applyOffensiveOnly(CoxRoomSnapshot snapshot, int tick)
    {
        if (!snapshot.isCombatActive())
        {
            return;
        }
        CoxCombatStyle style = CoxCombatStyle.classifyEquippedWeapon(equippedWeaponId, equippedWeaponName);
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
            HelperHumanizationProfile profile = config.humanizationProfile();
            if (profile == null || !profile.isEnabled())
            {
                prayerDebouncer.tryToggle(targetOff, true, active, tick);
            }
            else if (!active)
            {
                int delayMs = humanizer.sampleOffensivePrayerDelayMs(profile);
                humanizedInput.schedulePrayerTask(false, delayMs,
                        () -> HelperPrayerDebouncer.isPlayerAlive(client)
                                && client.getBoostedSkillLevel(Skill.PRAYER) > 0,
                        () -> prayerDebouncer.tryToggle(targetOff, true,
                                HelperPrayerDebouncer.isPrayerActive(client, targetOff), tick));
            }
        }
    }

    private void applyGearSwitchAssists(CoxRoomSnapshot snapshot, int tick, boolean blockingUi)
    {
        CoxCombatStyle targetStyle = snapshot.getRecommendedGearStyle();
        if (targetStyle == null)
        {
            highlightGearSlots = Collections.emptySet();
            gearSwitchBlockedWarning = false;
            return;
        }

        String rawList = resolveGearList(targetStyle);
        List<String> entries = CoxGearSwitcher.parseConfiguredEntries(rawList);
        if (targetStyle != CoxCombatStyle.MAGIC && targetStyle != CoxCombatStyle.PICKAXE)
        {
            entries = CoxGearSwitcher.withBaseArmour(entries, baseArmourIds);
        }

        CoxGearSwitcher.SwitchPlan plan = CoxGearSwitcher.planGearSwitch(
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
        for (CoxGearSwitcher.EquipAction act : plan.getActions())
        {
            slots.add(act.getSlot());
        }
        highlightGearSlots = slots;

        if (!config.autoGearSwitching() || blockingUi)
        {
            return;
        }

        HelperHumanizationProfile profile = config.humanizationProfile();
        if (profile != null && profile.isEnabled() && config.staggerGearSwitches())
        {
            if (gearSwitcher.canAttemptSwitch(targetStyle, tick))
            {
                gearSwitcher.markDispatched(targetStyle, tick);
                humanizedInput.scheduleGearSwitch(
                        client,
                        humanizer,
                        profile,
                        true,
                        plan.getActions(),
                        () -> activeRoom != null && !isBlockingUiOpen()
                );
            }
        }
        else
        {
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
    }

    private String resolveGearList(CoxCombatStyle style)
    {
        switch (style)
        {
            case SPEC:
                return config.specGear();
            case PICKAXE:
                return config.pickaxeGear();
            case RANGED:
                return config.rangedGear();
            case MAGIC:
                return config.magicGear();
            case MELEE:
            default:
                return config.meleeGear();
        }
    }

    private void applyConsumableAssists(
            CoxRoom room,
            CoxRoomSnapshot snapshot,
            int tick,
            boolean blockingUi)
    {
        HelperHumanizationProfile profile = config.humanizationProfile();
        int effectiveEatPct = humanizer.getEffectiveEatHpPercent(
                config.eatAtHpPercent(), profile, config.fuzzConsumableThresholds());
        int effectivePrayerPts = humanizer.getEffectivePrayerPoints(
                config.drinkPrayerAtPoints(), profile, config.fuzzConsumableThresholds());
        int effectiveStaminaPct = humanizer.getEffectiveStaminaEnergy(
                config.drinkStaminaAtEnergy(), profile, config.fuzzConsumableThresholds());

        CoxConsumableManager.ConsumableInput input = CoxConsumableManager.ConsumableInput.builder()
                .alive(HelperPrayerDebouncer.isPlayerAlive(client))
                .inRaid(room != null && room.isInsideRaid())
                .inCombatRoom(room != null && room.isCombatRoom())
                .inOlmRoom(room == CoxRoom.OLM)
                .combatActive(snapshot != null && snapshot.isCombatActive())
                .blockingUiOpen(blockingUi)
                .currentHp(client.getBoostedSkillLevel(Skill.HITPOINTS))
                .maxHp(client.getRealSkillLevel(Skill.HITPOINTS))
                .prayerPoints(client.getBoostedSkillLevel(Skill.PRAYER))
                .maxPrayerPoints(client.getRealSkillLevel(Skill.PRAYER))
                .maxCombatStatDrain(computeMaxCombatStatDrain())
                .overloadTimerValue(client.getVarbitValue(CoxConstants.VARBIT_OVERLOAD_TIMER))
                .prayerEnhanceTimerValue(client.getVarbitValue(CoxConstants.VARBIT_PRAYER_ENHANCE_TIMER))
                .poisonValue(client.getVarpValue(CoxConstants.VARP_POISON))
                .staminaActive(client.getVarbitValue(CoxConstants.VARBIT_STAMINA_ACTIVE) > 0)
                .runEnergy(client.getEnergy() / 100)
                .currentTick(tick)
                .autoEatFood(config.autoEatFood())
                .eatAtHpPercent(effectiveEatPct)
                .criticalHpPercent(config.criticalHpPercent())
                .preferBrewsAtOlm(config.preferBrewsAtOlm())
                .autoDrinkPrayer(config.autoDrinkPrayer())
                .drinkPrayerAtPoints(effectivePrayerPts)
                .autoBrewRestorePairing(config.autoBrewRestorePairing())
                .brewSipsPerRestore(config.brewSipsPerRestore())
                .autoDrinkOverload(config.autoDrinkOverload())
                .autoDrinkPrayerEnhance(config.autoDrinkPrayerEnhance())
                .autoCurePoison(config.autoCurePoison())
                .autoDrinkStamina(config.autoDrinkStamina())
                .drinkStaminaAtEnergy(effectiveStaminaPct)
                .inventory(cachedInventorySnapshot)
                .build();

        CoxConsumableManager.ConsumePlan plan = consumableManager.planNextAction(input);
        highlightConsumableSlot = !plan.isEmpty() ? plan.getActions().get(0).getSlot() : -1;
        if (plan.isEmpty())
        {
            return;
        }

        if (profile == null || !profile.isEnabled())
        {
            consumableManager.tryExecute(client, clientInvoker, input);
        }
        else
        {
            boolean critical = plan.getActions().get(0).getKind() == CoxConsumableManager.ConsumeKind.EAT_SOLID
                    || plan.getActions().get(0).getKind() == CoxConsumableManager.ConsumeKind.EAT_KARAMBWAN_COMBO;
            int delayMs = humanizer.sampleConsumableDelayMs(profile, critical);
            for (CoxConsumableManager.ConsumeAction act : plan.getActions())
            {
                consumableManager.recordExecutedAction(act, tick);
                humanizedInput.scheduleInventoryAction(
                        client,
                        humanizer,
                        profile,
                        act.getSlot(),
                        act.getItemId(),
                        act.getItemName(),
                        act.getOption(),
                        act.getIdentifier(),
                        delayMs,
                        () -> activeRoom != null && !isBlockingUiOpen()
                );
            }
        }
    }

    private void applyThrallAssist(
            CoxRoom room,
            CoxRoomSnapshot snapshot,
            int tick,
            boolean blockingUi)
    {
        if (!config.autoCastThralls() || room == null || !room.isCombatRoom()
                || blockingUi || snapshot == null || !snapshot.isCombatActive() || snapshot.isSuppressThrall())
        {
            highlightThrallComponentId = -1;
            return;
        }

        boolean activeOrCooldown = client.getVarbitValue(CoxConstants.VARBIT_THRALL_ACTIVE) > 0
                || client.getVarbitValue(CoxConstants.VARBIT_THRALL_COOLDOWN) > 0;
        int spellbook = client.getVarbitValue(CoxConstants.VARBIT_SPELLBOOK);

        if (!shouldAttemptThrallCast(activeOrCooldown, spellbook, hasBookOfTheDead, tick, lastThrallCastTick))
        {
            highlightThrallComponentId = -1;
            return;
        }

        ThrallType type = ThrallType.MAGIC;
        CoxCombatStyle style = snapshot.getRecommendedGearStyle();
        if (style == CoxCombatStyle.RANGED)
        {
            type = ThrallType.RANGED;
        }
        else if (style == CoxCombatStyle.MELEE)
        {
            type = ThrallType.MELEE;
        }

        Rs2Thrall thrall = resolveBestThrall(
                type,
                client.getBoostedSkillLevel(Skill.MAGIC),
                client.getBoostedSkillLevel(Skill.PRAYER),
                thrallRuneChecker
        );
        if (thrall == null)
        {
            highlightThrallComponentId = -1;
            return;
        }

        int componentId = thrallToComponentId(thrall);
        highlightThrallComponentId = componentId;
        if (componentId <= 0)
        {
            return;
        }

        lastThrallCastTick = tick;
        HelperHumanizationProfile profile = config.humanizationProfile();
        if (profile == null || !profile.isEnabled())
        {
            clientInvoker.invokeSpellWidget(client, componentId, thrall.getName());
        }
        else
        {
            int delayMs = humanizer.sampleThrallDelayMs(profile);
            humanizedInput.scheduleSpellCast(
                    client,
                    humanizer,
                    profile,
                    componentId,
                    thrall.getName(),
                    delayMs,
                    () -> activeRoom != null && !isBlockingUiOpen()
            );
        }
    }

    public static boolean shouldAttemptThrallCast(
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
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
        return (currentTick - lastCastTick) >= THRALL_RECAST_DEBOUNCE_TICKS;
    }

    public static Rs2Thrall resolveBestThrall(
            ThrallType type,
            int boostedMagicLevel,
            int boostedPrayerPoints,
            Predicate<Rs2Thrall> runeCheck)
    {
        List<Rs2Thrall> list;
        if (type == ThrallType.RANGED)
        {
            list = Arrays.asList(Rs2Thrall.GREATER_SKELETON, Rs2Thrall.SUPERIOR_SKELETON, Rs2Thrall.LESSER_SKELETON);
        }
        else if (type == ThrallType.MELEE)
        {
            list = Arrays.asList(Rs2Thrall.GREATER_ZOMBIE, Rs2Thrall.SUPERIOR_ZOMBIE, Rs2Thrall.LESSER_ZOMBIE);
        }
        else
        {
            list = Arrays.asList(Rs2Thrall.GREATER_GHOST, Rs2Thrall.SUPERIOR_GHOST, Rs2Thrall.LESSER_GHOST);
        }

        for (Rs2Thrall candidate : list)
        {
            int prayerCost = (candidate == Rs2Thrall.GREATER_GHOST
                    || candidate == Rs2Thrall.GREATER_SKELETON
                    || candidate == Rs2Thrall.GREATER_ZOMBIE) ? 6
                    : ((candidate == Rs2Thrall.SUPERIOR_GHOST
                    || candidate == Rs2Thrall.SUPERIOR_SKELETON
                    || candidate == Rs2Thrall.SUPERIOR_ZOMBIE) ? 4 : 2);
            if (boostedMagicLevel >= candidate.getRequiredLevel()
                    && boostedPrayerPoints >= prayerCost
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

    private void handleAlerts(CoxRoomSnapshot snapshot, int tick)
    {
        if (!config.enableSoundAlerts())
        {
            return;
        }
        boolean lowPrayer = activeRoom != null && activeRoom.isCombatRoom()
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
        CoxCombatStyle wornStyle = equippedWeaponId > 0
                ? CoxCombatStyle.classifyEquippedWeapon(equippedWeaponId, equippedWeaponName)
                : null;
        List<Integer> captured = CoxGearSwitcher.captureBaseArmour(
                wornStyle,
                armourIds,
                armourNames,
                CoxGearSwitcher.parseConfiguredEntries(config.magicGear())
        );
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
        boolean bookEquipped = false;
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
            bookEquipped = offhand != null && offhand.getId() == ItemID.BOOK_OF_THE_DEAD;
            updateBaseArmourSnapshot(equip);
        }
        else
        {
            equippedWeaponId = -1;
            equippedWeaponName = null;
            wearingOffhand = false;
        }

        boolean bookInInv = false;
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget[] dynamicChildren = invWidget != null ? invWidget.getDynamicChildren() : null;
        if (inv != null)
        {
            Item[] items = inv.getItems();
            List<CoxGearSwitcher.InventoryItemSnapshot> snaps = new ArrayList<>(items.length);
            int empty = 0;
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item == null || item.getId() <= 0)
                {
                    empty++;
                    continue;
                }
                if (item.getId() == ItemID.BOOK_OF_THE_DEAD)
                {
                    bookInInv = true;
                }
                ItemComposition comp = client.getItemDefinition(item.getId());
                String name = comp != null ? comp.getName() : "";
                boolean noted = comp != null && comp.getNote() != -1;
                String[] compActions = comp != null ? comp.getInventoryActions() : null;
                String[] widgetActions = (dynamicChildren != null && slot < dynamicChildren.length
                        && dynamicChildren[slot] != null)
                        ? dynamicChildren[slot].getActions()
                        : null;
                snaps.add(new CoxGearSwitcher.InventoryItemSnapshot(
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

        hasBookOfTheDead = bookEquipped || bookInInv;
        cachedSupplyStatuses = supplyCalculator.evaluateSupplies();
        cachedInRaidPrepStatus = CoxSupplyCalculator.evaluateInRaidPrep(cachedInventorySnapshot, config);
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

    boolean applyRoomPrioritySwap(Menu root, CoxRoom room)
    {
        if (room == CoxRoom.VASA)
        {
            return promoteNpcAttack(root, CoxConstants.NPC_VASA_CRYSTAL);
        }
        if (room == CoxRoom.ICE_DEMON)
        {
            return promoteObjectAction(root, CoxConstants.OBJ_BRAZIER_UNLIT, "Light");
        }
        if (room == CoxRoom.THIEVING)
        {
            return deprioritizePoisonChest(root);
        }
        return false;
    }

    static boolean promoteNpcAttack(Menu root, int targetNpcId)
    {
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        MenuEntry top = entries[entries.length - 1];
        if (top != null && top.getNpc() != null && top.getNpc().getId() == targetNpcId)
        {
            return false;
        }
        for (int i = entries.length - 2; i >= 0; i--)
        {
            MenuEntry e = entries[i];
            if (e != null && e.getNpc() != null && e.getNpc().getId() == targetNpcId
                    && "Attack".equalsIgnoreCase(Text.removeTags(e.getOption())))
            {
                entries[i] = top;
                entries[entries.length - 1] = e;
                root.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    static boolean promoteObjectAction(Menu root, int objectId, String option)
    {
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        MenuEntry top = entries[entries.length - 1];
        if (top != null && top.getIdentifier() == objectId
                && option.equalsIgnoreCase(Text.removeTags(top.getOption())))
        {
            return false;
        }
        for (int i = entries.length - 2; i >= 0; i--)
        {
            MenuEntry e = entries[i];
            if (e != null && e.getIdentifier() == objectId
                    && option.equalsIgnoreCase(Text.removeTags(e.getOption())))
            {
                entries[i] = top;
                entries[entries.length - 1] = e;
                root.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    boolean deprioritizePoisonChest(Menu root)
    {
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        MenuEntry top = entries[entries.length - 1];
        if (top == null || top.getIdentifier() != CoxConstants.OBJ_THIEVING_CHEST_CLOSED)
        {
            return false;
        }
        WorldView wv = client != null ? client.getTopLevelWorldView() : null;
        if (wv == null)
        {
            return false;
        }
        WorldPoint chestWp = WorldPoint.fromScene(wv, top.getParam0(), top.getParam1(), wv.getPlane());
        if (!thievingHandler.isKnownPoisonChest(chestWp))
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

    private static Rs2PrayerEnum defaultOffensivePrayer(CoxCombatStyle style)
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
