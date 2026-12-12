package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisModifierState;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisWaveHandler;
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
 * Sinusoidal pulsing screen flash alert (ALWAYS_ON_TOP) for urgent hazards:
 * standing on floor dangers, critical Doom stacks, or imminent unprayed heavy hits.
 */
public class FortisFlashOverlay extends Overlay
{
    private final Client client;
    private final FortisColosseumPlugin plugin;
    private final FortisColosseumConfig config;

    @Inject
    public FortisFlashOverlay(
            Client client,
            FortisColosseumPlugin plugin,
            FortisColosseumConfig config)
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
        if (!config.screenFlashAlerts() || !plugin.isInsideColosseum())
        {
            return null;
        }

        FortisWaveHandler.WaveStateSnapshot snap = plugin.getWaveSnapshot();
        Color baseColor = null;
        String bannerText = null;

        FortisModifierState mods = snap.getModifiers();
        if (mods != null && mods.getDoom() > 0 && mods.getDoomStacks() >= mods.getMaxDoomStacks() - 1)
        {
            baseColor = new Color(220, 30, 220);
            bannerText = "CRITICAL DOOM STACKS (" + mods.getDoomStacks() + "/" + mods.getMaxDoomStacks() + ")!";
        }
        else if (snap.isPlayerInHazardDanger())
        {
            baseColor = new Color(255, 80, 20);
            bannerText = "HAZARD TILE - MOVE NOW!";
        }
        else if (snap.isCombatActive()
                && snap.getAnsweringThreat() != null
                && snap.getAnsweringThreat().getWeight() >= 45
                && snap.getRequiredOverhead() != null
                && !client.isPrayerActive(snap.getRequiredOverhead()))
        {
            baseColor = new Color(255, 45, 45);
            bannerText = "PRAY " + prayerLabel(snap.getRequiredOverhead()) + " NOW!";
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
        graphics.setFont(prevFont.deriveFont(Font.BOLD, 20.0f));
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

    private static String prayerLabel(Prayer p)
    {
        if (p == Prayer.PROTECT_FROM_MAGIC) return "MAGIC";
        if (p == Prayer.PROTECT_FROM_MISSILES) return "MISSILES";
        if (p == Prayer.PROTECT_FROM_MELEE) return "MELEE";
        return p.name();
    }
}
