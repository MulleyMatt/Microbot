package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarbitID;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Verified gameval constants, canonical Region 7216 template coordinates, and item variant
 * arrays for the Fortis Colosseum helper plugin.
 */
public final class FortisColosseumConstants
{
    private FortisColosseumConstants()
    {
    }

    public static final int COLOSSEUM_REGION_ID = 7216;
    public static final int TEMPLATE_ORIGIN_X = 1792;
    public static final int TEMPLATE_ORIGIN_Y = 3072;
    public static final int WAVE_REINFORCEMENT_TICKS = 67;
    public static final int WAVE_START_TARGET_TICK = 5;

    /**
     * Converts Region 7216 local offsets (regionX, regionY) into canonical template WorldPoints.
     */
    public static WorldPoint templatePoint(int regionX, int regionY)
    {
        return new WorldPoint(TEMPLATE_ORIGIN_X + regionX, TEMPLATE_ORIGIN_Y + regionY, 0);
    }

    // Canonical NW & SW pillar tactical tiles (Region 7216 offsets)
    public static final WorldPoint NW_START_TILE = templatePoint(23, 36);
    public static final WorldPoint SW_START_TILE = templatePoint(23, 33);
    public static final WorldPoint NW_TILE_A = templatePoint(23, 43);
    public static final WorldPoint NW_TILE_B = templatePoint(23, 42);
    public static final WorldPoint NW_NORTH_ROTATION_TILE = templatePoint(26, 44);
    public static final WorldPoint NW_SHAMAN_OFFTICK_TILE = templatePoint(21, 43);
    public static final WorldPoint NW_JAGUAR_TRAP_PRIMARY = templatePoint(26, 50);
    public static final WorldPoint NW_JAGUAR_TRAP_SECONDARY = templatePoint(25, 50);
    public static final WorldPoint NW_SHAMAN_DRAG_TILE = templatePoint(19, 46);
    public static final WorldPoint NW_DESTACK_NORTH = templatePoint(17, 41);
    public static final WorldPoint NW_DESTACK_SOUTH = templatePoint(16, 38);
    public static final WorldPoint SW_DESTACK_NORTH = templatePoint(16, 31);
    public static final WorldPoint SW_DESTACK_SOUTH = templatePoint(17, 28);
    public static final WorldPoint SW_STALL_TILE = templatePoint(21, 26);
    public static final WorldPoint SOUTH_DESTACK_WEST = templatePoint(26, 19);
    public static final WorldPoint SOUTH_DESTACK_EAST = templatePoint(29, 18);

    // 3x3 Pillar bounds in region coordinates (inclusive)
    public static final int NW_PILLAR_MIN_X = 24;
    public static final int NW_PILLAR_MAX_X = 26;
    public static final int NW_PILLAR_MIN_Y = 41;
    public static final int NW_PILLAR_MAX_Y = 43;

    public static final int SW_PILLAR_MIN_X = 24;
    public static final int SW_PILLAR_MAX_X = 26;
    public static final int SW_PILLAR_MIN_Y = 26;
    public static final int SW_PILLAR_MAX_Y = 28;

    public static final int NE_PILLAR_MIN_X = 39;
    public static final int NE_PILLAR_MAX_X = 41;
    public static final int NE_PILLAR_MIN_Y = 41;
    public static final int NE_PILLAR_MAX_Y = 43;

    public static final int SE_PILLAR_MIN_X = 39;
    public static final int SE_PILLAR_MAX_X = 41;
    public static final int SE_PILLAR_MIN_Y = 26;
    public static final int SE_PILLAR_MAX_Y = 28;

