package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;

import java.util.List;

/**
 * Pure object-ID classification and heading-aligned corridor detection for green Fetid Pools
 * in The Jubbly Jive Barracuda Trial.
 */
public final class SailingFetidPoolDetector
{
    public static final int DEFAULT_LOOKAHEAD_TILES = 3;
    public static final double DEFAULT_CORRIDOR_HALF_WIDTH = 0.40;
    public static final double RAY_START_TILES = 0.5;
    public static final double RAY_STEP_TILES = 0.5;

    private SailingFetidPoolDetector()
    {
    }

    /**
     * Returns true strictly for interactive green Fetid Pool hazard objects (excludes ambient VFX and rocks).
     */
    public static boolean isFetidPoolId(int objectId)
    {
        return objectId == ObjectID1.SAILING_FETID_POOL
                || objectId == ObjectID1.SAILING_FETID_POOL_2X2
                || objectId == ObjectID1.SAILING_FETID_POOL_3X3A
                || objectId == ObjectID1.SAILING_FETID_POOL_3X3B
                || objectId == ObjectID1.SAILING_FETID_POOL_3X3C;
    }

    /**
     * Converts a Fetid Pool scene object to an inclusive world-tile bounding zone.
     */
    public static FetidPoolZone toPoolZone(Client client, TileObject obj)
    {
        if (obj == null)
        {
            return null;
        }

        WorldView wv = obj.getWorldView();
        if (obj instanceof GameObject && wv != null)
        {
            GameObject go = (GameObject) obj;
            Point min = go.getSceneMinLocation();
            Point max = go.getSceneMaxLocation();
            if (min != null && max != null)
            {
                WorldPoint wpMin = resolveSceneWorldPoint(client, wv, min.getX(), min.getY());
                WorldPoint wpMax = resolveSceneWorldPoint(client, wv, max.getX(), max.getY());
                if (wpMin != null && wpMax != null)
                {
                    return new FetidPoolZone(
                            Math.min(wpMin.getX(), wpMax.getX()),
                            Math.max(wpMin.getX(), wpMax.getX()),
                            Math.min(wpMin.getY(), wpMax.getY()),
                            Math.max(wpMin.getY(), wpMax.getY()),
                            wpMin.getPlane()
                    );
                }
            }
        }

        WorldPoint wp = null;
        if (client != null && obj.getLocalLocation() != null)
        {
            try
            {
                wp = WorldPoint.fromLocalInstance(client, obj.getLocalLocation());
            }
            catch (RuntimeException ignored)
            {
            }
        }
        if (wp == null)
        {
            wp = obj.getWorldLocation();
        }
        if (wp == null)
        {
            return null;
        }
        int id = obj.getId();
        int x = wp.getX();
        int y = wp.getY();
        int plane = wp.getPlane();
        if (id == ObjectID1.SAILING_FETID_POOL_2X2)
        {
            return new FetidPoolZone(x, x + 1, y, y + 1, plane);
        }
        if (id == ObjectID1.SAILING_FETID_POOL_3X3A
                || id == ObjectID1.SAILING_FETID_POOL_3X3B
                || id == ObjectID1.SAILING_FETID_POOL_3X3C)
        {
            return new FetidPoolZone(x - 1, x + 1, y - 1, y + 1, plane);
        }
        return new FetidPoolZone(x, x, y, y, plane);
    }

    private static WorldPoint resolveSceneWorldPoint(Client client, WorldView wv, int sceneX, int sceneY)
    {
        if (client != null)
        {
            try
            {
                LocalPoint lp = LocalPoint.fromScene(sceneX, sceneY, wv);
                if (lp != null)
                {
                    WorldPoint wp = WorldPoint.fromLocalInstance(client, lp);
                    if (wp != null)
                    {
                        return wp;
                    }
                }
            }
            catch (RuntimeException ignored)
            {
            }
        }
        try
        {
            return WorldPoint.fromScene(wv, sceneX, sceneY, wv.getPlane());
        }
        catch (RuntimeException ex)
        {
            return null;
        }
    }

