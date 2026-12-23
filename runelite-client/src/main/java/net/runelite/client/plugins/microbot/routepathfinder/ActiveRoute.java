package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportType;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathEdge;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathTerminationReason;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable snapshot of an active drawn route, including ordered transport/teleport steps
 * and pure progress / off-route helpers.
 */
@Getter
public final class ActiveRoute
{
    @Getter
    public static final class RouteStep
    {
        private final int stepPathIndex;
        private final WorldPoint origin;
        private final WorldPoint destination;
        private final String label;
        private final TransportType type;
        private final RouteTeleportSource source;

        public RouteStep(
                int stepPathIndex,
                WorldPoint origin,
                WorldPoint destination,
                String label,
                TransportType type,
                RouteTeleportSource source)
        {
            this.stepPathIndex = stepPathIndex;
            this.origin = origin;
            this.destination = destination;
            this.label = label;
            this.type = type;
            this.source = source;
        }
    }

    private final WorldPoint start;
    private final WorldPoint target;
    private final boolean startOverridden;
    private final List<WorldPoint> path;
    private final List<PathEdge> edges;
    private final List<RouteStep> steps;
    private final Map<WorldPoint, List<RouteStep>> stepsByOrigin;
    private final PathTerminationReason terminationReason;
    private final boolean calculating;
    private final RouteTeleportMode mode;
    private final boolean bankMirrorAvailable;
    private final long calculationMillis;
    private final String destinationLabel;

    public ActiveRoute(
            WorldPoint start,
            WorldPoint target,
            boolean startOverridden,
            List<WorldPoint> path,
            List<PathEdge> edges,
            List<RouteStep> steps,
            PathTerminationReason terminationReason,
            boolean calculating,
            RouteTeleportMode mode,
            boolean bankMirrorAvailable,
            long calculationMillis)
    {
        this(start, target, startOverridden, path, edges, steps, terminationReason,
                calculating, mode, bankMirrorAvailable, calculationMillis, null);
    }

