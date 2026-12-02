package net.runelite.client.plugins.microbot.whisperer.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.whisperer.WhispererConfig;
import net.runelite.client.plugins.microbot.whisperer.WhispererPlugin;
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
import java.util.List;

/**
 * Floating Prayer Helper strip above the chatbox showing the active required overhead prayer
 * plus upcoming queued projectile styles and impact tick countdowns in exact arrival order.
 */
public class WhispererPrayerHelperOverlay extends OverlayPanel
{
    private static final Color INACTIVE_RED = new Color(255, 0, 0, 55);
    private static final Color ACTIVE_GREEN = new Color(0, 255, 0, 45);
    private static final Color QUEUE_MAGIC_TINT = new Color(0, 170, 255, 45);
    private static final Color QUEUE_RANGE_TINT = new Color(0, 220, 110, 45);
    private static final Color QUEUE_MELEE_TINT = new Color(255, 140, 0, 45);

    private final Client client;
    private final WhispererPlugin plugin;
    private final WhispererConfig config;
    private final SpriteManager spriteManager;

    @Inject
    public WhispererPrayerHelperOverlay(
            Client client,
            WhispererPlugin plugin,
            WhispererConfig config,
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
        if (!config.prayerHelper() || !plugin.isInActiveFight())
        {
            return null;
        }

        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        if (requiredPrayer == null)
        {
            return null;
        }

        panelComponent.getChildren().clear();

        InfoBoxComponent primaryBox = new InfoBoxComponent();
        primaryBox.setImage(spriteManager.getSprite(prayerToSpriteId(requiredPrayer), 0));
        boolean prayerActive = client.isPrayerActive(requiredPrayer);
        primaryBox.setBackgroundColor(prayerActive ? ACTIVE_GREEN : INACTIVE_RED);
        primaryBox.setPreferredSize(new Dimension(40, 40));

        int nextTicks = plugin.getNextProjectileImpactTicks();
        if (nextTicks > 0)
        {
            primaryBox.setText(nextTicks + "t");
            primaryBox.setColor(prayerActive ? Color.GREEN : Color.YELLOW);
            primaryBox.setOutline(true);
        }
        panelComponent.getChildren().add(primaryBox);

        List<WhispererPlugin.IncomingProjectileThreat> queue = plugin.getOrderedIncomingProjectiles();
        int maxBoxes = Math.max(1, config.showVolleyQueueCount());
        int shown = 1;
        for (int i = 1; i < queue.size() && shown < maxBoxes; i++)
        {
            WhispererPlugin.IncomingProjectileThreat queued = queue.get(i);
            InfoBoxComponent queuedBox = new InfoBoxComponent();
            queuedBox.setImage(spriteManager.getSprite(prayerToSpriteId(queued.getPrayer()), 0));
            queuedBox.setBackgroundColor(queueTintForPrayer(queued.getPrayer()));
            queuedBox.setPreferredSize(new Dimension(32, 32));
            int ticks = Math.max(1, (queued.getRemainingCycles() + 29) / 30);
            queuedBox.setText(ticks + "t");
            queuedBox.setColor(Color.WHITE);
            queuedBox.setOutline(true);
            panelComponent.getChildren().add(queuedBox);
            shown++;
        }

        int totalWidth = 40 + (shown - 1) * 35;
        panelComponent.setPreferredSize(new Dimension(totalWidth, 0));
        return super.render(graphics);
    }

    private static Color queueTintForPrayer(Prayer prayer)
    {
        if (prayer == Prayer.PROTECT_FROM_MISSILES)
        {
            return QUEUE_RANGE_TINT;
        }
        if (prayer == Prayer.PROTECT_FROM_MELEE)
        {
            return QUEUE_MELEE_TINT;
        }
        return QUEUE_MAGIC_TINT;
    }

    public static int prayerToSpriteId(Prayer prayer)
    {
        return HelperOverlayUtils.prayerToSpriteId(prayer);
    }
}
