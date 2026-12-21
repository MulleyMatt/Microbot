package net.runelite.client.plugins.microbot.routepathfinder.overlays;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute.RouteStep;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathStyle;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderConfig;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderPlugin;
import net.runelite.client.plugins.microbot.routepathfinder.RouteTileCounter;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.util.List;

/**
 * Renders the drawn path, tile counters, transport/teleport labels, and destination marker
 * in the 3D game world. Strictly read-only.
 */
public class RouteSceneOverlay extends Overlay
{
    private static final int TRANSPORT_LABEL_GAP = 3;

    private final Client client;
    private final RoutePathfinderPlugin plugin;
    private final RoutePathfinderConfig config;

    @Inject
    public RouteSceneOverlay(Client client, RoutePathfinderPlugin plugin, RoutePathfinderConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setPriority(OverlayPriority.LOW);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.drawTiles())
        {
            return null;
        }
        ActiveRoute route = plugin.getActiveRoute();
        if (route == null || route.getPath().isEmpty())
        {
            return null;
        }

        List<WorldPoint> path = route.getPath();
        int startIndex = config.hidePassedTiles()
                ? Math.max(0, Math.min(plugin.getProgressIndex(), path.size() - 1))
                : 0;

        RoutePathStyle style = config.pathStyle();
        boolean drawTilePolys = style == RoutePathStyle.TILES || style == RoutePathStyle.TILES_AND_LINES;
        boolean drawLines = style == RoutePathStyle.LINES || style == RoutePathStyle.TILES_AND_LINES;
        Color baseColor = route.isCalculating() ? config.colourPathCalculating() : config.colourPath();
        Color transportColor = config.colourTransports();
        Color targetColor = config.colourTarget();

        int lastIdx = path.size() - 1;
        if (drawLines)
        {
            Stroke originalStroke = graphics.getStroke();
            try
            {
                graphics.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (int i = Math.max(1, startIndex + 1); i < path.size(); i++)
                {
                    WorldPoint prev = path.get(i - 1);
                    WorldPoint curr = path.get(i);
                    if (prev.distanceTo(curr) > 1)
                    {
                        continue;
                    }
                    drawLine(graphics, prev, curr, baseColor);
                }
            }
            finally
            {
                graphics.setStroke(originalStroke);
            }
        }

        for (int i = startIndex; i < path.size(); i++)
        {
            WorldPoint tile = path.get(i);
            boolean isTarget = (i == lastIdx && tile.equals(route.getTarget()));
            List<RouteStep> stepsAtOrigin = route.getStepsByOrigin().get(tile);
            boolean hasTransport = stepsAtOrigin != null && !stepsAtOrigin.isEmpty();

            Color tileColor = isTarget ? targetColor : (hasTransport ? transportColor : baseColor);
            if (drawTilePolys || isTarget || hasTransport)
            {
                drawTile(graphics, tile, tileColor, isTarget ? 2 : 1, isTarget ? 85 : 55);
            }

            if (shouldDrawCounter(i, path.size()))
            {
                drawCounter(graphics, tile, i, path.size());
            }

            if (hasTransport && config.showTransportInfo())
            {
                drawStepLabels(graphics, tile, stepsAtOrigin);
            }

            if (isTarget)
            {
                drawLabel(graphics, tile, "Destination", targetColor, 0);
            }
        }

        return null;
    }

    private void drawTile(Graphics2D graphics, WorldPoint location, Color color, int stroke, int fillAlpha)
    {
        for (WorldPoint point : WorldPoint.toLocalInstance(client, location))
        {
            if (point.getPlane() != client.getPlane())
            {
                continue;
            }
            LocalPoint lp = LocalPoint.fromWorld(client, point);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, poly, color, stroke, fillAlpha);
            }
        }
    }

    private void drawLine(Graphics2D graphics, WorldPoint startLoc, WorldPoint endLoc, Color color)
    {
        if (startLoc.getPlane() != client.getPlane() || endLoc.getPlane() != client.getPlane())
        {
            return;
        }
        LocalPoint lpStart = null;
        for (WorldPoint p : WorldPoint.toLocalInstance(client, startLoc))
        {
            lpStart = LocalPoint.fromWorld(client, p);
            if (lpStart != null)
            {
                break;
            }
        }
        LocalPoint lpEnd = null;
        for (WorldPoint p : WorldPoint.toLocalInstance(client, endLoc))
        {
            lpEnd = LocalPoint.fromWorld(client, p);
            if (lpEnd != null)
            {
                break;
            }
        }
        if (lpStart == null || lpEnd == null)
        {
            return;
        }
        int z = client.getPlane();
        Point p1 = Perspective.localToCanvas(client, lpStart.getX(), lpStart.getY(),
                Perspective.getTileHeight(client, lpStart, z));
        Point p2 = Perspective.localToCanvas(client, lpEnd.getX(), lpEnd.getY(),
                Perspective.getTileHeight(client, lpEnd, z));
        if (p1 != null && p2 != null)
        {
            graphics.setColor(color);
            graphics.draw(new Line2D.Double(p1.getX(), p1.getY(), p2.getX(), p2.getY()));
        }
    }

    private boolean shouldDrawCounter(int index, int size)
    {
        RouteTileCounter mode = config.showTileCounter();
        if (mode == RouteTileCounter.DISABLED)
        {
            return false;
        }
        int step = Math.max(1, config.tileCounterStep());
        if (index == size - 1)
        {
            return step == 1;
        }
        return index % step == 0;
    }

    private void drawCounter(Graphics2D graphics, WorldPoint location, int index, int size)
    {
        int value = config.showTileCounter() == RouteTileCounter.REMAINING
                ? (size - 1 - index)
                : index;
        if (value == 0 && config.tileCounterStep() > 1)
        {
            return;
        }
        String text = Integer.toString(value);
        for (WorldPoint point : WorldPoint.toLocalInstance(client, location))
        {
            if (point.getPlane() != client.getPlane())
            {
                continue;
            }
            LocalPoint lp = LocalPoint.fromWorld(client, point);
            if (lp == null)
            {
                continue;
            }
            Point canvasPoint = Perspective.getCanvasTextLocation(client, graphics, lp, text, 0);
            if (canvasPoint != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, canvasPoint, text, config.colourText(), true);
            }
        }
    }

    private void drawStepLabels(Graphics2D graphics, WorldPoint location, List<RouteStep> steps)
    {
        int yOffset = 0;
        FontMetrics fm = graphics.getFontMetrics();
        int lineHeight = fm.getHeight() + TRANSPORT_LABEL_GAP;
        for (RouteStep step : steps)
        {
            String text = step.getLabel() + " [" + step.getSource().getLabel() + "]";
            drawLabel(graphics, location, text, config.colourText(), yOffset);
            yOffset += lineHeight;
        }
    }

    private void drawLabel(Graphics2D graphics, WorldPoint location, String text, Color color, int extraYOffset)
    {
        for (WorldPoint point : WorldPoint.toLocalInstance(client, location))
        {
            if (point.getPlane() != client.getPlane())
            {
                continue;
            }
            LocalPoint lp = LocalPoint.fromWorld(client, point);
            if (lp == null)
            {
                continue;
            }
            Point p = Perspective.localToCanvas(client, lp, client.getPlane(), 60);
            if (p == null)
            {
                continue;
            }
            FontMetrics fm = graphics.getFontMetrics();
            int x = p.getX() - fm.stringWidth(text) / 2;
            int y = p.getY() - extraYOffset;
            HelperOverlayUtils.renderTextLocation(graphics, new Point(x, y), text, color, true);
        }
    }
}
