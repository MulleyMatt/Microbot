package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisBankInterface;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumArenaSolver;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisGrandExchangeInterface;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisModifierState;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisPrayerEngine;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditHandler;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditSolver;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSupplyCalculator;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisWaveHandler;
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
 * Context-aware HUD panel for Fortis Colosseum:
 * shows step-by-step next clicks, reinforcement countdown, prayers, modifiers,
 * and missing supplies when preparing at Bank or Grand Exchange.
 */
public class FortisHudOverlay extends OverlayPanel
{
    private final Client client;
    private final FortisColosseumPlugin plugin;
    private final FortisColosseumConfig config;
    private final FortisBankInterface bankInterface;
    private final FortisGrandExchangeInterface geInterface;

    @Inject
    public FortisHudOverlay(
            Client client,
            FortisColosseumPlugin plugin,
            FortisColosseumConfig config,
            FortisBankInterface bankInterface,
            FortisGrandExchangeInterface geInterface)
    {
        super(plugin);
        this.client = client;
        this.plugin = plugin;
        this.config = config;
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

        boolean inColosseum = plugin.isInsideColosseum();
        boolean showSupplies = !inColosseum && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());
        if (!inColosseum && !showSupplies)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(265, 0));

        if (inColosseum)
        {
            renderColosseumHud();
        }
        else
        {
            renderSupplyChecklist();
        }

        return super.render(graphics);
    }

    private void renderColosseumHud()
    {
        FortisWaveHandler.WaveStateSnapshot snap = plugin.getWaveSnapshot();
        int wave = snap.getWaveNumber();

        if (wave >= 12 || snap.isSolPresent())
        {
            renderSolHud(snap, plugin.getSolSnapshot());
            return;
        }

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Fortis Colosseum - Wave " + wave + "/12")
                .color(wave >= 12 ? new Color(255, 195, 60) : new Color(0, 220, 175))
                .build());

        if (plugin.isGearSwitchBlockedWarning())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Warning:")
                    .right("Free 1 inv slot for 2H switch!")
                    .rightColor(Color.RED)
                    .build());
        }

        FortisColosseumArenaSolver.GuidancePlan guidance = snap.getGuidance();
        if (guidance != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Step:")
                    .right(guidance.getStep().getTitle())
                    .rightColor(Color.CYAN)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Next:")
                    .right(guidance.getHeadline())
                    .rightColor(Color.GREEN)
                    .build());
            if (guidance.isMinotaurHealingRisk())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Minotaur:")
                        .right("HEALING RISK (<=6 tiles)")
                        .rightColor(new Color(255, 110, 40))
                        .build());
            }
        }

        if (snap.isCombatActive() && wave < 12)
        {
            int reinfTicks = snap.getReinforcementTicksRemaining();
            String reinfText = reinfTicks > 0
                    ? String.format("%.1fs (%dt)", reinfTicks * 0.6, reinfTicks)
                    : "SPAWNED";
            Color reinfColor = reinfTicks == 0 ? Color.ORANGE : (reinfTicks <= 10 ? Color.YELLOW : Color.WHITE);
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Reinforcements:")
                    .right(reinfText)
                    .rightColor(reinfColor)
                    .build());
        }

        Prayer reqPrayer = snap.getRequiredOverhead();
        if (reqPrayer != null)
        {
            boolean active = client.isPrayerActive(reqPrayer);
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(prayerShortName(reqPrayer) + (active ? " [ON]" : " [OFF]"))
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }
        else if (!snap.isCombatActive() && wave < 12 && guidance != null && guidance.getRecommendedPreWavePrayer() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Next Wave Pray:")
                    .right(prayerShortName(guidance.getRecommendedPreWavePrayer()))
                    .rightColor(Color.LIGHT_GRAY)
                    .build());
        }

        FortisPrayerEngine.ScheduledThreat upcoming = snap.getUpcomingThreat();
        if (upcoming != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Upcoming:")
                    .right(upcoming.getSource() + " " + prayerShortName(upcoming.getPrayer()))
                    .rightColor(Color.YELLOW)
                    .build());
        }

        if (snap.isPrayerConflict())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Prayer Alert:")
                    .right("Same-tick conflict! Prioritize max hit")
                    .rightColor(Color.ORANGE)
                    .build());
        }

        FortisModifierState mods = snap.getModifiers();
        if (mods != null)
        {
            if (mods.getDoom() > 0)
            {
                int max = mods.getMaxDoomStacks();
                Color doomColor = mods.getDoomStacks() >= max - 2 ? Color.RED : Color.YELLOW;
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Doom Stacks:")
                        .right(mods.getDoomStacks() + " / " + max)
                        .rightColor(doomColor)
                        .build());
            }
            if (config.showMyopiaAttackRange() && mods.getMyopia() > 0)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Weapon Range:")
                        .right(plugin.getEffectiveWeaponRange() + " tiles (Myopia -" + mods.getMyopiaRangePenalty() + ")")
                        .rightColor(Color.LIGHT_GRAY)
                        .build());
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Modifiers:")
                    .right(mods.summaryText())
                    .rightColor(Color.LIGHT_GRAY)
                    .build());

            if (wave >= 11 && mods.getMyopia() == 0 && config.meleeWaveWeapon() == FortisColosseumConfig.MeleeWeaponChoice.NOXIOUS_HALBERD)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Wave 12 Tip:")
                        .right("Use Abyssal tentacle for Sol")
                        .rightColor(Color.ORANGE)
                        .build());
            }
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(plugin.getHumanizerStatusText())
                .rightColor(Color.LIGHT_GRAY)
                .build());
    }

    private void renderSolHud(
            FortisWaveHandler.WaveStateSnapshot snap,
            FortisSolHereditHandler.SolStateSnapshot solSnap)
    {
        boolean enrage = solSnap.getPhase() == FortisSolHereditSolver.SolPhase.ENRAGE;
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Fortis Colosseum - Wave 12: Sol")
                .color(enrage ? Color.RED : new Color(255, 195, 60))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(solSnap.isSolPresent()
                        ? solSnap.getPhase().getLabel() + " (" + solSnap.getHpPercent() + "% HP)"
                        : "Prep")
                .rightColor(enrage ? Color.RED : Color.CYAN)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Attack:")
                .right(solSnap.getHudHeadline())
                .rightColor(solSnap.isGrappleActive() || solSnap.isPlayerInLaserDanger() ? Color.RED : Color.YELLOW)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Action:")
                .right(solSnap.getHudAction())
                .rightColor(Color.GREEN)
                .build());

        if (solSnap.isSolPresent() && !solSnap.isSolDead())
        {
            boolean anyOverhead = client.isPrayerActive(Prayer.PROTECT_FROM_MELEE)
                    || client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)
                    || client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES);
            if (solSnap.isWantProtectMeleeNow())
            {
                boolean meleeOn = client.isPrayerActive(Prayer.PROTECT_FROM_MELEE);
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Overhead:")
                        .right("PARRY MELEE " + (meleeOn ? "[ON]" : "[OFF]"))
                        .rightColor(meleeOn ? Color.GREEN : Color.RED)
                        .build());
            }
            else if (solSnap.isWantOverheadsOff())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Overhead:")
                        .right(anyOverhead ? "DROP OFF NOW!" : "OFF (Keep Off)")
                        .rightColor(anyOverhead ? Color.RED : Color.GREEN)
                        .build());
            }
        }

        if (solSnap.isGrappleActive() && solSnap.getGrappleTarget() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Grapple:")
                    .right(solSnap.getGrappleTarget().getDisplayName().toUpperCase()
                            + (solSnap.isGrapplePerfectParryTick()
                                    ? " - PERFECT PARRY!"
                                    : " - " + solSnap.getGrappleTicksRemaining() + "t"))
                    .rightColor(solSnap.isGrapplePerfectParryTick() ? Color.GREEN : Color.RED)
                    .build());
        }

        if (solSnap.getWeaponReminder() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Weapon:")
                    .right(solSnap.getWeaponReminder())
                    .rightColor(Color.ORANGE)
                    .build());
        }

        FortisModifierState mods = snap.getModifiers();
        if (mods != null)
        {
            if (mods.getDoom() > 0)
            {
                int max = mods.getMaxDoomStacks();
                Color doomColor = mods.getDoomStacks() >= max - 2 ? Color.RED : Color.YELLOW;
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Doom Stacks:")
                        .right(mods.getDoomStacks() + " / " + max)
                        .rightColor(doomColor)
                        .build());
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Modifiers:")
                    .right(mods.summaryText())
                    .rightColor(Color.LIGHT_GRAY)
                    .build());
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(plugin.getHumanizerStatusText())
                .rightColor(Color.LIGHT_GRAY)
                .build());
    }

    private void renderSupplyChecklist()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Colosseum Supplies")
                .color(new Color(0, 220, 175))
                .build());

        List<FortisSupplyCalculator.SupplyStatus> statuses = plugin.getCachedSupplyStatuses();
        if (statuses == null || statuses.isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right("Scanning...")
                    .rightColor(Color.LIGHT_GRAY)
                    .build());
            return;
        }

        int missingRows = 0;
        for (FortisSupplyCalculator.SupplyStatus status : statuses)
        {
            if (!status.isReadyInInventory())
            {
                missingRows++;
                int need = status.getRequirement().getSingleRunQuantity();
                int carried = status.getCarriedQuantity();
                boolean needBuy = status.getMissingFromTotalOwned() > 0;
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(status.getRequirement().getDisplayName())
                        .right(carried + "/" + need + (needBuy ? " (GE)" : " (Bank)"))
                        .rightColor(needBuy ? Color.RED : Color.YELLOW)
                        .build());
            }
        }

        if (missingRows == 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Loadout:")
                    .right("All supplies ready!")
                    .rightColor(Color.GREEN)
                    .build());
        }
    }

    private static String prayerShortName(Prayer prayer)
    {
        if (prayer == null)
        {
            return "-";
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return "Magic";
            case PROTECT_FROM_MISSILES:
                return "Missiles";
            case PROTECT_FROM_MELEE:
                return "Melee";
            default:
                return prayer.name();
        }
    }
}
