package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;

@ConfigGroup("fortiscolosseum")
public interface FortisColosseumConfig extends Config
{
    @Getter
    @RequiredArgsConstructor
    enum ThrallStyle
    {
        SKELETON("Skeleton (Ranged)", ThrallType.RANGED),
        GHOST("Ghost (Magic)", ThrallType.MAGIC),
        ZOMBIE("Zombie (Melee)", ThrallType.MELEE);

        private final String displayName;
        private final ThrallType thrallType;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum DoubleSouthMethod
    {
        NORTH_ROTATION("Rotate North (26,44)"),
        AB_OFFTICK("Stay A/B Offtick");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum MeleeWeaponChoice
    {
        OSMUMTENS_FANG("Osmumten's fang", ItemID.OSMUMTENS_FANG, false),
        NOXIOUS_HALBERD("Noxious halberd", ItemID.NOXIOUS_HALBERD, true),
        ABYSSAL_TENTACLE("Abyssal tentacle", ItemID.ABYSSAL_TENTACLE, false);

        private final String displayName;
        private final int itemId;
        private final boolean twoHanded;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum SolGrappleAssistMode
    {
        VISUAL_ONLY("Visual & Sound Only"),
        AUTO_SAFE_DEFEND("Auto Safe Defend (Tick 2)"),
        AUTO_PERFECT_PARRY("Auto Perfect Parry (Tick 4)");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @ConfigSection(
            name = "Combat & Prayer Assists",
            description = "Opt-in client-thread-safe prayer, thrall, and menu swap assists",
            position = 0
    )
    String combatAssistsSection = "combatAssists";

    @ConfigSection(
            name = "Auto Eat & Prayer Restore",
            description = "Automatic food eating, brew/restore pairing, and prayer restoration",
            position = 1
    )
    String consumablesSection = "consumables";

    @ConfigSection(
            name = "Humanization",
            description = "Silent micro-assist reaction timing, stagger, and click scatter (never steals cursor)",
            position = 2
    )
    String humanizationSection = "humanization";

    @ConfigSection(
            name = "Fremennik Gear Switching",
            description = "Client-thread-safe auto gear switches for Fremennik Warband",
            position = 3
    )
    String gearSwitchingSection = "gearSwitching";

    @ConfigSection(
            name = "Wave 12: Sol Heredit",
            description = "Triple Parry auto-prayers, Grapple defend assist, Hover Method tile, and danger footprints",
            position = 4
    )
    String solHereditSection = "solHeredit";

    @ConfigSection(
            name = "Overlays & Guidance",
            description = "Safe tile guidance, prayer box, modifier advisor, and alerts",
            position = 5
    )
    String overlaysSection = "overlays";

    @ConfigSection(
            name = "Bank & GE Supply Filters",
            description = "1-click supply filters tailored to your budget hybrid loadout",
            position = 6
    )
    String suppliesSection = "supplies";

    // --- Combat & Prayer Assists ---

    @ConfigItem(
            keyName = "autoSwitchOverheadPrayers",
            name = "Auto Overhead Prayers",
            description = "Automatically switch Protect from Magic/Missiles/Melee during waves 1-11",
            position = 0,
            section = combatAssistsSection
    )
    default boolean autoSwitchOverheadPrayers()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoPreWavePrayer",
            name = "Auto Pre-Wave Prayer",
            description = "Set the recommended overhead prayer as a wave starts (never while idle or picking modifiers)",
            position = 1,
            section = combatAssistsSection
    )
    default boolean autoPreWavePrayer()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoOffensivePrayer",
            name = "Auto Offensive Prayer",
            description = "Keep your best unlocked Melee/Ranged/Magic offensive prayer active in combat",
            position = 2,
            section = combatAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDisablePrayersBetweenWaves",
            name = "Auto-Disable Between Waves",
            description = "Turn off active prayers once a wave clears to preserve prayer points",
            position = 3,
            section = combatAssistsSection
    )
    default boolean autoDisablePrayersBetweenWaves()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoCastThralls",
            name = "Auto-Cast Arceuus Thralls (Waves 1-11)",
            description = "Automatically summon an Arceuus thrall during waves 1-11 (disabled on Wave 12)",
            position = 4,
            section = combatAssistsSection
    )
    default boolean autoCastThralls()
    {
        return true;
    }