    // NPC IDs (verified in NpcID.java)
    public static final int NPC_MINIMUS = NpcID.COLOSSEUM_MASTER;
    public static final int NPC_JAGUAR_WARRIOR = NpcID.COLOSSEUM_JAGUAR_WARRIOR;
    public static final int NPC_SERPENT_SHAMAN = NpcID.COLOSSEUM_STANDARD_MAGER;
    public static final int NPC_MINOTAUR = NpcID.COLOSSEUM_MINOTAUR;
    public static final int NPC_MINOTAUR_ROUTEFIND = NpcID.COLOSSEUM_MINOTAUR_ROUTEFIND;
    public static final int NPC_WARBANDER_ARCHER = NpcID.COLOSSEUM_WARBANDER_RANGED_FEMALE;
    public static final int NPC_WARBANDER_SEER = NpcID.COLOSSEUM_WARBANDER_MAGE_MALE;
    public static final int NPC_WARBANDER_BERSERKER = NpcID.COLOSSEUM_WARBANDER_MELEE_MALE;
    public static final int NPC_JAVELIN_COLOSSUS = NpcID.COLOSSEUM_JAVELIN_COLOSSUS;
    public static final int NPC_MANTICORE = NpcID.COLOSSEUM_MANTICORE;
    public static final int NPC_SHOCKWAVE_COLOSSUS = NpcID.COLOSSEUM_SHOCKWAVE_COLOSSUS;
    public static final int NPC_SOL_HEREDIT = NpcID.COLOSSEUM_SOL_P1;
    public static final int NPC_SOL_SEATED = NpcID.COLOSSEUM_BOSS_SEATED;
    public static final int NPC_DOOM_SCORPION = NpcID.COLOSSEUM_DOOM_SCORPION;
    public static final int NPC_BEE_SWARM = NpcID.COLOSSEUM_MODIFIER_BEES;
    public static final int NPC_BEAM_CRYSTAL = NpcID.COLOSSEUM_BEAM_CRYSTAL;
    public static final int NPC_HEALING_TOTEM = NpcID.COLOSSEUM_HEALING_TOTEM;
    public static final int NPC_SOLAR_FLARE = NpcID.COLOSSEUM_SOLAR_FLARE;

    public static final Set<Integer> HOSTILE_WAVE_NPC_IDS = Set.of(
            NPC_JAGUAR_WARRIOR,
            NPC_SERPENT_SHAMAN,
            NPC_MINOTAUR,
            NPC_MINOTAUR_ROUTEFIND,
            NPC_WARBANDER_ARCHER,
            NPC_WARBANDER_SEER,
            NPC_WARBANDER_BERSERKER,
            NPC_JAVELIN_COLOSSUS,
            NPC_MANTICORE,
            NPC_SHOCKWAVE_COLOSSUS,
            NPC_HEALING_TOTEM
    );

    public static final Set<Integer> FREMENNIK_NPC_IDS = Set.of(
            NPC_WARBANDER_BERSERKER,
            NPC_WARBANDER_SEER,
            NPC_WARBANDER_ARCHER
    );

    // Animations (verified in AnimationID.java)
    public static final int ANIM_SERPENT_SHAMAN_ATTACK = AnimationID.NPC_SERPENT_MAGER_CASTING;
    public static final int ANIM_JAGUAR_ATTACK = AnimationID.NPC_JAGUAR_RANGER_CLAWS_ATTACK;
    public static final int ANIM_MINOTAUR_ATTACK = AnimationID.NPC_MINOTAUR_BOSS_ATTACK_MELEE;
    public static final int ANIM_MINOTAUR_ATTACK_LOUDER = AnimationID.NPC_MINOTAUR_BOSS_ATTACK_MELEE_LOUDER;
    public static final int ANIM_ARCHER_ATTACK = AnimationID.NPC_FREMENNIK_WARBANDER_ARCHER_ATT_COLOSSEUM;
    public static final int ANIM_SEER_ATTACK = AnimationID.NPC_FREMENNIK_WARBANDER_MAGE_ZAROS_VERTICAL_CASTING_WALKMERGE;
    public static final int ANIM_BERSERKER_ATTACK = AnimationID.NPC_FREMENNIK_WARBANDER_MELEE_HUMAN_SWORD_STAB;
    public static final int ANIM_JAVELIN_RANGE_ATTACK = AnimationID.NPC_COLOSSI_JAVELIN_01_RANGE_ATTACK;
    public static final int ANIM_JAVELIN_ARTILLERY_ATTACK = AnimationID.NPC_COLOSSI_JAVELIN_01_ARTILLERY_ATTACK;
    public static final int ANIM_SHOCKWAVE_ATTACK = AnimationID.NPC_COLOSSI_SHOCKWAVE_01_CLAPATTACK;
    public static final int ANIM_MANTICORE_CHARGE = AnimationID.NPC_MANTICORE_01_TRIPLE_CHARGE;
    public static final int ANIM_MANTICORE_THROW = AnimationID.NPC_MANTICORE_01_TRIPLE_THROW;

