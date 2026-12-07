package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import org.junit.Test;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SailingSupplyCalculatorTest
{
    @Test
    public void testPhase3TrialBasicsExactRecipesAndPartialHullParts()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};
        SailingSnapshot snap = SailingSnapshot.builder()
                .sailingLevel(31)
                .constructionLevel(23)
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .hasRaft(true)
                .hasSkiff(true)
                .build();

        List<SailingSupplyCalculator.SupplyRequirement> full =
                SailingSupplyCalculator.computeRequirements(snap, SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, cfg, 0);

        assertEquals(3, qtyFor(full, ItemID.PLANK_OAK));
        assertEquals(6, qtyFor(full, ItemID.IRON_BAR));
        assertEquals(10, qtyFor(full, ItemID.OAK_LOGS));
        assertEquals(40, qtyFor(full, ItemID.NAILS_IRON));
        assertEquals(5, qtyFor(full, ItemID.BOLT_OF_LINEN));
        assertEquals(50, qtyFor(full, ItemID.PLANK_TEAK));
        assertEquals(300, qtyFor(full, ItemID.NAILS));
        assertEquals(20, qtyFor(full, ItemID.SWAMP_TAR));
        assertEquals(5, qtyFor(full, ItemID.LEAD_BAR));
        assertEquals(1, qtyFor(full, ItemID.POH_SAW));
        assertEquals(1, qtyFor(full, ItemID.HAMMER));

        // 4 Teak hull parts owned -> only 30 Teak planks still needed
        List<SailingSupplyCalculator.SupplyRequirement> partial =
                SailingSupplyCalculator.computeRequirements(snap, SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, cfg, 4);
        assertEquals(30, qtyFor(partial, ItemID.PLANK_TEAK));
    }

    @Test
    public void testPhase5RecipesAndWindCatcher()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};
        SailingSnapshot jubblyPrep = SailingSnapshot.builder()
                .sailingLevel(55)
                .constructionLevel(47)
                .hasSkiff(true)
                .skiffSteeringTier(1)
                .skiffSailTier(1)
                .skiffHullTier(2)
                .build();

        List<SailingSupplyCalculator.SupplyRequirement> prepReqs =
                SailingSupplyCalculator.computeRequirements(jubblyPrep, SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP, cfg, 0);
        assertEquals(8, qtyFor(prepReqs, ItemID.PLANK_TEAK));
        assertEquals(32, qtyFor(prepReqs, ItemID.NAILS));
        assertEquals(6, qtyFor(prepReqs, ItemID.RELICYMS_BALM4));
        assertEquals(3, qtyFor(prepReqs, ItemID.PLANK_MAHOGANY));
        assertEquals(6, qtyFor(prepReqs, ItemID.MITHRIL_BAR));
        assertEquals(4125, qtyFor(prepReqs, ItemID.COINS));

        SailingSnapshot windSnap = jubblyPrep.toBuilder()
                .skiffSteeringTier(3)
                .skiffHasInoculationStation(true)
                .jubblySwordfishCleared(true)
                .jubblySharkCleared(true)
                .build();
        List<SailingSupplyCalculator.SupplyRequirement> windReqs =
                SailingSupplyCalculator.computeRequirements(windSnap, SailingRouteStep.BUILD_WIND_CATCHER, cfg, 0);
        assertEquals(4, qtyFor(windReqs, ItemID.PLANK_TEAK));
        assertEquals(16, qtyFor(windReqs, ItemID.NAILS));
        assertEquals(8, qtyFor(windReqs, ItemID.STEEL_BAR));
        assertEquals(4, qtyFor(windReqs, ItemID.LEAD_BAR));
        assertEquals(10000, qtyFor(windReqs, ItemID.AIRRUNE));
        assertEquals(1, qtyFor(windReqs, ItemID.CAPTURED_WIND_MOTE));
    }

    @Test
    public void testAllRemainingAggregationAndGeUntradeableFiltering()
    {
        SailingHelperConfig allScopeCfg = new SailingHelperConfig()
        {
            @Override
            public SupplyFilterScope supplyFilterScope()
            {
                return SupplyFilterScope.ALL_REMAINING_1_62;
            }
        };

        SailingSnapshot snap = SailingSnapshot.builder()
                .sailingLevel(31)
                .constructionLevel(23)
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .hasRaft(true)
                .hasSkiff(true)
                .build();

        List<SailingSupplyCalculator.SupplyRequirement> all =
                SailingSupplyCalculator.computeRequirements(snap, SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, allScopeCfg, 0);

        // Oak planks: 3 (Iron Helm) + 5 (Whirlpool Keg) = 8
        assertEquals(8, qtyFor(all, ItemID.PLANK_OAK));
        // Teak planks: 50 (Teak Hull) + 8 (Inoculation) + 4 (Wind Catcher) = 62
        assertEquals(62, qtyFor(all, ItemID.PLANK_TEAK));
        // Steel nails: 300 + 32 + 16 = 348
        assertEquals(348, qtyFor(all, ItemID.NAILS));
        // Lead bars: 5 + 4 = 9
        assertEquals(9, qtyFor(all, ItemID.LEAD_BAR));

        // Bank/GE filter check with Crystal Saw & Imcando Hammer equipped/carried
        Client client = mock(Client.class);
        ItemManager itemManager = mock(ItemManager.class);
        when(itemManager.canonicalize(anyInt())).thenAnswer(inv -> inv.getArgument(0));

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.EYEGLO_CRYSTAL_SAW, 1),
                new Item(ItemID.IMCANDO_HAMMER, 1),
                new Item(ItemID.PLANK_TEAK, 62)
        });
        ItemContainer bank = mock(ItemContainer.class);
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.AIRRUNE, 10000)
        });
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(null);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        Set<Integer> missingBank = SailingSupplyCalculator.getMissingForBank(
                client, itemManager, snap, SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, allScopeCfg);
        assertFalse(missingBank.contains(ItemID.POH_SAW));
        assertFalse(missingBank.contains(ItemID.HAMMER));
        assertFalse(missingBank.contains(ItemID.PLANK_TEAK));
        assertTrue(missingBank.contains(ItemID.NAILS));
        assertTrue(missingBank.contains(ItemID.AIRRUNE));

        Collection<Integer> missingGe = SailingSupplyCalculator.getMissingForGrandExchange(
                client, itemManager, snap, SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, allScopeCfg);
        assertFalse(missingGe.contains(ItemID.COINS));
        assertFalse(missingGe.contains(ItemID.AIRRUNE));
        assertFalse(missingGe.contains(ItemID.PLANK_TEAK));
        assertTrue(missingGe.contains(ItemID.NAILS));
        assertTrue(missingGe.contains(ItemID.MITHRIL_BAR));
    }

    private static int qtyFor(List<SailingSupplyCalculator.SupplyRequirement> list, int itemId)
    {
        for (SailingSupplyCalculator.SupplyRequirement r : list)
        {
            if (r.getItemId() == itemId)
            {
                return r.getRequiredQty();
            }
        }
        return 0;
    }
}
