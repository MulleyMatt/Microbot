package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;

@ConfigGroup(ArdyKnightConfig.GROUP)
@ConfigInformation(
        "Hover-activated Ardy Knight thieving helper. Mass-clicks only while your real mouse hovers over a Knight of Ardougne, " +
        "and automatically pauses when your cursor moves away. Includes auto Shadow Veil, randomized Coin pouch opening, " +
        "auto-eat below HP threshold, auto Dodgy necklace equip, and Bank/GE supply filters."
)
public interface ArdyKnightConfig extends Config
{
    String GROUP = "ardyknighthelper";
    String KEY_HUMANIZATION_PROFILE = "humanizationProfile";

    @ConfigSection(
            name = "Automation",
            description = "Hover-activated mass clicking and left-click menu swap",
            position = 0
    )
    String automationSection = "automation";

    @ConfigSection(
            name = "Humanization",
            description = "Natural mouse travel, F-key tab switching, session fatigue, micro-pauses, and click scatter",
            position = 1
    )
    String humanizationSection = "humanization";

    @ConfigSection(
            name = "Maintenance Assists",
            description = "Shadow Veil, Coin pouches, food eating, and Dodgy necklace equipping",
            position = 2
    )
    String assistSection = "assist";

    @ConfigSection(
            name = "Supply Prep & Filters",
            description = "1-click Bank and Grand Exchange supply filters",
            position = 3
    )
    String supplySection = "supply";

    @ConfigSection(
            name = "Overlays & Alerts",
            description = "HUD panel, scene outlines, inventory highlights, and alerts",
            position = 4
    )
    String overlaySection = "overlay";

    // ==================== Automation ====================

    @ConfigItem(
            keyName = "enableAutoClick",
            name = "Hover Mass-Click",
            description = "Start mass-clicking when your real cursor hovers over a Knight of Ardougne, and stop when it leaves",
            position = 0,
            section = automationSection
    )
    default boolean enableAutoClick()
    {
        return true;
    }

    @Range(min = 120, max = 1200)
    @ConfigItem(
            keyName = "minClickDelayMs",
            name = "Min Click Delay (ms)",
            description = "Minimum delay in milliseconds between hover pickpocket clicks (minimum 120ms)",
            position = 1,
            section = automationSection
    )
    default int minClickDelayMs()
    {
        return 160;
    }

    @Range(min = 140, max = 1500)
    @ConfigItem(
            keyName = "maxClickDelayMs",
            name = "Max Click Delay (ms)",
            description = "Maximum core delay in milliseconds between hover pickpocket clicks",
            position = 2,
            section = automationSection
    )
    default int maxClickDelayMs()
    {
        return 205;
    }

    @Range(min = 130, max = 1200)
    @ConfigItem(
            keyName = "clickMeanDelayMs",
            name = "Target Mean Click Delay (ms)",
            description = "Target average milliseconds between clicks (184ms matches ~5.4 clicks/sec)",
            position = 3,
            section = automationSection
    )
    default int clickMeanDelayMs()
    {
        return 184;
    }

    @Range(min = 2, max = 150)
    @ConfigItem(
            keyName = "clickStdDevMs",
            name = "Click Timing StdDev (ms)",
            description = "Standard deviation in milliseconds around the target click speed",
            position = 4,
            section = automationSection
    )
    default int clickStdDevMs()
    {
        return 10;
    }

    @ConfigItem(
            keyName = "enableClickHesitations",
            name = "Human Micro-Hesitations",
            description = "Occasionally insert a brief ~4% human hesitation (225-290ms) and subtle rhythm drift",
            position = 5,
            section = automationSection
    )
    default boolean enableClickHesitations()
    {
        return true;
    }

    @ConfigItem(
            keyName = "pauseWhileStunned",
            name = "Pause Clicking While Stunned",
            description = "Pause mass-clicking during thieving stun while still allowing eat, Dodgy equip, pouches, and Shadow Veil",
            position = 6,
            section = automationSection
    )
    default boolean pauseWhileStunned()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @ConfigItem(
            keyName = "maxHoverDistance",
            name = "Max Hover Distance (tiles)",
            description = "Only activate when the hovered Knight of Ardougne is within this tile distance from your player",
            position = 7,
            section = automationSection
    )
    default int maxHoverDistance()
    {
        return 2;
    }

    @ConfigItem(
            keyName = "includeKnightTileArea",
            name = "Include Knight Tile Area",
            description = "Include the Knight's 1x1 ground tile and 4px hull padding so animation sway does not interrupt clicking",
            position = 8,
            section = automationSection
    )
    default boolean includeKnightTileArea()
    {
        return true;
    }

