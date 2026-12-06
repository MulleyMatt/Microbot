package net.runelite.client.plugins.microbot.bloodmoonrises.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver.DrakanDodgePlan;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesPlugin;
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
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 3D Scene overlay (ABOVE_SCENE) covering all 11 Blood Moon Rises combat & hazard sections.
 */
public class BloodMoonRisesSceneOverlay extends Overlay
{
    private static final Color CYAN_MELEE = new Color(240, 240, 240);
    private static final Color GREEN_RANGED = new Color(0, 225, 110);
    private static final Color BLUE_MAGIC = new Color(70, 165, 255);
    private static final Color AMBER_WARN = new Color(255, 165, 0);

    private final Client client;
    private final BloodMoonRisesPlugin plugin;
    private final BloodMoonRisesConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    public BloodMoonRisesSceneOverlay(
            Client client,
            BloodMoonRisesPlugin plugin,
            BloodMoonRisesConfig config,
            ModelOutlineRenderer modelOutlineRenderer)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.modelOutlineRenderer = modelOutlineRenderer;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        BloodMoonRisesEncounter encounter = plugin.getActiveEncounter();
        if (encounter == BloodMoonRisesEncounter.NONE)
        {
            if (plugin.isPostKillPrayerReminder())
            {
                renderPlayerLabel(graphics, "TURN OFF PRAYERS!", Color.YELLOW);
            }
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(config.fontType().getFont());

        if (config.showTrueTiles())
        {
            Player local = client.getLocalPlayer();
            if (local != null && local.getWorldLocation() != null)
            {
                renderTile(graphics, local.getWorldLocation(), new Color(0, 210, 255), 2, 20, null);
            }
        }

        switch (encounter)
        {
            case DRAKAN_FIGHT:
                if (config.highlightDrakan())
                {
                    renderDrakanScene(graphics);
                }
                break;
            case WYRD_FIGHT:
                if (config.highlightWyrd())
                {
                    renderWyrdScene(graphics);
                }
                break;
            case THEATRE_GAUNTLET:
                if (config.highlightTheatre())
                {
                    renderTheatreScene(graphics);
                }
                break;
            case DEFENDING_IVAN:
            case CROMBWICK_MANOR:
            case PATERDOMUS_MONKS:
            case DAEYALT_REFINERY:
                if (config.highlightEarlyQuestFights())
                {
                    renderEarlyFightsScene(graphics);
                }
                break;
            case CASTLE_DRAKAN_HAZARDS:
            case SANGVESTI_PURSUIT:
                if (config.highlightCastleAndSangvesti())
                {
                    renderCastleAndSangvestiScene(graphics);
                }
                break;
            case SOTFA_FOREST:
                if (config.highlightSotfaForest())
                {
                    renderSotfaScene(graphics);
                }
                break;
            case DRAKANS_SIEGE:
                if (config.highlightSiegeDefence())
                {
                    renderSiegeScene(graphics);
                }
                break;
            default:
                break;
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderDrakanScene(Graphics2D graphics)
    {
        NPC drakan = plugin.getDrakanNpc();
        boolean dodgeWindowActive = plugin.isDrakanDodgeWindowActive();
        DrakanComboPhase comboPhase = plugin.getDrakanComboPhase();
        DrakanDodgePlan plan = plugin.getDrakanDodgePlan();
        List<DrakanComboStep> queue = plugin.getDrakanComboQueueSnapshot();

        if (drakan != null)
        {
            Color bossColor = dodgeWindowActive ? Color.RED : new Color(255, 80, 120);
            modelOutlineRenderer.drawOutline(drakan, config.outlineWidth(), bossColor, 2);
            if (config.showTrueTiles() && drakan.getWorldLocation() != null)
            {
                renderFootprint(graphics, drakan.getWorldLocation(), 2, bossColor, null);
            }

            if (dodgeWindowActive && plan != null)
            {
                int stepNum = Math.max(1, plugin.getDrakanComboCompletedSteps() + 1);
                int total = Math.max(stepNum, plugin.getDrakanComboTotalSteps());
                Color labelColor = plan.isStayAdjacent() ? new Color(0, 225, 255) : config.safeTileColor();
                String bossText = "CLICK NOW! (" + stepNum + "/" + total + ") " + plan.getActionHint();
                renderNpcLabel(graphics, drakan, bossText, labelColor);
            }
            else if (comboPhase == DrakanComboPhase.TELEGRAPHING)
            {
                String seq = BloodMoonRisesCombatSolver.formatDrakanComboSequence(queue);
                String waitText = seq.isEmpty() ? "WAIT FOR RED GLOW" : "WAIT: " + seq;
                renderNpcLabel(graphics, drakan, waitText, Color.YELLOW);
            }
            else if (plugin.getDrakanCleaveType() != BloodMoonRisesEncounter.DrakanCleaveType.NONE)
            {
                String cleaveText = plugin.getDrakanCleaveType().getCallout()
                        + " (" + plugin.getDrakanCleaveTicks() + "T)";
                renderNpcLabel(graphics, drakan, cleaveText, Color.RED);
            }
            else if (plugin.getDrakanMagicThreatTicks() > 0)
            {
                renderNpcLabel(graphics, drakan, "4x BLOOD BOLT - PRAY MAGIC!", Color.MAGENTA);
            }
        }

        if (dodgeWindowActive && plan != null)
        {
            renderTileCollection(graphics, plan.getDangerLaneTiles(), config.dangerTileColor(), 2, 38, null);

            WorldPoint targetTile = plan.getPrimarySafeTile();
            if (targetTile != null)
            {
                if (plan.isStayAdjacent())
                {
                    renderTile(graphics, targetTile, new Color(0, 225, 255), 4, 80, "STAY (SLAM)");
                }
                else
                {
                    double pulse = (Math.sin(System.currentTimeMillis() / 90.0) + 1.0) / 2.0;
                    int fillAlpha = (int) (70 + pulse * 45);
                    renderTile(graphics, targetTile, config.safeTileColor(), 4, fillAlpha, "CLICK!");
                }
            }

            renderDrakanTimingBar(graphics, plan);
        }

        renderTileCollection(graphics, plugin.getDrakanSparkleTiles(), Color.CYAN, 2, 45, "SPARKLE");
        renderTileCollection(graphics, plugin.getDrakanCleaveDangerTiles(), config.dangerTileColor(), 2, 55, null);
        renderTileCollection(graphics, plugin.getDrakanCleaveSafeTiles(), config.safeTileColor(), 3, 60, "SAFE");
        renderTileCollection(graphics, plugin.getDrakanDashSafeTiles(), config.safeTileColor(), 3, 55, "DASH SAFE");
        renderTileCollection(graphics, plugin.getDrakanBloodPools(), config.dangerTileColor(), 2, 65, "POOL");

        for (Map.Entry<WorldPoint, Integer> entry : plugin.getLightningShadowTiles().entrySet())
        {
            renderTile(graphics, entry.getKey(), AMBER_WARN, 3, 65, "LIGHTNING");
        }

        for (NPC wave : plugin.getDrakanBloodWaves())
        {
            if (wave != null && wave.getWorldLocation() != null)
            {
                modelOutlineRenderer.drawOutline(wave, 2, config.dangerTileColor(), 1);
                renderTile(graphics, wave.getWorldLocation(), config.dangerTileColor(), 2, 55, "RUN STRAIGHT");
            }
        }
    }

    private void renderDrakanTimingBar(Graphics2D graphics, DrakanDodgePlan plan)
    {
        Player local = client.getLocalPlayer();
        if (local == null || plan == null)
        {
            return;
        }
        String label = plan.isStayAdjacent() ? "SLAM: STAY!" : "CLICK! " + plan.getActionHint();
        Point anchor = local.getCanvasTextLocation(graphics, label, local.getLogicalHeight() + 68);
        if (anchor == null)
        {
            return;
        }

        long elapsedMs = System.currentTimeMillis() - plugin.getDrakanComboBeatStartMillis();
        double frac = BloodMoonRisesCombatSolver.computeTickWindowFractionRemaining(
                elapsedMs, plugin.getDrakanComboWindowDurationMs());

        int barWidth = 84;
        int barHeight = 10;
        int textWidth = graphics.getFontMetrics().stringWidth(label);
        int centerX = anchor.getX() + textWidth / 2;
        int barX = centerX - barWidth / 2;
        int barY = anchor.getY() + 4;

        Color barColor;
        if (plan.isStayAdjacent())
        {
            barColor = new Color(0, 225, 255);
        }
        else if (frac > 0.45)
        {
            barColor = config.safeTileColor();
        }
        else if (frac > 0.20)
        {
            barColor = new Color(255, 210, 0);
        }
        else
        {
            barColor = Color.RED;
        }

        HelperOverlayUtils.renderTextLocation(graphics, anchor, label, barColor, true);

        graphics.setColor(new Color(0, 0, 0, 190));
        graphics.fillRect(barX, barY, barWidth, barHeight);

        int fillWidth = Math.max(0, Math.min(barWidth - 2, (int) Math.round((barWidth - 2) * frac)));
        if (fillWidth > 0)
        {
            graphics.setColor(barColor);
            graphics.fillRect(barX + 1, barY + 1, fillWidth, barHeight - 2);
        }

        graphics.setColor(Color.WHITE);
        graphics.drawRect(barX, barY, barWidth, barHeight);
    }

    private void renderWyrdScene(Graphics2D graphics)
    {
        NPC wyrd = plugin.getWyrdNpc();
        if (wyrd != null)
        {
            Color color = plugin.getWyrdScreechTicks() > 0 || plugin.isWyrdBloodPoolPhaseActive()
                    ? Color.RED
                    : new Color(0, 200, 255);
            modelOutlineRenderer.drawOutline(wyrd, config.outlineWidth(), color, 2);
            if (config.showTrueTiles() && wyrd.getWorldLocation() != null)
            {
                renderFootprint(graphics, wyrd.getWorldLocation(), 3, color, null);
            }
            renderNpcLabel(graphics, wyrd, plugin.getWyrdCycleStep().getCallout(), color);
        }

        if (plugin.getWyrdSlamSafeTile() != null)
        {
            renderTile(graphics, plugin.getWyrdSlamSafeTile(), config.safeTileColor(), 3, 75, "1T DODGE");
        }
        renderTileCollection(graphics, plugin.getWyrdBloodPools(), config.dangerTileColor(), 2, 65, null);
        renderTileCollection(graphics, plugin.getWyrdEscapeTiles(), config.safeTileColor(), 2, 55, "ESCAPE");
    }

    private void renderTheatreScene(Graphics2D graphics)
    {
        for (NPC n : plugin.getTheatreMeleeNylocas())
        {
            outlineNpc(graphics, n, CYAN_MELEE, "MELEE");
        }
        for (NPC n : plugin.getTheatreRangedNylocas())
        {
            outlineNpc(graphics, n, GREEN_RANGED, "RANGED");
        }
        for (NPC n : plugin.getTheatreMagicNylocas())
        {
            outlineNpc(graphics, n, BLUE_MAGIC, "MAGIC");
        }
        if (plugin.getMaidenNpc() != null)
        {
            modelOutlineRenderer.drawOutline(plugin.getMaidenNpc(), config.outlineWidth(), Color.RED, 2);
            renderNpcLabel(graphics, plugin.getMaidenNpc(), "PRAY MAGIC", Color.CYAN);
        }
        for (NPC healer : plugin.getMaidenHealers())
        {
            outlineNpc(graphics, healer, config.priorityTargetColor(), "KILL HEALER!");
        }
        for (NPC spawn : plugin.getMaidenBloodSpawns())
        {
            outlineNpc(graphics, spawn, AMBER_WARN, "BLOOD SPAWN");
        }
        renderTileCollection(graphics, plugin.getMaidenBloodPools(), config.dangerTileColor(), 2, 65, "BLOOD");

        if (plugin.getVasiliasNpc() != null)
        {
            Color c = plugin.getVasiliasStyle() == BloodMoonRisesEncounter.CombatStyle.MAGIC ? BLUE_MAGIC
                    : plugin.getVasiliasStyle() == BloodMoonRisesEncounter.CombatStyle.RANGED ? GREEN_RANGED : CYAN_MELEE;
            modelOutlineRenderer.drawOutline(plugin.getVasiliasNpc(), config.outlineWidth() + 1, c, 2);
            renderNpcLabel(graphics, plugin.getVasiliasNpc(),
                    "PRAY & HIT: " + plugin.getVasiliasStyle().getDisplayName().toUpperCase(), c);
        }
    }

    private void renderEarlyFightsScene(Graphics2D graphics)
    {
        if (plugin.getIvanDefenceNpc() != null)
        {
            modelOutlineRenderer.drawOutline(plugin.getIvanDefenceNpc(), 2, Color.GREEN, 1);
            renderNpcLabel(graphics, plugin.getIvanDefenceNpc(),
                    String.format("IVAN %.0f%%", plugin.getIvanHpPercent()), Color.GREEN);
        }
        for (NPC bv : plugin.getAcidicBloodvelds())
        {
            outlineNpc(graphics, bv, Color.RED, "KILL! EXPLODES ON IVAN");
        }
        for (NPC sent : plugin.getPrioritySentinels())
        {
            outlineNpc(graphics, sent, config.priorityTargetColor(), "SENTINEL (PRIORITY)");
        }
        for (NPC vyre : plugin.getVyrewatchNpcs())
        {
            outlineNpc(graphics, vyre, AMBER_WARN, "VYRE");
        }
        for (NPC monk : plugin.getZamorakMonks())
        {
            outlineNpc(graphics, monk, AMBER_WARN, "MONK");
        }
        for (WorldPoint orb : plugin.getRefineryBloodOrbs())
        {
            renderTileCollection(graphics, BloodMoonRisesCombatSolver.computeBloodOrbDangerTiles(orb, 2),
                    AMBER_WARN, 1, 20, null);
            renderTileCollection(graphics, BloodMoonRisesCombatSolver.computeBloodOrbDangerTiles(orb, 1),
                    config.dangerTileColor(), 2, 55, null);
            renderTile(graphics, orb, Color.RED, 3, 90, "ORB! 2T AWAY");
        }
    }

    private void renderCastleAndSangvestiScene(Graphics2D graphics)
    {
        for (NPC ven : plugin.getVenatorNpcs())
        {
            boolean screeching = plugin.getVenatorScreechTicks() > 0;
            outlineNpc(graphics, ven, screeching ? Color.RED : AMBER_WARN,
                    screeching ? "SCREECH - PRAY OFF!" : "VENATOR");
        }
        for (NPC sang : plugin.getSanguidaeNpcs())
        {
            outlineNpc(graphics, sang, Color.ORANGE, "SANGUIDAE");
        }
        for (NPC crow : plugin.getCrowNpcs())
        {
            outlineNpc(graphics, crow, plugin.isCrowEnraged() ? Color.RED : Color.YELLOW,
                    plugin.isCrowEnraged() ? "ENRAGED (PIERCES PRAYER)" : "CROW");
        }
        if (plugin.getSangvestiPursuer() != null)
        {
            outlineNpc(graphics, plugin.getSangvestiPursuer(), Color.RED, "PURSUING DRAKAN!");
        }
    }

    private void renderSotfaScene(Graphics2D graphics)
    {
        for (NPC vyre : plugin.getFeralVyres())
        {
            boolean healing = plugin.getHealingFeralVyreIndices().contains(vyre.getIndex());
            outlineNpc(graphics, vyre, healing ? config.priorityTargetColor() : AMBER_WARN,
                    healing ? "HEALING - SWITCH HERE!" : "FERAL VYRE");
        }
        for (NPC tree : plugin.getOddTrees())
        {
            outlineNpc(graphics, tree, config.dangerTileColor(), "ODD TREE (AVOID ADJACENT)");
        }
        for (NPC beast : plugin.getMaxillaBeasts())
        {
            Color c = plugin.getMaxillaThreatLevel() == MaxillaThreatLevel.SAFE ? AMBER_WARN : Color.RED;
            outlineNpc(graphics, beast, c, plugin.isRunEnabled() ? "TURN RUN OFF!" : "WALK ONLY");
        }
        for (NPC m : plugin.getForestMeleeNylocas())
        {
            outlineNpc(graphics, m, CYAN_MELEE, "MELEE");
        }
        for (NPC r : plugin.getForestRangedNylocas())
        {
            outlineNpc(graphics, r, GREEN_RANGED, "RANGED / SPINE");
        }
        for (NPC serpent : plugin.getBloodSerpents())
        {
            if (serpent == null || serpent.getWorldLocation() == null)
            {
                continue;
            }
            outlineNpc(graphics, serpent, config.priorityTargetColor(), "WRANGLE BEHIND");
            WorldPoint safeBack = BloodMoonRisesCombatSolver.computeBloodSerpentWrangleTile(
                    serpent.getWorldLocation(), serpent.getOrientation());
            WorldPoint biteFront = BloodMoonRisesCombatSolver.computeBloodSerpentBiteTile(
                    serpent.getWorldLocation(), serpent.getOrientation());
            renderTile(graphics, safeBack, config.safeTileColor(), 3, 70, "WRANGLE");
            renderTile(graphics, biteFront, config.dangerTileColor(), 2, 50, "BITE");
        }
    }

    private void renderSiegeScene(Graphics2D graphics)
    {
        for (NPC portal : plugin.getBridgePortals())
        {
            outlineNpc(graphics, portal, config.priorityTargetColor(), "SHOOT PORTAL");
        }
        for (NPC aranei : plugin.getInjuredAranei())
        {
            outlineNpc(graphics, aranei, config.safeTileColor(), "HEAL ARANEI");
        }
        renderTileCollection(graphics, plugin.getDamagedPillars(), AMBER_WARN, 3, 60, "REPAIR");
        renderTileCollection(graphics, plugin.getDamagedWindows(), AMBER_WARN, 3, 60, "REPAIR");
        renderTileCollection(graphics, plugin.getSiegeSupplyCrates(), Color.CYAN, 2, 40, "SUPPLIES");
    }

    private void outlineNpc(Graphics2D graphics, NPC npc, Color color, String label)
    {
        if (npc == null || npc.isDead())
        {
            return;
        }
        modelOutlineRenderer.drawOutline(npc, config.outlineWidth(), color, 1);
        renderNpcLabel(graphics, npc, label, color);
    }

    private void renderNpcLabel(Graphics2D graphics, NPC npc, String label, Color color)
    {
        if (npc == null || label == null || label.isEmpty())
        {
            return;
        }
        Point pt = npc.getCanvasTextLocation(graphics, label, npc.getLogicalHeight() + 25);
        HelperOverlayUtils.renderTextLocation(graphics, pt, label, color, true);
    }

    private void renderPlayerLabel(Graphics2D graphics, String label, Color color)
    {
        Player local = client.getLocalPlayer();
        if (local == null)
        {
            return;
        }
        Point pt = local.getCanvasTextLocation(graphics, label, local.getLogicalHeight() + 30);
        HelperOverlayUtils.renderTextLocation(graphics, pt, label, color, true);
    }

    private void renderTileCollection(
            Graphics2D graphics,
            Collection<WorldPoint> tiles,
            Color color,
            int stroke,
            int fillAlpha,
            String label)
    {
        if (tiles == null || tiles.isEmpty())
        {
            return;
        }
        for (WorldPoint wp : tiles)
        {
            renderTile(graphics, wp, color, stroke, fillAlpha, label);
        }
    }

    private void renderTile(
            Graphics2D graphics,
            WorldPoint wp,
            Color color,
            int stroke,
            int fillAlpha,
            String label)
    {
        if (wp == null || client == null)
        {
            return;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        LocalPoint lp = LocalPoint.fromWorld(wv, wp);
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
            Point textLoc = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
            HelperOverlayUtils.renderTextLocation(graphics, textLoc, label, color, true);
        }
    }

    private void renderFootprint(Graphics2D graphics, WorldPoint sw, int size, Color color, String label)
    {
        if (sw == null)
        {
            return;
        }
        for (int dx = 0; dx < size; dx++)
        {
            for (int dy = 0; dy < size; dy++)
            {
                renderTile(graphics, BloodMoonRisesCombatSolver.offsetTile(sw, dx, dy), color, 1, 12,
                        dx == 0 && dy == 0 ? label : null);
            }
        }
    }
}
