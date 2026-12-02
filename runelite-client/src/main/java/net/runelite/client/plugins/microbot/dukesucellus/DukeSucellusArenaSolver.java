package net.runelite.client.plugins.microbot.dukesucellus;

import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure geometry and safe-tile solver for Duke Sucellus's Ghorrock Prison asylum (region 12132).
 * All coordinates operate in canonical template WorldPoint space so they remain
 * independent of dynamic instance offsets and are 100% unit-testable.
 */
public final class DukeSucellusArenaSolver
{
    public static final int DUKE_REGION_ID = 12132;

    public static final int ASYLUM_MIN_X = 3024;
    public static final int ASYLUM_MAX_X = 3054;
    public static final int ASYLUM_MIN_Y = 6432;
    public static final int ASYLUM_MAX_Y = 6460;

    public static final WorldPoint DEFAULT_BOSS_SW = new WorldPoint(3036, 6452, 0);
    public static final int DEFAULT_BOSS_SIZE = 7;

    public static final WorldPoint QUEST_MEDALLION_GATE = new WorldPoint(3023, 6425, 0);
    public static final WorldPoint PESTLE_SHELF_TILE = new WorldPoint(3034, 6434, 0);
    public static final WorldPoint PICKAXE_SHELF_TILE = new WorldPoint(3044, 6434, 0);
    public static final WorldPoint WEST_VAT_TILE = new WorldPoint(3034, 6438, 0);
    public static final WorldPoint EAST_VAT_TILE = new WorldPoint(3043, 6438, 0);
    public static final WorldPoint WEST_SALT_TILE = new WorldPoint(3033, 6448, 0);
    public static final WorldPoint EAST_SALT_TILE = new WorldPoint(3043, 6448, 0);
    public static final WorldPoint ARDER_MUSHROOM_TILE = new WorldPoint(3030, 6453, 0);
    public static final WorldPoint MUSCA_MUSHROOM_TILE = new WorldPoint(3048, 6453, 0);

    public static final int AWAKENED_BILE_WALK_ANCHOR_SOUTH_Y = 6447;

