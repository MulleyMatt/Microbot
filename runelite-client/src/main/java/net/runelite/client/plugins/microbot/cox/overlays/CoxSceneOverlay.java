package net.runelite.client.plugins.microbot.cox.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxPlugin;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;

/**
 * 3D scene overlay rendering Great Olm head-turn markers, 3:0/4:1 cycle tiles,
 * safe dodge tiles, Healing Pools, puzzle cues, danger zones, and NPC highlights.
 */
public class CoxSceneOverlay extends Overlay
{
    private final Client client;
    private final CoxPlugin plugin;
    private final CoxConfig config;

    @Inject
    public CoxSceneOverlay(Client client, CoxPlugin plugin, CoxConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showSceneOverlay() || plugin.getActiveRoom() == null)
        {
            return null;
        }

        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return null;
        }

        CoxRoomSnapshot snap = plugin.getCurrentSnapshot();
        Font prevFont = graphics.getFont();
        graphics.setFont(FontManager.getRunescapeBoldFont());

        for (CoxRoomSnapshot.TileHighlight th : snap.getTileHighlights())
        {
            LocalPoint lp = th.getLocalPoint();
            if (lp == null && th.getWorldPoint() != null)
            {
                lp = LocalPoint.fromWorld(wv, th.getWorldPoint());
            }
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly == null)
            {
                continue;
            }

            int fillAlpha;
            int stroke;
            switch (th.getKind())
            {
                case SAFE:
                case HEAL_POOL:
                    fillAlpha = 60;
                    stroke = 2;
                    break;
                case HEAD_TURN:
                    fillAlpha = 28;
                    stroke = 1;
                    break;
                case DANGER:
                    fillAlpha = 50;
                    stroke = 2;
                    break;
                default:
                    fillAlpha = 40;
                    stroke = 2;
                    break;
            }
            HelperOverlayUtils.renderPolygon(graphics, poly, th.getColor(), stroke, fillAlpha);

            if (th.getLabel() != null && !th.getLabel().isEmpty())
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, th.getLabel(), 0);
                if (txtLoc != null)
                {
                    HelperOverlayUtils.renderTextLocation(graphics, txtLoc, th.getLabel(), th.getColor(), true);
                }
            }
        }

        for (CoxRoomSnapshot.NpcHighlight nh : snap.getNpcHighlights())
        {
            NPC npc = nh.getNpc();
            if (npc == null || npc.isDead())
            {
                continue;
            }
            if (nh.isDrawOutline())
            {
                Shape hull = npc.getConvexHull();
                if (hull != null)
                {
                    HelperOverlayUtils.renderPolygon(graphics, hull, nh.getColor(), 2, 18);
                }
            }
            if (nh.getRadiusTiles() > 0 && npc.getLocalLocation() != null)
            {
                int areaSize = nh.getRadiusTiles() * 2 + 1;
                Polygon areaPoly = Perspective.getCanvasTileAreaPoly(client, npc.getLocalLocation(), areaSize);
                if (areaPoly != null)
                {
                    HelperOverlayUtils.renderPolygon(graphics, areaPoly, nh.getColor(), 2, 25);
                }
            }
            if (nh.getLabel() != null && !nh.getLabel().isEmpty())
            {
                Point txtLoc = npc.getCanvasTextLocation(graphics, nh.getLabel(), npc.getLogicalHeight() + 25);
                if (txtLoc != null)
                {
                    HelperOverlayUtils.renderTextLocation(graphics, txtLoc, nh.getLabel(), nh.getColor(), true);
                }
            }
        }

        graphics.setFont(prevFont);
        return null;
    }
}
