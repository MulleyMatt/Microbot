package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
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
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vanguards encounter handler:
 * - Tracks Melee / Ranged / Magic Vanguard HP percentages and warns when spread >= 25% (reset risk ~33%)
 * - Highlights highest-HP Vanguard so players keep all three balanced
 * - Matches combat-triangle gear switch & overhead prayer to the targeted / active Vanguard
 */
public final class VanguardsHandler implements CoxRoomHandler
{
    public static final int SPREAD_WARNING_PERCENT = 25;
    public static final int SPREAD_CRITICAL_PERCENT = 32;

    private final Map<Integer, NPC> vanguardsById = new HashMap<>();

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.VANGUARDS);
    }

    @Override
    public void reset()
    {
        vanguardsById.clear();
    }

    public static CoxCombatStyle counterStyleForVanguard(int npcId)
    {
        if (npcId == CoxConstants.NPC_VANGUARD_MELEE)
        {
            return CoxCombatStyle.MAGIC;
        }
        if (npcId == CoxConstants.NPC_VANGUARD_RANGED)
        {
            return CoxCombatStyle.MELEE;
        }
        if (npcId == CoxConstants.NPC_VANGUARD_MAGIC)
        {
            return CoxCombatStyle.RANGED;
        }
        return null;
    }

    public static Prayer prayerForVanguard(int npcId)
    {
        if (npcId == CoxConstants.NPC_VANGUARD_MELEE)
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (npcId == CoxConstants.NPC_VANGUARD_RANGED)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (npcId == CoxConstants.NPC_VANGUARD_MAGIC)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        return null;
    }

    public static int computeHpSpreadPercent(List<Integer> hpPercents)
    {
        if (hpPercents == null || hpPercents.size() < 2)
        {
            return 0;
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int hp : hpPercents)
        {
            min = Math.min(min, hp);
            max = Math.max(max, hp);
        }
        return Math.max(0, max - min);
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
        if (npc != null)
        {
            vanguardsById.values().removeIf(existing -> existing == npc);
        }
    }

    private void inspectNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_VANGUARD_MELEE
                || id == CoxConstants.NPC_VANGUARD_RANGED
                || id == CoxConstants.NPC_VANGUARD_MAGIC)
        {
            vanguardsById.put(id, npc);
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();
        List<Integer> hpPercents = new ArrayList<>(3);
        NPC highestNpc = null;
        int highestPct = -1;

        for (NPC v : vanguardsById.values())
        {
            if (v == null || v.isDead())
            {
                continue;
            }
            int pct = computeNpcHpPercent(v);
            if (pct >= 0)
            {
                hpPercents.add(pct);
                if (pct > highestPct)
                {
                    highestPct = pct;
                    highestNpc = v;
                }
            }
        }

        Player local = client.getLocalPlayer();
        NPC targeted = null;
        if (local != null && local.getInteracting() instanceof NPC)
        {
            NPC inter = (NPC) local.getInteracting();
            if (counterStyleForVanguard(inter.getId()) != null)
            {
                targeted = inter;
            }
        }

        NPC primary = targeted != null ? targeted : highestNpc;
        boolean combatActive = false;
        for (NPC v : vanguardsById.values())
        {
            if (v == null || v.isDead())
            {
                continue;
            }
            combatActive = true;
            String role = v.getId() == CoxConstants.NPC_VANGUARD_MELEE ? "MELEE (USE MAGE)"
                    : (v.getId() == CoxConstants.NPC_VANGUARD_RANGED ? "RANGE (USE MELEE)"
                    : "MAGE (USE RANGE)");
            if (v == highestNpc && hpPercents.size() > 1)
            {
                role = "HIT HIGHEST: " + role;
            }
            Color col = v.getId() == CoxConstants.NPC_VANGUARD_MELEE ? Color.RED
                    : (v.getId() == CoxConstants.NPC_VANGUARD_RANGED ? Color.GREEN : Color.CYAN);
            npcs.add(new CoxRoomSnapshot.NpcHighlight(v, col, role, true, 0));
        }

        int spread = computeHpSpreadPercent(hpPercents);
        Prayer required = primary != null ? prayerForVanguard(primary.getId()) : null;
        if (local != null)
        {
            for (NPC v : vanguardsById.values())
            {
                if (v != null && !v.isDead() && v.getInteracting() == local)
                {
                    Prayer attackerPrayer = prayerForVanguard(v.getId());
                    if (attackerPrayer != null)
                    {
                        required = attackerPrayer;
                        break;
                    }
                }
            }
        }

        CoxCombatStyle gear = primary != null ? counterStyleForVanguard(primary.getId()) : null;

        String urgent = spread >= SPREAD_CRITICAL_PERCENT
                ? "VANGUARD HP SPREAD " + spread + "% - STOP & BALANCE!"
                : (spread >= SPREAD_WARNING_PERCENT ? "HP SPREAD " + spread + "% - HIT HIGHEST!" : null);
        Color urgentColor = spread >= SPREAD_CRITICAL_PERCENT ? Color.RED : Color.YELLOW;

        String instruction = !combatActive
                ? "Vanguards defeated"
                : "Kill evenly (spread " + spread + "%): Mage->Melee, Melee->Range, Range->Mage";

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Vanguards")
                .instruction(instruction)
                .combatActive(combatActive)
                .requiredOverhead(combatActive ? required : null)
                .recommendedGearStyle(combatActive ? gear : null)
                .npcHighlights(npcs)
                .urgentAlertText(urgent)
                .urgentAlertColor(urgent != null ? urgentColor : null)
                .triggerSoundAlert(spread >= SPREAD_CRITICAL_PERCENT)
                .hudLines(List.of("HP Spread: " + spread + "%"))
                .build();
    }

    private static int computeNpcHpPercent(NPC npc)
    {
        if (npc == null || npc.getHealthScale() <= 0 || npc.getHealthRatio() < 0)
        {
            return -1;
        }
        return (int) Math.round((npc.getHealthRatio() * 100.0) / npc.getHealthScale());
    }
}
