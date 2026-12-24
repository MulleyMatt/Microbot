package net.runelite.client.plugins.microbot.bossrecorder;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.ScriptID;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.bossrecorder.BossEncounterRegistry.EncounterInfo;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Action;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.ConfigSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.State;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.TickSignals;
import net.runelite.client.plugins.microbot.bossrecorder.BossRecorderSessionManager.NotificationCallback;
import net.runelite.client.plugins.microbot.bossrecorder.BossRecorderSessionManager.SessionConfig;
import net.runelite.client.plugins.microbot.bossrecorder.FfmpegVideoEncoder.FinishResult;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.MouseCursorSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.PrivacyMaskSnapshot;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Automatically detects OSRS boss fights, raids, and wave encounters and saves them as
 * H.264 MP4 recordings on the user's Desktop with optional pre-roll buffering, mouse cursor
 * indicators, and non-destructive frame-level RSN/private-chat redaction.
 */
@Slf4j
@PluginDescriptor(
    name = "Boss Fight Recorder",
    description = "Automatically records boss fights and raids as MP4 videos to your Desktop for review",
    tags = {"user", "boss", "recorder", "video", "mp4", "microbot"},
    enabledByDefault = false
)
public class BossRecorderPlugin extends Plugin
{
    private static final Pattern BOSSKILL_MESSAGE_PATTERN =
        Pattern.compile("Your (.+) (?:kill|success) count is: ?([0-9,]+)", Pattern.CASE_INSENSITIVE);
    private static final long COMBAT_HINT_TTL_MS = 2500L;
    private static final long STALE_FRAME_IN_FLIGHT_NANOS = 2_000_000_000L;

    @Value
    public static class StatusSnapshot
    {
        State state;
        String encounterName;
        long recordingStartMs;
    }

    @Value
    private static class MouseState
    {
        int x;
        int y;
        boolean inside;
        int lastClickX;
        int lastClickY;
        int lastClickButton;
        long lastClickTimeMs;
    }

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private DrawManager drawManager;

    @Inject
    private MouseManager mouseManager;

    @Inject
    private KeyManager keyManager;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ChatMessageManager chatMessageManager;

    @Inject
    private BossRecorderConfig config;

    @Inject
    private BossRecorderStatusOverlay statusOverlay;

    private final BossFightStateMachine stateMachine = new BossFightStateMachine();
    private final AtomicLong frameInFlightSinceNanos = new AtomicLong(0L);
    private final AtomicLong pluginGeneration = new AtomicLong(0L);
    private BossRecorderSessionManager sessionManager;

    @Getter
    private volatile boolean captureActive;
    @Getter
    private volatile StatusSnapshot statusSnapshot = new StatusSnapshot(State.IDLE, null, 0L);

    private volatile PrivacyMaskSnapshot latestPrivacyMask;
    private volatile int cachedCanvasWidth;
    private volatile int cachedCanvasHeight;
    private volatile MouseState mouseState = new MouseState(-1, -1, false, -1, -1, 0, 0L);
    private volatile long nextCaptureNanos;
    private volatile Set<String> includeNpcsCache = Collections.emptySet();
    private volatile Set<String> excludeNpcsCache = Collections.emptySet();

    // Client-thread-only caches
    private EncounterInfo recentCombatHint;
    private int recentCombatHintNpcIndex = -1;
    private long recentCombatHintTimeMs;
    private String lastRegionEncounterName;

    private final Runnable everyFrameListener = this::onFrameDrawn;

