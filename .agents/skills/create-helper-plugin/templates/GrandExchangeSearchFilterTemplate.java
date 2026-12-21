package net.runelite.client.plugins.microbot.createhelper.templates;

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
import java.util.Collections;
import java.util.function.Supplier;

/**
 * Recommended 1-click Grand Exchange Search Filter wrapper delegating to HelperGrandExchangeFilterBar.
 * <p>
 * HelperGrandExchangeFilterBar enforces all 4 CS2 reentrancy safety rules automatically:
 * 1. Pre-computes missing tradeable IDs in memory BEFORE triggering native search.
 * 2. Triggers search via InterfaceID.Chatbox.MES_TEXT2 getOnKeyListener().
 * 3. Handles onGrandExchangeSearched purely in-memory with zero CS2 script invocations.
 * 4. Never touches varc 66 / script 751.
 * <p>
 * Also includes region 12598 (Grand Exchange) gating, SoundEffectID.UI_BOOP feedback,
 * safe ItemComposition try/catch filtering, and dynamic non-overlapping X placement
 * via HelperButtonSlotAllocator (starting at x = 455, left of Quest Helper at 480).
 */
@Singleton
public class GrandExchangeSearchFilterTemplate {

    public static final String SEARCH_TAG = "my-plugin-supplies";

    private final HelperGrandExchangeFilterBar delegate;

    @Inject
    public GrandExchangeSearchFilterTemplate(
            Client client,
            ClientThread clientThread,
            ItemManager itemManager
            // Inject your <Feature>Config and <Feature>SupplyCalculator here
    ) {
        this.delegate = new HelperGrandExchangeFilterBar(
                client,
                clientThread,
                itemManager,
                SEARCH_TAG,
                "Filter My Plugin Supplies",
                SpriteID.Staticons.ATTACK, // Verify exact SpriteID.Staticons vs Staticons2 constant!
                () -> true,                // Replace with config::enableGeFilter
                this::getMissingTradeableIds // Replace with supplyCalculator::getMissingTradeableItemIds
        );
    }

    private Collection<Integer> getMissingTradeableIds() {
        return Collections.emptySet();
    }

    public boolean isActive() {
        return delegate.isActive();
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

    public void onScriptPostFired(ScriptPostFired event) {
        delegate.onScriptPostFired(event);
    }

    public void setPreserveOrder(boolean preserveOrder) {
        delegate.setPreserveOrder(preserveOrder);
    }

    public void setActiveTitleSupplier(Supplier<String> supplier) {
        delegate.setActiveTitleSupplier(supplier);
    }

    public void setAutoActivateOnOpenSupplier(Supplier<Boolean> supplier) {
        delegate.setAutoActivateOnOpenSupplier(supplier);
    }

    public void activateWithItemIds(Collection<Integer> itemIds, String overrideTitle) {
        delegate.activateWithItemIds(itemIds, overrideTitle);
    }

    public void refreshMissingTradeableIds() {
        delegate.refreshMissingTradeableIds();
    }

    public void onGrandExchangeSearched(GrandExchangeSearched event) {
        delegate.onGrandExchangeSearched(event);
    }
}
