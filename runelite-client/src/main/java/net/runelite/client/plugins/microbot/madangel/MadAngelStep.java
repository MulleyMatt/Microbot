package net.runelite.client.plugins.microbot.madangel;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Progression steps from supply preparation and Wyrmscraig unlockables through the Mad Angel fight.
 */
@Getter
@RequiredArgsConstructor
public enum MadAngelStep
{
    PREPARE_SUPPLIES("Prepare Supplies", "Withdraw or buy gear and combat supplies via Bank/GE filters."),
    BUILD_AUCHRIE_BANK_CHEST("Build Auchrie Bank Chest", "Bring Sunstone crystal, 2 Lead bars, 32 Mithril nails, 8 Mahogany planks, hammer, and saw (48 Con)."),
    TRAVEL_TO_ARDEAGLAIS("Travel to Ardeaglais", "Teleport via Ardeaglais scroll, Necklace of Passage, or Slayer ring."),
    MINE_CLIFF_SHORTCUT("Mine 54-Agil Cliff Shortcut", "Bring a pickaxe and mine the rocks SE of Ardeaglais cathedral."),
    ENTER_CATHEDRAL_ARENA("Enter Cathedral Arena", "Climb over the broken church pew inside Ardeaglais."),
    WAKE_MAD_ANGEL("Wake Mad Angel", "Left-click Wake on the dormant Mad Angel. Keep Auto-Retaliate OFF."),
    FIGHT_NORMAL_PHASE("Normal Phase", "Camp Protect from Melee. Parry Smite on tick 4, dodge Sweep opposite side, bounce Blast."),
    FIGHT_ENRAGED_PHASE("Enraged Phase (<45% HP)", "All 3 specials chain! Reset Magic off between triple Smite strikes and dodge 6 faster Sweeps."),
    LOOT_AND_RESET("Loot & Wait for Respawn", "Boss respawns in 26 ticks. Keep trip going for 15-kill or 5-in-10:00 CA.");

    private final String title;
    private final String guidance;
}
