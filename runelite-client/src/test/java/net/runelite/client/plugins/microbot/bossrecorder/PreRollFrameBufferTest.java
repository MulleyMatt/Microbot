package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.PreRollFrameBuffer.BufferedFrame;
import org.junit.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PreRollFrameBufferTest
{
    private static final long SEC = 1_000_000_000L;

    @Test
    public void testEvictsFramesOlderThanMaxSecondsAndPreservesOrder()
    {
        PreRollFrameBuffer buffer = new PreRollFrameBuffer(4, 1024 * 1024);

        buffer.addEncoded(new byte[]{1, 1, 1}, 640, 360, 0L);
        buffer.addEncoded(new byte[]{2, 2, 2}, 640, 360, 2L * SEC);
        buffer.addEncoded(new byte[]{3, 3, 3}, 640, 360, 4L * SEC);
        buffer.addEncoded(new byte[]{4, 4, 4}, 640, 360, 5L * SEC);

        // Cutoff at 5s - 4s = 1s, so timestamp 0s is evicted
        assertEquals(3, buffer.size());
        assertEquals(9L, buffer.getTotalBytes());

        List<BufferedFrame> drained = buffer.drainAll();
        assertEquals(0, buffer.size());
        assertEquals(0L, buffer.getTotalBytes());
        assertEquals(3, drained.size());
        assertEquals(2L * SEC, drained.get(0).getTimestampNanos());
        assertEquals(4L * SEC, drained.get(1).getTimestampNanos());
        assertEquals(5L * SEC, drained.get(2).getTimestampNanos());
    }

    @Test
    public void testEnforcesMaxMemoryBytes()
    {
        // Note: constructor clamps maxMemoryBytes to >= 1024 bytes
        PreRollFrameBuffer buffer = new PreRollFrameBuffer(10, 1200L);
        byte[] chunk = new byte[500];

        buffer.addEncoded(chunk, 320, 240, 1L * SEC);
        buffer.addEncoded(chunk, 320, 240, 2L * SEC);
        buffer.addEncoded(chunk, 320, 240, 3L * SEC);

        // 3 * 500 = 1500 > 1200 -> oldest evicted, 2 remain (1000 bytes)
        assertEquals(2, buffer.size());
        assertEquals(1000L, buffer.getTotalBytes());

        List<BufferedFrame> drained = buffer.drainAll();
        assertEquals(2L * SEC, drained.get(0).getTimestampNanos());
        assertEquals(3L * SEC, drained.get(1).getTimestampNanos());
    }

    @Test
    public void testResetsOnDimensionChangeAndFreesOnClearOrZeroSeconds()
    {
        PreRollFrameBuffer buffer = new PreRollFrameBuffer(5, 1024 * 1024);
        buffer.addEncoded(new byte[100], 640, 360, 1L * SEC);
        buffer.addEncoded(new byte[100], 640, 360, 2L * SEC);
        assertEquals(2, buffer.size());
        assertEquals(200L, buffer.getTotalBytes());

        // Dimension change clears prior frames
        buffer.addEncoded(new byte[150], 800, 600, 3L * SEC);
        assertEquals(1, buffer.size());
        assertEquals(150L, buffer.getTotalBytes());

        buffer.clear();
        assertEquals(0, buffer.size());
        assertEquals(0L, buffer.getTotalBytes());

        buffer.addEncoded(new byte[80], 800, 600, 4L * SEC);
        assertEquals(1, buffer.size());
        buffer.setMaxSeconds(0);
        assertEquals(0, buffer.size());
        assertEquals(0L, buffer.getTotalBytes());

        buffer.addEncoded(new byte[80], 800, 600, 5L * SEC);
        assertEquals(0, buffer.size());
    }

    @Test
    public void testAddBufferedImageEncodesValidJpeg() throws IOException
    {
        PreRollFrameBuffer buffer = new PreRollFrameBuffer(5);
        BufferedImage img = new BufferedImage(64, 48, BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(45, 120, 210));
        g.fillRect(0, 0, 64, 48);
        g.dispose();

        buffer.add(img, 1L * SEC);
        assertEquals(1, buffer.size());
        assertTrue(buffer.getTotalBytes() > 0L);

        List<BufferedFrame> frames = buffer.drainAll();
        byte[] jpeg = frames.get(0).getJpegBytes();
        assertTrue(jpeg.length > 2);
        // JPEG SOI marker 0xFF 0xD8
        assertEquals(0xFF, jpeg[0] & 0xFF);
        assertEquals(0xD8, jpeg[1] & 0xFF);
    }
}
