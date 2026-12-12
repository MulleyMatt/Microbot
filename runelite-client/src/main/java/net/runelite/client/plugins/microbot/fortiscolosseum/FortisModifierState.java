package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

import java.util.ArrayList;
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
        ModifierTier tier;
        String reason;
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
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Unknown modifier");
        }

        FortisModifierState state = current != null ? current : EMPTY;
        String lower = offerText.toLowerCase(Locale.ROOT);
        int offeredTier = parseOfferedTier(lower);

        if (lower.contains("bees"))
        {
            return new ModifierAdvice(ModifierTier.AVOID, "Constant 2x2 swarm");
        }
        if (lower.contains("quartet"))
        {
            return new ModifierAdvice(ModifierTier.AVOID, "Extra Frem slows start");
        }
        if (lower.contains("totemic"))
        {
            return new ModifierAdvice(ModifierTier.AVOID, "Heals NPCs & Sol");
        }
        if (lower.contains("red flag"))
        {
            return new ModifierAdvice(ModifierTier.AVOID, "Minotaurs chase around pillar");
        }
        if (lower.contains("dynamic duo"))
        {
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Double Shockwave spawns");
        }
        if (lower.contains("blasphemy"))
        {
            return new ModifierAdvice(ModifierTier.RECOMMENDED, "Only punishes mistakes");
        }
        if (lower.contains("frailty"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.frailty + 1;
            if (nextTier >= 3)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "-40% max HP");
            }
            return new ModifierAdvice(ModifierTier.RECOMMENDED, "Manageable HP reduction");
        }
        if (lower.contains("myopia"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.myopia + 1;
            if (nextTier >= 3)
            {
                return new ModifierAdvice(ModifierTier.SITUATIONAL, "-6 range (watch tile B)");
            }
            return new ModifierAdvice(ModifierTier.RECOMMENDED, "Safe on NW pillar");
        }
        if (lower.contains("relentless"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.relentless + 1;
            if (nextTier <= 1)
            {
                return new ModifierAdvice(ModifierTier.RECOMMENDED, "Free if prayed");
            }
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Punishes missed flicks");
        }
        if (lower.contains("mantimayhem"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.mantimayhem + 1;
            if (nextTier >= 3)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "Randomizes Manticore orbs");
            }
            if (nextTier == 2)
            {
                return hasVenomImmunityOrCure
                        ? new ModifierAdvice(ModifierTier.RECOMMENDED, "Serp/Nox blocks venom")
                        : new ModifierAdvice(ModifierTier.SITUATIONAL, "Venoms on mistake");
            }
            return new ModifierAdvice(ModifierTier.RECOMMENDED, "Double orbs, same flick");
        }
        if (lower.contains("doom"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.doom + 1;
            if (nextTier >= 3)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "5 hits = instant death");
            }
            if (nextTier == 2)
            {
                return state.volatility > 0
                        ? new ModifierAdvice(ModifierTier.AVOID, "Risky with Volatility")
                        : new ModifierAdvice(ModifierTier.SITUATIONAL, "10-stack cap");
            }
            return state.volatility > 0
                    ? new ModifierAdvice(ModifierTier.SITUATIONAL, "Watch Volatility blasts")
                    : new ModifierAdvice(ModifierTier.RECOMMENDED, "15-stack cap");
        }
        if (lower.contains("volatility"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.volatility + 1;
            if (state.doom > 0 && nextTier <= 2)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "Adds Doom stacks");
            }
            if (nextTier >= 3 && state.reentry < 2)
            {
                return new ModifierAdvice(ModifierTier.RECOMMENDED, "Temp sand only");
            }
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Step back on NPC death");
        }
        if (lower.contains("solarflare"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.solarflare + 1;
            if (nextTier >= 3)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "Fast orb disables prayer");
            }
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Watch corner orb path");
        }
        if (lower.contains("reentry"))
        {
            int nextTier = offeredTier > 0 ? offeredTier : state.reentry + 1;
            if (nextTier >= 2)
            {
                return new ModifierAdvice(ModifierTier.AVOID, "Permanent molten sand");
            }
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Temp Javelin sand");
        }
        if (lower.contains("toxicity"))
        {
            return new ModifierAdvice(ModifierTier.SITUATIONAL, "Minor drain over time");
        }

        return new ModifierAdvice(ModifierTier.SITUATIONAL, "Evaluate vs alternatives");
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
