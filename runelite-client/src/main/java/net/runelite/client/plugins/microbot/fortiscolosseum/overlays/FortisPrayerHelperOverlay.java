package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisPrayerEngine;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditHandler;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisWaveHandler;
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
 * Floating prayer box above chatbox showing required overhead prayer and
 * immediate next-flick preview for Manticores and offticked stacks.
 */
public class FortisPrayerHelperOverlay extends OverlayPanel
{
    private static final Color INACTIVE_RED = new Color(255, 0, 0, 60);
    private static final Color ACTIVE_GREEN = new Color(0, 255, 0, 45);
    private static final Color PREVIEW_AMBER = new Color(255, 190, 0, 45);

    private final Client client;
    private final FortisColosseumPlugin plugin;
    private final FortisColosseumConfig config;
    private final SpriteManager spriteManager;

    @Inject
    public FortisPrayerHelperOverlay(
            Client client,
            FortisColosseumPlugin plugin,
            FortisColosseumConfig config,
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
        if (!config.showPrayerHelper() || !plugin.isInsideColosseum())
        {
            return null;
        }

        FortisWaveHandler.WaveStateSnapshot snap = plugin.getWaveSnapshot();
        if (snap.getWaveNumber() >= 12 || snap.isSolPresent())
        {
            return renderSolPrayerBox(graphics, plugin.getSolSnapshot());
        }

        Prayer required = snap.getRequiredOverhead();
        FortisPrayerEngine.ScheduledThreat upcoming = snap.getUpcomingThreat();

        if (required == null && upcoming == null)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        int width = 0;

        if (required != null)
        {
            InfoBoxComponent box = new InfoBoxComponent();
            box.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(required), 0));
            boolean active = client.isPrayerActive(required);
            box.setBackgroundColor(active ? ACTIVE_GREEN : INACTIVE_RED);
            box.setPreferredSize(new Dimension(42, 42));
            box.setText(active ? "ON" : "PRAY");
            box.setColor(active ? Color.GREEN : Color.RED);
            box.setOutline(true);
            panelComponent.getChildren().add(box);
            width += 42;
        }

        if (upcoming != null && upcoming.getPrayer() != null && upcoming.getPrayer() != required)
        {
            int deltaTicks = Math.max(1, upcoming.getDueTick() - client.getTickCount());
            if (deltaTicks <= 3)
            {
                InfoBoxComponent nextBox = new InfoBoxComponent();
                nextBox.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(upcoming.getPrayer()), 0));
                nextBox.setBackgroundColor(PREVIEW_AMBER);
                nextBox.setPreferredSize(new Dimension(38, 38));
                nextBox.setText("+" + deltaTicks + "t");
                nextBox.setColor(Color.YELLOW);
                nextBox.setOutline(true);
                panelComponent.getChildren().add(nextBox);
                width += 42;
            }
        }

        if (width == 0)
        {
            return null;
        }
        panelComponent.setPreferredSize(new Dimension(width, 0));
        return super.render(graphics);
    }

    private Dimension renderSolPrayerBox(
            Graphics2D graphics,
            FortisSolHereditHandler.SolStateSnapshot solSnap)
    {
        if (!solSnap.isSolPresent() || solSnap.isSolDead())
        {
            return null;
        }
        panelComponent.getChildren().clear();

        if (solSnap.isWantProtectMeleeNow())
        {
            boolean active = client.isPrayerActive(Prayer.PROTECT_FROM_MELEE);
            InfoBoxComponent box = new InfoBoxComponent();
            box.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(Prayer.PROTECT_FROM_MELEE), 0));
            box.setBackgroundColor(active ? ACTIVE_GREEN : INACTIVE_RED);
            box.setPreferredSize(new Dimension(46, 46));
            box.setText("PARRY!");
            box.setColor(active ? Color.GREEN : Color.RED);
            box.setOutline(true);
            panelComponent.getChildren().add(box);
            panelComponent.setPreferredSize(new Dimension(46, 0));
            return super.render(graphics);
        }

        if (solSnap.isWantOverheadsOff())
        {
            Prayer activeOverhead = findActiveOverhead();
            if (activeOverhead != null)
            {
                InfoBoxComponent offBox = new InfoBoxComponent();
                offBox.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(activeOverhead), 0));
                offBox.setBackgroundColor(INACTIVE_RED);
                offBox.setPreferredSize(new Dimension(44, 44));
                offBox.setText("OFF!");
                offBox.setColor(Color.RED);
                offBox.setOutline(true);
                panelComponent.getChildren().add(offBox);
                panelComponent.setPreferredSize(new Dimension(44, 0));
                return super.render(graphics);
            }
        }

        if (solSnap.getTripleParry().isActive() && solSnap.getTripleParry().getTicksUntilNextHit() > 0)
        {
            InfoBoxComponent nextBox = new InfoBoxComponent();
            nextBox.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(Prayer.PROTECT_FROM_MELEE), 0));
            nextBox.setBackgroundColor(PREVIEW_AMBER);
            nextBox.setPreferredSize(new Dimension(40, 40));
            nextBox.setText("+" + solSnap.getTripleParry().getTicksUntilNextHit() + "t");
            nextBox.setColor(Color.YELLOW);
            nextBox.setOutline(true);
            panelComponent.getChildren().add(nextBox);
            panelComponent.setPreferredSize(new Dimension(42, 0));
            return super.render(graphics);
        }

        return null;
    }

    private Prayer findActiveOverhead()
    {
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
        {
            return Prayer.PROTECT_FROM_MELEE;
        }
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
        {
            return Prayer.PROTECT_FROM_MAGIC;
        }
        if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
        {
            return Prayer.PROTECT_FROM_MISSILES;
        }
        return null;
    }
}
