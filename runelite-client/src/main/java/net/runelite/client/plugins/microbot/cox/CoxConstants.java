package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

import java.util.Set;

/**
 * Verified RuneLite gameval constants for Chambers of Xeric NPCs, objects, animations,
 * projectiles/spotanims, varbits/varplayers, and raid/outside consumables and gear.
 */
public final class CoxConstants
{
    private CoxConstants()
    {
    }

    // --- Region & Varbits ---
    public static final int REGION_OLM = 12889;
    public static final int OLM_TEMPLATE_BASE_X = 3200;
    public static final int OLM_TEMPLATE_BASE_Y = 5696;
    public static final int OLM_TEMPLATE_PLANE = 0;

    public static final int VARBIT_IN_RAID = VarbitID.RAIDS_CLIENT_INDUNGEON;
    public static final int VARBIT_CHALLENGE_MODE = VarbitID.RAIDS_CHALLENGE_MODE;
    public static final int VARBIT_PARTY_SIZE = VarbitID.RAIDS_CLIENT_PARTYSIZE;
    public static final int VARBIT_RAID_PROGRESS = VarbitID.RAIDS_CLIENT_PROGRESS;
    public static final int VARBIT_OVERLOAD_TIMER = VarbitID.RAIDS_OVERLOAD_TIMER;
    public static final int VARBIT_PRAYER_ENHANCE_TIMER = VarbitID.RAIDS_PRAYERENHANCE_TIMER;
    public static final int VARBIT_STAMINA_ACTIVE = VarbitID.STAMINA_ACTIVE;
    public static final int VARBIT_THRALL_ACTIVE = VarbitID.ARCEUUS_RESURRECTION_ACTIVE;
    public static final int VARBIT_THRALL_COOLDOWN = VarbitID.ARCEUUS_RESURRECTION_COOLDOWN;
    public static final int VARBIT_SPELLBOOK = VarbitID.SPELLBOOK;
    public static final int VARP_POISON = VarPlayerID.POISON;

    // --- Great Olm NPCs, Objects, Animations & Spotanims ---
    public static final int NPC_OLM_RIGHT_HAND_SPAWNING = NpcID.OLM_HAND_RIGHT_SPAWNING;
    public static final int NPC_OLM_HEAD_SPAWNING = NpcID.OLM_HEAD_SPAWNING;
    public static final int NPC_OLM_LEFT_HAND_SPAWNING = NpcID.OLM_HAND_LEFT_SPAWNING;
    public static final int NPC_OLM_RIGHT_HAND = NpcID.OLM_HAND_RIGHT;
    public static final int NPC_OLM_HEAD = NpcID.OLM_HEAD;
    public static final int NPC_OLM_LEFT_HAND = NpcID.OLM_HAND_LEFT;
    public static final int NPC_OLM_RIGHT_HAND_DYING = NpcID.OLM_HAND_RIGHT_DYING;
    public static final int NPC_OLM_LEFT_HAND_DYING = NpcID.OLM_HAND_LEFT_DYING;
    public static final int NPC_OLM_FIREWALL = NpcID.OLM_FIREWALL_NPC;

    public static final int OBJ_OLM_BARRIER = ObjectID.RAIDS_OLM_BARRIER;
    public static final int OBJ_OLM_HEAD_SPAWNING = ObjectID.OLM_HEAD_SPAWNING;
    public static final int OBJ_OLM_HEAD = ObjectID.OLM_HEAD;
    public static final int OBJ_OLM_LEFT_HAND_SPAWNING = ObjectID.OLM_HAND_LEFT_SPAWNING;
    public static final int OBJ_OLM_LEFT_HAND = ObjectID.OLM_HAND_LEFT;
    public static final int OBJ_OLM_RIGHT_HAND_SPAWNING = ObjectID.OLM_HAND_RIGHT_SPAWNING;
    public static final int OBJ_OLM_RIGHT_HAND = ObjectID.OLM_HAND_RIGHT;
    public static final int OBJ_OLM_ACID_POOL = ObjectID.OLM_ACID_POOL;
    public static final int OBJ_OLM_CRYSTAL_SMALL = ObjectID.OLM_CRYSTAL_ATTACK_SMALL;
    public static final int OBJ_OLM_CRYSTAL_LARGE = ObjectID.OLM_CRYSTAL_ATTACK_LARGE;
    public static final int OBJ_OLM_CRYSTAL_BOMB = ObjectID.OLM_CRYSTAL_BOMB;
    public static final int OBJ_REWARD_CHEST = ObjectID.RAIDS_REWARD_CHEST;

