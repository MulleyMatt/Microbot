package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.NpcID;

/**
 * Fight variants of Vardorvis across Desert Treasure II (Quest), Post-Quest, and Awakened modes.
 */
@Getter
@RequiredArgsConstructor
public enum VardorvisVariant
{
    QUEST("Quest", 500, 165, 5, 4),
    NORMAL("Post-Quest", 700, 231, 5, 4),
    AWAKENED("Awakened", 1400, 462, 3, 4);

    public static final double ENRAGE_HP_RATIO_THRESHOLD = 0.333;

    private final String displayName;
    private final int maxHp;
    private final int enrageHpThreshold;
    private final int strangleTicks;
    private final int maxAxes;

    /**
     * Resolves the initial variant from an active or dormant Vardorvis NPC ID.
     */
    public static VardorvisVariant fromNpcId(int npcId)
    {
        if (npcId == NpcID.VARDORVIS_QUEST
                || npcId == NpcID.VARDORVIS_BASE_QUEST
                || npcId == NpcID.VARDORVIS_CUTSCENE)
        {
            return QUEST;
        }
        return NORMAL;
    }

    /**
     * Returns true when Vardorvis's remaining HP ratio has crossed into the 33% enrage phase.
     */
    public boolean isEnraged(double hpRatio)
    {
        return hpRatio > 0.0 && hpRatio <= ENRAGE_HP_RATIO_THRESHOLD;
    }

    /**
     * Estimates Vardorvis's remaining HP from RuneLite health ratio/scale values, or -1 if unknown.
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
