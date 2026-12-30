package net.runelite.client.plugins.microbot.maggotking;

import lombok.Getter;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure, unit-testable state tracker for Maggot King combat phases, overhead prayer decisions,
 * screech pray-off windows, melee slam/punish alignment, alternating Ur-maggot larvae sides,
 * and the 9-tick corpse respawn countdown.
 */
public class MaggotKingCombatTracker
{
    public static final int SCREECH_PRAY_OFF_DURATION_TICKS = 4;
    public static final int SCREECH_DEDUP_TICKS = 5;
    public static final int MELEE_SLAM_ACTIVE_TICKS = 1;
    public static final int MELEE_PUNISH_START_OFFSET_TICKS = 2;
    public static final int MELEE_PUNISH_END_OFFSET_TICKS = 3;
    public static final int MELEE_PUNISH_WINDOW_TICKS = 1;
    public static final int CARRION_ACTIVE_TICKS = 5;

    public enum BossPhase
    {
        IDLE,
        DISTANCE_OPENING,
        DISTANCE_LARVAE,
        HYBRID_MELEE,
        MELEE_ONLY,
        CORPSE
    }

    public enum BossStance
    {
        DISTANCED,
        MELEE_WALKED_UP
    }

    public enum OverheadDecision
    {
        PROTECT_MISSILES(Prayer.PROTECT_FROM_MISSILES, Rs2PrayerEnum.PROTECT_RANGE, "MISSILES"),
        PROTECT_MAGIC(Prayer.PROTECT_FROM_MAGIC, Rs2PrayerEnum.PROTECT_MAGIC, "MAGIC"),
        PROTECT_MELEE(Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE, "MELEE"),
        PRAY_OFF(null, null, "PRAY OFF!"),
        NONE(null, null, "NONE");

        @Getter
        private final Prayer prayer;
        @Getter
        private final Rs2PrayerEnum rs2Prayer;
        @Getter
        private final String label;

        OverheadDecision(Prayer prayer, Rs2PrayerEnum rs2Prayer, String label)
        {
            this.prayer = prayer;
            this.rs2Prayer = rs2Prayer;
            this.label = label;
        }
    }

    public enum CombatRole
    {
        DISTANCE,
        MELEE_CRUSH,
        MELEE_PUNISH,
        LARVAE_BOW
    }

    public enum LarvaSide
    {
        WEST,
        EAST
    }

    @Getter
    private volatile BossPhase phase = BossPhase.IDLE;
    @Getter
    private volatile BossStance stance = BossStance.DISTANCED;
    @Getter
    private volatile OverheadDecision overheadDecision = OverheadDecision.NONE;
    @Getter
    private volatile OverheadDecision lastAttackOverhead = OverheadDecision.NONE;
    @Getter
    private volatile OverheadDecision lastDistancedOverhead = OverheadDecision.NONE;
    @Getter
    private volatile LarvaSide nextLarvaSide = LarvaSide.WEST;
    private volatile LarvaSide currentSpawningLarvaSide = null;

    @Getter
    private volatile int hpPercent = 100;
    @Getter
    private volatile int screechCount = 0;
    @Getter
    private volatile boolean fourLarvaeAlerted = false;
    @Getter
    private volatile boolean fourLarvaeBurstPending = false;
    @Getter
    private volatile boolean bossDying = false;
    @Getter
    private volatile boolean screechSpotAnimActive = false;
    @Getter
    private volatile boolean headClickboxPresent = false;
    @Getter
    private volatile boolean meleePunishAvailable = false;

    @Getter
    private volatile int lastScreechTick = Integer.MIN_VALUE;
    @Getter
    private volatile int prayOffUntilTick = Integer.MIN_VALUE;
    @Getter
    private volatile int meleeSlamActiveUntilTick = Integer.MIN_VALUE;
    @Getter
    private volatile int meleePunishWindowStartTick = Integer.MIN_VALUE;
    @Getter
    private volatile int meleePunishWindowUntilTick = Integer.MIN_VALUE;
    @Getter
    private volatile int carrionActiveUntilTick = Integer.MIN_VALUE;
    @Getter
    private volatile int lastBileSpitTick = Integer.MIN_VALUE;
    @Getter
    private volatile int corpseRespawnTick = Integer.MIN_VALUE;

