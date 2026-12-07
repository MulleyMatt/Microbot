package net.runelite.client.plugins.microbot.sailinghelper;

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
 * 1-click Bank header filter for Sailing 1-62 supplies delegating to {@link HelperBankFilterBar}.
 */
@Singleton
public class SailingBankInterface
{
    private final Client client;
    private final ItemManager itemManager;
    private final SailingHelperConfig config;
    private final HelperBankFilterBar delegate;

    private volatile SailingSnapshot snapshot;
    private volatile SailingRouteStep step;

    @Inject
    public SailingBankInterface(
            Client client,
            ClientThread clientThread,
            BankSearch bankSearch,
            ItemManager itemManager,
            SailingHelperConfig config)
    {
        this.client = client;
        this.itemManager = itemManager;
        this.config = config;
        this.delegate = new HelperBankFilterBar(
                client,
                clientThread,
                bankSearch,
                itemManager,
                "Sailing 1-62",
                SpriteID.Staticons2.SAILING,
                config::enableBankFilter,
                this::getMissingIds
        );
        this.delegate.setAutoActivateOnOpenSupplier(config::autoFilterBankOnOpen);
        this.delegate.setEmptySuppliesMessage("<col=00ff88>Sailing 1-62:</col> All milestone supplies are already carried!");
    }

    public void updateContext(SailingSnapshot snapshot, SailingRouteStep step)
    {
        this.snapshot = snapshot;
        this.step = step;
    }

    private Set<Integer> getMissingIds()
    {
        return SailingSupplyCalculator.getMissingForBank(client, itemManager, snapshot, step, config);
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
