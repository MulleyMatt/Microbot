package net.runelite.client.plugins.microbot.ardyknight;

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
 * Thin Bank supply filter wrapper delegating to {@link HelperBankFilterBar}.
 */
@Singleton
public class ArdyKnightBankInterface
{
    private final HelperBankFilterBar delegate;

    @Inject
    public ArdyKnightBankInterface(
            Client client,
            ClientThread clientThread,
            BankSearch bankSearch,
            ItemManager itemManager,
            ArdyKnightConfig config,
            ArdyKnightSupplyCalculator supplyCalculator)
    {
        this.delegate = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "Ardy Knight Supplies",
                SpriteID.Staticons.THIEVING,
                config::enableBankFilter,
                supplyCalculator::getMissingBankItemIds
        );
    }

    public boolean isActive()
    {
        return delegate.isActive();
    }

    public boolean isBankOpen()
    {
        return delegate.isBankOpen();
    }

    public void init()
    {
        delegate.init();
    }

    public void destroy()
    {
        delegate.destroy();
    }

    public void onScriptCallbackEvent(ScriptCallbackEvent event)
    {
        delegate.onScriptCallbackEvent(event);
    }

    public void onScriptPreFired(ScriptPreFired event)
    {
        delegate.onScriptPreFired(event);
    }

    public void onScriptPostFired(ScriptPostFired event)
    {
        delegate.onScriptPostFired(event);
    }

    public void handleClick(MenuOptionClicked event)
    {
        delegate.onMenuOptionClicked(event);
    }

    public void onItemContainerChanged(ItemContainerChanged event)
    {
        delegate.onItemContainerChanged(event);
    }

    public void onWidgetLoaded(WidgetLoaded event)
    {
        delegate.onWidgetLoaded(event);
    }

    public void onWidgetClosed(WidgetClosed event)
    {
        delegate.onWidgetClosed(event);
    }
}
