package net.runelite.client.plugins.microbot.bloodmoonrises.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesConfig;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.CombatStyle;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SiegeSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.SotfaSubMode;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.ToBWave;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesIds;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesPlugin;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Widget highlights (ABOVE_WIDGETS) for the Prayer tab and Inventory items.
 * Reads only cached item IDs/styles from BloodMoonRisesPlugin (never calls getItemDefinition in render).
 */
public class BloodMoonRisesWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;

    private final Client client;
    private final BloodMoonRisesPlugin plugin;
    private final BloodMoonRisesConfig config;

    @Inject
    public BloodMoonRisesWidgetOverlay(
            Client client,
            BloodMoonRisesPlugin plugin,
            BloodMoonRisesConfig config)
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
        if (plugin.getActiveEncounter() == BloodMoonRisesEncounter.NONE)
        {
            return null;
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());
        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);

        if (config.prayerTabMarker() && currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerTabMarkers(graphics);
        }

        if (config.inventoryHighlights() && currentTab == INVENTORY_TAB_INDEX)
        {
            renderInventoryMarkers(graphics);
        }

        return null;
    }

    private void renderPrayerTabMarkers(Graphics2D graphics)
    {
        OverheadDirective directive = plugin.getRequiredOverheadDirective();
        if (directive == OverheadDirective.NONE)
        {
            return;
        }

        if (directive == OverheadDirective.FORCE_OFF_SCREECH)
        {
            Prayer[] overheads = {
                    Prayer.PROTECT_FROM_MAGIC,
                    Prayer.PROTECT_FROM_MISSILES,
                    Prayer.PROTECT_FROM_MELEE,
                    Prayer.SMITE
            };
            for (Prayer p : overheads)
            {
                if (client.isPrayerActive(p))
                {
                    Widget w = client.getWidget(HelperOverlayUtils.prayerToComponentId(p));
                    if (w != null && !w.isHidden())
                    {
                        HelperOverlayUtils.renderWidgetPolygon(graphics, w, Color.RED, true, true);
                        drawLabel(graphics, w.getBounds(), "OFF!", Color.RED);
                    }
                }
            }
            return;
        }

        Prayer requiredPrayer = BloodMoonRisesCombatSolver.directiveToPrayer(directive);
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

    private void renderInventoryMarkers(Graphics2D graphics)
    {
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

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        boolean lowHpBlood = plugin.isHasCongealedBlood() && currentHp <= config.lowHpCongealedBloodThreshold();
        BloodMoonRisesEncounter encounter = plugin.getActiveEncounter();

        for (Widget itemWidget : children)
        {
            if (itemWidget == null || itemWidget.isHidden())
            {
                continue;
            }
            int itemId = itemWidget.getItemId();
            if (itemId <= 0)
            {
                continue;
            }

            if (itemId == BloodMoonRisesIds.ITEM_DARKWOOD_TICK)
            {
                highlightItem(graphics, itemWidget, Color.RED, "CLICK!", true);
            }
            else if (lowHpBlood && itemId == BloodMoonRisesIds.ITEM_CONGEALED_BLOOD)
            {
                highlightItem(graphics, itemWidget, Color.MAGENTA, "FULL HEAL!", true);
            }
            else if (encounter == BloodMoonRisesEncounter.DRAKANS_SIEGE
                    && plugin.getSiegeSubMode() == SiegeSubMode.BRIDGE_PORTALS
                    && itemId == BloodMoonRisesIds.ITEM_BALLISTA)
            {
                highlightItem(graphics, itemWidget, Color.YELLOW, "EQUIP!", true);
            }
            else if (encounter == BloodMoonRisesEncounter.DRAKANS_SIEGE
                    && plugin.getSiegeSubMode() == SiegeSubMode.PALACE_HALL
                    && itemId == BloodMoonRisesIds.ITEM_ENTRY_HALL_POTION)
            {
                highlightItem(graphics, itemWidget, Color.GREEN, "HEAL!", false);
            }
            else
            {
                CombatStyle itemStyle = plugin.getCachedWeaponStyle(itemId);
                if (itemStyle != null && shouldHighlightWeaponStyle(encounter, itemStyle))
                {
                    Color styleColor = itemStyle == CombatStyle.MAGIC ? new Color(80, 175, 255)
                            : itemStyle == CombatStyle.RANGED ? Color.GREEN : Color.WHITE;
                    highlightItem(graphics, itemWidget, styleColor, itemStyle.name(), false);
                }
            }
        }
    }

    private boolean shouldHighlightWeaponStyle(BloodMoonRisesEncounter encounter, CombatStyle style)
    {
        if (encounter == BloodMoonRisesEncounter.THEATRE_GAUNTLET)
        {
            if (plugin.getTobWave() == ToBWave.VASILIAS)
            {
                return style == plugin.getVasiliasStyle();
            }
            if (plugin.getTobWave() == ToBWave.NYLOCAS_WAVE)
            {
                return (style == CombatStyle.MAGIC && !plugin.getTheatreMagicNylocas().isEmpty())
                        || (style == CombatStyle.RANGED && !plugin.getTheatreRangedNylocas().isEmpty())
                        || (style == CombatStyle.MELEE && !plugin.getTheatreMeleeNylocas().isEmpty());
            }
        }
        else if (encounter == BloodMoonRisesEncounter.SOTFA_FOREST
                && plugin.getSotfaSubMode() == SotfaSubMode.FOREST_NYLOCAS)
        {
            return (style == CombatStyle.RANGED && !plugin.getForestRangedNylocas().isEmpty())
                    || (style == CombatStyle.MELEE && !plugin.getForestMeleeNylocas().isEmpty());
        }
        return false;
    }

    private static void highlightItem(Graphics2D graphics, Widget itemWidget, Color color, String label, boolean flash)
    {
        HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, color, true, flash);
        drawLabel(graphics, itemWidget.getBounds(), label, color);
    }

    private static void drawLabel(Graphics2D graphics, Rectangle bounds, String label, Color color)
    {
        if (bounds == null || label == null || label.isEmpty())
        {
            return;
        }
        net.runelite.api.Point pt = new net.runelite.api.Point(bounds.x + 2, bounds.y + 12);
        HelperOverlayUtils.renderTextLocation(graphics, pt, label, color, true);
    }
}
