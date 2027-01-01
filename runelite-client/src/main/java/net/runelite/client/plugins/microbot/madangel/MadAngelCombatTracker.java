package net.runelite.client.plugins.microbot.madangel;

import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Pure encounter state machine for Mad Angel tracking both Post-Quest (755 HP) and Quest (565 HP)
 * variants, 3-auto special cadence, enrage transitions, exact-tick Smite parry scheduling (with
 * reset-between-strikes for enraged triple Smite), Sweep chains, Blast bounces, punish buffs,
 * and Combat Achievement trackers.
 */
public class MadAngelCombatTracker
{
    public static final int AUTOS_PER_SPECIAL = 3;
    public static final int SWEEP_NORMAL_CLEAVES = 4;
    public static final int SWEEP_ENRAGED_CLEAVES = 6;
    public static final int SWEEP_NORMAL_WINDUP_TICKS = 6;
    public static final int SWEEP_ENRAGED_WINDUP_TICKS = 4;
    public static final int SMITE_INITIAL_STRIKE_OFFSET_TICKS = 4;
    public static final int SMITE_ENRAGED_STRIKE_2_DELTA_TICKS = 4;
    public static final int SMITE_ENRAGED_STRIKE_3_DELTA_TICKS = 2;
    public static final int SWEEP_PUNISH_DURATION_TICKS = 6;
    public static final int SMITE_MAX_HIT_DURATION_TICKS = 8;
    public static final int BLAST_DURATION_TICKS = 20;
    public static final int BLAST_MAX_BOUNCES = 3;
    public static final int SPEC_CONSUMPTION_DROP_THRESHOLD = 200;

    public enum BossVariant
    {
        NONE(0, 0),
        POST_QUEST(MadAngelIds.POST_QUEST_MAX_HP, MadAngelIds.POST_QUEST_ENRAGE_HP),
        QUEST(MadAngelIds.QUEST_MAX_HP, MadAngelIds.QUEST_ENRAGE_HP);

        @Getter
        private final int maxHp;
        @Getter
        private final int enrageHp;

        BossVariant(int maxHp, int enrageHp)
        {
            this.maxHp = maxHp;
            this.enrageHp = enrageHp;
        }
    }

    public enum ActiveSpecial
    {
        NONE,
        SWEEP,
        BLAST,
        SMITE
    }

    public enum OverheadDecision
    {
        NONE,
        PROTECT_MELEE,
        PROTECT_MAGIC_PARRY_NOW,
        PROTECT_MAGIC_CAMP,
        PROTECT_MAGIC_BLAST_FALLBACK,
        RESET_MAGIC_OFF_FOR_NEXT_PARRY
    }

    public enum TargetWeaponRole
    {
        MAIN,
        SPEC_SMITE_PUNISH,
        SPEC_SWEEP_PUNISH,
        FAST_ENRAGED_SWEEP
    }

    @Getter
    private BossVariant variant = BossVariant.NONE;
    @Getter
    private ActiveSpecial activeSpecial = ActiveSpecial.NONE;
    @Getter
    private boolean fightActive;
    @Getter
    private boolean bossDying;
    @Getter
    private boolean enraged;
    @Getter
    private int enrageComboRemaining;
    @Getter
    private int lastKnownHp = -1;

    @Getter
    private int autosSinceLastSpecial;
    private int lastMeleeAutoTick = Integer.MIN_VALUE;

    // Sweep state
    @Getter
    private int sweepCleaveIndex;
    @Getter
    private int sweepTotalCleaves;
    @Getter
    private int sweepHitTick = Integer.MIN_VALUE;
    @Getter
    private MadAngelArenaSolver.SweepSide activeCleavedSide;
    @Getter
    private MadAngelArenaSolver.SweepZoneSolution currentSweepZones;
    private int lastSweepEventTick = Integer.MIN_VALUE;
    private int lastSweepAnimId = -1;

