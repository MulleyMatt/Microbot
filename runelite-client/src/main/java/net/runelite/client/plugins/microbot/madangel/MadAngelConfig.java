package net.runelite.client.plugins.microbot.madangel;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;

@ConfigGroup(MadAngelConfig.GROUP)
public interface MadAngelConfig extends Config
{
    String GROUP = "madAngelHelper";

    @ConfigSection(
            name = "1. Travel, Bank Chest & Prep",
            description = "Wyrmscraig travel, 54-Agil cliff shortcut, Auchrie bank chest materials, and Bank/GE supply filters",
            position = 0
    )
    String prepSection = "prepSection";

    @ConfigSection(
            name = "2. Combat Setup & Gear Sets",
            description = "Main weapon, spec weapon, fast Sweep weapon, and spec energy defaults",
            position = 1
    )
    String combatSetupSection = "combatSetupSection";

    @ConfigSection(
            name = "3. Micro-Assists & Humanization",
            description = "Opt-in humanized silent micro-assists for prayers, Smite parry, gear/spec switching, thralls, Death Charge, and menu swaps",
            position = 2
    )
    String microAssistsSection = "microAssistsSection";

    @ConfigSection(
            name = "4. Auto-Consumables",
            description = "Client-thread-safe auto-eating, karambwan combo eat, brew-restore pairing, and prayer restoration",
            position = 3,
            closedByDefault = true
    )
    String consumablesSection = "consumablesSection";

    @ConfigSection(
            name = "5. Overlays, Calibration & Alerts",
            description = "HUD, CA trackers, scene markers, live calibration knobs, prayer box, widget highlights, flash alerts, and sound",
            position = 4,
            closedByDefault = true
    )
    String overlaysSection = "overlaysSection";

    // =========================================================================
    // Section 1: Travel, Bank Chest & Prep
    // =========================================================================

    @ConfigItem(
            name = "Supply Prep Mode",
            keyName = "supplyPrepMode",
            description = "Auto switches to Auchrie Bank Chest materials when you own a Sunstone crystal and have not built the chest",
            position = 0,
            section = prepSection
    )
    default SupplyPrepMode supplyPrepMode()
    {
        return SupplyPrepMode.AUTO;
    }

