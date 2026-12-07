package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.Item;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer.StickyHabit;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable Vardorvis-specific humanization layer built on top of {@link HelperHumanizer}.
 * Delegates shared timing curves, fatigue/warm-up/attention waves, account personality seeding,
 * anisotropic click scatter, and sticky habits to {@link HelperHumanizer} while retaining
 * Vardorvis mechanics (Head Gaze, Strangle QTE, tendrils, arena side rotation, and combat thresholds).
 */
public final class VardorvisHumanizer
{
    public static final int SAFE_PITCH_MIN = HelperHumanizer.SAFE_PITCH_MIN;
    public static final int SAFE_PITCH_MAX = HelperHumanizer.SAFE_PITCH_MAX;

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

    @Getter
    private final HelperHumanizer core;

    @Getter
    private AccountPersonality personality;
    @Getter
    private ArenaSide currentArenaSide;
    @Getter
    private FuzzyThresholds activeThresholds;

    private int nextCameraNudgeKillTarget = -1;
    private int tripRestockMinFood = -1;

    private BetweenKillPrepOrder currentPrepOrderState = null;
    private final StickyHabit quickPrayerOrbHabit = new StickyHabit();
    private final StickyHabit doubleClickDodgeHabit = new StickyHabit();
    private final StickyHabit doubleClickAttackHabit = new StickyHabit();
    private final StickyHabit lazyRevertHeadGazeHabit = new StickyHabit();

    public VardorvisHumanizer()
    {
        this.core = new HelperHumanizer();
        this.personality = buildPersonalityFromCore(core.getPersonality(), null);
        this.currentArenaSide = this.personality.getPreferredArenaSide();
    }

    public VardorvisHumanizer(Random random, LongSupplier clockMillis)
    {
        this.core = new HelperHumanizer(random, clockMillis);
        this.personality = buildPersonalityFromCore(core.getPersonality(), null);
        this.currentArenaSide = this.personality.getPreferredArenaSide();
    }

    public VardorvisHumanizer(Random random, LongSupplier clockMillis, DoubleSupplier externalFatigueSupplier)
    {
        this.core = new HelperHumanizer(random, clockMillis, externalFatigueSupplier);
        this.personality = buildPersonalityFromCore(core.getPersonality(), null);
        this.currentArenaSide = this.personality.getPreferredArenaSide();
    }

    public Random getRandom()
    {
        return core.getRandom();
    }

    public double getAttentionMultiplier()
    {
        return core.getAttentionMultiplier();
    }

    public double getCurrentKillPerformanceMultiplier()
    {
        return core.getCurrentPeriodPerformanceMultiplier();
    }

    private static HelperHumanizationProfile toShared(HumanizationProfile profile)
    {
        return VardorvisConfig.HumanizationProfile.toSharedProfile(profile);
    }

    public void resetSession()
    {
        core.resetSession();
        nextCameraNudgeKillTarget = -1;
        tripRestockMinFood = -1;
        activeThresholds = null;
        currentPrepOrderState = null;
        quickPrayerOrbHabit.reset();
        doubleClickDodgeHabit.reset();
        doubleClickAttackHabit.reset();
        lazyRevertHeadGazeHabit.reset();
    }

    public void ensurePersonalityForAccount(String accountName)
    {
        if (core.ensurePersonalityForAccount(accountName))
        {
            String normalized = accountName == null ? "" : accountName.trim().toLowerCase(Locale.ROOT);
            this.personality = buildPersonalityFromCore(
                    core.getPersonality(),
                    normalized.isEmpty() ? null : normalized);
            this.currentArenaSide = this.personality.getPreferredArenaSide();
        }
    }

    /**
     * Derives a rich per-account parameter vector deterministically from account name,
     * with a gentle weekly drift component for mutable habits.
     */
    public AccountPersonality derivePersonality(String accountName)
    {
        HelperHumanizer.AccountPersonality base = core.derivePersonality(accountName);
        return buildPersonalityFromCore(base, accountName);
    }

