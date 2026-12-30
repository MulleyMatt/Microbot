package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingCombatTracker;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingConfig;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingPlugin;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingStep;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingSupplyCalculator;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Compact HUD panel showing the active step (Aranei scout rescue -> Sangvesti Bank Chest
 * -> Boss fight), live unlock checklist, Stage 1/Stage 2 supply readiness, and combat telemetry.
 */
public class MaggotKingHudOverlay extends OverlayPanel
{
    private static final Color COLOR_READY = new Color(80, 220, 120);
    private static final Color COLOR_WARN = new Color(255, 190, 60);
    private static final Color COLOR_DANGER = new Color(255, 85, 85);
    private static final Color COLOR_INFO = new Color(120, 200, 255);

    private final MaggotKingPlugin plugin;
    private final MaggotKingConfig config;

    @Inject
    public MaggotKingHudOverlay(MaggotKingPlugin plugin, MaggotKingConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        panelComponent.setPreferredSize(new Dimension(215, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }

        panelComponent.getChildren().clear();
        MaggotKingStep step = plugin.getCurrentStep();
        MaggotKingCombatTracker tracker = plugin.getCombatTracker();

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Maggot King Helper")
                .color(COLOR_INFO)
                .build());

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Step:")
                .right(step.getTitle())
                .rightColor(step == MaggotKingStep.FIGHT_MAGGOT_KING ? COLOR_WARN : COLOR_READY)
                .build());

