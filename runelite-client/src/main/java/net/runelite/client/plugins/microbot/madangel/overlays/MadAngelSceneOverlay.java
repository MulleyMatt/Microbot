package net.runelite.client.plugins.microbot.madangel.overlays;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker;
import net.runelite.client.plugins.microbot.madangel.MadAngelConfig;
import net.runelite.client.plugins.microbot.madangel.MadAngelPlugin;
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
import java.util.List;

/**
 * 3D scene overlay rendering Mad Angel's 3x3 footprint, Sweep danger/punish/behind-wings/inside-dodge
 * tiles, Blast bounce tile with tick countdown, and Wyrmscraig prep objects (pew, bank chest, cliff shortcut).
 */
public class MadAngelSceneOverlay extends Overlay
{
    private static final Color BOSS_NORMAL_COLOR = new Color(255, 200, 60);
    private static final Color BOSS_ENRAGED_COLOR = new Color(255, 70, 70);
    private static final Color BOSS_WALL_COLOR = new Color(255, 145, 40);
    private static final Color SWEEP_DANGER_COLOR = new Color(255, 55, 55);
    private static final Color SWEEP_PUNISH_COLOR = new Color(40, 235, 225);
    private static final Color SWEEP_INSIDE_COLOR = new Color(110, 255, 80);
    private static final Color SWEEP_BEHIND_COLOR = new Color(255, 195, 75);
    private static final Color BLAST_ON_COLOR = new Color(60, 240, 110);
    private static final Color BLAST_OFF_COLOR = new Color(255, 225, 50);
    private static final Color PREP_OBJECT_COLOR = new Color(95, 215, 255);

    private final Client client;
    private final MadAngelPlugin plugin;
    private final MadAngelConfig config;

    @Inject
    public MadAngelSceneOverlay(Client client, MadAngelPlugin plugin, MadAngelConfig config)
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
        if (!config.showSceneOverlay() || client == null)
        {
            return null;
        }

        if (plugin.isFightActive())
        {
            renderBossAndMechanics(graphics);
        }
        else
        {
            renderPrepObjects(graphics);
        }
        return null;
    }

    private void renderBossAndMechanics(Graphics2D graphics)
    {
        MadAngelCombatTracker tracker = plugin.getCombatTracker();
        int tick = plugin.getTotalTicks();
        MadAngelArenaSolver.SweepZoneSolution zones = tracker.getCurrentSweepZones();

        // Boss 3x3 true tile
        if (config.showBossTrueTile() && plugin.getBossTemplateSw() != null)
        {
            WorldPoint sw = plugin.getBossTemplateSw();
            boolean touchingWall = config.showWallProximityWarning() && zones != null && zones.isBossTouchingWall();
            Color borderColor = touchingWall
                    ? BOSS_WALL_COLOR
                    : (tracker.isEnraged() ? BOSS_ENRAGED_COLOR : BOSS_NORMAL_COLOR);
            for (int dx = 0; dx < 3; dx++)
            {
                for (int dy = 0; dy < 3; dy++)
                {
                    WorldPoint tile = new WorldPoint(sw.getX() + dx, sw.getY() + dy, sw.getPlane());
                    drawTemplateTile(graphics, tile, borderColor, 35, null);
                }
            }
        }

        // Sweep zones
        if (config.showSweepTiles() && tracker.getActiveSpecial() == MadAngelCombatTracker.ActiveSpecial.SWEEP && zones != null)
        {
            for (WorldPoint wp : zones.getDangerTiles())
            {
                drawTemplateTile(graphics, wp, SWEEP_DANGER_COLOR, 75, null);
            }
            for (WorldPoint wp : zones.getBehindWingsSafeTiles())
            {
                drawTemplateTile(graphics, wp, SWEEP_BEHIND_COLOR, 50, "SAFE");
            }
            for (WorldPoint wp : zones.getPunishSafeTiles())
            {
                drawTemplateTile(graphics, wp, SWEEP_PUNISH_COLOR, 85, "PUNISH");
            }
            if (zones.getInsideFootprintFallbackTile() != null)
            {
                drawTemplateTile(graphics, zones.getInsideFootprintFallbackTile(), SWEEP_INSIDE_COLOR, 115, "INSIDE");
            }
        }

        // Blast bounce destination tile
        if (config.showBlastTile()
                && tracker.getActiveSpecial() == MadAngelCombatTracker.ActiveSpecial.BLAST
                && tracker.getBlastTargetTile() != null)
        {
            WorldPoint target = tracker.getBlastTargetTile();
            int ticksLeft = tracker.getTicksUntilBlastImpact(tick);
            boolean onTile = MadAngelArenaSolver.isOnBlastBounceTile(plugin.getPlayerTemplateTile(), target);
            Color color = onTile ? BLAST_ON_COLOR : BLAST_OFF_COLOR;
            String label = onTile
                    ? "BOUNCE " + tracker.getBlastBounceIndex() + "/3 (" + Math.max(0, ticksLeft) + "t)"
                    : "STEP HERE (" + Math.max(0, ticksLeft) + "t)";
            int alpha = onTile ? 95 : (75 + (int) (HelperOverlayUtils.getAlphaTime() * 85));
            drawTemplateTile(graphics, target, color, alpha, label);
        }
    }

    private void renderPrepObjects(Graphics2D graphics)
    {
        if (plugin.getDormantBossNpc() != null && plugin.getDormantBossNpc().getConvexHull() != null)
        {
            Shape hull = plugin.getDormantBossNpc().getConvexHull();
            graphics.setColor(PREP_OBJECT_COLOR);
            graphics.draw(hull);
            LocalPoint lp = plugin.getDormantBossNpc().getLocalLocation();
            if (lp != null)
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, "Wake Mad Angel", 120);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, "Wake Mad Angel", PREP_OBJECT_COLOR, true);
            }
        }

        renderObjectList(graphics, plugin.getTrackedPewObjects(), "Climb Pew");
        if (!plugin.isBankChestBuilt() && plugin.isHasSunstoneCrystal())
        {
            renderObjectList(graphics, plugin.getTrackedBankChestObjects(), "Build Bank Chest");
        }
        if (config.includeCliffShortcutStep() && !plugin.isCliffShortcutMined())
        {
            renderObjectList(graphics, plugin.getTrackedCliffObjects(), "Mine Shortcut (54 Agil)");
        }
    }

    private void renderObjectList(Graphics2D graphics, List<TileObject> objects, String label)
    {
        for (TileObject obj : objects)
        {
            if (obj == null)
            {
                continue;
            }
            Shape box = obj.getClickbox();
            if (box != null)
            {
                graphics.setColor(PREP_OBJECT_COLOR);
                graphics.draw(box);
            }
            LocalPoint lp = obj.getLocalLocation();
            if (lp != null)
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, label, 60);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, PREP_OBJECT_COLOR, true);
            }
        }
    }

    private void drawTemplateTile(Graphics2D graphics, WorldPoint templateTile, Color color, int fillAlpha, String label)
    {
        for (LocalPoint lp : plugin.toSceneLocalPoints(templateTile))
        {
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly == null)
            {
                continue;
            }
            HelperOverlayUtils.renderPolygon(graphics, poly, color, 2, fillAlpha);
            if (label != null && !label.isEmpty())
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, Color.WHITE, true);
            }
        }
    }
}
