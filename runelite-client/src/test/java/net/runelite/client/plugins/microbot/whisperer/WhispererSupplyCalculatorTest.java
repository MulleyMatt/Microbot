package net.runelite.client.plugins.microbot.whisperer;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class WhispererSupplyCalculatorTest
{
    @Test
    public void testDefaultArceuusAndAlternateSpellbookRequirements()
    {
        WhispererConfig defaultConfig = new WhispererConfig() {};
        List<WhispererSupplyCalculator.SupplyRequirement> reqs =
                WhispererSupplyCalculator.buildRequirements(defaultConfig);

        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BLACKSTONE_FRAGMENT && !r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.TELETAB_MIND_ALTAR && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEFORGOTTENBREW && r.getSingleTripQuantity() == 1));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE2RESTORE && r.getSingleTripQuantity() == 6));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.ANGLERFISH && r.getSingleTripQuantity() == 8));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.TBWT_COOKED_KARAMBWAN && r.getSingleTripQuantity() == 4));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BOOK_OF_THE_DEAD && !r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BH_RUNE_POUCH && !r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.FIRE && r.getSingleTripQuantity() == 100));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.BLOOD && r.getSingleTripQuantity() == 50));
        assertTrue(reqs.stream().anyMatch(r -> r.getRuneType() == Runes.COSMIC && r.getSingleTripQuantity() == 20));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB));

        WhispererConfig awakenedStandard = new WhispererConfig()
        {
            @Override
            public TravelMethod travelMethod()
            {
                return TravelMethod.RING_OF_SHADOWS;
            }

            @Override
            public MagicBoostType magicBoostType()
            {
                return MagicBoostType.SATURATED_HEART;
            }

            @Override
            public SoulsWeaponSwitch soulsWeaponSwitch()
            {
                return SoulsWeaponSwitch.VENATOR_BOW;
            }

            @Override
            public SpellbookPrep spellbookPrep()
            {
                return SpellbookPrep.STANDARD_EARTH;
            }

            @Override
            public boolean includeAwakenersOrb()
            {
                return true;
            }
        };

        List<WhispererSupplyCalculator.SupplyRequirement> customReqs =
                WhispererSupplyCalculator.buildRequirements(awakenedStandard);
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.RING_OF_SHADOWS && !r.isTradeable()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.SATURATED_HEART && !r.isTradeable()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.VENATOR_BOW && r.isTradeable()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB && r.isTradeable()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getRuneType() == Runes.EARTH && r.getSingleTripQuantity() == 400));
        assertTrue(customReqs.stream().anyMatch(r -> r.getRuneType() == Runes.WRATH && r.getSingleTripQuantity() == 100));
    }

    @Test
    public void testEvaluateSuppliesWithRunePouchAndBankVsGeMissingIds()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.BLACKSTONE_FRAGMENT_ACTIVE, 1),
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID._4DOSE2RESTORE, 6)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.ANGLERFISH, 10),
                new Item(ItemID.TELETAB_MIND_ALTAR, 5)
        });

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(null);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        // Rune pouch holds Fire + Blood + Cosmic runes
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(150);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.COSMIC.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(80);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(0);

        WhispererConfig config = new WhispererConfig()
        {
            @Override
            public int batchCount()
            {
                return 2;
            }
        };

        WhispererSupplyCalculator calculator = new WhispererSupplyCalculator(client, config);
        List<WhispererSupplyCalculator.SupplyStatus> statuses = calculator.evaluateSupplies();
        assertFalse(statuses.isEmpty());

        // Bank filter shows items missing from inventory (Anglerfish, Mind altar tab, House tab, Forgotten brew, Karambwan)
        // Does NOT show Blackstone fragment, Book of the Dead, Rune pouch, Super restore, or runes already in pouch!
        Set<Integer> missingBankIds = calculator.getMissingBankItemIds();
        assertFalse(missingBankIds.contains(ItemID.BLACKSTONE_FRAGMENT));
        assertFalse(missingBankIds.contains(ItemID.BOOK_OF_THE_DEAD));
        assertFalse(missingBankIds.contains(ItemID._4DOSE2RESTORE));
        assertFalse(missingBankIds.contains(ItemID.FIRERUNE));
        assertTrue(missingBankIds.contains(ItemID.ANGLERFISH));
        assertTrue(missingBankIds.contains(ItemID.TELETAB_MIND_ALTAR));

        // GE filter with batch=2 needs 16 Anglerfish (only 10 in bank) -> Anglerfish IS missing for GE,
        // Mind altar tab needs 2 (5 in bank) -> NOT missing for GE!
        Set<Integer> missingGeIds = calculator.getMissingTradeableItemIds();
        assertTrue(missingGeIds.contains(ItemID.ANGLERFISH));
        assertTrue(missingGeIds.contains(ItemID.TBWT_COOKED_KARAMBWAN));
        assertTrue(missingGeIds.contains(ItemID._4DOSEFORGOTTENBREW));
        assertFalse(missingGeIds.contains(ItemID.TELETAB_MIND_ALTAR));
        assertEquals(6, statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID._4DOSE2RESTORE)
                .findFirst()
                .get()
                .getCarriedQuantity());
    }
}
