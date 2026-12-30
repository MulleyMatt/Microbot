package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;
import net.runelite.client.plugins.microbot.bossrecorder.BossTelemetrySidecarWriter.TelemetryEvent;
import net.runelite.client.plugins.microbot.bossrecorder.FfmpegVideoEncoder.FinishResult;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.MouseCursorSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.PrivacyMaskSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.PreRollFrameBuffer.BufferedFrame;

import javax.imageio.ImageIO;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Owns the dedicated background encoding thread, strict FIFO queue (with bounded frame capacity),
 * thread-safe pre-roll buffer, FFmpeg binary cache, and clean synchronized shutdown finalization.
 */
@Slf4j
public class BossRecorderSessionManager
{
    public static final int MAX_QUEUED_FRAMES = 6;
    public static final int MAX_QUEUED_TELEMETRY = 2048;
    private static final long SHUTDOWN_JOIN_MILLIS = 3000L;

    @Value
    public static class SessionConfig
    {
        String outputDirectory;
        boolean organizeBySubfolder;
        String ffmpegPath;
        int targetFps;
        int maxVideoWidth;
        int crfQuality;
        int preRollSeconds;
        boolean hideRsnAndPrivateChat;
        boolean drawMouseCursor;
        boolean writeTelemetrySidecar;
    }

    public interface NotificationCallback
    {
        void onRecordingStarted(String encounterName);

        void onRecordingFinished(String encounterName, Outcome outcome, FinishResult result);

        void onFfmpegMissing();

        void onEncoderError(String message);
    }

    private enum ItemType
    {
        FRAME,
        TELEMETRY,
        WARM_FFMPEG,
        INVALIDATE_FFMPEG_CACHE,
        START_BUFFER,
        STOP_BUFFER,
        START_RECORDING,
        FINISH_RECORDING,
        SHUTDOWN
    }

    @Value
    private static class QueueItem
    {
        ItemType type;
        Image image;
        long timestampNanos;
        long wallTimeMs;
        PrivacyMaskSnapshot privacy;
        MouseCursorSnapshot cursor;
        boolean hidePrivacy;
        boolean drawCursor;
        String encounterName;
        boolean flushPreRoll;
        Outcome outcome;
        boolean discard;
        SessionConfig config;
        TelemetryEvent telemetryEvent;
    }

    private final NotificationCallback callback;
    private final Object queueLock = new Object();
    private final Deque<QueueItem> fifoQueue = new ArrayDeque<>();
    private int queuedFrameCount;
    private int queuedTelemetryCount;
    private final AtomicLong droppedTelemetryCount = new AtomicLong(0L);

    private final Object sessionLock = new Object();
    private final PreRollFrameBuffer preRollBuffer = new PreRollFrameBuffer(4);
    private final BossTelemetrySidecarWriter telemetryWriter = new BossTelemetrySidecarWriter();
    private final AtomicBoolean running = new AtomicBoolean(false);

    private Thread workerThread;
    private Thread shutdownHook;

    // Protected by sessionLock
    private String cachedConfiguredFfmpegPath;
    private Optional<Path> cachedFfmpegBinary = Optional.empty();
    private boolean ffmpegLookedUp;
    private long cacheEpoch;
    private boolean missingFfmpegNotified;

    private boolean buffering;
    private boolean recording;
    private SessionConfig activeSessionConfig;
    private String activeEncounterName;
    private LocalDateTime activeStartTime;
    private Path activeTargetDir;
    private Path activeTempFile;
    private FfmpegVideoEncoder encoder;
    private BufferedImage reusableBgrTarget;

    public BossRecorderSessionManager(NotificationCallback callback)
    {
        this.callback = callback;
    }

    public void start()
    {
        if (!running.compareAndSet(false, true))
        {
            return;
        }
        workerThread = new Thread(this::workerLoop, "boss-recorder-worker");
        workerThread.setDaemon(true);
        shutdownHook = new Thread(this::runShutdownHook, "boss-recorder-shutdown-hook");
        try
        {
            Runtime.getRuntime().addShutdownHook(shutdownHook);
        }
        catch (IllegalStateException ignored)
        {
            // JVM already shutting down.
        }
        workerThread.start();
    }

