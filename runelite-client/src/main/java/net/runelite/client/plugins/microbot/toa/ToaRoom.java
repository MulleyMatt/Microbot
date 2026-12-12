package net.runelite.client.plugins.microbot.toa;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Canonical Tombs of Amascut map regions and room categories.
 */
@Getter
@RequiredArgsConstructor
public enum ToaRoom
{
    LOBBY(13454, "Lobby", RoomType.LOBBY),
    NEXUS(14160, "Nexus", RoomType.LOBBY),
    CRONDIS(15698, "Path of Crondis", RoomType.PUZZLE),
    ZEBAK(15700, "Zebak", RoomType.BOSS),
    SCABARAS(14162, "Path of Scabaras", RoomType.PUZZLE),
    KEPHRI(14164, "Kephri", RoomType.BOSS),
    APMEKEN(15186, "Path of Apmeken", RoomType.PUZZLE),
    BABA(15188, "Ba-Ba", RoomType.BOSS),
    HET(14674, "Path of Het", RoomType.PUZZLE),
    AKKHA(14676, "Akkha", RoomType.BOSS),
    WARDENS_P1_P2(15184, "Wardens (P1/P2)", RoomType.BOSS),
    WARDENS_P3_P4(15696, "Wardens (P3/P4)", RoomType.BOSS),
    TOMB(14672, "Osmumten's Vault", RoomType.LOBBY);

    public enum RoomType
    {
        LOBBY,
        PUZZLE,
        BOSS
    }

    private final int regionId;
    private final String displayName;
    private final RoomType roomType;

    public boolean isInsideRaid()
    {
        return this != LOBBY;
    }

    public boolean isBossRoom()
    {
        return roomType == RoomType.BOSS;
    }

    public boolean isPuzzleRoom()
    {
        return roomType == RoomType.PUZZLE;
    }

    public static ToaRoom fromRegionId(int regionId)
    {
        for (ToaRoom room : values())
        {
            if (room.regionId == regionId)
            {
                return room;
            }
        }
        return null;
    }

    @Override
    public String toString()
    {
        return displayName;
    }
}
