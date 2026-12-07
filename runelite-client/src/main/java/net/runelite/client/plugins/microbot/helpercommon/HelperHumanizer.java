package net.runelite.client.plugins.microbot.helpercommon;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.util.antiban.SessionFatigue;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;

/**
 * Shared, pure, unit-testable humanization engine for Microbot helper plugins.
 * Provides continuous attention/fatigue curves with rest recovery and warm-up,
 * rejection-resampled log-normal reaction timings with lapse and micro-pause tails,
 * per-account parameter vectors with weekly drift, sticky Markov habits,
 * anisotropic click scatter with micro-drift, weighted priority shuffling,
 * natural inventory slot selection, and safety-gated minor mistake sampling.
 */
public final class HelperHumanizer
{
    public static final int SAFE_PITCH_MIN = 260;
    public static final int SAFE_PITCH_MAX = 380;

    public static final double SESSION_FATIGUE_HOURLY_SLOWDOWN = 0.04;
    public static final double SESSION_FATIGUE_MAX_EXTRA = 0.30;
    public static final long MILLIS_PER_WEEK = 7L * 24L * 3600L * 1000L;

    public enum InventoryOrderStyle
    {
        NEAREST_CURSOR,
        COLUMN_FIRST,
        BOTTOM_UP,
        ROW_FIRST
    }

    public enum CameraInputStyle
    {
        MIDDLE_MOUSE_DRAG,
        ARROW_KEYS,
        MIXED
    }

    @Value
    public static class InventorySlotMatch
    {
        int slot;
        int itemId;
    }

    @Value
    public static class AccountPersonality
    {
        InterfaceTab preferredHomeTab;
        InventoryOrderStyle inventoryOrderStyle;
        double reactionBias;
        double sigmaMultiplier;
        double lapseRateMultiplier;
        double doubleClickRateMultiplier;
        double habitStickiness;
        CameraInputStyle cameraInputStyle;
        int preferredYawSign;
        double yawDirectionBias;
        double aimBiasX;
        double aimBiasY;
        double nonUrgentRangeScale;
        double warmupPeakExtra;
        double warmupTauMinutes;
    }

    /**
     * Two-state sticky Markov chain modeling human habit persistence across consecutive actions.
     */
    public static final class StickyHabit
    {
        @Getter
        private boolean initialized;
        @Getter
        private boolean state;

        public void reset()
        {
            initialized = false;
            state = false;
        }

        public boolean next(Random rng, double stationaryProb, double stickiness)
        {
            Random r = rng != null ? rng : new Random();
            double p = clamp(stationaryProb, 0.0, 1.0);
            double s = clamp(stickiness, 0.0, 0.96);
            if (!initialized)
            {
                state = r.nextDouble() < p;
                initialized = true;
                return state;
            }
            double alpha = 1.0 - s;
            if (state)
            {
                if (r.nextDouble() < alpha * (1.0 - p))
                {
                    state = false;
                }
            }
            else if (r.nextDouble() < alpha * p)
            {
                state = true;
            }
            return state;
        }
    }

    @Getter
    private final Random random;
    private final LongSupplier clockMillis;
    private final DoubleSupplier externalFatigueSupplier;

    @Getter
    private AccountPersonality personality;

    private long sessionStartMillis = 0L;
    private double initialFatigueOffsetMinutes = 0.0;
    private double recoveredFatigueMinutes = 0.0;
    @Getter
    private int cyclesCompletedThisSession = 0;

    @Getter
    private double attentionMultiplier = 1.0;
    private double attentionAnchorStart = 1.0;
    private double attentionAnchorTarget = 1.0;
    private int attentionSegmentTicks = 30;
    private int lastAttentionTick = -100;

    @Getter
    private double currentPeriodPerformanceMultiplier = 1.0;

    private String seededAccountKey = null;
    private long seededWeekBucket = Long.MIN_VALUE;

    private final StickyHabit returnHomeTabHabit = new StickyHabit();
    private final StickyHabit anticipatoryHoverHabit = new StickyHabit();

    public HelperHumanizer()
    {
        this(
                new Random(),
                System::currentTimeMillis,
                () -> SessionFatigue.isActive() ? SessionFatigue.multiplier() : 0.0
        );
    }

    public HelperHumanizer(Random random, LongSupplier clockMillis)
    {
        this(random, clockMillis, () -> 0.0);
    }

    public HelperHumanizer(Random random, LongSupplier clockMillis, DoubleSupplier externalFatigueSupplier)
    {
        this.random = random != null ? random : new Random();
        this.clockMillis = clockMillis != null ? clockMillis : System::currentTimeMillis;
        this.externalFatigueSupplier = externalFatigueSupplier != null ? externalFatigueSupplier : () -> 0.0;
        this.personality = derivePersonality(null);
    }

    public long getCurrentWeekBucket()
    {
        return Math.max(0L, clockMillis.getAsLong()) / MILLIS_PER_WEEK;
    }

    public void resetSession()
    {
        sessionStartMillis = 0L;
        initialFatigueOffsetMinutes = 0.0;
        recoveredFatigueMinutes = 0.0;
        cyclesCompletedThisSession = 0;
        attentionMultiplier = 1.0;
        attentionAnchorStart = 1.0;
        attentionAnchorTarget = 1.0;
        attentionSegmentTicks = 30;
        lastAttentionTick = -100;
        currentPeriodPerformanceMultiplier = 1.0;
        returnHomeTabHabit.reset();
        anticipatoryHoverHabit.reset();
    }

    /**
     * Ensures an account-seeded personality exists and refreshes when account name or week bucket changes.
     *
     * @return true if personality was freshly derived or rotated
     */
    public boolean ensurePersonalityForAccount(String accountName)
    {
        String normalized = accountName == null ? "" : accountName.trim().toLowerCase(Locale.ROOT);
        long weekBucket = getCurrentWeekBucket();
        if (seededAccountKey == null
                || weekBucket != seededWeekBucket
                || (!normalized.isEmpty() && !normalized.equals(seededAccountKey)))
        {
            seededAccountKey = normalized.isEmpty() ? "__session__" : normalized;
            seededWeekBucket = weekBucket;
            this.personality = derivePersonality(normalized.isEmpty() ? null : normalized);
            return true;
        }
        return false;
    }

