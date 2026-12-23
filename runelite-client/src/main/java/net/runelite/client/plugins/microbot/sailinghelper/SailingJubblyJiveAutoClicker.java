package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.ToadFlagColor;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.TrialLocation;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes.TrialRank;
import net.runelite.client.util.Text;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure decision logic, impostor state verification, and cooldown tracking for auto-clicking
 * active Jubbly Jive colored flags ({@code Launch-toad-at}) and the Toad Supply boat
 * ({@code Collect-from}) as the player sails past.
 */
public final class SailingJubblyJiveAutoClicker
{
    public static final int TOAD_SUPPLIES_PARENT_ID = ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT;
    public static final int TOAD_SUPPLIES_ACTIVE_IMPOSTOR_ID = ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_CHILD;
    public static final int TOAD_SUPPLIES_NOOP_IMPOSTOR_ID = ObjectID1.SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_CHILD_NOOP;
    public static final int JUBBLY_MASTER_ACTIVE_STATE = 2;

    public static final double PILLAR_THROW_RANGE_TILES = 14.0;
    public static final double TOAD_COLLECT_RANGE_TILES = 11.0;
    public static final int BIRD_OCCUPIED_RADIUS_TILES = 3;

    public static final int DISPATCH_RETRY_DEBOUNCE_TICKS = 2;
    public static final int PILLAR_CONFIRMED_COOLDOWN_TICKS = 6;
    public static final int TOAD_COLLECT_CONFIRMED_COOLDOWN_TICKS = 10;

    private static final int UNSET_TICK = -100;
    private static final int PILLAR_CONFIRM_WINDOW_TICKS = 3;

    public enum TargetKind
    {
        COLLECT_TOADS,
        THROW_TOAD
    }

    @Value
    public static class ObjectCenter
    {
        double x;
        double y;
        int plane;
    }

    @Value
    public static class PillarCandidate
    {
        ToadFlagColor color;
        GameObject clickboxObject;
        ObjectCenter center;
        boolean clickable;
    }

    @Value
    public static class TargetDecision
    {
        TargetKind kind;
        ToadFlagColor color;
        GameObject targetObject;
        double distance;
        String actionSubstring;
    }

    private int lastTrialGeneration = -1;
    private int lastObservedToadCount = -1;
    private int lastToadSupplyAttemptTick = UNSET_TICK;
    private int toadSupplyConfirmedUntilTick = UNSET_TICK;
    private int lastPillarAttemptTick = UNSET_TICK;
    private ToadFlagColor lastAttemptedPillar = null;
    private int lastAttemptedPillarTick = UNSET_TICK;
    private final Map<ToadFlagColor, Integer> pillarConfirmedUntilTick = new EnumMap<>(ToadFlagColor.class);

    public void reset()
    {
        lastObservedToadCount = -1;
        lastToadSupplyAttemptTick = UNSET_TICK;
        toadSupplyConfirmedUntilTick = UNSET_TICK;
        lastPillarAttemptTick = UNSET_TICK;
        lastAttemptedPillar = null;
        lastAttemptedPillarTick = UNSET_TICK;
        pillarConfirmedUntilTick.clear();
    }

    public void syncTrialGeneration(int generation)
    {
        if (lastTrialGeneration != generation)
        {
            lastTrialGeneration = generation;
            reset();
        }
    }

    /**
     * Tracks toad-count deltas to confirm supply pickups and pillar throws.
     */
    public void observeState(int toadCount, int currentTick)
    {
        if (lastObservedToadCount >= 0)
        {
            if (toadCount > lastObservedToadCount)
            {
                toadSupplyConfirmedUntilTick = currentTick + TOAD_COLLECT_CONFIRMED_COOLDOWN_TICKS;
            }
            else if (toadCount < lastObservedToadCount
                    && lastAttemptedPillar != null
                    && currentTick - lastAttemptedPillarTick <= PILLAR_CONFIRM_WINDOW_TICKS)
            {
                pillarConfirmedUntilTick.put(lastAttemptedPillar, currentTick + PILLAR_CONFIRMED_COOLDOWN_TICKS);
                lastAttemptedPillar = null;
                lastAttemptedPillarTick = UNSET_TICK;
            }
        }

        if (toadCount <= 0)
        {
            toadSupplyConfirmedUntilTick = UNSET_TICK;
        }

        lastObservedToadCount = toadCount;
    }

