package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Builder;
import lombok.Getter;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.microbot.shortestpath.ShortestPathPlugin;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportItemRequirement;
import net.runelite.client.plugins.microbot.shortestpath.TransportType;
import net.runelite.client.plugins.microbot.shortestpath.TransportVarbit;
import net.runelite.client.plugins.microbot.util.poh.PohTransport;
import net.runelite.client.plugins.microbot.util.poh.data.HouseLocation;
import net.runelite.client.plugins.microbot.util.poh.data.JewelleryBoxType;
import net.runelite.client.plugins.microbot.util.poh.data.MountedDigsite;
import net.runelite.client.plugins.microbot.util.poh.data.MountedGlory;
import net.runelite.client.plugins.microbot.util.poh.data.MountedMythical;
import net.runelite.client.plugins.microbot.util.poh.data.MountedXerics;
import net.runelite.client.plugins.microbot.util.poh.data.NexusPortal;
import net.runelite.client.plugins.microbot.util.poh.data.PohPortal;
import net.runelite.client.plugins.microbot.util.poh.data.PohTeleport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.runelite.client.plugins.microbot.shortestpath.TransportType.FAIRY_RING;
import static net.runelite.client.plugins.microbot.shortestpath.TransportType.SPIRIT_TREE;

/**
 * Pure snapshot and builder for Player-Owned House transports based on the user's saved
 * PoH Web Config (stored under {@link ShortestPathPlugin#CONFIG_GROUP}).
 */
public final class RoutePohCatalog
{
    public static final WorldPoint SYNTHETIC_POH_HUB = new WorldPoint(1900, 5700, 0);

    static final String KEY_PORTAL_ROOM = "Portal Room";
    static final String KEY_NEXUS_TELEPORT = "Nexus Teleport";
    static final String KEY_JEWELLERY_BOX = "jewelleryBox";
    static final String KEY_MOUNTED_GLORY = "mountedGlory";
    static final String KEY_MOUNTED_DIGSITE = "mountedDigsite";
    static final String KEY_MOUNTED_XERICS = "mountedXerics";
    static final String KEY_MOUNTED_MYTHS = "mountedMyths";
    static final String KEY_FAIRY_RING = "fairyRing";
    static final String KEY_SPIRIT_TREE = "spiritTree";
    static final String KEY_EXIT_PORTAL_TILE = "pohExitPortalTile";

    private RoutePohCatalog()
    {
    }

    @Getter
    @Builder
    public static final class PohConfigSnapshot
    {
        private final WorldPoint exitPortalTile;
        @Builder.Default
        private final List<PohPortal> portals = Collections.emptyList();
        @Builder.Default
        private final List<NexusPortal> nexusPortals = Collections.emptyList();
        @Builder.Default
        private final JewelleryBoxType jewelleryBox = JewelleryBoxType.NONE;
        private final boolean mountedGlory;
        private final boolean mountedDigsite;
        private final boolean mountedXerics;
        private final boolean mountedMyths;
        private final boolean fairyRing;
        private final boolean spiritTree;

        public static PohConfigSnapshot empty()
        {
            return PohConfigSnapshot.builder().build();
        }

        public boolean hasAnyFeature()
        {
            return !portals.isEmpty()
                    || !nexusPortals.isEmpty()
                    || (jewelleryBox != null && jewelleryBox != JewelleryBoxType.NONE)
                    || mountedGlory
                    || mountedDigsite
                    || mountedXerics
                    || mountedMyths
                    || fairyRing
                    || spiritTree;
        }

        public boolean hasExitPortal()
        {
            return exitPortalTile != null;
        }

        public WorldPoint effectiveHub()
        {
            return exitPortalTile != null ? exitPortalTile : SYNTHETIC_POH_HUB;
        }
    }

