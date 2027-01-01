package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Value;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Immutable catalog of OSRS bosses, raids, and wave encounters mapped by template region ID
 * and normalized NPC name. Pure Java with no RuneLite Client dependency.
 */
public final class BossEncounterRegistry
{
    public static final int TOA_VAULT_REGION_ID = 14672;
    public static final int TOA_LOBBY_REGION_ID = 13454;
    public static final int TOA_NEXUS_REGION_ID = 14160;
    public static final int DOOM_SHARED_LOBBY_REGION_ID = 5269;
    public static final int COLOSSEUM_REGION_ID = 7216;
    public static final int COLOSSEUM_LOBBY_REGION_ID = 7316;
    public static final int GAUNTLET_LOBBY_REGION_ID = 12127;

    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    @Value
    public static class EncounterInfo
    {
        String canonicalName;
        boolean continuousRun;
        boolean skillingBoss;
        boolean autoStartOnRegionEntry;
    }

    private static final Map<Integer, EncounterInfo> REGION_MAP;
    private static final Map<String, EncounterInfo> NPC_NAME_MAP;

    static
    {
        Map<Integer, EncounterInfo> regions = new HashMap<>();
        Map<String, EncounterInfo> npcs = new HashMap<>();

        // --- Continuous Raids & Wave Encounters ---
        EncounterInfo cox = new EncounterInfo("Chambers of Xeric", true, false, false);
        putRegions(regions, cox,
            12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145,
            13393, 13394, 13395, 13396, 13397, 13401);

        EncounterInfo tob = new EncounterInfo("Theatre of Blood", true, false, false);
        putRegions(regions, tob,
            12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379);

        EncounterInfo toaActive = new EncounterInfo("Tombs of Amascut", true, false, true);
        putRegions(regions, toaActive,
            15698, 15700, 14162, 14164, 15186, 15188, 14674, 14676, 15184, 15696);

        // Nexus keeps an already-started ToA run alive and arms pre-roll without auto-starting when AFK.
        EncounterInfo toaNexus = new EncounterInfo("Tombs of Amascut", true, false, false);
        putRegions(regions, toaNexus, TOA_NEXUS_REGION_ID);

        EncounterInfo fracturedArchive = new EncounterInfo("The Fractured Archive", true, false, true);
        putRegions(regions, fracturedArchive,
            16214, 16726, 16215, 16727, 16216, 16728, 16472, 16474);

        EncounterInfo colosseum = new EncounterInfo("Fortis Colosseum", true, false, true);
        putRegions(regions, colosseum, COLOSSEUM_REGION_ID);

        EncounterInfo doom = new EncounterInfo("Doom of Mokhaiotl", true, false, true);
        putRegions(regions, doom, 5269, 13668, 14180);

        EncounterInfo inferno = new EncounterInfo("The Inferno", true, false, true);
        putRegions(regions, inferno, 9043);

        EncounterInfo fightCaves = new EncounterInfo("TzHaar Fight Caves", true, false, true);
        putRegions(regions, fightCaves, 9551);

        EncounterInfo gauntlet = new EncounterInfo("The Gauntlet", true, false, true);
        putRegions(regions, gauntlet, 7512);

        EncounterInfo corruptedGauntlet = new EncounterInfo("Corrupted Gauntlet", true, false, true);
        putRegions(regions, corruptedGauntlet, 7768);

        // --- Single-Kill Boss Arenas (arm pre-roll buffer + fallback name) ---
        EncounterInfo vardorvis = boss("Vardorvis");
        putRegions(regions, vardorvis, 4405);
        putNpcs(npcs, vardorvis, "Vardorvis");

        EncounterInfo leviathan = boss("The Leviathan");
        putRegions(regions, leviathan, 8291);
        putNpcs(npcs, leviathan, "The Leviathan", "Leviathan");

        EncounterInfo duke = boss("Duke Sucellus");
        putRegions(regions, duke, 12132);
        putNpcs(npcs, duke, "Duke Sucellus");

        EncounterInfo whisperer = boss("The Whisperer");
        putRegions(regions, whisperer, 10595);
        putNpcs(npcs, whisperer, "The Whisperer", "Whisperer");

        EncounterInfo muspah = boss("Phantom Muspah");
        putRegions(regions, muspah, 11330);
        putNpcs(npcs, muspah, "Phantom Muspah");

        EncounterInfo spindel = boss("Spindel");
        putRegions(regions, spindel, 6580);
        putNpcs(npcs, spindel, "Spindel");

        EncounterInfo venenatis = boss("Venenatis");
        putRegions(regions, venenatis, 13727);
        putNpcs(npcs, venenatis, "Venenatis");

        EncounterInfo maggotKing = boss("Maggot King");
        putRegions(regions, maggotKing, 11645);
        putNpcs(npcs, maggotKing, "Maggot King");

        EncounterInfo madAngel = boss("Mad Angel");
        putRegions(regions, madAngel, 10018);
        putNpcs(npcs, madAngel, "Mad Angel");

        EncounterInfo zulrah = boss("Zulrah");
        putRegions(regions, zulrah, 9007);
        putNpcs(npcs, zulrah, "Zulrah");

        EncounterInfo vorkath = boss("Vorkath");
        putRegions(regions, vorkath, 9023);
        putNpcs(npcs, vorkath, "Vorkath");

        EncounterInfo abyssalSire = boss("Abyssal Sire");
        putRegions(regions, abyssalSire, 11851, 11850, 12363, 12362);
        putNpcs(npcs, abyssalSire, "Abyssal Sire");

        EncounterInfo araxxor = boss("Araxxor");
        putRegions(regions, araxxor, 14489);
        putNpcs(npcs, araxxor, "Araxxor");

        EncounterInfo cerberus = boss("Cerberus");
        putRegions(regions, cerberus, 4883, 5140, 5395);
        putNpcs(npcs, cerberus, "Cerberus");

        EncounterInfo zilyana = boss("Commander Zilyana");
        putRegions(regions, zilyana, 11602);
        putNpcs(npcs, zilyana, "Commander Zilyana");

        EncounterInfo corp = boss("Corporeal Beast");
        putRegions(regions, corp, 11842, 11844);
        putNpcs(npcs, corp, "Corporeal Beast");

        EncounterInfo dks = boss("Dagannoth Kings");
        putRegions(regions, dks, 11588, 11589);
        putNpcs(npcs, boss("Dagannoth Prime"), "Dagannoth Prime");
        putNpcs(npcs, boss("Dagannoth Rex"), "Dagannoth Rex");
        putNpcs(npcs, boss("Dagannoth Supreme"), "Dagannoth Supreme");

        EncounterInfo graardor = boss("General Graardor");
        putRegions(regions, graardor, 11347);
        putNpcs(npcs, graardor, "General Graardor");

        EncounterInfo giantMole = boss("Giant Mole");
        putRegions(regions, giantMole, 6993, 6992);
        putNpcs(npcs, giantMole, "Giant Mole");

        EncounterInfo grotesqueGuardians = boss("Grotesque Guardians");
        putRegions(regions, grotesqueGuardians, 6727);
        putNpcs(npcs, grotesqueGuardians, "Dusk", "Dawn");

        EncounterInfo hespori = boss("Hespori");
        putRegions(regions, hespori, 5021);
        putNpcs(npcs, hespori, "Hespori");

        EncounterInfo hydra = boss("Alchemical Hydra");
        putRegions(regions, hydra, 5536);
        putNpcs(npcs, hydra, "Alchemical Hydra");

        EncounterInfo kq = boss("Kalphite Queen");
        putRegions(regions, kq, 13972);
        putNpcs(npcs, kq, "Kalphite Queen");

        EncounterInfo kraken = boss("Kraken");
        putRegions(regions, kraken, 9116);
        putNpcs(npcs, kraken, "Kraken");

        EncounterInfo kreearra = boss("Kree'arra");
        putRegions(regions, kreearra, 11346);
        putNpcs(npcs, kreearra, "Kree'arra");

        EncounterInfo kril = boss("K'ril Tsutsaroth");
        putRegions(regions, kril, 11603);
        putNpcs(npcs, kril, "K'ril Tsutsaroth");

        EncounterInfo nex = boss("Nex");
        putRegions(regions, nex, 11601);
        putNpcs(npcs, nex, "Nex");

        EncounterInfo nightmare = boss("The Nightmare");
        putRegions(regions, nightmare, 15515);
        putNpcs(npcs, nightmare, "The Nightmare");
        putNpcs(npcs, boss("Phosani's Nightmare"), "Phosani's Nightmare");

        EncounterInfo sarachnis = boss("Sarachnis");
        putRegions(regions, sarachnis, 7322);
        putNpcs(npcs, sarachnis, "Sarachnis");

        EncounterInfo skotizo = boss("Skotizo");
        putRegions(regions, skotizo, 9048);
        putNpcs(npcs, skotizo, "Skotizo");

        EncounterInfo smokeDevil = boss("Thermonuclear smoke devil");
        putRegions(regions, smokeDevil, 9363, 9619);
        putNpcs(npcs, smokeDevil, "Thermonuclear smoke devil");

        EncounterInfo royalTitans = boss("The Royal Titans");
        putRegions(regions, royalTitans, 11669);
        putNpcs(npcs, royalTitans, "Branda the Fire Queen", "Eldric the Ice King");

        EncounterInfo yama = boss("Yama");
        putRegions(regions, yama, 6045);
        putNpcs(npcs, yama, "Yama");

        EncounterInfo barrows = boss("Barrows");
        putRegions(regions, barrows, 14231);
        putNpcs(npcs, barrows,
            "Ahrim the Blighted", "Dharok the Wretched", "Guthan the Infested",
            "Karil the Tainted", "Torag the Corrupted", "Verac the Defiled");

        // --- Bosses without unique single-boss regions (detected by NPC name / HUD) ---
        putNpcs(npcs, boss("Artio"), "Artio");
        putNpcs(npcs, boss("Callisto"), "Callisto");
        putNpcs(npcs, boss("Calvar'ion"), "Calvar'ion", "Calvarion");
        putNpcs(npcs, boss("Vet'ion"), "Vet'ion", "Vetion");
        putNpcs(npcs, boss("Scorpia"), "Scorpia");
        putNpcs(npcs, boss("Chaos Elemental"), "Chaos Elemental");
        putNpcs(npcs, boss("Chaos Fanatic"), "Chaos Fanatic");
        putNpcs(npcs, boss("Crazy archaeologist"), "Crazy archaeologist");
        putNpcs(npcs, boss("Deranged archaeologist"), "Deranged archaeologist");
        putNpcs(npcs, boss("King Black Dragon"), "King Black Dragon");
        putNpcs(npcs, boss("Obor"), "Obor");
        putNpcs(npcs, boss("Bryophyta"), "Bryophyta");
        putNpcs(npcs, boss("The Mimic"), "The Mimic");
        putNpcs(npcs, boss("Scurrius"), "Scurrius");
        putNpcs(npcs, boss("Amoxliatl"), "Amoxliatl");
        putNpcs(npcs, boss("The Hueycoatl"), "The Hueycoatl", "Hueycoatl");
        putNpcs(npcs, boss("Shellbane Gryphon"), "Shellbane Gryphon");
        putNpcs(npcs, boss("Brutus"), "Brutus");
        putNpcs(npcs, boss("Mad Angel"), "Mad Angel");
        putNpcs(npcs, boss("Moons of Peril"), "Blood Moon", "Blue Moon", "Eclipse Moon");

        // --- Raid & Wave Boss NPC Names ---
        putNpcs(npcs, doom, "Doom of Mokhaiotl", "Doom of Mokhaiotl (Shielded)", "Doom of Mokhaiotl (Burrowed)");
        putNpcs(npcs, colosseum, "Sol Heredit");
        putNpcs(npcs, gauntlet, "Crystalline Hunllef");
        putNpcs(npcs, corruptedGauntlet, "Corrupted Hunllef");
        putNpcs(npcs, fightCaves, "TzTok-Jad");
        putNpcs(npcs, inferno, "TzKal-Zuk");

        putNpcs(npcs, cox,
            "Great Olm", "Great Olm (Left claw)", "Great Olm (Right claw)",
            "Tekton", "Tekton (enraged)", "Vespula", "Abyssal portal",
            "Vanguard", "Muttadile", "Vasa Nistirio", "Guardian",
            "Ice demon", "Skeletal Mystic", "Lizardman shaman");

        putNpcs(npcs, tob,
            "The Maiden of Sugadinti", "Pestilent Bloat", "Nylocas Vasilias",
            "Sotetseg", "Xarpus", "Verzik Vitur");

        putNpcs(npcs, toaActive,
            "Zebak", "Kephri", "Ba-Ba", "Akkha",
            "Elidinis' Warden", "Tumeken's Warden", "Obelisk");

        // --- Skilling Bosses (opt-in) ---
        EncounterInfo wintertodt = new EncounterInfo("Wintertodt", false, true, false);
        putRegions(regions, wintertodt, 6462);
        putNpcs(npcs, wintertodt, "Wintertodt");

        EncounterInfo tempoross = new EncounterInfo("Tempoross", false, true, false);
        putRegions(regions, tempoross, 12076);
        putNpcs(npcs, tempoross, "Tempoross");

        EncounterInfo zalcano = new EncounterInfo("Zalcano", false, true, false);
        putRegions(regions, zalcano, 12126);
        putNpcs(npcs, zalcano, "Zalcano");

        REGION_MAP = Collections.unmodifiableMap(regions);
        NPC_NAME_MAP = Collections.unmodifiableMap(npcs);
    }

