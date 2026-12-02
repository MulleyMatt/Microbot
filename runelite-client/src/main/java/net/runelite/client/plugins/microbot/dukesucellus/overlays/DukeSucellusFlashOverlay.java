package net.runelite.client.plugins.microbot.dukesucellus.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusConfig;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPlugin;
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
 * Sinusoidal screen flash alert (ALWAYS_ON_TOP) for urgent Duke Sucellus hazards:
 * 1. Unshielded Freezing Gaze
 * 2. Incoming Magic orb without Protect from Magic
 * 3. Standing on active gas vent, slam, Extremity cone, Ice Fall, Bile pool, or Orb of Darkness
 * 4. Missing required overhead prayer during active combat
 */
public class DukeSucellusFlashOverlay extends Overlay
{
    private final Client client;
    private final DukeSucellusPlugin plugin;
    private final DukeSucellusConfig config;

    @Inject
    public DukeSucellusFlashOverlay(Client client, DukeSucellusPlugin plugin, DukeSucellusConfig config)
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
        if (!config.screenFlashAlerts() || !plugin.isInDukeArena())
        {
            return null;
        }
        if (!plugin.isInActiveFight() && !plugin.isPlayerInHazardDanger())
        {
            return null;
        }

        Color baseColor = null;
        String bannerText = null;

        Prayer req = plugin.getRequiredOverheadPrayer();
        boolean magicOrbIncoming = plugin.getNextMagicImpactTicks() > 0;

        if (plugin.isInActiveFight() && plugin.getGazeTicksRemaining() > 0 && !plugin.isPlayerShieldedFromGaze())
        {
            baseColor = new Color(215, 50, 255);
            bannerText = "FREEZING GAZE! HIDE BEHIND PILLAR! (" + plugin.getGazeTicksRemaining() + "T)";
        }
        else if (plugin.isInActiveFight() && magicOrbIncoming && !client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            baseColor = new Color(75, 195, 255);
            bannerText = "MAGIC ORB - PRAY MAGIC!";
        }
        else if (plugin.isPlayerInHazardDanger())
        {
            baseColor = new Color(255, 80, 20);
            bannerText = "HAZARD TILE - MOVE NOW!";
        }
        else if (plugin.isInActiveFight() && req != null && !client.isPrayerActive(req))
        {
            baseColor = new Color(255, 45, 45);
            bannerText = req == Prayer.PROTECT_FROM_MAGIC
                    ? "TURN ON PROTECT FROM MAGIC!"
                    : "TURN ON PROTECT FROM MELEE!";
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
