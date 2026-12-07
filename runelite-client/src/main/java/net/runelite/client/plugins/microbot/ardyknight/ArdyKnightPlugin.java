package net.runelite.client.plugins.microbot.ardyknight;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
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
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizedInput;
import net.runelite.client.plugins.microbot.util.input.InputArbiter;
import net.runelite.client.plugins.microbot.util.input.InputLoop;
import net.runelite.client.plugins.microbot.util.input.StretchMapper;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spells;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.mouse.BotEventGuard;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.Canvas;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

@PluginDescriptor(
        name = PluginDescriptor.Default + "Ardy Knight Helper",
        description = "Hover-activated Ardy Knight pickpocketing helper with auto Shadow Veil, randomized Coin pouch opening, auto-eat, auto Dodgy necklace equip, and Bank/GE supply filters",
        tags = {"user", "thieving", "ardy", "knight", "pickpocket", "helper", "microbot"},
        enabledByDefault = false
)
@Slf4j
public class ArdyKnightPlugin extends Plugin
{
    private static final long MAINTENANCE_PAUSE_MS = 450L;
    private static final long LOW_FOOD_SOUND_COOLDOWN_MS = 4000L;
    private static final long TEMP_PAUSE_POLL_MS = 30L;
    private static final long MAINTENANCE_IN_FLIGHT_WATCHDOG_MS = 8000L;
    private static final int HOVER_PADDING_PX = 4;

    private static final class PickpocketSnapshot
    {
        private final Point clickPoint;
        private final int npcIndex;
        private final String targetName;
        private final MenuAction menuAction;
        private final NPC actor;
        private final Shape hull;
        private final Polygon tilePoly;

        private PickpocketSnapshot(
                Point clickPoint,
                int npcIndex,
                String targetName,
                MenuAction menuAction,
                NPC actor,
                Shape hull,
                Polygon tilePoly)
        {
            this.clickPoint = clickPoint;
            this.npcIndex = npcIndex;
            this.targetName = targetName;
            this.menuAction = menuAction;
            this.actor = actor;
            this.hull = hull;
            this.tilePoly = tilePoly;
        }
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ArdyKnightConfig config;

    @Inject
    private ArdyKnightOverlay hudOverlay;

    @Inject
    private ArdyKnightSceneOverlay sceneOverlay;

    @Inject
    private ArdyKnightInventoryOverlay inventoryOverlay;

    @Inject
    private ArdyKnightFlashOverlay flashOverlay;

    @Inject
    private ArdyKnightBankInterface bankInterface;

    @Inject
    private ArdyKnightGrandExchangeInterface geInterface;

    private final Random random = new Random();
    private final ArdyKnightHumanizer humanizer = new ArdyKnightHumanizer();
    private final HelperHumanizedInput humanizedInput = new HelperHumanizedInput("ArdyKnight-Humanizer");
    private final RealMouseTracker mouseTracker = new RealMouseTracker();
    private final AtomicReference<Point> realMouseCanvasPos = new AtomicReference<>();
    private final AtomicBoolean realMouseOnCanvas = new AtomicBoolean(false);
    private volatile Canvas attachedCanvas;

    private int totalTicks = 0;
    private int lastEatTick = -100;
    private int lastDodgyEquipTick = -100;
    private int lastPouchOpenTick = -100;
    private int lastShadowVeilCastTick = -100;
    private int shadowVeilChatCooldownUntilTick = -1;

    private int eatNoticeReadyTick = -1;
    private int dodgyNoticeReadyTick = -1;
    private int pouchNoticeReadyTick = -1;
    private int shadowVeilDriftReadyTick = -1;
    private int nextTabGlanceTick = -1;

    private final AtomicBoolean maintenanceInFlight = new AtomicBoolean(false);
    private volatile long maintenanceStartedAtMs = 0L;
    private volatile long maintenancePauseUntilMs = 0L;
    private volatile PickpocketSnapshot activePickpocketSnapshot = null;
    private volatile Point virtualKnightClickPoint = null;
    private volatile Point lastSyncedRealMousePos = null;
    private int clicksUntilMicroDrift = 10;

    private boolean wasStunned = false;
    private final AtomicInteger stunOvershootClicksRemaining = new AtomicInteger(0);
    private volatile long stunResumeNotBeforeMs = 0L;

    private ScheduledExecutorService clickExecutor;
    private final AtomicReference<ScheduledFuture<?>> pendingClickFuture = new AtomicReference<>();
    private final AtomicBoolean clickLoopActive = new AtomicBoolean(false);
    private double clickRhythmOffsetMs = 0.0;
    private Instant lastLowFoodSoundAlert = null;

    private Rectangle cachedViewport = null;
    private List<Rectangle> cachedInterfaceBounds = Collections.emptyList();

    private final List<Integer> foodSlots = new ArrayList<>();
    private final Map<Integer, Integer> foodSlotItemIds = new HashMap<>();
    private final Map<Integer, String> foodSlotActions = new HashMap<>();
    private final List<Integer> dodgySlots = new ArrayList<>();

    @Getter
    private volatile int activeEatHpPercent = 50;

    @Getter
    private volatile NPC hoveredKnight = null;

    @Getter
    private volatile boolean hoverActive = false;

    @Getter
    private volatile boolean stunned = false;

    @Getter
    private volatile int currentHp = 0;

    @Getter
    private volatile int maxHp = 0;

    @Getter
    private volatile boolean belowEatThreshold = false;

    @Getter
    private volatile boolean outOfFoodStopActive = false;

    @Getter
    private volatile int coinPouchSlot = -1;

    @Getter
    private volatile int coinPouchCount = 0;

    @Getter
    private volatile int maxCoinPouches = 28;

    @Getter
    private volatile int nextPouchOpenThreshold = 0;

    private int previousCoinPouchCount = 0;
    private int previousOpenThreshold = 0;

    @Getter
    private volatile int foodSlot = -1;

    @Getter
    private volatile int foodItemId = -1;

    @Getter
    private volatile String foodAction = "Eat";

    @Getter
    private volatile int totalFoodCount = 0;

    @Getter
    private volatile boolean wearingDodgyNecklace = false;

    @Getter
    private volatile int dodgyInventorySlot = -1;

    @Getter
    private volatile int dodgyInventoryCount = 0;

    @Getter
    private volatile boolean shadowVeilActive = false;

    @Getter
    private volatile boolean shadowVeilOnCooldown = false;

    @Getter
    private volatile boolean onArceuusSpellbook = false;

    @Getter
    private volatile boolean hasShadowVeilRunes = false;

    @Getter
    private volatile int boostedMagicLevel = 0;

    @Getter
    private volatile boolean shadowVeilReadyToCast = false;

    @Getter
    private volatile Instant sessionStartTime = null;

    @Getter
    private volatile int pickpocketsCompleted = 0;

    @Getter
    private volatile int dodgyNecklacesBroken = 0;

    private int startThievingXp = -1;
    private int currentThievingXp = -1;

