package net.runelite.client.plugins.microbot.whisperer;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, stateless template-coordinate geometry and puzzle solver for The Whisperer's
 * Sunken Cathedral arena (region 10595).
 */
public final class WhispererArenaSolver
{
    public static final int WHISPERER_REGION_ID = 10595;
    public static final WorldPoint ARENA_CENTER = new WorldPoint(2656, 6369, 0);
    public static final int CATHEDRAL_MIN_X = 2638;
    public static final int CATHEDRAL_MAX_X = 2674;
    public static final int CATHEDRAL_MIN_Y = 6350;
    public static final int CATHEDRAL_MAX_Y = 6395;
    public static final int DEFAULT_BOSS_SIZE = 3;
    public static final int PILLAR_SIZE = 2;
    public static final int TENTACLE_SIZE = 3;
    public static final int BIND_SKIP_MIN_DISTANCE = 10;
    public static final int SAFE_RANGED_SPACING = 5;

    private static final int[][] L_MOVE_OFFSETS = new int[][]{
            {2, 1}, {2, -1}, {-2, 1}, {-2, -1},
            {1, 2}, {1, -2}, {-1, 2}, {-1, -2}
    };

    private WhispererArenaSolver()
    {
    }

    /**
     * Immutable snapshot of a Screech Floating Column in template coordinates.
     */
    @Value
    public static class PillarState
    {
        WorldPoint swTile;
        int estimatedHp;
        boolean knownHp;
    }

    /**
     * Returns true if the template WorldPoint lies inside the Sunken Cathedral arena bounds.
     */
    public static boolean isInCathedralZone(WorldPoint templatePoint)
    {
        if (templatePoint == null || templatePoint.getPlane() != 0)
        {
            return false;
        }
        int x = templatePoint.getX();
        int y = templatePoint.getY();
        return x >= CATHEDRAL_MIN_X && x <= CATHEDRAL_MAX_X
                && y >= CATHEDRAL_MIN_Y && y <= CATHEDRAL_MAX_Y;
    }

    /**
     * Returns all tiles occupied by The Whisperer's body from her southwest corner.
     */
    public static Set<WorldPoint> getBossOccupiedTiles(WorldPoint bossSw, int bossSize)
    {
        if (bossSw == null || bossSize <= 0)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> tiles = new LinkedHashSet<>(bossSize * bossSize);
        for (int dx = 0; dx < bossSize; dx++)
        {
            for (int dy = 0; dy < bossSize; dy++)
            {
                tiles.add(new WorldPoint(bossSw.getX() + dx, bossSw.getY() + dy, bossSw.getPlane()));
            }
        }
        return tiles;
    }

