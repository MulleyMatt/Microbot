package net.runelite.client.plugins.microbot.toa.rooms;

import com.google.common.collect.ImmutableMap;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Path of Het mirror solver, 9-tick beam timer, and Orb of Darkness hazard overlay.
 */
public final class HetPuzzleHandler implements ToaRoomHandler
{
    public static final int GRID_SIZE = 21;
    public static final int BEAM_CYCLE_TICKS = 9;
    public static final int MAX_MOVABLE_MIRRORS = 3;

    public static final int STATE_EMPTY = 0;
    public static final int STATE_MIRROR_MOVABLE = 1;
    public static final int STATE_MIRROR_FIXED = 2;
    public static final int STATE_MIRROR_DIRTY = 3;
    public static final int STATE_WALL_BROKEN = 4;
    public static final int STATE_WALL_REMOVED = 5;
    public static final int STATE_WALL_STATIC = 6;

    public static final int ORIENT_NE = 0;
    public static final int ORIENT_SE = 1;
    public static final int ORIENT_SW = 2;
    public static final int ORIENT_NW = 3;

    public enum StepAction
    {
        MINE_WALL,
        CLEAN_MIRROR,
        SET_MIRROR
    }

    @Value
    public static class HetStep
    {
        int x;
        int y;
        StepAction action;
        int desiredOrientation;

        public String label()
        {
            switch (action)
            {
                case MINE_WALL:
                    return "MINE";
                case CLEAN_MIRROR:
                    return "CLEAN";
                case SET_MIRROR:
                    return orientationLabel(desiredOrientation);
                default:
                    return "";
            }
        }
    }

    @Value
    public static class HetSolveResult implements Comparable<HetSolveResult>
    {
        private static final Comparator<HetSolveResult> ORDER =
                Comparator.<HetSolveResult>comparingInt(r -> r.completable ? 0 : 1)
                        .thenComparingInt(HetSolveResult::getMirrorsToMove)
                        .thenComparingInt(HetSolveResult::getWallsToBreak)
                        .thenComparingInt(HetSolveResult::getMirrorsToAlter);

        boolean completable;
        int mirrorsToMove;
        int mirrorsToAlter;
        int wallsToBreak;
        List<HetStep> steps;

        @Override
        public int compareTo(HetSolveResult other)
        {
            return ORDER.compare(this, other);
        }
    }

    private static final class TileSpec
    {
        final int x;
        final int y;
        final int state;
        final int orientation;

        TileSpec(int x, int y, int state, int orientation)
        {
            this.x = x;
            this.y = y;
            this.state = state;
            this.orientation = orientation;
        }
    }

    private static TileSpec empty(int x, int y)
    {
        return new TileSpec(x, y, STATE_EMPTY, ORIENT_NE);
    }

    private static TileSpec mirror(int x, int y, int orient)
    {
        return new TileSpec(x, y, STATE_MIRROR_MOVABLE, orient);
    }

