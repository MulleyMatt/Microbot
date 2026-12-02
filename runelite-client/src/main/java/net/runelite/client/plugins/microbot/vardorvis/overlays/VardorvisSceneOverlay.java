package net.runelite.client.plugins.microbot.vardorvis.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisArenaSolver;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisOverlayUtils;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.util.List;
import java.util.Map;

/**
 * 3D Scene overlays (ABOVE_SCENE) for Vardorvis:
 * - 12 Wiki cardinal edge & pillar axe-skip markers
 * - Swinging Axe true tiles & predicted trajectory lanes
 * - Darting Spike danger tiles
 * - Dynamic safe dodge tiles
 * - Vardorvis 2x2 footprint, Enrage highlight & attack tick counter
 * - Vardorvis' Head model outline & prayer label
 * - Quest Temple Key ground highlight & post-kill prayer reminder
 */
public class VardorvisSceneOverlay extends Overlay
{
    private static final Color BOSS_NORMAL_COLOR = new Color(220, 70, 90);
    private static final Color BOSS_ENRAGE_COLOR = new Color(255, 35, 35);
    private static final Color HEAD_RANGED_COLOR = new Color(0, 235, 110);
    private static final Color HEAD_MAGIC_COLOR = new Color(0, 195, 255);
    private static final Color TEMPLE_KEY_COLOR = new Color(255, 215, 0);

    private final Client client;
    private final VardorvisPlugin plugin;
    private final VardorvisConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    public VardorvisSceneOverlay(
            Client client,
            VardorvisPlugin plugin,
            VardorvisConfig config,
            ModelOutlineRenderer modelOutlineRenderer)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.modelOutlineRenderer = modelOutlineRenderer;

