package net.runelite.client.plugins.microbot.cox.rooms;

import lombok.Builder;
import lombok.Value;
import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, stateless template-coordinate geometry and safe-tile solver for Great Olm
 * in canonical region {@code 12889} ({@code X = 3228..3237, Y = 5731..5749, plane = 0}).
 * Automatically mirrors all head-turning, 3:0 Mage, 4:1 Melee, and Team markers around the
 * chamber center {@code (3232.5, 5740.0)} when Olm spawns on the West vs East wall.
 */
public final class OlmArenaSolver
{
    public static final int FLOOR_MIN_X = 3228;
    public static final int FLOOR_MAX_X = 3237;
    public static final int FLOOR_MIN_Y = 5731;
    public static final int FLOOR_MAX_Y = 5749;
    public static final int PLANE = CoxConstants.OLM_TEMPLATE_PLANE;

    public enum OlmSide
    {
        EAST,
        WEST
    }

    public enum HeadFacing
    {
        MAGE_SIDE,
        MIDDLE,
        MELEE_SIDE
    }

    public enum OlmCyclePhase
    {
        AUTO_1("Auto 1"),
        EMPTY_1("Null 1"),
        AUTO_2("Auto 2"),
        CRYSTAL_BURST("Crystal Burst"),
        AUTO_3("Auto 3"),
        EMPTY_2("Null 2"),
        AUTO_4("Auto 4"),
        LIGHTNING("Lightning"),
        AUTO_5("Auto 5"),
        EMPTY_3("Null 3"),
        AUTO_6("Auto 6"),
        TELEPORT("Teleport / Heal");

        private final String label;

        OlmCyclePhase(String label)
        {
            this.label = label;
        }

        public String getLabel()
        {
            return label;
        }
    }

    @Value
    public static class TileMarker
    {
        WorldPoint tile;
        String label;
        MarkerRole role;
    }

    public enum MarkerRole
    {
        TURN_MELEE,
        TURN_MID,
        TURN_MAGE,
        MELEE_4_1_THUMB,
        MAGE_3_0_RUN,
        HEAL_POOL,
        SAFE_DODGE
    }

    @Value
    @Builder
    public static class OlmArenaState
    {
        OlmSide side;
        HeadFacing headFacing;
        CoxConfig.OlmMethod method;
        boolean headPhase;
        boolean mageHandAlive;
        boolean meleeHandAlive;
        WorldPoint playerTile;
        @Builder.Default
        Set<WorldPoint> acidPools = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> crystalSpikes = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> fallingCrystalCenters = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> crystalBombCenters = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> lightningTiles = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> fireWallTiles = Collections.emptySet();
        @Builder.Default
        Set<WorldPoint> healPoolTiles = Collections.emptySet();
    }

    @Value
    @Builder
    public static class OlmArenaSolution
    {
        Set<WorldPoint> dangerTiles;
        List<TileMarker> headTurnMarkers;
        List<TileMarker> cycleMarkers;
        WorldPoint primaryRecommendedTile;
        String primaryLabel;
        boolean playerInDanger;
        WorldPoint safeDodgeTile;
        WorldPoint activeHealPoolTile;
        String movementInstruction;
    }

    private OlmArenaSolver()
    {
    }

    public static WorldPoint mirrorEastToWest(WorldPoint eastPoint)
    {
        if (eastPoint == null)
        {
            return null;
        }
        return new WorldPoint(6465 - eastPoint.getX(), 11480 - eastPoint.getY(), eastPoint.getPlane());
    }

    public static WorldPoint orient(WorldPoint eastCanonical, OlmSide side)
    {
        return side == OlmSide.WEST ? mirrorEastToWest(eastCanonical) : eastCanonical;
    }

    public static boolean isWalkableArenaTile(WorldPoint p)
    {
        return p != null
                && p.getPlane() == PLANE
                && p.getX() >= FLOOR_MIN_X && p.getX() <= FLOOR_MAX_X
                && p.getY() >= FLOOR_MIN_Y && p.getY() <= FLOOR_MAX_Y;
    }

    public static OlmSide detectSideFromHeadTemplateX(int headTemplateX)
    {
        return headTemplateX >= 3233 ? OlmSide.EAST : OlmSide.WEST;
    }

    public static Prayer resolveOverheadPrayer(Prayer activeSpherePrayer, Prayer lastAutoPrayer)
    {
        if (activeSpherePrayer != null)
        {
            return activeSpherePrayer;
        }
        return lastAutoPrayer != null ? lastAutoPrayer : Prayer.PROTECT_FROM_MAGIC;
    }

