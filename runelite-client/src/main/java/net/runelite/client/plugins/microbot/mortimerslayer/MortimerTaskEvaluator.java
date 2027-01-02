package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.BraceletRecommendation;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodAvailability;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodProfile;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerTaskCategory;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.OfferedTaskChoice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure, side-effect-free scoring engine for ranking Mortimer Slayer tasks across
 * Rush 50, Slayer XP/hr, Balanced XP & AFK, Most AFK, and Superior Hunting goals.
 */
public final class MortimerTaskEvaluator
{
    public static final int MILESTONE_CLUES = 15;
    public static final int MILESTONE_SUPERIORS = 25;
    public static final int MILESTONE_XP_BOOST = 40;
    public static final int MILESTONE_THIRD_CHOICE = 50;

    private static final double SLAUGHTER_KILL_MULTIPLIER = 1.33;
    private static final double EXPEDITIOUS_KILL_MULTIPLIER = 0.80;

    private MortimerTaskEvaluator()
    {
    }

    public static MortimerGoal resolveEffectiveGoal(MortimerGoal configuredGoal, int mortimerTasksCompleted)
    {
        if (configuredGoal == null || configuredGoal == MortimerGoal.AUTO_RUSH_50_THEN_XP)
        {
            return mortimerTasksCompleted < MILESTONE_THIRD_CHOICE
                    ? MortimerGoal.RUSH_50_TASKS
                    : MortimerGoal.SLAYER_XP_HR;
        }
        return configuredGoal;
    }

    public static List<MethodProfile> selectCompatibleProfiles(MortimerTask task, MethodAvailability availability)
    {
        MethodAvailability avail = availability != null ? availability : MethodAvailability.allEnabled();
        List<MethodProfile> profiles = task.getMethodProfiles();
        List<MethodProfile> compatible = new ArrayList<>();
        for (MethodProfile p : profiles)
        {
            if (isCompatible(p, avail))
            {
                compatible.add(p);
            }
        }
        if (!compatible.isEmpty())
        {
            return compatible;
        }
        // Fall back to the least-restricted profile (fewest unmet toggles, then highest XP/hr).
        MethodProfile fallback = profiles.get(0);
        int bestUnmet = countUnmetRequirements(fallback, avail);
        for (int i = 1; i < profiles.size(); i++)
        {
            MethodProfile candidate = profiles.get(i);
            int unmet = countUnmetRequirements(candidate, avail);
            if (unmet < bestUnmet || (unmet == bestUnmet && candidate.getBaseXpPerHour() > fallback.getBaseXpPerHour()))
            {
                fallback = candidate;
                bestUnmet = unmet;
            }
        }
        return Collections.singletonList(fallback);
    }

    private static boolean isCompatible(MethodProfile p, MethodAvailability avail)
    {
        if (p.isRequiresBarrage() && !avail.isUseBarrage())
        {
            return false;
        }
        if (p.isRequiresCannon() && !avail.isUseCannon())
        {
            return false;
        }
        if (p.isRequiresVenator() && !avail.isUseVenatorBow())
        {
            return false;
        }
        if (p.isRequiresWilderness() && !avail.isUseWildernessCave())
        {
            return false;
        }
        return true;
    }

    private static int countUnmetRequirements(MethodProfile p, MethodAvailability avail)
    {
        int unmet = 0;
        if (p.isRequiresBarrage() && !avail.isUseBarrage())
        {
            unmet++;
        }
        if (p.isRequiresCannon() && !avail.isUseCannon())
        {
            unmet++;
        }
        if (p.isRequiresVenator() && !avail.isUseVenatorBow())
        {
            unmet++;
        }
        if (p.isRequiresWilderness() && !avail.isUseWildernessCave())
        {
            unmet++;
        }
        return unmet;
    }

