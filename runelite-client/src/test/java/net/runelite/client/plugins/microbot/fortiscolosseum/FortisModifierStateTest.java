package net.runelite.client.plugins.microbot.fortiscolosseum;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class FortisModifierStateTest
{
    @Test
    public void testFirstQuiverModifierRatingsAndSynergies()
    {
        FortisModifierState empty = FortisModifierState.EMPTY;

        assertEquals(
                FortisModifierState.ModifierTier.RECOMMENDED,
                FortisModifierState.rateModifierOffer("Blasphemy (I)", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.RECOMMENDED,
                FortisModifierState.rateModifierOffer("Frailty (II)", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Frailty (III)", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Bees!", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Quartet", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Totemic", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Red Flag", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Mantimayhem (III)", empty, true).getTier()
        );

        // Serpentine helm / Noxious halberd upgrades Mantimayhem II to RECOMMENDED
        assertEquals(
                FortisModifierState.ModifierTier.RECOMMENDED,
                FortisModifierState.rateModifierOffer("Mantimayhem (II)", empty, true).getTier()
        );
        assertEquals(
                FortisModifierState.ModifierTier.SITUATIONAL,
                FortisModifierState.rateModifierOffer("Mantimayhem (II)", empty, false).getTier()
        );

        // Doom + Volatility synergy downgrades Volatility I/II to AVOID
        FortisModifierState withDoom = new FortisModifierState(0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0);
        assertEquals(
                FortisModifierState.ModifierTier.AVOID,
                FortisModifierState.rateModifierOffer("Volatility (I)", withDoom, true).getTier()
        );
    }

    @Test
    public void testWave1RankingAndDisplayNames()
    {
        List<FortisModifierState.RankedOffer> ranked = FortisModifierState.rankOffers(
                Arrays.asList("Blasphemy", "Relentless", "Frailty"),
                FortisModifierState.EMPTY,
                true
        );

        assertEquals(3, ranked.size());

        assertEquals(1, ranked.get(0).getRank());
        assertEquals(0, ranked.get(0).getSlotIndex());
        assertEquals("Left", ranked.get(0).getSlotLabel());
        assertEquals("Blasphemy I", ranked.get(0).getAdvice().getDisplayName());

        assertEquals(2, ranked.get(1).getRank());
        assertEquals(1, ranked.get(1).getSlotIndex());
        assertEquals("Mid", ranked.get(1).getSlotLabel());
        assertEquals("Relentless I", ranked.get(1).getAdvice().getDisplayName());

        assertEquals(3, ranked.get(2).getRank());
        assertEquals(2, ranked.get(2).getSlotIndex());
        assertEquals("Right", ranked.get(2).getSlotLabel());
        assertEquals("Frailty I", ranked.get(2).getAdvice().getDisplayName());

        assertEquals(
                "Mantimayhem II",
                FortisModifierState.rateModifierOffer("Mantimayhem (II)", FortisModifierState.EMPTY, true).getDisplayName()
        );
    }

    @Test
    public void testRankingWithAvoidOffersPutsRecommendedFirst()
    {
        List<FortisModifierState.RankedOffer> ranked = FortisModifierState.rankOffers(
                Arrays.asList("Bees!", "Frailty (III)", "Myopia (I)"),
                FortisModifierState.EMPTY,
                false
        );

        assertEquals(3, ranked.size());
        assertEquals("Myopia I", ranked.get(0).getAdvice().getDisplayName());
        assertEquals(1, ranked.get(0).getRank());
        assertEquals("Right", ranked.get(0).getSlotLabel());

        assertEquals("Frailty III", ranked.get(1).getAdvice().getDisplayName());
        assertEquals(2, ranked.get(1).getRank());

        assertEquals("Bees!", ranked.get(2).getAdvice().getDisplayName());
        assertEquals(3, ranked.get(2).getRank());
    }
}
