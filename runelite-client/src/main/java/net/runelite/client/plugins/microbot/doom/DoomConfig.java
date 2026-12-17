package net.runelite.client.plugins.microbot.doom;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;

import java.awt.Color;

@ConfigGroup(DoomConfig.GROUP)
public interface DoomConfig extends Config
{
    String GROUP = "doomHelper";

    @ConfigSection(
            name = "Micro-Assists",
            description = "Opt-in client-thread-safe prayer, gear switching, food/brew eating, prayer restore, anti-venom, Death Charge, and menu swaps",
            position = 0
    )
    String microAssistsSection = "microAssistsSection";

    @ConfigSection(
            name = "Humanization",
            description = "Reaction timing curves, staggered gear switching, and non-repeating click scatter for auto prayer and gear assists",
            position = 1
    )
    String humanizationSection = "humanizationSection";

    @ConfigSection(
            name = "Gear Sets (Budget Void Default)",
            description = "Comma-separated item names or IDs for each Doom combat role",
            position = 2
    )
    String gearSetsSection = "gearSetsSection";

    @ConfigSection(
            name = "Overlays & Safe Tiles",
            description = "Dynamic safe tiles, hazards, Rockblock markers, Halberd 4-tile drag ring, HUD, and widget highlights",
            position = 3
    )
    String overlaysSection = "overlaysSection";