    @Getter
    private volatile int lastAttackTick = Integer.MIN_VALUE;
    @Getter
    private volatile int bossDistancedY = Integer.MIN_VALUE;
    @Getter
    private volatile int meleePhaseSlamCount = 0;
    private volatile int lastAnimId = -1;
    private volatile int lastAnimTick = Integer.MIN_VALUE;
    @Getter
    private volatile int estimatedAttackIntervalTicks = 0;

    private final Set<Integer> activeLarvaIndices = ConcurrentHashMap.newKeySet();
    private final Set<Integer> airborneLarvaIndices = ConcurrentHashMap.newKeySet();

    public void reset()
    {
        phase = BossPhase.IDLE;
        stance = BossStance.DISTANCED;
        overheadDecision = OverheadDecision.NONE;
        lastAttackOverhead = OverheadDecision.NONE;
        lastDistancedOverhead = OverheadDecision.NONE;
        nextLarvaSide = LarvaSide.WEST;
        currentSpawningLarvaSide = null;
        hpPercent = 100;
        screechCount = 0;
        fourLarvaeAlerted = false;
        fourLarvaeBurstPending = false;
        bossDying = false;
        screechSpotAnimActive = false;
        headClickboxPresent = false;
        meleePunishAvailable = false;
        lastScreechTick = Integer.MIN_VALUE;
        prayOffUntilTick = Integer.MIN_VALUE;
        meleeSlamActiveUntilTick = Integer.MIN_VALUE;
        meleePunishWindowStartTick = Integer.MIN_VALUE;
        meleePunishWindowUntilTick = Integer.MIN_VALUE;
        carrionActiveUntilTick = Integer.MIN_VALUE;
        lastBileSpitTick = Integer.MIN_VALUE;
        corpseRespawnTick = Integer.MIN_VALUE;
        lastAttackTick = Integer.MIN_VALUE;
        bossDistancedY = Integer.MIN_VALUE;
        meleePhaseSlamCount = 0;
        lastAnimId = -1;
        lastAnimTick = Integer.MIN_VALUE;
        estimatedAttackIntervalTicks = 0;
        activeLarvaIndices.clear();
        airborneLarvaIndices.clear();
    }

    public void onBossSpawned(int currentTick)
    {
        reset();
        phase = BossPhase.DISTANCE_OPENING;
        stance = BossStance.DISTANCED;
        // Per OSRS Wiki: Maggot King always starts every kill with a Ranged attack
        overheadDecision = OverheadDecision.PROTECT_MISSILES;
        lastAttackOverhead = OverheadDecision.PROTECT_MISSILES;
        lastDistancedOverhead = OverheadDecision.PROTECT_MISSILES;
    }

    public void onBossHealthRatio(int healthRatio, int healthScale)
    {
        if (healthRatio <= 0 || healthScale <= 0)
        {
            return;
        }
        int pct = Math.max(0, Math.min(100, (int) Math.round((healthRatio * 100.0) / healthScale)));
        this.hpPercent = pct;
        if (phase == BossPhase.CORPSE)
        {
            return;
        }
        if (pct <= 20)
        {
            phase = BossPhase.MELEE_ONLY;
            enterMeleeStance();
        }
        else if (pct <= 65)
        {
            phase = BossPhase.HYBRID_MELEE;
        }
        else if (pct <= 83)
        {
            phase = BossPhase.DISTANCE_LARVAE;
        }
        else
        {
            phase = BossPhase.DISTANCE_OPENING;
        }
    }

