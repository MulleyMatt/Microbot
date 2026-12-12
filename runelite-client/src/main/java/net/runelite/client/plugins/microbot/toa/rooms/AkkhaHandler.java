package net.runelite.client.plugins.microbot.toa.rooms;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.toa.ToaCombatStyle;
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaConstants;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;
import net.runelite.client.util.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Akkha encounter handler:
 * - Overhead prayer synced to live Akkha combat style (Melee/Range/Magic) & Enrage raid-level rule
 * - Automatic gear switching to counter Akkha's overhead prayer (or Melee during Enrage)
 * - Memory Blast quadrant sequence recorder & live safe-quadrant tile overlay
 * - Trailing Orbs & Enrage Unstable Orbs danger markers + nearest safe tile
 */
public final class AkkhaHandler implements ToaRoomHandler
{
    @Getter
    @RequiredArgsConstructor
    public enum Quadrant
    {
        NW_FIRE("NW", "Fire", Color.RED),
        NE_SHADOW("NE", "Shadow", Color.MAGENTA),
        SE_LIGHTNING("SE", "Lightning", Color.YELLOW),
        SW_ICE("SW", "Ice", Color.CYAN);

        private final String dirLabel;
        private final String elementName;
        private final Color color;
    }

    private final List<Quadrant> memorySequence = new ArrayList<>(6);
    private final Map<Quadrant, LocalPoint> quadrantSymbolTiles = new HashMap<>();
    private final Set<NPC> shadows = new HashSet<>();
    private final Set<NPC> orbs = new HashSet<>();