    private BossEncounterRegistry()
    {
    }

    private static EncounterInfo boss(String name)
    {
        return new EncounterInfo(name, false, false, false);
    }

    private static void putRegions(Map<Integer, EncounterInfo> map, EncounterInfo info, int... regionIds)
    {
        for (int regionId : regionIds)
        {
            map.put(regionId, info);
        }
    }

    private static void putNpcs(Map<String, EncounterInfo> map, EncounterInfo info, String... names)
    {
        for (String name : names)
        {
            map.put(normalize(name), info);
        }
    }

    public static String normalize(String raw)
    {
        if (raw == null)
        {
            return "";
        }
        String cleaned = HTML_TAG_PATTERN.matcher(raw).replaceAll("");
        cleaned = cleaned.replace('\u00A0', ' ');
        cleaned = WHITESPACE_PATTERN.matcher(cleaned).replaceAll(" ").trim();
        return cleaned.toLowerCase(Locale.ROOT);
    }

    public static String cleanDisplayName(String raw)
    {
        if (raw == null)
        {
            return "Boss";
        }
        String cleaned = HTML_TAG_PATTERN.matcher(raw).replaceAll("");
        cleaned = cleaned.replace('\u00A0', ' ');
        cleaned = WHITESPACE_PATTERN.matcher(cleaned).replaceAll(" ").trim();
        return cleaned.isEmpty() ? "Boss" : cleaned;
    }

