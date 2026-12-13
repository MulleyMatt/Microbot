package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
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
import java.util.List;
import java.util.Set;

/**
 * Muttadiles encounter handler:
 * - Highlights Meat Tree before Baby/Big Muttadile heal below 50% HP
 * - Switches Protect from Melee when Muttadile enters melee distance or slams, else Protect from Missiles
 * - Recommends Ranged gear
 */
public final class MuttadilesHandler implements CoxRoomHandler
{
    private NPC babyMuttadile;
    private NPC bigMuttadile;
    private NPC meatTreeNpc;
    private GameObject meatTreeObj;
    private int meleeAlertUntilTick = -1;

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.MUTTADILES);
    }

    @Override
    public void reset()
    {
        babyMuttadile = null;
        bigMuttadile = null;
        meatTreeNpc = null;
        meatTreeObj = null;
        meleeAlertUntilTick = -1;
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
        if (npc == babyMuttadile)
        {
            babyMuttadile = null;
        }
        else if (npc == bigMuttadile)
        {
            bigMuttadile = null;
        }
        else if (npc == meatTreeNpc)
        {
            meatTreeNpc = null;
        }
    }

    private void inspectNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_MUTTADILE_BABY)
        {
            babyMuttadile = npc;
        }
        else if (id == CoxConstants.NPC_MUTTADILE_BIG)
        {
            bigMuttadile = npc;
        }
        else if (id == CoxConstants.NPC_MUTTADILE_TREE)
        {
            meatTreeNpc = npc;
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj != null && obj.getId() == CoxConstants.OBJ_MEAT_TREE_FULL)
        {
            meatTreeObj = obj;
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (event.getGameObject() == meatTreeObj)
        {
            meatTreeObj = null;
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if ((event.getActor() == bigMuttadile || event.getActor() == babyMuttadile)
                && event.getActor().getAnimation() == CoxConstants.ANIM_MUTTADILE_SLAM)
        {
            meleeAlertUntilTick = tick + 4;
        }
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        boolean babyAlive = babyMuttadile != null && !babyMuttadile.isDead();
        boolean bigAlive = bigMuttadile != null && !bigMuttadile.isDead();
        boolean treeAlive = (meatTreeNpc != null && !meatTreeNpc.isDead()) || meatTreeObj != null;
        boolean combatActive = babyAlive || bigAlive;

        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        if (treeAlive && meatTreeObj != null)
        {
            tiles.add(new CoxRoomSnapshot.TileHighlight(
                    meatTreeObj.getLocalLocation(),
                    meatTreeObj.getWorldLocation(),
                    Color.YELLOW,
                    "CHOP MEAT TREE",
                    CoxRoomSnapshot.TileKind.GUIDE
            ));
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerWp = local != null ? local.getWorldLocation() : null;
        boolean inMeleeRange = false;

        if (babyAlive)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(babyMuttadile, Color.GREEN, "BABY MUTTADILE", true, 0));
            if (isCloseToPlayer(babyMuttadile, playerWp, 2))
            {
                inMeleeRange = true;
            }
        }
        if (bigAlive)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(bigMuttadile, Color.RED, "BIG MUTTADILE", true, 0));
            if (isCloseToPlayer(bigMuttadile, playerWp, 3))
            {
                inMeleeRange = true;
            }
        }

        Prayer required = null;
        if (combatActive)
        {
            required = (inMeleeRange || tick <= meleeAlertUntilTick)
                    ? Prayer.PROTECT_FROM_MELEE
                    : Prayer.PROTECT_FROM_MISSILES;
        }

        String instruction = !combatActive
                ? "Muttadiles defeated"
                : (treeAlive ? "Chop/weaken Meat Tree before 50% HP (or ZGS freeze) & pray Range/Melee"
                : "Kill Muttadile with Ranged; step back from melee stomp");

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Muttadiles")
                .instruction(instruction)
                .combatActive(combatActive)
                .requiredOverhead(required)
                .recommendedGearStyle(combatActive ? CoxCombatStyle.RANGED : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(tick <= meleeAlertUntilTick ? "MUTTADILE STOMP - STEP BACK!" : null)
                .urgentAlertColor(tick <= meleeAlertUntilTick ? Color.RED : null)
                .build();
    }

    private static boolean isCloseToPlayer(NPC npc, WorldPoint playerWp, int threshold)
    {
        if (npc == null || playerWp == null || npc.getWorldLocation() == null)
        {
            return false;
        }
        return npc.getWorldLocation().distanceTo(playerWp) <= threshold;
    }
}
