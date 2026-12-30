package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Builder;
import lombok.Getter;
import lombok.Value;
import net.runelite.client.plugins.microbot.bossrecorder.BossEncounterRegistry.EncounterInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure, deterministic state machine governing pre-roll buffering, boss recording start,
 * multi-phase resume protection, raid/wave continuity, discard rules, and graceful completion.
 */
public class BossFightStateMachine
{
    public enum State
    {
        IDLE,
        ARMED_BUFFERING,
        RECORDING,
        POST_FIGHT_TAIL
    }

    public enum Outcome
    {
        KILL("kill"),
        CLEAR("clear"),
        DEATH("death"),
        ESCAPE("escape"),
        END("end"),
        MANUAL("manual");

        @Getter
        private final String fileToken;

        Outcome(String fileToken)
        {
            this.fileToken = fileToken;
        }
    }

    public enum ActionType
    {
        START_BUFFER,
        STOP_BUFFER,
        START_RECORDING,
        FINISH_RECORDING
    }

    @Value
    public static class Action
    {
        ActionType type;
        String encounterName;
        boolean flushPreRoll;
        Outcome outcome;
        boolean discard;

        public static Action startBuffer()
        {
            return new Action(ActionType.START_BUFFER, null, false, null, false);
        }

        public static Action stopBuffer()
        {
            return new Action(ActionType.STOP_BUFFER, null, false, null, false);
        }

        public static Action startRecording(String encounterName, boolean flushPreRoll)
        {
            return new Action(ActionType.START_RECORDING, encounterName, flushPreRoll, null, false);
        }

        public static Action finishRecording(String encounterName, Outcome outcome, boolean discard)
        {
            return new Action(ActionType.FINISH_RECORDING, encounterName, false, outcome, discard);
        }
    }

    @Value
    @Builder
    public static class TickSignals
    {
        long nowMs;
        int templateRegionId;
        boolean inCoxRaid;
        boolean coxStarted;
        boolean inTobRaid;
        boolean inToaVault;
        EncounterInfo regionEncounter;
        EncounterInfo nearbyBossEncounter;
        EncounterInfo combatBossEncounter;
        int combatBossNpcIndex;
        boolean playerInCombatWithTrackedBoss;
        boolean trackedBossPresentAndAlive;
        boolean playerAlive;
    }

    @Value
    public static class ConfigSnapshot
    {
        RecordingSplitMode recordMode;
        int preRollSeconds;
        int postFightTailSeconds;
        int outOfCombatTimeoutSeconds;
        int minRecordingSeconds;
    }

    private static final int EXIT_ZONE_CONFIRM_TICKS = 3;
    private static final int LEAVE_RECORDING_CONFIRM_TICKS = 2;

    @Getter
    private State state = State.IDLE;
    @Getter
    private String activeEncounterName;
    @Getter
    private boolean activeContinuousRun;
    @Getter
    private boolean manualSession;
    @Getter
    private long recordingStartMs;
    @Getter
    private Outcome pendingOutcome;

    private int initialRegionId = -1;
    private int trackedBossNpcIndex = -1;
    private long lastCombatMs;
    private long tailEndMs;
    private boolean killConfirmed;
    private boolean clearConfirmed;
    private boolean playerDied;
    private int outsideZoneTicks;
    private int leftEncounterTicks;

