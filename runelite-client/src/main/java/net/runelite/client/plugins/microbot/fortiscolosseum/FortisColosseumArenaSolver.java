package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure, stateless template-coordinate solver for Fortis Colosseum (Region 7216)
 * guiding wave progression, double-south solves, reinforcements, pillar stacks,
 * Volatility blasts, and Myopia range adjustments.
 */
public final class FortisColosseumArenaSolver
{
    private FortisColosseumArenaSolver()
    {
    }

    public enum FortisWaveStep
    {
        PRE_WAVE_MOVE_TO_START("1. Pre-Wave Start Tile"),
        WAVE_START_WAIT_TICK_5("2. Wait Tick 5 -> Run NW Pillar"),
        KILL_FREMENNIK_WARBAND("3. Kill Fremenniks (Melee > Mage > Range)"),
        SOLVE_SOUTH_SPAWNS("4. Solve South Spawn(s)"),
        HANDLE_REINFORCEMENTS("5. Handle 40s Reinforcements"),
        CLEAR_PILLAR_STACK("6. Clear Pillar Stack"),
        RETURN_TO_START_TILE("7. Return to Start Tile (23,36)"),
        WAVE_12_SOL_PREP("Wave 12: Sol Heredit Prep");

        private final String title;

        FortisWaveStep(String title)
        {
            this.title = title;
        }

        public String getTitle()
        {
            return title;
        }
    }

    public enum SpawnZone
    {
        SOUTH_VISIBLE,
        EAST_STACK,
        NORTH_VISIBLE,
        NE_PILLAR_TRAPPED,
        OTHER
    }

    @Value
    public static class LabeledTile
    {
        WorldPoint templateTile;
        String label;
    }

    @Value
    public static class NpcArenaSnapshot
    {
        int npcIndex;
        int npcId;
        String name;
        WorldPoint swTemplate;
        int size;
        int hpRatio;
        int hpScale;
        boolean dead;
        boolean hasLineOfSight;
    }

    @Value
    public static class ArenaInput
    {
        int waveNumber;
        boolean intermissionOpen;
        int ticksSinceWaveStart;
        int reinforcementTicksRemaining;
        WorldPoint playerTemplate;
        FortisColosseumConfig.DoubleSouthMethod doubleSouthMethod;
        FortisModifierState modifiers;
        Collection<NpcArenaSnapshot> npcs;
    }

    @Value
    public static class GuidancePlan
    {
        FortisWaveStep step;
        String headline;
        String detail;
        WorldPoint primaryClickTile;
        String primaryClickLabel;
        List<LabeledTile> secondaryTiles;
        int priorityTargetNpcIndex;
        String targetActionLabel;
        boolean minotaurHealingRisk;
        Prayer recommendedPreWavePrayer;
    }

    public static int toRegionX(WorldPoint templatePoint)
    {
        return templatePoint.getX() - FortisColosseumConstants.TEMPLATE_ORIGIN_X;
    }

    public static int toRegionY(WorldPoint templatePoint)
    {
        return templatePoint.getY() - FortisColosseumConstants.TEMPLATE_ORIGIN_Y;
    }

    public static int areaDistance(WorldPoint aSw, int aSize, WorldPoint bSw, int bSize)
    {
        if (aSw == null || bSw == null)
        {
            return Integer.MAX_VALUE;
        }
        int dx = Math.max(0, Math.max(aSw.getX() - (bSw.getX() + bSize - 1), bSw.getX() - (aSw.getX() + aSize - 1)));
        int dy = Math.max(0, Math.max(aSw.getY() - (bSw.getY() + bSize - 1), bSw.getY() - (aSw.getY() + aSize - 1)));
        return Math.max(dx, dy);
    }

