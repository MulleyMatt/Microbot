package net.runelite.client.plugins.microbot.madangel.overlays;

import net.runelite.client.plugins.microbot.madangel.MadAngelArenaSolver;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker;
import net.runelite.client.plugins.microbot.madangel.MadAngelConfig;
import net.runelite.client.plugins.microbot.madangel.MadAngelIds;
import net.runelite.client.plugins.microbot.madangel.MadAngelPlugin;
import net.runelite.client.plugins.microbot.madangel.MadAngelSupplyCalculator;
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
 * Compact HUD panel displaying progression step, variant/phase, 3-auto cadence, special timers,
 * punish buff banners, Auto-Retaliate & wall warnings, CA trackers, and prep checklist.
 */
public class MadAngelHudOverlay extends OverlayPanel
{
    private final MadAngelPlugin plugin;
    private final MadAngelConfig config;

    @Inject
    public MadAngelHudOverlay(MadAngelPlugin plugin, MadAngelConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.MED);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }
        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(235, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Mad Angel Helper")
                .color(new Color(255, 215, 90))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Step:")
                .right(plugin.getCurrentStep().getTitle())
                .rightColor(Color.WHITE)
                .build());

        // Prominent Auto-Retaliate warning
        if (config.warnAutoRetaliateOn() && plugin.isAutoRetaliateOn() && (plugin.isInCathedralRegion() || plugin.isFightActive()))
        {
            panelComponent.getChildren().add(TitleComponent.builder()
                    .text("AUTO-RETALIATE IS ON!")
                    .color(new Color(255, 70, 70))
                    .build());
        }

        if (plugin.isFightActive())
        {
            renderFightLines();
        }
        else
        {
            renderPrepLines();
        }

        return super.render(graphics);
    }

    private void renderFightLines()
    {
        MadAngelCombatTracker tracker = plugin.getCombatTracker();
        int tick = plugin.getTotalTicks();

        String variantText = tracker.getVariant() == MadAngelCombatTracker.BossVariant.QUEST
                ? "Quest (565 HP)"
                : "Post-Quest (755 HP)";
        String phaseText = tracker.isEnraged()
                ? "ENRAGED"
                : (tracker.isEnrageImminent() ? "Enrage <45%!" : "Normal");
        Color phaseColor = tracker.isEnraged()
                ? new Color(255, 85, 85)
                : (tracker.isEnrageImminent() ? Color.ORANGE : new Color(110, 235, 130));

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Variant:")
                .right(variantText)
                .build());
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(phaseText)
                .rightColor(phaseColor)
                .build());
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Autos to Spec:")
                .right(tracker.getAutosSinceLastSpecial() + "/" + MadAngelCombatTracker.AUTOS_PER_SPECIAL)
                .rightColor(tracker.getAutosSinceLastSpecial() >= 3 ? Color.ORANGE : Color.WHITE)
                .build());

        // Active special status
        switch (tracker.getActiveSpecial())
        {
            case SMITE:
                int smiteTicks = tracker.getTicksUntilNextSmiteStrike(tick, config.smiteParryTickOffset());
                int strikeNum = tracker.getSmiteStrikeIndex() + 1;
                int strikeTotal = Math.max(1, tracker.getSmiteStrikeTicks().size());
                String smiteLabel = smiteTicks <= 0 ? "PARRY NOW!" : "In " + smiteTicks + "t";
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Smite " + strikeNum + "/" + strikeTotal + ":")
                        .right(smiteLabel)
                        .rightColor(smiteTicks <= 1 ? new Color(100, 255, 160) : Color.CYAN)
                        .build());
                break;
            case SWEEP:
                int sweepTicks = tracker.getTicksUntilSweepHit(tick);
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Sweep " + tracker.getSweepCleaveIndex() + "/" + tracker.getSweepTotalCleaves() + ":")
                        .right(sweepTicks >= 0 ? sweepTicks + "t" : "Active")
                        .rightColor(Color.ORANGE)
                        .build());
                MadAngelArenaSolver.SweepZoneSolution zones = tracker.getCurrentSweepZones();
                if (config.showWallProximityWarning() && zones != null && zones.getInsideFootprintFallbackTile() != null)
                {
                    panelComponent.getChildren().add(TitleComponent.builder()
                            .text("WALL! USE INSIDE DODGE")
                            .color(new Color(255, 170, 50))
                            .build());
                }
                break;
            case BLAST:
                int blastTicks = tracker.getTicksUntilBlastImpact(tick);
                boolean onTile = MadAngelArenaSolver.isOnBlastBounceTile(plugin.getPlayerTemplateTile(), tracker.getBlastTargetTile());
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Blast " + tracker.getBlastBounceIndex() + "/3:")
                        .right(blastTicks >= 0 ? blastTicks + "t" + (onTile ? " (ON)" : " (OFF!)") : "Active")
                        .rightColor(onTile ? new Color(90, 240, 120) : new Color(255, 85, 85))
                        .build());
                break;
            default:
                break;
        }

        // Punish buff banners
        if (tracker.isSmiteMaxHitBuffActive(tick))
        {
            panelComponent.getChildren().add(TitleComponent.builder()
                    .text("SMITE MAX HIT - SPEC NOW!")
                    .color(new Color(120, 255, 255))
                    .build());
        }
        else if (tracker.isSweepPunishBuffActive(tick))
        {
            panelComponent.getChildren().add(TitleComponent.builder()
                    .text("SWEEP 100% ACC PUNISH!")
                    .color(new Color(120, 255, 140))
                    .build());
        }

        if (plugin.getMicroAssistController().isLastSwitchBlockedTwoHanded())
        {
            panelComponent.getChildren().add(TitleComponent.builder()
                    .text("INV FULL: 2H SWITCH BLOCKED")
                    .color(new Color(255, 120, 90))
                    .build());
        }

        if (config.showCaTrackers())
        {
            int elapsed = tracker.getSpeedRunnerSecondsElapsed(System.currentTimeMillis());
            String timeStr = String.format("%d:%02d", elapsed / 60, elapsed % 60);
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Dancing Queen:")
                    .right(tracker.getEnragedSweepPunishStreak() + "/" + MadAngelIds.DANCING_QUEEN_TARGET_STREAK)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Smite Fight:")
                    .right(tracker.getEnragedSmiteParryStreak() + "/" + MadAngelIds.SMITE_FIGHT_TARGET_STREAK)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Juggling Act:")
                    .right(String.valueOf(tracker.getEnragedBlastJuggleCount()))
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Perfect / 15-Kill:")
                    .right((tracker.isPerfectEligible() ? "OK" : "FAIL") + " / " + tracker.getSessionKillsWithoutLeavingArena())
                    .rightColor(tracker.isPerfectEligible() ? new Color(110, 235, 130) : new Color(255, 95, 95))
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("5-Kill Speed:")
                    .right(tracker.getSpeedRunnerKills() + "/5 (" + timeStr + ")")
                    .build());
        }
    }

    private void renderPrepLines()
    {
        MadAngelSupplyCalculator.PrepStage stage = plugin.getSupplyPrepStage();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Prep Stage:")
                .right(stage == MadAngelSupplyCalculator.PrepStage.AUCHRIE_BANK_CHEST ? "Bank Chest" : "Boss Supplies")
                .build());

        if (stage == MadAngelSupplyCalculator.PrepStage.AUCHRIE_BANK_CHEST)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("48 Con:")
                    .right(MadAngelSupplyCalculator.describeConstructionReadiness(
                            plugin.getRealConstructionLevel(), plugin.isHasCrystalSaw()))
                    .build());
        }

        List<MadAngelSupplyCalculator.SupplyStatus> statuses = plugin.getSupplyStatuses();
        int shown = 0;
        for (MadAngelSupplyCalculator.SupplyStatus status : statuses)
        {
            if (status.isReadyInInventory())
            {
                continue;
            }
            if (shown >= 6)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("...")
                        .right("More missing")
                        .build());
                break;
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(status.getRequirement().getDisplayName())
                    .right(status.getCarriedQuantity() + "/" + status.getRequirement().getSingleTripQuantity())
                    .rightColor(new Color(255, 120, 100))
                    .build());
            shown++;
        }
    }
}