    // Smite state
    private final List<Integer> smiteStrikeTicks = new ArrayList<>(3);
    @Getter
    private volatile int smiteStrikeIndex;
    @Getter
    private volatile int smiteAnchorTick = Integer.MIN_VALUE;
    private boolean smiteAnchorFromSpotanim;
    private boolean magicActiveBeforeStrikeTick;
    private int lastImpactResyncTick = Integer.MIN_VALUE;

    // Blast state
    @Getter
    private WorldPoint blastTargetTile;
    @Getter
    private int blastImpactTick = Integer.MIN_VALUE;
    @Getter
    private int blastActiveUntilTick = Integer.MIN_VALUE;
    @Getter
    private int blastBounceIndex;
    private boolean juggleAttackedSinceLastBounce;

    // Punish buffs
    @Getter
    private int sweepPunishBuffUntilTick = Integer.MIN_VALUE;
    private int sweepPunishGrantedTick = Integer.MIN_VALUE;
    @Getter
    private int smiteMaxHitBuffUntilTick = Integer.MIN_VALUE;
    private int smiteMaxHitGrantedTick = Integer.MIN_VALUE;

    // CA / Session trackers
    @Getter
    private int enragedSweepPunishStreak;
    @Getter
    private int enragedSmiteParryStreak;
    @Getter
    private int enragedBlastJuggleCount;
    @Getter
    private boolean perfectEligible = true;
    @Getter
    private int sessionKillsWithoutLeavingArena;
    private long arenaSessionStartMs = -1L;
    private int speedRunnerKills;
    @Getter
    private long speedRunnerElapsedSeconds;

    public List<Integer> getSmiteStrikeTicks()
    {
        synchronized (smiteStrikeTicks)
        {
            return Collections.unmodifiableList(new ArrayList<>(smiteStrikeTicks));
        }
    }

    public void resetEncounter()
    {
        activeSpecial = ActiveSpecial.NONE;
        fightActive = false;
        bossDying = false;
        enraged = false;
        enrageComboRemaining = 0;
        lastKnownHp = -1;
        autosSinceLastSpecial = 0;
        lastMeleeAutoTick = Integer.MIN_VALUE;

        clearSweepState();
        clearSmiteState();
        clearBlastState();

        sweepPunishBuffUntilTick = Integer.MIN_VALUE;
        sweepPunishGrantedTick = Integer.MIN_VALUE;
        smiteMaxHitBuffUntilTick = Integer.MIN_VALUE;
        smiteMaxHitGrantedTick = Integer.MIN_VALUE;

        enragedSweepPunishStreak = 0;
        enragedSmiteParryStreak = 0;
        enragedBlastJuggleCount = 0;
        perfectEligible = true;
    }

    public void resetArenaSession()
    {
        resetEncounter();
        variant = BossVariant.NONE;
        sessionKillsWithoutLeavingArena = 0;
        arenaSessionStartMs = -1L;
        speedRunnerKills = 0;
        speedRunnerElapsedSeconds = 0L;
    }

    public void onArenaEntered(long nowMs)
    {
        if (arenaSessionStartMs < 0L)
        {
            arenaSessionStartMs = nowMs;
            speedRunnerKills = 0;
            speedRunnerElapsedSeconds = 0L;
        }
    }

