package net.runelite.client.plugins.microbot.gefliphelper.overlays;

import net.runelite.client.plugins.microbot.gefliphelper.GeFlipCalculator;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipChatboxQuickFill;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipHelperConfig;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipHelperPlugin;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.ActiveGeOfferContext;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.OfferGuidance;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipStatus;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Locale;

/**
 * In-game HUD overlay showing the active GE offer targets, Top N buyable flips,
 * and remembered tracked flip sell prices. Uses cached data only — zero ItemComposition lookups.
 */
public class GeFlipHelperHudOverlay extends OverlayPanel
{
    private static final Color COLOR_TITLE = new Color(255, 204, 51);
    private static final Color COLOR_PROFIT = new Color(36, 209, 126);
    private static final Color COLOR_WARNING = new Color(255, 179, 71);
    private static final Color COLOR_DANGER = new Color(235, 87, 130);
    private static final Color COLOR_BUY = new Color(116, 185, 255);
    private static final Color COLOR_MUTED = new Color(180, 180, 180);

    private final GeFlipHelperPlugin plugin;
    private final GeFlipHelperConfig config;

    @Inject
    public GeFlipHelperHudOverlay(GeFlipHelperPlugin plugin, GeFlipHelperConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }

        ActiveGeOfferContext ctx = plugin.getOfferContext();
        if (config.onlyShowHudAtGe() && !ctx.isAtGrandExchange() && !ctx.isGeOpen())
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(245, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("GE Flip Helper")
                .color(COLOR_TITLE)
                .build());

        FlipsSnapshot snapshot = plugin.getCurrentSnapshot();
        String stackLabel = GeFlipCalculator.formatCashLabel(config.cashStack());
        String ageText = snapshot != null && snapshot.getGeneratedAtEpochSec() > 0
                ? GeFlipCalculator.formatShortAge(snapshot.getGeneratedAtEpochSec(), System.currentTimeMillis() / 1000L) + " ago"
                : "loading";

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Stack: " + stackLabel + " | " + config.fillTime().getDisplayLabel())
                .leftColor(COLOR_MUTED)
                .right(ageText)
                .rightColor(COLOR_MUTED)
                .build());

        if (snapshot != null && snapshot.hasError())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right(snapshot.getErrorMessage())
                    .rightColor(COLOR_DANGER)
                    .build());
        }

        // Active Offer Setup Card
        if (ctx.isOfferSetupOpen() && ctx.getActiveGuidance() != null)
        {
            renderActiveOfferSection(ctx);
        }

        // Top N Buyable Flips
        List<FlipCandidate> picks = plugin.getVisiblePicks();
        if (!picks.isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Top " + picks.size() + " Flips")
                    .leftColor(COLOR_TITLE)
                    .right("B -> S (+Prof)")
                    .rightColor(COLOR_MUTED)
                    .build());

            for (FlipCandidate c : picks)
            {
                String shortName = truncate(c.getName(), 16);
                String qtyText = c.getRecommendedQuantity() > 1
                        ? " (" + GeFlipCalculator.formatAbbreviated(c.getRecommendedQuantity()) + ")"
                        : "";
                String right = "B:" + GeFlipCalculator.formatAbbreviated(c.getBuyPrice())
                        + " S:" + GeFlipCalculator.formatAbbreviated(c.getSellPrice())
                        + " " + GeFlipCalculator.formatSignedGp(c.getTotalProfit());
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("#" + c.getRank() + " " + shortName + qtyText)
                        .leftColor(Color.WHITE)
                        .right(right)
                        .rightColor(COLOR_PROFIT)
                        .build());
            }
        }

        // Tracked Flips Section
        List<TrackedFlipPosition> tracked = plugin.getTrackedFlips();
        if (!tracked.isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Tracked (" + tracked.size() + ")")
                    .leftColor(COLOR_TITLE)
                    .right("Sell Target")
                    .rightColor(COLOR_MUTED)
                    .build());

            for (TrackedFlipPosition pos : tracked)
            {
                String badge;
                Color statusColor;
                if (pos.getStatus() == TrackedFlipStatus.READY_TO_SELL)
                {
                    badge = "SELL";
                    statusColor = COLOR_PROFIT;
                }
                else if (pos.getStatus() == TrackedFlipStatus.SELLING)
                {
                    badge = "LIST";
                    statusColor = COLOR_BUY;
                }
                else
                {
                    badge = "BUY";
                    statusColor = COLOR_WARNING;
                }

                Color rightColor = statusColor;
                if (pos.getLiveSellPrice() != null && pos.getActualAvgBuyPrice() > 0)
                {
                    int liveProfit = GeFlipCalculator.calculateProfit(pos.getLiveSellPrice(), pos.getActualAvgBuyPrice(), pos.getItemId());
                    if (liveProfit <= 0)
                    {
                        rightColor = COLOR_DANGER;
                    }
                    else if (pos.getLiveSellPrice() < pos.getTargetSellPrice())
                    {
                        rightColor = COLOR_WARNING;
                    }
                }

                String left = truncate(pos.getItemName(), 14) + " [" + badge + "]";
                String right = GeFlipCalculator.formatGp(pos.getTargetSellPrice()) + " gp";
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(left)
                        .leftColor(statusColor)
                        .right(right)
                        .rightColor(rightColor)
                        .build());
            }
        }

        return super.render(graphics);
    }

    private void renderActiveOfferSection(ActiveGeOfferContext ctx)
    {
        OfferGuidance g = ctx.getActiveGuidance();
        String mode = ctx.isSellOffer() ? "SELL OFFER" : "BUY OFFER";
        panelComponent.getChildren().add(LineComponent.builder()
                .left(mode + ": " + truncate(g.getItemName(), 15))
                .leftColor(ctx.isSellOffer() ? COLOR_PROFIT : COLOR_BUY)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Target Buy / Sell:")
                .right(GeFlipCalculator.formatGp(g.getTargetBuyPrice())
                        + " / " + GeFlipCalculator.formatGp(g.getTargetSellPrice()))
                .rightColor(Color.WHITE)
                .build());

        if (g.getLiveSellPrice() != null && g.getLiveSellPrice() != g.getTargetSellPrice())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Live Sell Price:")
                    .right(GeFlipCalculator.formatGp(g.getLiveSellPrice()) + " gp")
                    .rightColor(g.isMarginGone() ? COLOR_DANGER : COLOR_WARNING)
                    .build());
        }

        if (!ctx.isSellOffer() && g.getRecommendedQuantity() > 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Qty / Cost:")
                    .right(GeFlipCalculator.formatGp(g.getRecommendedQuantity())
                            + " (" + GeFlipCalculator.formatAbbreviated(g.getTotalCost()) + ")")
                    .rightColor(Color.WHITE)
                    .build());
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Est. Profit / ROI:")
                .right(GeFlipCalculator.formatSignedGp(g.getTotalProfit())
                        + " (" + String.format(Locale.US, "%.1f%%", g.getRoiPercent()) + ")")
                .rightColor(g.isMarginGone() ? COLOR_DANGER : COLOR_PROFIT)
                .build());

        if (config.enableChatboxQuickFill())
        {
            String hotkey = GeFlipChatboxQuickFill.formatHotkey(config.quickFillHotkey());
            String hint = ctx.isQuickFillReady()
                    ? "Press [" + hotkey + "] or click prompt"
                    : "Open Qty or Price box for [" + hotkey + "]";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Quick-Fill:")
                    .right(hint)
                    .rightColor(COLOR_TITLE)
                    .build());
        }
    }

    private static String truncate(String text, int maxLen)
    {
        if (text == null)
        {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 2) + "..";
    }
}
