package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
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
 * Widget overlay highlighting Coin pouches, food when below threshold,
 * unequipped Dodgy necklaces, and the Shadow Veil spellbook icon when ready.
 */
public class ArdyKnightInventoryOverlay extends Overlay
{
    private static final int VARC_ACTIVE_TAB = 171;
    private static final int TAB_INVENTORY = 3;
    private static final int TAB_MAGIC = 6;

    private final Client client;
    private final ArdyKnightPlugin plugin;
    private final ArdyKnightConfig config;

    @Inject
    public ArdyKnightInventoryOverlay(Client client, ArdyKnightPlugin plugin, ArdyKnightConfig config)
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
        if (!config.showInventoryOverlay() || client == null)
        {
            return null;
        }

        int activeTab = client.getVarcIntValue(VARC_ACTIVE_TAB);
        if (activeTab == TAB_INVENTORY)
        {
            renderInventoryHighlights(graphics);
        }
        else if (activeTab == TAB_MAGIC && plugin.isShadowVeilReadyToCast())
        {
            Widget veilWidget = client.getWidget(ArdyKnightDecisionEngine.SHADOW_VEIL_WIDGET_ID);
            if (veilWidget != null && !veilWidget.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, veilWidget, Color.MAGENTA, true, true);
            }
        }

        return null;
    }

    private void renderInventoryHighlights(Graphics2D graphics)
    {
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

        int pouchSlot = plugin.getCoinPouchSlot();
        if (pouchSlot >= 0 && pouchSlot < children.length && plugin.getCoinPouchCount() > 0)
        {
            boolean nearTarget = plugin.getCoinPouchCount() >= Math.max(1, plugin.getNextPouchOpenThreshold());
            Color color = nearTarget ? Color.ORANGE : new Color(255, 215, 0);
            HelperOverlayUtils.renderWidgetPolygon(graphics, children[pouchSlot], color, true, nearTarget);
        }

        int foodSlot = plugin.getFoodSlot();
        if (foodSlot >= 0 && foodSlot < children.length && plugin.isBelowEatThreshold())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, children[foodSlot], Color.RED, true, true);
        }

        int dodgySlot = plugin.getDodgyInventorySlot();
        if (dodgySlot >= 0 && dodgySlot < children.length && !plugin.isWearingDodgyNecklace())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, children[dodgySlot], Color.CYAN, true, true);
        }
    }
}