    public static final Set<Integer> DEATH_ANIMATION_IDS = Set.of(
            AnimationID.NPC_SERPENT_MAGER_DEATH,
            AnimationID.NPC_JAGUAR_HUMAN_DEATH,
            AnimationID.NPC_MINOTAUR_BOSS_DEATH,
            AnimationID.NPC_MINOTAUR_BOSS_DEATH_LOUDER,
            AnimationID.NPC_MANTICORE_01_DEATH,
            AnimationID.NPC_MANTICORE_01_DEATH_EXPLODE,
            AnimationID.NPC_COLOSSI_JAVELIN_01_DEATH,
            AnimationID.NPC_COLOSSI_SHOCKWAVE_01_DEATH
    );

    // Spotanims (verified in SpotanimID.java)
    public static final int SPOT_MANTICORE_ORB_MAGIC = SpotanimID.VFX_MANTICORE_01_PROJECTILE_MAGIC_01;
    public static final int SPOT_MANTICORE_ORB_RANGED = SpotanimID.VFX_MANTICORE_01_PROJECTILE_RANGED_01;
    public static final int SPOT_MANTICORE_ORB_MELEE = SpotanimID.VFX_MANTICORE_01_PROJECTILE_MELEE_01;

    public static final Set<Integer> JAVELIN_ARTILLERY_SPOTANIM_IDS = Set.of(
            SpotanimID.NPC_COLOSSI_JAVELIN_01_SPEARHEAD,
            SpotanimID.NPC_COLOSSI_JAVELIN_01_ARTILLERY_SLOW,
            SpotanimID.NPC_COLOSSI_JAVELIN_01_ARTILLERY_FAST,
            SpotanimID.NPC_COLOSSI_JAVELIN_01_ARTILLERY_FIRE,
            SpotanimID.NPC_COLOSSI_JAVELIN_01_SPEARHEAD_FIRE_SLOW,
            SpotanimID.NPC_COLOSSI_JAVELIN_01_SPEARHEAD_FIRE_FAST
    );

    // Object IDs (verified in ObjectID1.java)
    public static final Set<Integer> MOLTEN_SAND_OBJECT_IDS = Set.of(
            ObjectID1.COLOSSEUM_MOLTEN_POOL_1,
            ObjectID1.COLOSSEUM_MOLTEN_POOL_2,
            ObjectID1.COLOSSEUM_MOLTEN_POOL_3,
            ObjectID1.COLOSSEUM_HOLY_FIRE
    );

    // Sol Heredit Wave 12 constants (verified against runelite-api gameval)
    public static final int SOL_SIZE = 5;
    public static final int SOL_ARENA_MIN_X = 24;
    public static final int SOL_ARENA_MAX_X = 41;
    public static final int SOL_ARENA_MIN_Y = 26;
    public static final int SOL_ARENA_MAX_Y = 43;

