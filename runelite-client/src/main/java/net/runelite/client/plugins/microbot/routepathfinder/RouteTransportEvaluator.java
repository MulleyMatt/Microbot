package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.shortestpath.Restriction;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportExecutionRegistry;
import net.runelite.client.plugins.microbot.shortestpath.TransportItemRequirement;
import net.runelite.client.plugins.microbot.shortestpath.TransportType;
import net.runelite.client.plugins.microbot.shortestpath.TransportVarPlayer;
import net.runelite.client.plugins.microbot.shortestpath.TransportVarbit;
import net.runelite.client.plugins.microbot.shortestpath.WorldPointUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure, client-free transport evaluator producing a fresh {@link RoutePathfinderEngineConfig} and
 * source tags for every admitted transport/teleport edge.
 */
public final class RouteTransportEvaluator
{
    private static final List<QuestState> QUEST_STATE_ORDER = Arrays.asList(
            QuestState.NOT_STARTED,
            QuestState.IN_PROGRESS,
            QuestState.FINISHED
    );

    private static final WorldPoint SPIRIT_TREE_ETCETERIA = new WorldPoint(2613, 3855, 0);
    private static final WorldPoint SPIRIT_TREE_BRIMHAVEN = new WorldPoint(2800, 3203, 0);
    private static final WorldPoint SPIRIT_TREE_PORT_SARIM = new WorldPoint(3058, 3257, 0);
    private static final WorldPoint SPIRIT_TREE_HOSIDIUS = new WorldPoint(1693, 3540, 0);
    private static final WorldPoint SPIRIT_TREE_FARMING_GUILD = new WorldPoint(1251, 3750, 0);

    private static final WorldPoint[] FARMED_SPIRIT_TREES = {
            SPIRIT_TREE_ETCETERIA,
            SPIRIT_TREE_BRIMHAVEN,
            SPIRIT_TREE_PORT_SARIM,
            SPIRIT_TREE_HOSIDIUS,
            SPIRIT_TREE_FARMING_GUILD
    };

    private RouteTransportEvaluator()
    {
    }

    @Getter
    public static final class EvaluatedGraph
    {
        private final RoutePathfinderEngineConfig engineConfig;
        private final Map<Transport, RouteTeleportSource> transportSources;

        EvaluatedGraph(
                RoutePathfinderEngineConfig engineConfig,
                Map<Transport, RouteTeleportSource> transportSources)
        {
            this.engineConfig = engineConfig;
            this.transportSources = transportSources;
        }
    }

    private static final class TeleportDestKey
    {
        private final WorldPoint destination;
        private final int maxWildernessLevel;

        TeleportDestKey(WorldPoint destination, int maxWildernessLevel)
        {
            this.destination = destination;
            this.maxWildernessLevel = maxWildernessLevel;
        }

        @Override
        public boolean equals(Object o)
        {
            if (this == o)
            {
                return true;
            }
            if (!(o instanceof TeleportDestKey))
            {
                return false;
            }
            TeleportDestKey that = (TeleportDestKey) o;
            return maxWildernessLevel == that.maxWildernessLevel
                    && Objects.equals(destination, that.destination);
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(destination, maxWildernessLevel);
        }
    }

    private static final class CandidateTeleport
    {
        final Transport transport;
        final RouteTeleportSource source;
        final int rank;

        CandidateTeleport(Transport transport, RouteTeleportSource source, int rank)
        {
            this.transport = transport;
            this.source = source;
            this.rank = rank;
        }
    }

