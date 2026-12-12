package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.toa.ToaCombatStyle;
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
 * Kephri encounter handler:
 * - Tracks fireballs & bomber scarabs (1x1 or 3x3 with Aerial Assault) and highlights nearest safe tile
 * - Alerts when targeted by Dung Strike (spotanim 2146)
 * - Switches overhead prayers for Arcane Mage Charge, Spitting Scarab Range, and Soldier Scarab Melee
 * - Recommends Ranged switch on Scarab Swarms and Melee (Keris/Fang) on Kephri/Overlords
 */
public final class KephriHandler implements ToaRoomHandler
{
    private static final class IncomingExplosion
    {
        final WorldPoint center;
        final int expireTick;
        final boolean aoe3x3;

        IncomingExplosion(WorldPoint center, int expireTick, boolean aoe3x3)
        {
            this.center = center;
            this.expireTick = expireTick;
            this.aoe3x3 = aoe3x3;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final List<IncomingExplosion> incomingExplosions = new ArrayList<>();
    private final Map<LocalPoint, WorldPoint> dungTiles = new HashMap<>();
    private final Set<NPC> swarms = new HashSet<>();
    private final Set<NPC> eggs = new HashSet<>();

    private NPC kephri;
    private NPC soldierScarab;
    private NPC spittingScarab;
    private NPC arcaneScarab;
    private int dungAlertUntilTick = -1;
    private int arcaneChargeUntilTick = -1;
    private int rangedProjUntilTick = -1;

    public KephriHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.KEPHRI);
    }

