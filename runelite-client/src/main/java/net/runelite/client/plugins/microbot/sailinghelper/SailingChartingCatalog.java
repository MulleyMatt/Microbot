package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Curated catalog of on-route Sea Charting spots for Phases 1-2 (Pandemonium, Port Sarim,
 * Draynor, Wizards' Tower, Musa Point, Catherby, Brimhaven) with completion varbit checks.
 */
public final class SailingChartingCatalog
{
    public enum ChartingKind
    {
        INSPECT,
        SPYGLASS,
        CRATE,
        CURRENT
    }

    @Value
    public static class ChartingSpot
    {
        String shortLabel;
        String description;
        ChartingKind kind;
        WorldPoint location;
        int minSailingLevel;
        int completeVarbitId;
        boolean requiresRaft;
        int phaseTag;
    }

    public static final List<ChartingSpot> ON_ROUTE_SPOTS = Collections.unmodifiableList(Arrays.asList(
            // Phase 1: Pandemonium, Bay of Sarim (Draynor / Wizards' Tower / Port Sarim), Lumbridge Basin
            new ChartingSpot("Pandemonium Cave View", "Spyglass Pandemonium from cave entrance", ChartingKind.SPYGLASS,
                    new WorldPoint(3045, 2995, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_THE_PANDEMONIUM_COMPLETE, false, 1),
            new ChartingSpot("Crashed Glider", "Inspect crashed glider south of Karamja Shipyard", ChartingKind.INSPECT,
                    new WorldPoint(2987, 3010, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_GLIDER_KHARIDIAN_SEA_COMPLETE, false, 1),
            new ChartingSpot("Pandemonium II Wreck", "Inspect wreck west of Pandemonium", ChartingKind.INSPECT,
                    new WorldPoint(2973, 2994, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_PANDEMONIUM_2_COMPLETE, false, 1),
            new ChartingSpot("Pandemonium III Wreck", "Inspect wreck west of Kharidian Bandit Camp", ChartingKind.INSPECT,
                    new WorldPoint(3143, 2979, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_PANDEMONIUM_3_COMPLETE, false, 1),
            new ChartingSpot("Wizards' Tower View", "Spyglass Wizards' Tower from the north", ChartingKind.SPYGLASS,
                    new WorldPoint(3104, 3181, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_WIZARDS_TOWER_COMPLETE, false, 1),
            new ChartingSpot("NE Wizards' Tower Wreck", "Inspect Grandyozenaym wreck NE of Wizards' Tower", ChartingKind.INSPECT,
                    new WorldPoint(3126, 3202, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_ROWBOAT_BAY_OF_SARIM_COMPLETE, false, 1),
            new ChartingSpot("Draynor Rocks", "Inspect treacherous rock formation near Draynor Village", ChartingKind.INSPECT,
                    new WorldPoint(3079, 3231, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_ROCK_BAY_OF_SARIM_COMPLETE, false, 1),
            new ChartingSpot("Port Sarim Task Board", "Look at Port Sarim Port Task Board", ChartingKind.INSPECT,
                    new WorldPoint(3030, 3198, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_BOARD_PORT_SARIM_COMPLETE, false, 1),
            new ChartingSpot("Port Sarim Salvage", "Interact with Port Sarim salvaging station", ChartingKind.INSPECT,
                    new WorldPoint(3029, 3207, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_SALVAGE_STATION_PORT_SARIM_COMPLETE, false, 1),
            new ChartingSpot("Lum Lagoon Crate (Raft)", "Sample crate in Lum Lagoon (Raft only, 5 dmg)", ChartingKind.CRATE,
                    new WorldPoint(3277, 3135, 0), 12, VarbitID.SAILING_CHARTING_DRINK_CRATE_SORODAMIN_BRU_COMPLETE, true, 1),

            // Phase 2: Mudskipper Sound, Rimmington Strait, Catherby Bay, Brimhaven Passage
            new ChartingSpot("Pandemonium Crate", "Sample sealed crate near Pandemonium", ChartingKind.CRATE,
                    new WorldPoint(3013, 2998, 0), 12, VarbitID.SAILING_CHARTING_DRINK_CRATE_PRYING_TIMES_COMPLETE, false, 2),
            new ChartingSpot("Mudskipper Crate", "Sample sealed crate near Mudskipper Point", ChartingKind.CRATE,
                    new WorldPoint(2994, 3134, 0), 12, VarbitID.SAILING_CHARTING_DRINK_CRATE_SMUGGLED_RUM_COMPLETE, false, 2),
            new ChartingSpot("Salty Grouper Wreck", "Inspect wreck SW of Tutorial Island", ChartingKind.INSPECT,
                    new WorldPoint(3054, 3051, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_ROWBOAT_MUDSKIPPER_SOUND_COMPLETE, false, 2),
            new ChartingSpot("Shipyard Spyglass", "Spyglass Karamja Shipyard from the east", ChartingKind.SPYGLASS,
                    new WorldPoint(3008, 3049, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_SHIPYARD_COMPLETE, false, 2),
            new ChartingSpot("Musa Point Tablet", "Inspect stone tablet SE of Musa Point", ChartingKind.INSPECT,
                    new WorldPoint(2944, 3138, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_CRUNCH_POSTER_COMPLETE, false, 2),
            new ChartingSpot("Karamja Volcano View", "Spyglass Karamja Volcano from the north", ChartingKind.SPYGLASS,
                    new WorldPoint(2839, 3210, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_KARAMJA_VOLCANO_COMPLETE, false, 2),
            new ChartingSpot("Crandor Dragon Sign", "Inspect dragon warning east of Crandor", ChartingKind.INSPECT,
                    new WorldPoint(2873, 3260, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_DRAGON_STATUE_RIMMINGTON_STRAIT_COMPLETE, false, 2),
            new ChartingSpot("Crafting Guild Rocks", "Inspect rocks west of Crafting Guild", ChartingKind.INSPECT,
                    new WorldPoint(2905, 3281, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_ROCK_RIMMINGTON_STRAIT_COMPLETE, false, 2),
            new ChartingSpot("Entrana Crate", "Sample sealed crate near Entrana", ChartingKind.CRATE,
                    new WorldPoint(2869, 3378, 0), 12, VarbitID.SAILING_CHARTING_DRINK_CRATE_MARROW_WINE_COMPLETE, false, 2),
            new ChartingSpot("Keep le Faye View", "Spyglass Keep le Faye from the east", ChartingKind.SPYGLASS,
                    new WorldPoint(2784, 3401, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_KEEP_LE_FAYE_COMPLETE, false, 2),
            new ChartingSpot("Megashrimp Evidence", "Inspect megashrimp activity east of Legends' Guild", ChartingKind.INSPECT,
                    new WorldPoint(2760, 3364, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_MEGASHRIMP_CATHERBY_BAY_COMPLETE, false, 2),
            new ChartingSpot("Fishing Platform View", "Spyglass Fishing Platform from the south", ChartingKind.SPYGLASS,
                    new WorldPoint(2779, 3265, 0), 1, VarbitID.SAILING_CHARTING_SPYGLASS_FISHING_PLATFORM_COMPLETE, false, 2),
            new ChartingSpot("Shelled Snail Wreck", "Inspect Shelled Snail east of Witchaven", ChartingKind.INSPECT,
                    new WorldPoint(2741, 3270, 0), 1, VarbitID.SAILING_CHARTING_GENERIC_WRECK_BRIMHAVEN_PASSAGE_COMPLETE, false, 2),
            new ChartingSpot("Bay of Sarim Current", "Release Current Duck south of small island", ChartingKind.CURRENT,
                    new WorldPoint(3082, 3201, 0), 22, VarbitID.SAILING_CHARTING_CURRENT_DUCK_FAIRY_RING_COMPLETE, false, 2),
            new ChartingSpot("Musa Point Current", "Release Current Duck at River Amja mouth", ChartingKind.CURRENT,
                    new WorldPoint(2890, 3121, 0), 22, VarbitID.SAILING_CHARTING_CURRENT_DUCK_MUSA_POINT_COMPLETE, false, 2),
            new ChartingSpot("Brimhaven Current", "Release Current Duck SE of Ardougne Zoo", ChartingKind.CURRENT,
                    new WorldPoint(2648, 3244, 0), 22, VarbitID.SAILING_CHARTING_CURRENT_DUCK_BRIMHAVEN_PASSAGE_COMPLETE, false, 2)
    ));

    private SailingChartingCatalog()
    {
    }

    public static List<ChartingSpot> getActiveUncompletedSpots(
            Client client,
            int sailingLevel,
            boolean hasCrowbar,
            boolean hasCurrentDuck)
    {
        if (client == null)
        {
            return Collections.emptyList();
        }
        List<ChartingSpot> result = new ArrayList<>();
        for (ChartingSpot spot : ON_ROUTE_SPOTS)
        {
            if (!isSpotEligible(spot, sailingLevel, hasCrowbar, hasCurrentDuck))
            {
                continue;
            }
            if (safeVarbit(client, spot.getCompleteVarbitId()) == 0)
            {
                result.add(spot);
            }
        }
        return result;
    }

    public static boolean isSpotEligible(
            ChartingSpot spot,
            int sailingLevel,
            boolean hasCrowbar,
            boolean hasCurrentDuck)
    {
        if (spot == null || sailingLevel < spot.getMinSailingLevel())
        {
            return false;
        }
        if (spot.getKind() == ChartingKind.CRATE && !hasCrowbar)
        {
            return false;
        }
        if (spot.getKind() == ChartingKind.CURRENT && !hasCurrentDuck)
        {
            return false;
        }
        return true;
    }

    private static int safeVarbit(Client client, int varbitId)
    {
        try
        {
            return client.getVarbitValue(varbitId);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }
}
