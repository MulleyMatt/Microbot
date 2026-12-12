package net.runelite.client.plugins.microbot.toa.rooms;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaConstants;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;
import net.runelite.client.util.Text;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Solves all five Path of Scabaras puzzles:
 * 1. Lights Out (3x3 ring GF(2) XOR)
 * 2. Addition / Sum Tiles (20..45 optimal + dynamic subset-sum fallback)
 * 3. Matching Symbols (9 pairs color/number overlay)
 * 4. Sequence / Simon Says (5-tile ordered replay)
 * 5. Pillar / Obelisk Order (hit order tracking)
 */
public final class ScabarasPuzzleHandler implements ToaRoomHandler
{
    private static final int[] LIGHTS_PUZZLE_XOR_ARRAY = {
            0b01110101,
            0b10111010,
            0b11001101,
            0b11001110,
            0b01110011,
            0b10110011,
            0b01011101,
            0b10101110
    };

    private static final Point[] SCENE_COORD_STARTS = {
            new Point(36, 56),
            new Point(36, 44),
            new Point(53, 56),
            new Point(53, 44)
    };

    private static final Map<Integer, Integer> ADDITION_GROUND_TO_VALUE = ImmutableMap.<Integer, Integer>builder()
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE1, 1)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE2, 2)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE3, 3)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE4, 4)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE5, 5)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE6, 6)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE7, 7)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE8, 8)
            .put(ObjectID.TOA_SCABARAS_TOTALTILES_TILE9, 9)
            .build();

    private static final Set<Integer> ADDITION_ACTIVE_FX_IDS = ImmutableSet.of(
            ObjectID.TOA_SCABARAS_FX05,
            ObjectID.TOA_SCABARAS_FX06,
            ObjectID.TOA_SCABARAS_FX07,
            ObjectID.TOA_SCABARAS_FX08,
            ObjectID.TOA_SCABARAS_FX09,
            ObjectID.TOA_SCABARAS_FX10,
            ObjectID.TOA_SCABARAS_FX03,
            ObjectID.TOA_SCABARAS_FX11,
            ObjectID.TOA_SCABARAS_FX12
    );

    private static final Map<Integer, Set<Integer>> OPTIMAL_ADDITION_SOLUTIONS = ImmutableMap.<Integer, Set<Integer>>builder()
            .put(20, ImmutableSet.of(5, 11, 17))
            .put(21, ImmutableSet.of(10, 11, 17))
            .put(22, ImmutableSet.of(10, 11, 12, 18, 24))
            .put(23, ImmutableSet.of(5, 6, 7, 8, 14))
            .put(24, ImmutableSet.of(5, 11, 17, 23))
            .put(25, ImmutableSet.of(10, 11, 12, 13))
            .put(26, ImmutableSet.of(9, 10, 11, 12, 13))
            .put(27, ImmutableSet.of(5, 6, 7, 8, 4))
            .put(28, ImmutableSet.of(0, 1, 7, 13, 19))
            .put(29, ImmutableSet.of(10, 11, 12, 13, 19))
            .put(30, ImmutableSet.of(10, 11, 12, 13, 14))
            .put(31, ImmutableSet.of(0, 6, 12, 13, 14))
            .put(32, ImmutableSet.of(2, 3, 4, 6, 10))
            .put(33, ImmutableSet.of(4, 5, 6, 7, 8, 9, 14))
            .put(34, ImmutableSet.of(10, 11, 12, 13, 14, 19))
            .put(35, ImmutableSet.of(9, 10, 11, 12, 13, 14, 19))
            .put(36, ImmutableSet.of(0, 1, 2, 3, 4, 9, 14))
            .put(37, ImmutableSet.of(10, 11, 12, 13, 14, 19, 24))
            .put(38, ImmutableSet.of(0, 5, 6, 10, 12, 18, 24))
            .put(39, ImmutableSet.of(2, 3, 4, 7, 10, 11, 12))
            .put(40, ImmutableSet.of(4, 9, 10, 11, 12, 13, 14))
            .put(41, ImmutableSet.of(0, 4, 6, 9, 12, 13, 14))
            .put(42, ImmutableSet.of(0, 5, 9, 10, 11, 12, 13))
            .put(43, ImmutableSet.of(0, 1, 5, 7, 10, 13, 19))
            .put(44, ImmutableSet.of(0, 5, 10, 11, 14, 17, 18))
            .put(45, ImmutableSet.of(0, 1, 2, 3, 4, 5, 10))
            .build();

    private static final Map<Integer, String> MATCHING_NAMES = ImmutableMap.<Integer, String>builder()
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE1, "Line")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE2, "Knives")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE3, "Crook")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE4, "Diamond")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE5, "Hand")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE6, "Star")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE7, "Bird")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE8, "W")
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE9, "Boot")
            .build();

    private static final Map<Integer, Color> MATCHING_COLORS = ImmutableMap.<Integer, Color>builder()
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE1, new Color(180, 180, 180))
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE2, Color.RED)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE3, Color.MAGENTA)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE4, new Color(70, 130, 255))
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE5, Color.LIGHT_GRAY)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE6, Color.CYAN)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE7, Color.PINK)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE8, Color.YELLOW)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE9, Color.GREEN)
            .build();

    private static final Map<Integer, Integer> MATCHING_NUMBERS = ImmutableMap.<Integer, Integer>builder()
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE1, 1)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE3, 2)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE5, 3)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE7, 4)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE2, 5)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE4, 6)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE6, 7)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE8, 8)
            .put(ObjectID.TOA_SCABARAS_MEMORYGAME_TILE9, 9)
            .build();

    private static final Map<Integer, Integer> MATCHED_FX_TO_TILE = ImmutableMap.<Integer, Integer>builder()
            .put(ObjectID.TOA_SCABARAS_FX05, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE1)
            .put(ObjectID.TOA_SCABARAS_FX06, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE2)
            .put(ObjectID.TOA_SCABARAS_FX03, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE3)
            .put(ObjectID.TOA_SCABARAS_FX08, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE4)
            .put(ObjectID.TOA_SCABARAS_FX09, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE5)
            .put(ObjectID.TOA_SCABARAS_FX04, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE6)
            .put(ObjectID.TOA_SCABARAS_FX10, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE7)
            .put(ObjectID.TOA_SCABARAS_FX11, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE8)
            .put(ObjectID.TOA_SCABARAS_FX12, ObjectID.TOA_SCABARAS_MEMORYGAME_TILE9)
            .build();

    private static final Pattern TARGET_NUMBER_PATTERN =
            Pattern.compile("The number .*?(\\d+) has been hastily chipped into the stone\\.");

    private static final class MatchingTileState
    {
        final LocalPoint localPoint;
        final String name;
        final Color color;
        final int number;
        boolean matched;

        MatchingTileState(LocalPoint localPoint, String name, Color color, int number)
        {
            this.localPoint = localPoint;
            this.name = name;
            this.color = color;
            this.number = number;
        }
    }

    private final Set<NPC> activeScarabs = new HashSet<>();

    // Lights Out
    private boolean lightsDirty = true;
    private Set<LocalPoint> lightFlips = Collections.emptySet();

    // Addition
    private boolean additionDirty = true;
    private int additionTargetNumber = 0;
    private Set<LocalPoint> additionFlips = Collections.emptySet();

    // Matching
    private final Map<LocalPoint, MatchingTileState> matchingTiles = new HashMap<>();

    // Sequence (Simon Says)
    private final List<LocalPoint> sequenceOrder = new ArrayList<>(5);
    private int sequenceCompleted = 0;
    private int sequenceLastTick = -1;
    private boolean sequenceFinished = false;

    // Obelisk
    private final List<LocalPoint> obeliskOrder = new ArrayList<>(6);
    private int activeObelisks = 0;

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.SCABARAS);
    }

    @Override
    public void reset()
    {
        activeScarabs.clear();
        lightsDirty = true;
        lightFlips = Collections.emptySet();
        additionDirty = true;
        additionTargetNumber = 0;
        additionFlips = Collections.emptySet();
        matchingTiles.clear();
        resetSequence();
        obeliskOrder.clear();
        activeObelisks = 0;
    }

    private void resetSequence()
    {
        sequenceOrder.clear();
        sequenceCompleted = 0;
        sequenceLastTick = -1;
        sequenceFinished = false;
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        if (event.getNpc().getId() == ToaConstants.NPC_SCABARAS_SCARAB)
        {
            activeScarabs.add(event.getNpc());
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        activeScarabs.remove(event.getNpc());
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        int newId = event.getNpc().getId();
        if (newId == ToaConstants.NPC_SCABARAS_OBELISK_HIT)
        {
            LocalPoint lp = event.getNpc().getLocalLocation();
            if (lp != null && !obeliskOrder.contains(lp))
            {
                obeliskOrder.add(lp);
            }
            activeObelisks++;
        }
        else if (newId == ToaConstants.NPC_SCABARAS_OBELISK)
        {
            activeObelisks = 0;
        }
    }

    @Override
    public void onGroundObjectSpawned(GroundObjectSpawned event, Client client, int tick)
    {
        GroundObject go = event.getGroundObject();
        int id = go.getId();
        if (MATCHING_COLORS.containsKey(id))
        {
            LocalPoint lp = go.getLocalLocation();
            matchingTiles.put(lp, new MatchingTileState(
                    lp,
                    MATCHING_NAMES.getOrDefault(id, "?"),
                    MATCHING_COLORS.getOrDefault(id, Color.WHITE),
                    MATCHING_NUMBERS.getOrDefault(id, 0)
            ));
        }
        if (id == ObjectID.TOA_SCABARAS_LIGHTSOUT_TILE_OFF)
        {
            lightsDirty = true;
        }
        if (ADDITION_GROUND_TO_VALUE.containsKey(id))
        {
            additionDirty = true;
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        int id = event.getGameObject().getId();
        if (id == ObjectID.TOA_SCABARAS_FX01)
        {
            lightsDirty = true;
        }
        if (ADDITION_ACTIVE_FX_IDS.contains(id))
        {
            additionDirty = true;
        }
        if (MATCHED_FX_TO_TILE.containsKey(id))
        {
            MatchingTileState state = matchingTiles.get(event.getGameObject().getLocalLocation());
            if (state != null)
            {
                state.matched = true;
            }
        }
        if (!sequenceFinished)
        {
            if (id == ObjectID.TOA_SCABARAS_SIMONSAYS_TILE_DOWN)
            {
                if (sequenceLastTick == tick)
                {
                    resetSequence();
                    sequenceFinished = true;
                    return;
                }
                sequenceLastTick = tick;
                LocalPoint lp = event.getTile().getLocalLocation();
                if (sequenceOrder.size() >= 5)
                {
                    sequenceOrder.remove(0);
                }
                sequenceOrder.add(lp);
                sequenceCompleted = 0;
            }
            else if (id == ObjectID.TOA_SCABARAS_SIMONSAYS_TILE_DOWN_PLAYER)
            {
                sequenceCompleted++;
            }
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        int id = event.getGameObject().getId();
        if (id == ObjectID.TOA_SCABARAS_FX01)
        {
            lightsDirty = true;
        }
        if (ADDITION_ACTIVE_FX_IDS.contains(id))
        {
            additionDirty = true;
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        if (event.getGraphicsObject().getId() == ToaConstants.SPOT_SCABARAS_ROOF_COLLAPSE)
        {
            WorldView wv = client.getLocalPlayer() != null ? client.getLocalPlayer().getWorldView() : null;
            if (wv == null)
            {
                return;
            }
            LocalPoint gLoc = event.getGraphicsObject().getLocation();
            Tile[][] tiles = wv.getScene().getTiles()[wv.getPlane()];
            int sx = gLoc.getSceneX();
            int sy = gLoc.getSceneY();
            if (sx >= 0 && sy >= 0 && sx < tiles.length && sy < tiles[0].length)
            {
                Tile t = tiles[sx][sy];
                if (t != null && t.getGroundObject() != null
                        && t.getGroundObject().getId() == ObjectID.TOA_SCABARAS_SIMONSAYS_TILE_UP)
                {
                    resetSequence();
                }
            }
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        String clean = Text.removeTags(event.getMessage());
        if (clean.startsWith("Your party failed to complete the challenge"))
        {
            additionTargetNumber = 0;
            additionDirty = true;
            matchingTiles.clear();
            resetSequence();
            obeliskOrder.clear();
            activeObelisks = 0;
            return;
        }

        Matcher matcher = TARGET_NUMBER_PATTERN.matcher(clean);
        if (matcher.matches())
        {
            additionTargetNumber = Integer.parseInt(matcher.group(1));
            additionDirty = true;
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        if (!config.solveScabarasPuzzles() || client.getLocalPlayer() == null)
        {
            return;
        }
        WorldView wv = client.getLocalPlayer().getWorldView();
        if (wv == null)
        {
            return;
        }
        Tile[][] sceneTiles = wv.getScene().getTiles()[wv.getPlane()];

        if (lightsDirty)
        {
            lightsDirty = false;
            solveLightsFromScene(sceneTiles, wv);
        }
        if (additionDirty)
        {
            additionDirty = false;
            solveAdditionFromScene(sceneTiles, wv);
        }
    }

    private void solveLightsFromScene(Tile[][] sceneTiles, WorldView wv)
    {
        Point tl = findStartTile(sceneTiles, ObjectID.TOA_SCABARAS_LIGHTSOUT_TILE_OFF);
        if (tl == null)
        {
            lightFlips = Collections.emptySet();
            return;
        }
        int activeMask = 0;
        for (int i = 0; i < 8; i++)
        {
            int tileIx = i > 3 ? i + 1 : i;
            int x = tileIx % 3;
            int y = tileIx / 3;
            Tile tile = sceneTiles[tl.getX() + (x * 2)][tl.getY() - (y * 2)];
            boolean active = tile != null && Arrays.stream(tile.getGameObjects())
                    .filter(Objects::nonNull)
                    .mapToInt(GameObject::getId)
                    .anyMatch(id -> id == ObjectID.TOA_SCABARAS_FX01);
            if (active)
            {
                activeMask |= (1 << i);
            }
        }
        int flipMask = solveLightsOutMask(activeMask);
        Set<LocalPoint> flips = new HashSet<>();
        for (int i = 0; i < 8; i++)
        {
            if ((flipMask & (1 << i)) != 0)
            {
                int tileIx = i > 3 ? i + 1 : i;
                int x = tileIx % 3;
                int y = tileIx / 3;
                flips.add(LocalPoint.fromScene(tl.getX() + (x * 2), tl.getY() - (y * 2), wv));
            }
        }
        lightFlips = flips;
    }

    private void solveAdditionFromScene(Tile[][] sceneTiles, WorldView wv)
    {
        if (additionTargetNumber < 20)
        {
            additionFlips = Collections.emptySet();
            return;
        }
        Point tl = findStartTile(sceneTiles, ObjectID.TOA_SCABARAS_TOTALTILES_TILE9);
        if (tl == null)
        {
            additionFlips = Collections.emptySet();
            return;
        }
        int[] gridValues = new int[25];
        Set<Integer> activeIndices = new HashSet<>();
        for (int y = 0; y < 5; y++)
        {
            for (int x = 0; x < 5; x++)
            {
                int idx = y * 5 + x;
                Tile tile = sceneTiles[tl.getX() + x][tl.getY() - y];
                if (tile == null)
                {
                    continue;
                }
                GroundObject go = tile.getGroundObject();
                if (go != null)
                {
                    gridValues[idx] = ADDITION_GROUND_TO_VALUE.getOrDefault(go.getId(), 0);
                }
                boolean active = Arrays.stream(tile.getGameObjects())
                        .filter(Objects::nonNull)
                        .mapToInt(GameObject::getId)
                        .anyMatch(ADDITION_ACTIVE_FX_IDS::contains);
                if (active)
                {
                    activeIndices.add(idx);
                }
            }
        }

        Set<Integer> toClick = solveAdditionGrid(additionTargetNumber, gridValues, activeIndices);
        Set<LocalPoint> flips = new HashSet<>(toClick.size());
        for (int idx : toClick)
        {
            flips.add(LocalPoint.fromScene(tl.getX() + (idx % 5), tl.getY() - (idx / 5), wv));
        }
        additionFlips = flips;
    }

    private static Point findStartTile(Tile[][] sceneTiles, int expectedGroundId)
    {
        for (Point start : SCENE_COORD_STARTS)
        {
            if (start.getX() < 0 || start.getY() < 0
                    || start.getX() >= sceneTiles.length || start.getY() >= sceneTiles[0].length)
            {
                continue;
            }
            Tile t = sceneTiles[start.getX()][start.getY()];
            if (t != null && t.getGroundObject() != null && t.getGroundObject().getId() == expectedGroundId)
            {
                return start;
            }
        }
        return null;
    }

    /**
     * Pure GF(2) Lights Out solver over the 8-tile ring.
     *
     * @param activeMask bitmask of currently lit tiles (bit {@code i == 1} means ON)
     * @return bitmask of tiles to step on so all 8 tiles turn ON
     */
    public static int solveLightsOutMask(int activeMask)
    {
        int xor = 0;
        for (int i = 0; i < 8; i++)
        {
            int mask = 1 << i;
            if ((activeMask & mask) == 0)
            {
                xor ^= LIGHTS_PUZZLE_XOR_ARRAY[i];
            }
        }
        return xor;
    }

    /**
     * Pure Addition-puzzle solver. Uses the canonical optimal path when all currently lit tiles
     * belong to it, and dynamically finds a shortest path of remaining unlit tiles reaching
     * {@code targetNumber} if the player stepped on an off-path tile.
     */
    public static Set<Integer> solveAdditionGrid(
            int targetNumber,
            int[] gridValues,
            Set<Integer> activeIndices)
    {
        Set<Integer> active = activeIndices != null ? activeIndices : Collections.emptySet();
        Set<Integer> optimal = OPTIMAL_ADDITION_SOLUTIONS.get(targetNumber);
        if (optimal != null && optimal.containsAll(active))
        {
            Set<Integer> remaining = new LinkedHashSet<>(optimal);
            remaining.removeAll(active);
            return remaining;
        }

        if (gridValues == null || gridValues.length != 25 || targetNumber <= 0)
        {
            return Collections.emptySet();
        }

        int currentSum = 0;
        for (int idx : active)
        {
            if (idx >= 0 && idx < 25)
            {
                currentSum += gridValues[idx];
            }
        }
        int remainingSum = targetNumber - currentSum;
        if (remainingSum <= 0)
        {
            return Collections.emptySet();
        }

        // BFS over tile states (or greedy/DP shortest subset of unlit tiles summing to remainingSum)
        Queue<List<Integer>> queue = new ArrayDeque<>();
        Set<Integer> visitedMasks = new HashSet<>();
        if (active.isEmpty())
        {
            for (int i = 0; i < 25; i++)
            {
                if (gridValues[i] > 0 && gridValues[i] <= remainingSum)
                {
                    List<Integer> start = Collections.singletonList(i);
                    if (gridValues[i] == remainingSum)
                    {
                        return new LinkedHashSet<>(start);
                    }
                    queue.add(start);
                    visitedMasks.add(1 << i);
                }
            }
        }
        else
        {
            int startMask = 0;
            for (int idx : active)
            {
                startMask |= (1 << idx);
            }
            visitedMasks.add(startMask);
            for (int idx : active)
            {
                for (int nb : neighbors4(idx))
                {
                    if (!active.contains(nb) && gridValues[nb] > 0 && gridValues[nb] <= remainingSum)
                    {
                        List<Integer> step = Collections.singletonList(nb);
                        if (gridValues[nb] == remainingSum)
                        {
                            return new LinkedHashSet<>(step);
                        }
                        int nextMask = startMask | (1 << nb);
                        if (visitedMasks.add(nextMask))
                        {
                            queue.add(step);
                        }
                    }
                }
            }
        }

        while (!queue.isEmpty())
        {
            List<Integer> path = queue.poll();
            if (path.size() >= 10)
            {
                continue;
            }
            int pathSum = 0;
            int mask = 0;
            for (int idx : active)
            {
                mask |= (1 << idx);
            }
            for (int idx : path)
            {
                pathSum += gridValues[idx];
                mask |= (1 << idx);
            }
            int last = path.get(path.size() - 1);
            for (int nb : neighbors4(last))
            {
                if ((mask & (1 << nb)) != 0 || gridValues[nb] <= 0)
                {
                    continue;
                }
                int nextSum = pathSum + gridValues[nb];
                if (nextSum > remainingSum)
                {
                    continue;
                }
                List<Integer> nextPath = new ArrayList<>(path.size() + 1);
                nextPath.addAll(path);
                nextPath.add(nb);
                if (nextSum == remainingSum)
                {
                    return new LinkedHashSet<>(nextPath);
                }
                int nextMask = mask | (1 << nb);
                if (visitedMasks.add(nextMask))
                {
                    queue.add(nextPath);
                }
            }
        }

        return Collections.emptySet();
    }

    private static List<Integer> neighbors4(int idx)
    {
        int x = idx % 5;
        int y = idx / 5;
        List<Integer> nbs = new ArrayList<>(4);
        if (x > 0) nbs.add(idx - 1);
        if (x < 4) nbs.add(idx + 1);
        if (y > 0) nbs.add(idx - 5);
        if (y < 4) nbs.add(idx + 5);
        return nbs;
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        if (config.solveScabarasPuzzles())
        {
            for (LocalPoint lp : lightFlips)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.GREEN, "STEP", ToaRoomSnapshot.TileKind.PUZZLE));
            }
            for (LocalPoint lp : additionFlips)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, Color.CYAN, "STEP", ToaRoomSnapshot.TileKind.PUZZLE));
            }
            for (MatchingTileState m : matchingTiles.values())
            {
                if (!m.matched)
                {
                    tiles.add(new ToaRoomSnapshot.TileHighlight(
                            m.localPoint,
                            null,
                            m.color,
                            m.number + " " + m.name,
                            ToaRoomSnapshot.TileKind.PUZZLE
                    ));
                }
            }
            for (int i = sequenceCompleted; i < sequenceOrder.size(); i++)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        sequenceOrder.get(i),
                        null,
                        i == sequenceCompleted ? Color.GREEN : Color.YELLOW,
                        String.valueOf(i + 1),
                        ToaRoomSnapshot.TileKind.PUZZLE
                ));
            }
            for (int i = activeObelisks; i < obeliskOrder.size(); i++)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        obeliskOrder.get(i),
                        null,
                        i == activeObelisks ? Color.GREEN : Color.ORANGE,
                        "HIT #" + (i + 1),
                        ToaRoomSnapshot.TileKind.PUZZLE
                ));
            }
        }

        boolean scarabAlive = activeScarabs.stream().anyMatch(n -> n != null && !n.isDead());
        Prayer overhead = scarabAlive ? Prayer.PROTECT_FROM_MISSILES : null;

        List<String> hudLines = new ArrayList<>();
        if (additionTargetNumber >= 20)
        {
            hudLines.add("Sum Target: " + additionTargetNumber);
        }
        if (!sequenceOrder.isEmpty() && !sequenceFinished)
        {
            hudLines.add("Sequence: " + sequenceCompleted + "/" + sequenceOrder.size());
        }
        if (!obeliskOrder.isEmpty())
        {
            hudLines.add("Obelisks known: " + obeliskOrder.size() + "/5");
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Path of Scabaras")
                .instruction(scarabAlive ? "Pray Missiles vs Scarab & solve tiles" : "Follow highlighted puzzle tiles")
                .combatActive(scarabAlive)
                .requiredOverhead(overhead)
                .tileHighlights(tiles)
                .hudLines(hudLines)
                .build();
    }
}
