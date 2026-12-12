package net.runelite.client.plugins.microbot.toa;

import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarbitID;

import java.util.Set;

/**
 * Verified RuneLite gameval constants for Tombs of Amascut NPCs, objects, animations,
 * projectiles/spotanims, varbits, and consumables/equipment variants.
 */
public final class ToaConstants
{
    private ToaConstants()
    {
    }

    // --- Varbits ---
    public static final int VARBIT_RAID_LEVEL = VarbitID.TOA_CLIENT_RAID_LEVEL;
    public static final int VARBIT_CURRENT_PATH = VarbitID.TOA_CLIENT_CURRENT_PATH;
    public static final int VARBIT_CRONDIS_LEVEL = VarbitID.TOA_CLIENT_CRONDIS_LEVEL;
    public static final int VARBIT_SCABARAS_LEVEL = VarbitID.TOA_CLIENT_SCABARAS_LEVEL;
    public static final int VARBIT_HET_LEVEL = VarbitID.TOA_CLIENT_HET_LEVEL;
    public static final int VARBIT_APMEKEN_LEVEL = VarbitID.TOA_CLIENT_APMEKEN_LEVEL;
    public static final int VARBIT_SALTS_TIMER = VarbitID.TOA_MIDRAIDLOOT_STATS_TIMER;
    public static final int VARBIT_ADRENALINE_ACTIVE = VarbitID.TOA_MIDRAIDLOOT_ENERGY_ACTIVE;

    public static final int[] PARTY_PLAYER_VARBITS = {
            VarbitID.TOA_CLIENT_P1,
            VarbitID.TOA_CLIENT_P2,
            VarbitID.TOA_CLIENT_P3,
            VarbitID.TOA_CLIENT_P4,
            VarbitID.TOA_CLIENT_P5,
            VarbitID.TOA_CLIENT_P6,
            VarbitID.TOA_CLIENT_P7
    };

    // --- Scabaras ---
    public static final int NPC_SCABARAS_SCARAB = NpcID.TOA_SCABARAS_SCARAB;
    public static final int NPC_SCABARAS_OBELISK = NpcID.TOA_SCABARAS_GUESSER_OBELISK;
    public static final int NPC_SCABARAS_OBELISK_HIT = NpcID.TOA_SCABARAS_GUESSER_OBELISK_HIT;
    public static final int SPOT_SCABARAS_ROOF_COLLAPSE = SpotanimID.MM_ROOFCOLLAPSE;

    // --- Crondis ---
    public static final Set<Integer> CRONDIS_PALM_NPC_IDS = Set.of(
            NpcID.TOA_CRONDIS_TREE_1,
            NpcID.TOA_CRONDIS_TREE_2,
            NpcID.TOA_CRONDIS_TREE_3,
            NpcID.TOA_CRONDIS_TREE_4,
            NpcID.TOA_CRONDIS_TREE_5
    );
    public static final int NPC_CRONDIS_CROCODILE = NpcID.TOA_CRONDIS_CROCODILE;

    // --- Het ---
    public static final int NPC_HET_SEAL_PROTECTED = NpcID.TOA_HET_GOAL;
    public static final int NPC_HET_SEAL_VULNERABLE = NpcID.TOA_HET_GOAL_VULNERABLE;
    public static final int NPC_HET_ORB = NpcID.TOA_HET_ORB;
    public static final Set<Integer> HET_BEAM_SPOTANIM_IDS = Set.of(
            SpotanimID.FX_BEAM_ATTACK01,
            SpotanimID.FX_BEAM_ATTACK03,
            SpotanimID.FX_BEAM_IMPACT01
    );