    public void onBossSpawnedOrSeen(int npcId, int estimatedHp, int currentTick)
    {
        if (MadAngelIds.AWAKE_POST_QUEST_NPC_IDS.contains(npcId))
        {
            variant = BossVariant.POST_QUEST;
            fightActive = true;
            bossDying = false;
        }
        else if (MadAngelIds.AWAKE_QUEST_NPC_IDS.contains(npcId))
        {
            variant = BossVariant.QUEST;
            fightActive = true;
            bossDying = false;
        }
        else if (MadAngelIds.DEAD_BOSS_NPC_IDS.contains(npcId))
        {
            fightActive = false;
            bossDying = true;
            activeSpecial = ActiveSpecial.NONE;
            clearSweepState();
            clearSmiteState();
            clearBlastState();
        }
        else if (MadAngelIds.DORMANT_WAKE_NPC_IDS.contains(npcId))
        {
            fightActive = false;
            bossDying = false;
            activeSpecial = ActiveSpecial.NONE;
            clearSweepState();
            clearSmiteState();
            clearBlastState();
        }
        else if (MadAngelIds.DORMANT_BOSS_NPC_IDS.contains(npcId))
        {
            fightActive = false;
            activeSpecial = ActiveSpecial.NONE;
            clearSweepState();
            clearSmiteState();
            clearBlastState();
        }
        if (estimatedHp >= 0)
        {
            onBossHpUpdated(estimatedHp, currentTick);
        }
    }

    public void onBossHpUpdated(int estimatedHp, int currentTick)
    {
        if (estimatedHp < 0)
        {
            return;
        }
        lastKnownHp = estimatedHp;
        if (estimatedHp == 0 && fightActive)
        {
            bossDying = true;
        }
    }

    public boolean isEnrageImminent()
    {
        return fightActive && !enraged && variant != BossVariant.NONE
                && lastKnownHp > 0 && lastKnownHp <= variant.getEnrageHp();
    }

    public double getBossHpPercent()
    {
        if (variant == BossVariant.NONE || variant.getMaxHp() <= 0 || lastKnownHp < 0)
        {
            return 100.0;
        }
        return Math.max(0.0, Math.min(100.0, (lastKnownHp * 100.0) / variant.getMaxHp()));
    }

    public void onBossOverheadText(String text, int currentTick)
    {
        if (text != null && text.contains("..."))
        {
            if (!enraged)
            {
                enraged = true;
                enrageComboRemaining = 3;
            }
        }
    }

    public void onBossKilled(long nowMs)
    {
        if (bossDying && !fightActive)
        {
            return;
        }
        fightActive = false;
        bossDying = true;
        activeSpecial = ActiveSpecial.NONE;
        clearSweepState();
        clearSmiteState();
        clearBlastState();
        sweepPunishBuffUntilTick = Integer.MIN_VALUE;
        smiteMaxHitBuffUntilTick = Integer.MIN_VALUE;

        sessionKillsWithoutLeavingArena++;
        if (arenaSessionStartMs < 0L)
        {
            arenaSessionStartMs = nowMs;
        }
        speedRunnerKills++;
        speedRunnerElapsedSeconds = Math.max(0L, (nowMs - arenaSessionStartMs) / 1000L);
    }

