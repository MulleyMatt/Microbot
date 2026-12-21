package net.runelite.client.plugins.microbot.routepathfinder.overlays;

import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.questhelper.util.worldmap.WorldPointMapper;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderConfig;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Area;
import java.util.List;

/**
 * Renders the drawn path and dashed teleport/transport jump lines on the World Map.
 */
public class RouteWorldMapOverlay extends Overlay
{
    private static final Stroke JUMP_STROKE = new BasicStroke(
            2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{8.0f, 5.0f}, 0);

    private final Client client;
    private final RoutePathfinderPlugin plugin;
    private final RoutePathfinderConfig config;

    @Inject
    public RouteWorldMapOverlay(Client client, RoutePathfinderPlugin plugin, RoutePathfinderConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setPriority(OverlayPriority.LOW);
        setLayer(OverlayLayer.MANUAL);
        drawAfterLayer(InterfaceID.Worldmap.MAP_CONTAINER);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.drawMap())
        {
            return null;
        }
        ActiveRoute route = plugin.getActiveRoute();
        if (route == null || route.getPath().isEmpty())
        {
            return null;
        }
        Widget mapWidget = client.getWidget(InterfaceID.Worldmap.MAP_CONTAINER);
        if (mapWidget == null || mapWidget.isHidden())
        {
            return null;
        }

        Shape previousClip = graphics.getClip();
        Stroke previousStroke = graphics.getStroke();
        try
        {
            Area clipArea = getWorldMapClipArea(mapWidget.getBounds());
            graphics.setClip(clipArea);

            Color pathColor = route.isCalculating() ? config.colourPathCalculating() : config.colourPath();
            Color transportColor = config.colourTransports();
            List<WorldPoint> path = route.getPath();

            for (int i = 0; i < path.size(); i++)
            {
                WorldPoint point = path.get(i);
                WorldPoint mapPoint = WorldPointMapper.getMapWorldPointFromRealWorldPoint(point).getWorldPoint();
                if (i > 0)
                {
                    WorldPoint prev = path.get(i - 1);
                    if (point.distanceTo(prev) > 1)
                    {
                        WorldPoint prevMap = WorldPointMapper.getMapWorldPointFromRealWorldPoint(prev).getWorldPoint();
                        drawJumpLine(graphics, prevMap, mapPoint, transportColor);
                    }
                }
                boolean isOrigin = route.getStepsByOrigin().containsKey(point);
                graphics.setColor(isOrigin ? transportColor : pathColor);
                drawTileOnMap(graphics, mapPoint);
            }
        }
        finally
        {
            graphics.setClip(previousClip);
            graphics.setStroke(previousStroke);
        }

        return null;
    }

    private void drawTileOnMap(Graphics2D graphics, WorldPoint mapPoint)
    {
        Point start = plugin.mapWorldPointToGraphicsPoint(mapPoint);
        Point end = plugin.mapWorldPointToGraphicsPoint(mapPoint.dx(1).dy(-1));
        if (start == null || end == null)
        {
            return;
        }
        int width = Math.max(2, end.getX() - start.getX());
        int height = Math.max(2, end.getY() - start.getY());
        int x = start.getX() - width / 2;
        int y = start.getY() - height / 2;
        graphics.fillRect(x, y, width, height);
    }

    private void drawJumpLine(Graphics2D graphics, WorldPoint fromMap, WorldPoint toMap, Color color)
    {
        Point p1 = plugin.mapWorldPointToGraphicsPoint(fromMap);
        Point p2 = plugin.mapWorldPointToGraphicsPoint(toMap);
        if (p1 == null || p2 == null)
        {
            return;
        }
        graphics.setColor(color);
        graphics.setStroke(JUMP_STROKE);
        graphics.drawLine(p1.getX(), p1.getY(), p2.getX(), p2.getY());
    }

    private Area getWorldMapClipArea(Rectangle baseRectangle)
    {
        Area clipArea = new Area(baseRectangle);
        Widget overview = client.getWidget(InterfaceID.Worldmap.OVERVIEW_CONTAINER);
        if (overview != null && !overview.isHidden())
        {
            clipArea.subtract(new Area(overview.getBounds()));
        }
        Widget surfaceSelector = client.getWidget(InterfaceID.Worldmap.MAPLIST_BOX_GRAPHIC0);
        if (surfaceSelector != null && !surfaceSelector.isHidden())
        {
            clipArea.subtract(new Area(surfaceSelector.getBounds()));
        }
        return clipArea;
    }
}