    /**
     * Derives a rich per-account parameter vector deterministically from account name,
     * with a gentle 18% weekly drift component for mutable habits.
     */
    public AccountPersonality derivePersonality(String accountName)
    {
        long baseSeed;
        long weeklySeed;
        long weekBucket = getCurrentWeekBucket();
        if (accountName == null || accountName.trim().isEmpty())
        {
            baseSeed = random.nextLong();
            weeklySeed = baseSeed ^ (weekBucket * 0x9E3779B97F4A7C15L);
        }
        else
        {
            String normalized = accountName.trim().toLowerCase(Locale.ROOT);
            baseSeed = hash64(normalized.getBytes(StandardCharsets.UTF_8));
            weeklySeed = hash64((normalized + ":w" + weekBucket).getBytes(StandardCharsets.UTF_8));
        }

        Random r = new Random(baseSeed);
        Random wr = new Random(weeklySeed);

        InterfaceTab homeTab = r.nextDouble() < 0.65 ? InterfaceTab.INVENTORY : InterfaceTab.PRAYER;
        InventoryOrderStyle[] invStyles = InventoryOrderStyle.values();
        InventoryOrderStyle invStyle = invStyles[r.nextInt(invStyles.length)];
        double bias = 0.92 + r.nextDouble() * 0.16; // 0.92..1.08

        double baseSigmaMult = 0.84 + r.nextDouble() * 0.36; // 0.84..1.20
        double baseLapseMult = 0.72 + r.nextDouble() * 0.60; // 0.72..1.32
        double baseDoubleClickMult = 0.72 + r.nextDouble() * 0.56; // 0.72..1.28
        double baseStickiness = 0.81 + r.nextDouble() * 0.11; // 0.81..0.92

        double camRoll = r.nextDouble();
        CameraInputStyle camStyle = camRoll < 0.60
                ? CameraInputStyle.MIDDLE_MOUSE_DRAG
                : (camRoll < 0.80 ? CameraInputStyle.ARROW_KEYS : CameraInputStyle.MIXED);
        int prefYawSign = r.nextBoolean() ? 1 : -1;
        double baseYawBias = 0.62 + r.nextDouble() * 0.20; // 0.62..0.82
        double aimBiasX = (r.nextDouble() * 2.0 - 1.0) * 0.18;
        double aimBiasY = (r.nextDouble() * 2.0 - 1.0) * 0.18;
        double baseRangeScale = 0.86 + r.nextDouble() * 0.30; // 0.86..1.16

        double warmupPeak = 0.06 + r.nextDouble() * 0.08; // 0.06..0.14
        double warmupTau = 4.0 + r.nextDouble() * 5.0; // 4.0..9.0 minutes

        // Gentle 18% weekly drift on mutable habits
        double sigmaMult = clamp(0.82 * baseSigmaMult + 0.18 * (0.84 + wr.nextDouble() * 0.36), 0.80, 1.24);
        double lapseMult = clamp(0.82 * baseLapseMult + 0.18 * (0.72 + wr.nextDouble() * 0.60), 0.68, 1.38);
        double doubleClickMult = clamp(0.82 * baseDoubleClickMult + 0.18 * (0.72 + wr.nextDouble() * 0.56), 0.68, 1.32);
        double stickiness = clamp(0.82 * baseStickiness + 0.18 * (0.81 + wr.nextDouble() * 0.11), 0.78, 0.94);
        double yawBias = clamp(0.82 * baseYawBias + 0.18 * (0.62 + wr.nextDouble() * 0.20), 0.58, 0.86);
        double rangeScale = clamp(0.82 * baseRangeScale + 0.18 * (0.86 + wr.nextDouble() * 0.30), 0.84, 1.20);

        return new AccountPersonality(
                homeTab,
                invStyle,
                bias,
                sigmaMult,
                lapseMult,
                doubleClickMult,
                stickiness,
                camStyle,
                prefYawSign,
                yawBias,
                aimBiasX,
                aimBiasY,
                rangeScale,
                warmupPeak,
                warmupTau
        );
    }

    public static long hash64(byte[] bytes)
    {
        long h = 0x9E3779B97F4A7C15L;
        if (bytes == null)
        {
            return h;
        }
        for (byte b : bytes)
        {
            h ^= (b & 0xFFL);
            h *= 0xBF58476D1CE4E5B9L;
            h ^= (h >>> 31);
        }
        return h;
    }

    public void onSessionStart()
    {
        if (sessionStartMillis == 0L)
        {
            sessionStartMillis = clockMillis.getAsLong();
            double externalMult = externalFatigueSupplier.getAsDouble();
            if (externalMult > 1.0)
            {
                double extra = Math.min(SESSION_FATIGUE_MAX_EXTRA, externalMult - 1.0);
                initialFatigueOffsetMinutes = (extra / SESSION_FATIGUE_HOURLY_SLOWDOWN) * 60.0;
            }
        }
    }

    public void recordCompletedCycle()
    {
        cyclesCompletedThisSession++;
    }

    public void resetAttentionForOff()
    {
        attentionMultiplier = 1.0;
        attentionAnchorStart = 1.0;
        attentionAnchorTarget = 1.0;
    }

    public void resetPeriodPerformanceForOff()
    {
        currentPeriodPerformanceMultiplier = 1.0;
    }

