package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.Client;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.cox.overlays.CoxFlashOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxHudOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxSceneOverlay;
import net.runelite.client.plugins.microbot.cox.overlays.CoxWidgetOverlay;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CoxPluginAndHumanizerTest
{
    @Test
    public void testPluginDescriptorIncludesUserTag()
    {
        PluginDescriptor descriptor = CoxPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());
    }

    @Test
    public void testLifecycleDefersBankGeAndHintArrowToClientThread() throws Exception
    {
        CoxPlugin plugin = new CoxPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        CoxBankInterface bankInterface = mock(CoxBankInterface.class);
        CoxGrandExchangeInterface geInterface = mock(CoxGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        wirePlugin(plugin, client, clientThread, overlayManager, new CoxConfig() {}, bankInterface, geInterface);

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
    public void testHumanizerOffParityAndNonRepeatingScatter()
    {
        CoxHumanizer humanizer = new CoxHumanizer(new Random(42L), () -> 1_000_000L);
        assertEquals(0, humanizer.sampleOverheadPrayerDelayMs(HelperHumanizationProfile.OFF, false));
        assertEquals(0, humanizer.sampleGearItemStaggerMs(HelperHumanizationProfile.OFF, 0));
        assertEquals(60, humanizer.getEffectiveEatHpPercent(60, HelperHumanizationProfile.OFF, true));
        assertEquals(25, humanizer.getEffectivePrayerPoints(25, HelperHumanizationProfile.OFF, true));

        Rectangle bounds = new Rectangle(580, 240, 32, 32);
        Set<Point> uniquePoints = new HashSet<>();
        Point prev = null;
        for (int i = 0; i < 12; i++)
        {
            Point pt = humanizer.sampleScatteredClickPoint(bounds, "gear:0", prev, HelperHumanizationProfile.BALANCED);
            assertNotNull(pt);
            assertNotEquals(prev, pt);
            uniquePoints.add(pt);
            prev = pt;
        }
        assertTrue(uniquePoints.size() >= 6);
    }

    @Test
    public void testHumanizedInputSynchronousDispatchAndCancellation()
    {
        CoxHumanizedInput input = new CoxHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setSleeperForTest(ms -> {});
        List<NewMenuEntry> dispatched = new ArrayList<>();
        input.setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));

        CoxHumanizer humanizer = new CoxHumanizer(new Random(7L), () -> 500_000L);
        List<CoxGearSwitcher.EquipAction> actions = List.of(
                new CoxGearSwitcher.EquipAction(0, 22978, "Dragon hunter lance", "Wield", 3),
                new CoxGearSwitcher.EquipAction(1, 22322, "Avernic defender", "Wield", 3)
        );
        input.scheduleGearSwitch(null, humanizer, HelperHumanizationProfile.BALANCED, true, actions, () -> true);
        assertEquals(2, dispatched.size());

        dispatched.clear();
        AtomicInteger executed = new AtomicInteger(0);
        input.schedulePrayerTask(true, 10, () -> false, executed::incrementAndGet);
        assertEquals(0, executed.get());
        input.shutdown();
    }

    @Test
    public void testShiftWalkHereAndVasaCrystalSwap()
    {
        Menu root = mock(Menu.class);
        NPC vasa = mock(NPC.class);
        when(vasa.getId()).thenReturn(CoxConstants.NPC_VASA_WALKING);
        NPC crystal = mock(NPC.class);
        when(crystal.getId()).thenReturn(NpcID.RAIDS_VASANISTIRIO_CRYSTAL);

        MenuEntry walk = mock(MenuEntry.class);
        when(walk.getType()).thenReturn(MenuAction.WALK);
        MenuEntry attackCrystal = mock(MenuEntry.class);
        when(attackCrystal.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackCrystal.getOption()).thenReturn("Attack");
        when(attackCrystal.getNpc()).thenReturn(crystal);
        MenuEntry attackVasa = mock(MenuEntry.class);
        when(attackVasa.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackVasa.getOption()).thenReturn("Attack");
        when(attackVasa.getNpc()).thenReturn(vasa);

        MenuEntry[] entries = new MenuEntry[]{walk, attackCrystal, attackVasa};
        when(root.getMenuEntries()).thenReturn(entries);

        assertTrue(CoxPlugin.promoteNpcAttack(root, CoxConstants.NPC_VASA_CRYSTAL));
        assertSame(attackCrystal, entries[entries.length - 1]);

        assertTrue(CoxPlugin.applyShiftWalkHereSwap(root));
        assertSame(walk, entries[entries.length - 1]);
    }

    @Test
    public void testThrallCastGateAndResolution()
    {
        assertTrue(CoxPlugin.shouldAttemptThrallCast(
                false, Rs2Spellbook.ARCEUUS.getValue(), true, 10, 5));
        assertFalse(CoxPlugin.shouldAttemptThrallCast(
                true, Rs2Spellbook.ARCEUUS.getValue(), true, 10, 5));
        assertFalse(CoxPlugin.shouldAttemptThrallCast(
                false, Rs2Spellbook.MODERN.getValue(), true, 10, 5));

        Rs2Thrall thrall = CoxPlugin.resolveBestThrall(ThrallType.RANGED, 99, 70, t -> true);
        assertEquals(Rs2Thrall.GREATER_SKELETON, thrall);
        assertTrue(CoxPlugin.thrallToComponentId(thrall) > 0);
    }

    private static void wirePlugin(
            CoxPlugin plugin,
            Client client,
            ClientThread clientThread,
            OverlayManager overlayManager,
            CoxConfig config,
            CoxBankInterface bankInterface,
            CoxGrandExchangeInterface geInterface) throws Exception
    {
        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", config);
        setField(plugin, "supplyCalculator", new CoxSupplyCalculator(client, config));
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(CoxHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(CoxSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(CoxPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(CoxWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(CoxFlashOverlay.class));
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
