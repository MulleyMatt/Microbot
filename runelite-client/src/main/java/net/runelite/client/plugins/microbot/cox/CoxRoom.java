package net.runelite.client.plugins.microbot.cox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.InstanceTemplates;

import java.util.List;

/**
 * Enumerates Chambers of Xeric rooms, template mappings, room categories,
 * and the fixed Challenge Mode room progression.
 */
@Getter
@RequiredArgsConstructor
public enum CoxRoom
{
    LOBBY("Lobby / Start", true, false, false, true),
    SCAVENGERS("Scavengers", true, false, false, true),
    FARMING("Farming", true, false, false, true),
    END("End / Reward", true, false, false, false),

    TEKTON("Tekton", true, true, false, false),
    CRABS("Crabs", true, false, true, false),
    ICE_DEMON("Ice Demon", true, false, true, false),
    SHAMANS("Shamans", true, true, false, false),
    VANGUARDS("Vanguards", true, true, false, false),
    THIEVING("Thieving", true, false, true, false),
    VESPULA("Vespula", true, true, false, false),
    TIGHTROPE("Tightrope", true, false, true, false),
    GUARDIANS("Guardians", true, true, false, false),
    VASA("Vasa Nistirio", true, true, false, false),
    MYSTICS("Skeletal Mystics", true, true, false, false),
    MUTTADILES("Muttadiles", true, true, false, false),
    OLM("Great Olm", true, true, false, false);

    public static final List<CoxRoom> CHALLENGE_MODE_ORDER = List.of(
            TEKTON,
            CRABS,
            ICE_DEMON,
            SHAMANS,
            VANGUARDS,
            THIEVING,
            VESPULA,
            TIGHTROPE,
            GUARDIANS,
            VASA,
            MYSTICS,
            MUTTADILES,
            OLM
    );

    private final String displayName;
    private final boolean insideRaid;
    private final boolean combatRoom;
    private final boolean puzzleRoom;
    private final boolean prepRoom;

    public static CoxRoom fromRegionId(int regionId)
    {
        if (regionId == CoxConstants.REGION_OLM)
        {
            return OLM;
        }
        return null;
    }

    public static CoxRoom fromInstanceTemplate(InstanceTemplates template)
    {
        if (template == null)
        {
            return null;
        }
        switch (template)
        {
            case RAIDS_LOBBY:
            case RAIDS_START:
                return LOBBY;
            case RAIDS_END:
                return END;
            case RAIDS_SCAVENGERS:
            case RAIDS_SCAVENGERS2:
                return SCAVENGERS;
            case RAIDS_FARMING:
            case RAIDS_FARMING2:
                return FARMING;
            case RAIDS_TEKTON:
                return TEKTON;
            case RAIDS_CRABS:
                return CRABS;
            case RAIDS_ICE_DEMON:
                return ICE_DEMON;
            case RAIDS_SHAMANS:
                return SHAMANS;
            case RAIDS_VANGUARDS:
                return VANGUARDS;
            case RAIDS_THIEVING:
                return THIEVING;
            case RAIDS_VESPULA:
                return VESPULA;
            case RAIDS_TIGHTROPE:
                return TIGHTROPE;
            case RAIDS_GUARDIANS:
                return GUARDIANS;
            case RAIDS_VASA:
                return VASA;
            case RAIDS_MYSTICS:
                return MYSTICS;
            case RAIDS_MUTTADILES:
                return MUTTADILES;
            default:
                return null;
        }
    }
}
