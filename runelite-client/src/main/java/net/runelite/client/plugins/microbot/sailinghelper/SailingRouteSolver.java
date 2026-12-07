package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure, stateless route decision engine mapping {@link SailingSnapshot} + {@link SailingHelperConfig}
 * to the current milestone, actionable instructions, phase checklist, and safety warnings.
 */
public final class SailingRouteSolver
{
    private SailingRouteSolver()
    {
    }

    @Value
    public static class ChecklistItem
    {
        String label;
        boolean done;
    }

    @Value
    public static class RouteAdvice
    {
        SailingRouteStep step;
        String actionInstruction;
        List<String> subTips;
        List<ChecklistItem> checklist;
        List<String> warnings;
    }

    public static RouteAdvice evaluate(SailingSnapshot s, SailingHelperConfig config)
    {
        SailingSnapshot snap = s != null ? s : SailingSnapshot.builder().sailingLevel(1).constructionLevel(1).build();
        SailingHelperConfig cfg = config != null ? config : new SailingHelperConfig() {};

        SailingRouteStep step = resolveStep(snap, cfg);
        String instruction = buildInstruction(step, snap);
        List<String> tips = buildTips(step);
        List<ChecklistItem> checklist = buildChecklist(step.getPhaseNumber(), snap, cfg);
        List<String> warnings = buildWarnings(step, snap);

        return new RouteAdvice(
                step,
                instruction,
                Collections.unmodifiableList(tips),
                Collections.unmodifiableList(checklist),
                Collections.unmodifiableList(warnings)
        );
    }

    public static SailingRouteStep resolveStep(SailingSnapshot s, SailingHelperConfig config)
    {
        int lvl = s.getSailingLevel();
        if (lvl >= 62)
        {
            return SailingRouteStep.ROUTE_COMPLETE;
        }

        // Phase 1: 1-12
        if (!s.isPandemoniumDone())
        {
            return SailingRouteStep.QUEST_PANDEMONIUM;
        }
        if (lvl < 12)
        {
            return SailingRouteStep.COURIER_SARIM_PANDEMONIUM;
        }

        // Phase 2: 12-30
        if (!s.isPryingTimesDone())
        {
            return SailingRouteStep.QUEST_PRYING_TIMES;
        }
        if (lvl < 15)
        {
            return SailingRouteStep.COURIER_UNTIL_SKIFF;
        }
        if (!s.isHasSkiff())
        {
            return SailingRouteStep.BUY_SKIFF;
        }
        if (lvl < 22)
        {
            return SailingRouteStep.COURIER_MUSA_CATHERBY;
        }
        if (!s.isCurrentAffairsDone())
        {
            return SailingRouteStep.QUEST_CURRENT_AFFAIRS;
        }
        if (lvl < 30)
        {
            return SailingRouteStep.COURIER_CATHERBY_BRIMHAVEN;
        }

        // Phase 3: 30-40
        boolean needsTrialBasics = s.getSkiffSteeringTier() < 1
                || s.getSkiffSailTier() < 1
                || (lvl >= 31 && s.getSkiffHullTier() < 2);
        if (needsTrialBasics)
        {
            return SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS;
        }

        if (lvl < 40)
        {
            if (!s.isTemporSwordfishCleared())
            {
                return SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH;
            }
            if (!s.isTemporSharkCleared())
            {
                return SailingRouteStep.TEMPOR_TANTRUM_SHARK;
            }
            if (lvl >= 33 && config.includeBarrelStandKegStep() && !s.isHasWhirlpoolKeg())
            {
                return SailingRouteStep.BUILD_WHIRLPOOL_KEG;
            }
            return SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40;
        }

        // Phase 4: 40-55
        if (lvl < 55)
        {
            if (!s.isCrabQuestDone())
            {
                return SailingRouteStep.QUEST_CRAB_QUEST;
            }
            if (lvl >= 45 && !s.isTroubledTortugansDone())
            {
                return SailingRouteStep.QUEST_TROUBLED_TORTUGANS;
            }
            if (lvl >= 52 && !s.isTheRedReefDone())
            {
                return SailingRouteStep.QUEST_THE_RED_REEF;
            }
            if (lvl >= 53 && config.salvage53To55Break())
            {
                return SailingRouteStep.PUSH_TO_55_LARGE_SALVAGE;
            }
            if (lvl >= 46 && config.midLevelMethod() == SailingHelperConfig.MidLevelMethod.SUMMER_SHORE_COURIER)
            {
                return SailingRouteStep.PUSH_TO_55_SUMMER_SHORE;
            }
            return SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN;
        }

        // Phase 5: 55-62
        if (s.getSkiffSteeringTier() < 3 || !s.isSkiffHasInoculationStation())
        {
            return SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP;
        }
        if (!s.isJubblySwordfishCleared())
        {
            return SailingRouteStep.JUBBLY_JIVE_SWORDFISH;
        }
        if (!s.isJubblySharkCleared())
        {
            return SailingRouteStep.JUBBLY_JIVE_SHARK;
        }
        if (!s.isHasWindCatcher() && !config.skipWindCatcherStep())
        {
            return SailingRouteStep.BUILD_WIND_CATCHER;
        }
        return SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62;
    }