    @ConfigItem(
            keyName = "thrallStyle",
            name = "Thrall Type",
            description = "Preferred Arceuus thrall to summon during waves",
            position = 5,
            section = combatAssistsSection
    )
    default ThrallStyle thrallStyle()
    {
        return ThrallStyle.SKELETON;
    }

    @ConfigItem(
            keyName = "leftClickFremennikPriority",
            name = "Left-Click Fremennik Priority",
            description = "Promote Berserker > Seer > Archer left-click Attack when warbanders overlap",
            position = 6,
            section = combatAssistsSection
    )
    default boolean leftClickFremennikPriority()
    {
        return true;
    }

    @ConfigItem(
            keyName = "shiftClickWalkHere",
            name = "Shift-Click Walk Here Over NPCs",
            description = "Hold Shift to left-click Walk Here through NPC clickboxes while dodging",
            position = 7,
            section = combatAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    // --- Auto Eat & Prayer Restore ---

    @ConfigItem(
            keyName = "autoEatFood",
            name = "Auto Eat Food / Brew",
            description = "Automatically eat solid food or drink Saradomin brew when HP drops below threshold",
            position = 0,
            section = consumablesSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 10, max = 99)
    @ConfigItem(
            keyName = "eatAtHp",
            name = "Eat Below HP",
            description = "HP threshold to automatically eat food or sip a Saradomin brew",
            position = 1,
            section = consumablesSection
    )
    default int eatAtHp()
    {
        return 40;
    }

    @Range(min = 0, max = 80)
    @ConfigItem(
            keyName = "comboEatAtHp",
            name = "Critical Combo-Eat HP",
            description = "Emergency HP threshold for Hard Food + Brew + Karambwan combo eat (0 disables)",
            position = 2,
            section = consumablesSection
    )
    default int comboEatAtHp()
    {
        return 25;
    }

    @ConfigItem(
            keyName = "useSaradominBrews",
            name = "Use Saradomin Brews",
            description = "Allow Saradomin brews as healing fallback and in emergency combo eats",
            position = 3,
            section = consumablesSection
    )
    default boolean useSaradominBrews()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoDrinkPrayer",
            name = "Auto Drink Prayer Restore",
            description = "Automatically drink lowest-dose Prayer potion, Super restore, or Sanfew serum",
            position = 4,
            section = consumablesSection
    )
    default boolean autoDrinkPrayer()
    {
        return true;
    }

    @Range(min = 1, max = 95)
    @ConfigItem(
            keyName = "drinkPrayerAtPoints",
            name = "Drink Prayer Under Points",
            description = "Prayer point threshold to automatically sip a prayer restore dose",
            position = 5,
            section = consumablesSection
    )
    default int drinkPrayerAtPoints()
    {
        return 20;
    }

    @ConfigItem(
            keyName = "autoBrewRestorePairing",
            name = "Auto Brew-Restore Pairing",
            description = "Automatically sip a Super restore after Saradomin brew sips or combat stat drain",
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
            description = "Number of Saradomin brew sips before automatically drinking a restore dose",
            position = 7,
            section = consumablesSection
    )
    default int brewSipsPerRestore()
    {
        return 3;
    }

    // --- Humanization ---

    @ConfigItem(
            keyName = "humanizationProfile",
            name = "Humanization Profile",
            description = "Reaction timing and non-repeating click scatter profile for micro-assists (OFF = instant)",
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
            description = "Spaces Fremennik gear swap items off the client thread with log-normal cadence",
            position = 1,
            section = humanizationSection
    )
    default boolean staggerGearSwitches()
    {
        return true;
    }

    @ConfigItem(
            keyName = "fuzzConsumableThresholds",
            name = "Fuzz Eat & Prayer Thresholds",
            description = "Varies HP and Prayer triggers slightly upward each wave so thresholds stay non-robotic",
            position = 2,
            section = humanizationSection
    )
    default boolean fuzzConsumableThresholds()
    {
        return true;
    }

    // --- Fremennik Gear Switching ---

