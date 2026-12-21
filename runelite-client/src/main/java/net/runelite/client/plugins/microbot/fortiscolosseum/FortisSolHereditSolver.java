package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure, stateless solver for Wave 12 (Sol Heredit) in Fortis Colosseum (Region 7216).
 * Computes phase progression, 1/2 attack alternation, Spear/Shield AoE danger geometry,
 * preemptive Hover Method tiles, emergency safe dodge tiles, Triple Parry tick timing,
 * and Grapple target slot parsing without touching the RuneLite client thread.
 */
public final class FortisSolHereditSolver
{
    public static final int SOL_SIZE = FortisColosseumConstants.SOL_SIZE;
    public static final int GRAPPLE_WINDOW_TICKS = 4;
    private static final int[] SPEAR_1_DANGER_LATERALS = {-1, 1};
    private static final int[] SPEAR_2_DANGER_LATERALS = {-2, 0, 2};
    private static final int[] HOVER_OFF_CENTER_LATERALS = {-1, 1};
    private static final int[] HOVER_MID_SIDE_LATERALS = {-2, 0, 2};

    private FortisSolHereditSolver()
    {
    }

    @Getter
    @RequiredArgsConstructor
    public enum SolPhase
    {
        PHASE_1(1, "Phase 1", 100, 7, 6, false),
        PHASE_2(2, "Phase 2", 90, 7, 6, false),
        PHASE_3(3, "Phase 3", 75, 6, 5, false),
        PHASE_4(4, "Phase 4", 50, 6, 5, true),
        PHASE_5(5, "Phase 5", 25, 6, 5, true),
        ENRAGE(6, "ENRAGE (<10%)", 10, 6, 5, true);

        private final int phaseNumber;
        private final String label;
        private final int hpThresholdPercent;
        private final int spearSpeedTicks;
        private final int shieldSpeedTicks;
        private final boolean delayedThirdParryHit;
    }

    @Getter
    @RequiredArgsConstructor
    public enum SolRegularAttack
    {
        NONE("None"),
        SPEAR_1("Spear 1"),
        SPEAR_2("Spear 2"),
        SHIELD_1("Shield 1"),
        SHIELD_2("Shield 2");

        private final String label;
    }

    @Getter
    @RequiredArgsConstructor
    public enum CardinalDirection
    {
        SOUTH(0, -1),
        WEST(-1, 0),
        NORTH(0, 1),
        EAST(1, 0);

        private final int dx;
        private final int dy;

        public int perpX()
        {
            return -dy;
        }

        public int perpY()
        {
            return dx;
        }

        /**
         * Resolves the facing direction from Sol's 5x5 footprint toward the player,
         * falling back to NPC orientation (0=S, 512=W, 1024=N, 1536=E).
         */
        public static CardinalDirection fromOrientationAndPlayer(
                int npcOrientation,
                WorldPoint solSw,
                WorldPoint playerTemplate)
        {
            if (solSw != null && playerTemplate != null)
            {
                int sx = solSw.getX();
                int sy = solSw.getY();
                int px = playerTemplate.getX();
                int py = playerTemplate.getY();
                boolean inX = px >= sx && px <= sx + SOL_SIZE - 1;
                boolean inY = py >= sy && py <= sy + SOL_SIZE - 1;

                if (inX && py < sy)
                {
                    return SOUTH;
                }
                if (inX && py > sy + SOL_SIZE - 1)
                {
                    return NORTH;
                }
                if (inY && px < sx)
                {
                    return WEST;
                }
                if (inY && px > sx + SOL_SIZE - 1)
                {
                    return EAST;
                }
            }

            if (npcOrientation >= 0)
            {
                int sector = ((npcOrientation + 256) / 512) & 3;
                switch (sector)
                {
                    case 0:
                        return SOUTH;
                    case 1:
                        return WEST;
                    case 2:
                        return NORTH;
                    default:
                        return EAST;
                }
            }

            if (solSw != null && playerTemplate != null)
            {
                int dx = playerTemplate.getX() - (solSw.getX() + 2);
                int dy = playerTemplate.getY() - (solSw.getY() + 2);
                if (Math.abs(dx) > Math.abs(dy))
                {
                    return dx >= 0 ? EAST : WEST;
                }
                return dy >= 0 ? NORTH : SOUTH;
            }
            return SOUTH;
        }
    }

