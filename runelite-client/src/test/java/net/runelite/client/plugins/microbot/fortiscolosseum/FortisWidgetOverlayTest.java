package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.client.plugins.microbot.fortiscolosseum.overlays.FortisWidgetOverlay;
import org.junit.Test;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FortisWidgetOverlayTest
{
    @Test
    public void testButtonPillsStayInsideBoundsAndDoNotOverlap()
    {
        BufferedImage img = new BufferedImage(765, 503, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Font badgeFont = new Font(Font.SANS_SERIF, Font.BOLD, 11);
        g.setFont(badgeFont);
        FontMetrics fm = g.getFontMetrics();

        List<FortisWidgetOverlay.OfferSlotBounds> slots = Arrays.asList(
                new FortisWidgetOverlay.OfferSlotBounds(0, new Rectangle(260, 374, 58, 58)),
                new FortisWidgetOverlay.OfferSlotBounds(1, new Rectangle(322, 374, 58, 58)),
                new FortisWidgetOverlay.OfferSlotBounds(2, new Rectangle(384, 374, 58, 58))
        );

        List<FortisModifierState.RankedOffer> ranked = FortisModifierState.rankOffers(
                Arrays.asList("Blasphemy", "Relentless", "Bees!"),
                FortisModifierState.EMPTY,
                true
        );

        Rectangle[] pills = new Rectangle[3];
        for (FortisModifierState.RankedOffer offer : ranked)
        {
            Rectangle button = slots.get(offer.getSlotIndex()).getBounds();
            String pillText = FortisWidgetOverlay.choosePillText(offer, button.width, fm);
            Rectangle pill = FortisWidgetOverlay.computeButtonPillRect(button, fm.stringWidth(pillText), fm.getHeight());
            pills[offer.getSlotIndex()] = pill;

            assertTrue("Pill left overflow: " + pill + " vs " + button, pill.x >= button.x);
            assertTrue("Pill right overflow: " + pill + " vs " + button, pill.x + pill.width <= button.x + button.width);
            assertTrue("Pill top overflow: " + pill + " vs " + button, pill.y >= button.y);
            assertTrue("Pill bottom overflow: " + pill + " vs " + button, pill.y + pill.height <= button.y + button.height);
        }

        assertFalse(pills[0].intersects(pills[1]));
        assertFalse(pills[1].intersects(pills[2]));
        assertFalse(pills[0].intersects(pills[2]));
        g.dispose();
    }

    @Test
    public void testSummaryPanelStaysInCanvasAndDoesNotOverlapButtons()
    {
        List<FortisWidgetOverlay.OfferSlotBounds> slots = Arrays.asList(
                new FortisWidgetOverlay.OfferSlotBounds(0, new Rectangle(260, 374, 58, 58)),
                new FortisWidgetOverlay.OfferSlotBounds(1, new Rectangle(322, 374, 58, 58)),
                new FortisWidgetOverlay.OfferSlotBounds(2, new Rectangle(384, 374, 58, 58))
        );

        Rectangle panel = FortisWidgetOverlay.computeSummaryPanelRect(slots, 310, 76, 765, 503);
        assertTrue(panel.x >= 6);
        assertTrue(panel.x + panel.width <= 765 - 6);
        assertTrue(panel.y >= 6);
        assertTrue(panel.y + panel.height <= 503 - 6);

        for (FortisWidgetOverlay.OfferSlotBounds slot : slots)
        {
            assertFalse("Panel overlaps button " + slot.getSlotIndex(), panel.intersects(slot.getBounds()));
        }

        // Near bottom edge -> flips cleanly above the buttons
        Rectangle flipped = FortisWidgetOverlay.computeSummaryPanelRect(slots, 310, 76, 765, 460);
        assertTrue(flipped.y >= 6);
        assertTrue(flipped.y + flipped.height <= 374);
    }
}
