package net.runelite.client.plugins.microbot.gefliphelper;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.LiveItemPrice;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.OfferGuidance;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipStatus;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tracks active GE offer slots, inventory item quantities, and remembered flip positions
 * so target sell prices stay available even after items rotate out of the top flip list.
 */
@Slf4j
@Singleton
public class GeFlipTracker
{
    private static final Type TRACKED_LIST_TYPE = new TypeToken<List<TrackedFlipPosition>>()
    {
    }.getType();

    private final ConfigManager configManager;
    private final Gson gson;

    private final Map<Integer, TrackedFlipPosition> trackedFlips = new LinkedHashMap<>();
    private final Map<Integer, SlotRecord> activeSlots = new HashMap<>();
    private final Map<Integer, Integer> inventoryItemCounts = new HashMap<>();

    private static final class SlotRecord
    {
        final int itemId;
        final GrandExchangeOfferState state;
        final int quantitySold;
        final int totalQuantity;
        final int price;
        final long spent;

        SlotRecord(GrandExchangeOffer offer)
        {
            this.itemId = offer.getItemId();
            this.state = offer.getState();
            this.quantitySold = offer.getQuantitySold();
            this.totalQuantity = offer.getTotalQuantity();
            this.price = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, offer.getPrice()));
            this.spent = offer.getSpent();
        }
    }

    @Inject
    public GeFlipTracker(ConfigManager configManager, Gson gson)
    {
        this.configManager = configManager;
        this.gson = gson != null ? gson : new Gson();
    }

    public synchronized void loadPersisted()
    {
        if (configManager == null)
        {
            return;
        }
        String json = configManager.getConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_TRACKED_FLIPS_JSON);
        loadFromJson(json);
    }

    synchronized void loadFromJson(String json)
    {
        trackedFlips.clear();
        if (json == null || json.trim().isEmpty())
        {
            return;
        }
        try
        {
            List<TrackedFlipPosition> list = gson.fromJson(json, TRACKED_LIST_TYPE);
            if (list != null)
            {
                for (TrackedFlipPosition pos : list)
                {
                    if (pos != null && pos.getItemId() > 0 && pos.getStatus() != null)
                    {
                        trackedFlips.put(pos.getItemId(), pos);
                    }
                }
            }
        }
        catch (Exception ex)
        {
            log.debug("Failed loading persisted tracked flips: {}", ex.getMessage());
        }
    }

    synchronized String toJson()
    {
        return gson.toJson(new ArrayList<>(trackedFlips.values()), TRACKED_LIST_TYPE);
    }

    private void persistLocked()
    {
        if (configManager == null)
        {
            return;
        }
        configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_TRACKED_FLIPS_JSON, toJson());
    }

    public synchronized Set<Integer> getActiveOfferItemIds()
    {
        Set<Integer> ids = new HashSet<>();
        for (SlotRecord record : activeSlots.values())
        {
            if (isActiveState(record.state) && record.itemId > 0)
            {
                ids.add(record.itemId);
            }
        }
        return Collections.unmodifiableSet(ids);
    }

    public synchronized Map<Integer, TrackedFlipPosition> getTrackedFlipsBySlot()
    {
        Map<Integer, TrackedFlipPosition> bySlot = new HashMap<>();
        for (TrackedFlipPosition pos : trackedFlips.values())
        {
            if (pos.getActiveSlot() >= 0 && pos.getActiveSlot() < 8)
            {
                bySlot.put(pos.getActiveSlot(), pos.toBuilder().build());
            }
        }
        return bySlot;
    }

    public synchronized List<TrackedFlipPosition> getTrackedFlipsSnapshot()
    {
        List<TrackedFlipPosition> copy = new ArrayList<>(trackedFlips.size());
        for (TrackedFlipPosition pos : trackedFlips.values())
        {
            copy.add(pos.toBuilder().build());
        }
        return Collections.unmodifiableList(copy);
    }

    public synchronized TrackedFlipPosition getTrackedFlip(int itemId)
    {
        TrackedFlipPosition pos = trackedFlips.get(itemId);
        return pos != null ? pos.toBuilder().build() : null;
    }

    public synchronized Set<Integer> getTrackedItemIds()
    {
        return Collections.unmodifiableSet(new HashSet<>(trackedFlips.keySet()));
    }

    public synchronized void updateInventoryCounts(Map<Integer, Integer> counts)
    {
        inventoryItemCounts.clear();
        if (counts != null)
        {
            inventoryItemCounts.putAll(counts);
        }
    }

    public synchronized int getInventoryCount(int itemId)
    {
        Integer count = inventoryItemCounts.get(itemId);
        return count != null ? count : 0;
    }

    public synchronized boolean trackManual(FlipCandidate candidate)
    {
        if (candidate == null || candidate.getId() <= 0)
        {
            return false;
        }
        TrackedFlipPosition existing = trackedFlips.get(candidate.getId());
        TrackedFlipStatus status = existing != null ? existing.getStatus() : TrackedFlipStatus.READY_TO_SELL;
        int slot = existing != null ? existing.getActiveSlot() : -1;
        int avgBuy = existing != null && existing.getActualAvgBuyPrice() > 0
                ? existing.getActualAvgBuyPrice()
                : candidate.getBuyPrice();

        TrackedFlipPosition updated = TrackedFlipPosition.builder()
                .itemId(candidate.getId())
                .itemName(candidate.getName())
                .targetBuyPrice(candidate.getBuyPrice())
                .targetSellPrice(candidate.getSellPrice())
                .targetQuantity(candidate.getRecommendedQuantity())
                .actualAvgBuyPrice(avgBuy)
                .activeSlot(slot)
                .status(status)
                .liveBuyPrice(candidate.getBuyPrice())
                .liveSellPrice(candidate.getSellPrice())
                .updatedAtMillis(System.currentTimeMillis())
                .build();
        trackedFlips.put(candidate.getId(), updated);
        persistLocked();
        return true;
    }

    public synchronized boolean removeTracked(int itemId)
    {
        TrackedFlipPosition removed = trackedFlips.remove(itemId);
        if (removed != null)
        {
            persistLocked();
            return true;
        }
        return false;
    }

    public synchronized void clearAllTracked()
    {
        if (trackedFlips.isEmpty())
        {
            return;
        }
        trackedFlips.clear();
        persistLocked();
    }

    public synchronized void syncOffersSnapshot(
            GrandExchangeOffer[] offers,
            FlipsSnapshot snapshot,
            boolean rememberEnabled)
    {
        activeSlots.clear();
        if (offers == null)
        {
            return;
        }
        boolean dirty = false;
        for (int slot = 0; slot < offers.length; slot++)
        {
            GrandExchangeOffer offer = offers[slot];
            if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY)
            {
                continue;
            }
            SlotRecord record = new SlotRecord(offer);
            if (record.itemId <= 0)
            {
                continue;
            }
            activeSlots.put(slot, record);
            if (rememberEnabled)
            {
                dirty |= applyOfferRecordLocked(slot, record, snapshot);
            }
        }
        if (dirty)
        {
            persistLocked();
        }
    }

    public synchronized boolean onGrandExchangeOfferChanged(
            int slot,
            GrandExchangeOffer offer,
            FlipsSnapshot snapshot,
            boolean rememberEnabled)
    {
        SlotRecord previous = activeSlots.get(slot);
        if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY)
        {
            activeSlots.remove(slot);
            boolean dirty = handleSlotClearedLocked(slot, previous, rememberEnabled);
            if (dirty)
            {
                persistLocked();
            }
            return dirty;
        }

        SlotRecord current = new SlotRecord(offer);
        activeSlots.put(slot, current);
        if (!rememberEnabled || current.itemId <= 0)
        {
            return false;
        }
        boolean dirty = applyOfferRecordLocked(slot, current, snapshot);
        if (dirty)
        {
            persistLocked();
        }
        return dirty;
    }

    private boolean applyOfferRecordLocked(int slot, SlotRecord offer, FlipsSnapshot snapshot)
    {
        GrandExchangeOfferState state = offer.state;
        int itemId = offer.itemId;
        TrackedFlipPosition existing = trackedFlips.get(itemId);
        FlipCandidate candidate = findCandidate(snapshot, itemId);
        long now = System.currentTimeMillis();

        if (state == GrandExchangeOfferState.BUYING || state == GrandExchangeOfferState.BOUGHT)
        {
            if (existing == null && candidate == null)
            {
                return false;
            }
            int avgBuy = computeAvgPrice(offer.quantitySold, offer.spent,
                    existing != null ? existing.getActualAvgBuyPrice() : offer.price);
            TrackedFlipStatus status = state == GrandExchangeOfferState.BOUGHT
                    ? TrackedFlipStatus.READY_TO_SELL
                    : TrackedFlipStatus.BUYING;

            TrackedFlipPosition updated = TrackedFlipPosition.builder()
                    .itemId(itemId)
                    .itemName(existing != null ? existing.getItemName() : candidate.getName())
                    .targetBuyPrice(existing != null ? existing.getTargetBuyPrice() : candidate.getBuyPrice())
                    .targetSellPrice(existing != null ? existing.getTargetSellPrice() : candidate.getSellPrice())
                    .targetQuantity(offer.totalQuantity > 0
                            ? offer.totalQuantity
                            : (existing != null ? existing.getTargetQuantity() : candidate.getRecommendedQuantity()))
                    .actualAvgBuyPrice(avgBuy)
                    .activeSlot(slot)
                    .status(status)
                    .liveBuyPrice(candidate != null ? candidate.getBuyPrice() : (existing != null ? existing.getLiveBuyPrice() : null))
                    .liveSellPrice(candidate != null ? candidate.getSellPrice() : (existing != null ? existing.getLiveSellPrice() : null))
                    .updatedAtMillis(now)
                    .build();
            trackedFlips.put(itemId, updated);
            return true;
        }

        if (state == GrandExchangeOfferState.SELLING)
        {
            if (existing == null)
            {
                return false;
            }
            TrackedFlipPosition updated = existing.toBuilder()
                    .activeSlot(slot)
                    .status(TrackedFlipStatus.SELLING)
                    .liveBuyPrice(candidate != null ? candidate.getBuyPrice() : existing.getLiveBuyPrice())
                    .liveSellPrice(candidate != null ? candidate.getSellPrice() : existing.getLiveSellPrice())
                    .updatedAtMillis(now)
                    .build();
            trackedFlips.put(itemId, updated);
            return true;
        }

        if (state == GrandExchangeOfferState.CANCELLED_BUY && existing != null)
        {
            if (offer.quantitySold > 0)
            {
                int avgBuy = computeAvgPrice(offer.quantitySold, offer.spent, existing.getActualAvgBuyPrice());
                trackedFlips.put(itemId, existing.toBuilder()
                        .activeSlot(slot)
                        .targetQuantity(offer.quantitySold)
                        .actualAvgBuyPrice(avgBuy)
                        .status(TrackedFlipStatus.READY_TO_SELL)
                        .updatedAtMillis(now)
                        .build());
                return true;
            }
            return false;
        }

        if (state == GrandExchangeOfferState.CANCELLED_SELL && existing != null)
        {
            trackedFlips.put(itemId, existing.toBuilder()
                    .activeSlot(slot)
                    .status(TrackedFlipStatus.READY_TO_SELL)
                    .updatedAtMillis(now)
                    .build());
            return true;
        }

        return false;
    }

    private boolean handleSlotClearedLocked(int slot, SlotRecord previous, boolean rememberEnabled)
    {
        if (previous == null || previous.itemId <= 0)
        {
            return false;
        }
        TrackedFlipPosition existing = trackedFlips.get(previous.itemId);
        if (existing == null)
        {
            return false;
        }

        if (previous.state == GrandExchangeOfferState.BOUGHT
                || (previous.state == GrandExchangeOfferState.CANCELLED_BUY && previous.quantitySold > 0)
                || previous.state == GrandExchangeOfferState.CANCELLED_SELL)
        {
            if (!rememberEnabled)
            {
                trackedFlips.remove(previous.itemId);
                return true;
            }
            int avgBuy = computeAvgPrice(previous.quantitySold, previous.spent, existing.getActualAvgBuyPrice());
            trackedFlips.put(previous.itemId, existing.toBuilder()
                    .activeSlot(-1)
                    .actualAvgBuyPrice(avgBuy)
                    .status(TrackedFlipStatus.READY_TO_SELL)
                    .updatedAtMillis(System.currentTimeMillis())
                    .build());
            return true;
        }

        if (previous.state == GrandExchangeOfferState.SOLD
                || (previous.state == GrandExchangeOfferState.CANCELLED_BUY && previous.quantitySold <= 0))
        {
            if (getInventoryCount(previous.itemId) <= 0)
            {
                trackedFlips.remove(previous.itemId);
                return true;
            }
            trackedFlips.put(previous.itemId, existing.toBuilder()
                    .activeSlot(-1)
                    .status(TrackedFlipStatus.READY_TO_SELL)
                    .updatedAtMillis(System.currentTimeMillis())
                    .build());
            return true;
        }

        if (existing.getActiveSlot() == slot)
        {
            trackedFlips.put(previous.itemId, existing.toBuilder()
                    .activeSlot(-1)
                    .updatedAtMillis(System.currentTimeMillis())
                    .build());
            return true;
        }
        return false;
    }

    public synchronized void applyLivePrices(Map<Integer, LiveItemPrice> livePrices)
    {
        if (livePrices == null || livePrices.isEmpty())
        {
            return;
        }
        for (Map.Entry<Integer, LiveItemPrice> entry : livePrices.entrySet())
        {
            TrackedFlipPosition existing = trackedFlips.get(entry.getKey());
            if (existing == null)
            {
                continue;
            }
            LiveItemPrice live = entry.getValue();
            trackedFlips.put(entry.getKey(), existing.toBuilder()
                    .liveBuyPrice(live.getLiveBuyPrice() != null ? live.getLiveBuyPrice() : existing.getLiveBuyPrice())
                    .liveSellPrice(live.getLiveSellPrice() != null ? live.getLiveSellPrice() : existing.getLiveSellPrice())
                    .build());
        }
    }

    public synchronized OfferGuidance resolveOfferGuidance(int itemId, boolean isSellOffer, FlipsSnapshot snapshot)
    {
        if (itemId <= 0)
        {
            return null;
        }
        FlipCandidate candidate = findCandidate(snapshot, itemId);
        TrackedFlipPosition tracked = trackedFlips.get(itemId);

        if (candidate == null && tracked == null)
        {
            return null;
        }

        if (isSellOffer && tracked != null)
        {
            Integer liveBuy = candidate != null ? candidate.getBuyPrice() : tracked.getLiveBuyPrice();
            Integer liveSell = candidate != null ? candidate.getSellPrice() : tracked.getLiveSellPrice();
            int baseBuy = tracked.getActualAvgBuyPrice() > 0 ? tracked.getActualAvgBuyPrice() : tracked.getTargetBuyPrice();
            int targetSell = tracked.getTargetSellPrice();
            int qty = tracked.getTargetQuantity();
            int profitEach = GeFlipCalculator.calculateProfit(targetSell, baseBuy, itemId);
            boolean marginGone = liveBuy != null && liveSell != null
                    && GeFlipCalculator.calculateProfit(liveSell, baseBuy, itemId) <= 0;
            boolean priceMoved = liveSell != null && liveSell < targetSell;
            return OfferGuidance.builder()
                    .itemId(itemId)
                    .itemName(tracked.getItemName())
                    .targetBuyPrice(baseBuy)
                    .targetSellPrice(targetSell)
                    .recommendedQuantity(qty)
                    .actualAvgBuyPrice(tracked.getActualAvgBuyPrice())
                    .liveBuyPrice(liveBuy)
                    .liveSellPrice(liveSell)
                    .totalCost((long) baseBuy * qty)
                    .totalProfit((long) profitEach * qty)
                    .roiPercent(baseBuy > 0 ? (profitEach * 100.0) / baseBuy : 0.0)
                    .fromTrackedPosition(true)
                    .marginGone(marginGone)
                    .priceMoved(priceMoved)
                    .build();
        }

        if (candidate != null)
        {
            boolean priceMoved = false;
            boolean marginGone = candidate.getProfitEach() <= 0;
            return OfferGuidance.builder()
                    .itemId(itemId)
                    .itemName(candidate.getName())
                    .targetBuyPrice(candidate.getBuyPrice())
                    .targetSellPrice(candidate.getSellPrice())
                    .recommendedQuantity(candidate.getRecommendedQuantity())
                    .actualAvgBuyPrice(tracked != null ? tracked.getActualAvgBuyPrice() : 0)
                    .liveBuyPrice(candidate.getBuyPrice())
                    .liveSellPrice(candidate.getSellPrice())
                    .totalCost(candidate.getTotalCost())
                    .totalProfit(candidate.getTotalProfit())
                    .roiPercent(candidate.getRoiPercent())
                    .fromTrackedPosition(false)
                    .marginGone(marginGone)
                    .priceMoved(priceMoved)
                    .build();
        }

        // Fallback to tracked position for buy offer if rotated off snapshot
        Integer liveBuy = tracked.getLiveBuyPrice();
        Integer liveSell = tracked.getLiveSellPrice();
        int targetBuy = tracked.getTargetBuyPrice();
        int targetSell = tracked.getTargetSellPrice();
        int qty = tracked.getTargetQuantity();
        int profitEach = GeFlipCalculator.calculateProfit(targetSell, targetBuy, itemId);
        boolean marginGone = liveBuy != null && liveSell != null
                && GeFlipCalculator.calculateProfit(liveSell, liveBuy, itemId) <= 0;
        boolean priceMoved = liveBuy != null && liveBuy > targetBuy;

        return OfferGuidance.builder()
                .itemId(itemId)
                .itemName(tracked.getItemName())
                .targetBuyPrice(targetBuy)
                .targetSellPrice(targetSell)
                .recommendedQuantity(qty)
                .actualAvgBuyPrice(tracked.getActualAvgBuyPrice())
                .liveBuyPrice(liveBuy)
                .liveSellPrice(liveSell)
                .totalCost((long) targetBuy * qty)
                .totalProfit((long) profitEach * qty)
                .roiPercent(targetBuy > 0 ? (profitEach * 100.0) / targetBuy : 0.0)
                .fromTrackedPosition(true)
                .marginGone(marginGone)
                .priceMoved(priceMoved)
                .build();
    }

    private static boolean isActiveState(GrandExchangeOfferState state)
    {
        return state == GrandExchangeOfferState.BUYING
                || state == GrandExchangeOfferState.BOUGHT
                || state == GrandExchangeOfferState.SELLING;
    }

    private static int computeAvgPrice(int quantitySold, long spent, int fallback)
    {
        if (quantitySold > 0 && spent > 0)
        {
            return (int) Math.round(spent / (double) quantitySold);
        }
        return fallback;
    }

    private static FlipCandidate findCandidate(FlipsSnapshot snapshot, int itemId)
    {
        if (snapshot == null)
        {
            return null;
        }
        for (FlipCandidate c : snapshot.getSafeCandidates())
        {
            if (c.getId() == itemId)
            {
                return c;
            }
        }
        return null;
    }
}
