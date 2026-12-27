package net.runelite.client.plugins.microbot.maggotking;

import com.google.common.collect.ImmutableSet;
import net.runelite.api.coords.WorldPoint;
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
 * Single source of truth for locally verified RuneLite gameval IDs and world coordinates
 * covering the Aranei scout rescue, Sangvesti bank chest, and Maggot King encounter.
 */
public final class MaggotKingIds
{
    private MaggotKingIds()
    {
    }

    // =========================================================================
    // NPC IDs
    // =========================================================================

    public static final int NPC_MAGGOT_KING = NpcID.MAGGOT_KING;
    public static final int NPC_MAGGOT_KING_CORPSE = NpcID.MAGGOT_KING_CORPSE;
    public static final int NPC_UR_MAGGOT_LARVAE = NpcID.UR_MAGGOT_LARVAE;
    public static final int NPC_MAGGOT_KING_PET = NpcID.MAGGOT_KING_PET;

    public static final int NPC_ARANEI_SCOUT_BULLY = NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_BULLY;
    public static final int NPC_SANGUIDAE_BULLY = NpcID.CASTLE_DRAKAN_SANGUIDAE_ARANEI_BULLY;

    public static final int NPC_ARANEI_SCOUT_WEST = NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_WEST;
    public static final int NPC_ARANEI_SCOUT_MULTI_WEST = NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_MULTI_WEST;
    public static final int NPC_ARANEI_SCOUT_EAST = NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_EAST;
    public static final int NPC_ARANEI_SCOUT_MULTI_EAST = NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_MULTI_EAST;

    public static final int NPC_ARANEI_DEATH_HELPER_1OP = NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER_1OP;
    public static final int NPC_ARANEI_DEATH_HELPER_3OP = NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER_3OP;

    public static final int NPC_DIRE_BAT = NpcID.VAMPYRIUM_DIRE_BAT;

    public static final Set<Integer> WEST_SCOUT_NPC_IDS = ImmutableSet.of(
            NPC_ARANEI_SCOUT_WEST,
            NPC_ARANEI_SCOUT_MULTI_WEST
    );

    public static final Set<Integer> EAST_SCOUT_NPC_IDS = ImmutableSet.of(
            NPC_ARANEI_SCOUT_EAST,
            NPC_ARANEI_SCOUT_MULTI_EAST
    );

    public static final Set<Integer> DEATH_HELPER_NPC_IDS = ImmutableSet.of(
            NPC_ARANEI_DEATH_HELPER_1OP,
            NPC_ARANEI_DEATH_HELPER_3OP
    );

    // =========================================================================
    // Object IDs (ObjectID1)
    // =========================================================================

    public static final int OBJ_VAMPYRIUM_PORTAL = ObjectID1.MYQ6_VAMPYRIUM_PORTAL;
    public static final int OBJ_VAMPYRIUM_PORTAL_VIS = ObjectID1.MYQ6_VAMPYRIUM_PORTAL_VIS;

    public static final int OBJ_BANKCHEST_BASE = ObjectID1.AMENITY_BANKCHEST_SANGVESTI;
    public static final int OBJ_BANKCHEST_UNBUILT = ObjectID1.AMENITY_BANKCHEST_SANGVESTI_UNBUILT;
    public static final int OBJ_BANKCHEST_BUILT = ObjectID1.AMENITY_BANKCHEST_SANGVESTI_BUILT;

    public static final int OBJ_SANGVESTI_ALTAR = ObjectID1.ALTAR_DRAKAN01_CHAPEL01_USABLE;

    public static final int OBJ_ROCKSLIDE_DOWN = ObjectID1.VOROS_ROCKSLIDE02_SHORTCUT_DOWN;
    public static final int OBJ_ROCKSLIDE_UP = ObjectID1.VOROS_ROCKSLIDE02_SHORTCUT_UP_OP;
    public static final int OBJ_PILLAR_SHORTCUT = ObjectID1.VAMPYRIUM_STEPPING_STONE_SHORTCUT_PILLAR_OP;
    public static final int OBJ_PILLAR_RUBBLE = ObjectID1.VAMPYRIUM_STEPPING_STONE_NOCLEARED;
    public static final int OBJ_PILLAR_CLEARED = ObjectID1.VAMPYRIUM_STEPPING_STONE_HASCLEARED;
    public static final int OBJ_BUSH_SHORTCUT = ObjectID1.BUSH_SHORTCUT;

