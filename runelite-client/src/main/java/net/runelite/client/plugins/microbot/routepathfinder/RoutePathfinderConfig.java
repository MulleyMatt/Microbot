package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

import java.awt.Color;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

@ConfigGroup(RoutePathfinderPlugin.CONFIG_GROUP)
@ConfigInformation("Right-click the World Map and choose 'Draw Path', Shift + right-click a scene tile, "
        + "or right-click your Slayer helmet to route to your current Slayer task. "
        + "Press Cancel Route (default: Ctrl + X) at any time to clear the route. Draw-only: never moves your character.")
public interface RoutePathfinderConfig extends Config
{
    @ConfigItem(
            keyName = "cancelRouteHotkey",
            name = "Cancel route hotkey",
            description = "Cancel the current drawn route and clear the destination marker at any time.",
            position = -1
    )
    default Keybind cancelRouteHotkey()
    {
        return new Keybind(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK);
    }

    @ConfigSection(
            name = "Teleport & Routing",
            description = "Control which teleport sources and routing rules are used",
            position = 0
    )
    String sectionRouting = "sectionRouting";

    @ConfigItem(
            keyName = "teleportMode",
            name = "Teleport source mode",
            description = "Owned + Bank + POH uses inventory, equipment, bank cache, POH, and unlocked networks.<br>"
                    + "All Account Unlocked also includes unlocked diary/quest/skillcapes, spells on any book, and tradeable teleports.<br>"
                    + "Ready Now uses only currently carried items, active spellbook runes, POH, and unlocked networks.",
            position = 0,
            section = sectionRouting
    )
    default RouteTeleportMode teleportMode()
    {
        return RouteTeleportMode.OWNED_AND_UNLOCKED;
    }

    @ConfigItem(
            keyName = "ignoreActiveSpellbook",
            name = "Include other spellbooks",
            description = "In Owned + Bank + POH mode, also suggest teleport spells on other unlocked spellbooks if you have the runes.",
            position = 1,
            section = sectionRouting
    )
    default boolean ignoreActiveSpellbook()
    {
        return false;
    }

    @ConfigItem(
            keyName = "includeConsumableItems",
            name = "Include consumable teleports",
            description = "Allow charged jewellery, tablets, and scrolls. Turn off to use permanent teleports only.",
            position = 2,
            section = sectionRouting
    )
    default boolean includeConsumableItems()
    {
        return true;
    }

    @ConfigItem(
            keyName = "usePoh",
            name = "Use Player-Owned House",
            description = "Include POH teleports detected in Web Walker's PoH Web Config panel.",
            position = 3,
            section = sectionRouting
    )
    default boolean usePoh()
    {
        return true;
    }

    @ConfigItem(
            keyName = "usePortalNexus",
            name = "Use POH Portal Nexus",
            description = "Include Portal Nexus destinations saved in PoH Web Config. Requires Use Player-Owned House.",
            position = 4,
            section = sectionRouting
    )
    default boolean usePortalNexus()
    {
        return true;
    }

    @ConfigItem(
            keyName = "useHomeTeleports",
            name = "Use Home Teleports",
            description = "Include zero-rune Home Teleports (30-minute cooldown).",
            position = 5,
            section = sectionRouting
    )
    default boolean useHomeTeleports()
    {
        return false;
    }

    @ConfigItem(
            keyName = "useMinigameTeleports",
            name = "Use Minigame Teleports",
            description = "Include Grouping / Minigame teleports (20-minute cooldown).",
            position = 6,
            section = sectionRouting
    )
    default boolean useMinigameTeleports()
    {
        return false;
    }

    @ConfigItem(
            keyName = "avoidWilderness",
            name = "Avoid wilderness",
            description = "Route around the Wilderness unless the destination itself is inside the Wilderness.",
            position = 7,
            section = sectionRouting
    )
    default boolean avoidWilderness()
    {
        return true;
    }

    @ConfigItem(
            keyName = "avoidDangerousNpcs",
            name = "Avoid dangerous NPCs",
            description = "Penalize tiles adjacent to aggressive hazard NPCs when a detour exists.",
            position = 8,
            section = sectionRouting
    )
    default boolean avoidDangerousNpcs()
    {
        return true;
    }

