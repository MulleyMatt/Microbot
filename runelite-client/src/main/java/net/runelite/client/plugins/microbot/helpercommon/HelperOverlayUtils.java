package net.runelite.client.plugins.microbot.helpercommon;

import com.google.common.base.Strings;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.SpriteID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;

/**
 * Shared drawing and prayer-widget mapping utilities for Microbot helper overlays.
 */
public final class HelperOverlayUtils
{
    private HelperOverlayUtils()
    {
    }

    /**
     * Returns a smooth 0.0 -> 1.0 -> 0.0 triangle wave over a 2-second period for flashing widgets.
     */
    public static float getAlphaTime()
    {
        return Math.abs(System.currentTimeMillis() % 2000L - 1000L) / 1000.0f;
    }

    /**
     * Draws a sprite/image at a projected canvas point if non-null.
     */
    public static void renderImageLocation(Graphics2D graphics, Point imgLoc, BufferedImage image)
    {
        if (graphics != null && imgLoc != null && image != null)
        {
            graphics.drawImage(image, imgLoc.getX(), imgLoc.getY(), null);
        }
    }

    /**
     * Draws drop-shadowed or 4-way outlined text at a canvas point.
     */
    public static void renderTextLocation(
            Graphics2D graphics,
            Point txtLoc,
            String text,
            Color color,
            boolean outline)
    {
        if (graphics == null || txtLoc == null || Strings.isNullOrEmpty(text) || color == null)
        {
            return;
        }

        int x = txtLoc.getX();
        int y = txtLoc.getY();
        graphics.setColor(Color.BLACK);

        if (outline)
        {
            graphics.drawString(text, x, y + 1);
            graphics.drawString(text, x, y - 1);
            graphics.drawString(text, x + 1, y);
            graphics.drawString(text, x - 1, y);
        }
        else
        {
            graphics.drawString(text, x + 1, y + 1);
        }

        graphics.setColor(color);
        graphics.drawString(text, x, y);
    }

    /**
     * Overload accepting a dynamic outline supplier for config-driven rendering.
     */
    public static void renderTextLocation(
            Graphics2D graphics,
            Point txtLoc,
            String text,
            Color color,
            Supplier<Boolean> outline)
    {
        boolean useOutline = outline != null && Boolean.TRUE.equals(outline.get());
        renderTextLocation(graphics, txtLoc, text, color, useOutline);
    }

    /**
     * Renders a scene polygon/tile with a crisp border and clamped translucent fill.
     */
    public static void renderPolygon(
            Graphics2D graphics,
            Shape polygon,
            Color color,
            int outlineStroke,
            int fillAlpha)
    {
        if (graphics == null || polygon == null || color == null)
        {
            return;
        }

        Stroke originalStroke = graphics.getStroke();
        try
        {
            graphics.setColor(color);
            graphics.setStroke(new BasicStroke(outlineStroke));
            graphics.draw(polygon);

            int clampedAlpha = Math.max(0, Math.min(255, fillAlpha));
            graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), clampedAlpha));
            graphics.fill(polygon);
        }
        finally
        {
            graphics.setStroke(originalStroke);
        }
    }

    /**
     * Highlights a RuneLite widget's bounds with optional sinusoidal pulsing alpha.
     */
    public static void renderWidgetPolygon(
            Graphics2D graphics,
            Widget widget,
            Color color,
            boolean outlineOnly,
            boolean flash)
    {
        if (graphics == null || widget == null || color == null)
        {
            return;
        }

        Rectangle widgetBounds = widget.getBounds();
        if (widgetBounds == null || widgetBounds.isEmpty())
        {
            return;
        }

        Composite originalComposite = graphics.getComposite();
        Stroke originalStroke = graphics.getStroke();
        try
        {
            if (flash)
            {
                float alpha = Math.max(0.35f, getAlphaTime());
                graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            }

            if (outlineOnly)
            {
                graphics.setColor(color);
                graphics.setStroke(new BasicStroke(2.0f));
                graphics.draw(widgetBounds);
                graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 45));
                graphics.fill(widgetBounds);
            }
            else
            {
                graphics.setColor(color);
                graphics.fill(widgetBounds);
            }
        }
        finally
        {
            graphics.setComposite(originalComposite);
            graphics.setStroke(originalStroke);
        }
    }

    /**
     * Maps overhead protection prayers and Smite to their RuneLite SpriteID.
     */
    public static int prayerToSpriteId(Prayer prayer)
    {
        if (prayer == null)
        {
            return -1;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MELEE:
                return SpriteID.PRAYER_PROTECT_FROM_MELEE;
            case PROTECT_FROM_MISSILES:
                return SpriteID.PRAYER_PROTECT_FROM_MISSILES;
            case PROTECT_FROM_MAGIC:
                return SpriteID.PRAYER_PROTECT_FROM_MAGIC;
            case SMITE:
                return SpriteID.PRAYER_SMITE;
            default:
                return -1;
        }
    }

    /**
     * Maps overhead protection prayers and Smite to their InterfaceID.Prayerbook component ID.
     */
    public static int prayerToComponentId(Prayer prayer)
    {
        if (prayer == null)
        {
            return -1;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return InterfaceID.Prayerbook.PRAYER13;
            case PROTECT_FROM_MISSILES:
                return InterfaceID.Prayerbook.PRAYER14;
            case PROTECT_FROM_MELEE:
                return InterfaceID.Prayerbook.PRAYER15;
            case SMITE:
                return InterfaceID.Prayerbook.PRAYER18;
            default:
                return -1;
        }
    }
}