    public void onBossAnimation(
            int animId,
            int currentTick,
            WorldPoint bossSw,
            int bossOrientation,
            WorldPoint playerTile,
            Predicate<WorldPoint> isBlockedWall,
            boolean invertSweepSideMapping)
    {
        if (animId == MadAngelIds.ANIM_DEATH)
        {
            bossDying = true;
            activeSpecial = ActiveSpecial.NONE;
            clearSweepState();
            clearSmiteState();
            clearBlastState();
            return;
        }

        fightActive = true;

        if (animId == MadAngelIds.ANIM_ATTACK_MELEE)
        {
            if (lastMeleeAutoTick == Integer.MIN_VALUE || (currentTick - lastMeleeAutoTick) >= 3)
            {
                autosSinceLastSpecial = Math.min(AUTOS_PER_SPECIAL, autosSinceLastSpecial + 1);
                lastMeleeAutoTick = currentTick;
            }
            return;
        }

        if (MadAngelIds.SWEEP_START_ANIMS.contains(animId))
        {
            if (currentTick == lastSweepEventTick && animId == lastSweepAnimId)
            {
                return;
            }
            lastSweepEventTick = currentTick;
            lastSweepAnimId = animId;

            boolean isEnragedAnim = MadAngelIds.SWEEP_ENRAGED_ANIMS.contains(animId);
            if (isEnragedAnim)
            {
                enraged = true;
            }
            if (enrageComboRemaining > 0)
            {
                enrageComboRemaining--;
            }

            activeSpecial = ActiveSpecial.SWEEP;
            autosSinceLastSpecial = 0;
            clearSmiteState();
            clearBlastState();

            sweepTotalCleaves = enraged ? SWEEP_ENRAGED_CLEAVES : SWEEP_NORMAL_CLEAVES;
            sweepCleaveIndex = 1;
            int windup = enraged ? SWEEP_ENRAGED_WINDUP_TICKS : SWEEP_NORMAL_WINDUP_TICKS;
            sweepHitTick = currentTick + windup;

            MadAngelArenaSolver.CardinalFacing facing = MadAngelArenaSolver.snapOrientation(bossOrientation);
            boolean animIndicatesRight = MadAngelIds.SWEEP_RIGHT_START_ANIMS.contains(animId);
            activeCleavedSide = MadAngelArenaSolver.resolveInitialCleavedSide(
                    bossSw, facing, playerTile, animIndicatesRight, invertSweepSideMapping);
            currentSweepZones = MadAngelArenaSolver.computeSweepZones(
                    bossSw, facing, activeCleavedSide, isBlockedWall);
            return;
        }

        if (MadAngelIds.SWEEP_CHAIN_ANIMS.contains(animId))
        {
            if (currentTick == lastSweepEventTick && animId == lastSweepAnimId)
            {
                return;
            }
            lastSweepEventTick = currentTick;
            lastSweepAnimId = animId;

            if (MadAngelIds.SWEEP_ENRAGED_ANIMS.contains(animId))
            {
                enraged = true;
            }

            if (currentSweepZones != null)
            {
                evaluateCurrentSweepDodge(playerTile, currentTick);
            }

            activeSpecial = ActiveSpecial.SWEEP;
            sweepTotalCleaves = enraged ? SWEEP_ENRAGED_CLEAVES : SWEEP_NORMAL_CLEAVES;
            sweepCleaveIndex = Math.min(sweepTotalCleaves, sweepCleaveIndex + 1);
            int windup = enraged ? SWEEP_ENRAGED_WINDUP_TICKS : SWEEP_NORMAL_WINDUP_TICKS;
            sweepHitTick = currentTick + windup;

            if (activeCleavedSide == null)
            {
                activeCleavedSide = MadAngelArenaSolver.SweepSide.RIGHT;
            }
            else
            {
                activeCleavedSide = activeCleavedSide.opposite();
            }
            MadAngelArenaSolver.CardinalFacing facing = MadAngelArenaSolver.snapOrientation(bossOrientation);
            currentSweepZones = MadAngelArenaSolver.computeSweepZones(
                    bossSw, facing, activeCleavedSide, isBlockedWall);
            return;
        }

        if (MadAngelIds.SWEEP_RESET_ANIMS.contains(animId))
        {
            if (currentSweepZones != null)
            {
                evaluateCurrentSweepDodge(playerTile, currentTick);
            }
            clearSweepState();
            if (activeSpecial == ActiveSpecial.SWEEP)
            {
                activeSpecial = ActiveSpecial.NONE;
            }
            return;
        }

        if (MadAngelIds.SMITE_START_ANIMS.contains(animId))
        {
            if (animId == MadAngelIds.ANIM_ATTACK_SMITE_ENRAGED)
            {
                enraged = true;
            }
            if (enrageComboRemaining > 0)
            {
                enrageComboRemaining--;
            }
            startSmite(currentTick, false);
            return;
        }

        if (animId == MadAngelIds.ANIM_BOMB_THROW)
        {
            if (enrageComboRemaining > 0)
            {
                enrageComboRemaining--;
            }
            activeSpecial = ActiveSpecial.BLAST;
            autosSinceLastSpecial = 0;
            clearSweepState();
            clearSmiteState();
            blastBounceIndex = 0;
            blastActiveUntilTick = currentTick + BLAST_DURATION_TICKS;
            juggleAttackedSinceLastBounce = false;
        }
    }