    public static final Set<Integer> OLM_HEAD_FRONT_ANIMS = Set.of(
            AnimationID.OLM_HEAD_IDLE_FRONT,
            AnimationID.OLM_HEAD_ATTACK_ACID_FRONT,
            AnimationID.OLM_HEAD_TURN_RIGHT_REVERSE,
            AnimationID.OLM_HEAD_TURN_LEFT_REVERSE,
            AnimationID.OLM_HEAD_IDLE_FRONT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_FRONT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_REVERSED_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_REVERSED_ENRAGED
    );

    public static final Set<Integer> OLM_HEAD_RIGHT_ANIMS = Set.of(
            AnimationID.OLM_HEAD_IDLE_RIGHT,
            AnimationID.OLM_HEAD_TURN_RIGHT,
            AnimationID.OLM_HEAD_TURN_LEFT_RIGHT,
            AnimationID.OLM_HEAD_ATTACK_ACID_RIGHT,
            AnimationID.OLM_HEAD_IDLE_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_RIGHT_ENRAGED
    );

    public static final Set<Integer> OLM_HEAD_LEFT_ANIMS = Set.of(
            AnimationID.OLM_HEAD_IDLE_LEFT,
            AnimationID.OLM_HEAD_TURN_LEFT,
            AnimationID.OLM_HEAD_TURN_RIGHT_LEFT,
            AnimationID.OLM_HEAD_ATTACK_ACID_LEFT,
            AnimationID.OLM_HEAD_IDLE_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_LEFT_ENRAGED
    );

    public static final Set<Integer> OLM_HEAD_ENRAGED_ANIMS = Set.of(
            AnimationID.OLM_HEAD_SPAWN_ENRAGED,
            AnimationID.OLM_HEAD_IDLE_FRONT_ENRAGED,
            AnimationID.OLM_HEAD_IDLE_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_IDLE_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_FRONT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_REVERSED_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_LEFT_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_ENRAGED,
            AnimationID.OLM_HEAD_ROTATE_RIGHT_REVERSED_ENRAGED
    );

    public static final Set<Integer> OLM_HEAD_ATTACK_ANIMS = Set.of(
            AnimationID.OLM_HEAD_ATTACK_ACID_FRONT,
            AnimationID.OLM_HEAD_ATTACK_ACID_LEFT,
            AnimationID.OLM_HEAD_ATTACK_ACID_RIGHT,
            AnimationID.OLM_HEAD_ATTACK_FRONT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_LEFT_ENRAGED,
            AnimationID.OLM_HEAD_ATTACK_RIGHT_ENRAGED
    );

    public static final Set<Integer> OLM_LEFT_HAND_HEAL_ANIMS = Set.of(
            AnimationID.OLM_HAND_LEFT_CAST_HEAL,
            AnimationID.OLM_HAND_LEFT_GRIPPING_ATTACK_HEAL
    );

