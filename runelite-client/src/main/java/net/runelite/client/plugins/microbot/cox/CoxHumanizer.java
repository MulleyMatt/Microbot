package net.runelite.client.plugins.microbot.cox;

import lombok.Getter;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;

import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable Chambers of Xeric humanization layer built on {@link HelperHumanizer}.
 * Provides log-normal reaction curves for overhead prayers (tightened for Olm Prayer Spheres),
 * offensive prayers, staggered multi-item gear switches, fuzzy consumable thresholds, and
 * non-repeating anisotropic click scatter inside target widget bounds.
 */
public final class CoxHumanizer
{
    private static final int RECENT_CLICK_HISTORY_LIMIT = 4;

    @Getter
    private final HelperHumanizer core;

    private final Map<String, Deque<Point>> recentClicksByTarget = new HashMap<>();
    private Point lastGlobalClickPoint;

    private Integer cachedEatHpPercent;
    private int cachedEatHpBase = -1;
    private Integer cachedPrayerPoints;
    private int cachedPrayerBase = -1;
    private Integer cachedStaminaEnergy;
    private int cachedStaminaBase = -1;
    private HelperHumanizationProfile cachedThresholdProfile;

    public CoxHumanizer()
    {
        this.core = new HelperHumanizer();
    }

    public CoxHumanizer(Random random, LongSupplier clockMillis)
    {
        this.core = new HelperHumanizer(random, clockMillis);
    }

    public boolean ensurePersonalityForAccount(String accountName)
    {
        return core.ensurePersonalityForAccount(accountName);
    }

    public void onRaidStart(HelperHumanizationProfile profile)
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

