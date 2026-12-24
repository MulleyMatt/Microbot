package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Value;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Memory-bounded rolling ring buffer storing JPEG-compressed processed frames
 * so boss recordings capture the opening seconds before combat begins.
 */
public class PreRollFrameBuffer
{
    public static final int DEFAULT_MAX_MEMORY_BYTES = 24 * 1024 * 1024;
    private static final float JPEG_QUALITY = 0.85f;

    @Value
    public static class BufferedFrame
    {
        long timestampNanos;
        byte[] jpegBytes;
        int width;
        int height;
    }

    private final Deque<BufferedFrame> frames = new ArrayDeque<>();
    private final long maxMemoryBytes;
    private long maxDurationNanos;
    private long totalBytes;

    public PreRollFrameBuffer(int maxSeconds)
    {
        this(maxSeconds, DEFAULT_MAX_MEMORY_BYTES);
    }

    public PreRollFrameBuffer(int maxSeconds, long maxMemoryBytes)
    {
        this.maxDurationNanos = Math.max(0L, maxSeconds) * 1_000_000_000L;
        this.maxMemoryBytes = Math.max(1024L, maxMemoryBytes);
    }

    public void setMaxSeconds(int maxSeconds)
    {
        this.maxDurationNanos = Math.max(0L, maxSeconds) * 1_000_000_000L;
        if (this.maxDurationNanos == 0L)
        {
            clear();
        }
    }

    public void add(BufferedImage image, long timestampNanos) throws IOException
    {
        if (maxDurationNanos <= 0L || image == null)
        {
            return;
        }
        byte[] jpeg = encodeJpeg(image);
        addEncoded(jpeg, image.getWidth(), image.getHeight(), timestampNanos);
    }

    void addEncoded(byte[] jpegBytes, int width, int height, long timestampNanos)
    {
        if (maxDurationNanos <= 0L || jpegBytes == null || jpegBytes.length == 0)
        {
            return;
        }
        // Evict everything if image dimensions changed (for example, window resize while waiting).
        BufferedFrame tail = frames.peekLast();
        if (tail != null && (tail.getWidth() != width || tail.getHeight() != height))
        {
            clear();
        }

        frames.addLast(new BufferedFrame(timestampNanos, jpegBytes, width, height));
        totalBytes += jpegBytes.length;
        prune(timestampNanos);
    }

    public List<BufferedFrame> drainAll()
    {
        List<BufferedFrame> result = new ArrayList<>(frames);
        frames.clear();
        totalBytes = 0L;
        return result;
    }

    public void clear()
    {
        frames.clear();
        totalBytes = 0L;
    }

    public int size()
    {
        return frames.size();
    }

    public long getTotalBytes()
    {
        return totalBytes;
    }

    private void prune(long latestTimestampNanos)
    {
        long cutoff = latestTimestampNanos - maxDurationNanos;
        while (!frames.isEmpty())
        {
            BufferedFrame head = frames.peekFirst();
            boolean tooOld = head.getTimestampNanos() < cutoff;
            boolean overMemory = totalBytes > maxMemoryBytes && frames.size() > 1;
            if (!tooOld && !overMemory)
            {
                break;
            }
            frames.removeFirst();
            totalBytes -= head.getJpegBytes().length;
        }
        if (totalBytes < 0L)
        {
            totalBytes = 0L;
        }
    }

    private static byte[] encodeJpeg(BufferedImage image) throws IOException
    {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext())
        {
            ByteArrayOutputStream fallbackOut = new ByteArrayOutputStream(32 * 1024);
            ImageIO.write(image, "jpeg", fallbackOut);
            return fallbackOut.toByteArray();
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream baos = new ByteArrayOutputStream(32 * 1024);
        ImageOutputStream ios = null;
        try
        {
            ios = ImageIO.createImageOutputStream(baos);
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed())
            {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), param);
            ios.flush();
            return baos.toByteArray();
        }
        finally
        {
            if (ios != null)
            {
                try
                {
                    ios.close();
                }
                catch (IOException ignored)
                {
                    // Ignore close error on memory stream.
                }
            }
            writer.dispose();
        }
    }
}
