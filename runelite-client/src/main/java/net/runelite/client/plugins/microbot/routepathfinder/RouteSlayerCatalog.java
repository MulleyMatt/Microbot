package net.runelite.client.plugins.microbot.routepathfinder;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.PathfinderConfig;
import net.runelite.client.plugins.slayer.Task;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Thread-safe lazy catalog mapping Slayer task names to cleaned, deduplicated, reachable spawn
 * locations. Loads {@code /npc/monsters_complete.json} and {@code /npc/npcs_locations.json}
 * directly without touching {@code Rs2NpcManager}'s unsynchronized static state.
 */
@Slf4j
public final class RouteSlayerCatalog
{
    public static final int MAX_SUBMENU_LOCATIONS = 20;

    private static final String MONSTERS_RESOURCE = "/npc/monsters_complete.json";
    private static final String LOCATIONS_RESOURCE = "/npc/npcs_locations.json";

    private static final Set<String> EXCLUDED_NPCS = Set.of(
            "bouncer",
            "kolodion",
            "respiratory system",
            "damien leucurte",
            "glough",
            "general khazard",
            "a doubt",
            "avatar of destruction",
            "count draynor",
            "dessous",
            "arrg",
            "dad",
            "berry",
            "balfrug kreeyath",
            "tstanon karlak",
            "zakl'n gritch"
    );

    private static final Set<String> EXCLUDED_LOCATION_NAMES = Set.of(
            "",
            "default",
            "pet rock",
            "lady zay",
            "mynydd"
    );

    private static final Set<String> WILDERNESS_NAME_KEYWORDS = Set.of(
            "wilderness",
            "revenant",
            "lava maze",
            "lava dragon",
            "chaos temple",
            "demonic ruins",
            "dark warriors",
            "forgotten cemetery",
            "graveyard of shadows",
            "bandit camp",
            "magic axe",
            "rogues' castle",
            "pirates' hideout",
            "frozen waste",
            "king black dragon",
            "scorpia",
            "callisto",
            "venenatis",
            "vet'ion",
            "artio",
            "spindel",
            "calvar'ion",
            "chaos elemental",
            "chaos fanatic",
            "crazy archaeologist"
    );

    private static final Set<String> SPECIAL_VARIANT_NPCS = Set.of(
            "alchemical hydra",
            "demonic gorilla",
            "tormented demon",
            "brutal black dragon",
            "brutal blue dragon",
            "brutal red dragon",
            "brutal green dragon",
            "king black dragon",
            "cerberus",
            "abyssal sire",
            "vorkath",
            "thermonuclear smoke devil",
            "kraken",
            "basilisk knight",
            "vyrewatch sentinel",
            "deviant spectre",
            "mutated bloodveld",
            "greater nechryael",
            "kalphite queen",
            "adamant dragon",
            "rune dragon",
            "mithril dragon",
            "bronze dragon",
            "iron dragon",
            "steel dragon",
            "wyrmling",
            "shadow wyrm",
            "ancient zygomite",
            "araxxor"
    );

    private static final Map<String, List<String>> KONAR_AREA_ALIASES = buildKonarAliases();
    private static final Map<String, List<SlayerSpawnLocation>> CURATED_OVERRIDES = buildCuratedOverrides();
    private static final Map<String, List<SlayerSpawnLocation>> CURATED_SUPPLEMENTS = buildCuratedSupplements();

    private static final List<String> METAL_DRAGON_SOURCES = Arrays.asList(
            "Bronze dragon",
            "Iron dragon",
            "Steel dragon",
            "Mithril dragon",
            "Adamant dragon",
            "Rune dragon"
    );

    private static volatile RouteSlayerCatalog instance;

    private final Map<String, Set<String>> categoryToNpcs;
    private final Map<String, List<RawLoc>> npcToLocations;
    private final Map<String, List<SlayerSpawnLocation>> testOverrides;

    private RouteSlayerCatalog(
            Map<String, Set<String>> categoryToNpcs,
            Map<String, List<RawLoc>> npcToLocations,
            Map<String, List<SlayerSpawnLocation>> testOverrides)
    {
        this.categoryToNpcs = categoryToNpcs;
        this.npcToLocations = npcToLocations;
        this.testOverrides = testOverrides;
    }

    @Getter
    public static final class SlayerSpawnLocation
    {
        private final String displayName;
        private final String areaName;
        private final WorldPoint targetPoint;
        private final boolean wilderness;
        private final int spawnCount;

        public SlayerSpawnLocation(
                String displayName,
                String areaName,
                WorldPoint targetPoint,
                boolean wilderness,
                int spawnCount)
        {
            this.displayName = displayName;
            this.areaName = areaName;
            this.targetPoint = targetPoint;
            this.wilderness = wilderness;
            this.spawnCount = spawnCount;
        }

