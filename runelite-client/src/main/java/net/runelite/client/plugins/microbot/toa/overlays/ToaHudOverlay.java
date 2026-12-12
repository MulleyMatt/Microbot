package net.runelite.client.plugins.microbot.toa.overlays;

import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaPlugin;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;
import net.runelite.client.plugins.microbot.toa.ToaSupplyCalculator;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;

/**
 * HUD status panel showing active ToA room, Raid Level, phase instructions,
 * active prayer/gear/consumable status, and missing supplies in the Lobby/Bank.
 */
public class ToaHudOverlay extends OverlayPanel
{
    private final ToaPlugin plugin;
    private final ToaConfig config;

    @Inject
    public ToaHudOverlay(ToaPlugin plugin, ToaConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.MED);
        panelComponent.setPreferredSize(new Dimension(230, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }

        ToaRoom room = plugin.getActiveRoom();
        boolean inToa = room != null;
        if (!inToa && !plugin.isBankOrGeOpen())
        {
            return null;
        }

        panelComponent.getChildren().clear();

        ToaRoomSnapshot snap = plugin.getCurrentSnapshot();
        int raidLevel = plugin.getCachedRaidLevel();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Tombs of Amascut Helper")
                .color(new Color(235, 195, 70))
                .build());

        if (inToa)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Room")
                    .right(snap.getPhaseLabel() != null ? snap.getPhaseLabel() : room.getDisplayName())
                    .rightColor(Color.WHITE)
                    .build());

            if (raidLevel > 0)
            {
                Color tierColor = raidLevel >= 300 ? new Color(255, 100, 100)
                        : (raidLevel >= 150 ? Color.CYAN : Color.GREEN);
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Raid Level")
                        .right(String.valueOf(raidLevel))
                        .rightColor(tierColor)
                        .build());
            }

            if (snap.getRequiredOverhead() != null)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Prayer")
                        .right(formatPrayerName(snap.getRequiredOverhead().name()))
                        .rightColor(Color.GREEN)
                        .build());
            }

            if (snap.getRecommendedGearStyle() != null)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Gear")
                        .right(snap.getRecommendedGearStyle().name())
                        .rightColor(Color.YELLOW)
                        .build());
            }

            if (snap.getInstruction() != null && !snap.getInstruction().isEmpty())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(snap.getInstruction())
                        .leftColor(Color.LIGHT_GRAY)
                        .build());
            }

            for (String line : snap.getHudLines())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(line)
                        .leftColor(Color.CYAN)
                        .build());
            }

            if (plugin.isGearSwitchBlockedWarning())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("2H Switch Blocked: Inv Full!")
                        .leftColor(Color.RED)
                        .build());
            }
        }

        if (room == null || room == ToaRoom.LOBBY || plugin.isBankOrGeOpen())
        {
            List<ToaSupplyCalculator.SupplyStatus> statuses = plugin.getCachedSupplyStatuses();
            int shown = 0;
            for (ToaSupplyCalculator.SupplyStatus st : statuses)
            {
                if (!st.isReadyInInventory())
                {
                    if (shown == 0)
                    {
                        panelComponent.getChildren().add(LineComponent.builder()
                                .left("Missing Supplies:")
                                .leftColor(Color.ORANGE)
                                .build());
                    }
                    if (shown < 6)
                    {
                        panelComponent.getChildren().add(LineComponent.builder()
                                .left(" - " + st.getRequirement().getDisplayName())
                                .right(st.getCarriedQuantity() + "/" + st.getRequirement().getSingleRunQuantity())
                                .rightColor(st.getMissingFromTotalOwned() > 0 ? Color.RED : Color.YELLOW)
                                .build());
                    }
                    shown++;
                }
            }
            if (shown > 6)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(" ... and " + (shown - 6) + " more")
                        .leftColor(Color.LIGHT_GRAY)
                        .build());
            }
            else if (shown == 0 && !statuses.isEmpty())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Supplies: Ready!")
                        .leftColor(Color.GREEN)
                        .build());
            }
        }

        return super.render(graphics);
    }

    private static String formatPrayerName(String enumName)
    {
        if ("PROTECT_FROM_MAGIC".equals(enumName))
        {
            return "Protect Magic";
        }
        if ("PROTECT_FROM_MISSILES".equals(enumName))
        {
            return "Protect Range";
        }
        if ("PROTECT_FROM_MELEE".equals(enumName))
        {
            return "Protect Melee";
        }
        if ("REDEMPTION".equals(enumName))
        {
            return "Redemption";
        }
        return enumName;
    }
}
