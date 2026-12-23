package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.shortestpath.Restriction;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.SplitFlagMap;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Thread-safe lazy singleton holding read-only static collision and transport resources.
 * Never mutates shared {@link Transport} entries or touches {@code ShortestPathPlugin} static state.
 */
@Slf4j
@Getter
public final class RouteStaticData
{
    private static volatile RouteStaticData instance;

    private final SplitFlagMap mapData;
    private final Map<WorldPoint, Set<Transport>> baseTransports;
    private final List<Restriction> resourceRestrictions;
    private final Set<Quest> referencedQuests;
    private final int[] referencedVarbitIds;
    private final int[] referencedVarplayerIds;

    private RouteStaticData(
            SplitFlagMap mapData,
            Map<WorldPoint, Set<Transport>> baseTransports,
            List<Restriction> resourceRestrictions)
    {
        this.mapData = mapData;
        Map<WorldPoint, Set<Transport>> immutableTransports = new HashMap<>(baseTransports.size());
        Set<Quest> quests = EnumSet.noneOf(Quest.class);
        Set<Integer> varbits = new HashSet<>();
        Set<Integer> varplayers = new HashSet<>();

        for (Map.Entry<WorldPoint, Set<Transport>> entry : baseTransports.entrySet())
        {
            Set<Transport> valid = new HashSet<>(entry.getValue().size());
            for (Transport t : entry.getValue())
            {
                if (t == null)
                {
                    continue;
                }
                valid.add(t);
                if (t.getQuests() != null)
                {
                    quests.addAll(t.getQuests().keySet());
                }
                t.getVarbits().forEach(v -> varbits.add(v.getVarbitId()));
                t.getVarplayers().forEach(v -> varplayers.add(v.getVarplayerId()));
            }
            immutableTransports.put(entry.getKey(), Collections.unmodifiableSet(valid));
        }

        for (Restriction r : resourceRestrictions)
        {
            if (r == null)
            {
                continue;
            }
            if (r.getQuests() != null)
            {
                quests.addAll(r.getQuests().keySet());
            }
            r.getVarbits().forEach(v -> varbits.add(v.getVarbitId()));
            r.getVarplayers().forEach(v -> varplayers.add(v.getVarplayerId()));
        }

        // Core quests & varbits required for networks, POH, spellbook, and unlock gates.
        quests.addAll(Arrays.asList(
                Quest.FAIRYTALE_II__CURE_A_QUEEN,
                Quest.LOST_CITY,
                Quest.THE_GRAND_TREE,
                Quest.TREE_GNOME_VILLAGE,
                Quest.TWILIGHTS_PROMISE,
                Quest.CLIENT_OF_KOUREND,
                Quest.GHOSTS_AHOY,
                Quest.MOURNINGS_END_PART_I,
                Quest.MONKEY_MADNESS_II,
                Quest.THE_FREMENNIK_TRIALS,
                Quest.ENAKHRAS_LAMENT,
                Quest.A_TASTE_OF_HOPE,
                Quest.DRAGON_SLAYER_II,
                Quest.A_KINGDOM_DIVIDED,
                Quest.TEMPLE_OF_THE_EYE,
                Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE,
                Quest.MAKING_FRIENDS_WITH_MY_ARM,
                Quest.THE_DIG_SITE
        ));

        varbits.add(VarbitID.SPELLBOOK);
        varbits.add(VarbitID.POH_HOUSE_LOCATION);
        varbits.add(VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE);
        varbits.add(VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.FALADOR_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.WILDERNESS_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.WESTERN_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.WESTERN_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.KANDARIN_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.KANDARIN_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.VARROCK_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.DESERT_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.DESERT_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.DESERT_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.MORYTANIA_DIARY_EASY_COMPLETE);
        varbits.add(VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.MORYTANIA_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.FREMENNIK_DIARY_EASY_COMPLETE);
        varbits.add(VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.FREMENNIK_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.ATJUN_HARD_DONE);
        varbits.add(VarbitID.KARAMJA_DIARY_ELITE_COMPLETE);
        varbits.add(VarbitID.KOUREND_DIARY_EASY_COMPLETE);
        varbits.add(VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE);
        varbits.add(VarbitID.KOUREND_DIARY_HARD_COMPLETE);
        varbits.add(VarbitID.KOUREND_DIARY_ELITE_COMPLETE);

        varplayers.add(VarPlayerID.QP);

        this.baseTransports = Collections.unmodifiableMap(immutableTransports);
        this.resourceRestrictions = Collections.unmodifiableList(resourceRestrictions);
        this.referencedQuests = Collections.unmodifiableSet(quests);
        this.referencedVarbitIds = varbits.stream().mapToInt(Integer::intValue).sorted().toArray();
        this.referencedVarplayerIds = varplayers.stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    public static RouteStaticData getIfLoaded()
    {
        return instance;
    }

    public static RouteStaticData getInstance()
    {
        RouteStaticData local = instance;
        if (local == null)
        {
            synchronized (RouteStaticData.class)
            {
                local = instance;
                if (local == null)
                {
                    long t0 = System.currentTimeMillis();
                    SplitFlagMap map = SplitFlagMap.fromResources();
                    Map<WorldPoint, Set<Transport>> transports = Transport.loadAllFromResources();
                    List<Restriction> restrictions = Restriction.loadAllFromResources();
                    local = new RouteStaticData(map, transports, restrictions);
                    instance = local;
                    log.debug("[RoutePathfinder] Loaded static data in {}ms (origins={}, restrictions={})",
                            System.currentTimeMillis() - t0, transports.size(), restrictions.size());
                }
            }
        }
        return local;
    }

    /**
     * Package-private factory for headless unit tests with custom maps/transports.
     */
    static RouteStaticData forTest(
            SplitFlagMap mapData,
            Map<WorldPoint, Set<Transport>> baseTransports,
            List<Restriction> resourceRestrictions)
    {
        return new RouteStaticData(mapData, baseTransports, resourceRestrictions);
    }
}
