package net.runelite.client.plugins.microbot.bloodmoonrises.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver.DrakanDodgePlan;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SiegeSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SotfaSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.ToBWave;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesPlugin;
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
import java.util.Locale;

/**
 * Context-aware HUD status panel adapting to all 11 Blood Moon Rises combat & hazard sections.
 */
public class BloodMoonRisesHudOverlay extends OverlayPanel
{
    private final Client client;
    private final BloodMoonRisesPlugin plugin;
    private final BloodMoonRisesConfig config;

    @Inject
    public BloodMoonRisesHudOverlay(
            Client client,
            BloodMoonRisesPlugin plugin,
            BloodMoonRisesConfig config)
    {
        super(plugin);
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.MED);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        BloodMoonRisesEncounter encounter = plugin.getActiveEncounter();
        if (!config.showHudOverlay() || encounter == BloodMoonRisesEncounter.NONE)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(285, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Blood Moon: " + encounter.getDisplayName())
                .color(new Color(255, 110, 110))
                .build());

        renderOverheadStatusLine();

        switch (encounter)
        {
            case DRAKAN_FIGHT:
                renderDrakanHud();
                break;
            case WYRD_FIGHT:
                renderWyrdHud();
                break;
            case THEATRE_GAUNTLET:
                renderTheatreHud();
                break;
            case DEFENDING_IVAN:
                renderDefendingIvanHud();
                break;
            case CROMBWICK_MANOR:
                addLine("Target:", "Kill " + plugin.getVyrewatchNpcs().size() + " Vyrewatch", Color.WHITE);
                break;
            case PATERDOMUS_MONKS:
                addLine("Target:", "Kill " + plugin.getZamorakMonks().size() + " Monks (Stat drain)", Color.YELLOW);
                break;
            case DAEYALT_REFINERY:
                addLine("Priority:", "Sentinels (" + plugin.getPrioritySentinels().size() + ") first", Color.YELLOW);
                addLine("Blood Orbs:", plugin.getRefineryBloodOrbs().size() + " active (Stay 2+ tiles away!)", Color.RED);
                break;
            case CASTLE_DRAKAN_HAZARDS:
                renderCastleHazardsHud();
                break;
            case SANGVESTI_PURSUIT:
                addLine("Alert:", "Drakan pursuing! Avoid LOS / run back", Color.ORANGE);
                break;
            case SOTFA_FOREST:
                renderSotfaForestHud();
                break;
            case DRAKANS_SIEGE:
                renderSiegeHud();
                break;
            default:
                break;
        }

        int curPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        addLine("Assists:",
                (config.autoSwitchPrayers() ? "Overhead ON" : "Overhead OFF")
                        + " | "
                        + (config.autoOffensivePrayer() ? "Offense ON" : "Offense OFF")
                        + " | Pray " + curPrayer,
                curPrayer <= config.lowPrayerThreshold() ? Color.RED : Color.LIGHT_GRAY);

