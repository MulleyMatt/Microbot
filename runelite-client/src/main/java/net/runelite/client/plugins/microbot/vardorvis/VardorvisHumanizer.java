package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.Item;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.util.antiban.SessionFatigue;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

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
 * Pure, unit-testable humanization engine for Vardorvis fight automation.
 * Produces continuous attention/fatigue curves with rest recovery and warm-up,
 * rejection-resampled log-normal reaction timings with lapse tails,
 * per-account parameter vectors with weekly drift, sticky Markov habits,
 * anisotropic click scatter, and strictly safety-gated rare minor mistakes.
 */
public final class VardorvisHumanizer
{
    public static final int SAFE_PITCH_MIN = 260;
    public static final int SAFE_PITCH_MAX = 380;

    private static final double SESSION_FATIGUE_HOURLY_SLOWDOWN = 0.04;
    private static final double SESSION_FATIGUE_MAX_EXTRA = 0.30;
    private static final long MILLIS_PER_WEEK = 7L * 24L * 3600L * 1000L;

    public enum ArenaSide
    {
        NORTH,
        EAST,
        SOUTH,
        WEST
    }

    public enum InventoryOrderStyle
    {
        NEAREST_CURSOR,
        COLUMN_FIRST,
        BOTTOM_UP,
        ROW_FIRST
    }

    public enum SporeOrderStyle
    {
        NEAREST_CURSOR,
        TOP_TO_BOTTOM
    }

    public enum BetweenKillPrepOrder
    {
        LOOT_FIRST,
        HEAL_BEFORE_LOOT,
        PRAYER_BEFORE_HEAL,
        PREPOT_EARLY
    }

    public enum RoutineActionType
    {
        PRAYER_POT,
        COMBAT_STAMINA,
        THRALL,
        DEATH_CHARGE,
        SPEC,
        RUN_ORB
    }

    public enum CameraInputStyle
    {
        MIDDLE_MOUSE_DRAG,
        ARROW_KEYS,
        MIXED
    }

    @Value
    public static class AccountPersonality
    {
        InterfaceTab preferredHomeTab;
        ArenaSide preferredArenaSide;
        InventoryOrderStyle foodOrderStyle;
        SporeOrderStyle sporeOrderStyle;
        double reactionBias;
        double sigmaMultiplier;
        double lapseRateMultiplier;
        double doubleClickRateMultiplier;
        double quickPrayerOrbMultiplier;
        double habitStickiness;
        CameraInputStyle cameraInputStyle;
        int preferredYawSign;
        double yawDirectionBias;
        double aimBiasX;
        double aimBiasY;
        double nonUrgentRangeScale;
        List<Double> routineActionWeights;
        double warmupPeakExtra;
        double warmupTauMinutes;
    }

    @Value
    public static class FuzzyThresholds
    {
        int eatHp;
        int comboEatHp;
        int betweenKillHealHp;
        int prayerDrinkThreshold;
        int betweenKillPrayerTarget;
        int combatReboostThreshold;
        int staminaThreshold;
        int deathChargeHp;
        int restockMinFood;
    }

    @Value
    public static class SporeTarget
    {
        int widgetId;
        Rectangle bounds;
        String[] actions;
    }

    private static final class StickyHabit
    {
        private boolean initialized;
        private boolean state;

        void reset()
        {
            initialized = false;
            state = false;
        }

