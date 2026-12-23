package net.runelite.client.plugins.microbot.maggotking;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Pure, stateless arena geometry and safe-tile solver for Maggot King.
 * Handles the 3x4 melee slam zone, outer-column melee safe tiles, carrion center/splatter radii,
 * poisonous/sticky bile hazards, and landed larvae avoidance across any arena orientation.
 */
public final class MaggotKingArenaSolver
{
    public static final int DEFAULT_SEARCH_RADIUS = 5;
    public static final int MELEE_SLAM_DEPTH = 4;

    private MaggotKingArenaSolver()
    {
    }

    @Value
    public static class CarrionHazard
    {
        WorldPoint targetTile;
        int remainingTicks;
        boolean big;
    }

    @Value
    public static class ArenaSnapshot
    {
        WorldPoint bossSw;
        int bossSize;
        WorldPoint playerPos;
        boolean meleeSlamThreat;
        Collection<CarrionHazard> carrionHazards;
        Set<WorldPoint> poisonousBile;
        Set<WorldPoint> stickyBile;
        Set<WorldPoint> landedLarvae;
        boolean poisonImmune;
    }

    @Value
    public static class MeleeSlamZones
    {
        Set<WorldPoint> slamDangerTiles;
        Set<WorldPoint> outerSafeTiles;
    }

    @Value
    public static class CarrionZones
    {
        Set<WorldPoint> centerTiles;
        Set<WorldPoint> splatterTiles;
    }

    /**
     * Computes the 3x4 melee slam danger rectangle in front of the boss's center 3 columns
     * and the safe outer-column tiles on the side facing the player.
     */
    public static MeleeSlamZones computeMeleeSlamZones(WorldPoint bossSw, int bossSize, WorldPoint playerPos)
    {
        if (bossSw == null || bossSize < 3 || playerPos == null)
        {
            return new MeleeSlamZones(Collections.emptySet(), Collections.emptySet());
        }

        int plane = bossSw.getPlane();
        int minX = bossSw.getX();
        int minY = bossSw.getY();
        int maxX = minX + bossSize - 1;
        int maxY = minY + bossSize - 1;

        double centerX = minX + (bossSize - 1) / 2.0;
        double centerY = minY + (bossSize - 1) / 2.0;
        double dx = playerPos.getX() - centerX;
        double dy = playerPos.getY() - centerY;

        Set<WorldPoint> danger = new HashSet<>();
        Set<WorldPoint> safe = new HashSet<>();

        if (Math.abs(dy) >= Math.abs(dx))
        {
            // Player is South (dy <= 0) or North (dy > 0) of the boss
            int stepY = dy <= 0 ? -1 : 1;
            int edgeY = dy <= 0 ? minY : maxY;
            for (int depth = 1; depth <= MELEE_SLAM_DEPTH; depth++)
            {
                int y = edgeY + stepY * depth;
                for (int x = minX + 1; x <= maxX - 1; x++)
                {
                    danger.add(new WorldPoint(x, y, plane));
                }
                if (depth <= 2)
                {
                    safe.add(new WorldPoint(minX, y, plane));
                    safe.add(new WorldPoint(maxX, y, plane));
                }
            }
        }
        else
        {
            // Player is West (dx < 0) or East (dx > 0) of the boss
            int stepX = dx < 0 ? -1 : 1;
            int edgeX = dx < 0 ? minX : maxX;
            for (int depth = 1; depth <= MELEE_SLAM_DEPTH; depth++)
            {
                int x = edgeX + stepX * depth;
                for (int y = minY + 1; y <= maxY - 1; y++)
                {
                    danger.add(new WorldPoint(x, y, plane));
                }
                if (depth <= 2)
                {
                    safe.add(new WorldPoint(x, minY, plane));
                    safe.add(new WorldPoint(x, maxY, plane));
                }
            }
        }

        return new MeleeSlamZones(danger, safe);
    }

