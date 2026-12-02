package net.runelite.client.plugins.microbot.leviathan.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.leviathan.LeviathanArenaSolver;
import net.runelite.client.plugins.microbot.leviathan.LeviathanConfig;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPhase;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.List;

/**
 * 3D Scene overlays (ABOVE_SCENE) for The Leviathan:
 * - 1-tile Melee Bite Ring around the pool
 * - Permanent boulders & Smoke Blast safe hiding tiles
 * - Stunned backside weakspot attack zone
 * - Abyssal Pathfinder 5x5 / 7x7 aura & true tile
 * - Falling Rocks, Lightning Barrage & Awakened Tornado danger tiles
 * - Dynamic safe dodge tiles
 * - Leviathan outline, phase/stun countdown, and 3D airborne orb labels
 * - Quest exit handholds & post-kill prayer reminder
 */
public class LeviathanSceneOverlay extends Overlay
{
    private static final Color BOSS_NORMAL_COLOR = new Color(0, 195, 255);
    private static final Color BOSS_STUN_COLOR = new Color(185, 95, 255);
    private static final Color BOSS_SPECIAL_COLOR = new Color(255, 190, 40);
    private static final Color BOSS_ENRAGE_COLOR = new Color(255, 45, 55);

    private static final Color ORB_MAGIC_COLOR = new Color(75, 195, 255);
    private static final Color ORB_RANGE_COLOR = new Color(80, 245, 120);
    private static final Color ORB_MELEE_COLOR = new Color(255, 165, 50);

    private final Client client;
    private final LeviathanPlugin plugin;
    private final LeviathanConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    public LeviathanSceneOverlay(
            Client client,
            LeviathanPlugin plugin,
            LeviathanConfig config,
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
        if (!plugin.isInLeviathanArena())
        {
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(config.fontType().getFont());

        if (config.showMeleeBiteRing() && !plugin.getMeleeBiteRingTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getMeleeBiteRingTiles(), config.meleeBiteRingColor(), 1, 18, null);
        }

        if (config.highlightBoulders() && !plugin.getBoulderTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getBoulderTiles(), config.boulderColor(), Math.max(1, config.outlineWidth()), 45, null);
        }

