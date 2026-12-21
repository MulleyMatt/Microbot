package net.runelite.client.plugins.microbot.truetilelock;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Renders the hovered tile, connecting line, current true tile, and locked
 * destination tile above the scene.
 */
public class TrueTileLockOverlay extends Overlay
{
    private static final float MIN_STROKE_WIDTH = 0.5f;
    private static final float MAX_STROKE_WIDTH = 8.0f;
    private static final float DEFAULT_STROKE_WIDTH = 2.0f;
    private static final double CORNER_BRACKET_ARM_FRACTION = 0.26;
    private static final double DOUBLE_BORDER_INSET_RATIO = 0.16;
    private static final float[] DASH_PATTERN = {8.0f, 6.0f};

    private final Client client;
    private final TrueTileLockPlugin plugin;
    private final TrueTileLockConfig config;

    @Inject
    public TrueTileLockOverlay(Client client, TrueTileLockPlugin plugin, TrueTileLockConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
        setPriority(PRIORITY_MED);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (client == null || client.getVarbitValue(VarbitID.CUTSCENE_STATUS) == 1)
        {
            return null;
        }

        Player player = client.getLocalPlayer();
        if (player == null)
        {
            return null;
        }

        WorldView playerWv = player.getWorldView() != null ? player.getWorldView() : client.getTopLevelWorldView();
        if (playerWv == null)
        {
            return null;
        }

        WorldPoint trueTileWorld = player.getWorldLocation();
        LocalPoint trueTileLocal = trueTileWorld != null ? LocalPoint.fromWorld(playerWv, trueTileWorld) : null;

        LocalPoint lockedDestLocal = null;
        int lockedDestPlane = playerWv.getPlane();
        DestinationLockTracker.LockSnapshot snap = plugin.getTracker().getSnapshot();
        if (snap.isLocked())
        {
            boolean alreadyArrived = trueTileWorld != null
                    && trueTileWorld.equals(snap.getLockedDestination())
                    && playerWv.getId() == snap.getLockedWorldViewId();
            if (!alreadyArrived)
            {
                WorldView destWv = client.getWorldView(snap.getLockedWorldViewId());
                if (destWv == null)
                {
                    destWv = playerWv;
                }
                lockedDestLocal = LocalPoint.fromWorld(destWv, snap.getLockedDestination());
                lockedDestPlane = destWv.getPlane();
            }
        }

        // 1. Hovered tile (bottom)
        if (config.highlightHoveredTile())
        {
            Tile hovered = playerWv.getSelectedSceneTile();
            if (hovered != null)
            {
                renderSimpleTile(
                        graphics,
                        hovered.getLocalLocation(),
                        config.hoveredTileColor(),
                        config.hoveredTileFillColor(),
                        clampStrokeWidth(config.hoveredTileBorderWidth()));
            }
        }

        // 2. Connecting line
        if (config.drawConnectingLine() && trueTileLocal != null && lockedDestLocal != null)
        {
            renderConnectingLine(graphics, trueTileLocal, playerWv.getPlane(), lockedDestLocal, lockedDestPlane);
        }

        // 3. Current true tile
        if (config.highlightTrueTile() && trueTileLocal != null)
        {
            renderSimpleTile(
                    graphics,
                    trueTileLocal,
                    config.trueTileColor(),
                    config.trueTileFillColor(),
                    clampStrokeWidth(config.trueTileBorderWidth()));
        }

        // 4. Locked destination tile (top)
        if (config.highlightDestinationTile() && lockedDestLocal != null)
        {
            renderLockedDestinationTile(graphics, lockedDestLocal);
        }

        return null;
    }

    private void renderSimpleTile(
            Graphics2D graphics,
            LocalPoint localPoint,
            Color borderColor,
            Color fillColor,
            float strokeWidth)
    {
        if (localPoint == null)
        {
            return;
        }
        Polygon poly = Perspective.getCanvasTilePoly(client, localPoint);
        if (poly == null)
        {
            return;
        }
        OverlayUtil.renderPolygon(graphics, poly, borderColor, fillColor, new BasicStroke(strokeWidth));
    }

