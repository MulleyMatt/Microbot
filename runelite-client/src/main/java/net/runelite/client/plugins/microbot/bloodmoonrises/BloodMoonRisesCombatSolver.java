package net.runelite.client.plugins.microbot.bloodmoonrises;

import net.runelite.api.Prayer;
import net.runelite.api.coords.Angle;
import net.runelite.api.coords.Direction;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig.OffensivePrayerStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.CombatStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanCleaveType;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.ToBWave;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure, stateless geometry and tactical decision solver for The Blood Moon Rises encounters.
 */
public final class BloodMoonRisesCombatSolver
{
    public static final String[] DRAKAN_PHASE_2_WAVE_SEQUENCE = {
            "LEFT",
            "RIGHT",
            "TOP",
            "LEFT",
            "RIGHT",
            "LEFT",
            "TOP",
            "PINCER (L+R)",
            "LEFT",
            "RIGHT",
            "TOP",
            "LEFT",
            "RIGHT",
            "LEFT",
            "TOP",
            "PINCER (L+R)",
            "LEFT",
            "TOP",
            "RIGHT"
    };

    private BloodMoonRisesCombatSolver()
    {
    }

    // =========================================================================
    // Orientation & Offset Geometry
    // =========================================================================

    public static Direction directionFromOrientation(int orientation)
    {
        return new Angle(orientation).getNearestDirection();
    }

    public static int[] forwardOffset(Direction dir)
    {
        if (dir == null)
        {
            return new int[]{0, -1};
        }
        switch (dir)
        {
            case NORTH:
                return new int[]{0, 1};
            case SOUTH:
                return new int[]{0, -1};
            case EAST:
                return new int[]{1, 0};
            case WEST:
                return new int[]{-1, 0};
            default:
                return new int[]{0, -1};
        }
    }

    public static int[] backwardOffset(Direction dir)
    {
        int[] f = forwardOffset(dir);
        return new int[]{-f[0], -f[1]};
    }

    public static int[] rightOffset(Direction dir)
    {
        int[] f = forwardOffset(dir);
        return new int[]{f[1], -f[0]};
    }

    public static int[] leftOffset(Direction dir)
    {
        int[] f = forwardOffset(dir);
        return new int[]{-f[1], f[0]};
    }

    public static WorldPoint offsetTile(WorldPoint base, int dx, int dy)
    {
        return new WorldPoint(base.getX() + dx, base.getY() + dy, base.getPlane());
    }

    public static int chebyshevDistanceToFootprint(WorldPoint point, WorldPoint sw, int size)
    {
        if (point == null || sw == null)
        {
            return Integer.MAX_VALUE;
        }
        int maxX = sw.getX() + Math.max(1, size) - 1;
        int maxY = sw.getY() + Math.max(1, size) - 1;
        int dx = 0;
        if (point.getX() < sw.getX())
        {
            dx = sw.getX() - point.getX();
        }
        else if (point.getX() > maxX)
        {
            dx = point.getX() - maxX;
        }
        int dy = 0;
        if (point.getY() < sw.getY())
        {
            dy = sw.getY() - point.getY();
        }
        else if (point.getY() > maxY)
        {
            dy = point.getY() - maxY;
        }
        return Math.max(dx, dy);
    }

    // =========================================================================
    // Lowerniel Drakan Geometry & Wave Callouts
    // =========================================================================

