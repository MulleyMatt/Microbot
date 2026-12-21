package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RouteTileCounter
{
    DISABLED("Disabled"),
    REMAINING("Remaining"),
    TRAVELLED("Travelled");

    private final String label;

    @Override
    public String toString()
    {
        return label;
    }
}