    public static final int SPOT_OLM_MAGE_AUTO = SpotanimID.OLM_FIREBREATH_TRAVEL;
    public static final int SPOT_OLM_RANGE_AUTO = SpotanimID.OLM_GENERIC_RANGE_PROJ;
    public static final int SPOT_OLM_SPHERE_MAGE = SpotanimID.OLM_WEAK_MAGE_PROJ;
    public static final int SPOT_OLM_SPHERE_RANGE = SpotanimID.OLM_WEAK_RANGE_PROJ;
    public static final int SPOT_OLM_SPHERE_MELEE = SpotanimID.OLM_WEAK_MELEE_PROJ;
    public static final int SPOT_OLM_FIREWALL_1 = SpotanimID.OLM_FIREWALL_TRAVEL;
    public static final int SPOT_OLM_FIREWALL_2 = SpotanimID.OLM_FIREWALL_TRAVEL_2;
    public static final int SPOT_OLM_BURN = SpotanimID.OLM_BURNWITHME_TRAVEL;
    public static final int SPOT_OLM_BURN_PL = SpotanimID.OLM_BURNWITHME_PL_SPOT;
    public static final int SPOT_OLM_CRYSTAL_BOMB = SpotanimID.OLM_CRYSTAL_BOMB_TRAVEL;
    public static final int SPOT_OLM_ACID_SPIT = SpotanimID.OLM_ACID_SPIT;
    public static final int SPOT_OLM_HEAL_POOL_PROJ = SpotanimID.OLM_HEALME_SPIT;
    public static final int SPOT_OLM_LIGHTNING = SpotanimID.OLM_SHOCKWAVE;
    public static final int SPOT_OLM_FALLING_CRYSTAL = SpotanimID.OLM_CRYSTALROCK_FALLING;
    public static final int SPOT_OLM_HEAL_POOL = SpotanimID.OLM_HEALME_SPOTANIM;
    public static final Set<Integer> OLM_PORTAL_SWAP_SPOTS = Set.of(
            SpotanimID.OLM_PLAYERSWAP_0,
            SpotanimID.OLM_PLAYERSWAP_1,
            SpotanimID.OLM_PLAYERSWAP_2,
            SpotanimID.OLM_PLAYERSWAP_3
    );

    // --- Crabs Puzzle ---
    public static final int NPC_CRAB_GREY = NpcID.RAIDS_LASERCRABS_CRAB_GREY;
    public static final int NPC_CRAB_RED = NpcID.RAIDS_LASERCRABS_CRAB_RED;
    public static final int NPC_CRAB_GREEN = NpcID.RAIDS_LASERCRABS_CRAB_GREEN;
    public static final int NPC_CRAB_BLUE = NpcID.RAIDS_LASERCRABS_CRAB_BLUE;
    public static final Set<Integer> CRAB_NPC_IDS = Set.of(
            NPC_CRAB_GREY, NPC_CRAB_RED, NPC_CRAB_GREEN, NPC_CRAB_BLUE
    );
    public static final Set<Integer> CRAB_ENERGY_ORB_IDS = Set.of(
            NpcID.RAIDS_LASERCRABS_ENERGY_WHITE,
            NpcID.RAIDS_LASERCRABS_ENERGY_RED,
            NpcID.RAIDS_LASERCRABS_ENERGY_GREEN,
            NpcID.RAIDS_LASERCRABS_ENERGY_BLUE
    );
    public static final int OBJ_CRAB_CRYSTAL_BLACK = ObjectID.RAIDS_LASERCRABS_SMALLCRYSTAL_BLACK;
    public static final int OBJ_CRAB_CRYSTAL_CYAN = ObjectID.RAIDS_LASERCRABS_SMALLCRYSTAL_CYAN;
    public static final int OBJ_CRAB_CRYSTAL_MAGENTA = ObjectID.RAIDS_LASERCRABS_SMALLCRYSTAL_MAGENTA;
    public static final int OBJ_CRAB_CRYSTAL_YELLOW = ObjectID.RAIDS_LASERCRABS_SMALLCRYSTAL_YELLOW;
    public static final int OBJ_CRAB_CRYSTAL_WHITE = ObjectID.RAIDS_LASERCRABS_SMALLCRYSTAL_WHITE;
    public static final int OBJ_CRAB_RELIEF = ObjectID.RAIDS_LASERCRABS_XERIC_RELIEF;
    public static final int OBJ_CRAB_HAMMER = ObjectID.RAIDS_LASERCRABS_HAMMER;

    // --- Ice Demon Puzzle ---
    public static final int NPC_ICE_DEMON_FROZEN = NpcID.RAIDS_ICEDEMON_NONCOMBAT;
    public static final int NPC_ICE_DEMON_COMBAT = NpcID.RAIDS_ICEDEMON_COMBAT;
    public static final int NPC_ICEFIEND = NpcID.RAIDS_ICEFIEND;
    public static final int OBJ_BRAZIER_UNLIT = ObjectID.RAIDS_ICEDEMON_BRAZIER_UNLIT;
    public static final int OBJ_BRAZIER_LIT = ObjectID.RAIDS_ICEDEMON_BRAZIER_LIT;
    public static final int OBJ_ICE_SAPLING = ObjectID.RAIDS_WOODSOURCE_ROOTS;
    public static final int OBJ_ICE_TINDERBOX = ObjectID.RAIDS_ICEDEMON_TINDERBOX;
    public static final int OBJ_ICE_AXE = ObjectID.RAIDS_ICEDEMON_AXE;
    public static final int ITEM_KINDLING = ItemID.RAIDS_WOOD;
    public static final int SPOT_ICE_DEMON_ICEBALL = SpotanimID.RAIDS_ICEDEMON_ICEBALL_TRAVEL;

