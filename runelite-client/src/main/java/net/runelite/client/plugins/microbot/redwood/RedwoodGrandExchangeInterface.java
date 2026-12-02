package net.runelite.client.plugins.microbot.redwood;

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
 * Injects a 1-click "Redwood Gear" filter button into the Grand Exchange search bar
 * via {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class RedwoodGrandExchangeInterface {

    public static final String REDWOOD_SEARCH_TAG = "redwood-wc-supplies";

    private final HelperGrandExchangeFilterBar delegate;
    private final RedwoodConfig config;

    @Inject
    public RedwoodGrandExchangeInterface(Client client, ClientThread clientThread,
                                         RedwoodSupplyCalculator supplyCalculator, RedwoodConfig config,
                                         ItemManager itemManager) {
        this.config = config;
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                REDWOOD_SEARCH_TAG,
                "View Woodcutting Gear",
                SpriteID.SKILL_WOODCUTTING,
                config::enableGeQuickFilter,
                () -> {
                    List<Integer> ids = new ArrayList<>();
                    for (int itemId : RedwoodSupplyCalculator.TRADEABLE_AXES) {
                        ids.add(itemId);
                    }
                    return ids;
                }
        );
        this.delegate.setActiveTitleSupplier(() -> "Redwood Woodcutting Gear");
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