    public static Set<String> parseCsvNames(String csv)
    {
        if (csv == null || csv.trim().isEmpty())
        {
            return Collections.emptySet();
        }
        Set<String> result = new HashSet<>();
        for (String part : csv.split(","))
        {
            String norm = normalize(part);
            if (!norm.isEmpty())
            {
                result.add(norm);
            }
        }
        return Collections.unmodifiableSet(result);
    }

    public static EncounterInfo matchRegion(
        int regionId,
        boolean isInstance,
        boolean includeSkillingBosses,
        Set<String> excludedNormalized)
    {
        if (regionId == DOOM_SHARED_LOBBY_REGION_ID && !isInstance)
        {
            return null;
        }
        return matchRegion(regionId, includeSkillingBosses, excludedNormalized);
    }

    public static EncounterInfo matchRegion(
        int regionId,
        boolean includeSkillingBosses,
        Set<String> excludedNormalized)
    {
        EncounterInfo info = REGION_MAP.get(regionId);
        if (info == null)
        {
            return null;
        }
        if (info.isSkillingBoss() && !includeSkillingBosses)
        {
            return null;
        }
        if (isExcluded(info.getCanonicalName(), excludedNormalized))
        {
            return null;
        }
        return info;
    }

    public static EncounterInfo matchNpcName(
        String rawNpcName,
        boolean includeSkillingBosses,
        Set<String> includedNormalized,
        Set<String> excludedNormalized)
    {
        String norm = normalize(rawNpcName);
        if (norm.isEmpty())
        {
            return null;
        }
        if (excludedNormalized != null && excludedNormalized.contains(norm))
        {
            return null;
        }
        EncounterInfo builtIn = NPC_NAME_MAP.get(norm);
        if (builtIn != null)
        {
            if (builtIn.isSkillingBoss() && !includeSkillingBosses)
            {
                return null;
            }
            if (isExcluded(builtIn.getCanonicalName(), excludedNormalized))
            {
                return null;
            }
            return builtIn;
        }
        if (includedNormalized != null && includedNormalized.contains(norm))
        {
            String display = cleanDisplayName(rawNpcName);
            if (isExcluded(display, excludedNormalized))
            {
                return null;
            }
            return new EncounterInfo(display, false, false, false);
        }
        return null;
    }

