package net.runelite.client.plugins.microbot.whisperer.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.whisperer.WhispererArenaSolver;
import net.runelite.client.plugins.microbot.whisperer.WhispererConfig;
import net.runelite.client.plugins.microbot.whisperer.WhispererPhase;
import net.runelite.client.plugins.microbot.whisperer.WhispererPlugin;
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
import java.util.Set;

/**
 * 3D Scene overlays (ABOVE_SCENE) for The Whisperer:
 * - Whisperer / Odd Figure outline + phase/distance label
 * - Melee danger ring
 * - Airborne Magic / Ranged projectile 3D tick countdown labels
 * - Tentacle convergence lanes & knight-move L-dodge safe tiles
 * - 1-tick Shadow Realm memorized Corrupted Seeds (Light Green route + Dark Green avoid)
 * - 1-tick Shadow Realm memorized Screech Floating Column 2x2 safe zones in HP order
 * - Color-coded Lost Souls + Venator bow collinear ricochet endpoints
 * - 10-tile post-special bind-skip safe tiles
 * - Quest post-kill Entrails medallion pickup & prayer-off reminder
 */
public class WhispererSceneOverlay extends Overlay
{
    private static final Color BOSS_NORMAL_COLOR = new Color(0, 195, 255);
    private static final Color BOSS_SPECIAL_COLOR = new Color(185, 95, 255);
    private static final Color BOSS_BIND_COLOR = new Color(255, 165, 0);
    private static final Color BOSS_ENRAGE_COLOR = new Color(255, 55, 55);
    private static final Color PILLAR_NEXT_COLOR = new Color(255, 220, 40);
    private static final Color PILLAR_FINAL_COLOR = new Color(0, 230, 118);