    @Getter
    @RequiredArgsConstructor
    public enum GrappleTarget
    {
        CAPE("BACK", "Cape", EquipmentInventorySlot.CAPE, InterfaceID.Wornitems.SLOT1),
        BODY("BODY", "Body", EquipmentInventorySlot.BODY, InterfaceID.Wornitems.SLOT4),
        LEGS("LEGS", "Legs", EquipmentInventorySlot.LEGS, InterfaceID.Wornitems.SLOT7),
        GLOVES("HANDS", "Gloves", EquipmentInventorySlot.GLOVES, InterfaceID.Wornitems.SLOT9),
        BOOTS("FEET", "Boots", EquipmentInventorySlot.BOOTS, InterfaceID.Wornitems.SLOT10);

        private final String shoutKeyword;
        private final String displayName;
        private final EquipmentInventorySlot slot;
        private final int widgetId;
    }

    public enum TripleParryStep
    {
        INACTIVE,
        WAIT_OFF,
        PARRY_MELEE_NOW,
        DROP_OFF_NOW
    }

    @Value
    public static class TripleParryEval
    {
        public static final TripleParryEval INACTIVE =
                new TripleParryEval(false, TripleParryStep.INACTIVE, 0, -1, false);

        boolean active;
        TripleParryStep step;
        int currentOrNextHitIndex;
        int ticksUntilNextHit;
        boolean delayedThirdHit;
    }

    @Value
    public static class HoverRecommendation
    {
        WorldPoint tile;
        String shortLabel;
        String hudAdvice;
        boolean emergencyDodge;
    }

    /**
     * Parses Sol Heredit phase transition overhead dialogue.
     */
    public static SolPhase parsePhaseFromOverhead(String rawText)
    {
        if (rawText == null || rawText.isEmpty())
        {
            return null;
        }
        String lower = Text.removeTags(rawText).toLowerCase(Locale.ROOT);
        if (lower.contains("let's end this"))
        {
            return SolPhase.ENRAGE;
        }
        if (lower.contains("ralos guides my hand"))
        {
            return SolPhase.PHASE_5;
        }
        if (lower.contains("you can't win"))
        {
            return SolPhase.PHASE_4;
        }
        if (lower.contains("how you handle this"))
        {
            return SolPhase.PHASE_3;
        }
        if (lower.contains("try something else"))
        {
            return SolPhase.PHASE_2;
        }
        if (lower.contains("testing your footwork"))
        {
            return SolPhase.PHASE_1;
        }
        return null;
    }

    /**
     * Monotonically advances Sol's phase from health ratio/scale (never downgrades).
     */
    public static SolPhase phaseFromHealth(int hpRatio, int hpScale, SolPhase currentPhase)
    {
        SolPhase base = currentPhase != null ? currentPhase : SolPhase.PHASE_1;
        if (hpRatio < 0 || hpScale <= 0)
        {
            return base;
        }
        double hpPct = (100.0 * hpRatio) / hpScale;
        SolPhase byHp;
        if (hpPct <= 10.0)
        {
            byHp = SolPhase.ENRAGE;
        }
        else if (hpPct <= 25.0)
        {
            byHp = SolPhase.PHASE_5;
        }
        else if (hpPct <= 50.0)
        {
            byHp = SolPhase.PHASE_4;
        }
        else if (hpPct <= 75.0)
        {
            byHp = SolPhase.PHASE_3;
        }
        else if (hpPct <= 90.0)
        {
            byHp = SolPhase.PHASE_2;
        }
        else
        {
            byHp = SolPhase.PHASE_1;
        }
        return byHp.getPhaseNumber() > base.getPhaseNumber() ? byHp : base;
    }

    /**
     * Parses Sol Heredit grapple shouts from overhead text or chat messages.
     */
    public static GrappleTarget parseGrappleTarget(String rawText)
    {
        if (rawText == null || rawText.isEmpty())
        {
            return null;
        }
        String upper = Text.removeTags(rawText).toUpperCase(Locale.ROOT);
        if (upper.contains("BREAK YOUR BACK"))
        {
            return GrappleTarget.CAPE;
        }
        if (upper.contains("CRUSH YOUR BODY"))
        {
            return GrappleTarget.BODY;
        }
        if (upper.contains("TWIST YOUR HANDS"))
        {
            return GrappleTarget.GLOVES;
        }
        if (upper.contains("BREAK YOUR LEGS"))
        {
            return GrappleTarget.LEGS;
        }
        if (upper.contains("CUT YOUR FEET"))
        {
            return GrappleTarget.BOOTS;
        }
        return null;
    }

