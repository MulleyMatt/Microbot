package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Curated Barracuda Trial routes, toad throw sequences, and Wind Mote boost hotspots
 * for The Tempor Tantrum (30-55) and The Jubbly Jive (55-62).
 */
public final class SailingTrialRoutes
{
    public static final double DEFAULT_INTERPOLATION_SPACING = 5.0;

    public enum TrialLocation
    {
        TEMPOR_TANTRUM("Tempor Tantrum"),
        JUBBLY_JIVE("Jubbly Jive");

        private final String title;

        TrialLocation(String title)
        {
            this.title = title;
        }

        public String getTitle()
        {
            return title;
        }
    }

    public enum TrialRank
    {
        UNRANKED,
        SWORDFISH,
        SHARK,
        MARLIN
    }

    @Getter
    public enum RouteSegment
    {
        DEFAULT("Course", new Color(0, 255, 140, 185)),
        JUBBLY_LAP_1_GREEN("Lap 1 (Green)", new Color(55, 235, 95, 210)),
        JUBBLY_LAP_2_ORANGE("Lap 2 Pt 1 (Orange)", new Color(255, 160, 40, 215)),
        JUBBLY_LAP_2_YELLOW("Lap 2 Pt 2 (Yellow)", new Color(255, 235, 55, 215)),
        JUBBLY_LAP_3_RED("Lap 3 (Red)", new Color(255, 75, 75, 215));

        private final String displayName;
        private final Color lineColor;

        RouteSegment(String displayName, Color lineColor)
        {
            this.displayName = displayName;
            this.lineColor = lineColor;
        }
    }

    @Value
    public static class ParCheckpoint
    {
        int interpolatedIndex;
        String label;
        int parTimeSeconds;
    }

    @Value
    @AllArgsConstructor
    public static class RouteWaypoint
    {
        WorldPoint point;
        RouteSegment segment;
        String callout;
        boolean windMoteHotspot;
        String parLabel;
        int parTimeSeconds;
        boolean finalSprintBoostStart;

        public RouteWaypoint(
                WorldPoint point,
                RouteSegment segment,
                String callout,
                boolean windMoteHotspot,
                String parLabel,
                int parTimeSeconds)
        {
            this(point, segment, callout, windMoteHotspot, parLabel, parTimeSeconds, false);
        }
    }

    private static RouteWaypoint wp(int x, int y, RouteSegment seg)
    {
        return new RouteWaypoint(new WorldPoint(x, y, 0), seg, null, false, null, 0, false);
    }

    private static RouteWaypoint wp(int x, int y, RouteSegment seg, String callout)
    {
        return new RouteWaypoint(new WorldPoint(x, y, 0), seg, callout, false, null, 0, false);
    }

    private static RouteWaypoint boost(int x, int y, RouteSegment seg, String callout)
    {
        return new RouteWaypoint(new WorldPoint(x, y, 0), seg, callout, true, null, 0, false);
    }

    private static RouteWaypoint boostSprintStart(int x, int y, RouteSegment seg, String callout)
    {
        return new RouteWaypoint(new WorldPoint(x, y, 0), seg, callout, true, null, 0, true);
    }

    private static RouteWaypoint par(int x, int y, RouteSegment seg, String callout, String parLabel, int parSeconds)
    {
        return new RouteWaypoint(new WorldPoint(x, y, 0), seg, callout, false, parLabel, parSeconds, false);
    }

    @Getter
    public enum ToadFlagColor
    {
        GREEN(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_0_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK0_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK0_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0,
                "Green",
                new Color(55, 220, 95)
        ),
        YELLOW(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_1_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK1_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK1_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1,
                "Yellow",
                new Color(255, 230, 60)
        ),
        RED(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_2_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK2_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK2_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_2_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_2_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_2,
                "Red",
                new Color(255, 85, 85)
        ),
        BLUE(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_3_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK3_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK3_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_3,
                "Blue",
                new Color(85, 165, 255)
        ),
        ORANGE(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_4_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK4_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK4_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_4_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_4_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_4,
                "Orange",
                new Color(255, 165, 45)
        ),
        TEAL(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_5_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK5_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK5_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_5_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_5_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_5,
                "Teal",
                new Color(65, 225, 215)
        ),
        PINK(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_6_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK6_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK6_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_6_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_6_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_6,
                "Purple",
                new Color(210, 95, 255)
        ),
        WHITE(
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_7_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK7_NO_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_ROCK7_TOAD,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_7_PARENT,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_7_NOOP,
                ObjectID1.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_7,
                "White",
                new Color(235, 240, 245)
        );

        private final int pillarParentId;
        private final int pillarNoToadImpostorId;
        private final int pillarToadImpostorId;
        private final int clickboxParentId;
        private final int noopClickboxImpostorId;
        private final int activeClickboxImpostorId;
        private final String displayName;
        private final Color overlayColor;

