package net.runelite.client.plugins.microbot.leviathan.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.leviathan.LeviathanBankInterface;
import net.runelite.client.plugins.microbot.leviathan.LeviathanConfig;
import net.runelite.client.plugins.microbot.leviathan.LeviathanGrandExchangeInterface;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPhase;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPlugin;
import net.runelite.client.plugins.microbot.leviathan.LeviathanSupplyCalculator;
import net.runelite.client.plugins.microbot.leviathan.LeviathanVariant;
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
 * Context-aware HUD status panel for Leviathan Helper:
 * displays live fight mechanics inside The Scar arena,
 * and the trip supply checklist + spellbook check when at the Bank or Grand Exchange.
 */
public class LeviathanHudOverlay extends OverlayPanel
{
    private final Client client;
    private final LeviathanPlugin plugin;
    private final LeviathanConfig config;
    private final LeviathanSupplyCalculator supplyCalculator;
    private final LeviathanBankInterface bankInterface;
    private final LeviathanGrandExchangeInterface geInterface;

    @Inject
    public LeviathanHudOverlay(
            Client client,
            LeviathanPlugin plugin,
            LeviathanConfig config,
            LeviathanSupplyCalculator supplyCalculator,
            LeviathanBankInterface bankInterface,
            LeviathanGrandExchangeInterface geInterface)
    {
        super(plugin);
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.supplyCalculator = supplyCalculator;
        this.bankInterface = bankInterface;
        this.geInterface = geInterface;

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

        boolean inArena = plugin.isInLeviathanArena();
        boolean showSupplyPrep = !inArena && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());