    private final Client client;
    private final WhispererPlugin plugin;
    private final WhispererConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    public WhispererSceneOverlay(
            Client client,
            WhispererPlugin plugin,
            WhispererConfig config,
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
        if (!plugin.isInWhispererArena())
        {
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(config.fontType().getFont());

        if (config.highlightWhisperer())
        {
            if (plugin.getWhispererNpc() != null)
            {
                renderWhispererBoss(graphics, plugin.getWhispererNpc());
            }
            else if (plugin.getOddFigureNpc() != null)
            {
                renderOddFigure(graphics, plugin.getOddFigureNpc());
            }
        }

        if (plugin.isInActiveFight() && config.showMeleeDangerRing() && plugin.getWhispererNpc() != null)
        {
            WorldPoint bossSw = plugin.toTemplateWorldPoint(plugin.getWhispererNpc().getWorldLocation());
            if (bossSw != null)
            {
                Set<WorldPoint> ring = WhispererArenaSolver.getMeleeDangerRing(bossSw, plugin.getBossSize());
                renderTileSet(graphics, ring, config.meleeDangerColor(), 1, 18, null);
            }
        }

        if (config.highlightTentaclesAndDodge() && !plugin.getTentacleNpcs().isEmpty())
        {
            renderTentaclesAndDodge(graphics);
        }

        if (config.highlightCorruptedSeeds() && plugin.getPhase() == WhispererPhase.CORRUPTED_SEEDS)
        {
            renderCorruptedSeeds(graphics);
        }

        if (config.highlightScreechPillars() && plugin.getPhase() == WhispererPhase.SCREECH)
        {
            renderScreechPillars(graphics);
        }

        if (config.highlightLostSouls() && plugin.getPhase() == WhispererPhase.SOUL_SIPHON)
        {
            renderLostSouls(graphics);
        }

        if (config.showBindSkipTiles()
                && plugin.getPhase() == WhispererPhase.POST_SPECIAL_BIND
                && !plugin.getBindSkipSafeTiles().isEmpty())
        {
            renderTileSet(graphics, plugin.getBindSkipSafeTiles(), config.bindSkipColor(),
                    Math.max(2, config.outlineWidth()), 55, "10T SAFE");
        }

        if (config.showProjectileLabels() && !plugin.getTrackedProjectiles().isEmpty())
        {
            renderProjectileLabels(graphics);
        }

        if (plugin.getEntrailsLocation() != null && !plugin.isInActiveFight())
        {
            renderSingleTile(graphics, plugin.getEntrailsLocation(), Color.MAGENTA, 3, 75, "SEARCH MEDALLION!");
        }

        if (plugin.isPostKillPrayerReminder() && !plugin.isInActiveFight())
        {
            renderTurnOffPrayersReminder(graphics);
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderOddFigure(Graphics2D graphics, NPC oddFigure)
    {
        Color color = plugin.isHasBlackstoneFragment() ? Color.CYAN : Color.RED;
        modelOutlineRenderer.drawOutline(oddFigure, 3, color, 4);
        String label = plugin.isHasBlackstoneFragment() ? "DISTURB TO START" : "NEED BLACKSTONE FRAGMENT!";
        Point txt = oddFigure.getCanvasTextLocation(graphics, label, oddFigure.getLogicalHeight() + 20);
        HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
    }

    private void renderWhispererBoss(Graphics2D graphics, NPC boss)
    {
        Color bossColor = BOSS_NORMAL_COLOR;
        WhispererPhase phase = plugin.getPhase();
        if (plugin.isEnraged())
        {
            bossColor = BOSS_ENRAGE_COLOR;
        }
        else if (phase.isSpecial())
        {
            bossColor = BOSS_SPECIAL_COLOR;
        }
        else if (phase == WhispererPhase.POST_SPECIAL_BIND)
        {
            bossColor = BOSS_BIND_COLOR;
        }

        modelOutlineRenderer.drawOutline(boss, 3, bossColor, 4);

        String label = phase.getDisplayName();
        if (plugin.getSpecialTicksRemaining() > 0 && phase.isSpecial())
        {
            label += " (" + plugin.getSpecialTicksRemaining() + "t)";
        }
        else if (plugin.getDistanceToBoss() < Integer.MAX_VALUE)
        {
            label += " [" + plugin.getDistanceToBoss() + "t]";
        }
        Point txt = boss.getCanvasTextLocation(graphics, label, boss.getLogicalHeight() + 20);
        HelperOverlayUtils.renderTextLocation(graphics, txt, label, bossColor, config::textOutline);
    }

    private void renderTentaclesAndDodge(Graphics2D graphics)
    {
        for (NPC tentacle : plugin.getTentacleNpcs())
        {
            if (tentacle != null && !tentacle.isDead())
            {
                modelOutlineRenderer.drawOutline(tentacle, 2, config.tentacleColor(), 4);
            }
        }
        renderTileSet(graphics, plugin.getTentacleDangerTiles(), config.tentacleColor(), 1, 35, null);

        List<WorldPoint> dodgeTiles = plugin.getTentacleDodgeTiles();
        for (int i = 0; i < dodgeTiles.size(); i++)
        {
            renderSingleTile(
                    graphics,
                    dodgeTiles.get(i),
                    config.safeTileColor(),
                    i == 0 ? 3 : 2,
                    i == 0 ? 75 : 40,
                    i == 0 ? "L-DODGE" : "SAFE"
            );
        }
    }

    private void renderCorruptedSeeds(Graphics2D graphics)
    {
        renderTileSet(graphics, plugin.getMemorizedDarkSeeds(), config.darkSeedColor(),
                Math.max(2, config.outlineWidth()), 55, "AVOID");

        if (!plugin.isSeedsMemorized())
        {
            renderTileSet(graphics, plugin.getRealWorldSeeds(), Color.YELLOW,
                    Math.max(1, config.outlineWidth()), 35, "ENTER REALM");
            return;
        }

        List<WorldPoint> route = plugin.getOrderedSeedRoute();
        for (int i = 0; i < route.size(); i++)
        {
            WorldPoint tile = route.get(i);
            String label = i == 0 ? "NEXT (#1)" : "STEP #" + (i + 1);
            renderSingleTile(
                    graphics,
                    tile,
                    config.lightSeedColor(),
                    i == 0 ? 3 : Math.max(2, config.outlineWidth()),
                    i == 0 ? 85 : 50,
                    label
            );
        }

        if (route.size() >= 2)
        {
            drawRouteLines(graphics, route, config.lightSeedColor());
        }
    }

    private void renderScreechPillars(Graphics2D graphics)
    {
        List<WhispererArenaSolver.PillarState> ordered = plugin.getOrderedPillars();
        if (ordered.isEmpty())
        {
            for (WhispererArenaSolver.PillarState p : plugin.getPillarStates().values())
            {
                renderTileSet(graphics, WhispererArenaSolver.getPillarSafeTiles(p.getSwTile()),
                        config.pillarSafeColor(), 2, 35, p.isKnownHp() ? p.getEstimatedHp() + " HP" : "?");
            }
            return;
        }

        for (int i = 0; i < ordered.size(); i++)
        {
            WhispererArenaSolver.PillarState pillar = ordered.get(i);
            boolean isCurrent = i == 0;
            boolean isLast = i == ordered.size() - 1;
            Color zoneColor = isCurrent
                    ? PILLAR_FINAL_COLOR
                    : (isLast ? config.pillarSafeColor() : PILLAR_NEXT_COLOR);
            String label = isCurrent
                    ? "HIDE #" + (i + 1) + " (" + pillar.getEstimatedHp() + ")"
                    : "#" + (i + 1) + " (" + pillar.getEstimatedHp() + ")";

            Set<WorldPoint> safeTiles = WhispererArenaSolver.getPillarSafeTiles(pillar.getSwTile());
            renderTileSet(graphics, safeTiles, zoneColor, isCurrent ? 3 : 2, isCurrent ? 80 : 35, null);

            if (!safeTiles.isEmpty())
            {
                WorldPoint firstTile = safeTiles.iterator().next();
                LocalPoint lp = plugin.toInstanceLocalPoint(firstTile);
                if (lp != null)
                {
                    Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 30);
                    HelperOverlayUtils.renderTextLocation(graphics, txt, label, zoneColor, config::textOutline);
                }
            }
        }
    }

    private void renderLostSouls(Graphics2D graphics)
    {
        Set<WorldPoint> endpoints = plugin.getVenatorEndpoints();
        for (WhispererPlugin.TrackedSoul soul : plugin.getTrackedSouls().values())
        {
            NPC npc = soul.getNpc();
            if (npc == null || npc.isDead())
            {
                continue;
            }
            WhispererPhase.SoulType type = soul.getSoulType();
            Color color = type.getColor();
            boolean isVenator = soul.getTemplateTile() != null && endpoints.contains(soul.getTemplateTile());
            modelOutlineRenderer.drawOutline(npc, isVenator ? 4 : 2, color, 4);

            if (soul.getTemplateTile() != null)
            {
                String label = (isVenator ? "* " : "") + type.getEffectLabel();
                renderSingleTile(graphics, soul.getTemplateTile(), color, isVenator ? 3 : 2, isVenator ? 65 : 30, label);
            }
        }
    }

    private void renderProjectileLabels(Graphics2D graphics)
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        for (WhispererPlugin.TrackedProjectile tracked : plugin.getTrackedProjectiles())
        {
            Projectile proj = tracked.getProjectile();
            if (proj == null || proj.getRemainingCycles() <= 0)
            {
                continue;
            }
            LocalPoint lp = new LocalPoint((int) proj.getX(), (int) proj.getY(), wv);
            int ticks = Math.max(1, (proj.getRemainingCycles() + 29) / 30);
            String label = tracked.getRequiredPrayer() == Prayer.PROTECT_FROM_MAGIC
                    ? "MAGE " + ticks + "t"
                    : "RANGE " + ticks + "t";
            Color color = tracked.getRequiredPrayer() == Prayer.PROTECT_FROM_MAGIC
                    ? new Color(85, 200, 255)
                    : new Color(90, 240, 120);
            Point canvasPoint = Perspective.localToCanvas(client, lp, wv.getPlane(), (int) proj.getZ());
            if (canvasPoint != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, canvasPoint, label, color, config::textOutline);
            }
        }
    }

