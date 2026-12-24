package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.plugins.microbot.bossrecorder.BossFightStateMachine.State;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * Compact optional REC/ARMED status badge reading only a volatile state snapshot.
 */
public class BossRecorderStatusOverlay extends OverlayPanel
{
    private static final Color REC_COLOR = new Color(235, 70, 70);
    private static final Color ARMED_COLOR = new Color(240, 185, 65);

    private final BossRecorderPlugin plugin;
    private final BossRecorderConfig config;

    @Inject
    public BossRecorderStatusOverlay(BossRecorderPlugin plugin, BossRecorderConfig config)
    {
        super(plugin);
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showStatusBadge())
        {
            return null;
        }
        BossRecorderPlugin.StatusSnapshot snapshot = plugin.getStatusSnapshot();
        if (snapshot == null || snapshot.getState() == State.IDLE)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        String label;
        Color color;
        if (snapshot.getState() == State.ARMED_BUFFERING)
        {
            label = "ARMED";
            color = ARMED_COLOR;
        }
        else
        {
            long elapsedSec = Math.max(0L, (System.currentTimeMillis() - snapshot.getRecordingStartMs()) / 1000L);
            long mins = elapsedSec / 60L;
            long secs = elapsedSec % 60L;
            label = String.format("REC %02d:%02d", mins, secs);
            color = REC_COLOR;
        }

        String encounter = snapshot.getEncounterName() != null ? snapshot.getEncounterName() : "Boss";
        panelComponent.getChildren().add(LineComponent.builder()
            .left(label)
            .leftColor(color)
            .right(encounter)
            .rightColor(Color.WHITE)
            .build());
        return super.render(graphics);
    }
}
