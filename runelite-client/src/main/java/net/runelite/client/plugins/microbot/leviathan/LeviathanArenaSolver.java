package net.runelite.client.plugins.microbot.leviathan;

import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure geometry and safe-tile solver for The Leviathan arena in The Scar (region 8291).
 * All coordinates operate in canonical template WorldPoint space so they stay
 * independent of dynamic instance offsets and are 100% unit-testable.
 */
public final class LeviathanArenaSolver
{
    public static final int LEVIATHAN_REGION_ID = 8291;

    public static final int ZONE_MIN_X = 2060;
    public static final int ZONE_MAX_X = 2094;
    public static final int ZONE_MIN_Y = 6356;
    public static final int ZONE_MAX_Y = 6387;

    public static final WorldPoint QUEST_EXIT_HANDHOLDS = new WorldPoint(2091, 6380, 0);
    public static final int DEFAULT_BOSS_SIZE = 7;

    private LeviathanArenaSolver()
    {
    }

    /**
     * Returns true if the template WorldPoint lies inside The Leviathan island/arena zone.
     */
    public static boolean isInLeviathanZone(WorldPoint templatePoint)
    {
        if (templatePoint == null || templatePoint.getPlane() != 0)
        {
            return false;
        }
        int x = templatePoint.getX();
        int y = templatePoint.getY();
        boolean inBounds = x >= ZONE_MIN_X && x <= ZONE_MAX_X && y >= ZONE_MIN_Y && y <= ZONE_MAX_Y;
        return inBounds || templatePoint.getRegionID() == LEVIATHAN_REGION_ID;
    }

    /**
     * Returns all tiles covered by a size x size footprint anchored at its southwest tile.
     */
    public static Set<WorldPoint> getFootprintTiles(WorldPoint swTile, int size)
    {
        if (swTile == null)
        {
            return Collections.emptySet();
        }
        int effectiveSize = Math.max(1, size);
        Set<WorldPoint> tiles = new LinkedHashSet<>(effectiveSize * effectiveSize);
        for (int dx = 0; dx < effectiveSize; dx++)
        {
            for (int dy = 0; dy < effectiveSize; dy++)
            {
                tiles.add(new WorldPoint(swTile.getX() + dx, swTile.getY() + dy, swTile.getPlane()));
            }
        }
        return tiles;
    }

    /**
     * Returns the exact 1-tile Chebyshev perimeter around Leviathan's pool (including all 4 diagonals),
     * excluding interior pool tiles. Standing here triggers Leviathan's untelegraphed melee bite.
     */
    public static Set<WorldPoint> getMeleeBiteRingTiles(WorldPoint bossSwTemplate, int bossSize)
    {
        if (bossSwTemplate == null)
        {
            return Collections.emptySet();
        }
        int size = Math.max(1, bossSize);
        int minX = bossSwTemplate.getX();
        int minY = bossSwTemplate.getY();
        int maxX = minX + size - 1;
        int maxY = minY + size - 1;
        int plane = bossSwTemplate.getPlane();

        Set<WorldPoint> ring = new LinkedHashSet<>(4 * size + 4);
        for (int x = minX - 1; x <= maxX + 1; x++)
        {
            for (int y = minY - 1; y <= maxY + 1; y++)
            {
                boolean insidePool = x >= minX && x <= maxX && y >= minY && y <= maxY;
                if (!insidePool)
                {
                    ring.add(new WorldPoint(x, y, plane));
                }
            }
        }
        return ring;
    }

    /**
     * Returns true when the player is adjacent (including diagonally) to Leviathan's pool.
     */
    public static boolean isInMeleeBiteRange(WorldPoint playerTemplate, WorldPoint bossSwTemplate, int bossSize)
    {
        if (playerTemplate == null || bossSwTemplate == null)
        {
            return false;
        }
        return distanceToFootprint(playerTemplate, bossSwTemplate, bossSize) == 1;
    }

