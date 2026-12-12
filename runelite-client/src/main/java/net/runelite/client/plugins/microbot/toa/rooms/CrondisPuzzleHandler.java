package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaConstants;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Path of Crondis helper: highlights active waterfalls, Palm of Resourcefulness,
 * poison clouds, spear traps, and spawning crocodiles (with Protect from Melee if close).
 */
public final class CrondisPuzzleHandler implements ToaRoomHandler
{
    private final Map<LocalPoint, GameObject> activeWaterfalls = new HashMap<>();
    private final Map<LocalPoint, GameObject> activePoisonTiles = new HashMap<>();
    private final Map<LocalPoint, GameObject> activeSpearTraps = new HashMap<>();
    private final Set<NPC> crocodiles = new HashSet<>();
    private NPC palmTree;

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.CRONDIS);
    }

    @Override
    public void reset()
    {
        activeWaterfalls.clear();
        activePoisonTiles.clear();
        activeSpearTraps.clear();
        crocodiles.clear();
        palmTree = null;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (ToaConstants.CRONDIS_PALM_NPC_IDS.contains(npc.getId()))
        {
            palmTree = npc;
        }
        else if (npc.getId() == ToaConstants.NPC_CRONDIS_CROCODILE)
        {
            crocodiles.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        crocodiles.remove(event.getNpc());
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        LocalPoint lp = obj.getLocalLocation();
        if (id == ObjectID.TOA_CRONDIS_WATER_SOURCE)
        {
            activeWaterfalls.put(lp, obj);
        }
        else if (id == ObjectID.TOA_CRONDIS_WATER_SOURCE_EMPTY)
        {
            activeWaterfalls.remove(lp);
        }
        else if (id == ObjectID.TOA_CRONDIS_POISON_TILE
                || id == ObjectID.TOA_CRONDIS_POISON_TILE_RECOL01
                || id == ObjectID.TOA_CRONDIS_POISON_TILE_RECOL02)
        {
            activePoisonTiles.put(lp, obj);
        }
        else if (id == ObjectID.TOA_CRONDIS_POISON_TILE_INACTIVE)
        {
            activePoisonTiles.remove(lp);
        }
        else if (id == ObjectID.TOA_CRONDIS_ROW_TRAP_FIRE)
        {
            activeSpearTraps.put(lp, obj);
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        LocalPoint lp = event.getGameObject().getLocalLocation();
        int id = event.getGameObject().getId();
        if (id == ObjectID.TOA_CRONDIS_WATER_SOURCE)
        {
            activeWaterfalls.remove(lp);
        }
        else if (id == ObjectID.TOA_CRONDIS_ROW_TRAP_FIRE)
        {
            activeSpearTraps.remove(lp);
        }
        else if (id == ObjectID.TOA_CRONDIS_POISON_TILE
                || id == ObjectID.TOA_CRONDIS_POISON_TILE_RECOL01
                || id == ObjectID.TOA_CRONDIS_POISON_TILE_RECOL02)
        {
            activePoisonTiles.remove(lp);
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        if (activeWaterfalls.isEmpty() && client.getTopLevelWorldView() != null)
        {
            WorldView wv = client.getTopLevelWorldView();
            Tile[][] tiles = wv.getScene().getTiles()[wv.getPlane()];
            for (Tile[] col : tiles)
            {
                for (Tile t : col)
                {
                    if (t == null)
                    {
                        continue;
                    }
                    for (GameObject obj : t.getGameObjects())
                    {
                        if (obj != null && obj.getId() == ObjectID.TOA_CRONDIS_WATER_SOURCE)
                        {
                            activeWaterfalls.put(obj.getLocalLocation(), obj);
                        }
                    }
                }
            }
        }
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        if (config.showCrondisGuide())
        {
            for (LocalPoint lp : activeWaterfalls.keySet())
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.GREEN, "FILL", ToaRoomSnapshot.TileKind.GUIDE));
            }
            for (LocalPoint lp : activePoisonTiles.keySet())
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.RED, "POISON", ToaRoomSnapshot.TileKind.DANGER));
            }
            for (LocalPoint lp : activeSpearTraps.keySet())
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, new Color(255, 90, 20), "TRAP", ToaRoomSnapshot.TileKind.DANGER));
            }
            if (palmTree != null && !palmTree.isDead())
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(palmTree, Color.CYAN, "WATER PALM", true, 0));
            }
        }

        boolean crocThreat = false;
        WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
        for (NPC croc : crocodiles)
        {
            if (croc == null || croc.isDead())
            {
                continue;
            }
            npcs.add(new ToaRoomSnapshot.NpcHighlight(croc, Color.ORANGE, "CROC", true, 0));
            if (playerWp != null && croc.getWorldLocation() != null
                    && croc.getWorldLocation().distanceTo(playerWp) <= 5)
            {
                crocThreat = true;
            }
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Path of Crondis")
                .instruction("Fill containers at green waterfalls -> Water Palm")
                .combatActive(crocThreat)
                .requiredOverhead(crocThreat ? Prayer.PROTECT_FROM_MELEE : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .build();
    }
}
