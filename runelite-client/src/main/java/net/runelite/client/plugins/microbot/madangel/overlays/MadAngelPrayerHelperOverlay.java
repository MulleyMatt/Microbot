package net.runelite.client.plugins.microbot.madangel.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker;
import net.runelite.client.plugins.microbot.madangel.MadAngelConfig;
import net.runelite.client.plugins.microbot.madangel.MadAngelPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Movable ABOVE_CHATBOX_RIGHT prayer box displaying the required overhead prayer icon,
 * active-green / inactive-red border, Smite parry countdown badge, and enraged reset indicator.
 */
public class MadAngelPrayerHelperOverlay extends Overlay
{
    private static final int BOX_SIZE = 44;

    private final Client client;
    private final SpriteManager spriteManager;
    private final MadAngelPlugin plugin;
    private final MadAngelConfig config;

    @Inject
    public MadAngelPrayerHelperOverlay(
            Client client,
            SpriteManager spriteManager,
            MadAngelPlugin plugin,
            MadAngelConfig config)
    {
        this.client = client;
        this.spriteManager = spriteManager;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.ABOVE_CHATBOX_RIGHT);
        setMovable(true);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showPrayerHelperOverlay() || client == null || !plugin.isFightActive())
        {
            return null;
        }

        MadAngelCombatTracker tracker = plugin.getCombatTracker();
        int tick = plugin.getTotalTicks();
        MadAngelCombatTracker.OverheadDecision decision = plugin.getLatestOverheadDecision();
        if (decision == MadAngelCombatTracker.OverheadDecision.NONE)
        {
            return null;
        }

        Prayer prayer = (decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_PARRY_NOW
                || decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_CAMP
                || decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_BLAST_FALLBACK)
                ? Prayer.PROTECT_FROM_MAGIC
                : Prayer.PROTECT_FROM_MELEE;

        boolean active = client.isPrayerActive(prayer);
        int smiteTicks = tracker.getActiveSpecial() == MadAngelCombatTracker.ActiveSpecial.SMITE
                ? tracker.getTicksUntilNextSmiteStrike(tick, config.smiteParryTickOffset())
                : -1;

        int verticalOffset = (getPreferredLocation() == null && getPreferredPosition() == null)
                ? Math.max(0, config.prayerHelperVerticalOffset())
                : 0;

        int width = smiteTicks >= 0 || decision == MadAngelCombatTracker.OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY
                ? 112
                : BOX_SIZE;

        Color bg;
        Color border;
        if (decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_PARRY_NOW)
        {
            bg = new Color(20, 155, 130, 210);
            border = new Color(110, 255, 220);
        }
        else if (decision == MadAngelCombatTracker.OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY)
        {
            bg = new Color(180, 115, 20, 210);
            border = new Color(255, 210, 90);
        }
        else
        {
            bg = active ? new Color(20, 120, 40, 175) : new Color(165, 25, 25, 190);
            border = active ? new Color(80, 235, 120) : new Color(255, 85, 85);
        }

        graphics.setColor(bg);
        graphics.fillRoundRect(0, 0, width, BOX_SIZE, 6, 6);
        graphics.setColor(border);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawRoundRect(0, 0, width, BOX_SIZE, 6, 6);

        int spriteId = HelperOverlayUtils.prayerToSpriteId(prayer);
        if (spriteId > 0)
        {
            BufferedImage img = spriteManager.getSprite(spriteId, 0);
            if (img != null)
            {
                int x = width > BOX_SIZE ? 6 : (BOX_SIZE - img.getWidth()) / 2;
                int y = (BOX_SIZE - img.getHeight()) / 2;
                graphics.drawImage(img, x, y, null);
            }
        }

        if (width > BOX_SIZE)
        {
            graphics.setColor(Color.WHITE);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            String badge;
            if (decision == MadAngelCombatTracker.OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY)
            {
                badge = "RESET MELEE";
            }
            else if (smiteTicks <= 0)
            {
                badge = "PARRY NOW!";
            }
            else
            {
                badge = "SMITE " + smiteTicks + "t";
            }
            graphics.drawString(badge, 36, 26);
        }

        return new Dimension(width, BOX_SIZE + verticalOffset);
    }
}