    public void onRoomCompleted()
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
        recentClicksByTarget.clear();
        lastGlobalClickPoint = null;
        invalidateThresholdCache();
    }

    public synchronized void invalidateThresholdCache()
    {
        cachedEatHpPercent = null;
        cachedPrayerPoints = null;
        cachedStaminaEnergy = null;
    }

    // =========================================================================
    // Log-Normal Reaction Timing Curves
    // =========================================================================

    public int sampleOverheadPrayerDelayMs(
            HelperHumanizationProfile profile,
            boolean urgentSphereOrLowCycles)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = urgentSphereOrLowCycles ? 20 : 25;
                baseMax = urgentSphereOrLowCycles ? 65 : 95;
                break;
            case CAREFUL:
                baseMin = urgentSphereOrLowCycles ? 45 : 75;
                baseMax = urgentSphereOrLowCycles ? 130 : 200;
                break;
            case BALANCED:
            default:
                baseMin = urgentSphereOrLowCycles ? 30 : 45;
                baseMax = urgentSphereOrLowCycles ? 95 : 145;
                break;
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int sampleOffensivePrayerDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 55;
                baseMax = 140;
                break;
            case CAREFUL:
                baseMin = 120;
                baseMax = 290;
                break;
            case BALANCED:
            default:
                baseMin = 85;
                baseMax = 210;
                break;
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int sampleGearItemStaggerMs(HelperHumanizationProfile profile, int itemIndex)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        double scale = core.getCombinedSpeedMultiplier(profile);
        if (itemIndex <= 0)
        {
            switch (profile)
            {
                case FAST:
                    return core.sampleLogNormalMs(25, 75, scale);
                case CAREFUL:
                    return core.sampleLogNormalMs(70, 175, scale);
                case BALANCED:
                default:
                    return core.sampleLogNormalMs(40, 115, scale);
            }
        }
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(12, 42, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(35, 105, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(20, 68, scale);
        }
    }

    public int sampleConsumableDelayMs(HelperHumanizationProfile profile, boolean critical)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        if (critical)
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 20;
                    baseMax = 65;
                    break;
                case CAREFUL:
                    baseMin = 50;
                    baseMax = 135;
                    break;
                case BALANCED:
                default:
                    baseMin = 30;
                    baseMax = 95;
                    break;
            }
        }
        else
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 45;
                    baseMax = 120;
                    break;
                case CAREFUL:
                    baseMin = 100;
                    baseMax = 250;
                    break;
                case BALANCED:
                default:
                    baseMin = 70;
                    baseMax = 175;
                    break;
            }
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int sampleThrallDelayMs(HelperHumanizationProfile profile)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 80;
                baseMax = 210;
                break;
            case CAREFUL:
                baseMin = 180;
                baseMax = 450;
                break;
            case BALANCED:
            default:
                baseMin = 120;
                baseMax = 310;
                break;
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    // =========================================================================
    // Fuzzy Consumable Thresholds
    // =========================================================================

    public synchronized int getEffectiveEatHpPercent(
            int configuredPercent,
            HelperHumanizationProfile profile,
            boolean fuzzEnabled)
    {
        if (profile == null || !profile.isEnabled() || !fuzzEnabled)
        {
            return configuredPercent;
        }
        if (cachedEatHpPercent == null
                || cachedEatHpBase != configuredPercent
                || cachedThresholdProfile != profile)
        {
            cachedEatHpPercent = core.fuzzThreshold(configuredPercent, 2, 4, 6, 20, 95, profile);
            cachedEatHpBase = configuredPercent;
            cachedThresholdProfile = profile;
        }
        return cachedEatHpPercent;
    }

    public synchronized int getEffectivePrayerPoints(
            int configuredPoints,
            HelperHumanizationProfile profile,
            boolean fuzzEnabled)
    {
        if (profile == null || !profile.isEnabled() || !fuzzEnabled)
        {
            return configuredPoints;
        }
        if (cachedPrayerPoints == null
                || cachedPrayerBase != configuredPoints
                || cachedThresholdProfile != profile)
        {
            cachedPrayerPoints = core.fuzzThreshold(configuredPoints, 2, 4, 6, 5, 85, profile);
            cachedPrayerBase = configuredPoints;
            cachedThresholdProfile = profile;
        }
        return cachedPrayerPoints;
    }

    public synchronized int getEffectiveStaminaEnergy(
            int configuredEnergy,
            HelperHumanizationProfile profile,
            boolean fuzzEnabled)
    {
        if (profile == null || !profile.isEnabled() || !fuzzEnabled)
        {
            return configuredEnergy;
        }
        if (cachedStaminaEnergy == null
                || cachedStaminaBase != configuredEnergy
                || cachedThresholdProfile != profile)
        {
            cachedStaminaEnergy = core.fuzzThreshold(configuredEnergy, 3, 5, 8, 10, 90, profile);
            cachedStaminaBase = configuredEnergy;
            cachedThresholdProfile = profile;
        }
        return cachedStaminaEnergy;
    }

    // =========================================================================
    // Non-Repeating Anisotropic Click Scatter
    // =========================================================================

    public synchronized Point sampleScatteredClickPoint(
            Rectangle widgetBounds,
            String targetKey,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (widgetBounds == null || widgetBounds.width <= 0 || widgetBounds.height <= 0)
        {
            return null;
        }

        int insetX = Math.min(3, Math.max(0, (widgetBounds.width - 6) / 2));
        int insetY = Math.min(3, Math.max(0, (widgetBounds.height - 6) / 2));

        int rawX = widgetBounds.x + insetX;
        int rawY = widgetBounds.y + insetY;
        int rawW = Math.max(1, widgetBounds.width - insetX * 2);
        int rawH = Math.max(1, widgetBounds.height - insetY * 2);

        int safeX = Math.max(2, rawX);
        int safeY = Math.max(2, rawY);
        int safeW = Math.max(1, (rawX + rawW) - safeX);
        int safeH = Math.max(1, (rawY + rawH) - safeY);
        Rectangle insetRect = new Rectangle(safeX, safeY, safeW, safeH);

        if (profile == null || !profile.isEnabled())
        {
            int cx = HelperHumanizer.clampInt((int) Math.round(insetRect.getCenterX()),
                    insetRect.x, insetRect.x + Math.max(0, insetRect.width - 1));
            int cy = HelperHumanizer.clampInt((int) Math.round(insetRect.getCenterY()),
                    insetRect.y, insetRect.y + Math.max(0, insetRect.height - 1));
            return new Point(cx, cy);
        }

        String key = targetKey != null ? targetKey : "__default__";
        Deque<Point> history = recentClicksByTarget.computeIfAbsent(key, k -> new ArrayDeque<>());
        Point prevForTarget = history.peekLast();

        double minSepPx = Math.min(
                profile == HelperHumanizationProfile.CAREFUL ? 4.0 : 3.5,
                Math.min(insetRect.width, insetRect.height) * 0.35
        );

        Point chosen = null;
        boolean allowLargeSep = insetRect.width >= 4 && insetRect.height >= 4;

        for (int attempt = 0; attempt < 16; attempt++)
        {
            Point sampled = core.sampleGaussianPointInRect(insetRect, cursorPos, profile);
            if (sampled == null)
            {
                break;
            }
            int px = HelperHumanizer.clampInt(sampled.getX(), insetRect.x, insetRect.x + insetRect.width - 1);
            int py = HelperHumanizer.clampInt(sampled.getY(), insetRect.y, insetRect.y + insetRect.height - 1);
            Point candidate = new Point(px, py);

            if (candidate.equals(lastGlobalClickPoint) || history.contains(candidate))
            {
                continue;
            }
            if (allowLargeSep && prevForTarget != null
                    && HelperHumanizer.distanceBetween(candidate, prevForTarget) < minSepPx)
            {
                continue;
            }
            chosen = candidate;
            break;
        }

        if (chosen == null)
        {
            Random rng = core.getRandom();
            for (int attempt = 0; attempt < 12; attempt++)
            {
                int px = insetRect.x + rng.nextInt(insetRect.width);
                int py = insetRect.y + rng.nextInt(insetRect.height);
                Point candidate = new Point(px, py);
                if (!candidate.equals(lastGlobalClickPoint) && !candidate.equals(prevForTarget))
                {
                    chosen = candidate;
                    break;
                }
            }
        }

        if (chosen == null)
        {
            int px = insetRect.x + (insetRect.width > 1 ? core.getRandom().nextInt(insetRect.width) : 0);
            int py = insetRect.y + (insetRect.height > 1 ? core.getRandom().nextInt(insetRect.height) : 0);
            Point candidate = new Point(px, py);
            if (prevForTarget != null && candidate.equals(prevForTarget))
            {
                if (insetRect.width > 1)
                {
                    px = (px == insetRect.x) ? insetRect.x + insetRect.width - 1 : insetRect.x;
                }
                else if (insetRect.height > 1)
                {
                    py = (py == insetRect.y) ? insetRect.y + insetRect.height - 1 : insetRect.y;
                }
                candidate = new Point(px, py);
            }
            chosen = candidate;
        }

        if (history.size() >= RECENT_CLICK_HISTORY_LIMIT)
        {
            history.pollFirst();
        }
        history.addLast(chosen);
        lastGlobalClickPoint = chosen;
        return chosen;
    }

    public Rectangle sampleClickBounds(
            String targetKey,
            Rectangle widgetBounds,
            Point cursorPos,
            HelperHumanizationProfile profile,
            int canvasWidth,
            int canvasHeight)
    {
        Point pt = sampleScatteredClickPoint(widgetBounds, targetKey, cursorPos, profile);
        return toNonFallbackClickRect(pt, canvasWidth, canvasHeight);
    }

    public static Rectangle toNonFallbackClickRect(Point pt, int canvasWidth, int canvasHeight)
    {
        if (pt == null)
        {
            return new Rectangle(40, 40, 1, 1);
        }
        int x = canvasWidth > 5
                ? HelperHumanizer.clampInt(pt.getX(), 2, canvasWidth - 3)
                : Math.max(2, pt.getX());
        int y = canvasHeight > 5
                ? HelperHumanizer.clampInt(pt.getY(), 2, canvasHeight - 3)
                : Math.max(2, pt.getY());
        return new Rectangle(x, y, 1, 1);
    }
}