        ToadFlagColor(
                int pillarParentId,
                int pillarNoToadImpostorId,
                int pillarToadImpostorId,
                int clickboxParentId,
                int noopClickboxImpostorId,
                int activeClickboxImpostorId,
                String displayName,
                Color overlayColor)
        {
            this.pillarParentId = pillarParentId;
            this.pillarNoToadImpostorId = pillarNoToadImpostorId;
            this.pillarToadImpostorId = pillarToadImpostorId;
            this.clickboxParentId = clickboxParentId;
            this.noopClickboxImpostorId = noopClickboxImpostorId;
            this.activeClickboxImpostorId = activeClickboxImpostorId;
            this.displayName = displayName;
            this.overlayColor = overlayColor;
        }

        public boolean matchesObjectId(int objectId)
        {
            return objectId == pillarParentId || objectId == clickboxParentId;
        }

        public static ToadFlagColor fromClickboxParentId(int objectId)
        {
            for (ToadFlagColor color : values())
            {
                if (color.clickboxParentId == objectId)
                {
                    return color;
                }
            }
            return null;
        }

        public static ToadFlagColor fromAnyObjectId(int objectId)
        {
            for (ToadFlagColor color : values())
            {
                if (color.matchesObjectId(objectId))
                {
                    return color;
                }
            }
            return null;
        }
    }

    @Getter
    public static final class TrialRoute
    {
        private final TrialLocation location;
        private final TrialRank rank;
        private final List<WorldPoint> rawPoints;
        private final List<WorldPoint> interpolatedPoints;
        private final List<RouteSegment> interpolatedSegments;
        private final Map<Integer, String> interpolatedCallouts;
        private final List<ToadFlagColor> toadOrder;
        private final List<Integer> windMoteInterpolatedIndices;
        private final Set<Integer> windMoteInterpolatedIndexSet;
        private final List<WorldPoint> windMoteHotspots;
        private final List<ParCheckpoint> parCheckpoints;
        private final int finalSprintBoostStartInterpolatedIndex;

        public TrialRoute(
                TrialLocation location,
                TrialRank rank,
                List<WorldPoint> rawPoints,
                List<ToadFlagColor> toadOrder,
                List<Integer> rawWindMoteIndices)
        {
            this.location = location;
            this.rank = rank;
            this.rawPoints = Collections.unmodifiableList(new ArrayList<>(rawPoints));
            this.toadOrder = toadOrder != null
                    ? Collections.unmodifiableList(new ArrayList<>(toadOrder))
                    : Collections.emptyList();

            Map<Integer, Integer> indexMap = new HashMap<>();
            this.interpolatedPoints = Collections.unmodifiableList(
                    interpolateRoute(this.rawPoints, DEFAULT_INTERPOLATION_SPACING, indexMap)
            );
            this.interpolatedSegments = Collections.unmodifiableList(
                    Collections.nCopies(this.interpolatedPoints.size(), RouteSegment.DEFAULT)
            );
            this.interpolatedCallouts = Collections.emptyMap();

            List<Integer> interpMoteIndices = new ArrayList<>();
            List<WorldPoint> moteHotspots = new ArrayList<>();
            if (rawWindMoteIndices != null)
            {
                for (Integer rawIdx : rawWindMoteIndices)
                {
                    if (rawIdx != null && rawIdx >= 0 && rawIdx < this.rawPoints.size())
                    {
                        moteHotspots.add(this.rawPoints.get(rawIdx));
                        Integer mapped = indexMap.get(rawIdx);
                        if (mapped != null)
                        {
                            interpMoteIndices.add(mapped);
                        }
                    }
                }
            }
            this.windMoteInterpolatedIndices = Collections.unmodifiableList(interpMoteIndices);
            this.windMoteInterpolatedIndexSet = Collections.unmodifiableSet(new HashSet<>(interpMoteIndices));
            this.windMoteHotspots = Collections.unmodifiableList(moteHotspots);
            this.parCheckpoints = Collections.emptyList();
            this.finalSprintBoostStartInterpolatedIndex = -1;
        }

