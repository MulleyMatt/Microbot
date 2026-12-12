package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.toa.ToaCombatStyle;
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaConstants;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Zebak encounter handler:
 * - Impact-scheduled overhead prayers (Mage pot, Ranged rock, Melee bite, split projectiles)
 * - Acid pool, Tidal Wave, and Blood Cloud danger highlights
 * - Great Roar 3-tile boulder cover safe tiles and pushable Jug highlights
 */
public final class ZebakHandler implements ToaRoomHandler
{
    private static final class ScheduledAttack
    {
        final Prayer prayer;
        final int dueTick;

        ScheduledAttack(Prayer prayer, int dueTick)
        {
            this.prayer = prayer;
            this.dueTick = dueTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final List<ScheduledAttack> scheduledAttacks = new ArrayList<>();
    private final Map<LocalPoint, WorldPoint> acidTiles = new HashMap<>();
    private final Set<NPC> boulders = new HashSet<>();
    private final Set<NPC> jugs = new HashSet<>();
    private final Set<NPC> waves = new HashSet<>();
    private final Set<NPC> bloodClouds = new HashSet<>();

    private NPC zebak;
    private Prayer fallbackPrayer = Prayer.PROTECT_FROM_MISSILES;
    private int meleeOverrideUntilTick = -1;

    public ZebakHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.ZEBAK);
    }

