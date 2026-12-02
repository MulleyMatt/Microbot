package net.runelite.client.plugins.microbot.dukesucellus.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusBankInterface;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusConfig;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusGrandExchangeInterface;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPhase;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusPlugin;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusSupplyCalculator;
import net.runelite.client.plugins.microbot.dukesucellus.DukeSucellusVariant;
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
 * Context-aware HUD status panel for Duke Sucellus Helper:
 * displays guided poison preparation while Duke is asleep,
 * live combat phases & prayer status during the battle,
 * and the melee trip supply checklist at the Bank or Grand Exchange.
 */
public class DukeSucellusHudOverlay extends OverlayPanel
{
    private final Client client;
    private final DukeSucellusPlugin plugin;
    private final DukeSucellusConfig config;
    private final DukeSucellusSupplyCalculator supplyCalculator;
    private final DukeSucellusBankInterface bankInterface;
    private final DukeSucellusGrandExchangeInterface geInterface;

    @Inject
    public DukeSucellusHudOverlay(
            Client client,
            DukeSucellusPlugin plugin,
            DukeSucellusConfig config,
            DukeSucellusSupplyCalculator supplyCalculator,
            DukeSucellusBankInterface bankInterface,
            DukeSucellusGrandExchangeInterface geInterface)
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

        boolean inArena = plugin.isInDukeArena();
        boolean showSupplyPrep = !inArena && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());

        if (!inArena && !showSupplyPrep)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(255, 0));

        if (inArena)
        {
            if (plugin.isInActiveFight())
            {
                renderBattleHud();
            }
            else
            {
                renderPrepHud();
            }
        }
        else
        {
            renderSupplyPrepHud();
        }

        return super.render(graphics);
    }

    private void renderPrepHud()
    {
        DukeSucellusVariant variant = plugin.getVariant();
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Duke Sucellus (" + variant.getDisplayName() + ")")
                .color(new Color(0, 210, 255))
                .build());

        if (plugin.getOddKeyLocation() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Quest Drop:")
                    .right("Pick up Odd key!")
                    .rightColor(Color.MAGENTA)
                    .build());
        }

        DukeSucellusPhase.PrepStep step = plugin.getPrepStep();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Next Step:")
                .right(step.getDisplayName())
                .rightColor(step == DukeSucellusPhase.PrepStep.FEED_DUKE ? Color.GREEN : Color.YELLOW)
                .build());

        int neededPoisons = variant.getPoisonsToWake();
        int fedAndInv = Math.min(neededPoisons, plugin.getPoisonsFedCount() + plugin.getPoisonsInInventory());
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Poisons:")
                .right(plugin.getPoisonsInInventory() + " inv | " + fedAndInv + "/" + neededPoisons + " wake")
                .rightColor(fedAndInv >= neededPoisons ? Color.GREEN : Color.WHITE)
                .build());

        int neededEach = Math.max(0, neededPoisons - plugin.getPoisonsFedCount() - plugin.getPoisonsInInventory()) * 6;
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Arder (W):")
                .right(plugin.getArderPowderInInventory() + "/" + neededEach
                        + " pwd (" + plugin.getArderMushroomsInInventory() + " mush)")
                .rightColor(plugin.getArderPowderInInventory() >= neededEach ? Color.GREEN : Color.LIGHT_GRAY)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Musca (E):")
                .right(plugin.getMuscaPowderInInventory() + "/" + neededEach
                        + " pwd (" + plugin.getMuscaMushroomsInInventory() + " mush)")
                .rightColor(plugin.getMuscaPowderInInventory() >= neededEach ? Color.GREEN : Color.LIGHT_GRAY)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Salax Salt:")
                .right(plugin.getSalaxSaltInInventory() + "/" + neededEach)
                .rightColor(plugin.getSalaxSaltInInventory() >= neededEach ? Color.GREEN : Color.LIGHT_GRAY)
                .build());

        if (config.showKillTimer() && !"--:--".equals(plugin.getFormattedFightDuration()))
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Last Kill:")
                    .right(plugin.getFormattedFightDuration())
                    .rightColor(Color.LIGHT_GRAY)
                    .build());
        }
    }

    private void renderBattleHud()
    {
        DukeSucellusVariant variant = plugin.getVariant();
        boolean enraged = plugin.isEnraged();
        DukeSucellusPhase phase = plugin.getPhase();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Duke Sucellus (" + variant.getDisplayName() + ")")
                .color(enraged ? new Color(255, 75, 75) : new Color(0, 210, 255))
                .build());

        int estHp = plugin.getEstimatedHp();
        String hpText = estHp >= 0
                ? "~" + estHp + " / " + variant.getMaxHp() + (enraged ? " (ENRAGE)" : "")
                : "? / " + variant.getMaxHp();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Boss HP:")
                .right(hpText)
                .rightColor(enraged ? Color.ORANGE : Color.WHITE)
                .build());

        String phaseText = phase == DukeSucellusPhase.FREEZING_GAZE
                ? "GAZE! (" + plugin.getGazeTicksRemaining() + "t)"
                : phase.getDisplayName();
        Color phaseColor = phase == DukeSucellusPhase.FREEZING_GAZE
                ? Color.MAGENTA
                : (phase == DukeSucellusPhase.GAS_FLARE ? Color.GREEN : Color.WHITE);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(phaseText)
                .rightColor(phaseColor)
                .build());

        Prayer req = plugin.getRequiredOverheadPrayer();
        if (req != null)
        {
            boolean active = client.isPrayerActive(req);
            String label = (req == Prayer.PROTECT_FROM_MAGIC ? "MAGIC" : "MELEE")
                    + (active ? " (ON)" : " (OFF!)");
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(label)
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }

        String atkText = plugin.getAttackTicks() > 0 ? plugin.getAttackTicks() + "t" : "-";
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Attack / Gaze:")
                .right(atkText + " | Gaze in " + plugin.getAttacksUntilGaze())
                .rightColor(plugin.getAttacksUntilGaze() <= 1 ? Color.YELLOW : Color.LIGHT_GRAY)
                .build());

        if (plugin.getBileTicksRemaining() > 0 || !plugin.getDarknessOrbs().isEmpty())
        {
            String awkText = plugin.getBileTicksRemaining() > 0
                    ? "BILE (" + plugin.getBileTicksRemaining() + "t)"
                    : plugin.getDarknessOrbs().size() + " Orb(s)";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Awakened:")
                    .right(awkText)
                    .rightColor(new Color(255, 70, 140))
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
        String pray = config.autoSwitchPrayers() ? "AutoPray" : "Manual";
        String thrall = config.autoCastThrall() ? "+Thrall" : "";
        return pray + thrall + " (P:" + prayerPts + ")";
    }

    private void renderSupplyPrepHud()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Duke Sucellus Supply Prep")
                .color(new Color(0, 210, 255))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Combat Style:")
                .right("Melee (Slash, 70% Demonbane)")
                .rightColor(new Color(255, 190, 90))
                .build());

        List<DukeSucellusSupplyCalculator.SupplyStatus> statuses = supplyCalculator.evaluateSupplies();
        boolean atGe = geInterface.isAtGrandExchange();
        int missingCount = 0;

        for (DukeSucellusSupplyCalculator.SupplyStatus status : statuses)
        {
            DukeSucellusSupplyCalculator.SupplyRequirement req = status.getRequirement();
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
}
