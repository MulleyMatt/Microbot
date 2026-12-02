package net.runelite.client.plugins.microbot.createhelper.templates;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Set;

/**
 * Reusable template for ABOVE_WIDGETS overlays:
 * - Highlights needed items or gear switches in InterfaceID.Inventory.ITEMS
 *   (replaces deprecated ComponentID.INVENTORY_CONTAINER).
 * - Optionally renders a Prayer tab marker when the Prayer tab is open (varc 171 == 5).
 * - Can be extended into <Feature>WidgetOverlay to also highlight Spellbook spells or boss QTE widgets.
 */
public class InventoryOverlayTemplate extends Overlay {

    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int PRAYER_TAB_INDEX = 5;

    private final Client client;

    public InventoryOverlayTemplate(Client client) {
        this.client = client;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    public void highlightInventoryItems(Graphics2D graphics, Set<Integer> targetItemIds, Color highlightColor) {
        Widget inventoryWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (inventoryWidget == null || inventoryWidget.isHidden()) {
            return;
        }

        Widget[] items = inventoryWidget.getDynamicChildren();
        if (items == null || items.length == 0) {
            items = inventoryWidget.getChildren();
        }
        if (items == null) {
            return;
        }

        for (Widget item : items) {
            if (item != null && item.getItemId() > 0 && targetItemIds.contains(item.getItemId())) {
                Rectangle bounds = item.getBounds();
                if (bounds != null && !bounds.isEmpty()) {
                    graphics.setColor(highlightColor);
                    graphics.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
                    graphics.setColor(new Color(
                            highlightColor.getRed(),
                            highlightColor.getGreen(),
                            highlightColor.getBlue(),
                            40
                    ));
                    graphics.fillRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
                }
            }
        }
    }

    public void renderPrayerTabMarker(Graphics2D graphics, Prayer requiredPrayer) {
        if (requiredPrayer == null || client.getVarcIntValue(VARCLIENT_INVENTORY_TAB) != PRAYER_TAB_INDEX) {
            return;
        }
        int componentId = HelperOverlayUtils.prayerToComponentId(requiredPrayer);
        if (componentId == -1) {
            return;
        }
        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden()) {
            boolean active = client.isPrayerActive(requiredPrayer);
            Color color = active ? Color.GREEN : Color.RED;
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        return null;
    }
}
