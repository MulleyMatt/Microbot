package net.runelite.client.plugins.microbot.madangel.overlays;

import net.runelite.api.Client;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker;
import net.runelite.client.plugins.microbot.madangel.MadAngelConfig;
import net.runelite.client.plugins.microbot.madangel.MadAngelPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * ALWAYS_ON_TOP sinusoidal screen flash alert restricted to actionable emergencies.
 */
public class MadAngelFlashOverlay extends Overlay
{
    private final Client client;
    private final MadAngelPlugin plugin;
    private final MadAngelConfig config;

    @Inject
    public MadAngelFlashOverlay(Client client, MadAngelPlugin plugin, MadAngelConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setLayer(OverlayLayer.ALWAYS_ON_TOP);
        setPosition(OverlayPosition.DYNAMIC);
        setPriority(OverlayPriority.HIGHEST);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showFlashOverlay() || client == null || !plugin.isFightActive())
        {
            return null;
        }

        Color baseColor = resolveAlertColor();
        if (baseColor == null)
        {
            return null;
        }

        Dimension canvas = client.getRealDimensions();
        if (canvas == null || canvas.width <= 0 || canvas.height <= 0)
        {
            return null;
        }

        double sine = Math.sin(System.currentTimeMillis() * (2.0 * Math.PI / 1000.0));
        double factor = 0.25 + 0.75 * ((sine + 1.0) / 2.0);
        int alpha = Math.max(10, Math.min(255, (int) Math.round(baseColor.getAlpha() * factor)));

        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha));
        graphics.fillRect(0, 0, canvas.width, canvas.height);
        return null;
    }

    private Color resolveAlertColor()
    {
        if (config.warnAutoRetaliateOn() && plugin.isAutoRetaliateOn()
                && plugin.getCombatTracker().getActiveSpecial() == MadAngelCombatTracker.ActiveSpecial.BLAST)
        {
            return new Color(255, 40, 40, 70);
        }
        if (plugin.isMissedBlastUrgent())
        {
            return new Color(255, 195, 35, 65);
        }
        if (plugin.isSmiteManualParryUrgent())
        {
            return new Color(60, 225, 255, 65);
        }
        if (plugin.isLowPrayerAlertActive())
        {
            return new Color(65, 130, 255, 55);
        }
        return null;
    }
}
