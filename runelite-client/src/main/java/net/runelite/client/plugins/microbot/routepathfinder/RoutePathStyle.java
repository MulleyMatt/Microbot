package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RoutePathStyle
{
    TILES("Tiles"),
    LINES("Lines"),
    TILES_AND_LINES("Tiles + Line");

    private final String label;

    @Override
    public String toString()
    {
        return label;
    }
}
