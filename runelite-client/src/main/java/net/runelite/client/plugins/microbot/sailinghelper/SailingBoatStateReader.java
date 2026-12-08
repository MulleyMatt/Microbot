package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;

/**
 * Client-thread reader for Sailing skill, quest, boat fleet, and Barracuda Trial varbits.
 */
public final class SailingBoatStateReader
{
    public static final int BOAT_TYPE_RAFT = 0;
    public static final int BOAT_TYPE_SKIFF = 1;
    public static final int BOAT_TYPE_SLOOP = 2;

    public static final int MOVE_MODE_FORWARD = 2;

    private static final int[] BOAT_OWNED_VARBITS = {
            VarbitID.SAILING_BOAT_1_OWNED,
            VarbitID.SAILING_BOAT_2_OWNED,
            VarbitID.SAILING_BOAT_3_OWNED,
            VarbitID.SAILING_BOAT_4_OWNED,
            VarbitID.SAILING_BOAT_5_OWNED
    };

    private static final int[] BOAT_TYPE_VARBITS = {
            VarbitID.SAILING_BOAT_1_TYPE,
            VarbitID.SAILING_BOAT_2_TYPE,
            VarbitID.SAILING_BOAT_3_TYPE,
            VarbitID.SAILING_BOAT_4_TYPE,
            VarbitID.SAILING_BOAT_5_TYPE
    };

    private static final int[] BOAT_STEERING_VARBITS = {
            VarbitID.SAILING_BOAT_1_STEERING,
            VarbitID.SAILING_BOAT_2_STEERING,
            VarbitID.SAILING_BOAT_3_STEERING,
            VarbitID.SAILING_BOAT_4_STEERING,
            VarbitID.SAILING_BOAT_5_STEERING
    };

    private static final int[] BOAT_SAIL_VARBITS = {
            VarbitID.SAILING_BOAT_1_SAIL,
            VarbitID.SAILING_BOAT_2_SAIL,
            VarbitID.SAILING_BOAT_3_SAIL,
            VarbitID.SAILING_BOAT_4_SAIL,
            VarbitID.SAILING_BOAT_5_SAIL
    };

    private static final int[] BOAT_HULL_VARBITS = {
            VarbitID.SAILING_BOAT_1_HULL,
            VarbitID.SAILING_BOAT_2_HULL,
            VarbitID.SAILING_BOAT_3_HULL,
            VarbitID.SAILING_BOAT_4_HULL,
            VarbitID.SAILING_BOAT_5_HULL
    };

    private static final int[] BOAT_HOTSPOT_5_VARBITS = {
            VarbitID.SAILING_BOAT_1_HOTSPOT_5,
            VarbitID.SAILING_BOAT_2_HOTSPOT_5,
            VarbitID.SAILING_BOAT_3_HOTSPOT_5,
            VarbitID.SAILING_BOAT_4_HOTSPOT_5,
            VarbitID.SAILING_BOAT_5_HOTSPOT_5
    };

    private static final int[] CREW_SLOT_VARBITS = {
            VarbitID.SAILING_CREW_SLOT_1,
            VarbitID.SAILING_CREW_SLOT_2,
            VarbitID.SAILING_CREW_SLOT_3,
            VarbitID.SAILING_CREW_SLOT_4,
            VarbitID.SAILING_CREW_SLOT_5
    };

    private SailingBoatStateReader()
    {
    }

    /**
     * Reads cached quest completion flags. Call only on the client thread outside GE search hooks.
     */
    public static QuestProgress readQuestProgress(Client client)
    {
        if (client == null)
        {
            return new QuestProgress(false, false, false, false, false, false, false);
        }
        return new QuestProgress(
                Quest.PANDEMONIUM.getState(client) == QuestState.FINISHED,
                Quest.PRYING_TIMES.getState(client) == QuestState.FINISHED,
                Quest.CURRENT_AFFAIRS.getState(client) == QuestState.FINISHED,
                Quest.CRAB_QUEST.getState(client) == QuestState.FINISHED,
                Quest.TROUBLED_TORTUGANS.getState(client) == QuestState.FINISHED,
                Quest.THE_RED_REEF.getState(client) == QuestState.FINISHED,
                Quest.ZOGRE_FLESH_EATERS.getState(client) != QuestState.NOT_STARTED
                        || safeVarbit(client, VarbitID.ZOGRE) >= 3
        );
    }