    public List<Action> onTick(TickSignals signals, ConfigSnapshot config)
    {
        List<Action> actions = new ArrayList<>();
        long nowMs = signals.getNowMs();
        boolean preRollEnabled = config.getPreRollSeconds() > 0;
        boolean inBufferZone = signals.getRegionEncounter() != null || signals.getNearbyBossEncounter() != null;

        if (state == State.IDLE)
        {
            EncounterInfo startEncounter = selectAutoStartEncounter(signals, config.getRecordMode());
            if (startEncounter != null)
            {
                beginRecording(actions, signals, config, startEncounter, false, false);
                return actions;
            }
            if (preRollEnabled && inBufferZone)
            {
                state = State.ARMED_BUFFERING;
                outsideZoneTicks = 0;
                actions.add(Action.startBuffer());
            }
            return actions;
        }

        if (state == State.ARMED_BUFFERING)
        {
            EncounterInfo startEncounter = selectAutoStartEncounter(signals, config.getRecordMode());
            if (startEncounter != null)
            {
                beginRecording(actions, signals, config, startEncounter, false, preRollEnabled);
                return actions;
            }
            if (!preRollEnabled)
            {
                state = State.IDLE;
                outsideZoneTicks = 0;
                actions.add(Action.stopBuffer());
                return actions;
            }
            if (inBufferZone)
            {
                outsideZoneTicks = 0;
            }
            else
            {
                outsideZoneTicks++;
                if (outsideZoneTicks >= EXIT_ZONE_CONFIRM_TICKS)
                {
                    state = State.IDLE;
                    outsideZoneTicks = 0;
                    actions.add(Action.stopBuffer());
                }
            }
            return actions;
        }

        if (state == State.RECORDING)
        {
            if (manualSession)
            {
                return actions;
            }

            if (signals.getCombatBossEncounter() != null || signals.isPlayerInCombatWithTrackedBoss())
            {
                lastCombatMs = nowMs;
                if (signals.getCombatBossNpcIndex() >= 0 && signals.getCombatBossEncounter() != null
                    && signals.getCombatBossEncounter().getCanonicalName().equals(activeEncounterName))
                {
                    trackedBossNpcIndex = signals.getCombatBossNpcIndex();
                }
            }

            if (activeContinuousRun)
            {
                if (signals.isInToaVault())
                {
                    onRaidOrWaveClear(nowMs, config);
                    return actions;
                }
                boolean stillInSameRun =
                    (signals.getRegionEncounter() != null
                        && signals.getRegionEncounter().getCanonicalName().equals(activeEncounterName))
                        || (signals.getNearbyBossEncounter() != null
                            && signals.getNearbyBossEncounter().getCanonicalName().equals(activeEncounterName))
                        || (signals.getCombatBossEncounter() != null
                            && signals.getCombatBossEncounter().getCanonicalName().equals(activeEncounterName))
                        || ("Chambers of Xeric".equals(activeEncounterName) && signals.isInCoxRaid())
                        || ("Theatre of Blood".equals(activeEncounterName) && signals.isInTobRaid());
                if (stillInSameRun)
                {
                    leftEncounterTicks = 0;
                }
                else
                {
                    leftEncounterTicks++;
                    if (leftEncounterTicks >= LEAVE_RECORDING_CONFIRM_TICKS)
                    {
                        Outcome outcome = playerDied ? Outcome.DEATH : (clearConfirmed ? Outcome.CLEAR : Outcome.ESCAPE);
                        enterTail(nowMs, Math.min(2, config.getPostFightTailSeconds()), outcome);
                        return actions;
                    }
                }
                return actions;
            }

            // Single-kill or continuous-trip recording
            boolean regionChanged = initialRegionId != -1 && signals.getTemplateRegionId() != initialRegionId;
            boolean noBossAround = signals.getNearbyBossEncounter() == null && signals.getCombatBossEncounter() == null;
            if (regionChanged && noBossAround)
            {
                leftEncounterTicks++;
                if (leftEncounterTicks >= LEAVE_RECORDING_CONFIRM_TICKS)
                {
                    Outcome outcome = resolveDefaultOutcome();
                    enterTail(nowMs, Math.min(2, config.getPostFightTailSeconds()), outcome);
                    return actions;
                }
            }
            else
            {
                leftEncounterTicks = 0;
            }

            long idleMs = nowMs - lastCombatMs;
            if (idleMs >= config.getOutOfCombatTimeoutSeconds() * 1000L)
            {
                Outcome outcome = playerDied ? Outcome.DEATH : (killConfirmed ? Outcome.KILL : Outcome.END);
                finalizeRecording(actions, signals, config, outcome);
            }
            return actions;
        }

        if (state == State.POST_FIGHT_TAIL)
        {
            // Continuous raid/delve loading-gap resume protection
            if (!manualSession && !killConfirmed && !clearConfirmed && !playerDied && activeContinuousRun)
            {
                boolean continuousMatch =
                    (signals.getRegionEncounter() != null
                        && signals.getRegionEncounter().getCanonicalName().equals(activeEncounterName))
                        || (signals.getNearbyBossEncounter() != null
                            && signals.getNearbyBossEncounter().getCanonicalName().equals(activeEncounterName))
                        || (signals.getCombatBossEncounter() != null
                            && signals.getCombatBossEncounter().getCanonicalName().equals(activeEncounterName))
                        || ("Chambers of Xeric".equals(activeEncounterName) && signals.isInCoxRaid())
                        || ("Theatre of Blood".equals(activeEncounterName) && signals.isInTobRaid());
                if (continuousMatch)
                {
                    state = State.RECORDING;
                    pendingOutcome = null;
                    lastCombatMs = nowMs;
                    leftEncounterTicks = 0;
                    if (signals.getCombatBossNpcIndex() >= 0 && signals.getCombatBossEncounter() != null
                        && signals.getCombatBossEncounter().getCanonicalName().equals(activeEncounterName))
                    {
                        trackedBossNpcIndex = signals.getCombatBossNpcIndex();
                    }
                    return actions;
                }
            }

            // Multi-phase boss / continuous-trip resume protection
            if (!manualSession && !killConfirmed && !clearConfirmed && !playerDied
                && signals.getCombatBossEncounter() != null)
            {
                boolean sameBoss = signals.getCombatBossEncounter().getCanonicalName().equals(activeEncounterName);
                boolean tripResume = config.getRecordMode() == RecordingSplitMode.CONTINUOUS_TRIP;
                if (sameBoss || tripResume)
                {
                    state = State.RECORDING;
                    pendingOutcome = null;
                    lastCombatMs = nowMs;
                    leftEncounterTicks = 0;
                    if (signals.getCombatBossNpcIndex() >= 0)
                    {
                        trackedBossNpcIndex = signals.getCombatBossNpcIndex();
                    }
                    if (tripResume && !sameBoss)
                    {
                        activeEncounterName = signals.getCombatBossEncounter().getCanonicalName();
                    }
                    return actions;
                }
            }

            if (nowMs >= tailEndMs)
            {
                Outcome outcome = pendingOutcome != null ? pendingOutcome : resolveDefaultOutcome();
                finalizeRecording(actions, signals, config, outcome);
            }
        }

        return actions;
    }