    /**
     * Handles boss AnimationChanged events with per-(animId, tick) deduplication.
     *
     * @return true if a screech pray-off window just started on this event
     */
    public boolean onBossAnimation(int animId, int currentTick)
    {
        if (animId == lastAnimId && currentTick == lastAnimTick)
        {
            return false;
        }
        lastAnimId = animId;
        lastAnimTick = currentTick;

        if (MaggotKingIds.DEATH_ANIM_IDS.contains(animId))
        {
            bossDying = true;
            overheadDecision = OverheadDecision.NONE;
            prayOffUntilTick = Integer.MIN_VALUE;
            return false;
        }

        if (MaggotKingIds.SCREECH_ANIM_IDS.contains(animId))
        {
            return triggerScreech(currentTick);
        }

        if (animId == MaggotKingIds.ANIM_RANGED_ATTACK)
        {
            clearScreechPrayOff();
            stance = BossStance.DISTANCED;
            meleePhaseSlamCount = 0;
            recordAttackTiming(currentTick);
            overheadDecision = OverheadDecision.PROTECT_MISSILES;
            lastAttackOverhead = OverheadDecision.PROTECT_MISSILES;
            lastDistancedOverhead = OverheadDecision.PROTECT_MISSILES;
            lastBileSpitTick = currentTick;
            return false;
        }

        if (animId == MaggotKingIds.ANIM_MAGIC_ATTACK)
        {
            clearScreechPrayOff();
            stance = BossStance.DISTANCED;
            meleePhaseSlamCount = 0;
            recordAttackTiming(currentTick);
            overheadDecision = OverheadDecision.PROTECT_MAGIC;
            lastAttackOverhead = OverheadDecision.PROTECT_MAGIC;
            lastDistancedOverhead = OverheadDecision.PROTECT_MAGIC;
            lastBileSpitTick = currentTick;
            return false;
        }

        if (animId == MaggotKingIds.ANIM_MELEE_ATTACK)
        {
            clearScreechPrayOff();
            enterMeleeStance();
            meleePhaseSlamCount++;
            recordAttackTiming(currentTick);
            overheadDecision = OverheadDecision.PROTECT_MELEE;
            lastAttackOverhead = OverheadDecision.PROTECT_MELEE;
            meleeSlamActiveUntilTick = currentTick + MELEE_SLAM_ACTIVE_TICKS;
            meleePunishWindowStartTick = currentTick + MELEE_PUNISH_START_OFFSET_TICKS;
            meleePunishWindowUntilTick = currentTick + MELEE_PUNISH_END_OFFSET_TICKS;
            return false;
        }

        if (animId == MaggotKingIds.ANIM_WALK_FORWARD_MELEE)
        {
            enterMeleeStance();
            if (!isPrayOffActive(currentTick))
            {
                overheadDecision = OverheadDecision.PROTECT_MELEE;
            }
            return false;
        }

        if (animId == MaggotKingIds.ANIM_WALK_BACKWARD_MELEE)
        {
            if (phase == BossPhase.MELEE_ONLY)
            {
                return false;
            }
            stance = BossStance.DISTANCED;
            meleePhaseSlamCount = 0;
            meleeSlamActiveUntilTick = Integer.MIN_VALUE;
            meleePunishWindowStartTick = Integer.MIN_VALUE;
            meleePunishWindowUntilTick = Integer.MIN_VALUE;
            if (!isPrayOffActive(currentTick))
            {
                overheadDecision = resolveNextDistancedOverhead();
            }
            return false;
        }

        return false;
    }

    /**
     * Handles boss screech spotanims with deduplication and active-aura latch.
     *
     * @return true if a new screech pray-off window started
     */
    public boolean onBossSpotAnim(int spotAnimId, int currentTick)
    {
        if (MaggotKingIds.SCREECH_SPOTANIM_IDS.contains(spotAnimId))
        {
            screechSpotAnimActive = true;
            return triggerScreech(currentTick);
        }
        return false;
    }

    public void setScreechSpotAnimPresent(boolean present)
    {
        this.screechSpotAnimActive = present;
    }

    /**
     * Handles boss sound effects for instant screech pray-off and redundant Magic/Ranged/Melee detection.
     *
     * @return true if a new screech pray-off window started
     */
    public boolean onSoundEffect(int soundId, int currentTick)
    {
        if (MaggotKingIds.SCREECH_SOUND_IDS.contains(soundId))
        {
            return triggerScreech(currentTick);
        }
        if (MaggotKingIds.RANGED_SOUND_IDS.contains(soundId) && !isPrayOffActive(currentTick) && !isInMeleeStance())
        {
            overheadDecision = OverheadDecision.PROTECT_MISSILES;
            lastAttackOverhead = OverheadDecision.PROTECT_MISSILES;
            lastDistancedOverhead = OverheadDecision.PROTECT_MISSILES;
            return false;
        }
        if (soundId == MaggotKingIds.SFX_MAGIC_02 && !isPrayOffActive(currentTick) && !isInMeleeStance())
        {
            overheadDecision = OverheadDecision.PROTECT_MAGIC;
            lastAttackOverhead = OverheadDecision.PROTECT_MAGIC;
            lastDistancedOverhead = OverheadDecision.PROTECT_MAGIC;
            return false;
        }
        if (MaggotKingIds.MELEE_SOUND_IDS.contains(soundId) && !isPrayOffActive(currentTick))
        {
            enterMeleeStance();
            overheadDecision = OverheadDecision.PROTECT_MELEE;
            lastAttackOverhead = OverheadDecision.PROTECT_MELEE;
            return false;
        }
        return false;
    }