        boolean next(Random rng, double stationaryProb, double stickiness)
        {
            double p = clamp(stationaryProb, 0.0, 1.0);
            double s = clamp(stickiness, 0.0, 0.96);
            if (!initialized)
            {
                state = rng.nextDouble() < p;
                initialized = true;
                return state;
            }
            double alpha = 1.0 - s;
            if (state)
            {
                if (rng.nextDouble() < alpha * (1.0 - p))
                {
                    state = false;
                }
            }
            else if (rng.nextDouble() < alpha * p)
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
    @Getter
    private ArenaSide currentArenaSide;
    @Getter
    private FuzzyThresholds activeThresholds;

    private long sessionStartMillis = 0L;
    private double initialFatigueOffsetMinutes = 0.0;
    private double recoveredFatigueMinutes = 0.0;
    private int killsCompletedThisSession = 0;

    @Getter
    private double attentionMultiplier = 1.0;
    private double attentionAnchorStart = 1.0;
    private double attentionAnchorTarget = 1.0;
    private int attentionSegmentTicks = 30;
    private int lastAttentionTick = -100;

    @Getter
    private double currentKillPerformanceMultiplier = 1.0;

    private int nextCameraNudgeKillTarget = -1;
    private int tripRestockMinFood = -1;
    private String seededAccountKey = null;
    private long seededWeekBucket = Long.MIN_VALUE;

    private BetweenKillPrepOrder currentPrepOrderState = null;
    private final StickyHabit quickPrayerOrbHabit = new StickyHabit();
    private final StickyHabit returnHomeTabHabit = new StickyHabit();
    private final StickyHabit doubleClickDodgeHabit = new StickyHabit();
    private final StickyHabit doubleClickAttackHabit = new StickyHabit();
    private final StickyHabit anticipatoryHoverHabit = new StickyHabit();
    private final StickyHabit lazyRevertHeadGazeHabit = new StickyHabit();

    public VardorvisHumanizer()
    {
        this(
                new Random(),
                System::currentTimeMillis,
                () -> SessionFatigue.isActive() ? SessionFatigue.multiplier() : 0.0
        );
    }

    public VardorvisHumanizer(Random random, LongSupplier clockMillis)
    {
        this(random, clockMillis, () -> 0.0);
    }

    public VardorvisHumanizer(Random random, LongSupplier clockMillis, DoubleSupplier externalFatigueSupplier)
    {
        this.random = random != null ? random : new Random();
        this.clockMillis = clockMillis != null ? clockMillis : System::currentTimeMillis;
        this.externalFatigueSupplier = externalFatigueSupplier != null ? externalFatigueSupplier : () -> 0.0;
        this.personality = derivePersonality(null);
        this.currentArenaSide = this.personality.getPreferredArenaSide();
    }

    public void resetSession()
    {
        sessionStartMillis = 0L;
        initialFatigueOffsetMinutes = 0.0;
        recoveredFatigueMinutes = 0.0;
        killsCompletedThisSession = 0;
        attentionMultiplier = 1.0;
        attentionAnchorStart = 1.0;
        attentionAnchorTarget = 1.0;
        attentionSegmentTicks = 30;
        lastAttentionTick = -100;
        currentKillPerformanceMultiplier = 1.0;
        nextCameraNudgeKillTarget = -1;
        tripRestockMinFood = -1;
        activeThresholds = null;
        currentPrepOrderState = null;
        quickPrayerOrbHabit.reset();
        returnHomeTabHabit.reset();
        doubleClickDodgeHabit.reset();
        doubleClickAttackHabit.reset();
        anticipatoryHoverHabit.reset();
        lazyRevertHeadGazeHabit.reset();
    }

    public void ensurePersonalityForAccount(String accountName)
    {
        String normalized = accountName == null ? "" : accountName.trim().toLowerCase(Locale.ROOT);
        long weekBucket = Math.max(0L, clockMillis.getAsLong()) / MILLIS_PER_WEEK;
        if (seededAccountKey == null
                || weekBucket != seededWeekBucket
                || (!normalized.isEmpty() && !normalized.equals(seededAccountKey)))
        {
            seededAccountKey = normalized.isEmpty() ? "__session__" : normalized;
            seededWeekBucket = weekBucket;
            this.personality = derivePersonality(normalized.isEmpty() ? null : normalized);
            this.currentArenaSide = this.personality.getPreferredArenaSide();
        }
    }

    /**
     * Derives a rich per-account parameter vector deterministically from account name,
     * with a gentle weekly drift component for mutable habits.
     */
    public AccountPersonality derivePersonality(String accountName)
    {
        long baseSeed;
        long weeklySeed;
        long weekBucket = Math.max(0L, clockMillis.getAsLong()) / MILLIS_PER_WEEK;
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
        ArenaSide[] sides = ArenaSide.values();
        ArenaSide side = sides[r.nextInt(sides.length)];
        InventoryOrderStyle[] invStyles = InventoryOrderStyle.values();
        InventoryOrderStyle invStyle = invStyles[r.nextInt(invStyles.length)];
        SporeOrderStyle sporeStyle = r.nextDouble() < 0.72 ? SporeOrderStyle.NEAREST_CURSOR : SporeOrderStyle.TOP_TO_BOTTOM;
        double bias = 0.92 + r.nextDouble() * 0.16; // 0.92..1.08

        double baseSigmaMult = 0.84 + r.nextDouble() * 0.36; // 0.84..1.20
        double baseLapseMult = 0.72 + r.nextDouble() * 0.60; // 0.72..1.32
        double baseDoubleClickMult = 0.72 + r.nextDouble() * 0.56; // 0.72..1.28
        double baseOrbMult = 0.72 + r.nextDouble() * 0.56; // 0.72..1.28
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

        List<Double> weights = new ArrayList<>(RoutineActionType.values().length);
        for (int i = 0; i < RoutineActionType.values().length; i++)
        {
            double bw = 0.78 + r.nextDouble() * 0.48;
            double ww = 0.78 + wr.nextDouble() * 0.48;
            weights.add(0.82 * bw + 0.18 * ww);
        }

        double warmupPeak = 0.06 + r.nextDouble() * 0.08; // 0.06..0.14
        double warmupTau = 4.0 + r.nextDouble() * 5.0; // 4.0..9.0 minutes

        // Gentle 18% weekly drift on mutable habits
        double sigmaMult = clamp(0.82 * baseSigmaMult + 0.18 * (0.84 + wr.nextDouble() * 0.36), 0.80, 1.24);
        double lapseMult = clamp(0.82 * baseLapseMult + 0.18 * (0.72 + wr.nextDouble() * 0.60), 0.68, 1.38);
        double doubleClickMult = clamp(0.82 * baseDoubleClickMult + 0.18 * (0.72 + wr.nextDouble() * 0.56), 0.68, 1.32);
        double orbMult = clamp(0.82 * baseOrbMult + 0.18 * (0.72 + wr.nextDouble() * 0.56), 0.68, 1.32);
        double stickiness = clamp(0.82 * baseStickiness + 0.18 * (0.81 + wr.nextDouble() * 0.11), 0.78, 0.94);
        double yawBias = clamp(0.82 * baseYawBias + 0.18 * (0.62 + wr.nextDouble() * 0.20), 0.58, 0.86);
        double rangeScale = clamp(0.82 * baseRangeScale + 0.18 * (0.86 + wr.nextDouble() * 0.30), 0.84, 1.20);

        return new AccountPersonality(
                homeTab,
                side,
                invStyle,
                sporeStyle,
                bias,
                sigmaMult,
                lapseMult,
                doubleClickMult,
                orbMult,
                stickiness,
                camStyle,
                prefYawSign,
                yawBias,
                aimBiasX,
                aimBiasY,
                rangeScale,
                Collections.unmodifiableList(weights),
                warmupPeak,
                warmupTau
        );
    }

    private static long hash64(byte[] bytes)
    {
        long h = 0x9E3779B97F4A7C15L;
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

    public void onKillStart(VardorvisConfig config)
    {
        onSessionStart();
        HumanizationProfile profile = config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED;
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            attentionMultiplier = 1.0;
            attentionAnchorStart = 1.0;
            attentionAnchorTarget = 1.0;
            currentKillPerformanceMultiplier = 1.0;
        }
        else
        {
            attentionAnchorStart = attentionMultiplier;
            attentionAnchorTarget = sampleNextAttentionTarget(profile, attentionMultiplier);
            rollKillPerformanceFactor(profile);
        }
        rollKillThresholds(config);
    }

    public void onKillCompleted()
    {
        killsCompletedThisSession++;
    }

    public void onFightTick(int totalTicks, VardorvisConfig config)
    {
        onSessionStart();
        HumanizationProfile profile = config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED;
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            attentionMultiplier = 1.0;
            attentionAnchorStart = 1.0;
            attentionAnchorTarget = 1.0;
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
    public double stepAttentionWave(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            attentionMultiplier = 1.0;
            attentionAnchorStart = 1.0;
            attentionAnchorTarget = 1.0;
            return 1.0;
        }
        double next = sampleNextAttentionTarget(profile, attentionMultiplier);
        attentionAnchorStart = next;
        attentionAnchorTarget = next;
        attentionMultiplier = next;
        return attentionMultiplier;
    }

    private double sampleNextAttentionTarget(HumanizationProfile profile, double current)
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

    private void rollKillPerformanceFactor(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            currentKillPerformanceMultiplier = 1.0;
            return;
        }
        double offKillChance;
        switch (profile)
        {
            case FAST:
                offKillChance = 0.07;
                break;
            case CAREFUL:
                offKillChance = 0.16;
                break;
            case BALANCED:
            default:
                offKillChance = 0.12;
                break;
        }
        if (random.nextDouble() < offKillChance)
        {
            // "Off kill": noticeably slower reaction cadence this kill
            currentKillPerformanceMultiplier = reflectIntoBounds(1.23 + random.nextGaussian() * 0.06, 1.13, 1.35);
        }
        else
        {
            currentKillPerformanceMultiplier = reflectIntoBounds(1.01 + random.nextGaussian() * 0.035, 0.94, 1.09);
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

    public double getFatigueMultiplier(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF || sessionStartMillis <= 0L)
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

    public double getWarmupMultiplier(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF || sessionStartMillis <= 0L)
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
        double killDecay = Math.exp(-killsCompletedThisSession / 4.0);
        return 1.0 + peak * profileScale * timeDecay * killDecay;
    }

    public double getCombinedSpeedMultiplier(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 1.0;
        }
        double bias = personality != null ? personality.getReactionBias() : 1.0;
        double raw = bias
                * attentionMultiplier
                * getFatigueMultiplier(profile)
                * getWarmupMultiplier(profile)
                * currentKillPerformanceMultiplier;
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
    // Technique 2: Rejection-Resampled Log-Normal Curves & Routine Phase Breaking
    // =========================================================================

    /**
     * Draws a log-normal millisecond delay strictly inside [minMs, maxMs] using
     * rejection resampling (and a smooth interior triangular fallback) so delays never
     * pile up on the min/max edges. Scales sigma with speed multiplier and account variance.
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

    public int sampleLapseMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(400, 1200, getCombinedSpeedMultiplier(profile));
    }

    public int sampleHeadGazeDelayMs(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (variant == VardorvisVariant.AWAKENED)
        {
            return sampleLogNormalMs(40, 135, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return sampleLogNormalMs(120, 260, scale);
            case CAREFUL:
                return sampleLogNormalMs(240, 460, scale);
            case BALANCED:
            default:
                return sampleLogNormalMs(180, 380, scale);
        }
    }

    public boolean shouldWaitOneTickOnTelegraph(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF || variant == VardorvisVariant.AWAKENED)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.15;
                break;
            case CAREFUL:
                chance = 0.55;
                break;
            case BALANCED:
            default:
                chance = 0.35;
                break;
        }
        return random.nextDouble() < chance;
    }

    public int sampleDodgeDelayMs(HumanizationProfile profile, boolean urgentImmediateHazard)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        int minMs;
        int maxMs;
        switch (profile)
        {
            case FAST:
                minMs = 60;
                maxMs = 140;
                break;
            case CAREFUL:
                minMs = 125;
                maxMs = 260;
                break;
            case BALANCED:
            default:
                minMs = 95;
                maxMs = 210;
                break;
        }
        int cappedMax = urgentImmediateHazard ? Math.min(260, maxMs) : Math.min(340, maxMs);
        return sampleLogNormalMs(minMs, cappedMax, scale);
    }

    public int sampleCombatActionDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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
     * Breaks game-tick phase lock for non-reactive routine actions (prayer pot, combat boost,
     * thrall, spec, loot, prep) by adding uniform intra-tick phase [0..599] ms plus an occasional
     * slow lapse tail (400..1200 ms).
     */
    public int sampleRoutineActionDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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
                : sampleCombatActionDelayMs(profile);
        return phaseMs + reactionMs;
    }

