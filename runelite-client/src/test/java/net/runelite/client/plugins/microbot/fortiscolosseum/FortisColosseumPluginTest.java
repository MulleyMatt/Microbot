package net.runelite.client.plugins.microbot.fortiscolosseum;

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
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisFlashOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisHudOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisSceneOverlay;
import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisWidgetOverlay;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(85);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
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
