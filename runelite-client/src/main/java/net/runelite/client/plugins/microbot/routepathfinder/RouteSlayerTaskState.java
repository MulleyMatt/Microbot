package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuEntry;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.game.ItemVariationMapping;

import java.util.List;

/**
 * Immutable snapshot of the player's current Slayer task read directly from client varps/DB tables
 * (works even when the built-in {@code SlayerPlugin} is disabled), plus Slayer helmet detection.
 */
@Getter
public final class RouteSlayerTaskState
{
    public static final int BOSS_TASK_TARGET = 98;
    public static final int MASTER_KRYSTILIA = 7;

    private final String taskName;
    private final int remainingCount;
    private final String assignedArea;
    private final int masterId;
    private final boolean bossTask;

    public RouteSlayerTaskState(
            String taskName,
            int remainingCount,
            String assignedArea,
            int masterId,
            boolean bossTask)
    {
        this.taskName = taskName;
        this.remainingCount = remainingCount;
        this.assignedArea = assignedArea;
        this.masterId = masterId;
        this.bossTask = bossTask;
    }

    public boolean isWildernessMaster()
    {
        return masterId == MASTER_KRYSTILIA;
    }

    /**
     * Reads the active Slayer task on the client thread. Returns {@code null} if logged out,
     * no task is active, or the task row cannot be resolved.
     */
    public static RouteSlayerTaskState readCurrent(Client client)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }
        int remaining = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
        if (remaining <= 0)
        {
            return null;
        }
        int taskId = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
        if (taskId <= 0)
        {
            return null;
        }

        boolean isBoss = taskId == BOSS_TASK_TARGET;
        int taskDBRow;
        if (isBoss)
        {
            int bossId = client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID);
            List<Integer> bossRows = client.getDBRowsByValue(
                    DBTableID.SlayerTaskSublist.ID,
                    DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID,
                    0,
                    bossId);
            if (bossRows == null || bossRows.isEmpty())
            {
                return null;
            }
            Object[] bossTaskField = client.getDBTableField(
                    bossRows.get(0),
                    DBTableID.SlayerTaskSublist.COL_TASK,
                    0);
            if (bossTaskField == null || bossTaskField.length == 0 || !(bossTaskField[0] instanceof Integer))
            {
                return null;
            }
            taskDBRow = (Integer) bossTaskField[0];
        }
        else
        {
            List<Integer> taskRows = client.getDBRowsByValue(
                    DBTableID.SlayerTask.ID,
                    DBTableID.SlayerTask.COL_ID,
                    0,
                    taskId);
            if (taskRows == null || taskRows.isEmpty())
            {
                return null;
            }
            taskDBRow = taskRows.get(0);
        }

        Object[] upperField = client.getDBTableField(
                taskDBRow, DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0);
        String taskName = extractString(upperField);
        if (taskName == null)
        {
            Object[] lowerField = client.getDBTableField(
                    taskDBRow, DBTableID.SlayerTask.COL_NAME_LOWERCASE, 0);
            taskName = extractString(lowerField);
        }
        if (taskName == null)
        {
            return null;
        }

        String assignedArea = null;
        int areaId = client.getVarpValue(VarPlayerID.SLAYER_AREA);
        if (areaId > 0)
        {
            List<Integer> areaRows = client.getDBRowsByValue(
                    DBTableID.SlayerArea.ID,
                    DBTableID.SlayerArea.COL_AREA_ID,
                    0,
                    areaId);
            if (areaRows != null && !areaRows.isEmpty())
            {
                assignedArea = extractString(client.getDBTableField(
                        areaRows.get(0),
                        DBTableID.SlayerArea.COL_AREA_NAME_IN_HELPER,
                        0));
            }
        }

        int masterId = client.getVarbitValue(VarbitID.SLAYER_MASTER);
        return new RouteSlayerTaskState(taskName, remaining, assignedArea, masterId, isBoss);
    }

    public static boolean isSlayerHelm(int itemId)
    {
        return itemId > 0 && ItemVariationMapping.map(itemId) == ItemID.SLAYER_HELM;
    }

    /**
     * Extracts the Slayer helmet item ID if {@code entry} targets an inventory, equipped, or bank-side
     * Slayer helmet widget. Handles worn-equipment child widgets where the parent widget has item ID -1.
     */
    public static int extractSlayerHelmItemId(MenuEntry entry)
    {
        if (entry == null)
        {
            return -1;
        }
        Widget w = entry.getWidget();
        if (w == null)
        {
            return -1;
        }
        int iface = WidgetUtil.componentToInterface(w.getId());
        if (iface != InterfaceID.INVENTORY
                && iface != InterfaceID.WORNITEMS
                && iface != InterfaceID.BANKSIDE)
        {
            return -1;
        }

        int itemId = w.getItemId();
        if (itemId <= 0 && entry.getItemId() > 0)
        {
            itemId = entry.getItemId();
        }
        if (itemId <= 0 && iface == InterfaceID.WORNITEMS)
        {
            Widget child1 = w.getChild(1);
            if (child1 != null && child1.getItemId() > 0)
            {
                itemId = child1.getItemId();
            }
        }
        return isSlayerHelm(itemId) ? itemId : -1;
    }

    private static String extractString(Object[] field)
    {
        if (field == null || field.length == 0 || !(field[0] instanceof String))
        {
            return null;
        }
        String trimmed = ((String) field[0]).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