    public void reanchorAttention(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            resetAttentionForOff();
            return;
        }
        attentionAnchorStart = attentionMultiplier;
        attentionAnchorTarget = sampleNextAttentionTarget(profile, attentionMultiplier);
    }

    public void onActivityTick(int totalTicks, HelperHumanizationProfile profile)
    {
        onSessionStart();
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            resetAttentionForOff();
            return;
        }
        if (lastAttentionTick < -50 || totalTicks < lastAttentionTick)
        {
            lastAttentionTick = totalTicks;
            attentionSegmentTicks = sampleSkewedTicks(18, 12.0, 0.35, 50);
            attentionAnchorStart = attentionMultiplier;
            attentionAnchorTarget = sampleNextAttentionTarget(profile, attentionMultiplier);
        }
        else if (totalTicks - lastAttentionTick >= attentionSegmentTicks)
        {
            lastAttentionTick = totalTicks;
            attentionSegmentTicks = sampleSkewedTicks(18, 12.0, 0.35, 50);
            attentionAnchorStart = attentionMultiplier;
            attentionAnchorTarget = sampleNextAttentionTarget(profile, attentionMultiplier);
        }
        double t = clamp((double) (totalTicks - lastAttentionTick) / Math.max(1, attentionSegmentTicks), 0.0, 1.0);
        double smoothT = 0.5 - 0.5 * Math.cos(Math.PI * t);
        attentionMultiplier = attentionAnchorStart + (attentionAnchorTarget - attentionAnchorStart) * smoothT;
    }

    /**
     * Ornstein-Uhlenbeck mean-reverting attention wave with reflective bounds so values
     * never pile up on min/max boundaries.
     */
    public double stepAttentionWave(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            resetAttentionForOff();
            return 1.0;
        }
        double next = sampleNextAttentionTarget(profile, attentionMultiplier);
        attentionAnchorStart = next;
        attentionAnchorTarget = next;
        attentionMultiplier = next;
        return attentionMultiplier;
    }

    public double sampleNextAttentionTarget(HelperHumanizationProfile profile, double current)
    {
        double minBound;
        double maxBound;
        switch (profile)
        {
            case FAST:
                minBound = 0.92;
                maxBound = 1.12;
                break;
            case CAREFUL:
                minBound = 0.90;
                maxBound = 1.24;
                break;
            case BALANCED:
            default:
                minBound = 0.90;
                maxBound = 1.18;
                break;
        }
        double raw = current + 0.25 * (1.0 - current) + random.nextGaussian() * 0.06;
        return reflectIntoBounds(raw, minBound, maxBound);
    }

    public void rollPeriodPerformanceFactor(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            currentPeriodPerformanceMultiplier = 1.0;
            return;
        }
        double offChance;
        switch (profile)
        {
            case FAST:
                offChance = 0.07;
                break;
            case CAREFUL:
                offChance = 0.16;
                break;
            case BALANCED:
            default:
                offChance = 0.12;
                break;
        }
        if (random.nextDouble() < offChance)
        {
            currentPeriodPerformanceMultiplier = reflectIntoBounds(1.23 + random.nextGaussian() * 0.06, 1.13, 1.35);
        }
        else
        {
            currentPeriodPerformanceMultiplier = reflectIntoBounds(1.01 + random.nextGaussian() * 0.035, 0.94, 1.09);
        }
    }

    public void recordRestRecovery(long restDurationMs)
    {
        if (restDurationMs <= 0L || sessionStartMillis <= 0L)
        {
            return;
        }
        double restMinutes = restDurationMs / 60_000.0;
        double currentElapsed = Math.max(0.0,
                (clockMillis.getAsLong() - sessionStartMillis) / 60_000.0 + initialFatigueOffsetMinutes);
        recoveredFatigueMinutes = Math.min(currentElapsed, recoveredFatigueMinutes + restMinutes * 8.0);
    }

    public double getFatigueMultiplier(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF || sessionStartMillis <= 0L)
        {
            return 1.0;
        }
        long elapsedMs = Math.max(0L, clockMillis.getAsLong() - sessionStartMillis);
        double effectiveMinutes = Math.max(0.0,
                (elapsedMs / 60_000.0) + initialFatigueOffsetMinutes - recoveredFatigueMinutes);
        double baseExtra = Math.min(SESSION_FATIGUE_MAX_EXTRA, (effectiveMinutes / 60.0) * SESSION_FATIGUE_HOURLY_SLOWDOWN);
        double profileScale;
        switch (profile)
        {
            case FAST:
                profileScale = 0.50;
                break;
            case CAREFUL:
                profileScale = 1.25;
                break;
            case BALANCED:
            default:
                profileScale = 1.0;
                break;
        }
        return 1.0 + baseExtra * profileScale;
    }

    public double getWarmupMultiplier(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF || sessionStartMillis <= 0L)
        {
            return 1.0;
        }
        long elapsedMs = Math.max(0L, clockMillis.getAsLong() - sessionStartMillis);
        double elapsedMinutes = elapsedMs / 60_000.0;
        double peak = personality != null ? personality.getWarmupPeakExtra() : 0.09;
        double tau = personality != null ? personality.getWarmupTauMinutes() : 6.0;
        double profileScale;
        switch (profile)
        {
            case FAST:
                profileScale = 0.65;
                break;
            case CAREFUL:
                profileScale = 1.25;
                break;
            case BALANCED:
            default:
                profileScale = 1.0;
                break;
        }
        double timeDecay = Math.exp(-elapsedMinutes / Math.max(1.0, tau));
        double cycleDecay = Math.exp(-cyclesCompletedThisSession / 4.0);
        return 1.0 + peak * profileScale * timeDecay * cycleDecay;
    }

    public double getCombinedSpeedMultiplier(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 1.0;
        }
        double bias = personality != null ? personality.getReactionBias() : 1.0;
        double raw = bias
                * attentionMultiplier
                * getFatigueMultiplier(profile)
                * getWarmupMultiplier(profile)
                * currentPeriodPerformanceMultiplier;
        switch (profile)
        {
            case FAST:
                return clamp(raw, 0.90, 1.24);
            case CAREFUL:
                return clamp(raw, 0.85, 1.48);
            case BALANCED:
            default:
                return clamp(raw, 0.86, 1.35);
        }
    }

    // =========================================================================
    // Log-Normal Distributions, Lapses, Micro-Pauses & Phase Breaking
    // =========================================================================

    /**
     * Draws a log-normal millisecond delay strictly inside [minMs, maxMs] using
     * rejection resampling (and a smooth interior triangular fallback) so delays never
     * pile up on the min/max edges.
     */
    public int sampleLogNormalMs(int minMs, int maxMs, double scale)
    {
        if (maxMs <= 0 || maxMs <= minMs)
        {
            return Math.max(0, minMs);
        }
        int effectiveMin = Math.max(0, minMs);
        int span = maxMs - effectiveMin;
        double baseMedian = effectiveMin + span * 0.36;
        double effectiveMedian = clamp(
                baseMedian * Math.max(0.5, scale),
                effectiveMin + span * 0.12,
                effectiveMin + span * 0.78);
        double personalitySigma = personality != null ? personality.getSigmaMultiplier() : 1.0;
        double effectiveSigma = clamp(0.28 * personalitySigma * Math.max(0.85, scale), 0.21, 0.55);
        double logMedian = Math.log(Math.max(1.0, effectiveMedian));

        for (int attempt = 0; attempt < 24; attempt++)
        {
            double sample = Math.exp(logMedian + effectiveSigma * random.nextGaussian());
            int rounded = (int) Math.round(sample);
            if (rounded >= effectiveMin && rounded <= maxMs)
            {
                return rounded;
            }
        }
        double u = (random.nextDouble() + random.nextDouble()) * 0.5;
        return effectiveMin + (int) Math.round(span * u);
    }

    /**
     * Draws a rejection-resampled log-normal millisecond delay centered around a caller-provided
     * target median within [minMs, maxMs] so custom user cadences never pile up on bounds.
     */
    public int sampleLogNormalAroundTargetMs(int minMs, int maxMs, double targetMedianMs, double sigma, double scale)
    {
        if (maxMs <= 0 || maxMs <= minMs)
        {
            return Math.max(0, minMs);
        }
        int effectiveMin = Math.max(0, minMs);
        int span = maxMs - effectiveMin;
        double effectiveMedian = clamp(
                targetMedianMs * Math.max(0.5, scale),
                effectiveMin + span * 0.12,
                effectiveMin + span * 0.88);
        double personalitySigma = personality != null ? personality.getSigmaMultiplier() : 1.0;
        double effectiveSigma = clamp(Math.max(0.04, sigma) * personalitySigma * Math.max(0.85, scale), 0.04, 0.55);
        double logMedian = Math.log(Math.max(1.0, effectiveMedian));

        for (int attempt = 0; attempt < 24; attempt++)
        {
            double sample = Math.exp(logMedian + effectiveSigma * random.nextGaussian());
            int rounded = (int) Math.round(sample);
            if (rounded >= effectiveMin && rounded <= maxMs)
            {
                return rounded;
            }
        }
        double u = (random.nextDouble() + random.nextDouble()) * 0.5;
        return effectiveMin + (int) Math.round(span * u);
    }

    public int sampleLapseMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(400, 1200, getCombinedSpeedMultiplier(profile));
    }

    /**
     * Samples a brief hand-rest micro-pause (1.2s - 5.2s depending on profile) for sustained skilling/helper loops.
     */
    public int sampleMicroPauseMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return sampleLogNormalMs(1200, 2600, scale);
            case CAREFUL:
                return sampleLogNormalMs(2200, 5200, scale);
            case BALANCED:
            default:
                return sampleLogNormalMs(1600, 3800, scale);
        }
    }

    public int sampleActionDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 80;
                baseMax = 180;
                break;
            case CAREFUL:
                baseMin = 180;
                baseMax = 360;
                break;
            case BALANCED:
            default:
                baseMin = 130;
                baseMax = 280;
                break;
        }
        int minMs = clampInt((int) Math.round(baseMin * rangeScale), 60, 260);
        int maxMs = clampInt((int) Math.round(baseMax * rangeScale), minMs + 40, 420);
        return sampleLogNormalMs(minMs, maxMs, scale);
    }

    /**
     * Breaks game-tick phase lock for non-reactive routine actions by adding uniform intra-tick
     * phase [0..599] ms plus an occasional slow lapse tail (400..1200 ms).
     */
    public int sampleRoutineActionDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        int phaseMs = random.nextInt(600);
        double baseLapse;
        switch (profile)
        {
            case FAST:
                baseLapse = 0.025;
                break;
            case CAREFUL:
                baseLapse = 0.065;
                break;
            case BALANCED:
            default:
                baseLapse = 0.045;
                break;
        }
        double lapseMult = personality != null ? personality.getLapseRateMultiplier() : 1.0;
        int reactionMs = random.nextDouble() < clamp(baseLapse * lapseMult, 0.01, 0.12)
                ? sampleLapseMs(profile)
                : sampleActionDelayMs(profile);
        return phaseMs + reactionMs;
    }

    /**
     * Breaks game-tick phase lock for routine maintenance actions (e.g. non-critical eating)
     * without adding a 1200 ms lapse tail.
     */
    public int sampleSafeRoutineDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return random.nextInt(600) + sampleActionDelayMs(profile);
    }

    /**
     * Samples whole-tick notice latency before reacting to non-urgent resource thresholds.
     */
    public int sampleNoticeTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double baseMean;
        switch (profile)
        {
            case FAST:
                baseMean = 0.40;
                break;
            case CAREFUL:
                baseMean = 1.60;
                break;
            case BALANCED:
            default:
                baseMean = 1.00;
                break;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        double mean = baseMean * getCombinedSpeedMultiplier(profile) * rangeScale;
        return sampleGeometricTicks(0, mean, 8);
    }

    public int samplePostTabSettleMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        int minMs = clampInt((int) Math.round(22 * rangeScale), 18, 45);
        int maxMs = clampInt((int) Math.round(95 * rangeScale), minMs + 30, 130);
        return sampleLogNormalMs(minMs, maxMs, getCombinedSpeedMultiplier(profile));
    }

    public int sampleShiftHoldPreClickMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(25, 95, getCombinedSpeedMultiplier(profile));
    }

    public int sampleShiftReleasePostClickMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(20, 85, getCombinedSpeedMultiplier(profile));
    }

    public int sampleDoubleClickGapMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(65, 155, 1.0);
    }

    public int sampleSkewedTicks(int minTicks, double medianExtra, double sigma, int resampleCap)
    {
        if (resampleCap <= minTicks)
        {
            return Math.max(0, minTicks);
        }
        double effectiveMed = Math.max(0.25, medianExtra);
        double logMed = Math.log(effectiveMed);
        for (int attempt = 0; attempt < 24; attempt++)
        {
            int extra = (int) Math.round(Math.exp(logMed + sigma * random.nextGaussian()));
            int candidate = minTicks + Math.max(0, extra);
            if (candidate <= resampleCap)
            {
                return candidate;
            }
        }
        return minTicks + Math.min(resampleCap - minTicks, (int) Math.round(effectiveMed));
    }

    public int sampleGeometricTicks(int minTicks, double meanExtra, int resampleCap)
    {
        if (meanExtra <= 0.0 || resampleCap <= minTicks)
        {
            return Math.max(0, minTicks);
        }
        double q = meanExtra / (1.0 + meanExtra);
        for (int attempt = 0; attempt < 24; attempt++)
        {
            double u = Math.max(1e-9, random.nextDouble());
            int extra = (int) Math.floor(Math.log(u) / Math.log(q));
            int candidate = minTicks + Math.max(0, extra);
            if (candidate <= resampleCap)
            {
                return candidate;
            }
        }
        return Math.max(0, minTicks);
    }

    public int rollCooldownRecastDriftTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(0, 1.4 * rangeScale, 8);
            case CAREFUL:
                return random.nextDouble() < 0.20
                        ? sampleSkewedTicks(16, 10.0 * rangeScale, 0.42, 42)
                        : sampleSkewedTicks(1, 5.5 * rangeScale, 0.50, 18);
            case BALANCED:
            default:
                return random.nextDouble() < 0.15
                        ? sampleSkewedTicks(11, 7.0 * rangeScale, 0.42, 30)
                        : sampleSkewedTicks(0, 4.0 * rangeScale, 0.52, 14);
        }
    }

    public int rollIdlePauseTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        double longChance;
        double shortChance;
        switch (profile)
        {
            case FAST:
                longChance = 0.05;
                shortChance = 0.22;
                break;
            case CAREFUL:
                longChance = 0.12;
                shortChance = 0.55;
                break;
            case BALANCED:
            default:
                longChance = 0.08;
                shortChance = 0.40;
                break;
        }
        double roll = random.nextDouble();
        if (roll < longChance)
        {
            switch (profile)
            {
                case FAST:
                    return sampleSkewedTicks(15, 10.0, 0.42, 48);
                case CAREFUL:
                    return sampleSkewedTicks(28, 32.0, 0.45, 125);
                case BALANCED:
                default:
                    return sampleSkewedTicks(22, 24.0, 0.45, 105);
            }
        }
        if (roll < longChance + shortChance)
        {
            switch (profile)
            {
                case FAST:
                    return sampleSkewedTicks(2, 1.5, 0.45, 8);
                case CAREFUL:
                    return sampleSkewedTicks(3, 4.5, 0.48, 18);
                case BALANCED:
                default:
                    return sampleSkewedTicks(2, 3.2, 0.48, 14);
            }
        }
        return 0;
    }

    public int rollIdleFidgetIntervalTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 100;
        }
        switch (profile)
        {
            case FAST:
                return sampleSkewedTicks(5, 5.0, 0.42, 18);
            case CAREFUL:
                return sampleSkewedTicks(6, 7.5, 0.45, 24);
            case BALANCED:
            default:
                return sampleSkewedTicks(6, 6.0, 0.45, 20);
        }
    }

    // =========================================================================
    // Priority Shuffling, Fuzzy Thresholds & Natural Inventory Slot Selection
    // =========================================================================

    /**
     * Weighted shuffle (Efraimidis-Spirakis) of items given relative weights.
     * Preserves original order when profile is OFF or weights are absent.
     */
    public <T> List<T> weightedShuffle(List<T> items, double[] weights, HelperHumanizationProfile profile)
    {
        if (items == null || items.isEmpty())
        {
            return Collections.emptyList();
        }
        if (profile == null || profile == HelperHumanizationProfile.OFF || items.size() <= 1)
        {
            return new ArrayList<>(items);
        }
        int n = items.size();
        double[] keys = new double[n];
        Integer[] indices = new Integer[n];
        for (int i = 0; i < n; i++)
        {
            double w = (weights != null && i < weights.length) ? Math.max(0.05, weights[i]) : 1.0;
            double u = Math.max(1e-9, random.nextDouble());
            keys[i] = -Math.log(u) / w;
            indices[i] = i;
        }
        Arrays.sort(indices, Comparator.comparingDouble(idx -> keys[idx]));
        List<T> ordered = new ArrayList<>(n);
        for (int idx : indices)
        {
            ordered.add(items.get(idx));
        }
        return ordered;
    }

    public int fuzzThreshold(
            int base,
            int fastSpread,
            int balancedSpread,
            int carefulSpread,
            int minBound,
            int maxBound,
            HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return clampInt(base, minBound, maxBound);
        }
        int spread = spreadForProfile(profile, fastSpread, balancedSpread, carefulSpread);
        return clampInt(base + symmetricOffset(spread), minBound, maxBound);
    }

    public int spreadForProfile(HelperHumanizationProfile profile, int fast, int balanced, int careful)
    {
        if (profile == null)
        {
            return balanced;
        }
        switch (profile)
        {
            case FAST:
                return fast;
            case CAREFUL:
                return careful;
            case BALANCED:
            default:
                return balanced;
        }
    }

    public int symmetricOffset(int spread)
    {
        if (spread <= 0)
        {
            return 0;
        }
        double val = (random.nextGaussian() * 0.45) * spread;
        return clampInt((int) Math.round(val), -spread, spread);
    }

    /**
     * Picks an inventory slot from {@code candidateSlots} using the account's natural scan order
     * (nearest cursor, column-first, bottom-up, or row-first).
     */
    public int selectNaturalInventorySlot(
            List<Integer> candidateSlots,
            Map<Integer, Point> slotCenters,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (candidateSlots == null || candidateSlots.isEmpty())
        {
            return -1;
        }
        if (profile == null || profile == HelperHumanizationProfile.OFF || candidateSlots.size() == 1)
        {
            return candidateSlots.get(0);
        }
        InventoryOrderStyle style = personality != null
                ? personality.getInventoryOrderStyle()
                : InventoryOrderStyle.NEAREST_CURSOR;

        List<Integer> ordered = new ArrayList<>(candidateSlots);
        switch (style)
        {
            case NEAREST_CURSOR:
                if (cursorPos != null)
                {
                    ordered.sort(Comparator.comparingDouble(slot ->
                            distanceBetween(cursorPos, resolveSlotCenter(slot, slotCenters))));
                    int poolSize = Math.min(ordered.size(), random.nextDouble() < 0.72 ? 1 : 2);
                    return ordered.get(random.nextInt(poolSize));
                }
                // fall through to column/row order if cursorPos unavailable
            case COLUMN_FIRST:
                ordered.sort(Comparator
                        .comparingInt((Integer s) -> s % 4)
                        .thenComparingInt(s -> s / 4));
                return ordered.get(random.nextInt(Math.min(2, ordered.size())));
            case BOTTOM_UP:
                ordered.sort(Comparator.reverseOrder());
                return ordered.get(random.nextInt(Math.min(2, ordered.size())));
            case ROW_FIRST:
            default:
                ordered.sort(Integer::compareTo);
                return ordered.get(random.nextInt(Math.min(2, ordered.size())));
        }
    }

    // =========================================================================
    // Spatial Click Scatter, Anisotropic Approach & Micro-Drift
    // =========================================================================

    public Point jitterPointInTile(
            Polygon tilePoly,
            Point centerFallback,
            Rectangle viewportBounds,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (centerFallback == null)
        {
            return null;
        }
        if (profile == null || profile == HelperHumanizationProfile.OFF || tilePoly == null || tilePoly.npoints < 3)
        {
            return centerFallback;
        }
        Rectangle bounds = tilePoly.getBounds();
        if (bounds == null || bounds.width < 4 || bounds.height < 4)
        {
            return centerFallback;
        }

        double sigmaScale;
        switch (profile)
        {
            case FAST:
                sigmaScale = 0.22;
                break;
            case CAREFUL:
                sigmaScale = 0.34;
                break;
            case BALANCED:
            default:
                sigmaScale = 0.28;
                break;
        }

        double biasX = personality != null ? personality.getAimBiasX() * 0.35 : 0.0;
        double biasY = personality != null ? personality.getAimBiasY() * 0.35 : 0.0;
        double cx = bounds.getCenterX() + biasX * (bounds.width * 0.5);
        double cy = bounds.getCenterY() + biasY * (bounds.height * 0.5);
        double sigmaX = Math.max(1.5, (bounds.width * 0.5) * sigmaScale);
        double sigmaY = Math.max(1.5, (bounds.height * 0.5) * sigmaScale);

        for (int attempt = 0; attempt < 10; attempt++)
        {
            double shrink = attempt < 6 ? 1.0 : 0.55;
            double[] offset = sampleAnisotropicOffset(cx, cy, sigmaX * shrink, sigmaY * shrink, cursorPos);
            int px = (int) Math.round(cx + offset[0]);
            int py = (int) Math.round(cy + offset[1]);
            if (tilePoly.contains(px, py)
                    && (viewportBounds == null || viewportBounds.contains(px, py)))
            {
                return new Point(px, py);
            }
        }
        return centerFallback;
    }

    /**
     * Samples a point strictly inside {@code shape} using account aim bias and anisotropic
     * spread stretched along the approach vector from {@code cursorPos}.
     */
    public Point samplePointInShape(
            Shape shape,
            Rectangle viewportBounds,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (shape == null)
        {
            return null;
        }
        Rectangle bounds = shape.getBounds();
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return null;
        }

        double[] centroid = computeShapeCentroid(shape, bounds);
        double cx = centroid[0];
        double cy = centroid[1];

        Point centroidPt = new Point((int) Math.round(cx), (int) Math.round(cy));
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            if (shape.contains(centroidPt.getX(), centroidPt.getY())
                    && (viewportBounds == null || viewportBounds.contains(centroidPt.getX(), centroidPt.getY())))
            {
                return centroidPt;
            }
            return findFallbackPointInShape(shape, bounds, viewportBounds);
        }

        double biasX = personality != null ? personality.getAimBiasX() : 0.0;
        double biasY = personality != null ? personality.getAimBiasY() : 0.0;
        double biasedCx = cx + biasX * bounds.width * 0.35;
        double biasedCy = cy + biasY * bounds.height * 0.35;
        if (!shape.contains(biasedCx, biasedCy))
        {
            biasedCx = cx;
            biasedCy = cy;
        }

        double baseSigmaX = Math.max(1.5, bounds.width * 0.16);
        double baseSigmaY = Math.max(1.5, bounds.height * 0.16);

        for (int attempt = 0; attempt < 16; attempt++)
        {
            double shrink = attempt < 8 ? 1.0 : (attempt < 12 ? 0.6 : 0.3);
            double[] offset = sampleAnisotropicOffset(biasedCx, biasedCy, baseSigmaX * shrink, baseSigmaY * shrink, cursorPos);
            int px = (int) Math.round(biasedCx + offset[0]);
            int py = (int) Math.round(biasedCy + offset[1]);
            if (shape.contains(px, py)
                    && (viewportBounds == null || viewportBounds.contains(px, py)))
            {
                return new Point(px, py);
            }
        }

        if (shape.contains(centroidPt.getX(), centroidPt.getY())
                && (viewportBounds == null || viewportBounds.contains(centroidPt.getX(), centroidPt.getY())))
        {
            return centroidPt;
        }
        return findFallbackPointInShape(shape, bounds, viewportBounds);
    }

    /**
     * Applies a small mean-reverting hand micro-drift step (1..maxStepPx) around {@code currentPoint}
     * while guaranteeing the returned point remains strictly inside {@code shape} and {@code viewportBounds}.
     */
    public Point sampleMicroDriftPointInShape(
            Point currentPoint,
            Shape shape,
            Rectangle viewportBounds,
            double maxStepPx,
            HelperHumanizationProfile profile)
    {
        if (currentPoint == null)
        {
            return null;
        }
        if (profile == null || profile == HelperHumanizationProfile.OFF || shape == null || maxStepPx <= 0.0)
        {
            return currentPoint;
        }
        Rectangle bounds = shape.getBounds();
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return currentPoint;
        }
        double[] centroid = computeShapeCentroid(shape, bounds);
        double biasX = personality != null ? personality.getAimBiasX() : 0.0;
        double biasY = personality != null ? personality.getAimBiasY() : 0.0;
        double anchorX = centroid[0] + biasX * bounds.width * 0.25;
        double anchorY = centroid[1] + biasY * bounds.height * 0.25;
        if (!shape.contains(anchorX, anchorY))
        {
            anchorX = centroid[0];
            anchorY = centroid[1];
        }

        double pullX = (anchorX - currentPoint.getX()) * 0.15;
        double pullY = (anchorY - currentPoint.getY()) * 0.15;
        double stepRadius = Math.max(1.0, maxStepPx);

        for (int attempt = 0; attempt < 12; attempt++)
        {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double mag = 0.75 + random.nextDouble() * Math.max(0.5, stepRadius - 0.5);
            int nx = (int) Math.round(currentPoint.getX() + pullX + Math.cos(angle) * mag);
            int ny = (int) Math.round(currentPoint.getY() + pullY + Math.sin(angle) * mag);
            if ((nx != currentPoint.getX() || ny != currentPoint.getY())
                    && shape.contains(nx, ny)
                    && (viewportBounds == null || viewportBounds.contains(nx, ny)))
            {
                return new Point(nx, ny);
            }
        }
        return currentPoint;
    }

    private static double[] computeShapeCentroid(Shape shape, Rectangle bounds)
    {
        double cx = bounds.getCenterX();
        double cy = bounds.getCenterY();
        if (shape instanceof Polygon)
        {
            Polygon poly = (Polygon) shape;
            if (poly.npoints >= 3)
            {
                double sumX = 0.0;
                double sumY = 0.0;
                for (int i = 0; i < poly.npoints; i++)
                {
                    sumX += poly.xpoints[i];
                    sumY += poly.ypoints[i];
                }
                cx = sumX / poly.npoints;
                cy = sumY / poly.npoints;
            }
        }
        return new double[]{cx, cy};
    }

    public double[] sampleAnisotropicOffset(
            double targetX,
            double targetY,
            double sigmaX,
            double sigmaY,
            Point cursorPos)
    {
        if (cursorPos == null)
        {
            return new double[]{random.nextGaussian() * sigmaX, random.nextGaussian() * sigmaY};
        }
        double dxApproach = targetX - cursorPos.getX();
        double dyApproach = targetY - cursorPos.getY();
        double dist = Math.hypot(dxApproach, dyApproach);
        if (dist < 10.0)
        {
            return new double[]{random.nextGaussian() * sigmaX, random.nextGaussian() * sigmaY};
        }
        double ux = dxApproach / dist;
        double uy = dyApproach / dist;
        double avgSigma = (sigmaX + sigmaY) * 0.5;
        double along = random.nextGaussian() * (avgSigma * 1.35);
        double cross = random.nextGaussian() * (avgSigma * 0.78);
        double ox = along * ux - cross * uy;
        double oy = along * uy + cross * ux;
        return new double[]{ox, oy};
    }

    private static Point findFallbackPointInShape(Shape shape, Rectangle bounds, Rectangle viewportBounds)
    {
        int stepX = Math.max(1, bounds.width / 8);
        int stepY = Math.max(1, bounds.height / 8);
        for (int offset = 0; offset <= 4; offset++)
        {
            for (int x = bounds.x + offset; x < bounds.x + bounds.width; x += stepX)
            {
                for (int y = bounds.y + offset; y < bounds.y + bounds.height; y += stepY)
                {
                    if (shape.contains(x, y) && (viewportBounds == null || viewportBounds.contains(x, y)))
                    {
                        return new Point(x, y);
                    }
                }
            }
        }
        return null;
    }

    public Point sampleGaussianPointInRect(Rectangle bounds, Point cursorPos, HelperHumanizationProfile profile)
    {
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return null;
        }
        int cx = (int) Math.round(bounds.getCenterX());
        int cy = (int) Math.round(bounds.getCenterY());
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return new Point(cx, cy);
        }
        double biasX = personality != null ? personality.getAimBiasX() : 0.0;
        double biasY = personality != null ? personality.getAimBiasY() : 0.0;
        double biasedCx = clamp(cx + biasX * bounds.width * 0.25, bounds.x, bounds.x + Math.max(0, bounds.width - 1));
        double biasedCy = clamp(cy + biasY * bounds.height * 0.25, bounds.y, bounds.y + Math.max(0, bounds.height - 1));
        double sigmaX = Math.max(1.0, bounds.width * 0.18);
        double sigmaY = Math.max(1.0, bounds.height * 0.18);
        double[] offset = sampleAnisotropicOffset(biasedCx, biasedCy, sigmaX, sigmaY, cursorPos);
        int px = clampInt((int) Math.round(biasedCx + offset[0]),
                bounds.x, bounds.x + Math.max(0, bounds.width - 1));
        int py = clampInt((int) Math.round(biasedCy + offset[1]),
                bounds.y, bounds.y + Math.max(0, bounds.height - 1));
        return new Point(px, py);
    }

    // =========================================================================
    // Habits, Tab Glances, Safe Minor Mistakes & Camera Realism
    // =========================================================================

    public boolean shouldReturnToHomeTab(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.55;
                break;
            case CAREFUL:
                chance = 0.80;
                break;
            case BALANCED:
            default:
                chance = 0.70;
                break;
        }
        double stick = personality != null ? personality.getHabitStickiness() : 0.85;
        return returnHomeTabHabit.next(random, chance, stick);
    }

    public boolean shouldAnticipatoryHover(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.20;
                break;
            case CAREFUL:
                chance = 0.45;
                break;
            case BALANCED:
            default:
                chance = 0.35;
                break;
        }
        double stick = personality != null ? personality.getHabitStickiness() * 0.70 : 0.60;
        return anticipatoryHoverHabit.next(random, chance, stick);
    }

    public boolean shouldMisclickEmptyInventorySlot(
            HelperHumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            boolean urgent,
            boolean isEscape)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HelperHumanizationProfile.OFF
                || urgent
                || isEscape)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
                baseChance = 0.015;
                break;
            case CAREFUL:
                baseChance = 0.045;
                break;
            case BALANCED:
            default:
                baseChance = 0.030;
                break;
        }
        double mult = personality != null ? personality.getLapseRateMultiplier() : 1.0;
        return random.nextDouble() < clamp(baseChance * mult, 0.005, 0.07);
    }

    public boolean shouldGlanceHarmlessTabDuringPause(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.10;
                break;
            case CAREFUL:
                chance = 0.35;
                break;
            case BALANCED:
            default:
                chance = 0.25;
                break;
        }
        return random.nextDouble() < chance;
    }

    public InterfaceTab pickHarmlessGlanceTab()
    {
        return random.nextBoolean() ? InterfaceTab.SKILLS : InterfaceTab.EQUIPMENT;
    }

    public boolean shouldDriftOffCanvasDuringWait(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.10;
                break;
            case CAREFUL:
                chance = 0.40;
                break;
            case BALANCED:
            default:
                chance = 0.25;
                break;
        }
        return random.nextDouble() < chance;
    }

    public int sampleScrollZoomDirection(HelperHumanizationProfile profile, int currentZoom)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF || currentZoom <= 0)
        {
            return 0;
        }
        if (currentZoom > 380)
        {
            return 1;
        }
        if (currentZoom < 200)
        {
            return -1;
        }
        return random.nextBoolean() ? 1 : -1;
    }

    public boolean shouldUseMiddleMouseCameraDrag(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF || personality == null)
        {
            return false;
        }
        switch (personality.getCameraInputStyle())
        {
            case MIDDLE_MOUSE_DRAG:
                return random.nextDouble() < 0.88;
            case ARROW_KEYS:
                return random.nextDouble() < 0.12;
            case MIXED:
            default:
                return random.nextDouble() < 0.55;
        }
    }

    public int sampleCameraDragDeltaX(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        int mag = sampleLogNormalMs(50, 165, 1.0);
        return pickBiasedYawSign() * mag;
    }

    public int sampleCameraDragDeltaY(HelperHumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        if (currentPitch < SAFE_PITCH_MIN || currentPitch > SAFE_PITCH_MAX)
        {
            return 0;
        }
        if (random.nextDouble() >= 0.35)
        {
            return 0;
        }
        int mag = sampleLogNormalMs(6, 22, 1.0);
        return random.nextBoolean() ? mag : -mag;
    }

    public int sampleCameraYawHoldMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        int minMs;
        int maxMs;
        switch (profile)
        {
            case FAST:
                minMs = 130;
                maxMs = 280;
                break;
            case CAREFUL:
                minMs = 180;
                maxMs = 420;
                break;
            case BALANCED:
            default:
                minMs = 150;
                maxMs = 360;
                break;
        }
        int magnitude = sampleLogNormalMs(minMs, maxMs, 1.0);
        return pickBiasedYawSign() * magnitude;
    }

    public int pickBiasedYawSign()
    {
        if (personality == null)
        {
            return random.nextBoolean() ? 1 : -1;
        }
        int pref = personality.getPreferredYawSign() >= 0 ? 1 : -1;
        return random.nextDouble() < personality.getYawDirectionBias() ? pref : -pref;
    }

    public int sampleCameraPitchHoldMs(HelperHumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF || random.nextDouble() >= 0.40)
        {
            return 0;
        }
        int magnitude = sampleLogNormalMs(80, 210, 1.0);
        if (currentPitch < 275)
        {
            return magnitude;
        }
        if (currentPitch > 365)
        {
            return -magnitude;
        }
        return random.nextBoolean() ? magnitude : -magnitude;
    }

    public int rollMidFightCameraIntervalTicks(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return Integer.MAX_VALUE;
        }
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(16, 26.0, 90);
            case CAREFUL:
                return sampleGeometricTicks(12, 18.0, 70);
            case BALANCED:
            default:
                return sampleGeometricTicks(14, 22.0, 80);
        }
    }

    public int sampleMidFightCameraYawHoldMs(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        int minMs;
        int maxMs;
        switch (profile)
        {
            case FAST:
                minMs = 85;
                maxMs = 185;
                break;
            case CAREFUL:
                minMs = 125;
                maxMs = 275;
                break;
            case BALANCED:
            default:
                minMs = 105;
                maxMs = 235;
                break;
        }
        return pickBiasedYawSign() * sampleLogNormalMs(minMs, maxMs, 1.0);
    }

    public int sampleMidFightCameraPitchHoldMs(HelperHumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        if (currentPitch < 275 || currentPitch > 365)
        {
            if (random.nextDouble() >= 0.70)
            {
                return 0;
            }
            int magnitude = sampleLogNormalMs(60, 145, 1.0);
            return currentPitch < 275 ? magnitude : -magnitude;
        }
        if (random.nextDouble() >= 0.25)
        {
            return 0;
        }
        int magnitude = sampleLogNormalMs(60, 135, 1.0);
        return random.nextBoolean() ? magnitude : -magnitude;
    }

    public int sampleMidFightCameraDragDeltaX(HelperHumanizationProfile profile)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        return pickBiasedYawSign() * sampleLogNormalMs(35, 110, 1.0);
    }

    public int sampleMidFightCameraDragDeltaY(HelperHumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HelperHumanizationProfile.OFF)
        {
            return 0;
        }
        if (currentPitch < SAFE_PITCH_MIN || currentPitch > SAFE_PITCH_MAX)
        {
            return 0;
        }
        if (random.nextDouble() >= 0.25)
        {
            return 0;
        }
        int mag = sampleLogNormalMs(4, 14, 1.0);
        return random.nextBoolean() ? mag : -mag;
    }

    // =========================================================================
    // Static Geometry & Math Helpers
    // =========================================================================

    public static Map<Integer, Point> buildDefaultInventorySlotCenters(Rectangle invBounds)
    {
        Map<Integer, Point> centers = new LinkedHashMap<>();
        int startX = invBounds != null && invBounds.width > 0 ? invBounds.x + 20 : 580;
        int startY = invBounds != null && invBounds.height > 0 ? invBounds.y + 18 : 225;
        int stepX = invBounds != null && invBounds.width > 120 ? Math.max(36, invBounds.width / 4) : 42;
        int stepY = invBounds != null && invBounds.height > 200 ? Math.max(32, invBounds.height / 7) : 36;
        for (int slot = 0; slot < 28; slot++)
        {
            int col = slot % 4;
            int row = slot / 4;
            centers.put(slot, new Point(startX + col * stepX, startY + row * stepY));
        }
        return centers;
    }

    public static Point resolveSlotCenter(int slot, Map<Integer, Point> slotCenters)
    {
        if (slotCenters != null)
        {
            Point p = slotCenters.get(slot);
            if (p != null)
            {
                return p;
            }
        }
        int col = slot % 4;
        int row = slot / 4;
        return new Point(580 + col * 42, 225 + row * 36);
    }

    public static double distanceBetween(Point a, Point b)
    {
        if (a == null || b == null)
        {
            return 0.0;
        }
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        return Math.hypot(dx, dy);
    }

    public static double reflectIntoBounds(double value, double min, double max)
    {
        double range = max - min;
        if (range <= 0.0)
        {
            return min;
        }
        double v = value;
        if (v < min)
        {
            v = min + (min - v);
        }
        if (v > max)
        {
            v = max - (v - max);
        }
        return clamp(v, min, max);
    }

    public static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }

    public static int clampInt(int value, int min, int max)
    {
        if (min > max)
        {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
