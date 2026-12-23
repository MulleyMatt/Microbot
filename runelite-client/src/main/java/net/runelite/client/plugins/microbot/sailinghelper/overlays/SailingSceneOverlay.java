package net.runelite.client.plugins.microbot.sailinghelper.overlays;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.sailinghelper.SailingChartingCatalog;
import net.runelite.client.plugins.microbot.sailinghelper.SailingCourierAdvisor;
import net.runelite.client.plugins.microbot.sailinghelper.SailingFetidPoolDetector;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperConfig;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperPlugin;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker;
import net.runelite.client.plugins.microbot.sailinghelper.SailingRouteStep;
import net.runelite.client.plugins.microbot.sailinghelper.SailingSnapshot;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialTracker;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.Stroke;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 3D scene overlay rendering Barracuda Trial course lines, rum/toad boats, toad pillars,
 * Wind Mote hotspots, sail trim & Wind Catcher highlights, Shipyard/NPC/Port targets,
 * nearby Sea Charting beacons, and Large Shipwreck salvage areas.
 */
public class SailingSceneOverlay extends Overlay
{
    private static final int MAX_VISIBLE_WAYPOINTS = 15;
    private static final int CHARTING_BEACON_RADIUS = 45;
    private static final int SALVAGE_AREA_SIZE = 15;

    private static final Color TRIAL_LINE_COLOR = new Color(0, 255, 140, 185);
    private static final Color NEXT_WAYPOINT_COLOR = new Color(255, 240, 40, 220);
    private static final Color WAYPOINT_COLOR = new Color(0, 200, 255, 145);
    private static final Color WIND_MOTE_COLOR = new Color(235, 85, 255, 210);
    private static final Color FETID_POOL_DODGE_COLOR = new Color(255, 130, 50, 200);
    private static final Color TARGET_HIGHLIGHT = new Color(0, 255, 180, 220);
    private static final Color PORT_HIGHLIGHT = new Color(255, 205, 65, 220);
    private static final Color WRECK_ACTIVE_COLOR = new Color(60, 235, 120, 200);
    private static final Color WRECK_STUMP_COLOR = new Color(165, 175, 185, 135);
    private static final Color IN_RANGE_AUTO_COLOR = new Color(65, 255, 130, 225);
    private static final double JUBBLY_OVERLAY_DISPLAY_RANGE = 28.0;
    private static final int RANGE_RING_SEGMENTS = 32;

    private final Client client;
    private final SailingHelperPlugin plugin;
    private final SailingHelperConfig config;

    @Inject
    public SailingSceneOverlay(Client client, SailingHelperPlugin plugin, SailingHelperConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (client == null || graphics == null || config == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }

        SailingSnapshot snap = plugin.getCurrentSnapshot();
        SailingRouteStep step = plugin.getCurrentAdvice() != null ? plugin.getCurrentAdvice().getStep() : null;
        WorldPoint playerWp = plugin.resolvePlayerWorldPoint();

        if (config.showTrialRouteOverlay())
        {
            renderTrialOverlay(graphics, snap);
        }

        if (config.showSceneHighlights())
        {
            renderBoatFacilityHighlights(graphics, snap);
            renderTargetNpcs(graphics, step);
            renderShipyardAndPortHighlights(graphics, step);
        }

        if (config.showChartingBeacons() && step != null && step.getPhaseNumber() <= 2 && playerWp != null)
        {
            renderChartingBeacons(graphics, playerWp);
        }

        if (config.showLargeShipwrecks() && (step == SailingRouteStep.PUSH_TO_55_LARGE_SALVAGE
                || (snap != null && snap.getSailingLevel() >= 53 && snap.getSailingLevel() < 55)))
        {
            renderLargeShipwrecks(graphics);
        }

        return null;
    }