    private AccountPersonality buildPersonalityFromCore(
            HelperHumanizer.AccountPersonality base,
            String accountName)
    {
        long baseSeed;
        long weeklySeed;
        long weekBucket = core.getCurrentWeekBucket();
        if (accountName == null || accountName.trim().isEmpty())
        {
            baseSeed = core.getRandom().nextLong();
            weeklySeed = baseSeed ^ (weekBucket * 0x9E3779B97F4A7C15L);
        }
        else
        {
            String normalized = accountName.trim().toLowerCase(Locale.ROOT);
            baseSeed = HelperHumanizer.hash64((normalized + ":vardorvis").getBytes(StandardCharsets.UTF_8));
            weeklySeed = HelperHumanizer.hash64((normalized + ":vardorvis:w" + weekBucket).getBytes(StandardCharsets.UTF_8));
        }

        Random r = new Random(baseSeed);
        Random wr = new Random(weeklySeed);

        ArenaSide[] sides = ArenaSide.values();
        ArenaSide side = sides[r.nextInt(sides.length)];
        SporeOrderStyle sporeStyle = r.nextDouble() < 0.72 ? SporeOrderStyle.NEAREST_CURSOR : SporeOrderStyle.TOP_TO_BOTTOM;
        double baseOrbMult = 0.72 + r.nextDouble() * 0.56;
        double orbMult = HelperHumanizer.clamp(0.82 * baseOrbMult + 0.18 * (0.72 + wr.nextDouble() * 0.56), 0.68, 1.32);

        List<Double> weights = new ArrayList<>(RoutineActionType.values().length);
        for (int i = 0; i < RoutineActionType.values().length; i++)
        {
            double bw = 0.78 + r.nextDouble() * 0.48;
            double ww = 0.78 + wr.nextDouble() * 0.48;
            weights.add(0.82 * bw + 0.18 * ww);
        }

        return new AccountPersonality(
                base.getPreferredHomeTab(),
                side,
                InventoryOrderStyle.valueOf(base.getInventoryOrderStyle().name()),
                sporeStyle,
                base.getReactionBias(),
                base.getSigmaMultiplier(),
                base.getLapseRateMultiplier(),
                base.getDoubleClickRateMultiplier(),
                orbMult,
                base.getHabitStickiness(),
                CameraInputStyle.valueOf(base.getCameraInputStyle().name()),
                base.getPreferredYawSign(),
                base.getYawDirectionBias(),
                base.getAimBiasX(),
                base.getAimBiasY(),
                base.getNonUrgentRangeScale(),
                Collections.unmodifiableList(weights),
                base.getWarmupPeakExtra(),
                base.getWarmupTauMinutes()
        );
    }

    public void onSessionStart()
    {
        core.onSessionStart();
    }

