package net.runelite.client.plugins.microbot.doom;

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
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class DoomHumanizerTest
{
    @Test
    public void testOffProfileReturnsZeroDelays()
    {
        DoomHumanizer humanizer = new DoomHumanizer(new Random(42L), () -> 1_000_000L);
        assertEquals(0, humanizer.sampleOverheadPrayerDelayMs(HelperHumanizationProfile.OFF, 45, false));
        assertEquals(0, humanizer.sampleOverheadPrayerDelayMs(HelperHumanizationProfile.OFF, 45, true));
        assertEquals(0, humanizer.sampleOffensivePrayerDelayMs(HelperHumanizationProfile.OFF));
        assertEquals(0, humanizer.samplePostKillPrayerDisableDelayMs(HelperHumanizationProfile.OFF, 1));
        assertEquals(0, humanizer.sampleGearSwitchDelayMs(HelperHumanizationProfile.OFF, true, false));
        assertEquals(0, humanizer.sampleGearInterItemDelayMs(HelperHumanizationProfile.OFF, false));
        assertEquals(0, humanizer.sampleSpecOrbDelayMs(HelperHumanizationProfile.OFF));
    }

    @Test
    public void testOverheadPrayerDelaysRespectUrgentOrbBudgetWithoutEdgePileUp()
    {
        DoomHumanizer humanizer = new DoomHumanizer(new Random(1337L), () -> 1_000_000L);
        humanizer.onDelveStart(HelperHumanizationProfile.BALANCED);

        for (HelperHumanizationProfile profile : new HelperHumanizationProfile[]{
                HelperHumanizationProfile.FAST,
                HelperHumanizationProfile.BALANCED,
                HelperHumanizationProfile.CAREFUL})
        {
            Set<Integer> distinctUrgent = new HashSet<>();
            for (int i = 0; i < 200; i++)
            {
                int d20 = humanizer.sampleOverheadPrayerDelayMs(profile, 20, false);
                assertTrue("20-cycle delay must stay within urgent budget: " + d20, d20 >= 10 && d20 <= 35);
                distinctUrgent.add(d20);

                int d32 = humanizer.sampleOverheadPrayerDelayMs(profile, 32, false);
                assertTrue("32-cycle delay must stay within 1-tick budget: " + d32, d32 >= 10 && d32 <= 65);

                int d90 = humanizer.sampleOverheadPrayerDelayMs(profile, 90, false);
                assertTrue("90-cycle delay must stay in profile range: " + d90, d90 >= 25 && d90 <= 215);
            }
            assertTrue("Urgent orb delays should not pile up on one constant for " + profile,
                    distinctUrgent.size() >= 6);
        }
    }

    @Test
    public void testScatteredClickPointsNeverRepeatConsecutivelyAndStayInsideWidget()
    {
        DoomHumanizer humanizer = new DoomHumanizer(new Random(99L), () -> 5_000_000L);
        Rectangle prayerRect = new Rectangle(600, 320, 34, 34);
        Rectangle invSlotRect = new Rectangle(580, 260, 36, 32);
        Point cursor = new Point(520, 300);

        verifyNonRepeatingScatter(humanizer, prayerRect, "prayer:PROTECT_MAGIC", cursor, 25);
        verifyNonRepeatingScatter(humanizer, invSlotRect, "inv:0", cursor, 25);

        // Ensure fallback rectangles can never be produced even near (0,0) or tiny slots
        for (int x = 0; x <= 5; x++)
        {
            for (int y = 0; y <= 5; y++)
            {
                Rectangle tiny = new Rectangle(x, y, 6, 6);
                Point pt = humanizer.sampleScatteredClickPoint(tiny, "edge:" + x + ":" + y, cursor, HelperHumanizationProfile.BALANCED);
                Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(pt, 765, 503);
                assertFalse("Click rect must never trigger Rs2UiHelper fallback check: " + clickRect,
                        Rs2UiHelper.isFallbackRectangle(clickRect));
            }
        }
    }

    private static void verifyNonRepeatingScatter(
            DoomHumanizer humanizer,
            Rectangle bounds,
            String key,
            Point cursor,
            int minDistinct)
    {
        Set<Point> distinct = new HashSet<>();
        Point prev = null;
        for (int i = 0; i < 100; i++)
        {
            Point pt = humanizer.sampleScatteredClickPoint(bounds, key, cursor, HelperHumanizationProfile.BALANCED);
            assertNotNull(pt);
            assertTrue("Point x outside safe inset widget bounds: " + pt,
                    pt.getX() >= bounds.x + 2 && pt.getX() < bounds.x + bounds.width - 2);
            assertTrue("Point y outside safe inset widget bounds: " + pt,
                    pt.getY() >= bounds.y + 2 && pt.getY() < bounds.y + bounds.height - 2);

            if (prev != null)
            {
                assertNotEquals("Consecutive click must never hit same pixel", prev, pt);
                assertTrue("Consecutive clicks too close: dist=" + HelperHumanizer.distanceBetween(prev, pt),
                        HelperHumanizer.distanceBetween(prev, pt) >= 3.5 - 1e-6);
            }

            Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(pt, 1000, 700);
            assertFalse(Rs2UiHelper.isFallbackRectangle(clickRect));
            distinct.add(pt);
            prev = pt;
        }
        assertTrue("Expected wide pixel scatter (>= " + minDistinct + "), got " + distinct.size(),
                distinct.size() >= minDistinct);
    }

    @Test
    public void testHiddenWidgetBoundsFallbackUsesCachedAndEstimatedSidePanel()
    {
        Client client = mock(Client.class);
        when(client.getCanvasWidth()).thenReturn(800);
        when(client.getCanvasHeight()).thenReturn(600);

        Widget protectMagic = mock(Widget.class);
        Rectangle livePrayerBounds = new Rectangle(612, 315, 34, 34);
        when(protectMagic.isHidden()).thenReturn(false);
        when(protectMagic.getBounds()).thenReturn(livePrayerBounds);
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MAGIC.getIndex())).thenReturn(protectMagic);

        Widget invContainer = mock(Widget.class);
        when(invContainer.isHidden()).thenReturn(true);
        Widget hiddenSlot0 = mock(Widget.class);
        when(hiddenSlot0.isHidden()).thenReturn(true);
        when(hiddenSlot0.getBounds()).thenReturn(new Rectangle(1, 1, 1, 1));
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{hiddenSlot0});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        DoomHumanizedInput input = new DoomHumanizedInput();
        input.refreshWidgetBoundsCache(client);

        // Now Prayer widget is hidden with stale (0,0) bounds -> cached live bounds must be returned
        when(protectMagic.isHidden()).thenReturn(true);
        when(protectMagic.getBounds()).thenReturn(new Rectangle(0, 0, 0, 0));
        Rectangle resolvedPrayer = input.resolvePrayerWidgetBounds(client, Rs2PrayerEnum.PROTECT_MAGIC);
        assertEquals(livePrayerBounds, resolvedPrayer);

        // Inventory slot 0 never cached -> falls back to side-panel grid estimate, never (1, 1)
        Rectangle resolvedInv0 = input.resolveInventorySlotBounds(client, 0);
        assertFalse(Rs2UiHelper.isFallbackRectangle(resolvedInv0));
        assertTrue(resolvedInv0.width >= 20 && resolvedInv0.height >= 20);
        assertTrue(resolvedInv0.x >= 2 && resolvedInv0.y >= 2);
    }

    @Test
    public void testHumanizedPrayerAndMultiItemGearSwitchSynchronousExecution()
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.getCanvasWidth()).thenReturn(800);
        when(client.getCanvasHeight()).thenReturn(600);

        AtomicBoolean magicActive = new AtomicBoolean(false);
        when(client.isPrayerActive(net.runelite.api.Prayer.PROTECT_FROM_MAGIC)).thenAnswer(i -> magicActive.get());
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenAnswer(i -> magicActive.get() ? 1 : 0);

        Widget prayWidget = mock(Widget.class);
        when(prayWidget.isHidden()).thenReturn(false);
        when(prayWidget.getBounds()).thenReturn(new Rectangle(610, 320, 34, 34));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MAGIC.getIndex())).thenReturn(prayWidget);

        Widget invContainer = mock(Widget.class);
        when(invContainer.isHidden()).thenReturn(false);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(575, 220, 36, 32));
        when(slot0.getActions()).thenReturn(new String[]{null, "Wield"});
        Widget slot1 = mock(Widget.class);
        when(slot1.isHidden()).thenReturn(false);
        when(slot1.getBounds()).thenReturn(new Rectangle(617, 220, 36, 32));
        when(slot1.getActions()).thenReturn(new String[]{null, "Wear"});
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0, slot1});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        ItemContainer inv = mock(ItemContainer.class);
        Item[] invItems = new Item[]{
                new Item(ItemID.DARKLIGHT, 1),
                new Item(ItemID.INFERNAL_DEFENDER, 1)
        };
        when(inv.getItems()).thenReturn(invItems);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        ItemContainer worn = mock(ItemContainer.class);
        Item[] wornItems = new Item[EquipmentInventorySlot.SHIELD.getSlotIdx() + 1];
        wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.SCORCHING_BOW, 1);
        when(worn.getItems()).thenReturn(wornItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

        ItemComposition darklightComp = mock(ItemComposition.class);
        when(darklightComp.getName()).thenReturn("Darklight");
        when(client.getItemDefinition(ItemID.DARKLIGHT)).thenReturn(darklightComp);

        ItemComposition defComp = mock(ItemComposition.class);
        when(defComp.getName()).thenReturn("Infernal defender");
        when(client.getItemDefinition(ItemID.INFERNAL_DEFENDER)).thenReturn(defComp);

        DoomHumanizer humanizer = new DoomHumanizer(new Random(2026L), () -> 1_000_000L);
        DoomHumanizedInput input = new DoomHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setCursorPosSupplierForTest(() -> new Point(450, 280));

        List<Long> recordedSleeps = new ArrayList<>();
        List<NewMenuEntry> entries = new ArrayList<>();
        List<Rectangle> clickRects = new ArrayList<>();
        input.setSleeperForTest(recordedSleeps::add);
        input.setQuickMenuInvokerForTest((entry, rect) -> {
            entries.add(entry);
            clickRects.add(rect);
        });

        // 1. If prayer is already active by the time the timer fires (e.g. player clicked manually), skip clicking
        magicActive.set(true);
        input.scheduleOverheadPrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                Rs2PrayerEnum.PROTECT_MAGIC, true, 75, () -> true);
        assertEquals(Arrays.asList(75L), recordedSleeps);
        assertTrue(entries.isEmpty());

        // 2. When prayer is off, fires once with scattered non-fallback rectangle inside prayer widget
        recordedSleeps.clear();
        magicActive.set(false);
        input.scheduleOverheadPrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                Rs2PrayerEnum.PROTECT_MAGIC, true, 64, () -> true);
        assertEquals(1, entries.size());
        assertEquals(MenuAction.CC_OP, entries.get(0).getType());
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC.getIndex(), entries.get(0).getParam1());
        assertFalse(Rs2UiHelper.isFallbackRectangle(clickRects.get(0)));
        assertTrue(prayWidget.getBounds().contains(clickRects.get(0).x, clickRects.get(0).y));

        // 3. Multi-item gear switch sleeps initial delay + inter-item gap and scatters inside each slot
        recordedSleeps.clear();
        entries.clear();
        clickRects.clear();
        List<DoomGearSwitcher.EquipAction> switchActions = Arrays.asList(
                new DoomGearSwitcher.EquipAction(0, ItemID.DARKLIGHT, "Darklight", "Wield", 2),
                new DoomGearSwitcher.EquipAction(1, ItemID.INFERNAL_DEFENDER, "Infernal defender", "Wear", 2)
        );
        input.scheduleGearSwitch(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                DoomGearSwitcher.GearRole.MELEE_PUNISH, switchActions, 85, () -> true, () -> false);

        assertEquals(2, entries.size());
        assertEquals(ItemID.DARKLIGHT, entries.get(0).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, entries.get(1).getItemId());
        assertEquals(2, recordedSleeps.size());
        assertEquals(85L, recordedSleeps.get(0).longValue());
        assertTrue("Inter-item gap must be positive: " + recordedSleeps.get(1),
                recordedSleeps.get(1) >= 18L && recordedSleeps.get(1) <= 105L);
        assertTrue(slot0.getBounds().contains(clickRects.get(0).x, clickRects.get(0).y));
        assertTrue(slot1.getBounds().contains(clickRects.get(1).x, clickRects.get(1).y));
        assertFalse(Rs2UiHelper.isFallbackRectangle(clickRects.get(0)));
        assertFalse(Rs2UiHelper.isFallbackRectangle(clickRects.get(1)));

        // 4. Asynchronous superseding check: unexecuted pending overhead click reports true when replaced
        input.setSynchronousTestModeForTest(false);
        AtomicLong genBefore = new AtomicLong(0L);
        assertFalse(input.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));
        input.scheduleOverheadPrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                Rs2PrayerEnum.PROTECT_MAGIC, true, 5_000, () -> true);
        assertTrue(input.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));
        assertFalse(input.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));
        input.shutdown();
    }

    @Test
    public void testPendingOverheadStatusDroppedClickDetectionAndSerializedConsumableWidgetActions()
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getCanvasWidth()).thenReturn(1252);
        when(client.getCanvasHeight()).thenReturn(792);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.isPrayerActive(net.runelite.api.Prayer.PROTECT_FROM_MAGIC)).thenReturn(false);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenReturn(0);

        Widget prayWidget = mock(Widget.class);
        when(prayWidget.isHidden()).thenReturn(false);
        when(prayWidget.getBounds()).thenReturn(new Rectangle(620, 420, 34, 34));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MAGIC.getIndex())).thenReturn(prayWidget);

        Widget deathChargeWidget = mock(Widget.class);
        when(deathChargeWidget.isHidden()).thenReturn(false);
        when(deathChargeWidget.getBounds()).thenReturn(new Rectangle(640, 460, 26, 26));
        when(client.getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE)).thenReturn(deathChargeWidget);

        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        Widget slot1 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(560, 450, 32, 32));
        when(slot0.getActions()).thenReturn(new String[]{null, "Eat"});
        when(slot1.isHidden()).thenReturn(false);
        when(slot1.getBounds()).thenReturn(new Rectangle(602, 450, 32, 32));
        when(slot1.getActions()).thenReturn(new String[]{null, "Drink"});
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0, slot1});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.ANGLERFISH, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1)
        });
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        DoomHumanizer humanizer = new DoomHumanizer(new Random(99L), () -> 1_000_000L);
        DoomHumanizedInput input = new DoomHumanizedInput();
        input.setPausedSupplierForTest(() -> false);
        input.setCursorPosSupplierForTest(() -> new Point(500, 300));

        // 1. Pending status stays true until cancelled or executed
        input.setSynchronousTestModeForTest(false);
        assertFalse(input.isOverheadSwitchPending());
        input.scheduleOverheadPrayerToggle(
                client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                Rs2PrayerEnum.PROTECT_MAGIC, true, 5_000, () -> true);
        assertTrue(input.isOverheadSwitchPending());
        assertTrue(input.isOverheadSwitchPendingFor(Rs2PrayerEnum.PROTECT_MAGIC));
        assertFalse(input.isOverheadSwitchPendingFor(Rs2PrayerEnum.PROTECT_MELEE));
        input.cancelFightPending();
        assertFalse(input.isOverheadSwitchPending());

        // 2. Dropped click detection clears matching stale Microbot.targetMenu and queues retry
        input.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        net.runelite.api.MenuEntry prevTarget = net.runelite.client.plugins.microbot.Microbot.targetMenu;
        try
        {
            input.setQuickMenuInvokerForTest((entry, rect) -> {
                dispatched.add(entry);
                net.runelite.client.plugins.microbot.Microbot.targetMenu = entry;
            });
            input.scheduleOverheadPrayerToggle(
                    client, null, humanizer, HelperHumanizationProfile.BALANCED, false,
                    Rs2PrayerEnum.PROTECT_MAGIC, true, 0, () -> true);
            assertEquals(1, dispatched.size());
            assertTrue(net.runelite.client.plugins.microbot.Microbot.targetMenu == null);
            assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, input.pollDroppedOverheadRetry());
            assertTrue(input.pollDroppedOverheadRetry() == null);
            assertFalse(input.isOverheadSwitchPending());
        }
        finally
        {
            net.runelite.client.plugins.microbot.Microbot.targetMenu = prevTarget;
        }

        // 3. Serialized consumable actions do not cancel each other (combo eat FIFO) + widget action works
        dispatched.clear();
        input.setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));
        input.scheduleConsumableAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                0, ItemID.ANGLERFISH, "Eat", "<col=ff9040>Anglerfish</col>", 2, () -> true, () -> true);
        input.scheduleConsumableAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                1, ItemID._4DOSEPOTIONOFSARADOMIN, "Drink", "<col=ff9040>Saradomin brew(4)</col>", 2, () -> true, () -> true);
        input.scheduleWidgetAction(
                client, null, humanizer, HelperHumanizationProfile.BALANCED,
                InterfaceID.MagicSpellbook.DEATH_CHARGE, 1, "Cast", "<col=00ff00>Death Charge</col>", () -> true, () -> true);

        assertEquals(3, dispatched.size());
        assertEquals(ItemID.ANGLERFISH, dispatched.get(0).getItemId());
        assertEquals(ItemID._4DOSEPOTIONOFSARADOMIN, dispatched.get(1).getItemId());
        assertEquals(InterfaceID.MagicSpellbook.DEATH_CHARGE, dispatched.get(2).getParam1());
        input.shutdown();
    }
}
