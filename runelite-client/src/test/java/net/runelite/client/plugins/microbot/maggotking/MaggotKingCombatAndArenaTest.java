package net.runelite.client.plugins.microbot.maggotking;

import net.runelite.api.CollisionDataFlag;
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

        // Drop to <= 20% HP -> screech STILL triggers PRAY_OFF (Run #3 lethal 11+18 dmg + prayer drain)
        // AND first screech sets fourLarvaeBurstPending once
        tracker.onBossHealthRatio(20, 100);
        assertFalse(tracker.isPrayOffActive(25));

        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 25));
        assertTrue(tracker.isFourLarvaeBurstPending());
        assertTrue(tracker.isPrayOffActive(25));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());
        tracker.consumeFourLarvaeBurstAlert();
        assertFalse(tracker.isFourLarvaeBurstPending());

        // After screech expires in MELEE_ONLY, overhead restores to PROTECT_MELEE
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(30);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        // Subsequent screech <= 20% HP triggers PRAY_OFF again and does NOT re-trigger fourLarvaeBurstPending
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 35));
        assertFalse(tracker.isFourLarvaeBurstPending());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());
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
        assertFalse(tracker.isMeleePunishWindowActive(10));

        tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 10);
        assertTrue(tracker.isMeleeSlamThreatActive(10));
        assertTrue(tracker.isMeleeSlamWindingUp(10));
        assertEquals(1, tracker.getMeleeSlamTicksRemaining(10));
        assertTrue(tracker.isMeleeSlamWindingUp(11));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(11));
        assertFalse(tracker.isMeleeSlamWindingUp(12));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(12));

        // Punish window waits for head-extend impact tick (T+2..T+3), not dodge wind-up (T+0..T+1)
        assertFalse(tracker.isMeleePunishWindowActive(10));
        assertFalse(tracker.isMeleePunishWindowActive(11));
        assertTrue(tracker.isMeleePunishWindowActive(12));
        assertTrue(tracker.isMeleePunishWindowActive(13));

        // After wind-up expires, threat stays active while walked up, but wind-up countdown clears
        assertTrue(tracker.isMeleeSlamThreatActive(13));
        assertFalse(tracker.isMeleeSlamWindingUp(13));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(13));
        assertFalse(tracker.isMeleePunishWindowActive(14));
    }

    @Test
    public void testBossYPositionDetectsStanceTransitionsDuringScreech()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(55, 100);
        tracker.onBossPosition(15655, 0);
        assertEquals(15655, tracker.getBossDistancedY());
        assertEquals(MaggotKingCombatTracker.BossStance.DISTANCED, tracker.getStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, tracker.getLastDistancedOverhead());

        // Screech at tick 10 masks walk-forward animation while boss Y drops 15655 -> 15654 -> 15653
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 10));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());
        tracker.onBossPosition(15654, 13);
        assertEquals(MaggotKingCombatTracker.BossStance.DISTANCED, tracker.getStance());
        tracker.onBossPosition(15653, 14);
        assertEquals(MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP, tracker.getStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());

        // After screech expires, overhead restores directly to PROTECT_MELEE
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(16);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        // Reverse transition: Screech at tick 25 masks walk-back while Y rises 15653 -> 15654 -> 15655
        tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 20);
        assertTrue(tracker.isMeleeSlamWindingUp(20));
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 25));
        tracker.onBossPosition(15654, 28);
        assertEquals(MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP, tracker.getStance());
        tracker.onBossPosition(15655, 29);
        assertEquals(MaggotKingCombatTracker.BossStance.DISTANCED, tracker.getStance());
        assertFalse(tracker.isMeleeSlamWindingUp(29));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());

        // After screech expires, strict RANGED <-> MAGIC alternation pre-prays PROTECT_MAGIC
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(31);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getOverheadDecision());

        // In MELEE_ONLY (<=20% HP), Y returning to distancedY must not leave MELEE_WALKED_UP
        tracker.onBossHealthRatio(18, 100);
        tracker.onBossPosition(15655, 35);
        assertEquals(MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP, tracker.getStance());

        // Corpse spawn resets bossDistancedY so a subsequent instance cannot inherit stale Y
        tracker.onCorpseSpawned();
        assertEquals(Integer.MIN_VALUE, tracker.getBossDistancedY());
    }

    @Test
    public void testMagicBileProjectile3445UpdatesOverheadInDistancedAndIgnoredInMelee()
    {
        assertEquals(3445, MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE);
        assertTrue(MaggotKingIds.KNOWN_PROJECTILE_IDS.contains(3445));

        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(50, 100);

        // Non-targeted splash droplet must not change overhead
        tracker.onProjectile(3445, false, 5);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, tracker.getOverheadDecision());

        // Targeted Magic bile projectile in DISTANCED sets PROTECT_MAGIC
        tracker.onProjectile(3445, true, 6);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getOverheadDecision());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getLastDistancedOverhead());
        assertEquals(6, tracker.getLastBileSpitTick());

        // Ignored while in MELEE_WALKED_UP
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_FORWARD_MELEE, 10);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
        tracker.onProjectile(3445, true, 12);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
    }

    @Test
    public void testMeleeStanceGuardsAgainstMidSlamBileProjectilesAndRangedSounds()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(50, 100);

        // Last distanced attack was Ranged
        tracker.onBossAnimation(MaggotKingIds.ANIM_RANGED_ATTACK, 2);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, tracker.getLastDistancedOverhead());

        // Boss walks up for melee slam
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_FORWARD_MELEE, 6);
        assertTrue(tracker.isInMeleeStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        // Mid-slam bile projectiles and ranged/magic sounds must NOT overwrite PROTECT_MELEE
        tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 8);
        tracker.onProjectile(MaggotKingIds.SPOT_POISON_PROJECTILE, false, 9);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
        tracker.onProjectile(MaggotKingIds.SPOT_POISON_PROJECTILE, true, 9);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
        tracker.onSoundEffect(MaggotKingIds.SFX_RANGED_01, 9);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());
        tracker.onSoundEffect(MaggotKingIds.SFX_MAGIC_02, 9);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        // Walking back out of melee immediately pre-prays the alternating distanced style (MAGIC after RANGED)
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_BACKWARD_MELEE, 15);
        assertFalse(tracker.isInMeleeStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC, tracker.getOverheadDecision());

        // Reverse alternation: after MAGIC distanced phase -> melee -> walk back pre-prays MISSILES
        tracker.onBossAnimation(MaggotKingIds.ANIM_MAGIC_ATTACK, 18);
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_FORWARD_MELEE, 22);
        tracker.onBossHealthRatio(18, 100);
        tracker.onProjectile(MaggotKingIds.SPOT_POISON_PROJECTILE, true, 23);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, tracker.getOverheadDecision());

        tracker.onBossHealthRatio(50, 100);
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_BACKWARD_MELEE, 30);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, tracker.getOverheadDecision());
    }

    @Test
    public void testMeleeSafeTilePrefersDepthOneStraightAdjacentAndCloserEastSide()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0); // 5x5 -> x:100..104, y:100..104

        // Player on west center depth 1 -> straight West depth 1 (100, 99), NOT SW diagonal (100, 98)
        MaggotKingArenaSolver.ArenaSnapshot westSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(101, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, null, null, null, 0, null
        );
        MaggotKingArenaSolver.SafeTileRecommendation westRec = MaggotKingArenaSolver.recommendTile(westSnap, true);
        assertNotNull(westRec);
        assertTrue(westRec.isClean());
        assertEquals(MaggotKingArenaSolver.RecommendationReason.MELEE_SAFE, westRec.getReason());
        assertEquals(new WorldPoint(100, 99, 0), westRec.getTargetTile());

        // Player on east center depth 1 -> closer East depth 1 (104, 99), NOT West
        MaggotKingArenaSolver.ArenaSnapshot eastSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(103, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, null, null, null, 0, null
        );
        MaggotKingArenaSolver.SafeTileRecommendation eastRec = MaggotKingArenaSolver.recommendTile(eastSnap, true);
        assertNotNull(eastRec);
        assertTrue(eastRec.isClean());
        assertEquals(new WorldPoint(104, 99, 0), eastRec.getTargetTile());

        // When all nearby walkable candidates are hazardous, clean == false (amber fallback)
        WorldPoint p = new WorldPoint(101, 99, 0);
        WorldPoint onlyFallback = new WorldPoint(100, 99, 0);
        Set<WorldPoint> sticky = new HashSet<>(Arrays.asList(p, onlyFallback));
        Set<WorldPoint> walkable = new HashSet<>(Arrays.asList(p, onlyFallback));
        MaggotKingArenaSolver.ArenaSnapshot fallbackSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, p, true,
                Collections.emptyList(), Collections.emptySet(), sticky,
                Collections.emptySet(), false, false, walkable, null, null, 0, null
        );
        MaggotKingArenaSolver.SafeTileRecommendation fallbackRec = MaggotKingArenaSolver.recommendTile(fallbackSnap, true);
        assertNotNull(fallbackRec);
        assertFalse(fallbackRec.isClean());
        assertEquals(onlyFallback, fallbackRec.getTargetTile());
    }

    @Test
    public void testBileGroupingSingleTileAvoidsThreeByThreeSplashAndHugsBackWall()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0);
        Set<WorldPoint> walkable = new HashSet<>();
        for (int x = 98; x <= 108; x++)
        {
            for (int y = 96; y <= 99; y++)
            {
                walkable.add(new WorldPoint(x, y, 0));
            }
        }

        // Standing in front melee lane (depth 1-2) while DISTANCED recommends back row (depth >= 3)
        MaggotKingArenaSolver.ArenaSnapshot frontLaneSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(102, 99, 0), false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable, null, null, 1, null
        );
        MaggotKingArenaSolver.SafeTileRecommendation baitRec = MaggotKingArenaSolver.recommendTile(frontLaneSnap, true);
        assertNotNull(baitRec);
        assertTrue(baitRec.isClean());
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_BAIT_POSITION, baitRec.getReason());
        assertTrue("Expected back row depth >= 3, got " + baitRec.getTargetTile(),
                bossSw.getY() - baitRec.getTargetTile().getY() >= 3);

        // Disabled bile grouping returns null when not in immediate danger
        assertNull(MaggotKingArenaSolver.recommendTile(frontLaneSnap, false));

        // Fresh spit origin at (102, 96) with sweepDir = +1 (East) picks clean tile (104, 96)
        // at Chebyshev distance 2 along the South wall (outside 3x3 splash)
        WorldPoint origin = new WorldPoint(102, 96, 0);
        MaggotKingArenaSolver.ArenaSnapshot dodgeSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, origin, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable, Collections.emptySet(), origin, 1, null
        );
        MaggotKingArenaSolver.SafeTileRecommendation dodgeRec = MaggotKingArenaSolver.recommendTile(dodgeSnap, true);
        assertNotNull(dodgeRec);
        assertTrue(dodgeRec.isClean());
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_DODGE, dodgeRec.getReason());
        assertEquals(new WorldPoint(104, 96, 0), dodgeRec.getTargetTile());

        // Reaching East rock edge reverses sweep direction (+1 -> -1)
        assertEquals(-1, MaggotKingArenaSolver.updateBaitSweepDirection(
                1, new WorldPoint(107, 96, 0), bossSw, walkable));
        assertEquals(1, MaggotKingArenaSolver.updateBaitSweepDirection(
                -1, new WorldPoint(99, 96, 0), bossSw, walkable));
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

    @Test
    public void testReachableTilesBfsBlocksDirectionalWallsLedgesAndDiagonalCorners()
    {
        // Scene grid: walkable arena floor is x=4..14, y=7..10 (4 rows)
        // North bone wall at y=10 (BLOCK_MOVEMENT_NORTH), South trees at y=7 (BLOCK_MOVEMENT_SOUTH),
        // West edge at x=4 (BLOCK_MOVEMENT_WEST), East edge at x=14 (BLOCK_MOVEMENT_EAST).
        // Tiles outside those walls intentionally have flag == 0 to mimic ledge/tree tiles.
        int[][] flags = new int[20][20];
        for (int x = 4; x <= 14; x++)
        {
            flags[x][10] |= CollisionDataFlag.BLOCK_MOVEMENT_NORTH;
            flags[x][7] |= CollisionDataFlag.BLOCK_MOVEMENT_SOUTH;
        }
        for (int y = 7; y <= 10; y++)
        {
            flags[4][y] |= CollisionDataFlag.BLOCK_MOVEMENT_WEST;
            flags[14][y] |= CollisionDataFlag.BLOCK_MOVEMENT_EAST;
        }
        // Add an interior diagonal corner blocker at (10, 9) -> NE corner blocked
        flags[10][9] |= CollisionDataFlag.BLOCK_MOVEMENT_NORTH_EAST;
        // Completely isolate (11, 10) from orthogonal routes too (east of (10,10) blocked, north of (11,9) blocked)
        flags[10][10] |= CollisionDataFlag.BLOCK_MOVEMENT_EAST;
        flags[11][9] |= CollisionDataFlag.BLOCK_MOVEMENT_NORTH;

        WorldPoint start = new WorldPoint(12830, 7587, 0); // maps to scene (10, 9)
        Set<WorldPoint> reachable = MaggotKingArenaSolver.computeReachableTiles(flags, 10, 9, start, 8);

        assertTrue(reachable.contains(start));
        // Interior 4-row floor tiles within radius 8 are reachable
        assertTrue(reachable.contains(new WorldPoint(12824, 7585, 0))); // scene (4, 7)
        assertTrue(reachable.contains(new WorldPoint(12834, 7588, 0))); // scene (14, 10)
        // Tiles on northern ledge (flag == 0!) and south trees (flag == 0!) must be excluded
        assertFalse("Ledge north of bone wall must be unreachable", reachable.contains(new WorldPoint(12830, 7589, 0)));
        assertFalse("Far ledge must be unreachable", reachable.contains(new WorldPoint(12830, 7590, 0)));
        assertFalse("South forest edge must be unreachable", reachable.contains(new WorldPoint(12830, 7584, 0)));
        assertFalse("West outside wall must be unreachable", reachable.contains(new WorldPoint(12823, 7587, 0)));
        assertFalse("East outside wall must be unreachable", reachable.contains(new WorldPoint(12835, 7587, 0)));
        // Blocked NE diagonal tile (11, 10) might be reached from (12, 10) unless walled off; verify direct corner logic
        flags[11][10] |= CollisionDataFlag.BLOCK_MOVEMENT_EAST;
        Set<WorldPoint> tightReachable = MaggotKingArenaSolver.computeReachableTiles(flags, 10, 9, start, 1);
        assertFalse("Blocked NE diagonal corner must be excluded at radius 1",
                tightReachable.contains(new WorldPoint(12831, 7588, 0)));
    }

    @Test
    public void testBossDistancedYClampsArenaFloorBandAndFixesBackRowDepth()
    {
        WorldPoint bossSw = new WorldPoint(12829, 7591, 0);
        int bossDistancedY = 7591;
        // Include bogus ledge tiles (7589, 7590) and south forest (7584) in walkable
        Set<WorldPoint> walkable = new HashSet<>();
        for (int x = 12824; x <= 12838; x++)
        {
            for (int y = 7584; y <= 7590; y++)
            {
                walkable.add(new WorldPoint(x, y, 0));
            }
        }

        // Front row (7588) while DISTANCED must trigger BILE_BAIT_POSITION to back row (7585..7586),
        // and must NEVER pick 7589, 7590, or 7584
        WorldPoint frontPlayer = new WorldPoint(12831, 7588, 0);
        MaggotKingArenaSolver.ArenaSnapshot frontSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, frontPlayer, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 1, null, bossDistancedY, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation baitRec = MaggotKingArenaSolver.recommendTile(frontSnap, true);
        assertNotNull(baitRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_BAIT_POSITION, baitRec.getReason());
        assertTrue("Expected back row Y in 7585..7586, got " + baitRec.getTargetTile(),
                baitRec.getTargetTile().getY() >= 7585 && baitRec.getTargetTile().getY() <= 7586);

        // Emergency carrion dodge at front row must NEVER step north onto ledge (7589..7590) or south to 7584
        MaggotKingArenaSolver.CarrionHazard bigFront = new MaggotKingArenaSolver.CarrionHazard(frontPlayer, 2, true);
        MaggotKingArenaSolver.ArenaSnapshot emergencySnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, frontPlayer, false,
                Collections.singletonList(bigFront), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.WEST, bossDistancedY, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation emergencyRec = MaggotKingArenaSolver.recommendTile(emergencySnap, true);
        assertNotNull(emergencyRec);
        assertTrue("Emergency tile Y must stay inside 7585..7588, got " + emergencyRec.getTargetTile(),
                emergencyRec.getTargetTile().getY() >= 7585 && emergencyRec.getTargetTile().getY() <= 7588);

        // Back row (7585) with no bile/larva pressure must NOT ask player to move south to 7584
        WorldPoint backPlayer = new WorldPoint(12831, 7585, 0);
        MaggotKingArenaSolver.ArenaSnapshot backSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, backPlayer, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 1, null, bossDistancedY, Collections.emptySet()
        );
        assertNull(MaggotKingArenaSolver.recommendTile(backSnap, true));
    }

    @Test
    public void testPreferredLarvaSideHoldsSpawningSideDuringScreechAndResetsAfter()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(75, 100);
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getNextLarvaSide());
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getPreferredLarvaSide(1));

        // Screech at tick 10 spawns WEST larva and flips HUD nextLarvaSide to EAST immediately,
        // while getPreferredLarvaSide must HOLD WEST during the screech/spawning window.
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 10));
        assertEquals(MaggotKingCombatTracker.LarvaSide.EAST, tracker.getNextLarvaSide());
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getPreferredLarvaSide(10));
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getPreferredLarvaSide(15));

        // Active airborne larva extends hold even past tick 18
        tracker.onLarvaSpawned(99, MaggotKingIds.ANIM_LARVA_FLY);
        assertEquals(MaggotKingCombatTracker.LarvaSide.WEST, tracker.getPreferredLarvaSide(22));

        // Once larva despawns after tick 18, preferred side advances to EAST
        tracker.onLarvaDespawned(99);
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(23);
        assertEquals(MaggotKingCombatTracker.LarvaSide.EAST, tracker.getPreferredLarvaSide(23));

        // At <= 20% HP (MELEE_ONLY), 4-larvae phase spawns both sides -> preferred side is null
        tracker.onBossHealthRatio(20, 100);
        assertNull(tracker.getPreferredLarvaSide(25));
    }

    @Test
    public void testSafeTileRecommendationsPrioritizeSpawningAndAirborneLarvaSide()
    {
        WorldPoint bossSw = new WorldPoint(100, 100, 0); // 5x5 -> x:100..104, centerX=102
        Set<WorldPoint> walkable = new HashSet<>();
        for (int x = 94; x <= 112; x++)
        {
            for (int y = 96; y <= 99; y++)
            {
                walkable.add(new WorldPoint(x, y, 0));
            }
        }

        // 1. Center melee slam (102, 99): symmetric distance -> picks WEST when preferredSide=WEST, EAST when EAST
        MaggotKingArenaSolver.ArenaSnapshot centerWest = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(102, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.WEST,
                102, Collections.emptySet()
        );
        assertEquals(new WorldPoint(100, 99, 0), MaggotKingArenaSolver.recommendTile(centerWest, true).getTargetTile());

        MaggotKingArenaSolver.ArenaSnapshot centerEast = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(102, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.EAST,
                102, Collections.emptySet()
        );
        assertEquals(new WorldPoint(104, 99, 0), MaggotKingArenaSolver.recommendTile(centerEast, true).getTargetTile());

        // 2. Off-center melee slam (103, 99): safety wins — closer 1-tile East (104, 99) beats 3-tile West (100, 99)
        MaggotKingArenaSolver.ArenaSnapshot offCenter = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(103, 99, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.WEST,
                102, Collections.emptySet()
        );
        assertEquals(new WorldPoint(104, 99, 0), MaggotKingArenaSolver.recommendTile(offCenter, true).getTargetTile());

        // 3. Bile dodge on back row (102, 96) with preferredSide=WEST picks West side even when sweepDir=+1
        WorldPoint origin = new WorldPoint(102, 96, 0);
        int westDir = MaggotKingArenaSolver.updateBaitSweepDirection(
                1, origin, bossSw, walkable, 102, MaggotKingCombatTracker.LarvaSide.WEST);
        assertEquals(-1, westDir);
        MaggotKingArenaSolver.ArenaSnapshot bileWest = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, origin, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), origin, westDir, MaggotKingCombatTracker.LarvaSide.WEST,
                102, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation bileWestRec = MaggotKingArenaSolver.recommendTile(bileWest, true);
        assertNotNull(bileWestRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_DODGE, bileWestRec.getReason());
        assertTrue("Expected bile dodge to move WEST toward larva, got " + bileWestRec.getTargetTile(),
                bileWestRec.getTargetTile().getX() < origin.getX());

        // 4. Far airborne larva (> 7 tiles away horizontally) on back row triggers repositioning toward larva
        WorldPoint farPlayer = new WorldPoint(109, 96, 0);
        WorldPoint westAirborne = new WorldPoint(97, 100, 0); // dx = 12 > 7
        MaggotKingArenaSolver.ArenaSnapshot farLarvaSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, farPlayer, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, -1, MaggotKingCombatTracker.LarvaSide.WEST,
                102, Collections.singleton(westAirborne)
        );
        MaggotKingArenaSolver.SafeTileRecommendation larvaRec = MaggotKingArenaSolver.recommendTile(farLarvaSnap, true);
        assertNotNull(larvaRec);
        assertTrue("Expected reposition tile closer to airborne larva, got " + larvaRec.getTargetTile(),
                larvaRec.getTargetTile().getX() < farPlayer.getX());

        // 5. Emergency sticky-bile dodge with active airborne larva steps toward the larva
        WorldPoint stickyTile = new WorldPoint(102, 96, 0);
        MaggotKingArenaSolver.ArenaSnapshot emergencyLarva = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, stickyTile, false,
                Collections.emptyList(), Collections.emptySet(), Collections.singleton(stickyTile),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.EAST,
                102, Collections.singleton(new WorldPoint(96, 100, 0))
        );
        MaggotKingArenaSolver.SafeTileRecommendation emRec = MaggotKingArenaSolver.recommendTile(emergencyLarva, true);
        assertNotNull(emRec);
        assertTrue("Emergency dodge should prefer live airborne larva side (WEST), got " + emRec.getTargetTile(),
                emRec.getTargetTile().getX() < stickyTile.getX());
    }

    @Test
    public void testConsecutiveFourTickMeleeSlamDropletFallbackAndPhaseSlamCounter()
    {
        MaggotKingCombatTracker tracker = new MaggotKingCombatTracker();
        tracker.onBossSpawned(0);
        tracker.onBossHealthRatio(50, 100);

        // Ignored while DISTANCED
        assertFalse(tracker.onMeleeSlamDropletSpawn(5));
        assertEquals(0, tracker.getMeleePhaseSlamCount());
        assertFalse(tracker.isMeleeSlamWindingUp(5));

        // Walk forward into melee stance resets counter to 0
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_FORWARD_MELEE, 8);
        assertTrue(tracker.isInMeleeStance());
        assertEquals(0, tracker.getMeleePhaseSlamCount());

        // Slam 1 via AnimationChanged at tick 10
        tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 10);
        assertEquals(1, tracker.getMeleePhaseSlamCount());
        assertTrue(tracker.isMeleeSlamWindingUp(10));
        assertEquals(1, tracker.getMeleeSlamTicksRemaining(10));

        // Same-tick and <3-tick droplet spawns are ignored
        assertFalse(tracker.onMeleeSlamDropletSpawn(10));
        assertFalse(tracker.onMeleeSlamDropletSpawn(11));
        assertFalse(tracker.onMeleeSlamDropletSpawn(12));
        assertEquals(1, tracker.getMeleePhaseSlamCount());

        // 4-tick consecutive slam at tick 14 without AnimationChanged triggers via droplet fallback
        assertTrue(tracker.onMeleeSlamDropletSpawn(14));
        assertEquals(2, tracker.getMeleePhaseSlamCount());
        assertTrue(tracker.isMeleeSlamWindingUp(14));
        assertEquals(1, tracker.getMeleeSlamTicksRemaining(14));
        assertTrue(tracker.isMeleeSlamWindingUp(15));
        assertEquals(0, tracker.getMeleeSlamTicksRemaining(15));
        assertTrue(tracker.isMeleePunishWindowActive(16));

        // Same-tick onBossAnimation deduplicates cleanly (no double-count)
        assertFalse(tracker.onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, 14));
        assertEquals(2, tracker.getMeleePhaseSlamCount());

        // Entering MELEE_ONLY mid-walk-across does NOT reset meleePhaseSlamCount
        tracker.onBossHealthRatio(18, 100);
        assertEquals(MaggotKingCombatTracker.BossPhase.MELEE_ONLY, tracker.getPhase());
        assertEquals(2, tracker.getMeleePhaseSlamCount());

        // Stray droplet during active melee screech must NOT clear PRAY_OFF early
        assertTrue(tracker.onBossAnimation(MaggotKingIds.ANIM_SCREECH, 18));
        assertTrue(tracker.isPrayOffActive(18));
        assertFalse(tracker.onMeleeSlamDropletSpawn(19));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, tracker.getOverheadDecision());
        assertEquals(2, tracker.getMeleePhaseSlamCount());
        tracker.setScreechSpotAnimPresent(false);
        tracker.onGameTick(23);

        // Returning to DISTANCED resets meleePhaseSlamCount to 0 (and entering melee again starts fresh)
        tracker.onBossHealthRatio(50, 100);
        tracker.onBossAnimation(MaggotKingIds.ANIM_WALK_BACKWARD_MELEE, 24);
        assertEquals(0, tracker.getMeleePhaseSlamCount());
        tracker.onBossPosition(15655, 25);
        tracker.onBossPosition(15653, 26);
        assertTrue(tracker.isInMeleeStance());
        assertEquals(0, tracker.getMeleePhaseSlamCount());
    }

    @Test
    public void testBackRowBilePriorityNudgesRowTwoToBackWallAndKeepsDistancedDodgesInBack()
    {
        WorldPoint bossSw = new WorldPoint(11101, 6823, 0);
        int bossDistancedY = 6823; // frontY = 6820, backY = 6817
        Set<WorldPoint> walkable = new HashSet<>();
        for (int x = 11096; x <= 11110; x++)
        {
            for (int y = 6817; y <= 6820; y++)
            {
                walkable.add(new WorldPoint(x, y, 0));
            }
        }

        // 1. Standing on row 2 (y=6818, rowFromFront=2) with clean back wall nudges south to y=6817
        WorldPoint rowTwoPlayer = new WorldPoint(11103, 6818, 0);
        MaggotKingArenaSolver.ArenaSnapshot rowTwoClean = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, rowTwoPlayer, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 1, null, bossDistancedY, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation backRec = MaggotKingArenaSolver.recommendTile(rowTwoClean, true);
        assertNotNull(backRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_BAIT_POSITION, backRec.getReason());
        assertEquals(6817, backRec.getTargetTile().getY());

        // 2. Standing on row 2 with back wall covered in bile returns null (no pointless horizontal oscillation)
        Set<WorldPoint> backWallBile = new HashSet<>();
        for (int x = 11096; x <= 11110; x++)
        {
            backWallBile.add(new WorldPoint(x, 6817, 0));
        }
        MaggotKingArenaSolver.ArenaSnapshot rowTwoBlocked = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, rowTwoPlayer, false,
                Collections.emptyList(), Collections.emptySet(), backWallBile,
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 1, null, bossDistancedY, Collections.emptySet()
        );
        assertNull(MaggotKingArenaSolver.recommendTile(rowTwoBlocked, true));

        // 3. Spit dodge from melee lane (y=6819, rowFromFront=1) jumps to back wall (y=6817)
        WorldPoint meleeLaneOrigin = new WorldPoint(11103, 6819, 0);
        MaggotKingArenaSolver.ArenaSnapshot spitSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, meleeLaneOrigin, false,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), meleeLaneOrigin, 1, null, bossDistancedY, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation spitRec = MaggotKingArenaSolver.recommendTile(spitSnap, true);
        assertNotNull(spitRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.BILE_DODGE, spitRec.getReason());
        assertEquals(6817, spitRec.getTargetTile().getY());

        // 4. Distanced emergency carrion dodge stays in back rows instead of stepping north into front lane
        WorldPoint backCornerPlayer = new WorldPoint(11103, 6818, 0);
        MaggotKingArenaSolver.CarrionHazard centerHazard =
                new MaggotKingArenaSolver.CarrionHazard(new WorldPoint(11103, 6818, 0), 2, true);
        MaggotKingArenaSolver.ArenaSnapshot emergencyDistanced = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, backCornerPlayer, false,
                Collections.singletonList(centerHazard), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 1, null, bossDistancedY, Collections.emptySet()
        );
        MaggotKingArenaSolver.SafeTileRecommendation emRec = MaggotKingArenaSolver.recommendTile(emergencyDistanced, true);
        assertNotNull(emRec);
        assertTrue("Expected distanced emergency dodge in back rows (<= 6818), got " + emRec.getTargetTile(),
                emRec.getTargetTile().getY() <= 6818);
    }

    @Test
    public void testMeleeStartEdgePicksCloserSideAvoidsCornerTrapAndWalksAcrossArena()
    {
        WorldPoint bossSw = new WorldPoint(11101, 6821, 0); // walked up; distancedY=6823 -> frontY=6820
        int bossDistancedY = 6823;
        Set<WorldPoint> walkable = new HashSet<>();
        for (int x = 11096; x <= 11110; x++)
        {
            for (int y = 6817; y <= 6820; y++)
            {
                walkable.add(new WorldPoint(x, y, 0));
            }
        }

        // 1. Closer to West edge (player x=11100 -> west anchor 11097, east anchor 11109)
        WorldPoint westHalfPlayer = new WorldPoint(11100, 6817, 0);
        int westStartDir = MaggotKingArenaSolver.updateMeleeSweepDirection(
                0, true, true, westHalfPlayer, bossSw, walkable, bossDistancedY, null);
        assertEquals(1, westStartDir);

        MaggotKingArenaSolver.ArenaSnapshot westStartSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, westHalfPlayer, true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, null, bossDistancedY, Collections.emptySet(),
                false, true, westStartDir
        );
        assertFalse("Pre-first-slam setup must not raise false slam danger",
                MaggotKingArenaSolver.isPlayerInImmediateDanger(westStartSnap));
        MaggotKingArenaSolver.SafeTileRecommendation westRec = MaggotKingArenaSolver.recommendTile(westStartSnap, true);
        assertNotNull(westRec);
        assertTrue(westRec.isClean());
        assertEquals(MaggotKingArenaSolver.RecommendationReason.MELEE_START_EDGE, westRec.getReason());
        assertEquals(new WorldPoint(11097, 6820, 0), westRec.getTargetTile());

        // Standing directly on the anchor returns null and does not trigger danger flash
        MaggotKingArenaSolver.ArenaSnapshot onAnchorSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(11097, 6820, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, null, bossDistancedY, Collections.emptySet(),
                false, true, westStartDir
        );
        assertFalse(MaggotKingArenaSolver.isPlayerInImmediateDanger(onAnchorSnap));
        assertNull(MaggotKingArenaSolver.recommendTile(onAnchorSnap, true));

        // 2. Closer to East edge (player x=11106) picks east inset anchor (11109, 6820) and sweep -1
        WorldPoint eastHalfPlayer = new WorldPoint(11106, 6817, 0);
        int eastStartDir = MaggotKingArenaSolver.updateMeleeSweepDirection(
                0, true, true, eastHalfPlayer, bossSw, walkable, bossDistancedY, null);
        assertEquals(-1, eastStartDir);

        MaggotKingArenaSolver.ArenaSnapshot eastStartSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, eastHalfPlayer, true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, null, bossDistancedY, Collections.emptySet(),
                false, true, eastStartDir
        );
        MaggotKingArenaSolver.SafeTileRecommendation eastRec = MaggotKingArenaSolver.recommendTile(eastStartSnap, true);
        assertNotNull(eastRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.MELEE_START_EDGE, eastRec.getReason());
        assertEquals(new WorldPoint(11109, 6820, 0), eastRec.getTargetTile());

        // 3. Bile on inset anchor (11097, 6820) shifts inward to (11098, 6820), avoiding wall corner 11096
        MaggotKingArenaSolver.ArenaSnapshot blockedAnchorSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, westHalfPlayer, true,
                Collections.emptyList(), Collections.emptySet(), Collections.singleton(new WorldPoint(11097, 6820, 0)),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, null, bossDistancedY, Collections.emptySet(),
                false, true, westStartDir
        );
        MaggotKingArenaSolver.SafeTileRecommendation shiftedRec = MaggotKingArenaSolver.recommendTile(blockedAnchorSnap, true);
        assertNotNull(shiftedRec);
        assertEquals(new WorldPoint(11098, 6820, 0), shiftedRec.getTargetTile());

        // 4. Active slam: symmetric dx=2 breaks tie in sweepDirection (+1 -> East), even with preferredSide=WEST
        MaggotKingArenaSolver.ArenaSnapshot symTieSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(11103, 6820, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, MaggotKingCombatTracker.LarvaSide.WEST, bossDistancedY, Collections.emptySet(),
                true, false, 1
        );
        assertTrue(MaggotKingArenaSolver.isPlayerInImmediateDanger(symTieSnap));
        MaggotKingArenaSolver.SafeTileRecommendation symRec = MaggotKingArenaSolver.recommendTile(symTieSnap, true);
        assertNotNull(symRec);
        assertEquals(MaggotKingArenaSolver.RecommendationReason.MELEE_SAFE, symRec.getReason());
        assertEquals(new WorldPoint(11105, 6820, 0), symRec.getTargetTile());

        // Off-center active slam (dx=1, closest West safe tile 11101) still picks 1-tile safety over 3-tile East
        MaggotKingArenaSolver.ArenaSnapshot offCenterSnap = new MaggotKingArenaSolver.ArenaSnapshot(
                bossSw, 5, new WorldPoint(11102, 6820, 0), true,
                Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), false, false, walkable,
                Collections.emptySet(), null, 0, null, bossDistancedY, Collections.emptySet(),
                true, false, 1
        );
        assertEquals(new WorldPoint(11101, 6820, 0),
                MaggotKingArenaSolver.recommendTile(offCenterSnap, true).getTargetTile());

        // 5. Reaching opposite East wall (within 2 tiles of 11110) reverses sweep direction +1 -> -1
        assertEquals(-1, MaggotKingArenaSolver.updateMeleeSweepDirection(
                1, true, false, new WorldPoint(11108, 6820, 0), bossSw, walkable, bossDistancedY, null));
        assertEquals(1, MaggotKingArenaSolver.updateMeleeSweepDirection(
                -1, true, false, new WorldPoint(11098, 6820, 0), bossSw, walkable, bossDistancedY, null));
        assertEquals(0, MaggotKingArenaSolver.updateMeleeSweepDirection(
                1, false, false, new WorldPoint(11103, 6817, 0), bossSw, walkable, bossDistancedY, null));
    }
}