    public static final int OBJ_LAIR_DOOR = ObjectID1.DARKWOOD_TREE_DOORWAY01;
    public static final int OBJ_LAIR_DOOR_4X3 = ObjectID1.DARKWOOD_TREE_DOORWAY01_4X3;
    public static final int OBJ_LAIR_EXIT = ObjectID1.DARKWOOD_TREE_DOORWAY01_EXIT;
    public static final int OBJ_LAIR_ESCAPE = ObjectID1.DARKWOOD_TREE_DOORWAY01_ESCAPE;
    public static final int OBJ_SCOREBOARD = ObjectID1.SCOREBOARD_MAGGGOT01_DEFAULT01;

    public static final int OBJ_POISONOUS_BILE = ObjectID1.MAGGOT_KING_POISONOUS_BILE;
    public static final int OBJ_STICKY_BILE = ObjectID1.MAGGOT_KING_STICKY_BILE;
    public static final int OBJ_CARRION_GROUND = ObjectID1.MAGGOT_KING_BLOOD;
    public static final int OBJ_HEAD_CLICKBOX = ObjectID1.MAGGOT_KING_HEAD_CLICKBOX;

    public static final Set<Integer> VAMPYRIUM_PORTAL_IDS = ImmutableSet.of(
            OBJ_VAMPYRIUM_PORTAL,
            OBJ_VAMPYRIUM_PORTAL_VIS
    );

    public static final Set<Integer> LAIR_DOOR_IDS = ImmutableSet.of(
            OBJ_LAIR_DOOR,
            OBJ_LAIR_DOOR_4X3
    );

    // =========================================================================
    // Animations
    // =========================================================================

    public static final int ANIM_RANGED_ATTACK = AnimationID.MAGGOT_KING_RANGEATTACK;
    public static final int ANIM_MAGIC_ATTACK = AnimationID.MAGGOT_KING_MAGEATTACK;
    public static final int ANIM_MELEE_ATTACK = AnimationID.MAGGOT_KING_MELEEATTACK;

    public static final int ANIM_SCREECH = AnimationID.MAGGOT_KING_SCREECH;
    public static final int ANIM_VFX_SCREECH_01 = AnimationID.VFX_MAGGOT_KING_SCREECH_01;
    public static final int ANIM_VFX_SCREECH_02 = AnimationID.VFX_MAGGOT_KING_SCREECH_02;

    public static final int ANIM_IDLE = AnimationID.NPC_MAGGOT_KING_IDLE_01;
    public static final int ANIM_WALK_FORWARD = AnimationID.NPC_MAGGOT_KING_WALK_FORWARD_01;
    public static final int ANIM_WALK_FORWARD_MELEE = AnimationID.NPC_MAGGOT_KING_WALK_FORWARD_MELEE_01;
    public static final int ANIM_WALK_BACKWARD = AnimationID.NPC_MAGGOT_KING_WALK_BACKWARD_01;
    public static final int ANIM_WALK_BACKWARD_MELEE = AnimationID.NPC_MAGGOT_KING_WALK_BACKWARD_MELEE_01;
    public static final int ANIM_WALK_RIGHT = AnimationID.NPC_MAGGOT_KING_WALK_RIGHT_01;
    public static final int ANIM_WALK_LEFT = AnimationID.NPC_MAGGOT_KING_WALK_LEFT_01;

    public static final int ANIM_DEATH_01 = AnimationID.NPC_MAGGOT_KING_DEATH_01;
    public static final int ANIM_DEATH_02 = AnimationID.NPC_MAGGOT_KING_DEATH_02;
    public static final int ANIM_DEATH_03 = AnimationID.NPC_MAGGOT_KING_DEATH_03;

