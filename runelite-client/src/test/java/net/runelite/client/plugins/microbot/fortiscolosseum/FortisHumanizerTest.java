package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FortisHumanizerTest
{
    @Test
    public void testOffProfileReturnsExactThresholdsZeroDelaysAndUnitMultiplier()
    {
        FortisHumanizer humanizer = new FortisHumanizer(new Random(42L), () -> 10_000L);
        humanizer.onRunStart(HelperHumanizationProfile.OFF);

        assertEquals(1.0, humanizer.getCombinedSpeedMultiplier(HelperHumanizationProfile.OFF), 0.0001);
        assertEquals(40, humanizer.getEffectiveEatHp(40, 99, HelperHumanizationProfile.OFF, true));
        assertEquals(20, humanizer.getEffectivePrayerThreshold(20, 85, HelperHumanizationProfile.OFF, true));
        assertEquals(40, humanizer.getEffectiveEatHp(40, 99, HelperHumanizationProfile.BALANCED, false));
        assertEquals(20, humanizer.getEffectivePrayerThreshold(20, 85, HelperHumanizationProfile.BALANCED, false));

        assertEquals(0, humanizer.sampleOverheadDelayMs(HelperHumanizationProfile.OFF, 120));
        assertEquals(0, humanizer.sampleOffensiveDelayMs(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleConsumableDelayMs(HelperHumanizationProfile.OFF, true));
        assertEquals(0, humanizer.sampleConsumableDelayMs(HelperHumanizationProfile.OFF, false));
        assertEquals(0, humanizer.sampleThrallDelayMs(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.samplePostWaveDisableStaggerMs(HelperHumanizationProfile.OFF, 0));
        assertEquals(0, humanizer.samplePostWaveDisableStaggerMs(HelperHumanizationProfile.OFF, 1));
    }

    @Test
    public void testEnabledProfilesSampleLogNormalDelaysWithinSafeCapsWithoutEdgePileUp()
    {
        FortisHumanizer humanizer = new FortisHumanizer(new Random(123L), () -> 50_000L);
        for (HelperHumanizationProfile profile : new HelperHumanizationProfile[]{
                HelperHumanizationProfile.FAST,
                HelperHumanizationProfile.BALANCED,
                HelperHumanizationProfile.CAREFUL
        })
        {
            humanizer.onRunStart(profile);
            Set<Integer> overheadSamples = new HashSet<>();
            Set<Integer> offensiveSamples = new HashSet<>();
            Set<Integer> consumableSamples = new HashSet<>();
            Set<Integer> thrallSamples = new HashSet<>();
            int maxSafeCap = 85;
            int minHits = 0;
            int maxHits = 0;

            for (int i = 0; i < 200; i++)
            {
                int oh = humanizer.sampleOverheadDelayMs(profile, maxSafeCap);
                assertTrue("overhead > 0", oh >= 1);
                assertTrue("overhead <= cap", oh <= maxSafeCap);
                if (oh == 1) minHits++;
                if (oh == maxSafeCap) maxHits++;
                overheadSamples.add(oh);

                int off = humanizer.sampleOffensiveDelayMs(profile);
                assertTrue("offensive > 0", off > 0);
                offensiveSamples.add(off);

                int con = humanizer.sampleConsumableDelayMs(profile, i % 2 == 0);
                assertTrue("consumable > 0", con > 0);
                consumableSamples.add(con);

                int thrall = humanizer.sampleThrallDelayMs(profile);
                assertTrue("thrall > 0", thrall > 0);
                thrallSamples.add(thrall);

                assertTrue(humanizer.samplePostWaveDisableStaggerMs(profile, 0) > 0);
                assertTrue(humanizer.samplePostWaveDisableStaggerMs(profile, 1) > 0);
            }

            assertTrue("Expected varied overhead delays for " + profile, overheadSamples.size() >= 10);
            assertTrue("Expected varied offensive delays for " + profile, offensiveSamples.size() >= 15);
            assertTrue("Expected varied consumable delays for " + profile, consumableSamples.size() >= 15);
            assertTrue("Expected varied thrall delays for " + profile, thrallSamples.size() >= 15);
            assertTrue("Edge pile-up at min for " + profile + ": " + minHits, minHits < 40);
            assertTrue("Edge pile-up at max for " + profile + ": " + maxHits, maxHits < 40);
        }
    }

    @Test
    public void testUpwardSafeFuzzyThresholdsStayInRangeCacheAndRerollOnWaveComplete()
    {
        FortisHumanizer humanizer = new FortisHumanizer(new Random(77L), () -> 20_000L);
        humanizer.onRunStart(HelperHumanizationProfile.BALANCED);

        int firstEat = humanizer.getEffectiveEatHp(40, 99, HelperHumanizationProfile.BALANCED, true);
        int secondEat = humanizer.getEffectiveEatHp(40, 99, HelperHumanizationProfile.BALANCED, true);
        assertEquals(firstEat, secondEat);
        assertTrue(firstEat >= 40 && firstEat <= 44);

        int firstPray = humanizer.getEffectivePrayerThreshold(20, 85, HelperHumanizationProfile.BALANCED, true);
        int secondPray = humanizer.getEffectivePrayerThreshold(20, 85, HelperHumanizationProfile.BALANCED, true);
        assertEquals(firstPray, secondPray);
        assertTrue(firstPray >= 20 && firstPray <= 24);

        Set<Integer> distinctEats = new HashSet<>();
        Set<Integer> distinctPrays = new HashSet<>();
        for (int i = 0; i < 60; i++)
        {
            humanizer.onWaveCompleted();
            int eat = humanizer.getEffectiveEatHp(40, 99, HelperHumanizationProfile.CAREFUL, true);
            int pray = humanizer.getEffectivePrayerThreshold(20, 85, HelperHumanizationProfile.CAREFUL, true);
            assertTrue("Eat below floor or above cap: " + eat, eat >= 40 && eat <= 46);
            assertTrue("Pray below floor or above cap: " + pray, pray >= 20 && pray <= 26);
            distinctEats.add(eat);
            distinctPrays.add(pray);
        }
        assertTrue(distinctEats.size() >= 3);
        assertTrue(distinctPrays.size() >= 3);

        // Ceiling clamp near maxHp/maxPrayer
        int cappedEat = humanizer.getEffectiveEatHp(98, 99, HelperHumanizationProfile.CAREFUL, true);
        assertEquals(98, cappedEat);
        int cappedPray = humanizer.getEffectivePrayerThreshold(84, 85, HelperHumanizationProfile.CAREFUL, true);
        assertEquals(84, cappedPray);
    }

    @Test
    public void testAccountPersonalitySeedingIsDeterministic()
    {
        FortisHumanizer h1 = new FortisHumanizer(new Random(1L), () -> 1_000_000L);
        FortisHumanizer h2 = new FortisHumanizer(new Random(999L), () -> 1_000_000L);

        assertTrue(h1.ensurePersonalityForAccount("TestPlayer"));
        assertTrue(h2.ensurePersonalityForAccount("testplayer"));
        assertFalse(h1.ensurePersonalityForAccount("TestPlayer"));

        HelperHumanizer.AccountPersonality p1 = h1.getCore().getPersonality();
        HelperHumanizer.AccountPersonality p2 = h2.getCore().getPersonality();
        assertEquals(p1.getPreferredHomeTab(), p2.getPreferredHomeTab());
        assertEquals(p1.getInventoryOrderStyle(), p2.getInventoryOrderStyle());
        assertEquals(p1.getReactionBias(), p2.getReactionBias(), 0.00001);
    }
}
