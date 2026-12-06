package net.runelite.client.plugins.microbot.bloodmoonrises.overlays;

import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver.DrakanDodgePlan;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.MaxillaThreatLevel;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdCycleStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;

/**
 * Sinusoidal pulsing screen flash alert (ALWAYS_ON_TOP) for urgent lethal hazards.
 */
public class BloodMoonRisesFlashOverlay extends Overlay
{
    private final Client client;
    private final BloodMoonRisesPlugin plugin;
    private final BloodMoonRisesConfig config;

    @Inject
    public BloodMoonRisesFlashOverlay(
            Client client,
            BloodMoonRisesPlugin plugin,
            BloodMoonRisesConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ALWAYS_ON_TOP);
        setPriority(OverlayPriority.HIGHEST);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.screenFlashAlerts() || plugin.getActiveEncounter() == BloodMoonRisesEncounter.NONE)
        {
            return null;
        }

        Color baseColor = null;
        String banner = null;

        OverheadDirective directive = plugin.getRequiredOverheadDirective();
        Player local = client.getLocalPlayer();
        WorldPoint playerTile = local != null ? local.getWorldLocation() : null;

        boolean drakanDodgeFlash = false;
        if (plugin.getDrakanMagicThreatTicks() > 0 && !client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            baseColor = new Color(255, 30, 80);
            banner = "BLOOD BOLTS INCOMING - ACTIVATE PROTECT FROM MAGIC!";
        }
        else if (directive == OverheadDirective.FORCE_OFF_SCREECH && plugin.hasAnyOverheadPrayerActive())
        {
            baseColor = new Color(255, 45, 45);
            banner = "SCREECH! TURN OFF OVERHEAD PRAYERS NOW!";
        }
        else if (plugin.isWyrdBloodPoolPhaseActive())
        {
            baseColor = new Color(255, 70, 20);
            banner = "BLOODY SCREECH! PRAYERS OFF & RUN OUT!";
        }
        else if (plugin.getActiveEncounter() == BloodMoonRisesEncounter.DRAKAN_FIGHT
                && plugin.getDrakanPhase() == DrakanPhase.PHASE_3_FINAL_COMBAT
                && plugin.getDrakanNpc() != null
                && !client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            baseColor = new Color(255, 45, 45);
            banner = "RE-ENABLE PROTECT FROM MELEE!";
        }
        else if (plugin.isDrakanDodgeWindowActive() && !plugin.getDrakanComboQueueSnapshot().isEmpty())
        {
            drakanDodgeFlash = true;
            DrakanDodgePlan plan = plugin.getDrakanDodgePlan();
            int stepNum = Math.max(1, plugin.getDrakanComboCompletedSteps() + 1);
            int total = Math.max(stepNum, plugin.getDrakanComboTotalSteps());
            if (plan != null && plan.isStayAdjacent())
            {
                baseColor = new Color(0, 220, 255);
                banner = "SLAM! (" + stepNum + "/" + total + ") STAY NEXT TO BOSS!";
            }
            else
            {
                baseColor = new Color(0, 230, 118);
                String hint = plan != null ? plan.getActionHint() : plugin.getDrakanComboQueueSnapshot().get(0).getCallout();
                banner = "CLICK GREEN TILE! (" + stepNum + "/" + total + ") " + hint;
            }
        }
        else if (plugin.getMaxillaThreatLevel() == MaxillaThreatLevel.RUN_HEARD
                || plugin.getMaxillaThreatLevel() == MaxillaThreatLevel.IMMEDIATE_KNOCKDOWN)
        {
            baseColor = new Color(255, 45, 45);
            banner = plugin.isRunEnabled()
                    ? "MAXILLA BEAST HEARS YOU! TURN RUN OFF!"
                    : "TOO CLOSE TO MAXILLA BEAST - STEP BACK!";
        }
        else if (playerTile != null && plugin.getMaidenBloodPools().contains(playerTile))
        {
            baseColor = new Color(255, 50, 20);
            banner = "STANDING ON MAIDEN BLOOD - MOVE!";
        }
        else if (playerTile != null && isNearBloodOrb(playerTile))
        {
            baseColor = new Color(255, 50, 20);
            banner = "TOO CLOSE TO BLOOD ORB - MOVE 2+ TILES AWAY!";
        }
        else if (!plugin.getAcidicBloodvelds().isEmpty())
        {
            baseColor = new Color(255, 150, 0);
            banner = "ACIDIC BLOODVELD SPAWNED - KILL BEFORE IT REACHES IVAN!";
        }

        if (baseColor == null || banner == null)
        {
            return null;
        }

        double pulse = (Math.sin(System.currentTimeMillis() / 130.0) + 1.0) / 2.0;
        int fillAlpha = drakanDodgeFlash ? (int) (pulse * 10) : (int) (18 + pulse * 44);
        int borderAlpha = (int) (125 + pulse * 125);

        Rectangle bounds = graphics.getClipBounds();
        if (bounds == null)
        {
            bounds = new Rectangle(0, 0, client.getCanvasWidth(), client.getCanvasHeight());
        }

        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), fillAlpha));
        graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);

        Stroke prevStroke = graphics.getStroke();
        graphics.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), borderAlpha));
        graphics.setStroke(new BasicStroke(5.0f));
        graphics.drawRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4);
        graphics.setStroke(prevStroke);

        Font prevFont = graphics.getFont();
        graphics.setFont(prevFont.deriveFont(Font.BOLD, 20.0f));
        FontMetrics fm = graphics.getFontMetrics();
        int textX = bounds.x + (bounds.width - fm.stringWidth(banner)) / 2;
        int textY = bounds.y + 52;

        graphics.setColor(Color.BLACK);
        graphics.drawString(banner, textX + 2, textY + 2);
        graphics.setColor(Color.WHITE);
        graphics.drawString(banner, textX, textY);
        graphics.setFont(prevFont);

        return null;
    }

    private boolean isNearBloodOrb(WorldPoint playerTile)
    {
        for (WorldPoint orb : plugin.getRefineryBloodOrbs())
        {
            if (BloodMoonRisesCombatSolver.chebyshevDistanceToFootprint(playerTile, orb, 1) <= 1)
            {
                return true;
            }
        }
        return false;
    }
}
