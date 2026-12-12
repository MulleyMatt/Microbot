package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class FortisSupplyCalculatorTest
{
    @Test
    public void testUserLoadoutVariantsRunePouchAndOptionalSanfew()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        // Worn: Crwys Crystal legs, Fire cape, Barrows gloves, Aranea boots, NMZ Berserker ring, Unholy blessing, Bowfa Crwys, Crystal helm/body Crwys, Anguish
        when(worn.getItems()).thenReturn(new Item[]{
                new Item(ItemID.CRYSTAL_HELMET_CRWYS, 1),
                new Item(ItemID.TZHAAR_CAPE_FIRE, 1),
                new Item(ItemID.ZENYTE_NECKLACE_ENCHANTED, 1),
                new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1),
                new Item(ItemID.CRYSTAL_CHESTPLATE_CRWYS, 1),
                new Item(ItemID.CRYSTAL_PLATELEGS_CRWYS, 1),
                new Item(ItemID.HUNDRED_GAUNTLETS_LEVEL_10, 1),
                new Item(ItemID.ARANEA_BOOTS, 1),
                new Item(ItemID.NZONE_BERZERKER_RING, 1),
                new Item(ItemID.BLESSING_ZAMORAK, 1)
        });

        // Inv: Serp helm, Eclipse moon, Fury, Fang, Tentacle, Ghommal Avernic, Sang staff, Book of the dead, Divine rune pouch, 1 SCB, 1 Ranging, 4 brews, 6 restores
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SERPENTINE_HELM_CHARGED, 1),
                new Item(ItemID.ECLIPSE_MOON_CHESTPLATE_DEGRADED, 1),
                new Item(ItemID.ENCHANTED_ONYX_AMULET, 1),
                new Item(ItemID.OSMUMTENS_FANG, 1),
                new Item(ItemID.ABYSSAL_TENTACLE, 1),
                new Item(ItemID.INFERNAL_DEFENDER_GHOMMAL_5, 1),
                new Item(ItemID.SANGUINESTI_STAFF, 1),
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID._4DOSEDIVINECOMBAT, 1),
                new Item(ItemID._4DOSEDIVINERANGE, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 4),
                new Item(ItemID._4DOSE2RESTORE, 6)
        });

        // Rune pouch holds Fire, Blood, Death, Soul; loose Cosmic runes in bank only
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(500);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(500);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.DEATH.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(500);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(Runes.SOUL.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(500);

        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.COSMICRUNE, 200)
        });

        FortisColosseumConfig config = new FortisColosseumConfig() {};
        FortisSupplyCalculator calc = new FortisSupplyCalculator(client, config);

        Set<Integer> missingBank = calc.getMissingBankItemIds();
        Set<Integer> missingGe = calc.getMissingTradeableItemIds();

        // Only Cosmic runes should be missing from inventory (and they are in bank, so nothing missing for GE!)
        assertTrue(missingBank.contains(ItemID.COSMICRUNE));
        assertFalse(missingBank.contains(ItemID.CRYSTAL_HELMET_CRWYS));
        assertFalse(missingBank.contains(ItemID.SANFEW_SALVE_4_DOSE));
        assertTrue(missingGe.isEmpty());
    }
}
