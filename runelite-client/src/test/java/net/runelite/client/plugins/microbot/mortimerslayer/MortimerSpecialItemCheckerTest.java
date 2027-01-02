package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ItemCheckStatus;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.RequirementSeverity;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.SpecialItemCheckResult;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MortimerSpecialItemCheckerTest
{
    @Test
    public void testCockatriceAndBasilisksRequireEquippedMirrorOrVShield()
    {
        for (MortimerTask task : Arrays.asList(MortimerTask.COCKATRICE, MortimerTask.BASILISKS))
        {
            List<SpecialItemCheckResult> missing = MortimerSpecialItemChecker.evaluate(
                    task, emptyIds(), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(1, missing.size());
            assertEquals(ItemCheckStatus.MISSING, missing.get(0).getStatus());
            assertEquals("MISSING", missing.get(0).getStatusBadge());
            assertEquals(RequirementSeverity.REQUIRED, missing.get(0).getRequirement().getSeverity());

            List<SpecialItemCheckResult> inInv = MortimerSpecialItemChecker.evaluate(
                    task, emptyIds(), emptyNames(), setOf(ItemID.SLAYER_MIRROR_SHIELD), emptyNames(), false);
            assertEquals(ItemCheckStatus.IN_INVENTORY_NEEDS_EQUIP, inInv.get(0).getStatus());
            assertEquals("Equip!", inInv.get(0).getStatusBadge());

            List<SpecialItemCheckResult> mirrorWorn = MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.SLAYER_MIRROR_SHIELD), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, mirrorWorn.get(0).getStatus());
            assertEquals("Equipped", mirrorWorn.get(0).getStatusBadge());

            List<SpecialItemCheckResult> vShieldWorn = MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.V_SHIELD), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, vShieldWorn.get(0).getStatus());
            assertEquals("Equipped", vShieldWorn.get(0).getStatusBadge());

            assertEquals("Mirror / V's shield", MortimerSpecialItemChecker.formatCompactRequiredSummary(task));
        }
    }

    @Test
    public void testHeadgearTasksAcceptSpecificItemOrAnySlayerHelm()
    {
        MortimerTask[] tasks = {
                MortimerTask.BANSHEES,
                MortimerTask.ABERRANT_SPECTRES,
                MortimerTask.DUST_DEVILS,
                MortimerTask.SMOKE_DEVILS
        };
        int[] specificIds = {
                ItemID.SLAYER_EARMUFFS,
                ItemID.SLAYER_NOSEPEG,
                ItemID.SLAYER_FACEMASK,
                ItemID.SLAYER_FACEMASK
        };

        for (int i = 0; i < tasks.length; i++)
        {
            MortimerTask task = tasks[i];
            int specificId = specificIds[i];

            List<SpecialItemCheckResult> specificWorn = MortimerSpecialItemChecker.evaluate(
                    task, setOf(specificId), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, specificWorn.get(0).getStatus());

            List<SpecialItemCheckResult> specificInv = MortimerSpecialItemChecker.evaluate(
                    task, emptyIds(), emptyNames(), setOf(specificId), emptyNames(), false);
            assertEquals(ItemCheckStatus.IN_INVENTORY_NEEDS_EQUIP, specificInv.get(0).getStatus());
            assertEquals("Equip!", specificInv.get(0).getStatusBadge());

            List<SpecialItemCheckResult> helmById = MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.SLAYER_HELM_I), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, helmById.get(0).getStatus());

            List<SpecialItemCheckResult> coloredHelmByName = MortimerSpecialItemChecker.evaluate(
                    task, emptyIds(), setOf("black slayer helmet (i)"), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, coloredHelmByName.get(0).getStatus());
            assertEquals("Equipped", coloredHelmByName.get(0).getStatusBadge());
        }
    }

    @Test
    public void testFinishersAndLeafWeaponsAllowInventoryOrEquipped()
    {
        assertEquals("In inv", MortimerSpecialItemChecker.evaluate(
                MortimerTask.ROCKSLUGS, emptyIds(), emptyNames(), setOf(ItemID.SLAYER_BAG_OF_SALT), emptyNames(), false)
                .get(0).getStatusBadge());
        assertEquals("Equipped", MortimerSpecialItemChecker.evaluate(
                MortimerTask.ROCKSLUGS, setOf(ItemID.OLAF2_BRINE_SABRE), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatusBadge());

        assertEquals("In inv", MortimerSpecialItemChecker.evaluate(
                MortimerTask.GARGOYLES, emptyIds(), emptyNames(), setOf(ItemID.SLAYER_ROCK_HAMMER), emptyNames(), false)
                .get(0).getStatusBadge());
        assertEquals("Equipped", MortimerSpecialItemChecker.evaluate(
                MortimerTask.GARGOYLES, setOf(ItemID.GRANITE_HAMMER), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatusBadge());

        for (MortimerTask task : Arrays.asList(MortimerTask.KURASK, MortimerTask.TUROTH))
        {
            assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.LEAFBLADED_BATTLEAXE), emptyNames(), emptyIds(), emptyNames(), false)
                    .get(0).getStatus());
            assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.SLAYER_BROAD_BOLT), emptyNames(), emptyIds(), emptyNames(), false)
                    .get(0).getStatus());
            assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.SLAYER_STAFF_ENCHANTED), emptyNames(), emptyIds(), emptyNames(), false)
                    .get(0).getStatus());
        }
    }

    @Test
    public void testCaveHorrorsWarpedVenatorsAndGryphons()
    {
        List<SpecialItemCheckResult> horrorResults = MortimerSpecialItemChecker.evaluate(
                MortimerTask.CAVE_HORRORS,
                setOf(ItemID.WITCHWOOD_ICON), emptyNames(),
                emptyIds(), setOf("bulls-eye lantern"),
                false);
        assertEquals(2, horrorResults.size());
        assertEquals(ItemCheckStatus.SATISFIED, horrorResults.get(0).getStatus());
        assertEquals("Equipped", horrorResults.get(0).getStatusBadge());
        assertEquals(ItemCheckStatus.SATISFIED, horrorResults.get(1).getStatus());
        assertEquals("In inv", horrorResults.get(1).getStatusBadge());

        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.WARPED_CREATURES, emptyIds(), emptyNames(), setOf(ItemID.CRYSTAL_CHIME), emptyNames(), false)
                .get(0).getStatus());

        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.VENATORS, setOf(ItemID.BLISTERWOOD_FLAIL), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatus());
        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.VENATORS, setOf(ItemID.HALLOWED_FLAIL), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatus());
        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.VENATORS, setOf(ItemID.SUNSPEAR), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatus());

        List<SpecialItemCheckResult> gryphonMissing = MortimerSpecialItemChecker.evaluate(
                MortimerTask.GRYPHONS, emptyIds(), emptyNames(), emptyIds(), emptyNames(), false);
        assertEquals(RequirementSeverity.RECOMMENDED, gryphonMissing.get(0).getRequirement().getSeverity());
        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.GRYPHONS, setOf(ItemID.TORTUGAN_SHIELD), emptyNames(), emptyIds(), emptyNames(), false)
                .get(0).getStatus());
    }

    @Test
    public void testKaruulmBootsDiaryAndPoisonRecommendedItems()
    {
        for (MortimerTask task : Arrays.asList(MortimerTask.DRAKES, MortimerTask.HYDRAS, MortimerTask.WYRMS))
        {
            List<SpecialItemCheckResult> diaryOk = MortimerSpecialItemChecker.evaluate(
                    task, emptyIds(), emptyNames(), emptyIds(), emptyNames(), true);
            assertEquals(ItemCheckStatus.SATISFIED, diaryOk.get(0).getStatus());
            assertEquals("Diary OK", diaryOk.get(0).getStatusBadge());

            List<SpecialItemCheckResult> bootsWorn = MortimerSpecialItemChecker.evaluate(
                    task, setOf(ItemID.BOOTS_OF_STONE), emptyNames(), emptyIds(), emptyNames(), false);
            assertEquals(ItemCheckStatus.SATISFIED, bootsWorn.get(0).getStatus());
            assertEquals("Equipped", bootsWorn.get(0).getStatusBadge());
        }

        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.CAVE_CRAWLERS, emptyIds(), emptyNames(), emptyIds(), setOf("superantipoison(4)"), false)
                .get(0).getStatus());
        assertEquals(ItemCheckStatus.SATISFIED, MortimerSpecialItemChecker.evaluate(
                MortimerTask.ARAXYTES, emptyIds(), emptyNames(), emptyIds(), setOf("extended anti-venom+(4)"), false)
                .get(0).getStatus());
    }

    @Test
    public void testTasksWithoutSpecialItemsReturnEmpty()
    {
        MortimerTask[] plainTasks = {
                MortimerTask.CRAWLING_HANDS,
                MortimerTask.BLOODVELDS,
                MortimerTask.NECHRYAELS,
                MortimerTask.ABYSSAL_DEMONS
        };
        for (MortimerTask task : plainTasks)
        {
            assertTrue(MortimerSpecialItemChecker.getRequirementsFor(task).isEmpty());
            assertNull(MortimerSpecialItemChecker.formatCompactRequiredSummary(task));
            assertNull(MortimerSpecialItemChecker.formatAllLabelsSummary(task));
        }
        assertNotNull(MortimerSpecialItemChecker.formatAllLabelsSummary(MortimerTask.CAVE_HORRORS));
    }

    private static Set<Integer> emptyIds()
    {
        return Collections.emptySet();
    }

    private static Set<String> emptyNames()
    {
        return Collections.emptySet();
    }

    @SafeVarargs
    private static <T> Set<T> setOf(T... values)
    {
        return new HashSet<>(Arrays.asList(values));
    }
}
