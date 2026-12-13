package net.runelite.client.plugins.microbot.doom;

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

public class DoomSupplyCalculatorTest
{
    @Test
    public void testBatchScalingCarriedCountingAndMissingGeItems()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID.ANGLERFISH, 2)
        });
        when(worn.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SCORCHING_BOW, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.ANGLERFISH, 6),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 12)
        });

        // Rune pouch holds Death, Blood, Soul, Fire runes
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.DEATH.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.SOUL.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(500);

        DoomConfig config = new DoomConfig()
        {
            @Override
            public int tripBatchCount()
            {
                return 3;
            }
        };

        DoomSupplyCalculator calc = new DoomSupplyCalculator(client, config);
        List<DoomSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();
        assertFalse(statuses.isEmpty());

        DoomSupplyCalculator.SupplyStatus bowStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.SCORCHING_BOW)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertTrue(bowStatus.isReadyInInventory());
        assertEquals(0, bowStatus.getMissingFromTotalOwned());

        // Anglerfish: 4 per trip * 3 batch = 12 required; carried 2 + bank 6 = 8 -> missing 4
        DoomSupplyCalculator.SupplyStatus foodStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.ANGLERFISH)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(2, foodStatus.getCarriedQuantity());
        assertEquals(8, foodStatus.getTotalOwnedWithBank());
        assertEquals(12, foodStatus.getRequiredForBatch());
        assertEquals(4, foodStatus.getMissingFromTotalOwned());

        Set<Integer> geMissing = calc.getMissingTradeableItemIds();
        assertTrue(geMissing.contains(ItemID.ANGLERFISH));
        assertTrue(geMissing.contains(ItemID._4DOSEPOTIONOFSARADOMIN)); // 6 * 3 = 18 > 12 in bank
        assertFalse(geMissing.contains(ItemID.SCORCHING_BOW));
        assertFalse(geMissing.contains(ItemID.DEATHRUNE)); // 200 in pouch >= 50 * 3
    }
}
