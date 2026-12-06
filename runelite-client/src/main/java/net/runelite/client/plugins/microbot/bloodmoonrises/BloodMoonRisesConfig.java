package net.runelite.client.plugins.microbot.bloodmoonrises;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.FontType;
import net.runelite.client.config.Range;

import java.awt.Color;

@ConfigGroup(BloodMoonRisesConfig.GROUP)
public interface BloodMoonRisesConfig extends Config
{
    String GROUP = "bloodmoonriseshelper";

    @ConfigSection(
            name = "Prayers & Micro-Assists",
            description = "Opt-in client-thread-safe auto-prayers, prayer tab markers, and inventory callouts",
            position = 0
    )
    String microAssistSection = "microAssistSection";

    @ConfigSection(
            name = "Encounter Overlays",
            description = "3D scene highlights, dodge tiles, and hazard markers for all 11 quest combat sections",
            position = 1
    )
    String encounterSection = "encounterSection";

    @ConfigSection(
            name = "Alerts & Thresholds",
            description = "Screen flash warnings, sound alerts, and low HP/Prayer thresholds",
            position = 2
    )
    String alertsSection = "alertsSection";

    @ConfigSection(
            name = "Display & Colors",
            description = "HUD panel visibility, font style, outline width, and tile colors",
            position = 3,
            closedByDefault = true
    )
    String displaySection = "displaySection";