    public static boolean isGrappleResolvedMessage(String rawText)
    {
        if (rawText == null || rawText.isEmpty())
        {
            return false;
        }
        String lower = Text.removeTags(rawText).toLowerCase(Locale.ROOT);
        return lower.contains("you successfully defend")
                || lower.contains("you perfectly parry")
                || lower.contains("grabs hold of your")
                || lower.contains("defended the wrong body part");
    }

    public static boolean isEagerPrayerMessage(String rawText)
    {
        if (rawText == null || rawText.isEmpty())
        {
            return false;
        }
        return Text.removeTags(rawText).toLowerCase(Locale.ROOT).contains("doesn't take kindly to your eager prayer");
    }

    /**
     * Deterministic 1/2 alternation rule:
     * Two consecutive same-style attacks become 2; switching style or using a special resets to 1.
     * Across a phase transition without an intervening special, Sol remembers his previous attack.
     */
    public static SolRegularAttack resolveNextRegularAttack(
            SolRegularAttack previousRegular,
            boolean isSpear,
            boolean afterSpecial,
            boolean afterPhaseTransition)
    {
        if (afterSpecial)
        {
            return isSpear ? SolRegularAttack.SPEAR_1 : SolRegularAttack.SHIELD_1;
        }
        if (isSpear)
        {
            return previousRegular == SolRegularAttack.SPEAR_1
                    ? SolRegularAttack.SPEAR_2
                    : SolRegularAttack.SPEAR_1;
        }
        if (afterPhaseTransition)
        {
            return SolRegularAttack.SHIELD_1;
        }
        return previousRegular == SolRegularAttack.SHIELD_1
                ? SolRegularAttack.SHIELD_2
                : SolRegularAttack.SHIELD_1;
    }

    public static String describeExpectedNextRegular(
            SolRegularAttack previousRegular,
            boolean afterSpecial,
            boolean phaseTransitionPending)
    {
        if (phaseTransitionPending)
        {
            if (!afterSpecial && previousRegular == SolRegularAttack.SPEAR_1)
            {
                return "Spear 2 (Post-Phase)";
            }
            return "Spear 1 (Post-Phase)";
        }
        if (afterSpecial
                || previousRegular == null
                || previousRegular == SolRegularAttack.NONE
                || previousRegular == SolRegularAttack.SPEAR_2
                || previousRegular == SolRegularAttack.SHIELD_2)
        {
            return "Spear 1 or Shield 1";
        }
        if (previousRegular == SolRegularAttack.SPEAR_1)
        {
            return "Spear 2 or Shield 1";
        }
        return "Shield 2 or Spear 1";
    }

    /**
     * Chebyshev distance outside Sol Heredit's 5x5 footprint (0 if inside/under Sol, 1 if melee adjacent).
     */
    public static int chebyshevDistanceToSol(WorldPoint tile, WorldPoint solSw)
    {
        if (tile == null || solSw == null)
        {
            return Integer.MAX_VALUE;
        }
        int dx = Math.max(0, Math.max(solSw.getX() - tile.getX(), tile.getX() - (solSw.getX() + SOL_SIZE - 1)));
        int dy = Math.max(0, Math.max(solSw.getY() - tile.getY(), tile.getY() - (solSw.getY() + SOL_SIZE - 1)));
        return Math.max(dx, dy);
    }

