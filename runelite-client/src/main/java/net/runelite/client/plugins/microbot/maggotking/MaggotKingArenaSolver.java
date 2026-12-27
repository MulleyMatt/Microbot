package net.runelite.client.plugins.microbot.maggotking;

import lombok.AllArgsConstructor;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure, stateless arena geometry and safe-tile solver for Maggot King.
 * Handles the South-projected 3x4 melee slam zone, depth-1 melee-attackable outer safe tiles,
 * carrion big-center vs small-splatter zones, poisonous/sticky bile hazards (active & incoming)
 * with separate immunity checks, landed larvae avoidance, single-tile back-row bile grouping,
 * and walkable collision validation.
 */
public final class MaggotKingArenaSolver
{
    public static final int DEFAULT_SEARCH_RADIUS = 5;
    public static final int BILE_GROUPING_SEARCH_RADIUS = 6;
    public static final int ARENA_SCAN_RADIUS = 8;
    public static final int MELEE_SLAM_DEPTH = 4;

    private MaggotKingArenaSolver()
    {
    }

    public enum RecommendationReason
    {
        EMERGENCY_DODGE,
        MELEE_SAFE,
        BILE_DODGE,
        BILE_BAIT_POSITION
    }

    @Value
    public static class SafeTileRecommendation
    {
        WorldPoint targetTile;
        boolean clean;
        RecommendationReason reason;
    }

    @Value
    public static class CarrionHazard
    {
        WorldPoint targetTile;
        int remainingTicks;
        boolean big;
    }

    @Value
    @AllArgsConstructor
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
        boolean stickyImmune;
        Set<WorldPoint> walkableTiles;
        Set<WorldPoint> incomingBileTiles;
        WorldPoint pendingSpitOriginTile;
        int baitSweepDirection;
        MaggotKingCombatTracker.LarvaSide preferredSide;

        public ArenaSnapshot(
                WorldPoint bossSw,
                int bossSize,
                WorldPoint playerPos,
                boolean meleeSlamThreat,
                Collection<CarrionHazard> carrionHazards,
                Set<WorldPoint> poisonousBile,
                Set<WorldPoint> stickyBile,
                Set<WorldPoint> landedLarvae,
                boolean poisonImmune)
        {
            this(bossSw, bossSize, playerPos, meleeSlamThreat, carrionHazards,
                    poisonousBile, stickyBile, landedLarvae, poisonImmune, false, null,
                    null, null, 0, null);
        }

