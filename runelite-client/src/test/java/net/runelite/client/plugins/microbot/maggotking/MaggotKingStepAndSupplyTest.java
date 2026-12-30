package net.runelite.client.plugins.microbot.maggotking;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class MaggotKingStepAndSupplyTest
{
    @Test
    public void testFullProgressionChainAcrossEveryStep()
    {
        // Null context defaults to PREPARE_SCOUT_AND_CHEST_SUPPLIES
        assertEquals(MaggotKingStep.PREPARE_SCOUT_AND_CHEST_SUPPLIES, MaggotKingStep.resolveStep(null));

        // 1. PREPARE_SCOUT_AND_CHEST_SUPPLIES (outside Vampyrium, not near portal, missing mats)
        MaggotKingStep.ProgressionContext prepCtx = baseContext()
                .hasMissingScoutOrChestSupplies(true)
                .playerWorldPoint(new WorldPoint(3222, 3218, 0))
                .build();
        assertEquals(MaggotKingStep.PREPARE_SCOUT_AND_CHEST_SUPPLIES, MaggotKingStep.resolveStep(prepCtx));

        // 2. TELEPORT_TO_CASTLE_DRAKAN (outside Vampyrium, supplies ready, far from portal)
        MaggotKingStep.ProgressionContext tpCtx = baseContext()
                .playerWorldPoint(new WorldPoint(3222, 3218, 0))
                .build();
        assertEquals(MaggotKingStep.TELEPORT_TO_CASTLE_DRAKAN, MaggotKingStep.resolveStep(tpCtx));

        // 3. ENTER_VAMPYRIUM_PORTAL (near Castle Drakan portal)
        MaggotKingStep.ProgressionContext portalCtx = baseContext()
                .playerWorldPoint(MaggotKingIds.CASTLE_DRAKAN_PORTAL)
                .build();
        assertEquals(MaggotKingStep.ENTER_VAMPYRIUM_PORTAL, MaggotKingStep.resolveStep(portalCtx));

        // 4. TRAVEL_TO_ARANEI_SCOUT (in Vampyrium, scout not unlocked, far from rescue)
        MaggotKingStep.ProgressionContext travelRescueCtx = baseContext()
                .inVampyrium(true)
                .playerWorldPoint(MaggotKingIds.VAMPYRIUM_PORTAL_ARRIVAL)
                .build();
        assertEquals(MaggotKingStep.TRAVEL_TO_ARANEI_SCOUT, MaggotKingStep.resolveStep(travelRescueCtx));

        // 5. RESCUE_ARANEI_SCOUT (near rescue spot) with both sub-actions
        MaggotKingStep.ProgressionContext rescueCtx = baseContext()
                .inVampyrium(true)
                .bulliedScoutOrSanguidaeVisible(true)
                .playerWorldPoint(MaggotKingIds.ARANEI_SCOUT_RESCUE)
                .build();
        assertEquals(MaggotKingStep.RESCUE_ARANEI_SCOUT, MaggotKingStep.resolveStep(rescueCtx));
        String killSub = MaggotKingStep.describeSubAction(MaggotKingStep.RESCUE_ARANEI_SCOUT, rescueCtx, 3);
        assertTrue(killSub.contains("3x Sanguidae"));
        String talkSub = MaggotKingStep.describeSubAction(MaggotKingStep.RESCUE_ARANEI_SCOUT, rescueCtx, 0);
        assertTrue(talkSub.contains("Talk to Aranei scout"));

        // 6. BUILD_SANGVESTI_BANK_CHEST (both east-side scout prompt and west-side build prompt)
        MaggotKingStep.ProgressionContext chestEastCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .playerWorldPoint(MaggotKingIds.EAST_ARANEI_SCOUT)
                .build();
        assertEquals(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, MaggotKingStep.resolveStep(chestEastCtx));
        assertTrue(MaggotKingStep.describeSubAction(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, chestEastCtx, 0)
                .contains("Sangvesti"));

        MaggotKingStep.ProgressionContext chestWestCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertEquals(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, MaggotKingStep.resolveStep(chestWestCtx));
        assertTrue(MaggotKingStep.describeSubAction(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, chestWestCtx, 0)
                .contains("Build on Bank chest space"));

        MaggotKingStep.ProgressionContext chestMissingCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .hasMissingScoutOrChestSupplies(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertTrue(MaggotKingStep.describeSubAction(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, chestMissingCtx, 0)
                .contains("Missing build mats/tools"));

        // 7. Optional CLEAR_PILLAR_RUBBLE (requires all 5 gates)
        MaggotKingStep.ProgressionContext rubbleReadyCtx = rubbleReadyBuilder().build();
        assertEquals(MaggotKingStep.CLEAR_PILLAR_RUBBLE, MaggotKingStep.resolveStep(rubbleReadyCtx));

        // Each disabled gate skips CLEAR_PILLAR_RUBBLE
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT,
                MaggotKingStep.resolveStep(rubbleReadyBuilder().includePillarShortcutStep(false).build()));
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT,
                MaggotKingStep.resolveStep(rubbleReadyBuilder().pillarRubbleCleared(true).build()));
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT,
                MaggotKingStep.resolveStep(rubbleReadyBuilder().agilityLevel(72).build()));
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT,
                MaggotKingStep.resolveStep(rubbleReadyBuilder().hasPickaxe(false).build()));

        // 8. BANK_AND_RESTOCK (missing boss supplies or bank open)
        MaggotKingStep.ProgressionContext restockCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .bankChestBuiltVarbit(true)
                .hasMissingBossSupplies(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertEquals(MaggotKingStep.BANK_AND_RESTOCK, MaggotKingStep.resolveStep(restockCtx));

        MaggotKingStep.ProgressionContext bankOpenCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .bankChestBuiltVarbit(true)
                .hasMissingBossSupplies(false)
                .bankOpen(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertEquals(MaggotKingStep.BANK_AND_RESTOCK, MaggotKingStep.resolveStep(bankOpenCtx));

        // 9. FOLLOW_WEST_ARANEI_SCOUT (west side of Vampyrium, restocked)
        MaggotKingStep.ProgressionContext followWestCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .bankChestBuiltVarbit(true)
                .playerWorldPoint(MaggotKingIds.WEST_ARANEI_SCOUT)
                .build();
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT, MaggotKingStep.resolveStep(followWestCtx));

        // 10. TRAVEL_TO_LAIR (east side of Vampyrium, restocked)
        MaggotKingStep.ProgressionContext travelLairCtx = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .bankChestBuiltVarbit(true)
                .playerWorldPoint(MaggotKingIds.EAST_ARANEI_SCOUT)
                .build();
        assertEquals(MaggotKingStep.TRAVEL_TO_LAIR, MaggotKingStep.resolveStep(travelLairCtx));

        // 11. FIGHT_MAGGOT_KING (in instance with boss alive)
        MaggotKingStep.ProgressionContext fightCtx = baseContext()
                .inInstance(true)
                .bossAlive(true)
                .build();
        assertEquals(MaggotKingStep.FIGHT_MAGGOT_KING, MaggotKingStep.resolveStep(fightCtx));

        // 12. LOOT_CORPSE (in instance with corpse present and boss dead)
        MaggotKingStep.ProgressionContext lootCtx = baseContext()
                .inInstance(true)
                .bossAlive(false)
                .corpsePresent(true)
                .build();
        assertEquals(MaggotKingStep.LOOT_CORPSE, MaggotKingStep.resolveStep(lootCtx));

        // 12b. LOOT_CORPSE during death animation before corpse spawns
        MaggotKingStep.ProgressionContext dyingCtx = baseContext()
                .inInstance(true)
                .bossAlive(false)
                .corpsePresent(false)
                .bossDying(true)
                .build();
        assertEquals(MaggotKingStep.LOOT_CORPSE, MaggotKingStep.resolveStep(dyingCtx));
        assertTrue(MaggotKingStep.describeSubAction(MaggotKingStep.LOOT_CORPSE, dyingCtx, 0)
                .contains("wait for corpse"));

        // 12c. LOOT_CORPSE while waiting for respawn after corpse despawns
        MaggotKingStep.ProgressionContext respawnWaitCtx = baseContext()
                .inInstance(true)
                .bossAlive(false)
                .corpsePresent(false)
                .waitingForRespawn(true)
                .build();
        assertEquals(MaggotKingStep.LOOT_CORPSE, MaggotKingStep.resolveStep(respawnWaitCtx));
        assertTrue(MaggotKingStep.describeSubAction(MaggotKingStep.LOOT_CORPSE, respawnWaitCtx, 0)
                .contains("respawning"));

        // 13. RECOVER_GRAVESTONE (recently died in lair)
        MaggotKingStep.ProgressionContext deathCtx = baseContext()
                .recentlyDiedInLair(true)
                .build();
        assertEquals(MaggotKingStep.RECOVER_GRAVESTONE, MaggotKingStep.resolveStep(deathCtx));
    }

    @Test
    public void testObservedFallbackLatchesBypassMissingVarbits()
    {
        MaggotKingStep.ProgressionContext scoutLatched = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(false)
                .scoutTalkedAfterVarbit(false)
                .observedScoutUnlocked(true)
                .bankChestBuiltVarbit(false)
                .observedBankChestBuilt(false)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertTrue(scoutLatched.isScoutUnlocked());
        assertFalse(scoutLatched.isBankChestBuilt());
        assertEquals(MaggotKingStep.BUILD_SANGVESTI_BANK_CHEST, MaggotKingStep.resolveStep(scoutLatched));

        MaggotKingStep.ProgressionContext chestLatched = baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(false)
                .scoutTalkedAfterVarbit(false)
                .observedScoutUnlocked(true)
                .bankChestBuiltVarbit(false)
                .observedBankChestBuilt(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST)
                .build();
        assertTrue(chestLatched.isBankChestBuilt());
        assertEquals(MaggotKingStep.FOLLOW_WEST_ARANEI_SCOUT, MaggotKingStep.resolveStep(chestLatched));
    }

    @Test
    public void testSupplyCalculatorResolveEffectiveStageAndConstructionReadiness()
    {
        assertEquals(MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST,
                MaggotKingSupplyCalculator.resolveEffectiveStage(null, false));
        assertEquals(MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES,
                MaggotKingSupplyCalculator.resolveEffectiveStage(null, true));

        MaggotKingConfig autoConfig = new MaggotKingConfig() {};
        assertEquals(MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST,
                MaggotKingSupplyCalculator.resolveEffectiveStage(autoConfig, false));
        assertEquals(MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES,
                MaggotKingSupplyCalculator.resolveEffectiveStage(autoConfig, true));

        MaggotKingConfig stage1Config = new MaggotKingConfig()
        {
            @Override
            public SupplyPrepMode supplyPrepMode()
            {
                return SupplyPrepMode.SCOUT_AND_BANK_CHEST;
            }
        };
        assertEquals(MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST,
                MaggotKingSupplyCalculator.resolveEffectiveStage(stage1Config, true));

        MaggotKingConfig stage2Config = new MaggotKingConfig()
        {
            @Override
            public SupplyPrepMode supplyPrepMode()
            {
                return SupplyPrepMode.BOSS_SUPPLIES;
            }
        };
        assertEquals(MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES,
                MaggotKingSupplyCalculator.resolveEffectiveStage(stage2Config, false));

        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(70, false).startsWith("Ready (70/70"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(84, false).startsWith("Ready (84/70"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(67, true).contains("Ready w/ Crystal saw"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(69, false).contains("Need Crystal saw"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(62, false).contains("Spicy stew"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(66, true).contains("Spicy stew"));
        assertTrue(MaggotKingSupplyCalculator.describeConstructionReadiness(61, true).startsWith("Too low"));
    }

    @Test
    public void testStageOneRequirementsAndOptionalPickaxe()
    {
        MaggotKingConfig withPickaxe = new MaggotKingConfig()
        {
            @Override
            public boolean includePillarShortcutStep()
            {
                return true;
            }
        };
        List<MaggotKingSupplyCalculator.SupplyRequirement> reqs =
                MaggotKingSupplyCalculator.buildRequirements(withPickaxe, MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST, false);

        assertTrue(hasReq(reqs, ItemID.DRAKANS_MEDALLION, 1, false));
        assertTrue(hasReq(reqs, ItemID.POH_MAGIC_CRYSTAL, 1, false));
        assertTrue(hasReq(reqs, ItemID.CUPRONICKEL_BAR, 2, true));
        assertTrue(hasReq(reqs, ItemID.ADAMANTITE_BAR, 2, true));
        assertTrue(hasReq(reqs, ItemID.PLANK_IRONWOOD, 4, true));
        assertTrue(reqs.stream().anyMatch(r -> r.getDisplayName().equals("Hammer")));
        assertTrue(reqs.stream().anyMatch(r -> r.getDisplayName().equals("Saw")));
        assertTrue(reqs.stream().anyMatch(r -> r.getDisplayName().contains("Pickaxe")));
        assertTrue(hasReq(reqs, ItemID.ANGLERFISH, 6, true));

        // Pickaxe omitted once rubble is cleared or option disabled
        List<MaggotKingSupplyCalculator.SupplyRequirement> clearedReqs =
                MaggotKingSupplyCalculator.buildRequirements(withPickaxe, MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST, true);
        assertFalse(clearedReqs.stream().anyMatch(r -> r.getDisplayName().contains("Pickaxe")));

        MaggotKingConfig withoutPickaxe = new MaggotKingConfig()
        {
            @Override
            public boolean includePillarShortcutStep()
            {
                return false;
            }
        };
        List<MaggotKingSupplyCalculator.SupplyRequirement> disabledReqs =
                MaggotKingSupplyCalculator.buildRequirements(withoutPickaxe, MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST, false);
        assertFalse(disabledReqs.stream().anyMatch(r -> r.getDisplayName().contains("Pickaxe")));

        for (MaggotKingSupplyCalculator.SupplyRequirement req : reqs)
        {
            assertTrue("Expected positive ItemID for " + req.getDisplayName(), req.getPrimaryItemId() > 0);
        }
    }

    @Test
    public void testStageTwoRunePouchBankMirrorAndBatchScaling()
    {
        Client client = mock(Client.class);
        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.ANGLERFISH, 5),
                new Item(ItemID.BOOK_OF_THE_DEAD, 1)
        });
        when(worn.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DRAKANS_MEDALLION, 1),
                new Item(ItemID.SERPENTINE_HELM_CHARGED, 1)
        });

        // Rune pouch holds plenty of blood and cosmic, short on fire
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(Runes.BLOOD.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(500);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(Runes.COSMIC.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(200);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(Runes.FIRE.getId());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(40);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(0);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public int batchTrips()
            {
                return 3;
            }

            @Override
            public int foodCount()
            {
                return 10;
            }

            @Override
            public boolean bringThralls()
            {
                return true;
            }
        };

        MaggotKingSupplyCalculator calc = new MaggotKingSupplyCalculator(client, config);
        calc.updateProgressionFlags(true, true);

        try (MockedStatic<Rs2Bank> rs2Bank = Mockito.mockStatic(Rs2Bank.class))
        {
            rs2Bank.when(Rs2Bank::hasBankMirrorSnapshot).thenReturn(true);
            rs2Bank.when(() -> Rs2Bank.count(ItemID.ANGLERFISH)).thenReturn(15);

            List<MaggotKingSupplyCalculator.SupplyStatus> statuses = calc.evaluateStatuses();
            MaggotKingSupplyCalculator.SupplyStatus angler = findStatus(statuses, ItemID.ANGLERFISH);
            assertEquals(5, angler.getCarriedQuantity());
            assertEquals(20, angler.getTotalOwnedWithBank());
            assertEquals(30, angler.getRequiredForBatch());
            assertEquals(5, angler.getMissingFromInventory());
            assertEquals(10, angler.getMissingFromTotalOwned());

            MaggotKingSupplyCalculator.SupplyStatus blood = findStatus(statuses, Runes.BLOOD.getItemId());
            assertEquals(500, blood.getCarriedQuantity());
            assertEquals(0, blood.getMissingFromTotalOwned());

            MaggotKingSupplyCalculator.SupplyStatus fire = findStatus(statuses, Runes.FIRE.getItemId());
            assertEquals(40, fire.getCarriedQuantity());
            assertEquals(300, fire.getRequiredForBatch());
            assertEquals(60, fire.getMissingFromInventory());
            assertEquals(260, fire.getMissingFromTotalOwned());

            Set<Integer> bankIds = calc.getMissingBankItemIds();
            assertTrue(bankIds.contains(ItemID.ANGLERFISH));
            assertTrue(bankIds.contains(Runes.FIRE.getItemId()));
            assertFalse("Rune pouch IDs must not be added when player already carries a pouch",
                    bankIds.contains(ItemID.DIVINE_RUNE_POUCH));
            assertFalse(bankIds.contains(ItemID.DRAKANS_MEDALLION));
            assertFalse(bankIds.contains(ItemID.BOOK_OF_THE_DEAD));
            // Wearing charged Serpentine helm satisfies uncharged primary ID requirement
            assertEquals(1, findStatus(statuses, ItemID.SERPENTINE_HELM).getCarriedQuantity());
            assertFalse(bankIds.contains(ItemID.SERPENTINE_HELM));

            // Combo rune (lava rune) counted in bank for fire rune requirement
            rs2Bank.when(() -> Rs2Bank.count(ItemID.LAVARUNE)).thenReturn(60);
            MaggotKingSupplyCalculator.SupplyStatus fireWithCombo = findStatus(calc.evaluateStatuses(), Runes.FIRE.getItemId());
            assertEquals(100, fireWithCombo.getTotalOwnedWithBank());
            assertEquals(200, fireWithCombo.getMissingFromTotalOwned());

            Set<Integer> geIds = calc.getMissingTradeableItemIds();
            assertTrue(geIds.contains(ItemID.ANGLERFISH));
            assertTrue(geIds.contains(Runes.FIRE.getItemId()));
            assertFalse(geIds.contains(Runes.BLOOD.getItemId()));
            assertFalse("Untradeable Book of the dead excluded from GE filter",
                    geIds.contains(ItemID.BOOK_OF_THE_DEAD));
            assertFalse("Untradeable Drakan's medallion excluded from GE filter",
                    geIds.contains(ItemID.DRAKANS_MEDALLION));
        }

        // Null containers and batchTrips = 0 handled gracefully
        when(client.getItemContainer(InventoryID.INV)).thenReturn(null);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(null);
        MaggotKingConfig zeroBatchConfig = new MaggotKingConfig()
        {
            @Override
            public int batchTrips()
            {
                return 0;
            }
        };
        MaggotKingSupplyCalculator zeroCalc = new MaggotKingSupplyCalculator(client, zeroBatchConfig);
        zeroCalc.updateProgressionFlags(true, true);
        try (MockedStatic<Rs2Bank> rs2Bank = Mockito.mockStatic(Rs2Bank.class))
        {
            rs2Bank.when(Rs2Bank::hasBankMirrorSnapshot).thenReturn(false);
            List<MaggotKingSupplyCalculator.SupplyStatus> statuses = zeroCalc.evaluateStatuses();
            MaggotKingSupplyCalculator.SupplyStatus angler = findStatus(statuses, ItemID.ANGLERFISH);
            assertEquals(0, angler.getCarriedQuantity());
            assertEquals(10, angler.getRequiredForBatch());
            // Without rune pouch carried, bank missing IDs include rune pouch IDs
            assertTrue("Without carried pouch, missing runes should include pouch IDs",
                    zeroCalc.getMissingBankItemIds().contains(ItemID.DIVINE_RUNE_POUCH));
        }
    }

    private static MaggotKingStep.ProgressionContext.ProgressionContextBuilder rubbleReadyBuilder()
    {
        return baseContext()
                .inVampyrium(true)
                .scoutSavedVarbit(true)
                .scoutTalkedAfterVarbit(true)
                .bankChestBuiltVarbit(true)
                .includePillarShortcutStep(true)
                .pillarRubbleCleared(false)
                .agilityLevel(73)
                .hasPickaxe(true)
                .playerWorldPoint(MaggotKingIds.SANGVESTI_BANK_CHEST);
    }

    private static MaggotKingStep.ProgressionContext.ProgressionContextBuilder baseContext()
    {
        return MaggotKingStep.ProgressionContext.builder()
                .inVampyrium(false)
                .inInstance(false)
                .inLairRegion(false)
                .bossAlive(false)
                .corpsePresent(false)
                .bankOpen(false)
                .scoutSavedVarbit(false)
                .scoutTalkedAfterVarbit(false)
                .observedScoutUnlocked(false)
                .bankChestBuiltVarbit(false)
                .observedBankChestBuilt(false)
                .pillarRubbleCleared(false)
                .includePillarShortcutStep(false)
                .agilityLevel(70)
                .hasPickaxe(false)
                .hasMissingScoutOrChestSupplies(false)
                .hasMissingBossSupplies(false)
                .bulliedScoutOrSanguidaeVisible(false)
                .recentlyDiedInLair(false);
    }

    private static boolean hasReq(
            List<MaggotKingSupplyCalculator.SupplyRequirement> reqs,
            int itemId,
            int qty,
            boolean tradeable)
    {
        return reqs.stream().anyMatch(r ->
                r.getPrimaryItemId() == itemId
                        && r.getSingleTripQuantity() == qty
                        && r.isTradeable() == tradeable);
    }

    private static MaggotKingSupplyCalculator.SupplyStatus findStatus(
            List<MaggotKingSupplyCalculator.SupplyStatus> statuses,
            int primaryItemId)
    {
        return statuses.stream()
                .filter(s -> s.getRequirement().getPrimaryItemId() == primaryItemId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing status for itemId " + primaryItemId));
    }
}