    @ConfigItem(
            name = "Include 54-Agil Cliff Shortcut",
            keyName = "includeCliffShortcutStep",
            description = "Adds a pickaxe to Stage 1 prep and guides mining the cliff rocks SE of Ardeaglais",
            position = 1,
            section = prepSection
    )
    default boolean includeCliffShortcutStep()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click Mad Angel Supplies filter button to the Bank header",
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
            description = "Adds a 1-click Mad Angel Supplies filter button to the Grand Exchange search bar",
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
            description = "Multiplies consumable boss supplies for Grand Exchange shopping",
            position = 4,
            section = prepSection
    )
    default int batchTrips()
    {
        return 5;
    }

    @ConfigItem(
            name = "Travel Teleport",
            keyName = "travelTeleport",
            description = "Preferred Wyrmscraig travel item for supply prep filters",
            position = 5,
            section = prepSection
    )
    default TravelTeleportType travelTeleport()
    {
        return TravelTeleportType.ARDEAGLAIS_SCROLL;
    }

    @ConfigItem(
            name = "Emergency Teleport",
            keyName = "emergencyTeleport",
            description = "Preferred escape teleport for supply prep filters",
            position = 6,
            section = prepSection
    )
    default EmergencyTeleportType emergencyTeleport()
    {
        return EmergencyTeleportType.POH_TAB;
    }

    @ConfigItem(
            name = "Combat Boost Potion",
            keyName = "combatPotionType",
            description = "Melee boost potion included in supply prep filters",
            position = 7,
            section = prepSection
    )
    default CombatPotionType combatPotionType()
    {
        return CombatPotionType.DIVINE_SUPER_COMBAT;
    }

    @ConfigItem(
            name = "Restore Potion",
            keyName = "restorePotionType",
            description = "Prayer or Super restore potion included in supply prep filters",
            position = 8,
            section = prepSection
    )
    default RestorePotionType restorePotionType()
    {
        return RestorePotionType.PRAYER_POTION;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            name = "Restore Count",
            keyName = "restoreCount",
            description = "Number of Prayer/Super restore potions per trip",
            position = 9,
            section = prepSection
    )
    default int restoreCount()
    {
        return 4;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Saradomin Brew Count",
            keyName = "brewCount",
            description = "Number of Saradomin brews per trip (recommended for 15-kill This Is Madness CA)",
            position = 10,
            section = prepSection
    )
    default int brewCount()
    {
        return 0;
    }

    @ConfigItem(
            name = "Primary Food",
            keyName = "foodType",
            description = "Primary solid food included in supply prep filters",
            position = 11,
            section = prepSection
    )
    default FoodType foodType()
    {
        return FoodType.SHARK;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            name = "Food Count",
            keyName = "foodCount",
            description = "Number of primary food items per trip",
            position = 12,
            section = prepSection
    )
    default int foodCount()
    {
        return 8;
    }

    @Range(min = 0, max = 12)
    @ConfigItem(
            name = "Karambwan Count",
            keyName = "karambwanCount",
            description = "Number of cooked karambwans per trip for combo eating",
            position = 13,
            section = prepSection
    )
    default int karambwanCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Bring Thralls",
            keyName = "bringThralls",
            description = "Includes Book of the dead and thrall runes in supply prep filters",
            position = 14,
            section = prepSection
    )
    default boolean bringThralls()
    {
        return true;
    }

    @ConfigItem(
            name = "Bring Death Charge",
            keyName = "bringDeathCharge",
            description = "Includes Death Charge runes in supply prep filters",
            position = 15,
            section = prepSection
    )
    default boolean bringDeathCharge()
    {
        return true;
    }

    // =========================================================================
    // Section 2: Combat Setup & Gear Sets
    // =========================================================================

    @ConfigItem(
            name = "Main Weapon Gear",
            keyName = "mainWeaponGearNames",
            description = "Comma-separated primary melee weapon(s) to return to outside spec/fast windows",
            position = 0,
            section = combatSetupSection
    )
    default String mainWeaponGearNames()
    {
        return "Zombie axe";
    }

    @ConfigItem(
            name = "Spec Weapon Gear",
            keyName = "specWeaponGearNames",
            description = "Comma-separated special attack weapon(s) equipped on Smite/Sweep punish windows",
            position = 1,
            section = combatSetupSection
    )
    default String specWeaponGearNames()
    {
        return "Arkan blade";
    }

    @ConfigItem(
            name = "Fast Sweep Weapon Gear",
            keyName = "fastSweepWeaponNames",
            description = "Comma-separated <=4-tick weapon(s) for Enraged Sweeps (Dancing Queen CA)",
            position = 2,
            section = combatSetupSection
    )
    default String fastSweepWeaponNames()
    {
        return "Arkan blade";
    }

    @ConfigItem(
            name = "Known Spec Weapons",
            keyName = "knownSpecWeaponNames",
            description = "Comma-separated spec weapons recognized for Auto Spec Orb and light-red manual highlights",
            position = 3,
            section = combatSetupSection
    )
    default String knownSpecWeaponNames()
    {
        return "Arkan blade, Crimson kisten, Dragon mace, Voidwaker, Burning claws, Dragon claws, Crystal halberd, Elder maul, Bandos godsword, Saradomin godsword";
    }

    @Range(min = 10, max = 100)
    @ConfigItem(
            name = "Default Spec Cost (%)",
            keyName = "defaultSpecEnergyCost",
            description = "Fallback spec energy percent when wielding an unlisted spec weapon",
            position = 4,
            section = combatSetupSection
    )
    default int defaultSpecEnergyCost()
    {
        return 30;
    }

    // =========================================================================
    // Section 3: Micro-Assists & Humanization
    // =========================================================================

    @ConfigItem(
            name = "Humanization Profile",
            keyName = "humanizationProfile",
            description = "Controls reaction delay and non-repeating click scatter for silent micro-assists (OFF = instant)",
            position = 0,
            section = microAssistsSection
    )
    default HelperHumanizationProfile humanizationProfile()
    {
        return HelperHumanizationProfile.BALANCED;
    }

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchOverheadPrayers",
            description = "Camps Protect from Melee and handles Smite Magic parry / Blast fallback",
            position = 1,
            section = microAssistsSection
    )
    default boolean autoSwitchOverheadPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Smite Parry Mode",
            keyName = "smiteParryMode",
            description = "EXACT_TICK_PARRY activates Magic on the strike tick and resets to Melee between enraged strikes",
            position = 2,
            section = microAssistsSection
    )
    default SmiteParryMode smiteParryMode()
    {
        return SmiteParryMode.EXACT_TICK_PARRY;
    }

    @Range(min = -2, max = 2)
    @ConfigItem(
            name = "Smite Parry Tick Offset",
            keyName = "smiteParryTickOffset",
            description = "Live calibration offset applied to scheduled Smite strike ticks (-2 to +2)",
            position = 3,
            section = microAssistsSection
    )
    default int smiteParryTickOffset()
    {
        return 0;
    }

    @ConfigItem(
            name = "Auto Pray Magic on Missed Blast",
            keyName = "autoPrayMagicOnMissedBlast",
            description = "Switches to Protect from Magic right before Blast explodes if you are not on the bounce tile",
            position = 4,
            section = microAssistsSection
    )
    default boolean autoPrayMagicOnMissedBlast()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically enables your best unlocked melee prayer (Piety / Chivalry / Ultimate Strength)",
            position = 5,
            section = microAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers on Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Disables active prayers when Mad Angel dies or you leave the cathedral arena",
            position = 6,
            section = microAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Gear Switching",
            keyName = "autoGearSwitch",
            description = "Client-thread-safe CC_OP switching between main weapon, spec weapon, and optional fast Sweep weapon",
            position = 7,
            section = microAssistsSection
    )
    default boolean autoGearSwitch()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch Spec on Smite Punish",
            keyName = "autoSwitchSpecOnSmitePunish",
            description = "Swaps to your spec weapon (e.g. Arkan blade) when Smite guaranteed max-hit buff is active",
            position = 8,
            section = microAssistsSection
    )
    default boolean autoSwitchSpecOnSmitePunish()
    {
        return true;
    }

    @ConfigItem(
            name = "Switch Spec on Sweep Punish",
            keyName = "autoSwitchSpecOnSweepPunish",
            description = "Swaps to your spec weapon after dodging a Sweep to the opposite side (100% acc, 50% min hit)",
            position = 9,
            section = microAssistsSection
    )
    default boolean autoSwitchSpecOnSweepPunish()
    {
        return false;
    }

    @ConfigItem(
            name = "Switch Fast Weapon in Enraged Sweep",
            keyName = "autoSwitchFastSweepInEnrage",
            description = "Swaps to your <=4-tick Fast Sweep Weapon during enraged Sweeps for the Dancing Queen CA",
            position = 10,
            section = microAssistsSection
    )
    default boolean autoSwitchFastSweepInEnrage()
    {
        return false;
    }

    @ConfigItem(
            name = "Auto Activate Spec Orb",
            keyName = "autoActivateSpecOrb",
            description = "Activates the Special Attack orb automatically when wielding a spec weapon with enough SA_ENERGY",
            position = 11,
            section = microAssistsSection
    )
    default boolean autoActivateSpecOrb()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Cast Thralls",
            keyName = "autoCastThralls",
            description = "Casts your highest unlocked Arceuus thrall via CC_OP when Book of the dead and runes are ready",
            position = 12,
            section = microAssistsSection
    )
    default boolean autoCastThralls()
    {
        return true;
    }

    @ConfigItem(
            name = "Preferred Thrall Type",
            keyName = "preferredThrallType",
            description = "Preferred Arceuus thrall combat style",
            position = 13,
            section = microAssistsSection
    )
    default PreferredThrallType preferredThrallType()
    {
        return PreferredThrallType.GHOST;
    }

    @ConfigItem(
            name = "Auto-Cast Death Charge",
            keyName = "autoCastDeathCharge",
            description = "Casts Death Charge via CC_OP once Mad Angel drops below the configured HP percent",
            position = 14,
            section = microAssistsSection
    )
    default boolean autoCastDeathCharge()
    {
        return true;
    }

    @Range(min = 5, max = 60)
    @ConfigItem(
            name = "Death Charge Boss HP (%)",
            keyName = "deathChargeBossHpPercent",
            description = "Cast Death Charge when Mad Angel HP is at or below this percentage",
            position = 15,
            section = microAssistsSection
    )
    default int deathChargeBossHpPercent()
    {
        return 25;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here Swap",
            keyName = "shiftClickWalkHereSwap",
            description = "Promotes Walk here above Mad Angel while holding Shift to prevent misclicks during Sweeps/Blast",
            position = 16,
            section = microAssistsSection
    )
    default boolean shiftClickWalkHereSwap()
    {
        return true;
    }

    @ConfigItem(
            name = "Left-Click Wake & Climb Pew",
            keyName = "leftClickWakeAndPewSwap",
            description = "Promotes Wake on dormant Mad Angel and Climb/Climb-over on the broken church pew to left-click",
            position = 17,
            section = microAssistsSection
    )
    default boolean leftClickWakeAndPewSwap()
    {
        return true;
    }

    // =========================================================================
    // Section 4: Auto-Consumables
    // =========================================================================

    @ConfigItem(
            name = "Auto Eat Food",
            keyName = "autoEatFood",
            description = "Eats solid food (or Saradomin brew / Karambwan) automatically when HP drops below threshold",
            position = 0,
            section = consumablesSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 10, max = 99)
    @ConfigItem(
            name = "Auto Eat HP Threshold",
            keyName = "autoEatHpThreshold",
            description = "HP threshold to trigger normal eating",
            position = 1,
            section = consumablesSection
    )
    default int autoEatHpThreshold()
    {
        return 55;
    }

    @Range(min = 10, max = 95)
    @ConfigItem(
            name = "Combo Eat HP Threshold",
            keyName = "comboEatHpThreshold",
            description = "HP threshold to trigger emergency Hard Food + Brew + Karambwan combo eat",
            position = 2,
            section = consumablesSection
    )
    default int comboEatHpThreshold()
    {
        return 35;
    }

    @ConfigItem(
            name = "Use Saradomin Brews",
            keyName = "useSaradominBrews",
            description = "Allows Saradomin brews during combo healing and fallback healing",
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
            description = "Sips Saradomin brew before solid food during normal healing",
            position = 4,
            section = consumablesSection
    )
    default boolean preferBrewsFirst()
    {
        return false;
    }

    @ConfigItem(
            name = "Auto Restore Prayer",
            keyName = "autoRestorePrayer",
            description = "Sips lowest-dose Prayer/Super restore potion when Prayer drops below threshold",
            position = 5,
            section = consumablesSection
    )
    default boolean autoRestorePrayer()
    {
        return true;
    }

    @Range(min = 5, max = 95)
    @ConfigItem(
            name = "Prayer Restore Threshold",
            keyName = "prayerRestoreThreshold",
            description = "Prayer points threshold to sip a restore potion",
            position = 6,
            section = consumablesSection
    )
    default int prayerRestoreThreshold()
    {
        return 25;
    }

    @ConfigItem(
            name = "Auto Brew-Restore Pairing",
            keyName = "autoBrewRestorePairing",
            description = "Automatically follows Saradomin brew sips with a Super restore",
            position = 7,
            section = consumablesSection
    )
    default boolean autoBrewRestorePairing()
    {
        return true;
    }

    @Range(min = 1, max = 6)
    @ConfigItem(
            name = "Brew Sips per Restore",
            keyName = "brewSipsPerRestore",
            description = "Number of brew sips before pairing with a Super restore",
            position = 8,
            section = consumablesSection
    )
    default int brewSipsPerRestore()
    {
        return 3;
    }

    // =========================================================================
    // Section 5: Overlays, Calibration & Alerts
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Overlay",
            keyName = "showHudOverlay",
            description = "Displays phase, cadence, punish buff banner, warnings, and prep checklist",
            position = 0,
            section = overlaysSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show CA Trackers",
            keyName = "showCaTrackers",
            description = "Shows Dancing Queen, Smite Fight, Juggling Act, Perfect, 15-Kill, and 5-Kill speed trackers",
            position = 1,
            section = overlaysSection
    )
    default boolean showCaTrackers()
    {
        return true;
    }

    @ConfigItem(
            name = "Show 3D Scene Overlay",
            keyName = "showSceneOverlay",
            description = "Renders boss footprint, Sweep zones, Blast target tile, and Wyrmscraig prep objects",
            position = 2,
            section = overlaysSection
    )
    default boolean showSceneOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Boss True Tile",
            keyName = "showBossTrueTile",
            description = "Highlights Mad Angel's 3x3 true footprint",
            position = 3,
            section = overlaysSection
    )
    default boolean showBossTrueTile()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Sweep Safe & Danger Tiles",
            keyName = "showSweepTiles",
            description = "Draws cleaved danger tiles, opposite-side punish tiles, inside-footprint fallback, and behind-wings safe tiles",
            position = 4,
            section = overlaysSection
    )
    default boolean showSweepTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Blast Bounce Tile",
            keyName = "showBlastTile",
            description = "Highlights the Exploding Light projectile destination tile and countdown ticks",
            position = 5,
            section = overlaysSection
    )
    default boolean showBlastTile()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Wall Proximity Warning",
            keyName = "showWallProximityWarning",
            description = "Warns when Mad Angel touches a wall and highlights the inside-footprint dodge tile",
            position = 6,
            section = overlaysSection
    )
    default boolean showWallProximityWarning()
    {
        return true;
    }

    @ConfigItem(
            name = "Invert Sweep Side Mapping",
            keyName = "invertSweepSideMapping",
            description = "Live calibration toggle flipping animation-based left/right Sweep fallback polarity",
            position = 7,
            section = overlaysSection
    )
    default boolean invertSweepSideMapping()
    {
        return false;
    }

    @ConfigItem(
            name = "Show Prayer Helper Overlay",
            keyName = "showPrayerHelperOverlay",
            description = "Displays movable ABOVE_CHATBOX_RIGHT overhead prayer box with Smite parry countdown",
            position = 8,
            section = overlaysSection
    )
    default boolean showPrayerHelperOverlay()
    {
        return true;
    }

    @Range(min = 0, max = 200)
    @ConfigItem(
            name = "Prayer Box Vertical Offset",
            keyName = "prayerHelperVerticalOffset",
            description = "Vertical offset when using the default ABOVE_CHATBOX_RIGHT anchor",
            position = 9,
            section = overlaysSection
    )
    default int prayerHelperVerticalOffset()
    {
        return 0;
    }

    @ConfigItem(
            name = "Show Widget Overlay",
            keyName = "showWidgetOverlay",
            description = "Highlights Prayer, Magic, Combat Auto-Retaliate, and Inventory switch widgets",
            position = 10,
            section = overlaysSection
    )
    default boolean showWidgetOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Manual Weapon Style Highlights",
            keyName = "showManualWeaponHighlights",
            description = "Shows dark-red Melee and light-red Melee Spec inventory outlines when Auto Gear Switching is OFF",
            position = 11,
            section = overlaysSection
    )
    default boolean showManualWeaponHighlights()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Flash Alert Overlay",
            keyName = "showFlashOverlay",
            description = "Flashes gently for emergencies (Auto-Retaliate ON during Blast, missed Blast tile, manual Smite parry, low prayer)",
            position = 12,
            section = overlaysSection
    )
    default boolean showFlashOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Warn if Auto-Retaliate is ON",
            keyName = "warnAutoRetaliateOn",
            description = "Shows urgent warning when Auto-Retaliate is enabled (pulls you off Blast bounce tiles)",
            position = 13,
            section = overlaysSection
    )
    default boolean warnAutoRetaliateOn()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable Sound Alerts",
            keyName = "enableSoundAlerts",
            description = "Plays Rs2SoundAlert chimes on critical emergencies",
            position = 14,
            section = overlaysSection
    )
    default boolean enableSoundAlerts()
    {
        return true;
    }

    @Range(min = 1, max = 100)
    @ConfigItem(
            name = "Sound Volume",
            keyName = "soundVolume",
            description = "Alert chime volume (1-100%)",
            position = 15,
            section = overlaysSection
    )
    default int soundVolume()
    {
        return 80;
    }

    @Range(min = 1, max = 60)
    @ConfigItem(
            name = "Low Prayer Alert Threshold",
            keyName = "lowPrayerAlertThreshold",
            description = "Triggers a debounced emergency alert when Prayer drops at or below this value",
            position = 16,
            section = overlaysSection
    )
    default int lowPrayerAlertThreshold()
    {
        return 12;
    }

    // =========================================================================
    // Enums
    // =========================================================================

    @Getter
    @RequiredArgsConstructor
    enum SupplyPrepMode
    {
        AUTO("Auto"),
        BOSS_SUPPLIES("Boss Supplies"),
        AUCHRIE_BANK_CHEST("Auchrie Bank Chest");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    enum SmiteParryMode
    {
        EXACT_TICK_PARRY("Exact-Tick Parry"),
        SAFE_CAMP_MAGIC("Safe Camp Magic"),
        MANUAL_VISUAL_ONLY("Manual Visual Only");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    enum PreferredThrallType
    {
        GHOST("Ghost (Magic)"),
        SKELETON("Skeleton (Ranged)"),
        ZOMBIE("Zombie (Melee)");

        private final String displayName;
    }

    @Getter
    @RequiredArgsConstructor
    enum TravelTeleportType
    {
        ARDEAGLAIS_SCROLL("Ardeaglais teleport", MadAngelIds.ITEM_ARDEAGLAIS_SCROLL, new int[]{MadAngelIds.ITEM_ARDEAGLAIS_SCROLL}, true),
        NECKLACE_OF_PASSAGE("Necklace of passage", MadAngelIds.NECKLACE_OF_PASSAGE_IDS[0], MadAngelIds.NECKLACE_OF_PASSAGE_IDS, true),
        SLAYER_RING("Slayer ring", MadAngelIds.SLAYER_RING_IDS[1], MadAngelIds.SLAYER_RING_IDS, false),
        NONE("None", -1, new int[0], false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;
    }

    @Getter
    @RequiredArgsConstructor
    enum EmergencyTeleportType
    {
        POH_TAB("Teleport to house", MadAngelIds.ITEM_HOUSE_TAB, new int[]{MadAngelIds.ITEM_HOUSE_TAB}, true),
        RING_OF_DUELING("Ring of dueling", MadAngelIds.RING_OF_DUELING_IDS[0], MadAngelIds.RING_OF_DUELING_IDS, true),
        ROYAL_SEED_POD("Royal seed pod", MadAngelIds.ITEM_ROYAL_SEED_POD, new int[]{MadAngelIds.ITEM_ROYAL_SEED_POD}, false),
        NONE("None", -1, new int[0], false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;
    }

    @Getter
    @RequiredArgsConstructor
    enum CombatPotionType
    {
        DIVINE_SUPER_COMBAT("Divine super combat", MadAngelIds.DIVINE_SUPER_COMBAT_IDS[0], MadAngelIds.DIVINE_SUPER_COMBAT_IDS),
        SUPER_COMBAT("Super combat", MadAngelIds.SUPER_COMBAT_IDS[0], MadAngelIds.SUPER_COMBAT_IDS),
        NONE("None", -1, new int[0]);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
    }

    @Getter
    @RequiredArgsConstructor
    enum RestorePotionType
    {
        PRAYER_POTION("Prayer potion", MadAngelIds.PRAYER_POTION_IDS[0], MadAngelIds.PRAYER_POTION_IDS),
        SUPER_RESTORE("Super restore", MadAngelIds.SUPER_RESTORE_IDS[0], MadAngelIds.SUPER_RESTORE_IDS);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
    }

    @Getter
    @RequiredArgsConstructor
    enum FoodType
    {
        SHARK("Shark", ItemID.SHARK),
        YELLOWFIN("Yellowfin", ItemID.YELLOWFIN),
        MANTA_RAY("Manta ray", ItemID.MANTARAY),
        ANGLERFISH("Anglerfish", ItemID.ANGLERFISH);

        private final String displayName;
        private final int primaryItemId;
    }
}
