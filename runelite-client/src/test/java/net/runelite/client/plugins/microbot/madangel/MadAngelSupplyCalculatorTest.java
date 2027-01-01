package net.runelite.client.plugins.microbot.madangel;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.madangel.MadAngelSupplyCalculator.PrepStage;
import net.runelite.client.plugins.microbot.madangel.MadAngelSupplyCalculator.SupplyRequirement;
import net.runelite.client.plugins.microbot.madangel.MadAngelSupplyCalculator.SupplyStatus;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class MadAngelSupplyCalculatorTest
{
    @Test
    public void testResolveEffectiveStageModes()
    {
        MadAngelConfig auto = new MadAngelConfig() {};
        assertEquals(PrepStage.AUCHRIE_BANK_CHEST,
                MadAngelSupplyCalculator.resolveEffectiveStage(auto, false, true));
        assertEquals(PrepStage.BOSS_SUPPLIES,
                MadAngelSupplyCalculator.resolveEffectiveStage(auto, false, false));
        assertEquals(PrepStage.BOSS_SUPPLIES,
                MadAngelSupplyCalculator.resolveEffectiveStage(auto, true, true));

        MadAngelConfig forcedChest = new MadAngelConfig()
        {
            @Override
            public SupplyPrepMode supplyPrepMode()
            {
                return SupplyPrepMode.AUCHRIE_BANK_CHEST;
            }
        };
        assertEquals(PrepStage.AUCHRIE_BANK_CHEST,
                MadAngelSupplyCalculator.resolveEffectiveStage(forcedChest, true, false));

        MadAngelConfig forcedBoss = new MadAngelConfig()
        {
            @Override
            public SupplyPrepMode supplyPrepMode()
            {
                return SupplyPrepMode.BOSS_SUPPLIES;
            }
        };
        assertEquals(PrepStage.BOSS_SUPPLIES,
                MadAngelSupplyCalculator.resolveEffectiveStage(forcedBoss, false, true));
    }

    @Test
    public void testDescribeConstructionReadiness()
    {
        assertEquals("Ready (48/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(48, false));
        assertEquals("Ready (70/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(70, false));
        assertEquals("Ready w/ Crystal saw (45 + 3 = 48)", MadAngelSupplyCalculator.describeConstructionReadiness(45, true));
        assertEquals("Ready w/ Crystal saw (47 + 3 = 50)", MadAngelSupplyCalculator.describeConstructionReadiness(47, true));
        assertEquals("Need Crystal saw (46/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(46, false));
        assertEquals("Need Spicy stew + Crystal saw (42/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(42, true));
        assertEquals("Need Crystal saw + Spicy stew (40/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(40, false));
        assertEquals("Too low (39/48 Con)", MadAngelSupplyCalculator.describeConstructionReadiness(39, true));
    }

    @Test
    public void testStageOneBankChestMaterialsAndOptionalPickaxe()
    {
        MadAngelConfig withPick = new MadAngelConfig()
        {
            @Override
            public boolean includeCliffShortcutStep()
            {
                return true;
            }
        };
        List<SupplyRequirement> reqs = MadAngelSupplyCalculator.buildRequirements(withPick, PrepStage.AUCHRIE_BANK_CHEST, false);
        Map<String, SupplyRequirement> byName = reqs.stream()
                .collect(Collectors.toMap(SupplyRequirement::getDisplayName, Function.identity()));

        assertEquals(7, reqs.size());
        assertEquals(1, byName.get("Sunstone crystal").getSingleTripQuantity());
        assertEquals(ItemID.SUNSTONE_CRYSTAL, byName.get("Sunstone crystal").getPrimaryItemId());
        assertEquals(2, byName.get("Lead bar").getSingleTripQuantity());
        assertEquals(ItemID.LEAD_BAR, byName.get("Lead bar").getPrimaryItemId());
        assertEquals(32, byName.get("Mithril nails").getSingleTripQuantity());
        assertEquals(ItemID.NAILS_MITHRIL, byName.get("Mithril nails").getPrimaryItemId());
        assertEquals(8, byName.get("Mahogany plank").getSingleTripQuantity());
        assertEquals(ItemID.PLANK_MAHOGANY, byName.get("Mahogany plank").getPrimaryItemId());
        assertNotNull(byName.get("Hammer"));
        assertNotNull(byName.get("Saw"));
        assertNotNull(byName.get("Pickaxe (54-Agil shortcut)"));

        // Already mined shortcut omits pickaxe
        List<SupplyRequirement> mined = MadAngelSupplyCalculator.buildRequirements(withPick, PrepStage.AUCHRIE_BANK_CHEST, true);
        assertEquals(6, mined.size());
        assertFalse(mined.stream().anyMatch(r -> r.getDisplayName().startsWith("Pickaxe")));

        // Config disabling shortcut omits pickaxe
        MadAngelConfig noPick = new MadAngelConfig()
        {
            @Override
            public boolean includeCliffShortcutStep()
            {
                return false;
            }
        };
        List<SupplyRequirement> omitted = MadAngelSupplyCalculator.buildRequirements(noPick, PrepStage.AUCHRIE_BANK_CHEST, false);
        assertEquals(6, omitted.size());
    }

    @Test
    public void testStageTwoBatchScalingRunePouchAndBankMirrorSnapshot()
    {
        MadAngelConfig cfg = new MadAngelConfig()
        {
            @Override
            public int batchTrips()
            {
                return 3;
            }

            @Override
            public int foodCount()
            {
                return 8;
            }

            @Override
            public int restoreCount()
            {
                return 4;
            }

            @Override
            public int karambwanCount()
            {
                return 4;
            }
        };

        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 5),
                new Item(ItemID.DIVINE_RUNE_POUCH, 1)
        });
        when(worn.getItems()).thenReturn(new Item[]{
                new Item(MadAngelIds.ITEM_ZOMBIE_AXE, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 10)
        });

        // Rune Pouch holds 60 Blood runes + 20 Soul runes
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(60);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.SOUL.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(20);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        MadAngelSupplyCalculator calc = new MadAngelSupplyCalculator(client, cfg);

        try (MockedStatic<Rs2Bank> bankMock = mockStatic(Rs2Bank.class))
        {
            // Without bank mirror snapshot, banked Shark is ignored
            bankMock.when(Rs2Bank::hasBankMirrorSnapshot).thenReturn(false);
            Map<String, SupplyStatus> withoutBank = calc.evaluateStatuses().stream()
                    .collect(Collectors.toMap(s -> s.getRequirement().getDisplayName(), Function.identity()));

            SupplyStatus sharkNoBank = withoutBank.get("Shark");
            assertEquals(5, sharkNoBank.getCarriedQuantity());
            assertEquals(5, sharkNoBank.getTotalOwnedWithBank());
            assertEquals(24, sharkNoBank.getRequiredForBatch()); // 8 * 3
            assertEquals(19, sharkNoBank.getMissingFromTotalOwned());

            // Non-scaling weapon stays at qty 1 and counts Equipment
            SupplyStatus axe = withoutBank.get("Zombie axe");
            assertEquals(1, axe.getCarriedQuantity());
            assertEquals(1, axe.getRequiredForBatch());
            assertTrue(axe.isReadyInInventory());

            // Rune Pouch counted for Blood and Soul runes
            SupplyStatus blood = withoutBank.get("Blood rune (Thralls)");
            assertEquals(60, blood.getCarriedQuantity());
            assertEquals(150, blood.getRequiredForBatch()); // 50 * 3
            assertEquals(90, blood.getMissingFromTotalOwned());

            SupplyStatus soul = withoutBank.get("Soul rune (Death Charge)");
            assertEquals(20, soul.getCarriedQuantity());
            assertEquals(60, soul.getRequiredForBatch()); // 20 * 3

            // With bank mirror snapshot, banked Shark is added
            bankMock.when(Rs2Bank::hasBankMirrorSnapshot).thenReturn(true);
            Map<String, SupplyStatus> withBank = calc.evaluateStatuses().stream()
                    .collect(Collectors.toMap(s -> s.getRequirement().getDisplayName(), Function.identity()));

            SupplyStatus sharkWithBank = withBank.get("Shark");
            assertEquals(5, sharkWithBank.getCarriedQuantity());
            assertEquals(15, sharkWithBank.getTotalOwnedWithBank());
            assertEquals(9, sharkWithBank.getMissingFromTotalOwned());
        }

        // batchTrips = 0 clamps to 1 trip, and null containers do not throw
        MadAngelConfig zeroBatch = new MadAngelConfig()
        {
            @Override
            public int batchTrips()
            {
                return 0;
            }
        };
        Client emptyClient = mock(Client.class);
        MadAngelSupplyCalculator zeroCalc = new MadAngelSupplyCalculator(emptyClient, zeroBatch);
        try (MockedStatic<Rs2Bank> bankMock = mockStatic(Rs2Bank.class))
        {
            bankMock.when(Rs2Bank::hasBankMirrorSnapshot).thenReturn(false);
            List<SupplyStatus> statuses = zeroCalc.evaluateStatuses();
            assertFalse(statuses.isEmpty());
            SupplyStatus shark = statuses.stream()
                    .filter(s -> "Shark".equals(s.getRequirement().getDisplayName()))
                    .findFirst()
                    .orElseThrow(AssertionError::new);
            assertEquals(0, shark.getCarriedQuantity());
            assertEquals(8, shark.getRequiredForBatch());
        }
    }
}
