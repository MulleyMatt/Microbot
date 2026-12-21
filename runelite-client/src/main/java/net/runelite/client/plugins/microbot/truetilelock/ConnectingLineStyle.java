package net.runelite.client.plugins.microbot.truetilelock;

public enum ConnectingLineStyle
{
    DASHED("Dashed"),
    SOLID("Solid");

    private final String name;

    ConnectingLineStyle(String name)
    {
        this.name = name;
    }

    @Override
    public String toString()
    {
        return name;
    }
}
