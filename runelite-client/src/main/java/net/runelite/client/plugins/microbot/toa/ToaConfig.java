package net.runelite.client.plugins.microbot.toa;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("tombsofamascuthelper")
public interface ToaConfig extends Config
{
    @Getter
    @RequiredArgsConstructor
    enum WardensP3Style
    {
        RANGED("Ranged", ToaCombatStyle.RANGED),
        MAGIC("Magic", ToaCombatStyle.MAGIC),
        MELEE("Melee", ToaCombatStyle.MELEE);

        private final String displayName;
        private final ToaCombatStyle combatStyle;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @ConfigSection(
            name = "Combat & Prayer Assists",
            description = "Client-thread-safe overhead prayer, offensive prayer, and menu swap assists",
            position = 0
    )
    String combatAssistsSection = "combatAssists";

    @ConfigSection(
            name = "Auto Eat & Prayer Potions",
            description = "Client-thread-safe auto-eat, panic Ambrosia, prayer restore, and brew/restore pairing",
            position = 1
    )
    String consumablesSection = "consumables";

    @ConfigSection(
            name = "Auto Gear Switching",
            description = "Client-thread-safe CC_OP gear switches for Akkha, Apmeken, Kephri, Ba-Ba, and Wardens",
            position = 2
    )
    String gearSwitchingSection = "gearSwitching";

    @ConfigSection(
            name = "Puzzle Room Solvers",
            description = "Solvers and guidance for Scabaras, Het, Crondis, and Apmeken",
            position = 3
    )
    String puzzlesSection = "puzzles";

    @ConfigSection(
            name = "Overlays & Invocations",
            description = "Safe tile overlays, alerts, and boss invocation AoE settings",
            position = 4
    )
    String overlaysSection = "overlays";

    @ConfigSection(
            name = "Bank & GE Supply Filters",
            description = "1-click supply filters for ToA raids",
            position = 5
    )
    String suppliesSection = "supplies";

    // --- Combat & Prayer Assists ---

    @ConfigItem(
            keyName = "autoSwitchOverheadPrayers",
            name = "Auto Overhead Prayers",
            description = "Automatically switch Protect from Magic/Missiles/Melee across all ToA rooms",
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
            description = "Keep your best unlocked Melee/Ranged/Magic offensive prayer active in combat",
            position = 1,
            section = combatAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDisablePrayersOnClear",
            name = "Auto-Disable On Clear",
            description = "Turn off active prayers when returning to Nexus/Lobby or after room clear",
            position = 2,
            section = combatAssistsSection
    )
    default boolean autoDisablePrayersOnClear()
    {
        return true;
    }

    @ConfigItem(
            keyName = "akkhaEnrageRedemptionAt300Plus",
            name = "Akkha Enrage Redemption (300+)",
            description = "Use Redemption during Akkha enrage at 300+ raid level where Protect from Magic does not help solo",
            position = 3,
            section = combatAssistsSection
    )
    default boolean akkhaEnrageRedemptionAt300Plus()
    {
        return false;
    }

    @ConfigItem(
            keyName = "shiftClickWalkHere",
            name = "Shift-Click Walk Here Over NPCs",
            description = "Hold Shift to left-click Walk Here through boss or minion clickboxes",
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
            description = "Promote Apmeken Shaman/Volatile over Thralls and Kephri Scarab Swarms to left-click",
            position = 5,
            section = combatAssistsSection
    )
    default boolean leftClickPrioritySwaps()
    {
        return true;
    }

    // --- Auto Eat & Prayer Potions ---

    @ConfigItem(
            keyName = "autoEatFood",
            name = "Auto Eat Food / Healing",
            description = "Automatically eat solid food, Nectar, or Saradomin brew via CC_OP when HP drops below threshold",
            position = 0,
            section = consumablesSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 20, max = 95)
    @ConfigItem(
            keyName = "eatAtHpPercent",
            name = "Eat At HP %",
            description = "Health percentage threshold to eat food or drink Nectar/Brew",
            position = 1,
            section = consumablesSection
    )
    default int eatAtHpPercent()
    {
        return 60;
    }