    /**
     * Fallback trigger for consecutive 4-tick melee slams when {@code boss.anim} stays {@code 13925}
     * and RuneLite suppresses {@code AnimationChanged}. Uses the guaranteed T+0 3x bile droplet spawn.
     *
     * @return true if a new melee slam wind-up was started on this event
     */
    public boolean onMeleeSlamDropletSpawn(int currentTick)
    {
        if (!isInMeleeStance() || bossDying || phase == BossPhase.CORPSE)
        {
            return false;
        }
        if (isPrayOffActive(currentTick) || isMeleeSlamWindingUp(currentTick))
        {
            return false;
        }
        if (lastAttackTick != Integer.MIN_VALUE && (currentTick - lastAttackTick) < 3)
        {
            return false;
        }
        if (lastBileSpitTick != Integer.MIN_VALUE && (currentTick - lastBileSpitTick) < 3)
        {
            return false;
        }
        onBossAnimation(MaggotKingIds.ANIM_MELEE_ATTACK, currentTick);
        return true;
    }

    private void enterMeleeStance()
    {
        if (stance != BossStance.MELEE_WALKED_UP)
        {
            stance = BossStance.MELEE_WALKED_UP;
            meleePhaseSlamCount = 0;
        }
    }

    public boolean isInMeleeStance()
    {
        return stance == BossStance.MELEE_WALKED_UP || phase == BossPhase.MELEE_ONLY;
    }

    public void onProjectile(int projectileId, int currentTick)
    {
        onProjectile(projectileId, true, currentTick);
    }

    public void onBossPosition(int bossWorldY, int currentTick)
    {
        if (bossWorldY == Integer.MIN_VALUE
                || phase == BossPhase.IDLE
                || phase == BossPhase.CORPSE
                || bossDying)
        {
            return;
        }
        if (bossDistancedY == Integer.MIN_VALUE || bossWorldY > bossDistancedY)
        {
            bossDistancedY = bossWorldY;
        }
        int southDelta = bossDistancedY - bossWorldY;
        if (southDelta >= 2)
        {
            enterMeleeStance();
            if (!isPrayOffActive(currentTick))
            {
                overheadDecision = OverheadDecision.PROTECT_MELEE;
            }
        }
        else if (southDelta == 0 && phase != BossPhase.MELEE_ONLY && stance == BossStance.MELEE_WALKED_UP)
        {
            stance = BossStance.DISTANCED;
            meleePhaseSlamCount = 0;
            meleeSlamActiveUntilTick = Integer.MIN_VALUE;
            meleePunishWindowStartTick = Integer.MIN_VALUE;
            meleePunishWindowUntilTick = Integer.MIN_VALUE;
            meleePunishAvailable = false;
            if (!isPrayOffActive(currentTick))
            {
                overheadDecision = resolveNextDistancedOverhead();
            }
        }
    }

    public void onProjectile(int projectileId, boolean targetsLocalPlayer, int currentTick)
    {
        if (projectileId == MaggotKingIds.SPOT_POISON_PROJECTILE
                && targetsLocalPlayer
                && !isPrayOffActive(currentTick)
                && !isInMeleeStance())
        {
            overheadDecision = OverheadDecision.PROTECT_MISSILES;
            lastAttackOverhead = OverheadDecision.PROTECT_MISSILES;
            lastDistancedOverhead = OverheadDecision.PROTECT_MISSILES;
            lastBileSpitTick = currentTick;
        }
        else if (projectileId == MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE
                && targetsLocalPlayer
                && !isPrayOffActive(currentTick)
                && !isInMeleeStance())
        {
            overheadDecision = OverheadDecision.PROTECT_MAGIC;
            lastAttackOverhead = OverheadDecision.PROTECT_MAGIC;
            lastDistancedOverhead = OverheadDecision.PROTECT_MAGIC;
            lastBileSpitTick = currentTick;
        }
        else if (MaggotKingIds.CARRION_PROJECTILE_IDS.contains(projectileId))
        {
            carrionActiveUntilTick = Math.max(carrionActiveUntilTick, currentTick + CARRION_ACTIVE_TICKS);
        }
    }

