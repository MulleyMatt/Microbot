package net.runelite.client.plugins.microbot.madangel.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker;
import net.runelite.client.plugins.microbot.madangel.MadAngelConfig;
import net.runelite.client.plugins.microbot.madangel.MadAngelPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Map;

/**
 * Unified ABOVE_WIDGETS overlay highlighting Prayerbook overheads, Magic Death Charge,
 * Combat Auto-Retaliate warning button, and Inventory weapon/spec switch slots.
 */
public class MadAngelWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_CURRENT_TAB = 171;
    private static final int COMBAT_TAB_INDEX = 0;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int MAGIC_TAB_INDEX = 6;

    private static final Color DEATH_CHARGE_COLOR = new Color(170, 95, 255);
    private static final Color SPEC_PROMPT_COLOR = new Color(0, 225, 255);
    private static final Color MELEE_COLOR = new Color(165, 15, 20);
    private static final Color MELEE_SPEC_COLOR = new Color(255, 120, 120);
    private static final Color RANGED_COLOR = new Color(45, 225, 95);
    private static final Color MAGIC_COLOR = new Color(65, 170, 255);
    private static final Color RETALIATE_WARN_COLOR = new Color(255, 65, 65);

    private final Client client;
    private final MadAngelPlugin plugin;
    private final MadAngelConfig config;

    @Inject
    public MadAngelWidgetOverlay(Client client, MadAngelPlugin plugin, MadAngelConfig config)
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
        if (!config.showWidgetOverlay() || client == null)
        {
            return null;
        }

        int currentTab = client.getVarcIntValue(VARCLIENT_CURRENT_TAB);
        if (currentTab == COMBAT_TAB_INDEX && config.warnAutoRetaliateOn() && plugin.isAutoRetaliateOn()
                && (plugin.isFightActive() || plugin.isInCathedralRegion()))
        {
            Widget retaliate = client.getWidget(InterfaceID.CombatInterface.RETALIATE);
            if (retaliate != null && !retaliate.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, retaliate, RETALIATE_WARN_COLOR, true, true);
            }
            return null;
        }

        if (!plugin.isFightActive())
        {
            return null;
        }

        if (currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerHighlight(graphics);
        }
        else if (currentTab == MAGIC_TAB_INDEX && plugin.isDeathChargeReady())
        {
            Widget dc = client.getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE);
            if (dc != null && !dc.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, dc, DEATH_CHARGE_COLOR, true, true);
            }
        }
        else if (currentTab == INVENTORY_TAB_INDEX)
        {
            renderInventoryHighlights(graphics);
        }

        return null;
    }

    private void renderPrayerHighlight(Graphics2D graphics)
    {
        MadAngelCombatTracker.OverheadDecision decision = plugin.getLatestOverheadDecision();
        Prayer target = (decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_PARRY_NOW
                || decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_CAMP
                || decision == MadAngelCombatTracker.OverheadDecision.PROTECT_MAGIC_BLAST_FALLBACK
                || plugin.isSmiteManualParryUrgent())
                ? Prayer.PROTECT_FROM_MAGIC
                : Prayer.PROTECT_FROM_MELEE;

        int componentId = HelperOverlayUtils.prayerToComponentId(target);
        if (componentId <= 0)
        {
            return;
        }
        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget == null || prayerWidget.isHidden())
        {
            return;
        }
        boolean active = client.isPrayerActive(target);
        Color color = active ? new Color(75, 235, 115) : new Color(255, 75, 75);
        HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, !active, true);
    }

    private void renderInventoryHighlights(Graphics2D graphics)
    {
        Widget inv = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (inv == null || inv.isHidden())
        {
            return;
        }
        Widget[] children = inv.getDynamicChildren();
        if (children == null)
        {
            return;
        }
        Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> highlights = plugin.getManualWeaponHighlights();
        if (highlights == null || highlights.isEmpty())
        {
            return;
        }
        boolean specPrompt = plugin.shouldRecommendSpecSwitch();
        boolean manualColors = !config.autoGearSwitch() && config.showManualWeaponHighlights();

        for (Map.Entry<Integer, HelperGearSwitcher.WeaponStyleHighlight> entry : highlights.entrySet())
        {
            int slot = entry.getKey();
            if (slot < 0 || slot >= children.length || children[slot] == null || children[slot].isHidden())
            {
                continue;
            }
            HelperGearSwitcher.WeaponStyleHighlight style = entry.getValue();
            if (specPrompt && style == HelperGearSwitcher.WeaponStyleHighlight.MELEE_SPEC)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, children[slot], SPEC_PROMPT_COLOR, true, true);
            }
            else if (manualColors)
            {
                Color color = colorForStyle(style);
                HelperOverlayUtils.renderWidgetPolygon(graphics, children[slot], color, true, false);
            }
        }
    }

    private static Color colorForStyle(HelperGearSwitcher.WeaponStyleHighlight style)
    {
        if (style == null)
        {
            return MELEE_COLOR;
        }
        switch (style)
        {
            case RANGED:
                return RANGED_COLOR;
            case MAGIC:
                return MAGIC_COLOR;
            case MELEE_SPEC:
                return MELEE_SPEC_COLOR;
            case MELEE:
            default:
                return MELEE_COLOR;
        }
    }
}