    /**
     * Classifies a non-Fremennik NPC's position relative to the NW pillar (X 24..26, Y 41..43).
     */
    public static SpawnZone classifySpawnZone(WorldPoint npcSwTemplate, int npcSize)
    {
        if (npcSwTemplate == null)
        {
            return SpawnZone.OTHER;
        }
        int rx = toRegionX(npcSwTemplate);
        int ry = toRegionY(npcSwTemplate);
        int maxX = rx + Math.max(1, npcSize) - 1;
        int maxY = ry + Math.max(1, npcSize) - 1;

        if (rx >= 39 && ry >= 40)
        {
            return SpawnZone.NE_PILLAR_TRAPPED;
        }
        if (ry < FortisColosseumConstants.NW_PILLAR_MIN_Y && rx <= FortisColosseumConstants.NW_PILLAR_MAX_X + 2)
        {
            return SpawnZone.SOUTH_VISIBLE;
        }
        if (rx > FortisColosseumConstants.NW_PILLAR_MAX_X
                && ry >= FortisColosseumConstants.NW_PILLAR_MIN_Y - 1
                && ry <= FortisColosseumConstants.NW_PILLAR_MAX_Y + 1)
        {
            return SpawnZone.EAST_STACK;
        }
        if (maxY > FortisColosseumConstants.NW_PILLAR_MAX_Y && maxX <= FortisColosseumConstants.NW_PILLAR_MAX_X + 4)
        {
            return SpawnZone.NORTH_VISIBLE;
        }
        return SpawnZone.OTHER;
    }

    public static int computeEffectiveAttackRange(int baseWeaponRange, int myopiaTier)
    {
        return Math.max(1, baseWeaponRange - Math.max(0, myopiaTier) * 2);
    }

    public static Set<WorldPoint> computeVolatilityDangerTiles(WorldPoint npcSwTemplate, int npcSize, int volatilityTier)
    {
        if (npcSwTemplate == null || volatilityTier <= 0)
        {
            return Collections.emptySet();
        }
        int extra = volatilityTier >= 2 ? 2 : 1;
        int size = Math.max(1, npcSize);
        Set<WorldPoint> tiles = new LinkedHashSet<>();
        for (int dx = -extra; dx < size + extra; dx++)
        {
            for (int dy = -extra; dy < size + extra; dy++)
            {
                tiles.add(new WorldPoint(npcSwTemplate.getX() + dx, npcSwTemplate.getY() + dy, npcSwTemplate.getPlane()));
            }
        }
        return tiles;
    }

    public static boolean isTileHazardous(
            WorldPoint playerTemplate,
            Set<WorldPoint> moltenSand,
            Set<WorldPoint> artilleryTiles,
            Set<WorldPoint> volatilityTiles,
            Set<WorldPoint> beeTiles,
            Set<WorldPoint> solarflareTiles)
    {
        if (playerTemplate == null)
        {
            return false;
        }
        return (moltenSand != null && moltenSand.contains(playerTemplate))
                || (artilleryTiles != null && artilleryTiles.contains(playerTemplate))
                || (volatilityTiles != null && volatilityTiles.contains(playerTemplate))
                || (beeTiles != null && beeTiles.contains(playerTemplate))
                || (solarflareTiles != null && solarflareTiles.contains(playerTemplate));
    }