    public void onHeadClickboxPresence(boolean present, int currentTick)
    {
        this.headClickboxPresent = present;
        if (present && !bossDying && phase != BossPhase.CORPSE)
        {
            enterMeleeStance();
            meleePunishAvailable = true;
            if (!isPrayOffActive(currentTick))
            {
                overheadDecision = OverheadDecision.PROTECT_MELEE;
            }
        }
        else
        {
            meleePunishAvailable = false;
        }
    }

    public void onLarvaSpawned(int npcIndex, int animId)
    {
        activeLarvaIndices.add(npcIndex);
        if (animId == MaggotKingIds.ANIM_LARVA_FLY)
        {
            airborneLarvaIndices.add(npcIndex);
        }
    }

    public void onLarvaAnimation(int npcIndex, int animId)
    {
        activeLarvaIndices.add(npcIndex);
        if (animId == MaggotKingIds.ANIM_LARVA_FLY)
        {
            airborneLarvaIndices.add(npcIndex);
        }
        else
        {
            airborneLarvaIndices.remove(npcIndex);
        }
    }

    public void onLarvaDespawned(int npcIndex)
    {
        activeLarvaIndices.remove(npcIndex);
        airborneLarvaIndices.remove(npcIndex);
    }

    public boolean hasAirborneLarva()
    {
        return !airborneLarvaIndices.isEmpty();
    }

    public int getActiveLarvaCount()
    {
        return activeLarvaIndices.size();
    }

    public void consumeFourLarvaeBurstAlert()
    {
        fourLarvaeBurstPending = false;
    }

    public void onCorpseSpawned()
    {
        phase = BossPhase.CORPSE;
        bossDying = false;
        overheadDecision = OverheadDecision.NONE;
        prayOffUntilTick = Integer.MIN_VALUE;
        screechSpotAnimActive = false;
        meleeSlamActiveUntilTick = Integer.MIN_VALUE;
        meleePunishWindowStartTick = Integer.MIN_VALUE;
        meleePunishWindowUntilTick = Integer.MIN_VALUE;
        lastBileSpitTick = Integer.MIN_VALUE;
        bossDistancedY = Integer.MIN_VALUE;
        meleePhaseSlamCount = 0;
        headClickboxPresent = false;
        meleePunishAvailable = false;
        activeLarvaIndices.clear();
        airborneLarvaIndices.clear();
        currentSpawningLarvaSide = null;
    }

    public void onCorpseInteracted(int currentTick)
    {
        if (corpseRespawnTick == Integer.MIN_VALUE || currentTick >= corpseRespawnTick)
        {
            corpseRespawnTick = currentTick + MaggotKingIds.CORPSE_RESPAWN_TICKS;
        }
    }

    public int getTicksUntilRespawn(int currentTick)
    {
        if (corpseRespawnTick == Integer.MIN_VALUE)
        {
            return -1;
        }
        return Math.max(0, corpseRespawnTick - currentTick);
    }

    public void onGameTick(int currentTick)
    {
        if (phase == BossPhase.IDLE || phase == BossPhase.CORPSE || bossDying)
        {
            return;
        }
        if (prayOffUntilTick != Integer.MIN_VALUE
                && currentTick > prayOffUntilTick
                && !screechSpotAnimActive)
        {
            clearScreechPrayOff();
            if (phase == BossPhase.MELEE_ONLY || stance == BossStance.MELEE_WALKED_UP)
            {
                overheadDecision = OverheadDecision.PROTECT_MELEE;
            }
            else
            {
                overheadDecision = resolveNextDistancedOverhead();
            }
        }
        if (currentSpawningLarvaSide != null
                && !isPrayOffActive(currentTick)
                && lastScreechTick != Integer.MIN_VALUE
                && currentTick > lastScreechTick + 8
                && !hasAirborneLarva())
        {
            currentSpawningLarvaSide = null;
        }
    }

    public LarvaSide getPreferredLarvaSide(int currentTick)
    {
        if (phase == BossPhase.MELEE_ONLY || hpPercent <= 20)
        {
            return null;
        }
        LarvaSide spawningSide = currentSpawningLarvaSide;
        if (spawningSide != null
                && (isPrayOffActive(currentTick)
                || hasAirborneLarva()
                || (lastScreechTick != Integer.MIN_VALUE && currentTick <= lastScreechTick + 8)))
        {
            return spawningSide;
        }
        return nextLarvaSide;
    }