    public static final int ANIM_LARVA_FLY = AnimationID.UR_MAGGOT_LARVAE_FLY;

    public static final Set<Integer> SCREECH_ANIM_IDS = ImmutableSet.of(
            ANIM_SCREECH,
            ANIM_VFX_SCREECH_01,
            ANIM_VFX_SCREECH_02
    );

    public static final Set<Integer> DEATH_ANIM_IDS = ImmutableSet.of(
            ANIM_DEATH_01,
            ANIM_DEATH_02,
            ANIM_DEATH_03
    );

    public static final Set<Integer> KNOWN_BOSS_ANIM_IDS = ImmutableSet.of(
            ANIM_RANGED_ATTACK,
            ANIM_MAGIC_ATTACK,
            ANIM_MELEE_ATTACK,
            ANIM_SCREECH,
            ANIM_VFX_SCREECH_01,
            ANIM_VFX_SCREECH_02,
            ANIM_IDLE,
            ANIM_WALK_FORWARD,
            ANIM_WALK_FORWARD_MELEE,
            ANIM_WALK_BACKWARD,
            ANIM_WALK_BACKWARD_MELEE,
            ANIM_WALK_RIGHT,
            ANIM_WALK_LEFT,
            ANIM_DEATH_01,
            ANIM_DEATH_02,
            ANIM_DEATH_03
    );

    // =========================================================================
    // Spotanims & Projectiles
    // =========================================================================

    public static final int SPOT_POISON_PROJECTILE = SpotanimID.MAGGOT_KING_POISON_PROJECTILE;
    public static final int SPOT_MAGIC_BILE_PROJECTILE = SpotanimID.VFX_DOOM_BOSS_BLOOD_PROJECTILE;
    public static final int SPOT_SCREECH_01 = SpotanimID.VFX_MAGGOT_KING_SCREECH_01;
    public static final int SPOT_SCREECH_02 = SpotanimID.VFX_MAGGOT_KING_SCREECH_02;
    public static final int SPOT_DEATH_01 = SpotanimID.VFX_MAGGOT_KING_DEATH_01;

    public static final int SPOT_BLOOD_PROJ_BIG = SpotanimID.MAGGOT_KING_BLOOD_PROJECTILE_BIG;
    public static final int SPOT_BLOOD_PROJ_SMALL = SpotanimID.MAGGOT_KING_BLOOD_PROJECTILE_SMALL;
    public static final int SPOT_BLOOD_GROUND_HIT = SpotanimID.MAGGOT_KING_BLOOD_GROUND_HIT;
    public static final int SPOT_GROUND_DESPAWN = SpotanimID.MAGGOT_KING_GROUND_DESPAWN;
    public static final int SPOT_BLOOD_GROUND_IDLE = SpotanimID.MAGGOT_KING_BLOOD_GROUND_IDLE;
    public static final int SPOT_BLOOD_GROUND_DESPAWN = SpotanimID.MAGGOT_KING_BLOOD_GROUND_DESPAWN;

    public static final Set<Integer> SCREECH_SPOTANIM_IDS = ImmutableSet.of(
            SPOT_SCREECH_01,
            SPOT_SCREECH_02
    );

    public static final Set<Integer> CARRION_PROJECTILE_IDS = ImmutableSet.of(
            SPOT_BLOOD_PROJ_BIG,
            SPOT_BLOOD_PROJ_SMALL
    );

    public static final Set<Integer> KNOWN_PROJECTILE_IDS = ImmutableSet.of(
            SPOT_POISON_PROJECTILE,
            SPOT_MAGIC_BILE_PROJECTILE,
            SPOT_BLOOD_PROJ_BIG,
            SPOT_BLOOD_PROJ_SMALL
    );

    // =========================================================================
    // Sound Effects
    // =========================================================================

    public static final int SFX_SCREECH_01 = SoundEffectID.MYQ6_MAGGOT_KING_SCREECH_01;
    public static final int SFX_SCREECH_CHARGE_01 = SoundEffectID.MYQ6_MAGGOT_KING_SCREECH_CHARGE_01;

