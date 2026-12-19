package net.runelite.client.plugins.microbot.gefliphelper;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFillTime;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFocusMode;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipScope;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipSizing;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.LiveItemPrice;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.net.Proxy;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Asynchronous HTTP client talking to the local OSRSFlipSite JSON API.
 */
@Slf4j
@Singleton
public class GeFlipApiClient
{
    public static final String DEFAULT_BASE_URL = "http://localhost:3000";

    private final OkHttpClient baseClient;
    private final OkHttpClient localClient;
    private final Gson gson;

    @Inject
    public GeFlipApiClient(OkHttpClient okHttpClient, Gson gson)
    {
        this.baseClient = okHttpClient;
        this.localClient = okHttpClient != null
                ? okHttpClient.newBuilder()
                .proxy(Proxy.NO_PROXY)
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
                : null;
        this.gson = gson != null ? gson : new Gson();
    }

    public static String normalizeBaseUrl(String raw)
    {
        if (raw == null || raw.trim().isEmpty())
        {
            return DEFAULT_BASE_URL;
        }
        String trimmed = raw.trim();
        while (trimmed.endsWith("/"))
        {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        try
        {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)))
            {
                return DEFAULT_BASE_URL;
            }
            if (uri.getHost() == null || uri.getHost().isEmpty())
            {
                return DEFAULT_BASE_URL;
            }
            return trimmed;
        }
        catch (IllegalArgumentException ex)
        {
            return DEFAULT_BASE_URL;
        }
    }

    public static boolean isLocalUrl(String url)
    {
        try
        {
            URI uri = URI.create(url);
            String host = uri.getHost();
            if (host == null)
            {
                return false;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            return "localhost".equals(lower) || "127.0.0.1".equals(lower) || "::1".equals(lower) || "[::1]".equals(lower);
        }
        catch (IllegalArgumentException ex)
        {
            return false;
        }
    }

    public void fetchFlipsAsync(
            String rawBaseUrl,
            String rawCashStack,
            FlipScope scope,
            FlipFillTime fillTime,
            FlipFocusMode focus,
            int topCount,
            Consumer<FlipsSnapshot> onResult)
    {
        String baseUrl = normalizeBaseUrl(rawBaseUrl);
        String cashQuery = GeFlipCalculator.normalizeCashQueryParam(rawCashStack);
        String scopeVal = (scope != null ? scope : FlipScope.ALL).getApiValue();
        String fillVal = (fillTime != null ? fillTime : FlipFillTime.ONE_HOUR).getApiValue();
        String focusVal = (focus != null ? focus : FlipFocusMode.ALL).getApiValue();
        int fetchLimit = Math.min(50, Math.max(topCount + 16, 24));

        String url = baseUrl + "/api/money-making/flips"
                + "?cash=" + urlEncode(cashQuery)
                + "&scope=" + urlEncode(scopeVal)
                + "&fill=" + urlEncode(fillVal)
                + "&focus=" + urlEncode(focusVal)
                + "&limit=" + fetchLimit;

        OkHttpClient client = chooseClient(baseUrl);
        if (client == null)
        {
            if (onResult != null)
            {
                onResult.accept(errorSnapshot(cashQuery, "HTTP client unavailable"));
            }
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build();

        client.newCall(request).enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException e)
            {
                log.debug("Failed to fetch flips from {}: {}", baseUrl, e.getMessage());
                if (onResult != null)
                {
                    onResult.accept(errorSnapshot(cashQuery, "Site offline (" + baseUrl + ")"));
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        if (onResult != null)
                        {
                            onResult.accept(errorSnapshot(cashQuery, "Site error HTTP " + response.code()));
                        }
                        return;
                    }
                    FlipsSnapshot snapshot = parseFlipsResponse(body.string(), cashQuery);
                    if (onResult != null)
                    {
                        onResult.accept(snapshot);
                    }
                }
                catch (Exception ex)
                {
                    log.debug("Failed parsing flips response: {}", ex.getMessage());
                    if (onResult != null)
                    {
                        onResult.accept(errorSnapshot(cashQuery, "Invalid flip data"));
                    }
                }
            }
        });
    }

    public void fetchLiveItemPricesAsync(
            String rawBaseUrl,
            Collection<Integer> itemIds,
            Consumer<Map<Integer, LiveItemPrice>> onResult)
    {
        if (itemIds == null || itemIds.isEmpty())
        {
            if (onResult != null)
            {
                onResult.accept(Collections.emptyMap());
            }
            return;
        }

        String baseUrl = normalizeBaseUrl(rawBaseUrl);
        OkHttpClient client = chooseClient(baseUrl);
        if (client == null)
        {
            return;
        }

        StringBuilder idsBuilder = new StringBuilder();
        for (Integer id : itemIds)
        {
            if (id == null || id <= 0)
            {
                continue;
            }
            if (idsBuilder.length() > 0)
            {
                idsBuilder.append(',');
            }
            idsBuilder.append(id);
        }
        if (idsBuilder.length() == 0)
        {
            if (onResult != null)
            {
                onResult.accept(Collections.emptyMap());
            }
            return;
        }

        String url = baseUrl + "/api/items?ids=" + idsBuilder;
        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build();

        client.newCall(request).enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException e)
            {
                log.debug("Failed to fetch live prices from {}: {}", baseUrl, e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        return;
                    }
                    Map<Integer, LiveItemPrice> parsed = parseLiveItemsResponse(body.string());
                    if (onResult != null && !parsed.isEmpty())
                    {
                        onResult.accept(parsed);
                    }
                }
                catch (Exception ex)
                {
                    log.debug("Failed parsing live item prices: {}", ex.getMessage());
                }
            }
        });
    }

    FlipsSnapshot parseFlipsResponse(String json, String queryCashStack)
    {
        if (json == null || json.trim().isEmpty())
        {
            return errorSnapshot(queryCashStack, "Empty response");
        }
        JsonElement rootElem = new JsonParser().parse(json);
        if (!rootElem.isJsonObject())
        {
            return errorSnapshot(queryCashStack, "Unexpected JSON format");
        }
        JsonObject root = rootElem.getAsJsonObject();
        long generatedAt = getLong(root, "generatedAt", 0L);
        int totalAvailable = getInt(root, "total", 0);

        Double budget = null;
        double hours = 1.0;
        if (root.has("sizing") && root.get("sizing").isJsonObject())
        {
            JsonObject sizingObj = root.getAsJsonObject("sizing");
            budget = getNullableDouble(sizingObj, "budget");
            Double parsedHours = getNullableDouble(sizingObj, "hours");
            if (parsedHours != null && parsedHours > 0.0)
            {
                hours = parsedHours;
            }
        }
        FlipSizing sizing = FlipSizing.builder().budget(budget).hours(hours).build();

        List<FlipCandidate> candidates = new ArrayList<>();
        if (root.has("rows") && root.get("rows").isJsonArray())
        {
            JsonArray rows = root.getAsJsonArray("rows");
            int rank = 1;
            for (JsonElement elem : rows)
            {
                if (!elem.isJsonObject())
                {
                    continue;
                }
                JsonObject row = elem.getAsJsonObject();
                int id = getInt(row, "id", -1);
                String name = getString(row, "name", "");
                int buy = getInt(row, "buy", 0);
                int sell = getInt(row, "sell", 0);
                int profit = getInt(row, "profit", GeFlipCalculator.calculateProfit(sell, buy, id));
                int buyLimit = getInt(row, "limit", 0);
                if (id <= 0 || name.isEmpty() || buy <= 0 || buyLimit <= 0)
                {
                    continue;
                }

                long volume = getLong(row, "volume", 0L);
                long buyVolume = getLong(row, "buyVolume", 0L);
                long sellVolume = getLong(row, "sellVolume", 0L);
                Integer buyBlocks = getNullableInt(row, "buyBlocks");
                Integer sellBlocks = getNullableInt(row, "sellBlocks");
                long sideVolume = getLong(row, "sideVolume", Math.min(buyVolume, sellVolume));
                Long tradedAt = getNullableLong(row, "tradedAt");
                String slug = getString(row, "slug", "");
                boolean members = getBoolean(row, "members", true);

                int qty = GeFlipCalculator.computeFlipQuantity(buy, buyLimit, sideVolume, sellBlocks, buyBlocks, sizing);
                long totalCost = (long) buy * qty;
                long totalProfit = (long) profit * qty;
                double roi = buy > 0 ? (profit * 100.0) / buy : 0.0;
                String liqLabel = GeFlipCalculator.liquidityTierLabel(volume, buyLimit);
                Double buyHrs = GeFlipCalculator.fillHours(sellVolume, qty, sellBlocks);
                Double sellHrs = GeFlipCalculator.fillHours(buyVolume, qty, buyBlocks);

                candidates.add(FlipCandidate.builder()
                        .id(id)
                        .name(name)
                        .slug(slug)
                        .members(members)
                        .buyPrice(buy)
                        .sellPrice(sell)
                        .profitEach(profit)
                        .buyLimit(buyLimit)
                        .volume24h(volume)
                        .buyVolume24h(buyVolume)
                        .sellVolume24h(sellVolume)
                        .buyBlocks(buyBlocks)
                        .sellBlocks(sellBlocks)
                        .sideVolume(sideVolume)
                        .tradedAtEpochSec(tradedAt)
                        .rank(rank++)
                        .recommendedQuantity(qty)
                        .totalCost(totalCost)
                        .totalProfit(totalProfit)
                        .roiPercent(roi)
                        .liquidityLabel(liqLabel)
                        .buyFillLabel(GeFlipCalculator.formatFillHours(buyHrs))
                        .sellFillLabel(GeFlipCalculator.formatFillHours(sellHrs))
                        .build());
            }
        }

        return FlipsSnapshot.builder()
                .generatedAtEpochSec(generatedAt)
                .fetchedAtMillis(System.currentTimeMillis())
                .totalAvailable(totalAvailable)
                .sizing(sizing)
                .allCandidates(Collections.unmodifiableList(candidates))
                .queryCashStack(queryCashStack)
                .errorMessage(null)
                .build();
    }

    Map<Integer, LiveItemPrice> parseLiveItemsResponse(String json)
    {
        if (json == null || json.trim().isEmpty())
        {
            return Collections.emptyMap();
        }
        JsonElement rootElem = new JsonParser().parse(json);
        if (!rootElem.isJsonObject())
        {
            return Collections.emptyMap();
        }
        JsonObject root = rootElem.getAsJsonObject();
        if (!root.has("items") || !root.get("items").isJsonArray())
        {
            return Collections.emptyMap();
        }

        Map<Integer, LiveItemPrice> map = new LinkedHashMap<>();
        JsonArray items = root.getAsJsonArray("items");
        for (JsonElement elem : items)
        {
            if (!elem.isJsonObject())
            {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            int id = getInt(obj, "id", -1);
            if (id <= 0)
            {
                continue;
            }
            map.put(id, LiveItemPrice.builder()
                    .itemId(id)
                    .name(getString(obj, "name", ""))
                    .liveBuyPrice(getNullableInt(obj, "low"))
                    .liveSellPrice(getNullableInt(obj, "high"))
                    .buyLimit(getNullableInt(obj, "limit"))
                    .lastTradeEpochSec(getNullableLong(obj, "lastTradeTime"))
                    .build());
        }
        return map;
    }

    private OkHttpClient chooseClient(String baseUrl)
    {
        return isLocalUrl(baseUrl) ? localClient : baseClient;
    }

    private static FlipsSnapshot errorSnapshot(String cashQuery, String message)
    {
        return FlipsSnapshot.builder()
                .generatedAtEpochSec(0L)
                .fetchedAtMillis(System.currentTimeMillis())
                .totalAvailable(0)
                .sizing(FlipSizing.builder().budget(null).hours(1.0).build())
                .allCandidates(Collections.emptyList())
                .queryCashStack(cashQuery)
                .errorMessage(message)
                .build();
    }

    private static String urlEncode(String val)
    {
        return URLEncoder.encode(val, StandardCharsets.UTF_8);
    }

    private static String getString(JsonObject obj, String key, String fallback)
    {
        if (!obj.has(key) || obj.get(key).isJsonNull())
        {
            return fallback;
        }
        try
        {
            return obj.get(key).getAsString();
        }
        catch (Exception ex)
        {
            return fallback;
        }
    }

    private static int getInt(JsonObject obj, String key, int fallback)
    {
        Integer v = getNullableInt(obj, key);
        return v != null ? v : fallback;
    }

    private static Integer getNullableInt(JsonObject obj, String key)
    {
        if (!obj.has(key) || obj.get(key).isJsonNull())
        {
            return null;
        }
        try
        {
            return obj.get(key).getAsInt();
        }
        catch (Exception ex)
        {
            return null;
        }
    }

    private static long getLong(JsonObject obj, String key, long fallback)
    {
        Long v = getNullableLong(obj, key);
        return v != null ? v : fallback;
    }

    private static Long getNullableLong(JsonObject obj, String key)
    {
        if (!obj.has(key) || obj.get(key).isJsonNull())
        {
            return null;
        }
        try
        {
            return obj.get(key).getAsLong();
        }
        catch (Exception ex)
        {
            return null;
        }
    }

    private static Double getNullableDouble(JsonObject obj, String key)
    {
        if (!obj.has(key) || obj.get(key).isJsonNull())
        {
            return null;
        }
        try
        {
            double val = obj.get(key).getAsDouble();
            return Double.isFinite(val) ? val : null;
        }
        catch (Exception ex)
        {
            return null;
        }
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback)
    {
        if (!obj.has(key) || obj.get(key).isJsonNull())
        {
            return fallback;
        }
        try
        {
            return obj.get(key).getAsBoolean();
        }
        catch (Exception ex)
        {
            return fallback;
        }
    }
}