    private void renderTrialOverlay(Graphics2D graphics, SailingSnapshot snap)
    {
        SailingTrialTracker tracker = plugin.getTrialTracker();
        SailingTrialTracker.TrialState trial = tracker.getCurrentTrial();
        if (trial == null)
        {
            return;
        }

        SailingTrialRoutes.TrialRoute route = tracker.getActiveRoute();
        if (route != null && !route.getInterpolatedPoints().isEmpty())
        {
            List<WorldPoint> allPoints = route.getInterpolatedPoints();
            int startIdx = Math.min(tracker.getVisibleAheadStartIndex(), allPoints.size() - 1);
            int endIdx = Math.min(allPoints.size(), startIdx + MAX_VISIBLE_WAYPOINTS);
            int lineStart = Math.max(0, startIdx - 1);
            drawSegmentedRoutePolyline(graphics, route, allPoints, lineStart, endIdx);

            for (int i = startIdx; i < endIdx; i++)
            {
                SailingTrialRoutes.RouteSegment segment = route.getSegmentAtInterpolatedIndex(i);
                boolean isHotspot = route.isWindMoteInterpolatedIndex(i);
                String callout = route.getCalloutAtInterpolatedIndex(i);
                if (isHotspot)
                {
                    renderTileAtWorldPoint(
                            graphics,
                            allPoints.get(i),
                            WIND_MOTE_COLOR,
                            70,
                            callout != null ? callout : "MOTE BOOST"
                    );
                }
                else if (callout != null)
                {
                    renderTileAtWorldPoint(graphics, allPoints.get(i), segment.getLineColor(), 65, callout);
                }
                else if (i == startIdx)
                {
                    renderTileAtWorldPoint(graphics, allPoints.get(i), NEXT_WAYPOINT_COLOR, 75, "NEXT");
                }
                else
                {
                    Color wpColor = segment == SailingTrialRoutes.RouteSegment.DEFAULT
                            ? WAYPOINT_COLOR
                            : withAlpha(segment.getLineColor(), 155);
                    renderTileAtWorldPoint(graphics, allPoints.get(i), wpColor, 25, null);
                }
            }
        }

        SailingFetidPoolDetector.FetidPoolZone imminentPool = plugin.getImminentFetidPool();
        if (imminentPool != null)
        {
            boolean boosted = plugin.isSpeedBoostActive();
            boolean autoRelease = config.autoReleaseWindMote();
            SailingHelperConfig.WindMoteMode moteMode = config.windMoteMode();
            Color poolColor = resolveFetidPoolOverlayColor(boosted, autoRelease, moteMode);
            String poolLabel = resolveFetidPoolOverlayLabel(boosted, autoRelease, moteMode);
            renderFetidPoolZone(graphics, imminentPool, poolColor, poolLabel);
        }

        if (trial.getLocation() == SailingTrialRoutes.TrialLocation.TEMPOR_TANTRUM)
        {
            GameObject rumTarget = trial.isHasRum() ? plugin.getRumNorthBoat() : plugin.getRumSouthBoat();
            if (rumTarget != null)
            {
                renderGameObjectHighlight(
                        graphics,
                        rumTarget,
                        TARGET_HIGHLIGHT,
                        trial.isHasRum() ? "DELIVER RUM" : "COLLECT RUM"
                );
            }
        }
        else if (trial.getLocation() == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE)
        {
            renderJubblyTrialOverlay(graphics, tracker, trial);
        }
    }