        public TrialRoute(
                TrialLocation location,
                TrialRank rank,
                List<RouteWaypoint> waypoints,
                List<ToadFlagColor> toadOrder)
        {
            this.location = location;
            this.rank = rank;
            List<RouteWaypoint> safeWaypoints = new ArrayList<>();
            if (waypoints != null)
            {
                for (RouteWaypoint waypoint : waypoints)
                {
                    if (waypoint != null && waypoint.getPoint() != null)
                    {
                        safeWaypoints.add(waypoint);
                    }
                }
            }
            List<WorldPoint> extractedRaw = new ArrayList<>(safeWaypoints.size());
            for (RouteWaypoint waypoint : safeWaypoints)
            {
                extractedRaw.add(waypoint.getPoint());
            }
            this.rawPoints = Collections.unmodifiableList(extractedRaw);
            this.toadOrder = toadOrder != null
                    ? Collections.unmodifiableList(new ArrayList<>(toadOrder))
                    : Collections.emptyList();

            Map<Integer, Integer> indexMap = new HashMap<>();
            List<WorldPoint> interpPoints = interpolateRoute(this.rawPoints, DEFAULT_INTERPOLATION_SPACING, indexMap);
            this.interpolatedPoints = Collections.unmodifiableList(interpPoints);

            List<RouteSegment> interpSegments = new ArrayList<>(Collections.nCopies(interpPoints.size(), RouteSegment.DEFAULT));
            for (int rawIdx = 0; rawIdx < safeWaypoints.size(); rawIdx++)
            {
                RouteSegment seg = safeWaypoints.get(rawIdx).getSegment() != null
                        ? safeWaypoints.get(rawIdx).getSegment()
                        : RouteSegment.DEFAULT;
                Integer start = indexMap.get(rawIdx);
                if (start == null)
                {
                    continue;
                }
                int end = (rawIdx + 1 < safeWaypoints.size() && indexMap.get(rawIdx + 1) != null)
                        ? indexMap.get(rawIdx + 1)
                        : interpPoints.size();
                for (int j = start; j < end && j < interpSegments.size(); j++)
                {
                    interpSegments.set(j, seg);
                }
            }
            this.interpolatedSegments = Collections.unmodifiableList(interpSegments);

            Map<Integer, String> callouts = new HashMap<>();
            List<Integer> interpMoteIndices = new ArrayList<>();
            List<WorldPoint> moteHotspots = new ArrayList<>();
            List<ParCheckpoint> checkpoints = new ArrayList<>();
            int sprintStartIdx = -1;

            for (int rawIdx = 0; rawIdx < safeWaypoints.size(); rawIdx++)
            {
                RouteWaypoint waypoint = safeWaypoints.get(rawIdx);
                Integer mapped = indexMap.get(rawIdx);
                if (waypoint.getCallout() != null && mapped != null)
                {
                    callouts.put(mapped, waypoint.getCallout());
                }
                if (waypoint.isWindMoteHotspot())
                {
                    moteHotspots.add(waypoint.getPoint());
                    if (mapped != null)
                    {
                        interpMoteIndices.add(mapped);
                    }
                }
                if (sprintStartIdx < 0 && waypoint.isFinalSprintBoostStart() && mapped != null)
                {
                    sprintStartIdx = mapped;
                }
                if (waypoint.getParLabel() != null && mapped != null)
                {
                    checkpoints.add(new ParCheckpoint(mapped, waypoint.getParLabel(), waypoint.getParTimeSeconds()));
                }
            }

            this.interpolatedCallouts = Collections.unmodifiableMap(callouts);
            this.windMoteInterpolatedIndices = Collections.unmodifiableList(interpMoteIndices);
            this.windMoteInterpolatedIndexSet = Collections.unmodifiableSet(new HashSet<>(interpMoteIndices));
            this.windMoteHotspots = Collections.unmodifiableList(moteHotspots);
            this.parCheckpoints = Collections.unmodifiableList(checkpoints);
            this.finalSprintBoostStartInterpolatedIndex = sprintStartIdx;
        }

        public boolean isInFinalSprintBoostZone(int currentInterpolatedIndex)
        {
            return finalSprintBoostStartInterpolatedIndex >= 0
                    && currentInterpolatedIndex >= finalSprintBoostStartInterpolatedIndex;
        }

        public RouteSegment getSegmentAtInterpolatedIndex(int index)
        {
            if (interpolatedSegments.isEmpty())
            {
                return RouteSegment.DEFAULT;
            }
            int clamped = Math.max(0, Math.min(index, interpolatedSegments.size() - 1));
            return interpolatedSegments.get(clamped);
        }

        public String getCalloutAtInterpolatedIndex(int index)
        {
            return interpolatedCallouts.get(index);
        }

        public boolean isWindMoteInterpolatedIndex(int index)
        {
            return windMoteInterpolatedIndexSet.contains(index);
        }

        public ParCheckpoint getNextParCheckpoint(int currentInterpolatedIndex)
        {
            if (parCheckpoints.isEmpty())
            {
                return null;
            }
            for (ParCheckpoint cp : parCheckpoints)
            {
                if (cp.getInterpolatedIndex() >= currentInterpolatedIndex)
                {
                    return cp;
                }
            }
            return parCheckpoints.get(parCheckpoints.size() - 1);
        }
    }