    @ConfigItem(
            keyName = "usePanicAmbrosia",
            name = "Use Panic Ambrosia / Combo Eat",
            description = "Drink Ambrosia or combo-eat Karambwan when HP drops below critical threshold",
            position = 2,
            section = consumablesSection
    )
    default boolean usePanicAmbrosia()
    {
        return true;
    }

    @Range(min = 15, max = 75)
    @ConfigItem(
            keyName = "panicAmbrosiaHpPercent",
            name = "Panic Ambrosia HP %",
            description = "Critical health percentage threshold for Ambrosia or Karambwan combo-eat",
            position = 3,
            section = consumablesSection
    )
    default int panicAmbrosiaHpPercent()
    {
        return 35;
    }

    @ConfigItem(
            keyName = "autoDrinkPrayer",
            name = "Auto Drink Prayer Potions",
            description = "Automatically drink Tears of Elidinis, Prayer potion, Super restore, or Sanfew serum",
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
            description = "Prayer point threshold to drink a prayer restore dose",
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
            description = "Drink a Restore/Tears dose automatically after sipping Nectar or Saradomin brews",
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
            description = "Number of Nectar or Brew sips before automatically drinking a restore dose",
            position = 7,
            section = consumablesSection
    )
    default int brewSipsPerRestore()
    {
        return 3;
    }

    @ConfigItem(
            keyName = "autoCrushSmellingSalts",
            name = "Auto Crush Smelling Salts",
            description = "Automatically crush Smelling salts inside boss rooms when the salt timer is inactive",
            position = 8,
            section = consumablesSection
    )
    default boolean autoCrushSmellingSalts()
    {
        return true;
    }

    @ConfigItem(
            keyName = "onADietActive",
            name = "On a Diet Invocation Active",
            description = "Skip solid food and prefer Nectar/Brews/Ambrosia (also auto-detected from chat)",
            position = 9,
            section = consumablesSection
    )
    default boolean onADietActive()
    {
        return false;
    }

    @ConfigItem(
            keyName = "dehydrationActive",
            name = "Dehydration Invocation Active",
            description = "Skip healing potions and rely on solid food (also auto-detected from chat)",
            position = 10,
            section = consumablesSection
    )
    default boolean dehydrationActive()
    {
        return false;
    }

    // --- Auto Gear Switching ---

    @ConfigItem(
            keyName = "autoGearSwitch",
            name = "Auto Gear Switching",
            description = "Automatically equip configured Melee/Ranged/Magic gear via CC_OP when encounter style changes",
            position = 0,
            section = gearSwitchingSection
    )
    default boolean autoGearSwitch()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoCoreSpecSwitch",
            name = "Auto Wardens Core Spec Switch",
            description = "Automatically switch to Core Spec gear when Wardens Phase 2 Core is exposed",
            position = 1,
            section = gearSwitchingSection
    )
    default boolean autoCoreSpecSwitch()
    {
        return true;
    }

    @ConfigItem(
            keyName = "wardensP3PreferredStyle",
            name = "Wardens P3/P4 Style",
            description = "Preferred combat gear style during Wardens Phase 3 and Enrage (switches to Melee on siphons)",
            position = 2,
            section = gearSwitchingSection
    )
    default WardensP3Style wardensP3PreferredStyle()
    {
        return WardensP3Style.RANGED;
    }

    @ConfigItem(
            keyName = "meleeSwitchGear",
            name = "Melee Switch Gear",
            description = "Comma-separated items or IDs for Melee switches",
            position = 3,
            section = gearSwitchingSection
    )
    default String meleeSwitchGear()
    {
        return "Zamorakian hasta, Avernic defender";
    }

    @ConfigItem(
            keyName = "rangedSwitchGear",
            name = "Ranged Switch Gear",
            description = "Comma-separated items or IDs for Ranged switches",
            position = 4,
            section = gearSwitchingSection
    )
    default String rangedSwitchGear()
    {
        return "Eclipse atlatl";
    }

    @ConfigItem(
            keyName = "magicSwitchGear",
            name = "Magic Switch Gear",
            description = "Comma-separated items or IDs for Magic switches",
            position = 5,
            section = gearSwitchingSection
    )
    default String magicSwitchGear()
    {
        return "Trident of the seas, Avernic defender, Occult necklace, Bloodbark body, Bloodbark legs, Imbued zamorak cape";
    }

