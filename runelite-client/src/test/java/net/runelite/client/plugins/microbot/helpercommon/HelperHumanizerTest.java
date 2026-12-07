package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import org.junit.Test;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperHumanizerTest
{
    @Test
    public void testPersonalityDeterminismAndWeeklyDrift()
    {
        AtomicLong clock = new AtomicLong(1_000_000L);
        HelperHumanizer humanizer = new HelperHumanizer(new Random(42L), clock::get);

        HelperHumanizer.AccountPersonality p1 = humanizer.derivePersonality("KnightThief");
        HelperHumanizer.AccountPersonality p2 = humanizer.derivePersonality("knightthief ");
        assertEquals(p1, p2);
        assertTrue(p1.getReactionBias() >= 0.92 && p1.getReactionBias() <= 1.08);

        HelperHumanizer.AccountPersonality other = humanizer.derivePersonality("DifferentPlayer");
        assertNotEquals(p1.getAimBiasX(), other.getAimBiasX(), 0.0001);

        // Advancing clock by 2 weeks preserves stable traits and gently drifts mutable habits
        clock.addAndGet(14L * 24L * 3600L * 1000L);
        HelperHumanizer.AccountPersonality twoWeeksLater = humanizer.derivePersonality("KnightThief");
        assertEquals(p1.getPreferredHomeTab(), twoWeeksLater.getPreferredHomeTab());
        assertEquals(p1.getInventoryOrderStyle(), twoWeeksLater.getInventoryOrderStyle());
        assertNotEquals(p1.getSigmaMultiplier(), twoWeeksLater.getSigmaMultiplier(), 0.00001);
    }

    @Test
    public void testAttentionWaveFatigueRecoveryAndWarmupDecay()
    {
        AtomicLong clock = new AtomicLong(10_000L);
        HelperHumanizer humanizer = new HelperHumanizer(new Random(9L), clock::get);
        humanizer.onSessionStart();

        double initialWarmup = humanizer.getWarmupMultiplier(HelperHumanizationProfile.BALANCED);
        assertTrue("Expected initial warm-up slowdown > 1.03", initialWarmup > 1.03);
        assertEquals(1.0, humanizer.getFatigueMultiplier(HelperHumanizationProfile.BALANCED), 0.0001);

        // Advance 90 minutes -> +6% fatigue slowdown on BALANCED
        clock.addAndGet(90L * 60_000L);
        assertEquals(1.06, humanizer.getFatigueMultiplier(HelperHumanizationProfile.BALANCED), 0.002);
        for (int i = 0; i < 6; i++)
        {
            humanizer.recordCompletedCycle();
        }
        assertTrue(humanizer.getWarmupMultiplier(HelperHumanizationProfile.BALANCED) < 1.01);

        // Rest recovery reduces accumulated fatigue
        double tired = humanizer.getFatigueMultiplier(HelperHumanizationProfile.BALANCED);
        humanizer.recordRestRecovery(120_000L);
        double rested = humanizer.getFatigueMultiplier(HelperHumanizationProfile.BALANCED);
        assertTrue(rested < tired);

        // Smooth continuous attention wave stays within reflective bounds
        double prev = humanizer.getAttentionMultiplier();
        for (int tick = 1; tick <= 60; tick++)
        {
            humanizer.onActivityTick(tick, HelperHumanizationProfile.BALANCED);
            double cur = humanizer.getAttentionMultiplier();
            assertTrue(cur >= 0.90 && cur <= 1.18);
            assertTrue(Math.abs(cur - prev) <= 0.05);
            prev = cur;
        }
    }

    @Test
    public void testZeroEdgePileUpForLogNormalAndTargetCenteredSamples()
    {
        HelperHumanizer humanizer = new HelperHumanizer(new Random(2026L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("CadenceTester");

        int n = 50_000;
        Map<Integer, Integer> genericCounts = new HashMap<>();
        Map<Integer, Integer> targetedCounts = new HashMap<>();
        double targetSum = 0.0;

        for (int i = 0; i < n; i++)
        {
            int g = humanizer.sampleLogNormalMs(130, 280, 1.0);
            assertTrue(g >= 130 && g <= 280);
            genericCounts.merge(g, 1, Integer::sum);

            int t = humanizer.sampleLogNormalAroundTargetMs(160, 205, 184.0, 10.0 / 184.0, 1.0);
            assertTrue(t >= 160 && t <= 205);
            targetedCounts.merge(t, 1, Integer::sum);
            targetSum += t;
        }

        assertTrue("Edge 130ms pile-up too high", genericCounts.getOrDefault(130, 0) / (double) n <= 0.012);
        assertTrue("Edge 280ms pile-up too high", genericCounts.getOrDefault(280, 0) / (double) n <= 0.012);

        double targetMean = targetSum / n;
        assertTrue("Target mean should stay centered near 184ms, was " + targetMean,
                targetMean >= 180.0 && targetMean <= 189.0);
        assertTrue("Target min edge 160ms pile-up too high", targetedCounts.getOrDefault(160, 0) / (double) n <= 0.025);
        assertTrue("Target max edge 205ms pile-up too high", targetedCounts.getOrDefault(205, 0) / (double) n <= 0.025);
    }

    @Test
    public void testMicroDriftPointInShapeStaysInsideAndShifts()
    {
        HelperHumanizer humanizer = new HelperHumanizer(new Random(55L), () -> 1_000_000L);
        Polygon diamond = new Polygon(new int[]{250, 300, 250, 200}, new int[]{100, 150, 200, 150}, 4);
        Rectangle viewport = new Rectangle(0, 0, 765, 503);

        Point start = new Point(250, 150);
        assertEquals(start, humanizer.sampleMicroDriftPointInShape(start, diamond, viewport, 2.5, HelperHumanizationProfile.OFF));

        Point cur = start;
        Set<Point> visited = new HashSet<>();
        visited.add(cur);
        for (int i = 0; i < 40; i++)
        {
            Point next = humanizer.sampleMicroDriftPointInShape(cur, diamond, viewport, 2.5, HelperHumanizationProfile.BALANCED);
            assertNotNull(next);
            assertTrue("Drifted point escaped convex hull: " + next, diamond.contains(next.getX(), next.getY()));
            assertTrue(viewport.contains(next.getX(), next.getY()));
            visited.add(next);
            cur = next;
        }
        assertTrue("Expected micro-drift to explore multiple pixels, saw " + visited.size(), visited.size() > 5);
    }

    @Test
    public void testStickyHabitWeightedShuffleFuzzThresholdAndSlotSelection()
    {
        HelperHumanizer humanizer = new HelperHumanizer(new Random(77L), () -> 1_000_000L);

        HelperHumanizer.StickyHabit habit = new HelperHumanizer.StickyHabit();
        int same = 0;
        boolean prev = habit.next(humanizer.getRandom(), 0.55, 0.88);
        for (int i = 0; i < 400; i++)
        {
            boolean cur = habit.next(humanizer.getRandom(), 0.55, 0.88);
            if (cur == prev)
            {
                same++;
            }
            prev = cur;
        }
        assertTrue("Expected sticky Markov streaks > 75%, got " + same + "/400", same > 300);

        List<String> items = Arrays.asList("A", "B", "C");
        assertEquals(items, humanizer.weightedShuffle(items, new double[]{3.0, 2.0, 1.0}, HelperHumanizationProfile.OFF));
        Set<String> firsts = new HashSet<>();
        for (int i = 0; i < 60; i++)
        {
            List<String> shuffled = humanizer.weightedShuffle(items, new double[]{2.0, 1.8, 1.2}, HelperHumanizationProfile.BALANCED);
            assertEquals(3, shuffled.size());
            firsts.add(shuffled.get(0));
        }
        assertTrue(firsts.size() >= 2);

        assertEquals(50, humanizer.fuzzThreshold(50, 3, 5, 7, 10, 95, HelperHumanizationProfile.OFF));
        for (int i = 0; i < 50; i++)
        {
            int fuzzed = humanizer.fuzzThreshold(50, 3, 5, 7, 10, 95, HelperHumanizationProfile.CAREFUL);
            assertTrue(fuzzed >= 43 && fuzzed <= 57);
        }

        List<Integer> slots = Arrays.asList(0, 5, 19, 27);
        assertEquals(0, humanizer.selectNaturalInventorySlot(slots, null, null, HelperHumanizationProfile.OFF));
        Map<Integer, Point> centers = HelperHumanizer.buildDefaultInventorySlotCenters(null);
        int selected = humanizer.selectNaturalInventorySlot(slots, centers, centers.get(27), HelperHumanizationProfile.BALANCED);
        assertTrue(slots.contains(selected));
    }

    @Test
    public void testHelperHumanizedInputTabSwitchingHooksFinallyAndGlances() throws Exception
    {
        HelperHumanizedInput input = new HelperHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);

        AtomicInteger currentTab = new AtomicInteger(InterfaceTab.INVENTORY.getVarcIntIndex());
        input.setTabIndexReaderForTest(c -> currentTab.get());
        when(client.getVarbitValue(InterfaceTab.MAGIC.getHotkeyVarbit())).thenReturn(6); // F6
        when(client.getVarbitValue(InterfaceTab.SKILLS.getHotkeyVarbit())).thenReturn(2); // F2
        when(client.getVarbitValue(InterfaceTab.INVENTORY.getHotkeyVarbit())).thenReturn(13); // ESC

        Widget spellWidget = mock(Widget.class);
        when(spellWidget.isHidden()).thenReturn(false);
        when(spellWidget.getBounds()).thenReturn(new Rectangle(620, 310, 24, 24));
        when(client.getWidget(InterfaceID.MagicSpellbook.SHADOW_VEIL)).thenReturn(spellWidget);

        // Forbidden hotkey collision on F6 falls back to STONE6
        Widget stone6 = mock(Widget.class);
        when(stone6.isHidden()).thenReturn(false);
        when(stone6.getBounds()).thenReturn(new Rectangle(710, 175, 26, 30));
        when(client.getWidget(InterfaceID.ToplevelOsrsStretch.STONE6)).thenReturn(stone6);

        List<Integer> keys = new ArrayList<>();
        List<Point> rawClicks = new ArrayList<>();
        List<NewMenuEntry> menuClicks = new ArrayList<>();
        input.setKeyPresserForTest(k -> {
            keys.add(k);
            if (k == KeyEvent.VK_F6)
            {
                currentTab.set(InterfaceTab.MAGIC.getVarcIntIndex());
            }
            else if (k == KeyEvent.VK_F2)
            {
                currentTab.set(InterfaceTab.SKILLS.getVarcIntIndex());
            }
            else if (k == KeyEvent.VK_ESCAPE)
            {
                currentTab.set(InterfaceTab.INVENTORY.getVarcIntIndex());
            }
        });
        input.setRawPointClickerForTest(pt -> {
            rawClicks.add(pt);
            currentTab.set(InterfaceTab.MAGIC.getVarcIntIndex());
        });
        input.setMenuInvokerForTest((e, b) -> menuClicks.add(e));

        HelperHumanizer humanizer = new HelperHumanizer(new Random(33L), () -> 1_000_000L);
        AtomicBoolean afterHookRan = new AtomicBoolean(false);
        AtomicBoolean finallyRan = new AtomicBoolean(false);

        input.scheduleSpellCast(
                client, null, HelperHumanizationProfile.BALANCED, KeyEvent.VK_F6, humanizer,
                InterfaceID.MagicSpellbook.SHADOW_VEIL, "Shadow Veil", 0, false, () -> true,
                () -> afterHookRan.set(true), () -> finallyRan.set(true));

        assertTrue("Collision with forbidden F6 must click STONE6 instead of pressing F6", keys.isEmpty());
        assertEquals(1, rawClicks.size());
        assertEquals(1, menuClicks.size());
        assertTrue(afterHookRan.get());
        assertTrue(finallyRan.get());

        // Early guard abort still runs onFinally and skips afterClickHook
        afterHookRan.set(false);
        finallyRan.set(false);
        menuClicks.clear();
        input.scheduleSpellCast(
                client, null, HelperHumanizationProfile.BALANCED, -1, humanizer,
                InterfaceID.MagicSpellbook.SHADOW_VEIL, "Shadow Veil", 0, false, () -> false,
                () -> afterHookRan.set(true), () -> finallyRan.set(true));
        assertTrue(menuClicks.isEmpty());
        assertFalse(afterHookRan.get());
        assertTrue("onFinally must run even when guard rejects", finallyRan.get());

        // Empty-slot misclick + shift-drop + harmless tab glance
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
        when(slot0.getActions()).thenReturn(new String[]{"Eat", null, null, null, null, null, "Drop"});
        Widget slot1Empty = mock(Widget.class);
        when(slot1Empty.isHidden()).thenReturn(false);
        when(slot1Empty.getBounds()).thenReturn(new Rectangle(612, 210, 32, 32));
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0, slot1Empty});

        currentTab.set(InterfaceTab.INVENTORY.getVarcIntIndex());
        List<String> shiftTrace = new ArrayList<>();
        input.setShiftActionsForTest(() -> shiftTrace.add("DOWN"), () -> shiftTrace.add("UP"));
        input.setMenuInvokerForTest((e, b) -> shiftTrace.add(e.getOption()));
        input.scheduleInventoryAction(
                client, null, HelperHumanizationProfile.BALANCED, -1, humanizer, false,
                0, ItemID.MONKFISH, "Drop", 7, 0, false, false, () -> true);
        assertEquals(Arrays.asList("DOWN", "Drop", "UP"), shiftTrace);

        keys.clear();
        AtomicBoolean glanceDone = new AtomicBoolean(false);
        input.scheduleHarmlessTabGlance(
                client, null, HelperHumanizationProfile.BALANCED, -1, humanizer,
                InterfaceTab.SKILLS, InterfaceTab.INVENTORY, 0, () -> true,
                () -> glanceDone.set(true), null);
        assertEquals(Arrays.asList(KeyEvent.VK_F2, KeyEvent.VK_ESCAPE), keys);
        assertTrue(glanceDone.get());

        // Async cancellation executes 0 actions
        HelperHumanizedInput asyncInput = new HelperHumanizedInput("test-async");
        asyncInput.setPausedSupplierForTest(() -> false);
        AtomicInteger asyncClicks = new AtomicInteger(0);
        asyncInput.setMenuInvokerForTest((e, b) -> asyncClicks.incrementAndGet());
        asyncInput.scheduleSpellCast(
                client, null, HelperHumanizationProfile.BALANCED, -1, humanizer,
                InterfaceID.MagicSpellbook.SHADOW_VEIL, "Shadow Veil", 120, () -> true);
        asyncInput.cancelPending(false);
        Thread.sleep(160L);
        assertEquals(0, asyncClicks.get());
        asyncInput.shutdown();
    }
}
