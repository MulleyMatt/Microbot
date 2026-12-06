package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * Full-screen pulsing alert when below the eat HP threshold with no food left while hovering.
 */
public class ArdyKnightFlashOverlay extends Overlay
{
    private static final Color ALERT_BASE_COLOR = new Color(220, 30, 30, 80);

    private final Client client;
    private final ArdyKnightPlugin plugin;
    private final ArdyKnightConfig config;

    @Inject
    public ArdyKnightFlashOverlay(Client client, ArdyKnightPlugin plugin, ArdyKnightConfig config)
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
        if (!config.enableLowFoodFlashAlert() || client == null)
        {
            return null;
        }
        if (!plugin.isHoverActive() || !plugin.isBelowEatThreshold() || plugin.getTotalFoodCount() > 0)
        {
            return null;
        }

        Dimension canvasSize = client.getRealDimensions();
        if (canvasSize == null || canvasSize.width <= 0 || canvasSize.height <= 0)
        {
            return null;
        }

        long now = System.currentTimeMillis();
        double sine = Math.sin(now * (2.0 * Math.PI / 1000.0));
        double factor = 0.25 + 0.75 * ((sine + 1.0) / 2.0);
        int dynamicAlpha = Math.max(10, Math.min(255, (int) Math.round(ALERT_BASE_COLOR.getAlpha() * factor)));

        graphics.setColor(new Color(ALERT_BASE_COLOR.getRed(), ALERT_BASE_COLOR.getGreen(), ALERT_BASE_COLOR.getBlue(), dynamicAlpha));
        graphics.fillRect(0, 0, canvasSize.width, canvasSize.height);
        return null;
    }
}
