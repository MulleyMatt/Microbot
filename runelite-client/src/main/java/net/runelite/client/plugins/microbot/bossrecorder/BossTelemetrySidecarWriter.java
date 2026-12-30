package net.runelite.client.plugins.microbot.bossrecorder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Worker-thread-only writer for zero-PII {@code .telemetry.jsonl} sidecar files aligned to
 * {@link FfmpegVideoEncoder#getFirstFrameNanos()}.
 *
 * <p>Never accepts or emits player RSNs, private messages, chat text, clan names, account emails,
 * or world hostnames. All filesystem errors are logged and swallowed so video finalization is never
 * disrupted.
 */
@Slf4j
public class BossTelemetrySidecarWriter
{
    public static final int SCHEMA_VERSION = 2;
    public static final int MAX_PRE_ROLL_EVENTS = 1000;
    public static final int MAX_PENDING_EVENTS = 1500;

    private static final DateTimeFormatter ISO_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    @Value
    public static class TelemetryEvent
    {
        long timestampNanos;
        String type;
        Map<String, Object> payload;
    }

    private final Deque<TelemetryEvent> preRollEvents = new ArrayDeque<>();
    private final Deque<TelemetryEvent> pendingBeforeAnchor = new ArrayDeque<>();

    private long preRollWindowNanos = 6_000_000_000L;
    private boolean sessionActive;
    private Path tempTelemetryFile;
    private String encounterName;
    private LocalDateTime startedAt;
    private int targetFps;
    private int maxWidth;

    private boolean anchored;
    private long firstFrameNanos;
    private BufferedWriter writer;
    private long eventCount;
    private long droppedEvents;

    public synchronized void configurePreRoll(int preRollSeconds)
    {
        int clamped = Math.max(0, preRollSeconds);
        preRollWindowNanos = (clamped + 2L) * 1_000_000_000L;
        if (clamped == 0)
        {
            preRollEvents.clear();
        }
    }

    public synchronized void bufferPreRoll(TelemetryEvent event)
    {
        if (event == null || preRollWindowNanos <= 2_000_000_000L)
        {
            return;
        }
        preRollEvents.addLast(event);
        long cutoff = event.getTimestampNanos() - preRollWindowNanos;
        while (!preRollEvents.isEmpty() && preRollEvents.peekFirst().getTimestampNanos() < cutoff)
        {
            preRollEvents.pollFirst();
        }
        while (preRollEvents.size() > MAX_PRE_ROLL_EVENTS)
        {
            preRollEvents.pollFirst();
        }
    }

    public synchronized void clearPreRoll()
    {
        preRollEvents.clear();
    }

    public synchronized void beginSession(
        Path tempTelemetryFile,
        String encounterName,
        LocalDateTime startedAt,
        int targetFps,
        int maxWidth,
        boolean includePreRoll)
    {
        discardQuietly();
        this.tempTelemetryFile = tempTelemetryFile;
        this.encounterName = encounterName != null ? encounterName : "Boss";
        this.startedAt = startedAt != null ? startedAt : LocalDateTime.now();
        this.targetFps = Math.max(1, targetFps);
        this.maxWidth = Math.max(0, maxWidth);
        this.anchored = false;
        this.firstFrameNanos = 0L;
        this.eventCount = 0L;
        this.droppedEvents = 0L;
        this.pendingBeforeAnchor.clear();
        this.sessionActive = tempTelemetryFile != null;

        if (this.sessionActive && includePreRoll && !preRollEvents.isEmpty())
        {
            while (!preRollEvents.isEmpty())
            {
                TelemetryEvent ev = preRollEvents.pollFirst();
                appendPending(ev);
            }
        }
        else
        {
            preRollEvents.clear();
        }
    }

    public synchronized void anchorFirstFrameNanos(long frameZeroNanos)
    {
        if (!sessionActive || anchored)
        {
            return;
        }
        anchored = true;
        firstFrameNanos = frameZeroNanos;
        openAndWriteHeader();
        if (writer == null)
        {
            pendingBeforeAnchor.clear();
            return;
        }
        while (!pendingBeforeAnchor.isEmpty())
        {
            writeEventLine(pendingBeforeAnchor.pollFirst());
        }
    }

    public synchronized void recordEvent(TelemetryEvent event)
    {
        if (!sessionActive || event == null)
        {
            return;
        }
        if (!anchored)
        {
            appendPending(event);
            return;
        }
        writeEventLine(event);
    }

    public synchronized void recordDropped()
    {
        recordDropped(1L);
    }

    public synchronized void recordDropped(long count)
    {
        if (sessionActive && count > 0L)
        {
            droppedEvents += count;
        }
    }

    public synchronized Path finish(Path finalTelemetryFile, Outcome outcome, double durationSec, boolean discard)
    {
        if (!sessionActive && writer == null && tempTelemetryFile == null)
        {
            return null;
        }

        Path activeTemp = this.tempTelemetryFile;
        long totalEvents = this.eventCount;
        long totalDropped = this.droppedEvents;

        if (discard || activeTemp == null)
        {
            discardQuietly();
            return null;
        }

        try
        {
            if (!anchored)
            {
                if (pendingBeforeAnchor.isEmpty())
                {
                    discardQuietly();
                    return null;
                }
                anchorFirstFrameNanos(pendingBeforeAnchor.peekFirst().getTimestampNanos());
            }

            if (writer == null)
            {
                discardQuietly();
                return null;
            }

            totalEvents = this.eventCount;
            totalDropped = this.droppedEvents;
            Map<String, Object> footer = new LinkedHashMap<>();
            footer.put("type", "footer");
            footer.put("outcome", outcome != null ? outcome.getFileToken() : Outcome.END.getFileToken());
            footer.put("durationSec", roundTwo(durationSec));
            footer.put("eventCount", totalEvents);
            footer.put("droppedEvents", totalDropped);
            writer.write(GSON.toJson(footer));
            writer.newLine();
            writer.flush();
            closeWriterQuietly();

            if (finalTelemetryFile == null || !Files.isRegularFile(activeTemp))
            {
                deleteQuietly(activeTemp);
                resetState();
                return null;
            }

            try
            {
                if (finalTelemetryFile.getParent() != null)
                {
                    Files.createDirectories(finalTelemetryFile.getParent());
                }
                FfmpegVideoEncoder.transferToFinalDestination(activeTemp, finalTelemetryFile);
                resetState();
                return finalTelemetryFile;
            }
            catch (IOException transferErr)
            {
                Path preserved = preserveLocalSidecar(activeTemp, finalTelemetryFile);
                log.warn("Could not save telemetry sidecar to {} (preserved locally at {}): {}",
                    finalTelemetryFile, preserved, transferErr.getMessage());
                resetState();
                return preserved;
            }
        }
        catch (Exception e)
        {
            log.warn("Failed finalizing telemetry sidecar {}: {}", activeTemp, e.getMessage());
            discardQuietly();
            return null;
        }
    }

    public synchronized void discardQuietly()
    {
        closeWriterQuietly();
        deleteQuietly(tempTelemetryFile);
        resetState();
    }

    private void appendPending(TelemetryEvent event)
    {
        if (event == null)
        {
            return;
        }
        while (pendingBeforeAnchor.size() >= MAX_PENDING_EVENTS)
        {
            pendingBeforeAnchor.pollFirst();
            droppedEvents++;
        }
        pendingBeforeAnchor.addLast(event);
    }

    private void openAndWriteHeader()
    {
        if (tempTelemetryFile == null)
        {
            return;
        }
        try
        {
            if (tempTelemetryFile.getParent() != null)
            {
                Files.createDirectories(tempTelemetryFile.getParent());
            }
            writer = Files.newBufferedWriter(tempTelemetryFile, StandardCharsets.UTF_8);
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("type", "header");
            header.put("schema", SCHEMA_VERSION);
            header.put("encounter", encounterName);
            header.put("startedAt", ISO_FORMAT.format(startedAt));
            header.put("targetFps", targetFps);
            header.put("maxWidth", maxWidth);
            writer.write(GSON.toJson(header));
            writer.newLine();
        }
        catch (IOException e)
        {
            log.warn("Failed opening telemetry sidecar {}: {}", tempTelemetryFile, e.getMessage());
            closeWriterQuietly();
            sessionActive = false;
        }
    }

    private void writeEventLine(TelemetryEvent event)
    {
        if (writer == null || event == null)
        {
            return;
        }
        try
        {
            double relSeconds = (event.getTimestampNanos() - firstFrameNanos) / 1_000_000_000.0;
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("type", event.getType());
            line.put("t", roundTwo(relSeconds));
            Map<String, Object> payload = event.getPayload() != null ? event.getPayload() : Collections.emptyMap();
            for (Map.Entry<String, Object> entry : payload.entrySet())
            {
                String k = entry.getKey();
                if (!"type".equals(k) && !"t".equals(k))
                {
                    line.put(k, entry.getValue());
                }
            }
            writer.write(GSON.toJson(line));
            writer.newLine();
            eventCount++;
        }
        catch (IOException e)
        {
            log.warn("Failed writing telemetry event; disabling sidecar for session: {}", e.getMessage());
            closeWriterQuietly();
            sessionActive = false;
        }
    }

    private void closeWriterQuietly()
    {
        if (writer != null)
        {
            try
            {
                writer.close();
            }
            catch (IOException ignored)
            {
                // Ignore close failure.
            }
            writer = null;
        }
    }

    private void resetState()
    {
        sessionActive = false;
        tempTelemetryFile = null;
        encounterName = null;
        startedAt = null;
        anchored = false;
        firstFrameNanos = 0L;
        eventCount = 0L;
        droppedEvents = 0L;
        pendingBeforeAnchor.clear();
    }

    private static Path preserveLocalSidecar(Path tempFile, Path finalFile)
    {
        if (tempFile == null || finalFile == null || tempFile.getParent() == null)
        {
            return tempFile;
        }
        String fileName = finalFile.getFileName() != null ? finalFile.getFileName().toString() : "recording.telemetry.jsonl";
        Path candidate = tempFile.getParent().resolve(fileName);
        if (Files.exists(candidate))
        {
            String stem = fileName.endsWith(BossRecorderPaths.TELEMETRY_FINAL_EXTENSION)
                ? fileName.substring(0, fileName.length() - BossRecorderPaths.TELEMETRY_FINAL_EXTENSION.length())
                : fileName;
            int suffix = 2;
            while (Files.exists(candidate))
            {
                candidate = tempFile.getParent().resolve(stem + "_" + suffix + BossRecorderPaths.TELEMETRY_FINAL_EXTENSION);
                suffix++;
            }
        }
        try
        {
            Files.move(tempFile, candidate, StandardCopyOption.REPLACE_EXISTING);
            return candidate;
        }
        catch (IOException ignored)
        {
            return tempFile;
        }
    }

    private static void deleteQuietly(Path path)
    {
        if (path == null)
        {
            return;
        }
        try
        {
            Files.deleteIfExists(path);
        }
        catch (IOException ignored)
        {
            log.debug("Failed to delete temp telemetry file: {}", path);
        }
    }

    private static double roundTwo(double value)
    {
        if (!Double.isFinite(value))
        {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }
}