    // --- Apmeken ---
    public static final Set<Integer> APMEKEN_MELEE_BABOON_IDS = Set.of(
            NpcID.TOA_PATH_APMEKEN_BABOON_MELEE_1,
            NpcID.TOA_PATH_APMEKEN_BABOON_MELEE_2
    );
    public static final Set<Integer> APMEKEN_RANGED_BABOON_IDS = Set.of(
            NpcID.TOA_PATH_APMEKEN_BABOON_RANGED_1,
            NpcID.TOA_PATH_APMEKEN_BABOON_RANGED_2
    );
    public static final Set<Integer> APMEKEN_MAGE_BABOON_IDS = Set.of(
            NpcID.TOA_PATH_APMEKEN_BABOON_MAGIC_1,
            NpcID.TOA_PATH_APMEKEN_BABOON_MAGIC_2
    );
    public static final int NPC_BABOON_SHAMAN = NpcID.TOA_PATH_APMEKEN_BABOON_SHAMAN;
    public static final int NPC_BABOON_VOLATILE = NpcID.TOA_PATH_APMEKEN_BABOON_ZOMBIE;
    public static final int NPC_BABOON_CURSED = NpcID.TOA_PATH_APMEKEN_BABOON_CURSED;
    public static final int NPC_BABOON_THRALL = NpcID.TOA_PATH_APMEKEN_BABOON_THRALL;
    public static final Set<Integer> APMEKEN_BABOON_RANGED_PROJ_IDS = Set.of(
            SpotanimID.TOA_BABOON_RANGED_TRAVEL_1,
            SpotanimID.TOA_BABOON_RANGED_TRAVEL_2
    );
    public static final Set<Integer> APMEKEN_BABOON_MAGE_PROJ_IDS = Set.of(
            SpotanimID.TOA_BABOON_MAGIC_TRAVEL_1,
            SpotanimID.TOA_BABOON_MAGIC_TRAVEL_2
    );

    // --- Kephri ---
    public static final int NPC_KEPHRI_SHIELDED = NpcID.TOA_KEPHRI_BOSS_SHIELDED;
    public static final int NPC_KEPHRI_WEAK = NpcID.TOA_KEPHRI_BOSS_WEAK;
    public static final int NPC_KEPHRI_ENRAGE = NpcID.TOA_KEPHRI_BOSS_ENRAGE;
    public static final int NPC_KEPHRI_DEAD = NpcID.TOA_KEPHRI_BOSS_DEAD;
    public static final int NPC_KEPHRI_SWARM = NpcID.TOA_KEPHRI_SHIELD_SCARAB;
    public static final int NPC_KEPHRI_SOLDIER = NpcID.TOA_KEPHRI_GUARDIAN_MELEE;
    public static final int NPC_KEPHRI_SPITTING = NpcID.TOA_KEPHRI_GUARDIAN_RANGED;
    public static final int NPC_KEPHRI_ARCANE = NpcID.TOA_KEPHRI_GUARDIAN_MAGE;
    public static final int NPC_KEPHRI_AGILE = NpcID.TOA_KEPHRI_SCARAB_RANGEKITE;
    public static final int NPC_KEPHRI_EGG_EXPLODE = NpcID.KEPHRI_EGG_EXPLODE;
    public static final int NPC_KEPHRI_EGG_HATCH = NpcID.KEPHRI_EGG_HATCH;
    public static final Set<Integer> KEPHRI_BOSS_ALIVE_IDS = Set.of(
            NPC_KEPHRI_SHIELDED,
            NPC_KEPHRI_WEAK,
            NPC_KEPHRI_ENRAGE
    );
    public static final Set<Integer> KEPHRI_FIREBALL_PROJ_IDS = Set.of(
            SpotanimID.PROJECTILE_DUNGBALL01,
            SpotanimID.PROJECTILE_DUNGBALL02,
            SpotanimID.VFX_SCARAB_TRAVEL
    );
    public static final Set<Integer> KEPHRI_RANGED_PROJ_IDS = Set.of(
            SpotanimID.TOA_SCARAB_RANGED_PROJECTILE01,
            SpotanimID.TOA_SCARAB_RANGED_PROJECTILE02
    );
    public static final Set<Integer> KEPHRI_EXPLOSION_SPOT_IDS = Set.of(
            SpotanimID.VFX_SCARAB_EXPLOSION01,
            SpotanimID.VFX_SCARAB_EXPLOSION02,
            SpotanimID.VFX_SCARAB_EXPLOSION03,
            SpotanimID.VFX_SCARAB_EXPLOSION04,
            SpotanimID.VFX_SCARAB_EXPLOSION05,
            SpotanimID.VFX_SCARAB_EXPLOSION06,
            SpotanimID.VFX_SCARAB_EXPLOSION07,
            SpotanimID.VFX_SCARAB_EXPLOSION08
    );

