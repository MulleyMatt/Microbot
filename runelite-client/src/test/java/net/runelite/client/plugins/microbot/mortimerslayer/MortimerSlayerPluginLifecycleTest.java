package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerActiveTaskHudOverlay;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerChoiceHudOverlay;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerChoiceWidgetOverlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class MortimerSlayerPluginLifecycleTest
{
    @Test
    public void testPluginDescriptorTagsAndDefaultDisabled()
    {
        PluginDescriptor descriptor = MortimerSlayerPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertFalse("MortimerSlayerPlugin must be disabled by default", descriptor.enabledByDefault());
        assertTrue("MortimerSlayerPlugin must include 'user' tag",
                Arrays.asList(descriptor.tags()).contains("user"));
    }

    @Test
    public void testStartUpAndShutDownDeferClientCallsToClientThread() throws Exception
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        MortimerSlayerConfig config = mock(MortimerSlayerConfig.class);
        when(config.showSidebarPanel()).thenReturn(false);

        MortimerChoiceWidgetOverlay choiceWidgetOverlay = mock(MortimerChoiceWidgetOverlay.class);
        MortimerChoiceHudOverlay choiceHudOverlay = mock(MortimerChoiceHudOverlay.class);
        MortimerActiveTaskHudOverlay activeTaskHudOverlay = mock(MortimerActiveTaskHudOverlay.class);

        MortimerSlayerPlugin plugin = new MortimerSlayerPlugin();
        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "overlayManager", overlayManager);
        injectField(plugin, "config", config);
        injectField(plugin, "choiceWidgetOverlay", choiceWidgetOverlay);
        injectField(plugin, "choiceHudOverlay", choiceHudOverlay);
        injectField(plugin, "activeTaskHudOverlay", activeTaskHudOverlay);

        // startUp() registers all 3 overlays and makes ZERO synchronous client.* calls
        plugin.startUp();
        verify(overlayManager).add(choiceWidgetOverlay);
        verify(overlayManager).add(choiceHudOverlay);
        verify(overlayManager).add(activeTaskHudOverlay);
        verifyNoInteractions(client);

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(client).getGameState();

        // shutDown() unregisters all 3 overlays, resets snapshot, and defers clearHintArrow()
        ClientThread shutClientThread = mock(ClientThread.class);
        Client shutClient = mock(Client.class);
        injectField(plugin, "client", shutClient);
        injectField(plugin, "clientThread", shutClientThread);

        plugin.shutDown();
        verify(overlayManager).remove(choiceWidgetOverlay);
        verify(overlayManager).remove(choiceHudOverlay);
        verify(overlayManager).remove(activeTaskHudOverlay);
        assertEquals(MortimerStateSnapshot.empty(), plugin.getStateSnapshot());
        verify(shutClient, never()).clearHintArrow();
        verifyNoInteractions(shutClient);

        ArgumentCaptor<Runnable> shutCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(shutClientThread).invokeLater(shutCaptor.capture());
        shutCaptor.getValue().run();
        verify(shutClient).clearHintArrow();
    }

    @Test
    public void testRefreshStateWhenLoggedOutPublishesEmptySnapshot() throws Exception
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);

        MortimerSlayerPlugin plugin = new MortimerSlayerPlugin();
        injectField(plugin, "client", client);

        plugin.refreshState();
        MortimerStateSnapshot snap = plugin.getStateSnapshot();
        assertFalse(snap.isLoggedIn());
        assertFalse(snap.isChoiceInterfaceOpen());
        assertTrue(snap.getEvaluatedChoices().isEmpty());

        // Null client also stays safe
        injectField(plugin, "client", null);
        plugin.refreshState();
        assertEquals(MortimerStateSnapshot.empty(), plugin.getStateSnapshot());
    }

    @Test
    public void testWidgetLoadedAndClosedHandleSnapshotWithoutNpe() throws Exception
    {
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED)).thenReturn(0);
        when(client.getRealSkillLevel(Skill.SLAYER)).thenReturn(75);

        Widget frame = mock(Widget.class);
        when(frame.isHidden()).thenReturn(false);
        when(frame.getBounds()).thenReturn(new Rectangle(100, 50, 320, 260));

        Widget content = mock(Widget.class);
        when(content.isHidden()).thenReturn(false);
        when(content.getBounds()).thenReturn(new Rectangle(110, 80, 300, 220));

        Widget title1 = mock(Widget.class);
        when(title1.isHidden()).thenReturn(false);
        when(title1.getBounds()).thenReturn(new Rectangle(125, 95, 120, 18));
        when(title1.getText()).thenReturn("Cockatrice");

        Widget amt1 = mock(Widget.class);
        when(amt1.isHidden()).thenReturn(false);
        when(amt1.getBounds()).thenReturn(new Rectangle(125, 118, 120, 16));
        when(amt1.getText()).thenReturn("Amount: 35 to 50");

        when(content.getDynamicChildren()).thenReturn(new Widget[]{title1, amt1});
        when(client.getWidget(InterfaceID.SlayerTaskChoice.FRAME)).thenReturn(frame);
        when(client.getWidget(InterfaceID.SlayerTaskChoice.CONTENT)).thenReturn(content);

        MortimerSlayerConfig config = mock(MortimerSlayerConfig.class);
        when(config.rankingGoal()).thenReturn(MortimerGoal.AUTO_RUSH_50_THEN_XP);
        when(config.useBarrage()).thenReturn(true);
        when(config.useCannon()).thenReturn(true);
        when(config.useVenatorBow()).thenReturn(true);
        when(config.useBracelets()).thenReturn(true);
        when(config.useWildernessCave()).thenReturn(true);

        MortimerSlayerPlugin plugin = new MortimerSlayerPlugin();
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        WidgetLoaded loaded = new WidgetLoaded();
        loaded.setGroupId(InterfaceID.SLAYER_TASK_CHOICE);
        plugin.onWidgetLoaded(loaded);

        MortimerStateSnapshot openSnap = plugin.getStateSnapshot();
        assertTrue(openSnap.isLoggedIn());
        assertTrue(openSnap.isChoiceInterfaceOpen());
        assertEquals(MortimerGoal.RUSH_50_TASKS, openSnap.getEffectiveGoal());
        assertEquals(1, openSnap.getEvaluatedChoices().size());
        assertEquals(MortimerTask.COCKATRICE, openSnap.getEvaluatedChoices().get(0).getOffered().getTask());

        when(frame.isHidden()).thenReturn(true);
        when(content.isHidden()).thenReturn(true);
        WidgetClosed closed = new WidgetClosed(InterfaceID.SLAYER_TASK_CHOICE, 0, true);
        plugin.onWidgetClosed(closed);
        assertFalse(plugin.getStateSnapshot().isChoiceInterfaceOpen());
    }

    @Test
    public void testGameStateChangedClearsOnLogoutAndDefersOnLogin() throws Exception
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);

        MortimerSlayerPlugin plugin = new MortimerSlayerPlugin();
        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);

        GameStateChanged logout = new GameStateChanged();
        logout.setGameState(GameState.LOGIN_SCREEN);
        plugin.onGameStateChanged(logout);
        assertEquals(MortimerStateSnapshot.empty(), plugin.getStateSnapshot());
        verify(clientThread, never()).invokeLater(org.mockito.ArgumentMatchers.any(Runnable.class));

        GameStateChanged login = new GameStateChanged();
        login.setGameState(GameState.LOGGED_IN);
        plugin.onGameStateChanged(login);
        verify(clientThread, times(1)).invokeLater(org.mockito.ArgumentMatchers.any(Runnable.class));
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