    /**
     * Builds a fresh {@link SailingSnapshot} from live client state. Must be called on the client thread.
     */
    public static SailingSnapshot readSnapshot(
            Client client,
            QuestProgress quests,
            boolean latchedWindCatcher,
            boolean latchedWhirlpoolKeg)
    {
        if (client == null)
        {
            return SailingSnapshot.builder().sailingLevel(1).boostedSailingLevel(1).constructionLevel(1).build();
        }

        QuestProgress qp = quests != null ? quests : readQuestProgress(client);

        boolean hasRaft = false;
        boolean hasSkiff = false;
        int skiffSteering = 0;
        int skiffSail = 0;
        int skiffHull = 0;
        boolean skiffInoculation = false;

        for (int i = 0; i < BOAT_OWNED_VARBITS.length; i++)
        {
            if (safeVarbit(client, BOAT_OWNED_VARBITS[i]) <= 0)
            {
                continue;
            }
            int type = safeVarbit(client, BOAT_TYPE_VARBITS[i]);
            if (type == BOAT_TYPE_RAFT)
            {
                hasRaft = true;
            }
            else if (type == BOAT_TYPE_SKIFF)
            {
                hasSkiff = true;
                skiffSteering = Math.max(skiffSteering, safeVarbit(client, BOAT_STEERING_VARBITS[i]));
                skiffSail = Math.max(skiffSail, safeVarbit(client, BOAT_SAIL_VARBITS[i]));
                skiffHull = Math.max(skiffHull, safeVarbit(client, BOAT_HULL_VARBITS[i]));
                if (safeVarbit(client, BOAT_HOTSPOT_5_VARBITS[i]) == 1)
                {
                    skiffInoculation = true;
                }
            }
        }

        boolean boardedBoat = safeVarbit(client, VarbitID.SAILING_BOARDED_BOAT) == 1;
        int boardedType = safeVarbit(client, VarbitID.SAILING_BOARDED_BOAT_TYPE);
        if (boardedBoat && boardedType == BOAT_TYPE_SKIFF)
        {
            hasSkiff = true;
            if (safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_FETIDWATER_RESISTANT) == 1)
            {
                skiffInoculation = true;
            }
        }
        else if (boardedBoat && boardedType == BOAT_TYPE_RAFT)
        {
            hasRaft = true;
        }

        int crewCount = 0;
        for (int crewVarbit : CREW_SLOT_VARBITS)
        {
            if (safeVarbit(client, crewVarbit) > 0)
            {
                crewCount++;
            }
        }

