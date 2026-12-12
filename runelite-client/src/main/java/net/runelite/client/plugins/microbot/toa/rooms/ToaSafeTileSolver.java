package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Pure stateless geometry and safe-tile helpers for ToA boss arenas.
 * Separated from RuneLite {@code Client} so all safe-tile and cover calculations
 * can be exhaustively verified in headless unit tests.
 */
public final class ToaSafeTileSolver
{
    private ToaSafeTileSolver()
    {
    }

    /**
     * Finds the nearest walkable candidate tile within {@code searchRadius} of {@code playerTile}
     * that is not present in {@code dangerTiles}.
     */
    public static WorldPoint findNearestSafeTile(
            WorldPoint playerTile,
            Set<WorldPoint> dangerTiles,
            Set<WorldPoint> blockedTiles,
            int searchRadius)
    {
        if (playerTile == null)
        {
            return null;
        }
        Set<WorldPoint> danger = dangerTiles != null ? dangerTiles : Collections.emptySet();
        Set<WorldPoint> blocked = blockedTiles != null ? blockedTiles : Collections.emptySet();

        if (!danger.contains(playerTile) && !blocked.contains(playerTile))
        {
            return playerTile;
        }

        WorldPoint best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -searchRadius; dx <= searchRadius; dx++)
        {
            for (int dy = -searchRadius; dy <= searchRadius; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint candidate = new WorldPoint(playerTile.getX() + dx, playerTile.getY() + dy, playerTile.getPlane());
                if (danger.contains(candidate) || blocked.contains(candidate))
                {
                    continue;
                }
                int chebyshev = Math.max(Math.abs(dx), Math.abs(dy));
                int manhattan = Math.abs(dx) + Math.abs(dy);
                int score = chebyshev * 100 + manhattan;
                if (score < bestDist)
                {
                    bestDist = score;
                    best = candidate;
                }
            }
        }
        return best;
    }

    /**
     * Computes safe cover tiles behind Zebak boulders during Great Roar.
     * Zebak sits on the west side of the arena and roars eastward, so the 3 tiles directly
     * east of a boulder (away from Zebak) are safe unless covered in acid.
     * Falls back to projecting away from {@code zebakCenter} if Zebak is oriented differently.
     */
    public static List<WorldPoint> computeZebakRoarSafeTiles(
            Collection<WorldPoint> boulderSwTiles,
            int boulderSize,
            WorldPoint zebakCenter,
            Set<WorldPoint> acidTiles)
    {
        if (boulderSwTiles == null || boulderSwTiles.isEmpty())
        {
            return Collections.emptyList();
        }
        Set<WorldPoint> acid = acidTiles != null ? acidTiles : Collections.emptySet();
        List<WorldPoint> safeTiles = new ArrayList<>();
        int size = Math.max(1, boulderSize);

        for (WorldPoint boulderSw : boulderSwTiles)
        {
            if (boulderSw == null)
            {
                continue;
            }
            int dirX = 1;
            int dirY = 0;
            if (zebakCenter != null)
            {
                int dx = boulderSw.getX() - zebakCenter.getX();
                int dy = boulderSw.getY() - zebakCenter.getY();
                if (Math.abs(dx) >= Math.abs(dy))
                {
                    dirX = dx >= 0 ? 1 : -1;
                    dirY = 0;
                }
                else
                {
                    dirX = 0;
                    dirY = dy >= 0 ? 1 : -1;
                }
            }

            for (int bx = 0; bx < size; bx++)
            {
                for (int by = 0; by < size; by++)
                {
                    if (dirX != 0)
                    {
                        int edgeX = dirX > 0 ? boulderSw.getX() + size - 1 : boulderSw.getX();
                        if (boulderSw.getX() + bx != edgeX)
                        {
                            continue;
                        }
                        for (int step = 1; step <= 3; step++)
                        {
                            WorldPoint tile = new WorldPoint(
                                    edgeX + dirX * step,
                                    boulderSw.getY() + by,
                                    boulderSw.getPlane()
                            );
                            if (!acid.contains(tile))
                            {
                                safeTiles.add(tile);
                            }
                        }
                    }
                    else
                    {
                        int edgeY = dirY > 0 ? boulderSw.getY() + size - 1 : boulderSw.getY();
                        if (boulderSw.getY() + by != edgeY)
                        {
                            continue;
                        }
                        for (int step = 1; step <= 3; step++)
                        {
                            WorldPoint tile = new WorldPoint(
                                    boulderSw.getX() + bx,
                                    edgeY + dirY * step,
                                    boulderSw.getPlane()
                            );
                            if (!acid.contains(tile))
                            {
                                safeTiles.add(tile);
                            }
                        }
                    }
                }
            }
        }
        return safeTiles;
    }

    /**
     * Returns the 8 cardinal safe tiles (1-2 tiles N/S/E/W) around a Wardens Phase 2 Lightning Skull
     * impact tile, excluding any tiles inside {@code dangerTiles}.
     */
    public static List<WorldPoint> computeWardenSkullSafeTiles(
            WorldPoint skullImpactTile,
            Set<WorldPoint> dangerTiles)
    {
        if (skullImpactTile == null)
        {
            return Collections.emptyList();
        }
        Set<WorldPoint> danger = dangerTiles != null ? dangerTiles : Collections.emptySet();
        List<WorldPoint> result = new ArrayList<>(8);
        int[][] dirs = {{0, 1}, {0, 2}, {0, -1}, {0, -2}, {1, 0}, {2, 0}, {-1, 0}, {-2, 0}};
        for (int[] d : dirs)
        {
            WorldPoint candidate = new WorldPoint(
                    skullImpactTile.getX() + d[0],
                    skullImpactTile.getY() + d[1],
                    skullImpactTile.getPlane()
            );
            if (!danger.contains(candidate))
            {
                result.add(candidate);
            }
        }
        return result;
    }

    /**
     * Expands a center tile into a square AoE (e.g. {@code radius = 1} -> 3x3, {@code radius = 2} -> 5x5).
     */
    public static void addSquareArea(Set<WorldPoint> target, WorldPoint center, int radius)
    {
        if (target == null || center == null)
        {
            return;
        }
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                target.add(new WorldPoint(center.getX() + dx, center.getY() + dy, center.getPlane()));
            }
        }
    }
}
