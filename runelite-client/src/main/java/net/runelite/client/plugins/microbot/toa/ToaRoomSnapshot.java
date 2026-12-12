package net.runelite.client.plugins.microbot.toa;

import lombok.Builder;
import lombok.Value;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

import java.awt.Color;
import java.util.Collections;
import java.util.List;

/**
 * Immutable snapshot produced by the active {@link net.runelite.client.plugins.microbot.toa.rooms.ToaRoomHandler}
 * on each client tick/event for overlays, prayer assists, and gear switching.
 */
@Value
@Builder
public class ToaRoomSnapshot
{
    public enum TileKind
    {
        SAFE,
        DANGER,
        PUZZLE,
        GUIDE
    }

    @Value
    public static class TileHighlight
    {
        LocalPoint localPoint;
        WorldPoint worldPoint;
        Color color;
        String label;
        TileKind kind;
    }

    @Value
    public static class NpcHighlight
    {
        NPC npc;
        Color color;
        String label;
        boolean drawOutline;
        int radiusTiles;
    }

    ToaRoom room;
    String phaseLabel;
    String instruction;
    boolean combatActive;
    Prayer requiredOverhead;
    Prayer upcomingOverhead;
    int upcomingOverheadTicks;
    boolean forcePrayerReset;
    ToaCombatStyle recommendedGearStyle;
    boolean useKephriMeleeOverride;
    @Builder.Default
    List<TileHighlight> tileHighlights = Collections.emptyList();
    @Builder.Default
    List<NpcHighlight> npcHighlights = Collections.emptyList();
    String urgentAlertText;
    Color urgentAlertColor;
    boolean triggerSoundAlert;
    @Builder.Default
    List<String> hudLines = Collections.emptyList();

    public static ToaRoomSnapshot empty(ToaRoom room)
    {
        return ToaRoomSnapshot.builder()
                .room(room)
                .phaseLabel(room != null ? room.getDisplayName() : "Outside ToA")
                .instruction(room != null && room.isInsideRaid() ? "Ready" : "Enter Tombs of Amascut")
                .build();
    }
}
