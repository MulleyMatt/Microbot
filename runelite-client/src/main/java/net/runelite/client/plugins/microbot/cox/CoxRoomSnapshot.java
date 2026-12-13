package net.runelite.client.plugins.microbot.cox;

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
 * Immutable snapshot produced by the active {@link net.runelite.client.plugins.microbot.cox.rooms.CoxRoomHandler}
 * on each client tick/event for overlays, prayer assists, thrall suppression, and gear switching.
 */
@Value
@Builder
public class CoxRoomSnapshot
{
    public enum TileKind
    {
        SAFE,
        DANGER,
        PUZZLE,
        HEAD_TURN,
        HEAL_POOL,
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

    CoxRoom room;
    String phaseLabel;
    String instruction;
    boolean combatActive;
    Prayer requiredOverhead;
    Prayer upcomingOverhead;
    int upcomingOverheadTicks;
    boolean forcePrayerReset;
    CoxCombatStyle recommendedGearStyle;
    boolean suppressThrall;
    @Builder.Default
    List<TileHighlight> tileHighlights = Collections.emptyList();
    @Builder.Default
    List<NpcHighlight> npcHighlights = Collections.emptyList();
    String urgentAlertText;
    Color urgentAlertColor;
    boolean triggerSoundAlert;
    @Builder.Default
    List<String> hudLines = Collections.emptyList();

    public static CoxRoomSnapshot empty(CoxRoom room)
    {
        return CoxRoomSnapshot.builder()
                .room(room)
                .phaseLabel(room != null ? room.getDisplayName() : "Outside CoX")
                .instruction(room != null && room.isInsideRaid() ? "Ready" : "Enter Chambers of Xeric")
                .build();
    }
}
