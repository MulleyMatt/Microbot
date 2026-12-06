package net.runelite.client.plugins.microbot.ardyknight;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;

/**
 * Common thieving foods for Bank and Grand Exchange supply filtering.
 */
@Getter
@RequiredArgsConstructor
public enum ArdyKnightFood
{
    MONKFISH(ItemID.MONKFISH, "Monkfish", "Eat"),
    SHARK(ItemID.SHARK, "Shark", "Eat"),
    KARAMBWAN(ItemID.TBWT_COOKED_KARAMBWAN, "Cooked karambwan", "Eat"),
    JUG_OF_WINE(ItemID.JUG_WINE, "Jug of wine", "Drink"),
    CAKE(ItemID.CAKE, "Cake", "Eat"),
    CHOCOLATE_CAKE(ItemID.CHOCOLATE_CAKE, "Chocolate cake", "Eat"),
    LOBSTER(ItemID.LOBSTER, "Lobster", "Eat"),
    SWORDFISH(ItemID.SWORDFISH, "Swordfish", "Eat"),
    MANTA_RAY(ItemID.MANTARAY, "Manta ray", "Eat"),
    DARK_CRAB(ItemID.DARK_CRAB, "Dark crab", "Eat"),
    ANGLERFISH(ItemID.ANGLERFISH, "Anglerfish", "Eat"),
    SUMMER_PIE(ItemID.SUMMER_PIE, "Summer pie", "Eat");

    private final int itemId;
    private final String displayName;
    private final String action;

    @Override
    public String toString()
    {
        return displayName;
    }
}