    public void onBossSpotAnim(int spotAnimId, int currentTick)
    {
        if (spotAnimId == MadAngelIds.SPOT_SMITE || spotAnimId == MadAngelIds.SPOT_SMITE_ENRAGED)
        {
            if (spotAnimId == MadAngelIds.SPOT_SMITE_ENRAGED)
            {
                enraged = true;
            }
            if (activeSpecial != ActiveSpecial.SMITE)
            {
                startSmite(currentTick, true);
            }
            else if (!smiteAnchorFromSpotanim && currentTick == smiteAnchorTick + 1)
            {
                // Wiki anchors 4 ticks after blue electricity VFX first becomes visible
                scheduleSmiteStrikes(currentTick);
                smiteAnchorTick = currentTick;
                smiteAnchorFromSpotanim = true;
            }
            return;
        }

        if (spotAnimId == MadAngelIds.SPOT_SMITE_IMPACT && activeSpecial == ActiveSpecial.SMITE)
        {
            if (lastImpactResyncTick != Integer.MIN_VALUE && (currentTick - lastImpactResyncTick) < 2)
            {
                return;
            }
            synchronized (smiteStrikeTicks)
            {
                if (!enraged || smiteStrikeTicks.isEmpty())
                {
                    return;
                }
                int strike1 = smiteStrikeTicks.get(0);
                int strike2 = smiteStrikeTicks.size() > 1 ? smiteStrikeTicks.get(1) : Integer.MIN_VALUE;
                // Only resync against the expected strike window so a late strike-1 impact cannot corrupt strike 2
                if (Math.abs(currentTick - strike1) <= 1)
                {
                    lastImpactResyncTick = currentTick;
                    smiteStrikeTicks.clear();
                    smiteStrikeTicks.add(currentTick);
                    smiteStrikeTicks.add(currentTick + SMITE_ENRAGED_STRIKE_2_DELTA_TICKS);
                    smiteStrikeTicks.add(currentTick + SMITE_ENRAGED_STRIKE_2_DELTA_TICKS + SMITE_ENRAGED_STRIKE_3_DELTA_TICKS);
                }
                else if (strike2 != Integer.MIN_VALUE && Math.abs(currentTick - strike2) <= 1)
                {
                    lastImpactResyncTick = currentTick;
                    smiteStrikeTicks.clear();
                    smiteStrikeTicks.add(strike1);
                    smiteStrikeTicks.add(currentTick);
                    smiteStrikeTicks.add(currentTick + SMITE_ENRAGED_STRIKE_3_DELTA_TICKS);
                }
            }
        }
    }

    public void onBlastProjectile(WorldPoint targetTile, int remainingCycles, int currentTick)
    {
        if (targetTile == null)
        {
            return;
        }
        activeSpecial = ActiveSpecial.BLAST;
        blastTargetTile = targetTile;
        int ticksRemaining = Math.max(1, (int) Math.ceil(Math.max(1, remainingCycles) / 30.0));
        blastImpactTick = currentTick + ticksRemaining;
        blastActiveUntilTick = Math.max(blastActiveUntilTick, blastImpactTick + 4);
        blastBounceIndex = Math.min(BLAST_MAX_BOUNCES, blastBounceIndex + 1);
        juggleAttackedSinceLastBounce = false;
    }

