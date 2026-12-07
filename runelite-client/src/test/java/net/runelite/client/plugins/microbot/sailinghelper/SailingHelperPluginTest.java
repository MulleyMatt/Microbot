package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingFlashOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingHudOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingSceneOverlay;
import net.runelite.client.plugins.microbot.sailinghelper.overlays.SailingWidgetOverlay;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SailingHelperPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTagAndSafeDefaults()
    {
        PluginDescriptor descriptor = SailingHelperPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
        assertFalse(descriptor.enabledByDefault());

        SailingHelperConfig defaults = new SailingHelperConfig() {};
        assertTrue(defaults.autoTrimSails());
        assertTrue(defaults.autoReleaseWindMote());
        assertTrue(defaults.enableMenuSwaps());
        assertEquals(SailingHelperConfig.SupplyFilterScope.CURRENT_MILESTONE, defaults.supplyFilterScope());
    }

    @Test
    public void testStartUpAndShutDownDeferClientCallsOntoClientThread() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        SailingBankInterface bankInterface = mock(SailingBankInterface.class);
        SailingGrandExchangeInterface geInterface = mock(SailingGrandExchangeInterface.class);
        SailingHudOverlay hudOverlay = mock(SailingHudOverlay.class);
        SailingSceneOverlay sceneOverlay = mock(SailingSceneOverlay.class);
        SailingWidgetOverlay widgetOverlay = mock(SailingWidgetOverlay.class);
        SailingFlashOverlay flashOverlay = mock(SailingFlashOverlay.class);

        injectField(plugin, "client", client);
        injectField(plugin, "clientThread", clientThread);
        injectField(plugin, "overlayManager", overlayManager);
        injectField(plugin, "bankInterface", bankInterface);
        injectField(plugin, "geInterface", geInterface);
        injectField(plugin, "hudOverlay", hudOverlay);
        injectField(plugin, "sceneOverlay", sceneOverlay);
        injectField(plugin, "widgetOverlay", widgetOverlay);
        injectField(plugin, "flashOverlay", flashOverlay);
        injectField(plugin, "config", new SailingHelperConfig() {});
        injectField(plugin, "itemManager", mock(ItemManager.class));

        plugin.startUp();
        verify(overlayManager).add(hudOverlay);
        verify(overlayManager).add(sceneOverlay);
        verify(overlayManager).add(widgetOverlay);
        verify(overlayManager).add(flashOverlay);
        verify(clientThread).invokeLater(any(Runnable.class));
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        plugin.shutDown();
        verify(overlayManager).remove(hudOverlay);
        verify(overlayManager).remove(sceneOverlay);
        verify(overlayManager).remove(widgetOverlay);
        verify(overlayManager).remove(flashOverlay);
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();
        verify(client, never()).clearHintArrow();
    }

    @Test
    public void testAutoTrimSailsChatTriggerAndCcOpInvoke() throws Exception
    {
        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        Widget rows = mock(Widget.class);
        Widget trimBtn = mock(Widget.class);
        when(rows.isHidden()).thenReturn(false);
        when(trimBtn.isHidden()).thenReturn(false);
        when(trimBtn.getIndex()).thenReturn(0);
        when(trimBtn.getId()).thenReturn(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        when(trimBtn.getBounds()).thenReturn(new Rectangle(100, 100, 24, 24));
        when(trimBtn.getActions()).thenReturn(new String[]{"Trim", "Examine"});
        when(rows.getDynamicChildren()).thenReturn(new Widget[]{trimBtn});
        when(client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS)).thenReturn(rows);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(SailingSnapshot.builder().boardedBoat(true).sailingLevel(35).constructionLevel(25).build());

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        ChatMessage gustMsg = new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", "You feel a gust of wind.", "", 0);
        plugin.onChatMessage(gustMsg);
        assertTrue(plugin.isNeedsSailTrim());

        assertTrue(plugin.tryAutoTrimSails());
        assertFalse(plugin.isNeedsSailTrim());
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals("Trim", dispatched.get(0).getOption());
        assertEquals(1, dispatched.get(0).getIdentifier());
    }

    @Test
    public void testWindMoteDecisionAndDispatchSeam() throws Exception
    {
        SailingSnapshot snap = SailingSnapshot.builder()
                .boardedBoat(true)
                .movingForward(true)
                .windCharges(2)
                .maxWindCharges(2)
                .sailingLevel(58)
                .constructionLevel(47)
                .build();

        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_AND_FULL, false, 10, 0));
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, false, 10, 0));
        assertTrue(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_ONLY, true, 10, 0));
        // Debounce blocks rapid repeat
        assertFalse(SailingHelperPlugin.shouldAutoReleaseWindMote(
                snap, SailingHelperConfig.WindMoteMode.TRIAL_HOTSPOTS_AND_FULL, true, 12, 10));

        SailingHelperPlugin plugin = new SailingHelperPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

        Widget rows = mock(Widget.class);
        Widget moteBtn = mock(Widget.class);
        when(rows.isHidden()).thenReturn(false);
        when(moteBtn.isHidden()).thenReturn(false);
        when(moteBtn.getIndex()).thenReturn(1);
        when(moteBtn.getId()).thenReturn(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        when(moteBtn.getSpriteId()).thenReturn(SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID);
        when(moteBtn.getBounds()).thenReturn(new Rectangle(120, 100, 24, 24));
        when(moteBtn.getActions()).thenReturn(new String[]{"Release-mote"});
        when(rows.getDynamicChildren()).thenReturn(new Widget[]{moteBtn});
        when(client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS)).thenReturn(rows);

        injectField(plugin, "client", client);
        injectField(plugin, "config", new SailingHelperConfig() {});
        plugin.setSnapshotForTest(snap);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.setInvokeActionForTest((entry, rect) -> dispatched.add(entry));

        assertTrue(plugin.tryAutoReleaseWindMote(null));
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals("Release-mote", dispatched.get(0).getOption());
        // Debounced immediately after dispatch
        assertFalse(plugin.tryAutoReleaseWindMote(null));
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
