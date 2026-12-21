package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumArenaSolver;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConstants;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditHandler;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditSolver;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisWaveHandler;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 3D scene overlay (ABOVE_SCENE) rendering primary next-click safe tiles,
 * tactical pillar markers, Fremennik kill order numbers, Manticore orb sequences,
 * Healing Totem priority, and live floor hazard footprints.
 */
public class FortisSceneOverlay extends Overlay
{
    private static final Color PRIMARY_CLICK_GREEN = new Color(30, 235, 110);
    private static final Color TACTICAL_TILE_CYAN = new Color(75, 200, 255, 170);
    private static final Color ARTILLERY_ORANGE = new Color(255, 130, 20);
    private static final Color MOLTEN_RED = new Color(255, 45, 45);
    private static final Color VOLATILITY_YELLOW = new Color(255, 215, 35);
    private static final Color BEE_MAGENTA = new Color(255, 65, 200);
    private static final Color FLARE_GOLD = new Color(255, 190, 0);

    private final Client client;
    private final FortisColosseumPlugin plugin;
    private final FortisColosseumConfig config;

    @Inject
    public FortisSceneOverlay(
            Client client,
            FortisColosseumPlugin plugin,
            FortisColosseumConfig config)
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
        if (!config.showSceneOverlay() || !plugin.isInsideColosseum())
        {
            return null;
        }

        WorldView worldView = client.getTopLevelWorldView();
        if (worldView == null)
        {
            return null;
        }

        FortisWaveHandler.WaveStateSnapshot snap = plugin.getWaveSnapshot();
        Font prevFont = graphics.getFont();
        graphics.setFont(FontManager.getRunescapeSmallFont());

