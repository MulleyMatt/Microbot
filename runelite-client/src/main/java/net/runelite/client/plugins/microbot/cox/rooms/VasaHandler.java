package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.NpcChanged;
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
 * Vasa Nistirio encounter handler:
 * - Tracks Teleport/Magic burst vs Boulder Ranged attacks for Protect from Magic / Missiles
 * - Marks 3x3 Boulder landing zones and closest safe dodge tile
 * - Switches automatically to Stab Melee when a Glowing Crystal is active, and back to Ranged for Vasa
 */
public final class VasaHandler implements CoxRoomHandler
{
    private static final class PendingBoulder
    {
        final WorldPoint center;
        final int expireTick;

        PendingBoulder(WorldPoint center, int expireTick)
        {
            this.center = center;
            this.expireTick = expireTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final Set<NPC> activeCrystals = new HashSet<>();
    private final List<PendingBoulder> boulders = new ArrayList<>();
    private NPC vasa;
    private int magicPrayerUntilTick = -1;

    public VasaHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.VASA);
    }

    @Override
    public void reset()
    {
        vasa = null;
        activeCrystals.clear();
        boulders.clear();
        magicPrayerUntilTick = -1;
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
        if (npc == vasa)
        {
            vasa = null;
        }
        activeCrystals.remove(npc);
    }

    private void inspectNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_VASA_DORMANT
                || id == CoxConstants.NPC_VASA_WALKING
                || id == CoxConstants.NPC_VASA_HEALING)
        {
            vasa = npc;
        }
        else if (id == CoxConstants.NPC_VASA_CRYSTAL)
        {
            activeCrystals.add(npc);
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if (event.getActor() == vasa && vasa != null
                && vasa.getAnimation() == CoxConstants.ANIM_VASA_TELEPORT)
        {
            magicPrayerUntilTick = tick + 6;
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
        int id = p.getId();
        int ticks = Math.max(2, (p.getRemainingCycles() / 30) + 1);
        if (id == CoxConstants.SPOT_VASA_MAGIC)
        {
            magicPrayerUntilTick = Math.max(magicPrayerUntilTick, tick + ticks);
        }
        else if (id == CoxConstants.SPOT_VASA_RANGE && p.getTarget() != null)
        {
            WorldPoint target = WorldPoint.fromLocal(client, p.getTarget());
            boulders.add(new PendingBoulder(target, tick + ticks));
        }
    }

    @Override
    public void onGameTick(Client client, CoxConfig config, int tick)
    {
        boulders.removeIf(b -> tick > b.expireTick);
        activeCrystals.removeIf(c -> c == null || c.isDead());
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        boolean alive = vasa != null && !vasa.isDead();
        boolean awake = alive && vasa.getId() != CoxConstants.NPC_VASA_DORMANT;
        boolean crystalUp = !activeCrystals.isEmpty();

        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        Set<WorldPoint> danger = new HashSet<>();
        for (PendingBoulder b : boulders)
        {
            CoxRoomGeometry.addSquareDangerTiles(client, b.center, 1, Color.RED, tiles, danger);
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
        for (NPC crystal : activeCrystals)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(crystal, Color.RED, "STAB CRYSTAL!", true, 0));
        }
        if (awake)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(vasa, Color.GREEN,
                    crystalUp ? "INVULNERABLE" : "VASA (RANGE)", true, 0));
        }

        Prayer required = null;
        if (awake)
        {
            required = tick <= magicPrayerUntilTick
                    ? Prayer.PROTECT_FROM_MAGIC
                    : Prayer.PROTECT_FROM_MISSILES;
        }

        CoxCombatStyle gear = null;
        if (awake)
        {
            gear = (crystalUp && config.autoSwitchVasaCrystalMelee())
                    ? CoxCombatStyle.MELEE
                    : CoxCombatStyle.RANGED;
        }

        boolean teleportWarn = tick <= magicPrayerUntilTick;
        String instruction = !alive
                ? "Vasa defeated"
                : (!awake ? "Approach rocks to wake Vasa (heal or Vengeance)"
                : (crystalUp ? "Stab glowing crystal immediately!"
                : "Range Vasa & dodge 3x3 boulders"));

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Vasa Nistirio")
                .instruction(instruction)
                .combatActive(awake)
                .requiredOverhead(required)
                .recommendedGearStyle(gear)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(teleportWarn ? "VASA TELEPORT - PRAY MAGIC & EAT!" : null)
                .urgentAlertColor(teleportWarn ? Color.MAGENTA : null)
                .triggerSoundAlert(teleportWarn)
                .build();
    }
}