    public void warmFfmpegAsync(String configuredPath)
    {
        enqueueCommand(new QueueItem(ItemType.WARM_FFMPEG, null, 0L, 0L, null, null, false, false,
            null, false, null, false,
            new SessionConfig("", true, configuredPath, 15, 1280, 23, 0, false, false, false),
            null));
    }

    public void invalidateFfmpegCache()
    {
        synchronized (sessionLock)
        {
            cacheEpoch++;
            ffmpegLookedUp = false;
            missingFfmpegNotified = false;
        }
        enqueueCommand(new QueueItem(ItemType.INVALIDATE_FFMPEG_CACHE, null, 0L, 0L, null, null, false, false,
            null, false, null, false, null, null));
    }

    public void startBuffer(SessionConfig config)
    {
        enqueueCommand(new QueueItem(ItemType.START_BUFFER, null, 0L, 0L, null, null, false, false,
            null, false, null, false, config, null));
    }

    public void stopBuffer()
    {
        enqueueCommand(new QueueItem(ItemType.STOP_BUFFER, null, 0L, 0L, null, null, false, false,
            null, false, null, false, null, null));
    }

    public void startRecording(String encounterName, boolean flushPreRoll, SessionConfig config)
    {
        enqueueCommand(new QueueItem(ItemType.START_RECORDING, null, 0L, 0L, null, null, false, false,
            encounterName, flushPreRoll, null, false, config, null));
    }

    public void finishRecording(String encounterName, Outcome outcome, boolean discard)
    {
        enqueueCommand(new QueueItem(ItemType.FINISH_RECORDING, null, 0L, 0L, null, null, false, false,
            encounterName, false, outcome, discard, null, null));
    }

    public void shutdownAsync()
    {
        if (!running.compareAndSet(true, false))
        {
            return;
        }
        enqueueCommand(new QueueItem(ItemType.SHUTDOWN, null, 0L, 0L, null, null, false, false,
            null, false, null, false, null, null));
        Thread hook = shutdownHook;
        shutdownHook = null;
        if (hook != null)
        {
            try
            {
                Runtime.getRuntime().removeShutdownHook(hook);
            }
            catch (IllegalStateException ignored)
            {
                // JVM is already shutting down.
            }
        }
    }

    /**
     * Non-blocking enqueue called from DrawManager frame callback.
     * Drops the frame immediately when {@link #MAX_QUEUED_FRAMES} frames are already waiting
     * so the client/GPU thread never blocks and heap stays bounded.
     */
    public boolean submitFrame(
        Image image,
        long timestampNanos,
        long wallTimeMs,
        PrivacyMaskSnapshot privacy,
        MouseCursorSnapshot cursor,
        boolean hidePrivacy,
        boolean drawCursor)
    {
        if (!running.get() || image == null)
        {
            return false;
        }
        QueueItem item = new QueueItem(
            ItemType.FRAME,
            image,
            timestampNanos,
            wallTimeMs,
            privacy,
            cursor,
            hidePrivacy,
            drawCursor,
            null,
            false,
            null,
            false,
            null,
            null);
        synchronized (queueLock)
        {
            if (!running.get() || queuedFrameCount >= MAX_QUEUED_FRAMES)
            {
                return false;
            }
            fifoQueue.addLast(item);
            queuedFrameCount++;
            queueLock.notifyAll();
            return true;
        }
    }

    /**
     * Non-blocking enqueue for zero-PII telemetry events called from the client thread.
     * Drops immediately when {@link #MAX_QUEUED_TELEMETRY} events are already waiting.
     */
    public boolean submitTelemetry(TelemetryEvent event)
    {
        if (!running.get() || event == null)
        {
            return false;
        }
        QueueItem item = new QueueItem(
            ItemType.TELEMETRY,
            null,
            event.getTimestampNanos(),
            0L,
            null,
            null,
            false,
            false,
            null,
            false,
            null,
            false,
            null,
            event);
        synchronized (queueLock)
        {
            if (!running.get() || queuedTelemetryCount >= MAX_QUEUED_TELEMETRY)
            {
                droppedTelemetryCount.incrementAndGet();
                return false;
            }
            fifoQueue.addLast(item);
            queuedTelemetryCount++;
            queueLock.notifyAll();
            return true;
        }
    }

