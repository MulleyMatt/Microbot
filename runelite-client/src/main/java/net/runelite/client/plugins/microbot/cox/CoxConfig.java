package net.runelite.client.plugins.microbot.cox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;

@ConfigGroup(CoxConfig.GROUP)
public interface CoxConfig extends Config
{
    String GROUP = "chambersofxerichelper";

    @Getter
    @RequiredArgsConstructor
    enum RaidMode
    {
        SOLO("Solo"),
        TEAM("Team"),
        CHALLENGE_MODE_SOLO("Challenge Mode (Solo)"),
        CHALLENGE_MODE_TEAM("Challenge Mode (Team)");

        private final String displayName;

        public boolean isSolo()
        {
            return this == SOLO || this == CHALLENGE_MODE_SOLO;
        }

        public boolean isChallengeMode()
        {
            return this == CHALLENGE_MODE_SOLO || this == CHALLENGE_MODE_TEAM;
        }

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum OlmMethod
    {
        SOLO_3_0_AND_4_1("Solo 3:0 Mage / 4:1 Melee"),
        SOLO_1_0_MELEE("Solo 3:0 Mage / 1:0 Melee"),
        TEAM_MAGE_SKIP("Team Mage Skip"),
        TEAM_MELEE_HAND("Team Melee Hand"),
        TEAM_HEAD_RUNNER("Team Head Runner");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @ConfigSection(
            name = "Raid Mode & Olm Tiles",
            description = "Solo/Team/CM mode, Olm head-turning tiles, safe dodge tiles, and Phase 3 sync warning",
            position = 0
    )
    String modeAndOlmSection = "modeAndOlmSection";

    @ConfigSection(
            name = "Combat & Prayer Assists",
            description = "Client-thread-safe overhead prayer, offensive prayer, Arceuus thralls, and menu swaps",
            position = 1
    )
    String combatAssistsSection = "combatAssistsSection";

    @ConfigSection(
            name = "Auto Eat & Potions",
            description = "Auto-eat food/brews/Xeric's aid, prayer restore, brew-restore pairing, Overload, Enhance, Stamina, Poison",
            position = 2
    )
    String consumablesSection = "consumablesSection";

    @ConfigSection(
            name = "Auto Gear Switching",
            description = "Client-thread-safe CC_OP gear switches for CoX bosses, puzzles, and Great Olm",
            position = 3
    )
    String gearSwitchingSection = "gearSwitchingSection";

    @ConfigSection(
            name = "Humanization",
            description = "Log-normal reaction timing, staggered gear switches, and non-repeating click scatter",
            position = 4
    )
    String humanizationSection = "humanizationSection";

    @ConfigSection(
            name = "Puzzle Room Solvers",
            description = "Solvers and guidance for Crabs, Ice Demon, Thieving, and Tightrope",
            position = 5
    )
    String puzzlesSection = "puzzlesSection";

    @ConfigSection(
            name = "Overlays & Alerts",
            description = "HUD, 3D scene tile markers, prayer box, widget highlights, flash alerts, and sound volume",
            position = 6
    )
    String overlaysSection = "overlaysSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "1-click Bank & Grand Exchange filter buttons and in-raid Farming/Herblore prep targets",
            position = 7
    )
    String suppliesSection = "suppliesSection";

    // =========================================================================
    // Section 0: Raid Mode & Olm Tiles
    // =========================================================================

    @ConfigItem(
            keyName = "raidMode",
            name = "Raid Mode",
            description = "Default Solo mode with Team and Challenge Mode options",
            position = 0,
            section = modeAndOlmSection
    )
    default RaidMode raidMode()
    {
        return RaidMode.SOLO;
    }

    @ConfigItem(
            keyName = "olmMethod",
            name = "Olm Method",
            description = "Selects head-turning and cycle marker guidance for Solo or Team roles",
            position = 1,
            section = modeAndOlmSection
    )
    default OlmMethod olmMethod()
    {
        return OlmMethod.SOLO_3_0_AND_4_1;
    }