    private void renderConnectingLine(
            Graphics2D graphics,
            LocalPoint trueTileLocal,
            int trueTilePlane,
            LocalPoint destLocal,
            int destPlane)
    {
        Point from = Perspective.localToCanvas(client, trueTileLocal, trueTilePlane);
        Point to = Perspective.localToCanvas(client, destLocal, destPlane);
        if (from == null || to == null || (from.getX() == to.getX() && from.getY() == to.getY()))
        {
            return;
        }

        float width = clampStrokeWidth(config.lineWidth());
        Stroke originalStroke = graphics.getStroke();
        Color originalColor = graphics.getColor();
        Object originalAa = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        try
        {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(config.lineColor());
            if (config.lineStyle() == ConnectingLineStyle.DASHED)
            {
                graphics.setStroke(new BasicStroke(
                        width,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND,
                        0.0f,
                        DASH_PATTERN,
                        0.0f));
            }
            else
            {
                graphics.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            }
            graphics.drawLine(from.getX(), from.getY(), to.getX(), to.getY());
        }
        finally
        {
            graphics.setStroke(originalStroke);
            graphics.setColor(originalColor);
            if (originalAa != null)
            {
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, originalAa);
            }
        }
    }

    private void renderLockedDestinationTile(Graphics2D graphics, LocalPoint localPoint)
    {
        Polygon poly = Perspective.getCanvasTilePoly(client, localPoint);
        if (poly == null)
        {
            return;
        }

        Color borderColor = config.destinationColor();
        Color fillColor = config.destinationFillColor();
        float strokeWidth = clampStrokeWidth(config.destinationBorderWidth());

        OverlayUtil.renderPolygon(graphics, poly, borderColor, fillColor, new BasicStroke(strokeWidth));

        DestinationLockStyle style = config.destinationLockStyle();
        if (style == DestinationLockStyle.CORNER_BRACKETS)
        {
            List<Line2D.Double> segments = computeCornerBracketSegments(poly, CORNER_BRACKET_ARM_FRACTION);
            if (!segments.isEmpty())
            {
                Stroke originalStroke = graphics.getStroke();
                Color originalColor = graphics.getColor();
                Object originalAa = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
                try
                {
                    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    graphics.setColor(borderColor);
                    graphics.setStroke(new BasicStroke(
                            strokeWidth + 1.2f,
                            BasicStroke.CAP_ROUND,
                            BasicStroke.JOIN_ROUND));
                    for (Line2D.Double seg : segments)
                    {
                        graphics.draw(seg);
                    }
                }
                finally
                {
                    graphics.setStroke(originalStroke);
                    graphics.setColor(originalColor);
                    if (originalAa != null)
                    {
                        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, originalAa);
                    }
                }
            }
        }
        else if (style == DestinationLockStyle.DOUBLE_BORDER)
        {
            Polygon inset = buildInsetPolygon(poly, DOUBLE_BORDER_INSET_RATIO);
            if (inset != null)
            {
                Stroke originalStroke = graphics.getStroke();
                Color originalColor = graphics.getColor();
                try
                {
                    graphics.setColor(borderColor);
                    graphics.setStroke(new BasicStroke(Math.max(1.0f, strokeWidth * 0.75f)));
                    graphics.draw(inset);
                }
                finally
                {
                    graphics.setStroke(originalStroke);
                    graphics.setColor(originalColor);
                }
            }
        }
    }

    static float clampStrokeWidth(double width)
    {
        if (Double.isNaN(width))
        {
            return DEFAULT_STROKE_WIDTH;
        }
        return (float) Math.max(MIN_STROKE_WIDTH, Math.min(MAX_STROKE_WIDTH, width));
    }

    static Polygon buildInsetPolygon(Polygon poly, double insetRatio)
    {
        if (poly == null || poly.npoints < 3)
        {
            return null;
        }
        double ratio = Math.max(0.0, Math.min(0.45, insetRatio));
        double cx = 0.0;
        double cy = 0.0;
        for (int i = 0; i < poly.npoints; i++)
        {
            cx += poly.xpoints[i];
            cy += poly.ypoints[i];
        }
        cx /= poly.npoints;
        cy /= poly.npoints;

        Polygon inset = new Polygon();
        for (int i = 0; i < poly.npoints; i++)
        {
            int nx = (int) Math.round(poly.xpoints[i] + (cx - poly.xpoints[i]) * ratio);
            int ny = (int) Math.round(poly.ypoints[i] + (cy - poly.ypoints[i]) * ratio);
            inset.addPoint(nx, ny);
        }
        return inset;
    }

    static List<Line2D.Double> computeCornerBracketSegments(Polygon poly, double armFraction)
    {
        if (poly == null || poly.npoints < 3)
        {
            return Collections.emptyList();
        }
        double frac = Math.max(0.05, Math.min(0.45, armFraction));
        int n = poly.npoints;
        List<Line2D.Double> segments = new ArrayList<>(n * 2);
        for (int i = 0; i < n; i++)
        {
            double vx = poly.xpoints[i];
            double vy = poly.ypoints[i];

            int prevIdx = (i - 1 + n) % n;
            double px = poly.xpoints[prevIdx];
            double py = poly.ypoints[prevIdx];

            int nextIdx = (i + 1) % n;
            double nx = poly.xpoints[nextIdx];
            double ny = poly.ypoints[nextIdx];

            segments.add(new Line2D.Double(vx, vy, vx + (px - vx) * frac, vy + (py - vy) * frac));
            segments.add(new Line2D.Double(vx, vy, vx + (nx - vx) * frac, vy + (ny - vy) * frac));
        }
        return segments;
    }
}