    public static EvaluatedTaskChoice evaluateTask(
            OfferedTaskChoice offered,
            MortimerGoal effectiveGoal,
            MethodAvailability availability)
    {
        MortimerTask task = offered.getTask();
        MortimerModifier modifier = offered.getModifier() != null ? offered.getModifier() : MortimerModifier.none();
        MethodAvailability avail = availability != null ? availability : MethodAvailability.allEnabled();
        MortimerGoal goal = effectiveGoal != null ? effectiveGoal : MortimerGoal.SLAYER_XP_HR;

        List<MethodProfile> compatible = selectCompatibleProfiles(task, avail);
        MethodProfile primary = pickPrimaryMethod(compatible, goal);
        MethodProfile mostAfkProfile = pickMostAfkMethod(compatible);
        MethodProfile altAfk = (mostAfkProfile != null && !mostAfkProfile.equals(primary)
                && mostAfkProfile.getAfkTier().getRank() > primary.getAfkTier().getRank())
                ? mostAfkProfile
                : null;

        int baseMin = offered.getDisplayedMin() > 0 ? offered.getDisplayedMin() : task.getBaseMinAmount();
        int baseMax = offered.getDisplayedMax() > 0 ? offered.getDisplayedMax() : task.getBaseMaxAmount();
        if (baseMax < baseMin)
        {
            baseMax = baseMin;
        }

        int effectiveMin = baseMin;
        int effectiveMax = baseMax;
        if (modifier.getType() == MortimerModifierType.QUANTITY)
        {
            effectiveMin = Math.max(5, baseMin + modifier.getSignedValue());
            effectiveMax = Math.max(effectiveMin, baseMax + modifier.getSignedValue());
        }

        double xpMult = 1.0;
        if (modifier.getType() == MortimerModifierType.XP_BOOST)
        {
            xpMult = Math.max(0.1, 1.0 + modifier.getSignedValue() / 100.0);
        }

        int effectiveXpPerHour = (int) Math.round(primary.getBaseXpPerHour() * xpMult);
        double avgKills = (effectiveMin + effectiveMax) / 2.0;

        BraceletRecommendation bracelet = resolveBracelet(task, primary, modifier, goal, avail);
        double killMultiplier = 1.0;
        if (avail.isUseBracelets())
        {
            if (bracelet == BraceletRecommendation.SLAUGHTER)
            {
                killMultiplier = SLAUGHTER_KILL_MULTIPLIER;
            }
            else if (bracelet == BraceletRecommendation.EXPEDITIOUS)
            {
                killMultiplier = EXPEDITIOUS_KILL_MULTIPLIER;
            }
        }

        double effectiveKills = Math.max(1.0, avgKills * killMultiplier);
        double killMinutes = (effectiveKills / Math.max(1, primary.getBaseKillsPerHour())) * 60.0;
        double estimatedMinutes = Math.max(1.5, primary.getOverheadMinutes() + killMinutes);
        int effectiveTotalXp = (int) Math.round(effectiveKills * task.getXpPerKill() * xpMult);

        double score = computeScore(task, primary, modifier, goal, effectiveXpPerHour, estimatedMinutes);
        String reason = buildReason(task, primary, modifier, goal, effectiveXpPerHour, estimatedMinutes);
        String bossTip = buildBossModifierTip(task, modifier);

        return EvaluatedTaskChoice.builder()
                .offered(offered)
                .rank(1)
                .score(score)
                .bestPick(false)
                .mostAfk(false)
                .primaryMethod(primary)
                .bestAfkMethod(altAfk)
                .effectiveMin(effectiveMin)
                .effectiveMax(effectiveMax)
                .effectiveXpPerHour(effectiveXpPerHour)
                .effectiveTotalXp(effectiveTotalXp)
                .estimatedMinutes(estimatedMinutes)
                .effectiveBracelet(bracelet)
                .reason(reason)
                .bossModifierTip(bossTip)
                .build();
    }