        public ArenaSnapshot(
                WorldPoint bossSw,
                int bossSize,
                WorldPoint playerPos,
                boolean meleeSlamThreat,
                Collection<CarrionHazard> carrionHazards,
                Set<WorldPoint> poisonousBile,
                Set<WorldPoint> stickyBile,
                Set<WorldPoint> landedLarvae,
                boolean poisonImmune,
                boolean stickyImmune,
                Set<WorldPoint> walkableTiles)
        {
            this(bossSw, bossSize, playerPos, meleeSlamThreat, carrionHazards,
                    poisonousBile, stickyBile, landedLarvae, poisonImmune, stickyImmune, walkableTiles,
                    null, null, 0, null);
        }
    }

    @Value
    @AllArgsConstructor
    public static class MeleeSlamZones
    {
        Set<WorldPoint> slamDangerTiles;
        Set<WorldPoint> outerSafeTiles;
        Set<WorldPoint> meleeAttackSafeTiles;

        public MeleeSlamZones(Set<WorldPoint> slamDangerTiles, Set<WorldPoint> outerSafeTiles)
        {
            this(slamDangerTiles, outerSafeTiles, Collections.emptySet());
        }
    }

    @Value
    public static class CarrionZones
    {
        Set<WorldPoint> centerTiles;
        Set<WorldPoint> splatterTiles;
    }

    /**
     * Computes the 3x4 melee slam danger rectangle in front of the boss's center 3 columns
     * and the safe outer-column tiles (depth 1-2), plus depth-1 melee-attackable safe tiles.
     * Maggot King always sits on the northern ledge behind the bone wall and slams South into
     * the arena floor regardless of player X offset.
     */
    public static MeleeSlamZones computeMeleeSlamZones(WorldPoint bossSw, int bossSize, WorldPoint playerPos)
    {
        if (bossSw == null || bossSize < 3 || playerPos == null)
        {
            return new MeleeSlamZones(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        }

        int plane = bossSw.getPlane();
        int minX = bossSw.getX();
        int minY = bossSw.getY();
        int maxX = minX + bossSize - 1;

        Set<WorldPoint> danger = new HashSet<>();
        Set<WorldPoint> safe = new HashSet<>();
        Set<WorldPoint> meleeAttackSafe = new HashSet<>();

        for (int depth = 1; depth <= MELEE_SLAM_DEPTH; depth++)
        {
            int y = minY - depth;
            for (int x = minX + 1; x <= maxX - 1; x++)
            {
                danger.add(new WorldPoint(x, y, plane));
            }
            if (depth <= 2)
            {
                WorldPoint west = new WorldPoint(minX, y, plane);
                WorldPoint east = new WorldPoint(maxX, y, plane);
                safe.add(west);
                safe.add(east);
                if (depth == 1)
                {
                    meleeAttackSafe.add(west);
                    meleeAttackSafe.add(east);
                }
            }
        }

        return new MeleeSlamZones(danger, safe, meleeAttackSafe);
    }

    /**
     * Computes initial big carrion impact centers (up to 25 dmg) and adjacent splatter tiles
     * (up to 10 dmg). Small splatter projectiles only mark their own target tile as splatter
     * and never create a center tile or expand another 3x3 ring.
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
            if (hazard.isBig())
            {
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
            else
            {
                splatters.add(c);
            }
        }
        splatters.removeAll(centers);
        return new CarrionZones(centers, splatters);
    }

    /**
     * Maps each active big carrion center tile to its minimum remaining impact ticks.
     */
    public static Map<WorldPoint, Integer> computeCenterRemainingTicks(Collection<CarrionHazard> hazards)
    {
        if (hazards == null || hazards.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<WorldPoint, Integer> ticks = new HashMap<>();
        for (CarrionHazard hazard : hazards)
        {
            if (hazard == null || !hazard.isBig() || hazard.getTargetTile() == null || hazard.getRemainingTicks() < 0)
            {
                continue;
            }
            ticks.merge(hazard.getTargetTile(), hazard.getRemainingTicks(), Math::min);
        }
        return ticks;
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
        if (containsPoint(snapshot.getLandedLarvae(), p))
        {
            return true;
        }
        if (containsPoint(snapshot.getIncomingBileTiles(), p))
        {
            return true;
        }
        if (!snapshot.isStickyImmune() && containsPoint(snapshot.getStickyBile(), p))
        {
            return true;
        }
        return !snapshot.isPoisonImmune() && containsPoint(snapshot.getPoisonousBile(), p);
    }

    public static boolean isTileClean(
            WorldPoint tile,
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        if (tile == null || snapshot == null)
        {
            return false;
        }
        if (carrion != null && (carrion.getCenterTiles().contains(tile) || carrion.getSplatterTiles().contains(tile)))
        {
            return false;
        }
        if (snapshot.isMeleeSlamThreat() && slam != null && slam.getSlamDangerTiles().contains(tile))
        {
            return false;
        }
        if (containsPoint(snapshot.getLandedLarvae(), tile))
        {
            return false;
        }
        if (containsPoint(snapshot.getIncomingBileTiles(), tile))
        {
            return false;
        }
        if (!snapshot.isStickyImmune() && containsPoint(snapshot.getStickyBile(), tile))
        {
            return false;
        }
        return snapshot.isPoisonImmune() || !containsPoint(snapshot.getPoisonousBile(), tile);
    }

    /**
     * Returns the best nearby walkable emergency safe tile, or {@code null} if the player is
     * already standing on a safe tile.
     */
    public static WorldPoint findBestSafeTile(ArenaSnapshot snapshot)
    {
        SafeTileRecommendation rec = recommendTile(snapshot, false);
        return rec != null ? rec.getTargetTile() : null;
    }

    /**
     * Returns ONE unified recommended walk tile:
     * 1) Immediate danger dodge (melee slam, carrion, landed larva, active/incoming vulnerable bile).
     * 2) Optional distanced bile-dodge and back-row grouping tile to avoid 3x3 splash droplets
     *    and pack bile pools tightly along the south back wall away from the melee lane.
     */
    public static SafeTileRecommendation recommendTile(ArenaSnapshot snapshot, boolean enableBileGrouping)
    {
        if (snapshot == null || snapshot.getPlayerPos() == null)
        {
            return null;
        }

        WorldPoint playerPos = snapshot.getPlayerPos();
        CarrionZones carrion = computeCarrionZones(snapshot.getCarrionHazards());
        MeleeSlamZones slam = snapshot.isMeleeSlamThreat()
                ? computeMeleeSlamZones(snapshot.getBossSw(), snapshot.getBossSize(), playerPos)
                : new MeleeSlamZones(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());

        if (isPlayerInImmediateDanger(snapshot))
        {
            WorldPoint best = findBestEmergencyTile(snapshot, carrion, slam);
            if (best == null || best.equals(playerPos))
            {
                return null;
            }
            boolean inSlamDanger = snapshot.isMeleeSlamThreat() && slam.getSlamDangerTiles().contains(playerPos);
            boolean clean = isTileClean(best, snapshot, carrion, slam);
            return new SafeTileRecommendation(
                    best,
                    clean,
                    inSlamDanger ? RecommendationReason.MELEE_SAFE : RecommendationReason.EMERGENCY_DODGE
            );
        }

        if (!enableBileGrouping || snapshot.isMeleeSlamThreat() || snapshot.getBossSw() == null)
        {
            return null;
        }

        boolean needsBileDodge = shouldRecommendBileGroupingTile(snapshot, playerPos);
        if (!needsBileDodge)
        {
            return null;
        }

        WorldPoint best = findBestBileGroupingTile(snapshot, carrion, slam);
        if (best == null || best.equals(playerPos))
        {
            return null;
        }
        boolean clean = isTileClean(best, snapshot, carrion, slam);
        boolean activeSpit = snapshot.getPendingSpitOriginTile() != null
                && chebyshev(playerPos, snapshot.getPendingSpitOriginTile()) <= 1;
        boolean adjacentIncoming = false;
        Set<WorldPoint> incoming = snapshot.getIncomingBileTiles();
        if (incoming != null && !incoming.isEmpty())
        {
            for (WorldPoint wp : incoming)
            {
                if (wp != null && chebyshev(playerPos, wp) <= 1)
                {
                    adjacentIncoming = true;
                    break;
                }
            }
        }
        return new SafeTileRecommendation(
                best,
                clean,
                (activeSpit || adjacentIncoming) ? RecommendationReason.BILE_DODGE : RecommendationReason.BILE_BAIT_POSITION
        );
    }

    /**
     * Reverses the back-row lateral sweep direction when fewer than 2 walkable tiles remain
     * further in {@code currentDirection}.
     */
    public static int updateBaitSweepDirection(
            int currentDirection,
            WorldPoint playerPos,
            WorldPoint bossSw,
            Set<WorldPoint> walkableTiles)
    {
        int dir = currentDirection == 0 ? 1 : (currentDirection > 0 ? 1 : -1);
        if (playerPos == null || walkableTiles == null || walkableTiles.isEmpty())
        {
            return dir;
        }
        int ahead = 0;
        int y = playerPos.getY();
        int plane = playerPos.getPlane();
        for (int step = 1; step <= 2; step++)
        {
            WorldPoint next = new WorldPoint(playerPos.getX() + dir * step, y, plane);
            if (walkableTiles.contains(next))
            {
                ahead++;
            }
            else if (bossSw != null && y > bossSw.getY() - 3)
            {
                WorldPoint southBack = new WorldPoint(playerPos.getX() + dir * step, bossSw.getY() - 3, plane);
                if (walkableTiles.contains(southBack))
                {
                    ahead++;
                }
            }
        }
        if (ahead < 2)
        {
            return -dir;
        }
        return dir;
    }

    private static boolean shouldRecommendBileGroupingTile(ArenaSnapshot snapshot, WorldPoint playerPos)
    {
        WorldPoint origin = snapshot.getPendingSpitOriginTile();
        if (origin != null && chebyshev(playerPos, origin) <= 1)
        {
            return true;
        }
        Set<WorldPoint> incoming = snapshot.getIncomingBileTiles();
        if (incoming != null && !incoming.isEmpty())
        {
            for (WorldPoint wp : incoming)
            {
                if (wp != null && chebyshev(playerPos, wp) <= 1)
                {
                    return true;
                }
            }
        }
        int depth = snapshot.getBossSw().getY() - playerPos.getY();
        return depth <= 2;
    }

    private static WorldPoint findBestEmergencyTile(
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        WorldPoint playerPos = snapshot.getPlayerPos();
        int plane = playerPos.getPlane();
        Set<WorldPoint> walkableTiles = snapshot.getWalkableTiles();
        boolean checkWalkable = walkableTiles != null && !walkableTiles.isEmpty();

        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;

        for (int dx = -DEFAULT_SEARCH_RADIUS; dx <= DEFAULT_SEARCH_RADIUS; dx++)
        {
            for (int dy = -DEFAULT_SEARCH_RADIUS; dy <= DEFAULT_SEARCH_RADIUS; dy++)
            {
                WorldPoint candidate = new WorldPoint(playerPos.getX() + dx, playerPos.getY() + dy, plane);
                if (checkWalkable && !walkableTiles.contains(candidate))
                {
                    continue;
                }
                if (isInsideBossFootprint(candidate, snapshot.getBossSw(), snapshot.getBossSize()))
                {
                    continue;
                }
                if (!isOnPlayerSideOfBoss(candidate, playerPos, snapshot.getBossSw(), snapshot.getBossSize()))
                {
                    continue;
                }

                int score = scoreEmergencyCandidate(candidate, playerPos, snapshot, carrion, slam);
                if (score < bestScore)
                {
                    bestScore = score;
                    best = candidate;
                }
            }
        }

        return best;
    }

    private static WorldPoint findBestBileGroupingTile(
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        WorldPoint playerPos = snapshot.getPlayerPos();
        WorldPoint bossSw = snapshot.getBossSw();
        int plane = playerPos.getPlane();
        Set<WorldPoint> walkableTiles = snapshot.getWalkableTiles();
        boolean checkWalkable = walkableTiles != null && !walkableTiles.isEmpty();
        WorldPoint origin = snapshot.getPendingSpitOriginTile();
        int sweepDir = snapshot.getBaitSweepDirection();

        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;

        for (int dx = -BILE_GROUPING_SEARCH_RADIUS; dx <= BILE_GROUPING_SEARCH_RADIUS; dx++)
        {
            for (int dy = -BILE_GROUPING_SEARCH_RADIUS; dy <= BILE_GROUPING_SEARCH_RADIUS; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint candidate = new WorldPoint(playerPos.getX() + dx, playerPos.getY() + dy, plane);
                if (checkWalkable && !walkableTiles.contains(candidate))
                {
                    continue;
                }
                if (isInsideBossFootprint(candidate, bossSw, snapshot.getBossSize()))
                {
                    continue;
                }
                if (!isOnPlayerSideOfBoss(candidate, playerPos, bossSw, snapshot.getBossSize()))
                {
                    continue;
                }

                int score = scoreHazardPenalties(candidate, snapshot, carrion, slam);

                if (origin != null)
                {
                    int originDist = chebyshev(candidate, origin);
                    if (originDist == 0)
                    {
                        score += 40_000;
                    }
                    else if (originDist == 1)
                    {
                        score += 12_000;
                    }
                    else if (originDist == 2)
                    {
                        score -= 150;
                    }
                    else
                    {
                        score += (originDist - 2) * 35;
                    }
                }

                int depth = bossSw.getY() - candidate.getY();
                if (depth >= 3)
                {
                    score -= 220;
                    if (checkWalkable
                            && !walkableTiles.contains(new WorldPoint(candidate.getX(), candidate.getY() - 1, plane)))
                    {
                        score -= 70;
                    }
                }
                else
                {
                    score += 250;
                }

                if (sweepDir != 0 && Integer.signum(dx) == sweepDir)
                {
                    score -= 80;
                }

                boolean clean = isTileClean(candidate, snapshot, carrion, slam);
                if (clean && isNearExistingBile(candidate, snapshot))
                {
                    score -= 45;
                }

                int cheb = Math.max(Math.abs(dx), Math.abs(dy));
                int sqDist = dx * dx + dy * dy;
                score += cheb * 20 + sqDist * 2;

                if (score < bestScore)
                {
                    bestScore = score;
                    best = candidate;
                }
            }
        }

        return best;
    }

    private static int scoreEmergencyCandidate(
            WorldPoint candidate,
            WorldPoint playerPos,
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        int score = scoreHazardPenalties(candidate, snapshot, carrion, slam);

        if (snapshot.isMeleeSlamThreat())
        {
            if (slam.getMeleeAttackSafeTiles().contains(candidate))
            {
                score -= 500;
            }
            else if (slam.getOuterSafeTiles().contains(candidate))
            {
                score -= 100;
            }
        }

        score += countAdjacentHazards(candidate, snapshot, carrion, slam) * 12;

        if (snapshot.getPreferredSide() != null && snapshot.getBossSw() != null && snapshot.getBossSize() > 0)
        {
            int bossCenterX = snapshot.getBossSw().getX() + (snapshot.getBossSize() / 2);
            if (snapshot.getPreferredSide() == MaggotKingCombatTracker.LarvaSide.WEST
                    && candidate.getX() <= bossCenterX)
            {
                score -= 8;
            }
            else if (snapshot.getPreferredSide() == MaggotKingCombatTracker.LarvaSide.EAST
                    && candidate.getX() >= bossCenterX)
            {
                score -= 8;
            }
        }

        int dx = candidate.getX() - playerPos.getX();
        int dy = candidate.getY() - playerPos.getY();
        int chebyshev = Math.max(Math.abs(dx), Math.abs(dy));
        int sqDist = dx * dx + dy * dy;
        score += chebyshev * 25 + sqDist * 3;
        return score;
    }

    private static int scoreHazardPenalties(
            WorldPoint candidate,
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
        if (containsPoint(snapshot.getIncomingBileTiles(), candidate))
        {
            score += 35_000;
        }
        if (!snapshot.isStickyImmune() && containsPoint(snapshot.getStickyBile(), candidate))
        {
            score += 20_000;
        }
        if (!snapshot.isPoisonImmune() && containsPoint(snapshot.getPoisonousBile(), candidate))
        {
            score += 10_000;
        }
        return score;
    }

    private static int countAdjacentHazards(
            WorldPoint center,
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        int count = 0;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint n = new WorldPoint(center.getX() + dx, center.getY() + dy, center.getPlane());
                if (!isTileClean(n, snapshot, carrion, slam))
                {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean isNearExistingBile(WorldPoint candidate, ArenaSnapshot snapshot)
    {
        Set<WorldPoint> poison = snapshot.getPoisonousBile();
        if (poison != null)
        {
            for (WorldPoint wp : poison)
            {
                if (wp != null)
                {
                    int d = chebyshev(candidate, wp);
                    if (d == 1 || d == 2)
                    {
                        return true;
                    }
                }
            }
        }
        Set<WorldPoint> sticky = snapshot.getStickyBile();
        if (sticky != null)
        {
            for (WorldPoint wp : sticky)
            {
                if (wp != null)
                {
                    int d = chebyshev(candidate, wp);
                    if (d == 1 || d == 2)
                    {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int chebyshev(WorldPoint a, WorldPoint b)
    {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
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
        return candidate.getY() < bossSw.getY();
    }

    private static boolean containsPoint(Set<WorldPoint> set, WorldPoint point)
    {
        return set != null && set.contains(point);
    }
}