        int windCharges = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CHARGES);
        int maxWindCharges = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_MAX_WIND_CHARGES);
        boolean windCatcherEnabled = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CATCHER_ENABLED) == 1;
        boolean hasWindCatcher = latchedWindCatcher || maxWindCharges >= 2;
        boolean hasWhirlpoolKeg = latchedWhirlpoolKeg
                || safeVarbit(client, VarbitID.SAILING_SIDEPANEL_WHIRLPOOL_SURPRISE_ACTIVE) == 1;

        return SailingSnapshot.builder()
                .sailingLevel(Math.max(1, safeRealSkill(client, Skill.SAILING)))
                .boostedSailingLevel(Math.max(1, safeBoostedSkill(client, Skill.SAILING)))
                .constructionLevel(Math.max(1, safeRealSkill(client, Skill.CONSTRUCTION)))
                .sailingXp(safeSkillXp(client, Skill.SAILING))
                .pandemoniumDone(qp.pandemoniumDone)
                .pryingTimesDone(qp.pryingTimesDone)
                .currentAffairsDone(qp.currentAffairsDone)
                .crabQuestDone(qp.crabQuestDone)
                .troubledTortugansDone(qp.troubledTortugansDone)
                .theRedReefDone(qp.theRedReefDone)
                .zogreFleshEatersStartedOrDone(qp.zogreFleshEatersStartedOrDone)
                .hasRaft(hasRaft)
                .hasSkiff(hasSkiff)
                .skiffSteeringTier(skiffSteering)
                .skiffSailTier(skiffSail)
                .skiffHullTier(skiffHull)
                .skiffHasInoculationStation(skiffInoculation)
                .boardedBoat(boardedBoat)
                .navigating(safeVarbit(client, VarbitID.SAILING_SIDEPANEL_PLAYER_AT_HELM) == 1)
                .movingForward(safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE) == MOVE_MODE_FORWARD)
                .crewCountOnboard(crewCount)
                .windCharges(windCharges)
                .maxWindCharges(maxWindCharges)
                .windCatcherEnabled(windCatcherEnabled)
                .hasWindCatcher(hasWindCatcher)
                .hasWhirlpoolKeg(hasWhirlpoolKeg)
                .temporSwordfishCleared(isTrialCleared(client, VarbitID.SAILING_BT_TEMPOR_TANTRUM_SWORDFISH_FIRST, VarbitID.SAILING_BT_TEMPOR_TANTRUM_PB_SWORDFISH))
                .temporSharkCleared(isTrialCleared(client, VarbitID.SAILING_BT_TEMPOR_TANTRUM_SHARK_FIRST, VarbitID.SAILING_BT_TEMPOR_TANTRUM_PB_SHARK))
                .temporMarlinCleared(isTrialCleared(client, VarbitID.SAILING_BT_TEMPOR_TANTRUM_MARLIN_FIRST, VarbitID.SAILING_BT_TEMPOR_TANTRUM_PB_MARLIN))
                .jubblySwordfishCleared(isTrialCleared(client, VarbitID.SAILING_BT_JUBBLY_JIVE_SWORDFISH_FIRST, VarbitID.SAILING_BT_JUBBLY_JIVE_PB_SWORDFISH))
                .jubblySharkCleared(isTrialCleared(client, VarbitID.SAILING_BT_JUBBLY_JIVE_SHARK_FIRST, VarbitID.SAILING_BT_JUBBLY_JIVE_PB_SHARK))
                .jubblyMarlinCleared(isTrialCleared(client, VarbitID.SAILING_BT_JUBBLY_JIVE_MARLIN_FIRST, VarbitID.SAILING_BT_JUBBLY_JIVE_PB_MARLIN))
                .inTrial(safeVarbit(client, VarbitID.SAILING_BT_IN_TRIAL) > 0)
                .build();
    }

    private static boolean isTrialCleared(Client client, int firstVarbit, int pbVarbit)
    {
        return safeVarbit(client, firstVarbit) > 0 || safeVarbit(client, pbVarbit) > 0;
    }

    private static int safeVarbit(Client client, int varbitId)
    {
        try
        {
            return client.getVarbitValue(varbitId);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }

    private static int safeRealSkill(Client client, Skill skill)
    {
        try
        {
            return client.getRealSkillLevel(skill);
        }
        catch (RuntimeException ex)
        {
            return 1;
        }
    }

    private static int safeBoostedSkill(Client client, Skill skill)
    {
        try
        {
            return client.getBoostedSkillLevel(skill);
        }
        catch (RuntimeException ex)
        {
            return 1;
        }
    }

    private static int safeSkillXp(Client client, Skill skill)
    {
        try
        {
            return client.getSkillExperience(skill);
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }

    /**
     * Cached quest completion snapshot updated on the client thread.
     */
    public static final class QuestProgress
    {
        public final boolean pandemoniumDone;
        public final boolean pryingTimesDone;
        public final boolean currentAffairsDone;
        public final boolean crabQuestDone;
        public final boolean troubledTortugansDone;
        public final boolean theRedReefDone;
        public final boolean zogreFleshEatersStartedOrDone;

        public QuestProgress(
                boolean pandemoniumDone,
                boolean pryingTimesDone,
                boolean currentAffairsDone,
                boolean crabQuestDone,
                boolean troubledTortugansDone,
                boolean theRedReefDone,
                boolean zogreFleshEatersStartedOrDone)
        {
            this.pandemoniumDone = pandemoniumDone;
            this.pryingTimesDone = pryingTimesDone;
            this.currentAffairsDone = currentAffairsDone;
            this.crabQuestDone = crabQuestDone;
            this.troubledTortugansDone = troubledTortugansDone;
            this.theRedReefDone = theRedReefDone;
            this.zogreFleshEatersStartedOrDone = zogreFleshEatersStartedOrDone;
        }
    }
}
