package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.client.plugins.microbot.api.boat.data.PortLocation;
import net.runelite.client.plugins.microbot.api.boat.data.PortTaskData;
import net.runelite.client.plugins.microbot.api.boat.data.PortTaskVarbits;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Resolves active Port Courier Tasks, 2x XP retrieval task detection, and recommended route ports.
 */
public final class SailingCourierAdvisor
{
    public enum BoardEntryPriority
    {
        RETRIEVAL_RECOMMENDED,
        DELIVERY_RECOMMENDED,
        OTHER
    }

    @Value
    public static class ActiveCourierTask
    {
        int slot;
        PortTaskData data;
        int taken;
        int delivered;
        boolean retrieval;
    }

    private SailingCourierAdvisor()
    {
    }

    public static boolean isRetrievalTask(PortTaskData task)
    {
        return task != null && task.getCargoLocation() != task.getNoticeBoard();
    }

    public static Set<PortLocation> getRecommendedPortsForStep(SailingRouteStep step)
    {
        if (step == null)
        {
            return Collections.emptySet();
        }
        switch (step)
        {
            case COURIER_SARIM_PANDEMONIUM:
            case COURIER_UNTIL_SKIFF:
                return EnumSet.of(PortLocation.PORT_SARIM, PortLocation.PANDEMONIUM);
            case COURIER_MUSA_CATHERBY:
                return EnumSet.of(PortLocation.MUSA_POINT, PortLocation.CATHERBY);
            case COURIER_CATHERBY_BRIMHAVEN:
                return EnumSet.of(PortLocation.CATHERBY, PortLocation.BRIMHAVEN);
            case PUSH_TO_55_SUMMER_SHORE:
                return EnumSet.of(
                        PortLocation.SUMMER_SHORE,
                        PortLocation.ALDARIN,
                        PortLocation.VOID_KNIGHTS_OUTPOST,
                        PortLocation.BRIMHAVEN,
                        PortLocation.PORT_SARIM
                );
            default:
                return Collections.emptySet();
        }
    }

    public static List<ActiveCourierTask> readActiveTasks(Client client)
    {
        if (client == null)
        {
            return Collections.emptyList();
        }
        List<ActiveCourierTask> tasks = new ArrayList<>();
        for (int slot = 0; slot <= 4; slot++)
        {
            int idVarbit = findSlotVarbit(slot, PortTaskVarbits.TaskType.ID);
            int takenVarbit = findSlotVarbit(slot, PortTaskVarbits.TaskType.TAKEN);
            int deliveredVarbit = findSlotVarbit(slot, PortTaskVarbits.TaskType.DELIVERED);
            if (idVarbit <= 0)
            {
                continue;
            }
            int taskId = safeVarbit(client, idVarbit);
            if (taskId <= 0)
            {
                continue;
            }
            PortTaskData data = PortTaskData.fromId(taskId);
            if (data == null)
            {
                continue;
            }
            int taken = takenVarbit > 0 ? safeVarbit(client, takenVarbit) : 0;
            int delivered = deliveredVarbit > 0 ? safeVarbit(client, deliveredVarbit) : 0;
            tasks.add(new ActiveCourierTask(slot, data, taken, delivered, isRetrievalTask(data)));
        }
        return tasks;
    }

    /**
     * Classifies a Port Task Board widget row description into retrieval-recommended,
     * delivery-recommended, or other based on the active route step's paired ports.
     */
    public static BoardEntryPriority classifyNoticeBoardEntry(String cleanText, Set<PortLocation> recommendedPorts)
    {
        if (cleanText == null || cleanText.trim().isEmpty())
        {
            return BoardEntryPriority.OTHER;
        }
        String lower = cleanText.toLowerCase(Locale.ROOT);
        boolean matchesRecommendedPort = false;
        if (recommendedPorts != null && !recommendedPorts.isEmpty())
        {
            for (PortLocation port : recommendedPorts)
            {
                String portName = port.getName().toLowerCase(Locale.ROOT);
                String shortName = portName.replace("the ", "");
                if (lower.contains(portName) || lower.contains(shortName))
                {
                    matchesRecommendedPort = true;
                    break;
                }
            }
        }
        if (!matchesRecommendedPort)
        {
            return BoardEntryPriority.OTHER;
        }
        boolean looksLikeRetrieval = lower.contains("collect")
                || lower.contains("pick up")
                || lower.contains("pickup")
                || lower.contains("fetch")
                || lower.contains("retrieve")
                || lower.contains("bring")
                || lower.contains("from ");
        return looksLikeRetrieval
                ? BoardEntryPriority.RETRIEVAL_RECOMMENDED
                : BoardEntryPriority.DELIVERY_RECOMMENDED;
    }

    private static int findSlotVarbit(int slot, PortTaskVarbits.TaskType type)
    {
        for (PortTaskVarbits v : PortTaskVarbits.values())
        {
            if (v.getSlot() == slot && v.getType() == type)
            {
                return v.getId();
            }
        }
        return -1;
    }

    private static int safeVarbit(Client client, int varbitId)
    {
        try
        {
            return client.getVarbitValue(varbitId);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }
}