        public String formatMenuLabel(boolean hideWildyTag)
        {
            if (wilderness && !hideWildyTag
                    && !displayName.toLowerCase(Locale.ROOT).contains("wilderness"))
            {
                return displayName + " (Wildy)";
            }
            return displayName;
        }
    }

    private static final class RawMonsterDto
    {
        String name;
        List<String> category;
    }

    private static final class RawLocationDto
    {
        String location_name;
        List<List<Integer>> coords;
    }

    private static final class RawLoc
    {
        final String displayName;
        final String areaName;
        final WorldPoint targetPoint;
        final boolean wilderness;
        final int spawnCount;

        RawLoc(String displayName, String areaName, WorldPoint targetPoint, boolean wilderness, int spawnCount)
        {
            this.displayName = displayName;
            this.areaName = areaName;
            this.targetPoint = targetPoint;
            this.wilderness = wilderness;
            this.spawnCount = spawnCount;
        }
    }

    public static RouteSlayerCatalog getIfLoaded()
    {
        return instance;
    }

    public static RouteSlayerCatalog getInstance()
    {
        RouteSlayerCatalog local = instance;
        if (local == null)
        {
            synchronized (RouteSlayerCatalog.class)
            {
                local = instance;
                if (local == null)
                {
                    long t0 = System.currentTimeMillis();
                    local = loadFromResources();
                    instance = local;
                    log.debug("[RoutePathfinder] Loaded Slayer catalog in {}ms (categories={}, npcs={})",
                            System.currentTimeMillis() - t0,
                            local.categoryToNpcs.size(),
                            local.npcToLocations.size());
                }
            }
        }
        return local;
    }

    /**
     * Package-private factory for isolated unit tests.
     */
    static RouteSlayerCatalog forTest(Map<String, List<SlayerSpawnLocation>> entries)
    {
        Map<String, List<SlayerSpawnLocation>> normalized = new HashMap<>();
        if (entries != null)
        {
            for (Map.Entry<String, List<SlayerSpawnLocation>> e : entries.entrySet())
            {
                normalized.put(e.getKey().toLowerCase(Locale.ROOT), new ArrayList<>(e.getValue()));
            }
        }
        return new RouteSlayerCatalog(Collections.emptyMap(), Collections.emptyMap(), normalized);
    }

    /**
     * Resolves deduplicated, Konar/Krystilia-filtered, deterministically sorted spawn locations
     * for {@code task}. Never returns {@code null}.
     */
    public List<SlayerSpawnLocation> resolveLocations(RouteSlayerTaskState task)
    {
        if (task == null || task.getTaskName() == null || task.getTaskName().trim().isEmpty())
        {
            return Collections.emptyList();
        }
        String key = task.getTaskName().trim().toLowerCase(Locale.ROOT);
        List<SlayerSpawnLocation> raw;

        if (testOverrides != null)
        {
            List<SlayerSpawnLocation> testList = testOverrides.get(key);
            raw = testList == null ? Collections.emptyList() : new ArrayList<>(testList);
        }
        else
        {
            raw = gatherCandidates(task.getTaskName(), key);
        }

        if (raw.isEmpty())
        {
            return Collections.emptyList();
        }

        List<SlayerSpawnLocation> filtered = applyTaskRestriction(raw, task);
        sortLocations(filtered, task.isWildernessMaster());

        if (filtered.size() > MAX_SUBMENU_LOCATIONS)
        {
            return new ArrayList<>(filtered.subList(0, MAX_SUBMENU_LOCATIONS));
        }
        return filtered;
    }

