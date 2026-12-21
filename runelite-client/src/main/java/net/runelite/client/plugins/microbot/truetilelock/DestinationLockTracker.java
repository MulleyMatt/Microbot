package net.runelite.client.plugins.microbot.truetilelock;

import lombok.Value;
import net.runelite.api.GameState;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;

import java.util.function.BiPredicate;

/**
 * Thread-safe, pure state tracker for the sticky locked destination tile.
 * Coordinates are stored in absolute WorldPoint + worldViewId space so locks
 * survive scene chunk reloads where LocalPoint coordinates shift.
 */
public class DestinationLockTracker
{
    static final int TELEPORT_JUMP_THRESHOLD = 12;
    static final int MAX_LOCK_DISTANCE = 104;

    @Value
    public static class LockSnapshot
    {
        public static final LockSnapshot EMPTY = new LockSnapshot(null, WorldView.TOPLEVEL, false);

        WorldPoint lockedDestination;
        int lockedWorldViewId;
        boolean liveDestinationActive;

        public boolean isLocked()
        {
            return lockedDestination != null;
        }
    }

    private volatile LockSnapshot snapshot = LockSnapshot.EMPTY;

    private WorldPoint lockedDestination;
    private int lockedWorldViewId = WorldView.TOPLEVEL;
    private boolean liveDestinationActive;

    private WorldPoint suppressedDestination;
    private int suppressedWorldViewId = WorldView.TOPLEVEL;

    private WorldPoint lastObservedPlayerTile;
    private int lastObservedWorldViewId = WorldView.TOPLEVEL;
    private boolean lastInInstance;
    private boolean hasObservedPlayer;

    private WorldPoint lastTickPlayerTile;
    private int stationaryTicks;

    public LockSnapshot getSnapshot()
    {
        return snapshot;
    }

    public synchronized void onClientStateUpdate(
            WorldPoint playerTrueTile,
            int playerWorldViewId,
            boolean inInstance,
            WorldPoint liveDestination,
            int liveDestinationWorldViewId)
    {
        if (playerTrueTile == null)
        {
            return;
        }

        if (lockedDestination != null && shouldInvalidateForContext(playerTrueTile, playerWorldViewId, inInstance))
        {
            clearLockInternal();
        }

        if (liveDestination == null)
        {
            suppressedDestination = null;
            liveDestinationActive = false;
        }
        else if (liveDestinationWorldViewId == playerWorldViewId)
        {
            if (suppressedDestination != null
                    && liveDestinationWorldViewId == suppressedWorldViewId
                    && liveDestination.equals(suppressedDestination))
            {
                liveDestinationActive = false;
            }
            else
            {
                suppressedDestination = null;
                if (liveDestination.equals(playerTrueTile))
                {
                    clearLockInternal();
                }
                else if (!liveDestination.equals(lockedDestination) || lockedWorldViewId != liveDestinationWorldViewId)
                {
                    lockedDestination = liveDestination;
                    lockedWorldViewId = liveDestinationWorldViewId;
                    liveDestinationActive = true;
                    stationaryTicks = 0;
                }
                else
                {
                    liveDestinationActive = true;
                    stationaryTicks = 0;
                }
            }
        }
        else
        {
            liveDestinationActive = false;
        }

        if (lockedDestination != null
                && playerWorldViewId == lockedWorldViewId
                && playerTrueTile.equals(lockedDestination))
        {
            clearLockInternal();
        }

        lastObservedPlayerTile = playerTrueTile;
        lastObservedWorldViewId = playerWorldViewId;
        lastInInstance = inInstance;
        hasObservedPlayer = true;

        refreshSnapshot();
    }

    public synchronized void onGameTick(
            WorldPoint playerTrueTile,
            int playerWorldViewId,
            boolean inInstance,
            WorldPoint liveDestination,
            int liveDestinationWorldViewId,
            BiPredicate<Integer, WorldPoint> lockedTileInSceneChecker,
            int autoClearIdleTicks)
    {
        onClientStateUpdate(playerTrueTile, playerWorldViewId, inInstance, liveDestination, liveDestinationWorldViewId);

        if (lockedDestination != null)
        {
            if (lockedTileInSceneChecker != null && !lockedTileInSceneChecker.test(lockedWorldViewId, lockedDestination))
            {
                clearLockInternal();
            }
            else if (autoClearIdleTicks > 0)
            {
                if (lastTickPlayerTile != null && lastTickPlayerTile.equals(playerTrueTile) && !liveDestinationActive)
                {
                    stationaryTicks++;
                    if (stationaryTicks >= autoClearIdleTicks)
                    {
                        clearLockInternal();
                    }
                }
                else
                {
                    stationaryTicks = 0;
                }
            }
            else
            {
                stationaryTicks = 0;
            }
        }

        lastTickPlayerTile = playerTrueTile;
        refreshSnapshot();
    }

    public synchronized void onWalkClickOnTile(WorldPoint clickedTile, WorldPoint playerTrueTile)
    {
        if (clickedTile != null && clickedTile.equals(playerTrueTile))
        {
            clearLockInternal();
            refreshSnapshot();
        }
    }

    public synchronized void onGameStateChanged(GameState gameState)
    {
        if (gameState == null
                || gameState == GameState.STARTING
                || gameState == GameState.LOGIN_SCREEN
                || gameState == GameState.LOGIN_SCREEN_AUTHENTICATOR
                || gameState == GameState.LOGGING_IN
                || gameState == GameState.HOPPING
                || gameState == GameState.CONNECTION_LOST)
        {
            resetAll();
        }
    }

    public synchronized void clearManually()
    {
        if (lockedDestination != null)
        {
            suppressedDestination = lockedDestination;
            suppressedWorldViewId = lockedWorldViewId;
        }
        clearLockInternal();
        refreshSnapshot();
    }

    public synchronized void resetAll()
    {
        clearLockInternal();
        suppressedDestination = null;
        suppressedWorldViewId = WorldView.TOPLEVEL;
        lastObservedPlayerTile = null;
        lastObservedWorldViewId = WorldView.TOPLEVEL;
        lastInInstance = false;
        hasObservedPlayer = false;
        lastTickPlayerTile = null;
        snapshot = LockSnapshot.EMPTY;
    }

    private boolean shouldInvalidateForContext(WorldPoint playerTrueTile, int playerWorldViewId, boolean inInstance)
    {
        if (playerWorldViewId != lockedWorldViewId)
        {
            return true;
        }
        if (hasObservedPlayer && lastInInstance != inInstance)
        {
            return true;
        }
        if (playerTrueTile.getPlane() != lockedDestination.getPlane())
        {
            return true;
        }
        if (lastObservedPlayerTile != null
                && lastObservedWorldViewId == playerWorldViewId
                && lastObservedPlayerTile.getPlane() == playerTrueTile.getPlane()
                && lastObservedPlayerTile.distanceTo2D(playerTrueTile) > TELEPORT_JUMP_THRESHOLD)
        {
            return true;
        }
        return lockedDestination.distanceTo2D(playerTrueTile) > MAX_LOCK_DISTANCE;
    }

    private void clearLockInternal()
    {
        lockedDestination = null;
        lockedWorldViewId = WorldView.TOPLEVEL;
        liveDestinationActive = false;
        stationaryTicks = 0;
    }

    private void refreshSnapshot()
    {
        if (lockedDestination == null)
        {
            snapshot = LockSnapshot.EMPTY;
        }
        else
        {
            snapshot = new LockSnapshot(lockedDestination, lockedWorldViewId, liveDestinationActive);
        }
    }
}