    private void drawRouteLines(Graphics2D graphics, List<WorldPoint> route, Color color)
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        Stroke prevStroke = graphics.getStroke();
        graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 180));
        graphics.setStroke(new BasicStroke(2.0f));
        for (int i = 0; i + 1 < route.size(); i++)
        {
            LocalPoint lpA = plugin.toInstanceLocalPoint(route.get(i));
            LocalPoint lpB = plugin.toInstanceLocalPoint(route.get(i + 1));
            if (lpA == null || lpB == null)
            {
                continue;
            }
            Point pA = Perspective.localToCanvas(client, lpA, wv.getPlane());
            Point pB = Perspective.localToCanvas(client, lpB, wv.getPlane());
            if (pA != null && pB != null)
            {
                graphics.drawLine(pA.getX(), pA.getY(), pB.getX(), pB.getY());
            }
        }
        graphics.setStroke(prevStroke);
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
            renderSingleTile(graphics, tile, color, strokeWidth, fillAlpha, label);
        }
    }

    private void renderSingleTile(
            Graphics2D graphics,
            WorldPoint tile,
            Color color,
            int strokeWidth,
            int fillAlpha,
            String label)
    {
        LocalPoint lp = plugin.toInstanceLocalPoint(tile);
        if (lp == null)
        {
            return;
        }
        Polygon poly = Perspective.getCanvasTilePoly(client, lp);
        HelperOverlayUtils.renderPolygon(graphics, poly, color, strokeWidth, fillAlpha);
        if (label != null)
        {
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
            HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
        }
    }

    private void renderTurnOffPrayersReminder(Graphics2D graphics)
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }
        Point txt = local.getCanvasTextLocation(graphics, "TURN OFF PRAYERS!", local.getLogicalHeight() + 30);
        HelperOverlayUtils.renderTextLocation(graphics, txt, "TURN OFF PRAYERS!", Color.YELLOW, config::textOutline);
    }
}
