package net.runelite.client.plugins.microbot.sailinghelper;

import lombok.Builder;
import lombok.Value;

/**
 * Immutable snapshot of player Sailing skills, quests, boat fleet tiers, and Barracuda Trial progress.
 */
@Value
@Builder(toBuilder = true)
public class SailingSnapshot
{
    int sailingLevel;
    int boostedSailingLevel;
    int constructionLevel;
    int sailingXp;

    boolean pandemoniumDone;
    boolean pryingTimesDone;
    boolean currentAffairsDone;
    boolean crabQuestDone;
    boolean troubledTortugansDone;
    boolean theRedReefDone;
    boolean zogreFleshEatersStartedOrDone;

    boolean hasRaft;
    boolean hasSkiff;
    int skiffSteeringTier;
    int skiffSailTier;
    int skiffHullTier;
    boolean skiffHasInoculationStation;

    boolean boardedBoat;
    boolean navigating;
    boolean movingForward;
    int crewCountOnboard;
    int windCharges;
    int maxWindCharges;
    int speedBoostTicksRemaining;
    boolean windCatcherEnabled;
    boolean hasWindCatcher;
    boolean hasWhirlpoolKeg;

    boolean temporSwordfishCleared;
    boolean temporSharkCleared;
    boolean temporMarlinCleared;
    boolean jubblySwordfishCleared;
    boolean jubblySharkCleared;
    boolean jubblyMarlinCleared;
    boolean inTrial;
}
