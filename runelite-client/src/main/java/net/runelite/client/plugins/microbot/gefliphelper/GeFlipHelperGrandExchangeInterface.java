package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.api.Client;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 1-click Grand Exchange search filter delegating to {@link HelperGrandExchangeFilterBar}
 * with rank-order preservation enabled so the Top N flips appear in profit order.
 */
@Singleton
public class GeFlipHelperGrandExchangeInterface
{
    public static final String SEARCH_TAG = "ge-flip-helper";

    private final Client client;
    private final HelperGrandExchangeFilterBar delegate;

    private Supplier<Collection<Integer>> flipIdsSupplier = Collections::emptyList;
    private Supplier<String> titleSupplier = () -> "Top GE Flips";

    @Inject
    public GeFlipHelperGrandExchangeInterface(
            Client client,
            ClientThread clientThread,
            ItemManager itemManager,
            GeFlipHelperConfig config)
    {
        this.client = client;
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                SEARCH_TAG,
                "Filter Top GE Flips",
                SpriteID.Mapfunction.GRAND_EXCHANGE,
                config != null ? config::enableGeSearchFilter : () -> true,
                () -> flipIdsSupplier.get()
        );
        this.delegate.setPreserveOrder(true);
        this.delegate.setActiveTitleSupplier(() -> titleSupplier.get());
    }

    public void setFlipIdsSupplier(Supplier<Collection<Integer>> supplier)
    {
        this.flipIdsSupplier = supplier != null ? supplier : Collections::emptyList;
    }

    public void setActiveTitleSupplier(Supplier<String> supplier)
    {
        this.titleSupplier = supplier != null ? supplier : () -> "Top GE Flips";
    }

    public boolean isActive()
    {
        return delegate.isActive();
    }

    public boolean isAtGrandExchange()
    {
        return delegate.isAtGrandExchange();
    }

    public void init()
    {
        delegate.init();
    }

    public void destroy()
    {
        delegate.destroy();
    }

    public void refreshCachedIds()
    {
        delegate.refreshMissingTradeableIds();
    }

    public void onScriptPostFired(ScriptPostFired event)
    {
        delegate.onScriptPostFired(event);
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        delegate.onGrandExchangeSearched(event);
    }

    /**
     * Annotates GE search result rows with rank and buy->sell prices after ScriptID.GE_ITEM_SEARCH (752).
     * Performs zero CS2 script calls.
     */
    public void annotateSearchResults(Map<Integer, FlipCandidate> visibleById)
    {
        if (client == null || !isActive() || visibleById == null || visibleById.isEmpty())
        {
            return;
        }
        String input = client.getVarcStrValue(VarClientID.MESLAYERINPUT);
        if (!SEARCH_TAG.equals(input))
        {
            return;
        }
        Widget results = client.getWidget(InterfaceID.Chatbox.MES_LAYER_SCROLLCONTENTS);
        if (results == null)
        {
            return;
        }
        Widget[] children = results.getDynamicChildren();
        if (children == null || children.length < 3)
        {
            return;
        }
        int resultCount = children.length / 3;
        for (int i = 0; i < resultCount; i++)
        {
            Widget nameWidget = children[i * 3 + 1];
            Widget iconWidget = children[i * 3 + 2];
            if (nameWidget == null || iconWidget == null)
            {
                continue;
            }
            int itemId = iconWidget.getItemId();
            FlipCandidate candidate = visibleById.get(itemId);
            if (candidate == null)
            {
                continue;
            }
            String label = "#" + candidate.getRank() + " " + candidate.getName()
                    + " (" + GeFlipCalculator.formatAbbreviated(candidate.getBuyPrice())
                    + "->" + GeFlipCalculator.formatAbbreviated(candidate.getSellPrice()) + ")";
            nameWidget.setText(label);
        }
    }
}
