package net.runelite.client.plugins.microbot.doom.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.doom.DoomArenaSolver;
import net.runelite.client.plugins.microbot.doom.DoomBankInterface;
import net.runelite.client.plugins.microbot.doom.DoomConfig;
import net.runelite.client.plugins.microbot.doom.DoomGearSwitcher;
import net.runelite.client.plugins.microbot.doom.DoomGrandExchangeInterface;
import net.runelite.client.plugins.microbot.doom.DoomPhase;
import net.runelite.client.plugins.microbot.doom.DoomPlugin;
import net.runelite.client.plugins.microbot.doom.DoomSupplyCalculator;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Context-aware HUD panel for Doom of Mokhaiotl:
 * shows Delve level, Phase, Safe-Tile guidance, Prayer/Gear/Consumables status inside the arena,
 * and the Supply Prep checklist at the Bank or Grand Exchange.
 */
public class DoomHudOverlay extends OverlayPanel
{
    private static final int TOP_LEFT_CLEARANCE_PX = 10;

    private final Client client;
    private final DoomPlugin plugin;
    private final DoomConfig config;
    private final DoomSupplyCalculator supplyCalculator;
    private final DoomBankInterface bankInterface;
    private final DoomGrandExchangeInterface geInterface;

    @Inject
    public DoomHudOverlay(
            Client client,
            DoomPlugin plugin,
            DoomConfig config,
            DoomSupplyCalculator supplyCalculator,
            DoomBankInterface bankInterface,
            DoomGrandExchangeInterface geInterface)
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

