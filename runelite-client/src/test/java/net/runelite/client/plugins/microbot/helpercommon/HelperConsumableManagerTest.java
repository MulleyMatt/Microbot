package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HelperConsumableManagerTest
{
    private static HelperGearSwitcher.InventoryItemSnapshot item(int slot, int id, String name, String option)
    {
        return new HelperGearSwitcher.InventoryItemSnapshot(
                slot, id, name, false, new String[]{null, option}, null);
    }

    private static HelperConsumableManager.ConsumableInput.ConsumableInputBuilder baseInput(
            List<HelperGearSwitcher.InventoryItemSnapshot> inv, int tick)
    {
        return HelperConsumableManager.ConsumableInput.builder()
                .active(true)
                .playerAlive(true)
                .blockingUiOpen(false)
                .inventory(inv)
                .currentHp(60)
                .maxHp(99)
                .currentPrayer(50)
                .maxPrayer(99)
                .maxCombatStatDrain(0)
                .poisonVarp(0)
                .staminaActive(true)
                .runEnergy(100)
                .currentTick(tick)
                .autoEatFood(true)
                .eatAtHp(60)
                .comboEatAtHp(35)
                .preferredFoodId(-1)
                .useSaradominBrews(true)
                .preferBrewsFirst(false)
                .autoRestorePrayer(true)
                .prayerThreshold(25)
                .autoBrewRestorePairing(true)
                .brewSipsPerRestore(3)
                .autoDrinkAntiVenom(true)
                .autoDrinkStamina(true)
                .staminaEnergyThreshold(40);
    }

    @Test
    public void testCriticalComboEatQueuesHardFoodBrewAndKarambwan()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID.MANTARAY, "Manta ray", "Eat"),
                item(1, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", "Drink"),
                item(2, ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", "Eat")
        );

        List<HelperConsumableManager.ConsumableAction> actions = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(30).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );

        assertEquals(3, actions.size());
        assertEquals(HelperConsumableManager.ActionType.HARD_FOOD, actions.get(0).getType());
        assertEquals(HelperConsumableManager.ActionType.SARADOMIN_BREW, actions.get(1).getType());
        assertEquals(HelperConsumableManager.ActionType.KARAMBWAN, actions.get(2).getType());
    }

    @Test
    public void testNormalHealOrderAndCooldowns()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID.SHARK, "Shark", "Eat"),
                item(1, ItemID._3DOSEPOTIONOFSARADOMIN, "Saradomin brew(3)", "Drink"),
                item(2, ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", "Eat")
        );

        List<HelperConsumableManager.ConsumableAction> foodFirst = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(55).preferBrewsFirst(false).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, foodFirst.size());
        assertEquals(HelperConsumableManager.ActionType.HARD_FOOD, foodFirst.get(0).getType());

        List<HelperConsumableManager.ConsumableAction> brewFirst = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(55).preferBrewsFirst(true).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, brewFirst.size());
        assertEquals(HelperConsumableManager.ActionType.SARADOMIN_BREW, brewFirst.get(0).getType());

        // On tick 11: hard food (3t) and potion (3t) on cooldown, karambwan (2t) still ready
        List<HelperConsumableManager.ConsumableAction> onCooldown = HelperConsumableManager.planTickActions(
                baseInput(inv, 11).currentHp(55).build(),
                10, 10, 10, 0
        );
        assertTrue(onCooldown.isEmpty());

        List<HelperConsumableManager.ConsumableAction> karambwanReady = HelperConsumableManager.planTickActions(
                baseInput(inv, 12).currentHp(55).build(),
                10, 10, 10, 0
        );
        assertEquals(1, karambwanReady.size());
        assertEquals(HelperConsumableManager.ActionType.KARAMBWAN, karambwanReady.get(0).getType());
    }

    @Test
    public void testHazardousFoodItemsAreNeverSelected()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID.ROCKCAKE, "Dwarven rock cake", "Eat"),
                item(1, ItemID.DS2_ORB, "Locator orb", "Feel"),
                item(2, ItemID.NIGHTSHADE, "Cave nightshade", "Eat")
        );

        List<HelperConsumableManager.ConsumableAction> actions = HelperConsumableManager.planTickActions(
                baseInput(inv, 5).currentHp(30).preferredFoodId(ItemID.ROCKCAKE).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertTrue(actions.isEmpty());
    }

    @Test
    public void testBrewRestorePairingAndLowestDosePrayerAndOverrides()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID._4DOSE2RESTORE, "Super restore(4)", "Drink"),
                item(1, ItemID._1DOSE2RESTORE, "Super restore(1)", "Drink"),
                item(2, ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", "Drink"),
                item(3, ItemID._1DOSEPRAYERRESTORE, "Prayer potion(1)", "Drink")
        );

        HelperConsumableManager manager = new HelperConsumableManager();
        List<HelperConsumableManager.ConsumableAction> dispatched = new ArrayList<>();
        manager.setDispatcherForTest(dispatched::add);

        // Sip count reached -> stat restore (lowest dose)
        List<HelperConsumableManager.ConsumableAction> sipRestore = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(90).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 3
        );
        assertEquals(1, sipRestore.size());
        assertEquals(HelperConsumableManager.ActionType.STAT_RESTORE, sipRestore.get(0).getType());
        assertEquals(ItemID._1DOSE2RESTORE, sipRestore.get(0).getItemId());

        // Stat drain after 1 brew sip -> stat restore
        List<HelperConsumableManager.ConsumableAction> drainRestore = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(90).maxCombatStatDrain(5).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 1
        );
        assertEquals(1, drainRestore.size());
        assertEquals(HelperConsumableManager.ActionType.STAT_RESTORE, drainRestore.get(0).getType());

        // Prayer needed with 0 brew sips -> lowest dose prayer potion
        List<HelperConsumableManager.ConsumableAction> prayerOnly = manager.tryConsumeTick(
                null, null, baseInput(inv, 10).currentHp(90).currentPrayer(10).build()
        );
        assertEquals(1, prayerOnly.size());
        assertEquals(HelperConsumableManager.ActionType.PRAYER_RESTORE, prayerOnly.get(0).getType());
        assertEquals(ItemID._1DOSEPRAYERRESTORE, prayerOnly.get(0).getItemId());
        assertEquals(10, manager.getLastPotionTick());
        assertEquals(0, manager.getBrewSipsSinceRestore());
        assertEquals(1, dispatched.size());

        // Domain override takes precedence over default rank
        List<HelperGearSwitcher.InventoryItemSnapshot> raidInv = Arrays.asList(
                item(0, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", "Drink"),
                item(1, ItemID.RAIDS_VIAL_XERICAID_1, "Xeric's aid(1)", "Drink")
        );
        List<HelperConsumableManager.ConsumableAction> raidHeal = HelperConsumableManager.planTickActions(
                baseInput(raidInv, 20)
                        .currentHp(50)
                        .preferBrewsFirst(true)
                        .extraHealPotionIds(new int[]{ItemID.RAIDS_VIAL_XERICAID_1})
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, raidHeal.size());
        assertEquals(ItemID.RAIDS_VIAL_XERICAID_1, raidHeal.get(0).getItemId());
    }

    @Test
    public void testAntiVenomSuppressedAtCriticalHpAndStaminaTriggers()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID.ANTIVENOM_1, "Anti-venom+(1)", "Drink"),
                item(1, ItemID._1DOSESTAMINA, "Stamina potion(1)", "Drink"),
                item(2, ItemID._4DOSESTAMINA, "Stamina potion(4)", "Drink")
        );

        // Suppressed at critical HP
        List<HelperConsumableManager.ConsumableAction> criticalPoison = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(30).poisonVarp(1000).autoEatFood(false).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertTrue(criticalPoison.isEmpty());

        List<HelperConsumableManager.ConsumableAction> poisonCure = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(80).poisonVarp(1000).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, poisonCure.size());
        assertEquals(HelperConsumableManager.ActionType.ANTI_VENOM, poisonCure.get(0).getType());

        List<HelperConsumableManager.ConsumableAction> staminaSip = HelperConsumableManager.planTickActions(
                baseInput(inv, 10).currentHp(80).staminaActive(false).runEnergy(25).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, staminaSip.size());
        assertEquals(HelperConsumableManager.ActionType.STAMINA, staminaSip.get(0).getType());
        assertEquals(ItemID._1DOSESTAMINA, staminaSip.get(0).getItemId());
    }

    @Test
    public void testMaintainAntiVenomImmunitySipsOnlyAntiVenomPlusAndNeverSanfew()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithAv = Arrays.asList(
                item(0, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", "Drink"),
                item(1, ItemID.ANTIDOTE__4, "Antidote++(4)", "Drink"),
                item(2, ItemID.ANTIVENOM_3, "Anti-venom+(3)", "Drink"),
                item(3, ItemID.EXTENDED_ANTIVENOM_1, "Extended anti-venom+(1)", "Drink")
        );

        // Opt-in enabled at poisonVarp = -20 (plain antipoison from Sanfew) -> sips lowest-dose Extended anti-venom+
        List<HelperConsumableManager.ConsumableAction> sipExtended = HelperConsumableManager.planTickActions(
                baseInput(invWithAv, 10)
                        .currentHp(80)
                        .poisonVarp(-20)
                        .maintainAntiVenomImmunity(true)
                        .antiVenomImmunityVarpCutoff(-38)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, sipExtended.size());
        assertEquals(HelperConsumableManager.ActionType.ANTI_VENOM, sipExtended.get(0).getType());
        assertEquals(ItemID.EXTENDED_ANTIVENOM_1, sipExtended.get(0).getItemId());

        // Already venom-immune (< -38) -> no sip
        List<HelperConsumableManager.ConsumableAction> alreadyImmune = HelperConsumableManager.planTickActions(
                baseInput(invWithAv, 10)
                        .currentHp(80)
                        .poisonVarp(-39)
                        .maintainAntiVenomImmunity(true)
                        .antiVenomImmunityVarpCutoff(-38)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertTrue(alreadyImmune.isEmpty());

        // Only Sanfew / Antidote++ present at poisonVarp = -20 -> never wastes them
        List<HelperGearSwitcher.InventoryItemSnapshot> sanfewOnly = Arrays.asList(
                item(0, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", "Drink"),
                item(1, ItemID.ANTIDOTE__4, "Antidote++(4)", "Drink")
        );
        List<HelperConsumableManager.ConsumableAction> noWaste = HelperConsumableManager.planTickActions(
                baseInput(sanfewOnly, 10)
                        .currentHp(80)
                        .poisonVarp(-20)
                        .maintainAntiVenomImmunity(true)
                        .antiVenomImmunityVarpCutoff(-38)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertTrue(noWaste.isEmpty());

        // Default backwards compatibility (maintainAntiVenomImmunity = false) at poisonVarp = 0 -> no sip
        List<HelperConsumableManager.ConsumableAction> defaultOff = HelperConsumableManager.planTickActions(
                baseInput(invWithAv, 10).currentHp(80).poisonVarp(0).build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertTrue(defaultOff.isEmpty());
    }

    @Test
    public void testPriorityAntiVenomMaintenancePreemptsBrewRestoreAndNormalPrayerButNotCriticalHpOrEmergencyPrayer()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                item(0, ItemID.ANGLERFISH, "Anglerfish", "Eat"),
                item(1, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", "Drink"),
                item(2, ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", "Eat"),
                item(3, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", "Drink"),
                item(4, ItemID.ANTIVENOM_3, "Anti-venom+(3)", "Drink")
        );

        // 1a. Preempts normal-HP brew when preferBrewsFirst=true (solid food may still pair in same OSRS tick)
        List<HelperConsumableManager.ConsumableAction> vsBrew = HelperConsumableManager.planTickActions(
                baseInput(inv, 10)
                        .currentHp(55)
                        .currentPrayer(50)
                        .preferBrewsFirst(true)
                        .poisonVarp(-41)
                        .maintainAntiVenomImmunity(true)
                        .prioritizeAntiVenomImmunityMaintenance(true)
                        .antiVenomImmunityVarpCutoff(-41)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(HelperConsumableManager.ActionType.ANTI_VENOM, vsBrew.get(0).getType());
        assertTrue("Must not queue Saradomin brew on same tick as priority Anti-venom+",
                vsBrew.stream().noneMatch(a -> a.getType() == HelperConsumableManager.ActionType.SARADOMIN_BREW));

        // 1b. Preempts brew-restore pairing (brewSipsSinceRestore=2)
        List<HelperConsumableManager.ConsumableAction> vsRestore = HelperConsumableManager.planTickActions(
                baseInput(inv, 10)
                        .currentHp(80)
                        .currentPrayer(50)
                        .poisonVarp(-41)
                        .maintainAntiVenomImmunity(true)
                        .prioritizeAntiVenomImmunityMaintenance(true)
                        .antiVenomImmunityVarpCutoff(-41)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 2
        );
        assertEquals(1, vsRestore.size());
        assertEquals(HelperConsumableManager.ActionType.ANTI_VENOM, vsRestore.get(0).getType());

        // 1c. Preempts normal prayer restore when prayer (20) > emergency floor (15)
        List<HelperConsumableManager.ConsumableAction> vsNormalPrayer = HelperConsumableManager.planTickActions(
                baseInput(inv, 10)
                        .currentHp(80)
                        .currentPrayer(20)
                        .poisonVarp(-41)
                        .maintainAntiVenomImmunity(true)
                        .prioritizeAntiVenomImmunityMaintenance(true)
                        .antiVenomImmunityVarpCutoff(-41)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, vsNormalPrayer.size());
        assertEquals(HelperConsumableManager.ActionType.ANTI_VENOM, vsNormalPrayer.get(0).getType());

        // 2. Does NOT preempt critical HP combo-eat (hp=30 <= 35)
        List<HelperConsumableManager.ConsumableAction> vsCritical = HelperConsumableManager.planTickActions(
                baseInput(inv, 10)
                        .currentHp(30)
                        .currentPrayer(50)
                        .poisonVarp(-41)
                        .maintainAntiVenomImmunity(true)
                        .prioritizeAntiVenomImmunityMaintenance(true)
                        .antiVenomImmunityVarpCutoff(-41)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(3, vsCritical.size());
        assertEquals(HelperConsumableManager.ActionType.HARD_FOOD, vsCritical.get(0).getType());
        assertEquals(HelperConsumableManager.ActionType.SARADOMIN_BREW, vsCritical.get(1).getType());
        assertEquals(HelperConsumableManager.ActionType.KARAMBWAN, vsCritical.get(2).getType());

        // 3. Does NOT preempt emergency prayer restore (prayer=10 <= 15)
        List<HelperConsumableManager.ConsumableAction> vsEmergencyPrayer = HelperConsumableManager.planTickActions(
                baseInput(inv, 10)
                        .currentHp(80)
                        .currentPrayer(10)
                        .poisonVarp(-41)
                        .maintainAntiVenomImmunity(true)
                        .prioritizeAntiVenomImmunityMaintenance(true)
                        .antiVenomImmunityVarpCutoff(-41)
                        .build(),
                Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, 0
        );
        assertEquals(1, vsEmergencyPrayer.size());
        assertEquals(HelperConsumableManager.ActionType.PRAYER_RESTORE, vsEmergencyPrayer.get(0).getType());
    }
}