    public static List<EvaluatedTaskChoice> rankChoices(
            List<OfferedTaskChoice> choices,
            MortimerGoal effectiveGoal,
            MethodAvailability availability)
    {
        if (choices == null || choices.isEmpty())
        {
            return Collections.emptyList();
        }
        List<EvaluatedTaskChoice> evaluated = new ArrayList<>(choices.size());
        for (OfferedTaskChoice c : choices)
        {
            if (c != null && c.getTask() != null)
            {
                evaluated.add(evaluateTask(c, effectiveGoal, availability));
            }
        }
        if (evaluated.isEmpty())
        {
            return Collections.emptyList();
        }

        evaluated.sort(Comparator
                .comparingDouble(EvaluatedTaskChoice::getScore).reversed()
                .thenComparing(Comparator.comparingInt(EvaluatedTaskChoice::getEffectiveXpPerHour).reversed())
                .thenComparing(Comparator.comparingInt((EvaluatedTaskChoice e) -> e.getPrimaryMethod().getAfkTier().getRank()).reversed())
                .thenComparingDouble(EvaluatedTaskChoice::getEstimatedMinutes));

        int mostAfkIdx = 0;
        for (int i = 1; i < evaluated.size(); i++)
        {
            EvaluatedTaskChoice cand = evaluated.get(i);
            EvaluatedTaskChoice best = evaluated.get(mostAfkIdx);
            int candRank = cand.getBestAvailableAfkTier().getRank();
            int bestRank = best.getBestAvailableAfkTier().getRank();
            if (candRank > bestRank || (candRank == bestRank && cand.getEffectiveXpPerHour() > best.getEffectiveXpPerHour()))
            {
                mostAfkIdx = i;
            }
        }

        List<EvaluatedTaskChoice> ranked = new ArrayList<>(evaluated.size());
        for (int i = 0; i < evaluated.size(); i++)
        {
            EvaluatedTaskChoice e = evaluated.get(i);
            ranked.add(e.toBuilder()
                    .rank(i + 1)
                    .bestPick(i == 0)
                    .mostAfk(i == mostAfkIdx)
                    .build());
        }
        return ranked;
    }

    public static List<EvaluatedTaskChoice> evaluateAllTasksForReference(
            MortimerGoal effectiveGoal,
            MethodAvailability availability)
    {
        MortimerTask[] all = MortimerTask.values();
        List<OfferedTaskChoice> offered = new ArrayList<>(all.length);
        for (int i = 0; i < all.length; i++)
        {
            MortimerTask task = all[i];
            offered.add(OfferedTaskChoice.builder()
                    .slotIndex(i)
                    .task(task)
                    .modifier(MortimerModifier.none())
                    .displayedMin(task.getBaseMinAmount())
                    .displayedMax(task.getBaseMaxAmount())
                    .build());
        }
        return rankChoices(offered, effectiveGoal, availability);
    }

    public static double computeSuperiorUniqueChance(int slayerLevelReq)
    {
        double denom = 200.0 - (Math.pow(slayerLevelReq + 55.0, 2.0) / 125.0);
        return 1.0 / Math.max(10.0, denom);
    }

    private static MethodProfile pickPrimaryMethod(List<MethodProfile> compatible, MortimerGoal goal)
    {
        Comparator<MethodProfile> comp;
        switch (goal)
        {
            case AFK_FIRST:
                comp = Comparator
                        .comparingInt((MethodProfile p) -> p.getAfkTier().getRank())
                        .thenComparingInt(MethodProfile::getBaseXpPerHour);
                break;
            case BALANCED_XP_AFK:
                comp = Comparator.comparingDouble(p -> 0.55 * normalizeXpScore(p.getBaseXpPerHour())
                        + 0.45 * normalizeAfkScore(p.getAfkTier()));
                break;
            case RUSH_50_TASKS:
                comp = Comparator
                        .comparingInt(MethodProfile::getBaseKillsPerHour)
                        .thenComparingInt(MethodProfile::getBaseXpPerHour);
                break;
            case SUPERIOR_HUNTING:
                comp = Comparator
                        .comparingInt(MethodProfile::getBaseKillsPerHour)
                        .thenComparingInt(MethodProfile::getBaseXpPerHour);
                break;
            case SLAYER_XP_HR:
            case AUTO_RUSH_50_THEN_XP:
            default:
                comp = Comparator
                        .comparingInt(MethodProfile::getBaseXpPerHour)
                        .thenComparingInt(p -> p.getAfkTier().getRank());
                break;
        }
        return compatible.stream().max(comp).orElse(compatible.get(0));
    }