    public List<Action> toggleManualRecording(long nowMs, String fallbackEncounterName, ConfigSnapshot config)
    {
        if (state == State.RECORDING || state == State.POST_FIGHT_TAIL)
        {
            String name = activeEncounterName != null ? activeEncounterName : "Manual";
            Outcome outcome = manualSession ? Outcome.MANUAL : resolveDefaultOutcome();
            boolean discard = false;
            resetState();
            return Collections.singletonList(Action.finishRecording(name, outcome, discard));
        }

        boolean flushPreRoll = state == State.ARMED_BUFFERING && config.getPreRollSeconds() > 0;
        String encounter = (fallbackEncounterName == null || fallbackEncounterName.trim().isEmpty())
            ? "Manual"
            : fallbackEncounterName.trim();
        state = State.RECORDING;
        activeEncounterName = encounter;
        activeContinuousRun = false;
        manualSession = true;
        recordingStartMs = nowMs;
        lastCombatMs = nowMs;
        pendingOutcome = null;
        killConfirmed = false;
        clearConfirmed = false;
        playerDied = false;
        outsideZoneTicks = 0;
        leftEncounterTicks = 0;
        trackedBossNpcIndex = -1;
        initialRegionId = -1;
        return Collections.singletonList(Action.startRecording(encounter, flushPreRoll));
    }

