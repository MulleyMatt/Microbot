package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathfinderConfig;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.SplitFlagMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.TransportPlanningPolicy;

import java.util.Collections;
import java.util.Set;

/**
 * Isolated per-search {@link PathfinderConfig} subclass so {@code Pathfinder.run()} executes with
 * zero dependency on {@code ShortestPathPlugin}'s mutable static state or client-thread hooks.
 */
public final class RoutePathfinderEngineConfig extends PathfinderConfig
{
    private final long cutoffMillis;
    private final boolean avoidWildernessFlag;
    private final boolean avoidDangerousNpcsFlag;
    private final int distanceBeforeUsingTeleportValue;
    private final Set<Integer> restrictedPoints;

    public RoutePathfinderEngineConfig(
            SplitFlagMap mapData,
            long cutoffMillis,
            boolean avoidWilderness,
            boolean avoidDangerousNpcs,
            int distanceBeforeUsingTeleport,
            Set<Integer> restrictedPoints)
    {
        super(
                mapData,
                Collections.emptyMap(),
                Collections.emptyList(),
                null,
                null,
                TransportPlanningPolicy.ALLOW_ALL);
        this.cutoffMillis = Math.max(600L, cutoffMillis);
        this.avoidWildernessFlag = avoidWilderness;
        this.avoidDangerousNpcsFlag = avoidDangerousNpcs;
        this.distanceBeforeUsingTeleportValue = Math.max(0, distanceBeforeUsingTeleport);
        this.restrictedPoints = restrictedPoints == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(restrictedPoints);
    }

    @Override
    public long getCalculationCutoffMillis()
    {
        return cutoffMillis;
    }

    @Override
    public boolean avoidWilderness(int packedPosition, int packedNeighborPosition, boolean targetInWilderness)
    {
        return avoidWildernessFlag
                && !targetInWilderness
                && !isInWilderness(packedPosition)
                && isInWilderness(packedNeighborPosition);
    }

    @Override
    public boolean isAvoidDangerousNpcs()
    {
        return avoidDangerousNpcsFlag;
    }

    @Override
    public int getDistanceBeforeUsingTeleport()
    {
        return distanceBeforeUsingTeleportValue;
    }

    @Override
    public Set<Integer> getRestrictedPointsPacked()
    {
        return restrictedPoints;
    }

    @Override
    public boolean isIgnoreTeleportAndItems()
    {
        return false;
    }
}