        if (!inArena && !showSupplyPrep)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(255, 0));

        if (inArena)
        {
            renderFightHud();
        }
        else
        {
            renderSupplyPrepHud();
        }

        return super.render(graphics);
    }

    private void renderFightHud()
    {
        LeviathanVariant variant = plugin.getVariant();
        LeviathanPhase phase = plugin.getPhase();
        boolean enraged = plugin.isEnraged();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Leviathan (" + variant.getDisplayName() + ")")
                .color(enraged ? new Color(255, 75, 75) : new Color(0, 195, 255))
                .build());

        if (!plugin.isInActiveFight())
        {
            String statusText = plugin.isQuestExitReminder()
                    ? "Climb NE handholds -> Persten"
                    : "Ready (Weak: Ranged + Ancients)";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right(statusText)
                    .rightColor(plugin.isQuestExitReminder() ? Color.YELLOW : Color.GREEN)
                    .build());

            if (!supplyCalculator.isAncientSpellbookActive())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Spellbook:")
                        .right("Switch to Ancients!")
                        .rightColor(Color.RED)
                        .build());
            }

            if (config.showKillTimer() && !"--:--".equals(plugin.getFormattedFightDuration()))
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Last Kill:")
                        .right(plugin.getFormattedFightDuration())
                        .rightColor(Color.LIGHT_GRAY)
                        .build());
            }
            return;
        }

        int estHp = plugin.getEstimatedHp();
        String hpText = estHp >= 0
                ? "~" + estHp + " / " + variant.getMaxHp() + (enraged ? " (ENRAGE)" : "")
                : "? / " + variant.getMaxHp();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Boss HP:")
                .right(hpText)
                .rightColor(enraged ? Color.ORANGE : Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(phase.getDisplayName())
                .rightColor(phase == LeviathanPhase.STUNNED ? new Color(185, 95, 255) : Color.CYAN)
                .build());

        Prayer req = plugin.getRequiredOverheadPrayer();
        if (req != null)
        {
            boolean active = client.isPrayerActive(req);
            int queueSize = plugin.getOrderedOrbThreats().size();
            String label = prayerShortLabel(req) + (active ? " (ON)" : " (OFF!)")
                    + (queueSize > 1 ? " [Q:" + queueSize + "]" : "");
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(label)
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }

        if (phase == LeviathanPhase.STUNNED)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("STUNNED:")
                    .right("Attack Backside! (" + plugin.getStunTicksRemaining() + "t)")
                    .rightColor(new Color(200, 120, 255))
                    .build());
        }
        else if (phase == LeviathanPhase.SMOKE_BLAST)
        {
            int rocks = plugin.getSmokeBlastBoulderCount();
            boolean shielded = plugin.isPlayerShieldedFromSmokeBlast();
            String blastText = rocks + "/" + LeviathanPlugin.SMOKE_BLAST_TOTAL_ROCKS
                    + (shielded ? " SHIELDED" : " HIDE!");
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Smoke Blast:")
                    .right(blastText)
                    .rightColor(shielded ? Color.GREEN : (plugin.isSmokeBlastExplosionImminent() ? Color.RED : Color.ORANGE))
                    .build());
        }

        if (enraged || plugin.getPathfinderNpc() != null)
        {
            boolean inBuff = plugin.isPlayerInsidePathfinder();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Pathfinder:")
                    .right(plugin.getPathfinderNpc() == null ? "Spawning..." : (inBuff ? "IN BUFF" : "GET IN AURA!"))
                    .rightColor(inBuff ? Color.GREEN : Color.RED)
                    .build());
        }

        if (plugin.getPredictedNextSpecial() != LeviathanPhase.PredictedSpecial.UNKNOWN && !enraged)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Next Special:")
                    .right(plugin.getPredictedNextSpecial().getDisplayName())
                    .rightColor(Color.YELLOW)
                    .build());
        }

        if (!supplyCalculator.isAncientSpellbookActive())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Spellbook:")
                    .right("Not on Ancients!")
                    .rightColor(Color.ORANGE)
                    .build());
        }

        if (config.showKillTimer())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Timer:")
                    .right(plugin.getFormattedFightDuration())
                    .rightColor(Color.WHITE)
                    .build());
        }

        int prayerPts = client.getBoostedSkillLevel(Skill.PRAYER);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Micro-Assists:")
                .right(buildMicroAssistStatus(prayerPts))
                .rightColor(prayerPts <= config.lowPrayerThreshold() ? Color.ORANGE : new Color(160, 220, 255))
                .build());
    }

    private String buildMicroAssistStatus(int prayerPts)
    {
        String pray = config.autoSwitchPrayers() ? "AutoPray" : "ManualPray";
        String off = config.autoOffensivePrayer() ? "+Off" : "";
        String walk = config.shiftClickWalkHere() ? "+ShiftWalk" : "";
        return pray + off + walk + " (P:" + prayerPts + ")";
    }

    private void renderSupplyPrepHud()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Leviathan Supply Prep")
                .color(new Color(0, 210, 255))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Combat Style:")
                .right("Ranged + Ancients")
                .rightColor(new Color(100, 235, 160))
                .build());

        boolean ancients = supplyCalculator.isAncientSpellbookActive();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Spellbook:")
                .right(ancients ? "Ancient Magicks" : "Switch to Ancients!")
                .rightColor(ancients ? Color.GREEN : Color.RED)
                .build());

        List<LeviathanSupplyCalculator.SupplyStatus> statuses = supplyCalculator.evaluateSupplies();
        boolean atGe = geInterface.isAtGrandExchange();
        int missingCount = 0;

        for (LeviathanSupplyCalculator.SupplyStatus status : statuses)
        {
            LeviathanSupplyCalculator.SupplyRequirement req = status.getRequirement();
            int missing = atGe ? status.getMissingFromTotalOwned() : status.getMissingFromInventory();
            if (missing > 0)
            {
                missingCount++;
            }

            String rightText = atGe
                    ? status.getTotalOwnedWithBank() + "/" + status.getRequiredForBatch()
                    : status.getCarriedQuantity() + "/" + req.getSingleTripQuantity();

            Color color = missing == 0
                    ? Color.GREEN
                    : (atGe && !req.isTradeable() ? Color.ORANGE : Color.RED);

            panelComponent.getChildren().add(LineComponent.builder()
                    .left(req.getDisplayName())
                    .right(rightText)
                    .rightColor(color)
                    .build());
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Readiness:")
                .right(missingCount == 0 ? "ALL READY" : missingCount + " Missing")
                .rightColor(missingCount == 0 ? Color.GREEN : Color.YELLOW)
                .build());
    }

    private static String prayerShortLabel(Prayer prayer)
    {
        switch (prayer)
        {
            case PROTECT_FROM_MISSILES:
                return "MISSILES";
            case PROTECT_FROM_MELEE:
                return "MELEE";
            case PROTECT_FROM_MAGIC:
            default:
                return "MAGIC";
        }
    }
}
