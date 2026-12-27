package net.runelite.client.plugins.microbot.maggotking;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;

@ConfigGroup(MaggotKingConfig.GROUP)
public interface MaggotKingConfig extends Config
{
    String GROUP = "maggotKingHelper";

    @ConfigSection(
            name = "1. Scout, Bank Chest & Prep",
            description = "Pre-fight Aranei scout rescue, Sangvesti bank chest construction, supply filters, and corpse loot preference",
            position = 0
    )
    String prepSection = "prepSection";

    @ConfigSection(
            name = "2. Combat Setup & Gear Sets",
            description = "Default Hybrid Heavy Ranged, Crush Melee, and Larvae Bow gear sets and boss supplies",
            position = 1
    )
    String combatSetupSection = "combatSetupSection";

    @ConfigSection(
            name = "3. Micro-Assists & Humanization",
            description = "Opt-in humanized silent micro-assists for prayers, gear switching, spec orb, thralls, and Shift-Walk swap",
            position = 2
    )
    String microAssistsSection = "microAssistsSection";

    @ConfigSection(
            name = "4. Auto-Consumables",
            description = "Client-thread-safe auto-eating, brew-restore pairing, prayer restore, Dull ancient medal, and anti-venom",
            position = 3,
            closedByDefault = true
    )
    String consumablesSection = "consumablesSection";

    @ConfigSection(
            name = "5. Overlays & Alerts",
            description = "HUD, 3D scene highlights, floating prayer box, widget highlights, flash alerts, and sound",
            position = 4,
            closedByDefault = true
    )
    String overlaysSection = "overlaysSection";

    // =========================================================================
    // Section 1: Scout, Bank Chest & Prep
    // =========================================================================

    @ConfigItem(
            name = "Supply Prep Mode",
            keyName = "supplyPrepMode",
            description = "Auto switches from Bank Chest build materials to boss supplies after the chest is built",
            position = 0,
            section = prepSection
    )
    default SupplyPrepMode supplyPrepMode()
    {
        return SupplyPrepMode.AUTO;
    }

    @ConfigItem(
            name = "Include 73-Agil Pillar Rubble Step",
            keyName = "includePillarShortcutStep",
            description = "Includes a pickaxe in prep supplies and guides clearing the rubble south of the 73 Agility Pillar shortcut",
            position = 1,
            section = prepSection
    )
    default boolean includePillarShortcutStep()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click Maggot King Supplies filter button to the Bank header",
            position = 2,
            section = prepSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable GE Filter Button",
            keyName = "enableGeFilter",
            description = "Adds a 1-click Maggot King Supplies filter button to the Grand Exchange search bar",
            position = 3,
            section = prepSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @Range(min = 1, max = 50)
    @ConfigItem(
            name = "GE Batch Trips",
            keyName = "batchTrips",
            description = "Multiplies consumable boss supply quantities for Grand Exchange shopping",
            position = 4,
            section = prepSection
    )
    default int batchTrips()
    {
        return 5;
    }

    @ConfigItem(
            name = "Corpse Loot Preference",
            keyName = "corpseLootPreference",
            description = "Highlights Open-stomach (standard loot) or Take-eggs (pet hunt) on the Maggot King corpse",
            position = 5,
            section = prepSection
    )
    default CorpseLootPreference corpseLootPreference()
    {
        return CorpseLootPreference.OPEN_STOMACH;
    }

    @ConfigItem(
            name = "Left-Click Corpse Swap",
            keyName = "leftClickCorpseSwap",
            description = "Promotes your preferred corpse loot option to left-click on the defeated Maggot King",
            position = 6,
            section = prepSection
    )
    default boolean leftClickCorpseSwap()
    {
        return false;
    }

    @ConfigItem(
            name = "Left-Click Scout Travel Swap",
            keyName = "leftClickScoutTravelSwap",
            description = "Promotes Follow on West Aranei scout and Sangvesti on East Aranei scout to left-click",
            position = 7,
            section = prepSection
    )
    default boolean leftClickScoutTravelSwap()
    {
        return false;
    }

