package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodAvailability;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodProfile;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerTaskCategory;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class MortimerTaskCatalogTest
{
    @Test
    public void testAll29TasksExistWithUniqueDbRowsAndRoundTrip()
    {
        MortimerTask[] tasks = MortimerTask.values();
        assertEquals(29, tasks.length);

        Set<Integer> seenRows = new HashSet<>();
        int skipCount = 0;
        int fastCount = 0;
        int slowCount = 0;

        for (MortimerTask task : tasks)
        {
            assertTrue("Duplicate DB row for " + task, seenRows.add(task.getDbRow()));
            assertSame("fromDbRow round-trip failed for " + task, task, MortimerTask.fromDbRow(task.getDbRow()));

            if (task.getCategory() == MortimerTaskCategory.SKIP)
            {
                skipCount++;
            }
            else if (task.getCategory() == MortimerTaskCategory.FAST)
            {
                fastCount++;
            }
            else if (task.getCategory() == MortimerTaskCategory.SLOW)
            {
                slowCount++;
            }
        }

        assertEquals(7, skipCount);
        assertEquals(11, fastCount);
        assertEquals(11, slowCount);
        assertNull(MortimerTask.fromDbRow(-1));
    }

    @Test
    public void testEveryTaskHasValidStatsProfilesAndDisabledFallback()
    {
        MethodAvailability none = MethodAvailability.allDisabled();

        for (MortimerTask task : MortimerTask.values())
        {
            assertNotNull(task.getDisplayName());
            assertFalse(task.getDisplayName().trim().isEmpty());
            assertNotNull(task.getCategory());
            assertNotNull(task.getNotes());
            assertTrue("Slayer level req must be >= 1 for " + task, task.getSlayerLevelReq() >= 1);
            assertTrue("Min amount must be >= 1 for " + task, task.getBaseMinAmount() >= 1);
            assertTrue("Max amount must be >= min for " + task, task.getBaseMaxAmount() >= task.getBaseMinAmount());
            assertTrue("XP per kill must be positive for " + task, task.getXpPerKill() > 0);
            assertFalse("Method profiles must not be empty for " + task, task.getMethodProfiles().isEmpty());

            for (MethodProfile profile : task.getMethodProfiles())
            {
                assertNotNull(profile.getMethodLabel());
                assertFalse(profile.getMethodLabel().trim().isEmpty());
                assertNotNull(profile.getLocation());
                assertFalse(profile.getLocation().trim().isEmpty());
                assertTrue("Base XP/hr must be positive for " + task, profile.getBaseXpPerHour() > 0);
                assertTrue("Base kills/hr must be positive for " + task, profile.getBaseKillsPerHour() > 0);
                assertNotNull(profile.getAfkTier());
                assertNotNull(profile.getBraceletRec());
                assertTrue("Overhead minutes must be >= 0 for " + task, profile.getOverheadMinutes() >= 0.0);
            }

            List<MethodProfile> fallback = MortimerTaskEvaluator.selectCompatibleProfiles(task, none);
            assertNotNull("Fallback list must not be null for " + task, fallback);
            assertFalse("Fallback profile must exist when all methods disabled for " + task, fallback.isEmpty());
        }
    }

    @Test
    public void testAliasAndTagLookup()
    {
        assertSame(MortimerTask.COCKATRICE, MortimerTask.fromName("Cockatrice"));
        assertSame(MortimerTask.COCKATRICE, MortimerTask.fromName("Cockatrices"));
        assertSame(MortimerTask.GRYPHONS, MortimerTask.fromName("Gryphons"));
        assertSame(MortimerTask.GRYPHONS, MortimerTask.fromName("Gryphon"));
        assertSame(MortimerTask.BLOODVELDS, MortimerTask.fromName("Bloodveld"));
        assertSame(MortimerTask.BLOODVELDS, MortimerTask.fromName("Bloodvelds"));
        assertSame(MortimerTask.CUSTODIAN_STALKERS, MortimerTask.fromName("Custodian stalkers"));
        assertSame(MortimerTask.NECHRYAELS, MortimerTask.fromName("Nechryael"));
        assertSame(MortimerTask.VENATORS, MortimerTask.fromName("Venators"));
        assertSame(MortimerTask.COCKATRICE, MortimerTask.fromName("<col=ff9040>Cockatrice</col>"));

        assertNull(MortimerTask.fromName(null));
        assertNull(MortimerTask.fromName(""));
        assertNull(MortimerTask.fromName("   "));
        assertNull(MortimerTask.fromName("Not A Real Task"));
    }

    @Test
    public void testRecommendedBlocksOrder()
    {
        List<MortimerTask> blocks = MortimerTask.getRecommendedBlocks();
        List<MortimerTask> expected = Arrays.asList(
                MortimerTask.VENATORS,
                MortimerTask.HYDRAS,
                MortimerTask.DRAKES,
                MortimerTask.TUROTH,
                MortimerTask.WARPED_CREATURES
        );

        assertEquals(expected, blocks);
        for (int i = 0; i < blocks.size(); i++)
        {
            assertEquals(i + 1, blocks.get(i).getBlockRank());
            assertTrue(blocks.get(i).isRecommendedBlock());
        }
        assertFalse(MortimerTask.SMOKE_DEVILS.isRecommendedBlock());
    }
}
