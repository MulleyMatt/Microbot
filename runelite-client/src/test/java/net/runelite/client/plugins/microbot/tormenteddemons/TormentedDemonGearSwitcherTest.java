package net.runelite.client.plugins.microbot.tormenteddemons;

import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TormentedDemonGearSwitcherTest
{
    @Test
    public void testConfigParsingAndShorthandAliases()
    {
        List<String> melee = TormentedDemonGearSwitcher.parseConfiguredEntries(
                "eclipse moon top; Eclipse Moon Bottom\nArclight, bowfa, crystal top, crystal bottom, 19675, Arclight"
        );
        assertEquals(Arrays.asList(
                "eclipse moon chestplate",
                "eclipse moon tassets",
                "arclight",
                "bow of faerdhinen",
                "crystal body",
                "crystal legs",
                "19675"
        ), melee);

        assertTrue(TormentedDemonGearSwitcher.parseConfiguredEntries("   ").isEmpty());
        assertTrue(TormentedDemonGearSwitcher.parseConfiguredEntries(null).isEmpty());
    }

    @Test
    public void testEquipVerbResolutionAndActionOrdering()
    {
        // Armor uses "Wear" at index 1 (widget action 2 -> CC_OP identifier 2)
        TormentedDemonGearSwitcher.OptionAndIdentifier armor =
                TormentedDemonGearSwitcher.resolveEquipOptionAndIdentifier(
                        new String[]{null, "Wear", null, null, "Drop"},
                        null
                );
        assertNotNull(armor);
        assertEquals("Wear", armor.getOption());
        assertEquals(2, armor.getIdentifier());

        // Weapons use "Wield" via composition actions fallback (idx 1 -> idx + 2 = 3)
        TormentedDemonGearSwitcher.OptionAndIdentifier weapon =
                TormentedDemonGearSwitcher.resolveEquipOptionAndIdentifier(
                        null,
                        new String[]{null, "Wield", "Check", null, "Drop"}
                );
        assertNotNull(weapon);
        assertEquals("Wield", weapon.getOption());
        assertEquals(3, weapon.getIdentifier());

        // Non-equippables return null
        assertNull(TormentedDemonGearSwitcher.resolveEquipOptionAndIdentifier(
                new String[]{null, "Eat", null, null, "Drop"},
                new String[]{null, "Eat", null, null, "Drop"}
        ));
    }

    @Test
    public void testDefaultMeleeAndRangedPlanningMatchesScreenshotsAndRejectsBrokenOrNoted()
    {
        List<String> meleeConfig = TormentedDemonGearSwitcher.parseConfiguredEntries(
                TormentedDemonGearSwitcher.DEFAULT_MELEE_GEAR
        );
        List<String> rangedConfig = TormentedDemonGearSwitcher.parseConfiguredEntries(
                TormentedDemonGearSwitcher.DEFAULT_RANGED_GEAR
        );

        List<TormentedDemonGearSwitcher.InventoryItemSnapshot> inventory = Arrays.asList(
                // Unrelated / broken / noted / non-equippable entries that must be skipped
                snap(0, ItemID.ECLIPSE_MOON_CHESTPLATE_BROKEN, "Eclipse moon chestplate (broken)", false, "Wear"),
                snap(1, ItemID.CRYSTAL_CHESTPLATE_INACTIVE_CRWYS, "Crystal body (inactive)", false, "Wear"),
                snap(2, ItemID.ARCLIGHT_INACTIVE, "Arclight (inactive)", false, "Wield"),
                snap(3, ItemID.BOW_OF_FAERDHINEN_INACTIVE, "Bow of faerdhinen (inactive)", false, "Wield"),
                snap(4, ItemID.INFERNAL_DEFENDER_HILT, "Avernic defender hilt", false, "Use"),
                snap(5, ItemID.ECLIPSE_MOON_CHESTPLATE, "Eclipse moon chestplate", true, "Wear"), // noted
                snap(6, ItemID.BOOK_OF_THE_DEAD, "Book of the dead", false, "Wield"),
                snap(7, ItemID.SHARK, "Shark", false, "Eat"),
                // Real screenshot melee items (defender placed intentionally before Arclight in inventory)
                snap(8, ItemID.INFERNAL_DEFENDER_TROUVER, "Avernic defender (l)", false, "Wield"),
                snap(9, ItemID.ECLIPSE_MOON_CHESTPLATE_DEGRADED, "Eclipse moon chestplate", false, "Wear"),
                snap(10, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", false, "Wear"),
                snap(11, ItemID.ECLIPSE_MOON_TASSETS, "Eclipse moon tassets", false, "Wear"),
                snap(12, ItemID.ARCLIGHT, "Arclight", false, "Wield"),
                // Real screenshot green Crystal ranged items + Bowfa(c) + Ava's assembler
                snap(13, ItemID.CRYSTAL_CHESTPLATE_CRWYS, "Crystal body (Crwys)", false, "Wear"),
                snap(14, ItemID.AVAS_ASSEMBLER_TROUVER, "Ava's assembler (l)", false, "Wear"),
                snap(15, ItemID.CRYSTAL_PLATELEGS_CRWYS, "Crystal legs (Crwys)", false, "Wear"),
                snap(16, ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, "Bow of faerdhinen (c)", false, "Wield")
        );

        // Plan Melee switch even if defender appears before weapon in config
        List<String> defenderFirstConfig = Arrays.asList(
                "avernic defender", "eclipse moon chestplate", "eclipse moon tassets", "arclight", "fire cape"
        );
        TormentedDemonGearSwitcher.SwitchPlan meleePlan = TormentedDemonGearSwitcher.planGearSwitch(
                defenderFirstConfig, inventory, true, false, 11
        );
        assertFalse(meleePlan.isBlockedTwoHandedForFullInventory());
        assertEquals(5, meleePlan.getActions().size());
        // Avernic defender must be sorted AFTER non-offhand items (after Arclight and Fire cape)
        assertEquals(ItemID.ARCLIGHT, meleePlan.getActions().get(2).getItemId());
        assertEquals(ItemID.TZHAAR_CAPE_FIRE, meleePlan.getActions().get(3).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER_TROUVER, meleePlan.getActions().get(4).getItemId());
        assertEquals("Wear", meleePlan.getActions().get(0).getOption());
        assertEquals("Wield", meleePlan.getActions().get(2).getOption());
        assertEquals("Wear", meleePlan.getActions().get(3).getOption());

        // Plan Melee with default config
        TormentedDemonGearSwitcher.SwitchPlan defaultMeleePlan = TormentedDemonGearSwitcher.planGearSwitch(
                meleeConfig, inventory, true, false, 11
        );
        assertEquals(5, defaultMeleePlan.getActions().size());
        assertEquals(ItemID.INFERNAL_DEFENDER_TROUVER, defaultMeleePlan.getActions().get(4).getItemId());

        // Plan Ranged with default config
        TormentedDemonGearSwitcher.SwitchPlan rangedPlan = TormentedDemonGearSwitcher.planGearSwitch(
                rangedConfig, inventory, true, true, 11
        );
        assertFalse(rangedPlan.isBlockedTwoHandedForFullInventory());
        assertEquals(4, rangedPlan.getActions().size());
        assertEquals(ItemID.CRYSTAL_CHESTPLATE_CRWYS, rangedPlan.getActions().get(0).getItemId());
        assertEquals(ItemID.CRYSTAL_PLATELEGS_CRWYS, rangedPlan.getActions().get(1).getItemId());
        assertEquals(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, rangedPlan.getActions().get(2).getItemId());
        assertEquals(ItemID.AVAS_ASSEMBLER_TROUVER, rangedPlan.getActions().get(3).getItemId());
    }

    @Test
    public void testTwoHandedBlockedWhenInventoryFullAndWearingWeaponPlusOffhand()
    {
        List<String> rangedConfig = TormentedDemonGearSwitcher.parseConfiguredEntries(
                TormentedDemonGearSwitcher.DEFAULT_RANGED_GEAR
        );
        List<TormentedDemonGearSwitcher.InventoryItemSnapshot> inventory = Arrays.asList(
                snap(0, ItemID.CRYSTAL_CHESTPLATE_CADARN, "Crystal body (Cadarn)", false, "Wear"),
                snap(1, ItemID.CRYSTAL_PLATELEGS_CADARN, "Crystal legs (Cadarn)", false, "Wear"),
                snap(2, ItemID.BOW_OF_FAERDHINEN_INFINITE, "Bow of faerdhinen (c)", false, "Wield"),
                snap(3, ItemID.AVAS_ASSEMBLER, "Ava's assembler", false, "Wear")
        );

        TormentedDemonGearSwitcher.SwitchPlan blockedPlan = TormentedDemonGearSwitcher.planGearSwitch(
                rangedConfig, inventory, true, true, 0
        );
        assertTrue(blockedPlan.isBlockedTwoHandedForFullInventory());
        assertEquals(3, blockedPlan.getActions().size());
        assertFalse(blockedPlan.getActions().stream()
                .anyMatch(a -> a.getItemId() == ItemID.BOW_OF_FAERDHINEN_INFINITE));

        // With 1 empty inventory slot, Bowfa equips normally
        TormentedDemonGearSwitcher.SwitchPlan unblockedPlan = TormentedDemonGearSwitcher.planGearSwitch(
                rangedConfig, inventory, true, true, 1
        );
        assertFalse(unblockedPlan.isBlockedTwoHandedForFullInventory());
        assertEquals(4, unblockedPlan.getActions().size());
    }

    @Test
    public void testDebouncerImmediateOnStyleChangeAndCooldownOnRetry()
    {
        TormentedDemonGearSwitcher switcher = new TormentedDemonGearSwitcher();
        AtomicLong nowMs = new AtomicLong(10_000L);
        switcher.setClockForTest(nowMs::get);
        List<TormentedDemonGearSwitcher.EquipAction> dispatched = new ArrayList<>();
        switcher.setDispatcherForTest(dispatched::add);

        TormentedDemonGearSwitcher.SwitchPlan rangedPlan = new TormentedDemonGearSwitcher.SwitchPlan(
                Collections.singletonList(new TormentedDemonGearSwitcher.EquipAction(
                        0, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", "Wield", 2
                )),
                false
        );
        TormentedDemonGearSwitcher.SwitchPlan meleePlan = new TormentedDemonGearSwitcher.SwitchPlan(
                Collections.singletonList(new TormentedDemonGearSwitcher.EquipAction(
                        1, ItemID.ARCLIGHT, "Arclight", "Wield", 2
                )),
                false
        );

        // Tick 10: Ranged dispatches
        assertTrue(switcher.tryDispatch(TormentedDemonGearClassifier.CombatStyle.RANGED, rangedPlan, 10, null));
        assertEquals(1, dispatched.size());

        // Tick 11 (+1 tick, +600ms): Same style debounced
        nowMs.addAndGet(600L);
        assertFalse(switcher.tryDispatch(TormentedDemonGearClassifier.CombatStyle.RANGED, rangedPlan, 11, null));
        assertEquals(1, dispatched.size());

        // Tick 12 (+2 ticks, +900ms total): Still < 1000ms -> debounced
        nowMs.addAndGet(300L);
        assertFalse(switcher.tryDispatch(TormentedDemonGearClassifier.CombatStyle.RANGED, rangedPlan, 12, null));
        assertEquals(1, dispatched.size());

        // Tick 12 (+2 ticks, +1000ms total): Retry allowed
        nowMs.addAndGet(100L);
        assertTrue(switcher.tryDispatch(TormentedDemonGearClassifier.CombatStyle.RANGED, rangedPlan, 12, null));
        assertEquals(2, dispatched.size());

        // Immediate switch to Melee on the SAME tick (0ms) succeeds immediately
        assertTrue(switcher.tryDispatch(TormentedDemonGearClassifier.CombatStyle.MELEE, meleePlan, 12, null));
        assertEquals(3, dispatched.size());
        assertEquals(ItemID.ARCLIGHT, dispatched.get(2).getItemId());
    }

    private static TormentedDemonGearSwitcher.InventoryItemSnapshot snap(
            int slot,
            int id,
            String name,
            boolean noted,
            String action)
    {
        return new TormentedDemonGearSwitcher.InventoryItemSnapshot(
                slot,
                id,
                name,
                noted,
                new String[]{null, action, null, null, "Drop"},
                new String[]{null, action, null, null, "Drop"}
        );
    }
}
