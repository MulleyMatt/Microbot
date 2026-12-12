package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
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
 * Ba-Ba encounter handler:
 * - Protect from Melee vs Ba-Ba, Protect from Missiles during Rolling Stones / Baboons
 * - Auto Ranged switch on Cracked Boulders and Melee switch back on Ba-Ba
 * - Falling rock shadows, Banana peel traps, Rubble/Sarcophagus rock-throw cover, and Mind the Gap alerts
 */
public final class BabaHandler implements ToaRoomHandler
{
    private static final class FallingRock
    {
        final LocalPoint localPoint;
        final WorldPoint worldPoint;
        final int expireTick;

        FallingRock(LocalPoint localPoint, WorldPoint worldPoint, int expireTick)
        {
            this.localPoint = localPoint;
            this.worldPoint = worldPoint;
            this.expireTick = expireTick;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final List<FallingRock> fallingRocks = new ArrayList<>();
    private final Map<LocalPoint, WorldPoint> bananaPeels = new HashMap<>();
    private final Set<NPC> rubble = new HashSet<>();
    private final Set<NPC> rollingBoulders = new HashSet<>();
    private final Set<NPC> crackedBoulders = new HashSet<>();
    private final Set<NPC> baboons = new HashSet<>();
    private final Set<NPC> sarcophagi = new HashSet<>();

    private NPC baba;
    private int rockThrowUntilTick = -1;

    public BabaHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.BABA);
    }

