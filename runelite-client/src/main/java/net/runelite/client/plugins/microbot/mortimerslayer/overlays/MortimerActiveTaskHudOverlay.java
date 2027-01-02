package net.runelite.client.plugins.microbot.mortimerslayer.overlays;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ActiveMortimerTask;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ItemCheckStatus;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.RequirementSeverity;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.SpecialItemCheckResult;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerConfig;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerPlugin;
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
 * Displays active Mortimer Slayer task details: remaining count, rolled modifier,
 * optimal location/method, AFK rating, Est. XP/hr, bracelet tip, and boss modifier warnings.
 */
public class MortimerActiveTaskHudOverlay extends OverlayPanel
{
    private static final Color HEADER_COLOR = new Color(255, 204, 80);
    private static final Color SUBTLE_COLOR = new Color(185, 190, 200);
    private static final Color WARN_COLOR = new Color(255, 170, 90);

    private final MortimerSlayerPlugin plugin;
    private final MortimerSlayerConfig config;

    @Inject
    public MortimerActiveTaskHudOverlay(MortimerSlayerPlugin plugin, MortimerSlayerConfig config)
    {
        super(plugin);
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.MED);
        panelComponent.setPreferredSize(new Dimension(235, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showActiveTaskHud())
        {
            return null;
        }
        MortimerStateSnapshot snapshot = plugin.getStateSnapshot();
        if (snapshot == null || snapshot.isChoiceInterfaceOpen() || snapshot.getActiveTask() == null)
        {
            return null;
        }

        ActiveMortimerTask active = snapshot.getActiveTask();
        EvaluatedTaskChoice eval = active.getEvaluation();
        if (eval == null)
        {
            return null;
        }

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Mortimer Task")
                .color(HEADER_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left(active.getTask().getDisplayName())
                .leftColor(Color.WHITE)
                .right(active.getRemaining() + " left")
                .rightColor(HEADER_COLOR)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Modifier:")
                .leftColor(SUBTLE_COLOR)
                .right(active.getModifier().formatShort())
                .rightColor(config.bestPickColor())
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Est. XP/hr:")
                .leftColor(SUBTLE_COLOR)
                .right(MortimerTaskEvaluator.formatXpRate(eval.getEffectiveXpPerHour()))
                .rightColor(Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Time left:")
                .leftColor(SUBTLE_COLOR)
                .right(MortimerTaskEvaluator.formatMinutes(eval.getEstimatedMinutes()))
                .rightColor(Color.WHITE)
                .build());

        AfkTier afk = eval.getPrimaryMethod().getAfkTier();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("AFK:")
                .leftColor(SUBTLE_COLOR)
                .right(afk.getLabel() + " (" + afk.getNote() + ")")
                .rightColor(afk.getColor())
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Method:")
                .leftColor(SUBTLE_COLOR)
                .right(eval.getPrimaryMethod().getMethodLabel())
                .rightColor(Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Location:")
                .leftColor(SUBTLE_COLOR)
                .right(eval.getPrimaryMethod().getLocation())
                .rightColor(Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Bracelet:")
                .leftColor(SUBTLE_COLOR)
                .right(eval.getEffectiveBracelet().getLabel())
                .rightColor(config.mostAfkColor())
                .build());

        if (config.showSpecialItemReminders() && active.getSpecialItemChecks() != null)
        {
            for (SpecialItemCheckResult check : active.getSpecialItemChecks())
            {
                boolean required = check.getRequirement().getSeverity() == RequirementSeverity.REQUIRED;
                Color statusColor;
                if (check.getStatus() == ItemCheckStatus.SATISFIED)
                {
                    statusColor = config.bestPickColor();
                }
                else if (check.getStatus() == ItemCheckStatus.IN_INVENTORY_NEEDS_EQUIP)
                {
                    statusColor = WARN_COLOR;
                }
                else if (required)
                {
                    statusColor = config.blockWarningColor();
                }
                else
                {
                    statusColor = WARN_COLOR;
                }

                String prefix = required ? "Need (" : "Tip (";
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(prefix + check.getStatusBadge() + "):")
                        .leftColor(statusColor)
                        .right(check.getRequirement().getDisplayLabel())
                        .rightColor(statusColor)
                        .build());

                String detailNote = check.getRequirement().getDetailNote();
                if (check.getStatus() != ItemCheckStatus.SATISFIED && detailNote != null && !detailNote.isEmpty())
                {
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left(detailNote)
                            .leftColor(SUBTLE_COLOR)
                            .build());
                }
            }
        }

        if (eval.getBossModifierTip() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(eval.getBossModifierTip())
                    .leftColor(WARN_COLOR)
                    .build());
        }

        return super.render(graphics);
    }
}
