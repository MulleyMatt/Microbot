package net.runelite.client.plugins.microbot.bloodmoonrises;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Combat encounters, phases, mechanics, and solver directives for The Blood Moon Rises.
 */
@Getter
@RequiredArgsConstructor
public enum BloodMoonRisesEncounter
{
    NONE("Idle", "No active Blood Moon Rises combat encounter"),
    DEFENDING_IVAN("Defending Ivan", "Protect Ivan from Vyrewatch, Bloodvelds & Sentinels"),
    CROMBWICK_MANOR("Crombwick Manor", "Clear 5 Vyrewatch with Veliaf"),
    PATERDOMUS_MONKS("Paterdomus Temple", "Clear Monks of Zamorak (watch stat drain)"),
    DAEYALT_REFINERY("Daeyalt Refinery", "Kill Sentinels first; lure Vyres into Blood Orbs (stay 2+ tiles away)"),
    CASTLE_DRAKAN_HAZARDS("Castle Drakan", "Venators (pray off on screech), Sanguidae & Crow pairs"),
    SANGVESTI_PURSUIT("Sangvesti Pursuit", "Avoid Drakan while unlocking bridge cog"),
    DRAKAN_FIGHT("Lowerniel Drakan", "Boss fight"),
    SOTFA_FOREST("Sotfa Forest", "Survive feral vyres, ticks, maxilla beasts, nylocas & serpents"),
    DRAKANS_SIEGE("Drakan's Siege", "Defend bridge portals & palace hall"),
    THEATRE_GAUNTLET("Another Night at the Theatre", "Normal death rules! Reclaim at gravestone if you die"),
    WYRD_FIGHT("Wyrd (Safalaan)", "1-tile dodge slams, pray off on screech, run on bloody screech");

    private final String displayName;
    private final String summary;

    @Getter
    @RequiredArgsConstructor
    public enum DrakanFightRound
    {
        ROUND_1_RUINED_VILLAGE("Round 1: Ruined Village", "Stop at 85% HP (2550)"),
        ROUND_2_PALACE("Round 2: Jovkai Palace", "Stop at 58% HP (1740)"),
        ROUND_3_COURTYARD("Round 3: Castle Courtyard", "Stop at 30% HP (900)"),
        ROUND_4_FINAL_ROOFTOP("Round 4: Final Rooftop", "Kill (3000 HP -> 0)");

        private final String displayName;
        private final String objective;
    }

    @Getter
    @RequiredArgsConstructor
    public enum DrakanPhase
    {
        PHASE_1("Phase 1 (3000-2100)"),
        PHASE_2_BLOOD_WAVES("Phase 2: Blood Waves"),
        PHASE_2_BLOOD_STRIKES("Phase 2: 4-Bolt Magic!"),
        PHASE_2_COMBAT("Phase 2 Combat (2100-900)"),
        PHASE_3_SPEAR_DASH("Phase 3: Spear Dash"),
        PHASE_3_BLOOD_STRIKES("Phase 3: 4-Bolt Magic!"),
        PHASE_3_FINAL_COMBAT("Phase 3 Final (<900)");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    public enum DrakanComboStep
    {
        LEFT("L", "LEFT -> Dodge RIGHT"),
        RIGHT("R", "RIGHT -> Dodge LEFT"),
        SPIN_SLAM("SLAM", "SLAM -> STAY ADJACENT!");

        private final String shortCode;
        private final String callout;
    }

    public enum DrakanComboPhase
    {
        IDLE,
        TELEGRAPHING,
        READY_CLICK_NOW,
        EXECUTING
    }

    @Getter
    @RequiredArgsConstructor
    public enum DrakanCleaveType
    {
        NONE(""),
        FRONT_BACK_STAB("FRONT/BACK STAB -> Step to SIDE"),
        SEMICIRCLE_SWIPE("SEMICIRCLE SWIPE -> Run BEHIND");

        private final String callout;
    }

    public enum WyrdArm
    {
        LEFT,
        RIGHT
    }

    @Getter
    @RequiredArgsConstructor
    public enum WyrdCycleStep
    {
        PUNCH_SET_1("2 Punches -> Prepare Screech"),
        SCREECH_1("SCREECH -> PRAYERS OFF!"),
        PUNCH_SET_2("2 Punches -> Watch Arm Order"),
        SCREECH_2("SCREECH -> PRAYERS OFF, THEN 1T DODGE!"),
        DOUBLE_SLAM("DOUBLE SLAM -> Move 1 Tile Only"),
        BLOODY_SCREECH("BLOODY SCREECH -> PRAYERS OFF & RUN!");

        private final String callout;
    }

    @Getter
    @RequiredArgsConstructor
    public enum ToBWave
    {
        NONE("None"),
        NYLOCAS_WAVE("Nylocas Wave"),
        MAIDEN("Maiden of Sugadinti"),
        VASILIAS("Nylocas Vasilias");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    public enum CombatStyle
    {
        MELEE("Melee"),
        RANGED("Ranged"),
        MAGIC("Magic");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    public enum SotfaSubMode
    {
        NONE("Forest Path"),
        FERAL_VYRES("Ancient Feral Vyres"),
        DARKWOOD_TICKS("Darkwood Chopping & Ticks"),
        MAXILLA_BEASTS("Maxilla Beasts (WALK!)"),
        FOREST_NYLOCAS("Forest Nylocas"),
        BLOOD_SERPENTS("Blood Serpents (Behind Only)");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    public enum SiegeSubMode
    {
        NONE("Siege"),
        BRIDGE_PORTALS("Bridge Defence (Ballista)"),
        PALACE_HALL("Palace Hall Defence");

        private final String displayName;
    }

    public enum OverheadDirective
    {
        NONE,
        PROTECT_MELEE,
        PROTECT_RANGED,
        PROTECT_MAGIC,
        FORCE_OFF_SCREECH
    }

    public enum MaxillaThreatLevel
    {
        SAFE,
        RUN_HEARD,
        WALK_HEARD,
        IMMEDIATE_KNOCKDOWN
    }
}
