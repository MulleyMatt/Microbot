package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.FfmpegVideoEncoder.FinishResult;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.MouseCursorSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.PrivacyMaskSnapshot;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FfmpegVideoEncoderTest
{
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testEncodeSyntheticFramesProducesValidMp4WithFtypHeader() throws IOException
    {
        Optional<Path> ffmpeg = FfmpegLocator.locateDefault("");
        Assume.assumeTrue("ffmpeg binary not installed on this machine", ffmpeg.isPresent());

        int width = 320;
        int height = 240;
        int fps = 10;
        Path dir = tempFolder.newFolder("mp4-out").toPath();
        Path tempFile = dir.resolve(".clip.recording.mp4");
        Path finalFile = dir.resolve("clip_kill.mp4");

        FfmpegVideoEncoder encoder = new FfmpegVideoEncoder(ffmpeg.get(), width, height, fps, 23, tempFile);
        BufferedImage bgrTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(width, height);
        PrivacyMaskSnapshot privacy = new PrivacyMaskSnapshot(
            width, height, Collections.singletonList(new Rectangle(10, 190, 160, 35)));

        long startNanos = 1_000_000_000L;
        for (int i = 0; i < 10; i++)
        {
            BufferedImage src = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = src.createGraphics();
            g.setColor(new Color(20 + i * 20, 100, 200 - i * 15));
            g.fillRect(0, 0, width, height);
            g.setColor(Color.WHITE);
            g.fillRect(20 + i * 18, 60, 24, 24);
            g.dispose();

            MouseCursorSnapshot cursor = new MouseCursorSnapshot(
                30 + i * 18, 72, width, height, true, 120, 120, MouseEvent.BUTTON1, 1000L);
            FramePrivacyAndCursorProcessor.processFrame(
                src, bgrTarget, privacy, cursor, 1050L, true, true);
            byte[] bgrBytes = FramePrivacyAndCursorProcessor.extractBgr24Bytes(bgrTarget);

            long tsNanos = startNanos + (i * 100_000_000L);
            encoder.writeFrame(bgrBytes, tsNanos);
        }

        FinishResult result = encoder.finish(finalFile, false);
        assertTrue("Expected FFmpeg finish success, error=" + result.getErrorMessage(), result.isSuccess());
        assertFalse(result.isDiscarded());
        assertNotNull(result.getOutputFile());
        assertTrue(Files.isRegularFile(finalFile));
        assertFalse(Files.exists(tempFile));

        byte[] content = Files.readAllBytes(finalFile);
        assertTrue("Expected non-empty MP4 output", content.length > 64);
        String boxType = new String(content, 4, 4, StandardCharsets.US_ASCII);
        assertEquals("ftyp", boxType);
    }

    @Test
    public void testDiscardModeDeletesTempFileCleanly() throws IOException
    {
        Optional<Path> ffmpeg = FfmpegLocator.locateDefault("");
        Assume.assumeTrue("ffmpeg binary not installed on this machine", ffmpeg.isPresent());

        int width = 160;
        int height = 120;
        Path dir = tempFolder.newFolder("mp4-discard").toPath();
        Path tempFile = dir.resolve(".discard.recording.mp4");
        Path finalFile = dir.resolve("should_not_exist.mp4");

        FfmpegVideoEncoder encoder = new FfmpegVideoEncoder(ffmpeg.get(), width, height, 10, 23, tempFile);
        byte[] frame = new byte[width * height * 3];
        encoder.writeFrame(frame, 1_000_000_000L);
        encoder.writeFrame(frame, 1_100_000_000L);

        FinishResult result = encoder.finish(finalFile, true);
        assertTrue(result.isSuccess());
        assertTrue(result.isDiscarded());
        assertNull(result.getOutputFile());
        assertFalse(Files.exists(tempFile));
        assertFalse(Files.exists(finalFile));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testWriteFrameRejectsWrongBufferLength() throws IOException
    {
        Optional<Path> ffmpeg = FfmpegLocator.locateDefault("");
        Assume.assumeTrue("ffmpeg binary not installed on this machine", ffmpeg.isPresent());

        Path tempFile = tempFolder.newFolder("mp4-badlen").toPath().resolve(".bad.recording.mp4");
        FfmpegVideoEncoder encoder = new FfmpegVideoEncoder(ffmpeg.get(), 160, 120, 10, 23, tempFile);
        try
        {
            encoder.writeFrame(new byte[10], 1_000_000_000L);
        }
        finally
        {
            encoder.finish(null, true);
        }
    }

    @Test
    public void testEncodeFromLocalTempToSeparateTargetDirTransfersAndDeletesTemp() throws IOException
    {
        Optional<Path> ffmpeg = FfmpegLocator.locateDefault("");
        Assume.assumeTrue("ffmpeg binary not installed on this machine", ffmpeg.isPresent());

        int width = 160;
        int height = 120;
        Path localTemp = tempFolder.newFolder("local-temp").toPath();
        Path targetDir = tempFolder.newFolder("drive-target").toPath().resolve("Maggot King");
        Path tempFile = localTemp.resolve(".fight.recording.mp4");
        Path finalFile = targetDir.resolve("fight_kill.mp4");

        FfmpegVideoEncoder encoder = new FfmpegVideoEncoder(ffmpeg.get(), width, height, 10, 23, tempFile);
        byte[] frame = new byte[width * height * 3];
        encoder.writeFrame(frame, 1_000_000_000L);
        encoder.writeFrame(frame, 1_100_000_000L);

        FinishResult result = encoder.finish(finalFile, false);
        assertTrue("Expected transfer success, error=" + result.getErrorMessage(), result.isSuccess());
        assertEquals(finalFile, result.getOutputFile());
        assertTrue(Files.isRegularFile(finalFile));
        assertFalse(Files.exists(tempFile));

        byte[] content = Files.readAllBytes(finalFile);
        assertEquals("ftyp", new String(content, 4, 4, StandardCharsets.US_ASCII));
    }

    @Test
    public void testTransferAndLocalPreservationOnDestinationFailure() throws IOException
    {
        Path srcDir = tempFolder.newFolder("transfer-src").toPath();
        Path dstDir = tempFolder.newFolder("transfer-dst").toPath();
        Path src = srcDir.resolve("sample.recording.mp4");
        Path dst = dstDir.resolve("sample.mp4");
        byte[] payload = "sample-mp4-bytes".getBytes(StandardCharsets.UTF_8);
        Files.write(src, payload);

        FfmpegVideoEncoder.transferToFinalDestination(src, dst);
        assertFalse(Files.exists(src));
        assertEquals(payload.length, Files.size(dst));

        Optional<Path> ffmpeg = FfmpegLocator.locateDefault("");
        Assume.assumeTrue("ffmpeg binary not installed on this machine", ffmpeg.isPresent());

        // Block target directory creation by placing a regular file where the parent directory would be.
        Path blocker = tempFolder.newFile("drive-offline-blocker").toPath();
        Path unreachableFinal = blocker.resolve("Maggot King").resolve("saved_offline.mp4");
        Path localTempDir = tempFolder.newFolder("offline-local-temp").toPath();
        Path tempFile = localTempDir.resolve(".saved_offline.recording.mp4");

        FfmpegVideoEncoder encoder = new FfmpegVideoEncoder(ffmpeg.get(), 160, 120, 10, 23, tempFile);
        byte[] frame = new byte[160 * 120 * 3];
        encoder.writeFrame(frame, 1_000_000_000L);
        encoder.writeFrame(frame, 1_100_000_000L);

        FinishResult result = encoder.finish(unreachableFinal, false);
        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getErrorMessage().contains("saved_offline.mp4"));
        Path preservedLocal = localTempDir.resolve("saved_offline.mp4");
        assertTrue("Expected preserved local MP4 at " + preservedLocal, Files.isRegularFile(preservedLocal));
        assertFalse(Files.exists(tempFile));
    }
}
