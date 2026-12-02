package net.runelite.client.plugins.microbot.createhelper.templates;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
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
 * Reusable floating Prayer Helper box positioned ABOVE_CHATBOX_RIGHT.
 * Shows the required overhead prayer icon, active/inactive tint, and optional
 * countdown ticks or short status tag (e.g. "3", "SHIELD", "FIRE!").
 */
public class PrayerHelperOverlayTemplate extends OverlayPanel {

    private static final Color INACTIVE_RED = new Color(255, 0, 0, 55);
    private static final Color ACTIVE_GREEN = new Color(0, 255, 0, 45);

    private final Client client;
    private final SpriteManager spriteManager;

    @Inject
    public PrayerHelperOverlayTemplate(Client client, SpriteManager spriteManager) {
        this.client = client;
        this.spriteManager = spriteManager;

        setResizable(false);
        setPriority(OverlayPriority.HIGH);
        setPosition(OverlayPosition.ABOVE_CHATBOX_RIGHT);
        panelComponent.setOrientation(ComponentOrientation.HORIZONTAL);
        panelComponent.setBorder(new Rectangle(0, 0, 0, 0));
        panelComponent.setGap(new Point(2, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        // Guard with config.prayerHelper() && plugin.isInActiveFight()
        Prayer requiredPrayer = resolveRequiredPrayer();
        if (requiredPrayer == null) {
            return null;
        }

        panelComponent.getChildren().clear();

        boolean active = client.isPrayerActive(requiredPrayer);
        InfoBoxComponent overheadBox = new InfoBoxComponent();
        overheadBox.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(requiredPrayer), 0));
        overheadBox.setBackgroundColor(active ? ACTIVE_GREEN : INACTIVE_RED);
        overheadBox.setPreferredSize(new Dimension(40, 40));

        int countdownTicks = resolveCountdownTicks();
        if (countdownTicks > 0) {
            overheadBox.setText(String.valueOf(countdownTicks));
            overheadBox.setColor(active ? Color.GREEN : Color.YELLOW);
            overheadBox.setOutline(true);
        }

        panelComponent.getChildren().add(overheadBox);
        panelComponent.setPreferredSize(new Dimension(40, 0));
        return super.render(graphics);
    }

    private Prayer resolveRequiredPrayer() {
        return null;
    }

    private int resolveCountdownTicks() {
        return 0;
    }
}