    private List<SlayerSpawnLocation> gatherCandidates(String taskName, String key)
    {
        List<SlayerSpawnLocation> curatedOverride = CURATED_OVERRIDES.get(key);
        if (curatedOverride != null)
        {
            return new ArrayList<>(curatedOverride);
        }

        List<SlayerSpawnLocation> gathered = new ArrayList<>();
        Set<String> matchedNpcKeys = new LinkedHashSet<>();

        if ("metal dragons".equals(key))
        {
            for (String src : METAL_DRAGON_SOURCES)
            {
                matchedNpcKeys.add(src.toLowerCase(Locale.ROOT));
            }
        }
        else
        {
            Set<String> lookupKeys = buildLookupKeys(taskName);
            for (String lk : lookupKeys)
            {
                Set<String> npcsInCategory = categoryToNpcs.get(lk);
                if (npcsInCategory != null)
                {
                    for (String npc : npcsInCategory)
                    {
                        String nl = npc.toLowerCase(Locale.ROOT);
                        if (!isExcludedNpc(nl))
                        {
                            matchedNpcKeys.add(nl);
                        }
                    }
                }
                if (npcToLocations.containsKey(lk) && !isExcludedNpc(lk))
                {
                    matchedNpcKeys.add(lk);
                }
            }
        }

        // First collect area names occupied by regular NPCs so special variants get a clear suffix
        // when they share an area with standard spawns.
        Map<String, String> regularAreaOwners = new HashMap<>();
        for (String npcKey : matchedNpcKeys)
        {
            if (SPECIAL_VARIANT_NPCS.contains(npcKey))
            {
                continue;
            }
            List<RawLoc> locs = npcToLocations.get(npcKey);
            if (locs == null)
            {
                continue;
            }
            for (RawLoc loc : locs)
            {
                regularAreaOwners.putIfAbsent(normalizeAlphaNum(loc.displayName), npcKey);
            }
        }

        Map<String, SlayerSpawnLocation> deduped = new LinkedHashMap<>();
        for (String npcKey : matchedNpcKeys)
        {
            List<RawLoc> locs = npcToLocations.get(npcKey);
            if (locs == null || locs.isEmpty())
            {
                continue;
            }
            boolean isSpecial = SPECIAL_VARIANT_NPCS.contains(npcKey);
            String prettyNpc = prettifyNpcKey(npcKey);
            for (RawLoc loc : locs)
            {
                String display = loc.displayName;
                String baseNorm = normalizeAlphaNum(display);
                if (isSpecial && (regularAreaOwners.containsKey(baseNorm)
                        || "metal dragons".equals(key)))
                {
                    String lowerDisplay = display.toLowerCase(Locale.ROOT);
                    if (!lowerDisplay.contains(npcKey))
                    {
                        display = display + " (" + prettyNpc + ")";
                    }
                }
                SlayerSpawnLocation candidate = new SlayerSpawnLocation(
                        display, loc.areaName, loc.targetPoint, loc.wilderness, loc.spawnCount);
                String dedupKey = normalizeAlphaNum(display);
                SlayerSpawnLocation existing = deduped.get(dedupKey);
                if (existing == null || candidate.getSpawnCount() > existing.getSpawnCount())
                {
                    deduped.put(dedupKey, candidate);
                }
            }
        }

        List<SlayerSpawnLocation> supplements = CURATED_SUPPLEMENTS.get(key);
        if (supplements != null)
        {
            for (SlayerSpawnLocation sup : supplements)
            {
                String dedupKey = normalizeAlphaNum(sup.getDisplayName());
                deduped.putIfAbsent(dedupKey, sup);
            }
        }

        gathered.addAll(deduped.values());
        return gathered;
    }

    private static Set<String> buildLookupKeys(String taskName)
    {
        Set<String> keys = new LinkedHashSet<>();
        addVariations(keys, taskName);

        Task taskEnum = Task.getTask(taskName);
        if (taskEnum != null && taskEnum.getTargetNames() != null)
        {
            for (String target : taskEnum.getTargetNames())
            {
                addVariations(keys, target);
            }
        }
        return keys;
    }

