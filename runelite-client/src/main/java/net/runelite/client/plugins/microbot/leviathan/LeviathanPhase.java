package net.runelite.client.plugins.microbot.leviathan;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Active combat phases of The Leviathan encounter.
 */
@Getter
@RequiredArgsConstructor
public enum LeviathanPhase
{
    IDLE("Ready"),
    VOLLEY("Orb Volley"),
    STUNNED("Stunned (Backside)"),
    LIGHTNING_BARRAGE("Lightning Barrage"),
    SMOKE_BLAST("Smoke Blast"),
    ENRAGE("Enrage (Pathfinder)");

    private final String displayName;

    /**
     * Predicted upcoming special attack determined from first roar debris placement and alternating specials.
     */
    @Getter
    @RequiredArgsConstructor
    public enum PredictedSpecial
    {
        UNKNOWN("Unknown"),
        LIGHTNING_BARRAGE("Lightning Barrage"),
        SMOKE_BLAST("Smoke Blast");

        private final String displayName;

        public PredictedSpecial alternate()
        {
            if (this == LIGHTNING_BARRAGE)
            {
                return SMOKE_BLAST;
            }
            if (this == SMOKE_BLAST)
            {
                return LIGHTNING_BARRAGE;
            }
            return UNKNOWN;
        }
    }
}
