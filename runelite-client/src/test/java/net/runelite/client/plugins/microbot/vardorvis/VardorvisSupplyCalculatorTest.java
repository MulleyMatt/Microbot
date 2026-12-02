package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Varbits;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class VardorvisSupplyCalculatorTest
{
    @Test
    public void testDefaultQuestAndCustomSupplyRequirements()
    {
        VardorvisConfig defaultConfig = new VardorvisConfig() {};
        List<VardorvisSupplyCalculator.SupplyRequirement> reqs =
                VardorvisSupplyCalculator.buildRequirements(defaultConfig);

        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.XERIC_TALISMAN && !r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEDIVINECOMBAT && r.getSingleTripQuantity() == 1));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE2RESTORE && r.getSingleTripQuantity() == 3));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.ANGLERFISH && r.getSingleTripQuantity() == 12));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.TBWT_COOKED_KARAMBWAN && r.getSingleTripQuantity() == 6));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEHAEMOSTATICDRESSING));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BOOK_OF_THE_DEAD));

        VardorvisConfig thrallAndBleedConfig = new VardorvisConfig()
        {
            @Override
            public int saradominBrewCount()
            {
                return 2;
            }

            @Override
            public boolean includeHaemostaticDressing()
            {
                return true;
            }

            @Override
            public boolean prepArceuusThralls()
            {
                return true;
            }
        };

        List<VardorvisSupplyCalculator.SupplyRequirement> fullReqs =
                VardorvisSupplyCalculator.buildRequirements(thrallAndBleedConfig);
        assertTrue(fullReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEPOTIONOFSARADOMIN && r.getSingleTripQuantity() == 2));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEHAEMOSTATICDRESSING && r.getSingleTripQuantity() == 1));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BOOK_OF_THE_DEAD && !r.isTradeable()));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BH_RUNE_POUCH && !r.isTradeable()));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getRuneType() == Runes.FIRE));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getRuneType() == Runes.BLOOD));
        assertTrue(fullReqs.stream().anyMatch(r -> r.getRuneType() == Runes.COSMIC));
    }

    @Test
    public void testEvaluateSuppliesRunePouchAndTradeableFiltering()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer equip = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INVENTORY)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.EQUIPMENT)).thenReturn(equip);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.ANGLERFISH, 12),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 6)
        });
        when(equip.getItems()).thenReturn(new Item[]{
                new Item(ItemID.XERIC_TALISMAN, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 5),
                new Item(ItemID._4DOSE2RESTORE, 2)
        });

        // Rune pouch holds Fire, Blood, Cosmic runes
        when(client.getVarbitValue(Varbits.RUNE_POUCH_RUNE1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(Varbits.RUNE_POUCH_AMOUNT1)).thenReturn(500);
        when(client.getVarbitValue(Varbits.RUNE_POUCH_RUNE2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(Varbits.RUNE_POUCH_AMOUNT2)).thenReturn(200);
        when(client.getVarbitValue(Varbits.RUNE_POUCH_RUNE3)).thenReturn(Runes.COSMIC.getId());
        when(client.getVarbitValue(Varbits.RUNE_POUCH_AMOUNT3)).thenReturn(100);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public int batchCount()
            {
                return 2;
            }

            @Override
            public boolean prepArceuusThralls()
            {
                return true;
            }
        };

        VardorvisSupplyCalculator calc = new VardorvisSupplyCalculator(client, config);
        List<VardorvisSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();
        assertFalse(statuses.isEmpty());

        // Bank filter should exclude carried Anglerfish/Karambwans/Xeric's talisman/Rune pouch,
        // and include missing House tab, Divine super combat, Super restore, Book of the dead
        Set<Integer> missingBank = calc.getMissingBankItemIds();
        assertFalse(missingBank.contains(ItemID.ANGLERFISH));
        assertFalse(missingBank.contains(ItemID.XERIC_TALISMAN));
        assertTrue(missingBank.contains(ItemID.POH_TABLET_TELEPORTTOHOUSE));
        assertTrue(missingBank.contains(ItemID._4DOSEDIVINECOMBAT));
        assertTrue(missingBank.contains(ItemID._4DOSE2RESTORE));
        assertTrue(missingBank.contains(ItemID.BOOK_OF_THE_DEAD));

        // GE filter (batch = 2): requires 6 Super restores (owns 2), 24 Anglerfish (owns 12), 2 Divine super combat (owns 0).
        // Untradeable Book of the dead must NEVER be in GE missing IDs.
        Set<Integer> missingGe = calc.getMissingTradeableItemIds();
        assertTrue(missingGe.contains(ItemID._4DOSEDIVINECOMBAT));
        assertTrue(missingGe.contains(ItemID._4DOSE2RESTORE));
        assertTrue(missingGe.contains(ItemID.ANGLERFISH));
        assertFalse(missingGe.contains(ItemID.POH_TABLET_TELEPORTTOHOUSE)); // owns 5 >= 2
        assertFalse(missingGe.contains(ItemID.BOOK_OF_THE_DEAD));
    }
}