    private OverheadDecision resolveNextDistancedOverhead()
    {
        if (lastDistancedOverhead == OverheadDecision.PROTECT_MISSILES)
        {
            return OverheadDecision.PROTECT_MAGIC;
        }
        if (lastDistancedOverhead == OverheadDecision.PROTECT_MAGIC)
        {
            return OverheadDecision.PROTECT_MISSILES;
        }
        return OverheadDecision.PROTECT_MISSILES;
    }

    public boolean isPrayOffActive(int currentTick)
    {
        if (bossDying || phase == BossPhase.CORPSE)
        {
            return false;
        }
        return screechSpotAnimActive
                || (prayOffUntilTick != Integer.MIN_VALUE && currentTick <= prayOffUntilTick);
    }

    public boolean isMeleeSlamThreatActive(int currentTick)
    {
        return stance == BossStance.MELEE_WALKED_UP
                || (meleeSlamActiveUntilTick != Integer.MIN_VALUE && currentTick <= meleeSlamActiveUntilTick);
    }

    public boolean isMeleeSlamWindingUp(int currentTick)
    {
        return meleeSlamActiveUntilTick != Integer.MIN_VALUE && currentTick <= meleeSlamActiveUntilTick;
    }

    public int getMeleeSlamTicksRemaining(int currentTick)
    {
        if (!isMeleeSlamWindingUp(currentTick))
        {
            return 0;
        }
        return Math.max(0, meleeSlamActiveUntilTick - currentTick);
    }

    public boolean isMeleePunishWindowActive(int currentTick)
    {
        return meleePunishAvailable
                || (meleePunishWindowStartTick != Integer.MIN_VALUE
                && meleePunishWindowUntilTick != Integer.MIN_VALUE
                && currentTick >= meleePunishWindowStartTick
                && currentTick <= meleePunishWindowUntilTick);
    }

    public boolean isCarrionWaveActive(int currentTick)
    {
        return carrionActiveUntilTick != Integer.MIN_VALUE && currentTick <= carrionActiveUntilTick;
    }

    public CombatRole resolveTargetCombatRole(int currentTick, boolean hasPunishGear)
    {
        if (hasAirborneLarva())
        {
            return CombatRole.LARVAE_BOW;
        }
        if (isMeleePunishWindowActive(currentTick) && hasPunishGear)
        {
            return CombatRole.MELEE_PUNISH;
        }
        if (stance == BossStance.MELEE_WALKED_UP || phase == BossPhase.MELEE_ONLY)
        {
            return CombatRole.MELEE_CRUSH;
        }
        return CombatRole.DISTANCE;
    }

    private boolean triggerScreech(int currentTick)
    {
        if (lastScreechTick != Integer.MIN_VALUE && (currentTick - lastScreechTick) < SCREECH_DEDUP_TICKS)
        {
            return false;
        }
        lastScreechTick = currentTick;
        screechCount++;

        if (hpPercent <= 20)
        {
            currentSpawningLarvaSide = null;
            if (!fourLarvaeAlerted)
            {
                fourLarvaeAlerted = true;
                fourLarvaeBurstPending = true;
            }
        }

        if (hpPercent <= 84 && hpPercent > 20)
        {
            currentSpawningLarvaSide = nextLarvaSide;
            nextLarvaSide = (nextLarvaSide == LarvaSide.WEST) ? LarvaSide.EAST : LarvaSide.WEST;
        }

        prayOffUntilTick = currentTick + SCREECH_PRAY_OFF_DURATION_TICKS;
        overheadDecision = OverheadDecision.PRAY_OFF;
        return true;
    }

    private void clearScreechPrayOff()
    {
        prayOffUntilTick = Integer.MIN_VALUE;
        screechSpotAnimActive = false;
    }

    private void recordAttackTiming(int currentTick)
    {
        if (lastAttackTick != Integer.MIN_VALUE)
        {
            int delta = currentTick - lastAttackTick;
            if (delta >= 2 && delta <= 9)
            {
                estimatedAttackIntervalTicks = delta;
            }
        }
        lastAttackTick = currentTick;
    }
}
