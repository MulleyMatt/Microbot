package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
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
 * Lizardman Shamans encounter handler:
 * - Marks 3x3 Acid Spit AoE and purple exploding spawns
 * - Highlights jump warnings and nearest safe dodge tile
 * - Sets Protect from Missiles (or Protect from Melee when adjacent) and recommends Ranged
 */
public final class ShamansHandler implements CoxRoomHandler
{
    private static final class PendingAcid
    {
        final WorldPoint target;
        final int expireTick;

        PendingAcid(WorldPoint target, int expireTick)
        {
            this.target = target;
            this.expireTick = expireTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final Set<NPC> shamans = new HashSet<>();
    private final List<PendingAcid> acidSpits = new ArrayList<>();
    private final List<WorldPoint> explodingSpawns = new ArrayList<>();

    public ShamansHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.SHAMANS);
    }

    @Override
    public void reset()
    {
        shamans.clear();
        acidSpits.clear();
        explodingSpawns.clear();
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_SHAMAN_A || id == CoxConstants.NPC_SHAMAN_B)
        {
            shamans.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        shamans.remove(event.getNpc());
    }

    @Override
    public void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
        Projectile p = event.getProjectile();
        if (p == null || !projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        if (p.getId() == CoxConstants.SPOT_SHAMAN_SPIT && p.getTarget() != null)
        {
            WorldPoint target = WorldPoint.fromLocal(client, p.getTarget());
            int ticks = Math.max(2, (p.getRemainingCycles() / 30) + 1);
            acidSpits.add(new PendingAcid(target, tick + ticks));
        }
    }

    @Override
    public void onGameTick(Client client, CoxConfig config, int tick)
    {
        acidSpits.removeIf(a -> tick > a.expireTick);
        explodingSpawns.clear();
        if (client.getTopLevelWorldView() != null)
        {
            for (var go : client.getTopLevelWorldView().getGraphicsObjects())
            {
                if (go != null && go.getId() == CoxConstants.SPOT_SHAMAN_SPAWN_EXPLODE)
                {
                    WorldPoint wp = WorldPoint.fromLocal(client, go.getLocation());
                    if (wp != null)
                    {
                        explodingSpawns.add(wp);
                    }
                }
            }
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        Set<WorldPoint> danger = new HashSet<>();
        for (PendingAcid acid : acidSpits)
        {
            CoxRoomGeometry.addSquareDangerTiles(client, acid.target, 1, Color.GREEN, tiles, danger);
        }
        for (WorldPoint spawn : explodingSpawns)
        {
            CoxRoomGeometry.addSquareDangerTiles(client, spawn, 1, Color.MAGENTA, tiles, danger);
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerWp = local != null ? local.getWorldLocation() : null;
        if (playerWp != null && danger.contains(playerWp))
        {
            WorldPoint safe = CoxRoomGeometry.findNearestSafeTile(playerWp, danger, 4);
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

        int alive = 0;
        boolean adjacent = false;
        boolean jumping = false;
        for (NPC s : shamans)
        {
            if (s == null || s.isDead())
            {
                continue;
            }
            alive++;
            if (playerWp != null && s.getWorldLocation() != null
                    && s.getWorldLocation().distanceTo(playerWp) <= 2)
            {
                adjacent = true;
            }
            if (s.getAnimation() > 0 && s.getInteracting() == local && s.getWorldLocation() == null)
            {
                jumping = true;
            }
            npcs.add(new CoxRoomSnapshot.NpcHighlight(s, Color.GREEN, "SHAMAN", true, 0));
        }

        boolean combatActive = alive > 0;
        String urgent = !acidSpits.isEmpty() ? "ACID SPIT - DODGE 3x3!"
                : (!explodingSpawns.isEmpty() ? "PURPLE SPAWN - MOVE AWAY!"
                : (jumping ? "SHAMAN JUMP - MOVE!" : null));

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Lizardman Shamans")
                .instruction(combatActive ? "Range Shamans; dodge 3x3 acid & purple spawns" : "Shamans cleared")
                .combatActive(combatActive)
                .requiredOverhead(combatActive ? (adjacent ? Prayer.PROTECT_FROM_MELEE : Prayer.PROTECT_FROM_MISSILES) : null)
                .recommendedGearStyle(combatActive ? CoxCombatStyle.RANGED : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgent)
                .urgentAlertColor(urgent != null ? Color.GREEN : null)
                .build();
    }
}