    public void onGameTick(
            int currentTick,
            boolean magicPrayerActive,
            WorldPoint playerTile,
            MadAngelConfig.SmiteParryMode parryMode,
            int smiteParryTickOffset)
    {
        if (activeSpecial == ActiveSpecial.BLAST && currentTick > blastActiveUntilTick)
        {
            clearBlastState();
            activeSpecial = ActiveSpecial.NONE;
        }

        if (activeSpecial == ActiveSpecial.SWEEP && sweepHitTick != Integer.MIN_VALUE && currentTick > sweepHitTick + 2)
        {
            if (sweepCleaveIndex >= sweepTotalCleaves)
            {
                clearSweepState();
                activeSpecial = ActiveSpecial.NONE;
            }
        }

        if (activeSpecial == ActiveSpecial.SMITE && !smiteStrikeTicks.isEmpty())
        {
            int nextTick = getNextUnresolvedSmiteStrikeTick(smiteParryTickOffset);
            if (nextTick != Integer.MIN_VALUE)
            {
                if (currentTick == nextTick - 1)
                {
                    magicActiveBeforeStrikeTick = magicPrayerActive;
                }
                else if (currentTick >= nextTick)
                {
                    // Exact parry succeeds only if Protect from Magic activates freshly on strike tick
                    boolean parried = magicPrayerActive && !magicActiveBeforeStrikeTick
                            && parryMode != MadAngelConfig.SmiteParryMode.SAFE_CAMP_MAGIC;
                    if (parried)
                    {
                        smiteMaxHitBuffUntilTick = currentTick + SMITE_MAX_HIT_DURATION_TICKS;
                        smiteMaxHitGrantedTick = currentTick;
                        if (enraged)
                        {
                            enragedSmiteParryStreak++;
                        }
                    }
                    else if (!magicPrayerActive)
                    {
                        perfectEligible = false;
                        enragedSmiteParryStreak = 0;
                    }
                    else if (enraged)
                    {
                        enragedSmiteParryStreak = 0;
                    }

                    magicActiveBeforeStrikeTick = false;
                    smiteStrikeIndex++;
                    if (smiteStrikeIndex >= smiteStrikeTicks.size())
                    {
                        clearSmiteState();
                        activeSpecial = ActiveSpecial.NONE;
                    }
                }
            }
        }

        // Check missed Blast tile on impact tick
        if (activeSpecial == ActiveSpecial.BLAST
                && blastImpactTick != Integer.MIN_VALUE
                && currentTick == blastImpactTick)
        {
            if (!MadAngelArenaSolver.isOnBlastBounceTile(playerTile, blastTargetTile))
            {
                perfectEligible = false;
            }
        }
    }

    /**
     * Resolves the desired overhead prayer for the current tick, handling exact-tick Smite parries
     * and mandatory Magic-off resets between enraged triple Smite strikes.
     */
    public OverheadDecision resolveOverheadDecision(
            int currentTick,
            WorldPoint playerTile,
            MadAngelConfig.SmiteParryMode parryMode,
            int smiteParryTickOffset,
            boolean autoPrayMagicOnMissedBlast)
    {
        if (!fightActive || bossDying)
        {
            return OverheadDecision.NONE;
        }

        MadAngelConfig.SmiteParryMode mode = parryMode != null
                ? parryMode
                : MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY;

        if (activeSpecial == ActiveSpecial.SMITE && !smiteStrikeTicks.isEmpty())
        {
            int nextStrike = getNextUnresolvedSmiteStrikeTick(smiteParryTickOffset);
            if (nextStrike != Integer.MIN_VALUE)
            {
                if (mode == MadAngelConfig.SmiteParryMode.SAFE_CAMP_MAGIC)
                {
                    return OverheadDecision.PROTECT_MAGIC_CAMP;
                }
                if (mode == MadAngelConfig.SmiteParryMode.EXACT_TICK_PARRY)
                {
                    if (currentTick == nextStrike - 1)
                    {
                        return OverheadDecision.PROTECT_MAGIC_PARRY_NOW;
                    }
                    if (currentTick == nextStrike)
                    {
                        boolean hasMoreStrikes = smiteStrikeIndex + 1 < smiteStrikeTicks.size();
                        return hasMoreStrikes
                                ? OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY
                                : OverheadDecision.PROTECT_MELEE;
                    }
                }
                // Between strikes or MANUAL_VISUAL_ONLY: keep Protect from Melee on
                return OverheadDecision.PROTECT_MELEE;
            }
        }

        if (activeSpecial == ActiveSpecial.BLAST
                && autoPrayMagicOnMissedBlast
                && blastImpactTick != Integer.MIN_VALUE
                && (blastImpactTick - currentTick) <= 1
                && (blastImpactTick - currentTick) >= 0
                && !MadAngelArenaSolver.isOnBlastBounceTile(playerTile, blastTargetTile))
        {
            return OverheadDecision.PROTECT_MAGIC_BLAST_FALLBACK;
        }

        return OverheadDecision.PROTECT_MELEE;
    }