    // --- Thieving Puzzle ---
    public static final int NPC_SCAVENGER_ACTIVE = NpcID.RAIDS_THIEVINGCHEST_BEAST_ACTIVE;
    public static final int NPC_SCAVENGER_SLEEPING = NpcID.RAIDS_THIEVINGCHEST_BEAST_SLEEPING;
    public static final int OBJ_THIEVING_CHEST_CLOSED = ObjectID.RAIDS_THIEVINGCHEST_CLOSED;
    public static final int OBJ_THIEVING_CHEST_OPEN = ObjectID.RAIDS_THIEVINGCHEST_OPEN;
    public static final int OBJ_THIEVING_TROUGH_EMPTY = ObjectID.RAIDS_THIEVINGCHEST_FOODTROUGH_EMPTY;
    public static final int OBJ_THIEVING_TROUGH_FULL = ObjectID.RAIDS_THIEVINGCHEST_FOODTROUGH_FULL;
    public static final int ITEM_CAVERN_GRUBS = ItemID.RAIDS_THIEVINGCHEST_GRUBS;

    // --- Tightrope Puzzle ---
    public static final int NPC_TIGHTROPE_RANGER = NpcID.RAIDS_TIGHTROPE_RANGER;
    public static final int NPC_TIGHTROPE_MAGE = NpcID.RAIDS_TIGHTROPE_MAGE;
    public static final int OBJ_TIGHTROPE_BARRIER = ObjectID.RAIDS_TIGHTROPE_BARRIER;
    public static final int OBJ_TIGHTROPE_ROPE = ObjectID.RAIDS_TIGHTROPE_END;
    public static final int OBJ_TIGHTROPE_KEYSTONE = ObjectID.RAIDS_TIGHTROPE_KEYSTONE_LOC;
    public static final int ITEM_KEYSTONE_CRYSTAL = ItemID.RAIDS_TIGHTROPE_KEYSTONE;

    // --- Combat Boss Rooms ---
    public static final Set<Integer> TEKTON_IDS = Set.of(
            NpcID.RAIDS_TEKTON_WAITING,
            NpcID.RAIDS_TEKTON_WALKING_STANDARD,
            NpcID.RAIDS_TEKTON_FIGHTING_STANDARD,
            NpcID.RAIDS_TEKTON_WALKING_ENRAGED,
            NpcID.RAIDS_TEKTON_FIGHTING_ENRAGED,
            NpcID.RAIDS_TEKTON_HAMMERING
    );
    public static final int OBJ_TEKTON_ANVIL = ObjectID.RAIDS_TEKTON_ANVIL;

    public static final int NPC_VASA_DORMANT = NpcID.RAIDS_VASANISTIRIO_DORMANT;
    public static final int NPC_VASA_WALKING = NpcID.RAIDS_VASANISTIRIO_WALKING;
    public static final int NPC_VASA_HEALING = NpcID.RAIDS_VASANISTIRIO_HEALING;
    public static final int NPC_VASA_CRYSTAL = NpcID.RAIDS_VASANISTIRIO_CRYSTAL;
    public static final int OBJ_VASA_CRYSTAL_ON = ObjectID.RAIDS_VASANISTIRIO_CRYSTAL_ON;
    public static final int OBJ_VASA_CRYSTAL_OFF = ObjectID.RAIDS_VASANISTIRIO_CRYSTAL_OFF;
    public static final int SPOT_VASA_MAGIC = SpotanimID.RAIDS_VASANISTIRIO_MAGIC_TRAVEL;
    public static final int SPOT_VASA_RANGE = SpotanimID.RAIDS_VASANISTIRIO_RANGE_TRAVEL;
    public static final int ANIM_VASA_TELEPORT = AnimationID.VASA_STUN_SPAWN;