    /**
     * Records confirmation from the chat message when balloon toads are collected.
     */
    public void onToadsCollectedChat(int currentTick)
    {
        toadSupplyConfirmedUntilTick = currentTick + TOAD_COLLECT_CONFIRMED_COOLDOWN_TICKS;
    }

    public boolean isPillarOnConfirmedCooldown(ToadFlagColor color, int currentTick)
    {
        Integer until = pillarConfirmedUntilTick.get(color);
        return until != null && currentTick < until;
    }

    public boolean isToadSupplyOnConfirmedCooldown(int currentTick)
    {
        return currentTick < toadSupplyConfirmedUntilTick;
    }

    /**
     * Chooses the highest-priority valid in-range Jubbly Jive target for {@code currentTick}.
     * Toad Supply pickup takes priority over throwing at a pillar.
     */
    public TargetDecision selectTarget(
            WorldPoint playerPos,
            TrialRank rank,
            int toadCount,
            GameObject toadSupplyBoat,
            ObjectCenter toadSupplyCenter,
            boolean toadSupplyClickable,
            Collection<PillarCandidate> pillars,
            Collection<WorldPoint> birdLocations,
            int currentTick)
    {
        return selectTarget(
                playerPos,
                rank,
                toadCount,
                toadSupplyBoat,
                toadSupplyCenter,
                toadSupplyClickable,
                pillars,
                birdLocations,
                currentTick,
                false
        );
    }

    public TargetDecision selectTarget(
            WorldPoint playerPos,
            TrialRank rank,
            int toadCount,
            GameObject toadSupplyBoat,
            ObjectCenter toadSupplyCenter,
            boolean toadSupplyClickable,
            Collection<PillarCandidate> pillars,
            Collection<WorldPoint> birdLocations,
            int currentTick,
            boolean inMarlinLap1Green)
    {
        if (playerPos == null)
        {
            return null;
        }

        // Priority 1: Toad Supply boat
        if (toadSupplyBoat != null
                && toadSupplyClickable
                && toadSupplyCenter != null
                && currentTick >= toadSupplyConfirmedUntilTick
                && currentTick - lastToadSupplyAttemptTick >= DISPATCH_RETRY_DEBOUNCE_TICKS)
        {
            double dist = distanceToCenter(playerPos, toadSupplyCenter);
            if (dist <= TOAD_COLLECT_RANGE_TILES)
            {
                return new TargetDecision(
                        TargetKind.COLLECT_TOADS,
                        null,
                        toadSupplyBoat,
                        dist,
                        "collect"
                );
            }
        }

        // Priority 2: Closest eligible active non-bird-occupied pillar within throw range
        if (toadCount <= 0
                || pillars == null
                || pillars.isEmpty()
                || currentTick - lastPillarAttemptTick < DISPATCH_RETRY_DEBOUNCE_TICKS)
        {
            return null;
        }

        PillarCandidate bestCandidate = null;
        double bestDist = Double.POSITIVE_INFINITY;

        for (PillarCandidate candidate : pillars)
        {
            if (candidate == null || !candidate.isClickable() || candidate.getClickboxObject() == null)
            {
                continue;
            }
            ToadFlagColor color = candidate.getColor();
            ObjectCenter center = candidate.getCenter();
            if (!isColorEligibleForRouteStage(color, rank, inMarlinLap1Green) || center == null)
            {
                continue;
            }
            if (isPillarOnConfirmedCooldown(color, currentTick))
            {
                continue;
            }
            if (isBirdNearCenter(center, birdLocations, BIRD_OCCUPIED_RADIUS_TILES))
            {
                continue;
            }
            double dist = distanceToCenter(playerPos, center);
            if (dist <= PILLAR_THROW_RANGE_TILES && dist < bestDist)
            {
                bestDist = dist;
                bestCandidate = candidate;
            }
        }

        if (bestCandidate == null)
        {
            return null;
        }

        return new TargetDecision(
                TargetKind.THROW_TOAD,
                bestCandidate.getColor(),
                bestCandidate.getClickboxObject(),
                bestDist,
                "launch"
        );
    }