    private static MethodProfile pickMostAfkMethod(List<MethodProfile> compatible)
    {
        return compatible.stream()
                .max(Comparator
                        .comparingInt((MethodProfile p) -> p.getAfkTier().getRank())
                        .thenComparingInt(MethodProfile::getBaseXpPerHour))
                .orElse(null);
    }

    private static BraceletRecommendation resolveBracelet(
            MortimerTask task,
            MethodProfile primary,
            MortimerModifier modifier,
            MortimerGoal goal,
            MethodAvailability avail)
    {
        if (!avail.isUseBracelets())
        {
            return BraceletRecommendation.NONE;
        }
        if (goal == MortimerGoal.RUSH_50_TASKS)
        {
            return BraceletRecommendation.EXPEDITIOUS;
        }
        if (task.getCategory() == MortimerTaskCategory.SKIP)
        {
            return BraceletRecommendation.EXPEDITIOUS;
        }
        if (goal == MortimerGoal.SUPERIOR_HUNTING)
        {
            if (modifier.getType() == MortimerModifierType.SUPERIOR_CHANCE || task.getWikiSuperiorPriority() == 1)
            {
                return BraceletRecommendation.SLAUGHTER;
            }
            return BraceletRecommendation.EXPEDITIOUS;
        }
        if (goal == MortimerGoal.AFK_FIRST)
        {
            return primary.getAfkTier().getRank() >= AfkTier.HIGH.getRank()
                    ? BraceletRecommendation.SLAUGHTER
                    : BraceletRecommendation.EXPEDITIOUS;
        }
        if (modifier.getType() == MortimerModifierType.XP_BOOST && modifier.getSignedValue() >= 35
                && primary.getBaseXpPerHour() >= 35_000)
        {
            return BraceletRecommendation.SLAUGHTER;
        }
        return primary.getBraceletRec();
    }

