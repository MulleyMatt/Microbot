package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class HelperFilterBarTest
{
    @Test
    public void testBankFilterCanonicalizesAndClearsOnClose()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        BankSearch bankSearch = mock(BankSearch.class);
        ItemManager itemManager = mock(ItemManager.class);

        int notedShark = ItemID.SHARK + 1;
        when(itemManager.canonicalize(notedShark)).thenReturn(ItemID.SHARK);
        when(itemManager.canonicalize(ItemID.SHARK)).thenReturn(ItemID.SHARK);
        when(itemManager.canonicalize(ItemID.MONKFISH)).thenReturn(ItemID.MONKFISH);

        HelperBankFilterBar bar = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "Test Supplies",
                SpriteID.Staticons.ATTACK,
                () -> true,
                () -> Collections.singleton(ItemID.SHARK)
        );

        assertTrue(bar.shouldShowItem(ItemID.MONKFISH));

        bar.activateFilter();
        assertTrue(bar.isActive());
        assertTrue(bar.shouldShowItem(ItemID.SHARK));
        assertTrue(bar.shouldShowItem(notedShark));
        assertFalse(bar.shouldShowItem(ItemID.MONKFISH));

        bar.closeFilter();
        assertFalse(bar.isActive());
        assertTrue(bar.shouldShowItem(ItemID.MONKFISH));
    }

    @Test
    public void testGeFilterFiltersUntradeablesAndConsumesMatchingSearchTag()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        ItemManager itemManager = mock(ItemManager.class);

        ItemComposition tradeableComp = mock(ItemComposition.class);
        when(tradeableComp.isGeTradeable()).thenReturn(true);
        ItemComposition untradeableComp = mock(ItemComposition.class);
        when(untradeableComp.isGeTradeable()).thenReturn(false);

        when(itemManager.getItemComposition(ItemID.ANGLERFISH)).thenReturn(tradeableComp);
        when(itemManager.getItemComposition(ItemID.BOOK_OF_THE_DEAD)).thenReturn(untradeableComp);

        HelperGrandExchangeFilterBar bar = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                "test-tag",
                "Filter Test",
                SpriteID.Staticons.ATTACK,
                () -> true,
                () -> new LinkedHashSet<>(Arrays.asList(ItemID.ANGLERFISH, ItemID.BOOK_OF_THE_DEAD))
        );

        bar.refreshMissingTradeableIds();
        assertArrayEquals(new short[]{(short) ItemID.ANGLERFISH}, bar.getCachedMissingTradeableIds());

        GrandExchangeSearched unrelated = new GrandExchangeSearched();
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("lobster");
        bar.onGrandExchangeSearched(unrelated);
        assertFalse(unrelated.isConsumed());
        verify(client, never()).setGeSearchResultIds(any());

        GrandExchangeSearched matching = new GrandExchangeSearched();
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("test-tag");
        bar.onGrandExchangeSearched(matching);
        assertTrue(matching.isConsumed());
        verify(client).setGeSearchResultIndex(0);
        verify(client).setGeSearchResultCount(1);
        verify(client).setGeSearchResultIds(new short[]{(short) ItemID.ANGLERFISH});

        bar.setMissingTradeableIdsSupplier(() -> Collections.singleton(ItemID.BOOK_OF_THE_DEAD));
        bar.refreshMissingTradeableIds();
        assertArrayEquals(new short[0], bar.getCachedMissingTradeableIds());

        Player localPlayer = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(localPlayer);
        when(localPlayer.getWorldLocation()).thenReturn(new WorldPoint(3164, 3489, 0));
        assertTrue(bar.isAtGrandExchange());
        when(localPlayer.getWorldLocation()).thenReturn(new WorldPoint(3222, 3218, 0));
        assertFalse(bar.isAtGrandExchange());
    }

    @Test
    public void testBankFilterAutoActivateOnOpenAndDynamicSupplier()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        BankSearch bankSearch = mock(BankSearch.class);
        ItemManager itemManager = mock(ItemManager.class);
        Widget universe = mock(Widget.class);
        Widget bgChild = mock(Widget.class);
        Widget iconChild = mock(Widget.class);

        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(universe);
        when(universe.isHidden()).thenReturn(false);
        when(universe.createChild(-1, WidgetType.GRAPHIC)).thenReturn(bgChild, iconChild);
        when(itemManager.canonicalize(anyInt())).thenAnswer(inv -> inv.getArgument(0));

        HelperBankFilterBar bar = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "Auto Supplies",
                SpriteID.Staticons.ATTACK,
                () -> true,
                Collections::emptySet
        );
        bar.setMissingIdsSupplier(() -> Collections.singleton(ItemID.SHARK));
        bar.setAutoActivateOnOpenSupplier(() -> true);

        bar.init();
        assertTrue(bar.isActive());
        assertTrue(bar.shouldShowItem(ItemID.SHARK));

        bar.destroy();
        assertFalse(bar.isActive());
    }

    @Test
    public void testGeFilterPreserveOrderOption()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        ItemManager itemManager = mock(ItemManager.class);

        ItemComposition tradeableComp = mock(ItemComposition.class);
        when(tradeableComp.isGeTradeable()).thenReturn(true);
        when(itemManager.getItemComposition(anyInt())).thenReturn(tradeableComp);

        // Input deliberately not sorted ascending
        java.util.List<Integer> rankedIds = Arrays.asList(ItemID.SHARK, ItemID.COINS, ItemID.ANGLERFISH);

        HelperGrandExchangeFilterBar bar = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                "order-tag",
                "Filter Order",
                SpriteID.Staticons.ATTACK,
                () -> true,
                () -> rankedIds
        );

        // Default sorts ascending (TreeSet)
        assertFalse(bar.isPreserveOrder());
        bar.refreshMissingTradeableIds();
        short[] sorted = bar.getCachedMissingTradeableIds();
        assertTrue(sorted[0] < sorted[1] && sorted[1] < sorted[2]);

        // With preserveOrder=true, input rank order is preserved (LinkedHashSet)
        bar.setPreserveOrder(true);
        assertTrue(bar.isPreserveOrder());
        bar.refreshMissingTradeableIds();
        assertArrayEquals(
                new short[]{(short) ItemID.SHARK, (short) ItemID.COINS, (short) ItemID.ANGLERFISH},
                bar.getCachedMissingTradeableIds()
        );
    }

    @Test
    public void testGeFilterInitDoesNotThrowNpeAndSupportsAutoActivate()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        ItemManager itemManager = mock(ItemManager.class);
        Player localPlayer = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(localPlayer);
        when(localPlayer.getWorldLocation()).thenReturn(new WorldPoint(3164, 3489, 0));

        Widget mesLayer = mock(Widget.class);
        Widget bgChild = mock(Widget.class);
        Widget iconChild = mock(Widget.class);
        Widget titleChild = mock(Widget.class);
        when(client.getWidget(InterfaceID.Chatbox.MES_LAYER)).thenReturn(mesLayer);
        when(mesLayer.isHidden()).thenReturn(false);
        when(mesLayer.createChild(-1, WidgetType.GRAPHIC)).thenReturn(bgChild, iconChild, bgChild, iconChild);
        when(mesLayer.createChild(-1, WidgetType.TEXT)).thenReturn(titleChild, titleChild);

        ItemComposition tradeableComp = mock(ItemComposition.class);
        when(tradeableComp.isGeTradeable()).thenReturn(true);
        when(itemManager.getItemComposition(ItemID.SHARK)).thenReturn(tradeableComp);

        HelperGrandExchangeFilterBar bar = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                "ge-flip-helper",
                "Filter Flips",
                SpriteID.Staticons.ATTACK,
                () -> true,
                () -> Collections.singletonList(ItemID.SHARK)
        );
        bar.setActiveTitleSupplier(() -> "Top Flips");
        bar.setAutoActivateOnOpenSupplier(() -> true);

        // First init creates widgets and auto-activates without NPE
        bar.init();
        assertTrue(bar.isActive());
        verify(client).setVarcStrValue(VarClientID.MESLAYERINPUT, "ge-flip-helper");
        verify(client).setVarcIntValue(VarClientID.MESLAYERMODE, 14);

        // Second init (re-opening GE search) cleans up old widgets before setting parent and succeeds without NPE
        bar.init();
        assertTrue(bar.isActive());
    }
}
