package net.runelite.client.plugins.microbot.gefliphelper;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Value;

import java.util.Collections;
import java.util.List;

/**
 * Data models and enums for the GE Flip Helper plugin.
 */
public final class GeFlipModels
{
    private GeFlipModels()
    {
    }

    @Getter
    @AllArgsConstructor
    public enum FlipScope
    {
        ALL("all", "All"),
        F2P("f2p", "F2P");

        private final String apiValue;
        private final String displayLabel;

        @Override
        public String toString()
        {
            return displayLabel;
        }
    }

    @Getter
    @AllArgsConstructor
    public enum FlipFillTime
    {
        FIVE_MIN("5m", "5 min"),
        FIFTEEN_MIN("15m", "15 min"),
        THIRTY_MIN("30m", "30 min"),
        ONE_HOUR("1h", "1h"),
        FOUR_HOURS("4h", "4h");

        private final String apiValue;
        private final String displayLabel;

        @Override
        public String toString()
        {
            return displayLabel;
        }
    }

    @Getter
    @AllArgsConstructor
    public enum FlipFocusMode
    {
        ALL("all", "All"),
        VOLUME("volume", "High volume");

        private final String apiValue;
        private final String displayLabel;

        @Override
        public String toString()
        {
            return displayLabel;
        }
    }

    public enum TrackedFlipStatus
    {
        BUYING,
        READY_TO_SELL,
        SELLING
    }

    public enum PromptKind
    {
        NONE,
        PRICE,
        QUANTITY
    }

    @Value
    @Builder
    public static class FlipSizing
    {
        Double budget;
        double hours;
    }

    @Value
    @Builder(toBuilder = true)
    public static class FlipCandidate
    {
        int id;
        String name;
        String slug;
        boolean members;
        int buyPrice;
        int sellPrice;
        int profitEach;
        int buyLimit;
        long volume24h;
        long buyVolume24h;
        long sellVolume24h;
        Integer buyBlocks;
        Integer sellBlocks;
        long sideVolume;
        Long tradedAtEpochSec;
        int rank;
        int recommendedQuantity;
        long totalCost;
        long totalProfit;
        double roiPercent;
        String liquidityLabel;
        String buyFillLabel;
        String sellFillLabel;

        public FlipCandidate withRank(int newRank)
        {
            return this.toBuilder().rank(newRank).build();
        }
    }

    @Value
    @Builder
    public static class FlipsSnapshot
    {
        long generatedAtEpochSec;
        long fetchedAtMillis;
        int totalAvailable;
        FlipSizing sizing;
        List<FlipCandidate> allCandidates;
        String queryCashStack;
        String errorMessage;

        public List<FlipCandidate> getSafeCandidates()
        {
            return allCandidates != null ? allCandidates : Collections.emptyList();
        }

        public boolean hasError()
        {
            return errorMessage != null && !errorMessage.trim().isEmpty();
        }
    }

    @Value
    @Builder
    public static class LiveItemPrice
    {
        int itemId;
        String name;
        Integer liveBuyPrice;
        Integer liveSellPrice;
        Integer buyLimit;
        Long lastTradeEpochSec;
    }

    @Data
    @Builder(toBuilder = true)
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrackedFlipPosition
    {
        private int itemId;
        private String itemName;
        private int targetBuyPrice;
        private int targetSellPrice;
        private int targetQuantity;
        private int actualAvgBuyPrice;
        private int activeSlot;
        private TrackedFlipStatus status;
        private Integer liveBuyPrice;
        private Integer liveSellPrice;
        private long updatedAtMillis;
    }

    @Value
    @Builder
    public static class OfferGuidance
    {
        int itemId;
        String itemName;
        int targetBuyPrice;
        int targetSellPrice;
        int recommendedQuantity;
        int actualAvgBuyPrice;
        Integer liveBuyPrice;
        Integer liveSellPrice;
        long totalCost;
        long totalProfit;
        double roiPercent;
        boolean fromTrackedPosition;
        boolean marginGone;
        boolean priceMoved;
    }

    @Value
    @Builder
    public static class ActiveGeOfferContext
    {
        boolean atGrandExchange;
        boolean geOpen;
        boolean offerSetupOpen;
        boolean sellOffer;
        int selectedItemId;
        long currentOfferPrice;
        int currentOfferQuantity;
        int inventoryItemQuantity;
        PromptKind promptKind;
        int promptTargetValue;
        String promptTargetLabel;
        OfferGuidance activeGuidance;
        boolean quickFillReady;

        public static ActiveGeOfferContext empty()
        {
            return ActiveGeOfferContext.builder()
                    .atGrandExchange(false)
                    .geOpen(false)
                    .offerSetupOpen(false)
                    .sellOffer(false)
                    .selectedItemId(-1)
                    .currentOfferPrice(0L)
                    .currentOfferQuantity(0)
                    .inventoryItemQuantity(0)
                    .promptKind(PromptKind.NONE)
                    .promptTargetValue(0)
                    .promptTargetLabel("")
                    .activeGuidance(null)
                    .quickFillReady(false)
                    .build();
        }
    }
}
