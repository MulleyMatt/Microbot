package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.api.Client;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingCombatTracker;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingConfig;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingPlugin;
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
import java.awt.Stroke;

/**
 * Sinusoidal pulsing full-screen flash alerts for Screech Pray-OFF (red),
 * airborne Ur-maggot larvae (cyan), and standing in immediate Carrion/Slam danger (amber).
 */
public class MaggotKingFlashOverlay extends Overlay
{
    private final Client client;
    private final MaggotKingPlugin plugin;
    private final MaggotKingConfig config;

    @Inject
    public MaggotKingFlashOverlay(Client client, MaggotKingPlugin plugin, MaggotKingConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ALWAYS_ON_TOP);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showFlashOverlay() || !plugin.isFightActive())
        {
            return null;
        }

        int tick = plugin.getTotalTicks();
        MaggotKingCombatTracker tracker = plugin.getCombatTracker();
        boolean prayOff = tracker.isPrayOffActive(tick);
        boolean danger = plugin.isPlayerInImmediateDanger();
        boolean airborneLarva = tracker.hasAirborneLarva();
        Color baseColor = null;

        if (prayOff)
        {
            baseColor = new Color(230, 30, 30);
        }
        else if (danger)
        {
            baseColor = new Color(255, 145, 25);
        }
        else if (airborneLarva)
        {
            baseColor = new Color(40, 210, 255);
        }

        if (baseColor == null)
        {
            return null;
        }

        Dimension dims = client.getRealDimensions();
        if (dims == null || dims.width <= 0 || dims.height <= 0)
        {
            return null;
        }

        float pulse = HelperOverlayUtils.getAlphaTime();
        int alpha = 15 + (int) (pulse * 55);
        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha));
        graphics.fillRect(0, 0, dims.width, dims.height);

        // Keep airborne larva cue visible even when red Pray-OFF or amber carrion danger dominates
        if (airborneLarva && (prayOff || danger))
        {
            int borderAlpha = 145 + (int) (pulse * 110);
            Stroke originalStroke = graphics.getStroke();
            try
            {
                graphics.setColor(new Color(40, 225, 255, borderAlpha));
                graphics.setStroke(new BasicStroke(6f));
                graphics.drawRect(3, 3, dims.width - 6, dims.height - 6);
            }
            finally
            {
                graphics.setStroke(originalStroke);
            }
        }

        // Bold top-center banner for active melee slam wind-up or standing on a landed larva
        if (!prayOff)
        {
            if (plugin.isPlayerInSlamDanger() && tracker.isMeleeSlamWindingUp(tick))
            {
                int dodgeTicks = tracker.getMeleeSlamTicksRemaining(tick);
                String banner = dodgeTicks > 0
                        ? "DODGE NOW (" + dodgeTicks + "t)!"
                        : "SLAM HIT (LATE)!";
                renderTopBanner(graphics, dims, banner, new Color(255, 70, 70, 240));
            }
            else if (plugin.isPlayerOnLandedLarva())
            {
                renderTopBanner(graphics, dims, "STEP OFF LARVA!", new Color(255, 110, 40, 240));
            }
        }
        return null;
    }

    private void renderTopBanner(Graphics2D graphics, Dimension dims, String banner, Color borderColor)
    {
        Font originalFont = graphics.getFont();
        Stroke originalStroke = graphics.getStroke();
        try
        {
            Font bannerFont = new Font(Font.SANS_SERIF, Font.BOLD, 18);
            graphics.setFont(bannerFont);
            FontMetrics fm = graphics.getFontMetrics();
            int textWidth = fm.stringWidth(banner);
            int padX = 16;
            int boxW = textWidth + padX * 2;
            int boxH = fm.getHeight() + 10;
            int boxX = (dims.width - boxW) / 2;
            int boxY = 64;
            graphics.setColor(new Color(20, 10, 10, 210));
            graphics.fillRoundRect(boxX, boxY, boxW, boxH, 8, 8);
            graphics.setColor(borderColor);
            graphics.setStroke(new BasicStroke(2.5f));
            graphics.drawRoundRect(boxX, boxY, boxW, boxH, 8, 8);
            graphics.setColor(Color.WHITE);
            graphics.drawString(banner, boxX + padX, boxY + fm.getAscent() + 5);
        }
        finally
        {
            graphics.setFont(originalFont);
            graphics.setStroke(originalStroke);
        }
    }
}
