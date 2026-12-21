package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HelperGearSwitcherTest
{
    private static HelperGearSwitcher.InventoryItemSnapshot invItem(
            int slot, int id, String name, String[] widgetActions, String[] compActions)
    {
        return new HelperGearSwitcher.InventoryItemSnapshot(slot, id, name, false, widgetActions, compActions);
    }

    @Test
    public void testParseAndNormalizeAliasesAndBrokenItems()
    {
        List<String> parsed = HelperGearSwitcher.parseConfiguredEntries(
                "bowfa, chally; tbow\navernic, dds, scobo, vw, bowfa");
        assertEquals(Arrays.asList(
                "bow of faerdhinen",
                "crystal halberd",
                "twisted bow",
                "avernic defender",
                "dragon dagger",
                "scorching bow",
                "voidwaker"
        ), parsed);

        assertTrue(HelperGearSwitcher.isUnusableBrokenItem(ItemID.BOW_OF_FAERDHINEN_INACTIVE, "Bow of faerdhinen"));
        assertTrue(HelperGearSwitcher.isUnusableBrokenItem(99999, "Crystal helm (inactive)"));
        assertTrue(HelperGearSwitcher.isUnusableBrokenItem(ItemID.TOTS_UNCHARGED, "Uncharged trident"));
        assertFalse(HelperGearSwitcher.isUnusableBrokenItem(ItemID.BOW_OF_FAERDHINEN_INFINITE, "Bow of faerdhinen (c)"));
        assertFalse(HelperGearSwitcher.matchesConfiguredEntry(
                "bow of faerdhinen", ItemID.BOW_OF_FAERDHINEN_INACTIVE, "Bow of faerdhinen (inactive)"));
    }

    @Test
    public void testResolveEquipOptionAndIdentifier()
    {
        HelperGearSwitcher.OptionAndIdentifier fromWidget = HelperGearSwitcher.resolveEquipOptionAndIdentifier(
                new String[]{null, "<col=ff9040>Wield</col>", null},
                new String[]{null, "Wear", null}
        );
        assertNotNull(fromWidget);
        assertEquals("Wield", fromWidget.getOption());
        assertEquals(2, fromWidget.getIdentifier());

        HelperGearSwitcher.OptionAndIdentifier fromComp = HelperGearSwitcher.resolveEquipOptionAndIdentifier(
                null,
                new String[]{null, "Wear", null}
        );
        assertNotNull(fromComp);
        assertEquals("Wear", fromComp.getOption());
        assertEquals(3, fromComp.getIdentifier());

        HelperGearSwitcher.OptionAndIdentifier equipVerb = HelperGearSwitcher.resolveEquipOptionAndIdentifier(
                null,
                new String[]{null, "Equip", null}
        );
        assertNotNull(equipVerb);
        assertEquals("Equip", equipVerb.getOption());
        assertEquals(3, equipVerb.getIdentifier());

        assertNull(HelperGearSwitcher.resolveEquipOptionAndIdentifier(
                new String[]{"Eat", "Drop"},
                new String[]{"Eat", "Drop"}
        ));
    }

    @Test
    public void testPlanOrdersMainhandBeforeOffhandAndSkipsAlreadyWorn()
    {
        List<String> config = HelperGearSwitcher.parseConfiguredEntries("avernic, fang, fire cape");
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                invItem(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", new String[]{null, "Wield"}, null),
                invItem(1, ItemID.OSMUMTENS_FANG, "Osmumten's fang", new String[]{null, "Wield"}, null),
                invItem(2, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", new String[]{null, "Wear"}, null)
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.CAPE.getSlotIdx(), ItemID.TZHAAR_CAPE_FIRE, "Fire cape")
        );

        HelperGearSwitcher.SwitchPlan plan = HelperGearSwitcher.planGearSwitch(config, inv, worn, 4);
        assertFalse(plan.isBlockedTwoHandedForFullInventory());
        assertEquals(2, plan.getActions().size());
        assertEquals(ItemID.OSMUMTENS_FANG, plan.getActions().get(0).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, plan.getActions().get(1).getItemId());
    }

    @Test
    public void testPlanOmitsOffhandForTwoHandedAndBlocksOnFullInventory()
    {
        List<String> config = HelperGearSwitcher.parseConfiguredEntries("avernic, bowfa");
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                invItem(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", new String[]{null, "Wield"}, null),
                invItem(1, ItemID.BOW_OF_FAERDHINEN_INFINITE, "Bow of faerdhinen (c)", new String[]{null, "Wield"}, null)
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn1hPlusShield = Arrays.asList(
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.WEAPON.getSlotIdx(), ItemID.OSMUMTENS_FANG, "Osmumten's fang"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.SHIELD.getSlotIdx(), ItemID.TWISTED_BUCKLER, "Twisted buckler")
        );

        HelperGearSwitcher.SwitchPlan okPlan = HelperGearSwitcher.planGearSwitch(config, inv, worn1hPlusShield, 2);
        assertFalse(okPlan.isBlockedTwoHandedForFullInventory());
        assertEquals(1, okPlan.getActions().size());
        assertEquals(ItemID.BOW_OF_FAERDHINEN_INFINITE, okPlan.getActions().get(0).getItemId());

        HelperGearSwitcher.SwitchPlan blocked = HelperGearSwitcher.planGearSwitch(config, inv, worn1hPlusShield, 0);
        assertTrue(blocked.isBlockedTwoHandedForFullInventory());
        assertTrue(blocked.getActions().isEmpty());
    }

    @Test
    public void testCaptureBaseArmourAndMerge()
    {
        List<String> magicEntries = HelperGearSwitcher.parseConfiguredEntries("bloodbark body, occult");
        List<HelperGearSwitcher.WornItemSnapshot> meleeWorn = Arrays.asList(
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.WEAPON.getSlotIdx(), ItemID.OSMUMTENS_FANG, "Osmumten's fang"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.SHIELD.getSlotIdx(), ItemID.INFERNAL_DEFENDER, "Avernic defender"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.AMMO.getSlotIdx(), ItemID.DRAGON_ARROW, "Dragon arrow"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.BODY.getSlotIdx(), ItemID.BANDOS_CHESTPLATE, "Bandos chestplate"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.LEGS.getSlotIdx(), ItemID.BANDOS_SKIRT, "Bandos tassets")
        );

        List<Integer> captured = HelperGearSwitcher.captureBaseArmour(true, meleeWorn, magicEntries);
        assertEquals(Arrays.asList(ItemID.BANDOS_CHESTPLATE, ItemID.BANDOS_SKIRT), captured);

        List<String> merged = HelperGearSwitcher.withBaseArmour(
                HelperGearSwitcher.parseConfiguredEntries("fang"), captured);
        assertEquals(Arrays.asList(
                "osmumten's fang",
                String.valueOf(ItemID.BANDOS_CHESTPLATE),
                String.valueOf(ItemID.BANDOS_SKIRT)
        ), merged);

        List<HelperGearSwitcher.WornItemSnapshot> hybridWithMagic = Arrays.asList(
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.AMULET.getSlotIdx(), ItemID.OCCULT_NECKLACE, "Occult necklace"),
                new HelperGearSwitcher.WornItemSnapshot(
                        EquipmentInventorySlot.BODY.getSlotIdx(), ItemID.BANDOS_CHESTPLATE, "Bandos chestplate")
        );
        assertNull(HelperGearSwitcher.captureBaseArmour(true, hybridWithMagic, magicEntries));
        assertNull(HelperGearSwitcher.captureBaseArmour(false, meleeWorn, magicEntries));
    }

    @Test
    public void testDebounceAndRoleLock()
    {
        HelperGearSwitcher switcher = new HelperGearSwitcher();
        long[] now = {10_000L};
        switcher.setClockForTest(() -> now[0]);
        List<HelperGearSwitcher.EquipAction> dispatched = new ArrayList<>();
        switcher.setDispatcherForTest(dispatched::add);

        HelperGearSwitcher.SwitchPlan plan = new HelperGearSwitcher.SwitchPlan(
                Collections.singletonList(new HelperGearSwitcher.EquipAction(0, ItemID.OSMUMTENS_FANG, "Fang", "Wield", 2)),
                false
        );

        assertTrue(switcher.tryDispatch("MELEE", plan, 10, null));
        assertFalse(switcher.tryDispatch("MELEE", plan, 11, null));
        now[0] += 500L;
        assertFalse(switcher.tryDispatch("MELEE", plan, 12, null));
        now[0] += 600L;
        assertTrue(switcher.tryDispatch("MELEE", plan, 12, null));
        // Switching to a different style bypasses same-style cooldown
        assertTrue(switcher.tryDispatch("RANGED", plan, 12, null));
        assertEquals(3, dispatched.size());

        switcher.lockRole("MAGIC_LARVA", 20, 2);
        assertTrue(switcher.isRoleLocked(20));
        assertTrue(switcher.isRoleLocked(21));
        assertFalse(switcher.isRoleLocked(22));
        assertEquals("MAGIC_LARVA", switcher.getLockedRole());

        switcher.reset();
        assertNull(switcher.getLockedRole());
        assertFalse(switcher.isRoleLocked(20));
    }

    @Test
    public void testBuildManualWeaponStyleMap()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                invItem(0, ItemID.SCORCHING_BOW, "Scorching bow", new String[]{null, "Wield"}, null),
                invItem(1, ItemID.SLAYER_STAFF, "Slayer's staff", new String[]{null, "Wield"}, null),
                invItem(2, ItemID.DARKLIGHT, "Darklight", new String[]{null, "Wield"}, null),
                invItem(3, ItemID.CRYSTAL_HALBERD_NEW, "Crystal halberd", new String[]{null, "Wield"}, null),
                invItem(4, ItemID.INFERNAL_DEFENDER, "Avernic defender", new String[]{null, "Wield"}, null),
                invItem(5, ItemID.BANDOS_CHESTPLATE, "Bandos chestplate", new String[]{null, "Wear"}, null),
                invItem(6, ItemID.SHARK, "Shark", new String[]{null, "Eat"}, null)
        );

        Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> map = HelperGearSwitcher.buildManualWeaponStyleMap(
                inv,
                HelperGearSwitcher.parseConfiguredEntries("chally"),
                HelperGearSwitcher.parseConfiguredEntries("darklight"),
                HelperGearSwitcher.parseConfiguredEntries("slayer's staff"),
                HelperGearSwitcher.parseConfiguredEntries("scobo")
        );

        assertEquals(4, map.size());
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.RANGED, map.get(ItemID.SCORCHING_BOW));
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.MAGIC, map.get(ItemID.SLAYER_STAFF));
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.MELEE, map.get(ItemID.DARKLIGHT));
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.MELEE_SPEC, map.get(ItemID.CRYSTAL_HALBERD_NEW));
        assertNull(map.get(ItemID.INFERNAL_DEFENDER));
        assertNull(map.get(ItemID.BANDOS_CHESTPLATE));
        assertNull(map.get(ItemID.SHARK));
    }
}