    public static final int NPC_VESPULA_FLYING = NpcID.RAIDS_VESPULA_FLYING;
    public static final int NPC_VESPULA_ENRAGED = NpcID.RAIDS_VESPULA_ENRAGED;
    public static final int NPC_VESPULA_WALKING = NpcID.RAIDS_VESPULA_WALKING;
    public static final int NPC_VESPULA_PORTAL = NpcID.RAIDS_VESPULA_PORTAL;
    public static final int NPC_LUX_GRUB_HEALTHY = NpcID.RAIDS_VESPULA_CATERPILLAR_HEALTHY;
    public static final int NPC_LUX_GRUB_SICKLY = NpcID.RAIDS_VESPULA_CATERPILLAR_SICKLY;
    public static final int NPC_LUX_GRUB_INFECTED = NpcID.RAIDS_VESPULA_CATERPILLAR_INFECTED;
    public static final int NPC_VESPINE_FLYING = NpcID.RAIDS_VESPULA_VESPINE_FLYING;
    public static final int NPC_VESPINE_WALKING = NpcID.RAIDS_VESPULA_VESPINE_WALKING;
    public static final int OBJ_VESPULA_HERB = ObjectID.RAIDS_VESPULA_HERB;
    public static final int OBJ_VESPULA_PORTAL = ObjectID.RAIDS_VESPULA_PORTAL;
    public static final int SPOT_VESPULA_POISON = SpotanimID.RAIDS_VESPULA_POISON;
    public static final int SPOT_VESPULA_PORTAL_ATTACK = SpotanimID.RAIDS_VESPULA_PORTAL_ATTACK;

    public static final int NPC_VANGUARD_DORMANT = NpcID.RAIDS_VANGUARD_DORMANT;
    public static final int NPC_VANGUARD_WALKING = NpcID.RAIDS_VANGUARD_WALKING;
    public static final int NPC_VANGUARD_MELEE = NpcID.RAIDS_VANGUARD_MELEE;
    public static final int NPC_VANGUARD_RANGED = NpcID.RAIDS_VANGUARD_RANGED;
    public static final int NPC_VANGUARD_MAGIC = NpcID.RAIDS_VANGUARD_MAGIC;
    public static final int SPOT_VANGUARD_MAGIC = SpotanimID.RAIDS_VANGUARD_MAGIC;
    public static final Set<Integer> VANGUARD_RANGE_SPOTS = Set.of(
            SpotanimID.RAIDS_VANGUARD_RANGE_0,
            SpotanimID.RAIDS_VANGUARD_RANGE_1,
            SpotanimID.RAIDS_VANGUARD_RANGE_2
    );

    public static final int NPC_MUTTADILE_SUBMERGED = NpcID.RAIDS_DOGODILE_SUBMERGED;
    public static final int NPC_MUTTADILE_BABY = NpcID.RAIDS_DOGODILE_JUNIOR;
    public static final int NPC_MUTTADILE_BIG = NpcID.RAIDS_DOGODILE;
    public static final int NPC_MUTTADILE_TREE = NpcID.RAIDS_DOGODILE_MEAT_TREE;
    public static final int OBJ_MEAT_TREE_FULL = ObjectID.RAIDS_MEAT_TREE_FULL;
    public static final int ANIM_MUTTADILE_SLAM = AnimationID.DOHGADYLE_SLAM;

    public static final int NPC_GUARDIAN_LEFT = NpcID.RAIDS_STONEGUARDIANS_LEFT;
    public static final int NPC_GUARDIAN_RIGHT = NpcID.RAIDS_STONEGUARDIANS_RIGHT;
    public static final int OBJ_GUARDIANS_PICKAXE = ObjectID1.RAIDS_STONEGUARDIANS_PICKAXE;

    public static final int NPC_SHAMAN_A = NpcID.RAIDS_LIZARDSHAMAN_A;
    public static final int NPC_SHAMAN_B = NpcID.RAIDS_LIZARDSHAMAN_B;
    public static final int SPOT_SHAMAN_SPIT = SpotanimID.LIZARDSHAMAN_SPIT_ACID;
    public static final int SPOT_SHAMAN_SPLASH = SpotanimID.LIZARDSHAMAN_ACID_SPLASH;
    public static final int SPOT_SHAMAN_SPAWN_EXPLODE = SpotanimID.LIZARDSHAMAN_SPAWN_EXPLODE;

