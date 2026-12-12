package net.runelite.client.plugins.microbot.toa;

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
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.toa.overlays.ToaFlashOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaHudOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaSceneOverlay;
import net.runelite.client.plugins.microbot.toa.overlays.ToaWidgetOverlay;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ToaPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTag()
    {
        PluginDescriptor descriptor = ToaPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());
    }

    @Test
    public void testLifecycleDefersBankGeAndHintArrowToClientThread() throws Exception
    {
        ToaPlugin plugin = new ToaPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        ToaBankInterface bankInterface = mock(ToaBankInterface.class);
        ToaGrandExchangeInterface geInterface = mock(ToaGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        wirePlugin(plugin, client, clientThread, overlayManager, new ToaConfig() {}, bankInterface, geInterface);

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
    public void testShiftClickWalkHereSwapOverBossNpc()
    {
        Menu root = mock(Menu.class);
        NPC boss = mock(NPC.class);
        MenuEntry walk = mock(MenuEntry.class);
        when(walk.getType()).thenReturn(MenuAction.WALK);
        MenuEntry attack = mock(MenuEntry.class);
        when(attack.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attack.getOption()).thenReturn("Attack");
        when(attack.getNpc()).thenReturn(boss);

        MenuEntry[] entries = new MenuEntry[]{walk, attack};
        when(root.getMenuEntries()).thenReturn(entries);

        assertTrue(ToaPlugin.applyShiftWalkHereSwap(root));
        assertSame(walk, entries[entries.length - 1]);
        assertSame(attack, entries[0]);
        verify(root).setMenuEntries(entries);
    }

    @Test
    public void testApmekenAndKephriPriorityMenuSwaps()
    {
        // Apmeken: Shaman promoted over Thrall
        Menu rootApmeken = mock(Menu.class);
        NPC thrall = mock(NPC.class);
        when(thrall.getId()).thenReturn(NpcID.TOA_PATH_APMEKEN_BABOON_THRALL);
        NPC shaman = mock(NPC.class);
        when(shaman.getId()).thenReturn(NpcID.TOA_PATH_APMEKEN_BABOON_SHAMAN);

        MenuEntry atkShaman = mock(MenuEntry.class);
        when(atkShaman.getOption()).thenReturn("Attack");
        when(atkShaman.getNpc()).thenReturn(shaman);
        MenuEntry atkThrall = mock(MenuEntry.class);
        when(atkThrall.getOption()).thenReturn("Attack");
        when(atkThrall.getNpc()).thenReturn(thrall);

        MenuEntry[] apEntries = new MenuEntry[]{atkShaman, atkThrall};
        when(rootApmeken.getMenuEntries()).thenReturn(apEntries);
        assertTrue(ToaPlugin.applyRoomPrioritySwap(rootApmeken, ToaRoom.APMEKEN));
        assertSame(atkShaman, apEntries[apEntries.length - 1]);

        // Kephri: Swarm promoted over Kephri
        Menu rootKephri = mock(Menu.class);
        NPC kephri = mock(NPC.class);
        when(kephri.getId()).thenReturn(NpcID.TOA_KEPHRI_BOSS_WEAK);
        NPC swarm = mock(NPC.class);
        when(swarm.getId()).thenReturn(NpcID.TOA_KEPHRI_SHIELD_SCARAB);

        MenuEntry atkSwarm = mock(MenuEntry.class);
        when(atkSwarm.getOption()).thenReturn("Attack");
        when(atkSwarm.getNpc()).thenReturn(swarm);
        MenuEntry atkKephri = mock(MenuEntry.class);
        when(atkKephri.getOption()).thenReturn("Attack");
        when(atkKephri.getNpc()).thenReturn(kephri);

        MenuEntry[] kEntries = new MenuEntry[]{atkSwarm, atkKephri};
        when(rootKephri.getMenuEntries()).thenReturn(kEntries);
        assertTrue(ToaPlugin.applyRoomPrioritySwap(rootKephri, ToaRoom.KEPHRI));
        assertSame(atkSwarm, kEntries[kEntries.length - 1]);
    }

    @Test
    public void testWardensDivineProjectileResetsDebouncerAndReEnablesPrayer() throws Exception
    {
        ToaPlugin plugin = new ToaPlugin();
        Client client = mock(Client.class);
        WorldView wv = mock(WorldView.class);
        Player local = mock(Player.class);

        // Region 15184 => Wardens P1/P2 (regionX = 59, regionY = 80 -> x = 59*64 + 32 = 3808, y = 80*64 + 32 = 5152)
        int baseX = (15184 >> 8) * 64;
        int baseY = (15184 & 0xFF) * 64;

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(50);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getBaseX()).thenReturn(baseX);
        when(wv.getBaseY()).thenReturn(baseY);
        when(wv.getPlane()).thenReturn(0);

        when(local.isDead()).thenReturn(false);
        when(local.getLocalLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 32 * 128 + 64));

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);

        ItemContainer equip = mock(ItemContainer.class);
        Item bowfa = mock(Item.class);
        when(bowfa.getId()).thenReturn(ItemID.BOW_OF_FAERDHINEN);
        when(equip.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx())).thenReturn(bowfa);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(equip);
        ItemComposition bowComp = mock(ItemComposition.class);
        when(bowComp.getName()).thenReturn("Bow of faerdhinen");
        when(client.getItemDefinition(ItemID.BOW_OF_FAERDHINEN)).thenReturn(bowComp);

        wirePlugin(plugin, client, mock(ClientThread.class), mock(OverlayManager.class),
                new ToaConfig() {}, mock(ToaBankInterface.class), mock(ToaGrandExchangeInterface.class));

        List<Rs2PrayerEnum> toggled = new ArrayList<>();
        plugin.getPrayerDebouncer().setToggleActionForTest(toggled::add);
        plugin.getPrayerDebouncer().setClockForTest(() -> 10_000L);
        plugin.offensivePrayerSelector = style -> Rs2PrayerEnum.RIGOUR;

        // Tick 50 enters WARDENS_P1_P2
        plugin.onGameTick(new GameTick());
        assertEquals(ToaRoom.WARDENS_P1_P2, plugin.getActiveRoom());

        // Spawn Elidinis Warden P2 Mage
        NPC warden = mock(NPC.class);
        when(warden.getId()).thenReturn(NpcID.TOA_WARDEN_ELIDINIS_PHASE2_MAGE);
        when(warden.isDead()).thenReturn(false);
        plugin.onNpcSpawned(new NpcSpawned(warden));

        // Simulate Divine Magic projectile right after same-tick Protect Magic toggle (which normally triggers 650ms cooldown)
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(false);
        Projectile divineMage = mock(Projectile.class);
        when(divineMage.getId()).thenReturn(SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL);
        when(divineMage.getRemainingCycles()).thenReturn(90);

        ProjectileMoved ev1 = new ProjectileMoved();
        ev1.setProjectile(divineMage);
        plugin.onProjectileMoved(ev1);
        assertTrue(toggled.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        // Simulate Warden dropping prayer 100ms later and firing another Divine Magic projectile on same tick
        toggled.clear();
        Projectile divineMage2 = mock(Projectile.class);
        when(divineMage2.getId()).thenReturn(SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL);
        when(divineMage2.getRemainingCycles()).thenReturn(90);
        ProjectileMoved ev2 = new ProjectileMoved();
        ev2.setProjectile(divineMage2);
        plugin.onProjectileMoved(ev2);

        assertTrue("Divine projectile must force-reset debouncer and re-enable Protect Magic immediately",
                toggled.contains(Rs2PrayerEnum.PROTECT_MAGIC));
    }

    private static void wirePlugin(
            ToaPlugin plugin,
            Client client,
            ClientThread clientThread,
            OverlayManager overlayManager,
            ToaConfig config,
            ToaBankInterface bankInterface,
            ToaGrandExchangeInterface geInterface) throws Exception
    {
        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", config);
        setField(plugin, "supplyCalculator", mock(ToaSupplyCalculator.class));
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(ToaHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(ToaSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(ToaPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(ToaWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(ToaFlashOverlay.class));
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