    public static Set<WorldPoint> buildDangerTiles(OlmArenaState state)
    {
        if (state == null)
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> danger = new HashSet<>();
        if (state.getAcidPools() != null)
        {
            danger.addAll(state.getAcidPools());
        }
        if (state.getCrystalSpikes() != null)
        {
            danger.addAll(state.getCrystalSpikes());
        }
        if (state.getLightningTiles() != null)
        {
            danger.addAll(state.getLightningTiles());
        }
        if (state.getFireWallTiles() != null)
        {
            danger.addAll(state.getFireWallTiles());
        }
        if (state.getFallingCrystalCenters() != null)
        {
            for (WorldPoint center : state.getFallingCrystalCenters())
            {
                addSquare(danger, center, 1);
            }
        }
        if (state.getCrystalBombCenters() != null)
        {
            for (WorldPoint center : state.getCrystalBombCenters())
            {
                addSquare(danger, center, 2);
            }
        }
        return danger;
    }

    private static void addSquare(Set<WorldPoint> out, WorldPoint center, int radius)
    {
        if (center == null)
        {
            return;
        }
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                WorldPoint tile = new WorldPoint(center.getX() + dx, center.getY() + dy, center.getPlane());
                if (isWalkableArenaTile(tile))
                {
                    out.add(tile);
                }
            }
        }
    }

    public static List<TileMarker> getHeadTurnMarkers(OlmSide side)
    {
        List<TileMarker> markers = new ArrayList<>(9);
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5734, PLANE), side), "Turn Melee", MarkerRole.TURN_MELEE));
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5739, PLANE), side), "Turn Mid (S)", MarkerRole.TURN_MID));
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5741, PLANE), side), "Turn Mid (N)", MarkerRole.TURN_MID));
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5746, PLANE), side), "Turn Mage", MarkerRole.TURN_MAGE));

        markers.add(new TileMarker(orient(new WorldPoint(3228, 5734, PLANE), side), "Turn Melee (Far)", MarkerRole.TURN_MELEE));
        markers.add(new TileMarker(orient(new WorldPoint(3228, 5739, PLANE), side), "Turn Mid (Far S)", MarkerRole.TURN_MID));
        markers.add(new TileMarker(orient(new WorldPoint(3228, 5741, PLANE), side), "Turn Mid (Far N)", MarkerRole.TURN_MID));
        markers.add(new TileMarker(orient(new WorldPoint(3228, 5746, PLANE), side), "Turn Mage (Far)", MarkerRole.TURN_MAGE));
        return markers;
    }

    public static List<TileMarker> getCycleMarkers(OlmSide side, CoxConfig.OlmMethod method)
    {
        List<TileMarker> markers = new ArrayList<>(6);
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5737, PLANE), side), "4:1 Thumb", MarkerRole.MELEE_4_1_THUMB));
        markers.add(new TileMarker(orient(new WorldPoint(3237, 5734, PLANE), side), "Pinky", MarkerRole.TURN_MELEE));
        markers.add(new TileMarker(orient(new WorldPoint(3233, 5741, PLANE), side), "3:0 Mid", MarkerRole.MAGE_3_0_RUN));
        markers.add(new TileMarker(orient(new WorldPoint(3228, 5741, PLANE), side), "3:0 North", MarkerRole.MAGE_3_0_RUN));
        markers.add(new TileMarker(orient(new WorldPoint(3228, 5746, PLANE), side), "3:0 Mage Far", MarkerRole.MAGE_3_0_RUN));
        if (method == CoxConfig.OlmMethod.SOLO_1_0_MELEE)
        {
            markers.add(new TileMarker(orient(new WorldPoint(3237, 5741, PLANE), side), "1:0 Mid", MarkerRole.TURN_MID));
        }
        return markers;
    }

    public static OlmArenaSolution solve(OlmArenaState state)
    {
        if (state == null)
        {
            return OlmArenaSolution.builder()
                    .dangerTiles(Collections.emptySet())
                    .headTurnMarkers(Collections.emptyList())
                    .cycleMarkers(Collections.emptyList())
                    .movementInstruction("Enter Olm arena")
                    .build();
        }

        OlmSide side = state.getSide() != null ? state.getSide() : OlmSide.EAST;
        CoxConfig.OlmMethod method = state.getMethod() != null ? state.getMethod() : CoxConfig.OlmMethod.SOLO_3_0_AND_4_1;
        HeadFacing facing = state.getHeadFacing() != null ? state.getHeadFacing() : HeadFacing.MIDDLE;

        Set<WorldPoint> dangerTiles = buildDangerTiles(state);
        List<TileMarker> headTurnMarkers = getHeadTurnMarkers(side);
        List<TileMarker> cycleMarkers = getCycleMarkers(side, method);

        WorldPoint playerTile = state.getPlayerTile();
        boolean playerInDanger = playerTile != null && dangerTiles.contains(playerTile);

        // 1. Phase 4 Healing Pool priority
        WorldPoint activeHealPool = pickClosestSafePool(state.getHealPoolTiles(), dangerTiles, playerTile);
        if (activeHealPool != null)
        {
            WorldPoint safeDodge = playerInDanger ? findNearestSafeTile(playerTile, dangerTiles, 5) : null;
            return OlmArenaSolution.builder()
                    .dangerTiles(dangerTiles)
                    .headTurnMarkers(headTurnMarkers)
                    .cycleMarkers(cycleMarkers)
                    .primaryRecommendedTile(activeHealPool)
                    .primaryLabel("STAND: HEAL POOL")
                    .playerInDanger(playerInDanger)
                    .safeDodgeTile(safeDodge)
                    .activeHealPoolTile(activeHealPool)
                    .movementInstruction("Stand on blue Healing Pool to prevent Olm heal!")
                    .build();
        }

        // 2. Method-specific head-turn & cycle guidance
        WorldPoint idealTile;
        String idealLabel;
        String instruction;

        if (state.isHeadPhase())
        {
            if (facing == HeadFacing.MAGE_SIDE)
            {
                idealTile = orient(new WorldPoint(3237, 5739, PLANE), side);
                idealLabel = "HEAD: RUN MID/MELEE";
                instruction = "Head facing Mage: run to Mid/Melee tile to turn head";
            }
            else if (facing == HeadFacing.MELEE_SIDE)
            {
                idealTile = orient(new WorldPoint(3237, 5746, PLANE), side);
                idealLabel = "HEAD: RUN MAGE";
                instruction = "Head facing Melee: run to Mage tile to skip attacks";
            }
            else
            {
                idealTile = orient(new WorldPoint(3237, 5734, PLANE), side);
                idealLabel = "HEAD: TURN SIDE";
                instruction = "Head phase: hit head and run across center to turn head";
            }
        }
        else if (method == CoxConfig.OlmMethod.TEAM_HEAD_RUNNER)
        {
            if (facing == HeadFacing.MAGE_SIDE)
            {
                idealTile = orient(new WorldPoint(3237, 5734, PLANE), side);
                idealLabel = "TURN MELEE";
                instruction = "Head Runner: stand on Melee tile until Olm turns Right";
            }
            else if (facing == HeadFacing.MELEE_SIDE)
            {
                idealTile = orient(new WorldPoint(3237, 5746, PLANE), side);
                idealLabel = "TURN MAGE";
                instruction = "Head Runner: run to Mage tile until Olm turns Left";
            }
            else
            {
                idealTile = orient(new WorldPoint(3237, 5746, PLANE), side);
                idealLabel = "RUN MAGE";
                instruction = "Head Runner: step to Mage side to pull head off middle";
            }
        }
        else if (method == CoxConfig.OlmMethod.TEAM_MAGE_SKIP)
        {
            if (facing == HeadFacing.MAGE_SIDE)
            {
                idealTile = orient(new WorldPoint(3237, 5739, PLANE), side);
                idealLabel = "SKIP: TURN MID";
                instruction = "Mage Skip: step to Mid line to force head middle";
            }
            else
            {
                idealTile = orient(new WorldPoint(3237, 5746, PLANE), side);
                idealLabel = "MAGE HAND";
                instruction = "Attack Mage hand from Mage tile";
            }
        }
        else if (method == CoxConfig.OlmMethod.TEAM_MELEE_HAND)
        {
            idealTile = orient(new WorldPoint(3237, 5737, PLANE), side);
            idealLabel = "MELEE HAND";
            instruction = "Camp Melee hand; dodge specials and return to Thumb";
        }
        else
        {
            // Solo 3:0 Mage / 4:1 (or 1:0) Melee
            boolean doMage = state.isMageHandAlive() && !state.isMeleeHandAlive();
            boolean doMelee = state.isMeleeHandAlive() && !state.isMageHandAlive();
            if (!doMage && !doMelee && state.isMageHandAlive())
            {
                doMage = true;
            }

            if (doMage)
            {
                if (facing == HeadFacing.MAGE_SIDE)
                {
                    idealTile = orient(new WorldPoint(3233, 5741, PLANE), side);
                    idealLabel = "3:0 TURN MID";
                    instruction = "3:0 Mage: run to Mid tile to turn Olm middle";
                }
                else if (facing == HeadFacing.MIDDLE)
                {
                    idealTile = orient(new WorldPoint(3228, 5746, PLANE), side);
                    idealLabel = "3:0 MAGE FAR";
                    instruction = "3:0 Mage: hit Mage hand from Far tile, then run North/Mid";
                }
                else
                {
                    idealTile = orient(new WorldPoint(3237, 5746, PLANE), side);
                    idealLabel = "3:0 TURN MAGE";
                    instruction = "3:0 Mage: hit hand and run toward Mage side";
                }
            }
            else if (method == CoxConfig.OlmMethod.SOLO_1_0_MELEE)
            {
                if (facing == HeadFacing.MELEE_SIDE)
                {
                    idealTile = orient(new WorldPoint(3237, 5741, PLANE), side);
                    idealLabel = "1:0 RUN MID";
                    instruction = "1:0 Melee: run Mid -> Mage to reset head";
                }
                else
                {
                    idealTile = orient(new WorldPoint(3237, 5734, PLANE), side);
                    idealLabel = "1:0 PINKY HIT";
                    instruction = "1:0 Melee: hit Melee hand on Pinky then run Mid";
                }
            }
            else
            {
                // 4:1 Melee
                if (facing == HeadFacing.MELEE_SIDE)
                {
                    idealTile = orient(new WorldPoint(3237, 5739, PLANE), side);
                    idealLabel = "4:1 TURN MID";
                    instruction = "4:1 Melee: head on Melee; step Mid to set 4:1";
                }
                else if (facing == HeadFacing.MIDDLE)
                {
                    idealTile = orient(new WorldPoint(3237, 5737, PLANE), side);
                    idealLabel = "4:1 THUMB";
                    instruction = "4:1 Melee: hit Thumb -> step Pinky on Olm attack";
                }
                else
                {
                    idealTile = orient(new WorldPoint(3237, 5734, PLANE), side);
                    idealLabel = "4:1 PINKY";
                    instruction = "4:1 Melee: hit from Pinky / Thumb while head faces Mage";
                }
            }
        }

        WorldPoint safeDodge = null;
        if (playerInDanger)
        {
            safeDodge = findNearestSafeTile(playerTile, dangerTiles, 5);
        }
        else if (idealTile != null && dangerTiles.contains(idealTile))
        {
            safeDodge = findNearestSafeTile(idealTile, dangerTiles, 4);
        }

        WorldPoint primaryTile = playerInDanger && safeDodge != null ? safeDodge : idealTile;
        String primaryLabel = playerInDanger && safeDodge != null ? "SAFE DODGE" : idealLabel;
        if (playerInDanger && safeDodge != null)
        {
            instruction = "HAZARD ON TILE! Move to SAFE DODGE";
        }

        return OlmArenaSolution.builder()
                .dangerTiles(dangerTiles)
                .headTurnMarkers(dedupeMarkers(headTurnMarkers))
                .cycleMarkers(dedupeMarkers(cycleMarkers))
                .primaryRecommendedTile(primaryTile)
                .primaryLabel(primaryLabel)
                .playerInDanger(playerInDanger)
                .safeDodgeTile(safeDodge)
                .activeHealPoolTile(null)
                .movementInstruction(instruction)
                .build();
    }

    public static WorldPoint findNearestSafeTile(WorldPoint origin, Set<WorldPoint> dangerTiles, int maxRadius)
    {
        if (origin == null)
        {
            return null;
        }
        Set<WorldPoint> danger = dangerTiles != null ? dangerTiles : Collections.emptySet();
        if (isWalkableArenaTile(origin) && !danger.contains(origin))
        {
            return origin;
        }
        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int dx = -maxRadius; dx <= maxRadius; dx++)
        {
            for (int dy = -maxRadius; dy <= maxRadius; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint candidate = new WorldPoint(origin.getX() + dx, origin.getY() + dy, PLANE);
                if (!isWalkableArenaTile(candidate) || danger.contains(candidate))
                {
                    continue;
                }
                int chebyshev = Math.max(Math.abs(dx), Math.abs(dy));
                int manhattan = Math.abs(dx) + Math.abs(dy);
                int score = chebyshev * 100 + manhattan;
                if (score < bestScore)
                {
                    bestScore = score;
                    best = candidate;
                }
            }
        }
        return best;
    }

    private static WorldPoint pickClosestSafePool(
            Set<WorldPoint> healPools,
            Set<WorldPoint> dangerTiles,
            WorldPoint playerTile)
    {
        if (healPools == null || healPools.isEmpty())
        {
            return null;
        }
        WorldPoint best = null;
        int bestDist = Integer.MAX_VALUE;
        for (WorldPoint pool : healPools)
        {
            if (pool == null)
            {
                continue;
            }
            if (dangerTiles != null && dangerTiles.contains(pool))
            {
                continue;
            }
            int dist = playerTile != null ? playerTile.distanceTo(pool) : 0;
            if (dist < bestDist)
            {
                bestDist = dist;
                best = pool;
            }
        }
        if (best == null)
        {
            return healPools.iterator().next();
        }
        return best;
    }

    private static List<TileMarker> dedupeMarkers(List<TileMarker> raw)
    {
        Map<WorldPoint, TileMarker> byTile = new LinkedHashMap<>();
        for (TileMarker m : raw)
        {
            if (m != null && m.getTile() != null)
            {
                byTile.putIfAbsent(m.getTile(), m);
            }
        }
        return new ArrayList<>(byTile.values());
    }
}