    public static final Set<Integer> MYSTIC_NPC_IDS = Set.of(
            NpcID.RAIDS_SKELETONMYSTIC_A,
            NpcID.RAIDS_SKELETONMYSTIC_B,
            NpcID.RAIDS_SKELETONMYSTIC_C
    );
    public static final int SPOT_MYSTIC_MAGE_PURPLE = SpotanimID.SKELETON_BIG_CASTING_PURPLE;
    public static final int SPOT_MYSTIC_MAGE_RED = SpotanimID.SKELETON_BIG_CASTING_RED;

    // --- Prep / Farming / Storage ---
    public static final Set<Integer> STORAGE_UNIT_OBJ_IDS = Set.of(
            ObjectID.RAIDS_STORAGE_1,
            ObjectID.RAIDS_STORAGE_2,
            ObjectID.RAIDS_STORAGE_3,
            ObjectID1.RAIDS_STORAGE_4,
            ObjectID.RAIDS_STORAGE_LOBBY
    );
    public static final int OBJ_GOURD_TREE = ObjectID.RAIDS_GOURD_TREE;
    public static final int OBJ_FARMING_PATCH_EMPTY = ObjectID.RAIDS_PATCH_EMPTY;
    public static final Set<Integer> FARMING_PATCH_READY_IDS = Set.of(
            ObjectID.RAIDS_PATCH_NOXIFER_FULLYGROWN,
            ObjectID.RAIDS_PATCH_GOLPAR_FULLYGROWN,
            ObjectID.RAIDS_PATCH_BUCHU_FULLYGROWN
    );
    public static final int OBJ_ENERGY_POOL = ObjectID.RAIDS_ENERGY_POOL;

    // --- CoX Raid Potions (strong -> normal -> weak, lowest dose first) ---
    public static final int[] XERICS_AID_LOW_TO_HIGH_IDS = {
            ItemID.RAIDS_VIAL_XERICAID_STRONG_1,
            ItemID.RAIDS_VIAL_XERICAID_STRONG_2,
            ItemID.RAIDS_VIAL_XERICAID_STRONG_3,
            ItemID.RAIDS_VIAL_XERICAID_STRONG_4,
            ItemID.RAIDS_VIAL_XERICAID_1,
            ItemID.RAIDS_VIAL_XERICAID_2,
            ItemID.RAIDS_VIAL_XERICAID_3,
            ItemID.RAIDS_VIAL_XERICAID_4,
            ItemID.RAIDS_VIAL_XERICAID_WEAK_1,
            ItemID.RAIDS_VIAL_XERICAID_WEAK_2,
            ItemID.RAIDS_VIAL_XERICAID_WEAK_3,
            ItemID.RAIDS_VIAL_XERICAID_WEAK_4
    };

    public static final int[] REVITALISATION_LOW_TO_HIGH_IDS = {
            ItemID.RAIDS_VIAL_REVITALISATION_STRONG_1,
            ItemID.RAIDS_VIAL_REVITALISATION_STRONG_2,
            ItemID.RAIDS_VIAL_REVITALISATION_STRONG_3,
            ItemID.RAIDS_VIAL_REVITALISATION_STRONG_4,
            ItemID.RAIDS_VIAL_REVITALISATION_1,
            ItemID.RAIDS_VIAL_REVITALISATION_2,
            ItemID.RAIDS_VIAL_REVITALISATION_3,
            ItemID.RAIDS_VIAL_REVITALISATION_4,
            ItemID.RAIDS_VIAL_REVITALISATION_WEAK_1,
            ItemID.RAIDS_VIAL_REVITALISATION_WEAK_2,
            ItemID.RAIDS_VIAL_REVITALISATION_WEAK_3,
            ItemID.RAIDS_VIAL_REVITALISATION_WEAK_4
    };

