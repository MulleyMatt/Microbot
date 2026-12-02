package net.runelite.client.plugins.microbot.dukesucellus.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusConfig;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPhase;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * Widget highlights (ABOVE_WIDGETS):
 * 1. Prayer tab marker for the required overhead prayer during active combat.
 * 2. Inventory highlights during guided Prep steps (Pestle, unground mushrooms, Arder-musca poison).
 */
public class DukeSucellusWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;

    private final Client client;
    private final DukeSucellusPlugin plugin;
    private final DukeSucellusConfig config;

    @Inject
    public DukeSucellusWidgetOverlay(Client client, DukeSucellusPlugin plugin, DukeSucellusConfig config)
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
        if (!plugin.isInDukeArena())
        {
            return null;
        }

        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);
        if (config.prayerMarker() && plugin.isInActiveFight() && currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerMarker(graphics);
        }

        if (config.highlightPrepGuide() && !plugin.isInActiveFight() && currentTab == INVENTORY_TAB_INDEX)
        {
            renderPrepInventoryHighlights(graphics);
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
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    private void renderPrepInventoryHighlights(Graphics2D graphics)
    {
        DukeSucellusPhase.PrepStep step = plugin.getPrepStep();
        if (step != DukeSucellusPhase.PrepStep.GRIND_MUSHROOMS && step != DukeSucellusPhase.PrepStep.FEED_DUKE)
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

        for (Widget itemWidget : children)
        {
            if (itemWidget == null || itemWidget.isHidden())
            {
                continue;
            }
            int itemId = itemWidget.getItemId();
            if (step == DukeSucellusPhase.PrepStep.GRIND_MUSHROOMS)
            {
                if (itemId == ItemID.PESTLE_AND_MORTAR
                        || itemId == ItemID.DUKE_SUCELLUS_MUSHROOM_3
                        || itemId == ItemID.DUKE_SUCELLUS_MUSHROOM_1)
                {
                    HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, config.prepTargetColor(), true, true);
                }
            }
            else if (itemId == ItemID.DUKE_SUCELLUS_POTION_1_3)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, Color.GREEN, true, true);
            }
        }
    }

    public static int prayerToComponentId(Prayer prayer)
    {
        return HelperOverlayUtils.prayerToComponentId(prayer);
    }
}