    @ConfigItem(
            keyName = "leftClickPickpocket",
            name = "Left-Click Pickpocket Swap",
            description = "Ensure Pickpocket is always the top left-click option on Knights of Ardougne",
            position = 9,
            section = automationSection
    )
    default boolean leftClickPickpocket()
    {
        return true;
    }

    // ==================== Humanization ====================

    @ConfigItem(
            keyName = KEY_HUMANIZATION_PROFILE,
            name = "Humanization Profile",
            description = "Controls log-normal pacing, attention/fatigue waves, real F-key tab switches, NaturalMouse maintenance travel, and click scatter",
            position = 0,
            section = humanizationSection
    )
    default HelperHumanizationProfile humanizationProfile()
    {
        return HelperHumanizationProfile.BALANCED;
    }

    @ConfigItem(
            keyName = "humanizeMaintenanceActions",
            name = "Humanize Maintenance Actions",
            description = "Open Inventory/Magic tabs with F-keys or tab stones, use NaturalMouse travel, add notice latency, and return smoothly to the Knight",
            position = 1,
            section = humanizationSection
    )
    default boolean humanizeMaintenanceActions()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableLongerMicroPauses",
            name = "Lapses & Hand-Rest Micro-Pauses",
            description = "Include occasional 400-1200ms lapses and rare 1.6-3.8s hand-rest pauses over long thieving sessions",
            position = 2,
            section = humanizationSection
    )
    default boolean enableLongerMicroPauses()
    {
        return true;
    }

    @ConfigItem(
            keyName = "allowSafeMinorMistakes",
            name = "Allow Safe Minor Mistakes",
            description = "Occasionally misclick an adjacent empty inventory slot before correcting (disabled when HP is critical)",
            position = 3,
            section = humanizationSection
    )
    default boolean allowSafeMinorMistakes()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableHarmlessTabGlances",
            name = "Harmless Tab Glances on Stun",
            description = "Rarely glance at the Skills or Equipment tab during a stun pause before returning to Inventory",
            position = 4,
            section = humanizationSection
    )
    default boolean enableHarmlessTabGlances()
    {
        return true;
    }

    // ==================== Maintenance Assists ====================

    @ConfigItem(
            keyName = "autoShadowVeil",
            name = "Auto Shadow Veil",
            description = "Automatically cast Shadow Veil while hovering over a Knight of Ardougne",
            position = 0,
            section = assistSection
    )
    default boolean autoShadowVeil()
    {
        return true;
    }

    @ConfigItem(
            keyName = "recastShadowVeilOnCooldown",
            name = "Recast Shadow Veil on Cooldown",
            description = "Recast every 30s cooldown for 100% uptime; disable to wait until the active buff expires",
            position = 1,
            section = assistSection
    )
    default boolean recastShadowVeilOnCooldown()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoOpenCoinPouches",
            name = "Auto Open Coin Pouches",
            description = "Automatically click Open-all on Coin pouches at a randomized count each cycle while hovering",
            position = 2,
            section = assistSection
    )
    default boolean autoOpenCoinPouches()
    {
        return true;
    }

    @Range(min = 10, max = 95)
    @ConfigItem(
            keyName = "minCoinPouchPercent",
            name = "Min Coin Pouch %",
            description = "Minimum percentage of your Ardougne Diary coin pouch cap before rolling the next Open-all target",
            position = 3,
            section = assistSection
    )
    default int minCoinPouchPercent()
    {
        return 55;
    }

    @Range(min = 15, max = 100)
    @ConfigItem(
            keyName = "maxCoinPouchPercent",
            name = "Max Coin Pouch %",
            description = "Maximum percentage of your Ardougne Diary coin pouch cap before rolling the next Open-all target",
            position = 4,
            section = assistSection
    )
    default int maxCoinPouchPercent()
    {
        return 95;
    }

    @ConfigItem(
            keyName = "autoEatFood",
            name = "Auto Eat Food",
            description = "Automatically eat any food in inventory when below the HP threshold while hovering",
            position = 5,
            section = assistSection
    )
    default boolean autoEatFood()
    {
        return true;
    }

    @Range(min = 10, max = 95)
    @ConfigItem(
            keyName = "eatHpPercent",
            name = "Eat Below HP %",
            description = "Eat food when current HP is strictly below this percentage",
            position = 6,
            section = assistSection
    )
    default int eatHpPercent()
    {
        return 50;
    }

    @ConfigItem(
            keyName = "stopClickingWhenOutOfFood",
            name = "Stop Clicking When Out of Food",
            description = "Pause mass-clicking and trigger an alert if below the HP threshold with no food left",
            position = 7,
            section = assistSection
    )
    default boolean stopClickingWhenOutOfFood()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoEquipDodgyNecklace",
            name = "Auto Equip Dodgy Necklace",
            description = "Automatically equip a Dodgy necklace from inventory when your neck slot does not have one",
            position = 8,
            section = assistSection
    )
    default boolean autoEquipDodgyNecklace()
    {
        return true;
    }

    // ==================== Supply Prep & Filters ====================

    @ConfigItem(
            keyName = "enableBankFilter",
            name = "Enable Bank Supply Filter",
            description = "Show a 1-click supply filter button in the Bank header",
            position = 0,
            section = supplySection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableGeFilter",
            name = "Enable GE Supply Filter",
            description = "Show a 1-click supply filter button in the Grand Exchange search bar",
            position = 1,
            section = supplySection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "preferredFood",
            name = "Preferred Food",
            description = "Food highlighted by the Bank and Grand Exchange supply filters",
            position = 2,
            section = supplySection
    )
    default ArdyKnightFood preferredFood()
    {
        return ArdyKnightFood.MONKFISH;
    }

    @Range(min = 0, max = 24)
    @ConfigItem(
            keyName = "targetFoodCount",
            name = "Target Food Count",
            description = "Desired amount of preferred food in inventory for Bank/GE supply filtering",
            position = 3,
            section = supplySection
    )
    default int targetFoodCount()
    {
        return 8;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            keyName = "targetDodgyNecklaceCount",
            name = "Target Dodgy Necklaces",
            description = "Desired Dodgy necklaces (equipped + inventory) for Bank/GE supply filtering",
            position = 4,
            section = supplySection
    )
    default int targetDodgyNecklaceCount()
    {
        return 5;
    }

    @ConfigItem(
            keyName = "includeShadowVeilRunes",
            name = "Include Shadow Veil Runes",
            description = "Include Earth, Fire, and Cosmic runes (and Rune pouch in Bank) in supply filters",
            position = 5,
            section = supplySection
    )
    default boolean includeShadowVeilRunes()
    {
        return true;
    }

    @Range(min = 10, max = 500)
    @ConfigItem(
            keyName = "targetShadowVeilCasts",
            name = "Target Shadow Veil Casts",
            description = "Desired rune casts (5 Earth, 5 Fire, 5 Cosmic each) for Bank/GE supply filtering",
            position = 6,
            section = supplySection
    )
    default int targetShadowVeilCasts()
    {
        return 50;
    }

    @ConfigItem(
            keyName = "includeRogueOutfit",
            name = "Include Rogue Outfit (Bank)",
            description = "Include missing Rogue outfit pieces in the Bank supply filter",
            position = 7,
            section = supplySection
    )
    default boolean includeRogueOutfit()
    {
        return true;
    }

    @ConfigItem(
            keyName = "includeArdyCloakOrCape",
            name = "Include Ardy Cloak / Thieving Cape (Bank)",
            description = "Include Ardougne cloaks and Thieving skillcapes in the Bank filter if none are carried",
            position = 8,
            section = supplySection
    )
    default boolean includeArdyCloakOrCape()
    {
        return true;
    }

    // ==================== Overlays & Alerts ====================

    @ConfigItem(
            keyName = "showHudOverlay",
            name = "Show HUD Panel",
            description = "Display status, HP, coin pouch target, Shadow Veil, and Dodgy necklace status",
            position = 0,
            section = overlaySection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSessionStats",
            name = "Show Session Stats",
            description = "Include pickpockets, Thieving XP/hr, and Dodgy necklaces used in the HUD panel",
            position = 1,
            section = overlaySection
    )
    default boolean showSessionStats()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSceneOverlay",
            name = "Show Scene Overlay",
            description = "Highlight nearby Knights of Ardougne and active hover target in the 3D scene",
            position = 2,
            section = overlaySection
    )
    default boolean showSceneOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showInventoryOverlay",
            name = "Show Inventory & Spell Overlay",
            description = "Highlight Coin pouches, food, Dodgy necklaces, and Shadow Veil when actionable",
            position = 3,
            section = overlaySection
    )
    default boolean showInventoryOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableLowFoodFlashAlert",
            name = "Low HP & No Food Flash Alert",
            description = "Pulse a red screen alert when below HP threshold with no food left while hovering",
            position = 4,
            section = overlaySection
    )
    default boolean enableLowFoodFlashAlert()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableSoundAlert",
            name = "Low HP & No Food Sound Alert",
            description = "Play a debounced chime alert when below HP threshold with no food left while hovering",
            position = 5,
            section = overlaySection
    )
    default boolean enableSoundAlert()
    {
        return true;
    }

    @Range(min = 1, max = 100)
    @ConfigItem(
            keyName = "soundVolume",
            name = "Alert Volume (%)",
            description = "Volume percentage for sound alerts",
            position = 6,
            section = overlaySection
    )
    default int soundVolume()
    {
        return 80;
    }
}