    public int getNextUnresolvedSmiteStrikeTick(int smiteParryTickOffset)
    {
        synchronized (smiteStrikeTicks)
        {
            if (smiteStrikeIndex < 0 || smiteStrikeIndex >= smiteStrikeTicks.size())
            {
                return Integer.MIN_VALUE;
            }
            return smiteStrikeTicks.get(smiteStrikeIndex) + smiteParryTickOffset;
        }
    }

    public int getTicksUntilNextSmiteStrike(int currentTick, int smiteParryTickOffset)
    {
        int next = getNextUnresolvedSmiteStrikeTick(smiteParryTickOffset);
        if (next == Integer.MIN_VALUE)
        {
            return -1;
        }
        return next - currentTick;
    }

    public int getTicksUntilBlastImpact(int currentTick)
    {
        if (activeSpecial != ActiveSpecial.BLAST || blastImpactTick == Integer.MIN_VALUE)
        {
            return -1;
        }
        return blastImpactTick - currentTick;
    }

    public int getTicksUntilSweepHit(int currentTick)
    {
        if (activeSpecial != ActiveSpecial.SWEEP || sweepHitTick == Integer.MIN_VALUE)
        {
            return -1;
        }
        return sweepHitTick - currentTick;
    }

    public boolean isSweepPunishBuffActive(int currentTick)
    {
        return sweepPunishBuffUntilTick != Integer.MIN_VALUE && currentTick <= sweepPunishBuffUntilTick;
    }

    public boolean isSmiteMaxHitBuffActive(int currentTick)
    {
        return smiteMaxHitBuffUntilTick != Integer.MIN_VALUE && currentTick <= smiteMaxHitBuffUntilTick;
    }

    public TargetWeaponRole resolveTargetWeaponRole(
            int currentTick,
            int specEnergy,
            int requiredSpecEnergy,
            boolean autoSwitchSpecOnSmitePunish,
            boolean autoSwitchSpecOnSweepPunish,
            boolean autoSwitchFastSweepInEnrage)
    {
        if (isSmiteMaxHitBuffActive(currentTick) && autoSwitchSpecOnSmitePunish && specEnergy >= requiredSpecEnergy)
        {
            return TargetWeaponRole.SPEC_SMITE_PUNISH;
        }
        if (isSweepPunishBuffActive(currentTick) && autoSwitchSpecOnSweepPunish && specEnergy >= requiredSpecEnergy)
        {
            return TargetWeaponRole.SPEC_SWEEP_PUNISH;
        }
        if (activeSpecial == ActiveSpecial.SWEEP && enraged && autoSwitchFastSweepInEnrage)
        {
            return TargetWeaponRole.FAST_ENRAGED_SWEEP;
        }
        return TargetWeaponRole.MAIN;
    }

    public void onSpecEnergyDropped(int previousEnergy, int newEnergy, int currentTick)
    {
        if (previousEnergy - newEnergy >= SPEC_CONSUMPTION_DROP_THRESHOLD)
        {
            smiteMaxHitBuffUntilTick = Integer.MIN_VALUE;
            sweepPunishBuffUntilTick = Integer.MIN_VALUE;
        }
    }

