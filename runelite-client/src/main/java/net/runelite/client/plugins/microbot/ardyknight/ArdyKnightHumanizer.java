package net.runelite.client.plugins.microbot.ardyknight;

import lombok.Getter;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable humanization engine for the Ardy Knight Helper plugin.
 * Built on top of {@link HelperHumanizer} to provide right-skewed pickpocket cadence,
 * session fatigue/warm-up/attention curves with off-Knight rest recovery, stun overshoot
 * and post-stun recovery latency, fuzzy HP eat thresholds, notice latency, Shadow Veil
 * recast drift, natural inventory slot selection, and intra-hull click micro-drift.
 */
public final class ArdyKnightHumanizer
{
    public static final int DEFAULT_OFF_MAINTENANCE_PAUSE_MS = 450;
    public static final long REST_RECOVERY_THRESHOLD_MS = 5_000L;
    public static final double MAX_RHYTHM_DRIFT_MS = 8.0;
    public static final double MAX_KNIGHT_MICRO_DRIFT_STEP_PX = 2.5;

    public enum MaintenanceActionType
    {
        EQUIP_DODGY,
        OPEN_COIN_POUCHES,
        CAST_SHADOW_VEIL
    }

    @Getter
    private final HelperHumanizer core;

    private int activeEatHpPercent = -1;
    private int lastBaseEatHpPercent = -1;
    private HelperHumanizationProfile lastEatRollProfile = null;
    private long lastHoverStoppedAtMs = 0L;

    public ArdyKnightHumanizer()
    {
        this(new HelperHumanizer());
    }

    public ArdyKnightHumanizer(Random random, LongSupplier clockMillis)
    {
        this(new HelperHumanizer(random, clockMillis));
    }

    public ArdyKnightHumanizer(HelperHumanizer core)
    {
        this.core = core != null ? core : new HelperHumanizer();
    }

    public boolean ensurePersonalityForAccount(String accountName)
    {
        return core.ensurePersonalityForAccount(accountName);
    }

    public void onSessionStart()
    {
        core.onSessionStart();
    }

    public void onGameTick(int totalTicks, HelperHumanizationProfile profile)
    {
        core.onActivityTick(totalTicks, profile);
    }