    private static final TileSpec[][] CANONICAL_SOLUTIONS = {
            // Solution 1 (North loop)
            {
                    mirror(5, 10, ORIENT_NE), empty(5, 11), empty(5, 12), empty(5, 13), empty(5, 14),
                    empty(5, 15), empty(5, 16), empty(5, 17), mirror(5, 18, ORIENT_SE), empty(6, 18),
                    empty(7, 18), empty(8, 18), empty(9, 18), empty(10, 18), empty(11, 18), empty(12, 18),
                    empty(13, 18), mirror(14, 18, ORIENT_SW), empty(14, 17), empty(14, 16), empty(14, 15),
                    empty(14, 14), empty(14, 13), empty(14, 12)
            },
            // Solution 2 (South inner loop)
            {
                    mirror(5, 10, ORIENT_SE), empty(5, 9), empty(5, 8), empty(5, 7),
                    mirror(5, 6, ORIENT_NE), empty(6, 6), empty(7, 6), empty(8, 6), empty(9, 6),
                    empty(10, 6), empty(11, 6), empty(12, 6), empty(13, 6), empty(14, 6), empty(15, 6),
                    empty(16, 6), empty(17, 6), mirror(18, 6, ORIENT_NW), empty(18, 7), empty(18, 8),
                    empty(18, 9), mirror(18, 10, ORIENT_SW), empty(17, 10), empty(16, 10), empty(15, 10)
            },
            // Solution 3 (South outer)
            {
                    empty(5, 10), mirror(4, 10, ORIENT_SE), empty(4, 9), empty(4, 8), empty(4, 7),
                    empty(4, 6), empty(4, 5), empty(4, 4), empty(4, 3), mirror(4, 2, ORIENT_NE),
                    empty(5, 2), empty(6, 2), empty(7, 2), empty(8, 2), empty(9, 2), empty(10, 2),
                    empty(11, 2), empty(12, 2), mirror(13, 2, ORIENT_NW), empty(13, 3), empty(13, 4),
                    empty(13, 5), empty(13, 6), empty(13, 7), empty(13, 8)
            },
            // Solution 4 (Far south outer)
            {
                    empty(5, 10), empty(4, 10), mirror(3, 10, ORIENT_SE), empty(3, 9), empty(3, 8),
                    empty(3, 7), empty(3, 6), empty(3, 5), empty(3, 4), empty(3, 3),
                    mirror(3, 2, ORIENT_NE), empty(4, 2), empty(5, 2), empty(6, 2), empty(7, 2),
                    empty(8, 2), empty(9, 2), empty(10, 2), empty(11, 2), empty(12, 2), empty(13, 2),
                    empty(14, 2), empty(15, 2), empty(16, 2), mirror(17, 2, ORIENT_NW), empty(17, 3),
                    empty(17, 4), empty(17, 5), empty(17, 6), empty(17, 7), empty(17, 8), empty(17, 9),
                    empty(17, 10), mirror(17, 11, ORIENT_SW), empty(16, 11), empty(15, 11)
            },
            // Solution 5 (West-North outer)
            {
                    empty(5, 10), empty(4, 10), empty(3, 10), mirror(2, 10, ORIENT_NE), empty(2, 11),
                    empty(2, 12), empty(2, 13), empty(2, 14), empty(2, 15), empty(2, 16),
                    mirror(2, 17, ORIENT_SE), empty(3, 17), empty(4, 17), empty(5, 17), empty(6, 17),
                    empty(7, 17), empty(8, 17), empty(9, 17), empty(10, 17), empty(11, 17), empty(12, 17),
                    mirror(13, 17, ORIENT_SW), empty(13, 16), empty(13, 15), empty(13, 14), empty(13, 13),
                    empty(13, 12)
            },
            // Solution 6 (West-North mid)
            {
                    empty(5, 10), empty(4, 10), mirror(3, 10, ORIENT_NE), empty(3, 11), empty(3, 12),
                    empty(3, 13), empty(3, 14), empty(3, 15), empty(3, 16), mirror(3, 17, ORIENT_SE),
                    empty(4, 17), empty(5, 17), empty(6, 17), empty(7, 17), empty(8, 17), empty(9, 17),
                    empty(10, 17), empty(11, 17), empty(12, 17), empty(13, 17), mirror(14, 17, ORIENT_SW),
                    empty(14, 16), empty(14, 15), empty(14, 14), empty(14, 13), empty(14, 12)
            },
            // Solution 7 (Short North)
            {
                    mirror(5, 10, ORIENT_NE), empty(5, 11), empty(5, 12), mirror(5, 13, ORIENT_SE),
                    empty(6, 13), empty(7, 13), empty(8, 13), empty(9, 13), empty(10, 13), empty(11, 13),
                    mirror(12, 13, ORIENT_SW), empty(12, 12)
            },
            // Solution 8 (Mid South A)
            {
                    empty(5, 10), mirror(4, 10, ORIENT_SE), empty(4, 9), empty(4, 8), empty(4, 7),
                    empty(4, 6), empty(4, 5), empty(4, 4), mirror(4, 3, ORIENT_NE), empty(5, 3),
                    empty(6, 3), empty(7, 3), empty(8, 3), empty(9, 3), empty(10, 3), empty(11, 3),
                    empty(12, 3), mirror(13, 3, ORIENT_NW), empty(13, 4), empty(13, 5), empty(13, 6),
                    empty(13, 7), empty(13, 8)
            },
            // Solution 9 (Mid South B)
            {
                    mirror(5, 10, ORIENT_SE), empty(5, 9), empty(5, 8), empty(5, 7), empty(5, 6),
                    empty(5, 5), empty(5, 4), mirror(5, 3, ORIENT_NE), empty(6, 3), empty(7, 3),
                    empty(8, 3), empty(9, 3), empty(10, 3), empty(11, 3), empty(12, 3),
                    mirror(13, 3, ORIENT_NW), empty(13, 4), empty(13, 5), empty(13, 6), empty(13, 7),
                    empty(13, 8)
            }
    };

