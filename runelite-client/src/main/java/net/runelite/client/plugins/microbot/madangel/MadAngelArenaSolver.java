package net.runelite.client.plugins.microbot.madangel;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure, stateless arena geometry solver for Mad Angel's 3x3 footprint, Sweep cleave lanes,
 * wall-blocked inside-footprint dodge fallback, and Blast bounce tiles.
 */
public final class MadAngelArenaSolver
{
    private MadAngelArenaSolver()
    {
    }

    public enum CardinalFacing
    {
        /** +Y */
        NORTH(0, 1, 1, 0),
        /** -Y */
        SOUTH(0, -1, -1, 0),
        /** +X */
        EAST(1, 0, 0, -1),
        /** -X */
        WEST(-1, 0, 0, 1);

        final int forwardX;
        final int forwardY;
        final int rightX;
        final int rightY;

        CardinalFacing(int forwardX, int forwardY, int rightX, int rightY)
        {
            this.forwardX = forwardX;
            this.forwardY = forwardY;
            this.rightX = rightX;
            this.rightY = rightY;
        }
    }

    public enum SweepSide
    {
        LEFT,
        RIGHT;

        public SweepSide opposite()
        {
            return this == LEFT ? RIGHT : LEFT;
        }
    }

    public enum SweepDodgeResult
    {
        PUNISH_SAFE,
        BEHIND_WINGS_SAFE,
        DANGER
    }

    @Value
    public static class SweepZoneSolution
    {
        WorldPoint bossSw;
        CardinalFacing facing;
        SweepSide cleavedSide;
        Set<WorldPoint> bossFootprint;
        Set<WorldPoint> dangerTiles;
        Set<WorldPoint> punishSafeTiles;
        WorldPoint insideFootprintFallbackTile;
        Set<WorldPoint> behindWingsSafeTiles;
        boolean bossTouchingWall;
    }

    /**
     * Snaps OSRS actor orientation (0=S, 512=W, 1024=N, 1536=E) to nearest cardinal direction.
     */
    public static CardinalFacing snapOrientation(int osrsOrientation)
    {
        int normalized = ((osrsOrientation % 2048) + 2048) % 2048;
        if (normalized >= 256 && normalized < 768)
        {
            return CardinalFacing.WEST;
        }
        if (normalized >= 768 && normalized < 1280)
        {
            return CardinalFacing.NORTH;
        }
        if (normalized >= 1280 && normalized < 1792)
        {
            return CardinalFacing.EAST;
        }
        return CardinalFacing.SOUTH;
    }

    /**
     * Determines the cleaved side when a Sweep begins.
     * Primary rule: Mad Angel cleaves the side the player occupied at windup start.
     * Dead-center fallback uses animation polarity (flipped by {@code invertSweepSideMapping}).
     */
    public static SweepSide resolveInitialCleavedSide(
            WorldPoint bossSw,
            CardinalFacing facing,
            WorldPoint playerTile,
            Boolean animIndicatesRight,
            boolean invertSweepSideMapping)
    {
        if (bossSw != null && facing != null && playerTile != null)
        {
            int centerX = bossSw.getX() + 1;
            int centerY = bossSw.getY() + 1;
            int dx = playerTile.getX() - centerX;
            int dy = playerTile.getY() - centerY;
            int lateralDot = dx * facing.rightX + dy * facing.rightY;
            if (lateralDot > 0)
            {
                return SweepSide.RIGHT;
            }
            if (lateralDot < 0)
            {
                return SweepSide.LEFT;
            }
        }
        boolean isRight = animIndicatesRight == null || animIndicatesRight;
        if (invertSweepSideMapping)
        {
            isRight = !isRight;
        }
        return isRight ? SweepSide.RIGHT : SweepSide.LEFT;
    }