    public static final int SFX_RANGED_01 = SoundEffectID.MYQ6_MAGGOT_KING_RANGED_ATTACK_01;
    public static final int SFX_RANGED_02 = SoundEffectID.MYQ6_MAGGOT_KING_RANGED_ATTACK_02;
    public static final int SFX_RANGED_IMPACT_01 = SoundEffectID.MYQ6_MAGGOT_KING_RANGED_ATTACK_IMPACT_01;

    public static final int SFX_MAGIC_02 = SoundEffectID.MYQ6_MAGGOT_KING_MAGIC_ATTACK_02;
    public static final int SFX_MAGIC_IMPACT_01 = SoundEffectID.MYQ6_MAGGOT_KING_MAGIC_ATTACK_IMPACT_01;

    public static final int SFX_LARVA_SPAWN_01 = SoundEffectID.MYQ6_MAGGOT_KING_UR_MAGGOT_LARVAE_SPAWN_01;

    public static final Set<Integer> MELEE_SOUND_IDS = ImmutableSet.of(
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_01,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_02,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_03,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_04,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_05,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_06,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_01,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_02,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_03,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_04,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_05,
            SoundEffectID.MYQ6_MAGGOT_KING_MELEE_ATTACK_FS_06
    );

    public static final Set<Integer> SCREECH_SOUND_IDS = ImmutableSet.of(
            SFX_SCREECH_01,
            SFX_SCREECH_CHARGE_01
    );

    public static final Set<Integer> RANGED_SOUND_IDS = ImmutableSet.of(
            SFX_RANGED_01,
            SFX_RANGED_02
    );

    // =========================================================================
    // Varbits & VarPlayers
    // =========================================================================

    public static final int VARBIT_MYQ6 = VarbitID.MYQ6;
    public static final int VARBIT_IN_VAMPYRIUM = VarbitID.IN_VAMPYRIUM;
    public static final int VARBIT_ARANEI_SAVED = VarbitID.VAMPYRIUM_TRAVERSAL_ARANEI_SAVED;
    public static final int VARBIT_ARANEI_TALKED_AFTER = VarbitID.VAMPYRIUM_TRAVERSAL_ARANEI_SAVED_TALKED_AFTER;
    public static final int VARBIT_PILLAR_ROCK_MINED = VarbitID.VAMPYRIUM_TRAVERSAL_ROCK_MINED;
    public static final int VARBIT_BANKCHEST_BUILT = VarbitID.AMENITY_BANKCHEST_SANGVESTI;
    public static final int VARBIT_MAGGOT_KING_ENTERED = VarbitID.MAGGOT_KING_ENTERED;
    public static final int VARBIT_REDUCED_DEATH_FEE_KILLS = VarbitID.MAGGOT_KING_REDUCED_DEATH_FEE_KILLS;
    public static final int VARBIT_MEDAL_PRAYER_TIMER = VarbitID.ZAROSIAN_MEDAL_PRAYER_TIMER;

    public static final int VARBIT_RESURRECTION_ACTIVE = VarbitID.ARCEUUS_RESURRECTION_ACTIVE;
    public static final int VARBIT_RESURRECTION_COOLDOWN = VarbitID.ARCEUUS_RESURRECTION_COOLDOWN;
    public static final int VARBIT_SPELLBOOK = VarbitID.SPELLBOOK;

    public static final int VARP_MAGGOT_KING_KILLS = VarPlayerID.TOTAL_MAGGOT_KING_KILLS;
    public static final int VARP_MAGGOT_KING_ATTEMPTS = VarPlayerID.MAGGOT_KING_ATTEMPTS;
    public static final int VARP_SA_ENERGY = VarPlayerID.SA_ENERGY;
    public static final int VARP_SA_ATTACK = VarPlayerID.SA_ATTACK;
    public static final int VARP_POISON = VarPlayerID.POISON;

    // =========================================================================
    // Items
    // =========================================================================

