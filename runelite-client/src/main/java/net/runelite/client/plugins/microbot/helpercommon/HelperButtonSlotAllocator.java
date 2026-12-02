package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.widgets.Widget;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Dynamically picks non-overlapping X coordinates for injected Bank header and
 * Grand Exchange search-bar buttons by scanning existing sibling widgets.
 */
public final class HelperButtonSlotAllocator
{
    public static final int BANK_PREFERRED_X = 380;
    public static final int BANK_BUTTON_SIZE = 25;
    public static final int BANK_STEP_X = 30;
    public static final int BANK_BUTTON_Y = 5;

    public static final int GE_PREFERRED_X = 455;
    public static final int GE_BUTTON_SIZE = 20;
    public static final int GE_STEP_X = 25;
    public static final int GE_BUTTON_Y = 0;

    public static final int DEFAULT_MIN_X = 80;
    public static final int DEFAULT_Y_TOLERANCE = 12;
    public static final int MAX_BUTTON_WIDTH = 100;
    private static final int PADDING_PX = 2;

    private HelperButtonSlotAllocator()
    {
    }

    /**
     * Allocates the rightmost non-overlapping X position for a 25x25 Bank header button.
     */
    public static int findBankButtonX(Widget bankUniverse, Widget... ownWidgets)
    {
        return findAvailableX(
                bankUniverse,
                BANK_PREFERRED_X,
                BANK_BUTTON_SIZE,
                BANK_STEP_X,
                BANK_BUTTON_Y,
                DEFAULT_Y_TOLERANCE,
                DEFAULT_MIN_X,
                ownWidgets
        );
    }

    /**
     * Allocates the rightmost non-overlapping X position for a 20x20 GE search-bar button.
     */
    public static int findGeButtonX(Widget mesLayer, Widget... ownWidgets)
    {
        return findAvailableX(
                mesLayer,
                GE_PREFERRED_X,
                GE_BUTTON_SIZE,
                GE_STEP_X,
                GE_BUTTON_Y,
                DEFAULT_Y_TOLERANCE,
                DEFAULT_MIN_X,
                ownWidgets
        );
    }

    /**
     * Scans {@code parent.getDynamicChildren()} for visible button-sized widgets on the target row
     * and returns the rightmost X slot starting at {@code preferredStartX} that avoids overlap.
     */
    public static int findAvailableX(
            Widget parent,
            int preferredStartX,
            int buttonWidth,
            int stepX,
            int targetY,
            int yTolerance,
            int minX,
            Widget... ownWidgets)
    {
        if (parent == null)
        {
            return preferredStartX;
        }

        Widget[] children = parent.getDynamicChildren();
        if (children == null || children.length == 0)
        {
            return preferredStartX;
        }

        List<int[]> occupiedRanges = new ArrayList<>();
        for (Widget child : children)
        {
            if (child == null || child.isHidden() || isOwnedWidget(child, ownWidgets))
            {
                continue;
            }
            int width = child.getOriginalWidth() > 0 ? child.getOriginalWidth() : child.getWidth();
            if (width <= 0 || width > MAX_BUTTON_WIDTH)
            {
                continue;
            }
            if (Math.abs(child.getOriginalY() - targetY) > yTolerance)
            {
                continue;
            }
            int childX = child.getOriginalX();
            occupiedRanges.add(new int[]{childX, childX + width});
        }

        return findAvailableX(occupiedRanges, preferredStartX, buttonWidth, stepX, minX);
    }

    /**
     * Pure interval-collision solver returning the first X slot {@code <= preferredStartX}
     * (stepping left by {@code stepX}) that does not intersect any occupied {@code [start, end]} range.
     */
    public static int findAvailableX(
            Collection<int[]> occupiedRanges,
            int preferredStartX,
            int buttonWidth,
            int stepX,
            int minX)
    {
        if (occupiedRanges == null || occupiedRanges.isEmpty() || stepX <= 0)
        {
            return preferredStartX;
        }

        for (int candidate = preferredStartX; candidate >= minX; candidate -= stepX)
        {
            if (!overlapsAny(candidate, buttonWidth, occupiedRanges))
            {
                return candidate;
            }
        }
        return preferredStartX;
    }

    private static boolean overlapsAny(int candidateX, int width, Collection<int[]> occupiedRanges)
    {
        int candStart = candidateX - PADDING_PX;
        int candEnd = candidateX + width + PADDING_PX;
        for (int[] range : occupiedRanges)
        {
            if (range == null || range.length < 2)
            {
                continue;
            }
            if (candStart < range[1] && candEnd > range[0])
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isOwnedWidget(Widget candidate, Widget... ownWidgets)
    {
        if (ownWidgets == null)
        {
            return false;
        }
        for (Widget own : ownWidgets)
        {
            if (own == candidate)
            {
                return true;
            }
        }
        return false;
    }
}