    private static final List<WorldPoint> TEMPOR_SWORDFISH = Arrays.asList(
            new WorldPoint(3035, 2922, 0),
            new WorldPoint(3025, 2911, 0),
            new WorldPoint(3017, 2900, 0),
            new WorldPoint(2996, 2896, 0),
            new WorldPoint(2994, 2882, 0),
            new WorldPoint(2979, 2866, 0),
            new WorldPoint(2983, 2839, 0),
            new WorldPoint(2979, 2827, 0),
            new WorldPoint(2990, 2809, 0),
            new WorldPoint(3001, 2787, 0),
            new WorldPoint(3013, 2769, 0),
            new WorldPoint(3022, 2762, 0),
            new WorldPoint(3039, 2760, 0),
            new WorldPoint(3056, 2763, 0),
            new WorldPoint(3054, 2763, 0),
            new WorldPoint(3057, 2792, 0),
            new WorldPoint(3065, 2811, 0),
            new WorldPoint(3078, 2827, 0),
            new WorldPoint(3078, 2864, 0),
            new WorldPoint(3084, 2875, 0),
            new WorldPoint(3091, 2887, 0),
            new WorldPoint(3072, 2916, 0),
            new WorldPoint(3052, 2920, 0),
            new WorldPoint(3035, 2922, 0)
    );

    private static final List<WorldPoint> TEMPOR_SHARK = Arrays.asList(
            new WorldPoint(3035, 2922, 0),
            new WorldPoint(3017, 2898, 0),
            new WorldPoint(3017, 2889, 0),
            new WorldPoint(3001, 2869, 0),
            new WorldPoint(3002, 2858, 0),
            new WorldPoint(3004, 2827, 0),
            new WorldPoint(3009, 2816, 0),
            new WorldPoint(3019, 2814, 0),
            new WorldPoint(3027, 2798, 0),
            new WorldPoint(3039, 2778, 0),
            new WorldPoint(3045, 2777, 0),
            new WorldPoint(3057, 2792, 0),
            new WorldPoint(3069, 2814, 0),
            new WorldPoint(3076, 2825, 0),
            new WorldPoint(3082, 2873, 0),
            new WorldPoint(3076, 2883, 0),
            new WorldPoint(3077, 2896, 0),
            new WorldPoint(3060, 2906, 0),
            new WorldPoint(3040, 2921, 0),
            new WorldPoint(3027, 2913, 0),
            new WorldPoint(3013, 2910, 0),
            new WorldPoint(2994, 2896, 0),
            new WorldPoint(2994, 2882, 0),
            new WorldPoint(2977, 2865, 0),
            new WorldPoint(2982, 2847, 0),
            new WorldPoint(2979, 2830, 0),
            new WorldPoint(2991, 2806, 0),
            new WorldPoint(3014, 2763, 0),
            new WorldPoint(3038, 2758, 0),
            new WorldPoint(3054, 2761, 0),
            new WorldPoint(3066, 2768, 0),
            new WorldPoint(3075, 2776, 0),
            new WorldPoint(3084, 2801, 0),
            new WorldPoint(3081, 2813, 0),
            new WorldPoint(3094, 2828, 0),
            new WorldPoint(3093, 2843, 0),
            new WorldPoint(3093, 2864, 0),
            new WorldPoint(3100, 2872, 0),
            new WorldPoint(3092, 2884, 0),
            new WorldPoint(3073, 2916, 0),
            new WorldPoint(3053, 2921, 0),
            new WorldPoint(3035, 2922, 0)
    );

    private static final List<WorldPoint> TEMPOR_MARLIN = Arrays.asList(
            new WorldPoint(3035, 2922, 0),
            new WorldPoint(3017, 2898, 0),
            new WorldPoint(3017, 2889, 0),
            new WorldPoint(3001, 2869, 0),
            new WorldPoint(3002, 2858, 0),
            new WorldPoint(3004, 2827, 0),
            new WorldPoint(3009, 2816, 0),
            new WorldPoint(3019, 2814, 0),
            new WorldPoint(3028, 2815, 0),
            new WorldPoint(3027, 2798, 0),
            new WorldPoint(3039, 2778, 0),
            new WorldPoint(3045, 2777, 0),
            new WorldPoint(3057, 2792, 0),
            new WorldPoint(3069, 2814, 0),
            new WorldPoint(3076, 2825, 0),
            new WorldPoint(3078, 2863, 0),
            new WorldPoint(3082, 2873, 0),
            new WorldPoint(3073, 2875, 0),
            new WorldPoint(3060, 2882, 0),
            new WorldPoint(3060, 2906, 0),
            new WorldPoint(3035, 2917, 0),
            new WorldPoint(3027, 2913, 0),
            new WorldPoint(3013, 2910, 0),
            new WorldPoint(2994, 2896, 0),
            new WorldPoint(2994, 2882, 0),
            new WorldPoint(2977, 2865, 0),
            new WorldPoint(2982, 2847, 0),
            new WorldPoint(2979, 2830, 0),
            new WorldPoint(2991, 2806, 0),
            new WorldPoint(3002, 2788, 0),
            new WorldPoint(3016, 2776, 0),
            new WorldPoint(3038, 2771, 0),
            new WorldPoint(3045, 2776, 0),
            new WorldPoint(3066, 2768, 0),
            new WorldPoint(3075, 2776, 0),
            new WorldPoint(3084, 2801, 0),
            new WorldPoint(3081, 2813, 0),
            new WorldPoint(3094, 2828, 0),
            new WorldPoint(3093, 2843, 0),
            new WorldPoint(3093, 2864, 0),
            new WorldPoint(3100, 2872, 0),
            new WorldPoint(3092, 2884, 0),
            new WorldPoint(3073, 2916, 0),
            new WorldPoint(3053, 2921, 0),
            new WorldPoint(3035, 2922, 0),
            new WorldPoint(3012, 2910, 0),
            new WorldPoint(2993, 2895, 0),
            new WorldPoint(2979, 2883, 0),
            new WorldPoint(2962, 2882, 0),
            new WorldPoint(2956, 2872, 0),
            new WorldPoint(2965, 2865, 0),
            new WorldPoint(2966, 2851, 0),
            new WorldPoint(2958, 2840, 0),
            new WorldPoint(2953, 2810, 0),
            new WorldPoint(2968, 2794, 0),
            new WorldPoint(2983, 2787, 0),
            new WorldPoint(2987, 2777, 0),
            new WorldPoint(3004, 2768, 0),
            new WorldPoint(3037, 2761, 0),
            new WorldPoint(3056, 2761, 0),
            new WorldPoint(3068, 2766, 0),
            new WorldPoint(3090, 2764, 0),
            new WorldPoint(3096, 2775, 0),
            new WorldPoint(3103, 2797, 0),
            new WorldPoint(3110, 2825, 0),
            new WorldPoint(3118, 2836, 0),
            new WorldPoint(3117, 2850, 0),
            new WorldPoint(3121, 2864, 0),
            new WorldPoint(3103, 2878, 0),
            new WorldPoint(3082, 2900, 0),
            new WorldPoint(3072, 2917, 0),
            new WorldPoint(3059, 2921, 0),
            new WorldPoint(3035, 2922, 0)
    );

