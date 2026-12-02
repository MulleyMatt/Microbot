package net.runelite.client.plugins.microbot.leviathan.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.leviathan.LeviathanConfig;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPhase;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPlugin;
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
 * Sinusoidal screen flash alert (ALWAYS_ON_TOP) for urgent Leviathan mechanics:
 * 1. Smoke Blast imminent & unshielded
 * 2. Enrage & outside Abyssal Pathfinder aura
 * 3. Incoming orb (<= 2 ticks) with wrong/inactive overhead prayer
 * 4. Standing on Falling Rock, Lightning, or Tornado danger tile
 * 5. Standing in Melee Bite Ring without Protect from Melee while unstunned
 */
public class LeviathanFlashOverlay extends Overlay
{
    private final Client client;
    private final LeviathanPlugin plugin;
    private final LeviathanConfig config;

    @Inject
    public LeviathanFlashOverlay(Client client, LeviathanPlugin plugin, LeviathanConfig config)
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
        int nextOrbTicks = plugin.getNextOrbImpactTicks();

        if (plugin.getPhase() == LeviathanPhase.SMOKE_BLAST
                && plugin.isSmokeBlastExplosionImminent()
                && !plugin.isPlayerShieldedFromSmokeBlast())
        {
            baseColor = new Color(255, 55, 30);
            bannerText = "SMOKE BLAST - HIDE BEHIND BOULDER!";
        }
        else if (plugin.isEnraged()
                && plugin.getPathfinderNpc() != null
                && !plugin.isPlayerInsidePathfinder())
        {
            baseColor = new Color(0, 210, 255);
            bannerText = "GET INSIDE ABYSSAL PATHFINDER!";
        }
        else if (req != null && nextOrbTicks > 0 && nextOrbTicks <= 2 && !client.isPrayerActive(req))
        {
            baseColor = colorForPrayer(req);
            bannerText = bannerForPrayer(req);
        }
        else if (plugin.isPlayerInHazardDanger())
        {
            baseColor = new Color(255, 110, 20);
            bannerText = "DANGER TILE - MOVE NOW!";
        }
        else if (plugin.isPlayerInMeleeBiteRange()
                && plugin.getPhase() != LeviathanPhase.STUNNED
                && !client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            baseColor = new Color(255, 145, 0);
            bannerText = "MELEE BITE RANGE - STEP BACK!";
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

    private static Color colorForPrayer(Prayer prayer)
    {
        if (prayer == Prayer.PROTECT_FROM_MISSILES)
        {
            return new Color(0, 220, 110);
        }
        if (prayer == Prayer.PROTECT_FROM_MELEE)
        {
            return new Color(255, 145, 0);
        }
        return new Color(0, 180, 255);
    }

    private static String bannerForPrayer(Prayer prayer)
    {
        if (prayer == Prayer.PROTECT_FROM_MISSILES)
        {
            return "PRAY MISSILES!";
        }
        if (prayer == Prayer.PROTECT_FROM_MELEE)
        {
            return "PRAY MELEE!";
        }
        return "PRAY MAGIC!";
    }
}
