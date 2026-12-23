package net.runelite.client.plugins.microbot.maggotking;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Collections;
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
    public void testArenaSolverMeleeSlamAllFourOrientations()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0); // 5x5 -> x:100..104, y:100..104

        // South player
        MaggotKingArenaSolver.MeleeSlamZones south =
                MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, new WorldPoint(102, 98, 0));
        assertEquals(12, south.getSlamDangerTiles().size());
        assertTrue(south.getSlamDangerTiles().contains(new WorldPoint(101, 99, 0)));
        assertTrue(south.getSlamDangerTiles().contains(new WorldPoint(103, 96, 0)));
        assertTrue(south.getOuterSafeTiles().contains(new WorldPoint(100, 99, 0)));
        assertTrue(south.getOuterSafeTiles().contains(new WorldPoint(104, 98, 0)));

        // North player
        MaggotKingArenaSolver.MeleeSlamZones north =
                MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, new WorldPoint(102, 106, 0));
        assertEquals(12, north.getSlamDangerTiles().size());
        assertTrue(north.getSlamDangerTiles().contains(new WorldPoint(101, 105, 0)));
        assertTrue(north.getSlamDangerTiles().contains(new WorldPoint(103, 108, 0)));
        assertTrue(north.getOuterSafeTiles().contains(new WorldPoint(100, 105, 0)));
        assertTrue(north.getOuterSafeTiles().contains(new WorldPoint(104, 106, 0)));

        // East player
        MaggotKingArenaSolver.MeleeSlamZones east =
                MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, new WorldPoint(106, 102, 0));
        assertEquals(12, east.getSlamDangerTiles().size());
        assertTrue(east.getSlamDangerTiles().contains(new WorldPoint(105, 101, 0)));
        assertTrue(east.getSlamDangerTiles().contains(new WorldPoint(108, 103, 0)));
        assertTrue(east.getOuterSafeTiles().contains(new WorldPoint(105, 100, 0)));
        assertTrue(east.getOuterSafeTiles().contains(new WorldPoint(106, 104, 0)));

        // West player
        MaggotKingArenaSolver.MeleeSlamZones west =
                MaggotKingArenaSolver.computeMeleeSlamZones(bossSw, 5, new WorldPoint(98, 102, 0));
        assertEquals(12, west.getSlamDangerTiles().size());
        assertTrue(west.getSlamDangerTiles().contains(new WorldPoint(99, 101, 0)));
        assertTrue(west.getSlamDangerTiles().contains(new WorldPoint(96, 103, 0)));
        assertTrue(west.getOuterSafeTiles().contains(new WorldPoint(99, 100, 0)));
        assertTrue(west.getOuterSafeTiles().contains(new WorldPoint(98, 104, 0)));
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