    private static final List<WorldPoint> JUBBLY_SWORDFISH = Arrays.asList(
            new WorldPoint(2436, 3018, 0),
            new WorldPoint(2423, 3012, 0),
            new WorldPoint(2413, 3015, 0),
            new WorldPoint(2396, 3010, 0),
            new WorldPoint(2373, 3008, 0),
            new WorldPoint(2357, 2991, 0),
            new WorldPoint(2353, 2979, 0),
            new WorldPoint(2342, 2974, 0),
            new WorldPoint(2323, 2976, 0),
            new WorldPoint(2309, 2974, 0),
            new WorldPoint(2285, 2980, 0),
            new WorldPoint(2267, 2990, 0),
            new WorldPoint(2251, 2995, 0),
            new WorldPoint(2239, 3005, 0),
            new WorldPoint(2239, 3016, 0),
            new WorldPoint(2252, 3025, 0),
            new WorldPoint(2261, 3021, 0),
            new WorldPoint(2281, 2999, 0),
            new WorldPoint(2298, 3002, 0),
            new WorldPoint(2300, 3014, 0),
            new WorldPoint(2311, 3021, 0),
            new WorldPoint(2352, 3004, 0),
            new WorldPoint(2360, 2999, 0),
            new WorldPoint(2358, 2969, 0),
            new WorldPoint(2358, 2960, 0),
            new WorldPoint(2374, 2940, 0),
            new WorldPoint(2428, 2939, 0),
            new WorldPoint(2435, 2949, 0),
            new WorldPoint(2436, 2985, 0),
            new WorldPoint(2437, 2990, 0),
            new WorldPoint(2433, 3005, 0),
            new WorldPoint(2436, 3018, 0)
    );

    private static final List<ToadFlagColor> JUBBLY_SWORDFISH_TOADS = Arrays.asList(
            ToadFlagColor.ORANGE,
            ToadFlagColor.TEAL,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE
    );