    // --- Zebak ---
    public static final int NPC_ZEBAK = NpcID.TOA_ZEBAK;
    public static final int NPC_ZEBAK_TAIL = NpcID.TOA_ZEBAK_TAIL;
    public static final int NPC_ZEBAK_ENRAGED = NpcID.TOA_ZEBAK_ENRAGED;
    public static final int NPC_ZEBAK_DEAD = NpcID.TOA_ZEBAK_DEAD;
    public static final int NPC_ZEBAK_JUG = NpcID.TOA_ZEBAK_JUG;
    public static final int NPC_ZEBAK_JUG_ROLLING = NpcID.TOA_ZEBAK_JUG_ROLLING;
    public static final int NPC_ZEBAK_BOULDER = NpcID.TOA_ZEBAK_SAFESPOT;
    public static final int NPC_ZEBAK_WAVE = NpcID.TOA_ZEBAK_WAVE;
    public static final int NPC_ZEBAK_WAVE_BLOODY = NpcID.TOA_ZEBAK_WAVE_BLOODY;
    public static final int NPC_ZEBAK_BLOOD_CLOUD = NpcID.TOA_ZEBAK_BLOOD_CLOUD;
    public static final int NPC_ZEBAK_BLOOD_CLOUD_SMALL = NpcID.TOA_ZEBAK_BLOOD_CLOUD_SMALL;

    public static final Set<Integer> ZEBAK_ALIVE_IDS = Set.of(
            NPC_ZEBAK,
            NPC_ZEBAK_ENRAGED
    );
    public static final Set<Integer> ZEBAK_MAGE_PROJ_IDS = Set.of(
            SpotanimID.ZEBAK_MAGE_PROJANIM_INITIAL,
            SpotanimID.ZEBAK_MAGE_PROJANIM_INITIAL_ENRAGED,
            SpotanimID.ZEBAK_MAGE_PROJANIM_SPLIT
    );
    public static final Set<Integer> ZEBAK_RANGE_PROJ_IDS = Set.of(
            SpotanimID.ZEBAK_RANGE_PROJANIM_INITIAL,
            SpotanimID.ZEBAK_RANGE_PROJANIM_INITIAL_ENRAGED,
            SpotanimID.ZEBAK_RANGE_PROJANIM_SPLIT
    );
    public static final Set<Integer> ZEBAK_MELEE_ANIM_IDS = Set.of(
            AnimationID.NPC_ZEBAK01_ATTACK_MELEE,
            AnimationID.NPC_ZEBAK02_ATTACK_MELEE,
            AnimationID.NPC_ZEBAK01_ATTACK_MELEE_ENRAGED,
            AnimationID.NPC_ZEBAK02_ATTACK_MELEE_ENRAGED
    );
    public static final Set<Integer> ZEBAK_VOMIT_OBJ_IDS = Set.of(
            ObjectID.TOA_ZEBAK_VOMIT01,
            ObjectID.TOA_ZEBAK_VOMIT02,
            ObjectID.TOA_ZEBAK_VOMIT03,
            ObjectID.TOA_ZEBAK_VOMIT04,
            ObjectID.TOA_ZEBAK_VOMIT05,
            ObjectID.TOA_ZEBAK_VOMIT06,
            ObjectID.TOA_ZEBAK_VOMIT07
    );

