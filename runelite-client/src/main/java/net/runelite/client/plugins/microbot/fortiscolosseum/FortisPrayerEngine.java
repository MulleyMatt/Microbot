package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Prayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Pure, tick-accurate Colosseum prayer arbitration engine.
 * Supports steady-cycle wave mobs, Minotaur 1-tick damage check delay,
 * Manticore 3-orb charge order & throw scheduling, and external Phase 2 commits.
 */
public final class FortisPrayerEngine
{
    public static final int MANTICORE_WEIGHT = 36;
    public static final int MANTICORE_RANGE = 15;
    private static final List<Prayer> DEFAULT_MANTICORE_ORDER = Arrays.asList(
            Prayer.PROTECT_FROM_MAGIC,
            Prayer.PROTECT_FROM_MISSILES,
            Prayer.PROTECT_FROM_MELEE
    );

    @Value
    public static class MobSpec
    {
        String name;
        Prayer overhead;
        int speed;
        int range;
        int maxHit;
        int checkDelay;
        boolean contactOnly;
        int[] attackAnimations;

        public boolean isAttackAnimation(int animationId)
        {
            for (int anim : attackAnimations)
            {
                if (anim == animationId)
                {
                    return true;
                }
            }
            return false;
        }
    }

    @Value
    public static class OrbSpotAnim
    {
        int spotAnimId;
        int height;
        int startCycle;
    }

    @Value
    public static class MobSnapshot
    {
        int npcIndex;
        int npcId;
        int distanceToPlayer;
        boolean hasLineOfSight;
        boolean moving;
        boolean dead;
        List<OrbSpotAnim> spotAnims;
    }

    @Value
    public static class ScheduledThreat
    {
        String source;
        Prayer prayer;
        int dueTick;
        int weight;
        boolean guessed;
    }

    @Value
    public static class Decision
    {
        public static final Decision NONE = new Decision(null, null, null, false);

        Prayer prayer;
        ScheduledThreat answering;
        ScheduledThreat upcoming;
        boolean conflict;
    }

    private static final class QueuedAnimation
    {
        final int npcIndex;
        final int npcId;
        final int animationId;

        QueuedAnimation(int npcIndex, int npcId, int animationId)
        {
            this.npcIndex = npcIndex;
            this.npcId = npcId;
            this.animationId = animationId;
        }
    }

    private static final Map<Integer, MobSpec> SPECS_BY_NPC_ID;

    static
    {
        Map<Integer, MobSpec> map = new HashMap<>();
        map.put(FortisColosseumConstants.NPC_SERPENT_SHAMAN, new MobSpec(
                "Serpent shaman",
                Prayer.PROTECT_FROM_MAGIC,
                5,
                10,
                28,
                0,
                false,
                new int[]{FortisColosseumConstants.ANIM_SERPENT_SHAMAN_ATTACK}
        ));
        map.put(FortisColosseumConstants.NPC_JAGUAR_WARRIOR, new MobSpec(
                "Jaguar warrior",
                Prayer.PROTECT_FROM_MELEE,
                5,
                1,
                47,
                0,
                true,
                new int[]{FortisColosseumConstants.ANIM_JAGUAR_ATTACK}
        ));
        MobSpec minotaur = new MobSpec(
                "Minotaur",
                Prayer.PROTECT_FROM_MELEE,
                5,
                1,
                74,
                1,
                true,
                new int[]{
                        FortisColosseumConstants.ANIM_MINOTAUR_ATTACK,
                        FortisColosseumConstants.ANIM_MINOTAUR_ATTACK_LOUDER
                }
        );
        map.put(FortisColosseumConstants.NPC_MINOTAUR, minotaur);
        map.put(FortisColosseumConstants.NPC_MINOTAUR_ROUTEFIND, minotaur);

        map.put(FortisColosseumConstants.NPC_WARBANDER_ARCHER, new MobSpec(
                "Warband archer",
                Prayer.PROTECT_FROM_MISSILES,
                6,
                1,
                14,
                0,
                true,
                new int[]{FortisColosseumConstants.ANIM_ARCHER_ATTACK}
        ));
        map.put(FortisColosseumConstants.NPC_WARBANDER_SEER, new MobSpec(
                "Warband seer",
                Prayer.PROTECT_FROM_MAGIC,
                6,
                1,
                12,
                0,
                true,
                new int[]{FortisColosseumConstants.ANIM_SEER_ATTACK}
        ));
        map.put(FortisColosseumConstants.NPC_WARBANDER_BERSERKER, new MobSpec(
                "Warband berserker",
                Prayer.PROTECT_FROM_MELEE,
                6,
                1,
                29,
                0,
                true,
                new int[]{FortisColosseumConstants.ANIM_BERSERKER_ATTACK}
        ));
        map.put(FortisColosseumConstants.NPC_JAVELIN_COLOSSUS, new MobSpec(
                "Javelin Colossus",
                Prayer.PROTECT_FROM_MISSILES,
                5,
                15,
                48,
                0,
                false,
                new int[]{
                        FortisColosseumConstants.ANIM_JAVELIN_RANGE_ATTACK,
                        FortisColosseumConstants.ANIM_JAVELIN_ARTILLERY_ATTACK
                }
        ));
        map.put(FortisColosseumConstants.NPC_SHOCKWAVE_COLOSSUS, new MobSpec(
                "Shockwave Colossus",
                Prayer.PROTECT_FROM_MAGIC,
                5,
                15,
                56,
                0,
                false,
                new int[]{FortisColosseumConstants.ANIM_SHOCKWAVE_ATTACK}
        ));
        SPECS_BY_NPC_ID = Collections.unmodifiableMap(map);
    }

