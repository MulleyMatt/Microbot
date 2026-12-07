package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Client;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Collection;

/**
 * CS2-safe 1-click Grand Exchange search filter for Sailing 1-62 tradeable supplies.
 */
@Singleton
public class SailingGrandExchangeInterface
{
    public static final String SEARCH_TAG = "sailing-1-62-helper";

    private final Client client;
    private final ItemManager itemManager;
    private final SailingHelperConfig config;
    private final HelperGrandExchangeFilterBar delegate;

    private volatile SailingSnapshot snapshot;
    private volatile SailingRouteStep step;

    @Inject
    public SailingGrandExchangeInterface(
            Client client,
            ClientThread clientThread,
            ItemManager itemManager,
            SailingHelperConfig config)
    {
        this.client = client;
        this.itemManager = itemManager;
        this.config = config;
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                SEARCH_TAG,
                "Filter Sailing 1-62 Supplies",
                SpriteID.Staticons2.SAILING,
                config::enableGeFilter,
                this::getMissingTradeableIds
        );
        this.delegate.setActiveTitleSupplier(this::buildTitle);
    }

    public void updateContext(SailingSnapshot snapshot, SailingRouteStep step)
    {
        this.snapshot = snapshot;
        this.step = step;
    }

    private String buildTitle()
    {
        return config.supplyFilterScope() == SailingHelperConfig.SupplyFilterScope.ALL_REMAINING_1_62
                ? "Sailing 1-62 (All Missing)"
                : "Sailing 1-62 (Milestone)";
    }

    private Collection<Integer> getMissingTradeableIds()
    {
        return SailingSupplyCalculator.getMissingForGrandExchange(client, itemManager, snapshot, step, config);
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
