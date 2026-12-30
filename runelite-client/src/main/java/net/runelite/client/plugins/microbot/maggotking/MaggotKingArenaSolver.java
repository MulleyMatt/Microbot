package net.runelite.client.plugins.microbot.maggotking;

import lombok.AllArgsConstructor;
import lombok.Value;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.coords.WorldPoint;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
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
    public static final int ARENA_SCAN_RADIUS = 16;
    public static final int MELEE_SLAM_DEPTH = 4;
    public static final int ARENA_FLOOR_ROWS = 4;
    public static final int DISTANCED_BOSS_TO_FRONT_ROW_OFFSET = 3;
    public static final int LARVA_COMFORTABLE_BOW_X_RANGE = 7;

    private MaggotKingArenaSolver()
    {
    }

    public enum RecommendationReason
    {
        EMERGENCY_DODGE,
        MELEE_SAFE,
        MELEE_START_EDGE,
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
        int bossDistancedY;
        Set<WorldPoint> airborneLarvae;
        boolean meleeSlamWindingUp;
        boolean meleeStartSetup;
        int meleeSweepDirection;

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
                    null, null, 0, null, Integer.MIN_VALUE, Collections.emptySet(), false, false, 0);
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
                    null, null, 0, null, Integer.MIN_VALUE, Collections.emptySet(), false, false, 0);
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
                Set<WorldPoint> walkableTiles,
                Set<WorldPoint> incomingBileTiles,
                WorldPoint pendingSpitOriginTile,
                int baitSweepDirection,
                MaggotKingCombatTracker.LarvaSide preferredSide)
        {
            this(bossSw, bossSize, playerPos, meleeSlamThreat, carrionHazards,
                    poisonousBile, stickyBile, landedLarvae, poisonImmune, stickyImmune, walkableTiles,
                    incomingBileTiles, pendingSpitOriginTile, baitSweepDirection, preferredSide,
                    Integer.MIN_VALUE, Collections.emptySet(), false, false, 0);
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
                Set<WorldPoint> walkableTiles,
                Set<WorldPoint> incomingBileTiles,
                WorldPoint pendingSpitOriginTile,
                int baitSweepDirection,
                MaggotKingCombatTracker.LarvaSide preferredSide,
                int bossDistancedY,
                Set<WorldPoint> airborneLarvae)
        {
            this(bossSw, bossSize, playerPos, meleeSlamThreat, carrionHazards,
                    poisonousBile, stickyBile, landedLarvae, poisonImmune, stickyImmune, walkableTiles,
                    incomingBileTiles, pendingSpitOriginTile, baitSweepDirection, preferredSide,
                    bossDistancedY, airborneLarvae, false, false, 0);
        }
    }

    /**
     * Computes tiles truly reachable from {@code (startSx, startSy)} within {@code maxRadius}
     * Chebyshev distance using directional wall and corner collision flags (plus full-block flags).
     */
    public static Set<WorldPoint> computeReachableTiles(
            int[][] flags,
            int startSx,
            int startSy,
            WorldPoint startWorld,
            int maxRadius)
    {
        if (flags == null || startWorld == null || maxRadius < 0)
        {
            return Collections.emptySet();
        }
        if (!isInFlagsBounds(flags, startSx, startSy))
        {
            return Collections.emptySet();
        }

        int size = maxRadius * 2 + 1;
        boolean[][] visited = new boolean[size][size];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<WorldPoint> reachable = new LinkedHashSet<>();

        visited[maxRadius][maxRadius] = true;
        queue.add(new int[]{startSx, startSy});
        reachable.add(startWorld);

        int[] dxs = {1, -1, 0, 0, 1, -1, 1, -1};
        int[] dys = {0, 0, 1, -1, 1, 1, -1, -1};

        while (!queue.isEmpty())
        {
            int[] cur = queue.poll();
            int sx = cur[0];
            int sy = cur[1];
            for (int i = 0; i < dxs.length; i++)
            {
                int dx = dxs[i];
                int dy = dys[i];
                int nx = sx + dx;
                int ny = sy + dy;
                int relX = nx - startSx;
                int relY = ny - startSy;
                if (Math.abs(relX) > maxRadius || Math.abs(relY) > maxRadius)
                {
                    continue;
                }
                int vx = relX + maxRadius;
                int vy = relY + maxRadius;
                if (visited[vx][vy])
                {
                    continue;
                }
                boolean canStep = (dx == 0 || dy == 0)
                        ? canStepCardinal(flags, sx, sy, dx, dy)
                        : canStepDiagonal(flags, sx, sy, dx, dy);
                if (!canStep)
                {
                    continue;
                }
                visited[vx][vy] = true;
                queue.add(new int[]{nx, ny});
                reachable.add(new WorldPoint(
                        startWorld.getX() + relX,
                        startWorld.getY() + relY,
                        startWorld.getPlane()
                ));
            }
        }
        return reachable;
    }

    private static boolean isInFlagsBounds(int[][] flags, int sx, int sy)
    {
        return sx >= 0 && sy >= 0 && sx < flags.length && flags[sx] != null && sy < flags[sx].length;
    }

    private static boolean canStepCardinal(int[][] flags, int sx, int sy, int dx, int dy)
    {
        int nx = sx + dx;
        int ny = sy + dy;
        if (!isInFlagsBounds(flags, nx, ny))
        {
            return false;
        }
        int src = flags[sx][sy];
        int dst = flags[nx][ny];
        if ((dst & CollisionDataFlag.BLOCK_MOVEMENT_FULL) != 0)
        {
            return false;
        }
        if (dx == 1)
        {
            return (src & CollisionDataFlag.BLOCK_MOVEMENT_EAST) == 0
                    && (dst & CollisionDataFlag.BLOCK_MOVEMENT_WEST) == 0;
        }
        if (dx == -1)
        {
            return (src & CollisionDataFlag.BLOCK_MOVEMENT_WEST) == 0
                    && (dst & CollisionDataFlag.BLOCK_MOVEMENT_EAST) == 0;
        }
        if (dy == 1)
        {
            return (src & CollisionDataFlag.BLOCK_MOVEMENT_NORTH) == 0
                    && (dst & CollisionDataFlag.BLOCK_MOVEMENT_SOUTH) == 0;
        }
        if (dy == -1)
        {
            return (src & CollisionDataFlag.BLOCK_MOVEMENT_SOUTH) == 0
                    && (dst & CollisionDataFlag.BLOCK_MOVEMENT_NORTH) == 0;
        }
        return false;
    }

    private static boolean canStepDiagonal(int[][] flags, int sx, int sy, int dx, int dy)
    {
        int nx = sx + dx;
        int ny = sy + dy;
        if (!isInFlagsBounds(flags, nx, ny))
        {
            return false;
        }
        int src = flags[sx][sy];
        int dst = flags[nx][ny];
        if ((dst & CollisionDataFlag.BLOCK_MOVEMENT_FULL) != 0)
        {
            return false;
        }
        int srcDiag;
        int dstDiag;
        if (dx == 1 && dy == 1)
        {
            srcDiag = CollisionDataFlag.BLOCK_MOVEMENT_NORTH_EAST;
            dstDiag = CollisionDataFlag.BLOCK_MOVEMENT_SOUTH_WEST;
        }
        else if (dx == -1 && dy == 1)
        {
            srcDiag = CollisionDataFlag.BLOCK_MOVEMENT_NORTH_WEST;
            dstDiag = CollisionDataFlag.BLOCK_MOVEMENT_SOUTH_EAST;
        }
        else if (dx == 1 && dy == -1)
        {
            srcDiag = CollisionDataFlag.BLOCK_MOVEMENT_SOUTH_EAST;
            dstDiag = CollisionDataFlag.BLOCK_MOVEMENT_NORTH_WEST;
        }
        else
        {
            srcDiag = CollisionDataFlag.BLOCK_MOVEMENT_SOUTH_WEST;
            dstDiag = CollisionDataFlag.BLOCK_MOVEMENT_NORTH_EAST;
        }
        if ((src & srcDiag) != 0 || (dst & dstDiag) != 0)
        {
            return false;
        }
        return canStepCardinal(flags, sx, sy, dx, 0)
                && canStepCardinal(flags, sx + dx, sy, 0, dy)
                && canStepCardinal(flags, sx, sy, 0, dy)
                && canStepCardinal(flags, sx, sy + dy, dx, 0);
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

    public static boolean isPlayerInNonSlamDanger(ArenaSnapshot snapshot)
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

    public static boolean isPlayerInImmediateDanger(ArenaSnapshot snapshot)
    {
        if (snapshot == null || snapshot.getPlayerPos() == null)
        {
            return false;
        }
        if (isPlayerInNonSlamDanger(snapshot))
        {
            return true;
        }
        if (snapshot.isMeleeSlamThreat() && (!snapshot.isMeleeStartSetup() || snapshot.isMeleeSlamWindingUp()))
        {
            WorldPoint p = snapshot.getPlayerPos();
            MeleeSlamZones slam = computeMeleeSlamZones(snapshot.getBossSw(), snapshot.getBossSize(), p);
            return slam.getSlamDangerTiles().contains(p);
        }
        return false;
    }

    private static boolean isTileCleanIgnoringIdleSlam(
            WorldPoint tile,
            ArenaSnapshot snapshot,
            CarrionZones carrion)
    {
        if (tile == null || snapshot == null)
        {
            return false;
        }
        if (carrion != null && (carrion.getCenterTiles().contains(tile) || carrion.getSplatterTiles().contains(tile)))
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

        if (isPlayerInNonSlamDanger(snapshot))
        {
            WorldPoint best = findBestEmergencyTile(snapshot, carrion, slam);
            if (best == null || best.equals(playerPos))
            {
                return null;
            }
            boolean inSlamDanger = snapshot.isMeleeSlamThreat()
                    && (!snapshot.isMeleeStartSetup() || snapshot.isMeleeSlamWindingUp())
                    && slam.getSlamDangerTiles().contains(playerPos);
            boolean clean = isTileClean(best, snapshot, carrion, slam);
            return new SafeTileRecommendation(
                    best,
                    clean,
                    inSlamDanger ? RecommendationReason.MELEE_SAFE : RecommendationReason.EMERGENCY_DODGE
            );
        }

        if (snapshot.isMeleeStartSetup()
                && !snapshot.isMeleeSlamWindingUp()
                && snapshot.getMeleeSweepDirection() != 0)
        {
            WorldPoint best = findBestMeleeStartTile(snapshot, carrion);
            if (best == null || best.equals(playerPos))
            {
                return null;
            }
            boolean clean = isTileCleanIgnoringIdleSlam(best, snapshot, carrion);
            return new SafeTileRecommendation(best, clean, RecommendationReason.MELEE_START_EDGE);
        }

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
        int frontY = resolveArenaFrontY(snapshot);
        int rowFromFront = frontY != Integer.MIN_VALUE ? (frontY - playerPos.getY()) : Integer.MAX_VALUE;
        if (!activeSpit && !adjacentIncoming && rowFromFront >= 2)
        {
            boolean steppingToCleanBackWall = rowFromFront < ARENA_FLOOR_ROWS - 1
                    && clean
                    && best.getY() < playerPos.getY();
            WorldPoint nearestLarva = findNearestAirborneLarva(snapshot, playerPos);
            boolean closingOnLarva = nearestLarva != null
                    && Math.abs(best.getX() - nearestLarva.getX()) < Math.abs(playerPos.getX() - nearestLarva.getX());
            if (!steppingToCleanBackWall && !closingOnLarva)
            {
                return null;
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
        return updateBaitSweepDirection(
                currentDirection, playerPos, bossSw, walkableTiles, Integer.MIN_VALUE, null);
    }

    /**
     * Updates the back-row sweep direction, prioritizing the spawning/preferred larva side when
     * at least 2 walkable tiles remain on that side before reversing at arena edges.
     */
    public static int updateBaitSweepDirection(
            int currentDirection,
            WorldPoint playerPos,
            WorldPoint bossSw,
            Set<WorldPoint> walkableTiles,
            int bossDistancedY,
            MaggotKingCombatTracker.LarvaSide preferredSide)
    {
        int dir = currentDirection == 0 ? 1 : (currentDirection > 0 ? 1 : -1);
        if (playerPos == null || walkableTiles == null || walkableTiles.isEmpty())
        {
            return preferredSide != null
                    ? (preferredSide == MaggotKingCombatTracker.LarvaSide.WEST ? -1 : 1)
                    : dir;
        }
        int backRowY = (bossDistancedY != Integer.MIN_VALUE)
                ? (bossDistancedY - DISTANCED_BOSS_TO_FRONT_ROW_OFFSET - (ARENA_FLOOR_ROWS - 1))
                : (bossSw != null ? bossSw.getY() - 3 : playerPos.getY());
        if (preferredSide != null)
        {
            int desiredDir = preferredSide == MaggotKingCombatTracker.LarvaSide.WEST ? -1 : 1;
            if (countWalkableAhead(desiredDir, playerPos, backRowY, walkableTiles) >= 2)
            {
                return desiredDir;
            }
        }
        if (countWalkableAhead(dir, playerPos, backRowY, walkableTiles) < 2)
        {
            return -dir;
        }
        return dir;
    }

    private static int countWalkableAhead(
            int dir,
            WorldPoint playerPos,
            int backRowY,
            Set<WorldPoint> walkableTiles)
    {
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
            else if (y > backRowY)
            {
                WorldPoint southBack = new WorldPoint(playerPos.getX() + dir * step, backRowY, plane);
                if (walkableTiles.contains(southBack))
                {
                    ahead++;
                }
            }
        }
        return ahead;
    }

    /**
     * Resolves {@code [minX, maxX]} of the walkable arena floor along the front row
     * (falling back to any walkable tile within the 4-row arena Y band).
     */
    public static int[] resolveArenaXBounds(ArenaSnapshot snapshot)
    {
        if (snapshot == null)
        {
            return null;
        }
        return resolveArenaXBounds(
                snapshot.getBossSw(),
                snapshot.getBossSize(),
                snapshot.getBossDistancedY(),
                snapshot.getPlayerPos(),
                snapshot.getWalkableTiles()
        );
    }

    public static int[] resolveArenaXBounds(
            WorldPoint bossSw,
            int bossSize,
            int bossDistancedY,
            WorldPoint playerPos,
            Set<WorldPoint> walkableTiles)
    {
        if (walkableTiles == null || walkableTiles.isEmpty())
        {
            return null;
        }
        int frontY = resolveArenaFrontY(bossSw, bossDistancedY, playerPos);
        int backY = (bossDistancedY != Integer.MIN_VALUE)
                ? (bossDistancedY - DISTANCED_BOSS_TO_FRONT_ROW_OFFSET - (ARENA_FLOOR_ROWS - 1))
                : Integer.MIN_VALUE;

        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        if (frontY != Integer.MIN_VALUE)
        {
            for (WorldPoint wp : walkableTiles)
            {
                if (wp != null && wp.getY() == frontY && !isInsideBossFootprint(wp, bossSw, bossSize))
                {
                    if (wp.getX() < minX)
                    {
                        minX = wp.getX();
                    }
                    if (wp.getX() > maxX)
                    {
                        maxX = wp.getX();
                    }
                }
            }
        }
        if (minX <= maxX)
        {
            return new int[]{minX, maxX};
        }
        for (WorldPoint wp : walkableTiles)
        {
            if (wp == null || isInsideBossFootprint(wp, bossSw, bossSize))
            {
                continue;
            }
            if (frontY != Integer.MIN_VALUE && wp.getY() > frontY)
            {
                continue;
            }
            if (backY != Integer.MIN_VALUE && wp.getY() < backY)
            {
                continue;
            }
            if (wp.getX() < minX)
            {
                minX = wp.getX();
            }
            if (wp.getX() > maxX)
            {
                maxX = wp.getX();
            }
        }
        return minX <= maxX ? new int[]{minX, maxX} : null;
    }

    /**
     * Picks the melee walk-across sweep direction ({@code +1} West->East, {@code -1} East->West)
     * from the closer inset anchor ({@code minX + 1} or {@code maxX - 1}), allowing intentional
     * side switches before the first slam and reversing when reaching the opposite wall.
     */
    public static int updateMeleeSweepDirection(
            int currentDir,
            boolean inMeleeStance,
            boolean meleeStartSetup,
            WorldPoint playerPos,
            WorldPoint bossSw,
            Set<WorldPoint> walkableTiles,
            int bossDistancedY,
            MaggotKingCombatTracker.LarvaSide preferredSide)
    {
        if (!inMeleeStance || playerPos == null)
        {
            return 0;
        }
        int[] bounds = resolveArenaXBounds(bossSw, MaggotKingIds.BOSS_SIZE, bossDistancedY, playerPos, walkableTiles);
        if (bounds == null || (bounds[1] - bounds[0]) < 6)
        {
            return currentDir;
        }
        int westAnchorX = bounds[0] + 1;
        int eastAnchorX = bounds[1] - 1;
        int distWest = Math.abs(playerPos.getX() - westAnchorX);
        int distEast = Math.abs(playerPos.getX() - eastAnchorX);

        if (currentDir == 0)
        {
            if (distWest < distEast)
            {
                return 1;
            }
            if (distEast < distWest)
            {
                return -1;
            }
            return preferredSide == MaggotKingCombatTracker.LarvaSide.EAST ? -1 : 1;
        }
        if (meleeStartSetup)
        {
            if (currentDir > 0 && distEast + 3 < distWest)
            {
                return -1;
            }
            if (currentDir < 0 && distWest + 3 < distEast)
            {
                return 1;
            }
            return currentDir;
        }
        if (currentDir > 0 && (bounds[1] - playerPos.getX()) <= 2)
        {
            return -1;
        }
        if (currentDir < 0 && (playerPos.getX() - bounds[0]) <= 2)
        {
            return 1;
        }
        return currentDir;
    }

    private static WorldPoint findBestMeleeStartTile(ArenaSnapshot snapshot, CarrionZones carrion)
    {
        WorldPoint playerPos = snapshot.getPlayerPos();
        WorldPoint bossSw = snapshot.getBossSw();
        Set<WorldPoint> walkableTiles = snapshot.getWalkableTiles();
        int[] bounds = resolveArenaXBounds(snapshot);
        int frontY = resolveArenaFrontY(snapshot);
        if (playerPos == null || walkableTiles == null || walkableTiles.isEmpty()
                || bounds == null || frontY == Integer.MIN_VALUE || (bounds[1] - bounds[0]) < 6)
        {
            return null;
        }

        int anchorX = snapshot.getMeleeSweepDirection() > 0 ? (bounds[0] + 1) : (bounds[1] - 1);
        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;

        for (WorldPoint candidate : walkableTiles)
        {
            if (candidate == null || isInsideBossFootprint(candidate, bossSw, snapshot.getBossSize()))
            {
                continue;
            }
            if (!isWithinArenaFloorY(candidate, snapshot))
            {
                continue;
            }
            int score = scoreNonSlamHazardPenalties(candidate, snapshot, carrion);
            int rowFromFront = frontY - candidate.getY();
            if (rowFromFront == 0)
            {
                score -= 400;
            }
            else if (rowFromFront == 1)
            {
                score += 200;
            }
            else
            {
                score += 600;
            }
            if (candidate.getX() == bounds[0] || candidate.getX() == bounds[1])
            {
                score += 350;
            }
            score += Math.abs(candidate.getX() - anchorX) * 60 + Math.abs(candidate.getY() - frontY) * 80;
            score += countAdjacentNonSlamHazards(candidate, snapshot, carrion) * 10;

            if (score < bestScore)
            {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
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
        int frontY = resolveArenaFrontY(snapshot);
        if (frontY != Integer.MIN_VALUE)
        {
            int rowFromFront = frontY - playerPos.getY();
            if (rowFromFront <= 1)
            {
                return true;
            }
            if (rowFromFront < ARENA_FLOOR_ROWS - 1)
            {
                Set<WorldPoint> walkable = snapshot.getWalkableTiles();
                if (walkable == null || walkable.isEmpty()
                        || walkable.contains(new WorldPoint(playerPos.getX(), playerPos.getY() - 1, playerPos.getPlane())))
                {
                    return true;
                }
            }
        }
        WorldPoint nearestLarva = findNearestAirborneLarva(snapshot, playerPos);
        return nearestLarva != null && Math.abs(playerPos.getX() - nearestLarva.getX()) > LARVA_COMFORTABLE_BOW_X_RANGE;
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
                if (!isWithinArenaFloorY(candidate, snapshot))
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
                if (!isWithinArenaFloorY(candidate, snapshot))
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

                int frontY = resolveArenaFrontY(snapshot);
                int rowFromFront = frontY - candidate.getY();
                if (rowFromFront >= ARENA_FLOOR_ROWS - 1
                        || (rowFromFront >= 2 && checkWalkable
                        && !walkableTiles.contains(new WorldPoint(candidate.getX(), candidate.getY() - 1, plane))))
                {
                    score -= 900;
                }
                else if (rowFromFront == 2)
                {
                    score -= 350;
                }
                else if (rowFromFront == 1)
                {
                    score += 800;
                }
                else
                {
                    score += 1_400;
                }

                if (sweepDir != 0 && Integer.signum(dx) == sweepDir)
                {
                    score -= 80;
                }

                int targetX = resolveLarvaTargetX(snapshot, playerPos);
                if (targetX != Integer.MIN_VALUE)
                {
                    boolean hasAirborne = findNearestAirborneLarva(snapshot, playerPos) != null;
                    int candDistX = Math.abs(candidate.getX() - targetX);
                    int playerDistX = Math.abs(playerPos.getX() - targetX);
                    int progress = Math.max(-4, Math.min(4, playerDistX - candDistX));
                    score -= progress * (hasAirborne ? 45 : 30);
                    score += Math.min(12, candDistX) * (hasAirborne ? 18 : 12);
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

        int dx = candidate.getX() - playerPos.getX();
        int dy = candidate.getY() - playerPos.getY();
        int meleeSweepDir = snapshot.getMeleeSweepDirection();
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
            if (meleeSweepDir != 0)
            {
                int stepDir = Integer.signum(dx);
                if (stepDir == meleeSweepDir)
                {
                    score -= 36;
                }
                else if (stepDir == -meleeSweepDir)
                {
                    score += 12;
                }
            }
            int[] bounds = resolveArenaXBounds(snapshot);
            if (bounds != null && (candidate.getX() == bounds[0] || candidate.getX() == bounds[1]))
            {
                score += 20;
            }
        }
        else
        {
            int frontY = resolveArenaFrontY(snapshot);
            if (frontY != Integer.MIN_VALUE)
            {
                int rowFromFront = frontY - candidate.getY();
                if (rowFromFront >= ARENA_FLOOR_ROWS - 1)
                {
                    score -= 120;
                }
                else if (rowFromFront == 2)
                {
                    score -= 60;
                }
                else if (rowFromFront == 1)
                {
                    score += 40;
                }
                else
                {
                    score += 90;
                }
            }
        }

        score += countAdjacentHazards(candidate, snapshot, carrion, slam) * 12;

        boolean hasAirborne = findNearestAirborneLarva(snapshot, playerPos) != null;
        int targetX = (snapshot.isMeleeSlamThreat() && meleeSweepDir != 0 && !hasAirborne)
                ? Integer.MIN_VALUE
                : resolveLarvaTargetX(snapshot, playerPos);
        if (targetX != Integer.MIN_VALUE)
        {
            int candDistX = Math.abs(candidate.getX() - targetX);
            int playerDistX = Math.abs(playerPos.getX() - targetX);
            int progress = Math.max(-2, Math.min(2, playerDistX - candDistX));
            int stepWeight = (hasAirborne && !snapshot.isMeleeSlamThreat()) ? 24 : 18;
            score -= progress * stepWeight;
            if (snapshot.getBossSw() != null && snapshot.getBossSize() > 0)
            {
                int bossCenterX = snapshot.getBossSw().getX() + (snapshot.getBossSize() / 2);
                if ((targetX <= bossCenterX && candidate.getX() <= bossCenterX)
                        || (targetX >= bossCenterX && candidate.getX() >= bossCenterX))
                {
                    score -= 16;
                }
            }
        }

        int chebyshev = Math.max(Math.abs(dx), Math.abs(dy));
        int sqDist = dx * dx + dy * dy;
        score += chebyshev * 25 + sqDist * 3;
        return score;
    }

    private static int scoreNonSlamHazardPenalties(
            WorldPoint candidate,
            ArenaSnapshot snapshot,
            CarrionZones carrion)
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

    private static int scoreHazardPenalties(
            WorldPoint candidate,
            ArenaSnapshot snapshot,
            CarrionZones carrion,
            MeleeSlamZones slam)
    {
        int score = scoreNonSlamHazardPenalties(candidate, snapshot, carrion);
        if (snapshot.isMeleeSlamThreat() && slam.getSlamDangerTiles().contains(candidate))
        {
            score += 100_000;
        }
        return score;
    }

    private static int countAdjacentNonSlamHazards(
            WorldPoint center,
            ArenaSnapshot snapshot,
            CarrionZones carrion)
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
                if (!isTileCleanIgnoringIdleSlam(n, snapshot, carrion))
                {
                    count++;
                }
            }
        }
        return count;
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

    private static int resolveArenaFrontY(ArenaSnapshot snapshot)
    {
        if (snapshot == null)
        {
            return Integer.MIN_VALUE;
        }
        return resolveArenaFrontY(snapshot.getBossSw(), snapshot.getBossDistancedY(), snapshot.getPlayerPos());
    }

    private static int resolveArenaFrontY(WorldPoint bossSw, int bossDistancedY, WorldPoint playerPos)
    {
        if (bossSw == null)
        {
            return Integer.MIN_VALUE;
        }
        int bossSouthBound = bossSw.getY() - 1;
        if (bossDistancedY != Integer.MIN_VALUE)
        {
            int frontY = bossDistancedY - DISTANCED_BOSS_TO_FRONT_ROW_OFFSET;
            if (playerPos != null && playerPos.getY() > frontY)
            {
                frontY = playerPos.getY();
            }
            return Math.min(bossSouthBound, frontY);
        }
        return bossSouthBound;
    }

    private static boolean isWithinArenaFloorY(WorldPoint candidate, ArenaSnapshot snapshot)
    {
        if (snapshot == null || snapshot.getBossSw() == null || snapshot.getBossSize() <= 0)
        {
            return true;
        }
        int frontY = resolveArenaFrontY(snapshot);
        if (candidate.getY() > frontY)
        {
            return false;
        }
        if (snapshot.getBossDistancedY() != Integer.MIN_VALUE)
        {
            int expectedFrontY = snapshot.getBossDistancedY() - DISTANCED_BOSS_TO_FRONT_ROW_OFFSET;
            int backY = expectedFrontY - (ARENA_FLOOR_ROWS - 1);
            if (candidate.getY() < backY)
            {
                return false;
            }
        }
        return true;
    }

    private static WorldPoint findNearestAirborneLarva(ArenaSnapshot snapshot, WorldPoint from)
    {
        Set<WorldPoint> airborne = snapshot.getAirborneLarvae();
        if (airborne == null || airborne.isEmpty() || from == null)
        {
            return null;
        }
        WorldPoint nearest = null;
        int bestDist = Integer.MAX_VALUE;
        for (WorldPoint wp : airborne)
        {
            if (wp == null)
            {
                continue;
            }
            int d = chebyshev(from, wp);
            if (d < bestDist)
            {
                bestDist = d;
                nearest = wp;
            }
        }
        return nearest;
    }

    private static int resolveLarvaTargetX(ArenaSnapshot snapshot, WorldPoint playerPos)
    {
        WorldPoint nearest = findNearestAirborneLarva(snapshot, playerPos);
        if (nearest != null)
        {
            return nearest.getX();
        }
        if (snapshot.getPreferredSide() != null && snapshot.getBossSw() != null && snapshot.getBossSize() > 0)
        {
            return snapshot.getPreferredSide() == MaggotKingCombatTracker.LarvaSide.WEST
                    ? snapshot.getBossSw().getX()
                    : snapshot.getBossSw().getX() + snapshot.getBossSize() - 1;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean containsPoint(Set<WorldPoint> set, WorldPoint point)
    {
        return set != null && set.contains(point);
    }
}