    public static boolean isInsideSolInnerArena(WorldPoint tile, Set<WorldPoint> barricadeTiles)
    {
        if (tile == null || FortisColosseumConstants.isPillarTile(tile))
        {
            return false;
        }
        if (barricadeTiles != null && barricadeTiles.contains(tile))
        {
            return false;
        }
        int minX = FortisColosseumConstants.TEMPLATE_ORIGIN_X + FortisColosseumConstants.SOL_ARENA_MIN_X;
        int maxX = FortisColosseumConstants.TEMPLATE_ORIGIN_X + FortisColosseumConstants.SOL_ARENA_MAX_X;
        int minY = FortisColosseumConstants.TEMPLATE_ORIGIN_Y + FortisColosseumConstants.SOL_ARENA_MIN_Y;
        int maxY = FortisColosseumConstants.TEMPLATE_ORIGIN_Y + FortisColosseumConstants.SOL_ARENA_MAX_Y;

        if (barricadeTiles != null && barricadeTiles.size() >= 8)
        {
            int bMinX = Integer.MAX_VALUE;
            int bMaxX = Integer.MIN_VALUE;
            int bMinY = Integer.MAX_VALUE;
            int bMaxY = Integer.MIN_VALUE;
            for (WorldPoint b : barricadeTiles)
            {
                if (b == null)
                {
                    continue;
                }
                bMinX = Math.min(bMinX, b.getX());
                bMaxX = Math.max(bMaxX, b.getX());
                bMinY = Math.min(bMinY, b.getY());
                bMaxY = Math.max(bMaxY, b.getY());
            }
            if (bMaxX - bMinX >= 8 && bMaxY - bMinY >= 8)
            {
                minX = bMinX + 1;
                maxX = bMaxX - 1;
                minY = bMinY + 1;
                maxY = bMaxY - 1;
            }
        }

        return tile.getX() >= minX && tile.getX() <= maxX && tile.getY() >= minY && tile.getY() <= maxY;
    }

    /**
     * Computes inner-arena danger tiles for the active regular AoE telegraph relative to Sol's 5x5 SW tile.
     */
    public static Set<WorldPoint> computeAoEDangerTiles(
            SolRegularAttack attack,
            WorldPoint solSw,
            CardinalDirection facing,
            Set<WorldPoint> barricadeTiles)
    {
        if (attack == null || attack == SolRegularAttack.NONE || solSw == null)
        {
            return Collections.emptySet();
        }
        CardinalDirection dir = facing != null ? facing : CardinalDirection.SOUTH;
        Set<WorldPoint> danger = new LinkedHashSet<>();
        int plane = solSw.getPlane();
        int cx = solSw.getX() + 2;
        int cy = solSw.getY() + 2;

        if (attack == SolRegularAttack.SHIELD_1 || attack == SolRegularAttack.SHIELD_2)
        {
            int safeRing = attack == SolRegularAttack.SHIELD_1 ? 2 : 3;
            for (int dx = -5; dx < SOL_SIZE + 5; dx++)
            {
                for (int dy = -5; dy < SOL_SIZE + 5; dy++)
                {
                    WorldPoint wp = new WorldPoint(solSw.getX() + dx, solSw.getY() + dy, plane);
                    int dist = chebyshevDistanceToSol(wp, solSw);
                    if (dist != safeRing && isInsideSolInnerArena(wp, barricadeTiles))
                    {
                        danger.add(wp);
                    }
                }
            }
            return danger;
        }

        // Under-boss 5x5 + melee dust perimeter (d <= 1)
        for (int dx = -1; dx < SOL_SIZE + 1; dx++)
        {
            for (int dy = -1; dy < SOL_SIZE + 1; dy++)
            {
                WorldPoint wp = new WorldPoint(solSw.getX() + dx, solSw.getY() + dy, plane);
                if (isInsideSolInnerArena(wp, barricadeTiles))
                {
                    danger.add(wp);
                }
            }
        }

        // Spear 1: two 4x1 lines off-centre (-1, +1); Spear 2: three 4x1 lines (-2, 0, +2)
        int[] laterals = attack == SolRegularAttack.SPEAR_1 ? SPEAR_1_DANGER_LATERALS : SPEAR_2_DANGER_LATERALS;
        for (int lat : laterals)
        {
            for (int forward = 1; forward <= 5; forward++)
            {
                int forwardFromCenter = 2 + forward;
                int x = cx + dir.getDx() * forwardFromCenter + dir.perpX() * lat;
                int y = cy + dir.getDy() * forwardFromCenter + dir.perpY() * lat;
                WorldPoint wp = new WorldPoint(x, y, plane);
                if (isInsideSolInnerArena(wp, barricadeTiles))
                {
                    danger.add(wp);
                }
            }
        }
        return danger;
    }

