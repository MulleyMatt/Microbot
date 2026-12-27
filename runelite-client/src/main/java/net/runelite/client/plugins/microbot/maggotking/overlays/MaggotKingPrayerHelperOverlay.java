package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingCombatTracker;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingConfig;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingPlugin;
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
 * Floating ABOVE_CHATBOX_RIGHT prayer box displaying the required overhead prayer sprite
 * with active-green / inactive-red border, or a flashing "PRAY OFF!" banner during Screech.
 */
public class MaggotKingPrayerHelperOverlay extends Overlay
{
    private static final int BOX_SIZE = 44;

    private final Client client;
    private final SpriteManager spriteManager;
    private final MaggotKingPlugin plugin;
    private final MaggotKingConfig config;

    @Inject
    public MaggotKingPrayerHelperOverlay(
            Client client,
            SpriteManager spriteManager,
            MaggotKingPlugin plugin,
            MaggotKingConfig config)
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
        if (!config.showPrayerHelperOverlay() || !plugin.isFightActive())
        {
            return null;
        }

        int tick = plugin.getTotalTicks();
        MaggotKingCombatTracker tracker = plugin.getCombatTracker();
        boolean prayOff = tracker.isPrayOffActive(tick);
        MaggotKingCombatTracker.OverheadDecision decision = prayOff
                ? MaggotKingCombatTracker.OverheadDecision.PRAY_OFF
                : tracker.getOverheadDecision();

        if (decision == MaggotKingCombatTracker.OverheadDecision.NONE)
        {
            return null;
        }

        int verticalOffset = (getPreferredLocation() == null && getPreferredPosition() == null)
                ? Math.max(0, config.prayerHelperVerticalOffset())
                : 0;

        if (prayOff)
        {
            int width = 82;
            float pulse = HelperOverlayUtils.getAlphaTime();
            int bgAlpha = 140 + (int) (pulse * 90);
            graphics.setColor(new Color(180, 20, 20, bgAlpha));
            graphics.fillRoundRect(0, 0, width, BOX_SIZE, 6, 6);
            graphics.setColor(Color.WHITE);
            graphics.setStroke(new BasicStroke(2f));
            graphics.drawRoundRect(0, 0, width, BOX_SIZE, 6, 6);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            graphics.drawString("PRAY OFF!", 8, 27);
            return new Dimension(width, BOX_SIZE + verticalOffset);
        }

        Prayer prayer = decision.getPrayer();
        if (prayer == null)
        {
            return null;
        }
        boolean active = client.isPrayerActive(prayer);
        Color bg = active ? new Color(20, 120, 40, 175) : new Color(165, 25, 25, 190);
        Color border = active ? new Color(80, 235, 120) : new Color(255, 85, 85);

        graphics.setColor(bg);
        graphics.fillRoundRect(0, 0, BOX_SIZE, BOX_SIZE, 6, 6);
        graphics.setColor(border);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawRoundRect(0, 0, BOX_SIZE, BOX_SIZE, 6, 6);

        int spriteId = HelperOverlayUtils.prayerToSpriteId(prayer);
        if (spriteId > 0)
        {
            BufferedImage img = spriteManager.getSprite(spriteId, 0);
            if (img != null)
            {
                int x = (BOX_SIZE - img.getWidth()) / 2;
                int y = (BOX_SIZE - img.getHeight()) / 2;
                graphics.drawImage(img, x, y, null);
            }
        }

        return new Dimension(BOX_SIZE, BOX_SIZE + verticalOffset);
    }
}
