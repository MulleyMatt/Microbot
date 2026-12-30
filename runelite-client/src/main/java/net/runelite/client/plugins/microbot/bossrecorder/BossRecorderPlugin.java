package net.runelite.client.plugins.microbot.bossrecorder;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.HeadIcon;
import net.runelite.api.Hitsplat;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.IterableHashTable;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.AreaSoundEffectPlayed;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.SoundEffectPlayed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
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
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.bossrecorder.BossEncounterRegistry.EncounterInfo;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Action;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.ConfigSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.State;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.TickSignals;
import net.runelite.client.plugins.microbot.bossrecorder.BossRecorderSessionManager.NotificationCallback;
import net.runelite.client.plugins.microbot.bossrecorder.BossRecorderSessionManager.SessionConfig;
import net.runelite.client.plugins.microbot.bossrecorder.BossTelemetrySidecarWriter.TelemetryEvent;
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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final int MAX_TELEMETRY_SOUNDS_PER_TICK = 20;
    private static final int MAX_TELEMETRY_MENUS_PER_TICK = 16;
    private static final int MAX_TELEMETRY_NPCS_PER_TICK = 24;
    static final int MAX_TELEMETRY_GFX_PER_TICK = 48;
    static final int MAX_TELEMETRY_GFX_PER_ID_PER_TICK = 12;
    private static final int NEARBY_NPC_TELEMETRY_RANGE = 24;
    private static final int MAX_SEEN_PROJECTILES = 256;
    private static final int SEEN_PROJECTILE_TTL_TICKS = 30;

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
    private volatile BossRecorderSessionManager sessionManager;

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
    private final IdentityHashMap<Projectile, Integer> seenProjectiles = new IdentityHashMap<>();
    private final Set<Long> seenTickSounds = new HashSet<>();
    private int lastSoundTick = -1;
    private int menuEventsThisTick;
    private int lastMenuTick = -1;
    private int npcEventsThisTick;
    private int lastNpcEventTick = -1;
    private int lastGfxTick = -1;
    private int gfxEventsThisTick;
    private final Map<Integer, Integer> tickGfxCountsById = new HashMap<>();
    private final Map<Integer, Integer> suppressedGfxCountsById = new LinkedHashMap<>();
    private int lastWornHash;
    private int lastInvHash;
    private boolean hasEmittedWorn;
    private boolean hasEmittedInv;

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
                flushAndResetGfxTickTelemetry(false);
                lastGfxTick = -1;
            });
        }
        else
        {
            clearCombatHint();
            flushAndResetGfxTickTelemetry(false);
            lastGfxTick = -1;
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
        if ("ffmpegPath".equals(key))
        {
            BossRecorderSessionManager mgr = this.sessionManager;
            if (mgr != null)
            {
                mgr.invalidateFfmpegCache();
                mgr.warmFfmpegAsync(config.ffmpegPath());
            }
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState gs = event.getGameState();
        if (gs == GameState.LOADING)
        {
            seenProjectiles.clear();
            seenTickSounds.clear();
            lastSoundTick = -1;
            menuEventsThisTick = 0;
            lastMenuTick = -1;
            npcEventsThisTick = 0;
            lastNpcEventTick = -1;
            flushAndResetGfxTickTelemetry(false);
            lastGfxTick = -1;
            return;
        }
        if (gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING)
        {
            clearCombatHint();
            seenTickSounds.clear();
            lastSoundTick = -1;
            menuEventsThisTick = 0;
            lastMenuTick = -1;
            npcEventsThisTick = 0;
            lastNpcEventTick = -1;
            flushAndResetGfxTickTelemetry(false);
            lastGfxTick = -1;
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

        if (isTelemetryActive())
        {
            if (actor == local)
            {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("tick", client.getTickCount());
                payload.put("target", "player");
                payload.put("amount", splat.getAmount());
                payload.put("splatType", splat.getHitsplatType());
                payload.put("mine", splat.isMine());
                emitTelemetry("hitsplat", payload);
            }
            else if (actor instanceof NPC)
            {
                NPC npc = (NPC) actor;
                if (isTelemetryBossNpc(npc))
                {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("tick", client.getTickCount());
                    payload.put("target", "boss");
                    payload.put("npcId", npc.getId());
                    payload.put("npcName", sanitizeNpcName(npc.getName()));
                    payload.put("amount", splat.getAmount());
                    payload.put("splatType", splat.getHitsplatType());
                    payload.put("mine", splat.isMine());
                    emitTelemetry("hitsplat", payload);
                }
            }
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        Projectile proj = event.getProjectile();
        if (proj == null || seenProjectiles.containsKey(proj))
        {
            return;
        }
        int tick = client.getTickCount();
        if (seenProjectiles.size() >= MAX_SEEN_PROJECTILES)
        {
            pruneSeenProjectiles(tick);
            if (seenProjectiles.size() >= MAX_SEEN_PROJECTILES)
            {
                seenProjectiles.clear();
            }
        }
        seenProjectiles.put(proj, tick);

        Player local = client.getLocalPlayer();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("id", proj.getId());
        payload.put("targetsPlayer", local != null && proj.getTargetActor() == local);
        payload.put("remainingCycles", proj.getRemainingCycles());
        WorldPoint tp = proj.getTargetPoint();
        if (tp != null)
        {
            payload.put("targetPos", Arrays.asList(tp.getX(), tp.getY(), tp.getPlane()));
        }
        emitTelemetry("proj", payload);
    }

    @Subscribe
    public void onGraphicsObjectCreated(GraphicsObjectCreated event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        GraphicsObject go = event.getGraphicsObject();
        if (go == null)
        {
            return;
        }
        int tick = client.getTickCount();
        if (tick != lastGfxTick)
        {
            flushAndResetGfxTickTelemetry(true);
            lastGfxTick = tick;
        }
        int id = go.getId();
        int idCount = tickGfxCountsById.getOrDefault(id, 0);
        if (idCount >= MAX_TELEMETRY_GFX_PER_ID_PER_TICK || gfxEventsThisTick >= MAX_TELEMETRY_GFX_PER_TICK)
        {
            suppressedGfxCountsById.merge(id, 1, Integer::sum);
            return;
        }
        tickGfxCountsById.put(id, idCount + 1);
        gfxEventsThisTick++;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("id", id);
        LocalPoint lp = go.getLocation();
        if (lp != null)
        {
            WorldView wv = client.getWorldView(lp.getWorldView());
            if (wv != null)
            {
                WorldPoint wp = WorldPoint.fromLocal(wv, lp.getX(), lp.getY(), wv.getPlane());
                if (wp != null)
                {
                    payload.put("pos", Arrays.asList(wp.getX(), wp.getY(), wp.getPlane()));
                }
            }
        }
        emitTelemetry("gfx", payload);
    }

    private void flushAndResetGfxTickTelemetry(boolean emitSummary)
    {
        if (emitSummary && isTelemetryActive() && !suppressedGfxCountsById.isEmpty())
        {
            for (Map.Entry<Integer, Integer> entry : suppressedGfxCountsById.entrySet())
            {
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("tick", lastGfxTick);
                summary.put("id", entry.getKey());
                summary.put("suppressedCount", entry.getValue());
                emitTelemetry("gfx", summary);
            }
        }
        tickGfxCountsById.clear();
        suppressedGfxCountsById.clear();
        gfxEventsThisTick = 0;
    }

    @Subscribe
    public void onGraphicChanged(GraphicChanged event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        Actor actor = event.getActor();
        if (actor == null)
        {
            return;
        }
        List<Integer> spotAnims = getActiveSpotAnimIds(actor);
        if (spotAnims.isEmpty())
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (actor == local)
        {
            for (int spotId : spotAnims)
            {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("tick", client.getTickCount());
                payload.put("target", "player");
                payload.put("id", spotId);
                emitTelemetry("spotanim", payload);
            }
        }
        else if (actor instanceof NPC && isTelemetryBossNpc((NPC) actor))
        {
            NPC npc = (NPC) actor;
            for (int spotId : spotAnims)
            {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("tick", client.getTickCount());
                payload.put("target", "boss");
                payload.put("npcId", npc.getId());
                payload.put("id", spotId);
                emitTelemetry("spotanim", payload);
            }
        }
    }

    @Subscribe
    public void onAnimationChanged(AnimationChanged event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        Actor actor = event.getActor();
        if (!(actor instanceof NPC))
        {
            return;
        }
        NPC npc = (NPC) actor;
        int animId = npc.getAnimation();
        if (animId <= 0 || !isTelemetryBossNpc(npc))
        {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", client.getTickCount());
        payload.put("npcId", npc.getId());
        payload.put("npcName", sanitizeNpcName(npc.getName()));
        payload.put("id", animId);
        emitTelemetry("anim", payload);
    }

    @Subscribe
    public void onSoundEffectPlayed(SoundEffectPlayed event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        recordTelemetrySound(event.getSoundId(), false, -1);
    }

    @Subscribe
    public void onAreaSoundEffectPlayed(AreaSoundEffectPlayed event)
    {
        if (!isTelemetryActive())
        {
            return;
        }
        recordTelemetrySound(event.getSoundId(), true, event.getRange());
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        if (!isTelemetryActive() || event == null)
        {
            return;
        }
        emitNearbyNpcTelemetry("spawn", event.getNpc(), -1);
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        if (!isTelemetryActive() || event == null)
        {
            return;
        }
        emitNearbyNpcTelemetry("despawn", event.getNpc(), -1);
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        if (!isTelemetryActive() || event == null)
        {
            return;
        }
        int oldId = event.getOld() != null ? event.getOld().getId() : -1;
        emitNearbyNpcTelemetry("change", event.getNpc(), oldId);
    }

    /**
     * Runs ahead of {@code MicrobotPlugin.onMenuOptionClicked} (priority 0) so we can observe
     * {@code Microbot.targetMenu != null} before it is cleared. Strictly zero-PII: never logs
     * menu option or target strings, and skips player-targeted and examine actions.
     */
    @Subscribe(priority = 100f)
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (!isTelemetryActive() || event == null)
        {
            return;
        }
        MenuAction action = event.getMenuAction();
        if (action == null)
        {
            return;
        }
        String actionName = action.name();
        if (action == MenuAction.CANCEL
            || actionName.contains("PLAYER")
            || actionName.startsWith("EXAMINE_"))
        {
            return;
        }
        int tick = client.getTickCount();
        if (tick != lastMenuTick)
        {
            menuEventsThisTick = 0;
            lastMenuTick = tick;
        }
        if (menuEventsThisTick >= MAX_TELEMETRY_MENUS_PER_TICK)
        {
            return;
        }
        menuEventsThisTick++;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("action", actionName);
        payload.put("opcode", action.getId());
        payload.put("id", event.getId());
        payload.put("itemId", event.getItemId());
        payload.put("param0", event.getParam0());
        payload.put("param1", event.getParam1());
        payload.put("synthetic", Microbot.targetMenu != null);
        emitTelemetry("menu", payload);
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
            templateRegionId, isLocalInInstance(local), includeSkilling, excludeNpcsCache);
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
        NPC trackedBossNpc = null;
        NPC deadOrCorpseBossNpc = null;
        int combatBossNpcIndex = -1;
        boolean trackedAlive = false;

        WorldView worldView = client.getTopLevelWorldView();
        Actor localTarget = local.getInteracting();
        if (worldView != null)
        {
            for (NPC npc : worldView.npcs())
            {
                if (npc == null)
                {
                    continue;
                }
                if (npc.isDead())
                {
                    if (deadOrCorpseBossNpc == null)
                    {
                        EncounterInfo deadMatch = matchNpcOrHud(npc, hudNpcId, includeSkilling);
                        boolean matchesActive = deadMatch != null
                            && stateMachine.getActiveEncounterName() != null
                            && deadMatch.getCanonicalName().equals(stateMachine.getActiveEncounterName());
                        boolean isDeadHudNpc = hudNpcId != -1 && npc.getComposition() != null
                            && npc.getComposition().getId() == hudNpcId;
                        if (matchesActive || isDeadHudNpc)
                        {
                            deadOrCorpseBossNpc = npc;
                        }
                    }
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
                    if (trackedBossNpc == null)
                    {
                        trackedBossNpc = npc;
                    }
                }
                boolean interactingWithLocal = npc == localTarget || npc.getInteracting() == local;
                boolean isHudNpc = hudNpcId != -1 && npc.getComposition() != null
                    && npc.getComposition().getId() == hudNpcId;
                if (interactingWithLocal || (isHudNpc && local.getInteracting() != null))
                {
                    combatBoss = match;
                    combatBossNpcIndex = npc.getIndex();
                    if (trackedBossNpc == null)
                    {
                        trackedBossNpc = npc;
                    }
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

        int currentTick = client.getTickCount();
        pruneSeenProjectiles(currentTick);
        if (currentTick != lastSoundTick)
        {
            seenTickSounds.clear();
            lastSoundTick = currentTick;
        }
        if (currentTick != lastMenuTick)
        {
            menuEventsThisTick = 0;
            lastMenuTick = currentTick;
        }
        if (currentTick != lastNpcEventTick)
        {
            npcEventsThisTick = 0;
            lastNpcEventTick = currentTick;
        }
        if (currentTick != lastGfxTick)
        {
            flushAndResetGfxTickTelemetry(true);
            lastGfxTick = currentTick;
        }

        List<Action> actions = stateMachine.onTick(signals, buildMachineConfig());
        dispatchActions(actions);
        updateSnapshots();
        if (isTelemetryActive())
        {
            emitContainerSnapshotsIfChanged(false);
            emitTickTelemetry(
                currentTick,
                local,
                templateRegionId,
                trackedBossNpc != null ? trackedBossNpc : deadOrCorpseBossNpc);
        }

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
        seenProjectiles.clear();
        resetContainerSnapshotHashes();
    }

    private void resetContainerSnapshotHashes()
    {
        lastWornHash = 0;
        lastInvHash = 0;
        hasEmittedWorn = false;
        hasEmittedInv = false;
    }

    private boolean isTelemetryActive()
    {
        return captureActive
            && config != null
            && config.writeTelemetrySidecar()
            && sessionManager != null
            && client != null
            && client.getGameState() == GameState.LOGGED_IN;
    }

    private boolean isTelemetryBossNpc(NPC npc)
    {
        if (npc == null)
        {
            return false;
        }
        int hudNpcId = client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC);
        if (hudNpcId != -1 && npc.getComposition() != null && npc.getComposition().getId() == hudNpcId)
        {
            return true;
        }
        EncounterInfo match = matchNpcOrHud(npc, hudNpcId, config.includeSkillingBosses());
        if (match == null)
        {
            return false;
        }
        String activeName = stateMachine.getActiveEncounterName();
        return activeName == null || activeName.equals(match.getCanonicalName());
    }

    private void pruneSeenProjectiles(int currentTick)
    {
        if (seenProjectiles.isEmpty())
        {
            return;
        }
        Iterator<Map.Entry<Projectile, Integer>> it = seenProjectiles.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<Projectile, Integer> entry = it.next();
            if (currentTick - entry.getValue() > SEEN_PROJECTILE_TTL_TICKS)
            {
                it.remove();
            }
        }
    }

    private void recordTelemetrySound(int soundId, boolean area, int range)
    {
        int tick = client.getTickCount();
        if (tick != lastSoundTick)
        {
            seenTickSounds.clear();
            lastSoundTick = tick;
        }
        if (seenTickSounds.size() >= MAX_TELEMETRY_SOUNDS_PER_TICK)
        {
            return;
        }
        long key = (((long) soundId) << 1) | (area ? 1L : 0L);
        if (!seenTickSounds.add(key))
        {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("id", soundId);
        payload.put("area", area);
        if (area)
        {
            payload.put("range", range);
        }
        emitTelemetry("sound", payload);
    }

    private void emitNearbyNpcTelemetry(String eventType, NPC npc, int oldId)
    {
        if (npc == null)
        {
            return;
        }
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }
        WorldPoint wp = npc.getWorldLocation();
        WorldPoint localWp = local.getWorldLocation();
        if (wp == null || localWp == null || wp.getPlane() != localWp.getPlane())
        {
            return;
        }
        int chebyshev = Math.max(Math.abs(wp.getX() - localWp.getX()), Math.abs(wp.getY() - localWp.getY()));
        if (chebyshev > NEARBY_NPC_TELEMETRY_RANGE)
        {
            return;
        }
        int tick = client.getTickCount();
        boolean isSnapshot = "snapshot".equals(eventType);
        if (!isSnapshot)
        {
            if (tick != lastNpcEventTick)
            {
                npcEventsThisTick = 0;
                lastNpcEventTick = tick;
            }
            if (npcEventsThisTick >= MAX_TELEMETRY_NPCS_PER_TICK)
            {
                return;
            }
            npcEventsThisTick++;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("event", eventType);
        payload.put("id", npc.getId());
        if (oldId >= 0)
        {
            payload.put("oldId", oldId);
        }
        payload.put("index", npc.getIndex());
        payload.put("name", sanitizeNpcName(npc.getName()));
        payload.put("pos", Arrays.asList(wp.getX(), wp.getY(), wp.getPlane()));
        emitTelemetry("npc", payload);
    }

    private void emitNearbyNpcSnapshot()
    {
        WorldView wv = client.getTopLevelWorldView();
        Player local = client.getLocalPlayer();
        if (wv == null || local == null)
        {
            return;
        }
        WorldPoint localWp = local.getWorldLocation();
        if (localWp == null)
        {
            return;
        }
        int emitted = 0;
        for (NPC npc : wv.npcs())
        {
            if (emitted >= MAX_TELEMETRY_NPCS_PER_TICK)
            {
                break;
            }
            if (npc == null)
            {
                continue;
            }
            WorldPoint wp = npc.getWorldLocation();
            if (wp == null || wp.getPlane() != localWp.getPlane())
            {
                continue;
            }
            int chebyshev = Math.max(Math.abs(wp.getX() - localWp.getX()), Math.abs(wp.getY() - localWp.getY()));
            if (chebyshev > NEARBY_NPC_TELEMETRY_RANGE)
            {
                continue;
            }
            emitNearbyNpcTelemetry("snapshot", npc, -1);
            emitted++;
        }
    }

    private void emitTickTelemetry(int tick, Player local, int templateRegionId, NPC bossNpc)
    {
        HeadIcon overhead = local.getOverheadIcon();
        WorldPoint wp = local.getWorldLocation();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick);
        payload.put("hp", client.getBoostedSkillLevel(Skill.HITPOINTS));
        payload.put("maxHp", client.getRealSkillLevel(Skill.HITPOINTS));
        payload.put("pray", client.getBoostedSkillLevel(Skill.PRAYER));
        payload.put("maxPray", client.getRealSkillLevel(Skill.PRAYER));
        payload.put("spec", client.getVarpValue(VarPlayerID.SA_ENERGY) / 10);
        payload.put("poison", client.getVarpValue(VarPlayerID.POISON));
        payload.put("overhead", overhead != null ? overhead.name() : "NONE");
        payload.put("anim", local.getAnimation());
        payload.put("region", templateRegionId);
        if (wp != null)
        {
            payload.put("pos", Arrays.asList(wp.getX(), wp.getY(), wp.getPlane()));
        }
        LocalPoint destLp = client.getLocalDestinationLocation();
        if (destLp != null)
        {
            WorldView destWv = client.getWorldView(destLp.getWorldView());
            if (destWv != null)
            {
                WorldPoint destWp = WorldPoint.fromLocal(destWv, destLp.getX(), destLp.getY(), destWv.getPlane());
                if (destWp != null)
                {
                    payload.put("destPos", Arrays.asList(destWp.getX(), destWp.getY(), destWp.getPlane()));
                }
            }
        }
        Actor interacting = local.getInteracting();
        if (interacting instanceof NPC)
        {
            payload.put("interactingNpcId", ((NPC) interacting).getId());
        }
        if (bossNpc != null)
        {
            Map<String, Object> boss = new LinkedHashMap<>();
            boss.put("id", bossNpc.getId());
            boss.put("name", sanitizeNpcName(bossNpc.getName()));
            boss.put("hpRatio", bossNpc.getHealthRatio());
            boss.put("hpScale", bossNpc.getHealthScale());
            boss.put("anim", bossNpc.getAnimation());
            if (bossNpc.isDead())
            {
                boss.put("dead", true);
            }
            List<Integer> bossSpotAnims = getActiveSpotAnimIds(bossNpc);
            boss.put("spotanim", bossSpotAnims.isEmpty() ? -1 : bossSpotAnims.get(0));
            if (bossSpotAnims.size() > 1)
            {
                boss.put("spotanims", bossSpotAnims);
            }
            WorldPoint bwp = bossNpc.getWorldLocation();
            if (bwp != null)
            {
                boss.put("pos", Arrays.asList(bwp.getX(), bwp.getY(), bwp.getPlane()));
            }
            payload.put("boss", boss);
        }
        emitTelemetry("tick", payload);
    }

    private static List<Integer> getActiveSpotAnimIds(Actor actor)
    {
        IterableHashTable<ActorSpotAnim> table = actor.getSpotAnims();
        if (table == null)
        {
            return Collections.emptyList();
        }
        List<Integer> ids = new ArrayList<>();
        for (ActorSpotAnim sa : table)
        {
            if (sa != null && sa.getId() > 0)
            {
                ids.add(sa.getId());
            }
        }
        return ids;
    }

    private void emitContainerSnapshotsIfChanged(boolean force)
    {
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        if (worn != null)
        {
            Item[] items = worn.getItems();
            int hash = computeContainerHash(items);
            if (force || !hasEmittedWorn || hash != lastWornHash)
            {
                lastWornHash = hash;
                hasEmittedWorn = true;
                List<Map<String, Object>> wornList = new ArrayList<>();
                if (items != null)
                {
                    for (int slot = 0; slot < items.length; slot++)
                    {
                        Item item = items[slot];
                        if (item == null || item.getId() <= 0)
                        {
                            continue;
                        }
                        Map<String, Object> entry = new LinkedHashMap<>();
                        entry.put("slot", slot);
                        entry.put("id", item.getId());
                        entry.put("name", safeItemName(item.getId()));
                        wornList.add(entry);
                    }
                }
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("tick", client.getTickCount());
                payload.put("items", wornList);
                emitTelemetry("worn", payload);
            }
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv != null)
        {
            Item[] items = inv.getItems();
            int hash = computeContainerHash(items);
            if (force || !hasEmittedInv || hash != lastInvHash)
            {
                lastInvHash = hash;
                hasEmittedInv = true;
                Map<Integer, Integer> counts = new LinkedHashMap<>();
                int usedSlots = 0;
                if (items != null)
                {
                    for (Item item : items)
                    {
                        if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
                        {
                            continue;
                        }
                        usedSlots++;
                        counts.merge(item.getId(), item.getQuantity(), Integer::sum);
                    }
                }
                List<Map<String, Object>> invList = new ArrayList<>();
                for (Map.Entry<Integer, Integer> e : counts.entrySet())
                {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", e.getKey());
                    entry.put("name", safeItemName(e.getKey()));
                    entry.put("qty", e.getValue());
                    invList.add(entry);
                }
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("tick", client.getTickCount());
                payload.put("usedSlots", usedSlots);
                payload.put("items", invList);
                emitTelemetry("inv", payload);
            }
        }
    }

    private int computeContainerHash(Item[] items)
    {
        if (items == null)
        {
            return 0;
        }
        int h = 17;
        for (Item item : items)
        {
            if (item == null)
            {
                h = 31 * h;
            }
            else
            {
                h = 31 * h + item.getId();
                h = 31 * h + item.getQuantity();
            }
        }
        return h;
    }

    private String safeItemName(int itemId)
    {
        try
        {
            ItemComposition comp = client.getItemDefinition(itemId);
            String name = comp != null ? comp.getName() : null;
            return name != null ? Text.removeTags(name) : null;
        }
        catch (Exception ignored)
        {
            return null;
        }
    }

    private static String sanitizeNpcName(String raw)
    {
        return raw != null ? Text.removeTags(raw) : null;
    }

    private void emitTelemetry(String type, Map<String, Object> payload)
    {
        BossRecorderSessionManager mgr = this.sessionManager;
        if (mgr != null)
        {
            mgr.submitTelemetry(new TelemetryEvent(System.nanoTime(), type, payload));
        }
    }

    private boolean isLocalInInstance(Player local)
    {
        LocalPoint lp = local != null ? local.getLocalLocation() : null;
        if (lp != null)
        {
            WorldView wv = client.getWorldView(lp.getWorldView());
            if (wv != null)
            {
                return wv.isInstance();
            }
        }
        WorldView top = client.getTopLevelWorldView();
        return top != null && top.isInstance();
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
            config.drawMouseCursor(),
            config.writeTelemetrySidecar());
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
                    resetContainerSnapshotHashes();
                    mgr.startBuffer(buildSessionConfig());
                    break;
                case STOP_BUFFER:
                    mgr.stopBuffer();
                    break;
                case START_RECORDING:
                    resetContainerSnapshotHashes();
                    mgr.startRecording(action.getEncounterName(), action.isFlushPreRoll(), buildSessionConfig());
                    if (config.writeTelemetrySidecar() && client != null && client.getGameState() == GameState.LOGGED_IN)
                    {
                        emitContainerSnapshotsIfChanged(true);
                        emitNearbyNpcSnapshot();
                    }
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
