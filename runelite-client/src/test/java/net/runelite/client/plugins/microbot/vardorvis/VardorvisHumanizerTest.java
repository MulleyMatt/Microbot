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
import static org.mockito.Mockito.mock;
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
}