    public static HoverRecommendation solveBestSafeTile(
            WorldPoint playerTemplate,
            WorldPoint solSw,
            CardinalDirection facing,
            SolRegularAttack activeTelegraph,
            SolRegularAttack previousRegular,
            boolean afterSpecial,
            boolean phaseTransitionPending,
            Set<WorldPoint> activeAoEDanger,
            Set<WorldPoint> hardHazards,
            Set<WorldPoint> barricadeTiles)
    {
        if (playerTemplate == null || solSw == null)
        {
            return null;
        }
        CardinalDirection dir = facing != null ? facing : CardinalDirection.SOUTH;
        boolean playerInAoE = activeAoEDanger != null && activeAoEDanger.contains(playerTemplate);
        boolean playerInHazard = hardHazards != null && hardHazards.contains(playerTemplate);
        boolean emergency = (activeTelegraph != null && activeTelegraph != SolRegularAttack.NONE)
                || playerInAoE
                || playerInHazard;

        if (emergency)
        {
            int preferredRing = activeTelegraph == SolRegularAttack.SHIELD_2 ? 3 : 2;
            WorldPoint best = null;
            int bestScore = Integer.MAX_VALUE;
            for (int dx = -6; dx <= 6; dx++)
            {
                for (int dy = -6; dy <= 6; dy++)
                {
                    WorldPoint cand = new WorldPoint(playerTemplate.getX() + dx, playerTemplate.getY() + dy, playerTemplate.getPlane());
                    if (!isInsideSolInnerArena(cand, barricadeTiles))
                    {
                        continue;
                    }
                    int solDist = chebyshevDistanceToSol(cand, solSw);
                    if (solDist < 1)
                    {
                        continue;
                    }
                    if (hardHazards != null && hardHazards.contains(cand))
                    {
                        continue;
                    }
                    if (activeAoEDanger != null && activeAoEDanger.contains(cand))
                    {
                        continue;
                    }
                    int walkDist = Math.max(Math.abs(dx), Math.abs(dy));
                    int adjPenalty = countAdjacentHazards(cand, hardHazards) * 8;
                    int sidePenalty = isSameSide(cand, solSw, dir) ? 0 : 12;
                    int score = walkDist * 100 + Math.abs(solDist - preferredRing) * 15 + adjPenalty + sidePenalty;
                    if (score < bestScore)
                    {
                        bestScore = score;
                        best = cand;
                    }
                }
            }
            if (best == null)
            {
                return null;
            }
            String advice;
            if (playerInHazard)
            {
                advice = "MOVE OFF HAZARD!";
            }
            else if (activeTelegraph != null && activeTelegraph != SolRegularAttack.NONE)
            {
                advice = "Dodge " + activeTelegraph.getLabel() + "!";
            }
            else
            {
                advice = "Step to safe tile!";
            }
            return new HoverRecommendation(best, "CLICK DODGE!", advice, true);
        }

        // Preemptive Hover Method recommendation
        int targetDist;
        int[] laterals;
        String shortLabel;
        String advice;
        if (!afterSpecial && previousRegular == SolRegularAttack.SPEAR_1)
        {
            targetDist = 2;
            laterals = HOVER_OFF_CENTER_LATERALS;
            shortLabel = "HOVER 1B OFF-CTR";
            advice = "Hover 1 back off-centre (Spear 2 / Shield 1)";
        }
        else if (!phaseTransitionPending && !afterSpecial && previousRegular == SolRegularAttack.SHIELD_1)
        {
            targetDist = 3;
            laterals = HOVER_MID_SIDE_LATERALS;
            shortLabel = "HOVER 2B MID/SIDE";
            advice = "Hover 2 back mid/side (Shield 2 / Spear 1)";
        }
        else
        {
            targetDist = 2;
            laterals = HOVER_MID_SIDE_LATERALS;
            shortLabel = "HOVER 1B MID/SIDE";
            advice = "Hover 1 back mid/side (Spear 1 / Shield 1)";
        }

        List<WorldPoint> preferred = buildHoverCandidates(solSw, dir, targetDist, laterals, barricadeTiles);
        WorldPoint best = pickClosestSafeTile(playerTemplate, preferred, hardHazards);
        if (best == null)
        {
            List<WorldPoint> fallback = new ArrayList<>();
            for (CardinalDirection other : CardinalDirection.values())
            {
                if (other == dir)
                {
                    continue;
                }
                fallback.addAll(buildHoverCandidates(solSw, other, targetDist, laterals, barricadeTiles));
            }
            best = pickClosestSafeTile(playerTemplate, fallback, hardHazards);
        }
        return best != null ? new HoverRecommendation(best, shortLabel, advice, false) : null;
    }