    public void onKillStart(VardorvisConfig config)
    {
        onSessionStart();
        HumanizationProfile profile = config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED;
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            core.resetAttentionForOff();
            core.resetPeriodPerformanceForOff();
        }
        else
        {
            HelperHumanizationProfile shared = toShared(profile);
            core.reanchorAttention(shared);
            core.rollPeriodPerformanceFactor(shared);
        }
        rollKillThresholds(config);
    }

    public void onKillCompleted()
    {
        core.recordCompletedCycle();
    }

    public void onFightTick(int totalTicks, VardorvisConfig config)
    {
        HumanizationProfile profile = config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED;
        core.onActivityTick(totalTicks, toShared(profile));
    }

    public double stepAttentionWave(HumanizationProfile profile)
    {
        return core.stepAttentionWave(toShared(profile));
    }

    public void recordRestRecovery(long restDurationMs)
    {
        core.recordRestRecovery(restDurationMs);
    }

    public double getFatigueMultiplier(HumanizationProfile profile)
    {
        return core.getFatigueMultiplier(toShared(profile));
    }

    public double getWarmupMultiplier(HumanizationProfile profile)
    {
        return core.getWarmupMultiplier(toShared(profile));
    }

    public double getCombinedSpeedMultiplier(HumanizationProfile profile)
    {
        return core.getCombinedSpeedMultiplier(toShared(profile));
    }

    // =========================================================================
    // Rejection-Resampled Log-Normal Curves & Routine Phase Breaking
    // =========================================================================

    public int sampleLogNormalMs(int minMs, int maxMs, double scale)
    {
        return core.sampleLogNormalMs(minMs, maxMs, scale);
    }

    public int sampleLapseMs(HumanizationProfile profile)
    {
        return core.sampleLapseMs(toShared(profile));
    }

    public int sampleHeadGazeDelayMs(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (variant == VardorvisVariant.AWAKENED)
        {
            return core.sampleLogNormalMs(40, 135, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(120, 260, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(240, 460, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(180, 380, scale);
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
        return core.getRandom().nextDouble() < chance;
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
        return core.sampleLogNormalMs(minMs, cappedMax, scale);
    }

    public int sampleCombatActionDelayMs(HumanizationProfile profile)
    {
        return core.sampleActionDelayMs(toShared(profile));
    }

    public int sampleRoutineActionDelayMs(HumanizationProfile profile)
    {
        return core.sampleRoutineActionDelayMs(toShared(profile));
    }

    public int sampleSafeRoutineEatDelayMs(HumanizationProfile profile)
    {
        return core.sampleSafeRoutineDelayMs(toShared(profile));
    }

    public int sampleNoticeTicks(HumanizationProfile profile)
    {
        return core.sampleNoticeTicks(toShared(profile));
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
                return core.sampleLogNormalMs(65, 125, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(115, 205, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(90, 170, scale);
        }
    }

    public int sampleEmergencyTeleportDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return core.sampleLogNormalMs(35, 95, 1.0);
    }

    public int sampleStrangleInitialDelayMs(HumanizationProfile profile, VardorvisVariant variant)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        if (variant == VardorvisVariant.AWAKENED)
        {
            return core.sampleLogNormalMs(70, 140, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(150, 240, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(260, 400, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(210, 350, scale);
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
            return core.sampleLogNormalMs(45, 95, Math.min(1.05, getCombinedSpeedMultiplier(profile)));
        }
        double scale = getCombinedSpeedMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(80, 145, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(120, 215, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(100, 185, scale);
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

    public List<RoutineActionType> rollRoutineActionOrder(HumanizationProfile profile)
    {
        RoutineActionType[] all = RoutineActionType.values();
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return Arrays.asList(all);
        }
        double[] baseWeights = {2.2, 1.4, 1.0, 1.1, 1.2, 0.9};
        List<Double> pWeights = personality != null ? personality.getRoutineActionWeights() : null;
        double[] combined = new double[all.length];
        for (int i = 0; i < all.length; i++)
        {
            double pw = (pWeights != null && i < pWeights.size()) ? pWeights.get(i) : 1.0;
            combined[i] = Math.max(0.1, baseWeights[i] * pw);
        }
        return core.weightedShuffle(Arrays.asList(all), combined, toShared(profile));
    }

    public int sampleReattackGapTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 1;
        }
        double speed = getCombinedSpeedMultiplier(profile);
        double roll = core.getRandom().nextDouble();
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
    // Spore Ordering, Anisotropic Scatter & Aim Bias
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
        return core.jitterPointInTile(tilePoly, centerFallback, viewportBounds, null, toShared(profile));
    }

    public Point jitterPointInTile(
            Polygon tilePoly,
            Point centerFallback,
            Rectangle viewportBounds,
            Point cursorPos,
            HumanizationProfile profile)
    {
        return core.jitterPointInTile(tilePoly, centerFallback, viewportBounds, cursorPos, toShared(profile));
    }

    public Point samplePointInShape(Shape shape, Rectangle viewportBounds, HumanizationProfile profile)
    {
        return core.samplePointInShape(shape, viewportBounds, null, toShared(profile));
    }

    public Point samplePointInShape(
            Shape shape,
            Rectangle viewportBounds,
            Point cursorPos,
            HumanizationProfile profile)
    {
        return core.samplePointInShape(shape, viewportBounds, cursorPos, toShared(profile));
    }

    public Point sampleGaussianPointInRect(Rectangle bounds, HumanizationProfile profile)
    {
        return core.sampleGaussianPointInRect(bounds, null, toShared(profile));
    }

    public Point sampleGaussianPointInRect(Rectangle bounds, Point cursorPos, HumanizationProfile profile)
    {
        return core.sampleGaussianPointInRect(bounds, cursorPos, toShared(profile));
    }

    public int samplePostTabSettleMs(HumanizationProfile profile)
    {
        return core.samplePostTabSettleMs(toShared(profile));
    }

    public int sampleShiftHoldPreClickMs(HumanizationProfile profile)
    {
        return core.sampleShiftHoldPreClickMs(toShared(profile));
    }

    public int sampleShiftReleasePostClickMs(HumanizationProfile profile)
    {
        return core.sampleShiftReleasePostClickMs(toShared(profile));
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
        return doubleClickDodgeHabit.next(core.getRandom(), HelperHumanizer.clamp(baseChance * mult, 0.04, 0.45), stick);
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
        return doubleClickAttackHabit.next(core.getRandom(), HelperHumanizer.clamp(baseChance * mult, 0.03, 0.35), stick);
    }

    public int sampleDoubleClickGapMs(HumanizationProfile profile)
    {
        return core.sampleDoubleClickGapMs(toShared(profile));
    }

    // =========================================================================
    // Zero-Risk & Strictly Safety-Gated Minor Mistakes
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
        return lazyRevertHeadGazeHabit.next(core.getRandom(), chance, stick);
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
        return core.getRandom().nextDouble() < chance;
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
        return core.getRandom().nextDouble() < chance;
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
        return core.getRandom().nextDouble() < HelperHumanizer.clamp(baseChance * mult, 0.005, 0.07);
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
        return core.getRandom().nextDouble() < HelperHumanizer.clamp(baseChance * mult, 0.01, 0.14);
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
        return core.getRandom().nextDouble() < HelperHumanizer.clamp(baseChance * mult, 0.005, 0.09);
    }

    public boolean shouldMisclickEmptyInventorySlot(
            HumanizationProfile profile,
            boolean allowSafeMinorMistakes,
            boolean urgent,
            boolean isEscape)
    {
        return core.shouldMisclickEmptyInventorySlot(toShared(profile), allowSafeMinorMistakes, urgent, isEscape);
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
        if (core.getRandom().nextDouble() < 0.15)
        {
            ArenaSide[] sides = ArenaSide.values();
            int idx = currentArenaSide.ordinal();
            int step = core.getRandom().nextBoolean() ? 1 : -1;
            currentArenaSide = sides[(idx + step + sides.length) % sides.length];
        }
    }

    // =========================================================================
    // Fuzzy Per-Kill Thresholds & Natural Inventory Slot Selection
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

        HelperHumanizationProfile shared = toShared(profile);
        int emergencyFloor = config.autoEmergencyTeleport() ? config.emergencyTeleportHp() + 2 : 12;
        int eatHp = core.fuzzThreshold(config.eatHpThreshold(), 4, 6, 8, Math.max(20, emergencyFloor + 4), 95, shared);
        int comboMin = Math.min(eatHp - 4, Math.max(12, emergencyFloor));
        int comboEatHp = core.fuzzThreshold(config.comboEatHpThreshold(), 3, 5, 7, Math.min(12, comboMin), Math.max(12, eatHp - 4), shared);
        int betweenKillHealHp = core.fuzzThreshold(config.betweenKillHealHp(), 4, 6, 8, 40, 99, shared);
        int prayerDrink = core.fuzzThreshold(config.autoDrinkPrayerThreshold(), 3, 5, 7, 8, 95, shared);
        int betweenKillPrayerTarget = core.fuzzThreshold(
                Math.max(config.autoDrinkPrayerThreshold() + 15, 38), 4, 7, 10, 25, 75, shared);
        int reboost = core.fuzzThreshold(config.combatReboostThreshold(), 1, 1, 1, 0, 19, shared);
        int stamina = core.fuzzThreshold(config.staminaEnergyThreshold(), 4, 6, 8, 10, 90, shared);
        int deathCharge = core.fuzzThreshold(config.deathChargeHpThreshold(), 20, 30, 45, 30, 400, shared);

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
        int delta = core.getRandom().nextInt(3) - 1;
        tripRestockMinFood = HelperHumanizer.clampInt(base + delta, 1, 20);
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
        HelperHumanizationProfile shared = toShared(profile);
        int emergencyFloor = config.autoEmergencyTeleport() ? config.emergencyTeleportHp() + 2 : 12;
        int eatHp = core.fuzzThreshold(config.eatHpThreshold(), 4, 6, 8, Math.max(20, emergencyFloor + 4), 95, shared);
        int comboMin = Math.min(eatHp - 4, Math.max(12, emergencyFloor));
        int comboEatHp = core.fuzzThreshold(config.comboEatHpThreshold(), 3, 5, 7, Math.min(12, comboMin), Math.max(12, eatHp - 4), shared);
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
        int prayerDrink = core.fuzzThreshold(config.autoDrinkPrayerThreshold(), 3, 5, 7, 8, 95, toShared(profile));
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
        int chosenSlot = core.selectNaturalInventorySlot(matchingSlots, slotCenters, cursorPos, toShared(profile));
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
                && core.getRandom().nextDouble() < 0.12)
        {
            VardorvisFightAutomation.ItemSlot closestOther = closestByCursor(otherCandidates, slotCenters, cursorPos);
            if (closestOther != null
                    && HelperHumanizer.distanceBetween(cursorPos, HelperHumanizer.resolveSlotCenter(closestOther.getSlot(), slotCenters)) <= 60.0)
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
        return lowestCandidates.get(core.getRandom().nextInt(Math.min(2, lowestCandidates.size())));
    }

    // =========================================================================
    // Skewed Between-Kill Pacing, Sticky Habits & Camera Realism
    // =========================================================================

    public int sampleSkewedTicks(int minTicks, double medianExtra, double sigma, int resampleCap)
    {
        return core.sampleSkewedTicks(minTicks, medianExtra, sigma, resampleCap);
    }

    public int sampleGeometricTicks(int minTicks, double meanExtra, int resampleCap)
    {
        return core.sampleGeometricTicks(minTicks, meanExtra, resampleCap);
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
        return core.rollIdlePauseTicks(toShared(profile));
    }

    public int rollIdleFidgetIntervalTicks(HumanizationProfile profile)
    {
        return core.rollIdleFidgetIntervalTicks(toShared(profile));
    }

    public int sampleScrollZoomDirection(HumanizationProfile profile, int currentZoom)
    {
        return core.sampleScrollZoomDirection(toShared(profile), currentZoom);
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
                ? HelperHumanizer.clamp(personality.getHabitStickiness() * 0.88, 0.62, 0.82)
                : 0.75;
        if (core.getRandom().nextDouble() < stayProb)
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
        double r = core.getRandom().nextDouble() * total;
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
        return core.getRandom().nextDouble() < chance;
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
        return quickPrayerOrbHabit.next(core.getRandom(), HelperHumanizer.clamp(baseChance * mult, 0.15, 0.88), stick);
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
        return core.getRandom().nextDouble() < chance;
    }

    public boolean shouldGlanceHarmlessTabDuringPause(HumanizationProfile profile)
    {
        return core.shouldGlanceHarmlessTabDuringPause(toShared(profile));
    }

    public InterfaceTab pickHarmlessGlanceTab()
    {
        return core.pickHarmlessGlanceTab();
    }

    public int rollThrallRecastDriftTicks(HumanizationProfile profile)
    {
        return core.rollCooldownRecastDriftTicks(toShared(profile));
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
        return core.shouldDriftOffCanvasDuringWait(toShared(profile));
    }

    public boolean shouldAnticipatoryHover(HumanizationProfile profile)
    {
        return core.shouldAnticipatoryHover(toShared(profile));
    }

    public boolean shouldReturnToHomeTab(HumanizationProfile profile)
    {
        return core.shouldReturnToHomeTab(toShared(profile));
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
        return core.shouldUseMiddleMouseCameraDrag(toShared(profile));
    }

    public int sampleCameraDragDeltaX(HumanizationProfile profile)
    {
        return core.sampleCameraDragDeltaX(toShared(profile));
    }

    public int sampleCameraDragDeltaY(HumanizationProfile profile, int currentPitch)
    {
        return core.sampleCameraDragDeltaY(toShared(profile), currentPitch);
    }

    public int sampleCameraYawHoldMs(HumanizationProfile profile)
    {
        return core.sampleCameraYawHoldMs(toShared(profile));
    }

    public int sampleCameraPitchHoldMs(HumanizationProfile profile, int currentPitch)
    {
        return core.sampleCameraPitchHoldMs(toShared(profile), currentPitch);
    }

    public int rollMidFightCameraIntervalTicks(HumanizationProfile profile)
    {
        return core.rollMidFightCameraIntervalTicks(toShared(profile));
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
        return core.sampleMidFightCameraYawHoldMs(toShared(profile));
    }

    public int sampleMidFightCameraPitchHoldMs(HumanizationProfile profile, int currentPitch)
    {
        return core.sampleMidFightCameraPitchHoldMs(toShared(profile), currentPitch);
    }

    public int sampleMidFightCameraDragDeltaX(HumanizationProfile profile)
    {
        return core.sampleMidFightCameraDragDeltaX(toShared(profile));
    }

    public int sampleMidFightCameraDragDeltaY(HumanizationProfile profile, int currentPitch)
    {
        return core.sampleMidFightCameraDragDeltaY(toShared(profile), currentPitch);
    }

    public boolean shouldTieBreakLootCandidate(HumanizationProfile profile)
    {
        return profile != null && profile != HumanizationProfile.OFF && core.getRandom().nextDouble() < 0.25;
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    public static Map<Integer, Point> buildDefaultInventorySlotCenters(Rectangle invBounds)
    {
        return HelperHumanizer.buildDefaultInventorySlotCenters(invBounds);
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
            double dist = HelperHumanizer.distanceBetween(cursorPos, HelperHumanizer.resolveSlotCenter(candidate.getSlot(), slotCenters));
            if (dist < bestDist)
            {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    private static double centerX(Rectangle r)
    {
        return r != null ? r.getCenterX() : 0.0;
    }

    private static double centerY(Rectangle r)
    {
        return r != null ? r.getCenterY() : 0.0;
    }
}
