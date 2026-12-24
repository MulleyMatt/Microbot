package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.MouseCursorSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.FramePrivacyAndCursorProcessor.PrivacyMaskSnapshot;
import org.junit.Test;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FramePrivacyAndCursorProcessorTest
{
    @Test
    public void testComputeTargetDimensionsEvenAndCapped()
    {
        Dimension odd = FramePrivacyAndCursorProcessor.computeTargetDimensions(1365, 767, 2560);
        assertEquals(0, odd.width % 2);
        assertEquals(0, odd.height % 2);
        assertEquals(1364, odd.width);
        assertEquals(766, odd.height);

        Dimension capped = FramePrivacyAndCursorProcessor.computeTargetDimensions(1920, 1080, 1280);
        assertEquals(1280, capped.width);
        assertEquals(720, capped.height);

        Dimension oddCapped = FramePrivacyAndCursorProcessor.computeTargetDimensions(1365, 767, 1001);
        assertTrue(oddCapped.width <= 1001);
        assertEquals(0, oddCapped.width % 2);
        assertEquals(0, oddCapped.height % 2);

        Dimension tiny = FramePrivacyAndCursorProcessor.computeTargetDimensions(1, 1, 1280);
        assertEquals(2, tiny.width);
        assertEquals(2, tiny.height);
    }

    @Test
    public void testBgr24LengthAndChannelOrder()
    {
        int w = 4;
        int h = 4;
        BufferedImage src = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        g.setColor(new Color(200, 80, 10)); // R=200, G=80, B=10
        g.fillRect(0, 0, w, h);
        g.dispose();

        BufferedImage target = FramePrivacyAndCursorProcessor.createBgrBuffer(w, h);
        assertEquals(BufferedImage.TYPE_3BYTE_BGR, target.getType());

        FramePrivacyAndCursorProcessor.processFrame(src, target, null, null, 0L, false, false);
        byte[] bytes = FramePrivacyAndCursorProcessor.extractBgr24Bytes(target);
        assertEquals(w * h * 3, bytes.length);

        for (int i = 0; i < bytes.length; i += 3)
        {
            assertEquals("B channel", 10, bytes[i] & 0xFF);
            assertEquals("G channel", 80, bytes[i + 1] & 0xFF);
            assertEquals("R channel", 200, bytes[i + 2] & 0xFF);
        }
    }

    @Test
    public void testPrivacyRedactionScalesAndLeavesUnmaskedPixelsUntouched()
    {
        int srcW = 1000;
        int srcH = 600;
        int outW = 500;
        int outH = 300;
        Color baseColor = new Color(40, 180, 90);

        BufferedImage src = new BufferedImage(srcW, srcH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        g.setColor(baseColor);
        g.fillRect(0, 0, srcW, srcH);
        g.dispose();

        // Simulate Chatbox.INPUT and a PmChat line in 1000x600 canvas space
        Rectangle chatInput = new Rectangle(20, 500, 400, 40);
        Rectangle pmLine = new Rectangle(20, 40, 300, 30);
        PrivacyMaskSnapshot privacy = new PrivacyMaskSnapshot(srcW, srcH, Arrays.asList(chatInput, pmLine));

        BufferedImage target = FramePrivacyAndCursorProcessor.createBgrBuffer(outW, outH);
        FramePrivacyAndCursorProcessor.processFrame(src, target, privacy, null, 0L, true, false);

        // Scaled centers: chatInput -> (110, 260), pmLine -> (85, 27)
        Color maskedChatPixel = new Color(target.getRGB(110, 260));
        assertEquals(new Color(14, 15, 19), maskedChatPixel);

        Color maskedPmPixel = new Color(target.getRGB(85, 27));
        assertEquals(new Color(14, 15, 19), maskedPmPixel);

        // Unmasked center pixel must remain exact baseColor
        Color untouched = new Color(target.getRGB(400, 150));
        assertEquals(baseColor, untouched);

        // When hidePrivacy=false, masked areas are untouched
        BufferedImage unmaskedTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(outW, outH);
        FramePrivacyAndCursorProcessor.processFrame(
            src, unmaskedTarget, new PrivacyMaskSnapshot(srcW, srcH, Collections.singletonList(chatInput)),
            null, 0L, false, false);
        assertEquals(baseColor, new Color(unmaskedTarget.getRGB(110, 260)));
    }

    @Test
    public void testCursorDotAndClickRipplesModifyScaledRegion()
    {
        int w = 400;
        int h = 300;
        Color bg = new Color(20, 30, 40);
        BufferedImage src = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        g.setColor(bg);
        g.fillRect(0, 0, w, h);
        g.dispose();

        // Left-click ripple at (200, 150) canvas (800x600) -> (100, 75) output
        long clickTime = 1_000L;
        MouseCursorSnapshot leftClick = new MouseCursorSnapshot(
            200, 150, 800, 600, true, 200, 150, MouseEvent.BUTTON1, clickTime);
        BufferedImage leftTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(w, h);
        FramePrivacyAndCursorProcessor.processFrame(src, leftTarget, null, leftClick, clickTime + 50L, false, true);

        // Cursor center should be yellow marker (not background)
        assertFalse(bg.equals(new Color(leftTarget.getRGB(100, 75))));
        // Ripple ring around radius ~8px should differ from background
        assertTrue(hasModifiedPixelInRing(leftTarget, 100, 75, 6, 12, bg));
        // Far pixel untouched
        assertEquals(bg, new Color(leftTarget.getRGB(350, 250)));

        // Right-click ripple should produce different color (cyan-ish: B > R) vs left-click (red-ish: R > B)
        MouseCursorSnapshot rightClick = new MouseCursorSnapshot(
            600, 400, 800, 600, false, 200, 150, MouseEvent.BUTTON3, clickTime);
        BufferedImage rightTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(w, h);
        FramePrivacyAndCursorProcessor.processFrame(src, rightTarget, null, rightClick, clickTime + 50L, false, true);

        Color rightRing = findModifiedPixelInRing(rightTarget, 100, 75, 6, 12, bg);
        assertTrue("Expected right-click ripple pixel", rightRing != null);
        assertTrue("Right-click ripple should be blue-biased", rightRing.getBlue() > rightRing.getRed());

        // Left-click ring without cursor dot overlaps -> red-biased
        MouseCursorSnapshot leftRingOnly = new MouseCursorSnapshot(
            600, 400, 800, 600, false, 200, 150, MouseEvent.BUTTON1, clickTime);
        BufferedImage leftRingTarget = FramePrivacyAndCursorProcessor.createBgrBuffer(w, h);
        FramePrivacyAndCursorProcessor.processFrame(src, leftRingTarget, null, leftRingOnly, clickTime + 50L, false, true);

        Color leftRing = findModifiedPixelInRing(leftRingTarget, 100, 75, 6, 12, bg);
        assertTrue("Expected left-click ripple pixel", leftRing != null);
        assertTrue("Left-click ripple should be red-biased", leftRing.getRed() > leftRing.getBlue());
    }

    private static boolean hasModifiedPixelInRing(
        BufferedImage img, int cx, int cy, int minR, int maxR, Color bg)
    {
        return findModifiedPixelInRing(img, cx, cy, minR, maxR, bg) != null;
    }

    private static Color findModifiedPixelInRing(
        BufferedImage img, int cx, int cy, int minR, int maxR, Color bg)
    {
        for (int dx = minR; dx <= maxR; dx++)
        {
            Color c = new Color(img.getRGB(cx + dx, cy));
            if (!c.equals(bg))
            {
                return c;
            }
        }
        return null;
    }
}
