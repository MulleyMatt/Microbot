package net.runelite.client.plugins.microbot.gefliphelper;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptID;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarClientIntChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.ActiveGeOfferContext;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.LiveItemPrice;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.OfferGuidance;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.PromptKind;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.overlays.GeFlipHelperHudOverlay;
import net.runelite.client.plugins.microbot.gefliphelper.overlays.GeFlipHelperWidgetOverlay;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@PluginDescriptor(
        name = "GE Flip Helper",
        description = "Filters and guides Grand Exchange flips from your local OSRSFlipSite with target buy/sell prices, quick-fill prompt, and tracked sell memory.",
        tags = {"user", "ge", "grand exchange", "flip", "helper", "microbot"},
        enabledByDefault = false
)
public class GeFlipHelperPlugin extends Plugin implements KeyListener
{
    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private ConfigManager configManager;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private KeyManager keyManager;

    @Inject
    private ItemManager itemManager;

    @Inject
    private ScheduledExecutorService executorService;

    @Inject
    private GeFlipHelperConfig config;

    @Inject
    private GeFlipApiClient apiClient;

    @Inject
    private GeFlipTracker tracker;

    @Inject
    private GeFlipHelperGrandExchangeInterface geInterface;

    @Inject
    private GeFlipChatboxQuickFill chatboxQuickFill;

    @Inject
    private GeFlipHelperHudOverlay hudOverlay;

    @Inject
    private GeFlipHelperWidgetOverlay widgetOverlay;

    private GeFlipHelperPanel panel;
    private NavigationButton navButton;
    private ScheduledFuture<?> pollFuture;

    @Getter
    private volatile FlipsSnapshot currentSnapshot;

    @Getter
    private volatile List<FlipCandidate> visiblePicks = Collections.emptyList();

    private volatile Map<Integer, FlipCandidate> visiblePicksById = Collections.emptyMap();

    @Getter
    private volatile ActiveGeOfferContext offerContext = ActiveGeOfferContext.empty();

    private long lastPollMillis = 0L;