    private static final List<WorldPoint> JUBBLY_SHARK = Arrays.asList(
            new WorldPoint(2436, 3018, 0),
            new WorldPoint(2422, 3012, 0),
            new WorldPoint(2413, 3016, 0),
            new WorldPoint(2402, 3017, 0),
            new WorldPoint(2395, 3010, 0),
            new WorldPoint(2378, 3008, 0),
            new WorldPoint(2362, 2998, 0),
            new WorldPoint(2351, 2979, 0),
            new WorldPoint(2340, 2973, 0),
            new WorldPoint(2330, 2974, 0),
            new WorldPoint(2299, 2975, 0),
            new WorldPoint(2276, 2984, 0),
            new WorldPoint(2263, 2992, 0),
            new WorldPoint(2250, 2993, 0),
            new WorldPoint(2239, 3007, 0),
            new WorldPoint(2240, 3016, 0),
            new WorldPoint(2250, 3023, 0),
            new WorldPoint(2253, 3025, 0),
            new WorldPoint(2261, 3021, 0),
            new WorldPoint(2278, 3001, 0),
            new WorldPoint(2295, 3000, 0),
            new WorldPoint(2299, 3007, 0),
            new WorldPoint(2302, 3017, 0),
            new WorldPoint(2310, 3021, 0),
            new WorldPoint(2329, 3016, 0),
            new WorldPoint(2339, 3004, 0),
            new WorldPoint(2345, 2990, 0),
            new WorldPoint(2359, 2974, 0),
            new WorldPoint(2358, 2965, 0),
            new WorldPoint(2365, 2948, 0),
            new WorldPoint(2373, 2939, 0),
            new WorldPoint(2386, 2940, 0),
            new WorldPoint(2399, 2939, 0),
            new WorldPoint(2420, 2938, 0),
            new WorldPoint(2426, 2936, 0),
            new WorldPoint(2434, 2949, 0),
            new WorldPoint(2434, 2969, 0),
            new WorldPoint(2438, 2989, 0),
            new WorldPoint(2438, 2989, 0),
            new WorldPoint(2434, 2998, 0),
            new WorldPoint(2432, 3021, 0),
            new WorldPoint(2413, 3026, 0),
            new WorldPoint(2402, 3021, 0),
            new WorldPoint(2394, 3020, 0),
            new WorldPoint(2382, 3025, 0),
            new WorldPoint(2370, 3022, 0),
            new WorldPoint(2357, 3025, 0),
            new WorldPoint(2340, 3031, 0),
            new WorldPoint(2333, 3028, 0),
            new WorldPoint(2327, 3016, 0),
            new WorldPoint(2339, 3006, 0),
            new WorldPoint(2353, 3005, 0),
            new WorldPoint(2379, 2993, 0),
            new WorldPoint(2384, 2985, 0),
            new WorldPoint(2379, 2974, 0),
            new WorldPoint(2388, 2959, 0),
            new WorldPoint(2403, 2951, 0),
            new WorldPoint(2413, 2955, 0),
            new WorldPoint(2420, 2959, 0),
            new WorldPoint(2424, 2974, 0),
            new WorldPoint(2418, 2988, 0),
            new WorldPoint(2414, 2993, 0),
            new WorldPoint(2417, 3003, 0),
            new WorldPoint(2436, 3023, 0)
    );

    private static final List<ToadFlagColor> JUBBLY_SHARK_TOADS = Arrays.asList(
            ToadFlagColor.YELLOW,
            ToadFlagColor.RED,
            ToadFlagColor.ORANGE,
            ToadFlagColor.TEAL,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE,
            ToadFlagColor.BLUE,
            ToadFlagColor.ORANGE,
            ToadFlagColor.TEAL,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE
    );

