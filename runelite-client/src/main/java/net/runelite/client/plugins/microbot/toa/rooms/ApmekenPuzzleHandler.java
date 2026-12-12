package net.runelite.client.plugins.microbot.toa.rooms;

import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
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
import net.runelite.client.util.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Path of Apmeken helper:
 * - Weakness color coding & auto gear style matching player's targeted baboon
 * - Smart overhead prayer against incoming baboon ranged/magic projectiles & melee brawlers
 * - Apmeken's Sight alerts for Shaking Pillars, Gas Vents, and Player Corruption
 * - Volatile 3x3 blast warning & Venom pool highlights
 */
public final class ApmekenPuzzleHandler implements ToaRoomHandler
{
    public enum SightIssue
    {
        NONE,
        PILLARS,
        VENTS,
        CORRUPTION
    }

    private final HelperProjectileTracker projectileTracker;
    private final Set<NPC> baboons = new HashSet<>();
    private final Map<LocalPoint, GameObject> venomPools = new HashMap<>();
    private final Set<LocalPoint> shakingPillars = new HashSet<>();
    private final Set<LocalPoint> activeVentLocations = new HashSet<>();

    private int currentWave = 0;
    private SightIssue sightIssue = SightIssue.NONE;
    private int sightClearTick = -1;
    private Prayer scheduledProjectilePrayer = null;
    private int scheduledPrayerTick = -1;

