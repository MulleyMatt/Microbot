package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FortisFremennikGearSwitcherTest
{
    @Test
    public void testMatchesCrwysRecolorsAndVariants()
    {
        List<String> ranged = FortisFremennikGearSwitcher.parseConfiguredEntries(
                "Bow of faerdhinen, Crystal helm, Crystal body, Necklace of anguish"
        );
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                ranged, ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, "Bow of faerdhinen (c)"
        ));
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                ranged, ItemID.CRYSTAL_HELMET_CRWYS, "Crystal helm (Crwys)"
        ));
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                ranged, ItemID.CRYSTAL_CHESTPLATE_CRWYS, "Crystal body (Crwys)"
        ));
        assertFalse(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                ranged, ItemID.CRYSTAL_HELMET_INACTIVE, "Crystal helm (inactive)"
        ));

        List<String> melee = FortisFremennikGearSwitcher.parseConfiguredEntries(
                "Serpentine helm, Eclipse moon chestplate, Amulet of fury, Osmumten's fang, Abyssal tentacle, Noxious halberd, Avernic defender"
        );
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                melee, ItemID.ECLIPSE_MOON_CHESTPLATE_DEGRADED, "Eclipse moon chestplate"
        ));
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                melee, ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER, "Ghommal's avernic defender 5 (T)"
        ));
        assertTrue(FortisFremennikGearSwitcher.matchesAnyConfiguredEntry(
                melee, ItemID.SERPENTINE_HELM_CHARGED_CYAN, "Tanzanite helm"
        ));
    }

    @Test
    public void testMeleeSwitchPicksOneWeaponOrdersDefenderAfterMainHandAndOmitsOffhandFor2H()
    {
        List<String> meleeEntries = FortisFremennikGearSwitcher.parseConfiguredEntries(
                "Serpentine helm, Eclipse moon chestplate, Amulet of fury, Osmumten's fang, Abyssal tentacle, Noxious halberd, Avernic defender"
        );
        String[] wear = {"Wear", null, null, null, null};
        String[] wield = {"Wield", null, null, null, null};

        List<FortisFremennikGearSwitcher.InventoryItemSnapshot> invWithFangAndTent = Arrays.asList(
                new FortisFremennikGearSwitcher.InventoryItemSnapshot(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, wield, null),
                new FortisFremennikGearSwitcher.InventoryItemSnapshot(1, ItemID.ABYSSAL_TENTACLE, "Abyssal tentacle", false, wield, null),
                new FortisFremennikGearSwitcher.InventoryItemSnapshot(2, ItemID.OSMUMTENS_FANG, "Osmumten's fang", false, wield, null),
                new FortisFremennikGearSwitcher.InventoryItemSnapshot(3, ItemID.SERPENTINE_HELM_CHARGED, "Serpentine helm", false, wear, null)
        );

        FortisFremennikGearSwitcher.SwitchPlan fangPlan = FortisFremennikGearSwitcher.planGearSwitch(
                meleeEntries,
                invWithFangAndTent,
                ItemID.SANGUINESTI_STAFF,
                "Sanguinesti staff",
                false,
                4
        );
        assertFalse(fangPlan.isBlockedTwoHandedForFullInventory());
        assertEquals(3, fangPlan.getActions().size());
        assertEquals(ItemID.SERPENTINE_HELM_CHARGED, fangPlan.getActions().get(0).getItemId());
        assertEquals(ItemID.OSMUMTENS_FANG, fangPlan.getActions().get(1).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, fangPlan.getActions().get(2).getItemId());

        // When only Noxious halberd (2H) is listed/carried, Avernic defender is omitted
        List<String> halberdEntries = FortisFremennikGearSwitcher.parseConfiguredEntries(
                "Noxious halberd, Avernic defender"
        );
        FortisFremennikGearSwitcher.SwitchPlan halberdPlan = FortisFremennikGearSwitcher.planGearSwitch(
                halberdEntries,
                Arrays.asList(
                        new FortisFremennikGearSwitcher.InventoryItemSnapshot(0, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, wield, null),
                        new FortisFremennikGearSwitcher.InventoryItemSnapshot(1, ItemID.NOXIOUS_HALBERD, "Noxious halberd", false, wield, null)
                ),
                ItemID.ABYSSAL_TENTACLE,
                "Abyssal tentacle",
                false,
                4
        );
        assertEquals(1, halberdPlan.getActions().size());
        assertEquals(ItemID.NOXIOUS_HALBERD, halberdPlan.getActions().get(0).getItemId());
    }

    @Test
    public void testBlocksTwoHandedSwitchWhenInventoryFullAndWearingOffhand()
    {
        List<String> ranged = FortisFremennikGearSwitcher.parseConfiguredEntries("Bow of faerdhinen");
        String[] wield = {"Wield", null, null, null, null};
        FortisFremennikGearSwitcher.SwitchPlan plan = FortisFremennikGearSwitcher.planGearSwitch(
                ranged,
                Arrays.asList(
                        new FortisFremennikGearSwitcher.InventoryItemSnapshot(0, ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, "Bow of faerdhinen (c)", false, wield, null)
                ),
                ItemID.OSMUMTENS_FANG,
                "Osmumten's fang",
                true,
                0
        );
        assertTrue(plan.isBlockedTwoHandedForFullInventory());
        assertTrue(plan.getActions().isEmpty());
    }

    @Test
    public void testManualTargetLockExpiresAndClearsOnDeathOrReset()
    {
        FortisFremennikGearSwitcher switcher = new FortisFremennikGearSwitcher();
        switcher.lockManualTarget(FortisFremennikGearSwitcher.FremStyle.MELEE, 42, 10);

        assertEquals(42, switcher.getLockedManualNpcIndex());
        assertEquals(FortisFremennikGearSwitcher.FremStyle.MELEE, switcher.getActiveLockedStyle(10, true));
        assertEquals(FortisFremennikGearSwitcher.FremStyle.MELEE, switcher.getActiveLockedStyle(12, true));

        // Expired at tick 10 + MANUAL_TARGET_LOCK_TICKS (13)
        assertEquals(null, switcher.getActiveLockedStyle(13, true));
        assertEquals(-1, switcher.getLockedManualNpcIndex());

        // Clears immediately when locked NPC dies
        switcher.lockManualTarget(FortisFremennikGearSwitcher.FremStyle.RANGED, 55, 20);
        assertEquals(null, switcher.getActiveLockedStyle(21, false));
        assertEquals(-1, switcher.getLockedManualNpcIndex());

        // Clears on reset()
        switcher.lockManualTarget(FortisFremennikGearSwitcher.FremStyle.MAGIC, 66, 30);
        switcher.reset();
        assertEquals(-1, switcher.getLockedManualNpcIndex());
        assertEquals(null, switcher.getActiveLockedStyle(30, true));
    }
}