    public void markDispatched(TargetDecision decision, int currentTick)
    {
        if (decision == null)
        {
            return;
        }
        if (decision.getKind() == TargetKind.COLLECT_TOADS)
        {
            lastToadSupplyAttemptTick = currentTick;
        }
        else if (decision.getKind() == TargetKind.THROW_TOAD)
        {
            lastPillarAttemptTick = currentTick;
            lastAttemptedPillar = decision.getColor();
            lastAttemptedPillarTick = currentTick;
        }
    }

    public static boolean isInJubblyJiveTrial(
            SailingSnapshot snapshot,
            SailingTrialTracker.TrialState trial,
            int jubblyMasterState)
    {
        if (snapshot == null || !snapshot.isBoardedBoat())
        {
            return false;
        }
        if (trial != null)
        {
            return trial.getLocation() == TrialLocation.JUBBLY_JIVE && snapshot.isInTrial();
        }
        return snapshot.isInTrial() && jubblyMasterState == JUBBLY_MASTER_ACTIVE_STATE;
    }

    /**
     * Smart proximity color filter:
     * - Always skips GREEN (bird spawn outcrop).
     * - On Swordfish, allows only ORANGE, TEAL, PINK (Purple), and WHITE.
     * - On Shark, Marlin, Unranked, or unknown rank, allows all 7 non-Green colors.
     */
    public static boolean isColorEligibleForRank(ToadFlagColor color, TrialRank rank)
    {
        if (color == null || color == ToadFlagColor.GREEN)
        {
            return false;
        }
        if (rank == TrialRank.SWORDFISH)
        {
            return color == ToadFlagColor.ORANGE
                    || color == ToadFlagColor.TEAL
                    || color == ToadFlagColor.PINK
                    || color == ToadFlagColor.WHITE;
        }
        return true;
    }

    /**
     * Route-stage-aware color filter for the Wiki Alternate Marlin route:
     * skips YELLOW during Lap 1 Green so throws match 4 (Lap 1) / 5 (Lap 2 Pt 1) / 5 (Lap 2 Pt 2) / 4 (Lap 3).
     */
    public static boolean isColorEligibleForRouteStage(
            ToadFlagColor color,
            TrialRank rank,
            boolean inMarlinLap1Green)
    {
        if (!isColorEligibleForRank(color, rank))
        {
            return false;
        }
        if (rank == TrialRank.MARLIN && inMarlinLap1Green && color == ToadFlagColor.YELLOW)
        {
            return false;
        }
        return true;
    }

    /**
     * Returns true if any Jubbly bird lies within {@code radiusTiles} (Chebyshev) of {@code center}.
     */
    public static boolean isBirdNearCenter(
            ObjectCenter center,
            Collection<WorldPoint> birdLocations,
            int radiusTiles)
    {
        if (center == null || birdLocations == null || birdLocations.isEmpty() || radiusTiles < 0)
        {
            return false;
        }
        for (WorldPoint bird : birdLocations)
        {
            if (bird == null || bird.getPlane() != center.getPlane())
            {
                continue;
            }
            double dx = Math.abs(bird.getX() - center.getX());
            double dy = Math.abs(bird.getY() - center.getY());
            if (Math.max(dx, dy) <= radiusTiles)
            {
                return true;
            }
        }
        return false;
    }

    public static double distanceToCenter(WorldPoint playerPoint, ObjectCenter center)
    {
        if (playerPoint == null || center == null || playerPoint.getPlane() != center.getPlane())
        {
            return Double.POSITIVE_INFINITY;
        }
        return Math.hypot(playerPoint.getX() - center.getX(), playerPoint.getY() - center.getY());
    }

