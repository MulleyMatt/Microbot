package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Pipes raw BGR24 frames into an FFmpeg libx264 MP4 subprocess using wall-clock frame pacing,
 * bounded stderr draining, discarded stdout, thread-safe lifecycle locking, and OneDrive-safe
 * move retries.
 */
@Slf4j
public class FfmpegVideoEncoder
{
    private static final int MAX_STDERR_CHARS = 4096;
    private static final long FINISH_TIMEOUT_SECONDS = 15L;
    private static final long STDERR_JOIN_MILLIS = 1000L;
    private static final long[] MOVE_RETRY_DELAYS_MS = {250L, 500L, 1000L, 1500L};

    @Value
    public static class FinishResult
    {
        boolean success;
        boolean discarded;
        Path outputFile;
        long sizeBytes;
        double durationSeconds;
        String errorMessage;
    }

    @Getter
    private final int width;
    @Getter
    private final int height;
    @Getter
    private final int fps;
    @Getter
    private final Path tempFile;

    private final Object lifecycleLock = new Object();
    private final Process process;
    private final OutputStream stdin;
    private final Thread stderrDrainer;
    private final StringBuilder stderrBuffer = new StringBuilder();
    private final Object stderrLock = new Object();

    private boolean hasFirstFrame;
    private long firstFrameNanos;
    private long framesWritten;
    private byte[] lastFrameBytes;
    private boolean finished;

    public FfmpegVideoEncoder(
        Path ffmpegBinary,
        int width,
        int height,
        int fps,
        int crf,
        Path tempFile) throws IOException
    {
        if (tempFile.getParent() != null)
        {
            Files.createDirectories(tempFile.getParent());
        }
        this.width = width;
        this.height = height;
        this.fps = Math.max(1, fps);
        this.tempFile = tempFile;

        List<String> command = Arrays.asList(
            ffmpegBinary.toAbsolutePath().toString(),
            "-y",
            "-hide_banner",
            "-loglevel", "error",
            "-f", "rawvideo",
            "-vcodec", "rawvideo",
            "-pix_fmt", "bgr24",
            "-s", width + "x" + height,
            "-r", String.valueOf(this.fps),
            "-i", "pipe:0",
            "-an",
            "-c:v", "libx264",
            "-preset", "veryfast",
            "-crf", String.valueOf(crf),
            "-pix_fmt", "yuv420p",
            "-movflags", "+faststart",
            tempFile.toAbsolutePath().toString()
        );

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        this.process = pb.start();
        this.stdin = process.getOutputStream();

        InputStream stderr = process.getErrorStream();
        this.stderrDrainer = new Thread(() -> drainStderr(stderr), "boss-recorder-ffmpeg-stderr");
        this.stderrDrainer.setDaemon(true);
        this.stderrDrainer.start();
    }

    public boolean isAlive()
    {
        synchronized (lifecycleLock)
        {
            return !finished && process.isAlive();
        }
    }

    public boolean hasFirstFrame()
    {
        synchronized (lifecycleLock)
        {
            return hasFirstFrame;
        }
    }

    public long getFirstFrameNanos()
    {
        synchronized (lifecycleLock)
        {
            return firstFrameNanos;
        }
    }

    public void writeFrame(byte[] bgr24, long timestampNanos) throws IOException
    {
        synchronized (lifecycleLock)
        {
            if (finished || bgr24 == null)
            {
                return;
            }
            int expectedLength = width * height * 3;
            if (bgr24.length != expectedLength)
            {
                throw new IllegalArgumentException(
                    "Expected BGR24 length " + expectedLength + " but got " + bgr24.length);
            }

            if (!hasFirstFrame)
            {
                hasFirstFrame = true;
                firstFrameNanos = timestampNanos;
                stdin.write(bgr24);
                framesWritten = 1L;
                lastFrameBytes = bgr24.clone();
                return;
            }

            long elapsedNanos = Math.max(0L, timestampNanos - firstFrameNanos);
            long targetFrames = Math.max(
                framesWritten + 1L,
                (long) ((elapsedNanos * (double) fps) / 1_000_000_000.0) + 1L);
            long toWrite = Math.min(targetFrames - framesWritten, (long) fps * 2L);

            // Repeat previous frame for dropped ticks so elapsed time matches real wall-clock speed.
            long duplicates = Math.max(0L, toWrite - 1L);
            for (long i = 0; i < duplicates; i++)
            {
                stdin.write(lastFrameBytes != null ? lastFrameBytes : bgr24);
                framesWritten++;
            }
            stdin.write(bgr24);
            framesWritten++;

            if (lastFrameBytes == null || lastFrameBytes.length != bgr24.length)
            {
                lastFrameBytes = bgr24.clone();
            }
            else
            {
                System.arraycopy(bgr24, 0, lastFrameBytes, 0, bgr24.length);
            }
        }
    }