    /**
     * Fallback recognition using OSRS's native boss HP bar HUD NPC name so future bosses
     * automatically record even before being added to {@link #NPC_NAME_MAP}.
     */
    public static EncounterInfo matchBossHudNpc(
        String rawHudNpcName,
        boolean includeSkillingBosses,
        Set<String> includedNormalized,
        Set<String> excludedNormalized)
    {
        String norm = normalize(rawHudNpcName);
        if (norm.isEmpty())
        {
            return null;
        }
        if (excludedNormalized != null && excludedNormalized.contains(norm))
        {
            return null;
        }
        EncounterInfo known = matchNpcName(rawHudNpcName, includeSkillingBosses, includedNormalized, excludedNormalized);
        if (known != null)
        {
            return known;
        }
        // Known skilling bosses must remain gated by includeSkillingBosses even if HP bar HUD is active.
        EncounterInfo builtIn = NPC_NAME_MAP.get(norm);
        if (builtIn != null && builtIn.isSkillingBoss() && !includeSkillingBosses)
        {
            return null;
        }
        String display = cleanDisplayName(rawHudNpcName);
        if (isExcluded(display, excludedNormalized))
        {
            return null;
        }
        return new EncounterInfo(display, false, false, false);
    }

    private static boolean isExcluded(String canonicalName, Set<String> excludedNormalized)
    {
        if (excludedNormalized == null || excludedNormalized.isEmpty())
        {
            return false;
        }
        return excludedNormalized.contains(normalize(canonicalName));
    }

    public static boolean isToaVault(int regionId)
    {
        return regionId == TOA_VAULT_REGION_ID;
    }
}
