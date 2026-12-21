package net.runelite.client.plugins.microbot.fortiscolosseum.overlays;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumConfig;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisColosseumPlugin;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisModifierState;
import net.runelite.client.plugins.microbot.fortiscolosseum.FortisSolHereditHandler;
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
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Widget overlay (ABOVE_WIDGETS):
 * 1. Prayer tab marker for required overhead prayer.
 * 2. Inventory gear-switch highlights for Fremennik warband.
 * 3. Intermission Modifier Advisor with compact #1/#2/#3 button pills and a ranked legend panel.
 */
public class FortisWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_SIDE_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int EQUIPMENT_TAB_INDEX = 4;
    private static final int PRAYER_TAB_INDEX = 5;

    private static final Color BRIGHT_GREEN = new Color(40, 230, 100);
    private static final Color MUTED_GREEN = new Color(46, 168, 88);
    private static final Color BRIGHT_AMBER = new Color(255, 200, 40);
    private static final Color MUTED_AMBER = new Color(212, 167, 44);
    private static final Color BRIGHT_RED = new Color(255, 55, 55);
    private static final Color MUTED_RED = new Color(224, 64, 64);

    private static final Color PILL_BG = new Color(12, 12, 12, 230);
    private static final Color PANEL_BG = new Color(18, 16, 14, 235);
    private static final Color PANEL_BORDER = new Color(140, 120, 80);
    private static final Color HEADER_GOLD = new Color(255, 205, 85);

    private static final int PANEL_PADDING_X = 9;
    private static final int PANEL_PADDING_Y = 8;
    private static final int PANEL_LINE_HEIGHT = 15;
    private static final int PANEL_GAP_Y = 18;
    private static final int CANVAS_MARGIN = 6;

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

    @Value
    public static class OfferSlotBounds
    {
        int slotIndex;
        Rectangle bounds;
    }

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
            if (snap.getWaveNumber() >= 12 || snap.isSolPresent())
            {
                FortisSolHereditHandler.SolStateSnapshot solSnap = plugin.getSolSnapshot();
                if (currentTab == EQUIPMENT_TAB_INDEX && solSnap.isGrappleActive() && solSnap.getGrappleTarget() != null)
                {
                    Widget slotWidget = client.getWidget(solSnap.getGrappleTarget().getWidgetId());
                    if (slotWidget != null && !slotWidget.isHidden())
                    {
                        Color color = solSnap.isGrapplePerfectParryTick() ? BRIGHT_GREEN : BRIGHT_RED;
                        HelperOverlayUtils.renderWidgetPolygon(graphics, slotWidget, color, true, true);
                    }
                }
                if (currentTab == PRAYER_TAB_INDEX && solSnap.isSolPresent() && !solSnap.isSolDead())
                {
                    if (solSnap.isWantProtectMeleeNow())
                    {
                        renderPrayerTabMarker(graphics, Prayer.PROTECT_FROM_MELEE);
                    }
                    else if (solSnap.isWantOverheadsOff())
                    {
                        renderSolOverheadOffMarkers(graphics);
                    }
                }
            }
            else if (currentTab == PRAYER_TAB_INDEX && snap.getRequiredOverhead() != null)
            {
                renderPrayerTabMarker(graphics, snap.getRequiredOverhead());
            }
            if (currentTab == INVENTORY_TAB_INDEX && (!plugin.getHighlightInventorySlots().isEmpty() || plugin.getHighlightConsumableSlot() >= 0))
            {
                renderInventoryGearHighlights(graphics, plugin.getHighlightInventorySlots(), plugin.getHighlightConsumableSlot());
            }
        }

        if (config.showModifierAdvisor())
        {
            renderModifierAdvisor(graphics, snap.getModifiers());
        }

        graphics.setFont(prevFont);
        return null;
    }

    private void renderSolOverheadOffMarkers(Graphics2D graphics)
    {
        Prayer[] overheads = {Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MISSILES};
        for (Prayer overhead : overheads)
        {
            if (client.isPrayerActive(overhead))
            {
                int componentId = HelperOverlayUtils.prayerToComponentId(overhead);
                if (componentId == -1)
                {
                    continue;
                }
                Widget w = client.getWidget(componentId);
                if (w != null && !w.isHidden())
                {
                    HelperOverlayUtils.renderWidgetPolygon(graphics, w, BRIGHT_RED, true, true);
                }
            }
        }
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

    private void renderInventoryGearHighlights(Graphics2D graphics, Set<Integer> slots, int consumableSlot)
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
        if (consumableSlot >= 0 && consumableSlot < children.length
                && children[consumableSlot] != null && !children[consumableSlot].isHidden())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, children[consumableSlot], BRIGHT_AMBER, true, false);
        }
    }

    private void renderModifierAdvisor(Graphics2D graphics, FortisModifierState modifiers)
    {
        boolean hasVenomProt = plugin.isHasVenomProtectionOrCure();

        List<OfferSlotBounds> slots = new ArrayList<>();
        List<String> offerTexts = new ArrayList<>();

        for (int i = 0; i < INTERMISSION2_BUTTONS.length; i++)
        {
            Widget card = client.getWidget(INTERMISSION2_BUTTONS[i]);
            if (card == null || card.isHidden())
            {
                offerTexts.add("");
                continue;
            }
            Rectangle bounds = card.getBounds();
            if (bounds == null || bounds.isEmpty())
            {
                offerTexts.add("");
                continue;
            }
            String text = extractWidgetTreeText(card);
            offerTexts.add(text);
            if (!text.isEmpty())
            {
                slots.add(new OfferSlotBounds(i, bounds));
            }
        }

        if (slots.isEmpty())
        {
            offerTexts.clear();
            for (int i = 0; i < REWARD_CHOICES.length; i++)
            {
                Widget card = client.getWidget(REWARD_CHOICES[i]);
                if (card == null || card.isHidden())
                {
                    offerTexts.add("");
                    continue;
                }
                Rectangle bounds = card.getBounds();
                if (bounds == null || bounds.isEmpty())
                {
                    offerTexts.add("");
                    continue;
                }
                Widget textWidget = client.getWidget(REWARD_TEXTS[i]);
                String text = textWidget != null ? extractWidgetTreeText(textWidget) : "";
                if (text.isEmpty())
                {
                    text = extractWidgetTreeText(card);
                }
                offerTexts.add(text);
                if (!text.isEmpty())
                {
                    slots.add(new OfferSlotBounds(i, bounds));
                }
            }
        }

        if (slots.isEmpty())
        {
            return;
        }

        List<FortisModifierState.RankedOffer> ranked =
                FortisModifierState.rankOffers(offerTexts, modifiers, hasVenomProt);
        if (ranked.isEmpty())
        {
            return;
        }

        int canvasW = client.getCanvasWidth();
        int canvasH = client.getCanvasHeight();
        Rectangle clip = graphics.getClipBounds();
        if (canvasW <= 0 && clip != null)
        {
            canvasW = clip.width;
        }
        if (canvasH <= 0 && clip != null)
        {
            canvasH = clip.height;
        }

        renderRankedOffers(graphics, slots, ranked, canvasW, canvasH);
    }

    /**
     * Pure renderer drawing compact #1/#2/#3 badges strictly inside each modifier button
     * and one ranked legend panel directly below (or above if near the bottom edge).
     */
    public static void renderRankedOffers(
            Graphics2D graphics,
            List<OfferSlotBounds> slots,
            List<FortisModifierState.RankedOffer> rankedOffers,
            int canvasWidth,
            int canvasHeight)
    {
        if (graphics == null || slots == null || slots.isEmpty() || rankedOffers == null || rankedOffers.isEmpty())
        {
            return;
        }

        Map<Integer, Rectangle> boundsBySlot = new HashMap<>();
        for (OfferSlotBounds slot : slots)
        {
            if (slot != null && slot.getBounds() != null && !slot.getBounds().isEmpty())
            {
                boundsBySlot.put(slot.getSlotIndex(), slot.getBounds());
            }
        }
        if (boundsBySlot.isEmpty())
        {
            return;
        }

        Font prevFont = graphics.getFont();
        Stroke prevStroke = graphics.getStroke();
        Color prevColor = graphics.getColor();
        Object prevTextAa = graphics.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);

        try
        {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Font baseFont = prevFont != null ? prevFont : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
            Font badgeBoldFont = baseFont.deriveFont(Font.BOLD, 10.5f);
            Font headerFont = baseFont.deriveFont(Font.BOLD, 12.0f);
            Font rowBoldFont = baseFont.deriveFont(Font.BOLD, 11.5f);
            Font rowFont = baseFont.deriveFont(Font.PLAIN, 11.5f);

            double pulse = (Math.sin(System.currentTimeMillis() / 220.0) + 1.0) / 2.0;

            for (FortisModifierState.RankedOffer offer : rankedOffers)
            {
                Rectangle bounds = boundsBySlot.get(offer.getSlotIndex());
                if (bounds == null)
                {
                    continue;
                }
                boolean isTopPick = offer.getRank() == 1;
                Color tierColor = colorForTier(offer.getAdvice().getTier(), isTopPick);

                if (isTopPick)
                {
                    int fillAlpha = (int) (18 + pulse * 24);
                    graphics.setColor(new Color(tierColor.getRed(), tierColor.getGreen(), tierColor.getBlue(), fillAlpha));
                    graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);

                    graphics.setColor(tierColor);
                    graphics.setStroke(new BasicStroke(3.0f));
                    graphics.drawRect(bounds.x + 1, bounds.y + 1, Math.max(0, bounds.width - 2), Math.max(0, bounds.height - 2));
                }
                else
                {
                    graphics.setColor(tierColor);
                    graphics.setStroke(new BasicStroke(1.5f));
                    graphics.drawRect(bounds.x, bounds.y, Math.max(0, bounds.width - 1), Math.max(0, bounds.height - 1));
                }

                graphics.setFont(badgeBoldFont);
                FontMetrics badgeFm = graphics.getFontMetrics();
                String pillText = choosePillText(offer, bounds.width, badgeFm);
                Rectangle pillRect = computeButtonPillRect(bounds, badgeFm.stringWidth(pillText), badgeFm.getHeight());

                graphics.setColor(PILL_BG);
                graphics.fillRect(pillRect.x, pillRect.y, pillRect.width, pillRect.height);
                graphics.setColor(tierColor);
                graphics.setStroke(new BasicStroke(1.0f));
                graphics.drawRect(pillRect.x, pillRect.y, pillRect.width, pillRect.height);

                int textX = pillRect.x + (pillRect.width - badgeFm.stringWidth(pillText)) / 2;
                int textY = pillRect.y + (pillRect.height - badgeFm.getHeight()) / 2 + badgeFm.getAscent();
                graphics.setColor(tierColor);
                graphics.drawString(pillText, textX, textY);
            }

            // Single ranked summary panel directly below (or above) the buttons
            String headerText = "Modifier Advisor - Click #1";
            List<String> rowTexts = new ArrayList<>(rankedOffers.size());
            for (FortisModifierState.RankedOffer offer : rankedOffers)
            {
                FortisModifierState.ModifierAdvice advice = offer.getAdvice();
                rowTexts.add("#" + offer.getRank()
                        + " [" + offer.getSlotLabel() + "] "
                        + advice.getDisplayName()
                        + " - " + advice.getReason());
            }

            graphics.setFont(headerFont);
            int maxWidth = graphics.getFontMetrics().stringWidth(headerText);
            graphics.setFont(rowBoldFont);
            FontMetrics rowBoldFm = graphics.getFontMetrics();
            graphics.setFont(rowFont);
            FontMetrics rowFm = graphics.getFontMetrics();

            for (int i = 0; i < rowTexts.size(); i++)
            {
                FontMetrics fm = i == 0 ? rowBoldFm : rowFm;
                maxWidth = Math.max(maxWidth, fm.stringWidth(rowTexts.get(i)));
            }

            int panelW = maxWidth + PANEL_PADDING_X * 2;
            int totalLines = 1 + rowTexts.size();
            int panelH = PANEL_PADDING_Y * 2 + totalLines * PANEL_LINE_HEIGHT;
            Rectangle panelRect = computeSummaryPanelRect(slots, panelW, panelH, canvasWidth, canvasHeight);

            graphics.setColor(PANEL_BG);
            graphics.fillRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height);
            graphics.setColor(PANEL_BORDER);
            graphics.setStroke(new BasicStroke(1.5f));
            graphics.drawRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height);

            int drawX = panelRect.x + PANEL_PADDING_X;
            int drawY = panelRect.y + PANEL_PADDING_Y + graphics.getFontMetrics(headerFont).getAscent();
            graphics.setFont(headerFont);
            graphics.setColor(HEADER_GOLD);
            graphics.drawString(headerText, drawX, drawY);

            for (int i = 0; i < rankedOffers.size(); i++)
            {
                drawY += PANEL_LINE_HEIGHT;
                FortisModifierState.RankedOffer offer = rankedOffers.get(i);
                boolean isTopPick = offer.getRank() == 1;
                graphics.setFont(isTopPick ? rowBoldFont : rowFont);
                Color rowColor = isTopPick
                        ? colorForTier(offer.getAdvice().getTier(), true)
                        : mutedRowColor(offer.getAdvice().getTier());
                graphics.setColor(rowColor);
                graphics.drawString(rowTexts.get(i), drawX, drawY);
            }
        }
        finally
        {
            graphics.setFont(prevFont);
            graphics.setStroke(prevStroke);
            graphics.setColor(prevColor);
            if (prevTextAa != null)
            {
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, prevTextAa);
            }
        }
    }

    public static String choosePillText(
            FortisModifierState.RankedOffer offer,
            int buttonWidth,
            FontMetrics fm)
    {
        if (offer.getRank() == 1)
        {
            String preferred = offer.getAdvice().getTier() == FortisModifierState.ModifierTier.RECOMMENDED
                    ? "#1 PICK"
                    : "#1 BEST";
            if (fm == null || fm.stringWidth(preferred) + 8 <= buttonWidth - 4)
            {
                return preferred;
            }
            return "#1";
        }

        if (offer.getAdvice().getTier() == FortisModifierState.ModifierTier.AVOID)
        {
            String avoidText = "#" + offer.getRank() + " NO";
            if (fm != null && fm.stringWidth(avoidText) + 8 <= buttonWidth - 12)
            {
                return avoidText;
            }
        }
        return "#" + offer.getRank();
    }

    /**
     * Computes a compact pill rectangle centered inside the top of {@code buttonBounds},
     * guaranteed never to overflow the button's horizontal bounds.
     */
    public static Rectangle computeButtonPillRect(Rectangle buttonBounds, int textWidth, int textHeight)
    {
        int maxPillW = Math.max(8, buttonBounds.width - 4);
        int pillW = Math.min(maxPillW, Math.max(16, textWidth + 8));
        int pillH = Math.max(12, textHeight + 4);
        int x = buttonBounds.x + (buttonBounds.width - pillW) / 2;
        int y = buttonBounds.y + 3;
        return new Rectangle(x, y, pillW, pillH);
    }

    /**
     * Computes the summary legend panel centered below the modifier buttons (outside the modal),
     * flipping above the buttons if it would clip off the bottom of the canvas.
     */
    public static Rectangle computeSummaryPanelRect(
            List<OfferSlotBounds> slots,
            int panelWidth,
            int panelHeight,
            int canvasWidth,
            int canvasHeight)
    {
        int minX = Integer.MAX_VALUE;
        int maxRight = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxBottom = Integer.MIN_VALUE;

        for (OfferSlotBounds slot : slots)
        {
            Rectangle b = slot.getBounds();
            if (b == null || b.isEmpty())
            {
                continue;
            }
            minX = Math.min(minX, b.x);
            maxRight = Math.max(maxRight, b.x + b.width);
            minY = Math.min(minY, b.y);
            maxBottom = Math.max(maxBottom, b.y + b.height);
        }

        int centerX = (minX + maxRight) / 2;
        int x = centerX - panelWidth / 2;
        if (canvasWidth > 0)
        {
            int maxX = Math.max(CANVAS_MARGIN, canvasWidth - panelWidth - CANVAS_MARGIN);
            x = Math.max(CANVAS_MARGIN, Math.min(x, maxX));
        }

        int y = maxBottom + PANEL_GAP_Y;
        if (canvasHeight > 0 && y + panelHeight > canvasHeight - CANVAS_MARGIN)
        {
            y = Math.max(CANVAS_MARGIN, minY - panelHeight - PANEL_GAP_Y);
        }
        return new Rectangle(x, y, panelWidth, panelHeight);
    }

    private static Color colorForTier(FortisModifierState.ModifierTier tier, boolean bright)
    {
        switch (tier)
        {
            case RECOMMENDED:
                return bright ? BRIGHT_GREEN : MUTED_GREEN;
            case AVOID:
                return bright ? BRIGHT_RED : MUTED_RED;
            default:
                return bright ? BRIGHT_AMBER : MUTED_AMBER;
        }
    }

    private static Color mutedRowColor(FortisModifierState.ModifierTier tier)
    {
        switch (tier)
        {
            case RECOMMENDED:
                return new Color(185, 225, 195);
            case AVOID:
                return new Color(255, 130, 130);
            default:
                return new Color(240, 220, 165);
        }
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
