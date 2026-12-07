package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import lombok.Value;
import net.runelite.api.Item;
import net.runelite.api.Point;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Pure, unit-testable humanization engine for Vardorvis fight automation.
 * Produces correlated attention/fatigue curves, log-normal reaction timings,
 * account-seeded habits, fuzzy thresholds, natural inventory ordering,
 * safe-gated imperfections, and between-kill pacing.
 */
public final class VardorvisHumanizer
{
    public static final int SAFE_PITCH_MIN = 260;
    public static final int SAFE_PITCH_MAX = 380;

    private static final double SESSION_FATIGUE_HOURLY_SLOWDOWN = 0.04;
    private static final double SESSION_FATIGUE_MAX_EXTRA = 0.30;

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

    @Value
    public static class AccountPersonality
    {
        InterfaceTab preferredHomeTab;
        ArenaSide preferredArenaSide;
        InventoryOrderStyle foodOrderStyle;
        SporeOrderStyle sporeOrderStyle;
        double reactionBias;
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
    private final Random random;
    private final LongSupplier clockMillis;

    @Getter
    private AccountPersonality personality;
    @Getter
    private ArenaSide currentArenaSide;
    @Getter
    private FuzzyThresholds activeThresholds;

    private long sessionStartMillis = 0L;
    @Getter
    private double attentionMultiplier = 1.0;
    private int lastAttentionTick = -100;
    private int nextCameraNudgeKillTarget = -1;
    private int tripRestockMinFood = -1;
    private String seededAccountKey = null;

    public VardorvisHumanizer()
    {
        this(new Random(), System::currentTimeMillis);
    }

    public VardorvisHumanizer(Random random, LongSupplier clockMillis)
    {
        this.random = random != null ? random : new Random();
        this.clockMillis = clockMillis != null ? clockMillis : System::currentTimeMillis;
        this.personality = derivePersonality(null);
        this.currentArenaSide = this.personality.getPreferredArenaSide();
    }

    public void resetSession()
    {
        sessionStartMillis = 0L;
        attentionMultiplier = 1.0;
        lastAttentionTick = -100;
        nextCameraNudgeKillTarget = -1;
        tripRestockMinFood = -1;
        activeThresholds = null;
    }

    public void ensurePersonalityForAccount(String accountName)
    {
        String normalized = accountName == null ? "" : accountName.trim().toLowerCase(Locale.ROOT);
        if (seededAccountKey == null || (!normalized.isEmpty() && !normalized.equals(seededAccountKey)))
        {
            seededAccountKey = normalized.isEmpty() ? "__session__" : normalized;
            this.personality = derivePersonality(normalized.isEmpty() ? null : normalized);
            this.currentArenaSide = this.personality.getPreferredArenaSide();
        }
    }

    /**
     * Derives stable per-account habits deterministically from the account display name.
     */
    public AccountPersonality derivePersonality(String accountName)
    {
        long seed;
        if (accountName == null || accountName.trim().isEmpty())
        {
            seed = random.nextLong();
        }
        else
        {
            byte[] bytes = accountName.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
            long h = 0x9E3779B97F4A7C15L;
            for (byte b : bytes)
            {
                h ^= (b & 0xFFL);
                h *= 0xBF58476D1CE4E5B9L;
                h ^= (h >>> 31);
            }
            seed = h;
        }
        Random r = new Random(seed);
        InterfaceTab homeTab = r.nextDouble() < 0.65 ? InterfaceTab.INVENTORY : InterfaceTab.PRAYER;
        ArenaSide[] sides = ArenaSide.values();
        ArenaSide side = sides[r.nextInt(sides.length)];
        InventoryOrderStyle[] invStyles = InventoryOrderStyle.values();
        InventoryOrderStyle invStyle = invStyles[r.nextInt(invStyles.length)];
        SporeOrderStyle sporeStyle = r.nextDouble() < 0.72 ? SporeOrderStyle.NEAREST_CURSOR : SporeOrderStyle.TOP_TO_BOTTOM;
        double bias = 0.92 + r.nextDouble() * 0.16; // 0.92..1.08
        return new AccountPersonality(homeTab, side, invStyle, sporeStyle, bias);
    }