        if (snap.getWaveNumber() >= 12 || snap.isSolPresent())
        {
            renderSolScene(graphics, worldView, snap, plugin.getSolSnapshot());
        }
        else
        {
            renderTacticalAndPrimaryTiles(graphics, worldView, snap);
            renderDangerTileSet(graphics, worldView, snap.getArtilleryDangerTiles(), ARTILLERY_ORANGE, "JAV");
            renderDangerTileSet(graphics, worldView, snap.getMoltenSandTiles(), MOLTEN_RED, "SAND");
            renderDangerTileSet(graphics, worldView, snap.getVolatilityDangerTiles(), VOLATILITY_YELLOW, "BOOM");
            renderDangerTileSet(graphics, worldView, snap.getBeeDangerTiles(), BEE_MAGENTA, "BEES");
            renderDangerTileSet(graphics, worldView, snap.getSolarflareDangerTiles(), FLARE_GOLD, "FLARE");
            renderNpcBadgesAndOrbs(graphics, worldView, snap);
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderSolScene(
            Graphics2D graphics,
            WorldView worldView,
            FortisWaveHandler.WaveStateSnapshot snap,
            FortisSolHereditHandler.SolStateSnapshot solSnap)
    {
        if (config.showSolDangerFootprints())
        {
            renderDangerTileSet(graphics, worldView, snap.getMoltenSandTiles(), MOLTEN_RED, "SAND");
            renderDangerTileSet(graphics, worldView, snap.getBeeDangerTiles(), BEE_MAGENTA, "BEES");
            renderDangerTileSet(graphics, worldView, snap.getSolarflareDangerTiles(), FLARE_GOLD, "FLARE");
            renderDangerTileSet(graphics, worldView, solSnap.getIncomingSandTiles(), ARTILLERY_ORANGE, "SAND 2T");
            renderDangerTileSet(graphics, worldView, solSnap.getAoeDangerTiles(), ARTILLERY_ORANGE,
                    solSnap.getActiveTelegraph() != FortisSolHereditSolver.SolRegularAttack.NONE
                            ? solSnap.getActiveTelegraph().getLabel().toUpperCase()
                            : "DUST");
            renderDangerTileSet(graphics, worldView, solSnap.getLaserChargeTiles(), BEE_MAGENTA, "LASER!");
            renderDangerTileSet(graphics, worldView, solSnap.getLaserFireTiles(), MOLTEN_RED, "BEAM!");
            renderDangerTileSet(graphics, worldView, solSnap.getVolatilityBlastTiles(), VOLATILITY_YELLOW, "BOOM!");
        }

        FortisSolHereditSolver.HoverRecommendation safeTile = solSnap.getSafeTile();
        if (safeTile != null && safeTile.getTile() != null)
        {
            if (safeTile.isEmergencyDodge())
            {
                renderTemplateTile(graphics, worldView, safeTile.getTile(), PRIMARY_CLICK_GREEN, 3, 75, safeTile.getShortLabel());
            }
            else if (config.showSolHoverTile())
            {
                renderTemplateTile(graphics, worldView, safeTile.getTile(), TACTICAL_TILE_CYAN, 2, 45, safeTile.getShortLabel());
            }
        }

        renderSolNpcBanner(graphics, worldView, solSnap);
        renderNpcBadgesAndOrbs(graphics, worldView, snap);
    }

    private void renderSolNpcBanner(
            Graphics2D graphics,
            WorldView worldView,
            FortisSolHereditHandler.SolStateSnapshot solSnap)
    {
        if (!solSnap.isSolPresent() || solSnap.isSolDead() || worldView.npcs() == null)
        {
            return;
        }
        for (NPC npc : worldView.npcs())
        {
            if (npc == null || npc.isDead() || npc.getId() != FortisColosseumConstants.NPC_SOL_HEREDIT)
            {
                continue;
            }
            if (npc.getLocalLocation() == null)
            {
                continue;
            }
            Color hullColor = solSnap.isGrappleActive() ? Color.RED
                    : (solSnap.getTripleParry().isActive() ? Color.CYAN : FLARE_GOLD);
            Polygon hull = npc.getCanvasTilePoly();
            if (hull != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, hull, hullColor, 3, 25);
            }
            String banner;
            if (solSnap.isGrappleActive() && solSnap.getGrappleTarget() != null)
            {
                banner = "GRAPPLE: " + solSnap.getGrappleTarget().getDisplayName().toUpperCase()
                        + " (" + solSnap.getGrappleTicksRemaining() + "t)";
            }
            else if (solSnap.getTripleParry().isActive())
            {
                banner = solSnap.isWantProtectMeleeNow()
                        ? "PARRY " + solSnap.getTripleParry().getCurrentOrNextHitIndex() + "/3: MELEE!"
                        : "PARRY " + solSnap.getTripleParry().getCurrentOrNextHitIndex() + "/3 ("
                                + solSnap.getTripleParry().getTicksUntilNextHit() + "t)";
            }
            else if (solSnap.getActiveTelegraph() != FortisSolHereditSolver.SolRegularAttack.NONE)
            {
                banner = solSnap.getActiveTelegraph().getLabel().toUpperCase()
                        + " (" + solSnap.getTelegraphTicksRemaining() + "t)";
            }
            else
            {
                banner = solSnap.getPhase().getLabel() + " (" + solSnap.getHpPercent() + "%)";
            }
            Point txtLoc = Perspective.getCanvasTextLocation(
                    client, graphics, npc.getLocalLocation(), banner, npc.getLogicalHeight() + 30);
            HelperOverlayUtils.renderTextLocation(graphics, txtLoc, banner, hullColor, true);
        }
    }

    private void renderTacticalAndPrimaryTiles(
            Graphics2D graphics,
            WorldView worldView,
            FortisWaveHandler.WaveStateSnapshot snap)
    {
        FortisColosseumArenaSolver.GuidancePlan guidance = snap.getGuidance();
        if (guidance == null)
        {
            return;
        }

        WorldPoint primaryTemplate = guidance.getPrimaryClickTile();
        if (config.showDestackAndTrapTiles() && guidance.getSecondaryTiles() != null)
        {
            for (FortisColosseumArenaSolver.LabeledTile lt : guidance.getSecondaryTiles())
            {
                if (lt.getTemplateTile().equals(primaryTemplate))
                {
                    continue;
                }
                renderTemplateTile(graphics, worldView, lt.getTemplateTile(), TACTICAL_TILE_CYAN, 1, 20, lt.getLabel());
            }
        }

        if (primaryTemplate != null)
        {
            String label = guidance.getPrimaryClickLabel() != null ? guidance.getPrimaryClickLabel() : "CLICK";
            renderTemplateTile(graphics, worldView, primaryTemplate, PRIMARY_CLICK_GREEN, 3, 65, label);
        }
    }

    private void renderDangerTileSet(
            Graphics2D graphics,
            WorldView worldView,
            Collection<WorldPoint> templateTiles,
            Color color,
            String label)
    {
        if (templateTiles == null || templateTiles.isEmpty())
        {
            return;
        }
        for (WorldPoint tp : templateTiles)
        {
            renderTemplateTile(graphics, worldView, tp, color, 2, 70, label);
        }
    }

