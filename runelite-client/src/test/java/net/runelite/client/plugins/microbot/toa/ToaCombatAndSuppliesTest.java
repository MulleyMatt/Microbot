package net.runelite.client.plugins.microbot.toa;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.toa.rooms.ToaSafeTileSolver;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ToaCombatAndSuppliesTest
{
    @Test
    public void testBudgetTridentAtlatlHastaSwitchesAndBaseArmourRestore()
    {
        String[] wield = {null, "Wield"};
        String[] wear = {null, "Wear"};
        List<String> magicEntries = ToaGearSwitcher.parseConfiguredEntries(
                "Trident of the seas, Avernic defender, Occult necklace, Bloodbark body, Bloodbark legs, Imbued zamorak cape");

        // Aliases resolve to the budget weapons
        assertEquals(List.of("trident of the seas", "eclipse atlatl", "zamorakian hasta", "bloodbark body"),
                ToaGearSwitcher.parseConfiguredEntries("trident, atlatl, hasta, bloodbark top"));
        assertTrue(ToaGearSwitcher.isTwoHandedWeapon(ItemID.ECLIPSE_ATLATL, "Eclipse atlatl"));
        assertFalse(ToaGearSwitcher.isTwoHandedWeapon(ItemID.ZAMORAK_HASTA, "Zamorakian hasta"));
        assertEquals(ToaCombatStyle.RANGED, ToaCombatStyle.classifyEquippedWeapon(ItemID.ECLIPSE_ATLATL, "Eclipse atlatl"));
        assertEquals(ToaCombatStyle.MELEE, ToaCombatStyle.classifyEquippedWeapon(ItemID.ZAMORAK_HASTA, "Zamorakian hasta"));
        assertEquals(ToaCombatStyle.MAGIC, ToaCombatStyle.classifyEquippedWeapon(ItemID.TOTS_CHARGED, "Trident of the seas"));

        // Base armour captured while wielding the hasta; refused while wearing Magic pieces
        int[] baseIds = {ItemID.TZHAAR_CAPE_FIRE, ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO, ItemID.DRAGON_BOOTS};
        String[] baseNames = {"Fire cape", "Fighter torso", "Dragon boots"};
        assertEquals(List.of(ItemID.TZHAAR_CAPE_FIRE, ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO, ItemID.DRAGON_BOOTS),
                ToaGearSwitcher.captureBaseArmour(ToaCombatStyle.MELEE, baseIds, baseNames, magicEntries));
        assertEquals(null, ToaGearSwitcher.captureBaseArmour(ToaCombatStyle.MAGIC, baseIds, baseNames, magicEntries));
        assertEquals(null, ToaGearSwitcher.captureBaseArmour(ToaCombatStyle.MELEE,
                new int[]{ItemID.MA2_ZAMORAK_CAPE, ItemID.BLOODBARK_BODY},
                new String[]{"Imbued zamorak cape", "Bloodbark body"}, magicEntries));

        // Magic switch from atlatl: trident first, then armour, then defender last
        List<ToaGearSwitcher.InventoryItemSnapshot> magicInv = List.of(
                new ToaGearSwitcher.InventoryItemSnapshot(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, wield, null),
                new ToaGearSwitcher.InventoryItemSnapshot(1, ItemID.BLOODBARK_BODY, "Bloodbark body", false, wear, null),
                new ToaGearSwitcher.InventoryItemSnapshot(2, ItemID.TOTS_CHARGED, "Trident of the seas", false, wield, null),
                new ToaGearSwitcher.InventoryItemSnapshot(3, ItemID.ZAMORAK_HASTA, "Zamorakian hasta", false, wield, null)
        );
        ToaGearSwitcher.SwitchPlan magicPlan = ToaGearSwitcher.planGearSwitch(
                magicEntries, magicInv, ItemID.ECLIPSE_ATLATL, "Eclipse atlatl", false, 3);
        assertEquals(3, magicPlan.getActions().size());
        assertEquals(ItemID.TOTS_CHARGED, magicPlan.getActions().get(0).getItemId());
        assertEquals(ItemID.BLOODBARK_BODY, magicPlan.getActions().get(1).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, magicPlan.getActions().get(2).getItemId());

        // Melee switch after Magic: hasta, then restored base armour by ID, then defender
        List<ToaGearSwitcher.InventoryItemSnapshot> meleeInv = List.of(
                new ToaGearSwitcher.InventoryItemSnapshot(0, ItemID.ZAMORAK_HASTA, "Zamorakian hasta", false, wield, null),
                new ToaGearSwitcher.InventoryItemSnapshot(1, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", false, wear, null),
                new ToaGearSwitcher.InventoryItemSnapshot(2, ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO, "Fighter torso", false, wear, null),
                new ToaGearSwitcher.InventoryItemSnapshot(3, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, wield, null)
        );
        List<String> meleeEntries = ToaGearSwitcher.withBaseArmour(
                ToaGearSwitcher.parseConfiguredEntries("Zamorakian hasta, Avernic defender"),
                List.of(ItemID.TZHAAR_CAPE_FIRE, ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO));
        ToaGearSwitcher.SwitchPlan meleePlan = ToaGearSwitcher.planGearSwitch(
                meleeEntries, meleeInv, ItemID.TOTS_CHARGED, "Trident of the seas", true, 2);
        assertEquals(4, meleePlan.getActions().size());
        assertEquals(ItemID.ZAMORAK_HASTA, meleePlan.getActions().get(0).getItemId());
        assertEquals(ItemID.TZHAAR_CAPE_FIRE, meleePlan.getActions().get(1).getItemId());
        assertEquals(ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO, meleePlan.getActions().get(2).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, meleePlan.getActions().get(3).getItemId());

        // Atlatl is 2H: the defender is never re-equipped on the Ranged switch
        List<ToaGearSwitcher.InventoryItemSnapshot> rangedInv = List.of(
                new ToaGearSwitcher.InventoryItemSnapshot(0, ItemID.ECLIPSE_ATLATL, "Eclipse atlatl", false, wield, null),
                new ToaGearSwitcher.InventoryItemSnapshot(1, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, wield, null)
        );
        ToaGearSwitcher.SwitchPlan rangedPlan = ToaGearSwitcher.planGearSwitch(
                ToaGearSwitcher.parseConfiguredEntries("Eclipse atlatl, Avernic defender"),
                rangedInv, ItemID.ZAMORAK_HASTA, "Zamorakian hasta", true, 2);
        assertEquals(1, rangedPlan.getActions().size());
        assertEquals(ItemID.ECLIPSE_ATLATL, rangedPlan.getActions().get(0).getItemId());
    }

    @Test
    public void testGearSwitcherMainhandBeforeOffhandAnd2HBlock()
    {
        List<ToaGearSwitcher.InventoryItemSnapshot> inv = List.of(
                new ToaGearSwitcher.InventoryItemSnapshot(
                        0, ItemID.INFERNAL_DEFENDER, "Avernic defender", false,
                        new String[]{null, "Wield"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(
                        1, ItemID.OSMUMTENS_FANG, "Osmumten's fang", false,
                        new String[]{null, "Wield"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(
                        2, ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL, "Bow of faerdhinen (c)", false,
                        new String[]{null, "Wield"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(
                        3, ItemID.BOW_OF_FAERDHINEN_INACTIVE, "Bow of faerdhinen (inactive)", false,
                        new String[]{null, "Wield"}, null)
        );

        // Melee plan: Fang (main-hand) MUST come before Avernic defender (offhand)
        List<String> meleeEntries = ToaGearSwitcher.parseConfiguredEntries("fang, avernic");
        ToaGearSwitcher.SwitchPlan meleePlan = ToaGearSwitcher.planGearSwitch(
                meleeEntries, inv, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, 5);
        assertFalse(meleePlan.isBlockedTwoHandedForFullInventory());
        assertEquals(2, meleePlan.getActions().size());
        assertEquals(ItemID.OSMUMTENS_FANG, meleePlan.getActions().get(0).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, meleePlan.getActions().get(1).getItemId());

        // Ranged plan: skips inactive Bowfa, uses active Bowfa (c)
        List<String> rangedEntries = ToaGearSwitcher.parseConfiguredEntries("bowfa");
        ToaGearSwitcher.SwitchPlan rangedPlan = ToaGearSwitcher.planGearSwitch(
                rangedEntries, inv, ItemID.OSMUMTENS_FANG, "Osmumten's fang", true, 5);
        assertEquals(1, rangedPlan.getActions().size());
        assertEquals(ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL, rangedPlan.getActions().get(0).getItemId());

        // 2H equip blocked when wearing weapon + offhand with 0 empty slots
        ToaGearSwitcher.SwitchPlan blockedPlan = ToaGearSwitcher.planGearSwitch(
                rangedEntries, inv, ItemID.OSMUMTENS_FANG, "Osmumten's fang", true, 0);
        assertTrue(blockedPlan.isBlockedTwoHandedForFullInventory());
        assertTrue(blockedPlan.getActions().isEmpty());

        // Debounce blocks same-style retry within 2 ticks / 1000ms, allows immediate different-style switch
        ToaGearSwitcher switcher = new ToaGearSwitcher();
        AtomicLong clock = new AtomicLong(5_000L);
        switcher.setClockForTest(clock::get);
        List<ToaGearSwitcher.EquipAction> dispatched = new ArrayList<>();
        switcher.setDispatcherForTest(dispatched::add);

        assertTrue(switcher.tryDispatch(ToaCombatStyle.MELEE, meleePlan, 10, null));
        assertFalse(switcher.tryDispatch(ToaCombatStyle.MELEE, meleePlan, 11, null));
        assertTrue(switcher.tryDispatch(ToaCombatStyle.RANGED, rangedPlan, 11, null));
    }

    @Test
    public void testConsumableManagerEatPanicAmbrosiaPrayerAndBrewPairing()
    {
        List<ToaGearSwitcher.InventoryItemSnapshot> inv = List.of(
                new ToaGearSwitcher.InventoryItemSnapshot(0, ItemID.ANGLERFISH, "Anglerfish", false,
                        new String[]{null, "Eat"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(1, ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", false,
                        new String[]{null, "Eat"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(2, ItemID.TOA_SUPPLY_PANICHEAL_1, "Ambrosia (1)", false,
                        new String[]{null, "Drink"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(3, ItemID.TOA_SUPPLY_HEAL_2, "Nectar (2)", false,
                        new String[]{null, "Drink"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(4, ItemID.TOA_SUPPLY_PRAYER_1, "Tears of Elidinis (1)", false,
                        new String[]{null, "Drink"}, null),
                new ToaGearSwitcher.InventoryItemSnapshot(5, ItemID.TOA_SUPPLY_STATS_1, "Smelling salts (1)", false,
                        new String[]{null, "Crush"}, null)
        );

        // Critical HP (30/99) -> Panic Ambrosia (1)
        ToaConsumableManager.ConsumableInput panicInput = baseConsumableInput(inv)
                .currentHp(30)
                .prayerPoints(60)
                .build();
        ToaConsumableManager.ConsumePlan panicPlan = ToaConsumableManager.planNextAction(
                panicInput, Integer.MIN_VALUE, Integer.MIN_VALUE, 0);
        assertEquals(1, panicPlan.getActions().size());
        assertEquals(ToaConsumableManager.ConsumeKind.DRINK_AMBROSIA, panicPlan.getActions().get(0).getKind());
        assertEquals(ItemID.TOA_SUPPLY_PANICHEAL_1, panicPlan.getActions().get(0).getItemId());

        // Dehydration active -> cannot drink Ambrosia, combo-eats Anglerfish + Karambwan instead
        ToaConsumableManager.ConsumableInput dehydrateInput = baseConsumableInput(inv)
                .currentHp(30)
                .prayerPoints(60)
                .dehydration(true)
                .build();
        ToaConsumableManager.ConsumePlan comboPlan = ToaConsumableManager.planNextAction(
                dehydrateInput, Integer.MIN_VALUE, Integer.MIN_VALUE, 0);
        assertEquals(2, comboPlan.getActions().size());
        assertEquals(ToaConsumableManager.ConsumeKind.EAT_SOLID, comboPlan.getActions().get(0).getKind());
        assertEquals(ToaConsumableManager.ConsumeKind.EAT_KARAMBWAN_COMBO, comboPlan.getActions().get(1).getKind());

        // On a Diet active, HP 55/99 -> drinks Nectar (2) instead of Anglerfish
        ToaConsumableManager.ConsumableInput onDietInput = baseConsumableInput(inv)
                .currentHp(55)
                .prayerPoints(60)
                .onADiet(true)
                .build();
        ToaConsumableManager.ConsumePlan nectarPlan = ToaConsumableManager.planNextAction(
                onDietInput, Integer.MIN_VALUE, Integer.MIN_VALUE, 0);
        assertEquals(1, nectarPlan.getActions().size());
        assertEquals(ToaConsumableManager.ConsumeKind.DRINK_HEAL_POTION, nectarPlan.getActions().get(0).getKind());
        assertEquals(ItemID.TOA_SUPPLY_HEAL_2, nectarPlan.getActions().get(0).getItemId());

        // Brew-to-restore pairing: after 3 sips, drinks Tears of Elidinis (1) even if prayer > threshold
        ToaConsumableManager.ConsumableInput restorePairInput = baseConsumableInput(inv)
                .currentHp(90)
                .prayerPoints(70)
                .build();
        ToaConsumableManager.ConsumePlan pairPlan = ToaConsumableManager.planNextAction(
                restorePairInput, Integer.MIN_VALUE, Integer.MIN_VALUE, 3);
        assertEquals(1, pairPlan.getActions().size());
        assertEquals(ToaConsumableManager.ConsumeKind.DRINK_RESTORE_FOR_STATS, pairPlan.getActions().get(0).getKind());
        assertEquals(ItemID.TOA_SUPPLY_PRAYER_1, pairPlan.getActions().get(0).getItemId());

        // Full HP & Prayer inside boss room with salts timer == 0 -> crushes Smelling Salts
        ToaConsumableManager.ConsumableInput saltsInput = baseConsumableInput(inv)
                .currentHp(99)
                .prayerPoints(80)
                .saltsTimerValue(0)
                .build();
        ToaConsumableManager.ConsumePlan saltsPlan = ToaConsumableManager.planNextAction(
                saltsInput, Integer.MIN_VALUE, Integer.MIN_VALUE, 0);
        assertEquals(1, saltsPlan.getActions().size());
        assertEquals(ToaConsumableManager.ConsumeKind.CRUSH_SALTS, saltsPlan.getActions().get(0).getKind());
        assertEquals("Crush", saltsPlan.getActions().get(0).getOption());
    }

    @Test
    public void testSupplyCalculatorCountsInventoryEquipmentAndBank()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        ItemContainer bank = mock(ItemContainer.class);

        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1)
        });
        when(worn.getItems()).thenReturn(new Item[]{
                new Item(ItemID.OSMUMTENS_FANG, 1)
        });
        when(bank.getItems()).thenReturn(new Item[]{
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 2),
                new Item(ItemID.BANDOS_CHESTPLATE, 1)
        });

        ToaConfig config = new ToaConfig() {};
        ToaSupplyCalculator calc = new ToaSupplyCalculator(client, config);

        // 2 brews in inv + 2 in bank = 4 total owned (ready in bank, missing 2 from inv)
        List<ToaSupplyCalculator.SupplyStatus> statuses = calc.evaluateSupplies();
        ToaSupplyCalculator.SupplyStatus brewStatus = statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == ItemID._4DOSEPOTIONOFSARADOMIN)
                .findFirst()
                .orElse(null);
        assertNotNull(brewStatus);
        assertEquals(2, brewStatus.getCarriedQuantity());
        assertEquals(4, brewStatus.getTotalOwnedWithBank());
        assertEquals(0, brewStatus.getMissingFromTotalOwned());
        assertEquals(2, brewStatus.getMissingFromInventory());

        // Fang worn -> 1 carried, missing 0
        assertFalse(calc.getMissingBankItemIds().contains(ItemID.OSMUMTENS_FANG));
        // Bandos chestplate in bank -> not in missing tradeable GE list
        assertFalse(calc.getMissingTradeableItemIds().contains(ItemID.BANDOS_CHESTPLATE));
        // Super restores missing from both inv & bank -> in GE filter
        assertTrue(calc.getMissingTradeableItemIds().contains(ItemID._4DOSE2RESTORE));
    }

    @Test
    public void testSafeTileSolversZebakRoarAndWardensEnrage()
    {
        WorldPoint zebak = new WorldPoint(3915, 5408, 0);
        WorldPoint boulderSw = new WorldPoint(3922, 5408, 0);
        Set<WorldPoint> acid = new HashSet<>();
        acid.add(new WorldPoint(3924, 5408, 0));

        List<WorldPoint> roarSafe = ToaSafeTileSolver.computeZebakRoarSafeTiles(
                Collections.singletonList(boulderSw), 2, zebak, acid);
        assertFalse(roarSafe.contains(new WorldPoint(3924, 5408, 0)));
        assertTrue(roarSafe.contains(new WorldPoint(3925, 5408, 0)));
        assertTrue(roarSafe.contains(new WorldPoint(3924, 5409, 0)));

        // Wardens Enrage: player on lightning tile (3810, 5150, 1) with void south -> picks adjacent safe tile
        WorldPoint player = new WorldPoint(3810, 5150, 1);
        Set<WorldPoint> danger = new HashSet<>();
        danger.add(player);
        danger.add(new WorldPoint(3810, 5149, 1));
        Set<WorldPoint> voidTiles = Set.of(new WorldPoint(3810, 5149, 1));
        WorldPoint safe = ToaSafeTileSolver.findNearestSafeTile(player, danger, voidTiles, 3);
        assertNotNull(safe);
        assertFalse(danger.contains(safe));
        assertFalse(voidTiles.contains(safe));
    }

    private static ToaConsumableManager.ConsumableInput.ConsumableInputBuilder baseConsumableInput(
            List<ToaGearSwitcher.InventoryItemSnapshot> inv)
    {
        return ToaConsumableManager.ConsumableInput.builder()
                .alive(true)
                .inRaid(true)
                .inBossRoom(true)
                .blockingUiOpen(false)
                .currentHp(99)
                .maxHp(99)
                .prayerPoints(99)
                .maxPrayerPoints(99)
                .maxCombatStatDrain(0)
                .saltsTimerValue(100)
                .currentTick(20)
                .autoEatFood(true)
                .eatAtHpPercent(60)
                .usePanicAmbrosia(true)
                .panicAmbrosiaHpPercent(35)
                .autoDrinkPrayer(true)
                .drinkPrayerAtPoints(25)
                .autoBrewRestorePairing(true)
                .brewSipsPerRestore(3)
                .autoCrushSmellingSalts(true)
                .onADiet(false)
                .dehydration(false)
                .inventory(inv);
    }
}