    public static PohConfigSnapshot readFromConfig(ConfigManager configManager)
    {
        if (configManager == null)
        {
            return PohConfigSnapshot.empty();
        }
        String group = ShortestPathPlugin.CONFIG_GROUP;
        WorldPoint exitTile = parseWorldPoint(configManager.getConfiguration(group, KEY_EXIT_PORTAL_TILE));
        List<PohPortal> portals = parseEnumList(configManager.getConfiguration(group, KEY_PORTAL_ROOM), PohPortal.class);
        List<NexusPortal> nexus = parseEnumList(configManager.getConfiguration(group, KEY_NEXUS_TELEPORT), NexusPortal.class);
        JewelleryBoxType box = JewelleryBoxType.NONE;
        try
        {
            JewelleryBoxType loaded = configManager.getConfiguration(group, KEY_JEWELLERY_BOX, JewelleryBoxType.class);
            if (loaded != null)
            {
                box = loaded;
            }
        }
        catch (RuntimeException ignored)
        {
            box = JewelleryBoxType.NONE;
        }

        return PohConfigSnapshot.builder()
                .exitPortalTile(exitTile)
                .portals(portals)
                .nexusPortals(nexus)
                .jewelleryBox(box)
                .mountedGlory(readBool(configManager, group, KEY_MOUNTED_GLORY))
                .mountedDigsite(readBool(configManager, group, KEY_MOUNTED_DIGSITE))
                .mountedXerics(readBool(configManager, group, KEY_MOUNTED_XERICS))
                .mountedMyths(readBool(configManager, group, KEY_MOUNTED_MYTHS))
                .fairyRing(readBool(configManager, group, KEY_FAIRY_RING))
                .spiritTree(readBool(configManager, group, KEY_SPIRIT_TREE))
                .build();
    }

    public static Map<WorldPoint, Set<Transport>> buildPohTransports(
            PohConfigSnapshot poh,
            Map<WorldPoint, Set<Transport>> baseTransports,
            int houseLocationVarbit,
            boolean usePortalNexus,
            boolean inPoh)
    {
        Map<WorldPoint, Set<Transport>> out = new HashMap<>();
        if (poh == null || !poh.hasAnyFeature())
        {
            return out;
        }

        WorldPoint hub = poh.effectiveHub();
        Set<PohTeleport> outgoingTeleports = new LinkedHashSet<>();
        if (poh.getPortals() != null)
        {
            outgoingTeleports.addAll(poh.getPortals());
        }
        if (usePortalNexus && poh.getNexusPortals() != null)
        {
            outgoingTeleports.addAll(poh.getNexusPortals());
        }
        if (poh.getJewelleryBox() != null && poh.getJewelleryBox() != JewelleryBoxType.NONE)
        {
            outgoingTeleports.addAll(poh.getJewelleryBox().getAvailableTeleports());
        }
        if (poh.isMountedGlory())
        {
            outgoingTeleports.addAll(Arrays.asList(MountedGlory.values()));
        }
        if (poh.isMountedDigsite())
        {
            outgoingTeleports.addAll(Arrays.asList(MountedDigsite.values()));
        }
        if (poh.isMountedXerics())
        {
            outgoingTeleports.addAll(Arrays.asList(MountedXerics.values()));
        }
        if (poh.isMountedMyths())
        {
            outgoingTeleports.addAll(Arrays.asList(MountedMythical.values()));
        }

        Set<Transport> hubSet = out.computeIfAbsent(hub, k -> new HashSet<>());
        for (PohTeleport tp : outgoingTeleports)
        {
            if (tp != null && tp.getDestination() != null)
            {
                hubSet.add(new PohTransport(hub, tp));
            }
        }

        if (poh.isFairyRing())
        {
            addNetworkConnections(out, hub, baseTransports, FAIRY_RING, "DIQ", 5);
        }
        if (poh.isSpiritTree())
        {
            addNetworkConnections(out, hub, baseTransports, SPIRIT_TREE, "C: Your house", 5);
        }

        if (!inPoh)
        {
            Set<Transport> incoming = out.computeIfAbsent(null, k -> new HashSet<>());

            Transport teleToHouseSpell = new Transport(
                    hub, "Teleport to House", TransportType.TELEPORTATION_SPELL,
                    true, 19, Map.of(Skill.MAGIC, 40));
            teleToHouseSpell.getVarbits().add(new TransportVarbit(
                    VarbitID.SPELLBOOK, 0, TransportVarbit.Operator.EQUAL));
            teleToHouseSpell.getItemRequirements().addAll(
                    TransportItemRequirement.parseRequirements("AIR_RUNE=1&&EARTH_RUNE=1&&LAW_RUNE=1"));
            teleToHouseSpell.getItemIdRequirements().addAll(buildCompatItemIds(teleToHouseSpell.getItemRequirements()));
            incoming.add(teleToHouseSpell);

            Set<Set<Integer>> tabIds = Set.of(Set.of(ItemID.POH_TABLET_TELEPORTTOHOUSE));
            Transport teleToHouseTab = new Transport(
                    hub, "Teleport to House tablet: Inside", TransportType.TELEPORTATION_ITEM,
                    true, 19, tabIds);
            setConsumable(teleToHouseTab, true);
            incoming.add(teleToHouseTab);

            Transport conCape = new Transport(
                    hub, "Construction cape: Tele to POH", TransportType.TELEPORTATION_ITEM,
                    true, 19, Set.of(Set.of(ItemID.SKILLCAPE_CONSTRUCTION, ItemID.SKILLCAPE_CONSTRUCTION_TRIMMED)));
            incoming.add(conCape);

            Transport maxCape = new Transport(
                    hub, "Max cape: Tele to POH", TransportType.TELEPORTATION_ITEM,
                    true, 20, Set.of(Set.of(13280, 13342)));
            incoming.add(maxCape);

            for (HouseLocation loc : HouseLocation.values())
            {
                if (loc.getVarbitValue() == houseLocationVarbit && loc.getPortalLocation() != null)
                {
                    WorldPoint outside = loc.getPortalLocation();
                    out.computeIfAbsent(outside, k -> new HashSet<>())
                            .add(new Transport(outside, hub, loc.name() + " -> PoH",
                                    TransportType.TELEPORTATION_PORTAL, true, "Home", "Portal", loc.getPortalId(), 4));
                    break;
                }
            }
        }

        if (hubSet.isEmpty())
        {
            out.remove(hub);
        }
        return out;
    }