    public void onPouchCycleCompleted(HelperHumanizationProfile profile)
    {
        core.recordCompletedCycle();
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            core.resetAttentionForOff();
            core.resetPeriodPerformanceForOff();
        }
        else
        {
            core.reanchorAttention(profile);
            core.rollPeriodPerformanceFactor(profile);
        }
    }

    public void onHoverStarted(long nowMs)
    {
        core.onSessionStart();
        if (lastHoverStoppedAtMs > 0L && nowMs > lastHoverStoppedAtMs)
        {
            long idleMs = nowMs - lastHoverStoppedAtMs;
            if (idleMs >= REST_RECOVERY_THRESHOLD_MS)
            {
                core.recordRestRecovery(idleMs);
            }
        }
        lastHoverStoppedAtMs = 0L;
    }

    public void onHoverStopped(long nowMs)
    {
        if (nowMs > 0L)
        {
            lastHoverStoppedAtMs = nowMs;
        }
    }

    public void resetSession()
    {
        core.resetSession();
        activeEatHpPercent = -1;
        lastBaseEatHpPercent = -1;
        lastEatRollProfile = null;
        lastHoverStoppedAtMs = 0L;
    }

    public double getCombinedSpeedMultiplier(HelperHumanizationProfile profile)
    {
        return core.getCombinedSpeedMultiplier(profile);
    }

    public int samplePickpocketIntervalMs(
            int minMs,
            int maxMs,
            int targetMeanMs,
            int stdDevMs,
            boolean enableHesitations,
            boolean enableLongerMicroPauses,
            double rhythmOffsetMs,
            HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return ArdyKnightDecisionEngine.rollHumanClickDelayMs(
                    minMs, maxMs, targetMeanMs, stdDevMs, enableHesitations, rhythmOffsetMs, core.getRandom());
        }

        int low = Math.max(ArdyKnightDecisionEngine.MIN_CLICK_DELAY_FLOOR_MS, Math.min(minMs, maxMs));
        int high = Math.max(low, Math.max(minMs, maxMs));
        int safeSd = Math.max(1, stdDevMs);

        double speedMult = getCombinedSpeedMultiplier(profile);
        double speedFactor = 1.0 + (speedMult - 1.0) * 0.65;
        double effectiveTarget = targetMeanMs * speedFactor + rhythmOffsetMs;

        int effectiveMin = Math.max(
                ArdyKnightDecisionEngine.MIN_CLICK_DELAY_FLOOR_MS,
                (int) Math.round(low * Math.min(1.0, speedFactor)));
        int effectiveMax = Math.max(
                effectiveMin,
                (int) Math.round(high * Math.max(1.0, speedFactor)));

        HelperHumanizer.AccountPersonality p = core.getPersonality();
        double lapseMult = p != null ? p.getLapseRateMultiplier() : 1.0;

        if (enableLongerMicroPauses)
        {
            double baseMicroPause;
            double baseLapse;
            switch (profile)
            {
                case FAST:
                    baseMicroPause = 0.0020;
                    baseLapse = 0.008;
                    break;
                case CAREFUL:
                    baseMicroPause = 0.0055;
                    baseLapse = 0.022;
                    break;
                case BALANCED:
                default:
                    baseMicroPause = 0.0035;
                    baseLapse = 0.014;
                    break;
            }
            if (core.getRandom().nextDouble() < HelperHumanizer.clamp(baseMicroPause * lapseMult, 0.001, 0.012))
            {
                return core.sampleMicroPauseMs(profile);
            }
            if (core.getRandom().nextDouble() < HelperHumanizer.clamp(baseLapse * lapseMult, 0.003, 0.045))
            {
                return core.sampleLapseMs(profile);
            }
        }

        if (enableHesitations)
        {
            double hesChance = HelperHumanizer.clamp(ArdyKnightDecisionEngine.DEFAULT_HESITATION_CHANCE * lapseMult, 0.015, 0.08);
            if (core.getRandom().nextDouble() < hesChance)
            {
                return core.sampleLogNormalMs(effectiveMax + 20, effectiveMax + 110, 1.0);
            }
        }

        if (effectiveMin == effectiveMax)
        {
            return effectiveMin;
        }

        double relSigma = safeSd / Math.max(40.0, effectiveTarget);
        return core.sampleLogNormalAroundTargetMs(effectiveMin, effectiveMax, effectiveTarget, relSigma, 1.0);
    }

    public double stepRhythmDriftMs(double currentOffsetMs, HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return ArdyKnightDecisionEngine.stepRhythmDriftMs(currentOffsetMs, core.getRandom());
        }
        double next = currentOffsetMs * 0.88 + core.getRandom().nextGaussian() * 2.0;
        return HelperHumanizer.reflectIntoBounds(next, -MAX_RHYTHM_DRIFT_MS, MAX_RHYTHM_DRIFT_MS);
    }

    public int rollStunOvershootClicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double roll = core.getRandom().nextDouble();
        switch (profile)
        {
            case FAST:
                if (roll < 0.72)
                {
                    return 0;
                }
                return roll < 0.94 ? 1 : 2;
            case CAREFUL:
                if (roll < 0.40)
                {
                    return 0;
                }
                if (roll < 0.75)
                {
                    return 1;
                }
                return roll < 0.93 ? 2 : 3;
            case BALANCED:
            default:
                if (roll < 0.55)
                {
                    return 0;
                }
                return roll < 0.88 ? 1 : 2;
        }
    }

    public int sampleStunResumeDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(80, 210, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(220, 520, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(140, 360, scale);
        }
    }

    public int getOrRollEatHpPercent(int basePercent, HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            activeEatHpPercent = basePercent;
            lastBaseEatHpPercent = basePercent;
            lastEatRollProfile = profile;
            return basePercent;
        }
        if (activeEatHpPercent < 0 || lastBaseEatHpPercent != basePercent || lastEatRollProfile != profile)
        {
            return rerollEatHpPercent(basePercent, profile);
        }
        return activeEatHpPercent;
    }

    public int rerollEatHpPercent(int basePercent, HelperHumanizationProfile profile)
    {
        lastBaseEatHpPercent = basePercent;
        lastEatRollProfile = profile;
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            activeEatHpPercent = basePercent;
            return basePercent;
        }
        int floor = Math.max(10, Math.min(basePercent, 15));
        activeEatHpPercent = core.fuzzThreshold(basePercent, 3, 5, 7, floor, 95, profile);
        return activeEatHpPercent;
    }

    public int sampleNoticeTicks(HelperHumanizationProfile profile, boolean urgent)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        if (urgent)
        {
            return core.getRandom().nextDouble() < 0.25 ? 1 : 0;
        }
        return core.sampleNoticeTicks(profile);
    }

    public int rollShadowVeilRecastDriftTicks(HelperHumanizationProfile profile)
    {
        return core.rollCooldownRecastDriftTicks(profile);
    }

    public int sampleMaintenanceDelayMs(HelperHumanizationProfile profile, boolean isEat, boolean criticalHp)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        if (criticalHp)
        {
            return core.sampleActionDelayMs(profile);
        }
        if (isEat)
        {
            return core.sampleSafeRoutineDelayMs(profile);
        }
        return core.sampleRoutineActionDelayMs(profile);
    }

    public int samplePostMaintenancePauseMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return DEFAULT_OFF_MAINTENANCE_PAUSE_MS;
        }
        return core.sampleLogNormalMs(140, 380, getCombinedSpeedMultiplier(profile));
    }

    public List<MaintenanceActionType> rollMaintenanceActionOrder(HelperHumanizationProfile profile)
    {
        return core.weightedShuffle(
                Arrays.asList(MaintenanceActionType.values()),
                new double[]{2.0, 1.8, 1.2},
                profile);
    }

    public int selectNaturalSlot(
            List<Integer> slots,
            Map<Integer, Point> slotCenters,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        return core.selectNaturalInventorySlot(slots, slotCenters, cursorPos, profile);
    }

    public int rollClicksUntilMicroDrift(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return Integer.MAX_VALUE;
        }
        return core.sampleGeometricTicks(4, 10.0, 35);
    }

    public Point sampleKnightReturnPoint(
            Shape hull,
            Polygon tilePoly,
            Point fallback,
            Rectangle viewport,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return fallback;
        }
        if (hull != null)
        {
            Point hullPt = core.samplePointInShape(hull, viewport, cursorPos, profile);
            if (hullPt != null)
            {
                return hullPt;
            }
        }
        if (tilePoly != null && fallback != null)
        {
            Point tilePt = core.jitterPointInTile(tilePoly, fallback, viewport, cursorPos, profile);
            if (tilePt != null)
            {
                return tilePt;
            }
        }
        return fallback;
    }

    public Point sampleKnightMicroDriftPoint(
            Point current,
            Shape hull,
            Polygon tilePoly,
            Rectangle viewport,
            HelperHumanizationProfile profile)
    {
        if (current == null || profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return current;
        }
        Shape targetShape = hull != null ? hull : tilePoly;
        if (targetShape == null)
        {
            return current;
        }
        Point drifted = core.sampleMicroDriftPointInShape(
                current, targetShape, viewport, MAX_KNIGHT_MICRO_DRIFT_STEP_PX, profile);
        if (drifted != null)
        {
            return drifted;
        }
        return current;
    }

    public int rollTabGlanceCooldownTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return Integer.MAX_VALUE;
        }
        return core.sampleGeometricTicks(90, 90.0, 300);
    }

    public boolean shouldGlanceHarmlessTabDuringStun(HelperHumanizationProfile profile)
    {
        return core.shouldGlanceHarmlessTabDuringPause(profile);
    }

    public InterfaceTab pickHarmlessGlanceTab()
    {
        return core.pickHarmlessGlanceTab();
    }
}
