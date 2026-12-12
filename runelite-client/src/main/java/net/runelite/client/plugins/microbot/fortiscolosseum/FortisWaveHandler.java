package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Package-private encounter handler for Waves 1–11 of Fortis Colosseum.
 * Coordinates wave tracking, timer countdowns, floor hazards, Manticore orbs,
 * prayer arbitration, and ordered arena guidance.
 */
public final class FortisWaveHandler
{
    private static final Pattern WAVE_MESSAGE_PATTERN = Pattern.compile("^Wave:\\s*(\\d+)$");

    @Value
    public static class TrackedNpcInfo
    {
        int npcIndex;
        int npcId;
        String name;
        WorldPoint swTemplate;
        int size;
        int hpRatio;
        int hpScale;
        boolean dead;
        List<Prayer> manticoreOrder;
    }

    @Value
    public static class WaveStateSnapshot
    {
        public static final WaveStateSnapshot EMPTY = new WaveStateSnapshot(
                false, 1, false, false, false, -1, 0,
                FortisModifierState.EMPTY,
                null, null, null, false,
                Collections.emptyList(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                false,
                null
        );

        boolean insideColosseum;
        int waveNumber;
        boolean intermissionOpen;
        boolean combatActive;
        boolean solPresent;
        int ticksSinceWaveStart;
        int reinforcementTicksRemaining;
        FortisModifierState modifiers;
        Prayer requiredOverhead;
        FortisPrayerEngine.ScheduledThreat answeringThreat;
        FortisPrayerEngine.ScheduledThreat upcomingThreat;
        boolean prayerConflict;
        List<TrackedNpcInfo> trackedNpcs;
        Set<WorldPoint> artilleryDangerTiles;
        Set<WorldPoint> moltenSandTiles;
        Set<WorldPoint> volatilityDangerTiles;
        Set<WorldPoint> beeDangerTiles;
        Set<WorldPoint> solarflareDangerTiles;
        boolean playerInHazardDanger;
        FortisColosseumArenaSolver.GuidancePlan guidance;
    }

    private final FortisPrayerEngine prayerEngine = new FortisPrayerEngine();
    private final Map<WorldPoint, Integer> volatilityExpiries = new HashMap<>();
    private final Set<WorldPoint> moltenSandTiles = new LinkedHashSet<>();

    private int waveNumber = 1;
    private boolean prevIntermissionOpen = false;
    private int waveStartTick = -1;
    private boolean waveCleared = false;
    private volatile WaveStateSnapshot snapshot = WaveStateSnapshot.EMPTY;

    FortisPrayerEngine getPrayerEngine()
    {
        return prayerEngine;
    }

    public WaveStateSnapshot getSnapshot()
    {
        return snapshot;
    }

    int getWaveNumber()
    {
        return waveNumber;
    }

    boolean isWaveCleared()
    {
        return waveCleared;
    }

    void reset()
    {
        prayerEngine.reset();
        volatilityExpiries.clear();
        moltenSandTiles.clear();
        waveNumber = 1;
        prevIntermissionOpen = false;
        waveStartTick = -1;
        waveCleared = false;
        snapshot = WaveStateSnapshot.EMPTY;
    }

    void onChatMessage(String rawMessage, int currentTick)
    {
        if (rawMessage == null)
        {
            return;
        }
        String plain = Text.removeTags(rawMessage).trim();
        Matcher m = WAVE_MESSAGE_PATTERN.matcher(plain);
        if (m.matches())
        {
            waveNumber = Integer.parseInt(m.group(1));
            waveStartTick = currentTick;
            waveCleared = false;
            volatilityExpiries.clear();
        }
        else if (plain.startsWith("Wave completed!"))
        {
            waveCleared = true;
        }
    }

