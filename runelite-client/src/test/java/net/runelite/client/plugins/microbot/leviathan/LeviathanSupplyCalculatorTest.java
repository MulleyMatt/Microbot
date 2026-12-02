package net.runelite.client.plugins.microbot.leviathan;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LeviathanSupplyCalculatorTest
{
    @Test
    public void testDefaultAndAwakenedShadowBarrageRequirements()
    {
        LeviathanConfig defaultConfig = new LeviathanConfig() {};
        List<LeviathanSupplyCalculator.SupplyRequirement> reqs =
                LeviathanSupplyCalculator.buildRequirements(defaultConfig);

        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.GOTR_AMULET_OF_THE_EYE && !r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEDIVINERANGE && r.getSingleTripQuantity() == 1));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE2RESTORE && r.getSingleTripQuantity() == 4));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.ANGLERFISH && r.getSingleTripQuantity() == 12));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.TBWT_COOKED_KARAMBWAN && r.getSingleTripQuantity() == 4));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DIVINE_RUNE_POUCH && !r.isTradeable()));

        // Default Shadow Rush x 15 casts = 15 Air, 30 Chaos, 30 Death, 15 Soul
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.AIR && r.getSingleTripQuantity() == 15));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.CHAOS && r.getSingleTripQuantity() == 30));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.DEATH && r.getSingleTripQuantity() == 30));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.SOUL && r.getSingleTripQuantity() == 15));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB));

        LeviathanConfig awakenedConfig = new LeviathanConfig()
        {
            @Override
            public TravelMethod travelMethod()
            {
                return TravelMethod.RING_OF_SHADOWS;
            }

            @Override
            public BoostPotionType boostPotion()
            {
                return BoostPotionType.DIVINE_BASTION;
            }

            @Override
            public StaminaPotionType staminaPotion()
            {
                return StaminaPotionType.EXTENDED_STAMINA;
            }

            @Override
            public boolean includeAwakenersOrb()
            {
                return true;
            }

            @Override
            public ShadowSpellTier shadowSpellTier()
            {
                return ShadowSpellTier.SHADOW_BARRAGE;
            }

            @Override
            public int shadowSpellCasts()
            {
                return 10;
            }
        };

        List<LeviathanSupplyCalculator.SupplyRequirement> awakenedReqs =
                LeviathanSupplyCalculator.buildRequirements(awakenedConfig);
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.RING_OF_SHADOWS && !r.isTradeable()));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEDIVINEBASTION));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE2STAMINA));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB && r.getSingleTripQuantity() == 1));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getRuneType() == Runes.AIR && r.getSingleTripQuantity() == 40));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getRuneType() == Runes.BLOOD && r.getSingleTripQuantity() == 20));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getRuneType() == Runes.DEATH && r.getSingleTripQuantity() == 40));
        assertTrue(awakenedReqs.stream().anyMatch(r -> r.getRuneType() == Runes.SOUL && r.getSingleTripQuantity() == 30));
    }

    @Test
    public void testEvaluateSuppliesRunePouchSpellbookAndTradeableFiltering()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer equip = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(equip);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ANCIENT.getValue());

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.ANGLERFISH, 12),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 4)
        });
        when(equip.getItems()).thenReturn(new Item[]{
                new Item(ItemID.GOTR_AMULET_OF_THE_EYE_RED, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 5),
                new Item(ItemID._4DOSE2RESTORE, 3)
        });

        // Rune pouch holds Air, Chaos, Death, Soul runes for Shadow Rush
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.AIR.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(500);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.CHAOS.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(300);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.DEATH.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(Runes.SOUL.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(150);

        LeviathanConfig config = new LeviathanConfig()
        {
            @Override
            public int batchCount()
            {
                return 2;
            }
        };

        LeviathanSupplyCalculator calc = new LeviathanSupplyCalculator(client, config);
        assertTrue(calc.isAncientSpellbookActive());

        List<LeviathanSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();
        assertFalse(statuses.isEmpty());

        // Amulet of the eye (red variant) is carried in equipment and counts as ready
        LeviathanSupplyCalculator.SupplyStatus travelStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.GOTR_AMULET_OF_THE_EYE)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertTrue(travelStatus.isReadyInInventory());
        assertEquals(0, travelStatus.getMissingFromTotalOwned());

        // Missing bank filter includes Divine ranging & Super restore(4), excludes carried food & runes
        Set<Integer> missingBank = calc.getMissingBankItemIds();
        assertTrue(missingBank.contains(ItemID._4DOSEDIVINERANGE));
        assertTrue(missingBank.contains(ItemID._4DOSE2RESTORE));
        assertFalse(missingBank.contains(ItemID.ANGLERFISH));
        assertFalse(missingBank.contains(Runes.DEATH.getItemId()));

        // Missing tradeable GE filter for batch=2 needs Anglerfish (12 vs 24), Karambwan (4 vs 8), Restore (3 vs 8), Ranging (0 vs 2)
        // House tab has 5 in bank >= 2 required, so it is NOT missing at GE
        Set<Integer> missingGe = calc.getMissingTradeableItemIds();
        assertTrue(missingGe.contains(ItemID._4DOSEDIVINERANGE));
        assertTrue(missingGe.contains(ItemID._4DOSE2RESTORE));
        assertTrue(missingGe.contains(ItemID.ANGLERFISH));
        assertTrue(missingGe.contains(ItemID.TBWT_COOKED_KARAMBWAN));
        assertFalse(missingGe.contains(ItemID.POH_TABLET_TELEPORTTOHOUSE));
        assertFalse(missingGe.contains(ItemID.GOTR_AMULET_OF_THE_EYE));
    }
}