    public static final List<WorldPoint> WEST_CORRIDOR_SKIP_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(3030, 6441, 0),
            new WorldPoint(3030, 6443, 0),
            new WorldPoint(3030, 6445, 0),
            new WorldPoint(3030, 6447, 0),
            new WorldPoint(3030, 6449, 0),
            new WorldPoint(3030, 6451, 0)
    ));

    public static final List<WorldPoint> EAST_CORRIDOR_SKIP_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(3048, 6441, 0),
            new WorldPoint(3048, 6443, 0),
            new WorldPoint(3048, 6445, 0),
            new WorldPoint(3048, 6447, 0),
            new WorldPoint(3048, 6449, 0),
            new WorldPoint(3048, 6451, 0)
    ));

    public static final Set<WorldPoint> ARDER_MUSHROOM_SAFE_TILES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            new WorldPoint(3030, 6452, 0),
            new WorldPoint(3031, 6452, 0)
    )));

    public static final Set<WorldPoint> MUSCA_MUSHROOM_SAFE_TILES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            new WorldPoint(3048, 6452, 0),
            new WorldPoint(3047, 6452, 0)
    )));

    public static final List<WorldPoint> WEST_EXTREMITY_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(3028, 6441, 0),
            new WorldPoint(3028, 6445, 0),
            new WorldPoint(3028, 6449, 0)
    ));

    public static final List<WorldPoint> EAST_EXTREMITY_TILES = Collections.unmodifiableList(Arrays.asList(
            new WorldPoint(3049, 6441, 0),
            new WorldPoint(3049, 6445, 0),
            new WorldPoint(3049, 6449, 0)
    ));

    private DukeSucellusArenaSolver()
    {
    }

    /**
     * Returns true when the template WorldPoint lies inside Duke Sucellus's asylum arena.
     */
    public static boolean isInAsylumZone(WorldPoint templatePoint)
    {
        if (templatePoint == null || templatePoint.getPlane() != 0)
        {
            return false;
        }
        int x = templatePoint.getX();
        int y = templatePoint.getY();
        return x >= ASYLUM_MIN_X && x <= ASYLUM_MAX_X && y >= ASYLUM_MIN_Y && y <= ASYLUM_MAX_Y;
    }

    /**
     * Returns true when the template WorldPoint lies inside the western or eastern mushroom corridors.
     */
    public static boolean isInCorridorZone(WorldPoint templatePoint)
    {
        return isInAsylumZone(templatePoint) && (templatePoint.getX() <= 3032 || templatePoint.getX() >= 3046);
    }

    /**
     * Returns the canonical West pillar flinch/gaze-safe tile: (3035, 6451, 0).
     */
    public static WorldPoint getWestPillarSafeTile(WorldPoint bossSw, int bossSize)
    {
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        return new WorldPoint(base.getX() - 1, base.getY() - 1, base.getPlane());
    }

    /**
     * Returns the canonical East pillar flinch/gaze-safe tile: (3043, 6451, 0).
     */
    public static WorldPoint getEastPillarSafeTile(WorldPoint bossSw, int bossSize)
    {
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        return new WorldPoint(base.getX() + size, base.getY() - 1, base.getPlane());
    }

    /**
     * Returns the West melee attack tile adjacent to the West pillar: (3036, 6451, 0).
     */
    public static WorldPoint getWestAttackTile(WorldPoint bossSw, int bossSize)
    {
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        return new WorldPoint(base.getX(), base.getY() - 1, base.getPlane());
    }

    /**
     * Returns the East melee attack tile adjacent to the East pillar: (3042, 6451, 0).
     */
    public static WorldPoint getEastAttackTile(WorldPoint bossSw, int bossSize)
    {
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        return new WorldPoint(base.getX() + size - 1, base.getY() - 1, base.getPlane());
    }

    /**
     * Returns the 7 melee slam row tiles directly south of Duke's footprint: (3036..3042, 6451, 0).
     */
    public static Set<WorldPoint> getMeleeSlamRowTiles(WorldPoint bossSw, int bossSize)
    {
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        int y = base.getY() - 1;
        Set<WorldPoint> row = new LinkedHashSet<>(size);
        for (int dx = 0; dx < size; dx++)
        {
            row.add(new WorldPoint(base.getX() + dx, y, base.getPlane()));
        }
        return row;
    }

    /**
     * Computes Chebyshev distance from a point to a square footprint anchored at {@code swTile}.
     */
    public static int distanceToFootprint(WorldPoint point, WorldPoint swTile, int size)
    {
        if (point == null || swTile == null || point.getPlane() != swTile.getPlane())
        {
            return Integer.MAX_VALUE;
        }
        int effectiveSize = Math.max(1, size);
        int minX = swTile.getX();
        int minY = swTile.getY();
        int maxX = minX + effectiveSize - 1;
        int maxY = minY + effectiveSize - 1;

        int dx = 0;
        if (point.getX() < minX)
        {
            dx = minX - point.getX();
        }
        else if (point.getX() > maxX)
        {
            dx = point.getX() - maxX;
        }

        int dy = 0;
        if (point.getY() < minY)
        {
            dy = minY - point.getY();
        }
        else if (point.getY() > maxY)
        {
            dy = point.getY() - maxY;
        }

        return Math.max(dx, dy);
    }

    /**
     * Returns true when the player is within Duke's melee trigger distance (including diagonal pillar safe tiles).
     */
    public static boolean isInDukeMeleeRange(WorldPoint playerTemplate, WorldPoint bossSw, int bossSize)
    {
        if (playerTemplate == null)
        {
            return false;
        }
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        return distanceToFootprint(playerTemplate, base, size) == 1;
    }

    /**
     * Returns true when the player is shielded behind a pillar or in a side corridor from Freezing Gaze.
     */
    public static boolean isShieldedFromGaze(WorldPoint playerTemplate, WorldPoint bossSw, int bossSize)
    {
        if (playerTemplate == null)
        {
            return false;
        }
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        if (playerTemplate.getPlane() != base.getPlane())
        {
            return false;
        }
        return playerTemplate.getY() <= base.getY() - 1
                && (playerTemplate.getX() <= base.getX() - 1 || playerTemplate.getX() >= base.getX() + size);
    }

    /**
     * Returns the 3x3 poison gas area centered on a gas vent tile.
     */
    public static Set<WorldPoint> getVentAoETiles(WorldPoint ventCenter)
    {
        if (ventCenter == null)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> tiles = new LinkedHashSet<>(9);
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                tiles.add(new WorldPoint(ventCenter.getX() + dx, ventCenter.getY() + dy, ventCenter.getPlane()));
            }
        }
        return tiles;
    }

    /**
     * Returns the 3x3 gaze cone extending inward from a western or eastern Extremity object tile.
     */
    public static Set<WorldPoint> getExtremityConeTiles(WorldPoint extremityTile)
    {
        if (extremityTile == null)
        {
            return Collections.emptySet();
        }
        int dirX = extremityTile.getX() <= 3035 ? 1 : -1;
        Set<WorldPoint> cone = new LinkedHashSet<>(9);
        for (int step = 1; step <= 3; step++)
        {
            int x = extremityTile.getX() + dirX * step;
            for (int dy = -1; dy <= 1; dy++)
            {
                cone.add(new WorldPoint(x, extremityTile.getY() + dy, extremityTile.getPlane()));
            }
        }
        return cone;
    }

    /**
     * Projects an Awakened Orb of Darkness's current tile plus {@code lookAheadSteps} along its travel direction.
     */
    public static Set<WorldPoint> projectOrbDangerTiles(
            WorldPoint currentTile,
            WorldPoint previousTile,
            int lookAheadSteps)
    {
        if (currentTile == null)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> tiles = new LinkedHashSet<>(1 + Math.max(0, lookAheadSteps));
        tiles.add(currentTile);

        if (previousTile == null || previousTile.equals(currentTile) || lookAheadSteps <= 0)
        {
            return tiles;
        }
        int stepX = Integer.compare(currentTile.getX(), previousTile.getX());
        int stepY = Integer.compare(currentTile.getY(), previousTile.getY());
        if (stepX == 0 && stepY == 0)
        {
            return tiles;
        }
        for (int i = 1; i <= lookAheadSteps; i++)
        {
            tiles.add(new WorldPoint(
                    currentTile.getX() + stepX * i,
                    currentTile.getY() + stepY * i,
                    currentTile.getPlane()
            ));
        }
        return tiles;
    }

    public static int chebyshevDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null || a.getPlane() != b.getPlane())
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /**
     * Recommends the safest nearby template tile(s) during Freezing Gaze, gas vents, slam, or Awakened hazards.
     */
    public static List<WorldPoint> findRecommendedSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSw,
            int bossSize,
            boolean gazeActive,
            boolean slamImminent,
            Set<WorldPoint> activeHazards,
            Set<WorldPoint> walkableTiles,
            int maxResults)
    {
        if (playerTemplate == null || maxResults <= 0)
        {
            return Collections.emptyList();
        }
        WorldPoint base = bossSw != null ? bossSw : DEFAULT_BOSS_SW;
        int size = Math.max(1, bossSize);
        Set<WorldPoint> hazards = activeHazards != null ? activeHazards : Collections.emptySet();
        Set<WorldPoint> walkable = walkableTiles != null ? walkableTiles : Collections.emptySet();
        Set<WorldPoint> slamRow = getMeleeSlamRowTiles(base, size);

        WorldPoint westPillar = getWestPillarSafeTile(base, size);
        WorldPoint eastPillar = getEastPillarSafeTile(base, size);

        boolean standingOnDanger = hazards.contains(playerTemplate)
                || (slamImminent && slamRow.contains(playerTemplate))
                || (gazeActive && !isShieldedFromGaze(playerTemplate, base, size));

        if (!standingOnDanger)
        {
            return Collections.emptyList();
        }

        List<WorldPoint> candidates = new ArrayList<>();
        if (gazeActive)
        {
            addIfSafePillar(candidates, westPillar, hazards, walkable);
            addIfSafePillar(candidates, eastPillar, hazards, walkable);
            if (!walkable.isEmpty())
            {
                for (WorldPoint tile : walkable)
                {
                    if (tile == null || candidates.contains(tile))
                    {
                        continue;
                    }
                    if (!hazards.contains(tile)
                            && isShieldedFromGaze(tile, base, size)
                            && chebyshevDistance(playerTemplate, tile) <= 10)
                    {
                        candidates.add(tile);
                    }
                }
            }
            candidates.sort(Comparator
                    .comparingInt((WorldPoint p) -> (p.equals(westPillar) || p.equals(eastPillar)) ? 0 : 1)
                    .thenComparingInt(p -> chebyshevDistance(playerTemplate, p)));
        }
        else
        {
            addIfSafePillar(candidates, westPillar, hazards, walkable);
            addIfSafePillar(candidates, eastPillar, hazards, walkable);
            if (!walkable.isEmpty())
            {
                for (WorldPoint tile : walkable)
                {
                    if (tile == null || candidates.contains(tile))
                    {
                        continue;
                    }
                    if (hazards.contains(tile))
                    {
                        continue;
                    }
                    if (slamImminent && slamRow.contains(tile))
                    {
                        continue;
                    }
                    if (distanceToFootprint(tile, base, size) == 0)
                    {
                        continue;
                    }
                    if (chebyshevDistance(playerTemplate, tile) <= 5)
                    {
                        candidates.add(tile);
                    }
                }
            }
            candidates.sort(Comparator
                    .comparingInt((WorldPoint p) -> (p.equals(westPillar) || p.equals(eastPillar)) ? 0 : 1)
                    .thenComparingInt(p -> Math.abs(distanceToFootprint(p, base, size) - 1))
                    .thenComparingInt(p -> chebyshevDistance(playerTemplate, p)));
        }

        if (candidates.size() > maxResults)
        {
            return new ArrayList<>(candidates.subList(0, maxResults));
        }
        return candidates;
    }

    private static void addIfSafePillar(
            List<WorldPoint> out,
            WorldPoint pillarTile,
            Set<WorldPoint> hazards,
            Set<WorldPoint> walkable)
    {
        if (pillarTile == null || hazards.contains(pillarTile))
        {
            return;
        }
        if (walkable.isEmpty() || walkable.contains(pillarTile))
        {
            out.add(pillarTile);
        }
    }
}
