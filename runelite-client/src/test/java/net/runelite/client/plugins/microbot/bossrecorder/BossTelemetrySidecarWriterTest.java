package net.runelite.client.plugins.microbot.bossrecorder;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;
import net.runelite.client.plugins.microbot.bossrecorder.BossTelemetrySidecarWriter.TelemetryEvent;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class BossTelemetrySidecarWriterTest
{
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testPreRollAnchorRelativeTimestampsAndTransfer() throws IOException
    {
        Path tempDir = tempFolder.newFolder("temp").toPath();
        Path finalDir = tempFolder.newFolder("final").toPath();
        Path tempFile = tempDir.resolve(".fight.recording.telemetry.jsonl");
        Path finalFile = finalDir.resolve("fight_kill.telemetry.jsonl");

        BossTelemetrySidecarWriter writer = new BossTelemetrySidecarWriter();
        writer.configurePreRoll(4);
        long anchorNanos = 10_000_000_000L;

        // Event 1.5s before anchor (kept in pre-roll)
        writer.bufferPreRoll(new TelemetryEvent(anchorNanos - 1_500_000_000L, "tick", mapOf("tick", 10, "hp", 99)));
        // Event 0.25s after anchor (still before anchor call)
        writer.beginSession(tempFile, "Maggot King", LocalDateTime.of(2026, 12, 27, 14, 0, 0), 15, 1280, true);
        writer.recordEvent(new TelemetryEvent(anchorNanos + 250_000_000L, "hitsplat", mapOf("tick", 11, "target", "player", "amount", 32)));
        writer.anchorFirstFrameNanos(anchorNanos);
        writer.recordEvent(new TelemetryEvent(anchorNanos + 2_000_000_000L, "sound", mapOf("tick", 14, "id", 1234, "area", false)));

        Path out = writer.finish(finalFile, Outcome.KILL, 5.5, false);
        assertEquals(finalFile, out);
        assertTrue(Files.isRegularFile(finalFile));
        assertFalse(Files.exists(tempFile));

        List<String> lines = Files.readAllLines(finalFile, StandardCharsets.UTF_8);
        assertEquals(5, lines.size());

        JsonParser parser = new JsonParser();
        JsonObject header = parser.parse(lines.get(0)).getAsJsonObject();
        assertEquals("header", header.get("type").getAsString());
        assertEquals(1, header.get("schema").getAsInt());
        assertEquals("Maggot King", header.get("encounter").getAsString());
        assertFalse(header.has("rsn"));
        assertFalse(header.has("email"));

        JsonObject preRollEv = parser.parse(lines.get(1)).getAsJsonObject();
        assertEquals("tick", preRollEv.get("type").getAsString());
        assertEquals(-1.5, preRollEv.get("t").getAsDouble(), 0.001);

        JsonObject hitEv = parser.parse(lines.get(2)).getAsJsonObject();
        assertEquals("hitsplat", hitEv.get("type").getAsString());
        assertEquals(0.25, hitEv.get("t").getAsDouble(), 0.001);
        assertEquals(32, hitEv.get("amount").getAsInt());

        JsonObject soundEv = parser.parse(lines.get(3)).getAsJsonObject();
        assertEquals("sound", soundEv.get("type").getAsString());
        assertEquals(2.0, soundEv.get("t").getAsDouble(), 0.001);

        JsonObject footer = parser.parse(lines.get(4)).getAsJsonObject();
        assertEquals("footer", footer.get("type").getAsString());
        assertEquals("kill", footer.get("outcome").getAsString());
        assertEquals(3, footer.get("eventCount").getAsInt());
        assertEquals(0, footer.get("droppedEvents").getAsInt());
    }

    @Test
    public void testDiscardDeletesTempFileAndCreatesNoFinalFile() throws IOException
    {
        Path tempDir = tempFolder.newFolder("discard-temp").toPath();
        Path finalDir = tempFolder.newFolder("discard-final").toPath();
        Path tempFile = tempDir.resolve(".aborted.recording.telemetry.jsonl");
        Path finalFile = finalDir.resolve("aborted_end.telemetry.jsonl");

        BossTelemetrySidecarWriter writer = new BossTelemetrySidecarWriter();
        writer.beginSession(tempFile, "Vardorvis", LocalDateTime.of(2026, 12, 27, 14, 5, 0), 15, 1280, false);
        writer.anchorFirstFrameNanos(1_000_000_000L);
        writer.recordEvent(new TelemetryEvent(1_600_000_000L, "tick", mapOf("tick", 1, "hp", 99)));

        assertTrue(Files.isRegularFile(tempFile));
        Path out = writer.finish(finalFile, Outcome.END, 1.0, true);
        assertNull(out);
        assertFalse(Files.exists(tempFile));
        assertFalse(Files.exists(finalFile));
    }

    @Test
    public void testBoundedPendingAndPreRollEvictionTracksDroppedEvents() throws IOException
    {
        Path tempDir = tempFolder.newFolder("evict-temp").toPath();
        Path finalDir = tempFolder.newFolder("evict-final").toPath();
        Path tempFile = tempDir.resolve(".evict.recording.telemetry.jsonl");
        Path finalFile = finalDir.resolve("evict_death.telemetry.jsonl");

        BossTelemetrySidecarWriter writer = new BossTelemetrySidecarWriter();
        writer.configurePreRoll(10);
        long base = 100_000_000_000L;
        for (int i = 0; i < BossTelemetrySidecarWriter.MAX_PRE_ROLL_EVENTS + 250; i++)
        {
            writer.bufferPreRoll(new TelemetryEvent(base + (i * 1_000_000L), "sound", mapOf("id", i)));
        }

        writer.beginSession(tempFile, "Maggot King", LocalDateTime.of(2026, 12, 27, 14, 10, 0), 15, 1280, true);
        // Add more than MAX_PENDING_EVENTS before anchor (pre-roll holds 1000, cap is 1500)
        for (int i = 0; i < 600; i++)
        {
            writer.recordEvent(new TelemetryEvent(base + 2_000_000_000L + (i * 1_000_000L), "proj", mapOf("id", i)));
        }
        writer.recordDropped();
        writer.anchorFirstFrameNanos(base + 2_000_000_000L);

        Path out = writer.finish(finalFile, Outcome.DEATH, 10.0, false);
        assertEquals(finalFile, out);

        List<String> lines = Files.readAllLines(finalFile, StandardCharsets.UTF_8);
        JsonObject footer = new JsonParser().parse(lines.get(lines.size() - 1)).getAsJsonObject();
        assertEquals(BossTelemetrySidecarWriter.MAX_PENDING_EVENTS, footer.get("eventCount").getAsInt());
        assertEquals(101, footer.get("droppedEvents").getAsInt());
    }

    @Test
    public void testTransferFailurePreservesLocalSidecarWithoutThrowing() throws IOException
    {
        Path tempDir = tempFolder.newFolder("offline-temp").toPath();
        Path blocker = tempFolder.newFile("drive-blocker").toPath();
        Path unreachableFinal = blocker.resolve("Maggot King").resolve("saved_offline.telemetry.jsonl");
        Path tempFile = tempDir.resolve(".saved_offline.recording.telemetry.jsonl");

        BossTelemetrySidecarWriter writer = new BossTelemetrySidecarWriter();
        writer.beginSession(tempFile, "Maggot King", LocalDateTime.of(2026, 12, 27, 14, 15, 0), 15, 1280, false);
        writer.anchorFirstFrameNanos(5_000_000_000L);
        writer.recordEvent(new TelemetryEvent(5_600_000_000L, "tick", mapOf("tick", 5, "hp", 50)));

        Path result = writer.finish(unreachableFinal, Outcome.DEATH, 2.0, false);
        assertNotNull(result);
        assertEquals(tempDir.resolve("saved_offline.telemetry.jsonl"), result);
        assertTrue(Files.isRegularFile(result));
        assertFalse(Files.exists(tempFile));
    }

    private static Map<String, Object> mapOf(Object... kv)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2)
        {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }
}
