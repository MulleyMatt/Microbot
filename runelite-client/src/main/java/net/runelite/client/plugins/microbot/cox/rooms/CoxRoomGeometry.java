package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;

import java.awt.Color;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared local/world tile expansion and safe-tile geometry helpers for CoX room handlers.
 */
final class CoxRoomGeometry
{
    private CoxRoomGeometry()
    {
    }

    static void addSquareDangerTiles(
            Client client,
            WorldPoint center,
            int radius,
            Color color,
            List<CoxRoomSnapshot.TileHighlight> highlights,
            Set<WorldPoint> dangerOut)
    {
        if (client == null || center == null)
        {
            return;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                WorldPoint wp = new WorldPoint(center.getX() + dx, center.getY() + dy, center.getPlane());
                if (dangerOut != null)
                {
                    dangerOut.add(wp);
                }
                if (highlights != null)
                {
                    LocalPoint lp = LocalPoint.fromWorld(wv, wp);
                    if (lp != null)
                    {
                        highlights.add(new CoxRoomSnapshot.TileHighlight(
                                lp, wp, color, "", CoxRoomSnapshot.TileKind.DANGER));
                    }
                }
            }
        }
    }

    static WorldPoint findNearestSafeTile(WorldPoint playerTile, Set<WorldPoint> dangerTiles, int radius)
    {
        if (playerTile == null)
        {
            return null;
        }
        Set<WorldPoint> danger = dangerTiles != null ? dangerTiles : Collections.emptySet();
        if (!danger.contains(playerTile))
        {
            return playerTile;
        }
        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint candidate = new WorldPoint(
                        playerTile.getX() + dx, playerTile.getY() + dy, playerTile.getPlane());
                if (danger.contains(candidate))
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

    static Set<WorldPoint> expandSquares(Collection<WorldPoint> centers, int radius)
    {
        if (centers == null || centers.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<WorldPoint> out = new HashSet<>();
        for (WorldPoint c : centers)
        {
            if (c == null)
            {
                continue;
            }
            for (int dx = -radius; dx <= radius; dx++)
            {
                for (int dy = -radius; dy <= radius; dy++)
                {
                    out.add(new WorldPoint(c.getX() + dx, c.getY() + dy, c.getPlane()));
                }
            }
        }
        return out;
    }
}
