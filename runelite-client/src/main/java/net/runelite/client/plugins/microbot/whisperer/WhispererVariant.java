package net.runelite.client.plugins.microbot.whisperer;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.NpcID;

/**
 * Combat variants of The Whisperer:
 * - Quest (Desert Treasure II, 660 HP, 100 enrage heal)
 * - Post-Quest Normal (900 HP, 140 enrage heal)
 * - Awakened (2,700 HP, 250 enrage heal, 5-orb volleys, 5 screech waves, 16 lost souls)
 */
@Getter
@RequiredArgsConstructor
public enum WhispererVariant
{
    QUEST(
            "Quest",
            660,
            100,
            3,
            3,
            60,
            12,
            20,
            30,
            false,
            2
    ),
    NORMAL(
            "Normal",
            900,
            140,
            3,
            3,
            60,
            12,
            20,
            30,
            false,
            2
    ),
    AWAKENED(
            "Awakened",
            2700,
            250,
            5,
            5,
            100,
            16,
            35,
            26,
            true,
            1
    );

    private final String displayName;
    private final int maxHp;
    private final int enrageHealHp;
    private final int volleySize;
    private final int screechWaves;
    private final int maxPillarHp;
    private final int soulsTotal;
    private final int soulsTicks;
    private final int seedsTicks;
    private final boolean enrageStartsMagic;
    private final int enrageSwapEvery;

    /**
     * Infers Quest vs Normal variant from NPC ID. Awakened shares NPC IDs with Normal
     * and is detected via combat signals or the Force Awakened config toggle.
     */
    public static WhispererVariant fromNpcId(int npcId)
    {
        if (npcId == NpcID.WHISPERER_QUEST || npcId == NpcID.WHISPERER_MELEE_QUEST)
        {
            return QUEST;
        }
        return NORMAL;
    }

    /**
     * Resolves the effective variant from NPC ID, Awakened override, or observed Awakened mechanics.
     */
    public static WhispererVariant resolveEffectiveVariant(
            int npcId,
            boolean forceAwakened,
            boolean observedAwakenedSignal)
    {
        WhispererVariant base = fromNpcId(npcId);
        if (base == QUEST)
        {
            return QUEST;
        }
        if (forceAwakened || observedAwakenedSignal)
        {
            return AWAKENED;
        }
        return NORMAL;
    }

    /**
     * Estimates current hitpoints from RuneLite's health ratio and scale.
     */
    public int estimateHp(int healthRatio, int healthScale)
    {
        if (healthRatio < 0 || healthScale <= 0)
        {
            return -1;
        }
        if (healthRatio == 0)
        {
            return 0;
        }
        return Math.max(1, (int) Math.round(((double) healthRatio / healthScale) * maxHp));
    }
}
