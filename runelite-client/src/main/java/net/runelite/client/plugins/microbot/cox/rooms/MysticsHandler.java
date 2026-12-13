package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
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
 * Skeletal Mystics encounter handler:
 * - Highlights Mystics and recommends Ranged (Salve(ei) compatible)
 * - Switches Protect from Magic (or Protect from Melee when adjacent without active magic projectile)
 */
public final class MysticsHandler implements CoxRoomHandler
{
    private final HelperProjectileTracker projectileTracker;
    private final Set<NPC> mystics = new HashSet<>();
    private int mageProjUntilTick = -1;

    public MysticsHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.MYSTICS);
    }

    @Override
    public void reset()
    {
        mystics.clear();
        mageProjUntilTick = -1;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc != null && CoxConstants.MYSTIC_NPC_IDS.contains(npc.getId()))
        {
            mystics.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        mystics.remove(event.getNpc());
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
        if (id == CoxConstants.SPOT_MYSTIC_MAGE_PURPLE || id == CoxConstants.SPOT_MYSTIC_MAGE_RED)
        {
            mageProjUntilTick = Math.max(mageProjUntilTick, tick + Math.max(2, p.getRemainingCycles() / 30 + 1));
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();
        Player local = client.getLocalPlayer();
        WorldPoint playerWp = local != null ? local.getWorldLocation() : null;

        int alive = 0;
        boolean adjacentTargeting = false;
        for (NPC m : mystics)
        {
            if (m == null || m.isDead())
            {
                continue;
            }
            alive++;
            if (local != null && m.getInteracting() == local && playerWp != null
                    && m.getWorldLocation() != null && m.getWorldLocation().distanceTo(playerWp) <= 1)
            {
                adjacentTargeting = true;
            }
            npcs.add(new CoxRoomSnapshot.NpcHighlight(m, Color.CYAN, "MYSTIC", true, 0));
        }

        boolean combatActive = alive > 0;
        Prayer required = null;
        if (combatActive)
        {
            required = (adjacentTargeting && tick > mageProjUntilTick)
                    ? Prayer.PROTECT_FROM_MELEE
                    : Prayer.PROTECT_FROM_MAGIC;
        }

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Skeletal Mystics")
                .instruction(combatActive ? "Lure 1 Mystic at a time with Ranged + Protect Magic" : "Mystics cleared - take portal")
                .combatActive(combatActive)
                .requiredOverhead(required)
                .recommendedGearStyle(combatActive ? CoxCombatStyle.RANGED : null)
                .npcHighlights(npcs)
                .hudLines(List.of("Mystics alive: " + alive))
                .build();
    }
}