    @Range(min = 0, max = 200)
    @ConfigItem(
            keyName = "distanceBeforeUsingTeleport",
            name = "Teleport distance penalty",
            description = "Minimum tile penalty charged to use a teleport so very short walks stay on foot.",
            position = 9,
            section = sectionRouting
    )
    default int distanceBeforeUsingTeleport()
    {
        return 20;
    }

    @Units(Units.TICKS)
    @Range(min = 1, max = 30)
    @ConfigItem(
            keyName = "calculationCutoffTicks",
            name = "Calculation cutoff",
            description = "Stop searching after this many game ticks (0.6s) without progress toward the target.",
            position = 10,
            section = sectionRouting
    )
    default int calculationCutoffTicks()
    {
        return 10;
    }

    @ConfigItem(
            keyName = "enableSceneShiftClick",
            name = "Scene Shift + right-click",
            description = "Add 'Draw Path' to the Shift + right-click menu on game world tiles when the map is closed.",
            position = 11,
            section = sectionRouting
    )
    default boolean enableSceneShiftClick()
    {
        return true;
    }

    @ConfigItem(
            keyName = "enableSlayerHelmMenu",
            name = "Slayer helm task route",
            description = "Add a right-click 'Draw Path' option (and location submenu) on Slayer helmets to navigate to your current Slayer task.",
            position = 12,
            section = sectionRouting
    )
    default boolean enableSlayerHelmMenu()
    {
        return true;
    }

    @ConfigItem(
            keyName = "autoRecalculate",
            name = "Auto-recalculate off-route",
            description = "Automatically re-compute the route if you move or teleport far away from the drawn path.",
            position = 13,
            section = sectionRouting
    )
    default boolean autoRecalculate()
    {
        return true;
    }

    @Range(min = 3, max = 100)
    @ConfigItem(
            keyName = "recalculateDistance",
            name = "Recalculate distance",
            description = "Distance in tiles from the drawn path before auto-recalculation triggers.",
            position = 14,
            section = sectionRouting
    )
    default int recalculateDistance()
    {
        return 12;
    }

    @ConfigItem(
            keyName = "autoClearOnArrival",
            name = "Auto-clear on arrival",
            description = "Clear the route and marker when you arrive near the destination tile.",
            position = 15,
            section = sectionRouting
    )
    default boolean autoClearOnArrival()
    {
        return true;
    }

    @Range(min = 0, max = 20)
    @ConfigItem(
            keyName = "finishDistance",
            name = "Arrival distance",
            description = "Tile distance from the destination at which auto-clear triggers.",
            position = 16,
            section = sectionRouting
    )
    default int finishDistance()
    {
        return 3;
    }

    @ConfigSection(
            name = "Transports & Spirit Trees",
            description = "Enable or disable specific world transport networks and farmed spirit trees",
            position = 1,
            closedByDefault = true
    )
    String sectionTransports = "sectionTransports";

    @ConfigItem(keyName = "useAgilityShortcuts", name = "Agility shortcuts",
            description = "Include agility shortcuts you have the level for.", position = 0, section = sectionTransports)
    default boolean useAgilityShortcuts()
    {
        return true;
    }

    @ConfigItem(keyName = "useGrappleShortcuts", name = "Grapple shortcuts",
            description = "Include crossbow grapple shortcuts.", position = 1, section = sectionTransports)
    default boolean useGrappleShortcuts()
    {
        return false;
    }

    @ConfigItem(keyName = "useBoats", name = "Boats",
            description = "Include small boats.", position = 2, section = sectionTransports)
    default boolean useBoats()
    {
        return true;
    }

    @ConfigItem(keyName = "useCanoes", name = "Canoes",
            description = "Include canoes.", position = 3, section = sectionTransports)
    default boolean useCanoes()
    {
        return true;
    }

    @ConfigItem(keyName = "useCharterShips", name = "Charter ships",
            description = "Include charter ships.", position = 4, section = sectionTransports)
    default boolean useCharterShips()
    {
        return true;
    }

