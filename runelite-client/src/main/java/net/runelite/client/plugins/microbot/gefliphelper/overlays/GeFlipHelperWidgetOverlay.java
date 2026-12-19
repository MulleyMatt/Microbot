package net.runelite.client.plugins.microbot.gefliphelper.overlays;

import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipCalculator;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipHelperConfig;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipHelperPlugin;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.ActiveGeOfferContext;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.OfferGuidance;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipStatus;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Map;

/**
 * Highlights GE offer setup buttons (Quantity, Price, Confirm) and overview slots
 * for tracked flips that are ready to collect or moved away from live prices.
 */
public class GeFlipHelperWidgetOverlay extends Overlay
{
    private static final int SETUP_CHILD_QTY_X = 7;
    private static final int SETUP_CHILD_PRICE_X = 12;

    private static final int[] SLOT_WIDGET_IDS = {
            InterfaceID.GeOffers.INDEX_0,
            InterfaceID.GeOffers.INDEX_1,
            InterfaceID.GeOffers.INDEX_2,
            InterfaceID.GeOffers.INDEX_3,
            InterfaceID.GeOffers.INDEX_4,
            InterfaceID.GeOffers.INDEX_5,
            InterfaceID.GeOffers.INDEX_6,
            InterfaceID.GeOffers.INDEX_7
    };

    private static final Color COLOR_QTY = new Color(80, 210, 255);
    private static final Color COLOR_PRICE = new Color(255, 204, 51);
    private static final Color COLOR_CONFIRM = new Color(36, 209, 126);
    private static final Color COLOR_WARN = new Color(255, 170, 51);

    private final Client client;
    private final GeFlipHelperPlugin plugin;
    private final GeFlipHelperConfig config;

    @Inject
    public GeFlipHelperWidgetOverlay(Client client, GeFlipHelperPlugin plugin, GeFlipHelperConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPosition(OverlayPosition.DYNAMIC);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (client == null || !config.showOfferWidgetHighlights())
        {
            return null;
        }

        ActiveGeOfferContext ctx = plugin.getOfferContext();
        if (!ctx.isGeOpen())
        {
            return null;
        }

        if (ctx.isOfferSetupOpen())
        {
            renderOfferSetupHighlights(graphics, ctx);
        }
        else
        {
            renderOverviewSlotHighlights(graphics);
        }
        return null;
    }

    private void renderOfferSetupHighlights(Graphics2D graphics, ActiveGeOfferContext ctx)
    {
        OfferGuidance g = ctx.getActiveGuidance();
        if (g == null)
        {
            return;
        }
        Widget setup = client.getWidget(InterfaceID.GeOffers.SETUP);
        if (setup == null || setup.isHidden())
        {
            return;
        }

        if (!ctx.isSellOffer())
        {
            boolean qtyMatches = g.getRecommendedQuantity() <= 0 || ctx.getCurrentOfferQuantity() == g.getRecommendedQuantity();
            boolean priceMatches = ctx.getCurrentOfferPrice() == g.getTargetBuyPrice();

            if (!qtyMatches)
            {
                highlightChildWithLabel(graphics, setup.getChild(SETUP_CHILD_QTY_X), COLOR_QTY,
                        "Qty: " + GeFlipCalculator.formatGp(g.getRecommendedQuantity()), false);
            }
            if (!priceMatches)
            {
                highlightChildWithLabel(graphics, setup.getChild(SETUP_CHILD_PRICE_X), COLOR_PRICE,
                        "Buy: " + GeFlipCalculator.formatGp(g.getTargetBuyPrice()), false);
            }
            if (qtyMatches && priceMatches)
            {
                highlightChildWithLabel(graphics, client.getWidget(InterfaceID.GeOffers.SETUP_CONFIRM), COLOR_CONFIRM,
                        "Confirm", true);
            }
        }
        else
        {
            boolean priceMatches = ctx.getCurrentOfferPrice() == g.getTargetSellPrice();
            if (!priceMatches)
            {
                highlightChildWithLabel(graphics, setup.getChild(SETUP_CHILD_PRICE_X), COLOR_PRICE,
                        "Sell: " + GeFlipCalculator.formatGp(g.getTargetSellPrice()), false);
            }
            else
            {
                highlightChildWithLabel(graphics, client.getWidget(InterfaceID.GeOffers.SETUP_CONFIRM), COLOR_CONFIRM,
                        "Confirm", true);
            }
        }
    }

    private void renderOverviewSlotHighlights(Graphics2D graphics)
    {
        Map<Integer, TrackedFlipPosition> bySlot = plugin.getTrackedFlipsBySlot();
        if (bySlot == null || bySlot.isEmpty())
        {
            return;
        }
        for (Map.Entry<Integer, TrackedFlipPosition> entry : bySlot.entrySet())
        {
            int slot = entry.getKey();
            if (slot < 0 || slot >= SLOT_WIDGET_IDS.length)
            {
                continue;
            }
            Widget slotWidget = client.getWidget(SLOT_WIDGET_IDS[slot]);
            if (slotWidget == null || slotWidget.isHidden())
            {
                continue;
            }
            TrackedFlipPosition pos = entry.getValue();
            if (pos.getStatus() == TrackedFlipStatus.READY_TO_SELL)
            {
                highlightChildWithLabel(graphics, slotWidget, COLOR_CONFIRM,
                        "Sell @ " + GeFlipCalculator.formatAbbreviated(pos.getTargetSellPrice()), true);
            }
            else if (pos.getStatus() == TrackedFlipStatus.BUYING
                    && pos.getLiveBuyPrice() != null
                    && pos.getLiveBuyPrice() > pos.getTargetBuyPrice())
            {
                highlightChildWithLabel(graphics, slotWidget, COLOR_WARN,
                        "Move -> " + GeFlipCalculator.formatAbbreviated(pos.getLiveBuyPrice()), false);
            }
            else if (pos.getStatus() == TrackedFlipStatus.SELLING
                    && pos.getLiveSellPrice() != null
                    && pos.getLiveSellPrice() < pos.getTargetSellPrice())
            {
                highlightChildWithLabel(graphics, slotWidget, COLOR_WARN,
                        "Move -> " + GeFlipCalculator.formatAbbreviated(pos.getLiveSellPrice()), false);
            }
        }
    }

    private static void highlightChildWithLabel(
            Graphics2D graphics,
            Widget widget,
            Color color,
            String label,
            boolean flash)
    {
        if (widget == null || widget.isHidden())
        {
            return;
        }
        Rectangle bounds = widget.getBounds();
        if (bounds == null || bounds.isEmpty())
        {
            return;
        }
        HelperOverlayUtils.renderWidgetPolygon(graphics, widget, color, true, flash);
        if (label != null && !label.isEmpty())
        {
            int textWidth = graphics.getFontMetrics().stringWidth(label);
            int textX = bounds.x + Math.max(2, (bounds.width - textWidth) / 2);
            int textY = Math.max(12, bounds.y - 3);
            HelperOverlayUtils.renderTextLocation(graphics, new Point(textX, textY), label, color, true);
        }
    }
}