    public FinishResult finish(Path finalFile, boolean discard)
    {
        double durationSec;
        synchronized (lifecycleLock)
        {
            if (finished)
            {
                return new FinishResult(false, discard, null, 0L, 0.0, "Encoder already finished");
            }
            finished = true;
            durationSec = framesWritten / (double) fps;

            try
            {
                stdin.flush();
            }
            catch (IOException ignored)
            {
                // Process may already have exited.
            }
            try
            {
                stdin.close();
            }
            catch (IOException ignored)
            {
                // Ignore close failure.
            }
        }

        int exitCode = -1;
        boolean timedOut = false;
        try
        {
            boolean exited = process.waitFor(FINISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!exited)
            {
                timedOut = true;
                process.destroy();
                if (!process.waitFor(2L, TimeUnit.SECONDS))
                {
                    process.destroyForcibly();
                }
            }
            else
            {
                exitCode = process.exitValue();
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            if (discard)
            {
                deleteQuietly(tempFile);
            }
            return new FinishResult(false, discard, null, 0L, durationSec,
                "Interrupted waiting for ffmpeg" + (discard ? "" : "; temp file at " + tempFile.toAbsolutePath()));
        }

        try
        {
            stderrDrainer.join(STDERR_JOIN_MILLIS);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }

        String stderrTail = getStderrTail();
        if (discard)
        {
            deleteQuietly(tempFile);
            return new FinishResult(true, true, null, 0L, durationSec, null);
        }

        if (timedOut || exitCode != 0)
        {
            deleteQuietly(tempFile);
            String err = timedOut ? "FFmpeg timed out while finalizing MP4" : stderrTail;
            if (err == null || err.isEmpty())
            {
                err = "FFmpeg exited with code " + exitCode;
            }
            return new FinishResult(false, false, null, 0L, durationSec, err);
        }

        try
        {
            if (!Files.isRegularFile(tempFile) || Files.size(tempFile) == 0L)
            {
                deleteQuietly(tempFile);
                return new FinishResult(false, false, null, 0L, durationSec,
                    stderrTail.isEmpty() ? "FFmpeg produced empty file" : stderrTail);
            }
            if (finalFile.getParent() != null)
            {
                Files.createDirectories(finalFile.getParent());
            }
            transferToFinalDestination(tempFile, finalFile);
            long finalSize = Files.size(finalFile);
            return new FinishResult(true, false, finalFile, finalSize, durationSec, null);
        }
        catch (IOException e)
        {
            // Keep completed MP4 locally with a clean filename if destination (e.g. Google Drive) is unavailable.
            Path preservedPath = preserveLocalRecording(tempFile, finalFile);
            long tempSize = 0L;
            try
            {
                if (Files.isRegularFile(preservedPath))
                {
                    tempSize = Files.size(preservedPath);
                }
            }
            catch (IOException ignored)
            {
                // Ignore stat failure.
            }
            String parentLabel = finalFile.getParent() != null ? finalFile.getParent().toString() : finalFile.toString();
            return new FinishResult(false, false, null, tempSize, durationSec,
                "Could not save to " + parentLabel
                    + " (preserved locally at " + preservedPath.toAbsolutePath() + "): " + e.getMessage());
        }
    }

    static void transferToFinalDestination(Path source, Path target) throws IOException
    {
        boolean sameStore = isSameFileStore(source, target.getParent());
        IOException lastError = null;
        for (int attempt = 0; attempt <= MOVE_RETRY_DELAYS_MS.length; attempt++)
        {
            try
            {
                if (sameStore)
                {
                    try
                    {
                        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    }
                    catch (IOException atomicUnsupported)
                    {
                        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
                else
                {
                    long sourceSize = Files.size(source);
                    Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                    if (!Files.isRegularFile(target) || Files.size(target) != sourceSize)
                    {
                        throw new IOException("Copied file size mismatch for " + target);
                    }
                    try
                    {
                        Files.deleteIfExists(source);
                    }
                    catch (IOException deleteErr)
                    {
                        log.debug("Verified copy succeeded, could not delete temp source {}: {}", source, deleteErr.getMessage());
                    }
                }
                return;
            }
            catch (IOException e)
            {
                lastError = e;
                if (attempt < MOVE_RETRY_DELAYS_MS.length)
                {
                    try
                    {
                        Thread.sleep(MOVE_RETRY_DELAYS_MS[attempt]);
                    }
                    catch (InterruptedException ie)
                    {
                        Thread.currentThread().interrupt();
                        throw e;
                    }
                }
            }
        }
        throw lastError != null ? lastError : new IOException("Failed to transfer recording file");
    }

    private static boolean isSameFileStore(Path source, Path targetParent)
    {
        if (source == null || targetParent == null)
        {
            return false;
        }
        try
        {
            return Files.getFileStore(source).equals(Files.getFileStore(targetParent));
        }
        catch (IOException ignored)
        {
            return false;
        }
    }

    private static Path preserveLocalRecording(Path tempFile, Path finalFile)
    {
        if (tempFile == null || finalFile == null || tempFile.getParent() == null)
        {
            return tempFile;
        }
        String fileName = finalFile.getFileName() != null ? finalFile.getFileName().toString() : "recording.mp4";
        Path candidate = tempFile.getParent().resolve(fileName);
        if (Files.exists(candidate))
        {
            String stem = fileName.endsWith(BossRecorderPaths.FINAL_EXTENSION)
                ? fileName.substring(0, fileName.length() - BossRecorderPaths.FINAL_EXTENSION.length())
                : fileName;
            int suffix = 2;
            while (Files.exists(candidate))
            {
                candidate = tempFile.getParent().resolve(stem + "_" + suffix + BossRecorderPaths.FINAL_EXTENSION);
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

    private void drainStderr(InputStream stream)
    {
        byte[] buf = new byte[512];
        try
        {
            int read;
            while ((read = stream.read(buf)) != -1)
            {
                String chunk = new String(buf, 0, read, StandardCharsets.UTF_8);
                synchronized (stderrLock)
                {
                    stderrBuffer.append(chunk);
                    if (stderrBuffer.length() > MAX_STDERR_CHARS)
                    {
                        stderrBuffer.delete(0, stderrBuffer.length() - MAX_STDERR_CHARS);
                    }
                }
            }
        }
        catch (IOException ignored)
        {
            // Stream closed on process exit.
        }
    }

    private String getStderrTail()
    {
        synchronized (stderrLock)
        {
            return stderrBuffer.toString().trim();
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
            log.debug("Failed to delete temp recording file: {}", path);
        }
    }
}
