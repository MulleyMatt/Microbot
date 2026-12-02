package net.runelite.client.plugins.microbot.herbrun;

import net.runelite.api.Client;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.plugins.microbot.helpercommon.HelperBankFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Injects a 1-click "Herb Run Supplies" filter button into the Bank header
 * via {@link HelperBankFilterBar}.
 */
@Singleton
public class HerbRunBankInterface {

    private final HelperBankFilterBar delegate;

    @Inject
    public HerbRunBankInterface(Client client, ClientThread clientThread, BankSearch bankSearch,
                                HerbRunSupplyCalculator supplyCalculator, HerbRunConfig config,
                                ItemManager itemManager) {
        this.delegate = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "Herb Run Supplies",
                SpriteID.Staticons2.FARMING,
                () -> true,
                supplyCalculator::getMissingBankItemIds
        );
        this.delegate.setAutoActivateOnOpenSupplier(config::filterBankForMissingSupplies);
        this.delegate.setEmptySuppliesMessage(
                "<col=00ff88>Herb Run:</col> None of your missing supplies are in this bank - buy them at the GE."
        );
    }

    public boolean isActive() {
        return delegate.isActive();
    }

    public void setActive(boolean active) {
        delegate.setActive(active);
    }

    public boolean isBankOpen() {
        return delegate.isBankOpen();
    }

    public void init() {
        delegate.init();
    }

    public void destroy() {
        delegate.destroy();
    }

    public void activateFilter() {
        delegate.activateFilter();
    }

    public void closeFilter() {
        delegate.closeFilter();
    }

    public boolean shouldShowItem(int itemId) {
        return delegate.shouldShowItem(itemId);
    }

    public void onScriptCallbackEvent(ScriptCallbackEvent event) {
        delegate.onScriptCallbackEvent(event);
    }

    public void onScriptPreFired(ScriptPreFired event) {
        delegate.onScriptPreFired(event);
    }

    public void onScriptPostFired(ScriptPostFired event) {
        delegate.onScriptPostFired(event);
    }

    public void handleClick(MenuOptionClicked event) {
        delegate.onMenuOptionClicked(event);
    }

    public void onItemContainerChanged(ItemContainerChanged event) {
        delegate.onItemContainerChanged(event);
    }

    public void onWidgetLoaded(WidgetLoaded event) {
        delegate.onWidgetLoaded(event);
    }

    public void onWidgetClosed(WidgetClosed event) {
        delegate.onWidgetClosed(event);
    }
}