    private void enqueueCommand(QueueItem command)
    {
        synchronized (queueLock)
        {
            fifoQueue.addLast(command);
            queueLock.notifyAll();
        }
    }

    private void workerLoop()
    {
        try
        {
            while (true)
            {
                QueueItem item;
                synchronized (queueLock)
                {
                    while (fifoQueue.isEmpty() && running.get())
                    {
                        queueLock.wait(250L);
                    }
                    item = fifoQueue.pollFirst();
                    if (item != null && item.getType() == ItemType.FRAME)
                    {
                        queuedFrameCount--;
                    }
                    else if (item != null && item.getType() == ItemType.TELEMETRY)
                    {
                        queuedTelemetryCount--;
                    }
                }

                if (item == null)
                {
                    if (!running.get())
                    {
                        break;
                    }
                    continue;
                }

                if (item.getType() == ItemType.FRAME)
                {
                    handleFrame(item);
                }
                else if (item.getType() == ItemType.TELEMETRY)
                {
                    handleTelemetry(item.getTelemetryEvent());
                }
                else if (handleCommand(item))
                {
                    break;
                }
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
        finally
        {
            forceCleanupOnExit();
        }
    }

    private boolean handleCommand(QueueItem cmd)
    {
        switch (cmd.getType())
        {
            case WARM_FFMPEG:
                resolveFfmpeg(cmd.getConfig().getFfmpegPath());
                return false;

            case INVALIDATE_FFMPEG_CACHE:
                synchronized (sessionLock)
                {
                    cacheEpoch++;
                    ffmpegLookedUp = false;
                    missingFfmpegNotified = false;
                }
                return false;

            case START_BUFFER:
                synchronized (sessionLock)
                {
                    activeSessionConfig = cmd.getConfig();
                    preRollBuffer.setMaxSeconds(cmd.getConfig().getPreRollSeconds());
                    buffering = cmd.getConfig().getPreRollSeconds() > 0;
                }
                if (cmd.getConfig().isWriteTelemetrySidecar())
                {
                    telemetryWriter.configurePreRoll(cmd.getConfig().getPreRollSeconds());
                }
                else
                {
                    telemetryWriter.clearPreRoll();
                }
                return false;

            case STOP_BUFFER:
                synchronized (sessionLock)
                {
                    buffering = false;
                    preRollBuffer.clear();
                }
                telemetryWriter.clearPreRoll();
                return false;

            case START_RECORDING:
                beginSession(cmd.getEncounterName(), cmd.isFlushPreRoll(), cmd.getConfig());
                return false;

            case FINISH_RECORDING:
                endSession(cmd.getEncounterName(), cmd.getOutcome(), cmd.isDiscard());
                return false;

            case SHUTDOWN:
                endSession(null, Outcome.END, false);
                telemetryWriter.clearPreRoll();
                synchronized (sessionLock)
                {
                    buffering = false;
                    preRollBuffer.clear();
                }
                synchronized (queueLock)
                {
                    fifoQueue.clear();
                    queuedFrameCount = 0;
                    queuedTelemetryCount = 0;
                }
                return true;

            default:
                return false;
        }
    }

    private void beginSession(String encounterName, boolean flushPreRoll, SessionConfig config)
    {
        endSession(null, Outcome.END, false);

        Optional<Path> ffmpeg = resolveFfmpeg(config.getFfmpegPath());
        if (!ffmpeg.isPresent())
        {
            boolean shouldNotify;
            synchronized (sessionLock)
            {
                buffering = false;
                preRollBuffer.clear();
                shouldNotify = !missingFfmpegNotified;
                missingFfmpegNotified = true;
            }
            if (shouldNotify)
            {
                telemetryWriter.clearPreRoll();
                callback.onFfmpegMissing();
            }
            return;
        }

        String safeName = encounterName != null ? encounterName : "Boss";
        LocalDateTime startTime = LocalDateTime.now();
        Path baseDir = BossRecorderPaths.resolveBaseDirectory(config.getOutputDirectory());
        Path targetDir = BossRecorderPaths.buildTargetDirectory(baseDir, safeName, config.isOrganizeBySubfolder());
        Path localTempDir = BossRecorderPaths.resolveLocalTempDir();
        Path tempFile = BossRecorderPaths.buildTempFile(localTempDir, startTime, safeName);
        List<BufferedFrame> preRoll = null;

        synchronized (sessionLock)
        {
            this.activeSessionConfig = config;
            this.activeEncounterName = safeName;
            this.activeStartTime = startTime;
            this.activeTargetDir = targetDir;
            this.activeTempFile = tempFile;
            this.recording = true;
            this.buffering = false;
            this.encoder = null;
            this.reusableBgrTarget = null;
            if (flushPreRoll)
            {
                preRoll = preRollBuffer.drainAll();
            }
            else
            {
                preRollBuffer.clear();
            }
        }

        if (config.isWriteTelemetrySidecar())
        {
            telemetryWriter.beginSession(
                BossRecorderPaths.buildTelemetryTempFile(tempFile),
                safeName,
                startTime,
                config.getTargetFps(),
                config.getMaxVideoWidth(),
                flushPreRoll);
            long preDropped = droppedTelemetryCount.getAndSet(0L);
            telemetryWriter.recordDropped(preDropped);
        }
        else
        {
            telemetryWriter.discardQuietly();
            telemetryWriter.clearPreRoll();
        }

        callback.onRecordingStarted(safeName);

        if (preRoll != null && !preRoll.isEmpty())
        {
            flushPreRollFrames(ffmpeg.get(), preRoll, config);
        }
    }

    private void flushPreRollFrames(Path ffmpegBinary, List<BufferedFrame> preRoll, SessionConfig config)
    {
        BufferedFrame first = preRoll.get(0);
        if (!openEncoder(ffmpegBinary, first.getWidth(), first.getHeight(), config))
        {
            return;
        }
        for (BufferedFrame bf : preRoll)
        {
            try
            {
                BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bf.getJpegBytes()));
                if (decoded == null)
                {
                    continue;
                }
                FfmpegVideoEncoder enc;
                byte[] bgr;
                synchronized (sessionLock)
                {
                    enc = this.encoder;
                    if (!recording || enc == null || reusableBgrTarget == null)
                    {
                        return;
                    }
                    FramePrivacyAndCursorProcessor.processFrame(
                        decoded, reusableBgrTarget, null, null, 0L, false, false);
                    bgr = FramePrivacyAndCursorProcessor.extractBgr24Bytes(reusableBgrTarget);
                    enc.writeFrame(bgr, bf.getTimestampNanos());
                }
                if (enc.hasFirstFrame())
                {
                    telemetryWriter.anchorFirstFrameNanos(enc.getFirstFrameNanos());
                }
            }
            catch (IOException e)
            {
                log.warn("Failed writing pre-roll frame: {}", e.getMessage());
                abortEncoderWithError("Failed writing pre-roll frame: " + e.getMessage());
                return;
            }
        }
    }