    private void renderJubblyTrialOverlay(
            Graphics2D graphics,
            SailingTrialTracker tracker,
            SailingTrialTracker.TrialState trial)
    {
        WorldPoint playerMainPos = plugin.resolvePlayerMainWorldPoint();
        boolean autoEnabled = config.autoClickJubblyFlagsAndToads();

        GameObject supplyBoat = plugin.getToadSupplyBoat();
        boolean supplyClickable = plugin.isCachedToadSupplyClickable();
        if (supplyBoat != null && (supplyClickable || trial.getToadCount() <= 0))
        {
            if (autoEnabled && supplyClickable)
            {
                SailingJubblyJiveAutoClicker.ObjectCenter center = plugin.getCachedToadSupplyCenter();
                double dist = SailingJubblyJiveAutoClicker.distanceToCenter(playerMainPos, center);
                boolean inRange = dist <= SailingJubblyJiveAutoClicker.TOAD_COLLECT_RANGE_TILES;
                Color color = inRange ? IN_RANGE_AUTO_COLOR : TARGET_HIGHLIGHT;
                if (dist <= JUBBLY_OVERLAY_DISPLAY_RANGE)
                {
                    drawRangeRing(
                            graphics,
                            supplyBoat,
                            SailingJubblyJiveAutoClicker.TOAD_COLLECT_RANGE_TILES,
                            withAlpha(color, inRange ? 215 : 160)
                    );
                }
                renderGameObjectHighlight(graphics, supplyBoat, color, "AUTO COLLECT");
            }
            else
            {
                renderGameObjectHighlight(graphics, supplyBoat, TARGET_HIGHLIGHT, "COLLECT TOADS");
            }
        }

        if (autoEnabled)
        {
            if (trial.getToadCount() <= 0)
            {
                return;
            }
            for (SailingJubblyJiveAutoClicker.PillarCandidate candidate : plugin.getCachedEligibleJubblyPillars())
            {
                SailingTrialRoutes.ToadFlagColor color = candidate.getColor();
                GameObject clickbox = candidate.getClickboxObject();
                SailingJubblyJiveAutoClicker.ObjectCenter center = candidate.getCenter();
                if (color == null || clickbox == null || center == null)
                {
                    continue;
                }
                double dist = SailingJubblyJiveAutoClicker.distanceToCenter(playerMainPos, center);
                if (dist > JUBBLY_OVERLAY_DISPLAY_RANGE)
                {
                    continue;
                }
                boolean inRange = dist <= SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES;
                Color flagColor = inRange ? IN_RANGE_AUTO_COLOR : color.getOverlayColor();
                Color ringColor = inRange ? IN_RANGE_AUTO_COLOR : withAlpha(color.getOverlayColor(), 170);
                drawRangeRing(graphics, clickbox, SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES, ringColor);
                String label = (inRange ? "AUTO THROW " : "AUTO: ") + color.getDisplayName().toUpperCase();
                renderGameObjectHighlight(graphics, clickbox, flagColor, label);
            }
            return;
        }

        SailingTrialRoutes.ToadFlagColor nextColor = tracker.getNextToadFlagColor();
        if (nextColor != null)
        {
            List<GameObject> pillars = plugin.getToadFlagObjects().get(nextColor.getClickboxParentId());
            if (pillars == null || pillars.isEmpty())
            {
                pillars = plugin.getToadFlagObjects().get(nextColor.getPillarParentId());
            }
            if (pillars != null)
            {
                boolean hasToads = trial.getToadCount() > 0;
                String label = "THROW " + nextColor.getDisplayName().toUpperCase() + " (#" + (tracker.getToadsThrown() + 1) + ")";
                for (GameObject pillar : pillars)
                {
                    SailingJubblyJiveAutoClicker.ObjectCenter center = resolvePillarCenterForOverlay(nextColor, pillar);
                    double dist = SailingJubblyJiveAutoClicker.distanceToCenter(playerMainPos, center);
                    boolean inRange = isInManualThrowRange(dist, hasToads);
                    if (shouldShowManualThrowRing(dist, hasToads))
                    {
                        drawRangeRing(
                                graphics,
                                pillar,
                                SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES,
                                resolveManualThrowRingColor(inRange)
                        );
                    }
                    renderGameObjectHighlight(graphics, pillar, resolveManualThrowHighlightColor(inRange), label);
                }
            }
        }
    }

    public static boolean shouldShowManualThrowRing(double distanceTiles, boolean hasToads)
    {
        return hasToads && distanceTiles >= 0.0 && distanceTiles <= JUBBLY_OVERLAY_DISPLAY_RANGE;
    }

    public static boolean isInManualThrowRange(double distanceTiles, boolean hasToads)
    {
        return hasToads && distanceTiles >= 0.0 && distanceTiles <= SailingJubblyJiveAutoClicker.PILLAR_THROW_RANGE_TILES;
    }

