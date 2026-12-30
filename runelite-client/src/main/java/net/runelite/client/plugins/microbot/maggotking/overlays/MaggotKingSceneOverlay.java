package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingArenaSolver;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingCombatTracker;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingConfig;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingIds;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingPlugin;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingStep;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.Stroke;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 3D scene overlay highlighting pre-fight travel targets (portal, rockslide, pillar rubble,
 * bullied Aranei scout, Sanguidae, Sangvesti bank chest space, quick-travel scouts, north vs
 * south bush shortcuts, lair entrance) and live boss hazards (3x4 slam zone, outer safe tiles,
 * carrion splatter, poisonous/sticky bile, larvae, best dodge tile, and corpse loot preference).
 */
public class MaggotKingSceneOverlay extends Overlay
{
    private static final Color COLOR_GREEN = new Color(60, 220, 110);
    private static final Color COLOR_RED = new Color(255, 70, 70);
    private static final Color COLOR_ORANGE = new Color(255, 165, 45);
    private static final Color COLOR_YELLOW = new Color(245, 225, 65);
    private static final Color COLOR_CYAN = new Color(75, 225, 255);
    private static final Color COLOR_POISON = new Color(110, 210, 45);

    private final Client client;
    private final MaggotKingPlugin plugin;
    private final MaggotKingConfig config;

    @Inject
    public MaggotKingSceneOverlay(Client client, MaggotKingPlugin plugin, MaggotKingConfig config)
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
        if (!config.showSceneOverlay())
        {
            return null;
        }

        if (plugin.isFightActive())
        {
            renderBossArena(graphics);
            return null;
        }

        MaggotKingStep step = plugin.getCurrentStep();
        if (step == MaggotKingStep.LOOT_CORPSE)
        {
            renderCorpse(graphics);
            return null;
        }

