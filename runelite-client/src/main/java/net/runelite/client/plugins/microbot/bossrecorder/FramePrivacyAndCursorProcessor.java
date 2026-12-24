package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Value;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.List;

/**
 * Pure Java2D frame scaling, BGR24 conversion, privacy redaction, and mouse cursor rendering.
 * Runs exclusively on the recorder worker thread.
 */
public final class FramePrivacyAndCursorProcessor
{
    private static final Color MASK_FILL = new Color(14, 15, 19);
    private static final Color MASK_BORDER = new Color(38, 41, 50);
    private static final Color CURSOR_OUTLINE = new Color(20, 20, 24, 230);
    private static final Color CURSOR_FILL = new Color(255, 230, 80, 225);
    private static final long CLICK_RIPPLE_DURATION_MS = 320L;

    @Value
    public static class PrivacyMaskSnapshot
    {
        int canvasWidth;
        int canvasHeight;
        List<Rectangle> maskedRects;
    }

    @Value
    public static class MouseCursorSnapshot
    {
        int canvasX;
        int canvasY;
        int canvasWidth;
        int canvasHeight;
        boolean insideCanvas;
        int lastClickX;
        int lastClickY;
        int lastClickButton;
        long lastClickTimeMs;
    }

    private FramePrivacyAndCursorProcessor()
    {
    }

    /**
     * Computes scaled output dimensions capped at {@code maxWidth} with even width and height
     * required by libx264 {@code yuv420p}.
     */
    public static Dimension computeTargetDimensions(int srcW, int srcH, int maxWidth)
    {
        int safeW = Math.max(2, srcW);
        int safeH = Math.max(2, srcH);
        double scale = (maxWidth > 0 && safeW > maxWidth)
            ? ((double) maxWidth / (double) safeW)
            : 1.0;
        int outW = (int) Math.round(safeW * scale);
        int outH = (int) Math.round(safeH * scale);
        outW = Math.max(2, outW - (outW % 2));
        outH = Math.max(2, outH - (outH % 2));
        return new Dimension(outW, outH);
    }

    public static BufferedImage createBgrBuffer(int width, int height)
    {
        return new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
    }

    public static BufferedImage processFrame(
        Image src,
        BufferedImage reusableBgrTarget,
        PrivacyMaskSnapshot privacy,
        MouseCursorSnapshot cursor,
        long frameTimeMs,
        boolean hidePrivacy,
        boolean drawCursor)
    {
        int outW = reusableBgrTarget.getWidth();
        int outH = reusableBgrTarget.getHeight();

        Graphics2D g = reusableBgrTarget.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(src, 0, 0, outW, outH, null);

            if (hidePrivacy && privacy != null && privacy.getCanvasWidth() > 0 && privacy.getCanvasHeight() > 0
                && privacy.getMaskedRects() != null && !privacy.getMaskedRects().isEmpty())
            {
                applyPrivacyMasks(g, outW, outH, privacy);
            }

            if (drawCursor && cursor != null)
            {
                drawMouseOverlay(g, outW, outH, cursor, frameTimeMs);
            }
        }
        finally
        {
            g.dispose();
        }
        return reusableBgrTarget;
    }

    private static void applyPrivacyMasks(Graphics2D g, int outW, int outH, PrivacyMaskSnapshot privacy)
    {
        double sx = (double) outW / (double) privacy.getCanvasWidth();
        double sy = (double) outH / (double) privacy.getCanvasHeight();
        g.setStroke(new BasicStroke(1f));

        for (Rectangle rect : privacy.getMaskedRects())
        {
            if (rect == null || rect.width <= 0 || rect.height <= 0)
            {
                continue;
            }
            int x1 = clamp((int) Math.floor(rect.x * sx), 0, outW);
            int y1 = clamp((int) Math.floor(rect.y * sy), 0, outH);
            int x2 = clamp((int) Math.ceil((rect.x + rect.width) * sx), 0, outW);
            int y2 = clamp((int) Math.ceil((rect.y + rect.height) * sy), 0, outH);
            int w = x2 - x1;
            int h = y2 - y1;
            if (w <= 0 || h <= 0)
            {
                continue;
            }
            g.setColor(MASK_FILL);
            g.fillRect(x1, y1, w, h);
            g.setColor(MASK_BORDER);
            g.drawRect(x1, y1, Math.max(0, w - 1), Math.max(0, h - 1));
        }
    }

    private static void drawMouseOverlay(
        Graphics2D g,
        int outW,
        int outH,
        MouseCursorSnapshot cursor,
        long frameTimeMs)
    {
        if (cursor.getCanvasWidth() <= 0 || cursor.getCanvasHeight() <= 0)
        {
            return;
        }
        double sx = (double) outW / (double) cursor.getCanvasWidth();
        double sy = (double) outH / (double) cursor.getCanvasHeight();

        // Click ripple
        long ageMs = frameTimeMs - cursor.getLastClickTimeMs();
        if (cursor.getLastClickTimeMs() > 0 && ageMs >= 0 && ageMs <= CLICK_RIPPLE_DURATION_MS)
        {
            double progress = (double) ageMs / (double) CLICK_RIPPLE_DURATION_MS;
            int radius = (int) Math.round(6.0 + progress * 12.0);
            int alpha = clamp((int) Math.round((1.0 - progress) * 210.0), 0, 255);
            int cx = clamp((int) Math.round(cursor.getLastClickX() * sx), 0, outW - 1);
            int cy = clamp((int) Math.round(cursor.getLastClickY() * sy), 0, outH - 1);

            Color rippleColor = cursor.getLastClickButton() == MouseEvent.BUTTON3
                ? new Color(70, 200, 255, alpha)
                : new Color(255, 95, 65, alpha);
            g.setColor(rippleColor);
            g.setStroke(new BasicStroke(2f));
            g.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
        }

        // Cursor marker
        if (cursor.isInsideCanvas())
        {
            int mx = clamp((int) Math.round(cursor.getCanvasX() * sx), 0, outW - 1);
            int my = clamp((int) Math.round(cursor.getCanvasY() * sy), 0, outH - 1);

            g.setColor(CURSOR_OUTLINE);
            g.fillOval(mx - 5, my - 5, 10, 10);
            g.setColor(CURSOR_FILL);
            g.fillOval(mx - 3, my - 3, 7, 7);
        }
    }

    public static byte[] extractBgr24Bytes(BufferedImage bgrTarget)
    {
        return ((DataBufferByte) bgrTarget.getRaster().getDataBuffer()).getData();
    }

    private static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
