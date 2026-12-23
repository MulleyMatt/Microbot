package net.runelite.client.plugins.microbot.maggotking.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingCombatTracker;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingConfig;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingIds;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingPlugin;
import net.runelite.client.plugins.microbot.maggotking.MaggotKingStep;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Map;

/**
 * Unified ABOVE_WIDGETS overlay highlighting Prayer tab icons (required prayer or active-prayer
 * OFF alert during Screech) and inventory items (manual style-colored weapons when Auto Gear
 * Switch is off, Drakan's medallion during teleport step, Stymphike tartare, Dull ancient medal).
 */
public class MaggotKingWidgetOverlay extends Overlay
{
    private static final Color COLOR_RANGED = new Color(60, 220, 100);
    private static final Color COLOR_MAGIC = new Color(75, 165, 255);
    private static final Color COLOR_MELEE = new Color(175, 35, 35);
    private static final Color COLOR_MELEE_SPEC = new Color(255, 110, 110);
    private static final Color COLOR_LARVAE_BOW = new Color(0, 235, 255);
    private static final Color COLOR_TELEPORT = new Color(195, 120, 255);
    private static final Color COLOR_SUPPLY = new Color(255, 200, 70);

    private final Client client;
    private final MaggotKingPlugin plugin;
    private final MaggotKingConfig config;

    @Inject
    public MaggotKingWidgetOverlay(Client client, MaggotKingPlugin plugin, MaggotKingConfig config)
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
        if (!config.showWidgetOverlay())
        {
            return null;
        }

        int activeTab = client.getVarcIntValue(171);
        if (activeTab == 5 && plugin.isFightActive())
        {
            renderPrayerTabHighlight(graphics);
        }
        else if (activeTab == 3)
        {
            renderInventoryHighlights(graphics);
        }
        return null;
    }

    private void renderPrayerTabHighlight(Graphics2D graphics)
    {
        int tick = plugin.getTotalTicks();
        MaggotKingCombatTracker tracker = plugin.getCombatTracker();
        if (tracker.isPrayOffActive(tick))
        {
            Prayer[] overheads = {Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MISSILES, Prayer.PROTECT_FROM_MELEE};
            for (Prayer p : overheads)
            {
                if (client.isPrayerActive(p))
                {
                    Widget w = client.getWidget(HelperOverlayUtils.prayerToComponentId(p));
                    if (w != null && !w.isHidden())
                    {
                        HelperOverlayUtils.renderWidgetPolygon(graphics, w, Color.RED, true, true);
                        drawWidgetTag(graphics, w, "OFF", Color.WHITE);
                    }
                }
            }
            return;
        }

        Prayer needed = tracker.getOverheadDecision().getPrayer();
        if (needed == null)
        {
            return;
        }
        Widget w = client.getWidget(HelperOverlayUtils.prayerToComponentId(needed));
        if (w == null || w.isHidden())
        {
            return;
        }
        boolean active = client.isPrayerActive(needed);
        Color color = active ? COLOR_RANGED : Color.RED;
        HelperOverlayUtils.renderWidgetPolygon(graphics, w, color, true, !active);
    }

    private void renderInventoryHighlights(Graphics2D graphics)
    {
        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invContainer == null || invContainer.isHidden())
        {
            return;
        }
        Widget[] children = invContainer.getDynamicChildren();
        if (children == null || children.length == 0)
        {
            return;
        }

        boolean showManualWeapons = !config.autoGearSwitch() && config.manualWeaponStyleHighlights();
        Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> styleMap = plugin.getManualWeaponHighlights();
        boolean airborneLarva = plugin.isFightActive() && plugin.getCombatTracker().hasAirborneLarva();
        boolean needDrakans = plugin.getCurrentStep() == MaggotKingStep.TELEPORT_TO_CASTLE_DRAKAN;

        for (Widget item : children)
        {
            if (item == null || item.isHidden() || item.getItemId() <= 0)
            {
                continue;
            }
            int itemId = item.getItemId();
            if (needDrakans && itemId == MaggotKingIds.ITEM_DRAKANS_MEDALLION)
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, item, COLOR_TELEPORT, true, true);
                continue;
            }
            if (plugin.isFightActive() && (itemId == MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL || itemId == MaggotKingIds.ITEM_STYMPHIKE_TARTARE))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, item, COLOR_SUPPLY, true, false);
                continue;
            }
            if (showManualWeapons && styleMap != null && !styleMap.isEmpty())
            {
                HelperGearSwitcher.WeaponStyleHighlight style = styleMap.get(itemId);
                if (style != null)
                {
                    Color c = airborneLarva && style == HelperGearSwitcher.WeaponStyleHighlight.RANGED
                            ? COLOR_LARVAE_BOW
                            : styleColor(style);
                    HelperOverlayUtils.renderWidgetPolygon(graphics, item, c, true, airborneLarva && style == HelperGearSwitcher.WeaponStyleHighlight.RANGED);
                }
            }
        }
    }

    private static Color styleColor(HelperGearSwitcher.WeaponStyleHighlight style)
    {
        switch (style)
        {
            case RANGED:
                return COLOR_RANGED;
            case MAGIC:
                return COLOR_MAGIC;
            case MELEE_SPEC:
                return COLOR_MELEE_SPEC;
            case MELEE:
            default:
                return COLOR_MELEE;
        }
    }

    private static void drawWidgetTag(Graphics2D graphics, Widget widget, String text, Color color)
    {
        Rectangle b = widget.getBounds();
        if (b == null || b.width <= 0 || b.height <= 0)
        {
            return;
        }
        graphics.setColor(color);
        graphics.drawString(text, b.x + 6, b.y + b.height - 6);
    }
}