    /**
     * Returns the 1-tile Chebyshev perimeter around The Whisperer's body where she cancels
     * volleys for a heavy double melee attack.
     */
    public static Set<WorldPoint> getMeleeDangerRing(WorldPoint bossSw, int bossSize)
    {
        if (bossSw == null || bossSize <= 0)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> ring = new LinkedHashSet<>();
        int minX = bossSw.getX() - 1;
        int maxX = bossSw.getX() + bossSize;
        int minY = bossSw.getY() - 1;
        int maxY = bossSw.getY() + bossSize;
        int plane = bossSw.getPlane();

        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
            {
                boolean insideBody = x >= bossSw.getX() && x < bossSw.getX() + bossSize
                        && y >= bossSw.getY() && y < bossSw.getY() + bossSize;
                if (!insideBody)
                {
                    ring.add(new WorldPoint(x, y, plane));
                }
            }
        }
        return ring;
    }

    /**
     * Returns Chebyshev distance from a player tile to the nearest tile of The Whisperer's body.
     */
    public static int chebyshevDistanceToBoss(WorldPoint player, WorldPoint bossSw, int bossSize)
    {
        if (player == null || bossSw == null || bossSize <= 0)
        {
            return Integer.MAX_VALUE;
        }
        int clampedX = Math.max(bossSw.getX(), Math.min(player.getX(), bossSw.getX() + bossSize - 1));
        int clampedY = Math.max(bossSw.getY(), Math.min(player.getY(), bossSw.getY() + bossSize - 1));
        return Math.max(Math.abs(player.getX() - clampedX), Math.abs(player.getY() - clampedY));
    }

    /**
     * Returns true when the player is inside or directly adjacent (<= 1 tile) to The Whisperer.
     */
    public static boolean isInMeleeRange(WorldPoint player, WorldPoint bossSw, int bossSize)
    {
        return chebyshevDistanceToBoss(player, bossSw, bossSize) <= 1;
    }

    /**
     * Projects each tentacle's convergence ray from its center toward the player's anchor tile,
     * including the anchor tile itself.
     */
    public static Set<WorldPoint> computeTentacleDangerTiles(
            WorldPoint anchorTile,
            Collection<WorldPoint> tentacleCenters)
    {
        if (tentacleCenters == null || tentacleCenters.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> danger = new LinkedHashSet<>();
        if (anchorTile != null)
        {
            danger.add(anchorTile);
        }

        for (WorldPoint center : tentacleCenters)
        {
            if (center == null)
            {
                continue;
            }
            danger.add(center);
            if (anchorTile == null)
            {
                continue;
            }
            int dx = anchorTile.getX() - center.getX();
            int dy = anchorTile.getY() - center.getY();
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            if (steps <= 0 || steps > 10)
            {
                continue;
            }
            int stepX = Integer.compare(dx, 0);
            int stepY = Integer.compare(dy, 0);
            int cx = center.getX();
            int cy = center.getY();
            for (int i = 0; i < steps; i++)
            {
                cx += stepX;
                cy += stepY;
                danger.add(new WorldPoint(cx, cy, center.getPlane()));
                if (cx == anchorTile.getX() && cy == anchorTile.getY())
                {
                    break;
                }
            }
        }
        return danger;
    }

    /**
     * Finds safe L-movement (knight-move) dodge tiles avoiding tentacle rays, The Whisperer's body,
     * and her melee danger ring, preferring >= 5 tile spacing and central positioning.
     */
    public static List<WorldPoint> findTentacleDodgeTiles(
            WorldPoint player,
            WorldPoint bossSw,
            int bossSize,
            Set<WorldPoint> dangerTiles,
            Set<WorldPoint> walkable,
            int maxResults)
    {
        if (player == null || walkable == null || walkable.isEmpty() || maxResults <= 0)
        {
            return Collections.emptyList();
        }

        Set<WorldPoint> blocked = new LinkedHashSet<>();
        if (dangerTiles != null)
        {
            blocked.addAll(dangerTiles);
        }
        if (bossSw != null)
        {
            blocked.addAll(getBossOccupiedTiles(bossSw, bossSize));
            blocked.addAll(getMeleeDangerRing(bossSw, bossSize));
        }

        List<WorldPoint> knightCandidates = new ArrayList<>();
        for (int[] offset : L_MOVE_OFFSETS)
        {
            WorldPoint candidate = new WorldPoint(
                    player.getX() + offset[0],
                    player.getY() + offset[1],
                    player.getPlane()
            );
            if (walkable.contains(candidate) && !blocked.contains(candidate))
            {
                knightCandidates.add(candidate);
            }
        }

        Comparator<WorldPoint> scorer = (a, b) -> scoreSafeTile(a, player, bossSw, bossSize, true)
                - scoreSafeTile(b, player, bossSw, bossSize, true);

        if (!knightCandidates.isEmpty())
        {
            knightCandidates.sort(scorer);
            return knightCandidates.subList(0, Math.min(maxResults, knightCandidates.size()));
        }

        List<WorldPoint> fallback = new ArrayList<>();
        for (WorldPoint tile : walkable)
        {
            if (tile.equals(player) || blocked.contains(tile))
            {
                continue;
            }
            int dist = Math.max(Math.abs(tile.getX() - player.getX()), Math.abs(tile.getY() - player.getY()));
            if (dist >= 1 && dist <= 4)
            {
                fallback.add(tile);
            }
        }
        fallback.sort((a, b) -> scoreSafeTile(a, player, bossSw, bossSize, false)
                - scoreSafeTile(b, player, bossSw, bossSize, false));
        return fallback.subList(0, Math.min(maxResults, fallback.size()));
    }

    private static int scoreSafeTile(
            WorldPoint tile,
            WorldPoint player,
            WorldPoint bossSw,
            int bossSize,
            boolean knightMove)
    {
        int score = 0;
        if (bossSw != null)
        {
            int bossDist = chebyshevDistanceToBoss(tile, bossSw, bossSize);
            if (bossDist < SAFE_RANGED_SPACING)
            {
                score += (SAFE_RANGED_SPACING - bossDist) * 120;
            }
            else if (bossDist > 9)
            {
                score += (bossDist - 9) * 35;
            }
        }
        int centerDist = Math.abs(tile.getX() - ARENA_CENTER.getX())
                + Math.abs(tile.getY() - ARENA_CENTER.getY());
        score += centerDist * 4;
        if (!knightMove)
        {
            int playerDist = Math.max(Math.abs(tile.getX() - player.getX()), Math.abs(tile.getY() - player.getY()));
            score += playerDist * 15;
        }
        return score;
    }

    /**
     * Quantizes a Floating Column's health bar ratio to the nearest multiple of 20
     * clamped to [20, maxPillarHp]. Returns -1 if the health bar is not visible.
     */
    public static int quantizePillarHp(int healthRatio, int healthScale, int maxPillarHp)
    {
        if (healthRatio < 0 || healthScale <= 0 || maxPillarHp <= 0)
        {
            return -1;
        }
        if (healthRatio == 0)
        {
            return 0;
        }
        double rawHp = ((double) healthRatio / healthScale) * maxPillarHp;
        int quantized = (int) (Math.round(rawHp / 20.0) * 20);
        return Math.max(20, Math.min(maxPillarHp, quantized));
    }

    /**
     * Returns the 2x2 safe square directly north of a 2x2 Floating Column.
     */
    public static Set<WorldPoint> getPillarSafeTiles(WorldPoint pillarSw)
    {
        if (pillarSw == null)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> safe = new LinkedHashSet<>(4);
        int px = pillarSw.getX();
        int py = pillarSw.getY();
        int plane = pillarSw.getPlane();
        safe.add(new WorldPoint(px, py + PILLAR_SIZE, plane));
        safe.add(new WorldPoint(px + 1, py + PILLAR_SIZE, plane));
        safe.add(new WorldPoint(px, py + PILLAR_SIZE + 1, plane));
        safe.add(new WorldPoint(px + 1, py + PILLAR_SIZE + 1, plane));
        return safe;
    }

    /**
     * Returns true if the player stands in the 2x2 safe zone directly north of the given pillar.
     */
    public static boolean isBehindPillar(WorldPoint player, WorldPoint pillarSw)
    {
        if (player == null || pillarSw == null || player.getPlane() != pillarSw.getPlane())
        {
            return false;
        }
        int dx = player.getX() - pillarSw.getX();
        int dy = player.getY() - pillarSw.getY();
        return dx >= 0 && dx < PILLAR_SIZE && dy >= PILLAR_SIZE && dy < PILLAR_SIZE + 2;
    }

    /**
     * Returns true if the player is safely shielded behind any surviving Floating Column.
     */
    public static boolean isBehindAnyPillar(WorldPoint player, Collection<PillarState> pillars)
    {
        if (player == null || pillars == null || pillars.isEmpty())
        {
            return false;
        }
        for (PillarState pillar : pillars)
        {
            if (pillar != null && pillar.getEstimatedHp() >= 20 && isBehindPillar(player, pillar.getSwTile()))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Orders surviving Screech Floating Columns from lowest HP to highest HP so the highest-HP
     * pillar is always saved for the final screech. When multiple pillars share a tier, selects
     * the one closest to the next higher-HP pillar (or closest to the player if no higher tier exists).
     */
    public static List<PillarState> orderPillarsForScreech(
            Collection<PillarState> pillars,
            int remainingWaves,
            WorldPoint player)
    {
        if (pillars == null || pillars.isEmpty() || remainingWaves <= 0)
        {
            return Collections.emptyList();
        }

        List<PillarState> alive = new ArrayList<>();
        for (PillarState p : pillars)
        {
            if (p != null && p.getSwTile() != null && p.getEstimatedHp() >= 20)
            {
                alive.add(p);
            }
        }
        if (alive.isEmpty())
        {
            return Collections.emptyList();
        }

        Map<Integer, List<PillarState>> byHp = new LinkedHashMap<>();
        List<Integer> distinctHps = new ArrayList<>();
        alive.sort(Comparator.comparingInt(PillarState::getEstimatedHp)
                .thenComparingInt(p -> p.getSwTile().getX())
                .thenComparingInt(p -> p.getSwTile().getY()));
        for (PillarState p : alive)
        {
            if (!byHp.containsKey(p.getEstimatedHp()))
            {
                byHp.put(p.getEstimatedHp(), new ArrayList<>());
                distinctHps.add(p.getEstimatedHp());
            }
            byHp.get(p.getEstimatedHp()).add(p);
        }

        List<PillarState> ordered = new ArrayList<>();
        WorldPoint anchor = player != null ? player : ARENA_CENTER;

        int maxTierIdx = distinctHps.size() - 1;
        for (int i = 0; i <= maxTierIdx && ordered.size() < remainingWaves; i++)
        {
            int hp = distinctHps.get(i);
            List<PillarState> tier = byHp.get(hp);
            PillarState nextAnchorPillar = null;
            if (i + 1 <= maxTierIdx)
            {
                List<PillarState> nextTier = byHp.get(distinctHps.get(i + 1));
                if (nextTier != null && !nextTier.isEmpty())
                {
                    nextAnchorPillar = nextTier.get(0);
                }
            }
            final WorldPoint prevAnchor = anchor;
            final WorldPoint targetRef = nextAnchorPillar != null ? nextAnchorPillar.getSwTile() : prevAnchor;
            PillarState chosen = Collections.min(
                    tier,
                    Comparator.comparingInt((PillarState p) -> chebyshevDist(p.getSwTile(), targetRef))
                            .thenComparingInt(p -> chebyshevDist(p.getSwTile(), prevAnchor))
            );
            ordered.add(chosen);
            anchor = chosen.getSwTile();
        }

        if (ordered.size() < remainingWaves)
        {
            for (PillarState p : alive)
            {
                if (!ordered.contains(p))
                {
                    ordered.add(p);
                    if (ordered.size() >= remainingWaves)
                    {
                        break;
                    }
                }
            }
        }
        return ordered;
    }

    /**
     * Computes a greedy nearest-neighbor traversal order over remaining Light Green Corrupted Seeds.
     */
    public static List<WorldPoint> orderSeedsByNearest(
            WorldPoint start,
            Collection<WorldPoint> remainingLightSeeds)
    {
        if (remainingLightSeeds == null || remainingLightSeeds.isEmpty())
        {
            return Collections.emptyList();
        }
        List<WorldPoint> pool = new ArrayList<>(new LinkedHashSet<>(remainingLightSeeds));
        List<WorldPoint> route = new ArrayList<>(pool.size());
        WorldPoint current = start != null ? start : ARENA_CENTER;

        while (!pool.isEmpty())
        {
            final WorldPoint ref = current;
            WorldPoint nearest = Collections.min(
                    pool,
                    Comparator.comparingInt((WorldPoint wp) -> chebyshevDist(ref, wp))
                            .thenComparingInt(wp -> Math.abs(wp.getX() - ref.getX()) + Math.abs(wp.getY() - ref.getY()))
                            .thenComparingInt(WorldPoint::getX)
                            .thenComparingInt(WorldPoint::getY)
            );
            route.add(nearest);
            pool.remove(nearest);
            current = nearest;
        }
        return route;
    }

    /**
     * Detects collinear runs of 3+ Lost Souls (horizontal, vertical, or diagonal with step spacing <= 2)
     * and returns their endpoint tiles, which are optimal Venator bow targets to clear all 3 with one shot.
     */
    public static Set<WorldPoint> findVenatorRicochetEndpoints(Collection<WorldPoint> soulTiles)
    {
        if (soulTiles == null || soulTiles.size() < 3)
        {
            return Collections.emptySet();
        }
        List<WorldPoint> points = new ArrayList<>(new LinkedHashSet<>(soulTiles));
        Set<WorldPoint> endpoints = new LinkedHashSet<>();
        int[][] dirs = new int[][]{{1, 0}, {0, 1}, {1, 1}, {1, -1}};

        for (int[] dir : dirs)
        {
            int dx = dir[0];
            int dy = dir[1];
            for (WorldPoint start : points)
            {
                WorldPoint prev1 = new WorldPoint(start.getX() - dx, start.getY() - dy, start.getPlane());
                WorldPoint prev2 = new WorldPoint(start.getX() - 2 * dx, start.getY() - 2 * dy, start.getPlane());
                if (points.contains(prev1) || points.contains(prev2))
                {
                    continue;
                }

                List<WorldPoint> run = new ArrayList<>();
                run.add(start);
                WorldPoint cursor = start;
                while (true)
                {
                    WorldPoint step1 = new WorldPoint(cursor.getX() + dx, cursor.getY() + dy, cursor.getPlane());
                    WorldPoint step2 = new WorldPoint(cursor.getX() + 2 * dx, cursor.getY() + 2 * dy, cursor.getPlane());
                    if (points.contains(step1))
                    {
                        run.add(step1);
                        cursor = step1;
                    }
                    else if (points.contains(step2))
                    {
                        run.add(step2);
                        cursor = step2;
                    }
                    else
                    {
                        break;
                    }
                }
                if (run.size() >= 3)
                {
                    endpoints.add(run.get(0));
                    endpoints.add(run.get(run.size() - 1));
                }
            }
        }
        return endpoints;
    }

    /**
     * Finds nearest walkable tiles at Chebyshev distance >= 10 from The Whisperer so the player
     * breaks her post-special bind without needing an Ice or Bind spell.
     */
    public static List<WorldPoint> findBindSkipSafeTiles(
            WorldPoint player,
            WorldPoint bossSw,
            int bossSize,
            Set<WorldPoint> walkable,
            int maxResults)
    {
        if (player == null || bossSw == null || walkable == null || walkable.isEmpty() || maxResults <= 0)
        {
            return Collections.emptyList();
        }
        List<WorldPoint> candidates = new ArrayList<>();
        for (WorldPoint tile : walkable)
        {
            int bossDist = chebyshevDistanceToBoss(tile, bossSw, bossSize);
            if (bossDist >= BIND_SKIP_MIN_DISTANCE)
            {
                candidates.add(tile);
            }
        }
        candidates.sort(Comparator
                .comparingInt((WorldPoint t) -> Math.abs(chebyshevDistanceToBoss(t, bossSw, bossSize) - BIND_SKIP_MIN_DISTANCE))
                .thenComparingInt(t -> chebyshevDist(t, player))
                .thenComparingInt(WorldPoint::getX)
                .thenComparingInt(WorldPoint::getY));
        return candidates.subList(0, Math.min(maxResults, candidates.size()));
    }

    private static int chebyshevDist(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }
}
