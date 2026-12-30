package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperMicroAssistDispatcherTest
{
    private HelperMicroAssistDispatcher dispatcher;
    private HelperHumanizer humanizer;
    private List<NewMenuEntry> entries;
    private List<Rectangle> rects;
    private List<Long> sleeps;
    private AtomicBoolean paused;

    @Before
    public void setUp()
    {
        dispatcher = new HelperMicroAssistDispatcher("test-assist");
        humanizer = new HelperHumanizer(new Random(42L), () -> 10_000L);
        entries = new ArrayList<>();
        rects = new ArrayList<>();
        sleeps = new ArrayList<>();
        paused = new AtomicBoolean(false);

        dispatcher.setSynchronousTestModeForTest(true);
        dispatcher.setPausedSupplierForTest(paused::get);
        dispatcher.setSleeperForTest(sleeps::add);
        dispatcher.setCursorPosSupplierForTest(() -> new Point(620, 340));
        dispatcher.setQuickMenuInvokerForTest((entry, rect) ->
        {
            entries.add(entry);
            rects.add(rect);
        });
    }

    @After
    public void tearDown()
    {
        dispatcher.shutdown();
    }

    private Client mockClient(int width, int height)
    {
        Client client = mock(Client.class);
        Player player = mock(Player.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(player);
        when(player.isDead()).thenReturn(false);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getCanvasWidth()).thenReturn(width);
        when(client.getCanvasHeight()).thenReturn(height);
        return client;
    }

    @Test
    public void testOffProfileIsDeterministicCenterAndZeroDelays()
    {
        Rectangle bounds = new Rectangle(600, 300, 32, 32);
        Point p1 = dispatcher.sampleScatteredClickPoint(
                humanizer, bounds, "prayer:TEST", new Point(500, 250), HelperHumanizationProfile.OFF);
        Point p2 = dispatcher.sampleScatteredClickPoint(
                humanizer, bounds, "prayer:TEST", new Point(500, 250), HelperHumanizationProfile.OFF);
        assertEquals(p1, p2);
        assertEquals(0, HelperMicroAssistDispatcher.sampleOverheadDelayMs(humanizer, HelperHumanizationProfile.OFF, 200));
        assertEquals(0, HelperMicroAssistDispatcher.sampleOffensiveDelayMs(humanizer, HelperHumanizationProfile.OFF));
        assertEquals(0, HelperMicroAssistDispatcher.sampleGearItemStaggerMs(humanizer, HelperHumanizationProfile.OFF, 0));
        assertEquals(0, HelperMicroAssistDispatcher.sampleConsumableDelayMs(humanizer, HelperHumanizationProfile.OFF, true));
        assertEquals(0, HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, HelperHumanizationProfile.OFF));
    }

    @Test
    public void testEnabledProfileProducesNonRepeatingClampedClicks()
    {
        Rectangle bounds = new Rectangle(600, 300, 32, 32);
        Point prev = null;
        for (int i = 0; i < 25; i++)
        {
            Rectangle rect = dispatcher.sampleClickBounds(
                    humanizer, "prayer:PROTECT_MAGIC", bounds, HelperHumanizationProfile.BALANCED, 765, 503);
            assertNotNull(rect);
            assertEquals(1, rect.width);
            assertEquals(1, rect.height);
            assertTrue(rect.x >= 2 && rect.x <= 762);
            assertTrue(rect.y >= 2 && rect.y <= 500);
            Point cur = new Point(rect.x, rect.y);
            if (prev != null)
            {
                assertNotEquals("Consecutive clicks must not repeat", prev, cur);
            }
            prev = cur;
        }
    }

    @Test
    public void testRefreshWidgetBoundsCacheSurvivesHiddenTabs()
    {
        Client client = mockClient(765, 503);
        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        Rectangle expectedSlot0 = new Rectangle(563, 213, 32, 32);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(expectedSlot0);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        Widget protectMage = mock(Widget.class);
        Rectangle expectedPrayer = new Rectangle(589, 325, 30, 30);
        when(protectMage.isHidden()).thenReturn(false);
        when(protectMage.getBounds()).thenReturn(expectedPrayer);
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MAGIC.getIndex())).thenReturn(protectMage);

        dispatcher.refreshWidgetBoundsCache(client);

        // Hide both tabs and verify cached bounds are returned
        when(invContainer.isHidden()).thenReturn(true);
        when(protectMage.isHidden()).thenReturn(true);

        assertEquals(expectedSlot0, dispatcher.resolveInventorySlotBounds(client, 0));
        assertEquals(expectedPrayer, dispatcher.resolvePrayerBounds(client, Rs2PrayerEnum.PROTECT_MAGIC));
    }

    @Test
    public void testSchedulePrayerToggleAndCancelDifferentOverhead()
    {
        Client client = mockClient(765, 503);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(0);

        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                true, Rs2PrayerEnum.PROTECT_MAGIC, true, false, 0, () -> true);
        assertEquals(1, entries.size());
        assertEquals(MenuAction.CC_OP, entries.get(0).getType());
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC.getIndex(), entries.get(0).getParam1());

        // Already active -> skipped
        entries.clear();
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(1);
        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                true, Rs2PrayerEnum.PROTECT_MAGIC, true, false, 0, () -> true);
        assertTrue(entries.isEmpty());

        // Async pending overhead cancellation test
        dispatcher.setSynchronousTestModeForTest(false);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(0);
        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                true, Rs2PrayerEnum.PROTECT_RANGE, true, false, 5_000, () -> true);
        assertTrue(dispatcher.isPendingOverheadFor(Rs2PrayerEnum.PROTECT_RANGE, true));
        assertFalse(dispatcher.isPendingOverheadFor(Rs2PrayerEnum.PROTECT_RANGE, false));
        assertFalse(dispatcher.isPendingOverheadFor(Rs2PrayerEnum.PROTECT_MELEE, true));
        assertFalse(dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));
        assertTrue(dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_MELEE));
        assertFalse(dispatcher.isPendingOverheadFor(Rs2PrayerEnum.PROTECT_RANGE, true));
    }

    @Test
    public void testScheduleGearInventorySpellSpecAndPausedGate()
    {
        Client client = mockClient(765, 503);

        List<HelperGearSwitcher.EquipAction> gear = Arrays.asList(
                new HelperGearSwitcher.EquipAction(0, ItemID.OSMUMTENS_FANG, "Osmumten's fang", "Wield", 2),
                new HelperGearSwitcher.EquipAction(1, ItemID.INFERNAL_DEFENDER, "Avernic defender", "Wield", 2)
        );
        dispatcher.scheduleGearSwitch(client, humanizer, HelperHumanizationProfile.BALANCED, true, gear, () -> true);
        assertEquals(2, entries.size());
        assertEquals(ItemID.OSMUMTENS_FANG, entries.get(0).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, entries.get(1).getItemId());
        assertEquals(2, sleeps.size());

        entries.clear();
        dispatcher.scheduleInventoryAction(
                client, humanizer, HelperHumanizationProfile.OFF, 4, ItemID.SHARK, "Shark", "Eat", 2, 0, () -> true);
        assertEquals(1, entries.size());
        assertEquals("Eat", entries.get(0).getOption());
        assertEquals(InterfaceID.Inventory.ITEMS, entries.get(0).getParam1());

        entries.clear();
        dispatcher.scheduleSpellCast(
                client, humanizer, HelperHumanizationProfile.OFF,
                InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge", 0, () -> true);
        assertEquals(1, entries.size());
        assertEquals("Cast", entries.get(0).getOption());
        assertEquals(InterfaceID.MagicSpellbook.DEATH_CHARGE, entries.get(0).getParam1());

        // Spec orb resolution
        Widget orbsSpec = mock(Widget.class);
        when(orbsSpec.isHidden()).thenReturn(false);
        when(orbsSpec.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(orbsSpec);
        assertEquals(InterfaceID.Orbs.SPECBUTTON, HelperMicroAssistDispatcher.resolveSpecOrbComponentId(client));

        entries.clear();
        dispatcher.scheduleSpecOrbClick(
                client, null, humanizer, HelperHumanizationProfile.OFF, 0, () -> true, () -> true);
        assertEquals(1, entries.size());
        assertEquals(InterfaceID.Orbs.SPECBUTTON, entries.get(0).getParam1());

        // Nomap fallback
        when(orbsSpec.isHidden()).thenReturn(true);
        Widget nomapSpec = mock(Widget.class);
        when(nomapSpec.isHidden()).thenReturn(false);
        when(nomapSpec.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.OrbsNomap.SPECBUTTON)).thenReturn(nomapSpec);
        assertEquals(InterfaceID.OrbsNomap.SPECBUTTON, HelperMicroAssistDispatcher.resolveSpecOrbComponentId(client));

        // Immediate scattered inventory action
        ItemComposition comp = mock(ItemComposition.class);
        when(comp.getInventoryActions()).thenReturn(new String[]{"Eat"});
        when(client.getItemDefinition(ItemID.SHARK)).thenReturn(comp);
        entries.clear();
        assertTrue(dispatcher.invokeImmediateScatteredInventoryAction(
                client, humanizer, HelperHumanizationProfile.BALANCED,
                3, ItemID.SHARK, "Eat", "<col=ff9040>Shark</col>", 2));
        assertEquals(1, entries.size());
        assertEquals(3, entries.get(0).getParam0());

        // Paused supplier suppresses dispatch
        paused.set(true);
        entries.clear();
        dispatcher.scheduleGearSwitch(
                client, humanizer, HelperHumanizationProfile.OFF, false,
                Collections.singletonList(gear.get(0)), () -> true);
        assertTrue(entries.isEmpty());
    }

    @Test
    public void testHiddenInventoryTabDispatchesInClearSceneInsteadOfSidePanel()
    {
        Client client = mockClient(765, 503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);

        Widget sideMenu = mock(Widget.class);
        when(sideMenu.isHidden()).thenReturn(false);
        when(sideMenu.getBounds()).thenReturn(new Rectangle(548, 200, 217, 303));
        when(client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_MENU)).thenReturn(sideMenu);

        Widget invContainer = mock(Widget.class);
        when(invContainer.isHidden()).thenReturn(true);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        // Cursor is currently in the side panel -> must pick a clear 3D scene point away from x>=548
        dispatcher.setCursorPosSupplierForTest(() -> new Point(620, 340));
        dispatcher.scheduleInventoryAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                10, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", "Drink", 2, 0, () -> true);
        assertEquals(1, entries.size());
        Rectangle rect = rects.get(0);
        assertTrue("Expected clear scene click away from side panel, got x=" + rect.x, rect.x < 548);

        // Cursor already inside clear 3D scene -> reuse exact cursor coordinate (no jump)
        entries.clear();
        rects.clear();
        dispatcher.setCursorPosSupplierForTest(() -> new Point(250, 220));
        dispatcher.scheduleInventoryAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                10, ItemID._4DOSE2RESTORE, "Super restore(4)", "Drink", 2, 0, () -> true);
        assertEquals(1, entries.size());
        assertEquals(250, rects.get(0).x);
        assertEquals(220, rects.get(0).y);
    }

    @Test
    public void testVisibleInventoryTabClicksInsideLiveSlotBounds()
    {
        Client client = mockClient(765, 503);
        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        Rectangle expectedSlot0 = new Rectangle(563, 213, 32, 32);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getIndex()).thenReturn(0);
        when(slot0.getBounds()).thenReturn(expectedSlot0);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        dispatcher.scheduleInventoryAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                0, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", "Drink", 2, 0, () -> true);
        assertEquals(1, entries.size());
        Rectangle rect = rects.get(0);
        assertTrue(expectedSlot0.contains(rect.x, rect.y));
    }

    @Test
    public void testAsyncClientThreadMarshallingReResolvesShiftedSlotAndIsolatesSpellsFromConsumables() throws Exception
    {
        Client client = mockClient(765, 503);
        when(client.isClientThread()).thenReturn(false);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(-1, 0),
                new Item(-1, 0),
                new Item(ItemID._2DOSE2RESTORE, 1)
        });

        ItemComposition restoreComp = mock(ItemComposition.class);
        when(restoreComp.getName()).thenReturn("Super restore(2)");
        when(restoreComp.getInventoryActions()).thenReturn(new String[]{"Drink"});
        when(client.getItemDefinition(ItemID._2DOSE2RESTORE)).thenReturn(restoreComp);

        ClientThread clientThread = mock(ClientThread.class);
        AtomicInteger clientThreadCalls = new AtomicInteger(0);
        when(clientThread.runOnClientThreadOptional(any())).thenAnswer(invocation ->
        {
            clientThreadCalls.incrementAndGet();
            @SuppressWarnings("unchecked")
            Callable<Object> callable = invocation.getArgument(0);
            return Optional.ofNullable(callable.call());
        });

        CountDownLatch latch = new CountDownLatch(2);
        dispatcher.setSynchronousTestModeForTest(false);
        dispatcher.setQuickMenuInvokerForTest((entry, rect) ->
        {
            synchronized (entries)
            {
                entries.add(entry);
                rects.add(rect);
            }
            latch.countDown();
        });

        // Schedule a consumable (preferred slot 0, actually shifted to slot 2) and then immediately schedule a spell cast
        dispatcher.scheduleInventoryAction(
                client, clientThread, humanizer, HelperHumanizationProfile.OFF,
                0, ItemID._2DOSE2RESTORE, "Super restore(2)", "Drink", 2, 40, () -> true);
        dispatcher.scheduleSpellCast(
                client, clientThread, humanizer, HelperHumanizationProfile.OFF,
                InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON, "Resurrect Greater Skeleton", 10, () -> true);

        assertTrue("Expected both consumable and spell to execute without cancellation", latch.await(3, TimeUnit.SECONDS));
        assertTrue(clientThreadCalls.get() >= 2);
        assertTrue(entries.stream().anyMatch(e -> e.getItemId() == ItemID._2DOSE2RESTORE && e.getParam0() == 2));
        assertTrue(entries.stream().anyMatch(e -> e.getParam1() == InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON));

        // Item missing from live inventory -> aborted cleanly without invoking
        entries.clear();
        CountDownLatch missingLatch = new CountDownLatch(1);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.SHARK, 1)});
        dispatcher.setQuickMenuInvokerForTest((entry, rect) ->
        {
            synchronized (entries)
            {
                entries.add(entry);
            }
            missingLatch.countDown();
        });
        dispatcher.scheduleGearSwitch(
                client, clientThread, humanizer, HelperHumanizationProfile.OFF, false,
                Collections.singletonList(new HelperGearSwitcher.EquipAction(0, ItemID.OSMUMTENS_FANG, "Osmumten's fang", "Wield", 2)),
                () -> true);
        assertFalse("Missing item should not invoke click", missingLatch.await(150, TimeUnit.MILLISECONDS));
        assertTrue(entries.isEmpty());
    }

    @Test
    public void testScheduleEquipmentSlotActionVisibleHiddenAndEmptySlot()
    {
        Client client = mockClient(765, 503);
        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[14];
        for (int i = 0; i < wornItems.length; i++)
        {
            wornItems[i] = new Item(-1, 0);
        }
        wornItems[EquipmentInventorySlot.CAPE.getSlotIdx()] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        ItemComposition capeComp = mock(ItemComposition.class);
        when(capeComp.getName()).thenReturn("Fire cape");
        when(client.getItemDefinition(ItemID.TZHAAR_CAPE_FIRE)).thenReturn(capeComp);

        // 1. Visible Equipment tab slot widget -> click lands inside slot bounds
        Widget capeWidget = mock(Widget.class);
        Rectangle expectedSlotBounds = new Rectangle(580, 240, 32, 32);
        when(capeWidget.isHidden()).thenReturn(false);
        when(capeWidget.getBounds()).thenReturn(expectedSlotBounds);
        when(client.getWidget(InterfaceID.Wornitems.SLOT1)).thenReturn(capeWidget);

        dispatcher.scheduleEquipmentSlotAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                EquipmentInventorySlot.CAPE, InterfaceID.Wornitems.SLOT1, "Remove", 0, () -> true);
        assertEquals(1, entries.size());
        assertEquals(MenuAction.CC_OP, entries.get(0).getType());
        assertEquals(-1, entries.get(0).getParam0());
        assertEquals(InterfaceID.Wornitems.SLOT1, entries.get(0).getParam1());
        assertEquals(1, entries.get(0).getIdentifier());
        assertTrue(expectedSlotBounds.contains(rects.get(0).x, rects.get(0).y));

        // 2. Hidden Equipment tab -> click falls back to clear 3D scene (x < 548)
        entries.clear();
        rects.clear();
        when(capeWidget.isHidden()).thenReturn(true);
        dispatcher.scheduleEquipmentSlotAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                EquipmentInventorySlot.CAPE, InterfaceID.Wornitems.SLOT1, "Remove", 0, () -> true);
        assertEquals(1, entries.size());
        assertTrue("Hidden equipment tab must scatter in clear 3D scene, got x=" + rects.get(0).x, rects.get(0).x < 548);

        // 3. Empty equipment slot -> aborted cleanly with 0 invocations
        entries.clear();
        wornItems[EquipmentInventorySlot.BOOTS.getSlotIdx()] = new Item(-1, 0);
        dispatcher.scheduleEquipmentSlotAction(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                EquipmentInventorySlot.BOOTS, InterfaceID.Wornitems.SLOT10, "Remove", 0, () -> true);
        assertTrue(entries.isEmpty());

        // 4. Cancelled guard -> 0 invocations
        entries.clear();
        dispatcher.scheduleEquipmentSlotAction(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                EquipmentInventorySlot.CAPE, InterfaceID.Wornitems.SLOT1, "Remove", 0, () -> false);
        assertTrue(entries.isEmpty());

        // 5. Async cancellation via cancelEquipmentPending() prevents delayed click
        ClientThread clientThread = mock(ClientThread.class);
        when(clientThread.runOnClientThreadOptional(any())).thenAnswer(invocation ->
        {
            @SuppressWarnings("unchecked")
            Callable<Object> callable = invocation.getArgument(0);
            return Optional.ofNullable(callable.call());
        });
        dispatcher.setSynchronousTestModeForTest(false);
        entries.clear();
        dispatcher.scheduleEquipmentSlotAction(
                client, clientThread, humanizer, HelperHumanizationProfile.OFF,
                EquipmentInventorySlot.CAPE, ItemID.TZHAAR_CAPE_FIRE,
                InterfaceID.Wornitems.SLOT1, "Remove", 80, () -> true, () -> true);
        dispatcher.cancelEquipmentPending();
        try
        {
            Thread.sleep(130L);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
        assertTrue("Cancelled equipment action must not execute", entries.isEmpty());
    }

    @Test
    public void testPrayerToggleSetsExecutedAfterInvokeCleansLeakedTargetMenuAndRetriesOnce() throws Exception
    {
        Client client = mockClient(765, 503);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(0);
        AtomicBoolean executedDuringInvoke = new AtomicBoolean(true);
        java.util.concurrent.atomic.AtomicReference<AtomicBoolean> executedFlagRef = new java.util.concurrent.atomic.AtomicReference<>();
        AtomicInteger cleanerCalls = new AtomicInteger(0);

        java.lang.reflect.Field pendingField = HelperMicroAssistDispatcher.class.getDeclaredField("pendingOverhead");
        pendingField.setAccessible(true);
        @SuppressWarnings("unchecked")
        java.util.concurrent.atomic.AtomicReference<Object> pendingRef =
                (java.util.concurrent.atomic.AtomicReference<Object>) pendingField.get(dispatcher);

        dispatcher.setQuickMenuInvokerForTest((entry, rect) ->
        {
            if (entries.isEmpty())
            {
                try
                {
                    Object pending = pendingRef.get();
                    java.lang.reflect.Field execField = pending.getClass().getDeclaredField("executed");
                    execField.setAccessible(true);
                    AtomicBoolean flag = (AtomicBoolean) execField.get(pending);
                    executedFlagRef.set(flag);
                    executedDuringInvoke.set(flag.get());
                }
                catch (ReflectiveOperationException e)
                {
                    throw new RuntimeException(e);
                }
            }
            entries.add(entry);
        });
        // First invocation leaks targetMenu (returns true), second succeeds cleanly (returns false)
        dispatcher.setLeakedTargetMenuCleanerForTest(entry -> cleanerCalls.incrementAndGet() == 1);

        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                true, Rs2PrayerEnum.PROTECT_RANGE, true, false, 0, () -> true);

        assertFalse("executedFlag must still be false while quickMenuInvoker is running",
                executedDuringInvoke.get());
        assertNotNull(executedFlagRef.get());
        assertTrue("executedFlag must be true after executePrayerToggle completes",
                executedFlagRef.get().get());
        assertEquals("Leaked targetMenu must trigger exactly one retry", 2, entries.size());
        assertEquals(2, cleanerCalls.get());
    }

    @Test
    public void testHiddenPrayerAndSpellDispatchInSafeCornerMarginNotAtBossCursor()
    {
        Client client = mockClient(765, 503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit())).thenReturn(0);

        Widget sideMenu = mock(Widget.class);
        when(sideMenu.isHidden()).thenReturn(false);
        when(sideMenu.getBounds()).thenReturn(new Rectangle(548, 200, 217, 303));
        when(client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_MENU)).thenReturn(sideMenu);

        Widget piety = mock(Widget.class);
        when(piety.isHidden()).thenReturn(true);
        when(client.getWidget(Rs2PrayerEnum.PIETY.getIndex())).thenReturn(piety);

        Widget spell = mock(Widget.class);
        when(spell.isHidden()).thenReturn(true);
        when(client.getWidget(InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST)).thenReturn(spell);

        // Cursor hovers directly over the boss in center of clearScene
        dispatcher.setCursorPosSupplierForTest(() -> new Point(350, 220));

        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                false, Rs2PrayerEnum.PIETY, true, false, 0, () -> true);
        dispatcher.scheduleSpellCast(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, "Resurrect Greater Ghost", 0, () -> true);

        assertEquals(2, rects.size());
        for (Rectangle rect : rects)
        {
            assertTrue("Expected top-left corner margin X < 80, got " + rect.x, rect.x < 80);
            assertTrue("Expected top-left corner margin Y < 70, got " + rect.y, rect.y < 70);
            assertTrue("Must not click inside side panel", rect.x < 548);
            assertNotEquals("Must not reuse boss cursor position", new Point(350, 220), new Point(rect.x, rect.y));
        }
    }

    @Test
    public void testCancelNonUrgentFightPendingPreservesOverheadAndPostKill() throws Exception
    {
        Client client = mockClient(765, 503);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(0);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit())).thenReturn(0);
        when(client.getVarbitValue(Rs2PrayerEnum.RIGOUR.getVarbit())).thenReturn(1);
        dispatcher.setSynchronousTestModeForTest(false);

        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                true, Rs2PrayerEnum.PROTECT_MELEE, true, false, 5_000, () -> true);
        dispatcher.schedulePostKillPrayerDisable(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                Rs2PrayerEnum.RIGOUR, 5_000, () -> true);
        dispatcher.schedulePrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                false, Rs2PrayerEnum.PIETY, true, false, 5_000, () -> true);
        dispatcher.scheduleGearSwitch(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, true,
                Collections.singletonList(new HelperGearSwitcher.EquipAction(0, ItemID.ZOMBIE_AXE, "Zombie axe", "Wield", 2)),
                () -> true);
        dispatcher.scheduleInventoryAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                1, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", "Drink", 2, 5_000, () -> true);
        dispatcher.scheduleSpellCast(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, "Resurrect Greater Ghost", 5_000, () -> true);
        dispatcher.scheduleSpecOrbClick(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, 5_000, () -> true, () -> true);

        dispatcher.cancelNonUrgentFightPending();

        assertTrue("Urgent overhead must remain pending",
                dispatcher.isPendingOverheadFor(Rs2PrayerEnum.PROTECT_MELEE, true));
        assertFalse("Gear switch must be cancelled", dispatcher.isGearSwitchInFlight());
        for (String fieldName : Arrays.asList("offensiveFutures", "gearFutures", "consumableFutures", "spellFutures", "specFutures"))
        {
            java.lang.reflect.Field f = HelperMicroAssistDispatcher.class.getDeclaredField(fieldName);
            f.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<java.util.concurrent.ScheduledFuture<?>> list = (List<java.util.concurrent.ScheduledFuture<?>>) f.get(dispatcher);
            assertTrue(fieldName + " should be cleared after cancelNonUrgentFightPending", list.isEmpty());
        }
        java.lang.reflect.Field postKillField = HelperMicroAssistDispatcher.class.getDeclaredField("postKillFutures");
        postKillField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<java.util.concurrent.ScheduledFuture<?>> postKillList = (List<java.util.concurrent.ScheduledFuture<?>>) postKillField.get(dispatcher);
        assertEquals("Post-kill disable must remain scheduled", 1, postKillList.size());
        assertFalse(postKillList.get(0).isDone());
    }

    @Test
    public void testLeakedTargetMenuCleanerRunsForNonPrayerLanes()
    {
        Client client = mockClient(765, 503);
        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[14];
        Arrays.fill(wornItems, new Item(-1, 0));
        wornItems[EquipmentInventorySlot.CAPE.getSlotIdx()] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        ItemComposition capeComp = mock(ItemComposition.class);
        when(capeComp.getName()).thenReturn("Fire cape");
        when(client.getItemDefinition(ItemID.TZHAAR_CAPE_FIRE)).thenReturn(capeComp);

        ItemComposition sharkComp = mock(ItemComposition.class);
        when(sharkComp.getInventoryActions()).thenReturn(new String[]{"Eat"});
        when(client.getItemDefinition(ItemID.SHARK)).thenReturn(sharkComp);

        Widget orbsSpec = mock(Widget.class);
        when(orbsSpec.isHidden()).thenReturn(false);
        when(orbsSpec.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(orbsSpec);

        AtomicInteger cleanerCalls = new AtomicInteger(0);
        dispatcher.setLeakedTargetMenuCleanerForTest(entry ->
        {
            cleanerCalls.incrementAndGet();
            return false;
        });

        dispatcher.scheduleGearSwitch(
                client, null, humanizer, HelperHumanizationProfile.OFF, false,
                Collections.singletonList(new HelperGearSwitcher.EquipAction(0, ItemID.ZOMBIE_AXE, "Zombie axe", "Wield", 2)),
                () -> true);
        dispatcher.scheduleInventoryAction(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                1, ItemID.SHARK, "Shark", "Eat", 2, 0, () -> true);
        dispatcher.scheduleSpellCast(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, "Resurrect Greater Ghost", 0, () -> true);
        dispatcher.scheduleEquipmentSlotAction(
                client, null, humanizer, HelperHumanizationProfile.OFF,
                EquipmentInventorySlot.CAPE, InterfaceID.Wornitems.SLOT1, "Remove", 0, () -> true);
        dispatcher.scheduleSpecOrbClick(
                client, null, humanizer, HelperHumanizationProfile.OFF, 0, () -> true, () -> true);
        dispatcher.invokeImmediateScatteredInventoryAction(
                client, humanizer, HelperHumanizationProfile.OFF,
                1, ItemID.SHARK, "Eat", "<col=ff9040>Shark</col>", 2);

        assertEquals("All 6 non-prayer lanes must route through invokeQuickAndCleanLeakedMenu", 6, cleanerCalls.get());
        assertEquals(6, entries.size());
    }
}
