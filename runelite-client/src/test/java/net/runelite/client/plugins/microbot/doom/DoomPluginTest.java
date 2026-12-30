package net.runelite.client.plugins.microbot.doom;

import net.runelite.api.Client;
import net.runelite.api.Deque;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.HeadIcon;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.doom.overlays.DoomFlashOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomHudOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomSceneOverlay;
import net.runelite.client.plugins.microbot.doom.overlays.DoomWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class DoomPluginTest
{
    @Test
    public void testDescriptorUserTagAndClientThreadLifecycleDeferral() throws Exception
    {
        PluginDescriptor descriptor = DoomPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));

        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        DoomBankInterface bankInterface = mock(DoomBankInterface.class);
        DoomGrandExchangeInterface geInterface = mock(DoomGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", new DoomConfig() {});
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(DoomHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(DoomSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(DoomPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(DoomWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(DoomFlashOverlay.class));

        plugin.startUp();
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(bankInterface).init();
        verify(geInterface).init();

        plugin.shutDown();
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();
        verify(client, never()).clearHintArrow();

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
        verify(client).clearHintArrow();
    }

    @Test
    public void testProjectileMappingDelveInferenceAndRockShatterDeferral()
    {
        assertEquals(Prayer.PROTECT_FROM_MELEE, DoomPlugin.prayerForProjectileId(SpotanimID.VFX_STANDARD_PROJECTILE_MELEE));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, DoomPlugin.prayerForProjectileId(SpotanimID.VFX_STANDARD_PROJECTILE_MAGIC));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, DoomPlugin.prayerForProjectileId(SpotanimID.VFX_ROCK_PROJECTILE_SPLIT_MAGIC));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, DoomPlugin.prayerForProjectileId(SpotanimID.VFX_STANDARD_PROJECTILE_RANGE));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, DoomPlugin.prayerForProjectileId(SpotanimID.VFX_ROCK_PROJECTILE_SPLIT_RANGE));
        assertNull(DoomPlugin.prayerForProjectileId(999999));

        assertEquals(1, DoomPlugin.inferDelveLevel(558, 1));
        assertEquals(5, DoomPlugin.inferDelveLevel(758, 1));
        assertEquals(8, DoomPlugin.inferDelveLevel(908, 1));
        assertEquals(12, DoomPlugin.inferDelveLevel(908, 12));

        // Delve 8 double rock shatter defers praying until launch rock shatters before orb lands
        assertTrue(DoomPlugin.shouldDeferPrayerForPendingRockShatter(550, 90, Arrays.asList(520, 540)));
        assertFalse(DoomPlugin.shouldDeferPrayerForPendingRockShatter(550, 30, Arrays.asList(520)));
        assertFalse(DoomPlugin.shouldDeferPrayerForPendingRockShatter(550, 90, Arrays.asList(580)));

        // Range+Mage overhead detection for Melee Punish
        short[] rangeMage = new short[]{(short) HeadIcon.RANGE_MAGE.ordinal()};
        assertTrue(DoomPlugin.hasRangeAndMageOverhead(rangeMage));
        short[] meleeOnly = new short[]{(short) HeadIcon.MELEE.ordinal()};
        assertFalse(DoomPlugin.hasRangeAndMageOverhead(meleeOnly));
    }

    @Test
    public void testOrbDebouncerAndDeathChargeDecisionHelper() throws Exception
    {
        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(200);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);

        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        setField(plugin, "client", client);
        setField(plugin, "config", new DoomConfig() {});
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(1_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);

        Projectile magicOrb = mock(Projectile.class);
        when(magicOrb.getId()).thenReturn(SpotanimID.VFX_STANDARD_PROJECTILE_MAGIC);
        when(magicOrb.getRemainingCycles()).thenReturn(45);
        ProjectileMoved pm = new ProjectileMoved();
        pm.setProjectile(magicOrb);

        plugin.onProjectileMoved(pm);
        plugin.onProjectileMoved(pm);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), toggles);

        // Death Charge requires Arceuus, 80 Magic, off cooldown, runes, 5-tick debounce
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();
        assertTrue(DoomPlugin.shouldAttemptDeathCharge(true, true, true, false, arceuus, 0, 0, 80, true, 100, 90));
        assertFalse(DoomPlugin.shouldAttemptDeathCharge(true, true, true, false, arceuus, 0, 0, 79, true, 100, 90));
        assertFalse(DoomPlugin.shouldAttemptDeathCharge(true, true, true, false, arceuus, 1, 0, 80, true, 100, 90));
        assertFalse(DoomPlugin.shouldAttemptDeathCharge(true, true, true, false, arceuus, 0, 0, 80, true, 100, 97));
    }

    @Test
    public void testMenuSwapsForLarvaeAndShiftWalkHere()
    {
        Menu root = mock(Menu.class);
        MenuEntry walk = mock(MenuEntry.class);
        MenuEntry attackDoom = mock(MenuEntry.class);
        MenuEntry attackLarva = mock(MenuEntry.class);

        NPC doom = mock(NPC.class);
        when(doom.getId()).thenReturn(NpcID.DOM_BOSS);
        NPC larva = mock(NPC.class);
        when(larva.getId()).thenReturn(NpcID.DOM_DEMONIC_ENERGY_MAGE);

        when(walk.getType()).thenReturn(MenuAction.WALK);
        when(walk.getOption()).thenReturn("Walk here");

        when(attackDoom.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackDoom.getOption()).thenReturn("Attack");
        when(attackDoom.getNpc()).thenReturn(doom);

        when(attackLarva.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackLarva.getOption()).thenReturn("Attack");
        when(attackLarva.getNpc()).thenReturn(larva);

        MenuEntry[] entries = new MenuEntry[]{walk, attackLarva, attackDoom};
        when(root.getMenuEntries()).thenReturn(entries);

        // Larva attack swaps to top
        assertTrue(DoomPlugin.swapLarvaAttackToTop(root));
        assertSame(attackLarva, entries[2]);
        verify(root).setMenuEntries(entries);

        // Shift-click Walk Here over Doom swaps Walk here to top
        MenuEntry[] doomTopEntries = new MenuEntry[]{walk, attackDoom};
        when(root.getMenuEntries()).thenReturn(doomTopEntries);
        assertTrue(DoomPlugin.swapWalkHereOverDoom(root));
        assertSame(walk, doomTopEntries[1]);
    }

    @Test
    public void testLarvaSwitchHoldsAcrossNullInteractionUntilLarvaeClearedOrBossClicked() throws Exception
    {
        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);

        DoomConfig config = new DoomConfig()
        {
            @Override
            public boolean autoCastDeathCharge()
            {
                return false;
            }

            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoDrinkAntiVenom()
            {
                return false;
            }

            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS);
        when(boss.getCombatLevel()).thenReturn(758);
        when(boss.isDead()).thenReturn(false);

        NPC magicLarva = mock(NPC.class);
        when(magicLarva.getId()).thenReturn(NpcID.DOM_DEMONIC_ENERGY_MAGE);
        when(magicLarva.isDead()).thenReturn(false);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        Deque<GraphicsObject> emptyGfx = mock(Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        List<NPC> activeNpcs = new ArrayList<>(Arrays.asList(boss, magicLarva));
        @SuppressWarnings("unchecked")
        IndexedObjectSet<NPC> npcSet = mock(IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> activeNpcs.iterator());
        doReturn(npcSet).when(wv).npcs();
        when(client.getTopLevelWorldView()).thenReturn(wv);

        ItemComposition bowComp = mock(ItemComposition.class);
        when(bowComp.getName()).thenReturn("Scorching bow");
        when(bowComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SCORCHING_BOW)).thenReturn(bowComp);

        ItemComposition staffComp = mock(ItemComposition.class);
        when(staffComp.getName()).thenReturn("Slayer's staff (e)");
        when(staffComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SLAYER_STAFF_ENCHANTED)).thenReturn(staffComp);

        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        // Start wearing Scorching bow, Slayer's staff (e) in inventory slot 0
        Item[] invItems = new Item[]{new Item(ItemID.SLAYER_STAFF_ENCHANTED, 1)};
        Item[] wornItems = new Item[EquipmentInventorySlot.WEAPON.getSlotIdx() + 1];
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.SCORCHING_BOW, 1);
        when(inv.getItems()).thenAnswer(i -> invItems);
        when(worn.getItems()).thenAnswer(i -> wornItems);

        setField(plugin, "client", client);
        setField(plugin, "config", config);
        setField(plugin, "bankInterface", mock(DoomBankInterface.class));
        setField(plugin, "geInterface", mock(DoomGrandExchangeInterface.class));
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        List<Integer> invokedItemIds = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getGearSwitcher().setClockForTest(nowMs::get);
        plugin.getClientInvoker().setInvokeActionForTest((entry, rect) -> invokedItemIds.add(entry.getItemId()));

        // Initial tick caches inventory/worn and spawns boss + magic larva
        when(client.getTickCount()).thenReturn(100);
        plugin.onGameTick(new GameTick());
        assertTrue(invokedItemIds.isEmpty());

        // Player clicks Attack on Magic Larva -> immediately equips Slayer's staff (e)
        MenuEntry attackLarvaEntry = mock(MenuEntry.class);
        when(attackLarvaEntry.getNpc()).thenReturn(magicLarva);
        MenuOptionClicked clickLarva = new MenuOptionClicked(attackLarvaEntry);
        when(attackLarvaEntry.getOption()).thenReturn("Attack");
        plugin.onMenuOptionClicked(clickLarva);

        assertEquals(Collections.singletonList(ItemID.SLAYER_STAFF_ENCHANTED), invokedItemIds);
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, plugin.getDesiredGearRole());
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, plugin.getLockedLarvaRole());

        // Equipping weapon cancels combat interaction -> RuneLite fires InteractingChanged(local, null)
        // Simulate worn equipment updated to Slayer's staff (e), Scorching bow now in inventory
        invItems[0] = new Item(ItemID.SCORCHING_BOW, 1);
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.SLAYER_STAFF_ENCHANTED, 1);

        plugin.onInteractingChanged(new InteractingChanged(local, null));
        nowMs.addAndGet(1_200L);
        when(client.getTickCount()).thenReturn(101);
        plugin.onGameTick(new GameTick());
        when(client.getTickCount()).thenReturn(102);
        plugin.onGameTick(new GameTick());

        // Must NOT snap back to Scorching bow while magic larva is still alive!
        assertEquals(Collections.singletonList(ItemID.SLAYER_STAFF_ENCHANTED), invokedItemIds);
        assertEquals(DoomGearSwitcher.GearRole.MAGIC_LARVA, plugin.getDesiredGearRole());

        // Now larva dies/despawns and min hold ticks elapse -> cleanly switches back to Scorching bow
        activeNpcs.remove(magicLarva);
        nowMs.addAndGet(1_500L);
        when(client.getTickCount()).thenReturn(105);
        plugin.onGameTick(new GameTick());

        assertEquals(Arrays.asList(ItemID.SLAYER_STAFF_ENCHANTED, ItemID.SCORCHING_BOW), invokedItemIds);
        assertEquals(DoomGearSwitcher.GearRole.MAIN_RANGED, plugin.getDesiredGearRole());
        assertNull(plugin.getLockedLarvaRole());
    }

    @Test
    public void testAutoCrystalHalberdSpecActivatesWhenEquippedAndDebounces() throws Exception
    {
        assertTrue(DoomPlugin.isCrystalHalberdWeapon(ItemID.CRYSTAL_HALBERD, "Crystal halberd"));
        assertTrue(DoomPlugin.isCrystalHalberdWeapon(ItemID.NZONE_CRYSTAL_HALBERD_NEW, "Crystal halberd"));
        assertTrue(DoomPlugin.isCrystalHalberdWeapon(-1, "Crystal halberd (i)"));
        assertFalse(DoomPlugin.isCrystalHalberdWeapon(ItemID.SCORCHING_BOW, "Scorching bow"));
        assertFalse(DoomPlugin.isCrystalHalberdWeapon(ItemID.NOXIOUS_HALBERD, "Noxious halberd"));

        assertTrue(DoomPlugin.shouldEnableCrystalHalberdSpec(
                true, true, true, false, ItemID.CRYSTAL_HALBERD, "Crystal halberd", false, 300, 100, 95));
        assertFalse(DoomPlugin.shouldEnableCrystalHalberdSpec(
                true, true, true, false, ItemID.CRYSTAL_HALBERD, "Crystal halberd", false, 290, 100, 95));
        assertFalse(DoomPlugin.shouldEnableCrystalHalberdSpec(
                true, true, true, false, ItemID.CRYSTAL_HALBERD, "Crystal halberd", true, 300, 100, 95));
        assertFalse(DoomPlugin.shouldEnableCrystalHalberdSpec(
                true, true, true, false, ItemID.CRYSTAL_HALBERD, "Crystal halberd", false, 300, 100, 99));

        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getTickCount()).thenReturn(250);
        when(client.getVarpValue(VarPlayerID.SA_ENERGY)).thenReturn(300);
        when(client.getVarpValue(VarPlayerID.SA_ATTACK)).thenReturn(0);

        Widget specBtn = mock(Widget.class);
        when(specBtn.isHidden()).thenReturn(false);
        when(specBtn.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(specBtn);

        ItemComposition challyComp = mock(ItemComposition.class);
        when(challyComp.getName()).thenReturn("Crystal halberd");
        when(client.getItemDefinition(ItemID.CRYSTAL_HALBERD)).thenReturn(challyComp);

        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[EquipmentInventorySlot.WEAPON.getSlotIdx() + 1];
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.CRYSTAL_HALBERD, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        Deque<GraphicsObject> emptyGfx = mock(Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);
        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS);
        when(boss.isDead()).thenReturn(false);
        @SuppressWarnings("unchecked")
        IndexedObjectSet<NPC> npcSet = mock(IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> Collections.singletonList(boss).iterator());
        doReturn(npcSet).when(wv).npcs();
        when(client.getTopLevelWorldView()).thenReturn(wv);

        setField(plugin, "client", client);
        setField(plugin, "config", new DoomConfig()
        {
            @Override
            public boolean autoCastDeathCharge()
            {
                return false;
            }

            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoDrinkAntiVenom()
            {
                return false;
            }

            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        });
        setField(plugin, "bankInterface", mock(DoomBankInterface.class));
        setField(plugin, "geInterface", mock(DoomGrandExchangeInterface.class));
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        List<NewMenuEntry> specEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, rect) -> specEntries.add(entry));

        // Same-tick WORN container update immediately clicks Special Attack orb once
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.WORN, worn));
        assertEquals(1, specEntries.size());
        assertEquals(MenuAction.CC_OP, specEntries.get(0).getType());
        assertEquals(InterfaceID.Orbs.SPECBUTTON, specEntries.get(0).getParam1());
        assertEquals("Use", specEntries.get(0).getOption());

        // Same-tick onGameTick does NOT double-toggle
        plugin.onGameTick(new GameTick());
        assertEquals(1, specEntries.size());
    }

    @Test
    public void testHumanizedPrayerAndGearSwitchScatterAndShutdownCancel() throws Exception
    {
        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(local.getName()).thenReturn("DoomTester");
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getCanvasWidth()).thenReturn(800);
        when(client.getCanvasHeight()).thenReturn(600);

        Widget magicPrayWidget = mock(Widget.class);
        when(magicPrayWidget.isHidden()).thenReturn(false);
        when(magicPrayWidget.getBounds()).thenReturn(new Rectangle(612, 320, 34, 34));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MAGIC.getIndex())).thenReturn(magicPrayWidget);

        Widget rangePrayWidget = mock(Widget.class);
        when(rangePrayWidget.isHidden()).thenReturn(false);
        when(rangePrayWidget.getBounds()).thenReturn(new Rectangle(648, 320, 34, 34));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_RANGE.getIndex())).thenReturn(rangePrayWidget);

        Widget invContainer = mock(Widget.class);
        when(invContainer.isHidden()).thenReturn(false);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(578, 224, 36, 32));
        when(slot0.getActions()).thenReturn(new String[]{null, "Wield"});
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        ItemComposition staffComp = mock(ItemComposition.class);
        when(staffComp.getName()).thenReturn("Slayer's staff");
        when(staffComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SLAYER_STAFF)).thenReturn(staffComp);

        ItemContainer inv = mock(ItemContainer.class);
        ItemContainer worn = mock(ItemContainer.class);
        Item[] invItems = new Item[]{new Item(ItemID.SLAYER_STAFF, 1)};
        Item[] wornItems = new Item[EquipmentInventorySlot.WEAPON.getSlotIdx() + 1];
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.SCORCHING_BOW, 1);
        when(inv.getItems()).thenReturn(invItems);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS);
        when(boss.getCombatLevel()).thenReturn(758);
        when(boss.isDead()).thenReturn(false);
        NPC magicLarva = mock(NPC.class);
        when(magicLarva.getId()).thenReturn(NpcID.DOM_DEMONIC_ENERGY_MAGE);
        when(magicLarva.isDead()).thenReturn(false);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        Deque<GraphicsObject> emptyGfx = mock(Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);
        @SuppressWarnings("unchecked")
        IndexedObjectSet<NPC> npcSet = mock(IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv2 -> Arrays.asList(boss, magicLarva).iterator());
        doReturn(npcSet).when(wv).npcs();
        when(client.getTopLevelWorldView()).thenReturn(wv);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", new DoomConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoDrinkAntiVenom()
            {
                return false;
            }

            @Override
            public boolean autoCastDeathCharge()
            {
                return false;
            }

            @Override
            public boolean autoCrystalHalberdSpec()
            {
                return false;
            }
        });
        setField(plugin, "bankInterface", mock(DoomBankInterface.class));
        setField(plugin, "geInterface", mock(DoomGrandExchangeInterface.class));
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        plugin.getHumanizedInput().setSynchronousTestModeForTest(true);
        plugin.getHumanizedInput().setPausedSupplierForTest(() -> false);
        plugin.getHumanizedInput().setCursorPosSupplierForTest(() -> new net.runelite.api.Point(400, 300));

        List<Long> sleeps = new ArrayList<>();
        List<NewMenuEntry> dispatchedEntries = new ArrayList<>();
        List<Rectangle> dispatchedRects = new ArrayList<>();
        plugin.getHumanizedInput().setSleeperForTest(sleeps::add);
        plugin.getHumanizedInput().setQuickMenuInvokerForTest((entry, rect) -> {
            dispatchedEntries.add(entry);
            dispatchedRects.add(rect);
        });

        // Repeated overhead prayer activations scatter inside the prayer widget without repeating pixels
        Set<String> magicPoints = new HashSet<>();
        for (int i = 0; i < 10; i++)
        {
            plugin.getPrayerDebouncer().reset();
            when(client.getTickCount()).thenReturn(100 + i * 2);
            Projectile orb = mock(Projectile.class);
            when(orb.getId()).thenReturn(SpotanimID.VFX_STANDARD_PROJECTILE_MAGIC);
            when(orb.getRemainingCycles()).thenReturn(60);
            ProjectileMoved pm = new ProjectileMoved();
            pm.setProjectile(orb);
            plugin.onProjectileMoved(pm);
        }

        assertEquals(10, dispatchedEntries.size());
        assertEquals(10, sleeps.size());
        for (int i = 0; i < dispatchedRects.size(); i++)
        {
            Rectangle r = dispatchedRects.get(i);
            assertFalse(Rs2UiHelper.isFallbackRectangle(r));
            assertEquals(1, r.width);
            assertEquals(1, r.height);
            assertTrue(magicPrayWidget.getBounds().contains(r.x, r.y));
            assertTrue(sleeps.get(i) > 0);
            magicPoints.add(r.x + "," + r.y);
        }
        assertTrue("Expected scattered prayer click coordinates, got " + magicPoints.size(), magicPoints.size() >= 5);

        // Gear switch for Magic Larva uses delayed humanized dispatch + slot scatter
        sleeps.clear();
        dispatchedEntries.clear();
        dispatchedRects.clear();
        when(client.getTickCount()).thenReturn(130);
        MenuEntry attackLarva = mock(MenuEntry.class);
        when(attackLarva.getNpc()).thenReturn(magicLarva);
        when(attackLarva.getOption()).thenReturn("Attack");
        plugin.onGameTick(new GameTick());
        plugin.onMenuOptionClicked(new MenuOptionClicked(attackLarva));

        boolean sawStaffDispatch = false;
        for (int i = 0; i < dispatchedEntries.size(); i++)
        {
            if (dispatchedEntries.get(i).getItemId() == ItemID.SLAYER_STAFF)
            {
                sawStaffDispatch = true;
                Rectangle r = dispatchedRects.get(i);
                assertFalse(Rs2UiHelper.isFallbackRectangle(r));
                assertTrue(slot0.getBounds().contains(r.x, r.y));
            }
        }
        assertTrue("Expected Slayer's staff humanized switch", sawStaffDispatch);
        assertTrue(sleeps.stream().anyMatch(ms -> ms > 0));

        plugin.shutDown();
    }

    @Test
    public void testManualWeaponStyleMapPopulatesWhenAutoGearSwitchOffWithoutEquipping() throws Exception
    {
        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);

        DoomConfig config = new DoomConfig()
        {
            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }

            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoDrinkAntiVenom()
            {
                return false;
            }

            @Override
            public boolean autoCastDeathCharge()
            {
                return false;
            }

            @Override
            public boolean autoCrystalHalberdSpec()
            {
                return false;
            }

            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };

        ItemComposition bowComp = mock(ItemComposition.class);
        when(bowComp.getName()).thenReturn("Scorching bow");
        when(bowComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SCORCHING_BOW)).thenReturn(bowComp);

        ItemComposition staffComp = mock(ItemComposition.class);
        when(staffComp.getName()).thenReturn("Slayer's staff (e)");
        when(staffComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SLAYER_STAFF_ENCHANTED)).thenReturn(staffComp);

        ItemComposition darklightComp = mock(ItemComposition.class);
        when(darklightComp.getName()).thenReturn("Darklight");
        when(darklightComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.DARKLIGHT)).thenReturn(darklightComp);

        ItemComposition challyComp = mock(ItemComposition.class);
        when(challyComp.getName()).thenReturn("Crystal halberd");
        when(challyComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.CRYSTAL_HALBERD)).thenReturn(challyComp);

        ItemContainer inv = mock(ItemContainer.class);
        Item[] invItems = new Item[]{
                new Item(ItemID.SCORCHING_BOW, 1),
                new Item(ItemID.SLAYER_STAFF_ENCHANTED, 1),
                new Item(ItemID.DARKLIGHT, 1),
                new Item(ItemID.CRYSTAL_HALBERD, 1)
        };
        when(inv.getItems()).thenReturn(invItems);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS);
        when(boss.getCombatLevel()).thenReturn(758);
        when(boss.isDead()).thenReturn(false);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        Deque<GraphicsObject> emptyGfx = mock(Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);
        @SuppressWarnings("unchecked")
        IndexedObjectSet<NPC> npcSet = mock(IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(i -> Collections.singletonList(boss).iterator());
        doReturn(npcSet).when(wv).npcs();
        when(client.getTopLevelWorldView()).thenReturn(wv);

        setField(plugin, "client", client);
        setField(plugin, "config", config);
        setField(plugin, "bankInterface", mock(DoomBankInterface.class));
        setField(plugin, "geInterface", mock(DoomGrandExchangeInterface.class));
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, inv));
        Map<Integer, DoomGearSwitcher.WeaponStyleHighlight> styleMap = plugin.getManualWeaponStyleHighlights();
        assertEquals(4, styleMap.size());
        assertEquals(DoomGearSwitcher.WeaponStyleHighlight.RANGED, styleMap.get(ItemID.SCORCHING_BOW));
        assertEquals(DoomGearSwitcher.WeaponStyleHighlight.MAGIC, styleMap.get(ItemID.SLAYER_STAFF_ENCHANTED));
        assertEquals(DoomGearSwitcher.WeaponStyleHighlight.MELEE, styleMap.get(ItemID.DARKLIGHT));
        assertEquals(DoomGearSwitcher.WeaponStyleHighlight.MELEE_SPEC, styleMap.get(ItemID.CRYSTAL_HALBERD));

        when(client.getTickCount()).thenReturn(150);
        plugin.onGameTick(new GameTick());
        assertTrue("Expected zero gear switch dispatches when autoGearSwitch is off", dispatched.isEmpty());
    }

    @Test
    public void testWidgetOverlayStyleColorResolutionAndRender() throws Exception
    {
        DoomConfig manualOffConfig = new DoomConfig()
        {
            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }
        };

        Color ranged = DoomWidgetOverlay.resolveStyleColor(DoomGearSwitcher.WeaponStyleHighlight.RANGED, manualOffConfig);
        Color magic = DoomWidgetOverlay.resolveStyleColor(DoomGearSwitcher.WeaponStyleHighlight.MAGIC, manualOffConfig);
        Color melee = DoomWidgetOverlay.resolveStyleColor(DoomGearSwitcher.WeaponStyleHighlight.MELEE, manualOffConfig);
        Color meleeSpec = DoomWidgetOverlay.resolveStyleColor(DoomGearSwitcher.WeaponStyleHighlight.MELEE_SPEC, manualOffConfig);

        // Range = green, Magic = blue, Melee = dark red, Melee Spec = lighter red
        assertTrue(ranged.getGreen() > ranged.getRed() && ranged.getGreen() > ranged.getBlue());
        assertTrue(magic.getBlue() > magic.getRed() && magic.getBlue() > magic.getGreen());
        assertTrue(melee.getRed() > melee.getGreen() && melee.getRed() > melee.getBlue());
        assertTrue(meleeSpec.getRed() > meleeSpec.getGreen() && meleeSpec.getRed() > meleeSpec.getBlue());

        double meleeLuminance = 0.2126 * melee.getRed() + 0.7152 * melee.getGreen() + 0.0722 * melee.getBlue();
        double specLuminance = 0.2126 * meleeSpec.getRed() + 0.7152 * meleeSpec.getGreen() + 0.0722 * meleeSpec.getBlue();
        assertTrue("Expected melee spec red to be strictly brighter than normal melee red", specLuminance > meleeLuminance);

        Client client = mock(Client.class);
        when(client.getVarcIntValue(171)).thenReturn(3); // Inventory tab

        Widget invWidget = mock(Widget.class);
        when(invWidget.isHidden()).thenReturn(false);

        Widget bowSlot = mockInventorySlotWidget(ItemID.SCORCHING_BOW, new Rectangle(580, 220, 32, 32));
        Widget staffSlot = mockInventorySlotWidget(ItemID.SLAYER_STAFF_ENCHANTED, new Rectangle(620, 220, 32, 32));
        Widget darklightSlot = mockInventorySlotWidget(ItemID.DARKLIGHT, new Rectangle(660, 220, 32, 32));
        Widget challySlot = mockInventorySlotWidget(ItemID.CRYSTAL_HALBERD, new Rectangle(700, 220, 32, 32));

        when(invWidget.getDynamicChildren()).thenReturn(new Widget[]{bowSlot, staffSlot, darklightSlot, challySlot});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invWidget);

        DoomPlugin plugin = mock(DoomPlugin.class);
        Map<Integer, DoomGearSwitcher.WeaponStyleHighlight> styleMap = Map.of(
                ItemID.SCORCHING_BOW, DoomGearSwitcher.WeaponStyleHighlight.RANGED,
                ItemID.SLAYER_STAFF_ENCHANTED, DoomGearSwitcher.WeaponStyleHighlight.MAGIC,
                ItemID.DARKLIGHT, DoomGearSwitcher.WeaponStyleHighlight.MELEE,
                ItemID.CRYSTAL_HALBERD, DoomGearSwitcher.WeaponStyleHighlight.MELEE_SPEC
        );
        when(plugin.getManualWeaponStyleHighlights()).thenReturn(styleMap);

        // 1. In Doom arena (between delves: inActiveFight = false) with autoGearSwitch = false -> renders all 4 style boxes
        when(plugin.isInDoomArena()).thenReturn(true);
        when(plugin.isInActiveFight()).thenReturn(false);
        DoomWidgetOverlay manualOverlay = new DoomWidgetOverlay(client, plugin, manualOffConfig);
        Graphics2D gManual = mock(Graphics2D.class);
        manualOverlay.render(gManual);

        ArgumentCaptor<Color> manualColors = ArgumentCaptor.forClass(Color.class);
        verify(gManual, atLeastOnce()).setColor(manualColors.capture());
        verify(gManual, times(4)).fill(any(Rectangle.class));
        verify(gManual, times(4)).draw(any(Rectangle.class));
        List<Color> drawn = manualColors.getAllValues();
        assertTrue(drawn.contains(new Color(ranged.getRed(), ranged.getGreen(), ranged.getBlue(), 255)));
        assertTrue(drawn.contains(new Color(magic.getRed(), magic.getGreen(), magic.getBlue(), 255)));
        assertTrue(drawn.contains(new Color(melee.getRed(), melee.getGreen(), melee.getBlue(), 255)));
        assertTrue(drawn.contains(new Color(meleeSpec.getRed(), meleeSpec.getGreen(), meleeSpec.getBlue(), 255)));

        // 2. With autoGearSwitch = true and inActiveFight = true -> uses desired switch highlights, not manual styles
        DoomConfig autoOnConfig = new DoomConfig()
        {
            @Override
            public boolean autoGearSwitch()
            {
                return true;
            }
        };
        when(plugin.isInActiveFight()).thenReturn(true);
        when(plugin.getDesiredInventorySwitchItemIds()).thenReturn(Collections.singleton(ItemID.CRYSTAL_HALBERD));
        DoomWidgetOverlay autoOverlay = new DoomWidgetOverlay(client, plugin, autoOnConfig);
        Graphics2D gAuto = mock(Graphics2D.class);
        autoOverlay.render(gAuto);

        ArgumentCaptor<Color> autoColors = ArgumentCaptor.forClass(Color.class);
        verify(gAuto, atLeastOnce()).setColor(autoColors.capture());
        verify(gAuto, times(1)).fill(any(Rectangle.class));
        verify(gAuto, times(1)).draw(any(Rectangle.class));
        assertFalse(autoColors.getAllValues().contains(new Color(meleeSpec.getRed(), meleeSpec.getGreen(), meleeSpec.getBlue(), 255)));

        // 3. Outside Doom arena -> renders nothing
        when(plugin.isInDoomArena()).thenReturn(false);
        when(plugin.isInActiveFight()).thenReturn(false);
        Graphics2D gOutside = mock(Graphics2D.class);
        manualOverlay.render(gOutside);
        verifyNoInteractions(gOutside);
    }

    @Test
    public void testOverheadRetryCooldownDroppedClickRetryAndPriorityGating() throws Exception
    {
        assertEquals(250L, DoomPlugin.OVERHEAD_PRAYER_RETRY_COOLDOWN_MS);

        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(300);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(80);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(50);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(false);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(0);

        @SuppressWarnings("unchecked")
        Deque<Projectile> emptyProjectiles = mock(Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        ItemContainer inv = mock(ItemContainer.class);
        Item food = new Item(ItemID.ANGLERFISH, 1);
        when(inv.getItems()).thenReturn(new Item[]{food});
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        DoomConfig offHumanizerCfg = new DoomConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "config", offHumanizerCfg);
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);
        setField(plugin, "lastOrbPrayer", Prayer.PROTECT_FROM_MAGIC);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);

        // Next-tick retry after 600ms succeeds (would have been locked out by 650ms)
        plugin.handleAutoOverheadPrayer();
        assertEquals(1, toggles.size());
        nowMs.addAndGet(100L);
        plugin.handleAutoOverheadPrayer();
        assertEquals(1, toggles.size());
        when(client.getTickCount()).thenReturn(301);
        nowMs.addAndGet(500L); // total 600ms >= 250ms
        plugin.handleAutoOverheadPrayer();
        assertEquals(2, toggles.size());

        // While required overhead is inactive, Death Charge, Spec Orb, and non-combo consumables defer
        assertTrue(plugin.isOverheadSwitchInFlightOrUnmet());
        plugin.handleAutoDeathCharge();
        plugin.handleAutoCrystalHalberdSpec();
        plugin.handleAutoConsumables();
        verify(client, never()).getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE);
        verify(client, never()).getItemDefinition(ItemID.ANGLERFISH);

        // Dropped overhead click retry fires immediately on onClientTick and respects cap
        setField(plugin, "lastDroppedOverheadRetryMs", 0L);
        setField(plugin, "droppedOverheadRetriesThisTick", 0);
        Field retryField = DoomHumanizedInput.class.getDeclaredField("droppedOverheadRetryPrayer");
        retryField.setAccessible(true);
        @SuppressWarnings("unchecked")
        java.util.concurrent.atomic.AtomicReference<Rs2PrayerEnum> retryRef =
                (java.util.concurrent.atomic.AtomicReference<Rs2PrayerEnum>) retryField.get(plugin.getHumanizedInput());

        retryRef.set(Rs2PrayerEnum.PROTECT_MAGIC);
        plugin.onClientTick(new net.runelite.api.events.ClientTick());
        assertEquals(3, toggles.size());

        retryRef.set(Rs2PrayerEnum.PROTECT_MAGIC);
        setField(plugin, "lastDroppedOverheadRetryMs", 0L);
        plugin.onClientTick(new net.runelite.api.events.ClientTick());
        assertEquals(4, toggles.size());

        // 3rd retry in the same tick is capped by MAX_DROPPED_OVERHEAD_RETRIES_PER_TICK
        retryRef.set(Rs2PrayerEnum.PROTECT_MAGIC);
        setField(plugin, "lastDroppedOverheadRetryMs", 0L);
        plugin.onClientTick(new net.runelite.api.events.ClientTick());
        assertEquals(4, toggles.size());
    }

    @Test
    public void testLeviathanOrbImpactSpotanimsPruneFrontOrbAndMeleeLingerTracksTicks() throws Exception
    {
        assertEquals(Prayer.PROTECT_FROM_MELEE, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_STANDARD_IMPACT_MELEE));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_STANDARD_IMPACT_MAGIC));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_STANDARD_IMPACT_RANGE));
        assertEquals(Prayer.PROTECT_FROM_MELEE, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, DoomPlugin.prayerForImpactSpotanimId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01));
        assertNull(DoomPlugin.prayerForImpactSpotanimId(999999));

        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        WorldView wv = mock(WorldView.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(80);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(local.hasSpotAnim(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01)).thenReturn(true);

        setField(plugin, "client", client);
        setField(plugin, "config", new DoomConfig()
        {
            @Override
            public boolean enableSoundAlerts()
            {
                return false;
            }
        });
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);
        setField(plugin, "phase", DoomPhase.STANDARD);

        Projectile magicOrb = mock(Projectile.class);
        when(magicOrb.getId()).thenReturn(SpotanimID.VFX_STANDARD_PROJECTILE_MAGIC);
        when(magicOrb.getRemainingCycles()).thenReturn(10);
        @SuppressWarnings("unchecked")
        List<DoomPlugin.TrackedOrb> orbs = (List<DoomPlugin.TrackedOrb>) getField(plugin, "trackedOrbs");
        orbs.add(new DoomPlugin.TrackedOrb(magicOrb, Prayer.PROTECT_FROM_MAGIC, 100, 1));

        net.runelite.api.events.GraphicChanged gc = new net.runelite.api.events.GraphicChanged();
        gc.setActor(local);
        plugin.onGraphicChanged(gc);
        assertTrue("Expected front orb pruned on Leviathan magic impact spotanim", orbs.isEmpty());

        // Melee linger tracker increments outside MELEE_PUNISH and resets inside MELEE_PUNISH
        NPC boss = mock(NPC.class);
        net.runelite.api.coords.WorldPoint bossSw = net.runelite.api.coords.WorldPoint.fromRegion(13668, 29, 35, 0);
        net.runelite.api.coords.WorldPoint adjacent = net.runelite.api.coords.WorldPoint.fromRegion(13668, 28, 37, 0);
        net.runelite.api.coords.LocalPoint localLp = new net.runelite.api.coords.LocalPoint(100, 100, 0);
        when(boss.getWorldLocation()).thenReturn(bossSw);
        when(local.getLocalLocation()).thenReturn(localLp);
        when(wv.isInstance()).thenReturn(false);

        DoomPlugin spyPlugin = org.mockito.Mockito.spy(plugin);
        org.mockito.Mockito.doReturn(adjacent).when(spyPlugin).toTemplateWorldPoint(localLp);
        org.mockito.Mockito.doReturn(bossSw).when(spyPlugin).toTemplateWorldPoint(bossSw);
        setField(spyPlugin, "doomNpc", boss);

        spyPlugin.updateMeleeLingerAlert();
        assertEquals(1, spyPlugin.getConsecutiveMeleeRangeTicks());
        spyPlugin.updateMeleeLingerAlert();
        assertEquals(2, spyPlugin.getConsecutiveMeleeRangeTicks());

        setField(spyPlugin, "phase", DoomPhase.MELEE_PUNISH);
        spyPlugin.updateMeleeLingerAlert();
        assertEquals(0, spyPlugin.getConsecutiveMeleeRangeTicks());
    }

    @Test
    public void testBeamAndCarSlamCountdownsHudRoleDecouplingPhaseResetsAndBannerClearance() throws Exception
    {
        DoomPlugin plugin = new DoomPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        WorldView wv = mock(WorldView.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(80);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);

        DoomConfig manualCfg = new DoomConfig()
        {
            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }

            @Override
            public boolean autoSwitchMeleePunish()
            {
                return false;
            }

            @Override
            public boolean enableSoundAlerts()
            {
                return false;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "bankInterface", mock(DoomBankInterface.class));
        setField(plugin, "config", manualCfg);
        setField(plugin, "inDoomArena", true);
        setField(plugin, "inActiveFight", true);

        // 1. Beam 13t countdown starts on DOM_BEAM_CHARGE, decrements on next tick, clears on DOM_BEAM_CANCEL
        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS);
        when(boss.getAnimation()).thenReturn(net.runelite.api.gameval.AnimationID.DOM_BEAM_CHARGE);
        when(boss.getOverheadSpriteIds()).thenReturn(new short[]{(short) HeadIcon.RANGE_MAGE.ordinal()});
        setField(plugin, "doomNpc", boss);
        setField(plugin, "totalTicks", 10);

        java.lang.reflect.Method refreshPhase = DoomPlugin.class.getDeclaredMethod("refreshPhaseAndTimers");
        refreshPhase.setAccessible(true);

        net.runelite.api.events.AnimationChanged animEv = new net.runelite.api.events.AnimationChanged();
        animEv.setActor(boss);
        plugin.onAnimationChanged(animEv);
        assertEquals(DoomPlugin.BEAM_CHARGE_TICKS, plugin.getBeamTicksRemaining());

        // Decoupled hudGearRole shows MELEE_PUNISH even with autoGearSwitch=false and autoSwitchMeleePunish=false
        refreshPhase.invoke(plugin);
        assertEquals(DoomPhase.MELEE_PUNISH, plugin.getPhase());
        java.lang.reflect.Method handleGear = DoomPlugin.class.getDeclaredMethod("handleAutoGearSwitch");
        handleGear.setAccessible(true);
        handleGear.invoke(plugin);
        assertEquals(DoomGearSwitcher.GearRole.MAIN_RANGED, plugin.getDesiredGearRole());
        assertEquals(DoomGearSwitcher.GearRole.MELEE_PUNISH, plugin.getHudGearRole());

        setField(plugin, "totalTicks", 11);
        refreshPhase.invoke(plugin);
        assertEquals(DoomPlugin.BEAM_CHARGE_TICKS - 1, plugin.getBeamTicksRemaining());

        when(boss.getAnimation()).thenReturn(net.runelite.api.gameval.AnimationID.DOM_BEAM_CANCEL);
        plugin.onAnimationChanged(animEv);
        assertEquals(0, plugin.getBeamTicksRemaining());

        // 2. Car Slam 6t countdown starts on DOM_BURROWED_EXPLOSION, decrements in BURROW_CAR, resets in SHIELD
        when(boss.getId()).thenReturn(NpcID.DOM_BOSS_BURROWED);
        when(boss.getAnimation()).thenReturn(net.runelite.api.gameval.AnimationID.DOM_BURROWED_EXPLOSION);
        setField(plugin, "totalTicks", 20);
        plugin.onAnimationChanged(animEv);
        assertEquals(DoomPlugin.CAR_SLAM_WINDUP_TICKS, plugin.getCarSlamTicksRemaining());

        setField(plugin, "totalTicks", 21);
        refreshPhase.invoke(plugin);
        assertEquals(DoomPlugin.CAR_SLAM_WINDUP_TICKS - 1, plugin.getCarSlamTicksRemaining());

        // Countdown reaches 0 at tick 26 and does NOT re-trigger while DOM_BURROWED_EXPLOSION lingers
        for (int t = 22; t <= 27; t++)
        {
            setField(plugin, "totalTicks", t);
            refreshPhase.invoke(plugin);
        }
        assertEquals(0, plugin.getCarSlamTicksRemaining());

        // Clearing animation/spotanim releases the latch so a subsequent slam starts cleanly
        when(boss.getAnimation()).thenReturn(-1);
        setField(plugin, "totalTicks", 28);
        refreshPhase.invoke(plugin);
        when(boss.getAnimation()).thenReturn(net.runelite.api.gameval.AnimationID.DOM_BURROWED_EXPLOSION);
        setField(plugin, "totalTicks", 29);
        refreshPhase.invoke(plugin);
        assertEquals(DoomPlugin.CAR_SLAM_WINDUP_TICKS, plugin.getCarSlamTicksRemaining());

        when(boss.getId()).thenReturn(NpcID.DOM_BOSS_SHIELDED);
        when(boss.getAnimation()).thenReturn(-1);
        refreshPhase.invoke(plugin);
        assertEquals(DoomPhase.SHIELD, plugin.getPhase());
        assertEquals(0, plugin.getCarSlamTicksRemaining());

        // LOADING clears meleePunishActive as well as both countdowns
        setField(plugin, "meleePunishActive", true);
        setField(plugin, "beamTicksRemaining", 9);
        setField(plugin, "carSlamTicksRemaining", 4);
        net.runelite.api.events.GameStateChanged loadingEv = new net.runelite.api.events.GameStateChanged();
        loadingEv.setGameState(GameState.LOADING);
        plugin.onGameStateChanged(loadingEv);
        assertFalse(plugin.isMeleePunishActive());
        assertEquals(0, plugin.getBeamTicksRemaining());
        assertEquals(0, plugin.getCarSlamTicksRemaining());

        // 3. Melee linger counter resets during SHIELD and BURROW_CAR
        setField(plugin, "consecutiveMeleeRangeTicks", 5);
        plugin.updateMeleeLingerAlert();
        assertEquals(0, plugin.getConsecutiveMeleeRangeTicks());

        setField(plugin, "phase", DoomPhase.BURROW_CAR);
        setField(plugin, "consecutiveMeleeRangeTicks", 7);
        plugin.updateMeleeLingerAlert();
        assertEquals(0, plugin.getConsecutiveMeleeRangeTicks());

        // 4. DoomFlashOverlay banner baseline clears HpbarHud.OUTER_BORDER and respects >= 88 floor
        Rectangle bounds = new Rectangle(0, 0, 1252, 792);
        assertEquals(88, DoomFlashOverlay.resolveBannerBaselineY(null, bounds, 16));

        Widget hpOuter = mock(Widget.class);
        when(hpOuter.isHidden()).thenReturn(false);
        when(hpOuter.getBounds()).thenReturn(new Rectangle(400, 10, 450, 70));
        when(client.getWidget(InterfaceID.HpbarHud.OUTER_BORDER)).thenReturn(hpOuter);
        assertEquals(104, DoomFlashOverlay.resolveBannerBaselineY(client, bounds, 16));
    }

    private static Object getField(Object target, String name) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static Widget mockInventorySlotWidget(int itemId, Rectangle bounds)
    {
        Widget w = mock(Widget.class);
        when(w.isHidden()).thenReturn(false);
        when(w.getItemId()).thenReturn(itemId);
        when(w.getBounds()).thenReturn(bounds);
        return w;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
