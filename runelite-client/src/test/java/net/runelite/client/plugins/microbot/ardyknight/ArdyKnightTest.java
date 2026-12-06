package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.ardyknight.ArdyKnightDecisionEngine.PlannedAction;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import org.junit.Test;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ArdyKnightTest
{
    @Test
    public void testDiaryPouchCaps()
    {
        assertEquals(28, ArdyKnightDecisionEngine.resolveMaxCoinPouches(false, false, false));
        assertEquals(56, ArdyKnightDecisionEngine.resolveMaxCoinPouches(true, false, false));
        assertEquals(84, ArdyKnightDecisionEngine.resolveMaxCoinPouches(true, true, false));
        assertEquals(140, ArdyKnightDecisionEngine.resolveMaxCoinPouches(true, true, true));
        // Higher tier overrides even if lower flag wasn't passed
        assertEquals(140, ArdyKnightDecisionEngine.resolveMaxCoinPouches(false, false, true));
        assertEquals(84, ArdyKnightDecisionEngine.resolveMaxCoinPouches(false, true, false));
    }

    @Test
    public void testRandomizedPouchThresholdNeverRepeatsAndRespectsRange()
    {
        Random rng = new Random(42L);
        int[] caps = {28, 56, 84, 140};
        for (int cap : caps)
        {
            int minExpected = Math.max(1, (int) Math.floor(cap * 0.55));
            int maxExpected = Math.min(cap, (int) Math.round(cap * 0.95));
            int prev = -1;
            for (int i = 0; i < 40; i++)
            {
                int rolled = ArdyKnightDecisionEngine.rollNextPouchThreshold(cap, 55, 95, prev, rng);
                assertTrue("Threshold should be >= minExpected for cap " + cap, rolled >= minExpected);
                assertTrue("Threshold should be <= maxExpected for cap " + cap, rolled <= maxExpected);
                if (prev != -1)
                {
                    assertNotEquals("Consecutive pouch open thresholds should never repeat", prev, rolled);
                }
                prev = rolled;
            }
        }
    }

    @Test
    public void testClickDelayClampedAndHandlesInvertedOrLowBounds()
    {
        Random rng = new Random(7L);
        for (int i = 0; i < 100; i++)
        {
            int delay = ArdyKnightDecisionEngine.rollNextClickDelayMs(160, 205, rng);
            assertTrue(delay >= 160 && delay <= 205);

            int inverted = ArdyKnightDecisionEngine.rollNextClickDelayMs(400, 150, rng);
            assertTrue(inverted >= 150 && inverted <= 400);

            int belowFloor = ArdyKnightDecisionEngine.rollNextClickDelayMs(30, 90, rng);
            assertEquals(ArdyKnightDecisionEngine.MIN_CLICK_DELAY_FLOOR_MS, belowFloor);
        }
    }

    @Test
    public void testHumanClickTimingProfileMatchesRecordedDistribution()
    {
        Random rng = new Random(12345L);
        final int samples = 5000;
        double sum = 0.0;
        int hesitationCount = 0;
        double drift = 0.0;

        for (int i = 0; i < samples; i++)
        {
            drift = ArdyKnightDecisionEngine.stepRhythmDriftMs(drift, rng);
            assertTrue("Rhythm drift must stay within [-5, +5]",
                    drift >= -ArdyKnightDecisionEngine.MAX_RHYTHM_DRIFT_MS
                    && drift <= ArdyKnightDecisionEngine.MAX_RHYTHM_DRIFT_MS);

            int delay = ArdyKnightDecisionEngine.rollHumanClickDelayMs(160, 205, 184, 10, true, drift, rng);
            sum += delay;
            if (delay > 205)
            {
                hesitationCount++;
                assertTrue("Hesitation must stay in [225, 290] ms, got " + delay, delay >= 225 && delay <= 290);
            }
            else
            {
                assertTrue("Core click must stay in [160, 205] ms, got " + delay, delay >= 160 && delay <= 205);
            }
        }

        double mean = sum / samples;
        assertTrue("Overall mean should match recorded ~187ms profile, was " + mean, mean >= 182.0 && mean <= 192.0);
        double hesitationRate = (double) hesitationCount / samples;
        assertTrue("Hesitation rate should be ~4%, was " + hesitationRate, hesitationRate >= 0.02 && hesitationRate <= 0.07);

        // When hesitations disabled, every click stays strictly within [160, 205]
        for (int i = 0; i < 500; i++)
        {
            int coreOnly = ArdyKnightDecisionEngine.rollHumanClickDelayMs(160, 205, 184, 10, false, 0.0, rng);
            assertTrue(coreOnly >= 160 && coreOnly <= 205);
        }
    }

    @Test
    public void testComputeNextPressWaitMsCompensatesGestureTime()
    {
        assertEquals(139L, ArdyKnightDecisionEngine.computeNextPressWaitMs(184, 45L));
        assertEquals(184L, ArdyKnightDecisionEngine.computeNextPressWaitMs(184, -10L));
        assertEquals(ArdyKnightDecisionEngine.MIN_RELEASE_TO_PRESS_GAP_MS,
                ArdyKnightDecisionEngine.computeNextPressWaitMs(130, 120L));
    }

    @Test
    public void testHpThresholdAndShouldEatFood()
    {
        // Strictly < 50%
        assertTrue(ArdyKnightDecisionEngine.isBelowHpThreshold(49, 100, 50));
        assertFalse(ArdyKnightDecisionEngine.isBelowHpThreshold(50, 100, 50));
        assertTrue(ArdyKnightDecisionEngine.isBelowHpThreshold(49, 99, 50)); // 49.49% < 50%
        assertFalse(ArdyKnightDecisionEngine.isBelowHpThreshold(50, 99, 50)); // 50.50% >= 50%
        assertFalse(ArdyKnightDecisionEngine.isBelowHpThreshold(10, 0, 50));

        assertTrue(ArdyKnightDecisionEngine.shouldEatFood(true, 40, 99, 50, true, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEatFood(true, 40, 99, 50, false, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEatFood(false, 40, 99, 50, true, 10, 5));
        // Debounce 3 ticks
        assertFalse(ArdyKnightDecisionEngine.shouldEatFood(true, 40, 99, 50, true, 10, 8));
        assertTrue(ArdyKnightDecisionEngine.shouldEatFood(true, 40, 99, 50, true, 11, 8));
    }

    @Test
    public void testEdibleFoodWhitelistAndHazardousExclusion()
    {
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.MONKFISH, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.SHARK, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.TBWT_COOKED_KARAMBWAN, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.CAKE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.PARTIAL_CAKE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.CAKE_SLICE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.PARTIAL_CHOCOLATE_CAKE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.CHOCOLATE_SLICE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.ANGLERFISH, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.SUMMER_PIE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.HALF_SUMMER_PIE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.JUG_WINE, null, null));
        assertTrue(ArdyKnightDecisionEngine.isEdibleFoodItem(999999, new String[]{"Eat", "Drop"}, null));

        assertEquals("Eat", ArdyKnightDecisionEngine.resolveFoodAction(ItemID.MONKFISH, null, null));
        assertEquals("Drink", ArdyKnightDecisionEngine.resolveFoodAction(ItemID.JUG_WINE, new String[]{"Drink", "Drop"}, null));

        // Hazardous / non-food items rejected even if they have an "Eat" option
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.ROCKCAKE, new String[]{"Eat"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.HUNDRED_DWARF_HOT_ROCKCAKE, new String[]{"Eat"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.DS2_ORB, new String[]{"Feel"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.NIGHTSHADE, new String[]{"Eat"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.TBWT_POORLY_COOKED_KARAMBWAN, new String[]{"Eat"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.PICKPOCKET_COIN_POUCH_KNIGHT, new String[]{"Open-all"}, null));
        assertFalse(ArdyKnightDecisionEngine.isEdibleFoodItem(ItemID.DODGY_NECKLACE, new String[]{"Wear"}, null));
    }

    @Test
    public void testShadowVeilCastConditions()
    {
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();
        int standard = Rs2Spellbook.MODERN.getValue();

        // Recast on cooldown enabled: casts even when active if cooldown varbit == 0
        assertTrue(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 47, true, false, true, true, 20, 10, 0));

        // Recast on cooldown disabled: skips while active, casts when expired
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 47, true, false, false, true, 20, 10, 0));
        assertTrue(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 47, false, false, false, true, 20, 10, 0));

        // Wrong spellbook, <47 Magic, missing runes, active cooldown, chat cooldown, or 4-tick debounce
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, standard, 99, false, false, true, true, 20, 10, 0));
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 46, false, false, true, true, 20, 10, 0));
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 99, false, false, true, false, 20, 10, 0));
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 99, false, true, true, true, 20, 10, 0));
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 99, false, false, true, true, 20, 10, 25));
        assertFalse(ArdyKnightDecisionEngine.shouldCastShadowVeil(
                true, arceuus, 99, false, false, true, true, 20, 17, 0));
    }

    @Test
    public void testDodgyNecklaceEquipConditions()
    {
        assertTrue(ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(true, false, true, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(true, true, true, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(true, false, false, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(false, false, true, 10, 5));
        assertFalse(ArdyKnightDecisionEngine.shouldEquipDodgyNecklace(true, false, true, 10, 9));
    }

    @Test
    public void testPriorityActionResolutionAndStunHandling()
    {
        // Hover off -> always NONE
        assertEquals(PlannedAction.NONE, ArdyKnightDecisionEngine.resolvePriorityAction(
                false, true, true, true, true, true, true, false, false, 10, 28));

        // Strict priority: EAT > DODGY > POUCH > SHADOW_VEIL > PICKPOCKET
        assertEquals(PlannedAction.EAT_FOOD, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, true, true, true, true, true, true, true, false, 10, 28));
        assertEquals(PlannedAction.EQUIP_DODGY, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, true, true, true, true, true, true, false, 10, 28));
        assertEquals(PlannedAction.OPEN_COIN_POUCHES, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, true, true, true, true, true, false, 10, 28));
        assertEquals(PlannedAction.CAST_SHADOW_VEIL, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, true, true, true, true, false, 10, 28));

        // Stun blocks PICKPOCKET when pauseWhileStunned == true, allows when false
        assertEquals(PlannedAction.NONE, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, false, true, true, true, false, 10, 28));
        assertEquals(PlannedAction.PICKPOCKET, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, false, true, false, true, false, 10, 28));

        // Out of food stop or pouch cap blocks PICKPOCKET
        assertEquals(PlannedAction.NONE, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, false, true, true, false, true, 10, 28));
        assertEquals(PlannedAction.NONE, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, false, true, true, false, false, 28, 28));

        // Normal pickpocket
        assertEquals(PlannedAction.PICKPOCKET, ArdyKnightDecisionEngine.resolvePriorityAction(
                true, false, false, false, false, true, true, false, false, 10, 28));
    }

    @Test
    public void testHoverGeometryHullPaddingAndTile()
    {
        Rectangle hull = new Rectangle(100, 100, 30, 50);
        Polygon tilePoly = new Polygon(new int[]{90, 140, 140, 90}, new int[]{140, 140, 175, 175}, 4);

        assertTrue(ArdyKnightDecisionEngine.isPointOverKnight(new Point(115, 125), hull, tilePoly, false, 0));
        assertTrue(ArdyKnightDecisionEngine.isPointOverKnight(new Point(97, 125), hull, tilePoly, false, 4));
        assertFalse(ArdyKnightDecisionEngine.isPointOverKnight(new Point(94, 125), hull, tilePoly, false, 4));

        // Inside tile poly below hull
        assertTrue(ArdyKnightDecisionEngine.isPointOverKnight(new Point(115, 165), hull, tilePoly, true, 4));
        assertFalse(ArdyKnightDecisionEngine.isPointOverKnight(new Point(115, 165), hull, tilePoly, false, 4));

        assertFalse(ArdyKnightDecisionEngine.isPointOverKnight(null, hull, tilePoly, true, 4));
        assertFalse(ArdyKnightDecisionEngine.isPointOverKnight(new Point(-1, -1), hull, tilePoly, true, 4));
    }

    @Test
    public void testMenuIdentifierAndNpcActionMapping()
    {
        assertEquals(2, ArdyKnightDecisionEngine.resolveInventoryCcOpIdentifier(
                new String[]{null, "Open-all", "Open", "Use", null, null, null, "Destroy"},
                null,
                "Open-all",
                99));
        assertEquals(3, ArdyKnightDecisionEngine.resolveInventoryCcOpIdentifier(
                null,
                new String[]{"Open-all", "Open", null, null, "Destroy"},
                "Open",
                99));

        assertEquals(MenuAction.NPC_THIRD_OPTION, ArdyKnightDecisionEngine.resolveNpcMenuAction(
                new String[]{"Talk-to", "Attack", "Pickpocket", null, "Examine"},
                "Pickpocket"));
        assertEquals(MenuAction.NPC_FIRST_OPTION, ArdyKnightDecisionEngine.resolveNpcMenuAction(
                new String[]{"Pickpocket", "Talk-to", null, null, null},
                "Pickpocket"));
    }

    @Test
    public void testLeftClickPickpocketMenuSwap()
    {
        ArdyKnightPlugin plugin = new ArdyKnightPlugin();

        NPC knight = mock(NPC.class);
        when(knight.getId()).thenReturn(NpcID.KNIGHT_OF_ARDOUGNE);
        when(knight.getName()).thenReturn("Knight of Ardougne");

        Menu root = mock(Menu.class);
        MenuEntry cancel = mock(MenuEntry.class);
        when(cancel.getOption()).thenReturn("Cancel");
        MenuEntry pickpocket = mock(MenuEntry.class);
        when(pickpocket.getOption()).thenReturn("Pickpocket");
        when(pickpocket.getTarget()).thenReturn("<col=ffff00>Knight of Ardougne<col=ff00> (level-46)");
        when(pickpocket.getNpc()).thenReturn(knight);
        MenuEntry talkTo = mock(MenuEntry.class);
        when(talkTo.getOption()).thenReturn("Talk-to");
        when(talkTo.getTarget()).thenReturn("<col=ffff00>Knight of Ardougne<col=ff00> (level-46)");
        when(talkTo.getNpc()).thenReturn(knight);

        MenuEntry[] entries = new MenuEntry[]{cancel, pickpocket, talkTo};
        when(root.getMenuEntries()).thenReturn(entries);

        assertTrue(plugin.swapPickpocketToTopIfKnight(root));
        assertSame(pickpocket, entries[entries.length - 1]);
        verify(root).setMenuEntries(entries);

        // Non-Knight menu must remain untouched
        Menu bankerRoot = mock(Menu.class);
        MenuEntry bankerTalk = mock(MenuEntry.class);
        when(bankerTalk.getOption()).thenReturn("Talk-to");
        when(bankerTalk.getTarget()).thenReturn("<col=ffff00>Banker");
        MenuEntry[] bankerEntries = new MenuEntry[]{cancel, pickpocket, bankerTalk};
        when(bankerRoot.getMenuEntries()).thenReturn(bankerEntries);

        assertFalse(plugin.swapPickpocketToTopIfKnight(bankerRoot));
        verify(bankerRoot, never()).setMenuEntries(bankerEntries);
    }

    @Test
    public void testSupplyCalculatorBankAndGeFilters()
    {
        ArdyKnightConfig config = mock(ArdyKnightConfig.class);
        when(config.preferredFood()).thenReturn(ArdyKnightFood.MONKFISH);
        when(config.targetFoodCount()).thenReturn(8);
        when(config.targetDodgyNecklaceCount()).thenReturn(5);
        when(config.includeShadowVeilRunes()).thenReturn(true);
        when(config.targetShadowVeilCasts()).thenReturn(50); // 250 each of Earth/Fire/Cosmic
        when(config.includeRogueOutfit()).thenReturn(true);
        when(config.includeArdyCloakOrCape()).thenReturn(true);

        Client client = mock(Client.class);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(3); // Earth
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(300);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(4); // Fire
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_2)).thenReturn(100); // Missing (< 250)
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_3)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_3)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(0);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(0);

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.DIVINE_RUNE_POUCH, 1),
                new Item(ItemID.MONKFISH, 4),
                new Item(ItemID.DODGY_NECKLACE, 2),
                new Item(ItemID.COSMICRUNE, 300)
        });

        ItemContainer equip = mock(ItemContainer.class);
        when(equip.getItems()).thenReturn(new Item[]{
                new Item(ItemID.ROGUESDEN_HELM, 1),
                new Item(ItemID.ROGUESDEN_BODY, 1),
                new Item(ItemID.ARDY_CAPE_HARD, 1),
                new Item(ItemID.DODGY_NECKLACE, 1)
        });

        ArdyKnightSupplyCalculator calculator = new ArdyKnightSupplyCalculator(client, config);

        Set<Integer> bankMissing = calculator.getMissingBankItemIds(client, inv, equip);
        assertTrue(bankMissing.contains(ItemID.MONKFISH));
        assertTrue(bankMissing.contains(ItemID.DODGY_NECKLACE));
        assertTrue(bankMissing.contains(ItemID.FIRERUNE));
        assertFalse(bankMissing.contains(ItemID.EARTHRUNE));
        assertFalse(bankMissing.contains(ItemID.COSMICRUNE));
        assertTrue(bankMissing.contains(ItemID.ROGUESDEN_LEGS));
        assertTrue(bankMissing.contains(ItemID.ROGUESDEN_GLOVES));
        assertTrue(bankMissing.contains(ItemID.ROGUESDEN_BOOTS));
        assertFalse(bankMissing.contains(ItemID.ROGUESDEN_HELM));
        assertFalse(bankMissing.contains(ItemID.ROGUESDEN_BODY));
        assertFalse(bankMissing.contains(ItemID.ARDY_CAPE_HARD));
        assertFalse(bankMissing.contains(ItemID.DIVINE_RUNE_POUCH));

        // Bank snapshot covers Dodgy necklaces & Fire runes, still short on Monkfish
        Map<Integer, Integer> bankCounts = new HashMap<>();
        bankCounts.put(ItemID.DODGY_NECKLACE, 10);
        bankCounts.put(ItemID.FIRERUNE, 500);
        bankCounts.put(ItemID.MONKFISH, 2);

        Set<Integer> geMissing = calculator.getMissingTradeableItemIds(
                client, inv, equip, id -> bankCounts.getOrDefault(id, 0), true);

        assertTrue(geMissing.contains(ItemID.MONKFISH));
        assertFalse(geMissing.contains(ItemID.DODGY_NECKLACE));
        assertFalse(geMissing.contains(ItemID.FIRERUNE));
        // Untradeables must NEVER appear in GE filter
        assertFalse(geMissing.contains(ItemID.ROGUESDEN_LEGS));
        assertFalse(geMissing.contains(ItemID.ARDY_CAPE_HARD));
        assertFalse(geMissing.contains(ItemID.DIVINE_RUNE_POUCH));
    }
}
