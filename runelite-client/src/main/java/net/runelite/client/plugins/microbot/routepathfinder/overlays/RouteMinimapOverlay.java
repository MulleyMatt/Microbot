package net.runelite.client.plugins.microbot.routepathfinder.overlays;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderConfig;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.List;

/**
 * Renders the drawn path on the minimap using rotated tile rectangles clipped to the minimap mask.
 */
public class RouteMinimapOverlay extends Overlay
{
    private final Client client;
    private final RoutePathfinderPlugin plugin;
    private final RoutePathfinderConfig config;

    @Inject
    public RouteMinimapOverlay(Client client, RoutePathfinderPlugin plugin, RoutePathfinderConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setPriority(OverlayPriority.LOW);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.drawMinimap())
        {
            return null;
        }
        ActiveRoute route = plugin.getActiveRoute();
        if (route == null || route.getPath().isEmpty())
        {
            return null;
        }

        Shape minimapClipArea = plugin.getMinimapClipArea();
        if (minimapClipArea == null)
        {
            return null;
        }

        Shape previousClip = graphics.getClip();
        Object previousAA = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        try
        {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            graphics.setClip(minimapClipArea);

            List<WorldPoint> path = route.getPath();
            int startIndex = config.hidePassedTiles()
                    ? Math.max(0, Math.min(plugin.getProgressIndex(), path.size() - 1))
                    : 0;
            Color pathColor = route.isCalculating() ? config.colourPathCalculating() : config.colourPath();
            Color transportColor = config.colourTransports();
            Color targetColor = config.colourTarget();
            int lastIdx = path.size() - 1;

            for (int i = startIndex; i < path.size(); i++)
            {
                WorldPoint point = path.get(i);
                if (point.getPlane() != client.getPlane())
                {
                    continue;
                }
                Color c = (i == lastIdx && point.equals(route.getTarget()))
                        ? targetColor
                        : (route.getStepsByOrigin().containsKey(point) ? transportColor : pathColor);
                drawOnMinimap(graphics, point, c);
            }
        }
        finally
        {
            graphics.setClip(previousClip);
            if (previousAA != null)
            {
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, previousAA);
            }
        }

        return null;
    }

    private void drawOnMinimap(Graphics2D graphics, WorldPoint location, Color color)
    {
        for (WorldPoint point : WorldPoint.toLocalInstance(client, location))
        {
            LocalPoint lp = LocalPoint.fromWorld(client, point);
            if (lp == null)
            {
                continue;
            }
            Point posOnMinimap = Perspective.localToMinimap(client, lp);
            if (posOnMinimap == null)
            {
                continue;
            }
            renderMinimapRect(graphics, posOnMinimap, color);
        }
    }

    private void renderMinimapRect(Graphics2D graphics, Point center, Color color)
    {
        double angle = client.getCameraYawTarget() * Perspective.UNIT;
        double tileSize = Math.max(2.0, client.getMinimapZoom());
        int width = (int) Math.round(tileSize);
        int height = (int) Math.round(tileSize);

        graphics.setColor(color);
        graphics.rotate(angle, center.getX(), center.getY());
        graphics.fillRect(center.getX() - width / 2, center.getY() - height / 2, width, height);
        graphics.rotate(-angle, center.getX(), center.getY());
    }
}