    public void onPlayerDeath(long nowMs, ConfigSnapshot config)
    {
        if (state != State.RECORDING && state != State.POST_FIGHT_TAIL)
        {
            return;
        }
        playerDied = true;
        if (!manualSession)
        {
            enterTail(nowMs, config.getPostFightTailSeconds(), Outcome.DEATH);
        }
    }

    public void onTrackedBossDeath(long nowMs, int npcIndex, String bossName, ConfigSnapshot config)
    {
        if (state != State.RECORDING && state != State.POST_FIGHT_TAIL)
        {
            return;
        }
        boolean matchesIndex = trackedBossNpcIndex >= 0 && npcIndex == trackedBossNpcIndex;
        boolean matchesName = bossName != null && activeEncounterName != null
            && BossEncounterRegistry.normalize(bossName).equals(BossEncounterRegistry.normalize(activeEncounterName));
        if (!matchesIndex && !matchesName)
        {
            return;
        }
        if (manualSession || activeContinuousRun || config.getRecordMode() == RecordingSplitMode.CONTINUOUS_TRIP)
        {
            return;
        }
        enterTail(nowMs, config.getPostFightTailSeconds(), playerDied ? Outcome.DEATH : Outcome.KILL);
    }

    private static final java.util.Set<String> MULTI_BOSS_UMBRELLA_NAMES = java.util.Set.of(
        "dagannoth kings",
        "barrows",
        "grotesque guardians",
        "the royal titans",
        "moons of peril"
    );

    public void onBossKillChatMessage(long nowMs, String parsedBossName, ConfigSnapshot config)
    {
        if (state != State.RECORDING && state != State.POST_FIGHT_TAIL)
        {
            return;
        }
        if (activeEncounterName != null && parsedBossName != null)
        {
            String activeNorm = BossEncounterRegistry.normalize(activeEncounterName);
            String parsedNorm = BossEncounterRegistry.normalize(parsedBossName);
            if (!activeNorm.isEmpty() && !parsedNorm.isEmpty()
                && !activeNorm.equals(parsedNorm)
                && !parsedNorm.contains(activeNorm)
                && !activeNorm.contains(parsedNorm)
                && !MULTI_BOSS_UMBRELLA_NAMES.contains(activeNorm))
            {
                return;
            }
        }
        killConfirmed = true;
        if (manualSession || activeContinuousRun || config.getRecordMode() == RecordingSplitMode.CONTINUOUS_TRIP)
        {
            return;
        }
        Outcome outcome = playerDied ? Outcome.DEATH : Outcome.KILL;
        if (state == State.RECORDING)
        {
            enterTail(nowMs, config.getPostFightTailSeconds(), outcome);
        }
        else
        {
            pendingOutcome = outcome;
        }
    }

    public void onRaidOrWaveClear(long nowMs, ConfigSnapshot config)
    {
        if (state != State.RECORDING && state != State.POST_FIGHT_TAIL)
        {
            return;
        }
        clearConfirmed = true;
        if (manualSession)
        {
            return;
        }
        enterTail(nowMs, config.getPostFightTailSeconds(), playerDied ? Outcome.DEATH : Outcome.CLEAR);
    }

    public List<Action> onLogoutOrShutdown(long nowMs, ConfigSnapshot config)
    {
        if (state == State.RECORDING || state == State.POST_FIGHT_TAIL)
        {
            String name = activeEncounterName != null ? activeEncounterName : "Boss";
            Outcome outcome = manualSession ? Outcome.MANUAL
                : (pendingOutcome != null ? pendingOutcome : resolveDefaultOutcome());
            boolean discard = shouldDiscard(nowMs, outcome, config);
            resetState();
            return Collections.singletonList(Action.finishRecording(name, outcome, discard));
        }
        if (state == State.ARMED_BUFFERING)
        {
            resetState();
            return Collections.singletonList(Action.stopBuffer());
        }
        resetState();
        return Collections.emptyList();
    }

