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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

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
        Color baseColor = null;

        if (tracker.isPrayOffActive(tick))
        {
            baseColor = new Color(230, 30, 30);
        }
        else if (plugin.isPlayerInImmediateDanger())
        {
            baseColor = new Color(255, 145, 25);
        }
        else if (tracker.hasAirborneLarva())
        {
            baseColor = new Color(40, 210, 255);
        }

        if (baseColor == null)
        {
            return null;
        }

        float pulse = HelperOverlayUtils.getAlphaTime();
        int alpha = 15 + (int) (pulse * 55);
        Dimension dims = client.getRealDimensions();
        if (dims == null || dims.width <= 0 || dims.height <= 0)
        {
            return null;
        }
        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha));
        graphics.fillRect(0, 0, dims.width, dims.height);
        return null;
    }
}
