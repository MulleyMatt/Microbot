package net.runelite.client.plugins.microbot.helpercommon;

import lombok.Getter;
import lombok.Setter;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.SoundEffectID;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Reusable 1-click Bank header supply filter bar using native CS2 callbacks (priority = -1)
 * and dynamic non-overlapping button placement via {@link HelperButtonSlotAllocator}.
 * Instantiate per plugin (not a shared @Singleton) so each plugin owns its own toggle state.
 */
public class HelperBankFilterBar
{
    @Getter
    @Setter
    private boolean active = false;

    private boolean autoFilteredThisSession = false;
    private Set<Integer> cachedMissingIds = Collections.emptySet();

    private Widget parent;
    private Widget buttonBackgroundWidget;
    private Widget iconWidget;

    private final Client client;
    private final ClientThread clientThread;
    private final BankSearch bankSearch;
    private final ItemManager itemManager;
    private final String labelPrefix;
    private final int iconSpriteId;
    private final Supplier<Boolean> enabledSupplier;
    private Supplier<Set<Integer>> missingIdsSupplier;
    private Supplier<Boolean> autoActivateOnOpenSupplier;
    private String emptySuppliesMessage;

    public HelperBankFilterBar(
            Client client,
            ClientThread clientThread,
            BankSearch bankSearch,
            ItemManager itemManager,
            String labelPrefix,
            int iconSpriteId,
            Supplier<Boolean> enabledSupplier,
            Supplier<Set<Integer>> missingIdsSupplier)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.bankSearch = bankSearch;
        this.itemManager = itemManager;
        this.labelPrefix = labelPrefix != null ? labelPrefix : "Helper Supplies";
        this.iconSpriteId = iconSpriteId;
        this.enabledSupplier = enabledSupplier != null ? enabledSupplier : () -> true;
        this.missingIdsSupplier = missingIdsSupplier != null ? missingIdsSupplier : Collections::emptySet;
    }

    public void setMissingIdsSupplier(Supplier<Set<Integer>> supplier)
    {
        this.missingIdsSupplier = supplier != null ? supplier : Collections::emptySet;
    }

    public void setAutoActivateOnOpenSupplier(Supplier<Boolean> supplier)
    {
        this.autoActivateOnOpenSupplier = supplier;
    }

    public void setEmptySuppliesMessage(String emptySuppliesMessage)
    {
        this.emptySuppliesMessage = emptySuppliesMessage;
    }

    public boolean isBankOpen()
    {
        if (client == null)
        {
            return false;
        }
        Widget universe = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        return universe != null && !universe.isHidden();
    }

    public void init()
    {
        if (!Boolean.TRUE.equals(enabledSupplier.get()) || !isBankOpen())
        {
            return;
        }

        parent = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        if (parent == null)
        {
            return;
        }

        cleanupWidgets();

        int buttonSize = HelperButtonSlotAllocator.BANK_BUTTON_SIZE;
        int buttonX = HelperButtonSlotAllocator.findBankButtonX(parent, buttonBackgroundWidget, iconWidget);
        int buttonY = HelperButtonSlotAllocator.BANK_BUTTON_Y;

        int backgroundSprite = active
                ? SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED
                : SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL;

        buttonBackgroundWidget = createGraphic(
                parent,
                labelPrefix,
                backgroundSprite,
                buttonSize,
                buttonSize,
                buttonX,
                buttonY
        );
        buttonBackgroundWidget.setAction(1, "Toggle " + labelPrefix + " Filter");
        buttonBackgroundWidget.setOnOpListener((JavaScriptCallback) this::handleToggle);

        iconWidget = createGraphic(
                parent,
                "",
                iconSpriteId,
                buttonSize - 6,
                buttonSize - 6,
                buttonX + 3,
                buttonY + 3
        );

        if (autoActivateOnOpenSupplier != null
                && Boolean.TRUE.equals(autoActivateOnOpenSupplier.get())
                && !autoFilteredThisSession)
        {
            Set<Integer> missingBankItems = missingIdsSupplier.get();
            if (missingBankItems != null && !missingBankItems.isEmpty())
            {
                autoFilteredThisSession = true;
                activateFilter();
                return;
            }
        }

        if (active)
        {
            refreshMissingCache();
            clientThread.invokeLater(bankSearch::layoutBank);
        }
    }

    public void destroy()
    {
        if (active)
        {
            active = false;
            clientThread.invokeLater(bankSearch::layoutBank);
        }
        cleanupWidgets();
        parent = null;
        cachedMissingIds = Collections.emptySet();
        autoFilteredThisSession = false;
    }

    public void activateFilter()
    {
        active = true;
        refreshMissingCache();
        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setSpriteId(SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED);
            buttonBackgroundWidget.revalidate();
        }
        client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
        clientThread.invokeLater(bankSearch::layoutBank);
    }

    public void closeFilter()
    {
        active = false;
        cachedMissingIds = Collections.emptySet();
        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setSpriteId(SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL);
            buttonBackgroundWidget.revalidate();
        }
        clientThread.invokeLater(bankSearch::layoutBank);
    }

    public boolean shouldShowItem(int itemId)
    {
        if (!active)
        {
            return true;
        }
        if (cachedMissingIds.contains(itemId))
        {
            return true;
        }
        return itemManager != null && cachedMissingIds.contains(itemManager.canonicalize(itemId));
    }

    /**
     * Call from the main plugin's {@code @Subscribe(priority = -1) onScriptCallbackEvent}.
     */
    public void onScriptCallbackEvent(ScriptCallbackEvent event)
    {
        if (!active || client == null)
        {
            return;
        }

        String eventName = event.getEventName();
        int[] intStack = client.getIntStack();
        int intStackSize = client.getIntStackSize();

        if ("bankBuildTab".equals(eventName) || "getSearchingTagTab".equals(eventName))
        {
            intStack[intStackSize - 1] = 1;
        }
        else if ("bankSearchFilter".equals(eventName))
        {
            int itemId = intStack[intStackSize - 1];
            intStack[intStackSize - 2] = shouldShowItem(itemId) ? 1 : 0;
        }
    }

    public void onScriptPreFired(ScriptPreFired event)
    {
        if (!active)
        {
            return;
        }
        int scriptId = event.getScriptId();
        if (scriptId == ScriptID.BANKMAIN_FINISHBUILDING)
        {
            Widget bankTitle = client.getWidget(InterfaceID.Bankmain.TITLE);
            if (bankTitle != null)
            {
                bankTitle.setText(labelPrefix + " <col=ff9040>(Missing)</col>");
            }
        }
        else if (scriptId == ScriptID.BANKMAIN_SEARCH_TOGGLE)
        {
            closeFilter();
        }
    }

    public void onScriptPostFired(ScriptPostFired event)
    {
        if (active && event.getScriptId() == ScriptID.BANKMAIN_SEARCHING)
        {
            client.getIntStack()[client.getIntStackSize() - 1] = 1;
        }
    }

    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (!active)
        {
            return;
        }
        String option = event.getMenuOption();
        if (option == null)
        {
            return;
        }
        boolean clickedOtherTab = option.startsWith("View tab")
                || option.equals("View all items")
                || option.startsWith("View tag tab")
                || option.startsWith("Potion store");
        if (clickedOtherTab)
        {
            closeFilter();
        }
    }

    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() != InventoryID.INV && event.getContainerId() != InventoryID.BANK)
        {
            return;
        }
        if (!isBankOpen())
        {
            return;
        }

        if (active)
        {
            refreshMissingCache();
            if (cachedMissingIds.isEmpty())
            {
                closeFilter();
            }
            else
            {
                clientThread.invokeLater(bankSearch::layoutBank);
            }
        }
        else if (autoActivateOnOpenSupplier != null
                && Boolean.TRUE.equals(autoActivateOnOpenSupplier.get())
                && !autoFilteredThisSession)
        {
            Set<Integer> missingBankItems = missingIdsSupplier.get();
            if (missingBankItems != null && !missingBankItems.isEmpty())
            {
                autoFilteredThisSession = true;
                activateFilter();
            }
        }
    }

    public void onWidgetLoaded(WidgetLoaded event)
    {
        if (event.getGroupId() == InterfaceID.BANKMAIN)
        {
            init();
        }
    }

    public void onWidgetClosed(WidgetClosed event)
    {
        if (event.getGroupId() == InterfaceID.BANKMAIN)
        {
            destroy();
        }
    }

    public void refreshMissingCache()
    {
        Set<Integer> raw = missingIdsSupplier.get();
        if (raw == null || raw.isEmpty())
        {
            cachedMissingIds = Collections.emptySet();
            return;
        }
        Set<Integer> expanded = new HashSet<>();
        for (int id : raw)
        {
            expanded.add(id);
            if (itemManager != null)
            {
                expanded.add(itemManager.canonicalize(id));
            }
        }
        cachedMissingIds = expanded;
    }

    private void handleToggle(ScriptEvent event)
    {
        if (active)
        {
            closeFilter();
        }
        else
        {
            Set<Integer> missing = missingIdsSupplier.get();
            if (missing == null || missing.isEmpty())
            {
                String msg = emptySuppliesMessage != null
                        ? emptySuppliesMessage
                        : "<col=00ff88>" + labelPrefix + ":</col> All configured supplies are already carried!";
                client.addChatMessage(
                        ChatMessageType.GAMEMESSAGE,
                        "",
                        msg,
                        null
                );
            }
            else
            {
                activateFilter();
            }
        }
        client.playSoundEffect(SoundEffectID.UI_BOOP);
    }

    private void cleanupWidgets()
    {
        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setHidden(true);
            buttonBackgroundWidget = null;
        }
        if (iconWidget != null)
        {
            iconWidget.setHidden(true);
            iconWidget = null;
        }
    }

    private Widget createGraphic(Widget container, String name, int spriteId, int width, int height, int x, int y)
    {
        Widget widget = container.createChild(-1, WidgetType.GRAPHIC);
        widget.setOriginalWidth(width);
        widget.setOriginalHeight(height);
        widget.setOriginalX(x);
        widget.setOriginalY(y);
        widget.setSpriteId(spriteId);
        widget.setOnOpListener(ScriptID.NULL);
        widget.setHasListener(true);
        widget.setName(name);
        widget.revalidate();
        return widget;
    }
}
