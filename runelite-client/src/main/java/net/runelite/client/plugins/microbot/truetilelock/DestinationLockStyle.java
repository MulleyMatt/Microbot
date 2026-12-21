package net.runelite.client.plugins.microbot.truetilelock;

public enum DestinationLockStyle
{
    CORNER_BRACKETS("Corner Brackets"),
    DOUBLE_BORDER("Double Border"),
    STANDARD("Standard");

    private final String name;

    DestinationLockStyle(String name)
    {
        this.name = name;
    }

    @Override
    public String toString()
    {
        return name;
    }
}
