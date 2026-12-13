package net.runelite.client.plugins.microbot.doom.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.doom.DoomConfig;
import net.runelite.client.plugins.microbot.doom.DoomPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Set;

/**
 * Widget overlay (ABOVE_WIDGETS) highlighting:
 * 1. Required overhead prayer on the Prayer tab.
 * 2. Inventory gear switches for the current Doom phase or targeted larva.
 * 3. Death Charge spell icon when ready on the Arceuus spellbook.
 */
public class DoomWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int MAGIC_TAB_INDEX = 6;
    private static final Color DEATH_CHARGE_COLOR = new Color(170, 95, 255);
    private static final Color GEAR_SWITCH_COLOR = new Color(0, 215, 255);

    private final Client client;
    private final DoomPlugin plugin;
    private final DoomConfig config;

    @Inject
    public DoomWidgetOverlay(Client client, DoomPlugin plugin, DoomConfig config)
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
        if (!config.highlightWidgetIndicators() || !plugin.isInActiveFight())
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());
        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);

        if (currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerMarker(graphics);
        }
        else if (currentTab == INVENTORY_TAB_INDEX)
        {
            renderInventorySwitchHighlights(graphics);
        }
        else if (currentTab == MAGIC_TAB_INDEX && plugin.isDeathChargeReady())
        {
            Widget dcWidget = client.getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE);
            if (dcWidget != null && !dcWidget.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, dcWidget, DEATH_CHARGE_COLOR, true, true);
            }
        }

        return null;
    }

    private void renderPrayerMarker(Graphics2D graphics)
    {
        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        int componentId = HelperOverlayUtils.prayerToComponentId(requiredPrayer);
        if (componentId == -1)
        {
            return;
        }
        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden())
        {
            boolean active = client.isPrayerActive(requiredPrayer);
            Color color = active ? Color.GREEN : Color.RED;
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    private void renderInventorySwitchHighlights(Graphics2D graphics)
    {
        Set<Integer> targetIds = plugin.getDesiredInventorySwitchItemIds();
        if (targetIds.isEmpty())
        {
            return;
        }
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invWidget == null || invWidget.isHidden())
        {
            return;
        }
        Widget[] children = invWidget.getDynamicChildren();
        if (children == null)
        {
            return;
        }
        for (Widget child : children)
        {
            if (child != null && !child.isHidden() && targetIds.contains(child.getItemId()))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, child, GEAR_SWITCH_COLOR, true, true);
            }
        }
    }
}