    /**
     * Resolves a unit forward vector from a RuneLite boat orientation (0 = South, 512 = West,
     * 1024 = North, 1536 = East), falling back to position delta when orientation is negative.
     */
    public static double[] resolveForwardUnitVector(int boatOrientation, WorldPoint boatPos, WorldPoint prevBoatPos)
    {
        if (boatOrientation >= 0)
        {
            double rad = (boatOrientation & 2047) * (Math.PI / 1024.0);
            return new double[]{-Math.sin(rad), -Math.cos(rad)};
        }
        if (boatPos != null && prevBoatPos != null && boatPos.getPlane() == prevBoatPos.getPlane())
        {
            double dx = boatPos.getX() - prevBoatPos.getX();
            double dy = boatPos.getY() - prevBoatPos.getY();
            double len = Math.hypot(dx, dy);
            if (len > 1e-6)
            {
                return new double[]{dx / len, dy / len};
            }
        }
        return null;
    }

    /**
     * Prefers the boat's intended target orientation when available so turning away from a pool
     * suppresses false triggers caused by 1-2 ticks of physical heading lag.
     */
    public static int resolveEffectiveOrientation(int boatOrientation, int boatTargetOrientation)
    {
        return boatTargetOrientation >= 0 ? boatTargetOrientation : boatOrientation;
    }

    /**
     * Returns the nearest Fetid Pool intersecting the boat's intended forward corridor, or {@code null} if none.
     */
    public static FetidPoolZone findUpcomingFetidPool(
            WorldPoint boatPos,
            int boatOrientation,
            int boatTargetOrientation,
            WorldPoint prevBoatPos,
            List<FetidPoolZone> pools,
            double lookaheadTiles,
            double corridorHalfWidth)
    {
        return findUpcomingFetidPool(
                boatPos,
                resolveEffectiveOrientation(boatOrientation, boatTargetOrientation),
                prevBoatPos,
                pools,
                lookaheadTiles,
                corridorHalfWidth
        );
    }

    /**
     * Returns the nearest Fetid Pool intersecting the boat's forward corridor, or {@code null} if none.
     */
    public static FetidPoolZone findUpcomingFetidPool(
            WorldPoint boatPos,
            int boatOrientation,
            WorldPoint prevBoatPos,
            List<FetidPoolZone> pools,
            double lookaheadTiles)
    {
        return findUpcomingFetidPool(
                boatPos,
                boatOrientation,
                prevBoatPos,
                pools,
                lookaheadTiles,
                DEFAULT_CORRIDOR_HALF_WIDTH
        );
    }

    /**
     * Returns the nearest Fetid Pool intersecting the boat's forward corridor, or {@code null} if none.
     */
    public static FetidPoolZone findUpcomingFetidPool(
            WorldPoint boatPos,
            int boatOrientation,
            WorldPoint prevBoatPos,
            List<FetidPoolZone> pools,
            double lookaheadTiles,
            double corridorHalfWidth)
    {
        if (boatPos == null || pools == null || pools.isEmpty() || lookaheadTiles <= 0.0)
        {
            return null;
        }
        double[] dir = resolveForwardUnitVector(boatOrientation, boatPos, prevBoatPos);
        if (dir == null)
        {
            return null;
        }

        int plane = boatPos.getPlane();
        double halfWidth = Math.max(0.0, corridorHalfWidth);
        for (double d = RAY_START_TILES; d <= lookaheadTiles + 1e-6; d += RAY_STEP_TILES)
        {
            double px = boatPos.getX() + dir[0] * d;
            double py = boatPos.getY() + dir[1] * d;
            for (FetidPoolZone pool : pools)
            {
                if (pool != null && pool.getPlane() == plane && pool.distanceToPoint(px, py) <= halfWidth)
                {
                    return pool;
                }
            }
        }
        return null;
    }

    /**
     * Axis-aligned world-tile bounds of a single Fetid Pool hazard.
     */
    @Value
    public static class FetidPoolZone
    {
        int minX;
        int maxX;
        int minY;
        int maxY;
        int plane;

        public WorldPoint getCenterPoint()
        {
            return new WorldPoint((minX + maxX) / 2, (minY + maxY) / 2, plane);
        }

        /**
         * Euclidean distance from point {@code (px, py)} to the tile footprint
         * {@code [minX - 0.5, maxX + 0.5] x [minY - 0.5, maxY + 0.5]}.
         */
        public double distanceToPoint(double px, double py)
        {
            double clampedX = Math.max(minX - 0.5, Math.min(px, maxX + 0.5));
            double clampedY = Math.max(minY - 0.5, Math.min(py, maxY + 0.5));
            return Math.hypot(px - clampedX, py - clampedY);
        }
    }
}