    @Override
    public void reset()
    {
        zebak = null;
        scheduledAttacks.clear();
        acidTiles.clear();
        boulders.clear();
        jugs.clear();
        waves.clear();
        bloodClouds.clear();
        fallbackPrayer = Prayer.PROTECT_FROM_MISSILES;
        meleeOverrideUntilTick = -1;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        int id = npc.getId();
        if (ToaConstants.ZEBAK_ALIVE_IDS.contains(id))
        {
            zebak = npc;
        }
        else if (id == ToaConstants.NPC_ZEBAK_DEAD)
        {
            zebak = null;
            scheduledAttacks.clear();
        }
        else if (id == ToaConstants.NPC_ZEBAK_BOULDER)
        {
            boulders.add(npc);
        }
        else if (id == ToaConstants.NPC_ZEBAK_JUG || id == ToaConstants.NPC_ZEBAK_JUG_ROLLING)
        {
            jugs.add(npc);
        }
        else if (id == ToaConstants.NPC_ZEBAK_WAVE || id == ToaConstants.NPC_ZEBAK_WAVE_BLOODY)
        {
            waves.add(npc);
        }
        else if (id == ToaConstants.NPC_ZEBAK_BLOOD_CLOUD || id == ToaConstants.NPC_ZEBAK_BLOOD_CLOUD_SMALL)
        {
            bloodClouds.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == zebak)
        {
            zebak = null;
        }
        boulders.remove(npc);
        jugs.remove(npc);
        waves.remove(npc);
        bloodClouds.remove(npc);
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (ToaConstants.ZEBAK_VOMIT_OBJ_IDS.contains(obj.getId()))
        {
            acidTiles.put(obj.getLocalLocation(), obj.getWorldLocation());
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (ToaConstants.ZEBAK_VOMIT_OBJ_IDS.contains(event.getGameObject().getId()))
        {
            acidTiles.remove(event.getGameObject().getLocalLocation());
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if (event.getActor() == zebak && ToaConstants.ZEBAK_MELEE_ANIM_IDS.contains(event.getActor().getAnimation()))
        {
            meleeOverrideUntilTick = tick + 3;
            fallbackPrayer = Prayer.PROTECT_FROM_MELEE;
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
        Prayer prayer = null;
        if (ToaConstants.ZEBAK_MAGE_PROJ_IDS.contains(id))
        {
            prayer = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (ToaConstants.ZEBAK_RANGE_PROJ_IDS.contains(id))
        {
            prayer = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (id == SpotanimID.ZEBAK_MELEE_PROJANIM_INITIAL)
        {
            prayer = Prayer.PROTECT_FROM_MELEE;
        }

        if (prayer != null)
        {
            scheduledAttacks.add(new ScheduledAttack(prayer, tick + ticksUntilHit));
            scheduledAttacks.sort(Comparator.comparingInt(a -> a.dueTick));
            fallbackPrayer = prayer;
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        scheduledAttacks.removeIf(a -> a.dueTick < tick);
        boulders.removeIf(n -> n == null || n.isDead());
        jugs.removeIf(n -> n == null || n.isDead());
        waves.removeIf(n -> n == null || n.isDead());
        bloodClouds.removeIf(n -> n == null || n.isDead());
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        boolean alive = zebak != null && !zebak.isDead() && ToaConstants.ZEBAK_ALIVE_IDS.contains(zebak.getId());
        boolean enraged = zebak != null && zebak.getId() == ToaConstants.NPC_ZEBAK_ENRAGED;

        Prayer requiredOverhead = null;
        Prayer upcoming = null;
        int upcomingDelta = -1;

        if (alive)
        {
            if (tick <= meleeOverrideUntilTick)
            {
                requiredOverhead = Prayer.PROTECT_FROM_MELEE;
            }
            else if (!scheduledAttacks.isEmpty())
            {
                ScheduledAttack first = scheduledAttacks.get(0);
                requiredOverhead = first.prayer;
                for (int i = 1; i < scheduledAttacks.size(); i++)
                {
                    ScheduledAttack next = scheduledAttacks.get(i);
                    if (next.prayer != requiredOverhead)
                    {
                        upcoming = next.prayer;
                        upcomingDelta = Math.max(1, next.dueTick - tick);
                        break;
                    }
                }
            }
            else
            {
                requiredOverhead = fallbackPrayer;
            }
        }

        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        Set<WorldPoint> acidSet = new HashSet<>(acidTiles.values());
        for (Map.Entry<LocalPoint, WorldPoint> e : acidTiles.entrySet())
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    e.getKey(), e.getValue(), new Color(80, 210, 40), null, ToaRoomSnapshot.TileKind.DANGER));
        }

        List<WorldPoint> boulderSwTiles = new ArrayList<>();
        for (NPC boulder : boulders)
        {
            if (boulder.getWorldLocation() != null)
            {
                boulderSwTiles.add(boulder.getWorldLocation());
                npcs.add(new ToaRoomSnapshot.NpcHighlight(boulder, Color.YELLOW, "ROAR COVER", true, 0));
            }
        }
        if (!boulderSwTiles.isEmpty())
        {
            WorldPoint zebakWp = zebak != null ? zebak.getWorldLocation() : null;
            List<WorldPoint> roarSafe = ToaSafeTileSolver.computeZebakRoarSafeTiles(
                    boulderSwTiles, 2, zebakWp, acidSet);
            for (WorldPoint safeWp : roarSafe)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        null, safeWp, Color.GREEN, "SAFE", ToaRoomSnapshot.TileKind.SAFE));
            }
        }

        for (NPC jug : jugs)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(jug, Color.CYAN, "JUG", true, 0));
        }
        for (NPC wave : waves)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(wave, Color.RED, "WAVE", true, 0));
        }
        for (NPC cloud : bloodClouds)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(cloud, new Color(220, 40, 120), "CLOUD", true, 0));
        }

        WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
        String urgentText = null;
        Color urgentColor = null;
        if (playerWp != null && acidSet.contains(playerWp))
        {
            urgentText = "STANDING IN ACID - MOVE!";
            urgentColor = Color.GREEN;
        }
        else if (!boulderSwTiles.isEmpty())
        {
            urgentText = "GREAT ROAR INCOMING - STAND BEHIND BOULDER!";
            urgentColor = Color.ORANGE;
        }

        List<String> hudLines = new ArrayList<>();
        hudLines.add("Phase: " + (enraged ? "ENRAGED (4t)" : "Normal (7t)"));
        if (!boulderSwTiles.isEmpty())
        {
            hudLines.add("Roar Boulders: " + boulderSwTiles.size());
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(enraged ? "Zebak (Enraged)" : "Zebak")
                .instruction(!boulderSwTiles.isEmpty()
                        ? "Push jug near boulder & stand behind rock"
                        : "Pray Mage (pot) / Range (rock); dodge acid & waves")
                .combatActive(alive)
                .requiredOverhead(requiredOverhead)
                .upcomingOverhead(upcoming)
                .upcomingOverheadTicks(upcomingDelta)
                .recommendedGearStyle(alive ? ToaCombatStyle.RANGED : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .build();
    }
}
