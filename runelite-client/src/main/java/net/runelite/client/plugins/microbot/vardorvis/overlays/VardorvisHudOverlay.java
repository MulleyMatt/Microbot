package net.runelite.client.plugins.microbot.vardorvis.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisBankInterface;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisGrandExchangeInterface;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisHumanizer;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisPlugin;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisSupplyCalculator;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisVariant;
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
 * Context-aware HUD status panel for Vardorvis Helper:
 * displays live fight mechanics inside the Stranglewood Ritual Site,
 * and the melee trip supply checklist when at the Bank or Grand Exchange.
 */
public class VardorvisHudOverlay extends OverlayPanel
{
    private final Client client;
    private final VardorvisPlugin plugin;
    private final VardorvisConfig config;
    private final VardorvisSupplyCalculator supplyCalculator;
    private final VardorvisBankInterface bankInterface;
    private final VardorvisGrandExchangeInterface geInterface;

    @Inject
    public VardorvisHudOverlay(
            Client client,
            VardorvisPlugin plugin,
            VardorvisConfig config,
            VardorvisSupplyCalculator supplyCalculator,
            VardorvisBankInterface bankInterface,
            VardorvisGrandExchangeInterface geInterface)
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

        boolean inArena = plugin.isInVardorvisArena();
        boolean showSupplyPrep = !inArena && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());

        if (!inArena && !showSupplyPrep)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(245, 0));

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
        VardorvisVariant variant = plugin.getVariant();
        boolean enraged = plugin.isEnraged();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Vardorvis (" + variant.getDisplayName() + ")")
                .color(enraged ? new Color(255, 75, 75) : new Color(220, 60, 80))
                .build());

        if (!plugin.isInActiveFight())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right(plugin.getTempleKeyLocation() != null ? "Pick up Temple key!" : "Ready (Weak: Slash)")
                    .rightColor(plugin.getTempleKeyLocation() != null ? Color.MAGENTA : Color.GREEN)
                    .build());

            if (plugin.isFullAutomationActive())
            {
                String autoStatus = plugin.getFightAutomation().getStatusLabel();
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Auto-Fight:")
                        .right(autoStatus)
                        .rightColor(resolveAutoFightColor(autoStatus))
                        .build());
                addHumanizerStatusLine();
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

        Prayer req = plugin.getRequiredOverheadPrayer();
        if (req != null)
        {
            boolean active = client.isPrayerActive(req);
            String label = prayerShortLabel(req) + (active ? " (ON)" : " (OFF!)");
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(label)
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }

        if (plugin.isStrangleActive())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("STRANGLE QTE:")
                    .right(plugin.getActiveSporeCount() + " spores (" + plugin.getStrangleTicksRemaining() + "t)")
                    .rightColor(Color.MAGENTA)
                    .build());
        }

        if (plugin.getBleedTicksRemaining() > 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("BLEEDING:")
                    .right("Stand still (" + plugin.getBleedTicksRemaining() + "t)")
                    .rightColor(Color.RED)
                    .build());
        }

        String hazards = buildHazardSummary();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Hazards:")
                .right(hazards)
                .rightColor(plugin.isPlayerInHazardDanger() ? Color.RED : Color.LIGHT_GRAY)
                .build());

        if (config.showKillTimer())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Timer:")
                    .right(plugin.getFormattedFightDuration())
                    .rightColor(Color.WHITE)
                    .build());
        }

        if (plugin.isFullAutomationActive())
        {
            String autoStatus = plugin.getFightAutomation().getStatusLabel();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Auto-Fight:")
                    .right(autoStatus)
                    .rightColor(resolveAutoFightColor(autoStatus))
                    .build());
            addHumanizerStatusLine();
        }

        int prayerPts = client.getBoostedSkillLevel(Skill.PRAYER);
        int hpPts = client.getBoostedSkillLevel(Skill.HITPOINTS);
        boolean lowPrayer = prayerPts <= config.lowPrayerThreshold()
                || (config.autoDrinkPrayerPotion() && prayerPts < config.autoDrinkPrayerThreshold());
        boolean lowHp = config.autoEatFood() && hpPts > 0 && hpPts < config.autoEatHpThreshold();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Micro-Assists:")
                .right(buildMicroAssistStatus(prayerPts))
                .rightColor(lowHp ? Color.RED : (lowPrayer ? Color.ORANGE : new Color(160, 220, 255)))
                .build());
    }

    private void addHumanizerStatusLine()
    {
        VardorvisConfig.HumanizationProfile profile = config.humanizationProfile();
        String text;
        Color color;
        if (profile == null || profile == VardorvisConfig.HumanizationProfile.OFF)
        {
            text = "Off (Instant)";
            color = Color.LIGHT_GRAY;
        }
        else
        {
            VardorvisHumanizer humanizer = plugin.getFightAutomation().getHumanizer();
            double speed = humanizer.getCombinedSpeedMultiplier(profile);
            text = String.format("%s (%.2fx)", profile.getDisplayName(), speed);
            color = new Color(160, 235, 200);
        }
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(text)
                .rightColor(color)
                .build());
    }

    private String buildHazardSummary()
    {
        int axes = plugin.getTrackedAxes().size();
        int spikes = plugin.getSpikeDangerTiles().size();
        int heads = plugin.getHeadProjectiles().size();
        if (axes == 0 && spikes == 0 && heads == 0)
        {
            return "Clear";
        }
        StringBuilder sb = new StringBuilder();
        if (axes > 0)
        {
            sb.append(axes).append(" Axe");
        }
        if (spikes > 0)
        {
            if (sb.length() > 0)
            {
                sb.append(" | ");
            }
            sb.append(spikes).append(" Spike");
        }
        if (heads > 0)
        {
            if (sb.length() > 0)
            {
                sb.append(" | ");
            }
            sb.append("HEAD");
        }
        return sb.toString();
    }

    private String buildMicroAssistStatus(int prayerPts)
    {
        if (plugin.isFullAutomationActive())
        {
            return "FULL-AUTO (P:" + prayerPts + ")";
        }
        String pray = config.autoSwitchPrayers() ? "AutoPray" : "ManualPray";
        String pot = config.autoDrinkPrayerPotion() ? "+Pot" : "";
        String eat = config.autoEatFood() ? "+Eat" : "";
        String thrall = config.autoCastThrall() ? "+Thrall" : "";
        return pray + pot + eat + thrall + " (P:" + prayerPts + ")";
    }

    private static Color resolveAutoFightColor(String status)
    {
        if (status == null)
        {
            return Color.CYAN;
        }
        if (status.contains("Tele") || status.contains("Emergency"))
        {
            return Color.RED;
        }
        if (status.contains("Strangle"))
        {
            return Color.MAGENTA;
        }
        if (status.contains("Dodging") || status.contains("Repositioning") || status.contains("Waiting Safe"))
        {
            return Color.ORANGE;
        }
        return new Color(0, 230, 140);
    }

    private void renderSupplyPrepHud()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Vardorvis Supply Prep")
                .color(new Color(0, 210, 255))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Combat Style:")
                .right("Melee (Slash)")
                .rightColor(new Color(255, 190, 90))
                .build());

        List<VardorvisSupplyCalculator.SupplyStatus> statuses = supplyCalculator.evaluateSupplies();
        boolean atGe = geInterface.isAtGrandExchange();
        int missingCount = 0;

        for (VardorvisSupplyCalculator.SupplyStatus status : statuses)
        {
            VardorvisSupplyCalculator.SupplyRequirement req = status.getRequirement();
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
            case PROTECT_FROM_MAGIC:
                return "MAGIC";
            case PROTECT_FROM_MELEE:
            default:
                return "MELEE";
        }
    }
}