    public static final int ANIM_SOL_ARENA_JUMP = AnimationID.NPC_COLOSSI_FINALBOSS_01_ARENA_JUMP;
    public static final int ANIM_SOL_ARENA_LAND = AnimationID.NPC_COLOSSI_FINALBOSS_01_ARENA_LAND;
    public static final int ANIM_SOL_MELEE_ATTACK = AnimationID.NPC_COLOSSI_FINALBOSS_01_MELEE_ATTACK;
    public static final int ANIM_SOL_SPEAR_TELEGRAPH = AnimationID.NPC_COLOSSI_FINALBOSS_01_MELEE_ATTACK_TELEGRAPH;
    public static final int ANIM_SOL_GRAPPLE_TELEGRAPH = AnimationID.NPC_COLOSSI_FINALBOSS_01_GRAPPLE_ATTACK_TELEGRAPH;
    public static final int ANIM_SOL_SHIELD_TELEGRAPH = AnimationID.NPC_COLOSSI_FINALBOSS_01_SHIELDSLAM_TELEGRAPH;
    public static final int ANIM_SOL_TRIPLE_PARRY = AnimationID.NPC_COLOSSI_FINALBOSS_TRIPLEATTACK;
    public static final int ANIM_SOL_TRIPLE_PARRY_SHORTER = AnimationID.NPC_COLOSSI_FINALBOSS_TRIPLEATTACK_SHORTER;
    public static final int ANIM_SOL_DEATH = AnimationID.NPC_COLOSSI_FINALBOSS_01_DEATH;

    public static final int SPOT_SOL_SAND_TELEGRAPH = SpotanimID.VFX_COLOSSEUM_SUNFIRE_LIGHTNING_01_BEAM_01;
    public static final int SPOT_SOL_DEATH_EXPLOSION = SpotanimID.VFX_COLOSSEUM_FINALBOSS_EXPLOSION_01;

    public static final Set<Integer> SOL_LASER_CHARGE_SPOTANIM_IDS = Set.of(
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_CHARGE_01_BEAM_01,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_CHARGE_01_BEAM_02,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_CHARGE_01_BEAM_03,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_CHARGE_01_BEAM_04
    );

    public static final Set<Integer> SOL_LASER_FIRE_SPOTANIM_IDS = Set.of(
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_ATTACK_01_BEAM_01,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_ATTACK_01_BEAM_02,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_ATTACK_01_BEAM_03,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_ATTACK_01_BEAM_04,
            SpotanimID.VFX_COLOSSEUM_CRYSTAL_ATTACK_01_IMPACT_01
    );

    public static final Set<Integer> SOL_AOE_DUST_SPOTANIM_IDS = Set.of(
            SpotanimID.SPOTANIM_COLOSSI_FINALBOSS_01_MELEE,
            SpotanimID.SPOTANIM_COLOSSI_FINALBOSS_02_MELEE,
            SpotanimID.SPOTANIM_COLOSSI_FINALBOSS_03_MELEE,
            SpotanimID.SPOTANIM_COLOSSI_FINALBOSS_04_MELEE,
            SpotanimID.VFX_COLOSSI_STAB_DUST_01,
            SpotanimID.VFX_COLOSSI_STAB_DUST_02,
            SpotanimID.VFX_COLOSSI_STAB_DUST_03,
            SpotanimID.VFX_COLOSSI_STAB_DUST_04,
            SpotanimID.VFX_COLOSSI_STAB_DUST_05,
            SpotanimID.VFX_COLOSSI_STAB_DUST_06,
            SpotanimID.VFX_COLOSSI_STAB_DUST_07,
            SpotanimID.VFX_COLOSSI_STAB_DUST_08
    );

    public static final Set<Integer> SOL_BARRICADE_OBJECT_IDS = Set.of(
            ObjectID1.SHIELD_COMBATANT_1,
            ObjectID1.SHIELD_COMBATANT_2,
            ObjectID1.SHIELD_COMBATANT_3,
            ObjectID1.SHIELD_COMBATANT_4,
            ObjectID1.SHIELD_COMBATANT_5,
            ObjectID1.SHIELD_COMBATANT_6
    );

    public static final int VARBIT_SOL_GRAPPLE_PENDING = VarbitID.COLOSSEUM_SOL_GRAPPLE_PENDING;

    public static final int[] SOL_GRAPPLE_WIDGET_IDS = {
            InterfaceID.Wornitems.SLOT1,
            InterfaceID.Wornitems.SLOT4,
            InterfaceID.Wornitems.SLOT7,
            InterfaceID.Wornitems.SLOT9,
            InterfaceID.Wornitems.SLOT10
    };