    public void onLocalPlayerAttackAnimation(int currentTick)
    {
        if (activeSpecial == ActiveSpecial.BLAST && enraged && !juggleAttackedSinceLastBounce)
        {
            juggleAttackedSinceLastBounce = true;
            enragedBlastJuggleCount++;
        }
        if (isSmiteMaxHitBuffActive(currentTick) && currentTick > smiteMaxHitGrantedTick)
        {
            smiteMaxHitBuffUntilTick = Integer.MIN_VALUE;
        }
        if (isSweepPunishBuffActive(currentTick) && currentTick > sweepPunishGrantedTick)
        {
            sweepPunishBuffUntilTick = Integer.MIN_VALUE;
        }
    }

    public int getSpeedRunnerSecondsElapsed(long nowMs)
    {
        if (speedRunnerKills >= MadAngelIds.SPEED_RUNNER_TARGET_KILLS)
        {
            return (int) speedRunnerElapsedSeconds;
        }
        if (arenaSessionStartMs < 0L)
        {
            return 0;
        }
        return (int) Math.max(0L, (nowMs - arenaSessionStartMs) / 1000L);
    }

    public int getSpeedRunnerKills()
    {
        return speedRunnerKills;
    }

    private void startSmite(int currentTick, boolean fromSpotanim)
    {
        activeSpecial = ActiveSpecial.SMITE;
        autosSinceLastSpecial = 0;
        clearSweepState();
        clearBlastState();
        smiteAnchorTick = currentTick;
        smiteAnchorFromSpotanim = fromSpotanim;
        smiteStrikeIndex = 0;
        magicActiveBeforeStrikeTick = false;
        scheduleSmiteStrikes(currentTick);
    }

    private void scheduleSmiteStrikes(int anchorTick)
    {
        synchronized (smiteStrikeTicks)
        {
            smiteStrikeTicks.clear();
            int strike1 = anchorTick + SMITE_INITIAL_STRIKE_OFFSET_TICKS;
            smiteStrikeTicks.add(strike1);
            if (enraged)
            {
                int strike2 = strike1 + SMITE_ENRAGED_STRIKE_2_DELTA_TICKS;
                int strike3 = strike2 + SMITE_ENRAGED_STRIKE_3_DELTA_TICKS;
                smiteStrikeTicks.add(strike2);
                smiteStrikeTicks.add(strike3);
            }
        }
    }

    private void evaluateCurrentSweepDodge(WorldPoint playerTile, int currentTick)
    {
        MadAngelArenaSolver.SweepDodgeResult result = MadAngelArenaSolver.evaluateSweepDodge(playerTile, currentSweepZones);
        if (result == MadAngelArenaSolver.SweepDodgeResult.PUNISH_SAFE)
        {
            sweepPunishBuffUntilTick = currentTick + SWEEP_PUNISH_DURATION_TICKS;
            sweepPunishGrantedTick = currentTick;
            if (enraged)
            {
                enragedSweepPunishStreak++;
            }
        }
        else if (result == MadAngelArenaSolver.SweepDodgeResult.DANGER)
        {
            perfectEligible = false;
            enragedSweepPunishStreak = 0;
        }
        else
        {
            enragedSweepPunishStreak = 0;
        }
    }

    private void clearSweepState()
    {
        sweepCleaveIndex = 0;
        sweepTotalCleaves = 0;
        sweepHitTick = Integer.MIN_VALUE;
        activeCleavedSide = null;
        currentSweepZones = null;
    }

    private void clearSmiteState()
    {
        synchronized (smiteStrikeTicks)
        {
            smiteStrikeTicks.clear();
        }
        smiteStrikeIndex = 0;
        smiteAnchorTick = Integer.MIN_VALUE;
        smiteAnchorFromSpotanim = false;
        magicActiveBeforeStrikeTick = false;
        lastImpactResyncTick = Integer.MIN_VALUE;
    }

    private void clearBlastState()
    {
        blastTargetTile = null;
        blastImpactTick = Integer.MIN_VALUE;
        blastActiveUntilTick = Integer.MIN_VALUE;
        blastBounceIndex = 0;
        juggleAttackedSinceLastBounce = false;
    }
}