    private EncounterInfo selectAutoStartEncounter(TickSignals signals, RecordingSplitMode mode)
    {
        if (mode == RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS)
        {
            EncounterInfo region = signals.getRegionEncounter();
            if (region != null && region.isContinuousRun())
            {
                boolean triggered = region.isAutoStartOnRegionEntry()
                    || (signals.isInCoxRaid() && signals.isCoxStarted())
                    || signals.isInTobRaid()
                    || signals.getCombatBossEncounter() != null;
                if (triggered)
                {
                    return region;
                }
            }
        }
        return signals.getCombatBossEncounter();
    }

    private void beginRecording(
        List<Action> actions,
        TickSignals signals,
        ConfigSnapshot config,
        EncounterInfo encounter,
        boolean manual,
        boolean flushPreRoll)
    {
        state = State.RECORDING;
        activeEncounterName = encounter.getCanonicalName();
        activeContinuousRun = config.getRecordMode() == RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS
            && encounter.isContinuousRun();
        manualSession = manual;
        recordingStartMs = signals.getNowMs();
        lastCombatMs = signals.getNowMs();
        initialRegionId = signals.getTemplateRegionId();
        trackedBossNpcIndex = signals.getCombatBossNpcIndex();
        pendingOutcome = null;
        killConfirmed = false;
        clearConfirmed = false;
        playerDied = false;
        outsideZoneTicks = 0;
        leftEncounterTicks = 0;
        actions.add(Action.startRecording(activeEncounterName, flushPreRoll));
    }

    private void enterTail(long nowMs, int tailSeconds, Outcome outcome)
    {
        state = State.POST_FIGHT_TAIL;
        pendingOutcome = outcome;
        tailEndMs = nowMs + Math.max(0, tailSeconds) * 1000L;
    }

    private Outcome resolveDefaultOutcome()
    {
        if (playerDied)
        {
            return Outcome.DEATH;
        }
        if (clearConfirmed)
        {
            return Outcome.CLEAR;
        }
        if (killConfirmed)
        {
            return Outcome.KILL;
        }
        return Outcome.ESCAPE;
    }

    private boolean shouldDiscard(long nowMs, Outcome outcome, ConfigSnapshot config)
    {
        if (manualSession || outcome == Outcome.KILL || outcome == Outcome.CLEAR || outcome == Outcome.DEATH)
        {
            return false;
        }
        double durationSec = (nowMs - recordingStartMs) / 1000.0;
        return durationSec < config.getMinRecordingSeconds();
    }

    private void finalizeRecording(
        List<Action> actions,
        TickSignals signals,
        ConfigSnapshot config,
        Outcome outcome)
    {
        String name = activeEncounterName != null ? activeEncounterName : "Boss";
        boolean discard = shouldDiscard(signals.getNowMs(), outcome, config);
        resetState();
        actions.add(Action.finishRecording(name, outcome, discard));

        boolean inBufferZone = signals.getRegionEncounter() != null || signals.getNearbyBossEncounter() != null;
        if (config.getPreRollSeconds() > 0 && inBufferZone)
        {
            state = State.ARMED_BUFFERING;
            outsideZoneTicks = 0;
            actions.add(Action.startBuffer());
        }
    }

    private void resetState()
    {
        state = State.IDLE;
        activeEncounterName = null;
        activeContinuousRun = false;
        manualSession = false;
        recordingStartMs = 0L;
        lastCombatMs = 0L;
        tailEndMs = 0L;
        pendingOutcome = null;
        initialRegionId = -1;
        trackedBossNpcIndex = -1;
        killConfirmed = false;
        clearConfirmed = false;
        playerDied = false;
        outsideZoneTicks = 0;
        leftEncounterTicks = 0;
    }
}
