package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.widgets.Widget;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperButtonSlotAllocatorTest
{
    private static Widget mockButtonWidget(int x, int y, int width, boolean hidden)
    {
        Widget w = mock(Widget.class);
        when(w.getOriginalX()).thenReturn(x);
        when(w.getOriginalY()).thenReturn(y);
        when(w.getOriginalWidth()).thenReturn(width);
        when(w.getWidth()).thenReturn(width);
        when(w.isHidden()).thenReturn(hidden);
        return w;
    }

    @Test
    public void testEmptyParentSelectsPreferredBankAndGeSlots()
    {
        Widget bankParent = mock(Widget.class);
        when(bankParent.getDynamicChildren()).thenReturn(new Widget[0]);
        assertEquals(380, HelperButtonSlotAllocator.findBankButtonX(bankParent));

        Widget geParent = mock(Widget.class);
        when(geParent.getDynamicChildren()).thenReturn(new Widget[0]);
        assertEquals(455, HelperButtonSlotAllocator.findGeButtonX(geParent));
    }

    @Test
    public void testOccupiedBankSlotsPushNextButtonTo290()
    {
        Widget bankParent = mock(Widget.class);
        Widget questHelperBtn = mockButtonWidget(408, 5, 25, false);
        Widget wgsBtn = mockButtonWidget(380, 5, 25, false);
        Widget tdBtn = mockButtonWidget(350, 5, 25, false);
        Widget vardorvisBtn = mockButtonWidget(320, 5, 25, false);

        when(bankParent.getDynamicChildren()).thenReturn(new Widget[]{
                questHelperBtn, wgsBtn, tdBtn, vardorvisBtn
        });

        assertEquals(290, HelperButtonSlotAllocator.findBankButtonX(bankParent));
    }

    @Test
    public void testIgnoresHiddenWideHeaderOtherRowAndOwnWidgets()
    {
        Widget bankParent = mock(Widget.class);
        Widget wideHeaderBg = mockButtonWidget(0, 5, 480, false);
        Widget hiddenBtn = mockButtonWidget(380, 5, 25, true);
        Widget otherRowWidget = mockButtonWidget(380, 50, 25, false);
        Widget ownBtn = mockButtonWidget(380, 5, 25, false);

        when(bankParent.getDynamicChildren()).thenReturn(new Widget[]{
                wideHeaderBg, hiddenBtn, otherRowWidget, ownBtn
        });

        assertEquals(380, HelperButtonSlotAllocator.findBankButtonX(bankParent, ownBtn));
    }

    @Test
    public void testGeSequentialAllocationStepsLeftWithoutOverlap()
    {
        Widget geParent = mock(Widget.class);
        Widget questHelper = mockButtonWidget(480, 0, 20, false);
        Widget slot1 = mockButtonWidget(455, 0, 20, false);
        Widget slot2 = mockButtonWidget(430, 0, 20, false);
        Widget slot3 = mockButtonWidget(405, 0, 20, false);
        Widget slot4 = mockButtonWidget(380, 0, 20, false);

        when(geParent.getDynamicChildren()).thenReturn(new Widget[]{
                questHelper, slot1, slot2, slot3, slot4
        });

        assertEquals(355, HelperButtonSlotAllocator.findGeButtonX(geParent));
    }

    @Test
    public void testPureRangeSolverFallsBackWhenAllSlotsFull()
    {
        assertEquals(120, HelperButtonSlotAllocator.findAvailableX(
                Collections.singletonList(new int[]{100, 118}),
                120,
                20,
                25,
                80
        ));

        assertEquals(120, HelperButtonSlotAllocator.findAvailableX(
                Arrays.asList(new int[]{120, 140}, new int[]{95, 115}, new int[]{70, 90}),
                120,
                20,
                25,
                80
        ));
    }
}
