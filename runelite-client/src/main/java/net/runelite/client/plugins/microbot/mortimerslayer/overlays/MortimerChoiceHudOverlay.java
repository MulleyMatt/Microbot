package net.runelite.client.plugins.microbot.mortimerslayer.overlays;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerConfig;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerPlugin;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSpecialItemChecker;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerTaskEvaluator;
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
 * Side-by-side comparison HUD panel displayed while Mortimer's Slayer Task Choice window is open.
 */
public class MortimerChoiceHudOverlay extends OverlayPanel
{
    private static final Color HEADER_COLOR = new Color(255, 204, 80);
    private static final Color SUBTLE_COLOR = new Color(185, 190, 200);
    private static final Color WARN_COLOR = new Color(255, 170, 90);

    private final MortimerSlayerPlugin plugin;
    private final MortimerSlayerConfig config;

    @Inject
    public MortimerChoiceHudOverlay(MortimerSlayerPlugin plugin, MortimerSlayerConfig config)
    {
        super(plugin);
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.HIGH);
        panelComponent.setPreferredSize(new Dimension(255, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showChoiceComparisonHud())
        {
            return null;
        }
        MortimerStateSnapshot snapshot = plugin.getStateSnapshot();
        if (snapshot == null || !snapshot.isChoiceInterfaceOpen())
        {
            return null;
        }
        List<EvaluatedTaskChoice> choices = snapshot.getEvaluatedChoices();
        if (choices == null || choices.isEmpty())
        {
            return null;
        }

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Mortimer Task Advisor")
                .color(HEADER_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Goal:")
                .right(snapshot.getEffectiveGoal().getLabel())
                .rightColor(Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Progress:")
                .right(snapshot.getMortimerTasksCompleted() + " / " + MortimerTaskEvaluator.MILESTONE_THIRD_CHOICE)
                .rightColor(snapshot.getMortimerTasksCompleted() >= MortimerTaskEvaluator.MILESTONE_THIRD_CHOICE
                        ? config.bestPickColor() : HEADER_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left(MortimerTaskEvaluator.nextMilestoneText(snapshot.getMortimerTasksCompleted()))
                .leftColor(SUBTLE_COLOR)
                .build());

        if (snapshot.isRolledByPartner())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Partner rolled tasks")
                    .leftColor(config.mostAfkColor())
                    .build());
        }

        for (EvaluatedTaskChoice eval : choices)
        {
            String tag = buildRankTag(eval);
            Color tagColor = eval.isBestPick() ? config.bestPickColor()
                    : (eval.isMostAfk() && config.highlightMostAfkSeparately() ? config.mostAfkColor()
                    : (config.showBlockWarnings() && eval.getOffered().getTask().isRecommendedBlock()
                    ? config.blockWarningColor() : Color.WHITE));

            panelComponent.getChildren().add(LineComponent.builder()
                    .left(" ")
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left(eval.getOffered().getTask().getDisplayName())
                    .leftColor(tagColor)
                    .right(tag)
                    .rightColor(tagColor)
                    .build());

            String amtRange = eval.getEffectiveMin() + "-" + eval.getEffectiveMax();
            String modText = eval.getOffered().getModifier().formatShort();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(amtRange + " · " + modText)
                    .leftColor(SUBTLE_COLOR)
                    .right(MortimerTaskEvaluator.formatXpRate(eval.getEffectiveXpPerHour())
                            + " · " + MortimerTaskEvaluator.formatMinutes(eval.getEstimatedMinutes()))
                    .rightColor(Color.WHITE)
                    .build());

            AfkTier afk = eval.getPrimaryMethod().getAfkTier();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("AFK: " + afk.getLabel())
                    .leftColor(afk.getColor())
                    .right(eval.getEffectiveBracelet().getLabel())
                    .rightColor(SUBTLE_COLOR)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left(eval.getPrimaryMethod().getMethodLabel())
                    .leftColor(SUBTLE_COLOR)
                    .right(eval.getPrimaryMethod().getLocation())
                    .rightColor(SUBTLE_COLOR)
                    .build());

            if (eval.getBestAfkMethod() != null)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("AFK alt: " + eval.getBestAfkMethod().getMethodLabel())
                        .leftColor(eval.getBestAfkMethod().getAfkTier().getColor())
                        .right(eval.getBestAfkMethod().getAfkTier().getShortLabel())
                        .rightColor(eval.getBestAfkMethod().getAfkTier().getColor())
                        .build());
            }

            if (config.showSpecialItemReminders())
            {
                String needSummary = MortimerSpecialItemChecker.formatCompactRequiredSummary(eval.getOffered().getTask());
                if (needSummary != null)
                {
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left("Need:")
                            .leftColor(WARN_COLOR)
                            .right(needSummary)
                            .rightColor(WARN_COLOR)
                            .build());
                }
            }

            if (eval.getReason() != null && !eval.getReason().isEmpty())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(eval.getReason())
                        .leftColor(SUBTLE_COLOR)
                        .build());
            }

            if (eval.getBossModifierTip() != null)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(eval.getBossModifierTip())
                        .leftColor(WARN_COLOR)
                        .build());
            }
        }

        return super.render(graphics);
    }

    private String buildRankTag(EvaluatedTaskChoice eval)
    {
        if (eval.isBestPick() && eval.isMostAfk())
        {
            return "#1 BEST + AFK";
        }
        if (eval.isBestPick())
        {
            return "#1 BEST PICK";
        }
        if (eval.isMostAfk() && config.highlightMostAfkSeparately())
        {
            return "#" + eval.getRank() + " MOST AFK";
        }
        if (config.showBlockWarnings() && eval.getOffered().getTask().isRecommendedBlock())
        {
            return "#" + eval.getRank() + " BLOCK";
        }
        return "#" + eval.getRank();
    }
}