    @ConfigItem(
            keyName = "showOlmHeadTurnTiles",
            name = "Show Olm Head-Turn Tiles",
            description = "Marks East/West trigger tiles for forcing Olm's head Left, Middle, or Right",
            position = 2,
            section = modeAndOlmSection
    )
    default boolean showOlmHeadTurnTiles()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showOlmCycleTiles",
            name = "Show 3:0 / 4:1 Cycle Tiles",
            description = "Highlights Pinky, 4:1 Thumb, and 3:0 Mage run tiles dynamically for East and West spawns",
            position = 3,
            section = modeAndOlmSection
    )
    default boolean showOlmCycleTiles()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showOlmSafeDodgeTiles",
            name = "Show Olm Safe Dodge & Heal Pools",
            description = "Highlights Acid/Crystal/Bomb/Lightning hazards, closest safe dodge tile, and Phase 4 Healing Pools",
            position = 4,
            section = modeAndOlmSection
    )
    default boolean showOlmSafeDodgeTiles()
    {
        return true;
    }

    @ConfigItem(
            keyName = "olmPhase3SyncAlert",
            name = "Phase 3 Hand-Sync Alert",
            description = "Warns when one Olm hand is crippled in Phase 3 so both hands die together",
            position = 5,
            section = modeAndOlmSection
    )
    default boolean olmPhase3SyncAlert()
    {
        return true;
    }

    // =========================================================================
    // Section 1: Combat & Prayer Assists
    // =========================================================================

    @ConfigItem(
            keyName = "autoSwitchOverheadPrayers",
            name = "Auto Overhead Prayers",
            description = "Automatically switches Protect from Magic/Missiles/Melee across all CoX rooms and Olm spheres",
            position = 0,
            section = combatAssistsSection
    )
    default boolean autoSwitchOverheadPrayers()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoOffensivePrayer",
            name = "Auto Offensive Prayer",
            description = "Keeps your best unlocked Melee, Ranged, or Magic offensive prayer active during combat",
            position = 1,
            section = combatAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDisablePrayersOnClear",
            name = "Auto-Disable On Room Clear",
            description = "Turns off active prayers in Lobby, Farming, Scavengers, End, and after boss clears",
            position = 2,
            section = combatAssistsSection
    )
    default boolean autoDisablePrayersOnClear()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoCastThralls",
            name = "Auto-Cast Arceuus Thralls",
            description = "Automatically summons your highest unlocked Arceuus thrall in active combat rooms",
            position = 3,
            section = combatAssistsSection
    )
    default boolean autoCastThralls()
    {
        return true;
    }

    @ConfigItem(
            keyName = "shiftClickWalkHere",
            name = "Shift-Click Walk Here Over NPCs",
            description = "Hold Shift to left-click Walk Here through boss or Olm hand clickboxes",
            position = 4,
            section = combatAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            keyName = "leftClickPrioritySwaps",
            name = "Left-Click Priority Swaps",
            description = "Promotes Vasa crystals, unlit Ice Demon braziers, and deprioritizes known Poison chests",
            position = 5,
            section = combatAssistsSection
    )
    default boolean leftClickPrioritySwaps()
    {
        return true;
    }

    // =========================================================================
    // Section 2: Auto Eat & Potions
    // =========================================================================

    @ConfigItem(
            keyName = "autoEatFood",
            name = "Auto Eat / Brew Healing",
            description = "Automatically eats food or drinks Xeric's aid / Saradomin brew when HP drops below threshold",
            position = 0,
            section = consumablesSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 25, max = 95)
    @ConfigItem(
            keyName = "eatAtHpPercent",
            name = "Eat At HP %",
            description = "Health percentage threshold to eat food or sip Xeric's aid / Saradomin brew",
            position = 1,
            section = consumablesSection
    )
    default int eatAtHpPercent()
    {
        return 60;
    }

    @Range(min = 15, max = 70)
    @ConfigItem(
            keyName = "criticalHpPercent",
            name = "Critical Combo-Eat HP %",
            description = "Emergency HP threshold for solid food + Karambwan combo-eat or panic Aid/Brew",
            position = 2,
            section = consumablesSection
    )
    default int criticalHpPercent()
    {
        return 35;
    }

    @ConfigItem(
            keyName = "preferBrewsAtOlm",
            name = "Prefer Aid/Brew At Olm",
            description = "Prefers Xeric's aid and Saradomin brew over solid food at Great Olm to preserve attack ticks",
            position = 3,
            section = consumablesSection
    )
    default boolean preferBrewsAtOlm()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDrinkPrayer",
            name = "Auto Drink Prayer Restore",
            description = "Automatically drinks Revitalisation, Prayer potion, Super restore, or Sanfew serum",
            position = 4,
            section = consumablesSection
    )
    default boolean autoDrinkPrayer()
    {
        return true;
    }

    @Range(min = 5, max = 85)
    @ConfigItem(
            keyName = "drinkPrayerAtPoints",
            name = "Drink Prayer At Points",
            description = "Prayer point threshold to sip a restore or prayer dose",
            position = 5,
            section = consumablesSection
    )
    default int drinkPrayerAtPoints()
    {
        return 25;
    }

    @ConfigItem(
            keyName = "autoBrewRestorePairing",
            name = "Auto Brew-Restore Pairing",
            description = "Automatically sips Revitalisation or Super restore after Xeric's aid / Saradomin brew sips",
            position = 6,
            section = consumablesSection
    )
    default boolean autoBrewRestorePairing()
    {
        return true;
    }

    @Range(min = 1, max = 4)
    @ConfigItem(
            keyName = "brewSipsPerRestore",
            name = "Brew Sips Per Restore",
            description = "Number of Aid/Brew sips before automatically drinking a Restore/Revitalisation dose",
            position = 7,
            section = consumablesSection
    )
    default int brewSipsPerRestore()
    {
        return 3;
    }

    @ConfigItem(
            keyName = "autoDrinkOverload",
            name = "Auto Drink Overload (>= 56 HP)",
            description = "Automatically drinks Raid Overload when expired in combat and HP is at least 56",
            position = 8,
            section = consumablesSection
    )
    default boolean autoDrinkOverload()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDrinkPrayerEnhance",
            name = "Auto Drink Prayer Enhance",
            description = "Automatically drinks Raid Prayer enhance when expired in combat",
            position = 9,
            section = consumablesSection
    )
    default boolean autoDrinkPrayerEnhance()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoCurePoison",
            name = "Auto Cure Poison",
            description = "Automatically sips Sanfew serum, Anti-venom+, or Antidote++ when poisoned",
            position = 10,
            section = consumablesSection
    )
    default boolean autoCurePoison()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDrinkStamina",
            name = "Auto Drink Stamina",
            description = "Automatically drinks a Stamina potion dose when run energy drops below threshold",
            position = 11,
            section = consumablesSection
    )
    default boolean autoDrinkStamina()
    {
        return true;
    }

    @Range(min = 10, max = 90)
    @ConfigItem(
            keyName = "drinkStaminaAtEnergy",
            name = "Drink Stamina At Run %",
            description = "Run energy threshold to sip a Stamina potion when Stamina buff is inactive",
            position = 12,
            section = consumablesSection
    )
    default int drinkStaminaAtEnergy()
    {
        return 45;
    }

    // =========================================================================
    // Section 3: Auto Gear Switching
    // =========================================================================

    @ConfigItem(
            keyName = "autoGearSwitching",
            name = "Auto Gear Switching",
            description = "Automatically equips matching Melee, Ranged, Magic, or Pickaxe gear via CC_OP",
            position = 0,
            section = gearSwitchingSection
    )
    default boolean autoGearSwitching()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoSwitchGuardiansPickaxe",
            name = "Auto Equip Pickaxe At Guardians",
            description = "Automatically switches to your Pickaxe when entering Stone Guardians",
            position = 1,
            section = gearSwitchingSection
    )
    default boolean autoSwitchGuardiansPickaxe()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoSwitchVasaCrystalMelee",
            name = "Auto Switch Melee On Vasa Crystal",
            description = "Automatically switches to Melee for Vasa's glowing crystal and back to Ranged for Vasa",
            position = 2,
            section = gearSwitchingSection
    )
    default boolean autoSwitchVasaCrystalMelee()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoSwitchSpecOpener",
            name = "Auto Switch Spec Opener",
            description = "Automatically equips Spec gear when entering Tekton or Olm Left Hand with >= 50% spec",
            position = 3,
            section = gearSwitchingSection
    )
    default boolean autoSwitchSpecOpener()
    {
        return false;
    }

    @ConfigItem(
            keyName = "meleeGear",
            name = "Melee Switch Gear",
            description = "Comma-separated Melee gear names or item IDs",
            position = 4,
            section = gearSwitchingSection
    )
    default String meleeGear()
    {
        return "Dragon hunter lance, Osmumten's fang, Avernic defender, Dragon defender, "
                + "Bandos chestplate, Bandos tassets, Amulet of torture, Ferocious gloves, Fire cape";
    }

    @ConfigItem(
            keyName = "rangedGear",
            name = "Ranged Switch Gear",
            description = "Comma-separated Ranged gear names or item IDs",
            position = 5,
            section = gearSwitchingSection
    )
    default String rangedGear()
    {
        return "Bow of faerdhinen, Crystal helm, Crystal body, Crystal legs, "
                + "Ava's assembler, Necklace of anguish";
    }

    @ConfigItem(
            keyName = "magicGear",
            name = "Magic Switch Gear",
            description = "Comma-separated Magic gear names or item IDs",
            position = 6,
            section = gearSwitchingSection
    )
    default String magicGear()
    {
        return "Trident of the swamp, Ahrim's robetop, Ahrim's robeskirt, "
                + "Occult necklace, Tormented bracelet, Imbued saradomin cape, Elidinis' ward";
    }

    @ConfigItem(
            keyName = "specGear",
            name = "Spec Switch Gear",
            description = "Comma-separated defence-drain / spec weapon names or IDs",
            position = 7,
            section = gearSwitchingSection
    )
    default String specGear()
    {
        return "Dragon warhammer, Bandos godsword";
    }

    @ConfigItem(
            keyName = "pickaxeGear",
            name = "Pickaxe Switch Gear",
            description = "Comma-separated Pickaxe names or IDs for Stone Guardians",
            position = 8,
            section = gearSwitchingSection
    )
    default String pickaxeGear()
    {
        return "Crystal pickaxe, Infernal pickaxe, Dragon pickaxe";
    }

    // =========================================================================
    // Section 4: Humanization
    // =========================================================================

    @ConfigItem(
            keyName = "humanizationProfile",
            name = "Humanization Profile",
            description = "Timing curve and scatter profile for prayer, gear, and consumable micro-assists (OFF = instant)",
            position = 0,
            section = humanizationSection
    )
    default HelperHumanizationProfile humanizationProfile()
    {
        return HelperHumanizationProfile.BALANCED;
    }

    @ConfigItem(
            keyName = "staggerGearSwitches",
            name = "Stagger Multi-Item Gear Switches",
            description = "Spaces multi-item gear swaps off the client thread with log-normal cadence",
            position = 1,
            section = humanizationSection
    )
    default boolean staggerGearSwitches()
    {
        return true;
    }

    @ConfigItem(
            keyName = "fuzzConsumableThresholds",
            name = "Fuzz Eat & Restore Thresholds",
            description = "Varies HP/Prayer/Stamina trigger points slightly per session so thresholds are non-robotic",
            position = 2,
            section = humanizationSection
    )
    default boolean fuzzConsumableThresholds()
    {
        return true;
    }

    // =========================================================================
    // Section 5: Puzzle Room Solvers
    // =========================================================================

    @ConfigItem(
            keyName = "solveCrabsPuzzle",
            name = "Crabs Solver",
            description = "Marks crystal target colors/styles, crab stun timers, and orb hazards",
            position = 0,
            section = puzzlesSection
    )
    default boolean solveCrabsPuzzle()
    {
        return true;
    }

    @ConfigItem(
            keyName = "solveIceDemonPuzzle",
            name = "Ice Demon Solver",
            description = "Marks braziers, kindling target, Icefiend status, and 3x3 Snowball dodge tiles",
            position = 1,
            section = puzzlesSection
    )
    default boolean solveIceDemonPuzzle()
    {
        return true;
    }

    @ConfigItem(
            keyName = "solveThievingPuzzle",
            name = "Thieving Solver",
            description = "Tracks known Poison & Bat chests, highlights 4-chest loops, and prompts grub deposits",
            position = 2,
            section = puzzlesSection
    )
    default boolean solveThievingPuzzle()
    {
        return true;
    }

    @Range(min = 1, max = 28)
    @ConfigItem(
            keyName = "thievingDepositGrubsAt",
            name = "Deposit Grubs At",
            description = "Prompts depositing cavern grubs at the trough once carrying this many",
            position = 3,
            section = puzzlesSection
    )
    default int thievingDepositGrubsAt()
    {
        return 12;
    }

    @ConfigItem(
            keyName = "solveTightropePuzzle",
            name = "Tightrope Solver",
            description = "Highlights Mages first, Rangers, Keystone crystal, and Barrier exit",
            position = 4,
            section = puzzlesSection
    )
    default boolean solveTightropePuzzle()
    {
        return true;
    }

    // =========================================================================
    // Section 6: Overlays & Alerts
    // =========================================================================

    @ConfigItem(
            keyName = "showHudOverlay",
            name = "Show HUD Overlay",
            description = "Displays room, Olm cycle/head facing, instructions, prep counts, and supply checklist",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSceneOverlay",
            name = "Show Scene Tile Markers",
            description = "Renders 3D safe tiles, Olm head-turn markers, hazards, and NPC outlines",
            position = 1,
            section = overlaysSection
    )
    default boolean showSceneOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showPrayerHelperOverlay",
            name = "Show Floating Prayer Box",
            description = "Renders ABOVE_CHATBOX_RIGHT overhead prayer box with tick countdown",
            position = 2,
            section = overlaysSection
    )
    default boolean showPrayerHelperOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showWidgetOverlay",
            name = "Show Widget Highlights",
            description = "Highlights target prayer on Prayer tab, switch gear in Inventory, and Thrall spell",
            position = 3,
            section = overlaysSection
    )
    default boolean showWidgetOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showFlashOverlay",
            name = "Show Screen Flash Alerts",
            description = "Pulses screen border for Olm Spheres, Phase 3 sync, Burn With Me, and Vasa teleport",
            position = 4,
            section = overlaysSection
    )
    default boolean showFlashOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableSoundAlerts",
            name = "Enable Sound Alerts",
            description = "Plays Rs2SoundAlert cues on urgent Olm specials and low prayer warnings",
            position = 5,
            section = overlaysSection
    )
    default boolean enableSoundAlerts()
    {
        return true;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            keyName = "soundVolume",
            name = "Sound Alert Volume",
            description = "Volume percentage for Rs2SoundAlert audio notifications",
            position = 6,
            section = overlaysSection
    )
    default int soundVolume()
    {
        return 80;
    }

    // =========================================================================
    // Section 7: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            keyName = "enableBankFilter",
            name = "Enable Bank Filter Button",
            description = "Adds a 1-click CoX Supplies filter button to the Bank header",
            position = 0,
            section = suppliesSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableGeFilter",
            name = "Enable GE Filter Button",
            description = "Adds a 1-click CoX Supplies filter button to the Grand Exchange search bar",
            position = 1,
            section = suppliesSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeDragonPickaxe",
            name = "Include Pickaxe In Prep",
            description = "Includes Dragon/Crystal/Infernal pickaxe in Bank/GE supply checklist",
            position = 2,
            section = suppliesSection
    )
    default boolean includeDragonPickaxe()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeDragonAxe",
            name = "Include Axe In Prep",
            description = "Includes Dragon/Crystal/Infernal axe in Bank/GE supply checklist",
            position = 3,
            section = suppliesSection
    )
    default boolean includeDragonAxe()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeDwhOrBgs",
            name = "Include DWH / BGS / Maul",
            description = "Includes a defence-lowering spec weapon in Bank/GE supply checklist",
            position = 4,
            section = suppliesSection
    )
    default boolean includeDwhOrBgs()
    {
        return true;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            keyName = "saradominBrewCount",
            name = "Bank Saradomin Brews",
            description = "Number of Saradomin brew(4) to prep for raid entry",
            position = 5,
            section = suppliesSection
    )
    default int saradominBrewCount()
    {
        return 6;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            keyName = "superRestoreCount",
            name = "Bank Super Restores",
            description = "Number of Super restore(4) to prep for raid entry",
            position = 6,
            section = suppliesSection
    )
    default int superRestoreCount()
    {
        return 3;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            keyName = "staminaPotionCount",
            name = "Bank Stamina Potions",
            description = "Number of Stamina potion(4) to prep for raid entry",
            position = 7,
            section = suppliesSection
    )
    default int staminaPotionCount()
    {
        return 2;
    }

    @Range(min = 0, max = 4)
    @ConfigItem(
            keyName = "sanfewSerumCount",
            name = "Bank Sanfew Serums",
            description = "Number of Sanfew serum(4) to prep for Shamans/poison",
            position = 8,
            section = suppliesSection
    )
    default int sanfewSerumCount()
    {
        return 1;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            keyName = "prepAidTarget",
            name = "In-Raid Xeric's Aid Target",
            description = "Target Xeric's aid potions for in-raid Farming/Herblore prep checklist",
            position = 9,
            section = suppliesSection
    )
    default int prepAidTarget()
    {
        return 6;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            keyName = "prepRevitalisationTarget",
            name = "In-Raid Revitalisation Target",
            description = "Target Revitalisation potions for in-raid Farming/Herblore prep checklist",
            position = 10,
            section = suppliesSection
    )
    default int prepRevitalisationTarget()
    {
        return 3;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            keyName = "prepOverloadTarget",
            name = "In-Raid Overload Target",
            description = "Target Overload potions for in-raid Farming/Herblore prep checklist",
            position = 11,
            section = suppliesSection
    )
    default int prepOverloadTarget()
    {
        return 2;
    }

    @Range(min = 0, max = 4)
    @ConfigItem(
            keyName = "prepEnhanceTarget",
            name = "In-Raid Prayer Enhance Target",
            description = "Target Prayer enhance potions for in-raid Farming/Herblore prep checklist",
            position = 12,
            section = suppliesSection
    )
    default int prepEnhanceTarget()
    {
        return 1;
    }
}
