package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Getter;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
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
        private final List<ToadFlagColor> toadOrder;
        private final List<Integer> windMoteInterpolatedIndices;
        private final List<WorldPoint> windMoteHotspots;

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
            this.windMoteHotspots = Collections.unmodifiableList(moteHotspots);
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

    private static final List<WorldPoint> JUBBLY_MARLIN = Arrays.asList(
            new WorldPoint(2436, 3018, 0),
            new WorldPoint(2424, 3025, 0),
            new WorldPoint(2412, 3026, 0),
            new WorldPoint(2405, 3023, 0),
            new WorldPoint(2400, 3011, 0),
            new WorldPoint(2396, 3009, 0),
            new WorldPoint(2373, 3009, 0),
            new WorldPoint(2350, 2977, 0),
            new WorldPoint(2332, 2974, 0),
            new WorldPoint(2303, 2975, 0),
            new WorldPoint(2281, 2980, 0),
            new WorldPoint(2265, 2991, 0),
            new WorldPoint(2251, 2994, 0),
            new WorldPoint(2248, 3000, 0),
            new WorldPoint(2268, 3013, 0),
            new WorldPoint(2280, 3000, 0),
            new WorldPoint(2298, 3001, 0),
            new WorldPoint(2302, 3017, 0),
            new WorldPoint(2316, 3023, 0),
            new WorldPoint(2350, 2981, 0),
            new WorldPoint(2359, 2958, 0),
            new WorldPoint(2375, 2936, 0),
            new WorldPoint(2387, 2940, 0),
            new WorldPoint(2420, 2939, 0),
            new WorldPoint(2434, 2942, 0),
            new WorldPoint(2435, 2967, 0),
            new WorldPoint(2435, 2986, 0),
            new WorldPoint(2437, 2991, 0),
            new WorldPoint(2433, 3004, 0),
            new WorldPoint(2435, 3010, 0),
            new WorldPoint(2422, 3012, 0),
            new WorldPoint(2415, 3000, 0),
            new WorldPoint(2414, 2990, 0),
            new WorldPoint(2423, 2978, 0),
            new WorldPoint(2421, 2964, 0),
            new WorldPoint(2417, 2957, 0),
            new WorldPoint(2405, 2950, 0),
            new WorldPoint(2390, 2957, 0),
            new WorldPoint(2380, 2974, 0),
            new WorldPoint(2384, 2985, 0),
            new WorldPoint(2384, 2989, 0),
            new WorldPoint(2369, 2997, 0),
            new WorldPoint(2359, 2991, 0),
            new WorldPoint(2350, 2977, 0),
            new WorldPoint(2340, 2974, 0),
            new WorldPoint(2305, 2974, 0),
            new WorldPoint(2288, 2980, 0),
            new WorldPoint(2278, 2981, 0),
            new WorldPoint(2268, 2990, 0),
            new WorldPoint(2256, 2992, 0),
            new WorldPoint(2238, 3006, 0),
            new WorldPoint(2242, 3020, 0),
            new WorldPoint(2251, 3025, 0),
            new WorldPoint(2257, 3024, 0),
            new WorldPoint(2280, 2999, 0),
            new WorldPoint(2292, 2997, 0),
            new WorldPoint(2312, 2987, 0),
            new WorldPoint(2324, 2984, 0),
            new WorldPoint(2333, 2977, 0),
            new WorldPoint(2335, 2954, 0),
            new WorldPoint(2345, 2931, 0),
            new WorldPoint(2365, 2928, 0),
            new WorldPoint(2378, 2942, 0),
            new WorldPoint(2395, 2939, 0),
            new WorldPoint(2400, 2927, 0),
            new WorldPoint(2417, 2924, 0),
            new WorldPoint(2427, 2921, 0),
            new WorldPoint(2442, 2927, 0),
            new WorldPoint(2454, 2930, 0),
            new WorldPoint(2469, 2953, 0),
            new WorldPoint(2447, 2974, 0),
            new WorldPoint(2447, 2986, 0),
            new WorldPoint(2445, 3009, 0),
            new WorldPoint(2437, 3010, 0),
            new WorldPoint(2434, 3007, 0),
            new WorldPoint(2403, 3017, 0),
            new WorldPoint(2395, 3020, 0),
            new WorldPoint(2387, 3020, 0),
            new WorldPoint(2378, 3026, 0),
            new WorldPoint(2371, 3022, 0),
            new WorldPoint(2355, 3023, 0),
            new WorldPoint(2343, 3031, 0),
            new WorldPoint(2329, 3030, 0),
            new WorldPoint(2313, 3045, 0),
            new WorldPoint(2304, 3038, 0),
            new WorldPoint(2313, 3025, 0),
            new WorldPoint(2341, 3007, 0),
            new WorldPoint(2355, 3005, 0),
            new WorldPoint(2361, 3000, 0),
            new WorldPoint(2390, 2986, 0),
            new WorldPoint(2418, 2961, 0),
            new WorldPoint(2430, 2953, 0),
            new WorldPoint(2435, 2965, 0),
            new WorldPoint(2433, 3000, 0),
            new WorldPoint(2436, 3023, 0)
    );

    private static final List<ToadFlagColor> JUBBLY_MARLIN_TOADS = Arrays.asList(
            ToadFlagColor.YELLOW,
            ToadFlagColor.RED,
            ToadFlagColor.ORANGE,
            ToadFlagColor.TEAL,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE,
            ToadFlagColor.TEAL,
            ToadFlagColor.ORANGE,
            ToadFlagColor.BLUE,
            ToadFlagColor.YELLOW,
            ToadFlagColor.ORANGE,
            ToadFlagColor.WHITE,
            ToadFlagColor.PINK,
            ToadFlagColor.RED,
            ToadFlagColor.BLUE,
            ToadFlagColor.TEAL,
            ToadFlagColor.PINK,
            ToadFlagColor.WHITE
    );

    private static final List<Integer> JUBBLY_MARLIN_WIND_MOTES = Arrays.asList(13, 55, 71, 89, 90);

    public static final List<TrialRoute> ALL_ROUTES = Collections.unmodifiableList(Arrays.asList(
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.SWORDFISH, TEMPOR_SWORDFISH, null, null),
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.SHARK, TEMPOR_SHARK, null, null),
            new TrialRoute(TrialLocation.TEMPOR_TANTRUM, TrialRank.MARLIN, TEMPOR_MARLIN, null, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.SWORDFISH, JUBBLY_SWORDFISH, JUBBLY_SWORDFISH_TOADS, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.SHARK, JUBBLY_SHARK, JUBBLY_SHARK_TOADS, null),
            new TrialRoute(TrialLocation.JUBBLY_JIVE, TrialRank.MARLIN, JUBBLY_MARLIN, JUBBLY_MARLIN_TOADS, JUBBLY_MARLIN_WIND_MOTES)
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