    void onAnimationChanged(Client client, NPC npc, int currentTick, FortisModifierState modifiers)
    {
        if (npc == null)
        {
            return;
        }
        int npcId = npc.getId();
        int animId = npc.getAnimation();
        prayerEngine.queueAnimation(npc.getIndex(), npcId, animId);

        if (modifiers != null
                && modifiers.getVolatility() > 0
                && FortisColosseumConstants.DEATH_ANIMATION_IDS.contains(animId)
                && client != null
                && npc.getWorldLocation() != null)
        {
            WorldPoint swTemplate = toTemplatePoint(client, npc.getLocalLocation());
            if (swTemplate != null)
            {
                NPCComposition comp = npc.getTransformedComposition();
                int size = comp != null ? Math.max(1, comp.getSize()) : 1;
                for (WorldPoint tile : FortisColosseumArenaSolver.computeVolatilityDangerTiles(swTemplate, size, modifiers.getVolatility()))
                {
                    volatilityExpiries.put(tile, currentTick + 4);
                }
            }
        }
    }

    void onNpcDespawned(NPC npc)
    {
        if (npc != null)
        {
            prayerEngine.onNpcDespawned(npc.getIndex());
        }
    }

    void onGameObjectSpawned(Client client, GameObject obj)
    {
        if (obj != null && FortisColosseumConstants.MOLTEN_SAND_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                moltenSandTiles.add(tp);
            }
        }
    }

