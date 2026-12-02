package net.runelite.client.plugins.microbot.whisperer.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.whisperer.WhispererBankInterface;
import net.runelite.client.plugins.microbot.whisperer.WhispererConfig;
import net.runelite.client.plugins.microbot.whisperer.WhispererGrandExchangeInterface;
import net.runelite.client.plugins.microbot.whisperer.WhispererPhase;
import net.runelite.client.plugins.microbot.whisperer.WhispererPlugin;
import net.runelite.client.plugins.microbot.whisperer.WhispererSupplyCalculator;
import net.runelite.client.plugins.microbot.whisperer.WhispererVariant;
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
 * Context-aware HUD status panel for Whisperer Helper:
 * - Pre-fight check (Blackstone fragment, Odd Figure, Quest Entrails medallion)
 * - Active combat status (Variant, HP, Phase, Sanity %, Shadow Realm action, Volley Queue, Souls/Seeds/Pillars)
 * - Bank and Grand Exchange supply prep checklist
 */
public class WhispererHudOverlay extends OverlayPanel
{
    private final Client client;
    private final WhispererPlugin plugin;
    private final WhispererConfig config;
    private final WhispererSupplyCalculator supplyCalculator;
    private final WhispererBankInterface bankInterface;
    private final WhispererGrandExchangeInterface geInterface;

    @Inject
    public WhispererHudOverlay(
            Client client,
            WhispererPlugin plugin,
            WhispererConfig config,
            WhispererSupplyCalculator supplyCalculator,
            WhispererBankInterface bankInterface,
            WhispererGrandExchangeInterface geInterface)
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

        boolean inArena = plugin.isInWhispererArena();
        boolean showSupplyPrep = !inArena && (bankInterface.isBankOpen() || geInterface.isAtGrandExchange());