    /**
     * Connects the POH Fairy Ring or Spirit Tree hub to EVERY unique destination of that network
     * across {@code baseTransports} (avoiding {@code PohPanel}'s {@code findFirst()} bug).
     */
    private static void addNetworkConnections(
            Map<WorldPoint, Set<Transport>> out,
            WorldPoint hub,
            Map<WorldPoint, Set<Transport>> baseTransports,
            TransportType type,
            String displayToPoh,
            int duration)
    {
        if (baseTransports == null || baseTransports.isEmpty())
        {
            return;
        }
        Transport pohTemplate = new Transport(hub, hub, displayToPoh, type, true, duration);
        Set<WorldPoint> addedDestinations = new HashSet<>();
        Set<WorldPoint> addedOrigins = new HashSet<>();

        for (Map.Entry<WorldPoint, Set<Transport>> entry : baseTransports.entrySet())
        {
            WorldPoint origin = entry.getKey();
            if (origin == null)
            {
                continue;
            }
            for (Transport t : entry.getValue())
            {
                if (t == null || t.getType() != type || t.getDestination() == null)
                {
                    continue;
                }
                if (addedDestinations.add(t.getDestination()))
                {
                    out.computeIfAbsent(hub, k -> new HashSet<>())
                            .add(new Transport(pohTemplate, t));
                }
                if (addedOrigins.add(origin))
                {
                    out.computeIfAbsent(origin, k -> new HashSet<>())
                            .add(new Transport(t, pohTemplate));
                }
            }
        }
    }

    private static Set<Set<Integer>> buildCompatItemIds(List<TransportItemRequirement> requirements)
    {
        Set<Set<Integer>> out = new LinkedHashSet<>();
        for (TransportItemRequirement req : requirements)
        {
            out.add(Collections.unmodifiableSet(new LinkedHashSet<>(req.getAllItemIds())));
        }
        return out;
    }

    private static void setConsumable(Transport transport, boolean consumable)
    {
        try
        {
            java.lang.reflect.Field field = Transport.class.getDeclaredField("isConsumable");
            field.setAccessible(true);
            field.setBoolean(transport, consumable);
        }
        catch (ReflectiveOperationException ignored)
        {
            // Keep default non-consumable if field layout ever changes.
        }
    }

    private static boolean readBool(ConfigManager configManager, String group, String key)
    {
        try
        {
            return Boolean.TRUE.equals(configManager.getConfiguration(group, key, Boolean.class));
        }
        catch (RuntimeException ignored)
        {
            return false;
        }
    }

    static WorldPoint parseWorldPoint(String raw)
    {
        if (raw == null || raw.trim().isEmpty())
        {
            return null;
        }
        String[] parts = raw.split(",");
        if (parts.length != 3)
        {
            return null;
        }
        try
        {
            return new WorldPoint(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()));
        }
        catch (NumberFormatException ignored)
        {
            return null;
        }
    }

    static <T extends Enum<T>> List<T> parseEnumList(String raw, Class<T> enumClass)
    {
        if (raw == null || raw.trim().isEmpty())
        {
            return Collections.emptyList();
        }
        List<T> result = new ArrayList<>();
        for (String token : raw.split(","))
        {
            String trimmed = token.trim();
            if (trimmed.isEmpty())
            {
                continue;
            }
            try
            {
                result.add(Enum.valueOf(enumClass, trimmed));
            }
            catch (IllegalArgumentException ignored)
            {
                // Ignore stale enum entries saved from older versions.
            }
        }
        return result;
    }
}