    // --- Ba-Ba ---
    public static final int NPC_BABA = NpcID.TOA_BABA;
    public static final int NPC_BABA_COFFIN = NpcID.TOA_BABA_COFFIN;
    public static final int NPC_BABA_DIGGING = NpcID.TOA_BABA_DIGGING;
    public static final int NPC_BABA_BABOON = NpcID.TOA_BABA_BABOON;
    public static final int NPC_BABA_BOULDER = NpcID.TOA_BABA_BOULDER;
    public static final int NPC_BABA_BOULDER_WEAK = NpcID.TOA_BABA_BOULDER_WEAK;
    public static final int NPC_BABA_SARC = NpcID.TOA_BABA_SARC_NPC;
    public static final Set<Integer> BABA_RUBBLE_NPC_IDS = Set.of(
            NpcID.TOA_BABA_RUBBLE,
            NpcID.TOA_BABA_RUBBLE_2,
            NpcID.TOA_BABA_RUBBLE_3,
            NpcID.TOA_BABA_RUBBLE_4
    );
    public static final Set<Integer> BABA_ROCK_FALL_SPOT_IDS = Set.of(
            SpotanimID.TOA_BABA_ROCK_FALL,
            SpotanimID.TOA_BABA_ROCK_FALL_FASTER,
            SpotanimID.TOA_BABA_ROCK_FALL_FASTEST
    );

    // --- Akkha ---
    public static final int NPC_AKKHA_SPAWN = NpcID.AKKHA_SPAWN;
    public static final int NPC_AKKHA_MELEE = NpcID.AKKHA_MELEE;
    public static final int NPC_AKKHA_RANGE = NpcID.AKKHA_RANGE;
    public static final int NPC_AKKHA_MAGE = NpcID.AKKHA_MAGE;
    public static final int NPC_AKKHA_ENRAGE_SPAWN = NpcID.AKKHA_ENRAGE_SPAWN;
    public static final int NPC_AKKHA_ENRAGE_INITIAL = NpcID.AKKHA_ENRAGE_INITIAL;
    public static final int NPC_AKKHA_ENRAGE = NpcID.AKKHA_ENRAGE;
    public static final int NPC_AKKHA_SHADOW = NpcID.AKKHA_SHADOW;
    public static final int NPC_AKKHA_SHADOW_ENRAGE = NpcID.AKKHA_SHADOW_ENRAGE;
    public static final int NPC_AKKHA_ENRAGE_ORB = NpcID.AKKHA_ENRAGE_ORB;
    public static final Set<Integer> AKKHA_TRAIL_ORB_IDS = Set.of(
            NpcID.AKKHA_TRAIL_ORB_LIGHTNING,
            NpcID.AKKHA_TRAIL_ORB_DARKNESS,
            NpcID.AKKHA_TRAIL_ORB_BURN,
            NpcID.AKKHA_TRAIL_ORB_FREEZE
    );
    public static final Set<Integer> AKKHA_MELEE_ANIMS = Set.of(
            AnimationID.NPC_AKKHA_ATTACK_MELEE_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MELEE_SWORD
    );
    public static final Set<Integer> AKKHA_RANGE_ANIMS = Set.of(
            AnimationID.NPC_AKKHA_ATTACK_RANGED_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_RANGED_SWORD
    );
    public static final Set<Integer> AKKHA_MAGE_ANIMS = Set.of(
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_SWORD,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_01_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_02_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_03_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_04_SPEAR,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_01_SWORD,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_02_SWORD,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_03_SWORD,
            AnimationID.NPC_AKKHA_ATTACK_MAGIC_04_SWORD
    );

