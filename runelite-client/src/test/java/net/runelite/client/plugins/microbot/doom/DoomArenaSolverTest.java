package net.runelite.client.plugins.microbot.doom;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DoomArenaSolverTest
{
    private static WorldPoint wp(int rx, int ry)
    {
        return WorldPoint.fromRegion(DoomArenaSolver.DOOM_ARENA_REGION_ID, rx, ry, 0);
    }

    @Test
    public void testRockblockMarkersMatchWikiRegionAndCounts()
    {
        assertEquals(37, DoomArenaSolver.ROCKBLOCK_MARKERS.size());
        int rockCount = 0;
        int labelOneCount = 0;
        int labelTwoCount = 0;
        int labelThreeCount = 0;
        for (DoomArenaSolver.RockblockMarker m : DoomArenaSolver.ROCKBLOCK_MARKERS)
        {
            assertTrue(DoomArenaSolver.isInDoomArenaRegion(m.getTemplatePoint()));
            if ("rock".equals(m.getLabel()))
            {
                rockCount++;
            }
            else if ("1".equals(m.getLabel()))
            {
                labelOneCount++;
            }
            else if ("2".equals(m.getLabel()))
            {
                labelTwoCount++;
            }
            else if ("3".equals(m.getLabel()) || "3t".equals(m.getLabel()))
            {
                labelThreeCount++;
            }
        }
        assertEquals(2, rockCount);
        assertEquals(2, labelOneCount);
        assertEquals(2, labelTwoCount);
        assertEquals(4, labelThreeCount);
    }

    @Test
    public void testFootprintMeleeRingAndHalberdDragRing()
    {
        WorldPoint bossSw = wp(29, 35); // 5x5 -> center (31, 37)
        assertEquals(wp(31, 37), DoomArenaSolver.getBossCenterTile(bossSw, 5));
        assertEquals(25, DoomArenaSolver.getFootprintTiles(bossSw, 5).size());

        Set<WorldPoint> meleeRing = DoomArenaSolver.getMeleeRingTiles(bossSw, 5);
        assertTrue(meleeRing.contains(wp(28, 34)));
        assertTrue(meleeRing.contains(wp(34, 40)));
        assertFalse(meleeRing.contains(wp(29, 35)));
        assertEquals(1, DoomArenaSolver.distanceToFootprint(wp(28, 37), bossSw, 5));

        Set<WorldPoint> halberdRing = DoomArenaSolver.getHalberdSafeDragRingTiles(bossSw, 5);
        // Inner edge distance from 5x5 (29..33) at 4 tiles away is 25 and 37
        assertTrue(halberdRing.contains(wp(25, 37)));
        assertTrue(halberdRing.contains(wp(37, 37)));
        assertEquals(4, DoomArenaSolver.distanceToFootprint(wp(25, 37), bossSw, 5));
    }

    @Test
    public void testEarthenShieldSafeTilesTakeTopPriority()
    {
        WorldPoint bossSw = wp(29, 35);
        WorldPoint player = wp(26, 37);
        Set<WorldPoint> shieldTiles = DoomArenaSolver.getEarthenShieldSafeTiles(wp(35, 35), 3);
        assertEquals(9, shieldTiles.size());
        assertTrue(shieldTiles.contains(wp(36, 36)));

        Set<WorldPoint> acid = Collections.singleton(wp(35, 35));
        DoomArenaSolver.SafeTileRecommendation rec = DoomArenaSolver.computeDynamicSafeTiles(
                player,
                bossSw,
                5,
                DoomPhase.SHOCKWAVE_ACTIVE,
                5,
                Collections.emptySet(),
                Collections.emptySet(),
                acid,
                Collections.emptySet(),
                shieldTiles,
                Collections.emptySet(),
                Collections.emptySet(),
                false
        );

        assertEquals("STAND IN EARTHEN SHIELD", rec.getGuidance());
        assertTrue(rec.isPlayerInDanger());
        assertFalse(rec.getSafeTiles().contains(wp(35, 35)));
        assertTrue(rec.getSafeTiles().contains(wp(36, 36)));
    }

    @Test
    public void testDelve8SecondRockThrowUsesFirstRockShadows()
    {
        WorldPoint bossSw = wp(29, 35);
        WorldPoint player = wp(26, 37);
        Set<WorldPoint> firstRock = new LinkedHashSet<>();
        firstRock.add(wp(25, 37));
        firstRock.add(wp(25, 38));

        Set<WorldPoint> secondRock = new LinkedHashSet<>();
        secondRock.add(wp(26, 37)); // player standing on 2nd rock shadow
        secondRock.add(wp(26, 38));

        DoomArenaSolver.SafeTileRecommendation rec = DoomArenaSolver.computeDynamicSafeTiles(
                player,
                bossSw,
                5,
                DoomPhase.STANDARD,
                8,
                secondRock,
                firstRock,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                true
        );

        assertEquals("STEP ON 1ST ROCK SHADOWS", rec.getGuidance());
        assertTrue(rec.isPlayerInDanger());
        assertTrue(rec.getSafeTiles().contains(wp(25, 37)));
    }

    @Test
    public void testCarTrampleLaneAndBoulderCoverForDelve6Plus()
    {
        WorldPoint bossSw = wp(29, 35); // center (31, 37)
        WorldPoint eye = wp(37, 37);
        Set<WorldPoint> lane = DoomArenaSolver.getCarTrampleLaneTiles(bossSw, 5, eye);
        assertTrue(lane.contains(wp(33, 37)));
        assertTrue(lane.contains(wp(36, 37)));

        // Solid rock north of boss at (31, 42) shields (31, 43..45) from center (31, 37)
        Set<WorldPoint> rocks = Collections.singleton(wp(31, 42));
        Set<WorldPoint> cover = DoomArenaSolver.getCarSlamBoulderCoverTiles(
                wp(31, 37),
                rocks,
                Collections.emptySet(),
                Collections.emptySet(),
                DoomArenaSolver.getFootprintTiles(bossSw, 5)
        );
        assertTrue(cover.contains(wp(31, 43)));
        assertTrue(cover.contains(wp(31, 44)));
        assertFalse(cover.contains(wp(31, 42)));

        DoomArenaSolver.SafeTileRecommendation rec = DoomArenaSolver.computeDynamicSafeTiles(
                wp(27, 37),
                bossSw,
                5,
                DoomPhase.BURROW_CAR,
                6,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                rocks,
                Collections.emptySet(),
                lane,
                Collections.emptySet(),
                false
        );
        assertEquals("HIDE BEHIND BOULDER", rec.getGuidance());
        assertTrue(rec.getSafeTiles().stream().anyMatch(cover::contains));
    }

    @Test
    public void testAcidBloodAndMeleeRingAvoidance()
    {
        WorldPoint bossSw = wp(29, 35);
        WorldPoint playerOnAcid = wp(26, 37);
        Set<WorldPoint> acid = Collections.singleton(playerOnAcid);

        DoomArenaSolver.SafeTileRecommendation rec = DoomArenaSolver.computeDynamicSafeTiles(
                playerOnAcid,
                bossSw,
                5,
                DoomPhase.STANDARD,
                4,
                Collections.emptySet(),
                Collections.emptySet(),
                acid,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                false
        );

        assertEquals("STEP OFF ACID", rec.getGuidance());
        assertTrue(rec.isPlayerInDanger());
        assertFalse(rec.getSafeTiles().isEmpty());
        assertFalse(rec.getSafeTiles().contains(playerOnAcid));
        for (WorldPoint safe : rec.getSafeTiles())
        {
            assertFalse(rec.getDangerTiles().contains(safe));
        }
    }

    @Test
    public void testSupportsDelve1AndDelve2To4TemplateRegionsAndMarkerProjection()
    {
        assertTrue(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(5269, 31, 37, 0)));
        assertTrue(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(13668, 31, 37, 0)));
        assertTrue(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(14180, 31, 37, 0)));
        assertFalse(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(5269, 31, 37, 1)));
        assertFalse(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(13668, 31, 37, 2)));
        assertFalse(DoomArenaSolver.isInDoomArenaRegion(WorldPoint.fromRegion(9999, 31, 37, 0)));

        for (int regionId : new int[]{5269, 13668})
        {
            WorldPoint bossSw = WorldPoint.fromRegion(regionId, 29, 35, 0);
            WorldPoint player = WorldPoint.fromRegion(regionId, 26, 37, 0);
            Set<WorldPoint> acid = Collections.singleton(player);
            DoomArenaSolver.SafeTileRecommendation rec = DoomArenaSolver.computeDynamicSafeTiles(
                    player, bossSw, 5, DoomPhase.STANDARD, regionId == 5269 ? 1 : 4,
                    Collections.emptySet(), Collections.emptySet(), acid,
                    Collections.emptySet(), Collections.emptySet(), Collections.emptySet(),
                    Collections.emptySet(), false
            );
            assertTrue("Expected safe tiles in region " + regionId, !rec.getSafeTiles().isEmpty());
            assertFalse(rec.getSafeTiles().contains(player));
        }

        DoomArenaSolver.RockblockMarker sample = DoomArenaSolver.ROCKBLOCK_MARKERS.get(0);
        WorldPoint projected13668 = DoomArenaSolver.resolveRockblockMarkerPoint(sample, 13668);
        assertEquals(13668, projected13668.getRegionID());
        assertEquals(sample.getTemplatePoint().getRegionX(), projected13668.getRegionX());
        assertEquals(sample.getTemplatePoint().getRegionY(), projected13668.getRegionY());

        WorldPoint projected5269 = DoomArenaSolver.resolveRockblockMarkerPoint(sample, 5269);
        assertEquals(5269, projected5269.getRegionID());
        assertEquals(sample.getTemplatePoint().getRegionX(), projected5269.getRegionX());
        assertEquals(sample.getTemplatePoint().getRegionY(), projected5269.getRegionY());

        assertEquals(sample.getTemplatePoint(), DoomArenaSolver.resolveRockblockMarkerPoint(sample, 9999));
    }
}
