package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.plugins.microbot.cox.CoxCombatStyle;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Jewelled Crabs puzzle solver:
 * - Maps Black/Cyan/Magenta/Yellow crystals to required orb color and attack style
 * - Tracks crab stun durations scaled by party size (55t solo, 35t 2-3, 25t 4-5, 15t 6+)
 * - Highlights moving energy orbs as hazards and recommends Protect from Melee within 3 tiles
 */
public final class CrabsPuzzleHandler implements CoxRoomHandler
{
    private final Set<NPC> crabs = new HashSet<>();
    private final Set<NPC> orbs = new HashSet<>();
    private final Map<LocalPoint, GameObject> crystals = new HashMap<>();
    private final Map<NPC, Integer> crabStunUntilTick = new HashMap<>();

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.CRABS);
    }

    @Override
    public void reset()
    {
        crabs.clear();
        orbs.clear();
        crystals.clear();
        crabStunUntilTick.clear();
    }

    public static CoxCombatStyle requiredStyleForCrystal(int objectId)
    {
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_CYAN)
        {
            return CoxCombatStyle.MELEE;
        }
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_MAGENTA)
        {
            return CoxCombatStyle.RANGED;
        }
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_YELLOW)
        {
            return CoxCombatStyle.MAGIC;
        }
        return null;
    }

    public static String labelForCrystal(int objectId)
    {
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_CYAN)
        {
            return "MELEE (RED ORB)";
        }
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_MAGENTA)
        {
            return "RANGED (GREEN ORB)";
        }
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_YELLOW)
        {
            return "MAGE (BLUE ORB)";
        }
        if (objectId == CoxConstants.OBJ_CRAB_CRYSTAL_BLACK)
        {
            return "WHITE ORB";
        }
        return "SOLVED";
    }

    public static int stunDurationForPartySize(int partySize)
    {
        if (partySize <= 1)
        {
            return 55;
        }
        if (partySize <= 3)
        {
            return 35;
        }
        if (partySize <= 5)
        {
            return 25;
        }
        return 15;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        handleNpc(event.getNpc(), client, tick);
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc.getId() == CoxConstants.NPC_CRAB_RED)
        {
            int partySize = Math.max(1, client.getVarbitValue(CoxConstants.VARBIT_PARTY_SIZE));
            crabStunUntilTick.put(npc, tick + stunDurationForPartySize(partySize));
        }
        handleNpc(npc, client, tick);
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        crabs.remove(npc);
        orbs.remove(npc);
        crabStunUntilTick.remove(npc);
    }

    private void handleNpc(NPC npc, Client client, int tick)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (CoxConstants.CRAB_NPC_IDS.contains(id))
        {
            crabs.add(npc);
        }
        else if (CoxConstants.CRAB_ENERGY_ORB_IDS.contains(id))
        {
            orbs.add(npc);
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
        if (id == CoxConstants.OBJ_CRAB_CRYSTAL_BLACK
                || id == CoxConstants.OBJ_CRAB_CRYSTAL_CYAN
                || id == CoxConstants.OBJ_CRAB_CRYSTAL_MAGENTA
                || id == CoxConstants.OBJ_CRAB_CRYSTAL_YELLOW
                || id == CoxConstants.OBJ_CRAB_CRYSTAL_WHITE)
        {
            crystals.put(obj.getLocalLocation(), obj);
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj != null)
        {
            crystals.remove(obj.getLocalLocation());
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcHighlights = new ArrayList<>();

        Player local = client.getLocalPlayer();
        WorldPoint playerWp = local != null ? local.getWorldLocation() : null;

        boolean crabNear = false;
        CoxCombatStyle nextStyle = null;
        int unsolvedCount = 0;

        if (config.solveCrabsPuzzle())
        {
            for (GameObject c : crystals.values())
            {
                if (c == null || c.getId() == CoxConstants.OBJ_CRAB_CRYSTAL_WHITE)
                {
                    continue;
                }
                unsolvedCount++;
                CoxCombatStyle reqStyle = requiredStyleForCrystal(c.getId());
                if (nextStyle == null && reqStyle != null)
                {
                    nextStyle = reqStyle;
                }
                Color col = reqStyle == CoxCombatStyle.MELEE ? Color.RED
                        : (reqStyle == CoxCombatStyle.RANGED ? Color.GREEN
                        : (reqStyle == CoxCombatStyle.MAGIC ? Color.CYAN : Color.WHITE));
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        c.getLocalLocation(), c.getWorldLocation(), col,
                        labelForCrystal(c.getId()), CoxRoomSnapshot.TileKind.PUZZLE));
            }

            for (NPC crab : crabs)
            {
                if (crab == null || crab.isDead())
                {
                    continue;
                }
                if (playerWp != null && crab.getWorldLocation() != null
                        && playerWp.distanceTo(crab.getWorldLocation()) <= 3)
                {
                    crabNear = true;
                }
                String colorLabel = crabColorName(crab.getId());
                Integer stunUntil = crabStunUntilTick.get(crab);
                if (stunUntil != null && stunUntil > tick)
                {
                    colorLabel += " (" + (stunUntil - tick) + "t)";
                }
                npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(
                        crab, crabDisplayColor(crab.getId()), colorLabel, true, 0));
            }

            for (NPC orb : orbs)
            {
                if (orb == null || orb.isDead())
                {
                    continue;
                }
                npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(
                        orb, Color.ORANGE, "ORB HAZARD", true, 0));
            }
        }

        if (local != null && local.getInteracting() instanceof NPC)
        {
            NPC target = (NPC) local.getInteracting();
            if (CoxConstants.CRAB_NPC_IDS.contains(target.getId()) && nextStyle == null)
            {
                nextStyle = CoxCombatStyle.MELEE;
            }
        }

        String instruction = unsolvedCount == 0
                ? "All crystals solved - proceed to next room"
                : "Stun crab (hammer/blunt) -> reflect orb into matching crystal (" + unsolvedCount + " left)";

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Crabs Puzzle")
                .instruction(instruction)
                .combatActive(unsolvedCount > 0 && crabNear)
                .requiredOverhead(crabNear ? Prayer.PROTECT_FROM_MELEE : null)
                .recommendedGearStyle(nextStyle)
                .suppressThrall(true)
                .tileHighlights(tiles)
                .npcHighlights(npcHighlights)
                .hudLines(List.of("Unsolved crystals: " + unsolvedCount))
                .build();
    }

    private static String crabColorName(int id)
    {
        if (id == CoxConstants.NPC_CRAB_RED)
        {
            return "RED";
        }
        if (id == CoxConstants.NPC_CRAB_GREEN)
        {
            return "GREEN";
        }
        if (id == CoxConstants.NPC_CRAB_BLUE)
        {
            return "BLUE";
        }
        return "GREY";
    }

    private static Color crabDisplayColor(int id)
    {
        if (id == CoxConstants.NPC_CRAB_RED)
        {
            return Color.RED;
        }
        if (id == CoxConstants.NPC_CRAB_GREEN)
        {
            return Color.GREEN;
        }
        if (id == CoxConstants.NPC_CRAB_BLUE)
        {
            return Color.CYAN;
        }
        return Color.LIGHT_GRAY;
    }
}
