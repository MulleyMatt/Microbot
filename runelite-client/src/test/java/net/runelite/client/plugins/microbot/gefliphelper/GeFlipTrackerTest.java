package net.runelite.client.plugins.microbot.gefliphelper;

import com.google.gson.Gson;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipSizing;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.LiveItemPrice;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.OfferGuidance;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipStatus;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class GeFlipTrackerTest
{
    @Test
    public void testRemembersSellTargetAfterRotationAndClearsAfterSold()
    {
        GeFlipTracker tracker = new GeFlipTracker(null, new Gson());

        FlipCandidate quetzal = FlipCandidate.builder()
                .id(29307)
                .name("Quetzal feed")
                .buyPrice(1497)
                .sellPrice(2047)
                .profitEach(510)
                .buyLimit(100)
                .rank(1)
                .recommendedQuantity(66)
                .totalCost(98802)
                .totalProfit(33660)
                .build();
        FlipsSnapshot initialSnap = FlipsSnapshot.builder()
                .allCandidates(Collections.singletonList(quetzal))
                .sizing(FlipSizing.builder().budget(100_000.0).hours(1.0).build())
                .build();

        // 1. Place buy offer in slot 0
        GrandExchangeOffer buying = mockOffer(29307, GrandExchangeOfferState.BUYING, 0, 66, 1497, 0L);
        tracker.onGrandExchangeOfferChanged(0, buying, initialSnap, true);
        assertTrue(tracker.getActiveOfferItemIds().contains(29307));
        assertEquals(TrackedFlipStatus.BUYING, tracker.getTrackedFlip(29307).getStatus());

        // 2. Offer completes at avg 1,490 gp
        GrandExchangeOffer bought = mockOffer(29307, GrandExchangeOfferState.BOUGHT, 66, 66, 1497, 66L * 1490L);
        tracker.onGrandExchangeOfferChanged(0, bought, initialSnap, true);
        TrackedFlipPosition readyPos = tracker.getTrackedFlip(29307);
        assertEquals(TrackedFlipStatus.READY_TO_SELL, readyPos.getStatus());
        assertEquals(1490, readyPos.getActualAvgBuyPrice());

        // 3. Collect items -> slot becomes EMPTY, but item remains tracked READY_TO_SELL
        tracker.onGrandExchangeOfferChanged(0, mockOffer(0, GrandExchangeOfferState.EMPTY, 0, 0, 0, 0L), initialSnap, true);
        assertFalse(tracker.getActiveOfferItemIds().contains(29307));
        TrackedFlipPosition collected = tracker.getTrackedFlip(29307);
        assertNotNull(collected);
        assertEquals(-1, collected.getActiveSlot());
        assertEquals(TrackedFlipStatus.READY_TO_SELL, collected.getStatus());

        // 4. Item rotates OUT of top list; live price drops slightly below target
        FlipsSnapshot rotatedSnap = FlipsSnapshot.builder()
                .allCandidates(Collections.emptyList())
                .sizing(FlipSizing.builder().budget(100_000.0).hours(1.0).build())
                .build();
        tracker.applyLivePrices(Collections.singletonMap(29307, LiveItemPrice.builder()
                .itemId(29307)
                .name("Quetzal feed")
                .liveBuyPrice(1480)
                .liveSellPrice(1900)
                .build()));

        OfferGuidance sellGuidance = tracker.resolveOfferGuidance(29307, true, rotatedSnap);
        assertNotNull(sellGuidance);
        assertTrue(sellGuidance.isFromTrackedPosition());
        assertEquals(2047, sellGuidance.getTargetSellPrice());
        assertEquals(1490, sellGuidance.getTargetBuyPrice());
        assertEquals(Integer.valueOf(1900), sellGuidance.getLiveSellPrice());
        assertTrue(sellGuidance.isPriceMoved());
        assertFalse(sellGuidance.isMarginGone());

        // 5. List for sale -> SELLING
        GrandExchangeOffer selling = mockOffer(29307, GrandExchangeOfferState.SELLING, 0, 66, 2047, 0L);
        tracker.onGrandExchangeOfferChanged(1, selling, rotatedSnap, true);
        assertEquals(TrackedFlipStatus.SELLING, tracker.getTrackedFlip(29307).getStatus());
        assertEquals(1, tracker.getTrackedFlip(29307).getActiveSlot());

        // 6. Sold and collected with 0 left in inventory -> cleared
        GrandExchangeOffer sold = mockOffer(29307, GrandExchangeOfferState.SOLD, 66, 66, 2047, 66L * 2047L);
        tracker.onGrandExchangeOfferChanged(1, sold, rotatedSnap, true);
        tracker.updateInventoryCounts(Collections.emptyMap());
        tracker.onGrandExchangeOfferChanged(1, mockOffer(0, GrandExchangeOfferState.EMPTY, 0, 0, 0, 0L), rotatedSnap, true);
        assertNull(tracker.getTrackedFlip(29307));
    }

    @Test
    public void testJsonPersistenceRoundTrip()
    {
        Gson gson = new Gson();
        GeFlipTracker original = new GeFlipTracker(null, gson);
        original.trackManual(FlipCandidate.builder()
                .id(555)
                .name("Water rune")
                .buyPrice(4)
                .sellPrice(6)
                .recommendedQuantity(24700)
                .build());

        String json = original.toJson();

        GeFlipTracker restored = new GeFlipTracker(null, gson);
        restored.loadFromJson(json);
        TrackedFlipPosition pos = restored.getTrackedFlip(555);
        assertNotNull(pos);
        assertEquals("Water rune", pos.getItemName());
        assertEquals(4, pos.getTargetBuyPrice());
        assertEquals(6, pos.getTargetSellPrice());
        assertEquals(24700, pos.getTargetQuantity());
    }

    private static GrandExchangeOffer mockOffer(
            int itemId,
            GrandExchangeOfferState state,
            int sold,
            int total,
            int price,
            long spent)
    {
        GrandExchangeOffer offer = mock(GrandExchangeOffer.class);
        when(offer.getItemId()).thenReturn(itemId);
        when(offer.getState()).thenReturn(state);
        when(offer.getQuantitySold()).thenReturn(sold);
        when(offer.getTotalQuantity()).thenReturn(total);
        when(offer.getPrice()).thenReturn((long) price);
        when(offer.getSpent()).thenReturn(spent);
        return offer;
    }
}
