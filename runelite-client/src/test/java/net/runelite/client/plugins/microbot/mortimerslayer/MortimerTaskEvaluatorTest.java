package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.BraceletRecommendation;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodAvailability;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.OfferedTaskChoice;
import org.junit.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class MortimerTaskEvaluatorTest
{
    @Test
    public void testAutoRush50ThenXpGoalResolution()
    {
        assertEquals(MortimerGoal.RUSH_50_TASKS,
                MortimerTaskEvaluator.resolveEffectiveGoal(MortimerGoal.AUTO_RUSH_50_THEN_XP, 0));
        assertEquals(MortimerGoal.RUSH_50_TASKS,
                MortimerTaskEvaluator.resolveEffectiveGoal(MortimerGoal.AUTO_RUSH_50_THEN_XP, 49));
        assertEquals(MortimerGoal.SLAYER_XP_HR,
                MortimerTaskEvaluator.resolveEffectiveGoal(MortimerGoal.AUTO_RUSH_50_THEN_XP, 50));
        assertEquals(MortimerGoal.SLAYER_XP_HR,
                MortimerTaskEvaluator.resolveEffectiveGoal(MortimerGoal.AUTO_RUSH_50_THEN_XP, 100));

        assertEquals(MortimerGoal.RUSH_50_TASKS,
                MortimerTaskEvaluator.resolveEffectiveGoal(null, 10));
        assertEquals(MortimerGoal.AFK_FIRST,
                MortimerTaskEvaluator.resolveEffectiveGoal(MortimerGoal.AFK_FIRST, 0));
    }

    @Test
    public void testScreenshotScenarioCockatriceVsGryphonsAtZeroTasks()
    {
        MortimerGoal effectiveGoal = MortimerTaskEvaluator.resolveEffectiveGoal(
                MortimerGoal.AUTO_RUSH_50_THEN_XP, 0);
        assertEquals(MortimerGoal.RUSH_50_TASKS, effectiveGoal);

        OfferedTaskChoice cockatrice = choice(0, MortimerTask.COCKATRICE, 35, 50,
                mod(MortimerModifierType.POINTS, 5));
        OfferedTaskChoice gryphons = choice(1, MortimerTask.GRYPHONS, 80, 120,
                mod(MortimerModifierType.POINTS, 10));

        List<EvaluatedTaskChoice> ranked = MortimerTaskEvaluator.rankChoices(
                Arrays.asList(cockatrice, gryphons),
                effectiveGoal,
                MethodAvailability.allEnabled());

        assertEquals(2, ranked.size());
        EvaluatedTaskChoice first = ranked.get(0);
        EvaluatedTaskChoice second = ranked.get(1);

        assertSame(MortimerTask.COCKATRICE, first.getOffered().getTask());
        assertTrue(first.isBestPick());
        assertFalse(first.isMostAfk());
        assertEquals(1, first.getRank());

        assertSame(MortimerTask.GRYPHONS, second.getOffered().getTask());
        assertFalse(second.isBestPick());
        assertTrue(second.isMostAfk());
        assertEquals(2, second.getRank());
        assertTrue("Gryphons should have higher effective XP/hr than Cockatrice",
                second.getEffectiveXpPerHour() > first.getEffectiveXpPerHour());
    }

    @Test
    public void testSlayerXpHrOrderingFastBeatsSkipBeatsSlowTraps()
    {
        List<EvaluatedTaskChoice> all = MortimerTaskEvaluator.evaluateAllTasksForReference(
                MortimerGoal.SLAYER_XP_HR, MethodAvailability.allEnabled());
        Map<MortimerTask, EvaluatedTaskChoice> byTask = indexByTask(all);

        double smokeDevils = byTask.get(MortimerTask.SMOKE_DEVILS).getScore();
        double araxytes = byTask.get(MortimerTask.ARAXYTES).getScore();
        double nechryaels = byTask.get(MortimerTask.NECHRYAELS).getScore();
        double crawlingHands = byTask.get(MortimerTask.CRAWLING_HANDS).getScore();
        double venators = byTask.get(MortimerTask.VENATORS).getScore();
        double hydras = byTask.get(MortimerTask.HYDRAS).getScore();
        double turoth = byTask.get(MortimerTask.TUROTH).getScore();

        assertTrue("Smoke devils should beat Crawling hands", smokeDevils > crawlingHands);
        assertTrue("Araxytes should beat Crawling hands", araxytes > crawlingHands);
        assertTrue("Nechryael should beat Crawling hands", nechryaels > crawlingHands);

        assertTrue("Crawling hands (SKIP) should beat Venators", crawlingHands > venators);
        assertTrue("Crawling hands (SKIP) should beat Hydras", crawlingHands > hydras);
        assertTrue("Crawling hands (SKIP) should beat Turoth", crawlingHands > turoth);
    }

    @Test
    public void testXpBoostAndQuantityModifiers()
    {
        MethodAvailability avail = MethodAvailability.allEnabled();

        EvaluatedTaskChoice baseSmoke = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.SMOKE_DEVILS, 80, 120, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, avail);
        EvaluatedTaskChoice boostedSmoke = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.SMOKE_DEVILS, 80, 120, mod(MortimerModifierType.XP_BOOST, 25)),
                MortimerGoal.SLAYER_XP_HR, avail);

        assertEquals(Math.round(baseSmoke.getPrimaryMethod().getBaseXpPerHour() * 1.25),
                boostedSmoke.getEffectiveXpPerHour());
        assertEquals(Math.round(baseSmoke.getEffectiveTotalXp() * 1.25),
                boostedSmoke.getEffectiveTotalXp());

        EvaluatedTaskChoice baseSkip = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.CRAWLING_HANDS, 35, 50, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, avail);
        EvaluatedTaskChoice reducedSkip = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.CRAWLING_HANDS, 35, 50, mod(MortimerModifierType.QUANTITY, -20)),
                MortimerGoal.SLAYER_XP_HR, avail);

        assertEquals(15, reducedSkip.getEffectiveMin());
        assertEquals(30, reducedSkip.getEffectiveMax());
        assertTrue(reducedSkip.getEstimatedMinutes() < baseSkip.getEstimatedMinutes());

        EvaluatedTaskChoice clampedSkip = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.CRAWLING_HANDS, 35, 50, mod(MortimerModifierType.QUANTITY, -40)),
                MortimerGoal.SLAYER_XP_HR, avail);

        assertEquals(5, clampedSkip.getEffectiveMin());
        assertEquals(10, clampedSkip.getEffectiveMax());

        EvaluatedTaskChoice floorClamped = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.CRAWLING_HANDS, 35, 50, mod(MortimerModifierType.QUANTITY, -100)),
                MortimerGoal.SLAYER_XP_HR, avail);

        assertEquals(5, floorClamped.getEffectiveMin());
        assertEquals(5, floorClamped.getEffectiveMax());
    }

    @Test
    public void testAfkFirstAndBalancedXpAfkGoals()
    {
        MethodAvailability avail = MethodAvailability.allEnabled();

        List<EvaluatedTaskChoice> afkRanked = MortimerTaskEvaluator.rankChoices(
                Arrays.asList(
                        choice(0, MortimerTask.DARK_BEASTS, 40, 60, MortimerModifier.none()),
                        choice(1, MortimerTask.GARGOYLES, 120, 180, MortimerModifier.none()),
                        choice(2, MortimerTask.DRAKES, 40, 60, MortimerModifier.none()),
                        choice(3, MortimerTask.CRAWLING_HANDS, 35, 50, MortimerModifier.none())
                ),
                MortimerGoal.AFK_FIRST, avail);

        assertEquals(AfkTier.VERY_HIGH, afkRanked.get(0).getPrimaryMethod().getAfkTier());
        assertTrue(afkRanked.get(0).isMostAfk());
        assertSame(MortimerTask.DARK_BEASTS, afkRanked.get(0).getOffered().getTask());
        assertTrue(afkRanked.get(0).getScore() > afkRanked.get(afkRanked.size() - 1).getScore());

        List<EvaluatedTaskChoice> balancedRanked = MortimerTaskEvaluator.rankChoices(
                Arrays.asList(
                        choice(0, MortimerTask.ARAXYTES, 120, 180, MortimerModifier.none()),
                        choice(1, MortimerTask.BLOODVELDS, 120, 180, MortimerModifier.none()),
                        choice(2, MortimerTask.VENATORS, 120, 180, MortimerModifier.none()),
                        choice(3, MortimerTask.DRAKES, 40, 60, MortimerModifier.none())
                ),
                MortimerGoal.BALANCED_XP_AFK, avail);

        assertSame(MortimerTask.ARAXYTES, balancedRanked.get(0).getOffered().getTask());
        assertTrue(balancedRanked.get(0).isBestPick());
        assertTrue(balancedRanked.get(0).isMostAfk());
        assertSame(MortimerTask.BLOODVELDS, balancedRanked.get(1).getOffered().getTask());
        assertTrue(balancedRanked.get(1).getScore() > balancedRanked.get(2).getScore());
    }

    @Test
    public void testSuperiorHuntingBoostsAndBossModifierTips()
    {
        MethodAvailability avail = MethodAvailability.allEnabled();

        EvaluatedTaskChoice base = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.ARAXYTES, 120, 180, MortimerModifier.none()),
                MortimerGoal.SUPERIOR_HUNTING, avail);
        EvaluatedTaskChoice boosted = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.ARAXYTES, 120, 180, mod(MortimerModifierType.SUPERIOR_CHANCE, 150)),
                MortimerGoal.SUPERIOR_HUNTING, avail);

        assertTrue("Superior chance modifier should increase score", boosted.getScore() > base.getScore());
        assertEquals(BraceletRecommendation.SLAUGHTER, boosted.getEffectiveBracelet());

        MortimerTask[] bossableTasks = {
                MortimerTask.ABYSSAL_DEMONS,
                MortimerTask.GARGOYLES,
                MortimerTask.SMOKE_DEVILS,
                MortimerTask.ARAXYTES,
                MortimerTask.GRYPHONS
        };
        for (MortimerTask task : bossableTasks)
        {
            EvaluatedTaskChoice withSuperior = MortimerTaskEvaluator.evaluateTask(
                    choice(0, task, task.getBaseMinAmount(), task.getBaseMaxAmount(),
                            mod(MortimerModifierType.SUPERIOR_CHANCE, 100)),
                    MortimerGoal.SUPERIOR_HUNTING, avail);
            assertEquals("Superior mod skips boss — kill regulars", withSuperior.getBossModifierTip());

            EvaluatedTaskChoice withoutSuperior = MortimerTaskEvaluator.evaluateTask(
                    choice(0, task, task.getBaseMinAmount(), task.getBaseMaxAmount(), MortimerModifier.none()),
                    MortimerGoal.SUPERIOR_HUNTING, avail);
            assertTrue(withoutSuperior.getBossModifierTip().startsWith("Boss option: "));
        }

        EvaluatedTaskChoice nonBoss = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.BLOODVELDS, 120, 180, mod(MortimerModifierType.SUPERIOR_CHANCE, 100)),
                MortimerGoal.SUPERIOR_HUNTING, avail);
        assertNull(nonBoss.getBossModifierTip());
    }

    @Test
    public void testMethodAvailabilityFallbacks()
    {
        // Disabling Wilderness on Nechryael falls back to Catacombs barrage with lower XP/hr
        MethodAvailability all = MethodAvailability.allEnabled();
        MethodAvailability noWildy = MethodAvailability.builder()
                .useBarrage(true).useCannon(true).useVenatorBow(true).useBracelets(true).useWildernessCave(false).build();
        MethodAvailability noWildyNoBarrage = MethodAvailability.builder()
                .useBarrage(false).useCannon(true).useVenatorBow(true).useBracelets(true).useWildernessCave(false).build();

        EvaluatedTaskChoice nechAll = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.NECHRYAELS, 150, 200, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, all);
        EvaluatedTaskChoice nechNoWildy = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.NECHRYAELS, 150, 200, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, noWildy);
        EvaluatedTaskChoice nechMelee = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.NECHRYAELS, 150, 200, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, noWildyNoBarrage);

        assertTrue(nechAll.getPrimaryMethod().isRequiresWilderness());
        assertFalse(nechNoWildy.getPrimaryMethod().isRequiresWilderness());
        assertEquals("Catacombs of Kourend", nechNoWildy.getPrimaryMethod().getLocation());
        assertTrue(nechNoWildy.getEffectiveXpPerHour() < nechAll.getEffectiveXpPerHour());

        assertFalse(nechMelee.getPrimaryMethod().isRequiresBarrage());
        assertFalse(nechMelee.getPrimaryMethod().isRequiresWilderness());
        assertEquals("Slayer Tower", nechMelee.getPrimaryMethod().getLocation());
        assertTrue(nechMelee.getEffectiveXpPerHour() < nechNoWildy.getEffectiveXpPerHour());

        // Smoke devils degrade cleanly across barrage -> venator -> cannon -> standard
        MethodAvailability noBarrage = MethodAvailability.builder()
                .useBarrage(false).useCannon(true).useVenatorBow(true).useBracelets(true).useWildernessCave(true).build();
        MethodAvailability noBarrageNoVenator = MethodAvailability.builder()
                .useBarrage(false).useCannon(true).useVenatorBow(false).useBracelets(true).useWildernessCave(true).build();
        MethodAvailability allDisabled = MethodAvailability.allDisabled();

        EvaluatedTaskChoice smokeNoBarrage = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.SMOKE_DEVILS, 80, 120, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, noBarrage);
        EvaluatedTaskChoice smokeNoVenator = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.SMOKE_DEVILS, 80, 120, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, noBarrageNoVenator);
        EvaluatedTaskChoice smokePlain = MortimerTaskEvaluator.evaluateTask(
                choice(0, MortimerTask.SMOKE_DEVILS, 80, 120, MortimerModifier.none()),
                MortimerGoal.SLAYER_XP_HR, allDisabled);

        assertTrue(smokeNoBarrage.getPrimaryMethod().isRequiresVenator());
        assertFalse(smokeNoBarrage.getPrimaryMethod().isRequiresBarrage());
        assertTrue(smokeNoVenator.getPrimaryMethod().isRequiresCannon());
        assertFalse(smokeNoVenator.getPrimaryMethod().isRequiresVenator());
        assertFalse(smokePlain.getPrimaryMethod().isRequiresCannon());
        assertEquals(BraceletRecommendation.NONE, smokePlain.getEffectiveBracelet());
        assertTrue(smokeNoBarrage.getEffectiveXpPerHour() > smokeNoVenator.getEffectiveXpPerHour());
        assertTrue(smokeNoVenator.getEffectiveXpPerHour() > smokePlain.getEffectiveXpPerHour());
    }

    private static OfferedTaskChoice choice(
            int slot, MortimerTask task, int min, int max, MortimerModifier modifier)
    {
        return OfferedTaskChoice.builder()
                .slotIndex(slot)
                .task(task)
                .modifier(modifier)
                .displayedMin(min)
                .displayedMax(max)
                .build();
    }

    private static MortimerModifier mod(MortimerModifierType type, int signedValue)
    {
        return MortimerModifier.builder()
                .type(type)
                .signedValue(signedValue)
                .rawLabel(type.formatValue(signedValue))
                .build();
    }

    private static Map<MortimerTask, EvaluatedTaskChoice> indexByTask(List<EvaluatedTaskChoice> list)
    {
        Map<MortimerTask, EvaluatedTaskChoice> map = new EnumMap<>(MortimerTask.class);
        for (EvaluatedTaskChoice e : list)
        {
            map.put(e.getOffered().getTask(), e);
        }
        return map;
    }
}