    @Override
    public void reset()
    {
        baba = null;
        fallingRocks.clear();
        bananaPeels.clear();
        rubble.clear();
        rollingBoulders.clear();
        crackedBoulders.clear();
        baboons.clear();
        sarcophagi.clear();
        rockThrowUntilTick = -1;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        int id = npc.getId();
        if (id == ToaConstants.NPC_BABA || id == ToaConstants.NPC_BABA_COFFIN || id == ToaConstants.NPC_BABA_DIGGING)
        {
            baba = npc;
        }
        else if (id == ToaConstants.NPC_BABA_BOULDER)
        {
            rollingBoulders.add(npc);
        }
        else if (id == ToaConstants.NPC_BABA_BOULDER_WEAK)
        {
            crackedBoulders.add(npc);
        }
        else if (ToaConstants.BABA_RUBBLE_NPC_IDS.contains(id))
        {
            rubble.add(npc);
        }
        else if (id == ToaConstants.NPC_BABA_BABOON)
        {
            baboons.add(npc);
        }
        else if (id == ToaConstants.NPC_BABA_SARC)
        {
            sarcophagi.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == baba)
        {
            baba = null;
        }
        rollingBoulders.remove(npc);
        crackedBoulders.remove(npc);
        rubble.remove(npc);
        baboons.remove(npc);
        sarcophagi.remove(npc);
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj.getId() == ObjectID.TOA_BABA_BANANA_PEEL)
        {
            bananaPeels.put(obj.getLocalLocation(), obj.getWorldLocation());
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        if (event.getGameObject().getId() == ObjectID.TOA_BABA_BANANA_PEEL)
        {
            bananaPeels.remove(event.getGameObject().getLocalLocation());
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        int id = event.getGraphicsObject().getId();
        if (ToaConstants.BABA_ROCK_FALL_SPOT_IDS.contains(id))
        {
            LocalPoint lp = event.getGraphicsObject().getLocation();
            WorldPoint wp = WorldPoint.fromLocal(client, lp);
            fallingRocks.add(new FallingRock(lp, wp, tick + 5));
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
        if (id == SpotanimID.TOA_BABA_RANGED_TRAVEL || id == SpotanimID.TOA_BABA_BALLS_TRAVEL)
        {
            rockThrowUntilTick = tick + Math.max(2, p.getRemainingCycles() / 30 + 1);
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        fallingRocks.removeIf(r -> r.expireTick < tick);
        rollingBoulders.removeIf(n -> n == null || n.isDead());
        crackedBoulders.removeIf(n -> n == null || n.isDead());
        rubble.removeIf(n -> n == null || n.isDead());
        baboons.removeIf(n -> n == null || n.isDead());
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        boolean babaAlive = baba != null && !baba.isDead();
        boolean boulderPhase = babaAlive && (baba.getId() == ToaConstants.NPC_BABA_COFFIN
                || !crackedBoulders.isEmpty() || !rollingBoulders.isEmpty());

        Prayer overhead = null;
        if (babaAlive)
        {
            if (boulderPhase && !baboons.isEmpty())
            {
                overhead = Prayer.PROTECT_FROM_MISSILES;
            }
            else if (!boulderPhase)
            {
                overhead = Prayer.PROTECT_FROM_MELEE;
            }
        }

        ToaCombatStyle gearStyle = null;
        if (babaAlive)
        {
            gearStyle = !crackedBoulders.isEmpty() ? ToaCombatStyle.RANGED : ToaCombatStyle.MELEE;
        }

        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        for (FallingRock rock : fallingRocks)
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    rock.localPoint, rock.worldPoint, Color.RED, "ROCK", ToaRoomSnapshot.TileKind.DANGER));
        }
        for (Map.Entry<LocalPoint, WorldPoint> e : bananaPeels.entrySet())
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    e.getKey(), e.getValue(), Color.YELLOW, "PEEL", ToaRoomSnapshot.TileKind.DANGER));
        }
        for (NPC weak : crackedBoulders)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(weak, Color.GREEN, "SHOOT", true, 0));
        }
        for (NPC rub : rubble)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(
                    rub, tick <= rockThrowUntilTick ? Color.CYAN : Color.LIGHT_GRAY,
                    tick <= rockThrowUntilTick ? "STAND NEXT TO COVER!" : "RUBBLE", true, 0));
        }
        for (NPC sarc : sarcophagi)
        {
            if (sarc.getHealthScale() > 0 && sarc.getHealthRatio() >= 0)
            {
                boolean low = sarc.getHealthRatio() <= sarc.getHealthScale() / 2;
                npcs.add(new ToaRoomSnapshot.NpcHighlight(
                        sarc, low ? Color.RED : Color.GREEN, low ? "SARC LOW" : null, true, 0));
            }
        }

        int babaHpPct = -1;
        if (baba != null && baba.getHealthScale() > 0 && baba.getHealthRatio() >= 0)
        {
            babaHpPct = (baba.getHealthRatio() * 100) / baba.getHealthScale();
        }
        boolean nearGapThreshold = babaHpPct >= 0
                && ((babaHpPct >= 66 && babaHpPct <= 72) || (babaHpPct >= 33 && babaHpPct <= 39));

        String urgentText = null;
        Color urgentColor = null;
        if (tick <= rockThrowUntilTick)
        {
            urgentText = "ROCK THROW - STAND NEXT TO RUBBLE / SARCOPHAGUS!";
            urgentColor = Color.CYAN;
        }
        else if (nearGapThreshold)
        {
            urgentText = "MIND THE GAP (" + babaHpPct + "%) - MOVE OFF MIDDLE!";
            urgentColor = Color.ORANGE;
        }

        List<String> hudLines = new ArrayList<>();
        if (babaHpPct >= 0)
        {
            hudLines.add("Ba-Ba HP: ~" + babaHpPct + "%");
        }
        if (boulderPhase)
        {
            hudLines.add("Phase: Rolling Stones (Range cracked)");
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(boulderPhase ? "Ba-Ba (Boulders)" : "Ba-Ba")
                .instruction(boulderPhase
                        ? "Shoot green cracked boulders"
                        : "Pray Melee; hug rubble for Rock Throw; mind 66%/33% gap")
                .combatActive(babaAlive)
                .requiredOverhead(overhead)
                .recommendedGearStyle(gearStyle)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .build();
    }
}
