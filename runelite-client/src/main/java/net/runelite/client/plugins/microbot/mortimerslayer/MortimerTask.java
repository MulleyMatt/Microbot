package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.gameval.DBTableID;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.BraceletRecommendation;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodProfile;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerTaskCategory;
import net.runelite.client.util.Text;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Verified catalog of all 29 Mortimer Slayer tasks backed by RuneLite DBTableID constants
 * and OSRS Wiki Mortimer / Mortimer/Strategies data.
 */
public enum MortimerTask
{
    // --- 7 Skip tasks ---
    CRAWLING_HANDS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_CRAWLINGHANDS,
            "Crawling Hands",
            MortimerTaskCategory.SKIP,
            5, 35, 50, 16, 1, 3, 0,
            null,
            "Fastest skip task using Slayer ring to Slayer Tower.",
            new String[]{"crawling hand", "crawling hands"},
            Arrays.asList(
                    profile("Dart/Knife", "Slayer Tower (Slayer ring)", 18_000, 900, AfkTier.LOW, "Fast active clicking",
                            BraceletRecommendation.EXPEDITIOUS, "Darts/knives + Expeditious", 1.0, false, false, false, false),
                    profile("Melee", "Slayer Tower (Slayer ring)", 14_000, 620, AfkTier.MODERATE, "Auto-retaliate melee",
                            BraceletRecommendation.EXPEDITIOUS, "Quick melee + Expeditious", 1.0, false, false, false, false)
            )
    ),
    CAVE_CRAWLERS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_CAVECRAWLERS,
            "Cave crawlers",
            MortimerTaskCategory.SKIP,
            10, 35, 50, 22, 2, 3, 0,
            null,
            "Fast skip task; bring antipoison.",
            new String[]{"cave crawler", "cave crawlers"},
            Arrays.asList(
                    profile("Dart/Knife", "Fremennik Slayer Dungeon", 20_000, 750, AfkTier.LOW, "Fast active clicking",
                            BraceletRecommendation.EXPEDITIOUS, "Darts/knives + Antipoison + Expeditious", 1.2, false, false, false, false),
                    profile("Melee", "Fremennik Slayer Dungeon", 15_000, 520, AfkTier.MODERATE, "Auto-retaliate melee",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Antipoison + Expeditious", 1.2, false, false, false, false)
            )
    ),
    BANSHEES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_BANSHEES,
            "Banshees",
            MortimerTaskCategory.SKIP,
            15, 35, 50, 22, 2, 3, 0,
            null,
            "Fast skip task with Slayer ring to Slayer Tower.",
            new String[]{"banshee", "banshees"},
            Arrays.asList(
                    profile("Dart/Knife", "Slayer Tower (Slayer ring)", 20_000, 720, AfkTier.LOW, "Fast active clicking",
                            BraceletRecommendation.EXPEDITIOUS, "Darts/knives + Earmuffs/Helm + Expeditious", 1.0, false, false, false, false),
                    profile("Melee", "Slayer Tower (Slayer ring)", 15_000, 500, AfkTier.MODERATE, "Auto-retaliate melee",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Earmuffs/Helm + Expeditious", 1.0, false, false, false, false)
            )
    ),
    ROCKSLUGS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_ROCKSLUGS,
            "Rockslugs",
            MortimerTaskCategory.SKIP,
            20, 35, 50, 27, 3, 3, 0,
            null,
            "Use Brine sabre or Bags of salt with Slug salter unlocked.",
            new String[]{"rockslug", "rockslugs"},
            Collections.singletonList(
                    profile("Brine sabre / Salt", "Fremennik Slayer Dungeon", 18_000, 550, AfkTier.LOW, "Salt finisher / active",
                            BraceletRecommendation.EXPEDITIOUS, "Brine sabre or Bags of salt + Expeditious", 1.5, false, false, false, false)
            )
    ),
    PYREFIENDS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_PYREFIENDS,
            "Pyrefiends",
            MortimerTaskCategory.SKIP,
            30, 35, 50, 45, 3, 3, 0,
            null,
            "Cannon on Isle of Souls (BJP) for fast skip and medium clues.",
            new String[]{"pyrefiend", "pyrefiends"},
            Arrays.asList(
                    profile("Cannon", "Isle of Souls (BJP)", 28_000, 520, AfkTier.MODERATE, "Cannon refills",
                            BraceletRecommendation.EXPEDITIOUS, "Cannon + Expeditious", 1.8, false, true, false, false),
                    profile("Melee", "Fremennik Slayer Dungeon", 18_000, 380, AfkTier.LOW, "Single-way melee",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Expeditious", 1.5, false, false, false, false)
            )
    ),
    COCKATRICE(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_COCKATRICE,
            "Cockatrice",
            MortimerTaskCategory.SKIP,
            25, 35, 50, 37, 4, 3, 0,
            null,
            "1-handed weapon with Mirror or V's shield; slightly longer run.",
            new String[]{"cockatrice", "cockatrices"},
            Collections.singletonList(
                    profile("1h Melee", "Fremennik Slayer Dungeon", 17_000, 460, AfkTier.LOW, "Single-way clicks",
                            BraceletRecommendation.EXPEDITIOUS, "1h weapon + V's/Mirror shield + Expeditious", 2.0, false, false, false, false)
            )
    ),
    INFERNAL_MAGES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_INFERNALMAGES,
            "Infernal Mages",
            MortimerTaskCategory.SKIP,
            45, 35, 50, 60, 5, 3, 0,
            null,
            "60 HP and accurate magic hits; last-resort skip task.",
            new String[]{"infernal mage", "infernal mages"},
            Collections.singletonList(
                    profile("Melee / Ranged", "Slayer Tower", 22_000, 340, AfkTier.LOW, "Hits accurately; food/pray",
                            BraceletRecommendation.EXPEDITIOUS, "Magic defence + Expeditious", 2.0, false, false, false, false)
            )
    ),

    // --- 11 Fast tasks ---
    SMOKE_DEVILS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_SMOKEDEVIL,
            "Smoke devils",
            MortimerTaskCategory.FAST,
            93, 80, 120, 185, 1, 1, 0,
            "Thermonuclear smoke devil",
            "Top XP/hr and superior task in OSRS with barrage + cannon.",
            new String[]{"smoke devil", "smoke devils"},
            Arrays.asList(
                    profile("Barrage + Cannon", "Smoke Devil Dungeon", 125_000, 650, AfkTier.LOW, "Stacking + cannon refills",
                            BraceletRecommendation.SLAUGHTER, "Ice barrage, Cannon, Slaughter", 2.0, true, true, false, false),
                    profile("Venator + Cannon", "Smoke Devil Dungeon", 85_000, 450, AfkTier.HIGH, "Very chill multi bounces",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Cannon, Slaughter", 2.0, false, true, true, false),
                    profile("Cannon Melee/Range", "Smoke Devil Dungeon", 55_000, 300, AfkTier.MODERATE, "Cannon refills + Protect",
                            BraceletRecommendation.SLAUGHTER, "Cannon + Slaughter", 2.0, false, true, false, false),
                    profile("Standard Melee/Range", "Smoke Devil Dungeon", 35_000, 190, AfkTier.MODERATE, "Facemask/Helm + prayer",
                            BraceletRecommendation.EXPEDITIOUS, "Slayer helm + Facemask protection", 2.0, false, false, false, false)
            )
    ),
    ARAXYTES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_ARAXYTES,
            "Araxytes",
            MortimerTaskCategory.FAST,
            92, 120, 180, 170, 1, 1, 0,
            "Araxxor",
            "Elite XP/hr and superior hunting; Venator + cannon is very AFK.",
            new String[]{"araxyte", "araxytes"},
            Arrays.asList(
                    profile("Barrage + Cannon", "Araxyte Cave", 105_000, 600, AfkTier.LOW, "Diagonal stack barrage",
                            BraceletRecommendation.SLAUGHTER, "Barrage, Cannon, Slaughter (Extend)", 2.0, true, true, false, false),
                    profile("Venator + Cannon", "Araxyte Cave", 95_000, 540, AfkTier.VERY_HIGH, "Super AFK bounces",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Cannon, Slaughter (Extend)", 2.0, false, true, true, false),
                    profile("Venator Bow", "Araxyte Cave", 72_000, 410, AfkTier.VERY_HIGH, "Low-effort AFK",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Slaughter (Extend)", 2.0, false, false, true, false),
                    profile("Cannon Melee", "Araxyte Cave", 62_000, 350, AfkTier.HIGH, "Cannon + Protect Melee",
                            BraceletRecommendation.SLAUGHTER, "Cannon, Slaughter (Extend)", 2.0, false, true, false, false),
                    profile("Standard Melee", "Araxyte Cave", 38_000, 220, AfkTier.MODERATE, "Single-target melee",
                            BraceletRecommendation.SLAUGHTER, "Antivenom + Slaughter", 2.0, false, false, false, false)
            )
    ),
    NECHRYAELS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_NECHRYAEL,
            "Nechryael",
            MortimerTaskCategory.FAST,
            80, 150, 200, 105, 1, 2, 0,
            null,
            "Extend and Slaughter for burst/barrage Slayer XP.",
            new String[]{"nechryael", "nechryaels"},
            Arrays.asList(
                    profile("Wildy Barrage + Cannon", "Wilderness Slayer Cave", 95_000, 680, AfkTier.VERY_LOW, "PKer watch + active lure",
                            BraceletRecommendation.SLAUGHTER, "Barrage, Cannon, Slaughter (Extend)", 2.5, true, true, false, true),
                    profile("Barrage", "Catacombs of Kourend", 78_000, 560, AfkTier.LOW, "Active stacking + spawns",
                            BraceletRecommendation.SLAUGHTER, "Ice barrage, Slaughter (Extend)", 2.0, true, false, false, false),
                    profile("Melee", "Slayer Tower", 32_000, 240, AfkTier.MODERATE, "Single-way melee",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Expeditious", 1.5, false, false, false, false)
            )
    ),
    DUST_DEVILS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_DUSTDEVILS,
            "Dust devils",
            MortimerTaskCategory.FAST,
            65, 120, 180, 105, 1, 2, 0,
            null,
            "Reliable high XP/hr burst/barrage task; extend and Slaughter.",
            new String[]{"dust devil", "dust devils"},
            Arrays.asList(
                    profile("Wildy Barrage + Cannon", "Wilderness Slayer Cave", 90_000, 780, AfkTier.VERY_LOW, "PKer watch + active lure",
                            BraceletRecommendation.SLAUGHTER, "Barrage, Cannon, Slaughter (Extend)", 2.5, true, true, false, true),
                    profile("Barrage", "Catacombs of Kourend", 72_000, 620, AfkTier.LOW, "Active stacking",
                            BraceletRecommendation.SLAUGHTER, "Ice barrage, Slaughter (Extend)", 2.0, true, false, false, false),
                    profile("Venator Bow", "Catacombs of Kourend", 54_000, 470, AfkTier.HIGH, "AFK multi bounces",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Slaughter (Extend)", 2.0, false, false, true, false),
                    profile("Cannon / Melee", "Smoke Dungeon", 35_000, 310, AfkTier.MODERATE, "Facemask + cannon",
                            BraceletRecommendation.EXPEDITIOUS, "Slayer helm/Facemask + Expeditious", 2.0, false, false, false, false)
            )
    ),
    BLOODVELDS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_BLOODVELD,
            "Bloodvelds",
            MortimerTaskCategory.FAST,
            50, 120, 180, 170, 1, 0, 0,
            null,
            "Great XP only with cannon/Venator in Meiyerditch or Buccaneers' Lab.",
            new String[]{"bloodveld", "bloodvelds"},
            Arrays.asList(
                    profile("Venator + Cannon", "Meiyerditch / Buccaneers' Lab", 75_000, 430, AfkTier.VERY_HIGH, "Super AFK + huge XP",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Cannon, Slaughter (Extend)", 2.0, false, true, true, false),
                    profile("Cannon Melee", "Meiyerditch / Buccaneers' Lab", 62_000, 360, AfkTier.HIGH, "AFK w/ cannon refills",
                            BraceletRecommendation.SLAUGHTER, "Cannon, Protect Melee, Slaughter", 2.0, false, true, false, false),
                    profile("Venator Bow", "Catacombs of Kourend", 52_000, 300, AfkTier.VERY_HIGH, "Very AFK Protect Melee",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Slaughter (Extend)", 2.0, false, false, true, false),
                    profile("Melee", "Catacombs of Kourend", 30_000, 175, AfkTier.HIGH, "Chill Protect Melee",
                            BraceletRecommendation.EXPEDITIOUS, "Slow without cannon/Venator; Expeditious", 2.0, false, false, false, false)
            )
    ),
    ABYSSAL_DEMONS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_ABYSSALDEMONS,
            "Abyssal demons",
            MortimerTaskCategory.FAST,
            85, 120, 180, 150, 2, 2, 0,
            "Abyssal Sire",
            "Wildy barrage+cannon is peak XP; Catacombs Venator is very chill.",
            new String[]{"abyssal demon", "abyssal demons"},
            Arrays.asList(
                    profile("Wildy Barrage + Cannon", "Wilderness Slayer Cave", 92_000, 580, AfkTier.VERY_LOW, "PKer watch + active lure",
                            BraceletRecommendation.SLAUGHTER, "Barrage, Cannon, Slaughter", 2.5, true, true, false, true),
                    profile("Barrage", "Catacombs of Kourend", 68_000, 440, AfkTier.LOW, "Teleporting active lure",
                            BraceletRecommendation.SLAUGHTER, "Ice barrage, Slaughter", 2.0, true, false, false, false),
                    profile("Venator Bow", "Catacombs of Kourend", 52_000, 340, AfkTier.HIGH, "Chill AFK bounces",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Slaughter", 2.0, false, false, true, false),
                    profile("Melee", "Slayer Tower", 30_000, 200, AfkTier.HIGH, "Chill auto-retaliate",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Expeditious", 1.5, false, false, false, false)
            )
    ),
    JELLIES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_JELLIES,
            "Jellies",
            MortimerTaskCategory.FAST,
            52, 80, 120, 140, 3, 2, 0,
            null,
            "Kill Warped Jellies in Catacombs or Wildy Cave for barrage/Venator XP.",
            new String[]{"jelly", "jellies", "warped jelly", "warped jellies"},
            Arrays.asList(
                    profile("Wildy Barrage + Cannon", "Wilderness Slayer Cave", 68_000, 470, AfkTier.VERY_LOW, "PKer watch + active lure",
                            BraceletRecommendation.SLAUGHTER, "Barrage, Cannon, Slaughter", 2.5, true, true, false, true),
                    profile("Barrage (Warped)", "Catacombs of Kourend", 52_000, 360, AfkTier.LOW, "Active stacking",
                            BraceletRecommendation.SLAUGHTER, "Ice barrage, Slaughter", 2.0, true, false, false, false),
                    profile("Venator (Warped)", "Catacombs of Kourend", 44_000, 305, AfkTier.HIGH, "Chill multi bounces",
                            BraceletRecommendation.SLAUGHTER, "Venator bow, Slaughter", 2.0, false, false, true, false),
                    profile("Melee (Warped)", "Catacombs of Kourend", 26_000, 180, AfkTier.MODERATE, "Protect Melee",
                            BraceletRecommendation.EXPEDITIOUS, "Magic defence/Protect Melee + Expeditious", 2.0, false, false, false, false)
            )
    ),
    GRYPHONS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_GRYPHONS,
            "Gryphons",
            MortimerTaskCategory.FAST,
            51, 80, 120, 115, 4, 0, 0,
            "Shellbane gryphon",
            "Equip >30kg weight (40kg boss) and bring Tortugan shield for Dire Gryphon superior.",
            new String[]{"gryphon", "gryphons"},
            Arrays.asList(
                    profile("Cannon Multi", "The Great Conch (CJQ)", 38_000, 330, AfkTier.MODERATE, "Cannon refills + >30kg gear",
                            BraceletRecommendation.EXPEDITIOUS, "Cannon, >30kg weight, Tortugan shield for superior", 2.0, false, true, false, false),
                    profile("Melee Stab", "The Great Conch (CJQ)", 24_000, 205, AfkTier.MODERATE, "Stab + >30kg weight",
                            BraceletRecommendation.EXPEDITIOUS, "Stab weapon, >30kg weight, Tortugan shield for superior", 2.0, false, false, false, false)
            )
    ),
    CUSTODIAN_STALKERS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_CUSTODIANS,
            "Custodian stalkers",
            MortimerTaskCategory.FAST,
            54, 80, 120, 120, 4, 0, 0,
            null,
            "Multi-cannon SW Stalker Den; watch low-HP bleed special.",
            new String[]{"custodian stalker", "custodian stalkers", "custodians", "stalkers"},
            Arrays.asList(
                    profile("Venator + Cannon", "Stalker Den SW (Multi)", 42_000, 340, AfkTier.MODERATE, "Bleed spec needs food/mdef",
                            BraceletRecommendation.EXPEDITIOUS, "Venator, Cannon, Magic def + Protect Melee", 2.0, false, true, true, false),
                    profile("Cannon Multi", "Stalker Den SW (Multi)", 36_000, 295, AfkTier.MODERATE, "Bleed spec needs food/mdef",
                            BraceletRecommendation.EXPEDITIOUS, "Cannon, Magic def + Protect Melee", 2.0, false, true, false, false),
                    profile("Single-way Melee", "Stalker Den N/SE", 24_000, 195, AfkTier.MODERATE, "Protect Melee + pray flick bleed",
                            BraceletRecommendation.EXPEDITIOUS, "Melee + Expeditious", 2.0, false, false, false, false)
            )
    ),
    WYRMS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_WYRMS,
            "Wyrms",
            MortimerTaskCategory.FAST,
            62, 80, 120, 133, 4, 0, 0,
            "Lava strykewyrms",
            "Cannon Wyrmlings on Wyrmscraig for faster XP; otherwise low XP.",
            new String[]{"wyrm", "wyrms", "wyrmling", "wyrmlings"},
            Arrays.asList(
                    profile("Cannon Wyrmlings", "Wyrmscraig", 34_000, 310, AfkTier.MODERATE, "Cannon refills",
                            BraceletRecommendation.EXPEDITIOUS, "Cannon Wyrmlings + Expeditious", 2.0, false, true, false, false),
                    profile("Melee / Ranged", "Karuulm Slayer Dungeon", 23_000, 170, AfkTier.MODERATE, "Single-way + boots of stone",
                            BraceletRecommendation.EXPEDITIOUS, "Boots of stone + Expeditious", 2.0, false, false, false, false)
            )
    ),
    WARPED_CREATURES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_WARPEDCREATURES,
            "Warped creatures",
            MortimerTaskCategory.FAST,
            56, 80, 120, 140, 5, 0, 5,
            null,
            "Block candidate #5: chip damage through prayer and far from bank.",
            new String[]{"warped creature", "warped creatures", "warped terrorbird", "warped tortoise"},
            Arrays.asList(
                    profile("Cannon Multi", "Poison Waste Dungeon", 32_000, 230, AfkTier.LOW, "Chip damage + far bank",
                            BraceletRecommendation.EXPEDITIOUS, "Crystal chime, Cannon, Expeditious", 3.0, false, true, false, false),
                    profile("Melee / Ranged", "Poison Waste Dungeon", 21_000, 150, AfkTier.LOW, "Chip damage + far bank",
                            BraceletRecommendation.EXPEDITIOUS, "Crystal chime + Expeditious", 3.0, false, false, false, false)
            )
    ),

    // --- 11 Slow tasks ---
    DARK_BEASTS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_DARKBEASTS,
            "Dark beasts",
            MortimerTaskCategory.SLOW,
            90, 40, 60, 225, 0, 1, 0,
            null,
            "Permanent aggression makes Dark beasts one of the most AFK tasks.",
            new String[]{"dark beast", "dark beasts"},
            Arrays.asList(
                    profile("Cannon + Protect Melee", "Mourner Tunnels", 38_000, 170, AfkTier.VERY_HIGH, "Permanent aggro AFK",
                            BraceletRecommendation.EXPEDITIOUS, "Cannon + Protect Melee (Slaughter on Superior)", 2.0, false, true, false, false),
                    profile("Protect Melee", "Mourner Tunnels", 24_000, 105, AfkTier.VERY_HIGH, "Permanent aggro AFK",
                            BraceletRecommendation.EXPEDITIOUS, "Protect Melee + Expeditious", 2.0, false, false, false, false)
            )
    ),
    GARGOYLES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_GARGOYLES,
            "Gargoyles",
            MortimerTaskCategory.SLOW,
            75, 120, 180, 105, 5, 2, 0,
            "Grotesque Guardians",
            "Very AFK melee with auto-smash / Granite hammer; slow XP/hr.",
            new String[]{"gargoyle", "gargoyles"},
            Collections.singletonList(
                    profile("Auto-smash Melee", "Slayer Tower Basement", 28_000, 260, AfkTier.VERY_HIGH, "Chill melee w/ Guthans/bf",
                            BraceletRecommendation.EXPEDITIOUS, "Granite hammer or Rock hammer + Expeditious", 2.0, false, false, false, false)
            )
    ),
    ABERRANT_SPECTRES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_ABERRANTSPECTRES,
            "Aberrant spectres",
            MortimerTaskCategory.SLOW,
            60, 80, 120, 90, 0, 2, 0,
            null,
            "Good superior target with Cannon + Protect Magic in Stronghold.",
            new String[]{"aberrant spectre", "aberrant spectres", "deviant spectre"},
            Arrays.asList(
                    profile("Cannon + Protect Magic", "Stronghold Slayer Cave", 36_000, 390, AfkTier.HIGH, "AFK cannon + pray mage",
                            BraceletRecommendation.EXPEDITIOUS, "Slayer helm/Nose peg + Cannon + Expeditious", 2.0, false, true, false, false),
                    profile("Protect Magic", "Slayer Tower / Catacombs", 22_000, 240, AfkTier.HIGH, "AFK pray mage",
                            BraceletRecommendation.EXPEDITIOUS, "Slayer helm/Nose peg + Expeditious", 2.0, false, false, false, false)
            )
    ),
    CAVE_HORRORS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_CAVEHORRORS,
            "Cave horrors",
            MortimerTaskCategory.SLOW,
            58, 80, 120, 55, 0, 2, 0,
            null,
            "Bring Witchwood icon; fast with cannon for superior rolling.",
            new String[]{"cave horror", "cave horrors"},
            Arrays.asList(
                    profile("Cannon + Melee", "Mos Le'Harmless Cave", 28_000, 470, AfkTier.HIGH, "AFK cannon + refills",
                            BraceletRecommendation.EXPEDITIOUS, "Witchwood icon + Cannon + Expeditious", 2.0, false, true, false, false),
                    profile("Melee", "Mos Le'Harmless Cave", 18_000, 310, AfkTier.HIGH, "Chill melee",
                            BraceletRecommendation.EXPEDITIOUS, "Witchwood icon + Expeditious", 2.0, false, false, false, false)
            )
    ),
    BASILISKS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_BASILISKS,
            "Basilisks",
            MortimerTaskCategory.SLOW,
            40, 40, 60, 75, 0, 0, 0,
            "Basilisk Knights",
            "Regulars are chill AFK; Knights offer Basilisk jaw drop.",
            new String[]{"basilisk", "basilisks", "basilisk knight", "basilisk knights"},
            Collections.singletonList(
                    profile("Melee (Regulars)", "Fremennik Slayer Dungeon", 24_000, 310, AfkTier.HIGH, "Easy AFK w/ mirror shield",
                            BraceletRecommendation.EXPEDITIOUS, "V's/Mirror shield + Expeditious", 2.0, false, false, false, false)
            )
    ),
    KURASK(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_KURASK,
            "Kurask",
            MortimerTaskCategory.SLOW,
            70, 40, 60, 97, 0, 0, 0,
            null,
            "Bring Leaf-bladed battleaxe or sword; chill herb/alch drops.",
            new String[]{"kurask", "kurasks"},
            Collections.singletonList(
                    profile("Leaf-bladed Melee", "Iorwerth / Fremennik Dungeon", 24_000, 245, AfkTier.HIGH, "Steady chill melee",
                            BraceletRecommendation.EXPEDITIOUS, "Leaf-bladed battleaxe/sword + Expeditious", 2.0, false, false, false, false)
            )
    ),
    AQUANITES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_AQUANITES,
            "Aquanites",
            MortimerTaskCategory.SLOW,
            78, 40, 60, 125, 0, 0, 0,
            null,
            "Protect Magic in Ynysdail Cavern; flick/move vs Elder Aquanite superior.",
            new String[]{"aquanite", "aquanites"},
            Collections.singletonList(
                    profile("Protect Magic", "Ynysdail Cavern", 25_000, 195, AfkTier.MODERATE, "Watch Elder Aquanite spec",
                            BraceletRecommendation.EXPEDITIOUS, "Protect Magic + Expeditious (Sailing 73)", 2.5, false, false, false, false)
            )
    ),
    TUROTH(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_TUROTH,
            "Turoth",
            MortimerTaskCategory.SLOW,
            55, 80, 120, 76, 0, 0, 4,
            null,
            "Block candidate #4: non-cannonable, low XP and low superior chance.",
            new String[]{"turoth", "turoths"},
            Collections.singletonList(
                    profile("Leaf-bladed Melee", "Fremennik Slayer Dungeon", 20_000, 255, AfkTier.HIGH, "Non-cannonable chill",
                            BraceletRecommendation.EXPEDITIOUS, "Leaf-bladed weapon + Expeditious", 2.0, false, false, false, false)
            )
    ),
    DRAKES(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_DRAKES,
            "Drakes",
            MortimerTaskCategory.SLOW,
            84, 40, 60, 268, 0, 0, 3,
            null,
            "Block candidate #3: high HP and active fireball dodging.",
            new String[]{"drake", "drakes"},
            Collections.singletonList(
                    profile("Ranged / Melee", "Karuulm Slayer Dungeon", 24_000, 90, AfkTier.LOW, "Dodge fireballs",
                            BraceletRecommendation.EXPEDITIOUS, "Boots of stone + antifire + Expeditious", 2.5, false, false, false, false)
            )
    ),
    HYDRAS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_HYDRAS,
            "Hydras",
            MortimerTaskCategory.SLOW,
            95, 150, 200, 332, 0, 0, 2,
            "Alchemical Hydra",
            "Block candidate #2 unless farming Alchemical Hydra.",
            new String[]{"hydra", "hydras"},
            Collections.singletonList(
                    profile("Ranged / Melee", "Karuulm Slayer Dungeon", 26_000, 78, AfkTier.LOW, "3-hit style switch + poison",
                            BraceletRecommendation.EXPEDITIOUS, "Boots of stone + Expeditious (or Hydra boss)", 2.5, false, false, false, false)
            )
    ),
    VENATORS(
            DBTableID.SlayerTask.Row.SLAYER_TARGET_VENATORS,
            "Venators",
            MortimerTaskCategory.SLOW,
            74, 120, 180, 240, 0, 0, 1,
            null,
            "Top block candidate #1: very long, non-cannonable, low superior rate.",
            new String[]{"venator", "venators"},
            Collections.singletonList(
                    profile("Flail / Sunspear", "Vampyrium Hunting Grounds", 20_000, 82, AfkTier.MODERATE, "Very long task",
                            BraceletRecommendation.EXPEDITIOUS, "Flail/Sunspear + Efaritay's aid + Expeditious", 3.0, false, false, false, false)
            )
    );

    private static final Map<Integer, MortimerTask> BY_DB_ROW = new HashMap<>();
    private static final Map<String, MortimerTask> BY_NAME = new HashMap<>();

    static
    {
        for (MortimerTask task : values())
        {
            BY_DB_ROW.put(task.dbRow, task);
            BY_NAME.put(normalize(task.displayName), task);
            for (String alias : task.aliases)
            {
                BY_NAME.put(normalize(alias), task);
            }
        }
    }

    private final int dbRow;
    private final String displayName;
    private final MortimerTaskCategory category;
    private final int slayerLevelReq;
    private final int baseMinAmount;
    private final int baseMaxAmount;
    private final int xpPerKill;
    private final int wikiXpPriority;
    private final int wikiSuperiorPriority;
    private final int blockRank;
    private final String bossAlternative;
    private final String notes;
    private final String[] aliases;
    private final List<MethodProfile> methodProfiles;

    MortimerTask(
            int dbRow,
            String displayName,
            MortimerTaskCategory category,
            int slayerLevelReq,
            int baseMinAmount,
            int baseMaxAmount,
            int xpPerKill,
            int wikiXpPriority,
            int wikiSuperiorPriority,
            int blockRank,
            String bossAlternative,
            String notes,
            String[] aliases,
            List<MethodProfile> methodProfiles)
    {
        this.dbRow = dbRow;
        this.displayName = displayName;
        this.category = category;
        this.slayerLevelReq = slayerLevelReq;
        this.baseMinAmount = baseMinAmount;
        this.baseMaxAmount = baseMaxAmount;
        this.xpPerKill = xpPerKill;
        this.wikiXpPriority = wikiXpPriority;
        this.wikiSuperiorPriority = wikiSuperiorPriority;
        this.blockRank = blockRank;
        this.bossAlternative = bossAlternative;
        this.notes = notes;
        this.aliases = aliases;
        this.methodProfiles = Collections.unmodifiableList(methodProfiles);
    }

    private static MethodProfile profile(
            String methodLabel,
            String location,
            int baseXpPerHour,
            int baseKillsPerHour,
            AfkTier afkTier,
            String afkNote,
            BraceletRecommendation braceletRec,
            String gearTip,
            double overheadMinutes,
            boolean requiresBarrage,
            boolean requiresCannon,
            boolean requiresVenator,
            boolean requiresWilderness)
    {
        return MethodProfile.builder()
                .methodLabel(methodLabel)
                .location(location)
                .baseXpPerHour(baseXpPerHour)
                .baseKillsPerHour(baseKillsPerHour)
                .afkTier(afkTier)
                .afkNote(afkNote)
                .braceletRec(braceletRec)
                .gearTip(gearTip)
                .overheadMinutes(overheadMinutes)
                .requiresBarrage(requiresBarrage)
                .requiresCannon(requiresCannon)
                .requiresVenator(requiresVenator)
                .requiresWilderness(requiresWilderness)
                .build();
    }

    private static String normalize(String raw)
    {
        if (raw == null)
        {
            return "";
        }
        String cleaned = Text.removeTags(raw).trim().toLowerCase(Locale.ROOT);
        cleaned = cleaned.replace('\u00A0', ' ');
        cleaned = cleaned.replaceAll("\\s+", " ");
        return cleaned;
    }

    public int getDbRow()
    {
        return dbRow;
    }

    public String getDisplayName()
    {
        return displayName;
    }

    public MortimerTaskCategory getCategory()
    {
        return category;
    }

    public int getSlayerLevelReq()
    {
        return slayerLevelReq;
    }

    public int getBaseMinAmount()
    {
        return baseMinAmount;
    }

    public int getBaseMaxAmount()
    {
        return baseMaxAmount;
    }

    public int getXpPerKill()
    {
        return xpPerKill;
    }

    public int getWikiXpPriority()
    {
        return wikiXpPriority;
    }

    public int getWikiSuperiorPriority()
    {
        return wikiSuperiorPriority;
    }

    public int getBlockRank()
    {
        return blockRank;
    }

    public boolean isRecommendedBlock()
    {
        return blockRank > 0;
    }

    public String getBossAlternative()
    {
        return bossAlternative;
    }

    public String getNotes()
    {
        return notes;
    }

    public List<MethodProfile> getMethodProfiles()
    {
        return methodProfiles;
    }

    public static MortimerTask fromDbRow(int dbRow)
    {
        return BY_DB_ROW.get(dbRow);
    }

    public static MortimerTask fromName(String rawName)
    {
        String key = normalize(rawName);
        if (key.isEmpty())
        {
            return null;
        }
        MortimerTask direct = BY_NAME.get(key);
        if (direct != null)
        {
            return direct;
        }
        // Handle trailing punctuation or parenthetical notes cleanly
        String stripped = key.replaceAll("[^a-z\\s]", "").trim();
        return BY_NAME.get(stripped);
    }

    public static List<MortimerTask> getRecommendedBlocks()
    {
        return Arrays.stream(values())
                .filter(MortimerTask::isRecommendedBlock)
                .sorted(Comparator.comparingInt(MortimerTask::getBlockRank))
                .collect(Collectors.toList());
    }
}