    private static double computeScore(
            MortimerTask task,
            MethodProfile primary,
            MortimerModifier modifier,
            MortimerGoal goal,
            int effectiveXpPerHour,
            double estimatedMinutes)
    {
        double xpScore = normalizeXpScore(effectiveXpPerHour);
        double afkScore = normalizeAfkScore(primary.getAfkTier());

        switch (goal)
        {
            case RUSH_50_TASKS:
            {
                double timeScore;
                if (estimatedMinutes <= 3.0)
                {
                    timeScore = 94.0 + Math.max(0.0, (3.0 - estimatedMinutes) * 4.0);
                }
                else if (estimatedMinutes <= 6.0)
                {
                    timeScore = 80.0 + (6.0 - estimatedMinutes) * (14.0 / 3.0);
                }
                else if (estimatedMinutes <= 15.0)
                {
                    timeScore = 46.0 + (15.0 - estimatedMinutes) * (34.0 / 9.0);
                }
                else if (estimatedMinutes <= 35.0)
                {
                    timeScore = 20.0 + (35.0 - estimatedMinutes) * (26.0 / 20.0);
                }
                else
                {
                    timeScore = Math.max(5.0, 20.0 - (estimatedMinutes - 35.0) * 0.25);
                }
                if (modifier.getType() == MortimerModifierType.POINTS && modifier.getSignedValue() > 0)
                {
                    timeScore += Math.min(2.0, modifier.getSignedValue() * 0.1);
                }
                return clamp(timeScore);
            }
            case AFK_FIRST:
            {
                double score = 0.65 * afkScore + 0.35 * xpScore;
                if (modifier.getType() == MortimerModifierType.QUANTITY && modifier.getSignedValue() > 0
                        && primary.getAfkTier().getRank() >= AfkTier.HIGH.getRank())
                {
                    score += 4.0;
                }
                if (task.getCategory() == MortimerTaskCategory.SKIP)
                {
                    score -= 4.0;
                }
                if (task.isRecommendedBlock() && primary.getAfkTier().getRank() <= AfkTier.LOW.getRank())
                {
                    score -= 10.0;
                }
                return clamp(score);
            }
            case BALANCED_XP_AFK:
            {
                double score = 0.55 * xpScore + 0.45 * afkScore;
                if (task.getCategory() == MortimerTaskCategory.SKIP)
                {
                    double skipRescue = 54.0 + Math.max(0.0, (7.0 - estimatedMinutes) * 2.2);
                    score = Math.max(score, Math.min(64.0, skipRescue));
                }
                else if (modifier.getType() == MortimerModifierType.QUANTITY && modifier.getSignedValue() > 0
                        && effectiveXpPerHour >= 50_000)
                {
                    score += 4.0;
                }
                if (task.isRecommendedBlock() && modifier.getType() != MortimerModifierType.XP_BOOST)
                {
                    score -= 10.0;
                }
                return clamp(score);
            }
            case SUPERIOR_HUNTING:
            {
                double uniqueChance = computeSuperiorUniqueChance(task.getSlayerLevelReq());
                double boostMult = 1.0;
                if (modifier.getType() == MortimerModifierType.SUPERIOR_CHANCE)
                {
                    boostMult = Math.max(0.1, 1.0 + modifier.getSignedValue() / 100.0);
                }
                double rateIndex = uniqueChance * (primary.getBaseKillsPerHour() / 200.0) * boostMult;
                double raw = 26.0 * Math.log1p(rateIndex * 180.0);
                if (modifier.getType() == MortimerModifierType.QUANTITY && modifier.getSignedValue() > 0
                        && task.getWikiSuperiorPriority() == 1)
                {
                    raw += 4.0;
                }
                if (task.getCategory() == MortimerTaskCategory.SKIP && modifier.getType() != MortimerModifierType.SUPERIOR_CHANCE)
                {
                    double skipFloor = 55.0 + Math.max(0.0, (7.0 - estimatedMinutes) * 2.0);
                    raw = Math.max(raw, Math.min(68.0, skipFloor));
                }
                if (task.isRecommendedBlock() && modifier.getType() != MortimerModifierType.SUPERIOR_CHANCE)
                {
                    raw -= 12.0;
                }
                return clamp(raw);
            }
            case SLAYER_XP_HR:
            case AUTO_RUSH_50_THEN_XP:
            default:
            {
                if (task.getCategory() == MortimerTaskCategory.SKIP)
                {
                    // Skip tasks reset choices fast (opportunity cost), beating slow traps while losing to real fast tasks.
                    double skipScore = 56.0 + Math.max(0.0, (7.0 - estimatedMinutes) * 2.6);
                    return clamp(Math.min(70.0, skipScore));
                }
                double score;
                if (effectiveXpPerHour >= 50_000)
                {
                    score = 72.0 + Math.min(28.0, (effectiveXpPerHour - 50_000.0) / 75_000.0 * 28.0);
                }
                else
                {
                    score = 12.0 + (effectiveXpPerHour / 50_000.0) * 44.0;
                }
                if (modifier.getType() == MortimerModifierType.QUANTITY && modifier.getSignedValue() > 0
                        && effectiveXpPerHour >= 55_000)
                {
                    score += 4.0;
                }
                if (modifier.getType() == MortimerModifierType.QUANTITY && modifier.getSignedValue() > 0
                        && task.getCategory() == MortimerTaskCategory.SLOW)
                {
                    score -= 6.0;
                }
                if (task.isRecommendedBlock() && effectiveXpPerHour < 45_000)
                {
                    score -= 8.0;
                }
                return clamp(score);
            }
        }
    }

    private static double normalizeXpScore(int xpPerHour)
    {
        return clamp((xpPerHour / 120_000.0) * 100.0);
    }

    private static double normalizeAfkScore(AfkTier tier)
    {
        switch (tier)
        {
            case VERY_HIGH:
                return 100.0;
            case HIGH:
                return 80.0;
            case MODERATE:
                return 55.0;
            case LOW:
                return 28.0;
            case VERY_LOW:
            default:
                return 10.0;
        }
    }

