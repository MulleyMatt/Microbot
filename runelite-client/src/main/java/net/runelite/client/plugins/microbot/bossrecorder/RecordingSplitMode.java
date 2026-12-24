package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RecordingSplitMode
{
    PER_KILL_AND_CONTINUOUS_RAIDS("Per kill (continuous raids/waves)"),
    PER_KILL_STRICT("Per boss kill strictly"),
    CONTINUOUS_TRIP("Continuous per boss trip");

    private final String displayName;

    @Override
    public String toString()
    {
        return displayName;
    }
}