    public static EvaluatedGraph evaluate(
            RouteStaticData staticData,
            AccountTransportSnapshot snapshot,
            RoutePathfinderConfig config)
    {
        RouteTeleportMode mode = config.teleportMode() == null
                ? RouteTeleportMode.OWNED_AND_UNLOCKED
                : config.teleportMode();
        boolean includeBank = mode == RouteTeleportMode.OWNED_AND_UNLOCKED || mode == RouteTeleportMode.ALL_ACCOUNT_UNLOCKED;
        boolean allowAccountUnlocked = mode == RouteTeleportMode.ALL_ACCOUNT_UNLOCKED;
        boolean ignoreSpellbook = allowAccountUnlocked || config.ignoreActiveSpellbook();
        boolean includeConsumables = config.includeConsumableItems();

        boolean fairyRingsAllowed = config.useFairyRings() && canUseFairyRings(snapshot, includeBank, allowAccountUnlocked);
        boolean gnomeGlidersAllowed = config.useGnomeGliders()
                && snapshot.getQuestState(Quest.THE_GRAND_TREE) == QuestState.FINISHED;
        boolean spiritTreesAllowed = config.useSpiritTrees()
                && snapshot.getQuestState(Quest.TREE_GNOME_VILLAGE) == QuestState.FINISHED;
        boolean quetzalsAllowed = config.useQuetzals()
                && snapshot.getQuestState(Quest.TWILIGHTS_PROMISE) == QuestState.FINISHED;

        Set<Integer> restrictedPoints = evaluateRestrictions(
                staticData.getResourceRestrictions(), snapshot, includeBank, allowAccountUnlocked);

        long cutoffMillis = Math.max(1, config.calculationCutoffTicks()) * 600L;
        RoutePathfinderEngineConfig engineConfig = new RoutePathfinderEngineConfig(
                staticData.getMapData(),
                cutoffMillis,
                config.avoidWilderness(),
                config.avoidDangerousNpcs(),
                config.distanceBeforeUsingTeleport(),
                restrictedPoints);

        Map<WorldPoint, Set<Transport>> merged = new HashMap<>(staticData.getBaseTransports().size() + 16);
        for (Map.Entry<WorldPoint, Set<Transport>> entry : staticData.getBaseTransports().entrySet())
        {
            merged.put(entry.getKey(), new HashSet<>(entry.getValue()));
        }

        if (config.usePoh() && snapshot.getPohConfig() != null && snapshot.getPohConfig().hasAnyFeature())
        {
            Map<WorldPoint, Set<Transport>> pohMap = RoutePohCatalog.buildPohTransports(
                    snapshot.getPohConfig(),
                    staticData.getBaseTransports(),
                    snapshot.getHouseLocationVarbit(),
                    config.usePortalNexus(),
                    snapshot.isInPoh());
            for (Map.Entry<WorldPoint, Set<Transport>> entry : pohMap.entrySet())
            {
                merged.computeIfAbsent(entry.getKey(), k -> new HashSet<>()).addAll(entry.getValue());
            }
        }

        Map<Transport, RouteTeleportSource> sources = new IdentityHashMap<>();
        Map<TeleportDestKey, CandidateTeleport> bestOriginlessTeleports = new HashMap<>();

        for (Map.Entry<WorldPoint, Set<Transport>> entry : merged.entrySet())
        {
            WorldPoint origin = entry.getKey();
            Set<Transport> admittedAtOrigin = origin == null ? null : new HashSet<>();
            Set<WorldPoint> admittedDests = origin == null ? null : new HashSet<>();
            List<Transport> rejectedAtOrigin = origin == null ? null : new ArrayList<>();

            for (Transport transport : entry.getValue())
            {
                if (transport == null || transport.getDestination() == null || transport.getType() == null)
                {
                    continue;
                }

                if (!isTypeEnabled(transport, config, snapshot.isMembersWorld(),
                        fairyRingsAllowed, gnomeGlidersAllowed, spiritTreesAllowed, quetzalsAllowed))
                {
                    if (rejectedAtOrigin != null)
                    {
                        rejectedAtOrigin.add(transport);
                    }
                    else
                    {
                        engineConfig.addBlockedTransportEdgeIfNeeded(transport);
                    }
                    continue;
                }

                RouteTeleportSource source = evaluateSingleTransport(
                        transport, snapshot, config, includeBank, allowAccountUnlocked, ignoreSpellbook, includeConsumables);

                if (source == null)
                {
                    if (rejectedAtOrigin != null)
                    {
                        rejectedAtOrigin.add(transport);
                    }
                    else
                    {
                        engineConfig.addBlockedTransportEdgeIfNeeded(transport);
                    }
                    continue;
                }

                sources.put(transport, source);
                if (origin == null)
                {
                    int rank = rankTeleport(transport, source);
                    TeleportDestKey key = new TeleportDestKey(
                            transport.getDestination(), transport.getMaxWildernessLevel());
                    CandidateTeleport existing = bestOriginlessTeleports.get(key);
                    if (existing == null || rank < existing.rank)
                    {
                        bestOriginlessTeleports.put(key, new CandidateTeleport(transport, source, rank));
                    }
                }
                else
                {
                    admittedAtOrigin.add(transport);
                    admittedDests.add(transport.getDestination());
                }
            }

            if (origin != null)
            {
                for (Transport rejected : rejectedAtOrigin)
                {
                    if (!admittedDests.contains(rejected.getDestination()))
                    {
                        engineConfig.addBlockedTransportEdgeIfNeeded(rejected);
                    }
                }
                if (!admittedAtOrigin.isEmpty())
                {
                    engineConfig.getTransports().put(origin, admittedAtOrigin);
                    engineConfig.getTransportsPacked().put(WorldPointUtil.packWorldPoint(origin), admittedAtOrigin);
                }
            }
        }

        Set<Transport> usableTeleports = new HashSet<>(bestOriginlessTeleports.size());
        for (CandidateTeleport candidate : bestOriginlessTeleports.values())
        {
            usableTeleports.add(candidate.transport);
        }
        engineConfig.setUsableTeleports(usableTeleports);

        return new EvaluatedGraph(engineConfig, sources);
    }

