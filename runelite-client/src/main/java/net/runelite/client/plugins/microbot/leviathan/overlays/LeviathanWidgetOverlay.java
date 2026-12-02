package net.runelite.client.plugins.microbot.leviathan.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.leviathan.LeviathanConfig;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPhase;
import net.runelite.client.plugins.microbot.leviathan.LeviathanPlugin;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/**
 * Widget highlights (ABOVE_WIDGETS):
 * 1. Prayer tab marker for the required overhead prayer during combat.
 * 2. Ancient Magicks Shadow spell highlight for stunning Leviathan.
 */
public class LeviathanWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int MAGIC_TAB_INDEX = 6;
    private static final Color SHADOW_SPELL_COLOR = new Color(170, 85, 255);

    private final Client client;
    private final LeviathanPlugin plugin;
    private final LeviathanConfig config;

    @Inject
    public LeviathanWidgetOverlay(Client client, LeviathanPlugin plugin, LeviathanConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.isInLeviathanArena())
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());
        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);

        if (config.prayerMarker() && plugin.isInActiveFight() && currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerMarker(graphics);
        }

        if (config.highlightShadowSpell()
                && plugin.isInActiveFight()
                && !plugin.isEnraged()
                && plugin.getPhase() != LeviathanPhase.STUNNED
                && currentTab == MAGIC_TAB_INDEX
                && client.getVarbitValue(VarbitID.SPELLBOOK) == Rs2Spellbook.ANCIENT.getValue())
        {
            renderShadowSpellHighlight(graphics);
        }

        return null;
    }

    private void renderPrayerMarker(Graphics2D graphics)
    {
        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        int componentId = prayerToComponentId(requiredPrayer);
        if (componentId == -1)
        {
            return;
        }

        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden())
        {
            boolean active = client.isPrayerActive(requiredPrayer);
            Color color = active ? Color.GREEN : Color.RED;
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    private void renderShadowSpellHighlight(Graphics2D graphics)
    {
        LeviathanConfig.ShadowSpellTier tier = config.shadowSpellTier() != null
                ? config.shadowSpellTier()
                : LeviathanConfig.ShadowSpellTier.SHADOW_RUSH;
        Widget spellWidget = client.getWidget(tier.getSpellWidgetId());
        if (spellWidget != null && !spellWidget.isHidden())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, spellWidget, SHADOW_SPELL_COLOR, true, true);
        }
    }

    public static int prayerToComponentId(Prayer prayer)
    {
        return HelperOverlayUtils.prayerToComponentId(prayer);
    }
}
