package net.runelite.client.plugins.microbot.bloodmoonrises.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.SpriteID;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesPlugin;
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
 * Floating prayer helper box above the chatbox showing the required protection prayer
 * or a high-visibility PRAY OFF screech box.
 */
public class BloodMoonRisesPrayerHelperOverlay extends OverlayPanel
{
    private static final Color INACTIVE_RED = new Color(255, 0, 0, 75);
    private static final Color ACTIVE_GREEN = new Color(0, 255, 0, 50);

    private final Client client;
    private final BloodMoonRisesPlugin plugin;
    private final BloodMoonRisesConfig config;
    private final SpriteManager spriteManager;

    @Inject
    public BloodMoonRisesPrayerHelperOverlay(
            Client client,
            BloodMoonRisesPlugin plugin,
            BloodMoonRisesConfig config,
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
        panelComponent.setGap(new Point(2, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.prayerHelperBox() || plugin.getActiveEncounter() == BloodMoonRisesEncounter.NONE)
        {
            return null;
        }

        OverheadDirective directive = plugin.getRequiredOverheadDirective();
        if (directive == OverheadDirective.NONE)
        {
            return null;
        }

        InfoBoxComponent box = new InfoBoxComponent();
        box.setPreferredSize(new Dimension(52, 48));
        box.setOutline(true);

        if (directive == OverheadDirective.FORCE_OFF_SCREECH)
        {
            boolean anyOverheadOn = plugin.hasAnyOverheadPrayerActive();
            box.setImage(spriteManager.getSprite(SpriteID.PRAYER_PROTECT_FROM_MELEE, 0));
            box.setBackgroundColor(anyOverheadOn ? INACTIVE_RED : ACTIVE_GREEN);
            box.setText(anyOverheadOn ? "OFF!" : "SAFE");
            box.setColor(anyOverheadOn ? Color.RED : Color.GREEN);
        }
        else
        {
            Prayer requiredPrayer = BloodMoonRisesCombatSolver.directiveToPrayer(directive);
            if (requiredPrayer == null)
            {
                return null;
            }
            boolean active = client.isPrayerActive(requiredPrayer);
            box.setImage(spriteManager.getSprite(HelperOverlayUtils.prayerToSpriteId(requiredPrayer), 0));
            box.setBackgroundColor(active ? ACTIVE_GREEN : INACTIVE_RED);
            box.setText(buildLabel());
            box.setColor(active ? Color.WHITE : Color.YELLOW);
        }

        panelComponent.getChildren().add(box);
        panelComponent.setPreferredSize(new Dimension(52, 0));
        return super.render(graphics);
    }

    private String buildLabel()
    {
        if (plugin.getDrakanMagicThreatTicks() > 0)
        {
            return "BOLT!";
        }
        if (plugin.getActiveEncounter() == BloodMoonRisesEncounter.THEATRE_GAUNTLET)
        {
            return plugin.getTobWave() == BloodMoonRisesEncounter.ToBWave.VASILIAS
                    ? plugin.getVasiliasStyle().getDisplayName().toUpperCase()
                    : "TOB";
        }
        if (plugin.getActiveEncounter() == BloodMoonRisesEncounter.WYRD_FIGHT)
        {
            return "WYRD";
        }
        if (plugin.getActiveEncounter() == BloodMoonRisesEncounter.DRAKAN_FIGHT)
        {
            return "DRAKAN";
        }
        return "PRAY";
    }
}