    public ActiveRoute(
            WorldPoint start,
            WorldPoint target,
            boolean startOverridden,
            List<WorldPoint> path,
            List<PathEdge> edges,
            List<RouteStep> steps,
            PathTerminationReason terminationReason,
            boolean calculating,
            RouteTeleportMode mode,
            boolean bankMirrorAvailable,
            long calculationMillis,
            String destinationLabel)
    {
        this.start = start;
        this.target = target;
        this.startOverridden = startOverridden;
        this.path = path == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(path));
        this.edges = edges == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(edges));
        this.steps = steps == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(steps));

        Map<WorldPoint, List<RouteStep>> byOrigin = new HashMap<>();
        for (RouteStep step : this.steps)
        {
            if (step.getOrigin() != null)
            {
                byOrigin.computeIfAbsent(step.getOrigin(), k -> new ArrayList<>()).add(step);
            }
        }
        this.stepsByOrigin = Collections.unmodifiableMap(byOrigin);

        this.terminationReason = terminationReason;
        this.calculating = calculating;
        this.mode = mode;
        this.bankMirrorAvailable = bankMirrorAvailable;
        this.calculationMillis = calculationMillis;
        this.destinationLabel = destinationLabel;
    }

    public static ActiveRoute calculating(
            WorldPoint start,
            WorldPoint target,
            boolean startOverridden,
            RouteTeleportMode mode,
            boolean bankMirrorAvailable)
    {
        return calculating(start, target, startOverridden, mode, bankMirrorAvailable, null);
    }

    public static ActiveRoute calculating(
            WorldPoint start,
            WorldPoint target,
            boolean startOverridden,
            RouteTeleportMode mode,
            boolean bankMirrorAvailable,
            String destinationLabel)
    {
        return new ActiveRoute(
                start,
                target,
                startOverridden,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                null,
                true,
                mode,
                bankMirrorAvailable,
                0L,
                destinationLabel);
    }

    public boolean isPartial()
    {
        return !calculating
                && (terminationReason == PathTerminationReason.CUTOFF_REACHED
                || terminationReason == PathTerminationReason.SEARCH_EXHAUSTED);
    }

    public int remainingTilesFrom(int progressIndex)
    {
        if (path.isEmpty())
        {
            return 0;
        }
        int clamped = Math.max(0, Math.min(progressIndex, path.size() - 1));
        return Math.max(0, path.size() - 1 - clamped);
    }

    public List<RouteStep> upcomingSteps(int progressIndex, int limit)
    {
        if (steps.isEmpty() || limit <= 0)
        {
            return Collections.emptyList();
        }
        List<RouteStep> upcoming = new ArrayList<>(Math.min(limit, steps.size()));
        for (RouteStep step : steps)
        {
            if (step.getStepPathIndex() >= progressIndex)
            {
                upcoming.add(step);
                if (upcoming.size() >= limit)
                {
                    break;
                }
            }
        }
        return upcoming;
    }

    /**
     * Tracks the player's current index along {@code path}, preferring an exact tile match
     * (scanning backward so loops/revisits advance) and otherwise the farthest tile within
     * 2 tiles on the same plane so passed tiles trim smoothly and teleport jumps snap forward.
     */
    public int findProgressIndex(WorldPoint playerLoc, int previousIndex)
    {
        if (playerLoc == null || path.isEmpty())
        {
            return Math.max(0, previousIndex);
        }
        int safePrev = Math.max(0, Math.min(previousIndex, path.size() - 1));
        for (int i = path.size() - 1; i >= safePrev; i--)
        {
            WorldPoint tile = path.get(i);
            if (tile.equals(playerLoc))
            {
                return i;
            }
        }
        for (int i = path.size() - 1; i >= safePrev; i--)
        {
            WorldPoint tile = path.get(i);
            if (tile.getPlane() == playerLoc.getPlane() && tile.distanceTo2D(playerLoc) <= 2)
            {
                return i;
            }
        }
        return safePrev;
    }

    /**
     * Returns {@code true} if {@code playerLoc} is farther than {@code recalculateDistance} from
     * every same-plane tile in the path (or no tile on the player's plane exists in the path).
     */
    public boolean isOffRoute(WorldPoint playerLoc, int recalculateDistance)
    {
        if (playerLoc == null || path.isEmpty() || recalculateDistance <= 0)
        {
            return false;
        }
        for (WorldPoint tile : path)
        {
            if (tile.getPlane() == playerLoc.getPlane() && tile.distanceTo2D(playerLoc) <= recalculateDistance)
            {
                return false;
            }
        }
        return true;
    }

    public static List<RouteStep> extractSteps(
            List<PathEdge> edges,
            Map<Transport, RouteTeleportSource> sources)
    {
        if (edges == null || edges.isEmpty())
        {
            return Collections.emptyList();
        }
        List<RouteStep> steps = new ArrayList<>();
        for (int i = 0; i < edges.size(); i++)
        {
            PathEdge edge = edges.get(i);
            if (edge == null || !edge.isTransport())
            {
                continue;
            }
            Transport t = edge.getTransport();
            RouteTeleportSource src = sources == null
                    ? RouteTeleportSource.NETWORK
                    : sources.getOrDefault(t, RouteTeleportSource.NETWORK);
            String label = formatStepLabel(t);
            steps.add(new RouteStep(i, edge.getFrom(), edge.getTo(), label, t.getType(), src));
        }
        return steps;
    }

    public static String formatStepLabel(Transport transport)
    {
        if (transport == null)
        {
            return "Transport";
        }
        String info = transport.getDisplayInfo() == null ? "" : transport.getDisplayInfo().trim();
        TransportType type = transport.getType();
        if (type == TransportType.FAIRY_RING)
        {
            return info.isEmpty() ? "Fairy ring" : "Fairy ring: " + info;
        }
        if (type == TransportType.SPIRIT_TREE)
        {
            return info.isEmpty() ? "Spirit tree" : "Spirit tree: " + info;
        }
        if (type == TransportType.POH)
        {
            String cleaned = info.replace("NexusTeleport -> ", "Nexus: ");
            return cleaned.isEmpty() ? "POH teleport" : "POH: " + cleaned;
        }
        if (!info.isEmpty())
        {
            return info;
        }
        String action = transport.getAction() == null ? "" : transport.getAction().trim();
        String name = transport.getName() == null ? "" : transport.getName().trim();
        String baseLabel;
        if (!action.isEmpty() && !name.isEmpty())
        {
            baseLabel = action + " " + name;
        }
        else if (!action.isEmpty())
        {
            baseLabel = action;
        }
        else if (!name.isEmpty())
        {
            baseLabel = name;
        }
        else if (type == null)
        {
            baseLabel = "Transport";
        }
        else
        {
            String lower = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            baseLabel = Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
        }

        if (type == TransportType.AGILITY_SHORTCUT || type == TransportType.GRAPPLE_SHORTCUT)
        {
            int[] levels = transport.getSkillLevels();
            int agiIdx = Skill.AGILITY.ordinal();
            if (levels != null && agiIdx < levels.length && levels[agiIdx] > 1)
            {
                return baseLabel + " (" + levels[agiIdx] + " Agi)";
            }
        }
        return baseLabel;
    }
}
