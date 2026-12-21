package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RouteTeleportMode
{
    OWNED_AND_UNLOCKED("Owned + Bank + POH"),
    ALL_ACCOUNT_UNLOCKED("All Account Unlocked"),
    READY_NOW("Ready Now (Inv + Equip + POH)");

    private final String label;

    @Override
    public String toString()
    {
        return label;
    }
}