    public static final int[] OVERLOAD_LOW_TO_HIGH_IDS = {
            ItemID.RAIDS_VIAL_OVERLOAD_STRONG_1,
            ItemID.RAIDS_VIAL_OVERLOAD_STRONG_2,
            ItemID.RAIDS_VIAL_OVERLOAD_STRONG_3,
            ItemID.RAIDS_VIAL_OVERLOAD_STRONG_4,
            ItemID.RAIDS_VIAL_OVERLOAD_1,
            ItemID.RAIDS_VIAL_OVERLOAD_2,
            ItemID.RAIDS_VIAL_OVERLOAD_3,
            ItemID.RAIDS_VIAL_OVERLOAD_4,
            ItemID.RAIDS_VIAL_OVERLOAD_WEAK_1,
            ItemID.RAIDS_VIAL_OVERLOAD_WEAK_2,
            ItemID.RAIDS_VIAL_OVERLOAD_WEAK_3,
            ItemID.RAIDS_VIAL_OVERLOAD_WEAK_4
    };

    public static final int[] PRAYER_ENHANCE_LOW_TO_HIGH_IDS = {
            ItemID.RAIDS_VIAL_PRAYER_STRONG_1,
            ItemID.RAIDS_VIAL_PRAYER_STRONG_2,
            ItemID.RAIDS_VIAL_PRAYER_STRONG_3,
            ItemID.RAIDS_VIAL_PRAYER_STRONG_4,
            ItemID.RAIDS_VIAL_PRAYER_1,
            ItemID.RAIDS_VIAL_PRAYER_2,
            ItemID.RAIDS_VIAL_PRAYER_3,
            ItemID.RAIDS_VIAL_PRAYER_4,
            ItemID.RAIDS_VIAL_PRAYER_WEAK_1,
            ItemID.RAIDS_VIAL_PRAYER_WEAK_2,
            ItemID.RAIDS_VIAL_PRAYER_WEAK_3,
            ItemID.RAIDS_VIAL_PRAYER_WEAK_4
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

    public static final int[] STAMINA_LOW_TO_HIGH_IDS = {
            ItemID._1DOSESTAMINA,
            ItemID._2DOSESTAMINA,
            ItemID._3DOSESTAMINA,
            ItemID._4DOSESTAMINA
    };

    public static final int[] EXTENDED_ANTIVENOM_LOW_TO_HIGH_IDS = {
            ItemID.EXTENDED_ANTIVENOM_1,
            ItemID.EXTENDED_ANTIVENOM_2,
            ItemID.EXTENDED_ANTIVENOM_3,
            ItemID.EXTENDED_ANTIVENOM_4
    };

    public static final int[] ANTIVENOM_PLUS_LOW_TO_HIGH_IDS = {
            ItemID.ANTIVENOM_1,
            ItemID.ANTIVENOM_2,
            ItemID.ANTIVENOM_3,
            ItemID.ANTIVENOM_4
    };

    public static final int[] ANTIDOTE_PP_LOW_TO_HIGH_IDS = {
            ItemID.ANTIDOTE__1,
            ItemID.ANTIDOTE__2,
            ItemID.ANTIDOTE__3,
            ItemID.ANTIDOTE__4
    };

    public static final int[] SUPERANTIPOISON_LOW_TO_HIGH_IDS = {
            ItemID._1DOSE2ANTIPOISON,
            ItemID._2DOSE2ANTIPOISON,
            ItemID._3DOSE2ANTIPOISON,
            ItemID._4DOSE2ANTIPOISON
    };

    public static final Set<Integer> SOLID_FOOD_IDS = Set.of(
            ItemID.RAIDS_BAT6_COOKED,
            ItemID.RAIDS_BAT5_COOKED,
            ItemID.RAIDS_BAT4_COOKED,
            ItemID.RAIDS_BAT3_COOKED,
            ItemID.RAIDS_BAT2_COOKED,
            ItemID.RAIDS_BAT1_COOKED,
            ItemID.RAIDS_BAT0_COOKED,
            ItemID.RAIDS_FISH6_COOKED,
            ItemID.RAIDS_FISH5_COOKED,
            ItemID.RAIDS_FISH4_COOKED,
            ItemID.RAIDS_FISH3_COOKED,
            ItemID.RAIDS_FISH2_COOKED,
            ItemID.RAIDS_FISH1_COOKED,
            ItemID.RAIDS_FISH0_COOKED,
            ItemID.ANGLERFISH,
            ItemID.MANTARAY,
            ItemID.DARK_CRAB,
            ItemID.SHARK,
            ItemID.POTATO_TUNA_SWEETCORN,
            ItemID.SEATURTLE,
            ItemID.MONKFISH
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
    public static final int[] ASSEMBLER_IDS = {
            ItemID.AVAS_ASSEMBLER,
            ItemID.AVAS_ASSEMBLER_TROUVER,
            ItemID.AVAS_ASSEMBLER_MASORI,
            ItemID.AVAS_ASSEMBLER_MASORI_TROUVER,
            ItemID.DIZANAS_QUIVER_CHARGED,
            ItemID.DIZANAS_QUIVER_CHARGED_TROUVER,
            ItemID.DIZANAS_QUIVER_INFINITE,
            ItemID.DIZANAS_QUIVER_INFINITE_TROUVER
    };
    public static final int[] AVERNIC_DEFENDER_IDS = {
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
            ItemID.DRAGON_PARRYINGDAGGER,
            ItemID.DRAGON_PARRYINGDAGGER_T,
            ItemID.DRAGON_PARRYINGDAGGER_TROUVER,
            ItemID.DRAGON_PARRYINGDAGGER_T_TROUVER
    };
    public static final int[] FANG_IDS = {
            ItemID.OSMUMTENS_FANG,
            ItemID.OSMUMTENS_FANG_ORNAMENT
    };
    public static final int[] TRIDENT_SWAMP_IDS = {
            ItemID.TOXIC_TOTS_CHARGED,
            ItemID.TOXIC_TOTS_CHARGED_ORN,
            ItemID.TOXIC_TOTS_I_CHARGED,
            ItemID.TOXIC_TOTS_I_CHARGED_ORN,
            ItemID.TOTS_CHARGED,
            ItemID.TOTS_CHARGED_ORN,
            ItemID.TOTS_I_CHARGED,
            ItemID.TOTS_I_CHARGED_ORN,
            ItemID.SANGUINESTI_STAFF,
            ItemID.SANGUINESTI_STAFF_OR
    };
    public static final int[] AHRIM_BODY_IDS = {
            ItemID.BARROWS_AHRIM_BODY,
            ItemID.BARROWS_AHRIM_BODY_100,
            ItemID.BARROWS_AHRIM_BODY_75,
            ItemID.BARROWS_AHRIM_BODY_50,
            ItemID.BARROWS_AHRIM_BODY_25,
            ItemID.BARROWS_AHRIM_BODY_ORNAMENT,
            ItemID.BARROWS_AHRIM_BODY_ORNAMENT_100,
            ItemID.BARROWS_AHRIM_BODY_ORNAMENT_75,
            ItemID.BARROWS_AHRIM_BODY_ORNAMENT_50,
            ItemID.BARROWS_AHRIM_BODY_ORNAMENT_25
    };
    public static final int[] AHRIM_LEGS_IDS = {
            ItemID.BARROWS_AHRIM_LEGS,
            ItemID.BARROWS_AHRIM_LEGS_100,
            ItemID.BARROWS_AHRIM_LEGS_75,
            ItemID.BARROWS_AHRIM_LEGS_50,
            ItemID.BARROWS_AHRIM_LEGS_25,
            ItemID.BARROWS_AHRIM_LEGS_ORNAMENT,
            ItemID.BARROWS_AHRIM_LEGS_ORNAMENT_100,
            ItemID.BARROWS_AHRIM_LEGS_ORNAMENT_75,
            ItemID.BARROWS_AHRIM_LEGS_ORNAMENT_50,
            ItemID.BARROWS_AHRIM_LEGS_ORNAMENT_25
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
    public static final int[] ELIDINIS_WARD_IDS = {
            ItemID.ELIDINIS_WARD,
            ItemID.ELIDINIS_WARD_FORTIFIED,
            ItemID.ELIDINIS_WARD_ORNAMENT
    };
    public static final int[] PICKAXE_IDS = {
            ItemID.CRYSTAL_PICKAXE,
            ItemID.INFERNAL_PICKAXE,
            ItemID.DRAGON_PICKAXE,
            ItemID.DRAGON_PICKAXE_PRETTY
    };
    public static final int[] AXE_IDS = {
            ItemID.CRYSTAL_AXE,
            ItemID.INFERNAL_AXE,
            ItemID.DRAGON_AXE
    };
    public static final int[] DWH_OR_BGS_IDS = {
            ItemID.DRAGON_WARHAMMER,
            ItemID.BGS,
            ItemID.BGSG,
            ItemID.ELDER_MAUL
    };
}
