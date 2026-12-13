package net.runelite.client.plugins.microbot.doom;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.awt.Color;

/**
 * Fight phases for the Doom of Mokhaiotl (Osto-Ayak) delve encounter.
 */
@Getter
@RequiredArgsConstructor
public enum DoomPhase
{
    IDLE("Idle / Lobby", new Color(180, 180, 180)),
    STANDARD("Standard", new Color(80, 210, 255)),
    MELEE_PUNISH("Melee Punish!", new Color(255, 85, 85)),
    SHIELD("Demonic Shield", new Color(175, 110, 255)),
    SHOCKWAVE_PREP("Shockwave Prep", new Color(255, 190, 60)),
    SHOCKWAVE_ACTIVE("Shockwave!", new Color(80, 255, 130)),
    BURROW_CAR("Burrow (Car)", new Color(255, 140, 40)),
    DELVE_COMPLETE("Delve Complete", new Color(120, 240, 140));

    private final String displayName;
    private final Color color;
}
