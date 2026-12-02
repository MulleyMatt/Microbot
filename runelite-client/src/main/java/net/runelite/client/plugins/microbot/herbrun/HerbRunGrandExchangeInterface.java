package net.runelite.client.plugins.microbot.herbrun;

import net.runelite.api.Client;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Injects a 1-click "Herb Run Supplies" filter button into the Grand Exchange search bar
 * via {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class HerbRunGrandExchangeInterface {

    public static final String HERB_RUN_SEARCH_TAG = "herb-run-supplies";

    private static final List<Integer> FALLBACK_SUPPLY_IDS = List.of(
            ItemID.RANARR_SEED,
            ItemID.TOADFLAX_SEED,
            ItemID.BUCKET_ULTRACOMPOST,
            ItemID.STRONGHOLD_TELEPORT_BASALT,
            ItemID.WEISS_TELEPORT_BASALT,
            ItemID.POH_TABLET_TELEPORTTOHOUSE,
            ItemID.LUNAR_TABLET_CATHERBY_TELEPORT,
            ItemID.POH_TABLET_CAMELOTTELEPORT,
            ItemID.POH_TABLET_ARDOUGNETELEPORT,
            ItemID.POH_TABLET_FALADORTELEPORT,
            ItemID.SPADE,
            ItemID.DIBBER
    );

    private final HelperGrandExchangeFilterBar delegate;
    private final HerbRunSupplyCalculator supplyCalculator;
    private final HerbRunConfig config;

    @Inject
    public HerbRunGrandExchangeInterface(Client client, ClientThread clientThread,
                                         HerbRunSupplyCalculator supplyCalculator, HerbRunConfig config,
                                         ItemManager itemManager) {
        this.supplyCalculator = supplyCalculator;
        this.config = config;
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                HERB_RUN_SEARCH_TAG,
                "View Herb Run Items",
                SpriteID.Staticons2.FARMING,
                config::highlightMissingInGe,
                this::resolveSupplyIds
        );
        this.delegate.setActiveTitleSupplier(() -> {
            int runs = config.runsToPurchase();
            String runLabel = runs == 1 ? "1 run" : runs + " runs";
            return "Herb Run Missing Supplies (" + runLabel + ")";
        });
    }

    private List<Integer> resolveSupplyIds() {
        List<Integer> missingIds = supplyCalculator.getMissingTradeableItems(config.runsToPurchase())
                .stream()
                .map(HerbRunSupplyCalculator.SupplyItem::getItemId)
                .distinct()
                .collect(Collectors.toList());
        return missingIds.isEmpty() ? FALLBACK_SUPPLY_IDS : missingIds;
    }

    public boolean isActive() {
        return delegate.isActive();
    }

    public void setActive(boolean active) {
        delegate.setActive(active);
    }

    public boolean isHidden() {
        return delegate.isHidden();
    }

    public boolean isAtGrandExchange() {
        return delegate.isAtGrandExchange();
    }

    public void init() {
        delegate.init();
    }

    public void destroy() {
        delegate.destroy();
    }

    public void closeOptions() {
        delegate.close();
    }

    public void activateTab() {
        delegate.activate();
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event) {
        delegate.onGrandExchangeSearched(event);
    }

    public void refreshMissingTradeableItems() {
        delegate.refreshMissingTradeableIds();
    }
}
