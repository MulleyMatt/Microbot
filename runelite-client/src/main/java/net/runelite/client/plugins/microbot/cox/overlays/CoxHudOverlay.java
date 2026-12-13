package net.runelite.client.plugins.microbot.cox.overlays;

import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxPlugin;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.cox.CoxSupplyCalculator;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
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
 * HUD status panel showing active Chambers of Xeric room, Raid Mode, Olm cycle/head state,
 * prayer/gear/humanizer status, in-raid prep checklist, and missing supplies in the Bank/GE.
 */
public class CoxHudOverlay extends OverlayPanel
{
    private final CoxPlugin plugin;
    private final CoxConfig config;

    @Inject
    public CoxHudOverlay(CoxPlugin plugin, CoxConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.MED);
        panelComponent.setPreferredSize(new Dimension(245, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }

        CoxRoom room = plugin.getActiveRoom();
        boolean inCox = room != null;
        if (!inCox && !plugin.isBankOrGeOpen())
        {
            return null;
        }

        panelComponent.getChildren().clear();

        CoxRoomSnapshot snap = plugin.getCurrentSnapshot();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Chambers of Xeric Helper")
                .color(new Color(120, 225, 165))
                .build());

        if (inCox)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Room")
                    .right(snap.getPhaseLabel() != null ? snap.getPhaseLabel() : room.getDisplayName())
                    .rightColor(Color.WHITE)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Mode")
                    .right(config.raidMode().getDisplayName())
                    .rightColor(config.raidMode().isChallengeMode() ? Color.ORANGE : Color.CYAN)
                    .build());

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

            HelperHumanizationProfile profile = config.humanizationProfile();
            String humanLabel = (profile == null || !profile.isEnabled())
                    ? "Off (Instant)"
                    : profile.getDisplayName() + String.format(" (%.2fx)",
                    plugin.getHumanizer().getCore().getCombinedSpeedMultiplier(profile));
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Humanizer")
                    .right(humanLabel)
                    .rightColor(profile != null && profile.isEnabled() ? Color.CYAN : Color.LIGHT_GRAY)
                    .build());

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

            if (room.isPrepRoom())
            {
                CoxSupplyCalculator.InRaidPrepStatus prep = plugin.getCachedInRaidPrepStatus();
                if (prep != null)
                {
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left("Prep Aid / Revit")
                            .right(prep.getAidCarried() + "/" + prep.getAidTarget()
                                    + " | " + prep.getRevitCarried() + "/" + prep.getRevitTarget())
                            .rightColor(prep.getAidCarried() >= prep.getAidTarget()
                                    && prep.getRevitCarried() >= prep.getRevitTarget() ? Color.GREEN : Color.YELLOW)
                            .build());
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left("Prep Ovl / Enh")
                            .right(prep.getOverloadCarried() + "/" + prep.getOverloadTarget()
                                    + " | " + prep.getEnhanceCarried() + "/" + prep.getEnhanceTarget())
                            .rightColor(prep.getOverloadCarried() >= prep.getOverloadTarget()
                                    && prep.getEnhanceCarried() >= prep.getEnhanceTarget() ? Color.GREEN : Color.YELLOW)
                            .build());
                }
            }

            if (plugin.isGearSwitchBlockedWarning())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("2H Switch Blocked: Inv Full!")
                        .leftColor(Color.RED)
                        .build());
            }
        }
        else
        {
            List<CoxSupplyCalculator.SupplyStatus> statuses = plugin.getCachedSupplyStatuses();
            int missingCount = 0;
            for (CoxSupplyCalculator.SupplyStatus status : statuses)
            {
                int missing = status.getMissingFromInventory();
                if (missing > 0)
                {
                    missingCount++;
                    if (missingCount <= 10)
                    {
                        panelComponent.getChildren().add(LineComponent.builder()
                                .left(status.getRequirement().getDisplayName())
                                .right("-" + missing)
                                .rightColor(status.getMissingFromTotalOwned() > 0 ? Color.RED : Color.YELLOW)
                                .build());
                    }
                }
            }
            if (missingCount == 0)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Supplies Ready")
                        .right("OK")
                        .rightColor(Color.GREEN)
                        .build());
            }
            else if (missingCount > 10)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("+" + (missingCount - 10) + " more missing...")
                        .leftColor(Color.ORANGE)
                        .build());
            }
        }

        return super.render(graphics);
    }

    private static String formatPrayerName(String name)
    {
        if (name.contains("MAGIC"))
        {
            return "Protect Magic";
        }
        if (name.contains("MISSILES"))
        {
            return "Protect Range";
        }
        if (name.contains("MELEE"))
        {
            return "Protect Melee";
        }
        if (name.contains("REDEMPTION"))
        {
            return "Redemption";
        }
        return name;
    }
}