    private static String buildInstruction(SailingRouteStep step, SailingSnapshot s)
    {
        switch (step)
        {
            case QUEST_PANDEMONIUM:
                return "Talk to Will or Anne at Port Sarim docks (3025, 3209) to start Pandemonium.";
            case COURIER_SARIM_PANDEMONIUM:
                return "Run Port Sarim <-> Pandemonium Courier Tasks; grab easy charting spots on the way.";
            case QUEST_PRYING_TIMES:
                return "Complete Prying Times (+800 XP -> 14) to unlock the Crowbar.";
            case COURIER_UNTIL_SKIFF:
                return "Run Port Sarim <-> Pandemonium tasks + Crowbar crate charting to 15 Sailing.";
            case BUY_SKIFF:
                return "Buy a Skiff (15,000 gp) from Junior Jim at The Pandemonium.";
            case COURIER_MUSA_CATHERBY:
                return "Run Musa Point <-> Catherby Courier Tasks + Crowbar charting to 22 Sailing.";
            case QUEST_CURRENT_AFFAIRS:
                return "Complete Current Affairs (+1,400 XP -> 24) to unlock the Current Duck.";
            case COURIER_CATHERBY_BRIMHAVEN:
                return "Run Catherby <-> Brimhaven Courier Tasks + nearby charting to 30 Sailing.";
            case UPGRADE_SKIFF_TRIAL_BASICS:
                return buildTrialBasicsInstruction(s);
            case TEMPOR_TANTRUM_SWORDFISH:
                return "Sail south of Pandemonium to Rum-dashed Ralph & clear Tempor Tantrum Swordfish.";
            case TEMPOR_TANTRUM_SHARK:
                return "Clear Tempor Tantrum Shark rank for the Barrel Stand & Whirlpool Surprise.";
            case BUILD_WHIRLPOOL_KEG:
                return "Build a Keg at the Shipyard & fill it with 25 Whirlpool Surprise brews (+2 Sailing).";
            case TEMPOR_TANTRUM_MARLIN_30_40:
                return "Grind Tempor Tantrum Marlin rank (~23.8k XP/hr) until 40 Sailing.";
            case QUEST_CRAB_QUEST:
                return "Sail to Dognose Island (3054, 2639, NW of Great Conch) for Crab Quest (+10k XP).";
            case QUEST_TROUBLED_TORTUGANS:
                return "Complete Troubled Tortugans (+10,000 XP -> 46 Sailing).";
            case QUEST_THE_RED_REEF:
                return "Complete The Red Reef (+15,000 XP -> 53 Sailing).";
            case PUSH_TO_55_TEMPOR_MARLIN:
                return "Grind Tempor Tantrum Marlin (~23.8k XP/hr) until the next quest / 55 Sailing.";
            case PUSH_TO_55_SUMMER_SHORE:
                return "Run Summer Shore Courier Tasks (~30k XP/hr) between quests to 55 Sailing.";
            case PUSH_TO_55_LARGE_SALVAGE:
                return "Salvage Large Shipwrecks (~30k XP/hr) for a relaxed push from 53 to 55 Sailing.";
            case UPGRADE_SKIFF_JUBBLY_PREP:
                return buildJubblyPrepInstruction(s);
            case JUBBLY_JIVE_SWORDFISH:
                return "Teleport to Corsair Cove, recover Skiff (4,125 gp) at Soraya, sail NW & clear Swordfish.";
            case JUBBLY_JIVE_SHARK:
                return "Clear Jubbly Jive Shark rank (~85.4k XP/hr) to earn the Captured Wind Mote.";
            case BUILD_WIND_CATCHER:
                return "Return to Shipyard, build & activate Wind Catcher (needs Captured Wind Mote).";
            case JUBBLY_JIVE_MARLIN_TO_62:
                return "Grind Jubbly Jive Marlin (~92k XP/hr), releasing Wind Motes over Fetid pools to 62!";
            case ROUTE_COMPLETE:
            default:
                return "62 Sailing achieved! All 1-62 fastest route milestones are complete.";
        }
    }

