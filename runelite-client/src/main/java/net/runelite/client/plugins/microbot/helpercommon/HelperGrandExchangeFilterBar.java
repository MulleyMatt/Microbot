package net.runelite.client.plugins.microbot.helpercommon;

import com.google.common.primitives.Shorts;
import lombok.Getter;
import lombok.Setter;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.SoundEffectID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.JagexColors;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Reusable CS2-safe 1-click Grand Exchange search filter bar with dynamic
 * non-overlapping button placement via {@link HelperButtonSlotAllocator}.
 * <p>
 * CS2 Reentrancy Rules enforced:
 * 1. Missing tradeable IDs are pre-computed before triggering native search.
 * 2. Search is triggered via InterfaceID.Chatbox.MES_TEXT2 getOnKeyListener().
 * 3. onGrandExchangeSearched uses only in-memory cachedMissingTradeableIds.
 * 4. Never writes varc 66 or runs script 751 directly.
 */
public class HelperGrandExchangeFilterBar
{
    public static final int SEARCHBOX_LOADED = 750;
    public static final int GRAND_EXCHANGE_REGION_ID = 12598;
    private static final WorldPoint GE_CENTER = new WorldPoint(3164, 3489, 0);

    @Getter
    @Setter
    private boolean active = false;

    private Widget parent;
    private Widget buttonBackgroundWidget;
    private Widget iconWidget;
    private Widget titleWidget;

    @Getter
    @Setter
    private boolean preserveOrder = false;

    private short[] cachedMissingTradeableIds = new short[0];

    private final Client client;
    private final ClientThread clientThread;
    private final ItemManager itemManager;
    private final String searchTag;
    private final String actionTooltip;
    private final int iconSpriteId;
    private final Supplier<Boolean> enabledSupplier;
    private Supplier<Collection<Integer>> missingTradeableIdsSupplier;
    private Supplier<String> activeTitleSupplier;
    private Supplier<Boolean> autoActivateOnOpenSupplier;

