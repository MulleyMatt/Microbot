package net.runelite.client.plugins.microbot.sailinghelper.overlays;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.sailinghelper.SailingCourierAdvisor;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperConfig;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperPlugin;
import net.runelite.client.plugins.microbot.sailinghelper.SailingRouteStep;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.HashSet;
import java.util.Set;

/**
 * Interface overlay highlighting recommended 2x Retrieval / Courier tasks on the Port Task Board,
 * Sail Trim & Wind Mote controls in the Sailing Sidepanel, and relevant charting/build items in Inventory.
 */
public class SailingWidgetOverlay extends Overlay
{
    private static final Color RETRIEVAL_COLOR = new Color(255, 215, 45);
    private static final Color DELIVERY_COLOR = new Color(75, 215, 255);
    private static final Color TRIM_COLOR = Color.CYAN;
    private static final Color MOTE_COLOR = new Color(235, 85, 255);
    private static final Color INVENTORY_HIGHLIGHT = new Color(80, 240, 150);

    private final Client client;
    private final SailingHelperPlugin plugin;
    private final SailingHelperConfig config;

    @Inject
    public SailingWidgetOverlay(Client client, SailingHelperPlugin plugin, SailingHelperConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (client == null || graphics == null || config == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }

        SailingRouteStep step = plugin.getCurrentAdvice() != null ? plugin.getCurrentAdvice().getStep() : null;

        if (config.showNoticeBoardHighlights())
        {
            renderPortTaskBoardHighlights(graphics, step);
        }

        if (config.showInventoryHighlights())
        {
            renderSidepanelHighlights(graphics);
            renderInventoryHighlights(graphics, step);
        }

        return null;
    }

    private void renderPortTaskBoardHighlights(Graphics2D graphics, SailingRouteStep step)
    {
        Set<PortLocation> recommended = SailingCourierAdvisor.getRecommendedPortsForStep(step);
        if (recommended.isEmpty())
        {
            return;
        }

        Widget board = client.getWidget(InterfaceID.PortTaskBoard.CONTAINER);
        if (board != null && !board.isHidden())
        {
            scanAndHighlightTaskRows(graphics, board, recommended);
        }

        Widget taskInfo = client.getWidget(InterfaceID.PortTaskInfo.WINDOW);
        if (taskInfo != null && !taskInfo.isHidden())
        {
            Widget textWidget = client.getWidget(InterfaceID.PortTaskInfo.TEXT);
            if (textWidget != null && textWidget.getText() != null)
            {
                String clean = Text.removeTags(textWidget.getText());
                SailingCourierAdvisor.BoardEntryPriority priority =
                        SailingCourierAdvisor.classifyNoticeBoardEntry(clean, recommended);
                if (priority == SailingCourierAdvisor.BoardEntryPriority.RETRIEVAL_RECOMMENDED)
                {
                    Widget selectBtn = client.getWidget(InterfaceID.PortTaskInfo.SELECT);
                    HelperOverlayUtils.renderWidgetPolygon(graphics, selectBtn != null ? selectBtn : taskInfo, RETRIEVAL_COLOR, true, true);
                }
                else if (priority == SailingCourierAdvisor.BoardEntryPriority.DELIVERY_RECOMMENDED)
                {
                    Widget selectBtn = client.getWidget(InterfaceID.PortTaskInfo.SELECT);
                    HelperOverlayUtils.renderWidgetPolygon(graphics, selectBtn != null ? selectBtn : taskInfo, DELIVERY_COLOR, true, false);
                }
            }
        }
    }

    private void scanAndHighlightTaskRows(Graphics2D graphics, Widget node, Set<PortLocation> recommended)
    {
        if (node == null || node.isHidden())
        {
            return;
        }
        String rawText = node.getText();
        if (rawText != null && !rawText.isEmpty() && node.getWidth() >= 60 && node.getHeight() >= 18)
        {
            String clean = Text.removeTags(rawText);
            SailingCourierAdvisor.BoardEntryPriority priority =
                    SailingCourierAdvisor.classifyNoticeBoardEntry(clean, recommended);
            if (priority == SailingCourierAdvisor.BoardEntryPriority.RETRIEVAL_RECOMMENDED)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, node, RETRIEVAL_COLOR, true, true);
            }
            else if (priority == SailingCourierAdvisor.BoardEntryPriority.DELIVERY_RECOMMENDED)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, node, DELIVERY_COLOR, true, false);
            }
        }

        highlightChildArray(graphics, node.getDynamicChildren(), recommended);
        highlightChildArray(graphics, node.getStaticChildren(), recommended);
        highlightChildArray(graphics, node.getNestedChildren(), recommended);
    }

    private void highlightChildArray(Graphics2D graphics, Widget[] children, Set<PortLocation> recommended)
    {
        if (children == null)
        {
            return;
        }
        for (Widget child : children)
        {
            scanAndHighlightTaskRows(graphics, child, recommended);
        }
    }

    private void renderSidepanelHighlights(Graphics2D graphics)
    {
        Widget rows = client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        if (rows == null || rows.isHidden() || rows.getDynamicChildren() == null)
        {
            return;
        }
        boolean showTrim = plugin.isNeedsSailTrim() && !config.autoTrimSails();
        boolean showMote = plugin.getCurrentSnapshot() != null
                && plugin.getCurrentSnapshot().getWindCharges() > 0
                && !config.autoReleaseWindMote();

        if (!showTrim && !showMote)
        {
            return;
        }

        for (Widget child : rows.getDynamicChildren())
        {
            if (child == null || child.isHidden())
            {
                continue;
            }
            if (showMote && child.getSpriteId() == SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, child, MOTE_COLOR, true, true);
                continue;
            }
            if (showTrim && child.getActions() != null)
            {
                for (String action : child.getActions())
                {
                    if (action != null && Text.removeTags(action).toLowerCase().contains("trim"))
                    {
                        HelperOverlayUtils.renderWidgetPolygon(graphics, child, TRIM_COLOR, true, true);
                        break;
                    }
                }
            }
        }
    }

    private void renderInventoryHighlights(Graphics2D graphics, SailingRouteStep step)
    {
        if (step == null)
        {
            return;
        }
        Widget inv = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (inv == null || inv.isHidden() || inv.getDynamicChildren() == null)
        {
            return;
        }
        Set<Integer> targetIds = resolveHighlightedItemIds(step);
        if (targetIds.isEmpty())
        {
            return;
        }
        for (Widget item : inv.getDynamicChildren())
        {
            if (item != null && !item.isHidden() && targetIds.contains(item.getItemId()))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, item, INVENTORY_HIGHLIGHT, true, false);
            }
        }
    }

    private Set<Integer> resolveHighlightedItemIds(SailingRouteStep step)
    {
        Set<Integer> ids = new HashSet<>();
        if (step.getPhaseNumber() <= 2)
        {
            ids.add(ItemID.SAILING_CHARTING_SPYGLASS);
            ids.add(ItemID.SAILING_CHARTING_CROWBAR);
            ids.add(ItemID.SAILING_CHARTING_CURRENT_DUCK);
        }
        else if (step == SailingRouteStep.BUILD_WHIRLPOOL_KEG)
        {
            ids.add(ItemID.BARREL_STAND);
            ids.add(ItemID.WHIRLPOOL_SURPRISE);
        }
        else if (step == SailingRouteStep.BUILD_WIND_CATCHER)
        {
            ids.add(ItemID.CAPTURED_WIND_MOTE);
        }
        return ids;
    }
}
