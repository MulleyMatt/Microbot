package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Handles Lobby, Scavengers, Farming, and End/Reward rooms:
 * - Highlights Storage Units, Farming Patches, Gourd Trees, Energy Pools, and Reward Chest
 * - Displays Challenge Mode room progression when active
 */
public final class PrepRoomHandler implements CoxRoomHandler
{
    private final Set<GameObject> storageUnits = new HashSet<>();
    private final Set<GameObject> farmingPatches = new HashSet<>();
    private final Set<GameObject> gourdTrees = new HashSet<>();
    private final Set<GameObject> energyPools = new HashSet<>();
    private GameObject rewardChest;

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.LOBBY, CoxRoom.SCAVENGERS, CoxRoom.FARMING, CoxRoom.END);
    }

    @Override
    public void reset()
    {
        storageUnits.clear();
        farmingPatches.clear();
        gourdTrees.clear();
        energyPools.clear();
        rewardChest = null;
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (CoxConstants.STORAGE_UNIT_OBJ_IDS.contains(id))
        {
            storageUnits.add(obj);
        }
        else if (id == CoxConstants.OBJ_FARMING_PATCH_EMPTY || CoxConstants.FARMING_PATCH_READY_IDS.contains(id))
        {
            farmingPatches.add(obj);
        }
        else if (id == CoxConstants.OBJ_GOURD_TREE)
        {
            gourdTrees.add(obj);
        }
        else if (id == CoxConstants.OBJ_ENERGY_POOL)
        {
            energyPools.add(obj);
        }
        else if (id == CoxConstants.OBJ_REWARD_CHEST)
        {
            rewardChest = obj;
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        storageUnits.remove(obj);
        farmingPatches.remove(obj);
        gourdTrees.remove(obj);
        energyPools.remove(obj);
        if (obj == rewardChest)
        {
            rewardChest = null;
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        if (activeRoom == CoxRoom.FARMING)
        {
            for (GameObject patch : farmingPatches)
            {
                if (patch != null)
                {
                    boolean ready = CoxConstants.FARMING_PATCH_READY_IDS.contains(patch.getId());
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            patch.getLocalLocation(), patch.getWorldLocation(),
                            ready ? Color.GREEN : Color.CYAN,
                            ready ? "HARVEST HERBS" : "PLANT SEEDS",
                            CoxRoomSnapshot.TileKind.GUIDE));
                }
            }
            for (GameObject gourd : gourdTrees)
            {
                if (gourd != null)
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            gourd.getLocalLocation(), gourd.getWorldLocation(),
                            Color.YELLOW, "GOURD VIALS", CoxRoomSnapshot.TileKind.GUIDE));
                }
            }
        }
        for (GameObject storage : storageUnits)
        {
            if (storage != null)
            {
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        storage.getLocalLocation(), storage.getWorldLocation(),
                        Color.CYAN, "STORAGE", CoxRoomSnapshot.TileKind.GUIDE));
            }
        }
        for (GameObject pool : energyPools)
        {
            if (pool != null)
            {
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        pool.getLocalLocation(), pool.getWorldLocation(),
                        Color.GREEN, "ENERGY POOL", CoxRoomSnapshot.TileKind.SAFE));
            }
        }
        if (activeRoom == CoxRoom.END && rewardChest != null)
        {
            tiles.add(new CoxRoomSnapshot.TileHighlight(
                    rewardChest.getLocalLocation(), rewardChest.getWorldLocation(),
                    Color.YELLOW, "REWARD CHEST", CoxRoomSnapshot.TileKind.SAFE));
        }

        String instruction;
        switch (activeRoom)
        {
            case FARMING:
                instruction = "Plant/harvest Buchu, Golpar & Noxifer; brew Aids, Revits, Overloads";
                break;
            case SCAVENGERS:
                instruction = "Kill Scavengers for planks, seeds, and secondary Herblore drops";
                break;
            case END:
                instruction = "Great Olm defeated! Claim loot from Reward Chest";
                break;
            case LOBBY:
            default:
                instruction = "Prep supplies or enter the Chambers";
                break;
        }

        List<String> hudLines = new ArrayList<>();
        boolean cm = client.getVarbitValue(CoxConstants.VARBIT_CHALLENGE_MODE) == 1 || config.raidMode().isChallengeMode();
        if (cm)
        {
            hudLines.add("CM Order: Tekton -> Crabs -> Ice -> Shamans -> Vangs -> Thiev -> Vesp -> Rope -> Guard -> Vasa -> Mystics -> Mutta -> Olm");
        }

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(activeRoom.getDisplayName())
                .instruction(instruction)
                .combatActive(false)
                .tileHighlights(tiles)
                .hudLines(hudLines)
                .build();
    }
}