    // =========================================================================
    // Section 2: Combat Setup & Gear Sets
    // =========================================================================

    @ConfigItem(
            name = "Distance Style",
            keyName = "distanceStyle",
            description = "Primary distance attack style used outside melee slam stance",
            position = 0,
            section = combatSetupSection
    )
    default DistanceStyle distanceStyle()
    {
        return DistanceStyle.HEAVY_RANGED;
    }

    @ConfigItem(
            name = "Distance Gear (Heavy Ranged / Magic)",
            keyName = "distanceGearNames",
            description = "Comma-separated item names or IDs to equip for distanced phases",
            position = 1,
            section = combatSetupSection
    )
    default String distanceGearNames()
    {
        return "Dragon crossbow, Twisted buckler, Void ranger helm, Elite void top, Elite void robe, Void knight gloves, Ava's assembler, Necklace of anguish";
    }

    @ConfigItem(
            name = "Melee Crush Gear",
            keyName = "meleeCrushGearNames",
            description = "Comma-separated item names or IDs to equip when Maggot King walks up for Melee slams",
            position = 2,
            section = combatSetupSection
    )
    default String meleeCrushGearNames()
    {
        return "Ursine chainmace, Avernic defender, Serpentine helm, Eclipse moon chestplate, Eclipse moon tassets, Ferocious gloves, Fire cape, Amulet of fury";
    }

    @ConfigItem(
            name = "Melee Punish Gear",
            keyName = "meleePunishGearNames",
            description = "Comma-separated slow Crush punish weapons swapped on the head-extend punish window",
            position = 3,
            section = combatSetupSection
    )
    default String meleePunishGearNames()
    {
        return "Zombie axe";
    }

    @ConfigItem(
            name = "Larvae Bow Gear",
            keyName = "larvaeBowGearNames",
            description = "Comma-separated standard bows to 1-hit airborne Ur-maggot larvae with zero attack delay",
            position = 4,
            section = combatSetupSection
    )
    default String larvaeBowGearNames()
    {
        return "Bow of faerdhinen";
    }

    @ConfigItem(
            name = "Spec Weapons",
            keyName = "specWeaponNames",
            description = "Comma-separated special attack weapons for Auto Spec Orb and light-red manual highlights",
            position = 5,
            section = combatSetupSection
    )
    default String specWeaponNames()
    {
        return "Zaryte crossbow, Crimson kisten, Elder maul, Burning claws, Dragon claws, Crystal halberd, Voidwaker, Saradomin godsword";
    }

    @ConfigItem(
            name = "Ranged Potion",
            keyName = "rangedPotionType",
            description = "Ranged boost potion for boss prep filters",
            position = 6,
            section = combatSetupSection
    )
    default RangedPotionType rangedPotionType()
    {
        return RangedPotionType.DIVINE_BASTION;
    }

    @ConfigItem(
            name = "Melee Potion",
            keyName = "meleePotionType",
            description = "Melee boost potion for boss prep filters",
            position = 7,
            section = combatSetupSection
    )
    default MeleePotionType meleePotionType()
    {
        return MeleePotionType.DIVINE_SUPER_COMBAT;
    }

    @ConfigItem(
            name = "Restore / Prayer Potion",
            keyName = "restorePotionType",
            description = "Prayer/restore potion for boss prep filters",
            position = 8,
            section = combatSetupSection
    )
    default RestorePotionType restorePotionType()
    {
        return RestorePotionType.SANFEW_SERUM;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Restore Count",
            keyName = "restoreCount",
            description = "Number of restore or prayer potions per trip",
            position = 9,
            section = combatSetupSection
    )
    default int restoreCount()
    {
        return 4;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            name = "Saradomin Brew Count",
            keyName = "brewCount",
            description = "Number of Saradomin brews per trip",
            position = 10,
            section = combatSetupSection
    )
    default int brewCount()
    {
        return 2;
    }