    void onGameObjectDespawned(Client client, GameObject obj)
    {
        if (obj != null && FortisColosseumConstants.MOLTEN_SAND_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                moltenSandTiles.remove(tp);
            }
        }
    }

    void onGroundObjectSpawned(Client client, GroundObject obj)
    {
        if (obj != null && FortisColosseumConstants.MOLTEN_SAND_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                moltenSandTiles.add(tp);
            }
        }
    }

    void onGroundObjectDespawned(Client client, GroundObject obj)
    {
        if (obj != null && FortisColosseumConstants.MOLTEN_SAND_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                moltenSandTiles.remove(tp);
            }
        }
    }

    WaveStateSnapshot onGameTick(
            Client client,
            int currentTick,
            FortisColosseumConfig config,
            FortisModifierState modifiers)
    {
        Player local = client.getLocalPlayer();
        WorldView worldView = client.getTopLevelWorldView();
        if (local == null || worldView == null || local.getLocalLocation() == null)
        {
            snapshot = WaveStateSnapshot.EMPTY;
            return snapshot;
        }

        WorldPoint playerTemplate = toTemplatePoint(client, local.getLocalLocation());
        if (playerTemplate == null || playerTemplate.getRegionID() != FortisColosseumConstants.COLOSSEUM_REGION_ID)
        {
            reset();
            return snapshot;
        }

        boolean intermissionOpen = isIntermissionVisible(client);
        if (prevIntermissionOpen && !intermissionOpen)
        {
            waveStartTick = currentTick;
            waveCleared = false;
        }
        prevIntermissionOpen = intermissionOpen;

        pruneExpiredVolatility(currentTick);
        Set<WorldPoint> artilleryTiles = scanArtilleryTiles(client, worldView);

        List<FortisPrayerEngine.MobSnapshot> prayerMobs = new ArrayList<>();
        List<FortisColosseumArenaSolver.NpcArenaSnapshot> arenaNpcs = new ArrayList<>();
        List<TrackedNpcInfo> trackedInfos = new ArrayList<>();
        Set<WorldPoint> beeTiles = new LinkedHashSet<>();
        Set<WorldPoint> flareTiles = new LinkedHashSet<>();

        boolean solPresent = false;
        boolean hasLivingHostiles = false;
        WorldArea playerArea = local.getWorldArea();
        boolean playerMoving = local.getPoseAnimation() != local.getIdlePoseAnimation();

        for (NPC npc : worldView.npcs())
        {
            if (npc == null)
            {
                continue;
            }
            int id = npc.getId();
            if (id == FortisColosseumConstants.NPC_SOL_HEREDIT)
            {
                solPresent = true;
                waveNumber = 12;
                continue;
            }

            WorldPoint swTemplate = toTemplatePoint(client, npc.getLocalLocation());
            NPCComposition comp = npc.getTransformedComposition();
            int size = comp != null ? Math.max(1, comp.getSize()) : 1;

            if (id == FortisColosseumConstants.NPC_BEE_SWARM && !npc.isDead() && swTemplate != null)
            {
                for (int dx = 0; dx < size; dx++)
                {
                    for (int dy = 0; dy < size; dy++)
                    {
                        beeTiles.add(new WorldPoint(swTemplate.getX() + dx, swTemplate.getY() + dy, swTemplate.getPlane()));
                    }
                }
                continue;
            }
            if (id == FortisColosseumConstants.NPC_SOLAR_FLARE && !npc.isDead() && swTemplate != null)
            {
                flareTiles.add(swTemplate);
                continue;
            }
            if (!FortisColosseumConstants.HOSTILE_WAVE_NPC_IDS.contains(id))
            {
                continue;
            }

            boolean dead = npc.isDead();
            if (!dead)
            {
                hasLivingHostiles = true;
            }

            WorldArea npcArea = npc.getWorldArea();
            int dist = (npcArea != null && playerArea != null) ? npcArea.distanceTo(playerArea) : Integer.MAX_VALUE;
            boolean los = npcArea != null && playerArea != null && npcArea.hasLineOfSightTo(worldView, playerArea);
            boolean moving = npc.getPoseAnimation() != npc.getIdlePoseAnimation();

            List<FortisPrayerEngine.OrbSpotAnim> orbSpots = extractOrbSpotAnims(npc);
            prayerMobs.add(new FortisPrayerEngine.MobSnapshot(
                    npc.getIndex(),
                    id,
                    dist,
                    los,
                    moving,
                    dead,
                    orbSpots
            ));

            arenaNpcs.add(new FortisColosseumArenaSolver.NpcArenaSnapshot(
                    npc.getIndex(),
                    id,
                    npc.getName(),
                    swTemplate,
                    size,
                    npc.getHealthRatio(),
                    npc.getHealthScale(),
                    dead,
                    los
            ));

            List<Prayer> mantiOrder = id == FortisColosseumConstants.NPC_MANTICORE
                    ? FortisPrayerEngine.extractOrbOrder(orbSpots, modifiers.getMantimayhem() >= 3)
                    : Collections.emptyList();

            trackedInfos.add(new TrackedNpcInfo(
                    npc.getIndex(),
                    id,
                    npc.getName(),
                    swTemplate,
                    size,
                    npc.getHealthRatio(),
                    npc.getHealthScale(),
                    dead,
                    mantiOrder
            ));
        }

        if (hasLivingHostiles && waveStartTick < 0)
        {
            waveStartTick = currentTick;
            waveCleared = false;
        }
        if (!hasLivingHostiles && waveStartTick >= 0 && !intermissionOpen && currentTick - waveStartTick > 2)
        {
            waveCleared = true;
        }

        int ticksSinceStart = waveStartTick >= 0 ? Math.max(0, currentTick - waveStartTick) : -1;
        int reinforcementRemaining = waveStartTick >= 0
                ? Math.max(0, FortisColosseumConstants.WAVE_REINFORCEMENT_TICKS - ticksSinceStart)
                : FortisColosseumConstants.WAVE_REINFORCEMENT_TICKS;

        Prayer activeOverhead = resolveActiveOverhead(client);
        FortisPrayerEngine.Decision prayerDecision = prayerEngine.evaluate(
                currentTick,
                playerMoving,
                activeOverhead,
                modifiers.getMantimayhem() >= 3,
                prayerMobs
        );

        FortisColosseumArenaSolver.ArenaInput arenaInput = new FortisColosseumArenaSolver.ArenaInput(
                waveNumber,
                intermissionOpen,
                ticksSinceStart,
                reinforcementRemaining,
                playerTemplate,
                config != null ? config.doubleSouthMethod() : FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION,
                modifiers,
                arenaNpcs
        );
        FortisColosseumArenaSolver.GuidancePlan guidance = FortisColosseumArenaSolver.solveNextAction(arenaInput);

        Prayer requiredOverhead = prayerDecision.getPrayer();
        if (requiredOverhead == null && (intermissionOpen || !hasLivingHostiles || (ticksSinceStart >= 0 && ticksSinceStart < FortisColosseumConstants.WAVE_START_TARGET_TICK)))
        {
            requiredOverhead = guidance.getRecommendedPreWavePrayer();
        }

        Set<WorldPoint> volSnapshot = new LinkedHashSet<>(volatilityExpiries.keySet());
        Set<WorldPoint> sandSnapshot = new LinkedHashSet<>(moltenSandTiles);

        boolean playerDanger = FortisColosseumArenaSolver.isTileHazardous(
                playerTemplate,
                sandSnapshot,
                artilleryTiles,
                volSnapshot,
                beeTiles,
                flareTiles
        );

        snapshot = new WaveStateSnapshot(
                true,
                waveNumber,
                intermissionOpen,
                hasLivingHostiles,
                solPresent,
                ticksSinceStart,
                reinforcementRemaining,
                modifiers,
                requiredOverhead,
                prayerDecision.getAnswering(),
                prayerDecision.getUpcoming(),
                prayerDecision.isConflict(),
                Collections.unmodifiableList(trackedInfos),
                Collections.unmodifiableSet(artilleryTiles),
                Collections.unmodifiableSet(sandSnapshot),
                Collections.unmodifiableSet(volSnapshot),
                Collections.unmodifiableSet(beeTiles),
                Collections.unmodifiableSet(flareTiles),
                playerDanger,
                guidance
        );
        return snapshot;
    }

    private void pruneExpiredVolatility(int currentTick)
    {
        Iterator<Map.Entry<WorldPoint, Integer>> it = volatilityExpiries.entrySet().iterator();
        while (it.hasNext())
        {
            if (it.next().getValue() <= currentTick)
            {
                it.remove();
            }
        }
    }

    private static Set<WorldPoint> scanArtilleryTiles(Client client, WorldView worldView)
    {
        Set<WorldPoint> tiles = new LinkedHashSet<>();
        for (GraphicsObject gfx : worldView.getGraphicsObjects())
        {
            if (gfx != null && !gfx.finished() && FortisColosseumConstants.JAVELIN_ARTILLERY_SPOTANIM_IDS.contains(gfx.getId()))
            {
                WorldPoint tp = toTemplatePoint(client, gfx.getLocation());
                if (tp != null)
                {
                    tiles.add(tp);
                }
            }
        }
        return tiles;
    }

    private static List<FortisPrayerEngine.OrbSpotAnim> extractOrbSpotAnims(NPC npc)
    {
        Iterable<ActorSpotAnim> spots = npc.getSpotAnims();
        if (spots == null)
        {
            return Collections.emptyList();
        }
        List<FortisPrayerEngine.OrbSpotAnim> list = new ArrayList<>();
        for (ActorSpotAnim s : spots)
        {
            if (s != null && FortisPrayerEngine.orbSpotAnimToPrayer(s.getId()) != null)
            {
                list.add(new FortisPrayerEngine.OrbSpotAnim(s.getId(), s.getHeight(), s.getStartCycle()));
            }
        }
        return list;
    }

    private static boolean isIntermissionVisible(Client client)
    {
        return isWidgetVisible(client, InterfaceID.ColosseumIntermission2.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ColosseumReward.FRAME)
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission.UNIVERSE);
    }

    private static boolean isWidgetVisible(Client client, int componentId)
    {
        Widget w = client.getWidget(componentId);
        return w != null && !w.isHidden();
    }

    private static Prayer resolveActiveOverhead(Client client)
    {
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        return null;
    }

    static WorldPoint toTemplatePoint(Client client, LocalPoint localPoint)
    {
        if (client == null || localPoint == null)
        {
            return null;
        }
        return WorldPoint.fromLocalInstance(client, localPoint);
    }
}
