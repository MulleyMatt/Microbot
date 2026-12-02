package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperRunePouchUtilTest
{
    @Test
    public void testCountsLooseComboAndRunePouchSlots()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer equip = mock(ItemContainer.class);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.FIRERUNE, 25),
                new Item(ItemID.LAVARUNE, 40)
        });
        when(equip.getItems()).thenReturn(new Item[0]);

        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(100);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(60);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.COSMIC.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(30);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(0);

        assertTrue(HelperRunePouchUtil.hasRunePouch(inv, equip));
        assertEquals(165, HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.FIRE));
        assertEquals(40, HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.EARTH));
        assertEquals(60, HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.BLOOD));
        assertEquals(30, HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.COSMIC));
    }

    @Test
    public void testIgnoresRunePouchVarbitsWhenNoPouchCarried()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer equip = mock(ItemContainer.class);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.FIRERUNE, 15)
        });
        when(equip.getItems()).thenReturn(new Item[0]);

        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(500);

        assertFalse(HelperRunePouchUtil.hasRunePouch(inv, equip));
        assertEquals(15, HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.FIRE));
    }
}
