package net.runelite.client.plugins.microbot.bloodmoonrises;

import com.google.common.collect.ImmutableSet;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

import java.util.Set;

/**
 * Verified GameVal IDs for all combat and hazard encounters in The Blood Moon Rises (MYQ6).
 */
public final class BloodMoonRisesIds
{
    private BloodMoonRisesIds()
    {
    }

    // =========================================================================
    // Varbits & VarPlayers
    // =========================================================================

    public static final int VARBIT_QUEST_MYQ6 = VarbitID.MYQ6;
    public static final int VARBIT_IN_SANGVESTI_INSTANCE = VarbitID.IN_SANGVESTI_INSTANCE;
    public static final int VARBIT_SANGVESTI_PURSUIT_STATE = VarbitID.SANGVESTI_DRAKAN_PURSUIT_STATE;
    public static final int VARBIT_SANGVESTI_BEING_PURSUED = VarbitID.SANGVESTI_BEING_PURSUED;
    public static final int VARBIT_IN_RUINED_VILLAGE_INSTANCE = VarbitID.IN_VAMPYRIUM_RUINED_VILLAGE_INSTANCE;
    public static final int VARBIT_IN_SOTFA_FOREST_INSTANCE = VarbitID.IN_SOTFA_FOREST_INSTANCE;
    public static final int VARBIT_DRAKAN_3_ATTEMPTS = VarbitID.DRAKAN_ENCOUNTER_3_ATTEMPTS;
    public static final int VARBIT_DRAKAN_4_ATTEMPTS = VarbitID.DRAKAN_ENCOUNTER_4_ATTEMPTS;
    public static final int VARP_OPTION_RUN = VarPlayerID.OPTION_RUN;

    // =========================================================================
    // Encounter 1: Defending Ivan (Castle Drakan courtyard)
    // =========================================================================

    public static final int NPC_IVAN_DEFENCE = NpcID.MYQ6_IVAN_DEFENCE;
    public static final int NPC_ACIDIC_BLOODVELD = NpcID.MYQ6_DEFENDING_IVAN_BLOODVELD;

    public static final Set<Integer> DEFENDING_IVAN_VYREWATCH_IDS = ImmutableSet.of(
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_1,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_2,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_3,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_4,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_5
    );

    public static final Set<Integer> DEFENDING_IVAN_SENTINEL_IDS = ImmutableSet.of(
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_ELITE_1,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_ELITE_2,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_ELITE_3,
            NpcID.MYQ6_DEFENDING_IVAN_VYREWATCH_ELITE_4
    );

    // =========================================================================
    // Encounter 2: Crombwick Manor & Paterdomus Temple
    // =========================================================================

    public static final Set<Integer> CROMBWICK_VYREWATCH_IDS = ImmutableSet.of(
            NpcID.MYQ6_VYREWATCH_1,
            NpcID.MYQ6_VYREWATCH_2,
            NpcID.MYQ6_VYREWATCH_3,
            NpcID.MYQ6_VYREWATCH_4,
            NpcID.MYQ6_VYREWATCH_5
    );

    public static final Set<Integer> PATERDOMUS_MONK_IDS = ImmutableSet.of(
            NpcID.MYQ6_ZAMORAK_MONK_1,
            NpcID.MYQ6_ZAMORAK_MONK_2,
            NpcID.MYQ6_ZAMORAK_MONK_3
    );

    // =========================================================================
    // Encounter 3: Daeyalt Refinery
    // =========================================================================

    public static final Set<Integer> REFINERY_SENTINEL_IDS = ImmutableSet.of(
            NpcID.MYQ6_VYREWATCH_ELITE,
            NpcID.MYQ6_VYREWATCH_ELITE_2
    );

    public static final int OBJ_BLOOD_ORB = ObjectID1.MYQ5_VANSTROM_ORB;
    public static final int SPOTANIM_ORB_EXPLODE = SpotanimID.VANSTROM_ORB_EXPLODE;

    // =========================================================================
    // Encounter 4: Castle Drakan & Sangvesti Hazards
    // =========================================================================

