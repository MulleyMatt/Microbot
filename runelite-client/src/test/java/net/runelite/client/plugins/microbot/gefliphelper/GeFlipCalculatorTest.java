package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipSizing;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.PromptKind;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class GeFlipCalculatorTest
{
    @Test
    public void testParseRuneScapeNumber()
    {
        assertEquals(Long.valueOf(725_000L), GeFlipCalculator.parseRuneScapeNumber("725k"));
        assertEquals(Long.valueOf(2_500_000L), GeFlipCalculator.parseRuneScapeNumber("2.5m"));
        assertEquals(Long.valueOf(1_000_000_000L), GeFlipCalculator.parseRuneScapeNumber("1b"));
        assertEquals(Long.valueOf(500_000L), GeFlipCalculator.parseRuneScapeNumber("500,000 gp"));
        assertNull(GeFlipCalculator.parseRuneScapeNumber(""));
        assertNull(GeFlipCalculator.parseRuneScapeNumber("abc"));
    }

    @Test
    public void testNormalizeCashQueryParam()
    {
        assertEquals("10m", GeFlipCalculator.normalizeCashQueryParam("10M"));
        assertEquals("any", GeFlipCalculator.normalizeCashQueryParam("any"));
        assertEquals("725000", GeFlipCalculator.normalizeCashQueryParam("725k"));
        assertEquals("100m", GeFlipCalculator.normalizeCashQueryParam("5000")); // below 10k floor
        assertEquals("100m", GeFlipCalculator.normalizeCashQueryParam("invalid"));
        assertEquals("725k", GeFlipCalculator.formatCashLabel("725000"));
        assertEquals("Any", GeFlipCalculator.formatCashLabel("any"));
    }

    @Test
    public void testTaxAndProfitParityWithSite()
    {
        // Under 50 gp tax floor
        assertEquals(0, GeFlipCalculator.calculateTax(49, 29458));
        assertEquals(2, GeFlipCalculator.calculateProfit(6, 4, 555)); // Water rune 4 -> 6

        // Normal 2% tax
        assertEquals(2, GeFlipCalculator.calculateTax(123, 29458)); // Adamant seeds
        assertEquals(32, GeFlipCalculator.calculateProfit(123, 89, 29458));

        // Max tax cap at 5m
        assertEquals(5_000_000, GeFlipCalculator.calculateTax(500_000_000, 12510));

        // Tax-exempt items (Old school bond = 13190, Hammer = 2347)
        assertEquals(0, GeFlipCalculator.calculateTax(15_000_000, 13190));
        assertEquals(0, GeFlipCalculator.calculateTax(100, 2347));
    }

    @Test
    public void testQuantityMathParityWith725kLiveApi()
    {
        // From live API: budget = 107782.4354171753, hours = 1
        FlipSizing sizing = FlipSizing.builder().budget(107_782.4354171753).hours(1.0).build();

        // Adamant seeds: buy 89, limit 18000, sideVolume 108541, blocks 288/288
        // cashCap = floor(107782.43 / 89) = 1211, marketCap = estimateCount((108541/24)*0.5) = 2200 -> 1211
        assertEquals(1211, GeFlipCalculator.computeFlipQuantity(89, 18000, 108541, 288, 288, sizing));

        // Quetzal feed: buy 1497, limit 100, sideVolume 5258, blocks 269/286
        // cashCap = floor(107782.4354 / 1497) = 71 (71.99895...), limit = 100, marketCap = 100 -> 71
        assertEquals(71, GeFlipCalculator.computeFlipQuantity(1497, 100, 5258, 269, 286, sizing));

        // Armadyl chaps: buy 91134, limit 8, sideVolume 136, blocks 55/80
        // cashCap = 1, limit = 8, marketCap = 2 -> 1
        assertEquals(1, GeFlipCalculator.computeFlipQuantity(91134, 8, 136, 55, 80, sizing));
    }

    @Test
    public void testFormatAbbreviatedAndSignedGp()
    {
        assertEquals("99", GeFlipCalculator.formatAbbreviated(99));
        assertEquals("1.11k", GeFlipCalculator.formatAbbreviated(1112));
        assertEquals("98.8k", GeFlipCalculator.formatAbbreviated(98802));
        assertEquals("+49.5k", GeFlipCalculator.formatSignedGp(49500));
        assertEquals("-1.25m", GeFlipCalculator.formatSignedGp(-1_250_000));
    }

    @Test
    public void testSelectVisiblePicksHidesActiveOffersAndBackfills()
    {
        List<FlipCandidate> ranked = Arrays.asList(
                candidate(1, "One"),
                candidate(2, "Two"),
                candidate(3, "Three"),
                candidate(4, "Four")
        );
        Set<Integer> active = new HashSet<>(Collections.singletonList(2));

        List<FlipCandidate> visible = GeFlipCalculator.selectVisiblePicks(ranked, active, true, 2);
        assertEquals(2, visible.size());
        assertEquals(1, visible.get(0).getId());
        assertEquals(1, visible.get(0).getRank());
        assertEquals(3, visible.get(1).getId());
        assertEquals(2, visible.get(1).getRank());

        List<FlipCandidate> unfiltered = GeFlipCalculator.selectVisiblePicks(ranked, active, false, 2);
        assertEquals(2, unfiltered.size());
        assertEquals(2, unfiltered.get(1).getId());
    }

    @Test
    public void testClassifyPrompt()
    {
        assertEquals(PromptKind.PRICE, GeFlipCalculator.classifyPrompt("Set a price for each item:"));
        assertEquals(PromptKind.QUANTITY, GeFlipCalculator.classifyPrompt("How many do you wish to buy?"));
        assertEquals(PromptKind.QUANTITY, GeFlipCalculator.classifyPrompt("Enter quantity:"));
        assertEquals(PromptKind.NONE, GeFlipCalculator.classifyPrompt("What would you like to search for?"));
        assertEquals(PromptKind.NONE, GeFlipCalculator.classifyPrompt(null));
    }

    private static FlipCandidate candidate(int id, String name)
    {
        return FlipCandidate.builder()
                .id(id)
                .name(name)
                .buyPrice(100)
                .sellPrice(120)
                .profitEach(18)
                .buyLimit(1000)
                .rank(id)
                .recommendedQuantity(10)
                .totalCost(1000)
                .totalProfit(180)
                .build();
    }
}
