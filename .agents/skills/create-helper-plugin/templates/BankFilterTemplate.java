package net.runelite.client.plugins.microbot.createhelper.templates;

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
import java.util.Set;

/**
 * Recommended 1-click Bank Supply Filter wrapper delegating to HelperBankFilterBar.
 * <p>
 * HelperBankFilterBar automatically provides:
 * - Dynamic non-overlapping X slot allocation via HelperButtonSlotAllocator (starts at x = 380, left of Quest Helper at 408)
 * - Item canonicalization (itemManager.canonicalize) for noted/placeholder variants
 * - Resetting VarbitID.BANK_CURRENTTAB to 0 on activate
 * - BANKMAIN_FINISHBUILDING custom title bar, BANKMAIN_SEARCH_TOGGLE auto-close, BANKMAIN_SEARCHING stack flag
 * - Auto-close on tab clicks ("View tab", "View all items", "View tag tab", "Potion store")
 * - Live ItemContainerChanged refresh + auto-close when missing items become empty
 * <p>
 * IMPORTANT: Register onScriptCallbackEvent with @Subscribe(priority = -1) in the main plugin.
 */
@Singleton
public class BankFilterTemplate {

    private final HelperBankFilterBar delegate;

    @Inject
    public BankFilterTemplate(
            Client client,
            ClientThread clientThread,
            BankSearch bankSearch,
            ItemManager itemManager
            // Inject your <Feature>Config and <Feature>SupplyCalculator here
    ) {
        this.delegate = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "My Plugin Supplies",
                SpriteID.Staticons.ATTACK, // Verify exact SpriteID.Staticons vs Staticons2 constant!
                () -> true,                // Replace with config::enableBankFilter
                this::getMissingIds        // Replace with supplyCalculator::getMissingBankItemIds
        );
    }

    private Set<Integer> getMissingIds() {
        return java.util.Collections.emptySet();
    }

    public boolean isActive() {
        return delegate.isActive();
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
