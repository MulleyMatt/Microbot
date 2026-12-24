package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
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

        // Boss outline / tile label
        if (boss != null)
        {
            boolean prayOff = tracker.isPrayOffActive(tick);
            boolean punish = tracker.isMeleePunishWindowActive(tick);
            Color bossColor = prayOff ? COLOR_RED : punish ? COLOR_ORANGE : COLOR_CYAN;
            String bossLabel = prayOff ? "PRAY OFF!" : punish ? "PUNISH CRUSH!" : boss.getName();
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
        WorldPoint safeTile = plugin.getRecommendedSafeTile();

        // Build winning single label per tile in strict priority order so text never overlaps
        Map<WorldPoint, TileLabel> labels = new LinkedHashMap<>();

        // Priority 1: Big carrion -25 centers
        for (WorldPoint wp : carrionZones.getCenterTiles())
        {
            int rem = centerTicks.getOrDefault(wp, 0);
            String text = rem > 0 ? "-25 (" + rem + "t)" : "-25";
            labels.putIfAbsent(wp, new TileLabel(text, COLOR_RED));
        }
        // Priority 2: Best safe dodge tile
        if (safeTile != null)
        {
            labels.putIfAbsent(safeTile, new TileLabel("MOVE HERE", COLOR_GREEN));
        }
        // Priority 3: Active melee slam wind-up
        if (slamZones != null && slamWindingUp)
        {
            String slamText = "SLAM " + slamTicks + "t";
            for (WorldPoint wp : slamZones.getSlamDangerTiles())
            {
                labels.putIfAbsent(wp, new TileLabel(slamText, COLOR_RED));
            }
        }
        // Priority 4: Outer melee safe columns
        if (slamZones != null)
        {
            for (WorldPoint wp : slamZones.getOuterSafeTiles())
            {
                labels.putIfAbsent(wp, new TileLabel("SAFE", COLOR_GREEN));
            }
        }
        // Priority 5: Sticky bile (hidden text when immune)
        if (!plugin.isStickyImmune())
        {
            for (WorldPoint wp : plugin.getStickyBileTiles())
            {
                labels.putIfAbsent(wp, new TileLabel("STICKY", COLOR_YELLOW));
            }
        }
        // Priority 6: Poisonous bile (hidden text when immune)
        if (!plugin.isPoisonImmune())
        {
            for (WorldPoint wp : plugin.getPoisonousBileTiles())
            {
                labels.putIfAbsent(wp, new TileLabel("POISON", COLOR_POISON));
            }
        }
        // Priority 7: Carrion splatter -10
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
        if (slamZones != null)
        {
            for (WorldPoint wp : slamZones.getOuterSafeTiles())
            {
                renderWorldTile(graphics, wp, COLOR_GREEN, 2, 40, null);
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
            renderWorldTile(graphics, safeTile, COLOR_GREEN, 2, 90, null);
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

        // Ur-maggot larvae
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
                    airborne ? "BOW 1-HIT!" : "STEP OFF!"
            );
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
            Point loc = npc.getCanvasTextLocation(graphics, label, npc.getLogicalHeight() + 25);
            if (loc != null)
            {
                HelperOverlayUtils.renderTextLocation(graphics, loc, label, color, true);
            }
        }
    }

    private void renderWorldTile(Graphics2D graphics, WorldPoint wp, Color color, int strokeWidth, int alpha, String label)
    {
        if (wp == null)
        {
            return;
        }
        LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), wp);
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
        LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), wp);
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
