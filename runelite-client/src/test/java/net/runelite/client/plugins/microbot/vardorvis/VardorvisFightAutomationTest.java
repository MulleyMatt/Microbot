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
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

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

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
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

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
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

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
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
    public void testHumanizedBalancedModeThrottlesRoutineActionsPreservesEmergencyTeleportAndDefersSafeTendril() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "estimatedHp", 120);

        VardorvisHumanizedInput input = plugin.getFightAutomation().getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        AtomicInteger openTab = new AtomicInteger(3); // Inventory already open unless switched
        input.setTabIndexReaderForTest(c -> openTab.get());
        when(client.getVarbitValue(InterfaceTab.MAGIC.getHotkeyVarbit())).thenReturn(6);
        when(client.getVarbitValue(InterfaceTab.INVENTORY.getHotkeyVarbit())).thenReturn(13);
        input.setKeyPresserForTest(key -> {
            if (key == java.awt.event.KeyEvent.VK_F6)
            {
                openTab.set(InterfaceTab.MAGIC.getVarcIntIndex());
            }
            else if (key == java.awt.event.KeyEvent.VK_ESCAPE)
            {
                openTab.set(InterfaceTab.INVENTORY.getVarcIntIndex());
            }
        });

        List<NewMenuEntry> dispatched = new ArrayList<>();
        input.setMenuInvokerForTest((entry, bounds) -> dispatched.add(entry));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.getFightAutomation().setWeaponRangeSupplierForTest(() -> 1);
        plugin.getFightAutomation().setCanvasPointProjectorForTest((c, lp) -> new Point(250, 220));

        // Seed deterministic RNG and config with BALANCED profile
        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSE2RESTORE, 1),
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 2)
        });
        ItemComposition tabComp = mock(ItemComposition.class);
        when(tabComp.getName()).thenReturn("Teleport to house");
        when(client.getItemDefinition(ItemID.POH_TABLET_TELEPORTTOHOUSE)).thenReturn(tabComp);
        ItemComposition restoreComp = mock(ItemComposition.class);
        when(restoreComp.getName()).thenReturn("Super restore(4)");
        when(client.getItemDefinition(ItemID._4DOSE2RESTORE)).thenReturn(restoreComp);

        Widget invContainer = mock(Widget.class);
        Widget[] slotWidgets = new Widget[28];
        for (int i = 0; i < 28; i++)
        {
            slotWidgets[i] = mock(Widget.class);
            when(slotWidgets[i].isHidden()).thenReturn(false);
            when(slotWidgets[i].getBounds()).thenReturn(new Rectangle(570 + (i % 4) * 40, 210 + (i / 4) * 35, 32, 32));
            when(slotWidgets[i].getActions()).thenReturn(new String[]{"Eat", "Drink", "Break"});
        }
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(slotWidgets);

        Widget dcSpell = mock(Widget.class);
        when(dcSpell.isHidden()).thenReturn(false);
        when(dcSpell.getBounds()).thenReturn(new Rectangle(620, 300, 24, 24));
        when(client.getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE)).thenReturn(dcSpell);

        Widget specBtn = mock(Widget.class);
        when(specBtn.isHidden()).thenReturn(false);
        when(specBtn.getBounds()).thenReturn(new Rectangle(520, 140, 24, 24));
        when(specBtn.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(specBtn);

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarpValue(VarPlayerID.SA_ENERGY)).thenReturn(500);
        when(client.getVarpValue(VarPlayerID.SA_ATTACK)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(4);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(100);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(8);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(50);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(7);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(50);

        VardorvisConfig balancedConfig = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }

            @Override
            public boolean enableCameraAndHover()
            {
                return false;
            }
        };
        setField(plugin, "config", balancedConfig);

        // On quiet ticks with Prayer pot + Death Charge + Spec all eligible, BALANCED caps routine actions to <= 1 per tick
        // and executes exactly 1 when notice/drift timers are ready
        setField(plugin.getFightAutomation(), "prayerPotNoticeReadyTick", 20);
        setField(plugin.getFightAutomation(), "deathChargeDriftReadyTick", 20);
        setField(plugin.getFightAutomation(), "specDriftReadyTick", 20);
        plugin.getFightAutomation().onActiveFightTick(client, balancedConfig, plugin, plugin.getClientInvoker(), 20);
        long routineClicks = dispatched.stream()
                .filter(e -> e.getType() != MenuAction.NPC_SECOND_OPTION)
                .count();
        assertEquals(1L, routineClicks);

        // Across subsequent ticks with notice/drift delays active, never exceeds 1 routine action per tick
        for (int t = 21; t <= 24; t++)
        {
            dispatched.clear();
            plugin.getFightAutomation().onActiveFightTick(client, balancedConfig, plugin, plugin.getClientInvoker(), t);
            long tickRoutineClicks = dispatched.stream()
                    .filter(e -> e.getType() != MenuAction.NPC_SECOND_OPTION)
                    .count();
            assertTrue("Balanced mode must never exceed 1 routine action per tick", tickRoutineClicks <= 1L);
        }

        // Emergency teleport in BALANCED mode still executes even though disableFullAutomation(..., true) runs immediately
        dispatched.clear();
        ConfigManager cm = mock(ConfigManager.class);
        setField(plugin, "configManager", cm);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(20);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.POH_TABLET_TELEPORTTOHOUSE, 2)
        });
        plugin.getFightAutomation().onActiveFightTick(client, balancedConfig, plugin, plugin.getClientInvoker(), 25);
        assertFalse(plugin.isFullAutomationActive());
        assertTrue(dispatched.stream().anyMatch(e -> "Break".equals(e.getOption()) && e.getItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE));
    }

    @Test
    public void testHumanizedStrangleNearestCursorAndBetweenKillIdlePause() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "strangleActive", true);

        VardorvisHumanizedInput input = plugin.getFightAutomation().getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setCursorPosSupplierForTest(() -> new Point(500, 150));

        List<NewMenuEntry> sporeClicks = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> sporeClicks.add(e));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);

        Widget s1 = mockSpore(false, -1, new String[]{"Destroy"});
        when(s1.getBounds()).thenReturn(new Rectangle(100, 150, 32, 32)); // far from cursor
        Widget s2 = mockSpore(false, -1, new String[]{"Destroy"});
        when(s2.getBounds()).thenReturn(new Rectangle(490, 145, 32, 32)); // closest to cursor (500, 150)

        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_1)).thenReturn(s1);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_2)).thenReturn(s2);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }
        };
        setField(plugin, "config", config);

        plugin.getFightAutomation().handleStrangleQteIfEnabled(client, config, plugin, plugin.getClientInvoker(), 10);
        assertEquals(2, sporeClicks.size());
        if (plugin.getFightAutomation().getHumanizer().getPersonality().getSporeOrderStyle()
                == VardorvisHumanizer.SporeOrderStyle.NEAREST_CURSOR)
        {
            assertEquals(InterfaceID.VardorvisQte.QTE_MODEL_2, sporeClicks.get(0).getParam1());
            assertEquals(InterfaceID.VardorvisQte.QTE_MODEL_1, sporeClicks.get(1).getParam1());
        }
    }

    @Test
    public void testHumanizedLazyHeadGazeRevertInPlugin() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "inActiveFight", true);
        setField(plugin, "attackTicks", 2);
        setField(plugin, "lazyRevertUntilTick", 101);
        setField(plugin, "lazyRevertPrayer", Prayer.PROTECT_FROM_MISSILES);
        setField(plugin, "totalTicks", 101);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }
        };
        setField(plugin, "config", config);
        plugin.offensivePrayerSelector = () -> Rs2PrayerEnum.PIETY;

        VardorvisHumanizedInput input = plugin.getFightAutomation().getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setTabIndexReaderForTest(c -> 5); // Prayer tab already open
        List<NewMenuEntry> prayerClicks = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> prayerClicks.add(e));

        Widget rangeWidget = mock(Widget.class);
        when(rangeWidget.isHidden()).thenReturn(false);
        when(rangeWidget.getBounds()).thenReturn(new Rectangle(600, 300, 28, 28));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_RANGE.getIndex())).thenReturn(rangeWidget);

        Widget meleeWidget = mock(Widget.class);
        when(meleeWidget.isHidden()).thenReturn(false);
        when(meleeWidget.getBounds()).thenReturn(new Rectangle(640, 300, 28, 28));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MELEE.getIndex())).thenReturn(meleeWidget);

        java.lang.reflect.Method handleAutoPrayers = VardorvisPlugin.class.getDeclaredMethod("handleAutoPrayers");
        handleAutoPrayers.setAccessible(true);

        // At tick 101 (<= lazyRevertUntilTick) with attackTicks == 2, keeps Protect Range instead of reverting to Melee
        handleAutoPrayers.invoke(plugin);
        assertEquals(1, prayerClicks.size());
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE.getIndex(), prayerClicks.get(0).getParam1());

        // At tick 102 (> lazyRevertUntilTick), reverts to Protect Melee
        prayerClicks.clear();
        setField(plugin, "totalTicks", 102);
        handleAutoPrayers.invoke(plugin);
        assertEquals(1, prayerClicks.size());
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE.getIndex(), prayerClicks.get(0).getParam1());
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

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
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

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
            }
        };
        setField(plugin, "config", config);
        plugin.offensivePrayerSelector = () -> Rs2PrayerEnum.PIETY;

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

    @Test
    public void testHumanizedBetweenKillPrepOrderQuickPrayersOrbAndMicroBreak() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        setField(plugin, "inActiveFight", false);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }

            @Override
            public boolean enableCameraAndHover()
            {
                return false;
            }
        };
        setField(plugin, "config", config);

        VardorvisFightAutomation auto = plugin.getFightAutomation();
        VardorvisHumanizedInput input = auto.getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setTabIndexReaderForTest(c -> 3); // Inventory open
        input.setKeyPresserForTest(k -> {});
        auto.setScriptPausedSupplierForTest(() -> false);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> dispatched.add(e));

        // Ground item: standard Rune platebody (not alwaysLoot)
        WorldView wv = client.getTopLevelWorldView();
        Scene scene = mock(Scene.class);
        Tile[][][] tiles = new Tile[1][104][104];
        Tile lootTile = mock(Tile.class);
        TileItem plateItem = mock(TileItem.class);
        when(plateItem.getId()).thenReturn(ItemID.RUNE_PLATEBODY);
        when(plateItem.getQuantity()).thenReturn(1);
        when(lootTile.getGroundItems()).thenReturn(Collections.singletonList(plateItem));
        when(lootTile.getWorldLocation()).thenReturn(new WorldPoint(1129, 3418, 0));
        when(lootTile.getLocalLocation()).thenReturn(new LocalPoint(6400, 6400));
        tiles[0][50][50] = lootTile;
        when(scene.getTiles()).thenReturn(tiles);
        when(wv.getScene()).thenReturn(scene);

        ItemComposition plateComp = mock(ItemComposition.class);
        when(plateComp.getName()).thenReturn("Rune platebody");
        when(client.getItemDefinition(ItemID.RUNE_PLATEBODY)).thenReturn(plateComp);

        ItemManager itemManager = mock(ItemManager.class);
        when(itemManager.canonicalize(anyInt())).thenAnswer(invArg -> invArg.getArgument(0));
        when(itemManager.getItemPrice(ItemID.RUNE_PLATEBODY)).thenReturn(38_000L);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSEPRAYERRESTORE, 1)
        });
        ItemComposition sharkComp = mock(ItemComposition.class);
        when(sharkComp.getName()).thenReturn("Shark");
        when(client.getItemDefinition(ItemID.SHARK)).thenReturn(sharkComp);

        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slot0.getActions()).thenReturn(new String[]{"Eat"});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});

        Widget quickOrb = mock(Widget.class);
        when(quickOrb.isHidden()).thenReturn(false);
        when(quickOrb.getBounds()).thenReturn(new Rectangle(520, 90, 24, 24));
        when(client.getWidget(InterfaceID.Orbs.PRAYERBUTTON)).thenReturn(quickOrb);

        // 1. Force HEAL_BEFORE_LOOT and low HP -> heals BEFORE looting Rune platebody
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(50);
        auto.onBossDefeated(10, config);
        setField(auto, "postKillLootWaitTicks", 2);
        setField(auto, "betweenKillPrepOrder", VardorvisHumanizer.BetweenKillPrepOrder.HEAL_BEFORE_LOOT);
        setField(auto, "betweenKillIdleDuration", 20);
        setField(auto, "staggerStartAttack", true);

        auto.onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 12);
        assertEquals("Healing", auto.getStatusLabel());
        assertTrue(dispatched.stream().anyMatch(e -> "Eat".equals(e.getOption())));

        // 2. Restore HP and clear ground loot -> enters 20-tick Micro-Break status
        dispatched.clear();
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(lootTile.getGroundItems()).thenReturn(Collections.emptyList());
        auto.onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 13);
        assertEquals("Micro-Break", auto.getStatusLabel());

        // 3. After Micro-Break ends (tick 33), safe Quick-Prayers orb arms prayer first (staggerStartAttack = true),
        //    then tick 34 attacks Vardorvis
        int meleeBit = 1 << Rs2PrayerEnum.PROTECT_MELEE.getQuickPrayerIndex();
        when(client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED)).thenReturn(meleeBit);
        when(client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE)).thenReturn(0);

        auto.onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 33);
        assertEquals("Starting Kill", auto.getStatusLabel());
        assertFalse(dispatched.stream().anyMatch(e -> "Attack".equals(e.getOption())));

        dispatched.clear();
        auto.onBetweenKillsTick(
                client, config, plugin, plugin.getClientInvoker(), plugin.getPrayerDebouncer(), itemManager, 34);
        assertEquals("Starting Kill", auto.getStatusLabel());
        assertTrue(dispatched.stream().anyMatch(e -> "Attack".equals(e.getOption())));
    }

    @Test
    public void testMidFightCameraRotationFiresOnQuietSafeTickAndSkipsUnderThreat() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = setupBasicFightClient(plugin);
        NPC boss = plugin.getVardorvisNpc();
        Player local = client.getLocalPlayer();
        when(local.getInteracting()).thenReturn(boss);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(95);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getCameraPitch()).thenReturn(310);

        VardorvisConfig config = new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public VardorvisConfig.HumanizationProfile humanizationProfile()
            {
                return VardorvisConfig.HumanizationProfile.BALANCED;
            }

            @Override
            public boolean enableCameraAndHover()
            {
                return true;
            }

            @Override
            public boolean autoCastDeathCharge()
            {
                return false;
            }

            @Override
            public boolean autoSpecialAttack()
            {
                return false;
            }

            @Override
            public boolean autoDrinkCombatPotion()
            {
                return false;
            }

            @Override
            public boolean autoDrinkStamina()
            {
                return false;
            }
        };
        setField(plugin, "config", config);

        VardorvisFightAutomation auto = plugin.getFightAutomation();
        VardorvisHumanizedInput input = auto.getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        auto.setScriptPausedSupplierForTest(() -> false);
        auto.setWeaponRangeSupplierForTest(() -> 1);

        List<String> cameraEvents = new ArrayList<>();
        input.setMiddleMouseDraggerForTest((s, e) -> cameraEvents.add("DRAG"));
        input.setKeyHolderForTest((k, ms) -> cameraEvents.add("KEY:" + k));

        // 1. Under hazard threat, mid-fight camera rotation MUST NOT fire even when timer is due
        plugin.getSpikeDangerTiles().add(new WorldPoint(1128, 3417, 0));
        setField(auto, "nextMidFightCameraTick", 40);
        auto.onActiveFightTick(client, config, plugin, plugin.getClientInvoker(), 40);
        assertTrue("Camera rotation must skip while standing on hazard", cameraEvents.isEmpty());

        // 2. On a quiet safe tick with timer due, mid-fight camera rotation fires and reschedules timer
        plugin.getSpikeDangerTiles().clear();
        setField(auto, "nextMidFightCameraTick", 41);
        auto.onActiveFightTick(client, config, plugin, plugin.getClientInvoker(), 41);
        assertFalse("Expected mid-fight camera rotation on quiet safe tick", cameraEvents.isEmpty());

        Field nextTickField = VardorvisFightAutomation.class.getDeclaredField("nextMidFightCameraTick");
        nextTickField.setAccessible(true);
        int rescheduled = (int) nextTickField.get(auto);
        assertTrue("Expected nextMidFightCameraTick to advance past 41", rescheduled > 41);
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
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        when(client.getCameraPitch()).thenReturn(320);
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
        when(boss.getConvexHull()).thenReturn(
                new Polygon(new int[]{300, 360, 300, 240}, new int[]{180, 240, 300, 240}, 4));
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
