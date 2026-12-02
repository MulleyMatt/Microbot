package net.runelite.client.plugins.microbot.vardorvis.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisOverlayUtils;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisPlugin;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;

/**
 * Widget highlights (ABOVE_WIDGETS):
 * 1. Prayer tab marker for the required overhead prayer during combat.
 * 2. Strangle QTE active blood spore highlights with tick countdown.
 */
public class VardorvisWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int PRAYER_TAB_INDEX = 5;

    private final Client client;
    private final VardorvisPlugin plugin;
    private final VardorvisConfig config;

    @Inject
    public VardorvisWidgetOverlay(Client client, VardorvisPlugin plugin, VardorvisConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.isInVardorvisArena())
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());

        if (config.prayerMarker() && plugin.isInActiveFight())
        {
            int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);
            if (currentTab == PRAYER_TAB_INDEX)
            {
                renderPrayerMarker(graphics);
            }
        }

        if (config.highlightStrangleSpores() && plugin.isStrangleActive())
        {
            renderStrangleSpores(graphics);
        }

        return null;
    }

    private void renderPrayerMarker(Graphics2D graphics)
    {
        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        int componentId = prayerToComponentId(requiredPrayer);
        if (componentId == -1)
        {
            return;
        }

        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden())
        {
            boolean active = client.isPrayerActive(requiredPrayer);
            Color color = active ? Color.GREEN : Color.RED;
            VardorvisOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    private void renderStrangleSpores(Graphics2D graphics)
    {
        Font prevFont = graphics.getFont();
        Stroke prevStroke = graphics.getStroke();
        Color neon = new Color(0, 255, 190);
        int ticks = plugin.getStrangleTicksRemaining();

        for (int widgetId : VardorvisPlugin.STRANGLE_QTE_SPORE_WIDGET_IDS)
        {
            Widget spore = client.getWidget(widgetId);
            if (!VardorvisPlugin.isSporeWidgetActive(spore))
            {
                continue;
            }
            Rectangle bounds = spore.getBounds();
            VardorvisOverlayUtils.renderWidgetPolygon(graphics, spore, neon, true, true);

            graphics.setColor(neon);
            graphics.setStroke(new BasicStroke(3.0f));
            graphics.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);

            String label = ticks > 0 ? "CLICK! (" + ticks + "t)" : "CLICK!";
            graphics.setFont(prevFont.deriveFont(Font.BOLD, 12.0f));
            int tx = bounds.x + 2;
            int ty = Math.max(12, bounds.y - 3);
            graphics.setColor(Color.BLACK);
            graphics.drawString(label, tx + 1, ty + 1);
            graphics.setColor(neon);
            graphics.drawString(label, tx, ty);
        }

        graphics.setStroke(prevStroke);
        graphics.setFont(prevFont);
    }

    public static int prayerToComponentId(Prayer prayer)
    {
        if (prayer == null)
        {
            return -1;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return InterfaceID.Prayerbook.PRAYER13;
            case PROTECT_FROM_MISSILES:
                return InterfaceID.Prayerbook.PRAYER14;
            case PROTECT_FROM_MELEE:
                return InterfaceID.Prayerbook.PRAYER15;
            default:
                return -1;
        }
    }
}
