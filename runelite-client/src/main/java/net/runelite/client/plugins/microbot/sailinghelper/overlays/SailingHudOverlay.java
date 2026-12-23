package net.runelite.client.plugins.microbot.sailinghelper.overlays;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.plugins.microbot.sailinghelper.SailingCourierAdvisor;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperConfig;
import net.runelite.client.plugins.microbot.sailinghelper.SailingHelperPlugin;
import net.runelite.client.plugins.microbot.sailinghelper.SailingJubblyJiveAutoClicker;
import net.runelite.client.plugins.microbot.sailinghelper.SailingRouteSolver;
import net.runelite.client.plugins.microbot.sailinghelper.SailingRouteStep;
import net.runelite.client.plugins.microbot.sailinghelper.SailingSnapshot;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialRoutes;
import net.runelite.client.plugins.microbot.sailinghelper.SailingTrialTracker;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * HUD status panel showing Phase 1-5 progress, XP/hr, active step instructions,
 * phase checklist, live Courier/Trial stats, safety warnings, and missing supplies.
 */
public class SailingHudOverlay extends OverlayPanel
{
    private static final Color HEADER_COLOR = new Color(64, 210, 255);
    private static final Color STEP_COLOR = new Color(255, 220, 90);
    private static final Color DONE_COLOR = new Color(90, 235, 130);
    private static final Color PENDING_COLOR = new Color(215, 220, 225);
    private static final Color WARNING_COLOR = new Color(255, 95, 85);
    private static final Color MUTED_COLOR = new Color(175, 185, 195);

    private final Client client;
    private final SailingHelperPlugin plugin;
    private final SailingHelperConfig config;