    public static GuidancePlan solveNextAction(ArenaInput input)
    {
        if (input == null)
        {
            return new GuidancePlan(
                    FortisWaveStep.PRE_WAVE_MOVE_TO_START,
                    "Move to NW Start Tile (23,36)",
                    "Stand on start tile before starting wave",
                    FortisColosseumConstants.NW_START_TILE,
                    "1. START",
                    Collections.emptyList(),
                    -1,
                    null,
                    false,
                    Prayer.PROTECT_FROM_MAGIC
            );
        }

        int wave = Math.max(1, input.getWaveNumber());
        Prayer preWavePrayer = FortisColosseumConstants.recommendedStartPrayerForWave(wave);

        if (wave >= 12)
        {
            return new GuidancePlan(
                    FortisWaveStep.WAVE_12_SOL_PREP,
                    "Wave 12: Sol Heredit",
                    "Equip Abyssal tentacle (or Fang) and keep overhead OFF between Triple Parries",
                    null,
                    null,
                    Collections.emptyList(),
                    -1,
                    null,
                    false,
                    null
            );
        }

        List<NpcArenaSnapshot> liveCombatNpcs = new ArrayList<>();
        NpcArenaSnapshot totem = null;
        NpcArenaSnapshot berserker = null;
        NpcArenaSnapshot seer = null;
        NpcArenaSnapshot archer = null;
        List<NpcArenaSnapshot> southSpawns = new ArrayList<>();
        List<NpcArenaSnapshot> eastStack = new ArrayList<>();
        List<NpcArenaSnapshot> minotaurs = new ArrayList<>();
        List<NpcArenaSnapshot> jaguars = new ArrayList<>();
        List<NpcArenaSnapshot> shamans = new ArrayList<>();

        if (input.getNpcs() != null)
        {
            for (NpcArenaSnapshot npc : input.getNpcs())
            {
                if (npc == null || npc.isDead())
                {
                    continue;
                }
                int id = npc.getNpcId();
                if (!FortisColosseumConstants.HOSTILE_WAVE_NPC_IDS.contains(id))
                {
                    continue;
                }
                liveCombatNpcs.add(npc);
                if (id == FortisColosseumConstants.NPC_HEALING_TOTEM)
                {
                    totem = npc;
                }
                else if (id == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
                {
                    if (berserker == null) berserker = npc;
                }
                else if (id == FortisColosseumConstants.NPC_WARBANDER_SEER)
                {
                    if (seer == null) seer = npc;
                }
                else if (id == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
                {
                    if (archer == null) archer = npc;
                }
                else
                {
                    if (id == FortisColosseumConstants.NPC_MINOTAUR || id == FortisColosseumConstants.NPC_MINOTAUR_ROUTEFIND)
                    {
                        minotaurs.add(npc);
                    }
                    else if (id == FortisColosseumConstants.NPC_JAGUAR_WARRIOR)
                    {
                        jaguars.add(npc);
                    }
                    else if (id == FortisColosseumConstants.NPC_SERPENT_SHAMAN)
                    {
                        shamans.add(npc);
                    }

                    SpawnZone zone = classifySpawnZone(npc.getSwTemplate(), npc.getSize());
                    if (zone == SpawnZone.SOUTH_VISIBLE)
                    {
                        southSpawns.add(npc);
                    }
                    else if (zone == SpawnZone.EAST_STACK || zone == SpawnZone.NE_PILLAR_TRAPPED)
                    {
                        eastStack.add(npc);
                    }
                }
            }
        }

        boolean minotaurHealingRisk = computeMinotaurHealingRisk(minotaurs, liveCombatNpcs);
        List<LabeledTile> tacticalTiles = buildBaseTacticalTiles(wave);

        // 1. Pre-wave or between waves
        if (input.isIntermissionOpen() || liveCombatNpcs.isEmpty())
        {
            boolean onStart = FortisColosseumConstants.NW_START_TILE.equals(input.getPlayerTemplate());
            String prayText = preWavePrayer == Prayer.PROTECT_FROM_MAGIC ? "Pray Magic" : "Pray Missiles";
            return new GuidancePlan(
                    FortisWaveStep.PRE_WAVE_MOVE_TO_START,
                    onStart ? ("Wave " + wave + " Ready: " + prayText) : ("Click NW Start Tile (23,36) & " + prayText),
                    onStart ? "Pick modifier, then wait 5 ticks on wave start" : "Stand on (23,36) before confirming wave",
                    FortisColosseumConstants.NW_START_TILE,
                    "1. START",
                    tacticalTiles,
                    -1,
                    null,
                    false,
                    preWavePrayer
            );
        }

        // 2. Wave start 5-tick delay
        if (input.getTicksSinceWaveStart() >= 0 && input.getTicksSinceWaveStart() < FortisColosseumConstants.WAVE_START_TARGET_TICK)
        {
            int ticksLeft = FortisColosseumConstants.WAVE_START_TARGET_TICK - input.getTicksSinceWaveStart();
            return new GuidancePlan(
                    FortisWaveStep.WAVE_START_WAIT_TICK_5,
                    "Wait " + ticksLeft + "t -> Click Tile A/B",
                    "Run to NW Tile A (23,43) on tick 5 to block west spawns",
                    FortisColosseumConstants.NW_TILE_A,
                    "CLICK IN " + ticksLeft + "T",
                    tacticalTiles,
                    -1,
                    null,
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        // 3. Almost clear -> return to start tile
        if (liveCombatNpcs.size() == 1 && isLowHp(liveCombatNpcs.get(0)))
        {
            NpcArenaSnapshot lastNpc = liveCombatNpcs.get(0);
            return new GuidancePlan(
                    FortisWaveStep.RETURN_TO_START_TILE,
                    "Last NPC low! Click NW Start (23,36)",
                    "Finish last NPC then return immediately to Start Tile before next wave",
                    FortisColosseumConstants.NW_START_TILE,
                    "RETURN START",
                    tacticalTiles,
                    lastNpc.getNpcIndex(),
                    "FINISH LAST",
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        // Urgent Totem priority if spawned
        if (totem != null)
        {
            return new GuidancePlan(
                    FortisWaveStep.CLEAR_PILLAR_STACK,
                    "Kill Healing Totem immediately!",
                    "Totem heals 30% HP until destroyed",
                    FortisColosseumConstants.NW_TILE_B,
                    "SAFE B",
                    tacticalTiles,
                    totem.getNpcIndex(),
                    "KILL TOTEM",
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        // 4. Fremennik Warband priority
        if (berserker != null || seer != null || archer != null)
        {
            NpcArenaSnapshot target;
            String label;
            String headline;
            if (berserker != null)
            {
                target = berserker;
                label = "1. MAGE BERSERKER";
                headline = "Kill Melee Frem (Sanguinesti)";
            }
            else if (seer != null)
            {
                target = seer;
                label = "2. RANGE SEER";
                headline = "Kill Mage Frem (Bowfa)";
            }
            else
            {
                target = archer;
                label = "3. MELEE ARCHER";
                headline = "Kill Range Frem (Melee / SGS)";
            }

            WorldPoint safeCorner = southSpawns.size() >= 2 && input.getDoubleSouthMethod() == FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION
                    ? FortisColosseumConstants.NW_NORTH_ROTATION_TILE
                    : FortisColosseumConstants.NW_TILE_A;
            String tileLabel = southSpawns.size() >= 2 && input.getDoubleSouthMethod() == FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION
                    ? "ROTATE N"
                    : "TILE A";

            return new GuidancePlan(
                    FortisWaveStep.KILL_FREMENNIK_WARBAND,
                    headline,
                    southSpawns.size() >= 2 ? "Double south active! Flick prayers while clearing Frems" : "Burst Frems ASAP before 40s reinforcements",
                    safeCorner,
                    tileLabel,
                    tacticalTiles,
                    target.getNpcIndex(),
                    label,
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        // 5. Reinforcements active or imminent (< 8 ticks)
        boolean reinforcementsSpawned = input.getReinforcementTicksRemaining() <= 0 && (!jaguars.isEmpty() || !minotaurs.isEmpty());
        if (reinforcementsSpawned || (input.getReinforcementTicksRemaining() > 0 && input.getReinforcementTicksRemaining() <= 8))
        {
            if (wave >= 4 && !shamans.isEmpty() && shamans.stream().anyMatch(s -> classifySpawnZone(s.getSwTemplate(), s.getSize()) != SpawnZone.EAST_STACK))
            {
                NpcArenaSnapshot activeShaman = shamans.get(0);
                return new GuidancePlan(
                        FortisWaveStep.HANDLE_REINFORCEMENTS,
                        "Offtick Reinforcement Shaman",
                        "Step to (21,43) if shaman arrives before melee reinforcement",
                        FortisColosseumConstants.NW_SHAMAN_OFFTICK_TILE,
                        "OFFTICK",
                        tacticalTiles,
                        activeShaman.getNpcIndex(),
                        "KILL SHAMAN",
                        minotaurHealingRisk,
                        preWavePrayer
                );
            }
            if (!jaguars.isEmpty())
            {
                NpcArenaSnapshot jag = jaguars.get(0);
                return new GuidancePlan(
                        FortisWaveStep.HANDLE_REINFORCEMENTS,
                        "Safespot / Kill Jaguar Warrior",
                        "Hug west side of NW pillar or trap Jaguar on (26,50)",
                        FortisColosseumConstants.NW_JAGUAR_TRAP_PRIMARY,
                        "JAG TRAP",
                        tacticalTiles,
                        jag.getNpcIndex(),
                        "KILL JAGUAR",
                        minotaurHealingRisk,
                        preWavePrayer
                );
            }
            if (!minotaurs.isEmpty())
            {
                NpcArenaSnapshot mino = minotaurs.get(0);
                return new GuidancePlan(
                        FortisWaveStep.HANDLE_REINFORCEMENTS,
                        minotaurHealingRisk ? "Minotaur healing NPCs! Kill/block LOS" : "Safespot Minotaur on NW West edge",
                        "Minotaur hits 74 with 1-tick delay; keep west of pillar unless Red Flag active",
                        FortisColosseumConstants.NW_TILE_B,
                        "HUG WEST",
                        tacticalTiles,
                        mino.getNpcIndex(),
                        "KILL MINOTAUR",
                        minotaurHealingRisk,
                        preWavePrayer
                );
            }
        }

        // 6. Solve south spawns
        if (!southSpawns.isEmpty())
        {
            NpcArenaSnapshot closestSouth = findClosest(southSpawns, input.getPlayerTemplate());
            if (southSpawns.size() >= 2)
            {
                boolean rotateNorth = input.getDoubleSouthMethod() == FortisColosseumConfig.DoubleSouthMethod.NORTH_ROTATION;
                return new GuidancePlan(
                        FortisWaveStep.SOLVE_SOUTH_SPAWNS,
                        rotateNorth ? "Double South: Rotate North (26,44)" : "Double South: Stay A/B Offtick",
                        rotateNorth
                                ? "Kill closest south or step to (26,44) to split LOS"
                                : "Hold Tile A (23,43) or B (23,42) until rear NPC sees you, then flick",
                        rotateNorth ? FortisColosseumConstants.NW_NORTH_ROTATION_TILE : FortisColosseumConstants.NW_TILE_A,
                        rotateNorth ? "ROTATE N" : "HOLD A",
                        tacticalTiles,
                        closestSouth.getNpcIndex(),
                        "KILL SOUTH 1",
                        minotaurHealingRisk,
                        preWavePrayer
                );
            }
            return new GuidancePlan(
                    FortisWaveStep.SOLVE_SOUTH_SPAWNS,
                    "Kill South " + safeName(closestSouth),
                    "Stand on Tile B (23,42) or 1 tile south; step back behind pillar if needed",
                    FortisColosseumConstants.NW_TILE_B,
                    "TILE B",
                    tacticalTiles,
                    closestSouth.getNpcIndex(),
                    "KILL SOUTH",
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        // 7. Clear East Pillar Stack
        if (!eastStack.isEmpty())
        {
            NpcArenaSnapshot front = findClosest(eastStack, input.getPlayerTemplate());
            boolean hasNe = eastStack.stream().anyMatch(n -> classifySpawnZone(n.getSwTemplate(), n.getSize()) == SpawnZone.NE_PILLAR_TRAPPED);
            return new GuidancePlan(
                    FortisWaveStep.CLEAR_PILLAR_STACK,
                    hasNe ? "NE trapped NPC! Consider SW Pillar Run" : "Offtick Pillar Stack (" + eastStack.size() + " left)",
                    eastStack.size() >= 2
                            ? "Step out to Tile A/B to drag front mob, or destack at (17,41)"
                            : "Step to Tile A/B and kill remaining pillar NPC",
                    eastStack.size() >= 3 ? FortisColosseumConstants.NW_DESTACK_NORTH : FortisColosseumConstants.NW_TILE_A,
                    eastStack.size() >= 3 ? "DESTACK" : "STEP A",
                    tacticalTiles,
                    front.getNpcIndex(),
                    "KILL STACK",
                    minotaurHealingRisk,
                    preWavePrayer
            );
        }

        NpcArenaSnapshot fallback = findClosest(liveCombatNpcs, input.getPlayerTemplate());
        return new GuidancePlan(
                FortisWaveStep.CLEAR_PILLAR_STACK,
                "Finish remaining " + safeName(fallback),
                "Prepare to return to NW Start Tile (23,36)",
                FortisColosseumConstants.NW_START_TILE,
                "START TILE",
                tacticalTiles,
                fallback != null ? fallback.getNpcIndex() : -1,
                fallback != null ? "KILL" : null,
                minotaurHealingRisk,
                preWavePrayer
        );
    }

    private static boolean computeMinotaurHealingRisk(List<NpcArenaSnapshot> minotaurs, List<NpcArenaSnapshot> allNpcs)
    {
        if (minotaurs.isEmpty())
        {
            return false;
        }
        for (NpcArenaSnapshot mino : minotaurs)
        {
            for (NpcArenaSnapshot ally : allNpcs)
            {
                if (ally.getNpcIndex() == mino.getNpcIndex())
                {
                    continue;
                }
                if (ally.getHpRatio() >= 0 && ally.getHpScale() > 0 && ally.getHpRatio() < ally.getHpScale())
                {
                    if (areaDistance(mino.getSwTemplate(), mino.getSize(), ally.getSwTemplate(), ally.getSize()) <= 6)
                    {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isLowHp(NpcArenaSnapshot npc)
    {
        return npc.getHpRatio() > 0 && npc.getHpScale() > 0 && (npc.getHpRatio() * 4 <= npc.getHpScale());
    }

    private static NpcArenaSnapshot findClosest(List<NpcArenaSnapshot> npcs, WorldPoint playerTemplate)
    {
        if (npcs.isEmpty())
        {
            return null;
        }
        if (playerTemplate == null)
        {
            return npcs.get(0);
        }
        NpcArenaSnapshot best = npcs.get(0);
        int bestDist = areaDistance(playerTemplate, 1, best.getSwTemplate(), best.getSize());
        for (int i = 1; i < npcs.size(); i++)
        {
            NpcArenaSnapshot c = npcs.get(i);
            int d = areaDistance(playerTemplate, 1, c.getSwTemplate(), c.getSize());
            if (d < bestDist)
            {
                best = c;
                bestDist = d;
            }
        }
        return best;
    }

    private static String safeName(NpcArenaSnapshot npc)
    {
        return npc != null && npc.getName() != null ? npc.getName() : "NPC";
    }

    private static List<LabeledTile> buildBaseTacticalTiles(int wave)
    {
        List<LabeledTile> list = new ArrayList<>();
        list.add(new LabeledTile(FortisColosseumConstants.NW_START_TILE, "START"));
        list.add(new LabeledTile(FortisColosseumConstants.NW_TILE_A, "A"));
        list.add(new LabeledTile(FortisColosseumConstants.NW_TILE_B, "B"));
        list.add(new LabeledTile(FortisColosseumConstants.NW_NORTH_ROTATION_TILE, "ROT N"));
        if (wave >= 4)
        {
            list.add(new LabeledTile(FortisColosseumConstants.NW_SHAMAN_OFFTICK_TILE, "OFFTICK"));
            list.add(new LabeledTile(FortisColosseumConstants.NW_SHAMAN_DRAG_TILE, "DRAG"));
        }
        if (wave <= 6)
        {
            list.add(new LabeledTile(FortisColosseumConstants.NW_JAGUAR_TRAP_PRIMARY, "JAG TRAP"));
        }
        list.add(new LabeledTile(FortisColosseumConstants.NW_DESTACK_NORTH, "DESTACK"));
        return list;
    }
}
