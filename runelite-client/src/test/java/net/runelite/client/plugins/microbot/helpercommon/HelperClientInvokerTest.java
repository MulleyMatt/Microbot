package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import org.junit.Test;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperClientInvokerTest
{
    @Test
    public void testResolveInventoryCcOpIdentifier()
    {
        assertEquals(2, HelperClientInvoker.resolveInventoryCcOpIdentifier(
                new String[]{null, "<col=ff9040>Commune</col>", null},
                null,
                "Commune",
                1
        ));
        assertEquals(3, HelperClientInvoker.resolveInventoryCcOpIdentifier(
                null,
                new String[]{"Eat", "Wield", "Drop"},
                "Wield",
                2
        ));
        assertEquals(4, HelperClientInvoker.resolveInventoryCcOpIdentifier(
                null,
                null,
                "Missing",
                4
        ));
    }

    @Test
    public void testInvokeInventoryActionUsesVisibleBoundsAndResolvedIdentifier()
    {
        Client client = mock(Client.class);
        Widget invContainer = mock(Widget.class);
        Widget slotWidget = mock(Widget.class);
        ItemComposition comp = mock(ItemComposition.class);

        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{null, slotWidget});
        when(slotWidget.isHidden()).thenReturn(false);
        Rectangle expectedBounds = new Rectangle(610, 240, 32, 32);
        when(slotWidget.getBounds()).thenReturn(expectedBounds);
        when(slotWidget.getActions()).thenReturn(new String[]{null, "Commune", null});
        when(client.getItemDefinition(ItemID.MM2_ROYAL_SEED_POD)).thenReturn(comp);

        HelperClientInvoker invoker = new HelperClientInvoker();
        List<NewMenuEntry> entries = new ArrayList<>();
        List<Rectangle> boundsList = new ArrayList<>();
        invoker.setInvokeActionForTest((entry, rect) -> {
            entries.add(entry);
            boundsList.add(rect);
        });

        assertFalse(invoker.invokeInventoryAction(client, -1, ItemID.MM2_ROYAL_SEED_POD, "Commune", "Royal seed pod", 2));
        assertTrue(invoker.invokeInventoryAction(client, 1, ItemID.MM2_ROYAL_SEED_POD, "Commune", "<col=ff9040>Royal seed pod</col>", 1));

        assertEquals(1, entries.size());
        NewMenuEntry entry = entries.get(0);
        assertEquals("Commune", entry.getOption());
        assertEquals("<col=ff9040>Royal seed pod</col>", entry.getTarget());
        assertEquals(2, entry.getIdentifier());
        assertEquals(MenuAction.CC_OP, entry.getType());
        assertEquals(1, entry.getParam0());
        assertEquals(InterfaceID.Inventory.ITEMS, entry.getParam1());
        assertEquals(ItemID.MM2_ROYAL_SEED_POD, entry.getItemId());
        assertEquals(expectedBounds, boundsList.get(0));
    }

    @Test
    public void testInvokeSpellWidgetFallsBackToDefaultRectangleWhenHidden()
    {
        Client client = mock(Client.class);
        Widget spellWidget = mock(Widget.class);
        when(client.getWidget(InterfaceID.MagicSpellbook.SHADOW_VEIL)).thenReturn(spellWidget);
        when(spellWidget.isHidden()).thenReturn(true);

        HelperClientInvoker invoker = new HelperClientInvoker();
        List<NewMenuEntry> entries = new ArrayList<>();
        List<Rectangle> boundsList = new ArrayList<>();
        invoker.setInvokeActionForTest((entry, rect) -> {
            entries.add(entry);
            boundsList.add(rect);
        });

        assertTrue(invoker.invokeSpellWidget(client, InterfaceID.MagicSpellbook.SHADOW_VEIL, "Shadow Veil"));
        assertEquals(1, entries.size());
        NewMenuEntry entry = entries.get(0);
        assertEquals("Cast", entry.getOption());
        assertEquals("<col=00ff00>Shadow Veil</col>", entry.getTarget());
        assertEquals(1, entry.getIdentifier());
        assertEquals(-1, entry.getParam0());
        assertEquals(InterfaceID.MagicSpellbook.SHADOW_VEIL, entry.getParam1());
        assertEquals(-1, entry.getItemId());
        assertEquals(new Rectangle(1, 1, 1, 1), boundsList.get(0));
    }
}
