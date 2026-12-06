package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Thin Grand Exchange supply filter wrapper delegating to {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class ArdyKnightGrandExchangeInterface
{
    public static final String SEARCH_TAG = "ardy-knight-supplies";

    private final HelperGrandExchangeFilterBar delegate;

    @Inject
    public ArdyKnightGrandExchangeInterface(
            Client client,
            ClientThread clientThread,
            ItemManager itemManager,
            ArdyKnightConfig config,
            ArdyKnightSupplyCalculator supplyCalculator)
    {
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                SEARCH_TAG,
                "Filter Ardy Knight Supplies",
                SpriteID.Staticons.THIEVING,
                config::enableGeFilter,
                supplyCalculator::getMissingTradeableItemIds
        );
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

    public void onScriptPostFired(ScriptPostFired event)
    {
        delegate.onScriptPostFired(event);
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        delegate.onGrandExchangeSearched(event);
    }
}
