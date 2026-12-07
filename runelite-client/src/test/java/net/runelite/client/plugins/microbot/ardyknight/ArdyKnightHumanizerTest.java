package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizedInput;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ArdyKnightHumanizerTest
{
    @Test
    public void testOffProfileParityMatchesLegacyBehavior()
    {
        ArdyKnightHumanizer humanizer = new ArdyKnightHumanizer(new Random(11L), () -> 1_000_000L);
        humanizer.onSessionStart();

        assertEquals(50, humanizer.getOrRollEatHpPercent(50, HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.rollStunOvershootClicks(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleStunResumeDelayMs(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleNoticeTicks(HelperHumanizationProfile.OFF, false));
        assertEquals(0, humanizer.sampleNoticeTicks(HelperHumanizationProfile.OFF, true));
        assertEquals(0, humanizer.rollShadowVeilRecastDriftTicks(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleMaintenanceDelayMs(HelperHumanizationProfile.OFF, false, false));
        assertEquals(ArdyKnightHumanizer.DEFAULT_OFF_MAINTENANCE_PAUSE_MS,
                humanizer.samplePostMaintenancePauseMs(HelperHumanizationProfile.OFF));
        assertEquals(Integer.MAX_VALUE, humanizer.rollClicksUntilMicroDrift(HelperHumanizationProfile.OFF));
        assertEquals(Integer.MAX_VALUE, humanizer.rollTabGlanceCooldownTicks(HelperHumanizationProfile.OFF));

        for (int i = 0; i < 300; i++)
        {
            int delay = humanizer.samplePickpocketIntervalMs(
                    160, 205, 184, 10, false, true, 0.0, HelperHumanizationProfile.OFF);
            assertTrue("OFF mode core click must stay in [160, 205], got " + delay, delay >= 160 && delay <= 205);
        }
    }

    @Test
    public void testPickpocketIntervalDistributionFatigueRestRecoveryAndLapses()
    {
        AtomicLong clock = new AtomicLong(1_000_000L);
        ArdyKnightHumanizer humanizer = new ArdyKnightHumanizer(new Random(2027L), clock::get);
        humanizer.ensurePersonalityForAccount("ThiefMain");
        humanizer.onHoverStarted(clock.get());

        // Advance past warm-up and cycles so we measure steady-state cadence
        clock.addAndGet(15L * 60_000L);
        for (int c = 0; c < 10; c++)
        {
            humanizer.onPouchCycleCompleted(HelperHumanizationProfile.BALANCED);
        }

        final int samples = 8000;
        double coreSum = 0.0;
        int coreCount = 0;
        int lapseCount = 0;
        int microPauseCount = 0;
        Map<Integer, Integer> coreEdgeCounts = new HashMap<>();
        double drift = 0.0;

        for (int i = 0; i < samples; i++)
        {
            drift = humanizer.stepRhythmDriftMs(drift, HelperHumanizationProfile.BALANCED);
            assertTrue(drift >= -ArdyKnightHumanizer.MAX_RHYTHM_DRIFT_MS
                    && drift <= ArdyKnightHumanizer.MAX_RHYTHM_DRIFT_MS);

            int interval = humanizer.samplePickpocketIntervalMs(
                    160, 205, 184, 10, true, true, drift, HelperHumanizationProfile.BALANCED);
            assertTrue("Interval below safety floor: " + interval,
                    interval >= ArdyKnightDecisionEngine.MIN_CLICK_DELAY_FLOOR_MS);

            if (interval >= 1600)
            {
                microPauseCount++;
            }
            else if (interval >= 400)
            {
                lapseCount++;
            }
            else if (interval <= 240)
            {
                coreSum += interval;
                coreCount++;
                coreEdgeCounts.merge(interval, 1, Integer::sum);
            }
        }

        double coreMean = coreSum / Math.max(1, coreCount);
        assertTrue("Expected core mean near ~184ms (+/- 20ms for personality/attention), got " + coreMean,
                coreMean >= 165.0 && coreMean <= 215.0);
        assertTrue("Expected occasional 400-1200ms lapses, got " + lapseCount, lapseCount >= 40);
        assertTrue("Expected rare 1.6-3.8s micro-pauses, got " + microPauseCount, microPauseCount >= 8);
        assertTrue("No pile-up on min edge 160ms",
                coreEdgeCounts.getOrDefault(160, 0) / (double) Math.max(1, coreCount) <= 0.03);

        // Verify fatigue increases over 2 hours and off-Knight rest >= 5s reduces fatigue
        double freshFatigue = humanizer.getCore().getFatigueMultiplier(HelperHumanizationProfile.BALANCED);
        clock.addAndGet(120L * 60_000L);
        double tiredFatigue = humanizer.getCore().getFatigueMultiplier(HelperHumanizationProfile.BALANCED);
        assertTrue("Session fatigue must slow cadence over 2 hours", tiredFatigue > freshFatigue + 0.05);

        humanizer.onHoverStopped(clock.get());
        clock.addAndGet(90_000L); // 90s off-Knight break
        humanizer.onHoverStarted(clock.get());
        double restedFatigue = humanizer.getCore().getFatigueMultiplier(HelperHumanizationProfile.BALANCED);
        assertTrue("Off-Knight rest >= 5s must trigger recovery", restedFatigue < tiredFatigue);
    }

    @Test
    public void testStunOvershootResumeDelayFuzzyHpShadowVeilDriftAndSlotOrder()
    {
        ArdyKnightHumanizer humanizer = new ArdyKnightHumanizer(new Random(99L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("ArdyPlayer");

        Set<Integer> overshoots = new HashSet<>();
        for (int i = 0; i < 120; i++)
        {
            int o = humanizer.rollStunOvershootClicks(HelperHumanizationProfile.BALANCED);
            assertTrue(o >= 0 && o <= 2);
            overshoots.add(o);

            int resume = humanizer.sampleStunResumeDelayMs(HelperHumanizationProfile.BALANCED);
            assertTrue("Stun resume delay out of bounds: " + resume, resume >= 140 && resume <= 486);

            int fuzzedHp = humanizer.rerollEatHpPercent(50, HelperHumanizationProfile.CAREFUL);
            assertTrue("Fuzzed HP out of bounds: " + fuzzedHp, fuzzedHp >= 43 && fuzzedHp <= 57);

            int lowBaseFloor = humanizer.rerollEatHpPercent(12, HelperHumanizationProfile.CAREFUL);
            assertTrue("Safety floor must respect low base thresholds", lowBaseFloor >= 12 && lowBaseFloor <= 19);
        }
        assertTrue("Expected mix of 0 and 1-2 stun overshoots", overshoots.size() >= 2);

        Set<Integer> veilDrifts = new HashSet<>();
        Set<Integer> noticeTicks = new HashSet<>();
        Set<ArdyKnightHumanizer.MaintenanceActionType> firstActions = new HashSet<>();
        for (int i = 0; i < 80; i++)
        {
            veilDrifts.add(humanizer.rollShadowVeilRecastDriftTicks(HelperHumanizationProfile.BALANCED));
            noticeTicks.add(humanizer.sampleNoticeTicks(HelperHumanizationProfile.BALANCED, false));
            firstActions.add(humanizer.rollMaintenanceActionOrder(HelperHumanizationProfile.BALANCED).get(0));
        }
        assertTrue(veilDrifts.size() >= 3);
        assertTrue(noticeTicks.size() >= 2);
        assertTrue("Non-urgent maintenance priority should vary", firstActions.size() >= 2);

        List<Integer> foodSlots = Arrays.asList(0, 4, 12, 23);
        Map<Integer, Point> centers = HelperHumanizer.buildDefaultInventorySlotCenters(null);
        int chosen = humanizer.selectNaturalSlot(foodSlots, centers, centers.get(23), HelperHumanizationProfile.BALANCED);
        assertTrue(foodSlots.contains(chosen));
    }

    @Test
    public void testEndToEndHumanizedMaintenanceDispatchAndHoverCancellation() throws Exception
    {
        ArdyKnightPlugin plugin = new ArdyKnightPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        ArdyKnightBankInterface bankInterface = mock(ArdyKnightBankInterface.class);
        ArdyKnightGrandExchangeInterface geInterface = mock(ArdyKnightGrandExchangeInterface.class);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);

        Player local = mock(Player.class);
        when(local.getName()).thenReturn("ThiefTester");
        when(local.getWorldLocation()).thenReturn(new WorldPoint(2653, 3286, 0));
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getVarbitValue(VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());

        // Inventory open initially; F6 opens Magic; ESC returns to Inventory
        AtomicInteger activeTab = new AtomicInteger(InterfaceTab.INVENTORY.getVarcIntIndex());
        when(client.getVarbitValue(InterfaceTab.MAGIC.getHotkeyVarbit())).thenReturn(6);
        when(client.getVarbitValue(InterfaceTab.INVENTORY.getHotkeyVarbit())).thenReturn(13);

        Widget veilWidget = mock(Widget.class);
        when(veilWidget.isHidden()).thenReturn(false);
        when(veilWidget.getBounds()).thenReturn(new Rectangle(620, 310, 24, 24));
        when(client.getWidget(ArdyKnightDecisionEngine.SHADOW_VEIL_WIDGET_ID)).thenReturn(veilWidget);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.MONKFISH, 1)});
        ItemComposition monkComp = mock(ItemComposition.class);
        when(monkComp.getName()).thenReturn("Monkfish");
        when(client.getItemDefinition(ItemID.MONKFISH)).thenReturn(monkComp);

        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slot0.getActions()).thenReturn(new String[]{"Eat"});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});

        NPC knight = mock(NPC.class);
        when(knight.isDead()).thenReturn(false);
        Polygon knightHull = new Polygon(new int[]{340, 380, 340, 300}, new int[]{210, 250, 290, 250}, 4);
        when(knight.getConvexHull()).thenReturn(knightHull);

        ArdyKnightConfig cfg = new ArdyKnightConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean allowSafeMinorMistakes()
            {
                return false;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", cfg);
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(ArdyKnightOverlay.class));
        setField(plugin, "sceneOverlay", mock(ArdyKnightSceneOverlay.class));
        setField(plugin, "inventoryOverlay", mock(ArdyKnightInventoryOverlay.class));
        setField(plugin, "flashOverlay", mock(ArdyKnightFlashOverlay.class));

        HelperHumanizedInput input = plugin.getHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setTabIndexReaderForTest(c -> activeTab.get());

        List<Integer> keys = new ArrayList<>();
        List<NewMenuEntry> menuClicks = new ArrayList<>();
        List<Point> hoverMoves = new ArrayList<>();
        input.setKeyPresserForTest(k -> {
            keys.add(k);
            if (k == KeyEvent.VK_F6)
            {
                activeTab.set(InterfaceTab.MAGIC.getVarcIntIndex());
            }
            else if (k == KeyEvent.VK_ESCAPE)
            {
                activeTab.set(InterfaceTab.INVENTORY.getVarcIntIndex());
            }
        });
        input.setMenuInvokerForTest((e, b) -> menuClicks.add(e));
        input.setHoverMoverForTest(hoverMoves::add);

        // Set hovered knight + ready Shadow Veil
        setField(plugin, "hoverActive", true);
        setField(plugin, "hoveredKnight", knight);
        setField(plugin, "shadowVeilReadyToCast", true);
        setField(plugin, "shadowVeilDriftReadyTick", 0);
        setField(plugin, "cachedViewport", new Rectangle(0, 0, 765, 503));

        assertTrue(plugin.executePriorityMaintenanceAction(HelperHumanizationProfile.BALANCED));
        assertFalse("maintenanceInFlight must clear cleanly after synchronous completion", plugin.isMaintenanceInFlight());
        assertEquals(1, menuClicks.size());
        assertEquals("Cast", menuClicks.get(0).getOption());
        assertTrue("Expected F6 press to open Magic tab", keys.contains(KeyEvent.VK_F6));
        assertEquals(1, hoverMoves.size());
        assertTrue("Return hover point must lie inside Knight hull",
                knightHull.contains(hoverMoves.get(0).getX(), hoverMoves.get(0).getY()));
        assertEquals(hoverMoves.get(0), plugin.getVirtualKnightClickPoint());

        // Async hover leave cancels pending maintenance immediately
        input.setSynchronousTestModeForTest(false);
        menuClicks.clear();
        setField(plugin, "hoverActive", true);
        setField(plugin, "foodSlot", 0);
        setField(plugin, "foodItemId", ItemID.MONKFISH);
        setField(plugin, "foodAction", "Eat");
        @SuppressWarnings("unchecked")
        List<Integer> fSlots = (List<Integer>) getField(plugin, "foodSlots");
        fSlots.add(0);
        setField(plugin, "currentHp", 20);
        setField(plugin, "maxHp", 99);
        setField(plugin, "activeEatHpPercent", 50);
        setField(plugin, "eatNoticeReadyTick", 0);

        assertTrue(plugin.executePriorityMaintenanceAction(HelperHumanizationProfile.CAREFUL));
        plugin.clearHoverTarget();
        assertFalse(plugin.isMaintenanceInFlight());
        Thread.sleep(120L);
        assertTrue("Cancelled maintenance on hover exit must dispatch 0 clicks", menuClicks.isEmpty());
        input.shutdown();
    }

    @Test
    public void testLifecycleDefersBankAndGeInitAndDestroyToClientThread() throws Exception
    {
        ArdyKnightPlugin plugin = new ArdyKnightPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        ArdyKnightBankInterface bankInterface = mock(ArdyKnightBankInterface.class);
        ArdyKnightGrandExchangeInterface geInterface = mock(ArdyKnightGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", new ArdyKnightConfig() {});
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(ArdyKnightOverlay.class));
        setField(plugin, "sceneOverlay", mock(ArdyKnightSceneOverlay.class));
        setField(plugin, "inventoryOverlay", mock(ArdyKnightInventoryOverlay.class));
        setField(plugin, "flashOverlay", mock(ArdyKnightFlashOverlay.class));

        plugin.startUp();
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(bankInterface).init();
        verify(geInterface).init();

        plugin.shutDown();
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object getField(Object target, String name) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
}
