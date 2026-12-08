package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Queue;

/**
 * Pure geometry clustering for Sailing port dock buoys and arrival state machine for
 * triggering a single one-shot "Stop-navigating" helm assist when entering a dock.
 */
public final class SailingDockZoneDetector
{
    public static final int CLUSTER_LINK_DISTANCE = 18;
    public static final int MIN_OUTSIDE_TICKS_TO_ARM = 3;
    public static final int STOP_DISPATCH_DEBOUNCE_TICKS = 2;
    public static final int MAX_STOP_WINDOW_TICKS = 10;

    private SailingDockZoneDetector()
    {
    }

    /**
     * Returns true if {@code objectId} is a perimeter dock buoy ({@link ObjectID1#BUOY_DOCK_DEFAULT01}).
     */
    public static boolean isDockBuoyId(int objectId)
    {
        return objectId == ObjectID1.BUOY_DOCK_DEFAULT01;
    }

    /**
     * Returns true if {@code objectId} is a port mooring buoy, gangplank, or mooring point anchoring a dock cluster.
     */
    public static boolean isDockAnchorId(int objectId)
    {
        return (objectId >= ObjectID1.SAILING_DOCKING_BUOY_PORT_SARIM
                && objectId <= ObjectID1.SAILING_DOCKING_BUOY_GRIMSTONE)
                || objectId == ObjectID1.SAILING_DOCKING_BUOY_WYRMSCRAIG
                || objectId == ObjectID1.SAILING_DOCKING_BUOY_WYRMSCRAIG_CAVE
                || objectId == ObjectID1.SAILING_DOCKING_BUOY_THE_GRAVEYARD
                || (objectId >= ObjectID1.SAILING_GANGPLANK_DISEMBARK
                && objectId <= ObjectID1.SAILING_MOORING_GRIMSTONE)
                || objectId == ObjectID1.SAILING_MOORING_THE_GRAVEYARD;
    }

    /**
     * Clusters dock buoys and port/mooring anchors into distinct bounding-box {@link DockZone}s.
     */
    public static List<DockZone> buildDockZones(
            Collection<WorldPoint> buoyPoints,
            Collection<WorldPoint> anchorPoints)
    {
        List<ClusterNode> nodes = new ArrayList<>();
        if (buoyPoints != null)
        {
            for (WorldPoint wp : buoyPoints)
            {
                if (wp != null)
                {
                    nodes.add(new ClusterNode(wp, true));
                }
            }
        }
        if (anchorPoints != null)
        {
            for (WorldPoint wp : anchorPoints)
            {
                if (wp != null)
                {
                    nodes.add(new ClusterNode(wp, false));
                }
            }
        }
        if (nodes.size() < 2)
        {
            return Collections.emptyList();
        }

        boolean[] visited = new boolean[nodes.size()];
        List<DockZone> zones = new ArrayList<>();
        Queue<Integer> queue = new ArrayDeque<>();

        for (int i = 0; i < nodes.size(); i++)
        {
            if (visited[i])
            {
                continue;
            }
            visited[i] = true;
            queue.add(i);

            int minX = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            int plane = nodes.get(i).point.getPlane();
            int buoyCount = 0;
            int totalCount = 0;

            while (!queue.isEmpty())
            {
                int idx = queue.poll();
                ClusterNode current = nodes.get(idx);
                WorldPoint pt = current.point;
                minX = Math.min(minX, pt.getX());
                maxX = Math.max(maxX, pt.getX());
                minY = Math.min(minY, pt.getY());
                maxY = Math.max(maxY, pt.getY());
                if (current.isBuoy)
                {
                    buoyCount++;
                }
                totalCount++;

                for (int j = 0; j < nodes.size(); j++)
                {
                    if (visited[j])
                    {
                        continue;
                    }
                    WorldPoint candidate = nodes.get(j).point;
                    if (candidate.getPlane() != plane)
                    {
                        continue;
                    }
                    int chebyshev = Math.max(
                            Math.abs(pt.getX() - candidate.getX()),
                            Math.abs(pt.getY() - candidate.getY())
                    );
                    if (chebyshev <= CLUSTER_LINK_DISTANCE)
                    {
                        visited[j] = true;
                        queue.add(j);
                    }
                }
            }

            if (buoyCount >= 1 && totalCount >= 2 && maxX > minX && maxY > minY)
            {
                zones.add(new DockZone(minX, maxX, minY, maxY, plane));
            }
        }

        return Collections.unmodifiableList(zones);
    }