        renderPreFightAndTravel(graphics, step);
        return null;
    }

    private void renderPreFightAndTravel(Graphics2D graphics, MaggotKingStep step)
    {
        // Vampyrium portal at Castle Drakan
        if (step == MaggotKingStep.ENTER_VAMPYRIUM_PORTAL)
        {
            renderObjects(graphics, plugin.getPortalObjects(), COLOR_CYAN, "ENTER VAMPYRIUM");
        }

        // Rockslide shortcut (78 Agility down / 61 up)
        renderObjects(graphics, plugin.getRockslideObjects(), COLOR_CYAN, "ROCKSLIDE (78 Agil)");

        // Aranei scout rescue SE of Sangvesti
        if (!plugin.isScoutUnlocked())
        {
            boolean hasSanguidae = !plugin.getSanguidaeNpcs().isEmpty();
            for (NPC sang : plugin.getSanguidaeNpcs())
            {
                renderNpcBox(graphics, sang, COLOR_RED, "TYPELESS DMG");
            }
            NPC scout = plugin.getBulliedScoutNpc();
            if (scout != null)
            {
                renderNpcBox(
                        graphics,
                        scout,
                        hasSanguidae ? COLOR_ORANGE : COLOR_GREEN,
                        hasSanguidae ? "RESCUE SCOUT" : "TALK TO UNLOCK!"
                );
            }
        }

        // Sangvesti Bank Chest space vs built bank chest + prayer altar
        if (!plugin.isBankChestBuilt())
        {
            renderObjects(graphics, plugin.getBankChestSpaceObjects(), COLOR_GREEN, "BUILD (70 CON)");
        }
        else
        {
            renderObjects(graphics, plugin.getBuiltBankChestObjects(), COLOR_GREEN, "BANK CHEST");
            renderObjects(graphics, plugin.getAltarObjects(), COLOR_CYAN, "ALTAR");
        }

        // Optional 73 Agility Pillar rubble
        if (config.includePillarShortcutStep() && !plugin.isPillarRubbleCleared())
        {
            renderObjects(graphics, plugin.getPillarRubbleObjects(), COLOR_ORANGE, "MINE RUBBLE (73 Agil)");
        }

        // Post-rescue quick travel scouts
        if (plugin.isScoutUnlocked())
        {
            NPC west = plugin.getWestScoutNpc();
            if (west != null)
            {
                renderNpcBox(graphics, west, COLOR_GREEN, "FOLLOW -> EAST");
            }
            NPC east = plugin.getEastScoutNpc();
            if (east != null)
            {
                String eastLabel = step == MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST ? "SANGVESTI -> BUILD" : "SANGVESTI / MORY";
                renderNpcBox(graphics, east, COLOR_CYAN, eastLabel);
            }
        }

        // Bush shortcuts: Northern bush (green) vs Southern bush (red skip)
        renderObjects(graphics, plugin.getNorthBushObjects(), COLOR_GREEN, "USE NORTH BUSH");
        renderObjects(graphics, plugin.getSouthBushObjects(), COLOR_RED, "SKIP - FERAL VYRE");

        // Darkwood trees lair entrance
        if (step == MaggotKingStep.TRAVEL_TO_LAIR || step == MaggotKingStep.RECOVER_GRAVESTONE)
        {
            renderObjects(graphics, plugin.getLairDoorObjects(), COLOR_CYAN, "ENTER LAIR");
        }

        // Gravestone helper NPCs at Castle Drakan portal
        if (step == MaggotKingStep.RECOVER_GRAVESTONE)
        {
            for (NPC helper : plugin.getDeathHelperNpcs())
            {
                renderNpcBox(graphics, helper, COLOR_ORANGE, "MOVE GRAVE (50k)");
            }
        }
    }

    private static final class TileLabel
    {
        final String text;
        final Color color;

        TileLabel(String text, Color color)
        {
            this.text = text;
            this.color = color;
        }
    }

    private void renderBossArena(Graphics2D graphics)
    {
        int tick = plugin.getTotalTicks();
        MaggotKingCombatTracker tracker = plugin.getCombatTracker();
        NPC boss = plugin.getBossNpc();
        Player local = client.getLocalPlayer();

        MaggotKingArenaSolver.MeleeSlamZones slamZones = null;
        boolean slamWindingUp = tracker.isMeleeSlamWindingUp(tick);
        int slamTicks = tracker.getMeleeSlamTicksRemaining(tick);
        boolean inSlamDanger = plugin.isPlayerInSlamDanger();

        // Boss outline / tile label
        if (boss != null)
        {
            boolean prayOff = tracker.isPrayOffActive(tick);
            boolean punish = tracker.isMeleePunishWindowActive(tick);
            Color bossColor;
            String bossLabel;
            if (prayOff)
            {
                bossColor = COLOR_RED;
                bossLabel = "PRAY OFF!";
            }
            else if (inSlamDanger)
            {
                bossColor = COLOR_RED;
                if (slamWindingUp)
                {
                    bossLabel = slamTicks > 0 ? "DODGE NOW! (" + slamTicks + "t)" : "SLAM HIT!";
                }
                else
                {
                    bossLabel = "DODGE SIDE!";
                }
            }
            else if (punish)
            {
                bossColor = COLOR_ORANGE;
                bossLabel = "PUNISH CRUSH!";
            }
            else
            {
                bossColor = COLOR_CYAN;
                bossLabel = boss.getName();
            }
            renderNpcBox(graphics, boss, bossColor, bossLabel);

            if (tracker.isMeleeSlamThreatActive(tick) && local != null)
            {
                slamZones = MaggotKingArenaSolver.computeMeleeSlamZones(
                        boss.getWorldLocation(), MaggotKingIds.BOSS_SIZE, local.getWorldLocation());
            }
        }

        MaggotKingArenaSolver.CarrionZones carrionZones =
                MaggotKingArenaSolver.computeCarrionZones(plugin.getActiveCarrionHazards());
        Map<WorldPoint, Integer> centerTicks =
                MaggotKingArenaSolver.computeCenterRemainingTicks(plugin.getActiveCarrionHazards());
        Set<WorldPoint> incomingBile = plugin.getActiveIncomingBileTiles();
        MaggotKingArenaSolver.SafeTileRecommendation rec = plugin.getRecommendedTileRecommendation();
        WorldPoint safeTile = rec != null ? rec.getTargetTile() : plugin.getRecommendedSafeTile();
        boolean singleMeleeTarget = rec != null
                && (rec.getReason() == MaggotKingArenaSolver.RecommendationReason.MELEE_SAFE
                || rec.getReason() == MaggotKingArenaSolver.RecommendationReason.MELEE_START_EDGE);
        Set<WorldPoint> walkableTiles = plugin.getWalkableArenaTiles();
        boolean filterWalkable = walkableTiles != null && !walkableTiles.isEmpty();
        Set<WorldPoint> landedLarvae = plugin.getLandedLarvaTiles();

        Color recColor = COLOR_GREEN;
        String recLabel = "MOVE HERE";
        if (rec != null)
        {
            if (!rec.isClean())
            {
                recColor = COLOR_ORANGE;
                recLabel = "FALLBACK";
            }
            else if (rec.getReason() == MaggotKingArenaSolver.RecommendationReason.MELEE_SAFE)
            {
                recColor = COLOR_GREEN;
                recLabel = "SAFE TILE";
            }
            else if (rec.getReason() == MaggotKingArenaSolver.RecommendationReason.MELEE_START_EDGE)
            {
                recColor = COLOR_CYAN;
                recLabel = "MELEE START";
            }
            else if (rec.getReason() == MaggotKingArenaSolver.RecommendationReason.BILE_DODGE)
            {
                recColor = COLOR_CYAN;
                recLabel = "WALK HERE";
            }
            else if (rec.getReason() == MaggotKingArenaSolver.RecommendationReason.BILE_BAIT_POSITION)
            {
                recColor = COLOR_CYAN;
                recLabel = "BAIT HERE";
            }
        }

        // Build winning single label per tile in strict priority order so text never overlaps
        Map<WorldPoint, TileLabel> labels = new LinkedHashMap<>();

        // Priority 1: Big carrion -25 centers
        for (WorldPoint wp : carrionZones.getCenterTiles())
        {
            int rem = centerTicks.getOrDefault(wp, 0);
            String text = rem > 0 ? "-25 (" + rem + "t)" : "-25";
            labels.putIfAbsent(wp, new TileLabel(text, COLOR_RED));
        }
        // Priority 2: Single recommended walk tile
        if (safeTile != null)
        {
            labels.putIfAbsent(safeTile, new TileLabel(recLabel, recColor));
        }
        // Priority 3: Active melee slam wind-up (draw label once on player or center tile)
        if (slamZones != null && slamWindingUp && !slamZones.getSlamDangerTiles().isEmpty())
        {
            String slamText = slamTicks > 0 ? "SLAM " + slamTicks + "t" : "SLAM HIT!";
            Set<WorldPoint> slamDangerTiles = slamZones.getSlamDangerTiles();
            WorldPoint slamLabelTile = null;
            if (local != null && local.getWorldLocation() != null && slamDangerTiles.contains(local.getWorldLocation()))
            {
                slamLabelTile = local.getWorldLocation();
            }
            else if (boss != null && boss.getWorldLocation() != null)
            {
                WorldPoint center = new WorldPoint(
                        boss.getWorldLocation().getX() + (MaggotKingIds.BOSS_SIZE / 2),
                        boss.getWorldLocation().getY() - 2,
                        boss.getWorldLocation().getPlane());
                slamLabelTile = slamDangerTiles.contains(center) ? center : slamDangerTiles.iterator().next();
            }
            else
            {
                slamLabelTile = slamDangerTiles.iterator().next();
            }
            labels.putIfAbsent(slamLabelTile, new TileLabel(slamText, COLOR_RED));
        }
        // Priority 4: Outer melee safe columns (de-cluttered when guiding to ONE SAFE TILE)
        if (slamZones != null && !singleMeleeTarget)
        {
            for (WorldPoint wp : slamZones.getMeleeAttackSafeTiles())
            {
                if (filterWalkable && !walkableTiles.contains(wp))
                {
                    continue;
                }
                if (landedLarvae != null && landedLarvae.contains(wp))
                {
                    continue;
                }
                labels.putIfAbsent(wp, new TileLabel("MELEE SAFE", COLOR_GREEN));
            }
        }
        // Priority 5: Incoming bile globules
        for (WorldPoint wp : incomingBile)
        {
            labels.putIfAbsent(wp, new TileLabel("INCOMING", COLOR_YELLOW));
        }
        // Priority 6: Sticky bile (hidden text when immune)
        if (!plugin.isStickyImmune())
        {
            for (WorldPoint wp : plugin.getStickyBileTiles())
            {
                labels.putIfAbsent(wp, new TileLabel("STICKY", COLOR_YELLOW));
            }
        }
        // Priority 7: Poisonous bile (hidden text when immune)
        if (!plugin.isPoisonImmune())
        {
            for (WorldPoint wp : plugin.getPoisonousBileTiles())
            {
                labels.putIfAbsent(wp, new TileLabel("POISON", COLOR_POISON));
            }
        }
        // Priority 8: Carrion splatter -10
        for (WorldPoint wp : carrionZones.getSplatterTiles())
        {
            labels.putIfAbsent(wp, new TileLabel("-10", COLOR_ORANGE));
        }

        // Render tile polygons bottom-up (lowest visual urgency to highest)
        for (WorldPoint wp : carrionZones.getSplatterTiles())
        {
            renderWorldTile(graphics, wp, COLOR_ORANGE, 1, 30, null);
        }
        for (WorldPoint wp : plugin.getPoisonousBileTiles())
        {
            if (plugin.isPoisonImmune())
            {
                renderWorldTile(graphics, wp, COLOR_POISON, 1, 18, null);
            }
            else
            {
                renderWorldTile(graphics, wp, COLOR_POISON, 2, 60, null);
            }
        }
        for (WorldPoint wp : plugin.getStickyBileTiles())
        {
            if (plugin.isStickyImmune())
            {
                renderWorldTile(graphics, wp, COLOR_YELLOW, 1, 18, null);
            }
            else
            {
                renderWorldTile(graphics, wp, COLOR_YELLOW, 2, 65, null);
            }
        }
        if (!incomingBile.isEmpty())
        {
            int incomingAlpha = 35 + (int) (HelperOverlayUtils.getAlphaTime() * 30);
            for (WorldPoint wp : incomingBile)
            {
                renderWorldTile(graphics, wp, COLOR_YELLOW, 2, incomingAlpha, null);
            }
        }
        if (slamZones != null)
        {
            Set<WorldPoint> meleeDepth1 = slamZones.getMeleeAttackSafeTiles();
            for (WorldPoint wp : slamZones.getOuterSafeTiles())
            {
                if (filterWalkable && !walkableTiles.contains(wp))
                {
                    continue;
                }
                if (landedLarvae != null && landedLarvae.contains(wp))
                {
                    continue;
                }
                if (singleMeleeTarget)
                {
                    if (!wp.equals(safeTile))
                    {
                        renderWorldTile(graphics, wp, COLOR_GREEN, 1, 18, null);
                    }
                }
                else if (meleeDepth1.contains(wp))
                {
                    renderWorldTile(graphics, wp, COLOR_GREEN, 2, 38, null);
                }
                else
                {
                    renderWorldTile(graphics, wp, COLOR_GREEN, 1, 14, null);
                }
            }
            if (slamWindingUp)
            {
                int slamAlpha = 70 + (int) (HelperOverlayUtils.getAlphaTime() * 35);
                for (WorldPoint wp : slamZones.getSlamDangerTiles())
                {
                    renderWorldTile(graphics, wp, COLOR_RED, 2, slamAlpha, null);
                }
            }
            else
            {
                for (WorldPoint wp : slamZones.getSlamDangerTiles())
                {
                    renderWorldTile(graphics, wp, COLOR_RED, 1, 18, null);
                }
            }
        }
        if (safeTile != null)
        {
            int recAlpha = 80 + (int) (HelperOverlayUtils.getAlphaTime() * 35);
            renderWorldTile(graphics, safeTile, recColor, 3, recAlpha, null);
            if (config.showSafeTileGuideLine() && local != null)
            {
                renderGuideLine(graphics, local.getLocalLocation(), safeTile, recColor);
            }
        }
        for (WorldPoint wp : carrionZones.getCenterTiles())
        {
            renderWorldTile(graphics, wp, COLOR_RED, 2, 95, null);
        }

        // Render winning deduplicated label once per tile
        for (Map.Entry<WorldPoint, TileLabel> entry : labels.entrySet())
        {
            TileLabel tileLabel = entry.getValue();
            renderWorldTileLabel(graphics, entry.getKey(), tileLabel.text, tileLabel.color);
        }

        // Ur-maggot larvae (offset landed STEP OFF! higher so tile text never collides)
        for (NPC larva : plugin.getLarvaeNpcs())
        {
            if (larva == null)
            {
                continue;
            }
            boolean airborne = larva.getAnimation() == MaggotKingIds.ANIM_LARVA_FLY;
            renderNpcBox(
                    graphics,
                    larva,
                    airborne ? COLOR_CYAN : COLOR_RED,
                    airborne ? "BOW 1-HIT!" : "STEP OFF!",
                    airborne ? 25 : 45
            );
        }

        // Loud 2H Bow full-inventory warning directly above the player
        if (plugin.getMicroAssistController().isLastSwitchBlockedTwoHanded() && local != null)
        {
            String warn = "FREE 1 SLOT FOR 2H BOW!";
            Point loc = local.getCanvasTextLocation(graphics, warn, local.getLogicalHeight() + 40);
            if (loc != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, loc, warn, COLOR_RED, true);
            }
        }
    }

    private void renderCorpse(Graphics2D graphics)
    {
        NPC corpse = plugin.getCorpseNpc();
        if (corpse == null)
        {
            return;
        }
        int respawn = plugin.getCombatTracker().getTicksUntilRespawn(plugin.getTotalTicks());
        String pref = config.corpseLootPreference().getMenuOption();
        String label = respawn >= 0 ? pref + " (" + respawn + "t)" : pref;
        renderNpcBox(graphics, corpse, COLOR_GREEN, label);
    }

    private void renderObjects(Graphics2D graphics, Set<TileObject> objects, Color color, String label)
    {
        if (objects == null || objects.isEmpty())
        {
            return;
        }
        for (TileObject obj : objects)
        {
            if (obj == null)
            {
                continue;
            }
            Shape clickbox = obj.getClickbox();
            if (clickbox != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, clickbox, color, 2, 45);
            }
            Point loc = obj.getCanvasTextLocation(graphics, label, 40);
            if (loc != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, loc, label, color, true);
            }
        }
    }

    private void renderNpcBox(Graphics2D graphics, NPC npc, Color color, String label)
    {
        renderNpcBox(graphics, npc, color, label, 25);
    }

    private void renderNpcBox(Graphics2D graphics, NPC npc, Color color, String label, int zOffset)
    {
        if (npc == null)
        {
            return;
        }
        Shape hull = npc.getConvexHull();
        if (hull != null)
        {
            HelperOverlayUtils.renderPolygon(graphics, hull, color, 2, 35);
        }
        if (label != null && !label.isEmpty())
        {
            Point loc = npc.getCanvasTextLocation(graphics, label, npc.getLogicalHeight() + zOffset);
            if (loc != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, loc, label, color, true);
            }
        }
    }

    private void renderGuideLine(Graphics2D graphics, LocalPoint fromLocal, WorldPoint toWorld, Color color)
    {
        if (fromLocal == null || toWorld == null)
        {
            return;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        LocalPoint toLocal = LocalPoint.fromWorld(wv, toWorld);
        if (toLocal == null)
        {
            return;
        }
        Point start = Perspective.localToCanvas(client, fromLocal, wv.getPlane());
        Point end = Perspective.localToCanvas(client, toLocal, wv.getPlane());
        if (start == null || end == null)
        {
            return;
        }
        Stroke originalStroke = graphics.getStroke();
        try
        {
            float[] dash = {8f, 5f};
            graphics.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f));
            graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 210));
            graphics.drawLine(start.getX(), start.getY(), end.getX(), end.getY());
            graphics.fillOval(end.getX() - 4, end.getY() - 4, 8, 8);
        }
        finally
        {
            graphics.setStroke(originalStroke);
        }
    }

    private void renderWorldTile(Graphics2D graphics, WorldPoint wp, Color color, int strokeWidth, int alpha, String label)
    {
        if (wp == null)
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
        HelperOverlayUtils.renderPolygon(graphics, poly, color, strokeWidth, alpha);
        if (label != null && !label.isEmpty())
        {
            Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
            if (txt != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, true);
            }
        }
    }

    private void renderWorldTileLabel(Graphics2D graphics, WorldPoint wp, String label, Color color)
    {
        if (wp == null || label == null || label.isEmpty())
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
        Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
        if (txt != null)
        {
            HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, true);
        }
    }
}
