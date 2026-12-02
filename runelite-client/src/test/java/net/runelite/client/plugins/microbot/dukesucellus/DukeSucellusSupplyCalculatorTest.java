package net.runelite.client.plugins.microbot.dukesucellus;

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

public class DukeSucellusSupplyCalculatorTest
{
    @Test
    public void testDefaultAndExtendedRequirements()
    {
        DukeSucellusConfig defaultConfig = new DukeSucellusConfig() {};
        List<DukeSucellusSupplyCalculator.SupplyRequirement> reqs =
                DukeSucellusSupplyCalculator.buildRequirements(defaultConfig);

        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.WEISS_TELEPORT_BASALT && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE && r.isTradeable()));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEDIVINECOMBAT && r.getSingleTripQuantity() == 1));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE2RESTORE && r.getSingleTripQuantity() == 4));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSESTAMINA && r.getSingleTripQuantity() == 1));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.ANGLERFISH && r.getSingleTripQuantity() == 12));
        assertTrue(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.TBWT_COOKED_KARAMBWAN && r.getSingleTripQuantity() == 4));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BOOK_OF_THE_DEAD));
        assertFalse(reqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DRAGON_PICKAXE));

        DukeSucellusConfig customConfig = new DukeSucellusConfig()
        {
            @Override
            public TravelMethod travelMethod()
            {
                return TravelMethod.RING_OF_SHADOWS;
            }

            @Override
            public PickaxeType pickaxeType()
            {
                return PickaxeType.DRAGON_PICKAXE;
            }

            @Override
            public int prayerRegenCount()
            {
                return 1;
            }

            @Override
            public int saradominBrewCount()
            {
                return 3;
            }

            @Override
            public boolean includeAwakenersOrb()
            {
                return true;
            }

            @Override
            public boolean prepArceuusThralls()
            {
                return true;
            }
        };

        List<DukeSucellusSupplyCalculator.SupplyRequirement> customReqs =
                DukeSucellusSupplyCalculator.buildRequirements(customConfig);
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.RING_OF_SHADOWS && !r.isTradeable() && !r.isScalesWithBatch()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DRAGON_PICKAXE && r.isTradeable() && !r.isScalesWithBatch()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSE1PRAYER_REGENERATION && r.getSingleTripQuantity() == 1));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID._4DOSEPOTIONOFSARADOMIN && r.getSingleTripQuantity() == 3));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.DT2_AWAKENERS_ORB && r.getSingleTripQuantity() == 1));
        assertTrue(customReqs.stream().anyMatch(r -> r.getPrimaryItemId() == ItemID.BOOK_OF_THE_DEAD && !r.isTradeable()));
        assertTrue(customReqs.stream().anyMatch(r -> r.getRuneType() == Runes.FIRE && r.getSingleTripQuantity() == 100));
        assertTrue(customReqs.stream().anyMatch(r -> r.getRuneType() == Runes.BLOOD && r.getSingleTripQuantity() == 50));
        assertTrue(customReqs.stream().anyMatch(r -> r.getRuneType() == Runes.COSMIC && r.getSingleTripQuantity() == 20));
    }

    @Test
    public void testBatchScalingRunePouchAndTradeableFiltering()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer equip = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(equip);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.ANGLERFISH, 12),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 4)
        });
        when(equip.getItems()).thenReturn(new Item[]{
                new Item(ItemID.RING_OF_SHADOWS, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 5),
                new Item(ItemID._4DOSE2RESTORE, 3)
        });

        // Rune pouch holds 300 Fire, 150 Blood, 60 Cosmic
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(300);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(150);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.COSMIC.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(60);

        DukeSucellusConfig batchConfig = new DukeSucellusConfig()
        {
            @Override
            public int batchCount()
            {
                return 3;
            }

            @Override
            public TravelMethod travelMethod()
            {
                return TravelMethod.RING_OF_SHADOWS;
            }

            @Override
            public PickaxeType pickaxeType()
            {
                return PickaxeType.DRAGON_PICKAXE;
            }

            @Override
            public boolean prepArceuusThralls()
            {
                return true;
            }
        };

        DukeSucellusSupplyCalculator calc = new DukeSucellusSupplyCalculator(client, batchConfig);
        List<DukeSucellusSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();

        DukeSucellusSupplyCalculator.SupplyStatus ringStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.RING_OF_SHADOWS)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(1, ringStatus.getRequiredForBatch());
        assertEquals(1, ringStatus.getCarriedQuantity());
        assertTrue(ringStatus.isReadyInInventory());

        DukeSucellusSupplyCalculator.SupplyStatus pickaxeStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.DRAGON_PICKAXE)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(1, pickaxeStatus.getRequiredForBatch());
        assertEquals(1, pickaxeStatus.getMissingFromTotalOwned());

        DukeSucellusSupplyCalculator.SupplyStatus fireStatus = statuses.stream()
                .filter(s -> s.getRequirement().getRuneType() == Runes.FIRE)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(300, fireStatus.getCarriedQuantity());
        assertEquals(300, fireStatus.getRequiredForBatch());
        assertEquals(0, fireStatus.getMissingFromTotalOwned());

        DukeSucellusSupplyCalculator.SupplyStatus anglerStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID.ANGLERFISH)
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(36, anglerStatus.getRequiredForBatch());
        assertEquals(24, anglerStatus.getMissingFromTotalOwned());

        Set<Integer> missingTradeable = calc.getMissingTradeableItemIds();
        assertTrue(missingTradeable.contains(ItemID.ANGLERFISH));
        assertTrue(missingTradeable.contains(ItemID.DRAGON_PICKAXE));
        assertFalse(missingTradeable.contains(ItemID.POH_TABLET_TELEPORTTOHOUSE)); // 5 >= 3
        assertFalse(missingTradeable.contains(ItemID.BOOK_OF_THE_DEAD)); // untradeable
        assertFalse(missingTradeable.contains(Runes.FIRE.getItemId())); // 300 >= 300
    }
}