    private static boolean canUseFairyRings(
            AccountTransportSnapshot snapshot,
            boolean includeBank,
            boolean allowAccountUnlocked)
    {
        if (snapshot.getQuestState(Quest.FAIRYTALE_II__CURE_A_QUEEN) == QuestState.NOT_STARTED)
        {
            return false;
        }
        if (snapshot.getVarbitValue(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE) == 1)
        {
            return true;
        }
        if (snapshot.hasItem(ItemID.DRAMEN_STAFF, includeBank)
                || snapshot.hasItem(ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF, includeBank))
        {
            return true;
        }
        return allowAccountUnlocked && snapshot.getQuestState(Quest.LOST_CITY) == QuestState.FINISHED;
    }

    private static boolean isTypeEnabled(
            Transport transport,
            RoutePathfinderConfig config,
            boolean membersWorld,
            boolean fairyRingsAllowed,
            boolean gnomeGlidersAllowed,
            boolean spiritTreesAllowed,
            boolean quetzalsAllowed)
    {
        TransportType type = transport.getType();
        if (!membersWorld)
        {
            switch (type)
            {
                case AGILITY_SHORTCUT:
                case GRAPPLE_SHORTCUT:
                case BOAT:
                case CHARTER_SHIP:
                case FAIRY_RING:
                case GNOME_GLIDER:
                case MINECART:
                case POH:
                case QUETZAL:
                case WILDERNESS_OBELISK:
                case TELEPORTATION_LEVER:
                case TELEPORTATION_MINIGAME:
                case MAGIC_CARPET:
                case SPIRIT_TREE:
                case HOT_AIR_BALLOON:
                case MAGIC_MUSHTREE:
                    return false;
                default:
                    break;
            }
        }
        if (transport.isMembers() && !membersWorld)
        {
            return false;
        }

        switch (type)
        {
            case AGILITY_SHORTCUT:
                return config.useAgilityShortcuts();
            case GRAPPLE_SHORTCUT:
                return config.useGrappleShortcuts();
            case BOAT:
                return config.useBoats();
            case CANOE:
                return config.useCanoes();
            case CHARTER_SHIP:
                return config.useCharterShips();
            case SHIP:
                return config.useShips();
            case FAIRY_RING:
                return fairyRingsAllowed;
            case GNOME_GLIDER:
                return gnomeGlidersAllowed;
            case MINECART:
                return config.useMinecarts();
            case NPC:
                return config.useNpcs();
            case POH:
                return config.usePoh();
            case QUETZAL:
                return quetzalsAllowed;
            case SPIRIT_TREE:
                return spiritTreesAllowed && isSpiritTreeEnabled(transport, config);
            case TELEPORTATION_ITEM:
                return true;
            case TELEPORTATION_MINIGAME:
                return config.useMinigameTeleports();
            case TELEPORTATION_LEVER:
                return config.useTeleportationLevers();
            case TELEPORTATION_PORTAL:
                return config.useTeleportationPortals();
            case TELEPORTATION_SPELL:
                return config.useTeleportationSpells();
            case MAGIC_CARPET:
                return config.useMagicCarpets();
            case HOT_AIR_BALLOON:
                return config.useHotAirBalloons();
            case MAGIC_MUSHTREE:
                return config.useMagicMushtrees();
            case SEASONAL_TRANSPORT:
                return false;
            case WILDERNESS_OBELISK:
                return false; // Random destination cannot be deterministically planned.
            default:
                return true;
        }
    }

    private static boolean isSpiritTreeEnabled(Transport transport, RoutePathfinderConfig config)
    {
        boolean[] toggles = {
                config.spiritTreeEtceteria(),
                config.spiritTreeBrimhaven(),
                config.spiritTreePortSarim(),
                config.spiritTreeHosidius(),
                config.spiritTreeFarmingGuild()
        };
        WorldPoint origin = transport.getOrigin();
        WorldPoint destination = transport.getDestination();
        for (int i = 0; i < FARMED_SPIRIT_TREES.length; i++)
        {
            if (!toggles[i])
            {
                WorldPoint tree = FARMED_SPIRIT_TREES[i];
                if ((destination != null && destination.equals(tree))
                        || (origin != null && origin.distanceTo2D(tree) <= 5))
                {
                    return false;
                }
            }
        }
        return true;
    }