    // --- Wardens ---
    public static final int NPC_WARDEN_ELIDINIS_P1 = NpcID.TOA_WARDEN_ELIDINIS_PHASE1;
    public static final int NPC_WARDEN_TUMEKEN_P1 = NpcID.TOA_WARDEN_TUMEKEN_PHASE1;
    public static final int NPC_WARDEN_P1_OBELISK = NpcID.TOA_WARDENS_P1_OBELISK_NPC;
    public static final int NPC_WARDEN_P2_OBELISK = NpcID.TOA_WARDENS_P2_OBELISK_NPC;
    public static final int NPC_WARDEN_ELIDINIS_P2_MAGE = NpcID.TOA_WARDEN_ELIDINIS_PHASE2_MAGE;
    public static final int NPC_WARDEN_ELIDINIS_P2_RANGE = NpcID.TOA_WARDEN_ELIDINIS_PHASE2_RANGE;
    public static final int NPC_WARDEN_ELIDINIS_P2_EXPOSED = NpcID.TOA_WARDEN_ELIDINIS_PHASE2_EXPOSED;
    public static final int NPC_WARDEN_TUMEKEN_P2_MAGE = NpcID.TOA_WARDEN_TUMEKEN_PHASE2_MAGE;
    public static final int NPC_WARDEN_TUMEKEN_P2_RANGE = NpcID.TOA_WARDEN_TUMEKEN_PHASE2_RANGE;
    public static final int NPC_WARDEN_TUMEKEN_P2_EXPOSED = NpcID.TOA_WARDEN_TUMEKEN_PHASE2_EXPOSED;
    public static final int NPC_WARDEN_ELIDINIS_P3 = NpcID.TOA_WARDEN_ELIDINIS_PHASE3;
    public static final int NPC_WARDEN_TUMEKEN_P3 = NpcID.TOA_WARDEN_TUMEKEN_PHASE3;
    public static final int NPC_WARDEN_ELIDINIS_P3_CHARGING = NpcID.TOA_WARDEN_ELIDINIS_PHASE3_CHARGING;
    public static final int NPC_WARDEN_TUMEKEN_P3_CHARGING = NpcID.TOA_WARDEN_TUMEKEN_PHASE3_CHARGING;
    public static final int NPC_WARDEN_TUMEKEN_CORE = NpcID.TOA_WARDEN_TUMEKEN_CORE;
    public static final int NPC_WARDEN_ELIDINIS_CORE = NpcID.TOA_WARDEN_ELIDINIS_CORE;
    public static final int NPC_WARDEN_SIPHON_BLUE = NpcID.WARDENS_P3_ORB_BLUE;
    public static final int NPC_WARDEN_PHANTOM_ZEBAK = NpcID.TOA_WARDENS_ZEBAK;
    public static final int NPC_WARDEN_PHANTOM_BABA = NpcID.TOA_WARDENS_BABA;
    public static final int NPC_WARDEN_PHANTOM_KEPHRI = NpcID.TOA_WARDENS_KEPHRI;
    public static final int NPC_WARDEN_PHANTOM_AKKHA = NpcID.TOA_WARDENS_AKKHA;

    public static final Set<Integer> WARDEN_P2_LIGHTNING_SPOT_IDS = Set.of(
            SpotanimID.WARDENS_LIGHTNING,
            SpotanimID.WARDENS_LIGHTNING_WARN,
            SpotanimID.WARDENS_DARKNESS_WARN,
            SpotanimID.WARDENS_BURN_WARN,
            SpotanimID.WARDENS_FREEZE_WARN,
            SpotanimID.SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE01,
            SpotanimID.SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE02,
            SpotanimID.SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE03,
            SpotanimID.SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE04
    );

    public static final Set<Integer> WARDEN_P3_LIGHTNING_SPOT_IDS = Set.of(
            SpotanimID.SPOTANIM_AMASCUT01_STRIKE01,
            SpotanimID.SPOTANIM_WARDENS01_DRONESTRIKE01_FIRE01,
            SpotanimID.SPOTANIM_AMASCUT01_STRIKE01_HIGHLIGHT01,
            SpotanimID.SPOTANIM_AMASCUT01_STRIKE01_HIGHLIGHT01_120
    );