    private static void addVariations(Set<String> keys, String raw)
    {
        if (raw == null)
        {
            return;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        if (lower.isEmpty())
        {
            return;
        }
        keys.add(lower);
        if (lower.startsWith("the "))
        {
            String stripped = lower.substring(4).trim();
            keys.add(stripped);
            addSingulars(keys, stripped);
        }
        addSingulars(keys, lower);
    }

    private static void addSingulars(Set<String> keys, String lower)
    {
        if (lower.endsWith("ies") && lower.length() > 3)
        {
            keys.add(lower.substring(0, lower.length() - 3) + "y");
        }
        if (lower.endsWith("es") && lower.length() > 2)
        {
            keys.add(lower.substring(0, lower.length() - 2));
        }
        if (lower.endsWith("s") && lower.length() > 1)
        {
            keys.add(lower.substring(0, lower.length() - 1));
        }
    }

    private static List<SlayerSpawnLocation> applyTaskRestriction(
            List<SlayerSpawnLocation> locations,
            RouteSlayerTaskState task)
    {
        String assignedArea = task.getAssignedArea();
        if (assignedArea != null && !assignedArea.trim().isEmpty())
        {
            List<SlayerSpawnLocation> matching = new ArrayList<>();
            for (SlayerSpawnLocation loc : locations)
            {
                if (matchesAssignedArea(loc, assignedArea))
                {
                    matching.add(loc);
                }
            }
            if (!matching.isEmpty())
            {
                return matching;
            }
            return new ArrayList<>(locations);
        }

        if (task.isWildernessMaster())
        {
            List<SlayerSpawnLocation> wildy = new ArrayList<>();
            for (SlayerSpawnLocation loc : locations)
            {
                if (loc.isWilderness())
                {
                    wildy.add(loc);
                }
            }
            if (!wildy.isEmpty())
            {
                return wildy;
            }
        }
        return new ArrayList<>(locations);
    }

    private static boolean matchesAssignedArea(SlayerSpawnLocation loc, String assignedArea)
    {
        String targetNorm = normalizeAlphaNum(assignedArea);
        String locAreaNorm = normalizeAlphaNum(loc.getAreaName());
        String locDisplayNorm = normalizeAlphaNum(loc.getDisplayName());
        if (targetNorm.isEmpty())
        {
            return false;
        }
        if (!locAreaNorm.isEmpty()
                && (locAreaNorm.equals(targetNorm)
                || locAreaNorm.contains(targetNorm)
                || targetNorm.contains(locAreaNorm)
                || locDisplayNorm.contains(targetNorm)))
        {
            return true;
        }
        List<String> aliases = KONAR_AREA_ALIASES.get(targetNorm);
        if (aliases != null)
        {
            for (String alias : aliases)
            {
                if (locAreaNorm.contains(alias) || locDisplayNorm.contains(alias))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static void sortLocations(List<SlayerSpawnLocation> list, boolean wildernessTask)
    {
        Comparator<SlayerSpawnLocation> byName =
                Comparator.comparing(SlayerSpawnLocation::getDisplayName, String.CASE_INSENSITIVE_ORDER);
        if (wildernessTask)
        {
            list.sort(byName);
            return;
        }
        list.sort(Comparator.comparing(SlayerSpawnLocation::isWilderness).thenComparing(byName));
    }

    private static RouteSlayerCatalog loadFromResources()
    {
        Gson gson = new Gson();
        Map<String, Set<String>> catToNpcs = new HashMap<>();
        Map<String, List<RawLoc>> npcToLocs = new HashMap<>();

        try (InputStream is = RouteSlayerCatalog.class.getResourceAsStream(MONSTERS_RESOURCE))
        {
            if (is != null)
            {
                try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8))
                {
                    Type type = new TypeToken<Map<String, RawMonsterDto>>() {}.getType();
                    Map<String, RawMonsterDto> rawMonsters = gson.fromJson(reader, type);
                    if (rawMonsters != null)
                    {
                        for (RawMonsterDto dto : rawMonsters.values())
                        {
                            if (dto == null || dto.name == null || dto.category == null)
                            {
                                continue;
                            }
                            String name = dto.name.trim();
                            if (name.isEmpty())
                            {
                                continue;
                            }
                            for (String cat : dto.category)
                            {
                                if (cat == null)
                                {
                                    continue;
                                }
                                String catKey = cat.trim().toLowerCase(Locale.ROOT);
                                if (!catKey.isEmpty())
                                {
                                    catToNpcs.computeIfAbsent(catKey, k -> new LinkedHashSet<>()).add(name);
                                }
                            }
                        }
                    }
                }
            }
            else
            {
                log.warn("[RoutePathfinder] Resource not found: {}", MONSTERS_RESOURCE);
            }
        }
        catch (IOException | RuntimeException ex)
        {
            log.warn("[RoutePathfinder] Failed to load {}", MONSTERS_RESOURCE, ex);
        }

        try (InputStream is = RouteSlayerCatalog.class.getResourceAsStream(LOCATIONS_RESOURCE))
        {
            if (is != null)
            {
                try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8))
                {
                    Type type = new TypeToken<Map<String, List<RawLocationDto>>>() {}.getType();
                    Map<String, List<RawLocationDto>> rawLocations = gson.fromJson(reader, type);
                    if (rawLocations != null)
                    {
                        for (Map.Entry<String, List<RawLocationDto>> entry : rawLocations.entrySet())
                        {
                            String npcName = entry.getKey();
                            List<RawLocationDto> dtos = entry.getValue();
                            if (npcName == null || dtos == null || dtos.isEmpty())
                            {
                                continue;
                            }
                            String npcKey = npcName.trim().toLowerCase(Locale.ROOT);
                            if (isExcludedNpc(npcKey))
                            {
                                continue;
                            }
                            List<RawLoc> converted = new ArrayList<>();
                            for (RawLocationDto dto : dtos)
                            {
                                RawLoc loc = normalizeRawLocation(dto);
                                if (loc != null)
                                {
                                    converted.add(loc);
                                }
                            }
                            if (!converted.isEmpty())
                            {
                                npcToLocs.put(npcKey, converted);
                            }
                        }
                    }
                }
            }
            else
            {
                log.warn("[RoutePathfinder] Resource not found: {}", LOCATIONS_RESOURCE);
            }
        }
        catch (IOException | RuntimeException ex)
        {
            log.warn("[RoutePathfinder] Failed to load {}", LOCATIONS_RESOURCE, ex);
        }

        return new RouteSlayerCatalog(catToNpcs, npcToLocs, null);
    }

