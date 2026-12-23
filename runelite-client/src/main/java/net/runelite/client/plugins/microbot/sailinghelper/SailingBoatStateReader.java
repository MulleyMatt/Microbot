package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-thread reader for Sailing skill, quest, boat fleet, and Barracuda Trial varbits.
 */
public final class SailingBoatStateReader
{
    public static final int BOAT_TYPE_RAFT = 0;
    public static final int BOAT_TYPE_SKIFF = 1;
    public static final int BOAT_TYPE_SLOOP = 2;

    public static final int MOVE_MODE_SLOW_FORWARD = 1;
    public static final int MOVE_MODE_FORWARD = 2;
    public static final int MOVE_MODE_BACKWARD = 3;

    private static final int MAX_VALID_ORB_WIND_CHARGES = 5;
    private static final Pattern DIGITS_PATTERN = Pattern.compile("(\\d+)");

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

        int varbitWindCharges = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CHARGES);
        int orbWindCharges = readWindChargesFromMinimapOrb(client, boardedBoat);
        int sidepanelWindCharges = readWindChargesFromSidepanel(client, boardedBoat);
        int windCharges = Math.max(varbitWindCharges, Math.max(orbWindCharges, sidepanelWindCharges));
        int maxWindCharges = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_MAX_WIND_CHARGES);
        if (maxWindCharges <= 0 && (latchedWindCatcher || windCharges > 0))
        {
            maxWindCharges = Math.max(2, windCharges);
        }
        int speedBoostTicksRemaining = safeVarbit(client, VarbitID.SAILING_BOAT_SPEEDBOOST_DURATION);
        boolean windCatcherEnabled = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CATCHER_ENABLED) == 1;
        boolean hasWindCatcher = latchedWindCatcher || maxWindCharges >= 2 || orbWindCharges > 0;
        boolean hasWhirlpoolKeg = latchedWhirlpoolKeg
                || safeVarbit(client, VarbitID.SAILING_SIDEPANEL_WHIRLPOOL_SURPRISE_ACTIVE) == 1;
        int moveMode = safeVarbit(client, VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE);
        boolean movingForward = moveMode > 0 && moveMode != MOVE_MODE_BACKWARD;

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
                .movingForward(movingForward)
                .crewCountOnboard(crewCount)
                .windCharges(windCharges)
                .maxWindCharges(maxWindCharges)
                .speedBoostTicksRemaining(speedBoostTicksRemaining)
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

    /**
     * Returns the action index (0-based) on the shared minimap Spec/Wind orb widget that safely triggers
     * a Wind Mote release, or {@code -1} if the orb is hidden, in combat Special Attack mode, or only
     * exposes Deactivate/Disable/Settings options.
     */
    public static int findWindMoteOrbActionIndex(Widget specButton, Widget specIcon)
    {
        if (specButton == null || specButton.isHidden())
        {
            return -1;
        }
        String name = specButton.getName() != null
                ? Text.removeTags(specButton.getName()).toLowerCase(Locale.ROOT)
                : "";
        if (name.contains("special") || name.contains("deactivate") || name.contains("disable"))
        {
            return -1;
        }

        String[] actions = specButton.getActions();
        if (actions == null || actions.length == 0)
        {
            return -1;
        }

        int releaseOrMoteIdx = -1;
        int safeFallbackIdx = -1;
        for (int i = 0; i < actions.length; i++)
        {
            String raw = actions[i];
            if (raw == null)
            {
                continue;
            }
            String act = Text.removeTags(raw).trim().toLowerCase(Locale.ROOT);
            if (act.isEmpty())
            {
                continue;
            }
            if (act.contains("special"))
            {
                return -1;
            }
            if (act.contains("deactivate") || act.contains("disable") || act.contains("settings"))
            {
                continue;
            }
            if (releaseOrMoteIdx < 0 && (act.contains("release") || act.contains("mote")))
            {
                releaseOrMoteIdx = i;
            }
            else if (safeFallbackIdx < 0 && !act.equals("examine") && !act.equals("cancel"))
            {
                safeFallbackIdx = i;
            }
        }

        if (releaseOrMoteIdx >= 0)
        {
            return releaseOrMoteIdx;
        }
        boolean iconMatches = specIcon != null
                && !specIcon.isHidden()
                && specIcon.getSpriteId() == SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID;
        if ((name.contains("mote") || name.contains("wind") || iconMatches) && safeFallbackIdx >= 0)
        {
            return safeFallbackIdx;
        }
        return -1;
    }

    /**
     * Strictly verifies that the shared minimap Spec/Wind orb widget is currently in Wind Mote mode
     * and never matches combat Special Attack or Deactivate/Disable actions.
     */
    public static boolean isWindMoteOrbWidget(Widget specButton, Widget specIcon)
    {
        return findWindMoteOrbActionIndex(specButton, specIcon) >= 0;
    }

    private static int readWindChargesFromMinimapOrb(Client client, boolean boardedBoat)
    {
        if (!boardedBoat || client == null || safeVarbit(client, VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED) != 0)
        {
            return 0;
        }
        int charges = readOrbPairCharges(
                client,
                InterfaceID.Orbs.SPECBUTTON,
                InterfaceID.Orbs.SPECENERGY_TEXT,
                InterfaceID.Orbs.SPECENERGY_ICON
        );
        if (charges > 0)
        {
            return charges;
        }
        return readOrbPairCharges(
                client,
                InterfaceID.OrbsNomap.SPECBUTTON,
                InterfaceID.OrbsNomap.SPECENERGY_TEXT,
                InterfaceID.OrbsNomap.SPECENERGY_ICON
        );
    }

    private static int readOrbPairCharges(Client client, int buttonId, int textId, int iconId)
    {
        Widget button = client.getWidget(buttonId);
        Widget icon = client.getWidget(iconId);
        if (!isWindMoteOrbWidget(button, icon))
        {
            return 0;
        }
        Widget textWidget = client.getWidget(textId);
        String rawText = (textWidget != null && !textWidget.isHidden() && textWidget.getText() != null)
                ? Text.removeTags(textWidget.getText()).trim()
                : "";
        if (!rawText.isEmpty())
        {
            Matcher matcher = DIGITS_PATTERN.matcher(rawText);
            if (matcher.find())
            {
                try
                {
                    int parsed = Integer.parseInt(matcher.group(1));
                    if (parsed >= 0 && parsed <= MAX_VALID_ORB_WIND_CHARGES)
                    {
                        return parsed;
                    }
                    return 0;
                }
                catch (NumberFormatException ignored)
                {
                    return 0;
                }
            }
        }
        if (icon != null && !icon.isHidden() && icon.getSpriteId() == SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID)
        {
            return 1;
        }
        return 0;
    }

    private static int readWindChargesFromSidepanel(Client client, boolean boardedBoat)
    {
        if (!boardedBoat || client == null)
        {
            return 0;
        }
        Widget rows = client.getWidget(InterfaceID.SailingSidepanel.FACILITIES_ROWS);
        if (rows == null || rows.isHidden())
        {
            return 0;
        }
        Widget[] children = rows.getDynamicChildren();
        if (children == null)
        {
            return 0;
        }
        for (Widget child : children)
        {
            if (child == null || child.isHidden() || child.getSpriteId() != SailingHelperPlugin.WIND_MOTE_ACTIVE_SPRITE_ID)
            {
                continue;
            }
            String[] actions = child.getActions();
            if (actions == null)
            {
                continue;
            }
            for (String raw : actions)
            {
                if (raw == null)
                {
                    continue;
                }
                String act = Text.removeTags(raw).trim().toLowerCase(Locale.ROOT);
                if (!act.contains("deactivate") && !act.contains("disable")
                        && (act.contains("release") || act.contains("mote")))
                {
                    return 1;
                }
            }
        }
        return 0;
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
