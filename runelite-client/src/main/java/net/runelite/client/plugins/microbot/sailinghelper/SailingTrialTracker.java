package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks live Barracuda Trial HUD state, interpolated waypoint progress, toad throw count,
 * and Wind Mote hotspot proximity for The Tempor Tantrum and The Jubbly Jive.
 */
public class SailingTrialTracker
{
    public static final int WAYPOINT_VISIT_RADIUS = 10;
    public static final int WIND_MOTE_HOTSPOT_RADIUS = 4;
    private static final int RECOVERY_LOOKAHEAD = 18;
    private static final int RECOVERY_RADIUS = 8;
    private static final int RECOVERY_OFF_ROUTE_MARGIN = 4;
    private static final int HOTSPOT_PROGRESS_LOOKBEHIND = 12;
    private static final int HOTSPOT_PROGRESS_LOOKAHEAD = 6;

    private static final int SPRITE_RUM_PARTIAL = 7022;
    private static final int SPRITE_TOADS_PARTIAL = 7024;
    private static final int SPRITE_RANK_UNRANKED = 7026;
    private static final int SPRITE_RANK_SWORDFISH = 7027;
    private static final int SPRITE_RANK_SHARK = 7028;
    private static final int SPRITE_RANK_MARLIN = 7029;

    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d+):(\\d+)");
    private static final Pattern PROGRESS_PATTERN = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)");
    private static final Pattern FIRST_INT_PATTERN = Pattern.compile("(\\d+)");

    @Value
    public static class TrialState
    {
        SailingTrialRoutes.TrialLocation location;
        SailingTrialRoutes.TrialRank rank;
        int currentTimeSeconds;
        int goalTimeSeconds;
        int collectedPrimary;
        int totalPrimary;
        int collectedCrates;
        int totalCrates;
        boolean hasRum;
        boolean hasToads;
        int toadCount;
    }

    @Getter
    private TrialState currentTrial;
    @Getter
    private int lastVisitedIndex = -1;
    @Getter
    private int toadsThrown = 0;
    @Getter
    private int trialResetGeneration = 0;
    @Getter
    private boolean jubblyLap2SupplyShortcut = false;

    private int nullTrialTicks = 0;

    public void setJubblyLap2SupplyShortcut(boolean enabled)
    {
        if (this.jubblyLap2SupplyShortcut != enabled)
        {
            this.jubblyLap2SupplyShortcut = enabled;
            SailingTrialRoutes.TrialRoute route = getActiveRoute();
            if (route != null && !route.getInterpolatedPoints().isEmpty() && lastVisitedIndex >= route.getInterpolatedPoints().size())
            {
                lastVisitedIndex = route.getInterpolatedPoints().size() - 1;
            }
        }
    }

    public void reset()
    {
        currentTrial = null;
        lastVisitedIndex = -1;
        toadsThrown = 0;
        trialResetGeneration++;
        nullTrialTicks = 0;
    }

    public void update(Client client, WorldPoint boatLocation, boolean inTrialVarbit)
    {
        TrialState parsed = parseHud(client);
        if (parsed != null)
        {
            nullTrialTicks = 0;
            if (currentTrial == null
                    || currentTrial.getLocation() != parsed.getLocation()
                    || currentTrial.getRank() != parsed.getRank()
                    || parsed.getCurrentTimeSeconds() < currentTrial.getCurrentTimeSeconds())
            {
                lastVisitedIndex = -1;
                toadsThrown = 0;
                trialResetGeneration++;
            }
            else if (inTrialVarbit
                    && parsed.getLocation() == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE
                    && parsed.getCurrentTimeSeconds() > 0
                    && parsed.getToadCount() < currentTrial.getToadCount())
            {
                toadsThrown++;
            }

            currentTrial = parsed;
            SailingTrialRoutes.TrialRoute route = getActiveRoute();
            if (route != null && boatLocation != null)
            {
                lastVisitedIndex = advanceWaypointIndex(route.getInterpolatedPoints(), lastVisitedIndex, boatLocation, WAYPOINT_VISIT_RADIUS);
            }
        }
        else if (currentTrial != null)
        {
            nullTrialTicks++;
            if (nullTrialTicks >= 12)
            {
                reset();
            }
        }
    }

    public SailingTrialRoutes.TrialRoute getActiveRoute()
    {
        if (currentTrial == null)
        {
            return null;
        }
        return SailingTrialRoutes.find(currentTrial.getLocation(), currentTrial.getRank(), jubblyLap2SupplyShortcut);
    }

    public boolean isInFinalSprintBoostZone()
    {
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        return route != null && lastVisitedIndex >= 0 && route.isInFinalSprintBoostZone(lastVisitedIndex);
    }

    public int getVisibleAheadStartIndex()
    {
        return Math.max(0, lastVisitedIndex);
    }

    public SailingTrialRoutes.RouteSegment getCurrentRouteSegment()
    {
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        return route != null
                ? route.getSegmentAtInterpolatedIndex(Math.max(0, lastVisitedIndex))
                : SailingTrialRoutes.RouteSegment.DEFAULT;
    }

    public SailingTrialRoutes.ParCheckpoint getNextParCheckpoint()
    {
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        return route != null
                ? route.getNextParCheckpoint(Math.max(0, lastVisitedIndex))
                : null;
    }

    public boolean isInJubblyMarlinLap1Green()
    {
        return currentTrial != null
                && currentTrial.getLocation() == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE
                && currentTrial.getRank() == SailingTrialRoutes.TrialRank.MARLIN
                && currentTrial.getCollectedPrimary() == 0
                && getCurrentRouteSegment() == SailingTrialRoutes.RouteSegment.JUBBLY_LAP_1_GREEN;
    }

    public List<WorldPoint> getVisibleAheadPoints(int limit)
    {
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        if (route == null)
        {
            return Collections.emptyList();
        }
        return sliceAheadPoints(route.getInterpolatedPoints(), lastVisitedIndex, limit);
    }

    public SailingTrialRoutes.ToadFlagColor getNextToadFlagColor()
    {
        if (currentTrial == null
                || currentTrial.getLocation() != SailingTrialRoutes.TrialLocation.JUBBLY_JIVE
                || currentTrial.getToadCount() <= 0)
        {
            return null;
        }
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        if (route == null || route.getToadOrder().isEmpty())
        {
            return null;
        }
        int idx = toadsThrown < route.getToadOrder().size() ? toadsThrown : 0;
        return route.getToadOrder().get(idx);
    }

    public boolean isNearWindMoteHotspot(WorldPoint boatLocation)
    {
        if (boatLocation == null)
        {
            return false;
        }
        SailingTrialRoutes.TrialRoute route = getActiveRoute();
        if (route == null || route.getWindMoteHotspots().isEmpty())
        {
            return false;
        }
        List<WorldPoint> hotspots = route.getWindMoteHotspots();
        List<Integer> interpIndices = route.getWindMoteInterpolatedIndices();
        for (int i = 0; i < hotspots.size(); i++)
        {
            if (lastVisitedIndex >= 0 && i < interpIndices.size())
            {
                int interpIdx = interpIndices.get(i);
                if (lastVisitedIndex < interpIdx - HOTSPOT_PROGRESS_LOOKBEHIND
                        || lastVisitedIndex > interpIdx + HOTSPOT_PROGRESS_LOOKAHEAD)
                {
                    continue;
                }
            }
            WorldPoint hotspot = hotspots.get(i);
            if (boatLocation.getPlane() == hotspot.getPlane()
                    && Math.hypot(boatLocation.getX() - hotspot.getX(), boatLocation.getY() - hotspot.getY()) <= WIND_MOTE_HOTSPOT_RADIUS)
            {
                return true;
            }
        }
        return false;
    }

    public static int advanceWaypointIndex(
            List<WorldPoint> points,
            int lastVisited,
            WorldPoint boatPos,
            int visitRadius)
    {
        if (points == null || points.isEmpty() || boatPos == null)
        {
            return lastVisited;
        }

        int currentIdx = Math.max(0, Math.min(lastVisited, points.size() - 1));
        if (lastVisited < 0)
        {
            int bestIdx = 0;
            int bestDist = Integer.MAX_VALUE;
            int scanEnd = Math.min(points.size(), 12);
            for (int i = 0; i < scanEnd; i++)
            {
                int d = boatPos.distanceTo(points.get(i));
                if (d < bestDist)
                {
                    bestDist = d;
                    bestIdx = i;
                }
            }
            if (bestDist <= visitRadius)
            {
                return bestIdx;
            }
            return 0;
        }

        int lookaheadEnd = Math.min(points.size() - 1, currentIdx + 5);
        int bestIdx = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int i = currentIdx; i <= lookaheadEnd; i++)
        {
            int d = boatPos.distanceTo(points.get(i));
            if (d <= visitRadius && d <= bestDist)
            {
                bestDist = d;
                bestIdx = i;
            }
        }
        if (bestIdx >= 0)
        {
            return Math.min(bestIdx + 1, points.size() - 1);
        }

        if (boatPos.distanceTo(points.get(currentIdx)) > visitRadius + RECOVERY_OFF_ROUTE_MARGIN)
        {
            int recoveryEnd = Math.min(points.size() - 1, currentIdx + RECOVERY_LOOKAHEAD);
            for (int i = lookaheadEnd + 1; i <= recoveryEnd; i++)
            {
                if (boatPos.distanceTo(points.get(i)) <= RECOVERY_RADIUS)
                {
                    return Math.min(i + 1, points.size() - 1);
                }
            }
        }
        return currentIdx;
    }

    public static List<WorldPoint> sliceAheadPoints(List<WorldPoint> points, int lastVisited, int limit)
    {
        if (points == null || points.isEmpty() || limit <= 0)
        {
            return Collections.emptyList();
        }
        int start = Math.max(0, lastVisited);
        if (start >= points.size())
        {
            return Collections.emptyList();
        }
        int end = Math.min(points.size(), start + limit);
        return new ArrayList<>(points.subList(start, end));
    }

    /**
     * Null-safe parser for {@link InterfaceID.SailingBtHud}.
     */
    public static TrialState parseHud(Client client)
    {
        if (client == null)
        {
            return null;
        }
        Widget root = client.getWidget(InterfaceID.SailingBtHud.BARRACUDA_TRIALS);
        if (root == null || root.isHidden())
        {
            return null;
        }

        Widget titleWidget = client.getWidget(InterfaceID.SailingBtHud.BT_TITLE);
        String locationText = "";
        if (titleWidget != null)
        {
            Widget[] titleChildren = titleWidget.getDynamicChildren();
            if (titleChildren == null || titleChildren.length <= 9)
            {
                titleChildren = titleWidget.getChildren();
            }
            if (titleChildren != null && titleChildren.length > 9 && titleChildren[9] != null && titleChildren[9].getText() != null)
            {
                locationText = Text.removeTags(titleChildren[9].getText()).trim();
            }
            if (locationText.isEmpty() && titleWidget.getText() != null)
            {
                locationText = Text.removeTags(titleWidget.getText()).trim();
            }
        }

        SailingTrialRoutes.TrialLocation location = parseLocation(locationText);
        if (location == null)
        {
            return null;
        }

        int rankSprite = getWidgetSprite(client, InterfaceID.SailingBtHud.BT_RANK_GFX);
        SailingTrialRoutes.TrialRank rank = parseRank(rankSprite);

        int currentTime = parseTimeSeconds(getWidgetText(client, InterfaceID.SailingBtHud.BT_CURRENT_TIME));
        int goalTime = parseTimeSeconds(getWidgetText(client, InterfaceID.SailingBtHud.BT_RANK_TIME));

        int[] primary = parseProgress(getWidgetText(client, InterfaceID.SailingBtHud.BT_TRACKER_PROGRESS));
        int[] crates = parseProgress(getWidgetText(client, InterfaceID.SailingBtHud.BT_OPTIONAL_PROGRESS));

        int partialSprite = getWidgetSprite(client, InterfaceID.SailingBtHud.BT_PARTIAL_GFX);
        boolean hasRum = location == SailingTrialRoutes.TrialLocation.TEMPOR_TANTRUM && partialSprite == SPRITE_RUM_PARTIAL;
        boolean hasToads = location == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE && partialSprite == SPRITE_TOADS_PARTIAL;
        int toadCount = location == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE
                ? parseFirstInt(getWidgetText(client, InterfaceID.SailingBtHud.BT_PARTIAL_TEXT))
                : 0;

        return new TrialState(
                location,
                rank,
                currentTime,
                goalTime,
                primary[0],
                primary[1],
                crates[0],
                crates[1],
                hasRum,
                hasToads,
                toadCount
        );
    }

    private static String getWidgetText(Client client, int componentId)
    {
        Widget w = client.getWidget(componentId);
        return w != null && w.getText() != null ? Text.removeTags(w.getText()).trim() : "";
    }

    private static int getWidgetSprite(Client client, int componentId)
    {
        Widget w = client.getWidget(componentId);
        return w != null ? w.getSpriteId() : -1;
    }

    static SailingTrialRoutes.TrialLocation parseLocation(String text)
    {
        if (text == null || text.isEmpty())
        {
            return null;
        }
        String lower = text.toLowerCase();
        if (lower.contains("tempor tantrum"))
        {
            return SailingTrialRoutes.TrialLocation.TEMPOR_TANTRUM;
        }
        if (lower.contains("jubbly jive"))
        {
            return SailingTrialRoutes.TrialLocation.JUBBLY_JIVE;
        }
        return null;
    }

    static SailingTrialRoutes.TrialRank parseRank(int spriteId)
    {
        switch (spriteId)
        {
            case SPRITE_RANK_SWORDFISH:
                return SailingTrialRoutes.TrialRank.SWORDFISH;
            case SPRITE_RANK_SHARK:
                return SailingTrialRoutes.TrialRank.SHARK;
            case SPRITE_RANK_MARLIN:
                return SailingTrialRoutes.TrialRank.MARLIN;
            case SPRITE_RANK_UNRANKED:
            default:
                return SailingTrialRoutes.TrialRank.UNRANKED;
        }
    }

    static int parseTimeSeconds(String text)
    {
        if (text == null || text.isEmpty())
        {
            return 0;
        }
        Matcher m = TIME_PATTERN.matcher(text);
        if (m.find())
        {
            return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        }
        return 0;
    }

    static int[] parseProgress(String text)
    {
        if (text == null || text.isEmpty())
        {
            return new int[]{0, 0};
        }
        Matcher m = PROGRESS_PATTERN.matcher(text);
        if (m.find())
        {
            return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
        }
        return new int[]{0, 0};
    }

    static int parseFirstInt(String text)
    {
        if (text == null || text.isEmpty())
        {
            return 0;
        }
        Matcher m = FIRST_INT_PATTERN.matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
}
