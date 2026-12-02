package net.runelite.client.plugins.microbot.barbarianfishing;

import net.runelite.api.Client;
import net.runelite.api.SpriteID;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/**
 * Injects a 1-click "Barbarian Fishing Supplies" filter button into the Grand Exchange search bar
 * via {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class BarbarianFishingGrandExchangeInterface {

    public static final String BARB_FISH_SEARCH_TAG = "barbarian-fishing-supplies";

    private final HelperGrandExchangeFilterBar delegate;
    private final BarbarianFishingConfig config;

    @Inject
    public BarbarianFishingGrandExchangeInterface(Client client, ClientThread clientThread,
                                                   BarbarianFishingConfig config, ItemManager itemManager) {
        this.config = config;
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                BARB_FISH_SEARCH_TAG,
                "View Barbarian Fishing Supplies",
                SpriteID.SKILL_FISHING,
                config::enableGeQuickFilter,
                () -> {
                    List<Integer> ids = new ArrayList<>();
                    for (int itemId : BarbarianFishingSupplyCalculator.TRADEABLE_SUPPLIES) {
                        ids.add(itemId);
                    }
                    return ids;
                }
        );
        this.delegate.setActiveTitleSupplier(() -> "Barbarian Fishing Supplies");
    }

    public boolean isActive() {
        return delegate.isActive();
    }

    public void setActive(boolean active) {
        delegate.setActive(active);
    }

    public boolean isHidden() {
        return !config.enableGeQuickFilter();
    }

    public boolean isAtGrandExchange() {
        return delegate.isAtGrandExchange();
    }

    public void init() {
        delegate.init();
    }

    public void activateTab() {
        delegate.activate();
    }

    public void deactivateTab() {
        delegate.close();
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event) {
        delegate.onGrandExchangeSearched(event);
    }
}
