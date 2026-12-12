package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.plugins.microbot.toa.ToaCombatStyle;
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaConstants;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;
import net.runelite.client.util.Text;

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
 * The Wardens encounter handler (Phases 1, 2, 3, and Enrage):
 * - P1: Obelisk & UFO guidance, Charged Shot chat callouts
 * - P2: Instant Divine Projectile prayer re-enable (forcePrayerReset), standard Warden attacks,
 *       live Warden protection-based Magic/Ranged switching + Core Spec switching,
 *       Obelisk beam/lightning danger tiles + Lightning Skull cardinal safe tiles
 * - P3: Floor slam safe-side callouts (Left/Right/Center), Energy Siphons melee switch,
 *       Zebak/Akkha Phantom projectile prayer scheduling
 * - Enrage: Void broken-tile tracking + Red Lightning avoidance -> nearest SAFE tile highlight
 */
public final class WardensHandler implements ToaRoomHandler
{
    private static final class TimedTile
    {
        final LocalPoint localPoint;
        final WorldPoint worldPoint;
        final int expireTick;
        final String label;

        TimedTile(LocalPoint localPoint, WorldPoint worldPoint, int expireTick, String label)
        {
            this.localPoint = localPoint;
            this.worldPoint = worldPoint;
            this.expireTick = expireTick;
            this.label = label;
        }
    }

    private static final class ScheduledPrayer
    {
        final Prayer prayer;
        final int dueTick;
        final boolean forcedReset;

        ScheduledPrayer(Prayer prayer, int dueTick, boolean forcedReset)
        {
            this.prayer = prayer;
            this.dueTick = dueTick;
            this.forcedReset = forcedReset;
        }
    }

    private final HelperProjectileTracker projectileTracker;
    private final List<ScheduledPrayer> scheduledPrayers = new ArrayList<>();
    private final List<TimedTile> dangerSpots = new ArrayList<>();
    private final List<TimedTile> skullCenters = new ArrayList<>();
    private final Map<LocalPoint, WorldPoint> voidTiles = new HashMap<>();
    private final Map<LocalPoint, GameObject> ufoPyramids = new HashMap<>();
    private final Set<NPC> energySiphons = new HashSet<>();

    private NPC p1Obelisk;
    private NPC activeWarden;
    private NPC activeCore;
    private NPC phantomBoss;
    private int coreSpawnTick = -1;
    private boolean enrageActive = false;
    private boolean divineResetPending = false;
    private String slamInstruction = null;
    private int slamInstructionUntilTick = -1;
    private String chargedShotAlert = null;
    private int chargedShotUntilTick = -1;
    private Prayer p2FallbackPrayer = Prayer.PROTECT_FROM_MISSILES;