    /**
     * Computes 3x3 boss footprint, cleaved danger tiles, opposite-side Enhanced Punish tiles,
     * behind-wings safe tiles, and the inside-footprint fallback tile when walls block the safe side.
     */
    public static SweepZoneSolution computeSweepZones(
            WorldPoint bossSw,
            CardinalFacing facing,
            SweepSide cleavedSide,
            Predicate<WorldPoint> isBlockedWall)
    {
        if (bossSw == null || facing == null || cleavedSide == null)
        {
            return new SweepZoneSolution(
                    bossSw,
                    facing,
                    cleavedSide,
                    Collections.emptySet(),
                    Collections.emptySet(),
                    Collections.emptySet(),
                    null,
                    Collections.emptySet(),
                    false
            );
        }

        Predicate<WorldPoint> blocked = isBlockedWall != null ? isBlockedWall : p -> false;
        int bx = bossSw.getX();
        int by = bossSw.getY();
        int plane = bossSw.getPlane();
        int centerX = bx + 1;
        int centerY = by + 1;

        Set<WorldPoint> bossFootprint = new LinkedHashSet<>(9);
        for (int x = bx; x <= bx + 2; x++)
        {
            for (int y = by; y <= by + 2; y++)
            {
                bossFootprint.add(new WorldPoint(x, y, plane));
            }
        }

        int dangerDirX = cleavedSide == SweepSide.RIGHT ? facing.rightX : -facing.rightX;
        int dangerDirY = cleavedSide == SweepSide.RIGHT ? facing.rightY : -facing.rightY;
        int safeDirX = -dangerDirX;
        int safeDirY = -dangerDirY;

        // Check whether any outer melee-ring tile around the 3x3 footprint is wall-blocked
        boolean bossTouchingWall = false;
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dy = -2; dy <= 2; dy++)
            {
                if (Math.max(Math.abs(dx), Math.abs(dy)) != 2)
                {
                    continue;
                }
                if (blocked.test(new WorldPoint(centerX + dx, centerY + dy, plane)))
                {
                    bossTouchingWall = true;
                    break;
                }
            }
            if (bossTouchingWall)
            {
                break;
            }
        }

        // Front 3 tiles + cleaved side 3 tiles + cleaved-front corner
        Set<WorldPoint> dangerTiles = new LinkedHashSet<>(8);
        for (int s = -1; s <= 1; s++)
        {
            // Front edge (distance 2 forward)
            dangerTiles.add(new WorldPoint(
                    centerX + 2 * facing.forwardX + s * facing.rightX,
                    centerY + 2 * facing.forwardY + s * facing.rightY,
                    plane
            ));
            // Cleaved side (distance 2 toward cleaved side)
            dangerTiles.add(new WorldPoint(
                    centerX + 2 * dangerDirX + s * facing.forwardX,
                    centerY + 2 * dangerDirY + s * facing.forwardY,
                    plane
            ));
        }
        // Cleaved-front diagonal corner
        dangerTiles.add(new WorldPoint(
                centerX + 2 * facing.forwardX + 2 * dangerDirX,
                centerY + 2 * facing.forwardY + 2 * dangerDirY,
                plane
        ));

        // Opposite-side 3 adjacent melee tiles grant Enhanced Punish (100% acc, 50% min hit floor)
        Set<WorldPoint> punishSafeTiles = new LinkedHashSet<>(3);
        for (int s = -1; s <= 1; s++)
        {
            WorldPoint candidate = new WorldPoint(
                    centerX + 2 * safeDirX + s * facing.forwardX,
                    centerY + 2 * safeDirY + s * facing.forwardY,
                    plane
            );
            if (!blocked.test(candidate))
            {
                punishSafeTiles.add(candidate);
            }
        }

        // If wall blocks all 3 outer opposite-side tiles, player can step INSIDE her 3x3 middle-edge tile
        WorldPoint insideFootprintFallbackTile = null;
        if (punishSafeTiles.isEmpty())
        {
            insideFootprintFallbackTile = new WorldPoint(
                    centerX + safeDirX,
                    centerY + safeDirY,
                    plane
            );
        }

        // Behind wings (2 tiles past back edge = distance 3 backward from center) — safe, no buff
        Set<WorldPoint> behindWingsSafeTiles = new LinkedHashSet<>(3);
        for (int s = -1; s <= 1; s++)
        {
            WorldPoint candidate = new WorldPoint(
                    centerX - 3 * facing.forwardX + s * facing.rightX,
                    centerY - 3 * facing.forwardY + s * facing.rightY,
                    plane
            );
            if (!blocked.test(candidate))
            {
                behindWingsSafeTiles.add(candidate);
            }
        }

        return new SweepZoneSolution(
                bossSw,
                facing,
                cleavedSide,
                Collections.unmodifiableSet(bossFootprint),
                Collections.unmodifiableSet(dangerTiles),
                Collections.unmodifiableSet(punishSafeTiles),
                insideFootprintFallbackTile,
                Collections.unmodifiableSet(behindWingsSafeTiles),
                bossTouchingWall
        );
    }

    /**
     * Evaluates whether the player's current tile qualifies for Enhanced Punish, Behind-Wings Safe, or Danger.
     */
    public static SweepDodgeResult evaluateSweepDodge(WorldPoint playerTile, SweepZoneSolution solution)
    {
        if (playerTile == null || solution == null)
        {
            return SweepDodgeResult.DANGER;
        }
        if (solution.getPunishSafeTiles().contains(playerTile))
        {
            return SweepDodgeResult.PUNISH_SAFE;
        }
        if (solution.getInsideFootprintFallbackTile() != null
                && solution.getInsideFootprintFallbackTile().equals(playerTile))
        {
            return SweepDodgeResult.PUNISH_SAFE;
        }
        if (solution.getBehindWingsSafeTiles().contains(playerTile))
        {
            return SweepDodgeResult.BEHIND_WINGS_SAFE;
        }
        if (solution.getDangerTiles().contains(playerTile))
        {
            return SweepDodgeResult.DANGER;
        }
        return SweepDodgeResult.BEHIND_WINGS_SAFE;
    }

    public static boolean isOnBlastBounceTile(WorldPoint playerTile, WorldPoint blastTarget)
    {
        return playerTile != null && blastTarget != null
                && playerTile.getPlane() == blastTarget.getPlane()
                && playerTile.getX() == blastTarget.getX()
                && playerTile.getY() == blastTarget.getY();
    }

    public static int chebyshevDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null || a.getPlane() != b.getPlane())
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }
}
