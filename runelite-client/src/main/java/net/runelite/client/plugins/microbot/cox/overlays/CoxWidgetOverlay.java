package net.runelite.client.plugins.microbot.cox.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxPlugin;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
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
 * ABOVE_WIDGETS overlay highlighting required overhead prayers on the Prayer tab,
 * recommended switch gear / consumable slots on the Inventory tab, and the target
 * Arceuus Thrall spell on the Spellbook tab.
 */
public class CoxWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_SIDE_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int SPELLBOOK_TAB_INDEX = 6;

    private final Client client;
    private final CoxPlugin plugin;
    private final CoxConfig config;

    @Inject
    public CoxWidgetOverlay(Client client, CoxPlugin plugin, CoxConfig config)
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
        if (!config.showWidgetOverlay() || plugin.getActiveRoom() == null)
        {
            return null;
        }

        CoxRoomSnapshot snap = plugin.getCurrentSnapshot();
        int currentTab = client.getVarcIntValue(VARCLIENT_SIDE_TAB);

        if (currentTab == PRAYER_TAB_INDEX && snap.getRequiredOverhead() != null)
        {
            renderPrayerTabMarker(graphics, snap.getRequiredOverhead());
        }

        if (currentTab == INVENTORY_TAB_INDEX)
        {
            renderInventoryHighlights(graphics, plugin.getHighlightGearSlots(), plugin.getHighlightConsumableSlot());
        }

        if (currentTab == SPELLBOOK_TAB_INDEX && plugin.getHighlightThrallComponentId() > 0)
        {
            Widget thrallWidget = client.getWidget(plugin.getHighlightThrallComponentId());
            if (thrallWidget != null && !thrallWidget.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, thrallWidget, Color.CYAN, true, false);
            }
        }

        return null;
    }

    private void renderPrayerTabMarker(Graphics2D graphics, Prayer required)
    {
        int componentId = required == Prayer.REDEMPTION
                ? InterfaceID.Prayerbook.PRAYER17
                : HelperOverlayUtils.prayerToComponentId(required);
        if (componentId == -1)
        {
            return;
        }
        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget == null || prayerWidget.isHidden())
        {
            return;
        }
        boolean active = client.isPrayerActive(required);
        HelperOverlayUtils.renderWidgetPolygon(
                graphics,
                prayerWidget,
                active ? Color.GREEN : Color.RED,
                true,
                !active
        );
    }

    private void renderInventoryHighlights(
            Graphics2D graphics,
            Set<Integer> gearSlots,
            int consumableSlot)
    {
        Widget inv = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (inv == null || inv.isHidden())
        {
            return;
        }
        Widget[] children = inv.getDynamicChildren();
        if (children == null)
        {
            return;
        }
        if (gearSlots != null && !gearSlots.isEmpty())
        {
            for (int slot : gearSlots)
            {
                if (slot >= 0 && slot < children.length && children[slot] != null && !children[slot].isHidden())
                {
                    HelperOverlayUtils.renderWidgetPolygon(graphics, children[slot], Color.CYAN, true, false);
                }
            }
        }
        if (consumableSlot >= 0 && consumableSlot < children.length
                && children[consumableSlot] != null && !children[consumableSlot].isHidden())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, children[consumableSlot], Color.ORANGE, true, false);
        }
    }
}
