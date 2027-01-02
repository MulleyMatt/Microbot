package net.runelite.client.plugins.microbot.mortimerslayer.overlays;

import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerConfig;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerPlugin;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerTaskEvaluator;
import net.runelite.client.ui.FontManager;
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
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.util.List;

/**
 * Renders direct highlights, top-right recommendation badges, and compact XP/AFK metrics
 * on Mortimer's Slayer Task Choice window (InterfaceID.SLAYER_TASK_CHOICE = 236).
 * Reads only the immutable volatile state snapshot (zero client calls on render thread).
 */
public class MortimerChoiceWidgetOverlay extends Overlay
{
    private static final Color NEUTRAL_BADGE_BG = new Color(34, 34, 34, 225);
    private static final Color NEUTRAL_BADGE_TEXT = new Color(220, 220, 220);
    private static final Color DARK_TEXT = new Color(18, 22, 20);
    private static final Color XP_BOOST_TEXT = new Color(150, 255, 180);
    private static final Color METRIC_TEXT = new Color(245, 245, 245);

    private final MortimerSlayerPlugin plugin;
    private final MortimerSlayerConfig config;

    @Inject
    public MortimerChoiceWidgetOverlay(MortimerSlayerPlugin plugin, MortimerSlayerConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showChoiceWindowOverlay())
        {
            return null;
        }
        MortimerStateSnapshot snapshot = plugin.getStateSnapshot();
        if (snapshot == null || !snapshot.isChoiceInterfaceOpen())
        {
            return null;
        }
        List<EvaluatedTaskChoice> choices = snapshot.getEvaluatedChoices();
        if (choices == null || choices.isEmpty())
        {
            return null;
        }

        Stroke origStroke = graphics.getStroke();
        Font origFont = graphics.getFont();
        Shape origClip = graphics.getClip();
        Object origAA = graphics.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);

        try
        {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setFont(FontManager.getRunescapeSmallFont());
            FontMetrics fm = graphics.getFontMetrics();

            for (EvaluatedTaskChoice eval : choices)
            {
                Rectangle card = eval.getOffered().getCardBounds();
                if (card == null || card.isEmpty())
                {
                    continue;
                }
                renderChoiceCard(graphics, fm, eval, card);
            }
        }
        finally
        {
            graphics.setStroke(origStroke);
            graphics.setFont(origFont);
            graphics.setClip(origClip);
            if (origAA != null)
            {
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, origAA);
            }
        }
        return null;
    }

    private void renderChoiceCard(Graphics2D g, FontMetrics fm, EvaluatedTaskChoice eval, Rectangle card)
    {
        boolean isBest = eval.isBestPick();
        boolean isMostAfk = eval.isMostAfk();
        boolean separateAfk = config.highlightMostAfkSeparately();
        boolean isBlockWarn = config.showBlockWarnings() && eval.getOffered().getTask().isRecommendedBlock();

        Color borderColor = null;
        int fillAlpha = 0;
        String badgeText;
        Color badgeBg;
        Color badgeFg;

        if (isBest && isMostAfk)
        {
            borderColor = config.bestPickColor();
            fillAlpha = 24;
            badgeText = "BEST PICK · MOST AFK";
            badgeBg = config.bestPickColor();
            badgeFg = DARK_TEXT;
        }
        else if (isBest)
        {
            borderColor = config.bestPickColor();
            fillAlpha = 24;
            badgeText = "BEST PICK";
            badgeBg = config.bestPickColor();
            badgeFg = DARK_TEXT;
        }
        else if (isMostAfk && separateAfk)
        {
            borderColor = config.mostAfkColor();
            fillAlpha = 18;
            badgeText = "MOST AFK";
            badgeBg = config.mostAfkColor();
            badgeFg = DARK_TEXT;
        }
        else if (isBlockWarn)
        {
            borderColor = config.blockWarningColor();
            fillAlpha = 18;
            badgeText = "AVOID / BLOCK";
            badgeBg = config.blockWarningColor();
            badgeFg = Color.WHITE;
        }
        else
        {
            badgeText = "#" + eval.getRank();
            badgeBg = NEUTRAL_BADGE_BG;
            badgeFg = NEUTRAL_BADGE_TEXT;
        }

        if (borderColor != null)
        {
            g.setColor(new Color(borderColor.getRed(), borderColor.getGreen(), borderColor.getBlue(), fillAlpha));
            g.fillRoundRect(card.x, card.y, card.width, card.height, 6, 6);
            g.setColor(borderColor);
            g.setStroke(new BasicStroke(2.0f));
            g.drawRoundRect(card.x, card.y, card.width, card.height, 6, 6);
        }

        Shape prevClip = g.getClip();
        try
        {
            g.clip(card);

            // Top-right pill badge (keeps left model/title and center Amount/modifier pill clear)
            int padX = 6;
            int badgeH = fm.getHeight() + 3;
            int badgeW = fm.stringWidth(badgeText) + padX * 2;
            int badgeX = card.x + card.width - badgeW - 6;
            int badgeY = card.y + 5;
            if (badgeX < card.x + 4)
            {
                badgeX = card.x + 4;
            }

            g.setColor(badgeBg);
            g.fillRoundRect(badgeX, badgeY, badgeW, badgeH, 6, 6);
            g.setColor(new Color(0, 0, 0, 120));
            g.setStroke(new BasicStroke(1.0f));
            g.drawRoundRect(badgeX, badgeY, badgeW, badgeH, 6, 6);
            g.setColor(badgeFg);
            g.drawString(badgeText, badgeX + padX, badgeY + fm.getAscent() + 1);

            // Compact 2-line metrics directly under the badge along the right edge
            boolean xpBoosted = eval.getOffered().getModifier() != null
                    && eval.getOffered().getModifier().getType() == MortimerModifierType.XP_BOOST;
            String line1 = MortimerTaskEvaluator.formatXpRate(eval.getEffectiveXpPerHour())
                    + " · " + MortimerTaskEvaluator.formatMinutes(eval.getEstimatedMinutes());
            if (xpBoosted)
            {
                line1 = line1 + " (" + eval.getOffered().getModifier().formatShort() + ")";
            }
            AfkTier shownAfk = eval.getBestAvailableAfkTier();
            String line2 = "AFK: " + shownAfk.getShortLabel();

            int line1Y = badgeY + badgeH + fm.getAscent() + 3;
            int line2Y = line1Y + fm.getHeight() + 1;
            int rightEdge = card.x + card.width - 8;

            int line1X = Math.max(card.x + 4, rightEdge - fm.stringWidth(line1));
            int line2X = Math.max(card.x + 4, rightEdge - fm.stringWidth(line2));

            if (line1Y <= card.y + card.height - 2)
            {
                drawShadowText(g, line1, line1X, line1Y, xpBoosted ? XP_BOOST_TEXT : METRIC_TEXT);
            }
            if (line2Y <= card.y + card.height - 2)
            {
                drawShadowText(g, line2, line2X, line2Y, shownAfk.getColor());
            }
        }
        finally
        {
            g.setClip(prevClip);
        }
    }

    private static void drawShadowText(Graphics2D g, String text, int x, int y, Color color)
    {
        g.setColor(Color.BLACK);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