    private static RouteTeleportSource evaluateSingleTransport(
            Transport transport,
            AccountTransportSnapshot snapshot,
            RoutePathfinderConfig config,
            boolean includeBank,
            boolean allowAccountUnlocked,
            boolean ignoreSpellbook,
            boolean includeConsumables)
    {
        TransportType type = transport.getType();
        if (type == TransportType.TELEPORTATION_SPELL
                && TransportExecutionRegistry.homeTeleportFor(transport.getDisplayInfo()).isPresent()
                && !config.useHomeTeleports())
        {
            return null;
        }

        if (!meetsLevels(transport.getSkillLevels(), snapshot))
        {
            return null;
        }
        if (transport.isQuestLocked() && !meetsQuests(transport.getQuests(), snapshot))
        {
            return null;
        }

        boolean usedOtherSpellbook = false;
        for (TransportVarbit check : transport.getVarbits())
        {
            if (type == TransportType.TELEPORTATION_SPELL
                    && check.getVarbitId() == VarbitID.SPELLBOOK)
            {
                boolean matchesActive = check.matches(snapshot.getActiveSpellbook());
                if (!matchesActive)
                {
                    if (!ignoreSpellbook)
                    {
                        return null;
                    }
                    usedOtherSpellbook = true;
                }
                continue;
            }
            if (!check.matches(snapshot.getVarbitValue(check.getVarbitId())))
            {
                return null;
            }
        }

        for (TransportVarPlayer check : transport.getVarplayers())
        {
            if (!check.matches(snapshot.getVarplayerValue(check.getVarplayerId())))
            {
                return null;
            }
        }

        if (transport.getCurrencyAmount() > 0 && !allowAccountUnlocked)
        {
            int itemId = currencyItemId(transport.getCurrencyName());
            if (itemId > 0 && snapshot.getItemQuantity(itemId, includeBank) < transport.getCurrencyAmount())
            {
                return null;
            }
        }

        if (type == TransportType.POH)
        {
            return RouteTeleportSource.POH;
        }

        if (type == TransportType.TELEPORTATION_ITEM)
        {
            if (!includeConsumables && transport.isConsumable())
            {
                return null;
            }
            if (meetsItemRequirements(transport.getItemRequirements(), snapshot, false))
            {
                return RouteTeleportSource.CARRIED;
            }
            if (includeBank && meetsItemRequirements(transport.getItemRequirements(), snapshot, true))
            {
                return RouteTeleportSource.BANK;
            }
            if (allowAccountUnlocked && AccountUnlockGate.isTeleportItemUnlockedOnAccount(transport, snapshot))
            {
                return RouteTeleportSource.ACCOUNT_UNLOCKED;
            }
            return null;
        }

        if (type == TransportType.TELEPORTATION_SPELL)
        {
            if (TransportExecutionRegistry.homeTeleportFor(transport.getDisplayInfo()).isPresent())
            {
                return usedOtherSpellbook ? RouteTeleportSource.OTHER_SPELLBOOK : RouteTeleportSource.SPELLBOOK;
            }
            boolean hasRunesCarried = meetsItemRequirements(transport.getItemRequirements(), snapshot, false);
            if (hasRunesCarried)
            {
                return usedOtherSpellbook ? RouteTeleportSource.OTHER_SPELLBOOK : RouteTeleportSource.SPELLBOOK;
            }
            if (includeBank && meetsItemRequirements(transport.getItemRequirements(), snapshot, true))
            {
                return usedOtherSpellbook ? RouteTeleportSource.OTHER_SPELLBOOK : RouteTeleportSource.BANK;
            }
            if (allowAccountUnlocked)
            {
                return RouteTeleportSource.ACCOUNT_UNLOCKED;
            }
            return null;
        }

        if (type == TransportType.TELEPORTATION_MINIGAME)
        {
            return RouteTeleportSource.NETWORK;
        }

        RouteTeleportSource defaultSource = (type == TransportType.AGILITY_SHORTCUT
                || type == TransportType.GRAPPLE_SHORTCUT)
                ? RouteTeleportSource.SHORTCUT
                : RouteTeleportSource.NETWORK;

        if (!transport.getItemRequirements().isEmpty())
        {
            if (meetsItemRequirements(transport.getItemRequirements(), snapshot, false))
            {
                return defaultSource;
            }
            if (includeBank && meetsItemRequirements(transport.getItemRequirements(), snapshot, true))
            {
                return RouteTeleportSource.BANK;
            }
            if (allowAccountUnlocked)
            {
                return RouteTeleportSource.ACCOUNT_UNLOCKED;
            }
            return null;
        }

        return defaultSource;
    }