    public static int wornSlotWidgetId(EquipmentInventorySlot slot)
    {
        if (slot == null)
        {
            return -1;
        }
        switch (slot)
        {
            case CAPE:
                return InterfaceID.Wornitems.SLOT1;
            case BODY:
                return InterfaceID.Wornitems.SLOT4;
            case LEGS:
                return InterfaceID.Wornitems.SLOT7;
            case GLOVES:
                return InterfaceID.Wornitems.SLOT9;
            case BOOTS:
                return InterfaceID.Wornitems.SLOT10;
            default:
                return -1;
        }
    }

    public static boolean isPillarTile(WorldPoint templatePoint)
    {
        if (templatePoint == null)
        {
            return false;
        }
        int rx = templatePoint.getX() - TEMPLATE_ORIGIN_X;
        int ry = templatePoint.getY() - TEMPLATE_ORIGIN_Y;
        boolean nw = rx >= NW_PILLAR_MIN_X && rx <= NW_PILLAR_MAX_X && ry >= NW_PILLAR_MIN_Y && ry <= NW_PILLAR_MAX_Y;
        boolean sw = rx >= SW_PILLAR_MIN_X && rx <= SW_PILLAR_MAX_X && ry >= SW_PILLAR_MIN_Y && ry <= SW_PILLAR_MAX_Y;
        boolean ne = rx >= NE_PILLAR_MIN_X && rx <= NE_PILLAR_MAX_X && ry >= NE_PILLAR_MIN_Y && ry <= NE_PILLAR_MAX_Y;
        boolean se = rx >= SE_PILLAR_MIN_X && rx <= SE_PILLAR_MAX_X && ry >= SE_PILLAR_MIN_Y && ry <= SE_PILLAR_MAX_Y;
        return nw || sw || ne || se;
    }

    // Wave recommended start overhead prayers (OSRS Wiki wave start table)
    public static final Map<Integer, Prayer> WAVE_START_PRAYERS;

    static
    {
        Map<Integer, Prayer> map = new HashMap<>();
        map.put(1, Prayer.PROTECT_FROM_MAGIC);
        map.put(2, Prayer.PROTECT_FROM_MISSILES);
        map.put(3, Prayer.PROTECT_FROM_MISSILES);
        map.put(4, Prayer.PROTECT_FROM_MAGIC);
        map.put(5, Prayer.PROTECT_FROM_MISSILES);
        map.put(6, Prayer.PROTECT_FROM_MISSILES);
        map.put(7, Prayer.PROTECT_FROM_MAGIC);
        map.put(8, Prayer.PROTECT_FROM_MAGIC);
        map.put(9, Prayer.PROTECT_FROM_MISSILES);
        map.put(10, Prayer.PROTECT_FROM_MISSILES);
        map.put(11, Prayer.PROTECT_FROM_MAGIC);
        WAVE_START_PRAYERS = Collections.unmodifiableMap(map);
    }

    public static Prayer recommendedStartPrayerForWave(int wave)
    {
        return WAVE_START_PRAYERS.getOrDefault(wave, Prayer.PROTECT_FROM_MISSILES);
    }

    // Verified loadout item IDs + variants (verified in ItemID.java)
    public static final int[] CRYSTAL_HELM_IDS = {
            ItemID.CRYSTAL_HELMET,
            ItemID.CRYSTAL_HELMET_HEFIN,
            ItemID.CRYSTAL_HELMET_ITHELL,
            ItemID.CRYSTAL_HELMET_IORWERTH,
            ItemID.CRYSTAL_HELMET_TRAHAEARN,
            ItemID.CRYSTAL_HELMET_CADARN,
            ItemID.CRYSTAL_HELMET_CRWYS,
            ItemID.CRYSTAL_HELMET_AMLODD
    };

    public static final int[] CRYSTAL_BODY_IDS = {
            ItemID.CRYSTAL_CHESTPLATE,
            ItemID.CRYSTAL_CHESTPLATE_HEFIN,
            ItemID.CRYSTAL_CHESTPLATE_ITHELL,
            ItemID.CRYSTAL_CHESTPLATE_IORWERTH,
            ItemID.CRYSTAL_CHESTPLATE_TRAHAEARN,
            ItemID.CRYSTAL_CHESTPLATE_CADARN,
            ItemID.CRYSTAL_CHESTPLATE_CRWYS,
            ItemID.CRYSTAL_CHESTPLATE_AMLODD
    };