    private boolean openEncoder(Path ffmpegBinary, int width, int height, SessionConfig config)
    {
        try
        {
            synchronized (sessionLock)
            {
                if (!recording || activeTempFile == null)
                {
                    return false;
                }
                reusableBgrTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(width, height);
                encoder = new FfmpegVideoEncoder(
                    ffmpegBinary, width, height, config.getTargetFps(), config.getCrfQuality(), activeTempFile);
                return true;
            }
        }
        catch (IOException e)
        {
            log.error("Failed to launch ffmpeg encoder", e);
            abortEncoderWithError("Failed to start FFmpeg: " + e.getMessage());
            return false;
        }
    }

    private void handleFrame(QueueItem frame)
    {
        SessionConfig cfg;
        boolean isRecording;
        boolean isBuffering;
        FfmpegVideoEncoder currentEncoder;
        synchronized (sessionLock)
        {
            cfg = this.activeSessionConfig;
            isRecording = this.recording;
            isBuffering = this.buffering;
            currentEncoder = this.encoder;
        }
        if (cfg == null)
        {
            return;
        }

        if (isRecording)
        {
            if (currentEncoder == null)
            {
                Optional<Path> ffmpeg = resolveFfmpeg(cfg.getFfmpegPath());
                if (!ffmpeg.isPresent())
                {
                    synchronized (sessionLock)
                    {
                        recording = false;
                    }
                    telemetryWriter.discardQuietly();
                    callback.onFfmpegMissing();
                    return;
                }
                int srcW = frame.getImage().getWidth(null);
                int srcH = frame.getImage().getHeight(null);
                if (srcW <= 0 || srcH <= 0)
                {
                    return;
                }
                Dimension target = FramePrivacyAndCursorProcessor.computeTargetDimensions(
                    srcW, srcH, cfg.getMaxVideoWidth());
                if (!openEncoder(ffmpeg.get(), target.width, target.height, cfg))
                {
                    return;
                }
            }
            try
            {
                synchronized (sessionLock)
                {
                    if (!recording || encoder == null || reusableBgrTarget == null)
                    {
                        return;
                    }
                    if (!encoder.isAlive())
                    {
                        // Unlock before calling callback outside sessionLock.
                        currentEncoder = encoder;
                    }
                    else
                    {
                        FramePrivacyAndCursorProcessor.processFrame(
                            frame.getImage(),
                            reusableBgrTarget,
                            frame.getPrivacy(),
                            frame.getCursor(),
                            frame.getWallTimeMs(),
                            frame.isHidePrivacy(),
                            frame.isDrawCursor());
                        encoder.writeFrame(
                            FramePrivacyAndCursorProcessor.extractBgr24Bytes(reusableBgrTarget),
                            frame.getTimestampNanos());
                        if (encoder.hasFirstFrame())
                        {
                            telemetryWriter.anchorFirstFrameNanos(encoder.getFirstFrameNanos());
                        }
                        return;
                    }
                }
                abortEncoderWithError("FFmpeg exited unexpectedly during recording");
            }
            catch (IOException e)
            {
                log.warn("Error encoding frame: {}", e.getMessage());
                abortEncoderWithError("Error encoding frame: " + e.getMessage());
            }
            return;
        }

        if (isBuffering && cfg.getPreRollSeconds() > 0)
        {
            int srcW = frame.getImage().getWidth(null);
            int srcH = frame.getImage().getHeight(null);
            if (srcW <= 0 || srcH <= 0)
            {
                return;
            }
            Dimension target = FramePrivacyAndCursorProcessor.computeTargetDimensions(
                srcW, srcH, cfg.getMaxVideoWidth());
            try
            {
                synchronized (sessionLock)
                {
                    if (!buffering)
                    {
                        return;
                    }
                    if (reusableBgrTarget == null
                        || reusableBgrTarget.getWidth() != target.width
                        || reusableBgrTarget.getHeight() != target.height)
                    {
                        reusableBgrTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(target.width, target.height);
                    }
                    FramePrivacyAndCursorProcessor.processFrame(
                        frame.getImage(),
                        reusableBgrTarget,
                        frame.getPrivacy(),
                        frame.getCursor(),
                        frame.getWallTimeMs(),
                        frame.isHidePrivacy(),
                        frame.isDrawCursor());
                    preRollBuffer.add(reusableBgrTarget, frame.getTimestampNanos());
                }
            }
            catch (IOException e)
            {
                log.debug("Pre-roll JPEG buffer write failed: {}", e.getMessage());
            }
        }
    }

