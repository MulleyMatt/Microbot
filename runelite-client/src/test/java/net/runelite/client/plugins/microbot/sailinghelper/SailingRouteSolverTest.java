package net.runelite.client.plugins.microbot.sailinghelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SailingRouteSolverTest
{
    private SailingSnapshot.SailingSnapshotBuilder baseBuilder()
    {
        return SailingSnapshot.builder()
                .sailingLevel(1)
                .boostedSailingLevel(1)
                .constructionLevel(1)
                .hasRaft(true);
    }

    @Test
    public void testPhase1And2Transitions()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};

        assertEquals(SailingRouteStep.QUEST_PANDEMONIUM,
                SailingRouteSolver.resolveStep(baseBuilder().build(), cfg));

        assertEquals(SailingRouteStep.COURIER_SARIM_PANDEMONIUM,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(5).pandemoniumDone(true).build(), cfg));

        assertEquals(SailingRouteStep.QUEST_PRYING_TIMES,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(12).pandemoniumDone(true).build(), cfg));

        assertEquals(SailingRouteStep.COURIER_UNTIL_SKIFF,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(14).pandemoniumDone(true).pryingTimesDone(true).build(), cfg));

        assertEquals(SailingRouteStep.BUY_SKIFF,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(15).pandemoniumDone(true).pryingTimesDone(true).build(), cfg));

        assertEquals(SailingRouteStep.COURIER_MUSA_CATHERBY,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(15).pandemoniumDone(true).pryingTimesDone(true).hasSkiff(true).build(), cfg));

        assertEquals(SailingRouteStep.QUEST_CURRENT_AFFAIRS,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(22).pandemoniumDone(true).pryingTimesDone(true).hasSkiff(true).build(), cfg));

        assertEquals(SailingRouteStep.COURIER_CATHERBY_BRIMHAVEN,
                SailingRouteSolver.resolveStep(baseBuilder().sailingLevel(24).pandemoniumDone(true).pryingTimesDone(true).hasSkiff(true).currentAffairsDone(true).build(), cfg));
    }

    @Test
    public void testPhase3TrialBasicsAndTemporTantrumSteps()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};
        SailingSnapshot.SailingSnapshotBuilder b = baseBuilder()
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .hasSkiff(true)
                .sailingLevel(30)
                .constructionLevel(25);

        // At 30: needs Iron Helm + Oak Mast
        assertEquals(SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, SailingRouteSolver.resolveStep(b.build(), cfg));

        // At 30 with Iron Helm + Oak Mast: Tempor Swordfish
        b.skiffSteeringTier(1).skiffSailTier(1);
        assertEquals(SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH, SailingRouteSolver.resolveStep(b.build(), cfg));

        // At 31 without Teak Hull: back to UPGRADE_SKIFF_TRIAL_BASICS
        b.sailingLevel(31);
        assertEquals(SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS, SailingRouteSolver.resolveStep(b.build(), cfg));

        // With Teak Hull -> Swordfish -> Shark -> Keg -> Marlin
        b.skiffHullTier(2);
        assertEquals(SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH, SailingRouteSolver.resolveStep(b.build(), cfg));
        b.temporSwordfishCleared(true);
        assertEquals(SailingRouteStep.TEMPOR_TANTRUM_SHARK, SailingRouteSolver.resolveStep(b.build(), cfg));
        b.temporSharkCleared(true).sailingLevel(33);
        assertEquals(SailingRouteStep.BUILD_WHIRLPOOL_KEG, SailingRouteSolver.resolveStep(b.build(), cfg));
        b.hasWhirlpoolKeg(true);
        assertEquals(SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40, SailingRouteSolver.resolveStep(b.build(), cfg));
    }

    @Test
    public void testPhase4QuestsAndOptionalBranches()
    {
        SailingSnapshot.SailingSnapshotBuilder b = baseBuilder()
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .hasSkiff(true)
                .skiffSteeringTier(1)
                .skiffSailTier(1)
                .skiffHullTier(2)
                .temporSwordfishCleared(true)
                .temporSharkCleared(true)
                .hasWhirlpoolKeg(true)
                .sailingLevel(40)
                .constructionLevel(47);

        SailingHelperConfig defaultCfg = new SailingHelperConfig() {};
        assertEquals(SailingRouteStep.QUEST_CRAB_QUEST, SailingRouteSolver.resolveStep(b.build(), defaultCfg));

        b.crabQuestDone(true).sailingLevel(42);
        assertEquals(SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN, SailingRouteSolver.resolveStep(b.build(), defaultCfg));

        b.sailingLevel(45);
        assertEquals(SailingRouteStep.QUEST_TROUBLED_TORTUGANS, SailingRouteSolver.resolveStep(b.build(), defaultCfg));

        b.troubledTortugansDone(true).sailingLevel(46);
        SailingHelperConfig summerCfg = new SailingHelperConfig()
        {
            @Override
            public MidLevelMethod midLevelMethod()
            {
                return MidLevelMethod.SUMMER_SHORE_COURIER;
            }
        };
        assertEquals(SailingRouteStep.PUSH_TO_55_SUMMER_SHORE, SailingRouteSolver.resolveStep(b.build(), summerCfg));

        b.sailingLevel(52);
        assertEquals(SailingRouteStep.QUEST_THE_RED_REEF, SailingRouteSolver.resolveStep(b.build(), summerCfg));

        b.theRedReefDone(true).sailingLevel(53);
        SailingHelperConfig salvageCfg = new SailingHelperConfig()
        {
            @Override
            public boolean salvage53To55Break()
            {
                return true;
            }
        };
        assertEquals(SailingRouteStep.PUSH_TO_55_LARGE_SALVAGE, SailingRouteSolver.resolveStep(b.build(), salvageCfg));
    }

    @Test
    public void testPhase5JubblyJiveAndSafetyWarnings()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};
        SailingSnapshot.SailingSnapshotBuilder b = baseBuilder()
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .crabQuestDone(true)
                .troubledTortugansDone(true)
                .theRedReefDone(true)
                .hasSkiff(true)
                .skiffSteeringTier(1)
                .skiffSailTier(1)
                .skiffHullTier(2)
                .sailingLevel(55)
                .constructionLevel(30);

        SailingRouteSolver.RouteAdvice prepAdvice = SailingRouteSolver.evaluate(b.build(), cfg);
        assertEquals(SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP, prepAdvice.getStep());
        assertTrue(prepAdvice.getWarnings().stream().anyMatch(w -> w.contains("Construction")));
        assertTrue(prepAdvice.getWarnings().stream().anyMatch(w -> w.contains("Zogre Flesh Eaters")));

        b.constructionLevel(47).zogreFleshEatersStartedOrDone(true).skiffSteeringTier(3).skiffHasInoculationStation(true);
        assertEquals(SailingRouteStep.JUBBLY_JIVE_SWORDFISH, SailingRouteSolver.resolveStep(b.build(), cfg));

        b.jubblySwordfishCleared(true);
        assertEquals(SailingRouteStep.JUBBLY_JIVE_SHARK, SailingRouteSolver.resolveStep(b.build(), cfg));

        b.jubblySharkCleared(true);
        assertEquals(SailingRouteStep.BUILD_WIND_CATCHER, SailingRouteSolver.resolveStep(b.build(), cfg));

        b.hasWindCatcher(true).boardedBoat(true).windCatcherEnabled(false);
        SailingRouteSolver.RouteAdvice marlinAdvice = SailingRouteSolver.evaluate(b.build(), cfg);
        assertEquals(SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62, marlinAdvice.getStep());
        assertTrue(marlinAdvice.getWarnings().stream().anyMatch(w -> w.contains("Activate your Wind Catcher")));

        b.sailingLevel(62);
        assertEquals(SailingRouteStep.ROUTE_COMPLETE, SailingRouteSolver.resolveStep(b.build(), cfg));
    }

    @Test
    public void testCrewmateAndMissingRaftWarnings()
    {
        SailingHelperConfig cfg = new SailingHelperConfig() {};
        SailingSnapshot snap = SailingSnapshot.builder()
                .sailingLevel(35)
                .constructionLevel(25)
                .pandemoniumDone(true)
                .pryingTimesDone(true)
                .currentAffairsDone(true)
                .hasRaft(false)
                .hasSkiff(true)
                .skiffSteeringTier(1)
                .skiffSailTier(1)
                .skiffHullTier(2)
                .crewCountOnboard(2)
                .build();

        SailingRouteSolver.RouteAdvice advice = SailingRouteSolver.evaluate(snap, cfg);
        assertEquals(SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH, advice.getStep());
        assertTrue(advice.getWarnings().stream().anyMatch(w -> w.contains("Keep a Raft permanently")));
        assertTrue(advice.getWarnings().stream().anyMatch(w -> w.contains("Dismiss crewmates")));
    }
}