    @ConfigItem(
            name = "Food Type",
            keyName = "foodType",
            description = "Primary solid food for Sanguidae rescue and Maggot King trips",
            position = 11,
            section = combatSetupSection
    )
    default FoodType foodType()
    {
        return FoodType.ANGLERFISH;
    }

    @Range(min = 0, max = 24)
    @ConfigItem(
            name = "Food Count",
            keyName = "foodCount",
            description = "Number of solid food items per boss trip",
            position = 12,
            section = combatSetupSection
    )
    default int foodCount()
    {
        return 10;
    }

    @ConfigItem(
            name = "Bring Serpentine Helm",
            keyName = "bringSerpentineHelm",
            description = "Includes a charged Serpentine helm in boss prep for Poisonous bile immunity",
            position = 13,
            section = combatSetupSection
    )
    default boolean bringSerpentineHelm()
    {
        return true;
    }

    @ConfigItem(
            name = "Bring Inoculation Bracelet",
            keyName = "bringInoculationBracelet",
            description = "Includes an Inoculation bracelet in boss prep to negate Sticky bile disease damage",
            position = 14,
            section = combatSetupSection
    )
    default boolean bringInoculationBracelet()
    {
        return true;
    }

    @ConfigItem(
            name = "Bring Surge Potion",
            keyName = "bringSurgePotion",
            description = "Includes a Surge potion in boss prep filters",
            position = 15,
            section = combatSetupSection
    )
    default boolean bringSurgePotion()
    {
        return false;
    }