    public static final Set<Integer> QUEST_VENATOR_IDS = ImmutableSet.of(
            NpcID.CASTLE_DRAKAN_VENATOR,
            NpcID.CASTLE_DRAKAN_VENATOR_2,
            NpcID.CASTLE_DRAKAN_VENATOR_3,
            NpcID.CASTLE_DRAKAN_VENATOR_4,
            NpcID.CASTLE_DRAKAN_VENATOR_5
    );

    public static final Set<Integer> ALL_VENATOR_IDS = ImmutableSet.<Integer>builder()
            .addAll(QUEST_VENATOR_IDS)
            .add(
                    NpcID.VENATOR,
                    NpcID.VENATOR_2,
                    NpcID.VENATOR_3,
                    NpcID.VENATOR_4,
                    NpcID.VENATOR_5,
                    NpcID.SUPERIOR_VENATOR
            )
            .build();

    public static final int ANIM_VENATOR_MELEE = AnimationID.NPC_VENATOR_MELEE_ATTACK01;
    public static final int ANIM_VENATOR_RANGED = AnimationID.NPC_VENATOR_SPIT_ATTACK01;
    public static final int ANIM_VENATOR_SCREECH = AnimationID.NPC_VENATOR_SPECIAL01;
    public static final int SPOTANIM_VENATOR_RANGED_PROJ = SpotanimID.VENATOR_RANGED_PROJECTILE;
    public static final Set<Integer> VENATOR_ROAR_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_VENATOR_ROAR_01,
            SpotanimID.VFX_VENATOR_ROAR_SUP_01
    );

    public static final Set<Integer> SANGUIDAE_IDS = ImmutableSet.of(
            NpcID.CASTLE_DRAKAN_SANGUIDAE,
            NpcID.CASTLE_DRAKAN_SANGUIDAE_PART_FULL,
            NpcID.CASTLE_DRAKAN_SANGUIDAE_FULL
    );

    public static final int NPC_CROW = NpcID.CASTLE_DRAKAN_CROW;
    public static final int NPC_SANGVESTI_DRAKAN = NpcID.SANGVESTI_DRAKAN_PURSUING;

    // =========================================================================
    // Encounters 5, 7b, 10, 11: Lowerniel Drakan (All 4 Fights)
    // =========================================================================

    public static final int NPC_DRAKAN_1 = NpcID.MYQ6_LOWERNIEL_COMBAT_1;
    public static final int NPC_DRAKAN_2 = NpcID.MYQ6_LOWERNIEL_COMBAT_2;
    public static final int NPC_DRAKAN_3 = NpcID.MYQ6_LOWERNIEL_COMBAT_3;
    public static final int NPC_DRAKAN_4 = NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT;

    public static final Set<Integer> DRAKAN_BOSS_IDS = ImmutableSet.of(
            NPC_DRAKAN_1,
            NPC_DRAKAN_2,
            NPC_DRAKAN_3,
            NPC_DRAKAN_4
    );

    public static final int NPC_DRAKAN_BLOOD_WAVE = NpcID.DRAKAN_BLOOD_WAVE;
    public static final int NPC_DRAKAN_FINAL_PORTAL = NpcID.DRAKAN_FINAL_PORTAL;
    public static final int NPC_DRAKAN_AFTERIMAGE = NpcID.LOWERNIEL_DRAKAN_AFTERIMAGE_HOLDER;
    public static final int NPC_BLOOD_RAIN = NpcID.SAFALAAN_BLOOD_RAIN;

    public static final Set<Integer> DRAKAN_MELEE_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_MELEE_ATTACK01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_MELEE_ATTACK_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_MAGIC_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_MAGIC_ATTACK01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_MAGIC_ATTACK_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_PHASE_OUT_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_PHASE_OUT_IDLE_BLOOD_WING01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_PHASE_OUT_IDLE_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_PHASE_IN_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_PHASE_IN_IDLE_BLOOD_WING01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_PHASE_IN_IDLE_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_COMBO_TELEGRAPH_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_IDLE_TO_TELEGRAPH_LOOP01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_IDLE_TO_TELEGRAPH_LOOP_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_COMBO_READY_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_TELEGRAPH_TO_READY01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_TELEGRAPH_TO_READY_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_LEFT_JAB_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_RIGHT_JAB_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_SPIN_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_SPIN01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_SPIN_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_STAB_TELEGRAPH_ANIMS = ImmutableSet.of(
            AnimationID.LOWERNIEL_DRAKAN_STAB_HIT_TELEGRAPH01,
            AnimationID.LOWERNIEL_DRAKAN_STAB_HIT_TELEGRAPH_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_STAB_HIT_ANIMS = ImmutableSet.of(
            AnimationID.LOWERNIEL_DRAKAN_STAB_HIT_STAB01,
            AnimationID.LOWERNIEL_DRAKAN_STAB_HIT_STAB_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_SWIPE_TELEGRAPH_ANIMS = ImmutableSet.of(
            AnimationID.LOWERNIEL_DRAKAN_SWIPE_HIT_TELEGRAPH01,
            AnimationID.LOWERNIEL_DRAKAN_SWIPE_HIT_TELEGRAPH_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_SWIPE_HIT_ANIMS = ImmutableSet.of(
            AnimationID.LOWERNIEL_DRAKAN_SWIPE_HIT_SWIPE01,
            AnimationID.LOWERNIEL_DRAKAN_SWIPE_HIT_SWIPE_LAME_WING01
    );

    public static final Set<Integer> DRAKAN_DEATH_ANIMS = ImmutableSet.of(
            AnimationID.NPC_LOWERNIEL_DRAKAN_DEATH01,
            AnimationID.NPC_LOWERNIEL_DRAKAN_DEATH_FINAL_FRAME01
    );

    public static final Set<Integer> PLAYER_DODGE_ANIMS = ImmutableSet.of(
            AnimationID.HUMAN_MYQ6_WYRD_ROLL,
            AnimationID.MYQ6_STRAFE
    );

    public static final Set<Integer> DRAKAN_BLOOD_BOLT_SPAWN_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_LEFT01,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_LEFT02,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_LEFT03,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_RIGHT01,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_RIGHT02,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_RIGHT03,
            SpotanimID.VFX_BLOOD_BOLT_SPAWN_OVERHEAD01
    );

    public static final Set<Integer> DRAKAN_BLOOD_BOLT_PROJECTILE_IDS = ImmutableSet.of(
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_LEFT01,
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_LEFT02,
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_LEFT03,
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_RIGHT01,
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_RIGHT02,
            SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_RIGHT03,
            SpotanimID.VFX_BLOOD_MAGIC_BOLT_PROJECTILE_OVERHEAD01
    );

    public static final Set<Integer> DRAKAN_BLOOD_BOLT_SPOTANIMS = ImmutableSet.<Integer>builder()
            .addAll(DRAKAN_BLOOD_BOLT_SPAWN_SPOTANIMS)
            .addAll(DRAKAN_BLOOD_BOLT_PROJECTILE_IDS)
            .build();

    public static final int SPOTANIM_BLOOD_BOLT_IMPACT = SpotanimID.VFX_BLOOD_MAGIC_BOLT_IMPACT01;

    public static final Set<Integer> DRAKAN_COMBO_LEFT_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_LEFT,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_LEFT_90,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_LEFT_270,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_LEFT_BACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_LEFT_OLD,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_BLACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_90,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_BACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_270,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_SLOW_BLACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_90_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_BACK_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_LEFT_270_SLOW
    );

    public static final Set<Integer> DRAKAN_COMBO_RIGHT_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_RIGHT,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_RIGHT_90,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_RIGHT_270,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_RIGHT_BACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_RIGHT_OLD,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_BLACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_90,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_BACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_270,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_SLOW_BLACK,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_90_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_BACK_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_RIGHT_270_SLOW
    );

    public static final Set<Integer> DRAKAN_COMBO_SPIN_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_SPIN_SLOW,
            SpotanimID.VFX_DRAKAN_BLOOD_COMBO_PARTICLE_SPIN_FAST
    );

    public static final Set<Integer> DRAKAN_COMBO_LEFT_EXEC_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB,
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB_LAME_WING
    );

    public static final Set<Integer> DRAKAN_COMBO_RIGHT_EXEC_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB,
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB_LAME_WING
    );

    public static final Set<Integer> DRAKAN_COMBO_SPIN_EXEC_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_SPIN,
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_SPIN_LAME_WING
    );

    public static final Set<Integer> DRAKAN_COMBO_EXEC_SOUND_IDS = ImmutableSet.of(
            SoundEffectID.MYQ6_DRAKAN_COMBO_LEFT_JAB_01,
            SoundEffectID.MYQ6_DRAKAN_COMBO_RIGHT_JAB_01,
            SoundEffectID.MYQ6_DRAKAN_COMBO_SPIN_IMPACT_01,
            SoundEffectID.MYQ6_DRAKAN_COMBO_SPIN_JAB_01
    );

    public static final Set<Integer> DRAKAN_RED_GLOW_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_TELEGRAPH_TO_READY,
            SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_TELEGRAPH_TO_READY_LAME_WING,
            SpotanimID.VFX_DRAKAN_UNDERGLOW_45,
            SpotanimID.VFX_DRAKAN_UNDERGLOW_30
    );

    public static final Set<Integer> DRAKAN_SPARKLE_SPOTANIMS = ImmutableSet.of(
            SpotanimID.DR_DODGE_VISUALS,
            SpotanimID.DR_DODGE_VISUALS_1,
            SpotanimID.DR_DODGE_VISUALS_2,
            SpotanimID.DR_DODGE_VISUALS_3,
            SpotanimID.DR_DODGE_VISUALS_4,
            SpotanimID.DR_DODGE_VISUALS_5,
            SpotanimID.DR_DODGE_VISUALS_6
    );

    public static final Set<Integer> DRAKAN_STAB_CLEAVE_SPOTANIMS = ImmutableSet.of(
            SpotanimID.DRAKAN_WIDE_STAB_LAME,
            SpotanimID.DRAKAN_WIDE_STAB,
            SpotanimID.DRAKAN_WIDE_STAB_180
    );

    public static final Set<Integer> DRAKAN_SWIPE_CLEAVE_SPOTANIMS = ImmutableSet.of(
            SpotanimID.DRAKAN_WIDE_SLASH_LAME,
            SpotanimID.DRAKAN_WIDE_SLASH
    );

    public static final Set<Integer> DRAKAN_BLOOD_WAVE_SPOTANIMS = ImmutableSet.of(
            SpotanimID.DRAKAN_BLOOD_WAVE_SPAWN,
            SpotanimID.DRAKAN_BLOOD_WAVE_MOVE
    );

    public static final Set<Integer> DRAKAN_LIGHTNING_SHADOW_SPOTANIMS = ImmutableSet.of(
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_30,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_30_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_60_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_90_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_120_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_150_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_180_DARK,
            SpotanimID.GARGBOSS_DEBRIS_SHADOW_180_LARGE_DARK
    );

    public static final int SPOTANIM_LIGHTNING_STRIKE = SpotanimID.VFX_ICEYNE_LIGHTNING_STRIKE01;

    // =========================================================================
    // Encounter 6: Sotfa Forest Gauntlet
    // =========================================================================

    public static final Set<Integer> FERAL_VYRE_IDS = ImmutableSet.of(
            NpcID.SOTFA_FOREST_ANCIENT_FERAL_VYRE_1,
            NpcID.SOTFA_FOREST_ANCIENT_FERAL_VYRE_2,
            NpcID.SOTFA_FOREST_ANCIENT_FERAL_VYRE_3,
            NpcID.SOTFA_FOREST_ANCIENT_FERAL_VYRE_4
    );

    public static final int SPOTANIM_FERAL_VYRE = SpotanimID.MYQ6_FERAL_VYRE_SPOTANIM;
    public static final int ANIM_FERAL_VYRE_DESPAWN = AnimationID.FERAL_VYRE_DESPAWN;
    public static final int ANIM_FERAL_VYRE_SPAWN = AnimationID.FERAL_VYRE_SPAWN;

    public static final int ITEM_DARKWOOD_TICK = ItemID.SOTFA_FOREST_TICK;
    public static final int NPC_ODD_TREE = NpcID.SOTFA_FOREST_NASTY_TREE;
    public static final int NPC_MAXILLA_BEAST = NpcID.SOTFA_FOREST_MAXILLA_BEAST;
    public static final int NPC_BLOOD_SERPENT = NpcID.SOTFA_FOREST_BLOOD_SERPENT;
    public static final int ITEM_SPINE = ItemID.SOTFA_FOREST_TALON;

    public static final Set<Integer> FOREST_NYLOCAS_MELEE_IDS = ImmutableSet.of(
            NpcID.SOTFA_FOREST_NYLOCAS_INCOMING_MELEE,
            NpcID.SOTFA_FOREST_NYLOCAS_FIGHTING_MELEE
    );

    public static final Set<Integer> FOREST_NYLOCAS_RANGED_IDS = ImmutableSet.of(
            NpcID.SOTFA_FOREST_NYLOCAS_INCOMING_RANGED,
            NpcID.SOTFA_FOREST_NYLOCAS_FIGHTING_RANGED
    );

    // =========================================================================
    // Encounter 7a: Drakan's Siege (Bridge & Palace Hall Defence)
    // =========================================================================

    public static final int NPC_BRIDGE_PORTAL = NpcID.MYQ6_BRIDGE_DEFENCE_PORTAL;
    public static final int NPC_BRIDGE_DRAKAN = NpcID.MYQ6_BRIDGE_DEFENCE_LOWERNIEL;
    public static final int ITEM_BALLISTA = ItemID.MYQ6_BALLISTA;
    public static final int ITEM_JAVELIN = ItemID.MYQ6_JAVELIN;

    public static final Set<Integer> INJURED_ARANEI_IDS = ImmutableSet.of(
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_1,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_2,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_3,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_4,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_5,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_6
    );

    public static final Set<Integer> ACTIVE_ARANEI_DEFENCE_IDS = ImmutableSet.of(
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_1,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_2,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_3,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_4,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_5,
            NpcID.MYQ6_ENTRY_HALL_DEFENCE_ARANEI_6
    );

    public static final int NPC_ENTRY_HALL_EFARITAY = NpcID.MYQ6_ENTRY_HALL_DEFENCE_EFARITAY;
    public static final int OBJ_DAMAGED_PILLAR = ObjectID1.MYQ6_ENTRY_HALL_PILLAR_DAMAGED;
    public static final int OBJ_DAMAGED_WINDOW = ObjectID1.MYQ6_ENTRY_HALL_WINDOW_DAMAGED;
    public static final int OBJ_HAMMER_CRATE = ObjectID1.MYQ6_ENTRY_HALL_HAMMER_CRATE;
    public static final int OBJ_POTION_CRATE = ObjectID1.MYQ6_ENTRY_HALL_POTION_CRATE;
    public static final int ITEM_ENTRY_HALL_POTION = ItemID.MYQ6_ENTRY_HALL_POTION;

    // =========================================================================
    // Encounter 8: Another Night at the Theatre
    // =========================================================================

    public static final Set<Integer> THEATRE_NYLOCAS_MELEE_IDS = ImmutableSet.of(
            NpcID.MYQ6_THEATRE_NYLOCAS_MELEE,
            NpcID.MYQ6_THEATRE_NYLOCAS_BIG_MELEE
    );

    public static final Set<Integer> THEATRE_NYLOCAS_RANGED_IDS = ImmutableSet.of(
            NpcID.MYQ6_THEATRE_NYLOCAS_RANGED,
            NpcID.MYQ6_THEATRE_NYLOCAS_BIG_RANGED
    );

    public static final Set<Integer> THEATRE_NYLOCAS_MAGIC_IDS = ImmutableSet.of(
            NpcID.MYQ6_THEATRE_NYLOCAS_MAGIC,
            NpcID.MYQ6_THEATRE_NYLOCAS_BIG_MAGIC
    );

    public static final Set<Integer> MAIDEN_ACTIVE_IDS = ImmutableSet.of(
            NpcID.MYQ6_MAIDEN_SPAWNING,
            NpcID.MYQ6_MAIDEN_100,
            NpcID.MYQ6_MAIDEN_70,
            NpcID.MYQ6_MAIDEN_50,
            NpcID.MYQ6_MAIDEN_30
    );

    public static final Set<Integer> MAIDEN_DYING_IDS = ImmutableSet.of(
            NpcID.MYQ6_MAIDEN_DYING_A,
            NpcID.MYQ6_MAIDEN_DYING_B
    );

    public static final int NPC_MAIDEN_HEALER = NpcID.MYQ6_MAIDEN_ELEMENTAL;
    public static final int NPC_MAIDEN_BLOOD_SPAWN = NpcID.MYQ6_MAIDEN_BLOOD_SLUG;

    public static final Set<Integer> MAIDEN_BLOOD_OBJECT_IDS = ImmutableSet.of(
            ObjectID1.MYQ6_MAIDEN_BLOOD,
            ObjectID1.TOB_MAIDEN_BLOOD
    );

    public static final Set<Integer> MAIDEN_BLOOD_SPOTANIMS = ImmutableSet.of(
            SpotanimID.MAIDEN_LINGERING_BLOOD,
            SpotanimID.MAIDEN_LINGERING_BLOOD_SW,
            SpotanimID.MAIDEN_LINGERING_BLOOD_NW,
            SpotanimID.MAIDEN_LINGERING_BLOOD_NE,
            SpotanimID.VFX_MYQ6_TOB_MAIDEN_POOL_WELL_SPAWN_01
    );

    public static final int SPOTANIM_MAIDEN_BLOOD_PROJ = SpotanimID.MAIDEN_BLOOD_PROJ;

    public static final int NPC_VASILIAS_SPAWNING = NpcID.MYQ6_NYLOCAS_BOSS_SPAWNING;
    public static final int NPC_VASILIAS_MELEE = NpcID.MYQ6_NYLOCAS_BOSS_MELEE;
    public static final int NPC_VASILIAS_MAGIC = NpcID.MYQ6_NYLOCAS_BOSS_MAGIC;
    public static final int NPC_VASILIAS_RANGED = NpcID.MYQ6_NYLOCAS_BOSS_RANGED;

    public static final Set<Integer> VASILIAS_IDS = ImmutableSet.of(
            NPC_VASILIAS_SPAWNING,
            NPC_VASILIAS_MELEE,
            NPC_VASILIAS_MAGIC,
            NPC_VASILIAS_RANGED
    );

    // =========================================================================
    // Encounter 9: Wyrd (Safalaan)
    // =========================================================================

    public static final int NPC_WYRD = NpcID.SAFALAAN_WYRD;
    public static final int OBJ_BLOOD_RAIN = ObjectID1.SAFALAAN_BLOOD_RAIN;

    public static final int ANIM_WYRD_PUNCH_RIGHT = AnimationID.NPC_WYRD01_PUNCH_RIGHT;
    public static final int ANIM_WYRD_PUNCH_LEFT = AnimationID.NPC_WYRD01_PUNCH_LEFT;
    public static final int ANIM_WYRD_MELEE = AnimationID.NPC_WYRD02_MELEE01;

    public static final Set<Integer> WYRD_TANTRUM_ANIMS = ImmutableSet.of(
            AnimationID.NPC_WYRD01_TANTRUM01,
            AnimationID.NPC_WYRD01_TANTRUM02
    );

    public static final Set<Integer> WYRD_SCREECH_ANIMS = ImmutableSet.of(
            AnimationID.NPC_WYRD01_SCREECH01,
            AnimationID.NPC_WYRD01_SCREECH02,
            AnimationID.NPC_WYRD01_SCREECH03
    );

    public static final Set<Integer> WYRD_TANTRUM_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_WYRD_TANTRUM_01,
            SpotanimID.VFX_WYRD_TANTRUM_MIRRORED_01,
            SpotanimID.VFX_WYRD_TANTRUM_02,
            SpotanimID.VFX_WYRD_TANTRUM_MIRRORED_02
    );

    public static final Set<Integer> WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_WYRD_BLOOD_POOL_SPAWN_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_IDLE_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_SPAWN,
            SpotanimID.VFX_WYRD_BLOOD_POOL_BURST_01
    );

    public static final Set<Integer> WYRD_BLOOD_POOL_CLEAR_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_WYRD_BLOOD_POOL_DESPAWN_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_LIGHTNING_STRIKE_01
    );

    public static final Set<Integer> WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS = ImmutableSet.of(
            SpotanimID.VFX_WYRD_MAGIC_SHIELD_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_BURST_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_DESPAWN_01,
            SpotanimID.VFX_WYRD_BLOOD_POOL_LIGHTNING_STRIKE_01,
            SpotanimID.VFX_ICEYNE_LIGHTNING_STRIKE01
    );

    public static final Set<Integer> WYRD_BLOODY_SCREECH_SOUND_IDS = ImmutableSet.of(
            SoundEffectID.MYQ6_WYRD_BLOOD_SPAWN_01,
            SoundEffectID.MYQ6_WYRD_THUNDER_01
    );

    public static final Set<Integer> WYRD_SCREECH_SOUND_IDS = ImmutableSet.of(
            SoundEffectID.MYQ6_WYRD_SCREECH_GROWL_01,
            SoundEffectID.MYQ6_WYRD_SCREECH02_GROWL_01,
            SoundEffectID.MYQ6_WYRD_SCREECH02_GROWL_02,
            SoundEffectID.MYQ6_WYRD_SCREECH02_GROWL_03,
            SoundEffectID.MYQ6_WYRD_SCREECH03_GROWL_01,
            SoundEffectID.MYQ6_WYRD_SCREECH03_GROWL_02,
            SoundEffectID.MYQ6_WYRD_SCREECH03_GROWL_03,
            SoundEffectID.MYQ6_WYRD_SCREECH_HANDS_IMPACT_01,
            SoundEffectID.MYQ6_WYRD_SCREECH_SCREAM_01,
            SoundEffectID.MYQ6_WYRD_SCREECH_SCREAM_02,
            SoundEffectID.MYQ6_WYRD_SCREECH_SCREAM_03
    );

    public static final int SPOTANIM_WYRD_MAGIC_SHIELD = SpotanimID.VFX_WYRD_MAGIC_SHIELD_01;
    public static final int SPOTANIM_WYRD_ROAR = SpotanimID.VFX_WYRD_ROAR_01;

    // =========================================================================
    // Quest Gear & Vampyrium Supplies
    // =========================================================================

    public static final int ITEM_CONGEALED_BLOOD = ItemID.VAMPYRIUM_CONGEALED_BLOOD;
    public static final int ITEM_HALLOWED_FLAIL = ItemID.HALLOWED_FLAIL;
    public static final int ITEM_BLISTERWOOD_FLAIL = ItemID.BLISTERWOOD_FLAIL;
    public static final int ITEM_BLISTERWOOD_STAKE = ItemID.BLISTERWOOD_STAKE;
    public static final int ITEM_MYSTERIOUS_JERKY = ItemID.VAMPYRIUM_MYSTERY_JERKY;
    public static final int ITEM_SMELLY_KEBAB = ItemID.VAMPYRIUM_MYSTERY_KEBAB;

    public static final Set<Integer> SLIMY_POTION_IDS = ImmutableSet.of(
            ItemID.VAMPYRIUM_SLIMY_POTION_1,
            ItemID.VAMPYRIUM_SLIMY_POTION_2,
            ItemID.VAMPYRIUM_SLIMY_POTION_3,
            ItemID.VAMPYRIUM_SLIMY_POTION_4
    );

    public static final Set<Integer> CHUNKY_POTION_IDS = ImmutableSet.of(
            ItemID.VAMPYRIUM_CHUNKY_POTION_1,
            ItemID.VAMPYRIUM_CHUNKY_POTION_2,
            ItemID.VAMPYRIUM_CHUNKY_POTION_3,
            ItemID.VAMPYRIUM_CHUNKY_POTION_4
    );

    public static final Set<Integer> FROTHY_POTION_IDS = ImmutableSet.of(
            ItemID.VAMPYRIUM_FROTHY_POTION_1,
            ItemID.VAMPYRIUM_FROTHY_POTION_2,
            ItemID.VAMPYRIUM_FROTHY_POTION_3,
            ItemID.VAMPYRIUM_FROTHY_POTION_4
    );
}