    @Inject
    public SailingHudOverlay(Client client, SailingHelperPlugin plugin, SailingHelperConfig config)
    {
        super(plugin);
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_RIGHT);
        setPriority(OverlayPriority.HIGH);
        panelComponent.setPreferredSize(new Dimension(285, 0));
    }

    public static boolean shouldUseCompactTrialHud(SailingTrialTracker.TrialState trial, boolean compactEnabled)
    {
        return trial != null && compactEnabled;
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (config == null || !config.showHudOverlay() || client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }

        panelComponent.getChildren().clear();

        SailingSnapshot snap = plugin.getCurrentSnapshot();
        SailingRouteSolver.RouteAdvice advice = plugin.getCurrentAdvice();
        if (snap == null || advice == null)
        {
            return null;
        }

        SailingRouteStep step = advice.getStep();
        SailingTrialTracker.TrialState trial = plugin.getTrialTracker().getCurrentTrial();
        if (shouldUseCompactTrialHud(trial, config.compactTrialHud()))
        {
            panelComponent.setPreferredSize(new Dimension(245, 0));
            renderCompactTrialHud(snap, trial);
            return super.render(graphics);
        }

        panelComponent.setPreferredSize(new Dimension(285, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Sailing 1-62 Helper (Phase " + step.getPhaseNumber() + "/5)")
                .color(HEADER_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Sailing: " + snap.getSailingLevel() + " -> " + step.getNextLevelTarget()
                        + " (Con " + snap.getConstructionLevel() + ")")
                .right(formatXpPerHour())
                .leftColor(Color.WHITE)
                .rightColor(DONE_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left(step.getPhaseTitle())
                .right(step.getXpRateHint())
                .leftColor(MUTED_COLOR)
                .rightColor(MUTED_COLOR)
                .build());

        // Urgent warnings & wind gust
        if (plugin.isNeedsSailTrim() && !config.autoTrimSails())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("WIND GUST: Click Sails to Trim!")
                    .leftColor(Color.CYAN)
                    .build());
        }
        for (String warning : advice.getWarnings())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("! " + warning)
                    .leftColor(WARNING_COLOR)
                    .build());
        }

        // Active Step + Sub-tips
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Now: " + advice.getActionInstruction())
                .leftColor(STEP_COLOR)
                .build());

        for (String tip : advice.getSubTips())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(" - " + tip)
                    .leftColor(PENDING_COLOR)
                    .build());
        }

        // Live Barracuda Trial or Courier Status
        if (trial != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Trial: " + trial.getLocation().getTitle() + " (" + trial.getRank().name() + ")")
                    .right(formatSeconds(trial.getCurrentTimeSeconds()) + "/" + formatSeconds(trial.getGoalTimeSeconds()))
                    .leftColor(Color.CYAN)
                    .rightColor(Color.WHITE)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Obj " + trial.getCollectedPrimary() + "/" + trial.getTotalPrimary()
                            + " | Crates " + trial.getCollectedCrates() + "/" + trial.getTotalCrates())
                    .right(snap.getMaxWindCharges() > 0
                            ? "Motes " + snap.getWindCharges() + "/" + snap.getMaxWindCharges()
                            : (trial.isHasRum() ? "Has Rum" : (trial.isHasToads() ? "Toads " + trial.getToadCount() : "")))
                    .leftColor(PENDING_COLOR)
                    .rightColor(Color.MAGENTA)
                    .build());

            if (trial.getLocation() == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE)
            {
                addJubblySegmentAndParLine(trial);

                boolean autoEnabled = config.autoClickJubblyFlagsAndToads();
                String statusText = resolveJubblyAutoStatus(autoEnabled, trial.getToadCount(), plugin.getLastInRangeJubblyTarget());
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Toads: " + trial.getToadCount() + (autoEnabled ? " (Auto ON)" : " (Auto OFF)"))
                        .right(statusText)
                        .leftColor(autoEnabled ? DONE_COLOR : MUTED_COLOR)
                        .rightColor(autoEnabled && plugin.getLastInRangeJubblyTarget() != null ? STEP_COLOR : PENDING_COLOR)
                        .build());
            }
        }
        else if (!plugin.getActiveCourierTasks().isEmpty())
        {
            List<SailingCourierAdvisor.ActiveCourierTask> tasks = plugin.getActiveCourierTasks();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Active Courier Tasks (" + tasks.size() + "):")
                    .leftColor(HEADER_COLOR)
                    .build());
            for (SailingCourierAdvisor.ActiveCourierTask t : tasks)
            {
                String tag = t.isRetrieval() ? "[2x] " : "";
                String route = t.getData().getCargoLocation().getName() + " -> " + t.getData().getDeliveryLocation().getName();
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(" " + tag + route)
                        .right(t.getDelivered() + "/" + t.getData().getCargoAmount())
                        .leftColor(t.isRetrieval() ? STEP_COLOR : PENDING_COLOR)
                        .rightColor(DONE_COLOR)
                        .build());
            }
        }

        // Phase Checklist
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase " + step.getPhaseNumber() + " Checklist:")
                .leftColor(HEADER_COLOR)
                .build());
        for (SailingRouteSolver.ChecklistItem item : advice.getChecklist())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left((item.isDone() ? "[v] " : "[ ] ") + item.getLabel())
                    .leftColor(item.isDone() ? DONE_COLOR : PENDING_COLOR)
                    .build());
        }

        // Missing Supplies
        List<String> missing = plugin.getMissingSupplyLines();
        if (missing != null && !missing.isEmpty())
        {
            String scopeLabel = config.supplyFilterScope() == SailingHelperConfig.SupplyFilterScope.ALL_REMAINING_1_62
                    ? "All Remaining Supplies:"
                    : "Milestone Supplies (Missing):";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(scopeLabel)
                    .leftColor(HEADER_COLOR)
                    .build());
            int maxShown = Math.min(missing.size(), 6);
            for (int i = 0; i < maxShown; i++)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(" - " + missing.get(i))
                        .leftColor(Color.ORANGE)
                        .build());
            }
            if (missing.size() > maxShown)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(" +" + (missing.size() - maxShown) + " more (use Bank/GE filter)")
                        .leftColor(MUTED_COLOR)
                        .build());
            }
        }

        return super.render(graphics);
    }

    private void renderCompactTrialHud(SailingSnapshot snap, SailingTrialTracker.TrialState trial)
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text(trial.getLocation().getTitle() + " (" + trial.getRank().name() + ")")
                .color(HEADER_COLOR)
                .build());

        if (plugin.isNeedsSailTrim() && !config.autoTrimSails())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("WIND GUST: Click Sails to Trim!")
                    .leftColor(Color.CYAN)
                    .build());
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Obj " + trial.getCollectedPrimary() + "/" + trial.getTotalPrimary()
                        + " | Crates " + trial.getCollectedCrates() + "/" + trial.getTotalCrates())
                .right(snap.getMaxWindCharges() > 0
                        ? "Motes " + snap.getWindCharges() + "/" + snap.getMaxWindCharges()
                        : (trial.isHasRum() ? "Has Rum" : (trial.isHasToads() ? "Toads " + trial.getToadCount() : "")))
                .leftColor(PENDING_COLOR)
                .rightColor(Color.MAGENTA)
                .build());

        if (trial.getLocation() == SailingTrialRoutes.TrialLocation.JUBBLY_JIVE)
        {
            addJubblySegmentAndParLine(trial);

            boolean autoEnabled = config.autoClickJubblyFlagsAndToads();
            String statusText;
            Color statusColor;
            if (plugin.getTrialTracker().isInFinalSprintBoostZone())
            {
                statusText = "SPRINT BOOST";
                statusColor = Color.MAGENTA;
            }
            else if (autoEnabled)
            {
                statusText = resolveJubblyAutoStatus(true, trial.getToadCount(), plugin.getLastInRangeJubblyTarget());
                statusColor = plugin.getLastInRangeJubblyTarget() != null ? STEP_COLOR : PENDING_COLOR;
            }
            else
            {
                SailingTrialRoutes.ToadFlagColor nextColor = plugin.getTrialTracker().getNextToadFlagColor();
                if (nextColor != null)
                {
                    statusText = "Next: " + nextColor.getDisplayName();
                    statusColor = STEP_COLOR;
                }
                else
                {
                    statusText = "Need Toads";
                    statusColor = MUTED_COLOR;
                }
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Toads: " + trial.getToadCount() + (autoEnabled ? " (Auto)" : " (Manual)"))
                    .right(statusText)
                    .leftColor(autoEnabled ? DONE_COLOR : MUTED_COLOR)
                    .rightColor(statusColor)
                    .build());
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Time " + formatSeconds(trial.getCurrentTimeSeconds()) + "/" + formatSeconds(trial.getGoalTimeSeconds()))
                .right(formatXpPerHour())
                .leftColor(Color.WHITE)
                .rightColor(DONE_COLOR)
                .build());
    }

    private void addJubblySegmentAndParLine(SailingTrialTracker.TrialState trial)
    {
        SailingTrialRoutes.RouteSegment segment = plugin.getTrialTracker().getCurrentRouteSegment();
        SailingTrialRoutes.ParCheckpoint par = plugin.getTrialTracker().getNextParCheckpoint();
        if (segment == null || segment == SailingTrialRoutes.RouteSegment.DEFAULT)
        {
            return;
        }
        Color lc = segment.getLineColor();
        Color segColor = new Color(lc.getRed(), lc.getGreen(), lc.getBlue());
        String parText = par != null
                ? "Par " + par.getLabel() + " " + formatSeconds(par.getParTimeSeconds())
                : "";
        Color parColor = PENDING_COLOR;
        if (par != null)
        {
            int delta = trial.getCurrentTimeSeconds() - par.getParTimeSeconds();
            parColor = delta <= 0 ? DONE_COLOR : (delta <= 10 ? STEP_COLOR : WARNING_COLOR);
        }
        panelComponent.getChildren().add(LineComponent.builder()
                .left(segment.getDisplayName())
                .right(parText)
                .leftColor(segColor)
                .rightColor(parColor)
                .build());
    }

    private String formatXpPerHour()
    {
        Instant start = plugin.getSessionStartTime();
        int xp = plugin.getSessionXpGained();
        if (start == null || xp <= 0)
        {
            return "0 XP/hr";
        }
        long elapsedSeconds = Math.max(1L, Duration.between(start, Instant.now()).getSeconds());
        long xpPerHour = Math.round(xp * 3600.0 / elapsedSeconds);
        if (xpPerHour >= 1000)
        {
            return String.format("%.1fk XP/hr", xpPerHour / 1000.0);
        }
        return xpPerHour + " XP/hr";
    }

    private static String formatSeconds(int totalSeconds)
    {
        if (totalSeconds <= 0)
        {
            return "0:00";
        }
        return String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private static String resolveJubblyAutoStatus(
            boolean autoEnabled,
            int toadCount,
            SailingJubblyJiveAutoClicker.TargetDecision target)
    {
        if (autoEnabled && target != null)
        {
            if (target.getKind() == SailingJubblyJiveAutoClicker.TargetKind.COLLECT_TOADS)
            {
                return "COLLECTING";
            }
            if (target.getColor() != null)
            {
                return "THROWING " + target.getColor().getDisplayName().toUpperCase();
            }
        }
        return toadCount > 0 ? "Watching Flags" : "Need Toads";
    }
}