    // OSRS Wiki Alternate Marlin route (Module:Tile_markers/Jubbly_Marlin_Alternate.json, 5:10 target).
    private static final List<RouteWaypoint> JUBBLY_MARLIN_WAYPOINTS = Arrays.asList(
            // Lap 1 (Green) - 55 points
            wp(2436, 3018, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2421, 3014, RouteSegment.JUBBLY_LAP_1_GREEN, "START HERE"),
            wp(2413, 3016, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2402, 3018, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2393, 3020, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2380, 3024, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2371, 3022, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2353, 3028, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2341, 3031, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2323, 3037, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2316, 3042, RouteSegment.JUBBLY_LAP_1_GREEN, "HARD LEFT"),
            wp(2307, 3034, RouteSegment.JUBBLY_LAP_1_GREEN, "HARD RIGHT"),
            wp(2302, 3034, RouteSegment.JUBBLY_LAP_1_GREEN, "TRIM"),
            boost(2286, 3034, RouteSegment.JUBBLY_LAP_1_GREEN, "BOOST"),
            wp(2281, 3031, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2270, 3027, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2256, 3024, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2248, 3023, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2241, 3016, RouteSegment.JUBBLY_LAP_1_GREEN),
            par(2239, 3008, RouteSegment.JUBBLY_LAP_1_GREEN, "LAP 1 SUPPLY (0:45)", "Lap 1 Supply", 45),
            wp(2242, 3000, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2250, 2992, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2280, 2978, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2297, 2978, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2320, 2976, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2323, 2978, RouteSegment.JUBBLY_LAP_1_GREEN, "TRIM"),
            wp(2326, 2982, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2333, 2977, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2345, 2975, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2353, 2977, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2358, 2964, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2366, 2949, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2375, 2935, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2385, 2925, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2400, 2925, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2415, 2925, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2426, 2935, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2428, 2938, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2434, 2949, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2431, 2951, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2417, 2958, RouteSegment.JUBBLY_LAP_1_GREEN),
            boost(2411, 2966, RouteSegment.JUBBLY_LAP_1_GREEN, "BOOST (RAPID)"),
            wp(2407, 2967, RouteSegment.JUBBLY_LAP_1_GREEN),
            boost(2401, 2978, RouteSegment.JUBBLY_LAP_1_GREEN, "BOOST (RAPID)"),
            wp(2397, 2980, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2395, 2996, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2396, 3010, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2406, 3023, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2412, 3026, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2420, 3026, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2428, 3022, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2433, 3015, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2434, 3006, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2434, 3001, RouteSegment.JUBBLY_LAP_1_GREEN),
            wp(2435, 2999, RouteSegment.JUBBLY_LAP_1_GREEN, "LAP 2 (ORANGE)"),

            // Lap 2 Part 1 (Orange) - 35 points
            wp(2439, 2990, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2435, 2986, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2433, 2977, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2427, 2976, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2423, 2975, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2418, 2965, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2419, 2959, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2409, 2948, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2401, 2951, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2390, 2956, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2385, 2952, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2377, 2939, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2370, 2930, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2355, 2930, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2345, 2935, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2335, 2949, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2333, 2956, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2332, 2972, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2345, 2977, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2350, 2983, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2345, 2991, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2345, 2996, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2339, 3006, RouteSegment.JUBBLY_LAP_2_ORANGE, "GO LEFT!"),
            wp(2330, 3016, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2320, 3019, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2312, 3020, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2302, 3018, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2299, 3008, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2296, 2999, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2286, 2999, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2274, 3005, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2266, 3015, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2255, 3023, RouteSegment.JUBBLY_LAP_2_ORANGE),
            wp(2245, 3022, RouteSegment.JUBBLY_LAP_2_ORANGE),
            par(2237, 3009, RouteSegment.JUBBLY_LAP_2_ORANGE, "LAP 2 SUPPLY (3:15)", "Lap 2 Supply", 195),

            // Lap 2 Part 2 (Yellow - Resupply) - 26 points
            wp(2255, 2997, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2269, 2990, RouteSegment.JUBBLY_LAP_2_YELLOW),
            boost(2293, 2979, RouteSegment.JUBBLY_LAP_2_YELLOW, "BOOST"),
            wp(2298, 2982, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2301, 2990, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2300, 2999, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2299, 3008, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2305, 3018, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2312, 3020, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2320, 3019, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2333, 3012, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2339, 3006, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2344, 3007, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2348, 3007, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2353, 3005, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2362, 2998, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2379, 2993, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2384, 2991, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2396, 2991, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2409, 2991, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2414, 2992, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2416, 3001, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2424, 3011, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2434, 3012, RouteSegment.JUBBLY_LAP_2_YELLOW),
            wp(2443, 3008, RouteSegment.JUBBLY_LAP_2_YELLOW),
            par(2446, 3004, RouteSegment.JUBBLY_LAP_2_YELLOW, "START LAP 3 (4:05)", "Lap 3 Start", 245),

            // Lap 3 (Red) - 31 points
            wp(2447, 3001, RouteSegment.JUBBLY_LAP_3_RED),
            boost(2447, 2995, RouteSegment.JUBBLY_LAP_3_RED, "BOOST (RAPID)"),
            wp(2447, 2989, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2447, 2977, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2449, 2971, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2463, 2962, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2466, 2950, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2463, 2944, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2451, 2931, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2439, 2927, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2428, 2933, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2421, 2938, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2409, 2939, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2391, 2939, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2386, 2939, RouteSegment.JUBBLY_LAP_3_RED, "HARD RIGHT"),
            wp(2380, 2943, RouteSegment.JUBBLY_LAP_3_RED),
            boostSprintStart(2383, 2950, RouteSegment.JUBBLY_LAP_3_RED, "BOOST WHENEVER"),
            wp(2387, 2956, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2387, 2963, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2382, 2970, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2383, 2981, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2378, 2991, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2370, 3002, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2376, 3008, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2392, 3008, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2400, 3010, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2411, 3013, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2418, 3010, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2424, 3010, RouteSegment.JUBBLY_LAP_3_RED),
            wp(2431, 3010, RouteSegment.JUBBLY_LAP_3_RED),
            par(2436, 3018, RouteSegment.JUBBLY_LAP_3_RED, "FINISH (5:10)", "Finish", 310)
    );

    private static final List<ToadFlagColor> JUBBLY_MARLIN_TOADS = Arrays.asList(
            // Lap 1 Green (4)
            ToadFlagColor.ORANGE,
            ToadFlagColor.TEAL,
            ToadFlagColor.WHITE,
            ToadFlagColor.PINK,
            // Lap 2 Pt 1 Orange (5)
            ToadFlagColor.TEAL,
            ToadFlagColor.ORANGE,
            ToadFlagColor.BLUE,
            ToadFlagColor.RED,
            ToadFlagColor.YELLOW,
            // Lap 2 Pt 2 Yellow (5)
            ToadFlagColor.YELLOW,
            ToadFlagColor.RED,
            ToadFlagColor.BLUE,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE,
            // Lap 3 Red (4)
            ToadFlagColor.TEAL,
            ToadFlagColor.ORANGE,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE
    );