    /**
     * Computes the Abyssal Pathfinder's buff/protection area tiles (5x5 for Quest/Normal, 7x7 for Awakened),
     * centered accurately regardless of whether NPC 12220 reports size 1 or size 3.
     */
    public static Set<WorldPoint> getPathfinderAoETiles(
            WorldPoint pathfinderSwTemplate,
            int pathfinderNpcSize,
            int aoeSize)
    {
        if (pathfinderSwTemplate == null || aoeSize <= 0)
        {
            return Collections.emptySet();
        }
        int npcSize = Math.max(1, pathfinderNpcSize);
        int pad = Math.max(0, (aoeSize - npcSize) / 2);
        int startX = pathfinderSwTemplate.getX() - pad;
        int startY = pathfinderSwTemplate.getY() - pad;
        int endX = pathfinderSwTemplate.getX() + npcSize - 1 + pad;
        int endY = pathfinderSwTemplate.getY() + npcSize - 1 + pad;
        int plane = pathfinderSwTemplate.getPlane();

        Set<WorldPoint> tiles = new LinkedHashSet<>((endX - startX + 1) * (endY - startY + 1));
        for (int x = startX; x <= endX; x++)
        {
            for (int y = startY; y <= endY; y++)
            {
                tiles.add(new WorldPoint(x, y, plane));
            }
        }
        return tiles;
    }

    /**
     * Returns true when the player is standing inside the Abyssal Pathfinder's protective buff area.
     */
    public static boolean isInsidePathfinderAoE(
            WorldPoint playerTemplate,
            WorldPoint pathfinderSwTemplate,
            int pathfinderNpcSize,
            int aoeSize)
    {
        if (playerTemplate == null || pathfinderSwTemplate == null)
        {
            return false;
        }
        return getPathfinderAoETiles(pathfinderSwTemplate, pathfinderNpcSize, aoeSize).contains(playerTemplate);
    }