        boolean inArena = plugin.isInDoomArena();
        boolean showSupplyPrep = !inArena && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());
        if (!inArena && !showSupplyPrep)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(265, 0));

        if (inArena)
        {
            renderFightHud();
        }
        else
        {
            renderSupplyPrepHud();
        }

        if (getPreferredLocation() == null && getPosition() == OverlayPosition.TOP_LEFT)
        {
            panelComponent.setPreferredLocation(new java.awt.Point(0, TOP_LEFT_CLEARANCE_PX));
            Dimension dim = super.render(graphics);
            return dim != null ? new Dimension(dim.width, dim.height + TOP_LEFT_CLEARANCE_PX) : null;
        }
        panelComponent.setPreferredLocation(new java.awt.Point(0, 0));
        return super.render(graphics);
    }

    private void renderFightHud()
    {
        DoomPhase phase = plugin.getPhase();
        int delve = plugin.getDelveLevel();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Doom of Mokhaiotl (Delve " + delve + ")")
                .color(phase.getColor())
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(phase.getDisplayName())
                .rightColor(phase.getColor())
                .build());

        DoomArenaSolver.SafeTileRecommendation rec = plugin.getSafeTileRecommendation();
        if (rec != null && rec.getGuidance() != null)
        {
            Color guideColor = rec.isPlayerInDanger() ? new Color(255, 90, 60) : new Color(110, 255, 130);
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Move:")
                    .right(rec.getGuidance())
                    .rightColor(guideColor)
                    .build());
        }

        Prayer reqPrayer = plugin.getRequiredOverheadPrayer();
        if (reqPrayer != null)
        {
            boolean active = client.isPrayerActive(reqPrayer);
            String label = reqPrayer == Prayer.PROTECT_FROM_MAGIC ? "Magic"
                    : reqPrayer == Prayer.PROTECT_FROM_MISSILES ? "Ranged" : "Melee";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Pray:")
                    .right(label + (active ? " (ON)" : " (OFF!)"))
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }

        DoomGearSwitcher.GearRole displayRole = plugin.getHudGearRole() != null
                ? plugin.getHudGearRole()
                : plugin.getDesiredGearRole();
        Color roleColor = displayRole == DoomGearSwitcher.GearRole.MELEE_PUNISH
                ? new Color(255, 110, 80)
                : Color.CYAN;
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Gear Role:")
                .right(displayRole != null ? displayRole.getDisplayName() : "-")
                .rightColor(roleColor)
                .build());

        if (plugin.getBeamTicksRemaining() > 0)
        {
            int beamTicks = plugin.getBeamTicksRemaining();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Beam:")
                    .right(beamTicks + "t")
                    .rightColor(beamTicks <= 5 ? Color.RED : Color.ORANGE)
                    .build());
        }

        if (plugin.getCarSlamTicksRemaining() > 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Car Slam:")
                    .right(plugin.getCarSlamTicksRemaining() + "t")
                    .rightColor(new Color(255, 85, 45))
                    .build());
        }

        if (plugin.isNeedFreeSlotForTwoHandedSwitch())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("2H Switch:")
                    .right("Need 1 free slot!")
                    .rightColor(Color.RED)
                    .build());
        }

        if (plugin.getShockwaveTicksRemaining() > 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Shockwave:")
                    .right(plugin.getShockwaveTicksRemaining() + "t")
                    .rightColor(Color.ORANGE)
                    .build());
        }

        if (!plugin.getLarvaNpcs().isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Larvae:")
                    .right(String.valueOf(plugin.getLarvaNpcs().size()))
                    .rightColor(Color.YELLOW)
                    .build());
        }

        int hp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int pray = client.getBoostedSkillLevel(Skill.PRAYER);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("HP / Pray:")
                .right(hp + " / " + pray)
                .rightColor(pray <= config.autoRestorePrayerThreshold() ? Color.ORANGE : Color.WHITE)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Assists:")
                .right(buildAssistSummary())
                .rightColor(new Color(185, 220, 255))
                .build());

        HelperHumanizationProfile profile = config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
        String humanizerLabel = profile.isEnabled() && config.humanizeSwitchTabsAndMouse()
                ? profile.getDisplayName() + " + Tabs"
                : profile.getDisplayName();
        Color humanizerColor = profile.isEnabled()
                ? new Color(135, 235, 175)
                : new Color(165, 165, 165);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(humanizerLabel)
                .rightColor(humanizerColor)
                .build());
    }

    private void renderSupplyPrepHud()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Doom Supplies (x" + Math.max(1, config.tripBatchCount()) + ")")
                .color(new Color(120, 215, 255))
                .build());

        if (config.includeDeathChargeRunes() && !supplyCalculator.isArceuusSpellbookActive())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Spellbook:")
                    .right("Switch to Arceuus!")
                    .rightColor(Color.RED)
                    .build());
        }

        List<DoomSupplyCalculator.SupplyStatus> statuses = supplyCalculator.evaluateSupplies();
        int readyCount = 0;
        for (DoomSupplyCalculator.SupplyStatus status : statuses)
        {
            if (status.isReadyInInventory())
            {
                readyCount++;
            }
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Ready:")
                .right(readyCount + "/" + statuses.size())
                .rightColor(readyCount == statuses.size() ? Color.GREEN : Color.YELLOW)
                .build());

        int shownMissing = 0;
        for (DoomSupplyCalculator.SupplyStatus status : statuses)
        {
            if (!status.isReadyInInventory() && shownMissing < 10)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(status.getRequirement().getDisplayName())
                        .right(status.getCarriedQuantity() + "/" + status.getRequirement().getSingleTripQuantity())
                        .rightColor(status.getMissingFromTotalOwned() > 0 ? Color.RED : Color.ORANGE)
                        .build());
                shownMissing++;
            }
        }
    }

    private String buildAssistSummary()
    {
        List<String> flags = new ArrayList<>();
        if (config.autoSwitchPrayers())
        {
            flags.add("Pray");
        }
        if (config.autoGearSwitch())
        {
            flags.add("Gear");
        }
        if (config.autoEatFood())
        {
            flags.add("Eat");
        }
        if (config.autoRestorePrayer())
        {
            flags.add("Rest");
        }
        if (config.autoDrinkAntiVenom())
        {
            flags.add("Venom");
        }
        if (config.autoCastDeathCharge())
        {
            flags.add("DC");
        }
        return flags.isEmpty() ? "Overlay Only" : String.join("+", flags);
    }
}