    private static double clamp(double value)
    {
        return Math.max(0.0, Math.min(100.0, value));
    }

    private static String buildReason(
            MortimerTask task,
            MethodProfile primary,
            MortimerModifier modifier,
            MortimerGoal goal,
            int effectiveXpPerHour,
            double estimatedMinutes)
    {
        String timeStr = formatMinutes(estimatedMinutes);
        String xpStr = formatXpRate(effectiveXpPerHour);
        switch (goal)
        {
            case RUSH_50_TASKS:
                return task.getCategory() == MortimerTaskCategory.SKIP
                        ? "Fast skip (" + timeStr + ") speeds 50-task unlock"
                        : "Faster finish (~" + timeStr + ") toward 3rd choice";
            case AFK_FIRST:
                return primary.getAfkTier().getLabel() + " AFK: " + primary.getAfkNote();
            case BALANCED_XP_AFK:
                return xpStr + " + " + primary.getAfkTier().getLabel() + " AFK";
            case SUPERIOR_HUNTING:
                if (modifier.getType() == MortimerModifierType.SUPERIOR_CHANCE)
                {
                    return "Boosted " + modifier.formatShort() + " superior table";
                }
                if (task.getCategory() == MortimerTaskCategory.SKIP)
                {
                    return "Fast reset (~" + timeStr + ") for better superior rolls";
                }
                return task.getWikiSuperiorPriority() == 1
                        ? "Top superior rate (" + xpStr + ")"
                        : "Lv " + task.getSlayerLevelReq() + " superior roll · " + xpStr;
            case SLAYER_XP_HR:
            case AUTO_RUSH_50_THEN_XP:
            default:
                if (task.getCategory() == MortimerTaskCategory.SKIP)
                {
                    return "Quick reset (~" + timeStr + ") beats slow tasks";
                }
                if (modifier.getType() == MortimerModifierType.XP_BOOST)
                {
                    return modifier.formatShort() + " boosts rate to " + xpStr;
                }
                if (task.isRecommendedBlock())
                {
                    return "Block candidate (#" + task.getBlockRank() + ") · " + xpStr;
                }
                return primary.getMethodLabel() + " · " + xpStr;
        }
    }

    private static String buildBossModifierTip(MortimerTask task, MortimerModifier modifier)
    {
        if (task.getBossAlternative() == null)
        {
            return null;
        }
        if (modifier.getType() == MortimerModifierType.SUPERIOR_CHANCE)
        {
            return "Superior mod skips boss — kill regulars";
        }
        return "Boss option: " + task.getBossAlternative();
    }

    public static String formatXpRate(int xpPerHour)
    {
        if (xpPerHour >= 1_000)
        {
            return String.format(Locale.ROOT, "~%dk/hr", Math.round(xpPerHour / 1000.0));
        }
        return "~" + xpPerHour + "/hr";
    }

    public static String formatMinutes(double minutes)
    {
        if (minutes < 10.0)
        {
            return String.format(Locale.ROOT, "%.1fm", minutes);
        }
        return String.format(Locale.ROOT, "%dm", Math.round(minutes));
    }

    public static List<MortimerTask> getRecommendedBlocksSorted()
    {
        return MortimerTask.getRecommendedBlocks();
    }

    public static String nextMilestoneText(int completedTasks)
    {
        if (completedTasks < MILESTONE_CLUES)
        {
            return "Next: Clue mod (" + completedTasks + "/" + MILESTONE_CLUES + ")";
        }
        if (completedTasks < MILESTONE_SUPERIORS)
        {
            return "Next: Superior mod (" + completedTasks + "/" + MILESTONE_SUPERIORS + ")";
        }
        if (completedTasks < MILESTONE_XP_BOOST)
        {
            return "Next: XP mod (" + completedTasks + "/" + MILESTONE_XP_BOOST + ")";
        }
        if (completedTasks < MILESTONE_THIRD_CHOICE)
        {
            return "Next: 3rd Choice (" + completedTasks + "/" + MILESTONE_THIRD_CHOICE + ")";
        }
        return "All modifiers & 3rd choice unlocked";
    }
}
