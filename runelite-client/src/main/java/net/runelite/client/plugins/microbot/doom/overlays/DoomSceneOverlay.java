package net.runelite.client.plugins.microbot.doom.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.plugins.microbot.doom.DoomArenaSolver;
import net.runelite.client.plugins.microbot.doom.DoomConfig;
import net.runelite.client.plugins.microbot.doom.DoomPhase;
import net.runelite.client.plugins.microbot.doom.DoomPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.util.Set;

/**
 * 3D scene overlay (ABOVE_SCENE) for Doom of Mokhaiotl:
 * dynamic safe tiles, falling rock shadows, acid blood pools, car trample path,
 * Wiki Rockblock setup markers, 4-tile Halberd drag ring, color-coded Demonic Larvae,
 * Volatile Earth countdown, and the 3x3 Earthen Shield safe bubble.
 */
public class DoomSceneOverlay extends Overlay
{
    private static final Color SAFE_TILE_COLOR = new Color(40, 235, 110);
    private static final Color ROCK_SHADOW_COLOR = new Color(255, 95, 45);
    private static final Color FIRST_ROCK_SHADOW_COLOR = new Color(90, 230, 255);
    private static final Color ACID_BLOOD_COLOR = new Color(165, 255, 50);
    private static final Color CAR_LANE_COLOR = new Color(255, 50, 50);
    private static final Color EARTHEN_SHIELD_COLOR = new Color(60, 255, 160);
    private static final Color VOLATILE_EARTH_COLOR = new Color(255, 195, 50);
    private static final Color HALBERD_RING_NORMAL = new Color(80, 155, 255, 175);
    private static final Color HALBERD_RING_SHIELD = new Color(60, 210, 80, 195);

    private final Client client;
    private final DoomPlugin plugin;
    private final DoomConfig config;