    private static List<RouteWaypoint> buildJubblyMarlinShortcutWaypoints(List<RouteWaypoint> base)
    {
        List<RouteWaypoint> result = new ArrayList<>();
        WorldPoint loopStart = new WorldPoint(2266, 3015, 0);
        WorldPoint loopEnd = new WorldPoint(2237, 3009, 0);
        for (int i = 0; i < base.size(); i++)
        {
            RouteWaypoint current = base.get(i);
            if (current.getSegment() == RouteSegment.JUBBLY_LAP_2_ORANGE
                    && loopStart.equals(current.getPoint())
                    && i + 3 < base.size()
                    && loopEnd.equals(base.get(i + 3).getPoint()))
            {
                result.add(boost(2264, 3007, RouteSegment.JUBBLY_LAP_2_ORANGE, "BOOST SHORTCUT"));
                result.add(wp(2259, 3004, RouteSegment.JUBBLY_LAP_2_ORANGE, "GRAB TOADS"));
                result.add(par(2252, 3005, RouteSegment.JUBBLY_LAP_2_ORANGE, "LAP 2 SUPPLY (3:15)", "Lap 2 Supply", 195));
                i += 3;
                continue;
            }
            result.add(current);
        }
        return result;
    }

    private static final TrialRoute JUBBLY_MARLIN_SHORTCUT_ROUTE = new TrialRoute(
            TrialLocation.JUBBLY_JIVE,
            TrialRank.MARLIN,
            buildJubblyMarlinShortcutWaypoints(JUBBLY_MARLIN_WAYPOINTS),
            JUBBLY_MARLIN_TOADS
    );

    public static final List<TrialRoute> ALL_ROUTES = Collections.unmodifiableList(Arrays.asList(
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.SWORDFISH, TEMPOR_SWORDFISH, null, null),
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.SHARK, TEMPOR_SHARK, null, null),
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.MARLIN, TEMPOR_MARLIN, null, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.SWORDFISH, JUBBLY_SWORDFISH, JUBBLY_SWORDFISH_TOADS, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.SHARK, JUBBLY_SHARK, JUBBLY_SHARK_TOADS, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.MARLIN, JUBBLY_MARLIN_WAYPOINTS, JUBBLY_MARLIN_TOADS)
    ));

    public static final Set<Integer> ALL_TOAD_FLAG_OBJECT_IDS = Collections.unmodifiableSet(buildToadFlagIdSet());

    private static Set<Integer> buildToadFlagIdSet()
    {
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (ToadFlagColor color : ToadFlagColor.values())
        {
            ids.add(color.getPillarParentId());
            ids.add(color.getClickboxParentId());
        }
        return ids;
    }

    private SailingTrialRoutes()
    {
    }

    public static TrialRoute find(TrialLocation location, TrialRank rank)
    {
        if (location == null || rank == null)
        {
            return null;
        }
        for (TrialRoute route : ALL_ROUTES)
        {
            if (route.getLocation() == location && route.getRank() == rank)
            {
                return route;
            }
        }
        return null;
    }

    public static TrialRoute find(TrialLocation location, TrialRank rank, boolean useJubblyLap2SupplyShortcut)
    {
        if (useJubblyLap2SupplyShortcut
                && location == TrialLocation.JUBBLY_JIVE
                && rank == TrialRank.MARLIN)
        {
            return JUBBLY_MARLIN_SHORTCUT_ROUTE;
        }
        return find(location, rank);
    }

    /**
     * Linearly interpolates waypoints at roughly {@code spacing} tile intervals, populating
     * {@code rawToInterpolatedIndex} with the closest interpolated index for each original waypoint.
     */
    public static List<WorldPoint> interpolateRoute(
            List<WorldPoint> originalPoints,
            double spacing,
            Map<Integer, Integer> rawToInterpolatedIndex)
    {
        if (originalPoints == null || originalPoints.size() < 2 || spacing <= 0)
        {
            return originalPoints != null ? new ArrayList<>(originalPoints) : Collections.emptyList();
        }

        List<WorldPoint> result = new ArrayList<>();
        for (int i = 0; i < originalPoints.size() - 1; i++)
        {
            WorldPoint a = originalPoints.get(i);
            WorldPoint b = originalPoints.get(i + 1);
            if (rawToInterpolatedIndex != null)
            {
                rawToInterpolatedIndex.put(i, result.size());
            }
            result.add(a);

            double dx = b.getX() - a.getX();
            double dy = b.getY() - a.getY();
            double dist = Math.hypot(dx, dy);
            if (dist > spacing)
            {
                int segments = (int) Math.floor(dist / spacing);
                for (int s = 1; s < segments; s++)
                {
                    double t = (double) s / segments;
                    int x = (int) Math.round(a.getX() + dx * t);
                    int y = (int) Math.round(a.getY() + dy * t);
                    WorldPoint interp = new WorldPoint(x, y, a.getPlane());
                    if (!interp.equals(result.get(result.size() - 1)) && !interp.equals(b))
                    {
                        result.add(interp);
                    }
                }
            }
        }
        int lastIdx = originalPoints.size() - 1;
        if (rawToInterpolatedIndex != null)
        {
            rawToInterpolatedIndex.put(lastIdx, result.size());
        }
        result.add(originalPoints.get(lastIdx));
        return result;
    }
}
