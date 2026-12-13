package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.util.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Thieving (Corrupted Scavenger) puzzle solver:
 * - Tracks opened Poison chests and Bat chest permanently across the room instance
 * - Detects 4-chest circular clusters so players can open chests without draining run energy
 * - Highlights Food Trough once carried cavern grubs reach the configured deposit threshold
 */
public final class ThievingPuzzleHandler implements CoxRoomHandler
{
    private final Map<WorldPoint, GameObject> allChests = new HashMap<>();
    private final Set<WorldPoint> poisonChests = new HashSet<>();
    private final Set<WorldPoint> batChests = new HashSet<>();
    private final Set<WorldPoint> grubChests = new HashSet<>();

    private GameObject troughObject;
    private NPC scavenger;
    private boolean scavengerAsleep = false;
    private WorldPoint lastInteractedChestTile;

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.THIEVING);
    }

    @Override
    public void reset()
    {
        allChests.clear();
        poisonChests.clear();
        batChests.clear();
        grubChests.clear();
        troughObject = null;
        scavenger = null;
        scavengerAsleep = false;
        lastInteractedChestTile = null;
    }

    public boolean isKnownPoisonChest(WorldPoint wp)
    {
        return wp != null && poisonChests.contains(wp);
    }

    public static Set<WorldPoint> findFourChestClusters(Collection<WorldPoint> chestTiles)
    {
        if (chestTiles == null || chestTiles.size() < 4)
        {
            return Set.of();
        }
        Set<WorldPoint> all = new HashSet<>(chestTiles);
        Set<WorldPoint> clusterMembers = new HashSet<>();
        for (WorldPoint c : all)
        {
            int adj = 0;
            for (WorldPoint other : all)
            {
                if (!other.equals(c) && Math.abs(other.getX() - c.getX()) <= 2 && Math.abs(other.getY() - c.getY()) <= 2)
                {
                    adj++;
                }
            }
            if (adj >= 3)
            {
                clusterMembers.add(c);
            }
        }
        return clusterMembers;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        handleNpc(event.getNpc());
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        handleNpc(event.getNpc());
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        if (event.getNpc() == scavenger)
        {
            scavenger = null;
        }
    }

    private void handleNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        if (npc.getId() == CoxConstants.NPC_SCAVENGER_ACTIVE)
        {
            scavenger = npc;
            scavengerAsleep = false;
        }
        else if (npc.getId() == CoxConstants.NPC_SCAVENGER_SLEEPING)
        {
            scavenger = npc;
            scavengerAsleep = true;
        }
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
        if (id == CoxConstants.OBJ_THIEVING_CHEST_CLOSED || id == CoxConstants.OBJ_THIEVING_CHEST_OPEN)
        {
            allChests.put(obj.getWorldLocation(), obj);
            if (id == CoxConstants.OBJ_THIEVING_CHEST_OPEN)
            {
                Player local = client.getLocalPlayer();
                if (local != null && local.getWorldLocation() != null
                        && local.getWorldLocation().distanceTo(obj.getWorldLocation()) <= 2)
                {
                    lastInteractedChestTile = obj.getWorldLocation();
                }
            }
        }
        else if (id == CoxConstants.OBJ_THIEVING_TROUGH_EMPTY || id == CoxConstants.OBJ_THIEVING_TROUGH_FULL)
        {
            troughObject = obj;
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
        if (obj == troughObject)
        {
            troughObject = null;
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        if (event.getMessage() == null)
        {
            return;
        }
        String clean = Text.removeTags(event.getMessage()).toLowerCase(Locale.ROOT);
        WorldPoint targetChest = resolveClosestRecentChest(client);
        if (targetChest == null)
        {
            return;
        }
        if (clean.contains("poisonous gas") || clean.contains("poison"))
        {
            poisonChests.add(targetChest);
            grubChests.remove(targetChest);
        }
        else if (clean.contains("psykk") || clean.contains("bat"))
        {
            batChests.add(targetChest);
        }
        else if (clean.contains("grubs"))
        {
            grubChests.add(targetChest);
        }
    }

    private WorldPoint resolveClosestRecentChest(Client client)
    {
        if (lastInteractedChestTile != null)
        {
            return lastInteractedChestTile;
        }
        Player local = client != null ? client.getLocalPlayer() : null;
        if (local == null || local.getWorldLocation() == null)
        {
            return null;
        }
        WorldPoint best = null;
        int bestDist = 3;
        for (WorldPoint wp : allChests.keySet())
        {
            int d = wp.distanceTo(local.getWorldLocation());
            if (d <= bestDist)
            {
                bestDist = d;
                best = wp;
            }
        }
        return best;
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        int grubsCarried = inv != null
                ? HelperRunePouchUtil.countItemInContainer(inv, CoxConstants.ITEM_CAVERN_GRUBS)
                : 0;
        boolean shouldDeposit = grubsCarried >= config.thievingDepositGrubsAt();

        if (config.solveThievingPuzzle() && !scavengerAsleep)
        {
            Set<WorldPoint> clusterChests = findFourChestClusters(allChests.keySet());
            for (Map.Entry<WorldPoint, GameObject> entry : allChests.entrySet())
            {
                WorldPoint wp = entry.getKey();
                GameObject chest = entry.getValue();
                if (poisonChests.contains(wp))
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            chest.getLocalLocation(), wp, Color.RED, "POISON", CoxRoomSnapshot.TileKind.DANGER));
                }
                else if (batChests.contains(wp))
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            chest.getLocalLocation(), wp, Color.CYAN, "BATS", CoxRoomSnapshot.TileKind.GUIDE));
                }
                else if (clusterChests.contains(wp))
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            chest.getLocalLocation(), wp, Color.GREEN, "4-CHEST LOOP", CoxRoomSnapshot.TileKind.PUZZLE));
                }
                else if (grubChests.contains(wp))
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            chest.getLocalLocation(), wp, new Color(160, 255, 160), "GRUBS", CoxRoomSnapshot.TileKind.GUIDE));
                }
            }

            if (shouldDeposit && troughObject != null)
            {
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        troughObject.getLocalLocation(),
                        troughObject.getWorldLocation(),
                        Color.YELLOW,
                        "DEPOSIT GRUBS (" + grubsCarried + ")",
                        CoxRoomSnapshot.TileKind.SAFE
                ));
            }
        }

        String instruction = scavengerAsleep
                ? "Corrupted Scavenger full - proceed"
                : (shouldDeposit
                ? "Deposit " + grubsCarried + " cavern grubs in Trough!"
                : "Open chests (4-chest loops save run); avoid red Poison chests");

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Thieving Puzzle")
                .instruction(instruction)
                .combatActive(false)
                .suppressThrall(true)
                .tileHighlights(tiles)
                .hudLines(List.of("Grubs: " + grubsCarried + " | Poison marked: " + poisonChests.size()))
                .build();
    }
}