        if (config.highlightSmokeBlastSafeTiles() && !plugin.getSmokeBlastSafeTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getSmokeBlastSafeTiles(), config.safeTileColor(), Math.max(2, config.outlineWidth()), 65, "HIDE");
        }

        if (config.highlightBacksideZone() && !plugin.getBacksideAttackTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getBacksideAttackTiles(), config.backsideColor(), Math.max(2, config.outlineWidth()), 55, "BACKSIDE!");
        }

        if (config.highlightPathfinder() && !plugin.getPathfinderAoETiles().isEmpty())
        {
            renderPathfinder(graphics);
        }

        if (config.highlightFallingRocks() && !plugin.getFallingRockTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getFallingRockTiles(), config.fallingRockColor(), Math.max(2, config.outlineWidth()), 75, "ROCK");
        }

        if (config.highlightLightning() && !plugin.getLightningTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getLightningTiles(), config.lightningColor(), Math.max(2, config.outlineWidth()), 70, "ZAP");
        }

        if (config.highlightTornado() && plugin.getTornadoNpc() != null && !plugin.getTornadoNpc().isDead())
        {
            renderTornado(graphics, plugin.getTornadoNpc());
        }

        if (config.showDynamicSafeTiles() && !plugin.getRecommendedSafeTiles().isEmpty())
        {
            renderDynamicSafeTiles(graphics);
        }

        if (config.highlightLeviathan() && plugin.getLeviathanNpc() != null)
        {
            renderLeviathanBoss(graphics, plugin.getLeviathanNpc());
        }

        if (config.showProjectileLabels() && !plugin.getTrackedOrbs().isEmpty())
        {
            renderProjectileLabels(graphics);
        }

        if (plugin.isQuestExitReminder() && !plugin.isInActiveFight())
        {
            renderQuestExitHandholds(graphics);
        }

        if (plugin.isPostKillPrayerReminder() && !plugin.isInActiveFight())
        {
            renderTurnOffPrayersReminder(graphics);
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderTileSet(
            Graphics2D graphics,
            Iterable<WorldPoint> tiles,
            Color color,
            int strokeWidth,
            int fillAlpha,
            String label)
    {
        for (WorldPoint tile : tiles)
        {
            LocalPoint lp = plugin.toInstanceLocalPoint(tile);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            HelperOverlayUtils.renderPolygon(graphics, poly, color, strokeWidth, fillAlpha);
            if (label != null)
            {
                Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
                HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
            }
        }
    }

    private void renderPathfinder(Graphics2D graphics)
    {
        Color pfColor = config.pathfinderColor();
        int fillAlpha = plugin.isPlayerInsidePathfinder() ? 32 : 60;
        renderTileSet(graphics, plugin.getPathfinderAoETiles(), pfColor, 1, fillAlpha, null);

        NPC pf = plugin.getPathfinderNpc();
        if (pf != null && !pf.isDead() && pf.getLocalLocation() != null)
        {
            int pfSize = pf.getTransformedComposition() != null
                    ? Math.max(1, pf.getTransformedComposition().getSize())
                    : 3;
            Polygon areaPoly = Perspective.getCanvasTileAreaPoly(client, pf.getLocalLocation(), pfSize);
            HelperOverlayUtils.renderPolygon(graphics, areaPoly, pfColor, Math.max(2, config.outlineWidth()), 55);
            String label = plugin.isPlayerInsidePathfinder() ? "PATHFINDER (BUFF)" : "STAND IN PATHFINDER!";
            Point txt = pf.getCanvasTextLocation(graphics, label, pf.getLogicalHeight() + 20);
            HelperOverlayUtils.renderTextLocation(graphics, txt, label, pfColor, config::textOutline);
        }
    }

    private void renderTornado(Graphics2D graphics, NPC tornado)
    {
        Color tColor = config.tornadoColor();
        renderTileSet(graphics, plugin.getTornadoDangerTiles(), tColor, 1, 45, null);

        LocalPoint lp = tornado.getLocalLocation();
        if (lp != null)
        {
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            HelperOverlayUtils.renderPolygon(graphics, poly, tColor, Math.max(2, config.outlineWidth() + 1), 85);
            Point txt = tornado.getCanvasTextLocation(graphics, "TORNADO!", tornado.getLogicalHeight() + 25);
            HelperOverlayUtils.renderTextLocation(graphics, txt, "TORNADO!", tColor, config::textOutline);
        }
    }

    private void renderDynamicSafeTiles(Graphics2D graphics)
    {
        List<WorldPoint> safeTiles = plugin.getRecommendedSafeTiles();
        Color safeColor = config.safeTileColor();
        boolean urgent = plugin.isPlayerInHazardDanger()
                || (plugin.isEnraged() && plugin.getPathfinderNpc() != null && !plugin.isPlayerInsidePathfinder());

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
            HelperOverlayUtils.renderPolygon(graphics, poly, safeColor, stroke, alpha);

            String tag = i == 0 ? (urgent ? "DODGE" : "SAFE") : "ALT";
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, tag, 0);
            HelperOverlayUtils.renderTextLocation(graphics, txt, tag, safeColor, config::textOutline);
        }
    }

    private void renderLeviathanBoss(Graphics2D graphics, NPC boss)
    {
        if (boss.isDead())
        {
            return;
        }
        Color color = colorForPhase(plugin.getPhase(), plugin.isEnraged());
        int stroke = Math.max(1, config.outlineWidth());
        modelOutlineRenderer.drawOutline(boss, stroke, color, 2);

        StringBuilder sb = new StringBuilder();
        LeviathanPhase phase = plugin.getPhase();
        if (phase == LeviathanPhase.STUNNED)
        {
            sb.append("STUNNED ").append(plugin.getStunTicksRemaining()).append("t");
        }
        else if (phase == LeviathanPhase.LIGHTNING_BARRAGE)
        {
            sb.append("LIGHTNING!");
        }
        else if (phase == LeviathanPhase.SMOKE_BLAST)
        {
            sb.append("SMOKE ").append(plugin.getSmokeBlastBoulderCount()).append("/10");
        }
        else if (plugin.isEnraged())
        {
            sb.append("ENRAGE");
        }

        if (sb.length() > 0)
        {
            String label = sb.toString();
            Point txt = boss.getCanvasTextLocation(graphics, label, boss.getLogicalHeight() + 30);
            HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
        }
    }

    private void renderProjectileLabels(Graphics2D graphics)
    {
        for (LeviathanPlugin.TrackedOrb orb : plugin.getTrackedOrbs())
        {
            Projectile p = orb.getProjectile();
            if (p == null || p.getRemainingCycles() <= 0)
            {
                continue;
            }
            int ticks = Math.max(1, (p.getRemainingCycles() + 29) / 30);
            Prayer prayer = orb.getRequiredPrayer();
            String label = shortStyleForPrayer(prayer) + " " + ticks + "t";
            Color color = colorForOrbPrayer(prayer);

            Point canvasPt = Perspective.localToCanvas(client, (int) p.getX(), (int) p.getY(), (int) p.getZ());
            if (canvasPt != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, canvasPt, label, color, config::textOutline);
            }
        }
    }

    private void renderQuestExitHandholds(Graphics2D graphics)
    {
        LocalPoint lp = plugin.toInstanceLocalPoint(LeviathanArenaSolver.QUEST_EXIT_HANDHOLDS);
        if (lp == null)
        {
            return;
        }
        Polygon poly = Perspective.getCanvasTilePoly(client, lp);
        HelperOverlayUtils.renderPolygon(graphics, poly, Color.YELLOW, 2, 55);
        Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, "CLIMB HANDHOLDS -> PERSTEN", 20);
        HelperOverlayUtils.renderTextLocation(graphics, txt, "CLIMB HANDHOLDS -> PERSTEN", Color.YELLOW, config::textOutline);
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
        HelperOverlayUtils.renderTextLocation(graphics, txt, text, Color.CYAN, config::textOutline);
    }

    private static Color colorForPhase(LeviathanPhase phase, boolean enraged)
    {
        if (phase == LeviathanPhase.STUNNED)
        {
            return BOSS_STUN_COLOR;
        }
        if (phase == LeviathanPhase.LIGHTNING_BARRAGE || phase == LeviathanPhase.SMOKE_BLAST)
        {
            return BOSS_SPECIAL_COLOR;
        }
        return enraged ? BOSS_ENRAGE_COLOR : BOSS_NORMAL_COLOR;
    }

    private static String shortStyleForPrayer(Prayer prayer)
    {
        if (prayer == Prayer.PROTECT_FROM_MISSILES)
        {
            return "RANGE";
        }
        if (prayer == Prayer.PROTECT_FROM_MELEE)
        {
            return "MELEE";
        }
        return "MAGE";
    }

    private static Color colorForOrbPrayer(Prayer prayer)
    {
        if (prayer == Prayer.PROTECT_FROM_MISSILES)
        {
            return ORB_RANGE_COLOR;
        }
        if (prayer == Prayer.PROTECT_FROM_MELEE)
        {
            return ORB_MELEE_COLOR;
        }
        return ORB_MAGIC_COLOR;
    }
}
