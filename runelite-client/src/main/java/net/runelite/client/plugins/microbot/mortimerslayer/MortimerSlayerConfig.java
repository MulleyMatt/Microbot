package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;

import java.awt.Color;

@ConfigGroup(MortimerSlayerConfig.GROUP)
public interface MortimerSlayerConfig extends Config
{
    String GROUP = "mortimerslayerhelper";

    @ConfigSection(
            name = "Goal & Ranking",
            description = "Choose how Mortimer task choices are ranked.",
            position = 0
    )
    String goalSection = "goalSection";

    @ConfigSection(
            name = "Gear & Training Methods",
            description = "Enable the Slayer methods you have available so XP/hr and AFK estimates match your setup.",
            position = 1
    )
    String methodsSection = "methodsSection";

    @ConfigSection(
            name = "Overlays & UI",
            description = "Toggle visual overlays and customize highlight colors.",
            position = 2
    )
    String displaySection = "displaySection";

    @ConfigItem(
            keyName = "rankingGoal",
            name = "Ranking Goal",
            description = "Default objective used to rank offered Mortimer tasks. Auto rushes 50 tasks first to unlock 3 choices and all modifiers, then switches to Slayer XP/hr.",
            section = goalSection,
            position = 0
    )
    default MortimerGoal rankingGoal()
    {
        return MortimerGoal.AUTO_RUSH_50_THEN_XP;
    }

    @ConfigItem(
            keyName = "highlightMostAfkSeparately",
            name = "Highlight Most AFK Separately",
            description = "Show a distinct MOST AFK badge when another offered task is more AFK than the #1 Best Pick.",
            section = goalSection,
            position = 1
    )
    default boolean highlightMostAfkSeparately()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showBlockWarnings",
            name = "Show Block Warnings",
            description = "Mark recommended block-list tasks when they appear in the choice window.",
            section = goalSection,
            position = 2
    )
    default boolean showBlockWarnings()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useBarrage",
            name = "Ancient Magicks Burst/Barrage",
            description = "Include burst and barrage strategies when ranking tasks.",
            section = methodsSection,
            position = 0
    )
    default boolean useBarrage()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useCannon",
            name = "Dwarf Multicannon",
            description = "Include multicannon strategies when ranking tasks.",
            section = methodsSection,
            position = 1
    )
    default boolean useCannon()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useVenatorBow",
            name = "Venator Bow / Hallowfell",
            description = "Include Venator bow and Hallowfell multi-target strategies when ranking tasks.",
            section = methodsSection,
            position = 2
    )
    default boolean useVenatorBow()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useBracelets",
            name = "Slaughter & Expeditious Bracelets",
            description = "Factor bracelet extensions and skips into task time and recommendations.",
            section = methodsSection,
            position = 3
    )
    default boolean useBracelets()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useWildernessCave",
            name = "Wilderness Slayer Cave",
            description = "Include Wilderness Slayer Cave cannon and barrage spots for eligible tasks.",
            section = methodsSection,
            position = 4
    )
    default boolean useWildernessCave()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showChoiceWindowOverlay",
            name = "Task Choice Window Overlay",
            description = "Highlight tasks and show badges directly on the Slayer Task Choice window.",
            section = displaySection,
            position = 0
    )
    default boolean showChoiceWindowOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showChoiceComparisonHud",
            name = "Task Choice Comparison HUD",
            description = "Show a side-by-side comparison HUD panel while choosing a Mortimer task.",
            section = displaySection,
            position = 1
    )
    default boolean showChoiceComparisonHud()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showActiveTaskHud",
            name = "Active Task HUD",
            description = "Show rolled modifier, location, method, AFK rating, XP/hr, and bracelet tip for your active Mortimer task.",
            section = displaySection,
            position = 2
    )
    default boolean showActiveTaskHud()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSidebarPanel",
            name = "Sidebar Reference Panel",
            description = "Show the Mortimer Slayer Helper panel in the RuneLite sidebar.",
            section = displaySection,
            position = 3
    )
    default boolean showSidebarPanel()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSpecialItemReminders",
            name = "Special Slayer Item Reminders",
            description = "Show required and recommended special Slayer items with live worn/inventory status.",
            section = displaySection,
            position = 4
    )
    default boolean showSpecialItemReminders()
    {
        return true;
    }

    @ConfigItem(
            keyName = "bestPickColor",
            name = "Best Pick Color",
            description = "Highlight color for the #1 recommended task.",
            section = displaySection,
            position = 5
    )
    default Color bestPickColor()
    {
        return new Color(46, 224, 130);
    }

    @ConfigItem(
            keyName = "mostAfkColor",
            name = "Most AFK Color",
            description = "Highlight color for the most AFKable offered task when different from Best Pick.",
            section = displaySection,
            position = 6
    )
    default Color mostAfkColor()
    {
        return new Color(77, 195, 255);
    }

    @ConfigItem(
            keyName = "blockWarningColor",
            name = "Block Warning Color",
            description = "Highlight color for tasks recommended for Mortimer's block list.",
            section = displaySection,
            position = 7
    )
    default Color blockWarningColor()
    {
        return new Color(235, 95, 95);
    }
}