    public static final int ITEM_DRAKANS_MEDALLION = ItemID.DRAKANS_MEDALLION;
    public static final int ITEM_MAGIC_STONE = ItemID.POH_MAGIC_CRYSTAL;
    public static final int ITEM_CUPRONICKEL_BAR = ItemID.CUPRONICKEL_BAR;
    public static final int ITEM_ADAMANTITE_BAR = ItemID.ADAMANTITE_BAR;
    public static final int ITEM_IRONWOOD_PLANK = ItemID.PLANK_IRONWOOD;

    public static final int[] HAMMER_IDS = {
            ItemID.HAMMER,
            ItemID.IMCANDO_HAMMER,
            ItemID.IMCANDO_HAMMER_OFFHAND,
            ItemID.HALLOWED_HAMMER
    };

    public static final int[] SAW_IDS = {
            ItemID.POH_SAW,
            ItemID.EYEGLO_CRYSTAL_SAW,
            ItemID.WEARABLE_SAW,
            ItemID.WEARABLE_SAW_OFFHAND
    };

    public static final int[] PICKAXE_IDS = {
            ItemID.CRYSTAL_PICKAXE,
            ItemID.DRAGON_PICKAXE,
            ItemID.INFERNAL_PICKAXE,
            ItemID.RUNE_PICKAXE,
            ItemID.ADAMANT_PICKAXE,
            ItemID.MITHRIL_PICKAXE,
            ItemID.BLACK_PICKAXE,
            ItemID.STEEL_PICKAXE,
            ItemID.IRON_PICKAXE,
            ItemID.BRONZE_PICKAXE
    };

    public static final int[] ANTIVENOM_PLUS_IDS = {
            ItemID.EXTENDED_ANTIVENOM_4,
            ItemID.EXTENDED_ANTIVENOM_3,
            ItemID.EXTENDED_ANTIVENOM_2,
            ItemID.EXTENDED_ANTIVENOM_1,
            ItemID.ANTIVENOM_4,
            ItemID.ANTIVENOM_3,
            ItemID.ANTIVENOM_2,
            ItemID.ANTIVENOM_1,
            ItemID.ANTIVENOM4,
            ItemID.ANTIVENOM3,
            ItemID.ANTIVENOM2,
            ItemID.ANTIVENOM1
    };

    public static final int[] DIVINE_BASTION_IDS = {
            ItemID._4DOSEDIVINEBASTION,
            ItemID._3DOSEDIVINEBASTION,
            ItemID._2DOSEDIVINEBASTION,
            ItemID._1DOSEDIVINEBASTION
    };

    public static final int[] BASTION_IDS = {
            ItemID._4DOSEBASTION,
            ItemID._3DOSEBASTION,
            ItemID._2DOSEBASTION,
            ItemID._1DOSEBASTION
    };

    public static final int[] DIVINE_RANGING_IDS = {
            ItemID._4DOSEDIVINERANGE,
            ItemID._3DOSEDIVINERANGE,
            ItemID._2DOSEDIVINERANGE,
            ItemID._1DOSEDIVINERANGE
    };

    public static final int[] RANGING_IDS = {
            ItemID._4DOSERANGERSPOTION,
            ItemID._3DOSERANGERSPOTION,
            ItemID._2DOSERANGERSPOTION,
            ItemID._1DOSERANGERSPOTION
    };

    public static final int[] DIVINE_SUPER_COMBAT_IDS = {
            ItemID._4DOSEDIVINECOMBAT,
            ItemID._3DOSEDIVINECOMBAT,
            ItemID._2DOSEDIVINECOMBAT,
            ItemID._1DOSEDIVINECOMBAT
    };

    public static final int[] SUPER_COMBAT_IDS = {
            ItemID._4DOSE2COMBAT,
            ItemID._3DOSE2COMBAT,
            ItemID._2DOSE2COMBAT,
            ItemID._1DOSE2COMBAT
    };

    public static final int[] SANFEW_IDS = {
            ItemID.SANFEW_SALVE_4_DOSE,
            ItemID.SANFEW_SALVE_3_DOSE,
            ItemID.SANFEW_SALVE_2_DOSE,
            ItemID.SANFEW_SALVE_1_DOSE
    };

