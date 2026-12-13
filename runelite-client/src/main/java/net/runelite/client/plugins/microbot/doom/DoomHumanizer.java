package net.runelite.client.plugins.microbot.doom;

import lombok.Getter;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable Doom of Mokhaiotl humanization layer built on {@link HelperHumanizer}.
 * Provides log-normal reaction curves scaled by delve orb urgency, multi-item gear switch
 * stagger, and guaranteed non-repeating anisotropic click scatter inside target widgets.
 */
public final class DoomHumanizer
{
    private static final int RECENT_CLICK_HISTORY_LIMIT = 4;

    @Getter
    private final HelperHumanizer core;

    private final Map<String, Deque<Point>> recentClicksByTarget = new HashMap<>();
    private Point lastGlobalClickPoint;

    public DoomHumanizer()
    {
        this.core = new HelperHumanizer();
    }

    public DoomHumanizer(Random random, LongSupplier clockMillis)
    {
        this.core = new HelperHumanizer(random, clockMillis);
    }

    public boolean ensurePersonalityForAccount(String accountName)
    {
        return core.ensurePersonalityForAccount(accountName);
    }

    public void onDelveStart(HelperHumanizationProfile profile)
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
    }

    public void onDelveCompleted()
    {
        core.recordCompletedCycle();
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
    }

    // =========================================================================
    // Log-Normal Reaction Timing Curves
    // =========================================================================

    public int sampleOverheadPrayerDelayMs(
            HelperHumanizationProfile profile,
            int frontOrbRemainingCycles,
            boolean usingTabAndMouse)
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
                baseMin = 35;
                baseMax = 100;
                break;
            case CAREFUL:
                baseMin = 85;
                baseMax = 215;
                break;
            case BALANCED:
            default:
                baseMin = 55;
                baseMax = 155;
                break;
        }

        double scale = core.getCombinedSpeedMultiplier(profile);
        if (frontOrbRemainingCycles > 0)
        {
            int reserveMs = usingTabAndMouse ? 570 : 420;
            int maxSafeMs;
            if (frontOrbRemainingCycles <= 24)
            {
                maxSafeMs = usingTabAndMouse ? 25 : 35;
            }
            else if (frontOrbRemainingCycles <= 35)
            {
                maxSafeMs = usingTabAndMouse ? 45 : 65;
            }
            else
            {
                maxSafeMs = Math.max(65, frontOrbRemainingCycles * 20 - reserveMs);
            }

            int effectiveMax = Math.min(baseMax, maxSafeMs);
            int effectiveMin = Math.min(baseMin, Math.max(10, effectiveMax / 3));
            return core.sampleLogNormalMs(effectiveMin, effectiveMax, scale);
        }

        return core.sampleLogNormalMs(baseMin, baseMax, scale);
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
                baseMin = 65;
                baseMax = 160;
                break;
            case CAREFUL:
                baseMin = 145;
                baseMax = 340;
                break;
            case BALANCED:
            default:
                baseMin = 100;
                baseMax = 245;
                break;
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int samplePostKillPrayerDisableDelayMs(HelperHumanizationProfile profile, int staggerIndex)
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
                baseMin = 140;
                baseMax = 360;
                break;
            case CAREFUL:
                baseMin = 350;
                baseMax = 880;
                break;
            case BALANCED:
            default:
                baseMin = 220;
                baseMax = 580;
                break;
        }
        double scale = core.getCombinedSpeedMultiplier(profile);
        int delay = core.sampleLogNormalMs(baseMin, baseMax, scale);
        for (int i = 0; i < Math.max(0, staggerIndex); i++)
        {
            delay += sampleInterPrayerGapMs(profile, scale);
        }
        return delay;
    }

    private int sampleInterPrayerGapMs(HelperHumanizationProfile profile, double scale)
    {
        switch (profile)
        {
            case FAST:
                return core.sampleLogNormalMs(35, 85, scale);
            case CAREFUL:
                return core.sampleLogNormalMs(85, 185, scale);
            case BALANCED:
            default:
                return core.sampleLogNormalMs(55, 130, scale);
        }
    }

    public int sampleGearSwitchDelayMs(
            HelperHumanizationProfile profile,
            boolean urgent,
            boolean usingTabAndMouse)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        if (urgent)
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 25;
                    baseMax = 80;
                    break;
                case CAREFUL:
                    baseMin = 75;
                    baseMax = 185;
                    break;
                case BALANCED:
                default:
                    baseMin = 45;
                    baseMax = 125;
                    break;
            }
            if (usingTabAndMouse)
            {
                baseMax = Math.max(baseMin + 15, baseMax - 20);
            }
        }
        else
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 50;
                    baseMax = 135;
                    break;
                case CAREFUL:
                    baseMin = 120;
                    baseMax = 310;
                    break;
                case BALANCED:
                default:
                    baseMin = 80;
                    baseMax = 210;
                    break;
            }
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int sampleGearInterItemDelayMs(HelperHumanizationProfile profile, boolean usingTabAndMouse)
    {
        if (profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        if (usingTabAndMouse)
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 5;
                    baseMax = 25;
                    break;
                case CAREFUL:
                    baseMin = 30;
                    baseMax = 95;
                    break;
                case BALANCED:
                default:
                    baseMin = 12;
                    baseMax = 50;
                    break;
            }
        }
        else
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 5;
                    baseMax = 35;
                    break;
                case CAREFUL:
                    baseMin = 45;
                    baseMax = 140;
                    break;
                case BALANCED:
                default:
                    baseMin = 18;
                    baseMax = 75;
                    break;
            }
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
    }

    public int sampleSpecOrbDelayMs(HelperHumanizationProfile profile)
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
                baseMin = 20;
                baseMax = 55;
                break;
            case CAREFUL:
                baseMin = 45;
                baseMax = 115;
                break;
            case BALANCED:
            default:
                baseMin = 30;
                baseMax = 80;
                break;
        }
        return core.sampleLogNormalMs(baseMin, baseMax, core.getCombinedSpeedMultiplier(profile));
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

        double minSepPx;
        switch (profile)
        {
            case FAST:
                minSepPx = 3.0;
                break;
            case CAREFUL:
                minSepPx = 4.0;
                break;
            case BALANCED:
            default:
                minSepPx = 3.5;
                break;
        }
        minSepPx = Math.min(minSepPx, Math.min(insetRect.width, insetRect.height) * 0.35);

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

    // =========================================================================
    // Hidden-Tab Widget Bounds Estimation Helpers
    // =========================================================================

    public static Rectangle estimatePrayerSlotBounds(Rs2PrayerEnum prayer, Rectangle sidePanelBounds)
    {
        if (prayer == null)
        {
            return null;
        }
        int gridIdx = prayerGridIndex(prayer);
        int col = gridIdx % 5;
        int row = gridIdx / 5;

        int panelX = (sidePanelBounds != null && sidePanelBounds.width >= 140) ? sidePanelBounds.x : 552;
        int panelY = (sidePanelBounds != null && sidePanelBounds.height >= 200) ? sidePanelBounds.y : 210;
        int panelW = (sidePanelBounds != null && sidePanelBounds.width >= 140) ? sidePanelBounds.width : 190;
        int panelH = (sidePanelBounds != null && sidePanelBounds.height >= 200) ? sidePanelBounds.height : 252;

        int cellW = Math.max(24, panelW / 5);
        int cellH = Math.max(24, panelH / 6);
        int x = panelX + col * cellW + Math.max(1, (cellW - 28) / 2);
        int y = panelY + row * cellH + Math.max(1, (cellH - 28) / 2);
        return new Rectangle(Math.max(2, x), Math.max(2, y), Math.max(18, cellW - 4), Math.max(18, cellH - 4));
    }

    public static Rectangle estimateInventorySlotBounds(int slot, Rectangle sidePanelBounds)
    {
        int clampedSlot = HelperHumanizer.clampInt(slot, 0, 27);
        Map<Integer, Point> centers = HelperHumanizer.buildDefaultInventorySlotCenters(sidePanelBounds);
        Point center = HelperHumanizer.resolveSlotCenter(clampedSlot, centers);
        int x = Math.max(2, center.getX() - 16);
        int y = Math.max(2, center.getY() - 16);
        return new Rectangle(x, y, 32, 32);
    }

    private static int prayerGridIndex(Rs2PrayerEnum prayer)
    {
        switch (prayer)
        {
            case THICK_SKIN:
                return 0;
            case BURST_STRENGTH:
                return 1;
            case CLARITY_THOUGHT:
                return 2;
            case SHARP_EYE:
                return 3;
            case MYSTIC_WILL:
                return 4;
            case ROCK_SKIN:
                return 5;
            case SUPERHUMAN_STRENGTH:
                return 6;
            case IMPROVED_REFLEXES:
                return 7;
            case RAPID_RESTORE:
                return 8;
            case RAPID_HEAL:
                return 9;
            case PROTECT_ITEM:
                return 10;
            case HAWK_EYE:
                return 11;
            case MYSTIC_LORE:
                return 12;
            case STEEL_SKIN:
                return 13;
            case ULTIMATE_STRENGTH:
                return 14;
            case INCREDIBLE_REFLEXES:
                return 15;
            case PROTECT_MAGIC:
                return 16;
            case PROTECT_RANGE:
                return 17;
            case PROTECT_MELEE:
                return 18;
            case EAGLE_EYE:
            case DEAD_EYE:
                return 19;
            case MYSTIC_MIGHT:
            case MYSTIC_VIGOUR:
                return 20;
            case RETRIBUTION:
                return 21;
            case REDEMPTION:
                return 22;
            case SMITE:
                return 23;
            case PRESERVE:
                return 24;
            case CHIVALRY:
                return 25;
            case PIETY:
                return 26;
            case RIGOUR:
                return 27;
            case AUGURY:
                return 28;
            default:
                return 17;
        }
    }
}
