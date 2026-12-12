package net.runelite.client.plugins.microbot.fortiscolosseum;

import org.junit.Test;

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
}