    @Provides
    ArdyKnightConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(ArdyKnightConfig.class);
    }

    ArdyKnightHumanizer getHumanizer()
    {
        return humanizer;
    }

    HelperHumanizedInput getHumanizedInput()
    {
        return humanizedInput;
    }

    HelperHumanizationProfile resolveProfile()
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
    }

    @Override
    protected void startUp()
    {
        resetState();
        startClickExecutor();
        overlayManager.add(hudOverlay);
        overlayManager.add(sceneOverlay);
        overlayManager.add(inventoryOverlay);
        overlayManager.add(flashOverlay);

        ensureMouseTrackerAttached();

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
            refreshAllState();
        });
    }

    @Override
    protected void shutDown()
    {
        stopClickLoop();
        humanizedInput.shutdown();
        humanizer.resetSession();
        maintenanceInFlight.set(false);
        maintenanceStartedAtMs = 0L;
        shutdownClickExecutor();
        detachMouseTracker();

        overlayManager.remove(hudOverlay);
        overlayManager.remove(sceneOverlay);
        overlayManager.remove(inventoryOverlay);
        overlayManager.remove(flashOverlay);

        clientThread.invokeLater(() ->
        {
            bankInterface.destroy();
            geInterface.destroy();
        });

        resetState();
    }

    private void resetState()
    {
        totalTicks = 0;
        lastEatTick = -100;
        lastDodgyEquipTick = -100;
        lastPouchOpenTick = -100;
        lastShadowVeilCastTick = -100;
        shadowVeilChatCooldownUntilTick = -1;
        eatNoticeReadyTick = -1;
        dodgyNoticeReadyTick = -1;
        pouchNoticeReadyTick = -1;
        shadowVeilDriftReadyTick = -1;
        nextTabGlanceTick = -1;
        maintenanceInFlight.set(false);
        maintenanceStartedAtMs = 0L;
        maintenancePauseUntilMs = 0L;
        activePickpocketSnapshot = null;
        virtualKnightClickPoint = null;
        lastSyncedRealMousePos = null;
        clicksUntilMicroDrift = 10;
        wasStunned = false;
        stunOvershootClicksRemaining.set(0);
        stunResumeNotBeforeMs = 0L;
        clickRhythmOffsetMs = 0.0;
        lastLowFoodSoundAlert = null;
        foodSlots.clear();
        foodSlotItemIds.clear();
        foodSlotActions.clear();
        dodgySlots.clear();
        activeEatHpPercent = config != null ? config.eatHpPercent() : 50;

        hoveredKnight = null;
        hoverActive = false;
        stunned = false;
        currentHp = 0;
        maxHp = 0;
        belowEatThreshold = false;
        outOfFoodStopActive = false;
        coinPouchSlot = -1;
        coinPouchCount = 0;
        maxCoinPouches = 28;
        nextPouchOpenThreshold = 0;
        previousCoinPouchCount = 0;
        previousOpenThreshold = 0;
        foodSlot = -1;
        foodItemId = -1;
        foodAction = "Eat";
        totalFoodCount = 0;
        wearingDodgyNecklace = false;
        dodgyInventorySlot = -1;
        dodgyInventoryCount = 0;
        shadowVeilActive = false;
        shadowVeilOnCooldown = false;
        onArceuusSpellbook = false;
        hasShadowVeilRunes = false;
        boostedMagicLevel = 0;
        shadowVeilReadyToCast = false;

        sessionStartTime = null;
        pickpocketsCompleted = 0;
        dodgyNecklacesBroken = 0;
        startThievingXp = -1;
        currentThievingXp = -1;
        cachedViewport = null;
        cachedInterfaceBounds = Collections.emptyList();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
        {
            clearHoverTarget();
            realMouseOnCanvas.set(false);
            realMouseCanvasPos.set(null);
        }
        else if (event.getGameState() == GameState.LOGGED_IN)
        {
            ensureMouseTrackerAttached();
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (event == null || !ArdyKnightConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        String key = event.getKey();
        if (ArdyKnightConfig.KEY_HUMANIZATION_PROFILE.equals(key)
                || "eatHpPercent".equals(key)
                || "humanizeMaintenanceActions".equals(key))
        {
            humanizedInput.cancelPending(false);
            maintenanceInFlight.set(false);
            maintenanceStartedAtMs = 0L;
            eatNoticeReadyTick = -1;
            dodgyNoticeReadyTick = -1;
            pouchNoticeReadyTick = -1;
            shadowVeilDriftReadyTick = -1;
            if (config != null)
            {
                HelperHumanizationProfile profile = resolveProfile();
                activeEatHpPercent = humanizer.rerollEatHpPercent(config.eatHpPercent(), profile);
                clicksUntilMicroDrift = humanizer.rollClicksUntilMicroDrift(profile);
            }
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        totalTicks++;
        ensureMouseTrackerAttached();

        if (client == null || client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
        {
            clearHoverTarget();
            return;
        }

        refreshAllState();
        updateHoverTarget();

        HelperHumanizationProfile profile = resolveProfile();
        humanizer.onGameTick(totalTicks, profile);

        boolean justStunned = !wasStunned && stunned;
        boolean justUnstunned = wasStunned && !stunned;
        wasStunned = stunned;
        if (justStunned && hoverActive)
        {
            stunOvershootClicksRemaining.set(humanizer.rollStunOvershootClicks(profile));
            stunResumeNotBeforeMs = 0L;
        }
        else if (justUnstunned && hoverActive)
        {
            stunOvershootClicksRemaining.set(0);
            int resumeDelay = humanizer.sampleStunResumeDelayMs(profile);
            stunResumeNotBeforeMs = resumeDelay > 0 ? System.currentTimeMillis() + resumeDelay : 0L;
        }

        if (!hoverActive || ScriptPauseController.isPaused())
        {
            return;
        }

        handleLowFoodAlerts();

        if (isMaintenanceInFlight())
        {
            return;
        }

        if (executePriorityMaintenanceAction(profile))
        {
            if (!profile.isEnabled() || !config.humanizeMaintenanceActions())
            {
                maintenancePauseUntilMs = System.currentTimeMillis() + humanizer.samplePostMaintenancePauseMs(profile);
            }
            return;
        }

        if (stunned
                && config.pauseWhileStunned()
                && profile.isEnabled()
                && config.enableHarmlessTabGlances()
                && !belowEatThreshold
                && totalTicks >= nextTabGlanceTick)
        {
            nextTabGlanceTick = totalTicks + humanizer.rollTabGlanceCooldownTicks(profile);
            if (humanizer.shouldGlanceHarmlessTabDuringStun(profile))
            {
                scheduleHarmlessStunTabGlance(profile);
            }
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
        {
            clearHoverTarget();
            return;
        }

        updateHoverTarget();

        if (!hoverActive || !config.enableAutoClick())
        {
            stopClickLoop();
            return;
        }

        ensureClickLoopScheduled();
    }

    @Subscribe(priority = -1)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (!config.leftClickPickpocket() || client == null || client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        swapPickpocketToTopIfKnight(client.getMenu());
    }

    boolean swapPickpocketToTopIfKnight(Menu root)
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

        MenuEntry top = entries[entries.length - 1];
        if (!isKnightMenuEntry(top))
        {
            return false;
        }
        if (isPickpocketOption(top))
        {
            return false;
        }

        int pickpocketIdx = -1;
        for (int i = entries.length - 2; i >= 0; i--)
        {
            MenuEntry candidate = entries[i];
            if (candidate != null && isPickpocketOption(candidate) && isKnightMenuEntry(candidate))
            {
                pickpocketIdx = i;
                break;
            }
        }
        if (pickpocketIdx == -1)
        {
            return false;
        }

        MenuEntry pickpocketEntry = entries[pickpocketIdx];
        for (int i = pickpocketIdx; i < entries.length - 1; i++)
        {
            entries[i] = entries[i + 1];
        }
        entries[entries.length - 1] = pickpocketEntry;
        root.setMenuEntries(entries);
        return true;
    }

    private static boolean isPickpocketOption(MenuEntry entry)
    {
        if (entry == null || entry.getOption() == null)
        {
            return false;
        }
        return Text.removeTags(entry.getOption()).trim().equalsIgnoreCase("Pickpocket");
    }

    private static boolean isKnightMenuEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }
        NPC npc = entry.getNpc();
        if (npc != null && ArdyKnightDecisionEngine.isKnightOfArdougne(npc.getId(), npc.getName()))
        {
            return true;
        }
        String target = entry.getTarget();
        return target != null && Text.removeTags(target).toLowerCase().contains("knight of ardougne");
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (event.getMessage() == null)
        {
            return;
        }
        if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
        {
            return;
        }

        String msg = Text.removeTags(event.getMessage()).toLowerCase();
        if (msg.contains("you can only cast shadow veil every 30 seconds"))
        {
            shadowVeilChatCooldownUntilTick = totalTicks + 10;
        }
        else if (msg.contains("your dodgy necklace protects you") && msg.contains("crumbles to dust"))
        {
            dodgyNecklacesBroken++;
        }
        else if (msg.contains("you pick the knight's pocket"))
        {
            pickpocketsCompleted++;
            if (sessionStartTime == null)
            {
                sessionStartTime = Instant.now();
            }
        }
    }

    @Subscribe
    public void onStatChanged(StatChanged event)
    {
        if (event.getSkill() != Skill.THIEVING)
        {
            return;
        }
        int xp = event.getXp();
        if (startThievingXp < 0)
        {
            startThievingXp = xp;
        }
        currentThievingXp = xp;
        if (sessionStartTime == null && xp > startThievingXp)
        {
            sessionStartTime = Instant.now();
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        bankInterface.onItemContainerChanged(event);
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN)
        {
            refreshInventoryAndEquipmentState();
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

    private void refreshAllState()
    {
        cachedViewport = Microbot.getClient() != null
                ? Rs2UiHelper.sceneViewportBounds()
                : HelperHumanizedInput.resolveViewportBounds(client);
        cachedInterfaceBounds = Microbot.getClient() != null
                ? Rs2UiHelper.visibleSceneOverlayBounds()
                : Collections.emptyList();

        Player localPlayer = client.getLocalPlayer();
        HelperHumanizationProfile profile = resolveProfile();
        if (localPlayer != null)
        {
            humanizer.ensurePersonalityForAccount(localPlayer.getName());
        }
        stunned = localPlayer != null && localPlayer.hasSpotAnim(ArdyKnightDecisionEngine.STUNNED_SPOTANIM_ID);

        currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        maxHp = client.getRealSkillLevel(Skill.HITPOINTS);

        boolean mediumDone = client.getVarbitValue(VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE) == 1;
        boolean hardDone = client.getVarbitValue(VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE) == 1;
        boolean eliteDone = client.getVarbitValue(VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE) == 1;
        int newCap = ArdyKnightDecisionEngine.resolveMaxCoinPouches(mediumDone, hardDone, eliteDone);
        boolean capChanged = newCap != maxCoinPouches;
        maxCoinPouches = newCap;

        refreshInventoryAndEquipmentState();

        boolean pouchCycleCompleted = previousCoinPouchCount > 0 && coinPouchCount == 0;
        if (pouchCycleCompleted)
        {
            humanizer.onPouchCycleCompleted(profile);
        }
        if (nextPouchOpenThreshold <= 0 || capChanged || pouchCycleCompleted)
        {
            rollNewPouchThreshold();
        }
        previousCoinPouchCount = coinPouchCount;

        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);
        onArceuusSpellbook = spellbookVarbit == net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook.ARCEUUS.getValue();
        boostedMagicLevel = client.getBoostedSkillLevel(Skill.MAGIC);
        shadowVeilActive = client.getVarbitValue(VarbitID.ARCEUUS_SHADOW_VEIL_ACTIVE) == 1;
        shadowVeilOnCooldown = client.getVarbitValue(VarbitID.ARCEUUS_SHADOW_VEIL_COOLDOWN) == 1;
        hasShadowVeilRunes = onArceuusSpellbook && Rs2Magic.hasRequiredRunes(Rs2Spells.SHADOW_VEIL);

        shadowVeilReadyToCast = ArdyKnightDecisionEngine.shouldCastShadowVeil(
                config.autoShadowVeil(),
                spellbookVarbit,
                boostedMagicLevel,
                shadowVeilActive,
                shadowVeilOnCooldown,
                config.recastShadowVeilOnCooldown(),
                hasShadowVeilRunes,
                totalTicks,
                lastShadowVeilCastTick,
                shadowVeilChatCooldownUntilTick
        );

        activeEatHpPercent = humanizer.getOrRollEatHpPercent(config.eatHpPercent(), profile);
        belowEatThreshold = ArdyKnightDecisionEngine.isBelowHpThreshold(currentHp, maxHp, activeEatHpPercent);
        outOfFoodStopActive = config.stopClickingWhenOutOfFood() && belowEatThreshold && totalFoodCount == 0;

        if (startThievingXp < 0)
        {
            startThievingXp = client.getSkillExperience(Skill.THIEVING);
            currentThievingXp = startThievingXp;
        }
    }

    private void refreshInventoryAndEquipmentState()
    {
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        boolean wearingDodgy = false;
        if (equip != null)
        {
            Item amulet = equip.getItem(EquipmentInventorySlot.AMULET.getSlotIdx());
            wearingDodgy = amulet != null && amulet.getId() == ArdyKnightDecisionEngine.DODGY_NECKLACE_ITEM_ID;
        }
        wearingDodgyNecklace = wearingDodgy;

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        int foundPouchSlot = -1;
        int foundPouchCount = 0;
        int foundFoodSlot = -1;
        int foundFoodId = -1;
        String foundFoodAction = "Eat";
        int foundTotalFood = 0;
        int foundDodgySlot = -1;
        int foundDodgyCount = 0;

        foodSlots.clear();
        foodSlotItemIds.clear();
        foodSlotActions.clear();
        dodgySlots.clear();

        if (inv != null && inv.getItems() != null)
        {
            Widget[] invChildren = getInventoryChildren();
            Item[] items = inv.getItems();
            for (int i = 0; i < items.length; i++)
            {
                Item item = items[i];
                if (item == null || item.getId() <= 0)
                {
                    continue;
                }
                int id = item.getId();
                if (id == ArdyKnightDecisionEngine.COIN_POUCH_ITEM_ID)
                {
                    if (foundPouchSlot == -1)
                    {
                        foundPouchSlot = i;
                    }
                    foundPouchCount += Math.max(1, item.getQuantity());
                    continue;
                }
                if (id == ArdyKnightDecisionEngine.DODGY_NECKLACE_ITEM_ID)
                {
                    if (foundDodgySlot == -1)
                    {
                        foundDodgySlot = i;
                    }
                    dodgySlots.add(i);
                    foundDodgyCount += Math.max(1, item.getQuantity());
                    continue;
                }

                String[] widgetActions = getWidgetActions(invChildren, i);
                String[] compActions = getCompositionActions(id);
                if (ArdyKnightDecisionEngine.isEdibleFoodItem(id, widgetActions, compActions))
                {
                    foundTotalFood += Math.max(1, item.getQuantity());
                    String action = ArdyKnightDecisionEngine.resolveFoodAction(id, widgetActions, compActions);
                    foodSlots.add(i);
                    foodSlotItemIds.put(i, id);
                    foodSlotActions.put(i, action);
                    if (foundFoodSlot == -1)
                    {
                        foundFoodSlot = i;
                        foundFoodId = id;
                        foundFoodAction = action;
                    }
                }
            }
        }

        coinPouchSlot = foundPouchSlot;
        coinPouchCount = foundPouchCount;
        foodSlot = foundFoodSlot;
        foodItemId = foundFoodId;
        foodAction = foundFoodAction;
        totalFoodCount = foundTotalFood;
        dodgyInventorySlot = foundDodgySlot;
        dodgyInventoryCount = foundDodgyCount;
    }

    private void rollNewPouchThreshold()
    {
        int rolled = ArdyKnightDecisionEngine.rollNextPouchThreshold(
                maxCoinPouches,
                config.minCoinPouchPercent(),
                config.maxCoinPouchPercent(),
                previousOpenThreshold,
                random
        );
        nextPouchOpenThreshold = rolled;
        previousOpenThreshold = rolled;
    }

    void clearHoverTarget()
    {
        if (hoverActive)
        {
            humanizer.onHoverStopped(System.currentTimeMillis());
        }
        hoveredKnight = null;
        hoverActive = false;
        activePickpocketSnapshot = null;
        virtualKnightClickPoint = null;
        lastSyncedRealMousePos = null;
        stunOvershootClicksRemaining.set(0);
        stunResumeNotBeforeMs = 0L;
        maintenanceInFlight.set(false);
        maintenanceStartedAtMs = 0L;
        humanizedInput.cancelPending(false);
        stopClickLoop();
    }

    private void updateHoverTarget()
    {
        if (!realMouseOnCanvas.get())
        {
            clearHoverTarget();
            return;
        }
        Point mousePos = realMouseCanvasPos.get();
        if (mousePos == null || client.isMenuOpen() || client.isWidgetSelected() || isBlockingInterfaceOpen())
        {
            clearHoverTarget();
            return;
        }
        if (isPointBlockedByViewportOrPanels(mousePos))
        {
            clearHoverTarget();
            return;
        }

        Player localPlayer = client.getLocalPlayer();
        if (localPlayer == null)
        {
            clearHoverTarget();
            return;
        }
        WorldPoint playerWp = localPlayer.getWorldLocation();
        int maxDistance = Math.max(1, config.maxHoverDistance());

        NPC bestMatch = null;
        int bestDistance = Integer.MAX_VALUE;
        Shape bestHull = null;
        Polygon bestTilePoly = null;

        for (Rs2NpcModel model : Microbot.getRs2NpcCache().query().toList())
        {
            NPC npc = model != null ? model.getNpc() : null;
            if (npc == null || npc.isDead())
            {
                continue;
            }
            if (!ArdyKnightDecisionEngine.isKnightOfArdougne(npc.getId(), npc.getName()))
            {
                continue;
            }
            WorldPoint npcWp = npc.getWorldLocation();
            if (npcWp == null || playerWp == null)
            {
                continue;
            }
            int dist = npcWp.distanceTo(playerWp);
            if (dist > maxDistance)
            {
                continue;
            }

            Shape hull = npc.getConvexHull();
            Polygon tilePoly = null;
            if (config.includeKnightTileArea())
            {
                LocalPoint lp = npc.getLocalLocation();
                if (lp != null)
                {
                    tilePoly = Perspective.getCanvasTilePoly(client, lp);
                }
            }

            int padding = config.includeKnightTileArea() ? HOVER_PADDING_PX : 0;
            if (ArdyKnightDecisionEngine.isPointOverKnight(mousePos, hull, tilePoly, config.includeKnightTileArea(), padding))
            {
                if (dist < bestDistance)
                {
                    bestDistance = dist;
                    bestMatch = npc;
                    bestHull = hull;
                    bestTilePoly = tilePoly;
                }
            }
        }

        if (bestMatch == null)
        {
            clearHoverTarget();
            return;
        }

        boolean transitioningToHover = !hoverActive;
        Point clampedMouse = clampPointToViewport(mousePos);
        if (transitioningToHover)
        {
            humanizer.onHoverStarted(System.currentTimeMillis());
            humanizer.ensurePersonalityForAccount(localPlayer.getName());
            virtualKnightClickPoint = clampedMouse;
            lastSyncedRealMousePos = mousePos;
            clicksUntilMicroDrift = humanizer.rollClicksUntilMicroDrift(resolveProfile());
        }
        else if (lastSyncedRealMousePos == null
                || Math.abs(mousePos.getX() - lastSyncedRealMousePos.getX()) > 4
                || Math.abs(mousePos.getY() - lastSyncedRealMousePos.getY()) > 4)
        {
            virtualKnightClickPoint = clampedMouse;
            lastSyncedRealMousePos = mousePos;
        }

        hoveredKnight = bestMatch;
        activePickpocketSnapshot = buildPickpocketSnapshot(bestMatch, mousePos, bestHull, bestTilePoly);
        hoverActive = true;
    }

    private boolean isBlockingInterfaceOpen()
    {
        if (bankInterface.isBankOpen())
        {
            return true;
        }
        Widget geWidget = client.getWidget(InterfaceID.GeOffers.UNIVERSE);
        if (geWidget != null && !geWidget.isHidden())
        {
            return true;
        }
        Widget depositBox = client.getWidget(InterfaceID.BankDepositbox.UNIVERSE);
        return depositBox != null && !depositBox.isHidden();
    }

    private boolean isPointBlockedByViewportOrPanels(Point mousePos)
    {
        Rectangle viewport = cachedViewport;
        if (viewport != null && !viewport.isEmpty() && !viewport.contains(mousePos.getX(), mousePos.getY()))
        {
            return true;
        }
        if (cachedInterfaceBounds != null)
        {
            for (Rectangle panelBounds : cachedInterfaceBounds)
            {
                if (panelBounds != null && panelBounds.contains(mousePos.getX(), mousePos.getY()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    boolean isMaintenanceInFlight()
    {
        if (!maintenanceInFlight.get())
        {
            return false;
        }
        long started = maintenanceStartedAtMs;
        if (started > 0L && System.currentTimeMillis() - started > MAINTENANCE_IN_FLIGHT_WATCHDOG_MS)
        {
            maintenanceInFlight.set(false);
            maintenanceStartedAtMs = 0L;
            return false;
        }
        return true;
    }

    Point getVirtualKnightClickPoint()
    {
        return virtualKnightClickPoint;
    }

    boolean executePriorityMaintenanceAction(HelperHumanizationProfile profile)
    {
        boolean humanizedMaint = profile != null && profile.isEnabled() && config.humanizeMaintenanceActions();

        boolean wantEat = ArdyKnightDecisionEngine.shouldEatFood(
                config.autoEatFood(),
                currentHp,
                maxHp,
                activeEatHpPercent,
                !foodSlots.isEmpty(),
                totalTicks,
                lastEatTick
        );
        if (!wantEat)
        {
            eatNoticeReadyTick = -1;
        }
        else if (humanizedMaint && eatNoticeReadyTick < 0)
        {
            boolean criticalHp = ArdyKnightDecisionEngine.isBelowHpThreshold(
                    currentHp, maxHp, Math.min(30, activeEatHpPercent));
            eatNoticeReadyTick = totalTicks + humanizer.sampleNoticeTicks(profile, criticalHp);
        }
        boolean eatReady = wantEat && (!humanizedMaint || totalTicks >= eatNoticeReadyTick);

        boolean wantDodgy = ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(
                config.autoEquipDodgyNecklace(),
                wearingDodgyNecklace,
                !dodgySlots.isEmpty(),
                totalTicks,
                lastDodgyEquipTick
        );
        if (!wantDodgy)
        {
            dodgyNoticeReadyTick = -1;
        }
        else if (humanizedMaint && dodgyNoticeReadyTick < 0)
        {
            dodgyNoticeReadyTick = totalTicks + humanizer.sampleNoticeTicks(profile, false);
        }
        boolean dodgyReady = wantDodgy && (!humanizedMaint || totalTicks >= dodgyNoticeReadyTick);

        boolean wantPouches = ArdyKnightDecisionEngine.shouldOpenCoinPouches(
                config.autoOpenCoinPouches(),
                coinPouchCount,
                nextPouchOpenThreshold,
                maxCoinPouches,
                totalTicks,
                lastPouchOpenTick
        );
        if (!wantPouches)
        {
            pouchNoticeReadyTick = -1;
        }
        else if (humanizedMaint && pouchNoticeReadyTick < 0)
        {
            boolean atCap = coinPouchCount >= maxCoinPouches;
            pouchNoticeReadyTick = totalTicks + humanizer.sampleNoticeTicks(profile, atCap);
        }
        boolean pouchesReady = wantPouches && (!humanizedMaint || totalTicks >= pouchNoticeReadyTick);

        boolean wantVeil = shadowVeilReadyToCast;
        if (!wantVeil)
        {
            shadowVeilDriftReadyTick = -1;
        }
        else if (humanizedMaint && shadowVeilDriftReadyTick < 0)
        {
            shadowVeilDriftReadyTick = totalTicks + humanizer.rollShadowVeilRecastDriftTicks(profile);
        }
        boolean veilReady = wantVeil && (!humanizedMaint || totalTicks >= shadowVeilDriftReadyTick);

        if (!hoverActive)
        {
            return false;
        }

        ArdyKnightDecisionEngine.PlannedAction chosenAction = ArdyKnightDecisionEngine.PlannedAction.NONE;
        if (eatReady)
        {
            chosenAction = ArdyKnightDecisionEngine.PlannedAction.EAT_FOOD;
        }
        else
        {
            for (ArdyKnightHumanizer.MaintenanceActionType candidate : humanizer.rollMaintenanceActionOrder(profile))
            {
                if (candidate == ArdyKnightHumanizer.MaintenanceActionType.EQUIP_DODGY && dodgyReady)
                {
                    chosenAction = ArdyKnightDecisionEngine.PlannedAction.EQUIP_DODGY;
                    break;
                }
                if (candidate == ArdyKnightHumanizer.MaintenanceActionType.OPEN_COIN_POUCHES && pouchesReady)
                {
                    chosenAction = ArdyKnightDecisionEngine.PlannedAction.OPEN_COIN_POUCHES;
                    break;
                }
                if (candidate == ArdyKnightHumanizer.MaintenanceActionType.CAST_SHADOW_VEIL && veilReady)
                {
                    chosenAction = ArdyKnightDecisionEngine.PlannedAction.CAST_SHADOW_VEIL;
                    break;
                }
            }
        }

        switch (chosenAction)
        {
            case EAT_FOOD:
            {
                int slot = foodSlot;
                int itemId = foodItemId;
                String action = foodAction;
                if (humanizedMaint && !foodSlots.isEmpty())
                {
                    Map<Integer, Point> centers = HelperHumanizedInput.snapshotInventorySlotCenters(client);
                    int picked = humanizer.selectNaturalSlot(foodSlots, centers, humanizedInput.getCursorPosition(), profile);
                    if (picked >= 0)
                    {
                        slot = picked;
                        itemId = foodSlotItemIds.getOrDefault(picked, foodItemId);
                        action = foodSlotActions.getOrDefault(picked, foodAction);
                    }
                }
                boolean criticalHp = ArdyKnightDecisionEngine.isBelowHpThreshold(
                        currentHp, maxHp, Math.min(30, activeEatHpPercent));
                if (humanizedMaint)
                {
                    if (dispatchHumanizedInventoryAction(slot, itemId, action, 2, true, criticalHp, profile))
                    {
                        lastEatTick = totalTicks;
                        eatNoticeReadyTick = -1;
                        activeEatHpPercent = humanizer.rerollEatHpPercent(config.eatHpPercent(), profile);
                        return true;
                    }
                    return false;
                }
                if (invokeInventoryAction(slot, itemId, action, 2))
                {
                    lastEatTick = totalTicks;
                    eatNoticeReadyTick = -1;
                    return true;
                }
                return false;
            }
            case EQUIP_DODGY:
            {
                int slot = dodgyInventorySlot;
                if (humanizedMaint && !dodgySlots.isEmpty())
                {
                    Map<Integer, Point> centers = HelperHumanizedInput.snapshotInventorySlotCenters(client);
                    int picked = humanizer.selectNaturalSlot(dodgySlots, centers, humanizedInput.getCursorPosition(), profile);
                    if (picked >= 0)
                    {
                        slot = picked;
                    }
                }
                if (humanizedMaint)
                {
                    if (dispatchHumanizedInventoryAction(
                            slot, ArdyKnightDecisionEngine.DODGY_NECKLACE_ITEM_ID, "Wear", 2, false, false, profile))
                    {
                        lastDodgyEquipTick = totalTicks;
                        dodgyNoticeReadyTick = -1;
                        return true;
                    }
                    return false;
                }
                if (invokeInventoryAction(slot, ArdyKnightDecisionEngine.DODGY_NECKLACE_ITEM_ID, "Wear", 2))
                {
                    lastDodgyEquipTick = totalTicks;
                    dodgyNoticeReadyTick = -1;
                    return true;
                }
                return false;
            }
            case OPEN_COIN_POUCHES:
                if (humanizedMaint)
                {
                    if (dispatchHumanizedInventoryAction(
                            coinPouchSlot, ArdyKnightDecisionEngine.COIN_POUCH_ITEM_ID, "Open-all", 2, false, false, profile))
                    {
                        lastPouchOpenTick = totalTicks;
                        pouchNoticeReadyTick = -1;
                        rollNewPouchThreshold();
                        return true;
                    }
                    return false;
                }
                if (invokeInventoryAction(coinPouchSlot, ArdyKnightDecisionEngine.COIN_POUCH_ITEM_ID, "Open-all", 2))
                {
                    lastPouchOpenTick = totalTicks;
                    pouchNoticeReadyTick = -1;
                    rollNewPouchThreshold();
                    return true;
                }
                return false;
            case CAST_SHADOW_VEIL:
                if (humanizedMaint)
                {
                    if (dispatchHumanizedShadowVeil(profile))
                    {
                        lastShadowVeilCastTick = totalTicks;
                        shadowVeilDriftReadyTick = -1;
                        return true;
                    }
                    return false;
                }
                if (invokeShadowVeil())
                {
                    lastShadowVeilCastTick = totalTicks;
                    shadowVeilDriftReadyTick = -1;
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    private BooleanSupplier createMaintenanceGuard()
    {
        return () -> hoverActive
                && client != null
                && client.getGameState() == GameState.LOGGED_IN
                && !ScriptPauseController.isPaused()
                && !isBlockingInterfaceOpen();
    }

    private Runnable buildHoverReturnHook(
            HelperHumanizationProfile profile,
            boolean returnToInventoryTab,
            BooleanSupplier activeGuard)
    {
        return () -> {
            if (returnToInventoryTab && humanizer.getCore().shouldReturnToHomeTab(profile))
            {
                if (!humanizedInput.isSynchronousTestMode())
                {
                    humanizedInput.sleepMs(humanizer.getCore().sampleLogNormalMs(90, 210, 1.0));
                }
                humanizedInput.ensureTabOpen(
                        client,
                        clientThread,
                        profile,
                        -1,
                        humanizer.getCore(),
                        InterfaceTab.INVENTORY,
                        humanizedInput.getPrimaryGeneration(),
                        humanizedInput.getPrimaryGeneration().get(),
                        activeGuard);
            }

            Point returnPt = humanizedInput.runOnClientThread(client, clientThread, () -> {
                NPC knight = hoveredKnight;
                if (knight == null || knight.isDead())
                {
                    return null;
                }
                Shape hull = knight.getConvexHull();
                Polygon tilePoly = null;
                if (config != null && config.includeKnightTileArea())
                {
                    LocalPoint lp = knight.getLocalLocation();
                    if (lp != null)
                    {
                        tilePoly = Perspective.getCanvasTilePoly(client, lp);
                    }
                }
                PickpocketSnapshot snap = activePickpocketSnapshot;
                Point fallback = snap != null ? snap.clickPoint : virtualKnightClickPoint;
                return humanizer.sampleKnightReturnPoint(
                        hull, tilePoly, fallback, cachedViewport, humanizedInput.getCursorPosition(), profile);
            });
            if (returnPt != null)
            {
                humanizedInput.moveHover(returnPt);
                virtualKnightClickPoint = returnPt;
            }
            maintenancePauseUntilMs = System.currentTimeMillis() + humanizer.samplePostMaintenancePauseMs(profile);
        };
    }

    private boolean dispatchHumanizedInventoryAction(
            int slot,
            int itemId,
            String action,
            int defaultIdentifier,
            boolean isEat,
            boolean criticalHp,
            HelperHumanizationProfile profile)
    {
        if (slot < 0 || itemId <= 0 || action == null || !maintenanceInFlight.compareAndSet(false, true))
        {
            return false;
        }
        maintenanceStartedAtMs = System.currentTimeMillis();
        int delayMs = humanizer.sampleMaintenanceDelayMs(profile, isEat, criticalHp);
        boolean allowMistakes = config.allowSafeMinorMistakes() && !criticalHp;
        BooleanSupplier guard = createMaintenanceGuard();
        Runnable afterHook = buildHoverReturnHook(profile, false, guard);
        Runnable onFinally = () -> {
            maintenanceInFlight.set(false);
            maintenanceStartedAtMs = 0L;
        };

        humanizedInput.scheduleInventoryAction(
                client,
                clientThread,
                profile,
                -1,
                humanizer.getCore(),
                allowMistakes,
                slot,
                itemId,
                action,
                defaultIdentifier,
                delayMs,
                criticalHp,
                false,
                guard,
                afterHook,
                onFinally);
        return true;
    }

    private boolean dispatchHumanizedShadowVeil(HelperHumanizationProfile profile)
    {
        if (!maintenanceInFlight.compareAndSet(false, true))
        {
            return false;
        }
        maintenanceStartedAtMs = System.currentTimeMillis();
        int delayMs = humanizer.sampleMaintenanceDelayMs(profile, false, false);
        BooleanSupplier guard = createMaintenanceGuard();
        Runnable afterHook = buildHoverReturnHook(profile, true, guard);
        Runnable onFinally = () -> {
            maintenanceInFlight.set(false);
            maintenanceStartedAtMs = 0L;
        };

        humanizedInput.scheduleSpellCast(
                client,
                clientThread,
                profile,
                -1,
                humanizer.getCore(),
                ArdyKnightDecisionEngine.SHADOW_VEIL_WIDGET_ID,
                "Shadow Veil",
                delayMs,
                false,
                guard,
                afterHook,
                onFinally);
        return true;
    }

    private void scheduleHarmlessStunTabGlance(HelperHumanizationProfile profile)
    {
        if (!maintenanceInFlight.compareAndSet(false, true))
        {
            return;
        }
        maintenanceStartedAtMs = System.currentTimeMillis();
        InterfaceTab glanceTab = humanizer.pickHarmlessGlanceTab();
        int delayMs = humanizer.sampleMaintenanceDelayMs(profile, false, false);
        BooleanSupplier guard = () -> hoverActive
                && stunned
                && client != null
                && client.getGameState() == GameState.LOGGED_IN
                && !ScriptPauseController.isPaused()
                && !isBlockingInterfaceOpen();
        Runnable afterHook = buildHoverReturnHook(profile, false, guard);
        Runnable onFinally = () -> {
            maintenanceInFlight.set(false);
            maintenanceStartedAtMs = 0L;
        };

        humanizedInput.scheduleHarmlessTabGlance(
                client,
                clientThread,
                profile,
                -1,
                humanizer.getCore(),
                glanceTab,
                InterfaceTab.INVENTORY,
                delayMs,
                guard,
                afterHook,
                onFinally);
    }

    private boolean invokeInventoryAction(int slot, int itemId, String action, int defaultIdentifier)
    {
        if (slot < 0 || itemId <= 0 || action == null)
        {
            return false;
        }

        Widget[] children = getInventoryChildren();
        String[] widgetActions = getWidgetActions(children, slot);
        String[] compActions = getCompositionActions(itemId);
        int identifier = ArdyKnightDecisionEngine.resolveInventoryCcOpIdentifier(
                widgetActions,
                compActions,
                action,
                defaultIdentifier
        );

        Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invContainer != null && !invContainer.isHidden() && children != null && slot < children.length && children[slot] != null)
        {
            Widget itemWidget = children[slot];
            Rectangle widgetBounds = itemWidget.getBounds();
            if (!itemWidget.isHidden() && widgetBounds != null && widgetBounds.width > 0 && widgetBounds.height > 0)
            {
                bounds = widgetBounds;
            }
        }

        Microbot.doInvokeQuick(
                new NewMenuEntry()
                        .option(action)
                        .target("")
                        .identifier(identifier)
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(slot)
                        .param1(InterfaceID.Inventory.ITEMS)
                        .itemId(itemId),
                bounds
        );
        return true;
    }

    private boolean invokeShadowVeil()
    {
        Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
        Widget spellWidget = client.getWidget(ArdyKnightDecisionEngine.SHADOW_VEIL_WIDGET_ID);
        if (spellWidget != null && !spellWidget.isHidden())
        {
            Rectangle widgetBounds = spellWidget.getBounds();
            if (widgetBounds != null && widgetBounds.width > 0 && widgetBounds.height > 0)
            {
                bounds = widgetBounds;
            }
        }

        Microbot.doInvokeQuick(
                new NewMenuEntry()
                        .option("Cast")
                        .target("<col=00ff00>Shadow Veil</col>")
                        .identifier(1)
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(-1)
                        .param1(ArdyKnightDecisionEngine.SHADOW_VEIL_WIDGET_ID)
                        .itemId(-1),
                bounds
        );
        return true;
    }

    private PickpocketSnapshot buildPickpocketSnapshot(NPC target, Point mousePos, Shape hull, Polygon tilePoly)
    {
        NPCComposition comp = target.getTransformedComposition();
        String[] actions = comp != null ? comp.getActions() : null;
        MenuAction menuAction = ArdyKnightDecisionEngine.resolveNpcMenuAction(actions, "Pickpocket");
        String targetName = target.getName() != null ? target.getName() : "Knight of Ardougne";
        Point clickPoint = clampPointToViewport(mousePos);
        return new PickpocketSnapshot(clickPoint, target.getIndex(), targetName, menuAction, target, hull, tilePoly);
    }

    private Point clampPointToViewport(Point point)
    {
        Rectangle viewport = cachedViewport;
        if (viewport == null || viewport.isEmpty())
        {
            return point;
        }
        int x = Math.max(viewport.x, Math.min(viewport.x + viewport.width - 1, point.getX()));
        int y = Math.max(viewport.y, Math.min(viewport.y + viewport.height - 1, point.getY()));
        return new Point(x, y);
    }

    private synchronized void startClickExecutor()
    {
        if (clickExecutor != null && !clickExecutor.isShutdown())
        {
            return;
        }
        clickExecutor = Executors.newSingleThreadScheduledExecutor(r ->
        {
            Thread t = new Thread(r, "ArdyKnight-ClickLoop");
            t.setDaemon(true);
            return t;
        });
    }

    private synchronized void shutdownClickExecutor()
    {
        stopClickLoop();
        if (clickExecutor != null)
        {
            clickExecutor.shutdownNow();
            clickExecutor = null;
        }
    }

    private void ensureClickLoopScheduled()
    {
        ScheduledExecutorService executor = clickExecutor;
        if (executor == null || executor.isShutdown())
        {
            return;
        }
        if (clickLoopActive.compareAndSet(false, true))
        {
            long initialDelayMs = 25L + random.nextInt(51);
            scheduleNextClickStep(initialDelayMs);
        }
    }

    private void stopClickLoop()
    {
        clickLoopActive.set(false);
        clickRhythmOffsetMs = 0.0;
        ScheduledFuture<?> future = pendingClickFuture.getAndSet(null);
        if (future != null)
        {
            future.cancel(false);
        }
    }

    private void scheduleNextClickStep(long delayMs)
    {
        ScheduledExecutorService executor = clickExecutor;
        if (!clickLoopActive.get() || executor == null || executor.isShutdown())
        {
            return;
        }
        ScheduledFuture<?> next = executor.schedule(this::runClickStep, Math.max(1L, delayMs), TimeUnit.MILLISECONDS);
        ScheduledFuture<?> prev = pendingClickFuture.getAndSet(next);
        if (prev != null && prev != next && !prev.isDone())
        {
            prev.cancel(false);
        }
    }

    private void runClickStep()
    {
        try
        {
            if (!clickLoopActive.get() || !hoverActive || !config.enableAutoClick())
            {
                clickLoopActive.set(false);
                return;
            }

            PickpocketSnapshot snapshot = activePickpocketSnapshot;
            if (snapshot == null || ScriptPauseController.isPaused())
            {
                scheduleNextClickStep(TEMP_PAUSE_POLL_MS);
                return;
            }
            if (InputArbiter.isHuman() || InputLoop.isInGesture())
            {
                scheduleNextClickStep(TEMP_PAUSE_POLL_MS);
                return;
            }
            if (isMaintenanceInFlight()
                    || outOfFoodStopActive
                    || coinPouchCount >= maxCoinPouches
                    || System.currentTimeMillis() < maintenancePauseUntilMs
                    || System.currentTimeMillis() < stunResumeNotBeforeMs)
            {
                scheduleNextClickStep(TEMP_PAUSE_POLL_MS);
                return;
            }
            if (config.pauseWhileStunned() && stunned)
            {
                if (stunOvershootClicksRemaining.getAndUpdate(v -> v > 0 ? v - 1 : 0) <= 0)
                {
                    scheduleNextClickStep(TEMP_PAUSE_POLL_MS);
                    return;
                }
            }

            HelperHumanizationProfile profile = resolveProfile();
            Point clickPt = virtualKnightClickPoint != null ? virtualKnightClickPoint : snapshot.clickPoint;
            if (profile.isEnabled() && --clicksUntilMicroDrift <= 0)
            {
                clickPt = humanizer.sampleKnightMicroDriftPoint(
                        clickPt, snapshot.hull, snapshot.tilePoly, cachedViewport, profile);
                virtualKnightClickPoint = clickPt;
                clicksUntilMicroDrift = humanizer.rollClicksUntilMicroDrift(profile);
            }

            long pressStartNanos = System.nanoTime();
            NewMenuEntry entry = new NewMenuEntry()
                    .param0(0)
                    .param1(0)
                    .opcode(snapshot.menuAction.getId())
                    .identifier(snapshot.npcIndex)
                    .itemId(-1)
                    .target(snapshot.targetName)
                    .actor(snapshot.actor)
                    .option("Pickpocket");
            Microbot.getMouse().quickClick(clickPt, entry);

            if (!clickLoopActive.get() || !hoverActive || !config.enableAutoClick())
            {
                clickLoopActive.set(false);
                return;
            }

            long elapsedMs = (System.nanoTime() - pressStartNanos) / 1_000_000L;
            if (config.enableClickHesitations() || profile.isEnabled())
            {
                clickRhythmOffsetMs = humanizer.stepRhythmDriftMs(clickRhythmOffsetMs, profile);
            }
            else
            {
                clickRhythmOffsetMs = 0.0;
            }

            int targetIntervalMs = humanizer.samplePickpocketIntervalMs(
                    config.minClickDelayMs(),
                    config.maxClickDelayMs(),
                    config.clickMeanDelayMs(),
                    config.clickStdDevMs(),
                    config.enableClickHesitations(),
                    config.enableLongerMicroPauses(),
                    clickRhythmOffsetMs,
                    profile
            );
            long waitMs = ArdyKnightDecisionEngine.computeNextPressWaitMs(targetIntervalMs, elapsedMs);
            scheduleNextClickStep(waitMs);
        }
        catch (Exception ex)
        {
            log.debug("Click step interrupted or failed", ex);
            clickLoopActive.set(false);
        }
    }

    private void handleLowFoodAlerts()
    {
        if (!belowEatThreshold || totalFoodCount > 0 || !config.enableSoundAlert())
        {
            return;
        }
        Instant now = Instant.now();
        if (lastLowFoodSoundAlert == null
                || Duration.between(lastLowFoodSoundAlert, now).toMillis() >= LOW_FOOD_SOUND_COOLDOWN_MS)
        {
            Rs2SoundAlert.triggerAlert(null, config.soundVolume());
            lastLowFoodSoundAlert = now;
        }
    }

    private Widget[] getInventoryChildren()
    {
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        return invWidget != null ? invWidget.getDynamicChildren() : null;
    }

    private static String[] getWidgetActions(Widget[] children, int slot)
    {
        if (children == null || slot < 0 || slot >= children.length || children[slot] == null)
        {
            return null;
        }
        return children[slot].getActions();
    }

    private String[] getCompositionActions(int itemId)
    {
        if (client == null || itemId <= 0)
        {
            return null;
        }
        ItemComposition comp = client.getItemDefinition(itemId);
        return comp != null ? comp.getInventoryActions() : null;
    }

    public int getThievingXpGained()
    {
        if (startThievingXp < 0 || currentThievingXp < startThievingXp)
        {
            return 0;
        }
        return currentThievingXp - startThievingXp;
    }

    public long getXpPerHour()
    {
        if (sessionStartTime == null)
        {
            return 0L;
        }
        long elapsedMs = Duration.between(sessionStartTime, Instant.now()).toMillis();
        if (elapsedMs < 1000L)
        {
            return 0L;
        }
        return Math.round((getThievingXpGained() * 3_600_000.0) / elapsedMs);
    }

    private synchronized void ensureMouseTrackerAttached()
    {
        Canvas canvas = client != null ? client.getCanvas() : null;
        if (canvas == null || canvas == attachedCanvas)
        {
            return;
        }
        detachMouseTracker();
        canvas.addMouseListener(mouseTracker);
        canvas.addMouseMotionListener(mouseTracker);
        canvas.addFocusListener(mouseTracker);
        attachedCanvas = canvas;

        try
        {
            java.awt.Point awtPos = canvas.getMousePosition();
            if (awtPos != null)
            {
                realMouseCanvasPos.set(StretchMapper.toCanvas(awtPos.x, awtPos.y));
                realMouseOnCanvas.set(true);
            }
        }
        catch (Exception ignored)
        {
            // Headless or off-screen canvas may throw; real mouse events will populate position.
        }
    }

    private synchronized void detachMouseTracker()
    {
        Canvas previous = attachedCanvas;
        if (previous != null)
        {
            previous.removeMouseListener(mouseTracker);
            previous.removeMouseMotionListener(mouseTracker);
            previous.removeFocusListener(mouseTracker);
            attachedCanvas = null;
        }
        realMouseOnCanvas.set(false);
        realMouseCanvasPos.set(null);
    }

    private final class RealMouseTracker implements MouseListener, MouseMotionListener, FocusListener
    {
        private void updatePosition(MouseEvent event)
        {
            if (BotEventGuard.isSynthetic())
            {
                return;
            }
            Point canvasPoint = StretchMapper.toCanvas(event.getX(), event.getY());
            realMouseCanvasPos.set(canvasPoint);
            realMouseOnCanvas.set(true);
        }

        @Override
        public void mouseMoved(MouseEvent event)
        {
            updatePosition(event);
        }

        @Override
        public void mouseDragged(MouseEvent event)
        {
            updatePosition(event);
        }

        @Override
        public void mousePressed(MouseEvent event)
        {
            updatePosition(event);
        }

        @Override
        public void mouseReleased(MouseEvent event)
        {
            updatePosition(event);
        }

        @Override
        public void mouseEntered(MouseEvent event)
        {
            updatePosition(event);
        }

        @Override
        public void mouseExited(MouseEvent event)
        {
            if (BotEventGuard.isSynthetic())
            {
                return;
            }
            realMouseOnCanvas.set(false);
            realMouseCanvasPos.set(null);
            clearHoverTarget();
        }

        @Override
        public void mouseClicked(MouseEvent event)
        {
            // Handled via mousePressed / mouseReleased.
        }

        @Override
        public void focusGained(FocusEvent event)
        {
        }

        @Override
        public void focusLost(FocusEvent event)
        {
            if (BotEventGuard.isSynthetic())
            {
                return;
            }
            // Re-sync on focus loss: if cursor left the window without firing mouseExited, pause safely.
            Canvas canvas = attachedCanvas;
            if (canvas == null)
            {
                realMouseOnCanvas.set(false);
                realMouseCanvasPos.set(null);
                return;
            }
            try
            {
                java.awt.Point awtPos = canvas.getMousePosition();
                if (awtPos == null)
                {
                    realMouseOnCanvas.set(false);
                    realMouseCanvasPos.set(null);
                }
            }
            catch (Exception ignored)
            {
                realMouseOnCanvas.set(false);
                realMouseCanvasPos.set(null);
            }
        }
    }
}