    private NPC akkha;
    private int memoryBlastStepIndex = 0;
    private int lastGlowTick = -1;
    private int lastBlastTick = -1;
    private boolean memoryBlastActive = false;

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.AKKHA);
    }

    @Override
    public void reset()
    {
        akkha = null;
        shadows.clear();
        orbs.clear();
        clearMemorySequence();
    }

    private void clearMemorySequence()
    {
        memorySequence.clear();
        memoryBlastStepIndex = 0;
        lastGlowTick = -1;
        lastBlastTick = -1;
        memoryBlastActive = false;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        int id = npc.getId();
        if (isAkkhaMainNpc(id))
        {
            akkha = npc;
            if (isAkkhaEnrage(id))
            {
                clearMemorySequence();
            }
        }
        else if (id == ToaConstants.NPC_AKKHA_SHADOW || id == ToaConstants.NPC_AKKHA_SHADOW_ENRAGE)
        {
            shadows.add(npc);
        }
        else if (id == ToaConstants.NPC_AKKHA_ENRAGE_ORB || ToaConstants.AKKHA_TRAIL_ORB_IDS.contains(id))
        {
            orbs.add(npc);
        }
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (isAkkhaMainNpc(npc.getId()))
        {
            akkha = npc;
            if (isAkkhaEnrage(npc.getId()))
            {
                clearMemorySequence();
            }
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == akkha)
        {
            akkha = null;
        }
        shadows.remove(npc);
        orbs.remove(npc);
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        Quadrant q = quadrantForGlowObject(obj.getId());
        if (q != null)
        {
            quadrantSymbolTiles.put(q, obj.getLocalLocation());
            recordMemoryGlow(q, tick);
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        int id = event.getGraphicsObject().getId();
        if (id == SpotanimID.AKKHA_BURN
                || id == SpotanimID.AKKHA_DARKNESS
                || id == SpotanimID.AKKHA_LIGHTNING
                || id == SpotanimID.AKKHA_FREEZE)
        {
            advanceMemoryBlastStep(tick);
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        String clean = Text.removeTags(event.getMessage());
        if (clean.contains("Sections of the room start to glow"))
        {
            clearMemorySequence();
            memoryBlastActive = true;
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        shadows.removeIf(n -> n == null || n.isDead());
        orbs.removeIf(n -> n == null || n.isDead());
        if (memoryBlastActive && akkha != null && akkha.getId() != ToaConstants.NPC_AKKHA_SPAWN
                && !memorySequence.isEmpty() && memoryBlastStepIndex >= memorySequence.size())
        {
            clearMemorySequence();
        }
    }

    public void recordMemoryGlow(Quadrant q, int tick)
    {
        if (q == null)
        {
            return;
        }
        if (tick == lastGlowTick)
        {
            return;
        }
        if (memoryBlastStepIndex > 0 && memoryBlastStepIndex >= memorySequence.size())
        {
            clearMemorySequence();
        }
        if (memorySequence.isEmpty() || memorySequence.get(memorySequence.size() - 1) != q)
        {
            memorySequence.add(q);
            lastGlowTick = tick;
            memoryBlastActive = true;
        }
    }

    public void advanceMemoryBlastStep(int tick)
    {
        if (!memoryBlastActive || tick == lastBlastTick)
        {
            return;
        }
        lastBlastTick = tick;
        memoryBlastStepIndex++;
        if (memoryBlastStepIndex >= memorySequence.size())
        {
            clearMemorySequence();
        }
    }

    public List<Quadrant> getMemorySequence()
    {
        return Collections.unmodifiableList(memorySequence);
    }

    public Quadrant getCurrentSafeQuadrant()
    {
        if (!memoryBlastActive || memoryBlastStepIndex < 0 || memoryBlastStepIndex >= memorySequence.size())
        {
            return null;
        }
        return memorySequence.get(memoryBlastStepIndex);
    }

    public Quadrant getNextSafeQuadrant()
    {
        int nextIdx = memoryBlastStepIndex + 1;
        if (!memoryBlastActive || nextIdx < 0 || nextIdx >= memorySequence.size())
        {
            return null;
        }
        return memorySequence.get(nextIdx);
    }

    public static Quadrant quadrantForGlowObject(int objId)
    {
        switch (objId)
        {
            case ObjectID.AKKHA_SYMBOL_GLOW_BURN:
                return Quadrant.NW_FIRE;
            case ObjectID.AKKHA_SYMBOL_GLOW_DARKNESS:
                return Quadrant.NE_SHADOW;
            case ObjectID.AKKHA_SYMBOL_GLOW_LIGHTNING:
                return Quadrant.SE_LIGHTNING;
            case ObjectID.AKKHA_SYMBOL_GLOW_FREEZE:
                return Quadrant.SW_ICE;
            default:
                return null;
        }
    }

    public static Prayer resolveAkkhaOverhead(int akkhaNpcId, int raidLevel, boolean enrageRedemptionAt300Plus)
    {
        switch (akkhaNpcId)
        {
            case ToaConstants.NPC_AKKHA_MELEE:
                return Prayer.PROTECT_FROM_MELEE;
            case ToaConstants.NPC_AKKHA_RANGE:
                return Prayer.PROTECT_FROM_MISSILES;
            case ToaConstants.NPC_AKKHA_MAGE:
                return Prayer.PROTECT_FROM_MAGIC;
            case ToaConstants.NPC_AKKHA_ENRAGE_SPAWN:
            case ToaConstants.NPC_AKKHA_ENRAGE_INITIAL:
            case ToaConstants.NPC_AKKHA_ENRAGE:
                if (raidLevel < 300)
                {
                    return Prayer.PROTECT_FROM_MAGIC;
                }
                return enrageRedemptionAt300Plus ? Prayer.REDEMPTION : null;
            default:
                return null;
        }
    }

    public static ToaCombatStyle resolveAkkhaGearStyle(int akkhaNpcId, boolean targetingShadow)
    {
        if (isAkkhaEnrage(akkhaNpcId))
        {
            return ToaCombatStyle.MELEE;
        }
        if (targetingShadow)
        {
            return ToaCombatStyle.MAGIC;
        }
        switch (akkhaNpcId)
        {
            case ToaConstants.NPC_AKKHA_MELEE:
                return ToaCombatStyle.MAGIC;
            case ToaConstants.NPC_AKKHA_MAGE:
                return ToaCombatStyle.RANGED;
            case ToaConstants.NPC_AKKHA_RANGE:
                return ToaCombatStyle.MELEE;
            default:
                return null;
        }
    }

    private static boolean isAkkhaMainNpc(int npcId)
    {
        return npcId == ToaConstants.NPC_AKKHA_SPAWN
                || npcId == ToaConstants.NPC_AKKHA_MELEE
                || npcId == ToaConstants.NPC_AKKHA_RANGE
                || npcId == ToaConstants.NPC_AKKHA_MAGE
                || isAkkhaEnrage(npcId);
    }

    private static boolean isAkkhaEnrage(int npcId)
    {
        return npcId == ToaConstants.NPC_AKKHA_ENRAGE_SPAWN
                || npcId == ToaConstants.NPC_AKKHA_ENRAGE_INITIAL
                || npcId == ToaConstants.NPC_AKKHA_ENRAGE;
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        int raidLevel = client.getVarbitValue(ToaConstants.VARBIT_RAID_LEVEL);
        boolean alive = akkha != null && !akkha.isDead();
        int akkhaId = alive ? akkha.getId() : -1;
        boolean enrage = isAkkhaEnrage(akkhaId);

        Actor interacting = client.getLocalPlayer() != null ? client.getLocalPlayer().getInteracting() : null;
        boolean targetingShadow = interacting instanceof NPC
                && (((NPC) interacting).getId() == ToaConstants.NPC_AKKHA_SHADOW
                || ((NPC) interacting).getId() == ToaConstants.NPC_AKKHA_SHADOW_ENRAGE);

        Prayer overhead = alive
                ? resolveAkkhaOverhead(akkhaId, raidLevel, config.akkhaEnrageRedemptionAt300Plus())
                : null;
        ToaCombatStyle gearStyle = alive ? resolveAkkhaGearStyle(akkhaId, targetingShadow) : null;

        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        Set<WorldPoint> orbDanger = new HashSet<>();
        for (NPC orb : orbs)
        {
            if (orb.getWorldLocation() != null)
            {
                orbDanger.add(orb.getWorldLocation());
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        orb.getLocalLocation(), orb.getWorldLocation(), Color.ORANGE, "ORB",
                        ToaRoomSnapshot.TileKind.DANGER));
            }
        }

        WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
        if (playerWp != null && orbDanger.contains(playerWp))
        {
            WorldPoint safe = ToaSafeTileSolver.findNearestSafeTile(playerWp, orbDanger, Collections.emptySet(), 3);
            if (safe != null)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        null, safe, Color.GREEN, "SAFE", ToaRoomSnapshot.TileKind.SAFE));
            }
        }

        Quadrant currentSafe = getCurrentSafeQuadrant();
        Quadrant nextSafe = getNextSafeQuadrant();
        if (currentSafe != null && quadrantSymbolTiles.containsKey(currentSafe))
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    quadrantSymbolTiles.get(currentSafe),
                    null,
                    Color.GREEN,
                    "STAND " + currentSafe.getDirLabel(),
                    ToaRoomSnapshot.TileKind.SAFE
            ));
        }
        if (nextSafe != null && nextSafe != currentSafe && quadrantSymbolTiles.containsKey(nextSafe))
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    quadrantSymbolTiles.get(nextSafe),
                    null,
                    Color.CYAN,
                    "NEXT " + nextSafe.getDirLabel(),
                    ToaRoomSnapshot.TileKind.GUIDE
            ));
        }

        for (NPC shadow : shadows)
        {
            if (shadow.getId() == ToaConstants.NPC_AKKHA_SHADOW)
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(shadow, Color.YELLOW, "SHADOW", true, 0));
            }
        }

        List<String> hudLines = new ArrayList<>();
        if (!memorySequence.isEmpty())
        {
            StringBuilder sb = new StringBuilder("Memory: ");
            for (int i = memoryBlastStepIndex; i < memorySequence.size(); i++)
            {
                if (i > memoryBlastStepIndex)
                {
                    sb.append(" -> ");
                }
                sb.append(memorySequence.get(i).getDirLabel());
            }
            hudLines.add(sb.toString());
        }

        String urgentText = null;
        Color urgentColor = null;
        if (currentSafe != null)
        {
            urgentText = "MEMORY BLAST: STAND " + currentSafe.getDirLabel() + " (" + currentSafe.getElementName() + ")";
            urgentColor = Color.CYAN;
        }
        else if (playerWp != null && orbDanger.contains(playerWp))
        {
            urgentText = "ORB ON TILE - STEP OFF!";
            urgentColor = Color.ORANGE;
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(enrage ? "Akkha (Enrage)" : "Akkha")
                .instruction(enrage
                        ? "Melee Akkha & dodge white unstable orbs"
                        : (currentSafe != null ? "Follow Memory Blast quadrants" : "Counter Akkha's overhead style"))
                .combatActive(alive)
                .requiredOverhead(overhead)
                .recommendedGearStyle(gearStyle)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .hudLines(hudLines)
                .build();
    }
}