    // =========================================================================
    // Section 0: Prayers & Micro-Assists
    // =========================================================================

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchPrayers",
            description = "Automatically switches protection prayers, turns overheads OFF during Venator/Wyrd screeches, flicks Protect Magic on Drakan bolts, and restores Melee after Phase 3 drops",
            position = 0,
            section = microAssistSection
    )
    default boolean autoSwitchPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically enables your best unlocked Melee, Ranged, or Magic offensive prayer during active combat",
            position = 1,
            section = microAssistSection
    )
    default boolean autoOffensivePrayer()
    {
        return false;
    }

    @ConfigItem(
            name = "Offensive Prayer Style",
            keyName = "offensivePrayerStyle",
            description = "Select AUTO to match equipped weapon / Vasilias weakness, or force Melee / Ranged / Magic",
            position = 2,
            section = microAssistSection
    )
    default OffensivePrayerStyle offensivePrayerStyle()
    {
        return OffensivePrayerStyle.AUTO;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers on Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Turns off active prayers when an encounter ends or a cutscene begins",
            position = 3,
            section = microAssistSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Helper Box",
            keyName = "prayerHelperBox",
            description = "Shows a floating box above the chatbox with the required overhead prayer or PRAY OFF screech warning",
            position = 4,
            section = microAssistSection
    )
    default boolean prayerHelperBox()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Tab Marker",
            keyName = "prayerTabMarker",
            description = "Highlights the required prayer in your Prayer book tab (or flashes active overheads red during a screech)",
            position = 5,
            section = microAssistSection
    )
    default boolean prayerTabMarker()
    {
        return true;
    }

    @ConfigItem(
            name = "Inventory Item Highlights",
            keyName = "inventoryHighlights",
            description = "Highlights Sotfa Forest ticks, Jar of Congealed Blood at low HP, Silvthrill Ballista, Palace Hall healing potions, and Nylocas weapon swaps",
            position = 6,
            section = microAssistSection
    )
    default boolean inventoryHighlights()
    {
        return true;
    }

    // =========================================================================
    // Section 1: Encounter Overlays
    // =========================================================================

    @ConfigItem(
            name = "Highlight Lowerniel Drakan (All 4 Fights)",
            keyName = "highlightDrakan",
            description = "Shows combo dodge tiles, red glow cues, cleave zones, blood wave callouts, magic strikes, spear dash lanes, lightning shadows, and blood pools",
            position = 0,
            section = encounterSection
    )
    default boolean highlightDrakan()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Wyrd (Safalaan)",
            keyName = "highlightWyrd",
            description = "Tracks punch arms, screech prayer-off windows, exact 1-tile double slam safe tiles, and bloody screech escape paths",
            position = 1,
            section = encounterSection
    )
    default boolean highlightWyrd()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Theatre Gauntlet",
            keyName = "highlightTheatre",
            description = "Color-codes Nylocas by style, highlights Maiden healers and blood pools, and tracks Nylocas Vasilias style swaps",
            position = 2,
            section = encounterSection
    )
    default boolean highlightTheatre()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Early Quest Fights",
            keyName = "highlightEarlyQuestFights",
            description = "Highlights Defending Ivan (Acidic Bloodvelds, Sentinels), Crombwick Manor Vyres, Paterdomus Monks, and Daeyalt Refinery Blood Orbs",
            position = 3,
            section = encounterSection
    )
    default boolean highlightEarlyQuestFights()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Castle Drakan & Sangvesti",
            keyName = "highlightCastleAndSangvesti",
            description = "Highlights Venators (with screech warnings), Sanguidae, enraged Crows, and Sangvesti pursuing Drakan",
            position = 4,
            section = encounterSection
    )
    default boolean highlightCastleAndSangvesti()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Sotfa Forest Gauntlet",
            keyName = "highlightSotfaForest",
            description = "Highlights healing Feral Vyres, Odd trees, Maxilla Beast hearing radius, Forest Nylocas, and Blood Serpent rear wrangle tiles",
            position = 5,
            section = encounterSection
    )
    default boolean highlightSotfaForest()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Drakan's Siege Defence",
            keyName = "highlightSiegeDefence",
            description = "Highlights Bridge portals, injured Aranei, damaged pillars/windows, and supply crates",
            position = 6,
            section = encounterSection
    )
    default boolean highlightSiegeDefence()
    {
        return true;
    }

    @ConfigItem(
            name = "Show True Tiles",
            keyName = "showTrueTiles",
            description = "Renders true tile outlines for the player and active bosses during dodges and waves",
            position = 7,
            section = encounterSection
    )
    default boolean showTrueTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Swap Drakan Left/Right Sides",
            keyName = "invertDrakanComboSidesV2",
            description = "Enable only if the danger lane appears on the opposite column from Drakan's jab",
            position = 8,
            section = encounterSection
    )
    default boolean invertDrakanComboSides()
    {
        return false;
    }

    // =========================================================================
    // Section 2: Alerts & Thresholds
    // =========================================================================

    @ConfigItem(
            name = "Screen Flash Alerts",
            keyName = "screenFlashAlerts",
            description = "Pulses the screen for lethal/urgent hazards (Drakan 4-bolt magic, Phase 3 prayer drop, red dodge cue, screeches, blood pools, Maxilla run warning)",
            position = 0,
            section = alertsSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @ConfigItem(
            name = "Sound Alerts",
            keyName = "soundAlerts",
            description = "Plays debounced audio alerts via Rs2SoundAlert for urgent mechanics and low prayer",
            position = 1,
            section = alertsSection
    )
    default boolean soundAlerts()
    {
        return true;
    }

    @ConfigItem(
            name = "Audio Beat Every Combo Step",
            keyName = "drakanComboBeatAudio",
            description = "Also plays the audio cue on every follow-up step of a Drakan spear combo (the initial Red Glow GO cue always plays when Sound Alerts is enabled)",
            position = 2,
            section = alertsSection
    )
    default boolean drakanComboBeatAudio()
    {
        return false;
    }

    @Range(min = 15, max = 80)
    @ConfigItem(
            name = "Low HP Congealed Blood Alert",
            keyName = "lowHpCongealedBloodThreshold",
            description = "Highlights Jar of Congealed Blood in inventory when HP drops to or below this value",
            position = 3,
            section = alertsSection
    )
    default int lowHpCongealedBloodThreshold()
    {
        return 45;
    }

    @Range(min = 5, max = 50)
    @ConfigItem(
            name = "Low Prayer Alert Threshold",
            keyName = "lowPrayerThreshold",
            description = "Plays a debounced alert when Prayer points drop to or below this value in combat",
            position = 4,
            section = alertsSection
    )
    default int lowPrayerThreshold()
    {
        return 20;
    }

    @Range(min = 1, max = 100)
    @ConfigItem(
            name = "Alert Volume",
            keyName = "soundVolume",
            description = "Volume percentage for Rs2SoundAlert audio notifications",
            position = 5,
            section = alertsSection
    )
    default int soundVolume()
    {
        return 75;
    }

    // =========================================================================
    // Section 3: Display & Colors
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Overlay",
            keyName = "showHudOverlay",
            description = "Displays the context-aware Blood Moon Rises combat HUD panel",
            position = 0,
            section = displaySection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Overlay Font",
            keyName = "fontType",
            description = "Font style for 3D scene callout labels",
            position = 1,
            section = displaySection
    )
    default FontType fontType()
    {
        return FontType.BOLD;
    }

    @Range(min = 1, max = 6)
    @ConfigItem(
            name = "Outline Width",
            keyName = "outlineWidth",
            description = "Stroke width for tile and model outlines",
            position = 2,
            section = displaySection
    )
    default int outlineWidth()
    {
        return 2;
    }

    @ConfigItem(
            name = "Safe Tile Color",
            keyName = "safeTileColor",
            description = "Color for recommended safe dodge and escape tiles",
            position = 3,
            section = displaySection
    )
    default Color safeTileColor()
    {
        return new Color(0, 230, 118);
    }

    @ConfigItem(
            name = "Danger Tile Color",
            keyName = "dangerTileColor",
            description = "Color for hazardous AoEs, blood pools, orbs, and lightning shadows",
            position = 4,
            section = displaySection
    )
    default Color dangerTileColor()
    {
        return new Color(255, 55, 55);
    }

    @ConfigItem(
            name = "Priority Target Color",
            keyName = "priorityTargetColor",
            description = "Color for high-priority NPCs (Bloodvelds, Maiden healers, healing Feral Vyres, bridge portals)",
            position = 5,
            section = displaySection
    )
    default Color priorityTargetColor()
    {
        return new Color(255, 215, 0);
    }

    @Getter
    @RequiredArgsConstructor
    enum OffensivePrayerStyle
    {
        AUTO("Auto"),
        MELEE("Melee"),
        RANGED("Ranged"),
        MAGIC("Magic");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