    @Override
    public void reset()
    {
        kephri = null;
        soldierScarab = null;
        spittingScarab = null;
        arcaneScarab = null;
        incomingExplosions.clear();
        dungTiles.clear();
        swarms.clear();
        eggs.clear();
        dungAlertUntilTick = -1;
        arcaneChargeUntilTick = -1;
        rangedProjUntilTick = -1;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        int id = npc.getId();
        if (ToaConstants.KEPHRI_BOSS_ALIVE_IDS.contains(id))
        {
            kephri = npc;
        }
        else if (id == ToaConstants.NPC_KEPHRI_DEAD)
        {
            kephri = null;
        }
        else if (id == ToaConstants.NPC_KEPHRI_SWARM)
        {
            swarms.add(npc);
        }
        else if (id == ToaConstants.NPC_KEPHRI_SOLDIER)
        {
            soldierScarab = npc;
        }
        else if (id == ToaConstants.NPC_KEPHRI_SPITTING)
        {
            spittingScarab = npc;
        }
        else if (id == ToaConstants.NPC_KEPHRI_ARCANE)
        {
            arcaneScarab = npc;
        }
        else if (id == ToaConstants.NPC_KEPHRI_EGG_EXPLODE || id == ToaConstants.NPC_KEPHRI_EGG_HATCH)
        {
            eggs.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == kephri) kephri = null;
        if (npc == soldierScarab) soldierScarab = null;
        if (npc == spittingScarab) spittingScarab = null;
        if (npc == arcaneScarab) arcaneScarab = null;
        swarms.remove(npc);
        eggs.remove(npc);
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj.getId() == ObjectID.KEPHRI_DUNG)
        {
            dungTiles.put(obj.getLocalLocation(), obj.getWorldLocation());
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (event.getGameObject().getId() == ObjectID.KEPHRI_DUNG)
        {
            dungTiles.remove(event.getGameObject().getLocalLocation());
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        int id = event.getGraphicsObject().getId();
        if (id == SpotanimID.TOA_KEPHRI_MAGE_CHARGE)
        {
            arcaneChargeUntilTick = tick + 6;
        }
        else if (ToaConstants.KEPHRI_EXPLOSION_SPOT_IDS.contains(id)
                || id == SpotanimID.KEPHRI_KAMIKAZE_SCARAB)
        {
            WorldPoint wp = WorldPoint.fromLocal(client, event.getGraphicsObject().getLocation());
            if (wp != null)
            {
                incomingExplosions.add(new IncomingExplosion(wp, tick + 2, false));
            }
        }
    }

    @Override
    public void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
        Projectile p = event.getProjectile();
        if (!projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        int id = p.getId();
        int ticksUntilHit = Math.max(1, (int) Math.ceil(p.getRemainingCycles() / 30.0));
        if (ToaConstants.KEPHRI_FIREBALL_PROJ_IDS.contains(id))
        {
            LocalPoint targetLp = p.getTarget();
            if (targetLp != null)
            {
                WorldPoint targetWp = WorldPoint.fromLocal(client, targetLp);
                if (targetWp != null)
                {
                    incomingExplosions.add(new IncomingExplosion(targetWp, tick + ticksUntilHit + 1, true));
                }
            }
        }
        else if (ToaConstants.KEPHRI_RANGED_PROJ_IDS.contains(id))
        {
            rangedProjUntilTick = tick + ticksUntilHit + 1;
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        incomingExplosions.removeIf(ex -> ex.expireTick < tick);
        swarms.removeIf(n -> n == null || n.isDead());
        eggs.removeIf(n -> n == null || n.isDead());

        Player local = client.getLocalPlayer();
        if (local != null && local.hasSpotAnim(SpotanimID.KEPHRI_INDICATE_PLAYER_FOR_DUNG))
        {
            dungAlertUntilTick = tick + 3;
        }
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        boolean alive = kephri != null && !kephri.isDead()
                && ToaConstants.KEPHRI_BOSS_ALIVE_IDS.contains(kephri.getId());

        Set<WorldPoint> dangerTiles = new HashSet<>(dungTiles.values());
        for (IncomingExplosion ex : incomingExplosions)
        {
            int radius = (ex.aoe3x3 && config.aerialAssaultActive()) ? 1 : 0;
            ToaSafeTileSolver.addSquareArea(dangerTiles, ex.center, radius);
        }
        for (NPC egg : eggs)
        {
            if (egg.getWorldLocation() != null)
            {
                ToaSafeTileSolver.addSquareArea(dangerTiles, egg.getWorldLocation(), 1);
            }
        }

        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        for (IncomingExplosion ex : incomingExplosions)
        {
            int radius = (ex.aoe3x3 && config.aerialAssaultActive()) ? 1 : 0;
            Set<WorldPoint> blastSet = new HashSet<>();
            ToaSafeTileSolver.addSquareArea(blastSet, ex.center, radius);
            for (WorldPoint wp : blastSet)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        null, wp, Color.RED, wp.equals(ex.center) ? "BOMB" : null, ToaRoomSnapshot.TileKind.DANGER));
            }
        }
        for (NPC egg : eggs)
        {
            if (egg.getWorldLocation() != null)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        egg.getLocalLocation(), egg.getWorldLocation(), Color.ORANGE,
                        egg.getId() == ToaConstants.NPC_KEPHRI_EGG_HATCH ? "HATCH EGG" : "EGG",
                        ToaRoomSnapshot.TileKind.DANGER));
            }
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerWp = local != null ? local.getWorldLocation() : null;
        boolean playerInDanger = playerWp != null && dangerTiles.contains(playerWp);
        if (playerInDanger)
        {
            WorldPoint safe = ToaSafeTileSolver.findNearestSafeTile(
                    playerWp, dangerTiles, new HashSet<>(dungTiles.values()), 5);
            if (safe != null)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        null, safe, Color.GREEN, "SAFE", ToaRoomSnapshot.TileKind.SAFE));
            }
        }

        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();
        for (NPC swarm : swarms)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(swarm, Color.CYAN, "SWARM (RANGE)", true, 0));
        }
        if (arcaneScarab != null && !arcaneScarab.isDead())
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(arcaneScarab, Color.MAGENTA, "ARCANE (DPS)", true, 0));
        }
        if (spittingScarab != null && !spittingScarab.isDead())
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(spittingScarab, Color.GREEN, "SPITTING", true, 0));
        }
        if (soldierScarab != null && !soldierScarab.isDead())
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(soldierScarab, Color.RED, "SOLDIER", true, 0));
        }

        // Overhead prayer resolution
        Prayer overhead = null;
        if (alive)
        {
            boolean arcaneCharging = (tick <= arcaneChargeUntilTick)
                    || (arcaneScarab != null && !arcaneScarab.isDead()
                    && arcaneScarab.hasSpotAnim(SpotanimID.TOA_KEPHRI_MAGE_CHARGE));
            if (arcaneCharging)
            {
                overhead = Prayer.PROTECT_FROM_MAGIC;
            }
            else if (tick <= rangedProjUntilTick || (spittingScarab != null && !spittingScarab.isDead()))
            {
                overhead = Prayer.PROTECT_FROM_MISSILES;
            }
            else if (soldierScarab != null && !soldierScarab.isDead()
                    && playerWp != null && soldierScarab.getWorldLocation() != null
                    && soldierScarab.getWorldLocation().distanceTo(playerWp) <= 3)
            {
                overhead = Prayer.PROTECT_FROM_MELEE;
            }
            else if (!incomingExplosions.isEmpty())
            {
                overhead = Prayer.PROTECT_FROM_MAGIC;
            }
        }

        // Gear style resolution
        ToaCombatStyle gearStyle = null;
        boolean useKephriMelee = false;
        if (alive)
        {
            Actor interacting = local != null ? local.getInteracting() : null;
            if (interacting instanceof NPC && ((NPC) interacting).getId() == ToaConstants.NPC_KEPHRI_SWARM)
            {
                gearStyle = ToaCombatStyle.RANGED;
            }
            else
            {
                gearStyle = ToaCombatStyle.MELEE;
                useKephriMelee = true;
            }
        }

        String urgentText = null;
        Color urgentColor = null;
        boolean soundAlert = false;
        if (tick <= dungAlertUntilTick)
        {
            urgentText = "DUNG ON YOU - MOVE TO WALL!";
            urgentColor = Color.ORANGE;
            soundAlert = true;
        }
        else if (playerInDanger)
        {
            urgentText = "FIREBALL / EGG BLAST - MOVE!";
            urgentColor = Color.RED;
        }

        List<String> hudLines = new ArrayList<>();
        if (kephri != null)
        {
            hudLines.add(kephri.getId() == ToaConstants.NPC_KEPHRI_WEAK ? "Phase: Shield Down (Swarms)"
                    : (kephri.getId() == ToaConstants.NPC_KEPHRI_ENRAGE ? "Phase: Final HP" : "Phase: Shielded"));
        }
        if (!swarms.isEmpty())
        {
            hudLines.add("Swarms Active: " + swarms.size());
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Kephri")
                .instruction(tick <= dungAlertUntilTick
                        ? "Position dung cleanly against a wall"
                        : (!swarms.isEmpty() ? "Range Scarab Swarms & kill Overlords" : "Stab Kephri & dodge fireballs"))
                .combatActive(alive)
                .requiredOverhead(overhead)
                .recommendedGearStyle(gearStyle)
                .useKephriMeleeOverride(useKephriMelee)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .triggerSoundAlert(soundAlert)
                .hudLines(hudLines)
                .build();
    }
}
