package net.runelite.client.plugins.microbot.gefliphelper;

import com.google.gson.Gson;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.LiveItemPrice;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class GeFlipApiClientTest
{
    @Test
    public void testParseFlipsResponseMatchesLiveSiteSchema()
    {
        String json = "{"
                + "\"generatedAt\":1797703156,"
                + "\"total\":748,"
                + "\"sizing\":{\"budget\":107782.435,\"hours\":1},"
                + "\"rows\":["
                + "  {\"id\":29458,\"name\":\"Adamant seeds\",\"slug\":\"adamant-seeds\",\"members\":true,"
                + "   \"buy\":89,\"sell\":123,\"profit\":32,\"limit\":18000,\"volume\":227480,"
                + "   \"buyVolume\":118939,\"sellVolume\":108541,\"buyBlocks\":288,\"sellBlocks\":288,"
                + "   \"sideVolume\":108541,\"tradedAt\":1797702949},"
                + "  {\"id\":12510,\"name\":\"Armadyl chaps\",\"slug\":\"armadyl-chaps\",\"members\":true,"
                + "   \"buy\":91134,\"sell\":124763,\"profit\":31134,\"limit\":8,\"volume\":344,"
                + "   \"buyVolume\":208,\"sellVolume\":136,\"buyBlocks\":null,\"sellBlocks\":55,"
                + "   \"sideVolume\":136,\"tradedAt\":null}"
                + "]}";

        GeFlipApiClient client = new GeFlipApiClient(null, new Gson());
        FlipsSnapshot snap = client.parseFlipsResponse(json, "725000");

        assertFalse(snap.hasError());
        assertEquals(748, snap.getTotalAvailable());
        assertEquals(2, snap.getSafeCandidates().size());

        FlipCandidate first = snap.getSafeCandidates().get(0);
        assertEquals(29458, first.getId());
        assertEquals("Adamant seeds", first.getName());
        assertEquals(1, first.getRank());
        assertEquals(1211, first.getRecommendedQuantity());
        assertEquals(89L * 1211L, first.getTotalCost());
        assertEquals(32L * 1211L, first.getTotalProfit());
        assertEquals("Liquid", first.getLiquidityLabel());

        FlipCandidate second = snap.getSafeCandidates().get(1);
        assertEquals(12510, second.getId());
        assertEquals(2, second.getRank());
        assertEquals(1, second.getRecommendedQuantity());
        assertNull(second.getBuyBlocks());
        assertNull(second.getTradedAtEpochSec());
    }

    @Test
    public void testParseLiveItemsResponseHandlesNulls()
    {
        String json = "{"
                + "\"generatedAt\":1797703156,"
                + "\"total\":2,"
                + "\"items\":["
                + "  {\"id\":29458,\"name\":\"Adamant seeds\",\"high\":125,\"low\":90,\"limit\":18000,\"lastTradeTime\":1797703000},"
                + "  {\"id\":555,\"name\":\"Water rune\",\"high\":null,\"low\":4,\"limit\":50000,\"lastTradeTime\":null}"
                + "]}";

        GeFlipApiClient client = new GeFlipApiClient(null, new Gson());
        Map<Integer, LiveItemPrice> map = client.parseLiveItemsResponse(json);

        assertEquals(2, map.size());
        assertEquals(Integer.valueOf(90), map.get(29458).getLiveBuyPrice());
        assertEquals(Integer.valueOf(125), map.get(29458).getLiveSellPrice());
        assertNull(map.get(555).getLiveSellPrice());
        assertEquals(Integer.valueOf(4), map.get(555).getLiveBuyPrice());
    }

    @Test
    public void testNormalizeBaseUrlAndLocalDetection()
    {
        assertEquals("http://localhost:3000", GeFlipApiClient.normalizeBaseUrl("http://localhost:3000/"));
        assertEquals("http://localhost:3000", GeFlipApiClient.normalizeBaseUrl("   "));
        assertEquals("http://localhost:3000", GeFlipApiClient.normalizeBaseUrl("ftp://invalid"));
        assertTrue(GeFlipApiClient.isLocalUrl("http://localhost:3000"));
        assertTrue(GeFlipApiClient.isLocalUrl("http://127.0.0.1:3000"));
        assertFalse(GeFlipApiClient.isLocalUrl("https://example.com"));
    }
}
