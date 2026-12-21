package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;

/**
 * Pure helper to snap a clicked map or scene tile onto the nearest walkable tile.
 */
public final class RouteTileSnapper
{
    public static final int DEFAULT_MAX_RADIUS = 16;

    private RouteTileSnapper()
    {
    }

    /**
     * Returns {@code clicked} unchanged if walkable or unmapped, otherwise searches outward rings up to
     * {@code maxRadius} for the closest non-blocked tile with at least one open cardinal edge.
     */
    public static WorldPoint snapToWalkable(CollisionMap map, WorldPoint clicked, int maxRadius)
    {
        if (clicked == null)
        {
            return null;
        }
        if (map == null || !map.hasRegion(clicked.getX(), clicked.getY()))
        {
            return clicked;
        }
        int cx = clicked.getX();
        int cy = clicked.getY();
        int z = clicked.getPlane();
        if (!map.isBlocked(cx, cy, z) && hasOpenCardinalStep(map, cx, cy, z))
        {
            return clicked;
        }

        WorldPoint best = null;
        int bestDistSq = Integer.MAX_VALUE;
        for (int r = 1; r <= maxRadius; r++)
        {
            for (int dx = -r; dx <= r; dx++)
            {
                for (int dy = -r; dy <= r; dy++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != r)
                    {
                        continue;
                    }
                    int nx = cx + dx;
                    int ny = cy + dy;
                    if (map.isBlocked(nx, ny, z) || !hasOpenCardinalStep(map, nx, ny, z))
                    {
                        continue;
                    }
                    int distSq = dx * dx + dy * dy;
                    if (distSq < bestDistSq || (distSq == bestDistSq && compareCoords(nx, ny, best) < 0))
                    {
                        bestDistSq = distSq;
                        best = new WorldPoint(nx, ny, z);
                    }
                }
            }
            if (best != null && bestDistSq <= r * r)
            {
                return best;
            }
        }
        return best;
    }

    private static boolean hasOpenCardinalStep(CollisionMap map, int x, int y, int z)
    {
        return map.n(x, y, z) || map.s(x, y, z) || map.e(x, y, z) || map.w(x, y, z);
    }

    private static int compareCoords(int x, int y, WorldPoint other)
    {
        if (other == null)
        {
            return -1;
        }
        int cmpX = Integer.compare(x, other.getX());
        return cmpX != 0 ? cmpX : Integer.compare(y, other.getY());
    }
}