    private static String buildTrialBasicsInstruction(SailingSnapshot s)
    {
        List<String> needed = new ArrayList<>();
        if (s.getSkiffSteeringTier() < 1)
        {
            needed.add("Iron Helm");
        }
        if (s.getSkiffSailTier() < 1)
        {
            needed.add("Oak Mast & Linen Sails");
        }
        if (s.getSailingLevel() >= 31 && s.getSkiffHullTier() < 2)
        {
            needed.add("Teak Hull");
        }
        if (needed.isEmpty())
        {
            needed.add("Teak Hull at 31");
        }
        return "Customise Skiff at Junior Jim -> Shipyard: build " + String.join(", ", needed) + ".";
    }

    private static String buildJubblyPrepInstruction(SailingSnapshot s)
    {
        List<String> needed = new ArrayList<>();
        if (s.getSkiffSteeringTier() < 3)
        {
            needed.add("Mithril Helm");
        }
        if (!s.isSkiffHasInoculationStation())
        {
            needed.add("Inoculation Station");
        }
        return "Customise Skiff at Shipyard: build " + String.join(" & ", needed) + ".";
    }

    private static List<String> buildTips(SailingRouteStep step)
    {
        List<String> tips = new ArrayList<>();
        switch (step)
        {
            case QUEST_PANDEMONIUM:
                tips.add("Keep your Raft permanently — some charting spots are too tight for Skiffs.");
                tips.add("Reward gives Raft, Spyglass, and level 4-5 Sailing.");
                break;
            case COURIER_SARIM_PANDEMONIUM:
            case COURIER_UNTIL_SKIFF:
                tips.add("Prioritize Retrieval tasks (2x XP — highlighted gold on the board).");
                tips.add("Trim sails on wind gusts & tap Bay of Sarim / Draynor / Wizards' Tower spots.");
                break;
            case BUY_SKIFF:
                tips.add("Keep your Raft in another slot; buy the Skiff into a new boat slot.");
                break;
            case COURIER_MUSA_CATHERBY:
            case COURIER_CATHERBY_BRIMHAVEN:
                tips.add("Grab Crowbar crates (12+) and Current Duck spots (22+) along your route.");
                tips.add("You unlock a 3rd Courier Task slot at 28 Sailing.");
                break;
            case UPGRADE_SKIFF_TRIAL_BASICS:
                tips.add("Skip Mahogany Hull — it adds no speed over Teak Hull for Barracuda Trials.");
                tips.add("Teak Hull unlocks at 31 Sailing and carries you all the way to 62.");
                break;
            case TEMPOR_TANTRUM_SWORDFISH:
            case TEMPOR_TANTRUM_SHARK:
            case TEMPOR_TANTRUM_MARLIN_30_40:
                tips.add("Ensure NO crewmates are onboard before starting The Tempor Tantrum.");
                tips.add("First-time Swordfish / Shark / Marlin clears award bonus XP.");
                break;
            case BUILD_WHIRLPOOL_KEG:
                tips.add("Claim 2 free Whirlpool Surprises from Ralph; buy the rest at Pandemonium pub (300 gp ea).");
                tips.add("Keg grants a permanent +2 invisible Sailing boost on that ship.");
                break;
            case QUEST_CRAB_QUEST:
                tips.add("Drink bottle -> fish flotsam with big net -> combine plank + bowstring.");
                tips.add("Find 12 crabs in trees/bushes; use Sit Down emote when a crab is shy.");
                break;
            case PUSH_TO_55_TEMPOR_MARLIN:
                tips.add("At 46 you can switch to Summer Shore Courier (~30k XP/hr) in plugin config.");
                break;
            case PUSH_TO_55_SUMMER_SHORE:
                tips.add("Prioritize Retrieval tasks at The Summer Shore notice board (~30k XP/hr).");
                break;
            case UPGRADE_SKIFF_JUBBLY_PREP:
                tips.add("Inoculation Station requires 37 Con + partial Zogre Flesh Eaters (Relicym's balm).");
                tips.add("Mithril Helm requires 55 Sailing, 47 Construction, 3 Mahogany planks, 6 Mithril bars.");
                break;
            case JUBBLY_JIVE_SWORDFISH:
            case JUBBLY_JIVE_SHARK:
                tips.add("Shipwright Soraya recovers your Skiff at Corsair Cove for 4,125 gp (Teak hull).");
                tips.add("Throw bloated toads as soon as the next colored pillar enters range.");
                break;
            case BUILD_WIND_CATCHER:
                tips.add("Needs Saw, Hammer, Captured Wind Mote, 4 Teak planks, 16 Steel nails, 8 Steel bars, 4 Lead bars, 10k Air runes.");
                tips.add("Remember to Activate the Wind Catcher after building so it stores motes!");
                break;
            case JUBBLY_JIVE_MARLIN_TO_62:
                tips.add("Release stored Wind Motes before Fetid pools to glide across without slowing.");
                break;
            default:
                break;
        }
        return tips;
    }

