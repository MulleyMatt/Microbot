package net.runelite.client.plugins.microbot.routepathfinder.overlays;

import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.questhelper.util.worldmap.WorldPointMapper;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute.RouteStep;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderConfig;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderPlugin;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays a hover tooltip when the cursor sits over a tile in the drawn World Map route.
 */
public class RouteWorldMapTooltipOverlay extends Overlay
{
    private static final int TOOLTIP_OFFSET_HEIGHT = 25;
    private static final int TOOLTIP_OFFSET_WIDTH = 15;
    private static final int TOOLTIP_PADDING_HEIGHT = 2;
    private static final int TOOLTIP_PADDING_WIDTH = 4;

    private final Client client;
    private final RoutePathfinderPlugin plugin;
    private final RoutePathfinderConfig config;

    @Inject
    public RouteWorldMapTooltipOverlay(Client client, RoutePathfinderPlugin plugin, RoutePathfinderConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setPriority(OverlayPriority.HIGHEST);
        setLayer(OverlayLayer.MANUAL);
        drawAfterInterface(InterfaceID.WORLDMAP);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.drawMap())
        {
            return null;
        }
        ActiveRoute route = plugin.getActiveRoute();
        if (route == null || route.isCalculating() || route.getPath().isEmpty())
        {
            return null;
        }
        Widget mapWidget = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
        if (mapWidget == null || mapWidget.isHidden())
        {
            return null;
        }

        Point cursorPos = client.getMouseCanvasPosition();
        if (cursorPos == null || !mapWidget.getBounds().contains(cursorPos.getX(), cursorPos.getY()))
        {
            return null;
        }

        List<WorldPoint> path = route.getPath();
        for (int i = 0; i < path.size(); i++)
        {
            WorldPoint realPoint = path.get(i);
            WorldPoint mapPoint = WorldPointMapper.getMapWorldPointFromRealWorldPoint(realPoint).getWorldPoint();
            if (drawTooltipIfHovered(graphics, mapWidget.getBounds(), cursorPos, route, realPoint, mapPoint, i))
            {
                return null;
            }
        }
        return null;
    }

    private boolean drawTooltipIfHovered(
            Graphics2D graphics,
            Rectangle mapBounds,
            Point cursorPos,
            ActiveRoute route,
            WorldPoint realPoint,
            WorldPoint mapPoint,
            int index)
    {
        Point start = plugin.mapWorldPointToGraphicsPoint(mapPoint);
        Point end = plugin.mapWorldPointToGraphicsPoint(mapPoint.dx(1).dy(-1));
        if (start == null || end == null)
        {
            return false;
        }

        int width = Math.max(4, end.getX() - start.getX());
        int height = Math.max(4, end.getY() - start.getY());
        int minX = start.getX() - width / 2;
        int minY = start.getY() - height / 2;
        if (cursorPos.getX() < minX || cursorPos.getX() > minX + width
                || cursorPos.getY() < minY || cursorPos.getY() > minY + height)
        {
            return false;
        }

        int total = route.getPath().size();
        int remaining = total - 1 - index;
        List<String> rows = new ArrayList<>();
        rows.add("Route Pathfinder");
        rows.add("Step " + (index + 1) + " of " + total + " (" + remaining + " left)");

        List<RouteStep> stepsAtOrigin = route.getStepsByOrigin().get(realPoint);
        if (stepsAtOrigin != null)
        {
            for (RouteStep step : stepsAtOrigin)
            {
                rows.add(step.getLabel() + " [" + step.getSource().getLabel() + "]");
            }
        }

        graphics.setFont(FontManager.getRunescapeFont());
        FontMetrics fm = graphics.getFontMetrics();
        int rowHeight = fm.getHeight();
        int maxWidth = 0;
        for (String row : rows)
        {
            maxWidth = Math.max(maxWidth, fm.stringWidth(row));
        }

        int boxWidth = maxWidth + TOOLTIP_PADDING_WIDTH * 2;
        int boxHeight = rowHeight * rows.size() + TOOLTIP_PADDING_HEIGHT * 2;

        int drawX = start.getX() + TOOLTIP_OFFSET_WIDTH;
        int drawY = start.getY() + TOOLTIP_OFFSET_HEIGHT;
        if (drawX + boxWidth > mapBounds.x + mapBounds.width)
        {
            drawX = mapBounds.x + mapBounds.width - boxWidth;
        }
        if (drawY + boxHeight > mapBounds.y + mapBounds.height)
        {
            drawY = start.getY() - boxHeight;
        }

        graphics.setColor(JagexColors.TOOLTIP_BACKGROUND);
        graphics.fillRect(drawX - TOOLTIP_PADDING_WIDTH, drawY - TOOLTIP_PADDING_HEIGHT, boxWidth, boxHeight);
        graphics.setColor(JagexColors.TOOLTIP_BORDER);
        graphics.drawRect(drawX - TOOLTIP_PADDING_WIDTH, drawY - TOOLTIP_PADDING_HEIGHT, boxWidth, boxHeight);

        graphics.setColor(JagexColors.TOOLTIP_TEXT);
        for (int i = 0; i < rows.size(); i++)
        {
            graphics.drawString(rows.get(i), drawX, drawY + (i + 1) * rowHeight - 2);
        }

        return true;
    }
}