    @Provides
    GeFlipHelperConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(GeFlipHelperConfig.class);
    }

    @Override
    protected void startUp()
    {
        currentSnapshot = null;
        visiblePicks = Collections.emptyList();
        visiblePicksById = Collections.emptyMap();
        offerContext = ActiveGeOfferContext.empty();
        lastPollMillis = 0L;

        if (tracker != null)
        {
            tracker.loadPersisted();
        }

        if (geInterface != null)
        {
            geInterface.setFlipIdsSupplier(this::getVisibleFlipIds);
            geInterface.setActiveTitleSupplier(this::buildGeFilterTitle);
        }

        if (overlayManager != null)
        {
            if (hudOverlay != null)
            {
                overlayManager.add(hudOverlay);
            }
            if (widgetOverlay != null)
            {
                overlayManager.add(widgetOverlay);
            }
        }

        if (keyManager != null)
        {
            keyManager.registerKeyListener(this);
        }

        setupSidebarPanel();

        // Defer all client/widget access onto ClientThread — startUp() runs on Swing EDT!
        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (client != null && client.getGameState() == GameState.LOGGED_IN)
                {
                    if (tracker != null)
                    {
                        tracker.syncOffersSnapshot(client.getGrandExchangeOffers(), currentSnapshot, config.rememberTrackedFlips());
                        refreshInventoryCounts();
                    }
                    recomputeVisiblePicks();
                    refreshOfferContextAndQuickFill();
                }
                if (geInterface != null && geInterface.isAtGrandExchange())
                {
                    geInterface.init();
                }
            });
        }

        startPollingTimer();
        requestRefresh(true);
    }

    @Override
    protected void shutDown()
    {
        stopPollingTimer();

        if (keyManager != null)
        {
            keyManager.unregisterKeyListener(this);
        }

        if (overlayManager != null)
        {
            if (hudOverlay != null)
            {
                overlayManager.remove(hudOverlay);
            }
            if (widgetOverlay != null)
            {
                overlayManager.remove(widgetOverlay);
            }
        }

        removeSidebarPanel();

        // Defer all widget teardown and clearHintArrow() onto ClientThread — shutDown() runs on Swing EDT!
        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (geInterface != null)
                {
                    geInterface.destroy();
                }
                if (chatboxQuickFill != null)
                {
                    chatboxQuickFill.destroy();
                }
                if (client != null)
                {
                    client.clearHintArrow();
                }
            });
        }

        offerContext = ActiveGeOfferContext.empty();
    }

    private void setupSidebarPanel()
    {
        if (clientToolbar == null || config == null || !config.showSidebarPanel() || GraphicsEnvironment.isHeadless())
        {
            return;
        }
        removeSidebarPanel();
        panel = new GeFlipHelperPanel(this, config, configManager, itemManager, clientThread);
        navButton = NavigationButton.builder()
                .tooltip("GE Flip Helper")
                .icon(GeFlipHelperPanel.createSidebarIcon())
                .priority(6)
                .panel(panel)
                .build();
        clientToolbar.addNavigation(navButton);
    }

    private void removeSidebarPanel()
    {
        if (clientToolbar != null && navButton != null)
        {
            clientToolbar.removeNavigation(navButton);
        }
        navButton = null;
        panel = null;
    }

    private void startPollingTimer()
    {
        stopPollingTimer();
        if (executorService == null)
        {
            return;
        }
        pollFuture = executorService.scheduleWithFixedDelay(() -> {
            if (config == null)
            {
                return;
            }
            long intervalMs = Math.max(15, config.pollIntervalSeconds()) * 1000L;
            if (System.currentTimeMillis() - lastPollMillis >= intervalMs)
            {
                requestRefresh(false);
            }
        }, 15, 5, TimeUnit.SECONDS);
    }

    private void stopPollingTimer()
    {
        if (pollFuture != null)
        {
            pollFuture.cancel(false);
            pollFuture = null;
        }
    }

    public void requestRefresh(boolean force)
    {
        if (apiClient == null || config == null)
        {
            return;
        }
        long now = System.currentTimeMillis();
        if (!force && now - lastPollMillis < 5000L)
        {
            return;
        }
        lastPollMillis = now;

        apiClient.fetchFlipsAsync(
                config.siteBaseUrl(),
                config.cashStack(),
                config.scope(),
                config.fillTime(),
                config.flipFocus(),
                config.topCount(),
                this::handleFlipsSnapshot
        );

        if (tracker != null)
        {
            Set<Integer> trackedIds = tracker.getTrackedItemIds();
            if (!trackedIds.isEmpty())
            {
                apiClient.fetchLiveItemPricesAsync(config.siteBaseUrl(), trackedIds, this::handleLivePrices);
            }
        }
    }

    private void handleFlipsSnapshot(FlipsSnapshot snapshot)
    {
        this.currentSnapshot = snapshot;
        recomputeVisiblePicks();
        refreshPanel();

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (geInterface != null && geInterface.isActive())
                {
                    geInterface.refreshCachedIds();
                }
                refreshOfferContextAndQuickFill();
            });
        }
    }

    private void handleLivePrices(Map<Integer, LiveItemPrice> livePrices)
    {
        if (tracker != null)
        {
            tracker.applyLivePrices(livePrices);
            refreshPanel();
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
            }
        }
    }

    private void recomputeVisiblePicks()
    {
        FlipsSnapshot snap = this.currentSnapshot;
        if (snap == null || snap.getSafeCandidates().isEmpty())
        {
            visiblePicks = Collections.emptyList();
            visiblePicksById = Collections.emptyMap();
            return;
        }
        Set<Integer> activeIds = tracker != null ? tracker.getActiveOfferItemIds() : Collections.emptySet();
        boolean hideActive = config != null && config.hideActiveGeOffers();
        int count = config != null ? config.topCount() : 6;
        List<FlipCandidate> picks = GeFlipCalculator.selectVisiblePicks(snap.getSafeCandidates(), activeIds, hideActive, count);
        Map<Integer, FlipCandidate> byId = new LinkedHashMap<>();
        for (FlipCandidate c : picks)
        {
            byId.put(c.getId(), c);
        }
        visiblePicks = Collections.unmodifiableList(picks);
        visiblePicksById = Collections.unmodifiableMap(byId);
    }

    private List<Integer> getVisibleFlipIds()
    {
        List<FlipCandidate> picks = visiblePicks;
        List<Integer> ids = new ArrayList<>(picks.size());
        for (FlipCandidate c : picks)
        {
            ids.add(c.getId());
        }
        return ids;
    }

    private String buildGeFilterTitle()
    {
        int count = visiblePicks.size();
        String stackLabel = config != null ? GeFlipCalculator.formatCashLabel(config.cashStack()) : "725k";
        return "Top " + count + " Flips (" + stackLabel + ")";
    }

    public List<TrackedFlipPosition> getTrackedFlips()
    {
        return tracker != null ? tracker.getTrackedFlipsSnapshot() : Collections.emptyList();
    }

    public Map<Integer, TrackedFlipPosition> getTrackedFlipsBySlot()
    {
        return tracker != null ? tracker.getTrackedFlipsBySlot() : Collections.emptyMap();
    }

    public void trackCandidateManually(FlipCandidate candidate)
    {
        if (tracker != null && tracker.trackManual(candidate))
        {
            refreshPanel();
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
            }
        }
    }

    public void removeTrackedFlip(int itemId)
    {
        if (tracker != null && tracker.removeTracked(itemId))
        {
            refreshPanel();
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
            }
        }
    }

    public void clearAllTrackedFlips()
    {
        if (tracker != null)
        {
            tracker.clearAllTracked();
            refreshPanel();
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
            }
        }
    }

    public void filterGeSearchToCandidate(FlipCandidate candidate)
    {
        if (candidate == null || geInterface == null || clientThread == null)
        {
            return;
        }
        clientThread.invokeLater(() -> {
            if (client != null && client.getVarcIntValue(VarClientID.MESLAYERMODE) == 14)
            {
                geInterface.filterSingleItem(candidate);
            }
        });
    }

    private void refreshPanel()
    {
        GeFlipHelperPanel p = this.panel;
        if (p != null)
        {
            p.refreshView(currentSnapshot, visiblePicks, getTrackedFlips());
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (!GeFlipHelperConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        String key = event.getKey();
        if (GeFlipHelperConfig.KEY_TRACKED_FLIPS_JSON.equals(key))
        {
            return;
        }

        if (GeFlipHelperConfig.KEY_SHOW_SIDEBAR_PANEL.equals(key))
        {
            if (config.showSidebarPanel())
            {
                setupSidebarPanel();
                refreshPanel();
            }
            else
            {
                removeSidebarPanel();
            }
            return;
        }

        if (GeFlipHelperConfig.KEY_HIDE_ACTIVE_GE_OFFERS.equals(key)
                || GeFlipHelperConfig.KEY_TOP_COUNT.equals(key))
        {
            recomputeVisiblePicks();
            refreshPanel();
            if (clientThread != null)
            {
                clientThread.invokeLater(() -> {
                    if (geInterface != null && geInterface.isActive())
                    {
                        geInterface.refreshCachedIds();
                    }
                });
            }
        }

        if (GeFlipHelperConfig.KEY_SITE_BASE_URL.equals(key)
                || GeFlipHelperConfig.KEY_CASH_STACK.equals(key)
                || GeFlipHelperConfig.KEY_SCOPE.equals(key)
                || GeFlipHelperConfig.KEY_FILL_TIME.equals(key)
                || GeFlipHelperConfig.KEY_FLIP_FOCUS.equals(key)
                || GeFlipHelperConfig.KEY_TOP_COUNT.equals(key))
        {
            if (panel != null)
            {
                panel.syncControlsFromConfig();
            }
            requestRefresh(true);
        }

        if (GeFlipHelperConfig.KEY_ENABLE_GE_SEARCH_FILTER.equals(key) && clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (geInterface != null)
                {
                    if (config.enableGeSearchFilter() && geInterface.isAtGrandExchange())
                    {
                        geInterface.init();
                    }
                    else
                    {
                        geInterface.destroy();
                    }
                }
            });
        }

        if ((GeFlipHelperConfig.KEY_ENABLE_CHATBOX_QUICK_FILL.equals(key)
                || GeFlipHelperConfig.KEY_QUICK_FILL_HOTKEY.equals(key)) && clientThread != null)
        {
            clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGGED_IN && clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (tracker != null && client != null)
                {
                    tracker.syncOffersSnapshot(client.getGrandExchangeOffers(), currentSnapshot, config.rememberTrackedFlips());
                    refreshInventoryCounts();
                }
                recomputeVisiblePicks();
                refreshOfferContextAndQuickFill();
                refreshPanel();
            });
        }
    }

    @Subscribe
    public void onScriptPostFired(ScriptPostFired event)
    {
        if (geInterface != null)
        {
            geInterface.onScriptPostFired(event);
            if (event.getScriptId() == ScriptID.GE_ITEM_SEARCH)
            {
                geInterface.annotateSearchResults(visiblePicksById);
            }
        }
        if (event.getScriptId() == ScriptID.GE_OFFERS_SETUP_BUILD)
        {
            refreshOfferContextAndQuickFill();
        }
    }

    @Subscribe
    public void onGrandExchangeSearched(GrandExchangeSearched event)
    {
        if (geInterface != null)
        {
            geInterface.onGrandExchangeSearched(event);
        }
    }

    @Subscribe
    public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
    {
        if (tracker == null || event == null)
        {
            return;
        }
        GrandExchangeOffer offer = event.getOffer();
        tracker.onGrandExchangeOfferChanged(event.getSlot(), offer, currentSnapshot, config.rememberTrackedFlips());
        recomputeVisiblePicks();
        refreshPanel();
        if (geInterface != null && geInterface.isActive())
        {
            geInterface.refreshCachedIds();
        }
        refreshOfferContextAndQuickFill();
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() == InventoryID.INV)
        {
            refreshInventoryCounts();
            refreshOfferContextAndQuickFill();
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        int varpId = event.getVarpId();
        int varbitId = event.getVarbitId();
        if (varpId == VarPlayerID.TRADINGPOST_SEARCH
                || varpId == VarPlayerID.GE_NEWOFFER_PRICE
                || varbitId == VarbitID.GE_NEWOFFER_QUANTITY
                || varbitId == VarbitID.GE_NEWOFFER_TYPE)
        {
            refreshOfferContextAndQuickFill();
        }
    }

    @Subscribe
    public void onVarClientIntChanged(VarClientIntChanged event)
    {
        if (event.getIndex() == VarClientID.MESLAYERMODE)
        {
            refreshOfferContextAndQuickFill();
            if (clientThread != null)
            {
                clientThread.invokeLater(this::refreshOfferContextAndQuickFill);
            }
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        refreshOfferContextAndQuickFill();
    }

    private void refreshInventoryCounts()
    {
        if (client == null || tracker == null)
        {
            return;
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null || inv.getItems() == null)
        {
            tracker.updateInventoryCounts(Collections.emptyMap());
            return;
        }
        Map<Integer, Integer> counts = new HashMap<>();
        for (Item item : inv.getItems())
        {
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }
            int canonicalId = itemManager != null ? itemManager.canonicalize(item.getId()) : item.getId();
            counts.merge(canonicalId, item.getQuantity(), Integer::sum);
        }
        tracker.updateInventoryCounts(counts);
    }

    private void refreshOfferContextAndQuickFill()
    {
        if (client == null)
        {
            return;
        }
        boolean atGe = geInterface != null && geInterface.isAtGrandExchange();
        Widget geFrame = client.getWidget(InterfaceID.GE_OFFERS, 1);
        boolean geOpen = geFrame != null && !geFrame.isHidden();
        Widget setupWidget = client.getWidget(InterfaceID.GeOffers.SETUP);
        boolean setupOpen = geOpen && setupWidget != null && !setupWidget.isHidden();

        boolean sellOffer = false;
        int selectedItemId = -1;
        long currentPrice = 0L;
        int currentQty = 0;
        int invQty = 0;
        OfferGuidance guidance = null;
        PromptKind promptKind = PromptKind.NONE;
        int promptTargetValue = 0;
        String promptTargetLabel = "";
        boolean quickFillReady = false;

        if (setupOpen)
        {
            sellOffer = client.getVarbitValue(VarbitID.GE_NEWOFFER_TYPE) == 1;
            selectedItemId = client.getVarpValue(VarPlayerID.TRADINGPOST_SEARCH);
            currentPrice = readOfferPrice();
            currentQty = client.getVarbitValue(VarbitID.GE_NEWOFFER_QUANTITY);
            invQty = tracker != null ? tracker.getInventoryCount(selectedItemId) : 0;

            if (tracker != null && selectedItemId > 0)
            {
                guidance = tracker.resolveOfferGuidance(selectedItemId, sellOffer, currentSnapshot);
            }

            if (guidance != null && chatboxQuickFill != null)
            {
                promptKind = chatboxQuickFill.detectCurrentPromptKind();
                String hotkeyText = GeFlipChatboxQuickFill.formatHotkey(config != null ? config.quickFillHotkey() : null);
                if (promptKind == PromptKind.PRICE)
                {
                    promptTargetValue = sellOffer ? guidance.getTargetSellPrice() : guidance.getTargetBuyPrice();
                    if (promptTargetValue > 0)
                    {
                        String action = sellOffer ? "sell" : "buy";
                        promptTargetLabel = "Click or [" + hotkeyText + "] to fill " + action + " price: "
                                + GeFlipCalculator.formatGp(promptTargetValue) + " gp";
                        quickFillReady = true;
                    }
                }
                else if (promptKind == PromptKind.QUANTITY && !sellOffer)
                {
                    promptTargetValue = guidance.getRecommendedQuantity();
                    if (promptTargetValue > 0)
                    {
                        promptTargetLabel = "Click or [" + hotkeyText + "] to fill qty: "
                                + GeFlipCalculator.formatGp(promptTargetValue);
                        quickFillReady = true;
                    }
                }
            }
        }

        ActiveGeOfferContext nextContext = ActiveGeOfferContext.builder()
                .atGrandExchange(atGe)
                .geOpen(geOpen)
                .offerSetupOpen(setupOpen)
                .sellOffer(sellOffer)
                .selectedItemId(selectedItemId)
                .currentOfferPrice(currentPrice)
                .currentOfferQuantity(currentQty)
                .inventoryItemQuantity(invQty)
                .promptKind(promptKind)
                .promptTargetValue(promptTargetValue)
                .promptTargetLabel(promptTargetLabel)
                .activeGuidance(guidance)
                .quickFillReady(quickFillReady)
                .build();

        this.offerContext = nextContext;
        if (chatboxQuickFill != null)
        {
            chatboxQuickFill.updateWidget(nextContext);
        }
    }

    private long readOfferPrice()
    {
        try
        {
            return client.getVarpLongValue(VarPlayerID.GE_NEWOFFER_PRICE);
        }
        catch (IllegalArgumentException | UnsupportedOperationException ex)
        {
            return client.getVarpValue(VarPlayerID.GE_NEWOFFER_PRICE);
        }
    }

    @Override
    public void keyTyped(KeyEvent e)
    {
        if (chatboxQuickFill != null)
        {
            chatboxQuickFill.handleKeyTyped(e);
        }
    }

    @Override
    public void keyPressed(KeyEvent e)
    {
        if (chatboxQuickFill != null)
        {
            chatboxQuickFill.handleKeyPressed(e);
        }
    }

    @Override
    public void keyReleased(KeyEvent e)
    {
        // no-op
    }

    // Package-private test seams
    void setDependenciesForTest(
            Client client,
            ClientThread clientThread,
            GeFlipHelperConfig config,
            GeFlipHelperGrandExchangeInterface geInterface,
            GeFlipChatboxQuickFill chatboxQuickFill,
            GeFlipTracker tracker)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.config = config;
        this.geInterface = geInterface;
        this.chatboxQuickFill = chatboxQuickFill;
        this.tracker = tracker;
    }
}
