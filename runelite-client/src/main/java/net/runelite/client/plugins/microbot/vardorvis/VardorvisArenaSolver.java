package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Pure geometry and safe-tile solver for the Vardorvis Ritual Site arena (template region 4405).
 * All coordinates in this class operate in canonical template WorldPoint space so they remain
 * independent of dynamic instance offsets and 100% unit-testable.
 */
public final class VardorvisArenaSolver
{
    public static final int VARDORVIS_REGION_ID = 4405;
    public static final WorldPoint ARENA_CENTER = new WorldPoint(1129, 3418, 0);

    public static final int ARENA_MIN_X = 1124;
    public static final int ARENA_MAX_X = 1134;
    public static final int ARENA_MIN_Y = 3413;
    public static final int ARENA_MAX_Y = 3423;

    /**
     * 4 cardinal edge safe tiles (1 tile inside each wall, centered).
     */
    public static final List<WorldPoint> CARDINAL_EDGE_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(1124, 3418, 0),
            new WorldPoint(1134, 3418, 0),
            new WorldPoint(1129, 3423, 0),
            new WorldPoint(1129, 3413, 0)
    ));

    /**
     * 8 pillar axe-skip tiles (2 tiles in front of each pillar toward the center, matching Wiki guide).
     */
    public static final List<WorldPoint> PILLAR_SKIP_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(1125, 3420, 0),
            new WorldPoint(1125, 3416, 0),
            new WorldPoint(1127, 3422, 0),
            new WorldPoint(1131, 3422, 0),
            new WorldPoint(1133, 3420, 0),
            new WorldPoint(1133, 3416, 0),
            new WorldPoint(1127, 3414, 0),
            new WorldPoint(1131, 3414, 0)
    ));

    /**
     * All 12 canonical Wiki safe axe-dodging tiles in the arena.
     */
    public static final Set<WorldPoint> ALL_SAFE_AXE_TILES;

    static
    {
        Set<WorldPoint> combined = new LinkedHashSet<>(CARDINAL_EDGE_TILES);
        combined.addAll(PILLAR_SKIP_TILES);
        ALL_SAFE_AXE_TILES = Collections.unmodifiableSet(combined);
    }

    private VardorvisArenaSolver()
    {
    }

    @Value
    public static class AxeSnapshot
    {
        WorldPoint swTile;
        int size;
        int dirX;
        int dirY;
        boolean moving;
        int ticksAlive;
    }

    /**
     * Returns true if the template WorldPoint lies inside the 11x11 Vardorvis combat arena.
     */
    public static boolean isInsideArena(WorldPoint templatePoint)
    {
        if (templatePoint == null || templatePoint.getPlane() != 0)
        {
            return false;
        }
        int x = templatePoint.getX();
        int y = templatePoint.getY();
        return x >= ARENA_MIN_X && x <= ARENA_MAX_X && y >= ARENA_MIN_Y && y <= ARENA_MAX_Y;
    }

    /**
     * Returns true if the template WorldPoint lies inside the broader Ritual Site entrance/arena area.
     */
    public static boolean isInRitualSiteZone(WorldPoint templatePoint)
    {
        if (templatePoint == null || templatePoint.getPlane() != 0)
        {
            return false;
        }
        int x = templatePoint.getX();
        int y = templatePoint.getY();
        return x >= 1118 && x <= 1142 && y >= 3404 && y <= 3432;
    }

    /**
     * Returns the default walkable 11x11 arena tiles (excluding the 4 corner pillar tiles).
     */
    public static Set<WorldPoint> getDefaultWalkableArenaTiles()
    {
        Set<WorldPoint> tiles = new LinkedHashSet<>();
        for (int x = ARENA_MIN_X; x <= ARENA_MAX_X; x++)
        {
            for (int y = ARENA_MIN_Y; y <= ARENA_MAX_Y; y++)
            {
                if (isCornerPillarTile(x, y))
                {
                    continue;
                }
                tiles.add(new WorldPoint(x, y, 0));
            }
        }
        return tiles;
    }

    private static boolean isCornerPillarTile(int x, int y)
    {
        boolean nearWest = x == ARENA_MIN_X;
        boolean nearEast = x == ARENA_MAX_X;
        boolean nearSouth = y == ARENA_MIN_Y;
        boolean nearNorth = y == ARENA_MAX_Y;
        return (nearWest || nearEast) && (nearSouth || nearNorth);
    }

    /**
     * Infers the travel direction vector {dirX, dirY} for a spawning or moving Vardorvis axe.
     * Prefers actual observed displacement when moving; otherwise points toward arena center.
     */
    public static int[] inferAxeDirection(WorldPoint currentSw, int size, WorldPoint previousSw)
    {
        if (currentSw == null)
        {
            return new int[]{0, 0};
        }
        if (previousSw != null && !previousSw.equals(currentSw))
        {
            int dx = Integer.signum(currentSw.getX() - previousSw.getX());
            int dy = Integer.signum(currentSw.getY() - previousSw.getY());
            if (dx != 0 || dy != 0)
            {
                return new int[]{dx, dy};
            }
        }
        int effectiveSize = Math.max(1, size);
        int centerX = currentSw.getX() + effectiveSize / 2;
        int centerY = currentSw.getY() + effectiveSize / 2;
        int dxCenter = ARENA_CENTER.getX() - centerX;
        int dyCenter = ARENA_CENTER.getY() - centerY;
        int dirX = Math.abs(dxCenter) >= 2 ? Integer.signum(dxCenter) : 0;
        int dirY = Math.abs(dyCenter) >= 2 ? Integer.signum(dyCenter) : 0;
        return new int[]{dirX, dirY};
    }

    /**
     * Returns all tiles covered by an NPC's size x size footprint anchored at its southwest tile.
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
     * Projects the axe's footprint along its travel vector across the arena.
     */
    public static Set<WorldPoint> projectAxePathTiles(AxeSnapshot axe)
    {
        if (axe == null || axe.getSwTile() == null || (axe.getDirX() == 0 && axe.getDirY() == 0))
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> projected = new LinkedHashSet<>();
        int size = Math.max(1, axe.getSize());
        int curX = axe.getSwTile().getX();
        int curY = axe.getSwTile().getY();
        int plane = axe.getSwTile().getPlane();

        for (int step = 0; step <= 12; step++)
        {
            WorldPoint sw = new WorldPoint(curX, curY, plane);
            boolean intersectsBounds = false;
            for (WorldPoint tile : getFootprintTiles(sw, size))
            {
                if (tile.getX() >= ARENA_MIN_X - 1 && tile.getX() <= ARENA_MAX_X + 1
                        && tile.getY() >= ARENA_MIN_Y - 1 && tile.getY() <= ARENA_MAX_Y + 1)
                {
                    intersectsBounds = true;
                }
                if (isInsideArena(tile))
                {
                    projected.add(tile);
                }
            }
            if (!intersectsBounds && step > 0)
            {
                break;
            }
            curX += axe.getDirX();
            curY += axe.getDirY();
        }
        return projected;
    }

    /**
     * Scores and selects the best safe dodge tile(s) when hazards threaten the player.
     */
    public static List<WorldPoint> findSafeDodgeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            Set<WorldPoint> spikeDangerTiles,
            Set<WorldPoint> axeCurrentTiles,
            Set<WorldPoint> axePathTiles,
            Set<WorldPoint> walkableArenaTiles,
            int maxResults)
    {
        if (playerTemplate == null || maxResults <= 0)
        {
            return Collections.emptyList();
        }

        Set<WorldPoint> spikes = spikeDangerTiles != null ? spikeDangerTiles : Collections.emptySet();
        Set<WorldPoint> axeNow = axeCurrentTiles != null ? axeCurrentTiles : Collections.emptySet();
        Set<WorldPoint> axePath = axePathTiles != null ? axePathTiles : Collections.emptySet();
        Set<WorldPoint> walkable = (walkableArenaTiles != null && !walkableArenaTiles.isEmpty())
                ? walkableArenaTiles
                : getDefaultWalkableArenaTiles();
        Set<WorldPoint> bossTiles = bossSwTemplate != null
                ? getFootprintTiles(bossSwTemplate, Math.max(1, bossSize))
                : Collections.emptySet();

        List<WorldPoint> tier1 = new ArrayList<>();
        List<WorldPoint> tier2 = new ArrayList<>();

        for (WorldPoint candidate : walkable)
        {
            if (candidate == null || !isInsideArena(candidate) || bossTiles.contains(candidate))
            {
                continue;
            }
            if (spikes.contains(candidate) || axeNow.contains(candidate))
            {
                continue;
            }
            if (!axePath.contains(candidate))
            {
                tier1.add(candidate);
            }
            else
            {
                tier2.add(candidate);
            }
        }

        List<WorldPoint> pool = !tier1.isEmpty() ? tier1 : tier2;
        if (pool.isEmpty())
        {
            return Collections.emptyList();
        }

        pool.sort(Comparator
                .comparingInt((WorldPoint tile) -> scoreSafeTile(tile, playerTemplate, bossTiles))
                .thenComparingInt(tile -> chebyshevDistance(playerTemplate, tile)));

        return pool.size() > maxResults ? new ArrayList<>(pool.subList(0, maxResults)) : pool;
    }

    private static int scoreSafeTile(WorldPoint tile, WorldPoint playerTemplate, Set<WorldPoint> bossTiles)
    {
        int score = chebyshevDistance(playerTemplate, tile) * 10;

        if (ALL_SAFE_AXE_TILES.contains(tile))
        {
            score -= 15;
        }
        if (isAdjacentToFootprint(tile, bossTiles))
        {
            score -= 10;
        }
        if (isArenaPerimeter(tile))
        {
            score -= 5;
        }
        return score;
    }

    private static boolean isAdjacentToFootprint(WorldPoint tile, Set<WorldPoint> footprint)
    {
        for (WorldPoint occ : footprint)
        {
            if (chebyshevDistance(tile, occ) == 1)
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isArenaPerimeter(WorldPoint tile)
    {
        int x = tile.getX();
        int y = tile.getY();
        return x == ARENA_MIN_X || x == ARENA_MAX_X || y == ARENA_MIN_Y || y == ARENA_MAX_Y;
    }

    public static int chebyshevDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    public static int manhattanDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Integer.MAX_VALUE;
        }
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY());
    }

    /**
     * Returns true if {@code tile} is in valid melee attack range of the boss footprint.
     * 1-tile melee weapons require strictly cardinal adjacency (no diagonal hits).
     */
    public static boolean isInMeleeRange(WorldPoint tile, WorldPoint bossSw, int bossSize, int weaponRange)
    {
        if (tile == null || bossSw == null)
        {
            return false;
        }
        Set<WorldPoint> bossTiles = getFootprintTiles(bossSw, Math.max(1, bossSize));
        if (bossTiles.contains(tile))
        {
            return false;
        }
        int effectiveRange = Math.max(1, weaponRange);
        for (WorldPoint occ : bossTiles)
        {
            if (effectiveRange <= 1)
            {
                if (manhattanDistance(tile, occ) == 1)
                {
                    return true;
                }
            }
            else if (chebyshevDistance(tile, occ) <= effectiveRange)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Projects axe footprints that threaten the player immediately or within the next 1-2 ticks.
     */
    public static Set<WorldPoint> projectImminentAxeTiles(Collection<AxeSnapshot> axes)
    {
        if (axes == null || axes.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> imminent = new LinkedHashSet<>();
        for (AxeSnapshot axe : axes)
        {
            if (axe == null || axe.getSwTile() == null)
            {
                continue;
            }
            int size = Math.max(1, axe.getSize());
            int plane = axe.getSwTile().getPlane();
            for (WorldPoint tile : getFootprintTiles(axe.getSwTile(), size))
            {
                if (isInsideArena(tile))
                {
                    imminent.add(tile);
                }
            }
            if (axe.getDirX() == 0 && axe.getDirY() == 0)
            {
                continue;
            }
            int maxSteps = axe.isMoving() ? 3 : (axe.getTicksAlive() >= 2 ? 2 : 0);
            for (int step = 1; step <= maxSteps; step++)
            {
                WorldPoint sw = new WorldPoint(
                        axe.getSwTile().getX() + axe.getDirX() * step,
                        axe.getSwTile().getY() + axe.getDirY() * step,
                        plane
                );
                for (WorldPoint tile : getFootprintTiles(sw, size))
                {
                    if (isInsideArena(tile))
                    {
                        imminent.add(tile);
                    }
                }
            }
        }
        return imminent;
    }

    /**
     * Checks whether stepping up to 2 tiles from {@code from} toward {@code to} avoids
     * stepping onto any tile in {@code immediateHazards} along the intermediate tile.
     */
    public static boolean isStepPathClear(WorldPoint from, WorldPoint to, Set<WorldPoint> immediateHazards)
    {
        if (from == null || to == null || immediateHazards == null || immediateHazards.isEmpty())
        {
            return true;
        }
        int curX = from.getX();
        int curY = from.getY();
        int plane = from.getPlane();
        for (int step = 0; step < 2; step++)
        {
            int dx = Integer.signum(to.getX() - curX);
            int dy = Integer.signum(to.getY() - curY);
            if (dx == 0 && dy == 0)
            {
                break;
            }
            curX += dx;
            curY += dy;
            WorldPoint next = new WorldPoint(curX, curY, plane);
            if (next.equals(to))
            {
                break;
            }
            if (immediateHazards.contains(next))
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Selects the best combat-safe dodge tiles prioritizing imminent survival, 1-tick reachability,
     * cardinal melee uptime, and Awakened pillar vs Normal edge positioning.
     */
    public static List<WorldPoint> findCombatSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            int weaponRange,
            Set<WorldPoint> spikeDangerTiles,
            Set<WorldPoint> axeCurrentTiles,
            Set<WorldPoint> axeImminentTiles,
            Set<WorldPoint> axePathTiles,
            Set<WorldPoint> walkableArenaTiles,
            boolean isAwakened,
            int maxResults)
    {
        return findCombatSafeTiles(
                playerTemplate,
                bossSwTemplate,
                bossSize,
                weaponRange,
                spikeDangerTiles,
                axeCurrentTiles,
                axeImminentTiles,
                axePathTiles,
                walkableArenaTiles,
                isAwakened,
                maxResults,
                null,
                0,
                0,
                null
        );
    }

    /**
     * Overload supporting humanization anchor-side bias and weighted top-band safe-tile sampling.
     */
    public static List<WorldPoint> findCombatSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            int weaponRange,
            Set<WorldPoint> spikeDangerTiles,
            Set<WorldPoint> axeCurrentTiles,
            Set<WorldPoint> axeImminentTiles,
            Set<WorldPoint> axePathTiles,
            Set<WorldPoint> walkableArenaTiles,
            boolean isAwakened,
            int maxResults,
            VardorvisHumanizer.ArenaSide anchorSide,
            int anchorBias,
            int scoreBandMargin,
            Random random)
    {
        if (playerTemplate == null || maxResults <= 0)
        {
            return Collections.emptyList();
        }

        Set<WorldPoint> spikes = spikeDangerTiles != null ? spikeDangerTiles : Collections.emptySet();
        Set<WorldPoint> axeNow = axeCurrentTiles != null ? axeCurrentTiles : Collections.emptySet();
        Set<WorldPoint> axeImminent = axeImminentTiles != null ? axeImminentTiles : Collections.emptySet();
        Set<WorldPoint> axePath = axePathTiles != null ? axePathTiles : Collections.emptySet();
        Set<WorldPoint> walkable = (walkableArenaTiles != null && !walkableArenaTiles.isEmpty())
                ? walkableArenaTiles
                : getDefaultWalkableArenaTiles();
        int effectiveBossSize = Math.max(1, bossSize);
        Set<WorldPoint> bossTiles = bossSwTemplate != null
                ? getFootprintTiles(bossSwTemplate, effectiveBossSize)
                : Collections.emptySet();

        Set<WorldPoint> immediateHazards = new LinkedHashSet<>(spikes);
        immediateHazards.addAll(axeNow);
        immediateHazards.addAll(axeImminent);

        List<WorldPoint> tier1 = new ArrayList<>();
        List<WorldPoint> tier2 = new ArrayList<>();
        List<WorldPoint> tier3 = new ArrayList<>();

        for (WorldPoint candidate : walkable)
        {
            if (candidate == null || !isInsideArena(candidate) || bossTiles.contains(candidate))
            {
                continue;
            }
            if (spikes.contains(candidate) || axeNow.contains(candidate))
            {
                continue;
            }
            if (!axeImminent.contains(candidate) && !axePath.contains(candidate))
            {
                tier1.add(candidate);
            }
            else if (!axeImminent.contains(candidate))
            {
                tier2.add(candidate);
            }
            else
            {
                tier3.add(candidate);
            }
        }

        boolean tier1Close = false;
        for (WorldPoint tile : tier1)
        {
            if (chebyshevDistance(playerTemplate, tile) <= 4)
            {
                tier1Close = true;
                break;
            }
        }

        List<WorldPoint> pool;
        if (tier1Close)
        {
            pool = tier1;
        }
        else if ((axeImminent.contains(playerTemplate) || spikes.contains(playerTemplate)) && !tier2.isEmpty())
        {
            pool = tier2;
        }
        else
        {
            pool = !tier1.isEmpty() ? tier1 : (!tier2.isEmpty() ? tier2 : tier3);
        }

        if (pool.isEmpty())
        {
            return Collections.emptyList();
        }

        pool.sort(Comparator
                .comparingInt((WorldPoint tile) -> scoreCombatSafeTile(
                        tile,
                        playerTemplate,
                        bossSwTemplate,
                        effectiveBossSize,
                        weaponRange,
                        immediateHazards,
                        isAwakened,
                        anchorSide,
                        anchorBias))
                .thenComparingInt(tile -> chebyshevDistance(playerTemplate, tile)));

        if (scoreBandMargin > 0 && random != null && pool.size() > 1)
        {
            int bestScore = scoreCombatSafeTile(
                    pool.get(0),
                    playerTemplate,
                    bossSwTemplate,
                    effectiveBossSize,
                    weaponRange,
                    immediateHazards,
                    isAwakened,
                    anchorSide,
                    anchorBias);
            int limit = Math.min(4, pool.size());
            List<Integer> bandWeights = new ArrayList<>(limit);
            int totalWeight = 0;
            for (int i = 0; i < limit; i++)
            {
                int s = scoreCombatSafeTile(
                        pool.get(i),
                        playerTemplate,
                        bossSwTemplate,
                        effectiveBossSize,
                        weaponRange,
                        immediateHazards,
                        isAwakened,
                        anchorSide,
                        anchorBias);
                if (s - bestScore > scoreBandMargin)
                {
                    break;
                }
                int w = Math.max(1, (scoreBandMargin + 4) - (s - bestScore));
                bandWeights.add(w);
                totalWeight += w;
            }
            if (bandWeights.size() > 1 && totalWeight > 0)
            {
                int roll = random.nextInt(totalWeight);
                int acc = 0;
                int chosenIdx = 0;
                for (int i = 0; i < bandWeights.size(); i++)
                {
                    acc += bandWeights.get(i);
                    if (roll < acc)
                    {
                        chosenIdx = i;
                        break;
                    }
                }
                if (chosenIdx > 0)
                {
                    WorldPoint promoted = pool.remove(chosenIdx);
                    pool.add(0, promoted);
                }
            }
        }

        return pool.size() > maxResults ? new ArrayList<>(pool.subList(0, maxResults)) : pool;
    }

    private static int scoreCombatSafeTile(
            WorldPoint tile,
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            int weaponRange,
            Set<WorldPoint> immediateHazards,
            boolean isAwakened,
            VardorvisHumanizer.ArenaSide anchorSide,
            int anchorBias)
    {
        int dist = chebyshevDistance(playerTemplate, tile);
        int score = dist * 12;
        if (dist > 2)
        {
            score += 25;
        }
        if (isInMeleeRange(tile, bossSwTemplate, bossSize, weaponRange))
        {
            score -= 22;
        }
        if (isAwakened)
        {
            if (PILLAR_SKIP_TILES.contains(tile))
            {
                score -= 18;
            }
            if (isArenaPerimeter(tile))
            {
                score += 15;
            }
        }
        else
        {
            if (ALL_SAFE_AXE_TILES.contains(tile))
            {
                score -= 14;
            }
            if (isArenaPerimeter(tile))
            {
                score -= 8;
            }
        }
        if (anchorSide != null && anchorBias > 0 && isOnArenaSide(tile, anchorSide))
        {
            score -= anchorBias;
        }
        if (!isStepPathClear(playerTemplate, tile, immediateHazards))
        {
            score += 20;
        }
        return score;
    }

    public static boolean isOnArenaSide(WorldPoint tile, VardorvisHumanizer.ArenaSide side)
    {
        if (tile == null || side == null)
        {
            return false;
        }
        switch (side)
        {
            case NORTH:
                return tile.getY() >= ARENA_CENTER.getY() + 1;
            case SOUTH:
                return tile.getY() <= ARENA_CENTER.getY() - 1;
            case EAST:
                return tile.getX() >= ARENA_CENTER.getX() + 1;
            case WEST:
                return tile.getX() <= ARENA_CENTER.getX() - 1;
            default:
                return false;
        }
    }

    /**
     * Anti-suicide guard: returns true if attacking Vardorvis keeps the player stationary
     * in melee range or can step cleanly into melee range without crossing immediate hazards.
     */
    public static boolean hasSafeMeleeApproach(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            int weaponRange,
            Set<WorldPoint> immediateHazards,
            Set<WorldPoint> walkableArenaTiles)
    {
        if (playerTemplate == null || bossSwTemplate == null)
        {
            return false;
        }
        int effectiveBossSize = Math.max(1, bossSize);
        if (isInMeleeRange(playerTemplate, bossSwTemplate, effectiveBossSize, weaponRange))
        {
            return true;
        }
        Set<WorldPoint> hazards = immediateHazards != null ? immediateHazards : Collections.emptySet();
        Set<WorldPoint> walkable = (walkableArenaTiles != null && !walkableArenaTiles.isEmpty())
                ? walkableArenaTiles
                : getDefaultWalkableArenaTiles();
        for (WorldPoint tile : walkable)
        {
            if (tile != null
                    && isInMeleeRange(tile, bossSwTemplate, effectiveBossSize, weaponRange)
                    && !hazards.contains(tile)
                    && chebyshevDistance(playerTemplate, tile) <= 2
                    && isStepPathClear(playerTemplate, tile, hazards))
            {
                return true;
            }
        }
        return false;
    }
}
