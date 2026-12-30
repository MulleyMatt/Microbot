package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.IndexedObjectSet;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.bossrecorder.BossTelemetrySidecarWriter.TelemetryEvent;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class BossRecorderTelemetryTest
{
    private static BossRecorderPlugin createActivePlugin(Client client, BossRecorderSessionManager sessionManager)
        throws Exception
    {
        BossRecorderConfig config = new BossRecorderConfig()
        {
            @Override
            public boolean writeTelemetrySidecar()
            {
                return true;
            }
        };
        BossRecorderPlugin plugin = new BossRecorderPlugin();
        inject(plugin, "client", client);
        inject(plugin, "config", config);
        inject(plugin, "sessionManager", sessionManager);
        inject(plugin, "captureActive", true);
        return plugin;
    }

    @Test
    public void testGraphicsObjectCreatedUsesInstancedWorldCoords() throws Exception
    {
        Client client = mock(Client.class);
        WorldView wv = mock(WorldView.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(200);
        when(client.getWorldView(0)).thenReturn(wv);
        when(wv.getBaseX()).thenReturn(11072);
        when(wv.getBaseY()).thenReturn(6784);
        when(wv.getPlane()).thenReturn(0);
        // If fromLocalInstance were accidentally called, instanceTemplateChunks would be accessed.
        when(wv.getInstanceTemplateChunks()).thenThrow(new AssertionError("must not call fromLocalInstance for gfx.pos"));

        GraphicsObject go = mock(GraphicsObject.class);
        LocalPoint lp = new LocalPoint(31 * 128 + 64, 33 * 128 + 64, 0);
        when(go.getId()).thenReturn(2953);
        when(go.getLocation()).thenReturn(lp);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        plugin.onGraphicsObjectCreated(new GraphicsObjectCreated(go));

        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr).submitTelemetry(cap.capture());
        TelemetryEvent ev = cap.getValue();
        assertEquals("gfx", ev.getType());
        assertEquals(2953, ev.getPayload().get("id"));
        assertEquals(Arrays.asList(11103, 6817, 0), ev.getPayload().get("pos"));
    }

    @Test
    public void testMenuOptionClickedPriorityZeroPiiAndSyntheticFlag() throws Exception
    {
        Method method = BossRecorderPlugin.class.getMethod("onMenuOptionClicked", MenuOptionClicked.class);
        Subscribe sub = method.getAnnotation(Subscribe.class);
        assertNotNull(sub);
        assertTrue("onMenuOptionClicked must run ahead of MicrobotPlugin (priority 0)", sub.priority() > 0f);

        Client client = mock(Client.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(42);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getType()).thenReturn(MenuAction.CC_OP);
        when(entry.getIdentifier()).thenReturn(2);
        when(entry.getItemId()).thenReturn(12915);
        when(entry.getParam0()).thenReturn(3);
        when(entry.getParam1()).thenReturn(9764864);
        when(entry.getOption()).thenReturn("Drink");
        when(entry.getTarget()).thenReturn("Anti-venom+(3)");
        MenuOptionClicked clicked = new MenuOptionClicked(entry);

        MenuEntry prevTarget = Microbot.targetMenu;
        try
        {
            Microbot.targetMenu = entry;
            plugin.onMenuOptionClicked(clicked);

            Microbot.targetMenu = null;
            plugin.onMenuOptionClicked(clicked);

            // Skipped actions
            MenuEntry cancelEntry = mock(MenuEntry.class);
            when(cancelEntry.getType()).thenReturn(MenuAction.CANCEL);
            plugin.onMenuOptionClicked(new MenuOptionClicked(cancelEntry));

            MenuEntry examineEntry = mock(MenuEntry.class);
            when(examineEntry.getType()).thenReturn(MenuAction.EXAMINE_NPC);
            plugin.onMenuOptionClicked(new MenuOptionClicked(examineEntry));

            MenuEntry playerEntry = mock(MenuEntry.class);
            when(playerEntry.getType()).thenReturn(MenuAction.PLAYER_FIRST_OPTION);
            plugin.onMenuOptionClicked(new MenuOptionClicked(playerEntry));
        }
        finally
        {
            Microbot.targetMenu = prevTarget;
        }

        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(2)).submitTelemetry(cap.capture());
        List<TelemetryEvent> events = cap.getAllValues();

        Map<String, Object> synthPayload = events.get(0).getPayload();
        assertEquals("menu", events.get(0).getType());
        assertEquals(Boolean.TRUE, synthPayload.get("synthetic"));
        assertEquals("CC_OP", synthPayload.get("action"));
        assertEquals(MenuAction.CC_OP.getId(), synthPayload.get("opcode"));
        assertEquals(12915, synthPayload.get("itemId"));
        assertFalse(synthPayload.containsKey("menuOption"));
        assertFalse(synthPayload.containsKey("menuTarget"));
        assertFalse(synthPayload.containsKey("option"));
        assertFalse(synthPayload.containsKey("target"));

        assertEquals(Boolean.FALSE, events.get(1).getPayload().get("synthetic"));
    }

    @Test
    public void testNearbyNpcLifecycleEventsBoundRangeAndCap() throws Exception
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getTickCount()).thenReturn(300);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(11103, 6817, 0));

        NPC larva = mock(NPC.class);
        when(larva.getId()).thenReturn(15743);
        when(larva.getIndex()).thenReturn(7);
        when(larva.getName()).thenReturn("Ur-maggot");
        when(larva.getWorldLocation()).thenReturn(new WorldPoint(11106, 6819, 0));

        NPC farNpc = mock(NPC.class);
        when(farNpc.getId()).thenReturn(999);
        when(farNpc.getWorldLocation()).thenReturn(new WorldPoint(11200, 6900, 0));

        NPC otherPlaneNpc = mock(NPC.class);
        when(otherPlaneNpc.getId()).thenReturn(888);
        when(otherPlaneNpc.getWorldLocation()).thenReturn(new WorldPoint(11103, 6817, 1));

        NPCComposition oldComp = mock(NPCComposition.class);
        when(oldComp.getId()).thenReturn(15742);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        plugin.onNpcSpawned(new NpcSpawned(larva));
        plugin.onNpcSpawned(new NpcSpawned(farNpc));
        plugin.onNpcSpawned(new NpcSpawned(otherPlaneNpc));
        plugin.onNpcChanged(new NpcChanged(larva, oldComp));
        plugin.onNpcDespawned(new NpcDespawned(larva));

        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(3)).submitTelemetry(cap.capture());
        List<TelemetryEvent> evs = cap.getAllValues();

        assertEquals("spawn", evs.get(0).getPayload().get("event"));
        assertEquals(15743, evs.get(0).getPayload().get("id"));
        assertEquals(Arrays.asList(11106, 6819, 0), evs.get(0).getPayload().get("pos"));
        assertEquals("change", evs.get(1).getPayload().get("event"));
        assertEquals(15742, evs.get(1).getPayload().get("oldId"));
        assertEquals("despawn", evs.get(2).getPayload().get("event"));

        // Verify per-tick cap stops spammy NPC waves from flooding sidecar
        verify(mgr, never()).submitTelemetry(null);
        for (int i = 0; i < 40; i++)
        {
            plugin.onNpcSpawned(new NpcSpawned(larva));
        }
        verify(mgr, times(24)).submitTelemetry(cap.capture());
    }

    @Test
    public void testTickTelemetryEmitsDestPosAndOnlyNpcInteractingTarget() throws Exception
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        WorldView wv = mock(WorldView.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(500);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.getVarpValue(VarPlayerID.SA_ENERGY)).thenReturn(1000);
        when(client.getVarpValue(VarPlayerID.POISON)).thenReturn(-45);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.getBaseX()).thenReturn(11072);
        when(wv.getBaseY()).thenReturn(6784);
        when(wv.getPlane()).thenReturn(0);
        when(client.getLocalDestinationLocation()).thenReturn(new LocalPoint(35 * 128 + 64, 33 * 128 + 64, 0));

        when(local.getWorldLocation()).thenReturn(new WorldPoint(11103, 6817, 0));
        when(local.getAnimation()).thenReturn(-1);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(15741);
        when(boss.getName()).thenReturn("Maggot King");
        when(boss.getHealthRatio()).thenReturn(0);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getAnimation()).thenReturn(-1);
        when(boss.isDead()).thenReturn(true);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(11103, 6822, 0));

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        Method emitTick = BossRecorderPlugin.class.getDeclaredMethod(
            "emitTickTelemetry", int.class, Player.class, int.class, NPC.class);
        emitTick.setAccessible(true);

        // Interacting with NPC -> emits interactingNpcId + dead boss flag
        when(local.getInteracting()).thenReturn(boss);
        emitTick.invoke(plugin, 500, local, 11645, boss);

        // Interacting with Player -> omits interactingNpcId (zero PII)
        Player otherPlayer = mock(Player.class);
        when(local.getInteracting()).thenReturn(otherPlayer);
        emitTick.invoke(plugin, 501, local, 11645, null);

        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(2)).submitTelemetry(cap.capture());

        Map<String, Object> npcTick = cap.getAllValues().get(0).getPayload();
        assertEquals(Arrays.asList(11107, 6817, 0), npcTick.get("destPos"));
        assertEquals(15741, npcTick.get("interactingNpcId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> bossMap = (Map<String, Object>) npcTick.get("boss");
        assertEquals(Boolean.TRUE, bossMap.get("dead"));

        Map<String, Object> playerTick = cap.getAllValues().get(1).getPayload();
        assertNull(playerTick.get("interactingNpcId"));
        assertNull(playerTick.get("boss"));
    }

    @Test
    public void testTickTelemetrySkipsDestPosWhenWorldViewNull() throws Exception
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(502);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.getVarpValue(VarPlayerID.SA_ENERGY)).thenReturn(1000);
        when(client.getVarpValue(VarPlayerID.POISON)).thenReturn(0);
        when(client.getLocalDestinationLocation()).thenReturn(new LocalPoint(35 * 128 + 64, 33 * 128 + 64, 7));
        when(client.getWorldView(7)).thenReturn(null);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(11103, 6817, 0));
        when(local.getAnimation()).thenReturn(-1);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        Method emitTick = BossRecorderPlugin.class.getDeclaredMethod(
            "emitTickTelemetry", int.class, Player.class, int.class, NPC.class);
        emitTick.setAccessible(true);

        emitTick.invoke(plugin, 502, local, 11645, null);

        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr).submitTelemetry(cap.capture());
        assertNull(cap.getValue().getPayload().get("destPos"));
    }

    @Test
    public void testMenuRateCapAndLoadingReset() throws Exception
    {
        Client client = mock(Client.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(77);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getType()).thenReturn(MenuAction.WALK);
        MenuOptionClicked clicked = new MenuOptionClicked(entry);

        for (int i = 0; i < 25; i++)
        {
            plugin.onMenuOptionClicked(clicked);
        }
        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(16)).submitTelemetry(cap.capture());

        // LOADING resets rate-limit counters even on the same tick number
        GameStateChanged loading = new GameStateChanged();
        loading.setGameState(GameState.LOADING);
        plugin.onGameStateChanged(loading);
        plugin.onMenuOptionClicked(clicked);
        verify(mgr, times(17)).submitTelemetry(cap.capture());
    }

    @Test
    public void testNpcSnapshotUsesOwnCapIndependentOfTickEvents() throws Exception
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        WorldView wv = mock(WorldView.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getTickCount()).thenReturn(90);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(11103, 6817, 0));

        NPC larva = mock(NPC.class);
        when(larva.getId()).thenReturn(15743);
        when(larva.getIndex()).thenReturn(3);
        when(larva.getName()).thenReturn("Ur-maggot");
        when(larva.getWorldLocation()).thenReturn(new WorldPoint(11104, 6817, 0));

        @SuppressWarnings("unchecked")
        IndexedObjectSet<NPC> npcSet = mock(IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> Arrays.asList(larva).iterator());
        doReturn(npcSet).when(wv).npcs();

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        // Exhaust regular NPC spawn cap on tick 90 first
        for (int i = 0; i < 24; i++)
        {
            plugin.onNpcSpawned(new NpcSpawned(larva));
        }
        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(24)).submitTelemetry(cap.capture());

        Method snap = BossRecorderPlugin.class.getDeclaredMethod("emitNearbyNpcSnapshot");
        snap.setAccessible(true);
        snap.invoke(plugin);

        ArgumentCaptor<TelemetryEvent> snapCap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(25)).submitTelemetry(snapCap.capture());
        assertEquals("snapshot", snapCap.getValue().getPayload().get("event"));
    }

    @Test
    public void testGfxBurstCapsAndSuppressedSummaryOnTickRollover() throws Exception
    {
        assertEquals(2048, BossRecorderSessionManager.MAX_QUEUED_TELEMETRY);

        Client client = mock(Client.class);
        WorldView wv = mock(WorldView.class);
        BossRecorderSessionManager mgr = mock(BossRecorderSessionManager.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(400);
        when(client.getWorldView(0)).thenReturn(wv);
        when(wv.getBaseX()).thenReturn(11072);
        when(wv.getBaseY()).thenReturn(6784);
        when(wv.getPlane()).thenReturn(0);

        BossRecorderPlugin plugin = createActivePlugin(client, mgr);
        LocalPoint lp = new LocalPoint(31 * 128 + 64, 33 * 128 + 64, 0);

        // Emit 200 each of 3405, 3406, 3407 (area slam waves) + 2 distinct rock impacts (3404)
        for (int gfxId : new int[]{3405, 3406, 3407})
        {
            for (int i = 0; i < 200; i++)
            {
                GraphicsObject go = mock(GraphicsObject.class);
                when(go.getId()).thenReturn(gfxId);
                when(go.getLocation()).thenReturn(lp);
                plugin.onGraphicsObjectCreated(new GraphicsObjectCreated(go));
            }
        }
        for (int i = 0; i < 2; i++)
        {
            GraphicsObject go = mock(GraphicsObject.class);
            when(go.getId()).thenReturn(3404);
            when(go.getLocation()).thenReturn(lp);
            plugin.onGraphicsObjectCreated(new GraphicsObjectCreated(go));
        }

        // Rollover to tick 401 flushes suppressed summaries
        when(client.getTickCount()).thenReturn(401);
        GraphicsObject nextTickGo = mock(GraphicsObject.class);
        when(nextTickGo.getId()).thenReturn(3404);
        when(nextTickGo.getLocation()).thenReturn(lp);
        plugin.onGraphicsObjectCreated(new GraphicsObjectCreated(nextTickGo));

        // 12 each for 3405/3406/3407 + 2 for 3404 = 38 emitted on tick 400
        // + 3 suppressed summary events on rollover + 1 event on tick 401 = 42 total
        ArgumentCaptor<TelemetryEvent> cap = ArgumentCaptor.forClass(TelemetryEvent.class);
        verify(mgr, times(42)).submitTelemetry(cap.capture());

        List<TelemetryEvent> all = cap.getAllValues();
        int rockImpactCountTick400 = 0;
        int summaryCount = 0;
        for (TelemetryEvent ev : all)
        {
            Map<String, Object> p = ev.getPayload();
            if (Integer.valueOf(400).equals(p.get("tick")) && Integer.valueOf(3404).equals(p.get("id"))
                    && !p.containsKey("suppressedCount"))
            {
                rockImpactCountTick400++;
            }
            if (p.containsKey("suppressedCount"))
            {
                summaryCount++;
                assertEquals(400, p.get("tick"));
                assertEquals(188, p.get("suppressedCount"));
            }
        }
        assertEquals(2, rockImpactCountTick400);
        assertEquals(3, summaryCount);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
