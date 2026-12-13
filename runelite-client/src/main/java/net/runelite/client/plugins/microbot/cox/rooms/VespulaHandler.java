package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vespula encounter handler:
 * - Highlights Abyssal Portal (primary kill target), Vespula, and sickly/infected Lux Grubs
 * - Highlights Medivaemia blossom herb spawns when grubs need feeding
 * - Sets Protect from Missiles while Vespula flies (Protect from Melee if walking) and recommends Ranged
 */
public final class VespulaHandler implements CoxRoomHandler
{
    private NPC portalNpc;
    private NPC vespulaNpc;
    private final Set<NPC> sickGrubs = new HashSet<>();
    private final Set<NPC> vespines = new HashSet<>();
    private final Set<GameObject> herbs = new HashSet<>();

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.VESPULA);
    }

    @Override
    public void reset()
    {
        portalNpc = null;
        vespulaNpc = null;
        sickGrubs.clear();
        vespines.clear();
        herbs.clear();
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        inspectNpc(event.getNpc());
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        inspectNpc(event.getNpc());
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc == portalNpc)
        {
            portalNpc = null;
        }
        if (npc == vespulaNpc)
        {
            vespulaNpc = null;
        }
        sickGrubs.remove(npc);
        vespines.remove(npc);
    }

    private void inspectNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_VESPULA_PORTAL)
        {
            portalNpc = npc;
        }
        else if (id == CoxConstants.NPC_VESPULA_FLYING
                || id == CoxConstants.NPC_VESPULA_ENRAGED
                || id == CoxConstants.NPC_VESPULA_WALKING)
        {
            vespulaNpc = npc;
        }
        else if (id == CoxConstants.NPC_LUX_GRUB_SICKLY || id == CoxConstants.NPC_LUX_GRUB_INFECTED)
        {
            sickGrubs.add(npc);
        }
        else if (id == CoxConstants.NPC_LUX_GRUB_HEALTHY)
        {
            sickGrubs.remove(npc);
        }
        else if (id == CoxConstants.NPC_VESPINE_FLYING || id == CoxConstants.NPC_VESPINE_WALKING)
        {
            vespines.add(npc);
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj != null && obj.getId() == CoxConstants.OBJ_VESPULA_HERB)
        {
            herbs.add(obj);
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        herbs.remove(event.getGameObject());
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        boolean portalAlive = portalNpc != null && !portalNpc.isDead();
        boolean vespulaAlive = vespulaNpc != null && !vespulaNpc.isDead();
        boolean walking = vespulaAlive && vespulaNpc.getId() == CoxConstants.NPC_VESPULA_WALKING;

        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        if (portalAlive)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(portalNpc, Color.GREEN, "PORTAL (KILL)", true, 0));
        }
        for (NPC v : vespines)
        {
            if (v != null && !v.isDead())
            {
                npcs.add(new CoxRoomSnapshot.NpcHighlight(v, Color.RED, "VESPINE SOLDIER", true, 0));
            }
        }
        for (NPC g : sickGrubs)
        {
            if (g != null && !g.isDead())
            {
                npcs.add(new CoxRoomSnapshot.NpcHighlight(g, Color.YELLOW, "FEED GRUB", true, 0));
            }
        }
        if (!sickGrubs.isEmpty())
        {
            for (GameObject h : herbs)
            {
                if (h != null)
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            h.getLocalLocation(), h.getWorldLocation(), Color.CYAN, "PICK HERB", CoxRoomSnapshot.TileKind.GUIDE));
                }
            }
        }

        String instruction = !portalAlive
                ? "Abyssal Portal destroyed - proceed"
                : "Attack Abyssal Portal with Ranged (pray Range; Redemption/Prayer restore)";

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Vespula")
                .instruction(instruction)
                .combatActive(portalAlive)
                .requiredOverhead(portalAlive ? (walking ? Prayer.PROTECT_FROM_MELEE : Prayer.PROTECT_FROM_MISSILES) : null)
                .recommendedGearStyle(portalAlive ? CoxCombatStyle.RANGED : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(!vespines.isEmpty() ? "VESPINE SOLDIER SPAWNED!" : null)
                .urgentAlertColor(!vespines.isEmpty() ? Color.RED : null)
                .build();
    }
}
