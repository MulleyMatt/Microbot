package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.FontType;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;

import java.awt.Color;
import java.awt.event.KeyEvent;

@ConfigGroup(VardorvisConfig.GROUP)
public interface VardorvisConfig extends Config
{
    String GROUP = "vardorvishelper";
    String KEY_AUTOMATE_FIGHT = "automateFight";
    String KEY_HUMANIZATION_PROFILE = "humanizationProfile";

    @ConfigSection(
            name = "Full Fight Automation",
            description = "Opt-in continuous arena fight automation: dodging, Strangle QTE, prayers, eating, potions, Death Charge, Thralls, special attack, looting, and emergency escape",
            position = 0,
            closedByDefault = false
    )
    String fullAutomationSection = "fullAutomationSection";

    @ConfigSection(
            name = "Fight & Micro-Assists",
            description = "Opt-in client-thread-safe auto-prayer, auto-drink prayer potions, auto-eat food, auto-thralls, and prayer tab markers",
            position = 1
    )
    String fightAssistsSection = "fightAssistsSection";

    @ConfigSection(
            name = "Mechanics, Hazards & Safe Tiles",
            description = "Swinging axes, trajectory lanes, darting spikes, Head Gaze, Strangle QTE spores, and dynamic safe tiles",
            position = 2
    )
    String hazardsMovementSection = "hazardsMovementSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "Vardorvis melee trip supply checklist and 1-click Bank & Grand Exchange filter buttons",
            position = 3
    )
    String supplyPrepSection = "supplyPrepSection";

    @ConfigSection(
            name = "Display & Audio",
            description = "HUD panel, kill timer, sound alerts, and scene rendering styles",
            position = 4,
            closedByDefault = true
    )
    String displayAudioSection = "displayAudioSection";

    // =========================================================================
    // Section 0: Full Fight Automation
    // =========================================================================

    @ConfigItem(
            name = "Automate Entire Fight",
            keyName = KEY_AUTOMATE_FIGHT,
            description = "Automates continuous Vardorvis arena kills: dodging axes and spikes, popping Strangle spores, Head Gaze and melee prayers, eating, potions, Thralls, Death Charge, special attack, looting, and emergency escape",
            position = 0,
            section = fullAutomationSection
    )
    default boolean automateFight()
    {
        return false;
    }

    @ConfigItem(
            name = "Stop Automation Keybind",
            keyName = "stopAutomationKeybind",
            description = "Press this keybind at any time to immediately stop full fight automation and take manual control",
            position = 1,
            section = fullAutomationSection
    )
    default Keybind stopAutomationKeybind()
    {
        return new Keybind(KeyEvent.VK_F12, 0);
    }

    @ConfigItem(
            name = "Humanization Profile",
            keyName = KEY_HUMANIZATION_PROFILE,
            description = "Controls natural mouse movement, F-key tab switching, log-normal reaction pacing, fuzzy thresholds, and subtle imperfections during Full Fight Automation",
            position = 2,
            section = fullAutomationSection
    )
    default HumanizationProfile humanizationProfile()
    {
        return HumanizationProfile.BALANCED;
    }

    @ConfigItem(
            name = "Camera & Hover Life",
            keyName = "enableCameraAndHover",
            description = "Adds anticipatory cursor hovering, subtle between-kill camera nudges, and occasional off-canvas cursor drift during respawn waits",
            position = 3,
            section = fullAutomationSection
    )
    default boolean enableCameraAndHover()
    {
        return true;
    }

    @ConfigItem(
            name = "Allow Safe Minor Mistakes",
            keyName = "allowSafeMinorMistakes",
            description = "When enabled on Normal/Quest mode, occasionally reacts 1 tick late to freshly spawning tendrils while above 75 HP and not bleeding",
            position = 4,
            section = fullAutomationSection
    )
    default boolean allowSafeMinorMistakes()
    {
        return false;
    }

    @Range(min = 20, max = 95)
    @ConfigItem(
            name = "Eat Food Below HP",
            keyName = "eatHpThreshold",
            description = "Eats primary hard food during combat when hitpoints drop to or below this value",
            position = 5,
            section = fullAutomationSection
    )
    default int eatHpThreshold()
    {
        return 55;
    }

    @Range(min = 15, max = 85)
    @ConfigItem(
            name = "Combo-Eat Karambwan Below HP",
            keyName = "comboEatHpThreshold",
            description = "Combo-eats a Cooked Karambwan on the same tick when hitpoints drop to or below this value",
            position = 6,
            section = fullAutomationSection
    )
    default int comboEatHpThreshold()
    {
        return 35;
    }

    @Range(min = 40, max = 99)
    @ConfigItem(
            name = "Heal Between Kills To HP",
            keyName = "betweenKillHealHp",
            description = "Heals with food between kills until hitpoints reach at least this value (capped at max HP - 5)",
            position = 7,
            section = fullAutomationSection
    )
    default int betweenKillHealHp()
    {
        return 75;
    }

    @ConfigItem(
            name = "Auto-Drink Super Combat Potion",
            keyName = "autoDrinkCombatPotion",
            description = "Automatically drinks Divine super combat or Super combat potions (lowest dose first) when Strength boost fades",
            position = 8,
            section = fullAutomationSection
    )
    default boolean autoDrinkCombatPotion()
    {
        return true;
    }

    @Range(min = 0, max = 19)
    @ConfigItem(
            name = "Re-Boost Strength Below (+Lvls)",
            keyName = "combatReboostThreshold",
            description = "Re-drinks Super combat when boosted Strength minus base Strength is at or below this bonus",
            position = 9,
            section = fullAutomationSection
    )
    default int combatReboostThreshold()
    {
        return 5;
    }

    @ConfigItem(
            name = "Auto-Drink Stamina Potion",
            keyName = "autoDrinkStamina",
            description = "Automatically drinks a Stamina potion (lowest dose first) when run energy drops below threshold without Stamina active",
            position = 10,
            section = fullAutomationSection
    )
    default boolean autoDrinkStamina()
    {
        return true;
    }

    @Range(min = 10, max = 90)
    @ConfigItem(
            name = "Drink Stamina Below Run %",
            keyName = "staminaEnergyThreshold",
            description = "Drinks a Stamina potion when run energy percentage drops below this threshold",
            position = 11,
            section = fullAutomationSection
    )
    default int staminaEnergyThreshold()
    {
        return 40;
    }

    @ConfigItem(
            name = "Auto-Cast Death Charge",
            keyName = "autoCastDeathCharge",
            description = "Automatically casts Death Charge near the end of each kill when on the Arceuus spellbook with runes",
            position = 12,
            section = fullAutomationSection
    )
    default boolean autoCastDeathCharge()
    {
        return true;
    }

    @Range(min = 30, max = 400)
    @ConfigItem(
            name = "Death Charge Boss HP Threshold",
            keyName = "deathChargeHpThreshold",
            description = "Casts Death Charge when Vardorvis's estimated HP drops to or below this value",
            position = 13,
            section = fullAutomationSection
    )
    default int deathChargeHpThreshold()
    {
        return 150;
    }

    @ConfigItem(
            name = "Auto-Use Main Weapon Spec",
            keyName = "autoSpecialAttack",
            description = "Automatically toggles your equipped main weapon's Special Attack when energy and boss HP thresholds are met",
            position = 14,
            section = fullAutomationSection
    )
    default boolean autoSpecialAttack()
    {
        return true;
    }

    @Range(min = 25, max = 100)
    @ConfigItem(
            name = "Min Spec Energy %",
            keyName = "specialAttackMinEnergy",
            description = "Minimum special attack energy percentage required before activating Special Attack",
            position = 15,
            section = fullAutomationSection
    )
    default int specialAttackMinEnergy()
    {
        return 50;
    }

    @Range(min = 10, max = 100)
    @ConfigItem(
            name = "Use Spec Below Boss HP %",
            keyName = "specialAttackBelowHpPercent",
            description = "Activates Special Attack when Vardorvis's HP percentage is at or below this value (100 = anytime)",
            position = 16,
            section = fullAutomationSection
    )
    default int specialAttackBelowHpPercent()
    {
        return 100;
    }

    @ConfigItem(
            name = "Auto-Loot Drops & Temple Key",
            keyName = "autoLootDrops",
            description = "Automatically loots Temple key, uniques, clues, and drops meeting the minimum GP value after each kill",
            position = 17,
            section = fullAutomationSection
    )
    default boolean autoLootDrops()
    {
        return true;
    }

    @Range(min = 0, max = 1000000)
    @ConfigItem(
            name = "Minimum Loot Value (GP)",
            keyName = "minLootValue",
            description = "Minimum Grand Exchange stack value in GP required to loot standard drops between kills",
            position = 18,
            section = fullAutomationSection
    )
    default int minLootValue()
    {
        return 5000;
    }

    @ConfigItem(
            name = "Drop Empty Vials",
            keyName = "autoDropEmptyVials",
            description = "Automatically drops empty vials between kills or when inventory space is needed",
            position = 19,
            section = fullAutomationSection
    )
    default boolean autoDropEmptyVials()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Escape / Restock Teleport",
            keyName = "autoEmergencyTeleport",
            description = "Automatically breaks your configured escape teleport when critical HP with no food, or between kills when out of food or prayer",
            position = 20,
            section = fullAutomationSection
    )
    default boolean autoEmergencyTeleport()
    {
        return true;
    }

    @Range(min = 10, max = 70)
    @ConfigItem(
            name = "Emergency Teleport HP (No Food)",
            keyName = "emergencyTeleportHp",
            description = "Emergency teleports mid-fight when hitpoints drop to or below this value and no food remains",
            position = 21,
            section = fullAutomationSection
    )
    default int emergencyTeleportHp()
    {
        return 30;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            name = "Min Food To Start Next Kill",
            keyName = "minFoodForNextKill",
            description = "Restock teleports between kills instead of starting a new kill if carried food is below this count",
            position = 22,
            section = fullAutomationSection
    )
    default int minFoodForNextKill()
    {
        return 2;
    }

    // =========================================================================
    // Section 1: Fight & Micro-Assists
    // =========================================================================

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchPrayers",
            description = "Automatically switches to Protect from Melee by default, Protect from Missiles on Head Gaze, and Protect from Magic on Awakened magic Head Gaze",
            position = 0,
            section = fightAssistsSection
    )
    default boolean autoSwitchPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Melee Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically activates your best unlocked Melee offensive prayer (Piety / Chivalry / Ultimate Strength) during combat",
            position = 1,
            section = fightAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return false;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers After Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Automatically turns off active prayers when Vardorvis dies",
            position = 2,
            section = fightAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Drink Prayer Potions",
            keyName = "autoDrinkPrayerPotion",
            description = "Automatically drinks a Prayer potion, Super restore, Sanfew serum, or Moonlight moth mix (lowest dose first) when Prayer drops below the threshold during combat",
            position = 3,
            section = fightAssistsSection
    )
    default boolean autoDrinkPrayerPotion()
    {
        return true;
    }

    @Range(min = 1, max = 99)
    @ConfigItem(
            name = "Auto-Drink Prayer Threshold",
            keyName = "autoDrinkPrayerThreshold",
            description = "Drinks a prayer-restoring potion when Prayer points drop below this value (default: 20, drinks at 19 or lower)",
            position = 4,
            section = fightAssistsSection
    )
    default int autoDrinkPrayerThreshold()
    {
        return 20;
    }

    @ConfigItem(
            name = "Auto-Eat Food",
            keyName = "autoEatFood",
            description = "Automatically eats food from your inventory (configured Primary Food first, then other hard food, Cooked Karambwan, or any safe edible food) when Hitpoints drop below the threshold during combat",
            position = 5,
            section = fightAssistsSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 1, max = 99)
    @ConfigItem(
            name = "Auto-Eat HP Threshold",
            keyName = "autoEatHpThreshold",
            description = "Eats food when Hitpoints drop below this value (default: 40, eats at 39 or lower)",
            position = 6,
            section = fightAssistsSection
    )
    default int autoEatHpThreshold()
    {
        return 40;
    }

    @ConfigItem(
            name = "Auto-Cast Thralls",
            keyName = "autoCastThrall",
            description = "Automatically summons your Thrall on cooldown during the fight (requires Arceuus spellbook, Book of the Dead, and runes)",
            position = 7,
            section = fightAssistsSection
    )
    default boolean autoCastThrall()
    {
        return false;
    }

    @ConfigItem(
            name = "Thrall Style",
            keyName = "thrallStyle",
            description = "Which Thrall style to summon when Auto-Cast Thralls is enabled (uses highest tier unlocked)",
            position = 8,
            section = fightAssistsSection
    )
    default ThrallStyle thrallStyle()
    {
        return ThrallStyle.RANGED;
    }

    @ConfigItem(
            name = "Prayer Helper Box",
            keyName = "prayerHelper",
            description = "Displays a floating overhead prayer box above the chatbox with incoming Head Gaze countdown",
            position = 9,
            section = fightAssistsSection
    )
    default boolean prayerHelper()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Tab Marker",
            keyName = "prayerMarker",
            description = "Highlights the required overhead prayer inside the Prayer book tab (Green = active, Red = off)",
            position = 10,
            section = fightAssistsSection
    )
    default boolean prayerMarker()
    {
        return true;
    }

    // =========================================================================
    // Section 1: Mechanics, Hazards & Safe Tiles
    // =========================================================================

    @ConfigItem(
            name = "Highlight Vardorvis & Tick Counter",
            keyName = "highlightVardorvis",
            description = "Highlights Vardorvis's 2x2 footprint, shows attack tick countdown, and shifts color during 33% Enrage",
            position = 0,
            section = hazardsMovementSection
    )
    default boolean highlightVardorvis()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Swinging Axes",
            keyName = "highlightAxes",
            description = "Highlights true tiles of spawning tendrils/axes (12225/12229) and moving Swinging Axes (12227)",
            position = 1,
            section = hazardsMovementSection
    )
    default boolean highlightAxes()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Axe Trajectory Lanes",
            keyName = "showAxePaths",
            description = "Draws predicted path tiles and direction lines across the arena for active Swinging Axes",
            position = 2,
            section = hazardsMovementSection
    )
    default boolean showAxePaths()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Darting Spikes",
            keyName = "highlightSpikes",
            description = "Highlights incoming floor crack warnings and erupting Darting Spikes",
            position = 3,
            section = hazardsMovementSection
    )
    default boolean highlightSpikes()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Vardorvis' Head",
            keyName = "highlightHead",
            description = "Draws a model outline and prayer label on Vardorvis' Head (12226) when it emerges",
            position = 4,
            section = hazardsMovementSection
    )
    default boolean highlightHead()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Strangle Spores (QTE)",
            keyName = "highlightStrangleSpores",
            description = "Draws high-contrast pulsing boxes and tick countdown over unclicked Strangle blood spores",
            position = 5,
            section = hazardsMovementSection
    )
    default boolean highlightStrangleSpores()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Pillar & Edge Axe-Skip Markers",
            keyName = "showPillarMarkers",
            description = "Marks the 12 canonical Wiki safe axe-dodging tiles around the pillars and cardinal arena edges",
            position = 6,
            section = hazardsMovementSection
    )
    default boolean showPillarMarkers()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Dynamic Safe Dodge Tiles",
            keyName = "showDynamicSafeTiles",
            description = "Highlights the best nearby safe dodge tile(s) when spikes or axes threaten your tile",
            position = 7,
            section = hazardsMovementSection
    )
    default boolean showDynamicSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Screen Flash Alerts",
            keyName = "screenFlashAlerts",
            description = "Pulses the screen for Strangle spores, Head Gaze off-prayer, standing on spikes/axes, or Protect Melee off",
            position = 8,
            section = hazardsMovementSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            name = "Axe Spawn Color",
            keyName = "axeSpawnColor",
            description = "Color for spawning tendril/axe true tiles before they launch",
            position = 9,
            section = hazardsMovementSection
    )
    default Color axeSpawnColor()
    {
        return new Color(255, 165, 0);
    }

    @Alpha
    @ConfigItem(
            name = "Moving Axe Color",
            keyName = "axeMoveColor",
            description = "Color for moving Swinging Axes and their projected path lanes",
            position = 10,
            section = hazardsMovementSection
    )
    default Color axeMoveColor()
    {
        return new Color(255, 40, 40);
    }

    @Alpha
    @ConfigItem(
            name = "Spike Warning Color",
            keyName = "spikeColor",
            description = "Color for Darting Spike ground cracks and erupting spikes",
            position = 11,
            section = hazardsMovementSection
    )
    default Color spikeColor()
    {
        return new Color(255, 69, 0);
    }

    @Alpha
    @ConfigItem(
            name = "Dynamic Safe Tile Color",
            keyName = "safeTileColor",
            description = "Color for recommended dynamic safe dodge tiles",
            position = 12,
            section = hazardsMovementSection
    )
    default Color safeTileColor()
    {
        return new Color(0, 230, 118);
    }

    @Alpha
    @ConfigItem(
            name = "Pillar Skip Marker Color",
            keyName = "pillarMarkerColor",
            description = "Color for the 12 static pillar and cardinal edge axe-skip tiles",
            position = 13,
            section = hazardsMovementSection
    )
    default Color pillarMarkerColor()
    {
        return new Color(0, 229, 255, 128);
    }

    // =========================================================================
    // Section 2: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click button in the Bank header to filter missing Vardorvis trip supplies",
            position = 0,
            section = supplyPrepSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable GE Quick-Search Button",
            keyName = "enableGeFilter",
            description = "Adds a 1-click button in the Grand Exchange search bar to list missing tradeable Vardorvis supplies",
            position = 1,
            section = supplyPrepSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @ConfigItem(
            name = "Trips to Prep (Batch Count)",
            keyName = "batchCount",
            description = "Number of trips to multiply consumable supply quantities by for Grand Exchange checks",
            position = 2,
            section = supplyPrepSection
    )
    default int batchCount()
    {
        return 1;
    }

    @ConfigItem(
            name = "Stranglewood Travel Method",
            keyName = "travelMethod",
            description = "Travel item for reaching the Stranglewood Ritual Site",
            position = 3,
            section = supplyPrepSection
    )
    default TravelMethod travelMethod()
    {
        return TravelMethod.XERICS_TALISMAN;
    }

    @ConfigItem(
            name = "Emergency Teleport",
            keyName = "emergencyTeleport",
            description = "One-click emergency escape / bank teleport item",
            position = 4,
            section = supplyPrepSection
    )
    default EmergencyTeleport emergencyTeleport()
    {
        return EmergencyTeleport.HOUSE_TABLET;
    }

    @ConfigItem(
            name = "Melee Boost Potion",
            keyName = "combatPotion",
            description = "Super combat potion tier for melee DPS",
            position = 5,
            section = supplyPrepSection
    )
    default CombatPotionType combatPotion()
    {
        return CombatPotionType.DIVINE_SUPER_COMBAT;
    }

    @ConfigItem(
            name = "Restore / Prayer Potion",
            keyName = "restorePotionType",
            description = "Prayer restoration potion type",
            position = 6,
            section = supplyPrepSection
    )
    default RestorePotionType restorePotionType()
    {
        return RestorePotionType.SUPER_RESTORE;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Restore Potion Count",
            keyName = "restorePotionCount",
            description = "Number of 4-dose restore/prayer potions per trip",
            position = 7,
            section = supplyPrepSection
    )
    default int restorePotionCount()
    {
        return 3;
    }

    @ConfigItem(
            name = "Primary Food Type",
            keyName = "foodType",
            description = "Primary hard food to bring for Vardorvis",
            position = 8,
            section = supplyPrepSection
    )
    default FoodType foodType()
    {
        return FoodType.ANGLERFISH;
    }

    @Range(min = 0, max = 28)
    @ConfigItem(
            name = "Primary Food Count",
            keyName = "foodCount",
            description = "Number of primary food items per trip",
            position = 9,
            section = supplyPrepSection
    )
    default int foodCount()
    {
        return 12;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Cooked Karambwan Count",
            keyName = "karambwanCount",
            description = "Number of 2-tick Cooked Karambwans for combo-eating",
            position = 10,
            section = supplyPrepSection
    )
    default int karambwanCount()
    {
        return 6;
    }

    @Range(min = 0, max = 10)
    @ConfigItem(
            name = "Saradomin Brew(4) Count",
            keyName = "saradominBrewCount",
            description = "Optional Saradomin brew(4) count for learning or Awakened mode",
            position = 11,
            section = supplyPrepSection
    )
    default int saradominBrewCount()
    {
        return 0;
    }

    @ConfigItem(
            name = "Include Haemostatic Dressing",
            keyName = "includeHaemostaticDressing",
            description = "Include 1 Haemostatic dressing(4) in supply checks to cure Swinging Axe bleed",
            position = 12,
            section = supplyPrepSection
    )
    default boolean includeHaemostaticDressing()
    {
        return false;
    }

    @ConfigItem(
            name = "Prep Arceuus Thrall Supplies",
            keyName = "prepArceuusThralls",
            description = "Include Book of the Dead, Rune pouch, and Fire/Blood/Cosmic runes in supply checks",
            position = 13,
            section = supplyPrepSection
    )
    default boolean prepArceuusThralls()
    {
        return false;
    }

    // =========================================================================
    // Section 3: Display & Audio
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Panel",
            keyName = "showHudOverlay",
            description = "Displays the status HUD panel during Vardorvis fights and Bank/GE supply prep",
            position = 0,
            section = displayAudioSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Kill Timer",
            keyName = "showKillTimer",
            description = "Tracks and displays elapsed fight duration in the HUD",
            position = 1,
            section = displayAudioSection
    )
    default boolean showKillTimer()
    {
        return true;
    }

    @ConfigItem(
            name = "Mechanic Sound Alerts",
            keyName = "soundAlerts",
            description = "Plays an audio alert when Head Gaze or Strangle QTE begins",
            position = 2,
            section = displayAudioSection
    )
    default boolean soundAlerts()
    {
        return true;
    }

    @ConfigItem(
            name = "Low Prayer Sound Alert",
            keyName = "lowPrayerSoundAlert",
            description = "Plays an audio alert when Prayer drops to or below threshold during combat",
            position = 3,
            section = displayAudioSection
    )
    default boolean lowPrayerSoundAlert()
    {
        return true;
    }

    @Range(min = 1, max = 99)
    @ConfigItem(
            name = "Low Prayer Threshold",
            keyName = "lowPrayerThreshold",
            description = "Prayer points threshold that triggers the low prayer sound alert",
            position = 4,
            section = displayAudioSection
    )
    default int lowPrayerThreshold()
    {
        return 20;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            name = "Sound Volume",
            keyName = "soundVolume",
            description = "Volume for audio alert notifications (0-100%)",
            position = 5,
            section = displayAudioSection
    )
    default int soundVolume()
    {
        return 80;
    }

    @ConfigItem(
            name = "Font Type",
            keyName = "fontType",
            description = "Font used for 3D scene text labels",
            position = 6,
            section = displayAudioSection
    )
    default FontType fontType()
    {
        return FontType.SMALL;
    }

    @ConfigItem(
            name = "Text Outline",
            keyName = "textOutline",
            description = "Use an outline around scene text instead of a drop shadow",
            position = 7,
            section = displayAudioSection
    )
    default boolean textOutline()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @Units(Units.PIXELS)
    @ConfigItem(
            name = "Outline Width",
            keyName = "outlineWidth",
            description = "Stroke width of scene tile polygons",
            position = 8,
            section = displayAudioSection
    )
    default int outlineWidth()
    {
        return 2;
    }

    @Range(min = 0, max = 255)
    @ConfigItem(
            name = "Fill Alpha",
            keyName = "fillAlpha",
            description = "Fill opacity of scene tile polygons",
            position = 9,
            section = displayAudioSection
    )
    default int fillAlpha()
    {
        return 30;
    }

    // =========================================================================
    // Enums
    // =========================================================================

    @Getter
    @RequiredArgsConstructor
    enum HumanizationProfile
    {
        OFF("Off (Instant)", HelperHumanizationProfile.OFF),
        FAST("Fast (Sweaty PvM)", HelperHumanizationProfile.FAST),
        BALANCED("Balanced", HelperHumanizationProfile.BALANCED),
        CAREFUL("Careful (Relaxed)", HelperHumanizationProfile.CAREFUL);

        private final String displayName;
        private final HelperHumanizationProfile sharedProfile;

        public HelperHumanizationProfile toSharedProfile()
        {
            return sharedProfile;
        }

        public static HelperHumanizationProfile toSharedProfile(HumanizationProfile profile)
        {
            return profile != null ? profile.sharedProfile : HelperHumanizationProfile.BALANCED;
        }

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum ThrallStyle
    {
        RANGED("Ranged (Skeleton)", ThrallType.RANGED),
        MAGIC("Magic (Ghost)", ThrallType.MAGIC),
        MELEE("Melee (Zombie)", ThrallType.MELEE);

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
    enum TravelMethod
    {
        XERICS_TALISMAN(
                "Xeric's talisman",
                ItemID.XERIC_TALISMAN,
                new int[]{ItemID.XERIC_TALISMAN, ItemID.XERIC_TALISMAN_EMPTY},
                false
        ),
        RING_OF_SHADOWS(
                "Ring of shadows",
                ItemID.RING_OF_SHADOWS,
                new int[]{ItemID.RING_OF_SHADOWS, ItemID.RING_OF_SHADOWS_UNCHARGED},
                false
        ),
        FAIRY_RING_BLS(
                "Dramen / Lunar staff (BLS)",
                ItemID.DRAMEN_STAFF,
                new int[]{ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF},
                false
        ),
        RADAS_BLESSING(
                "Rada's blessing",
                ItemID.ZEAH_BLESSING_ELITE,
                new int[]{
                        ItemID.ZEAH_BLESSING_ELITE,
                        ItemID.ZEAH_BLESSING_HARD,
                        ItemID.ZEAH_BLESSING_MEDIUM,
                        ItemID.ZEAH_BLESSING_EASY
                },
                false
        ),
        NONE("None", -1, new int[0], false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum EmergencyTeleport
    {
        HOUSE_TABLET(
                "Teleport to house (tablet)",
                ItemID.POH_TABLET_TELEPORTTOHOUSE,
                new int[]{ItemID.POH_TABLET_TELEPORTTOHOUSE},
                true,
                true
        ),
        ROYAL_SEED_POD(
                "Royal seed pod",
                ItemID.MM2_ROYAL_SEED_POD,
                new int[]{ItemID.MM2_ROYAL_SEED_POD},
                false,
                false
        ),
        ECTOPHIAL(
                "Ectophial",
                ItemID.ECTOPHIAL,
                new int[]{ItemID.ECTOPHIAL, ItemID.ECTOPHIAL_EMPTY},
                false,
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
    enum CombatPotionType
    {
        DIVINE_SUPER_COMBAT(
                "Divine super combat potion(4)",
                ItemID._4DOSEDIVINECOMBAT,
                new int[]{
                        ItemID._4DOSEDIVINECOMBAT,
                        ItemID._3DOSEDIVINECOMBAT,
                        ItemID._2DOSEDIVINECOMBAT,
                        ItemID._1DOSEDIVINECOMBAT
                }
        ),
        SUPER_COMBAT(
                "Super combat potion(4)",
                ItemID._4DOSE2COMBAT,
                new int[]{
                        ItemID._4DOSE2COMBAT,
                        ItemID._3DOSE2COMBAT,
                        ItemID._2DOSE2COMBAT,
                        ItemID._1DOSE2COMBAT
                }
        ),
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
        SUPER_RESTORE(
                "Super restore(4)",
                ItemID._4DOSE2RESTORE,
                new int[]{
                        ItemID._4DOSE2RESTORE,
                        ItemID._3DOSE2RESTORE,
                        ItemID._2DOSE2RESTORE,
                        ItemID._1DOSE2RESTORE
                }
        ),
        PRAYER_POTION(
                "Prayer potion(4)",
                ItemID._4DOSEPRAYERRESTORE,
                new int[]{
                        ItemID._4DOSEPRAYERRESTORE,
                        ItemID._3DOSEPRAYERRESTORE,
                        ItemID._2DOSEPRAYERRESTORE,
                        ItemID._1DOSEPRAYERRESTORE
                }
        );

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
        COOKED_MOONLIGHT_ANTELOPE("Cooked moonlight antelope", ItemID.ANTELOPEMOON_COOKED),
        SHARK("Shark", ItemID.SHARK),
        HALIBUT("Halibut", ItemID.HALIBUT);

        private final String displayName;
        private final int itemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