        String sub = plugin.getCurrentSubAction();
        if (sub != null && !sub.isEmpty() && step != MaggotKingStep.FIGHT_MAGGOT_KING)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(sub)
                    .leftColor(Color.LIGHT_GRAY)
                    .build());
        }

        // Unlock checklist outside active boss combat, death animation, and corpse/respawn states
        if (!plugin.isFightActive() && step != MaggotKingStep.LOOT_CORPSE && !tracker.isBossDying())
        {
            boolean scoutOk = plugin.isScoutUnlocked();
            boolean chestOk = plugin.isBankChestBuilt();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Aranei Scout:")
                    .right(scoutOk ? "UNLOCKED" : "RESCUE SE")
                    .rightColor(scoutOk ? COLOR_READY : COLOR_DANGER)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Bank Chest:")
                    .right(chestOk ? "BUILT" : MaggotKingSupplyCalculator.describeConstructionReadiness(
                            plugin.getRealConstructionLevel(), plugin.isHasCrystalSaw()))
                    .rightColor(chestOk ? COLOR_READY : COLOR_WARN)
                    .build());
            if (config.includePillarShortcutStep())
            {
                boolean rubbleOk = plugin.isPillarRubbleCleared();
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("73-Agil Pillar:")
                        .right(rubbleOk ? "CLEARED" : "RUBBLE")
                        .rightColor(rubbleOk ? COLOR_READY : Color.LIGHT_GRAY)
                        .build());
            }
            if (plugin.isPreFightTwoHandedBowSlotWarning())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("2H Bow Space:")
                        .right("NEED 1 FREE SLOT")
                        .rightColor(COLOR_DANGER)
                        .build());
            }
            if (config.bringInoculationBracelet()
                    && !plugin.isStickyImmune()
                    && plugin.getEffectivePrepStage() == MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES)
            {
                boolean inInv = plugin.isHasInoculationBraceletInInventory();
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Sticky Bile:")
                        .right(inInv ? "EQUIP BRACELET" : "NO BRACELET!")
                        .rightColor(inInv ? COLOR_WARN : COLOR_DANGER)
                        .build());
            }

            // Missing supply preview for active prep stage
            MaggotKingSupplyCalculator.PrepStage stage = plugin.getEffectivePrepStage();
            List<MaggotKingSupplyCalculator.SupplyStatus> statuses = plugin.getSupplyStatuses();
            int missingCount = 0;
            for (MaggotKingSupplyCalculator.SupplyStatus status : statuses)
            {
                if (status.getMissingFromInventory() > 0)
                {
                    missingCount++;
                    if (missingCount <= 4)
                    {
                        panelComponent.getChildren().add(LineComponent.builder()
                                .left(status.getRequirement().getDisplayName())
                                .right("-" + status.getMissingFromInventory())
                                .rightColor(COLOR_WARN)
                                .build());
                    }
                }
            }
            if (missingCount > 4)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("More missing:")
                        .right("+" + (missingCount - 4) + " items")
                        .rightColor(COLOR_WARN)
                        .build());
            }
            else if (missingCount == 0 && !statuses.isEmpty())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left(stage == MaggotKingSupplyCalculator.PrepStage.SCOUT_AND_BANK_CHEST ? "Prep Mats:" : "Boss Prep:")
                        .right("READY")
                        .rightColor(COLOR_READY)
                        .build());
            }
        }
        else if (plugin.isFightActive())
        {
            int tick = plugin.getTotalTicks();
            boolean prayOff = tracker.isPrayOffActive(tick);
            MaggotKingCombatTracker.OverheadDecision oh = prayOff
                    ? MaggotKingCombatTracker.OverheadDecision.PRAY_OFF
                    : tracker.getOverheadDecision();

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Phase / HP:")
                    .right(formatPhase(tracker.getPhase()) + " (" + tracker.getHpPercent() + "%)")
                    .rightColor(tracker.getHpPercent() <= 20 ? COLOR_WARN : Color.WHITE)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Overhead:")
                    .right(oh.getLabel())
                    .rightColor(prayOff ? COLOR_DANGER : COLOR_READY)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Stance:")
                    .right(tracker.getStance() == MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP
                            ? "MELEE" : "DISTANCED")
                    .rightColor(tracker.getStance() == MaggotKingCombatTracker.BossStance.MELEE_WALKED_UP
                            ? COLOR_WARN : COLOR_INFO)
                    .build());

            boolean hasPunish = config.autoPunishWeaponSwap()
                    && config.meleePunishGearNames() != null
                    && !config.meleePunishGearNames().trim().isEmpty();
            MaggotKingCombatTracker.CombatRole role = tracker.resolveTargetCombatRole(tick, hasPunish);
            String roleText = role == MaggotKingCombatTracker.CombatRole.LARVAE_BOW ? "BOW LARVAE"
                    : role == MaggotKingCombatTracker.CombatRole.MELEE_PUNISH ? "PUNISH"
                    : role == MaggotKingCombatTracker.CombatRole.MELEE_CRUSH ? "CRUSH"
                    : config.distanceStyle().getDisplayName();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Weapon Role:")
                    .right(roleText)
                    .rightColor(role == MaggotKingCombatTracker.CombatRole.LARVAE_BOW ? Color.CYAN
                            : role == MaggotKingCombatTracker.CombatRole.MELEE_PUNISH ? COLOR_DANGER
                            : Color.WHITE)
                    .build());

            if (tracker.getHpPercent() <= 84)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Next Larva:")
                        .right(tracker.getNextLarvaSide().name())
                        .rightColor(Color.CYAN)
                        .build());
            }
            int landedLarvae = plugin.getLandedLarvaCount();
            if (landedLarvae > 0)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Larvae Heal:")
                        .right(landedLarvae + " ACTIVE / KILL")
                        .rightColor(COLOR_DANGER)
                        .build());
            }
            if (tracker.hasAirborneLarva() || tracker.getActiveLarvaCount() > landedLarvae)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Active Larvae:")
                        .right(String.valueOf(tracker.getActiveLarvaCount()))
                        .rightColor(tracker.hasAirborneLarva() ? Color.CYAN : COLOR_DANGER)
                        .build());
            }
            if (plugin.getMedalPrayerTimer() > 0)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Medal Regen:")
                        .right(plugin.getMedalPrayerTimer() + "t")
                        .rightColor(COLOR_READY)
                        .build());
            }
            if (plugin.getMicroAssistController().isLastSwitchBlockedTwoHanded())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Gear Warning:")
                        .right("EAT 1 / FREE SLOT")
                        .rightColor(COLOR_DANGER)
                        .build());
            }
            addBraceletWarningIfNeeded();
            addAntiVenomWarningIfNeeded();
        }

        if (step == MaggotKingStep.LOOT_CORPSE)
        {
            int respawn = tracker.getTicksUntilRespawn(plugin.getTotalTicks());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Loot Pref:")
                    .right(config.corpseLootPreference().getMenuOption())
                    .rightColor(COLOR_INFO)
                    .build());
            if (respawn >= 0)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Respawn:")
                        .right(respawn + "t")
                        .rightColor(COLOR_WARN)
                        .build());
            }
            addBraceletWarningIfNeeded();
            addAntiVenomWarningIfNeeded();
        }

        HelperHumanizationProfile profile = config.humanizationProfile();
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(profile != null ? profile.toString() : "Balanced")
                .rightColor(Color.LIGHT_GRAY)
                .build());

        if (config.showDebugTelemetry() && tracker.getEstimatedAttackIntervalTicks() > 0)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Atk Interval:")
                    .right(tracker.getEstimatedAttackIntervalTicks() + "t")
                    .rightColor(Color.GRAY)
                    .build());
        }

        return super.render(graphics);
    }

    private void addBraceletWarningIfNeeded()
    {
        if (!plugin.isStickyImmune() && plugin.isHasInoculationBraceletInInventory())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Sticky Bile:")
                    .right("EQUIP BRACELET")
                    .rightColor(COLOR_WARN)
                    .build());
        }
        else if (!plugin.isStickyImmune() && config.bringInoculationBracelet())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Sticky Bile:")
                    .right("NO BRACELET!")
                    .rightColor(COLOR_DANGER)
                    .build());
        }
    }

    private void addAntiVenomWarningIfNeeded()
    {
        if (!MaggotKingPlugin.isAntiVenomActive(plugin.getCurrentPoisonVarp()))
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Anti-Venom:")
                    .right(plugin.isHasAntiVenomPlusInInventory() ? "EXPIRED (SIP!)" : "EXPIRED (0 DOSES)")
                    .rightColor(COLOR_DANGER)
                    .build());
        }
        else if (!plugin.isHasAntiVenomPlusInInventory())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Anti-Venom:")
                    .right("ACTIVE (0 DOSES)")
                    .rightColor(COLOR_WARN)
                    .build());
        }
    }

    private static String formatPhase(MaggotKingCombatTracker.BossPhase phase)
    {
        if (phase == null)
        {
            return "Idle";
        }
        switch (phase)
        {
            case DISTANCE_OPENING:
                return "Dist Open";
            case DISTANCE_LARVAE:
                return "Dist Larvae";
            case HYBRID_MELEE:
                return "Hybrid";
            case MELEE_ONLY:
                return "Melee Only";
            case CORPSE:
                return "Corpse";
            case IDLE:
            default:
                return "Idle";
        }
    }
}
