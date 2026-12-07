package net.runelite.client.plugins.microbot.sailinghelper;

import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.client.util.Text;

import java.util.Locale;

/**
 * Pure menu entry matching and swapping helpers for Sailing 1-62 Helper.
 */
public final class SailingMenuSwapper
{
    private SailingMenuSwapper()
    {
    }

    public static boolean swapIfApplicable(
            Menu menu,
            SailingRouteStep step,
            boolean needsSailTrim,
            boolean hasWindCharges)
    {
        if (menu == null)
        {
            return false;
        }
        MenuEntry[] entries = menu.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }

        int topIdx = entries.length - 1;
        int swapIdx = findSwapIndex(entries, step, needsSailTrim, hasWindCharges);
        if (swapIdx < 0 || swapIdx == topIdx)
        {
            return false;
        }

        MenuEntry targetEntry = entries[swapIdx];
        MenuEntry topEntry = entries[topIdx];
        entries[swapIdx] = topEntry;
        entries[topIdx] = targetEntry;

        if (targetEntry.getType() == MenuAction.CC_OP_LOW_PRIORITY)
        {
            targetEntry.setType(MenuAction.CC_OP);
        }
        if (topEntry.getType() == MenuAction.CC_OP_LOW_PRIORITY)
        {
            topEntry.setType(MenuAction.CC_OP);
        }

        menu.setMenuEntries(entries);
        return true;
    }

    /**
     * Returns the entry index to promote to top ({@code entries.length - 1}), or {@code -1} if none matches.
     */
    public static int findSwapIndex(
            MenuEntry[] entries,
            SailingRouteStep step,
            boolean needsSailTrim,
            boolean hasWindCharges)
    {
        if (entries == null || entries.length < 2)
        {
            return -1;
        }

        // Priority 1: Trim sails when wind gust is active
        if (needsSailTrim)
        {
            int idx = findOption(entries, null, "trim");
            if (idx >= 0)
            {
                return idx;
            }
        }

        // Priority 2: Wind Catcher activation or mote release
        int activateCatcher = findOptionForTarget(entries, "wind catcher", "activate");
        if (activateCatcher >= 0)
        {
            return activateCatcher;
        }
        if (hasWindCharges)
        {
            int releaseIdx = findOption(entries, null, "release-mote");
            if (releaseIdx >= 0)
            {
                return releaseIdx;
            }
        }

        if (step == null)
        {
            return -1;
        }

        // Priority 3: Step-specific NPC swaps
        if (step == SailingRouteStep.BUY_SKIFF)
        {
            int buyIdx = findOptionForTarget(entries, "junior jim", "buy-boat");
            if (buyIdx < 0)
            {
                buyIdx = findOptionForTarget(entries, "junior jim", "buy");
            }
            if (buyIdx >= 0)
            {
                return buyIdx;
            }
        }

        if (isShipyardBuildStep(step))
        {
            int customiseIdx = findOptionForTarget(entries, "junior jim", "customise");
            if (customiseIdx >= 0)
            {
                return customiseIdx;
            }
        }

        if (step == SailingRouteStep.JUBBLY_JIVE_SWORDFISH
                || step == SailingRouteStep.JUBBLY_JIVE_SHARK
                || step == SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62)
        {
            int recoverIdx = findOptionForTarget(entries, "soraya", "recover-boat");
            if (recoverIdx < 0)
            {
                recoverIdx = findOptionForTarget(entries, "soraya", "recover");
            }
            if (recoverIdx >= 0)
            {
                return recoverIdx;
            }
        }

        if (isTrialStep(step))
        {
            int quickStart = findTrialMasterOption(entries, "quick-start");
            if (quickStart >= 0)
            {
                return quickStart;
            }
            int startTrial = findTrialMasterOption(entries, "start-trial");
            if (startTrial >= 0)
            {
                return startTrial;
            }
        }

        return -1;
    }

    private static int findTrialMasterOption(MenuEntry[] entries, String optionPrefix)
    {
        int ralph = findOptionForTarget(entries, "ralph", optionPrefix);
        if (ralph >= 0)
        {
            return ralph;
        }
        return findOptionForTarget(entries, "gurtob", optionPrefix);
    }

    private static int findOptionForTarget(MenuEntry[] entries, String targetFragment, String optionPrefix)
    {
        return findOption(entries, targetFragment, optionPrefix);
    }

    private static int findOption(MenuEntry[] entries, String targetFragment, String optionPrefix)
    {
        for (int i = entries.length - 1; i >= 0; i--)
        {
            MenuEntry entry = entries[i];
            if (entry == null)
            {
                continue;
            }
            String option = cleanLower(entry.getOption());
            if (!option.startsWith(optionPrefix))
            {
                continue;
            }
            if (targetFragment != null)
            {
                String target = cleanLower(entry.getTarget());
                if (!target.contains(targetFragment))
                {
                    continue;
                }
            }
            return i;
        }
        return -1;
    }

    private static boolean isShipyardBuildStep(SailingRouteStep step)
    {
        return step == SailingRouteStep.UPGRADE_SKIFF_TRIAL_BASICS
                || step == SailingRouteStep.BUILD_WHIRLPOOL_KEG
                || step == SailingRouteStep.UPGRADE_SKIFF_JUBBLY_PREP
                || step == SailingRouteStep.BUILD_WIND_CATCHER;
    }

    private static boolean isTrialStep(SailingRouteStep step)
    {
        return step == SailingRouteStep.TEMPOR_TANTRUM_SWORDFISH
                || step == SailingRouteStep.TEMPOR_TANTRUM_SHARK
                || step == SailingRouteStep.TEMPOR_TANTRUM_MARLIN_30_40
                || step == SailingRouteStep.PUSH_TO_55_TEMPOR_MARLIN
                || step == SailingRouteStep.JUBBLY_JIVE_SWORDFISH
                || step == SailingRouteStep.JUBBLY_JIVE_SHARK
                || step == SailingRouteStep.JUBBLY_JIVE_MARLIN_TO_62;
    }

    private static String cleanLower(String text)
    {
        if (text == null)
        {
            return "";
        }
        return Text.removeTags(text).trim().toLowerCase(Locale.ROOT);
    }
}