    @ConfigItem(keyName = "useShips", name = "Passenger ships",
            description = "Include passenger ships.", position = 5, section = sectionTransports)
    default boolean useShips()
    {
        return true;
    }

    @ConfigItem(keyName = "useFairyRings", name = "Fairy rings",
            description = "Include fairy rings.", position = 6, section = sectionTransports)
    default boolean useFairyRings()
    {
        return true;
    }

    @ConfigItem(keyName = "useGnomeGliders", name = "Gnome gliders",
            description = "Include gnome gliders.", position = 7, section = sectionTransports)
    default boolean useGnomeGliders()
    {
        return true;
    }

    @ConfigItem(keyName = "useMinecarts", name = "Minecarts",
            description = "Include minecart networks.", position = 8, section = sectionTransports)
    default boolean useMinecarts()
    {
        return true;
    }

    @ConfigItem(keyName = "useSpiritTrees", name = "Spirit trees",
            description = "Include spirit trees.", position = 9, section = sectionTransports)
    default boolean useSpiritTrees()
    {
        return true;
    }

    @ConfigItem(keyName = "useQuetzals", name = "Quetzals",
            description = "Include Varlamore quetzal transport.", position = 10, section = sectionTransports)
    default boolean useQuetzals()
    {
        return true;
    }

    @ConfigItem(keyName = "useTeleportationLevers", name = "Teleport levers",
            description = "Include teleportation levers.", position = 11, section = sectionTransports)
    default boolean useTeleportationLevers()
    {
        return true;
    }

    @ConfigItem(keyName = "useTeleportationPortals", name = "Teleport portals",
            description = "Include teleportation portals.", position = 12, section = sectionTransports)
    default boolean useTeleportationPortals()
    {
        return true;
    }

    @ConfigItem(keyName = "useTeleportationSpells", name = "Teleport spells",
            description = "Include teleportation spells.", position = 13, section = sectionTransports)
    default boolean useTeleportationSpells()
    {
        return true;
    }

    @ConfigItem(keyName = "useMagicCarpets", name = "Magic carpets",
            description = "Include desert magic carpets.", position = 14, section = sectionTransports)
    default boolean useMagicCarpets()
    {
        return true;
    }

    @ConfigItem(keyName = "useMagicMushtrees", name = "Magic mushtrees",
            description = "Include Fossil Island mushtrees.", position = 15, section = sectionTransports)
    default boolean useMagicMushtrees()
    {
        return true;
    }

    @ConfigItem(keyName = "useHotAirBalloons", name = "Hot air balloons",
            description = "Include hot air balloons.", position = 16, section = sectionTransports)
    default boolean useHotAirBalloons()
    {
        return true;
    }

    @ConfigItem(keyName = "useNpcs", name = "NPC transports",
            description = "Include NPC travel dialogues.", position = 17, section = sectionTransports)
    default boolean useNpcs()
    {
        return true;
    }

    @ConfigItem(keyName = "spiritTreeEtceteria", name = "Spirit tree: Etceteria",
            description = "Enable if you have planted a spirit tree at Etceteria.", position = 18, section = sectionTransports)
    default boolean spiritTreeEtceteria()
    {
        return false;
    }

    @ConfigItem(keyName = "spiritTreeBrimhaven", name = "Spirit tree: Brimhaven",
            description = "Enable if you have planted a spirit tree at Brimhaven.", position = 19, section = sectionTransports)
    default boolean spiritTreeBrimhaven()
    {
        return false;
    }

    @ConfigItem(keyName = "spiritTreePortSarim", name = "Spirit tree: Port Sarim",
            description = "Enable if you have planted a spirit tree at Port Sarim.", position = 20, section = sectionTransports)
    default boolean spiritTreePortSarim()
    {
        return false;
    }

    @ConfigItem(keyName = "spiritTreeHosidius", name = "Spirit tree: Hosidius",
            description = "Enable if you have planted a spirit tree at Hosidius.", position = 21, section = sectionTransports)
    default boolean spiritTreeHosidius()
    {
        return false;
    }

    @ConfigItem(keyName = "spiritTreeFarmingGuild", name = "Spirit tree: Farming Guild",
            description = "Enable if you have planted a spirit tree at the Farming Guild.", position = 22, section = sectionTransports)
    default boolean spiritTreeFarmingGuild()
    {
        return false;
    }