    public static final int[] CRYSTAL_LEGS_IDS = {
            ItemID.CRYSTAL_PLATELEGS,
            ItemID.CRYSTAL_PLATELEGS_HEFIN,
            ItemID.CRYSTAL_PLATELEGS_ITHELL,
            ItemID.CRYSTAL_PLATELEGS_IORWERTH,
            ItemID.CRYSTAL_PLATELEGS_TRAHAEARN,
            ItemID.CRYSTAL_PLATELEGS_CADARN,
            ItemID.CRYSTAL_PLATELEGS_CRWYS,
            ItemID.CRYSTAL_PLATELEGS_AMLODD
    };

    public static final int[] BOWFA_IDS = {
            ItemID.BOW_OF_FAERDHINEN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_IORWERTH,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_TRAHAEARN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_CADARN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_MEILYR,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_AMLODD
    };

    public static final int[] ECLIPSE_MOON_CHESTPLATE_IDS = {
            ItemID.ECLIPSE_MOON_CHESTPLATE,
            ItemID.ECLIPSE_MOON_CHESTPLATE_DEGRADED
    };

    public static final int[] SERPENTINE_HELM_IDS = {
            ItemID.SERPENTINE_HELM,
            ItemID.SERPENTINE_HELM_CHARGED,
            ItemID.SERPENTINE_HELM_CYAN,
            ItemID.SERPENTINE_HELM_CHARGED_CYAN,
            ItemID.SERPENTINE_HELM_RED,
            ItemID.SERPENTINE_HELM_CHARGED_RED
    };

    public static final int[] SANGUINESTI_STAFF_IDS = {
            ItemID.SANGUINESTI_STAFF,
            ItemID.SANGUINESTI_STAFF_OR
    };

    public static final int[] AVERNIC_DEFENDER_IDS = {
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER
    };

    public static final int[] FIRE_CAPE_IDS = {
            ItemID.TZHAAR_CAPE_FIRE,
            ItemID.TZHAAR_CAPE_FIRE_TROUVER
    };

    public static final int[] BERSERKER_RING_IDS = {
            ItemID.BERZERKER_RING,
            ItemID.NZONE_BERZERKER_RING,
            ItemID.SW_BERZERKER_RING,
            ItemID.PVPA_BERZERKER_RING
    };

    public static final int[] BLESSING_IDS = {
            ItemID.BLESSING_ZAMORAK,
            ItemID.BLESSING_SARADOMIN,
            ItemID.BLESSING_GUTHIX,
            ItemID.BLESSING_ARMADYL,
            ItemID.BLESSING_BANDOS,
            ItemID.BLESSING_ZAROS,
            ItemID.ZEAH_BLESSING_EASY,
            ItemID.ZEAH_BLESSING_MEDIUM,
            ItemID.ZEAH_BLESSING_HARD,
            ItemID.ZEAH_BLESSING_ELITE
    };

    public static final int[] SARADOMIN_BREW_IDS = {
            ItemID._4DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._1DOSEPOTIONOFSARADOMIN
    };

    public static final int[] SUPER_RESTORE_IDS = {
            ItemID._4DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._1DOSE2RESTORE
    };

    public static final int[] DIVINE_SUPER_COMBAT_IDS = {
            ItemID._4DOSEDIVINECOMBAT,
            ItemID._3DOSEDIVINECOMBAT,
            ItemID._2DOSEDIVINECOMBAT,
            ItemID._1DOSEDIVINECOMBAT
    };

    public static final int[] DIVINE_RANGING_IDS = {
            ItemID._4DOSEDIVINERANGE,
            ItemID._3DOSEDIVINERANGE,
            ItemID._2DOSEDIVINERANGE,
            ItemID._1DOSEDIVINERANGE
    };

    public static final int[] SANFEW_SERUM_IDS = {
            ItemID.SANFEW_SALVE_4_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_1_DOSE
    };
}
