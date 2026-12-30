package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.BossEncounterRegistry.EncounterInfo;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Action;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.ActionType;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.ConfigSnapshot;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.Outcome;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.State;
import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.TickSignals;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BossFightStateMachineTest
{
    private static final EncounterInfo VARDORVIS = new EncounterInfo("Vardorvis", false, false, false);
    private static final EncounterInfo ZULRAH = new EncounterInfo("Zulrah", false, false, false);
    private static final EncounterInfo MUSPAH = new EncounterInfo("Phantom Muspah", false, false, false);
    private static final EncounterInfo TOA_ROOM = new EncounterInfo("Tombs of Amascut", true, false, true);
    private static final EncounterInfo TOA_NEXUS = new EncounterInfo("Tombs of Amascut", true, false, false);

    private static ConfigSnapshot defaultConfig(RecordingSplitMode mode)
    {
        return new ConfigSnapshot(mode, 4, 5, 15, 4);
    }

    private static TickSignals.TickSignalsBuilder baseSignals(long nowMs, int regionId)
    {
        return TickSignals.builder()
            .nowMs(nowMs)
            .templateRegionId(regionId)
            .combatBossNpcIndex(-1)
            .playerAlive(true);
    }

    @Test
    public void testHappyPathIdleToArmedToRecordingToTailToKillAndRearm()
    {
        BossFightStateMachine sm = new BossFightStateMachine();
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);
        assertEquals(State.IDLE, sm.getState());

        // Enter Vardorvis region without combat -> ARMED_BUFFERING
        List<Action> a1 = sm.onTick(
            baseSignals(1_000L, 4405).regionEncounter(VARDORVIS).nearbyBossEncounter(VARDORVIS).build(),
            cfg);
        assertEquals(State.ARMED_BUFFERING, sm.getState());
        assertEquals(1, a1.size());
        assertEquals(ActionType.START_BUFFER, a1.get(0).getType());

        // Combat begins -> RECORDING with flushPreRoll=true
        List<Action> a2 = sm.onTick(
            baseSignals(2_000L, 4405)
                .regionEncounter(VARDORVIS)
                .nearbyBossEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(10)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertEquals(1, a2.size());
        assertEquals(ActionType.START_RECORDING, a2.get(0).getType());
        assertEquals("Vardorvis", a2.get(0).getEncounterName());
        assertTrue(a2.get(0).isFlushPreRoll());

        // Boss kill chat message -> POST_FIGHT_TAIL
        sm.onBossKillChatMessage(10_000L, "Vardorvis", cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertEquals(Outcome.KILL, sm.getPendingOutcome());

        // Before tail expires (14_999ms < 15_000ms) -> still in tail
        List<Action> a3 = sm.onTick(
            baseSignals(14_999L, 4405).regionEncounter(VARDORVIS).build(),
            cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertTrue(a3.isEmpty());

        // Tail expires -> FINISH_RECORDING(KILL, discard=false) + re-arms START_BUFFER in arena
        List<Action> a4 = sm.onTick(
            baseSignals(15_000L, 4405).regionEncounter(VARDORVIS).build(),
            cfg);
        assertEquals(State.ARMED_BUFFERING, sm.getState());
        assertEquals(2, a4.size());
        assertEquals(ActionType.FINISH_RECORDING, a4.get(0).getType());
        assertEquals("Vardorvis", a4.get(0).getEncounterName());
        assertEquals(Outcome.KILL, a4.get(0).getOutcome());
        assertFalse(a4.get(0).isDiscard());
        assertEquals(ActionType.START_BUFFER, a4.get(1).getType());
    }

    @Test
    public void testMultiPhaseBossDeathCancelsTailOnReengageThenLocksFinalKill()
    {
        BossFightStateMachine sm = new BossFightStateMachine();
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);

        List<Action> start = sm.onTick(
            baseSignals(1_000L, 9007)
                .regionEncounter(ZULRAH)
                .nearbyBossEncounter(ZULRAH)
                .combatBossEncounter(ZULRAH)
                .combatBossNpcIndex(50)
                .build(),
            cfg);
        assertEquals(1, start.size());
        assertEquals(ActionType.START_RECORDING, start.get(0).getType());

        // Phase 1 actor death enters POST_FIGHT_TAIL without killConfirmed
        sm.onTrackedBossDeath(10_000L, 50, "Zulrah", cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());

        // Phase 2 re-engages before tail expires -> resumes single RECORDING
        List<Action> resume = sm.onTick(
            baseSignals(12_000L, 9007)
                .regionEncounter(ZULRAH)
                .nearbyBossEncounter(ZULRAH)
                .combatBossEncounter(ZULRAH)
                .combatBossNpcIndex(51)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(resume.isEmpty());

        // Final kill: actor death then KC chat message locks KILL
        sm.onTrackedBossDeath(40_000L, 51, "Zulrah", cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        sm.onBossKillChatMessage(40_500L, "Zulrah", cfg);
        assertEquals(Outcome.KILL, sm.getPendingOutcome());

        // Re-engage after killConfirmed must NOT cancel tail
        List<Action> stayInTail = sm.onTick(
            baseSignals(41_000L, 9007)
                .regionEncounter(ZULRAH)
                .combatBossEncounter(ZULRAH)
                .combatBossNpcIndex(52)
                .build(),
            cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertTrue(stayInTail.isEmpty());

        // Finish at tail end
        List<Action> finish = sm.onTick(baseSignals(45_000L, 9007).build(), cfg);
        assertEquals(State.IDLE, sm.getState());
        assertEquals(1, finish.size());
        assertEquals(ActionType.FINISH_RECORDING, finish.get(0).getType());
        assertEquals(Outcome.KILL, finish.get(0).getOutcome());
        assertFalse(finish.get(0).isDiscard());
    }

    @Test
    public void testPlayerDeathAlwaysSavesEvenWhenShort()
    {
        BossFightStateMachine sm = new BossFightStateMachine();
        ConfigSnapshot cfg = new ConfigSnapshot(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS, 4, 2, 15, 10);

        sm.onTick(
            baseSignals(1_000L, 4405)
                .regionEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(7)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());

        // Die 1 second into fight, tail 2s -> total 3s < minRecordingSeconds (10s)
        sm.onPlayerDeath(2_000L, cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertEquals(Outcome.DEATH, sm.getPendingOutcome());

        List<Action> finish = sm.onTick(baseSignals(4_000L, 12850).build(), cfg);
        assertEquals(State.IDLE, sm.getState());
        assertEquals(1, finish.size());
        assertEquals(Outcome.DEATH, finish.get(0).getOutcome());
        assertFalse(finish.get(0).isDiscard());
    }

    @Test
    public void testShortAbortedDriveByAggroDiscardsOnEscapeAndTimeout()
    {
        // Case 1: ESCAPE after leaving arena (< minRecordingSeconds)
        BossFightStateMachine escapeSm = new BossFightStateMachine();
        ConfigSnapshot cfg = new ConfigSnapshot(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS, 0, 1, 5, 10);

        escapeSm.onTick(
            baseSignals(1_000L, 4405)
                .regionEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(1)
                .build(),
            cfg);
        assertEquals(State.RECORDING, escapeSm.getState());

        // Leave region for 2 ticks -> enters short tail with ESCAPE
        escapeSm.onTick(baseSignals(2_000L, 9999).build(), cfg);
        assertEquals(State.RECORDING, escapeSm.getState());
        escapeSm.onTick(baseSignals(2_600L, 9999).build(), cfg);
        assertEquals(State.POST_FIGHT_TAIL, escapeSm.getState());
        assertEquals(Outcome.ESCAPE, escapeSm.getPendingOutcome());

        List<Action> escaped = escapeSm.onTick(baseSignals(3_600L, 9999).build(), cfg);
        assertEquals(1, escaped.size());
        assertEquals(ActionType.FINISH_RECORDING, escaped.get(0).getType());
        assertEquals(Outcome.ESCAPE, escaped.get(0).getOutcome());
        assertTrue(escaped.get(0).isDiscard());

        // Case 2: END via out-of-combat timeout (< minRecordingSeconds)
        BossFightStateMachine timeoutSm = new BossFightStateMachine();
        timeoutSm.onTick(
            baseSignals(1_000L, 4405)
                .regionEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(1)
                .build(),
            cfg);

        List<Action> timedOut = timeoutSm.onTick(
            baseSignals(6_000L, 4405).regionEncounter(VARDORVIS).build(),
            cfg);
        assertEquals(1, timedOut.size());
        assertEquals(ActionType.FINISH_RECORDING, timedOut.get(0).getType());
        assertEquals(Outcome.END, timedOut.get(0).getOutcome());
        assertTrue(timedOut.get(0).isDiscard());
    }

    @Test
    public void testContinuousToaRunStaysOneRecordingUntilVaultClear()
    {
        BossFightStateMachine sm = new BossFightStateMachine();
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);

        // Entering Nexus alone does NOT auto-start recording (arms pre-roll only)
        List<Action> nexusIdle = sm.onTick(
            baseSignals(1_000L, BossEncounterRegistry.TOA_NEXUS_REGION_ID)
                .regionEncounter(TOA_NEXUS)
                .build(),
            cfg);
        assertEquals(State.ARMED_BUFFERING, sm.getState());
        assertEquals(ActionType.START_BUFFER, nexusIdle.get(0).getType());

        // Enter active ToA room -> auto-starts continuous recording with flushPreRoll=true
        List<Action> roomStart = sm.onTick(
            baseSignals(2_000L, 15698).regionEncounter(TOA_ROOM).build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(sm.isActiveContinuousRun());
        assertEquals(ActionType.START_RECORDING, roomStart.get(0).getType());
        assertEquals("Tombs of Amascut", roomStart.get(0).getEncounterName());
        assertTrue(roomStart.get(0).isFlushPreRoll());

        // Return to Nexus between rooms -> stays in same RECORDING
        sm.onBossKillChatMessage(30_000L, "Zebak", cfg);
        assertEquals(State.RECORDING, sm.getState());
        List<Action> inNexus = sm.onTick(
            baseSignals(40_000L, BossEncounterRegistry.TOA_NEXUS_REGION_ID)
                .regionEncounter(TOA_NEXUS)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(inNexus.isEmpty());

        // Next room -> still same RECORDING
        List<Action> nextRoom = sm.onTick(
            baseSignals(60_000L, 14162).regionEncounter(TOA_ROOM).build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(nextRoom.isEmpty());

        // Enter ToA Vault -> enters POST_FIGHT_TAIL with CLEAR
        sm.onTick(
            baseSignals(120_000L, BossEncounterRegistry.TOA_VAULT_REGION_ID)
                .inToaVault(true)
                .build(),
            cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertEquals(Outcome.CLEAR, sm.getPendingOutcome());

        List<Action> cleared = sm.onTick(
            baseSignals(125_000L, BossEncounterRegistry.TOA_VAULT_REGION_ID)
                .inToaVault(true)
                .build(),
            cfg);
        assertEquals(State.IDLE, sm.getState());
        assertEquals(1, cleared.size());
        assertEquals(Outcome.CLEAR, cleared.get(0).getOutcome());
        assertFalse(cleared.get(0).isDiscard());
    }

    @Test
    public void testPerKillStrictSplitsRaidRoomsAndContinuousTripKeepsConsecutiveKills()
    {
        // PER_KILL_STRICT: does NOT auto-start on region entry; ends on kill
        BossFightStateMachine strictSm = new BossFightStateMachine();
        ConfigSnapshot strictCfg = defaultConfig(RecordingSplitMode.PER_KILL_STRICT);

        List<Action> arm = strictSm.onTick(
            baseSignals(1_000L, 15698).regionEncounter(TOA_ROOM).build(),
            strictCfg);
        assertEquals(State.ARMED_BUFFERING, strictSm.getState());
        assertEquals(ActionType.START_BUFFER, arm.get(0).getType());

        EncounterInfo zebak = new EncounterInfo("Tombs of Amascut", true, false, true);
        strictSm.onTick(
            baseSignals(2_000L, 15698)
                .regionEncounter(TOA_ROOM)
                .combatBossEncounter(zebak)
                .combatBossNpcIndex(20)
                .build(),
            strictCfg);
        assertEquals(State.RECORDING, strictSm.getState());
        assertFalse(strictSm.isActiveContinuousRun());

        strictSm.onTrackedBossDeath(10_000L, 20, "Tombs of Amascut", strictCfg);
        assertEquals(State.POST_FIGHT_TAIL, strictSm.getState());
        List<Action> split = strictSm.onTick(baseSignals(15_000L, 15698).regionEncounter(TOA_ROOM).build(), strictCfg);
        assertEquals(ActionType.FINISH_RECORDING, split.get(0).getType());
        assertEquals(Outcome.KILL, split.get(0).getOutcome());

        // CONTINUOUS_TRIP: ignores boss death and KC message, stays RECORDING across kills
        BossFightStateMachine tripSm = new BossFightStateMachine();
        ConfigSnapshot tripCfg = defaultConfig(RecordingSplitMode.CONTINUOUS_TRIP);

        tripSm.onTick(
            baseSignals(1_000L, 11330)
                .regionEncounter(MUSPAH)
                .combatBossEncounter(MUSPAH)
                .combatBossNpcIndex(30)
                .build(),
            tripCfg);
        assertEquals(State.RECORDING, tripSm.getState());

        tripSm.onTrackedBossDeath(20_000L, 30, "Phantom Muspah", tripCfg);
        tripSm.onBossKillChatMessage(20_500L, "Phantom Muspah", tripCfg);
        assertEquals(State.RECORDING, tripSm.getState());

        // Next kill starts fighting within out-of-combat timeout -> still single recording
        List<Action> secondKill = tripSm.onTick(
            baseSignals(28_000L, 11330)
                .regionEncounter(MUSPAH)
                .combatBossEncounter(MUSPAH)
                .combatBossNpcIndex(31)
                .build(),
            tripCfg);
        assertEquals(State.RECORDING, tripSm.getState());
        assertTrue(secondKill.isEmpty());
    }

    @Test
    public void testLogoutOrShutdownResetsToIdleAndEmitsAppropriateAction()
    {
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);

        // From IDLE -> empty
        BossFightStateMachine idleSm = new BossFightStateMachine();
        assertTrue(idleSm.onLogoutOrShutdown(1_000L, cfg).isEmpty());
        assertEquals(State.IDLE, idleSm.getState());

        // From ARMED_BUFFERING -> STOP_BUFFER
        BossFightStateMachine bufferSm = new BossFightStateMachine();
        bufferSm.onTick(baseSignals(1_000L, 4405).regionEncounter(VARDORVIS).build(), cfg);
        assertEquals(State.ARMED_BUFFERING, bufferSm.getState());
        List<Action> stopBuf = bufferSm.onLogoutOrShutdown(2_000L, cfg);
        assertEquals(State.IDLE, bufferSm.getState());
        assertEquals(1, stopBuf.size());
        assertEquals(ActionType.STOP_BUFFER, stopBuf.get(0).getType());

        // From RECORDING -> FINISH_RECORDING
        BossFightStateMachine recSm = new BossFightStateMachine();
        recSm.onTick(
            baseSignals(1_000L, 4405)
                .regionEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(3)
                .build(),
            cfg);
        assertEquals(State.RECORDING, recSm.getState());
        List<Action> finish = recSm.onLogoutOrShutdown(10_000L, cfg);
        assertEquals(State.IDLE, recSm.getState());
        assertEquals(1, finish.size());
        assertEquals(ActionType.FINISH_RECORDING, finish.get(0).getType());
        assertEquals("Vardorvis", finish.get(0).getEncounterName());
        assertFalse(finish.get(0).isDiscard());
    }

    @Test
    public void testUnrelatedKcIgnoredInSingleKillModeButUmbrellaBossAccepted()
    {
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);

        BossFightStateMachine singleSm = new BossFightStateMachine();
        singleSm.onTick(
            baseSignals(1_000L, 4405)
                .regionEncounter(VARDORVIS)
                .combatBossEncounter(VARDORVIS)
                .combatBossNpcIndex(10)
                .build(),
            cfg);
        assertEquals(State.RECORDING, singleSm.getState());

        singleSm.onBossKillChatMessage(5_000L, "Zulrah", cfg);
        assertEquals(State.RECORDING, singleSm.getState());

        singleSm.onBossKillChatMessage(6_000L, "Vardorvis", cfg);
        assertEquals(State.POST_FIGHT_TAIL, singleSm.getState());
        assertEquals(Outcome.KILL, singleSm.getPendingOutcome());

        EncounterInfo dks = new EncounterInfo("Dagannoth Kings", false, false, false);
        BossFightStateMachine dksSm = new BossFightStateMachine();
        dksSm.onTick(
            baseSignals(1_000L, 11589)
                .regionEncounter(dks)
                .combatBossEncounter(dks)
                .combatBossNpcIndex(20)
                .build(),
            cfg);
        dksSm.onBossKillChatMessage(5_000L, "Dagannoth Supreme", cfg);
        assertEquals(State.POST_FIGHT_TAIL, dksSm.getState());
        assertEquals(Outcome.KILL, dksSm.getPendingOutcome());
    }

    @Test
    public void testContinuousDoomDelvesStayOneRecordingAcrossRegionsAndForms()
    {
        BossFightStateMachine sm = new BossFightStateMachine();
        ConfigSnapshot cfg = defaultConfig(RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS);
        EncounterInfo doom = new EncounterInfo("Doom of Mokhaiotl", true, false, true);

        // Delve 1 starts automatically in region 5269
        List<Action> start = sm.onTick(
            baseSignals(1_000L, 5269)
                .regionEncounter(doom)
                .nearbyBossEncounter(doom)
                .combatBossEncounter(doom)
                .combatBossNpcIndex(100)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(sm.isActiveContinuousRun());
        assertEquals(1, start.size());
        assertEquals(ActionType.START_RECORDING, start.get(0).getType());

        // Delve 1 boss death does NOT end continuous delve recording
        sm.onTrackedBossDeath(30_000L, 100, "Doom of Mokhaiotl", cfg);
        assertEquals(State.RECORDING, sm.getState());

        // Transition to Delve 2-4 region 13668 + Shielded form transform
        List<Action> delve2 = sm.onTick(
            baseSignals(35_000L, 13668)
                .regionEncounter(doom)
                .nearbyBossEncounter(doom)
                .combatBossEncounter(doom)
                .combatBossNpcIndex(101)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(delve2.isEmpty());

        sm.onTrackedBossDeath(80_000L, 101, "Doom of Mokhaiotl (Shielded)", cfg);
        assertEquals(State.RECORDING, sm.getState());

        // Hypothetical unknown Delve 5 region ID with Doom NPC still present -> stays RECORDING
        List<Action> unknownRegion = sm.onTick(
            baseSignals(90_000L, 14999)
                .nearbyBossEncounter(doom)
                .combatBossEncounter(doom)
                .combatBossNpcIndex(102)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(unknownRegion.isEmpty());

        // Brief 1-tick loading gap leaves state machine recording, 2 ticks enters tail
        List<Action> gap1 = sm.onTick(baseSignals(91_000L, 14999).build(), cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(gap1.isEmpty());
        sm.onTick(baseSignals(91_600L, 14999).build(), cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        assertEquals(Outcome.ESCAPE, sm.getPendingOutcome());

        // Re-entering next delve before tail ends resumes the SAME recording
        List<Action> resume = sm.onTick(
            baseSignals(92_000L, 13668)
                .regionEncounter(doom)
                .nearbyBossEncounter(doom)
                .build(),
            cfg);
        assertEquals(State.RECORDING, sm.getState());
        assertTrue(resume.isEmpty());

        // Teleporting out for good finishes as single recording
        sm.onTick(baseSignals(100_000L, 12850).build(), cfg);
        sm.onTick(baseSignals(100_600L, 12850).build(), cfg);
        assertEquals(State.POST_FIGHT_TAIL, sm.getState());
        List<Action> finished = sm.onTick(baseSignals(103_000L, 12850).build(), cfg);
        assertEquals(1, finished.size());
        assertEquals(ActionType.FINISH_RECORDING, finished.get(0).getType());
        assertEquals("Doom of Mokhaiotl", finished.get(0).getEncounterName());
    }
}