        if (!inArena && !showSupplyPrep)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(265, 0));

        if (inArena)
        {
            if (plugin.isInActiveFight())
            {
                renderBattleHud();
            }
            else
            {
                renderPreFightHud();
            }
        }
        else
        {
            renderSupplyPrepHud();
        }

        return super.render(graphics);
    }

    private void renderPreFightHud()
    {
        WhispererVariant variant = plugin.getVariant();
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("The Whisperer (" + variant.getDisplayName() + ")")
                .color(new Color(0, 210, 255))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Blackstone:")
                .right(plugin.isHasBlackstoneFragment() ? "READY" : "MISSING!")
                .rightColor(plugin.isHasBlackstoneFragment() ? Color.GREEN : Color.RED)
                .build());

        if (plugin.getEntrailsLocation() != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Quest Drop:")
                    .right("Search Entrails (Medallion)!")
                    .rightColor(Color.MAGENTA)
                    .build());
        }
        else
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right(plugin.getOddFigureNpc() != null ? "Disturb Odd Figure" : "Waiting for spawn")
                    .rightColor(Color.WHITE)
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
    }

    private void renderBattleHud()
    {
        WhispererVariant variant = plugin.getVariant();
        boolean enraged = plugin.isEnraged();
        WhispererPhase phase = plugin.getPhase();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("The Whisperer (" + variant.getDisplayName() + ")")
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

        String phaseText = plugin.getSpecialTicksRemaining() > 0 && phase.isSpecial()
                ? phase.getDisplayName() + " (" + plugin.getSpecialTicksRemaining() + "t)"
                : phase.getDisplayName();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Phase:")
                .right(phaseText)
                .rightColor(phase.isSpecial() ? Color.CYAN : (enraged ? Color.RED : Color.WHITE))
                .build());

        int sanity = plugin.getSanityPercent();
        String sanityText = plugin.isInsane() ? "0% INSANE! TP OUT!" : sanity + "%" + (plugin.isInShadowRealm() ? " (Shadow)" : "");
        Color sanityColor = plugin.isInsane() || sanity <= config.lowSanityThreshold()
                ? Color.RED
                : (sanity <= 60 ? Color.YELLOW : Color.GREEN);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Sanity:")
                .right(sanityText)
                .rightColor(sanityColor)
                .build());

        WhispererPhase.RealmAction realmAction = plugin.getRecommendedRealmAction();
        if (realmAction != WhispererPhase.RealmAction.NONE)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Blackstone:")
                    .right(realmAction.getPrompt())
                    .rightColor(realmAction == WhispererPhase.RealmAction.ENTER_SHADOW_REALM
                            ? Color.MAGENTA
                            : Color.CYAN)
                    .build());
        }

        Prayer req = plugin.getRequiredOverheadPrayer();
        if (req != null)
        {
            boolean active = client.isPrayerActive(req);
            String label = prayerLabel(req) + (active ? " (ON)" : " (OFF!)");
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(label)
                    .rightColor(active ? Color.GREEN : Color.RED)
                    .build());
        }

        List<WhispererPlugin.IncomingProjectileThreat> queue = plugin.getOrderedIncomingProjectiles();
        if (!queue.isEmpty())
        {
            StringBuilder sb = new StringBuilder();
            int limit = Math.min(5, queue.size());
            for (int i = 0; i < limit; i++)
            {
                if (i > 0)
                {
                    sb.append(" -> ");
                }
                sb.append(shortPrayerLabel(queue.get(i).getPrayer()));
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Volley Queue:")
                    .right(sb.toString())
                    .rightColor(Color.WHITE)
                    .build());
        }

        renderPhaseSpecificLine(phase, variant);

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

    private void renderPhaseSpecificLine(WhispererPhase phase, WhispererVariant variant)
    {
        if (phase == WhispererPhase.CORRUPTED_SEEDS)
        {
            String seedText = plugin.isSeedsMemorized()
                    ? plugin.getMemorizedLightSeeds().size() + " Light Left"
                    : "Enter Shadow Realm";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Seeds:")
                    .right(seedText)
                    .rightColor(plugin.isSeedsMemorized() ? Color.GREEN : Color.YELLOW)
                    .build());
        }
        else if (phase == WhispererPhase.SCREECH)
        {
            int wave = Math.min(variant.getScreechWaves(), plugin.getScreechWavesFired() + 1);
            String nextHp = !plugin.getOrderedPillars().isEmpty()
                    ? plugin.getOrderedPillars().get(0).getEstimatedHp() + " HP"
                    : "?";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Screech " + wave + "/" + variant.getScreechWaves() + ":")
                    .right(plugin.isPlayerBehindSafePillar() ? "SHIELDED (" + nextHp + ")" : "HIDE (" + nextHp + ")!")
                    .rightColor(plugin.isPlayerBehindSafePillar() ? Color.GREEN : Color.RED)
                    .build());
        }
        else if (phase == WhispererPhase.SOUL_SIPHON)
        {
            int totalSouls = plugin.getTrackedSouls().size();
            int vitaCount = 0;
            for (WhispererPlugin.TrackedSoul soul : plugin.getTrackedSouls().values())
            {
                if (soul.getSoulType() == WhispererPhase.SoulType.VITA)
                {
                    vitaCount++;
                }
            }
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Souls:")
                    .right(totalSouls + " Alive" + (vitaCount > 0 ? " (" + vitaCount + " Vita!)" : ""))
                    .rightColor(totalSouls == 0 ? Color.GREEN : Color.YELLOW)
                    .build());
        }
        else if (phase == WhispererPhase.POST_SPECIAL_BIND)
        {
            int dist = plugin.getDistanceToBoss();
            String bindText = dist >= 10
                    ? dist + "t (BIND SKIPPED)"
                    : dist + "t (<10t FREEZE!)";
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Bind Status:")
                    .right(bindText)
                    .rightColor(dist >= 10 ? Color.GREEN : Color.MAGENTA)
                    .build());
        }
        else if (plugin.getDistanceToBoss() < Integer.MAX_VALUE)
        {
            int dist = plugin.getDistanceToBoss();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Boss Dist:")
                    .right(dist <= 1 ? dist + "t (MELEE!)" : dist + " tiles")
                    .rightColor(dist <= 1 ? Color.RED : (dist < 5 ? Color.YELLOW : Color.LIGHT_GRAY))
                    .build());
        }
    }

    private String buildMicroAssistStatus(int prayerPts)
    {
        String pray = config.autoSwitchPrayers() ? "AutoPray" : "Manual";
        String thrall = config.autoCastThrall() ? "+Thrall" : "";
        return pray + thrall + " (P:" + prayerPts + ")";
    }

    private static String prayerLabel(Prayer prayer)
    {
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return "MAGIC";
            case PROTECT_FROM_MISSILES:
                return "RANGE";
            case PROTECT_FROM_MELEE:
                return "MELEE";
            default:
                return prayer.name();
        }
    }

    private static String shortPrayerLabel(Prayer prayer)
    {
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return "M";
            case PROTECT_FROM_MISSILES:
                return "R";
            case PROTECT_FROM_MELEE:
                return "Mel";
            default:
                return "?";
        }
    }

    private void renderSupplyPrepHud()
    {
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Whisperer Supply Prep")
                .color(new Color(0, 210, 255))
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Combat Style:")
                .right("Magic (60% Earth Weakness)")
                .rightColor(new Color(140, 220, 255))
                .build());

        List<WhispererSupplyCalculator.SupplyStatus> statuses = supplyCalculator.evaluateSupplies();
        boolean atGe = geInterface.isAtGrandExchange();
        int missingCount = 0;

        for (WhispererSupplyCalculator.SupplyStatus status : statuses)
        {
            WhispererSupplyCalculator.SupplyRequirement req = status.getRequirement();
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