    private static List<WorldPoint> buildHoverCandidates(
            WorldPoint solSw,
            CardinalDirection dir,
            int distanceOutsideSol,
            int[] laterals,
            Set<WorldPoint> barricadeTiles)
    {
        List<WorldPoint> list = new ArrayList<>(laterals.length);
        int cx = solSw.getX() + 2;
        int cy = solSw.getY() + 2;
        int forwardFromCenter = 2 + distanceOutsideSol;
        for (int lat : laterals)
        {
            WorldPoint wp = new WorldPoint(
                    cx + dir.getDx() * forwardFromCenter + dir.perpX() * lat,
                    cy + dir.getDy() * forwardFromCenter + dir.perpY() * lat,
                    solSw.getPlane()
            );
            if (isInsideSolInnerArena(wp, barricadeTiles))
            {
                list.add(wp);
            }
        }
        return list;
    }

    private static WorldPoint pickClosestSafeTile(
            WorldPoint playerTemplate,
            List<WorldPoint> candidates,
            Set<WorldPoint> hardHazards)
    {
        WorldPoint best = null;
        int bestScore = Integer.MAX_VALUE;
        for (WorldPoint cand : candidates)
        {
            if (hardHazards != null && hardHazards.contains(cand))
            {
                continue;
            }
            int walkDist = Math.max(
                    Math.abs(cand.getX() - playerTemplate.getX()),
                    Math.abs(cand.getY() - playerTemplate.getY())
            );
            int score = walkDist * 20 + countAdjacentHazards(cand, hardHazards) * 5;
            if (score < bestScore)
            {
                bestScore = score;
                best = cand;
            }
        }
        return best;
    }

    private static int countAdjacentHazards(WorldPoint tile, Set<WorldPoint> hardHazards)
    {
        if (tile == null || hardHazards == null || hardHazards.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                if (hardHazards.contains(new WorldPoint(tile.getX() + dx, tile.getY() + dy, tile.getPlane())))
                {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean isSameSide(WorldPoint tile, WorldPoint solSw, CardinalDirection dir)
    {
        int cx = solSw.getX() + 2;
        int cy = solSw.getY() + 2;
        int vx = tile.getX() - cx;
        int vy = tile.getY() - cy;
        return vx * dir.getDx() + vy * dir.getDy() > 0;
    }

    /**
     * Exact Triple Parry hit ticks: [+3, +6, +9] above 50% HP, [+3, +6, +10] below 50% HP.
     */
    public static int[] tripleParryHitTicks(int startTick, boolean delayedThirdHit)
    {
        return delayedThirdHit
                ? new int[]{startTick + 3, startTick + 6, startTick + 10}
                : new int[]{startTick + 3, startTick + 6, startTick + 9};
    }

    /**
     * Evaluates Triple Parry prayer state on {@code currentTick} (controlling prayer for {@code currentTick + 1}).
     */
    public static TripleParryEval evaluateTripleParry(int currentTick, int startTick, boolean delayedThirdHit)
    {
        if (startTick < 0)
        {
            return TripleParryEval.INACTIVE;
        }
        int[] hits = tripleParryHitTicks(startTick, delayedThirdHit);
        if (currentTick < startTick || currentTick > hits[2])
        {
            return TripleParryEval.INACTIVE;
        }
        int nextTick = currentTick + 1;
        for (int i = 0; i < hits.length; i++)
        {
            if (nextTick == hits[i])
            {
                return new TripleParryEval(true, TripleParryStep.PARRY_MELEE_NOW, i + 1, 0, delayedThirdHit);
            }
        }
        for (int i = 0; i < hits.length; i++)
        {
            if (currentTick == hits[i])
            {
                int nextIdx = Math.min(3, i + 2);
                int ticksLeft = (i + 1 < hits.length) ? Math.max(1, hits[i + 1] - nextTick) : 0;
                return new TripleParryEval(true, TripleParryStep.DROP_OFF_NOW, nextIdx, ticksLeft, delayedThirdHit);
            }
        }
        for (int i = 0; i < hits.length; i++)
        {
            if (hits[i] > nextTick)
            {
                return new TripleParryEval(true, TripleParryStep.WAIT_OFF, i + 1, hits[i] - nextTick, delayedThirdHit);
            }
        }
        return TripleParryEval.INACTIVE;
    }
}
