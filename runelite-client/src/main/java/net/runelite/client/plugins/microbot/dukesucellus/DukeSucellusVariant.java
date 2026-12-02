package net.runelite.client.plugins.microbot.dukesucellus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.NpcID;

/**
 * Fight variants of Duke Sucellus across Desert Treasure II (Quest), Post-Quest, and Awakened modes.
 */
@Getter
@RequiredArgsConstructor
public enum DukeSucellusVariant
{
    QUEST("Quest", 330, 0.25, 6, 5, 2, 0.50, 2),
    NORMAL("Post-Quest", 485, 0.25, 5, 4, 2, 0.50, 2),
    AWAKENED("Awakened", 1697, 0.26, 5, 4, 3, 0.76, 4);

    private final String displayName;
    private final int maxHp;
    private final double enrageHpRatio;
    private final int baseAttackTicks;
    private final int enrageAttackTicks;
    private final int poisonsToWake;
    private final double multiGasFlareHpRatio;
    private final int multiGasFlareCount;

    /**
     * Resolves the initial variant from an active, sleeping, or defeated Duke Sucellus NPC ID.
     */
    public static DukeSucellusVariant fromNpcId(int npcId)
    {
        if (npcId == NpcID.DUKE_SUCELLUS_INACTIVE_QUEST
                || npcId == NpcID.DUKE_SUCELLUS_ASLEEP_QUEST
                || npcId == NpcID.DUKE_SUCELLUS_AWAKE_QUEST
                || npcId == NpcID.DUKE_SUCELLUS_DEAD_QUEST)
        {
            return QUEST;
        }
        return NORMAL;
    }

    /**
     * Returns true when Duke Sucellus's remaining HP ratio has crossed into the enrage phase.
     */
    public boolean isEnraged(double hpRatio)
    {
        return hpRatio > 0.0 && hpRatio <= enrageHpRatio;
    }

    /**
     * Estimates Duke Sucellus's remaining HP from RuneLite health ratio/scale values, or -1 if unknown.
     */
    public int estimateHp(int healthRatio, int healthScale)
    {
        if (healthRatio < 0 || healthScale <= 0)
        {
            return -1;
        }
        double clamped = Math.max(0.0, Math.min(1.0, (double) healthRatio / healthScale));
        return (int) Math.round(clamped * maxHp);
    }

    /**
     * Returns Duke Sucellus's attack cycle speed in ticks for normal vs enraged combat.
     */
    public int getAttackSpeedTicks(boolean enraged)
    {
        return enraged ? enrageAttackTicks : baseAttackTicks;
    }

    /**
     * Returns the number of Gas Flares Duke launches per special at the given HP ratio.
     */
    public int getGasFlareCount(double hpRatio)
    {
        if (hpRatio > 0.0 && hpRatio <= multiGasFlareHpRatio)
        {
            return multiGasFlareCount;
        }
        return 1;
    }

    /**
     * Returns how many standard attacks occur between Gas Flare specials at the given HP ratio.
     */
    public int getGasFlareCadenceAttacks(double hpRatio)
    {
        if (hpRatio > 0.0 && hpRatio <= 0.25)
        {
            return 3;
        }
        if (hpRatio > 0.0 && hpRatio <= 0.75)
        {
            return 4;
        }
        return 5;
    }
}
