package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.plugins.microbot.cox.CoxCombatStyle;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ice Demon puzzle & combat handler:
 * - Calculates kindling needed (54 solo, scaled for teams) and highlights saplings/unlit braziers
 * - During Ice Demon combat, locks Protect from Missiles (to force dodgeable Snowballs over Ice Burst)
 * - Marks 3x3 Snowball AoE landing danger and closest safe dodge tile
 */
public final class IceDemonPuzzleHandler implements CoxRoomHandler
{
    private static final class PendingAoE
    {
        final WorldPoint targetCenter;
        final int expireTick;

        PendingAoE(WorldPoint targetCenter, int expireTick)
        {
            this.targetCenter = targetCenter;
            this.expireTick = expireTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final Map<LocalPoint, GameObject> unlitBraziers = new HashMap<>();
    private final Map<LocalPoint, GameObject> saplings = new HashMap<>();
    private final Set<NPC> icefiends = new HashSet<>();
    private final List<PendingAoE> pendingSnowballs = new ArrayList<>();

    private NPC frozenDemon;
    private NPC combatDemon;

    public IceDemonPuzzleHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.ICE_DEMON);
    }

    @Override
    public void reset()
    {
        unlitBraziers.clear();
        saplings.clear();
        icefiends.clear();
        pendingSnowballs.clear();
        frozenDemon = null;
        combatDemon = null;
    }

    public static int kindlingNeeded(int partySize)
    {
        return 54 + Math.max(0, partySize - 1) * 18;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        handleNpc(event.getNpc());
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        handleNpc(event.getNpc());
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        icefiends.remove(npc);
        if (frozenDemon == npc)
        {
            frozenDemon = null;
        }
        if (combatDemon == npc)
        {
            combatDemon = null;
        }
    }

    private void handleNpc(NPC npc)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_ICE_DEMON_FROZEN)
        {
            frozenDemon = npc;
        }
        else if (id == CoxConstants.NPC_ICE_DEMON_COMBAT)
        {
            combatDemon = npc;
            frozenDemon = null;
        }
        else if (id == CoxConstants.NPC_ICEFIEND)
        {
            icefiends.add(npc);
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
        int id = obj.getId();
        if (id == CoxConstants.OBJ_BRAZIER_UNLIT)
        {
            unlitBraziers.put(obj.getLocalLocation(), obj);
        }
        else if (id == CoxConstants.OBJ_BRAZIER_LIT)
        {
            unlitBraziers.remove(obj.getLocalLocation());
        }
        else if (id == CoxConstants.OBJ_ICE_SAPLING)
        {
            saplings.put(obj.getLocalLocation(), obj);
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
        unlitBraziers.remove(obj.getLocalLocation());
        saplings.remove(obj.getLocalLocation());
    }

    @Override
    public void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
        Projectile p = event.getProjectile();
        if (p == null || !projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        if (p.getId() == CoxConstants.SPOT_ICE_DEMON_ICEBALL && p.getTarget() != null)
        {
            WorldPoint targetWp = WorldPoint.fromLocal(client, p.getTarget());
            int ticks = Math.max(2, (p.getRemainingCycles() / 30) + 1);
            pendingSnowballs.add(new PendingAoE(targetWp, tick + ticks));
        }
    }

    @Override
    public void onGameTick(Client client, CoxConfig config, int tick)
    {
        pendingSnowballs.removeIf(aoe -> tick > aoe.expireTick);
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        List<CoxRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<CoxRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        boolean combatPhase = combatDemon != null && !combatDemon.isDead();
        boolean thawPhase = !combatPhase && frozenDemon != null && !frozenDemon.isDead();

        int partySize = Math.max(1, client.getVarbitValue(CoxConstants.VARBIT_PARTY_SIZE));
        int targetKindling = kindlingNeeded(partySize);
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        int carriedKindling = inv != null
                ? HelperRunePouchUtil.countItemInContainer(inv, CoxConstants.ITEM_KINDLING)
                : 0;

        if (config.solveIceDemonPuzzle() && thawPhase)
        {
            for (GameObject brazier : unlitBraziers.values())
            {
                boolean fiendAdjacent = isIcefiendNear(brazier.getWorldLocation());
                tiles.add(new CoxRoomSnapshot.TileHighlight(
                        brazier.getLocalLocation(),
                        brazier.getWorldLocation(),
                        fiendAdjacent ? Color.ORANGE : Color.GREEN,
                        fiendAdjacent ? "BRAZIER (FIEND)" : "LIGHT BRAZIER",
                        CoxRoomSnapshot.TileKind.PUZZLE
                ));
            }
            if (carriedKindling < targetKindling)
            {
                for (GameObject sapling : saplings.values())
                {
                    tiles.add(new CoxRoomSnapshot.TileHighlight(
                            sapling.getLocalLocation(),
                            sapling.getWorldLocation(),
                            Color.CYAN,
                            "CHOP KINDLING",
                            CoxRoomSnapshot.TileKind.GUIDE
                    ));
                }
            }
        }

        Set<WorldPoint> dangerSet = new HashSet<>();
        if (config.solveIceDemonPuzzle() && !pendingSnowballs.isEmpty())
        {
            for (PendingAoE aoe : pendingSnowballs)
            {
                CoxRoomGeometry.addSquareDangerTiles(
                        client, aoe.targetCenter, 1, Color.RED, tiles, dangerSet);
            }
            Player local = client.getLocalPlayer();
            if (local != null && local.getWorldLocation() != null && dangerSet.contains(local.getWorldLocation()))
            {
                WorldPoint safe = CoxRoomGeometry.findNearestSafeTile(local.getWorldLocation(), dangerSet, 4);
                if (safe != null)
                {
                    LocalPoint safeLp = LocalPoint.fromWorld(client.getTopLevelWorldView(), safe);
                    if (safeLp != null)
                    {
                        tiles.add(new CoxRoomSnapshot.TileHighlight(
                                safeLp, safe, Color.GREEN, "SAFE DODGE", CoxRoomSnapshot.TileKind.SAFE));
                    }
                }
            }
        }

        if (combatPhase)
        {
            npcs.add(new CoxRoomSnapshot.NpcHighlight(combatDemon, Color.CYAN, "FIRE / DEMONBANE", true, 0));
        }

        String instruction = combatPhase
                ? "Pray Range (forces Snowball) -> dodge 3x3 snowballs"
                : (thawPhase ? "Chop " + targetKindling + " kindling (" + carriedKindling + " carried) & light braziers"
                : "Ice Demon cleared");

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(combatPhase ? "Ice Demon (Combat)" : "Ice Demon (Thaw)")
                .instruction(instruction)
                .combatActive(combatPhase)
                .requiredOverhead(combatPhase ? Prayer.PROTECT_FROM_MISSILES : null)
                .recommendedGearStyle(combatPhase ? CoxCombatStyle.MAGIC : null)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .hudLines(thawPhase ? List.of("Kindling: " + carriedKindling + " / " + targetKindling) : List.of())
                .build();
    }

    private boolean isIcefiendNear(WorldPoint wp)
    {
        if (wp == null)
        {
            return false;
        }
        for (NPC fiend : icefiends)
        {
            if (fiend != null && !fiend.isDead() && fiend.getWorldLocation() != null
                    && fiend.getWorldLocation().distanceTo(wp) <= 2)
            {
                return true;
            }
        }
        return false;
    }
}
