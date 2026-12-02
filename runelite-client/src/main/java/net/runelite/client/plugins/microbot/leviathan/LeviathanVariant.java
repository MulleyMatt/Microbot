package net.runelite.client.plugins.microbot.leviathan;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.NpcID;

/**
 * Fight variants of The Leviathan across Desert Treasure II (Quest), Post-Quest, and Awakened modes.
 */
@Getter
@RequiredArgsConstructor
public enum LeviathanVariant
{
    QUEST("Quest", 720, 144, 15, 5, 2),
    NORMAL("Post-Quest", 900, 180, 15, 5, 2),
    AWAKENED("Awakened", 2700, 540, 8, 7, 1);

    public static final double ENRAGE_HP_RATIO_THRESHOLD = 0.20;
    public static final double AWAKENED_TORNADO_HP_RATIO = 0.50;

    private final String displayName;
    private final int maxHp;
    private final int enrageHpThreshold;
    private final int stunTicks;
    private final int pathfinderAoeSize;
    private final int enrageAttackSpeedTicks;

    /**
     * Resolves the initial variant from an active or cutscene Leviathan NPC ID.
     */
    public static LeviathanVariant fromNpcId(int npcId)
    {
        if (npcId == NpcID.LEVIATHAN_QUEST
                || npcId == NpcID.LEVIATHAN_CUTSCENE
                || npcId == NpcID.LEVIATHAN_CUTSCENE_FAKE)
        {
            return QUEST;
        }
        return NORMAL;
    }

    /**
     * Returns true when The Leviathan's remaining HP ratio has crossed into the 20% enrage phase.
     */
    public boolean isEnraged(double hpRatio)
    {
        return hpRatio > 0.0 && hpRatio <= ENRAGE_HP_RATIO_THRESHOLD;
    }

    /**
     * Estimates The Leviathan's remaining HP from RuneLite health ratio/scale values, or -1 if unknown.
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
}
