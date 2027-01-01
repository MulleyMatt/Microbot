package net.runelite.client.plugins.microbot.madangel;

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
 * covering Wyrmscraig travel, Auchrie bank chest, and both Mad Angel variants.
 */
public final class MadAngelIds
{
    private MadAngelIds()
    {
    }

    // =========================================================================
    // NPC IDs
    // =========================================================================

    public static final int NPC_MAD_ANGEL = NpcID.MAD_ANGEL;
    public static final int NPC_MAD_ANGEL_INITIAL = NpcID.MAD_ANGEL_INITIAL;
    public static final int NPC_MAD_ANGEL_ANIM = NpcID.MAD_ANGEL_ANIM;
    public static final int NPC_MAD_ANGEL_DEAD = NpcID.MAD_ANGEL_DEAD;

    public static final int NPC_MAD_ANGEL_QUEST = NpcID.MAD_ANGEL_QUEST;
    public static final int NPC_MAD_ANGEL_INITIAL_QUEST = NpcID.MAD_ANGEL_INITIAL_QUEST;
    public static final int NPC_MAD_ANGEL_ANIM_QUEST = NpcID.MAD_ANGEL_ANIM_QUEST;
    public static final int NPC_MAD_ANGEL_DEAD_QUEST = NpcID.MAD_ANGEL_DEAD_QUEST;

    public static final int NPC_MAD_ANGEL_CATHEDRAL = NpcID.MAD_ANGEL_CATHEDRAL;
    public static final int NPC_MAD_ANGEL_CATHEDRAL_VIS = NpcID.MAD_ANGEL_CATHEDRAL_VIS;
    public static final int NPC_MAD_ANGEL_CATHEDRAL_VIS_QUEST = NpcID.MAD_ANGEL_CATHEDRAL_VIS_QUEST;

