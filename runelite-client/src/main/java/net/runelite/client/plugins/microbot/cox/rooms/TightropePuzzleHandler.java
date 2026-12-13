package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.plugins.microbot.cox.CoxCombatStyle;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tightrope puzzle handler:
 * - Highlights Deathly Mages (kill 1st) and Deathly Rangers
 * - Switches Protect from Missiles / Protect from Magic dynamically based on active threats
 * - Marks Keystone crystal and Shimmering barrier exit
 */
public final class TightropePuzzleHandler implements CoxRoomHandler
{
    private final Set<NPC> mages = new HashSet<>();
    private final Set<NPC> rangers = new HashSet<>();
    private GameObject keystoneObject;
    private GameObject barrierObject;

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.TIGHTROPE);
    }

    @Override
    public void reset()
    {
        mages.clear();
        rangers.clear();
        keystoneObject = null;
        barrierObject = null;
    }

    public static Prayer resolveTightropePrayer(int aliveMages, int aliveRangers, boolean rangerAttacking, boolean mageAttacking)
    {
        if (rangerAttacking)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (mageAttacking)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (aliveRangers > 0)
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (aliveMages > 0)
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        return null;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        if (npc.getId() == CoxConstants.NPC_TIGHTROPE_MAGE)
        {
            mages.add(npc);
        }
        else if (npc.getId() == CoxConstants.NPC_TIGHTROPE_RANGER)
        {
            rangers.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc != null)
        {
            mages.remove(npc);
            rangers.remove(npc);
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
        if (obj.getId() == CoxConstants.OBJ_TIGHTROPE_KEYSTONE)
        {
            keystoneObject = obj;
        }
        else if (obj.getId() == CoxConstants.OBJ_TIGHTROPE_BARRIER)
        {
            barrierObject = obj;
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        if (obj == keystoneObject)
        {
            keystoneObject = null;
        }
        else if (obj == barrierObject)
        {
            barrierObject = null;
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcHighlights = new ArrayList<>();

        Player local = client.getLocalPlayer();
        int aliveMages = 0;
        int aliveRangers = 0;
        boolean mageTargeting = false;
        boolean rangerTargeting = false;

        for (NPC mage : mages)
        {
            if (mage == null || mage.isDead())
            {
                continue;
            }
            aliveMages++;
            if (local != null && mage.getInteracting() == local)
            {
                mageTargeting = true;
            }
            if (config.solveTightropePuzzle())
            {
                npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(mage, Color.CYAN, "MAGE (KILL 1ST)", true, 0));
            }
        }
        for (NPC ranger : rangers)
        {
            if (ranger == null || ranger.isDead())
            {
                continue;
            }
            aliveRangers++;
            if (local != null && ranger.getInteracting() == local)
            {
                rangerTargeting = true;
            }
            if (config.solveTightropePuzzle())
            {
                npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(ranger, Color.GREEN, "RANGER", true, 0));
            }
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        boolean hasKeystone = inv != null
                && HelperRunePouchUtil.countItemInContainer(inv, CoxConstants.ITEM_KEYSTONE_CRYSTAL) > 0;

        if (config.solveTightropePuzzle())
        {
            if (!hasKeystone && keystoneObject != null)
            {
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        keystoneObject.getLocalLocation(),
                        keystoneObject.getWorldLocation(),
                        Color.YELLOW,
                        "TAKE KEYSTONE",
                        CoxRoomSnapshot.TileKind.PUZZLE
                ));
            }
            if (hasKeystone && barrierObject != null)
            {
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        barrierObject.getLocalLocation(),
                        barrierObject.getWorldLocation(),
                        Color.GREEN,
                        "USE KEYSTONE",
                        CoxRoomSnapshot.TileKind.SAFE
                ));
            }
        }

        boolean combatActive = (aliveMages + aliveRangers) > 0 && (mageTargeting || rangerTargeting);
        Prayer required = resolveTightropePrayer(aliveMages, aliveRangers, rangerTargeting, mageTargeting);

        String instruction = hasKeystone
                ? "Cross tightrope and click Shimmering Barrier"
                : (aliveMages > 0
                ? "Kill Deathly Mages first (" + aliveMages + " left), then Rangers"
                : (aliveRangers > 0 ? "Kill Deathly Rangers (" + aliveRangers + ") or safespot & grab Keystone"
                : "Grab Keystone crystal"));

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Tightrope Puzzle")
                .instruction(instruction)
                .combatActive(combatActive)
                .requiredOverhead(combatActive ? required : null)
                .recommendedGearStyle((aliveMages + aliveRangers) > 0 ? CoxCombatStyle.RANGED : null)
                .tileHighlights(tiles)
                .npcHighlights(npcHighlights)
                .hudLines(List.of("Mages: " + aliveMages + " | Rangers: " + aliveRangers))
                .build();
    }
}