    private static List<ChecklistItem> buildChecklist(int phase, SailingSnapshot s, SailingHelperConfig cfg)
    {
        List<ChecklistItem> items = new ArrayList<>();
        switch (phase)
        {
            case 1:
                items.add(new ChecklistItem("Pandemonium quest", s.isPandemoniumDone()));
                items.add(new ChecklistItem("Own Raft (keep!)", s.isHasRaft()));
                items.add(new ChecklistItem("12 Sailing", s.getSailingLevel() >= 12));
                break;
            case 2:
                items.add(new ChecklistItem("Prying Times (12)", s.isPryingTimesDone()));
                items.add(new ChecklistItem("Buy Skiff (15)", s.isHasSkiff()));
                items.add(new ChecklistItem("Current Affairs (22)", s.isCurrentAffairsDone()));
                items.add(new ChecklistItem("30 Sailing", s.getSailingLevel() >= 30));
                break;
            case 3:
                items.add(new ChecklistItem("Iron Helm (17 Sail/14 Con)", s.getSkiffSteeringTier() >= 1));
                items.add(new ChecklistItem("Oak Mast (24 Sail/11 Con)", s.getSkiffSailTier() >= 1));
                items.add(new ChecklistItem("Teak Hull (31 Sail/23 Con)", s.getSkiffHullTier() >= 2));
                items.add(new ChecklistItem("Tempor Swordfish", s.isTemporSwordfishCleared()));
                items.add(new ChecklistItem("Tempor Shark", s.isTemporSharkCleared()));
                if (cfg.includeBarrelStandKegStep())
                {
                    items.add(new ChecklistItem("Whirlpool Keg (33)", s.isHasWhirlpoolKeg()));
                }
                items.add(new ChecklistItem("40 Sailing", s.getSailingLevel() >= 40));
                break;
            case 4:
                items.add(new ChecklistItem("Crab Quest (40)", s.isCrabQuestDone()));
                items.add(new ChecklistItem("Troubled Tortugans (45)", s.isTroubledTortugansDone()));
                items.add(new ChecklistItem("The Red Reef (52)", s.isTheRedReefDone()));
                items.add(new ChecklistItem("55 Sailing", s.getSailingLevel() >= 55));
                break;
            case 5:
            default:
                items.add(new ChecklistItem("Inoculation Station (37 Con)", s.isSkiffHasInoculationStation()));
                items.add(new ChecklistItem("Mithril Helm (47 Con)", s.getSkiffSteeringTier() >= 3));
                items.add(new ChecklistItem("Jubbly Swordfish", s.isJubblySwordfishCleared()));
                items.add(new ChecklistItem("Jubbly Shark (Wind Mote)", s.isJubblySharkCleared()));
                if (!cfg.skipWindCatcherStep())
                {
                    items.add(new ChecklistItem("Wind Catcher built", s.isHasWindCatcher()));
                }
                items.add(new ChecklistItem("62 Sailing", s.getSailingLevel() >= 62));
                break;
        }
        return items;
    }

