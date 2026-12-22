package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisFlashOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisHudOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisSceneOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Rectangle;
import java.lang.reflect.Field;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class FortisColosseumPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTag()
    {
        PluginDescriptor descriptor = FortisColosseumPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());
    }

    @Test
    public void testLifecycleDefersBankGeAndHintArrowToClientThread() throws Exception
    {
        FortisColosseumPlugin plugin = new FortisColosseumPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        FortisBankInterface bankInterface = mock(FortisBankInterface.class);
        FortisGrandExchangeInterface geInterface = mock(FortisGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", new FortisColosseumConfig() {});
        setField(plugin, "supplyCalculator", mock(FortisSupplyCalculator.class));
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(FortisHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(FortisSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(FortisPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(FortisWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(FortisFlashOverlay.class));

        plugin.startUp();
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();
        verify(overlayManager, times(5)).add(any());

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(bankInterface).init();
        verify(geInterface).init();

        plugin.shutDown();
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();
        verify(client, never()).clearHintArrow();
        verify(overlayManager, times(5)).remove(any());

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
        verify(client).clearHintArrow();
    }

    @Test
    public void testAutoPrayerAndThrallDispatchOnWaves1To11AndSuppressedOnWave12() throws Exception
    {
        FortisColosseumPlugin plugin = new FortisColosseumPlugin();
        Client client = mock(Client.class);
        WorldView wv = mock(WorldView.class);
        Player local = mock(Player.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(100);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getBaseX()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_X);
        when(wv.getBaseY()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_Y);
        when(wv.getPlane()).thenReturn(0);

        when(local.isDead()).thenReturn(false);
        when(local.getLocalLocation()).thenReturn(new LocalPoint(23 * 128 + 64, 43 * 128 + 64));
        when(local.getWorldArea()).thenReturn(new WorldArea(1815, 3115, 1, 1, 0));
        when(local.getIdlePoseAnimation()).thenReturn(808);
        when(local.getPoseAnimation()).thenReturn(808);

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.DEFENCE)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.DEFENCE)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getCanvasWidth()).thenReturn(765);
        when(client.getCanvasHeight()).thenReturn(503);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN)).thenReturn(0);

        // Book of the dead in inventory + Bowfa worn
        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.BOOK_OF_THE_DEAD, 1)});
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[14];
        for (int i = 0; i < wornItems.length; i++) wornItems[i] = new Item(-1, 0);
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        ItemComposition bookComp = mock(ItemComposition.class);
        when(bookComp.getName()).thenReturn("Book of the dead");
        when(bookComp.getNote()).thenReturn(-1);
        when(client.getItemDefinition(ItemID.BOOK_OF_THE_DEAD)).thenReturn(bookComp);
        ItemComposition bowfaComp = mock(ItemComposition.class);
        when(bowfaComp.getName()).thenReturn("Bow of faerdhinen (c)");
        when(client.getItemDefinition(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS)).thenReturn(bowfaComp);

        // Live Serpent Shaman with LOS on Wave 1
        NPC shaman = mock(NPC.class);
        when(shaman.getIndex()).thenReturn(5);
        when(shaman.getId()).thenReturn(NpcID.COLOSSEUM_STANDARD_MAGER);
        when(shaman.getName()).thenReturn("Serpent shaman");
        when(shaman.isDead()).thenReturn(false);
        when(shaman.getLocalLocation()).thenReturn(new LocalPoint(23 * 128 + 64, 38 * 128 + 64));
        WorldArea shamanArea = mock(WorldArea.class);
        when(shamanArea.distanceTo(any(WorldArea.class))).thenReturn(5);
        when(shamanArea.hasLineOfSightTo(any(WorldView.class), any(WorldArea.class))).thenReturn(true);
        when(shaman.getWorldArea()).thenReturn(shamanArea);
        doReturn(new MockIndexedCollection<>(Collections.singletonList(shaman))).when(wv).npcs();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyGfx).when(wv).getGraphicsObjects();

        setField(plugin, "client", client);
        setField(plugin, "config", new FortisColosseumConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        });
        plugin.setThrallRuneCheckerForTest(t -> true);

        List<Rs2PrayerEnum> toggledPrayers = new ArrayList<>();
        plugin.getPrayerDebouncer().setToggleActionForTest(toggledPrayers::add);

        List<NewMenuEntry> invokedEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, rect) -> invokedEntries.add(entry));

        plugin.onGameTick(new GameTick());

        assertTrue(toggledPrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));
        assertEquals(1, invokedEntries.size());
        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON, invokedEntries.get(0).getParam1());

        // Now Sol Heredit spawns -> Wave 12 -> Wave 1-11 thralls/prayers suppressed
        invokedEntries.clear();
        toggledPrayers.clear();
        NPC sol = mock(NPC.class);
        when(sol.getId()).thenReturn(NpcID.COLOSSEUM_SOL_P1);
        doReturn(new MockIndexedCollection<>(Collections.singletonList(sol))).when(wv).npcs();
        when(client.getTickCount()).thenReturn(110);

        plugin.onGameTick(new GameTick());
        assertTrue(invokedEntries.isEmpty());
        assertTrue(toggledPrayers.isEmpty());
    }

    @Test
    public void testPostMenuSortSwapsFremennikPriorityAndShiftWalkHere()
    {
        NPC archer = mock(NPC.class);
        when(archer.getId()).thenReturn(NpcID.COLOSSEUM_WARBANDER_RANGED_FEMALE);
        NPC berserker = mock(NPC.class);
        when(berserker.getId()).thenReturn(NpcID.COLOSSEUM_WARBANDER_MELEE_MALE);

        MenuEntry archerAttack = mock(MenuEntry.class);
        when(archerAttack.getOption()).thenReturn("Attack");
        when(archerAttack.getNpc()).thenReturn(archer);

        MenuEntry berserkerAttack = mock(MenuEntry.class);
        when(berserkerAttack.getOption()).thenReturn("Attack");
        when(berserkerAttack.getNpc()).thenReturn(berserker);

        MenuEntry walkHere = mock(MenuEntry.class);
        when(walkHere.getType()).thenReturn(MenuAction.WALK);

        Menu menu = mock(Menu.class);
        MenuEntry[] entries = new MenuEntry[]{walkHere, berserkerAttack, archerAttack};
        when(menu.getMenuEntries()).thenReturn(entries);

        // Fremennik priority promotes Berserker above Archer
        assertTrue(FortisColosseumPlugin.prioritizeFremennikAttack(menu));
        assertEquals(berserkerAttack, entries[2]);

        // Shift-click Walk Here promotes Walk Here above top NPC entry
        assertTrue(FortisColosseumPlugin.swapWalkHereOverNpcs(menu));
        assertEquals(walkHere, entries[2]);
    }

    @Test
    public void testNoPrayerOnColosseumEntryOrModalDismissBeforeWaveStarts() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        // Enter Colosseum with no living hostiles and no wave-start message
        fx.tickAndAdvance(100);
        fx.tickAndAdvance(101);
        FortisWaveHandler.WaveStateSnapshot snap = fx.plugin.getWaveSnapshot();
        assertTrue(fx.toggledPrayers.isEmpty());
        assertTrue(fx.invokedEntries.isEmpty());
        assertNull(snap.getRequiredOverhead());
        assertFalse(snap.isWaveStarted());
        assertFalse(snap.isWaveStarting());

        // Open intermission modal for one tick, then close without sending "Wave: 1"
        Widget intermission = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.UNIVERSE)).thenReturn(intermission);
        fx.tickAndAdvance(102);
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.UNIVERSE)).thenReturn(null);
        fx.tickAndAdvance(103);

        assertTrue(fx.toggledPrayers.isEmpty());
        assertTrue(fx.invokedEntries.isEmpty());
        assertFalse(fx.plugin.getWaveSnapshot().isWaveStarted());
        assertNull(fx.plugin.getWaveSnapshot().getRequiredOverhead());
    }

    @Test
    public void testNoPrayerGearOrThrallAssistsWhileIntermissionOrDialogueOpen() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        NPC berserker = mockNpc(7, NpcID.COLOSSEUM_WARBANDER_MELEE_MALE, "Berserker", 23, 38, true);
        setNpcs(fx.wv, Collections.singletonList(berserker));
        when(fx.client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(true);

        // Intermission MOD_BUTTON_1 visible blocks prayer, gear switch, and thrall cast
        Widget modBtn = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.MOD_BUTTON_1)).thenReturn(modBtn);
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "<col=ef1020>Wave: 1</col>");
        fx.tickAndAdvance(100);
        fx.tickAndAdvance(101);

        assertTrue(fx.plugin.getWaveSnapshot().isIntermissionOpen());
        assertTrue(fx.plugin.getWaveSnapshot().isBlockingUiOpen());
        assertNull(fx.plugin.getWaveSnapshot().getRequiredOverhead());
        assertTrue(fx.toggledPrayers.isEmpty());
        assertTrue(fx.invokedEntries.isEmpty());

        // Close intermission, open Minimus/ChatLeft dialogue -> still zero assists
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.MOD_BUTTON_1)).thenReturn(null);
        Widget chatLeft = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ChatLeft.UNIVERSE)).thenReturn(chatLeft);
        fx.tickAndAdvance(102);

        assertFalse(fx.plugin.getWaveSnapshot().isIntermissionOpen());
        assertTrue(fx.plugin.getWaveSnapshot().isBlockingUiOpen());
        assertNull(fx.plugin.getWaveSnapshot().getRequiredOverhead());
        assertTrue(fx.toggledPrayers.isEmpty());
        assertTrue(fx.invokedEntries.isEmpty());
    }

    @Test
    public void testWave1CompletionDisablesPrayersOnceAndDoesNotPrayMagicDuringWave2Intermission() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        // Wave 1 starts via game message
        when(fx.client.getTickCount()).thenReturn(100);
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "<col=ef1020>Wave: 1</col>");
        fx.tickAndAdvance(100);
        assertTrue(fx.toggledPrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));
        assertTrue(fx.plugin.getWaveSnapshot().isWaveStarting());

        // Living hostile spawns and Protect from Magic is active
        fx.toggledPrayers.clear();
        NPC shaman = mockNpc(5, NpcID.COLOSSEUM_STANDARD_MAGER, "Serpent shaman", 23, 38, true);
        setNpcs(fx.wv, Collections.singletonList(shaman));
        when(fx.client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(true);
        when(fx.client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(1);
        fx.tickAndAdvance(101);

        // Wave 1 completes and hostiles clear -> disables Protect from Magic once, advances to wave 2
        fx.toggledPrayers.clear();
        setNpcs(fx.wv, Collections.emptyList());
        when(fx.client.getTickCount()).thenReturn(102);
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "Wave 1 completed! Wave duration: 0:18.0");
        fx.tickAndAdvance(102);

        assertEquals(2, fx.plugin.getWaveSnapshot().getWaveNumber());
        assertFalse(fx.plugin.getWaveSnapshot().isWaveStarted());
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), fx.toggledPrayers);

        // Prayer turns off -> no further toggles, and opening Wave 2 intermission does NOT re-enable Magic
        fx.toggledPrayers.clear();
        when(fx.client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(false);
        when(fx.client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(0);
        fx.tickAndAdvance(103);
        assertTrue(fx.toggledPrayers.isEmpty());

        Widget intermission = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.UNIVERSE)).thenReturn(intermission);
        fx.tickAndAdvance(104);
        assertTrue(fx.toggledPrayers.isEmpty());
        assertNull(fx.plugin.getWaveSnapshot().getRequiredOverhead());
    }

    @Test
    public void testWave2StartActivatesMissilesAndIgnoresPublicChat() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        // Public chat message must be ignored
        when(fx.client.getTickCount()).thenReturn(100);
        fx.sendChat(ChatMessageType.PUBLICCHAT, "Wave: 2");
        fx.tickAndAdvance(100);
        assertTrue(fx.toggledPrayers.isEmpty());
        assertFalse(fx.plugin.getWaveSnapshot().isWaveStarted());

        // Real game message starts Wave 2 -> Protect from Missiles activates
        when(fx.client.getTickCount()).thenReturn(101);
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "<col=ef1020>Wave: 2</col>");
        fx.tickAndAdvance(101);

        FortisWaveHandler.WaveStateSnapshot snap = fx.plugin.getWaveSnapshot();
        assertEquals(2, snap.getWaveNumber());
        assertTrue(snap.isWaveStarting());
        assertEquals(Prayer.PROTECT_FROM_MISSILES, snap.getRequiredOverhead());
        assertTrue(fx.toggledPrayers.contains(Rs2PrayerEnum.PROTECT_RANGE));
    }

    @Test
    public void testAutoEatBelow40HpBrewFallbackAndCriticalComboEat() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        ItemContainer inv = mock(ItemContainer.class);
        when(fx.client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        stubItemDef(fx.client, ItemID.SHARK, "Shark", new String[]{null, "Eat"});
        stubItemDef(fx.client, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", new String[]{null, "Drink"});
        stubItemDef(fx.client, ItemID._4DOSE2RESTORE, "Super restore(4)", new String[]{null, "Drink"});
        stubItemDef(fx.client, ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", new String[]{null, "Eat"});

        // 1. At 41 HP -> no eat
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1),
                new Item(ItemID._4DOSE2RESTORE, 1),
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1)
        });
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(41);
        fx.tickAndAdvance(100);
        assertTrue(fx.invokedEntries.isEmpty());

        // 2. At 39 HP -> eats Shark
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(39);
        fx.tickAndAdvance(101);
        assertEquals(1, fx.invokedEntries.size());
        assertEquals(ItemID.SHARK, fx.invokedEntries.get(0).getItemId());
        assertEquals("Eat", fx.invokedEntries.get(0).getOption());

        // 3. Critical 22 HP after cooldown -> Hard Food + Brew + Karambwan combo-eat in one tick
        fx.invokedEntries.clear();
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(22);
        fx.tickAndAdvance(105);
        assertEquals(3, fx.invokedEntries.size());
        assertEquals(ItemID.SHARK, fx.invokedEntries.get(0).getItemId());
        assertEquals(ItemID._4DOSEPOTIONOFSARADOMIN, fx.invokedEntries.get(1).getItemId());
        assertEquals(ItemID.TBWT_COOKED_KARAMBWAN, fx.invokedEntries.get(2).getItemId());

        // 4. Only brew + restore left with drained Strength -> brew fallback at 39 HP, then restore pairing
        fx.invokedEntries.clear();
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1),
                new Item(ItemID._4DOSE2RESTORE, 1)
        });
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(39);
        fx.tickAndAdvance(110);
        assertEquals(1, fx.invokedEntries.size());
        assertEquals(ItemID._4DOSEPOTIONOFSARADOMIN, fx.invokedEntries.get(0).getItemId());

        fx.invokedEntries.clear();
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(55);
        when(fx.client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(85);
        fx.tickAndAdvance(114);
        assertEquals(1, fx.invokedEntries.size());
        assertEquals(ItemID._4DOSE2RESTORE, fx.invokedEntries.get(0).getItemId());
    }

    @Test
    public void testAutoDrinkPrayerUnder20PointsIncludingWave12() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        ItemContainer inv = mock(ItemContainer.class);
        when(fx.client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._4DOSE2RESTORE, 1),
                new Item(ItemID._2DOSE2RESTORE, 1),
                new Item(ItemID.SHARK, 1)
        });
        stubItemDef(fx.client, ItemID._4DOSE2RESTORE, "Super restore(4)", new String[]{null, "Drink"});
        stubItemDef(fx.client, ItemID._2DOSE2RESTORE, "Super restore(2)", new String[]{null, "Drink"});
        stubItemDef(fx.client, ItemID.SHARK, "Shark", new String[]{null, "Eat"});

        // At 20 prayer -> no drink
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(20);
        fx.tickAndAdvance(100);
        assertTrue(fx.invokedEntries.isEmpty());

        // At 19 prayer -> drinks lowest-dose Super restore(2)
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(19);
        fx.tickAndAdvance(101);
        assertEquals(1, fx.invokedEntries.size());
        assertEquals(ItemID._2DOSE2RESTORE, fx.invokedEntries.get(0).getItemId());
        assertEquals("Drink", fx.invokedEntries.get(0).getOption());

        // Wave 12 Sol Heredit present: Waves 1-11 prayers/thralls suppressed, consumables STILL active
        fx.invokedEntries.clear();
        fx.toggledPrayers.clear();
        NPC sol = mock(NPC.class);
        when(sol.getId()).thenReturn(NpcID.COLOSSEUM_SOL_P1);
        setNpcs(fx.wv, Collections.singletonList(sol));
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(35);
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        fx.tickAndAdvance(106);

        assertTrue(fx.toggledPrayers.isEmpty());
        assertEquals(2, fx.invokedEntries.size());
        assertEquals(ItemID.SHARK, fx.invokedEntries.get(0).getItemId());
        assertEquals(ItemID._2DOSE2RESTORE, fx.invokedEntries.get(1).getItemId());
    }

    @Test
    public void testConsumablesSuppressedDuringIntermissionAndDialogue() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setNpcs(fx.wv, Collections.emptyList());

        ItemContainer inv = mock(ItemContainer.class);
        when(fx.client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._4DOSE2RESTORE, 1)
        });
        stubItemDef(fx.client, ItemID.SHARK, "Shark", new String[]{null, "Eat"});
        stubItemDef(fx.client, ItemID._4DOSE2RESTORE, "Super restore(4)", new String[]{null, "Drink"});
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(25);
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(10);

        Widget intermission = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.UNIVERSE)).thenReturn(intermission);
        fx.tickAndAdvance(100);
        assertTrue(fx.invokedEntries.isEmpty());

        when(fx.client.getWidget(InterfaceID.ColosseumIntermission2.UNIVERSE)).thenReturn(null);
        Widget chatLeft = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ChatLeft.UNIVERSE)).thenReturn(chatLeft);
        fx.tickAndAdvance(101);
        assertTrue(fx.invokedEntries.isEmpty());
    }

    @Test
    public void testHumanizedProfileDispatchesScatteredDelayedAssistsAcrossAllMicroAssists() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        setField(fx.plugin, "config", new FortisColosseumConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return true;
            }

            @Override
            public boolean fuzzConsumableThresholds()
            {
                return false;
            }
        });

        List<NewMenuEntry> quickEntries = new ArrayList<>();
        List<Rectangle> quickRects = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        fx.plugin.getHumanizedPrayerDebounceGate().setClockForTest(fx.fakeClock::get);
        fx.plugin.getAssistDispatcher().setSynchronousTestModeForTest(true);
        fx.plugin.getAssistDispatcher().setQuickMenuInvokerForTest((entry, rect) ->
        {
            quickEntries.add(entry);
            quickRects.add(rect);
        });
        fx.plugin.getAssistDispatcher().setSleeperForTest(sleeps::add);

        ItemContainer inv = mock(ItemContainer.class);
        when(fx.client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID.SANGUINESTI_STAFF, 1),
                new Item(ItemID.SHARK, 1),
                new Item(ItemID._2DOSE2RESTORE, 1)
        });
        stubItemDef(fx.client, ItemID.SHARK, "Shark", new String[]{null, "Eat"});
        stubItemDef(fx.client, ItemID._2DOSE2RESTORE, "Super restore(2)", new String[]{null, "Drink"});

        NPC berserker = mockNpc(7, NpcID.COLOSSEUM_WARBANDER_MELEE_MALE, "Berserker", 23, 38, true);
        NPC shaman = mockNpc(5, NpcID.COLOSSEUM_STANDARD_MAGER, "Serpent shaman", 23, 38, true);
        setNpcs(fx.wv, Arrays.asList(berserker, shaman));

        try (MockedStatic<Rs2Prayer> rs2PrayerMock = Mockito.mockStatic(Rs2Prayer.class))
        {
            rs2PrayerMock.when(Rs2Prayer::getBestRangePrayer).thenReturn(Rs2PrayerEnum.RIGOUR);

            // Tick 100: live combat + low HP + low prayer + targeting Berserker -> overhead, offensive, staggered gear switch, eat, restore
            when(fx.client.getLocalPlayer().getInteracting()).thenReturn(berserker);
            when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(35);
            when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
            fx.sendChat(ChatMessageType.GAMEMESSAGE, "<col=ef1020>Wave: 1</col>");
            fx.tickAndAdvance(100);

            assertTrue(fx.toggledPrayers.isEmpty());
            assertTrue(fx.invokedEntries.isEmpty());
            assertTrue(quickEntries.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.PROTECT_MAGIC.getIndex()));
            assertTrue(quickEntries.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.RIGOUR.getIndex()));
            assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID.SANGUINESTI_STAFF));
            assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID.SHARK));
            assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID._2DOSE2RESTORE));
            assertTrue(sleeps.stream().anyMatch(ms -> ms > 0L));

            for (Rectangle rect : quickRects)
            {
                assertEquals(1, rect.width);
                assertEquals(1, rect.height);
                assertTrue(rect.x >= 2 && rect.x <= 762);
                assertTrue(rect.y >= 2 && rect.y <= 500);
            }

            // Debounce gate: immediate sub-cooldown tick does not double-toggle Protect from Magic before varbit flips
            quickEntries.clear();
            fx.fakeClock.addAndGet(100L);
            when(fx.client.getTickCount()).thenReturn(100);
            fx.plugin.onGameTick(new GameTick());
            assertFalse(quickEntries.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.PROTECT_MAGIC.getIndex()));

            // Tick 103: healthy HP/prayer with Sanguinesti staff already equipped (no switch) -> thrall cast fires humanized
            quickEntries.clear();
            when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.BOOK_OF_THE_DEAD, 1)});
            when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
            when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(85);
            when(fx.client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(1);
            when(fx.client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(true);
            when(fx.client.getVarbitValue(Rs2PrayerEnum.RIGOUR.getVarbit())).thenReturn(1);
            fx.tickAndAdvance(103);
            assertTrue(quickEntries.stream().anyMatch(e -> e.getParam1() == InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON));

            // Wave completes -> staggered post-wave disable turns off active prayers
            quickEntries.clear();
            sleeps.clear();
            setNpcs(fx.wv, Collections.emptyList());
            fx.sendChat(ChatMessageType.GAMEMESSAGE, "Wave 1 completed! Wave duration: 0:18.0");
            fx.tickAndAdvance(105);
            assertTrue(quickEntries.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.PROTECT_MAGIC.getIndex()));
            assertTrue(quickEntries.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.RIGOUR.getIndex()));
            assertTrue(sleeps.stream().anyMatch(ms -> ms > 0L));
        }
    }

    @Test
    public void testAutoBrewRestoreAndGearSwitchWorkWithHiddenInventoryAndManualLock() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        when(fx.client.getViewportXOffset()).thenReturn(0);
        when(fx.client.getViewportYOffset()).thenReturn(0);
        when(fx.client.getViewportWidth()).thenReturn(765);
        when(fx.client.getViewportHeight()).thenReturn(503);
        when(fx.client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);

        Widget sideMenu = mock(Widget.class);
        when(sideMenu.isHidden()).thenReturn(false);
        when(sideMenu.getBounds()).thenReturn(new Rectangle(548, 200, 217, 303));
        when(fx.client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_MENU)).thenReturn(sideMenu);

        Widget invContainer = mock(Widget.class);
        when(invContainer.isHidden()).thenReturn(true);
        when(fx.client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        setField(fx.plugin, "config", new FortisColosseumConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean fuzzConsumableThresholds()
            {
                return false;
            }
        });

        List<NewMenuEntry> quickEntries = new ArrayList<>();
        List<Rectangle> quickRects = new ArrayList<>();
        fx.plugin.getHumanizedPrayerDebounceGate().setClockForTest(fx.fakeClock::get);
        fx.plugin.getGearSwitcher().setClockForTest(fx.fakeClock::get);
        fx.plugin.getAssistDispatcher().setSynchronousTestModeForTest(true);
        fx.plugin.getAssistDispatcher().setCursorPosSupplierForTest(() -> new net.runelite.api.Point(620, 340));
        fx.plugin.getAssistDispatcher().setQuickMenuInvokerForTest((entry, rect) ->
        {
            quickEntries.add(entry);
            quickRects.add(rect);
        });

        ItemContainer inv = mock(ItemContainer.class);
        when(fx.client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1),
                new Item(ItemID._4DOSE2RESTORE, 1),
                new Item(ItemID.OSMUMTENS_FANG, 1),
                new Item(ItemID.SANGUINESTI_STAFF, 1)
        });
        stubItemDef(fx.client, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", new String[]{"Drink"});
        stubItemDef(fx.client, ItemID._4DOSE2RESTORE, "Super restore(4)", new String[]{"Drink"});
        stubItemDef(fx.client, ItemID.OSMUMTENS_FANG, "Osmumten's fang", new String[]{null, "Wield"});

        NPC berserker = mockNpc(7, NpcID.COLOSSEUM_WARBANDER_MELEE_MALE, "Berserker", 23, 38, true);
        NPC archer = mockNpc(8, NpcID.COLOSSEUM_WARBANDER_RANGED_FEMALE, "Archer", 25, 38, true);
        setNpcs(fx.wv, Arrays.asList(berserker, archer));

        // Tick 100 (wave start tick 0): HP=35 triggers Saradomin brew; manual Archer target triggers Fang switch;
        // Inventory tab is hidden so clicks must land inside clear 3D scene (x < 548)
        when(fx.client.getLocalPlayer().getInteracting()).thenReturn(archer);
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(35);
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(85);
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "<col=ef1020>Wave: 1</col>");
        fx.tickAndAdvance(100);

        assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID._4DOSEPOTIONOFSARADOMIN));
        assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID.OSMUMTENS_FANG));
        for (Rectangle rect : quickRects)
        {
            assertTrue("Hidden tab click must avoid side panel, got x=" + rect.x, rect.x < 548);
        }

        // Tick 101: equip cancelled player's interaction (null) -> manual lock keeps Archer (MELEE) instead of snapping to Berserker (MAGIC)
        quickEntries.clear();
        when(fx.client.getLocalPlayer().getInteracting()).thenReturn(null);
        fx.tickAndAdvance(101);
        assertFalse(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID.SANGUINESTI_STAFF));

        // Tick 103: HP recovered, Prayer=15 -> Super restore drinks (not suppressed by thrall cast)
        quickEntries.clear();
        when(fx.client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        fx.tickAndAdvance(103);
        assertTrue(quickEntries.stream().anyMatch(e -> e.getItemId() == ItemID._4DOSE2RESTORE));
    }

    @Test
    public void testWave12SolHereditTripleParryGrappleAndThrallSuppression() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        ItemContainer worn = fx.client.getItemContainer(InventoryID.WORN);
        Item[] wornItems = worn.getItems();
        wornItems[EquipmentInventorySlot.CAPE.getSlotIdx()] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.ABYSSAL_TENTACLE, 1);
        stubItemDef(fx.client, ItemID.ABYSSAL_TENTACLE, "Abyssal tentacle", new String[]{null, "Wield"});
        stubItemDef(fx.client, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", new String[]{null, "Wear"});

        NPC sol = mockNpc(99, NpcID.COLOSSEUM_SOL_P1, "Sol Heredit", 30, 32, true);
        when(sol.getHealthRatio()).thenReturn(65);
        when(sol.getHealthScale()).thenReturn(100);
        setNpcs(fx.wv, Collections.singletonList(sol));
        when(fx.client.getLocalPlayer().getLocalLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 31 * 128 + 64));

        // Enter Colosseum on tick 99 so insideColosseum=true before async animation events arrive
        fx.tickAndAdvance(99);

        // Sol jumps down -> Wave 12 active, thralls stay suppressed, Triple Parry toggles Melee on exact ticks
        fx.sendChat(ChatMessageType.GAMEMESSAGE, "Sol Heredit jumps down from his seat...");
        when(sol.getAnimation()).thenReturn(FortisColosseumConstants.ANIM_SOL_TRIPLE_PARRY);
        net.runelite.api.events.AnimationChanged animEvent = new net.runelite.api.events.AnimationChanged();
        animEvent.setActor(sol);
        fx.plugin.onAnimationChanged(animEvent);
        fx.tickAndAdvance(100);
        assertEquals(12, fx.plugin.getWaveSnapshot().getWaveNumber());
        assertTrue(fx.invokedEntries.isEmpty());
        assertTrue(fx.toggledPrayers.isEmpty());

        fx.tickAndAdvance(102);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggledPrayers);

        // Grapple shout -> auto-defend Cape on tick 104 (elapsed == 1)
        fx.invokedEntries.clear();
        fx.plugin.onOverheadTextChanged(new net.runelite.api.events.OverheadTextChanged(sol, "I'LL BREAK YOUR BACK!"));
        fx.tickAndAdvance(103);
        assertTrue(fx.invokedEntries.isEmpty());
        fx.tickAndAdvance(104);
        assertEquals(1, fx.invokedEntries.size());
        assertEquals(InterfaceID.Wornitems.SLOT1, fx.invokedEntries.get(0).getParam1());

        // Consumables still work on Wave 12
        fx.invokedEntries.clear();
        ItemContainer inv = fx.client.getItemContainer(InventoryID.INV);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID._4DOSE2RESTORE, 1)});
        stubItemDef(fx.client, ItemID._4DOSE2RESTORE, "Super restore(4)", new String[]{"Drink"});
        when(fx.client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        fx.tickAndAdvance(105);
        assertTrue(fx.invokedEntries.stream().anyMatch(e -> e.getItemId() == ItemID._4DOSE2RESTORE));

        // Blocking UI suppresses all Wave 12 assists
        fx.invokedEntries.clear();
        fx.toggledPrayers.clear();
        Widget chatLeft = visibleWidget();
        when(fx.client.getWidget(InterfaceID.ChatLeft.UNIVERSE)).thenReturn(chatLeft);
        fx.tickAndAdvance(106);
        assertTrue(fx.invokedEntries.isEmpty());
        assertTrue(fx.toggledPrayers.isEmpty());
    }

    @Test
    public void testWaveHandlerResolvesMultiTileNpcSwTemplateAndWorldLocation() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        NPC npc = mock(NPC.class);

        // Size 1: center == SW
        when(npc.getWorldLocation()).thenReturn(null);
        when(npc.getLocalLocation()).thenReturn(new LocalPoint(26 * 128 + 64, 41 * 128 + 64));
        assertEquals(FortisColosseumConstants.templatePoint(26, 41),
                FortisWaveHandler.resolveNpcSwTemplate(fx.client, fx.wv, npc, 1));

        // Size 2 (Jaguar/Bees): center between 2 tiles (26*128+128, 41*128+128) -> SW (26, 41)
        when(npc.getLocalLocation()).thenReturn(new LocalPoint(26 * 128 + 128, 41 * 128 + 128));
        assertEquals(FortisColosseumConstants.templatePoint(26, 41),
                FortisWaveHandler.resolveNpcSwTemplate(fx.client, fx.wv, npc, 2));

        // Size 3 (Manticore/Colossus/Minotaur): center tile (27, 42) -> SW (26, 41)
        when(npc.getLocalLocation()).thenReturn(new LocalPoint(27 * 128 + 64, 42 * 128 + 64));
        assertEquals(FortisColosseumConstants.templatePoint(26, 41),
                FortisWaveHandler.resolveNpcSwTemplate(fx.client, fx.wv, npc, 3));

        // Live getWorldLocation() path takes precedence over local center
        when(fx.wv.getSizeX()).thenReturn(104);
        when(fx.wv.getSizeY()).thenReturn(104);
        when(npc.getWorldLocation()).thenReturn(FortisColosseumConstants.templatePoint(24, 39));
        assertEquals(FortisColosseumConstants.templatePoint(24, 39),
                FortisWaveHandler.resolveNpcSwTemplate(fx.client, fx.wv, npc, 3));
    }

    @Test
    public void testWaveHandlerMultiTileManticoreTrackingAndVolatilityFootprint() throws Exception
    {
        TestFixture fx = createColosseumFixture();
        net.runelite.api.NPCComposition mantiComp = mock(net.runelite.api.NPCComposition.class);
        when(mantiComp.getSize()).thenReturn(3);

        NPC manti = mockNpc(12, NpcID.COLOSSEUM_MANTICORE, "Manticore", 27, 42, true);
        when(manti.getWorldLocation()).thenReturn(null);
        when(manti.getTransformedComposition()).thenReturn(mantiComp);
        setNpcs(fx.wv, Collections.singletonList(manti));

        FortisModifierState vol1 = new FortisModifierState(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0);
        FortisWaveHandler handler = fx.plugin.getWaveHandler();
        when(manti.getAnimation()).thenReturn(net.runelite.api.gameval.AnimationID.NPC_MANTICORE_01_DEATH);
        handler.onAnimationChanged(fx.client, manti, 100, vol1);
        FortisWaveHandler.WaveStateSnapshot snap = handler.onGameTick(fx.client, 100, new FortisColosseumConfig() {}, vol1);

        assertEquals(1, snap.getTrackedNpcs().size());
        assertEquals(FortisColosseumConstants.templatePoint(26, 41), snap.getTrackedNpcs().get(0).getSwTemplate());

        // Volatility 1 on 3x3 SW (26, 41) spans [25..29, 40..44] (25 tiles)
        assertEquals(25, snap.getVolatilityDangerTiles().size());
        assertTrue(snap.getVolatilityDangerTiles().contains(FortisColosseumConstants.templatePoint(25, 40)));
        assertTrue(snap.getVolatilityDangerTiles().contains(FortisColosseumConstants.templatePoint(29, 44)));
        assertFalse(snap.getVolatilityDangerTiles().contains(FortisColosseumConstants.templatePoint(30, 44)));
    }

    private static void stubItemDef(Client client, int itemId, String name, String[] actions)
    {
        ItemComposition comp = mock(ItemComposition.class);
        when(comp.getName()).thenReturn(name);
        when(comp.getNote()).thenReturn(-1);
        when(comp.getInventoryActions()).thenReturn(actions);
        when(client.getItemDefinition(itemId)).thenReturn(comp);
    }

    private static Widget visibleWidget()
    {
        Widget w = mock(Widget.class);
        when(w.isHidden()).thenReturn(false);
        return w;
    }

    private static NPC mockNpc(int index, int id, String name, int rx, int ry, boolean los)
    {
        NPC npc = mock(NPC.class);
        when(npc.getIndex()).thenReturn(index);
        when(npc.getId()).thenReturn(id);
        when(npc.getName()).thenReturn(name);
        when(npc.isDead()).thenReturn(false);
        when(npc.getLocalLocation()).thenReturn(new LocalPoint(rx * 128 + 64, ry * 128 + 64));
        WorldArea area = mock(WorldArea.class);
        when(area.distanceTo(any(WorldArea.class))).thenReturn(5);
        when(area.hasLineOfSightTo(any(WorldView.class), any(WorldArea.class))).thenReturn(los);
        when(npc.getWorldArea()).thenReturn(area);
        return npc;
    }

    private static void setNpcs(WorldView wv, List<NPC> npcs)
    {
        doReturn(new MockIndexedCollection<>(npcs)).when(wv).npcs();
    }

    private static TestFixture createColosseumFixture() throws Exception
    {
        FortisColosseumPlugin plugin = new FortisColosseumPlugin();
        Client client = mock(Client.class);
        WorldView wv = mock(WorldView.class);
        Player local = mock(Player.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(100);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getBaseX()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_X);
        when(wv.getBaseY()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_Y);
        when(wv.getPlane()).thenReturn(0);

        when(local.isDead()).thenReturn(false);
        when(local.getLocalLocation()).thenReturn(new LocalPoint(23 * 128 + 64, 43 * 128 + 64));
        when(local.getWorldArea()).thenReturn(new WorldArea(1815, 3115, 1, 1, 0));
        when(local.getIdlePoseAnimation()).thenReturn(808);
        when(local.getPoseAnimation()).thenReturn(808);

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.DEFENCE)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.DEFENCE)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getCanvasWidth()).thenReturn(765);
        when(client.getCanvasHeight()).thenReturn(503);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN)).thenReturn(0);

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.BOOK_OF_THE_DEAD, 1),
                new Item(ItemID.SANGUINESTI_STAFF, 1)
        });
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[14];
        for (int i = 0; i < wornItems.length; i++) wornItems[i] = new Item(-1, 0);
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        ItemComposition bookComp = mock(ItemComposition.class);
        when(bookComp.getName()).thenReturn("Book of the dead");
        when(bookComp.getNote()).thenReturn(-1);
        when(client.getItemDefinition(ItemID.BOOK_OF_THE_DEAD)).thenReturn(bookComp);

        ItemComposition sangComp = mock(ItemComposition.class);
        when(sangComp.getName()).thenReturn("Sanguinesti staff");
        when(sangComp.getNote()).thenReturn(-1);
        when(sangComp.getInventoryActions()).thenReturn(new String[]{null, "Wield"});
        when(client.getItemDefinition(ItemID.SANGUINESTI_STAFF)).thenReturn(sangComp);

        ItemComposition bowfaComp = mock(ItemComposition.class);
        when(bowfaComp.getName()).thenReturn("Bow of faerdhinen (c)");
        when(client.getItemDefinition(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS)).thenReturn(bowfaComp);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyGfx).when(wv).getGraphicsObjects();
        setNpcs(wv, Collections.emptyList());

        setField(plugin, "client", client);
        setField(plugin, "config", new FortisColosseumConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        });
        plugin.setThrallRuneCheckerForTest(t -> true);

        AtomicLong fakeClock = new AtomicLong(1_000L);
        List<Rs2PrayerEnum> toggledPrayers = new ArrayList<>();
        plugin.getPrayerDebouncer().setClockForTest(fakeClock::get);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggledPrayers::add);

        List<NewMenuEntry> invokedEntries = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, rect) -> invokedEntries.add(entry));

        return new TestFixture(plugin, client, wv, fakeClock, toggledPrayers, invokedEntries);
    }

    private static final class TestFixture
    {
        final FortisColosseumPlugin plugin;
        final Client client;
        final WorldView wv;
        final AtomicLong fakeClock;
        final List<Rs2PrayerEnum> toggledPrayers;
        final List<NewMenuEntry> invokedEntries;

        TestFixture(
                FortisColosseumPlugin plugin,
                Client client,
                WorldView wv,
                AtomicLong fakeClock,
                List<Rs2PrayerEnum> toggledPrayers,
                List<NewMenuEntry> invokedEntries)
        {
            this.plugin = plugin;
            this.client = client;
            this.wv = wv;
            this.fakeClock = fakeClock;
            this.toggledPrayers = toggledPrayers;
            this.invokedEntries = invokedEntries;
        }

        void tickAndAdvance(int tickCount)
        {
            when(client.getTickCount()).thenReturn(tickCount);
            fakeClock.addAndGet(1_000L);
            plugin.onGameTick(new GameTick());
        }

        void sendChat(ChatMessageType type, String message)
        {
            ChatMessage event = new ChatMessage(null, type, "", message, "", 0);
            plugin.onChatMessage(event);
        }
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static final class MockIndexedCollection<T> implements net.runelite.api.IndexedObjectSet<T>
    {
        private final List<T> items;

        MockIndexedCollection(List<T> items)
        {
            this.items = items;
        }

        @Override
        public T byIndex(int index)
        {
            return null;
        }

        @Override
        public java.util.Iterator<T> iterator()
        {
            return items.iterator();
        }
    }
}