    /**
     * Returns all tiles within Chebyshev distance {@code radius} of the Awakened Tornado.
     */
    public static Set<WorldPoint> getTornadoDangerTiles(WorldPoint tornadoTemplate, int radius)
    {
        if (tornadoTemplate == null || radius < 0)
        {
            return Collections.emptySet();
        }
        int side = 2 * radius + 1;
        Set<WorldPoint> tiles = new LinkedHashSet<>(side * side);
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                tiles.add(new WorldPoint(
                        tornadoTemplate.getX() + dx,
                        tornadoTemplate.getY() + dy,
                        tornadoTemplate.getPlane()
                ));
            }
        }
        return tiles;
    }

    /**
     * Computes ideal backside attack tiles behind The Leviathan while stunned.
     * In RuneLite JAU, orientation 0 = South, 512 = West, 1024 = North, 1536 = East.
     * Facing vector is (-sin(rad), -cos(rad)), so the backside vector is (sin(rad), cos(rad)).
     */
    public static Set<WorldPoint> computeBacksideAttackTiles(
            WorldPoint bossSwTemplate,
            int bossSize,
            int orientationJau,
            Set<WorldPoint> walkableTiles,
            Set<WorldPoint> boulderTiles)
    {
        if (bossSwTemplate == null || walkableTiles == null || walkableTiles.isEmpty())
        {
            return Collections.emptySet();
        }
        int size = Math.max(1, bossSize);
        double centerX = bossSwTemplate.getX() + (size - 1) / 2.0;
        double centerY = bossSwTemplate.getY() + (size - 1) / 2.0;
        double rad = (orientationJau & 2047) * (2.0 * Math.PI / 2048.0);
        double backX = Math.sin(rad);
        double backY = Math.cos(rad);

        Set<WorldPoint> boulders = boulderTiles != null ? boulderTiles : Collections.emptySet();
        Set<WorldPoint> result = new LinkedHashSet<>();

        for (WorldPoint candidate : walkableTiles)
        {
            if (candidate == null || candidate.getPlane() != bossSwTemplate.getPlane())
            {
                continue;
            }
            if (boulders.contains(candidate))
            {
                continue;
            }
            int dist = distanceToFootprint(candidate, bossSwTemplate, size);
            if (dist < 2 || dist > 5)
            {
                continue;
            }
            double vx = candidate.getX() - centerX;
            double vy = candidate.getY() - centerY;
            double len = Math.hypot(vx, vy);
            if (len < 1e-6)
            {
                continue;
            }
            double dot = (vx / len) * backX + (vy / len) * backY;
            if (dot >= 0.70)
            {
                result.add(candidate);
            }
        }
        return result;
    }

    /**
     * Returns true if {@code candidate} is shielded from Smoke Blast by a boulder on the Bresenham
     * line from Leviathan's center to {@code candidate}, and within 1..4 tiles behind that boulder.
     */
    public static boolean isShieldedFromSmokeBlast(
            WorldPoint candidate,
            WorldPoint bossSwTemplate,
            int bossSize,
            Set<WorldPoint> boulderTiles)
    {
        if (candidate == null || bossSwTemplate == null || boulderTiles == null || boulderTiles.isEmpty())
        {
            return false;
        }
        if (candidate.getPlane() != bossSwTemplate.getPlane() || boulderTiles.contains(candidate))
        {
            return false;
        }
        int size = Math.max(1, bossSize);
        if (distanceToFootprint(candidate, bossSwTemplate, size) == 0)
        {
            return false;
        }

        int cx = bossSwTemplate.getX() + size / 2;
        int cy = bossSwTemplate.getY() + size / 2;
        List<WorldPoint> ray = traceBresenhamLine(cx, cy, candidate.getX(), candidate.getY(), candidate.getPlane());

        // Strictly intermediate tiles exclude start (boss center) and end (candidate)
        for (int i = 1; i < ray.size() - 1; i++)
        {
            WorldPoint step = ray.get(i);
            if (boulderTiles.contains(step))
            {
                int behindDist = chebyshevDistance(step, candidate);
                if (behindDist >= 1 && behindDist <= 4)
                {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Finds safe hiding tiles behind boulders during Smoke Blast.
     */
    public static List<WorldPoint> findSmokeBlastSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            Set<WorldPoint> boulderTiles,
            Set<WorldPoint> hazardTiles,
            Set<WorldPoint> walkableTiles,
            int maxResults)
    {
        if (playerTemplate == null || bossSwTemplate == null || maxResults <= 0
                || boulderTiles == null || boulderTiles.isEmpty()
                || walkableTiles == null || walkableTiles.isEmpty())
        {
            return Collections.emptyList();
        }

        int size = Math.max(1, bossSize);
        Set<WorldPoint> hazards = hazardTiles != null ? hazardTiles : Collections.emptySet();
        List<WorldPoint> candidates = new ArrayList<>();

        for (WorldPoint tile : walkableTiles)
        {
            if (tile == null || boulderTiles.contains(tile) || hazards.contains(tile))
            {
                continue;
            }
            if (distanceToFootprint(tile, bossSwTemplate, size) == 0)
            {
                continue;
            }
            if (isShieldedFromSmokeBlast(tile, bossSwTemplate, size, boulderTiles))
            {
                candidates.add(tile);
            }
        }

        if (candidates.isEmpty())
        {
            return Collections.emptyList();
        }

        candidates.sort(Comparator
                .comparingInt((WorldPoint t) -> distanceToFootprint(t, bossSwTemplate, size) == 1 ? 1 : 0)
                .thenComparingInt(t -> chebyshevDistance(playerTemplate, t)));

        return candidates.size() > maxResults ? new ArrayList<>(candidates.subList(0, maxResults)) : candidates;
    }

    /**
     * Selects the best safe dodge tile(s) avoiding falling rocks, lightning, boulders, tornado danger,
     * and prioritizing the Abyssal Pathfinder AoE during Enrage and staying outside the melee bite ring.
     */
    public static List<WorldPoint> findDynamicSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            Set<WorldPoint> fallingRockTiles,
            Set<WorldPoint> lightningTiles,
            Set<WorldPoint> boulderTiles,
            Set<WorldPoint> tornadoDangerTiles,
            Set<WorldPoint> pathfinderAoETiles,
            boolean enraged,
            Set<WorldPoint> walkableTiles,
            int maxResults)
    {
        if (playerTemplate == null || maxResults <= 0 || walkableTiles == null || walkableTiles.isEmpty())
        {
            return Collections.emptyList();
        }

        int size = Math.max(1, bossSize);
        Set<WorldPoint> rocks = fallingRockTiles != null ? fallingRockTiles : Collections.emptySet();
        Set<WorldPoint> lightning = lightningTiles != null ? lightningTiles : Collections.emptySet();
        Set<WorldPoint> boulders = boulderTiles != null ? boulderTiles : Collections.emptySet();
        Set<WorldPoint> tornado = tornadoDangerTiles != null ? tornadoDangerTiles : Collections.emptySet();
        Set<WorldPoint> pathfinder = pathfinderAoETiles != null ? pathfinderAoETiles : Collections.emptySet();
        boolean enforcePathfinder = enraged && !pathfinder.isEmpty();

        List<WorldPoint> tier1 = new ArrayList<>();
        List<WorldPoint> tier2 = new ArrayList<>();
        List<WorldPoint> tier3 = new ArrayList<>();

        for (WorldPoint candidate : walkableTiles)
        {
            if (candidate == null || !isInLeviathanZone(candidate))
            {
                continue;
            }
            if (bossSwTemplate != null && distanceToFootprint(candidate, bossSwTemplate, size) == 0)
            {
                continue;
            }
            if (boulders.contains(candidate) || rocks.contains(candidate)
                    || lightning.contains(candidate) || tornado.contains(candidate))
            {
                continue;
            }

            boolean inMeleeBite = bossSwTemplate != null && distanceToFootprint(candidate, bossSwTemplate, size) == 1;
            if (enforcePathfinder)
            {
                boolean inAoe = pathfinder.contains(candidate);
                if (inAoe && !inMeleeBite)
                {
                    tier1.add(candidate);
                }
                else if (inAoe)
                {
                    tier2.add(candidate);
                }
                else if (!inMeleeBite)
                {
                    tier3.add(candidate);
                }
            }
            else
            {
                if (!inMeleeBite)
                {
                    tier1.add(candidate);
                }
                else
                {
                    tier2.add(candidate);
                }
            }
        }

        List<WorldPoint> pool = !tier1.isEmpty() ? tier1 : (!tier2.isEmpty() ? tier2 : tier3);
        if (pool.isEmpty())
        {
            return Collections.emptyList();
        }

        pool.sort(Comparator
                .comparingInt((WorldPoint t) -> chebyshevDistance(playerTemplate, t))
                .thenComparingInt(t -> bossSwTemplate != null ? distanceToFootprint(t, bossSwTemplate, size) : 0));

        return pool.size() > maxResults ? new ArrayList<>(pool.subList(0, maxResults)) : pool;
    }

    /**
     * Predicts the first special attack from the first roar debris pattern:
     * debris aligned East/West of the boss -> Lightning Barrage; North/South -> Smoke Blast.
     */
    public static LeviathanPhase.PredictedSpecial predictFirstSpecialFromDebris(
            WorldPoint bossSwTemplate,
            int bossSize,
            Collection<WorldPoint> debrisTiles)
    {
        if (bossSwTemplate == null || debrisTiles == null || debrisTiles.isEmpty())
        {
            return LeviathanPhase.PredictedSpecial.UNKNOWN;
        }
        int size = Math.max(1, bossSize);
        double centerX = bossSwTemplate.getX() + (size - 1) / 2.0;
        double centerY = bossSwTemplate.getY() + (size - 1) / 2.0;

        double sumDx = 0.0;
        double sumDy = 0.0;
        for (WorldPoint tile : debrisTiles)
        {
            if (tile == null)
            {
                continue;
            }
            sumDx += Math.abs(tile.getX() - centerX);
            sumDy += Math.abs(tile.getY() - centerY);
        }

        if (sumDx > sumDy)
        {
            return LeviathanPhase.PredictedSpecial.LIGHTNING_BARRAGE;
        }
        if (sumDy > sumDx)
        {
            return LeviathanPhase.PredictedSpecial.SMOKE_BLAST;
        }
        return LeviathanPhase.PredictedSpecial.UNKNOWN;
    }

    public static int chebyshevDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /**
     * Returns the Chebyshev distance from {@code tile} to the nearest tile inside a size x size footprint
     * anchored at {@code swTile} (0 if inside footprint, 1 if adjacent including diagonals).
     */
    public static int distanceToFootprint(WorldPoint tile, WorldPoint swTile, int size)
    {
        if (tile == null || swTile == null)
        {
            return Integer.MAX_VALUE;
        }
        int effectiveSize = Math.max(1, size);
        int minX = swTile.getX();
        int minY = swTile.getY();
        int maxX = minX + effectiveSize - 1;
        int maxY = minY + effectiveSize - 1;

        int dx = 0;
        if (tile.getX() < minX)
        {
            dx = minX - tile.getX();
        }
        else if (tile.getX() > maxX)
        {
            dx = tile.getX() - maxX;
        }

        int dy = 0;
        if (tile.getY() < minY)
        {
            dy = minY - tile.getY();
        }
        else if (tile.getY() > maxY)
        {
            dy = tile.getY() - maxY;
        }
        return Math.max(dx, dy);
    }

    private static List<WorldPoint> traceBresenhamLine(int x0, int y0, int x1, int y1, int plane)
    {
        List<WorldPoint> points = new ArrayList<>();
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;

        int x = x0;
        int y = y0;
        while (true)
        {
            points.add(new WorldPoint(x, y, plane));
            if (x == x1 && y == y1)
            {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dy)
            {
                err -= dy;
                x += sx;
            }
            if (e2 < dx)
            {
                err += dx;
                y += sy;
            }
        }
        return points;
    }
}
