package net.runelite.client.plugins.microbot.sailinghelper;

/**
 * Pure state machine coordinating Wind Mote release confirmation, active speed-boost suppression,
 * retry pacing, and dispatch-surface rotation (Minimap Orb -> Boat Wind Catcher -> Sidepanel).
 */
public final class SailingWindMoteController
{
    public static final int WIND_MOTE_RETRY_TICKS = 2;
    public static final int SPEED_BOOST_PROTECT_TICKS = 5;
    public static final int WIND_MOTE_ALWAYS_COOLDOWN_TICKS = 8;

    private int lastAttemptTick = -100;
    private int attemptCountSinceConfirm = 0;
    private boolean awaitingConfirmation = false;
    private int preAttemptWindCharges = -1;
    private int speedBoostUntilTick = -100;

    public void reset()
    {
        lastAttemptTick = -100;
        attemptCountSinceConfirm = 0;
        awaitingConfirmation = false;
        preAttemptWindCharges = -1;
        speedBoostUntilTick = -100;
    }

    /**
     * Records a confirmed Wind Mote release or Sail Trim burst so overlapping Fetid Pools do not waste motes.
     */
    public void onSpeedBoostConfirmed(int currentTick, int protectTicks)
    {
        awaitingConfirmation = false;
        preAttemptWindCharges = -1;
        attemptCountSinceConfirm = 0;
        int protectedUntil = currentTick + Math.max(1, protectTicks);
        speedBoostUntilTick = Math.max(speedBoostUntilTick, protectedUntil);
    }

    /**
     * Observes the latest wind charge count to detect server-confirmed mote consumption.
     */
    public void observeCharges(int currentWindCharges, int currentTick)
    {
        if (awaitingConfirmation && preAttemptWindCharges > 0 && currentWindCharges < preAttemptWindCharges)
        {
            onSpeedBoostConfirmed(currentTick, SPEED_BOOST_PROTECT_TICKS);
            return;
        }
        if (currentWindCharges <= 0)
        {
            awaitingConfirmation = false;
            preAttemptWindCharges = -1;
            attemptCountSinceConfirm = 0;
        }
    }

    /**
     * Returns true when a local confirmation window or server speed-boost timer indicates an active boost.
     */
    public boolean isSpeedBoostActive(int currentTick, int serverBoostTicksRemaining)
    {
        return currentTick < speedBoostUntilTick || serverBoostTicksRemaining > 1;
    }

    /**
     * Determines whether a Wind Mote release should be dispatched on {@code currentTick}.
     */
    public boolean shouldRelease(
            SailingSnapshot snapshot,
            SailingHelperConfig.WindMoteMode mode,
            boolean inTrial,
            boolean approachingFetidPool,
            boolean nearTrialHotspot,
            int currentTick)
    {
        return shouldRelease(snapshot, mode, inTrial, approachingFetidPool, nearTrialHotspot, false, currentTick);
    }

    /**
     * Determines whether a Wind Mote release should be dispatched on {@code currentTick},
     * optionally dumping remaining charges throughout the Lap 3 final sprint zone.
     */
    public boolean shouldRelease(
            SailingSnapshot snapshot,
            SailingHelperConfig.WindMoteMode mode,
            boolean inTrial,
            boolean approachingFetidPool,
            boolean nearTrialHotspot,
            boolean inFinalSprintBoostZone,
            int currentTick)
    {
        if (snapshot == null || mode == null)
        {
            return false;
        }
        if (!snapshot.isBoardedBoat() || !snapshot.isMovingForward() || snapshot.getWindCharges() <= 0)
        {
            return false;
        }
        if (isSpeedBoostActive(currentTick, snapshot.getSpeedBoostTicksRemaining()))
        {
            return false;
        }
        if (currentTick - lastAttemptTick < WIND_MOTE_RETRY_TICKS)
        {
            return false;
        }
        switch (mode)
        {
            case FETID_POOLS_ONLY:
                return inTrial && approachingFetidPool;
            case FETID_POOLS_AND_HOTSPOTS:
                return inTrial && (approachingFetidPool || nearTrialHotspot || inFinalSprintBoostZone);
            case TRIAL_HOTSPOTS_ONLY:
                return inTrial && (nearTrialHotspot || inFinalSprintBoostZone);
            case TRIAL_HOTSPOTS_AND_FULL:
                return nearTrialHotspot
                        || (inTrial && inFinalSprintBoostZone)
                        || (snapshot.getMaxWindCharges() > 0 && snapshot.getWindCharges() >= snapshot.getMaxWindCharges());
            case ALWAYS_WHEN_MOVING:
                return currentTick - lastAttemptTick >= WIND_MOTE_ALWAYS_COOLDOWN_TICKS;
            default:
                return false;
        }
    }

    /**
     * Cyclic offset (0, 1, 2) used to rotate dispatch surfaces when an earlier attempt was not confirmed.
     */
    public int getDispatchPreferenceOffset()
    {
        return Math.floorMod(attemptCountSinceConfirm, 3);
    }

    /**
     * Marks a dispatch attempt as sent and advances the retry-rotation offset.
     */
    public void markDispatched(int currentTick, int currentWindCharges)
    {
        lastAttemptTick = currentTick;
        awaitingConfirmation = true;
        preAttemptWindCharges = currentWindCharges;
        attemptCountSinceConfirm++;
    }
}