    private final List<QueuedAnimation> pendingAnimations = new ArrayList<>();
    private final Map<Integer, Integer> lastAttackTickByNpcIndex = new HashMap<>();
    private final Map<Integer, List<Prayer>> manticoreOrbOrderByNpcIndex = new HashMap<>();
    private final Map<Integer, Integer> manticoreThrownAtTick = new HashMap<>();
    private final List<ScheduledThreat> committedThreats = new ArrayList<>();

    public static MobSpec specForNpcId(int npcId)
    {
        return SPECS_BY_NPC_ID.get(npcId);
    }

    public void reset()
    {
        pendingAnimations.clear();
        lastAttackTickByNpcIndex.clear();
        manticoreOrbOrderByNpcIndex.clear();
        manticoreThrownAtTick.clear();
        committedThreats.clear();
    }

    public void queueAnimation(int npcIndex, int npcId, int animationId)
    {
        if (npcId == FortisColosseumConstants.NPC_MANTICORE || SPECS_BY_NPC_ID.containsKey(npcId))
        {
            pendingAnimations.add(new QueuedAnimation(npcIndex, npcId, animationId));
        }
    }

    public void onNpcDespawned(int npcIndex)
    {
        lastAttackTickByNpcIndex.remove(npcIndex);
        manticoreOrbOrderByNpcIndex.remove(npcIndex);
        manticoreThrownAtTick.remove(npcIndex);
    }

    public void commitExternalThreat(String source, Prayer prayer, int dueTick, int weight)
    {
        if (prayer != null)
        {
            committedThreats.add(new ScheduledThreat(source, prayer, dueTick, weight, false));
        }
    }

    public List<Prayer> getManticoreOrder(int npcIndex)
    {
        List<Prayer> order = manticoreOrbOrderByNpcIndex.get(npcIndex);
        return order != null ? order : Collections.emptyList();
    }

    /**
     * Evaluates all threats due on {@code tick + 1} and beyond, returning the best overhead decision.
     */
    public Decision evaluate(
            int currentTick,
            boolean playerMoving,
            Prayer currentOverhead,
            boolean mantimayhem3,
            Collection<MobSnapshot> liveMobs)
    {
        int nextTick = currentTick + 1;
        flushQueuedAnimations(currentTick);
        pruneExpiredCommitted(nextTick);

        List<ScheduledThreat> threats = new ArrayList<>(committedThreats);
        if (liveMobs != null)
        {
            for (MobSnapshot mob : liveMobs)
            {
                if (mob == null || mob.isDead())
                {
                    continue;
                }
                if (mob.getNpcId() == FortisColosseumConstants.NPC_MANTICORE)
                {
                    evaluateManticore(mob, currentTick, nextTick, mantimayhem3, threats);
                    continue;
                }
                evaluateSteadyMob(mob, currentTick, nextTick, playerMoving, threats);
            }
        }

        return decide(threats, nextTick, currentOverhead);
    }