    private static boolean meetsLevels(int[] required, AccountTransportSnapshot snapshot)
    {
        if (required == null)
        {
            return true;
        }
        for (int i = 0; i < required.length; i++)
        {
            if (required[i] > 0 && snapshot.getEffectiveLevel(i) < required[i])
            {
                return false;
            }
        }
        return true;
    }

    private static boolean meetsQuests(Map<Quest, QuestState> quests, AccountTransportSnapshot snapshot)
    {
        if (quests == null || quests.isEmpty())
        {
            return true;
        }
        for (Map.Entry<Quest, QuestState> entry : quests.entrySet())
        {
            int playerIdx = QUEST_STATE_ORDER.indexOf(snapshot.getQuestState(entry.getKey()));
            int requiredIdx = QUEST_STATE_ORDER.indexOf(entry.getValue());
            if (requiredIdx < 0 || playerIdx < requiredIdx)
            {
                return false;
            }
        }
        return true;
    }

    static boolean meetsItemRequirements(
            List<TransportItemRequirement> requirements,
            AccountTransportSnapshot snapshot,
            boolean includeBank)
    {
        if (requirements == null || requirements.isEmpty())
        {
            return true;
        }
        Optional<TransportItemRequirement.ProviderSelection> selection = TransportItemRequirement.selectProviders(
                requirements,
                itemId -> snapshot.getAvailableQuantity(itemId, includeBank),
                itemId -> snapshot.hasItem(itemId, includeBank),
                itemId -> snapshot.hasItem(itemId, includeBank));
        return selection.isPresent();
    }

    private static Set<Integer> evaluateRestrictions(
            List<Restriction> restrictions,
            AccountTransportSnapshot snapshot,
            boolean includeBank,
            boolean allowAccountUnlocked)
    {
        if (restrictions == null || restrictions.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<Integer> restricted = new HashSet<>();
        for (Restriction r : restrictions)
        {
            if (r == null)
            {
                continue;
            }
            boolean unconditional = r.getQuests().isEmpty()
                    && r.getVarbits().isEmpty()
                    && r.getVarplayers().isEmpty()
                    && !r.isMembers()
                    && Arrays.stream(r.getSkillLevels()).allMatch(lvl -> lvl == 0)
                    && r.getItemIdRequirements().isEmpty();
            if (unconditional)
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (r.isMembers() && !snapshot.isMembersWorld())
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (!meetsQuests(r.getQuests(), snapshot))
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (r.getVarbits().stream().anyMatch(v -> !v.matches(snapshot.getVarbitValue(v.getVarbitId()))))
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (r.getVarplayers().stream().anyMatch(v -> !v.matches(snapshot.getVarplayerValue(v.getVarplayerId()))))
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (!meetsLevels(r.getSkillLevels(), snapshot))
            {
                restricted.add(r.getPackedWorldPoint());
                continue;
            }
            if (!r.getItemIdRequirements().isEmpty() && !allowAccountUnlocked)
            {
                boolean hasAny = r.getItemIdRequirements().stream()
                        .flatMap(Set::stream)
                        .anyMatch(id -> snapshot.hasItem(id, includeBank));
                if (!hasAny)
                {
                    restricted.add(r.getPackedWorldPoint());
                }
            }
        }
        return restricted;
    }

    private static int rankTeleport(Transport transport, RouteTeleportSource source)
    {
        boolean perm = !transport.isConsumable();
        switch (source)
        {
            case CARRIED:
                return perm ? 10 : 20;
            case SPELLBOOK:
                return 15;
            case POH:
                return 18;
            case BANK:
                return perm ? 30 : 40;
            case OTHER_SPELLBOOK:
                return 50;
            case ACCOUNT_UNLOCKED:
                return perm ? 60 : 65;
            case SHORTCUT:
            case NETWORK:
            default:
                return 70;
        }
    }

    private static int currencyItemId(String currencyName)
    {
        if (currencyName == null || currencyName.trim().isEmpty())
        {
            return -1;
        }
        switch (currencyName.trim().toLowerCase(Locale.ROOT))
        {
            case "coins":
                return ItemID.COINS;
            case "ecto-token":
                return ItemID.ECTOTOKEN;
            default:
                return -1;
        }
    }
}