    /**
     * Returns true if {@code boatPos} lies inside any clustered {@link DockZone}.
     */
    public static boolean isInsideAnyDockZone(WorldPoint boatPos, List<DockZone> zones)
    {
        if (boatPos == null || zones == null || zones.isEmpty())
        {
            return false;
        }
        for (DockZone zone : zones)
        {
            if (zone != null && zone.containsBoat(boatPos))
            {
                return true;
            }
        }
        return false;
    }

    private static final class ClusterNode
    {
        private final WorldPoint point;
        private final boolean isBuoy;

        private ClusterNode(WorldPoint point, boolean isBuoy)
        {
            this.point = point;
            this.isBuoy = isBuoy;
        }
    }

    /**
     * Bounding rectangle around a single port's dock buoys and shore anchors.
     */
    @Value
    public static class DockZone
    {
        int minX;
        int maxX;
        int minY;
        int maxY;
        int plane;

        /**
         * Returns true when {@code boatPos} is inside the docking perimeter, insetting wide bounds
         * by 1 tile so boats grazing outer buoys are not prematurely stopped.
         */
        public boolean containsBoat(WorldPoint boatPos)
        {
            if (boatPos == null || boatPos.getPlane() != plane)
            {
                return false;
            }
            int insetX = (maxX - minX >= 6) ? 1 : 0;
            int insetY = (maxY - minY >= 6) ? 1 : 0;
            return boatPos.getX() >= minX + insetX
                    && boatPos.getX() <= maxX - insetX
                    && boatPos.getY() >= minY + insetY
                    && boatPos.getY() <= maxY - insetY;
        }
    }

    /**
     * Tracks sea-to-dock arrival transitions so "Stop-navigating" fires once per dock arrival
     * and never fights the player while departing a dock.
     */
    public static final class DockStopStateMachine
    {
        @Getter
        private int outsideDockTicks = 0;

        @Getter
        private boolean armedForDockStop = false;

        @Getter
        private boolean stopPending = false;

        private int stopPendingStartTick = -100;
        private int lastStopDispatchTick = -100;

        public void reset()
        {
            outsideDockTicks = 0;
            armedForDockStop = false;
            stopPending = false;
            stopPendingStartTick = -100;
            lastStopDispatchTick = -100;
        }

        /**
         * Updates arrival hysteresis and returns true on ticks where a "Stop-navigating" click should be dispatched.
         */
        public boolean updateAndShouldStopNavigating(
                boolean enabled,
                boolean boardedBoat,
                boolean navigating,
                boolean inTrial,
                boolean insideDockBuoys,
                int currentTick)
        {
            if (!boardedBoat)
            {
                reset();
                return false;
            }
            if (inTrial)
            {
                outsideDockTicks = 0;
                armedForDockStop = false;
                stopPending = false;
                return false;
            }
            if (!insideDockBuoys)
            {
                stopPending = false;
                outsideDockTicks++;
                if (outsideDockTicks >= MIN_OUTSIDE_TICKS_TO_ARM)
                {
                    armedForDockStop = true;
                }
                return false;
            }

            outsideDockTicks = 0;
            if (!navigating || !enabled)
            {
                armedForDockStop = false;
                stopPending = false;
                return false;
            }
            if (armedForDockStop)
            {
                armedForDockStop = false;
                stopPending = true;
                stopPendingStartTick = currentTick;
            }
            if (!stopPending)
            {
                return false;
            }
            if (currentTick - stopPendingStartTick > MAX_STOP_WINDOW_TICKS)
            {
                stopPending = false;
                return false;
            }
            if (currentTick - lastStopDispatchTick < STOP_DISPATCH_DEBOUNCE_TICKS)
            {
                return false;
            }
            return true;
        }

        public void markDispatched(int currentTick)
        {
            this.lastStopDispatchTick = currentTick;
        }
    }
}
