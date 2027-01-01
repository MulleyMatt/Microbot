package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.BossEncounterRegistry.EncounterInfo;
import org.junit.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class BossEncounterRegistryTest
{
    private static final Set<String> EMPTY = Collections.emptySet();

    @Test
    public void testDt2AndSoloBossRegions()
    {
        assertRegionMatches(4405, "Vardorvis", false, false, false);
        assertRegionMatches(8291, "The Leviathan", false, false, false);
        assertRegionMatches(12132, "Duke Sucellus", false, false, false);
        assertRegionMatches(10595, "The Whisperer", false, false, false);

        assertRegionMatches(11645, "Maggot King", false, false, false);
        assertRegionMatches(10018, "Mad Angel", false, false, false);
        assertNpcMatches("Mad Angel", "Mad Angel");
        assertRegionMatches(5269, "Doom of Mokhaiotl", true, false, true);
        assertNull(BossEncounterRegistry.matchRegion(5269, false, false, EMPTY));
        EncounterInfo instancedDoom = BossEncounterRegistry.matchRegion(5269, true, false, EMPTY);
        assertNotNull(instancedDoom);
        assertEquals("Doom of Mokhaiotl", instancedDoom.getCanonicalName());
        assertTrue(instancedDoom.isContinuousRun());
        assertTrue(instancedDoom.isAutoStartOnRegionEntry());
        assertRegionMatches(13668, "Doom of Mokhaiotl", true, false, true);
        assertRegionMatches(14180, "Doom of Mokhaiotl", true, false, true);
        assertNpcMatches("Doom of Mokhaiotl", "Doom of Mokhaiotl");
        assertNpcMatches("Doom of Mokhaiotl (Shielded)", "Doom of Mokhaiotl");
        assertNpcMatches("Doom of Mokhaiotl (Burrowed)", "Doom of Mokhaiotl");
        assertRegionMatches(11330, "Phantom Muspah", false, false, false);
        assertRegionMatches(6580, "Spindel", false, false, false);
        assertRegionMatches(9007, "Zulrah", false, false, false);
        assertRegionMatches(9023, "Vorkath", false, false, false);
    }

    @Test
    public void testGwdAndWildernessBosses()
    {
        assertRegionMatches(11602, "Commander Zilyana", false, false, false);
        assertRegionMatches(11347, "General Graardor", false, false, false);
        assertRegionMatches(11346, "Kree'arra", false, false, false);
        assertRegionMatches(11603, "K'ril Tsutsaroth", false, false, false);
        assertRegionMatches(11601, "Nex", false, false, false);

        assertRegionMatches(6580, "Spindel", false, false, false);
        assertRegionMatches(13727, "Venenatis", false, false, false);

        assertNpcMatches("Artio", "Artio");
        assertNpcMatches("Callisto", "Callisto");
        assertNpcMatches("Calvar'ion", "Calvar'ion");
        assertNpcMatches("Calvarion", "Calvar'ion");
        assertNpcMatches("Vet'ion", "Vet'ion");
        assertNpcMatches("Vetion", "Vet'ion");
        assertNpcMatches("Scorpia", "Scorpia");
        assertNpcMatches("Chaos Elemental", "Chaos Elemental");
        assertNpcMatches("Chaos Fanatic", "Chaos Fanatic");
        assertNpcMatches("Crazy archaeologist", "Crazy archaeologist");
    }

    @Test
    public void testRaidsColosseumAndGauntletRegionsAndLobbies()
    {
        // Chambers of Xeric
        assertRegionMatches(12889, "Chambers of Xeric", true, false, false);
        assertNpcMatches("Great Olm", "Chambers of Xeric");

        // Theatre of Blood
        assertRegionMatches(12611, "Theatre of Blood", true, false, false);
        assertNpcMatches("Verzik Vitur", "Theatre of Blood");

        // Tombs of Amascut active room vs lobby vs nexus vs vault
        assertRegionMatches(15698, "Tombs of Amascut", true, false, true);
        assertNull(BossEncounterRegistry.matchRegion(BossEncounterRegistry.TOA_LOBBY_REGION_ID, false, EMPTY));
        assertEquals(13454, BossEncounterRegistry.TOA_LOBBY_REGION_ID);
        assertRegionMatches(BossEncounterRegistry.TOA_NEXUS_REGION_ID, "Tombs of Amascut", true, false, false);
        assertEquals(14160, BossEncounterRegistry.TOA_NEXUS_REGION_ID);
        assertTrue(BossEncounterRegistry.isToaVault(BossEncounterRegistry.TOA_VAULT_REGION_ID));
        assertEquals(14672, BossEncounterRegistry.TOA_VAULT_REGION_ID);
        assertFalse(BossEncounterRegistry.isToaVault(BossEncounterRegistry.TOA_NEXUS_REGION_ID));
        assertNull(BossEncounterRegistry.matchRegion(BossEncounterRegistry.TOA_VAULT_REGION_ID, false, EMPTY));

        // Colosseum arena vs lobby
        assertRegionMatches(BossEncounterRegistry.COLOSSEUM_REGION_ID, "Fortis Colosseum", true, false, true);
        assertEquals(7216, BossEncounterRegistry.COLOSSEUM_REGION_ID);
        assertNull(BossEncounterRegistry.matchRegion(BossEncounterRegistry.COLOSSEUM_LOBBY_REGION_ID, false, EMPTY));
        assertEquals(7316, BossEncounterRegistry.COLOSSEUM_LOBBY_REGION_ID);

        // Gauntlet arena vs lobby
        assertRegionMatches(7512, "The Gauntlet", true, false, true);
        assertRegionMatches(7768, "Corrupted Gauntlet", true, false, true);
        assertNull(BossEncounterRegistry.matchRegion(BossEncounterRegistry.GAUNTLET_LOBBY_REGION_ID, false, EMPTY));
        assertEquals(12127, BossEncounterRegistry.GAUNTLET_LOBBY_REGION_ID);
    }

    @Test
    public void testSkillingBossOptIn()
    {
        int[] skillingRegions = {6462, 12076, 12126};
        String[] skillingNames = {"Wintertodt", "Tempoross", "Zalcano"};

        for (int i = 0; i < skillingRegions.length; i++)
        {
            assertNull(BossEncounterRegistry.matchRegion(skillingRegions[i], false, EMPTY));
            assertNull(BossEncounterRegistry.matchNpcName(skillingNames[i], false, EMPTY, EMPTY));
            assertNull(BossEncounterRegistry.matchBossHudNpc(skillingNames[i], false, EMPTY, EMPTY));

            EncounterInfo byRegion = BossEncounterRegistry.matchRegion(skillingRegions[i], true, EMPTY);
            assertNotNull(byRegion);
            assertEquals(skillingNames[i], byRegion.getCanonicalName());
            assertTrue(byRegion.isSkillingBoss());

            EncounterInfo byNpc = BossEncounterRegistry.matchNpcName(skillingNames[i], true, EMPTY, EMPTY);
            assertNotNull(byNpc);
            assertEquals(skillingNames[i], byNpc.getCanonicalName());
            assertTrue(byNpc.isSkillingBoss());

            EncounterInfo byHud = BossEncounterRegistry.matchBossHudNpc(skillingNames[i], true, EMPTY, EMPTY);
            assertNotNull(byHud);
            assertEquals(skillingNames[i], byHud.getCanonicalName());
            assertTrue(byHud.isSkillingBoss());
        }
    }

    @Test
    public void testDynamicHudRecognitionAndNormalization()
    {
        EncounterInfo futureBoss = BossEncounterRegistry.matchBossHudNpc(
            "<col=ff0000>Void\u00A0Titan</col>", false, EMPTY, EMPTY);
        assertNotNull(futureBoss);
        assertEquals("Void Titan", futureBoss.getCanonicalName());
        assertFalse(futureBoss.isContinuousRun());
        assertFalse(futureBoss.isSkillingBoss());

        assertNull(BossEncounterRegistry.matchBossHudNpc("   ", false, EMPTY, EMPTY));
        assertNull(BossEncounterRegistry.matchBossHudNpc("<col=ffff00></col>", false, EMPTY, EMPTY));
        assertNull(BossEncounterRegistry.matchBossHudNpc(null, false, EMPTY, EMPTY));
    }

    @Test
    public void testCustomIncludeAndExcludePrecedence()
    {
        Set<String> include = BossEncounterRegistry.parseCsvNames("Tormented Demon,  <col=fff>Demonic Gorilla</col> ");
        Set<String> exclude = BossEncounterRegistry.parseCsvNames("Vardorvis, Tormented Demon, Future Boss");

        // Included custom NPC matches when not excluded
        EncounterInfo td = BossEncounterRegistry.matchNpcName("Tormented Demon", false, include, EMPTY);
        assertNotNull(td);
        assertEquals("Tormented Demon", td.getCanonicalName());

        EncounterInfo gorilla = BossEncounterRegistry.matchNpcName("Demonic Gorilla", false, include, exclude);
        assertNotNull(gorilla);
        assertEquals("Demonic Gorilla", gorilla.getCanonicalName());

        // Exclude overrides custom include
        assertNull(BossEncounterRegistry.matchNpcName("Tormented Demon", false, include, exclude));

        // Exclude overrides built-in region and NPC matches
        assertNull(BossEncounterRegistry.matchRegion(4405, false, exclude));
        assertNull(BossEncounterRegistry.matchNpcName("Vardorvis", false, include, exclude));

        // Exclude overrides dynamic HUD match
        assertNull(BossEncounterRegistry.matchBossHudNpc("Future Boss", false, include, exclude));
        assertNull(BossEncounterRegistry.matchBossHudNpc("Tormented Demon", false, include, exclude));

        // Alias excluded by canonical name
        Set<String> excludeLeviathan = BossEncounterRegistry.parseCsvNames("The Leviathan");
        assertNull(BossEncounterRegistry.matchNpcName("Leviathan", false, EMPTY, excludeLeviathan));
    }

    private static void assertRegionMatches(
        int regionId,
        String expectedName,
        boolean continuous,
        boolean skilling,
        boolean autoStart)
    {
        EncounterInfo info = BossEncounterRegistry.matchRegion(regionId, false, EMPTY);
        assertNotNull("Expected region " + regionId + " to match " + expectedName, info);
        assertEquals(expectedName, info.getCanonicalName());
        assertEquals(continuous, info.isContinuousRun());
        assertEquals(skilling, info.isSkillingBoss());
        assertEquals(autoStart, info.isAutoStartOnRegionEntry());
    }

    private static void assertNpcMatches(String npcName, String expectedCanonical)
    {
        EncounterInfo info = BossEncounterRegistry.matchNpcName(npcName, false, EMPTY, EMPTY);
        assertNotNull("Expected NPC " + npcName + " to match " + expectedCanonical, info);
        assertEquals(expectedCanonical, info.getCanonicalName());
    }
}
