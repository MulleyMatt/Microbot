package net.runelite.client.plugins.microbot.truetilelock;

import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

import java.awt.Color;

@ConfigGroup(TrueTileLockPlugin.CONFIG_GROUP)
@ConfigInformation("Highlights your current true tile, locks a sticky highlight onto your travel destination until arrival or a new click, previews hovered tiles, and draws a connecting line. Press the Clear Lock hotkey or Shift + right-click to clear manually.")
public interface TrueTileLockConfig extends Config
{
    @ConfigSection(
            name = "True Tile",
            description = "Configure the highlight for your server-authoritative true tile",
            position = 0
    )
    String sectionTrueTile = "sectionTrueTile";

    @ConfigItem(
            keyName = "highlightTrueTile",
            name = "Highlight true tile",
            description = "Highlight the true tile your character occupies on the server.",
            position = 0,
            section = sectionTrueTile
    )
    default boolean highlightTrueTile()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            keyName = "trueTileColor",
            name = "Border color",
            description = "Border color of the current true tile highlight.",
            position = 1,
            section = sectionTrueTile
    )
    default Color trueTileColor()
    {
        return new Color(0, 225, 255, 255);
    }

    @Alpha
    @ConfigItem(
            keyName = "trueTileFillColor",
            name = "Fill color",
            description = "Fill color of the current true tile highlight.",
            position = 2,
            section = sectionTrueTile
    )
    default Color trueTileFillColor()
    {
        return new Color(0, 225, 255, 45);
    }

    @ConfigItem(
            keyName = "trueTileBorderWidth",
            name = "Border width",
            description = "Width of the true tile border in pixels.",
            position = 3,
            section = sectionTrueTile
    )
    default double trueTileBorderWidth()
    {
        return 2.0;
    }

    @ConfigSection(
            name = "Locked Destination Tile",
            description = "Configure the sticky highlight locked onto your travel destination",
            position = 1
    )
    String sectionDestination = "sectionDestination";

    @ConfigItem(
            keyName = "highlightDestinationTile",
            name = "Highlight locked destination",
            description = "Highlight and lock the tile you are traveling to until arrival or replacement.",
            position = 0,
            section = sectionDestination
    )
    default boolean highlightDestinationTile()
    {
        return true;
    }

    @ConfigItem(
            keyName = "destinationLockStyle",
            name = "Lock style",
            description = "Visual marker style for the locked destination tile.",
            position = 1,
            section = sectionDestination
    )
    default DestinationLockStyle destinationLockStyle()
    {
        return DestinationLockStyle.CORNER_BRACKETS;
    }

    @Alpha
    @ConfigItem(
            keyName = "destinationColor",
            name = "Border color",
            description = "Border color of the locked destination tile.",
            position = 2,
            section = sectionDestination
    )
    default Color destinationColor()
    {
        return new Color(255, 196, 0, 255);
    }

    @Alpha
    @ConfigItem(
            keyName = "destinationFillColor",
            name = "Fill color",
            description = "Fill color of the locked destination tile.",
            position = 3,
            section = sectionDestination
    )
    default Color destinationFillColor()
    {
        return new Color(255, 196, 0, 50);
    }

    @ConfigItem(
            keyName = "destinationBorderWidth",
            name = "Border width",
            description = "Width of the locked destination border in pixels.",
            position = 4,
            section = sectionDestination
    )
    default double destinationBorderWidth()
    {
        return 2.0;
    }

    @ConfigItem(
            keyName = "clearLockHotkey",
            name = "Clear lock hotkey",
            description = "Optional hotkey to manually clear the currently locked destination tile.",
            position = 5,
            section = sectionDestination
    )
    default Keybind clearLockHotkey()
    {
        return Keybind.NOT_SET;
    }

    @ConfigItem(
            keyName = "shiftClickClearOption",
            name = "Shift right-click clear",
            description = "Add a Clear Locked Tile option when Shift right-clicking in the scene.",
            position = 6,
            section = sectionDestination
    )
    default boolean shiftClickClearOption()
    {
        return true;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            keyName = "autoClearIdleTicks",
            name = "Auto-clear idle ticks",
            description = "Clear the lock after standing still for this many game ticks with no active destination. Set to 0 to keep locked until arrival, a new destination, or manual clear.",
            position = 7,
            section = sectionDestination
    )
    default int autoClearIdleTicks()
    {
        return 0;
    }

    @ConfigSection(
            name = "Connecting Line",
            description = "Configure the line connecting your true tile to the locked destination",
            position = 2
    )
    String sectionLine = "sectionLine";

    @ConfigItem(
            keyName = "drawConnectingLine",
            name = "Draw connecting line",
            description = "Draw a line from your current true tile to the locked destination tile.",
            position = 0,
            section = sectionLine
    )
    default boolean drawConnectingLine()
    {
        return true;
    }

    @ConfigItem(
            keyName = "lineStyle",
            name = "Line style",
            description = "Style of the connecting line between your true tile and destination.",
            position = 1,
            section = sectionLine
    )
    default ConnectingLineStyle lineStyle()
    {
        return ConnectingLineStyle.DASHED;
    }

    @Alpha
    @ConfigItem(
            keyName = "lineColor",
            name = "Line color",
            description = "Color of the connecting line.",
            position = 2,
            section = sectionLine
    )
    default Color lineColor()
    {
        return new Color(255, 220, 90, 190);
    }

    @ConfigItem(
            keyName = "lineWidth",
            name = "Line width",
            description = "Width of the connecting line in pixels.",
            position = 3,
            section = sectionLine
    )
    default double lineWidth()
    {
        return 2.0;
    }

    @ConfigSection(
            name = "Hovered Tile",
            description = "Configure the highlight for the tile under your mouse cursor",
            position = 3
    )
    String sectionHovered = "sectionHovered";

    @ConfigItem(
            keyName = "highlightHoveredTile",
            name = "Highlight hovered tile",
            description = "Highlight the scene tile currently under your mouse cursor.",
            position = 0,
            section = sectionHovered
    )
    default boolean highlightHoveredTile()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            keyName = "hoveredTileColor",
            name = "Border color",
            description = "Border color of the hovered tile highlight.",
            position = 1,
            section = sectionHovered
    )
    default Color hoveredTileColor()
    {
        return new Color(255, 255, 255, 160);
    }

    @Alpha
    @ConfigItem(
            keyName = "hoveredTileFillColor",
            name = "Fill color",
            description = "Fill color of the hovered tile highlight.",
            position = 2,
            section = sectionHovered
    )
    default Color hoveredTileFillColor()
    {
        return new Color(255, 255, 255, 30);
    }

    @ConfigItem(
            keyName = "hoveredTileBorderWidth",
            name = "Border width",
            description = "Width of the hovered tile border in pixels.",
            position = 3,
            section = sectionHovered
    )
    default double hoveredTileBorderWidth()
    {
        return 1.5;
    }
}
