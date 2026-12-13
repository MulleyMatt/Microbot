package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.VarPlayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.plugins.microbot.cox.CoxCombatStyle;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tekton encounter handler:
 * - Tracks Anvil / Walking / Fighting / Enraged states
 * - Highlights 3x3 Anvil spark AoE danger and nearest safe dodge tile
 * - Switches Protect from Melee during combat and recommends Spec opener (if enabled) or Crush Melee
 */
public final class TektonHandler implements CoxRoomHandler
{
    private static final class PendingSpark
    {
        final WorldPoint target;
        final int expireTick;

        PendingSpark(WorldPoint target, int expireTick)
        {
            this.target = target;
            this.expireTick = expireTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final List<PendingSpark> sparks = new ArrayList<>();
    private NPC tekton;
    private GameObject anvil;
    private boolean openedWithSpec = false;

    public TektonHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.TEKTON);
    }

    @Override
    public void reset()
    {
        tekton = null;
        anvil = null;
        openedWithSpec = false;
        sparks.clear();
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
        if (event.getNpc() == tekton)
        {
            tekton = null;
        }
    }

    private void inspectNpc(NPC npc)
    {
        if (npc != null && CoxConstants.TEKTON_IDS.contains(npc.getId()))
        {
            tekton = npc;
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj != null && obj.getId() == CoxConstants.OBJ_TEKTON_ANVIL)
        {
            anvil = obj;
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (event.getGameObject() == anvil)
        {
            anvil = null;
        }
    }

    @Override
    public void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
        Projectile p = event.getProjectile();
        if (p == null || !projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        if (tekton != null && tekton.getId() == NpcID.RAIDS_TEKTON_HAMMERING && p.getTarget() != null)
        {
            WorldPoint targetWp = WorldPoint.fromLocal(client, p.getTarget());
            int ticks = Math.max(2, (p.getRemainingCycles() / 30) + 1);
            sparks.add(new PendingSpark(targetWp, tick + ticks));
        }
    }

    @Override
    public void onGameTick(Client client, CoxConfig config, int tick)
    {
        sparks.removeIf(s -> tick > s.expireTick);
        if (tekton != null && (tekton.getId() == NpcID.RAIDS_TEKTON_FIGHTING_STANDARD
                || tekton.getId() == NpcID.RAIDS_TEKTON_FIGHTING_ENRAGED))
        {
            int specEnergy = client.getVarpValue(VarPlayerID.SA_ENERGY);
            if (specEnergy < 500)
            {
                openedWithSpec = true;
            }
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        boolean alive = tekton != null && !tekton.isDead();
        int id = alive ? tekton.getId() : -1;
        boolean enraged = id == NpcID.RAIDS_TEKTON_WALKING_ENRAGED || id == NpcID.RAIDS_TEKTON_FIGHTING_ENRAGED;
        boolean atAnvil = id == NpcID.RAIDS_TEKTON_HAMMERING || id == NpcID.RAIDS_TEKTON_WAITING;
        boolean fighting = alive && id != NpcID.RAIDS_TEKTON_WAITING && id != NpcID.RAIDS_TEKTON_HAMMERING;

        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        Set<WorldPoint> danger = new HashSet<>();
        for (PendingSpark s : sparks)
        {
            CoxRoomGeometry.addSquareDangerTiles(client, s.target, 1, Color.ORANGE, tiles, danger);
        }
        Player local = client.getLocalPlayer();
        if (local != null && local.getWorldLocation() != null && danger.contains(local.getWorldLocation()))
        {
            WorldPoint safe = CoxRoomGeometry.findNearestSafeTile(local.getWorldLocation(), danger, 4);
            if (safe != null)
            {
                LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), safe);
                if (lp != null)
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            lp, safe, Color.GREEN, "SAFE DODGE", CoxRoomSnapshot.TileKind.SAFE));
                }
            }
        }

        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();
        if (alive)
        {
            String label = enraged ? "TEKTON (ENRAGED)" : (atAnvil ? "TEKTON (ANVIL)" : "TEKTON (CRUSH)");
            npcs.add(new CoxRoomSnapshot.NpcHighlight(
                    tekton, enraged ? Color.RED : Color.ORANGE, label, true, 0));
        }

        int specEnergy = client.getVarpValue(VarPlayerID.SA_ENERGY);
        CoxCombatStyle gearStyle = null;
        if (alive)
        {
            if (config.autoSwitchSpecOpener() && !openedWithSpec && specEnergy >= 500)
            {
                gearStyle = CoxCombatStyle.SPEC;
            }
            else
            {
                gearStyle = CoxCombatStyle.MELEE;
            }
        }

        String instruction = !alive
                ? "Tekton defeated - collect overload/brews"
                : (atAnvil ? "Dodge 3x3 anvil sparks (move 2 tiles when fired)"
                : (enraged ? "Enraged! Flinch/kite anti-clockwise with Crush + Protect Melee"
                : "Hit Tekton with Crush (walk/flinch anti-clockwise)"));

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(enraged ? "Tekton (Enraged)" : "Tekton")
                .instruction(instruction)
                .combatActive(alive)
                .requiredOverhead(fighting ? Prayer.PROTECT_FROM_MELEE : null)
                .recommendedGearStyle(gearStyle)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(!sparks.isEmpty() ? "ANVIL SPARKS - MOVE 2 TILES!" : null)
                .urgentAlertColor(!sparks.isEmpty() ? Color.ORANGE : null)
                .build();
    }
}