    private static final Map<Integer, Integer> OBJECT_ID_TO_STATE = ImmutableMap.<Integer, Integer>builder()
            .put(ObjectID.TOA_HET_MIRROR, STATE_MIRROR_MOVABLE)
            .put(ObjectID.TOA_HET_MIRROR_FIXED, STATE_MIRROR_FIXED)
            .put(ObjectID.TOA_HET_MIRROR_DIRTY, STATE_MIRROR_DIRTY)
            .put(ObjectID.TOA_HET_BARRIER_INTERNAL, STATE_WALL_STATIC)
            .put(ObjectID.TOA_HET_BARRIER_END, STATE_WALL_STATIC)
            .put(ObjectID.TOA_HET_BARRIER_DESTRUCTABLE_INTERNAL, STATE_WALL_BROKEN)
            .put(ObjectID.TOA_HET_BARRIER_DESTRUCTABLE_END, STATE_WALL_BROKEN)
            .put(ObjectID.TOA_HET_BARRIER_DESTROYED, STATE_WALL_REMOVED)
            .put(ObjectID.INVISIBLE_TYPE8_NONBLOCKING, STATE_EMPTY)
            .build();

    private final int[][] roomStates = new int[GRID_SIZE][GRID_SIZE];
    private final int[][] roomOrientations = new int[GRID_SIZE][GRID_SIZE];
    private final Set<NPC> orbs = new HashSet<>();

    private Point puzzleBase = null;
    private HetSolveResult currentSolution = null;
    private boolean dirty = true;
    private int nextBeamTick = -1;
    private boolean sealVulnerable = false;

    @Override
    public Set<ToaRoom> getHandledRooms()
    {
        return EnumSet.of(ToaRoom.HET);
    }