    /**
     * Resolves the live impostor composition for a {@link GameObject}.
     * Returns {@code null} when a multiloc object has no active impostor (never falls back to parent).
     */
    public static ObjectComposition resolveLiveImpostor(Client client, GameObject obj)
    {
        if (client == null || obj == null)
        {
            return null;
        }
        ObjectComposition comp = client.getObjectDefinition(obj.getId());
        if (comp == null)
        {
            return null;
        }
        if (comp.getImpostorIds() != null)
        {
            try
            {
                return comp.getImpostor();
            }
            catch (RuntimeException ex)
            {
                return null;
            }
        }
        return comp;
    }

    public static boolean isToadSupplyClickable(ObjectComposition impostor)
    {
        if (impostor == null || impostor.getId() == TOAD_SUPPLIES_NOOP_IMPOSTOR_ID)
        {
            return false;
        }
        return hasActionContaining(impostor, "collect");
    }

    public static boolean isPillarClickboxClickable(
            ToadFlagColor color,
            ObjectComposition clickboxImpostor,
            ObjectComposition visualPillarImpostor)
    {
        if (color == null
                || clickboxImpostor == null
                || clickboxImpostor.getId() == color.getNoopClickboxImpostorId())
        {
            return false;
        }
        if (visualPillarImpostor != null && visualPillarImpostor.getId() == color.getPillarToadImpostorId())
        {
            return false;
        }
        return hasActionContaining(clickboxImpostor, "launch")
                || hasActionContaining(clickboxImpostor, "toad");
    }

    public static boolean hasActionContaining(ObjectComposition comp, String needleLower)
    {
        if (comp == null || comp.getActions() == null || needleLower == null || needleLower.isEmpty())
        {
            return false;
        }
        for (String raw : comp.getActions())
        {
            if (raw != null && Text.removeTags(raw).toLowerCase(Locale.ROOT).contains(needleLower))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves a {@link GameObject}'s tile-box center in template world coordinates.
     */
    public static ObjectCenter resolveObjectCenter(Client client, GameObject obj)
    {
        if (obj == null)
        {
            return null;
        }
        WorldView wv = obj.getWorldView();
        Point min = obj.getSceneMinLocation();
        Point max = obj.getSceneMaxLocation();
        if (wv != null && min != null && max != null)
        {
            WorldPoint wpMin = resolveSceneWorldPoint(client, wv, min.getX(), min.getY());
            WorldPoint wpMax = resolveSceneWorldPoint(client, wv, max.getX(), max.getY());
            if (wpMin != null && wpMax != null && wpMin.getPlane() == wpMax.getPlane())
            {
                return new ObjectCenter(
                        (wpMin.getX() + wpMax.getX()) / 2.0,
                        (wpMin.getY() + wpMax.getY()) / 2.0,
                        wpMin.getPlane()
                );
            }
        }

        WorldPoint wp = null;
        if (client != null && obj.getLocalLocation() != null)
        {
            try
            {
                wp = WorldPoint.fromLocalInstance(client, obj.getLocalLocation());
            }
            catch (RuntimeException ignored)
            {
            }
        }
        if (wp == null)
        {
            try
            {
                wp = obj.getWorldLocation();
            }
            catch (RuntimeException ignored)
            {
                return null;
            }
        }
        if (wp == null)
        {
            return null;
        }
        return new ObjectCenter(wp.getX(), wp.getY(), wp.getPlane());
    }

    private static WorldPoint resolveSceneWorldPoint(Client client, WorldView wv, int sceneX, int sceneY)
    {
        if (client != null)
        {
            try
            {
                LocalPoint lp = LocalPoint.fromScene(sceneX, sceneY, wv);
                if (lp != null && client.getWorldView(lp.getWorldView()) != null)
                {
                    WorldPoint wp = WorldPoint.fromLocalInstance(client, lp);
                    if (wp != null)
                    {
                        return wp;
                    }
                }
            }
            catch (RuntimeException ignored)
            {
            }
        }
        if (wv == null || wv.isInstance())
        {
            return null;
        }
        try
        {
            return WorldPoint.fromScene(wv, sceneX, sceneY, wv.getPlane());
        }
        catch (RuntimeException ex)
        {
            return null;
        }
    }
}
