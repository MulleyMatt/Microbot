package net.runelite.client.plugins.microbot.mortimerslayer;

import lombok.Builder;
import lombok.Value;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Immutable data models and enums for the Mortimer Slayer Helper plugin.
 */
public final class MortimerModels
{
    private MortimerModels()
    {
    }

    public enum MortimerGoal
    {
        AUTO_RUSH_50_THEN_XP("Auto: Rush 50 -> XP/hr"),
        SLAYER_XP_HR("Slayer XP/hr"),
        BALANCED_XP_AFK("Balanced XP & AFK"),
        AFK_FIRST("Most AFK First"),
        RUSH_50_TASKS("Rush 50 Tasks"),
        SUPERIOR_HUNTING("Superior / Heart Hunt");

        private final String label;

        MortimerGoal(String label)
        {
            this.label = label;
        }

        public String getLabel()
        {
            return label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    public enum MortimerTaskCategory
    {
        SKIP("Skip", new Color(255, 196, 84)),
        FAST("Fast", new Color(46, 224, 130)),
        SLOW("Slow", new Color(235, 110, 110));

        private final String label;
        private final Color color;

        MortimerTaskCategory(String label, Color color)
        {
            this.label = label;
            this.color = color;
        }

        public String getLabel()
        {
            return label;
        }

        public Color getColor()
        {
            return color;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    public enum AfkTier
    {
        VERY_HIGH(5, "Very High", "5-10m AFK", new Color(46, 224, 130)),
        HIGH(4, "High", "2-5m AFK", new Color(118, 229, 173)),
        MODERATE(3, "Moderate", "1-2m AFK", new Color(255, 209, 102)),
        LOW(2, "Low", "Active", new Color(255, 145, 77)),
        VERY_LOW(1, "Very Low", "Intense", new Color(235, 95, 95));

        private final int rank;
        private final String label;
        private final String note;
        private final Color color;

        AfkTier(int rank, String label, String note, Color color)
        {
            this.rank = rank;
            this.label = label;
            this.note = note;
            this.color = color;
        }

        public int getRank()
        {
            return rank;
        }

        public String getLabel()
        {
            return label;
        }

        public String getNote()
        {
            return note;
        }

        public Color getColor()
        {
            return color;
        }

        public String getShortLabel()
        {
            switch (this)
            {
                case VERY_HIGH:
                    return "V.High (5/5)";
                case HIGH:
                    return "High (4/5)";
                case MODERATE:
                    return "Mod (3/5)";
                case LOW:
                    return "Low (2/5)";
                case VERY_LOW:
                    return "V.Low (1/5)";
                default:
                    return label;
            }
        }
    }

    public enum MortimerModifierType
    {
        NONE("None"),
        POINTS("Slayer Points"),
        QUANTITY("Task Quantity"),
        CLUES("Clue Rate"),
        SUPERIOR_CHANCE("Superior Unique Rate"),
        XP_BOOST("Slayer XP Boost");

        private final String label;

        MortimerModifierType(String label)
        {
            this.label = label;
        }

        public String getLabel()
        {
            return label;
        }

        public String formatValue(int signedValue)
        {
            switch (this)
            {
                case POINTS:
                    return (signedValue >= 0 ? "+" : "") + signedValue + " pts";
                case QUANTITY:
                    return (signedValue >= 0 ? "+" : "") + signedValue + " tasks";
                case CLUES:
                    return (signedValue >= 0 ? "+" : "") + signedValue + "% Clues";
                case SUPERIOR_CHANCE:
                    return (signedValue >= 0 ? "+" : "") + signedValue + "% Superior";
                case XP_BOOST:
                    return (signedValue >= 0 ? "+" : "") + signedValue + "% XP";
                case NONE:
                default:
                    return "None";
            }
        }
    }

    public enum BraceletRecommendation
    {
        SLAUGHTER("Slaughter"),
        EXPEDITIOUS("Expeditious"),
        NONE("Optional");

        private final String label;

        BraceletRecommendation(String label)
        {
            this.label = label;
        }

        public String getLabel()
        {
            return label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    public enum RequirementSeverity
    {
        REQUIRED,
        RECOMMENDED
    }

    public enum ItemCarryMode
    {
        MUST_EQUIP,
        EQUIP_OR_INVENTORY
    }

    public enum ItemCheckStatus
    {
        SATISFIED,
        IN_INVENTORY_NEEDS_EQUIP,
        MISSING,
        UNKNOWN
    }

    @Value
    @Builder
    public static class SpecialItemRequirement
    {
        String displayLabel;
        String detailNote;
        RequirementSeverity severity;
        ItemCarryMode carryMode;
        Set<Integer> acceptedItemIds;
        boolean acceptsAnySlayerHelm;
        boolean satisfiedByKourendElite;
        List<String> acceptedNameSubstrings;
    }

    @Value
    @Builder
    public static class SpecialItemCheckResult
    {
        SpecialItemRequirement requirement;
        ItemCheckStatus status;
        String statusBadge;
    }

    @Value
    @Builder
    public static class MethodAvailability
    {
        boolean useBarrage;
        boolean useCannon;
        boolean useVenatorBow;
        boolean useBracelets;
        boolean useWildernessCave;

        public static MethodAvailability allEnabled()
        {
            return MethodAvailability.builder()
                    .useBarrage(true)
                    .useCannon(true)
                    .useVenatorBow(true)
                    .useBracelets(true)
                    .useWildernessCave(true)
                    .build();
        }

        public static MethodAvailability allDisabled()
        {
            return MethodAvailability.builder()
                    .useBarrage(false)
                    .useCannon(false)
                    .useVenatorBow(false)
                    .useBracelets(false)
                    .useWildernessCave(false)
                    .build();
        }
    }

    @Value
    @Builder
    public static class MethodProfile
    {
        String methodLabel;
        String location;
        int baseXpPerHour;
        int baseKillsPerHour;
        AfkTier afkTier;
        String afkNote;
        BraceletRecommendation braceletRec;
        String gearTip;
        double overheadMinutes;
        boolean requiresBarrage;
        boolean requiresCannon;
        boolean requiresVenator;
        boolean requiresWilderness;
    }

    @Value
    @Builder
    public static class MortimerModifier
    {
        private static final MortimerModifier NONE_INSTANCE = MortimerModifier.builder()
                .type(MortimerModifierType.NONE)
                .signedValue(0)
                .rawLabel("None")
                .build();

        MortimerModifierType type;
        int signedValue;
        String rawLabel;

        public static MortimerModifier none()
        {
            return NONE_INSTANCE;
        }

        public String formatShort()
        {
            if (type == null || type == MortimerModifierType.NONE)
            {
                return "None";
            }
            return type.formatValue(signedValue);
        }

        public String formatLong()
        {
            if (type == null || type == MortimerModifierType.NONE)
            {
                return "No modifier";
            }
            if (rawLabel != null && !rawLabel.isEmpty())
            {
                return rawLabel;
            }
            return type.formatValue(signedValue);
        }
    }

    @Value
    @Builder(toBuilder = true)
    public static class OfferedTaskChoice
    {
        int slotIndex;
        MortimerTask task;
        MortimerModifier modifier;
        int displayedMin;
        int displayedMax;
        Rectangle cardBounds;
        Rectangle titleBounds;
        Rectangle buttonBounds;
    }

    @Value
    @Builder(toBuilder = true)
    public static class EvaluatedTaskChoice
    {
        OfferedTaskChoice offered;
        int rank;
        double score;
        boolean bestPick;
        boolean mostAfk;
        MethodProfile primaryMethod;
        MethodProfile bestAfkMethod;
        int effectiveMin;
        int effectiveMax;
        int effectiveXpPerHour;
        int effectiveTotalXp;
        double estimatedMinutes;
        BraceletRecommendation effectiveBracelet;
        String reason;
        String bossModifierTip;

        public AfkTier getBestAvailableAfkTier()
        {
            if (bestAfkMethod != null && bestAfkMethod.getAfkTier().getRank() > primaryMethod.getAfkTier().getRank())
            {
                return bestAfkMethod.getAfkTier();
            }
            return primaryMethod.getAfkTier();
        }
    }

    @Value
    @Builder
    public static class ActiveMortimerTask
    {
        MortimerTask task;
        MortimerModifier modifier;
        int remaining;
        int initialAmount;
        EvaluatedTaskChoice evaluation;
        @Builder.Default
        List<SpecialItemCheckResult> specialItemChecks = Collections.emptyList();
    }

    @Value
    @Builder
    public static class MortimerStateSnapshot
    {
        private static final MortimerStateSnapshot EMPTY = MortimerStateSnapshot.builder()
                .loggedIn(false)
                .choiceInterfaceOpen(false)
                .mortimerTasksCompleted(0)
                .slayerLevel(1)
                .rolledByPartner(false)
                .blockedSlot1(null)
                .blockedSlot2(null)
                .effectiveGoal(MortimerGoal.RUSH_50_TASKS)
                .evaluatedChoices(Collections.emptyList())
                .activeTask(null)
                .choiceFrameBounds(null)
                .build();

        boolean loggedIn;
        boolean choiceInterfaceOpen;
        int mortimerTasksCompleted;
        int slayerLevel;
        boolean rolledByPartner;
        MortimerTask blockedSlot1;
        MortimerTask blockedSlot2;
        MortimerGoal effectiveGoal;
        List<EvaluatedTaskChoice> evaluatedChoices;
        ActiveMortimerTask activeTask;
        Rectangle choiceFrameBounds;

        public static MortimerStateSnapshot empty()
        {
            return EMPTY;
        }
    }
}