    private void handleTelemetry(TelemetryEvent event)
    {
        if (event == null)
        {
            return;
        }
        SessionConfig cfg;
        boolean isRecording;
        boolean isBuffering;
        synchronized (sessionLock)
        {
            cfg = this.activeSessionConfig;
            isRecording = this.recording;
            isBuffering = this.buffering;
        }
        if (cfg == null || !cfg.isWriteTelemetrySidecar())
        {
            return;
        }
        if (isRecording)
        {
            telemetryWriter.recordEvent(event);
        }
        else if (isBuffering)
        {
            telemetryWriter.bufferPreRoll(event);
        }
    }

    private void endSession(String encounterName, Outcome outcome, boolean discard)
    {
        FfmpegVideoEncoder enc;
        String name;
        LocalDateTime start;
        Path targetDir;
        Outcome resolvedOutcome = outcome != null ? outcome : Outcome.END;

        synchronized (sessionLock)
        {
            if (!recording && encoder == null)
            {
                telemetryWriter.discardQuietly();
                return;
            }
            enc = this.encoder;
            name = this.activeEncounterName != null ? this.activeEncounterName : encounterName;
            start = this.activeStartTime != null ? this.activeStartTime : LocalDateTime.now();
            targetDir = this.activeTargetDir;

            this.encoder = null;
            this.recording = false;
            this.activeEncounterName = null;
            this.activeStartTime = null;
            this.activeTargetDir = null;
            this.activeTempFile = null;
        }

        long queuedDrops = droppedTelemetryCount.getAndSet(0L);
        telemetryWriter.recordDropped(queuedDrops);

        if (enc == null)
        {
            telemetryWriter.discardQuietly();
            return;
        }
        Path finalFile = targetDir != null
            ? BossRecorderPaths.buildFinalFile(targetDir, start, name, resolvedOutcome.getFileToken())
            : null;
        FinishResult result = enc.finish(finalFile, discard || finalFile == null);
        if (discard || result.isDiscarded() || !result.isSuccess() || result.getOutputFile() == null)
        {
            telemetryWriter.finish(null, resolvedOutcome, result.getDurationSeconds(), true);
        }
        else
        {
            telemetryWriter.finish(
                BossRecorderPaths.buildTelemetryFinalFile(result.getOutputFile()),
                resolvedOutcome,
                result.getDurationSeconds(),
                false);
        }
        callback.onRecordingFinished(name, resolvedOutcome, result);
    }

