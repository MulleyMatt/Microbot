package net.runelite.client.plugins.microbot.maggotking;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MaggotKingCombatAndArenaTest
{
    @Test
    public void testCombatTrackerStartsWithMissilesAndTransitionsPhases()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(1);

        assertEquals(MaggotKingCombatTracker.BossPhase.DISTANCE_OPENING, tracker.getPhase());
        assertEquals(MaggotKingCombatTracker.BossStance.DISTANCED, tracker.getStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, tracker.getOverheadDecision());

        tracker.onBossHealthRatio(100, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.DISTANCE_OPENING, tracker.getPhase());

        tracker.onBossHealthRatio(83, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.DISTANCE_LARVAE, tracker.getPhase());

        tracker.onBossHealthRatio(65, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.HYBRID_MELEE, tracker.getPhase());

        tracker.onBossHealthRatio(20, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.MELEE_ONLY, tracker.getPhase());
        assertEquals(MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP, tracker.getStance());

        tracker.onBossHealthRatio(19, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.MELEE_ONLY, tracker.getPhase());

        // healthRatio <= 0 is ignored (must not overwrite phase/hpPercent)
        tracker.onBossHealthRatio(0, 100);
        assertEquals(19, tracker.getHpPercent());
        assertEquals(MaggotKingCombatTracker.BossPhase.MELEE_ONLY, tracker.getPhase());
    }

    @Test
    public void testScreechPrayOffFourLarvaeBurstAndAlternatingSides()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(75, 100);
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getNextLarvaSide());

        // Screech > 20% HP -> PRAY_OFF + alternates larva side WEST -> EAST
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 10));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());
        assertTrue(tracker.isPrayOffActive(10));
        assertTrue(tracker.isPrayOffActive(14));
        assertFalse(tracker.isPrayOffActive(15));
        assertEquals(MaggotKingCombatTracker.LarvaSide.EAST, tracker.getNextLarvaSide());
        assertEquals(1, tracker.getScreechCount());

        // Dedup within 5 ticks: spotanim & sound ignored
        assertFalse(tracker.onBossSpotAnim(MaggotKingIds.SPOT_SCREECH_01, 12));
        assertFalse(tracker.onSoundEffect(MaggotKingIds.SFX_SCREECH_01, 14));
        assertEquals(1, tracker.getScreechCount());

        // Clear spotanim aura latch so game tick restores prayer
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(15);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getOverheadDecision());

        // Second screech after >= 5 ticks alternates EAST -> WEST
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 16));
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getNextLarvaSide());
        assertEquals(2, tracker.getScreechCount());

        // Same (animId, tick) ignored
        assertFalse(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 16));
        assertEquals(2, tracker.getScreechCount());

        // Drop to <= 20% HP -> NO Pray-OFF, first screech sets fourLarvaeBurstPending once
        tracker.onBossHealthRatio(20, 100);
        assertFalse(tracker.isPrayOffActive(25));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        assertFalse(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 25));
        assertTrue(tracker.isFourLarvaeBurstPending());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
        tracker.consumeFourLarvaeBurstAlert();
        assertFalse(tracker.isFourLarvaeBurstPending());

        // Subsequent screech <= 20% HP does NOT re-trigger fourLarvaeBurstPending
        assertFalse(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 35));
        assertFalse(tracker.isFourLarvaeBurstPending());
    }

    @Test
    public void testRedundantMagicSoundLarvaeTrackingRolesAndCorpseRespawn()
    {
        assertEquals(11821, MaggotKingIds.SFX_MAGIC_02);

        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);

        // Redundant Magic sound effect 11821 sets PROTECT_MAGIC
        assertFalse(tracker.onSoundEffect(11821, 5));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getOverheadDecision());

        // Role resolution: DISTANCE -> MELEE_CRUSH -> MELEE_PUNISH -> LARVAE_BOW
        assertEquals(MaggotKingCombatTracker.CombatRole.DISTANCE, tracker.resolveTargetCombatRole(5, true));

        tracker.onHeadClickboxPresence(true, 6);
        assertEquals(MaggotKingCombatTracker.CombatRole.MELEE_PUNISH, tracker.resolveTargetCombatRole(6, true));
        assertEquals(MaggotKingCombatTracker.CombatRole.MELEE_CRUSH, tracker.resolveTargetCombatRole(6, false));

        tracker.onHeadClickboxPresence(false, 7);
        tracker.onLarvaSpawned(10, MaggotKingIds.ANIM_LARVA_FLY);
        assertTrue(tracker.hasAirborneLarva());
        assertEquals(1, tracker.getActiveLarvaCount());
        assertEquals(MaggotKingCombatTracker.CombatRole.LARVAE_BOW, tracker.resolveTargetCombatRole(7, true));

        // Once larva lands (non-fly anim), still tracked as active but no longer airborne
        tracker.onLarvaAnimation(10, -1);
        assertFalse(tracker.hasAirborneLarva());
        assertEquals(1, tracker.getActiveLarvaCount());
        assertEquals(MaggotKingCombatTracker.CombatRole.MELEE_CRUSH, tracker.resolveTargetCombatRole(7, true));

        tracker.onLarvaDespawned(10);
        assertEquals(0, tracker.getActiveLarvaCount());

        // Corpse respawn 9-tick countdown
        tracker.onCorpseSpawned();
        assertEquals(MaggotKingCombatTracker.BossPhase.CORPSE, tracker.getPhase());
        assertEquals(-1, tracker.getTicksUntilRespawn(20));

        tracker.onCorpseInteracted(20);
        assertEquals(9, tracker.getTicksUntilRespawn(20));
        assertEquals(4, tracker.getTicksUntilRespawn(25));
        assertEquals(0, tracker.getTicksUntilRespawn(35));
    }

    @Test
    public void testArenaSolverMeleeSlamLockedSouthEvenWhenPlayerFarEastOrWest()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0); // 5x5 -> x:100..104, y:100..104

        for (WorldPoint playerPos : Arrays.asList(
                new WorldPoint(102, 98, 0),  // directly South
                new WorldPoint(108, 99, 0),  // far East (|dx| > |dy|)
                new WorldPoint(95, 99, 0),   // far West (|dx| > |dy|)
                new WorldPoint(102, 106, 0)  // North edge
        ))
        {
            MaggotKingArenaSolver.MeleeSlamZones zones =
                    MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, playerPos);
            assertEquals("Slam zone must stay 3x4 for " + playerPos, 12, zones.getSlamDangerTiles().size());
            assertTrue("Missing near-south center tile for " + playerPos,
                    zones.getSlamDangerTiles().contains(new WorldPoint(101, 99, 0)));
            assertTrue("Missing far-south center tile for " + playerPos,
                    zones.getSlamDangerTiles().contains(new WorldPoint(103, 96, 0)));
            assertEquals("Outer safe columns must be 4 tiles for " + playerPos, 4, zones.getOuterSafeTiles().size());
            assertTrue(zones.getOuterSafeTiles().contains(new WorldPoint(100, 99, 0)));
            assertTrue(zones.getOuterSafeTiles().contains(new WorldPoint(104, 98, 0)));
            for (WorldPoint tile : zones.getSlamDangerTiles())
            {
                assertTrue("Slam tile must stay south of boss: " + tile, tile.getY() < bossSw.getY());
            }
        }
    }

    @Test
    public void testCarrionSmallVsBigCenterTicksWalkableAndStickyImmunity()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0);
        WorldPoint bigCenter = new WorldPoint(102, 97, 0);
        WorldPoint bigLater = new WorldPoint(102, 97, 0);
        WorldPoint smallTile = new WorldPoint(108, 98, 0);

        MaggotKingArenaSolver.CarrionZones zones = MaggotKingArenaSolver.computeCarrionZones(Arrays.asList(
                new MaggotKingArenaSolver.CarrionHazard(bigCenter, 3, true),
                new MaggotKingArenaSolver.CarrionHazard(bigLater, 1, true),
                new MaggotKingArenaSolver.CarrionHazard(smallTile, 2, false)
        ));
        assertEquals(1, zones.getCenterTiles().size());
        assertTrue(zones.getCenterTiles().contains(bigCenter));
        assertFalse("Small projectile must never become a -25 center", zones.getCenterTiles().contains(smallTile));
        // 8 splatters around bigCenter + 1 tile for smallTile (no second 3x3 ring!)
        assertEquals(9, zones.getSplatterTiles().size());
        assertTrue(zones.getSplatterTiles().contains(smallTile));
        assertFalse(zones.getSplatterTiles().contains(new WorldPoint(109, 98, 0)));

        Map<WorldPoint, Integer> centerTicks = MaggotKingArenaSolver.computeCenterRemainingTicks(Arrays.asList(
                new MaggotKingArenaSolver.CarrionHazard(bigCenter, 3, true),
                new MaggotKingArenaSolver.CarrionHazard(bigLater, 1, true),
                new MaggotKingArenaSolver.CarrionHazard(smallTile, 1, false)
        ));
        assertEquals(1, centerTicks.size());
        assertEquals(Integer.valueOf(1), centerTicks.get(bigCenter));

        // Sticky bile ignored when stickyImmune == true
        WorldPoint stickyTile = new WorldPoint(101, 98, 0);
        MaggotKingArenaSolver.ArenaSnapshot stickyImmuneSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, stickyTile, false,
                Collections.emptyList(), Collections.emptySet(), Collections.singleton(stickyTile),
                Collections.emptySet(), false, true, null
        );
        assertFalse(MaggotKingArenaSolver.isPlayerInImmediateDanger(stickyImmuneSnap));
        assertNull(MaggotKingArenaSolver.findBestSafeTile(stickyImmuneSnap));

        // Walkable tiles filter prevents picking unwalkable cliff/wall candidates
        WorldPoint onlyWalkable = new WorldPoint(104, 99, 0);
        Set<WorldPoint> walkable = new HashSet<>(Arrays.asList(new WorldPoint(101, 99, 0), onlyWalkable));
        MaggotKingArenaSolver.ArenaSnapshot walkableSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(101, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable
        );
        WorldPoint escape = MaggotKingArenaSolver.findBestSafeTile(walkableSnap);
        assertEquals(onlyWalkable, escape);
    }

    @Test
    public void testMeleeSlamWindUpCountdownVsIdleMeleeStance()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(50, 100);

        assertFalse(tracker.isMeleeSlamWindingUp(10));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(10));

        tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 10);
        assertTrue(tracker.isMeleeSlamThreatActive(10));
        assertTrue(tracker.isMeleeSlamWindingUp(10));
        assertEquals(4, tracker.getMeleeSlamTicksRemaining(10));
        assertEquals(1, tracker.getMeleeSlamTicksRemaining(13));

        // After wind-up expires, threat stays active while walked up, but wind-up countdown clears
        assertTrue(tracker.isMeleeSlamThreatActive(14));
        assertFalse(tracker.isMeleeSlamWindingUp(14));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(14));
    }

    @Test
    public void testArenaSolverCarrionBileImmunityAndSafeTileSelection()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0);
        WorldPoint carrionCenter = new WorldPoint(102, 98, 0);
        MaggotKingArenaSolver.CarrionHazard hazard =
                new MaggotKingArenaSolver.CarrionHazard(carrionCenter, 3, true);

        MaggotKingArenaSolver.CarrionZones carrion =
                MaggotKingArenaSolver.computeCarrionZones(Collections.singletonList(hazard));
        assertEquals(1, carrion.getCenterTiles().size());
        assertTrue(carrion.getCenterTiles().contains(carrionCenter));
        assertEquals(8, carrion.getSplatterTiles().size());
        assertFalse(carrion.getSplatterTiles().contains(carrionCenter));

        // 2+ tile buffer from carrion center is safe
        WorldPoint twoTilesAway = new WorldPoint(102, 96, 0);
        MaggotKingArenaSolver.ArenaSnapshot safeSnapshot = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, twoTilesAway, false,
                Collections.singletonList(hazard),
                Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), false
        );
        assertFalse(MaggotKingArenaSolver.isPlayerInImmediateDanger(safeSnapshot));
        assertNull(MaggotKingArenaSolver.findBestSafeTile(safeSnapshot));

        // Standing on carrion center -> findBestSafeTile returns tile outside boss footprint & on south side
        MaggotKingArenaSolver.ArenaSnapshot carrionSnapshot = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, carrionCenter, false,
                Collections.singletonList(hazard),
                Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), false
        );
        assertTrue(MaggotKingArenaSolver.isPlayerInImmediateDanger(carrionSnapshot));
        WorldPoint escape = MaggotKingArenaSolver.findBestSafeTile(carrionSnapshot);
        assertNotNull(escape);
        assertTrue("Safe tile must stay on south side of boss", escape.getY() < bossSw.getY());
        assertFalse(carrion.getCenterTiles().contains(escape));
        assertFalse(carrion.getSplatterTiles().contains(escape));

        // Sticky bile is always avoided even when poisonImmune is true
        WorldPoint stickyTile = new WorldPoint(101, 98, 0);
        Set<WorldPoint> sticky = Collections.singleton(stickyTile);
        MaggotKingArenaSolver.ArenaSnapshot stickySnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, stickyTile, false,
                Collections.emptyList(), Collections.emptySet(), sticky, Collections.emptySet(), true
        );
        assertTrue(MaggotKingArenaSolver.isPlayerInImmediateDanger(stickySnap));
        assertNotNull(MaggotKingArenaSolver.findBestSafeTile(stickySnap));

        // Poisonous bile is dangerous when NOT poisonImmune, ignored when poisonImmune == true
        WorldPoint poisonTile = new WorldPoint(103, 98, 0);
        Set<WorldPoint> poison = Collections.singleton(poisonTile);
        MaggotKingArenaSolver.ArenaSnapshot poisonVuln = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, poisonTile, false,
                Collections.emptyList(), poison, Collections.emptySet(), Collections.emptySet(), false
        );
        assertTrue(MaggotKingArenaSolver.isPlayerInImmediateDanger(poisonVuln));
        assertNotNull(MaggotKingArenaSolver.findBestSafeTile(poisonVuln));

        MaggotKingArenaSolver.ArenaSnapshot poisonSafe = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, poisonTile, false,
                Collections.emptyList(), poison, Collections.emptySet(), Collections.emptySet(), true
        );
        assertFalse(MaggotKingArenaSolver.isPlayerInImmediateDanger(poisonSafe));
        assertNull(MaggotKingArenaSolver.findBestSafeTile(poisonSafe));

        // Melee slam prefers outer safe column on player's side (distance 1)
        MaggotKingArenaSolver.MeleeSlamZones southSlam =
                MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, new WorldPoint(101, 99, 0));
        MaggotKingArenaSolver.ArenaSnapshot slamSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(101, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), false
        );
        WorldPoint slamEscape = MaggotKingArenaSolver.findBestSafeTile(slamSnap);
        assertNotNull(slamEscape);
        assertTrue("Expected escape in outer safe column, got " + slamEscape,
                southSlam.getOuterSafeTiles().contains(slamEscape));
        assertEquals(100, slamEscape.getX());
        assertEquals(1, Math.max(Math.abs(slamEscape.getX() - 101), Math.abs(slamEscape.getY() - 99)));
    }
}