    @ConfigItem(
            keyName = "autoGearSwitchFremennik",
            name = "Auto Fremennik Gear Switch",
            description = "Equip Magic (Berserker), Ranged (Seer), or Melee (Archer) switch via CC_OP",
            position = 0,
            section = gearSwitchingSection
    )
    default boolean autoGearSwitchFremennik()
    {
        return true;
    }

    @ConfigItem(
            keyName = "magicSwitchGear",
            name = "Magic Switch (Berserker)",
            description = "Comma-separated items to equip against Fremennik Berserker",
            position = 1,
            section = gearSwitchingSection
    )
    default String magicSwitchGear()
    {
        return "Sanguinesti staff";
    }

    @ConfigItem(
            keyName = "rangedSwitchGear",
            name = "Ranged Switch (Seer)",
            description = "Comma-separated items to equip against Fremennik Seer",
            position = 2,
            section = gearSwitchingSection
    )
    default String rangedSwitchGear()
    {
        return "Bow of faerdhinen, Crystal helm, Crystal body, Necklace of anguish";
    }

    @ConfigItem(
            keyName = "meleeSwitchGear",
            name = "Melee Switch (Archer)",
            description = "Comma-separated items to equip against Fremennik Archer (first available weapon used)",
            position = 3,
            section = gearSwitchingSection
    )
    default String meleeSwitchGear()
    {
        return "Serpentine helm, Eclipse moon chestplate, Amulet of fury, Osmumten's fang, Abyssal tentacle, Noxious halberd, Avernic defender";
    }

    // --- Wave 12: Sol Heredit ---

    @ConfigItem(
            keyName = "autoSolTripleParry",
            name = "Auto Triple Parry Prayers",
            description = "Flick Protect from Melee on Triple Parry hits (+3, +6, +9/+10) and drop immediately after each hit",
            position = 0,
            section = solHereditSection
    )
    default boolean autoSolTripleParry()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoSolKeepOverheadsOff",
            name = "Auto Keep Overheads Off",
            description = "Disable protection overheads outside Triple Parry on Wave 12 so Sol does not punish eager prayers",
            position = 1,
            section = solHereditSection
    )
    default boolean autoSolKeepOverheadsOff()
    {
        return true;
    }

    @ConfigItem(
            keyName = "solGrappleAssistMode",
            name = "Grapple Assist Mode",
            description = "Visual alert only, safe Tick 2 auto-defend, or Tick 4 Perfect Parry via silent CC_OP",
            position = 2,
            section = solHereditSection
    )
    default SolGrappleAssistMode solGrappleAssistMode()
    {
        return SolGrappleAssistMode.AUTO_SAFE_DEFEND;
    }

