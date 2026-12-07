package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.Keybind;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class VardorvisHumanizerTest
{
    @Test
    public void testAccountPersonalityDeterminismAndVariety()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(123L), () -> 1_000_000L);
        VardorvisHumanizer.AccountPersonality p1 = humanizer.derivePersonality("Zezima");
        VardorvisHumanizer.AccountPersonality p2 = humanizer.derivePersonality("zezima ");
        assertEquals(p1, p2);
        assertTrue(p1.getReactionBias() >= 0.92 && p1.getReactionBias() <= 1.08);
        assertTrue(p1.getPreferredHomeTab() == InterfaceTab.INVENTORY
                || p1.getPreferredHomeTab() == InterfaceTab.PRAYER);

        Set<VardorvisHumanizer.ArenaSide> seenSides = new HashSet<>();
        for (int i = 0; i < 20; i++)
        {
            seenSides.add(humanizer.derivePersonality("Player" + i).getPreferredArenaSide());
        }
        assertTrue(seenSides.size() > 1);
    }

    @Test
    public void testReactionDelayCurvesAwakenedTighteningAndUrgentDodgeCap()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(77L), () -> 1_000_000L);

        assertEquals(0, humanizer.sampleHeadGazeDelayMs(HumanizationProfile.OFF, VardorvisVariant.NORMAL));
        assertEquals(0, humanizer.sampleDodgeDelayMs(HumanizationProfile.OFF, true));
        assertEquals(0, humanizer.sampleStrangleInitialDelayMs(HumanizationProfile.OFF, VardorvisVariant.NORMAL));
        assertEquals(Integer.MAX_VALUE, humanizer.getMaxRoutineActionsPerTick(HumanizationProfile.OFF));
        assertEquals(1, humanizer.getMaxRoutineActionsPerTick(HumanizationProfile.BALANCED));
        assertEquals(2, humanizer.getMaxRoutineActionsPerTick(HumanizationProfile.FAST));

        for (int i = 0; i < 50; i++)
        {
            int normalHead = humanizer.sampleHeadGazeDelayMs(HumanizationProfile.BALANCED, VardorvisVariant.NORMAL);
            assertTrue("Normal Head Gaze delay out of bounds: " + normalHead, normalHead >= 180 && normalHead <= 480);

            int awakenedHead = humanizer.sampleHeadGazeDelayMs(HumanizationProfile.CAREFUL, VardorvisVariant.AWAKENED);
            assertTrue("Awakened Head Gaze delay must stay tight: " + awakenedHead, awakenedHead >= 40 && awakenedHead <= 135);

            int urgentDodge = humanizer.sampleDodgeDelayMs(HumanizationProfile.CAREFUL, true);
            assertTrue("Urgent dodge must fit inside tick: " + urgentDodge, urgentDodge >= 125 && urgentDodge <= 260);

            int awakenedStrangle = humanizer.sampleStrangleInitialDelayMs(HumanizationProfile.CAREFUL, VardorvisVariant.AWAKENED);
            assertTrue(awakenedStrangle >= 70 && awakenedStrangle <= 140);
        }
    }

    @Test
    public void testAttentionWaveAndSessionFatigueCurveOverTwoHours()
    {
        AtomicLong clock = new AtomicLong(10_000L);
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(9L), clock::get);
        humanizer.onSessionStart();

        assertEquals(1.0, humanizer.getFatigueMultiplier(HumanizationProfile.BALANCED), 0.0001);

        // Advance 90 minutes -> +6% fatigue slowdown on BALANCED (0.04/hr * 1.5h = 0.06)
        clock.addAndGet(90L * 60_000L);
        assertEquals(1.06, humanizer.getFatigueMultiplier(HumanizationProfile.BALANCED), 0.002);

        // Advance past 8 hours -> clamped at max +30% extra
        clock.addAndGet(500L * 60_000L);
        assertEquals(1.30, humanizer.getFatigueMultiplier(HumanizationProfile.BALANCED), 0.002);

        // Attention wave drifts within profile bounds without wild jumps
        for (int i = 0; i < 30; i++)
        {
            double att = humanizer.stepAttentionWave(HumanizationProfile.BALANCED);
            assertTrue(att >= 0.90 && att <= 1.18);
        }
    }

    @Test
    public void testFuzzyThresholdsPreserveSafetyInvariantsAndOffExactness()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(31L), () -> 1_000_000L);
        VardorvisConfig offCfg = new VardorvisConfig()
        {
            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
            }
        };
        VardorvisHumanizer.FuzzyThresholds exact = humanizer.rollKillThresholds(offCfg);
        assertEquals(offCfg.eatHpThreshold(), exact.getEatHp());
        assertEquals(offCfg.comboEatHpThreshold(), exact.getComboEatHp());
        assertEquals(offCfg.autoDrinkPrayerThreshold(), exact.getPrayerDrinkThreshold());
        assertEquals(offCfg.minFoodForNextKill(), exact.getRestockMinFood());

        VardorvisConfig balancedCfg = new VardorvisConfig()
        {
            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.CAREFUL;
            }
        };
        for (int i = 0; i < 40; i++)
        {
            VardorvisHumanizer.FuzzyThresholds fuzzy = humanizer.rollKillThresholds(balancedCfg);
            assertTrue("Combo eat must stay below eatHp - 4", fuzzy.getComboEatHp() <= fuzzy.getEatHp() - 4);
            assertTrue("Eat HP must stay safely above emergency teleport", fuzzy.getEatHp() > balancedCfg.emergencyTeleportHp());
            assertTrue(fuzzy.getPrayerDrinkThreshold() >= 8 && fuzzy.getPrayerDrinkThreshold() <= 95);
            assertTrue(fuzzy.getRestockMinFood() >= 1 && fuzzy.getRestockMinFood() <= 3);
        }
    }

    @Test
    public void testWalkTileJitterStaysInsidePolygonAndViewport()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(55L), () -> 1_000_000L);
        Polygon tilePoly = new Polygon(new int[]{200, 240, 240, 200}, new int[]{180, 180, 220, 220}, 4);
        Point center = new Point(220, 200);
        Rectangle viewport = new Rectangle(0, 0, 765, 503);

        assertEquals(center, humanizer.jitterPointInTile(tilePoly, center, viewport, HumanizationProfile.OFF));

        Set<Point> uniquePoints = new HashSet<>();
        for (int i = 0; i < 50; i++)
        {
            Point pt = humanizer.jitterPointInTile(tilePoly, center, viewport, HumanizationProfile.BALANCED);
            assertNotNull(pt);
            assertTrue("Jittered point escaped tile polygon: " + pt, tilePoly.contains(pt.getX(), pt.getY()));
            assertTrue(viewport.contains(pt.getX(), pt.getY()));
            uniquePoints.add(pt);
        }
        assertTrue("Expected spatial spread inside tile polygon", uniquePoints.size() > 5);
    }

    @Test
    public void testSporeOrderingAndNaturalInventorySlotSelection()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(17L), () -> 1_000_000L);
        List<VardorvisHumanizer.SporeTarget> spores = Arrays.asList(
                new VardorvisHumanizer.SporeTarget(1, new Rectangle(100, 300, 30, 30), new String[]{"Destroy"}),
                new VardorvisHumanizer.SporeTarget(2, new Rectangle(400, 120, 30, 30), new String[]{"Destroy"}),
                new VardorvisHumanizer.SporeTarget(3, new Rectangle(420, 140, 30, 30), new String[]{"Destroy"})
        );
        // OFF preserves exact original order
        List<VardorvisHumanizer.SporeTarget> offOrder = humanizer.orderSpores(spores, new Point(410, 130), HumanizationProfile.OFF);
        assertEquals(1, offOrder.get(0).getWidgetId());

        // Find an account name whose personality uses NEAREST_CURSOR
        String nearestAccount = "Zezima";
        for (int i = 0; i < 20; i++)
        {
            String candidate = "Acc" + i;
            if (humanizer.derivePersonality(candidate).getSporeOrderStyle() == VardorvisHumanizer.SporeOrderStyle.NEAREST_CURSOR)
            {
                nearestAccount = candidate;
                break;
            }
        }
        humanizer.ensurePersonalityForAccount(nearestAccount);
        List<VardorvisHumanizer.SporeTarget> nearestOrder = humanizer.orderSpores(
                spores, new Point(405, 125), HumanizationProfile.BALANCED);
        assertEquals(2, nearestOrder.get(0).getWidgetId());
        assertEquals(3, nearestOrder.get(1).getWidgetId());
        assertEquals(1, nearestOrder.get(2).getWidgetId());

        // Food selection still respects tier priority (Anglerfish beats Shark) and skips slot-0 rigidity when humanized
        Item[] inv = new Item[]{
                new Item(ItemID.SHARK, 1),
                new Item(ItemID.ANGLERFISH, 1),
                new Item(ItemID.ANGLERFISH, 1),
                new Item(ItemID.ANGLERFISH, 1)
        };
        Map<Integer, Point> centers = VardorvisHumanizer.buildDefaultInventorySlotCenters(null);
        Point nearSlot3 = centers.get(3);
        VardorvisFightAutomation.ItemSlot chosen = humanizer.selectFoodSlot(
                inv, ItemID.ANGLERFISH, VardorvisFightAutomation.HARD_FOOD_PRIORITY_IDS,
                centers, nearSlot3, HumanizationProfile.BALANCED);
        assertNotNull(chosen);
        assertEquals(ItemID.ANGLERFISH, chosen.getItemId());
        assertNotEquals(0, chosen.getSlot());
    }

    @Test
    public void testSafeMinorMistakesAreStrictlyGated()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(3L), () -> 1_000_000L);

        // Must NEVER defer when disabled, OFF, Awakened, low HP, bleeding, Strangle, or on spike/moving axe
        for (int i = 0; i < 30; i++)
        {
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, false, VardorvisVariant.NORMAL, 95, 0, false, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.OFF, true, VardorvisVariant.NORMAL, 95, 0, false, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, true, VardorvisVariant.AWAKENED, 95, 0, false, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 75, 0, false, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 4, false, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, true, false));
            assertFalse(humanizer.shouldDeferFreshTendrilDodge(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, false, true));
        }

        // Lazy revert disabled on OFF, Awakened, or attackTicks < 2
        assertFalse(humanizer.shouldLazyRevertHeadGaze(HumanizationProfile.OFF, VardorvisVariant.NORMAL, 2));
        assertFalse(humanizer.shouldLazyRevertHeadGaze(HumanizationProfile.BALANCED, VardorvisVariant.AWAKENED, 2));
        assertFalse(humanizer.shouldLazyRevertHeadGaze(HumanizationProfile.BALANCED, VardorvisVariant.NORMAL, 1));
    }

    @Test
    public void testHumanizedInputFKeySwitchStopKeybindCollisionAndAsyncCancellation() throws Exception
    {
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);

        // Prayer hotkey bound to F5 (value 5), stop keybind is F12 -> presses F5 cleanly
        when(client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL)).thenReturn(3); // Inventory open
        when(client.getVarbitValue(InterfaceTab.PRAYER.getHotkeyVarbit())).thenReturn(5); // F5
        Widget meleeWidget = mock(Widget.class);
        when(meleeWidget.isHidden()).thenReturn(false);
        when(meleeWidget.getBounds()).thenReturn(new Rectangle(620, 290, 28, 28));
        when(client.getWidget(Rs2PrayerEnum.PROTECT_MELEE.getIndex())).thenReturn(meleeWidget);

        VardorvisConfig f12StopConfig = new VardorvisConfig()
        {
            @Override
            public Keybind stopAutomationKeybind()
            {
                return new Keybind(KeyEvent.VK_F12, 0);
            }
        };

        List<Integer> pressedKeys = new ArrayList<>();
        List<Point> stoneClicks = new ArrayList<>();
        List<NewMenuEntry> menuClicks = new ArrayList<>();
        input.setKeyPresserForTest(pressedKeys::add);
        input.setRawPointClickerForTest(stoneClicks::add);
        input.setMenuInvokerForTest((e, b) -> menuClicks.add(e));

        input.schedulePrayerToggle(
                client, null, f12StopConfig, new VardorvisHumanizer(),
                Rs2PrayerEnum.PROTECT_MELEE, true, 0, true, false, () -> true);
        assertEquals(1, pressedKeys.size());
        assertEquals(Integer.valueOf(KeyEvent.VK_F5), pressedKeys.get(0));
        assertTrue(stoneClicks.isEmpty());
        assertEquals(1, menuClicks.size());

        // Stop-keybind collision: if Prayer hotkey is F12 AND stopAutomationKeybind is F12, MUST click STONE5 instead of pressing F12!
        pressedKeys.clear();
        stoneClicks.clear();
        menuClicks.clear();
        when(client.getVarbitValue(InterfaceTab.PRAYER.getHotkeyVarbit())).thenReturn(12); // F12
        Widget stone5 = mock(Widget.class);
        when(stone5.isHidden()).thenReturn(false);
        when(stone5.getBounds()).thenReturn(new Rectangle(700, 175, 28, 32));
        when(client.getWidget(InterfaceID.ToplevelOsrsStretch.STONE5)).thenReturn(stone5);

        input.schedulePrayerToggle(
                client, null, f12StopConfig, new VardorvisHumanizer(),
                Rs2PrayerEnum.PROTECT_MELEE, true, 0, true, false, () -> true);
        assertTrue("Must never press stopAutomationKeybind key", pressedKeys.isEmpty());
        assertEquals(1, stoneClicks.size());
        assertEquals(1, menuClicks.size());

        // Async cancellation: schedule a 120ms delayed walk and cancel immediately -> 0 menu clicks!
        VardorvisHumanizedInput asyncInput = new VardorvisHumanizedInput();
        asyncInput.setPausedSupplierForTest(() -> false);
        AtomicInteger asyncClicks = new AtomicInteger(0);
        asyncInput.setMenuInvokerForTest((e, b) -> asyncClicks.incrementAndGet());

        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        when(wv.getBaseX()).thenReturn(1078);
        when(wv.getBaseY()).thenReturn(3368);
        when(wv.getSizeX()).thenReturn(104);
        when(wv.getSizeY()).thenReturn(104);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        VardorvisPlugin plugin = mock(VardorvisPlugin.class);

        asyncInput.scheduleWalkTile(
                client, null, plugin, new WorldPoint(1129, 3418, 0),
                new VardorvisHumanizer(), HumanizationProfile.BALANCED, 120, true, () -> true);
        asyncInput.cancelPending(false);
        Thread.sleep(170L);
        assertEquals(0, asyncClicks.get());
        asyncInput.shutdown();
    }

    @Test
    public void testArrowKeyCameraNudgeHoldsAndReleasesRealKeys()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(88L), () -> 1_000_000L);
        assertEquals(0, humanizer.sampleCameraYawHoldMs(HumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleCameraPitchHoldMs(HumanizationProfile.OFF, 300));

        for (int i = 0; i < 30; i++)
        {
            int yawHold = humanizer.sampleCameraYawHoldMs(HumanizationProfile.BALANCED);
            assertTrue("Yaw hold out of range: " + yawHold, Math.abs(yawHold) >= 150 && Math.abs(yawHold) <= 360);
        }

        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        List<int[]> keyHolds = new ArrayList<>();
        input.setKeyHolderForTest((key, ms) -> keyHolds.add(new int[]{key, ms.intValue()}));

        input.scheduleCameraArrowNudge(-210, 115, 0, () -> true);
        assertEquals(2, keyHolds.size());
        assertEquals(KeyEvent.VK_LEFT, keyHolds.get(0)[0]);
        assertEquals(210, keyHolds.get(0)[1]);
        assertEquals(KeyEvent.VK_UP, keyHolds.get(1)[0]);
        assertEquals(115, keyHolds.get(1)[1]);

        keyHolds.clear();
        input.scheduleCameraArrowNudge(180, -95, 0, () -> true);
        assertEquals(2, keyHolds.size());
        assertEquals(KeyEvent.VK_RIGHT, keyHolds.get(0)[0]);
        assertEquals(KeyEvent.VK_DOWN, keyHolds.get(1)[0]);
    }

    @Test
    public void testConvexHullPolygonSamplingNeverHitsEmptyBoundingBoxCorners()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(21L), () -> 1_000_000L);
        // Diamond convex hull inside a 100x100 bounding box [100..200, 100..200]: corners like (105, 105) are OUTSIDE the diamond
        Polygon diamond = new Polygon(
                new int[]{150, 200, 150, 100},
                new int[]{100, 150, 200, 150},
                4
        );
        Rectangle viewport = new Rectangle(0, 0, 765, 503);

        Point offPt = humanizer.samplePointInShape(diamond, viewport, HumanizationProfile.OFF);
        assertNotNull(offPt);
        assertTrue(diamond.contains(offPt.getX(), offPt.getY()));

        Set<Point> unique = new HashSet<>();
        for (int i = 0; i < 80; i++)
        {
            Point pt = humanizer.samplePointInShape(diamond, viewport, HumanizationProfile.BALANCED);
            assertNotNull(pt);
            assertTrue("Point escaped convex hull diamond: " + pt, diamond.contains(pt.getX(), pt.getY()));
            assertTrue(viewport.contains(pt.getX(), pt.getY()));
            unique.add(pt);
        }
        assertTrue("Expected spread inside convex hull", unique.size() > 10);
    }

    @Test
    public void testShiftDropHoldsAndReleasesShiftAndQuickPrayerSafetyGate()
    {
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setTabIndexReaderForTest(c -> InterfaceTab.INVENTORY.getVarcIntIndex());

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.VIAL_EMPTY, 1)});
        ItemComposition vialComp = mock(ItemComposition.class);
        when(vialComp.getName()).thenReturn("Vial");
        when(client.getItemDefinition(ItemID.VIAL_EMPTY)).thenReturn(vialComp);

        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slot0.getActions()).thenReturn(new String[]{"Drop"});
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0});

        List<String> trace = new ArrayList<>();
        input.setShiftActionsForTest(() -> trace.add("SHIFT_DOWN"), () -> trace.add("SHIFT_UP"));
        input.setMenuInvokerForTest((entry, bounds) -> trace.add("CLICK:" + entry.getOption()));

        input.scheduleInventoryAction(
                client, null, new VardorvisConfig() {}, 0, ItemID.VIAL_EMPTY, "Drop", 7, 0, false, false, () -> true);
        assertEquals(Arrays.asList("SHIFT_DOWN", "CLICK:Drop", "SHIFT_UP"), trace);

        // Quick-Prayers safety gate
        int meleeBit = 1 << Rs2PrayerEnum.PROTECT_MELEE.getQuickPrayerIndex();
        int pietyBit = 1 << Rs2PrayerEnum.PIETY.getQuickPrayerIndex();
        int rangeBit = 1 << Rs2PrayerEnum.PROTECT_RANGE.getQuickPrayerIndex();
        int smiteBit = 1 << Rs2PrayerEnum.SMITE.getQuickPrayerIndex();

        when(client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED)).thenReturn(meleeBit | pietyBit);
        assertTrue(VardorvisHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client));

        when(client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED)).thenReturn(pietyBit);
        assertFalse(VardorvisHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client));

        when(client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED)).thenReturn(meleeBit | rangeBit);
        assertFalse(VardorvisHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client));

        when(client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED)).thenReturn(meleeBit | smiteBit);
        assertFalse(VardorvisHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client));
    }

    @Test
    public void testDoubleClickWalkAndNpcAttackAndHarmlessTabGlance()
    {
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(61L), () -> 1_000_000L);

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);

        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        when(wv.getBaseX()).thenReturn(1078);
        when(wv.getBaseY()).thenReturn(3368);
        when(wv.getSizeX()).thenReturn(104);
        when(wv.getSizeY()).thenReturn(104);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.VARDORVIS);
        when(boss.getIndex()).thenReturn(42);
        when(boss.getName()).thenReturn("Vardorvis");
        when(boss.isDead()).thenReturn(false);
        Polygon bossHull = new Polygon(new int[]{300, 360, 300, 240}, new int[]{180, 240, 300, 240}, 4);
        when(boss.getConvexHull()).thenReturn(bossHull);
        NPCComposition comp = mock(NPCComposition.class);
        when(comp.getActions()).thenReturn(new String[]{null, "Attack", null, null, null});
        when(boss.getTransformedComposition()).thenReturn(comp);

        List<NewMenuEntry> clicks = new ArrayList<>();
        List<Rectangle> clickBounds = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> {
            clicks.add(e);
            clickBounds.add(b);
        });

        input.scheduleNpcAttack(
                client, null, boss, humanizer, HumanizationProfile.BALANCED, 0, true, () -> true);
        assertEquals(2, clicks.size());
        for (Rectangle b : clickBounds)
        {
            assertTrue("Attack bounds center must lie inside convex hull",
                    bossHull.contains((int) b.getCenterX(), (int) b.getCenterY()));
        }

        // Harmless tab glance switches to SKILLS then back to INVENTORY
        AtomicInteger currentTab = new AtomicInteger(InterfaceTab.INVENTORY.getVarcIntIndex());
        input.setTabIndexReaderForTest(c -> currentTab.get());
        when(client.getVarbitValue(InterfaceTab.SKILLS.getHotkeyVarbit())).thenReturn(2); // F2
        when(client.getVarbitValue(InterfaceTab.INVENTORY.getHotkeyVarbit())).thenReturn(13); // ESC
        List<Integer> keys = new ArrayList<>();
        input.setKeyPresserForTest(k -> {
            keys.add(k);
            if (k == KeyEvent.VK_F2)
            {
                currentTab.set(InterfaceTab.SKILLS.getVarcIntIndex());
            }
            else if (k == KeyEvent.VK_ESCAPE)
            {
                currentTab.set(InterfaceTab.INVENTORY.getVarcIntIndex());
            }
        });
        input.scheduleHarmlessTabGlance(
                client, null, new VardorvisConfig() {}, humanizer,
                InterfaceTab.SKILLS, InterfaceTab.INVENTORY, 0, () -> true);
        assertEquals(Arrays.asList(KeyEvent.VK_F2, KeyEvent.VK_ESCAPE), keys);
    }

    @Test
    public void testBetweenKillPrepOrderPrayerVarietyUpkeepDriftAndMicroBreaks()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(101L), () -> 1_000_000L);
        VardorvisConfig lowThreshCfg = new VardorvisConfig()
        {
            @Override
            public int autoDrinkPrayerThreshold()
            {
                return 20;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }
        };

        Set<Integer> prayerTargets = new HashSet<>();
        Set<VardorvisHumanizer.BetweenKillPrepOrder> prepOrders = new HashSet<>();
        boolean sawLongMicroBreak = false;
        Set<Integer> thrallDrifts = new HashSet<>();
        Set<Integer> specDrifts = new HashSet<>();

        for (int i = 0; i < 120; i++)
        {
            VardorvisHumanizer.FuzzyThresholds t = humanizer.rollKillThresholds(lowThreshCfg);
            prayerTargets.add(t.getBetweenKillPrayerTarget());
            assertTrue(t.getBetweenKillPrayerTarget() >= 25 && t.getBetweenKillPrayerTarget() <= 75);

            prepOrders.add(humanizer.rollBetweenKillPrepOrder(HumanizationProfile.BALANCED));
            int pause = humanizer.rollBetweenKillIdlePauseTicks(HumanizationProfile.BALANCED);
            if (pause >= 25)
            {
                sawLongMicroBreak = true;
            }
            thrallDrifts.add(humanizer.rollThrallRecastDriftTicks(HumanizationProfile.BALANCED));
            specDrifts.add(humanizer.rollSpecActivationDriftTicks(HumanizationProfile.BALANCED));
        }

        assertTrue("Between-kill prayer target must vary across kills", prayerTargets.size() > 4);
        assertTrue("Prep orders should vary across kills", prepOrders.size() >= 3);
        assertTrue("Expected occasional 15-45s micro-break on Balanced", sawLongMicroBreak);
        assertTrue(thrallDrifts.size() > 3);
        assertTrue(specDrifts.size() > 2);
        assertEquals(0, humanizer.rollThrallRecastDriftTicks(HumanizationProfile.OFF));
        assertEquals(0, humanizer.rollSpecActivationDriftTicks(HumanizationProfile.OFF));
        assertEquals(0, humanizer.rollDeathChargeDriftTicks(HumanizationProfile.OFF));
    }

    @Test
    public void testZeroEdgePileUpAcross100kSamplesAndPhaseLockBroken()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(2026L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("DistributionTestAcc");

        double[] scales = {0.86, 1.0, 1.30};
        for (double scale : scales)
        {
            Map<Integer, Integer> counts = new HashMap<>();
            int n = 100_000;
            for (int i = 0; i < n; i++)
            {
                int val = humanizer.sampleLogNormalMs(130, 280, scale);
                assertTrue("Sample out of bounds: " + val, val >= 130 && val <= 280);
                counts.merge(val, 1, Integer::sum);
            }
            int maxCount = 0;
            int maxVal = -1;
            for (Map.Entry<Integer, Integer> e : counts.entrySet())
            {
                if (e.getValue() > maxCount)
                {
                    maxCount = e.getValue();
                    maxVal = e.getKey();
                }
            }
            double maxShare = maxCount / (double) n;
            assertTrue("Pile-up at " + maxVal + "ms (" + (maxShare * 100.0) + "%) for scale=" + scale,
                    maxShare <= 0.016);
            assertTrue("Edge 130ms pile-up too high", counts.getOrDefault(130, 0) / (double) n <= 0.012);
            assertTrue("Edge 280ms pile-up too high", counts.getOrDefault(280, 0) / (double) n <= 0.012);
        }

        // Verify routine action delays span all 6 intra-tick 100ms phase buckets and include slow lapse tail > 400ms
        int[] phaseBuckets = new int[6];
        int lapseCount = 0;
        int routineN = 6_000;
        for (int i = 0; i < routineN; i++)
        {
            int d = humanizer.sampleRoutineActionDelayMs(HumanizationProfile.BALANCED);
            phaseBuckets[(d % 600) / 100]++;
            if (d > 750)
            {
                lapseCount++;
            }
        }
        for (int b = 0; b < 6; b++)
        {
            assertTrue("Phase bucket " + b + " severely underrepresented: " + phaseBuckets[b],
                    phaseBuckets[b] >= 750 && phaseBuckets[b] <= 1250);
        }
        assertTrue("Expected lapse tail in routine delays", lapseCount > 30);
    }

    @Test
    public void testOffscreenTargetsAndMissingTabInputNeverInjectClicksOrScripts()
    {
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(77L), () -> 1_000_000L);

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        WorldView wv = mock(WorldView.class);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        List<NewMenuEntry> clicks = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> clicks.add(e));

        // 1. Off-screen NPC hull -> 0 clicks
        NPC offscreenBoss = mock(NPC.class);
        when(offscreenBoss.getId()).thenReturn(NpcID.VARDORVIS);
        when(offscreenBoss.getIndex()).thenReturn(12);
        when(offscreenBoss.isDead()).thenReturn(false);
        when(offscreenBoss.getConvexHull()).thenReturn(
                new Polygon(new int[]{900, 960, 900, 840}, new int[]{180, 240, 300, 240}, 4));
        NPCComposition comp = mock(NPCComposition.class);
        when(comp.getActions()).thenReturn(new String[]{null, "Attack", null, null, null});
        when(offscreenBoss.getTransformedComposition()).thenReturn(comp);

        input.scheduleNpcAttack(
                client, null, offscreenBoss, humanizer, HumanizationProfile.BALANCED, 0, false, () -> true);
        assertTrue("Off-screen NPC must never dispatch Attack", clicks.isEmpty());

        // Null hull -> 0 clicks in humanized mode
        when(offscreenBoss.getConvexHull()).thenReturn(null);
        input.scheduleNpcAttack(
                client, null, offscreenBoss, humanizer, HumanizationProfile.BALANCED, 0, false, () -> true);
        assertTrue("Null hull in humanized mode must never fallback-click", clicks.isEmpty());

        // 2. Off-screen ground loot -> 0 clicks
        input.setCanvasPointProjectorForTest((c, lp) -> new Point(920, 250));
        input.scheduleGroundLoot(
                client, null, new LocalPoint(6400, 6400), ItemID.RUNE_PLATEBODY, "Rune platebody",
                humanizer, HumanizationProfile.BALANCED, 0, () -> true);
        assertTrue("Off-screen ground loot must never dispatch Take", clicks.isEmpty());

        // 3. Missing hotkey and hidden stone widget -> ensureTabOpen returns false and never calls client.runScript
        when(client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL)).thenReturn(3);
        when(client.getVarbitValue(InterfaceTab.PRAYER.getHotkeyVarbit())).thenReturn(0);
        boolean switched = input.ensureTabOpen(
                client, null, new VardorvisConfig() {}, humanizer,
                InterfaceTab.PRAYER, new AtomicLong(0), 0, () -> true);
        assertFalse(switched);
        verify(client, never()).runScript(anyInt(), any());
    }

    @Test
    public void testRoutineOrderShuffleSkewedReattackAndStickyMarkovHabits()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(404L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("MarkovPlayer");

        // OFF keeps fixed canonical routine order
        List<VardorvisHumanizer.RoutineActionType> offOrder = humanizer.rollRoutineActionOrder(HumanizationProfile.OFF);
        assertEquals(Arrays.asList(VardorvisHumanizer.RoutineActionType.values()), offOrder);

        // BALANCED shuffles routine order across rolls
        Set<VardorvisHumanizer.RoutineActionType> firstActions = new HashSet<>();
        for (int i = 0; i < 60; i++)
        {
            List<VardorvisHumanizer.RoutineActionType> rolled = humanizer.rollRoutineActionOrder(HumanizationProfile.BALANCED);
            assertEquals(VardorvisHumanizer.RoutineActionType.values().length, rolled.size());
            firstActions.add(rolled.get(0));
        }
        assertTrue("Routine action order should vary", firstActions.size() >= 3);

        // Skewed re-attack latency has mode around 2 and rare > 3 tail
        int mode2Count = 0;
        int tailCount = 0;
        for (int i = 0; i < 500; i++)
        {
            int gap = humanizer.sampleReattackGapTicks(HumanizationProfile.BALANCED);
            assertTrue(gap >= 1 && gap <= 8);
            if (gap == 2)
            {
                mode2Count++;
            }
            if (gap >= 4)
            {
                tailCount++;
            }
        }
        assertTrue("Expected re-attack mode at 2 ticks", mode2Count > 120);
        assertTrue("Expected rare > 3 tick re-attack tail", tailCount > 10);

        // Camera cadence is unbounded geometric (> 6 kills possible)
        boolean sawAboveSix = false;
        for (int i = 0; i < 100; i++)
        {
            int kills = 0;
            while (!humanizer.shouldTriggerBetweenKillCameraNudge(HumanizationProfile.BALANCED, kills))
            {
                kills++;
            }
            if (kills > 6)
            {
                sawAboveSix = true;
                break;
            }
        }
        assertTrue("Camera cadence should occasionally exceed 6 kills", sawAboveSix);

        // Sticky Markov chain for Quick Prayers orb produces multi-kill streaks (> 65% same as previous)
        int sameAsPrev = 0;
        boolean prev = humanizer.shouldUseQuickPrayersOrb(HumanizationProfile.BALANCED);
        for (int i = 0; i < 400; i++)
        {
            boolean cur = humanizer.shouldUseQuickPrayersOrb(HumanizationProfile.BALANCED);
            if (cur == prev)
            {
                sameAsPrev++;
            }
            prev = cur;
        }
        assertTrue("Expected sticky orb habit (>70% consecutive agreement), got " + sameAsPrev + "/400",
                sameAsPrev > 280);
    }

    @Test
    public void testContinuousAttentionFatigueRecoveryWarmupAndWeeklyDrift()
    {
        AtomicLong clock = new AtomicLong(1_000_000L);
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(515L), clock::get);
        humanizer.ensurePersonalityForAccount("DriftAccount");
        VardorvisConfig cfg = new VardorvisConfig()
        {
            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }
        };

        // Warm-up starts > 1.0 and decays smoothly over minutes/kills
        humanizer.onSessionStart();
        double initialWarmup = humanizer.getWarmupMultiplier(HumanizationProfile.BALANCED);
        assertTrue("Expected initial warm-up slowdown > 1.03, got " + initialWarmup, initialWarmup > 1.03);
        clock.addAndGet(20L * 60_000L);
        for (int k = 0; k < 10; k++)
        {
            humanizer.onKillCompleted();
        }
        double laterWarmup = humanizer.getWarmupMultiplier(HumanizationProfile.BALANCED);
        assertTrue("Warm-up should decay toward 1.0", laterWarmup < 1.01);

        // Continuous attention wave moves smoothly tick-by-tick without sharp jumps
        double prevAtt = humanizer.getAttentionMultiplier();
        for (int tick = 1; tick <= 60; tick++)
        {
            humanizer.onFightTick(tick, cfg);
            double curAtt = humanizer.getAttentionMultiplier();
            assertTrue(curAtt >= 0.90 && curAtt <= 1.18);
            assertTrue("Attention jumped too abruptly in 1 tick: " + Math.abs(curAtt - prevAtt),
                    Math.abs(curAtt - prevAtt) <= 0.05);
            prevAtt = curAtt;
        }

        // Fatigue recovery reduces accumulated session fatigue
        clock.addAndGet(100L * 60_000L);
        double tiredFatigue = humanizer.getFatigueMultiplier(HumanizationProfile.BALANCED);
        humanizer.recordRestRecovery(120_000L); // 2-minute bank trip
        double restedFatigue = humanizer.getFatigueMultiplier(HumanizationProfile.BALANCED);
        assertTrue("Rest recovery must reduce fatigue multiplier", restedFatigue < tiredFatigue);

        // Different accounts get distinct parameter vectors; advancing clock by 2 weeks gently drifts mutable habits
        VardorvisHumanizer.AccountPersonality pA = humanizer.derivePersonality("AccountAlpha");
        VardorvisHumanizer.AccountPersonality pB = humanizer.derivePersonality("AccountBeta");
        assertNotEquals(pA.getAimBiasX(), pB.getAimBiasX(), 0.0001);
        clock.addAndGet(14L * 24L * 3600L * 1000L);
        VardorvisHumanizer.AccountPersonality pAWeekLater = humanizer.derivePersonality("AccountAlpha");
        assertEquals(pA.getPreferredHomeTab(), pAWeekLater.getPreferredHomeTab());
        assertEquals(pA.getPreferredArenaSide(), pAWeekLater.getPreferredArenaSide());
        assertNotEquals(pA.getQuickPrayerOrbMultiplier(), pAWeekLater.getQuickPrayerOrbMultiplier(), 0.00001);
    }

    @Test
    public void testAnisotropicScatterMiddleMouseDragScrollAndSafeMistakeGates()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(909L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("AimBiasTester");
        VardorvisHumanizer.AccountPersonality p = humanizer.getPersonality();

        // Approach diamond horizontally from far left (0, 150) -> var(X) > var(Y) and mean shifted by aimBias
        Polygon diamond = new Polygon(new int[]{250, 350, 250, 150}, new int[]{50, 150, 250, 150}, 4);
        Rectangle viewport = new Rectangle(0, 0, 765, 503);
        Point leftCursor = new Point(0, 150);

        double sumX = 0.0;
        double sumY = 0.0;
        List<Point> pts = new ArrayList<>(2000);
        for (int i = 0; i < 2000; i++)
        {
            Point pt = humanizer.samplePointInShape(diamond, viewport, leftCursor, HumanizationProfile.BALANCED);
            assertNotNull(pt);
            assertTrue(diamond.contains(pt.getX(), pt.getY()));
            pts.add(pt);
            sumX += pt.getX();
            sumY += pt.getY();
        }
        double meanX = sumX / pts.size();
        double meanY = sumY / pts.size();
        double varX = 0.0;
        double varY = 0.0;
        for (Point pt : pts)
        {
            varX += (pt.getX() - meanX) * (pt.getX() - meanX);
            varY += (pt.getY() - meanY) * (pt.getY() - meanY);
        }
        assertTrue("Expected greater spread along horizontal approach axis", varX > varY * 1.4);
        if (Math.abs(p.getAimBiasX()) > 0.02)
        {
            assertEquals(Math.signum(p.getAimBiasX()), Math.signum(meanX - 250.0), 0.01);
        }

        // Middle-mouse drag stays strictly inside padded viewport; scroll zoom respects safe zoom bounds
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        Client client = mock(Client.class);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);

        List<Point[]> drags = new ArrayList<>();
        input.setMiddleMouseDraggerForTest((s, e) -> drags.add(new Point[]{s, e}));
        input.scheduleCameraMiddleMouseDrag(client, null, humanizer, 110, -18, 0, () -> true);
        assertEquals(1, drags.size());
        Rectangle safePad = new Rectangle(60, 60, 765 - 120, 503 - 120);
        assertTrue(safePad.contains(drags.get(0)[0].getX(), drags.get(0)[0].getY()));
        assertTrue(safePad.contains(drags.get(0)[1].getX(), drags.get(0)[1].getY()));

        assertEquals(1, humanizer.sampleScrollZoomDirection(HumanizationProfile.BALANCED, 450));
        assertEquals(-1, humanizer.sampleScrollZoomDirection(HumanizationProfile.BALANCED, 150));
        assertEquals(0, humanizer.sampleScrollZoomDirection(HumanizationProfile.OFF, 300));

        // All 4 safe minor mistake gates MUST return false whenever disallowed or unsafe
        for (int i = 0; i < 60; i++)
        {
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, false, VardorvisVariant.NORMAL, 95, 0, false, false));
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, true, VardorvisVariant.AWAKENED, 95, 0, false, false));
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 75, 0, false, false));
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 3, false, false));
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, true, false));
            assertFalse(humanizer.shouldDelayHeadGazeLateMistake(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, false, true));

            assertFalse(humanizer.shouldMisclickSpore(HumanizationProfile.BALANCED, false, VardorvisVariant.NORMAL, 95, 0, 3));
            assertFalse(humanizer.shouldMisclickSpore(HumanizationProfile.BALANCED, true, VardorvisVariant.AWAKENED, 95, 0, 3));
            assertFalse(humanizer.shouldMisclickSpore(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 65, 0, 3));
            assertFalse(humanizer.shouldMisclickSpore(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, 1));

            assertFalse(humanizer.shouldMisclickWalkAdjacentTile(HumanizationProfile.BALANCED, false, VardorvisVariant.NORMAL, 95, 0, false));
            assertFalse(humanizer.shouldMisclickWalkAdjacentTile(HumanizationProfile.BALANCED, true, VardorvisVariant.AWAKENED, 95, 0, false));
            assertFalse(humanizer.shouldMisclickWalkAdjacentTile(HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 0, true));

            assertFalse(humanizer.shouldMisclickEmptyInventorySlot(HumanizationProfile.BALANCED, false, false, false));
            assertFalse(humanizer.shouldMisclickEmptyInventorySlot(HumanizationProfile.BALANCED, true, true, false));
            assertFalse(humanizer.shouldMisclickEmptyInventorySlot(HumanizationProfile.BALANCED, true, false, true));
        }

        // Verify off-kill performance multipliers occur occasionally in BALANCED kills
        VardorvisConfig balCfg = new VardorvisConfig()
        {
            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.BALANCED;
            }
        };
        boolean sawOffKill = false;
        for (int k = 0; k < 100; k++)
        {
            humanizer.onKillStart(balCfg);
            if (humanizer.getCurrentKillPerformanceMultiplier() >= 1.13)
            {
                sawOffKill = true;
                break;
            }
        }
        assertTrue("Expected occasional off-kill performance slowdown", sawOffKill);
    }

    @Test
    public void testWalkStrangleAndInventoryMisclickCorrectionsAndIdleScrollFidget()
    {
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        input.setTabIndexReaderForTest(c -> InterfaceTab.INVENTORY.getVarcIntIndex());

        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(95);

        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        when(wv.getBaseX()).thenReturn(1078);
        when(wv.getBaseY()).thenReturn(3368);
        when(wv.getSizeX()).thenReturn(104);
        when(wv.getSizeY()).thenReturn(104);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        VardorvisPlugin plugin = mock(VardorvisPlugin.class);
        when(plugin.toInstanceLocalPoint(any(WorldPoint.class))).thenAnswer(inv -> {
            WorldPoint wp = inv.getArgument(0);
            return new LocalPoint((wp.getX() - 1078) * 128 + 64, (wp.getY() - 3368) * 128 + 64);
        });
        input.setCanvasPointProjectorForTest((c, lp) ->
                new Point(200 + lp.getSceneX() * 2, 200 + lp.getSceneY() * 2));

        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(1234L), () -> 1_000_000L);
        List<NewMenuEntry> walkClicks = new ArrayList<>();
        input.setMenuInvokerForTest((e, b) -> walkClicks.add(e));

        WorldPoint targetTile = new WorldPoint(1129, 3418, 0);
        WorldPoint misclickTile = new WorldPoint(1130, 3418, 0);
        input.scheduleWalkTile(
                client, null, plugin, targetTile, misclickTile, humanizer,
                HumanizationProfile.BALANCED, 0, false, false, () -> true);
        assertEquals(2, walkClicks.size());
        assertNotEquals(walkClicks.get(0).getParam0(), walkClicks.get(1).getParam0());

        // Idle scroll zoom & mouse fidget execute strictly inside safe viewport interior
        List<Point> movedPoints = new ArrayList<>();
        List<Boolean> scrollDirs = new ArrayList<>();
        input.setHoverMoverForTest(movedPoints::add);
        input.setWheelScrollerForTest((pt, down) -> scrollDirs.add(down));
        input.scheduleMouseFidget(client, null, humanizer, HumanizationProfile.BALANCED, 0, () -> true);
        input.scheduleScrollZoom(client, null, 1, 0, () -> true);
        assertEquals(1, movedPoints.size());
        assertEquals(1, scrollDirs.size());
        assertTrue(scrollDirs.get(0));

        // Spore near-miss correction: over repeated calls, at least one run sends an outside-bounds raw click before all spores
        Widget sp1 = mock(Widget.class);
        Rectangle sp1Bounds = new Rectangle(200, 150, 32, 32);
        when(sp1.isHidden()).thenReturn(false);
        when(sp1.getBounds()).thenReturn(sp1Bounds);
        when(sp1.getAnimationId()).thenReturn(-1);
        when(sp1.getActions()).thenReturn(new String[]{"Destroy"});
        Widget sp2 = mock(Widget.class);
        Rectangle sp2Bounds = new Rectangle(340, 180, 32, 32);
        when(sp2.isHidden()).thenReturn(false);
        when(sp2.getBounds()).thenReturn(sp2Bounds);
        when(sp2.getAnimationId()).thenReturn(-1);
        when(sp2.getActions()).thenReturn(new String[]{"Destroy"});
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_1)).thenReturn(sp1);
        when(client.getWidget(InterfaceID.VardorvisQte.QTE_MODEL_2)).thenReturn(sp2);

        List<String> sporeEvents = new ArrayList<>();
        List<Point> sporeMissPts = new ArrayList<>();
        input.setRawPointClickerForTest(pt -> {
            sporeMissPts.add(pt);
            sporeEvents.add("MISS");
        });
        input.setMenuInvokerForTest((e, b) -> sporeEvents.add("SPORE:" + e.getParam1()));
        VardorvisConfig carefulCfg = new VardorvisConfig()
        {
            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.CAREFUL;
            }
        };
        boolean sawSporeMisclick = false;
        for (int i = 0; i < 120; i++)
        {
            sporeEvents.clear();
            sporeMissPts.clear();
            input.scheduleStrangleSequence(
                    client, null, humanizer, carefulCfg, VardorvisVariant.NORMAL,
                    true, 95, 0, () -> true);
            if (!sporeMissPts.isEmpty())
            {
                sawSporeMisclick = true;
                Point miss = sporeMissPts.get(0);
                assertFalse(sp1Bounds.contains(miss.getX(), miss.getY()) && sp2Bounds.contains(miss.getX(), miss.getY()));
                assertEquals(3, sporeEvents.size());
                assertTrue(sporeEvents.indexOf("MISS") < 2);
                break;
            }
        }
        assertTrue("Expected at least one spore near-miss correction over 120 runs", sawSporeMisclick);

        // Empty-inventory-slot misclick correction: clicks empty adjacent slot before clicking real item
        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{new Item(ItemID.SHARK, 1)});
        ItemComposition sharkComp = mock(ItemComposition.class);
        when(sharkComp.getName()).thenReturn("Shark");
        when(client.getItemDefinition(ItemID.SHARK)).thenReturn(sharkComp);

        Widget invContainer = mock(Widget.class);
        Widget slot0 = mock(Widget.class);
        when(slot0.isHidden()).thenReturn(false);
        when(slot0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slot0.getActions()).thenReturn(new String[]{"Eat"});
        Widget slot1Empty = mock(Widget.class);
        Rectangle emptyBounds = new Rectangle(612, 210, 32, 32);
        when(slot1Empty.isHidden()).thenReturn(false);
        when(slot1Empty.getBounds()).thenReturn(emptyBounds);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slot0, slot1Empty});

        List<String> invEvents = new ArrayList<>();
        List<Point> invMissPts = new ArrayList<>();
        input.setRawPointClickerForTest(pt -> {
            invMissPts.add(pt);
            invEvents.add("EMPTY");
        });
        input.setMenuInvokerForTest((e, b) -> invEvents.add("ITEM:" + e.getOption()));

        boolean sawEmptyMisclick = false;
        for (int i = 0; i < 200; i++)
        {
            invEvents.clear();
            invMissPts.clear();
            input.scheduleInventoryAction(
                    client, null, carefulCfg, humanizer, true,
                    0, ItemID.SHARK, "Eat", 2, 0, false, false, () -> true);
            if (!invMissPts.isEmpty())
            {
                sawEmptyMisclick = true;
                Point miss = invMissPts.get(0);
                assertTrue("Misclick must land inside empty slot 1", emptyBounds.contains(miss.getX(), miss.getY()));
                assertEquals(Arrays.asList("EMPTY", "ITEM:Eat"), invEvents);
                break;
            }
        }
        assertTrue("Expected at least one empty-slot misclick correction over 200 runs", sawEmptyMisclick);
    }

    @Test
    public void testMidFightCameraRotationSafetyGatesAndNearCursorDrag()
    {
        VardorvisHumanizer humanizer = new VardorvisHumanizer(new Random(707L), () -> 1_000_000L);
        humanizer.ensurePersonalityForAccount("MidFightCamAcc");

        assertEquals(Integer.MAX_VALUE, humanizer.rollMidFightCameraIntervalTicks(HumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleMidFightCameraYawHoldMs(HumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleMidFightCameraPitchHoldMs(HumanizationProfile.OFF, 320));
        assertEquals(0, humanizer.sampleMidFightCameraDragDeltaX(HumanizationProfile.OFF));
        assertEquals(0, humanizer.sampleMidFightCameraDragDeltaY(HumanizationProfile.OFF, 320));

        // Safety gates must reject any non-safe state
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.OFF, true, VardorvisVariant.NORMAL, 95, 55, false, false, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, false, VardorvisVariant.NORMAL, 95, 55, false, false, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.AWAKENED, 95, 55, false, false, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 65, 55, false, false, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, true, false, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, false, true, false, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, false, false, true, true, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, false, false, false, false, 50, 40));
        assertFalse(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, false, false, false, true, 39, 40));
        assertTrue(humanizer.shouldTriggerMidFightCameraNudge(
                HumanizationProfile.BALANCED, true, VardorvisVariant.NORMAL, 95, 55, false, false, false, true, 40, 40));

        for (int i = 0; i < 40; i++)
        {
            int yawHold = humanizer.sampleMidFightCameraYawHoldMs(HumanizationProfile.BALANCED);
            assertTrue("Mid-fight yaw hold out of bounds: " + yawHold,
                    Math.abs(yawHold) >= 105 && Math.abs(yawHold) <= 235);
            int dx = humanizer.sampleMidFightCameraDragDeltaX(HumanizationProfile.BALANCED);
            assertTrue("Mid-fight drag deltaX out of bounds: " + dx,
                    Math.abs(dx) >= 35 && Math.abs(dx) <= 110);
            int interval = humanizer.rollMidFightCameraIntervalTicks(HumanizationProfile.BALANCED);
            assertTrue("Mid-fight interval out of bounds: " + interval, interval >= 14 && interval <= 80);
        }

        // Near-cursor brisk drag starts near cursor and remains inside padded viewport
        VardorvisHumanizedInput input = new VardorvisHumanizedInput();
        input.setSynchronousTestModeForTest(true);
        input.setPausedSupplierForTest(() -> false);
        Point cursor = new Point(350, 260);
        input.setCursorPosSupplierForTest(() -> cursor);

        Client client = mock(Client.class);
        when(client.getViewportWidth()).thenReturn(765);
        when(client.getViewportHeight()).thenReturn(503);
        when(client.getViewportXOffset()).thenReturn(0);
        when(client.getViewportYOffset()).thenReturn(0);

        List<Point[]> drags = new ArrayList<>();
        input.setMiddleMouseDraggerForTest((s, e) -> drags.add(new Point[]{s, e}));
        input.scheduleCameraMiddleMouseDrag(client, null, humanizer, 75, 8, 0, true, true, () -> true);
        assertEquals(1, drags.size());
        Point start = drags.get(0)[0];
        Point end = drags.get(0)[1];
        Rectangle safePad = new Rectangle(60, 60, 765 - 120, 503 - 120);
        assertTrue(safePad.contains(start.getX(), start.getY()));
        assertTrue(safePad.contains(end.getX(), end.getY()));
        assertTrue("Expected drag start near cursor",
                Math.abs(start.getX() - cursor.getX()) <= 45 && Math.abs(start.getY() - cursor.getY()) <= 45);
    }
}
