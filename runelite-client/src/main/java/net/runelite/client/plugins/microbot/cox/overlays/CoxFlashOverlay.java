package net.runelite.client.plugins.microbot.cox.overlays;

import net.runelite.api.Client;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxPlugin;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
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
 * ALWAYS_ON_TOP sinusoidal pulsing border and urgent banner overlay for CoX / Great Olm alerts.
 */
public class CoxFlashOverlay extends Overlay
{
    private final Client client;
    private final CoxPlugin plugin;
    private final CoxConfig config;

    @Inject
    public CoxFlashOverlay(Client client, CoxPlugin plugin, CoxConfig config)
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
        if (!config.showFlashOverlay() || plugin.getActiveRoom() == null)
        {
            return null;
        }

        CoxRoomSnapshot snap = plugin.getCurrentSnapshot();
        String bannerText = snap.getUrgentAlertText();
        Color baseColor = snap.getUrgentAlertColor();
        if (bannerText == null || bannerText.isEmpty() || baseColor == null)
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
}
