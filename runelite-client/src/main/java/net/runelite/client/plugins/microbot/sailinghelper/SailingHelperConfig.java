package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

/**
 * Configuration for the interactive Sailing 1-62 Helper plugin.
 */
@ConfigGroup(SailingHelperConfig.GROUP)
public interface SailingHelperConfig extends Config
{
    String GROUP = "sailinghelper";

    @Getter
    @RequiredArgsConstructor
    enum MidLevelMethod
    {
        TEMPOR_MARLIN("Tempor Tantrum (Marlin)"),
        SUMMER_SHORE_COURIER("Summer Shore Courier (46+)");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum WindMoteMode
    {
        FETID_POOLS_ONLY("Jubbly Fetid Pools Only"),
        FETID_POOLS_AND_HOTSPOTS("Fetid Pools + Route Hotspots"),
        TRIAL_HOTSPOTS_ONLY("Route Hotspots Only"),
        TRIAL_HOTSPOTS_AND_FULL("Route Hotspots + When Full"),
        ALWAYS_WHEN_MOVING("Always When Moving");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum SupplyFilterScope
    {
        CURRENT_MILESTONE("Current / Next Milestone"),
        ALL_REMAINING_1_62("All Remaining 1-62 Supplies");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @ConfigSection(
            name = "Route & Milestones",
            description = "Choose optional leveling branches and milestone overrides",
            position = 0
    )
    String routeSection = "routeSection";

    @ConfigSection(
            name = "Opt-In Micro-Assists",
            description = "Client-thread-safe Sail Trim, Wind Mote release, Jubbly Jive flags & toads, and menu entry swaps",
            position = 1
    )
    String assistsSection = "assistsSection";

    @ConfigSection(
            name = "Overlays",
            description = "Toggle HUD, 3D trial lines, notice board highlights, charting beacons, and shipwrecks",
            position = 2
    )
    String overlaysSection = "overlaysSection";

    @ConfigSection(
            name = "Bank & GE Filters",
            description = "1-click Bank and Grand Exchange supply filter settings",
            position = 3
    )
    String supplySection = "supplySection";

    @ConfigSection(
            name = "Alerts & Sound",
            description = "Audio and restrained screen pulse alerts",
            position = 4
    )
    String alertsSection = "alertsSection";

    // --- Route & Milestones ---

    @ConfigItem(
            keyName = "midLevelMethod",
            name = "46-55 Method",
            description = "Method recommended between mid-level quests (Crab Quest, Troubled Tortugans, The Red Reef)",
            section = routeSection,
            position = 0
    )
    default MidLevelMethod midLevelMethod()
    {
        return MidLevelMethod.TEMPOR_MARLIN;
    }

    @ConfigItem(
            keyName = "salvage53To55Break",
            name = "53-55 Large Salvage Break",
            description = "Switch recommendation at 53-55 Sailing to low-effort Large Shipwreck Salvaging (~30k XP/hr)",
            section = routeSection,
            position = 1
    )
    default boolean salvage53To55Break()
    {
        return false;
    }

    @ConfigItem(
            keyName = "includeBarrelStandKegStep",
            name = "Include Whirlpool Keg Step",
            description = "Recommend building the Keg + 25 Whirlpool Surprise brews after Tempor Tantrum Shark",
            section = routeSection,
            position = 2
    )
    default boolean includeBarrelStandKegStep()
    {
        return true;
    }

    @ConfigItem(
            keyName = "skipWindCatcherStep",
            name = "Skip Wind Catcher Step",
            description = "Override if you already built a Wind Catcher on your Skiff and have not boarded it yet",
            section = routeSection,
            position = 3
    )
    default boolean skipWindCatcherStep()
    {
        return false;
    }

    @ConfigItem(
            keyName = "buyFinishedTeakHullParts",
            name = "GE: Buy Teak Hull Parts",
            description = "Search for 10x Teak hull parts instead of 50x Teak plank in the GE supply filter",
            section = routeSection,
            position = 4
    )
    default boolean buyFinishedTeakHullParts()
    {
        return false;
    }

    @ConfigItem(
            keyName = "jubblyLap2SupplyShortcut",
            name = "Jubbly Marlin Lap 2 Shortcut",
            description = "Use the Wiki Alternate direct boost shortcut across the pools from (2274, 3005) to the Supply Boat when arriving with 2 Wind Motes",
            section = routeSection,
            position = 5
    )
    default boolean jubblyLap2SupplyShortcut()
    {
        return false;
    }

    // --- Opt-In Micro-Assists ---

    @ConfigItem(
            keyName = "autoTrimSails",
            name = "Auto-Trim Sails",
            description = "Automatically trim sails via client-thread-safe CC_OP / object invoke when a wind gust appears",
            section = assistsSection,
            position = 0
    )
    default boolean autoTrimSails()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoReleaseWindMote",
            name = "Auto-Release Wind Mote",
            description = "Automatically release stored Wind Motes before green Fetid Pools and Wiki route boost/rapid hotspots in Jubbly Jive (or per Wind Mote Timing)",
            section = assistsSection,
            position = 1
    )
    default boolean autoReleaseWindMote()
    {
        return true;
    }

    @ConfigItem(
            keyName = "windMoteMode",
            name = "Wind Mote Timing",
            description = "When to auto-release stored Wind Motes while moving forward (default: before green Fetid Pools and Wiki route boost/rapid hotspots)",
            section = assistsSection,
            position = 2
    )
    default WindMoteMode windMoteMode()
    {
        return WindMoteMode.FETID_POOLS_AND_HOTSPOTS;
    }

    @Range(min = 1, max = 8)
    @ConfigItem(
            keyName = "fetidPoolLookaheadTiles",
            name = "Fetid Pool Lookahead (tiles)",
            description = "How many tiles ahead of your boat center to trigger Release-mote before entering a green Fetid Pool",
            section = assistsSection,
            position = 3
    )
    default int fetidPoolLookaheadTiles()
    {
        return SailingFetidPoolDetector.DEFAULT_LOOKAHEAD_TILES;
    }

    @ConfigItem(
            keyName = "autoStopNavigatingInDock",
            name = "Auto Stop-Navigating at Dock",
            description = "Automatically click Stop-navigating on the helm when sailing into a port's dock buoys after being at sea",
            section = assistsSection,
            position = 4
    )
    default boolean autoStopNavigatingInDock()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoClickJubblyFlagsAndToads",
            name = "Auto-Click Jubbly Flags & Toads",
            description = "Automatically click active Jubbly Jive colored flags (Launch-toad-at) and the Toad Supply boat (Collect-from) as you sail past",
            section = assistsSection,
            position = 5
    )
    default boolean autoClickJubblyFlagsAndToads()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableMenuSwaps",
            name = "Left-Click Menu Swaps",
            description = "Swap Customise (Junior Jim), Recover (Soraya), Start-trial (Ralph/Gurtob), Trim, and Release-mote to left-click",
            section = assistsSection,
            position = 6
    )
    default boolean enableMenuSwaps()
    {
        return true;
    }