    @ConfigSection(
            name = "Display",
            description = "Configure route rendering on scene tiles, minimap, world map, and HUD",
            position = 2
    )
    String sectionDisplay = "sectionDisplay";

    @ConfigItem(keyName = "showRouteHud", name = "Show route HUD",
            description = "Display a compact panel showing remaining tiles, next teleports/transports, and cancel hotkey.",
            position = 0, section = sectionDisplay)
    default boolean showRouteHud()
    {
        return true;
    }

    @ConfigItem(keyName = "drawMap", name = "Draw on world map",
            description = "Draw the calculated route on the World Map.", position = 1, section = sectionDisplay)
    default boolean drawMap()
    {
        return true;
    }

    @ConfigItem(keyName = "drawMinimap", name = "Draw on minimap",
            description = "Draw the calculated route on the minimap.", position = 2, section = sectionDisplay)
    default boolean drawMinimap()
    {
        return true;
    }

    @ConfigItem(keyName = "drawTiles", name = "Draw on scene tiles",
            description = "Draw the calculated route in the 3D game world.", position = 3, section = sectionDisplay)
    default boolean drawTiles()
    {
        return true;
    }

    @ConfigItem(keyName = "hidePassedTiles", name = "Hide passed tiles",
            description = "Hide tiles you have already walked past on the scene and minimap.",
            position = 4, section = sectionDisplay)
    default boolean hidePassedTiles()
    {
        return true;
    }

    @ConfigItem(keyName = "showTransportInfo", name = "Show transport labels",
            description = "Display teleport/transport instructions and source tags on origin tiles.",
            position = 5, section = sectionDisplay)
    default boolean showTransportInfo()
    {
        return true;
    }

    @ConfigItem(keyName = "pathStyle", name = "Path style",
            description = "Render the scene path as tiles, lines, or both.", position = 6, section = sectionDisplay)
    default RoutePathStyle pathStyle()
    {
        return RoutePathStyle.TILES;
    }

    @ConfigItem(keyName = "showTileCounter", name = "Tile counter",
            description = "Display remaining or travelled tile counts along the path.", position = 7, section = sectionDisplay)
    default RouteTileCounter showTileCounter()
    {
        return RouteTileCounter.REMAINING;
    }

    @Range(min = 1, max = 50)
    @ConfigItem(keyName = "tileCounterStep", name = "Tile counter step",
            description = "Number of tiles between displayed tile counter numbers.", position = 8, section = sectionDisplay)
    default int tileCounterStep()
    {
        return 1;
    }

    @ConfigSection(
            name = "Colours",
            description = "Colours for drawn route overlays",
            position = 3,
            closedByDefault = true
    )
    String sectionColours = "sectionColours";

    @Alpha
    @ConfigItem(keyName = "colourPath", name = "Path colour",
            description = "Colour of the completed route.", position = 0, section = sectionColours)
    default Color colourPath()
    {
        return new Color(0, 210, 255, 220);
    }

    @Alpha
    @ConfigItem(keyName = "colourPathCalculating", name = "Calculating colour",
            description = "Colour while the route is still calculating.", position = 1, section = sectionColours)
    default Color colourPathCalculating()
    {
        return new Color(255, 190, 0, 200);
    }

    @Alpha
    @ConfigItem(keyName = "colourTransports", name = "Transport / teleport colour",
            description = "Colour for transport origin tiles and jump lines.", position = 2, section = sectionColours)
    default Color colourTransports()
    {
        return new Color(0, 255, 128, 220);
    }

    @Alpha
    @ConfigItem(keyName = "colourTarget", name = "Destination colour",
            description = "Colour for the marked destination tile.", position = 3, section = sectionColours)
    default Color colourTarget()
    {
        return new Color(255, 80, 120, 230);
    }

    @Alpha
    @ConfigItem(keyName = "colourText", name = "Text colour",
            description = "Colour of tile counter and transport label text.", position = 4, section = sectionColours)
    default Color colourText()
    {
        return Color.WHITE;
    }
}
