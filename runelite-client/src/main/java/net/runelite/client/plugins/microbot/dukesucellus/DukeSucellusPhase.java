package net.runelite.client.plugins.microbot.dukesucellus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Encounter phase and guided poison-preparation step logic for Duke Sucellus.
 */
@Getter
@RequiredArgsConstructor
public enum DukeSucellusPhase
{
    IDLE("Idle"),
    PREP("Prep Phase"),
    WAKING_UP("Waking Up"),
    BATTLE("Combat"),
    FREEZING_GAZE("Freezing Gaze"),
    GAS_FLARE("Gas Flare"),
    ENRAGE("Enrage"),
    DEAD("Defeated");

    private final String displayName;

    @Getter
    @RequiredArgsConstructor
    public enum PrepStep
    {
        GRAB_TOOLS("Grab Pestle & Pickaxe"),
        PICK_ARDER("Pick Arder Mushrooms (West)"),
        PICK_MUSCA("Pick Musca Mushrooms (East)"),
        MINE_SALT("Mine Salax Salt (Center)"),
        GRIND_MUSHROOMS("Grind Mushrooms with Pestle"),
        FILL_VATS("Fill Fermentation Vats"),
        WAIT_FERMENT("Wait for Vats to Ferment"),
        COLLECT_POISON("Collect Arder-Musca Poison"),
        FEED_DUKE("Feed Poison to Duke Sucellus"),
        READY("Awakening Duke...");

        private final String displayName;
    }

    /**
     * Powder yielded per mushroom based on Herblore level: floor((level - 20) / 10), clamped [1..6].
     */
    public static int powderPerMushroom(int herbloreLevel)
    {
        return Math.max(1, Math.min(6, (herbloreLevel - 20) / 10));
    }

    /**
     * Salax salt yielded per harvest action based on Mining level.
     */
    public static int saltPerHarvest(int miningLevel)
    {
        if (miningLevel >= 80)
        {
            return 6;
        }
        if (miningLevel >= 75)
        {
            return 5;
        }
        if (miningLevel >= 70)
        {
            return 4;
        }
        return 3;
    }

    /**
     * Minimum mushrooms required to reach {@code missingPowder} at the given Herblore level.
     */
    public static int mushroomsNeededForPowder(int missingPowder, int herbloreLevel)
    {
        if (missingPowder <= 0)
        {
            return 0;
        }
        int perMush = powderPerMushroom(herbloreLevel);
        return (missingPowder + perMush - 1) / perMush;
    }

    /**
     * Pure helper: resolves the current recommended preparation step while Duke Sucellus is asleep.
     */
    public static PrepStep resolvePrepStep(
            int poisonsToWake,
            int poisonsFed,
            int poisonsInInv,
            int readyVats,
            int fermentingVats,
            int arderMushrooms,
            int arderPowder,
            int muscaMushrooms,
            int muscaPowder,
            int salaxSalt,
            boolean hasPestle,
            boolean hasPickaxe,
            int herbloreLevel)
    {
        int remainingToFeed = Math.max(0, poisonsToWake - Math.max(0, poisonsFed));
        if (remainingToFeed == 0)
        {
            return PrepStep.READY;
        }
        if (poisonsInInv >= remainingToFeed)
        {
            return PrepStep.FEED_DUKE;
        }
        if (readyVats > 0)
        {
            return PrepStep.COLLECT_POISON;
        }

        int remainingToBrew = Math.max(0, remainingToFeed - Math.max(0, poisonsInInv) - Math.max(0, fermentingVats));
        if (remainingToBrew == 0 && fermentingVats > 0)
        {
            return PrepStep.WAIT_FERMENT;
        }

        int neededEach = remainingToBrew * 6;
        if (arderPowder >= 6 && muscaPowder >= 6 && salaxSalt >= 6)
        {
            return PrepStep.FILL_VATS;
        }

        int perMush = powderPerMushroom(herbloreLevel);
        boolean enoughArderTotal = arderPowder + arderMushrooms * perMush >= neededEach;
        boolean enoughMuscaTotal = muscaPowder + muscaMushrooms * perMush >= neededEach;

        if (!hasPestle || (!hasPickaxe && salaxSalt < neededEach))
        {
            return PrepStep.GRAB_TOOLS;
        }
        if (!enoughArderTotal)
        {
            return PrepStep.PICK_ARDER;
        }
        if (!enoughMuscaTotal)
        {
            return PrepStep.PICK_MUSCA;
        }
        if (salaxSalt < neededEach)
        {
            return PrepStep.MINE_SALT;
        }
        if (arderPowder < neededEach || muscaPowder < neededEach)
        {
            return PrepStep.GRIND_MUSHROOMS;
        }
        return PrepStep.FILL_VATS;
    }
}