    private final MouseAdapter mouseListener = new MouseAdapter()
    {
        @Override
        public MouseEvent mouseMoved(MouseEvent e)
        {
            MouseState prev = mouseState;
            mouseState = new MouseState(
                e.getX(), e.getY(), true,
                prev.getLastClickX(), prev.getLastClickY(), prev.getLastClickButton(), prev.getLastClickTimeMs());
            return e;
        }

        @Override
        public MouseEvent mouseDragged(MouseEvent e)
        {
            MouseState prev = mouseState;
            mouseState = new MouseState(
                e.getX(), e.getY(), true,
                prev.getLastClickX(), prev.getLastClickY(), prev.getLastClickButton(), prev.getLastClickTimeMs());
            return e;
        }

        @Override
        public MouseEvent mouseEntered(MouseEvent e)
        {
            MouseState prev = mouseState;
            mouseState = new MouseState(
                e.getX(), e.getY(), true,
                prev.getLastClickX(), prev.getLastClickY(), prev.getLastClickButton(), prev.getLastClickTimeMs());
            return e;
        }

        @Override
        public MouseEvent mouseExited(MouseEvent e)
        {
            MouseState prev = mouseState;
            mouseState = new MouseState(
                prev.getX(), prev.getY(), false,
                prev.getLastClickX(), prev.getLastClickY(), prev.getLastClickButton(), prev.getLastClickTimeMs());
            return e;
        }

        @Override
        public MouseEvent mousePressed(MouseEvent e)
        {
            mouseState = new MouseState(
                e.getX(), e.getY(), true,
                e.getX(), e.getY(), e.getButton(), System.currentTimeMillis());
            return e;
        }
    };

    private final HotkeyListener hotkeyListener = new HotkeyListener(() -> config.manualToggleHotkey())
    {
        @Override
        public void hotkeyPressed()
        {
            clientThread.invokeLater(() ->
            {
                if (client != null && client.getGameState() == GameState.LOGGED_IN)
                {
                    cachedCanvasWidth = client.getCanvasWidth();
                    cachedCanvasHeight = client.getCanvasHeight();
                }
                List<Action> actions = stateMachine.toggleManualRecording(
                    System.currentTimeMillis(),
                    lastRegionEncounterName != null ? lastRegionEncounterName : "Manual",
                    buildMachineConfig());
                updateSnapshots();
                if (captureActive && config.hideRsnAndPrivateChat()
                    && client != null && client.getGameState() == GameState.LOGGED_IN
                    && client.getLocalPlayer() != null)
                {
                    latestPrivacyMask = buildPrivacyMaskSnapshot(client.getLocalPlayer());
                }
                else
                {
                    latestPrivacyMask = null;
                }
                dispatchActions(actions);
            });
        }
    };

    private final NotificationCallback sessionCallback = new NotificationCallback()
    {
        @Override
        public void onRecordingStarted(String encounterName)
        {
            postChatMessage("Recording started: " + encounterName);
        }

        @Override
        public void onRecordingFinished(String encounterName, Outcome outcome, FinishResult result)
        {
            if (result.isDiscarded())
            {
                return;
            }
            if (result.isSuccess() && result.getOutputFile() != null)
            {
                double mb = result.getSizeBytes() / (1024.0 * 1024.0);
                postChatMessage(String.format(Locale.ROOT,
                    "Saved %s (%s, %.1fs, %.1f MB)",
                    result.getOutputFile().getFileName().toString(),
                    outcome.getFileToken(),
                    result.getDurationSeconds(),
                    mb));
            }
            else if (result.getErrorMessage() != null)
            {
                postChatMessage("Recording failed for " + encounterName + ": " + result.getErrorMessage());
            }
        }

        @Override
        public void onFfmpegMissing()
        {
            postChatMessage("FFmpeg not found. Install FFmpeg or set FFmpeg path in Boss Fight Recorder config.");
            resetCaptureStateFromWorkerFailure();
        }

        @Override
        public void onEncoderError(String message)
        {
            postChatMessage("Boss Fight Recorder error: " + message);
            resetCaptureStateFromWorkerFailure();
        }
    };

    // Package-private seams for unit tests
    BossFightStateMachine getStateMachine()
    {
        return stateMachine;
    }

