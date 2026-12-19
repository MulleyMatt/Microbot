package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipSizing;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.PromptKind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure math and formatting helpers ported directly from OSRSFlipSite
 * (src/lib/osrs/flips.ts, economy.ts, and format.ts).
 */
public final class GeFlipCalculator
{
    public static final int BLOCKS_PER_DAY = 288;
    public static final double MARKET_SHARE = 0.5;
    public static final long MIN_CASH_STACK = 10_000L;
    public static final double GE_TAX_RATE = 0.02;
    public static final int GE_MAX_TAX = 5_000_000;
    public static final int TAX_FLOOR = 50;

    public static final Set<Integer> TAX_EXEMPT_ITEM_IDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            13190, // Old school bond
            1755,  // Chisel
            5325,  // Gardening trowel
            1785,  // Glassblowing pipe
            2347,  // Hammer
            1733,  // Needle
            233,   // Pestle and mortar
            5341,  // Rake
            8794,  // Saw
            5329,  // Secateurs
            5343,  // Seed dibber
            1735,  // Shears
            952,   // Spade
            5331   // Watering can
    )));

    private static final Set<String> PRESET_CASH_STACKS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "10m", "50m", "100m", "1b", "any"
    )));

    private static final Pattern RS_NUMBER_PATTERN = Pattern.compile("^(\\d*\\.?\\d+)([kmb])?$");

    private static final long[] SUFFIX_FROM = {1_000_000_000_000L, 1_000_000_000L, 1_000_000L, 1_000L, 1L};
    private static final String[] SUFFIX_LABEL = {"t", "b", "m", "k", ""};

    private GeFlipCalculator()
    {
    }

    public static Long parseRuneScapeNumber(String raw)
    {
        if (raw == null)
        {
            return null;
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replace(",", "")
                .replaceAll("\\s+", "")
                .replaceAll("gp$", "");
        if (cleaned.isEmpty())
        {
            return null;
        }
        Matcher matcher = RS_NUMBER_PATTERN.matcher(cleaned);
        if (!matcher.matches())
        {
            return null;
        }
        double num;
        try
        {
            num = Double.parseDouble(matcher.group(1));
        }
        catch (NumberFormatException ex)
        {
            return null;
        }
        if (!Double.isFinite(num))
        {
            return null;
        }
        String suffix = matcher.group(2);
        double mult = 1.0;
        if ("b".equals(suffix))
        {
            mult = 1_000_000_000.0;
        }
        else if ("m".equals(suffix))
        {
            mult = 1_000_000.0;
        }
        else if ("k".equals(suffix))
        {
            mult = 1_000.0;
        }
        return Math.round(num * mult);
    }

    public static String normalizeCashQueryParam(String raw)
    {
        if (raw == null)
        {
            return "100m";
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (PRESET_CASH_STACKS.contains(trimmed))
        {
            return trimmed;
        }
        Long parsed = parseRuneScapeNumber(trimmed);
        if (parsed == null || parsed < MIN_CASH_STACK)
        {
            return "100m";
        }
        return Long.toString(parsed);
    }

    public static String formatCashLabel(String raw)
    {
        String normalized = normalizeCashQueryParam(raw);
        if (PRESET_CASH_STACKS.contains(normalized))
        {
            return "any".equals(normalized) ? "Any" : normalized;
        }
        Long parsed = parseRuneScapeNumber(normalized);
        if (parsed == null)
        {
            return normalized;
        }
        String abbr = formatAbbreviated(parsed);
        Long roundTrip = parseRuneScapeNumber(abbr);
        return (roundTrip != null && roundTrip.longValue() == parsed.longValue())
                ? abbr
                : formatGp(parsed);
    }

    public static int calculateTax(int sellPrice, int itemId)
    {
        if (sellPrice < TAX_FLOOR || TAX_EXEMPT_ITEM_IDS.contains(itemId))
        {
            return 0;
        }
        long rawTax = (long) Math.floor(sellPrice * GE_TAX_RATE);
        return (int) Math.min(rawTax, GE_MAX_TAX);
    }

    public static int calculateProfit(int sellPrice, int buyPrice, int itemId)
    {
        int margin = sellPrice - buyPrice;
        return margin - calculateTax(sellPrice, itemId);
    }

    public static Double tradeGapHours(Integer activeBlocks24h)
    {
        if (activeBlocks24h == null || activeBlocks24h <= 0)
        {
            return null;
        }
        if (activeBlocks24h >= BLOCKS_PER_DAY)
        {
            return 0.0;
        }
        double lambda = -Math.log(1.0 - (activeBlocks24h / (double) BLOCKS_PER_DAY));
        if (lambda <= 0.0 || !Double.isFinite(lambda))
        {
            return null;
        }
        return (24.0 / BLOCKS_PER_DAY) / lambda;
    }

    public static boolean fillsWithin(Integer sellBlocks, Integer buyBlocks, double hours)
    {
        Double buyGap = tradeGapHours(sellBlocks);
        Double sellGap = tradeGapHours(buyBlocks);
        double total = (buyGap != null ? buyGap : 0.0) + (sellGap != null ? sellGap : 0.0);
        return total <= hours;
    }

    public static int estimateCount(double raw)
    {
        if (raw <= 0.0 || !Double.isFinite(raw))
        {
            return 0;
        }
        if (raw < 100.0)
        {
            return (int) Math.floor(raw);
        }
        double step = Math.pow(10.0, Math.floor(Math.log10(raw)) - 1.0);
        return (int) (Math.floor(raw / step) * step);
    }

    public static int fillEstimate(long sideVolume, Integer sellBlocks, Integer buyBlocks, double hours)
    {
        if (!fillsWithin(sellBlocks, buyBlocks, hours))
        {
            return 0;
        }
        return estimateCount((sideVolume / 24.0) * hours * MARKET_SHARE);
    }

    public static int computeFlipQuantity(
            int buyPrice,
            int buyLimit,
            long sideVolume,
            Integer sellBlocks,
            Integer buyBlocks,
            FlipSizing sizing)
    {
        if (buyPrice <= 0 || buyLimit <= 0 || sizing == null)
        {
            return 0;
        }
        int cashCap = sizing.getBudget() == null
                ? Integer.MAX_VALUE
                : (int) Math.max(0L, (long) Math.floor(sizing.getBudget() / buyPrice));
        int marketCap = fillEstimate(sideVolume, sellBlocks, buyBlocks, sizing.getHours());
        return Math.max(0, Math.min(buyLimit, Math.min(cashCap, marketCap)));
    }

    public static Double fillHours(long sideVolume24h, int quantity, Integer activeBlocks24h)
    {
        if (quantity <= 0)
        {
            return null;
        }
        double perHour = sideVolume24h / 24.0;
        if (perHour <= 0.0)
        {
            return Double.POSITIVE_INFINITY;
        }
        Double gap = tradeGapHours(activeBlocks24h);
        return Math.max(quantity / perHour, gap != null ? gap : 0.0);
    }

    public static String formatFillHours(Double hours)
    {
        if (hours == null)
        {
            return "-";
        }
        if (!Double.isFinite(hours))
        {
            return "none";
        }
        if (hours < 1.0)
        {
            return "~" + Math.max(1L, Math.round(hours * 60.0)) + " min";
        }
        if (hours < 24.0)
        {
            if (hours < 10.0)
            {
                double val = Math.round(hours * 10.0) / 10.0;
                return "~" + trimTrailingZero(val) + "h";
            }
            return "~" + Math.round(hours) + "h";
        }
        double days = Math.round((hours / 24.0) * 10.0) / 10.0;
        return "~" + trimTrailingZero(days) + "d";
    }

    public static String liquidityTierLabel(long volume24h, int limit)
    {
        if (limit <= 0)
        {
            return "Thin";
        }
        double limitsPerDay = volume24h / (double) limit;
        if (limitsPerDay >= 24.0)
        {
            return "Deep";
        }
        if (limitsPerDay >= 6.0)
        {
            return "Liquid";
        }
        if (limitsPerDay >= 1.0)
        {
            return "Slow";
        }
        return "Thin";
    }

    public static String formatGp(long value)
    {
        return String.format(Locale.US, "%,d", value);
    }

    public static String formatAbbreviated(long value)
    {
        String sign = value < 0 ? "-" : "";
        long abs = Math.abs(value);
        if (abs < 1000L)
        {
            return sign + abs;
        }
        int tierIdx = SUFFIX_FROM.length - 1;
        for (int i = 0; i < SUFFIX_FROM.length; i++)
        {
            if (abs >= 0.9995 * SUFFIX_FROM[i])
            {
                tierIdx = i;
                break;
            }
        }
        double scaled = abs / (double) SUFFIX_FROM[tierIdx];
        int decimals = scaled >= 99.95 ? 0 : (scaled >= 9.995 ? 1 : 2);
        String formatted = String.format(Locale.US, "%." + decimals + "f", scaled);
        if (formatted.indexOf('.') >= 0)
        {
            formatted = formatted.replaceAll("\\.0+$", "");
            formatted = formatted.replaceAll("(\\.\\d*[1-9])0+$", "$1");
        }
        return sign + formatted + SUFFIX_LABEL[tierIdx];
    }

    public static String formatSignedGp(long value)
    {
        String sign = value > 0 ? "+" : (value < 0 ? "-" : "");
        return sign + formatAbbreviated(Math.abs(value));
    }

    public static String formatShortAge(long epochSec, long nowEpochSec)
    {
        if (epochSec <= 0)
        {
            return "-";
        }
        long diff = Math.max(0L, nowEpochSec - epochSec);
        if (diff < 60L)
        {
            return Math.max(1L, diff) + "s";
        }
        long mins = diff / 60L;
        if (mins < 60L)
        {
            return mins + "m";
        }
        long hrs = mins / 60L;
        if (hrs < 24L)
        {
            return hrs + "h";
        }
        return (hrs / 24L) + "d";
    }

    public static List<FlipCandidate> selectVisiblePicks(
            List<FlipCandidate> ranked,
            Set<Integer> activeOfferItemIds,
            boolean hideActiveOffers,
            int topCount)
    {
        if (ranked == null || ranked.isEmpty() || topCount <= 0)
        {
            return Collections.emptyList();
        }
        int limit = Math.max(1, topCount);
        List<FlipCandidate> result = new ArrayList<>(limit);
        for (FlipCandidate candidate : ranked)
        {
            if (candidate == null)
            {
                continue;
            }
            if (hideActiveOffers && activeOfferItemIds != null && activeOfferItemIds.contains(candidate.getId()))
            {
                continue;
            }
            result.add(candidate.withRank(result.size() + 1));
            if (result.size() >= limit)
            {
                break;
            }
        }
        return result;
    }

    public static PromptKind classifyPrompt(String promptText)
    {
        if (promptText == null)
        {
            return PromptKind.NONE;
        }
        String lower = promptText.toLowerCase(Locale.ROOT);
        if (lower.contains("price"))
        {
            return PromptKind.PRICE;
        }
        if (lower.contains("how many") || lower.contains("quantity"))
        {
            return PromptKind.QUANTITY;
        }
        return PromptKind.NONE;
    }

    private static String trimTrailingZero(double value)
    {
        if (value == Math.floor(value))
        {
            return Long.toString((long) value);
        }
        return String.format(Locale.US, "%.1f", value).replaceAll("\\.0+$", "");
    }
}