    private static List<String> buildWarnings(SailingRouteStep step, SailingSnapshot s)
    {
        List<String> warnings = new ArrayList<>();

        if (s.isPandemoniumDone() && !s.isHasRaft() && s.getSailingLevel() < 62)
        {
            warnings.add("Keep a Raft permanently — some Sea Charting spots cannot fit larger boats.");
        }

        boolean inTemporStep = step == SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH
                || step == SailingRouteStep.TEMPOR_TANTRUM_SHARK
                || step == SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40
                || step == SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN;
        if (inTemporStep && s.getCrewCountOnboard() > 0)
        {
            warnings.add("Dismiss crewmates (" + s.getCrewCountOnboard() + " onboard) before Tempor Tantrum!");
        }

        if (s.isBoardedBoat() && s.isHasWindCatcher() && !s.isWindCatcherEnabled())
        {
            warnings.add("Activate your Wind Catcher so Sail Trims store Wind Motes!");
        }

        int reqCon = requiredConstructionForStep(step, s);
        if (reqCon > 0 && s.getConstructionLevel() < reqCon)
        {
            warnings.add("Construction " + s.getConstructionLevel() + "/" + reqCon + " needed for next upgrade.");
        }

        if (s.getSailingLevel() >= 48 && !s.isSkiffHasInoculationStation() && !s.isZogreFleshEatersStartedOrDone())
        {
            warnings.add("Partial Zogre Flesh Eaters needed for Relicym's balm (Inoculation Station).");
        }

        return warnings;
    }

    private static int requiredConstructionForStep(SailingRouteStep step, SailingSnapshot s)
    {
        if (step == SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS)
        {
            if (s.getSailingLevel() >= 31 && s.getSkiffHullTier() < 2)
            {
                return 23;
            }
            if (s.getSkiffSteeringTier() < 1)
            {
                return 14;
            }
            if (s.getSkiffSailTier() < 1)
            {
                return 11;
            }
        }
        else if (step == SailingRouteStep.BUILD_WHIRLPOOL_KEG)
        {
            return 25;
        }
        else if (step == SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP)
        {
            if (s.getSkiffSteeringTier() < 3)
            {
                return 47;
            }
            if (!s.isSkiffHasInoculationStation())
            {
                return 37;
            }
        }
        else if (step == SailingRouteStep.BUILD_WIND_CATCHER)
        {
            return 47;
        }
        return 0;
    }
}
