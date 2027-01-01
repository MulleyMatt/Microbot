package net.runelite.client.plugins.microbot.madangel;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelFlashOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelHudOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelSceneOverlay;
import net.runelite.client.plugins.microbot.madangel.overlays.MadAngelWidgetOverlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MadAngelPluginLifecycleTest
{
    @Test
    public void testStartUpAndShutDownDeferWidgetAndClientWorkToClientThread() throws Exception
    {
        MadAngelPlugin plugin = new MadAngelPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        MadAngelBankInterface bankInterface = mock(MadAngelBankInterface.class);
        MadAngelGrandExchangeInterface geInterface = mock(MadAngelGrandExchangeInterface.class);
        MadAngelSupplyCalculator supplyCalculator = mock(MadAngelSupplyCalculator.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);
        when(client.getGameState()).thenReturn(GameState.STARTING);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", new MadAngelConfig() {});
        setField(plugin, "supplyCalculator", supplyCalculator);
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(MadAngelHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(MadAngelSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(MadAngelPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(MadAngelWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(MadAngelFlashOverlay.class));

        // startUp() must NOT invoke bank/GE init synchronously on EDT
        plugin.startUp();
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(bankInterface).init();
        verify(geInterface).init();

        // Seed state to verify shutDown() clears it inside invokeLater
        setField(plugin, "totalTicks", 42);
        plugin.shutDown();
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();
        verify(client, never()).clearHintArrow();

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getAllValues().get(1).run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
        verify(client).clearHintArrow();
        assertTrue(plugin.getTotalTicks() == 0);
    }

    @Test
    public void testBankInterfaceDirectInitRepeatedInitAndDestroy()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        BankSearch bankSearch = mock(BankSearch.class);
        MadAngelSupplyCalculator supplyCalc = mock(MadAngelSupplyCalculator.class);
        ItemManager itemManager = mock(ItemManager.class);
        MadAngelConfig config = new MadAngelConfig() {};

        Widget universe = mock(Widget.class);
        Widget bgChild = mock(Widget.class);
        Widget iconChild = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(universe);
        when(universe.isHidden()).thenReturn(false);
        when(universe.createChild(-1, WidgetType.GRAPHIC)).thenReturn(bgChild, iconChild, bgChild, iconChild);
        when(itemManager.canonicalize(anyInt())).thenAnswer(inv -> inv.getArgument(0));
        when(supplyCalc.getMissingBankItemIds()).thenReturn(Collections.singleton(MadAngelIds.ITEM_ZOMBIE_AXE));

        MadAngelBankInterface bankInterface = new MadAngelBankInterface(
                client, clientThread, bankSearch, supplyCalc, config, itemManager);

        assertTrue(bankInterface.isBankOpen());
        bankInterface.init();
        bankInterface.init(); // Repeated init must clean up previous children safely
        verify(universe, times(4)).createChild(-1, WidgetType.GRAPHIC);

        bankInterface.activateFilter();
        assertTrue(bankInterface.isActive());
        assertTrue(bankInterface.shouldShowItem(MadAngelIds.ITEM_ZOMBIE_AXE));

        bankInterface.destroy();
        assertFalse(bankInterface.isActive());
    }

    @Test
    public void testGrandExchangeInterfaceDirectInitRepeatedInitAndDestroy()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        MadAngelSupplyCalculator supplyCalc = mock(MadAngelSupplyCalculator.class);
        ItemManager itemManager = mock(ItemManager.class);
        MadAngelConfig config = new MadAngelConfig() {};

        Player localPlayer = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(localPlayer);
        when(localPlayer.getWorldLocation()).thenReturn(new WorldPoint(3164, 3489, 0));

        Widget mesLayer = mock(Widget.class);
        Widget bgChild = mock(Widget.class);
        Widget iconChild = mock(Widget.class);
        when(client.getWidget(InterfaceID.Chatbox.MES_LAYER)).thenReturn(mesLayer);
        when(mesLayer.isHidden()).thenReturn(false);
        when(mesLayer.createChild(-1, WidgetType.GRAPHIC)).thenReturn(bgChild, iconChild, bgChild, iconChild);

        MadAngelGrandExchangeInterface geInterface = new MadAngelGrandExchangeInterface(
                client, clientThread, supplyCalc, config, itemManager);

        assertTrue(geInterface.isAtGrandExchange());
        geInterface.init();
        geInterface.init(); // Repeated init cleans up safely and resets active state
        verify(mesLayer, times(4)).createChild(-1, WidgetType.GRAPHIC);
        assertFalse(geInterface.isActive());

        geInterface.destroy();
        assertFalse(geInterface.isActive());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