    @Override
    public void reset()
    {
        puzzleBase = null;
        currentSolution = null;
        dirty = true;
        nextBeamTick = -1;
        sealVulnerable = false;
        orbs.clear();
        for (int[] row : roomStates)
        {
            Arrays.fill(row, STATE_EMPTY);
        }
        for (int[] row : roomOrientations)
        {
            Arrays.fill(row, ORIENT_NE);
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        int id = obj.getId();
        if (id == ObjectID.TOA_HET_TARGET)
        {
            Point min = obj.getSceneMinLocation();
            puzzleBase = new Point(min.getX() - 12, min.getY() - 9);
            dirty = true;
            return;
        }
        if (OBJECT_ID_TO_STATE.containsKey(id))
        {
            applyObjectUpdate(obj);
            dirty = true;
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        if (ToaConstants.HET_BEAM_SPOTANIM_IDS.contains(event.getGraphicsObject().getId()))
        {
            nextBeamTick = tick + BEAM_CYCLE_TICKS;
        }
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc.getId() == ToaConstants.NPC_HET_ORB)
        {
            orbs.add(npc);
        }
        else if (npc.getId() == ToaConstants.NPC_HET_SEAL_VULNERABLE)
        {
            sealVulnerable = true;
            nextBeamTick = -1;
        }
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        orbs.remove(event.getNpc());
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        int newId = event.getNpc().getId();
        int oldId = event.getOld().getId();
        if (oldId == ToaConstants.NPC_HET_SEAL_VULNERABLE && newId == ToaConstants.NPC_HET_SEAL_PROTECTED)
        {
            sealVulnerable = false;
            nextBeamTick = tick + BEAM_CYCLE_TICKS + 1;
        }
        else if (oldId == ToaConstants.NPC_HET_SEAL_PROTECTED && newId == ToaConstants.NPC_HET_SEAL_VULNERABLE)
        {
            sealVulnerable = true;
            nextBeamTick = -1;
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        String msg = Text.removeTags(event.getMessage());
        if ("Challenge started: Path of Het.".equals(msg))
        {
            nextBeamTick = tick + BEAM_CYCLE_TICKS + 1;
        }
        else if ("Challenge complete: Path of Het.".equals(msg))
        {
            nextBeamTick = -1;
        }
        else if (msg.startsWith("Your party failed to complete the challenge") || msg.endsWith("violently!"))
        {
            reset();
        }
    }

    @Override
    public void onGameTick(Client client, ToaConfig config, int tick)
    {
        if (!config.solveHetPuzzle() || client.getTopLevelWorldView() == null)
        {
            return;
        }
        if (puzzleBase == null)
        {
            scanSceneForBoard(client.getTopLevelWorldView());
        }
        if (puzzleBase != null && dirty)
        {
            dirty = false;
            currentSolution = solveBoard(roomStates, roomOrientations);
        }
    }

    private void scanSceneForBoard(WorldView wv)
    {
        Tile[][] tiles = wv.getScene().getTiles()[wv.getPlane()];
        for (int x = 0; x < tiles.length; x++)
        {
            for (int y = 0; y < tiles[x].length; y++)
            {
                Tile t = tiles[x][y];
                if (t == null)
                {
                    continue;
                }
                for (GameObject obj : t.getGameObjects())
                {
                    if (obj != null && obj.getId() == ObjectID.TOA_HET_TARGET)
                    {
                        Point min = obj.getSceneMinLocation();
                        puzzleBase = new Point(min.getX() - 12, min.getY() - 9);
                        break;
                    }
                }
                if (puzzleBase != null)
                {
                    break;
                }
            }
            if (puzzleBase != null)
            {
                break;
            }
        }
        if (puzzleBase == null)
        {
            return;
        }
        for (int gx = 0; gx < GRID_SIZE; gx++)
        {
            for (int gy = 0; gy < GRID_SIZE; gy++)
            {
                int sx = puzzleBase.getX() + gx;
                int sy = puzzleBase.getY() + gy;
                if (sx < 0 || sy < 0 || sx >= tiles.length || sy >= tiles[0].length)
                {
                    continue;
                }
                Tile t = tiles[sx][sy];
                if (t == null)
                {
                    continue;
                }
                for (GameObject obj : t.getGameObjects())
                {
                    if (obj != null && OBJECT_ID_TO_STATE.containsKey(obj.getId()))
                    {
                        applyObjectUpdate(obj);
                    }
                }
            }
        }
        dirty = true;
    }

    private void applyObjectUpdate(GameObject obj)
    {
        if (puzzleBase == null)
        {
            return;
        }
        Point p = obj.getSceneMinLocation();
        int gx = p.getX() - puzzleBase.getX();
        int gy = p.getY() - puzzleBase.getY();
        if (gx < 0 || gy < 0 || gx >= GRID_SIZE || gy >= GRID_SIZE)
        {
            return;
        }
        int state = OBJECT_ID_TO_STATE.getOrDefault(obj.getId(), STATE_EMPTY);
        int orient = (obj.getConfig() & 0b11000000) >> 6;
        roomStates[gx][gy] = state;
        roomOrientations[gx][gy] = orient;
    }

    /**
     * Pure solver over the 21x21 Het board. Evaluates all 9 canonical light paths and returns
     * the minimal completable step list (mirrors to place/rotate, walls to mine, mirrors to clean).
     */
    public static HetSolveResult solveBoard(int[][] states, int[][] orientations)
    {
        if (states == null || orientations == null
                || states.length != GRID_SIZE || orientations.length != GRID_SIZE)
        {
            return new HetSolveResult(false, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                    Collections.emptyList());
        }

        HetSolveResult best = null;
        for (TileSpec[] path : CANONICAL_SOLUTIONS)
        {
            HetSolveResult candidate = scoreSolution(path, states, orientations);
            if (best == null || candidate.compareTo(best) < 0)
            {
                best = candidate;
            }
        }
        return best != null && best.isCompletable()
                ? best
                : new HetSolveResult(false, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Collections.emptyList());
    }

    private static HetSolveResult scoreSolution(TileSpec[] path, int[][] states, int[][] orientations)
    {
        int mirrorsToMove = 0;
        int mirrorsToAlter = 0;
        int wallsToBreak = 0;
        List<HetStep> steps = new ArrayList<>();

        for (TileSpec spec : path)
        {
            int curState = states[spec.x][spec.y];
            int curOrient = orientations[spec.x][spec.y];

            if (curState == STATE_WALL_STATIC)
            {
                return new HetSolveResult(false, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                        Collections.emptyList());
            }

            if (curState == STATE_MIRROR_FIXED || curState == STATE_MIRROR_DIRTY)
            {
                if (spec.state != STATE_MIRROR_MOVABLE || curOrient != spec.orientation)
                {
                    return new HetSolveResult(false, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                            Collections.emptyList());
                }
                if (curState == STATE_MIRROR_DIRTY)
                {
                    mirrorsToAlter++;
                    steps.add(new HetStep(spec.x, spec.y, StepAction.CLEAN_MIRROR, spec.orientation));
                }
                continue;
            }

            if (spec.state == STATE_EMPTY)
            {
                if (curState == STATE_WALL_BROKEN)
                {
                    wallsToBreak++;
                    steps.add(new HetStep(spec.x, spec.y, StepAction.MINE_WALL, ORIENT_NE));
                }
            }
            else if (spec.state == STATE_MIRROR_MOVABLE)
            {
                if (curState == STATE_MIRROR_MOVABLE)
                {
                    if (curOrient != spec.orientation)
                    {
                        mirrorsToAlter++;
                        steps.add(new HetStep(spec.x, spec.y, StepAction.SET_MIRROR, spec.orientation));
                    }
                }
                else
                {
                    if (curState == STATE_WALL_BROKEN)
                    {
                        wallsToBreak++;
                        steps.add(new HetStep(spec.x, spec.y, StepAction.MINE_WALL, ORIENT_NE));
                    }
                    mirrorsToMove++;
                    steps.add(new HetStep(spec.x, spec.y, StepAction.SET_MIRROR, spec.orientation));
                }
            }
        }

        boolean completable = mirrorsToMove <= MAX_MOVABLE_MIRRORS;
        return new HetSolveResult(completable, mirrorsToMove, mirrorsToAlter, wallsToBreak, steps);
    }

    public static String orientationLabel(int orient)
    {
        switch (orient)
        {
            case ORIENT_NE:
                return "NE";
            case ORIENT_SE:
                return "SE";
            case ORIENT_SW:
                return "SW";
            case ORIENT_NW:
                return "NW";
            default:
                return "?";
        }
    }

    @Override
    public ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick)
    {
        List<ToaRoomSnapshot.TileHighlight> tiles = new ArrayList<>();
        WorldView wv = client.getTopLevelWorldView();

        if (config.solveHetPuzzle() && puzzleBase != null && currentSolution != null && wv != null)
        {
            for (HetStep step : currentSolution.getSteps())
            {
                LocalPoint lp = LocalPoint.fromScene(
                        puzzleBase.getX() + step.getX(),
                        puzzleBase.getY() + step.getY(),
                        wv
                );
                Color color;
                switch (step.getAction())
                {
                    case MINE_WALL:
                        color = Color.RED;
                        break;
                    case CLEAN_MIRROR:
                        color = Color.YELLOW;
                        break;
                    default:
                        color = Color.CYAN;
                        break;
                }
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        lp, null, color, step.label(), ToaRoomSnapshot.TileKind.PUZZLE));
            }
        }