    @ConfigItem(
            keyName = "coreSpecSwitchGear",
            name = "Wardens Core Spec Gear",
            description = "Comma-separated items or IDs to equip when Wardens Core exposes",
            position = 6,
            section = gearSwitchingSection
    )
    default String coreSpecSwitchGear()
    {
        return "Dragon dagger, Avernic defender";
    }

    @ConfigItem(
            keyName = "kephriMeleeOverride",
            name = "Kephri Melee Gear",
            description = "Comma-separated items or IDs for Kephri (prefers Keris Partisan of Breaching if carried)",
            position = 7,
            section = gearSwitchingSection
    )
    default String kephriMeleeOverride()
    {
        return "Keris partisan of breaching, Keris partisan, Zamorakian hasta, Avernic defender";
    }

    @ConfigItem(
            keyName = "restoreBaseArmour",
            name = "Restore Base Armour",
            description = "Remember the armour worn with your Melee/Ranged weapon and put it back after a Magic switch",
            position = 8,
            section = gearSwitchingSection
    )
    default boolean restoreBaseArmour()
    {
        return true;
    }

    // --- Puzzle Room Solvers ---

    @ConfigItem(
            keyName = "solveScabarasPuzzles",
            name = "Scabaras Puzzle Solver",
            description = "Solve Lights Out, Addition, Matching, Simon Says, and Obelisk order puzzles",
            position = 0,
            section = puzzlesSection
    )
    default boolean solveScabarasPuzzles()
    {
        return true;
    }

