package net.runelite.client.plugins.microbot.madangel;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker.ActiveSpecial;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker.BossVariant;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker.OverheadDecision;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker.TargetWeaponRole;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MadAngelCombatTrackerTest
{
    private static final WorldPoint BOSS_SW = new WorldPoint(2531, 2214, 0);
    private static final int ORIENT_NORTH = 1024;
    private static final WorldPoint PLAYER_EAST = new WorldPoint(2534, 2215, 0);
    private static final WorldPoint PLAYER_WEST = new WorldPoint(2530, 2215, 0);

    @Test
    public void testMeleeAutoCadenceIncrementAndFlickerDeduplication()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, MadAngelIds.POST_QUEST_MAX_HP, 10);

        // First auto at tick 10 increments to 1
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(1, tracker.getAutosSinceLastSpecial());

        // Flicker / repeated callbacks within 2 ticks are deduplicated
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 11, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 12, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(1, tracker.getAutosSinceLastSpecial());

        // Next autos spaced by >= 3 ticks increment up to cap of 3
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 13, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(2, tracker.getAutosSinceLastSpecial());

        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 16, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(3, tracker.getAutosSinceLastSpecial());

        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_MELEE, 19, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(3, tracker.getAutosSinceLastSpecial());
    }

    @Test
    public void testPostQuestAndQuestVariantsAndEnrageImminent()
    {
        MadAngelCombatTracker postQuest = new MadAngelCombatTracker();
        postQuest.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 755, 1);
        assertEquals(BossVariant.POST_QUEST, postQuest.getVariant());
        assertEquals(755, postQuest.getVariant().getMaxHp());
        assertEquals(350, postQuest.getVariant().getEnrageHp());
        assertFalse(postQuest.isEnrageImminent());

        postQuest.onBossHpUpdated(351, 2);
        assertFalse(postQuest.isEnrageImminent());
        postQuest.onBossHpUpdated(350, 3);
        assertTrue(postQuest.isEnrageImminent());
        postQuest.onBossHpUpdated(0, 4);
        assertFalse(postQuest.isEnrageImminent());
        assertTrue(postQuest.isBossDying());

        MadAngelCombatTracker quest = new MadAngelCombatTracker();
        quest.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL_QUEST, 565, 1);
        assertEquals(BossVariant.QUEST, quest.getVariant());
        assertEquals(565, quest.getVariant().getMaxHp());
        assertEquals(255, quest.getVariant().getEnrageHp());
        assertFalse(quest.isEnrageImminent());

        quest.onBossHpUpdated(256, 2);
        assertFalse(quest.isEnrageImminent());
        quest.onBossHpUpdated(255, 3);
        assertTrue(quest.isEnrageImminent());
        assertEquals((255 * 100.0) / 565.0, quest.getBossHpPercent(), 0.001);
    }

    @Test
    public void testOverheadTextLocksEnrageAndEnrageComboCounter()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 340, 1);
        assertTrue(tracker.isEnrageImminent());

        tracker.onBossOverheadText("...", 5);
        assertTrue(tracker.isEnraged());
        assertEquals(3, tracker.getEnrageComboRemaining());
        assertFalse(tracker.isEnrageImminent());

        // Subsequent "..." overhead text does not reset combo remaining
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE_ENRAGED, 6, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(2, tracker.getEnrageComboRemaining());
        tracker.onBossOverheadText("...", 7);
        assertEquals(2, tracker.getEnrageComboRemaining());

        tracker.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_ENRAGED_01, 20, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(1, tracker.getEnrageComboRemaining());
        tracker.onBossAnimation(MadAngelIds.ANIM_BOMB_THROW, 40, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(0, tracker.getEnrageComboRemaining());
    }

    @Test
    public void testNormalSmiteFourTickParryAndSpotanimReanchor()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 700, 10);

        // Animation starts at T0 = 10 -> strike scheduled at 14
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(ActiveSpecial.SMITE, tracker.getActiveSpecial());
        assertEquals(Collections.singletonList(14), tracker.getSmiteStrikeTicks());

        // Spotanim arriving 1 tick later (11) re-anchors strike to 15
        tracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE, 11);
        assertEquals(Collections.singletonList(15), tracker.getSmiteStrikeTicks());
        assertEquals(11, tracker.getSmiteAnchorTick());

        // T0+3 (tick 14): parry now; tick 15: back to melee
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(14, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(14, false, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);

        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(15, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(15, true, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);

        assertTrue(tracker.isSmiteMaxHitBuffActive(15));
        assertEquals(ActiveSpecial.NONE, tracker.getActiveSpecial());
    }

    @Test
    public void testEnragedTripleSmiteResetsMagicOffBeforeAdvancingStrikeIndex()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 300, 10);
        tracker.onBossOverheadText("...", 10);

        // T0 = 10 -> enraged triple Smite strikes at [14, 18, 20]
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE_ENRAGED, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(Arrays.asList(14, 18, 20), tracker.getSmiteStrikeTicks());

        // Strike 1: parry at 13, reset Magic off at 14 (BEFORE onGameTick advances smiteStrikeIndex)
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(13, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(13, false, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);

        assertEquals(OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY,
                tracker.resolveOverheadDecision(14, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(14, true, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        assertEquals(1, tracker.getEnragedSmiteParryStreak());
        assertEquals(1, tracker.getSmiteStrikeIndex());

        // Strike 2: parry at 17, reset Magic off at 18
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(17, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(17, false, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);

        assertEquals(OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY,
                tracker.resolveOverheadDecision(18, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(18, true, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        assertEquals(2, tracker.getEnragedSmiteParryStreak());
        assertEquals(2, tracker.getSmiteStrikeIndex());

        // Strike 3: parry at 19, PROTECT_MELEE at 20 (no more strikes)
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(19, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(19, false, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);

        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(20, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        tracker.onGameTick(20, true, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        assertEquals(3, tracker.getEnragedSmiteParryStreak());
        assertEquals(ActiveSpecial.NONE, tracker.getActiveSpecial());
    }

    @Test
    public void testSpotSmiteImpactResyncWindowGuard()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 300, 10);
        tracker.onBossOverheadText("...", 10);
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE_ENRAGED, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(Arrays.asList(14, 18, 20), tracker.getSmiteStrikeTicks());

        // Late Strike 1 impact outside +/-1 window (tick 16) must NOT overwrite Strike 2
        tracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT, 16);
        assertEquals(Arrays.asList(14, 18, 20), tracker.getSmiteStrikeTicks());

        // Valid Strike 1 impact (+1 at tick 15) resyncs all three strikes
        tracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT, 15);
        assertEquals(Arrays.asList(15, 19, 21), tracker.getSmiteStrikeTicks());

        // Rapid impact within <2 ticks (tick 16) is ignored by debounce
        tracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT, 16);
        assertEquals(Arrays.asList(15, 19, 21), tracker.getSmiteStrikeTicks());

        // Valid Strike 2 impact (+1 at tick 20) resyncs Strike 2 and Strike 3 only
        tracker.onBossSpotAnim(MadAngelIds.SPOT_SMITE_IMPACT, 20);
        assertEquals(Arrays.asList(15, 20, 22), tracker.getSmiteStrikeTicks());
    }

    @Test
    public void testSmiteParryTickOffsetCalibration()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 700, 10);
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        // Base strike at 14

        // +1 offset -> effective strike at 15, parry at 14
        assertEquals(15, tracker.getNextUnresolvedSmiteStrikeTick(1));
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(14, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 1, true));
        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(13, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 1, true));

        // -1 offset -> effective strike at 13, parry at 12
        assertEquals(13, tracker.getNextUnresolvedSmiteStrikeTick(-1));
        assertEquals(OverheadDecision.PROTECT_MAGIC_PARRY_NOW,
                tracker.resolveOverheadDecision(12, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, -1, true));
        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(13, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, -1, true));
    }

    @Test
    public void testSweepNormalAndEnragedChainsSideFlipAndDancingQueenStreak()
    {
        // Normal Sweep: 4 cleaves, 6-tick windup
        MadAngelCombatTracker normal = new MadAngelCombatTracker();
        normal.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 700, 10);
        normal.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_01, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(ActiveSpecial.SWEEP, normal.getActiveSpecial());
        assertEquals(4, normal.getSweepTotalCleaves());
        assertEquals(1, normal.getSweepCleaveIndex());
        assertEquals(16, normal.getSweepHitTick());
        assertEquals(MadAngelArenaSolver.SweepSide.RIGHT, normal.getActiveCleavedSide());

        // Chain flips side to LEFT (player on WEST is opposite-side punish safe)
        normal.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_LEFT, 16, BOSS_SW, ORIENT_NORTH, PLAYER_WEST, p -> false, false);
        assertEquals(2, normal.getSweepCleaveIndex());
        assertEquals(22, normal.getSweepHitTick());
        assertEquals(MadAngelArenaSolver.SweepSide.LEFT, normal.getActiveCleavedSide());
        assertTrue(normal.isSweepPunishBuffActive(16));
        assertEquals(0, normal.getEnragedSweepPunishStreak()); // Normal phase does not count toward Dancing Queen

        // Enraged Sweep: 6 cleaves, 4-tick windup + Dancing Queen streak
        MadAngelCombatTracker enraged = new MadAngelCombatTracker();
        enraged.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 300, 10);
        enraged.onBossOverheadText("...", 10);
        enraged.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_ENRAGED_01, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(6, enraged.getSweepTotalCleaves());
        assertEquals(14, enraged.getSweepHitTick());
        assertEquals(MadAngelArenaSolver.SweepSide.RIGHT, enraged.getActiveCleavedSide());

        // Alternating opposite-side dodges across all 6 cleaves
        int tick = 14;
        for (int i = 2; i <= 6; i++)
        {
            // When previous cleaved side was RIGHT, dodge tile is WEST; when LEFT, dodge tile is EAST
            WorldPoint safeTile = enraged.getActiveCleavedSide() == MadAngelArenaSolver.SweepSide.RIGHT
                    ? PLAYER_WEST
                    : PLAYER_EAST;
            int chainAnim = (i % 2 == 0)
                    ? MadAngelIds.ANIM_SWEEP_RIGHT_LEFT_ENRAGED
                    : MadAngelIds.ANIM_SWEEP_LEFT_RIGHT_ENRAGED;
            enraged.onBossAnimation(chainAnim, tick, BOSS_SW, ORIENT_NORTH, safeTile, p -> false, false);
            assertEquals(i, enraged.getSweepCleaveIndex());
            assertEquals(i - 1, enraged.getEnragedSweepPunishStreak());
            tick += 4;
        }
        enraged.onBossAnimation(MadAngelIds.ANIM_SWEEP_LEFT_RESET, tick, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        assertEquals(6, enraged.getEnragedSweepPunishStreak());
        assertEquals(ActiveSpecial.NONE, enraged.getActiveSpecial());
    }

    @Test
    public void testBlastBounceTrackingMissedFallbackAndJugglingAct()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 300, 10);
        tracker.onBossOverheadText("...", 10);

        WorldPoint bounce1 = new WorldPoint(2530, 2212, 0);
        WorldPoint away = new WorldPoint(2535, 2212, 0);
        tracker.onBossAnimation(MadAngelIds.ANIM_BOMB_THROW, 10, BOSS_SW, ORIENT_NORTH, away, p -> false, false);
        tracker.onBlastProjectile(bounce1, 90, 10); // ceil(90/30) = 3 ticks -> impact at 13
        assertEquals(ActiveSpecial.BLAST, tracker.getActiveSpecial());
        assertEquals(1, tracker.getBlastBounceIndex());
        assertEquals(13, tracker.getBlastImpactTick());
        assertEquals(bounce1, tracker.getBlastTargetTile());

        // Attacking once during enraged Blast bounce increments Juggling Act only once per bounce
        tracker.onLocalPlayerAttackAnimation(11);
        tracker.onLocalPlayerAttackAnimation(12);
        assertEquals(1, tracker.getEnragedBlastJuggleCount());

        // Missed Blast fallback activates Magic prayer 1 tick before impact when player is off tile
        assertEquals(OverheadDecision.PROTECT_MAGIC_BLAST_FALLBACK,
                tracker.resolveOverheadDecision(12, away, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        // Standing on bounce tile keeps Protect from Melee
        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(12, bounce1, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, true));
        // Disabled config keeps Protect from Melee
        assertEquals(OverheadDecision.PROTECT_MELEE,
                tracker.resolveOverheadDecision(12, away, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0, false));

        // Missing on impact tick clears perfect eligibility
        assertTrue(tracker.isPerfectEligible());
        tracker.onGameTick(13, true, away, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        assertFalse(tracker.isPerfectEligible());

        // Second bounce resets per-bounce juggle gate
        WorldPoint bounce2 = new WorldPoint(2533, 2213, 0);
        tracker.onBlastProjectile(bounce2, 60, 14);
        assertEquals(2, tracker.getBlastBounceIndex());
        tracker.onLocalPlayerAttackAnimation(15);
        assertEquals(2, tracker.getEnragedBlastJuggleCount());
    }

    @Test
    public void testOnSpecEnergyDroppedConsumesPunishBuffs()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 700, 10);

        // Grant Smite max-hit buff
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        tracker.onGameTick(13, false, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        tracker.onGameTick(14, true, PLAYER_EAST, MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY, 0);
        assertTrue(tracker.isSmiteMaxHitBuffActive(14));
        assertEquals(TargetWeaponRole.SPEC_SMITE_PUNISH,
                tracker.resolveTargetWeaponRole(14, 500, 300, true, false, false));

        // Small drop (< 200) keeps buff
        tracker.onSpecEnergyDropped(500, 350, 14);
        assertTrue(tracker.isSmiteMaxHitBuffActive(14));

        // Spec dump (>= 200 drop) consumes buffs
        tracker.onSpecEnergyDropped(500, 200, 14);
        assertFalse(tracker.isSmiteMaxHitBuffActive(14));
        assertEquals(TargetWeaponRole.MAIN,
                tracker.resolveTargetWeaponRole(14, 200, 300, true, false, false));

        // Also consumes sweep punish buff
        tracker.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_01, 20, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);
        tracker.onBossAnimation(MadAngelIds.ANIM_SWEEP_RIGHT_LEFT, 26, BOSS_SW, ORIENT_NORTH, PLAYER_WEST, p -> false, false);
        assertTrue(tracker.isSweepPunishBuffActive(26));
        tracker.onSpecEnergyDropped(600, 300, 26);
        assertFalse(tracker.isSweepPunishBuffActive(26));
    }

    @Test
    public void testDeadBossPreservesBossDyingWhileDormantWakeClearsIt()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 700, 1);
        assertTrue(tracker.isFightActive());
        assertFalse(tracker.isBossDying());

        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL_DEAD, -1, 10);
        assertFalse(tracker.isFightActive());
        assertTrue(tracker.isBossDying());

        // Non-wake dormant NPC preserves bossDying
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL_CATHEDRAL, -1, 11);
        assertTrue(tracker.isBossDying());

        // DEAD_BOSS_NPC_IDS keeps bossDying true
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL_DEAD_QUEST, -1, 12);
        assertTrue(tracker.isBossDying());

        // DORMANT_WAKE_NPC_IDS clears bossDying
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL_INITIAL, -1, 13);
        assertFalse(tracker.isBossDying());
        assertFalse(tracker.isFightActive());
    }

    @Test
    public void testGetSmiteStrikeTicksReturnsIndependentSnapshotCopy()
    {
        MadAngelCombatTracker tracker = new MadAngelCombatTracker();
        tracker.onBossSpawnedOrSeen(MadAngelIds.NPC_MAD_ANGEL, 300, 10);
        tracker.onBossOverheadText("...", 10);
        tracker.onBossAnimation(MadAngelIds.ANIM_ATTACK_SMITE_ENRAGED, 10, BOSS_SW, ORIENT_NORTH, PLAYER_EAST, p -> false, false);

        List<Integer> snapshot = tracker.getSmiteStrikeTicks();
        assertNotNull(snapshot);
        assertEquals(Arrays.asList(14, 18, 20), snapshot);

        // Snapshot is unmodifiable and unaffected when tracker state clears
        boolean threwUnsupported = false;
        try
        {
            snapshot.add(99);
        }
        catch (UnsupportedOperationException e)
        {
            threwUnsupported = true;
        }
        assertTrue(threwUnsupported);

        tracker.resetEncounter();
        assertEquals(Arrays.asList(14, 18, 20), snapshot);
        assertTrue(tracker.getSmiteStrikeTicks().isEmpty());
        assertNull(tracker.getBlastTargetTile());
    }
}