    public static final Set<Integer> AWAKE_POST_QUEST_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL,
            NPC_MAD_ANGEL_ANIM
    );

    public static final Set<Integer> AWAKE_QUEST_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL_QUEST,
            NPC_MAD_ANGEL_ANIM_QUEST
    );

    public static final Set<Integer> AWAKE_BOSS_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL,
            NPC_MAD_ANGEL_ANIM,
            NPC_MAD_ANGEL_QUEST,
            NPC_MAD_ANGEL_ANIM_QUEST
    );

    public static final Set<Integer> DORMANT_WAKE_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL_INITIAL,
            NPC_MAD_ANGEL_INITIAL_QUEST
    );

    public static final Set<Integer> DEAD_BOSS_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL_DEAD,
            NPC_MAD_ANGEL_DEAD_QUEST
    );

    public static final Set<Integer> DORMANT_BOSS_NPC_IDS = ImmutableSet.of(
            NPC_MAD_ANGEL_INITIAL,
            NPC_MAD_ANGEL_DEAD,
            NPC_MAD_ANGEL_INITIAL_QUEST,
            NPC_MAD_ANGEL_DEAD_QUEST,
            NPC_MAD_ANGEL_CATHEDRAL,
            NPC_MAD_ANGEL_CATHEDRAL_VIS,
            NPC_MAD_ANGEL_CATHEDRAL_VIS_QUEST
    );

    public static final Set<Integer> ALL_BOSS_NPC_IDS = ImmutableSet.<Integer>builder()
            .addAll(AWAKE_BOSS_NPC_IDS)
            .addAll(DORMANT_BOSS_NPC_IDS)
            .build();

    // =========================================================================
    // Animations
    // =========================================================================

    public static final int ANIM_INACTIVE = AnimationID.NPC_MAD_ANGEL_INACTIVE;
    public static final int ANIM_SPAWN = AnimationID.NPC_MAD_ANGEL_SPAWN;
    public static final int ANIM_VFX_SPAWN = AnimationID.VFX_MAD_ANGEL_SPAWN;
    public static final int ANIM_IDLE = AnimationID.NPC_MAD_ANGEL_IDLE;
    public static final int ANIM_ATTACK_MELEE = AnimationID.NPC_MAD_ANGEL_ATTACK_MELEE;

    public static final int ANIM_ATTACK_SMITE = AnimationID.NPC_MAD_ANGEL_ATTACK_SMITE;
    public static final int ANIM_VFX_SMITE = AnimationID.VFX_MAD_ANGEL_ATTACK_SMITE;
    public static final int ANIM_ATTACK_SMITE_ENRAGED = AnimationID.NPC_MAD_ANGEL_ATTACK_SMITE_ENRAGED;
    public static final int ANIM_VFX_SMITE_ENRAGED = AnimationID.VFX_MAD_ANGEL_ATTACK_SMITE_ENRAGED;

    public static final int ANIM_SWEEP_RIGHT_01 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_01;
    public static final int ANIM_SWEEP_RIGHT_02 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_02;
    public static final int ANIM_SWEEP_RIGHT_LEFT = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_LEFT;
    public static final int ANIM_SWEEP_RIGHT_RESET = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_RESET;

    public static final int ANIM_SWEEP_LEFT_01 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_01;
    public static final int ANIM_SWEEP_LEFT_02 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_02;
    public static final int ANIM_SWEEP_LEFT_RIGHT = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_RIGHT;
    public static final int ANIM_SWEEP_LEFT_RESET = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_RESET;

    public static final int ANIM_SWEEP_RIGHT_ENRAGED_01 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_ENRAGED_01;
    public static final int ANIM_SWEEP_RIGHT_ENRAGED_02 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_ENRAGED_02;
    public static final int ANIM_SWEEP_RIGHT_LEFT_ENRAGED = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_LEFT_ENRAGED;

    public static final int ANIM_SWEEP_LEFT_ENRAGED_01 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_ENRAGED_01;
    public static final int ANIM_SWEEP_LEFT_ENRAGED_02 = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_ENRAGED_02;
    public static final int ANIM_SWEEP_LEFT_RIGHT_ENRAGED = AnimationID.NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_RIGHT_ENRAGED;

    public static final int ANIM_BOMB_THROW = AnimationID.NPC_MAD_ANGEL_ATTACK_BOMB_THROW;
    public static final int ANIM_VFX_BOMB_THROW = AnimationID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW;
    public static final int ANIM_VFX_BOMB_PROJECTILE = AnimationID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_PROJECTILE;
    public static final int ANIM_VFX_BOMB_IMPACT_01 = AnimationID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_IMPACT_01;
    public static final int ANIM_VFX_BOMB_IMPACT_02 = AnimationID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_IMPACT_02;

    public static final int ANIM_DEATH = AnimationID.NPC_MAD_ANGEL_ATTACK_DEATH;

    public static final Set<Integer> SWEEP_START_ANIMS = ImmutableSet.of(
            ANIM_SWEEP_RIGHT_01,
            ANIM_SWEEP_LEFT_01,
            ANIM_SWEEP_RIGHT_ENRAGED_01,
            ANIM_SWEEP_LEFT_ENRAGED_01
    );

    public static final Set<Integer> SWEEP_RIGHT_START_ANIMS = ImmutableSet.of(
            ANIM_SWEEP_RIGHT_01,
            ANIM_SWEEP_RIGHT_ENRAGED_01
    );

    public static final Set<Integer> SWEEP_ENRAGED_ANIMS = ImmutableSet.of(
            ANIM_SWEEP_RIGHT_ENRAGED_01,
            ANIM_SWEEP_RIGHT_ENRAGED_02,
            ANIM_SWEEP_RIGHT_LEFT_ENRAGED,
            ANIM_SWEEP_LEFT_ENRAGED_01,
            ANIM_SWEEP_LEFT_ENRAGED_02,
            ANIM_SWEEP_LEFT_RIGHT_ENRAGED
    );

    public static final Set<Integer> SWEEP_CHAIN_ANIMS = ImmutableSet.of(
            ANIM_SWEEP_RIGHT_LEFT,
            ANIM_SWEEP_LEFT_RIGHT,
            ANIM_SWEEP_RIGHT_LEFT_ENRAGED,
            ANIM_SWEEP_LEFT_RIGHT_ENRAGED
    );

    public static final Set<Integer> SWEEP_RESET_ANIMS = ImmutableSet.of(
            ANIM_SWEEP_RIGHT_RESET,
            ANIM_SWEEP_LEFT_RESET
    );

    public static final Set<Integer> SMITE_START_ANIMS = ImmutableSet.of(
            ANIM_ATTACK_SMITE,
            ANIM_ATTACK_SMITE_ENRAGED
    );

    // =========================================================================
    // Spotanims & Projectiles
    // =========================================================================

    public static final int SPOT_SPAWN = SpotanimID.VFX_MAD_ANGEL_SPAWN;
    public static final int SPOT_SMITE = SpotanimID.VFX_MAD_ANGEL_ATTACK_SMITE;
    public static final int SPOT_SMITE_ENRAGED = SpotanimID.VFX_MAD_ANGEL_ATTACK_SMITE_ENRAGED;
    public static final int SPOT_SMITE_IMPACT = SpotanimID.VFX_MAD_ANGEL_ATTACK_SMITE_IMPACT;
    public static final int SPOT_BOMB_THROW = SpotanimID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW;
    public static final int SPOT_BOMB_PROJECTILE = SpotanimID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_PROJECTILE;
    public static final int SPOT_BOMB_IMPACT_01 = SpotanimID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_IMPACT_01;
    public static final int SPOT_BOMB_IMPACT_02 = SpotanimID.VFX_MAD_ANGEL_ATTACK_BOMB_THROW_IMPACT_02;

    // =========================================================================
    // Sound Effects
    // =========================================================================

    public static final int SFX_BOMB_CHARGE = SoundEffectID.FFG_MAD_ANGEL_BOMB_CHARGE_01;
    public static final int SFX_BOMB_IMPACT_01 = SoundEffectID.FFG_MAD_ANGEL_BOMB_IMPACT_01;
    public static final int SFX_BOMB_IMPACT_02 = SoundEffectID.FFG_MAD_ANGEL_BOMB_IMPACT_02;
    public static final int SFX_BOMB_REBOUND = SoundEffectID.FFG_MAD_ANGEL_BOMB_REBOUND_01;

    public static final int SFX_SMITE_CHARGE = SoundEffectID.FFG_MAD_ANGEL_SMITE_CHARGE_01;
    public static final int SFX_SMITE_CHARGE_ENRAGED_01 = SoundEffectID.FFG_MAD_ANGEL_SMITE_ENRAGED_CHARGE_01;
    public static final int SFX_SMITE_CHARGE_ENRAGED_02 = SoundEffectID.FFG_MAD_ANGEL_SMITE_ENRAGED_CHARGE_02;
    public static final int SFX_SMITE_HIT = SoundEffectID.FFG_MAD_ANGEL_SMITE_HIT_01;

    // =========================================================================
    // Objects (ObjectID1) — note Jagex typo "CATHERDRAL"
    // =========================================================================

    public static final int OBJ_PEW_BROKEN_CLIMB = ObjectID1.WYRMSCRAIG_CATHEDRAL_PEW_BROKEN_CLIMB;
    public static final int OBJ_PEW_BROKEN_EXIT = ObjectID1.WYRMSCRAIG_CATHEDRAL_PEW_BROKEN_EXIT;
    public static final int OBJ_CATHEDRAL_DOOR_L = ObjectID1.MAD_ANGEL_CATHERDRAL_DOORL;
    public static final int OBJ_CATHEDRAL_DOOR_R = ObjectID1.MAD_ANGEL_CATHERDRAL_DOORR;
    public static final int OBJ_SPIRAL_STAIRS = ObjectID1.WYRMSCRAIG_CATHEDRAL_SPIRALSTAIRS;
    public static final int OBJ_SPIRAL_STAIRS_TOP = ObjectID1.WYRMSCRAIG_CATHEDRAL_SPIRALSTAIRSTOP;
    public static final int OBJ_CLIFF_SHORTCUT_BLOCKAGE = ObjectID1.WYRMSCRAIG_CLIFF_SHORTCUT_BLOCKAGE;
    public static final int OBJ_CLIFF_SHORTCUT_BLOCKAGE_VIS = ObjectID1.WYRMSCRAIG_CLIFF_SHORTCUT_BLOCKAGE_VIS;
    public static final int OBJ_CLIFF_SHORTCUT_TOP = ObjectID1.WYRMSCRAIG_CLIFF_SHORTCUT_TOP;
    public static final int OBJ_CLIFF_SHORTCUT_VIS = ObjectID1.WYRMSCRAIG_CLIFF_SHORTCUT_TOP_VIS;
    public static final int OBJ_CLIFF_SHORTCUT_BOTTOM = ObjectID1.WYRMSCRAIG_CLIFF_SHORTCUT_BOTTOM;
    public static final int OBJ_BANK_CHEST_BUILT = ObjectID1.WYRMSCRAIG_BANK_CHEST_BUILT;
    public static final int OBJ_BANK_CHEST_NOTBUILT = ObjectID1.WYRMSCRAIG_BANK_CHEST_NOTBUILT;
    public static final int OBJ_AMENITY_BANKCHEST_WYRMSCRAIG = ObjectID1.AMENITY_BANKCHEST_WYRMSCRAIG;

    public static final Set<Integer> BROKEN_PEW_IDS = ImmutableSet.of(
            OBJ_PEW_BROKEN_CLIMB,
            OBJ_PEW_BROKEN_EXIT
    );

    public static final Set<Integer> CLIFF_SHORTCUT_IDS = ImmutableSet.of(
            OBJ_CLIFF_SHORTCUT_BLOCKAGE,
            OBJ_CLIFF_SHORTCUT_BLOCKAGE_VIS,
            OBJ_CLIFF_SHORTCUT_TOP,
            OBJ_CLIFF_SHORTCUT_VIS,
            OBJ_CLIFF_SHORTCUT_BOTTOM
    );

    public static final Set<Integer> UNBUILT_BANK_CHEST_IDS = ImmutableSet.of(
            OBJ_BANK_CHEST_NOTBUILT,
            OBJ_AMENITY_BANKCHEST_WYRMSCRAIG
    );

    // =========================================================================
    // Varbits & VarPlayers
    // =========================================================================

    public static final int VARP_FFG_PRIMARY = VarPlayerID.FFG_PRIMARY;
    public static final int VARP_TOTAL_MAD_ANGEL_KILLS = VarPlayerID.TOTAL_MAD_ANGEL_KILLS;
    /** 0 = Auto-Retaliate ON, 1 = Auto-Retaliate OFF (verified in Rs2Combat). */
    public static final int VARP_AUTO_RETALIATE = VarPlayerID.OPTION_NODEF;
    public static final int VARP_SA_ENERGY = VarPlayerID.SA_ENERGY;
    public static final int VARP_SA_ATTACK = VarPlayerID.SA_ATTACK;
    public static final int VARP_POISON = VarPlayerID.POISON;

    public static final int VARBIT_BANK_CHEST_BUILT = VarbitID.AMENITY_BANKCHEST_WYRMSCRAIG;
    public static final int VARBIT_CLIFF_SHORTCUT_MINED = VarbitID.WYRMSCRAIG_CLIFF_SHORTCUT;
    public static final int VARBIT_WARNING_DISMISSED = VarbitID.MAD_ANGEL_WARNING_DISMISSED;
    public static final int VARBIT_CA_COMPLETED = VarbitID.CA_TOTAL_TASKS_COMPLETED_MAD_ANGEL;

    public static final int VARBIT_RESURRECTION_ACTIVE = VarbitID.ARCEUUS_RESURRECTION_ACTIVE;
    public static final int VARBIT_RESURRECTION_COOLDOWN = VarbitID.ARCEUUS_RESURRECTION_COOLDOWN;
    public static final int VARBIT_DEATH_CHARGE_ACTIVE = VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE;
    public static final int VARBIT_DEATH_CHARGE_COOLDOWN = VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN;
    public static final int VARBIT_SPELLBOOK = VarbitID.SPELLBOOK;

    // =========================================================================
    // Items: Auchrie Bank Chest (48 Con) & Shortcut
    // =========================================================================

    public static final int ITEM_SUNSTONE_CRYSTAL = ItemID.SUNSTONE_CRYSTAL;
    public static final int ITEM_LEAD_BAR = ItemID.LEAD_BAR;
    public static final int ITEM_MITHRIL_NAILS = ItemID.NAILS_MITHRIL;
    public static final int ITEM_MAHOGANY_PLANK = ItemID.PLANK_MAHOGANY;
    public static final int ITEM_CRYSTAL_SAW = ItemID.EYEGLO_CRYSTAL_SAW;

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

    // =========================================================================
    // Items: User Gear, Spec Weapons, Supplies & Teleports
    // =========================================================================

    public static final int ITEM_ZOMBIE_AXE = ItemID.ZOMBIE_AXE;
    public static final int ITEM_ARKAN_BLADE = ItemID.ARKAN_BLADE;
    public static final int ITEM_AVERNIC_DEFENDER = ItemID.INFERNAL_DEFENDER;
    public static final int ITEM_SERPENTINE_HELM = ItemID.SERPENTINE_HELM;
    public static final int ITEM_SERPENTINE_HELM_CHARGED = ItemID.SERPENTINE_HELM_CHARGED;
    public static final int ITEM_ECLIPSE_MOON_CHESTPLATE = ItemID.ECLIPSE_MOON_CHESTPLATE;
    public static final int ITEM_ECLIPSE_MOON_TASSETS = ItemID.ECLIPSE_MOON_TASSETS;
    public static final int ITEM_FEROCIOUS_GLOVES = ItemID.FEROCIOUS_GLOVES;
    public static final int ITEM_DRAGON_BOOTS = ItemID.DRAGON_BOOTS;
    public static final int ITEM_FIRE_CAPE = ItemID.TZHAAR_CAPE_FIRE;
    public static final int ITEM_AMULET_OF_FURY = ItemID.ENCHANTED_ONYX_AMULET;
    public static final int ITEM_BLOOD_FURY = ItemID.BLOOD_AMULET;
    public static final int ITEM_LIGHTBEARER = ItemID.LIGHTBEARER;

    public static final int ITEM_CRIMSON_KISTEN = ItemID.CRIMSON_KISTEN;
    public static final int ITEM_GRANITE_HAMMER = ItemID.GRANITE_HAMMER;
    public static final int ITEM_OBLIGATOR = ItemID.OBLIGATOR;
    public static final int ITEM_INQUISITORS_MACE = ItemID.INQUISITORS_MACE;
    public static final int ITEM_DRAGON_MACE = ItemID.DRAGON_MACE;
    public static final int ITEM_VOIDWAKER = ItemID.VOIDWAKER;
    public static final int ITEM_BONE_CLAWS = ItemID.BONE_CLAWS; // Burning claws
    public static final int ITEM_DRAGON_CLAWS = ItemID.DRAGON_CLAWS;
    public static final int ITEM_CRYSTAL_HALBERD = ItemID.CRYSTAL_HALBERD;
    public static final int ITEM_ELDER_MAUL = ItemID.ELDER_MAUL;
    public static final int ITEM_BGS = ItemID.BGS;
    public static final int ITEM_DRAGON_WARHAMMER = ItemID.DRAGON_WARHAMMER;
    public static final int ITEM_SGS = ItemID.SGS;
    public static final int ITEM_ANCIENT_MACE = ItemID.ANCIENT_GOBLIN_MACE;

    public static final int ITEM_BOOK_OF_THE_DEAD = ItemID.BOOK_OF_THE_DEAD;
    public static final int ITEM_ARDEAGLAIS_SCROLL = ItemID.TELEPORTSCROLL_ARDEAGLAIS;
    public static final int ITEM_HOUSE_TAB = ItemID.POH_TABLET_TELEPORTTOHOUSE;
    public static final int ITEM_ROYAL_SEED_POD = ItemID.MM2_ROYAL_SEED_POD;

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

    public static final int[] PRAYER_POTION_IDS = {
            ItemID._4DOSEPRAYERRESTORE,
            ItemID._3DOSEPRAYERRESTORE,
            ItemID._2DOSEPRAYERRESTORE,
            ItemID._1DOSEPRAYERRESTORE
    };

    public static final int[] SUPER_RESTORE_IDS = {
            ItemID._4DOSE2RESTORE,
            ItemID._3DOSE2RESTORE,
            ItemID._2DOSE2RESTORE,
            ItemID._1DOSE2RESTORE
    };

    public static final int[] SARADOMIN_BREW_IDS = {
            ItemID._4DOSEPOTIONOFSARADOMIN,
            ItemID._3DOSEPOTIONOFSARADOMIN,
            ItemID._2DOSEPOTIONOFSARADOMIN,
            ItemID._1DOSEPOTIONOFSARADOMIN
    };

    public static final int[] NECKLACE_OF_PASSAGE_IDS = {
            ItemID.NECKLACE_OF_PASSAGE_5,
            ItemID.NECKLACE_OF_PASSAGE_4,
            ItemID.NECKLACE_OF_PASSAGE_3,
            ItemID.NECKLACE_OF_PASSAGE_2,
            ItemID.NECKLACE_OF_PASSAGE_1
    };

    public static final int[] SLAYER_RING_IDS = {
            ItemID.SLAYER_RING_ETERNAL,
            ItemID.SLAYER_RING_8,
            ItemID.SLAYER_RING_7,
            ItemID.SLAYER_RING_6,
            ItemID.SLAYER_RING_5,
            ItemID.SLAYER_RING_4,
            ItemID.SLAYER_RING_3,
            ItemID.SLAYER_RING_2,
            ItemID.SLAYER_RING_1
    };

    public static final int[] RING_OF_DUELING_IDS = {
            ItemID.RING_OF_DUELING_8,
            ItemID.RING_OF_DUELING_7,
            ItemID.RING_OF_DUELING_6,
            ItemID.RING_OF_DUELING_5,
            ItemID.RING_OF_DUELING_4,
            ItemID.RING_OF_DUELING_3,
            ItemID.RING_OF_DUELING_2,
            ItemID.RING_OF_DUELING_1
    };

    public static final int[] RUNE_POUCH_IDS = {
            ItemID.DIVINE_RUNE_POUCH,
            ItemID.DIVINE_RUNE_POUCH_TROUVER,
            ItemID.BH_RUNE_POUCH,
            ItemID.BH_RUNE_POUCH_TROUVER
    };

    // =========================================================================
    // Regions, Coordinates & Encounter Constants
    // =========================================================================

    public static final int REGION_ARDEAGLAIS = 10018;
    public static final int REGION_AUCHRIE = 10275;
    public static final Set<Integer> WYRMSCRAIG_REGIONS = ImmutableSet.of(10018, 10019, 10274, 10275);

    public static final WorldPoint WP_CATHEDRAL_CENTER = new WorldPoint(2532, 2215, 0);
    public static final WorldPoint WP_ARDEAGLAIS_ENTRANCE = new WorldPoint(2542, 2216, 0);
    public static final WorldPoint WP_AUCHRIE_BANK_CHEST = new WorldPoint(2587, 2260, 0);

    public static final int BOSS_SIZE = 3;
    public static final int POST_QUEST_MAX_HP = 755;
    public static final int POST_QUEST_ENRAGE_HP = 350;
    public static final int QUEST_MAX_HP = 565;
    public static final int QUEST_ENRAGE_HP = 255;
    public static final int BANK_CHEST_CONSTRUCTION_REQ = 48;
    public static final int CLIFF_SHORTCUT_AGILITY_REQ = 54;
    public static final int RESPAWN_TICKS = 26;
    public static final int ARKAN_BLADE_SPEC_COST = 300;
    public static final int DEATH_CHARGE_MAGIC_LEVEL = 80;
    public static final int SPEED_RUNNER_TARGET_KILLS = 5;
    public static final int SPEED_RUNNER_LIMIT_SECONDS = 600;
    public static final int ENDURANCE_TARGET_KILLS = 15;
    public static final int DANCING_QUEEN_TARGET_STREAK = 6;
    public static final int SMITE_FIGHT_TARGET_STREAK = 3;
}