    @ConfigItem(
            keyName = "solveHetPuzzle",
            name = "Het Mirror Puzzle Solver",
            description = "Highlight walls to mine, dirty mirrors to clean, and mirror orientations for Het's Seal",
            position = 1,
            section = puzzlesSection
    )
    default boolean solveHetPuzzle()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showHetBeamTimer",
            name = "Het 9-Tick Beam Timer",
            description = "Display countdown until the caster statue fires and alert 1 tick before seal opens",
            position = 2,
            section = puzzlesSection
    )
    default boolean showHetBeamTimer()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showCrondisGuide",
            name = "Crondis Waterfalls & Traps",
            description = "Highlight active waterfalls, poison clouds, spear traps, and crocodiles",
            position = 3,
            section = puzzlesSection
    )
    default boolean showCrondisGuide()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showApmekenHelper",
            name = "Apmeken Wave & Sight Helper",
            description = "Color-code baboons by weakness and highlight Pillars, Vents, and Corruption cures",
            position = 4,
            section = puzzlesSection
    )
    default boolean showApmekenHelper()
    {
        return true;
    }

    // --- Overlays & Invocations ---

    @ConfigItem(
            keyName = "showHudOverlay",
            name = "HUD Status & Supply Panel",
            description = "Show current room, Raid Level, phase guidance, and missing supplies",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSceneOverlay",
            name = "Scene Safe Tiles & Hazards",
            description = "Render safe tiles, danger tiles, puzzle overlays, and NPC indicators",
            position = 1,
            section = overlaysSection
    )
    default boolean showSceneOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showPrayerHelper",
            name = "Floating Prayer Box",
            description = "Show floating prayer box above chatbox with upcoming switch countdown",
            position = 2,
            section = overlaysSection
    )
    default boolean showPrayerHelper()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showWidgetOverlay",
            name = "Prayer & Inventory Highlights",
            description = "Highlight required overhead prayer, target switch gear, and consumable slots",
            position = 3,
            section = overlaysSection
    )
    default boolean showWidgetOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "screenFlashAlerts",
            name = "Screen Flash Alerts",
            description = "Pulse screen border for urgent hazards (Dung, Mind the Gap, Sight, Enrage lightning)",
            position = 4,
            section = overlaysSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @ConfigItem(
            keyName = "soundAlerts",
            name = "Sound Alerts",
            description = "Play Rs2SoundAlert chimes on urgent ToA mechanics or low prayer",
            position = 5,
            section = overlaysSection
    )
    default boolean soundAlerts()
    {
        return true;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            keyName = "soundVolume",
            name = "Alert Volume",
            description = "Volume percentage for Rs2SoundAlert chimes",
            position = 6,
            section = overlaysSection
    )
    default int soundVolume()
    {
        return 65;
    }

    @ConfigItem(
            keyName = "aerialAssaultActive",
            name = "Aerial Assault Invocation",
            description = "Expand Kephri fireball and bomber danger tiles to 3x3",
            position = 7,
            section = overlaysSection
    )
    default boolean aerialAssaultActive()
    {
        return false;
    }

    @ConfigItem(
            keyName = "upsetStomachActive",
            name = "Upset Stomach Invocation",
            description = "Account for expanded 5x5 Zebak acid and 3x3 water jug splash radius",
            position = 8,
            section = overlaysSection
    )
    default boolean upsetStomachActive()
    {
        return false;
    }

    @ConfigItem(
            keyName = "shakingThingsUpActive",
            name = "Shaking Things Up Invocation",
            description = "Expand Ba-Ba shockwave slam warning radius from 5x5 to 7x7",
            position = 9,
            section = overlaysSection
    )
    default boolean shakingThingsUpActive()
    {
        return false;
    }

    // --- Bank & GE Supply Filters ---

    @ConfigItem(
            keyName = "enableBankFilter",
            name = "Enable Bank Supply Filter",
            description = "Add 1-click ToA Supplies filter button to the Bank header",
            position = 0,
            section = suppliesSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableGeFilter",
            name = "Enable GE Supply Filter",
            description = "Add 1-click ToA Supplies filter button to the Grand Exchange search bar",
            position = 1,
            section = suppliesSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @Range(min = 0, max = 10)
    @ConfigItem(
            keyName = "saradominBrewCount",
            name = "Saradomin Brews (4)",
            description = "Target Saradomin brew(4) potions to bring",
            position = 2,
            section = suppliesSection
    )
    default int saradominBrewCount()
    {
        return 4;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            keyName = "superRestoreCount",
            name = "Super Restores (4)",
            description = "Target Super restore(4) potions to bring",
            position = 3,
            section = suppliesSection
    )
    default int superRestoreCount()
    {
        return 6;
    }

    @Range(min = 0, max = 8)
    @ConfigItem(
            keyName = "prayerPotionCount",
            name = "Prayer Potions (4)",
            description = "Optional Prayer potion(4) count to bring",
            position = 4,
            section = suppliesSection
    )
    default int prayerPotionCount()
    {
        return 0;
    }

    @Range(min = 0, max = 8)
    @ConfigItem(
            keyName = "hardFoodCount",
            name = "Hard Food (Angler/Manta)",
            description = "Number of solid food pieces to bring (set 0 when running On a Diet)",
            position = 5,
            section = suppliesSection
    )
    default int hardFoodCount()
    {
        return 2;
    }

    @Range(min = 0, max = 3)
    @ConfigItem(
            keyName = "divineSuperCombatCount",
            name = "Divine Super Combats (4)",
            description = "Target Divine super combat(4) potions to bring",
            position = 6,
            section = suppliesSection
    )
    default int divineSuperCombatCount()
    {
        return 1;
    }

    @Range(min = 0, max = 3)
    @ConfigItem(
            keyName = "divineRangingCount",
            name = "Divine Ranging Potions (4)",
            description = "Target Divine ranging(4) potions to bring",
            position = 7,
            section = suppliesSection
    )
    default int divineRangingCount()
    {
        return 1;
    }

    @ConfigItem(
            keyName = "includeSanfewOrAntidote",
            name = "Include Sanfew / Antidote++",
            description = "Include a poison/venom cure potion in the supply checklist",
            position = 8,
            section = suppliesSection
    )
    default boolean includeSanfewOrAntidote()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeDds",
            name = "Include Dragon Dagger (Core)",
            description = "Include Dragon dagger(p++) for Wardens Phase 2 Core",
            position = 9,
            section = suppliesSection
    )
    default boolean includeDds()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeKerisPartisan",
            name = "Include Keris Partisan",
            description = "Include Keris partisan (or Breaching/Sun) for Kephri",
            position = 10,
            section = suppliesSection
    )
    default boolean includeKerisPartisan()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includePickaxe",
            name = "Include Dragon Pickaxe",
            description = "Include Dragon pickaxe if not stored in Path of Het statue",
            position = 11,
            section = suppliesSection
    )
    default boolean includePickaxe()
    {
        return false;
    }
}