    // --- Overlays ---

    @ConfigItem(
            keyName = "showHudOverlay",
            name = "Show HUD Panel",
            description = "Display the 1-62 route progress, XP/hr, checklist, and missing supplies panel",
            section = overlaysSection,
            position = 0
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showTrialRouteOverlay",
            name = "Show Trial Course Lines",
            description = "Draw 3D waypoints, rum/toad boats, next toad pillar, and Wind Mote hotspots in Barracuda Trials",
            section = overlaysSection,
            position = 1
    )
    default boolean showTrialRouteOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSceneHighlights",
            name = "Show Scene Highlights",
            description = "Highlight target NPCs, Shipyard schematics/workbench, port notice boards, ledger tables, and sails",
            section = overlaysSection,
            position = 2
    )
    default boolean showSceneHighlights()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showChartingBeacons",
            name = "Show Sea Charting Beacons",
            description = "Show nearby uncompleted on-route Sea Charting beacons in Phases 1-2",
            section = overlaysSection,
            position = 3
    )
    default boolean showChartingBeacons()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showNoticeBoardHighlights",
            name = "Highlight Port Task Board",
            description = "Highlight recommended 2x Retrieval and paired courier tasks on the Port Task Board UI",
            section = overlaysSection,
            position = 4
    )
    default boolean showNoticeBoardHighlights()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showLargeShipwrecks",
            name = "Show Large Shipwrecks (53-55)",
            description = "Highlight active and stump Large Shipwreck 15x15 salvage areas",
            section = overlaysSection,
            position = 5
    )
    default boolean showLargeShipwrecks()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showInventoryHighlights",
            name = "Show Inventory & Sidepanel Highlights",
            description = "Highlight Spyglass/Crowbar/Current Duck near charting spots and Sail Trim / Wind Mote buttons",
            section = overlaysSection,
            position = 6
    )
    default boolean showInventoryHighlights()
    {
        return true;
    }

    @ConfigItem(
            keyName = "compactTrialHud",
            name = "Compact Trial HUD",
            description = "Show a compact racing-only HUD during Barracuda Trials and hide the full 1-62 checklist and supply list until the trial ends",
            section = overlaysSection,
            position = 7
    )
    default boolean compactTrialHud()
    {
        return true;
    }

    // --- Bank & GE Filters ---

    @ConfigItem(
            keyName = "enableBankFilter",
            name = "Enable Bank Filter Button",
            description = "Add a 1-click Sailing 1-62 missing supplies filter button to the Bank header",
            section = supplySection,
            position = 0
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoFilterBankOnOpen",
            name = "Auto-Filter Bank on Open",
            description = "Automatically activate the Sailing 1-62 filter when opening the bank with missing supplies",
            section = supplySection,
            position = 1
    )
    default boolean autoFilterBankOnOpen()
    {
        return false;
    }

    @ConfigItem(
            keyName = "enableGeFilter",
            name = "Enable GE Search Filter",
            description = "Add a 1-click Sailing 1-62 missing supplies filter button to the Grand Exchange search bar",
            section = supplySection,
            position = 2
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = "supplyFilterScope",
            name = "Filter Scope",
            description = "Scope Bank/GE filters to your current/next milestone or all remaining 1-62 Shipyard supplies",
            section = supplySection,
            position = 3
    )
    default SupplyFilterScope supplyFilterScope()
    {
        return SupplyFilterScope.CURRENT_MILESTONE;
    }

    // --- Alerts & Sound ---

    @ConfigItem(
            keyName = "enableScreenFlash",
            name = "Enable Screen Pulse Alerts",
            description = "Show a gentle screen pulse on manual wind gusts or when entering Tempor Tantrum with crewmates",
            section = alertsSection,
            position = 0
    )
    default boolean enableScreenFlash()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableSoundAlerts",
            name = "Enable Sound Alerts",
            description = "Play Rs2SoundAlert chimes on milestone transitions and un-trimmed wind gusts",
            section = alertsSection,
            position = 1
    )
    default boolean enableSoundAlerts()
    {
        return true;
    }

    @Range(min = 1, max = 100)
    @ConfigItem(
            keyName = "alertVolume",
            name = "Alert Volume",
            description = "Volume percentage for Rs2SoundAlert chimes (1-100)",
            section = alertsSection,
            position = 2
    )
    default int alertVolume()
    {
        return 70;
    }
}
