package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class VardorvisFightAutomationTest
{
    @Test
    public void testFoodPotionAndTeleportSlotSelection()
    {
        Item[] items = new Item[]{
                new Item(ItemID.VIAL_EMPTY, 1),
                new Item(ItemID._4DOSEDIVINECOMBAT, 1),
                new Item(ItemID._1DOSEDIVINECOMBAT, 1),
                new Item(ItemID._3DOSESTAMINA, 1),
                new Item(ItemID._1DOSESTAMINA, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1),
                new Item(ItemID._2DOSE2RESTORE, 1),
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 9)
        };

        VardorvisFightAutomation.ItemSlot food = VardorvisFightAutomation.findBestHardFoodSlot(items, ItemID.ANGLERFISH);
        assertNotNull(food);
        assertEquals(5, food.getSlot());
        assertEquals(ItemID.SHARK, food.getItemId());

        VardorvisFightAutomation.ItemSlot karambwan = VardorvisFightAutomation.findKarambwanSlot(items);
        assertNotNull(karambwan);
        assertEquals(6, karambwan.getSlot());

        VardorvisFightAutomation.ItemSlot combat = VardorvisFightAutomation.findBestCombatPotionSlot(items);
        assertNotNull(combat);
        assertEquals(2, combat.getSlot());
        assertEquals(ItemID._1DOSEDIVINECOMBAT, combat.getItemId());

        VardorvisFightAutomation.ItemSlot stam = VardorvisFightAutomation.findBestStaminaPotionSlot(items);
        assertNotNull(stam);
        assertEquals(4, stam.getSlot());
        assertEquals(ItemID._1DOSESTAMINA, stam.getItemId());

        VardorvisFightAutomation.ItemSlot vial = VardorvisFightAutomation.findEmptyVialSlot(items);
        assertNotNull(vial);
        assertEquals(0, vial.getSlot());

        VardorvisFightAutomation.EmergencyTeleportSlot tp = VardorvisFightAutomation.findEmergencyTeleportSlot(
                items, VardorvisConfig.EmergencyTeleport.HOUSE_TABLET);
        assertNotNull(tp);
        assertEquals(8, tp.getSlot());
        assertEquals("Break", tp.getAction());

        assertEquals(2, VardorvisFightAutomation.countTotalFood(items));
        assertEquals(2, VardorvisFightAutomation.countPrayerPotionDoses(items));
    }

    @Test
    public void testDecisionGuardsForDivineCombatStaminaDeathChargeSpecAndTeleports()
    {
        // Divine combat blocks sip when HP <= eatHp + 10 (self-damage safety)
        assertFalse(VardorvisFightAutomation.shouldDrinkCombatPotion(
                true, true, 65, 55, 99, 99, 5, 0, true));
        assertTrue(VardorvisFightAutomation.shouldDrinkCombatPotion(
                true, true, 66, 55, 104, 99, 5, 0, true));
        assertFalse(VardorvisFightAutomation.shouldDrinkCombatPotion(
                true, true, 80, 55, 104, 99, 5, 120, true));

        // Stamina respects active flag
        assertTrue(VardorvisFightAutomation.shouldDrinkStamina(true, 39, 40, false));
        assertFalse(VardorvisFightAutomation.shouldDrinkStamina(true, 39, 40, true));
        assertFalse(VardorvisFightAutomation.shouldDrinkStamina(true, 40, 40, false));

        // Death Charge
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();
        assertTrue(VardorvisFightAutomation.shouldCastDeathCharge(
                true, true, false, false, 140, 150, arceuus, false, 80, true, 20, 10));
        assertFalse(VardorvisFightAutomation.shouldCastDeathCharge(
                true, true, false, false, 180, 150, arceuus, false, 80, true, 20, 10));
        assertFalse(VardorvisFightAutomation.shouldCastDeathCharge(
                true, true, false, false, 140, 150, arceuus, true, 80, true, 20, 10));

        // Special Attack
        assertTrue(VardorvisFightAutomation.shouldEnableSpecialAttack(
                true, true, false, false, false, 500, 50, 500, 700, 100, 10, 5));
        assertFalse(VardorvisFightAutomation.shouldEnableSpecialAttack(
                true, true, false, false, true, 500, 50, 500, 700, 100, 10, 5));
        assertFalse(VardorvisFightAutomation.shouldEnableSpecialAttack(
                true, true, false, false, false, 450, 50, 500, 700, 100, 10, 5));

        // Emergency teleports
        assertTrue(VardorvisFightAutomation.shouldEmergencyTeleportInFight(
                true, 28, 30, 55, 0, 40, 4, 20, 0));
        assertFalse(VardorvisFightAutomation.shouldEmergencyTeleportInFight(
                true, 28, 30, 55, 1, 40, 4, 20, 0));
        assertTrue(VardorvisFightAutomation.shouldRestockTeleportBetweenKills(
                true, 1, 2, 60, 4, 20, 0));
        assertFalse(VardorvisFightAutomation.shouldRestockTeleportBetweenKills(
                true, 2, 2, 60, 4, 20, 0));

        // Loot check
        assertTrue(VardorvisFightAutomation.isAlwaysLootItem(ItemID.ULTOR_VESTIGE, "Ultor vestige"));
        assertTrue(VardorvisFightAutomation.isAlwaysLootItem(99999, "Clue scroll (elite)"));
        assertTrue(VardorvisFightAutomation.shouldLootGroundItem(
                ItemID.RUNE_PLATEBODY, "Rune platebody", 1, 38000, 5000, false, 1, false));
        assertFalse(VardorvisFightAutomation.shouldLootGroundItem(
                ItemID.MITHRIL_ARROW, "Mithril arrow", 10, 20, 5000, false, 5, false));
    }

    @Test
    public void testStrangleQteAutoPopDebouncesAndCapsAtThreePerPass() throws Exception
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);

        Widget spore1 = mockSpore(false, -1, new String[]{"Destroy"});
        Widget spore2 = mockSpore(false, AnimationID.UI_VARDORVIS_QTE_SPORT_DEATH01, new String[]{"Destroy"}); // dying -> skip
        Widget spore3 = mockSpore(false, -1, null); // fallback raw bounds click
        Widget spore4 = mockSpore(false, -1, new String[]{"Destroy"});
        Widget spore5 = mockSpore(false, -1, new String[]{"Destroy"});

        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_1)).thenReturn(spore1);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_2)).thenReturn(spore2);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_3)).thenReturn(spore3);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_4)).thenReturn(spore4);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_5)).thenReturn(spore5);

        VardorvisPlugin plugin = new VardorvisPlugin();
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "strangleActive", true);

        HelperClientInvoker invoker = new HelperClientInvoker();
        List<NewMenuEntry> widgetClicks = new ArrayList<>();
        invoker.setInvokeActionForTest((entry, bounds) -> widgetClicks.add(entry));

        VardorvisFightAutomation auto = new VardorvisFightAutomation();
        List<Rectangle> rawClicks = new ArrayList<>();
        auto.setRawBoundsClickerForTest(rawClicks::add);
        auto.setScriptPausedSupplierForTest(() -> false);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }
        };

        auto.handleStrangleQteIfEnabled(client, config, plugin, invoker, 10);
        // Spore1 (widget), Spore3 (raw), Spore4 (widget) = 3 clicks; Spore5 deferred to next tick
        assertEquals(2, widgetClicks.size());
        assertEquals(1, rawClicks.size());
        assertEquals(InterfaceID.VardorvisQte.QTE_MODEL_1, widgetClicks.get(0).getParam1());
        assertEquals(InterfaceID.VardorvisQte.QTE_MODEL_4, widgetClicks.get(1).getParam1());

        // Same tick or +1 tick skips recently clicked spores and clicks spore5
        auto.handleStrangleQteIfEnabled(client, config, plugin, invoker, 11);
        assertEquals(3, widgetClicks.size());
        assertEquals(InterfaceID.VardorvisQte.QTE_MODEL_5, widgetClicks.get(2).getParam1());
    }

    @Test
    public void testActiveFightDodgesHazardWithoutAttackingOnSameTickAndComboEats() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);

        // Player at (1128, 3417) with spike under player -> must dodge, must NOT issue Attack on same tick
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(32);
        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1),
                new Item(ItemID.DIVINE_RUNE_POUCH, 1)
        });

        Set<WorldPoint> spikes = new LinkedHashSet<>();
        spikes.add(new WorldPoint(1128, 3417, 0));
        setField(plugin, "spikeDangerTiles", spikes);
        setField(plugin, "playerInHazardDanger", true);

        List<NewMenuEntry> invokerEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((e, b) -> invokerEntries.add(e));

        List<NewMenuEntry> autoEntries = new ArrayList<>();
        plugin.getFightAutomation().setMenuInvokerForTest((e, b) -> autoEntries.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.getFightAutomation().setWeaponRangeSupplierForTest(() -> 1);
        plugin.getFightAutomation().setCanvasPointProjectorForTest((c, lp) -> new Point(250, 220));

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }
        };

        plugin.getFightAutomation().onActiveFightTick(client, config, plugin, plugin.getClientInvoker(), 20);

        // Ate both Shark and Karambwan (<= 35 combo threshold)
        assertEquals(2, invokerEntries.size());
        assertEquals(ItemID.SHARK, invokerEntries.get(0).getItemId());
        assertEquals(ItemID.TBWT_COOKED_KARAMBWAN, invokerEntries.get(1).getItemId());

        // Walked to safe tile, did NOT attack boss on the same tick
        assertEquals(1, autoEntries.size());
        assertEquals(MenuAction.WALK, autoEntries.get(0).getType());
        assertEquals("Dodging", plugin.getFightAutomation().getStatusLabel());

        // Clear spikes and advance ticks -> now safe in melee range -> attacks Vardorvis + enables spec + casts Death Charge
        autoEntries.clear();
        invokerEntries.clear();
        spikes.clear();
        setField(plugin, "playerInHazardDanger", false);
        setField(plugin, "estimatedHp", 120);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarpValue(VarPlayerID.SA_ENERGY)).thenReturn(500);
        when(client.getVarpValue(VarPlayerID.SA_ATTACK)).thenReturn(0);
        // Provide Fire, Blood, Death runes in rune pouch varbits
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(4); // FIRE
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(100);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(8); // BLOOD
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(50);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(7); // DEATH
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(50);

        plugin.getFightAutomation().onActiveFightTick(client, config, plugin, plugin.getClientInvoker(), 22);

        assertEquals(1, autoEntries.size());
        assertEquals(MenuAction.NPC_SECOND_OPTION, autoEntries.get(0).getType());
        assertEquals("Attack", autoEntries.get(0).getOption());
        assertEquals("Fighting", plugin.getFightAutomation().getStatusLabel());

        assertTrue(invokerEntries.stream().anyMatch(e -> e.getParam1() == InterfaceID.MagicSpellbook.DEATH_CHARGE));
        assertTrue(invokerEntries.stream().anyMatch(e -> e.getTarget().contains("Special Attack")));
    }

    @Test
    public void testBetweenKillsLootsDropsPrePotsAndStartsNextKill() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "inActiveFight", false);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSEPRAYERRESTORE, 1),
                new Item(ItemID.VIAL_EMPTY, 1)
        });

        // Ground item in arena: Temple key
        WorldView wv = client.getTopLevelWorldView();
        Scene scene = mock(Scene.class);
        Tile[][][] tiles = new Tile[1][104][104];
        Tile lootTile = mock(Tile.class);
        TileItem keyItem = mock(TileItem.class);
        when(keyItem.getId()).thenReturn(ItemID.DT2_STRANGLEWOOD_KEY);
        when(keyItem.getQuantity()).thenReturn(1);
        when(lootTile.getGroundItems()).thenReturn(Collections.singletonList(keyItem));
        when(lootTile.getWorldLocation()).thenReturn(new WorldPoint(1129, 3418, 0));
        when(lootTile.getLocalLocation()).thenReturn(new LocalPoint(6400, 6400));
        tiles[0][50][50] = lootTile;
        when(scene.getTiles()).thenReturn(tiles);
        when(wv.getScene()).thenReturn(scene);

        ItemComposition keyComp = mock(ItemComposition.class);
        when(keyComp.getName()).thenReturn("Temple key");
        when(client.getItemDefinition(ItemID.DT2_STRANGLEWOOD_KEY)).thenReturn(keyComp);

        ItemManager itemManager = mock(ItemManager.class);
        when(itemManager.canonicalize(anyInt())).thenAnswer(invArg -> invArg.getArgument(0));
        when(itemManager.getItemPrice(anyInt())).thenReturn(0L);

        List<NewMenuEntry> autoEntries = new ArrayList<>();
        plugin.getFightAutomation().setMenuInvokerForTest((e, b) -> autoEntries.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.getFightAutomation().setCanvasPointProjectorForTest((c, lp) -> new Point(300, 260));

        List<NewMenuEntry> invokerEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((e, b) -> invokerEntries.add(e));

        List<Rs2PrayerEnum> prayers = new ArrayList<>();
        plugin.getPrayerDebouncer().setToggleActionForTest(prayers::add);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }
        };

        // Kill happened at tick 10 -> tick 11 waits for loot
        plugin.getFightAutomation().onBossDefeated(10);
        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 11);
        assertEquals("Loot Wait", plugin.getFightAutomation().getStatusLabel());

        // Tick 12 loots Temple key
        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 12);
        assertEquals("Looting", plugin.getFightAutomation().getStatusLabel());
        assertEquals(MenuAction.GROUND_ITEM_THIRD_OPTION, autoEntries.get(0).getType());

        // Remove ground loot; tick 13 drops empty vial
        when(lootTile.getGroundItems()).thenReturn(Collections.emptyList());
        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 13);
        assertEquals("Dropping Vial", plugin.getFightAutomation().getStatusLabel());
        assertTrue(invokerEntries.stream().anyMatch(e -> "Drop".equals(e.getOption()) && e.getItemId() == ItemID.VIAL_EMPTY));

        // Remove empty vial; tick 14 starts next kill with Protect Melee pre-enabled
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSEPRAYERRESTORE, 1)
        });
        autoEntries.clear();
        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 14);
        assertEquals("Starting Kill", plugin.getFightAutomation().getStatusLabel());
        assertTrue(prayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertTrue(autoEntries.stream().anyMatch(e -> e.getType() == MenuAction.NPC_SECOND_OPTION));
    }

    @Test
    public void testMasterToggleOffPerformsZeroActions() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        List<NewMenuEntry> autoEntries = new ArrayList<>();
        plugin.getFightAutomation().setMenuInvokerForTest((e, b) -> autoEntries.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);

        VardorvisConfig offConfig = new VardorvisConfig() {};
        plugin.getFightAutomation().onActiveFightTick(client, offConfig, plugin, plugin.getClientInvoker(), 10);
        plugin.getFightAutomation().onBetweenKillsTick(
                client, offConfig, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), null, 10);
        assertTrue(autoEntries.isEmpty());
    }

    @Test
    public void testOutsideArenaGuardAndStartingKillKeepsProtectMeleeActive() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "inActiveFight", false);

        // Player standing outside 11x11 arena in entrance zone: (1120, 3418, 0) -> sceneX=42, sceneY=50
        Player local = client.getLocalPlayer();
        when(local.getLocalLocation()).thenReturn(new LocalPoint(42 * 128 + 64, 50 * 128 + 64));

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 1) // 0 food would otherwise restock-tele if guard failed
        });

        List<NewMenuEntry> autoEntries = new ArrayList<>();
        plugin.getFightAutomation().setMenuInvokerForTest((e, b) -> autoEntries.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);

        List<NewMenuEntry> invokerEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((e, b) -> invokerEntries.add(e));

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }
        };

        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), null, 20);
        assertEquals("Enter Arena", plugin.getFightAutomation().getStatusLabel());
        assertTrue(autoEntries.isEmpty());
        assertTrue(invokerEntries.isEmpty());

        // Move inside arena with food & prayer active -> starting kill enables Protect Melee without disabling it
        when(local.getLocalLocation()).thenReturn(new LocalPoint(50 * 128 + 64, 49 * 128 + 64));
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSEPRAYERRESTORE, 1)
        });
        List<Rs2PrayerEnum> prayerToggles = new ArrayList<>();
        plugin.getPrayerDebouncer().setToggleActionForTest(prayerToggles::add);

        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), null, 21);
        assertEquals("Starting Kill", plugin.getFightAutomation().getStatusLabel());
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), prayerToggles);
        assertEquals(1, autoEntries.size());
        assertEquals(MenuAction.NPC_SECOND_OPTION, autoEntries.get(0).getType());

        // Next tick before combat activates (while walking up): Protect Melee is NOT disabled
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MELEE)).thenReturn(true);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(1);
        prayerToggles.clear();
        plugin.getFightAutomation().onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), null, 22);
        assertTrue(prayerToggles.isEmpty());
    }

    @Test
    public void testEmergencyAndRestockTeleportsDisableFullAutomation() throws Exception
    {
        // 1. Mid-fight emergency teleport disables automation immediately
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        ConfigManager configManager = mock(ConfigManager.class);
        setField(plugin, "configManager", configManager);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }
        };
        setField(plugin, "config", config);

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(20);
        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 5)
        });
        ItemComposition tabComp = mock(ItemComposition.class);
        when(tabComp.getName()).thenReturn("Teleport to house");
        when(client.getItemDefinition(ItemID.POH_TABLET_TELEPORTTOHOUSE)).thenReturn(tabComp);

        List<NewMenuEntry> invokerEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((e, b) -> invokerEntries.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);

        plugin.getFightAutomation().onActiveFightTick(client, config, plugin, plugin.getClientInvoker(), 30);
        assertEquals(1, invokerEntries.size());
        assertEquals("Break", invokerEntries.get(0).getOption());
        assertFalse(plugin.isFullAutomationActive());
        assertTrue(plugin.isAutomationStoppedOverride());
        verify(configManager).setConfiguration(VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);

        // 2. Between-kills restock teleport disables automation immediately
        VardorvisPlugin plugin2 = new VardorvisPlugin();
        Client client2 = setupBasicFightClient(plugin2);
        ConfigManager configManager2 = mock(ConfigManager.class);
        setField(plugin2, "configManager", configManager2);
        setField(plugin2, "config", config);
        setField(plugin2, "inActiveFight", false);

        ItemContainer inv2 = mock(ItemContainer.class);
        when(client2.getItemContainer(InventoryID.INV)).thenReturn(inv2);
        when(inv2.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1), // < default minFoodForNextKill (2)
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 5)
        });
        when(client2.getItemDefinition(ItemID.POH_TABLET_TELEPORTTOHOUSE)).thenReturn(tabComp);

        List<NewMenuEntry> invokerEntries2 = new ArrayList<>();
        plugin2.getClientInvoker().setInvokeActionForTest((e, b) -> invokerEntries2.add(e));
        plugin2.getFightAutomation().setScriptPausedSupplierForTest(() -> false);

        plugin2.getFightAutomation().onBetweenKillsTick(
                client2, config, plugin2, plugin2.getClientInvoker(), plugin2.getPrayerDebouncer(), null, 30);
        assertEquals(1, invokerEntries2.size());
        assertEquals("Break", invokerEntries2.get(0).getOption());
        assertFalse(plugin2.isFullAutomationActive());
        verify(configManager2).setConfiguration(VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);
    }

    private static Client setupBasicFightClient(VardorvisPlugin plugin) throws Exception
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(local.getLocalLocation()).thenReturn(new LocalPoint(6400, 6272));
        when(local.getWorldLocation()).thenReturn(new WorldPoint(1128, 3417, 0));
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(500);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(118);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getEnergy()).thenReturn(10000);
        when(client.getVarpValue(VarPlayerID.OPTION_RUN)).thenReturn(1);
        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(false);

        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        when(wv.getBaseX()).thenReturn(1078);
        when(wv.getBaseY()).thenReturn(3368);
        when(wv.getSizeX()).thenReturn(104);
        when(wv.getSizeY()).thenReturn(104);
        when(wv.getId()).thenReturn(WorldView.TOPLEVEL);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.VARDORVIS);
        when(boss.getIndex()).thenReturn(42);
        when(boss.getName()).thenReturn("Vardorvis");
        when(boss.isDead()).thenReturn(false);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(1128, 3418, 0));
        when(boss.getWorldView()).thenReturn(wv);
        NPCComposition bossComp = mock(NPCComposition.class);
        when(bossComp.getSize()).thenReturn(2);
        when(bossComp.getActions()).thenReturn(new String[]{null, "Attack", null, null, null});
        when(boss.getTransformedComposition()).thenReturn(bossComp);
        when(client.getNpcDefinition(NpcID.VARDORVIS)).thenReturn(bossComp);

        setField(plugin, "client", client);
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "inActiveFight", true);
        setField(plugin, "vardorvisNpc", boss);
        return client;
    }

    private static Widget mockSpore(boolean hidden, int animId, String[] actions)
    {
        Widget w = mock(Widget.class);
        when(w.isHidden()).thenReturn(hidden);
        when(w.getBounds()).thenReturn(new Rectangle(200, 150, 32, 32));
        when(w.getAnimationId()).thenReturn(animId);
        when(w.getActions()).thenReturn(actions);
        return w;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