    @ConfigItem(
            name = "Bring Thrall Supplies",
            keyName = "bringThralls",
            description = "Includes Book of the dead and Arceuus thrall runes (via Rune Pouch check) in boss prep",
            position = 16,
            section = combatSetupSection
    )
    default boolean bringThralls()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Teleport",
            keyName = "emergencyTeleport",
            description = "Emergency escape teleport included in boss prep filters",
            position = 17,
            section = combatSetupSection
    )
    default EmergencyTeleportType emergencyTeleport()
    {
        return EmergencyTeleportType.HOUSE_TAB;
    }

    // =========================================================================
    // Section 3: Micro-Assists & Humanization
    // =========================================================================

    @ConfigItem(
            name = "Humanization Profile",
            keyName = "humanizationProfile",
            description = "Controls reaction delay curves and non-repeating widget click scatter without moving the real cursor",
            position = 0,
            section = microAssistsSection
    )
    default HelperHumanizationProfile humanizationProfile()
    {
        return HelperHumanizationProfile.BALANCED;
    }

    @ConfigItem(
            name = "Stagger Gear Switches",
            keyName = "staggerGearSwitches",
            description = "Adds humanized per-item stagger delays when auto-equipping multi-piece gear switches",
            position = 1,
            section = microAssistsSection
    )
    default boolean staggerGearSwitches()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchOverheadPrayers",
            description = "Automatically switches Protect from Missiles, Magic, and Melee against Maggot King",
            position = 2,
            section = microAssistsSection
    )
    default boolean autoSwitchOverheadPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Pray-OFF on Screech",
            keyName = "autoPrayOffOnScreech",
            description = "Immediately turns overhead prayers off during Screech (including <= 20% HP Melee Only phase) to avoid 15-25 damage ticks and prayer drain",
            position = 3,
            section = microAssistsSection
    )
    default boolean autoPrayOffOnScreech()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers on Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Turns off active prayers when Maggot King dies or when leaving the lair",
            position = 4,
            section = microAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Prayer",
            keyName = "autoOffensivePrayer",
            description = "Activates your best unlocked Ranged, Melee, or Magic offensive prayer during combat",
            position = 5,
            section = microAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            name = "Offensive Prayer Mode",
            keyName = "offensivePrayerMode",
            description = "Weapon-aware auto-detection or fixed offensive prayer style",
            position = 6,
            section = microAssistsSection
    )
    default OffensivePrayerMode offensivePrayerMode()
    {
        return OffensivePrayerMode.AUTO;
    }

    @ConfigItem(
            name = "Auto Gear Switch",
            keyName = "autoGearSwitch",
            description = "Automatically switches Distance, Crush Melee, Punish, and Larvae Bow gear via CC_OP",
            position = 7,
            section = microAssistsSection
    )
    default boolean autoGearSwitch()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Punish Weapon Swap",
            keyName = "autoPunishWeaponSwap",
            description = "Automatically swaps to Melee Punish Gear (e.g., Zombie axe) on the head-extend punish window",
            position = 8,
            section = microAssistsSection
    )
    default boolean autoPunishWeaponSwap()
    {
        return true;
    }

    @ConfigItem(
            name = "Manual Weapon Style Highlights",
            keyName = "manualWeaponStyleHighlights",
            description = "Colors inventory weapons by style when Auto Gear Switch is turned off",
            position = 9,
            section = microAssistsSection
    )
    default boolean manualWeaponStyleHighlights()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Special Attack Orb",
            keyName = "autoSpecialAttackOrb",
            description = "Activates the Special Attack orb automatically when equipping a spec weapon with enough energy",
            position = 10,
            section = microAssistsSection
    )
    default boolean autoSpecialAttackOrb()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Cast Arceuus Thralls",
            keyName = "autoCastThralls",
            description = "Resummons the highest unlocked Arceuus thrall when Book of the dead and runes are available",
            position = 11,
            section = microAssistsSection
    )
    default boolean autoCastThralls()
    {
        return true;
    }

    @ConfigItem(
            name = "Preferred Thrall",
            keyName = "preferredThrall",
            description = "Preferred thrall type when auto-casting resurrection spells",
            position = 12,
            section = microAssistsSection
    )
    default ThrallType preferredThrall()
    {
        return ThrallType.GHOST;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here",
            keyName = "shiftClickWalkHere",
            description = "Swaps Maggot King, larvae, and head clickboxes to Walk Here while holding Shift or Ctrl",
            position = 13,
            section = microAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            name = "Left-Click Prioritize Larvae",
            keyName = "leftClickPrioritizeLarvae",
            description = "Promotes Attack Ur-maggot larvae above Attack Maggot King so overlapping larvae can be left-clicked without right-clicking",
            position = 14,
            section = microAssistsSection
    )
    default boolean leftClickPrioritizeLarvae()
    {
        return true;
    }

    // =========================================================================
    // Section 4: Auto-Consumables
    // =========================================================================

    @ConfigItem(
            name = "Auto-Eat Food",
            keyName = "autoEatFood",
            description = "Automatically eats solid food (including Stymphike tartare drops) below the HP threshold",
            position = 0,
            section = consumablesSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 10, max = 95)
    @ConfigItem(
            name = "Eat At HP %",
            keyName = "eatAtHpPercent",
            description = "HP percentage threshold to eat food or brew",
            position = 1,
            section = consumablesSection
    )
    default int eatAtHpPercent()
    {
        return 60;
    }

    @Range(min = 5, max = 85)
    @ConfigItem(
            name = "Combo-Eat At HP %",
            keyName = "comboEatAtHpPercent",
            description = "Critical HP percentage threshold for Hard Food + Brew + Karambwan combo eating",
            position = 2,
            section = consumablesSection
    )
    default int comboEatAtHpPercent()
    {
        return 35;
    }

    @ConfigItem(
            name = "Use Saradomin Brews",
            keyName = "useSaradominBrews",
            description = "Allows auto-drinking Saradomin brews to heal",
            position = 3,
            section = consumablesSection
    )
    default boolean useSaradominBrews()
    {
        return true;
    }

    @ConfigItem(
            name = "Prefer Brews First",
            keyName = "preferBrewsFirst",
            description = "Drinks Saradomin brew before eating solid food at normal HP thresholds",
            position = 4,
            section = consumablesSection
    )
    default boolean preferBrewsFirst()
    {
        return false;
    }

    @ConfigItem(
            name = "Auto Brew-Restore Pairing",
            keyName = "autoBrewRestorePairing",
            description = "Automatically sips Super restore or Sanfew serum after brewing",
            position = 5,
            section = consumablesSection
    )
    default boolean autoBrewRestorePairing()
    {
        return true;
    }

    @Range(min = 1, max = 6)
    @ConfigItem(
            name = "Brew Sips Per Restore",
            keyName = "brewSipsPerRestore",
            description = "Maximum brew sips before pairing a stat restore dose",
            position = 6,
            section = consumablesSection
    )
    default int brewSipsPerRestore()
    {
        return 3;
    }

    @ConfigItem(
            name = "Auto-Restore Prayer",
            keyName = "autoRestorePrayer",
            description = "Automatically restores Prayer points when below the threshold",
            position = 7,
            section = consumablesSection
    )
    default boolean autoRestorePrayer()
    {
        return true;
    }

    @Range(min = 5, max = 90)
    @ConfigItem(
            name = "Prayer Restore Threshold",
            keyName = "prayerRestoreThreshold",
            description = "Flat Prayer point threshold to restore prayer",
            position = 8,
            section = consumablesSection
    )
    default int prayerRestoreThreshold()
    {
        return 30;
    }

    @ConfigItem(
            name = "Auto-Use Dull Ancient Medal",
            keyName = "autoUseDullAncientMedal",
            description = "Activates Dull ancient medal drops before sipping prayer potions when the regen timer is idle",
            position = 9,
            section = consumablesSection
    )
    default boolean autoUseDullAncientMedal()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Drink Anti-Venom",
            keyName = "autoDrinkAntiVenom",
            description = "Automatically cures poison/venom and proactively maintains Anti-venom+ immunity when poisonVarp >= -38 and HP is above combo-eat threshold",
            position = 10,
            section = consumablesSection
    )
    default boolean autoDrinkAntiVenom()
    {
        return true;
    }

    // =========================================================================
    // Section 5: Overlays & Alerts
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Overlay",
            keyName = "showHudOverlay",
            description = "Displays the step guide, unlock checklist, supply prep status, and boss state panel",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Scene Overlay",
            keyName = "showSceneOverlay",
            description = "Highlights NPCs, shortcuts, bank chest space, bile, carrion splatter, melee slams, and safe tiles",
            position = 1,
            section = overlaysSection
    )
    default boolean showSceneOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Prayer Helper Box",
            keyName = "showPrayerHelperOverlay",
            description = "Displays the floating overhead prayer box above the chatbox",
            position = 2,
            section = overlaysSection
    )
    default boolean showPrayerHelperOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Widget Overlay",
            keyName = "showWidgetOverlay",
            description = "Highlights Prayer tab icons, inventory weapon switches, Drakan's medallion, and Vampyrium drops",
            position = 3,
            section = overlaysSection
    )
    default boolean showWidgetOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Screen Flash Alerts",
            keyName = "showFlashOverlay",
            description = "Pulses the screen on Screech Pray-OFF, airborne larvae, and standing in carrion or slam danger",
            position = 4,
            section = overlaysSection
    )
    default boolean showFlashOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable Sound Alerts",
            keyName = "enableSoundAlerts",
            description = "Plays Rs2SoundAlert audio cues for Screech Pray-OFF and airborne larvae bursts",
            position = 5,
            section = overlaysSection
    )
    default boolean enableSoundAlerts()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Debug Telemetry",
            keyName = "showDebugTelemetry",
            description = "Logs first-seen unrecognized projectile and animation IDs once to help verify live mechanics",
            position = 6,
            section = overlaysSection
    )
    default boolean showDebugTelemetry()
    {
        return false;
    }

    @ConfigItem(
            name = "Show Bile Grouping Tile",
            keyName = "showBileGroupingTile",
            description = "Draws one recommended walk tile during distanced Ranged/Magic spits to avoid the 3-tile splash and group bile pools neatly along the back edge",
            position = 7,
            section = overlaysSection
    )
    default boolean showBileGroupingTile()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Safe Tile Guide Line",
            keyName = "showSafeTileGuideLine",
            description = "Draws a directional guide line from your tile to the single recommended safe or bile-grouping tile",
            position = 8,
            section = overlaysSection
    )
    default boolean showSafeTileGuideLine()
    {
        return true;
    }

    @Range(min = 0, max = 400)
    @ConfigItem(
            name = "Prayer Box Vertical Offset",
            keyName = "prayerHelperVerticalOffset",
            description = "Lifts the floating prayer box upward in pixels when docked above a collapsed chatbox (ignored if Alt-dragged or snapped to another corner)",
            position = 9,
            section = overlaysSection
    )
    default int prayerHelperVerticalOffset()
    {
        return 0;
    }

    // =========================================================================
    // Enums
    // =========================================================================

    @Getter
    @RequiredArgsConstructor
    enum SupplyPrepMode
    {
        AUTO("Auto (Chest then Boss)"),
        SCOUT_AND_BANK_CHEST("Scout & Bank Chest"),
        BOSS_SUPPLIES("Boss Supplies");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum CorpseLootPreference
    {
        OPEN_STOMACH("Open-stomach", "Standard Loot"),
        TAKE_EGGS("Take-eggs", "Pet Hunt");

        private final String menuOption;
        private final String displayName;

        @Override
        public String toString()
        {
            return menuOption + " (" + displayName + ")";
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum DistanceStyle
    {
        HEAVY_RANGED("Heavy Ranged"),
        FIRE_MAGIC("Fire Magic");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum OffensivePrayerMode
    {
        AUTO("Auto (Weapon-Aware)"),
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
    enum ThrallType
    {
        GHOST("Ghost"),
        SKELETON("Skeleton"),
        ZOMBIE("Zombie");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum RangedPotionType
    {
        DIVINE_BASTION("Divine bastion potion", MaggotKingIds.DIVINE_BASTION_IDS[0], MaggotKingIds.DIVINE_BASTION_IDS),
        BASTION("Bastion potion", MaggotKingIds.BASTION_IDS[0], MaggotKingIds.BASTION_IDS),
        DIVINE_RANGING("Divine ranging potion", MaggotKingIds.DIVINE_RANGING_IDS[0], MaggotKingIds.DIVINE_RANGING_IDS),
        RANGING("Ranging potion", MaggotKingIds.RANGING_IDS[0], MaggotKingIds.RANGING_IDS),
        NONE("None", -1, new int[0]);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum MeleePotionType
    {
        DIVINE_SUPER_COMBAT("Divine super combat", MaggotKingIds.DIVINE_SUPER_COMBAT_IDS[0], MaggotKingIds.DIVINE_SUPER_COMBAT_IDS),
        SUPER_COMBAT("Super combat potion", MaggotKingIds.SUPER_COMBAT_IDS[0], MaggotKingIds.SUPER_COMBAT_IDS),
        NONE("None", -1, new int[0]);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum RestorePotionType
    {
        SANFEW_SERUM("Sanfew serum", MaggotKingIds.SANFEW_IDS[0], MaggotKingIds.SANFEW_IDS),
        SUPER_RESTORE("Super restore", MaggotKingIds.SUPER_RESTORE_IDS[0], MaggotKingIds.SUPER_RESTORE_IDS),
        PRAYER_POTION("Prayer potion", MaggotKingIds.PRAYER_POTION_IDS[0], MaggotKingIds.PRAYER_POTION_IDS);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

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
        KARAMBWAN("Cooked karambwan", ItemID.TBWT_COOKED_KARAMBWAN);

        private final String displayName;
        private final int primaryItemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum EmergencyTeleportType
    {
        HOUSE_TAB("Teleport to house", ItemID.POH_TABLET_TELEPORTTOHOUSE, true),
        ROYAL_SEED_POD("Royal seed pod", ItemID.MM2_ROYAL_SEED_POD, false),
        NONE("None", -1, false);

        private final String displayName;
        private final int primaryItemId;
        private final boolean tradeable;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
