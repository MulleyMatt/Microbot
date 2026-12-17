package net.runelite.client.plugins.microbot.doom.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.doom.DoomConfig;
import net.runelite.client.plugins.microbot.doom.DoomGearSwitcher;
import net.runelite.client.plugins.microbot.doom.DoomPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.Map;
import java.util.Set;

/**
 * Widget overlay (ABOVE_WIDGETS) highlighting:
 * 1. Required overhead prayer on the Prayer tab.
 * 2. Inventory gear switches for the current Doom phase or targeted larva, or steady
 *    attack-style highlights on inventory weapons when Auto Gear Switching is off.
 * 3. Death Charge spell icon when ready on the Arceuus spellbook.
 */
public class DoomWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int MAGIC_TAB_INDEX = 6;
    private static final Color DEATH_CHARGE_COLOR = new Color(170, 95, 255);
    private static final Color GEAR_SWITCH_COLOR = new Color(0, 215, 255);
    private static final Color DEFAULT_RANGED_COLOR = new Color(45, 225, 95);
    private static final Color DEFAULT_MAGIC_COLOR = new Color(65, 170, 255);
    private static final Color DEFAULT_MELEE_COLOR = new Color(165, 15, 20);
    private static final Color DEFAULT_MELEE_SPEC_COLOR = new Color(255, 120, 120);
    private static final int STYLE_FILL_ALPHA = 70;

    private final Client client;
    private final DoomPlugin plugin;
    private final DoomConfig config;

    @Inject
    public DoomWidgetOverlay(Client client, DoomPlugin plugin, DoomConfig config)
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
        if (!config.highlightWidgetIndicators())
        {
            return null;
        }

        boolean inArena = plugin.isInDoomArena();
        boolean inActiveFight = plugin.isInActiveFight();
        if (!inArena && !inActiveFight)
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());
        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);

        if (currentTab == PRAYER_TAB_INDEX && inActiveFight)
        {
            renderPrayerMarker(graphics);
        }
        else if (currentTab == INVENTORY_TAB_INDEX)
        {
            if (!config.autoGearSwitch() && config.highlightManualWeaponStyles())
            {
                renderManualWeaponStyleHighlights(graphics);
            }
            else if (inActiveFight)
            {
                renderInventorySwitchHighlights(graphics);
            }
        }
        else if (currentTab == MAGIC_TAB_INDEX && inActiveFight && plugin.isDeathChargeReady())
        {
            Widget dcWidget = client.getWidget(InterfaceID.MagicSpellbook.DEATH_CHARGE);
            if (dcWidget != null && !dcWidget.isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, dcWidget, DEATH_CHARGE_COLOR, true, true);
            }
        }

        return null;
    }

    private void renderPrayerMarker(Graphics2D graphics)
    {
        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        int componentId = HelperOverlayUtils.prayerToComponentId(requiredPrayer);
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

    private void renderInventorySwitchHighlights(Graphics2D graphics)
    {
        Set<Integer> targetIds = plugin.getDesiredInventorySwitchItemIds();
        if (targetIds.isEmpty())
        {
            return;
        }
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invWidget == null || invWidget.isHidden())
        {
            return;
        }
        Widget[] children = invWidget.getDynamicChildren();
        if (children == null)
        {
            return;
        }
        for (Widget child : children)
        {
            if (child != null && !child.isHidden() && targetIds.contains(child.getItemId()))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, child, GEAR_SWITCH_COLOR, true, true);
            }
        }
    }

    private void renderManualWeaponStyleHighlights(Graphics2D graphics)
    {
        Map<Integer, DoomGearSwitcher.WeaponStyleHighlight> styleMap = plugin.getManualWeaponStyleHighlights();
        if (styleMap == null || styleMap.isEmpty())
        {
            return;
        }
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invWidget == null || invWidget.isHidden())
        {
            return;
        }
        Widget[] children = invWidget.getDynamicChildren();
        if (children == null || children.length == 0)
        {
            children = invWidget.getChildren();
        }
        if (children == null)
        {
            return;
        }
        for (Widget child : children)
        {
            if (child == null || child.isHidden() || child.getItemId() <= 0)
            {
                continue;
            }
            DoomGearSwitcher.WeaponStyleHighlight style = styleMap.get(child.getItemId());
            if (style == null)
            {
                continue;
            }
            Color color = resolveStyleColor(style, config);
            if (color != null)
            {
                renderWeaponStyleBox(graphics, child, color);
            }
        }
    }

    public static Color resolveStyleColor(DoomGearSwitcher.WeaponStyleHighlight style, DoomConfig config)
    {
        if (style == null)
        {
            return null;
        }
        switch (style)
        {
            case RANGED:
                return config != null && config.rangedWeaponHighlightColor() != null
                        ? config.rangedWeaponHighlightColor()
                        : DEFAULT_RANGED_COLOR;
            case MAGIC:
                return config != null && config.magicWeaponHighlightColor() != null
                        ? config.magicWeaponHighlightColor()
                        : DEFAULT_MAGIC_COLOR;
            case MELEE:
                return config != null && config.meleeWeaponHighlightColor() != null
                        ? config.meleeWeaponHighlightColor()
                        : DEFAULT_MELEE_COLOR;
            case MELEE_SPEC:
                return config != null && config.meleeSpecWeaponHighlightColor() != null
                        ? config.meleeSpecWeaponHighlightColor()
                        : DEFAULT_MELEE_SPEC_COLOR;
            default:
                return null;
        }
    }

    private static void renderWeaponStyleBox(Graphics2D graphics, Widget widget, Color color)
    {
        if (graphics == null || widget == null || color == null)
        {
            return;
        }
        Rectangle bounds = widget.getBounds();
        if (bounds == null || bounds.isEmpty())
        {
            return;
        }
        Stroke originalStroke = graphics.getStroke();
        try
        {
            graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), STYLE_FILL_ALPHA));
            graphics.fill(bounds);
            graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 255));
            graphics.setStroke(new BasicStroke(2.0f));
            graphics.draw(bounds);
        }
        finally
        {
            graphics.setStroke(originalStroke);
        }
    }
}