    private void abortEncoderWithError(String message)
    {
        FfmpegVideoEncoder enc;
        synchronized (sessionLock)
        {
            enc = this.encoder;
            this.encoder = null;
            this.recording = false;
            this.activeTempFile = null;
            this.activeEncounterName = null;
            this.activeStartTime = null;
            this.activeTargetDir = null;
        }
        telemetryWriter.discardQuietly();
        if (enc != null)
        {
            enc.finish(null, true);
        }
        callback.onEncoderError(message);
    }

    private Optional<Path> resolveFfmpeg(String configuredPath)
    {
        String normalizedCfg = configuredPath == null ? "" : configuredPath.trim();
        long epochAtStart;
        synchronized (sessionLock)
        {
            if (ffmpegLookedUp && normalizedCfg.equals(cachedConfiguredFfmpegPath))
            {
                return cachedFfmpegBinary;
            }
            epochAtStart = cacheEpoch;
        }

        Optional<Path> found = FfmpegLocator.locateDefault(normalizedCfg);

        synchronized (sessionLock)
        {
            if (cacheEpoch == epochAtStart)
            {
                cachedConfiguredFfmpegPath = normalizedCfg;
                cachedFfmpegBinary = found;
                ffmpegLookedUp = true;
                if (found.isPresent())
                {
                    missingFfmpegNotified = false;
                }
            }
        }
        return found;
    }

    private void runShutdownHook()
    {
        running.set(false);
        synchronized (queueLock)
        {
            queueLock.notifyAll();
        }
        Thread wt = workerThread;
        if (wt != null && wt.isAlive())
        {
            try
            {
                wt.join(SHUTDOWN_JOIN_MILLIS);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
            }
        }
        // Only finalize/clear from the shutdown hook if the worker has exited, so we never
        // race with an in-flight FFmpeg finish() and delete an active telemetry sidecar.
        if (wt == null || !wt.isAlive())
        {
            endSession(null, Outcome.END, false);
            telemetryWriter.clearPreRoll();
            synchronized (sessionLock)
            {
                buffering = false;
                preRollBuffer.clear();
            }
        }
    }

    private void forceCleanupOnExit()
    {
        endSession(null, Outcome.END, false);
        telemetryWriter.clearPreRoll();
        synchronized (sessionLock)
        {
            buffering = false;
            preRollBuffer.clear();
        }
        synchronized (queueLock)
        {
            fifoQueue.clear();
            queuedFrameCount = 0;
            queuedTelemetryCount = 0;
        }
    }
}
