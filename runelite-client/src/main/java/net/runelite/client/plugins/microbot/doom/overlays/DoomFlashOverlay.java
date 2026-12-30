package net.runelite.client.plugins.microbot.doom.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.doom.DoomArenaSolver;
import net.runelite.client.plugins.microbot.doom.DoomConfig;
import net.runelite.client.plugins.microbot.doom.DoomPhase;
import net.runelite.client.plugins.microbot.doom.DoomPlugin;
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
 * Sinusoidal pulsing screen flash alert (ALWAYS_ON_TOP) for urgent Doom of Mokhaiotl hazards:
 * Melee Punish beam charge, imminent Shockwave outside Earthen Shield, Car Phase trample/danger tile,
 * unprayed imminent orb, and critical Prayer/HP.
 */
public class DoomFlashOverlay extends Overlay
{
    private final Client client;
    private final DoomPlugin plugin;
    private final DoomConfig config;

    @Inject
    public DoomFlashOverlay(Client client, DoomPlugin plugin, DoomConfig config)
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
        if (!config.enableScreenFlash() || !plugin.isInActiveFight())
        {
            return null;
        }

        Color baseColor = null;
        String bannerText = null;

        DoomPhase phase = plugin.getPhase();
        DoomArenaSolver.SafeTileRecommendation rec = plugin.getSafeTileRecommendation();
        Prayer req = plugin.getRequiredOverheadPrayer();
        int nextOrbTicks = plugin.getNextOrbImpactTicks();
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);

        if (phase == DoomPhase.MELEE_PUNISH)
        {
            baseColor = new Color(255, 65, 65);
            bannerText = plugin.getBeamTicksRemaining() > 0
                    ? "MELEE PUNISH IN " + plugin.getBeamTicksRemaining() + "T!"
                    : "MELEE PUNISH DOOM!";
        }
        else if ((phase == DoomPhase.SHOCKWAVE_ACTIVE
                || (plugin.getEarthenShieldNpc() != null
                && plugin.getShockwaveTicksRemaining() > 0
                && plugin.getShockwaveTicksRemaining() <= 3))
                && (rec == null || rec.isPlayerInDanger()))
        {
            baseColor = new Color(60, 255, 130);
            bannerText = plugin.getShockwaveTicksRemaining() > 0
                    ? "STAND IN EARTHEN SHIELD! (" + plugin.getShockwaveTicksRemaining() + "T)"
                    : "STAND IN EARTHEN SHIELD!";
        }
        else if (phase == DoomPhase.SHOCKWAVE_PREP
                && plugin.getShockwaveTicksRemaining() > 0
                && plugin.getShockwaveTicksRemaining() <= 6
                && plugin.getEarthenShieldNpc() == null)
        {
            baseColor = plugin.getShockwaveTicksRemaining() <= 3
                    ? new Color(255, 95, 35)
                    : new Color(255, 185, 45);
            bannerText = "SHOCKWAVE IN " + plugin.getShockwaveTicksRemaining() + "T - HIT 2 EARTHS!";
        }
        else if (phase == DoomPhase.BURROW_CAR
                && plugin.getCarSlamTicksRemaining() > 0
                && (rec == null || rec.isPlayerInDanger()))
        {
            baseColor = new Color(255, 75, 40);
            String action = rec != null && "HIDE BEHIND BOULDER".equals(rec.getGuidance())
                    ? "HIDE BEHIND BOULDER!"
                    : "NO COVER - RUN!";
            bannerText = "CAR SLAM IN " + plugin.getCarSlamTicksRemaining() + "T - " + action;
        }
        else if (rec != null && rec.isPlayerInDanger())
        {
            if ("STEP OUT OF MELEE".equals(rec.getGuidance())
                    && plugin.getConsecutiveMeleeRangeTicks() >= DoomPlugin.MELEE_LINGER_ALERT_TICKS
                    && phase != DoomPhase.MELEE_PUNISH)
            {
                baseColor = new Color(255, 65, 45);
                bannerText = "STEP OUT OF MELEE! (" + plugin.getConsecutiveMeleeRangeTicks() + "t)";
            }
            else
            {
                baseColor = new Color(255, 110, 30);
                bannerText = rec.getGuidance();
            }
        }
        else if (req != null && nextOrbTicks > 0 && nextOrbTicks <= 2 && !client.isPrayerActive(req))
        {
            baseColor = new Color(255, 85, 85);
            bannerText = "PRAY " + (req == Prayer.PROTECT_FROM_MAGIC ? "MAGIC"
                    : req == Prayer.PROTECT_FROM_MISSILES ? "RANGED" : "MELEE") + "!";
        }
        else if (config.lowPrayerAlertThreshold() > 0 && currentPrayer > 0 && currentPrayer <= config.lowPrayerAlertThreshold())
        {
            baseColor = new Color(90, 195, 255);
            bannerText = "LOW PRAYER (" + currentPrayer + ")!";
        }
        else if (currentHp > 0 && currentHp <= config.comboEatHpThreshold())
        {
            baseColor = new Color(255, 40, 40);
            bannerText = "CRITICAL HP (" + currentHp + ")!";
        }

        if (baseColor == null || bannerText == null)
        {
            return null;
        }

        double pulse = (Math.sin(System.currentTimeMillis() / 130.0) + 1.0) / 2.0;
        int fillAlpha = (int) (18 + pulse * 42);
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
        Font alertFont = prevFont.deriveFont(Font.BOLD, 18.0f);
        graphics.setFont(alertFont);
        FontMetrics fm = graphics.getFontMetrics();
        int textWidth = fm.stringWidth(bannerText);
        int tx = bounds.x + (bounds.width - textWidth) / 2;
        int ty = resolveBannerBaselineY(client, bounds, fm.getAscent());

        int padX = 10;
        int padY = 5;
        graphics.setColor(new Color(0, 0, 0, 165));
        graphics.fillRoundRect(
                tx - padX,
                ty - fm.getAscent() - padY,
                textWidth + padX * 2,
                fm.getAscent() + fm.getDescent() + padY * 2,
                10,
                10
        );

        graphics.setColor(new Color(0, 0, 0, 210));
        graphics.drawString(bannerText, tx + 1, ty + 1);
        graphics.setColor(baseColor);
        graphics.drawString(bannerText, tx, ty);
        graphics.setFont(prevFont);

        return null;
    }

    public static int resolveBannerBaselineY(Client client, Rectangle bounds, int fontAscent)
    {
        if (bounds == null)
        {
            return 88;
        }
        int minY = bounds.y + 88;
        int y = minY;
        if (client != null)
        {
            Widget hpWidget = client.getWidget(InterfaceID.HpbarHud.OUTER_BORDER);
            Rectangle hpBounds = hpWidget != null && !hpWidget.isHidden() ? hpWidget.getBounds() : null;
            if (hpBounds == null || hpBounds.height <= 0)
            {
                hpWidget = client.getWidget(InterfaceID.HpbarHud.HP);
                hpBounds = hpWidget != null && !hpWidget.isHidden() ? hpWidget.getBounds() : null;
            }
            if (hpBounds != null && hpBounds.height > 0)
            {
                y = Math.max(minY, hpBounds.y + hpBounds.height + fontAscent + 8);
            }
        }
        int maxY = bounds.y + Math.min(180, Math.max(88, bounds.height / 3));
        return Math.min(y, maxY);
    }
}