    public ApmekenPuzzleHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.APMEKEN);
    }

    @Override
    public void reset()
    {
        baboons.clear();
        venomPools.clear();
        shakingPillars.clear();
        activeVentLocations.clear();
        currentWave = 0;
        sightIssue = SightIssue.NONE;
        sightClearTick = -1;
        scheduledProjectilePrayer = null;
        scheduledPrayerTick = -1;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (classifyBaboonCounterStyle(npc.getId()) != null || npc.getId() == ToaConstants.NPC_BABOON_THRALL)
        {
            baboons.add(npc);
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        baboons.remove(event.getNpc());
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        LocalPoint lp = obj.getLocalLocation();
        if (id == ObjectID.TOA_PATH_APMEKEN_VENOM_POOL)
        {
            venomPools.put(lp, obj);
        }
        else if (id == ObjectID.TOA_PATH_APMEKEN_PILLAR_SHAKING)
        {
            shakingPillars.add(lp);
            sightIssue = SightIssue.PILLARS;
            sightClearTick = tick + 15;
        }
        else if (id == ObjectID.TOA_PATH_APMEKEN_PILLAR || id == ObjectID.TOA_PATH_APMEKEN_PILLAR_NO_REPAIR)
        {
            shakingPillars.remove(lp);
            if (shakingPillars.isEmpty() && sightIssue == SightIssue.PILLARS)
            {
                sightIssue = SightIssue.NONE;
            }
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        if (id == ObjectID.TOA_PATH_APMEKEN_VENOM_POOL)
        {
            venomPools.remove(obj.getLocalLocation());
        }
        else if (id == ObjectID.TOA_PATH_APMEKEN_PILLAR_SHAKING)
        {
            shakingPillars.remove(obj.getLocalLocation());
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        int id = event.getGraphicsObject().getId();
        if (id == SpotanimID.TOA_PATH_APMEKEN_SIGHT_FLOOR || id == SpotanimID.TOA_PATH_APMEKEN_GAS)
        {
            activeVentLocations.add(event.getGraphicsObject().getLocation());
            sightIssue = SightIssue.VENTS;
            sightClearTick = tick + 15;
        }
        else if (id == SpotanimID.TOA_PATH_APMEKEN_GAIN_CURSED)
        {
            sightIssue = SightIssue.CORRUPTION;
            sightClearTick = tick + 15;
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
        if (ToaConstants.APMEKEN_BABOON_RANGED_PROJ_IDS.contains(id))
        {
            scheduledProjectilePrayer = Prayer.PROTECT_FROM_MISSILES;
            scheduledPrayerTick = tick + Math.max(1, p.getRemainingCycles() / 30);
        }
        else if (ToaConstants.APMEKEN_BABOON_MAGE_PROJ_IDS.contains(id))
        {
            scheduledProjectilePrayer = Prayer.PROTECT_FROM_MAGIC;
            scheduledPrayerTick = tick + Math.max(1, p.getRemainingCycles() / 30);
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        String clean = Text.removeTags(event.getMessage());
        if (clean.contains("You sense an issue somewhere in the room"))
        {
            sightClearTick = tick + 18;
        }
        else if (clean.contains("repair") || clean.contains("roof") || clean.contains("fixed"))
        {
            if (clean.contains("Apmeken") || clean.contains("issue"))
            {
                sightIssue = SightIssue.NONE;
            }
        }
        else if (clean.startsWith("Wave: "))
        {
            try
            {
                currentWave = Integer.parseInt(clean.replace("Wave:", "").trim());
            }
            catch (NumberFormatException ignored)
            {
            }
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        baboons.removeIf(n -> n == null || n.isDead());
        if (scheduledPrayerTick >= 0 && tick > scheduledPrayerTick + 2)
        {
            scheduledProjectilePrayer = null;
            scheduledPrayerTick = -1;
        }
        if (sightClearTick >= 0 && tick > sightClearTick)
        {
            sightIssue = SightIssue.NONE;
            activeVentLocations.clear();
            sightClearTick = -1;
        }
    }

    /**
     * Pure helper returning the optimal combat style to kill a given Apmeken baboon NPC ID.
     */
    public static ToaCombatStyle classifyBaboonCounterStyle(int npcId)
    {
        if (ToaConstants.APMEKEN_MELEE_BABOON_IDS.contains(npcId))
        {
            return ToaCombatStyle.MAGIC;
        }
        if (ToaConstants.APMEKEN_RANGED_BABOON_IDS.contains(npcId))
        {
            return ToaCombatStyle.MELEE;
        }
        if (ToaConstants.APMEKEN_MAGE_BABOON_IDS.contains(npcId)
                || npcId == ToaConstants.NPC_BABOON_SHAMAN
                || npcId == ToaConstants.NPC_BABOON_VOLATILE
                || npcId == ToaConstants.NPC_BABOON_CURSED)
        {
            return ToaCombatStyle.RANGED;
        }
        return null;
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        List<ToaRoomSnapshot.NpcHighlight> npcs = new ArrayList<>();

        WorldPoint playerWp = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldLocation() : null;
        Actor target = client.getLocalPlayer() != null ? client.getLocalPlayer().getInteracting() : null;
        ToaCombatStyle recommendedGear = null;
        if (target instanceof NPC)
        {
            recommendedGear = classifyBaboonCounterStyle(((NPC) target).getId());
        }

        boolean meleeNear = false;
        int rangedCount = 0;
        int mageCount = 0;

        for (NPC npc : baboons)
        {
            if (npc == null || npc.isDead())
            {
                continue;
            }
            int id = npc.getId();
            if (ToaConstants.APMEKEN_MELEE_BABOON_IDS.contains(id))
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, Color.RED, "MAGE", true, 0));
                if (playerWp != null && npc.getWorldLocation() != null
                        && npc.getWorldLocation().distanceTo(playerWp) <= 3)
                {
                    meleeNear = true;
                }
            }
            else if (ToaConstants.APMEKEN_RANGED_BABOON_IDS.contains(id))
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, Color.GREEN, "MELEE", true, 0));
                rangedCount++;
            }
            else if (ToaConstants.APMEKEN_MAGE_BABOON_IDS.contains(id))
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, new Color(80, 160, 255), "RANGE", true, 0));
                mageCount++;
            }
            else if (id == ToaConstants.NPC_BABOON_SHAMAN)
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, Color.CYAN, "SHAMAN (RANGE!)", true, 0));
                mageCount++;
            }
            else if (id == ToaConstants.NPC_BABOON_VOLATILE)
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, Color.YELLOW, "VOLATILE 3x3", true, 1));
            }
            else if (id == ToaConstants.NPC_BABOON_CURSED)
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, new Color(180, 90, 255), "CURSED (RANGE)", true, 0));
            }
            else if (id == ToaConstants.NPC_BABOON_THRALL)
            {
                npcs.add(new ToaRoomSnapshot.NpcHighlight(npc, Color.LIGHT_GRAY, "THRALL", false, 0));
                if (playerWp != null && npc.getWorldLocation() != null
                        && npc.getWorldLocation().distanceTo(playerWp) <= 2)
                {
                    meleeNear = true;
                }
            }
        }

        if (config.showApmekenHelper())
        {
            for (LocalPoint lp : venomPools.keySet())
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, new Color(60, 200, 60), "VENOM", ToaRoomSnapshot.TileKind.DANGER));
            }
            for (LocalPoint lp : shakingPillars)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.MAGENTA, "REPAIR (HAMMER)", ToaRoomSnapshot.TileKind.PUZZLE));
            }
            for (LocalPoint lp : activeVentLocations)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.CYAN, "POUR POTION", ToaRoomSnapshot.TileKind.PUZZLE));
            }
        }

        Prayer overhead = null;
        if (scheduledProjectilePrayer != null && scheduledPrayerTick >= tick)
        {
            overhead = scheduledProjectilePrayer;
        }
        else if (meleeNear)
        {
            overhead = Prayer.PROTECT_FROM_MELEE;
        }
        else if (mageCount > 0 && mageCount >= rangedCount)
        {
            overhead = Prayer.PROTECT_FROM_MAGIC;
        }
        else if (rangedCount > 0)
        {
            overhead = Prayer.PROTECT_FROM_MISSILES;
        }
        else if (!baboons.isEmpty())
        {
            overhead = Prayer.PROTECT_FROM_MELEE;
        }

        String urgentText = null;
        Color urgentColor = null;
        if (sightIssue == SightIssue.PILLARS)
        {
            urgentText = "APMEKEN SIGHT: REPAIR SHAKING PILLAR!";
            urgentColor = Color.MAGENTA;
        }
        else if (sightIssue == SightIssue.VENTS)
        {
            urgentText = "APMEKEN SIGHT: POUR POTION ON VENT!";
            urgentColor = Color.CYAN;
        }
        else if (sightIssue == SightIssue.CORRUPTION)
        {
            urgentText = "APMEKEN SIGHT: DEATH-DOT & CURE CORRUPTION!";
            urgentColor = Color.RED;
        }

        List<String> hudLines = new ArrayList<>();
        if (currentWave > 0)
        {
            hudLines.add("Wave: " + currentWave + "/8");
        }
        hudLines.add("Baboons Alive: " + baboons.size());

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Path of Apmeken")
                .instruction("Focus Shamans > Throwers/Mages > Brawlers")
                .combatActive(!baboons.isEmpty())
                .requiredOverhead(overhead)
                .recommendedGearStyle(recommendedGear)
                .tileHighlights(tiles)
                .npcHighlights(npcs)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .triggerSoundAlert(sightIssue != SightIssue.NONE)
                .hudLines(hudLines)
                .build();
    }
}
