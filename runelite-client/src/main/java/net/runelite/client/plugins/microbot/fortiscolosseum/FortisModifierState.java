package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Snapshot of active Fortis Colosseum modifiers read from client varbits, plus
 * first-quiver intermission recommendation ratings.
 */
@Value
public class FortisModifierState
{
    public static final FortisModifierState EMPTY = new FortisModifierState(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    public enum ModifierTier
    {
        RECOMMENDED("PICK"),
        SITUATIONAL("OK"),
        AVOID("AVOID");

        private final String tag;

        ModifierTier(String tag)
        {
            this.tag = tag;
        }

        public String getTag()
        {
            return tag;
        }
    }

    @Value
    public static class ModifierAdvice
    {
        String displayName;
        ModifierTier tier;
        int priorityScore;
        String reason;
    }

    @Value
    public static class RankedOffer
    {
        int slotIndex;
        String slotLabel;
        int rank;
        ModifierAdvice advice;
    }

    int blasphemy;
    int toxicity;
    int reentry;
    int myopia;
    int frailty;
    int solarflare;
    int relentless;
    int volatility;
    int mantimayhem;
    int doom;
    int doomStacks;

    public static FortisModifierState readFrom(Client client)
    {
        if (client == null)
        {
            return EMPTY;
        }
        return new FortisModifierState(
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_BLASPHEMY_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_TOXICITY_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_REENTRY_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_MYOPIA_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_FRAILTY_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_SOLARFLARE_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_RELENTLESS_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_VOLATILITY_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_MANTIMAYHEM_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_MODIFIER_DOOM_STACKS_CLIENT)),
                Math.max(0, client.getVarbitValue(VarbitID.COLOSSEUM_DOOM_STACKS_CLIENT))
        );
    }

    public int getMyopiaRangePenalty()
    {
        return myopia * 2;
    }

    public int getVolatilityExtraRadius()
    {
        if (volatility >= 2)
        {
            return 2;
        }
        return volatility == 1 ? 1 : 0;
    }

    public int getMaxDoomStacks()
    {
        switch (doom)
        {
            case 1:
                return 15;
            case 2:
                return 10;
            case 3:
                return 5;
            default:
                return 0;
        }
    }

    public String summaryText()
    {
        List<String> active = new ArrayList<>();
        if (blasphemy > 0) active.add("Blasphemy " + roman(blasphemy));
        if (myopia > 0) active.add("Myopia " + roman(myopia));
        if (frailty > 0) active.add("Frailty " + roman(frailty));
        if (relentless > 0) active.add("Relentless " + roman(relentless));
        if (mantimayhem > 0) active.add("Manti " + roman(mantimayhem));
        if (volatility > 0) active.add("Vol " + roman(volatility));
        if (solarflare > 0) active.add("Flare " + roman(solarflare));
        if (reentry > 0) active.add("Reentry " + roman(reentry));
        if (doom > 0) active.add("Doom " + roman(doom));
        return active.isEmpty() ? "None" : String.join(", ", active);
    }

    private static String roman(int tier)
    {
        switch (tier)
        {
            case 1:
                return "I";
            case 2:
                return "II";
            case 3:
                return "III";
            default:
                return String.valueOf(tier);
        }
    }

    /**
     * Rates an offered Colosseum modifier card for a first-quiver learner.
     */
    public static ModifierAdvice rateModifierOffer(
            String offerText,
            FortisModifierState current,
            boolean hasVenomImmunityOrCure)
    {
        if (offerText == null || offerText.trim().isEmpty())
        {
            return new ModifierAdvice("Unknown", ModifierTier.SITUATIONAL, 30, "Unknown modifier");
        }

        FortisModifierState state = current != null ? current : EMPTY;
        String lower = offerText.toLowerCase(Locale.ROOT);
        int offeredTier = parseOfferedTier(lower);

        if (lower.contains("bees"))
        {
            return new ModifierAdvice("Bees!", ModifierTier.AVOID, 1, "Constant 2x2 swarm");
        }
        if (lower.contains("quartet"))
        {
            return new ModifierAdvice("Quartet", ModifierTier.AVOID, 12, "Extra Frem slows start");
        }
        if (lower.contains("totemic"))
        {
            return new ModifierAdvice("Totemic", ModifierTier.AVOID, 8, "Heals NPCs & Sol");
        }
        if (lower.contains("red flag"))
        {
            return new ModifierAdvice("Red Flag", ModifierTier.AVOID, 6, "Minos chase past pillar");
        }
        if (lower.contains("dynamic duo"))
        {
            return new ModifierAdvice("Dynamic Duo", ModifierTier.SITUATIONAL, 35, "Double Shockwaves");
        }
        if (lower.contains("blasphemy"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.blasphemy + 1);
            int score = nextTier == 1 ? 94 : (nextTier == 2 ? 90 : 84);
            return new ModifierAdvice("Blasphemy " + roman(nextTier), ModifierTier.RECOMMENDED, score, "Only punishes mistakes");
        }
        if (lower.contains("frailty"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.frailty + 1);
            if (nextTier >= 3)
            {
                return new ModifierAdvice("Frailty III", ModifierTier.AVOID, 4, "-40% max HP");
            }
            int score = nextTier == 1 ? 86 : 80;
            return new ModifierAdvice("Frailty " + roman(nextTier), ModifierTier.RECOMMENDED, score, "Manageable HP loss");
        }
        if (lower.contains("myopia"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.myopia + 1);
            if (nextTier >= 3)
            {
                return new ModifierAdvice("Myopia III", ModifierTier.SITUATIONAL, 60, "-6 range (watch tile B)");
            }
            int score = nextTier == 1 ? 96 : 92;
            return new ModifierAdvice("Myopia " + roman(nextTier), ModifierTier.RECOMMENDED, score, "Safe on NW pillar");
        }
        if (lower.contains("relentless"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.relentless + 1);
            if (nextTier <= 1)
            {
                return new ModifierAdvice("Relentless I", ModifierTier.RECOMMENDED, 88, "Free if prayed");
            }
            int score = nextTier == 2 ? 58 : 50;
            return new ModifierAdvice("Relentless " + roman(nextTier), ModifierTier.SITUATIONAL, score, "Punishes missed flicks");
        }
        if (lower.contains("mantimayhem"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.mantimayhem + 1);
            if (nextTier >= 3)
            {
                return new ModifierAdvice("Mantimayhem III", ModifierTier.AVOID, 10, "Randomizes Manti orbs");
            }
            if (nextTier == 2)
            {
                return hasVenomImmunityOrCure
                        ? new ModifierAdvice("Mantimayhem II", ModifierTier.RECOMMENDED, 78, "Serp/Nox blocks venom")
                        : new ModifierAdvice("Mantimayhem II", ModifierTier.SITUATIONAL, 44, "Venoms on mistake");
            }
            return new ModifierAdvice("Mantimayhem I", ModifierTier.RECOMMENDED, 82, "Double orbs, same flick");
        }
        if (lower.contains("doom"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.doom + 1);
            if (nextTier >= 3)
            {
                return new ModifierAdvice("Doom III", ModifierTier.AVOID, 2, "5 hits = instant death");
            }
            if (nextTier == 2)
            {
                return state.volatility > 0
                        ? new ModifierAdvice("Doom II", ModifierTier.AVOID, 20, "Risky with Volatility")
                        : new ModifierAdvice("Doom II", ModifierTier.SITUATIONAL, 40, "10-stack cap");
            }
            return state.volatility > 0
                    ? new ModifierAdvice("Doom I", ModifierTier.SITUATIONAL, 42, "Watch Volatility blasts")
                    : new ModifierAdvice("Doom I", ModifierTier.RECOMMENDED, 75, "15-stack cap");
        }
        if (lower.contains("volatility"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.volatility + 1);
            if (state.doom > 0 && nextTier <= 2)
            {
                return new ModifierAdvice("Volatility " + roman(nextTier), ModifierTier.AVOID, 22, "Adds Doom stacks");
            }
            if (nextTier >= 3 && state.reentry < 2)
            {
                return new ModifierAdvice("Volatility III", ModifierTier.RECOMMENDED, 72, "Temp sand only");
            }
            int score = nextTier == 1 ? 52 : 38;
            return new ModifierAdvice("Volatility " + roman(nextTier), ModifierTier.SITUATIONAL, score, "Step back on NPC death");
        }
        if (lower.contains("solarflare"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.solarflare + 1);
            if (nextTier >= 3)
            {
                return new ModifierAdvice("Solarflare III", ModifierTier.AVOID, 14, "Fast orb disables pray");
            }
            int score = nextTier == 1 ? 55 : 45;
            return new ModifierAdvice("Solarflare " + roman(nextTier), ModifierTier.SITUATIONAL, score, "Watch corner orb path");
        }
        if (lower.contains("reentry"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.reentry + 1);
            if (nextTier >= 2)
            {
                return new ModifierAdvice("Reentry " + roman(nextTier), ModifierTier.AVOID, 16, "Permanent molten sand");
            }
            return new ModifierAdvice("Reentry I", ModifierTier.SITUATIONAL, 48, "Temp Javelin sand");
        }
        if (lower.contains("toxicity"))
        {
            int nextTier = clampTier(offeredTier > 0 ? offeredTier : state.toxicity + 1);
            return new ModifierAdvice("Toxicity " + roman(nextTier), ModifierTier.SITUATIONAL, 32, "Minor drain over time");
        }

        return new ModifierAdvice("Unknown", ModifierTier.SITUATIONAL, 30, "Evaluate vs alternatives");
    }

    /**
     * Ranks offered modifier cards from best (#1) to worst (#N) by priorityScore,
     * breaking ties by slot index ascending.
     */
    public static List<RankedOffer> rankOffers(
            List<String> offerTexts,
            FortisModifierState current,
            boolean hasVenomImmunityOrCure)
    {
        if (offerTexts == null || offerTexts.isEmpty())
        {
            return new ArrayList<>();
        }

        List<RankedOffer> unsorted = new ArrayList<>();
        for (int i = 0; i < offerTexts.size(); i++)
        {
            String text = offerTexts.get(i);
            if (text == null || text.trim().isEmpty())
            {
                continue;
            }
            ModifierAdvice advice = rateModifierOffer(text, current, hasVenomImmunityOrCure);
            unsorted.add(new RankedOffer(i, slotLabelForIndex(i), 0, advice));
        }

        unsorted.sort(Comparator
                .comparingInt((RankedOffer o) -> o.getAdvice().getPriorityScore()).reversed()
                .thenComparingInt(RankedOffer::getSlotIndex));

        List<RankedOffer> ranked = new ArrayList<>(unsorted.size());
        for (int i = 0; i < unsorted.size(); i++)
        {
            RankedOffer raw = unsorted.get(i);
            ranked.add(new RankedOffer(raw.getSlotIndex(), raw.getSlotLabel(), i + 1, raw.getAdvice()));
        }
        return ranked;
    }

    private static String slotLabelForIndex(int slotIndex)
    {
        switch (slotIndex)
        {
            case 0:
                return "Left";
            case 1:
                return "Mid";
            case 2:
                return "Right";
            default:
                return "#" + (slotIndex + 1);
        }
    }

    private static int clampTier(int tier)
    {
        return Math.min(3, Math.max(1, tier));
    }

    static int parseOfferedTier(String lower)
    {
        if (lower.contains("iii") || lower.contains("(3)"))
        {
            return 3;
        }
        if (lower.contains("ii") || lower.contains("(2)"))
        {
            return 2;
        }
        if (lower.contains("(i)") || lower.endsWith(" i") || lower.contains(" i ") || lower.contains("(1)"))
        {
            return 1;
        }
        return 0;
    }
}
