package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Perspective;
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
    private static final Pattern WAVE_MESSAGE_PATTERN = Pattern.compile("^Wave:\\s*(\\d+)(?:\\b.*)?$");
    private static final Pattern WAVE_COMPLETE_PATTERN = Pattern.compile("^Wave\\s+(\\d+)\\s+completed!.*");
    private static final int BETWEEN_WAVE_DISABLE_WINDOW_TICKS = 6;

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
                false, 1, false, false, false, false, false, false, -1, 0,
                FortisModifierState.EMPTY,
                null, false, null, null, false,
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
        boolean blockingUiOpen;
        boolean waveStarted;
        boolean waveStarting;
        boolean combatActive;
        boolean solPresent;
        int ticksSinceWaveStart;
        int reinforcementTicksRemaining;
        FortisModifierState modifiers;
        Prayer requiredOverhead;
        boolean preWaveOverheadFallback;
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
    private boolean waveStarted = false;
    private boolean sawHostilesThisWave = false;
    private int waveStartTick = -1;
    private boolean waveCleared = false;
    private boolean pendingBetweenWaveDisable = false;
    private int waveClearedTick = -1;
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

    boolean isWaveStarted()
    {
        return waveStarted;
    }

    boolean shouldDisablePrayersBetweenWaves(int currentTick)
    {
        return pendingBetweenWaveDisable
                && (waveClearedTick < 0 || currentTick - waveClearedTick <= BETWEEN_WAVE_DISABLE_WINDOW_TICKS);
    }

    void markBetweenWaveDisableComplete()
    {
        pendingBetweenWaveDisable = false;
    }

    private void markWaveCleared(int currentTick)
    {
        waveStarted = false;
        waveCleared = true;
        sawHostilesThisWave = false;
        waveStartTick = -1;
        waveClearedTick = currentTick;
        pendingBetweenWaveDisable = true;
        prayerEngine.reset();
    }

    void reset()
    {
        prayerEngine.reset();
        volatilityExpiries.clear();
        moltenSandTiles.clear();
        waveNumber = 1;
        waveStarted = false;
        sawHostilesThisWave = false;
        waveStartTick = -1;
        waveCleared = false;
        pendingBetweenWaveDisable = false;
        waveClearedTick = -1;
        snapshot = WaveStateSnapshot.EMPTY;
    }

    void onChatMessage(String rawMessage, int currentTick)
    {
        if (rawMessage == null)
        {
            return;
        }
        String plain = Text.removeTags(rawMessage).trim();
        if (plain.contains("Sol Heredit jumps down from his seat"))
        {
            waveNumber = 12;
            waveStarted = true;
            waveStartTick = currentTick;
            waveCleared = false;
            sawHostilesThisWave = false;
            pendingBetweenWaveDisable = false;
            volatilityExpiries.clear();
            prayerEngine.reset();
            return;
        }
        Matcher m = WAVE_MESSAGE_PATTERN.matcher(plain);
        if (m.matches())
        {
            waveNumber = Integer.parseInt(m.group(1));
            waveStarted = true;
            waveStartTick = currentTick;
            waveCleared = false;
            sawHostilesThisWave = false;
            pendingBetweenWaveDisable = false;
            volatilityExpiries.clear();
            prayerEngine.reset();
            return;
        }
        Matcher cm = WAVE_COMPLETE_PATTERN.matcher(plain);
        if (cm.matches())
        {
            int completed = Integer.parseInt(cm.group(1));
            waveNumber = Math.min(12, completed + 1);
            markWaveCleared(currentTick);
        }
        else if (plain.startsWith("Wave completed!"))
        {
            waveNumber = Math.min(12, waveNumber + 1);
            markWaveCleared(currentTick);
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
                && (npc.getWorldLocation() != null || npc.getLocalLocation() != null))
        {
            NPCComposition comp = npc.getTransformedComposition();
            int size = comp != null ? Math.max(1, comp.getSize()) : 1;
            WorldPoint swTemplate = resolveNpcSwTemplate(client, client.getTopLevelWorldView(), npc, size);
            if (swTemplate != null)
            {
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
        boolean blockingUiOpen = intermissionOpen || isDialogueVisible(client);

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

            NPCComposition comp = npc.getTransformedComposition();
            int size = comp != null ? Math.max(1, comp.getSize()) : 1;
            WorldPoint swTemplate = resolveNpcSwTemplate(client, worldView, npc, size);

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

        if (hasLivingHostiles)
        {
            sawHostilesThisWave = true;
            waveStarted = true;
            waveCleared = false;
            pendingBetweenWaveDisable = false;
            if (waveStartTick < 0)
            {
                waveStartTick = currentTick;
            }
        }
        else if (intermissionOpen)
        {
            waveStarted = false;
            waveStartTick = -1;
        }
        else if (sawHostilesThisWave)
        {
            markWaveCleared(currentTick);
        }

        int ticksSinceStart = (waveStarted && waveStartTick >= 0) ? Math.max(0, currentTick - waveStartTick) : -1;
        int reinforcementRemaining = (waveStarted && waveStartTick >= 0)
                ? Math.max(0, FortisColosseumConstants.WAVE_REINFORCEMENT_TICKS - ticksSinceStart)
                : FortisColosseumConstants.WAVE_REINFORCEMENT_TICKS;
        boolean waveStarting = waveStarted
                && !blockingUiOpen
                && ticksSinceStart >= 0
                && ticksSinceStart < FortisColosseumConstants.WAVE_START_TARGET_TICK;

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

        Prayer requiredOverhead;
        boolean preWaveOverheadFallback = false;
        FortisPrayerEngine.ScheduledThreat answeringThreat;
        FortisPrayerEngine.ScheduledThreat upcomingThreat;
        boolean prayerConflict;

        if (blockingUiOpen || !waveStarted)
        {
            requiredOverhead = null;
            answeringThreat = null;
            upcomingThreat = null;
            prayerConflict = false;
        }
        else
        {
            answeringThreat = prayerDecision.getAnswering();
            upcomingThreat = prayerDecision.getUpcoming();
            prayerConflict = prayerDecision.isConflict();
            if (prayerDecision.getPrayer() != null)
            {
                requiredOverhead = prayerDecision.getPrayer();
            }
            else if (waveStarting)
            {
                requiredOverhead = guidance.getRecommendedPreWavePrayer();
                preWaveOverheadFallback = requiredOverhead != null;
            }
            else
            {
                requiredOverhead = null;
            }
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
                blockingUiOpen,
                waveStarted,
                waveStarting,
                hasLivingHostiles,
                solPresent,
                ticksSinceStart,
                reinforcementRemaining,
                modifiers,
                requiredOverhead,
                preWaveOverheadFallback,
                answeringThreat,
                upcomingThreat,
                prayerConflict,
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
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission2.FRAME)
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission2.MOD_BUTTONS)
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission2.MOD_BUTTON_1)
                || isWidgetVisible(client, InterfaceID.ColosseumReward.FRAME)
                || isWidgetVisible(client, InterfaceID.ColosseumReward.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ColosseumIntermission.FRAME)
                || isWidgetVisible(client, InterfaceID.ColosseumRewardChest2.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ColosseumRewardChest2.FRAME)
                || isWidgetVisible(client, InterfaceID.ColosseumRewardChest.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ColosseumRewardChest.FRAME);
    }

    private static boolean isDialogueVisible(Client client)
    {
        return isWidgetVisible(client, InterfaceID.ChatLeft.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.ChatRight.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.Chatmenu.UNIVERSE)
                || isWidgetVisible(client, InterfaceID.Messagebox.UNIVERSE);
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

    static WorldPoint resolveNpcSwTemplate(Client client, WorldView worldView, NPC npc, int size)
    {
        if (client == null || npc == null)
        {
            return null;
        }
        int clampedSize = Math.max(1, size);
        WorldPoint worldLoc = npc.getWorldLocation();
        if (worldLoc != null && worldView != null)
        {
            LocalPoint swLocal = LocalPoint.fromWorld(worldView, worldLoc);
            if (swLocal != null)
            {
                return toTemplatePoint(client, swLocal);
            }
        }
        LocalPoint centerLocal = npc.getLocalLocation();
        if (centerLocal == null)
        {
            return null;
        }
        int halfOffset = ((clampedSize - 1) * Perspective.LOCAL_TILE_SIZE) / 2;
        LocalPoint swLocal = new LocalPoint(centerLocal.getX() - halfOffset, centerLocal.getY() - halfOffset, centerLocal.getWorldView());
        return toTemplatePoint(client, swLocal);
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
