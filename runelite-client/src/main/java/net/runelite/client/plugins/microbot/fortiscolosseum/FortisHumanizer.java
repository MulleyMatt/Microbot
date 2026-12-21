package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Getter;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;

import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable Fortis Colosseum humanization wrapper over {@link HelperHumanizer}.
 * Provides upward-safe fuzzy HP/Prayer thresholds and log-normal reaction delay samplers
 * routed through {@link HelperMicroAssistDispatcher} without hijacking the real mouse cursor.
 */
public final class FortisHumanizer
{
    @Getter
    private final HelperHumanizer core;

    private Integer cachedEatHp;
    private int cachedEatBase = -1;
    private int cachedEatMaxCap = -1;
    private HelperHumanizationProfile cachedEatProfile;

    private Integer cachedPrayerThreshold;
    private int cachedPrayerBase = -1;
    private int cachedPrayerMaxCap = -1;
    private HelperHumanizationProfile cachedPrayerProfile;

    public FortisHumanizer()
    {
        this.core = new HelperHumanizer();
    }

    public FortisHumanizer(Random random, LongSupplier clockMillis)
    {
        this.core = new HelperHumanizer(random, clockMillis);
    }

    public boolean ensurePersonalityForAccount(String accountName)
    {
        return core.ensurePersonalityForAccount(accountName);
    }

    public void onRunStart(HelperHumanizationProfile profile)
    {
        core.onSessionStart();
        if (profile == null || !profile.isEnabled())
        {
            core.resetAttentionForOff();
            core.resetPeriodPerformanceForOff();
        }
        else
        {
            core.rollPeriodPerformanceFactor(profile);
        }
        invalidateThresholdCache();
    }

    public void onWaveCompleted()
    {
        core.recordCompletedCycle();
        invalidateThresholdCache();
    }

    public void onActivityTick(int totalTicks, HelperHumanizationProfile profile)
    {
        core.onActivityTick(totalTicks, profile);
    }

    public synchronized void resetSession()
    {
        core.resetSession();
        invalidateThresholdCache();
    }

    public double getCombinedSpeedMultiplier(HelperHumanizationProfile profile)
    {
        return core.getCombinedSpeedMultiplier(profile);
    }

    public synchronized void invalidateThresholdCache()
    {
        invalidateEatThreshold();
        invalidatePrayerThreshold();
    }

    public synchronized void invalidateEatThreshold()
    {
        cachedEatHp = null;
    }

    public synchronized void invalidatePrayerThreshold()
    {
        cachedPrayerThreshold = null;
    }

    /**
     * Returns an upward-safe fuzzy HP eat threshold in {@code [clampedBase, upperCap]}.
     * Never delays eating below the player's configured safety floor.
     */
    public synchronized int getEffectiveEatHp(
            int baseHp,
            int maxHp,
            HelperHumanizationProfile profile,
            boolean fuzzEnabled)
    {
        int upperCap = maxHp > 1 ? Math.max(1, maxHp - 1) : 99;
        int clampedBase = HelperHumanizer.clampInt(baseHp, 1, upperCap);
        if (profile == null || !profile.isEnabled() || !fuzzEnabled)
        {
            return clampedBase;
        }
        if (cachedEatHp != null
                && cachedEatBase == clampedBase
                && cachedEatMaxCap == upperCap
                && cachedEatProfile == profile)
        {
            return cachedEatHp;
        }
        int spread = core.spreadForProfile(profile, 2, 4, 6);
        int offset = Math.abs(core.symmetricOffset(spread));
        int effective = HelperHumanizer.clampInt(clampedBase + offset, clampedBase, upperCap);
        cachedEatHp = effective;
        cachedEatBase = clampedBase;
        cachedEatMaxCap = upperCap;
        cachedEatProfile = profile;
        return effective;
    }

    /**
     * Returns an upward-safe fuzzy prayer restore threshold in {@code [clampedBase, upperCap]}.
     * Never delays restoring prayer below the player's configured safety floor.
     */
    public synchronized int getEffectivePrayerThreshold(
            int basePrayer,
            int maxPrayer,
            HelperHumanizationProfile profile,
            boolean fuzzEnabled)
    {
        int upperCap = maxPrayer > 1 ? Math.max(1, maxPrayer - 1) : 99;
        int clampedBase = HelperHumanizer.clampInt(basePrayer, 1, upperCap);
        if (profile == null || !profile.isEnabled() || !fuzzEnabled)
        {
            return clampedBase;
        }
        if (cachedPrayerThreshold != null
                && cachedPrayerBase == clampedBase
                && cachedPrayerMaxCap == upperCap
                && cachedPrayerProfile == profile)
        {
            return cachedPrayerThreshold;
        }
        int spread = core.spreadForProfile(profile, 2, 4, 6);
        int offset = Math.abs(core.symmetricOffset(spread));
        int effective = HelperHumanizer.clampInt(clampedBase + offset, clampedBase, upperCap);
        cachedPrayerThreshold = effective;
        cachedPrayerBase = clampedBase;
        cachedPrayerMaxCap = upperCap;
        cachedPrayerProfile = profile;
        return effective;
    }

    public int sampleOverheadDelayMs(HelperHumanizationProfile profile, int maxSafeDelayMs)
    {
        return HelperMicroAssistDispatcher.sampleOverheadDelayMs(core, profile, maxSafeDelayMs);
    }

    public int sampleOffensiveDelayMs(HelperHumanizationProfile profile)
    {
        return HelperMicroAssistDispatcher.sampleOffensiveDelayMs(core, profile);
    }

    public int sampleConsumableDelayMs(HelperHumanizationProfile profile, boolean critical)
    {
        return HelperMicroAssistDispatcher.sampleConsumableDelayMs(core, profile, critical);
    }

    public int sampleThrallDelayMs(HelperHumanizationProfile profile)
    {
        return HelperMicroAssistDispatcher.sampleUtilityDelayMs(core, profile);
    }

    public int samplePostWaveDisableStaggerMs(HelperHumanizationProfile profile, int index)
    {
        if (index <= 0)
        {
            return sampleOffensiveDelayMs(profile);
        }
        return HelperMicroAssistDispatcher.sampleGearItemStaggerMs(core, profile, index);
    }
}