    /**
     * Computes initial carrion impact centers (up to 25 dmg) and adjacent splatter tiles (up to 10 dmg).
     */
    public static CarrionZones computeCarrionZones(Collection<CarrionHazard> hazards)
    {
        if (hazards == null || hazards.isEmpty())
        {
            return new CarrionZones(Collections.emptySet(), Collections.emptySet());
        }

        Set<WorldPoint> centers = new HashSet<>();
        Set<WorldPoint> splatters = new HashSet<>();

        for (CarrionHazard hazard : hazards)
        {
            if (hazard == null || hazard.getTargetTile() == null || hazard.getRemainingTicks() < 0)
            {
                continue;
            }
            WorldPoint c = hazard.getTargetTile();
            centers.add(c);
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    if (dx == 0 && dy == 0)
                    {
                        continue;
                    }
                    splatters.add(new WorldPoint(c.getX() + dx, c.getY() + dy, c.getPlane()));
                }
            }
        }
        splatters.removeAll(centers);
        return new CarrionZones(centers, splatters);
    }

    public static boolean isPlayerInImmediateDanger(ArenaSnapshot snapshot)
    {
        if (snapshot == null || snapshot.getPlayerPos() == null)
        {
            return false;
        }
        WorldPoint p = snapshot.getPlayerPos();
        CarrionZones carrion = computeCarrionZones(snapshot.getCarrionHazards());
        if (carrion.getCenterTiles().contains(p) || carrion.getSplatterTiles().contains(p))
        {
            return true;
        }
        if (snapshot.isMeleeSlamThreat())
        {
            MeleeSlamZones slam = computeMeleeSlamZones(snapshot.getBossSw(), snapshot.getBossSize(), p);
            if (slam.getSlamDangerTiles().contains(p))
            {
                return true;
            }
        }
        if (containsPoint(snapshot.getLandedLarvae(), p) || containsPoint(snapshot.getStickyBile(), p))
        {
            return true;
        }
        return !snapshot.isPoisonImmune() && containsPoint(snapshot.getPoisonousBile(), p);
    }

    /**
     * Returns the best nearby safe tile, or {@code null} if the player is already standing on a safe tile.
     */
    public static WorldPoint findBestSafeTile(ArenaSnapshot snapshot)
    {
        if (snapshot == null || snapshot.getPlayerPos() == null)
        {
            return null;
        }
        if (!isPlayerInImmediateDanger(snapshot))
        {
            return null;
        }

        WorldPoint playerPos = snapshot.getPlayerPos();
        int plane = playerPos.getPlane();
        CarrionZones carrion = computeCarrionZones(snapshot.getCarrionHazards());
        MeleeSlamZones slam = snapshot.isMeleeSlamThreat()
                ? computeMeleeSlamZones(snapshot.getBossSw(), snapshot.getBossSize(), playerPos)
                : new MeleeSlamZones(Collections.emptySet(), Collections.emptySet());

        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;

        for (int dx = -DEFAULT_SEARCH_RADIUS; dx <= DEFAULT_SEARCH_RADIUS; dx++)
        {
            for (int dy = -DEFAULT_SEARCH_RADIUS; dy <= DEFAULT_SEARCH_RADIUS; dy++)
            {
                WorldPoint candidate = new WorldPoint(playerPos.getX() + dx, playerPos.getY() + dy, plane);
                if (isInsideBossFootprint(candidate, snapshot.getBossSw(), snapshot.getBossSize()))
                {
                    continue;
                }
                if (!isOnPlayerSideOfBoss(candidate, playerPos, snapshot.getBossSw(), snapshot.getBossSize()))
                {
                    continue;
                }

                int score = scoreCandidate(candidate, playerPos, snapshot, carrion, slam);
                if (score < bestScore)
                {
                    bestScore = score;
                    best = candidate;
                }
            }
        }

        return best != null && !best.equals(playerPos) ? best : null;
    }

    private static int scoreCandidate(
            WorldPoint candidate,
            WorldPoint playerPos,
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        int score = 0;
        if (carrion.getCenterTiles().contains(candidate))
        {
            score += 1_000_000;
        }
        if (carrion.getSplatterTiles().contains(candidate))
        {
            score += 200_000;
        }
        if (snapshot.isMeleeSlamThreat() && slam.getSlamDangerTiles().contains(candidate))
        {
            score += 100_000;
        }
        if (containsPoint(snapshot.getLandedLarvae(), candidate))
        {
            score += 50_000;
        }
        if (containsPoint(snapshot.getStickyBile(), candidate))
        {
            score += 20_000;
        }
        if (!snapshot.isPoisonImmune() && containsPoint(snapshot.getPoisonousBile(), candidate))
        {
            score += 10_000;
        }
        if (snapshot.isMeleeSlamThreat() && slam.getOuterSafeTiles().contains(candidate))
        {
            score -= 50;
        }
        int dist = Math.max(Math.abs(candidate.getX() - playerPos.getX()), Math.abs(candidate.getY() - playerPos.getY()));
        score += dist * 5;
        return score;
    }

    private static boolean isInsideBossFootprint(WorldPoint point, WorldPoint bossSw, int bossSize)
    {
        if (bossSw == null || bossSize <= 0)
        {
            return false;
        }
        return point.getPlane() == bossSw.getPlane()
                && point.getX() >= bossSw.getX()
                && point.getX() < bossSw.getX() + bossSize
                && point.getY() >= bossSw.getY()
                && point.getY() < bossSw.getY() + bossSize;
    }

    private static boolean isOnPlayerSideOfBoss(WorldPoint candidate, WorldPoint playerPos, WorldPoint bossSw, int bossSize)
    {
        if (bossSw == null || bossSize <= 0)
        {
            return true;
        }
        int minX = bossSw.getX();
        int minY = bossSw.getY();
        int maxX = minX + bossSize - 1;
        int maxY = minY + bossSize - 1;
        double centerX = minX + (bossSize - 1) / 2.0;
        double centerY = minY + (bossSize - 1) / 2.0;
        double dx = playerPos.getX() - centerX;
        double dy = playerPos.getY() - centerY;

        if (Math.abs(dy) >= Math.abs(dx))
        {
            return dy <= 0 ? candidate.getY() < minY : candidate.getY() > maxY;
        }
        return dx < 0 ? candidate.getX() < minX : candidate.getX() > maxX;
    }

    private static boolean containsPoint(Set<WorldPoint> set, WorldPoint point)
    {
        return set != null && set.contains(point);
    }
}