    public List<ScheduledThreat> collectThreats(
            int currentTick,
            boolean playerMoving,
            boolean mantimayhem3,
            Collection<MobSnapshot> liveMobs)
    {
        int nextTick = currentTick + 1;
        flushQueuedAnimations(currentTick);
        pruneExpiredCommitted(nextTick);

        List<ScheduledThreat> threats = new ArrayList<>(committedThreats);
        if (liveMobs != null)
        {
            for (MobSnapshot mob : liveMobs)
            {
                if (mob == null || mob.isDead())
                {
                    continue;
                }
                if (mob.getNpcId() == FortisColosseumConstants.NPC_MANTICORE)
                {
                    evaluateManticore(mob, currentTick, nextTick, mantimayhem3, threats);
                }
                else
                {
                    evaluateSteadyMob(mob, currentTick, nextTick, playerMoving, threats);
                }
            }
        }
        return threats;
    }

    private void flushQueuedAnimations(int currentTick)
    {
        if (pendingAnimations.isEmpty())
        {
            return;
        }
        for (QueuedAnimation qa : pendingAnimations)
        {
            if (qa.npcId == FortisColosseumConstants.NPC_MANTICORE)
            {
                if (qa.animationId == FortisColosseumConstants.ANIM_MANTICORE_THROW)
                {
                    List<Prayer> order = manticoreOrbOrderByNpcIndex.getOrDefault(qa.npcIndex, DEFAULT_MANTICORE_ORDER);
                    manticoreThrownAtTick.put(qa.npcIndex, currentTick);
                    for (int i = 1; i < order.size(); i++)
                    {
                        committedThreats.add(new ScheduledThreat(
                                "Manticore",
                                order.get(i),
                                currentTick + i,
                                MANTICORE_WEIGHT,
                                false
                        ));
                    }
                }
                continue;
            }

            MobSpec spec = SPECS_BY_NPC_ID.get(qa.npcId);
            if (spec != null && spec.isAttackAnimation(qa.animationId))
            {
                lastAttackTickByNpcIndex.put(qa.npcIndex, currentTick);
            }
        }
        pendingAnimations.clear();
    }

    private void pruneExpiredCommitted(int nextTick)
    {
        Iterator<ScheduledThreat> it = committedThreats.iterator();
        while (it.hasNext())
        {
            if (it.next().getDueTick() < nextTick)
            {
                it.remove();
            }
        }
    }

    private void evaluateSteadyMob(
            MobSnapshot mob,
            int currentTick,
            int nextTick,
            boolean playerMoving,
            List<ScheduledThreat> outThreats)
    {
        MobSpec spec = SPECS_BY_NPC_ID.get(mob.getNpcId());
        if (spec == null)
        {
            return;
        }

        int delay = spec.getCheckDelay();
        Integer last = lastAttackTickByNpcIndex.get(mob.getNpcIndex());
        Integer rhythm = last == null ? null : last + spec.getSpeed() + delay;

        int due;
        boolean guessed;
        if (delay > 0 && last != null && currentTick - last <= delay - 1)
        {
            due = last + delay;
            guessed = false;
        }
        else
        {
            due = rhythm == null ? nextTick : Math.max(nextTick, rhythm);
            guessed = rhythm == null || rhythm < nextTick;
        }

        boolean ready = due == nextTick;
        boolean shifting = playerMoving || mob.isMoving();
        int distance = mob.getDistanceToPlayer();
        boolean reaches;
        if (spec.isContactOnly() || spec.getOverhead() == Prayer.PROTECT_FROM_MELEE)
        {
            boolean contact = distance == 1;
            reaches = contact || (shifting && ready && distance == 2);
            if (!contact)
            {
                guessed = true;
            }
        }
        else
        {
            boolean inRange = distance >= 1 && distance <= spec.getRange();
            boolean sight = mob.isHasLineOfSight();
            reaches = inRange && (sight || (shifting && ready));
            if (!sight)
            {
                guessed = true;
            }
        }

        if (reaches)
        {
            outThreats.add(new ScheduledThreat(spec.getName(), spec.getOverhead(), due, spec.getMaxHit(), guessed));
        }
    }

