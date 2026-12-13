package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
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
 * Stone Guardians encounter handler:
 * - Highlights Left and Right Guardians and Iron Pickaxe spawn
 * - Switches automatically to Pickaxe when configured
 * - Sets Protect from Melee and marks 2-tile flinch step-back cue when Guardians swing
 */
public final class GuardiansHandler implements CoxRoomHandler
{
    private final Set<NPC> guardians = new HashSet<>();
    private GameObject pickaxeObject;
    private int flinchStepBackUntilTick = -1;

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.GUARDIANS);
    }

    @Override
    public void reset()
    {
        guardians.clear();
        pickaxeObject = null;
        flinchStepBackUntilTick = -1;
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
        guardians.remove(event.getNpc());
    }

    private void inspectNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_GUARDIAN_LEFT || id == CoxConstants.NPC_GUARDIAN_RIGHT)
        {
            guardians.add(npc);
        }
        else
        {
            guardians.remove(npc);
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj != null && obj.getId() == CoxConstants.OBJ_GUARDIANS_PICKAXE)
        {
            pickaxeObject = obj;
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (event.getGameObject() == pickaxeObject)
        {
            pickaxeObject = null;
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if (event.getActor() instanceof NPC && guardians.contains((NPC) event.getActor()))
        {
            if (event.getActor().getAnimation() > 0)
            {
                flinchStepBackUntilTick = tick + 3;
            }
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        int aliveCount = 0;
        for (NPC g : guardians)
        {
            if (g == null || g.isDead())
            {
                continue;
            }
            aliveCount++;
            npcs.add(new CoxRoomSnapshot.NpcHighlight(g, Color.ORANGE, "PICKAXE (CRUSH)", true, 0));
        }

        if (aliveCount > 0 && pickaxeObject != null)
        {
            tiles.add(new CoxRoomSnapshot.TileHighlight(
                    pickaxeObject.getLocalLocation(),
                    pickaxeObject.getWorldLocation(),
                    Color.CYAN,
                    "PICKAXE SPAWN",
                    CoxRoomSnapshot.TileKind.GUIDE
            ));
        }

        boolean stepBack = aliveCount > 0 && tick <= flinchStepBackUntilTick;
        if (stepBack)
        {
            Player local = client.getLocalPlayer();
            if (local != null && local.getWorldLocation() != null)
            {
                WorldPoint p = local.getWorldLocation();
                WorldPoint flinchTile = new WorldPoint(p.getX(), p.getY() - 2, p.getPlane());
                LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), flinchTile);
                if (lp != null)
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            lp, flinchTile, Color.GREEN, "FLINCH (2 TILES)", CoxRoomSnapshot.TileKind.SAFE));
                }
            }
        }

        boolean combatActive = aliveCount > 0;
        CoxCombatStyle gear = (combatActive && config.autoSwitchGuardiansPickaxe())
                ? CoxCombatStyle.PICKAXE
                : null;

        String instruction = !combatActive
                ? "Guardians cleared - collect seeds"
                : "Attack with Pickaxe (Crush); step 2 tiles back after hit to avoid 3x3 rockfall";

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Stone Guardians")
                .instruction(instruction)
                .combatActive(combatActive)
                .requiredOverhead(combatActive ? Prayer.PROTECT_FROM_MELEE : null)
                .recommendedGearStyle(gear)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(stepBack ? "GUARDIAN SWING - STEP BACK 2 TILES!" : null)
                .urgentAlertColor(stepBack ? Color.YELLOW : null)
                .build();
    }
}