    @ConfigSection(
            name = "Alerts & Audio",
            description = "Screen flash alerts and Rs2SoundAlert volume settings",
            position = 4,
            closedByDefault = true
    )
    String alertsSection = "alertsSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "Delve supply checklist and 1-click Bank & Grand Exchange filter buttons",
            position = 5,
            closedByDefault = true
    )
    String supplyPrepSection = "supplyPrepSection";

    // =========================================================================
    // Section 0: Micro-Assists
    // =========================================================================

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchPrayers",
            description = "Automatically switches Protect from Magic/Missiles/Melee for standard orbs, Rock Throw splits, and melee range",
            position = 0,
            section = microAssistsSection
    )
    default boolean autoSwitchPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically activates your best unlocked Ranged, Melee, or Magic offensive prayer during combat",
            position = 1,
            section = microAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            name = "Offensive Prayer Mode",
            keyName = "offensivePrayerMode",
            description = "Weapon-aware auto-detection or manual offensive prayer style lock",
            position = 2,
            section = microAssistsSection
    )
    default OffensivePrayerMode offensivePrayerMode()
    {
        return OffensivePrayerMode.AUTO;
    }

    @ConfigItem(
            name = "Pause Offensive in Shield Phase",
            keyName = "pauseOffensiveInShieldPhase",
            description = "Turns off offensive prayer during Shield Phase (demonbane attacks have 100% accuracy)",
            position = 3,
            section = microAssistsSection
    )
    default boolean pauseOffensiveInShieldPhase()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers Between Delves",
            keyName = "autoDisablePrayersOnKill",
            description = "Automatically disables active prayers when a delve finishes or you leave the arena",
            position = 4,
            section = microAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Gear Switching",
            keyName = "autoGearSwitch",
            description = "Client-thread-safe CC_OP gear switching for Doom phases and targeted Demonic Larvae",
            position = 5,
            section = microAssistsSection
    )
    default boolean autoGearSwitch()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch for Melee Punish",
            keyName = "autoSwitchMeleePunish",
            description = "Equips Melee Punish gear when Doom charges its beam with Protect from Magic/Missiles active",
            position = 6,
            section = microAssistsSection
    )
    default boolean autoSwitchMeleePunish()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch for Shield Phase",
            keyName = "autoSwitchShieldPhase",
            description = "Equips Shield Demonbane gear when Doom enters Demonic Shield phase (Delve 3+)",
            position = 7,
            section = microAssistsSection
    )
    default boolean autoSwitchShieldPhase()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch for Targeted Larvae",
            keyName = "autoSwitchLarvae",
            description = "Equips the matching Melee/Magic/Ranged demonbane weapon when you attack a Demonic Larva",
            position = 8,
            section = microAssistsSection
    )
    default boolean autoSwitchLarvae()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch for Burrow (Car) Phase",
            keyName = "autoSwitchCarPhase",
            description = "Equips Car Phase spec/blowpipe gear when Doom burrows (Delve 5+)",
            position = 9,
            section = microAssistsSection
    )
    default boolean autoSwitchCarPhase()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Eat Food",
            keyName = "autoEatFood",
            description = "Automatically eats solid food (or Saradomin brew / Karambwan) when HP drops below threshold",
            position = 10,
            section = microAssistsSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 10, max = 99)
    @ConfigItem(
            name = "Auto Eat HP Threshold",
            keyName = "autoEatHpThreshold",
            description = "Hitpoints threshold to trigger standard eating",
            position = 11,
            section = microAssistsSection
    )
    default int autoEatHpThreshold()
    {
        return 55;
    }

    @Range(min = 10, max = 95)
    @ConfigItem(
            name = "Combo Eat HP Threshold",
            keyName = "comboEatHpThreshold",
            description = "Hitpoints threshold to trigger emergency Hard Food + Brew + Karambwan combo eating",
            position = 12,
            section = microAssistsSection
    )
    default int comboEatHpThreshold()
    {
        return 35;
    }

    @ConfigItem(
            name = "Use Saradomin Brews",
            keyName = "useSaradominBrews",
            description = "Includes Saradomin brews in combo healing and solid-food fallback, paired with Super restore recovery",
            position = 13,
            section = microAssistsSection
    )
    default boolean useSaradominBrews()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Restore Prayer",
            keyName = "autoRestorePrayer",
            description = "Automatically sips lowest-dose Prayer/Super restore/Sanfew when Prayer drops or after brew sips",
            position = 14,
            section = microAssistsSection
    )
    default boolean autoRestorePrayer()
    {
        return true;
    }

    @Range(min = 5, max = 95)
    @ConfigItem(
            name = "Auto Restore Prayer Threshold",
            keyName = "autoRestorePrayerThreshold",
            description = "Prayer points threshold to trigger automatic prayer restore",
            position = 15,
            section = microAssistsSection
    )
    default int autoRestorePrayerThreshold()
    {
        return 28;
    }

    @Range(min = 1, max = 4)
    @ConfigItem(
            name = "Brew Sips Before Restore",
            keyName = "autoRestoreBrewSipCount",
            description = "Number of Saradomin brew sips before automatically sipping a Super restore / Sanfew",
            position = 16,
            section = microAssistsSection
    )
    default int autoRestoreBrewSipCount()
    {
        return 3;
    }

    @ConfigItem(
            name = "Auto Drink Anti-Venom",
            keyName = "autoDrinkAntiVenom",
            description = "Automatically drinks Anti-venom+ / Anti-venom / Sanfew when poisoned or envenomed",
            position = 17,
            section = microAssistsSection
    )
    default boolean autoDrinkAntiVenom()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Cast Death Charge",
            keyName = "autoCastDeathCharge",
            description = "Automatically casts Death Charge on cooldown during active delves when on Arceuus (80 Magic)",
            position = 18,
            section = microAssistsSection
    )
    default boolean autoCastDeathCharge()
    {
        return true;
    }

    @ConfigItem(
            name = "Prioritize Larvae Left-Click",
            keyName = "prioritizeLarvaeLeftClick",
            description = "Swaps Attack on Demonic Larvae above other menu entries when hovering overlapping tiles",
            position = 19,
            section = microAssistsSection
    )
    default boolean prioritizeLarvaeLeftClick()
    {
        return true;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here Over Doom",
            keyName = "shiftClickWalkHere",
            description = "Swaps Walk here above Attack when holding Shift over Doom to prevent misclicks while dodging",
            position = 20,
            section = microAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Enable Crystal Halberd Spec",
            keyName = "autoCrystalHalberdSpec",
            description = "Automatically turns Special Attack on whenever a Crystal halberd is equipped during an active Doom fight (>= 30% spec)",
            position = 21,
            section = microAssistsSection
    )
    default boolean autoCrystalHalberdSpec()
    {
        return true;
    }

    // =========================================================================
    // Section 1: Humanization
    // =========================================================================

    @ConfigItem(
            name = "Humanization Profile",
            keyName = "humanizationProfile",
            description = "Controls humanized reaction delays, multi-item gear switch stagger, and non-repeating click scatter inside prayer/inventory widgets. Off restores instant 0 ms clicks.",
            position = 0,
            section = humanizationSection
    )
    default HelperHumanizationProfile humanizationProfile()
    {
        return HelperHumanizationProfile.BALANCED;
    }

    @ConfigItem(
            name = "Humanize Tab Switching & Mouse",
            keyName = "humanizeSwitchTabsAndMouse",
            description = "Also presses F-keys to switch tabs and moves the cursor naturally before clicking. Leave off to avoid interfering with manual dodging while keeping humanized delays and scattered widget clicks.",
            position = 1,
            section = humanizationSection
    )
    default boolean humanizeSwitchTabsAndMouse()
    {
        return false;
    }

    // =========================================================================
    // Section 2: Gear Sets
    // =========================================================================

    @ConfigItem(
            name = "Main Ranged Gear",
            keyName = "mainRangedGear",
            description = "Default ranged setup for standard Doom combat",
            position = 0,
            section = gearSetsSection
    )
    default String mainRangedGear()
    {
        return "Scorching bow";
    }

    @ConfigItem(
            name = "Melee Punish Gear",
            keyName = "meleePunishGear",
            description = "Melee punish weapon(s) to interrupt Doom's Magic/Ranged protected beam charge",
            position = 1,
            section = gearSetsSection
    )
    default String meleePunishGear()
    {
        return "Crystal halberd";
    }

    @ConfigItem(
            name = "Shield Demonbane Gear",
            keyName = "shieldDemonbaneGear",
            description = "Demonbane ranged setup for Doom's Shield Phase (Delve 3+)",
            position = 2,
            section = gearSetsSection
    )
    default String shieldDemonbaneGear()
    {
        return "Scorching bow";
    }

    @ConfigItem(
            name = "Melee Larva Gear",
            keyName = "meleeLarvaGear",
            description = "Demonbane melee weapon for red melee Demonic Larvae",
            position = 3,
            section = gearSetsSection
    )
    default String meleeLarvaGear()
    {
        return "Darklight";
    }

    @ConfigItem(
            name = "Magic Larva Gear",
            keyName = "magicLarvaGear",
            description = "Staff or Eye of Ayak for blue magic Demonic Larvae",
            position = 4,
            section = gearSetsSection
    )
    default String magicLarvaGear()
    {
        return "Slayer's staff";
    }

    @ConfigItem(
            name = "Ranged Larva Gear",
            keyName = "rangedLarvaGear",
            description = "Ranged demonbane weapon for green ranged Demonic Larvae",
            position = 5,
            section = gearSetsSection
    )
    default String rangedLarvaGear()
    {
        return "Scorching bow";
    }

    @ConfigItem(
            name = "Car Phase Gear",
            keyName = "carPhaseGear",
            description = "Blowpipe or spec weapon for Burrow (Car) Phase (Delve 5+)",
            position = 6,
            section = gearSetsSection
    )
    default String carPhaseGear()
    {
        return "Rosewood blowpipe";
    }

    // =========================================================================
    // Section 2: Overlays & Safe Tiles
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Panel",
            keyName = "showHudOverlay",
            description = "Shows delve level, phase, guidance, prayer/gear status, and supply prep checklist",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Helper Queue Box",
            keyName = "prayerHelper",
            description = "Floating prayer box above the chatbox with queued incoming orb icons and tick countdowns",
            position = 1,
            section = overlaysSection
    )
    default boolean prayerHelper()
    {
        return true;
    }

    @Range(min = 1, max = 6)
    @ConfigItem(
            name = "Orb Queue Preview Count",
            keyName = "showOrbQueueCount",
            description = "Maximum number of queued prayer icons shown in the prayer helper strip",
            position = 2,
            section = overlaysSection
    )
    default int showOrbQueueCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Show Dynamic Safe Tiles",
            keyName = "showSafeTiles",
            description = "Highlights recommended safe tiles for rock shadows, acid blood, earthen shield, and boulder cover",
            position = 3,
            section = overlaysSection
    )
    default boolean showSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Hazard Tiles",
            keyName = "showHazardTiles",
            description = "Highlights falling rock shadows, acid blood pools, melee ring, and car trample path",
            position = 4,
            section = overlaysSection
    )
    default boolean showHazardTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Wiki Rockblock Markers",
            keyName = "showRockblockMarkers",
            description = "Displays the OSRS Wiki Rockblock setup tiles (rock, 1, 2, 3, 3t) during deeper delves",
            position = 5,
            section = overlaysSection
    )
    default boolean showRockblockMarkers()
    {
        return true;
    }

    @Range(min = 1, max = 9)
    @ConfigItem(
            name = "Rockblock Min Delve Level",
            keyName = "rockblockMinDelve",
            description = "Minimum delve level to show Wiki Rockblock setup markers (default 6)",
            position = 6,
            section = overlaysSection
    )
    default int rockblockMinDelve()
    {
        return 6;
    }

    @ConfigItem(
            name = "Show Halberd Safe Drag Ring",
            keyName = "showHalberdDragRadius",
            description = "Outlines the 4-tile halberd attack perimeter around Doom (changes color in Shield phase)",
            position = 7,
            section = overlaysSection
    )
    default boolean showHalberdDragRadius()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Demonic Larvae",
            keyName = "highlightLarvae",
            description = "Color-codes Demonic Larvae and Giant Larvae (4x4 AoE) by combat style",
            position = 8,
            section = overlaysSection
    )
    default boolean highlightLarvae()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Volatile Earth & Shield",
            keyName = "highlightVolatileEarthAndShield",
            description = "Highlights Volatile Earth targets with shockwave countdown and the 3x3 Earthen Shield safe zone",
            position = 9,
            section = overlaysSection
    )
    default boolean highlightVolatileEarthAndShield()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Prayer/Gear/Spell Widgets",
            keyName = "highlightWidgetIndicators",
            description = "Outlines required Prayer tab icon, inventory gear switches, and Death Charge when tabs are open",
            position = 10,
            section = overlaysSection
    )
    default boolean highlightWidgetIndicators()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Manual Weapons by Style",
            keyName = "highlightManualWeaponStyles",
            description = "When Auto Gear Switching is off, highlights inventory weapons by attack style (Range = green, Magic = blue, Melee = dark red, Melee Spec = light red)",
            position = 11,
            section = overlaysSection
    )
    default boolean highlightManualWeaponStyles()
    {
        return true;
    }

    @ConfigItem(
            name = "Ranged Weapon Color",
            keyName = "rangedWeaponHighlightColor",
            description = "Highlight color for Ranged weapons in inventory when Auto Gear Switching is off",
            position = 12,
            section = overlaysSection
    )
    default Color rangedWeaponHighlightColor()
    {
        return new Color(45, 225, 95);
    }

    @ConfigItem(
            name = "Magic Weapon Color",
            keyName = "magicWeaponHighlightColor",
            description = "Highlight color for Magic weapons in inventory when Auto Gear Switching is off",
            position = 13,
            section = overlaysSection
    )
    default Color magicWeaponHighlightColor()
    {
        return new Color(65, 170, 255);
    }

    @ConfigItem(
            name = "Melee Weapon Color",
            keyName = "meleeWeaponHighlightColor",
            description = "Highlight color for normal Melee weapons in inventory when Auto Gear Switching is off",
            position = 14,
            section = overlaysSection
    )
    default Color meleeWeaponHighlightColor()
    {
        return new Color(165, 15, 20);
    }

    @ConfigItem(
            name = "Melee Spec Weapon Color",
            keyName = "meleeSpecWeaponHighlightColor",
            description = "Highlight color for Crystal halberd / Melee Spec weapons in inventory when Auto Gear Switching is off",
            position = 15,
            section = overlaysSection
    )
    default Color meleeSpecWeaponHighlightColor()
    {
        return new Color(255, 120, 120);
    }

    // =========================================================================
    // Section 3: Alerts & Audio
    // =========================================================================

    @ConfigItem(
            name = "Enable Screen Flash Alerts",
            keyName = "enableScreenFlash",
            description = "Shows pulsing screen border alerts for Melee Punish, imminent Shockwave, or critical HP/Prayer",
            position = 0,
            section = alertsSection
    )
    default boolean enableScreenFlash()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable Sound Alerts",
            keyName = "enableSoundAlerts",
            description = "Plays Rs2SoundAlert cues on Melee Punish, Shockwave prep, and low Prayer",
            position = 1,
            section = alertsSection
    )
    default boolean enableSoundAlerts()
    {
        return true;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            name = "Alert Sound Volume",
            keyName = "soundVolume",
            description = "Volume percentage for Rs2SoundAlert audio cues",
            position = 2,
            section = alertsSection
    )
    default int soundVolume()
    {
        return 70;
    }

    @Range(min = 0, max = 95)
    @ConfigItem(
            name = "Low Prayer Alert Threshold",
            keyName = "lowPrayerAlertThreshold",
            description = "Triggers low-prayer flash/audio alert when Prayer drops below this value (0 disables)",
            position = 3,
            section = alertsSection
    )
    default int lowPrayerAlertThreshold()
    {
        return 20;
    }

    // =========================================================================
    // Section 4: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            name = "Enable 1-Click Bank Filter",
            keyName = "enableBankFilter",
            description = "Adds a Doom Supplies filter button to the Bank header",
            position = 0,
            section = supplyPrepSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable 1-Click GE Filter",
            keyName = "enableGeFilter",
            description = "Adds a Doom Supplies filter button to the Grand Exchange search bar",
            position = 1,
            section = supplyPrepSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @ConfigItem(
            name = "GE Supply Trip Batch Count",
            keyName = "tripBatchCount",
            description = "Number of delve trips to scale GE consumable buy checks",
            position = 2,
            section = supplyPrepSection
    )
    default int tripBatchCount()
    {
        return 1;
    }

    @ConfigItem(
            name = "Travel Teleport",
            keyName = "travelMethod",
            description = "Teleport item for reaching Ruins of Mokhaiotl",
            position = 3,
            section = supplyPrepSection
    )
    default TravelMethod travelMethod()
    {
        return TravelMethod.MOKHAIOTL_WAYSTONE;
    }

    @ConfigItem(
            name = "Solid Food Type",
            keyName = "foodType",
            description = "Primary solid food tracked for supply prep and auto-eat preference",
            position = 4,
            section = supplyPrepSection
    )
    default FoodType foodType()
    {
        return FoodType.ANGLERFISH;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            name = "Solid Food Count",
            keyName = "foodCount",
            description = "Target solid food quantity per trip",
            position = 5,
            section = supplyPrepSection
    )
    default int foodCount()
    {
        return 4;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Saradomin Brew(4) Count",
            keyName = "saradominBrewCount",
            description = "Target Saradomin brew(4) count per trip",
            position = 6,
            section = supplyPrepSection
    )
    default int saradominBrewCount()
    {
        return 6;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Super Restore(4) Count",
            keyName = "superRestoreCount",
            description = "Target Super restore(4) count per trip",
            position = 7,
            section = supplyPrepSection
    )
    default int superRestoreCount()
    {
        return 5;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            name = "Ranging Potion(4) Count",
            keyName = "rangingPotionCount",
            description = "Target Ranging potion(4) count per trip (for post-brew re-boosting)",
            position = 8,
            section = supplyPrepSection
    )
    default int rangingPotionCount()
    {
        return 2;
    }

    @ConfigItem(
            name = "Include Divine Ranging Potion",
            keyName = "includeDivineRanging",
            description = "Include 1 Divine ranging potion(4) in the trip checklist",
            position = 9,
            section = supplyPrepSection
    )
    default boolean includeDivineRanging()
    {
        return true;
    }

    @ConfigItem(
            name = "Include Anti-Venom+",
            keyName = "includeAntiVenom",
            description = "Include 1 Extended anti-venom+(4) / Anti-venom+(4) in the trip checklist",
            position = 10,
            section = supplyPrepSection
    )
    default boolean includeAntiVenom()
    {
        return true;
    }

    @ConfigItem(
            name = "Include House Tablet",
            keyName = "includeHouseTab",
            description = "Include Teleport to house tablet in the trip checklist",
            position = 11,
            section = supplyPrepSection
    )
    default boolean includeHouseTab()
    {
        return true;
    }

    @ConfigItem(
            name = "Include Death Charge Runes",
            keyName = "includeDeathChargeRunes",
            description = "Include Book of the Dead, Rune pouch, and Death/Blood/Soul/Fire runes in the trip checklist",
            position = 12,
            section = supplyPrepSection
    )
    default boolean includeDeathChargeRunes()
    {
        return true;
    }

    // =========================================================================
    // Config Enums
    // =========================================================================

    @Getter
    @RequiredArgsConstructor
    enum OffensivePrayerMode
    {
        AUTO("Auto (Weapon)"),
        RANGED("Ranged"),
        MELEE("Melee"),
        MAGIC("Magic");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum TravelMethod
    {
        MOKHAIOTL_WAYSTONE(
                "Mokhaiotl waystone",
                ItemID.DOM_TELEPORT_ITEM,
                new int[]{ItemID.DOM_TELEPORT_ITEM},
                true,
                true
        ),
        PENDANT_OF_ATES(
                "Pendant of Ates",
                ItemID.PENDANT_OF_ATES,
                new int[]{ItemID.PENDANT_OF_ATES},
                true,
                false
        ),
        NONE("None", -1, new int[0], false, false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;
        private final boolean scalesWithBatch;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum FoodType
    {
        ANGLERFISH("Anglerfish", ItemID.ANGLERFISH),
        MANTA_RAY("Manta ray", ItemID.MANTARAY),
        SHARK("Shark", ItemID.SHARK),
        DARK_CRAB("Dark crab", ItemID.DARK_CRAB),
        MOONLIGHT_ANTELOPE("Cooked moonlight antelope", ItemID.ANTELOPEMOON_COOKED),
        KARAMBWAN("Cooked karambwan", ItemID.TBWT_COOKED_KARAMBWAN);

        private final String displayName;
        private final int itemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
