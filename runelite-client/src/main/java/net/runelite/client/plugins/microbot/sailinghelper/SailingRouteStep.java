package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Getter;

/**
 * Ordered progression milestones for the fastest 1-62 Sailing leveling route.
 */
@Getter
public enum SailingRouteStep
{
    QUEST_PANDEMONIUM(
            1,
            "Pandemonium & Starter Courier (1-12)",
            "Complete Pandemonium quest",
            "~7k XP/hr",
            "~20 min",
            5
    ),
    COURIER_SARIM_PANDEMONIUM(
            1,
            "Pandemonium & Starter Courier (1-12)",
            "Port Sarim <-> Pandemonium Courier & Charting",
            "~7k XP/hr",
            "~20 min",
            12
    ),
    QUEST_PRYING_TIMES(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Complete Prying Times (+800 XP, unlocks Crowbar)",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            14
    ),
    COURIER_UNTIL_SKIFF(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Courier tasks & Crowbar charting to 15",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            15
    ),
    BUY_SKIFF(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Buy Skiff (15,000 gp) at Junior Jim",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            15
    ),
    COURIER_MUSA_CATHERBY(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Musa Point <-> Catherby Courier & Crowbar charting",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            22
    ),
    QUEST_CURRENT_AFFAIRS(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Complete Current Affairs (+1,400 XP, Current Duck)",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            24
    ),
    COURIER_CATHERBY_BRIMHAVEN(
            2,
            "Quests, Skiff & Catherby/Brimhaven (12-30)",
            "Catherby <-> Brimhaven Courier & charting to 30",
            "8k-10k XP/hr",
            "~1-1.5 hrs",
            30
    ),
    UPGRADE_SKIFF_TRIAL_BASICS(
            3,
            "Skiff Upgrades & Tempor Tantrum (30-40)",
            "Upgrade Skiff at Shipyard (Iron Helm, Oak Mast, Teak Hull)",
            "20k-23.8k XP/hr",
            "~1.5 hrs",
            31
    ),
    TEMPOR_TANTRUM_SWORDFISH(
            3,
            "Skiff Upgrades & Tempor Tantrum (30-40)",
            "Clear Tempor Tantrum: Swordfish rank",
            "~20k XP/hr",
            "~1.5 hrs",
            40
    ),
    TEMPOR_TANTRUM_SHARK(
            3,
            "Skiff Upgrades & Tempor Tantrum (30-40)",
            "Clear Tempor Tantrum: Shark rank (Barrel Stand)",
            "~21.8k XP/hr",
            "~1.5 hrs",
            40
    ),
    BUILD_WHIRLPOOL_KEG(
            3,
            "Skiff Upgrades & Tempor Tantrum (30-40)",
            "Build Keg & fill with 25 Whirlpool Surprise brews",
            "~21.8k XP/hr",
            "Optional boost",
            40
    ),
    TEMPOR_TANTRUM_MARLIN_30_40(
            3,
            "Skiff Upgrades & Tempor Tantrum (30-40)",
            "Grind Tempor Tantrum: Marlin rank to 40",
            "~23.8k XP/hr",
            "~1.5 hrs",
            40
    ),
    QUEST_CRAB_QUEST(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Complete Crab Quest (+10,000 XP -> 42)",
            "23.8k-30k XP/hr",
            "~3.5-4.5 hrs",
            42
    ),
    QUEST_TROUBLED_TORTUGANS(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Complete Troubled Tortugans (+10,000 XP -> 46)",
            "23.8k-30k XP/hr",
            "~3.5-4.5 hrs",
            46
    ),
    QUEST_THE_RED_REEF(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Complete The Red Reef (+15,000 XP -> 53)",
            "23.8k-30k XP/hr",
            "~3.5-4.5 hrs",
            53
    ),
    PUSH_TO_55_TEMPOR_MARLIN(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Grind Tempor Tantrum (Marlin) between quests",
            "~23.8k XP/hr",
            "~3.5-4.5 hrs",
            55
    ),
    PUSH_TO_55_SUMMER_SHORE(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Run Summer Shore Courier Tasks",
            "~30k XP/hr",
            "~3.5-4.5 hrs",
            55
    ),
    PUSH_TO_55_LARGE_SALVAGE(
            4,
            "Mid-Level Quests & Push to 55 (40-55)",
            "Large Shipwreck Salvaging (low-effort 53-55)",
            "~30k XP/hr",
            "~1 hr",
            55
    ),
    UPGRADE_SKIFF_JUBBLY_PREP(
            5,
            "The Jubbly Jive Barracuda Trial (55-62)",
            "Build Mithril Helm & Inoculation Station on Skiff",
            "70k-92k XP/hr",
            "~2-2.5 hrs",
            55
    ),
    JUBBLY_JIVE_SWORDFISH(
            5,
            "The Jubbly Jive Barracuda Trial (55-62)",
            "Recover Skiff at Corsair Cove & clear Swordfish",
            "~70k XP/hr",
            "~2-2.5 hrs",
            62
    ),
    JUBBLY_JIVE_SHARK(
            5,
            "The Jubbly Jive Barracuda Trial (55-62)",
            "Clear Jubbly Jive: Shark rank (Wind Mote)",
            "~85.4k XP/hr",
            "~2-2.5 hrs",
            62
    ),
    BUILD_WIND_CATCHER(
            5,
            "The Jubbly Jive Barracuda Trial (55-62)",
            "Build Wind Catcher on Skiff (Captured Wind Mote)",
            "~85.4k XP/hr",
            "~5 min",
            62
    ),
    JUBBLY_JIVE_MARLIN_TO_62(
            5,
            "The Jubbly Jive Barracuda Trial (55-62)",
            "Grind Jubbly Jive: Marlin rank to 62 Sailing",
            "~92k XP/hr",
            "~2 hrs",
            62
    ),
    ROUTE_COMPLETE(
            5,
            "Route Complete (62+ Sailing)",
            "Goal reached: 62 Sailing!",
            "-",
            "Done",
            62
    );

    private final int phaseNumber;
    private final String phaseTitle;
    private final String stepTitle;
    private final String xpRateHint;
    private final String estimatedTimeHint;
    private final int nextLevelTarget;

    SailingRouteStep(
            int phaseNumber,
            String phaseTitle,
            String stepTitle,
            String xpRateHint,
            String estimatedTimeHint,
            int nextLevelTarget)
    {
        this.phaseNumber = phaseNumber;
        this.phaseTitle = phaseTitle;
        this.stepTitle = stepTitle;
        this.xpRateHint = xpRateHint;
        this.estimatedTimeHint = estimatedTimeHint;
        this.nextLevelTarget = nextLevelTarget;
    }
}