    private void renderNpcBadgesAndOrbs(
            Graphics2D graphics,
            WorldView worldView,
            FortisWaveHandler.WaveStateSnapshot snap)
    {
        Map<Integer, FortisWaveHandler.TrackedNpcInfo> trackedMap = new HashMap<>();
        for (FortisWaveHandler.TrackedNpcInfo info : snap.getTrackedNpcs())
        {
            trackedMap.put(info.getNpcIndex(), info);
        }

        int priorityIdx = snap.getGuidance() != null ? snap.getGuidance().getPriorityTargetNpcIndex() : -1;
        String priorityLabel = snap.getGuidance() != null ? snap.getGuidance().getTargetActionLabel() : null;

        for (NPC npc : worldView.npcs())
        {
            if (npc == null || npc.isDead())
            {
                continue;
            }
            FortisWaveHandler.TrackedNpcInfo info = trackedMap.get(npc.getIndex());
            if (info == null)
            {
                continue;
            }

            Color npcColor = colorForNpc(info.getNpcId(), npc.getIndex() == priorityIdx);
            Polygon hull = npc.getCanvasTilePoly();
            if (hull != null)
            {
                int stroke = npc.getIndex() == priorityIdx ? 3 : 2;
                int alpha = npc.getIndex() == priorityIdx ? 50 : 25;
                HelperOverlayUtils.renderPolygon(graphics, hull, npcColor, stroke, alpha);
            }

            String text = buildNpcLabel(info, npc.getIndex() == priorityIdx ? priorityLabel : null);
            if (text != null && !text.isEmpty())
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, npc.getLocalLocation(), text, npc.getLogicalHeight() + 20);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, text, npcColor, true);
            }
        }
    }

    private static String buildNpcLabel(FortisWaveHandler.TrackedNpcInfo info, String priorityLabel)
    {
        if (info.getNpcId() == FortisColosseumConstants.NPC_MANTICORE && info.getManticoreOrder() != null && !info.getManticoreOrder().isEmpty())
        {
            StringBuilder sb = new StringBuilder();
            if (priorityLabel != null)
            {
                sb.append(priorityLabel).append(" ");
            }
            sb.append("[");
            List<Prayer> order = info.getManticoreOrder();
            for (int i = 0; i < order.size(); i++)
            {
                if (i > 0) sb.append("-");
                sb.append(shortPrayerCode(order.get(i)));
            }
            sb.append("]");
            return sb.toString();
        }
        if (priorityLabel != null)
        {
            return priorityLabel;
        }
        if (info.getNpcId() == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return "1. MAGE";
        }
        if (info.getNpcId() == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return "2. RANGE";
        }
        if (info.getNpcId() == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return "3. MELEE";
        }
        if (info.getNpcId() == FortisColosseumConstants.NPC_HEALING_TOTEM)
        {
            return "TOTEM!";
        }
        return null;
    }

    private static String shortPrayerCode(Prayer p)
    {
        if (p == Prayer.PROTECT_FROM_MAGIC) return "M";
        if (p == Prayer.PROTECT_FROM_MISSILES) return "R";
        if (p == Prayer.PROTECT_FROM_MELEE) return "X";
        return "?";
    }

    private static Color colorForNpc(int npcId, boolean isPriority)
    {
        if (npcId == FortisColosseumConstants.NPC_HEALING_TOTEM)
        {
            return Color.MAGENTA;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return Color.CYAN;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return Color.GREEN;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return new Color(255, 95, 95);
        }
        return isPriority ? PRIMARY_CLICK_GREEN : Color.YELLOW;
    }

    private void renderTemplateTile(
            Graphics2D graphics,
            WorldView worldView,
            WorldPoint templatePoint,
            Color color,
            int strokeWidth,
            int fillAlpha,
            String label)
    {
        Collection<WorldPoint> instances = WorldPoint.toLocalInstance(worldView, templatePoint);
        if (instances == null)
        {
            return;
        }
        for (WorldPoint instanceWp : instances)
        {
            LocalPoint lp = LocalPoint.fromWorld(worldView, instanceWp);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly == null)
            {
                continue;
            }
            HelperOverlayUtils.renderPolygon(graphics, poly, color, strokeWidth, fillAlpha);
            if (label != null && !label.isEmpty())
            {
                Point txtLoc = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
                HelperOverlayUtils.renderTextLocation(graphics, txtLoc, label, color, true);
            }
        }
    }
}