    private void evaluateManticore(
            MobSnapshot mob,
            int currentTick,
            int nextTick,
            boolean mantimayhem3,
            List<ScheduledThreat> outThreats)
    {
        List<Prayer> order = extractOrbOrder(mob.getSpotAnims(), mantimayhem3);
        if (order.isEmpty())
        {
            return;
        }
        manticoreOrbOrderByNpcIndex.put(mob.getNpcIndex(), order);

        Integer thrownAt = manticoreThrownAtTick.get(mob.getNpcIndex());
        if (thrownAt != null && currentTick - thrownAt <= 2)
        {
            return;
        }

        int distance = mob.getDistanceToPlayer();
        if (distance >= 1 && distance <= MANTICORE_RANGE && mob.isHasLineOfSight())
        {
            outThreats.add(new ScheduledThreat(
                    "Manticore",
                    order.get(0),
                    nextTick,
                    MANTICORE_WEIGHT,
                    true
            ));
        }
    }

    /**
     * Extracts charged Manticore orb order sorted by height then start cycle.
     * Unless Mantimayhem III is active, Melee is always last; if height sort puts Melee first, reverse.
     */
    public static List<Prayer> extractOrbOrder(List<OrbSpotAnim> spotAnims, boolean mantimayhem3)
    {
        if (spotAnims == null || spotAnims.isEmpty())
        {
            return Collections.emptyList();
        }
        List<OrbSpotAnim> valid = new ArrayList<>();
        for (OrbSpotAnim s : spotAnims)
        {
            if (orbSpotAnimToPrayer(s.getSpotAnimId()) != null)
            {
                valid.add(s);
            }
        }
        if (valid.isEmpty())
        {
            return Collections.emptyList();
        }
        valid.sort(Comparator.comparingInt(OrbSpotAnim::getHeight).thenComparingInt(OrbSpotAnim::getStartCycle));

        List<Prayer> order = new ArrayList<>(valid.size());
        for (OrbSpotAnim s : valid)
        {
            order.add(orbSpotAnimToPrayer(s.getSpotAnimId()));
        }

        if (!mantimayhem3
                && order.size() == 3
                && order.get(0) == Prayer.PROTECT_FROM_MELEE
                && order.get(2) != Prayer.PROTECT_FROM_MELEE)
        {
            Collections.reverse(order);
        }
        return order;
    }

    public static Prayer orbSpotAnimToPrayer(int spotAnimId)
    {
        if (spotAnimId == FortisColosseumConstants.SPOT_MANTICORE_ORB_MAGIC)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (spotAnimId == FortisColosseumConstants.SPOT_MANTICORE_ORB_RANGED)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (spotAnimId == FortisColosseumConstants.SPOT_MANTICORE_ORB_MELEE)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        return null;
    }

    public static Decision decide(
            Collection<ScheduledThreat> threats,
            int nextTick,
            Prayer currentOverhead)
    {
        if (threats == null || threats.isEmpty())
        {
            return Decision.NONE;
        }

        ScheduledThreat best = null;
        boolean conflict = false;
        ScheduledThreat upcoming = null;

        for (ScheduledThreat t : threats)
        {
            if (t == null || t.getPrayer() == null)
            {
                continue;
            }
            if (t.getDueTick() > nextTick)
            {
                if (upcoming == null || t.getDueTick() < upcoming.getDueTick())
                {
                    upcoming = t;
                }
                continue;
            }
            if (t.getDueTick() != nextTick)
            {
                continue;
            }
            if (best == null)
            {
                best = t;
                continue;
            }
            if (t.getPrayer() != best.getPrayer())
            {
                conflict = true;
            }
            if (beats(t, best, currentOverhead))
            {
                best = t;
            }
        }

        if (best == null && upcoming == null)
        {
            return Decision.NONE;
        }
        return new Decision(
                best != null ? best.getPrayer() : null,
                best,
                upcoming,
                conflict
        );
    }

    private static boolean beats(ScheduledThreat candidate, ScheduledThreat currentBest, Prayer currentOverhead)
    {
        if (candidate.isGuessed() != currentBest.isGuessed())
        {
            return !candidate.isGuessed();
        }
        if (candidate.getWeight() != currentBest.getWeight())
        {
            return candidate.getWeight() > currentBest.getWeight();
        }
        return candidate.getPrayer() == currentOverhead && currentBest.getPrayer() != currentOverhead;
    }
}