    public WardensHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.WARDENS_P1_P2, ToaRoom.WARDENS_P3_P4);
    }

    @Override
    public void reset()
    {
        p1Obelisk = null;
        activeWarden = null;
        activeCore = null;
        phantomBoss = null;
        coreSpawnTick = -1;
        enrageActive = false;
        divineResetPending = false;
        slamInstruction = null;
        slamInstructionUntilTick = -1;
        chargedShotAlert = null;
        chargedShotUntilTick = -1;
        p2FallbackPrayer = Prayer.PROTECT_FROM_MISSILES;
        scheduledPrayers.clear();
        dangerSpots.clear();
        skullCenters.clear();
        voidTiles.clear();
        ufoPyramids.clear();
        energySiphons.clear();
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        handleNpcUpdate(event.getNpc(), tick);
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        handleNpcUpdate(event.getNpc(), tick);
    }

    private void handleNpcUpdate(NPC npc, int tick)
    {
        int id = npc.getId();
        if (id == ToaConstants.NPC_WARDEN_P1_OBELISK)
        {
            p1Obelisk = npc;
        }
        else if (isActiveWardenId(id))
        {
            activeWarden = npc;
        }
        else if (id == ToaConstants.NPC_WARDEN_TUMEKEN_CORE || id == ToaConstants.NPC_WARDEN_ELIDINIS_CORE)
        {
            if (activeCore == null)
            {
                coreSpawnTick = tick;
            }
            activeCore = npc;
        }
        else if (id == ToaConstants.NPC_WARDEN_SIPHON_BLUE)
        {
            energySiphons.add(npc);
        }
        else if (id == ToaConstants.NPC_WARDEN_PHANTOM_ZEBAK || id == ToaConstants.NPC_WARDEN_PHANTOM_AKKHA)
        {
            phantomBoss = npc;
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == p1Obelisk) p1Obelisk = null;
        if (npc == activeWarden) activeWarden = null;
        if (npc == activeCore)
        {
            activeCore = null;
            coreSpawnTick = -1;
        }
        if (npc == phantomBoss) phantomBoss = null;
        energySiphons.remove(npc);
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        LocalPoint lp = obj.getLocalLocation();
        if (ToaConstants.WARDEN_BROKEN_TILE_OBJ_IDS.contains(id))
        {
            voidTiles.put(lp, obj.getWorldLocation());
            enrageActive = true;
        }
        else if (id == ObjectID.TOA_WARDENS_PYRAMID01 || id == ObjectID.TOA_WARDENS_PYRAMID02)
        {
            ufoPyramids.put(lp, obj);
        }
        else if (id == ObjectID.TOA_TILE01_WARNING01 || id == ObjectID.TOA_TILE01_WARNING02
                || id == ObjectID.TOA_TILE01_HIT01 || id == ObjectID.TOA_TILE01_HIT02
                || id == ObjectID.WARDENS_P3_INDICATOR || id == ObjectID.WARDENS_P3_INDICATOR_FINAL)
        {
            dangerSpots.add(new TimedTile(lp, obj.getWorldLocation(), tick + 4, null));
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        if (id == ObjectID.TOA_WARDENS_PYRAMID01 || id == ObjectID.TOA_WARDENS_PYRAMID02)
        {
            ufoPyramids.remove(obj.getLocalLocation());
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        int id = event.getGraphicsObject().getId();
        LocalPoint lp = event.getGraphicsObject().getLocation();
        WorldPoint wp = WorldPoint.fromLocal(client, lp);
        if (ToaConstants.WARDEN_P2_LIGHTNING_SPOT_IDS.contains(id))
        {
            dangerSpots.add(new TimedTile(lp, wp, tick + 4, null));
        }
        else if (ToaConstants.WARDEN_P3_LIGHTNING_SPOT_IDS.contains(id))
        {
            dangerSpots.add(new TimedTile(lp, wp, tick + 4, "LIGHTNING"));
            enrageActive = true;
        }
        else if (id == SpotanimID.FX_WARDENS_BOMB01
                || id == SpotanimID.FX_WARDENS_BOMB02
                || id == SpotanimID.FX_WARDENS_BOMB03)
        {
            skullCenters.add(new TimedTile(lp, wp, tick + 5, "SKULL"));
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if (event.getActor() != activeWarden)
        {
            return;
        }
        int anim = activeWarden.getAnimation();
        if (anim == AnimationID.NPC_WARDENS_RANGED01)
        {
            p2FallbackPrayer = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (anim == AnimationID.NPC_WARDENS_MAGIC01)
        {
            p2FallbackPrayer = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (anim == AnimationID.NPC_WARDENS_ATTACKRIGHT01 || anim == AnimationID.NPC_WARDENS_ATTACKRIGHT02)
        {
            slamInstruction = "SLAM EAST -> STAND LEFT";
            slamInstructionUntilTick = tick + 4;
        }
        else if (anim == AnimationID.NPC_WARDENS_ATTACKLEFT01 || anim == AnimationID.NPC_WARDENS_ATTACKLEFT02)
        {
            slamInstruction = "SLAM WEST -> STAND RIGHT";
            slamInstructionUntilTick = tick + 4;
        }
        else if (anim == AnimationID.NPC_WARDENS_ATTACKCENTER01 || anim == AnimationID.NPC_WARDENS_ATTACKCENTER02)
        {
            slamInstruction = "SLAM BOTH -> STAND CENTER";
            slamInstructionUntilTick = tick + 4;
        }
        else if (anim == AnimationID.NPC_WARDENS_ENRAGING01 || anim == AnimationID.NPC_WARDENS_ENRAGED01)
        {
            enrageActive = true;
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
        boolean forcedReset = false;

        // P2 Divine Projectiles (Warden drops your overhead, so forcePrayerReset = true!)
        if (id == SpotanimID.TOA_WARDENS_PRAYER_MELEE_TRAVEL)
        {
            prayer = Prayer.PROTECT_FROM_MELEE;
            forcedReset = true;
        }
        else if (id == SpotanimID.TOA_WARDENS_PRAYER_RANGED_TRAVEL)
        {
            prayer = Prayer.PROTECT_FROM_MISSILES;
            forcedReset = true;
        }
        else if (id == SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL
                || id == SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL_SMALL)
        {
            prayer = Prayer.PROTECT_FROM_MAGIC;
            forcedReset = true;
        }
        else if (id == SpotanimID.PROJECTILE_WARDEN_RANGED01)
        {
            prayer = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (ToaConstants.ZEBAK_MAGE_PROJ_IDS.contains(id) || id == SpotanimID.AKKHA_MAGIC_TRAVEL)
        {
            prayer = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (ToaConstants.ZEBAK_RANGE_PROJ_IDS.contains(id) || id == SpotanimID.AKKHA_RANGED_TRAVEL)
        {
            prayer = Prayer.PROTECT_FROM_MISSILES;
        }

        if (prayer != null)
        {
            scheduledPrayers.add(new ScheduledPrayer(prayer, tick + ticksUntilHit, forcedReset));
            scheduledPrayers.sort(Comparator.comparingInt(a -> a.dueTick));
            if (forcedReset)
            {
                divineResetPending = true;
            }
            p2FallbackPrayer = prayer;
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        String clean = Text.removeTags(event.getMessage());
        if (clean.contains("A large ball of energy is shot your way"))
        {
            chargedShotAlert = "CHARGED SHOT INCOMING - CHECK HEALTH!";
            chargedShotUntilTick = tick + 6;
        }
        else if (clean.contains("your prayers have been disabled") || clean.contains("prayer has been disabled"))
        {
            divineResetPending = true;
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        scheduledPrayers.removeIf(a -> a.dueTick < tick);
        dangerSpots.removeIf(t -> t.expireTick < tick);
        skullCenters.removeIf(t -> t.expireTick < tick);
        energySiphons.removeIf(n -> n == null || n.isDead());

        if (slamInstructionUntilTick >= 0 && tick > slamInstructionUntilTick)
        {
            slamInstruction = null;
            slamInstructionUntilTick = -1;
        }
        if (chargedShotUntilTick >= 0 && tick > chargedShotUntilTick)
        {
            chargedShotAlert = null;
            chargedShotUntilTick = -1;
        }
    }

    private static boolean isActiveWardenId(int id)
    {
        return id == ToaConstants.NPC_WARDEN_ELIDINIS_P1
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P1
                || id == ToaConstants.NPC_WARDEN_ELIDINIS_P2_MAGE
                || id == ToaConstants.NPC_WARDEN_ELIDINIS_P2_RANGE
                || id == ToaConstants.NPC_WARDEN_ELIDINIS_P2_EXPOSED
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P2_MAGE
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P2_RANGE
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P2_EXPOSED
                || id == ToaConstants.NPC_WARDEN_ELIDINIS_P3
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P3
                || id == ToaConstants.NPC_WARDEN_ELIDINIS_P3_CHARGING
                || id == ToaConstants.NPC_WARDEN_TUMEKEN_P3_CHARGING;
    }

    public static ToaCombatStyle resolveWardensGearStyle(
            ToaRoom activeRoom,
            int activeWardenId,
            boolean coreActive,
            boolean siphonsActive,
            boolean p1ObeliskActive,
            ToaConfig config)
    {
        if (coreActive)
        {
            return config.autoCoreSpecSwitch() ? ToaCombatStyle.CORE_SPEC : ToaCombatStyle.MELEE;
        }
        if (activeRoom == ToaRoom.WARDENS_P1_P2)
        {
            if (activeWardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P2_RANGE
                    || activeWardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_RANGE)
            {
                return ToaCombatStyle.MAGIC;
            }
            if (activeWardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P2_MAGE
                    || activeWardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_MAGE)
            {
                return ToaCombatStyle.RANGED;
            }
            if (p1ObeliskActive)
            {
                return ToaCombatStyle.RANGED;
            }
            return null;
        }
        if (activeRoom == ToaRoom.WARDENS_P3_P4)
        {
            if (siphonsActive)
            {
                return ToaCombatStyle.MELEE;
            }
            if (activeWardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P3
                    || activeWardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P3
                    || activeWardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P3_CHARGING
                    || activeWardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P3_CHARGING)
            {
                ToaConfig.WardensP3Style pref = config.wardensP3PreferredStyle();
                return pref != null ? pref.getCombatStyle() : ToaCombatStyle.RANGED;
            }
        }
        return null;
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        boolean p1ObeliskActive = p1Obelisk != null && !p1Obelisk.isDead();
        boolean wardenAlive = activeWarden != null && !activeWarden.isDead();
        int wardenId = wardenAlive ? activeWarden.getId() : -1;
        boolean coreActive = activeCore != null && !activeCore.isDead();
        boolean siphonsActive = !energySiphons.isEmpty();

        boolean combatActive = p1ObeliskActive || wardenAlive || coreActive;
        ToaCombatStyle gearStyle = resolveWardensGearStyle(
                activeRoom, wardenId, coreActive, siphonsActive, p1ObeliskActive, config);

        Prayer overhead = null;
        Prayer upcoming = null;
        int upcomingDelta = -1;
        boolean forceReset = divineResetPending;
        divineResetPending = false;

        if (!scheduledPrayers.isEmpty())
        {
            ScheduledPrayer first = scheduledPrayers.get(0);
            overhead = first.prayer;
            if (first.forcedReset)
            {
                forceReset = true;
            }
            for (int i = 1; i < scheduledPrayers.size(); i++)
            {
                ScheduledPrayer next = scheduledPrayers.get(i);
                if (next.prayer != overhead)
                {
                    upcoming = next.prayer;
                    upcomingDelta = Math.max(1, next.dueTick - tick);
                    break;
                }
            }
        }
        else if (activeRoom == ToaRoom.WARDENS_P1_P2 && wardenAlive && !coreActive
                && (wardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_MAGE
                || wardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_RANGE
                || wardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P2_MAGE
                || wardenId == ToaConstants.NPC_WARDEN_ELIDINIS_P2_RANGE))
        {
            WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
            if ((wardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_MAGE || wardenId == ToaConstants.NPC_WARDEN_TUMEKEN_P2_RANGE)
                    && playerWp != null && activeWarden.getWorldLocation() != null
                    && activeWarden.getWorldLocation().distanceTo(playerWp) <= 6)
            {
                overhead = Prayer.PROTECT_FROM_MELEE;
            }
            else
            {
                overhead = p2FallbackPrayer;
            }
        }

        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        Set<WorldPoint> dangerSet = new HashSet<>(voidTiles.values());
        for (TimedTile d : dangerSpots)
        {
            if (d.worldPoint != null)
            {
                dangerSet.add(d.worldPoint);
            }
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    d.localPoint, d.worldPoint, Color.RED, d.label, ToaRoomSnapshot.TileKind.DANGER));
        }

        for (LocalPoint ufoLp : ufoPyramids.keySet())
        {
            tiles.add(new ToaRoomSnapshot.TileHighlight(
                    ufoLp, null, Color.ORANGE, "UFO", ToaRoomSnapshot.TileKind.DANGER));
        }

        for (TimedTile skull : skullCenters)
        {
            if (skull.worldPoint != null)
            {
                for (WorldPoint safe : ToaSafeTileSolver.computeWardenSkullSafeTiles(skull.worldPoint, dangerSet))
                {
                    tiles.add(new ToaRoomSnapshot.TileHighlight(
                            null, safe, Color.GREEN, "SKULL SAFE", ToaRoomSnapshot.TileKind.SAFE));
                }
            }
        }

        for (NPC siphon : energySiphons)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(siphon, Color.GREEN, "MELEE SIPHON", true, 0));
        }
        if (coreActive)
        {
            npcs.add(new ToaRoomSnapshot.NpcHighlight(activeCore, Color.CYAN, "SPEC CORE!", true, 0));
        }

        WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
        if (enrageActive && playerWp != null && dangerSet.contains(playerWp))
        {
            WorldPoint safe = ToaSafeTileSolver.findNearestSafeTile(
                    playerWp, dangerSet, new HashSet<>(voidTiles.values()), 5);
            if (safe != null)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        null, safe, Color.GREEN, "SAFE", ToaRoomSnapshot.TileKind.SAFE));
            }
        }

        String phaseLabel;
        if (activeRoom == ToaRoom.WARDENS_P1_P2)
        {
            phaseLabel = coreActive ? "Wardens P2 (CORE)" : (p1ObeliskActive ? "Wardens P1 (Obelisk)" : "Wardens P2");
        }
        else
        {
            phaseLabel = enrageActive ? "Wardens P4 (Enrage)" : "Wardens P3";
        }

        String instruction = slamInstruction != null ? slamInstruction
                : (coreActive ? "Dump DDS/Melee specs on Core!"
                : (siphonsActive ? "Melee reverse Energy Siphons!"
                : (enrageActive ? "Dodge red lightning & void rows" : "Follow Warden prayer & safe tiles")));

        String urgentText = chargedShotAlert;
        Color urgentColor = chargedShotAlert != null ? Color.ORANGE : null;
        if (urgentText == null && slamInstruction != null)
        {
            urgentText = slamInstruction;
            urgentColor = Color.CYAN;
        }
        else if (urgentText == null && enrageActive && playerWp != null && dangerSet.contains(playerWp))
        {
            urgentText = "LIGHTNING / VOID - MOVE TO GREEN TILE!";
            urgentColor = Color.RED;
        }

        List<String> hudLines = new ArrayList<>();
        if (coreActive && coreSpawnTick >= 0 && activeWarden != null && activeWarden.getHealthScale() > 0)
        {
            int hpPct = (activeWarden.getHealthRatio() * 100) / activeWarden.getHealthScale();
            int maxExposure = hpPct >= 80 ? 21 : (hpPct >= 60 ? 29 : 37);
            int rem = Math.max(0, maxExposure - (tick - coreSpawnTick));
            hudLines.add("Core Exposure: " + rem + "t");
        }
        if (siphonsActive)
        {
            hudLines.add("Siphons Left: " + energySiphons.size());
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(phaseLabel)
                .instruction(instruction)
                .combatActive(combatActive)
                .requiredOverhead(overhead)
                .upcomingOverhead(upcoming)
                .upcomingOverheadTicks(upcomingDelta)
                .forcePrayerReset(forceReset)
                .recommendedGearStyle(gearStyle)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .hudLines(hudLines)
                .build();
    }
}