    public void onSessionStart()
    {
        if (sessionStartMillis == 0L)
        {
            sessionStartMillis = clockMillis.getAsLong();
        }
    }

    public void onKillStart(VardorvisConfig config)
    {
        onSessionStart();
        stepAttentionWave(config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED);
        rollKillThresholds(config);
    }

    public void onFightTick(int totalTicks, VardorvisConfig config)
    {
        onSessionStart();
        if (totalTicks - lastAttentionTick >= 30)
        {
            lastAttentionTick = totalTicks;
            stepAttentionWave(config != null ? config.humanizationProfile() : HumanizationProfile.BALANCED);
        }
    }

    /**
     * Ornstein-Uhlenbeck mean-reverting attention wave so focus drifts smoothly over minutes.
     */
    public double stepAttentionWave(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            attentionMultiplier = 1.0;
            return 1.0;
        }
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
        double next = attentionMultiplier + 0.25 * (1.0 - attentionMultiplier) + random.nextGaussian() * 0.06;
        attentionMultiplier = clamp(next, minBound, maxBound);
        return attentionMultiplier;
    }

    public double getFatigueMultiplier(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF || sessionStartMillis <= 0L)
        {
            return 1.0;
        }
        long elapsedMs = Math.max(0L, clockMillis.getAsLong() - sessionStartMillis);
        double elapsedMinutes = elapsedMs / 60_000.0;
        double baseExtra = Math.min(SESSION_FATIGUE_MAX_EXTRA, (elapsedMinutes / 60.0) * SESSION_FATIGUE_HOURLY_SLOWDOWN);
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

