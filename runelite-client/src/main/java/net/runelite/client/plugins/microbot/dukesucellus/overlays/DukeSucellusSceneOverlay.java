package net.runelite.client.plugins.microbot.dukesucellus.overlays;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusArenaSolver;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusConfig;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPhase;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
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
import java.util.Set;

/**
 * 3D Scene overlays (ABOVE_SCENE) for Duke Sucellus:
 * - Guided poison preparation objects & corridor run-skip tiles
 * - Awake Extremity cones & corridor Ice Fall shadows
 * - 3x3 active Gas Vent AoE & incoming Gas Flare target vents
 * - West/East pillar flinch & Freezing Gaze safe tiles
 * - Melee slam row & dynamic safe dodge tiles
 * - Awakened Acid/Bile pools & Orb of Darkness paths
 * - Quest Odd key pickup & post-kill prayer reminder
 */
public class DukeSucellusSceneOverlay extends Overlay
{
    private static final Color BOSS_NORMAL_COLOR = new Color(0, 195, 255);
    private static final Color BOSS_FLARE_COLOR = new Color(95, 225, 65);
    private static final Color BOSS_ENRAGE_COLOR = new Color(255, 55, 55);
    private static final Color PILLAR_SWITCH_COLOR = new Color(255, 220, 40);

    private final Client client;
    private final DukeSucellusPlugin plugin;
    private final DukeSucellusConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    public DukeSucellusSceneOverlay(
            Client client,
            DukeSucellusPlugin plugin,
            DukeSucellusConfig config,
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
        if (!plugin.isInDukeArena())
        {
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(config.fontType().getFont());

        if (config.highlightGasVents())
        {
            if (!plugin.getIncomingVentTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getIncomingVentTiles(), config.gasVentColor(), Math.max(2, config.outlineWidth()), 45, "GAS SOON");
            }
            if (!plugin.getActiveVentTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getActiveVentTiles(), config.gasVentColor(), Math.max(2, config.outlineWidth()), 75, "GAS!");
            }
        }

