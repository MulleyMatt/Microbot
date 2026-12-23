package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RouteTeleportSource
{
    CARRIED("Carried"),
    BANK("Bank"),
    SPELLBOOK("Spellbook"),
    OTHER_SPELLBOOK("Other Book"),
    POH("POH"),
    ACCOUNT_UNLOCKED("Unlocked"),
    SHORTCUT("Shortcut"),
    NETWORK("Network");

    private final String label;

    @Override
    public String toString()
    {
        return label;
    }
}