    /**
     * Routine non-critical food delay: breaks tick-phase lock without adding a 1200ms lapse tail.
     */
    public int sampleSafeRoutineEatDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return random.nextInt(600) + sampleCombatActionDelayMs(profile);
    }

    /**
     * Samples whole-tick notice latency before reacting to non-urgent resource thresholds.
     */
    public int sampleNoticeTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int sampleComboFollowupDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return sampleLogNormalMs(65, 125, scale);
            case CAREFUL:
                return sampleLogNormalMs(115, 205, scale);
            case BALANCED:
            default:
                return sampleLogNormalMs(90, 170, scale);
        }
    }

    public int sampleEmergencyTeleportDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(35, 95, 1.0);
    }

    public int sampleStrangleInitialDelayMs(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (variant == VardorvisVariant.AWAKENED)
        {
            return sampleLogNormalMs(70, 140, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return sampleLogNormalMs(150, 240, scale);
            case CAREFUL:
                return sampleLogNormalMs(260, 400, scale);
            case BALANCED:
            default:
                return sampleLogNormalMs(210, 350, scale);
        }
    }

    public int sampleStrangleStepDelayMs(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (variant == VardorvisVariant.AWAKENED)
        {
            return sampleLogNormalMs(45, 95, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return sampleLogNormalMs(80, 145, scale);
            case CAREFUL:
                return sampleLogNormalMs(120, 215, scale);
            case BALANCED:
            default:
                return sampleLogNormalMs(100, 185, scale);
        }
    }

    public int getMaxRoutineActionsPerTick(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return Integer.MAX_VALUE;
        }
        return profile == HumanizationProfile.FAST ? 2 : 1;
    }

    /**
     * Weighted shuffle (Efraimidis-Spirakis) of routine in-fight action priority order.
     */
    public List<RoutineActionType> rollRoutineActionOrder(HumanizationProfile profile)
    {
        RoutineActionType[] all = RoutineActionType.values();
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return Arrays.asList(all);
        }
        double[] baseWeights = {2.2, 1.4, 1.0, 1.1, 1.2, 0.9};
        List<Double> pWeights = personality != null ? personality.getRoutineActionWeights() : null;
        double[] keys = new double[all.length];
        Integer[] indices = new Integer[all.length];
        for (int i = 0; i < all.length; i++)
        {
            double pw = (pWeights != null && i < pWeights.size()) ? pWeights.get(i) : 1.0;
            double w = Math.max(0.1, baseWeights[i] * pw);
            double u = Math.max(1e-9, random.nextDouble());
            keys[i] = -Math.log(u) / w;
            indices[i] = i;
        }
        Arrays.sort(indices, Comparator.comparingDouble(idx -> keys[idx]));
        List<RoutineActionType> ordered = new ArrayList<>(all.length);
        for (int idx : indices)
        {
            ordered.add(all[idx]);
        }
        return ordered;
    }

    /**
     * Skewed re-engage tick gap after dodging or eating (mode ~2 ticks, rare 6-8 tick tail).
     */
    public int sampleReattackGapTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 1;
        }
        double speed = getCombinedSpeedMultiplier(profile);
        double roll = random.nextDouble();
        switch (profile)
        {
            case FAST:
                if (roll < 0.08)
                {
                    return 1;
                }
                if (roll < 0.94)
                {
                    return sampleSkewedTicks(1, 0.85 * speed, 0.36, 5);
                }
                return sampleSkewedTicks(4, 1.6 * speed, 0.35, 7);
            case CAREFUL:
                if (roll < 0.04)
                {
                    return 1;
                }
                if (roll < 0.88)
                {
                    return sampleSkewedTicks(2, 1.2 * speed, 0.40, 6);
                }
                return sampleSkewedTicks(5, 2.0 * speed, 0.38, 9);
            case BALANCED:
            default:
                if (roll < 0.06)
                {
                    return 1;
                }
                if (roll < 0.92)
                {
                    return sampleSkewedTicks(1, 1.25 * speed, 0.38, 6);
                }
                return sampleSkewedTicks(4, 2.0 * speed, 0.38, 8);
        }
    }

    // =========================================================================
    // Technique 1 & 2: Spore Ordering, Anisotropic Scatter & Aim Bias
    // =========================================================================

    public List<SporeTarget> orderSpores(
            List<SporeTarget> activeSpores,
            Point cursorPos,
            HumanizationProfile profile)
    {
        if (activeSpores == null || activeSpores.isEmpty())
        {
            return Collections.emptyList();
        }
        List<SporeTarget> remaining = new ArrayList<>(activeSpores);
        if (profile == null || profile == HumanizationProfile.OFF || remaining.size() <= 1)
        {
            return remaining;
        }

        SporeOrderStyle style = personality != null ? personality.getSporeOrderStyle() : SporeOrderStyle.NEAREST_CURSOR;
        if (style == SporeOrderStyle.TOP_TO_BOTTOM)
        {
            remaining.sort(Comparator
                    .comparingInt((SporeTarget s) -> s.getBounds() != null ? s.getBounds().y : 0)
                    .thenComparingInt(s -> s.getBounds() != null ? s.getBounds().x : 0));
            return remaining;
        }

        List<SporeTarget> ordered = new ArrayList<>(remaining.size());
        double curX = cursorPos != null ? cursorPos.getX() : centerX(remaining.get(0).getBounds());
        double curY = cursorPos != null ? cursorPos.getY() : centerY(remaining.get(0).getBounds());

        while (!remaining.isEmpty())
        {
            int bestIdx = 0;
            double bestDistSq = Double.MAX_VALUE;
            for (int i = 0; i < remaining.size(); i++)
            {
                Rectangle b = remaining.get(i).getBounds();
                double dx = centerX(b) - curX;
                double dy = centerY(b) - curY;
                double distSq = dx * dx + dy * dy;
                if (distSq < bestDistSq)
                {
                    bestDistSq = distSq;
                    bestIdx = i;
                }
            }
            SporeTarget chosen = remaining.remove(bestIdx);
            ordered.add(chosen);
            if (chosen.getBounds() != null)
            {
                curX = centerX(chosen.getBounds());
                curY = centerY(chosen.getBounds());
            }
        }
        return ordered;
    }

    public Point jitterPointInTile(
            Polygon tilePoly,
            Point centerFallback,
            Rectangle viewportBounds,
            HumanizationProfile profile)
    {
        return jitterPointInTile(tilePoly, centerFallback, viewportBounds, null, profile);
    }

    public Point jitterPointInTile(
            Polygon tilePoly,
            Point centerFallback,
            Rectangle viewportBounds,
            Point cursorPos,
            HumanizationProfile profile)
    {
        if (centerFallback == null)
        {
            return null;
        }
        if (profile == null || profile == HumanizationProfile.OFF || tilePoly == null || tilePoly.npoints < 3)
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

    public Point samplePointInShape(Shape shape, Rectangle viewportBounds, HumanizationProfile profile)
    {
        return samplePointInShape(shape, viewportBounds, null, profile);
    }

    /**
     * Samples a point strictly inside {@code shape} using account aim bias and anisotropic
     * spread stretched along the approach vector from {@code cursorPos}.
     */
    public Point samplePointInShape(
            Shape shape,
            Rectangle viewportBounds,
            Point cursorPos,
            HumanizationProfile profile)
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

        Point centroidPt = new Point((int) Math.round(cx), (int) Math.round(cy));
        if (profile == null || profile == HumanizationProfile.OFF)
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

    private double[] sampleAnisotropicOffset(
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

    public Point sampleGaussianPointInRect(Rectangle bounds, HumanizationProfile profile)
    {
        return sampleGaussianPointInRect(bounds, null, profile);
    }

    public Point sampleGaussianPointInRect(Rectangle bounds, Point cursorPos, HumanizationProfile profile)
    {
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return null;
        }
        int cx = (int) Math.round(bounds.getCenterX());
        int cy = (int) Math.round(bounds.getCenterY());
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int samplePostTabSettleMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        int minMs = clampInt((int) Math.round(22 * rangeScale), 18, 45);
        int maxMs = clampInt((int) Math.round(95 * rangeScale), minMs + 30, 130);
        return sampleLogNormalMs(minMs, maxMs, getCombinedSpeedMultiplier(profile));
    }

    public int sampleShiftHoldPreClickMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(25, 95, getCombinedSpeedMultiplier(profile));
    }

    public int sampleShiftReleasePostClickMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(20, 85, getCombinedSpeedMultiplier(profile));
    }

    public boolean shouldDoubleClickDodge(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
                baseChance = 0.18;
                break;
            case CAREFUL:
                baseChance = 0.16;
                break;
            case BALANCED:
            default:
                baseChance = 0.22;
                break;
        }
        double mult = personality != null ? personality.getDoubleClickRateMultiplier() : 1.0;
        double stick = personality != null ? personality.getHabitStickiness() * 0.65 : 0.55;
        return doubleClickDodgeHabit.next(random, clamp(baseChance * mult, 0.04, 0.45), stick);
    }

    public boolean shouldDoubleClickAttack(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
            case CAREFUL:
                baseChance = 0.12;
                break;
            case BALANCED:
            default:
                baseChance = 0.15;
                break;
        }
        double mult = personality != null ? personality.getDoubleClickRateMultiplier() : 1.0;
        double stick = personality != null ? personality.getHabitStickiness() * 0.65 : 0.55;
        return doubleClickAttackHabit.next(random, clamp(baseChance * mult, 0.03, 0.35), stick);
    }

    public int sampleDoubleClickGapMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(65, 155, 1.0);
    }

    // =========================================================================
    // Technique 3: Zero-Risk & Strictly Safety-Gated Minor Mistakes
    // =========================================================================

    public boolean shouldLazyRevertHeadGaze(
            HumanizationProfile profile,
            VardorvisVariant variant,
            int attackTicks)
    {
        if (profile == null || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || attackTicks < 2)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.25;
                break;
            case CAREFUL:
                chance = 0.75;
                break;
            case BALANCED:
            default:
                chance = 0.55;
                break;
        }
        double stick = personality != null ? personality.getHabitStickiness() * 0.75 : 0.65;
        return lazyRevertHeadGazeHabit.next(random, chance, stick);
    }

    public int rollPostKillPrayerDisableDelayTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        switch (profile)
        {
            case FAST:
                return sampleSkewedTicks(1, 1.4 * rangeScale, 0.45, 5);
            case CAREFUL:
                return sampleSkewedTicks(2, 3.4 * rangeScale, 0.45, 9);
            case BALANCED:
            default:
                return sampleSkewedTicks(1, 2.4 * rangeScale, 0.45, 7);
        }
    }

    public boolean shouldHesitateReAttack(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.04;
                break;
            case CAREFUL:
                chance = 0.16;
                break;
            case BALANCED:
            default:
                chance = 0.10;
                break;
        }
        return random.nextDouble() < chance;
    }

    public boolean shouldDeferFreshTendrilDodge(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            VardorvisVariant variant,
            int currentHp,
            int bleedTicksRemaining,
            boolean strangleActive,
            boolean standingOnSpikeOrMovingAxe)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || currentHp <= 75
                || bleedTicksRemaining > 0
                || strangleActive
                || standingOnSpikeOrMovingAxe)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.04;
                break;
            case CAREFUL:
                chance = 0.12;
                break;
            case BALANCED:
            default:
                chance = 0.08;
                break;
        }
        return random.nextDouble() < chance;
    }

    public boolean shouldDelayHeadGazeLateMistake(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            VardorvisVariant variant,
            int currentHp,
            int bleedTicksRemaining,
            boolean strangleActive,
            boolean playerInHazardDanger)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || currentHp <= 80
                || bleedTicksRemaining > 0
                || strangleActive
                || playerInHazardDanger)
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

    public boolean shouldMisclickSpore(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            VardorvisVariant variant,
            int currentHp,
            int bleedTicksRemaining,
            int activeSporeCount)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || currentHp <= 70
                || bleedTicksRemaining > 0
                || activeSporeCount <= 1)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
                baseChance = 0.03;
                break;
            case CAREFUL:
                baseChance = 0.09;
                break;
            case BALANCED:
            default:
                baseChance = 0.06;
                break;
        }
        double mult = personality != null ? personality.getLapseRateMultiplier() : 1.0;
        return random.nextDouble() < clamp(baseChance * mult, 0.01, 0.14);
    }

    public boolean shouldMisclickWalkAdjacentTile(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            VardorvisVariant variant,
            int currentHp,
            int bleedTicksRemaining,
            boolean urgentImmediateHazard)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || currentHp <= 75
                || bleedTicksRemaining > 0
                || urgentImmediateHazard)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
                baseChance = 0.02;
                break;
            case CAREFUL:
                baseChance = 0.06;
                break;
            case BALANCED:
            default:
                baseChance = 0.04;
                break;
        }
        double mult = personality != null ? personality.getLapseRateMultiplier() : 1.0;
        return random.nextDouble() < clamp(baseChance * mult, 0.005, 0.09);
    }

    public boolean shouldMisclickEmptyInventorySlot(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            boolean urgent,
            boolean isEscape)
    {
        if (!allowSafeMinorMistakes
                || profile == null
                || profile == HumanizationProfile.OFF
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

    public int getSafeTileScoreBand(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        switch (profile)
        {
            case FAST:
                return 8;
            case CAREFUL:
                return 20;
            case BALANCED:
            default:
                return 14;
        }
    }

    public int getArenaAnchorBias(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        switch (profile)
        {
            case FAST:
                return 6;
            case CAREFUL:
                return 14;
            case BALANCED:
            default:
                return 10;
        }
    }

    public void maybeRotateArenaSideForTrip(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            currentArenaSide = personality != null ? personality.getPreferredArenaSide() : ArenaSide.EAST;
            return;
        }
        if (currentArenaSide == null)
        {
            currentArenaSide = personality != null ? personality.getPreferredArenaSide() : ArenaSide.EAST;
        }
        if (random.nextDouble() < 0.15)
        {
            ArenaSide[] sides = ArenaSide.values();
            int idx = currentArenaSide.ordinal();
            int step = random.nextBoolean() ? 1 : -1;
            currentArenaSide = sides[(idx + step + sides.length) % sides.length];
        }
    }

    // =========================================================================
    // Technique 4: Fuzzy Per-Kill Thresholds & Natural Inventory Slot Selection
    // =========================================================================

    public FuzzyThresholds rollKillThresholds(VardorvisConfig config)
    {
        if (config == null)
        {
            return activeThresholds;
        }
        HumanizationProfile profile = config.humanizationProfile();
        if (tripRestockMinFood < 0)
        {
            rollTripRestockMinFood(config);
        }
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            activeThresholds = new FuzzyThresholds(
                    config.eatHpThreshold(),
                    config.comboEatHpThreshold(),
                    config.betweenKillHealHp(),
                    config.autoDrinkPrayerThreshold(),
                    Math.max(config.autoDrinkPrayerThreshold(), 35),
                    config.combatReboostThreshold(),
                    config.staminaEnergyThreshold(),
                    config.deathChargeHpThreshold(),
                    config.minFoodForNextKill()
            );
            return activeThresholds;
        }

        int eatSpread = spreadForProfile(profile, 4, 6, 8);
        int prayerSpread = spreadForProfile(profile, 3, 5, 7);
        int betweenPraySpread = spreadForProfile(profile, 4, 7, 10);
        int stamSpread = spreadForProfile(profile, 4, 6, 8);
        int dcSpread = spreadForProfile(profile, 20, 30, 45);
        int healSpread = spreadForProfile(profile, 4, 6, 8);

        int emergencyFloor = config.autoEmergencyTeleport() ? config.emergencyTeleportHp() + 2 : 12;
        int eatHp = clampInt(config.eatHpThreshold() + symmetricOffset(eatSpread),
                Math.max(20, emergencyFloor + 4), 95);
        int comboMin = Math.min(eatHp - 4, Math.max(12, emergencyFloor));
        int comboEatHp = clampInt(config.comboEatHpThreshold() + symmetricOffset(Math.max(2, eatSpread - 1)),
                Math.min(12, comboMin), Math.max(12, eatHp - 4));
        int betweenKillHealHp = clampInt(config.betweenKillHealHp() + symmetricOffset(healSpread), 40, 99);
        int prayerDrink = clampInt(config.autoDrinkPrayerThreshold() + symmetricOffset(prayerSpread), 8, 95);
        int betweenKillPrayerTarget = clampInt(
                Math.max(config.autoDrinkPrayerThreshold() + 15, 38) + symmetricOffset(betweenPraySpread),
                25, 75);
        int reboost = clampInt(config.combatReboostThreshold() + symmetricOffset(1), 0, 19);
        int stamina = clampInt(config.staminaEnergyThreshold() + symmetricOffset(stamSpread), 10, 90);
        int deathCharge = clampInt(config.deathChargeHpThreshold() + symmetricOffset(dcSpread), 30, 400);

        activeThresholds = new FuzzyThresholds(
                eatHp,
                comboEatHp,
                betweenKillHealHp,
                prayerDrink,
                betweenKillPrayerTarget,
                reboost,
                stamina,
                deathCharge,
                tripRestockMinFood
        );
        return activeThresholds;
    }

    public int rollTripRestockMinFood(VardorvisConfig config)
    {
        if (config == null)
        {
            return 2;
        }
        int base = config.minFoodForNextKill();
        HumanizationProfile profile = config.humanizationProfile();
        if (profile == null || profile == HumanizationProfile.OFF || base <= 0)
        {
            tripRestockMinFood = base;
            return tripRestockMinFood;
        }
        int delta = random.nextInt(3) - 1; // -1, 0, +1
        int rolled = clampInt(base + delta, 1, 20);
        tripRestockMinFood = rolled;
        if (activeThresholds != null)
        {
            activeThresholds = new FuzzyThresholds(
                    activeThresholds.getEatHp(),
                    activeThresholds.getComboEatHp(),
                    activeThresholds.getBetweenKillHealHp(),
                    activeThresholds.getPrayerDrinkThreshold(),
                    activeThresholds.getBetweenKillPrayerTarget(),
                    activeThresholds.getCombatReboostThreshold(),
                    activeThresholds.getStaminaThreshold(),
                    activeThresholds.getDeathChargeHp(),
                    tripRestockMinFood
            );
        }
        return tripRestockMinFood;
    }

    public void rerollEatThresholds(VardorvisConfig config)
    {
        if (config == null)
        {
            return;
        }
        if (activeThresholds == null)
        {
            rollKillThresholds(config);
            return;
        }
        HumanizationProfile profile = config.humanizationProfile();
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return;
        }
        int eatSpread = spreadForProfile(profile, 4, 6, 8);
        int emergencyFloor = config.autoEmergencyTeleport() ? config.emergencyTeleportHp() + 2 : 12;
        int eatHp = clampInt(config.eatHpThreshold() + symmetricOffset(eatSpread),
                Math.max(20, emergencyFloor + 4), 95);
        int comboMin = Math.min(eatHp - 4, Math.max(12, emergencyFloor));
        int comboEatHp = clampInt(config.comboEatHpThreshold() + symmetricOffset(Math.max(2, eatSpread - 1)),
                Math.min(12, comboMin), Math.max(12, eatHp - 4));
        activeThresholds = new FuzzyThresholds(
                eatHp,
                comboEatHp,
                activeThresholds.getBetweenKillHealHp(),
                activeThresholds.getPrayerDrinkThreshold(),
                activeThresholds.getBetweenKillPrayerTarget(),
                activeThresholds.getCombatReboostThreshold(),
                activeThresholds.getStaminaThreshold(),
                activeThresholds.getDeathChargeHp(),
                activeThresholds.getRestockMinFood()
        );
    }

    public void rerollPrayerThreshold(VardorvisConfig config)
    {
        if (config == null)
        {
            return;
        }
        if (activeThresholds == null)
        {
            rollKillThresholds(config);
            return;
        }
        HumanizationProfile profile = config.humanizationProfile();
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return;
        }
        int prayerSpread = spreadForProfile(profile, 3, 5, 7);
        int prayerDrink = clampInt(config.autoDrinkPrayerThreshold() + symmetricOffset(prayerSpread), 8, 95);
        activeThresholds = new FuzzyThresholds(
                activeThresholds.getEatHp(),
                activeThresholds.getComboEatHp(),
                activeThresholds.getBetweenKillHealHp(),
                prayerDrink,
                activeThresholds.getBetweenKillPrayerTarget(),
                activeThresholds.getCombatReboostThreshold(),
                activeThresholds.getStaminaThreshold(),
                activeThresholds.getDeathChargeHp(),
                activeThresholds.getRestockMinFood()
        );
    }

    public FuzzyThresholds getOrRollThresholds(VardorvisConfig config)
    {
        if (activeThresholds == null)
        {
            return rollKillThresholds(config);
        }
        return activeThresholds;
    }

    public VardorvisFightAutomation.ItemSlot selectFoodSlot(
            Item[] items,
            int preferredFoodId,
            int[] priorityIds,
            Map<Integer, Point> slotCenters,
            Point cursorPos,
            HumanizationProfile profile)
    {
        if (items == null || items.length == 0)
        {
            return null;
        }

        List<Integer> matchingSlots = Collections.emptyList();
        int matchedItemId = -1;
        if (preferredFoodId > 0)
        {
            matchingSlots = collectSlotsForItemId(items, preferredFoodId);
            if (!matchingSlots.isEmpty())
            {
                matchedItemId = preferredFoodId;
            }
        }
        if (matchingSlots.isEmpty() && priorityIds != null)
        {
            for (int foodId : priorityIds)
            {
                matchingSlots = collectSlotsForItemId(items, foodId);
                if (!matchingSlots.isEmpty())
                {
                    matchedItemId = foodId;
                    break;
                }
            }
        }
        if (matchingSlots.isEmpty())
        {
            return null;
        }
        if (profile == null || profile == HumanizationProfile.OFF || matchingSlots.size() == 1)
        {
            return new VardorvisFightAutomation.ItemSlot(matchingSlots.get(0), matchedItemId);
        }

        int chosenSlot = pickNaturalInventorySlot(matchingSlots, slotCenters, cursorPos);
        return new VardorvisFightAutomation.ItemSlot(chosenSlot, matchedItemId);
    }

    public VardorvisFightAutomation.ItemSlot selectPotionSlot(
            Item[] items,
            int[] lowestToHighestPriorityIds,
            Map<Integer, Point> slotCenters,
            Point cursorPos,
            HumanizationProfile profile)
    {
        if (items == null || items.length == 0 || lowestToHighestPriorityIds == null)
        {
            return null;
        }

        List<VardorvisFightAutomation.ItemSlot> lowestCandidates = new ArrayList<>();
        List<VardorvisFightAutomation.ItemSlot> otherCandidates = new ArrayList<>();
        int bestPriorityIndex = Integer.MAX_VALUE;

        for (int pIdx = 0; pIdx < lowestToHighestPriorityIds.length; pIdx++)
        {
            int targetId = lowestToHighestPriorityIds[pIdx];
            for (int slot = 0; slot < items.length; slot++)
            {
                Item item = items[slot];
                if (item != null && item.getQuantity() > 0 && item.getId() == targetId)
                {
                    VardorvisFightAutomation.ItemSlot found = new VardorvisFightAutomation.ItemSlot(slot, targetId);
                    if (pIdx <= bestPriorityIndex)
                    {
                        bestPriorityIndex = pIdx;
                        lowestCandidates.add(found);
                    }
                    else
                    {
                        otherCandidates.add(found);
                    }
                }
            }
        }

        if (lowestCandidates.isEmpty())
        {
            return null;
        }
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return lowestCandidates.get(0);
        }

        if ((profile == HumanizationProfile.BALANCED || profile == HumanizationProfile.CAREFUL)
                && !otherCandidates.isEmpty()
                && cursorPos != null
                && random.nextDouble() < 0.12)
        {
            VardorvisFightAutomation.ItemSlot closestOther = closestByCursor(otherCandidates, slotCenters, cursorPos);
            if (closestOther != null && distanceBetween(cursorPos, resolveSlotCenter(closestOther.getSlot(), slotCenters)) <= 60.0)
            {
                return closestOther;
            }
        }

        if (lowestCandidates.size() == 1)
        {
            return lowestCandidates.get(0);
        }
        if (cursorPos != null)
        {
            VardorvisFightAutomation.ItemSlot closest = closestByCursor(lowestCandidates, slotCenters, cursorPos);
            if (closest != null)
            {
                return closest;
            }
        }
        return lowestCandidates.get(random.nextInt(Math.min(2, lowestCandidates.size())));
    }

    private int pickNaturalInventorySlot(
            List<Integer> slots,
            Map<Integer, Point> slotCenters,
            Point cursorPos)
    {
        InventoryOrderStyle style = personality != null
                ? personality.getFoodOrderStyle()
                : InventoryOrderStyle.NEAREST_CURSOR;

        List<Integer> ordered = new ArrayList<>(slots);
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
    // Technique 5 & 6: Skewed Between-Kill Pacing, Sticky Habits & Camera Realism
    // =========================================================================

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

    public int rollPostKillLootWaitTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 2;
        }
        switch (profile)
        {
            case FAST:
                return sampleSkewedTicks(2, 1.3, 0.45, 7);
            case CAREFUL:
                return sampleSkewedTicks(3, 3.2, 0.45, 11);
            case BALANCED:
            default:
                return sampleSkewedTicks(2, 2.2, 0.45, 9);
        }
    }

    public int rollLootClickIntervalTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 2;
        }
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(2, 0.6, 5);
            case CAREFUL:
                return sampleGeometricTicks(2, 1.5, 7);
            case BALANCED:
            default:
                return sampleGeometricTicks(2, 1.1, 6);
        }
    }

    public int rollBetweenKillIdlePauseTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int rollIdleFidgetIntervalTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int sampleScrollZoomDirection(HumanizationProfile profile, int currentZoom)
    {
        if (profile == null || profile == HumanizationProfile.OFF || currentZoom <= 0)
        {
            return 0;
        }
        if (currentZoom > 380)
        {
            return 1; // scrollDown zooms out
        }
        if (currentZoom < 200)
        {
            return -1; // scrollUp zooms in
        }
        return random.nextBoolean() ? 1 : -1;
    }

    public BetweenKillPrepOrder rollBetweenKillPrepOrder(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return BetweenKillPrepOrder.LOOT_FIRST;
        }
        BetweenKillPrepOrder[] values = BetweenKillPrepOrder.values();
        double[] weights = {0.45, 0.25, 0.20, 0.10};

        if (currentPrepOrderState == null)
        {
            currentPrepOrderState = sampleWeightedEnum(values, weights, -1);
            return currentPrepOrderState;
        }
        double stayProb = personality != null
                ? clamp(personality.getHabitStickiness() * 0.88, 0.62, 0.82)
                : 0.75;
        if (random.nextDouble() < stayProb)
        {
            return currentPrepOrderState;
        }
        currentPrepOrderState = sampleWeightedEnum(values, weights, currentPrepOrderState.ordinal());
        return currentPrepOrderState;
    }

    private <T> T sampleWeightedEnum(T[] values, double[] weights, int excludeIndex)
    {
        double total = 0.0;
        for (int i = 0; i < values.length; i++)
        {
            if (i != excludeIndex)
            {
                total += weights[i];
            }
        }
        double r = random.nextDouble() * total;
        double acc = 0.0;
        for (int i = 0; i < values.length; i++)
        {
            if (i == excludeIndex)
            {
                continue;
            }
            acc += weights[i];
            if (r <= acc)
            {
                return values[i];
            }
        }
        return values[0];
    }

    public boolean shouldSkipSparseVialDrop(HumanizationProfile profile, int emptySlots, int emptyVialCount)
    {
        if (profile == null || profile == HumanizationProfile.OFF || emptySlots < 8 || emptyVialCount != 1)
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
                chance = 0.32;
                break;
            case BALANCED:
            default:
                chance = 0.22;
                break;
        }
        return random.nextDouble() < chance;
    }

    public boolean shouldUseQuickPrayersOrb(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double baseChance;
        switch (profile)
        {
            case FAST:
                baseChance = 0.45;
                break;
            case CAREFUL:
                baseChance = 0.60;
                break;
            case BALANCED:
            default:
                baseChance = 0.55;
                break;
        }
        double mult = personality != null ? personality.getQuickPrayerOrbMultiplier() : 1.0;
        double stick = personality != null ? personality.getHabitStickiness() : 0.86;
        return quickPrayerOrbHabit.next(random, clamp(baseChance * mult, 0.15, 0.88), stick);
    }

    public boolean shouldStaggerStartAttackOneTick(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.15;
                break;
            case CAREFUL:
                chance = 0.50;
                break;
            case BALANCED:
            default:
                chance = 0.35;
                break;
        }
        return random.nextDouble() < chance;
    }

    public boolean shouldGlanceHarmlessTabDuringPause(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int rollThrallRecastDriftTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int rollSpecActivationDriftTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(0, 1.3 * rangeScale, 6);
            case CAREFUL:
                return sampleGeometricTicks(1, 5.5 * rangeScale, 18);
            case BALANCED:
            default:
                return sampleGeometricTicks(0, 3.8 * rangeScale, 14);
        }
    }

    public int rollDeathChargeDriftTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double rangeScale = personality != null ? personality.getNonUrgentRangeScale() : 1.0;
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(0, 1.0 * rangeScale, 5);
            case CAREFUL:
                return sampleGeometricTicks(1, 3.8 * rangeScale, 12);
            case BALANCED:
            default:
                return sampleGeometricTicks(0, 2.3 * rangeScale, 9);
        }
    }

    public boolean shouldDriftOffCanvasDuringWait(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public boolean shouldAnticipatoryHover(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public boolean shouldReturnToHomeTab(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public boolean shouldTriggerBetweenKillCameraNudge(HumanizationProfile profile, int killsSinceLastNudge)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        if (nextCameraNudgeKillTarget <= 0)
        {
            nextCameraNudgeKillTarget = rollCameraNudgeTarget(profile);
        }
        if (killsSinceLastNudge >= nextCameraNudgeKillTarget)
        {
            nextCameraNudgeKillTarget = rollCameraNudgeTarget(profile);
            return true;
        }
        return false;
    }

    private int rollCameraNudgeTarget(HumanizationProfile profile)
    {
        switch (profile)
        {
            case FAST:
                return sampleGeometricTicks(2, 5.5, 24);
            case CAREFUL:
                return sampleGeometricTicks(1, 2.8, 18);
            case BALANCED:
            default:
                return sampleGeometricTicks(1, 3.5, 20);
        }
    }

    public boolean shouldUseMiddleMouseCameraDrag(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF || personality == null)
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

    public int sampleCameraDragDeltaX(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        int mag = sampleLogNormalMs(50, 165, 1.0);
        int sign = pickBiasedYawSign();
        return sign * mag;
    }

    public int sampleCameraDragDeltaY(HumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (currentPitch < SAFE_PITCH_MIN || currentPitch > SAFE_PITCH_MAX)
        {
            // Let arrow-key fallback or flat horizontal drag handle out-of-range pitch
            // without risking camera-invert setting differences.
            return 0;
        }
        if (random.nextDouble() >= 0.35)
        {
            return 0;
        }
        int mag = sampleLogNormalMs(6, 22, 1.0);
        return random.nextBoolean() ? mag : -mag;
    }

    public int sampleCameraYawHoldMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    private int pickBiasedYawSign()
    {
        if (personality == null)
        {
            return random.nextBoolean() ? 1 : -1;
        }
        int pref = personality.getPreferredYawSign() >= 0 ? 1 : -1;
        return random.nextDouble() < personality.getYawDirectionBias() ? pref : -pref;
    }

    public int sampleCameraPitchHoldMs(HumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HumanizationProfile.OFF || random.nextDouble() >= 0.40)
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

    public int rollMidFightCameraIntervalTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public boolean shouldTriggerMidFightCameraNudge(
            HumanizationProfile profile,
            boolean enableCameraAndHover,
            VardorvisVariant variant,
            int currentHp,
            int eatThreshold,
            boolean hasHeadThreat,
            boolean inHazardDanger,
            boolean strangleActive,
            boolean interactingBoss,
            int totalTicks,
            int nextMidFightCameraTick)
    {
        if (!enableCameraAndHover
                || profile == null
                || profile == HumanizationProfile.OFF
                || variant == VardorvisVariant.AWAKENED
                || currentHp <= eatThreshold + 10
                || hasHeadThreat
                || inHazardDanger
                || strangleActive
                || !interactingBoss
                || nextMidFightCameraTick < 0
                || totalTicks < nextMidFightCameraTick)
        {
            return false;
        }
        return true;
    }

    public int sampleMidFightCameraYawHoldMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int sampleMidFightCameraPitchHoldMs(HumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public int sampleMidFightCameraDragDeltaX(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return pickBiasedYawSign() * sampleLogNormalMs(35, 110, 1.0);
    }

    public int sampleMidFightCameraDragDeltaY(HumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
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

    public boolean shouldTieBreakLootCandidate(HumanizationProfile profile)
    {
        return profile != null && profile != HumanizationProfile.OFF && random.nextDouble() < 0.25;
    }

    // =========================================================================
    // Helpers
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

    private static List<Integer> collectSlotsForItemId(Item[] items, int itemId)
    {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < items.length; i++)
        {
            Item item = items[i];
            if (item != null && item.getQuantity() > 0 && item.getId() == itemId)
            {
                slots.add(i);
            }
        }
        return slots;
    }

    private static VardorvisFightAutomation.ItemSlot closestByCursor(
            List<VardorvisFightAutomation.ItemSlot> candidates,
            Map<Integer, Point> slotCenters,
            Point cursorPos)
    {
        if (candidates == null || candidates.isEmpty())
        {
            return null;
        }
        VardorvisFightAutomation.ItemSlot best = candidates.get(0);
        double bestDist = Double.MAX_VALUE;
        for (VardorvisFightAutomation.ItemSlot candidate : candidates)
        {
            double dist = distanceBetween(cursorPos, resolveSlotCenter(candidate.getSlot(), slotCenters));
            if (dist < bestDist)
            {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    private static Point resolveSlotCenter(int slot, Map<Integer, Point> slotCenters)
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

    private static double distanceBetween(Point a, Point b)
    {
        if (a == null || b == null)
        {
            return 0.0;
        }
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        return Math.hypot(dx, dy);
    }

    private static double centerX(Rectangle r)
    {
        return r != null ? r.getCenterX() : 0.0;
    }

    private static double centerY(Rectangle r)
    {
        return r != null ? r.getCenterY() : 0.0;
    }

    private int spreadForProfile(HumanizationProfile profile, int fast, int balanced, int careful)
    {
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

    private int symmetricOffset(int spread)
    {
        if (spread <= 0)
        {
            return 0;
        }
        double val = (random.nextGaussian() * 0.45) * spread;
        return clampInt((int) Math.round(val), -spread, spread);
    }

    private static double reflectIntoBounds(double value, double min, double max)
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

    private static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max)
    {
        if (min > max)
        {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