    public static final Set<Integer> WARDEN_BROKEN_TILE_OBJ_IDS = Set.of(
            ObjectID.TOA_WARDENS_P3_BROKENTILE01,
            ObjectID.TOA_WARDENS_P3_BROKENTILE01B,
            ObjectID.TOA_WARDENS_P3_BROKENTILE01C,
            ObjectID.TOA_WARDENS_P3_BROKENTILE02,
            ObjectID.TOA_WARDENS_P3_BROKENTILE02B,
            ObjectID.TOA_WARDENS_P3_BROKENTILE03B,
            ObjectID.TOA_WARDENS_P3_BROKENTILE03B_MIRROR,
            ObjectID.TOA_WARDENS_P3_BROKENTILE03,
            ObjectID.TOA_WARDENS_P3_BROKENTILE04,
            ObjectID.TOA_WARDENS_P3_BROKENTILE04B,
            ObjectID.TOA_WARDENS_P3_BROKENTILE04C,
            ObjectID.TOA_WARDENS_P3_BROKENTILE04B_MIRROR,
            ObjectID.TOA_WARDENS_P3_BROKENTILE05
    );

    // --- Consumable ID arrays (lowest dose first for smart consumption) ---
    public static final int[] AMBROSIA_IDS = {
            ItemID.TOA_SUPPLY_PANICHEAL_1,
            ItemID.TOA_SUPPLY_PANICHEAL_2
    };
    public static final int[] NECTAR_IDS = {
            ItemID.TOA_SUPPLY_HEAL_1,
            ItemID.TOA_SUPPLY_HEAL_2,
            ItemID.TOA_SUPPLY_HEAL_3,
            ItemID.TOA_SUPPLY_HEAL_4
    };
    public static final int[] TEARS_OF_ELIDINIS_IDS = {
            ItemID.TOA_SUPPLY_PRAYER_1,
            ItemID.TOA_SUPPLY_PRAYER_2,
            ItemID.TOA_SUPPLY_PRAYER_3,
            ItemID.TOA_SUPPLY_PRAYER_4
    };
    public static final int[] SMELLING_SALTS_IDS = {
            ItemID.TOA_SUPPLY_STATS_1,
            ItemID.TOA_SUPPLY_STATS_2
    };
    public static final int[] LIQUID_ADRENALINE_IDS = {
            ItemID.TOA_SUPPLY_ENERGY_1,
            ItemID.TOA_SUPPLY_ENERGY_2
    };
    public static final int[] SILK_DRESSING_IDS = {
            ItemID.TOA_SUPPLY_HEAL_OVERTIME_1,
            ItemID.TOA_SUPPLY_HEAL_OVERTIME_2
    };
    public static final int[] BLESSED_SCARAB_IDS = {
            ItemID.TOA_SUPPLY_PRAYER_OVERTIME_1,
            ItemID.TOA_SUPPLY_PRAYER_OVERTIME_2
    };
    public static final int[] SARADOMIN_BREW_LOW_TO_HIGH_IDS = {
            ItemID._1DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._4DOSEPOTIONOFSARADOMIN
    };
    public static final int[] SUPER_RESTORE_LOW_TO_HIGH_IDS = {
            ItemID._1DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._4DOSE2RESTORE
    };
    public static final int[] PRAYER_POTION_LOW_TO_HIGH_IDS = {
            ItemID._1DOSEPRAYERRESTORE,
            ItemID._2DOSEPRAYERRESTORE,
            ItemID._3DOSEPRAYERRESTORE,
            ItemID._4DOSEPRAYERRESTORE
    };
    public static final int[] SANFEW_SERUM_LOW_TO_HIGH_IDS = {
            ItemID.SANFEW_SALVE_1_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_4_DOSE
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
    public static final int[] ANTIDOTE_PP_IDS = {
            ItemID.ANTIDOTE__4,
            ItemID.ANTIDOTE__3,
            ItemID.ANTIDOTE__2,
            ItemID.ANTIDOTE__1
    };

    public static final Set<Integer> SOLID_FOOD_IDS = Set.of(
            ItemID.ANGLERFISH,
            ItemID.MANTARAY,
            ItemID.DARK_CRAB,
            ItemID.SHARK,
            ItemID.POTATO_TUNA_SWEETCORN,
            ItemID.SEATURTLE,
            ItemID.ANTELOPEMOON_COOKED,
            ItemID.ANTELOPESUN_COOKED,
            ItemID.TOA_HONEY_LOCUST,
            ItemID.MONKFISH,
            ItemID.SWORDFISH,
            ItemID.LOBSTER,
            ItemID.BASS
    );

    public static final int ITEM_KARAMBWAN = ItemID.TBWT_COOKED_KARAMBWAN;

    // --- Gear Variant Arrays ---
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
    public static final int[] AVERNIC_DEFENDER_IDS = {
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER
    };
    public static final int[] FANG_IDS = {
            ItemID.OSMUMTENS_FANG,
            ItemID.OSMUMTENS_FANG_ORNAMENT
    };
    public static final int[] KERIS_IDS = {
            ItemID.KERIS_PARTISAN_BREACH,
            ItemID.KERIS_PARTISAN_SUN,
            ItemID.KERIS_PARTISAN_AMASCUT,
            ItemID.KERIS_PARTISAN_CORRUPTION,
            ItemID.KERIS_PARTISAN
    };
    public static final int[] DDS_IDS = {
            ItemID.DRAGON_DAGGER_P__,
            ItemID.DRAGON_DAGGER_P_,
            ItemID.DRAGON_DAGGER_P,
            ItemID.DRAGON_DAGGER
    };
    public static final int[] TRIDENT_SWAMP_IDS = {
            ItemID.TOXIC_TOTS_CHARGED,
            ItemID.TOTS_I_CHARGED,
            ItemID.TOTS_CHARGED,
            ItemID.SANGUINESTI_STAFF,
            ItemID.SANGUINESTI_STAFF_OR
    };
    public static final int[] AHRIM_BODY_IDS = {
            ItemID.BARROWS_AHRIM_BODY,
            ItemID.BARROWS_AHRIM_BODY_100,
            ItemID.BARROWS_AHRIM_BODY_75,
            ItemID.BARROWS_AHRIM_BODY_50,
            ItemID.BARROWS_AHRIM_BODY_25
    };
    public static final int[] AHRIM_LEGS_IDS = {
            ItemID.BARROWS_AHRIM_LEGS,
            ItemID.BARROWS_AHRIM_LEGS_100,
            ItemID.BARROWS_AHRIM_LEGS_75,
            ItemID.BARROWS_AHRIM_LEGS_50,
            ItemID.BARROWS_AHRIM_LEGS_25
    };
    public static final int[] MAGE_CAPE_IDS = {
            ItemID.MA2_SARADOMIN_CAPE,
            ItemID.MA2_SARADOMIN_CAPE_TROUVER,
            ItemID.MA2_GUTHIX_CAPE,
            ItemID.MA2_GUTHIX_CAPE_TROUVER,
            ItemID.MA2_ZAMORAK_CAPE,
            ItemID.MA2_ZAMORAK_CAPE_TROUVER
    };
    public static final int[] FIRE_CAPE_IDS = {
            ItemID.TZHAAR_CAPE_FIRE,
            ItemID.TZHAAR_CAPE_FIRE_TROUVER
    };
    public static final int[] ASSEMBLER_IDS = {
            ItemID.AVAS_ASSEMBLER,
            ItemID.AVAS_ASSEMBLER_TROUVER,
            ItemID.AVAS_ASSEMBLER_MASORI,
            ItemID.AVAS_ASSEMBLER_MASORI_TROUVER
    };
    public static final int[] ELIDINIS_WARD_IDS = {
            ItemID.ELIDINIS_WARD,
            ItemID.ELIDINIS_WARD_FORTIFIED,
            ItemID.ELIDINIS_WARD_ORNAMENT
    };
}