    public double getCombinedSpeedMultiplier(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 1.0;
        }
        double bias = personality != null ? personality.getReactionBias() : 1.0;
        double raw = bias * attentionMultiplier * getFatigueMultiplier(profile);
        switch (profile)
        {
            case FAST:
                return clamp(raw, 0.90, 1.20);
            case CAREFUL:
                return clamp(raw, 0.85, 1.42);
            case BALANCED:
            default:
                return clamp(raw, 0.86, 1.30);
        }
    }

    // =========================================================================
    // Technique 2: Log-Normal Intra-Tick Reaction Curves & Strangle Timings
    // =========================================================================

    public int sampleLogNormalMs(int minMs, int maxMs, double scale)
    {
        if (maxMs <= 0 || maxMs <= minMs)
        {
            return Math.max(0, minMs);
        }
        int effectiveMin = Math.max(0, minMs);
        double median = effectiveMin + (maxMs - effectiveMin) * 0.36;
        double effectiveMedian = Math.max(1.0, median * Math.max(0.5, scale));
        double sigma = 0.28;
        double sample = Math.exp(Math.log(effectiveMedian) + sigma * random.nextGaussian());
        return (int) Math.round(clamp(sample, effectiveMin, maxMs));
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
        int raw;
        switch (profile)
        {
            case FAST:
                raw = sampleLogNormalMs(120, 260, scale);
                break;
            case CAREFUL:
                raw = sampleLogNormalMs(240, 460, scale);
                break;
            case BALANCED:
            default:
                raw = sampleLogNormalMs(180, 380, scale);
                break;
        }
        return Math.min(480, raw);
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
        int raw;
        switch (profile)
        {
            case FAST:
                raw = sampleLogNormalMs(60, 140, scale);
                break;
            case CAREFUL:
                raw = sampleLogNormalMs(125, 260, scale);
                break;
            case BALANCED:
            default:
                raw = sampleLogNormalMs(95, 210, scale);
                break;
        }
        return urgentImmediateHazard ? Math.min(260, raw) : Math.min(340, raw);
    }

    public int sampleCombatActionDelayMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double scale = getCombinedSpeedMultiplier(profile);
        int raw;
        switch (profile)
        {
            case FAST:
                raw = sampleLogNormalMs(80, 180, scale);
                break;
            case CAREFUL:
                raw = sampleLogNormalMs(180, 360, scale);
                break;
            case BALANCED:
            default:
                raw = sampleLogNormalMs(130, 280, scale);
                break;
        }
        return Math.min(420, raw);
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

    // =========================================================================
    // Technique 1 & 2: Spore Ordering & Walk Tile Polygon Jitter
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

        // Greedy nearest-neighbor traversal starting from current cursor position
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

        double cx = bounds.getCenterX();
        double cy = bounds.getCenterY();
        double sigmaX = Math.max(1.5, (bounds.width * 0.5) * sigmaScale);
        double sigmaY = Math.max(1.5, (bounds.height * 0.5) * sigmaScale);

        for (int attempt = 0; attempt < 6; attempt++)
        {
            int px = (int) Math.round(cx + random.nextGaussian() * sigmaX);
            int py = (int) Math.round(cy + random.nextGaussian() * sigmaY);
            if (tilePoly.contains(px, py)
                    && (viewportBounds == null || viewportBounds.contains(px, py)))
            {
                return new Point(px, py);
            }
        }
        return centerFallback;
    }

    /**
     * Samples a point strictly inside {@code shape} (such as an NPC's convex hull) using
     * Gaussian spread around the polygon centroid, avoiding empty corner areas of its bounding box.
     */
    public Point samplePointInShape(Shape shape, Rectangle viewportBounds, HumanizationProfile profile)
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

        double baseSigmaX = Math.max(1.5, bounds.width * 0.16);
        double baseSigmaY = Math.max(1.5, bounds.height * 0.16);

        for (int attempt = 0; attempt < 12; attempt++)
        {
            double shrink = attempt < 6 ? 1.0 : (attempt < 9 ? 0.6 : 0.3);
            int px = (int) Math.round(cx + random.nextGaussian() * baseSigmaX * shrink);
            int py = (int) Math.round(cy + random.nextGaussian() * baseSigmaY * shrink);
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
        double sigmaX = Math.max(1.0, bounds.width * 0.18);
        double sigmaY = Math.max(1.0, bounds.height * 0.18);
        int px = clampInt((int) Math.round(cx + random.nextGaussian() * sigmaX),
                bounds.x, bounds.x + Math.max(0, bounds.width - 1));
        int py = clampInt((int) Math.round(cy + random.nextGaussian() * sigmaY),
                bounds.y, bounds.y + Math.max(0, bounds.height - 1));
        return new Point(px, py);
    }

    public int samplePostTabSettleMs(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        return sampleLogNormalMs(22, 95, getCombinedSpeedMultiplier(profile));
    }

    public boolean shouldDoubleClickDodge(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.18;
                break;
            case CAREFUL:
                chance = 0.16;
                break;
            case BALANCED:
            default:
                chance = 0.22;
                break;
        }
        return random.nextDouble() < chance;
    }

    public boolean shouldDoubleClickAttack(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return false;
        }
        double chance;
        switch (profile)
        {
            case FAST:
            case CAREFUL:
                chance = 0.12;
                break;
            case BALANCED:
            default:
                chance = 0.15;
                break;
        }
        return random.nextDouble() < chance;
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
    // Technique 3: Zero-Risk & Safe-Gated Imperfections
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
        return random.nextDouble() < chance;
    }

    public int rollPostKillPrayerDisableDelayTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        switch (profile)
        {
            case FAST:
                return 1 + random.nextInt(3); // 1..3
            case CAREFUL:
                return 2 + random.nextInt(5); // 2..6
            case BALANCED:
            default:
                return 1 + random.nextInt(5); // 1..5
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

    /**
     * Selects a matching food slot using the account's natural inventory click style
     * while preserving tier priority (preferred food ID first, then fallback priority list).
     */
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

    /**
     * Selects a potion slot, strongly favoring lowest-dose potions while occasionally picking
     * a cursor-adjacent higher dose or nearest tie-breaker.
     */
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

        // 12% chance on Balanced/Careful to sip an adjacent dose if cursor is already hovering nearby (< 60px)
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
                // Fall through to column-first when cursor is unknown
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
    // Technique 5 & 6: Between-Kill Pacing, Hover & Camera Cadence
    // =========================================================================

    public int rollPostKillLootWaitTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 2;
        }
        switch (profile)
        {
            case FAST:
                return 2 + random.nextInt(3); // 2..4
            case CAREFUL:
                return 3 + random.nextInt(5); // 3..7
            case BALANCED:
            default:
                return 2 + random.nextInt(5); // 2..6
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
                return 2 + random.nextInt(2); // 2..3
            case CAREFUL:
            case BALANCED:
            default:
                return 2 + random.nextInt(3); // 2..4
        }
    }

    public int rollBetweenKillIdlePauseTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        double longChance;
        int longMin;
        int longMax;
        double shortChance;
        int shortMin;
        int shortMax;
        switch (profile)
        {
            case FAST:
                longChance = 0.05;
                longMin = 15;
                longMax = 30;
                shortChance = 0.20;
                shortMin = 2;
                shortMax = 5;
                break;
            case CAREFUL:
                longChance = 0.12;
                longMin = 30;
                longMax = 100;
                shortChance = 0.55;
                shortMin = 3;
                shortMax = 12;
                break;
            case BALANCED:
            default:
                longChance = 0.08;
                longMin = 25;
                longMax = 75;
                shortChance = 0.40;
                shortMin = 2;
                shortMax = 9;
                break;
        }
        double roll = random.nextDouble();
        if (roll < longChance)
        {
            return longMin + random.nextInt(longMax - longMin + 1);
        }
        if (roll < longChance + shortChance)
        {
            return shortMin + random.nextInt(shortMax - shortMin + 1);
        }
        return 0;
    }

    public BetweenKillPrepOrder rollBetweenKillPrepOrder(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return BetweenKillPrepOrder.LOOT_FIRST;
        }
        double r = random.nextDouble();
        if (r < 0.45)
        {
            return BetweenKillPrepOrder.LOOT_FIRST;
        }
        if (r < 0.70)
        {
            return BetweenKillPrepOrder.HEAL_BEFORE_LOOT;
        }
        if (r < 0.90)
        {
            return BetweenKillPrepOrder.PRAYER_BEFORE_HEAL;
        }
        return BetweenKillPrepOrder.PREPOT_EARLY;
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
        double chance;
        switch (profile)
        {
            case FAST:
                chance = 0.45;
                break;
            case CAREFUL:
                chance = 0.60;
                break;
            case BALANCED:
            default:
                chance = 0.55;
                break;
        }
        return random.nextDouble() < chance;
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
        switch (profile)
        {
            case FAST:
                return random.nextInt(5); // 0..4
            case CAREFUL:
                return random.nextDouble() < 0.20
                        ? 18 + random.nextInt(18) // 18..35
                        : 2 + random.nextInt(16); // 2..17
            case BALANCED:
            default:
                return random.nextDouble() < 0.15
                        ? 12 + random.nextInt(14) // 12..25
                        : 1 + random.nextInt(11); // 1..11
        }
    }

    public int rollSpecActivationDriftTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        switch (profile)
        {
            case FAST:
                return random.nextInt(4); // 0..3
            case CAREFUL:
                return 1 + random.nextInt(12); // 1..12
            case BALANCED:
            default:
                return random.nextInt(9); // 0..8
        }
    }

    public int rollDeathChargeDriftTicks(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        switch (profile)
        {
            case FAST:
                return random.nextInt(3); // 0..2
            case CAREFUL:
                return 1 + random.nextInt(8); // 1..8
            case BALANCED:
            default:
                return random.nextInt(6); // 0..5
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
        return random.nextDouble() < chance;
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
        return random.nextDouble() < chance;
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
                return 4 + random.nextInt(5); // 4..8
            case CAREFUL:
                return 2 + random.nextInt(4); // 2..5
            case BALANCED:
            default:
                return 2 + random.nextInt(5); // 2..6
        }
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
        return random.nextBoolean() ? magnitude : -magnitude;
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

    public int sampleCameraYawDeltaUnits(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            return 0;
        }
        int magnitude = 35 + random.nextInt(91); // 35..125 legacy units (~6..22 degrees)
        return random.nextBoolean() ? magnitude : -magnitude;
    }

    public int sampleCameraPitchDeltaUnits(HumanizationProfile profile, int currentPitch)
    {
        if (profile == null || profile == HumanizationProfile.OFF || random.nextDouble() >= 0.40)
        {
            return 0;
        }
        int magnitude = 10 + random.nextInt(19); // 10..28 units
        int delta = random.nextBoolean() ? magnitude : -magnitude;
        int target = clampInt(currentPitch + delta, SAFE_PITCH_MIN, SAFE_PITCH_MAX);
        return target - currentPitch;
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
