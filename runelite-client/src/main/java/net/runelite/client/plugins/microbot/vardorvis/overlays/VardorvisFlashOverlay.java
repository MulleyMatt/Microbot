package net.runelite.client.plugins.microbot.vardorvis.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;

/**
 * Sinusoidal screen flash alert (ALWAYS_ON_TOP) for urgent Vardorvis mechanics:
 * 1. Strangle QTE active
 * 2. Head Gaze projectile off-prayer
 * 3. Standing on Spike or Axe danger tile
 * 4. Protect from Melee off during active fight
 */
public class VardorvisFlashOverlay extends Overlay
{
    private final Client client;
    private final VardorvisPlugin plugin;
    private final VardorvisConfig config;

    @Inject
    public VardorvisFlashOverlay(Client client, VardorvisPlugin plugin, VardorvisConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ALWAYS_ON_TOP);
        setPriority(OverlayPriority.HIGHEST);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.screenFlashAlerts() || !plugin.isInActiveFight())
        {
            return null;
        }

        Color baseColor = null;
        String bannerText = null;

        Prayer req = plugin.getRequiredOverheadPrayer();
        boolean headThreat = req == Prayer.PROTECT_FROM_MISSILES || req == Prayer.PROTECT_FROM_MAGIC;

        if (plugin.isStrangleActive() && plugin.getActiveSporeCount() > 0)
        {
            baseColor = new Color(255, 45, 130);
            bannerText = "CLICK ALL SPORES! (" + plugin.getActiveSporeCount() + " LEFT - " + plugin.getStrangleTicksRemaining() + "T)";
        }
        else if (headThreat && !client.isPrayerActive(req))
        {
            baseColor = new Color(0, 220, 120);
            bannerText = req == Prayer.PROTECT_FROM_MAGIC
                    ? "HEAD GAZE - PRAY MAGIC!"
                    : "HEAD GAZE - PRAY MISSILES!";
        }
        else if (plugin.isPlayerInHazardDanger())
        {
            baseColor = new Color(255, 80, 20);
            bannerText = "DANGER TILE - DODGE NOW!";
        }
        else if (req == Prayer.PROTECT_FROM_MELEE && !client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            baseColor = new Color(255, 45, 45);
            bannerText = "TURN ON PROTECT FROM MELEE!";
        }

        if (baseColor == null || bannerText == null)
        {
            return null;
        }

        double pulse = (Math.sin(System.currentTimeMillis() / 130.0) + 1.0) / 2.0;
        int fillAlpha = (int) (18 + pulse * 44);
        int borderAlpha = (int) (125 + pulse * 125);

        Rectangle bounds = graphics.getClipBounds();
        if (bounds == null)
        {
            bounds = new Rectangle(0, 0, client.getCanvasWidth(), client.getCanvasHeight());
        }

        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), fillAlpha));
        graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);

        Stroke prevStroke = graphics.getStroke();
        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), borderAlpha));
        graphics.setStroke(new BasicStroke(5.0f));
        graphics.drawRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4);
        graphics.setStroke(prevStroke);

        Font prevFont = graphics.getFont();
        Font alertFont = prevFont.deriveFont(Font.BOLD, 20.0f);
        graphics.setFont(alertFont);
        FontMetrics fm = graphics.getFontMetrics();
        int textX = bounds.x + (bounds.width - fm.stringWidth(bannerText)) / 2;
        int textY = bounds.y + 52;

        graphics.setColor(Color.BLACK);
        graphics.drawString(bannerText, textX + 2, textY + 2);
        graphics.setColor(Color.WHITE);
        graphics.drawString(bannerText, textX, textY);
        graphics.setFont(prevFont);

        return null;
    }
}