    private static RawLoc normalizeRawLocation(RawLocationDto dto)
    {
        if (dto == null || dto.location_name == null || dto.coords == null || dto.coords.isEmpty())
        {
            return null;
        }
        String cleaned = cleanLocationName(dto.location_name);
        if (cleaned == null)
        {
            return null;
        }

        List<WorldPoint> points = new ArrayList<>(dto.coords.size());
        for (List<Integer> c : dto.coords)
        {
            if (c != null && c.size() == 3 && c.get(0) != null && c.get(1) != null && c.get(2) != null)
            {
                points.add(new WorldPoint(c.get(0), c.get(1), c.get(2)));
            }
        }
        if (points.isEmpty())
        {
            return null;
        }

        WorldPoint center = closestToCentroid(points);
        int x = center.getX();
        int y = center.getY();
        String areaName = cleaned;
        String displayName = cleaned;

        // Fix known aliases & mislabeled regions.
        if ("Revenant Cave".equalsIgnoreCase(areaName))
        {
            areaName = "Revenant Caves";
            displayName = "Revenant Caves";
        }
        else if ("Stronghold Slayer Dungeon".equalsIgnoreCase(areaName))
        {
            areaName = "Stronghold Slayer Cave";
            displayName = "Stronghold Slayer Cave";
        }
        else if ("Corsair Cove Dungeon".equalsIgnoreCase(areaName)
                && x >= 1870 && x <= 1980 && y >= 8950 && y <= 9030)
        {
            areaName = "Myths' Guild Dungeon";
            displayName = "Myths' Guild Dungeon";
        }

        // Fix Slayer Tower basement plane bug: npcs_locations.json exports plane 0 instead of 3.
        if (x >= 3392 && x <= 3455 && y >= 9920 && y <= 9983)
        {
            center = new WorldPoint(x, y, 3);
            areaName = "Slayer Tower";
            displayName = "Slayer Tower (basement)";
        }
        // Remap disconnected-cave interiors (0 entrance edges in shortestpath/*.tsv) to connected entrances.
        else if (x >= 2340 && x <= 2440 && y >= 9400 && y <= 9480)
        {
            center = new WorldPoint(2412, 3061, 0);
            areaName = "Smoke Devil Dungeon";
            displayName = "Smoke Devil Dungeon (entrance)";
        }
        else if (x >= 2240 && x <= 2310 && y >= 9980 && y <= 10060)
        {
            center = new WorldPoint(2278, 3611, 0);
            areaName = "Kraken Cove";
            displayName = "Kraken Cove (entrance)";
        }
        else if (x >= 3600 && x <= 3730 && y >= 9780 && y <= 9880)
        {
            center = new WorldPoint(3657, 3407, 0);
            areaName = "Morytania Spider Cave";
            displayName = "Morytania Spider Cave (entrance)";
        }
        else if (x >= 4000 && x <= 4200 && y >= 4300 && y <= 4450)
        {
            center = new WorldPoint(3245, 9500, 2);
            areaName = "Ancient Guthixian Temple";
            displayName = "Ancient Guthixian Temple (entrance)";
        }
        else if (x >= 1460 && x <= 1550 && y >= 4210 && y <= 4300)
        {
            center = new WorldPoint(2321, 3100, 0);
            areaName = "Poison Waste Dungeon";
            displayName = "Poison Waste Dungeon (entrance)";
        }
        else if (x >= 3140 && x <= 3190 && y >= 9660 && y <= 9730)
        {
            center = new WorldPoint(3151, 3348, 0);
            areaName = "Sourhog Cave";
            displayName = "Sourhog Cave (entrance)";
        }
        else if ((x >= 1560 && x <= 1670 && y >= 9580 && y <= 9670)
                || (x >= 1340 && x <= 1390 && y >= 4490 && y <= 4540))
        {
            center = new WorldPoint(1693, 3232, 0);
            areaName = "Ruins of Tapoyauik";
            displayName = "Ruins of Tapoyauik (entrance)";
        }
        else if (x >= 2430 && x <= 2495 && y >= 4350 && y <= 4420)
        {
            center = new WorldPoint(2453, 4477, 0);
            areaName = "Evil Chicken's Lair";
            displayName = "Evil Chicken's Lair (entrance)";
        }
        else if ((x >= 2620 && x <= 2700 && y >= 9650 && y <= 9680)
                || (x >= 2880 && x <= 2940 && y >= 4430 && y <= 4480))
        {
            center = new WorldPoint(2442, 10146, 0);
            areaName = "Waterbirth Island Dungeon";
            displayName = "Waterbirth Island Dungeon";
        }
        else if (x >= 1730 && x <= 1790 && y >= 5130 && y <= 5250)
        {
            center = new WorldPoint(2989, 3378, 0);
            areaName = "Falador Mole Lair";
            displayName = "Falador Mole Lair (entrance)";
        }
        else if (x >= 3080 && x <= 3140 && y >= 10240 && y <= 10290
                && areaName.toLowerCase(Locale.ROOT).contains("king black dragon"))
        {
            center = new WorldPoint(3067, 10253, 0);
        }
        else if (x >= 3060 && x <= 3140 && y >= 4770 && y <= 4850
                && areaName.toLowerCase(Locale.ROOT).contains("abyssal nexus"))
        {
            center = new WorldPoint(3037, 4763, 0);
        }

        boolean wilderness = isWildernessLocation(center, areaName, displayName);
        return new RawLoc(displayName, areaName, center, wilderness, points.size());
    }