    public static Direction cardinalDirectionFromBossToPlayer(WorldPoint bossSw, int bossSize, WorldPoint playerTile)
    {
        if (bossSw == null || playerTile == null)
        {
            return Direction.SOUTH;
        }
        double centerX = bossSw.getX() + (Math.max(1, bossSize) - 1) / 2.0;
        double centerY = bossSw.getY() + (Math.max(1, bossSize) - 1) / 2.0;
        double dx = playerTile.getX() - centerX;
        double dy = playerTile.getY() - centerY;
        if (Math.abs(dx) >= Math.abs(dy))
        {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dy >= 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /**
     * Resolves Drakan's cardinal combat axis toward the player without flipping on diagonal corners
     * while Drakan is already facing the player's half-plane.
     */
    public static Direction resolveDrakanCombatAxis(
            WorldPoint bossSw,
            int bossSize,
            int bossOrientation,
            WorldPoint playerTile)
    {
        Direction bossToPlayer = cardinalDirectionFromBossToPlayer(bossSw, bossSize, playerTile);
        if (bossSw == null || playerTile == null)
        {
            return bossToPlayer;
        }
        Direction facing = directionFromOrientation(bossOrientation);
        int size = Math.max(1, bossSize);
        double centerX = bossSw.getX() + (size - 1) / 2.0;
        double centerY = bossSw.getY() + (size - 1) / 2.0;
        double dx = playerTile.getX() - centerX;
        double dy = playerTile.getY() - centerY;
        int[] f = forwardOffset(facing);
        if (dx * f[0] + dy * f[1] > 0.5)
        {
            return facing;
        }
        return bossToPlayer;
    }

    /**
     * Returns Drakan's two front-edge footprint tiles as {@code [drakanRightEdge, drakanLeftEdge]}.
     */
    public static WorldPoint[] drakanFrontEdgeTiles(WorldPoint bossSw, int bossSize, Direction bossAxis)
    {
        if (bossSw == null)
        {
            return new WorldPoint[0];
        }
        int size = Math.max(2, bossSize);
        int max = size - 1;
        Direction axis = bossAxis != null ? bossAxis : Direction.SOUTH;
        switch (axis)
        {
            case NORTH:
                return new WorldPoint[]{
                        offsetTile(bossSw, max, max),
                        offsetTile(bossSw, 0, max)
                };
            case EAST:
                return new WorldPoint[]{
                        offsetTile(bossSw, max, 0),
                        offsetTile(bossSw, max, max)
                };
            case WEST:
                return new WorldPoint[]{
                        offsetTile(bossSw, 0, max),
                        offsetTile(bossSw, 0, 0)
                };
            case SOUTH:
            default:
                return new WorldPoint[]{
                        offsetTile(bossSw, 0, 0),
                        offsetTile(bossSw, max, 0)
                };
        }
    }

    /**
     * Exact single-tile dodge plan for one beat of a Drakan spear combo.
     */
    public static final class DrakanDodgePlan
    {
        private final WorldPoint primarySafeTile;
        private final List<WorldPoint> dangerLaneTiles;
        private final boolean stayAdjacent;
        private final String actionHint;

        public DrakanDodgePlan(
                WorldPoint primarySafeTile,
                List<WorldPoint> dangerLaneTiles,
                boolean stayAdjacent,
                String actionHint)
        {
            this.primarySafeTile = primarySafeTile;
            this.dangerLaneTiles = dangerLaneTiles != null ? dangerLaneTiles : Collections.emptyList();
            this.stayAdjacent = stayAdjacent;
            this.actionHint = actionHint != null ? actionHint : "";
        }

        public WorldPoint getPrimarySafeTile()
        {
            return primarySafeTile;
        }

        public List<WorldPoint> getDangerLaneTiles()
        {
            return dangerLaneTiles;
        }

        public boolean isStayAdjacent()
        {
            return stayAdjacent;
        }

        public String getActionHint()
        {
            return actionHint;
        }
    }

    /**
     * Computes the exact safe tile and danger lane anchored to Drakan's 2x2 front-edge columns.
     */
    public static DrakanDodgePlan computeDrakanDodgePlan(
            WorldPoint bossSw,
            int bossSize,
            Direction bossAxis,
            WorldPoint playerTile,
            DrakanComboStep step,
            boolean invertSides)
    {
        if (bossSw == null || bossAxis == null || playerTile == null || step == null)
        {
            return null;
        }

        int size = Math.max(2, bossSize);
        int[] back = forwardOffset(bossAxis);
        WorldPoint[] frontEdges = drakanFrontEdgeTiles(bossSw, size, bossAxis);
        WorldPoint drakanRightEdge = frontEdges[0];
        WorldPoint drakanLeftEdge = frontEdges[1];

        int playerDepth = (playerTile.getX() - drakanLeftEdge.getX()) * back[0]
                + (playerTile.getY() - drakanLeftEdge.getY()) * back[1];

        if (step == DrakanComboStep.SPIN_SLAM)
        {
            if (playerDepth == 1 && chebyshevDistanceToFootprint(playerTile, bossSw, size) == 1)
            {
                return new DrakanDodgePlan(playerTile, Collections.emptyList(), true, "SLAM: STAY ADJACENT");
            }
            WorldPoint candRight = offsetTile(drakanRightEdge, back[0], back[1]);
            WorldPoint candLeft = offsetTile(drakanLeftEdge, back[0], back[1]);
            int distRight = Math.abs(playerTile.getX() - candRight.getX()) + Math.abs(playerTile.getY() - candRight.getY());
            int distLeft = Math.abs(playerTile.getX() - candLeft.getX()) + Math.abs(playerTile.getY() - candLeft.getY());
            WorldPoint stayTile = distRight <= distLeft ? candRight : candLeft;
            return new DrakanDodgePlan(stayTile, Collections.emptyList(), true, "SLAM: STEP NEXT TO BOSS");
        }

        DrakanComboStep effectiveStep = invertSides
                ? (step == DrakanComboStep.LEFT ? DrakanComboStep.RIGHT : DrakanComboStep.LEFT)
                : step;

        // Verified against live Round 4 combat video: LEFT jab strikes drakanRightEdge (player's left),
        // so the safe column is drakanLeftEdge; RIGHT jab strikes drakanLeftEdge, safe is drakanRightEdge.
        WorldPoint dangerEdge = effectiveStep == DrakanComboStep.LEFT ? drakanRightEdge : drakanLeftEdge;
        WorldPoint safeEdge = effectiveStep == DrakanComboStep.LEFT ? drakanLeftEdge : drakanRightEdge;

        List<WorldPoint> dangerLane = new ArrayList<>(3);
        for (int d = 1; d <= 3; d++)
        {
            dangerLane.add(offsetTile(dangerEdge, back[0] * d, back[1] * d));
        }

        int primaryBackDepth = Math.max(2, playerDepth + 1);
        WorldPoint primarySafeTile = offsetTile(safeEdge, back[0] * primaryBackDepth, back[1] * primaryBackDepth);

        int[] left = leftOffset(bossAxis);
        int lateralDelta = (primarySafeTile.getX() - playerTile.getX()) * left[0]
                + (primarySafeTile.getY() - playerTile.getY()) * left[1];
        String hint = lateralDelta == 0 ? "STRAIGHT BACK" : "DIAGONAL BACK";

        return new DrakanDodgePlan(primarySafeTile, dangerLane, false, hint);
    }

    /**
     * Computes recommended safe dodge tile for a Drakan spear combo step using Drakan's 2x2 columns.
     */
    public static List<WorldPoint> computeDrakanSafeDodgeTiles(
            WorldPoint bossSw,
            int bossSize,
            Direction bossAxis,
            WorldPoint playerTile,
            DrakanComboStep step)
    {
        DrakanDodgePlan plan = computeDrakanDodgePlan(bossSw, bossSize, bossAxis, playerTile, step, false);
        if (plan == null || plan.getPrimarySafeTile() == null)
        {
            return Collections.emptyList();
        }
        return Collections.singletonList(plan.getPrimarySafeTile());
    }

    /**
     * Legacy fallback when only player tile and boss-to-player axis are known.
     */
    public static List<WorldPoint> computeDrakanSafeDodgeTiles(
            WorldPoint playerTile,
            Direction bossToPlayer,
            DrakanComboStep step)
    {
        if (playerTile == null || bossToPlayer == null || step == null)
        {
            return Collections.emptyList();
        }
        if (step == DrakanComboStep.SPIN_SLAM)
        {
            return Collections.singletonList(playerTile);
        }
        int[] back = forwardOffset(bossToPlayer);
        int[] drakanRight = rightOffset(bossToPlayer);
        int[] drakanLeft = leftOffset(bossToPlayer);
        int[] side = step == DrakanComboStep.LEFT ? drakanLeft : drakanRight;
        return Collections.singletonList(offsetTile(playerTile, back[0] + side[0], back[1] + side[1]));
    }

    public static String formatDrakanComboSequence(List<DrakanComboStep> queue)
    {
        if (queue == null || queue.isEmpty())
        {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < queue.size(); i++)
        {
            if (i > 0)
            {
                sb.append(" > ");
            }
            DrakanComboStep step = queue.get(i);
            sb.append(step != null ? step.getShortCode() : "?");
        }
        return sb.toString();
    }

    public static double computeTickWindowFractionRemaining(long elapsedMs, long windowMs)
    {
        if (windowMs <= 0)
        {
            return 0.0;
        }
        double remaining = 1.0 - (double) elapsedMs / (double) windowMs;
        return Math.max(0.0, Math.min(1.0, remaining));
    }

    public static DrakanComboStep inferPostSlamAlternatingStep(DrakanComboStep lastSideStep)
    {
        if (lastSideStep == DrakanComboStep.LEFT)
        {
            return DrakanComboStep.RIGHT;
        }
        if (lastSideStep == DrakanComboStep.RIGHT)
        {
            return DrakanComboStep.LEFT;
        }
        return null;
    }

    public static int computeDrakanBackingSpace(
            WorldPoint playerTile,
            Direction bossToPlayer,
            int maxCheck,
            Predicate<WorldPoint> isWalkable)
    {
        if (playerTile == null || bossToPlayer == null || isWalkable == null || maxCheck <= 0)
        {
            return 0;
        }
        int[] back = forwardOffset(bossToPlayer);
        int free = 0;
        for (int i = 1; i <= maxCheck; i++)
        {
            WorldPoint candidate = offsetTile(playerTile, back[0] * i, back[1] * i);
            if (!isWalkable.test(candidate))
            {
                break;
            }
            free++;
        }
        return free;
    }

    public static final class CleaveZones
    {
        private final Set<WorldPoint> dangerTiles;
        private final Set<WorldPoint> safeTiles;

        public CleaveZones(Set<WorldPoint> dangerTiles, Set<WorldPoint> safeTiles)
        {
            this.dangerTiles = dangerTiles;
            this.safeTiles = safeTiles;
        }

        public Set<WorldPoint> getDangerTiles()
        {
            return dangerTiles;
        }

        public Set<WorldPoint> getSafeTiles()
        {
            return safeTiles;
        }
    }

    public static CleaveZones computeDrakanCleaveZones(
            WorldPoint bossSw,
            int bossSize,
            Direction bossFacing,
            DrakanCleaveType type)
    {
        if (bossSw == null || bossFacing == null || type == null || type == DrakanCleaveType.NONE)
        {
            return new CleaveZones(Collections.emptySet(), Collections.emptySet());
        }

        int size = Math.max(1, bossSize);
        int[] fwd = forwardOffset(bossFacing);
        int[] back = backwardOffset(bossFacing);
        int[] left = leftOffset(bossFacing);
        int[] right = rightOffset(bossFacing);

        Set<WorldPoint> danger = new LinkedHashSet<>();
        Set<WorldPoint> safe = new LinkedHashSet<>();

        List<WorldPoint> frontEdge = edgeTiles(bossSw, size, fwd);
        List<WorldPoint> backEdge = edgeTiles(bossSw, size, back);
        List<WorldPoint> leftEdge = edgeTiles(bossSw, size, left);
        List<WorldPoint> rightEdge = edgeTiles(bossSw, size, right);

        if (type == DrakanCleaveType.FRONT_BACK_STAB)
        {
            // 2x3 AoE in front and behind boss; step to left or right flank
            addExactStrip(danger, frontEdge, fwd, 3);
            addExactStrip(danger, backEdge, back, 3);
            addFlankSafe(safe, leftEdge, left);
            addFlankSafe(safe, rightEdge, right);
        }
        else
        {
            // Semicircle sweep hits front and sides; run behind Drakan
            addStrip(danger, frontEdge, fwd, left, right, 3);
            addStrip(danger, leftEdge, left, fwd, back, 2);
            addStrip(danger, rightEdge, right, fwd, back, 2);
            addFlankSafe(safe, backEdge, back);
        }

        danger.removeAll(safe);
        return new CleaveZones(danger, safe);
    }

    private static List<WorldPoint> edgeTiles(WorldPoint sw, int size, int[] dirOffset)
    {
        List<WorldPoint> tiles = new ArrayList<>();
        for (int dx = 0; dx < size; dx++)
        {
            for (int dy = 0; dy < size; dy++)
            {
                boolean include = (dirOffset[0] > 0 && dx == size - 1)
                        || (dirOffset[0] < 0 && dx == 0)
                        || (dirOffset[1] > 0 && dy == size - 1)
                        || (dirOffset[1] < 0 && dy == 0);
                if (include)
                {
                    tiles.add(offsetTile(sw, dx, dy));
                }
            }
        }
        return tiles;
    }

    private static void addExactStrip(Set<WorldPoint> target, List<WorldPoint> edge, int[] out, int depth)
    {
        for (WorldPoint e : edge)
        {
            for (int d = 1; d <= depth; d++)
            {
                target.add(offsetTile(e, out[0] * d, out[1] * d));
            }
        }
    }

    private static void addStrip(
            Set<WorldPoint> target,
            List<WorldPoint> edge,
            int[] out,
            int[] sideA,
            int[] sideB,
            int depth)
    {
        for (WorldPoint e : edge)
        {
            for (int d = 1; d <= depth; d++)
            {
                WorldPoint center = offsetTile(e, out[0] * d, out[1] * d);
                target.add(center);
                target.add(offsetTile(center, sideA[0], sideA[1]));
                target.add(offsetTile(center, sideB[0], sideB[1]));
            }
        }
    }

    private static void addFlankSafe(Set<WorldPoint> target, List<WorldPoint> edge, int[] out)
    {
        for (WorldPoint e : edge)
        {
            target.add(offsetTile(e, out[0], out[1]));
            target.add(offsetTile(e, out[0] * 2, out[1] * 2));
        }
    }

    public static String getDrakanPhase2WaveCallout(int zeroBasedIndex)
    {
        if (zeroBasedIndex < 0 || zeroBasedIndex >= DRAKAN_PHASE_2_WAVE_SEQUENCE.length)
        {
            return "WATCH WAVES";
        }
        return DRAKAN_PHASE_2_WAVE_SEQUENCE[zeroBasedIndex];
    }

    /**
     * In Phase 3, Drakan spawns briefly at initialSpawnDir before rotating 90 degrees to lunge.
     * Moving 2-5 tiles toward initialSpawnDir moves perpendicular to the final attack lane.
     */
    public static List<WorldPoint> computeDrakanPhase3DashDodgeTiles(WorldPoint playerTile, Direction initialSpawnDir)
    {
        if (playerTile == null || initialSpawnDir == null)
        {
            return Collections.emptyList();
        }
        int[] offset = forwardOffset(initialSpawnDir);
        List<WorldPoint> tiles = new ArrayList<>();
        for (int dist = 2; dist <= 5; dist++)
        {
            tiles.add(offsetTile(playerTile, offset[0] * dist, offset[1] * dist));
        }
        return tiles;
    }

    // =========================================================================
    // Wyrd (Safalaan) Mechanics
    // =========================================================================

    /**
     * Moves exactly 1 tile to the opposite side of the arm that Wyrd punched with.
     */
    public static WorldPoint computeWyrdDoubleSlamSafeTile(
            WorldPoint playerTile,
            Direction wyrdFacing,
            WyrdArm slammedArm)
    {
        if (playerTile == null || wyrdFacing == null || slammedArm == null)
        {
            return null;
        }
        int[] move = slammedArm == WyrdArm.RIGHT ? leftOffset(wyrdFacing) : rightOffset(wyrdFacing);
        return offsetTile(playerTile, move[0], move[1]);
    }

    /**
     * Finds safe reachable tiles away from Wyrd that avoid active blood pools during Bloody Screech.
     */
    public static List<WorldPoint> computeWyrdBloodyScreechEscapeTiles(
            WorldPoint playerTile,
            WorldPoint wyrdSw,
            int wyrdSize,
            Set<WorldPoint> bloodPools,
            Predicate<WorldPoint> isWalkable)
    {
        if (playerTile == null || wyrdSw == null)
        {
            return Collections.emptyList();
        }
        Set<WorldPoint> pools = bloodPools != null ? bloodPools : Collections.emptySet();
        int currentDist = chebyshevDistanceToFootprint(playerTile, wyrdSw, wyrdSize);

        Queue<WorldPoint> queue = new ArrayDeque<>();
        Set<WorldPoint> visited = new HashSet<>();
        queue.add(playerTile);
        visited.add(playerTile);

        List<WorldPoint> candidates = new ArrayList<>();
        int[] dxs = {0, 1, -1, 0, 1, -1, 1, -1};
        int[] dys = {1, 0, 0, -1, 1, 1, -1, -1};

        while (!queue.isEmpty() && visited.size() < 260)
        {
            WorldPoint cur = queue.poll();
            int dist = chebyshevDistanceToFootprint(cur, wyrdSw, wyrdSize);
            if (!cur.equals(playerTile) && dist >= Math.max(4, currentDist + 2) && !pools.contains(cur))
            {
                candidates.add(cur);
                if (candidates.size() >= 6)
                {
                    break;
                }
            }

            for (int i = 0; i < dxs.length; i++)
            {
                WorldPoint next = offsetTile(cur, dxs[i], dys[i]);
                if (visited.contains(next))
                {
                    continue;
                }
                if (chebyshevDistanceToFootprint(next, wyrdSw, wyrdSize) > 10)
                {
                    continue;
                }
                if (pools.contains(next))
                {
                    continue;
                }
                if (isWalkable != null && !isWalkable.test(next))
                {
                    continue;
                }
                visited.add(next);
                queue.add(next);
            }
        }
        return candidates;
    }

    // =========================================================================
    // Sotfa Forest & Daeyalt Refinery Geometry
    // =========================================================================

    public static MaxillaThreatLevel classifyMaxillaThreat(
            WorldPoint playerTile,
            WorldPoint beastSw,
            int beastSize,
            boolean runEnabled)
    {
        int dist = chebyshevDistanceToFootprint(playerTile, beastSw, beastSize);
        if (dist <= 1)
        {
            return MaxillaThreatLevel.IMMEDIATE_KNOCKDOWN;
        }
        if (dist <= 2)
        {
            return MaxillaThreatLevel.WALK_HEARD;
        }
        if (dist <= 9 && runEnabled)
        {
            return MaxillaThreatLevel.RUN_HEARD;
        }
        return MaxillaThreatLevel.SAFE;
    }

    public static WorldPoint computeBloodSerpentWrangleTile(WorldPoint serpentTile, int orientation)
    {
        if (serpentTile == null)
        {
            return null;
        }
        int[] back = backwardOffset(directionFromOrientation(orientation));
        return offsetTile(serpentTile, back[0], back[1]);
    }

    public static WorldPoint computeBloodSerpentBiteTile(WorldPoint serpentTile, int orientation)
    {
        if (serpentTile == null)
        {
            return null;
        }
        int[] fwd = forwardOffset(directionFromOrientation(orientation));
        return offsetTile(serpentTile, fwd[0], fwd[1]);
    }

    public static Set<WorldPoint> computeBloodOrbDangerTiles(WorldPoint orbTile, int chebyshevRadius)
    {
        if (orbTile == null || chebyshevRadius < 0)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> tiles = new LinkedHashSet<>();
        for (int dx = -chebyshevRadius; dx <= chebyshevRadius; dx++)
        {
            for (int dy = -chebyshevRadius; dy <= chebyshevRadius; dy++)
            {
                tiles.add(offsetTile(orbTile, dx, dy));
            }
        }
        return tiles;
    }

    // =========================================================================
    // Pure Prayer & Weapon Style Decision Helpers
    // =========================================================================

    public static OverheadDirective resolveOverheadDirective(
            BloodMoonRisesEncounter encounter,
            boolean screechActive,
            boolean drakanMagicIncoming,
            boolean drakanInInterludeNoMelee,
            boolean wyrdRangedStrategy,
            ToBWave tobWave,
            CombatStyle vasiliasStyle,
            boolean theatreHasMagicNylocas,
            boolean theatreHasRangedNylocas,
            boolean venatorInMeleeRange)
    {
        if (encounter == null || encounter == BloodMoonRisesEncounter.NONE)
        {
            return OverheadDirective.NONE;
        }

        if (screechActive)
        {
            return OverheadDirective.FORCE_OFF_SCREECH;
        }

        switch (encounter)
        {
            case DEFENDING_IVAN:
            case CROMBWICK_MANOR:
            case PATERDOMUS_MONKS:
                return OverheadDirective.PROTECT_MELEE;
            case DAEYALT_REFINERY:
                return OverheadDirective.PROTECT_MAGIC;
            case CASTLE_DRAKAN_HAZARDS:
                return venatorInMeleeRange ? OverheadDirective.PROTECT_MELEE : OverheadDirective.PROTECT_RANGED;
            case DRAKAN_FIGHT:
                if (drakanMagicIncoming)
                {
                    return OverheadDirective.PROTECT_MAGIC;
                }
                if (drakanInInterludeNoMelee)
                {
                    return OverheadDirective.NONE;
                }
                return OverheadDirective.PROTECT_MELEE;
            case WYRD_FIGHT:
                return wyrdRangedStrategy ? OverheadDirective.NONE : OverheadDirective.PROTECT_MELEE;
            case THEATRE_GAUNTLET:
                if (tobWave == ToBWave.MAIDEN)
                {
                    return OverheadDirective.PROTECT_MAGIC;
                }
                if (tobWave == ToBWave.VASILIAS)
                {
                    if (vasiliasStyle == CombatStyle.MAGIC)
                    {
                        return OverheadDirective.PROTECT_MAGIC;
                    }
                    if (vasiliasStyle == CombatStyle.RANGED)
                    {
                        return OverheadDirective.PROTECT_RANGED;
                    }
                    return OverheadDirective.PROTECT_MELEE;
                }
                if (theatreHasMagicNylocas)
                {
                    return OverheadDirective.PROTECT_MAGIC;
                }
                if (theatreHasRangedNylocas)
                {
                    return OverheadDirective.PROTECT_RANGED;
                }
                return OverheadDirective.PROTECT_MELEE;
            case SOTFA_FOREST:
            case DRAKANS_SIEGE:
            case SANGVESTI_PURSUIT:
            default:
                return OverheadDirective.NONE;
        }
    }

    public static Prayer directiveToPrayer(OverheadDirective directive)
    {
        if (directive == null)
        {
            return null;
        }
        switch (directive)
        {
            case PROTECT_MELEE:
                return Prayer.PROTECT_FROM_MELEE;
            case PROTECT_RANGED:
                return Prayer.PROTECT_FROM_MISSILES;
            case PROTECT_MAGIC:
                return Prayer.PROTECT_FROM_MAGIC;
            default:
                return null;
        }
    }

    public static Rs2PrayerEnum toRs2PrayerEnum(Prayer prayer)
    {
        if (prayer == null)
        {
            return null;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return Rs2PrayerEnum.PROTECT_MAGIC;
            case PROTECT_FROM_MISSILES:
                return Rs2PrayerEnum.PROTECT_RANGE;
            case PROTECT_FROM_MELEE:
                return Rs2PrayerEnum.PROTECT_MELEE;
            default:
                return null;
        }
    }

    public static CombatStyle classifyWeaponStyle(String weaponName)
    {
        if (weaponName == null || weaponName.isEmpty())
        {
            return null;
        }
        String lower = weaponName.toLowerCase(Locale.ROOT);
        if (lower.contains("staff")
                || lower.contains("wand")
                || lower.contains("trident")
                || lower.contains("sanguinesti")
                || lower.contains("shadow")
                || lower.contains("sceptre")
                || lower.contains("eye of ayak")
                || lower.contains("crozier")
                || lower.contains("iban"))
        {
            return CombatStyle.MAGIC;
        }
        if (lower.contains("blowpipe")
                || lower.contains("bow")
                || lower.contains("crossbow")
                || lower.contains("ballista")
                || lower.contains("dart")
                || lower.contains("knife")
                || lower.contains("chinchompa")
                || lower.contains("spine")
                || lower.contains("stake")
                || lower.contains("atlatl")
                || lower.contains("hunter"))
        {
            return CombatStyle.RANGED;
        }
        if (lower.contains("flail")
                || lower.contains("sunspear")
                || lower.contains("whip")
                || lower.contains("scythe")
                || lower.contains("fang")
                || lower.contains("blade")
                || lower.contains("sword")
                || lower.contains("rapier")
                || lower.contains("mace")
                || lower.contains("halberd")
                || lower.contains("claws")
                || lower.contains("axe")
                || lower.contains("tentacle")
                || lower.contains("event rpg")
                || lower.contains("ham joint")
                || lower.contains("scimitar")
                || lower.contains("maul"))
        {
            return CombatStyle.MELEE;
        }
        return null;
    }

    public static CombatStyle resolveOffensiveStyle(
            OffensivePrayerStyle configStyle,
            BloodMoonRisesEncounter encounter,
            ToBWave tobWave,
            CombatStyle vasiliasStyle,
            String equippedWeaponName)
    {
        if (configStyle != null && configStyle != OffensivePrayerStyle.AUTO)
        {
            switch (configStyle)
            {
                case MELEE:
                    return CombatStyle.MELEE;
                case RANGED:
                    return CombatStyle.RANGED;
                case MAGIC:
                    return CombatStyle.MAGIC;
                default:
                    break;
            }
        }

        CombatStyle weaponStyle = classifyWeaponStyle(equippedWeaponName);
        if (weaponStyle != null)
        {
            return weaponStyle;
        }

        if (encounter == BloodMoonRisesEncounter.THEATRE_GAUNTLET)
        {
            if (tobWave == ToBWave.VASILIAS && vasiliasStyle != null)
            {
                return vasiliasStyle;
            }
            if (tobWave == ToBWave.MAIDEN)
            {
                return CombatStyle.RANGED;
            }
        }

        return CombatStyle.MELEE;
    }

    public static boolean canTogglePrayerThisTick(int currentTick, int lastToggleTick)
    {
        return currentTick > lastToggleTick;
    }
}