    public static final int[] SUPER_RESTORE_IDS = {
            ItemID._4DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._1DOSE2RESTORE
    };

    public static final int[] PRAYER_POTION_IDS = {
            ItemID._4DOSEPRAYERRESTORE,
            ItemID._3DOSEPRAYERRESTORE,
            ItemID._2DOSEPRAYERRESTORE,
            ItemID._1DOSEPRAYERRESTORE
    };

    public static final int[] SARADOMIN_BREW_IDS = {
            ItemID._4DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._1DOSEPOTIONOFSARADOMIN
    };

    public static final int[] SURGE_POTION_IDS = {
            ItemID._4DOSESURGE,
            ItemID._3DOSESURGE,
            ItemID._2DOSESURGE,
            ItemID._1DOSESURGE
    };

    public static final int[] RUNE_POUCH_IDS = {
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    public static final int ITEM_SERPENTINE_HELM_UNCHARGED = ItemID.SERPENTINE_HELM;
    public static final int ITEM_SERPENTINE_HELM_CHARGED = ItemID.SERPENTINE_HELM_CHARGED;
    public static final int ITEM_SERPENTINE_HELM_CHARGED_CYAN = ItemID.SERPENTINE_HELM_CHARGED_CYAN;
    public static final int ITEM_SERPENTINE_HELM_CHARGED_RED = ItemID.SERPENTINE_HELM_CHARGED_RED;

    public static final Set<Integer> SERPENTINE_HELM_CHARGED_IDS = ImmutableSet.of(
            ITEM_SERPENTINE_HELM_CHARGED,
            ITEM_SERPENTINE_HELM_CHARGED_CYAN,
            ITEM_SERPENTINE_HELM_CHARGED_RED
    );

    public static final int[] SERPENTINE_HELM_ACCEPTED_IDS = {
            ITEM_SERPENTINE_HELM_UNCHARGED,
            ITEM_SERPENTINE_HELM_CHARGED,
            ITEM_SERPENTINE_HELM_CHARGED_CYAN,
            ITEM_SERPENTINE_HELM_CHARGED_RED
    };
    public static final int ITEM_INOCULATION_BRACELET = ItemID.JEWL_BRACELET_OF_INNOCULATION;
    public static final int ITEM_STYMPHIKE_TARTARE = ItemID.STYMPHIKE_TARTARE;
    public static final int ITEM_DULL_ANCIENT_MEDAL = ItemID.DULL_ZAROSIAN_MEDAL;
    public static final int ITEM_BOOK_OF_THE_DEAD = ItemID.BOOK_OF_THE_DEAD;
    public static final int ITEM_HOUSE_TAB = ItemID.POH_TABLET_TELEPORTTOHOUSE;
    public static final int ITEM_ROYAL_SEED_POD = ItemID.MM2_ROYAL_SEED_POD;
    public static final int ITEM_CRYSTAL_SAW = ItemID.EYEGLO_CRYSTAL_SAW;

    // Key weapons for classification & spec energy cost checks
    public static final int ITEM_ASCENSION_CROSSBOWS = ItemID.ASCENSION_CROSSBOWS;
    public static final int ITEM_ZARYTE_XBOW = ItemID.ZARYTE_XBOW;
    public static final int ITEM_DRAGONHUNTER_XBOW = ItemID.DRAGONHUNTER_XBOW;
    public static final int ITEM_DRAGON_XBOW = ItemID.XBOWS_CROSSBOW_DRAGON;
    public static final int ITEM_HEAVY_BALLISTA = ItemID.HEAVY_BALLISTA;
    public static final int ITEM_OBLIGATOR = ItemID.OBLIGATOR;
    public static final int ITEM_INQUISITORS_MACE = ItemID.INQUISITORS_MACE;
    public static final int ITEM_SCYTHE_OF_VITUR = ItemID.SCYTHE_OF_VITUR;
    public static final int ITEM_SOULREAPER = ItemID.SOULREAPER;
    public static final int ITEM_ABYSSAL_BLUDGEON = ItemID.ABYSSAL_BLUDGEON;
    public static final int ITEM_ZOMBIE_AXE = ItemID.ZOMBIE_AXE;
    public static final int ITEM_ELDER_MAUL = ItemID.ELDER_MAUL;
    public static final int ITEM_DHAROK_GREATAXE = ItemID.BARROWS_DHAROK_WEAPON;
    public static final int ITEM_VENATOR_BOW = ItemID.VENATOR_BOW;
    public static final int ITEM_WEBWEAVER_CHARGED = ItemID.WILD_CAVE_WEBWEAVER_CHARGED;
    public static final int ITEM_SCORCHING_BOW = ItemID.SCORCHING_BOW;
    public static final int ITEM_BOW_OF_FAERDHINEN = ItemID.BOW_OF_FAERDHINEN;
    public static final int ITEM_MAGIC_SHORTBOW_I = ItemID.MAGIC_SHORTBOW_I;
    public static final int ITEM_MAGIC_SHORTBOW = ItemID.MAGIC_SHORTBOW;
    public static final int ITEM_CRIMSON_KISTEN = ItemID.CRIMSON_KISTEN;
    public static final int ITEM_BONE_CLAWS = ItemID.BONE_CLAWS;
    public static final int ITEM_DRAGON_CLAWS = ItemID.DRAGON_CLAWS;
    public static final int ITEM_CRYSTAL_HALBERD = ItemID.CRYSTAL_HALBERD;
    public static final int ITEM_VOIDWAKER = ItemID.VOIDWAKER;
    public static final int ITEM_SGS = ItemID.SGS;
    public static final int ITEM_DRAGON_WARHAMMER = ItemID.DRAGON_WARHAMMER;

    // =========================================================================
    // WorldPoints & Regions
    // =========================================================================

    public static final int REGION_CASTLE_DRAKAN = 12664;
    public static final int REGION_VAMPYRIUM_PORTAL = 10106;
    public static final int REGION_SANGVESTI = 10362;
    public static final int REGION_ARANEI_RESCUE = 10617;
    public static final int REGION_LAIR_OUTSIDE = 10618;
    public static final int REGION_LAIR_TEMPLATE = 11645;

    public static final WorldPoint CASTLE_DRAKAN_PORTAL = new WorldPoint(3161, 7711, 0);
    public static final WorldPoint VAMPYRIUM_PORTAL_ARRIVAL = new WorldPoint(2534, 7843, 0);
    public static final WorldPoint ROCKSLIDE_TOP = new WorldPoint(2554, 7822, 0);
    public static final WorldPoint SANGVESTI_BANK_CHEST = new WorldPoint(2576, 7833, 0);
    public static final WorldPoint SANGVESTI_ALTAR = new WorldPoint(2580, 7848, 0);
    public static final WorldPoint WEST_ARANEI_SCOUT = new WorldPoint(2577, 7818, 0);
    public static final WorldPoint PILLAR_SHORTCUT_SOUTH = new WorldPoint(2572, 7794, 0);
    public static final WorldPoint ARANEI_SCOUT_RESCUE = new WorldPoint(2658, 7792, 0);
    public static final WorldPoint EAST_ARANEI_SCOUT = new WorldPoint(2655, 7817, 0);
    public static final WorldPoint SOUTH_BUSH_SHORTCUT = new WorldPoint(2657, 7816, 0);
    public static final WorldPoint NORTH_BUSH_SHORTCUT = new WorldPoint(2667, 7837, 0);
    public static final WorldPoint LAIR_ENTRANCE = new WorldPoint(2678, 7851, 0);

    public static final int BOSS_SIZE = 5;
    public static final int CORPSE_RESPAWN_TICKS = 9;
    public static final int PILLAR_AGILITY_REQ = 73;
    public static final int ROCKSLIDE_DOWN_AGILITY_REQ = 78;
    public static final int BUSH_AGILITY_REQ = 64;
    public static final int BANK_CHEST_CONSTRUCTION_REQ = 70;
    public static final int EAST_SIDE_X_THRESHOLD = 2610;
}
