package net.runelite.client.plugins.microbot.doom;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure geometry and safe-tile solver for the Doom of Mokhaiotl arena (template region 14180).
 * All coordinates operate in canonical template {@link WorldPoint} space so calculations are
 * independent of dynamic instance offsets and 100% unit-testable without a running client.
 */
public final class DoomArenaSolver
{
    public static final int DOOM_ARENA_REGION_ID = 14180;
    public static final int DOOM_DELVE_1_REGION_ID = 5269;
    public static final int DOOM_DELVE_2_TO_4_REGION_ID = 13668;
    public static final Set<Integer> DOOM_ARENA_REGION_IDS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    DOOM_DELVE_1_REGION_ID,
                    DOOM_DELVE_2_TO_4_REGION_ID,
                    DOOM_ARENA_REGION_ID
            ))
    );
    public static final int DEFAULT_BOSS_SIZE = 5;
    public static final int HALBERD_SAFE_DRAG_DISTANCE = 4;
    public static final int CAR_SLAM_PROTECTION_RADIUS = 15;

    /**
     * Canonical arena center / Doom spawn center at region (31, 37, 0).
     */
    public static final WorldPoint ARENA_CENTER_TEMPLATE = WorldPoint.fromRegion(DOOM_ARENA_REGION_ID, 31, 37, 0);

    @Value
    public static class RockblockMarker
    {
        WorldPoint templatePoint;
        Color color;
        String label;
    }

    @Value
    public static class SafeTileRecommendation
    {
        Set<WorldPoint> safeTiles;
        Set<WorldPoint> dangerTiles;
        String guidance;
        boolean playerInDanger;
    }

    private static final Color GREEN_ROCK = new Color(0, 255, 58, 220);
    private static final Color GOLD_ONE = new Color(255, 255, 0, 140);
    private static final Color CYAN_TWO = new Color(0, 255, 255, 140);
    private static final Color PURPLE_THREE = new Color(131, 43, 208, 210);
    private static final Color WHITE_DODGE = new Color(255, 255, 255, 190);
    private static final Color PINK_DODGE = new Color(208, 43, 167, 210);

    /**
     * Exact 37 OSRS Wiki Rockblock / Double Rockblock setup tile markers in region 14180.
     */
    public static final List<RockblockMarker> ROCKBLOCK_MARKERS = buildRockblockMarkers();

    private DoomArenaSolver()
    {
    }

    private static List<RockblockMarker> buildRockblockMarkers()
    {
        List<RockblockMarker> list = new ArrayList<>(37);
        // White dodge tiles
        list.add(marker(35, 31, WHITE_DODGE, ""));
        list.add(marker(34, 33, WHITE_DODGE, ""));
        list.add(marker(36, 32, WHITE_DODGE, ""));
        list.add(marker(36, 31, WHITE_DODGE, ""));
        list.add(marker(34, 41, WHITE_DODGE, ""));
        list.add(marker(36, 43, WHITE_DODGE, ""));
        list.add(marker(36, 42, WHITE_DODGE, ""));
        list.add(marker(28, 41, WHITE_DODGE, ""));
        list.add(marker(26, 43, WHITE_DODGE, ""));
        list.add(marker(26, 42, WHITE_DODGE, ""));

        // Pink dodge tiles
        list.add(marker(35, 34, PINK_DODGE, ""));
        list.add(marker(35, 40, PINK_DODGE, ""));
        list.add(marker(37, 42, PINK_DODGE, ""));
        list.add(marker(27, 40, PINK_DODGE, ""));
        list.add(marker(25, 42, PINK_DODGE, ""));
        list.add(marker(25, 41, PINK_DODGE, ""));
        list.add(marker(37, 32, PINK_DODGE, ""));

        // Gold "1" lure & guide tiles
        list.add(marker(39, 34, GOLD_ONE, "1"));
        list.add(marker(28, 45, GOLD_ONE, "1"));
        list.add(marker(39, 40, GOLD_ONE, ""));
        list.add(marker(34, 45, GOLD_ONE, ""));

        // Cyan "2" lure & guide tiles
        list.add(marker(38, 29, CYAN_TWO, "2"));
        list.add(marker(23, 44, CYAN_TWO, "2"));
        list.add(marker(39, 44, CYAN_TWO, ""));
        list.add(marker(38, 45, CYAN_TWO, ""));

        // Purple "3" / "3t" lure & guide tiles
        list.add(marker(33, 30, PURPLE_THREE, "3"));
        list.add(marker(24, 39, PURPLE_THREE, "3"));
        list.add(marker(25, 34, PURPLE_THREE, "3t"));
        list.add(marker(28, 31, PURPLE_THREE, "3t"));
        list.add(marker(31, 31, PURPLE_THREE, ""));
        list.add(marker(25, 37, PURPLE_THREE, ""));
        list.add(marker(28, 30, PURPLE_THREE, ""));
        list.add(marker(24, 34, PURPLE_THREE, ""));
        list.add(marker(26, 34, PURPLE_THREE, ""));
        list.add(marker(28, 32, PURPLE_THREE, ""));

        // Green "rock" placement tiles
        list.add(marker(41, 37, GREEN_ROCK, "rock"));
        list.add(marker(31, 47, GREEN_ROCK, "rock"));
        return Collections.unmodifiableList(list);
    }

    private static RockblockMarker marker(int rx, int ry, Color color, String label)
    {
        return new RockblockMarker(WorldPoint.fromRegion(DOOM_ARENA_REGION_ID, rx, ry, 0), color, label);
    }

    /**
     * Returns true when a template WorldPoint lies inside a known Doom of Mokhaiotl arena region
     * (Delve 1: 5269, Delves 2-4: 13668, legacy/deeper: 14180).
     */
    public static boolean isInDoomArenaRegion(WorldPoint templatePoint)
    {
        return templatePoint != null
                && templatePoint.getPlane() == 0
                && DOOM_ARENA_REGION_IDS.contains(templatePoint.getRegionID());
    }

    /**
     * Projects a canonical Rockblock setup marker into the player's currently active Doom arena
     * template region while preserving local region coordinates (rx, ry).
     */
    public static WorldPoint resolveRockblockMarkerPoint(RockblockMarker marker, int activeRegionId)
    {
        if (marker == null || marker.getTemplatePoint() == null)
        {
            return null;
        }
        WorldPoint base = marker.getTemplatePoint();
        if (activeRegionId <= 0
                || !DOOM_ARENA_REGION_IDS.contains(activeRegionId)
                || base.getRegionID() == activeRegionId)
        {
            return base;
        }
        return WorldPoint.fromRegion(activeRegionId, base.getRegionX(), base.getRegionY(), base.getPlane());
    }

    /**
     * Returns all tiles covered by an NPC footprint anchored at its southwest tile.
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
     * Returns the center tile of an odd-sized NPC footprint anchored at its southwest tile.
     */
    public static WorldPoint getBossCenterTile(WorldPoint swTile, int size)
    {
        if (swTile == null)
        {
            return null;
        }
        int half = Math.max(1, size) / 2;
        return new WorldPoint(swTile.getX() + half, swTile.getY() + half, swTile.getPlane());
    }

    /**
     * Computes Chebyshev distance from {@code tile} to the nearest tile of a {@code size x size} footprint.
     */
    public static int distanceToFootprint(WorldPoint tile, WorldPoint swTile, int size)
    {
        if (tile == null || swTile == null || tile.getPlane() != swTile.getPlane())
        {
            return Integer.MAX_VALUE;
        }
        int effectiveSize = Math.max(1, size);
        int maxX = swTile.getX() + effectiveSize - 1;
        int maxY = swTile.getY() + effectiveSize - 1;
        int clampedX = Math.max(swTile.getX(), Math.min(maxX, tile.getX()));
        int clampedY = Math.max(swTile.getY(), Math.min(maxY, tile.getY()));
        return Math.max(Math.abs(tile.getX() - clampedX), Math.abs(tile.getY() - clampedY));
    }

    /**
     * Returns the 1-tile Chebyshev ring around Doom's footprint where standing triggers tongue-lash melee hits.
     */
    public static Set<WorldPoint> getMeleeRingTiles(WorldPoint bossSw, int bossSize)
    {
        return getPerimeterRing(bossSw, bossSize, 1);
    }

    /**
     * Returns the perimeter ring at Chebyshev distance 4 from Doom's footprint, matching the
     * Wiki Radius Markers safe halberd drag line so melee punishes never pull into melee distance.
     */
    public static Set<WorldPoint> getHalberdSafeDragRingTiles(WorldPoint bossSw, int bossSize)
    {
        return getPerimeterRing(bossSw, bossSize, HALBERD_SAFE_DRAG_DISTANCE);
    }

    private static Set<WorldPoint> getPerimeterRing(WorldPoint swTile, int size, int distance)
    {
        if (swTile == null || distance <= 0)
        {
            return Collections.emptySet();
        }
        int effectiveSize = Math.max(1, size);
        int minX = swTile.getX() - distance;
        int minY = swTile.getY() - distance;
        int maxX = swTile.getX() + effectiveSize - 1 + distance;
        int maxY = swTile.getY() + effectiveSize - 1 + distance;
        int plane = swTile.getPlane();

        Set<WorldPoint> ring = new LinkedHashSet<>();
        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
            {
                if (x == minX || x == maxX || y == minY || y == maxY)
                {
                    ring.add(new WorldPoint(x, y, plane));
                }
            }
        }
        return ring;
    }

    /**
     * Returns the 3x3 safe bubble centered on an Earthen Shield NPC (DOM_SHOCKWAVE_SHIELD).
     */
    public static Set<WorldPoint> getEarthenShieldSafeTiles(WorldPoint shieldSw, int shieldNpcSize)
    {
        if (shieldSw == null)
        {
            return Collections.emptySet();
        }
        int effectiveSize = Math.max(1, shieldNpcSize);
        WorldPoint center = effectiveSize >= 3 ? getBossCenterTile(shieldSw, effectiveSize) : shieldSw;
        Set<WorldPoint> safe = new LinkedHashSet<>(9);
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                safe.add(new WorldPoint(center.getX() + dx, center.getY() + dy, center.getPlane()));
            }
        }
        return safe;
    }

    /**
     * Estimates all tiles swept by Doom's 5x5 burrowed footprint along its straight dash toward {@code eyeTemplate}.
     */
    public static Set<WorldPoint> getCarTrampleLaneTiles(WorldPoint bossSw, int bossSize, WorldPoint eyeTemplate)
    {
        if (bossSw == null || eyeTemplate == null || bossSw.getPlane() != eyeTemplate.getPlane())
        {
            return Collections.emptySet();
        }
        int effectiveSize = Math.max(1, bossSize);
        int half = effectiveSize / 2;
        WorldPoint startCenter = getBossCenterTile(bossSw, effectiveSize);
        int steps = Math.max(
                Math.abs(eyeTemplate.getX() - startCenter.getX()),
                Math.abs(eyeTemplate.getY() - startCenter.getY())
        );
        Set<WorldPoint> lane = new LinkedHashSet<>();
        if (steps == 0)
        {
            return getFootprintTiles(bossSw, effectiveSize);
        }
        for (int s = 0; s <= steps; s++)
        {
            double t = (double) s / steps;
            int cx = (int) Math.round(startCenter.getX() + (eyeTemplate.getX() - startCenter.getX()) * t);
            int cy = (int) Math.round(startCenter.getY() + (eyeTemplate.getY() - startCenter.getY()) * t);
            WorldPoint stepSw = new WorldPoint(cx - half, cy - half, bossSw.getPlane());
            lane.addAll(getFootprintTiles(stepSw, effectiveSize));
        }
        return lane;
    }

    /**
     * Computes tiles shielded behind solid rocks ({@code DOM_ROCK} / {@code DOM_ROCK_BLOCKRANGE}) within
     * 15 tiles of Doom's slam center during Delve 6+ Car Slams.
     */
    public static Set<WorldPoint> getCarSlamBoulderCoverTiles(
            WorldPoint slamCenter,
            Collection<WorldPoint> solidRockTiles,
            Set<WorldPoint> blockedTiles,
            Set<WorldPoint> acidTiles,
            Set<WorldPoint> bossFootprint)
    {
        if (slamCenter == null || solidRockTiles == null || solidRockTiles.isEmpty())
        {
            return Collections.emptySet();
        }
        int plane = slamCenter.getPlane();
        Set<WorldPoint> rockSet = new LinkedHashSet<>(solidRockTiles);
        Set<WorldPoint> cover = new LinkedHashSet<>();

        for (WorldPoint rock : solidRockTiles)
        {
            if (rock == null || rock.getPlane() != plane)
            {
                continue;
            }
            int dx = rock.getX() - slamCenter.getX();
            int dy = rock.getY() - slamCenter.getY();
            int cheb = Math.max(Math.abs(dx), Math.abs(dy));
            if (cheb == 0 || cheb > CAR_SLAM_PROTECTION_RADIUS)
            {
                continue;
            }

            int stepX = Integer.compare(dx, 0);
            int stepY = Integer.compare(dy, 0);
            for (int dist = 1; dist <= 3; dist++)
            {
                WorldPoint candidate = new WorldPoint(
                        rock.getX() + stepX * dist,
                        rock.getY() + stepY * dist,
                        plane
                );
                if (Math.max(Math.abs(candidate.getX() - slamCenter.getX()),
                        Math.abs(candidate.getY() - slamCenter.getY())) > CAR_SLAM_PROTECTION_RADIUS)
                {
                    break;
                }
                if (rockSet.contains(candidate)
                        || isInSet(blockedTiles, candidate)
                        || isInSet(acidTiles, candidate)
                        || isInSet(bossFootprint, candidate))
                {
                    continue;
                }
                cover.add(candidate);
            }
        }
        return cover;
    }

    /**
     * Computes prioritized safe tiles, combined danger tiles, and concise HUD/scene guidance
     * for the player's current template state.
     */
    public static SafeTileRecommendation computeDynamicSafeTiles(
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            DoomPhase phase,
            int delveLevel,
            Set<WorldPoint> fallingRockTiles,
            Set<WorldPoint> previousRockShadowTiles,
            Set<WorldPoint> acidTiles,
            Set<WorldPoint> solidRockTiles,
            Set<WorldPoint> earthenShieldSafeTiles,
            Set<WorldPoint> carTrampleLaneTiles,
            Set<WorldPoint> blockedTiles,
            boolean rockLaunchActive)
    {
        Set<WorldPoint> bossFootprint = getFootprintTiles(bossSwTemplate, bossSize);
        Set<WorldPoint> meleeRing = phase != DoomPhase.MELEE_PUNISH
                ? getMeleeRingTiles(bossSwTemplate, bossSize)
                : Collections.emptySet();

        Set<WorldPoint> dangerTiles = new LinkedHashSet<>();
        addAll(dangerTiles, fallingRockTiles);
        addAll(dangerTiles, acidTiles);
        addAll(dangerTiles, carTrampleLaneTiles);
        addAll(dangerTiles, bossFootprint);
        addAll(dangerTiles, solidRockTiles);
        addAll(dangerTiles, meleeRing);

        if (playerTemplate == null)
        {
            return new SafeTileRecommendation(Collections.emptySet(), dangerTiles, "IDLE", false);
        }

        // Priority 1: Earthen Shield active (or spawned) -> stand inside 3x3 bubble
        if (earthenShieldSafeTiles != null && !earthenShieldSafeTiles.isEmpty())
        {
            List<WorldPoint> shieldCandidates = new ArrayList<>();
            for (WorldPoint tile : earthenShieldSafeTiles)
            {
                if (!isInSet(acidTiles, tile)
                        && !isInSet(fallingRockTiles, tile)
                        && !isInSet(solidRockTiles, tile)
                        && !isInSet(blockedTiles, tile))
                {
                    shieldCandidates.add(tile);
                }
            }
            if (!shieldCandidates.isEmpty())
            {
                shieldCandidates.sort(Comparator.comparingInt(t -> chebyshev(playerTemplate, t)));
                Set<WorldPoint> best = new LinkedHashSet<>(shieldCandidates);
                boolean inDanger = !best.contains(playerTemplate) || isInSet(dangerTiles, playerTemplate);
                return new SafeTileRecommendation(best, dangerTiles, "STAND IN EARTHEN SHIELD", inDanger);
            }
        }

        // Priority 2: Delve 6+ Burrow Car Slam boulder cover
        if (phase == DoomPhase.BURROW_CAR && delveLevel >= 6 && bossSwTemplate != null
                && solidRockTiles != null && !solidRockTiles.isEmpty())
        {
            WorldPoint slamCenter = getBossCenterTile(bossSwTemplate, bossSize);
            Set<WorldPoint> coverTiles = getCarSlamBoulderCoverTiles(
                    slamCenter, solidRockTiles, blockedTiles, acidTiles, bossFootprint);
            List<WorldPoint> validCover = new ArrayList<>();
            for (WorldPoint tile : coverTiles)
            {
                if (!isInSet(fallingRockTiles, tile)
                        && !isInSet(carTrampleLaneTiles, tile)
                        && !isInSet(meleeRing, tile))
                {
                    validCover.add(tile);
                }
            }
            if (!validCover.isEmpty())
            {
                validCover.sort(Comparator.comparingInt(t -> chebyshev(playerTemplate, t)));
                Set<WorldPoint> topCover = new LinkedHashSet<>(validCover.subList(0, Math.min(4, validCover.size())));
                boolean inDanger = isInSet(dangerTiles, playerTemplate) || !topCover.contains(playerTemplate);
                return new SafeTileRecommendation(topCover, dangerTiles, "HIDE BEHIND BOULDER", inDanger);
            }
        }

        // Priority 3: Delve 8+ second Rock Throw debris -> stand on 1st rock shadow tiles
        if (delveLevel >= 8 && previousRockShadowTiles != null && !previousRockShadowTiles.isEmpty()
                && fallingRockTiles != null && !fallingRockTiles.isEmpty())
        {
            List<WorldPoint> firstRockSafe = new ArrayList<>();
            for (WorldPoint tile : previousRockShadowTiles)
            {
                if (!isInSet(dangerTiles, tile) && !isInSet(blockedTiles, tile))
                {
                    firstRockSafe.add(tile);
                }
            }
            if (!firstRockSafe.isEmpty())
            {
                firstRockSafe.sort(Comparator.comparingInt(t -> scoreCandidate(t, playerTemplate, bossSwTemplate, bossSize, dangerTiles)));
                Set<WorldPoint> best = new LinkedHashSet<>(firstRockSafe.subList(0, Math.min(3, firstRockSafe.size())));
                boolean inDanger = isInSet(dangerTiles, playerTemplate);
                return new SafeTileRecommendation(best, dangerTiles, "STEP ON 1ST ROCK SHADOWS", inDanger);
            }
        }

        boolean onCarLane = isInSet(carTrampleLaneTiles, playerTemplate);
        boolean onRockShadow = isInSet(fallingRockTiles, playerTemplate);
        boolean onAcid = isInSet(acidTiles, playerTemplate);
        boolean onMelee = isInSet(meleeRing, playerTemplate) || isInSet(bossFootprint, playerTemplate);
        boolean playerInDanger = onCarLane || onRockShadow || onAcid || onMelee;

        String guidance;
        if (onCarLane)
        {
            guidance = "DODGE CAR LANE";
        }
        else if (onRockShadow)
        {
            guidance = "DODGE ROCK SHADOWS";
        }
        else if (onAcid)
        {
            guidance = "STEP OFF ACID";
        }
        else if (onMelee)
        {
            guidance = "STEP OUT OF MELEE";
        }
        else if (phase == DoomPhase.MELEE_PUNISH)
        {
            guidance = "MELEE PUNISH!";
        }
        else if (rockLaunchActive)
        {
            guidance = "ROCK INCOMING";
        }
        else
        {
            guidance = "SAFE";
        }

        // Radial safe tile search around the player
        int radius = playerInDanger || (fallingRockTiles != null && !fallingRockTiles.isEmpty())
                || (carTrampleLaneTiles != null && !carTrampleLaneTiles.isEmpty()) ? 7 : 3;
        List<WorldPoint> safeCandidates = new ArrayList<>();
        int plane = playerTemplate.getPlane();
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                WorldPoint candidate = new WorldPoint(playerTemplate.getX() + dx, playerTemplate.getY() + dy, plane);
                if (!isInDoomArenaRegion(candidate))
                {
                    continue;
                }
                if (isInSet(dangerTiles, candidate) || isInSet(blockedTiles, candidate))
                {
                    continue;
                }
                safeCandidates.add(candidate);
            }
        }

        safeCandidates.sort(Comparator.comparingInt(
                t -> scoreCandidate(t, playerTemplate, bossSwTemplate, bossSize, dangerTiles)));

        int maxShown = playerInDanger ? 3 : 2;
        Set<WorldPoint> recommended = new LinkedHashSet<>();
        for (int i = 0; i < safeCandidates.size() && recommended.size() < maxShown; i++)
        {
            recommended.add(safeCandidates.get(i));
        }

        return new SafeTileRecommendation(recommended, dangerTiles, guidance, playerInDanger);
    }

    private static int scoreCandidate(
            WorldPoint candidate,
            WorldPoint playerTemplate,
            WorldPoint bossSwTemplate,
            int bossSize,
            Set<WorldPoint> dangerTiles)
    {
        int distFromPlayer = chebyshev(candidate, playerTemplate);
        int score = distFromPlayer * 10;

        if (bossSwTemplate != null)
        {
            int bossDist = distanceToFootprint(candidate, bossSwTemplate, bossSize);
            if (bossDist < 2)
            {
                score += 40;
            }
            else if (bossDist > 7)
            {
                score += (bossDist - 7) * 8;
            }
        }

        // Prefer tiles with fewer adjacent danger tiles
        int adjacentDanger = 0;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint neighbor = new WorldPoint(candidate.getX() + dx, candidate.getY() + dy, candidate.getPlane());
                if (isInSet(dangerTiles, neighbor))
                {
                    adjacentDanger++;
                }
            }
        }
        score += adjacentDanger * 3;
        return score;
    }

    public static int chebyshev(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Integer.MAX_VALUE;
        }
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    private static void addAll(Set<WorldPoint> dest, Collection<WorldPoint> src)
    {
        if (src != null && !src.isEmpty())
        {
            dest.addAll(src);
        }
    }

    private static boolean isInSet(Set<WorldPoint> set, WorldPoint point)
    {
        return set != null && point != null && set.contains(point);
    }
}