    @ConfigItem(
            keyName = "showSolHoverTile",
            name = "Show Hover Method Tile",
            description = "Highlight the preemptive safe Hover Method tile based on Sol's previous attack",
            position = 3,
            section = solHereditSection
    )
    default boolean showSolHoverTile()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSolDangerFootprints",
            name = "Show Sol Danger Footprints",
            description = "Highlight Spear 1/2, Shield 1/2, Light Beam, incoming Molten Sand, and Volatility danger tiles",
            position = 4,
            section = solHereditSection
    )
    default boolean showSolDangerFootprints()
    {
        return true;
    }

    // --- Overlays & Guidance ---

    @ConfigItem(
            keyName = "showHudOverlay",
            name = "HUD Step & Supply Panel",
            description = "Show current wave step, reinforcement timer, modifiers, and missing supplies",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSceneOverlay",
            name = "Scene Safe Tiles & Targets",
            description = "Highlight next-click safe tiles, kill order, Manticore orbs, and floor hazards",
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
            description = "Show floating prayer indicator above chatbox with upcoming switch preview",
            position = 2,
            section = overlaysSection
    )
    default boolean showPrayerHelper()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showWidgetOverlay",
            name = "Prayer Tab & Gear Highlights",
            description = "Highlight required prayer and inventory gear switches in side tabs",
            position = 3,
            section = overlaysSection
    )
    default boolean showWidgetOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showModifierAdvisor",
            name = "Intermission Modifier Advisor",
            description = "Color-code modifier choices (Green=Pick, Yellow=OK, Red=Avoid) between waves",
            position = 4,
            section = overlaysSection
    )
    default boolean showModifierAdvisor()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showMyopiaAttackRange",
            name = "Myopia Range Indicator",
            description = "Display effective weapon attack range adjusted for active Myopia stacks",
            position = 5,
            section = overlaysSection
    )
    default boolean showMyopiaAttackRange()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showDestackAndTrapTiles",
            name = "Show Destack & Trap Tiles",
            description = "Show NW Jaguar trap, Shaman offtick, and pillar destack tiles",
            position = 6,
            section = overlaysSection
    )
    default boolean showDestackAndTrapTiles()
    {
        return true;
    }

    @ConfigItem(
            keyName = "doubleSouthMethod",
            name = "Double South Strategy",
            description = "Preferred double-south spawn solve routing",
            position = 7,
            section = overlaysSection
    )
    default DoubleSouthMethod doubleSouthMethod()
    {
        return DoubleSouthMethod.NORTH_ROTATION;
    }

    @ConfigItem(
            keyName = "screenFlashAlerts",
            name = "Screen Flash Alerts",
            description = "Flash screen borders on danger tiles, lethal unprayed hits, or high Doom",
            position = 8,
            section = overlaysSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @ConfigItem(
            keyName = "soundAlerts",
            name = "Sound Alerts",
            description = "Play alert chimes on urgent Colosseum hazards",
            position = 9,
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
            position = 10,
            section = overlaysSection
    )
    default int soundVolume()
    {
        return 65;
    }

    // --- Bank & GE Supply Filters ---

    @ConfigItem(
            keyName = "enableBankFilter",
            name = "Enable Bank Supply Filter",
            description = "Add 1-click Colosseum Supplies filter button to the Bank header",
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
            description = "Add 1-click Colosseum Supplies filter button to the Grand Exchange search bar",
            position = 1,
            section = suppliesSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "meleeWaveWeapon",
            name = "Primary Melee Wave Weapon",
            description = "Primary melee weapon for waves (Abyssal tentacle is also kept for Sol Heredit)",
            position = 2,
            section = suppliesSection
    )
    default MeleeWeaponChoice meleeWaveWeapon()
    {
        return MeleeWeaponChoice.OSMUMTENS_FANG;
    }

    @ConfigItem(
            keyName = "includeBookOfTheDeadAndRunes",
            name = "Include Thrall Book & Runes",
            description = "Require Book of the dead, Rune pouch, and Death Charge / Thrall runes",
            position = 3,
            section = suppliesSection
    )
    default boolean includeBookOfTheDeadAndRunes()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeSanfewSerum",
            name = "Include Sanfew Serum (Optional)",
            description = "Serpentine helm already blocks venom; enable if you also carry a Sanfew serum",
            position = 4,
            section = suppliesSection
    )
    default boolean includeSanfewSerum()
    {
        return false;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            keyName = "saradominBrewCount",
            name = "Saradomin Brews (4)",
            description = "Target number of Saradomin brew(4) doses/potions to carry",
            position = 5,
            section = suppliesSection
    )
    default int saradominBrewCount()
    {
        return 4;
    }

    @Range(min = 0, max = 14)
    @ConfigItem(
            keyName = "superRestoreCount",
            name = "Super Restores (4)",
            description = "Target number of Super restore(4) potions to carry",
            position = 6,
            section = suppliesSection
    )
    default int superRestoreCount()
    {
        return 6;
    }

    @Range(min = 0, max = 4)
    @ConfigItem(
            keyName = "divineSuperCombatCount",
            name = "Divine Super Combats (4)",
            description = "Target number of Divine super combat potions",
            position = 7,
            section = suppliesSection
    )
    default int divineSuperCombatCount()
    {
        return 1;
    }

    @Range(min = 0, max = 4)
    @ConfigItem(
            keyName = "divineRangingCount",
            name = "Divine Ranging Potions (4)",
            description = "Target number of Divine ranging potions",
            position = 8,
            section = suppliesSection
    )
    default int divineRangingCount()
    {
        return 1;
    }
}
