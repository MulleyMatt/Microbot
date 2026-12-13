package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.plugins.microbot.cox.rooms.VanguardsHandler;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CoxCombatAndSuppliesTest
{
    private static CoxGearSwitcher.InventoryItemSnapshot snap(int slot, int itemId, String name, String... actions)
    {
        return new CoxGearSwitcher.InventoryItemSnapshot(slot, itemId, name, false, actions, actions);
    }

    @Test
    public void testOverloadSafetyGuardAtLowHp()
    {
        List<CoxGearSwitcher.InventoryItemSnapshot> inv = List.of(
                snap(0, ItemID.RAIDS_VIAL_OVERLOAD_STRONG_1, "Overload (+)(1)", "Drink")
        );
        CoxConsumableManager.ConsumableInput lowHp = CoxConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .inOlmRoom(true)
                .combatActive(true)
                .currentHp(55)
                .maxHp(99)
                .prayerPoints(60)
                .overloadTimerValue(0)
                .prayerEnhanceTimerValue(10)
                .runEnergy(100)
                .currentTick(10)
                .autoEatFood(false)
                .autoDrinkOverload(true)
                .inventory(inv)
                .build();

        CoxConsumableManager.ConsumePlan blocked = CoxConsumableManager.planNextAction(lowHp, -10, -10, 0);
        assertTrue(blocked.isEmpty());

        CoxConsumableManager.ConsumableInput safeHp = CoxConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .inOlmRoom(true)
                .combatActive(true)
                .currentHp(56)
                .maxHp(99)
                .prayerPoints(60)
                .overloadTimerValue(0)
                .prayerEnhanceTimerValue(10)
                .runEnergy(100)
                .currentTick(10)
                .autoEatFood(false)
                .autoDrinkOverload(true)
                .inventory(inv)
                .build();

        CoxConsumableManager.ConsumePlan allowed = CoxConsumableManager.planNextAction(safeHp, -10, -10, 0);
        assertEquals(1, allowed.getActions().size());
        assertEquals(CoxConsumableManager.ConsumeKind.DRINK_OVERLOAD, allowed.getActions().get(0).getKind());
    }

    @Test
    public void testXericAidLowestDoseBrewRestorePairingAndStamina()
    {
        List<CoxGearSwitcher.InventoryItemSnapshot> inv = List.of(
                snap(0, ItemID.RAIDS_VIAL_XERICAID_STRONG_4, "Xeric's aid (+)(4)", "Drink"),
                snap(1, ItemID.RAIDS_VIAL_XERICAID_STRONG_1, "Xeric's aid (+)(1)", "Drink"),
                snap(2, ItemID.RAIDS_VIAL_REVITALISATION_STRONG_2, "Revitalisation (+)(2)", "Drink"),
                snap(3, ItemID._1DOSESTAMINA, "Stamina potion(1)", "Drink")
        );

        CoxConsumableManager.ConsumableInput healInput = CoxConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .inOlmRoom(true)
                .combatActive(true)
                .currentHp(50)
                .maxHp(99)
                .prayerPoints(60)
                .overloadTimerValue(10)
                .prayerEnhanceTimerValue(10)
                .runEnergy(80)
                .currentTick(20)
                .autoEatFood(true)
                .eatAtHpPercent(60)
                .criticalHpPercent(35)
                .preferBrewsAtOlm(true)
                .autoBrewRestorePairing(true)
                .brewSipsPerRestore(3)
                .inventory(inv)
                .build();

        CoxConsumableManager.ConsumePlan healPlan = CoxConsumableManager.planNextAction(healInput, -10, -10, 0);
        assertEquals(ItemID.RAIDS_VIAL_XERICAID_STRONG_1, healPlan.getActions().get(0).getItemId());

        CoxConsumableManager.ConsumableInput restoreInput = CoxConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .inOlmRoom(true)
                .combatActive(true)
                .currentHp(90)
                .maxHp(99)
                .prayerPoints(60)
                .overloadTimerValue(10)
                .prayerEnhanceTimerValue(10)
                .runEnergy(80)
                .currentTick(30)
                .autoEatFood(true)
                .eatAtHpPercent(60)
                .criticalHpPercent(35)
                .autoBrewRestorePairing(true)
                .brewSipsPerRestore(3)
                .inventory(inv)
                .build();

        CoxConsumableManager.ConsumePlan restorePlan = CoxConsumableManager.planNextAction(restoreInput, -10, -10, 3);
        assertEquals(CoxConsumableManager.ConsumeKind.DRINK_RESTORE_FOR_STATS, restorePlan.getActions().get(0).getKind());
        assertEquals(ItemID.RAIDS_VIAL_REVITALISATION_STRONG_2, restorePlan.getActions().get(0).getItemId());

        CoxConsumableManager.ConsumableInput stamInput = CoxConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .currentHp(99)
                .maxHp(99)
                .prayerPoints(70)
                .staminaActive(false)
                .runEnergy(30)
                .currentTick(40)
                .autoDrinkStamina(true)
                .drinkStaminaAtEnergy(45)
                .inventory(inv)
                .build();
        CoxConsumableManager.ConsumePlan stamPlan = CoxConsumableManager.planNextAction(stamInput, -10, -10, 0);
        assertEquals(CoxConsumableManager.ConsumeKind.DRINK_STAMINA, stamPlan.getActions().get(0).getKind());
    }

    @Test
    public void testGearSwitcherMainHandBeforeOffhandAndTwoHandDeadlock()
    {
        List<String> meleeEntries = CoxGearSwitcher.parseConfiguredEntries("Avernic defender, Dragon hunter lance");
        List<CoxGearSwitcher.InventoryItemSnapshot> inv = List.of(
                snap(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", "Wield"),
                snap(1, ItemID.DRAGONHUNTER_LANCE, "Dragon hunter lance", "Wield"),
                snap(2, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", "Wield")
        );

        CoxGearSwitcher.SwitchPlan meleePlan = CoxGearSwitcher.planGearSwitch(
                meleeEntries, inv, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, 5);
        assertEquals(2, meleePlan.getActions().size());
        assertEquals(ItemID.DRAGONHUNTER_LANCE, meleePlan.getActions().get(0).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, meleePlan.getActions().get(1).getItemId());
        assertFalse(meleePlan.isBlockedTwoHandedForFullInventory());

        List<String> bowfaEntries = CoxGearSwitcher.parseConfiguredEntries("Bow of faerdhinen");
        CoxGearSwitcher.SwitchPlan blocked = CoxGearSwitcher.planGearSwitch(
                bowfaEntries, inv, ItemID.DRAGONHUNTER_LANCE, "Dragon hunter lance", true, 0);
        assertTrue(blocked.isBlockedTwoHandedForFullInventory());
        assertTrue(blocked.getActions().isEmpty());
    }

    @Test
    public void testVanguardsTriangleAndSpread()
    {
        assertEquals(CoxCombatStyle.MAGIC, VanguardsHandler.counterStyleForVanguard(NpcID.RAIDS_VANGUARD_MELEE));
        assertEquals(CoxCombatStyle.MELEE, VanguardsHandler.counterStyleForVanguard(NpcID.RAIDS_VANGUARD_RANGED));
        assertEquals(CoxCombatStyle.RANGED, VanguardsHandler.counterStyleForVanguard(NpcID.RAIDS_VANGUARD_MAGIC));

        assertEquals(Prayer.PROTECT_FROM_MELEE, VanguardsHandler.prayerForVanguard(NpcID.RAIDS_VANGUARD_MELEE));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, VanguardsHandler.prayerForVanguard(NpcID.RAIDS_VANGUARD_RANGED));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, VanguardsHandler.prayerForVanguard(NpcID.RAIDS_VANGUARD_MAGIC));

        assertEquals(30, VanguardsHandler.computeHpSpreadPercent(List.of(90, 60, 75)));
    }

    @Test
    public void testSupplyCalculatorAndInRaidPrep()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DRAGONHUNTER_LANCE, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 2)
        });

        CoxConfig cfg = new CoxConfig() {};
        CoxSupplyCalculator calc = new CoxSupplyCalculator(client, cfg);
        List<CoxSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();
        assertFalse(statuses.isEmpty());

        CoxSupplyCalculator.SupplyStatus brewStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID._4DOSEPOTIONOFSARADOMIN)
                .findFirst()
                .orElseThrow();
        assertEquals(2, brewStatus.getCarriedQuantity());
        assertEquals(4, brewStatus.getMissingFromInventory());

        List<CoxGearSwitcher.InventoryItemSnapshot> raidInv = List.of(
                snap(0, ItemID.RAIDS_VIAL_XERICAID_STRONG_4, "Xeric's aid (+)(4)", "Drink"),
                snap(1, ItemID.RAIDS_VIAL_OVERLOAD_STRONG_4, "Overload (+)(4)", "Drink")
        );
        CoxSupplyCalculator.InRaidPrepStatus prep = CoxSupplyCalculator.evaluateInRaidPrep(raidInv, cfg);
        assertEquals(1, prep.getAidCarried());
        assertEquals(6, prep.getAidTarget());
        assertEquals(1, prep.getOverloadCarried());
        assertFalse(prep.isPrepComplete());
    }
}
