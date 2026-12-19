package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SoundEffectID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.ActiveGeOfferContext;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.PromptKind;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Button;
import java.awt.event.KeyEvent;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class GeFlipHelperPluginTest
{
    @Test
    public void testLifecycleDefersClientCallsToClientThread()
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        ClientThread clientThread = mock(ClientThread.class);
        GeFlipHelperConfig config = mock(GeFlipHelperConfig.class);
        when(config.rememberTrackedFlips()).thenReturn(true);
        GeFlipHelperGrandExchangeInterface geInterface = mock(GeFlipHelperGrandExchangeInterface.class);
        when(geInterface.isAtGrandExchange()).thenReturn(true);
        GeFlipChatboxQuickFill quickFill = mock(GeFlipChatboxQuickFill.class);
        GeFlipTracker tracker = mock(GeFlipTracker.class);

        GeFlipHelperPlugin plugin = new GeFlipHelperPlugin();
        plugin.setDependenciesForTest(client, clientThread, config, geInterface, quickFill, tracker);

        // startUp() must NOT call geInterface.init() synchronously on Swing EDT
        plugin.startUp();
        verify(geInterface, never()).init();
        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(geInterface).init();

        // shutDown() must NOT call destroy() or clearHintArrow() synchronously on Swing EDT
        ClientThread shutClientThread = mock(ClientThread.class);
        plugin.setDependenciesForTest(client, shutClientThread, config, geInterface, quickFill, tracker);
        plugin.shutDown();
        verify(geInterface, never()).destroy();
        verify(quickFill, never()).destroy();
        verify(client, never()).clearHintArrow();

        ArgumentCaptor<Runnable> shutCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(shutClientThread).invokeLater(shutCaptor.capture());
        shutCaptor.getValue().run();
        verify(geInterface).destroy();
        verify(quickFill).destroy();
        verify(client).clearHintArrow();
    }

    @Test
    public void testChatboxQuickFillWritesInputOnlyInNumericMode()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        GeFlipHelperConfig config = mock(GeFlipHelperConfig.class);
        when(config.enableChatboxQuickFill()).thenReturn(true);
        when(config.quickFillHotkey()).thenReturn(new Keybind(KeyEvent.VK_E, 0));

        Widget inputWidget = mock(Widget.class);
        when(client.getWidget(InterfaceID.Chatbox.MES_TEXT2)).thenReturn(inputWidget);
        when(inputWidget.isHidden()).thenReturn(false);

        GeFlipChatboxQuickFill quickFill = new GeFlipChatboxQuickFill(client, clientThread, config);

        // Wrong MESLAYERMODE -> refuses to write
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(14);
        assertFalse(quickFill.applyQuickFill(1497));
        verify(client, never()).setVarcStrValue(VarClientID.MESLAYERINPUT, "1497");

        // Numeric input mode (7) -> writes value + trailing asterisk and plays sound
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(GeFlipChatboxQuickFill.NUMERIC_INPUT_MODE);
        assertTrue(quickFill.applyQuickFill(1497));
        verify(client).setVarcStrValue(VarClientID.MESLAYERINPUT, "1497");
        verify(inputWidget).setText("1497*");
        verify(client).playSoundEffect(SoundEffectID.UI_BOOP);
    }

    @Test
    public void testQuickFillHotkeyConsumesKeyOnlyWhenReady()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        GeFlipHelperConfig config = mock(GeFlipHelperConfig.class);
        when(config.enableChatboxQuickFill()).thenReturn(true);
        when(config.quickFillHotkey()).thenReturn(new Keybind(KeyEvent.VK_E, 0));

        GeFlipChatboxQuickFill quickFill = new GeFlipChatboxQuickFill(client, clientThread, config);
        Button dummySource = new Button();

        // Not ready -> key passes through untouched
        KeyEvent notReadyPress = createKeyEvent(dummySource, KeyEvent.KEY_PRESSED, KeyEvent.VK_E, 'e');
        quickFill.handleKeyPressed(notReadyPress);
        assertFalse(notReadyPress.isConsumed());

        // Ready -> consumes both keyPressed and paired keyTyped, and dispatches onto ClientThread
        quickFill.setCachedContext(ActiveGeOfferContext.builder()
                .atGrandExchange(true)
                .geOpen(true)
                .offerSetupOpen(true)
                .promptKind(PromptKind.PRICE)
                .promptTargetValue(2047)
                .quickFillReady(true)
                .build());

        KeyEvent readyPress = createKeyEvent(dummySource, KeyEvent.KEY_PRESSED, KeyEvent.VK_E, 'e');
        quickFill.handleKeyPressed(readyPress);
        assertTrue(readyPress.isConsumed());

        KeyEvent pairedTyped = createKeyEvent(dummySource, KeyEvent.KEY_TYPED, KeyEvent.VK_UNDEFINED, 'e');
        quickFill.handleKeyTyped(pairedTyped);
        assertTrue(pairedTyped.isConsumed());

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(captor.capture());
    }

    private static KeyEvent createKeyEvent(Button source, int id, int keyCode, char keyChar)
    {
        return new KeyEvent(source, id, System.currentTimeMillis(), 0, keyCode, keyChar)
        {
            @Override
            public int getExtendedKeyCode()
            {
                return keyCode;
            }
        };
    }

    @Test
    public void testQuickFillRecreatesWidgetAfterCs2ClearsDynamicChildren()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        GeFlipHelperConfig config = mock(GeFlipHelperConfig.class);
        when(config.enableChatboxQuickFill()).thenReturn(true);
        when(config.quickFillHotkey()).thenReturn(new Keybind(KeyEvent.VK_E, 0));

        Widget mesLayer = mock(Widget.class);
        Widget firstPrompt = mock(Widget.class);
        Widget secondPrompt = mock(Widget.class);
        when(client.getWidget(InterfaceID.Chatbox.MES_LAYER)).thenReturn(mesLayer);
        when(mesLayer.isHidden()).thenReturn(false);
        when(mesLayer.createChild(-1, net.runelite.api.widgets.WidgetType.TEXT)).thenReturn(firstPrompt, secondPrompt);

        // Call 1 skips getDynamicChildren() because promptWidget == null.
        // Call 2 sees firstPrompt still attached; Call 3 sees CS2 cleared dynamic children.
        when(mesLayer.getDynamicChildren()).thenReturn(
                new Widget[]{firstPrompt},
                new Widget[0]
        );

        ActiveGeOfferContext readyCtx = ActiveGeOfferContext.builder()
                .atGrandExchange(true)
                .geOpen(true)
                .offerSetupOpen(true)
                .promptKind(PromptKind.PRICE)
                .promptTargetValue(1497)
                .promptTargetLabel("Click or [E] to fill buy price: 1,497 gp")
                .quickFillReady(true)
                .build();

        GeFlipChatboxQuickFill quickFill = new GeFlipChatboxQuickFill(client, clientThread, config);

        // Call 1: creates firstPrompt
        quickFill.updateWidget(readyCtx);
        // Call 2: firstPrompt still attached -> reused
        quickFill.updateWidget(readyCtx);
        // Call 3: CS2 cleared dynamic children -> recreates secondPrompt
        quickFill.updateWidget(readyCtx);

        verify(mesLayer, org.mockito.Mockito.times(2)).createChild(-1, net.runelite.api.widgets.WidgetType.TEXT);
        verify(secondPrompt).setHidden(false);
    }
}
