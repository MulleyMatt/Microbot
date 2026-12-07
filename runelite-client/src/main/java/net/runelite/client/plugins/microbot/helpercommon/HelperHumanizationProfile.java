package net.runelite.client.plugins.microbot.helpercommon;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Shared humanization profile controlling natural mouse movement, tab switching,
 * reaction timing curves, fatigue/warm-up modulation, and subtle imperfections
 * across helper plugins.
 */
@Getter
@RequiredArgsConstructor
public enum HelperHumanizationProfile
{
    OFF("Off (Instant)"),
    FAST("Fast"),
    BALANCED("Balanced"),
    CAREFUL("Careful (Relaxed)");

    private final String displayName;

    public boolean isEnabled()
    {
        return this != OFF;
    }

    @Override
    public String toString()
    {
        return displayName;
    }
}