        if (config.highlightExtremities())
        {
            if (!plugin.getExtremityHazardTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getExtremityHazardTiles(), config.extremityColor(), Math.max(2, config.outlineWidth()), 75, "EYE!");
            }
            if (!plugin.getIceFallTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getIceFallTiles(), config.extremityColor(), Math.max(2, config.outlineWidth()), 85, "ICE!");
            }
        }

        if (!plugin.isInActiveFight() && config.highlightPrepGuide())
        {
            renderPrepGuides(graphics);
        }

        if (plugin.isInActiveFight())
        {
            renderCombatOverlays(graphics);
        }

        if (plugin.getOddKeyLocation() != null && !plugin.isInActiveFight())
        {
            renderSingleTile(graphics, plugin.getOddKeyLocation(), Color.MAGENTA, 3, 70, "PICK UP ODD KEY!");
        }

        if (plugin.isPostKillPrayerReminder() && !plugin.isInActiveFight())
        {
            renderTurnOffPrayersReminder(graphics);
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderPrepGuides(Graphics2D graphics)
    {
        Color prepColor = config.prepTargetColor();
        DukeSucellusPhase.PrepStep step = plugin.getPrepStep();

        if (step == DukeSucellusPhase.PrepStep.PICK_ARDER || step == DukeSucellusPhase.PrepStep.PICK_MUSCA)
        {
            List<WorldPoint> skipTiles = step == DukeSucellusPhase.PrepStep.PICK_ARDER
                    ? DukeSucellusArenaSolver.WEST_CORRIDOR_SKIP_TILES
                    : DukeSucellusArenaSolver.EAST_CORRIDOR_SKIP_TILES;
            Set<WorldPoint> safeMushTiles = step == DukeSucellusPhase.PrepStep.PICK_ARDER
                    ? DukeSucellusArenaSolver.ARDER_MUSHROOM_SAFE_TILES
                    : DukeSucellusArenaSolver.MUSCA_MUSHROOM_SAFE_TILES;
            renderTileSet(graphics, skipTiles, prepColor, 1, 22, "SKIP");
            renderTileSet(graphics, safeMushTiles, config.safeTileColor(), 2, 50, "SAFE");
        }

        switch (step)
        {
            case GRAB_TOOLS:
                if (!plugin.isHasPestleInInventory())
                {
                    outlineObjects(graphics, plugin.getPestleShelfObjects(), prepColor, "TAKE PESTLE");
                }
                if (!plugin.isHasPickaxeInPossession())
                {
                    outlineObjects(graphics, plugin.getPickaxeShelfObjects(), prepColor, "TAKE PICKAXE");
                }
                break;
            case PICK_ARDER:
                outlineObjects(graphics, plugin.getArderMushroomObjects(), prepColor, "PICK ARDER");
                break;
            case PICK_MUSCA:
                outlineObjects(graphics, plugin.getMuscaMushroomObjects(), prepColor, "PICK MUSCA");
                break;
            case MINE_SALT:
                outlineObjects(graphics, plugin.getSaltDepositObjects(), prepColor, "MINE SALT");
                break;
            case FILL_VATS:
                outlineObjects(graphics, plugin.getEmptyVatObjects(), prepColor, "FILL VAT");
                break;
            case COLLECT_POISON:
                outlineObjects(graphics, plugin.getReadyVatObjects(), Color.GREEN, "COLLECT POISON");
                break;
            case FEED_DUKE:
                if (plugin.getDukeNpc() != null)
                {
                    modelOutlineRenderer.drawOutline(plugin.getDukeNpc(), 3, Color.GREEN, 4);
                    Point txt = plugin.getDukeNpc().getCanvasTextLocation(graphics, "FEED POISON", 80);
                    HelperOverlayUtils.renderTextLocation(graphics, txt, "FEED POISON", Color.GREEN, config::textOutline);
                }
                break;
            default:
                break;
        }
    }

    private void renderCombatOverlays(Graphics2D graphics)
    {
        WorldPoint bossSw = plugin.getBossSwTemplate();
        int bossSize = plugin.getBossSize();

        if (config.highlightSlamRow())
        {
            boolean slamImminent = plugin.getMeleeSlamTicksRemaining() > 0 || !plugin.getSlamDangerTiles().isEmpty();
            if (!plugin.getSlamDangerTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getSlamDangerTiles(), config.slamColor(), Math.max(2, config.outlineWidth()), 75, "SLAM!");
            }
            else if (slamImminent)
            {
                renderTileSet(
                        graphics,
                        DukeSucellusArenaSolver.getMeleeSlamRowTiles(bossSw, bossSize),
                        config.slamColor(),
                        Math.max(1, config.outlineWidth()),
                        40,
                        "SLAM"
                );
            }
        }

        if (config.highlightPillarSafeTiles())
        {
            WorldPoint westPillar = DukeSucellusArenaSolver.getWestPillarSafeTile(bossSw, bossSize);
            WorldPoint eastPillar = DukeSucellusArenaSolver.getEastPillarSafeTile(bossSw, bossSize);
            boolean gazeActive = plugin.getGazeTicksRemaining() > 0;

            boolean westBlocked = isPillarTileHazarded(westPillar);
            boolean eastBlocked = isPillarTileHazarded(eastPillar);

            renderPillarTile(graphics, westPillar, westBlocked, eastBlocked, gazeActive);
            renderPillarTile(graphics, eastPillar, eastBlocked, westBlocked, gazeActive);
        }

        if (config.highlightAwakenedHazards())
        {
            if (!plugin.getAwakenedAcidTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getAwakenedAcidTiles(), config.awakenedHazardColor(), Math.max(2, config.outlineWidth()), 70, "ACID");
            }
            if (!plugin.getOrbDangerTiles().isEmpty())
            {
                renderTileSet(graphics, plugin.getOrbDangerTiles(), config.awakenedHazardColor(), Math.max(2, config.outlineWidth()), 60, "ORB");
            }
        }

        if (config.showDynamicSafeTiles() && !plugin.getRecommendedSafeTiles().isEmpty())
        {
            for (WorldPoint safe : plugin.getRecommendedSafeTiles())
            {
                renderSingleTile(graphics, safe, config.safeTileColor(), Math.max(2, config.outlineWidth()), 75, "SAFE");
            }
        }

        if (config.highlightDukeAndTicks() && plugin.getDukeNpc() != null)
        {
            renderDukeBoss(graphics, plugin.getDukeNpc());
        }
    }

    private boolean isPillarTileHazarded(WorldPoint tile)
    {
        return plugin.getActiveVentTiles().contains(tile)
                || plugin.getIncomingVentTiles().contains(tile)
                || plugin.getAwakenedAcidTiles().contains(tile)
                || plugin.getOrbDangerTiles().contains(tile);
    }

    private void renderPillarTile(
            Graphics2D graphics,
            WorldPoint tile,
            boolean selfBlocked,
            boolean oppositeBlocked,
            boolean gazeActive)
    {
        if (selfBlocked)
        {
            renderSingleTile(graphics, tile, config.slamColor(), 2, 45, "GAS");
            return;
        }
        if (gazeActive)
        {
            renderSingleTile(graphics, tile, config.safeTileColor(), 3, 80, "HIDE!");
            return;
        }
        if (oppositeBlocked)
        {
            renderSingleTile(graphics, tile, PILLAR_SWITCH_COLOR, 2, 60, "SWITCH!");
            return;
        }
        renderSingleTile(graphics, tile, config.safeTileColor(), 2, 25, "PILLAR");
    }

    private void renderDukeBoss(Graphics2D graphics, NPC duke)
    {
        Color bossColor = BOSS_NORMAL_COLOR;
        if (plugin.getGazeTicksRemaining() > 0)
        {
            bossColor = config.gazeDangerColor();
        }
        else if (plugin.getPhase() == DukeSucellusPhase.GAS_FLARE)
        {
            bossColor = BOSS_FLARE_COLOR;
        }
        else if (plugin.isEnraged())
        {
            bossColor = BOSS_ENRAGE_COLOR;
        }

        modelOutlineRenderer.drawOutline(duke, 3, bossColor, 4);

        String label;
        if (plugin.getGazeTicksRemaining() > 0)
        {
            label = plugin.isPlayerShieldedFromGaze()
                    ? "GAZE (" + plugin.getGazeTicksRemaining() + "t)"
                    : "GAZE! HIDE (" + plugin.getGazeTicksRemaining() + "t)";
        }
        else
        {
            String atk = plugin.getAttackTicks() > 0 ? plugin.getAttackTicks() + "t" : "-";
            label = atk + " | Gaze: " + plugin.getAttacksUntilGaze();
        }

        Point txt = duke.getCanvasTextLocation(graphics, label, duke.getLogicalHeight() + 20);
        HelperOverlayUtils.renderTextLocation(graphics, txt, label, bossColor, config::textOutline);
    }

    private void outlineObjects(Graphics2D graphics, Set<GameObject> objects, Color color, String label)
    {
        for (GameObject obj : objects)
        {
            if (obj == null)
            {
                continue;
            }
            modelOutlineRenderer.drawOutline(obj, 3, color, 4);
            LocalPoint lp = obj.getLocalLocation();
            if (lp != null && label != null)
            {
                Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 40);
                HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, config::textOutline);
            }
        }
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