    private static String cleanLocationName(String raw)
    {
        String s = raw.trim();
        int pipe = s.lastIndexOf('|');
        if (pipe >= 0)
        {
            s = s.substring(pipe + 1).trim();
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (EXCLUDED_LOCATION_NAMES.contains(lower))
        {
            return null;
        }
        return s;
    }

    private static boolean isExcludedNpc(String npcKey)
    {
        return EXCLUDED_NPCS.contains(npcKey)
                || npcKey.endsWith("(hard)")
                || npcKey.startsWith("reanimated ");
    }

    private static boolean isWildernessLocation(WorldPoint point, String areaName, String displayName)
    {
        if (point != null && PathfinderConfig.isInWilderness(point))
        {
            return true;
        }
        String combined = (areaName + " " + displayName).toLowerCase(Locale.ROOT);
        for (String kw : WILDERNESS_NAME_KEYWORDS)
        {
            if (combined.contains(kw))
            {
                return true;
            }
        }
        return false;
    }

    private static WorldPoint closestToCentroid(List<WorldPoint> points)
    {
        if (points.size() == 1)
        {
            return points.get(0);
        }
        double sumX = 0.0;
        double sumY = 0.0;
        for (WorldPoint wp : points)
        {
            sumX += wp.getX();
            sumY += wp.getY();
        }
        double avgX = sumX / points.size();
        double avgY = sumY / points.size();
        WorldPoint best = points.get(0);
        double bestDistSq = Double.MAX_VALUE;
        for (WorldPoint wp : points)
        {
            double dx = wp.getX() - avgX;
            double dy = wp.getY() - avgY;
            double dSq = dx * dx + dy * dy;
            if (dSq < bestDistSq)
            {
                bestDistSq = dSq;
                best = wp;
            }
        }
        return best;
    }

    private static String prettifyNpcKey(String npcKey)
    {
        String[] parts = npcKey.split("\\s+");
        StringBuilder sb = new StringBuilder(npcKey.length());
        for (int i = 0; i < parts.length; i++)
        {
            if (i > 0)
            {
                sb.append(' ');
            }
            String p = parts[i];
            if (!p.isEmpty())
            {
                sb.append(Character.toUpperCase(p.charAt(0)));
                if (p.length() > 1)
                {
                    sb.append(p.substring(1));
                }
            }
        }
        return sb.toString();
    }

    private static String normalizeAlphaNum(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static Map<String, List<String>> buildKonarAliases()
    {
        Map<String, List<String>> map = new HashMap<>();
        map.put(normalizeAlphaNum("Mount Karuulm Slayer Dungeon"),
                Collections.singletonList(normalizeAlphaNum("Karuulm Slayer Dungeon")));
        map.put(normalizeAlphaNum("Karuulm Slayer Dungeon"),
                Collections.singletonList(normalizeAlphaNum("Mount Karuulm")));
        map.put(normalizeAlphaNum("Kourend Catacombs"),
                Collections.singletonList(normalizeAlphaNum("Catacombs of Kourend")));
        map.put(normalizeAlphaNum("Catacombs of Kourend"),
                Collections.singletonList(normalizeAlphaNum("Kourend Catacombs")));
        map.put(normalizeAlphaNum("Stronghold Slayer Dungeon"),
                Collections.singletonList(normalizeAlphaNum("Stronghold Slayer Cave")));
        map.put(normalizeAlphaNum("Stronghold Slayer Cave"),
                Collections.singletonList(normalizeAlphaNum("Stronghold Slayer Dungeon")));
        map.put(normalizeAlphaNum("Perilous Moons"),
                Collections.singletonList(normalizeAlphaNum("Neypotzli")));
        map.put(normalizeAlphaNum("Abyss"),
                Arrays.asList(normalizeAlphaNum("Abyssal Area"), normalizeAlphaNum("Abyssal Nexus")));
        map.put(normalizeAlphaNum("Morytania Slayer Tower"),
                Collections.singletonList(normalizeAlphaNum("Slayer Tower")));
        map.put(normalizeAlphaNum("Fremennik Slayer Cave"),
                Collections.singletonList(normalizeAlphaNum("Fremennik Slayer Dungeon")));
        map.put(normalizeAlphaNum("Isle of Souls"),
                Collections.singletonList(normalizeAlphaNum("Isle of Souls Dungeon")));
        map.put(normalizeAlphaNum("Myths' Guild"),
                Collections.singletonList(normalizeAlphaNum("Myths' Guild Dungeon")));
        map.put(normalizeAlphaNum("Asgarnian Ice Caves"),
                Collections.singletonList(normalizeAlphaNum("Asgarnian Ice Dungeon")));
        map.put(normalizeAlphaNum("God Wars"),
                Collections.singletonList(normalizeAlphaNum("God Wars Dungeon")));
        map.put(normalizeAlphaNum("Fossil Island"),
                Arrays.asList(normalizeAlphaNum("Wyvern Cave"), normalizeAlphaNum("Fossil Island")));
        return map;
    }

    private static Map<String, List<SlayerSpawnLocation>> buildCuratedOverrides()
    {
        Map<String, List<SlayerSpawnLocation>> map = new HashMap<>();
        map.put("aquanites", Collections.singletonList(
                new SlayerSpawnLocation("Ynysdail Cavern (entrance)", "Ynysdail Cavern",
                        new WorldPoint(2218, 3477, 0), false, 1)));
        map.put("araxytes", Collections.singletonList(
                new SlayerSpawnLocation("Morytania Spider Cave (entrance)", "Morytania Spider Cave",
                        new WorldPoint(3657, 3407, 0), false, 1)));
        map.put("araxxor", Collections.singletonList(
                new SlayerSpawnLocation("Morytania Spider Cave (Araxxor entrance)", "Morytania Spider Cave",
                        new WorldPoint(3657, 3407, 0), false, 1)));
        map.put("barrows brothers", Collections.singletonList(
                new SlayerSpawnLocation("Barrows", "Barrows",
                        new WorldPoint(3565, 3289, 0), false, 6)));
        map.put("custodian stalkers", Arrays.asList(
                new SlayerSpawnLocation("Custodian Stalker Cavern", "Crypt of Tonali",
                        new WorldPoint(1324, 9768, 0), false, 1),
                new SlayerSpawnLocation("Auburnvale Cave (entrance)", "Auburnvale",
                        new WorldPoint(1324, 3363, 0), false, 1)));
        map.put("dagannoth kings", Collections.singletonList(
                new SlayerSpawnLocation("Waterbirth Island Dungeon", "Waterbirth Island Dungeon",
                        new WorldPoint(2442, 10146, 0), false, 3)));
        map.put("duke sucellus", Collections.singletonList(
                new SlayerSpawnLocation("Ghorrock Prison (Duke Sucellus)", "Ghorrock Prison",
                        new WorldPoint(2912, 10336, 0), false, 1)));
        map.put("frost dragons", Collections.singletonList(
                new SlayerSpawnLocation("Grimstone Dungeon", "Grimstone Dungeon",
                        new WorldPoint(2908, 10466, 0), false, 1)));
        map.put("the grotesque guardians", Collections.singletonList(
                new SlayerSpawnLocation("Slayer Tower Rooftop", "Slayer Tower",
                        new WorldPoint(3428, 3541, 2), false, 1)));
        map.put("gryphons", Arrays.asList(
                new SlayerSpawnLocation("Gryphon Caves - Regular (entrance)", "Gryphon Caves",
                        new WorldPoint(3120, 2489, 0), false, 1),
                new SlayerSpawnLocation("Gryphon Caves - Task-Only (entrance)", "Gryphon Caves",
                        new WorldPoint(3235, 2417, 0), false, 1)));
        map.put("the shellbane gryphon", Collections.singletonList(
                new SlayerSpawnLocation("Shellbane Gryphon Cave (entrance)", "Shellbane Gryphon Cave",
                        new WorldPoint(3176, 2477, 0), false, 1)));
        map.put("tztok-jad", Collections.singletonList(
                new SlayerSpawnLocation("TzHaar Fight Cave", "TzHaar Fight Cave",
                        new WorldPoint(2439, 5172, 0), false, 1)));
        map.put("tzkal-zuk", Collections.singletonList(
                new SlayerSpawnLocation("The Inferno", "The Inferno",
                        new WorldPoint(2496, 5122, 0), false, 1)));
        map.put("the maggot king", Collections.singletonList(
                new SlayerSpawnLocation("Vampyrium (Maggot King)", "Vampyrium",
                        new WorldPoint(2603, 7808, 0), false, 1)));
        map.put("the phantom muspah", Collections.singletonList(
                new SlayerSpawnLocation("Ghorrock Dungeon (Phantom Muspah)", "Ghorrock Dungeon",
                        new WorldPoint(2908, 10317, 0), false, 1)));
        map.put("sourhogs", Collections.singletonList(
                new SlayerSpawnLocation("Sourhog Cave (entrance)", "Sourhog Cave",
                        new WorldPoint(3151, 3348, 0), false, 1)));
        map.put("the leviathan", Collections.singletonList(
                new SlayerSpawnLocation("The Scar (Leviathan)", "The Scar",
                        new WorldPoint(2019, 6434, 0), false, 1)));
        map.put("the whisperer", Collections.singletonList(
                new SlayerSpawnLocation("Lassar Undercity (Whisperer)", "Lassar Undercity",
                        new WorldPoint(2656, 6370, 0), false, 1)));
        map.put("vardorvis", Collections.singletonList(
                new SlayerSpawnLocation("The Stranglewood (Vardorvis)", "The Stranglewood",
                        new WorldPoint(1129, 3418, 0), false, 1)));
        map.put("venators", Collections.singletonList(
                new SlayerSpawnLocation("Apsul Hunting Ground", "Apsul Hunting Ground",
                        new WorldPoint(2582, 7750, 0), false, 1)));
        map.put("warped creatures", Collections.singletonList(
                new SlayerSpawnLocation("Poison Waste Dungeon (entrance)", "Poison Waste Dungeon",
                        new WorldPoint(2321, 3100, 0), false, 1)));
        map.put("zulrah", Collections.singletonList(
                new SlayerSpawnLocation("Zul-Andra (Zulrah)", "Zul-Andra",
                        new WorldPoint(2215, 3057, 0), false, 1)));
        map.put("the abyssal sire", Collections.singletonList(
                new SlayerSpawnLocation("Abyssal Nexus", "Abyssal Nexus",
                        new WorldPoint(3037, 4763, 0), false, 1)));
        map.put("the alchemical hydra", Collections.singletonList(
                new SlayerSpawnLocation("Karuulm Slayer Dungeon (Alchemical Hydra)", "Karuulm Slayer Dungeon",
                        new WorldPoint(1364, 10265, 0), false, 1)));
        map.put("the cave kraken boss", Collections.singletonList(
                new SlayerSpawnLocation("Kraken Cove (entrance)", "Kraken Cove",
                        new WorldPoint(2278, 3611, 0), false, 1)));
        map.put("the thermonuclear smoke devil", Collections.singletonList(
                new SlayerSpawnLocation("Smoke Devil Dungeon (entrance)", "Smoke Devil Dungeon",
                        new WorldPoint(2412, 3061, 0), false, 1)));
        map.put("the king black dragon", Collections.singletonList(
                new SlayerSpawnLocation("King Black Dragon Lair", "King Black Dragon Lair",
                        new WorldPoint(3067, 10253, 0), true, 1)));
        map.put("the kalphite queen", Collections.singletonList(
                new SlayerSpawnLocation("Kalphite Lair", "Kalphite Lair",
                        new WorldPoint(3500, 9510, 2), false, 1)));
        map.put("the giant mole", Collections.singletonList(
                new SlayerSpawnLocation("Falador Mole Lair (entrance)", "Falador Mole Lair",
                        new WorldPoint(2989, 3378, 0), false, 1)));
        return map;
    }

    private static Map<String, List<SlayerSpawnLocation>> buildCuratedSupplements()
    {
        Map<String, List<SlayerSpawnLocation>> map = new HashMap<>();
        map.put("greater demons", Collections.singletonList(
                new SlayerSpawnLocation("Ancient Guthixian Temple (Tormented Demons)", "Ancient Guthixian Temple",
                        new WorldPoint(3245, 9500, 2), false, 1)));
        map.put("blue dragons", Collections.singletonList(
                new SlayerSpawnLocation("Ungael (Vorkath)", "Ungael",
                        new WorldPoint(2269, 4062, 0), false, 1)));
        return map;
    }
}