    public HelperGrandExchangeFilterBar(
            Client client,
            ClientThread clientThread,
            ItemManager itemManager,
            String searchTag,
            String actionTooltip,
            int iconSpriteId,
            Supplier<Boolean> enabledSupplier,
            Supplier<Collection<Integer>> missingTradeableIdsSupplier)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.itemManager = itemManager;
        this.searchTag = searchTag != null ? searchTag : "helper-supplies";
        this.actionTooltip = actionTooltip != null ? actionTooltip : "Filter Supplies";
        this.iconSpriteId = iconSpriteId;
        this.enabledSupplier = enabledSupplier != null ? enabledSupplier : () -> true;
        this.missingTradeableIdsSupplier = missingTradeableIdsSupplier != null
                ? missingTradeableIdsSupplier
                : java.util.Collections::emptySet;
    }

    public void setMissingTradeableIdsSupplier(Supplier<Collection<Integer>> supplier)
    {
        this.missingTradeableIdsSupplier = supplier != null ? supplier : java.util.Collections::emptySet;
    }

    public void setActiveTitleSupplier(Supplier<String> supplier)
    {
        this.activeTitleSupplier = supplier;
    }

    public void setAutoActivateOnOpenSupplier(Supplier<Boolean> supplier)
    {
        this.autoActivateOnOpenSupplier = supplier;
    }

    public boolean isHidden()
    {
        if (client == null)
        {
            return true;
        }
        Widget widget = client.getWidget(InterfaceID.Chatbox.MES_LAYER);
        return widget == null || widget.isHidden();
    }

    public boolean isAtGrandExchange()
    {
        if (client == null || client.getLocalPlayer() == null)
        {
            return false;
        }
        WorldPoint wp = client.getLocalPlayer().getWorldLocation();
        return wp != null && (wp.getRegionID() == GRAND_EXCHANGE_REGION_ID || wp.distanceTo(GE_CENTER) <= 25);
    }

    public void onScriptPostFired(ScriptPostFired event)
    {
        if (!Boolean.TRUE.equals(enabledSupplier.get())
                || event.getScriptId() != SEARCHBOX_LOADED
                || !isAtGrandExchange())
        {
            return;
        }
        init();
    }

    public void init()
    {
        if (!Boolean.TRUE.equals(enabledSupplier.get()) || !isAtGrandExchange())
        {
            return;
        }

        Widget mesLayer = client.getWidget(InterfaceID.Chatbox.MES_LAYER);
        if (mesLayer == null || mesLayer.isHidden())
        {
            return;
        }

        cleanupWidgets();
        active = false;
        parent = mesLayer;

        int buttonSize = HelperButtonSlotAllocator.GE_BUTTON_SIZE;
        int buttonX = HelperButtonSlotAllocator.findGeButtonX(parent, buttonBackgroundWidget, iconWidget);
        int buttonY = HelperButtonSlotAllocator.GE_BUTTON_Y;

        buttonBackgroundWidget = parent.createChild(-1, WidgetType.GRAPHIC);
        buttonBackgroundWidget.setSpriteId(active
                ? SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED
                : SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL);
        buttonBackgroundWidget.setOriginalWidth(buttonSize);
        buttonBackgroundWidget.setOriginalHeight(buttonSize);
        buttonBackgroundWidget.setOriginalX(buttonX);
        buttonBackgroundWidget.setOriginalY(buttonY);
        buttonBackgroundWidget.setXPositionMode(0);
        buttonBackgroundWidget.setYPositionMode(0);
        buttonBackgroundWidget.setHasListener(true);
        buttonBackgroundWidget.setAction(1, actionTooltip);
        buttonBackgroundWidget.setOnOpListener((JavaScriptCallback) ev -> toggle());
        buttonBackgroundWidget.revalidate();

        iconWidget = parent.createChild(-1, WidgetType.GRAPHIC);
        iconWidget.setSpriteId(iconSpriteId);
        iconWidget.setOriginalWidth(buttonSize - 4);
        iconWidget.setOriginalHeight(buttonSize - 4);
        iconWidget.setOriginalX(buttonX + 2);
        iconWidget.setOriginalY(buttonY + 2);
        iconWidget.setXPositionMode(0);
        iconWidget.setYPositionMode(0);
        iconWidget.revalidate();

        if (activeTitleSupplier != null)
        {
            titleWidget = createTitle(parent);
        }

        if (autoActivateOnOpenSupplier != null && Boolean.TRUE.equals(autoActivateOnOpenSupplier.get()))
        {
            Collection<Integer> ids = missingTradeableIdsSupplier.get();
            if (ids != null && !ids.isEmpty())
            {
                activate();
            }
        }
    }

    public void toggle()
    {
        if (active)
        {
            close();
        }
        else
        {
            activate();
        }
        client.playSoundEffect(SoundEffectID.UI_BOOP);
    }

    public void activate()
    {
        if (active)
        {
            return;
        }
        active = true;

        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setSpriteId(SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED);
            buttonBackgroundWidget.revalidate();
        }
        if (titleWidget != null)
        {
            if (activeTitleSupplier != null)
            {
                String titleText = activeTitleSupplier.get();
                if (titleText != null)
                {
                    titleWidget.setText(titleText);
                }
            }
            titleWidget.setHidden(false);
            titleWidget.revalidate();
        }

        refreshMissingTradeableIds();

        client.setVarcStrValue(VarClientID.MESLAYERINPUT, searchTag);
        client.setVarcIntValue(VarClientID.MESLAYERMODE, 14);
        clientThread.invokeLater(() -> updateSearchInterface(true));
    }

    /**
     * Activates the GE search filter with an explicit item ID list and optional title override
     * without changing the default supplier.
     */
    public void activateWithItemIds(Collection<Integer> itemIds, String overrideTitle)
    {
        if (client == null || client.getVarcIntValue(VarClientID.MESLAYERMODE) != 14)
        {
            return;
        }
        active = true;
        setMissingTradeableItemIds(itemIds);

        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setSpriteId(SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED);
            buttonBackgroundWidget.revalidate();
        }
        if (titleWidget != null)
        {
            if (overrideTitle != null && !overrideTitle.isEmpty())
            {
                titleWidget.setText(overrideTitle);
            }
            else if (activeTitleSupplier != null)
            {
                String titleText = activeTitleSupplier.get();
                if (titleText != null)
                {
                    titleWidget.setText(titleText);
                }
            }
            titleWidget.setHidden(false);
            titleWidget.revalidate();
        }

        client.setVarcStrValue(VarClientID.MESLAYERINPUT, searchTag);
        client.setVarcIntValue(VarClientID.MESLAYERMODE, 14);
        clientThread.invokeLater(() -> updateSearchInterface(true));
    }

    public void close()
    {
        if (!active)
        {
            return;
        }
        active = false;

        if (buttonBackgroundWidget != null)
        {
            buttonBackgroundWidget.setSpriteId(SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL);
            buttonBackgroundWidget.revalidate();
        }
        if (titleWidget != null)
        {
            titleWidget.setHidden(true);
        }

        client.setVarcStrValue(VarClientID.MESLAYERINPUT, "");
        client.setVarcIntValue(VarClientID.MESLAYERMODE, 14);
        clientThread.invokeLater(() -> updateSearchInterface(false));
    }

    public void destroy()
    {
        active = false;
        cleanupWidgets();
        cachedMissingTradeableIds = new short[0];
    }

    /**
     * Strictly in-memory GrandExchangeSearched handler — zero CS2 script invocations.
     */
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        if (!Boolean.TRUE.equals(enabledSupplier.get()))
        {
            return;
        }
        String input = client.getVarcStrValue(VarClientID.MESLAYERINPUT);
        if (!searchTag.equals(input))
        {
            return;
        }

        event.consume();
        client.setGeSearchResultIndex(0);
        client.setGeSearchResultCount(cachedMissingTradeableIds.length);
        client.setGeSearchResultIds(cachedMissingTradeableIds);
    }

    public void refreshMissingTradeableIds()
    {
        setMissingTradeableItemIds(missingTradeableIdsSupplier.get());
    }

    public void setMissingTradeableItemIds(Collection<Integer> rawIds)
    {
        if (rawIds == null || rawIds.isEmpty())
        {
            this.cachedMissingTradeableIds = new short[0];
            return;
        }
        Set<Integer> tradeable = rawIds.stream()
                .filter(id -> {
                    if (itemManager == null)
                    {
                        return true;
                    }
                    try
                    {
                        return itemManager.getItemComposition(id).isGeTradeable();
                    }
                    catch (Exception e)
                    {
                        return true;
                    }
                })
                .collect(Collectors.toCollection(preserveOrder ? LinkedHashSet::new : TreeSet::new));
        this.cachedMissingTradeableIds = Shorts.toArray(tradeable);
    }

    public short[] getCachedMissingTradeableIds()
    {
        return cachedMissingTradeableIds.clone();
    }

    private void updateSearchInterface(boolean hideSearchBox)
    {
        if (client == null || client.getVarcIntValue(VarClientID.MESLAYERMODE) != 14)
        {
            return;
        }
        Widget geSearchBox = client.getWidget(InterfaceID.Chatbox.MES_TEXT2);
        if (geSearchBox == null)
        {
            return;
        }
        Object[] scriptArgs = geSearchBox.getOnKeyListener();
        if (scriptArgs == null)
        {
            return;
        }
        client.runScript(scriptArgs);
        geSearchBox.setHidden(hideSearchBox);
    }

    private Widget createTitle(Widget container)
    {
        Widget widget = container.createChild(-1, WidgetType.TEXT);
        String text = activeTitleSupplier != null ? activeTitleSupplier.get() : null;
        widget.setText(text != null ? text : actionTooltip);
        widget.setFontId(FontID.BOLD_12);
        widget.setTextColor(0x7A0000);
        widget.setTextShadowed(false);
        widget.setOriginalX(40);
        widget.setOriginalY(2);
        widget.setOriginalWidth(400);
        widget.setOriginalHeight(18);
        widget.setXTextAlignment(WidgetTextAlignment.CENTER);
        widget.setYTextAlignment(WidgetTextAlignment.CENTER);
        widget.setHidden(!active);
        widget.revalidate();
        return widget;
    }

    public void cleanupWidgets()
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
        if (titleWidget != null)
        {
            titleWidget.setHidden(true);
            titleWidget = null;
        }
        parent = null;
    }
}
