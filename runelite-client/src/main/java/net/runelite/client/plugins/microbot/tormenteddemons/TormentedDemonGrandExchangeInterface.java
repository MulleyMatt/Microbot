package net.runelite.client.plugins.microbot.tormenteddemons;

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
 * Injects a 1-click "Tormented Demon Supplies" filter button into the Grand Exchange search bar
 * via {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class TormentedDemonGrandExchangeInterface
{
    public static final String SEARCH_TAG = "td-supplies";

    private final HelperGrandExchangeFilterBar delegate;

    @Inject
    public TormentedDemonGrandExchangeInterface(
            Client client,
            ClientThread clientThread,
            TormentedDemonSupplyCalculator supplyCalculator,
            TormentedDemonConfig config,
            ItemManager itemManager)
    {
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                SEARCH_TAG,
                "Filter Tormented Demon Supplies",
                SpriteID.Staticons2.SLAYER,
                config::enableGeFilter,
                supplyCalculator::getMissingTradeableItemIds
        );
    }

    public boolean isActive()
    {
        return delegate.isActive();
    }

    public void setActive(boolean active)
    {
        delegate.setActive(active);
    }

    public boolean isAtGrandExchange()
    {
        return delegate.isAtGrandExchange();
    }

    public void onScriptPostFired(ScriptPostFired event)
    {
        delegate.onScriptPostFired(event);
    }

    public void init()
    {
        delegate.init();
    }

    public void toggle()
    {
        delegate.toggle();
    }

    public void activate()
    {
        delegate.activate();
    }

    public void close()
    {
        delegate.close();
    }

    public void destroy()
    {
        delegate.destroy();
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        delegate.onGrandExchangeSearched(event);
    }

    public void refreshMissingTradeableIds()
    {
        delegate.refreshMissingTradeableIds();
    }

    public void cleanupWidgets()
    {
        delegate.cleanupWidgets();
    }
}
