package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.OfferedTaskChoice;
import org.junit.Test;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class MortimerWidgetScannerTest
{
    @Test
    public void testParseAmountRange()
    {
        assertArrayEquals(new int[]{35, 50}, MortimerWidgetScanner.parseAmountRange("Amount: 35 to 50"));
        assertArrayEquals(new int[]{80, 120}, MortimerWidgetScanner.parseAmountRange("<col=ffffff>Amount: 80 to 120</col>"));
        assertNull(MortimerWidgetScanner.parseAmountRange("Amount: 120 to 80"));
        assertNull(MortimerWidgetScanner.parseAmountRange("Not an amount"));
        assertNull(MortimerWidgetScanner.parseAmountRange(null));
        assertNull(MortimerWidgetScanner.parseAmountRange("   "));
    }

    @Test
    public void testParseModifierText()
    {
        assertModifier(MortimerModifierType.POINTS, 5, MortimerWidgetScanner.parseModifierText("+5 Slayer points"));
        assertModifier(MortimerModifierType.POINTS, 10, MortimerWidgetScanner.parseModifierText("+10 Slayer points"));
        assertModifier(MortimerModifierType.QUANTITY, -20, MortimerWidgetScanner.parseModifierText("-20 tasks"));
        assertModifier(MortimerModifierType.QUANTITY, 75, MortimerWidgetScanner.parseModifierText("+75 tasks"));
        assertModifier(MortimerModifierType.XP_BOOST, 25, MortimerWidgetScanner.parseModifierText("+25% Slayer XP"));
        assertModifier(MortimerModifierType.SUPERIOR_CHANCE, 150, MortimerWidgetScanner.parseModifierText("+150% superior"));
        assertModifier(MortimerModifierType.CLUES, 100, MortimerWidgetScanner.parseModifierText("+100% clue"));

        assertNull(MortimerWidgetScanner.parseModifierText(null));
        assertNull(MortimerWidgetScanner.parseModifierText(""));
        assertNull(MortimerWidgetScanner.parseModifierText("Choose a task"));
    }

    @Test
    public void testScanAndMergeTwoChoiceRowContainerLayoutFallsBackToWidgetText()
    {
        Rectangle frameBounds = new Rectangle(100, 50, 320, 260);
        Rectangle contentBounds = new Rectangle(110, 80, 300, 220);

        Widget row1 = widgetWithBounds(new Rectangle(120, 90, 280, 80));
        Widget row1Title = textWidget("Cockatrice", new Rectangle(130, 100, 120, 18));
        Widget row1Amt = textWidget("Amount: 35 to 50", new Rectangle(130, 124, 130, 16));
        Widget row1Mod = textWidget("+5 Slayer points", new Rectangle(130, 144, 130, 16));
        when(row1.getStaticChildren()).thenReturn(new Widget[]{row1Title, row1Amt, row1Mod});

        Widget row2 = widgetWithBounds(new Rectangle(120, 180, 280, 80));
        Widget row2Title = textWidget("Gryphons", new Rectangle(130, 190, 120, 18));
        Widget row2Amt = textWidget("Amount: 80 to 120", new Rectangle(130, 214, 130, 16));
        Widget row2Mod = textWidget("+10 Slayer points", new Rectangle(130, 234, 130, 16));
        when(row2.getStaticChildren()).thenReturn(new Widget[]{row2Title, row2Amt, row2Mod});

        Widget content = widgetWithBounds(contentBounds);
        when(content.getStaticChildren()).thenReturn(new Widget[]{row1, row2});
        Widget frame = widgetWithBounds(frameBounds);

        List<OfferedTaskChoice> result = MortimerWidgetScanner.scanAndMerge(
                content, frame, Collections.emptyList());

        assertEquals(2, result.size());

        OfferedTaskChoice first = result.get(0);
        assertSame(MortimerTask.COCKATRICE, first.getTask());
        assertEquals(35, first.getDisplayedMin());
        assertEquals(50, first.getDisplayedMax());
        assertModifier(MortimerModifierType.POINTS, 5, first.getModifier());
        assertEquals(new Rectangle(120, 90, 280, 80), first.getCardBounds());

        OfferedTaskChoice second = result.get(1);
        assertSame(MortimerTask.GRYPHONS, second.getTask());
        assertEquals(80, second.getDisplayedMin());
        assertEquals(120, second.getDisplayedMax());
        assertModifier(MortimerModifierType.POINTS, 10, second.getModifier());
        assertEquals(new Rectangle(120, 180, 280, 80), second.getCardBounds());

        assertFalse("Row container card bounds must not overlap",
                first.getCardBounds().intersects(second.getCardBounds()));
    }

    @Test
    public void testScanAndMergeThreeChoiceFlatDynamicChildLayout()
    {
        Rectangle frameBounds = new Rectangle(100, 40, 320, 300);
        Rectangle contentBounds = new Rectangle(110, 70, 300, 250);

        Widget[] dynamicChildren = new Widget[]{
                textWidget("Smoke devils", new Rectangle(130, 85, 140, 18)),
                textWidget("Amount: 80 to 120", new Rectangle(130, 106, 140, 16)),
                textWidget("+25% Slayer XP", new Rectangle(130, 125, 140, 16)),

                textWidget("Nechryael", new Rectangle(130, 165, 140, 18)),
                textWidget("Amount: 150 to 200", new Rectangle(130, 186, 140, 16)),
                textWidget("+150% superior", new Rectangle(130, 205, 140, 16)),

                textWidget("Venators", new Rectangle(130, 245, 140, 18)),
                textWidget("Amount: 120 to 180", new Rectangle(130, 266, 140, 16)),
                textWidget("-20 tasks", new Rectangle(130, 285, 140, 16))
        };

        Widget content = widgetWithBounds(contentBounds);
        when(content.getDynamicChildren()).thenReturn(dynamicChildren);
        Widget frame = widgetWithBounds(frameBounds);

        List<OfferedTaskChoice> result = MortimerWidgetScanner.scanAndMerge(content, frame, null);

        assertEquals(3, result.size());
        assertSame(MortimerTask.SMOKE_DEVILS, result.get(0).getTask());
        assertModifier(MortimerModifierType.XP_BOOST, 25, result.get(0).getModifier());
        assertSame(MortimerTask.NECHRYAELS, result.get(1).getTask());
        assertModifier(MortimerModifierType.SUPERIOR_CHANCE, 150, result.get(1).getModifier());
        assertSame(MortimerTask.VENATORS, result.get(2).getTask());
        assertModifier(MortimerModifierType.QUANTITY, -20, result.get(2).getModifier());

        for (OfferedTaskChoice c : result)
        {
            assertNotNull(c.getCardBounds());
            assertFalse(c.getCardBounds().isEmpty());
        }
        assertFalse(result.get(0).getCardBounds().intersects(result.get(1).getCardBounds()));
        assertFalse(result.get(1).getCardBounds().intersects(result.get(2).getCardBounds()));
        assertFalse(result.get(0).getCardBounds().intersects(result.get(2).getCardBounds()));
    }

    @Test
    public void testScanAndMergePreservesVarbitModifierAndAppliesScannedBounds()
    {
        Rectangle contentBounds = new Rectangle(100, 100, 300, 200);
        Widget r1Title = textWidget("Bloodvelds", new Rectangle(120, 120, 120, 18));
        Widget r1Amt = textWidget("Amount: 130 to 170", new Rectangle(120, 140, 130, 16));
        Widget r1Mod = textWidget("+5 Slayer points", new Rectangle(120, 158, 130, 16));
        Widget row1 = widgetWithBounds(new Rectangle(110, 110, 280, 75));
        when(row1.getStaticChildren()).thenReturn(new Widget[]{r1Title, r1Amt, r1Mod});

        Widget r2Title = textWidget("Dark beasts", new Rectangle(120, 205, 120, 18));
        Widget r2Amt = textWidget("Amount: 40 to 60", new Rectangle(120, 225, 130, 16));
        Widget r2Mod = textWidget("+100% clue", new Rectangle(120, 243, 130, 16));
        Widget row2 = widgetWithBounds(new Rectangle(110, 195, 280, 75));
        when(row2.getStaticChildren()).thenReturn(new Widget[]{r2Title, r2Amt, r2Mod});

        Widget content = widgetWithBounds(contentBounds);
        when(content.getStaticChildren()).thenReturn(new Widget[]{row1, row2});

        OfferedTaskChoice varbit1 = OfferedTaskChoice.builder()
                .slotIndex(0)
                .task(MortimerTask.BLOODVELDS)
                .modifier(MortimerModifier.builder()
                        .type(MortimerModifierType.XP_BOOST)
                        .signedValue(40)
                        .rawLabel("+40% XP")
                        .build())
                .displayedMin(120)
                .displayedMax(180)
                .build();

        OfferedTaskChoice varbit2 = OfferedTaskChoice.builder()
                .slotIndex(1)
                .task(MortimerTask.DARK_BEASTS)
                .modifier(MortimerModifier.none())
                .displayedMin(40)
                .displayedMax(60)
                .build();

        List<OfferedTaskChoice> merged = MortimerWidgetScanner.scanAndMerge(
                content, null, Arrays.asList(varbit1, varbit2));

        assertEquals(2, merged.size());

        // Varbit modifier wins when present; scanned bounds & amounts are merged
        OfferedTaskChoice first = merged.get(0);
        assertSame(MortimerTask.BLOODVELDS, first.getTask());
        assertModifier(MortimerModifierType.XP_BOOST, 40, first.getModifier());
        assertEquals(new Rectangle(110, 110, 280, 75), first.getCardBounds());
        assertEquals(130, first.getDisplayedMin());
        assertEquals(170, first.getDisplayedMax());

        // When varbit modifier is NONE, scanned widget modifier fills in
        OfferedTaskChoice second = merged.get(1);
        assertSame(MortimerTask.DARK_BEASTS, second.getTask());
        assertModifier(MortimerModifierType.CLUES, 100, second.getModifier());
        assertEquals(new Rectangle(110, 195, 280, 75), second.getCardBounds());
    }

    private static void assertModifier(MortimerModifierType expectedType, int expectedValue, MortimerModifier actual)
    {
        assertNotNull(actual);
        assertEquals(expectedType, actual.getType());
        assertEquals(expectedValue, actual.getSignedValue());
    }

    private static Widget widgetWithBounds(Rectangle bounds)
    {
        Widget w = mock(Widget.class);
        when(w.isHidden()).thenReturn(false);
        when(w.getBounds()).thenReturn(bounds);
        return w;
    }

    private static Widget textWidget(String text, Rectangle bounds)
    {
        Widget w = widgetWithBounds(bounds);
        when(w.getText()).thenReturn(text);
        return w;
    }
}
