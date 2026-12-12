package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisModifierState;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisWaveHandler;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.Set;

/**
 * Widget overlay (ABOVE_WIDGETS):
 * 1. Prayer tab marker for required overhead prayer.
 * 2. Inventory gear-switch highlights for Fremennik warband.
 * 3. Intermission Modifier Advisor color-coding the 3 offered modifier cards.
 */
public class FortisWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_SIDE_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;

    private static final int[] INTERMISSION2_BUTTONS = {
            InterfaceID.ColosseumIntermission2.MOD_BUTTON_1,
            InterfaceID.ColosseumIntermission2.MOD_BUTTON_2,
            InterfaceID.ColosseumIntermission2.MOD_BUTTON_3
    };

    private static final int[] REWARD_CHOICES = {
            InterfaceID.ColosseumReward.CHOICE_FIRST,
            InterfaceID.ColosseumReward.CHOICE_SECOND,
            InterfaceID.ColosseumReward.CHOICE_THIRD
    };

    private static final int[] REWARD_TEXTS = {
            InterfaceID.ColosseumReward.CHOICE_FIRST_TEXT,
            InterfaceID.ColosseumReward.CHOICE_SECOND_TEXT,
            InterfaceID.ColosseumReward.CHOICE_THIRD_TEXT
    };

    private final Client client;
    private final FortisColosseumPlugin plugin;
    private final FortisColosseumConfig config;

    @Inject
    public FortisWidgetOverlay(
            Client client,
            FortisColosseumPlugin plugin,
            FortisColosseumConfig config)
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
        if (!plugin.isInsideColosseum())
        {
            return null;
        }

        Font prevFont = graphics.getFont();
        graphics.setFont(FontManager.getRunescapeSmallFont());

        FortisWaveHandler.WaveStateSnapshot snap = plugin.getWaveSnapshot();
        int currentTab = client.getVarcIntValue(VARCLIENT_SIDE_TAB);

        if (config.showWidgetOverlay())
        {
            if (currentTab == PRAYER_TAB_INDEX && snap.getRequiredOverhead() != null)
            {
                renderPrayerTabMarker(graphics, snap.getRequiredOverhead());
            }
            if (currentTab == INVENTORY_TAB_INDEX && !plugin.getHighlightInventorySlots().isEmpty())
            {
                renderInventoryGearHighlights(graphics, plugin.getHighlightInventorySlots());
            }
        }

        if (config.showModifierAdvisor())
        {
            renderModifierAdvisor(graphics, snap.getModifiers());
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderPrayerTabMarker(Graphics2D graphics, Prayer required)
    {
        int componentId = HelperOverlayUtils.prayerToComponentId(required);
        if (componentId == -1)
        {
            return;
        }
        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden())
        {
            boolean active = client.isPrayerActive(required);
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, active ? Color.GREEN : Color.RED, true, !active);
        }
    }

    private void renderInventoryGearHighlights(Graphics2D graphics, Set<Integer> slots)
    {
        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invContainer == null || invContainer.isHidden())
        {
            return;
        }
        Widget[] children = invContainer.getDynamicChildren();
        if (children == null)
        {
            return;
        }
        for (int slot : slots)
        {
            if (slot >= 0 && slot < children.length && children[slot] != null && !children[slot].isHidden())
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, children[slot], Color.CYAN, true, false);
            }
        }
    }

    private void renderModifierAdvisor(Graphics2D graphics, FortisModifierState modifiers)
    {
        boolean hasVenomProt = plugin.isHasVenomProtectionOrCure();

        boolean drewIntermission2 = false;
        for (int btnId : INTERMISSION2_BUTTONS)
        {
            Widget card = client.getWidget(btnId);
            if (card == null || card.isHidden())
            {
                continue;
            }
            Rectangle bounds = card.getBounds();
            if (bounds == null || bounds.isEmpty())
            {
                continue;
            }
            String text = extractWidgetTreeText(card);
            if (text.isEmpty())
            {
                continue;
            }
            drewIntermission2 = true;
            drawAdvisorBadge(graphics, card, bounds, FortisModifierState.rateModifierOffer(text, modifiers, hasVenomProt));
        }

        if (drewIntermission2)
        {
            return;
        }

        for (int i = 0; i < REWARD_CHOICES.length; i++)
        {
            Widget card = client.getWidget(REWARD_CHOICES[i]);
            if (card == null || card.isHidden())
            {
                continue;
            }
            Rectangle bounds = card.getBounds();
            if (bounds == null || bounds.isEmpty())
            {
                continue;
            }
            Widget textWidget = client.getWidget(REWARD_TEXTS[i]);
            String text = textWidget != null ? extractWidgetTreeText(textWidget) : "";
            if (text.isEmpty())
            {
                text = extractWidgetTreeText(card);
            }
            if (!text.isEmpty())
            {
                drawAdvisorBadge(graphics, card, bounds, FortisModifierState.rateModifierOffer(text, modifiers, hasVenomProt));
            }
        }
    }

    private static void drawAdvisorBadge(
            Graphics2D graphics,
            Widget card,
            Rectangle bounds,
            FortisModifierState.ModifierAdvice advice)
    {
        Color color;
        switch (advice.getTier())
        {
            case RECOMMENDED:
                color = new Color(40, 230, 100);
                break;
            case AVOID:
                color = new Color(255, 55, 55);
                break;
            default:
                color = new Color(255, 200, 40);
                break;
        }

        HelperOverlayUtils.renderWidgetPolygon(graphics, card, color, true, advice.getTier() == FortisModifierState.ModifierTier.RECOMMENDED);
        Stroke prevStroke = graphics.getStroke();
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(2.5f));
        graphics.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
        graphics.setStroke(prevStroke);

        String tag = advice.getTier().getTag() + ": " + advice.getReason();
        int tx = bounds.x + 4;
        int ty = Math.max(12, bounds.y + 14);
        graphics.setColor(Color.BLACK);
        graphics.drawString(tag, tx + 1, ty + 1);
        graphics.setColor(color);
        graphics.drawString(tag, tx, ty);
    }

    private static String extractWidgetTreeText(Widget root)
    {
        if (root == null)
        {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        appendWidgetText(root, sb, 0);
        return sb.toString().trim();
    }

    private static void appendWidgetText(Widget w, StringBuilder sb, int depth)
    {
        if (w == null || depth > 4)
        {
            return;
        }
        if (w.getText() != null && !w.getText().isEmpty())
        {
            sb.append(Text.removeTags(w.getText())).append(' ');
        }
        if (w.getName() != null && !w.getName().isEmpty())
        {
            sb.append(Text.removeTags(w.getName())).append(' ');
        }
        Widget[] dyn = w.getDynamicChildren();
        if (dyn != null)
        {
            for (Widget c : dyn) appendWidgetText(c, sb, depth + 1);
        }
        Widget[] stat = w.getStaticChildren();
        if (stat != null)
        {
            for (Widget c : stat) appendWidgetText(c, sb, depth + 1);
        }
        Widget[] nest = w.getNestedChildren();
        if (nest != null)
        {
            for (Widget c : nest) appendWidgetText(c, sb, depth + 1);
        }
    }
}