    public static Color resolveManualThrowHighlightColor(boolean inRange)
    {
        return inRange ? IN_RANGE_AUTO_COLOR : NEXT_WAYPOINT_COLOR;
    }

    public static Color resolveManualThrowRingColor(boolean inRange)
    {
        return inRange ? withAlpha(IN_RANGE_AUTO_COLOR, 220) : withAlpha(NEXT_WAYPOINT_COLOR, 165);
    }

    private SailingJubblyJiveAutoClicker.ObjectCenter resolvePillarCenterForOverlay(
            SailingTrialRoutes.ToadFlagColor color,
            GameObject pillar)
    {
        if (pillar == null)
        {
            return null;
        }
        for (SailingJubblyJiveAutoClicker.PillarCandidate candidate : plugin.getCachedEligibleJubblyPillars())
        {
            if (candidate != null
                    && candidate.getColor() == color
                    && candidate.getClickboxObject() == pillar
                    && candidate.getCenter() != null)
            {
                return candidate.getCenter();
            }
        }
        return SailingJubblyJiveAutoClicker.resolveObjectCenter(client, pillar);
    }

    private void drawRangeRing(Graphics2D graphics, GameObject obj, double radiusTiles, Color color)
    {
        WorldView top = client.getTopLevelWorldView();
        if (obj == null || obj.getLocalLocation() == null || top == null || radiusTiles <= 0.0)
        {
            return;
        }
        LocalPoint centerLp = obj.getLocalLocation();
        double radiusLocal = radiusTiles * Perspective.LOCAL_TILE_SIZE;
        Stroke prevStroke = graphics.getStroke();
        Color prevColor = graphics.getColor();
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(
                1.75f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND,
                0f,
                new float[]{6f, 5f},
                0f
        ));

        Point first = null;
        Point previous = null;
        for (int i = 0; i < RANGE_RING_SEGMENTS; i++)
        {
            double angle = (2.0 * Math.PI * i) / RANGE_RING_SEGMENTS;
            int lx = centerLp.getX() + (int) Math.round(radiusLocal * Math.cos(angle));
            int ly = centerLp.getY() + (int) Math.round(radiusLocal * Math.sin(angle));
            LocalPoint vertex = new LocalPoint(lx, ly, top);
            int sx = vertex.getSceneX();
            int sy = vertex.getSceneY();
            if (sx < 0 || sy < 0 || sx >= top.getSizeX() || sy >= top.getSizeY())
            {
                previous = null;
                continue;
            }
            Point pt = Perspective.localToCanvas(client, vertex, top.getPlane());
            if (pt == null)
            {
                previous = null;
                continue;
            }
            if (first == null && i == 0)
            {
                first = pt;
            }
            if (previous != null)
            {
                graphics.drawLine(previous.getX(), previous.getY(), pt.getX(), pt.getY());
            }
            previous = pt;
        }
        if (first != null && previous != null)
        {
            graphics.drawLine(previous.getX(), previous.getY(), first.getX(), first.getY());
        }

