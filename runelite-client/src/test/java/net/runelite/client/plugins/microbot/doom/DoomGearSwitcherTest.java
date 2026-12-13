package net.runelite.client.plugins.microbot.doom;

import net.runelite.api.HeadIcon;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DoomGearSwitcherTest
{
    @Test
    public void testRolePriorityLarvaOverPhaseOverMainRanged()
    {
        assertNull(DoomGearSwitcher.resolveDesiredGearRole(
                false, DoomPhase.STANDARD, -1, Collections.emptySet(),
                true, true, true, true, true, true, true));

        // Targeted colored larva overrides phase
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.SHIELD, NpcID.DOM_DEMONIC_ENERGY_GIANT_MAGE, Collections.emptySet(),
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.MELEE_LARVA, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.STANDARD, NpcID.DOM_DEMONIC_ENERGY_MELEE, Collections.emptySet(),
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.RANGED_LARVA, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.STANDARD, NpcID.DOM_DEMONIC_ENERGY_RANGE, Collections.emptySet(),
                true, true, true, true, true, true, true));

        // Neutral larva protecting Ranged swaps to Magic or Melee
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.STANDARD, NpcID.DOM_DEMONIC_ENERGY, Collections.singleton(HeadIcon.RANGED),
                true, true, true, true, true, true, true));

        // Melee Punish > Larvae > Shield > Car Phase > Main Ranged
        assertEquals(DoomGearSwitcher.GearRole.MELEE_PUNISH, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.MELEE_PUNISH, -1, Collections.emptySet(),
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.MELEE_PUNISH, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.MELEE_PUNISH, NpcID.DOM_DEMONIC_ENERGY_MAGE, Collections.emptySet(),
                DoomGearSwitcher.GearRole.MAGIC_LARVA, true,
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.SHIELD_DEMONBANE, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.SHIELD, -1, Collections.emptySet(),
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.CAR_PHASE, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.BURROW_CAR, -1, Collections.emptySet(),
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.MAIN_RANGED, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.BURROW_CAR, -1, Collections.emptySet(),
                true, true, true, true, false, true, true));
    }

    @Test
    public void testLockedLarvaRoleHoldsWhileLarvaeAliveAndReleasesWhenCleared()
    {
        // Even after targetedLarvaNpcId drops to -1 (equip cancels combat interaction),
        // locked MAGIC_LARVA holds as long as larvae remain alive (even during Shield phase)
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.SHIELD, -1, Collections.emptySet(),
                DoomGearSwitcher.GearRole.MAGIC_LARVA, true,
                true, true, true, true, true, true, true));

        // Once all larvae are dead/cleared, returns to Shield Demonbane or Main Ranged
        assertEquals(DoomGearSwitcher.GearRole.SHIELD_DEMONBANE, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.SHIELD, -1, Collections.emptySet(),
                DoomGearSwitcher.GearRole.MAGIC_LARVA, false,
                true, true, true, true, true, true, true));
        assertEquals(DoomGearSwitcher.GearRole.MAIN_RANGED, DoomGearSwitcher.resolveDesiredGearRole(
                true, DoomPhase.STANDARD, -1, Collections.emptySet(),
                DoomGearSwitcher.GearRole.MAGIC_LARVA, false,
                true, true, true, true, true, true, true));

        // Detect manual Slayer's staff / Darklight equips while ignoring shared Scorching bow
        List<String> magicEntries = DoomGearSwitcher.parseConfiguredEntries("Slayer's staff");
        List<String> meleeEntries = DoomGearSwitcher.parseConfiguredEntries("Darklight");
        List<String> mainEntries = DoomGearSwitcher.parseConfiguredEntries("Scorching bow");
        List<String> shieldEntries = DoomGearSwitcher.parseConfiguredEntries("Scorching bow");
        List<String> punishEntries = DoomGearSwitcher.parseConfiguredEntries("Crystal halberd");

        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, DoomGearSwitcher.detectManualLarvaWeaponRole(
                Collections.singletonList(new DoomGearSwitcher.WornItemSnapshot(ItemID.SLAYER_STAFF_ENCHANTED, "Slayer's staff (e)")),
                magicEntries, meleeEntries, mainEntries, shieldEntries, punishEntries
        ));
        assertEquals(DoomGearSwitcher.GearRole.MELEE_LARVA, DoomGearSwitcher.detectManualLarvaWeaponRole(
                Collections.singletonList(new DoomGearSwitcher.WornItemSnapshot(ItemID.DARKLIGHT, "Darklight")),
                magicEntries, meleeEntries, mainEntries, shieldEntries, punishEntries
        ));
        assertNull(DoomGearSwitcher.detectManualLarvaWeaponRole(
                Collections.singletonList(new DoomGearSwitcher.WornItemSnapshot(ItemID.SCORCHING_BOW, "Scorching bow")),
                magicEntries, meleeEntries, mainEntries, shieldEntries, punishEntries
        ));
    }

    @Test
    public void testVariantMatchingAndOffhandOrdering()
    {
        List<DoomGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new DoomGearSwitcher.InventoryItemSnapshot(0, ItemID.BOOK_OF_THE_DEAD, "Book of the Dead", false,
                        new String[]{"Wield", "Check", "Drop"}, null),
                new DoomGearSwitcher.InventoryItemSnapshot(1, ItemID.SLAYER_STAFF_ENCHANTED, "Slayer's staff (e)", false,
                        new String[]{"Wield", "Drop"}, null),
                new DoomGearSwitcher.InventoryItemSnapshot(2, ItemID.ROSEWOOD_BLOWPIPE_EMPTY, "Rosewood blowpipe (empty)", false,
                        new String[]{"Wield", "Drop"}, null)
        );
        List<DoomGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new DoomGearSwitcher.WornItemSnapshot(ItemID.SCORCHING_BOW, "Scorching bow")
        );

        DoomGearSwitcher.SwitchPlan plan = DoomGearSwitcher.planGearSwitch(
                DoomGearSwitcher.parseConfiguredEntries("Book of the Dead, Slayer's staff"),
                inv,
                worn,
                true,
                false,
                10
        );

        assertFalse(plan.isBlockedTwoHandedForFullInventory());
        assertEquals(2, plan.getActions().size());
        // Main-hand Slayer's staff (e) must equip before offhand Book of the Dead
        assertEquals(ItemID.SLAYER_STAFF_ENCHANTED, plan.getActions().get(0).getItemId());
        assertEquals(ItemID.BOOK_OF_THE_DEAD, plan.getActions().get(1).getItemId());
        assertEquals("Wield", plan.getActions().get(0).getOption());
        assertEquals(1, plan.getActions().get(0).getIdentifier());

        // Empty blowpipe is rejected as unusable
        DoomGearSwitcher.SwitchPlan emptyPipe = DoomGearSwitcher.planGearSwitch(
                DoomGearSwitcher.parseConfiguredEntries("Rosewood blowpipe"),
                inv,
                worn,
                true,
                false,
                10
        );
        assertTrue(emptyPipe.getActions().isEmpty());
    }

    @Test
    public void testTwoHandedDeadlockGuardAndAlreadyWornSkip()
    {
        List<DoomGearSwitcher.InventoryItemSnapshot> inv = Collections.singletonList(
                new DoomGearSwitcher.InventoryItemSnapshot(0, ItemID.CRYSTAL_HALBERD, "Crystal halberd", false,
                        new String[]{"Wield", "Drop"}, null)
        );

        // Full inventory while wearing 1H + offhand blocks 2H halberd equip
        DoomGearSwitcher.SwitchPlan blocked = DoomGearSwitcher.planGearSwitch(
                DoomGearSwitcher.parseConfiguredEntries("Crystal halberd"),
                inv,
                Collections.emptyList(),
                true,
                true,
                0
        );
        assertTrue(blocked.isBlockedTwoHandedForFullInventory());
        assertTrue(blocked.getActions().isEmpty());

        // Already wearing Scorching bow skips equipping a duplicate from inventory
        List<DoomGearSwitcher.InventoryItemSnapshot> invWithBow = Collections.singletonList(
                new DoomGearSwitcher.InventoryItemSnapshot(1, ItemID.SCORCHING_BOW, "Scorching bow", false,
                        new String[]{"Wield", "Drop"}, null)
        );
        List<DoomGearSwitcher.WornItemSnapshot> wornBow = Collections.singletonList(
                new DoomGearSwitcher.WornItemSnapshot(ItemID.SCORCHING_BOW, "Scorching bow")
        );
        DoomGearSwitcher.SwitchPlan skipped = DoomGearSwitcher.planGearSwitch(
                DoomGearSwitcher.parseConfiguredEntries("Scorching bow"),
                invWithBow,
                wornBow,
                true,
                false,
                10
        );
        assertTrue(skipped.getActions().isEmpty());
    }

    @Test
    public void testSameRoleDebounceAllowsImmediateDistinctRoleSwitch()
    {
        DoomGearSwitcher switcher = new DoomGearSwitcher();
        AtomicLong nowMs = new AtomicLong(5_000L);
        switcher.setClockForTest(nowMs::get);
        List<DoomGearSwitcher.EquipAction> dispatched = new ArrayList<>();
        switcher.setDispatcherForTest(dispatched::add);

        DoomGearSwitcher.SwitchPlan plan = new DoomGearSwitcher.SwitchPlan(
                Collections.singletonList(new DoomGearSwitcher.EquipAction(
                        0, ItemID.CRYSTAL_HALBERD, "Crystal halberd", "Wield", 1)),
                false
        );

        assertTrue(switcher.tryDispatch(DoomGearSwitcher.GearRole.MELEE_PUNISH, plan, 100, null));
        assertFalse(switcher.tryDispatch(DoomGearSwitcher.GearRole.MELEE_PUNISH, plan, 101, null));

        // Different role on same tick dispatches immediately
        assertTrue(switcher.tryDispatch(DoomGearSwitcher.GearRole.MAIN_RANGED, plan, 101, null));
        assertEquals(2, dispatched.size());

        // Same role after >=2 ticks and >=1000ms succeeds
        nowMs.addAndGet(1_200L);
        assertTrue(switcher.tryDispatch(DoomGearSwitcher.GearRole.MAIN_RANGED, plan, 103, null));
        assertEquals(3, dispatched.size());
    }
}
