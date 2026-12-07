package net.runelite.client.plugins.microbot.sailinghelper.overlays;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperConfig;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperPlugin;
import net.runelite.client.plugins.microbot.sailinghelper.SailingRouteStep;
import net.runelite.client.plugins.microbot.sailinghelper.SailingSnapshot;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * Restrained full-screen sinusoidal pulse alerts for manual wind gusts and Tempor Tantrum crewmate blocks.
 */
public class SailingFlashOverlay extends Overlay
{
    private static final Color WIND_GUST_COLOR = new Color(0, 215, 255);
    private static final Color CREW_WARNING_COLOR = new Color(255, 165, 35);

    private final Client client;
    private final SailingHelperPlugin plugin;
    private final SailingHelperConfig config;

    @Inject
    public SailingFlashOverlay(Client client, SailingHelperPlugin plugin, SailingHelperConfig config)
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
        if (config == null || !config.enableScreenFlash() || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }

        Color pulseColor = resolvePulseColor();
        if (pulseColor == null)
        {
            return null;
        }

        double wave = (Math.sin(System.currentTimeMillis() / 160.0) + 1.0) * 0.5;
        int alpha = (int) Math.round(wave * 42.0);
        if (alpha <= 0)
        {
            return null;
        }

        graphics.setColor(new Color(pulseColor.getRed(), pulseColor.getGreen(), pulseColor.getBlue(), alpha));
        graphics.fillRect(0, 0, client.getCanvasWidth(), client.getCanvasHeight());
        return null;
    }

    private Color resolvePulseColor()
    {
        SailingSnapshot snap = plugin.getCurrentSnapshot();
        SailingRouteStep step = plugin.getCurrentAdvice() != null ? plugin.getCurrentAdvice().getStep() : null;

        boolean inTemporStep = step == SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH
                || step == SailingRouteStep.TEMPOR_TANTRUM_SHARK
                || step == SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40
                || step == SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN;

        if (inTemporStep && snap != null && snap.getCrewCountOnboard() > 0 && snap.isBoardedBoat())
        {
            return CREW_WARNING_COLOR;
        }

        if (plugin.isNeedsSailTrim() && !config.autoTrimSails())
        {
            return WIND_GUST_COLOR;
        }

        return null;
    }
}