        for (NPC orb : orbs)
        {
            if (orb != null && !orb.isDead() && orb.getLocalLocation() != null)
            {
                tiles.add(new ToaRoomSnapshot.TileHighlight(
                        orb.getLocalLocation(), null, Color.ORANGE, "ORB", ToaRoomSnapshot.TileKind.DANGER));
            }
        }

        int ticksToBeam = nextBeamTick > tick ? (nextBeamTick - tick) : -1;
        String urgentText = null;
        Color urgentColor = null;
        if (config.showHetBeamTimer() && ticksToBeam == 1 && !sealVulnerable)
        {
            urgentText = "BEAM FIRING - CLICK SEAL!";
            urgentColor = Color.CYAN;
        }

        List<String> hudLines = new ArrayList<>();
        if (config.showHetBeamTimer())
        {
            if (sealVulnerable)
            {
                hudLines.add("Seal: VULNERABLE - MINE NOW!");
            }
            else if (ticksToBeam >= 0)
            {
                hudLines.add("Beam Fires In: " + ticksToBeam + "t");
            }
        }
        if (currentSolution != null && currentSolution.isCompletable())
        {
            hudLines.add("Remaining Steps: " + currentSolution.getSteps().size());
        }

        return ToaRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel("Path of Het")
                .instruction(sealVulnerable ? "Mine Het's Seal!" : "Break marked walls & align mirrors")
                .combatActive(false)
                .tileHighlights(tiles)
                .urgentAlertText(urgentText)
                .urgentAlertColor(urgentColor)
                .hudLines(hudLines)
                .build();
    }
}
