package net.runelite.client.plugins.microbot.whisperer.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.whisperer.WhispererArenaSolver;
import net.runelite.client.plugins.microbot.whisperer.WhispererConfig;
import net.runelite.client.plugins.microbot.whisperer.WhispererPhase;
import net.runelite.client.plugins.microbot.whisperer.WhispererPlugin;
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
 * Sinusoidal screen flash alert (ALWAYS_ON_TOP) for urgent Whisperer hazards:
 * 1. 0% Sanity insanity death countdown
 * 2. Melee danger range (triggers double prayer-piercing hit)
 * 3. Unshielded during Screech
 * 4. Bound closer than 10 tiles during post-special chase
 * 5. Standing in Tentacle convergence path
 * 6. Missing required overhead prayer during active combat
 */
public class WhispererFlashOverlay extends Overlay
{
    private final Client client;
    private final WhispererPlugin plugin;
    private final WhispererConfig config;

    @Inject
    public WhispererFlashOverlay(Client client, WhispererPlugin plugin, WhispererConfig config)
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
        if (!config.screenFlashAlerts() || !plugin.isInWhispererArena() || !plugin.isInActiveFight())
        {
            return null;
        }

        Color baseColor = null;
        String bannerText = null;
        Prayer req = plugin.getRequiredOverheadPrayer();

        if (plugin.isInsane())
        {
            baseColor = new Color(255, 25, 25);
            bannerText = "0% SANITY - TELEPORT OUT NOW!";
        }
        else if (plugin.isPlayerInMeleeRange())
        {
            baseColor = new Color(255, 65, 30);
            bannerText = "MELEE RANGE - STEP BACK!";
        }
        else if (plugin.getPhase() == WhispererPhase.SCREECH
                && !plugin.getOrderedPillars().isEmpty()
                && !plugin.isPlayerBehindSafePillar())
        {
            baseColor = new Color(0, 215, 255);
            bannerText = "SCREECH - HIDE BEHIND PILLAR!";
        }
        else if (plugin.getPhase() == WhispererPhase.POST_SPECIAL_BIND
                && plugin.getPlayerBoundTicks() > 0
                && plugin.getDistanceToBoss() < WhispererArenaSolver.BIND_SKIP_MIN_DISTANCE)
        {
            baseColor = new Color(185, 95, 255);
            bannerText = "BOUND - FREEZE WHISPERER!";
        }
        else if (plugin.isPlayerInTentacleDanger())
        {
            baseColor = new Color(255, 130, 20);
            bannerText = "TENTACLES - L-MOVE NOW!";
        }
        else if (req != null && !client.isPrayerActive(req))
        {
            baseColor = new Color(255, 45, 45);
            if (req == Prayer.PROTECT_FROM_MAGIC)
            {
                bannerText = "PRAY MAGIC!";
            }
            else if (req == Prayer.PROTECT_FROM_MISSILES)
            {
                bannerText = "PRAY MISSILES!";
            }
            else
            {
                bannerText = "PRAY MELEE!";
            }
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
