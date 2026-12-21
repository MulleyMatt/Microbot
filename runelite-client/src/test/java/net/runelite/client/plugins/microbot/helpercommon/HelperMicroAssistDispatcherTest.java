package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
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
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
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
        assertFalse(dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));
        assertTrue(dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_MELEE));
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
}
