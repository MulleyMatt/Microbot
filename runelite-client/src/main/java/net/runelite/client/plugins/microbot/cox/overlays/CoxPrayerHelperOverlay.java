package net.runelite.client.plugins.microbot.cox.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxPlugin;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.ComponentOrientation;
import net.runelite.client.ui.overlay.components.InfoBoxComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * Floating ABOVE_CHATBOX_RIGHT prayer box showing the active required overhead prayer
 * and upcoming impact preview across all CoX rooms and Great Olm.
 */
public class CoxPrayerHelperOverlay extends OverlayPanel
{
    private static final Color INACTIVE_RED = new Color(255, 0, 0, 60);
    private static final Color ACTIVE_GREEN = new Color(0, 255, 0, 45);
    private static final Color PREVIEW_AMBER = new Color(255, 190, 0, 45);

    private final Client client;
    private final CoxPlugin plugin;
    private final CoxConfig config;
    private final SpriteManager spriteManager;

    @Inject
    public CoxPrayerHelperOverlay(
            Client client,
            CoxPlugin plugin,
            CoxConfig config,
            SpriteManager spriteManager)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.spriteManager = spriteManager;

        setResizable(false);
        setPriority(OverlayPriority.HIGH);
        setPosition(OverlayPosition.ABOVE_CHATBOX_RIGHT);
        panelComponent.setOrientation(ComponentOrientation.HORIZONTAL);
        panelComponent.setBorder(new Rectangle(0, 0, 0, 0));
        panelComponent.setGap(new Point(3, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showPrayerHelperOverlay() || plugin.getActiveRoom() == null)
        {
            return null;
        }

        CoxRoomSnapshot snap = plugin.getCurrentSnapshot();
        Prayer required = snap.getRequiredOverhead();
        Prayer upcoming = snap.getUpcomingOverhead();
        if (required == null && upcoming == null)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        int width = 0;

        if (required != null)
        {
            InfoBoxComponent box = new InfoBoxComponent();
            box.setImage(spriteManager.getSprite(resolvePrayerSpriteId(required), 0));
            boolean active = client.isPrayerActive(required);
            box.setBackgroundColor(active ? ACTIVE_GREEN : INACTIVE_RED);
            box.setPreferredSize(new Dimension(42, 42));
            box.setText(active ? "ON" : "PRAY");
            box.setColor(active ? Color.GREEN : Color.RED);
            box.setOutline(true);
            panelComponent.getChildren().add(box);
            width += 42;
        }

        if (upcoming != null && upcoming != required && snap.getUpcomingOverheadTicks() > 0)
        {
            InfoBoxComponent nextBox = new InfoBoxComponent();
            nextBox.setImage(spriteManager.getSprite(resolvePrayerSpriteId(upcoming), 0));
            nextBox.setBackgroundColor(PREVIEW_AMBER);
            nextBox.setPreferredSize(new Dimension(38, 38));
            nextBox.setText("+" + snap.getUpcomingOverheadTicks() + "t");
            nextBox.setColor(Color.YELLOW);
            nextBox.setOutline(true);
            panelComponent.getChildren().add(nextBox);
            width += 42;
        }

        if (width == 0)
        {
            return null;
        }
        panelComponent.setPreferredSize(new Dimension(width, 0));
        return super.render(graphics);
    }

    private static int resolvePrayerSpriteId(Prayer prayer)
    {
        if (prayer == Prayer.REDEMPTION)
        {
            return net.runelite.api.SpriteID.PRAYER_REDEMPTION;
        }
        return HelperOverlayUtils.prayerToSpriteId(prayer);
    }
}
