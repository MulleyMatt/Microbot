package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.State;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class BossRecorderPluginLifecycleTest
{
    @Test
    public void testPluginDescriptorHasUserTagAndDisabledByDefault()
    {
        PluginDescriptor descriptor = BossRecorderPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());
    }

    @Test
    public void testStartUpAndShutDownDeferClientAccessAndManageListeners() throws Exception
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        DrawManager drawManager = mock(DrawManager.class);
        MouseManager mouseManager = mock(MouseManager.class);
        KeyManager keyManager = mock(KeyManager.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        ChatMessageManager chatMessageManager = mock(ChatMessageManager.class);
        BossRecorderStatusOverlay statusOverlay = mock(BossRecorderStatusOverlay.class);
        BossRecorderConfig config = new BossRecorderConfig()
        {
            @Override
            public String ffmpegPath()
            {
                return "";
            }
        };

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getCanvasWidth()).thenReturn(1280);
        when(client.getCanvasHeight()).thenReturn(720);

        BossRecorderPlugin plugin = new BossRecorderPlugin();
        inject(plugin, "client", client);
        inject(plugin, "clientThread", clientThread);
        inject(plugin, "drawManager", drawManager);
        inject(plugin, "mouseManager", mouseManager);
        inject(plugin, "keyManager", keyManager);
        inject(plugin, "overlayManager", overlayManager);
        inject(plugin, "chatMessageManager", chatMessageManager);
        inject(plugin, "config", config);
        inject(plugin, "statusOverlay", statusOverlay);

        // startUp() must NOT touch Client synchronously; it must register all managers
        plugin.startUp();
        verifyNoInteractions(client);
        verify(overlayManager).add(statusOverlay);
        verify(mouseManager).registerMouseListener(any(MouseAdapter.class));
        verify(keyManager).registerKeyListener(any(HotkeyListener.class));
        verify(drawManager).registerEveryFrameListener(any(Runnable.class));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(captor.capture());
        captor.getValue().run();
        verify(client).getGameState();
        verify(client).getCanvasWidth();
        verify(client).getCanvasHeight();

        // Simulate active manual recording state before shutDown()
        plugin.getStateMachine().toggleManualRecording(
            1_000L,
            "Vardorvis",
            new BossFightStateMachine.ConfigSnapshot(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS, 4, 5, 15, 4));
        assertEquals(State.RECORDING, plugin.getStateMachine().getState());

        // shutDown() must unregister managers immediately and defer stateMachine shutdown to clientThread
        plugin.shutDown();
        verify(drawManager).unregisterEveryFrameListener(any(Runnable.class));
        verify(keyManager).unregisterKeyListener(any(HotkeyListener.class));
        verify(mouseManager).unregisterMouseListener(any(MouseAdapter.class));
        verify(overlayManager).remove(statusOverlay);
        assertFalse(plugin.isCaptureActive());
        assertEquals(State.IDLE, plugin.getStatusSnapshot().getState());

        // State machine has NOT yet been reset synchronously before deferred runnable executes
        assertEquals(State.RECORDING, plugin.getStateMachine().getState());
        verify(client, never()).clearHintArrow();

        verify(clientThread, times(2)).invokeLater(captor.capture());
        captor.getValue().run();
        assertEquals(State.IDLE, plugin.getStateMachine().getState());
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