        graphics.setStroke(prevStroke);
        graphics.setColor(prevColor);
    }

    public static boolean isAutoMoteEnabledForFetidPools(
            boolean autoReleaseEnabled,
            SailingHelperConfig.WindMoteMode mode)
    {
        return autoReleaseEnabled
                && (mode == SailingHelperConfig.WindMoteMode.FETID_POOLS_ONLY
                || mode == SailingHelperConfig.WindMoteMode.FETID_POOLS_AND_HOTSPOTS);
    }

    public static String resolveFetidPoolOverlayLabel(
            boolean boosted,
            boolean autoReleaseEnabled,
            SailingHelperConfig.WindMoteMode mode)
    {
        if (boosted)
        {
            return "BOOSTED";
        }
        return isAutoMoteEnabledForFetidPools(autoReleaseEnabled, mode) ? "AUTO MOTE" : "DODGE POOL";
    }

    public static Color resolveFetidPoolOverlayColor(
            boolean boosted,
            boolean autoReleaseEnabled,
            SailingHelperConfig.WindMoteMode mode)
    {
        if (boosted)
        {
            return Color.CYAN;
        }
        return isAutoMoteEnabledForFetidPools(autoReleaseEnabled, mode) ? WIND_MOTE_COLOR : FETID_POOL_DODGE_COLOR;
    }

    private static Color withAlpha(Color color, int alpha)
    {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    private void renderBoatFacilityHighlights(Graphics2D graphics, SailingSnapshot snap)
    {
        if (snap == null || !snap.isBoardedBoat())
        {
            return;
        }
        if (plugin.isNeedsSailTrim() && plugin.getSailGameObject() != null)
        {
            renderGameObjectHighlight(graphics, plugin.getSailGameObject(), Color.CYAN, "TRIM SAILS!");
        }
        if (plugin.getWindCatcherObject() != null)
        {
            int id = plugin.getWindCatcherObject().getId();
            if (id == ObjectID1.SAILING_WIND_CATCHER_DEACTIVATED || id == ObjectID1.SAILING_GALE_CATCHER_DEACTIVATED)
            {
                renderGameObjectHighlight(graphics, plugin.getWindCatcherObject(), Color.ORANGE, "ACTIVATE WIND CATCHER");
            }
            else if (snap.getWindCharges() > 0 && !config.autoReleaseWindMote())
            {
                renderGameObjectHighlight(graphics, plugin.getWindCatcherObject(), WIND_MOTE_COLOR, "RELEASE MOTE");
            }
        }
    }

    private void renderTargetNpcs(Graphics2D graphics, SailingRouteStep step)
    {
        if (step == null)
        {
            return;
        }
        for (NPC npc : plugin.getTrackedNpcs())
        {
            if (npc == null)
            {
                continue;
            }
            String label = resolveNpcLabelForStep(npc.getId(), step);
            if (label != null)
            {
                Shape hull = npc.getConvexHull();
                if (hull != null)
                {
                    HelperOverlayUtils.renderPolygon(graphics, hull, TARGET_HIGHLIGHT, 2, 45);
                }
                Point textLoc = npc.getCanvasTextLocation(graphics, label, npc.getLogicalHeight() + 20);
                HelperOverlayUtils.renderTextLocation(graphics, textLoc, label, TARGET_HIGHLIGHT, true);
            }
        }
    }

    private String resolveNpcLabelForStep(int npcId, SailingRouteStep step)
    {
        if (step == SailingRouteStep.QUEST_PANDEMONIUM
                && (npcId == NpcID.SAILING_INTRO_WILL_SARIM
                || npcId == NpcID.SAILING_INTRO_WILL_VIS
                || npcId == NpcID.SAILING_INTRO_ANNE_SARIM
                || npcId == NpcID.SAILING_INTRO_ANNE_VIS))
        {
            return "Start Pandemonium";
        }
        if (npcId == NpcID.JUNIOR_JIM || npcId == NpcID.JUNIOR_JIM_1OP || npcId == NpcID.JUNIOR_JIM_4OPS || npcId == NpcID.JUNIOR_JIM_SHIPYARD)
        {
            if (step == SailingRouteStep.BUY_SKIFF)
            {
                return "Buy Skiff (15k)";
            }
            if (step == SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS
                    || step == SailingRouteStep.BUILD_WHIRLPOOL_KEG
                    || step == SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP
                    || step == SailingRouteStep.BUILD_WIND_CATCHER)
            {
                return "Customise Skiff";
            }
        }
        if ((npcId == NpcID.SAILING_BT_TRIAL_MASTER_1_PARENT
                || npcId == NpcID.SAILING_BT_TRIAL_MASTER_1_1OP
                || npcId == NpcID.SAILING_BT_TRIAL_MASTER_1_3OP)
                && (step == SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH
                || step == SailingRouteStep.TEMPOR_TANTRUM_SHARK
                || step == SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40
                || step == SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN))
        {
            return "Tempor Tantrum";
        }
        if (npcId == NpcID.SAILING_SHIPWRIGHT_CORSAIR_COVE
                && (step == SailingRouteStep.JUBBLY_JIVE_SWORDFISH
                || step == SailingRouteStep.JUBBLY_JIVE_SHARK
                || step == SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62))
        {
            return "Recover Skiff (4,125 gp)";
        }
        if ((npcId == NpcID.SAILING_BT_TRIAL_MASTER_2_PARENT
                || npcId == NpcID.SAILING_BT_TRIAL_MASTER_2_1OP
                || npcId == NpcID.SAILING_BT_TRIAL_MASTER_2_3OP)
                && (step == SailingRouteStep.JUBBLY_JIVE_SWORDFISH
                || step == SailingRouteStep.JUBBLY_JIVE_SHARK
                || step == SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62))
        {
            return "Jubbly Jive";
        }
        if ((npcId == NpcID.STEVE_BEANIE || npcId == NpcID.STEVE_BEANIE_1OP || npcId == NpcID.STEVE_BEANIE_2OPS)
                && step == SailingRouteStep.BUILD_WHIRLPOOL_KEG)
        {
            return "Buy Whirlpool Surprise (300 gp)";
        }
        return null;
    }

    private void renderShipyardAndPortHighlights(Graphics2D graphics, SailingRouteStep step)
    {
        if (step == null)
        {
            return;
        }
        if (step == SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS
                || step == SailingRouteStep.BUILD_WHIRLPOOL_KEG
                || step == SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP
                || step == SailingRouteStep.BUILD_WIND_CATCHER)
        {
            for (GameObject obj : plugin.getSchematicsObjects())
            {
                renderGameObjectHighlight(graphics, obj, TARGET_HIGHLIGHT, "Boat Schematics");
            }
            if (step == SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS)
            {
                for (GameObject wb : plugin.getWorkbenchObjects())
                {
                    renderGameObjectHighlight(graphics, wb, PORT_HIGHLIGHT, "Workbench (Teak Hull Parts)");
                }
            }
        }

        Set<PortLocation> recommendedPorts = SailingCourierAdvisor.getRecommendedPortsForStep(step);
        if (!recommendedPorts.isEmpty())
        {
            for (PortLocation port : recommendedPorts)
            {
                GameObject board = plugin.getNoticeBoardsById().get(port.getNoticeboardObject());
                if (board != null)
                {
                    renderGameObjectHighlight(graphics, board, PORT_HIGHLIGHT, "Notice Board (2x Retrieval)");
                }
            }
            for (GameObject ledger : plugin.getLedgerTables())
            {
                renderGameObjectHighlight(graphics, ledger, TARGET_HIGHLIGHT, "Cargo Ledger");
            }
        }
    }

    private void renderChartingBeacons(Graphics2D graphics, WorldPoint playerWp)
    {
        for (SailingChartingCatalog.ChartingSpot spot : plugin.getActiveChartingSpots())
        {
            if (spot.getLocation().distanceTo(playerWp) > CHARTING_BEACON_RADIUS)
            {
                continue;
            }
            Color color;
            switch (spot.getKind())
            {
                case SPYGLASS:
                    color = Color.CYAN;
                    break;
                case CRATE:
                    color = Color.ORANGE;
                    break;
                case CURRENT:
                    color = new Color(100, 190, 255);
                    break;
                case INSPECT:
                default:
                    color = TARGET_HIGHLIGHT;
                    break;
            }
            renderTileAtWorldPoint(graphics, spot.getLocation(), color, 55, spot.getKind().name() + ": " + spot.getShortLabel());
        }
    }

    private void renderLargeShipwrecks(Graphics2D graphics)
    {
        for (GameObject wreck : plugin.getLargeShipwrecks())
        {
            Polygon area = Perspective.getCanvasTileAreaPoly(client, wreck.getLocalLocation(), SALVAGE_AREA_SIZE);
            if (area != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, area, WRECK_ACTIVE_COLOR, 2, 20);
            }
            renderGameObjectHighlight(graphics, wreck, WRECK_ACTIVE_COLOR, "Large Shipwreck");
        }
        for (GameObject stump : plugin.getLargeShipwreckStumps())
        {
            Polygon area = Perspective.getCanvasTileAreaPoly(client, stump.getLocalLocation(), SALVAGE_AREA_SIZE);
            if (area != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, area, WRECK_STUMP_COLOR, 1, 10);
            }
        }
    }

    private void drawSegmentedRoutePolyline(
            Graphics2D graphics,
            SailingTrialRoutes.TrialRoute route,
            List<WorldPoint> points,
            int lineStart,
            int endIdx)
    {
        if (endIdx - lineStart < 2)
        {
            return;
        }
        Stroke prev = graphics.getStroke();
        Color prevColor = graphics.getColor();
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        Point previous = null;
        for (int i = lineStart; i < endIdx; i++)
        {
            Point pt = worldToCanvas(points.get(i));
            if (pt == null)
            {
                previous = null;
                continue;
            }
            if (previous != null)
            {
                SailingTrialRoutes.RouteSegment seg = route.getSegmentAtInterpolatedIndex(i - 1);
                graphics.setColor(seg != null ? seg.getLineColor() : TRIAL_LINE_COLOR);
                graphics.drawLine(previous.getX(), previous.getY(), pt.getX(), pt.getY());
            }
            previous = pt;
        }
        graphics.setStroke(prev);
        graphics.setColor(prevColor);
    }

    private Point worldToCanvas(WorldPoint wp)
    {
        WorldView top = client.getTopLevelWorldView();
        if (top == null || wp == null)
        {
            return null;
        }
        Collection<WorldPoint> instances = WorldPoint.toLocalInstance(top, wp);
        for (WorldPoint inst : instances)
        {
            LocalPoint lp = LocalPoint.fromWorld(top, inst);
            if (lp != null)
            {
                Point p = Perspective.localToCanvas(client, lp, top.getPlane());
                if (p != null)
                {
                    return p;
                }
            }
        }
        return null;
    }

    private void renderFetidPoolZone(
            Graphics2D graphics,
            SailingFetidPoolDetector.FetidPoolZone zone,
            Color color,
            String label)
    {
        if (zone == null)
        {
            return;
        }
        for (int x = zone.getMinX(); x <= zone.getMaxX(); x++)
        {
            for (int y = zone.getMinY(); y <= zone.getMaxY(); y++)
            {
                renderTileAtWorldPoint(graphics, new WorldPoint(x, y, zone.getPlane()), color, 45, null);
            }
        }
        if (label != null)
        {
            WorldPoint center = zone.getCenterPoint();
            renderTileAtWorldPoint(graphics, center, color, 0, label);
        }
    }

    private void renderTileAtWorldPoint(Graphics2D graphics, WorldPoint wp, Color color, int fillAlpha, String label)
    {
        WorldView top = client.getTopLevelWorldView();
        if (top == null || wp == null)
        {
            return;
        }
        Collection<WorldPoint> instances = WorldPoint.toLocalInstance(top, wp);
        for (WorldPoint inst : instances)
        {
            LocalPoint lp = LocalPoint.fromWorld(top, inst);
            if (lp == null)
            {
                continue;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp);
            if (poly != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, poly, color, 2, fillAlpha);
                if (label != null)
                {
                    Point txt = Perspective.getCanvasTextLocation(client, graphics, lp, label, 0);
                    HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, true);
                }
            }
        }
    }

    private void renderGameObjectHighlight(Graphics2D graphics, GameObject obj, Color color, String label)
    {
        if (obj == null)
        {
            return;
        }
        Shape clickbox = obj.getClickbox();
        if (clickbox != null)
        {
            HelperOverlayUtils.renderPolygon(graphics, clickbox, color, 2, 40);
        }
        else
        {
            Polygon poly = obj.getCanvasTilePoly();
            if (poly != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, poly, color, 2, 40);
            }
        }
        if (label != null)
        {
            Point txt = obj.getCanvasTextLocation(graphics, label, 20);
            HelperOverlayUtils.renderTextLocation(graphics, txt, label, color, true);
        }
    }
}