    @Inject
    public DoomSceneOverlay(Client client, DoomPlugin plugin, DoomConfig config)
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
        if (!plugin.isInDoomArena())
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());

        if (config.showRockblockMarkers() && plugin.getDelveLevel() >= config.rockblockMinDelve())
        {
            renderRockblockMarkers(graphics);
        }

        if (config.showHalberdDragRadius())
        {
            renderHalberdDragRing(graphics);
        }

        if (config.showHazardTiles())
        {
            renderHazardTiles(graphics);
        }

        if (config.showSafeTiles())
        {
            renderSafeTiles(graphics);
        }

        if (config.highlightVolatileEarthAndShield())
        {
            renderVolatileEarthAndShield(graphics);
        }

        if (config.highlightLarvae())
        {
            renderLarvae(graphics);
        }

        renderBossHighlight(graphics);
        return null;
    }

    private void renderRockblockMarkers(Graphics2D graphics)
    {
        int activeRegionId = plugin.getActiveArenaRegionId();
        for (DoomArenaSolver.RockblockMarker marker : DoomArenaSolver.ROCKBLOCK_MARKERS)
        {
            WorldPoint target = DoomArenaSolver.resolveRockblockMarkerPoint(marker, activeRegionId);
            LocalPoint lp = plugin.toInstanceLocalPoint(target);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly == null)
            {
                continue;
            }
            HelperOverlayUtils.renderPolygon(graphics, poly, marker.getColor(), 1, 28);
            if (marker.getLabel() != null && !marker.getLabel().isEmpty())
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, marker.getLabel(), 0);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, marker.getLabel(), marker.getColor(), true);
            }
        }
    }

    private void renderHalberdDragRing(Graphics2D graphics)
    {
        Color ringColor = plugin.getPhase() == DoomPhase.SHIELD ? HALBERD_RING_SHIELD : HALBERD_RING_NORMAL;
        for (WorldPoint wp : plugin.getHalberdSafeDragRingTiles())
        {
            renderTemplateTile(graphics, wp, ringColor, 1, 14, null);
        }
    }

    private void renderHazardTiles(Graphics2D graphics)
    {
        for (WorldPoint wp : plugin.getAcidTiles())
        {
            renderTemplateTile(graphics, wp, ACID_BLOOD_COLOR, 1, 30, null);
        }
        for (WorldPoint wp : plugin.getPreviousRockShadowTiles())
        {
            if (!plugin.getFallingRockTiles().contains(wp))
            {
                renderTemplateTile(graphics, wp, FIRST_ROCK_SHADOW_COLOR, 1, 35, "1st");
            }
        }
        for (WorldPoint wp : plugin.getFallingRockTiles())
        {
            renderTemplateTile(graphics, wp, ROCK_SHADOW_COLOR, 2, 75, "ROCK");
        }
        for (WorldPoint wp : plugin.getCarTrampleLaneTiles())
        {
            renderTemplateTile(graphics, wp, CAR_LANE_COLOR, 2, 55, null);
        }
    }

    private void renderSafeTiles(Graphics2D graphics)
    {
        DoomArenaSolver.SafeTileRecommendation rec = plugin.getSafeTileRecommendation();
        if (rec == null || rec.getSafeTiles().isEmpty())
        {
            return;
        }
        String tag = "STAND IN EARTHEN SHIELD".equals(rec.getGuidance()) ? "SHIELD"
                : "HIDE BEHIND BOULDER".equals(rec.getGuidance()) ? "COVER"
                : "STEP ON 1ST ROCK SHADOWS".equals(rec.getGuidance()) ? "1ST ROCK"
                : rec.getGuidance() != null && rec.getGuidance().startsWith("MELEE PUNISH") ? "PUNISH"
                : rec.getGuidance() != null && rec.getGuidance().startsWith("NO COVER") ? "RUN"
                : "SAFE";

        int index = 0;
        for (WorldPoint wp : rec.getSafeTiles())
        {
            String label = index == 0 ? tag : null;
            renderTemplateTile(graphics, wp, SAFE_TILE_COLOR, index == 0 ? 3 : 2, index == 0 ? 70 : 40, label);
            index++;
        }
    }

    private void renderVolatileEarthAndShield(Graphics2D graphics)
    {
        int countdown = plugin.getShockwaveTicksRemaining();
        for (NPC node : plugin.getVolatileEarthNpcs())
        {
            if (node == null || node.isDead())
            {
                continue;
            }
            Shape hull = node.getConvexHull();
            if (hull != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, hull, VOLATILE_EARTH_COLOR, 2, 35);
            }
            String label = countdown > 0 ? "EARTH " + countdown + "t" : "EARTH";
            Point txtLoc = node.getCanvasTextLocation(graphics, label, node.getLogicalHeight() + 25);
            HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, VOLATILE_EARTH_COLOR, true);
        }

        Set<WorldPoint> shieldTiles = plugin.getEarthenShieldSafeTiles();
        for (WorldPoint wp : shieldTiles)
        {
            renderTemplateTile(graphics, wp, EARTHEN_SHIELD_COLOR, 2, 50, null);
        }
    }

    private void renderLarvae(Graphics2D graphics)
    {
        for (NPC larva : plugin.getLarvaNpcs())
        {
            if (larva == null || larva.isDead())
            {
                continue;
            }
            int id = larva.getId();
            Color color;
            String label;
            if (id == NpcID.DOM_DEMONIC_ENERGY_GIANT_MAGE)
            {
                color = new Color(90, 175, 255);
                label = "GIANT MAGE (4x4!)";
            }
            else if (id == NpcID.DOM_DEMONIC_ENERGY_GIANT_RANGE)
            {
                color = new Color(90, 255, 130);
                label = "GIANT RANGE (4x4!)";
            }
            else if (id == NpcID.DOM_DEMONIC_ENERGY_MAGE)
            {
                color = new Color(90, 175, 255);
                label = "MAGE";
            }
            else if (id == NpcID.DOM_DEMONIC_ENERGY_RANGE)
            {
                color = new Color(90, 255, 130);
                label = "RANGE";
            }
            else if (id == NpcID.DOM_DEMONIC_ENERGY_MELEE)
            {
                color = new Color(255, 95, 95);
                label = "MELEE";
            }
            else
            {
                color = Color.WHITE;
                label = "LARVA";
            }

            Shape hull = larva.getConvexHull();
            if (hull != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, hull, color, 2, 25);
            }
            LocalPoint lp = larva.getLocalLocation();
            if (lp != null)
            {
                Polygon tilePoly = Perspective.getCanvasTilePoly(client, lp);
                HelperOverlayUtils.renderPolygon(graphics, tilePoly, color, 2, 30);
            }
            Point txtLoc = larva.getCanvasTextLocation(graphics, label, larva.getLogicalHeight() + 20);
            HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, color, true);
        }
    }

    private void renderBossHighlight(Graphics2D graphics)
    {
        NPC boss = plugin.getDoomNpc();
        if (boss == null || boss.isDead())
        {
            return;
        }
        DoomPhase phase = plugin.getPhase();
        LocalPoint lp = boss.getLocalLocation();
        if (lp != null)
        {
            int size = plugin.getBossSize();
            Polygon areaPoly = Perspective.getCanvasTileAreaPoly(client, lp, size);
            if (areaPoly != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, areaPoly, phase.getColor(), 2, 12);
            }
        }
        if (phase != DoomPhase.STANDARD && phase != DoomPhase.IDLE)
        {
            Point txtLoc = boss.getCanvasTextLocation(graphics, phase.getDisplayName(), boss.getLogicalHeight() + 30);
            HelperOverlayUtils.renderTextLocation(graphics, txtLoc, phase.getDisplayName(), phase.getColor(), true);
        }
    }

    private void renderTemplateTile(
            Graphics2D graphics,
            WorldPoint templatePoint,
            Color color,
            int stroke,
            int fillAlpha,
            String label)
    {
        LocalPoint lp = plugin.toInstanceLocalPoint(templatePoint);
        if (lp == null)
        {
            return;
        }
        Polygon poly = Perspective.getCanvasTilePoly(client, lp);
        if (poly == null)
        {
            return;
        }
        HelperOverlayUtils.renderPolygon(graphics, poly, color, stroke, fillAlpha);
        if (label != null && !label.isEmpty())
        {
            Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
            HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, color, true);
        }
    }
}