        setPriority(OverlayPriority.HIGH);
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.isInVardorvisArena())
        {
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(config.fontType().getFont());

        if (config.showPillarMarkers())
        {
            renderPillarMarkers(graphics);
        }

        if (config.showAxePaths() && !plugin.getAxePathTiles().isEmpty())
        {
            renderAxePathLanes(graphics);
        }

        if (config.highlightSpikes() && !plugin.getSpikeDangerTiles().isEmpty())
        {
            renderSpikeTiles(graphics);
        }

        if (config.showDynamicSafeTiles() && !plugin.getRecommendedSafeTiles().isEmpty())
        {
            renderDynamicSafeTiles(graphics);
        }

        if (config.highlightAxes() && !plugin.getTrackedAxes().isEmpty())
        {
            renderTrackedAxes(graphics);
        }

        if (config.highlightVardorvis() && plugin.getVardorvisNpc() != null)
        {
            renderVardorvisBoss(graphics, plugin.getVardorvisNpc());
        }

        if (config.highlightHead() && !plugin.getHeadNpcs().isEmpty())
        {
            renderHeads(graphics);
        }

        if (plugin.getTempleKeyLocation() != null)
        {
            renderTempleKey(graphics, plugin.getTempleKeyLocation());
        }

        if (plugin.isPostKillPrayerReminder() && !plugin.isInActiveFight())
        {
            renderTurnOffPrayersReminder(graphics);
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderPillarMarkers(Graphics2D graphics)
    {
        Color markerColor = config.pillarMarkerColor();
        int fillAlpha = Math.min(40, Math.max(10, markerColor.getAlpha() / 4));
        for (WorldPoint tile : VardorvisArenaSolver.ALL_SAFE_AXE_TILES)
        {
            LocalPoint lp = plugin.toInstanceLocalPoint(tile);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            VardorvisOverlayUtils.renderPolygon(graphics, poly, markerColor, 1, fillAlpha);
        }
    }

    private void renderAxePathLanes(Graphics2D graphics)
    {
        Color pathColor = config.axeMoveColor();
        int pathFill = Math.max(15, config.fillAlpha());
        for (WorldPoint tile : plugin.getAxePathTiles())
        {
            if (plugin.getAxeCurrentTiles().contains(tile))
            {
                continue;
            }
            LocalPoint lp = plugin.toInstanceLocalPoint(tile);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            VardorvisOverlayUtils.renderPolygon(graphics, poly, pathColor, 1, pathFill);
        }
    }

    private void renderSpikeTiles(Graphics2D graphics)
    {
        Color spikeColor = config.spikeColor();
        for (WorldPoint tile : plugin.getSpikeDangerTiles())
        {
            LocalPoint lp = plugin.toInstanceLocalPoint(tile);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            VardorvisOverlayUtils.renderPolygon(graphics, poly, spikeColor, Math.max(2, config.outlineWidth()), 75);
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, "SPIKE", 0);
            VardorvisOverlayUtils.renderTextLocation(graphics, txt, "SPIKE", spikeColor, config::textOutline);
        }
    }

    private void renderDynamicSafeTiles(Graphics2D graphics)
    {
        List<WorldPoint> safeTiles = plugin.getRecommendedSafeTiles();
        Color safeColor = config.safeTileColor();
        boolean urgent = plugin.isPlayerInHazardDanger();

        for (int i = 0; i < safeTiles.size(); i++)
        {
            WorldPoint safeWp = safeTiles.get(i);
            LocalPoint lp = plugin.toInstanceLocalPoint(safeWp);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            int alpha = i == 0 ? (urgent ? 85 : 55) : 30;
            int stroke = i == 0 ? Math.max(2, config.outlineWidth() + 1) : Math.max(1, config.outlineWidth());
            VardorvisOverlayUtils.renderPolygon(graphics, poly, safeColor, stroke, alpha);

            String tag = i == 0 ? (urgent ? "DODGE" : "SAFE") : "ALT";
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, tag, 0);
            VardorvisOverlayUtils.renderTextLocation(graphics, txt, tag, safeColor, config::textOutline);
        }
    }

    private void renderTrackedAxes(Graphics2D graphics)
    {
        int strokeWidth = Math.max(2, config.outlineWidth());
        for (VardorvisPlugin.TrackedAxe tracked : plugin.getTrackedAxes().values())
        {
            NPC axe = tracked.getNpc();
            if (axe == null || axe.isDead())
            {
                continue;
            }
            LocalPoint lp = axe.getLocalLocation();
            if (lp == null)
            {
                continue;
            }
            int size = tracked.getSize();
            Color color = tracked.isMoving() ? config.axeMoveColor() : config.axeSpawnColor();
            Polygon areaPoly = Perspective.getCanvasTileAreaPoly(client, lp, size);
            VardorvisOverlayUtils.renderPolygon(graphics, areaPoly, color, strokeWidth, tracked.isMoving() ? 60 : 35);

            if (config.showAxePaths() && (tracked.getDirX() != 0 || tracked.getDirY() != 0) && tracked.getCurrentSwTemplate() != null)
            {
                drawAxeDirectionArrow(graphics, lp, tracked, color);
            }

            String label = tracked.isMoving() ? "AXE" : "SPAWN";
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 20);
            VardorvisOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
        }
    }

    private void drawAxeDirectionArrow(
            Graphics2D graphics,
            LocalPoint axeCenterLp,
            VardorvisPlugin.TrackedAxe tracked,
            Color color)
    {
        WorldPoint sw = tracked.getCurrentSwTemplate();
        int size = tracked.getSize();
        WorldPoint targetSw = new WorldPoint(
                sw.getX() + tracked.getDirX() * 4,
                sw.getY() + tracked.getDirY() * 4,
                sw.getPlane()
        );
        LocalPoint targetSwLp = plugin.toInstanceLocalPoint(targetSw);
        if (targetSwLp == null)
        {
            return;
        }
        int offset = ((size - 1) * Perspective.LOCAL_TILE_SIZE) / 2;
        LocalPoint targetCenterLp = new LocalPoint(targetSwLp.getX() + offset, targetSwLp.getY() + offset);
        Point startPt = Perspective.localToCanvas(client, axeCenterLp, client.getTopLevelWorldView().getPlane());
        Point endPt = Perspective.localToCanvas(client, targetCenterLp, client.getTopLevelWorldView().getPlane());
        if (startPt != null && endPt != null)
        {
            Stroke prev = graphics.getStroke();
            graphics.setColor(color);
            graphics.setStroke(new BasicStroke(2.0f));
            graphics.drawLine(startPt.getX(), startPt.getY(), endPt.getX(), endPt.getY());
            graphics.setStroke(prev);
        }
    }

    private void renderVardorvisBoss(Graphics2D graphics, NPC boss)
    {
        if (boss.isDead())
        {
            return;
        }
        LocalPoint lp = boss.getLocalLocation();
        if (lp == null)
        {
            return;
        }

        int size = boss.getTransformedComposition() != null
                ? Math.max(1, boss.getTransformedComposition().getSize())
                : 2;
        Color color = plugin.isEnraged() ? BOSS_ENRAGE_COLOR : BOSS_NORMAL_COLOR;
        int stroke = Math.max(1, config.outlineWidth());

        Polygon poly = Perspective.getCanvasTileAreaPoly(client, lp, size);
        VardorvisOverlayUtils.renderPolygon(graphics, poly, color, stroke, config.fillAlpha());
        modelOutlineRenderer.drawOutline(boss, stroke, color, 2);

        StringBuilder sb = new StringBuilder();
        if (plugin.isEnraged())
        {
            sb.append("ENRAGE ");
        }
        if (plugin.getAttackTicks() > 0)
        {
            sb.append("[").append(plugin.getAttackTicks()).append("t]");
        }
        if (sb.length() > 0)
        {
            String label = sb.toString().trim();
            Point txt = boss.getCanvasTextLocation(graphics, label, boss.getLogicalHeight() + 30);
            VardorvisOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
        }
    }

    private void renderHeads(Graphics2D graphics)
    {
        for (Map.Entry<NPC, Prayer> entry : plugin.getHeadNpcs().entrySet())
        {
            NPC head = entry.getKey();
            if (head == null || head.isDead())
            {
                continue;
            }
            Prayer prayer = entry.getValue();
            boolean isMagic = prayer == Prayer.PROTECT_FROM_MAGIC;
            Color color = isMagic ? HEAD_MAGIC_COLOR : HEAD_RANGED_COLOR;
            String label = isMagic ? "HEAD: MAGIC" : "HEAD: MISSILES";

            modelOutlineRenderer.drawOutline(head, Math.max(2, config.outlineWidth()), color, 2);
            Point txt = head.getCanvasTextLocation(graphics, label, head.getLogicalHeight() + 25);
            VardorvisOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
        }
    }

    private void renderTempleKey(Graphics2D graphics, WorldPoint keyTemplate)
    {
        LocalPoint lp = plugin.toInstanceLocalPoint(keyTemplate);
        if (lp == null)
        {
            return;
        }
        Polygon poly = Perspective.getCanvasTilePoly(client, lp);
        VardorvisOverlayUtils.renderPolygon(graphics, poly, TEMPLE_KEY_COLOR, 2, 60);
        Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, "PICK UP TEMPLE KEY!", 15);
        VardorvisOverlayUtils.renderTextLocation(graphics, txt, "PICK UP TEMPLE KEY!", TEMPLE_KEY_COLOR, config::textOutline);
    }

    private void renderTurnOffPrayersReminder(Graphics2D graphics)
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }
        String text = "Turn off prayers!";
        Point txt = local.getCanvasTextLocation(graphics, text, local.getLogicalHeight() + 35);
        VardorvisOverlayUtils.renderTextLocation(graphics, txt, text, Color.CYAN, config::textOutline);
    }
}