    @Provides
    BossRecorderConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(BossRecorderConfig.class);
    }

    @Override
    protected void startUp()
    {
        final long gen = pluginGeneration.incrementAndGet();
        refreshFilterCaches();
        captureActive = false;
        latestPrivacyMask = null;
        frameInFlightSinceNanos.set(0L);
        nextCaptureNanos = 0L;
        statusSnapshot = new StatusSnapshot(State.IDLE, null, 0L);

        sessionManager = new BossRecorderSessionManager(sessionCallback);
        sessionManager.start();
        sessionManager.warmFfmpegAsync(config.ffmpegPath());

        overlayManager.add(statusOverlay);
        mouseManager.registerMouseListener(mouseListener);
        keyManager.registerKeyListener(hotkeyListener);
        drawManager.registerEveryFrameListener(everyFrameListener);

        if (clientThread != null)
        {
            clientThread.invokeLater(() ->
            {
                if (pluginGeneration.get() != gen)
                {
                    return;
                }
                stateMachine.onLogoutOrShutdown(System.currentTimeMillis(), buildMachineConfig());
                clearCombatHint();
                refreshFilterCaches();
                if (client != null && client.getGameState() == GameState.LOGGED_IN)
                {
                    cachedCanvasWidth = client.getCanvasWidth();
                    cachedCanvasHeight = client.getCanvasHeight();
                }
            });
        }
    }

    @Override
    protected void shutDown()
    {
        final long gen = pluginGeneration.incrementAndGet();
        drawManager.unregisterEveryFrameListener(everyFrameListener);
        keyManager.unregisterKeyListener(hotkeyListener);
        mouseManager.unregisterMouseListener(mouseListener);
        overlayManager.remove(statusOverlay);

        captureActive = false;
        latestPrivacyMask = null;
        frameInFlightSinceNanos.set(0L);
        statusSnapshot = new StatusSnapshot(State.IDLE, null, 0L);

        BossRecorderSessionManager mgr = this.sessionManager;
        this.sessionManager = null;
        if (mgr != null)
        {
            // Non-blocking: flips running=false, enqueues SHUTDOWN, removes JVM shutdown hook immediately.
            mgr.shutdownAsync();
        }

        if (clientThread != null)
        {
            clientThread.invokeLater(() ->
            {
                if (pluginGeneration.get() != gen)
                {
                    return;
                }
                stateMachine.onLogoutOrShutdown(System.currentTimeMillis(), buildMachineConfig());
                clearCombatHint();
            });
        }
        else
        {
            clearCombatHint();
        }
    }

    private void resetCaptureStateFromWorkerFailure()
    {
        final long gen = pluginGeneration.get();
        captureActive = false;
        latestPrivacyMask = null;
        statusSnapshot = new StatusSnapshot(State.IDLE, null, 0L);
        if (clientThread != null)
        {
            clientThread.invokeLater(() ->
            {
                if (pluginGeneration.get() != gen)
                {
                    return;
                }
                stateMachine.onLogoutOrShutdown(System.currentTimeMillis(), buildMachineConfig());
                updateSnapshots();
            });
        }
    }

    private void onFrameDrawn()
    {
        if (!captureActive)
        {
            return;
        }
        long nowNanos = System.nanoTime();
        if (nowNanos < nextCaptureNanos)
        {
            return;
        }
        // Claim the in-flight slot; recover automatically if DrawManager dropped a prior screenshot request.
        long inFlightSince = frameInFlightSinceNanos.get();
        if (inFlightSince != 0L && (nowNanos - inFlightSince) < STALE_FRAME_IN_FLIGHT_NANOS)
        {
            return;
        }
        if (!frameInFlightSinceNanos.compareAndSet(inFlightSince, nowNanos))
        {
            return;
        }

        long intervalNanos = 1_000_000_000L / Math.max(1, config.targetFps());
        nextCaptureNanos = nowNanos + intervalNanos;

        final BossRecorderSessionManager mgr = this.sessionManager;
        final long reqGen = pluginGeneration.get();
        if (mgr == null)
        {
            frameInFlightSinceNanos.compareAndSet(nowNanos, 0L);
            return;
        }

        drawManager.requestNextFrameListener(img ->
        {
            try
            {
                if (img != null && captureActive && pluginGeneration.get() == reqGen)
                {
                    MouseState ms = mouseState;
                    MouseCursorSnapshot cursor = new MouseCursorSnapshot(
                        ms.getX(),
                        ms.getY(),
                        cachedCanvasWidth,
                        cachedCanvasHeight,
                        ms.isInside(),
                        ms.getLastClickX(),
                        ms.getLastClickY(),
                        ms.getLastClickButton(),
                        ms.getLastClickTimeMs());
                    mgr.submitFrame(
                        img,
                        System.nanoTime(),
                        System.currentTimeMillis(),
                        latestPrivacyMask,
                        cursor,
                        config.hideRsnAndPrivateChat(),
                        config.drawMouseCursor());
                }
            }
            finally
            {
                if (pluginGeneration.get() == reqGen)
                {
                    frameInFlightSinceNanos.compareAndSet(nowNanos, 0L);
                }
            }
        });
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (!BossRecorderConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        String key = event.getKey();
        if ("customIncludeNpcs".equals(key) || "customExcludeNpcs".equals(key))
        {
            refreshFilterCaches();
        }
        if ("ffmpegPath".equals(key) && sessionManager != null)
        {
            sessionManager.invalidateFfmpegCache();
            sessionManager.warmFfmpegAsync(config.ffmpegPath());
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState gs = event.getGameState();
        if (gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING)
        {
            clearCombatHint();
            List<Action> actions = stateMachine.onLogoutOrShutdown(System.currentTimeMillis(), buildMachineConfig());
            dispatchActions(actions);
            updateSnapshots();
        }
    }

    @Subscribe
    public void onInteractingChanged(InteractingChanged event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }
        Actor source = event.getSource();
        Actor target = event.getTarget();
        NPC candidate = null;
        if (source == local && target instanceof NPC)
        {
            candidate = (NPC) target;
        }
        else if (target == local && source instanceof NPC)
        {
            candidate = (NPC) source;
        }
        if (candidate != null)
        {
            recordCombatHintIfBoss(candidate);
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Player local = client.getLocalPlayer();
        Hitsplat splat = event.getHitsplat();
        if (local == null || splat == null)
        {
            return;
        }
        Actor actor = event.getActor();
        if (actor instanceof NPC && (splat.isMine() || splat.isOthers()))
        {
            recordCombatHintIfBoss((NPC) actor);
        }
        else if (actor == local && local.getInteracting() instanceof NPC)
        {
            recordCombatHintIfBoss((NPC) local.getInteracting());
        }
    }

    @Subscribe
    public void onActorDeath(ActorDeath event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        long nowMs = System.currentTimeMillis();
        Actor actor = event.getActor();
        if (actor == client.getLocalPlayer())
        {
            stateMachine.onPlayerDeath(nowMs, buildMachineConfig());
            updateSnapshots();
            return;
        }
        if (actor instanceof NPC)
        {
            NPC npc = (NPC) actor;
            String name = npc.getName();
            stateMachine.onTrackedBossDeath(nowMs, npc.getIndex(), name, buildMachineConfig());
            updateSnapshots();
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        ChatMessageType type = event.getType();
        if (type != ChatMessageType.GAMEMESSAGE && type != ChatMessageType.SPAM)
        {
            return;
        }
        String rawMessage = event.getMessage();
        if (rawMessage == null)
        {
            return;
        }
        String clean = Text.removeTags(rawMessage);
        if (clean == null || clean.isEmpty())
        {
            return;
        }
        long nowMs = System.currentTimeMillis();
        ConfigSnapshot cfg = buildMachineConfig();

        Matcher kcMatcher = BOSSKILL_MESSAGE_PATTERN.matcher(clean);
        if (kcMatcher.find())
        {
            stateMachine.onBossKillChatMessage(nowMs, kcMatcher.group(1), cfg);
            updateSnapshots();
            return;
        }

        if (clean.startsWith("Your completed Chambers of Xeric")
            || clean.startsWith("Your completed Theatre of Blood")
            || clean.startsWith("Your completed Tombs of Amascut")
            || clean.startsWith("Your completed Fractured Archive")
            || clean.contains("Search the chest nearby to retrieve your earned rewards!")
            || clean.contains("You have defeated TzTok-Jad!")
            || clean.contains("You have defeated TzKal-Zuk!"))
        {
            stateMachine.onRaidOrWaveClear(nowMs, cfg);
            updateSnapshots();
        }
    }

    @Subscribe
    public void onScriptPostFired(ScriptPostFired event)
    {
        if (event.getScriptId() == ScriptID.DOM_LOOT_CLAIM)
        {
            stateMachine.onRaidOrWaveClear(System.currentTimeMillis(), buildMachineConfig());
            updateSnapshots();
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }

        long nowMs = System.currentTimeMillis();
        cachedCanvasWidth = client.getCanvasWidth();
        cachedCanvasHeight = client.getCanvasHeight();

        int templateRegionId = resolveTemplateRegionId(local);
        boolean includeSkilling = config.includeSkillingBosses();
        EncounterInfo regionEncounter = BossEncounterRegistry.matchRegion(
            templateRegionId, includeSkilling, excludeNpcsCache);
        if (regionEncounter != null)
        {
            lastRegionEncounterName = regionEncounter.getCanonicalName();
        }

        boolean inCox = client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1;
        boolean coxStarted = client.getVarbitValue(VarbitID.RAIDS_CLIENT_PROGRESS) >= 1;
        boolean inTob = client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS) == 2;
        boolean inToaVault = BossEncounterRegistry.isToaVault(templateRegionId);
        int hudNpcId = client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC);

        EncounterInfo nearbyBoss = null;
        EncounterInfo combatBoss = null;
        int combatBossNpcIndex = -1;
        boolean trackedAlive = false;

        WorldView worldView = client.getTopLevelWorldView();
        Actor localTarget = local.getInteracting();
        if (worldView != null)
        {
            for (NPC npc : worldView.npcs())
            {
                if (npc == null || npc.isDead())
                {
                    continue;
                }
                EncounterInfo match = matchNpcOrHud(npc, hudNpcId, includeSkilling);
                if (match == null)
                {
                    continue;
                }
                if (nearbyBoss == null)
                {
                    nearbyBoss = match;
                }
                if (stateMachine.getActiveEncounterName() != null
                    && match.getCanonicalName().equals(stateMachine.getActiveEncounterName()))
                {
                    trackedAlive = true;
                }
                boolean interactingWithLocal = npc == localTarget || npc.getInteracting() == local;
                boolean isHudNpc = hudNpcId != -1 && npc.getComposition() != null
                    && npc.getComposition().getId() == hudNpcId;
                if (interactingWithLocal || (isHudNpc && local.getInteracting() != null))
                {
                    combatBoss = match;
                    combatBossNpcIndex = npc.getIndex();
                }
            }
        }

        if (combatBoss == null && recentCombatHint != null && (nowMs - recentCombatHintTimeMs) <= COMBAT_HINT_TTL_MS)
        {
            combatBoss = recentCombatHint;
            combatBossNpcIndex = recentCombatHintNpcIndex;
        }
        else if (recentCombatHint != null && (nowMs - recentCombatHintTimeMs) > COMBAT_HINT_TTL_MS)
        {
            clearCombatHint();
        }

        TickSignals signals = TickSignals.builder()
            .nowMs(nowMs)
            .templateRegionId(templateRegionId)
            .inCoxRaid(inCox)
            .coxStarted(coxStarted)
            .inTobRaid(inTob)
            .inToaVault(inToaVault)
            .regionEncounter(regionEncounter)
            .nearbyBossEncounter(nearbyBoss)
            .combatBossEncounter(combatBoss)
            .combatBossNpcIndex(combatBossNpcIndex)
            .playerInCombatWithTrackedBoss(combatBoss != null && trackedAlive)
            .trackedBossPresentAndAlive(trackedAlive)
            .playerAlive(local.getHealthRatio() != 0)
            .build();

        List<Action> actions = stateMachine.onTick(signals, buildMachineConfig());
        dispatchActions(actions);
        updateSnapshots();

        if (captureActive && config.hideRsnAndPrivateChat())
        {
            latestPrivacyMask = buildPrivacyMaskSnapshot(local);
        }
        else
        {
            latestPrivacyMask = null;
        }
    }

    private EncounterInfo matchNpcOrHud(NPC npc, int hudNpcId, boolean includeSkilling)
    {
        EncounterInfo match = BossEncounterRegistry.matchNpcName(
            npc.getName(), includeSkilling, includeNpcsCache, excludeNpcsCache);
        if (match != null)
        {
            return match;
        }
        if (hudNpcId != -1 && npc.getComposition() != null && npc.getComposition().getId() == hudNpcId)
        {
            return BossEncounterRegistry.matchBossHudNpc(
                npc.getName(), includeSkilling, includeNpcsCache, excludeNpcsCache);
        }
        return null;
    }

    private void recordCombatHintIfBoss(NPC npc)
    {
        int hudNpcId = client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC);
        EncounterInfo match = matchNpcOrHud(npc, hudNpcId, config.includeSkillingBosses());
        if (match != null)
        {
            recentCombatHint = match;
            recentCombatHintNpcIndex = npc.getIndex();
            recentCombatHintTimeMs = System.currentTimeMillis();
        }
    }

    private void clearCombatHint()
    {
        recentCombatHint = null;
        recentCombatHintNpcIndex = -1;
        recentCombatHintTimeMs = 0L;
    }

    private int resolveTemplateRegionId(Player local)
    {
        LocalPoint lp = local.getLocalLocation();
        if (lp != null)
        {
            WorldView wv = client.getWorldView(lp.getWorldView());
            if (wv != null)
            {
                WorldPoint template = WorldPoint.fromLocalInstance(client, lp, wv.getPlane());
                if (template != null)
                {
                    return template.getRegionID();
                }
            }
        }
        WorldPoint wp = local.getWorldLocation();
        return wp != null ? wp.getRegionID() : -1;
    }

    private PrivacyMaskSnapshot buildPrivacyMaskSnapshot(Player local)
    {
        int canvasW = client.getCanvasWidth();
        int canvasH = client.getCanvasHeight();
        if (canvasW <= 0 || canvasH <= 0)
        {
            return null;
        }

        List<Rectangle> rects = new ArrayList<>();
        String standardizedRsn = local.getName() != null ? Text.standardize(local.getName()) : "";

        // 1. Chatbox input line (local RSN + typed text) and PM reply prompt line
        addWidgetBoundsIfVisible(rects, client.getWidget(InterfaceID.Chatbox.INPUT));
        Widget mesText2 = client.getWidget(InterfaceID.Chatbox.MES_TEXT2);
        if (mesText2 != null && !mesText2.isHidden() && hasVisibleText(mesText2.getText()))
        {
            addRectIfNonEmpty(rects, mesText2.getBounds());
        }

        // 2. Split private chat lines (only mask non-empty visible lines, never empty container)
        int[] pmIds = {
            InterfaceID.PmChat.PM1,
            InterfaceID.PmChat.PM2,
            InterfaceID.PmChat.PM3,
            InterfaceID.PmChat.PM4,
            InterfaceID.PmChat.PM5
        };
        for (int pmId : pmIds)
        {
            Widget pm = client.getWidget(pmId);
            if (pm != null && !pm.isHidden() && hasVisibleText(pm.getText()))
            {
                addRectIfNonEmpty(rects, pm.getBounds());
            }
        }
        Widget pmContainer = client.getWidget(InterfaceID.PmChat.CONTAINER);
        if (pmContainer != null && !pmContainer.isHidden())
        {
            Widget[] pmChildren = pmContainer.getDynamicChildren();
            if (pmChildren != null)
            {
                for (Widget child : pmChildren)
                {
                    if (child != null && !child.isHidden() && hasVisibleText(child.getText()))
                    {
                        addRectIfNonEmpty(rects, child.getBounds());
                    }
                }
            }
        }

        // 3. Chatbox scroll area 4-widget groups: sender, contents, clan, clanIcon
        Widget scrollArea = client.getWidget(InterfaceID.Chatbox.SCROLLAREA);
        if (scrollArea != null && !scrollArea.isHidden())
        {
            Rectangle clip = scrollArea.getBounds();
            Widget[] children = scrollArea.getDynamicChildren();
            if (clip != null && clip.width > 0 && clip.height > 0 && children != null)
            {
                for (int i = 0; i + 1 < children.length; i += 4)
                {
                    Widget senderW = children[i];
                    Widget contentW = children[i + 1];
                    String sender = normalizeChatText(senderW != null ? senderW.getText() : null);
                    String content = normalizeChatText(contentW != null ? contentW.getText() : null);
                    String senderLower = sender.toLowerCase(Locale.ROOT);
                    String contentLower = content.toLowerCase(Locale.ROOT);

                    boolean isPrivate = senderLower.startsWith("from ") || senderLower.startsWith("to ");
                    boolean isLoginNotice = contentLower.contains(" has logged in.")
                        || contentLower.contains(" has logged out.");
                    boolean mentionsRsn = !standardizedRsn.isEmpty()
                        && (Text.standardize(sender).contains(standardizedRsn)
                            || Text.standardize(content).contains(standardizedRsn));

                    if (!isPrivate && !isLoginNotice && !mentionsRsn)
                    {
                        continue;
                    }

                    Rectangle union = null;
                    int end = Math.min(children.length, i + 4);
                    for (int j = i; j < end; j++)
                    {
                        Widget part = children[j];
                        if (part != null && !part.isHidden())
                        {
                            Rectangle b = part.getBounds();
                            if (b != null && b.width > 0 && b.height > 0)
                            {
                                union = union == null ? new Rectangle(b) : union.union(b);
                            }
                        }
                    }
                    if (union != null)
                    {
                        Rectangle clipped = union.intersection(clip);
                        addRectIfNonEmpty(rects, clipped);
                    }
                }
            }
        }

        return new PrivacyMaskSnapshot(canvasW, canvasH, rects);
    }

    private static String normalizeChatText(String raw)
    {
        if (raw == null)
        {
            return "";
        }
        return Text.removeTags(raw).replace('\u00A0', ' ').trim();
    }

    private static boolean hasVisibleText(String text)
    {
        return !normalizeChatText(text).isEmpty();
    }

    private static void addWidgetBoundsIfVisible(List<Rectangle> rects, Widget widget)
    {
        if (widget != null && !widget.isHidden())
        {
            addRectIfNonEmpty(rects, widget.getBounds());
        }
    }

    private static void addRectIfNonEmpty(List<Rectangle> rects, Rectangle rect)
    {
        if (rect != null && rect.width > 0 && rect.height > 0)
        {
            rects.add(rect);
        }
    }

    private void refreshFilterCaches()
    {
        includeNpcsCache = BossEncounterRegistry.parseCsvNames(config.customIncludeNpcs());
        excludeNpcsCache = BossEncounterRegistry.parseCsvNames(config.customExcludeNpcs());
    }

    private ConfigSnapshot buildMachineConfig()
    {
        return new ConfigSnapshot(
            config.recordMode(),
            config.preRollBufferSeconds(),
            config.postFightTailSeconds(),
            config.outOfCombatTimeoutSeconds(),
            config.minRecordingSeconds());
    }

    private SessionConfig buildSessionConfig()
    {
        return new SessionConfig(
            config.outputDirectory(),
            config.organizeByBossSubfolder(),
            config.ffmpegPath(),
            config.targetFps(),
            config.maxVideoWidth(),
            config.crfQuality(),
            config.preRollBufferSeconds(),
            config.hideRsnAndPrivateChat(),
            config.drawMouseCursor());
    }

    private void dispatchActions(List<Action> actions)
    {
        BossRecorderSessionManager mgr = this.sessionManager;
        if (mgr != null)
        {
            dispatchActions(mgr, actions);
        }
    }

    private void dispatchActions(BossRecorderSessionManager mgr, List<Action> actions)
    {
        if (actions == null || actions.isEmpty())
        {
            return;
        }
        for (Action action : actions)
        {
            switch (action.getType())
            {
                case START_BUFFER:
                    mgr.startBuffer(buildSessionConfig());
                    break;
                case STOP_BUFFER:
                    mgr.stopBuffer();
                    break;
                case START_RECORDING:
                    mgr.startRecording(action.getEncounterName(), action.isFlushPreRoll(), buildSessionConfig());
                    break;
                case FINISH_RECORDING:
                    mgr.finishRecording(action.getEncounterName(), action.getOutcome(), action.isDiscard());
                    break;
                default:
                    break;
            }
        }
    }

    private void updateSnapshots()
    {
        State st = stateMachine.getState();
        captureActive = st != State.IDLE;
        statusSnapshot = new StatusSnapshot(
            st,
            stateMachine.getActiveEncounterName(),
            stateMachine.getRecordingStartMs());
    }

    private void postChatMessage(String text)
    {
        if (!config.chatNotifications() || chatMessageManager == null)
        {
            return;
        }
        String formatted = new ChatMessageBuilder()
            .append(ChatColorType.HIGHLIGHT)
            .append("[Boss Recorder] ")
            .append(ChatColorType.NORMAL)
            .append(text)
            .build();
        chatMessageManager.queue(QueuedMessage.builder()
            .type(ChatMessageType.CONSOLE)
            .runeLiteFormattedMessage(formatted)
            .build());
    }
}