        return super.render(graphics);
    }

    private void renderOverheadStatusLine()
    {
        OverheadDirective dir = plugin.getRequiredOverheadDirective();
        if (dir == OverheadDirective.FORCE_OFF_SCREECH)
        {
            boolean anyOn = plugin.hasAnyOverheadPrayerActive();
            addLine("Overhead:", anyOn ? "PRAYER OFF NOW!" : "OFF (Safe)", anyOn ? Color.RED : Color.GREEN);
            return;
        }
        Prayer p = BloodMoonRisesCombatSolver.directiveToPrayer(dir);
        if (p == null)
        {
            addLine("Overhead:", "None required", Color.LIGHT_GRAY);
            return;
        }
        boolean active = client.isPrayerActive(p);
        String name = p == Prayer.PROTECT_FROM_MELEE ? "Protect Melee"
                : p == Prayer.PROTECT_FROM_MISSILES ? "Protect Missiles" : "Protect Magic";
        addLine("Overhead:", name + (active ? " (ON)" : " (TURN ON!)"), active ? Color.GREEN : Color.RED);
    }

    private void renderDrakanHud()
    {
        if (plugin.getDrakanRound() != null)
        {
            addLine("Fight:", plugin.getDrakanRound().getDisplayName(), Color.CYAN);
            addLine("Goal:", plugin.getDrakanRound().getObjective(), Color.WHITE);
        }
        addLine("HP:", String.format(Locale.ROOT, "%.0f%% (~%d)", plugin.getDrakanHpPercent(), plugin.getDrakanEstimatedHp()), Color.WHITE);
        addLine("Phase:", plugin.getDrakanPhase().getDisplayName(), Color.YELLOW);

        if (plugin.getDrakanMagicThreatTicks() > 0)
        {
            addLine("MAGIC STRIKE:", "PRAY PROTECT MAGIC!", Color.MAGENTA);
        }
        else if (plugin.getDrakanPhase() == DrakanPhase.PHASE_2_BLOOD_WAVES)
        {
            int waveNum = Math.max(0, plugin.getDrakanWaveIndex() + 1);
            addLine("Blood Wave:", "#" + waveNum + "/19 -> " + plugin.getDrakanCurrentWaveCallout(), Color.ORANGE);
            addLine("Tip:", "Run STRAIGHT through waves (4T past)", Color.LIGHT_GRAY);
        }
        else if (plugin.getDrakanPhase() == DrakanPhase.PHASE_3_SPEAR_DASH)
        {
            addLine("Spear Dash:", "Move 2-5T toward initial spawn!", Color.ORANGE);
        }

        List<DrakanComboStep> queue = plugin.getDrakanComboQueueSnapshot();
        if (plugin.isDrakanDodgeWindowActive() && !queue.isEmpty())
        {
            DrakanDodgePlan plan = plugin.getDrakanDodgePlan();
            int stepNum = Math.max(1, plugin.getDrakanComboCompletedSteps() + 1);
            int total = Math.max(stepNum, plugin.getDrakanComboTotalSteps());
            String hint = plan != null ? plan.getActionHint() : queue.get(0).getCallout();
            String seq = BloodMoonRisesCombatSolver.formatDrakanComboSequence(queue);
            Color c = (plan != null && plan.isStayAdjacent()) ? new Color(0, 225, 255) : Color.GREEN;
            addLine("CLICK NOW:", stepNum + "/" + total + " " + hint + " [" + seq + "]", c);
        }
        else if (plugin.getDrakanComboPhase() == DrakanComboPhase.TELEGRAPHING)
        {
            String seq = BloodMoonRisesCombatSolver.formatDrakanComboSequence(queue);
            addLine("Combo Prep:", seq.isEmpty() ? "WAIT FOR RED GLOW" : "WAIT (" + seq + ")", Color.YELLOW);
        }
        else if (plugin.getLastDrakanSideStep() != null)
        {
            DrakanComboStep alt = BloodMoonRisesCombatSolver.inferPostSlamAlternatingStep(plugin.getLastDrakanSideStep());
            if (alt != null)
            {
                addLine("Alt Hint:", "After Slam -> " + alt.name(), Color.LIGHT_GRAY);
            }
        }

        if (plugin.getDrakanCleaveType() != BloodMoonRisesEncounter.DrakanCleaveType.NONE)
        {
            addLine("Cleave:", plugin.getDrakanCleaveType().getCallout(), Color.RED);
        }

        int back = plugin.getDrakanBackingSpace();
        if (back < 3)
        {
            addLine("Space Behind:", back + " tiles - REPOSITION 90 deg!", Color.RED);
        }
    }

    private void renderWyrdHud()
    {
        addLine("Wyrd HP:", String.format(Locale.ROOT, "%.0f%%", plugin.getWyrdHpPercent()), Color.WHITE);
        boolean screechOrPool = plugin.getWyrdScreechTicks() > 0 || plugin.isWyrdBloodPoolPhaseActive();
        addLine("Cycle:", plugin.getWyrdCycleStep().getCallout(),
                screechOrPool ? Color.RED : Color.YELLOW);

        if (plugin.isWyrdBloodPoolPhaseActive())
        {
            addLine("Blood Pools:", plugin.getWyrdBloodPools().size() + " active (KEEP PRAYERS OFF!)", Color.RED);
        }

        List<WyrdArm> arms = plugin.getWyrdRecordedSet2Arms();
        if (!arms.isEmpty())
        {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arms.size(); i++)
            {
                if (i > 0)
                {
                    sb.append(" -> ");
                }
                sb.append(arms.get(i).name());
            }
            addLine("Punched Arms:", sb.toString(), Color.CYAN);
        }
        if (plugin.getWyrdSlamSafeTile() != null)
        {
            addLine("Double Slam:", "Move EXACTLY 1 TILE to green tile!", Color.GREEN);
        }
        if (plugin.getWyrdWallHitTicks() > 0)
        {
            addLine("Wall Recoil:", "Step away from walls behind you!", Color.RED);
        }
    }

    private void renderTheatreHud()
    {
        addLine("DEATH WARNING:", "NORMAL DEATH! Gravestone + fee!", Color.RED);
        ToBWave wave = plugin.getTobWave();
        addLine("Wave:", wave.getDisplayName(), Color.CYAN);

        if (wave == ToBWave.NYLOCAS_WAVE)
        {
            addLine("Blue (Mage):", String.valueOf(plugin.getTheatreMagicNylocas().size()), new Color(80, 175, 255));
            addLine("Green (Range):", String.valueOf(plugin.getTheatreRangedNylocas().size()), Color.GREEN);
            addLine("White (Melee):", String.valueOf(plugin.getTheatreMeleeNylocas().size()), Color.WHITE);
        }
        else if (wave == ToBWave.MAIDEN)
        {
            addLine("Healers:", plugin.getMaidenHealers().isEmpty() ? "None" : plugin.getMaidenHealers().size() + " KILL NOW!",
                    plugin.getMaidenHealers().isEmpty() ? Color.GREEN : Color.RED);
            addLine("Blood Pools:", String.valueOf(plugin.getMaidenBloodPools().size()), Color.ORANGE);
        }
        else if (wave == ToBWave.VASILIAS)
        {
            addLine("Attack With:", plugin.getVasiliasStyle().getDisplayName(), Color.YELLOW);
        }
    }

    private void renderDefendingIvanHud()
    {
        addLine("Ivan HP:", String.format(Locale.ROOT, "%.0f%%", plugin.getIvanHpPercent()),
                plugin.getIvanHpPercent() < 40.0 ? Color.RED : Color.GREEN);
        addLine("Acidic Bloodveld:", plugin.getAcidicBloodvelds().isEmpty() ? "None" : "KILL BEFORE IVAN!",
                plugin.getAcidicBloodvelds().isEmpty() ? Color.LIGHT_GRAY : Color.RED);
        addLine("Sentinels:", plugin.getPrioritySentinels().size() + " active (Priority)", Color.YELLOW);
    }

    private void renderCastleHazardsHud()
    {
        addLine("Venators:", plugin.getVenatorNpcs().size() + (plugin.getVenatorScreechTicks() > 0 ? " (SCREECH!)" : ""),
                plugin.getVenatorScreechTicks() > 0 ? Color.RED : Color.WHITE);
        addLine("Sanguidae:", plugin.getSanguidaeNpcs().size() + " (Bleeds at 4 dmg)", Color.ORANGE);
        if (!plugin.getCrowNpcs().isEmpty())
        {
            addLine("Crows:", plugin.isCrowEnraged() ? "ENRAGED - PIERCES PRAYER!" : plugin.getCrowNpcs().size() + " (Kill evenly)",
                    plugin.isCrowEnraged() ? Color.RED : Color.LIGHT_GRAY);
        }
    }

    private void renderSotfaForestHud()
    {
        SotfaSubMode mode = plugin.getSotfaSubMode();
        addLine("Stage:", mode.getDisplayName(), Color.CYAN);
        if (plugin.isHasDarkwoodTick())
        {
            addLine("TICK IN INV:", "Click tick to remove bleed!", Color.RED);
        }
        if (mode == SotfaSubMode.MAXILLA_BEASTS)
        {
            MaxillaThreatLevel threat = plugin.getMaxillaThreatLevel();
            addLine("Run Toggle:", plugin.isRunEnabled() ? "ON - TURN OFF!" : "OFF (Safe)",
                    plugin.isRunEnabled() ? Color.RED : Color.GREEN);
            addLine("Proximity:", threat.name(), threat == MaxillaThreatLevel.SAFE ? Color.GREEN : Color.RED);
        }
        else if (mode == SotfaSubMode.FERAL_VYRES)
        {
            addLine("Healing Vyres:", String.valueOf(plugin.getHealingFeralVyreIndices().size()),
                    plugin.getHealingFeralVyreIndices().isEmpty() ? Color.GREEN : Color.YELLOW);
        }
        else if (mode == SotfaSubMode.FOREST_NYLOCAS)
        {
            addLine("White / Green:", plugin.getForestMeleeNylocas().size() + " Melee / " + plugin.getForestRangedNylocas().size() + " Range", Color.WHITE);
        }
        else if (mode == SotfaSubMode.BLOOD_SERPENTS)
        {
            addLine("Serpents:", plugin.getBloodSerpents().size() + " (Wrangle from BEHIND!)", Color.YELLOW);
        }
    }

    private void renderSiegeHud()
    {
        SiegeSubMode mode = plugin.getSiegeSubMode();
        addLine("Stage:", mode.getDisplayName(), Color.CYAN);
        if (mode == SiegeSubMode.BRIDGE_PORTALS)
        {
            addLine("Portals:", String.valueOf(plugin.getBridgePortals().size()), Color.YELLOW);
            if (plugin.isHasBallistaInInv())
            {
                addLine("Weapon:", "Equip Silvthrill Ballista!", Color.RED);
            }
        }
        else if (mode == SiegeSubMode.PALACE_HALL)
        {
            addLine("Injured Aranei:", String.valueOf(plugin.getInjuredAranei().size()), Color.ORANGE);
            addLine("Damaged Repairs:", String.valueOf(plugin.getDamagedPillars().size() + plugin.getDamagedWindows().size()), Color.YELLOW);
            int stakes = plugin.getBlisterwoodStakeCount();
            addLine("Stakes Req (5+):", String.valueOf(stakes), stakes >= 5 ? Color.GREEN : Color.RED);
        }
    }

    private void addLine(String left, String right, Color rightColor)
    {
        panelComponent.getChildren().add(LineComponent.builder()
                .left(left)
                .right(right)
                .rightColor(rightColor)
                .build());
    }
}
